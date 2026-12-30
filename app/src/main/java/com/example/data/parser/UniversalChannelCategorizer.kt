package com.example.data.parser

/**
 * Universal no-EPG genre classifier that assigns a separate subCategory across ALL playlists
 * and sources using ONLY the cleaned display name (and originalGroup when it already names a genre).
 *
 * Never inspects tvgLogoUrl or tvgId, and never mutates originalName or originalGroup/country.
 */
object UniversalChannelCategorizer {

  val priorityOrder: List<String> =
    listOf(
      "Kids",
      "Sports",
      "News",
      "Movies",
      "Music",
      "Devotional",
      "Infotainment",
      "Entertainment",
    )

  private data class CategoryRule(
    val category: String,
    val regex: Regex,
  )

  private fun compileKeywords(keywords: List<String>): Regex {
    val alternations =
      keywords.joinToString("|") { kw ->
        val escaped = Regex.escape(kw)
        val prefix = if (kw.first().isLetterOrDigit()) """(?<![a-z0-9])""" else ""
        val suffix = if (kw.last().isLetterOrDigit()) """(?![a-z0-9])""" else ""
        "$prefix$escaped$suffix"
      }
    return Regex(alternations, RegexOption.IGNORE_CASE)
  }

  private val orderedRules: List<CategoryRule> =
    listOf(
      // 1) Kids (checked FIRST so kids channels never get buried in Entertainment or General)
      CategoryRule(
        category = "Kids",
        regex =
          compileKeywords(
            listOf(
              "cartoon network",
              "cn",
              "pogo",
              "nick jr",
              "nickelodeon",
              "nicktoons",
              "nick",
              "sonic",
              "disney jr",
              "disney xd",
              "disney",
              "super hungama",
              "hungama",
              "sony yay",
              "discovery kids",
              "etv bal bharat",
              "chintu",
              "chutti",
              "kochu",
              "kushi",
              "baby tv",
              "cbeebies",
              "boomerang",
              "cartoonito",
              "pbs kids",
              "kids",
              "cartoon",
              "animation",
              "anime",
              "junior",
              "toy",
            )
          ),
      ),
      // 2) Sports
      CategoryRule(
        category = "Sports",
        regex =
          compileKeywords(
            listOf(
              "star sports",
              "sony sports",
              "sony ten",
              "sony six",
              "sports 18",
              "sports18",
              "eurosport",
              "dd sports",
              "espn",
              "fox sports",
              "sky sports",
              "bt sport",
              "tnt sports",
              "bein sports",
              "willow",
              "fancode",
              "ten cricket",
              "sports",
              "sport",
              "cricket",
              "football",
              "soccer",
              "wwe",
              "ufc",
              "nba",
              "f1",
            )
          ),
      ),
      // 3) News
      CategoryRule(
        category = "News",
        regex =
          compileKeywords(
            listOf(
              "aaj tak",
              "abp",
              "zee news",
              "india tv",
              "republic",
              "ndtv",
              "times now",
              "news18",
              "news 18",
              "india today",
              "dd news",
              "wion",
              "cnbc",
              "et now",
              "tv9",
              "news nation",
              "good news",
              "sansad",
              "bbc news",
              "cnn",
              "al jazeera",
              "fox news",
              "sky news",
              "euronews",
              "bloomberg",
              "msnbc",
              "dw",
              "news",
            )
          ),
      ),
      // 4) Movies
      CategoryRule(
        category = "Movies",
        regex =
          compileKeywords(
            listOf(
              "star gold",
              "sony max",
              "sony wah",
              "zee cinema",
              "zee action",
              "colors cineplex",
              "b4u movies",
              "&pictures",
              "and pictures",
              "goldmines",
              "shemaroo film",
              "filmy",
              "movies ok",
              "star movies",
              "sony pix",
              "movies now",
              "mnx",
              "hbo",
              "showtime",
              "starz",
              "cinemax",
              "amc",
              "romedy",
              "movies",
              "movie",
              "cinema",
              "cineplex",
              "film",
              "talkies",
              "pictures",
              "box office",
              "oscar movies",
            )
          ),
      ),
      // 5) Music
      CategoryRule(
        category = "Music",
        regex =
          compileKeywords(
            listOf(
              "9xm",
              "9x jalwa",
              "mtv",
              "vh1",
              "mastiii",
              "b4u music",
              "music india",
              "zing",
              "zoom",
              "sony mix",
              "sangeet",
              "trace",
              "vevo",
              "music",
              "beats",
              "hits",
              "radio",
            )
          ),
      ),
      // 6) Devotional
      CategoryRule(
        category = "Devotional",
        regex =
          compileKeywords(
            listOf(
              "aastha",
              "sanskar",
              "sadhna",
              "ishwar",
              "darshan",
              "peace",
              "shraddha",
              "bhakti",
              "vedic",
              "satsang",
              "divya",
              "dharma",
              "qtv",
              "madani",
              "god tv",
              "gospel",
              "faith",
              "religion",
            )
          ),
      ),
      // 7) Infotainment
      CategoryRule(
        category = "Infotainment",
        regex =
          compileKeywords(
            listOf(
              "discovery",
              "nat geo",
              "national geographic",
              "animal planet",
              "history",
              "tlc",
              "sony bbc",
              "investigation discovery",
              "epic tv",
              "dd science",
              "food food",
              "travel",
              "documentary",
              "doc",
              "science",
              "nature",
              "wildlife",
            )
          ),
      ),
    )

