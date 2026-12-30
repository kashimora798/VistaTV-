package com.example.data.addon

import android.util.Log
import com.example.data.model.AddonSubtitleOption
import com.example.data.stream.SourceHealth
import com.example.data.stream.Stream
import com.example.data.stream.StreamCoordinator
import com.example.data.stream.StreamRank
import com.example.data.stream.SubtitleTrack
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class StremioAddonException(
  message: String,
  val httpCode: Int? = null,
  val errorCode: String? = null,
  cause: Throwable? = null,
) : IOException(message, cause)

class StremioAddonClient(
  private val httpClient: OkHttpClient = defaultHttpClient,
  private val gson: Gson = Gson(),
) {

  private data class CachedStreamList(
    val streams: List<ResolvedStream>,
    val cachedAtMs: Long,
  )

  private data class CachedVodCatalog(
    val items: List<VodCatalogItem>,
    val cachedAtMs: Long,
  )

  private data class CachedVodMeta(
    val meta: StremioMetaDetail,
    val cachedAtMs: Long,
  )

  private val streamCache = ConcurrentHashMap<String, CachedStreamList>()
  private val vodCatalogCache = ConcurrentHashMap<String, CachedVodCatalog>()
  private val vodMetaCache = ConcurrentHashMap<String, CachedVodMeta>()
  private val vodCastCache = ConcurrentHashMap<String, List<VodCastMember>>()
  private val manifestCache = ConcurrentHashMap<String, StremioManifest>()

  private val fastStreamClient: OkHttpClient by lazy {
    httpClient
      .newBuilder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(5, TimeUnit.SECONDS)
      .callTimeout(9, TimeUnit.SECONDS)
      .build()
  }

  private val vodStreamClient: OkHttpClient by lazy {
    httpClient
      .newBuilder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(13, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .callTimeout(14, TimeUnit.SECONDS)
      .build()
  }

  companion object {
    private val defaultHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .dns(com.example.data.AppDns.dns)
        .dispatcher(
          Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
          }
        )
        .connectionPool(ConnectionPool(12, 60, TimeUnit.SECONDS))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
        .also { ok ->
          com.example.data.AppDns.registerResetHook("stremio_addon") {
            ok.connectionPool.evictAll()
          }
        }
    }
    private const val TAG = "StremioAddonClient"
    const val BROWSER_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val CNCVERSE_PAGE_STEP = 20
    private const val MAX_CATALOG_ITEMS = 5000
    private const val MAX_PAGES_PER_SECTION = 45
    private const val GENRE_BATCH_CONCURRENCY = 10
    private const val STREAM_CACHE_TTL_MS = 8 * 60_000L
    private const val VOD_CATALOG_CACHE_TTL_MS = 10 * 60_000L
    private const val VOD_META_CACHE_TTL_MS = 15 * 60_000L
    private const val PREFERRED_PROVIDER_TIMEOUT_MS = 12_000L
    private const val CNC_INSPECT_TIMEOUT_MS = 3_500L
    private const val VOD_STREAM_TIMEOUT_MS = StreamCoordinator.ADDON_BUDGET_MS
    private const val CLOUDSTREAM_STREAM_TIMEOUT_MS = 10_000L
    private val RELEASE_YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")

    fun extractReleaseYear(rawYear: String?): Int? {
      if (rawYear.isNullOrBlank()) return null
      return RELEASE_YEAR_REGEX.find(rawYear)?.value?.toIntOrNull()
    }

    fun filterDiscoveryItemsByYear(
      items: List<VodCatalogItem>,
      minMovieYear: Int = 2000,
    ): List<VodCatalogItem> =
      items.filter { item ->
        if (!item.type.equals("movie", ignoreCase = true)) {
          true
        } else {
          val parsedYear = extractReleaseYear(item.year)
          parsedYear == null || parsedYear >= minMovieYear
        }
      }

    fun deduplicateHomeCatalogRows(
      rowIdsInOrder: List<String>,
      catalogsByRowId: Map<String, List<VodCatalogItem>>,
    ): Map<String, List<VodCatalogItem>> {
      val seenKeys = HashSet<String>()
      val result = LinkedHashMap<String, List<VodCatalogItem>>(catalogsByRowId.size)
      for (rowId in rowIdsInOrder) {
        val list = catalogsByRowId[rowId] ?: continue
        val filtered = ArrayList<VodCatalogItem>(list.size)
        for (item in list) {
          val key = "${item.type.trim().lowercase()}|${item.id.trim()}"
          if (seenKeys.add(key)) {
            filtered.add(item)
          }
        }
        result[rowId] = filtered
      }
      for ((rowId, list) in catalogsByRowId) {
        if (!result.containsKey(rowId)) {
          result[rowId] = list
        }
      }
      return result
    }
  }

  internal fun splitUrlBaseAndQuery(rawUrl: String): Pair<String, String?> {
    val noFragment = rawUrl.trim().substringBefore('#')
    val qIdx = noFragment.indexOf('?')
    return if (qIdx >= 0) {
      noFragment.substring(0, qIdx).trimEnd('/') to noFragment.substring(qIdx + 1).takeIf { it.isNotBlank() }
    } else {
      noFragment.trimEnd('/') to null
    }
  }

  internal fun isLocalOrLanHost(rawHost: String): Boolean {
    val host = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host == "0.0.0.0" || host.endsWith(".local")) {
      return true
    }
    val ipv4 = host.split('.')
    if (ipv4.size == 4) {
      val a = ipv4[0].toIntOrNull() ?: return false
      val b = ipv4[1].toIntOrNull() ?: return false
      return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31) || (a == 127)
    }
    return false
  }

  internal fun normalizeAddonScheme(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    return when {
      trimmed.startsWith("stremio://", ignoreCase = true) -> {
        val rest = trimmed.substring("stremio://".length)
        val hostPart = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        val scheme = if (isLocalOrLanHost(hostPart)) "http://" else "https://"
        "$scheme$rest"
      }
      trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
      else -> {
        val hostPart = trimmed.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        val scheme = if (isLocalOrLanHost(hostPart)) "http://" else "https://"
        "$scheme$trimmed"
      }
    }
  }

  /**
   * Detects raw CloudStream repository / plugin index URLs (`.cs3`, `repo.json`, `plugins.json`,
   * `builds.json`) that should be loaded via CNCVerse Bridge or CloudStream instead of directly
   * as a Stremio `manifest.json`.
   */
  fun isCloudStreamRepoUrl(rawUrl: String): Boolean {
    val clean = rawUrl.trim().lowercase()
    if (clean.isEmpty()) return false
    val pathOnly = clean.substringBefore('?').substringBefore('#')
    return pathOnly.endsWith(".cs3") ||
      pathOnly.endsWith("/repo.json") ||
      pathOnly.endsWith("/plugins.json") ||
      pathOnly.endsWith("/builds.json") ||
      pathOnly.endsWith("/pluginlist.json") ||
      pathOnly.contains("/cloudstream") && pathOnly.endsWith(".json") && !pathOnly.endsWith("/manifest.json")
  }

  /**
   * Normalizes user-entered addon URLs so `stremio://`, local LAN bridges, `/configure`,
   * `/u/<id>`, and `/manifest.json` all resolve to a valid HTTP(S) manifest endpoint
   * while preserving any query token/config.
   */
  fun normalizeManifestUrl(rawUrl: String): String {
    val schemeNormalized = normalizeAddonScheme(rawUrl)
    if (schemeNormalized.isEmpty()) return ""
    val (pathPart, queryPart) = splitUrlBaseAndQuery(schemeNormalized)
    val normalizedPath =
      when {
        pathPart.endsWith("/manifest.json", ignoreCase = true) -> pathPart
        pathPart.endsWith("/configure", ignoreCase = true) ->
          "${pathPart.dropLast("/configure".length)}/manifest.json"
        else -> "$pathPart/manifest.json"
      }
    return if (queryPart != null) "$normalizedPath?$queryPart" else normalizedPath
  }

  /**
   * Strips `/manifest.json` (and trailing slash) from the saved manifest URL to form `baseUrl`.
   */
  fun extractBaseUrl(manifestUrl: String): String {
    val schemeNormalized = normalizeAddonScheme(manifestUrl)
    if (schemeNormalized.isEmpty()) return ""
    val (pathPart, _) = splitUrlBaseAndQuery(schemeNormalized)
    val stripped =
      when {
        pathPart.endsWith("/manifest.json", ignoreCase = true) ->
          pathPart.dropLast("/manifest.json".length)
        pathPart.endsWith("/configure", ignoreCase = true) ->
          pathPart.dropLast("/configure".length)
        else -> pathPart
      }
    return stripped.trimEnd('/')
  }

  fun buildConfigureUrl(manifestOrBaseUrl: String): String {
    val base = extractBaseUrl(manifestOrBaseUrl)
    return if (base.isBlank()) "" else "$base/configure"
  }

  fun clearAllCaches() {
    manifestCache.clear()
    vodCatalogCache.clear()
    vodMetaCache.clear()
    streamCache.clear()
  }

  /**
   * Endpoint 1: GET {manifestUrl}
   */
  suspend fun fetchManifest(manifestUrl: String): Result<StremioManifest> =
    withContext(Dispatchers.IO) {
      runCatching {
        val normalized = normalizeManifestUrl(manifestUrl)
        validateHttpUrl(normalized)
        val body = executeGet(normalized)
        parseManifestJson(body).also { manifest ->
          manifestCache[extractBaseUrl(normalized)] = manifest
        }
      }
    }

  /**
   * Endpoint 2: GET {baseUrl}/catalog/{type}/{catalogId}.json
   * Automatically paginates `skip` and iterates `genre` extras so large Live TV providers
   * (such as JioTVPlus ~2,000 channels or multi-bouquet Clown IPTV) load all available channels.
   */
  suspend fun fetchCatalog(
    baseUrl: String,
    type: String,
    catalogId: String,
    extra: List<StremioCatalogExtra> = emptyList(),
  ): Result<List<StremioMeta>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanBase = extractBaseUrl(baseUrl)
        val encodedType = encodePathSegment(type)
        val encodedCatalogId = encodePathSegment(catalogId)

        val collected = LinkedHashMap<String, StremioMeta>()
        val baseEndpoint = "$cleanBase/catalog/$encodedType/$encodedCatalogId.json"
        validateHttpUrl(baseEndpoint)

        val genreOptions =
          extra.firstOrNull { it.name.equals("genre", ignoreCase = true) }
            ?.options
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("all", ignoreCase = true) }

        val supportsSkip =
          extra.isEmpty() || extra.any { it.name.equals("skip", ignoreCase = true) }

        suspend fun fetchSection(genre: String?): List<StremioMeta> {
          val sectionResults = mutableListOf<StremioMeta>()
          val seenSectionIds = HashSet<String>()
          val firstUrl =
            if (genre == null) {
              baseEndpoint
            } else {
              "$cleanBase/catalog/$encodedType/$encodedCatalogId/genre=${encodePathSegment(genre)}.json"
            }

          val firstBody =
            try {
              executeGet(firstUrl, refererBase = cleanBase)
            } catch (e: StremioAddonException) {
              if (genre != null) return emptyList()
              throw e
            }
          val firstMetas = parseCatalogJson(firstBody)
          for (m in firstMetas) {
            if (seenSectionIds.add(m.id)) {
              sectionResults.add(stampGenre(m, genre))
            }
          }

          if (!supportsSkip || firstMetas.isEmpty()) {
            return sectionResults
          }

          // If the very first page has fewer than a full page step, no extra request is needed
          if (firstMetas.size < CNCVERSE_PAGE_STEP) {
            return sectionResults
          }

          var pageIdx = 1
          var stepSize = firstMetas.size.coerceAtLeast(CNCVERSE_PAGE_STEP)
          var skip = if (firstMetas.size > CNCVERSE_PAGE_STEP) firstMetas.size else CNCVERSE_PAGE_STEP

          while (pageIdx < MAX_PAGES_PER_SECTION && sectionResults.size < MAX_CATALOG_ITEMS) {
            val extraSegment =
              if (genre == null) {
                "skip=$skip"
              } else {
                "genre=${encodePathSegment(genre)}&skip=$skip"
              }
            val pagedUrl = "$cleanBase/catalog/$encodedType/$encodedCatalogId/$extraSegment.json"
            val pageMetas =
              try {
                parseCatalogJson(executeGet(pagedUrl, refererBase = cleanBase))
              } catch (_: Throwable) {
                break
              }
            if (pageMetas.isEmpty()) break

            val newItems = pageMetas.filter { it.id !in seenSectionIds }
            if (newItems.isEmpty()) {
              break
            }

            newItems.forEach { meta ->
              if (seenSectionIds.add(meta.id)) {
                sectionResults.add(stampGenre(meta, genre))
              }
            }
            // Stop immediately on short final page instead of firing a wasted empty request
            if (pageMetas.size < stepSize) break
            skip += stepSize
            pageIdx++
          }
          return sectionResults
        }

        // Sweep explicit genre sections in wider parallel batches for much faster CNCVerse sync
        if (genreOptions.isNotEmpty()) {
          val limitedGenres = genreOptions.take(45)
          coroutineScope {
            for (batch in limitedGenres.chunked(GENRE_BATCH_CONCURRENCY)) {
              if (collected.size >= MAX_CATALOG_ITEMS) break
              val batchLists =
                batch.map { genre -> async { fetchSection(genre) } }.map { it.await() }
              for (list in batchLists) {
                for (meta in list) {
                  mergeMeta(collected, meta)
                  if (collected.size >= MAX_CATALOG_ITEMS) break
                }
              }
            }
          }
        }

        // Also fetch the default base catalog (covers uncategorized channels or addons without genre extras)
        var baseError: StremioAddonException? = null
        if (collected.size < MAX_CATALOG_ITEMS) {
          try {
            val baseList = fetchSection(genre = null)
            for (meta in baseList) {
              mergeMeta(collected, meta)
              if (collected.size >= MAX_CATALOG_ITEMS) break
            }
          } catch (e: StremioAddonException) {
            baseError = e
          }
        }

        if (collected.isEmpty() && baseError != null) {
          throw baseError
        }

        collected.values.toList()
      }
    }

  private fun stampGenre(meta: StremioMeta, genre: String?): StremioMeta {
    if (genre.isNullOrBlank()) return meta
    val existing = meta.genres.orEmpty().map { it.trim() }.filter { it.isNotBlank() }
    val merged =
      if (existing.any { it.equals(genre, ignoreCase = true) }) existing
      else listOf(genre) + existing
    return meta.copy(genres = merged)
  }

  private fun mergeMeta(collected: LinkedHashMap<String, StremioMeta>, incoming: StremioMeta) {
    val existing = collected[incoming.id]
    if (existing == null) {
      collected[incoming.id] = incoming
      return
    }
    val mergedGenres =
      (existing.genres.orEmpty() + incoming.genres.orEmpty())
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
    collected[incoming.id] =
      existing.copy(
        logo = existing.logo ?: incoming.logo,
        poster = existing.poster ?: incoming.poster,
        background = existing.background ?: incoming.background,
        thumbnail = existing.thumbnail ?: incoming.thumbnail,
        description = existing.description ?: incoming.description,
        genres = mergedGenres.ifEmpty { existing.genres },
      )
  }

  fun invalidateStreamCache(baseUrl: String, type: String, channelId: String) {
    val cleanBase = extractBaseUrl(baseUrl)
    streamCache.remove("$cleanBase|$type|$channelId")
  }

  /**
   * Endpoint 3: GET {baseUrl}/stream/{type}/{urlEncodedChannelId}.json
   */
  suspend fun fetchStreams(
    baseUrl: String,
    type: String,
    channelId: String,
    forceRefresh: Boolean = false,
  ): Result<List<ResolvedStream>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanBase = extractBaseUrl(baseUrl)
        val cacheKey = "$cleanBase|$type|$channelId"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
          val cached = streamCache[cacheKey]
          if (cached != null && now - cached.cachedAtMs < STREAM_CACHE_TTL_MS) {
            return@runCatching cached.streams
          }
        }
        val encodedType = encodePathSegment(type)
        val encodedChannelId = encodePathSegment(channelId)
        val endpoint = "$cleanBase/stream/$encodedType/$encodedChannelId.json"
        validateHttpUrl(endpoint)
        val body = executeGet(endpoint, refererBase = cleanBase, client = fastStreamClient)
        val parsed = parseStreamsJson(body)
        if (parsed.isNotEmpty()) {
          streamCache[cacheKey] = CachedStreamList(parsed, now)
        }
        parsed
      }
    }

  /**
   * Queries all enabled Stremio addons exposing the `subtitles` resource for the active movie/series.
   * Uses `/subtitles/series/{imdbId}:{season}:{episode}.json` or `/subtitles/movie/{imdbId}.json`.
   */
  suspend fun fetchAddonSubtitlesForMedia(
    addons: List<VodAddonConfig>,
    mediaType: String,
    imdbOrMetaId: String,
    season: Int? = null,
    episode: Int? = null,
  ): List<AddonSubtitleOption> =
    withContext(Dispatchers.IO) {
      val cleanId = imdbOrMetaId.trim()
      if (cleanId.isBlank()) return@withContext emptyList()
      val normalizedType =
        when (mediaType.trim().lowercase()) {
          "series", "tv", "show", "anime" -> "series"
          else -> "movie"
        }
      val targetId =
        if (normalizedType == "series" && !cleanId.contains(':') && season != null && episode != null && season > 0 && episode > 0) {
          "$cleanId:$season:$episode"
        } else {
          cleanId
        }
      val enabledAddons = addons.filter { it.enabled && it.manifestUrl.isNotBlank() }
      if (enabledAddons.isEmpty()) return@withContext emptyList()

      coroutineScope {
        enabledAddons.map { addon ->
          async {
            runCatching {
              withTimeoutOrNull(5_000L) {
                val manifest = fetchManifest(addon.manifestUrl).getOrNull() ?: return@withTimeoutOrNull emptyList()
                if (!manifest.supportsSubtitlesResource(normalizedType)) return@withTimeoutOrNull emptyList()
                val baseUrl = extractBaseUrl(addon.manifestUrl)
                val endpoint =
                  "$baseUrl/subtitles/${encodePathSegment(normalizedType)}/${encodePathSegment(targetId)}.json"
                validateHttpUrl(endpoint)
                val body = executeGet(endpoint, refererBase = baseUrl, client = fastStreamClient)
                parseSubtitlesJson(
                  rawJson = body,
                  addonName = addon.name.ifBlank { manifest.name.ifBlank { "Subtitle Addon" } },
                )
              }.orEmpty()
            }.getOrDefault(emptyList())
          }
        }.flatMap { it.await() }
          .let { all ->
            com.example.ui.player.PlayerStartupSubtitles.deduplicateAndSortAddonSubtitles(all)
          }
      }
    }

  internal fun parseSubtitlesJson(
    rawJson: String,
    addonName: String,
  ): List<AddonSubtitleOption> {
    val trimmed = rawJson.trimStart()
    if (trimmed.isEmpty() || trimmed.startsWith("<")) return emptyList()
    val parsed =
      runCatching { gson.fromJson(rawJson, StremioSubtitlesResponse::class.java) }.getOrNull()
        ?: return emptyList()
    return parsed.subtitles.mapNotNullIndexed { idx, item ->
      val url = item.url?.trim()?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        ?: return@mapNotNullIndexed null
      val rawLang = item.lang?.trim()?.takeIf { it.isNotBlank() } ?: "und"
      val normLang = com.example.ui.player.PlayerStartupSubtitles.normalizeSubtitleLanguageKey(rawLang)
      val displayLang = com.example.ui.player.PlayerStartupSubtitles.canonicalLanguageDisplayName(normLang, resolveSubtitleLangLabel(rawLang))
      val lowerUrl = url.lowercase()
      val isVtt = lowerUrl.contains(".vtt") || lowerUrl.contains("format=vtt")
      val urlKey = com.example.ui.player.PlayerStartupSubtitles.canonicalSubtitleUrlKey(url)
      val id = "addon:${addonName.lowercase()}:$normLang:${Integer.toHexString(urlKey.hashCode())}"
      val rawFileLabel =
        listOf(item.filename, item.title, item.name)
          .firstNotNullOfOrNull { it?.trim()?.takeIf { s -> s.isNotBlank() } }
          ?: runCatching {
            val seg = java.net.URI(url).rawPath?.substringAfterLast('/').orEmpty()
            val decoded = java.net.URLDecoder.decode(seg, "UTF-8").trim()
            if (decoded.endsWith(".srt", true) || decoded.endsWith(".vtt", true)) decoded else null
          }.getOrNull()
      val dlLabel =
        item.downloads?.takeIf { it > 0L }?.let { count ->
          when {
            count >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000L -> String.format(java.util.Locale.US, "%.1fk", count / 1_000.0)
            else -> count.toString()
          }
        }
      val tagLabel =
        when {
          item.hearingImpaired == true -> "SDH"
          rawFileLabel?.contains("sdh", ignoreCase = true) == true -> "SDH"
          rawFileLabel?.contains("forced", ignoreCase = true) == true -> "Forced"
          else -> null
        }
      AddonSubtitleOption(
        id = id,
        url = url,
        langCode = normLang,
        langLabel = displayLang,
        addonName = addonName,
        isVtt = isVtt,
        releaseName = rawFileLabel,
        downloadsLabel = dlLabel,
        tag = tagLabel,
      )
    }
  }

  private fun <T, R> Iterable<T>.mapNotNullIndexed(transform: (Int, T) -> R?): List<R> {
    val out = ArrayList<R>()
    var i = 0
    for (item in this) {
      val mapped = transform(i++, item)
      if (mapped != null) out.add(mapped)
    }
    return out
  }

  private fun resolveSubtitleLangLabel(rawLang: String): String {
    val normalized = rawLang.trim().lowercase().replace('_', '-')
    val iso3Map =
      mapOf(
        "eng" to "English",
        "spa" to "Spanish",
        "fra" to "French",
        "fre" to "French",
        "deu" to "German",
        "ger" to "German",
        "ita" to "Italian",
        "por" to "Portuguese",
        "pob" to "Portuguese (Brazil)",
        "hin" to "Hindi",
        "tam" to "Tamil",
        "tel" to "Telugu",
        "mal" to "Malayalam",
        "kan" to "Kannada",
        "ben" to "Bengali",
        "mar" to "Marathi",
        "urd" to "Urdu",
        "ara" to "Arabic",
        "jpn" to "Japanese",
        "kor" to "Korean",
        "zho" to "Chinese",
        "chi" to "Chinese",
        "rus" to "Russian",
        "tur" to "Turkish",
        "nld" to "Dutch",
        "dut" to "Dutch",
        "pol" to "Polish",
        "ind" to "Indonesian",
        "vie" to "Vietnamese",
        "tha" to "Thai",
        "fil" to "Filipino",
        "tgl" to "Tagalog",
      )
    iso3Map[normalized]?.let { return it }
    val locale = Locale.forLanguageTag(normalized)
    val display = locale.getDisplayLanguage(Locale.ENGLISH)
    return if (display.isNotBlank() && !display.equals(normalized, ignoreCase = true) && !display.equals("und", ignoreCase = true)) {
      display.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
    } else {
      rawLang.uppercase(Locale.ENGLISH)
    }
  }

  /**
   * Downloads an addon subtitle URL into [cacheDir]/subtitles/, transparently handling redirects,
   * GZip payloads, UTF-8 decoding (stripping BOM), and detecting SRT vs VTT format.
   */
  suspend fun downloadSubtitleToCache(
    url: String,
    cacheDir: File,
    preferredVtt: Boolean = false,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        validateHttpUrl(url)
        val req =
          Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "text/vtt, application/x-subrip, text/plain, */*")
            .header("Accept-Encoding", "gzip")
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            throw StremioAddonException("Subtitle download failed (HTTP ${resp.code})", httpCode = resp.code)
          }
          val body = resp.body ?: throw StremioAddonException("Subtitle response was empty.")
          val rawBytes = body.bytes()
          if (rawBytes.isEmpty()) throw StremioAddonException("Downloaded subtitle file is empty.")
          val isGzipMagic =
            rawBytes.size >= 2 && (rawBytes[0].toInt() and 0xFF) == 0x1F && (rawBytes[1].toInt() and 0xFF) == 0x8B
          val encodingHeader = resp.header("Content-Encoding").orEmpty()
          val decodedBytes =
            if (isGzipMagic || encodingHeader.equals("gzip", ignoreCase = true)) {
              GZIPInputStream(rawBytes.inputStream()).use { it.readBytes() }
            } else {
              rawBytes
            }
          val text = decodedBytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
          if (text.isBlank()) throw StremioAddonException("Subtitle file contained no readable text.")
          val isActuallyVtt =
            preferredVtt || text.trimStart().startsWith("WEBVTT", ignoreCase = true)
          val ext = if (isActuallyVtt) "vtt" else "srt"
          val dir = File(cacheDir, "subtitles").apply { mkdirs() }
          val fileHash = Integer.toHexString(url.hashCode())
          val outFile = File(dir, "sub_$fileHash.$ext")
          outFile.writeText(text, Charsets.UTF_8)
          outFile
        }
      }
    }

  internal fun parseManifestJson(rawJson: String): StremioManifest {
    val trimmed = rawJson.trimStart()
    if (trimmed.startsWith("<")) {
      throw StremioAddonException(
        "This URL returned a web page instead of manifest.json. Tap 'Configure CNCVerse Portal' below to create/select your profile and auto-import its /u/<id>/manifest.json link."
      )
    }
    if (
      (trimmed.contains("\"pluginLists\"") ||
        trimmed.contains("\"pluginClassName\"") ||
        (trimmed.contains("\"repositoryUrl\"") && trimmed.contains("\"iconUrl\""))) &&
        !trimmed.contains("\"resources\"") && !trimmed.contains("\"catalogs\"")
    ) {
      throw StremioAddonException(
        "This looks like a CloudStream (.cs3) repo JSON, not a Stremio manifest. Load it via CNCVerse Bridge or Settings → CNCVerse & CloudStream (.cs3)."
      )
    }
    val manifest =
      try {
        gson.fromJson(rawJson, StremioManifest::class.java)
      } catch (e: JsonSyntaxException) {
        throw StremioAddonException("Invalid manifest JSON format: ${e.localizedMessage}", cause = e)
      } ?: throw StremioAddonException("Addon returned an empty manifest.")
    if (manifest.id.isBlank() && manifest.name.isBlank()) {
      throw StremioAddonException("Manifest JSON is missing required addon id/name fields.")
    }
    return manifest
  }

  internal fun parseCatalogJson(rawJson: String): List<StremioMeta> {
    val trimmed = rawJson.trimStart()
    if (trimmed.startsWith("<")) {
      throw StremioAddonException("Catalog endpoint returned HTML instead of JSON.")
    }
    val response =
      try {
        gson.fromJson(rawJson, StremioCatalogResponse::class.java)
      } catch (e: JsonSyntaxException) {
        throw StremioAddonException("Invalid catalog JSON format: ${e.localizedMessage}", cause = e)
      }
    return response?.metas
      .orEmpty()
      .filter { it.id.isNotBlank() }
      .map { meta ->
        val resolved = meta.resolvedDisplayName()
        if (meta.name == resolved) meta else meta.copy(name = resolved)
      }
  }

  internal fun parseStreamsJson(rawJson: String): List<ResolvedStream> {
    val trimmed = rawJson.trimStart()
    if (trimmed.startsWith("<")) {
      throw StremioAddonException("Stream endpoint returned HTML instead of JSON.")
    }
    val response =
      try {
        gson.fromJson(rawJson, StremioStreamsResponse::class.java)
      } catch (e: JsonSyntaxException) {
        throw StremioAddonException("Invalid stream JSON format: ${e.localizedMessage}", cause = e)
      }
    return response?.streams.orEmpty().mapIndexedNotNull { index, stream ->
      val (cleanUrl, pipeHeaders) = parseUrlAndPipeHeaders(stream.url ?: return@mapIndexedNotNull null)
      if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
        !cleanUrl.startsWith("https://", ignoreCase = true)
      ) {
        return@mapIndexedNotNull null
      }

      val mergedHeaders = extractMergedStreamHeaders(stream, pipeHeaders)
      val subtitleText =
        stream.title?.trim()?.takeIf { it.isNotBlank() }
          ?: stream.description?.trim()?.takeIf { it.isNotBlank() }
          ?: stream.behaviorHints?.filename?.trim()?.takeIf { it.isNotBlank() }
          ?: "Live feed"

      ResolvedStream(
        label = stream.name?.trim()?.ifBlank { null } ?: "Stream ${index + 1}",
        subtitle = subtitleText.replace('\n', ' '),
        url = cleanUrl,
        headers = mergedHeaders,
      )
    }
  }

  fun parseVodStreamsPublic(
    rawJson: String,
    addonName: String,
    sourceLogoUrl: String? = null,
    baseUrlForRelative: String? = null,
  ): List<VodStreamItem> =
    parseVodStreamsJson(rawJson, addonName, sourceLogoUrl, baseUrlForRelative)

  internal fun parseVodStreamsJson(
    rawJson: String,
    addonName: String,
    sourceLogoUrl: String? = null,
    baseUrlForRelative: String? = null,
  ): List<VodStreamItem> {
    val trimmed = rawJson.trimStart()
    if (trimmed.startsWith("<")) {
      throw StremioAddonException("Stream endpoint returned HTML instead of JSON.")
    }
    val rawStreams: List<StremioStream> =
      try {
        val root = JsonParser.parseString(rawJson)
        val streamsEl =
          when {
            root.isJsonObject -> {
              val obj = root.asJsonObject
              obj.get("streams")
                ?: obj.getAsJsonObject("result")?.get("streams")
                ?: obj.getAsJsonObject("data")?.get("streams")
            }
            root.isJsonArray -> root
            else -> null
          }
        if (streamsEl != null && streamsEl.isJsonArray) {
          streamsEl.asJsonArray.mapNotNull { el ->
            runCatching { gson.fromJson(el, StremioStream::class.java) }.getOrNull()
          }
        } else {
          gson.fromJson(rawJson, StremioStreamsResponse::class.java)?.streams.orEmpty()
        }
      } catch (e: Exception) {
        throw StremioAddonException("Invalid stream JSON format: ${e.localizedMessage}", cause = e)
      }
    val cleanAddon = VodStreamParser.stripEmojisAndSymbols(addonName).ifBlank { addonName.ifBlank { "Stream" } }
    var missingUrlCount = 0
    var invalidUrlCount = 0
    var parseErrorCount = 0
    val rawMovieBoxCount =
      rawStreams.count {
        "${it.name.orEmpty()} ${it.title.orEmpty()} ${it.description.orEmpty()}".contains("moviebox", ignoreCase = true)
      }
    val parsed =
      rawStreams.mapIndexedNotNull { index, stream ->
        try {
          val rawUrl =
            stream.url?.replace("\r", "")?.replace("\n", "")?.trim()
              ?.takeIf { it.isNotBlank() }
          if (rawUrl == null) {
            missingUrlCount++
            return@mapIndexedNotNull null
          }
          val (pipeCleanUrl, pipeHeaders) = parseUrlAndPipeHeaders(rawUrl)
          val cleanUrl =
            when {
              pipeCleanUrl.startsWith("http://", ignoreCase = true) ||
                pipeCleanUrl.startsWith("https://", ignoreCase = true) -> pipeCleanUrl
              pipeCleanUrl.startsWith("//") -> "https:$pipeCleanUrl"
              pipeCleanUrl.startsWith("/") && !baseUrlForRelative.isNullOrBlank() -> {
                val origin =
                  runCatching {
                    val uri = URI(baseUrlForRelative)
                    val portPart = if (uri.port > 0) ":${uri.port}" else ""
                    "${uri.scheme}://${uri.host}$portPart"
                  }.getOrNull() ?: baseUrlForRelative.trimEnd('/')
                "$origin$pipeCleanUrl"
              }
              else -> {
                invalidUrlCount++
                return@mapIndexedNotNull null
              }
            }

          val mergedHeaders = extractMergedStreamHeaders(stream, pipeHeaders)
          val parsedSubs = extractStreamSubtitles(stream, baseUrlForRelative)
          val details =
            runCatching { VodStreamParser.parseStreamDetails(stream, cleanAddon, cleanUrl) }
              .getOrElse {
                ParsedStreamDetails(
                  baseTitle = stream.name?.trim()?.takeIf { it.isNotBlank() } ?: cleanAddon,
                  resolutionBadge = "Auto",
                  resolutionRank = 0,
                  providerName = cleanAddon,
                )
              }
          val qInt =
            runCatching {
              StreamRank.resolutionOf("${stream.name.orEmpty()} ${stream.title.orEmpty()} ${stream.behaviorHints?.filename.orEmpty()} $cleanUrl")
            }.getOrDefault(0)
          val formatLabel =
            runCatching {
              VodStreamParser.detectFormatLabel(
                listOfNotNull(stream.name, stream.title, stream.description, stream.behaviorHints?.filename)
                  .joinToString(" "),
                cleanUrl,
              )
            }.getOrDefault("STREAM")
          val originalLabel =
            stream.name?.trim()?.takeIf { it.isNotBlank() }
              ?: details.baseTitle.ifBlank { "$cleanAddon ${index + 1}" }
          val resolved =
            ResolvedStream(
              label = originalLabel,
              subtitle = details.descriptionPreview ?: stream.title?.trim().orEmpty(),
              url = cleanUrl,
              headers = mergedHeaders,
              addonKey = cleanAddon,
              subtitles = parsedSubs,
              quality = qInt,
              torrent = cleanUrl.startsWith("magnet:", ignoreCase = true),
              fileIdx = stream.fileIdx,
              bingeGroup = stream.behaviorHints?.bingeGroup,
            )
          VodStreamItem(
            sourceName = cleanAddon,
            title = details.baseTitle.ifBlank { originalLabel },
            qualityBadge = details.resolutionBadge,
            formatLabel = formatLabel,
            stream = resolved,
            sourceLogoUrl = sourceLogoUrl,
            parsedDetails = details,
          )
        } catch (e: Exception) {
          parseErrorCount++
          runCatching { Log.w(TAG, "Skipped malformed stream #$index from $cleanAddon: ${e.message}") }
          null
        }
      }
    val parsedMovieBoxCount =
      parsed.count {
        "${it.title} ${it.stream.label} ${it.stream.subtitle}".contains("moviebox", ignoreCase = true)
      }
    runCatching {
      Log.i(
        TAG,
        "Parsed ${parsed.size}/${rawStreams.size} VOD streams for $cleanAddon " +
          "(missingUrl=$missingUrlCount invalidUrl=$invalidUrlCount errors=$parseErrorCount" +
          (if (rawMovieBoxCount > 0 || cleanAddon.contains("moviebox", true)) " moviebox=$parsedMovieBoxCount/$rawMovieBoxCount" else "") +
          ")",
      )
    }
    return parsed
  }

  /**
   * Parses Stremio/CNCVerse JSON into the unified Phase 1 [Stream] model:
   * - Extracts `behaviorHints.proxyHeaders.request` & pipe headers
   * - Detects `externalUrl` / `ytId` -> `external = true`
   * - Converts `infoHash` (len >= 32) -> `magnet:` (max 25 trackers), `torrent = true`, `fileIdx`
   * - Extracts `subtitles[]` -> [SubtitleTrack]
   * - Computes `quality` via [StreamRank.resolutionOf]
   */
  fun parseUnifiedStreamsJson(
    rawJson: String,
    addonName: String,
    sourceLogoUrl: String? = null,
    baseUrlForRelative: String? = null,
  ): List<Stream> {
    val trimmed = rawJson.trimStart()
    if (trimmed.startsWith("<")) {
      throw StremioAddonException("Stream endpoint returned HTML instead of JSON.")
    }
    val rawStreams: List<StremioStream> =
      try {
        val root = JsonParser.parseString(rawJson)
        val streamsEl =
          when {
            root.isJsonObject -> {
              val obj = root.asJsonObject
              obj.get("streams")
                ?: obj.getAsJsonObject("result")?.get("streams")
                ?: obj.getAsJsonObject("data")?.get("streams")
            }
            root.isJsonArray -> root
            else -> null
          }
        if (streamsEl != null && streamsEl.isJsonArray) {
          streamsEl.asJsonArray.mapNotNull { el ->
            runCatching { gson.fromJson(el, StremioStream::class.java) }.getOrNull()
          }
        } else {
          gson.fromJson(rawJson, StremioStreamsResponse::class.java)?.streams.orEmpty()
        }
      } catch (e: Exception) {
        throw StremioAddonException("Invalid stream JSON format: ${e.localizedMessage}", cause = e)
      }
    val cleanAddon = VodStreamParser.stripEmojisAndSymbols(addonName).ifBlank { addonName.ifBlank { "Stream" } }
    var droppedNoUrl = 0
    var droppedInvalidUrl = 0
    var parseErrors = 0
    val rawMovieBoxCount =
      rawStreams.count {
        "${it.name.orEmpty()} ${it.title.orEmpty()} ${it.description.orEmpty()}".contains("moviebox", ignoreCase = true)
      }
    val parsed =
      rawStreams.mapIndexedNotNull { index, stream ->
        try {
          val externalUrl = stream.externalUrl?.trim()?.takeIf { it.isNotBlank() }
          val ytId = stream.ytId?.trim()?.takeIf { it.isNotBlank() }
          val infoHash = stream.infoHash?.trim()?.takeIf { it.length >= 32 }
          val rawUrl = stream.url?.replace("\r", "")?.replace("\n", "")?.trim()?.takeIf { it.isNotBlank() }

          val (finalUrl, pipeHeaders, isTorrent, isExternal) =
            when {
              rawUrl != null -> {
                val (pipeClean, ph) = parseUrlAndPipeHeaders(rawUrl)
                val resolvedUrl =
                  when {
                    pipeClean.startsWith("http://", true) || pipeClean.startsWith("https://", true) -> pipeClean
                    pipeClean.startsWith("magnet:", true) -> pipeClean
                    pipeClean.startsWith("//") -> "https:$pipeClean"
                    pipeClean.startsWith("/") && !baseUrlForRelative.isNullOrBlank() -> {
                      val origin =
                        runCatching {
                          val uri = URI(baseUrlForRelative)
                          val portPart = if (uri.port > 0) ":${uri.port}" else ""
                          "${uri.scheme}://${uri.host}$portPart"
                        }.getOrNull() ?: baseUrlForRelative.trimEnd('/')
                      "$origin$pipeClean"
                    }
                    else -> {
                      droppedInvalidUrl++
                      return@mapIndexedNotNull null
                    }
                  }
                val torrent = resolvedUrl.startsWith("magnet:", true)
                Quadruple(resolvedUrl, ph, torrent, false)
              }
              infoHash != null -> {
                val magnet =
                  buildMagnetFromInfoHash(
                    infoHash = infoHash,
                    displayName = stream.behaviorHints?.filename ?: stream.title ?: stream.name,
                    sources = stream.sources,
                  ) ?: run {
                    droppedNoUrl++
                    return@mapIndexedNotNull null
                  }
                Quadruple(magnet, emptyMap(), true, false)
              }
              externalUrl != null -> Quadruple(externalUrl, emptyMap(), false, true)
              ytId != null -> Quadruple("https://www.youtube.com/watch?v=$ytId", emptyMap(), false, true)
              else -> {
                droppedNoUrl++
                return@mapIndexedNotNull null
              }
            }

          val mergedHeaders = extractMergedStreamHeaders(stream, pipeHeaders)
          val subs = extractStreamSubtitles(stream, baseUrlForRelative)
          val displayName =
            stream.name?.trim()?.takeIf { it.isNotBlank() } ?: "$cleanAddon ${index + 1}"
          val displayTitle =
            listOfNotNull(
              stream.title?.trim()?.takeIf { it.isNotBlank() },
              stream.description?.trim()?.takeIf { it.isNotBlank() },
              stream.behaviorHints?.filename?.trim()?.takeIf { it.isNotBlank() },
            ).distinct().joinToString(" · ")
          val quality =
            runCatching {
              StreamRank.resolutionOf(
                "${stream.name.orEmpty()} ${stream.title.orEmpty()} ${stream.behaviorHints?.filename.orEmpty()}"
              )
            }.getOrDefault(0)
          Stream(
            addon = cleanAddon,
            name = displayName,
            title = displayTitle.replace('\n', ' '),
            url = finalUrl,
            headers = mergedHeaders,
            external = isExternal,
            subtitles = subs,
            quality = quality,
            torrent = isTorrent,
            fileIdx = stream.fileIdx,
            sourceLogoUrl = sourceLogoUrl,
            bingeGroup = stream.behaviorHints?.bingeGroup,
          )
        } catch (e: Exception) {
          parseErrors++
          runCatching { Log.w(TAG, "Skipped malformed unified stream #$index from $cleanAddon: ${e.message}") }
          null
        }
      }
    val parsedMovieBoxCount =
      parsed.count {
        "${it.name} ${it.title}".contains("moviebox", ignoreCase = true)
      }
    runCatching {
      Log.i(
        TAG,
        "Unified parsed ${parsed.size}/${rawStreams.size} streams for $cleanAddon " +
          "(noUrl=$droppedNoUrl invalidUrl=$droppedInvalidUrl errors=$parseErrors" +
          (if (rawMovieBoxCount > 0 || cleanAddon.contains("moviebox", true)) " moviebox=$parsedMovieBoxCount/$rawMovieBoxCount" else "") +
          ")",
      )
    }
    return parsed
  }

  private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  private fun extractStreamSubtitles(
    stream: StremioStream,
    baseUrlForRelative: String?,
  ): List<SubtitleTrack> =
    stream.subtitles.orEmpty().mapNotNull { sub ->
      val rawSubUrl = sub.url?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val resolved =
        if (!baseUrlForRelative.isNullOrBlank()) resolveImageUrl(rawSubUrl, baseUrlForRelative) ?: rawSubUrl
        else rawSubUrl
      val lang = sub.lang?.trim().orEmpty().ifBlank { "und" }
      val label = sub.label?.trim().orEmpty().ifBlank { lang.uppercase() }
      SubtitleTrack(url = resolved, lang = lang, label = label)
    }

  private fun canonicalStreamHeaderKey(rawKey: String): String =
    when (rawKey.trim().lowercase()) {
      "user-agent", "useragent" -> "User-Agent"
      "referer", "referrer" -> "Referer"
      "origin" -> "Origin"
      "cookie" -> "Cookie"
      "authorization" -> "Authorization"
      else -> rawKey.trim()
    }

  private fun extractMergedStreamHeaders(
    stream: StremioStream,
    pipeHeaders: Map<String, String>,
  ): Map<String, String> {
    val mergedHeaders = LinkedHashMap<String, String>()
    pipeHeaders.forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) mergedHeaders[canonicalStreamHeaderKey(k)] = v.trim()
    }
    stream.behaviorHints?.headers?.forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) mergedHeaders[canonicalStreamHeaderKey(k)] = v.trim()
    }
    stream.behaviorHints?.proxyHeaders?.request?.forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) mergedHeaders[canonicalStreamHeaderKey(k)] = v.trim()
    }
    return mergedHeaders
  }

  internal fun parseUrlAndPipeHeaders(rawUrl: String): Pair<String, Map<String, String>> {
    val trimmed = rawUrl.trim()
    val pipeIndex = trimmed.indexOf('|')
    if (pipeIndex <= 0) return trimmed to emptyMap()

    val cleanUrl = trimmed.substring(0, pipeIndex).trim()
    val headerPart = trimmed.substring(pipeIndex + 1).trim()
    val headers = LinkedHashMap<String, String>()
    headerPart.split('&').forEach { pair ->
      val eqIdx = pair.indexOf('=')
      if (eqIdx > 0) {
        val rawKey = pair.substring(0, eqIdx).trim()
        val rawVal = pair.substring(eqIdx + 1).trim()
        val decodedKey =
          runCatching { URLDecoder.decode(rawKey, Charsets.UTF_8.name()) }.getOrDefault(rawKey)
        val decodedVal =
          runCatching { URLDecoder.decode(rawVal, Charsets.UTF_8.name()) }.getOrDefault(rawVal)
        val normalizedKey =
          when (decodedKey.lowercase()) {
            "user-agent", "useragent" -> "User-Agent"
            "referer", "referrer" -> "Referer"
            "origin" -> "Origin"
            "cookie" -> "Cookie"
            "authorization" -> "Authorization"
            else -> decodedKey
          }
        if (normalizedKey.isNotBlank() && decodedVal.isNotBlank()) {
          headers[normalizedKey] = decodedVal
        }
      }
    }
    return cleanUrl to headers
  }

  fun resolveImageUrl(rawUrl: String?, baseUrl: String): String? {
    val clean = rawUrl?.trim()?.substringBefore('|')?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
      clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("http://", ignoreCase = true) -> clean
      clean.startsWith("//") -> "https:$clean"
      clean.startsWith("/") -> {
        val root =
          runCatching {
            val uri = URI(baseUrl)
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portPart"
          }.getOrDefault(baseUrl.trimEnd('/'))
        "$root$clean"
      }
      else -> null
    }
  }

  private fun executeGet(
    url: String,
    refererBase: String? = null,
    client: OkHttpClient = httpClient,
  ): String {
    val requestBuilder =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json, text/plain, */*")
        .header("Accept-Language", "en-US,en;q=0.9")
        .header("User-Agent", BROWSER_USER_AGENT)
    if (!refererBase.isNullOrBlank()) {
      requestBuilder.header("Referer", "$refererBase/")
    }
    try {
      client.newCall(requestBuilder.build()).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val serverErrorCode = extractServerErrorCode(body)
          val msg =
            when {
              serverErrorCode == "profile_required" ->
                "CNCVerse requires a personal profile URL (/u/<profileId>/manifest.json) instead of root /manifest.json (HTTP 403)."
              serverErrorCode != null ->
                "HTTP ${response.code} from addon server ($serverErrorCode)."
              response.code == 403 ->
                "HTTP 403 Forbidden from addon server. Check profile URL or open CNCVerse Portal to authorize your profile."
              else ->
                "HTTP ${response.code} from addon server."
            }
          throw StremioAddonException(
            message = msg,
            httpCode = response.code,
            errorCode = serverErrorCode,
          )
        }
        if (body.isBlank()) {
          throw StremioAddonException("Addon returned an empty response.")
        }
        return body
      }
    } catch (e: StremioAddonException) {
      throw e
    } catch (e: IOException) {
      throw StremioAddonException(
        "Connection failed: ${e.localizedMessage ?: "Network timeout or unreachable host"}",
        cause = e,
      )
    }
  }

  private suspend fun executeGetCancellable(
    url: String,
    refererBase: String? = null,
    client: OkHttpClient = vodStreamClient,
  ): String =
    suspendCancellableCoroutine { cont ->
      val requestBuilder =
        Request.Builder()
          .url(url)
          .header("Accept", "application/json, text/plain, */*")
          .header("Accept-Language", "en-US,en;q=0.9")
          .header("User-Agent", BROWSER_USER_AGENT)
      if (!refererBase.isNullOrBlank()) {
        requestBuilder.header("Referer", "$refererBase/")
      }
      val call = client.newCall(requestBuilder.build())
      cont.invokeOnCancellation { runCatching { call.cancel() } }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            if (!cont.isActive) return
            cont.resumeWithException(
              StremioAddonException(
                "Connection failed: ${e.localizedMessage ?: "Network timeout or unreachable host"}",
                cause = e,
              )
            )
          }

          override fun onResponse(call: Call, response: Response) {
            try {
              response.use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                  val serverErrorCode = extractServerErrorCode(body)
                  val msg =
                    when {
                      serverErrorCode == "profile_required" ->
                        "CNCVerse requires a personal profile URL (/u/<profileId>/manifest.json) instead of root /manifest.json (HTTP 403)."
                      serverErrorCode != null ->
                        "HTTP ${res.code} from addon server ($serverErrorCode)."
                      res.code == 403 ->
                        "HTTP 403 Forbidden from addon server. Check profile URL or open CNCVerse Portal to authorize your profile."
                      else ->
                        "HTTP ${res.code} from addon server."
                    }
                  if (cont.isActive) {
                    cont.resumeWithException(
                      StremioAddonException(
                        message = msg,
                        httpCode = res.code,
                        errorCode = serverErrorCode,
                      )
                    )
                  }
                  return
                }
                if (cont.isActive) cont.resume(body)
              }
            } catch (t: Throwable) {
              if (cont.isActive) cont.resumeWithException(t)
            }
          }
        }
      )
    }

  /**
   * Streams results for a single Stremio addon using the unified Phase 1 [Stream] contract.
   * Classifies HTTP 4xx as EMPTY (keeps addon alive), network/5xx as ERROR, and never swallows [CancellationException].
   */
  fun streamFlowForAddon(
    addonName: String,
    manifestOrBaseUrl: String,
    type: String,
    streamId: String,
    sourceLogoUrl: String? = null,
    alternateStreamIds: List<String> = emptyList(),
  ): Flow<List<Stream>> = flow {
    val cleanBase = extractBaseUrl(manifestOrBaseUrl)
    val cleanAddon = VodStreamParser.stripEmojisAndSymbols(addonName).ifBlank { addonName.ifBlank { "Stremio Addon" } }
    val candidateIds = (listOf(streamId) + alternateStreamIds).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val collected = mutableListOf<Stream>()
    var hardError: Throwable? = null

    for (candidateId in candidateIds) {
      val endpoint = buildVodStreamEndpoint(manifestOrBaseUrl, type, candidateId)
      try {
        validateHttpUrl(endpoint)
        val body = executeGetCancellable(endpoint, refererBase = cleanBase, client = vodStreamClient)
        if (body.isBlank()) continue
        val parsed =
          parseUnifiedStreamsJson(
            rawJson = body,
            addonName = cleanAddon,
            sourceLogoUrl = sourceLogoUrl,
            baseUrlForRelative = cleanBase,
          )
        if (parsed.isNotEmpty()) {
          collected.addAll(parsed)
          break
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: StremioAddonException) {
        // HTTP 4xx means the addon answered normally and simply doesn't have this title -> EMPTY
        if (e.httpCode != null && e.httpCode in 400..499) {
          continue
        }
        hardError = e
      } catch (t: Throwable) {
        hardError = t
      }
    }

    if (collected.isNotEmpty()) {
      emit(collected)
    } else if (hardError != null) {
      throw hardError
    }
  }

  /**
   * Checks cached/lazy manifest capability for `(resource, type, id)` before hitting stream endpoints.
   */
  suspend fun supportsResource(
    manifestOrBaseUrl: String,
    resource: String,
    type: String,
    id: String,
  ): Boolean {
    val normalized = normalizeManifestUrl(manifestOrBaseUrl)
    val cleanBase = extractBaseUrl(normalized)
    val manifest =
      manifestCache[cleanBase]
        ?: try {
          withTimeoutOrNull(CNC_INSPECT_TIMEOUT_MS) { fetchManifest(normalized).getOrNull() }
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Throwable) {
          null
        }
    return manifest?.supports(resource, type, id) ?: true
  }

  /**
   * CNCVerse Bridge adapter emitting unified [Stream] batches incrementally per provider/source
   * with concurrency capped at `Semaphore(8)` and `addon = "CNCVerse · <sourceName>"`.
   */
  fun cncVerseBridgeStreamFlow(
    cncManifestUrl: String,
    type: String,
    streamId: String,
    alternateStreamIds: List<String> = emptyList(),
  ): Flow<List<Stream>> = channelFlow {
    val cleanCnc = normalizeManifestUrl(cncManifestUrl)
    if (
      (!cleanCnc.startsWith("http://", true) && !cleanCnc.startsWith("https://", true)) ||
      CncVerseDefaults.isPortalUrlMissingProfile(cleanCnc)
    ) {
      return@channelFlow
    }
    val inspect =
      withTimeoutOrNull(CNC_INSPECT_TIMEOUT_MS) {
        inspectNonLiveCncCatalogs(cleanCnc)
      } ?: return@channelFlow
    val (manifest, nonLiveCatalogs) = inspect.getOrNull() ?: return@channelFlow
    if (nonLiveCatalogs.isEmpty() || !manifest.supports("stream", type, streamId)) return@channelFlow

    val logoUrl = resolveManifestLogoUrl(manifest, cleanCnc)
    val baseName = VodStreamParser.stripEmojisAndSymbols(manifest.name).ifBlank { "Bridge" }
    val bridgeKey =
      if (baseName.startsWith("CNCVerse", ignoreCase = true)) baseName
      else "CNCVerse · $baseName"
    val sem = Semaphore(8)
    val t0 = System.currentTimeMillis()
    var emittedAny = false

    val ok =
      withTimeoutOrNull(StreamCoordinator.ADDON_BUDGET_MS) {
        sem.withPermit {
          streamFlowForAddon(
            addonName = bridgeKey,
            manifestOrBaseUrl = cleanCnc,
            type = type,
            streamId = streamId,
            sourceLogoUrl = logoUrl,
            alternateStreamIds = alternateStreamIds,
          ).collect { batch ->
            if (batch.isNotEmpty()) {
              emittedAny = true
              send(batch)
            }
          }
        }
        true
      }
    val dt = (System.currentTimeMillis() - t0).coerceAtLeast(0L)
    SourceHealth.recordFetch(
      bridgeKey,
      when {
        ok == null -> SourceHealth.Fetch.SLOW
        emittedAny -> SourceHealth.Fetch.OK
        else -> SourceHealth.Fetch.EMPTY
      },
      dt,
    )
  }

  private fun extractServerErrorCode(body: String): String? {
    if (!body.trimStart().startsWith("{")) return null
    return runCatching {
      val obj = JsonParser.parseString(body).asJsonObject
      obj.get("error")?.asString?.takeIf { it.isNotBlank() }
        ?: obj.get("message")?.asString?.takeIf { it.isNotBlank() }
    }.getOrNull()
  }

  private fun validateHttpUrl(url: String) {
    if (!url.startsWith("http://", ignoreCase = true) &&
      !url.startsWith("https://", ignoreCase = true)
    ) {
      throw StremioAddonException("Addon URL must start with http:// or https://")
    }
  }

  internal fun encodePathSegment(segment: String): String =
    URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")

  /**
   * Encodes a Stremio stream ID (`tt1234567` or `tt1234567:1:2`) while keeping literal `:`
   * separators intact, matching Stremio addon routing (`stream/series/{id}:{season}:{episode}.json`).
   */
  internal fun encodeStreamPathId(streamId: String): String =
    streamId.trim().split(':').joinToString(":") { encodePathSegment(it) }

  suspend fun fetchVodCatalog(
    manifestOrBaseUrl: String,
    type: String,
    catalogId: String = "top",
    extraSegment: String? = null,
    forceRefresh: Boolean = false,
  ): Result<List<VodCatalogItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanBase = extractBaseUrl(manifestOrBaseUrl)
        val encodedType = encodePathSegment(type)
        val encodedCatalogId = encodePathSegment(catalogId)
        val endpoint =
          if (extraSegment.isNullOrBlank()) {
            "$cleanBase/catalog/$encodedType/$encodedCatalogId.json"
          } else {
            "$cleanBase/catalog/$encodedType/$encodedCatalogId/$extraSegment.json"
          }
        val cacheKey = endpoint
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
          val cached = vodCatalogCache[cacheKey]
          if (cached != null && now - cached.cachedAtMs < VOD_CATALOG_CACHE_TTL_MS) {
            return@runCatching cached.items
          }
        }
        validateHttpUrl(endpoint)
        val body = executeGet(endpoint, refererBase = cleanBase, client = vodStreamClient)
        val metas = parseCatalogJson(body)
        val items =
          metas.map { meta ->
            val resolved = meta.toVodCatalogItem(fallbackType = type)
            resolved.copy(
              poster = resolveImageUrl(resolved.poster, cleanBase),
              background = resolveImageUrl(resolved.background, cleanBase),
              logo = resolveImageUrl(resolved.logo, cleanBase),
              sourceManifestUrl = manifestOrBaseUrl.trim().takeIf { it.isNotBlank() },
            )
          }
        if (items.isNotEmpty()) {
          vodCatalogCache[cacheKey] = CachedVodCatalog(items, now)
        }
        items
      }
    }

  suspend fun discoverAddonHomeFeedRows(
    addons: List<VodAddonConfig>,
    cncManifestUrl: String = "",
  ): List<HomeFeedRowPref> =
    withContext(Dispatchers.IO) {
      val discovered = mutableListOf<HomeFeedRowPref>()
      val candidates = mutableListOf<Pair<String, String>>()

      addons
        .filter { it.enabled && it.manifestUrl.isNotBlank() }
        .filterNot { it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true) }
        .forEach { addon ->
          candidates.add(addon.manifestUrl to addon.name)
        }

      val cleanCnc = cncManifestUrl.trim()
      if (cleanCnc.startsWith("http://", true) || cleanCnc.startsWith("https://", true)) {
        if (!CncVerseDefaults.isPortalUrlMissingProfile(cleanCnc)) {
          candidates.add(cleanCnc to "CNC")
        }
      }

      coroutineScope {
        candidates
          .distinctBy { extractBaseUrl(it.first) }
          .map { (manifestUrl, fallbackLabel) ->
            async {
              val base = extractBaseUrl(manifestUrl)
              val manifest =
                manifestCache[base] ?: fetchManifest(manifestUrl).getOrNull() ?: return@async emptyList()
              val sourceGroup =
                HomeFeedCatalogs.normalizeSourceGroupLabel(
                  VodStreamParser.stripEmojisAndSymbols(manifest.name).ifBlank { fallbackLabel }
                )
              manifest.catalogs
                .filter { cat ->
                  !CncVerseDefaults.isLiveTvCatalog(cat) &&
                    !cat.type.equals("tv", ignoreCase = true) &&
                    !cat.extra.any { it.isRequired && it.name.equals("search", ignoreCase = true) } &&
                    !cat.id.equals("search", ignoreCase = true)
                }
                .map { cat ->
                  val typeSuffix =
                    when (cat.type.lowercase()) {
                      "series" -> "Series"
                      "anime" -> "Anime"
                      else -> ""
                    }
                  val cleanCatName =
                    VodStreamParser.stripEmojisAndSymbols(cat.name)
                      .ifBlank { cat.id.replaceFirstChar { ch -> ch.uppercase() } }
                  val title =
                    if (typeSuffix.isNotEmpty() && !cleanCatName.contains(typeSuffix, ignoreCase = true)) {
                      "$cleanCatName ($typeSuffix)"
                    } else {
                      cleanCatName
                    }
                  HomeFeedRowPref(
                    id = HomeFeedCatalogs.addonCatalogRowId(manifestUrl, cat.type, cat.id),
                    title = title,
                    enabled = true,
                    sourceName = sourceGroup,
                    addonManifestUrl = manifestUrl,
                    catalogType = cat.type,
                    catalogId = cat.id,
                  )
                }
            }
          }
          .flatMap { it.await() }
          .forEach { discovered.add(it) }
      }
      discovered.distinctBy { it.id }
    }

  /**
   * Discovers Watch filter catalog sources: built-in TMDB Core & Cinemeta plus every enabled
   * Stremio/CNCVerse addon whose manifest declares a `"catalog"` resource (non-Live TV).
   */
  suspend fun discoverWatchAddonCatalogs(
    addons: List<VodAddonConfig>,
    cncManifestUrl: String = "",
  ): List<WatchAddonCatalogOption> =
    withContext(Dispatchers.IO) {
      val out = mutableListOf<WatchAddonCatalogOption>()
      out.add(
        WatchAddonCatalogOption(
          id = "tmdb_core",
          label = "TMDB Core",
          addonName = "TMDB Core",
          manifestUrl = null,
          catalogType = "movie",
          catalogId = "top",
          isBuiltIn = true,
        )
      )
      out.add(
        WatchAddonCatalogOption(
          id = "cinemeta_core",
          label = "Cinemeta",
          addonName = "Cinemeta",
          manifestUrl = CinemetaDefaults.DEFAULT_MANIFEST_URL,
          catalogType = "movie",
          catalogId = "top",
          isBuiltIn = true,
        )
      )
      val candidates = mutableListOf<Pair<String, String>>()
      addons
        .filter { it.enabled && it.manifestUrl.isNotBlank() }
        .filterNot { it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true) }
        .forEach { candidates.add(normalizeManifestUrl(it.manifestUrl) to it.name) }

      val cleanCnc = normalizeManifestUrl(cncManifestUrl)
      if (cleanCnc.startsWith("http://", true) || cleanCnc.startsWith("https://", true)) {
        if (!CncVerseDefaults.isPortalUrlMissingProfile(cleanCnc)) {
          candidates.add(cleanCnc to "CNCVerse")
        }
      }

      coroutineScope {
        candidates
          .distinctBy { extractBaseUrl(it.first) }
          .map { (manifestUrl, fallbackLabel) ->
            async {
              val base = extractBaseUrl(manifestUrl)
              val manifest =
                manifestCache[base] ?: fetchManifest(manifestUrl).getOrNull() ?: return@async emptyList()
              if (!manifest.supportsCatalogResource()) return@async emptyList()
              val addonName =
                VodStreamParser.stripEmojisAndSymbols(manifest.name).ifBlank { fallbackLabel }
              val nonLiveCatalogs =
                manifest.catalogs.filter { cat ->
                  !CncVerseDefaults.isLiveTvCatalog(cat) &&
                    !cat.type.equals("tv", ignoreCase = true) &&
                    !cat.extra.any { it.isRequired && it.name.equals("search", ignoreCase = true) } &&
                    !cat.id.equals("search", ignoreCase = true)
                }
              nonLiveCatalogs.take(3).map { cat ->
                val catLabel =
                  VodStreamParser.stripEmojisAndSymbols(cat.name)
                    .ifBlank { cat.id.replaceFirstChar { it.uppercase() } }
                val label =
                  if (nonLiveCatalogs.size == 1 || catLabel.equals(addonName, ignoreCase = true)) {
                    addonName
                  } else {
                    "$addonName · $catLabel"
                  }
                WatchAddonCatalogOption(
                  id = "addon:${base.hashCode().toUInt().toString(16)}:${cat.type}:${cat.id}",
                  label = label,
                  addonName = addonName,
                  manifestUrl = manifestUrl,
                  catalogType = cat.type.ifBlank { "movie" },
                  catalogId = cat.id.ifBlank { "top" },
                  isBuiltIn = false,
                )
              }
            }
          }
          .flatMap { it.await() }
          .forEach { out.add(it) }
      }
      out.distinctBy { opt ->
        "${opt.addonName.trim().lowercase()}|${opt.catalogId.trim().lowercase()}|${opt.label.trim().lowercase()}"
      }
    }

  suspend fun fetchHomeFeedCatalog(
    row: HomeFeedRowPref,
    addons: List<VodAddonConfig>,
    forceRefresh: Boolean = false,
  ): Result<List<VodCatalogItem>> {
    val manifestUrl = row.addonManifestUrl?.takeIf { it.isNotBlank() }
    val catType = row.catalogType?.takeIf { it.isNotBlank() }
    val catId = row.catalogId?.takeIf { it.isNotBlank() }
    if (manifestUrl != null && catType != null && catId != null) {
      return withContext(Dispatchers.IO) {
        runCatching {
          val raw = fetchVodCatalog(manifestUrl, catType, catId, forceRefresh = forceRefresh).getOrDefault(emptyList())
          normalizeCatalogList(raw, limit = 24, filterPre2000Movies = false)
        }
      }
    }
    return fetchHomeFeedCatalog(row.id, addons, forceRefresh)
  }

  suspend fun searchVodCatalog(
    manifestOrBaseUrl: String,
    type: String,
    query: String,
    catalogId: String = "top",
  ): Result<List<VodCatalogItem>> {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) return Result.success(emptyList())
    val encoded = encodePathSegment(cleanQuery)
    return fetchVodCatalog(
      manifestOrBaseUrl = manifestOrBaseUrl,
      type = type,
      catalogId = catalogId,
      extraSegment = "search=$encoded",
    )
  }

  suspend fun fetchMetaDetail(
    manifestOrBaseUrl: String,
    type: String,
    id: String,
  ): Result<StremioMetaDetail> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanBase = extractBaseUrl(manifestOrBaseUrl)
        val cacheKey = "$cleanBase|$type|$id"
        val now = System.currentTimeMillis()
        val cached = vodMetaCache[cacheKey]
        if (cached != null && now - cached.cachedAtMs < VOD_META_CACHE_TTL_MS) {
          return@runCatching cached.meta
        }
        val endpoint = "$cleanBase/meta/${encodePathSegment(type)}/${encodePathSegment(id)}.json"
        validateHttpUrl(endpoint)
        val body = executeGet(endpoint, refererBase = cleanBase, client = vodStreamClient)
        val response =
          try {
            gson.fromJson(body, StremioMetaResponse::class.java)
          } catch (e: JsonSyntaxException) {
            throw StremioAddonException("Invalid meta JSON format: ${e.localizedMessage}", cause = e)
          }
        val meta = response?.meta ?: throw StremioAddonException("Metadata not found for this title.")
        val normalized =
          meta.copy(
            name = meta.resolvedDisplayName(),
            poster = resolveImageUrl(meta.poster, cleanBase),
            background = resolveImageUrl(meta.background, cleanBase),
            logo = resolveImageUrl(meta.logo, cleanBase),
          )
        vodMetaCache[cacheKey] = CachedVodMeta(normalized, now)
        normalized
      }
    }

  /**
   * Inspects the connected CNC portal manifest and returns ONLY active non-live VOD catalogs.
   */
  suspend fun inspectNonLiveCncCatalogs(manifestUrl: String): Result<Pair<StremioManifest, List<StremioCatalog>>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val normalized = normalizeManifestUrl(manifestUrl)
        validateHttpUrl(normalized)
        val manifest = fetchManifest(normalized).getOrThrow()
        val nonLive = manifest.catalogs.filter { !CncVerseDefaults.isLiveTvCatalog(it) }
        manifest to nonLive
      }
    }

  private data class VodStreamTaskSpec(
    val sourceName: String,
    val manifestOrBaseUrl: String,
    val logoUrl: String?,
  )

  fun buildVodStreamEndpoint(manifestOrBaseUrl: String, type: String, streamId: String): String {
    val cleanBase = extractBaseUrl(manifestOrBaseUrl)
    val (_, queryPart) = splitUrlBaseAndQuery(manifestOrBaseUrl)
    val cleanType = type.trim().lowercase().ifBlank { "movie" }
    val encodedId = encodeStreamPathId(streamId)
    val path = "$cleanBase/stream/${encodePathSegment(cleanType)}/$encodedId.json"
    return if (queryPart != null) "$path?$queryPart" else path
  }

  /**
   * Queries both active non-live CNC portal sources and all enabled Stremio stream addons
   * in parallel, isolating failures per source with a strict 10s timeout and invoking
   * [onPartialResults] incrementally as each addon settles.
   */
  suspend fun fetchVodStreamsIncremental(
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    type: String,
    streamId: String,
    cloudStreamExtensions: List<CloudStreamExtension> = emptyList(),
    title: String = "",
    year: String? = null,
    season: Int? = null,
    episode: Int? = null,
    preferredProviderName: String? = null,
    fetchAllInBackground: Boolean = false,
    alternateStreamIds: List<String> = emptyList(),
    onPartialResults: suspend (List<VodSourceResult>) -> Unit = {},
  ): List<VodSourceResult> = coroutineScope {
    val tasks = mutableListOf<VodStreamTaskSpec>()
    val cleanType = type.trim().lowercase().ifBlank { "movie" }
    val normalizedAltIds =
      alternateStreamIds
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals(streamId.trim(), ignoreCase = true) }
        .distinct()

    // 1. Inspect CNC portal for active non-live VOD sources (short timeout so one slow manifest never stalls 14+ providers)
    val cleanCnc = normalizeManifestUrl(cncManifestUrl)
    if (cleanCnc.startsWith("http://", true) || cleanCnc.startsWith("https://", true)) {
      if (!CncVerseDefaults.isPortalUrlMissingProfile(cleanCnc)) {
        val cncInspect =
          withTimeoutOrNull(CNC_INSPECT_TIMEOUT_MS) {
            inspectNonLiveCncCatalogs(cleanCnc)
          }
        cncInspect?.onSuccess { (manifest, nonLiveCatalogs) ->
          if (nonLiveCatalogs.isNotEmpty() && manifest.supportsStreamResource(cleanType)) {
            val sourceLabel =
              VodStreamParser.stripEmojisAndSymbols(manifest.name).ifBlank { "CNC Portal" } +
                " (${nonLiveCatalogs.size} VOD ${if (nonLiveCatalogs.size == 1) "source" else "sources"})"
            val cncLogo = resolveManifestLogoUrl(manifest, cleanCnc)
            tasks.add(VodStreamTaskSpec(sourceName = sourceLabel, manifestOrBaseUrl = cleanCnc, logoUrl = cncLogo))
          }
        }?.onFailure { err ->
          Log.w(TAG, "CNC portal inspect skipped for $cleanCnc: ${err.message}")
          AddonDiagnosticsStore.record("CNC Portal", err.message ?: "Manifest inspect failed", category = "Stremio")
        }
      }
    }

    // 2. Every enabled Stremio stream addon (skip Cinemeta / non-stream manifests; never skip when idPrefixes is empty/omitted)
    vodAddons
      .filter { it.enabled && it.manifestUrl.isNotBlank() }
      .filterNot { it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true) }
      .forEach { addon ->
        val normalizedUrl = normalizeManifestUrl(addon.manifestUrl)
        val cleanBase = extractBaseUrl(normalizedUrl)
        val cachedManifest = manifestCache[cleanBase]
        if (cachedManifest != null && !cachedManifest.supports("stream", cleanType, streamId)) {
          Log.i(TAG, "Skipping non-capable addon ${addon.name} (type=$cleanType, id=$streamId, resources=${cachedManifest.resources.map { it.name }})")
          return@forEach
        }
        val cleanName =
          VodStreamParser.stripEmojisAndSymbols(addon.name).ifBlank { "Stremio Addon" }
        tasks.add(
          VodStreamTaskSpec(
            sourceName = cleanName,
            manifestOrBaseUrl = normalizedUrl,
            logoUrl = addon.effectiveLogoUrl(),
          )
        )
      }

    val configuredCloudExtensions =
      cloudStreamExtensions.filter { it.installed && it.enabled && it.url.isNotBlank() }
    val unlistedCloudExtensions =
      CloudStreamPluginManager.getInstanceOrNull()
        ?.resolveUnlistedLoadedExtensions(cloudStreamExtensions)
        .orEmpty()
    val activeCloudExtensions =
      (configuredCloudExtensions + unlistedCloudExtensions).distinctBy { it.id }

    val distinctTasks = tasks.distinctBy {
      val (_, q) = splitUrlBaseAndQuery(it.manifestOrBaseUrl)
      val b = extractBaseUrl(it.manifestOrBaseUrl)
      if (q != null) "$b?$q" else b
    }
    if (distinctTasks.isEmpty() && activeCloudExtensions.isEmpty()) {
      return@coroutineScope emptyList()
    }

    val mutex = Mutex()
    val settled = mutableListOf<VodSourceResult>()
    val pluginManager = CloudStreamPluginManager.getInstanceOrNull()
    val cloudClient = if (activeCloudExtensions.isNotEmpty()) CloudStreamClient(vodStreamClient) else null

    fun upsertSettledResultLocked(result: VodSourceResult) {
      val existingIdx =
        settled.indexOfFirst {
          it.sourceName.equals(result.sourceName, ignoreCase = true) && it.isCloudStream == result.isCloudStream
        }
      if (existingIdx >= 0) {
        settled[existingIdx] = result
      } else {
        settled.add(result)
      }
    }

    // Fast path: if a preferred provider/addon is locked (e.g. Up Next / direct episode switch),
    // query ONLY matching provider(s) first and return immediately if playable streams exist.
    val cleanPreferred = preferredProviderName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    fun nameMatchesPreferred(candidate: String): Boolean {
      if (cleanPreferred == null) return false
      val normCand = candidate.trim().lowercase()
      val normPrefBase = cleanPreferred.substringBefore(" (").trim()
      val normCandBase = normCand.substringBefore(" (").trim()
      return normCand == cleanPreferred ||
        normCandBase == normPrefBase ||
        (normPrefBase.length >= 4 && (normCand.contains(normPrefBase) || cleanPreferred.contains(normCandBase)))
    }

    if (cleanPreferred != null) {
      val prefTasks = distinctTasks.filter { nameMatchesPreferred(it.sourceName) }
      val prefCloud = activeCloudExtensions.filter { ext ->
        nameMatchesPreferred(ext.name) ||
          pluginManager?.getLoadedProviderNamesFor(ext.id).orEmpty().any(::nameMatchesPreferred)
      }
      if (prefTasks.isNotEmpty() || prefCloud.isNotEmpty()) {
        val prefStremioDeferreds =
          prefTasks.map { spec ->
            async(Dispatchers.IO) {
              val singleResult =
                withTimeoutOrNull(PREFERRED_PROVIDER_TIMEOUT_MS) {
                  val base = extractBaseUrl(spec.manifestOrBaseUrl)
                  val manifest = manifestCache[base] ?: fetchManifest(spec.manifestOrBaseUrl).getOrNull()
                  if (manifest != null && !manifest.supports("stream", cleanType, streamId)) return@withTimeoutOrNull null
                  val resolvedLogo =
                    spec.logoUrl ?: manifest?.let { resolveManifestLogoUrl(it, spec.manifestOrBaseUrl) }
                  fetchSingleVodSourceStreams(
                    sourceName = spec.sourceName,
                    manifestOrBaseUrl = spec.manifestOrBaseUrl,
                    sourceLogoUrl = resolvedLogo,
                    type = cleanType,
                    streamId = streamId,
                    alternateStreamIds = normalizedAltIds,
                  )
                }
              if (singleResult != null) {
                val snapshot =
                  mutex.withLock {
                    upsertSettledResultLocked(singleResult)
                    settled.toList()
                  }
                onPartialResults(snapshot)
              }
              singleResult
            }
          }
        val prefCloudDeferreds =
          prefCloud.map { ext ->
            async(Dispatchers.IO) {
              val csResults =
                withTimeoutOrNull(PREFERRED_PROVIDER_TIMEOUT_MS + 1_500L) {
                  cloudClient?.fetchProvidersForExtension(
                    extension = ext,
                    type = cleanType,
                    streamId = streamId,
                    stremioAddonClient = this@StremioAddonClient,
                    title = title,
                    year = year,
                    season = season,
                    episode = episode,
                    pluginManager = pluginManager,
                  )
                }.orEmpty()
              val snapshot =
                mutex.withLock {
                  csResults.forEach(::upsertSettledResultLocked)
                  settled.toList()
                }
              onPartialResults(snapshot)
              csResults
            }
          }
        prefStremioDeferreds.mapNotNull { it.await() }
        prefCloudDeferreds.forEach { it.await() }
        val preferredSettled = mutex.withLock { settled.toList() }
        if (!fetchAllInBackground && preferredSettled.any { it.streams.isNotEmpty() }) {
          return@coroutineScope preferredSettled
        }
      }
    }

    val remainingTasks =
      if (cleanPreferred != null) distinctTasks.filterNot { nameMatchesPreferred(it.sourceName) }
      else distinctTasks
    val remainingCloudExtensions =
      if (cleanPreferred != null) {
        activeCloudExtensions.filterNot { ext ->
          nameMatchesPreferred(ext.name) ||
            pluginManager?.getLoadedProviderNamesFor(ext.id).orEmpty().any(::nameMatchesPreferred)
        }
      } else {
        activeCloudExtensions
      }

    // Seed initial loading pills for every active CloudStream plugin / registered MainAPI provider
    // so loaded plugins immediately show in the Sources sheet & filter pills even while scraping.
    if (remainingCloudExtensions.isNotEmpty()) {
      val initialPlaceholders =
        remainingCloudExtensions.flatMap { ext ->
          val providerNames = pluginManager?.getLoadedProviderNamesFor(ext.id).orEmpty()
          if (providerNames.size > 1) {
            providerNames.map { pName ->
              VodSourceResult(
                sourceName = pName,
                streams = emptyList(),
                sourceLogoUrl = ext.iconUrl,
                isCloudStream = true,
                isLoading = true,
              )
            }
          } else {
            listOf(
              VodSourceResult(
                sourceName = ext.name,
                streams = emptyList(),
                sourceLogoUrl = ext.iconUrl,
                isCloudStream = true,
                isLoading = true,
              )
            )
          }
        }
      if (initialPlaceholders.isNotEmpty()) {
        val initialSnapshot =
          mutex.withLock {
            initialPlaceholders.forEach(::upsertSettledResultLocked)
            settled.toList()
          }
        onPartialResults(initialSnapshot)
      }
    }

    val stremioDeferreds =
      remainingTasks.map { spec ->
        async(Dispatchers.IO) {
          val singleResult =
            withTimeoutOrNull(VOD_STREAM_TIMEOUT_MS) {
              val base = extractBaseUrl(spec.manifestOrBaseUrl)
              val manifest =
                manifestCache[base] ?: fetchManifest(spec.manifestOrBaseUrl).getOrNull()
              if (manifest != null && !manifest.supports("stream", cleanType, streamId)) {
                Log.i(TAG, "Addon ${spec.sourceName} does not support 'stream' for ($cleanType, $streamId); skipping.")
                return@withTimeoutOrNull null
              }
              val resolvedLogo =
                spec.logoUrl ?: manifest?.let { resolveManifestLogoUrl(it, spec.manifestOrBaseUrl) }
              fetchSingleVodSourceStreams(
                sourceName = spec.sourceName,
                manifestOrBaseUrl = spec.manifestOrBaseUrl,
                sourceLogoUrl = resolvedLogo,
                type = cleanType,
                streamId = streamId,
                alternateStreamIds = normalizedAltIds,
              )
            }
              ?: run {
                val timeoutMsg = "Timed out after ${VOD_STREAM_TIMEOUT_MS / 1000}s"
                AddonDiagnosticsStore.record(spec.sourceName, timeoutMsg, category = "Stremio")
                VodSourceResult(
                  sourceName = spec.sourceName,
                  streams = emptyList(),
                  error = timeoutMsg,
                  sourceLogoUrl = spec.logoUrl,
                  statusLabel = "Timeout",
                )
              }

          if (singleResult != null) {
            val snapshot =
              mutex.withLock {
                upsertSettledResultLocked(singleResult)
                settled.toList()
              }
            onPartialResults(snapshot)
          }
          singleResult
        }
      }

    val cloudDeferreds =
      remainingCloudExtensions.map { ext ->
        async(Dispatchers.IO) {
          val csResults =
            withTimeoutOrNull(CLOUDSTREAM_STREAM_TIMEOUT_MS) {
              cloudClient?.fetchProvidersForExtension(
                extension = ext,
                type = cleanType,
                streamId = streamId,
                stremioAddonClient = this@StremioAddonClient,
                title = title,
                year = year,
                season = season,
                episode = episode,
                pluginManager = pluginManager,
              )
            } ?: run {
              val timeoutMsg = "Timed out after ${CLOUDSTREAM_STREAM_TIMEOUT_MS / 1000}s"
              AddonDiagnosticsStore.record(ext.name, timeoutMsg, category = "CloudStream")
              listOf(
                VodSourceResult(
                  sourceName = ext.name,
                  streams = emptyList(),
                  error = timeoutMsg,
                  sourceLogoUrl = ext.iconUrl,
                  isCloudStream = true,
                  isLoading = false,
                  statusLabel = "Timeout",
                )
              )
            }
          val snapshot =
            mutex.withLock {
              csResults.forEach(::upsertSettledResultLocked)
              settled.toList()
            }
          onPartialResults(snapshot)
          csResults
        }
      }

    stremioDeferreds.mapNotNull { it.await() }
    cloudDeferreds.forEach { it.await() }
    mutex.withLock { settled.toList() }
  }

  suspend fun fetchVodStreamsAggregated(
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    type: String,
    streamId: String,
    cloudStreamExtensions: List<CloudStreamExtension> = emptyList(),
    title: String = "",
    year: String? = null,
    season: Int? = null,
    episode: Int? = null,
    alternateStreamIds: List<String> = emptyList(),
  ): List<VodSourceResult> =
    fetchVodStreamsIncremental(
      cncManifestUrl = cncManifestUrl,
      vodAddons = vodAddons,
      type = type,
      streamId = streamId,
      cloudStreamExtensions = cloudStreamExtensions,
      title = title,
      year = year,
      season = season,
      episode = episode,
      alternateStreamIds = alternateStreamIds,
    )

  private fun fetchSingleVodSourceStreams(
    sourceName: String,
    manifestOrBaseUrl: String,
    sourceLogoUrl: String?,
    type: String,
    streamId: String,
    alternateStreamIds: List<String> = emptyList(),
  ): VodSourceResult {
    val cleanBase = extractBaseUrl(manifestOrBaseUrl)
    val candidateIds = (listOf(streamId) + alternateStreamIds).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    var lastError: Exception? = null
    var lastHttpCode: Int? = null
    val mergedItems = mutableListOf<VodStreamItem>()
    val seenUrls = HashSet<String>()

    for (candidateId in candidateIds) {
      val endpoint = buildVodStreamEndpoint(manifestOrBaseUrl, type, candidateId)
      val t0 = System.currentTimeMillis()
      try {
        validateHttpUrl(endpoint)
        val body = executeGet(endpoint, refererBase = cleanBase, client = vodStreamClient)
        val items =
          parseVodStreamsJson(
            rawJson = body,
            addonName = sourceName,
            sourceLogoUrl = sourceLogoUrl,
            baseUrlForRelative = cleanBase,
          )
        for (item in items) {
          if (seenUrls.add(item.stream.url.trim())) {
            mergedItems.add(item)
          }
        }
        val dt = (System.currentTimeMillis() - t0).coerceAtLeast(0L)
        if (mergedItems.isNotEmpty()) {
          SourceHealth.recordFetch(sourceName, SourceHealth.Fetch.OK, dt)
          // Got playable results for this ID format (IMDb or TMDB); stop querying fallbacks
          break
        }
      } catch (e: StremioAddonException) {
        lastError = e
        lastHttpCode = e.httpCode
        if (e.httpCode != null && e.httpCode in 400..499) {
          // HTTP 4xx means addon answered and simply lacks this title -> EMPTY (keep alive)
          Log.i(TAG, "Addon $sourceName returned HTTP ${e.httpCode} (treated as EMPTY) for $endpoint")
        } else {
          Log.w(TAG, "Stream fetch failed for $sourceName ($endpoint): ${e.message}", e)
        }
      } catch (e: Exception) {
        lastError = e
        Log.w(TAG, "Stream fetch failed for $sourceName ($endpoint): ${e.message}", e)
      }
    }

    if (mergedItems.isNotEmpty()) {
      return VodSourceResult(
        sourceName = sourceName,
        streams = mergedItems,
        sourceLogoUrl = sourceLogoUrl,
        statusLabel = "Loaded (${mergedItems.size})",
      )
    }

    val is4xxOnly = lastHttpCode != null && lastHttpCode in 400..499
    if (is4xxOnly) {
      SourceHealth.recordFetch(sourceName, SourceHealth.Fetch.EMPTY, 0L)
      return VodSourceResult(
        sourceName = sourceName,
        streams = emptyList(),
        error = "No streams for this title (HTTP $lastHttpCode)",
        sourceLogoUrl = sourceLogoUrl,
        httpCode = lastHttpCode,
        statusLabel = "Empty",
      )
    }

    if (lastError != null) {
      SourceHealth.recordFetch(sourceName, SourceHealth.Fetch.ERROR, 0L)
      val msg = lastError.localizedMessage?.take(120) ?: "Unavailable"
      val status =
        when {
          lastHttpCode != null -> "HTTP $lastHttpCode"
          msg.contains("timed out", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) -> "Timeout"
          else -> "Failed"
        }
      AddonDiagnosticsStore.record(sourceName, msg, category = "Stremio")
      return VodSourceResult(
        sourceName = sourceName,
        streams = emptyList(),
        error = msg,
        sourceLogoUrl = sourceLogoUrl,
        httpCode = lastHttpCode,
        statusLabel = status,
      )
    }

    SourceHealth.recordFetch(sourceName, SourceHealth.Fetch.EMPTY, 0L)
    AddonDiagnosticsStore.record(sourceName, "No playable streams returned", category = "Stremio")
    return VodSourceResult(
      sourceName = sourceName,
      streams = emptyList(),
      error = "No playable streams returned",
      sourceLogoUrl = sourceLogoUrl,
      statusLabel = "Empty",
    )
  }

  /**
   * Fetches full cast members with portrait URLs and character roles using public zero-key
   * metadata sources (TVMaze for series, Wikidata SPARQL + Wikipedia PageImages for movies/fallback).
   * Preserves Cinemeta billing order first and appends any extra discovered cast members without truncation.
   */
  suspend fun fetchFullCast(
    imdbOrMetaId: String,
    type: String,
    existingNames: List<String>,
  ): List<VodCastMember> =
    withContext(Dispatchers.IO) {
      val cleanId = imdbOrMetaId.trim().substringBefore(':')
      val cacheKey = "${type.lowercase()}|$cleanId|${existingNames.size}"
      vodCastCache[cacheKey]?.let { return@withContext it }

      val discovered = LinkedHashMap<String, VodCastMember>()

      fun addMember(name: String, role: String?, photoUrl: String?) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        val key = trimmedName.lowercase()
        val prev = discovered[key]
        discovered[key] =
          if (prev == null) {
            VodCastMember(
              name = trimmedName,
              role = role?.trim()?.takeIf { it.isNotBlank() },
              photoUrl = photoUrl?.trim()?.takeIf { it.isNotBlank() },
            )
          } else {
            prev.copy(
              role = prev.role ?: role?.trim()?.takeIf { it.isNotBlank() },
              photoUrl = prev.photoUrl ?: photoUrl?.trim()?.takeIf { it.isNotBlank() },
            )
          }
      }

      val isImdbId = cleanId.startsWith("tt", ignoreCase = true)

      // 1. TVMaze (full cast + character roles + fast CDN photos for series)
      if (isImdbId && type.equals("series", ignoreCase = true)) {
        runCatching {
          val lookupUrl = "https://api.tvmaze.com/lookup/shows?imdb=${encodePathSegment(cleanId)}"
          val lookupBody = executePublicJsonGet(lookupUrl)
          val showId =
            runCatching {
              JsonParser.parseString(lookupBody).asJsonObject.get("id")?.asLong
            }.getOrNull()
          if (showId != null && showId > 0L) {
            val castBody = executePublicJsonGet("https://api.tvmaze.com/shows/$showId/cast")
            val castArray = JsonParser.parseString(castBody).asJsonArray
            castArray.forEach { elem ->
              val obj = elem.asJsonObject
              val person = obj.getAsJsonObject("person")
              val character = obj.getAsJsonObject("character")
              val actorName = person?.get("name")?.asString.orEmpty()
              val roleName = character?.get("name")?.asString
              val imgObj = person?.getAsJsonObject("image")
              val photo =
                imgObj?.get("medium")?.asString?.takeIf { it.isNotBlank() }
                  ?: imgObj?.get("original")?.asString?.takeIf { it.isNotBlank() }
              addMember(actorName, roleName, photo)
            }
          }
        }
      }

      // 2. Wikidata SPARQL fallback/enrichment (movies + series not indexed on TVMaze)
      if (isImdbId && discovered.isEmpty()) {
        runCatching {
          val safeImdb = cleanId.replace("\"", "")
          val sparql =
            """
            SELECT ?actorLabel ?characterLabel ?image WHERE {
              ?work wdt:P345 "$safeImdb" .
              ?work p:P161 ?stmt .
              ?stmt ps:P161 ?actor .
              OPTIONAL { ?stmt pq:P453 ?character . }
              OPTIONAL { ?actor wdt:P18 ?image . }
              SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
            } LIMIT 50
            """.trimIndent()
          val endpoint =
            "https://query.wikidata.org/sparql?format=json&query=" +
              URLEncoder.encode(sparql, Charsets.UTF_8.name())
          val body = executePublicJsonGet(endpoint)
          val bindings =
            JsonParser.parseString(body)
              .asJsonObject
              .getAsJsonObject("results")
              ?.getAsJsonArray("bindings")
          bindings?.forEach { entry ->
            val row = entry.asJsonObject
            val actorName = row.getAsJsonObject("actorLabel")?.get("value")?.asString.orEmpty()
            if (actorName.isNotBlank() && !actorName.matches(Regex("^Q\\d+$"))) {
              val rawChar = row.getAsJsonObject("characterLabel")?.get("value")?.asString
              val charName =
                rawChar?.takeIf { it.isNotBlank() && !it.matches(Regex("^Q\\d+$")) }
              val rawImage = row.getAsJsonObject("image")?.get("value")?.asString
              val photo = normalizeWikimediaImageUrl(rawImage)
              addMember(actorName, charName, photo)
            }
          }
        }
      }

      // 3. Build ordered list: Cinemeta lead cast first, followed by all remaining discovered cast
      val ordered = LinkedHashMap<String, VodCastMember>()
      existingNames
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .forEach { name ->
          val key = name.lowercase()
          val match = discovered[key]
          ordered[key] = match?.copy(name = name) ?: VodCastMember(name = name)
        }
      discovered.forEach { (key, member) ->
        if (!ordered.containsKey(key)) {
          ordered[key] = member
        }
      }

      // 4. Wikipedia PageImages portrait lookup for any actor still lacking a headshot
      val missingPhotoNames =
        ordered.values
          .filter { it.photoUrl.isNullOrBlank() }
          .map { it.name }
          .take(40)
      if (missingPhotoNames.isNotEmpty()) {
        val wikiPhotos = fetchWikipediaActorPhotos(missingPhotoNames)
        wikiPhotos.forEach { (key, photoUrl) ->
          val existing = ordered[key]
          if (existing != null && existing.photoUrl.isNullOrBlank()) {
            ordered[key] = existing.copy(photoUrl = photoUrl)
          }
        }
      }

      val finalList = ordered.values.toList()
      if (finalList.isNotEmpty()) {
        vodCastCache[cacheKey] = finalList
      }
      finalList
    }

  private fun executePublicJsonGet(url: String): String {
    val req =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "VistaTV/1.0 (Android; metadata-enrichment)")
        .build()
    vodStreamClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw StremioAddonException("HTTP ${resp.code}", httpCode = resp.code)
      }
      return resp.body?.string().orEmpty()
    }
  }

  private fun normalizeWikimediaImageUrl(rawUrl: String?): String? {
    val clean = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val https =
      when {
        clean.startsWith("http://", ignoreCase = true) -> "https://" + clean.substring(7)
        clean.startsWith("https://", ignoreCase = true) -> clean
        else -> return null
      }
    return if (https.contains("Special:FilePath/", ignoreCase = true) && !https.contains("width=")) {
      val sep = if (https.contains('?')) '&' else '?'
      "${https}${sep}width=240"
    } else {
      https
    }
  }

  private fun fetchWikipediaActorPhotos(names: List<String>): Map<String, String> {
    val photos = HashMap<String, String>()
    names.chunked(15).forEach { batch ->
      runCatching {
        val titlesParam = batch.joinToString("|")
        val url =
          "https://en.wikipedia.org/w/api.php?action=query&titles=" +
            URLEncoder.encode(titlesParam, Charsets.UTF_8.name()) +
            "&prop=pageimages&piprop=thumbnail&pithumbsize=240&format=json&redirects=1"
        val body = executePublicJsonGet(url)
        val query = JsonParser.parseString(body).asJsonObject.getAsJsonObject("query") ?: return@runCatching

        val normalizedMap = HashMap<String, String>()
        query.getAsJsonArray("normalized")?.forEach { item ->
          val o = item.asJsonObject
          val from = o.get("from")?.asString
          val to = o.get("to")?.asString
          if (!from.isNullOrBlank() && !to.isNullOrBlank()) {
            normalizedMap[to] = from
          }
        }
        val redirectMap = HashMap<String, String>()
        query.getAsJsonArray("redirects")?.forEach { item ->
          val o = item.asJsonObject
          val from = o.get("from")?.asString
          val to = o.get("to")?.asString
          if (!from.isNullOrBlank() && !to.isNullOrBlank()) {
            redirectMap[to] = normalizedMap[from] ?: from
          }
        }

        val pages = query.getAsJsonObject("pages") ?: return@runCatching
        pages.entrySet().forEach { (_, pageElement) ->
          val page = pageElement.asJsonObject
          val title = page.get("title")?.asString ?: return@forEach
          val thumb = page.getAsJsonObject("thumbnail")?.get("source")?.asString ?: return@forEach
          val originalName = redirectMap[title] ?: normalizedMap[title] ?: title
          photos[title.lowercase()] = thumb
          photos[originalName.lowercase()] = thumb
        }
      }
    }
    return photos
  }

  /**
   * Fallback cast person details (bio/photo from Wikipedia + filmography from Cinemeta search)
   * when no TMDB API key is configured.
   */
  suspend fun fetchFallbackCastPersonDetail(
    member: VodCastMember,
    addons: List<VodAddonConfig>,
  ): VodCastPersonDetail = coroutineScope {
    val metaUrl = resolveMetaBase(addons)
    val wikiDef =
      async(Dispatchers.IO) {
        val slug = member.name.trim().replace(' ', '_')
        val encoded = URLEncoder.encode(slug, "UTF-8").replace("+", "%20")
        val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
        val body = runCatching { executePublicJsonGet(url) }.getOrNull() ?: return@async (null to null)
        runCatching {
          val obj = JsonParser.parseString(body).asJsonObject
          val extract = obj.get("extract")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() }
          val thumb = obj.getAsJsonObject("thumbnail")?.get("source")?.takeIf { !it.isJsonNull }?.asString
          extract to thumb
        }.getOrDefault(null to null)
      }
    val movieDef = async { searchVodCatalog(metaUrl, "movie", member.name).getOrDefault(emptyList()) }
    val seriesDef = async { searchVodCatalog(metaUrl, "series", member.name).getOrDefault(emptyList()) }

    val (wikiBio, wikiThumb) = wikiDef.await()
    val mergedCredits =
      (movieDef.await() + seriesDef.await())
        .distinctBy { "${it.type}_${it.id}" }
        .sortedByDescending { it.year?.take(4)?.toIntOrNull() ?: 0 }

    VodCastPersonDetail(
      name = member.name,
      role = member.role,
      photoUrl = member.photoUrl ?: wikiThumb,
      biography = wikiBio,
      credits = mergedCredits,
    )
  }

  fun resolveManifestLogoUrl(manifest: StremioManifest, manifestOrBaseUrl: String): String? {
    val cleanBase = extractBaseUrl(manifestOrBaseUrl)
    val rawLogo = manifest.logo?.takeIf { it.isNotBlank() } ?: manifest.icon?.takeIf { it.isNotBlank() }
    val resolved = resolveImageUrl(rawLogo, cleanBase)
    if (resolved != null) return resolved
    val hay = "${manifest.id} ${manifest.name} $cleanBase".lowercase()
    return when {
      hay.contains("cinemeta") -> "https://www.stremio.com/website/cinemeta-logo.png"
      hay.contains("tmdb") -> "https://www.themoviedb.org/assets/2/v4/logos/v2/blue_square_2-d537fb228cf3ded904ef09b136fe3fec72548ebc1fea3fbbd1ad9e36364db38b.svg"
      hay.contains("opensubtitles") -> "https://www.opensubtitles.org/favicon.ico"
      cleanBase.startsWith("http://", true) || cleanBase.startsWith("https://", true) -> {
        runCatching {
          val uri = URI(cleanBase)
          val port = if (uri.port != -1) ":${uri.port}" else ""
          "${uri.scheme}://${uri.host}$port/favicon.ico"
        }.getOrNull()
      }
      else -> null
    }
  }

  private fun resolveMetaBase(addons: List<VodAddonConfig>): String {
    val enabledCinemeta =
      addons.firstOrNull {
        it.enabled && it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true)
      }
    return enabledCinemeta?.manifestUrl ?: CinemetaDefaults.DEFAULT_MANIFEST_URL
  }

  private fun normalizeCatalogList(
    items: List<VodCatalogItem>,
    limit: Int = 20,
    filterPre2000Movies: Boolean = false,
  ): List<VodCatalogItem> {
    val cleaned =
      items
        .filter { it.id.isNotBlank() && it.name.isNotBlank() && (!it.poster.isNullOrBlank() || !it.background.isNullOrBlank()) }
        .distinctBy { "${it.type}_${it.id}" }
    val yearScoped =
      if (filterPre2000Movies) filterDiscoveryItemsByYear(cleaned)
      else cleaned
    return yearScoped.take(limit)
  }

  private suspend fun searchMergedQueries(
    metaUrl: String,
    queries: List<Pair<String, String>>,
    limit: Int = 20,
    filterPre2000Movies: Boolean = false,
  ): List<VodCatalogItem> = coroutineScope {
    val lists =
      queries.map { (type, q) ->
        async {
          searchVodCatalog(metaUrl, type, q).getOrDefault(emptyList())
        }
      }.map { it.await() }
    val seen = HashSet<String>()
    val merged = ArrayList<VodCatalogItem>(limit)
    val maxLen = lists.maxOfOrNull { it.size } ?: 0
    for (idx in 0 until maxLen) {
      for (list in lists) {
        val item = list.getOrNull(idx) ?: continue
        val key = "${item.type}_${item.id}"
        val passesYear =
          !filterPre2000Movies ||
            !item.type.equals("movie", ignoreCase = true) ||
            (extractReleaseYear(item.year)?.let { it >= 2000 } ?: true)
        if (passesYear && seen.add(key) && (!item.poster.isNullOrBlank() || !item.background.isNullOrBlank())) {
          merged.add(item)
          if (merged.size >= limit) return@coroutineScope merged
        }
      }
    }
    merged
  }

  private fun fetchTvMazeScheduleCatalog(limit: Int = 20): List<VodCatalogItem> {
    val cacheKey = "tvmaze_schedule_today"
    val now = System.currentTimeMillis()
    vodCatalogCache[cacheKey]?.let { cached ->
      if (now - cached.cachedAtMs < VOD_CATALOG_CACHE_TTL_MS) return cached.items.take(limit)
    }
    val body = runCatching { executePublicJsonGet("https://api.tvmaze.com/schedule") }.getOrNull()
      ?: return emptyList()
    val arr = runCatching { JsonParser.parseString(body).asJsonArray }.getOrNull() ?: return emptyList()
    val items = ArrayList<VodCatalogItem>(limit)
    val seen = HashSet<String>()
    for (el in arr) {
      val obj = el.asJsonObject
      val show = obj.getAsJsonObject("show") ?: continue
      val externals = show.getAsJsonObject("externals")
      val imdbId = externals?.get("imdb")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.startsWith("tt") }
        ?: continue
      if (!seen.add(imdbId)) continue
      val name = show.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
      if (name.isBlank()) continue
      val img = show.getAsJsonObject("image")
      val poster =
        img?.get("medium")?.takeIf { !it.isJsonNull }?.asString
          ?: "https://images.metahub.space/poster/medium/$imdbId/img"
      val bg =
        img?.get("original")?.takeIf { !it.isJsonNull }?.asString
          ?: "https://images.metahub.space/background/medium/$imdbId/img"
      val rating =
        show.getAsJsonObject("rating")?.get("average")?.takeIf { !it.isJsonNull }?.asString
      val year =
        show.get("premiered")?.takeIf { !it.isJsonNull }?.asString?.take(4)
      val genres =
        show.getAsJsonArray("genres")?.mapNotNull { g -> g.takeIf { !g.isJsonNull }?.asString }.orEmpty()
      items.add(
        VodCatalogItem(
          id = imdbId,
          type = "series",
          name = name,
          poster = poster,
          background = bg,
          logo = "https://images.metahub.space/logo/medium/$imdbId/img",
          year = year,
          rating = rating,
          genres = genres,
        )
      )
      if (items.size >= limit) break
    }
    if (items.isNotEmpty()) {
      vodCatalogCache[cacheKey] = CachedVodCatalog(items, now)
    }
    return items
  }

  private fun fetchTvMazeSearchSeries(query: String, limit: Int = 20): List<VodCatalogItem> {
    val cacheKey = "tvmaze_search_${query.lowercase()}"
    val now = System.currentTimeMillis()
    vodCatalogCache[cacheKey]?.let { cached ->
      if (now - cached.cachedAtMs < VOD_CATALOG_CACHE_TTL_MS) return cached.items.take(limit)
    }
    val url = "https://api.tvmaze.com/search/shows?q=${encodePathSegment(query)}"
    val body = runCatching { executePublicJsonGet(url) }.getOrNull() ?: return emptyList()
    val arr = runCatching { JsonParser.parseString(body).asJsonArray }.getOrNull() ?: return emptyList()
    val items = ArrayList<VodCatalogItem>(limit)
    val seen = HashSet<String>()
    for (el in arr) {
      val show = el.asJsonObject.getAsJsonObject("show") ?: continue
      val externals = show.getAsJsonObject("externals")
      val imdbId = externals?.get("imdb")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.startsWith("tt") }
        ?: continue
      if (!seen.add(imdbId)) continue
      val name = show.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
      if (name.isBlank()) continue
      val img = show.getAsJsonObject("image")
      val poster =
        img?.get("medium")?.takeIf { !it.isJsonNull }?.asString
          ?: "https://images.metahub.space/poster/medium/$imdbId/img"
      val bg =
        img?.get("original")?.takeIf { !it.isJsonNull }?.asString
          ?: "https://images.metahub.space/background/medium/$imdbId/img"
      val rating =
        show.getAsJsonObject("rating")?.get("average")?.takeIf { !it.isJsonNull }?.asString
      val year =
        show.get("premiered")?.takeIf { !it.isJsonNull }?.asString?.take(4)
      items.add(
        VodCatalogItem(
          id = imdbId,
          type = "series",
          name = name,
          poster = poster,
          background = bg,
          logo = "https://images.metahub.space/logo/medium/$imdbId/img",
          year = year,
          rating = rating,
        )
      )
      if (items.size >= limit) break
    }
    if (items.isNotEmpty()) {
      vodCatalogCache[cacheKey] = CachedVodCatalog(items, now)
    }
    return items
  }

  suspend fun fetchHomeFeedCatalog(
    rowId: String,
    addons: List<VodAddonConfig>,
    forceRefresh: Boolean = false,
  ): Result<List<VodCatalogItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cacheKey = "home_row_$rowId"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
          vodCatalogCache[cacheKey]?.let { cached ->
            if (now - cached.cachedAtMs < VOD_CATALOG_CACHE_TTL_MS) {
              return@runCatching cached.items
            }
          }
        }
        val metaUrl = resolveMetaBase(addons)
        val items: List<VodCatalogItem> =
          when (rowId) {
            HomeFeedCatalogs.ROW_TOP_10_WEEK -> coroutineScope {
              val mDef = async { fetchVodCatalog(metaUrl, "movie", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()) }
              val sDef = async { fetchVodCatalog(metaUrl, "series", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()) }
              val m = filterDiscoveryItemsByYear(mDef.await()).take(6)
              val s = sDef.await().take(4)
              val mixed = ArrayList<VodCatalogItem>(10)
              for (i in 0 until maxOf(m.size, s.size)) {
                m.getOrNull(i)?.let { mixed.add(it) }
                s.getOrNull(i)?.let { mixed.add(it) }
              }
              normalizeCatalogList(mixed, 10, filterPre2000Movies = true)
            }
            HomeFeedCatalogs.ROW_IN_THEATERS ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_BOLLYWOOD_HITS ->
              searchMergedQueries(
                metaUrl,
                listOf("movie" to "Bollywood", "movie" to "Hindi", "movie" to "Mumbai"),
                20,
                filterPre2000Movies = true,
              )
            HomeFeedCatalogs.ROW_NEW_ON_DIGITAL -> coroutineScope {
              val mDef = async { fetchVodCatalog(metaUrl, "movie", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()) }
              val sDef = async { fetchVodCatalog(metaUrl, "series", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()) }
              normalizeCatalogList(filterDiscoveryItemsByYear(mDef.await()).drop(8).take(12) + sDef.await().take(12), 20, filterPre2000Movies = true)
            }
            HomeFeedCatalogs.ROW_SOUTH_INDIAN_MOVIES ->
              searchMergedQueries(
                metaUrl,
                listOf("movie" to "Telugu", "movie" to "Tamil", "movie" to "Malayalam", "movie" to "Kannada"),
                20,
                filterPre2000Movies = true,
              )
            HomeFeedCatalogs.ROW_COMING_SOON ->
              normalizeCatalogList(
                fetchVodCatalog(metaUrl, "movie", "year", extraSegment = "skip=20", forceRefresh = forceRefresh)
                  .getOrDefault(emptyList())
                  .ifEmpty {
                    fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Adventure", forceRefresh = forceRefresh)
                      .getOrDefault(emptyList())
                  },
                20,
                filterPre2000Movies = true,
              )
            HomeFeedCatalogs.ROW_NEW_EPISODES_TODAY -> {
              val scheduled = fetchTvMazeScheduleCatalog(20)
              if (scheduled.isNotEmpty()) scheduled
              else normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            }
            HomeFeedCatalogs.ROW_KOREAN_DRAMAS -> {
              val fromCinemeta =
                searchMergedQueries(metaUrl, listOf("series" to "Korean", "series" to "Seoul", "movie" to "Korean"), 20, filterPre2000Movies = true)
              if (fromCinemeta.size >= 8) fromCinemeta
              else normalizeCatalogList(fromCinemeta + fetchTvMazeSearchSeries("Korean", 20), 20, filterPre2000Movies = true)
            }
            HomeFeedCatalogs.ROW_POPULAR_SERIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_ANIME_HITS -> {
              val searched = searchMergedQueries(metaUrl, listOf("series" to "anime", "movie" to "anime"), 20, filterPre2000Movies = true)
              searched.ifEmpty {
                normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Animation", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
              }
            }
            HomeFeedCatalogs.ROW_TELUGU_CINEMA ->
              searchMergedQueries(metaUrl, listOf("movie" to "Telugu", "series" to "Telugu"), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_TAMIL_CINEMA ->
              searchMergedQueries(metaUrl, listOf("movie" to "Tamil", "series" to "Tamil"), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_ACTION_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Action", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_MALAYALAM_CINEMA ->
              searchMergedQueries(metaUrl, listOf("movie" to "Malayalam", "series" to "Malayalam"), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_KANNADA_CINEMA ->
              searchMergedQueries(metaUrl, listOf("movie" to "Kannada", "series" to "Kannada"), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_COMEDY_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Comedy", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_THRILLERS ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Thriller", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_POPULAR_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_SCIFI_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Sci-Fi", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_HORROR_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Horror", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_ROMANCE_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Romance", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_CRIME_SERIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Crime", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_DRAMA_SERIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Drama", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_FANTASY_ADVENTURE ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Adventure", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            HomeFeedCatalogs.ROW_SPORTS_ACTION ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Sport", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
                .ifEmpty { searchMergedQueries(metaUrl, listOf("movie" to "racing", "movie" to "boxing"), 20, filterPre2000Movies = true) }
            HomeFeedCatalogs.ROW_TOP_RATED_MOVIES ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "imdbRating", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
            else ->
              normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20, filterPre2000Movies = true)
          }
        if (items.isNotEmpty()) {
          vodCatalogCache[cacheKey] = CachedVodCatalog(items, now)
        }
        items
      }
    }

  suspend fun fetchCategorizedWatchRows(
    categoryKey: String,
    addons: List<VodAddonConfig>,
    forceRefresh: Boolean = false,
  ): Result<List<Pair<String, List<VodCatalogItem>>>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val metaUrl = resolveMetaBase(addons)
        val specs: List<Pair<String, suspend () -> List<VodCatalogItem>>> =
          when (categoryKey.uppercase()) {
            "MOVIES" -> listOf(
              "Popular Movies" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Top Rated Movies" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "imdbRating", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "In Theaters & Recent" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Bollywood Hits" to { searchMergedQueries(metaUrl, listOf("movie" to "Bollywood", "movie" to "Hindi"), 20) },
              "South Indian Cinema" to { searchMergedQueries(metaUrl, listOf("movie" to "Telugu", "movie" to "Tamil", "movie" to "Malayalam", "movie" to "Kannada"), 20) },
              "Action & Adventure" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Action", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Comedy Movies" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Comedy", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Thrillers & Mystery" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Thriller", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Sci-Fi & Fantasy" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Sci-Fi", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Horror Movies" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Horror", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
            )
            "SERIES" -> listOf(
              "Popular Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "New Episodes Today" to {
                val scheduled = fetchTvMazeScheduleCatalog(20)
                scheduled.ifEmpty { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "year", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) }
              },
              "Top Rated Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "imdbRating", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Korean Dramas" to {
                val c = searchMergedQueries(metaUrl, listOf("series" to "Korean", "series" to "Seoul"), 20)
                if (c.size >= 6) c else normalizeCatalogList(c + fetchTvMazeSearchSeries("Korean", 20), 20)
              },
              "Crime & Thrillers" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Crime", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Action & Sci-Fi Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Sci-Fi", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Comedy Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Comedy", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Drama Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Drama", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
            )
            "ANIME" -> listOf(
              "Popular Anime" to { searchMergedQueries(metaUrl, listOf("series" to "anime"), 20).ifEmpty { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Animation", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) } },
              "Anime Movies" to { searchMergedQueries(metaUrl, listOf("movie" to "anime", "movie" to "Studio Ghibli"), 20) },
              "Animated Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Animation", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Top Rated Animation" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "imdbRating", extraSegment = "genre=Animation", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
            )
            else -> listOf(
              "Family Favorites" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Family", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Animated Movies" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Animation", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Kids Series" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "series", "top", extraSegment = "genre=Family", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
              "Comedy & Adventure" to { normalizeCatalogList(fetchVodCatalog(metaUrl, "movie", "top", extraSegment = "genre=Adventure", forceRefresh = forceRefresh).getOrDefault(emptyList()), 20) },
            )
          }
        coroutineScope {
          specs.map { (title, fetcher) ->
            async {
              title to runCatching { fetcher() }.getOrDefault(emptyList())
            }
          }.map { it.await() }.filter { it.second.isNotEmpty() }
        }
      }
    }
}
