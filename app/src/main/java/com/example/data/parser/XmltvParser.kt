package com.example.data.parser

import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

sealed interface EpgSyncResult {
  data class Success(val programCount: Int, val matchedChannelCount: Int) : EpgSyncResult
  data class Error(val message: String) : EpgSyncResult
}

sealed interface EpgConnectionState {
  data object Idle : EpgConnectionState
  data class Loading(val message: String) : EpgConnectionState
  data class Connected(val programCount: Int, val matchedChannels: Int) : EpgConnectionState
  data class Error(val message: String) : EpgConnectionState
}

/**
 * Lightweight streaming XMLTV parser (supports both plain .xml and gzipped .xml.gz feeds).
 * Matches XMLTV channel IDs and display names against local channels and filters programs
 * to a practical window (-6h .. +36h) to keep Room fast and small.
 */
object XmltvParser {

  private val xmlDateFormats =
    listOf(
      SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
      SimpleDateFormat("yyyyMMddHHmmssZ", Locale.US),
      SimpleDateFormat("yyyyMMddHHmm Z", Locale.US),
      SimpleDateFormat("yyyyMMddHHmmZ", Locale.US),
    )

  private val utcFallbackFormat =
    SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }

  private fun normalizeKey(raw: String): String =
    raw.lowercase(Locale.US)
      .replace(Regex("\\b(hd|fhd|uhd|4k|sd|in|india|tv)\\b"), "")
      .replace(Regex("[^a-z0-9]"), "")
      .trim()

  private fun parseXmltvTimestamp(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()
    for (fmt in xmlDateFormats) {
      val parsed = runCatching { synchronized(fmt) { fmt.parse(trimmed)?.time } }.getOrNull()
      if (parsed != null) return parsed
    }
    val digitsOnly = trimmed.takeWhile { it.isDigit() }
    if (digitsOnly.length >= 12) {
      val padded = digitsOnly.padEnd(14, '0').take(14)
      return runCatching { synchronized(utcFallbackFormat) { utcFallbackFormat.parse(padded)?.time } }
        .getOrNull()
    }
    return null
  }

  private fun wrapGzipIfNeeded(input: InputStream): InputStream {
    val buffered = BufferedInputStream(input, 8192)
    buffered.mark(2)
    val b1 = buffered.read()
    val b2 = buffered.read()
    buffered.reset()
    return if (b1 == 0x1F && b2 == 0x8B) {
      GZIPInputStream(buffered)
    } else {
      buffered
    }
  }

  fun parse(
    inputStream: InputStream,
    channels: List<ChannelEntity>,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<List<EpgProgramEntity>, Int> {
    if (channels.isEmpty()) return emptyList<EpgProgramEntity>() to 0

    val windowStart = nowMs - 6 * 3600_000L
    val windowEnd = nowMs + 36 * 3600_000L

    // Build lookup maps from local channels: exact lowercase tvgId / name and normalized name
    val exactLookup = mutableMapOf<String, MutableList<ChannelEntity>>()
    val normLookup = mutableMapOf<String, MutableList<ChannelEntity>>()
    channels.forEach { ch ->
      if (ch.tvgId.isNotBlank()) {
        exactLookup.getOrPut(ch.tvgId.trim().lowercase(Locale.US)) { mutableListOf() }.add(ch)
        val nTvg = normalizeKey(ch.tvgId)
        if (nTvg.length >= 3) normLookup.getOrPut(nTvg) { mutableListOf() }.add(ch)
      }
      val lowName = ch.name.trim().lowercase(Locale.US)
      if (lowName.isNotBlank()) {
        exactLookup.getOrPut(lowName) { mutableListOf() }.add(ch)
      }
      val nName = normalizeKey(ch.name)
      if (nName.length >= 3) {
        normLookup.getOrPut(nName) { mutableListOf() }.add(ch)
      }
    }

    val xmltvIdToChannels = mutableMapOf<String, List<ChannelEntity>>()
    val results = mutableListOf<EpgProgramEntity>()
    val matchedChannelIds = mutableSetOf<String>()

    wrapGzipIfNeeded(inputStream).use { stream ->
      val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
      val parser = factory.newPullParser()
      parser.setInput(stream, "UTF-8")

      var event = parser.eventType
      var inChannel = false
      var inProgramme = false
      var currentXmlChannelId = ""
      val currentDisplayNames = mutableListOf<String>()

      var progChannelKey = ""
      var progStart = 0L
      var progStop = 0L
      var progTitle = ""
      var progDesc = ""
      var progCategory = ""
      var activeTag = ""

      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            val tag = parser.name?.lowercase(Locale.US).orEmpty()
            activeTag = tag
            when (tag) {
              "channel" -> {
                inChannel = true
                currentXmlChannelId = parser.getAttributeValue(null, "id").orEmpty().trim()
                currentDisplayNames.clear()
              }
              "programme" -> {
                inProgramme = true
                progChannelKey = parser.getAttributeValue(null, "channel").orEmpty().trim()
                progStart = parseXmltvTimestamp(parser.getAttributeValue(null, "start")) ?: 0L
                progStop = parseXmltvTimestamp(parser.getAttributeValue(null, "stop")) ?: 0L
                progTitle = ""
                progDesc = ""
                progCategory = ""
              }
            }
          }
          XmlPullParser.TEXT -> {
            val text = parser.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
              if (inChannel && activeTag == "display-name") {
                currentDisplayNames.add(text)
              } else if (inProgramme) {
                when (activeTag) {
                  "title" -> if (progTitle.isEmpty()) progTitle = text
                  "desc" -> if (progDesc.isEmpty()) progDesc = text
                  "category" -> if (progCategory.isEmpty()) progCategory = text
                }
              }
            }
          }
          XmlPullParser.END_TAG -> {
            val tag = parser.name?.lowercase(Locale.US).orEmpty()
            if (tag == "channel" && inChannel) {
              inChannel = false
              val matches = LinkedHashSet<ChannelEntity>()
              val idLow = currentXmlChannelId.lowercase(Locale.US)
              exactLookup[idLow]?.let { matches.addAll(it) }
              val idNorm = normalizeKey(currentXmlChannelId)
              if (matches.isEmpty() && idNorm.length >= 3) {
                normLookup[idNorm]?.let { matches.addAll(it) }
              }
              currentDisplayNames.forEach { dName ->
                exactLookup[dName.lowercase(Locale.US)]?.let { matches.addAll(it) }
                val n = normalizeKey(dName)
                if (n.length >= 3) normLookup[n]?.let { matches.addAll(it) }
              }
              if (matches.isNotEmpty()) {
                xmltvIdToChannels[currentXmlChannelId] = matches.toList()
              }
            } else if (tag == "programme" && inProgramme) {
              inProgramme = false
              if (
                progTitle.isNotBlank() &&
                  progStart > 0L &&
                  progStop > progStart &&
                  progStop >= windowStart &&
                  progStart <= windowEnd
              ) {
                val targetChannels =
                  xmltvIdToChannels[progChannelKey]
                    ?: exactLookup[progChannelKey.lowercase(Locale.US)]
                    ?: normLookup[normalizeKey(progChannelKey)]
                    ?: emptyList()
                if (targetChannels.isNotEmpty() && results.size < 25_000) {
                  for (ch in targetChannels) {
                    matchedChannelIds.add(ch.id)
                    results.add(
                      EpgProgramEntity(
                        id = "${ch.id}_${progStart}_${progStop}",
                        channelId = ch.id,
                        channelNumber = ch.number,
                        title = progTitle,
                        description = progDesc.ifBlank { "${ch.groupTitle} live broadcast." },
                        category = progCategory.ifBlank { ch.groupTitle },
                        startTimeMs = progStart,
                        endTimeMs = progStop,
                      )
                    )
                  }
                }
              }
            }
            activeTag = ""
          }
        }
        event = parser.next()
      }
    }

    return results to matchedChannelIds.size
  }
}
