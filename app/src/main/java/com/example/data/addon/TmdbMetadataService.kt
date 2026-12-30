package com.example.data.addon

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request

enum class TmdbConnectionStatus {
  NONE,
  VERIFYING,
  CONNECTED,
  INVALID,
}

data class TmdbTitleArtwork(
  val tmdbId: Int,
  val mediaType: String,
  val posterUrl: String? = null,
  val backdropUrl: String? = null,
  val logoUrl: String? = null,
)

/**
 * Optional TMDB v3 metadata & high-resolution artwork service.
 * Enriches Movies, Series, Hero Carousel items, and NFSM/Series episodes when a user-supplied
 * key (`vista_tmdb_api_key`) is configured and valid, falling back silently to Metahub /large/
 * and Cinemeta on empty key or any request failure.
 */
class TmdbMetadataService(
  private val httpClient: OkHttpClient = defaultHttpClient,
  private val apiBaseUrl: String = DEFAULT_API_BASE_URL,
  private val imageBaseUrl: String = IMAGE_BASE_URL,
) {

  private data class TmdbTarget(
    val tmdbId: Int,
    val mediaType: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
  )

  private val targetCache = ConcurrentHashMap<String, TmdbTarget>()
  private val artworkCache = ConcurrentHashMap<String, TmdbTitleArtwork>()
  private val seasonStillsCache = ConcurrentHashMap<String, Map<Int, String>>()
  private val personCache = ConcurrentHashMap<String, VodCastPersonDetail>()
  private val entityCache = ConcurrentHashMap<String, Pair<List<TmdbProductionEntity>, List<TmdbProductionEntity>>>()
  private val fullDetailCache = ConcurrentHashMap<String, StremioMetaDetail>()

  fun clearCaches() {
    targetCache.clear()
    artworkCache.clear()
    seasonStillsCache.clear()
    personCache.clear()
    entityCache.clear()
    fullDetailCache.clear()
  }

  /**
   * Pings `https://api.themoviedb.org/3/configuration?api_key={key}` to verify a v3 TMDB key.
   */
  suspend fun verifyApiKey(apiKey: String): Boolean =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext false
      val base = apiBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val url = "$base/configuration?api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext false
      runCatching {
        val obj = JsonParser.parseString(body).asJsonObject
        obj.has("images") && obj.get("images").isJsonObject
      }.getOrDefault(false)
    }

  suspend fun resolveTitleArtwork(
    apiKey: String,
    itemId: String,
    itemType: String,
    title: String? = null,
    year: String? = null,
  ): TmdbTitleArtwork? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanId = itemId.trim()
      if (cleanKey.isBlank() || cleanId.isBlank()) return@withContext null

      val mediaType = normalizeMediaType(itemType)
      val artKey = "${cleanKey.hashCode()}|$mediaType|$cleanId"
      artworkCache[artKey]?.let { return@withContext it }

      val target = resolveTmdbTarget(cleanKey, cleanId, mediaType, title, year) ?: return@withContext null
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val base = apiBaseUrl.trimEnd('/')

      val imagesUrl =
        "$base/${target.mediaType}/${target.tmdbId}/images?include_image_language=en,hi,null&api_key=$encodedKey"
      val imagesObj =
        executeGetOrNull(imagesUrl)?.let { body ->
          runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
        }

      var fallbackPosterPath = target.posterPath
      var fallbackBackdropPath = target.backdropPath
      if (fallbackPosterPath.isNullOrBlank() || fallbackBackdropPath.isNullOrBlank()) {
        val detailsUrl = "$base/${target.mediaType}/${target.tmdbId}?api_key=$encodedKey"
        executeGetOrNull(detailsUrl)?.let { body ->
          runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()?.let { obj ->
            if (fallbackPosterPath.isNullOrBlank()) {
              fallbackPosterPath = obj.optString("poster_path")
            }
            if (fallbackBackdropPath.isNullOrBlank()) {
              fallbackBackdropPath = obj.optString("backdrop_path")
            }
          }
        }
      }

      val posterPath =
        pickBestPosterPath(imagesObj?.optArray("posters"))
          ?: fallbackPosterPath
      val backdropPath =
        pickBestTextlessBackdropPath(imagesObj?.optArray("backdrops"))
          ?: fallbackBackdropPath
      val logoPath = pickBestLogoPath(imagesObj?.optArray("logos"))

      val imgBase = imageBaseUrl.trimEnd('/')
      val resolved =
        TmdbTitleArtwork(
          tmdbId = target.tmdbId,
          mediaType = target.mediaType,
          posterUrl = posterPath?.let { "$imgBase/w780$it" },
          backdropUrl = backdropPath?.let { "$imgBase/w1280$it" },
          logoUrl = logoPath?.let { "$imgBase/w500$it" },
        )
      artworkCache[artKey] = resolved
      resolved
    }

  suspend fun fetchSeasonEpisodeStills(
    apiKey: String,
    itemId: String,
    seasonNumber: Int,
    title: String? = null,
    year: String? = null,
  ): Map<Int, String> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanId = itemId.trim()
      if (cleanKey.isBlank() || cleanId.isBlank() || seasonNumber < 0) return@withContext emptyMap()

      val cacheKey = "${cleanKey.hashCode()}|$cleanId|s$seasonNumber"
      seasonStillsCache[cacheKey]?.let { return@withContext it }

      val target = resolveTmdbTarget(cleanKey, cleanId, "tv", title, year) ?: return@withContext emptyMap()
      if (target.mediaType != "tv") return@withContext emptyMap()

      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val base = apiBaseUrl.trimEnd('/')
      val seasonUrl = "$base/tv/${target.tmdbId}/season/$seasonNumber?api_key=$encodedKey"
      val body = executeGetOrNull(seasonUrl) ?: return@withContext emptyMap()

      val imgBase = imageBaseUrl.trimEnd('/')
      val stills =
        runCatching {
          val obj = JsonParser.parseString(body).asJsonObject
          val episodes = obj.optArray("episodes") ?: return@runCatching emptyMap()
          buildMap {
            episodes.forEach { el ->
              val epObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
              val epNum = epObj.optInt("episode_number") ?: return@forEach
              val stillPath = epObj.optString("still_path") ?: return@forEach
              put(epNum, "$imgBase/w500$stillPath")
            }
          }
        }.getOrDefault(emptyMap())

      if (stills.isNotEmpty()) {
        seasonStillsCache[cacheKey] = stills
      }
      stills
    }

  suspend fun enrichCatalogItem(apiKey: String, item: VodCatalogItem): VodCatalogItem {
    val fallback = applyFallbackArtwork(item)
    val cleanKey = apiKey.trim()
    if (cleanKey.isBlank()) return fallback
    val artwork =
      runCatching {
        resolveTitleArtwork(cleanKey, item.id, item.type, item.name, item.year)
      }.getOrNull() ?: return fallback
    return fallback.copy(
      poster = artwork.posterUrl ?: fallback.poster,
      background = artwork.backdropUrl ?: fallback.background,
      logo = artwork.logoUrl ?: fallback.logo,
    )
  }

  suspend fun enrichCatalogItems(
    apiKey: String,
    items: List<VodCatalogItem>,
    maxItems: Int = items.size,
  ): List<VodCatalogItem> = coroutineScope {
    val cleanKey = apiKey.trim()
    if (cleanKey.isBlank()) {
      return@coroutineScope items.map(::applyFallbackArtwork)
    }
    items.mapIndexed { index, item ->
      if (index < maxItems) {
        async { enrichCatalogItem(cleanKey, item) }
      } else {
        async { applyFallbackArtwork(item) }
      }
    }.map { it.await() }
  }

  suspend fun enrichMetaDetail(
    apiKey: String,
    meta: StremioMetaDetail,
    seasonNumber: Int? = null,
  ): StremioMetaDetail {
    val fallbackMeta = applyFallbackArtwork(meta)
    val cleanKey = apiKey.trim()
    if (cleanKey.isBlank()) return fallbackMeta

    return coroutineScope {
      val artDeferred = async {
        runCatching {
          resolveTitleArtwork(cleanKey, meta.id, meta.type, meta.name, meta.displayYear)
        }.getOrNull()
      }
      val entitiesDeferred = async {
        if (fallbackMeta.productionHouses.isNotEmpty() || fallbackMeta.streamingPlatforms.isNotEmpty()) {
          fallbackMeta.productionHouses to fallbackMeta.streamingPlatforms
        } else {
          runCatching {
            fetchProductionAndPlatforms(
              apiKey = cleanKey,
              itemId = meta.id,
              itemType = meta.type,
              title = meta.name,
              year = meta.displayYear,
            )
          }.getOrDefault(emptyList<TmdbProductionEntity>() to emptyList<TmdbProductionEntity>())
        }
      }
      val isSeries = normalizeMediaType(meta.type) == "tv"
      val stillsDeferred =
        if (isSeries && seasonNumber != null) {
          async {
            runCatching {
              fetchSeasonEpisodeStills(cleanKey, meta.id, seasonNumber, meta.name, meta.displayYear)
            }.getOrDefault(emptyMap())
          }
        } else {
          null
        }

      val artwork = artDeferred.await()
      val (houses, platforms) = entitiesDeferred.await()
      val stills = stillsDeferred?.await().orEmpty()

      val updatedVideos =
        if (stills.isEmpty()) {
          fallbackMeta.videos
        } else {
          fallbackMeta.videos?.map { vid ->
            if ((vid.season ?: 1) == seasonNumber) {
              val stillUrl = stills[vid.resolvedEpisodeNumber]
              if (!stillUrl.isNullOrBlank()) vid.copy(thumbnail = stillUrl) else vid
            } else {
              vid
            }
          }
        }

      fallbackMeta.copy(
        poster = artwork?.posterUrl ?: fallbackMeta.poster,
        background = artwork?.backdropUrl ?: fallbackMeta.background,
        logo = artwork?.logoUrl ?: fallbackMeta.logo,
        videos = updatedVideos,
        productionHouses = houses.ifEmpty { fallbackMeta.productionHouses },
        streamingPlatforms = platforms.ifEmpty { fallbackMeta.streamingPlatforms },
      )
    }
  }

  suspend fun fetchProductionAndPlatforms(
    apiKey: String,
    itemId: String,
    itemType: String,
    title: String? = null,
    year: String? = null,
  ): Pair<List<TmdbProductionEntity>, List<TmdbProductionEntity>> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext emptyList<TmdbProductionEntity>() to emptyList()
      val mediaType = normalizeMediaType(itemType)
      val cacheKey = "${cleanKey.hashCode()}|$mediaType|$itemId"
      entityCache[cacheKey]?.let { return@withContext it }

      val target = resolveTmdbTarget(cleanKey, itemId, mediaType, title, year)
        ?: return@withContext emptyList<TmdbProductionEntity>() to emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val url = "$base/${target.mediaType}/${target.tmdbId}?append_to_response=watch/providers&api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext emptyList<TmdbProductionEntity>() to emptyList()
      val obj = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
        ?: return@withContext emptyList<TmdbProductionEntity>() to emptyList()
      val parsed = parseProductionAndPlatforms(obj)
      if (parsed.first.isNotEmpty() || parsed.second.isNotEmpty()) {
        entityCache[cacheKey] = parsed
      }
      parsed
    }

  private fun parseProductionAndPlatforms(detailObj: JsonObject): Pair<List<TmdbProductionEntity>, List<TmdbProductionEntity>> {
    val imgBase = imageBaseUrl.trimEnd('/')
    val houses =
      detailObj.optArray("production_companies")
        ?.mapNotNull { el ->
          val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
          val id = o.optInt("id") ?: return@mapNotNull null
          val name = o.optString("name") ?: return@mapNotNull null
          val logo = o.optString("logo_path")?.let { "$imgBase/w300$it" }
          val country = o.optString("origin_country")
          TmdbProductionEntity(
            id = id,
            name = name,
            logoUrl = logo,
            kind = TmdbEntityKind.COMPANY,
            originCountry = country,
            isNetwork = false,
          )
        }
        .orEmpty()
        .distinctBy { it.id }

    val platformMap = LinkedHashMap<Int, TmdbProductionEntity>()
    detailObj.optArray("networks")?.forEach { el ->
      val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
      val id = o.optInt("id") ?: return@forEach
      val name = o.optString("name") ?: return@forEach
      val logo = o.optString("logo_path")?.let { "$imgBase/w300$it" }
      val country = o.optString("origin_country")
      platformMap[id] =
        TmdbProductionEntity(
          id = id,
          name = name,
          logoUrl = logo,
          kind = TmdbEntityKind.PLATFORM,
          originCountry = country,
          isNetwork = true,
        )
    }

    val watchResults =
      detailObj.getAsJsonObject("watch/providers")?.getAsJsonObject("results")
    if (watchResults != null) {
      val preferredRegions = listOf("IN", "US", "GB", "CA", "JP")
      val regionKeys =
        preferredRegions.filter { watchResults.has(it) } +
          watchResults.keySet().filterNot { it in preferredRegions }.take(3)
      for (region in regionKeys) {
        val regObj = watchResults.getAsJsonObject(region) ?: continue
        val buckets = listOf("flatrate", "free", "ads", "rent", "buy")
        for (bucket in buckets) {
          regObj.optArray(bucket)?.forEach { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val pid = o.optInt("provider_id") ?: return@forEach
            val pname = o.optString("provider_name") ?: return@forEach
            val logo = o.optString("logo_path")?.let { "$imgBase/w300$it" }
            if (!platformMap.containsKey(pid)) {
              platformMap[pid] =
                TmdbProductionEntity(
                  id = pid,
                  name = pname,
                  logoUrl = logo,
                  kind = TmdbEntityKind.PLATFORM,
                  originCountry = region,
                  isNetwork = false,
                )
            }
          }
        }
        if (platformMap.isNotEmpty() && region in listOf("IN", "US")) break
      }
    }

    return houses to platformMap.values.toList()
  }

  /**
   * Builds a complete [StremioMetaDetail] directly from TMDB v3 metadata (including 2026/upcoming,
   * regional Indian cinema, production houses, streaming platforms, cast, trailers, and episodes).
   */
  suspend fun fetchFullMetaDetail(
    apiKey: String,
    itemType: String,
    itemId: String,
    title: String? = null,
    year: String? = null,
  ): StremioMetaDetail? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext null
      val mediaType = normalizeMediaType(itemType)
      val cacheKey = "${cleanKey.hashCode()}|$mediaType|$itemId"
      fullDetailCache[cacheKey]?.let { return@withContext it }

      val target = resolveTmdbTarget(cleanKey, itemId, mediaType, title, year)
        ?: return@withContext null
      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val url =
        "$base/${target.mediaType}/${target.tmdbId}?append_to_response=credits,videos,images,watch/providers,external_ids&include_image_language=en,hi,null&api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext null
      val obj = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
        ?: return@withContext null

      val stremioType = if (target.mediaType == "tv") "series" else "movie"
      val resolvedImdbId =
        obj.getAsJsonObject("external_ids")?.optString("imdb_id")
          ?.takeIf { it.startsWith("tt", ignoreCase = true) }
          ?: itemId.takeIf { it.startsWith("tt", ignoreCase = true) }
      val finalId = resolvedImdbId ?: "tmdb:${target.tmdbId}"

      val resolvedName =
        (if (target.mediaType == "tv") obj.optString("name") else obj.optString("title"))
          ?: obj.optString("original_title")
          ?: obj.optString("original_name")
          ?: title.orEmpty()
      val overview = obj.optString("overview")
      val releaseDate =
        if (target.mediaType == "tv") obj.optString("first_air_date") else obj.optString("release_date")
      val yearStr = releaseDate?.take(4)?.takeIf { it.length == 4 }
      val rating = obj.optDouble("vote_average")?.takeIf { it > 0.0 }?.let {
        String.format(java.util.Locale.US, "%.1f", it)
      }
      val runtimeStr =
        if (target.mediaType == "tv") {
          obj.optArray("episode_run_time")?.firstOrNull()?.takeIf { it.isJsonPrimitive }?.asInt?.let { "${it}m" }
        } else {
          obj.optInt("runtime")?.takeIf { it > 0 }?.let { "${it} min" }
        }
      val countries =
        obj.optArray("production_countries")
          ?.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject?.optString("name") }
          .orEmpty()
          .ifEmpty {
            obj.optArray("origin_country")?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString }.orEmpty()
          }
      val genres =
        obj.optArray("genres")
          ?.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject?.optString("name") }
          .orEmpty()

      val creditsObj = obj.getAsJsonObject("credits")
      val castNames =
        creditsObj?.optArray("cast")
          ?.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject?.optString("name") }
          .orEmpty()
          .take(25)
      val directors =
        creditsObj?.optArray("crew")
          ?.mapNotNull { el ->
            val c = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            if (c.optString("job").equals("Director", ignoreCase = true)) c.optString("name") else null
          }
          .orEmpty()
          .distinct()
          .ifEmpty {
            obj.optArray("created_by")
              ?.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject?.optString("name") }
              .orEmpty()
          }

      val trailers =
        obj.getAsJsonObject("videos")?.optArray("results")
          ?.mapNotNull { el ->
            val v = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            if (!v.optString("site").equals("YouTube", ignoreCase = true)) return@mapNotNull null
            val key = v.optString("key") ?: return@mapNotNull null
            StremioTrailer(source = key, type = v.optString("type") ?: "Trailer")
          }
          .orEmpty()

      val imagesObj = obj.getAsJsonObject("images")
      val posterPath =
        pickBestPosterPath(imagesObj?.optArray("posters")) ?: obj.optString("poster_path")
      val backdropPath =
        pickBestTextlessBackdropPath(imagesObj?.optArray("backdrops")) ?: obj.optString("backdrop_path")
      val logoPath = pickBestLogoPath(imagesObj?.optArray("logos"))

      val (houses, platforms) = parseProductionAndPlatforms(obj)

      val episodes =
        if (target.mediaType == "tv") {
          val seasonNumbers =
            obj.optArray("seasons")
              ?.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject?.optInt("season_number") }
              ?.filter { it > 0 }
              ?.sorted()
              ?.take(12)
              .orEmpty()
              .ifEmpty { listOf(1) }
          coroutineScope {
            seasonNumbers.map { sNum ->
              async {
                val sUrl = "$base/tv/${target.tmdbId}/season/$sNum?api_key=$encodedKey"
                val sBody = executeGetOrNull(sUrl) ?: return@async emptyList()
                runCatching {
                  val sObj = JsonParser.parseString(sBody).asJsonObject
                  sObj.optArray("episodes")?.mapNotNull { epEl ->
                    val ep = epEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val epNum = ep.optInt("episode_number") ?: return@mapNotNull null
                    val still = ep.optString("still_path")?.let { "$imgBase/w500$it" }
                    val epVote = ep.optDouble("vote_average")?.takeIf { it > 0.0 }?.let {
                      String.format(java.util.Locale.US, "%.1f", it)
                    }
                    StremioVideo(
                      id = "$finalId:$sNum:$epNum",
                      title = ep.optString("name"),
                      season = sNum,
                      episode = epNum,
                      overview = ep.optString("overview"),
                      thumbnail = still,
                      released = ep.optString("air_date"),
                      rating = epVote,
                      runtime = ep.optInt("runtime")?.takeIf { it > 0 }?.let { "${it}m" },
                    )
                  }.orEmpty()
                }.getOrDefault(emptyList())
              }
            }.flatMap { it.await() }
          }
        } else {
          emptyList()
        }

      val detail =
        StremioMetaDetail(
          id = finalId,
          type = stremioType,
          name = resolvedName,
          poster = posterPath?.let { "$imgBase/w780$it" },
          background = backdropPath?.let { "$imgBase/w1280$it" },
          logo = logoPath?.let { "$imgBase/w500$it" },
          description = overview,
          releaseInfo = yearStr,
          released = releaseDate,
          year = yearStr,
          imdbRating = rating,
          runtime = runtimeStr,
          country = countries.joinToString(", ").takeIf { it.isNotBlank() },
          genres = genres,
          cast = castNames,
          director = directors,
          trailers = trailers,
          videos = episodes.takeIf { it.isNotEmpty() },
          productionHouses = houses,
          streamingPlatforms = platforms,
        )
      fullDetailCache[cacheKey] = detail
      detail
    }

  suspend fun searchMoviesAndSeries(
    apiKey: String,
    query: String,
    limitPerType: Int = 24,
  ): Pair<List<VodCatalogItem>, List<VodCatalogItem>> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanQuery = query.trim()
      if (cleanKey.isBlank() || cleanQuery.length < 2) {
        return@withContext emptyList<VodCatalogItem>() to emptyList()
      }
      val base = apiBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val encodedQuery = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())

      coroutineScope {
        val mDef = async {
          val url = "$base/search/movie?query=$encodedQuery&include_adult=false&page=1&api_key=$encodedKey"
          parseTmdbCatalogResults(executeGetOrNull(url), stremioType = "movie", limit = limitPerType, allowMissingPoster = true)
        }
        val sDef = async {
          val url = "$base/search/tv?query=$encodedQuery&include_adult=false&page=1&api_key=$encodedKey"
          parseTmdbCatalogResults(executeGetOrNull(url), stremioType = "series", limit = limitPerType, allowMissingPoster = true)
        }
        mDef.await() to sDef.await()
      }
    }

  suspend fun searchPeople(
    apiKey: String,
    query: String,
    limit: Int = 12,
  ): List<VodCastMember> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanQuery = query.trim()
      if (cleanKey.isBlank() || cleanQuery.length < 2) return@withContext emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val encodedQuery = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())
      val url = "$base/search/person?query=$encodedQuery&include_adult=false&page=1&api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext emptyList()
      runCatching {
        val results = JsonParser.parseString(body).asJsonObject.optArray("results") ?: return@runCatching emptyList()
        results
          .mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
          .mapNotNull { o ->
            val name = o.optString("name") ?: return@mapNotNull null
            val dept = o.optString("known_for_department")
            val profile = o.optString("profile_path")?.let { "$imgBase/w300$it" }
            VodCastMember(name = name, role = dept, photoUrl = profile) to (o.optDouble("popularity") ?: 0.0)
          }
          .sortedByDescending { it.second }
          .map { it.first }
          .distinctBy { it.name.lowercase() }
          .take(limit)
      }.getOrDefault(emptyList())
    }

  suspend fun searchCompanies(
    apiKey: String,
    query: String,
    limit: Int = 12,
  ): List<TmdbProductionEntity> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanQuery = query.trim()
      if (cleanKey.isBlank() || cleanQuery.length < 2) return@withContext emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val encodedQuery = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())
      val url = "$base/search/company?query=$encodedQuery&page=1&api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext emptyList()
      runCatching {
        val results = JsonParser.parseString(body).asJsonObject.optArray("results") ?: return@runCatching emptyList()
        results
          .mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
          .mapNotNull { o ->
            val id = o.optInt("id") ?: return@mapNotNull null
            val name = o.optString("name") ?: return@mapNotNull null
            val logo = o.optString("logo_path")?.let { "$imgBase/w300$it" }
            val country = o.optString("origin_country")
            TmdbProductionEntity(
              id = id,
              name = name,
              logoUrl = logo,
              kind = TmdbEntityKind.COMPANY,
              originCountry = country,
              isNetwork = false,
            )
          }
          .distinctBy { it.id }
          .take(limit)
      }.getOrDefault(emptyList())
    }

  suspend fun searchWatchProviders(
    apiKey: String,
    query: String,
    limit: Int = 12,
  ): List<TmdbProductionEntity> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanQuery = query.trim().lowercase()
      if (cleanKey.isBlank() || cleanQuery.length < 2) return@withContext emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())

      val url = "$base/watch/providers/movie?language=en-US&api_key=$encodedKey"
      val body = executeGetOrNull(url)
      val matchedFromApi =
        if (body != null) {
          runCatching {
            val arr = JsonParser.parseString(body).asJsonObject.optArray("results") ?: return@runCatching emptyList()
            arr.mapNotNull { el ->
              val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
              val pid = o.optInt("provider_id") ?: return@mapNotNull null
              val pname = o.optString("provider_name") ?: return@mapNotNull null
              if (!pname.lowercase().contains(cleanQuery)) return@mapNotNull null
              val logo = o.optString("logo_path")?.let { "$imgBase/w300$it" }
              TmdbProductionEntity(
                id = pid,
                name = pname,
                logoUrl = logo,
                kind = TmdbEntityKind.PLATFORM,
                isNetwork = false,
              )
            }
          }.getOrDefault(emptyList())
        } else {
          emptyList()
        }

      val fallbackKnownPlatforms =
        KNOWN_PLATFORMS.filter { it.name.lowercase().contains(cleanQuery) }

      (matchedFromApi + fallbackKnownPlatforms)
        .distinctBy { it.name.lowercase() }
        .take(limit)
    }

  suspend fun fetchEntityTitles(
    apiKey: String,
    entity: TmdbProductionEntity,
    limit: Int = 24,
  ): List<VodCatalogItem> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val todayDate = currentIsoDateString()
      coroutineScope {
        val mDef = async {
          val url =
            when {
              entity.kind == TmdbEntityKind.COMPANY ->
                "$base/discover/movie?with_companies=${entity.id}&sort_by=primary_release_date.desc&primary_release_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
              !entity.isNetwork ->
                "$base/discover/movie?with_watch_providers=${entity.id}&watch_region=IN&sort_by=primary_release_date.desc&primary_release_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
              else -> null
            }
          if (url == null) emptyList()
          else {
            val primary = parseTmdbDatedCatalogResults(executeGetOrNull(url), "movie", limit)
            if (primary.isNotEmpty() || entity.kind == TmdbEntityKind.COMPANY) primary
            else {
              val usUrl = "$base/discover/movie?with_watch_providers=${entity.id}&watch_region=US&sort_by=primary_release_date.desc&primary_release_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
              parseTmdbDatedCatalogResults(executeGetOrNull(usUrl), "movie", limit)
            }
          }
        }
        val sDef = async {
          val url =
            when {
              entity.kind == TmdbEntityKind.COMPANY ->
                "$base/discover/tv?with_companies=${entity.id}&sort_by=first_air_date.desc&first_air_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
              entity.isNetwork ->
                "$base/discover/tv?with_networks=${entity.id}&sort_by=first_air_date.desc&first_air_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
              else ->
                "$base/discover/tv?with_watch_providers=${entity.id}&watch_region=IN&sort_by=first_air_date.desc&first_air_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
            }
          val primary = parseTmdbDatedCatalogResults(executeGetOrNull(url), "series", limit)
          if (primary.isNotEmpty() || entity.kind == TmdbEntityKind.COMPANY || entity.isNetwork) primary
          else {
            val usUrl = "$base/discover/tv?with_watch_providers=${entity.id}&watch_region=US&sort_by=first_air_date.desc&first_air_date.lte=$todayDate&include_adult=false&api_key=$encodedKey"
            parseTmdbDatedCatalogResults(executeGetOrNull(usUrl), "series", limit)
          }
        }
        (mDef.await() + sDef.await())
          .distinctBy { "${it.second.type}_${it.second.id}" }
          .sortedByDescending { it.first }
          .map { it.second }
          .take(limit)
      }
    }

  suspend fun discoverTitles(
    apiKey: String,
    categoryName: String,
    filters: DiscoverFilterState,
    page: Int = 1,
    limit: Int = 36,
  ): List<VodCatalogItem> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext emptyList()
      val base = apiBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val normCat = categoryName.trim().uppercase()

      val queriesTv = normCat == "SERIES" || normCat == "ANIME"
      val endpoint = if (queriesTv) "discover/tv" else "discover/movie"
      val stremioType = if (queriesTv) "series" else "movie"
      val datePrefix = if (queriesTv) "first_air_date" else "release_date"
      val sortBy =
        if (queriesTv) filters.sortOption.tvSortBy else filters.sortOption.movieSortBy

      val params = mutableListOf(
        "sort_by=$sortBy",
        "include_adult=false",
        "page=${page.coerceAtLeast(1)}",
        "api_key=$encodedKey",
      )

      // Date filters (Specific year overrides Decade)
      val exactYear = filters.year
      val decade = filters.decade
      when {
        exactYear != null && exactYear in 1920..2030 -> {
          params.add("$datePrefix.gte=${exactYear}-01-01")
          params.add("$datePrefix.lte=${exactYear}-12-31")
        }
        decade != null && decade in 1920..2020 -> {
          val endYear = (decade + 9).coerceAtMost(2029)
          params.add("$datePrefix.gte=${decade}-01-01")
          params.add("$datePrefix.lte=${endYear}-12-31")
        }
        filters.sortOption == DiscoverSortOption.LATEST -> {
          params.add("$datePrefix.lte=2027-12-31")
        }
      }

      if (filters.sortOption == DiscoverSortOption.TOP_RATED) {
        params.add("vote_count.gte=40")
      }

      // Genre & Category constraints
      val genreIds = mutableListOf<Int>()
      filters.genreId?.let { gid ->
        val mapped =
          if (queriesTv) {
            when (gid) {
              28, 12 -> 10759 // Action & Adventure
              14, 878 -> 10765 // Sci-Fi & Fantasy
              10752 -> 10768 // War & Politics
              else -> gid
            }
          } else gid
        genreIds.add(mapped)
      }
      when (normCat) {
        "ANIME" -> if (16 !in genreIds) genreIds.add(16)
        "KIDS" -> if (10751 !in genreIds) genreIds.add(10751)
      }
      if (genreIds.isNotEmpty()) {
        params.add("with_genres=${genreIds.distinct().joinToString(",")}")
      }

      // Region & Origin Country filter
      val country =
        filters.countryCode.trim().uppercase().ifBlank {
          if (normCat == "ANIME") "JP" else ""
        }
      if (country.isNotBlank()) {
        params.add("with_origin_country=${URLEncoder.encode(country, Charsets.UTF_8.name())}")
        if (!queriesTv) {
          params.add("region=${URLEncoder.encode(country, Charsets.UTF_8.name())}")
        }
      }

      // Original language filter
      val lang = filters.languageCode.trim().lowercase()
      if (lang.isNotBlank()) {
        params.add("with_original_language=${URLEncoder.encode(lang, Charsets.UTF_8.name())}")
      }

      // Min rating filter
      if (filters.minRating > 0.0) {
        params.add("vote_average.gte=${String.format(java.util.Locale.US, "%.1f", filters.minRating)}")
        params.add("vote_count.gte=25")
      }

      // Runtime bounds
      filters.minRuntimeMinutes?.let { minRt ->
        params.add("with_runtime.gte=$minRt")
      }
      filters.maxRuntimeMinutes?.let { maxRt ->
        params.add("with_runtime.lte=$maxRt")
      }

      val url = "$base/$endpoint?${params.joinToString("&")}"
      val primary = parseTmdbCatalogResults(executeGetOrNull(url), stremioType, limit)
      if (primary.isNotEmpty() || normCat != "KIDS") return@withContext primary

      // For Kids TV if needed
      val tvKidsUrl =
        "$base/discover/tv?with_genres=10762&sort_by=${filters.sortOption.tvSortBy}&include_adult=false&api_key=$encodedKey"
      parseTmdbCatalogResults(executeGetOrNull(tvKidsUrl), "series", limit)
    }

  private fun parseTmdbCatalogResults(
    body: String?,
    stremioType: String,
    limit: Int,
    allowMissingPoster: Boolean = false,
  ): List<VodCatalogItem> =
    parseTmdbDatedCatalogResults(body, stremioType, limit, allowMissingPoster).map { it.second }

  private fun parseTmdbDatedCatalogResults(
    body: String?,
    stremioType: String,
    limit: Int,
    allowMissingPoster: Boolean = false,
  ): List<Pair<String, VodCatalogItem>> {
    if (body.isNullOrBlank()) return emptyList()
    val imgBase = imageBaseUrl.trimEnd('/')
    return runCatching {
      val results = JsonParser.parseString(body).asJsonObject.optArray("results")
        ?: return@runCatching emptyList()
      val parsed = ArrayList<Pair<String, VodCatalogItem>>(results.size())
      for (el in results) {
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        val tmdbId = o.optInt("id") ?: continue
        val name =
          (if (stremioType == "series") o.optString("name") else o.optString("title"))
            ?: o.optString("original_title")
            ?: o.optString("original_name")
            ?: continue
        val posterPath = o.optString("poster_path")
        val backdropPath = o.optString("backdrop_path")
        if (!allowMissingPoster && posterPath.isNullOrBlank() && backdropPath.isNullOrBlank()) continue
        val releaseDate =
          if (stremioType == "series") o.optString("first_air_date") else o.optString("release_date")
        val year = releaseDate?.take(4)?.takeIf { it.length == 4 }
        val sortKey = releaseDate?.takeIf { it.length >= 4 } ?: year?.let { "$it-00-00" } ?: "0000-00-00"
        val voteAvg = o.optDouble("vote_average")?.takeIf { it > 0.0 }
        val ratingStr = voteAvg?.let { String.format(java.util.Locale.US, "%.1f", it) }
        val overview = o.optString("overview")
        val genreNames =
          o.optArray("genre_ids")
            ?.mapNotNull { g -> g.takeIf { it.isJsonPrimitive }?.asInt?.let { TMDB_GENRE_NAMES[it] } }
            .orEmpty()
        val origLang = o.optString("original_language")?.trim()?.lowercase()
        val originList =
          o.optArray("origin_country")
            ?.mapNotNull { el2 -> el2.takeIf { it.isJsonPrimitive }?.asString?.trim()?.uppercase() }
            .orEmpty()
        parsed.add(
          sortKey to
            VodCatalogItem(
              id = "tmdb:$tmdbId",
              type = stremioType,
              name = name,
              poster = posterPath?.let { "$imgBase/w500$it" },
              background = backdropPath?.let { "$imgBase/w1280$it" } ?: posterPath?.let { "$imgBase/w780$it" },
              description = overview,
              year = year,
              rating = ratingStr,
              genres = genreNames,
              originalLanguage = origLang,
              originCountries = originList,
            )
        )
        if (parsed.size >= limit) break
      }
      parsed
    }.getOrDefault(emptyList())
  }

  /**
   * Cleans an external catalog title (e.g. CloudStream's "Squid Game (2021) Dual Audio [1080p]")
   * and matches it against TMDB `/search/tv`, `/search/movie`, and `/search/multi` to navigate directly
   * to the rich TMDB Details experience.
   */
  suspend fun autoMatchCatalogItemToTmdb(
    apiKey: String,
    rawTitle: String,
    year: String? = null,
    preferredType: String = "movie",
  ): VodCatalogItem? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) return@withContext null
      val (cleanedTitle, parsedYear) = cleanTitleAndYearForTmdbSearch(rawTitle, year)
      if (cleanedTitle.isBlank()) return@withContext null

      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val encodedQuery = URLEncoder.encode(cleanedTitle, Charsets.UTF_8.name())
      val primaryMedia = normalizeMediaType(preferredType)
      val yearParam =
        if (parsedYear != null) {
          if (primaryMedia == "tv") "&first_air_date_year=$parsedYear" else "&year=$parsedYear"
        } else {
          ""
        }

      val primaryUrl = "$base/search/$primaryMedia?query=$encodedQuery$yearParam&include_adult=false&api_key=$encodedKey"
      val multiUrl = "$base/search/multi?query=$encodedQuery&include_adult=false&api_key=$encodedKey"

      data class ScoredCandidate(val item: VodCatalogItem, val score: Int, val popularity: Double)
      val candidates = mutableListOf<ScoredCandidate>()

      fun collectFromResponse(body: String?, forcedMedia: String?) {
        if (body.isNullOrBlank()) return
        runCatching {
          val arr = JsonParser.parseString(body).asJsonObject.optArray("results") ?: return
          for (el in arr) {
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val mt = forcedMedia ?: o.optString("media_type")?.lowercase() ?: continue
            if (mt != "movie" && mt != "tv") continue
            val stremioType = if (mt == "tv") "series" else "movie"
            val tmdbId = o.optInt("id") ?: continue
            val candidateTitle =
              (if (mt == "tv") o.optString("name") else o.optString("title"))
                ?: o.optString("original_title")
                ?: o.optString("original_name")
                ?: continue
            val posterPath = o.optString("poster_path")
            val backdropPath = o.optString("backdrop_path")
            val releaseDate =
              if (mt == "tv") o.optString("first_air_date") else o.optString("release_date")
            val candYear = releaseDate?.take(4)?.takeIf { it.length == 4 }
            val pop = o.optDouble("popularity") ?: 0.0
            val voteAvg = o.optDouble("vote_average")?.takeIf { it > 0.0 }
            val ratingStr = voteAvg?.let { String.format(java.util.Locale.US, "%.1f", it) }

            val score =
              scoreTmdbAutoMatchCandidate(
                queryCleanTitle = cleanedTitle,
                queryYear = parsedYear,
                preferredStremioType =
                  if (forcedMedia != null) {
                    if (primaryMedia == "tv") "series" else "movie"
                  } else {
                    ""
                  },
                candidateTitle = candidateTitle,
                candidateYear = candYear?.toIntOrNull(),
                candidateStremioType = stremioType,
                hasPoster = !posterPath.isNullOrBlank() || !backdropPath.isNullOrBlank(),
              )
            candidates.add(
              ScoredCandidate(
                item =
                  VodCatalogItem(
                    id = "tmdb:$tmdbId",
                    type = stremioType,
                    name = candidateTitle,
                    poster = posterPath?.let { "$imgBase/w500$it" },
                    background = backdropPath?.let { "$imgBase/w1280$it" } ?: posterPath?.let { "$imgBase/w780$it" },
                    year = candYear,
                    rating = ratingStr,
                    description = o.optString("overview"),
                  ),
                score = score,
                popularity = pop,
              )
            )
          }
        }
      }

      collectFromResponse(executeGetOrNull(multiUrl), null)
      val bestMulti =
        candidates
          .filter { it.score >= 40 }
          .maxWithOrNull(compareBy<ScoredCandidate> { it.score }.thenBy { it.popularity })
      if (bestMulti == null || bestMulti.score < 120) {
        val altMedia = if (primaryMedia == "tv") "movie" else "tv"
        val altYearParam =
          if (parsedYear != null) {
            if (altMedia == "tv") "&first_air_date_year=$parsedYear" else "&year=$parsedYear"
          } else {
            ""
          }
        val altUrl = "$base/search/$altMedia?query=$encodedQuery$altYearParam&include_adult=false&api_key=$encodedKey"
        collectFromResponse(executeGetOrNull(primaryUrl), primaryMedia)
        collectFromResponse(executeGetOrNull(altUrl), altMedia)
      }
      candidates
        .filter { it.score >= 40 }
        .maxWithOrNull(compareBy<ScoredCandidate> { it.score }.thenBy { it.popularity })
        ?.item
    }

  /**
   * Resolves the real TMDB entry and actual `movie`/`series` media type for an IMDb ID (`tt...`)
   * without trusting an addon's catalog type label.
   */
  suspend fun findTitleByImdbId(
    apiKey: String,
    imdbId: String,
  ): VodCatalogItem? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanImdb = imdbId.trim().substringBefore(':')
      if (cleanKey.isBlank() || !cleanImdb.startsWith("tt", ignoreCase = true)) return@withContext null

      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val findUrl =
        "$base/find/${URLEncoder.encode(cleanImdb, Charsets.UTF_8.name())}?external_source=imdb_id&api_key=$encodedKey"
      val body = executeGetOrNull(findUrl) ?: return@withContext null
      runCatching {
        val root = JsonParser.parseString(body).asJsonObject
        val tvHit = root.optArray("tv_results")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        val movieHit = root.optArray("movie_results")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        val isTv = tvHit != null && (movieHit == null || (tvHit.optDouble("popularity") ?: 0.0) >= (movieHit.optDouble("popularity") ?: 0.0))
        val chosen = if (isTv) tvHit else movieHit ?: return@runCatching null
        val tmdbId = chosen.optInt("id") ?: return@runCatching null
        val stremioType = if (isTv) "series" else "movie"
        val title =
          (if (isTv) chosen.optString("name") else chosen.optString("title"))
            ?: chosen.optString("original_name")
            ?: chosen.optString("original_title")
            ?: ""
        val posterPath = chosen.optString("poster_path")
        val backdropPath = chosen.optString("backdrop_path")
        val releaseDate =
          if (isTv) chosen.optString("first_air_date") else chosen.optString("release_date")
        val voteAvg = chosen.optDouble("vote_average")?.takeIf { it > 0.0 }
        VodCatalogItem(
          id = "tmdb:$tmdbId",
          type = stremioType,
          name = title,
          poster = posterPath?.let { "$imgBase/w500$it" },
          background = backdropPath?.let { "$imgBase/w1280$it" } ?: posterPath?.let { "$imgBase/w780$it" },
          year = releaseDate?.take(4)?.takeIf { it.length == 4 },
          rating = voteAvg?.let { String.format(java.util.Locale.US, "%.1f", it) },
          description = chosen.optString("overview"),
        )
      }.getOrNull()
    }

  private fun resolveTmdbTarget(
    cleanKey: String,
    cleanId: String,
    mediaType: String,
    title: String?,
    year: String?,
  ): TmdbTarget? {
    val cacheKey = "${cleanKey.hashCode()}|$mediaType|$cleanId"
    targetCache[cacheKey]?.let { return it }

    val base = apiBaseUrl.trimEnd('/')
    val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())

    val resolved: TmdbTarget? =
      when {
        cleanId.startsWith("tmdb:", ignoreCase = true) -> {
          val idNum = cleanId.substringAfter(':').trim().toIntOrNull()
          idNum?.let { TmdbTarget(tmdbId = it, mediaType = mediaType) }
        }
        cleanId.startsWith("tt", ignoreCase = true) -> {
          val imdbId = cleanId.substringBefore(':').trim()
          val findUrl =
            "$base/find/${URLEncoder.encode(imdbId, Charsets.UTF_8.name())}?external_source=imdb_id&api_key=$encodedKey"
          val body = executeGetOrNull(findUrl)
          if (body != null) {
            runCatching {
              val root = JsonParser.parseString(body).asJsonObject
              val primaryKey = if (mediaType == "tv") "tv_results" else "movie_results"
              val secondaryKey = if (mediaType == "tv") "movie_results" else "tv_results"
              val primaryHit = root.optArray(primaryKey)?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
              val secondaryHit = root.optArray(secondaryKey)?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
              val chosen = primaryHit ?: secondaryHit
              val chosenMediaType = if (primaryHit != null) mediaType else if (mediaType == "tv") "movie" else "tv"
              val tmdbId = chosen?.optInt("id")
              if (tmdbId != null && tmdbId > 0) {
                TmdbTarget(
                  tmdbId = tmdbId,
                  mediaType = chosenMediaType,
                  posterPath = chosen.optString("poster_path"),
                  backdropPath = chosen.optString("backdrop_path"),
                )
              } else {
                null
              }
            }.getOrNull()
          } else {
            null
          }
        }
        !title.isNullOrBlank() -> {
          val cleanTitle = URLEncoder.encode(title.trim(), Charsets.UTF_8.name())
          val parsedYear = year?.trim()?.take(4)?.toIntOrNull()
          val yearParam =
            if (parsedYear != null) {
              if (mediaType == "tv") "&first_air_date_year=$parsedYear" else "&year=$parsedYear"
            } else {
              ""
            }
          val searchUrl = "$base/search/$mediaType?query=$cleanTitle$yearParam&api_key=$encodedKey"
          val body = executeGetOrNull(searchUrl)
          if (body != null) {
            runCatching {
              val root = JsonParser.parseString(body).asJsonObject
              val firstHit = root.optArray("results")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
              val tmdbId = firstHit?.optInt("id")
              if (tmdbId != null && tmdbId > 0) {
                TmdbTarget(
                  tmdbId = tmdbId,
                  mediaType = mediaType,
                  posterPath = firstHit.optString("poster_path"),
                  backdropPath = firstHit.optString("backdrop_path"),
                )
              } else {
                null
              }
            }.getOrNull()
          } else {
            null
          }
        }
        else -> null
      }

    if (resolved != null) {
      targetCache[cacheKey] = resolved
    }
    return resolved
  }

  /**
   * Resolves a cast member's TMDB biography, profile photo, and full acted movie/series filmography.
   */
  suspend fun fetchPersonDetail(
    apiKey: String,
    member: VodCastMember,
  ): VodCastPersonDetail? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanName = member.name.trim()
      if (cleanKey.isBlank() || cleanName.isBlank()) return@withContext null

      val cacheKey = "${cleanKey.hashCode()}|${cleanName.lowercase()}"
      personCache[cacheKey]?.let { return@withContext it }

      val base = apiBaseUrl.trimEnd('/')
      val imgBase = imageBaseUrl.trimEnd('/')
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val encodedName = URLEncoder.encode(cleanName, Charsets.UTF_8.name())

      val searchUrl = "$base/search/person?query=$encodedName&include_adult=false&api_key=$encodedKey"
      val searchBody = executeGetOrNull(searchUrl) ?: return@withContext null
      val personId =
        runCatching {
          val results = JsonParser.parseString(searchBody).asJsonObject.optArray("results")
            ?: return@runCatching null
          val candidates = results.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
          val exact =
            candidates.firstOrNull { obj ->
              obj.optString("name").equals(cleanName, ignoreCase = true)
            }
          val best = exact ?: candidates.maxByOrNull { it.optDouble("popularity") ?: 0.0 }
          best?.optInt("id")
        }.getOrNull() ?: return@withContext null

      val detailUrl = "$base/person/$personId?append_to_response=combined_credits&api_key=$encodedKey"
      val detailBody = executeGetOrNull(detailUrl) ?: return@withContext null
      val detailObj =
        runCatching { JsonParser.parseString(detailBody).asJsonObject }.getOrNull()
          ?: return@withContext null

      val profilePath = detailObj.optString("profile_path")
      val photoUrl =
        profilePath?.let { "$imgBase/w500$it" } ?: member.photoUrl
      val biography = detailObj.optString("biography")
      val birthday = detailObj.optString("birthday")
      val placeOfBirth = detailObj.optString("place_of_birth")
      val knownFor = detailObj.optString("known_for_department")
      val resolvedName = detailObj.optString("name") ?: cleanName

      val castArr = detailObj.getAsJsonObject("combined_credits")?.optArray("cast")
      data class DatedCredit(val item: VodCatalogItem, val dateKey: String, val popularity: Double)
      val seenIds = HashSet<String>()
      val datedCredits = ArrayList<DatedCredit>()
      if (castArr != null) {
        for (el in castArr) {
          val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
          val rawMediaType = obj.optString("media_type")?.lowercase() ?: continue
          val stremioType =
            when (rawMediaType) {
              "tv" -> "series"
              "movie" -> "movie"
              else -> continue
            }
          val tmdbId = obj.optInt("id") ?: continue
          val vodId = "tmdb:$tmdbId"
          val dedupKey = "${stremioType}_$vodId"
          if (!seenIds.add(dedupKey)) continue

          val title =
            (if (stremioType == "series") obj.optString("name") else obj.optString("title"))
              ?: obj.optString("title")
              ?: obj.optString("name")
              ?: continue
          val posterPath = obj.optString("poster_path")
          val backdropPath = obj.optString("backdrop_path")
          val releaseDate =
            if (stremioType == "series") obj.optString("first_air_date") else obj.optString("release_date")
          val year = releaseDate?.take(4)?.takeIf { it.length == 4 }
          val voteAvg = obj.optDouble("vote_average")?.takeIf { it > 0.0 }
          val ratingStr = voteAvg?.let { String.format(java.util.Locale.US, "%.1f", it) }
          val character = obj.optString("character")
          val popularity = obj.optDouble("popularity") ?: 0.0
          val dateKey = releaseDate?.takeIf { it.length >= 4 } ?: year?.let { "$it-00-00" } ?: "0000-00-00"

          val catalogItem =
            VodCatalogItem(
              id = vodId,
              type = stremioType,
              name = title,
              poster = posterPath?.let { "$imgBase/w500$it" },
              background = backdropPath?.let { "$imgBase/w1280$it" },
              description =
                buildString {
                  if (!character.isNullOrBlank()) append("as $character")
                  val overview = obj.optString("overview")
                  if (!overview.isNullOrBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append(overview)
                  }
                }.takeIf { it.isNotBlank() },
              year = year,
              rating = ratingStr,
            )
          datedCredits.add(DatedCredit(catalogItem, dateKey, popularity))
        }
      }

      val sortedCredits =
        datedCredits
          .sortedWith(compareByDescending<DatedCredit> { it.dateKey }.thenByDescending { it.popularity })
          .map { it.item }

      val personDetail =
        VodCastPersonDetail(
          name = resolvedName,
          role = member.role,
          photoUrl = photoUrl,
          knownForDepartment = knownFor,
          birthday = birthday,
          placeOfBirth = placeOfBirth,
          biography = biography,
          credits = sortedCredits,
        )
      personCache[cacheKey] = personDetail
      personDetail
    }

  /**
   * Resolves an IMDb ID (`tt...`) for a `tmdb:{id}` movie or series using TMDB `/external_ids`.
   */
  suspend fun resolveImdbIdForTmdb(
    apiKey: String,
    itemType: String,
    tmdbIdString: String,
  ): String? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val numericId = tmdbIdString.removePrefix("tmdb:").trim().toIntOrNull()
        ?: return@withContext null
      if (cleanKey.isBlank()) return@withContext null
      val mediaType = normalizeMediaType(itemType)
      val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
      val base = apiBaseUrl.trimEnd('/')
      val url = "$base/$mediaType/$numericId/external_ids?api_key=$encodedKey"
      val body = executeGetOrNull(url) ?: return@withContext null
      runCatching {
        val obj = JsonParser.parseString(body).asJsonObject
        obj.optString("imdb_id")?.takeIf { it.startsWith("tt", ignoreCase = true) }
      }.getOrNull()
    }

  private fun executeGetOrNull(url: String): String? =
    runCatching {
      val req =
        Request.Builder()
          .url(url)
          .header("Accept", "application/json")
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        resp.body?.string()?.takeIf { it.isNotBlank() }
      }
    }.getOrNull()

  private fun pickBestPosterPath(posters: JsonArray?): String? {
    if (posters == null || posters.size() == 0) return null
    val list = posters.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
    val picked =
      list.firstOrNull { it.optString("iso_639_1").equals("en", ignoreCase = true) && !it.optString("file_path").isNullOrBlank() }
        ?: list.firstOrNull { it.optString("iso_639_1") == null && !it.optString("file_path").isNullOrBlank() }
        ?: list.firstOrNull { !it.optString("file_path").isNullOrBlank() }
    return picked?.optString("file_path")
  }

  private fun pickBestTextlessBackdropPath(backdrops: JsonArray?): String? {
    if (backdrops == null || backdrops.size() == 0) return null
    val list = backdrops.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
    val textless =
      list.filter { it.optString("iso_639_1") == null && !it.optString("file_path").isNullOrBlank() }
    val chosen =
      textless.maxByOrNull { it.optDouble("vote_average") ?: 0.0 }
        ?: list.firstOrNull { !it.optString("file_path").isNullOrBlank() }
    return chosen?.optString("file_path")
  }

  private fun pickBestLogoPath(logos: JsonArray?): String? {
    if (logos == null || logos.size() == 0) return null
    val list =
      logos.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
        .filter { obj ->
          val path = obj.optString("file_path") ?: return@filter false
          !path.endsWith(".svg", ignoreCase = true)
        }
    val transparentPngs =
      list.filter { obj ->
        obj.optString("file_path")?.endsWith(".png", ignoreCase = true) == true
      }
    val pool = transparentPngs.ifEmpty { list }
    val chosen =
      pool.filter { it.optString("iso_639_1").equals("en", ignoreCase = true) }
        .maxByOrNull { it.optDouble("vote_average") ?: 0.0 }
        ?: pool.filter { it.optString("iso_639_1") == null }
          .maxByOrNull { it.optDouble("vote_average") ?: 0.0 }
        ?: pool.firstOrNull()
    return chosen?.optString("file_path")
  }

  private fun normalizeMediaType(rawType: String): String =
    when (rawType.trim().lowercase()) {
      "series", "tv", "show" -> "tv"
      else -> "movie"
    }

  private fun JsonObject.optString(key: String): String? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return el.asString.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
  }

  private fun JsonObject.optInt(key: String): Int? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return runCatching { el.asInt }.getOrNull()
  }

  private fun JsonObject.optDouble(key: String): Double? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return runCatching { el.asDouble }.getOrNull()
  }

  private fun JsonObject.optArray(key: String): JsonArray? {
    val el = get(key) ?: return null
    return if (el.isJsonArray) el.asJsonArray else null
  }

  companion object {
    private val defaultHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .dns(com.example.data.AppDns.dns)
        .dispatcher(
          Dispatcher().apply {
            maxRequests = 24
            maxRequestsPerHost = 10
          }
        )
        .connectionPool(ConnectionPool(10, 60, TimeUnit.SECONDS))
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .build()
        .also { ok ->
          com.example.data.AppDns.registerResetHook("tmdb") {
            ok.connectionPool.evictAll()
          }
        }
    }
    const val DEFAULT_API_BASE_URL = "https://api.themoviedb.org/3"
    const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p"

    private fun currentIsoDateString(): String =
      java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        .format(java.util.Date())

    fun cleanTitleAndYearForTmdbSearch(
      rawTitle: String,
      explicitYear: String? = null,
    ): Pair<String, Int?> {
      val yearFromExplicit = explicitYear?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1900..2035 }
      val yearFromBrackets =
        Regex("""[\(\[]\s*(19\d{2}|20\d{2})\s*[\)\]]""")
          .findAll(rawTitle)
          .lastOrNull()
          ?.groupValues
          ?.getOrNull(1)
          ?.toIntOrNull()
          ?.takeIf { it in 1900..2035 }
      val yearFromTitle =
        yearFromBrackets
          ?: Regex("""(?:^|[\s._\-])(19\d{2}|20\d{2})(?:$|[\s._\-])""")
            .findAll(rawTitle)
            .lastOrNull()
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it in 1900..2035 }
      val resolvedYear = yearFromExplicit ?: yearFromTitle

      var cleaned =
        rawTitle
          .replace(Regex("""\[[^\]]*]"""), " ")
          .replace(
            Regex(
              """\((?:[^)]*(?:19\d{2}|20\d{2}|hindi|dub|dubbed|dual|multi|eng|english|tamil|telugu|malayalam|kannada|punjabi|bengali|web|hd|cam|bluray|brrip|hdrip|dvdrip|2160p|1080p|720p|480p|360p|4k|uhd|fhd|hdr|hevc|x264|x265|season|ep\.?|episode)[^)]*)\)""",
              RegexOption.IGNORE_CASE,
            ),
            " ",
          )
          .replace(
            Regex(
              """\b(?:complete\s+)?season\s*\d+\b|\bs\d{1,2}(?:\s*e\d{1,2})?\b|\bep(?:isode)?\.?\s*\d+\b""",
              RegexOption.IGNORE_CASE,
            ),
            " ",
          )
          .replace(
            Regex(
              """\b(?:2160p|1080p|720p|480p|360p|4k|uhd|fhd|hdr10\+?|hdr|dv|web[-\s]?dl|webrip|bluray|brrip|hdrip|dvdrip|hdts|camrip|hevc|x265|x264|h\.?26[45]|dual[\s-]*audio|multi[\s-]*audio|hindi[\s-]*dubbed|hindi|dubbed|esub|msub|uncut)\b""",
              RegexOption.IGNORE_CASE,
            ),
            " ",
          )
      if (resolvedYear != null) {
        cleaned = cleaned.replace(Regex("""[\(\[\s]*\b$resolvedYear\b[\)\]\s]*$"""), " ")
      }
      cleaned =
        cleaned
          .replace(Regex("""\(\s*\)|\[\s*]"""), " ")
          .replace(Regex("""[\s|·•:_\-]+$|^[\s|·•:_\-]+"""), " ")
          .replace(Regex("""\s+"""), " ")
          .trim()
      return (cleaned.ifBlank { rawTitle.trim() }) to resolvedYear
    }

    fun scoreTmdbAutoMatchCandidate(
      queryCleanTitle: String,
      queryYear: Int?,
      preferredStremioType: String,
      candidateTitle: String,
      candidateYear: Int?,
      candidateStremioType: String,
      hasPoster: Boolean,
    ): Int {
      val normQ = queryCleanTitle.lowercase().replace(Regex("""[^a-z0-9\s]"""), " ").replace(Regex("""\s+"""), " ").trim()
      val normC = candidateTitle.lowercase().replace(Regex("""[^a-z0-9\s]"""), " ").replace(Regex("""\s+"""), " ").trim()
      var score =
        when {
          normQ.isBlank() || normC.isBlank() -> 0
          normC == normQ -> 120
          normC.startsWith(normQ) || normQ.startsWith(normC) -> 80
          normC.contains(normQ) || normQ.contains(normC) -> 55
          else -> {
            val qWords = normQ.split(' ').filter { it.length >= 2 }.toSet()
            val cWords = normC.split(' ').filter { it.length >= 2 }.toSet()
            val overlap = if (qWords.isEmpty()) 0 else qWords.intersect(cWords).size
            overlap * 20
          }
        }
      if (queryYear != null && candidateYear != null) {
        when (kotlin.math.abs(queryYear - candidateYear)) {
          0 -> score += 35
          1 -> score += 15
        }
      }
      if (candidateStremioType.equals(preferredStremioType, ignoreCase = true)) {
        score += 20
      }
      if (hasPoster) {
        score += 8
      }
      return score
    }

    val TMDB_GENRE_NAMES: Map<Int, String> = mapOf(
      28 to "Action",
      12 to "Adventure",
      16 to "Animation",
      35 to "Comedy",
      80 to "Crime",
      99 to "Documentary",
      18 to "Drama",
      10751 to "Family",
      14 to "Fantasy",
      36 to "History",
      27 to "Horror",
      10402 to "Music",
      9648 to "Mystery",
      10749 to "Romance",
      878 to "Sci-Fi",
      10770 to "TV Movie",
      53 to "Thriller",
      10752 to "War",
      37 to "Western",
      10759 to "Action & Adventure",
      10762 to "Kids",
      10765 to "Sci-Fi & Fantasy",
    )

    val KNOWN_PLATFORMS: List<TmdbProductionEntity> = listOf(
      TmdbProductionEntity(8, "Netflix", "https://image.tmdb.org/t/p/w300/pbpMk2JmcoNnQwx5JGpXngfoWtp.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(119, "Amazon Prime Video", "https://image.tmdb.org/t/p/w300/pvske1MyAoymrs5bguRfVqYiM9a.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(122, "JioHotstar", "https://image.tmdb.org/t/p/w300/24A7a9p7g9A2cB9G5nN0y72eO5a.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(350, "Apple TV+", "https://image.tmdb.org/t/p/w300/mcbz1LgtErU9p4UdbZ0rG6RTWHX.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(337, "Disney+", "https://image.tmdb.org/t/p/w300/7rwgEs15tFwyR9NPQ5vpzxTj19Q.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(1899, "Max", "https://image.tmdb.org/t/p/w300/fksCUZ9QDWZMUwL2LgMtLckROUN.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(237, "SonyLIV", null, TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(232, "ZEE5", null, TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(283, "Crunchyroll", "https://image.tmdb.org/t/p/w300/mXeC4TrcgdU6ltE9bCBCEORwSQR.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(15, "Hulu", "https://image.tmdb.org/t/p/w300/bxBlRPEPpMVDc4jMhSrTf2339DW.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(531, "Paramount+", "https://image.tmdb.org/t/p/w300/h5DcR0J2EESLitnhR8xLG1QymTE.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(386, "Peacock", "https://image.tmdb.org/t/p/w300/2aGrp1xw3qhwCYvNGAJZPdjfeeX.jpg", TmdbEntityKind.PLATFORM),
      TmdbProductionEntity(11, "MUBI", null, TmdbEntityKind.PLATFORM),
    )

    fun upgradeMetahubToLarge(url: String?): String? {
      val clean = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
      if (!clean.contains("images.metahub.space/", ignoreCase = true)) return clean
      return clean.replace("/medium/", "/large/", ignoreCase = true)
    }

    fun applyFallbackArtwork(item: VodCatalogItem): VodCatalogItem {
      val imdbFallbackId = item.id.takeIf { it.startsWith("tt", ignoreCase = true) }?.substringBefore(':')
      val poster =
        upgradeMetahubToLarge(item.poster)
          ?: imdbFallbackId?.let { "https://images.metahub.space/poster/large/$it/img" }
      val bg =
        upgradeMetahubToLarge(item.background)
          ?: imdbFallbackId?.let { "https://images.metahub.space/background/large/$it/img" }
          ?: poster
      val logo =
        upgradeMetahubToLarge(item.logo)
          ?: imdbFallbackId?.let { "https://images.metahub.space/logo/large/$it/img" }
      return item.copy(
        poster = poster,
        background = bg,
        logo = logo,
      )
    }

    fun applyFallbackArtwork(meta: StremioMetaDetail): StremioMetaDetail {
      val imdbFallbackId = meta.id.takeIf { it.startsWith("tt", ignoreCase = true) }?.substringBefore(':')
      val poster =
        upgradeMetahubToLarge(meta.poster)
          ?: imdbFallbackId?.let { "https://images.metahub.space/poster/large/$it/img" }
      val bg =
        upgradeMetahubToLarge(meta.background)
          ?: imdbFallbackId?.let { "https://images.metahub.space/background/large/$it/img" }
          ?: poster
      val logo =
        upgradeMetahubToLarge(meta.logo)
          ?: imdbFallbackId?.let { "https://images.metahub.space/logo/large/$it/img" }
      return meta.copy(
        poster = poster,
        background = bg,
        logo = logo,
      )
    }
  }
}
