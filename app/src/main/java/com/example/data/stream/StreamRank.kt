package com.example.data.stream

import android.media.MediaCodecList
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

/**
 * Memoized, hardware-decoder-aware stream ranking, torrent btih dedupe key extractor,
 * and early-exit `isGood()` evaluator.
 *
 * All regexes are precompiled as `private val` on the object. Zero `ui/` imports.
 */
object StreamRank {

  data class Info(
    val sizeGb: Double? = null,
    val seeds: Int? = null,
    val hls: Boolean = false,
    val cam: Boolean = false,
    val remux: Boolean = false,
    val av1: Boolean = false,
    val hevc: Boolean = false,
    val avc: Boolean = false,
    val dolbyVision: Boolean = false,
    val hdr: Boolean = false,
    val debrid: Boolean = false,
    val multiAudio: Boolean = false,
    val webDl: Boolean = false,
  )

  private const val MAX_INFO_CACHE = 2_000

  private val BTIH_REGEX = Regex("""btih:([a-fA-F0-9]{32,40}|[a-zA-Z2-7]{32})""", RegexOption.IGNORE_CASE)
  private val RESOLUTION_REGEX = Regex("""(2160|1440|1080|720|576|480|360)p|\b(4k|uhd)\b""", RegexOption.IGNORE_CASE)
  private val SIZE_REGEX = Regex("""\b(\d+(?:[.,]\d+)?)\s*(tb|gb|mb)\b(?!ps)""", RegexOption.IGNORE_CASE)
  private val SEEDS_REGEX = Regex("""(?:👤|seeds?|seeders?|s:)\s*[:=]?\s*(\d{1,5})\b|\b(\d{1,5})\s*(?:seeds?|seeders?)\b""", RegexOption.IGNORE_CASE)
  private val HLS_REGEX = Regex("""\.m3u8\b|/hls/|\bhls\b""", RegexOption.IGNORE_CASE)
  private val CAM_REGEX = Regex("""\b(cam|camrip|hdcam|ts|telesync|hdts|scr|screener|sample)\b""", RegexOption.IGNORE_CASE)
  private val REMUX_REGEX = Regex("""\bremux\b""", RegexOption.IGNORE_CASE)
  private val AV1_REGEX = Regex("""\bav1\b""", RegexOption.IGNORE_CASE)
  private val HEVC_REGEX = Regex("""\b(hevc|x265|h\.?265)\b""", RegexOption.IGNORE_CASE)
  private val AVC_REGEX = Regex("""\b(avc|x264|h\.?264)\b""", RegexOption.IGNORE_CASE)
  private val DV_REGEX = Regex("""\b(dolby[\s.\-_]*vision|dovi|dv)\b""", RegexOption.IGNORE_CASE)
  private val HDR_REGEX = Regex("""\b(hdr10\+?|hdr|hlg)\b""", RegexOption.IGNORE_CASE)
  private val DEBRID_REGEX = Regex("""\[(rd|pm|ad|tb|dl)\+]|\bcached\b|\bdebrid\b""", RegexOption.IGNORE_CASE)
  private val MULTI_AUDIO_REGEX = Regex("""\b(multi[\s.\-_]*audio|dual[\s.\-_]*audio|multi[\s.\-_]*lang)\b""", RegexOption.IGNORE_CASE)
  private val WEBDL_REGEX = Regex("""\bweb[\s.\-_]*dl\b|\bwebrip\b""", RegexOption.IGNORE_CASE)
  private val ATMOS_REGEX = Regex("""\b(dolby[\s.\-_]*atmos|atmos)\b""", RegexOption.IGNORE_CASE)
  private val TRACKING_PARAM_KEYS =
    setOf(
      "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
      "fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid",
      "ref", "ref_src", "ref_url", "_ga", "_gl", "igsh", "si",
    )
  private val AUDIO_LANG_MATCHERS: List<Pair<Regex, String>> = listOf(
    Regex("""\b(hindi|hin)\b""", RegexOption.IGNORE_CASE) to "Hindi",
    Regex("""\b(english|eng)\b""", RegexOption.IGNORE_CASE) to "English",
    Regex("""\b(tamil|tam)\b""", RegexOption.IGNORE_CASE) to "Tamil",
    Regex("""\b(telugu|tel)\b""", RegexOption.IGNORE_CASE) to "Telugu",
    Regex("""\b(malayalam|mal)\b""", RegexOption.IGNORE_CASE) to "Malayalam",
    Regex("""\b(kannada|kan)\b""", RegexOption.IGNORE_CASE) to "Kannada",
    Regex("""\b(punjabi|pun)\b""", RegexOption.IGNORE_CASE) to "Punjabi",
    Regex("""\b(bengali|ben)\b""", RegexOption.IGNORE_CASE) to "Bengali",
    Regex("""\b(marathi|mar)\b""", RegexOption.IGNORE_CASE) to "Marathi",
    Regex("""\b(gujarati|guj)\b""", RegexOption.IGNORE_CASE) to "Gujarati",
    Regex("""\b(japanese|jpn|jap)\b""", RegexOption.IGNORE_CASE) to "Japanese",
    Regex("""\b(korean|kor)\b""", RegexOption.IGNORE_CASE) to "Korean",
    Regex("""\b(spanish|spa|esp)\b""", RegexOption.IGNORE_CASE) to "Spanish",
    Regex("""\b(french|fre|fra)\b""", RegexOption.IGNORE_CASE) to "French",
    Regex("""\b(german|ger|deu)\b""", RegexOption.IGNORE_CASE) to "German",
    Regex("""\b(italian|ita)\b""", RegexOption.IGNORE_CASE) to "Italian",
  )
  private val GROUP_LANG_PARENS_REGEX =
    Regex(
      """\s*\(\s*(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Dual\s*Audio|Multi|Dub|Sub|Org|[A-Z]{2,3})\s*\)""",
      RegexOption.IGNORE_CASE,
    )
  private val GROUP_TRAILING_QUALITY_REGEX =
    Regex("""[\s\-|·•:]*(\(\s*|\[\s*)?(?:2160p|4k|uhd|1440p|1080p|fhd|720p|480p|360p)(\s*\)|\s*\])?\s*$""", RegexOption.IGNORE_CASE)
  private val GROUP_TRAILING_LANG_REGEX =
    Regex(
      """[\s\-|·•:]+(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Spanish|French|German|Italian|Dual\s*Audio|Multi(?:\s*Audio)?|Original)\s*$""",
      RegexOption.IGNORE_CASE,
    )
  private val MULTI_SPACE_REGEX = Regex("""\s+""")

