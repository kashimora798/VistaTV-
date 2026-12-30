package com.example.ui.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StoryboardCue(
  val startMs: Long,
  val endMs: Long,
  val imageUrl: String,
  val cropX: Int? = null,
  val cropY: Int? = null,
  val cropW: Int? = null,
  val cropH: Int? = null,
)

/**
 * Off-main-thread seekbar scrubbing preview helper supporting:
 * 1) Storyboard WebVTT sprite sheets (#xywh=x,y,w,h)
 * 2) Lightweight MediaMetadataRetriever frame extraction for direct MP4/MKV/local streams
 *
 * Gracefully returns null for segmented manifests (.m3u8/.mpd) or blocked streams so the UI
 * falls back cleanly to a crisp timestamp-only bubble.
 */
object ScrubPreviewHelper {

  private const val MAX_CACHE_ENTRIES = 48
  private const val FRAME_BUCKET_MS = 3_000L

  private val bitmapCache = LruCache<String, Bitmap>(MAX_CACHE_ENTRIES)
  private val spriteSheetCache = LruCache<String, Bitmap>(8)
  private val vttCache = LruCache<String, List<StoryboardCue>>(8)
  private val xywhRegex = Regex("""#xywh=(\d+),(\d+),(\d+),(\d+)""", RegexOption.IGNORE_CASE)

  fun bucketPositionMs(positionMs: Long): Long =
    (positionMs.coerceAtLeast(0L) / FRAME_BUCKET_MS) * FRAME_BUCKET_MS

  fun canUseRetriever(streamUrl: String?): Boolean {
    if (streamUrl.isNullOrBlank()) return false
    val lower = streamUrl.trim().lowercase()
    if (lower.startsWith("content://") || lower.startsWith("file://")) return true
    if (lower.contains(".m3u8") || lower.contains(".mpd") || lower.contains("/hls/") || lower.contains("/dash/") || lower.contains(".ism")) {
      return false
    }
    return lower.startsWith("http://") || lower.startsWith("https://")
  }

  fun parseStoryboardVtt(rawText: String, baseUrl: String? = null): List<StoryboardCue> {
    if (rawText.isBlank()) return emptyList()
    val normalized =
      rawText
        .removePrefix("\uFEFF")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
    val blocks = normalized.split(Regex("""\n{2,}"""))
    val cues = ArrayList<StoryboardCue>(blocks.size)

    for (block in blocks) {
      val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
      if (lines.isEmpty()) continue
      if (lines.first().startsWith("WEBVTT", ignoreCase = true)) continue
      val timingIdx = lines.indexOfFirst { it.contains("-->") }
      if (timingIdx < 0) continue
      val timingLine = lines[timingIdx]
      val arrowIdx = timingLine.indexOf("-->")
      val startToken = timingLine.substring(0, arrowIdx).trim().split(' ').firstOrNull() ?: continue
      val endToken = timingLine.substring(arrowIdx + 3).trim().split(' ').firstOrNull() ?: continue
      val startMs = SubtitleSyncHelper.parseTimestampMs(startToken) ?: continue
      val endMs = SubtitleSyncHelper.parseTimestampMs(endToken) ?: continue
      if (endMs <= startMs) continue
      val rawRef = lines.getOrNull(timingIdx + 1) ?: continue

      val xywh = xywhRegex.find(rawRef)
      val refWithoutHash = rawRef.substringBefore('#').trim()
      if (refWithoutHash.isBlank()) continue
      val resolvedUrl = resolveUrl(baseUrl, refWithoutHash)
      cues.add(
        StoryboardCue(
          startMs = startMs,
          endMs = endMs,
          imageUrl = resolvedUrl,
          cropX = xywh?.groupValues?.getOrNull(1)?.toIntOrNull(),
          cropY = xywh?.groupValues?.getOrNull(2)?.toIntOrNull(),
          cropW = xywh?.groupValues?.getOrNull(3)?.toIntOrNull(),
          cropH = xywh?.groupValues?.getOrNull(4)?.toIntOrNull(),
        )
      )
    }

    return cues.sortedBy { it.startMs }
  }

  private fun resolveUrl(baseUrl: String?, ref: String): String {
    if (ref.startsWith("http://", ignoreCase = true) || ref.startsWith("https://", ignoreCase = true)) {
      return ref
    }
    if (baseUrl.isNullOrBlank()) return ref
    return runCatching { URI(baseUrl).resolve(ref).toString() }.getOrDefault(ref)
  }

  fun findStoryboardCue(cues: List<StoryboardCue>, positionMs: Long): StoryboardCue? =
    cues.firstOrNull { positionMs in it.startMs..it.endMs }
      ?: cues.lastOrNull { it.startMs <= positionMs }