  private val entertainmentHintRegex =
    compileKeywords(
      listOf(
        "star plus",
        "star bharat",
        "sony tv",
        "sony sab",
        "sab tv",
        "zee tv",
        "colors",
        "&tv",
        "and tv",
        "dd national",
        "dd urdu",
        "dd bharati",
        "dangal",
        "shemaroo tv",
        "ishara",
        "star utsav",
        "zee anmol",
        "sony pal",
        "bindass",
        "big magic",
        "star jalsha",
        "zee bangla",
        "sun tv",
        "vijay",
        "gemini",
        "maa tv",
        "asianet",
        "mazhavil",
        "etv",
        "entertainment",
        "general",
        "drama",
        "family",
        "comedy",
      )
    )

  private val indiaPrefixRegex =
    Regex(
      """^(?:\[[^\]]{1,12}\]\s*)?(?:ASIA\s*[-_]\s*IN|INDIA|IND|IN)\s*[|:•\-–—/]+""",
      RegexOption.IGNORE_CASE,
    )

  /**
   * Classifies strictly from the cleaned display name first, and falls back to explicit genre
   * mentions inside originalGroup. Never reads tvgLogoUrl or tvgId.
   */
  fun classify(
    originalName: String,
    originalGroup: String = "",
  ): String {
    val displayName = ChannelNameCleaner.getDisplayName(originalName)
    for (rule in orderedRules) {
      if (rule.regex.containsMatchIn(displayName)) {
        return rule.category
      }
    }
    if (originalGroup.isNotBlank()) {
      for (rule in orderedRules) {
        if (rule.regex.containsMatchIn(originalGroup)) {
          return rule.category
        }
      }
    }
    if (
      entertainmentHintRegex.containsMatchIn(displayName) ||
        entertainmentHintRegex.containsMatchIn(originalGroup)
    ) {
      return "Entertainment"
    }
    return "Entertainment"
  }

  private val genreSynonyms: Set<String> =
    setOf(
      "kids",
      "kid",
      "cartoon",
      "animation",
      "anime",
      "sports",
      "sport",
      "news",
      "movies",
      "movie",
      "cinema",
      "film",
      "music",
      "devotional",
      "spiritual",
      "religious",
      "infotainment",
      "documentary",
      "doc",
      "science",
      "entertainment",
      "general",
      "comedy",
      "lifestyle",
      "business",
      "educational",
      "drama",
      "family",
      "gec",
    )

  /**
   * Protects Indian channels with raw prefixes (IN|, IND|, INDIA:, ASIA-IN|) from ever
   * being misclassified as another region like "Africa" when originalGroup is blank or wrong.
   */
  fun isIndiaPrefixed(originalName: String): Boolean =
    indiaPrefixRegex.containsMatchIn(originalName.trim())

  /**
   * Returns the raw originalGroup untouched (trimmed only). Only assigns a fallback when the
   * raw M3U group-title is blank or "undefined", never guessing unrelated countries/regions.
   */
  fun resolveSafeOriginalGroup(rawGroup: String?, originalName: String): String {
    val trimmed = rawGroup?.trim().orEmpty()
    if (trimmed.isNotBlank() && !trimmed.equals("undefined", ignoreCase = true)) {
      if (isIndiaPrefixed(originalName) && trimmed.equals("Africa", ignoreCase = true)) {
        return "India"
      }
      return trimmed
    }
    return if (isIndiaPrefixed(originalName)) "India" else "General"
  }

  fun isGenreLabel(label: String): Boolean {
    val lower = label.trim().lowercase()
    return lower in genreSynonyms ||
      priorityOrder.any { it.equals(lower, ignoreCase = true) }
  }

  fun sortCategories(categories: Collection<String>): List<String> =
    categories.distinct().sortedWith(
      compareBy(
        { cat ->
          val idx = priorityOrder.indexOf(cat)
          if (idx >= 0) idx else priorityOrder.size
        },
        { it.lowercase() },
      )
    )
}
