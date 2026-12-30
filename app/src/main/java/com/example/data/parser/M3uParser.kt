package com.example.data.parser

import java.security.MessageDigest

data class ParsedM3uChannel(
  val id: String,
  val number: Int,
  val name: String,
  val streamUrl: String,
  val logoUrl: String?,
  val groupTitle: String,
  val tvgId: String,
  val language: String,
  val displayName: String = name,
  val originalGroup: String = groupTitle,
  val subCategory: String? = null,
)

object M3uParser {

  private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

  fun parse(rawContent: String, startingChannelNumber: Int = 101): List<ParsedM3uChannel> {
    val lines = rawContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()

    val channels = mutableListOf<ParsedM3uChannel>()
    var pendingName: String? = null
    var pendingAttrs: Map<String, String> = emptyMap()
    var autoNumber = startingChannelNumber

    for (line in lines) {
      when {
        line.startsWith("#EXTM3U", ignoreCase = true) -> continue
        line.startsWith("#EXTINF:", ignoreCase = true) -> {
          val afterColon = line.substringAfter(":", "")
          val commaIndex = afterColon.lastIndexOf(',')
          val metadataPart =
            if (commaIndex >= 0) afterColon.substring(0, commaIndex) else afterColon
          val displayName =
            if (commaIndex >= 0 && commaIndex + 1 < afterColon.length) {
              afterColon.substring(commaIndex + 1).trim()
            } else {
              ""
            }

          val attrs = mutableMapOf<String, String>()
          attrRegex.findAll(metadataPart).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            if (value.isNotEmpty()) {
              attrs[key] = value
            }
          }

          pendingAttrs = attrs
          pendingName =
            displayName
              .ifBlank { attrs["tvg-name"] ?: attrs["tvg-id"] ?: "Channel $autoNumber" }
              .trim()
        }
        line.startsWith("#") -> continue
        line.startsWith("http://", ignoreCase = true) ||
          line.startsWith("https://", ignoreCase = true) ||
          line.startsWith("rtsp://", ignoreCase = true) ||
          line.startsWith("rtmp://", ignoreCase = true) -> {
          val name = pendingName ?: "Stream $autoNumber"
          val rawNum =
            pendingAttrs["tvg-chno"]?.toIntOrNull()
              ?: pendingAttrs["channel-number"]?.toIntOrNull()
          val channelNum = rawNum ?: autoNumber++
          if (rawNum != null && rawNum >= autoNumber) {
            autoNumber = rawNum + 1
          }

          val logo = pendingAttrs["tvg-logo"]?.takeIf { it.startsWith("http") }
          val tvgId = pendingAttrs["tvg-id"] ?: slugify(name)
          val displayName = ChannelNameCleaner.getDisplayName(name)
          val rawGroupAttr = pendingAttrs["group-title"] ?: pendingAttrs["category"]
          val originalGroup =
            UniversalChannelCategorizer.resolveSafeOriginalGroup(rawGroupAttr, name)
          val subCategory =
            UniversalChannelCategorizer.classify(
              originalName = name,
              originalGroup = originalGroup,
            )
          val language = pendingAttrs["tvg-language"]?.ifBlank { "English" } ?: "English"
          val stableId = hashId("$tvgId|$line")

          channels.add(
            ParsedM3uChannel(
              id = stableId,
              number = channelNum,
              name = name,
              streamUrl = line,
              logoUrl = logo,
              groupTitle = originalGroup,
              tvgId = tvgId,
              language = language,
              displayName = displayName,
              originalGroup = originalGroup,
              subCategory = subCategory,
            )
          )
          pendingName = null
          pendingAttrs = emptyMap()
        }
      }
    }

    return channels.distinctBy { it.streamUrl }
  }

  private fun normalizeCategory(raw: String): String {
    val cleaned =
      raw.split(Regex("[,;/&+|]+"))
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() && !it.equals("undefined", ignoreCase = true) }
        .orEmpty()
    if (cleaned.isBlank()) return "Entertainment"
    return cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
  }

  private fun inferCategory(name: String): String {
    val lower = name.lowercase()
    return when {
      "news" in lower || "24" in lower || "cnn" in lower || "dw" in lower || "bbc" in lower ->
        "News"
      "sport" in lower || "red bull" in lower || "racing" in lower || "cricket" in lower ->
        "Sports"
      "movie" in lower || "cinema" in lower || "film" in lower -> "Movies"
      "kid" in lower || "cartoon" in lower || "toon" in lower || "disney" in lower -> "Kids"
      "music" in lower || "mtv" in lower || "hits" in lower -> "Music"
      "nasa" in lower || "science" in lower || "doc" in lower || "history" in lower ->
        "Documentary"
      else -> "Entertainment"
    }
  }

  private fun slugify(text: String): String =
    text.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "channel" }

  private fun hashId(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return bytes.take(8).joinToString("") { "%02x".format(it) }
  }
}
