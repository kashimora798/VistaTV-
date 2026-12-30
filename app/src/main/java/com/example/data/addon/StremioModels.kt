package com.example.data.addon

import com.example.data.stream.Stream
import com.example.data.stream.StreamRank
import com.example.data.stream.SubtitleTrack
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import java.lang.reflect.Type
import java.net.URLEncoder

data class StremioResourceEntry(
  val name: String,
  val types: List<String> = emptyList(),
  val idPrefixes: List<String>? = null,
)

class StremioResourcesDeserializer : JsonDeserializer<List<StremioResourceEntry>> {
  override fun deserialize(
    json: JsonElement?,
    typeOfT: Type?,
    context: JsonDeserializationContext?,
  ): List<StremioResourceEntry> {
    if (json == null || !json.isJsonArray) return emptyList()
    val result = mutableListOf<StremioResourceEntry>()
    for (el in json.asJsonArray) {
      when {
        el.isJsonPrimitive && el.asJsonPrimitive.isString -> {
          val name = el.asString.trim()
          if (name.isNotEmpty()) {
            result.add(StremioResourceEntry(name = name))
          }
        }
        el.isJsonObject -> {
          val obj = el.asJsonObject
          val name = obj.get("name")?.asString?.trim().orEmpty()
          if (name.isNotEmpty()) {
            val types =
              obj.getAsJsonArray("types")
                ?.mapNotNull { t -> if (t.isJsonPrimitive) t.asString.trim().takeIf { it.isNotEmpty() } else null }
                .orEmpty()
            val prefixes =
              obj.getAsJsonArray("idPrefixes")
                ?.mapNotNull { p -> if (p.isJsonPrimitive) p.asString.trim().takeIf { it.isNotEmpty() } else null }
            result.add(StremioResourceEntry(name = name, types = types, idPrefixes = prefixes))
          }
        }
      }
    }
    return result
  }
}

data class StremioManifestBehaviorHints(
  @SerializedName("configurable") val configurable: Boolean = false,
  @SerializedName("configurationRequired") val configurationRequired: Boolean = false,
)

data class StremioManifest(
  @SerializedName("id") val id: String = "",
  @SerializedName("name") val name: String = "",
  @SerializedName("version") val version: String = "",
  @SerializedName("description") val description: String? = null,
  @SerializedName("logo") val logo: String? = null,
  @SerializedName("icon") val icon: String? = null,
  @JsonAdapter(StremioResourcesDeserializer::class)
  @SerializedName("resources")
  val resources: List<StremioResourceEntry> = emptyList(),
  @SerializedName("types") val types: List<String> = emptyList(),
  @SerializedName("idPrefixes") val idPrefixes: List<String>? = null,
  @SerializedName("catalogs") val catalogs: List<StremioCatalog> = emptyList(),
  @SerializedName("behaviorHints") val behaviorHints: StremioManifestBehaviorHints? = null,
) {
  /**
   * Capability router checking both object-form and string-form `resources[]`,
   * falling back to top-level `types` and `idPrefixes`.
   * Never matches a `tt`-only addon against anime IDs (`mal:`, `anilist:`, `kitsu:`).
   */
  fun supports(resource: String, type: String? = null, id: String? = null): Boolean {
    val targetRes = resource.trim().lowercase()
    val matchedEntries =
      if (resources.isEmpty()) {
        // Legacy manifests omitting `resources` are only assumed to serve streams when they have no catalog-only hint
        if (targetRes == "stream") emptyList() else return false
      } else {
        resources.filter { entry ->
          val r = entry.name.trim().lowercase()
          r == targetRes ||
            (targetRes == "subtitles" && r == "subtitle")
        }
      }

    if (resources.isNotEmpty() && matchedEntries.isEmpty()) return false

    fun typeMatches(allowedTypes: List<String>, rawTarget: String): Boolean {
      if (allowedTypes.isEmpty()) return true
      val normalizedTarget =
        when (rawTarget.trim().lowercase()) {
          "show" -> "series"
          "film" -> "movie"
          else -> rawTarget.trim().lowercase()
        }
      return allowedTypes.any { rawType ->
        val t = rawType.trim().lowercase()
        t == normalizedTarget ||
          (normalizedTarget == "series" && t in setOf("anime", "show")) ||
          (normalizedTarget == "movie" && t in setOf("film", "anime"))
      }
    }

    fun prefixMatches(allowedPrefixes: List<String>?, rawId: String): Boolean {
      if (allowedPrefixes.isNullOrEmpty()) return true
      val cleanId = rawId.trim().lowercase()
      if (cleanId.isEmpty()) return true
      val isAnimeId =
        cleanId.startsWith("mal:") ||
          cleanId.startsWith("anilist:") ||
          cleanId.startsWith("kitsu:")
      if (isAnimeId && allowedPrefixes.all { it.trim().lowercase() == "tt" }) {
        return false
      }
      return allowedPrefixes.any { prefix ->
        val p = prefix.trim().lowercase()
        p.isNotEmpty() && cleanId.startsWith(p)
      }
    }

    if (matchedEntries.isEmpty()) {
      val typeOk = type.isNullOrBlank() || typeMatches(types, type)
      val idOk = id.isNullOrBlank() || prefixMatches(idPrefixes, id)
      return typeOk && idOk
    }

    return matchedEntries.any { entry ->
      val effectiveTypes = entry.types.ifEmpty { types }
      val effectivePrefixes = entry.idPrefixes ?: idPrefixes
      val typeOk = type.isNullOrBlank() || typeMatches(effectiveTypes, type)
      val idOk = id.isNullOrBlank() || prefixMatches(effectivePrefixes, id)
      typeOk && idOk
    }
  }

  fun supportsStreamResource(mediaType: String? = null, id: String? = null): Boolean =
    supports(resource = "stream", type = mediaType, id = id)

  fun supportsCatalogResource(): Boolean {
    if (catalogs.isNotEmpty()) return true
    return resources.any { it.name.equals("catalog", ignoreCase = true) }
  }

  fun supportsSubtitlesResource(mediaType: String? = null): Boolean {
    if (resources.isEmpty()) return false
    val subEntries =
      resources.filter {
        it.name.equals("subtitles", ignoreCase = true) ||
          it.name.equals("subtitle", ignoreCase = true)
      }
    if (subEntries.isEmpty()) return false
    if (mediaType.isNullOrBlank()) return true
    val normalizedTarget =
      when (val raw = mediaType.trim().lowercase()) {
        "tv", "show" -> "series"
        "film" -> "movie"
        else -> raw
      }
    return subEntries.any { entry ->
      entry.types.isEmpty() ||
        entry.types.any { rawType ->
          val t = rawType.trim().lowercase()
          t == normalizedTarget ||
            (normalizedTarget == "series" && t in setOf("tv", "anime", "show")) ||
            (normalizedTarget == "movie" && t in setOf("film", "anime"))
        }
    }
  }
}

data class StremioSubtitleItem(
  @SerializedName("id") val id: String? = null,
  @SerializedName("url") val url: String? = null,
  @SerializedName("lang") val lang: String? = null,
  @SerializedName("title") val title: String? = null,
  @SerializedName("name") val name: String? = null,
  @SerializedName("filename") val filename: String? = null,
  @SerializedName("downloads") val downloads: Long? = null,
  @SerializedName("hearing_impaired") val hearingImpaired: Boolean? = null,
)

data class StremioSubtitlesResponse(
  @SerializedName("subtitles") val subtitles: List<StremioSubtitleItem> = emptyList(),
)

data class StremioCatalog(
  @SerializedName("id") val id: String = "",
  @SerializedName("type") val type: String = "",
  @SerializedName("name") val name: String = "",
  @SerializedName("extra") val extra: List<StremioCatalogExtra> = emptyList(),
)

data class StremioCatalogExtra(
  @SerializedName("name") val name: String = "",
  @SerializedName("isRequired") val isRequired: Boolean = false,
  @SerializedName("options") val options: List<String>? = null,
)

data class StremioCatalogResponse(
  @SerializedName("metas") val metas: List<StremioMeta> = emptyList(),
)

