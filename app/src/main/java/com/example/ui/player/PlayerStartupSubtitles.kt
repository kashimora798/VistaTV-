package com.example.ui.player

import com.example.data.model.AddonSubtitleOption
import com.example.data.model.SubtitleTrackOption
import java.net.URI
import java.util.Locale

/**
 * Subtitle normalization, deduplication, preferred-language sorting, and stream/addon merging
 * helpers mirroring NuvioMobile's `PlayerStartupSubtitles.kt` architecture.
 */
object PlayerStartupSubtitles {

  private val ISO_TO_CANONICAL_KEY =
    mapOf(
      "en" to "en", "eng" to "en", "english" to "en",
      "es" to "es", "spa" to "es", "spanish" to "es", "español" to "es", "espanol" to "es",
      "fr" to "fr", "fra" to "fr", "fre" to "fr", "french" to "fr", "français" to "fr",
      "de" to "de", "deu" to "de", "ger" to "de", "german" to "de", "deutsch" to "de",
      "it" to "it", "ita" to "it", "italian" to "it",
      "pt" to "pt", "por" to "pt", "pob" to "pt", "pb" to "pt", "portuguese" to "pt",
      "pt-br" to "pt", "pt-pt" to "pt", "portuguese (brazil)" to "pt", "brazilian" to "pt",
      "hi" to "hi", "hin" to "hi", "hindi" to "hi",
      "bn" to "bn", "ben" to "bn", "bengali" to "bn", "bangla" to "bn",
      "ta" to "ta", "tam" to "ta", "tamil" to "ta",
      "te" to "te", "tel" to "te", "telugu" to "te",
      "ml" to "ml", "mal" to "ml", "malayalam" to "ml",
      "kn" to "kn", "kan" to "kn", "kannada" to "kn",
      "mr" to "mr", "mar" to "mr", "marathi" to "mr",
      "gu" to "gu", "guj" to "gu", "gujarati" to "gu",
      "pa" to "pa", "pan" to "pa", "punjabi" to "pa",
      "ur" to "ur", "urd" to "ur", "urdu" to "ur",
      "ar" to "ar", "ara" to "ar", "arabic" to "ar",
      "fa" to "fa", "fas" to "fa", "per" to "fa", "persian" to "fa", "farsi" to "fa",
      "ja" to "ja", "jpn" to "ja", "japanese" to "ja",
      "ko" to "ko", "kor" to "ko", "korean" to "ko",
      "zh" to "zh", "zho" to "zh", "chi" to "zh", "cmn" to "zh", "yue" to "zh", "chinese" to "zh",
      "ru" to "ru", "rus" to "ru", "russian" to "ru",
      "tr" to "tr", "tur" to "tr", "turkish" to "tr",
      "nl" to "nl", "nld" to "nl", "dut" to "nl", "dutch" to "nl",
      "pl" to "pl", "pol" to "pl", "polish" to "pl",
      "id" to "id", "ind" to "id", "indonesian" to "id",
      "ms" to "ms", "msa" to "ms", "may" to "ms", "malay" to "ms",
      "vi" to "vi", "vie" to "vi", "vietnamese" to "vi",
      "th" to "th", "tha" to "th", "thai" to "th",
      "tl" to "tl", "tgl" to "tl", "fil" to "tl", "filipino" to "tl", "tagalog" to "tl",
      "sv" to "sv", "swe" to "sv", "swedish" to "sv",
      "no" to "no", "nor" to "no", "nob" to "no", "nno" to "no", "norwegian" to "no",
      "da" to "da", "dan" to "da", "danish" to "da",
      "fi" to "fi", "fin" to "fi", "finnish" to "fi",
      "el" to "el", "ell" to "el", "gre" to "el", "greek" to "el",
      "he" to "he", "heb" to "he", "iw" to "he", "hebrew" to "he",
      "cs" to "cs", "ces" to "cs", "cze" to "cs", "czech" to "cs",
      "hu" to "hu", "hun" to "hu", "hungarian" to "hu",
      "ro" to "ro", "ron" to "ro", "rum" to "ro", "romanian" to "ro",
      "uk" to "uk", "ukr" to "uk", "ukrainian" to "uk",
      "bg" to "bg", "bul" to "bg", "bulgarian" to "bg",
      "hr" to "hr", "hrv" to "hr", "croatian" to "hr",
      "sr" to "sr", "srp" to "sr", "serbian" to "sr",
      "sk" to "sk", "slk" to "sk", "slo" to "sk", "slovak" to "sk",
      "sl" to "sl", "slv" to "sl", "slovenian" to "sl",
      "ca" to "ca", "cat" to "ca", "catalan" to "ca",
      "si" to "si", "sin" to "si", "sinhala" to "si",
      "ne" to "ne", "nep" to "ne", "nepali" to "ne",
    )