  fun getCachedThumbnail(cacheKey: String): Bitmap? = bitmapCache.get(cacheKey)

  fun buildCacheKey(source: String, positionMs: Long): String =
    "$source@${bucketPositionMs(positionMs)}"

  suspend fun loadPreviewBitmap(
    streamUrl: String?,
    headers: Map<String, String> = emptyMap(),
    storyboardVttUrl: String? = null,
    positionMs: Long,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      val bucketMs = bucketPositionMs(positionMs)

      // 1. Storyboard VTT sprite sheet path (preferred when provided)
      val vtt = storyboardVttUrl?.trim()?.takeIf { it.isNotBlank() }
      if (vtt != null) {
        val cacheKey = "vtt:$vtt@$bucketMs"
        bitmapCache.get(cacheKey)?.let { return@withContext it }
        val cues =
          vttCache.get(vtt)
            ?: fetchText(vtt, headers)?.let { parseStoryboardVtt(it, vtt) }?.also {
              if (it.isNotEmpty()) vttCache.put(vtt, it)
            }
            ?: emptyList()
        val cue = findStoryboardCue(cues, positionMs)
        if (cue != null) {
          val cropped = loadStoryboardBitmap(cue, headers)
          if (cropped != null) {
            bitmapCache.put(cacheKey, cropped)
            return@withContext cropped
          }
        }
      }

      // 2. Direct MP4/MKV/local stream fallback via MediaMetadataRetriever
      val cleanUrl = streamUrl?.substringBefore('|')?.trim()
      if (!canUseRetriever(cleanUrl)) return@withContext null
      val safeUrl = cleanUrl!!
      val cacheKey = "mmr:$safeUrl@$bucketMs"
      bitmapCache.get(cacheKey)?.let { return@withContext it }

      val extracted =
        runCatching {
          val retriever = MediaMetadataRetriever()
          try {
            if (safeUrl.startsWith("file://")) {
              retriever.setDataSource(safeUrl.removePrefix("file://"))
            } else {
              val safeHeaders =
                headers.filterKeys { it.isNotBlank() }.filterValues { it.isNotBlank() }
              retriever.setDataSource(safeUrl, safeHeaders)
            }
            val timeUs = bucketMs * 1000L
            val rawFrame =
              retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@runCatching null
            scaleDown(rawFrame, maxWidth = 320)
          } finally {
            runCatching { retriever.release() }
          }
        }.getOrNull()

      if (extracted != null) {
        bitmapCache.put(cacheKey, extracted)
      }
      extracted
    }

  private fun loadStoryboardBitmap(cue: StoryboardCue, headers: Map<String, String>): Bitmap? {
    val fullSheet =
      spriteSheetCache.get(cue.imageUrl)
        ?: fetchBitmap(cue.imageUrl, headers)?.also { spriteSheetCache.put(cue.imageUrl, it) }
        ?: return null
    val x = cue.cropX
    val y = cue.cropY
    val w = cue.cropW
    val h = cue.cropH
    return if (x != null && y != null && w != null && h != null && w > 0 && h > 0) {
      val safeX = x.coerceIn(0, (fullSheet.width - 1).coerceAtLeast(0))
      val safeY = y.coerceIn(0, (fullSheet.height - 1).coerceAtLeast(0))
      val safeW = w.coerceAtMost(fullSheet.width - safeX).coerceAtLeast(1)
      val safeH = h.coerceAtMost(fullSheet.height - safeY).coerceAtLeast(1)
      runCatching { Bitmap.createBitmap(fullSheet, safeX, safeY, safeW, safeH) }.getOrNull()
    } else {
      scaleDown(fullSheet, maxWidth = 320)
    }
  }

  private fun scaleDown(bitmap: Bitmap, maxWidth: Int): Bitmap {
    if (bitmap.width <= maxWidth || bitmap.width <= 0 || bitmap.height <= 0) return bitmap
    val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return runCatching { Bitmap.createScaledBitmap(bitmap, maxWidth, targetH, true) }
      .getOrDefault(bitmap)
  }

  private fun fetchText(url: String, headers: Map<String, String>): String? =
    runCatching {
      val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 6_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VistaTV/1.3")
        headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v) }
      }
      try {
        if (conn.responseCode !in 200..299) null
        else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()

  private fun fetchBitmap(url: String, headers: Map<String, String>): Bitmap? =
    runCatching {
      val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 7_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VistaTV/1.3")
        headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v) }
      }
      try {
        if (conn.responseCode !in 200..299) null
        else conn.inputStream.use { BitmapFactory.decodeStream(it) }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
}
