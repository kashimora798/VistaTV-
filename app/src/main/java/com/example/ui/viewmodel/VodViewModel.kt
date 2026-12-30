package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cs.CsHost
import com.example.cs.CsQuery
import com.example.cs.CsResolver
import com.example.data.addon.CinemetaDefaults
import com.example.data.local.HomeFeedDiskCache
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.CloudStreamPluginManager
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.SeriesStreamPreference
import com.example.data.addon.Cs3CatalogSection
import com.example.data.addon.DiscoverFilterState
import com.example.data.addon.DiscoverSortOption
import com.example.data.addon.ExpandedMetadataFallbackService
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioMetaDetail
import com.example.data.addon.StremioVideo
import com.example.data.addon.TmdbEntityKind
import com.example.data.addon.TmdbMetadataService
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodCastPersonDetail
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamParser
import com.example.data.addon.WatchAddonCatalogOption
import com.example.data.addon.CncVerseDefaults
import com.example.data.addon.VodStreamItem
import com.example.data.addon.isCloudStreamItem
import com.example.data.stream.RankOpts
import com.example.data.stream.SearchSnap
import com.example.data.stream.SourceFetchStatus
import com.example.data.stream.Stream
import com.example.data.stream.StreamCoordinator
import com.example.data.stream.StreamSourceSpec
import com.lagradost.cloudstream3.CloudStreamApp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class WatchCategory(val label: String) {
  MOVIES("Movies"),
  SERIES("Series"),
  ANIME("Anime"),
  KIDS("Kids"),
}

enum class SearchFilterTab(val label: String) {
  ALL("All"),
  MOVIES("Movies"),
  SERIES("Series"),
  LIVE_TV("Live TV"),
}

data class VodDetailState(
  val item: VodCatalogItem,
  val meta: StremioMetaDetail? = null,
  val isLoadingMeta: Boolean = true,
  val metaError: String? = null,
  val selectedSeason: Int = 1,
  val selectedEpisode: StremioVideo? = null,
  val isLoadingStreams: Boolean = false,
  val sourceResults: List<VodSourceResult> = emptyList(),
  val activeStreamTargetId: String? = null,
  val castMembers: List<VodCastMember> = emptyList(),
  val isLoadingCast: Boolean = false,
  val autoOpenSources: Boolean = false,
)

data class VodCastDetailState(
  val member: VodCastMember,
  val detail: VodCastPersonDetail? = null,
  val isLoading: Boolean = true,
  val error: String? = null,
  val visibleCreditsCount: Int = 20,
)

data class TmdbEntityBrowserState(
  val entity: TmdbProductionEntity,
  val items: List<VodCatalogItem> = emptyList(),
  val isLoading: Boolean = true,
  val error: String? = null,
)

data class CloudStreamCatalogBrowserState(
  val extension: CloudStreamExtension,
  val sections: List<Cs3CatalogSection> = emptyList(),
  val isLoading: Boolean = true,
  val error: String? = null,
)

data class CloudStreamHomeRow(
  val key: String,
  val extensionId: String,
  val extensionName: String,
  val sectionTitle: String,
  val items: List<VodCatalogItem>,
)

data class VodUiState(
  val trendingMovies: List<VodCatalogItem> = emptyList(),
  val trendingSeries: List<VodCatalogItem> = emptyList(),
  val homeFeedCatalogs: Map<String, List<VodCatalogItem>> = emptyMap(),
  val cloudStreamHomeRows: List<CloudStreamHomeRow> = emptyList(),
  val loadingHomeRowIds: Set<String> = emptySet(),
  val isLoadingHome: Boolean = false,
  val homeError: String? = null,
  val selectedWatchCategory: WatchCategory = WatchCategory.MOVIES,
  val watchCatalogs: Map<WatchCategory, List<VodCatalogItem>> = emptyMap(),
  val watchCategorizedRows: Map<WatchCategory, List<Pair<String, List<VodCatalogItem>>>> = emptyMap(),
  val discoverFilters: DiscoverFilterState = DiscoverFilterState(),
  val discoverFilteredItems: List<VodCatalogItem> = emptyList(),
  val isLoadingDiscoverFilter: Boolean = false,
  val isLoadingWatch: Boolean = false,
  val watchError: String? = null,
  val watchAddonCatalogs: List<WatchAddonCatalogOption> = emptyList(),
  val selectedWatchAddonCatalogId: String = "tmdb_core",
  val watchAddonCatalogItems: List<VodCatalogItem> = emptyList(),
  val isLoadingWatchAddonCatalog: Boolean = false,
  val searchFilter: SearchFilterTab = SearchFilterTab.ALL,
  val movieSearchResults: List<VodCatalogItem> = emptyList(),
  val seriesSearchResults: List<VodCatalogItem> = emptyList(),
  val actorSearchResults: List<VodCastMember> = emptyList(),
  val companySearchResults: List<TmdbProductionEntity> = emptyList(),
  val platformSearchResults: List<TmdbProductionEntity> = emptyList(),
  val isSearchingVod: Boolean = false,
  val searchError: String? = null,
  val lastSearchedVodQuery: String = "",
  val detail: VodDetailState? = null,
  val activePlaybackDetail: VodDetailState? = null,
  val castDetail: VodCastDetailState? = null,
  val entityBrowser: TmdbEntityBrowserState? = null,
  val cloudStreamCatalogBrowser: CloudStreamCatalogBrowserState? = null,
  val upNextPreparedEpisodeId: String? = null,
  val upNextSourceResults: List<VodSourceResult> = emptyList(),
  val upNextSourcesLoading: Boolean = false,
  val upNextSourcesChecked: Boolean = false,
)

class VodViewModel : ViewModel() {

  private val client = StremioAddonClient()
  private val tmdbService = TmdbMetadataService()
  @Volatile private var fallbackMetadataService: ExpandedMetadataFallbackService = ExpandedMetadataFallbackService()
  private val _state = MutableStateFlow(VodUiState())
  val state: StateFlow<VodUiState> = _state.asStateFlow()

  private var activeTmdbApiKey: String = ""
  private var activeFanartApiKey: String = ""
  private var activeOmdbApiKey: String = ""
  private var activeStreamFormatGlobal: StreamFormatConfig = StreamFormatConfig()

  fun attachMetadataCacheDir(filesDir: File) {
    fallbackMetadataService = ExpandedMetadataFallbackService(File(filesDir, "meta_enrichment_cache.json"))
  }

  fun setFallbackApiKeys(fanartApiKey: String, omdbApiKey: String) {
    activeFanartApiKey = fanartApiKey.trim()
    activeOmdbApiKey = omdbApiKey.trim()
  }
  private var activePerAddonStreamFormats: Map<String, StreamFormatConfig> = emptyMap()
  private var activeCloudStreamExtensions: List<CloudStreamExtension> = emptyList()
  @Volatile private var activePreferredStreamQuality: Int = 0
  private val rawSourceResultsCache = HashMap<String, List<VodSourceResult>>()

  fun setPreferredStreamQuality(quality: Int) {
    activePreferredStreamQuality = quality
  }

  // Un-enriched Cinemeta / Metahub snapshots so Clear reverts cleanly & immediately without failing offline
  private var rawTrendingMovies: List<VodCatalogItem> = emptyList()
  private var rawTrendingSeries: List<VodCatalogItem> = emptyList()
  private var rawHomeFeedCatalogs: Map<String, List<VodCatalogItem>> = emptyMap()
  private var rawWatchCategorizedRows: Map<WatchCategory, List<Pair<String, List<VodCatalogItem>>>> = emptyMap()
  private var rawWatchCatalogs: Map<WatchCategory, List<VodCatalogItem>> = emptyMap()
  private var rawMovieSearchResults: List<VodCatalogItem> = emptyList()
  private var rawSeriesSearchResults: List<VodCatalogItem> = emptyList()
  private val rawMetaByKey = HashMap<String, StremioMetaDetail>()

  private var homeLoadedOnce = false
  private var homeCacheHydrated = false
  private var homeCacheRefreshDone = false
  private var appCacheContext: Context? = null
  private var saveHomeCacheJob: Job? = null
  private var watchCategoryManuallySelected = false
  private var homeFeedJob: Job? = null
  private var watchJob: Job? = null
  private var discoverFilterJob: Job? = null
  private var searchJob: Job? = null
  private var detailMetaJob: Job? = null
  private var detailStreamJob: Job? = null
  private var activeSearchCacheKey: String? = null
  private var detailCastJob: Job? = null
  private var castMemberJob: Job? = null
  private var entityBrowserJob: Job? = null
  private var cloudStreamCatalogJob: Job? = null
  private var cloudStreamHomeRowsJob: Job? = null
  private val cloudStreamHomeRowCache = HashMap<String, List<VodCatalogItem>>()
  private val lastUsedProviderByContentId = java.util.concurrent.ConcurrentHashMap<String, String>()
  private val alternateStreamIdsByContentId = java.util.concurrent.ConcurrentHashMap<String, List<String>>()
  private var upNextPreloadJob: Job? = null
  private var tmdbReenrichJob: Job? = null
  private var seasonStillsJob: Job? = null
  private var watchAddonCatalogJob: Job? = null

  fun rememberLastUsedProvider(contentId: String?, providerName: String?) {
    val key = contentId?.trim()?.takeIf { it.isNotBlank() } ?: return
    val cleanProv = providerName?.trim()?.takeIf { it.isNotBlank() } ?: return
    lastUsedProviderByContentId[key] = cleanProv
  }

  /**
   * Immediately loads the last cached Home feed & Spotlight items from disk on [Dispatchers.IO]
   * without showing a loading spinner or blocking the first UI frame.
   */
  fun loadHomeFeedCache(context: Context) {
    val appCtx = context.applicationContext
    appCacheContext = appCtx
    if (homeCacheHydrated) return
    homeCacheHydrated = true
    viewModelScope.launch(Dispatchers.IO) {
      val snapshot = HomeFeedDiskCache.load(appCtx) ?: return@launch
      if (snapshot.trendingMovies.isNotEmpty() && rawTrendingMovies.isEmpty()) {
        rawTrendingMovies = snapshot.trendingMovies
      }
      if (snapshot.trendingSeries.isNotEmpty() && rawTrendingSeries.isEmpty()) {
        rawTrendingSeries = snapshot.trendingSeries
      }
      if (snapshot.homeFeedCatalogs.isNotEmpty() && rawHomeFeedCatalogs.isEmpty()) {
        rawHomeFeedCatalogs = snapshot.homeFeedCatalogs
      }
      _state.update { prev ->
        if (prev.trendingMovies.isNotEmpty() && prev.homeFeedCatalogs.isNotEmpty()) {
          prev
        } else {
          val mergedRows =
            if (prev.homeFeedCatalogs.isEmpty()) snapshot.homeFeedCatalogs
            else snapshot.homeFeedCatalogs + prev.homeFeedCatalogs
          prev.copy(
            trendingMovies = prev.trendingMovies.ifEmpty { snapshot.trendingMovies },
            trendingSeries = prev.trendingSeries.ifEmpty { snapshot.trendingSeries },
            homeFeedCatalogs = mergedRows,
            isLoadingHome = false,
            homeError = null,
          )
        }
      }
    }
  }

  private fun scheduleSaveHomeFeedCache() {
    val appCtx = appCacheContext ?: return
    saveHomeCacheJob?.cancel()
    saveHomeCacheJob =
      viewModelScope.launch(Dispatchers.IO) {
        delay(350L)
        val snap = _state.value
        HomeFeedDiskCache.save(
          context = appCtx,
          trendingMovies = snap.trendingMovies,
          trendingSeries = snap.trendingSeries,
          homeFeedCatalogs = snap.homeFeedCatalogs,
        )
      }
  }

  fun updateStreamConfig(
    globalFormat: StreamFormatConfig,
    perAddonFormats: Map<String, StreamFormatConfig>,
    cloudStreamExtensions: List<CloudStreamExtension>,
  ) {
    val formatChanged =
      globalFormat != activeStreamFormatGlobal || perAddonFormats != activePerAddonStreamFormats
    activeStreamFormatGlobal = globalFormat
    activePerAddonStreamFormats = perAddonFormats
    activeCloudStreamExtensions = cloudStreamExtensions
    if (formatChanged) {
      _state.update { prev ->
        val updatedDetail =
          prev.detail?.let { d ->
            val targetKey = d.activeStreamTargetId
            val baseList = targetKey?.let { rawSourceResultsCache[it] } ?: d.sourceResults
            d.copy(
              sourceResults =
                VodStreamParser.applyStreamFormatterToResults(baseList, globalFormat, perAddonFormats)
            )
          }
        val updatedPlayback =
          prev.activePlaybackDetail?.let { pb ->
            val targetKey = pb.activeStreamTargetId
            val baseList = targetKey?.let { rawSourceResultsCache[it] } ?: pb.sourceResults
            pb.copy(
              sourceResults =
                VodStreamParser.applyStreamFormatterToResults(baseList, globalFormat, perAddonFormats)
            )
          }
        prev.copy(detail = updatedDetail, activePlaybackDetail = updatedPlayback)
      }
    }
  }

  private fun formatSourceResults(
    targetId: String,
    results: List<VodSourceResult>,
  ): List<VodSourceResult> {
    rawSourceResultsCache[targetId] = results
    return VodStreamParser.applyStreamFormatterToResults(
      results = results,
      globalFormat = activeStreamFormatGlobal,
      perAddonFormats = activePerAddonStreamFormats,
    )
  }