  private val CANONICAL_DISPLAY_NAMES =
    mapOf(
      "en" to "English",
      "es" to "Spanish",
      "fr" to "French",
      "de" to "German",
      "it" to "Italian",
      "pt" to "Portuguese",
      "hi" to "Hindi",
      "bn" to "Bengali",
      "ta" to "Tamil",
      "te" to "Telugu",
      "ml" to "Malayalam",
      "kn" to "Kannada",
      "mr" to "Marathi",
      "gu" to "Gujarati",
      "pa" to "Punjabi",
      "ur" to "Urdu",
      "ar" to "Arabic",
      "fa" to "Persian",
      "ja" to "Japanese",
      "ko" to "Korean",
      "zh" to "Chinese",
      "ru" to "Russian",
      "tr" to "Turkish",
      "nl" to "Dutch",
      "pl" to "Polish",
      "id" to "Indonesian",
      "ms" to "Malay",
      "vi" to "Vietnamese",
      "th" to "Thai",
      "tl" to "Filipino",
      "sv" to "Swedish",
      "no" to "Norwegian",
      "da" to "Danish",
      "fi" to "Finnish",
      "el" to "Greek",
      "he" to "Hebrew",
      "cs" to "Czech",
      "hu" to "Hungarian",
      "ro" to "Romanian",
      "uk" to "Ukrainian",
      "bg" to "Bulgarian",
      "hr" to "Croatian",
      "sr" to "Serbian",
      "sk" to "Slovak",
      "sl" to "Slovenian",
      "ca" to "Catalan",
      "si" to "Sinhala",
      "ne" to "Nepali",
    )

  private val TRACKING_QUERY_PARAMS =
    setOf("utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "ref", "_")

  /**
   * Normalizes language codes and regional variants (e.g., `eng`, `en-US`, `en_GB`, `English (SDH)`)
   * into a single canonical language key (e.g., `en`).
   */
  fun normalizeSubtitleLanguageKey(raw: String?): String {
    val cleaned =
      raw
        ?.trim()
        ?.lowercase(Locale.ENGLISH)
        ?.replace('_', '-')
        ?.replace(Regex("""\s*\([^)]*\)"""), "")
        ?.replace(Regex("""\s*\[[^]]*]"""), "")
        ?.trim()
        .orEmpty()
    if (cleaned.isEmpty() || cleaned == "und" || cleaned == "unknown") return "und"

    ISO_TO_CANONICAL_KEY[cleaned]?.let { return it }

    // Strip regional/script suffixes (e.g. "en-us" -> "en", "eng-419" -> "en", "zh-hans" -> "zh")
    val primaryTag = cleaned.substringBefore('-').substringBefore(' ').trim()
    ISO_TO_CANONICAL_KEY[primaryTag]?.let { return it }

    // Match Locale display name if raw string was a full English name with qualifier
    val firstToken = cleaned.substringBefore('-').trim()
    if (firstToken.length in 2..3) {
      val locale = Locale.forLanguageTag(firstToken)
      val lang = locale.language.lowercase(Locale.ENGLISH)
      if (lang.isNotBlank() && lang != "und") {
        return ISO_TO_CANONICAL_KEY[lang] ?: lang
      }
    }
    return primaryTag.ifBlank { cleaned }
  }

  /**
   * Returns a single clean canonical display name for a language key or raw tag so regional
   * variants merge cleanly under one heading (e.g., `English`, `Bengali`, `Portuguese`).
   */
  fun canonicalLanguageDisplayName(rawLang: String?, fallbackLabel: String? = null): String {
    val key = normalizeSubtitleLanguageKey(rawLang?.takeIf { it.isNotBlank() } ?: fallbackLabel)
    CANONICAL_DISPLAY_NAMES[key]?.let { return it }
    if (key != "und") {
      val display = Locale.forLanguageTag(key).getDisplayLanguage(Locale.ENGLISH)
      if (display.isNotBlank() && !display.equals(key, ignoreCase = true) && !display.equals("und", ignoreCase = true)) {
        return display.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
      }
    }
    val fb = fallbackLabel?.trim()?.takeIf { it.isNotBlank() }
    if (fb != null) return fb
    return rawLang?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.ENGLISH) ?: "Unknown"
  }

  /**
   * Produces a stable normalized URL/hash key so duplicate entries pointing to the same subtitle
   * resource (differing only by case, fragment, trailing slash, or parameter order) collapse cleanly.
   */
  fun canonicalSubtitleUrlKey(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    return runCatching {
      val uri = URI(trimmed)
      val scheme = uri.scheme?.lowercase(Locale.ENGLISH).orEmpty()
      val host = uri.host?.lowercase(Locale.ENGLISH).orEmpty()
      val port = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
      val path = uri.rawPath?.trimEnd('/').orEmpty()
      val rawQuery = uri.rawQuery.orEmpty()
      val sortedQuery =
        rawQuery
          .split('&')
          .mapNotNull { pair ->
            val p = pair.trim()
            if (p.isEmpty()) return@mapNotNull null
            val k = p.substringBefore('=').lowercase(Locale.ENGLISH)
            if (k in TRACKING_QUERY_PARAMS) null else p
          }
          .sorted()
          .joinToString("&")
      val base = if (scheme.isNotEmpty() && host.isNotEmpty()) "$scheme://$host$port$path" else trimmed.substringBefore('#')
      if (sortedQuery.isNotEmpty()) "$base?$sortedQuery" else base
    }.getOrElse {
      trimmed.substringBefore('#').lowercase(Locale.ENGLISH)
    }
  }

