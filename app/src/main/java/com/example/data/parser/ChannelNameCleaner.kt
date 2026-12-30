package com.example.data.parser

/**
 * Strips raw country/source prefixes and technical resolution/codec tags from channel titles
 * for clean UI display while keeping acronyms readable (e.g., "IN| DD URDU SD" -> "DD Urdu").
 */
object ChannelNameCleaner {

  private val leadingPrefixRegex =
    Regex(
      """^(?:\[[^\]]{1,12}\]\s*)?(?:(?:ASIA|AFRICA|EUROPE|EU|ARAB|LATAM|AMERICAS|MENA|APAC)\s*[-_]\s*)?(?:IN|IND|INDIA|US|USA|UK|GB|CA|AU|PK|BD|NP|SL|LK|UAE|AE|SA|SG|MY|PH|ID|JP|KR|CN|TW|HK|ZA|NG|KE|EG|DE|FR|ES|IT|PT|NL|BR|MX|RU|TR|ASIA|AFRICA|EUROPE|ARAB|INT|INTL|EN|HI|TA|TE|ML|KN|BN|MR|PA|GU|OR|UR)\s*[|:•\-–—/]+\s*""",
      RegexOption.IGNORE_CASE,
    )

  private val bracketedTagRegex =
    Regex(
      """[\(\[\{]\s*(?:FHD|UHD|HD|SD|4K|8K|2K|HEVC|H\.?265|H\.?264|AVC|1080[pi]?|720[pi]?|576[pi]?|540[pi]?|480[pi]?|360[pi]?|240[pi]?|50\s*fps|60\s*fps|30\s*fps|25\s*fps|fps|MULTI(?:\s*AUDIO)?|DUAL(?:\s*AUDIO)?|RAW|BACKUP|GEO(?:-?BLOCKED)?)\s*[\)\]\}]""",
      RegexOption.IGNORE_CASE,
    )

  private val inlineTagRegex =
    Regex(
      """(?<![A-Za-z0-9])(?:FHD|UHD|HD|SD|4K|8K|HEVC|H\.?265|H\.?264|1080[pi]?|720[pi]?|576[pi]?|540[pi]?|480[pi]?|360[pi]?|240[pi]?|50fps|60fps|30fps|25fps|MULTI)(?![A-Za-z0-9])""",
      RegexOption.IGNORE_CASE,
    )

  private val multiSpaceRegex = Regex("""\s+""")
  private val edgePunctRegex = Regex("""^[\s|:\-–—•/]+|[\s|:\-–—•/]+$""")
  private val emptyBracketsRegex = Regex("""[\(\[\{]\s*[\)\]\}]""")
  private val letterRegex = Regex("""[A-Za-z]""")

  private val uppercaseAcronymsOnly =
    setOf(
      "DD",
      "TV",
      "CN",
      "HBO",
      "MTV",
      "VH1",
      "BBC",
      "CNN",
      "NDTV",
      "ABP",
      "CNBC",
      "ETV",
      "UTV",
      "MNX",
      "WWE",
      "TLC",
      "QTV",
      "SET",
      "SAB",
      "ESPN",
      "WION",
      "APN",
      "B4U",
      "9XM",
      "9X",
      "TV9",
      "ID",
      "DW",
      "RT",
      "PTV",
      "ARY",
      "STV",
      "KTV",
      "NTV",
      "OTV",
      "FOX",
      "AXN",
      "FX",
      "AMC",
      "TBS",
      "TNT",
      "NBC",
      "CBS",
      "ABC",
      "PBS",
      "NASA",
      "UK",
      "US",
      "USA",
      "II",
      "III",
      "FM",
      "AM",
    )

  fun getDisplayName(originalName: String): String = clean(originalName)

  fun clean(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isBlank()) return trimmed

    var working = trimmed
    // Strip stacked prefixes like "IN| INDIA: DD URDU SD"
    repeat(3) {
      val stripped = leadingPrefixRegex.replace(working, "")
      if (stripped == working) return@repeat
      working = stripped.trim()
    }

    working = bracketedTagRegex.replace(working, " ")
    working = inlineTagRegex.replace(working, " ")
    working = emptyBracketsRegex.replace(working, " ")
    working = working.replace('|', ' ')
    working = multiSpaceRegex.replace(working, " ")
    working = edgePunctRegex.replace(working, "").trim()

    // Fallback to raw trimmed if stripping removed everything (e.g., a channel literally named "HD")
    val result = working.ifBlank { trimmed }
    return normalizeAllCapsIfNeeded(result)
  }

  private fun normalizeAllCapsIfNeeded(text: String): String {
    val letters = letterRegex.findAll(text).map { it.value }.toList()
    if (letters.size < 4) return text
    val isAllCaps = letters.all { it[0].isUpperCase() }
    if (!isAllCaps) return text

    return text
      .split(' ')
      .filter { it.isNotBlank() }
      .joinToString(" ") { token ->
        val core = token.trim('&', '-', '+', '/', '(', ')', ':')
        val upper = core.uppercase()
        when {
          upper in uppercaseAcronymsOnly -> token
          token.startsWith("&") && token.length > 1 ->
            "&" + token.drop(1).lowercase().replaceFirstChar { it.uppercaseChar() }
          core.any { it.isDigit() } && core.length <= 4 -> token
          else ->
            token.lowercase().replaceFirstChar { ch ->
              if (ch.isLowerCase()) ch.uppercaseChar() else ch
            }
        }
      }
  }
}