  private fun resolveMetadataBaseUrl(addons: List<VodAddonConfig>): String {
    val enabledCinemeta =
      addons.firstOrNull {
        it.enabled && it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true)
      }
    if (enabledCinemeta != null) return enabledCinemeta.manifestUrl
    return CinemetaDefaults.DEFAULT_MANIFEST_URL
  }

  fun reloadAllAddonsAndHome(
    addons: List<VodAddonConfig>,
    homeFeedRows: List<HomeFeedRowPref> = HomeFeedCatalogs.defaultRows(),
    heroCatalogId: String = HomeFeedCatalogs.HERO_CATALOG_MIXED,
  ) {
    client.clearAllCaches()
    homeLoadedOnce = false
    ensureHomeLoaded(
      addons = addons,
      homeFeedRows = homeFeedRows,
      heroCatalogId = heroCatalogId,
      force = true,
    )
  }

  fun setTmdbApiKey(apiKey: String) {
    val clean = apiKey.trim()
    if (clean == activeTmdbApiKey) return
    activeTmdbApiKey = clean
    tmdbReenrichJob?.cancel()
    seasonStillsJob?.cancel()

    if (clean.isBlank()) {
      tmdbService.clearCaches()
      _state.update { prev ->
        val fallbackMovies = rawTrendingMovies.map { TmdbMetadataService.applyFallbackArtwork(it) }
        val fallbackSeries = rawTrendingSeries.map { TmdbMetadataService.applyFallbackArtwork(it) }
        val fallbackHome =
          rawHomeFeedCatalogs.mapValues { (_, list) ->
            list.map { TmdbMetadataService.applyFallbackArtwork(it) }
          }
        val fallbackWatchRows =
          rawWatchCategorizedRows.mapValues { (_, rows) ->
            rows.map { (title, list) -> title to list.map { TmdbMetadataService.applyFallbackArtwork(it) } }
          }
        val fallbackWatch =
          rawWatchCatalogs.mapValues { (_, list) ->
            list.map { TmdbMetadataService.applyFallbackArtwork(it) }
          }
        val fallbackMovieSearch = rawMovieSearchResults.map { TmdbMetadataService.applyFallbackArtwork(it) }
        val fallbackSeriesSearch = rawSeriesSearchResults.map { TmdbMetadataService.applyFallbackArtwork(it) }
        val fallbackDetail =
          prev.detail?.let { d ->
            val rawMeta = rawMetaByKey[metaSnapshotKey(d.item.type, d.item.id)]
            d.copy(
              item = TmdbMetadataService.applyFallbackArtwork(d.item),
              meta = rawMeta?.let { TmdbMetadataService.applyFallbackArtwork(it) }
                ?: d.meta?.let { TmdbMetadataService.applyFallbackArtwork(it) },
            )
          }
        val fallbackPlayback =
          prev.activePlaybackDetail?.let { pb ->
            val rawMeta = rawMetaByKey[metaSnapshotKey(pb.item.type, pb.item.id)]
            pb.copy(
              item = TmdbMetadataService.applyFallbackArtwork(pb.item),
              meta = rawMeta?.let { TmdbMetadataService.applyFallbackArtwork(it) }
                ?: pb.meta?.let { TmdbMetadataService.applyFallbackArtwork(it) },
            )
          }
        prev.copy(
          trendingMovies = fallbackMovies.ifEmpty { prev.trendingMovies.map { TmdbMetadataService.applyFallbackArtwork(it) } },
          trendingSeries = fallbackSeries.ifEmpty { prev.trendingSeries.map { TmdbMetadataService.applyFallbackArtwork(it) } },
          homeFeedCatalogs = fallbackHome.ifEmpty { prev.homeFeedCatalogs },
          watchCategorizedRows = fallbackWatchRows.ifEmpty { prev.watchCategorizedRows },
          watchCatalogs = fallbackWatch.ifEmpty { prev.watchCatalogs },
          movieSearchResults = fallbackMovieSearch,
          seriesSearchResults = fallbackSeriesSearch,
          detail = fallbackDetail,
          activePlaybackDetail = fallbackPlayback,
        )
      }
      return
    }

    tmdbReenrichJob =
      viewModelScope.launch {
        // 1. Hero & trending movies/series first
        if (rawTrendingMovies.isNotEmpty() || rawTrendingSeries.isNotEmpty()) {
          val (enrichedMovies, enrichedSeries) =
            coroutineScope {
              val mDef = async { tmdbService.enrichCatalogItems(clean, rawTrendingMovies) }
              val sDef = async { tmdbService.enrichCatalogItems(clean, rawTrendingSeries) }
              mDef.await() to sDef.await()
            }
          if (activeTmdbApiKey == clean) {
            _state.update { prev ->
              prev.copy(
                trendingMovies = enrichedMovies.ifEmpty { prev.trendingMovies },
                trendingSeries = enrichedSeries.ifEmpty { prev.trendingSeries },
              )
            }
          }
        }

        // 2. Active detail & NFSM playback detail (posters, backdrops, logos, episode stills)
        val curDetail = _state.value.detail
        if (curDetail != null) {
          val rawMeta = rawMetaByKey[metaSnapshotKey(curDetail.item.type, curDetail.item.id)] ?: curDetail.meta
          if (rawMeta != null) {
            enrichMetaAndApply(clean, curDetail.item, rawMeta, curDetail.selectedSeason)
          }
        }
        val curPlayback = _state.value.activePlaybackDetail
        if (curPlayback != null && curPlayback.item.id != curDetail?.item?.id) {
          val rawMeta = rawMetaByKey[metaSnapshotKey(curPlayback.item.type, curPlayback.item.id)] ?: curPlayback.meta
          if (rawMeta != null) {
            enrichMetaAndApply(clean, curPlayback.item, rawMeta, curPlayback.selectedSeason)
          }
        }

        // 3. Loaded home feed rows
        val snapshotHome = rawHomeFeedCatalogs.toMap()
        if (snapshotHome.isNotEmpty()) {
          for ((rowId, items) in snapshotHome) {
            if (activeTmdbApiKey != clean) break
            val enriched = tmdbService.enrichCatalogItems(clean, items)
            if (activeTmdbApiKey == clean) {
              _state.update { prev ->
                prev.copy(homeFeedCatalogs = prev.homeFeedCatalogs + (rowId to enriched))
              }
            }
          }
        }

        // 4. Loaded watch categorized rows
        val snapshotWatch = rawWatchCategorizedRows.toMap()
        for ((cat, rows) in snapshotWatch) {
          if (activeTmdbApiKey != clean) break
          val enrichedRows =
            coroutineScope {
              rows.map { (title, list) ->
                async { title to tmdbService.enrichCatalogItems(clean, list) }
              }.map { it.await() }
            }
          if (activeTmdbApiKey == clean) {
            val flattened = enrichedRows.flatMap { it.second }.distinctBy { "${it.type}_${it.id}" }
            _state.update { prev ->
              prev.copy(
                watchCategorizedRows = prev.watchCategorizedRows + (cat to enrichedRows),
                watchCatalogs =
                  if (flattened.isNotEmpty()) prev.watchCatalogs + (cat to flattened)
                  else prev.watchCatalogs,
              )
            }
          }
        }
      }
  }

  fun ensureHomeLoaded(
    addons: List<VodAddonConfig>,
    homeFeedRows: List<HomeFeedRowPref> = HomeFeedCatalogs.defaultRows(),
    heroCatalogId: String = HomeFeedCatalogs.HERO_CATALOG_MIXED,
    force: Boolean = false,
  ) {
    val enabledRows = homeFeedRows.filter { it.enabled }
    val heroTargetRow =
      if (heroCatalogId != HomeFeedCatalogs.HERO_CATALOG_MIXED) {
        homeFeedRows.firstOrNull { it.id == heroCatalogId }
          ?: HomeFeedCatalogs.defaultRows().firstOrNull { it.id == heroCatalogId }
      } else {
        null
      }
    val requestedRows =
      if (heroTargetRow != null && enabledRows.none { it.id == heroTargetRow.id }) {
        listOf(heroTargetRow) + enabledRows
      } else {
        enabledRows
      }
    val currentState = _state.value
    val hasCachedHero = currentState.trendingMovies.isNotEmpty() || currentState.trendingSeries.isNotEmpty()
    val hasCachedRows = currentState.homeFeedCatalogs.isNotEmpty()
    val missingEnabled = requestedRows.filter { row -> force || currentState.homeFeedCatalogs[row.id].isNullOrEmpty() }
    val shouldQuietRefresh = homeCacheHydrated && !homeCacheRefreshDone && (hasCachedHero || hasCachedRows)
    if (homeLoadedOnce && !force && !shouldQuietRefresh && currentState.trendingMovies.isNotEmpty() && missingEnabled.isEmpty()) {
      return
    }
    homeLoadedOnce = true
    if (shouldQuietRefresh) homeCacheRefreshDone = true
    val metaUrl = resolveMetadataBaseUrl(addons)
    val needHero =
      force || shouldQuietRefresh || currentState.trendingMovies.isEmpty() || currentState.trendingSeries.isEmpty()
    // Only show loading state when we have nothing cached to render immediately.
    if (needHero && !hasCachedHero) {
      _state.update { it.copy(isLoadingHome = true, homeError = null) }
    }
    homeFeedJob?.cancel()
    homeFeedJob =
      viewModelScope.launch(Dispatchers.IO) {
        val tmdbKeyAtStart = activeTmdbApiKey
        if (needHero) {
          coroutineScope {
            val moviesDeferred = async { client.fetchVodCatalog(metaUrl, "movie", "top", forceRefresh = force) }
            val seriesDeferred = async { client.fetchVodCatalog(metaUrl, "series", "top", forceRefresh = force) }
            val moviesRes = moviesDeferred.await()
            val seriesRes = seriesDeferred.await()
            val rawMovies =
              StremioAddonClient.filterDiscoveryItemsByYear(moviesRes.getOrDefault(emptyList())).take(20)
            val rawSeries = seriesRes.getOrDefault(emptyList()).take(20)
            if (rawMovies.isNotEmpty()) rawTrendingMovies = rawMovies
            if (rawSeries.isNotEmpty()) rawTrendingSeries = rawSeries

            val movies = rawMovies.map { TmdbMetadataService.applyFallbackArtwork(it) }
            val series = rawSeries.map { TmdbMetadataService.applyFallbackArtwork(it) }
            val err =
              if (movies.isEmpty() && series.isEmpty() && !hasCachedHero) {
                moviesRes.exceptionOrNull()?.localizedMessage
                  ?: seriesRes.exceptionOrNull()?.localizedMessage
                  ?: "Unable to load trending titles"
              } else {
                null
              }
            _state.update { prev ->
              val updatedWatch = prev.watchCatalogs.toMutableMap()
              if (movies.isNotEmpty() && !updatedWatch.containsKey(WatchCategory.MOVIES)) {
                updatedWatch[WatchCategory.MOVIES] = moviesRes.getOrDefault(movies).map { TmdbMetadataService.applyFallbackArtwork(it) }
              }
              if (series.isNotEmpty() && !updatedWatch.containsKey(WatchCategory.SERIES)) {
                updatedWatch[WatchCategory.SERIES] = seriesRes.getOrDefault(series).map { TmdbMetadataService.applyFallbackArtwork(it) }
              }
              prev.copy(
                trendingMovies = movies.ifEmpty { prev.trendingMovies },
                trendingSeries = series.ifEmpty { prev.trendingSeries },
                watchCatalogs = updatedWatch,
                isLoadingHome = false,
                homeError = if (prev.trendingMovies.isNotEmpty() || prev.trendingSeries.isNotEmpty()) null else err,
              )
            }
            if (movies.isNotEmpty() || series.isNotEmpty()) {
              scheduleSaveHomeFeedCache()
            }

            if (tmdbKeyAtStart.isNotBlank() && (rawMovies.isNotEmpty() || rawSeries.isNotEmpty())) {
              launch {
                val (tmdbMovies, tmdbSeries) =
                  coroutineScope {
                    val mDef = async { tmdbService.enrichCatalogItems(tmdbKeyAtStart, rawMovies) }
                    val sDef = async { tmdbService.enrichCatalogItems(tmdbKeyAtStart, rawSeries) }
                    mDef.await() to sDef.await()
                  }
                if (activeTmdbApiKey == tmdbKeyAtStart) {
                  _state.update { prev ->
                    prev.copy(
                      trendingMovies = tmdbMovies.ifEmpty { prev.trendingMovies },
                      trendingSeries = tmdbSeries.ifEmpty { prev.trendingSeries },
                    )
                  }
                  scheduleSaveHomeFeedCache()
                }
              }
            }
          }
        } else {
          _state.update { it.copy(isLoadingHome = false) }
        }

        // Load enabled home feed rows (+ selected Hero catalog if hidden) in small batches so UI stays snappy
        val rowsToFetch =
          requestedRows.filter { row -> force || _state.value.homeFeedCatalogs[row.id].isNullOrEmpty() }
        for (batch in rowsToFetch.chunked(3)) {
          val batchIds = batch.map { it.id }.toSet()
          _state.update { it.copy(loadingHomeRowIds = it.loadingHomeRowIds + batchIds) }
          val loadedBatch =
            coroutineScope {
              batch.map { row ->
                async {
                  val entity = row.companyOrPlatform
                  val list =
                    if (entity != null && tmdbKeyAtStart.isNotBlank()) {
                      tmdbService.fetchEntityTitles(tmdbKeyAtStart, entity, limit = 20)
                    } else {
                      client.fetchHomeFeedCatalog(row, addons, forceRefresh = force).getOrDefault(emptyList())
                    }
                  row.id to list
                }
              }.map { it.await() }
            }
          rawHomeFeedCatalogs =
            rawHomeFeedCatalogs +
              loadedBatch.filter { it.second.isNotEmpty() }.toMap()
          _state.update { prev ->
            val updatedMap = prev.homeFeedCatalogs.toMutableMap()
            loadedBatch.forEach { (id, list) ->
              if (list.isNotEmpty()) {
                updatedMap[id] = list.map { TmdbMetadataService.applyFallbackArtwork(it) }
              }
            }
            prev.copy(
              homeFeedCatalogs = updatedMap,
              loadingHomeRowIds = prev.loadingHomeRowIds - batchIds,
            )
          }
          if (loadedBatch.any { it.second.isNotEmpty() }) {
            scheduleSaveHomeFeedCache()
          }
          val curKey = activeTmdbApiKey
          if (curKey.isNotBlank()) {
            launch {
              val enrichedBatch =
                coroutineScope {
                  loadedBatch
                    .filter { it.second.isNotEmpty() }
                    .map { (id, list) ->
                      async { id to tmdbService.enrichCatalogItems(curKey, list) }
                    }
                    .map { it.await() }
                }
              if (activeTmdbApiKey == curKey && enrichedBatch.isNotEmpty()) {
                _state.update { prev ->
                  val updatedMap = prev.homeFeedCatalogs.toMutableMap()
                  enrichedBatch.forEach { (id, list) ->
                    if (list.isNotEmpty()) updatedMap[id] = list
                  }
                  prev.copy(homeFeedCatalogs = updatedMap)
                }
                scheduleSaveHomeFeedCache()
              }
            }
          }
        }
      }
  }

  fun applyPreferredWatchCategoryFromInterests(
    interests: List<com.example.data.model.ProfileContentInterest>,
    force: Boolean = false,
  ) {
    if (!force && watchCategoryManuallySelected) return
    val preferred =
      when {
        com.example.data.model.ProfileContentInterest.ANIME in interests &&
          com.example.data.model.ProfileContentInterest.MOVIES !in interests -> WatchCategory.ANIME
        com.example.data.model.ProfileContentInterest.TV_SHOWS in interests &&
          com.example.data.model.ProfileContentInterest.MOVIES !in interests -> WatchCategory.SERIES
        interests.firstOrNull() == com.example.data.model.ProfileContentInterest.ANIME -> WatchCategory.ANIME
        interests.firstOrNull() == com.example.data.model.ProfileContentInterest.TV_SHOWS -> WatchCategory.SERIES
        else -> WatchCategory.MOVIES
      }
    _state.update { it.copy(selectedWatchCategory = preferred) }
  }

  fun selectWatchCategory(
    category: WatchCategory,
    addons: List<VodAddonConfig>,
    force: Boolean = false,
  ) {
    watchCategoryManuallySelected = true
    _state.update { it.copy(selectedWatchCategory = category, watchError = null) }
    loadDiscoverFiltered(category, _state.value.discoverFilters, addons)
    val hasCategorized = !_state.value.watchCategorizedRows[category].isNullOrEmpty()
    if (!force && hasCategorized) return

    _state.update { it.copy(isLoadingWatch = true, watchError = null) }
    watchJob?.cancel()
    watchJob =
      viewModelScope.launch {
        val result = client.fetchCategorizedWatchRows(category.name, addons, forceRefresh = force)
        result.fold(
          onSuccess = { rawRows ->
            if (rawRows.isNotEmpty()) {
              rawWatchCategorizedRows = rawWatchCategorizedRows + (category to rawRows)
              val rawFlat = rawRows.flatMap { it.second }.distinctBy { "${it.type}_${it.id}" }
              if (rawFlat.isNotEmpty()) {
                rawWatchCatalogs = rawWatchCatalogs + (category to rawFlat)
              }
            }
            val fallbackRows =
              rawRows.map { (title, list) ->
                title to list.map { TmdbMetadataService.applyFallbackArtwork(it) }
              }
            val flattened = fallbackRows.flatMap { it.second }.distinctBy { "${it.type}_${it.id}" }
            _state.update { prev ->
              prev.copy(
                watchCategorizedRows = prev.watchCategorizedRows + (category to fallbackRows),
                watchCatalogs =
                  if (flattened.isNotEmpty()) prev.watchCatalogs + (category to flattened)
                  else prev.watchCatalogs,
                isLoadingWatch = false,
                watchError = if (fallbackRows.isEmpty()) "No titles returned for ${category.label}" else null,
              )
            }

            val curKey = activeTmdbApiKey
            if (curKey.isNotBlank() && rawRows.isNotEmpty()) {
              val enrichedRows =
                coroutineScope {
                  rawRows.map { (title, list) ->
                    async { title to tmdbService.enrichCatalogItems(curKey, list) }
                  }.map { it.await() }
                }
              if (activeTmdbApiKey == curKey) {
                val enrichedFlat = enrichedRows.flatMap { it.second }.distinctBy { "${it.type}_${it.id}" }
                _state.update { prev ->
                  prev.copy(
                    watchCategorizedRows = prev.watchCategorizedRows + (category to enrichedRows),
                    watchCatalogs =
                      if (enrichedFlat.isNotEmpty()) prev.watchCatalogs + (category to enrichedFlat)
                      else prev.watchCatalogs,
                  )
                }
              }
            }
          },
          onFailure = { err ->
            _state.update {
              it.copy(
                isLoadingWatch = false,
                watchError = err.localizedMessage ?: "Failed to load ${category.label}",
              )
            }
          },
        )
      }
  }

  fun refreshWatchAddonCatalogs(
    addons: List<VodAddonConfig>,
    cncManifestUrl: String = "",
  ) {
    viewModelScope.launch {
      val discovered = client.discoverWatchAddonCatalogs(addons, cncManifestUrl)
      _state.update { prev ->
        val validSelection =
          if (discovered.any { it.id == prev.selectedWatchAddonCatalogId }) prev.selectedWatchAddonCatalogId
          else discovered.firstOrNull()?.id ?: "tmdb_core"
        prev.copy(
          watchAddonCatalogs = discovered,
          selectedWatchAddonCatalogId = validSelection,
        )
      }
    }
  }

  fun selectWatchAddonCatalog(
    option: WatchAddonCatalogOption,
    addons: List<VodAddonConfig>,
  ) {
    watchAddonCatalogJob?.cancel()
    _state.update {
      it.copy(
        selectedWatchAddonCatalogId = option.id,
        isLoadingWatchAddonCatalog = !option.isBuiltIn || option.id == "cinemeta_core",
        watchAddonCatalogItems = if (option.id == "tmdb_core") emptyList() else it.watchAddonCatalogItems,
      )
    }
    if (option.id == "tmdb_core") return
    watchAddonCatalogJob =
      viewModelScope.launch {
        val items =
          runCatching {
            val url = option.manifestUrl?.takeIf { it.isNotBlank() } ?: resolveMetadataBaseUrl(addons)
            if (option.id == "cinemeta_core") {
              val movies = client.fetchVodCatalog(url, "movie", "top").getOrDefault(emptyList())
              val series = client.fetchVodCatalog(url, "series", "top").getOrDefault(emptyList())
              (movies + series).distinctBy { "${it.type}_${it.id}" }
            } else {
              client.fetchVodCatalog(url, option.catalogType, option.catalogId).getOrDefault(emptyList())
            }
          }.getOrDefault(emptyList())
        _state.update { prev ->
          if (prev.selectedWatchAddonCatalogId != option.id) prev
          else prev.copy(
            watchAddonCatalogItems = items.map { TmdbMetadataService.applyFallbackArtwork(it) },
            isLoadingWatchAddonCatalog = false,
          )
        }
      }
  }

  fun updateDiscoverFilters(
    filters: DiscoverFilterState,
    addons: List<VodAddonConfig>,
  ) {
    _state.update { it.copy(discoverFilters = filters) }
    loadDiscoverFiltered(_state.value.selectedWatchCategory, filters, addons)
  }

  fun loadDiscoverFiltered(
    category: WatchCategory,
    filters: DiscoverFilterState,
    addons: List<VodAddonConfig>,
  ) {
    discoverFilterJob?.cancel()
    val tmdbKey = activeTmdbApiKey
    if (tmdbKey.isBlank()) {
      val fallbackPool =
        (_state.value.watchCatalogs[category].orEmpty() +
          _state.value.trendingMovies +
          _state.value.trendingSeries)
          .distinctBy { "${it.type}_${it.id}" }
      val locallyFiltered = applyLocalDiscoverFilters(fallbackPool, category, filters)
      _state.update {
        it.copy(
          discoverFilteredItems = locallyFiltered,
          isLoadingDiscoverFilter = false,
        )
      }
      return
    }
    _state.update { it.copy(isLoadingDiscoverFilter = true) }
    discoverFilterJob =
      viewModelScope.launch {
        val discovered =
          runCatching {
            tmdbService.discoverTitles(
              apiKey = tmdbKey,
              categoryName = category.name,
              filters = filters,
              page = 1,
              limit = 36,
            )
          }.getOrDefault(emptyList())
        val finalItems =
          if (discovered.isNotEmpty()) discovered
          else {
            val pool = _state.value.watchCatalogs[category].orEmpty()
            applyLocalDiscoverFilters(pool, category, filters)
          }
        _state.update {
          it.copy(
            discoverFilteredItems = finalItems,
            isLoadingDiscoverFilter = false,
          )
        }
      }
  }

  private fun applyLocalDiscoverFilters(
    items: List<VodCatalogItem>,
    category: WatchCategory,
    filters: DiscoverFilterState,
  ): List<VodCatalogItem> {
    val typeScoped =
      when (category) {
        WatchCategory.MOVIES -> items.filter { !it.type.equals("series", ignoreCase = true) }
        WatchCategory.SERIES -> items.filter { it.type.equals("series", ignoreCase = true) }
        WatchCategory.ANIME -> items.filter {
          it.safeGenres().any { g -> g.contains("Animation", ignoreCase = true) || g.contains("Anime", ignoreCase = true) }
        }.ifEmpty { items }
        WatchCategory.KIDS -> items.filter {
          it.safeGenres().any { g -> g.contains("Family", ignoreCase = true) || g.contains("Animation", ignoreCase = true) }
        }.ifEmpty { items }
      }
    val yearFiltered =
      typeScoped.filter { item ->
        val itemGenres = item.safeGenres()
        val itemCountries = item.safeOriginCountries()
        val y = item.year?.take(4)?.toIntOrNull()
        val matchYear = filters.year == null || y == filters.year
        val matchDecade = filters.decade == null || (y != null && y in filters.decade..(filters.decade + 9))
        val matchGenre =
          filters.genreLabel.isBlank() ||
            itemGenres.any { g -> g.contains(filters.genreLabel, ignoreCase = true) }
        val matchCountry =
          filters.countryCode.isBlank() ||
            itemCountries.isEmpty() ||
            itemCountries.any { it.equals(filters.countryCode, ignoreCase = true) }
        val matchLang =
          filters.languageCode.isBlank() ||
            item.originalLanguage.isNullOrBlank() ||
            item.originalLanguage.equals(filters.languageCode, ignoreCase = true)
        val matchRating =
          filters.minRating <= 0.0 ||
            (item.rating?.toDoubleOrNull() ?: 0.0) >= filters.minRating
        matchYear && matchDecade && matchGenre && matchCountry && matchLang && matchRating
      }
    return when (filters.sortOption) {
      DiscoverSortOption.LATEST -> yearFiltered.sortedByDescending { it.year?.take(4)?.toIntOrNull() ?: 0 }
      DiscoverSortOption.TOP_RATED -> yearFiltered.sortedByDescending { it.rating?.toDoubleOrNull() ?: 0.0 }
      DiscoverSortOption.POPULARITY -> yearFiltered
    }
  }

  fun setSearchFilter(filter: SearchFilterTab) {
    _state.update { it.copy(searchFilter = filter) }
  }

  fun searchUnifiedMetadata(query: String, addons: List<VodAddonConfig>) {
    searchJob?.cancel()
    val clean = query.trim()
    if (clean.length < 2) {
      rawMovieSearchResults = emptyList()
      rawSeriesSearchResults = emptyList()
      _state.update {
        it.copy(
          movieSearchResults = emptyList(),
          seriesSearchResults = emptyList(),
          actorSearchResults = emptyList(),
          companySearchResults = emptyList(),
          platformSearchResults = emptyList(),
          isSearchingVod = false,
          searchError = null,
          lastSearchedVodQuery = "",
        )
      }
      return
    }
    val metaUrl = resolveMetadataBaseUrl(addons)
    val tmdbKey = activeTmdbApiKey
    searchJob =
      viewModelScope.launch {
        delay(280L)
        _state.update { it.copy(isSearchingVod = true, searchError = null, lastSearchedVodQuery = clean) }
        coroutineScope {
          val moviesDeferred = async { client.searchVodCatalog(metaUrl, "movie", clean) }
          val seriesDeferred = async { client.searchVodCatalog(metaUrl, "series", clean) }
          val tmdbTitlesDef =
            if (tmdbKey.isNotBlank()) async { tmdbService.searchMoviesAndSeries(tmdbKey, clean) } else null
          val tmdbActorsDef =
            if (tmdbKey.isNotBlank()) async { tmdbService.searchPeople(tmdbKey, clean) } else null
          val tmdbCompaniesDef =
            if (tmdbKey.isNotBlank()) async { tmdbService.searchCompanies(tmdbKey, clean) } else null
          val tmdbPlatformsDef =
            if (tmdbKey.isNotBlank()) {
              async { tmdbService.searchWatchProviders(tmdbKey, clean) }
            } else {
              async {
                TmdbMetadataService.KNOWN_PLATFORMS.filter {
                  it.name.contains(clean, ignoreCase = true)
                }
              }
            }

          val moviesRes = moviesDeferred.await()
          val seriesRes = seriesDeferred.await()
          val (tmdbMoviesDirect, tmdbSeriesDirect) =
            tmdbTitlesDef?.await() ?: (emptyList<VodCatalogItem>() to emptyList())
          val actors = tmdbActorsDef?.await().orEmpty()
          val companies = tmdbCompaniesDef?.await().orEmpty()
          val platforms = tmdbPlatformsDef.await()

          val cinemetaMovies = moviesRes.getOrDefault(emptyList()).map { TmdbMetadataService.applyFallbackArtwork(it) }
          val cinemetaSeries = seriesRes.getOrDefault(emptyList()).map { TmdbMetadataService.applyFallbackArtwork(it) }

          val mergedMovies = mergeSearchResults(tmdbMoviesDirect, cinemetaMovies, clean)
          val mergedSeries = mergeSearchResults(tmdbSeriesDirect, cinemetaSeries, clean)

          rawMovieSearchResults = mergedMovies
          rawSeriesSearchResults = mergedSeries

          val err =
            if (mergedMovies.isEmpty() && mergedSeries.isEmpty() && actors.isEmpty() && companies.isEmpty() && platforms.isEmpty()) {
              moviesRes.exceptionOrNull()?.localizedMessage
                ?: seriesRes.exceptionOrNull()?.localizedMessage
            } else null

          _state.update {
            it.copy(
              movieSearchResults = mergedMovies,
              seriesSearchResults = mergedSeries,
              actorSearchResults = actors,
              companySearchResults = companies,
              platformSearchResults = platforms,
              isSearchingVod = false,
              searchError = err,
            )
          }

          // Upgrade Cinemeta-only hits with TMDB posters/backdrops if needed
          if (tmdbKey.isNotBlank() && (cinemetaMovies.isNotEmpty() || cinemetaSeries.isNotEmpty())) {
            val (enrichedCmMovies, enrichedCmSeries) =
              coroutineScope {
                val mDef = async { tmdbService.enrichCatalogItems(tmdbKey, cinemetaMovies, maxItems = 8) }
                val sDef = async { tmdbService.enrichCatalogItems(tmdbKey, cinemetaSeries, maxItems = 8) }
                mDef.await() to sDef.await()
              }
            if (activeTmdbApiKey == tmdbKey && _state.value.lastSearchedVodQuery == clean) {
              val reMergedMovies = mergeSearchResults(tmdbMoviesDirect, enrichedCmMovies, clean)
              val reMergedSeries = mergeSearchResults(tmdbSeriesDirect, enrichedCmSeries, clean)
              _state.update {
                it.copy(
                  movieSearchResults = reMergedMovies,
                  seriesSearchResults = reMergedSeries,
                )
              }
            }
          }
        }
      }
  }

  private fun mergeSearchResults(
    tmdbList: List<VodCatalogItem>,
    cinemetaList: List<VodCatalogItem>,
    query: String,
  ): List<VodCatalogItem> {
    val seenId = HashSet<String>()
    val seenTitleYear = HashSet<String>()
    val combined = ArrayList<VodCatalogItem>(tmdbList.size + cinemetaList.size)

    fun addIfNew(item: VodCatalogItem) {
      val idKey = "${item.type.lowercase()}|${item.id.lowercase()}"
      val titleKey = "${item.type.lowercase()}|${item.name.trim().lowercase()}|${item.year.orEmpty()}"
      if (seenId.add(idKey) && seenTitleYear.add(titleKey)) {
        combined.add(item)
      }
    }

    // Interleave TMDB (great for 2026 / regional / upcoming hits) and Cinemeta, then rank cleanly
    val maxLen = maxOf(tmdbList.size, cinemetaList.size)
    for (i in 0 until maxLen) {
      tmdbList.getOrNull(i)?.let(::addIfNew)
      cinemetaList.getOrNull(i)?.let(::addIfNew)
    }

    val qLower = query.trim().lowercase()
    return combined.sortedWith(
      compareByDescending<VodCatalogItem> { item ->
        val n = item.name.trim().lowercase()
        when {
          n == qLower -> 4
          n.startsWith(qLower) -> 3
          n.contains(qLower) -> 2
          else -> 1
        }
      }.thenByDescending { item ->
        val y = item.year?.take(4)?.toIntOrNull() ?: 0
        if (y >= 2024) y else 0
      }.thenByDescending { !it.poster.isNullOrBlank() }
    )
  }

  fun openDetail(
    item: VodCatalogItem,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    autoOpenSources: Boolean = false,
    preferredProviderName: String? = null,
  ) {
    rememberLastUsedProvider(item.id, preferredProviderName)
    detailMetaJob?.cancel()
    detailStreamJob?.cancel()
    detailCastJob?.cancel()
    seasonStillsJob?.cancel()
    val fallbackItem = TmdbMetadataService.applyFallbackArtwork(item)
    _state.update {
      it.copy(
        detail =
          VodDetailState(
            item = fallbackItem,
            isLoadingMeta = true,
            isLoadingStreams = item.type.equals("movie", ignoreCase = true),
            activeStreamTargetId = if (item.type.equals("movie", ignoreCase = true)) item.id else null,
            autoOpenSources = autoOpenSources,
          )
      )
    }

    val metaUrl = resolveMetadataBaseUrl(vodAddons)
    val isTmdbOriginId = item.id.startsWith("tmdb:", ignoreCase = true)
    val isCloudStreamOriginId = item.isCloudStreamItem()
    if (!isTmdbOriginId && !isCloudStreamOriginId && item.type.equals("movie", ignoreCase = true)) {
      prefetchForDetail(
        item = fallbackItem,
        cncManifestUrl = cncManifestUrl,
        vodAddons = vodAddons,
        preferredQuality = activePreferredStreamQuality,
      )
    }
    detailMetaJob =
      viewModelScope.launch {
        var workingItem = fallbackItem
        var effectiveType = item.type
        var resolvedItem = fallbackItem
        var resolvedId = item.id
        var treatAsTmdbOrigin = isTmdbOriginId

        var prefetchedMeta: StremioMetaDetail? = null
        var movieStreamsStarted =
          !isTmdbOriginId &&
            !isCloudStreamOriginId &&
            item.id.startsWith("tt", ignoreCase = true) &&
            item.type.equals("movie", ignoreCase = true)
        val isRawStremioBridgeItem =
          !isCloudStreamOriginId &&
            !resolvedId.startsWith("tt", ignoreCase = true) &&
            !resolvedId.startsWith("tmdb:", ignoreCase = true)
        val sourceMetaUrl =
          item.sourceManifestUrl
            ?.trim()
            ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?.takeUnless { it.contains("v3-cinemeta.strem.io", ignoreCase = true) }
            ?: cncManifestUrl
              .trim()
              .takeIf {
                isRawStremioBridgeItem &&
                  (it.startsWith("http://", true) || it.startsWith("https://", true)) &&
                  !com.example.data.addon.CncVerseDefaults.isPortalUrlMissingProfile(it) &&
                  (resolvedId.contains("cnc", ignoreCase = true) || workingItem.name.isBlank())
              }

        if (isRawStremioBridgeItem && sourceMetaUrl != null) {
          val fetched =
            kotlinx.coroutines.withTimeoutOrNull(4500L) {
              runCatching { client.fetchMetaDetail(sourceMetaUrl, effectiveType, resolvedId) }
                .getOrNull()
                ?.getOrNull()
            }
          if (fetched != null) {
            prefetchedMeta = fetched
            val recoveredTitle = fetched.resolvedDisplayName()
            if (recoveredTitle.isNotBlank() && workingItem.name.isBlank()) {
              workingItem = workingItem.copy(name = recoveredTitle, year = workingItem.year ?: fetched.displayYear)
              resolvedItem = TmdbMetadataService.applyFallbackArtwork(workingItem)
            } else if (workingItem.year.isNullOrBlank() && !fetched.displayYear.isNullOrBlank()) {
              workingItem = workingItem.copy(year = fetched.displayYear)
            }
            val recoveredImdb = fetched.resolvedImdbId()
            if (!recoveredImdb.isNullOrBlank()) {
              val verifiedByImdb =
                activeTmdbApiKey.takeIf { it.isNotBlank() }?.let { key ->
                  runCatching { tmdbService.findTitleByImdbId(key, recoveredImdb) }.getOrNull()
                }
              resolvedId = recoveredImdb
              effectiveType = verifiedByImdb?.type ?: fetched.type.ifBlank { effectiveType }
              workingItem =
                TmdbMetadataService.applyFallbackArtwork(
                  workingItem.copy(
                    id = recoveredImdb,
                    type = effectiveType,
                    name = verifiedByImdb?.name?.takeIf { it.isNotBlank() } ?: workingItem.name,
                    poster = verifiedByImdb?.poster ?: workingItem.poster,
                    background = verifiedByImdb?.background ?: workingItem.background,
                    year = verifiedByImdb?.year ?: workingItem.year,
                    rating = verifiedByImdb?.rating ?: workingItem.rating,
                    description = verifiedByImdb?.description ?: workingItem.description,
                  )
                )
              resolvedItem = workingItem
              treatAsTmdbOrigin = false
              prefetchedMeta = null
            }
            _state.update { prev ->
              prev.copy(
                detail = prev.detail?.takeIf { it.item.id == item.id }?.let { d ->
                  d.copy(
                    item = resolvedItem,
                    isLoadingStreams =
                      if (!recoveredImdb.isNullOrBlank()) effectiveType.equals("movie", ignoreCase = true)
                      else d.isLoadingStreams,
                    activeStreamTargetId =
                      if (!recoveredImdb.isNullOrBlank() && effectiveType.equals("movie", ignoreCase = true)) resolvedId
                      else d.activeStreamTargetId,
                  )
                }
              )
            }
            if (!recoveredImdb.isNullOrBlank() && effectiveType.equals("movie", ignoreCase = true)) {
              movieStreamsStarted = true
              loadStreamsForTarget(
                type = effectiveType,
                streamId = resolvedId,
                cncManifestUrl = cncManifestUrl,
                vodAddons = vodAddons,
                title = resolvedItem.name,
                year = resolvedItem.year,
              )
            }
          }
        }

        val shouldAutoMatchTmdb =
          isCloudStreamOriginId ||
            (!resolvedId.startsWith("tt", ignoreCase = true) && !resolvedId.startsWith("tmdb:", ignoreCase = true))
        if (shouldAutoMatchTmdb && workingItem.name.isNotBlank()) {
          val tmdbMatch =
            activeTmdbApiKey.takeIf { it.isNotBlank() }?.let { key ->
              runCatching {
                tmdbService.autoMatchCatalogItemToTmdb(
                  apiKey = key,
                  rawTitle = workingItem.name,
                  year = workingItem.year,
                  preferredType = effectiveType,
                )
              }.getOrNull()
            }
          if (tmdbMatch != null) {
            workingItem = TmdbMetadataService.applyFallbackArtwork(tmdbMatch)
            effectiveType = tmdbMatch.type
            resolvedItem = workingItem
            resolvedId = tmdbMatch.id
            treatAsTmdbOrigin = tmdbMatch.id.startsWith("tmdb:", ignoreCase = true)
            prefetchedMeta = null
            _state.update { prev ->
              prev.copy(
                detail = prev.detail?.takeIf { it.item.id == item.id }?.copy(
                  item = resolvedItem,
                  isLoadingStreams = effectiveType.equals("movie", ignoreCase = true),
                  activeStreamTargetId = if (effectiveType.equals("movie", ignoreCase = true)) resolvedId else null,
                )
              )
            }
          }
        }

        if (treatAsTmdbOrigin) {
          val fromTmdb =
            activeTmdbApiKey.takeIf { it.isNotBlank() }?.let { key ->
              runCatching { tmdbService.resolveImdbIdForTmdb(key, effectiveType, workingItem.id) }.getOrNull()
            }
          val imdbId =
            fromTmdb ?: runCatching {
              val candidates = client.searchVodCatalog(metaUrl, effectiveType, workingItem.name).getOrDefault(emptyList())
              val exactTitle = candidates.firstOrNull {
                it.name.equals(workingItem.name, ignoreCase = true) &&
                  (workingItem.year.isNullOrBlank() || it.year == workingItem.year) &&
                  it.id.startsWith("tt", ignoreCase = true)
              }
              val nearTitle = candidates.firstOrNull {
                it.name.equals(workingItem.name, ignoreCase = true) && it.id.startsWith("tt", ignoreCase = true)
              }
              (exactTitle ?: nearTitle ?: candidates.firstOrNull { it.id.startsWith("tt", ignoreCase = true) })?.id
            }.getOrNull()
          if (!imdbId.isNullOrBlank()) {
            val prevTmdbId = workingItem.id
            if (prevTmdbId.startsWith("tmdb:", ignoreCase = true)) {
              alternateStreamIdsByContentId[imdbId] = listOf(prevTmdbId)
              alternateStreamIdsByContentId[prevTmdbId] = listOf(imdbId)
            }
            resolvedId = imdbId
            resolvedItem = TmdbMetadataService.applyFallbackArtwork(workingItem.copy(id = imdbId))
            _state.update { prev ->
              prev.copy(
                detail = prev.detail?.takeIf {
                  it.item.id == workingItem.id || it.item.id == item.id
                }?.copy(
                  item = resolvedItem,
                  activeStreamTargetId = if (effectiveType.equals("movie", ignoreCase = true)) resolvedId else null,
                )
              )
            }
          }
          if (effectiveType.equals("movie", ignoreCase = true)) {
            loadStreamsForTarget(
              type = effectiveType,
              streamId = resolvedId,
              cncManifestUrl = cncManifestUrl,
              vodAddons = vodAddons,
              title = resolvedItem.name,
              year = resolvedItem.year,
            )
          }
        }

        var result =
          when {
            prefetchedMeta != null -> Result.success(prefetchedMeta)
            resolvedId.startsWith("tt", ignoreCase = true) || (!treatAsTmdbOrigin && !isCloudStreamOriginId) ->
              client.fetchMetaDetail(metaUrl, effectiveType, resolvedId)
            isCloudStreamOriginId && !treatAsTmdbOrigin -> {
              val nativeMeta =
                runCatching {
                  CloudStreamPluginManager.getInstanceOrNull()
                    ?.loadNativeMetaDetail(item, activeCloudStreamExtensions)
                }.getOrNull()
              if (nativeMeta != null) {
                Result.success(nativeMeta)
              } else {
                Result.failure(IllegalStateException("Unable to load CloudStream item metadata"))
              }
            }
            else -> Result.failure(IllegalStateException("Using TMDB metadata fallback"))
          }
        if (result.isFailure && activeTmdbApiKey.isNotBlank() && (!isCloudStreamOriginId || treatAsTmdbOrigin)) {
          val tmdbDetail =
            tmdbService.fetchFullMetaDetail(
              apiKey = activeTmdbApiKey,
              itemType = effectiveType,
              itemId = if (treatAsTmdbOrigin) workingItem.id else resolvedId,
              title = workingItem.name,
              year = workingItem.year,
            )
          if (tmdbDetail != null) {
            result = Result.success(tmdbDetail)
          }
        }
        result.fold(
          onSuccess = { rawMeta ->
            rawMetaByKey[metaSnapshotKey(effectiveType, resolvedId)] = rawMeta
            val meta = TmdbMetadataService.applyFallbackArtwork(rawMeta)
            val seasons =
              meta.videos
                .orEmpty()
                .mapNotNull { it.season }
                .filter { it >= 0 }
                .distinct()
                .sorted()
            val defaultSeason = seasons.firstOrNull { it > 0 } ?: seasons.firstOrNull() ?: 1
            val defaultEpisode =
              if (meta.type.equals("series", ignoreCase = true)) {
                meta.videos
                  .orEmpty()
                  .filter { (it.season ?: 1) == defaultSeason }
                  .sortedBy { it.resolvedEpisodeNumber }
                  .firstOrNull()
              } else {
                null
              }
            val initialCast = meta.cast.orEmpty().map { VodCastMember(name = it) }
            _state.update { prev ->
              val updatedDetail =
                prev.detail?.takeIf {
                  it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                }?.copy(
                  item = resolvedItem,
                  meta = meta,
                  isLoadingMeta = false,
                  metaError = null,
                  selectedSeason = defaultSeason,
                  selectedEpisode = defaultEpisode,
                  castMembers = initialCast,
                  isLoadingCast = true,
                )
              val updatedPlayback =
                prev.activePlaybackDetail?.takeIf {
                  it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                }?.let { pb ->
                  val resolvedEp = pb.selectedEpisode ?: defaultEpisode
                  pb.copy(
                    meta = meta,
                    isLoadingMeta = false,
                    metaError = null,
                    selectedSeason = pb.selectedEpisode?.season ?: pb.selectedSeason.takeIf { it > 0 } ?: defaultSeason,
                    selectedEpisode = resolvedEp,
                    castMembers = initialCast,
                    isLoadingCast = true,
                  )
                }
              prev.copy(
                detail = updatedDetail ?: prev.detail,
                activePlaybackDetail = updatedPlayback ?: prev.activePlaybackDetail,
              )
            }

            if (!treatAsTmdbOrigin && meta.type.equals("movie", ignoreCase = true) && !movieStreamsStarted) {
              movieStreamsStarted = true
              loadStreamsForTarget(
                type = meta.type,
                streamId = resolvedId,
                cncManifestUrl = cncManifestUrl,
                vodAddons = vodAddons,
                title = meta.name.ifBlank { resolvedItem.name },
                year = meta.displayYear ?: resolvedItem.year,
              )
            }

            // Enrich metadata chain: Local cache -> TMDB (if key) -> Fanart.tv / TVMaze / AniList / Kitsu / OMDb
            val curKey = activeTmdbApiKey
            if (!isCloudStreamOriginId || treatAsTmdbOrigin) {
              launch {
                val targetSeason =
                  _state.value.detail?.takeIf { it.item.id == resolvedId || it.item.id == item.id }?.selectedSeason
                    ?: defaultSeason
                enrichMetaAndApply(curKey, resolvedItem, rawMeta, targetSeason)
              }
            }

            detailCastJob =
              viewModelScope.launch {
                val enriched =
                  runCatching {
                    client.fetchFullCast(
                      imdbOrMetaId = meta.id.ifBlank { resolvedId },
                      type = meta.type.ifBlank { effectiveType },
                      existingNames = meta.cast.orEmpty(),
                    )
                  }.getOrDefault(initialCast)
                _state.update { prev ->
                  val finalCast = if (enriched.isNotEmpty()) enriched else initialCast
                  val updatedDetail =
                    prev.detail?.takeIf {
                      it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                    }?.copy(
                      castMembers = finalCast,
                      isLoadingCast = false,
                    )
                  val updatedPlayback =
                    prev.activePlaybackDetail?.takeIf {
                      it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                    }?.copy(
                      castMembers = finalCast,
                      isLoadingCast = false,
                    )
                  prev.copy(
                    detail = updatedDetail ?: prev.detail,
                    activePlaybackDetail = updatedPlayback ?: prev.activePlaybackDetail,
                  )
                }
              }
            if (defaultEpisode != null) {
              loadStreamsForTarget(
                type = meta.type,
                streamId = defaultEpisode.id,
                cncManifestUrl = cncManifestUrl,
                vodAddons = vodAddons,
                title = meta.name.ifBlank { resolvedItem.name },
                year = meta.displayYear ?: resolvedItem.year,
                season = defaultEpisode.season ?: defaultSeason,
                episode = defaultEpisode.resolvedEpisodeNumber,
              )
            }
          },
          onFailure = { err ->
            val errMsg = err.localizedMessage ?: "Failed to load details"
            _state.update { prev ->
              val updatedDetail =
                prev.detail?.takeIf {
                  it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                }?.copy(
                  isLoadingMeta = false,
                  metaError = errMsg,
                )
              val updatedPlayback =
                prev.activePlaybackDetail?.takeIf {
                  it.item.id == resolvedId || it.item.id == workingItem.id || it.item.id == item.id
                }?.copy(
                  isLoadingMeta = false,
                  metaError = errMsg,
                )
              prev.copy(
                detail = updatedDetail ?: prev.detail,
                activePlaybackDetail = updatedPlayback ?: prev.activePlaybackDetail,
              )
            }
          },
        )
      }

    if (!isTmdbOriginId && !isCloudStreamOriginId && item.id.startsWith("tt", ignoreCase = true) && item.type.equals("movie", ignoreCase = true)) {
      loadStreamsForTarget(
        type = item.type,
        streamId = item.id,
        cncManifestUrl = cncManifestUrl,
        vodAddons = vodAddons,
      )
    }
  }

  fun pinDetailAsActivePlayback(detailSnapshot: VodDetailState? = null) {
    _state.update { prev ->
      val target = detailSnapshot ?: prev.detail ?: prev.activePlaybackDetail ?: return@update prev
      prev.copy(activePlaybackDetail = target)
    }
  }

  fun clearActivePlaybackDetail() {
    upNextPreloadJob?.cancel()
    _state.update {
      it.copy(
        activePlaybackDetail = null,
        upNextPreparedEpisodeId = null,
        upNextSourceResults = emptyList(),
        upNextSourcesLoading = false,
        upNextSourcesChecked = false,
      )
    }
  }

  /**
   * Loads title metadata & episodes quietly into `activePlaybackDetail` (without opening the Details overlay UI)
   * so direct Continue Watching resume immediately plays while still having IMDb ID (for IntroDB), episode list,
   * and next-episode preloading ready.
   */
  fun hydratePlaybackDetailSilently(
    cw: ContinueWatchingItem,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
  ) {
    val item =
      VodCatalogItem(
        id = cw.id,
        type = cw.type,
        name = cw.name,
        poster = cw.poster,
        background = cw.background,
      )
    val fallbackItem = TmdbMetadataService.applyFallbackArtwork(item)
    val isSeriesCw =
      cw.type.equals("series", ignoreCase = true) || (cw.season != null && cw.episode != null)
    val targetStreamId =
      when {
        !cw.episodeId.isNullOrBlank() -> cw.episodeId
        isSeriesCw && cw.season != null && cw.episode != null -> "${cw.id}:${cw.season}:${cw.episode}"
        else -> cw.id
      }
    val savedUrl = cw.streamUrl?.trim()?.takeIf { it.isNotBlank() }
    val savedProviderLabel = cw.providerName?.takeIf { it.isNotBlank() } ?: "Saved Source"
    val seededSourceResult: VodSourceResult? =
      savedUrl?.let { url ->
        VodSourceResult(
          sourceName = savedProviderLabel,
          streams =
            listOf(
              com.example.data.addon.VodStreamItem(
                sourceName = savedProviderLabel,
                title = cw.episodeTitle?.takeIf { it.isNotBlank() } ?: cw.name,
                qualityBadge = "AUTO",
                formatLabel = if (url.contains(".m3u8", ignoreCase = true)) "HLS" else "STREAM",
                stream =
                  ResolvedStream(
                    label = savedProviderLabel,
                    subtitle = cw.episodeTitle.orEmpty(),
                    url = url,
                    headers = cw.streamHeaders.orEmpty(),
                  ),
              )
            ),
        )
      }
    val seedDetail =
      VodDetailState(
        item = fallbackItem,
        selectedSeason = cw.season ?: 1,
        selectedEpisode =
          if (!cw.episodeId.isNullOrBlank()) {
            StremioVideo(
              id = cw.episodeId,
              title = cw.episodeTitle,
              season = cw.season,
              episode = cw.episode,
            )
          } else null,
        isLoadingMeta = true,
        isLoadingStreams = true,
        activeStreamTargetId = targetStreamId,
        sourceResults = listOfNotNull(seededSourceResult),
      )
    _state.update { prev ->
      prev.copy(activePlaybackDetail = seedDetail)
    }

    fun mergeSeededWithFetched(fetchedResults: List<VodSourceResult>): List<VodSourceResult> {
      val seed = seededSourceResult ?: return fetchedResults
      val seedUrl = savedUrl ?: return fetchedResults
      val alreadyContainsSaved =
        fetchedResults.any { r ->
          r.streams.any { it.stream.url.equals(seedUrl, ignoreCase = true) }
        }
      return if (alreadyContainsSaved) fetchedResults else listOf(seed) + fetchedResults
    }

    val metaUrl = resolveMetadataBaseUrl(vodAddons)
    // Immediately launch parallel background fetch for ALL enabled Stremio / CNC Verse / CloudStream addons
    // so the Sources sheet streams live results instead of getting stuck with only 1 provider.
    viewModelScope.launch {
      val effectivePreferred =
        cw.providerName?.takeIf { it.isNotBlank() } ?: lastUsedProviderByContentId[cw.id]
      val rawResults =
        client.fetchVodStreamsIncremental(
          cncManifestUrl = cncManifestUrl,
          vodAddons = vodAddons,
          type = cw.type,
          streamId = targetStreamId,
          cloudStreamExtensions = activeCloudStreamExtensions,
          title = cw.name,
          year = fallbackItem.year,
          season = cw.season,
          episode = cw.episode,
          preferredProviderName = effectivePreferred,
          fetchAllInBackground = true,
          onPartialResults = { partial ->
            val merged = mergeSeededWithFetched(formatSourceResults(targetStreamId, partial))
            _state.update { prev ->
              val current = prev.activePlaybackDetail ?: return@update prev
              if (current.item.id != cw.id || current.activeStreamTargetId != targetStreamId) return@update prev
              prev.copy(
                activePlaybackDetail = current.copy(isLoadingStreams = true, sourceResults = merged),
                detail =
                  prev.detail?.let { d ->
                    if (d.item.id == cw.id && d.activeStreamTargetId == targetStreamId) {
                      d.copy(isLoadingStreams = true, sourceResults = merged)
                    } else d
                  },
              )
            }
          },
        )
      val finalMerged = mergeSeededWithFetched(formatSourceResults(targetStreamId, rawResults))
      _state.update { prev ->
        val current = prev.activePlaybackDetail ?: return@update prev
        if (current.item.id != cw.id || current.activeStreamTargetId != targetStreamId) return@update prev
        prev.copy(
          activePlaybackDetail = current.copy(isLoadingStreams = false, sourceResults = finalMerged),
          detail =
            prev.detail?.let { d ->
              if (d.item.id == cw.id && d.activeStreamTargetId == targetStreamId) {
                d.copy(isLoadingStreams = false, sourceResults = finalMerged)
              } else d
            },
        )
      }
    }

    viewModelScope.launch {
      val resolvedId = cw.id
      val effectiveType = cw.type
      val fetched =
        kotlinx.coroutines.withTimeoutOrNull(6_000L) {
          when {
            resolvedId.startsWith("tmdb:", ignoreCase = true) && activeTmdbApiKey.isNotBlank() -> {
              runCatching {
                tmdbService.fetchFullMetaDetail(
                  apiKey = activeTmdbApiKey,
                  itemType = effectiveType,
                  itemId = resolvedId,
                  title = cw.name,
                )
              }.getOrNull()
            }
            resolvedId.startsWith("tt", ignoreCase = true) -> {
              runCatching { client.fetchMetaDetail(metaUrl, effectiveType, resolvedId) }
                .getOrNull()
                ?.getOrNull()
            }
            else -> {
              val sourceUrl = cncManifestUrl.takeIf { it.startsWith("http", ignoreCase = true) } ?: metaUrl
              runCatching { client.fetchMetaDetail(sourceUrl, effectiveType, resolvedId) }
                .getOrNull()
                ?.getOrNull()
            }
          }
        }
      if (fetched != null) {
        val targetEpisode =
          fetched.videos?.firstOrNull { ep ->
            (!cw.episodeId.isNullOrBlank() && ep.id == cw.episodeId) ||
              (cw.season != null && cw.episode != null &&
                (ep.season ?: 1) == cw.season && ep.resolvedEpisodeNumber == cw.episode)
          }
        _state.update { prev ->
          val current = prev.activePlaybackDetail ?: return@update prev
          if (current.item.id != cw.id) return@update prev
          prev.copy(
            activePlaybackDetail =
              current.copy(
                meta = fetched,
                isLoadingMeta = false,
                selectedSeason = targetEpisode?.season ?: cw.season ?: current.selectedSeason,
                selectedEpisode = targetEpisode ?: current.selectedEpisode,
              )
          )
        }
      } else {
        _state.update { prev ->
          val current = prev.activePlaybackDetail ?: return@update prev
          if (current.item.id != cw.id) return@update prev
          prev.copy(activePlaybackDetail = current.copy(isLoadingMeta = false))
        }
      }
    }
  }

  fun selectDetailSeason(season: Int) {
    _state.update { prev ->
      val targetId = prev.detail?.item?.id ?: prev.activePlaybackDetail?.item?.id
      prev.copy(
        detail = prev.detail?.let { d -> if (d.item.id == targetId) d.copy(selectedSeason = season) else d },
        activePlaybackDetail =
          prev.activePlaybackDetail?.let { pb ->
            if (pb.item.id == targetId) pb.copy(selectedSeason = season) else pb
          },
      )
    }
    val curKey = activeTmdbApiKey
    val current = _state.value.detail ?: _state.value.activePlaybackDetail ?: return
    val currentMeta = current.meta ?: return
    if (curKey.isNotBlank() && currentMeta.type.equals("series", ignoreCase = true)) {
      seasonStillsJob?.cancel()
      seasonStillsJob =
        viewModelScope.launch {
          val stills =
            runCatching {
              tmdbService.fetchSeasonEpisodeStills(
                apiKey = curKey,
                itemId = currentMeta.id.ifBlank { current.item.id },
                seasonNumber = season,
                title = currentMeta.name.ifBlank { current.item.name },
                year = currentMeta.displayYear,
              )
            }.getOrDefault(emptyMap())
          if (stills.isNotEmpty() && activeTmdbApiKey == curKey) {
            _state.update { prev ->
              fun mergeSeasonStills(meta: StremioMetaDetail?): StremioMetaDetail? {
                if (meta == null) return null
                val updatedVideos =
                  meta.videos?.map { vid ->
                    if ((vid.season ?: 1) == season) {
                      val url = stills[vid.resolvedEpisodeNumber]
                      if (!url.isNullOrBlank()) vid.copy(thumbnail = url) else vid
                    } else vid
                  }
                return meta.copy(videos = updatedVideos)
              }
              prev.copy(
                detail = prev.detail?.let { d ->
                  if (d.item.id == current.item.id) d.copy(meta = mergeSeasonStills(d.meta)) else d
                },
                activePlaybackDetail = prev.activePlaybackDetail?.let { pb ->
                  if (pb.item.id == current.item.id) pb.copy(meta = mergeSeasonStills(pb.meta)) else pb
                },
              )
            }
          }
        }
    }
  }

  private suspend fun enrichMetaAndApply(
    tmdbKey: String,
    item: VodCatalogItem,
    rawMeta: StremioMetaDetail,
    seasonNumber: Int?,
  ) {
    val tmdbEnriched =
      if (tmdbKey.isNotBlank()) {
        runCatching {
          tmdbService.enrichMetaDetail(
            apiKey = tmdbKey,
            meta = rawMeta,
            seasonNumber = seasonNumber,
          )
        }.getOrNull() ?: rawMeta
      } else {
        rawMeta
      }
    if (tmdbKey.isNotBlank() && activeTmdbApiKey != tmdbKey) return

    val enrichedMeta =
      runCatching {
        fallbackMetadataService.enrichWithFallbacks(
          item = item,
          baseMeta = tmdbEnriched,
          fanartApiKey = activeFanartApiKey,
          omdbApiKey = activeOmdbApiKey,
        )
      }.getOrDefault(tmdbEnriched)
    if (tmdbKey.isNotBlank() && activeTmdbApiKey != tmdbKey) return

    _state.update { prev ->
      val updatedDetail =
        prev.detail?.takeIf { it.item.id == item.id }?.let { d ->
          val mergedEp =
            d.selectedEpisode?.let { sel ->
              enrichedMeta.videos?.firstOrNull { it.id == sel.id } ?: sel
            }
          d.copy(
            item =
              d.item.copy(
                poster = enrichedMeta.poster ?: d.item.poster,
                background = enrichedMeta.background ?: d.item.background,
                logo = enrichedMeta.logo ?: d.item.logo,
              ),
            meta = enrichedMeta,
            selectedEpisode = mergedEp,
          )
        }
      val updatedPlayback =
        prev.activePlaybackDetail?.takeIf { it.item.id == item.id }?.let { pb ->
          val mergedEp =
            pb.selectedEpisode?.let { sel ->
              enrichedMeta.videos?.firstOrNull { it.id == sel.id } ?: sel
            }
          pb.copy(
            item =
              pb.item.copy(
                poster = enrichedMeta.poster ?: pb.item.poster,
                background = enrichedMeta.background ?: pb.item.background,
                logo = enrichedMeta.logo ?: pb.item.logo,
              ),
            meta = enrichedMeta,
            selectedEpisode = mergedEp,
          )
        }
      prev.copy(
        detail = updatedDetail ?: prev.detail,
        activePlaybackDetail = updatedPlayback ?: prev.activePlaybackDetail,
      )
    }
  }

  private fun metaSnapshotKey(type: String, id: String): String =
    "${type.trim().lowercase()}|${id.trim()}"

  fun selectDetailEpisode(
    episode: StremioVideo,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
  ) {
    val current = _state.value.detail ?: _state.value.activePlaybackDetail ?: return
    val targetId = current.item.id
    _state.update { prev ->
      prev.copy(
        detail =
          prev.detail?.let { d ->
            if (d.item.id == targetId) {
              d.copy(
                selectedEpisode = episode,
                isLoadingStreams = true,
                sourceResults = emptyList(),
                activeStreamTargetId = episode.id,
              )
            } else d
          },
        activePlaybackDetail =
          prev.activePlaybackDetail?.let { pb ->
            if (pb.item.id == targetId) {
              pb.copy(
                selectedEpisode = episode,
                isLoadingStreams = true,
                sourceResults = emptyList(),
                activeStreamTargetId = episode.id,
              )
            } else pb
          },
      )
    }
    val targetTitle = current.meta?.name?.ifBlank { current.item.name } ?: current.item.name
    val targetYear = current.meta?.displayYear ?: current.item.year
    loadStreamsForTarget(
      type = current.meta?.type ?: current.item.type,
      streamId = episode.id,
      cncManifestUrl = cncManifestUrl,
      vodAddons = vodAddons,
      title = targetTitle,
      year = targetYear,
      season = episode.season ?: current.selectedSeason,
      episode = episode.resolvedEpisodeNumber,
    )
  }

  fun refreshDetailStreams(cncManifestUrl: String, vodAddons: List<VodAddonConfig>) {
    val current = _state.value.detail ?: _state.value.activePlaybackDetail ?: return
    val type = current.meta?.type ?: current.item.type
    val targetId = current.selectedEpisode?.id ?: current.item.id
    val targetTitle = current.meta?.name?.ifBlank { current.item.name } ?: current.item.name
    val targetYear = current.meta?.displayYear ?: current.item.year
    val ep = current.selectedEpisode
    loadStreamsForTarget(
      type = type,
      streamId = targetId,
      cncManifestUrl = cncManifestUrl,
      vodAddons = vodAddons,
      title = targetTitle,
      year = targetYear,
      season = ep?.season ?: current.selectedSeason,
      episode = ep?.resolvedEpisodeNumber,
      forceRefresh = true,
    )
  }

  fun selectAndPlayEpisode(
    episode: StremioVideo,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    preferredStreamPref: SeriesStreamPreference? = null,
    onStreamsReady: (
      title: String,
      subtitle: String,
      posterUrl: String?,
      stream: ResolvedStream,
      allStreams: List<ResolvedStream>,
      sourceResults: List<VodSourceResult>,
      continueWatching: ContinueWatchingItem,
    ) -> Unit,
    onNoStreams: () -> Unit = {},
  ) {
    val current = _state.value.detail ?: _state.value.activePlaybackDetail ?: return
    val targetId = current.item.id
    val type = current.meta?.type ?: current.item.type
    val showTitle = current.meta?.name?.ifBlank { current.item.name } ?: current.item.name
    val posterUrl = current.meta?.poster ?: current.item.poster
    val backdropUrl = current.meta?.background ?: current.item.background ?: posterUrl
    val seasonNum = episode.season ?: current.selectedSeason
    detailStreamJob?.cancel()
    upNextPreloadJob?.cancel()
    // CRITICAL: Do NOT overwrite selectedEpisode/selectedSeason until streams actually resolve & launch,
    // so activePlaybackKey never combines the new episode with the old episode's 99% position.
    val initialCloudPlaceholders = buildCloudStreamLoadingPlaceholders(type, episode.id)
    _state.update { prev ->
      val updatedDetail =
        prev.detail?.let { d ->
          if (d.item.id == targetId) {
            val sameTarget = d.activeStreamTargetId == episode.id && d.sourceResults.isNotEmpty()
            d.copy(
              isLoadingStreams = true,
              sourceResults = if (sameTarget) d.sourceResults else initialCloudPlaceholders,
              activeStreamTargetId = episode.id,
            )
          } else d
        }
      val basePlayback =
        prev.activePlaybackDetail?.takeIf { it.item.id == targetId } ?: current
      val samePlaybackTarget = basePlayback.activeStreamTargetId == episode.id && basePlayback.sourceResults.isNotEmpty()
      val updatedPlayback =
        basePlayback.copy(
          isLoadingStreams = true,
          sourceResults = if (samePlaybackTarget) basePlayback.sourceResults else initialCloudPlaceholders,
          activeStreamTargetId = episode.id,
        )
      prev.copy(
        detail = updatedDetail,
        activePlaybackDetail = updatedPlayback,
        upNextPreparedEpisodeId = null,
        upNextSourceResults = emptyList(),
        upNextSourcesLoading = false,
        upNextSourcesChecked = false,
      )
    }
    val effectivePreferredProvider =
      preferredStreamPref?.providerName?.takeIf { it.isNotBlank() }
        ?: lastUsedProviderByContentId[targetId]
    val altIds =
      buildAlternateStreamIds(
        targetItemId = targetId,
        streamId = episode.id,
        season = seasonNum,
        episode = episode.resolvedEpisodeNumber,
      )
    val specs =
      buildStreamSourceSpecs(
        cncManifestUrl = cncManifestUrl,
        vodAddons = vodAddons,
        type = type,
        streamId = episode.id,
        alternateStreamIds = altIds,
        title = showTitle,
        year = current.meta?.displayYear ?: current.item.year,
        season = seasonNum,
        episode = episode.resolvedEpisodeNumber,
      )
    val cacheKey =
      StreamCoordinator.cacheKey(
        type = type,
        id = episode.id,
        episode = episode.resolvedEpisodeNumber,
        addonCount = vodAddons.count { it.enabled },
        bridgeSourceCount = if (cncManifestUrl.isNotBlank()) 1 else 0,
        csInstalledCount = currentCsInstalledCount(),
      )
    val rankOpts = RankOpts(preferredQuality = activePreferredStreamQuality)
    val logoMap = buildAddonLogoMap(vodAddons)
    val cloudNames = buildCloudStreamProviderNameSet()

    activeSearchCacheKey = cacheKey
    detailStreamJob =
      viewModelScope.launch {
        val searchFlow = StreamCoordinator.search(key = cacheKey, sources = specs, opts = rankOpts)
        val collectorJob =
          launch {
            var lastEmitMs = 0L
            searchFlow
              .collect { snap ->
                val now = System.currentTimeMillis()
                if (!snap.done && snap.streams.isNotEmpty() && now - lastEmitMs < 180L) return@collect
                lastEmitMs = now
                val formattedPartial =
                  withContext(Dispatchers.Default) {
                    formatSourceResults(
                      episode.id,
                      mergeSearchSnapToSourceResults(snap, logoMap, cloudNames),
                    )
                  }
                _state.update { prev ->
                  prev.copy(
                    detail =
                      prev.detail?.let { d ->
                        if (d.item.id == targetId && d.activeStreamTargetId == episode.id) {
                          d.copy(isLoadingStreams = !snap.done, sourceResults = formattedPartial)
                        } else d
                      },
                    activePlaybackDetail =
                      prev.activePlaybackDetail?.let { pb ->
                        if (pb.item.id == targetId && pb.activeStreamTargetId == episode.id) {
                          pb.copy(isLoadingStreams = !snap.done, sourceResults = formattedPartial)
                        } else pb
                      },
                  )
                }
              }
          }

        val resolvedPair =
          StreamCoordinator.resolveFromSource(
            preferredAddon = effectivePreferredProvider,
            key = cacheKey,
            sources = specs,
            opts = rankOpts,
          )
        val snapNow = searchFlow.value
        val results =
          formatSourceResults(
            episode.id,
            if (snapNow.streams.isNotEmpty() || snapNow.sourceStatus.isNotEmpty()) {
              mergeSearchSnapToSourceResults(snapNow, logoMap, cloudNames)
            } else {
              convertUnifiedStreamsToSourceResults(resolvedPair?.second.orEmpty(), logoMap, cloudNames)
            },
          )
        val allResolved = results.flatMap { r -> r.streams.map { it.stream } }
        val chosenItem =
          resolvedPair?.first?.let { winner ->
            results.flatMap { it.streams }.firstOrNull { it.stream.url == winner.url }
          } ?: VodStreamParser.selectBestMatchingStream(results, preferredStreamPref)
        val first = chosenItem?.stream ?: allResolved.firstOrNull()
        if (first != null) {
          rememberLastUsedProvider(targetId, chosenItem?.sourceName)
          _state.update { prev ->
            prev.copy(
              detail =
                prev.detail?.let { d ->
                  if (d.item.id == targetId && d.activeStreamTargetId == episode.id) {
                    d.copy(
                      selectedSeason = seasonNum,
                      selectedEpisode = episode,
                      isLoadingStreams = !searchFlow.value.done,
                      sourceResults = results,
                    )
                  } else d
                },
              activePlaybackDetail =
                prev.activePlaybackDetail?.let { pb ->
                  if (pb.item.id == targetId && pb.activeStreamTargetId == episode.id) {
                    pb.copy(
                      selectedSeason = seasonNum,
                      selectedEpisode = episode,
                      isLoadingStreams = !searchFlow.value.done,
                      sourceResults = results,
                    )
                  } else pb
                },
            )
          }
          onStreamsReady(
            "$showTitle · S${seasonNum}E${episode.resolvedEpisodeNumber}",
            episode.displayTitle,
            posterUrl,
            first,
            allResolved,
            results,
            ContinueWatchingItem(
              id = current.item.id,
              type = type,
              name = showTitle,
              poster = posterUrl,
              background = backdropUrl,
              episodeId = episode.id,
              season = seasonNum,
              episode = episode.resolvedEpisodeNumber,
              episodeTitle = episode.displayTitle,
              progressFraction = 0.08f,
              streamUrl = first.url,
              streamHeaders = first.headers.takeIf { it.isNotEmpty() },
              providerName = chosenItem?.sourceName,
              quality = chosenItem?.qualityBadge,
              audioLanguage = chosenItem?.parsedDetails?.audioLanguages?.firstOrNull(),
            ),
          )
        } else {
          collectorJob.join()
          val finalResults =
            formatSourceResults(
              episode.id,
              mergeSearchSnapToSourceResults(searchFlow.value, logoMap, cloudNames),
            )
          val finalResolved = finalResults.flatMap { r -> r.streams.map { it.stream } }
          val finalChosen = VodStreamParser.selectBestMatchingStream(finalResults, preferredStreamPref)
          val finalFirst = finalChosen?.stream ?: finalResolved.firstOrNull()
          if (finalFirst != null) {
            onStreamsReady(
              "$showTitle · S${seasonNum}E${episode.resolvedEpisodeNumber}",
              episode.displayTitle,
              posterUrl,
              finalFirst,
              finalResolved,
              finalResults,
              ContinueWatchingItem(
                id = current.item.id,
                type = type,
                name = showTitle,
                poster = posterUrl,
                background = backdropUrl,
                episodeId = episode.id,
                season = seasonNum,
                episode = episode.resolvedEpisodeNumber,
                episodeTitle = episode.displayTitle,
                progressFraction = 0.08f,
                streamUrl = finalFirst.url,
                streamHeaders = finalFirst.headers.takeIf { it.isNotEmpty() },
                providerName = finalChosen?.sourceName,
                quality = finalChosen?.qualityBadge,
                audioLanguage = finalChosen?.parsedDetails?.audioLanguages?.firstOrNull(),
              ),
            )
          } else {
            _state.update { prev ->
              prev.copy(
                detail =
                  prev.detail?.let { d ->
                    if (d.item.id == targetId && d.activeStreamTargetId == episode.id) {
                      d.copy(isLoadingStreams = false, sourceResults = finalResults)
                    } else d
                  },
                activePlaybackDetail =
                  prev.activePlaybackDetail?.let { pb ->
                    if (pb.item.id == targetId && pb.activeStreamTargetId == episode.id) {
                      pb.copy(isLoadingStreams = false, sourceResults = finalResults)
                    } else pb
                  },
              )
            }
            onNoStreams()
          }
        }
      }
  }

  /**
   * Step 1 of two-step Up Next: loads all addon streams for the next episode in the background
   * WITHOUT altering `selectedEpisode` or jumping into playback yet.
   */
  fun preloadUpNextSources(
    episode: StremioVideo,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    preferredProviderName: String? = null,
  ) {
    val current = _state.value.detail ?: _state.value.activePlaybackDetail ?: return
    val type = current.meta?.type ?: current.item.type
    upNextPreloadJob?.cancel()
    _state.update {
      it.copy(
        upNextPreparedEpisodeId = episode.id,
        upNextSourceResults = emptyList(),
        upNextSourcesLoading = true,
        upNextSourcesChecked = false,
      )
    }
    upNextPreloadJob =
      viewModelScope.launch {
        val seasonNum = episode.season ?: current.selectedSeason
        val epNum = episode.resolvedEpisodeNumber
        val altIds =
          buildAlternateStreamIds(
            targetItemId = current.item.id,
            streamId = episode.id,
            season = seasonNum,
            episode = epNum,
          )
        val specs =
          buildStreamSourceSpecs(
            cncManifestUrl = cncManifestUrl,
            vodAddons = vodAddons,
            type = type,
            streamId = episode.id,
            alternateStreamIds = altIds,
            title = current.meta?.name?.ifBlank { current.item.name } ?: current.item.name,
            year = current.meta?.displayYear ?: current.item.year,
            season = seasonNum,
            episode = epNum,
          )
        val cacheKey =
          StreamCoordinator.cacheKey(
            type = type,
            id = episode.id,
            episode = epNum,
            addonCount = vodAddons.count { it.enabled },
            bridgeSourceCount = if (cncManifestUrl.isNotBlank()) 1 else 0,
            csInstalledCount = currentCsInstalledCount(),
          )
        val rankOpts = RankOpts(preferredQuality = activePreferredStreamQuality)
        val logoMap = buildAddonLogoMap(vodAddons)
        val cloudNames = buildCloudStreamProviderNameSet()

        // Warm preferred source first for instant episode hopping, then collect full search
        val fastHit =
          StreamCoordinator.resolveFromSource(
            preferredAddon = preferredProviderName,
            key = cacheKey,
            sources = specs,
            opts = rankOpts,
          )
        if (fastHit != null) {
          val partialFormatted =
            formatSourceResults(
              episode.id,
              convertUnifiedStreamsToSourceResults(fastHit.second, logoMap, cloudNames),
            )
          _state.update { prev ->
            if (prev.upNextPreparedEpisodeId == episode.id) {
              prev.copy(upNextSourceResults = partialFormatted, upNextSourcesLoading = true)
            } else prev
          }
        }
        val searchFlow = StreamCoordinator.search(key = cacheKey, sources = specs, opts = rankOpts)
        var lastEmitMs = 0L
        searchFlow
          .collect { snap ->
            val now = System.currentTimeMillis()
            if (!snap.done && now - lastEmitMs < 220L) return@collect
            lastEmitMs = now
            val formatted =
              withContext(Dispatchers.Default) {
                formatSourceResults(
                  episode.id,
                  convertUnifiedStreamsToSourceResults(snap.streams, logoMap, cloudNames),
                )
              }
            _state.update { prev ->
              if (prev.upNextPreparedEpisodeId == episode.id) {
                prev.copy(
                  upNextSourceResults = formatted,
                  upNextSourcesLoading = !snap.done,
                  upNextSourcesChecked = snap.done,
                )
              } else prev
            }
          }
      }
  }

  /**
   * Step 2 of two-step Up Next: launches playback using the preloaded sources and promotes
   * `selectedEpisode` cleanly right before starting ExoPlayer.
   */
  fun playPreloadedUpNextEpisode(
    episode: StremioVideo,
    preferredStreamPref: SeriesStreamPreference? = null,
    onStreamsReady: (
      title: String,
      subtitle: String,
      posterUrl: String?,
      stream: ResolvedStream,
      allStreams: List<ResolvedStream>,
      sourceResults: List<VodSourceResult>,
      continueWatching: ContinueWatchingItem,
    ) -> Unit,
    onNoStreams: () -> Unit = {},
  ) {
    val snapshot = _state.value
    val current = snapshot.detail ?: snapshot.activePlaybackDetail ?: return
    val results =
      if (snapshot.upNextPreparedEpisodeId == episode.id) snapshot.upNextSourceResults
      else emptyList()
    val allResolved = results.flatMap { r -> r.streams.map { it.stream } }
    val chosenItem = VodStreamParser.selectBestMatchingStream(results, preferredStreamPref)
    val first = chosenItem?.stream ?: allResolved.firstOrNull()
    if (first == null) {
      onNoStreams()
      return
    }
    val targetId = current.item.id
    val type = current.meta?.type ?: current.item.type
    val showTitle = current.meta?.name?.ifBlank { current.item.name } ?: current.item.name
    val posterUrl = current.meta?.poster ?: current.item.poster
    val backdropUrl = current.meta?.background ?: current.item.background ?: posterUrl
    val seasonNum = episode.season ?: current.selectedSeason
    _state.update { prev ->
      val updatedDetail =
        prev.detail?.let { d ->
          if (d.item.id == targetId) {
            d.copy(
              selectedSeason = seasonNum,
              selectedEpisode = episode,
              isLoadingStreams = false,
              sourceResults = results,
              activeStreamTargetId = episode.id,
            )
          } else d
        }
      val basePlayback =
        prev.activePlaybackDetail?.takeIf { it.item.id == targetId } ?: current
      val updatedPlayback =
        basePlayback.copy(
          selectedSeason = seasonNum,
          selectedEpisode = episode,
          isLoadingStreams = false,
          sourceResults = results,
          activeStreamTargetId = episode.id,
        )
      prev.copy(
        detail = updatedDetail,
        activePlaybackDetail = updatedPlayback,
        upNextPreparedEpisodeId = null,
        upNextSourceResults = emptyList(),
        upNextSourcesLoading = false,
        upNextSourcesChecked = false,
      )
    }
    onStreamsReady(
      "$showTitle · S${seasonNum}E${episode.resolvedEpisodeNumber}",
      episode.displayTitle,
      posterUrl,
      first,
      allResolved,
      results,
      ContinueWatchingItem(
        id = current.item.id,
        type = type,
        name = showTitle,
        poster = posterUrl,
        background = backdropUrl,
        episodeId = episode.id,
        season = seasonNum,
        episode = episode.resolvedEpisodeNumber,
        episodeTitle = episode.displayTitle,
        progressFraction = 0.08f,
        streamUrl = first.url,
        streamHeaders = first.headers.takeIf { it.isNotEmpty() },
        providerName = chosenItem?.sourceName,
        quality = chosenItem?.qualityBadge,
        audioLanguage = chosenItem?.parsedDetails?.audioLanguages?.firstOrNull(),
      ),
    )
  }

  fun clearUpNextPreload() {
    upNextPreloadJob?.cancel()
    _state.update {
      it.copy(
        upNextPreparedEpisodeId = null,
        upNextSourceResults = emptyList(),
        upNextSourcesLoading = false,
        upNextSourcesChecked = false,
      )
    }
  }

  private fun loadStreamsForTarget(
    type: String,
    streamId: String,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    title: String = "",
    year: String? = null,
    season: Int? = null,
    episode: Int? = null,
    preferredProviderName: String? = null,
    forceRefresh: Boolean = false,
  ) {
    val activeDetail = _state.value.detail ?: _state.value.activePlaybackDetail
    val activeItem = activeDetail?.item
    val resolvedTitle = title.ifBlank { activeDetail?.meta?.name?.ifBlank { activeItem?.name } ?: activeItem?.name.orEmpty() }
    val resolvedYear = year ?: activeDetail?.meta?.displayYear ?: activeItem?.year
    val targetItemId = activeItem?.id
    val effectivePreferred =
      preferredProviderName?.takeIf { it.isNotBlank() }
        ?: targetItemId?.let { lastUsedProviderByContentId[it] }
    val cacheKey =
      StreamCoordinator.cacheKey(
        type = type,
        id = streamId,
        episode = episode,
        addonCount = vodAddons.count { it.enabled },
        bridgeSourceCount = if (cncManifestUrl.isNotBlank()) 1 else 0,
        csInstalledCount = currentCsInstalledCount(),
      )
    // Join an already-running search for the exact same title+episode instead of cancelling and wiping state.
    if (!forceRefresh && activeSearchCacheKey == cacheKey && detailStreamJob?.isActive == true) {
      return
    }
    detailStreamJob?.cancel()
    activeSearchCacheKey = cacheKey
    val initialCloudPlaceholders = buildCloudStreamLoadingPlaceholders(type, streamId)
    _state.update { prev ->
      prev.copy(
        detail =
          prev.detail?.let { d ->
            if (d.item.id == targetItemId) {
              val keepExisting = d.activeStreamTargetId == streamId && d.sourceResults.isNotEmpty()
              d.copy(
                isLoadingStreams = true,
                sourceResults = if (keepExisting) d.sourceResults else initialCloudPlaceholders,
                activeStreamTargetId = streamId,
              )
            } else d
          },
        activePlaybackDetail =
          prev.activePlaybackDetail?.let { pb ->
            if (pb.item.id == targetItemId) {
              val keepExisting = pb.activeStreamTargetId == streamId && pb.sourceResults.isNotEmpty()
              pb.copy(
                isLoadingStreams = true,
                sourceResults = if (keepExisting) pb.sourceResults else initialCloudPlaceholders,
                activeStreamTargetId = streamId,
              )
            } else pb
          },
      )
    }
    detailStreamJob =
      viewModelScope.launch {
        val altIds =
          buildAlternateStreamIds(
            targetItemId = targetItemId,
            streamId = streamId,
            season = season,
            episode = episode,
          )
        val specs =
          buildStreamSourceSpecs(
            cncManifestUrl = cncManifestUrl,
            vodAddons = vodAddons,
            type = type,
            streamId = streamId,
            alternateStreamIds = altIds,
            title = resolvedTitle,
            year = resolvedYear,
            season = season,
            episode = episode,
          )
        val rankOpts = RankOpts(preferredQuality = activePreferredStreamQuality)
        val logoMap = buildAddonLogoMap(vodAddons)
        val cloudNames = buildCloudStreamProviderNameSet()
        val searchFlow =
          StreamCoordinator.search(
            key = cacheKey,
            sources = specs,
            opts = rankOpts,
            forceRefresh = forceRefresh,
          )
        var lastEmitMs = 0L
        searchFlow
          .collect { snap ->
            val now = System.currentTimeMillis()
            if (!snap.done && snap.streams.isNotEmpty() && now - lastEmitMs < 180L) return@collect
            lastEmitMs = now
            val formatted =
              withContext(Dispatchers.Default) {
                formatSourceResults(
                  streamId,
                  mergeSearchSnapToSourceResults(snap, logoMap, cloudNames),
                )
              }
            _state.update { prev ->
              prev.copy(
                detail =
                  prev.detail?.let { d ->
                    if (d.item.id == targetItemId && d.activeStreamTargetId == streamId) {
                      d.copy(isLoadingStreams = !snap.done, sourceResults = formatted)
                    } else d
                  },
                activePlaybackDetail =
                  prev.activePlaybackDetail?.let { pb ->
                    if (pb.item.id == targetItemId && pb.activeStreamTargetId == streamId) {
                      pb.copy(isLoadingStreams = !snap.done, sourceResults = formatted)
                    } else pb
                  },
              )
            }
          }
      }
  }

  fun prefetchForDetail(
    item: VodCatalogItem,
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    preferredQuality: Int = activePreferredStreamQuality,
  ) {
    if (!item.type.equals("movie", ignoreCase = true)) return
    val altIds =
      buildAlternateStreamIds(
        targetItemId = item.id,
        streamId = item.id,
        season = null,
        episode = null,
      )
    val specs =
      buildStreamSourceSpecs(
        cncManifestUrl = cncManifestUrl,
        vodAddons = vodAddons,
        type = item.type,
        streamId = item.id,
        alternateStreamIds = altIds,
        title = item.name,
        year = item.year,
        season = null,
        episode = null,
      )
    val cacheKey =
      StreamCoordinator.cacheKey(
        type = item.type,
        id = item.id,
        episode = null,
        addonCount = vodAddons.count { it.enabled },
        bridgeSourceCount = if (cncManifestUrl.isNotBlank()) 1 else 0,
        csInstalledCount = currentCsInstalledCount(),
      )
    StreamCoordinator.prefetchForDetail(
      key = cacheKey,
      sources = specs,
      opts = RankOpts(preferredQuality = preferredQuality),
    )
  }

  private fun buildAlternateStreamIds(
    targetItemId: String?,
    streamId: String,
    season: Int?,
    episode: Int?,
  ): List<String> =
    buildList {
      targetItemId?.let { id ->
        alternateStreamIdsByContentId[id]?.let(::addAll)
      }
      alternateStreamIdsByContentId[streamId]?.let(::addAll)
      if (streamId.contains(':') && season != null && episode != null) {
        val baseId = streamId.substringBefore(':')
        alternateStreamIdsByContentId[baseId]?.forEach { altBase ->
          add("$altBase:$season:$episode")
        }
      }
    }.distinct().filterNot { it.equals(streamId, ignoreCase = true) }

  private fun buildAddonLogoMap(vodAddons: List<VodAddonConfig>): Map<String, String> {
    val map = HashMap<String, String>()
    vodAddons.forEach { addon ->
      val logo = addon.effectiveLogoUrl()?.takeIf { it.isNotBlank() } ?: return@forEach
      val cleanName = VodStreamParser.stripEmojisAndSymbols(addon.name).ifBlank { addon.name }
      map[cleanName] = logo
      map[addon.name] = logo
    }
    return map
  }

  private fun currentCsInstalledCount(): Int {
    val ctx = appCacheContext ?: CloudStreamApp.getContext() ?: return 0
    return runCatching { CsHost.listInstalled(ctx).size }.getOrDefault(0)
  }

  private fun buildCloudStreamProviderNameSet(): Set<String> {
    val names = HashSet<String>()
    val manager = CloudStreamPluginManager.getInstanceOrNull()
    activeCloudStreamExtensions.filter { it.installed && it.enabled }.forEach { ext ->
      names.add(ext.name.lowercase())
      names.add(CsResolver.healthKey(ext.name).lowercase())
      manager?.getLoadedProviderNamesFor(ext.id).orEmpty().forEach {
        names.add(it.lowercase())
        names.add(CsResolver.healthKey(it).lowercase())
      }
    }
    val ctx = appCacheContext ?: CloudStreamApp.getContext()
    if (ctx != null) {
      runCatching {
        CsHost.get(ctx).apis().forEach { api ->
          names.add(api.name.lowercase())
          names.add(CsResolver.healthKey(api.name).lowercase())
        }
      }
    }
    return names
  }

  private fun buildStreamSourceSpecs(
    cncManifestUrl: String,
    vodAddons: List<VodAddonConfig>,
    type: String,
    streamId: String,
    alternateStreamIds: List<String>,
    title: String,
    year: String?,
    season: Int?,
    episode: Int?,
  ): List<StreamSourceSpec> {
    val specs = mutableListOf<StreamSourceSpec>()
    val seenManifests = HashSet<String>()
    val cleanCnc = cncManifestUrl.trim()
    if (
      (cleanCnc.startsWith("http://", true) || cleanCnc.startsWith("https://", true)) &&
      !CncVerseDefaults.isPortalUrlMissingProfile(cleanCnc)
    ) {
      val normCnc = client.normalizeManifestUrl(cleanCnc)
      if (seenManifests.add(normCnc.lowercase())) {
        specs.add(
          StreamSourceSpec(
            addonKey = "CNCVerse · Bridge",
            isBridge = true,
            supports = { true },
            fetcher = {
              client.cncVerseBridgeStreamFlow(
                cncManifestUrl = normCnc,
                type = type,
                streamId = streamId,
                alternateStreamIds = alternateStreamIds,
              )
            },
          )
        )
      }
    }

    vodAddons.filter { it.enabled }.forEach { addon ->
      val norm = client.normalizeManifestUrl(addon.manifestUrl)
      if (norm.isBlank() || !seenManifests.add(norm.lowercase())) return@forEach
      val cleanName = VodStreamParser.stripEmojisAndSymbols(addon.name).ifBlank { addon.name.ifBlank { "Stremio Addon" } }
      val logoUrl = addon.effectiveLogoUrl()
      specs.add(
        StreamSourceSpec(
          addonKey = cleanName,
          isBridge = false,
          supports = { client.supportsResource(norm, "stream", type, streamId) },
          fetcher = {
            client.streamFlowForAddon(
              addonName = cleanName,
              manifestOrBaseUrl = norm,
              type = type,
              streamId = streamId,
              sourceLogoUrl = logoUrl,
              alternateStreamIds = alternateStreamIds,
            )
          },
        )
      )
    }

    val csCtx = appCacheContext ?: CloudStreamApp.getContext()
    val csInstalled = csCtx?.let { runCatching { CsHost.listInstalled(it) }.getOrDefault(emptyList()) }.orEmpty()
    if (csCtx != null && csInstalled.isNotEmpty()) {
      val kind = resolveCsKind(type, streamId)
      val isAnime = isAnimeTitleForCs(type, streamId)
      val parsedSe = CsResolver.seasonEpisodeOf(streamId)
      val csQuery =
        CsQuery(
          name = CsResolver.cleanQueryTitle(title),
          year = year?.take(4)?.toIntOrNull(),
          kind = kind,
          season = season ?: parsedSe?.first ?: 1,
          episode = episode ?: parsedSe?.second ?: 1,
          isAnime = isAnime,
        )
      val csHost = CsHost.get(csCtx)
      val csLogoByKey = buildCloudStreamLogoMap()
      specs.add(
        StreamSourceSpec(
          addonKey = "CloudStream",
          isBridge = false,
          isCloudStream = true,
          supports = { csQuery.name.isNotBlank() },
          fetcher = { CsResolver.streams(csHost, csQuery, iconByKey = csLogoByKey) },
          reportedFetcher = { onStatus -> CsResolver.streams(csHost, csQuery, onStatus, iconByKey = csLogoByKey) },
        )
      )
    }

    val csInstalledNames =
      csInstalled.map { it.internalName.lowercase() }.toSet()
    val manager = CloudStreamPluginManager.getInstanceOrNull()
    val listedActive = activeCloudStreamExtensions.filter { it.installed && it.enabled }
    val unlistedLoaded = manager?.resolveUnlistedLoadedExtensions(activeCloudStreamExtensions).orEmpty()
    val combinedCs =
      (listedActive + unlistedLoaded)
        .distinctBy { it.id }
        .filterNot { ext ->
          val internal = ext.internalName.ifBlank { ext.name }.lowercase()
          internal in csInstalledNames || ext.name.lowercase() in csInstalledNames
        }
    if (manager != null) {
      combinedCs.forEach { ext ->
        specs.add(
          StreamSourceSpec(
            addonKey = ext.name,
            isBridge = false,
            supports = { true },
            fetcher = {
              flow {
                val res =
                  manager.queryStreamsForExtension(
                    extension = ext,
                    title = title,
                    year = year,
                    type = type,
                    streamId = streamId,
                    season = season,
                    episode = episode,
                  )
                val unified =
                  res.streams.map { vsi ->
                    vsi.stream.toUnifiedStream(fallbackAddon = res.sourceName).copy(
                      sourceLogoUrl = res.sourceLogoUrl ?: vsi.sourceLogoUrl,
                    )
                  }
                if (unified.isNotEmpty()) emit(unified)
              }
            },
          )
        )
      }
    }
    return specs
  }

  private fun isAnimeTitleForCs(type: String, streamId: String): Boolean {
    val lowerId = streamId.trim().lowercase()
    if (
      type.equals("anime", ignoreCase = true) ||
        lowerId.startsWith("kitsu:") ||
        lowerId.startsWith("mal:") ||
        lowerId.startsWith("anilist:")
    ) {
      return true
    }
    val detail = _state.value.detail ?: _state.value.activePlaybackDetail
    val genres = detail?.meta?.genres.orEmpty()
    return genres.any { it.equals("anime", ignoreCase = true) }
  }

  private fun buildCloudStreamLogoMap(): Map<String, String> {
    val map = HashMap<String, String>()
    val extLogoByInternal = HashMap<String, String>()
    activeCloudStreamExtensions.forEach { ext ->
      val logo = ext.iconUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
      val lowerName = ext.name.trim().lowercase()
      if (lowerName.isNotEmpty()) {
        map[lowerName] = logo
        map[CsResolver.healthKey(ext.name).lowercase()] = logo
      }
      val lowerInternal = ext.internalName.trim().lowercase()
      if (lowerInternal.isNotEmpty()) {
        extLogoByInternal[lowerInternal] = logo
        map[lowerInternal] = logo
        map[CsResolver.healthKey(ext.internalName).lowercase()] = logo
      }
    }
    val ctx = appCacheContext ?: CloudStreamApp.getContext()
    if (ctx != null) {
      runCatching {
        CsHost.get(ctx).apis().forEach { api ->
          val apiLower = api.name.trim().lowercase()
          val healthLower = CsResolver.healthKey(api.name).lowercase()
          val internalFromPlugin = api.sourcePlugin?.substringBefore('@')?.trim()?.lowercase()
          val resolved =
            map[apiLower]
              ?: internalFromPlugin?.let { extLogoByInternal[it] }
              ?: CsResolver.faviconUrlFor(api.mainUrl)
          if (!resolved.isNullOrBlank()) {
            if (apiLower.isNotEmpty()) map.putIfAbsent(apiLower, resolved)
            map.putIfAbsent(healthLower, resolved)
          }
        }
      }
    }
    return map
  }

  private fun resolveCsKind(type: String, streamId: String): String {
    val lowerId = streamId.trim().lowercase()
    val isAnime =
      type.equals("anime", ignoreCase = true) ||
        lowerId.startsWith("kitsu:") ||
        lowerId.startsWith("mal:") ||
        lowerId.startsWith("anilist:")
    return when {
      type.equals("movie", ignoreCase = true) -> "movie"
      isAnime -> "anime"
      else -> "series"
    }
  }

  private fun mergeSearchSnapToSourceResults(
    snap: SearchSnap,
    addonLogosByKey: Map<String, String>,
    cloudProviderNamesLower: Set<String>,
  ): List<VodSourceResult> {
    if (snap.streamsBySource.isEmpty() && snap.sourceStatus.isEmpty()) {
      return convertUnifiedStreamsToSourceResults(snap.streams, addonLogosByKey, cloudProviderNamesLower)
    }
    val csLogoByKey = buildCloudStreamLogoMap()
    val allKeys = LinkedHashSet<String>()
    allKeys.addAll(snap.streamsBySource.keys)
    allKeys.addAll(snap.sourceStatus.keys)
    // Skip aggregate placeholder keys when concrete provider keys exist.
    allKeys.remove("CloudStream")
    if (snap.streamsBySource.keys.any { it.startsWith("CNCVerse Bridge", ignoreCase = true) }) {
      allKeys.remove("CNCVerse · Bridge")
    }

    val results = ArrayList<VodSourceResult>(allKeys.size)
    for (sourceName in allKeys) {
      val list = snap.streamsBySource[sourceName].orEmpty()
      val status = snap.sourceStatus[sourceName]
      val logoUrl =
        list.firstNotNullOfOrNull { it.sourceLogoUrl?.takeIf { url -> url.isNotBlank() } }
          ?: addonLogosByKey[sourceName]
          ?: csLogoByKey[sourceName.lowercase()]
      val isCloud =
        sourceName.startsWith(CsResolver.ADDON_PREFIX) ||
          cloudProviderNamesLower.contains(sourceName.lowercase())
      val items =
        list.map { s ->
          val resolved =
            ResolvedStream(
              label = s.name.ifBlank { sourceName },
              subtitle = s.title,
              url = s.url,
              headers = s.headers,
              addonKey = sourceName,
              subtitles = s.subtitles,
              quality = s.quality,
              torrent = s.torrent,
              fileIdx = s.fileIdx,
              external = s.external,
              bingeGroup = s.bingeGroup,
            )
          if (isCloud) {
            val rawQualityBadge =
              when {
                s.quality >= 2160 -> "4K"
                s.quality >= 1440 -> "1440p"
                s.quality >= 1080 -> "1080p"
                s.quality >= 720 -> "720p"
                s.quality >= 480 -> "480p"
                s.quality > 0 -> "${s.quality}p"
                else -> "Auto"
              }
            val rawFormat =
              when {
                s.torrent || s.url.startsWith("magnet:", ignoreCase = true) -> "Torrent"
                s.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                  s.title.contains("HLS", ignoreCase = true) -> "HLS"
                s.url.substringBefore('?').endsWith(".mpd", ignoreCase = true) ||
                  s.title.contains("DASH", ignoreCase = true) -> "DASH"
                else -> "HTTP"
              }
            VodStreamItem(
              sourceName = sourceName,
              title = s.title.ifBlank { s.name.ifBlank { sourceName } },
              qualityBadge = rawQualityBadge,
              formatLabel = rawFormat,
              stream = resolved,
              sourceLogoUrl = s.sourceLogoUrl ?: logoUrl,
              parsedDetails = null,
            )
          } else {
            val parsed =
              runCatching { VodStreamParser.parseStreamDetails(resolved, sourceName) }
                .getOrElse {
                  com.example.data.addon.ParsedStreamDetails(
                    baseTitle = s.name.ifBlank { sourceName },
                    resolutionBadge = "Auto",
                    resolutionRank = 0,
                    providerName = sourceName,
                  )
                }
            val qualityBadge =
              when {
                s.quality >= 2160 -> "4K"
                s.quality >= 1440 -> "1440p"
                s.quality >= 1080 -> "1080p"
                s.quality >= 720 -> "720p"
                s.quality >= 480 -> "480p"
                s.quality > 0 -> "${s.quality}p"
                else -> parsed.resolutionBadge.ifBlank { "Auto" }
              }
            VodStreamItem(
              sourceName = sourceName,
              title = parsed.baseTitle.ifBlank { s.name.ifBlank { sourceName } },
              qualityBadge = qualityBadge,
              formatLabel = parsed.codecBadge ?: parsed.hdrBadge ?: "HTTP",
              stream = resolved,
              sourceLogoUrl = s.sourceLogoUrl ?: logoUrl,
              parsedDetails = parsed,
            )
          }
        }
      val isLoading =
        items.isEmpty() && !snap.done && (status == null || status is SourceFetchStatus.Loading)
      val errText =
        if (items.isEmpty()) {
          when (status) {
            is SourceFetchStatus.Error -> status.reason
            is SourceFetchStatus.Empty -> status.reason
            else -> null
          }
        } else null
      results.add(
        VodSourceResult(
          sourceName = sourceName,
          streams = items,
          sourceLogoUrl = logoUrl,
          isCloudStream = isCloud,
          isLoading = isLoading,
          error = errText,
        )
      )
    }
    return results.sortedWith(
      compareByDescending<VodSourceResult> { it.streams.isNotEmpty() }
        .thenByDescending { it.isLoading }
        .thenByDescending { it.isCloudStream }
    )
  }

  private fun convertUnifiedStreamsToSourceResults(
    streams: List<Stream>,
    addonLogosByKey: Map<String, String>,
    cloudProviderNamesLower: Set<String>,
  ): List<VodSourceResult> {
    if (streams.isEmpty()) return emptyList()
    val csLogoByKey = buildCloudStreamLogoMap()
    val grouped = LinkedHashMap<String, MutableList<Stream>>()
    for (s in streams) {
      val key = s.addon.ifBlank { "Stream" }
      grouped.getOrPut(key) { mutableListOf() }.add(s)
    }
    return grouped.map { (sourceName, list) ->
      val logoUrl =
        list.firstNotNullOfOrNull { it.sourceLogoUrl?.takeIf { url -> url.isNotBlank() } }
          ?: addonLogosByKey[sourceName]
          ?: csLogoByKey[sourceName.lowercase()]
      val isCloud =
        sourceName.startsWith(CsResolver.ADDON_PREFIX) ||
          cloudProviderNamesLower.contains(sourceName.lowercase())
      val items =
        list.map { s ->
          val resolved =
            ResolvedStream(
              label = s.name.ifBlank { sourceName },
              subtitle = s.title,
              url = s.url,
              headers = s.headers,
              addonKey = sourceName,
              subtitles = s.subtitles,
              quality = s.quality,
              torrent = s.torrent,
              fileIdx = s.fileIdx,
              external = s.external,
              bingeGroup = s.bingeGroup,
            )
          if (isCloud) {
            val rawQualityBadge =
              when {
                s.quality >= 2160 -> "4K"
                s.quality >= 1440 -> "1440p"
                s.quality >= 1080 -> "1080p"
                s.quality >= 720 -> "720p"
                s.quality >= 480 -> "480p"
                s.quality > 0 -> "${s.quality}p"
                else -> "Auto"
              }
            val rawFormat =
              when {
                s.torrent || s.url.startsWith("magnet:", ignoreCase = true) -> "Torrent"
                s.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                  s.title.contains("HLS", ignoreCase = true) -> "HLS"
                s.url.substringBefore('?').endsWith(".mpd", ignoreCase = true) ||
                  s.title.contains("DASH", ignoreCase = true) -> "DASH"
                else -> "HTTP"
              }
            VodStreamItem(
              sourceName = sourceName,
              title = s.title.ifBlank { s.name.ifBlank { sourceName } },
              qualityBadge = rawQualityBadge,
              formatLabel = rawFormat,
              stream = resolved,
              sourceLogoUrl = s.sourceLogoUrl ?: logoUrl,
              parsedDetails = null,
            )
          } else {
            val parsed =
              runCatching { VodStreamParser.parseStreamDetails(resolved, sourceName) }
                .getOrElse {
                  com.example.data.addon.ParsedStreamDetails(
                    baseTitle = s.name.ifBlank { sourceName },
                    resolutionBadge = "Auto",
                    resolutionRank = 0,
                    providerName = sourceName,
                  )
                }
            val qualityBadge =
              when {
                s.quality >= 2160 -> "4K"
                s.quality >= 1440 -> "1440p"
                s.quality >= 1080 -> "1080p"
                s.quality >= 720 -> "720p"
                s.quality >= 480 -> "480p"
                s.quality > 0 -> "${s.quality}p"
                else -> parsed.resolutionBadge.ifBlank { "Auto" }
              }
            VodStreamItem(
              sourceName = sourceName,
              title = parsed.baseTitle.ifBlank { s.name.ifBlank { sourceName } },
              qualityBadge = qualityBadge,
              formatLabel = parsed.codecBadge ?: parsed.hdrBadge ?: "HTTP",
              stream = resolved,
              sourceLogoUrl = s.sourceLogoUrl ?: logoUrl,
              parsedDetails = parsed,
            )
          }
        }
      VodSourceResult(
        sourceName = sourceName,
        streams = items,
        sourceLogoUrl = logoUrl,
        isCloudStream = isCloud,
        isLoading = false,
      )
    }
  }

  fun consumeAutoOpenSources() {
    _state.update { prev ->
      val current = prev.detail ?: return@update prev
      if (!current.autoOpenSources) return@update prev
      prev.copy(detail = current.copy(autoOpenSources = false))
    }
  }

  fun resetForProfileSwitch(
    tmdbApiKey: String,
    addons: List<VodAddonConfig>,
    homeFeedRows: List<HomeFeedRowPref>,
    heroCatalogId: String,
    interests: List<com.example.data.model.ProfileContentInterest>,
  ) {
    homeFeedJob?.cancel()
    watchJob?.cancel()
    searchJob?.cancel()
    detailMetaJob?.cancel()
    detailStreamJob?.cancel()
    detailCastJob?.cancel()
    castMemberJob?.cancel()
    upNextPreloadJob?.cancel()
    tmdbReenrichJob?.cancel()
    seasonStillsJob?.cancel()
    homeLoadedOnce = false
    watchCategoryManuallySelected = false
    activeTmdbApiKey = tmdbApiKey.trim()
    tmdbService.clearCaches()
    rawHomeFeedCatalogs = emptyMap()
    rawWatchCategorizedRows = emptyMap()
    rawWatchCatalogs = emptyMap()
    rawMovieSearchResults = emptyList()
    rawSeriesSearchResults = emptyList()
    rawMetaByKey.clear()
    _state.value = VodUiState()
    applyPreferredWatchCategoryFromInterests(interests = interests, force = true)
    ensureHomeLoaded(
      addons = addons,
      homeFeedRows = homeFeedRows,
      heroCatalogId = heroCatalogId,
      force = true,
    )
  }

  fun openCastMember(
    member: VodCastMember,
    vodAddons: List<VodAddonConfig>,
  ) {
    castMemberJob?.cancel()
    _state.update {
      it.copy(
        castDetail = VodCastDetailState(
          member = member,
          isLoading = true,
          visibleCreditsCount = 20,
        )
      )
    }
    val curKey = activeTmdbApiKey
    castMemberJob =
      viewModelScope.launch {
        val tmdbResult =
          if (curKey.isNotBlank()) {
            runCatching { tmdbService.fetchPersonDetail(curKey, member) }.getOrNull()
          } else {
            null
          }
        val personDetail =
          if (tmdbResult != null && (tmdbResult.credits.isNotEmpty() || !tmdbResult.biography.isNullOrBlank())) {
            tmdbResult
          } else {
            runCatching { client.fetchFallbackCastPersonDetail(member, vodAddons) }
              .getOrDefault(
                VodCastPersonDetail(
                  name = member.name,
                  role = member.role,
                  photoUrl = member.photoUrl,
                )
              )
          }
        _state.update { prev ->
          val curCast = prev.castDetail ?: return@update prev
          if (curCast.member.name != member.name) return@update prev
          prev.copy(
            castDetail =
              curCast.copy(
                detail = personDetail,
                isLoading = false,
                error = null,
              )
          )
        }
      }
  }

  fun loadMoreCastCredits() {
    _state.update { prev ->
      val cur = prev.castDetail ?: return@update prev
      val total = cur.detail?.credits?.size ?: cur.visibleCreditsCount
      prev.copy(
        castDetail = cur.copy(visibleCreditsCount = (cur.visibleCreditsCount + 20).coerceAtMost(total))
      )
    }
  }

  fun openProductionOrPlatform(entity: TmdbProductionEntity) {
    entityBrowserJob?.cancel()
    _state.update {
      it.copy(
        entityBrowser =
          TmdbEntityBrowserState(
            entity = entity,
            items = emptyList(),
            isLoading = true,
            error = null,
          )
      )
    }
    val curKey = activeTmdbApiKey
    if (curKey.isBlank()) {
      _state.update {
        it.copy(
          entityBrowser =
            TmdbEntityBrowserState(
              entity = entity,
              items = emptyList(),
              isLoading = false,
              error = "Add a TMDB API key in Settings -> Addons & Sources to browse ${entity.name} titles.",
            )
        )
      }
      return
    }
    entityBrowserJob =
      viewModelScope.launch {
        val items =
          runCatching { tmdbService.fetchEntityTitles(curKey, entity, limit = 30) }
            .getOrDefault(emptyList())
        _state.update { prev ->
          val cur = prev.entityBrowser ?: return@update prev
          if (cur.entity.id != entity.id) return@update prev
          prev.copy(
            entityBrowser =
              cur.copy(
                items = items,
                isLoading = false,
                error = if (items.isEmpty()) "No titles found for ${entity.name}" else null,
              )
          )
        }
      }
  }

  private fun buildCloudStreamLoadingPlaceholders(type: String, streamId: String): List<VodSourceResult> {
    val kind = resolveCsKind(type, streamId)
    val isAnime = isAnimeTitleForCs(type, streamId)
    val ctx = appCacheContext ?: CloudStreamApp.getContext()
    if (ctx != null) {
      val matchingApis = runCatching { CsResolver.matchingApis(CsHost.get(ctx), kind, isAnime) }.getOrDefault(emptyList())
      if (matchingApis.isNotEmpty()) {
        val csLogoByKey = buildCloudStreamLogoMap()
        return matchingApis.map { api ->
          VodSourceResult(
            sourceName = CsResolver.healthKey(api.name),
            sourceLogoUrl = CsResolver.resolveIconUrl(api, csLogoByKey),
            streams = emptyList(),
            isCloudStream = true,
            isLoading = true,
          )
        }
      }
    }
    val manager = CloudStreamPluginManager.getInstanceOrNull()
    val listedActive = activeCloudStreamExtensions.filter { it.installed && it.enabled }
    val unlistedLoaded = manager?.resolveUnlistedLoadedExtensions(activeCloudStreamExtensions).orEmpty()
    val combined = (listedActive + unlistedLoaded).distinctBy { it.id }
    val seen = LinkedHashSet<String>()
    val placeholders = mutableListOf<VodSourceResult>()
    for (ext in combined) {
      // Only show placeholders for extensions matching the current title kind.
      val types = ext.tvTypes
      val matches =
        if (types.isEmpty()) kind == "movie" || kind == "series"
        else when (kind) {
          "movie" -> types.any { it in setOf("Movie", "AnimeMovie", "Cartoon", "Documentary", "Others") }
          "anime" -> types.any { it in setOf("Anime", "OVA", "AnimeMovie") }
          else -> types.any { it in setOf("TvSeries", "Cartoon", "Anime", "OVA", "AsianDrama", "Documentary", "Others") }
        }
      if (!matches) continue
      val names =
        manager?.getLoadedProviderNamesFor(ext.id).orEmpty().ifEmpty { listOf(ext.name) }
      for (providerName in names) {
        if (seen.add(providerName.trim().lowercase())) {
          placeholders.add(
            VodSourceResult(
              sourceName = providerName,
              sourceLogoUrl = ext.iconUrl,
              streams = emptyList(),
              isCloudStream = true,
              isLoading = true,
            )
          )
        }
      }
    }
    return placeholders
  }

  fun openCloudStreamCatalog(extension: CloudStreamExtension) {
    cloudStreamCatalogJob?.cancel()
    _state.update {
      it.copy(
        cloudStreamCatalogBrowser =
          CloudStreamCatalogBrowserState(
            extension = extension,
            sections = emptyList(),
            isLoading = true,
            error = null,
          )
      )
    }
    cloudStreamCatalogJob =
      viewModelScope.launch {
        val manager = CloudStreamPluginManager.getInstanceOrNull()
        val catalogResult =
          manager?.fetchCatalogForExtension(extension)
            ?: Result.failure(IllegalStateException("CloudStream runtime unavailable."))
        val sections = catalogResult.getOrElse { emptyList() }
        val errorMessage =
          catalogResult.exceptionOrNull()?.localizedMessage?.takeIf { it.isNotBlank() }
            ?: if (sections.isEmpty()) "No catalog items returned by ${extension.name}." else null
        _state.update { prev ->
          val cur = prev.cloudStreamCatalogBrowser ?: return@update prev
          if (cur.extension.id != extension.id) return@update prev
          prev.copy(
            cloudStreamCatalogBrowser =
              cur.copy(
                sections = sections,
                isLoading = false,
                error = errorMessage,
              )
          )
        }
      }
  }

  fun closeCloudStreamCatalog() {
    cloudStreamCatalogJob?.cancel()
    _state.update { it.copy(cloudStreamCatalogBrowser = null) }
  }

  fun cacheCloudStreamHomeRowToggle(extension: CloudStreamExtension, section: Cs3CatalogSection, nowChecked: Boolean) {
    val rowKey = "${extension.id}::${section.title.lowercase()}"
    if (nowChecked) {
      cloudStreamHomeRowCache[rowKey] = section.items
    }
    _state.update { prev ->
      val current = prev.cloudStreamHomeRows.toMutableList()
      if (nowChecked) {
        if (current.none { it.key == rowKey }) {
          current.add(
            CloudStreamHomeRow(
              key = rowKey,
              extensionId = extension.id,
              extensionName = extension.name,
              sectionTitle = section.title,
              items = section.items,
            )
          )
        }
      } else {
        current.removeAll { it.key == rowKey }
      }
      prev.copy(cloudStreamHomeRows = current)
    }
  }

  fun syncCloudStreamHomeRows(extensions: List<CloudStreamExtension>) {
    val desiredSpecs =
      extensions
        .filter { it.installed && it.enabled && it.homeCatalogSections.isNotEmpty() }
        .flatMap { ext ->
          ext.homeCatalogSections.map { secTitle ->
            Triple("${ext.id}::${secTitle.lowercase()}", ext, secTitle)
          }
        }
    if (desiredSpecs.isEmpty()) {
      cloudStreamHomeRowsJob?.cancel()
      _state.update { prev ->
        if (prev.cloudStreamHomeRows.isEmpty()) prev else prev.copy(cloudStreamHomeRows = emptyList())
      }
      return
    }
    val immediateRows =
      desiredSpecs.mapNotNull { (key, ext, secTitle) ->
        val cached = cloudStreamHomeRowCache[key] ?: return@mapNotNull null
        if (cached.isEmpty()) null
        else CloudStreamHomeRow(key, ext.id, ext.name, secTitle, cached)
      }
    _state.update { it.copy(cloudStreamHomeRows = immediateRows) }

    val missingExts =
      desiredSpecs
        .filter { (key, _, _) -> cloudStreamHomeRowCache[key].isNullOrEmpty() }
        .map { it.second }
        .distinctBy { it.id }
    if (missingExts.isEmpty()) return

    cloudStreamHomeRowsJob?.cancel()
    cloudStreamHomeRowsJob =
      viewModelScope.launch(Dispatchers.IO) {
        val manager = CloudStreamPluginManager.getInstanceOrNull() ?: return@launch
        for (ext in missingExts) {
          val fetched =
            runCatching {
              withTimeoutOrNull(5_000L) {
                manager.fetchCatalogForExtension(ext)
              }?.getOrElse { emptyList() }.orEmpty()
            }.getOrDefault(emptyList())
          fetched.forEach { sec ->
            cloudStreamHomeRowCache["${ext.id}::${sec.title.lowercase()}"] = sec.items
          }
        }
        val rebuilt =
          desiredSpecs.mapNotNull { (key, ext, secTitle) ->
            val items = cloudStreamHomeRowCache[key] ?: return@mapNotNull null
            if (items.isEmpty()) null
            else CloudStreamHomeRow(key, ext.id, ext.name, secTitle, items)
          }
        _state.update { it.copy(cloudStreamHomeRows = rebuilt) }
      }
  }

  fun closeEntityBrowser() {
    entityBrowserJob?.cancel()
    _state.update { it.copy(entityBrowser = null) }
  }

  fun closeCastDetail() {
    castMemberJob?.cancel()
    _state.update { it.copy(castDetail = null) }
  }

  fun closeDetail() {
    val closingId = _state.value.detail?.item?.id
    val playingId = _state.value.activePlaybackDetail?.item?.id
    if (closingId == null || closingId != playingId) {
      detailMetaJob?.cancel()
      detailStreamJob?.cancel()
      detailCastJob?.cancel()
      seasonStillsJob?.cancel()
    }
    _state.update { it.copy(detail = null) }
  }
}
