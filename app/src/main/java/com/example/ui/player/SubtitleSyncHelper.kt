package com.example.ui.player

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TimedSubtitleCue(
  val startMs: Long,
  val endMs: Long,
  val text: String,
)

/**
 * Pure-Kotlin SRT/WebVTT parser and live timing-sync lookup helper for external subtitles.
 */
object SubtitleSyncHelper {

  private val TIMING_REGEX =
    Regex("""(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}""")
  private val TAG_REGEX = Regex("""<[^>]+>|\{\\[^}]+\}""")

  fun parseTimestampMs(raw: String): Long? {
    val clean = raw.trim().replace(',', '.')
    val parts = clean.split(':')
    return runCatching {
      when (parts.size) {
        3 -> {
          val h = parts[0].toLong()
          val m = parts[1].toLong()
          val secParts = parts[2].split('.')
          val s = secParts[0].toLong()
          val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
          ((h * 3600L) + (m * 60L) + s) * 1000L + ms
        }
        2 -> {
          val m = parts[0].toLong()
          val secParts = parts[1].split('.')
          val s = secParts[0].toLong()
          val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
          ((m * 60L) + s) * 1000L + ms
        }
        else -> null
      }
    }.getOrNull()
  }

  fun parseSubtitles(rawText: String): List<TimedSubtitleCue> {
    if (rawText.isBlank()) return emptyList()
    val normalized =
      rawText
        .removePrefix("\uFEFF")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
    val blocks = normalized.split(Regex("""\n{2,}"""))
    val cues = ArrayList<TimedSubtitleCue>(blocks.size)

    for (block in blocks) {
      val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
      if (lines.isEmpty()) continue
      val first = lines.first().trim()
      if (first.startsWith("WEBVTT", ignoreCase = true) ||
        first.startsWith("NOTE", ignoreCase = true) ||
        first.startsWith("STYLE", ignoreCase = true)
      ) {
        continue
      }

      val timingIdx = lines.indexOfFirst { TIMING_REGEX.containsMatchIn(it) }
      if (timingIdx < 0) continue
      val timingLine = lines[timingIdx]
      val arrowIdx = timingLine.indexOf("-->")
      if (arrowIdx <= 0) continue
      val startToken = timingLine.substring(0, arrowIdx).trim().split(' ').firstOrNull() ?: continue
      val endToken = timingLine.substring(arrowIdx + 3).trim().split(' ').firstOrNull() ?: continue
      val startMs = parseTimestampMs(startToken) ?: continue
      val endMs = parseTimestampMs(endToken) ?: continue
      if (endMs <= startMs) continue

      val textLines =
        lines
          .drop(timingIdx + 1)
          .map { line -> TAG_REGEX.replace(line, "").trim() }
          .filter { it.isNotBlank() }
      if (textLines.isEmpty()) continue
      cues.add(
        TimedSubtitleCue(
          startMs = startMs,
          endMs = endMs,
          text = textLines.joinToString("\n"),
        )
      )
    }

    return cues.sortedBy { it.startMs }
  }

  /**
   * Finds active subtitle text at [positionMs] with [syncOffsetMs] applied.
   * Positive [syncOffsetMs] delays subtitle display (shows later cues at later timestamps).
   * Negative [syncOffsetMs] advances subtitle display (shows cues earlier).
   */
  fun findActiveCueText(
    cues: List<TimedSubtitleCue>,
    positionMs: Long,
    syncOffsetMs: Long = 0L,
  ): String? {
    if (cues.isEmpty()) return null
    val shiftedPos = positionMs - syncOffsetMs
    val matching =
      cues.filter { cue -> shiftedPos >= cue.startMs && shiftedPos <= cue.endMs }
    if (matching.isEmpty()) return null
    return matching.joinToString("\n") { it.text }.takeIf { it.isNotBlank() }
  }

  suspend fun loadExternalSubtitleCues(
    url: String,
    headers: Map<String, String> = emptyMap(),
  ): List<TimedSubtitleCue> =
    withContext(Dispatchers.IO) {
      val cleanUrl = url.trim()
      if (cleanUrl.isBlank()) return@withContext emptyList()
      runCatching {
        val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
          connectTimeout = 8_000
          readTimeout = 10_000
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VistaTV/1.3")
          headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v)
          }
        }
        try {
          if (conn.responseCode !in 200..299) return@runCatching emptyList()
          val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          parseSubtitles(raw)
        } finally {
          conn.disconnect()
        }
      }.getOrDefault(emptyList())
    }

  suspend fun loadLocalSubtitleCues(
    context: android.content.Context,
    uriString: String,
  ): List<TimedSubtitleCue> =
    withContext(Dispatchers.IO) {
      val clean = uriString.trim()
      if (clean.isBlank()) return@withContext emptyList()
      runCatching {
        val uri = android.net.Uri.parse(clean)
        val raw =
          when {
            clean.startsWith("content://", ignoreCase = true) ->
              context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            clean.startsWith("file://", ignoreCase = true) ->
              java.io.File(uri.path.orEmpty()).takeIf { it.exists() }?.readText(Charsets.UTF_8)
            else ->
              java.io.File(clean).takeIf { it.exists() }?.readText(Charsets.UTF_8)
          }
        if (raw.isNullOrBlank()) emptyList() else parseSubtitles(raw)
      }.getOrDefault(emptyList())
    }

  suspend fun loadCachedSubtitleCues(file: java.io.File): List<TimedSubtitleCue> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!file.exists() || !file.canRead()) return@runCatching emptyList()
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) emptyList() else parseSubtitles(raw)
      }.getOrDefault(emptyList())
    }

  fun findPreviewCueText(
    cues: List<TimedSubtitleCue>,
    positionMs: Long,
    syncOffsetMs: Long = 0L,
  ): String? {
    if (cues.isEmpty()) return null
    findActiveCueText(cues, positionMs, syncOffsetMs)?.let { return it }
    val shiftedPos = positionMs - syncOffsetMs
    val nearestUpcoming = cues.firstOrNull { it.startMs >= shiftedPos }
    return (nearestUpcoming ?: cues.firstOrNull())?.text?.takeIf { it.isNotBlank() }
  }
}