data class StremioMeta(
  @SerializedName("id") val id: String = "",
  @SerializedName("type") val type: String? = null,
  @SerializedName("name") val name: String = "",
  @SerializedName("title") val title: String? = null,
  @SerializedName("originalTitle") val originalTitle: String? = null,
  @SerializedName("slug") val slug: String? = null,
  @SerializedName("poster") val poster: String? = null,
  @SerializedName("logo") val logo: String? = null,
  @SerializedName("background") val background: String? = null,
  @SerializedName("thumbnail") val thumbnail: String? = null,
  @SerializedName("genres") val genres: List<String>? = null,
  @SerializedName("description") val description: String? = null,
  @SerializedName("releaseInfo") val releaseInfo: String? = null,
  @SerializedName("imdbRating") val imdbRating: String? = null,
  @SerializedName("channelNumber") val channelNumber: Int? = null,
) {
  fun resolvedDisplayName(): String {
    name.trim().takeIf { it.isNotBlank() }?.let { return it }
    title?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    originalTitle?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    slug?.trim()?.takeIf { it.isNotBlank() }?.let { rawSlug ->
      val humanized = rawSlug.replace('-', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
      if (humanized.isNotBlank()) return humanized
    }
    return ""
  }
}

data class StremioStreamsResponse(
  @SerializedName("streams") val streams: List<StremioStream> = emptyList(),
)

data class StremioStreamSubtitle(
  @SerializedName("id") val id: String? = null,
  @SerializedName("url") val url: String? = null,
  @SerializedName("lang") val lang: String? = null,
  @SerializedName("label") val label: String? = null,
)

data class StremioStream(
  @SerializedName("name") val name: String? = null,
  @SerializedName("title") val title: String? = null,
  @SerializedName("description") val description: String? = null,
  @SerializedName("url") val url: String? = null,
  @SerializedName("externalUrl") val externalUrl: String? = null,
  @SerializedName("ytId") val ytId: String? = null,
  @SerializedName("infoHash") val infoHash: String? = null,
  @SerializedName("fileIdx") val fileIdx: Int? = null,
  @SerializedName("sources") val sources: List<String>? = null,
  @SerializedName("subtitles") val subtitles: List<StremioStreamSubtitle>? = null,
  @SerializedName("behaviorHints") val behaviorHints: StremioBehaviorHints? = null,
)

data class StremioBehaviorHints(
  @SerializedName("proxyHeaders") val proxyHeaders: StremioProxyHeaders? = null,
  @SerializedName("headers") val headers: Map<String, String>? = null,
  @SerializedName("filename") val filename: String? = null,
  @SerializedName("bingeGroup") val bingeGroup: String? = null,
)

data class StremioProxyHeaders(
  @SerializedName("request") val request: Map<String, String>? = null,
)

data class ResolvedStream(
  val label: String,
  val subtitle: String,
  val url: String,
  val headers: Map<String, String>,
  val addonKey: String = "",
  val subtitles: List<SubtitleTrack> = emptyList(),
  val quality: Int = 0,
  val torrent: Boolean = false,
  val fileIdx: Int? = null,
  val external: Boolean = false,
  val bingeGroup: String? = null,
) {
  fun toUnifiedStream(fallbackAddon: String = ""): Stream =
    Stream(
      addon = addonKey.ifBlank { fallbackAddon }.ifBlank { label },
      name = label,
      title = subtitle,
      url = url,
      headers = headers,
      external = external,
      subtitles = subtitles,
      quality = if (quality > 0) quality else StreamRank.resolutionOf("$label $subtitle $url"),
      torrent = torrent,
      fileIdx = fileIdx,
      bingeGroup = bingeGroup,
    )
}

/**
 * Normalizes season/episode tuples from Stremio video IDs.
 * For `kitsu:`, `mal:`, or `anilist:` IDs ending in `:<entry>:<episode>`, returns `1 to episode`
 * because the first segment represents franchise entry/cour rather than a season number.
 */
fun seasonEpisodeOf(videoId: String): Pair<Int, Int>? {
  val clean = videoId.trim()
  if (clean.isEmpty()) return null
  val parts = clean.split(':')
  if (parts.size < 2) return null
  val isAnimePrefix =
    clean.startsWith("kitsu:", ignoreCase = true) ||
      clean.startsWith("mal:", ignoreCase = true) ||
      clean.startsWith("anilist:", ignoreCase = true)
  return if (isAnimePrefix) {
    val ep = parts.lastOrNull()?.toIntOrNull() ?: return null
    if (ep > 0) 1 to ep else null
  } else if (parts.size >= 3) {
    val season = parts[parts.size - 2].toIntOrNull() ?: return null
    val ep = parts.last().toIntOrNull() ?: return null
    if (season >= 0 && ep >= 0) season to ep else null
  } else {
    null
  }
}

fun buildMagnetFromInfoHash(
  infoHash: String,
  displayName: String? = null,
  sources: List<String>? = null,
): String? {
  val cleanHash = infoHash.trim().lowercase()
  if (cleanHash.length < 32) return null
  val sb = StringBuilder("magnet:?xt=urn:btih:").append(cleanHash)
  if (!displayName.isNullOrBlank()) {
    val encoded = runCatching { URLEncoder.encode(displayName.trim(), "UTF-8").replace("+", "%20") }.getOrDefault(displayName.trim())
    sb.append("&dn=").append(encoded)
  }
  sources.orEmpty()
    .asSequence()
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .map { src -> if (src.startsWith("tracker:", ignoreCase = true)) src.substringAfter(':') else src }
    .filter { it.startsWith("udp://", true) || it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("wss://", true) }
    .distinct()
    .take(25)
    .forEach { tracker ->
      val encoded = runCatching { URLEncoder.encode(tracker, "UTF-8") }.getOrDefault(tracker)
      sb.append("&tr=").append(encoded)
    }
  return sb.toString()
}

sealed interface AddonConnectionState {
  data object Idle : AddonConnectionState
  data class Loading(val message: String = "Connecting to addon…") : AddonConnectionState
  data class ProfileRequired(val portalUrl: String, val message: String) : AddonConnectionState
  data class Connected(
    val addonName: String,
    val addonVersion: String,
    val catalogCount: Int,
    val channelCount: Int,
    val note: String? = null,
    val logoUrl: String? = null,
  ) : AddonConnectionState
  data class Error(val message: String) : AddonConnectionState
}

object CncVerseDefaults {
  const val DEFAULT_MANIFEST_URL = "https://cncverse.dpdns.org/manifest.json"
  const val DEFAULT_PORTAL_URL = "https://cncverse.dpdns.org/"

  fun isPortalUrlMissingProfile(url: String): Boolean {
    val clean = url.trim().lowercase().substringBefore('?').substringBefore('#')
    if (!clean.contains("cncverse.dpdns.org")) return false
    return !clean.contains("/u/")
  }

  fun isLiveTvCatalog(catalog: StremioCatalog): Boolean {
    val typeLower = catalog.type.trim().lowercase()
    if (typeLower in setOf("tv", "live", "channel", "channels")) return true
    val haystack = "${catalog.id} ${catalog.name}".lowercase()
    return haystack.contains("iptv") ||
      haystack.contains("jiotv") ||
      haystack.contains("live tv") ||
      haystack.contains("livetv") ||
      haystack.endsWith("_tv") ||
      haystack.contains("(tv)")
  }

  fun matchesProvider(
    catalog: StremioCatalog,
    includeClownIptv: Boolean,
    includeJioTvPlus: Boolean,
  ): Boolean {
    val haystack = "${catalog.id} ${catalog.name}".lowercase()
    val clownMatch =
      includeClownIptv && (haystack.contains("clown") || haystack.contains("clowniptv"))
    val jioMatch =
      includeJioTvPlus &&
        (haystack.contains("jiotvplus") ||
          haystack.contains("jiotv+") ||
          haystack.contains("jiotv_plus") ||
          haystack.contains("jio tv") ||
          haystack.contains("jiotv"))
    return clownMatch || jioMatch
  }

  fun providerLabel(catalog: StremioCatalog): String {
    val haystack = "${catalog.id} ${catalog.name}".lowercase()
    return when {
      haystack.contains("clown") -> "Clown IPTV"
      haystack.contains("jiotv") || haystack.contains("jio tv") -> "JioTVPlus"
      else -> catalog.name.replace(Regex("\\s*\\(tv\\)$", RegexOption.IGNORE_CASE), "").trim().ifBlank { "Live TV" }
    }
  }
}

object CinemetaDefaults {
  const val DEFAULT_MANIFEST_URL = "https://v3-cinemeta.strem.io/manifest.json"
  const val DEFAULT_BASE_URL = "https://v3-cinemeta.strem.io"
  const val DEFAULT_ADDON_NAME = "Cinemeta"
}

data class StremioMetaResponse(
  @SerializedName("meta") val meta: StremioMetaDetail? = null,
)

data class StremioTrailer(
  @SerializedName("source") val source: String? = null,
  @SerializedName("type") val type: String? = null,
)

data class StremioTrailerStream(
  @SerializedName("title") val title: String? = null,
  @SerializedName("ytId") val ytId: String? = null,
)

data class VodCastMember(
  val name: String,
  val role: String? = null,
  val photoUrl: String? = null,
)

data class VodCastPersonDetail(
  val name: String,
  val role: String? = null,
  val photoUrl: String? = null,
  val knownForDepartment: String? = null,
  val birthday: String? = null,
  val placeOfBirth: String? = null,
  val biography: String? = null,
  val credits: List<VodCatalogItem> = emptyList(),
)

enum class WatchStatus(val label: String) {
  WATCHING("Watching"),
  REWATCHING("Rewatching"),
  PLAN_TO_WATCH("Plan to watch"),
  COMPLETED("Completed"),
  ON_HOLD("On hold"),
  DROPPED("Dropped"),
}

fun vodContentKey(type: String, id: String): String =
  "${type.trim().lowercase()}_${id.trim()}"

enum class TmdbEntityKind(val label: String) {
  COMPANY("Production Studio"),
  PLATFORM("Streaming Platform"),
}

data class TmdbProductionEntity(
  val id: Int,
  val name: String,
  val logoUrl: String? = null,
  val kind: TmdbEntityKind = TmdbEntityKind.COMPANY,
  val originCountry: String? = null,
  val isNetwork: Boolean = false,
) {
  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun pinnedRowId(): String {
    val safeKind = (kind as TmdbEntityKind?) ?: TmdbEntityKind.COMPANY
    return "${safeKind.name.lowercase()}_$id"
  }
}

enum class DiscoverSortOption(
  val label: String,
  val movieSortBy: String,
  val tvSortBy: String,
) {
  LATEST("Latest to Oldest", "primary_release_date.desc", "first_air_date.desc"),
  POPULARITY("Most Popular", "popularity.desc", "popularity.desc"),
  TOP_RATED("Highest Rated", "vote_average.desc", "vote_average.desc"),
}

data class DiscoverFilterState(
  val decade: Int? = null,
  val year: Int? = null,
  val countryCode: String = "",
  val languageCode: String = "",
  val genreId: Int? = null,
  val genreLabel: String = "",
  val minRating: Double = 0.0,
  val minRuntimeMinutes: Int? = null,
  val maxRuntimeMinutes: Int? = null,
  val sortOption: DiscoverSortOption = DiscoverSortOption.LATEST,
)

data class StremioMetaDetail(
  @SerializedName("id") val id: String = "",
  @SerializedName("imdb_id") val imdbId: String? = null,
  @SerializedName("type") val type: String = "movie",
  @SerializedName("name") val name: String = "",
  @SerializedName("title") val title: String? = null,
  @SerializedName("originalTitle") val originalTitle: String? = null,
  @SerializedName("slug") val slug: String? = null,
  @SerializedName("poster") val poster: String? = null,
  @SerializedName("background") val background: String? = null,
  @SerializedName("logo") val logo: String? = null,
  @SerializedName("description") val description: String? = null,
  @SerializedName("releaseInfo") val releaseInfo: String? = null,
  @SerializedName("released") val released: String? = null,
  @SerializedName("year") val year: String? = null,
  @SerializedName("imdbRating") val imdbRating: String? = null,
  @SerializedName("runtime") val runtime: String? = null,
  @SerializedName("country") val country: String? = null,
  @SerializedName("awards") val awards: String? = null,
  @SerializedName("genres") val genres: List<String>? = null,
  @SerializedName("cast") val cast: List<String>? = null,
  @SerializedName("director") val director: List<String>? = null,
  @SerializedName("writer") val writer: List<String>? = null,
  @SerializedName("trailers") val trailers: List<StremioTrailer>? = null,
  @SerializedName("trailerStreams") val trailerStreams: List<StremioTrailerStream>? = null,
  @SerializedName("videos") val videos: List<StremioVideo>? = null,
  val productionHouses: List<TmdbProductionEntity> = emptyList(),
  val streamingPlatforms: List<TmdbProductionEntity> = emptyList(),
) {
  val displayYear: String?
    get() = releaseInfo?.takeIf { it.isNotBlank() } ?: year?.takeIf { it.isNotBlank() }

  fun resolvedDisplayName(): String {
    name.trim().takeIf { it.isNotBlank() }?.let { return it }
    title?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    originalTitle?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    slug?.trim()?.takeIf { it.isNotBlank() }?.let { rawSlug ->
      val humanized = rawSlug.replace('-', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
      if (humanized.isNotBlank()) return humanized
    }
    return ""
  }

  fun resolvedImdbId(): String? =
    imdbId?.trim()?.takeIf { it.startsWith("tt", ignoreCase = true) }
      ?: id.trim().takeIf { it.startsWith("tt", ignoreCase = true) }

  val youtubeTrailerId: String?
    get() =
      trailerStreams?.firstOrNull { !it.ytId.isNullOrBlank() }?.ytId?.trim()
        ?: trailers?.firstOrNull { !it.source.isNullOrBlank() }?.source?.trim()

  val resolvedLogoUrl: String?
    get() =
      logo?.takeIf { it.isNotBlank() }
        ?: resolvedImdbId()?.let {
          "https://images.metahub.space/logo/large/$it/img"
        }
}

data class StremioVideo(
  @SerializedName("id") val id: String = "",
  @SerializedName("title") val title: String? = null,
  @SerializedName("name") val name: String? = null,
  @SerializedName("season") val season: Int? = null,
  @SerializedName("episode") val episode: Int? = null,
  @SerializedName("number") val number: Int? = null,
  @SerializedName("overview") val overview: String? = null,
  @SerializedName("description") val description: String? = null,
  @SerializedName("thumbnail") val thumbnail: String? = null,
  @SerializedName("released") val released: String? = null,
  @SerializedName("rating") val rating: String? = null,
  @SerializedName("imdbRating") val imdbRating: String? = null,
  @SerializedName("runtime") val runtime: String? = null,
) {
  val resolvedEpisodeNumber: Int
    get() = episode ?: number ?: 0

  val displayTitle: String
    get() = title?.takeIf { it.isNotBlank() }
      ?: name?.takeIf { it.isNotBlank() }
      ?: if (resolvedEpisodeNumber > 0) "Episode $resolvedEpisodeNumber" else "Episode"

  val displayOverview: String?
    get() = overview?.takeIf { it.isNotBlank() } ?: description?.takeIf { it.isNotBlank() }

  val resolvedRating: String?
    get() = rating?.takeIf { it.isNotBlank() } ?: imdbRating?.takeIf { it.isNotBlank() }

  val resolvedRuntime: String?
    get() = runtime?.takeIf { it.isNotBlank() }
}

data class VodAddonConfig(
  val manifestUrl: String,
  val name: String,
  val enabled: Boolean = true,
  val isDefault: Boolean = false,
  val logoUrl: String? = null,
  val customLogoUrl: String? = null,
) {
  fun effectiveLogoUrl(): String? =
    customLogoUrl?.trim()?.takeIf { it.isNotBlank() } ?: logoUrl?.trim()?.takeIf { it.isNotBlank() }
}

data class HomeFeedRowPref(
  val id: String,
  val title: String,
  val enabled: Boolean = true,
  val sourceName: String = HomeFeedCatalogs.SOURCE_VISTA_TV,
  val addonManifestUrl: String? = null,
  val catalogType: String? = null,
  val catalogId: String? = null,
  val companyOrPlatform: TmdbProductionEntity? = null,
)

object HomeFeedCatalogs {
  const val HERO_CATALOG_MIXED = "trending_mix"
  const val SOURCE_VISTA_TV = "Vista TV"
  const val SOURCE_PINNED = "Pinned Studios & Platforms"

  const val ROW_TOP_10_WEEK = "top_10_week"
  const val ROW_IN_THEATERS = "in_theaters"
  const val ROW_BOLLYWOOD_HITS = "bollywood_hits"
  const val ROW_NEW_ON_DIGITAL = "new_on_digital"
  const val ROW_SOUTH_INDIAN_MOVIES = "south_indian_movies"
  const val ROW_COMING_SOON = "coming_soon"
  const val ROW_NEW_EPISODES_TODAY = "new_episodes_today"
  const val ROW_KOREAN_DRAMAS = "korean_dramas"
  const val ROW_POPULAR_SERIES = "popular_series"
  const val ROW_ANIME_HITS = "anime_hits"
  const val ROW_TELUGU_CINEMA = "telugu_cinema"
  const val ROW_TAMIL_CINEMA = "tamil_cinema"
  const val ROW_ACTION_MOVIES = "action_movies"
  const val ROW_MALAYALAM_CINEMA = "malayalam_cinema"
  const val ROW_KANNADA_CINEMA = "kannada_cinema"
  const val ROW_COMEDY_MOVIES = "comedy_movies"
  const val ROW_THRILLERS = "thrillers"
  const val ROW_POPULAR_MOVIES = "popular_movies"
  const val ROW_SCIFI_MOVIES = "scifi_movies"
  const val ROW_HORROR_MOVIES = "horror_movies"
  const val ROW_ROMANCE_MOVIES = "romance_movies"
  const val ROW_CRIME_SERIES = "crime_series"
  const val ROW_DRAMA_SERIES = "drama_series"
  const val ROW_FANTASY_ADVENTURE = "fantasy_adventure"
  const val ROW_SPORTS_ACTION = "sports_action"
  const val ROW_TOP_RATED_MOVIES = "top_rated_movies"

  fun defaultRows(): List<HomeFeedRowPref> = listOf(
    HomeFeedRowPref(ROW_TOP_10_WEEK, "Top 10 this week", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_IN_THEATERS, "In theaters", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_BOLLYWOOD_HITS, "Bollywood hits", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_NEW_ON_DIGITAL, "New on digital", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_SOUTH_INDIAN_MOVIES, "South Indian movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_COMING_SOON, "Coming soon", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_NEW_EPISODES_TODAY, "New episodes today", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_KOREAN_DRAMAS, "Korean dramas", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_POPULAR_SERIES, "Popular series", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_ANIME_HITS, "Anime hits", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_TELUGU_CINEMA, "Telugu cinema", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_TAMIL_CINEMA, "Tamil cinema", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_ACTION_MOVIES, "Action movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_MALAYALAM_CINEMA, "Malayalam cinema", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_KANNADA_CINEMA, "Kannada cinema", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_COMEDY_MOVIES, "Comedy movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_THRILLERS, "Thrillers", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_POPULAR_MOVIES, "Popular movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_SCIFI_MOVIES, "Sci-Fi movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_HORROR_MOVIES, "Horror movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_ROMANCE_MOVIES, "Romance movies", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_CRIME_SERIES, "Crime series", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_DRAMA_SERIES, "Drama series", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_FANTASY_ADVENTURE, "Fantasy & Adventure", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_SPORTS_ACTION, "Sports & Racing", true, SOURCE_VISTA_TV),
    HomeFeedRowPref(ROW_TOP_RATED_MOVIES, "Top rated movies", true, SOURCE_VISTA_TV),
  )

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun sanitizeRow(raw: HomeFeedRowPref?): HomeFeedRowPref? {
    if (raw == null) return null
    val safeId = (raw.id as String?)?.trim().orEmpty()
    if (safeId.isBlank()) return null
    val safeEntity =
      raw.companyOrPlatform?.let { ent ->
        val safeName = (ent.name as String?)?.trim().orEmpty()
        if (safeName.isBlank()) null
        else TmdbProductionEntity(
          id = ent.id,
          name = safeName,
          logoUrl = ent.logoUrl,
          kind = (ent.kind as TmdbEntityKind?) ?: TmdbEntityKind.COMPANY,
          originCountry = ent.originCountry,
          isNetwork = ent.isNetwork,
        )
      }
    val safeSource = (raw.sourceName as String?)?.trim().orEmpty()
    val safeTitle = (raw.title as String?)?.trim().orEmpty().ifBlank { safeEntity?.name ?: safeId }
    return HomeFeedRowPref(
      id = safeId,
      title = safeTitle,
      enabled = raw.enabled,
      sourceName = safeSource,
      addonManifestUrl = raw.addonManifestUrl,
      catalogType = raw.catalogType,
      catalogId = raw.catalogId,
      companyOrPlatform = safeEntity,
    )
  }

  fun mergeWithDefaults(stored: List<HomeFeedRowPref>): List<HomeFeedRowPref> {
    val defaults = defaultRows()
    if (stored.isEmpty()) return defaults
    val defaultMap = defaults.associateBy { it.id }
    val orderedValid =
      stored
        .mapNotNull { sanitizeRow(it) }
        .distinctBy { it.id }
        .mapNotNull { pref ->
          val def = defaultMap[pref.id]
          when {
            def != null -> pref.copy(title = def.title, sourceName = pref.sourceName.ifBlank { SOURCE_VISTA_TV })
            pref.isCustomSourceRow() -> pref.copy(sourceName = pref.sourceName.ifBlank { SOURCE_PINNED })
            else -> null
          }
        }
    val missing = defaults.filter { def -> orderedValid.none { it.id == def.id } }
    return orderedValid + missing
  }

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun HomeFeedRowPref.isAddonCatalog(): Boolean {
    val safeId = (id as String?).orEmpty()
    return companyOrPlatform == null && (
      !addonManifestUrl.isNullOrBlank() ||
        safeId.startsWith("addon_") ||
        safeId.startsWith("cs_")
      )
  }

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun HomeFeedRowPref.isCustomSourceRow(): Boolean {
    val safeId = (id as String?).orEmpty()
    return !addonManifestUrl.isNullOrBlank() ||
      companyOrPlatform != null ||
      safeId.startsWith("addon_") ||
      safeId.startsWith("cs_") ||
      safeId.startsWith("company_") ||
      safeId.startsWith("platform_")
  }

  fun addonCatalogRowId(manifestUrl: String, catalogType: String, catalogId: String): String {
    val urlHash = manifestUrl.trim().lowercase().hashCode().toUInt().toString(16)
    val safeType = catalogType.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")
    val safeId = catalogId.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")
    return "addon_${urlHash}_${safeType}_$safeId"
  }

  fun normalizeSourceGroupLabel(rawSource: String): String {
    val clean = rawSource.trim()
    if (clean.isBlank()) return SOURCE_VISTA_TV
    return when {
      clean.contains("cnc", ignoreCase = true) -> "CNC"
      clean.contains("pengu", ignoreCase = true) -> "PenguPlay"
      clean.contains("cinemeta", ignoreCase = true) -> "Cinemeta"
      else -> clean
    }
  }

  const val SECTION_CONTINUE_WATCHING = "home_continue_watching"
  const val SECTION_LIVE_NOW = "home_live_now"
  const val SECTION_ACTORS = "home_favorite_actors"
  const val SECTION_PLATFORMS = "home_favorite_platforms"
  const val SECTION_PRODUCTION_HOUSES = "home_favorite_companies"

  val BUILT_IN_SECTION_IDS: List<String> =
    listOf(
      SECTION_CONTINUE_WATCHING,
      SECTION_LIVE_NOW,
      SECTION_ACTORS,
      SECTION_PLATFORMS,
      SECTION_PRODUCTION_HOUSES,
    )

  /**
   * Normalizes a Home row key (e.g. "home_top_10_week", "home_addon_xyz",
   * "cs_home_ext_row", or "home_continue_watching") into a single canonical ID
   * shared by Settings toggles, the quick Eye button, DataStore, and cold-start cache.
   */
  fun canonicalRowId(rowKeyOrId: String): String {
    val clean = rowKeyOrId.trim()
    if (clean.isEmpty()) return ""
    return when {
      clean in BUILT_IN_SECTION_IDS -> clean
      clean.startsWith("cs_home_") -> clean
      clean.startsWith("home_") -> clean.removePrefix("home_")
      else -> clean
    }
  }

  fun builtInSectionTitle(id: String): String? =
    when (id) {
      SECTION_CONTINUE_WATCHING -> "Continue watching"
      SECTION_LIVE_NOW -> "Live now"
      SECTION_ACTORS -> "Actors"
      SECTION_PLATFORMS -> "Streaming platforms"
      SECTION_PRODUCTION_HOUSES -> "Production houses"
      else -> null
    }

  fun mergeSectionOrder(
    storedOrder: List<String>,
    catalogRows: List<HomeFeedRowPref>,
  ): List<String> {
    val catalogIds = catalogRows.filter { it.companyOrPlatform == null }.map { it.id }
    val validSet = (BUILT_IN_SECTION_IDS + catalogIds).toSet()
    val seen = LinkedHashSet<String>()
    storedOrder.forEach { raw ->
      val clean = raw.trim()
      if (clean in validSet) seen.add(clean)
    }
    BUILT_IN_SECTION_IDS.forEach { seen.add(it) }
    catalogIds.forEach { seen.add(it) }
    return seen.toList()
  }

  fun buildTasteOrderedRows(
    interests: List<com.example.data.model.ProfileContentInterest>,
    genres: List<String>,
    languageCode: String = "en",
  ): List<HomeFeedRowPref> {
    val base = defaultRows()
    val byId = base.associateBy { it.id }
    val prioritized = LinkedHashSet<String>()

    prioritized.add(ROW_TOP_10_WEEK)

    val normLang = languageCode.trim().lowercase()
    if (normLang == "hi") {
      prioritized.addAll(listOf(ROW_BOLLYWOOD_HITS, ROW_SOUTH_INDIAN_MOVIES, ROW_IN_THEATERS))
    } else if (normLang == "ja") {
      prioritized.addAll(listOf(ROW_ANIME_HITS, ROW_POPULAR_SERIES))
    }

    if (com.example.data.model.ProfileContentInterest.ANIME in interests) {
      prioritized.addAll(listOf(ROW_ANIME_HITS, ROW_FANTASY_ADVENTURE))
    }
    if (com.example.data.model.ProfileContentInterest.TV_SHOWS in interests) {
      prioritized.addAll(
        listOf(ROW_NEW_EPISODES_TODAY, ROW_POPULAR_SERIES, ROW_KOREAN_DRAMAS, ROW_DRAMA_SERIES, ROW_CRIME_SERIES)
      )
    }
    if (com.example.data.model.ProfileContentInterest.MOVIES in interests) {
      prioritized.addAll(
        listOf(ROW_IN_THEATERS, ROW_NEW_ON_DIGITAL, ROW_POPULAR_MOVIES, ROW_TOP_RATED_MOVIES)
      )
    }

    genres.forEach { g ->
      when (g.trim().lowercase()) {
        "action" -> prioritized.addAll(listOf(ROW_ACTION_MOVIES, ROW_FANTASY_ADVENTURE))
        "comedy" -> prioritized.add(ROW_COMEDY_MOVIES)
        "drama" -> prioritized.addAll(listOf(ROW_DRAMA_SERIES, ROW_KOREAN_DRAMAS))
        "romance" -> prioritized.add(ROW_ROMANCE_MOVIES)
        "thriller" -> prioritized.addAll(listOf(ROW_THRILLERS, ROW_CRIME_SERIES))
        "sci-fi" -> prioritized.add(ROW_SCIFI_MOVIES)
        "crime" -> prioritized.addAll(listOf(ROW_CRIME_SERIES, ROW_THRILLERS))
        "horror" -> prioritized.add(ROW_HORROR_MOVIES)
        "sports" -> prioritized.add(ROW_SPORTS_ACTION)
      }
    }

    val ordered = mutableListOf<HomeFeedRowPref>()
    prioritized.forEach { id ->
      byId[id]?.let { ordered.add(it.copy(enabled = true)) }
    }
    base.forEach { row ->
      if (row.id !in prioritized) {
        ordered.add(row.copy(enabled = true))
      }
    }
    return ordered
  }
}

data class VodCatalogItem(
  val id: String,
  val type: String,
  val name: String,
  val poster: String? = null,
  val background: String? = null,
  val logo: String? = null,
  val year: String? = null,
  val rating: String? = null,
  val description: String? = null,
  val genres: List<String> = emptyList(),
  val sourceManifestUrl: String? = null,
  val originalLanguage: String? = null,
  val originCountries: List<String> = emptyList(),
) {
  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun safeGenres(): List<String> =
    (genres as List<String?>?)?.mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }.orEmpty()

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun safeOriginCountries(): List<String> =
    (originCountries as List<String?>?)?.mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }.orEmpty()

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun sanitized(): VodCatalogItem =
    copy(
      id = (id as String?)?.trim().orEmpty(),
      type = (type as String?)?.trim().orEmpty().ifBlank { "movie" },
      name = (name as String?)?.trim().orEmpty(),
      genres = safeGenres(),
      originCountries = safeOriginCountries(),
    )
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun VodCatalogItem.isCloudStreamItem(): Boolean {
  val safeId = (id as String?).orEmpty()
  return safeId.startsWith("cs3:", ignoreCase = true) ||
    (!safeId.startsWith("tt", ignoreCase = true) && !safeId.startsWith("tmdb:", ignoreCase = true) && safeId.contains("cs3", ignoreCase = true))
}

data class VodLibraryItem(
  val id: String,
  val type: String,
  val name: String,
  val poster: String? = null,
  val background: String? = null,
  val logo: String? = null,
  val year: String? = null,
  val rating: String? = null,
  val overview: String? = null,
  val isFavorite: Boolean = false,
  val addedAtMs: Long = System.currentTimeMillis(),
)

data class ContinueWatchingItem(
  val id: String,
  val type: String,
  val name: String,
  val poster: String? = null,
  val background: String? = null,
  val episodeId: String? = null,
  val season: Int? = null,
  val episode: Int? = null,
  val episodeTitle: String? = null,
  val progressFraction: Float = 0.25f,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val streamUrl: String? = null,
  val streamHeaders: Map<String, String>? = null,
  val providerName: String? = null,
  val addonId: String? = null,
  val quality: String? = null,
  val audioLanguage: String? = null,
  val selectedSubtitle: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class SeriesStreamPreference(
  val seriesId: String,
  val providerName: String? = null,
  val addonId: String? = null,
  val audioLanguage: String? = null,
  val resolution: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class VodDownloadItem(
  val id: String,
  val metaId: String,
  val title: String,
  val subtitle: String,
  val type: String,
  val poster: String? = null,
  val streamUrl: String,
  val qualityBadge: String,
  val formatLabel: String,
  val sourceName: String,
  val status: String = "Queued",
  val addedAtMs: Long = System.currentTimeMillis(),
)

enum class StreamFormatterLayout(val label: String) {
  DETAILED("Detailed"),
  COMPACT("Compact"),
  MINIMAL("Minimal"),
}

data class StreamFormatConfig(
  val showResolution: Boolean = true,
  val showFileSize: Boolean = true,
  val showAudioLanguages: Boolean = true,
  val showCodec: Boolean = true,
  val showHdr: Boolean = true,
  val showProviderName: Boolean = true,
  val stripEmojisAndNoise: Boolean = true,
  val showDescriptionLine: Boolean = true,
  val layout: StreamFormatterLayout = StreamFormatterLayout.DETAILED,
)

data class CloudStreamRepo(
  val url: String,
  val name: String,
  val description: String? = null,
  val iconUrl: String? = null,
  val shortcode: String? = null,
  val pluginListUrls: List<String> = emptyList(),
  val enabled: Boolean = true,
  val lastSyncedMs: Long = System.currentTimeMillis(),
)

data class CloudStreamExtension(
  val id: String,
  val name: String,
  val internalName: String = "",
  val url: String,
  val repoUrl: String,
  val repoName: String = "",
  val iconUrl: String? = null,
  val description: String? = null,
  val tvTypes: List<String> = emptyList(),
  val language: String = "en",
  val version: Int = 1,
  val installed: Boolean = false,
  val enabled: Boolean = true,
  val showOnHome: Boolean = false,
  val homeCatalogSections: List<String> = emptyList(),
)

data class ParsedStreamDetails(
  val baseTitle: String,
  val resolutionBadge: String,
  val resolutionRank: Int,
  val fileSizeBadge: String? = null,
  val audioLanguages: List<String> = emptyList(),
  val codecBadge: String? = null,
  val hdrBadge: String? = null,
  val providerName: String = "",
  val descriptionPreview: String? = null,
  val bitrateBadge: String? = null,
)

data class VodStreamItem(
  val sourceName: String,
  val title: String,
  val qualityBadge: String,
  val formatLabel: String,
  val stream: ResolvedStream,
  val sourceLogoUrl: String? = null,
  val parsedDetails: ParsedStreamDetails? = null,
)

data class VodSourceResult(
  val sourceName: String,
  val streams: List<VodStreamItem> = emptyList(),
  val error: String? = null,
  val sourceLogoUrl: String? = null,
  val isCloudStream: Boolean = false,
  val isLoading: Boolean = false,
  val httpCode: Int? = null,
  val statusLabel: String? = null,
) {
  fun displayStatusBadge(): String {
    if (isLoading) return "Loading…"
    if (streams.isNotEmpty()) return "Loaded (${streams.size})"
    if (!statusLabel.isNullOrBlank()) return statusLabel
    val err = error?.trim().orEmpty()
    val errLower = err.lowercase()
    return when {
      errLower.contains("cloudflare") || (errLower.contains("403") && errLower.contains("cf")) -> "CF 403"
      errLower.contains("unknownhostexception") || errLower.contains("dns") -> "DNS Error"
      errLower.contains("sslhandshakeexception") || errLower.contains("tls") -> "TLS Error"
      errLower.contains("timed out") || errLower.contains("timeout") -> "Timeout"
      httpCode != null -> "HTTP $httpCode"
      Regex("""http\s+(\d{3})""", RegexOption.IGNORE_CASE).find(err) != null -> {
        val code = Regex("""http\s+(\d{3})""", RegexOption.IGNORE_CASE).find(err)!!.groupValues[1]
        "HTTP $code"
      }
      err.isBlank() ||
        errLower.contains("no streams") ||
        errLower.contains("no playable streams") ||
        errLower.contains("0 streams") ||
        errLower.contains("empty") -> "Empty"
      else -> "Failed"
    }
  }
}

data class WatchAddonCatalogOption(
  val id: String,
  val label: String,
  val addonName: String,
  val manifestUrl: String? = null,
  val catalogType: String = "movie",
  val catalogId: String = "top",
  val isBuiltIn: Boolean = false,
)

data class VodGroupedStreamCard(
  val groupKey: String,
  val baseTitle: String,
  val sourceName: String,
  val sourceLogoUrl: String? = null,
  val variants: List<VodStreamItem>,
  val qualities: List<Int> = emptyList(),
  val audioOptions: List<String> = emptyList(),
  val metaBadges: List<String> = emptyList(),
) {
  fun withFilteredVariants(filtered: List<VodStreamItem>): VodGroupedStreamCard {
    val qInts =
      filtered.map { VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) }
        .distinct()
        .sortedDescending()
    val audios =
      filtered.flatMap { it.parsedDetails?.audioLanguages.orEmpty() }
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
    val badges = VodStreamParser.buildDedupedMetaBadges(filtered)
    return copy(
      variants = filtered,
      qualities = qInts,
      audioOptions = audios,
      metaBadges = badges,
    )
  }
}

object VodStreamParser {
  private val SIZE_REGEX = Regex("""\b(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB)\b(?!ps)""", RegexOption.IGNORE_CASE)
  private val BITRATE_REGEX = Regex("""\b(\d+(?:[.,]\d+)?)\s*(Gbps|Mbps|Kbps)\b""", RegexOption.IGNORE_CASE)
  private val MULTI_SPACE_REGEX = Regex("""\s+""")
  private val QUALITY_TOKEN_REGEX =
    Regex(
      """(\[\s*|\(\s*)?\b(2160p|4k|uhd|1080p|fhd|full\s*hd|720p|480p|360p|hd)\b(\s*\]|\s*\))?""",
      RegexOption.IGNORE_CASE,
    )
  private val PARENS_SIZE_REGEX =
    Regex("""(\[\s*|\(\s*)?\b\d+(?:[.,]\d+)?\s*(?:TB|GB|MB|KB)\b(?!ps)(\s*\]|\s*\))?""", RegexOption.IGNORE_CASE)
  private val DANGLING_SEP_REGEX = Regex("""[\s\-|·•:]+$|^[\s\-|·•:]+""")
  private val GROUP_LANG_PARENS_REGEX =
    Regex(
      """\s*\(\s*(?:(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Spanish|French|German|Italian|Original|Dual|Multi)(?:\s*Audio)?|Dub|Sub|Org|[A-Z]{2,3})(?:\s*[/,&+]\s*(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Spanish|French|German|Italian|Original|Dual|Multi)(?:\s*Audio)?)*\s*\)""",
      RegexOption.IGNORE_CASE,
    )
  private val GROUP_TRAILING_QUALITY_REGEX =
    Regex("""[\s\-|·•:]*(\(\s*|\[\s*)?(?:2160p|4k|uhd|1440p|qhd|1080p|fhd|full\s*hd|720p|480p|360p|hd|sd)(\s*\)|\s*\])?\s*$""", RegexOption.IGNORE_CASE)
  private val GROUP_INLINE_QUALITY_REGEX =
    Regex("""(?:\[\s*|\(\s*)?\b(?:2160p|4k|uhd|1440p|qhd|1080p|fhd|full\s*hd|720p|480p|360p)\b(?:\s*\]|\s*\))?""", RegexOption.IGNORE_CASE)
  private val GROUP_MULTI_SEP_REGEX =
    Regex("""(?:\s*[·•|\-–—:]\s*){2,}""")
  private val GROUP_LEADING_SEP_REGEX =
    Regex("""^[\s·•|\-–—:]+""")
  private val GROUP_TRAILING_LANG_REGEX =
    Regex(
      """[\s\-|·•:]+(?:(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Spanish|French|German|Italian|Original|Dual|Multi)\s+Audio|(?:Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Punjabi|Marathi|Gujarati|Japanese|Korean|Spanish|French|German|Italian|Original))\s*$""",
      RegexOption.IGNORE_CASE,
    )
  private val STANDALONE_RESOLUTION_REGEX =
    Regex("""^(?:2160p|4k|uhd|1440p|qhd|1080p|fhd|full\s*hd|720p|480p|360p|hd|sd|auto)$""", RegexOption.IGNORE_CASE)

  private val PROMO_NON_STREAM_REGEX =
    Regex(
      """\b(support the project|buy me a coffee|ko-?fi|patreon|donate|donation|tip jar|join (?:our )?telegram|join (?:our )?discord|follow us on|sponsored by)\b""",
      RegexOption.IGNORE_CASE,
    )

  fun isPromotionalNonStream(item: VodStreamItem): Boolean =
    runCatching {
      val text = "${item.title} ${item.stream.label} ${item.stream.subtitle}"
      PROMO_NON_STREAM_REGEX.containsMatchIn(text)
    }.getOrDefault(false)

  fun stripGroupBaseTitle(raw: String, fallback: String): String =
    runCatching {
      var result = stripEmojisAndSymbols(raw.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty())
      if (result.isBlank()) return@runCatching fallback
      val fallbackTokens =
        stripEmojisAndSymbols(fallback)
          .split(Regex("""[\s·•|\-–—:/]+"""))
          .map { it.trim() }
          .filter { it.length >= 3 }
      var prev: String
      var guard = 0
      do {
        prev = result
        guard++
        result = GROUP_LANG_PARENS_REGEX.replace(result, "")
        result = GROUP_TRAILING_QUALITY_REGEX.replace(result, "")
        result = GROUP_INLINE_QUALITY_REGEX.replace(result, " ")
        val withoutTrailingLang = GROUP_TRAILING_LANG_REGEX.replace(result, "").replace(DANGLING_SEP_REGEX, "").trim()
        if (withoutTrailingLang.length >= 3) {
          result = withoutTrailingLang
        }
        result = result
          .replace(Regex("""\(\s*\)|\[\s*]"""), " ")
          .replace(GROUP_MULTI_SEP_REGEX, " • ")
          .replace(GROUP_LEADING_SEP_REGEX, "")
          .replace(MULTI_SPACE_REGEX, " ")
          .replace(DANGLING_SEP_REGEX, "")
          .trim()
      } while (result != prev && result.isNotEmpty() && guard < 8)
      // Remove redundant leading addon prefix (e.g., "CNCVerse • HDhub4u" -> "HDhub4u")
      if (fallbackTokens.isNotEmpty()) {
        val primaryPrefix = Regex.escape(fallbackTokens.first())
        val strippedPrefix =
          result.replace(Regex("""^$primaryPrefix\s*[·•|\-–—:]\s*""", RegexOption.IGNORE_CASE), "").trim()
        if (strippedPrefix.length >= 2) {
          result = strippedPrefix
        }
      }
      result.ifBlank { fallback }
    }.getOrDefault(fallback)

  fun isStandaloneResolutionToken(text: String): Boolean =
    STANDALONE_RESOLUTION_REGEX.matches(text.trim())

  private val LANGUAGE_MATCHERS: List<Pair<Regex, String>> = listOf(
    Regex("""\bdual[\s.\-_]*audio\b""", RegexOption.IGNORE_CASE) to "Dual Audio",
    Regex("""\bmulti[\s.\-_]*audio\b""", RegexOption.IGNORE_CASE) to "Multi Audio",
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
    Regex("""\boriginal(?:\s+audio)?\b""", RegexOption.IGNORE_CASE) to "Original",
    Regex("""\b(atmos|dolby\s*atmos)\b""", RegexOption.IGNORE_CASE) to "Atmos",
    Regex("""\b(ddp\s*5\.1|eac3|e-ac-3)\b""", RegexOption.IGNORE_CASE) to "DDP 5.1",
    Regex("""\b(dd\s*5\.1|ac3)\b""", RegexOption.IGNORE_CASE) to "DD 5.1",
  )

  private val CODEC_MATCHERS: List<Pair<Regex, String>> = listOf(
    Regex("""\b(hevc|x265|h\.?265)\b""", RegexOption.IGNORE_CASE) to "HEVC",
    Regex("""\bav1\b""", RegexOption.IGNORE_CASE) to "AV1",
    Regex("""\b(h\.?264|x264|avc)\b""", RegexOption.IGNORE_CASE) to "H.264",
    Regex("""\bvp9\b""", RegexOption.IGNORE_CASE) to "VP9",
  )

  private val HDR_MATCHERS: List<Pair<Regex, String>> = listOf(
    Regex("""\b(dolby[\s.\-_]*vision|dovi)\b""", RegexOption.IGNORE_CASE) to "Dolby Vision",
    Regex("""\bdv\b""", RegexOption.IGNORE_CASE) to "Dolby Vision",
    Regex("""\bhdr10\s*\+""", RegexOption.IGNORE_CASE) to "HDR10+",
    Regex("""\bhdr10\b""", RegexOption.IGNORE_CASE) to "HDR10",
    Regex("""\bhdr\b""", RegexOption.IGNORE_CASE) to "HDR",
    Regex("""\bhlg\b""", RegexOption.IGNORE_CASE) to "HLG",
  )

  fun detectCodecBadge(text: String): String? =
    CODEC_MATCHERS.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.second

  fun detectHdrBadge(text: String): String? =
    HDR_MATCHERS.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.second

  fun stripEmojisAndSymbols(raw: String): String {
    if (raw.isBlank()) return ""
    val sb = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
      val cp = raw.codePointAt(i)
      val charCount = Character.charCount(cp)
      val type = Character.getType(cp)
      val isControlOrEmoji =
        cp == 0xFE0F ||
          cp == 0xFE0E ||
          cp == 0x200D ||
          cp == 0x20E3 ||
          (cp in 0x1F000..0x1FAFF) ||
          (cp in 0x2600..0x27BF) ||
          (cp in 0xE000..0xF8FF) ||
          type == Character.SURROGATE.toInt() ||
          type == Character.OTHER_SYMBOL.toInt()
      if (isControlOrEmoji) {
        sb.append(' ')
      } else {
        sb.appendCodePoint(cp)
      }
      i += charCount
    }
    return MULTI_SPACE_REGEX.replace(sb.toString(), " ").trim()
  }

  fun resolutionRank(badge: String): Int =
    when (badge.trim().uppercase()) {
      "4K", "2160P", "UHD" -> 6
      "1080P", "FHD" -> 5
      "720P" -> 4
      "480P" -> 3
      "360P" -> 2
      "HD" -> 1
      else -> 0
    }

  fun detectQualityBadge(label: String, subtitle: String, url: String): String {
    val hay = "$label $subtitle $url".lowercase()
    return when {
      hay.contains("2160p") || Regex("""\b4k\b""").containsMatchIn(hay) || Regex("""\buhd\b""").containsMatchIn(hay) -> "4K"
      hay.contains("1080p") || Regex("""\bfhd\b""").containsMatchIn(hay) -> "1080p"
      hay.contains("720p") -> "720p"
      hay.contains("480p") -> "480p"
      hay.contains("360p") -> "360p"
      Regex("""\bhd\b""").containsMatchIn(hay) -> "HD"
      else -> "Auto"
    }
  }

  fun detectFormatLabel(subtitle: String, url: String): String {
    val cleanUrl = url.lowercase().substringBefore('?')
    val hay = subtitle.lowercase()
    return when {
      cleanUrl.endsWith(".m3u8") || Regex("""\bhls\b""").containsMatchIn(hay) -> "HLS"
      cleanUrl.endsWith(".mpd") || Regex("""\bdash\b""").containsMatchIn(hay) -> "DASH"
      cleanUrl.endsWith(".mp4") || Regex("""\bmp4\b""").containsMatchIn(hay) -> "MP4"
      cleanUrl.endsWith(".mkv") || Regex("""\bmkv\b""").containsMatchIn(hay) -> "MKV"
      cleanUrl.endsWith(".webm") -> "WEBM"
      else -> "STREAM"
    }
  }

  fun parseStreamDetails(
    stream: StremioStream,
    addonName: String,
    streamUrl: String = stream.url.orEmpty(),
  ): ParsedStreamDetails {
    val safeAddon = runCatching { stripEmojisAndSymbols(addonName) }.getOrDefault("").ifBlank { addonName.ifBlank { "Stream" } }
    return runCatching {
      val rawName = stream.name.orEmpty()
      val rawTitle = stream.title.orEmpty()
      val rawDesc = stream.description.orEmpty()
      val rawFilename = stream.behaviorHints?.filename.orEmpty()
      val combined = listOf(rawName, rawTitle, rawDesc, rawFilename).filter { it.isNotBlank() }.joinToString("\n")

      val resolution = runCatching { detectQualityBadge(rawName, "$rawTitle $rawDesc $rawFilename", streamUrl) }.getOrDefault("Auto")
      val resRank = runCatching { resolutionRank(resolution) }.getOrDefault(0)

      val fileSize =
        runCatching {
          SIZE_REGEX.find(combined)?.let { match ->
            val num = match.groupValues[1].replace(',', '.')
            val unit = match.groupValues[2].uppercase()
            "$num $unit"
          }
        }.getOrNull()
      val bitrate =
        runCatching {
          BITRATE_REGEX.find(combined)?.let { match ->
            val num = match.groupValues[1].replace(',', '.')
            val unit =
              when (match.groupValues[2].lowercase()) {
                "gbps" -> "Gbps"
                "kbps" -> "Kbps"
                else -> "Mbps"
              }
            "$num $unit"
          }
        }.getOrNull()

      val audioLangs =
        runCatching {
          LANGUAGE_MATCHERS
            .mapNotNull { (regex, label) ->
              runCatching { if (regex.containsMatchIn(combined)) label else null }.getOrNull()
            }
            .distinct()
            .take(5)
        }.getOrDefault(emptyList())
      val codecBadge = runCatching { detectCodecBadge("$combined $streamUrl") }.getOrNull()
      val hdrBadge = runCatching { detectHdrBadge(combined) }.getOrNull()

      // Derive a clean base title for grouping across quality variants
      val firstNonEmptyName =
        runCatching {
          stripEmojisAndSymbols(
            rawName.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
          )
        }.getOrDefault("")
      val firstTitleLine =
        runCatching {
          stripEmojisAndSymbols(
            rawTitle.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
          )
        }.getOrDefault("")
      val baseCandidate =
        when {
          firstNonEmptyName.isNotBlank() &&
            !QUALITY_TOKEN_REGEX.replace(firstNonEmptyName, "").replace(DANGLING_SEP_REGEX, "").isBlank() -> {
            val stripped =
              stripGroupBaseTitle(
                PARENS_SIZE_REGEX.replace(QUALITY_TOKEN_REGEX.replace(firstNonEmptyName, " "), " "),
                safeAddon,
              )
            if (stripped.length >= 2) stripped else safeAddon
          }
          firstTitleLine.isNotBlank() -> {
            val stripped =
              stripGroupBaseTitle(
                PARENS_SIZE_REGEX.replace(QUALITY_TOKEN_REGEX.replace(firstTitleLine, " "), " "),
                safeAddon,
              )
            if (stripped.length >= 2) stripped else safeAddon
          }
          else -> safeAddon
        }

      val rawPreviewSource =
        rawDesc.ifBlank { rawTitle }.ifBlank { rawFilename }
      val previewClean =
        runCatching {
          stripEmojisAndSymbols(rawPreviewSource.replace('\n', ' '))
            .take(150)
            .trim()
            .takeIf { it.isNotBlank() && !it.equals(baseCandidate, ignoreCase = true) }
        }.getOrNull()

      ParsedStreamDetails(
        baseTitle = baseCandidate,
        resolutionBadge = resolution,
        resolutionRank = resRank,
        fileSizeBadge = fileSize,
        audioLanguages = audioLangs,
        codecBadge = codecBadge,
        hdrBadge = hdrBadge,
        providerName = safeAddon,
        descriptionPreview = previewClean,
        bitrateBadge = bitrate,
      )
    }.getOrElse {
      ParsedStreamDetails(
        baseTitle = stream.name?.trim()?.takeIf { it.isNotBlank() } ?: safeAddon,
        resolutionBadge = "Auto",
        resolutionRank = 0,
        providerName = safeAddon,
      )
    }
  }

  fun parseStreamDetails(resolved: ResolvedStream, addonName: String): ParsedStreamDetails =
    parseStreamDetails(
      stream =
        StremioStream(
          name = resolved.label,
          title = resolved.subtitle,
          url = resolved.url,
        ),
      addonName = addonName,
      streamUrl = resolved.url,
    )

  fun qualityIntOf(badge: String): Int =
    when (badge.trim().uppercase()) {
      "4K", "2160P", "UHD" -> 2160
      "1440P", "QHD" -> 1440
      "1080P", "FHD" -> 1080
      "720P", "HD" -> 720
      "480P", "SD" -> 480
      "360P" -> 360
      else -> 0
    }

  private fun itemRichness(item: VodStreamItem): Int {
    val d = item.parsedDetails
    var score = 0
    if (!d?.fileSizeBadge.isNullOrBlank()) score += 20
    if (!d?.bitrateBadge.isNullOrBlank()) score += 8
    score += (d?.resolutionRank ?: resolutionRank(item.qualityBadge)) * 3
    score += d?.audioLanguages.orEmpty().size * 5
    if (!d?.codecBadge.isNullOrBlank()) score += 4
    if (!d?.hdrBadge.isNullOrBlank()) score += 4
    score += item.stream.subtitles.size.coerceAtMost(5) * 4
    if (item.stream.headers.isNotEmpty()) score += 2
    if (!item.sourceLogoUrl.isNullOrBlank()) score += 1
    score += (d?.descriptionPreview.orEmpty().length / 24).coerceAtMost(4)
    return score
  }

  /**
   * Builds deduplicated metadata pills (format, codec, HDR, WEB-DL, audio tech) for a single
   * variant or card. Strictly avoids repeating codec/HDR labels and never emits file sizes
   * that are already shown on resolution pills.
   */
  fun buildDedupedMetaBadges(
    variants: List<VodStreamItem>,
    displayedSizeLabel: String? = null,
    includeAudioLanguages: Boolean = false,
  ): List<String> {
    if (variants.isEmpty()) return emptyList()
    val sizeKey = displayedSizeLabel?.trim()?.lowercase().orEmpty()
    val seen = HashSet<String>()
    val out = ArrayList<String>()
    fun addBadge(raw: String?) {
      val clean = raw?.trim().orEmpty()
      if (clean.isEmpty()) return
      if (isStandaloneResolutionToken(clean)) return
      val lower = clean.lowercase()
      if (lower == sizeKey) return
      if (seen.add(lower)) out.add(clean)
    }

    val primary = variants.first()
    val fmt = primary.formatLabel.trim()
    val primaryDetails = primary.parsedDetails
    if (fmt.isNotBlank() && !fmt.equals("HTTP", true)) {
      addBadge(fmt)
    }
    addBadge(primaryDetails?.hdrBadge)
    addBadge(primaryDetails?.codecBadge)

    val combinedHay = variants.joinToString(" ") { "${it.title} ${it.stream.label} ${it.stream.subtitle}" }
    if (Regex("""\bweb[\s.\-_]*dl\b|\bwebrip\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedHay)) {
      addBadge("WEB-DL")
    }
    if (Regex("""\b(dolby[\s.\-_]*atmos|atmos)\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedHay)) {
      addBadge("Atmos")
    }
    if (Regex("""\b(ddp\s*5\.1|eac3|e-ac-3)\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedHay)) {
      addBadge("DDP 5.1")
    }
    if (out.isEmpty() && fmt.isNotBlank()) {
      addBadge(fmt)
    }
    if (includeAudioLanguages) {
      primaryDetails?.audioLanguages.orEmpty().take(3).forEach { addBadge(it) }
    }
    return out.distinctBy { it.lowercase() }
  }

  /** Deduplicates [VodStreamItem] entries strictly by exact playable URL after trimming (or `btih:` for magnets). */
  fun dedupeVodItems(items: List<VodStreamItem>): List<VodStreamItem> {
    if (items.size <= 1) return items
    val byKey = LinkedHashMap<String, VodStreamItem>(items.size)
    for (item in items) {
      val trimmedUrl = item.stream.url.trim()
      if (trimmedUrl.isEmpty()) continue
      val key = com.example.data.stream.StreamRank.dedupeKey(trimmedUrl)
      if (key.isEmpty()) continue
      val prev = byKey[key]
      if (prev == null || itemRichness(item) > itemRichness(prev)) {
        byKey[key] = item
      }
    }
    return byKey.values.toList()
  }

  fun groupStreamsByQuality(
    streams: List<VodStreamItem>,
    sourceLogoFallback: String? = null,
  ): List<VodGroupedStreamCard> {
    if (streams.isEmpty()) return emptyList()
    val enrichedAll =
      streams.map { item ->
        val details =
          item.parsedDetails
            ?: runCatching { parseStreamDetails(item.stream, item.sourceName) }.getOrNull()
        val withLogo = item.sourceLogoUrl ?: sourceLogoFallback
        if (item.parsedDetails != null) {
          if (item.sourceLogoUrl == withLogo) item else item.copy(sourceLogoUrl = withLogo)
        } else if (details != null) {
          item.copy(
            qualityBadge = details.resolutionBadge,
            parsedDetails = details,
            sourceLogoUrl = withLogo,
          )
        } else {
          item.copy(sourceLogoUrl = withLogo)
        }
      }
    val dedupedAll = dedupeVodItems(enrichedAll)
    val buckets = LinkedHashMap<String, MutableList<VodStreamItem>>()
    val displayTitles = LinkedHashMap<String, String>()
    for (item in dedupedAll) {
      val details = item.parsedDetails
      val sourceClean = stripEmojisAndSymbols(item.sourceName).trim().ifBlank { "Source" }
      val rawNameForGroup = item.stream.label.ifBlank { details?.baseTitle.orEmpty() }.ifBlank { item.title }
      val baseTitle = stripGroupBaseTitle(rawNameForGroup, sourceClean)
      val normalizedBase =
        baseTitle.lowercase()
          .replace(GROUP_INLINE_QUALITY_REGEX, " ")
          .replace(Regex("""[·•|\-–—:\s]+"""), " ")
          .trim()
      val key = "${sourceClean.lowercase()}|${normalizedBase.ifBlank { sourceClean.lowercase() }}"
      buckets.getOrPut(key) { mutableListOf() }.add(item)
      displayTitles.putIfAbsent(key, baseTitle)
    }

    return buckets.entries.map { (key, list) ->
      // Never collapse distinct URLs by resolution/metric/audio — keep every unique playable URL variant.
      val sortedVariants =
        dedupeVodItems(list)
          .sortedWith(
            compareByDescending<VodStreamItem> {
              it.parsedDetails?.resolutionRank ?: resolutionRank(it.qualityBadge)
            }.thenByDescending {
              when {
                !it.parsedDetails?.fileSizeBadge.isNullOrBlank() -> 2
                !it.parsedDetails?.bitrateBadge.isNullOrBlank() -> 1
                else -> 0
              }
            }.thenBy {
              it.parsedDetails?.audioLanguages?.firstOrNull().orEmpty()
            }.thenBy { it.qualityBadge }
          )
      val first = sortedVariants.first()
      val sourceClean = stripEmojisAndSymbols(first.sourceName).ifBlank { first.sourceName }
      val baseTitle =
        displayTitles[key]?.takeIf { it.isNotBlank() }
          ?: stripGroupBaseTitle(first.stream.label.ifBlank { first.title }, sourceClean)
      val qInts =
        sortedVariants.map { qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) }
          .distinct()
          .sortedDescending()
      val audioOpts =
        sortedVariants.flatMap { it.parsedDetails?.audioLanguages.orEmpty() }
          .map { it.trim() }
          .filter { it.isNotBlank() }
          .distinctBy { it.lowercase() }
      val dedupedBadges =
        buildDedupedMetaBadges(
          variants = sortedVariants,
          displayedSizeLabel = first.parsedDetails?.fileSizeBadge ?: first.parsedDetails?.bitrateBadge,
          includeAudioLanguages = false,
        )
      VodGroupedStreamCard(
        groupKey = key,
        baseTitle = baseTitle,
        sourceName = sourceClean,
        sourceLogoUrl = sortedVariants.firstNotNullOfOrNull { it.sourceLogoUrl } ?: sourceLogoFallback,
        variants = sortedVariants,
        qualities = qInts,
        audioOptions = audioOpts,
        metaBadges = dedupedBadges,
      )
    }
  }

  fun findGroupedVariantsForUrl(
    sourceResults: List<VodSourceResult>,
    activeUrl: String?,
  ): List<VodStreamItem> {
    if (activeUrl.isNullOrBlank() || sourceResults.isEmpty()) return emptyList()
    val targetKey = com.example.data.stream.StreamRank.dedupeKey(activeUrl)
    val grouped =
      sourceResults.flatMap { result ->
        groupStreamsByQuality(result.streams, result.sourceLogoUrl)
      }
    val matchingCard =
      grouped.firstOrNull { card ->
        card.variants.any {
          it.stream.url == activeUrl || com.example.data.stream.StreamRank.dedupeKey(it.stream.url) == targetKey
        }
      }
    return matchingCard?.variants?.takeIf { it.size > 1 }.orEmpty()
  }

  /**
   * Returns sibling audio-language stream variants for in-player audio switching.
   * Prefers variants from the same provider/group first, falling back to distinct audio-tagged
   * streams across loaded sources for the current title.
   */
  fun findAudioStreamVariants(
    sourceResults: List<VodSourceResult>,
    activeUrl: String?,
  ): List<VodStreamItem> {
    if (sourceResults.isEmpty()) return emptyList()
    val targetKey = activeUrl?.let { com.example.data.stream.StreamRank.dedupeKey(it) }.orEmpty()
    val grouped =
      sourceResults.flatMap { result ->
        groupStreamsByQuality(result.streams, result.sourceLogoUrl)
      }
    val sameGroup =
      if (targetKey.isNotEmpty()) {
        grouped.firstOrNull { card ->
          card.variants.any { com.example.data.stream.StreamRank.dedupeKey(it.stream.url) == targetKey }
        }
      } else {
        null
      }
    val groupAudioSet =
      sameGroup?.variants
        .orEmpty()
        .mapNotNull { it.parsedDetails?.audioLanguages?.takeIf { langs -> langs.isNotEmpty() }?.joinToString("/")?.lowercase() }
        .toSet()
    if (sameGroup != null && groupAudioSet.size > 1) {
      return sameGroup.variants
        .distinctBy { v ->
          val langs = v.parsedDetails?.audioLanguages.orEmpty().sorted().joinToString("/").lowercase()
          val res = (v.parsedDetails?.resolutionBadge ?: v.qualityBadge).lowercase()
          if (langs.isNotEmpty()) "$langs|$res" else v.stream.url
        }
        .sortedByDescending { item ->
          when {
            com.example.data.stream.StreamRank.dedupeKey(item.stream.url) == targetKey -> 100
            else -> item.parsedDetails?.resolutionRank ?: resolutionRank(item.qualityBadge)
          }
        }
    }

    val allDeduped = dedupeVodItems(sourceResults.flatMap { it.streams })
    val audioTagged =
      allDeduped.filter { !it.parsedDetails?.audioLanguages.isNullOrEmpty() }
    val distinctByLang =
      audioTagged
        .groupBy { item ->
          item.parsedDetails?.audioLanguages.orEmpty()
            .filterNot { it.equals("Atmos", true) || it.equals("DDP 5.1", true) || it.equals("DD 5.1", true) }
            .sorted()
            .joinToString(" / ") { it.trim() }
            .ifBlank { item.parsedDetails?.audioLanguages?.firstOrNull().orEmpty() }
            .lowercase()
        }
        .entries
        .filter { it.key.isNotBlank() }
        .map { (_, items) ->
          items.firstOrNull { com.example.data.stream.StreamRank.dedupeKey(it.stream.url) == targetKey }
            ?: items.maxByOrNull { itemRichness(it) }
            ?: items.first()
        }
    return if (distinctByLang.size > 1) distinctByLang else emptyList()
  }

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun applyStreamFormatter(
    item: VodStreamItem,
    format: StreamFormatConfig,
  ): VodStreamItem {
    val safeLayout = (format.layout as StreamFormatterLayout?) ?: StreamFormatterLayout.DETAILED
    val rawDetails = item.parsedDetails ?: parseStreamDetails(item.stream, item.sourceName)
    val safeBaseTitle = (rawDetails.baseTitle as String?).orEmpty()
    val baseTitleClean =
      if (format.stripEmojisAndNoise) {
        stripEmojisAndSymbols(safeBaseTitle).ifBlank { safeBaseTitle }
      } else {
        safeBaseTitle
      }
    val resBadge = if (format.showResolution) rawDetails.resolutionBadge else ""
    val sizeBadge = if (format.showFileSize) rawDetails.fileSizeBadge else null
    val langs = if (format.showAudioLanguages) (rawDetails.audioLanguages as List<String>?).orEmpty() else emptyList()
    val codec = if (format.showCodec) rawDetails.codecBadge else null
    val hdr = if (format.showHdr) rawDetails.hdrBadge else null
    val provider = if (format.showProviderName) (rawDetails.providerName as String?).orEmpty() else ""
    val desc =
      when {
        !format.showDescriptionLine || safeLayout == StreamFormatterLayout.MINIMAL -> null
        safeLayout == StreamFormatterLayout.COMPACT ->
          listOfNotNull(
            sizeBadge,
            codec,
            hdr,
            langs.take(2).takeIf { it.isNotEmpty() }?.joinToString(" · "),
          ).joinToString(" · ").takeIf { it.isNotBlank() }
        else -> rawDetails.descriptionPreview
      }
    val formattedDetails =
      rawDetails.copy(
        baseTitle = baseTitleClean,
        resolutionBadge = resBadge.ifBlank { rawDetails.resolutionBadge },
        fileSizeBadge = sizeBadge,
        audioLanguages = langs,
        codecBadge = codec,
        hdrBadge = hdr,
        providerName = provider,
        descriptionPreview = desc,
      )
    return item.copy(
      title = baseTitleClean.ifBlank { item.title },
      qualityBadge = if (format.showResolution) formattedDetails.resolutionBadge else "Stream",
      parsedDetails = formattedDetails,
    )
  }

  fun applyStreamFormatterToResults(
    results: List<VodSourceResult>,
    globalFormat: StreamFormatConfig,
    perAddonFormats: Map<String, StreamFormatConfig>,
  ): List<VodSourceResult> =
    results.map { result ->
      val matchedFormat =
        perAddonFormats.entries.firstOrNull { (key, _) ->
          key.equals(result.sourceName, ignoreCase = true) ||
            result.sourceName.contains(key, ignoreCase = true)
        }?.value ?: globalFormat
      result.copy(
        streams = result.streams.map { streamItem -> applyStreamFormatter(streamItem, matchedFormat) }
      )
    }

  /**
   * Selects the best matching stream for auto-loading the next episode using:
   * 1. Same provider/addon name
   * 2. Same audio language
   * 3. Same resolution tier, or closest lower resolution tier
   */
  fun selectBestMatchingStream(
    sourceResults: List<VodSourceResult>,
    preference: SeriesStreamPreference?,
  ): VodStreamItem? {
    val allItems = sourceResults.flatMap { it.streams }
    if (allItems.isEmpty()) return null
    if (preference == null) return allItems.first()

    val targetProvider = stripEmojisAndSymbols(preference.providerName.orEmpty()).lowercase().trim()
    val targetAddonId = preference.addonId.orEmpty().lowercase().trim()
    val targetAudio = preference.audioLanguage.orEmpty().lowercase().trim()
    val targetResRank = resolutionRank(preference.resolution.orEmpty())

    return allItems.maxByOrNull { item ->
      val itemProvider = stripEmojisAndSymbols(item.sourceName).lowercase().trim()
      val providerMatch =
        when {
          targetProvider.isNotBlank() && itemProvider == targetProvider -> 1000
          targetProvider.isNotBlank() &&
            (itemProvider.contains(targetProvider) || targetProvider.contains(itemProvider)) -> 850
          targetAddonId.isNotBlank() && itemProvider.contains(targetAddonId) -> 750
          else -> 0
        }

      val details = item.parsedDetails ?: parseStreamDetails(item.stream, item.sourceName)
      val audioMatch =
        if (targetAudio.isNotBlank()) {
          val langHay =
            (details.audioLanguages + item.stream.label + item.stream.subtitle)
              .joinToString(" ")
              .lowercase()
          when {
            details.audioLanguages.any { it.equals(targetAudio, ignoreCase = true) } -> 200
            langHay.contains(targetAudio) -> 160
            else -> 0
          }
        } else {
          0
        }

      val itemResRank =
        details.resolutionRank.takeIf { it > 0 }
          ?: resolutionRank(item.qualityBadge)
      val resMatch =
        when {
          targetResRank <= 0 -> itemResRank
          itemResRank == targetResRank -> 90
          itemResRank in 1 until targetResRank -> 70 - ((targetResRank - itemResRank) * 10)
          itemResRank > targetResRank -> 40 - ((itemResRank - targetResRank) * 10)
          else -> 0
        }

      providerMatch + audioMatch + resMatch
    } ?: allItems.first()
  }
}

fun StremioMeta.toVodCatalogItem(fallbackType: String): VodCatalogItem =
  VodCatalogItem(
    id = id,
    type = type?.takeIf { it.isNotBlank() } ?: fallbackType,
    name = resolvedDisplayName(),
    poster = poster ?: thumbnail,
    background = background ?: poster ?: thumbnail,
    logo =
      logo?.takeIf { it.isNotBlank() }
        ?: id.takeIf { it.startsWith("tt", ignoreCase = true) }?.let {
          "https://images.metahub.space/logo/large/$it/img"
        },
    year = releaseInfo?.takeIf { it.isNotBlank() },
    rating = imdbRating?.takeIf { it.isNotBlank() },
    description = description?.takeIf { it.isNotBlank() },
    genres = genres.orEmpty(),
  )