  private val infoCache = ConcurrentHashMap<String, Info>()

  @Volatile internal var hwHevcOverride: Boolean? = null
  @Volatile internal var hwAv1Override: Boolean? = null

  private val hwHevcDetected: Boolean by lazy { hasHardwareDecoder("video/hevc") }
  private val hwAv1Detected: Boolean by lazy { hasHardwareDecoder("video/av01") }

  val hwHevc: Boolean get() = hwHevcOverride ?: hwHevcDetected
  val hwAv1: Boolean get() = hwAv1Override ?: hwAv1Detected

  private fun hasHardwareDecoder(mime: String): Boolean =
    runCatching {
      val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
      list.any { info ->
        !info.isEncoder &&
          info.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
          (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || info.isHardwareAccelerated)
      }
    }.getOrDefault(false)

  fun resolutionOf(text: String): Int =
    runCatching {
      val match = RESOLUTION_REGEX.find(text) ?: return@runCatching 0
      val num = match.groupValues[1]
      if (num.isNotEmpty()) return@runCatching num.toIntOrNull() ?: 0
      when (match.groupValues[2].lowercase()) {
        "4k", "uhd" -> 2160
        else -> 0
      }
    }.getOrDefault(0)

  fun hashOf(url: String): String? {
    val trimmed = url.trim()
    if (!trimmed.startsWith("magnet:", ignoreCase = true)) return null
    val match = BTIH_REGEX.find(trimmed) ?: return null
    return "btih:${match.groupValues[1].lowercase()}"
  }

