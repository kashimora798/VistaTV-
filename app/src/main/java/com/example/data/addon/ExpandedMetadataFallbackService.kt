package com.example.data.addon

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class CachedMetaPatch(
  val key: String = "",
  val title: String? = null,
  val description: String? = null,
  val poster: String? = null,
  val background: String? = null,
  val logo: String? = null,
  val imdbRating: String? = null,
  val rottenTomatoesRating: String? = null,
  val year: String? = null,
  val episodes: List<CachedEpisodePatch> = emptyList(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class CachedEpisodePatch(
  val season: Int = 1,
  val episode: Int = 1,
  val title: String? = null,
  val overview: String? = null,
  val thumbnail: String? = null,
  val released: String? = null,
)

/**
 * Expanded Metadata Fallback Chain (layered behind primary TMDB, Metahub, and Cinemeta):
 *  - Fanart.tv (optional API key): crisp transparent HD ClearLogos & 16:9 landscape thumbs
 *  - TVMaze (no key): missing TV episode titles, summaries, and stills
 *  - AniList + Kitsu (no key): anime titles, posters/banners/logos, and episode metadata
 *  - OMDb (optional API key): IMDb / Rotten Tomatoes ratings fallback
 *
 * Results are cached locally on disk (`meta_enrichment_cache.json`) for instant repeat opens.
 */
class ExpandedMetadataFallbackService(
  private val cacheFile: File? = null,
) {
  private val gson = Gson()
  private val lock = Any()
  private var memoryCache: LinkedHashMap<String, CachedMetaPatch>? = null

  companion object {
    private const val MAX_CACHE_ENTRIES = 180
    private const val CACHE_TTL_MS = 14L * 24L * 60L * 60L * 1000L
    private const val TVMAZE_BASE = "https://api.tvmaze.com"
    private const val ANILIST_GRAPHQL = "https://graphql.anilist.co"
    private const val KITSU_BASE = "https://kitsu.io/api/edge"
    private const val FANART_BASE = "https://webservice.fanart.tv/v3"
    private const val OMDB_BASE = "https://www.omdbapi.com"

    fun buildCacheKey(type: String, id: String, title: String, year: String?): String =
      listOf(
        type.trim().lowercase(),
        id.trim().lowercase(),
        title.trim().lowercase(),
        year?.trim()?.take(4).orEmpty(),
      ).joinToString("|")

    fun looksLikeAnime(meta: StremioMetaDetail, item: VodCatalogItem): Boolean {
      val hay =
        buildString {
          append(meta.id).append(' ')
          append(item.id).append(' ')
          append(meta.genres.orEmpty().joinToString(" ")).append(' ')
          append(item.genres.orEmpty().joinToString(" ")).append(' ')
          append(meta.type).append(' ')
          append(item.type)
        }.lowercase()
      return hay.contains("anime") ||
        hay.contains("kitsu") ||
        hay.contains("anilist") ||
        hay.contains("mal:")
    }

    /**
     * Merges a fallback [patch] into [base] without clobbering existing primary metadata.
     * Exception: HD ClearLogo from Fanart.tv can upgrade missing or low-res Metahub logos.
     */
    fun mergeFallbackMetadata(
      base: StremioMetaDetail,
      patch: CachedMetaPatch,
      allowLogoUpgrade: Boolean = false,
    ): StremioMetaDetail {
      val mergedName = base.name.ifBlank { patch.title.orEmpty() }
      val mergedDesc = base.description?.takeIf { it.isNotBlank() } ?: patch.description?.takeIf { it.isNotBlank() }
      val mergedPoster = base.poster?.takeIf { it.isNotBlank() } ?: patch.poster?.takeIf { it.isNotBlank() }
      val mergedBg = base.background?.takeIf { it.isNotBlank() } ?: patch.background?.takeIf { it.isNotBlank() }
      val mergedLogo =
        when {
          !patch.logo.isNullOrBlank() &&
            (base.logo.isNullOrBlank() || (allowLogoUpgrade && base.logo.contains("metahub.space", ignoreCase = true))) ->
            patch.logo
          else -> base.logo
        }
      val mergedRating =
        when {
          !base.imdbRating.isNullOrBlank() -> base.imdbRating
          !patch.imdbRating.isNullOrBlank() && !patch.rottenTomatoesRating.isNullOrBlank() ->
            "${patch.imdbRating} · RT ${patch.rottenTomatoesRating}"
          !patch.imdbRating.isNullOrBlank() -> patch.imdbRating
          !patch.rottenTomatoesRating.isNullOrBlank() -> "RT ${patch.rottenTomatoesRating}"
          else -> null
        }
      val mergedYear = base.displayYear ?: patch.year?.takeIf { it.isNotBlank() }

      val mergedVideos =
        if (patch.episodes.isEmpty()) {
          base.videos
        } else {
          val epIndex = patch.episodes.associateBy { it.season to it.episode }
          if (base.videos.isNullOrEmpty()) {
            patch.episodes.map { ep ->
              StremioVideo(
                id = "${base.id}:${ep.season}:${ep.episode}",
                title = ep.title,
                season = ep.season,
                episode = ep.episode,
                overview = ep.overview,
                thumbnail = ep.thumbnail,
                released = ep.released,
              )
            }
          } else {
            base.videos.map { vid ->
              val key = (vid.season ?: 1) to vid.resolvedEpisodeNumber
              val epPatch = epIndex[key] ?: return@map vid
              vid.copy(
                title = vid.title?.takeIf { it.isNotBlank() } ?: epPatch.title,
                overview = vid.overview?.takeIf { it.isNotBlank() } ?: epPatch.overview,
                thumbnail = vid.thumbnail?.takeIf { it.isNotBlank() } ?: epPatch.thumbnail,
                released = vid.released?.takeIf { it.isNotBlank() } ?: epPatch.released,
              )
            }
          }
        }

      return base.copy(
        name = mergedName,
        description = mergedDesc,
        poster = mergedPoster,
        background = mergedBg,
        logo = mergedLogo,
        imdbRating = mergedRating,
        releaseInfo = base.releaseInfo ?: mergedYear,
        videos = mergedVideos,
      )
    }

    fun combinePatches(primary: CachedMetaPatch, secondary: CachedMetaPatch): CachedMetaPatch {
      val episodeMap = LinkedHashMap<Pair<Int, Int>, CachedEpisodePatch>()
      (secondary.episodes + primary.episodes).forEach { ep ->
        val k = ep.season to ep.episode
        val prev = episodeMap[k]
        episodeMap[k] =
          if (prev == null) ep
          else {
            prev.copy(
              title = prev.title?.takeIf { it.isNotBlank() } ?: ep.title,
              overview = prev.overview?.takeIf { it.isNotBlank() } ?: ep.overview,
              thumbnail = prev.thumbnail?.takeIf { it.isNotBlank() } ?: ep.thumbnail,
              released = prev.released?.takeIf { it.isNotBlank() } ?: ep.released,
            )
          }
      }
      return CachedMetaPatch(
        key = primary.key.ifBlank { secondary.key },
        title = primary.title?.takeIf { it.isNotBlank() } ?: secondary.title,
        description = primary.description?.takeIf { it.isNotBlank() } ?: secondary.description,
        poster = primary.poster?.takeIf { it.isNotBlank() } ?: secondary.poster,
        background = primary.background?.takeIf { it.isNotBlank() } ?: secondary.background,
        logo = primary.logo?.takeIf { it.isNotBlank() } ?: secondary.logo,
        imdbRating = primary.imdbRating?.takeIf { it.isNotBlank() } ?: secondary.imdbRating,
        rottenTomatoesRating =
          primary.rottenTomatoesRating?.takeIf { it.isNotBlank() } ?: secondary.rottenTomatoesRating,
        year = primary.year?.takeIf { it.isNotBlank() } ?: secondary.year,
        episodes = episodeMap.values.sortedWith(compareBy({ it.season }, { it.episode })),
        updatedAtMs = System.currentTimeMillis(),
      )
    }
  }

  fun getCachedPatch(key: String): CachedMetaPatch? {
    val map = ensureLoaded()
    synchronized(lock) {
      val entry = map[key] ?: return null
      if (System.currentTimeMillis() - entry.updatedAtMs > CACHE_TTL_MS) {
        map.remove(key)
        return null
      }
      return entry
    }
  }

  fun putCachedPatch(key: String, patch: CachedMetaPatch) {
    val map = ensureLoaded()
    synchronized(lock) {
      map.remove(key)
      map[key] = patch.copy(key = key, updatedAtMs = System.currentTimeMillis())
      while (map.size > MAX_CACHE_ENTRIES) {
        val oldest = map.entries.firstOrNull()?.key ?: break
        map.remove(oldest)
      }
      persistLocked(map)
    }
  }

  private fun ensureLoaded(): LinkedHashMap<String, CachedMetaPatch> {
    synchronized(lock) {
      memoryCache?.let { return it }
      val loaded = LinkedHashMap<String, CachedMetaPatch>()
      val file = cacheFile
      if (file != null && file.exists()) {
        runCatching {
          val raw = file.readText(Charsets.UTF_8)
          val type = object : TypeToken<LinkedHashMap<String, CachedMetaPatch>>() {}.type
          val parsed: LinkedHashMap<String, CachedMetaPatch>? = gson.fromJson(raw, type)
          if (parsed != null) loaded.putAll(parsed)
        }
      }
      memoryCache = loaded
      return loaded
    }
  }

  private fun persistLocked(map: LinkedHashMap<String, CachedMetaPatch>) {
    val file = cacheFile ?: return
    runCatching {
      file.parentFile?.mkdirs()
      val tmp = File(file.parentFile, "${file.name}.tmp")
      tmp.writeText(gson.toJson(map), Charsets.UTF_8)
      if (!tmp.renameTo(file)) {
        file.writeText(gson.toJson(map), Charsets.UTF_8)
        tmp.delete()
      }
    }
  }

  suspend fun enrichWithFallbacks(
    item: VodCatalogItem,
    baseMeta: StremioMetaDetail,
    fanartApiKey: String = "",
    omdbApiKey: String = "",
  ): StremioMetaDetail =
    withContext(Dispatchers.IO) {
      val title = baseMeta.resolvedDisplayName().ifBlank { item.name }.trim()
      val year = baseMeta.displayYear ?: item.year
      val cacheKey = buildCacheKey(baseMeta.type.ifBlank { item.type }, baseMeta.id.ifBlank { item.id }, title, year)
      val cached = getCachedPatch(cacheKey)
      if (cached != null) {
        return@withContext mergeFallbackMetadata(
          base = baseMeta,
          patch = cached,
          allowLogoUpgrade = fanartApiKey.isNotBlank(),
        )
      }

      val isSeries =
        baseMeta.type.equals("series", ignoreCase = true) ||
          item.type.equals("series", ignoreCase = true) ||
          !baseMeta.videos.isNullOrEmpty()
      val isAnime = looksLikeAnime(baseMeta, item)
      val imdbId = baseMeta.resolvedImdbId() ?: item.id.takeIf { it.startsWith("tt", ignoreCase = true) }
      val needsEpisodeFill =
        isSeries && (baseMeta.videos.isNullOrEmpty() || baseMeta.videos.any {
          it.displayOverview.isNullOrBlank() || it.thumbnail.isNullOrBlank() || it.title.isNullOrBlank()
        })
      val needsRating = baseMeta.imdbRating.isNullOrBlank()
      val cleanFanart = fanartApiKey.trim()
      val cleanOmdb = omdbApiKey.trim()

      val patch =
        try {
          withTimeoutOrNull(4_500L) {
            coroutineScope {
              val fanartDef =
                if (cleanFanart.isNotBlank() && !imdbId.isNullOrBlank()) {
                  async { runCatching { fetchFanartPatch(imdbId, isSeries, cleanFanart) }.getOrNull() }
                } else null

              val tvmazeDef =
                if (isSeries && needsEpisodeFill && (imdbId != null || title.isNotBlank())) {
                  async { runCatching { fetchTvMazePatch(imdbId, title) }.getOrNull() }
                } else null

              val animeDef =
                if (isAnime && title.isNotBlank()) {
                  async {
                    val anilist = runCatching { fetchAniListPatch(title) }.getOrNull()
                    val kitsu = runCatching { fetchKitsuPatch(title) }.getOrNull()
                    when {
                      anilist != null && kitsu != null -> combinePatches(anilist, kitsu)
                      else -> anilist ?: kitsu
                    }
                  }
                } else null

              val omdbDef =
                if (cleanOmdb.isNotBlank() && needsRating && (imdbId != null || title.isNotBlank())) {
                  async { runCatching { fetchOmdbPatch(imdbId, title, year, cleanOmdb) }.getOrNull() }
                } else null

              listOfNotNull(fanartDef?.await(), tvmazeDef?.await(), animeDef?.await(), omdbDef?.await())
                .reduceOrNull { acc, next -> combinePatches(acc, next) }
            }
          }
        } catch (_: Throwable) {
          null
        }

      if (patch != null) {
        putCachedPatch(cacheKey, patch)
        mergeFallbackMetadata(
          base = baseMeta,
          patch = patch,
          allowLogoUpgrade = cleanFanart.isNotBlank(),
        )
      } else {
        baseMeta
      }
    }

  private fun fetchFanartPatch(imdbId: String, isSeries: Boolean, apiKey: String): CachedMetaPatch? {
    val endpoint = if (isSeries) "tv" else "movies"
    val raw = httpGet("$FANART_BASE/$endpoint/${enc(imdbId)}?api_key=${enc(apiKey)}") ?: return null
    val obj = JsonParser.parseString(raw).asJsonObject
    val logo =
      firstFanartUrl(obj, if (isSeries) listOf("hdtvlogo", "clearlogo") else listOf("hdmovielogo", "movielogo"))
    val thumb =
      firstFanartUrl(obj, if (isSeries) listOf("tvthumb", "showbackground") else listOf("moviethumb", "moviebackground"))
    val poster =
      firstFanartUrl(obj, if (isSeries) listOf("tvposter") else listOf("movieposter"))
    if (logo == null && thumb == null && poster == null) return null
    return CachedMetaPatch(logo = logo, background = thumb, poster = poster)
  }

  private fun firstFanartUrl(obj: com.google.gson.JsonObject, keys: List<String>): String? {
    for (k in keys) {
      val arr = obj.getAsJsonArray(k) ?: continue
      val best =
        arr.mapNotNull { el -> el.asJsonObject }
          .sortedByDescending { item ->
            val lang = item.get("lang")?.asString.orEmpty()
            if (lang.equals("en", ignoreCase = true)) 100 else 0
          }
          .firstOrNull()
          ?.get("url")
          ?.asString
          ?.takeIf { it.isNotBlank() }
      if (best != null) return best
    }
    return null
  }

  private fun fetchTvMazePatch(imdbId: String?, title: String): CachedMetaPatch? {
    val showJson =
      (if (!imdbId.isNullOrBlank()) httpGet("$TVMAZE_BASE/lookup/shows?imdb=${enc(imdbId)}") else null)
        ?: httpGet("$TVMAZE_BASE/singlesearch/shows?q=${enc(title)}&embed=episodes")
        ?: return null
    val showObj = JsonParser.parseString(showJson).asJsonObject
    val showId = showObj.get("id")?.asInt
    val episodesArray =
      showObj.getAsJsonObject("_embedded")?.getAsJsonArray("episodes")
        ?: (if (showId != null) {
          httpGet("$TVMAZE_BASE/shows/$showId/episodes")?.let { JsonParser.parseString(it).asJsonArray }
        } else null)
    val episodes =
      episodesArray?.mapNotNull { el ->
        val ep = el.asJsonObject
        val season = ep.get("season")?.asInt ?: 1
        val number = ep.get("number")?.asInt ?: return@mapNotNull null
        val epName = ep.get("name")?.asString?.takeIf { it.isNotBlank() }
        val rawSummary = ep.get("summary")?.asString.orEmpty()
        val summary = rawSummary.replace(Regex("""<[^>]+>"""), "").trim().takeIf { it.isNotBlank() }
        val img =
          ep.getAsJsonObject("image")?.let { imgObj ->
            imgObj.get("original")?.asString?.takeIf { it.isNotBlank() }
              ?: imgObj.get("medium")?.asString?.takeIf { it.isNotBlank() }
          }
        val airdate = ep.get("airdate")?.asString?.takeIf { it.isNotBlank() }
        CachedEpisodePatch(
          season = season,
          episode = number,
          title = epName,
          overview = summary,
          thumbnail = img,
          released = airdate,
        )
      }.orEmpty()

    val summary =
      showObj.get("summary")?.asString.orEmpty().replace(Regex("""<[^>]+>"""), "").trim().takeIf { it.isNotBlank() }
    val poster =
      showObj.getAsJsonObject("image")?.let {
        it.get("original")?.asString?.takeIf { s -> s.isNotBlank() }
          ?: it.get("medium")?.asString?.takeIf { s -> s.isNotBlank() }
      }
    if (episodes.isEmpty() && summary == null && poster == null) return null
    return CachedMetaPatch(
      title = showObj.get("name")?.asString?.takeIf { it.isNotBlank() },
      description = summary,
      poster = poster,
      episodes = episodes,
    )
  }

  private fun fetchAniListPatch(title: String): CachedMetaPatch? {
    val query =
      """
      query (${"$"}search: String) {
        Media(search: ${"$"}search, type: ANIME) {
          title { english romaji }
          description(asHtml: false)
          bannerImage
          coverImage { extraLarge large }
          averageScore
          seasonYear
          streamingEpisodes { title thumbnail }
        }
      }
      """.trimIndent()
    val payload =
      gson.toJson(
        mapOf(
          "query" to query,
          "variables" to mapOf("search" to title),
        )
      )
    val raw = httpPostJson(ANILIST_GRAPHQL, payload) ?: return null
    val media =
      JsonParser.parseString(raw)
        .asJsonObject
        .getAsJsonObject("data")
        ?.getAsJsonObject("Media")
        ?: return null
    val titleObj = media.getAsJsonObject("title")
    val resolvedTitle =
      titleObj?.get("english")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        ?: titleObj?.get("romaji")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
    val desc =
      media.get("description")?.takeIf { !it.isJsonNull }?.asString
        ?.replace(Regex("""<[^>]+>"""), "")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    val banner = media.get("bannerImage")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
    val cover =
      media.getAsJsonObject("coverImage")?.let { img ->
        img.get("extraLarge")?.takeIf { !it.isJsonNull }?.asString
          ?: img.get("large")?.takeIf { !it.isJsonNull }?.asString
      }
    val score =
      media.get("averageScore")?.takeIf { !it.isJsonNull }?.asInt?.let {
        String.format(java.util.Locale.US, "%.1f", it / 10.0)
      }
    val year = media.get("seasonYear")?.takeIf { !it.isJsonNull }?.asInt?.toString()
    val streamEps =
      media.getAsJsonArray("streamingEpisodes")?.mapIndexedNotNull { idx, el ->
        val ep = el.asJsonObject
        val epTitle = ep.get("title")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        val thumb = ep.get("thumbnail")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        if (epTitle == null && thumb == null) null
        else CachedEpisodePatch(season = 1, episode = idx + 1, title = epTitle, thumbnail = thumb)
      }.orEmpty()
    return CachedMetaPatch(
      title = resolvedTitle,
      description = desc,
      poster = cover,
      background = banner,
      imdbRating = score,
      year = year,
      episodes = streamEps,
    )
  }

  private fun fetchKitsuPatch(title: String): CachedMetaPatch? {
    val raw = httpGet("$KITSU_BASE/anime?filter[text]=${enc(title)}&page[limit]=1") ?: return null
    val dataArr = JsonParser.parseString(raw).asJsonObject.getAsJsonArray("data") ?: return null
    val first = dataArr.firstOrNull()?.asJsonObject ?: return null
    val attrs = first.getAsJsonObject("attributes") ?: return null
    val titles = attrs.getAsJsonObject("titles")
    val resolvedTitle =
      titles?.get("en")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        ?: titles?.get("en_jp")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        ?: attrs.get("canonicalTitle")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
    val synopsis = attrs.get("synopsis")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
    val poster = attrs.getAsJsonObject("posterImage")?.get("original")?.takeIf { !it.isJsonNull }?.asString
    val cover = attrs.getAsJsonObject("coverImage")?.get("original")?.takeIf { !it.isJsonNull }?.asString
    val rating =
      attrs.get("averageRating")?.takeIf { !it.isJsonNull }?.asString?.toDoubleOrNull()?.let {
        String.format(java.util.Locale.US, "%.1f", it / 10.0)
      }
    val year = attrs.get("startDate")?.takeIf { !it.isJsonNull }?.asString?.take(4)
    return CachedMetaPatch(
      title = resolvedTitle,
      description = synopsis,
      poster = poster,
      background = cover,
      imdbRating = rating,
      year = year,
    )
  }

  private fun fetchOmdbPatch(imdbId: String?, title: String, year: String?, apiKey: String): CachedMetaPatch? {
    val url =
      if (!imdbId.isNullOrBlank()) {
        "$OMDB_BASE/?i=${enc(imdbId)}&apikey=${enc(apiKey)}"
      } else {
        val yParam = year?.filter { it.isDigit() }?.take(4)?.takeIf { it.length == 4 }?.let { "&y=$it" }.orEmpty()
        "$OMDB_BASE/?t=${enc(title)}$yParam&apikey=${enc(apiKey)}"
      }
    val raw = httpGet(url) ?: return null
    val obj = JsonParser.parseString(raw).asJsonObject
    if (obj.get("Response")?.asString.equals("False", ignoreCase = true)) return null
    val imdb = obj.get("imdbRating")?.asString?.takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }
    val rt =
      obj.getAsJsonArray("Ratings")
        ?.firstOrNull { el ->
          el.asJsonObject.get("Source")?.asString.equals("Rotten Tomatoes", ignoreCase = true)
        }
        ?.asJsonObject
        ?.get("Value")
        ?.asString
        ?.takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }
    val plot = obj.get("Plot")?.asString?.takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }
    if (imdb == null && rt == null && plot == null) return null
    return CachedMetaPatch(imdbRating = imdb, rottenTomatoesRating = rt, description = plot)
  }

  private fun httpGet(url: String): String? =
    runCatching {
      val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 3_000
        readTimeout = 4_000
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "VistaTV/1.3")
      }
      try {
        if (conn.responseCode !in 200..299) null
        else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()

  private fun httpPostJson(url: String, jsonBody: String): String? =
    runCatching {
      val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 3_000
        readTimeout = 4_000
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "VistaTV/1.3")
      }
      try {
        conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) null
        else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()

  private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