  /**
   * Deduplicates addon subtitles by `(normalizedLanguage, addonName, urlOrHash)` and sorts by:
   * Preferred Language -> Secondary Preferred Language -> alphabetical language -> addon name.
   */
  fun deduplicateAndSortAddonSubtitles(
    items: List<AddonSubtitleOption>,
    preferredLanguage: String? = null,
    secondaryPreferredLanguage: String? = null,
  ): List<AddonSubtitleOption> {
    if (items.isEmpty()) return emptyList()
    val prefKey = preferredLanguage?.takeIf { it.isNotBlank() }?.let(::normalizeSubtitleLanguageKey)
    val secondaryKey =
      secondaryPreferredLanguage
        ?.takeIf { it.isNotBlank() }
        ?.let(::normalizeSubtitleLanguageKey)
        ?.takeIf { it != prefKey }

    val seenKeys = HashSet<String>(items.size)
    val deduped = ArrayList<AddonSubtitleOption>(items.size)
    for (item in items) {
      val normLang =
        normalizeSubtitleLanguageKey(
          item.langCode.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) } ?: item.langLabel
        )
      val normAddon = item.addonName.trim().lowercase(Locale.ENGLISH)
      val urlKey = canonicalSubtitleUrlKey(item.url)
      val compositeKey = "$normLang|$normAddon|$urlKey"
      if (!seenKeys.add(compositeKey)) continue
      val displayLabel = canonicalLanguageDisplayName(normLang, item.langLabel)
      deduped.add(
        item.copy(
          langCode = normLang,
          langLabel = displayLabel,
        )
      )
    }

    return deduped.sortedWith(
      compareBy<AddonSubtitleOption>(
        { item ->
          when (item.langCode) {
            prefKey -> 0
            secondaryKey -> 1
            else -> 2
          }
        },
        { it.langLabel.lowercase(Locale.ENGLISH) },
        { it.addonName.lowercase(Locale.ENGLISH) },
        { if (it.isVtt) 0 else 1 },
        { it.url },
      )
    )
  }

  /**
   * Groups deduplicated addon subtitles under canonical language headings, sorted:
   * Preferred Language -> Secondary Preferred Language -> alphabetical.
   */
  fun groupAddonSubtitles(
    items: List<AddonSubtitleOption>,
    preferredLanguage: String? = null,
    secondaryPreferredLanguage: String? = null,
  ): List<Pair<String, List<AddonSubtitleOption>>> {
    val deduped = deduplicateAndSortAddonSubtitles(items, preferredLanguage, secondaryPreferredLanguage)
    if (deduped.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<AddonSubtitleOption>>()
    for (item in deduped) {
      grouped.getOrPut(item.langLabel) { mutableListOf() }.add(item)
    }
    return grouped.entries.map { it.key to it.value }
  }

  /**
   * Merges stream/embedded subtitle tracks with loaded external/addon/local subtitle tracks
   * without ever dropping, overwriting, or re-counting embedded tracks.
   */
  fun mergeStreamAndAddonSubtitles(
    embeddedTracks: List<SubtitleTrackOption>,
    externalTracks: List<SubtitleTrackOption>,
  ): List<SubtitleTrackOption> {
    val safeEmbedded = embeddedTracks.filter { !it.isExternal }
    if (externalTracks.isEmpty()) return safeEmbedded

    val seenExternalIds = HashSet<String>()
    val seenExternalUrls = HashSet<String>()
    val safeExternal = ArrayList<SubtitleTrackOption>(externalTracks.size)
    for (track in externalTracks) {
      if (!track.isExternal) continue
      val urlKey = track.externalUrl?.trim()?.takeIf { it.isNotEmpty() }?.let(::canonicalSubtitleUrlKey)
      val idAdded = seenExternalIds.add(track.id)
      val urlUnique = urlKey == null || seenExternalUrls.add(urlKey)
      if (idAdded && urlUnique) {
        safeExternal.add(track)
      }
    }
    return safeEmbedded + safeExternal
  }

  /**
   * Returns true if [trackId] belongs to an external/addon/local subtitle track.
   */
  fun isExternalTrackId(trackId: String?): Boolean {
    if (trackId.isNullOrBlank()) return false
    return trackId.startsWith("ext:") ||
      trackId.startsWith("local:") ||
      trackId.startsWith("addon:")
  }
}