  /**
   * Normalizes an HTTP(S) or magnet URL for deduplication: trims trailing slashes on the path
   * and strips irrelevant tracking query parameters while keeping functional playback params.
   */
  fun normalizeUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    hashOf(trimmed)?.let { return it }
    val fragmentStripped = trimmed.substringBefore('#')
    val qIdx = fragmentStripped.indexOf('?')
    val base = (if (qIdx >= 0) fragmentStripped.substring(0, qIdx) else fragmentStripped).trimEnd('/')
    val normalizedBase =
      runCatching {
        val schemeSep = base.indexOf("://")
        if (schemeSep <= 0) return@runCatching base
        val scheme = base.substring(0, schemeSep).lowercase()
        val afterScheme = base.substring(schemeSep + 3)
        val slashIdx = afterScheme.indexOf('/')
        val host = (if (slashIdx >= 0) afterScheme.substring(0, slashIdx) else afterScheme).lowercase()
        val path = (if (slashIdx >= 0) afterScheme.substring(slashIdx) else "").trimEnd('/')
        "$scheme://$host$path"
      }.getOrDefault(base)
    if (qIdx < 0) return normalizedBase
    val query = fragmentStripped.substring(qIdx + 1)
    if (query.isBlank()) return normalizedBase
    val kept =
      query.split('&')
        .filter { part ->
          if (part.isBlank()) return@filter false
          val key = part.substringBefore('=').lowercase()
          key !in TRACKING_PARAM_KEYS && !key.startsWith("utm_")
        }
        .sorted()
    return if (kept.isEmpty()) normalizedBase else "$normalizedBase?${kept.joinToString("&")}"
  }

  /**
   * Unified deduplication key:
   * - Torrents (`magnet:`): `btih:<hash>`
   * - Playable HTTP/HTTPS/other streams: exact trimmed URL (never strips or reorders query params).
   */
  fun dedupeKey(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    return hashOf(trimmed) ?: trimmed
  }

  /** Scores metadata richness so deduplication keeps the most informative duplicate link. */
  fun richnessScore(s: Stream): Int {
    val meta = info(s)
    val hay = "${s.name} ${s.title}"
    var score = 0
    if (meta.sizeGb != null) score += 20
    if (s.quality > 0) score += 10
    score += s.subtitles.size.coerceAtMost(5) * 4
    score += AUDIO_LANG_MATCHERS.count { (regex, _) -> regex.containsMatchIn(hay) } * 5
    if (meta.multiAudio) score += 3
    if (meta.hevc || meta.avc || meta.av1) score += 3
    if (meta.hdr || meta.dolbyVision) score += 3
    if (meta.webDl) score += 2
    if (ATMOS_REGEX.containsMatchIn(hay)) score += 2
    if (s.headers.isNotEmpty()) score += 2
    if (!s.sourceLogoUrl.isNullOrBlank()) score += 1
    score += (s.title.trim().length / 20).coerceAtMost(4)
    return score
  }

  /**
   * Collapses streams sharing the same normalized URL or `btih:` torrent hash.
   * When duplicates come from the same provider (or collide globally), keeps the richer-metadata entry.
   */
  fun dedupeStreams(streams: List<Stream>): List<Stream> {
    if (streams.size <= 1) return streams
    val byKey = LinkedHashMap<String, Stream>(streams.size)
    for (s in streams) {
      if (s.url.isBlank()) continue
      val key = dedupeKey(s.url)
      val existing = byKey[key]
      if (existing == null || richnessScore(s) > richnessScore(existing)) {
        byKey[key] = s
      }
    }
    return byKey.values.toList()
  }

  fun qualityLabelOf(quality: Int): String =
    when {
      quality >= 2160 -> "4K"
      quality >= 1440 -> "1440p"
      quality >= 1080 -> "1080p"
      quality >= 720 -> "720p"
      quality >= 480 -> "480p"
      quality >= 360 -> "360p"
      else -> "Auto"
    }

  fun sizeLabelOf(s: Stream): String? =
    runCatching {
      SIZE_REGEX.find("${s.name} ${s.title}")?.let { m ->
        val num = m.groupValues[1].replace(',', '.')
        val unit = m.groupValues[2].uppercase()
        "$num $unit"
      }
    }.getOrNull()

  fun audioTagsOf(s: Stream): List<String> =
    runCatching {
      val hay = "${s.name} ${s.title}"
      val langs =
        AUDIO_LANG_MATCHERS.mapNotNull { (regex, label) ->
          runCatching { if (regex.containsMatchIn(hay)) label else null }.getOrNull()
        }.distinct()
      if (langs.isNotEmpty()) langs
      else if (MULTI_AUDIO_REGEX.containsMatchIn(hay)) listOf("Multi")
      else emptyList()
    }.getOrDefault(emptyList())

  /** Strips parenthesized language/audio tags and trailing quality tokens to produce a stable grouping title. */
  fun stripBaseTitle(rawName: String, fallback: String): String {
    var result =
      rawName.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    if (result.isEmpty()) return fallback
    var prev: String
    do {
      prev = result
      result = GROUP_LANG_PARENS_REGEX.replace(result, "")
      result = GROUP_TRAILING_QUALITY_REGEX.replace(result, "")
      val withoutTrailingLang = GROUP_TRAILING_LANG_REGEX.replace(result, "").trim(' ', '-', '|', '·', '•', ':')
      if (withoutTrailingLang.length >= 3) {
        result = withoutTrailingLang
      }
      result = MULTI_SPACE_REGEX.replace(result, " ").trim(' ', '-', '|', '·', '•', ':')
    } while (result != prev && result.isNotEmpty())
    return result.ifBlank { fallback }
  }

  /** Groups deduplicated [Stream] entries into provider/release [GroupedStreamCard] records. */
  fun groupStreams(streams: List<Stream>): List<GroupedStreamCard> {
    val clean = dedupeStreams(streams)
    if (clean.isEmpty()) return emptyList()
    val buckets = LinkedHashMap<String, MutableList<Stream>>()
    val displayTitles = LinkedHashMap<String, String>()
    for (s in clean) {
      val addonClean = s.addon.trim().ifBlank { "Stream" }
      val baseTitle = stripBaseTitle(s.name, addonClean)
      val groupKey = "${s.addon}|${baseTitle.lowercase().trim()}"
      buckets.getOrPut(groupKey) { mutableListOf() }.add(s)
      displayTitles.putIfAbsent(groupKey, baseTitle)
    }
    return buckets.entries.map { (groupKey, items) ->
      val variants =
        items.map { s ->
          val q = if (s.quality > 0) s.quality else resolutionOf("${s.name} ${s.title} ${s.url}")
          StreamVariant(
            stream = s,
            quality = q,
            qualityLabel = qualityLabelOf(q),
            audioTags = audioTagsOf(s),
            sizeLabel = sizeLabelOf(s),
          )
        }.sortedWith(
          compareByDescending<StreamVariant> { it.quality }
            .thenByDescending { info(it.stream).sizeGb ?: -1.0 }
            .thenBy { it.audioTags.firstOrNull().orEmpty() }
        )
      val first = variants.first()
      val badges =
        buildList {
          variants.forEach { v ->
            val m = info(v.stream)
            val hay = "${v.stream.name} ${v.stream.title}"
            if (m.dolbyVision) add("Dolby Vision")
            if (m.hdr) add("HDR")
            if (m.av1) add("AV1")
            if (m.hevc) add("HEVC")
            if (m.avc) add("H.264")
            if (ATMOS_REGEX.containsMatchIn(hay)) add("Atmos")
            if (m.webDl) add("WEB-DL")
            if (m.hls) add("HLS")
          }
        }.distinctBy { it.lowercase() }
      GroupedStreamCard(
        groupKey = groupKey,
        addon = first.stream.addon.ifBlank { "Stream" },
        displayTitle = displayTitles[groupKey] ?: stripBaseTitle(first.stream.name, first.stream.addon),
        variants = variants,
        qualities = variants.map { it.quality }.distinct().sortedDescending(),
        audioOptions = variants.flatMap { it.audioTags }.distinctBy { it.lowercase() },
        metaBadges = badges,
      )
    }
  }

  fun info(s: Stream): Info {
    val cacheKey = s.url.ifBlank { "${s.addon}|${s.name}|${s.title}" }
    infoCache[cacheKey]?.let { return it }
    val hay = "${s.name} ${s.title} ${s.url}"
    val parsedSizeGb =
      SIZE_REGEX.find(hay)?.let { m ->
        val num = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@let null
        when (m.groupValues[2].lowercase()) {
          "tb" -> num * 1024.0
          "gb" -> num
          "mb" -> num / 1024.0
          else -> null
        }
      }
    val parsedSeeds =
      SEEDS_REGEX.find(hay)?.let { m ->
        m.groupValues[1].takeIf { it.isNotEmpty() }?.toIntOrNull()
          ?: m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
      }
    val computed =
      Info(
        sizeGb = parsedSizeGb,
        seeds = parsedSeeds,
        hls = HLS_REGEX.containsMatchIn(hay),
        cam = CAM_REGEX.containsMatchIn(hay),
        remux = REMUX_REGEX.containsMatchIn(hay),
        av1 = AV1_REGEX.containsMatchIn(hay),
        hevc = HEVC_REGEX.containsMatchIn(hay),
        avc = AVC_REGEX.containsMatchIn(hay),
        dolbyVision = DV_REGEX.containsMatchIn(hay),
        hdr = HDR_REGEX.containsMatchIn(hay),
        debrid = DEBRID_REGEX.containsMatchIn(hay),
        multiAudio = MULTI_AUDIO_REGEX.containsMatchIn(hay),
        webDl = WEBDL_REGEX.containsMatchIn(hay),
      )
    if (infoCache.size >= MAX_INFO_CACHE) {
      infoCache.clear()
    }
    infoCache[cacheKey] = computed
    return computed
  }

  fun qualityPoints(q: Int): Int =
    when (q) {
      2160 -> 40
      1440 -> 36
      1080 -> 32
      720 -> 22
      480 -> 12
      0 -> 14
      else -> 4
    }

  fun score(s: Stream, opts: RankOpts = RankOpts()): Int {
    if (s.external) return -1_000_000

    val meta = info(s)
    val effectiveQ = if (s.quality == 0 && meta.hls) 720 else s.quality

    var score =
      if (opts.preferredQuality > 0 && effectiveQ > opts.preferredQuality) {
        qualityPoints(opts.preferredQuality) - 8
      } else {
        qualityPoints(effectiveQ)
      }

    // Transport
    score +=
      when {
        !s.torrent && !meta.hls -> 60
        !s.torrent && meta.hls -> 56
        !opts.autoTorrents -> -500
        else -> {
          val seedBonus = if (meta.seeds == null) 6 else minOf(meta.seeds, 180) / 6
          val lowSeedPenalty = if (meta.seeds != null && meta.seeds <= 2) -40 else 0
          20 + seedBonus + lowSeedPenalty
        }
      }

    // Quality / codec / release modifiers
    if (meta.cam) score -= 400
    if (meta.remux || (meta.sizeGb != null && meta.sizeGb > 30.0)) score -= 14
    if (meta.sizeGb != null && meta.sizeGb > 12.0 && effectiveQ in 1..1080) score -= 8
    if (meta.av1 && !hwAv1) score -= 30
    if (meta.hevc && !hwHevc) score -= 15
    if (meta.dolbyVision) score -= 5
    if (meta.hdr) score -= 2
    if (meta.avc) score += 4
    if (meta.debrid) score += 6
    if (meta.multiAudio) score += 2
    if (meta.webDl) score += 1

    // Source health & link status
    val rec = SourceHealth.record(s.addon)
    score += minOf(rec.plays, 5) * 2
    score += minOf(rec.playFails, 4) * -10
    score +=
      when {
        rec.avgMs > 8_000L -> -6
        rec.avgMs > 4_000L -> -3
        else -> 0
      }
    if (SourceHealth.isSkippable(s.addon)) score -= 120
    if (SourceHealth.isBad(s.url)) score -= 1_000

    return score
  }

  fun rank(streams: List<Stream>, opts: RankOpts = RankOpts()): List<Stream> {
    if (streams.size <= 1) return streams
    return streams
      .mapIndexed { i, s -> Triple(score(s, opts), i, s) }
      .sortedWith(compareByDescending<Triple<Int, Int, Stream>> { it.first }.thenBy { it.second })
      .map { it.third }
  }

  fun isGood(s: Stream, opts: RankOpts = RankOpts()): Boolean {
    if (
      s.external ||
      s.torrent ||
      SourceHealth.isBad(s.url) ||
      SourceHealth.isSkippable(s.addon) ||
      info(s).cam
    ) {
      return false
    }
    val target = if (opts.preferredQuality > 0) minOf(opts.preferredQuality, 1080) else 1080
    return s.quality >= target || (s.quality == 0 && info(s).hls && target <= 1080)
  }

  fun clearCache() {
    infoCache.clear()
  }
}
