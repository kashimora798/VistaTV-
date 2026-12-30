package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cs.Cloudstream
import com.example.cs.CsHost
import com.example.cs.CsPlugin
import com.example.cs.CsRepoFetchResult
import com.example.data.addon.AddonConnectionState
import com.example.data.addon.CinemetaDefaults
import com.example.data.addon.CloudStreamClient
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.CloudStreamPluginManager
import com.example.data.addon.CloudStreamRepo
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.SeriesStreamPreference
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioVideo
import com.example.data.addon.TmdbConnectionStatus
import com.example.data.addon.TmdbMetadataService
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey
import com.example.data.local.NovaTvDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.model.AccentColorOption
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.AudioTrackOption
import com.example.data.model.BarSurfaceStyle
import com.example.data.model.CatalogRowStyle
import com.example.data.model.CatalogSizeOption
import com.example.data.model.Channel
import com.example.data.model.ChannelSourceType
import com.example.data.model.EpgProgram
import com.example.data.model.HomeHeroStyle
import com.example.data.model.NavBarStyle
import com.example.data.model.PlaylistSource
import com.example.data.model.ProgressBarColorMode
import com.example.data.model.ProgressBarKnobStyle
import com.example.data.model.ProgressBarRightTimeMode
import com.example.data.model.ProgressBarStyle
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoAspectMode
import com.example.data.model.VideoTrackOption
import com.example.data.model.ViewLayoutMode
import com.example.data.model.VistaUserProfile
import com.example.data.model.VistaVaultBackup
import com.example.data.model.VistaVaultSerializer
import com.example.data.model.ProfilePhotoStorage
import com.example.data.model.effectiveCategory
import com.example.data.parser.EpgConnectionState
import com.example.data.parser.EpgSyncResult
import com.example.data.parser.UniversalChannelCategorizer
import com.example.data.repository.AddonSyncResult
import com.example.data.repository.SyncResult
import com.example.data.repository.TvRepository
import com.example.ui.player.PlaybackNet
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

enum class AppTab(val label: String) {
  HOME("Home"),
  LIVE_TV("Live TV"),
  WATCH("Watch"),
  LIBRARY("Library"),
  DOWNLOADS("Downloads"),
  GUIDE("Guide"),
  SEARCH("Search"),
  SETTINGS("Settings"),
  MORE("More");

  companion object {
    val DEFAULT_BAR_TABS: List<AppTab> = listOf(HOME, LIVE_TV, WATCH)
    val OPTIONAL_BAR_TABS: List<AppTab> = listOf(LIBRARY, DOWNLOADS, SETTINGS, MORE)
    val ALL_CONFIGURABLE_TABS: List<AppTab> =
      listOf(HOME, LIVE_TV, WATCH, LIBRARY, DOWNLOADS, SETTINGS, MORE)

    fun resolveBottomBarTabs(extraTabNames: List<String>): List<AppTab> {
      val extras =
        extraTabNames
          .mapNotNull { raw -> OPTIONAL_BAR_TABS.firstOrNull { it.name == raw.trim().uppercase() } }
          .distinct()
          .take(2)
      return DEFAULT_BAR_TABS + extras
    }

    fun resolveOrderedBarTabs(activeTabNames: List<String>): List<AppTab> {
      val resolved =
        activeTabNames
          .mapNotNull { raw -> ALL_CONFIGURABLE_TABS.firstOrNull { it.name == raw.trim().uppercase() } }
          .distinct()
          .take(5)
      return resolved.ifEmpty { DEFAULT_BAR_TABS }
    }
  }
}

enum class StreamQuality(val label: String, val maxBitrate: Int) {
  AUTO("Auto (HD)", Int.MAX_VALUE),
  HIGH_1080("1080p", 5_000_000),
  MEDIUM_720("720p", 2_500_000),
  LOW_480("480p Saver", 1_000_000),
}

data class PlayerUiState(
  val activeChannel: Channel? = null,
  val isExpanded: Boolean = false,
  val isFullscreen: Boolean = false,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val isResolvingStream: Boolean = false,
  val isSeekable: Boolean = false,
  val playerError: String? = null,
  val quality: StreamQuality = StreamQuality.AUTO,
  val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
  val audioTracks: List<AudioTrackOption> = emptyList(),
  val selectedAudioTrackId: String? = null,
  val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
  val streamSubtitleTracks: List<SubtitleTrackOption> = emptyList(),
  val externalSubtitleTracks: List<SubtitleTrackOption> = emptyList(),
  val selectedSubtitleTrackId: String? = null,
  val videoTracks: List<VideoTrackOption> = emptyList(),
  val selectedVideoTrackId: String? = null,
  val playbackSpeed: Float = 1f,
  val sleepTimerMinutes: Int? = null,
  val showKeypad: Boolean = false,
  val resolvedStreams: List<ResolvedStream> = emptyList(),
  val selectedStreamIndex: Int = 0,
  val activeStreamUrl: String? = null,
  val activeStreamHeaders: Map<String, String> = emptyMap(),
  val playbackAttempt: Int = 0,
  val detectedResolution: String? = null,
  val isVod: Boolean = false,
  val isSeriesVod: Boolean = false,
  val vodSourceResults: List<VodSourceResult> = emptyList(),
  val activeContinueWatching: ContinueWatchingItem? = null,
  val initialSeekPositionMs: Long = 0L,
  val isDirectResumeAttempt: Boolean = false,
  val directResumeFallbackItem: ContinueWatchingItem? = null,
  val unseekableStreamUrls: Set<String> = emptySet(),
)

data class MainUiState(
  val isLoading: Boolean = true,
  val preferencesReady: Boolean = false,
  val currentTab: AppTab = AppTab.HOME,
  val channels: List<Channel> = emptyList(),
  val allManageableChannels: List<Channel> = emptyList(),
  val visibleChannels: List<Channel> = emptyList(),
  val playerSourceChannels: List<Channel> = emptyList(),
  val filteredChannels: List<Channel> = emptyList(),
  val groupedChannels: Map<String, List<Channel>> = emptyMap(),
  val favorites: List<Channel> = emptyList(),
  val recentlyWatched: List<Channel> = emptyList(),
  val hiddenChannels: List<Channel> = emptyList(),
  val playlists: List<PlaylistSource> = emptyList(),
  val providers: List<String> = listOf("All"),
  val selectedProvider: String = "All",
  val rawGroups: List<String> = emptyList(),
  val selectedRawGroup: String = "All",
  val categories: List<String> = emptyList(),
  val selectedCategory: String = "All",
  val hdOnlyFilter: Boolean = false,
  val hdChannelCount: Int = 0,
  val guideCategory: String = "All",
  val searchQuery: String = "",
  val recentSearches: List<String> = emptyList(),
  val preferences: UserPreferences = UserPreferences(),
  val player: PlayerUiState = PlayerUiState(),
  val addonState: AddonConnectionState = AddonConnectionState.Idle,
  val epgState: EpgConnectionState = EpgConnectionState.Idle,
  val epgProgramsByChannelId: Map<String, List<EpgProgram>> = emptyMap(),
  val isSyncingPlaylist: Boolean = false,
  val isReloadingAddons: Boolean = false,
  val isSyncingCloudStream: Boolean = false,
  val statusBanner: String? = null,
  val settingsOpenSourcesToken: Int = 0,
  val currentTimeMs: Long = System.currentTimeMillis(),
  val tmdbConnectionStatus: TmdbConnectionStatus = TmdbConnectionStatus.NONE,
)

private data class LocalUiSlice(
  val isLoading: Boolean = true,
  val preferencesReady: Boolean = false,
  val currentTab: AppTab = AppTab.HOME,
  val selectedProvider: String = "All",
  val selectedRawGroup: String = "All",
  val selectedCategory: String = "All",
  val hdOnlyFilter: Boolean = false,
  val guideCategory: String = "All",
  val searchQuery: String = "",
  val recentSearches: List<String> = listOf("News", "Sports", "Movies", "Kids"),
  val player: PlayerUiState = PlayerUiState(),
  val addonState: AddonConnectionState = AddonConnectionState.Idle,
  val epgState: EpgConnectionState = EpgConnectionState.Idle,
  val isSyncingPlaylist: Boolean = false,
  val isReloadingAddons: Boolean = false,
  val isSyncingCloudStream: Boolean = false,
  val statusBanner: String? = null,
  val settingsOpenSourcesToken: Int = 0,
  val currentTimeMs: Long = System.currentTimeMillis(),
  val tmdbConnectionStatus: TmdbConnectionStatus = TmdbConnectionStatus.NONE,
)

private data class FilterKey(
  val selectedProvider: String,
  val selectedRawGroup: String,
  val selectedCategory: String,
  val hdOnlyFilter: Boolean,
  val activeChannelProvider: String?,
  val activeChannelPlaylistId: Long?,
  val activeChannelId: String?,
)

private data class CatalogPrefsSlice(
  val hiddenCategories: Set<String>,
  val hiddenProviders: Set<String>,
  val smartAutoCategorization: Boolean,
)

private data class ComputedCatalogSlice(
  val allChannels: List<Channel>,
  val allManageableChannels: List<Channel>,
  val visibleChannels: List<Channel>,
  val playerSourceChannels: List<Channel>,
  val filteredChannels: List<Channel>,
  val groupedChannels: Map<String, List<Channel>>,
  val favorites: List<Channel>,
  val recentlyWatched: List<Channel>,
  val hiddenChannels: List<Channel>,
  val playlists: List<PlaylistSource>,
  val providers: List<String>,
  val selectedProvider: String,
  val rawGroups: List<String>,
  val selectedRawGroup: String,
  val categories: List<String>,
  val selectedCategory: String,
  val hdChannelCount: Int,
  val epgProgramsByChannelId: Map<String, List<EpgProgram>>,
)

fun formatVideoResolution(videoHeight: Int): String =
  when {
    videoHeight >= 2160 -> "4K"
    videoHeight >= 1080 -> "1080p FHD"
    videoHeight >= 720 -> "720p HD"
    videoHeight >= 480 -> "480p SD"
    else -> "${videoHeight}p SD"
  }

fun Channel.isHdChannel(): Boolean {
  val lower = "${rawName} ${name}".lowercase()
  return lower.contains(" hd") ||
    lower.endsWith("hd") ||
    lower.contains("4k") ||
    lower.contains("uhd") ||
    lower.contains("fhd") ||
    lower.contains("1080")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val database = NovaTvDatabase.getInstance(application)
  private val repository = TvRepository(database.tvDao())
  private val prefsRepository = PreferencesRepository(application)
  private val tmdbService = TmdbMetadataService()

  private val localState = MutableStateFlow(LocalUiSlice())
  private var sleepTimerJob: Job? = null
  private var resolveStreamJob: Job? = null
  private var markWatchedJob: Job? = null
  private var tmdbVerifyJob: Job? = null

  private val dataBundleFlow =
    combine(
      repository.channelsFlow,
      repository.favoriteChannelsFlow,
      repository.recentlyWatchedFlow,
      repository.hiddenChannelsFlow,
      repository.playlistsFlow,
    ) { channels, favorites, recent, hidden, playlists ->
      DataBundle(channels, favorites, recent, hidden, playlists)
    }

  private val filterKeyFlow =
    localState
      .map { local ->
        FilterKey(
          selectedProvider = local.selectedProvider,
          selectedRawGroup = local.selectedRawGroup,
          selectedCategory = local.selectedCategory,
          hdOnlyFilter = local.hdOnlyFilter,
          activeChannelProvider = local.player.activeChannel?.providerTag,
          activeChannelPlaylistId = local.player.activeChannel?.playlistId,
          activeChannelId = local.player.activeChannel?.id,
        )
      }
      .distinctUntilChanged()

  private val liveTvCatalogPrefsFlow =
    prefsRepository.preferencesFlow
      .map { prefs ->
        CatalogPrefsSlice(
          hiddenCategories = prefs.hiddenCategories,
          hiddenProviders = prefs.hiddenProviders,
          smartAutoCategorization = prefs.smartAutoCategorization,
        )
      }
      .distinctUntilChanged()

  // Heavy sorting, grouping, and serial numbering run ONLY when DB data, channel-visibility prefs, EPG, or filters change —
  // never on buffering ticks, clock updates, tab changes, hero style, hue slider, or VOD bookmarking.
  private val catalogSliceFlow =
    combine(
      dataBundleFlow,
      repository.epgProgramsFlow,
      liveTvCatalogPrefsFlow,
      filterKeyFlow,
    ) { data, epgMap, prefs, filter ->
      val nowMs = System.currentTimeMillis()
      val hiddenCats = prefs.hiddenCategories
      val hiddenProvs = prefs.hiddenProviders
      val smartAuto = prefs.smartAutoCategorization

      fun withRealEpg(ch: Channel): Channel {
        val list = epgMap[ch.id] ?: return ch
        val current = list.firstOrNull { it.isAiring(nowMs) } ?: return ch
        return ch.copy(
          currentProgramTitle = current.title,
          currentProgramDescription = current.description,
          programStartMs = current.startTimeMs,
          programEndMs = current.endTimeMs,
        )
      }

      val visibleRaw =
        data.channels
          .filter { ch ->
            ch.effectiveCategory(smartAuto) !in hiddenCats &&
              ch.originalGroup !in hiddenCats &&
              (ch.providerTag.isNullOrBlank() || ch.providerTag !in hiddenProvs)
          }
          .sortedWith(compareBy({ it.providerTag ?: "" }, { it.number }, { it.name }))
          .map(::withRealEpg)

      // Unique continuous serial numbers (1..N) across all visible channels when "All" is selected
      val allSerialNumbered =
        visibleRaw.mapIndexed { idx, ch -> ch.copy(number = idx + 1) }
      val allSerialById = allSerialNumbered.associate { it.id to it.number }

      val discoveredProviders =
        allSerialNumbered
          .mapNotNull { it.providerTag?.takeIf { tag -> tag.isNotBlank() } }
          .distinct()
          .sorted()
      val providers = listOf("All") + discoveredProviders
      val resolvedProvider =
        if (filter.selectedProvider in providers) filter.selectedProvider else "All"

      val providerChannels =
        if (resolvedProvider == "All") {
          allSerialNumbered
        } else {
          // Independent serial numbering (1..M) when viewing a single source
          visibleRaw
            .filter { it.providerTag == resolvedProvider }
            .mapIndexed { idx, ch -> ch.copy(number = idx + 1) }
        }
      val activeNumberMap =
        if (resolvedProvider == "All") allSerialById
        else providerChannels.associate { it.id to it.number }

      // Discover country/originalGroup pills when Smart Auto-Categorization is ON
      val distinctRawGroups =
        providerChannels
          .map { it.originalGroup }
          .filter { it.isNotBlank() }
          .distinct()
          .sorted()
      val hasNonGenreGroups =
        smartAuto && distinctRawGroups.size > 1 && distinctRawGroups.any { !UniversalChannelCategorizer.isGenreLabel(it) }
      val rawGroups = if (hasNonGenreGroups) listOf("All") + distinctRawGroups else emptyList()
      val resolvedRawGroup =
        if (hasNonGenreGroups && filter.selectedRawGroup in rawGroups) filter.selectedRawGroup else "All"

      val groupScopedChannels =
        if (resolvedRawGroup == "All") providerChannels
        else providerChannels.filter { it.originalGroup == resolvedRawGroup }

      val hdCount = groupScopedChannels.count { it.isHdChannel() }
      val baseChannels =
        if (filter.hdOnlyFilter) groupScopedChannels.filter { it.isHdChannel() } else groupScopedChannels

      val discoveredCats =
        if (smartAuto) {
          UniversalChannelCategorizer.sortCategories(baseChannels.map { it.effectiveCategory(true) })
        } else {
          baseChannels.map { it.originalGroup }.distinct().sorted()
        }
      val categories = listOf("All", "Favorites", "Recent") + discoveredCats

      val resolvedCategory =
        if (filter.selectedCategory in categories) filter.selectedCategory else "All"

      val providerFavs =
        data.favorites
          .filter {
            it.effectiveCategory(smartAuto) !in hiddenCats &&
              it.originalGroup !in hiddenCats &&
              (it.providerTag.isNullOrBlank() || it.providerTag !in hiddenProvs) &&
              (resolvedProvider == "All" || it.providerTag == resolvedProvider) &&
              (resolvedRawGroup == "All" || it.originalGroup == resolvedRawGroup)
          }
          .map { ch ->
            withRealEpg(ch).copy(number = activeNumberMap[ch.id] ?: ch.number)
          }
      val providerRecent =
        data.recentlyWatched
          .filter {
            it.effectiveCategory(smartAuto) !in hiddenCats &&
              it.originalGroup !in hiddenCats &&
              (it.providerTag.isNullOrBlank() || it.providerTag !in hiddenProvs) &&
              (resolvedProvider == "All" || it.providerTag == resolvedProvider) &&
              (resolvedRawGroup == "All" || it.originalGroup == resolvedRawGroup)
          }
          .map { ch ->
            withRealEpg(ch).copy(number = activeNumberMap[ch.id] ?: ch.number)
          }

      val filteredChannels =
        when (resolvedCategory) {
          "All" -> baseChannels
          "Favorites" ->
            if (filter.hdOnlyFilter) providerFavs.filter { it.isHdChannel() } else providerFavs
          "Recent" ->
            if (filter.hdOnlyFilter) providerRecent.filter { it.isHdChannel() } else providerRecent
          else -> baseChannels.filter { it.effectiveCategory(smartAuto) == resolvedCategory }
        }

      val groupedChannels: Map<String, List<Channel>> =
        LinkedHashMap<String, List<Channel>>().apply {
          if (smartAuto) {
            val grouped = baseChannels.groupBy { it.effectiveCategory(true) }
            UniversalChannelCategorizer.sortCategories(grouped.keys).forEach { key ->
              grouped[key]?.let { put(key, it) }
            }
          } else {
            val grouped = baseChannels.groupBy { it.originalGroup }
            grouped.keys.sortedBy { it.lowercase() }.forEach { key ->
              grouped[key]?.let { put(key, it) }
            }
          }
        }

      // Source-scoped serial list for the player drawer & next/prev buttons
      val sourceChannels =
        if (filter.activeChannelId != null) {
          visibleRaw
            .filter { ch ->
              if (!filter.activeChannelProvider.isNullOrBlank()) {
                ch.providerTag == filter.activeChannelProvider
              } else {
                ch.playlistId == filter.activeChannelPlaylistId
              }
            }
            .mapIndexed { idx, ch -> ch.copy(number = idx + 1) }
        } else {
          providerChannels
        }

      val allManageable =
        (data.channels + data.hiddenChannels)
          .sortedWith(compareBy({ it.providerTag ?: "" }, { it.number }, { it.name }))

      ComputedCatalogSlice(
        allChannels = allSerialNumbered,
        allManageableChannels = allManageable,
        visibleChannels = groupScopedChannels,
        playerSourceChannels = sourceChannels,
        filteredChannels = filteredChannels,
        groupedChannels = groupedChannels,
        favorites = providerFavs,
        recentlyWatched = providerRecent,
        hiddenChannels = data.hiddenChannels,
        playlists = data.playlists,
        providers = providers,
        selectedProvider = resolvedProvider,
        rawGroups = rawGroups,
        selectedRawGroup = resolvedRawGroup,
        categories = categories,
        selectedCategory = resolvedCategory,
        hdChannelCount = hdCount,
        epgProgramsByChannelId = epgMap,
      )
    }
      .flowOn(Dispatchers.Default)

  val uiState: StateFlow<MainUiState> =
    combine(localState, catalogSliceFlow, prefsRepository.preferencesFlow) { local, cat, prefs ->
      val syncedActiveChannel =
        local.player.activeChannel?.let { current ->
          cat.playerSourceChannels.firstOrNull { it.id == current.id }
            ?: cat.allChannels.firstOrNull { it.id == current.id }
            ?: current
        }

      MainUiState(
        isLoading = local.isLoading,
        preferencesReady = local.preferencesReady,
        currentTab = local.currentTab,
        channels = cat.allChannels,
        allManageableChannels = cat.allManageableChannels,
        visibleChannels = cat.visibleChannels,
        playerSourceChannels = cat.playerSourceChannels,
        filteredChannels = cat.filteredChannels,
        groupedChannels = cat.groupedChannels,
        favorites = cat.favorites,
        recentlyWatched = cat.recentlyWatched,
        hiddenChannels = cat.hiddenChannels,
        playlists = cat.playlists,
        providers = cat.providers,
        selectedProvider = cat.selectedProvider,
        rawGroups = cat.rawGroups,
        selectedRawGroup = cat.selectedRawGroup,
        categories = cat.categories,
        selectedCategory = cat.selectedCategory,
        hdOnlyFilter = local.hdOnlyFilter,
        hdChannelCount = cat.hdChannelCount,
        guideCategory = local.guideCategory,
        searchQuery = local.searchQuery,
        recentSearches = local.recentSearches,
        preferences = prefs,
        player =
          local.player.copy(
            activeChannel = syncedActiveChannel,
            detectedResolution = syncedActiveChannel?.let { prefs.channelResolutions[it.id] },
          ),
        addonState = local.addonState,
        epgState = local.epgState,
        epgProgramsByChannelId = cat.epgProgramsByChannelId,
        isSyncingPlaylist = local.isSyncingPlaylist,
        isReloadingAddons = local.isReloadingAddons,
        isSyncingCloudStream = local.isSyncingCloudStream,
        statusBanner = local.statusBanner,
        settingsOpenSourcesToken = local.settingsOpenSourcesToken,
        currentTimeMs = local.currentTimeMs,
        tmdbConnectionStatus = local.tmdbConnectionStatus,
      )
    }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
      )

  init {
    CloudStreamPluginManager.attachContext(getApplication())
    com.example.data.stream.SourceHealth.init(getApplication()) {
      com.example.data.stream.StreamCoordinator.clearCache()
    }
    viewModelScope.launch(Dispatchers.IO) {
      val initialPrefs =
        runCatching { prefsRepository.preferencesFlow.first() }
          .getOrElse { UserPreferences() }
      // Only check external uninstall backup when local DataStore is truly empty so returning
      // users render "Who's watching?" immediately on frame 1 with zero blocking disk I/O.
      val shouldAttemptBackupRestore =
        !initialPrefs.onboardingComplete && initialPrefs.profileSlots.isEmpty() && initialPrefs.userProfile == null
      if (shouldAttemptBackupRestore) {
        val restored = runCatching { prefsRepository.restoreFromUninstallBackupIfEmpty() }.getOrDefault(false)
        if (restored) {
          runCatching { prefsRepository.preferencesFlow.first() }
        }
      }
      if (initialPrefs.onboardingComplete || initialPrefs.profileSlots.isNotEmpty()) {
        com.example.data.local.StartupProfileCache.save(
          context = getApplication(),
          onboardingComplete = initialPrefs.onboardingComplete,
          activeProfileSlotId = initialPrefs.activeProfileSlotId,
          slots = initialPrefs.profileSlots,
        )
      }
      com.example.data.local.StartupProfileCache.saveAppearance(
        context = getApplication(),
        themeMode = initialPrefs.themeMode.name,
        accentColor = initialPrefs.accentColor.name,
        customAccentHue = initialPrefs.customAccentHue,
        customAccentHex = initialPrefs.customAccentHex,
        useGradientBackground = initialPrefs.useGradientBackground,
        homeHeroStyle = initialPrefs.homeHeroStyle.name,
        uiScale = initialPrefs.uiScale,
      )
      com.example.data.local.StartupProfileCache.saveHiddenHomeCatalogs(
        context = getApplication(),
        slotId = initialPrefs.activeProfileSlotId,
        hiddenIds = initialPrefs.hiddenHomeCatalogIds,
      )
      localState.update { it.copy(preferencesReady = true) }

      val prefs =
        if (shouldAttemptBackupRestore) {
          runCatching { prefsRepository.preferencesFlow.first() }.getOrElse { initialPrefs }
        } else {
          initialPrefs
        }
      if (shouldAttemptBackupRestore && (prefs.onboardingComplete || prefs.profileSlots.isNotEmpty())) {
        com.example.data.local.StartupProfileCache.save(
          context = getApplication(),
          onboardingComplete = prefs.onboardingComplete,
          activeProfileSlotId = prefs.activeProfileSlotId,
          slots = prefs.profileSlots,
        )
      }
      if (shouldAttemptBackupRestore) {
        com.example.data.local.StartupProfileCache.saveAppearance(
          context = getApplication(),
          themeMode = prefs.themeMode.name,
          accentColor = prefs.accentColor.name,
          customAccentHue = prefs.customAccentHue,
          customAccentHex = prefs.customAccentHex,
          useGradientBackground = prefs.useGradientBackground,
          homeHeroStyle = prefs.homeHeroStyle.name,
          uiScale = prefs.uiScale,
        )
      }

      if (prefs.addonName.isNotBlank()) {
        localState.update {
          it.copy(
            addonState =
              AddonConnectionState.Connected(
                addonName = prefs.addonName,
                addonVersion = prefs.addonVersion.ifBlank { "1.0" },
                catalogCount = 0,
                channelCount = 0,
              )
          )
        }
      }

      // Defer all heavy startup disk/network work strictly after the first frame is drawn.
      delay(350L)

      launch(Dispatchers.IO) {
        prefsRepository.preferencesFlow
          .map {
            listOf(
              it.onboardingComplete,
              it.activeProfileSlotId,
              it.profileSlots.map { s -> s.slotId to s.profile },
              it.themeMode,
              it.accentColor,
              it.customAccentHue,
              it.customAccentHex,
              it.useGradientBackground,
              it.homeHeroStyle,
              it.uiScale,
              it.hiddenHomeCatalogIds,
            )
          }
          .distinctUntilChanged()
          .collect {
            val currentPrefs = runCatching { prefsRepository.preferencesFlow.first() }.getOrNull() ?: return@collect
            if (currentPrefs.onboardingComplete || currentPrefs.profileSlots.isNotEmpty()) {
              com.example.data.local.StartupProfileCache.save(
                context = getApplication(),
                onboardingComplete = currentPrefs.onboardingComplete,
                activeProfileSlotId = currentPrefs.activeProfileSlotId,
                slots = currentPrefs.profileSlots,
              )
            }
            com.example.data.local.StartupProfileCache.saveAppearance(
              context = getApplication(),
              themeMode = currentPrefs.themeMode.name,
              accentColor = currentPrefs.accentColor.name,
              customAccentHue = currentPrefs.customAccentHue,
              customAccentHex = currentPrefs.customAccentHex,
              useGradientBackground = currentPrefs.useGradientBackground,
              homeHeroStyle = currentPrefs.homeHeroStyle.name,
              uiScale = currentPrefs.uiScale,
            )
            com.example.data.local.StartupProfileCache.saveHiddenHomeCatalogs(
              context = getApplication(),
              slotId = currentPrefs.activeProfileSlotId,
              hiddenIds = currentPrefs.hiddenHomeCatalogIds,
            )
          }
      }

      if (prefs.onboardingComplete) {
        launch(Dispatchers.IO) {
          runCatching { prefsRepository.syncActiveProfileBackupNow() }
        }
      }
      launch(Dispatchers.IO) {
        runCatching {
          CloudStreamPluginManager.getInstanceOrNull()?.syncInstalledPlugins(prefs.cloudStreamExtensions)
        }
      }
      launch(Dispatchers.IO) {
        runCatching { repository.ensureSeededAndFreshEpg() }
        localState.update { it.copy(isLoading = false) }
      }
      if (prefs.addonManifestUrl.isNotBlank()) {
        launch(Dispatchers.IO) {
          runCatching {
            syncAddonInternal(
              manifestUrl = prefs.addonManifestUrl,
              clownEnabled = prefs.addonClownIptvEnabled,
              jioEnabled = prefs.addonJioTvPlusEnabled,
              onlySelected = prefs.addonOnlySelectedProviders,
              showToast = false,
            )
          }
        }
      }
      if (prefs.tmdbApiKey.isNotBlank()) {
        launch(Dispatchers.IO) {
          val valid = runCatching { tmdbService.verifyApiKey(prefs.tmdbApiKey) }.getOrDefault(false)
          localState.update {
            it.copy(
              tmdbConnectionStatus =
                if (valid) TmdbConnectionStatus.CONNECTED else TmdbConnectionStatus.NONE
            )
          }
        }
      }
      launch(Dispatchers.IO) {
        runCatching {
          syncAddonCatalogsToHomeFeedInternal(prefs.vodAddons, prefs.addonManifestUrl)
        }
      }
    }
    viewModelScope.launch {
      while (true) {
        delay(30_000L)
        val snapshot = localState.value
        if (snapshot.player.activeChannel != null || snapshot.currentTab == AppTab.GUIDE) {
          localState.update { it.copy(currentTimeMs = System.currentTimeMillis()) }
        }
      }
    }
  }

  fun selectTab(tab: AppTab) {
    localState.update { it.copy(currentTab = tab) }
  }

  fun openSourcesSettings() {
    localState.update {
      it.copy(
        currentTab = AppTab.SETTINGS,
        settingsOpenSourcesToken = it.settingsOpenSourcesToken + 1,
      )
    }
  }

  fun selectProvider(provider: String) {
    localState.update {
      it.copy(selectedProvider = provider, selectedRawGroup = "All", selectedCategory = "All")
    }
  }

  fun selectRawGroup(group: String) {
    localState.update { it.copy(selectedRawGroup = group, selectedCategory = "All") }
  }

  fun selectCategory(category: String) {
    localState.update { it.copy(selectedCategory = category) }
  }

  fun toggleHdFilter() {
    localState.update { it.copy(hdOnlyFilter = !it.hdOnlyFilter) }
  }

  fun selectGuideCategory(category: String) {
    localState.update { it.copy(guideCategory = category) }
  }

  fun updateSearchQuery(query: String) {
    localState.update { it.copy(searchQuery = query) }
  }

  fun submitSearchQuery(query: String) {
    val clean = query.trim()
    if (clean.isBlank()) return
    localState.update { state ->
      val updated = (listOf(clean) + state.recentSearches.filterNot { it.equals(clean, true) }).take(6)
      state.copy(searchQuery = clean, recentSearches = updated)
    }
  }

  fun removeRecentSearch(term: String) {
    localState.update { state ->
      state.copy(recentSearches = state.recentSearches.filterNot { it.equals(term, ignoreCase = true) })
    }
  }

  fun clearAllRecentSearches() {
    localState.update { state ->
      state.copy(recentSearches = emptyList())
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepository.setThemeMode(mode) }
  }

  fun saveUserProfile(
    profile: VistaUserProfile,
    showConfirmation: Boolean = true,
    applyTastesToHome: Boolean = false,
  ) {
    viewModelScope.launch {
      val previous = uiState.value.preferences.userProfile
      val tastesChanged =
        applyTastesToHome ||
          previous == null ||
          previous.contentInterests != profile.contentInterests ||
          previous.favoriteGenres != profile.favoriteGenres ||
          !previous.languageCode.equals(profile.languageCode, ignoreCase = true)
      prefsRepository.saveUserProfile(profile)
      if (tastesChanged && (profile.contentInterests.isNotEmpty() || profile.favoriteGenres.isNotEmpty())) {
        val tailoredRows =
          HomeFeedCatalogs.buildTasteOrderedRows(
            interests = profile.contentInterests,
            genres = profile.favoriteGenres,
            languageCode = profile.languageCode,
          )
        prefsRepository.saveHomeFeedRows(tailoredRows)
      }
      if (showConfirmation) {
        showBanner("Profile updated")
      }
    }
  }

  fun setProfileLanguage(languageCode: String) {
    viewModelScope.launch {
      val normalized =
        com.example.data.model.ProfileCatalogs.languageByCode(languageCode).code
      val current = uiState.value.preferences.userProfile ?: VistaUserProfile()
      if (!current.languageCode.equals(normalized, ignoreCase = true)) {
        prefsRepository.saveUserProfile(current.copy(languageCode = normalized))
      }
    }
  }

  fun completeOnboarding(profile: VistaUserProfile) {
    viewModelScope.launch {
      prefsRepository.completeOnboarding(profile)
      val tailoredRows =
        HomeFeedCatalogs.buildTasteOrderedRows(
          interests = profile.contentInterests,
          genres = profile.favoriteGenres,
          languageCode = profile.languageCode,
        )
      prefsRepository.saveHomeFeedRows(tailoredRows)
      localState.update { it.copy(currentTab = AppTab.HOME) }
    }
  }

  fun skipOnboarding() {
    viewModelScope.launch {
      prefsRepository.skipOnboarding()
      localState.update { it.copy(currentTab = AppTab.HOME) }
    }
  }

  fun reopenOnboarding() {
    viewModelScope.launch {
      prefsRepository.setOnboardingComplete(false)
    }
  }

  fun switchProfileSlot(slotId: String) {
    viewModelScope.launch {
      val switched = prefsRepository.switchProfileSlot(slotId)
      if (!switched) return@launch
      closePlayer()
      tmdbVerifyJob?.cancel()
      localState.update {
        it.copy(
          selectedProvider = "All",
          selectedRawGroup = "All",
          selectedCategory = "All",
          searchQuery = "",
          tmdbConnectionStatus = TmdbConnectionStatus.NONE,
        )
      }
      val updated = prefsRepository.preferencesFlow.first()
      val targetName =
        updated.profileSlots.firstOrNull { it.slotId == slotId }?.profile?.displayName()
          ?: updated.userProfile?.displayName()
          ?: "Profile"
      showBanner("Switched to $targetName")
      if (updated.tmdbApiKey.isNotBlank()) {
        val valid = runCatching { tmdbService.verifyApiKey(updated.tmdbApiKey) }.getOrDefault(false)
        localState.update {
          it.copy(
            tmdbConnectionStatus =
              if (valid) TmdbConnectionStatus.CONNECTED else TmdbConnectionStatus.NONE
          )
        }
      }
    }
  }

  fun cycleProfileSlot(direction: Int = 1) {
    val slots = uiState.value.preferences.profileSlots
    if (slots.size < 2) return
    val activeId = uiState.value.preferences.activeProfileSlotId
    val currentIndex = slots.indexOfFirst { it.slotId == activeId }.coerceAtLeast(0)
    val step = if (direction >= 0) 1 else -1
    val nextIndex = ((currentIndex + step) % slots.size + slots.size) % slots.size
    val targetSlot = slots[nextIndex]
    if (targetSlot.slotId != activeId) {
      switchProfileSlot(targetSlot.slotId)
    }
  }

  fun toggleFavoriteActor(member: VodCastMember) {
    val cleanName = member.name.trim()
    if (cleanName.isBlank()) return
    viewModelScope.launch {
      val current = uiState.value.preferences.favoriteActors.toMutableList()
      val existingIndex = current.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
      if (existingIndex >= 0) {
        current.removeAt(existingIndex)
        prefsRepository.saveFavoriteActors(current)
        showBanner("Removed $cleanName from Actors")
      } else {
        current.add(
          0,
          member.copy(
            name = cleanName,
            role = member.role?.takeIf { it.isNotBlank() },
            photoUrl = member.photoUrl?.takeIf { it.isNotBlank() },
          ),
        )
        prefsRepository.saveFavoriteActors(current)
        showBanner("Saved $cleanName to Actors")
      }
    }
  }

  fun createNewProfileSlot(profile: VistaUserProfile) {
    viewModelScope.launch {
      val created = prefsRepository.createNewProfileSlot(profile)
      if (created == null) {
        showBanner("Maximum $MAX_PROFILE_SLOTS profiles reached")
        return@launch
      }
      closePlayer()
      tmdbVerifyJob?.cancel()
      if (profile.contentInterests.isNotEmpty() || profile.favoriteGenres.isNotEmpty()) {
        val tailoredRows =
          HomeFeedCatalogs.buildTasteOrderedRows(
            interests = profile.contentInterests,
            genres = profile.favoriteGenres,
            languageCode = profile.languageCode,
          )
        prefsRepository.saveHomeFeedRows(tailoredRows)
      }
      localState.update {
        it.copy(
          currentTab = AppTab.HOME,
          selectedProvider = "All",
          selectedRawGroup = "All",
          selectedCategory = "All",
          searchQuery = "",
          tmdbConnectionStatus = TmdbConnectionStatus.NONE,
          statusBanner = "Created profile · ${profile.displayName()}",
        )
      }
    }
  }

  fun deleteProfileSlot(slotId: String) {
    viewModelScope.launch {
      val previousActiveId = uiState.value.preferences.activeProfileSlotId
      val deleted = prefsRepository.deleteProfileSlot(slotId)
      if (!deleted) {
        showBanner("Keep at least 1 profile")
        return@launch
      }
      if (previousActiveId == slotId) {
        closePlayer()
        tmdbVerifyJob?.cancel()
        val updated = prefsRepository.preferencesFlow.first()
        val validTmdb =
          if (updated.tmdbApiKey.isNotBlank()) {
            runCatching { tmdbService.verifyApiKey(updated.tmdbApiKey) }.getOrDefault(false)
          } else {
            false
          }
        localState.update {
          it.copy(
            tmdbConnectionStatus =
              if (validTmdb) TmdbConnectionStatus.CONNECTED else TmdbConnectionStatus.NONE
          )
        }
      }
      showBanner("Profile removed")
    }
  }

  fun buildVaultBackupJson(): String {
    val prefs = uiState.value.preferences
    val profile = prefs.userProfile ?: VistaUserProfile()
    val backup =
      VistaVaultBackup(
        profile = profile,
        themeMode = prefs.themeMode.name,
        accentColor = prefs.accentColor.name,
        customAccentHue = prefs.customAccentHue,
        customAccentHex = prefs.customAccentHex,
        savedCustomColors = prefs.savedCustomColors,
        homeHeroStyle = prefs.homeHeroStyle.name,
        tmdbApiKey = prefs.tmdbApiKey.takeIf { it.isNotBlank() },
        vodAddons = prefs.vodAddons,
        libraryItems = prefs.libraryItems,
        continueWatchingItems = prefs.continueWatchingItems,
        downloadItems = prefs.downloadItems,
        vodWatchStatuses = prefs.vodWatchStatuses.mapValues { it.value.name },
        watchedEpisodeIds = prefs.watchedEpisodeIds,
        progressBarStyle = prefs.progressBarStyle.name,
        progressBarColorMode = prefs.progressBarColorMode.name,
        progressBarThicknessPercent = prefs.progressBarThicknessPercent,
        progressBarKnobStyle = prefs.progressBarKnobStyle.name,
        progressBarRightTimeMode = prefs.progressBarRightTimeMode.name,
        showHomeContinueWatching = prefs.showHomeContinueWatching,
        showHomeLiveNow = prefs.showHomeLiveNow,
        showHomeActors = prefs.showHomeActors,
        showHomePlatforms = prefs.showHomePlatforms,
        showHomeProductionHouses = prefs.showHomeProductionHouses,
        homeCatalogLayout = prefs.homeCatalogLayout.name,
        episodeCardStyle = prefs.episodeCardStyle.name,
        homeSectionOrder = prefs.homeSectionOrder,
        customRankingSkins = prefs.customRankingSkins,
        activeRankingSkinId = prefs.activeRankingSkinId,
      )
    return VistaVaultSerializer.encode(backup)
  }

  suspend fun restoreVaultBackupJson(rawJson: String): Result<VistaUserProfile> {
    val decoded = VistaVaultSerializer.decode(rawJson)
    val backup = decoded.getOrElse { return Result.failure(it) }
    val restoredPhoto = ProfilePhotoStorage.restorePhotoFromBase64(getApplication(), backup.profile.photoBase64Thumb)
    prefsRepository.applyVaultBackup(backup, restoredPhotoPath = restoredPhoto)
    localState.update {
      it.copy(
        currentTab = AppTab.HOME,
        statusBanner = "Restored profile for ${backup.profile.displayName()}",
      )
    }
    return Result.success(backup.profile.copy(photoPath = restoredPhoto ?: backup.profile.photoPath))
  }

  fun setAccentColor(color: AccentColorOption) {
    viewModelScope.launch { prefsRepository.setAccentColor(color) }
  }

  fun setCustomAccentHue(hue: Float?) {
    viewModelScope.launch { prefsRepository.setCustomAccentHue(hue) }
  }

  fun setCustomAccentHex(hex: String?) {
    viewModelScope.launch { prefsRepository.setCustomAccentHex(hex) }
  }

  fun saveCustomAccentColor(hex: String, replacingOldHex: String? = null) {
    viewModelScope.launch { prefsRepository.saveCustomAccentColor(hex, replacingOldHex) }
  }

  fun deleteCustomAccentColor(hex: String) {
    viewModelScope.launch { prefsRepository.deleteCustomAccentColor(hex) }
  }

  fun setUseGradientBackground(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setUseGradientBackground(enabled) }
  }

  fun setMiniPlayerPipMode(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setMiniPlayerPipMode(enabled) }
  }

  fun setDockShowLabels(showLabels: Boolean) {
    viewModelScope.launch { prefsRepository.setDockShowLabels(showLabels) }
  }

  fun setDockSurfaceStyle(style: BarSurfaceStyle) {
    viewModelScope.launch { prefsRepository.setDockSurfaceStyle(style) }
  }

  fun setNavBarStyle(style: NavBarStyle) {
    viewModelScope.launch { prefsRepository.setNavBarStyle(style) }
  }

  fun setHomeHeroStyle(style: HomeHeroStyle) {
    viewModelScope.launch { prefsRepository.setHomeHeroStyle(style) }
  }

  fun setHomeHeroCatalogId(catalogId: String) {
    viewModelScope.launch { prefsRepository.setHomeHeroCatalogId(catalogId) }
  }

  fun setCatalogRowStyle(rowKey: String, style: CatalogRowStyle) {
    viewModelScope.launch {
      prefsRepository.setCatalogRowStyle(rowKey, style)
      showBanner("Updated row layout: ${style.label}")
    }
  }

  fun setPlayerOverlayStyle(style: BarSurfaceStyle) {
    viewModelScope.launch { prefsRepository.setPlayerOverlayStyle(style) }
  }

  fun setControlsHideSeconds(seconds: Int) {
    viewModelScope.launch { prefsRepository.setControlsHideSeconds(seconds) }
  }

  fun setSeekStepSeconds(seconds: Int) {
    viewModelScope.launch { prefsRepository.setSeekStepSeconds(seconds) }
  }

  fun setWatchedThresholdPercent(percent: Float) {
    val clamped = com.example.data.model.sanitizeWatchedThresholdPercent(percent)
    viewModelScope.launch {
      prefsRepository.setWatchedThresholdPercent(clamped)
      showBanner("Auto-mark Watched at ${com.example.data.model.formatWatchedThresholdPercent(clamped)}")
    }
  }

  fun setViewLayoutMode(mode: ViewLayoutMode) {
    viewModelScope.launch { prefsRepository.setViewLayoutMode(mode) }
  }

  fun setOfflineCacheEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setOfflineCacheEnabled(enabled) }
  }

  fun setAutoPipOnLeave(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setAutoPipOnLeave(enabled) }
  }

  fun setSmartAutoCategorization(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepository.setSmartAutoCategorization(enabled)
      localState.update { it.copy(selectedCategory = "All", selectedRawGroup = "All", guideCategory = "All") }
    }
  }

  fun setUiScale(scale: Float) {
    viewModelScope.launch { prefsRepository.setUiScale(scale) }
  }

  fun setPlayerGesturesEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setPlayerGesturesEnabled(enabled) }
  }

  fun setDoubleTapPlayPauseEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setDoubleTapPlayPauseEnabled(enabled) }
  }

  fun setSwipeChannelSwitchEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setSwipeChannelSwitchEnabled(enabled) }
  }

  fun setSkipButtonsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setSkipButtonsEnabled(enabled) }
  }

  fun setAutoSkipIntroEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setAutoSkipIntroEnabled(enabled) }
  }

  fun setShowPosterTitles(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setShowPosterTitles(enabled) }
  }

  fun setShowHomeCardType(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeCardType(enabled) }
  }

  fun setShowHomeCardYear(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeCardYear(enabled) }
  }

  fun setShowHomeCardRating(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeCardRating(enabled) }
  }

  fun setHideHomeCardMetadata(hidden: Boolean) {
    viewModelScope.launch { prefsRepository.setHideHomeCardMetadata(hidden) }
  }

  fun setPreferredStreamQuality(quality: Int) {
    viewModelScope.launch { prefsRepository.setPreferredStreamQuality(quality) }
  }

  fun setAutoResolveStreams(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setAutoResolveStreams(enabled) }
  }

  fun setAutoFailoverStreams(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setAutoFailoverStreams(enabled) }
  }

  fun resetSourceHealth() {
    com.example.data.stream.SourceHealth.reset()
    showBanner("Source health and stream cache reset")
  }

  fun setProgressBarStyle(style: ProgressBarStyle) {
    viewModelScope.launch { prefsRepository.setProgressBarStyle(style) }
  }

  fun setProgressBarColorMode(mode: ProgressBarColorMode) {
    viewModelScope.launch { prefsRepository.setProgressBarColorMode(mode) }
  }

  fun setProgressBarThicknessPercent(percent: Int) {
    viewModelScope.launch { prefsRepository.setProgressBarThicknessPercent(percent) }
  }

  fun setProgressBarKnobStyle(knob: ProgressBarKnobStyle) {
    viewModelScope.launch { prefsRepository.setProgressBarKnobStyle(knob) }
  }

  fun setProgressBarRightTimeMode(mode: ProgressBarRightTimeMode) {
    viewModelScope.launch { prefsRepository.setProgressBarRightTimeMode(mode) }
  }

  fun toggleProgressBarRightTimeMode() {
    val current = uiState.value.preferences.progressBarRightTimeMode
    val next =
      if (current == ProgressBarRightTimeMode.TIME_LEFT) {
        ProgressBarRightTimeMode.TOTAL_LENGTH
      } else {
        ProgressBarRightTimeMode.TIME_LEFT
      }
    setProgressBarRightTimeMode(next)
  }

  fun saveSeriesStreamPreference(
    seriesId: String,
    providerName: String? = null,
    addonId: String? = null,
    audioLanguage: String? = null,
    resolution: String? = null,
  ) {
    val cleanId = seriesId.trim()
    if (cleanId.isBlank()) return
    val existing = uiState.value.preferences.seriesStreamPreferences[cleanId]
    val merged =
      SeriesStreamPreference(
        seriesId = cleanId,
        providerName = providerName?.takeIf { it.isNotBlank() } ?: existing?.providerName,
        addonId = addonId?.takeIf { it.isNotBlank() } ?: existing?.addonId,
        audioLanguage = audioLanguage?.takeIf { it.isNotBlank() } ?: existing?.audioLanguage,
        resolution = resolution?.takeIf { it.isNotBlank() } ?: existing?.resolution,
        updatedAtMs = System.currentTimeMillis(),
      )
    viewModelScope.launch {
      prefsRepository.saveSeriesStreamPreference(cleanId, merged)
    }
  }

  fun toggleNavBarExtraTab(tab: AppTab) {
    if (tab !in AppTab.OPTIONAL_BAR_TABS) return
    viewModelScope.launch {
      val current = uiState.value.preferences.navBarExtraTabs.toMutableList()
      if (tab.name in current) {
        current.remove(tab.name)
        prefsRepository.setNavBarExtraTabs(current)
      } else if (current.size < 2) {
        current.add(tab.name)
        prefsRepository.setNavBarExtraTabs(current)
      } else {
        showBanner("Maximum 5 tabs allowed in the navigation bar")
      }
    }
  }

  fun toggleOrderedNavBarTab(tab: AppTab) {
    if (tab !in AppTab.ALL_CONFIGURABLE_TABS) return
    viewModelScope.launch {
      val current =
        uiState.value.preferences.navBarActiveTabs
          .ifEmpty { PreferencesRepository.DEFAULT_ACTIVE_NAV_TABS }
          .toMutableList()
      if (tab.name in current) {
        if (current.size <= 1) {
          showBanner("Keep at least 1 tab active")
          return@launch
        }
        current.remove(tab.name)
        prefsRepository.setNavBarActiveTabs(current)
      } else {
        if (current.size >= PreferencesRepository.MAX_ACTIVE_NAV_TABS) {
          showBanner("Maximum 5 tabs allowed in the navigation bar")
          return@launch
        }
        current.add(tab.name)
        prefsRepository.setNavBarActiveTabs(current)
      }
    }
  }

  fun moveNavBarTabUp(tab: AppTab) {
    viewModelScope.launch {
      val current = uiState.value.preferences.navBarActiveTabs.toMutableList()
      val idx = current.indexOf(tab.name)
      if (idx > 0) {
        val temp = current[idx - 1]
        current[idx - 1] = current[idx]
        current[idx] = temp
        prefsRepository.setNavBarActiveTabs(current)
      }
    }
  }

  fun moveNavBarTabDown(tab: AppTab) {
    viewModelScope.launch {
      val current = uiState.value.preferences.navBarActiveTabs.toMutableList()
      val idx = current.indexOf(tab.name)
      if (idx in 0 until current.lastIndex) {
        val temp = current[idx + 1]
        current[idx + 1] = current[idx]
        current[idx] = temp
        prefsRepository.setNavBarActiveTabs(current)
      }
    }
  }

  fun reorderNavBarTabs(tabs: List<AppTab>) {
    val sanitized = tabs.filter { it in AppTab.ALL_CONFIGURABLE_TABS }.distinct().take(5)
    if (sanitized.isEmpty()) return
    viewModelScope.launch {
      prefsRepository.setNavBarActiveTabs(sanitized.map { it.name })
    }
  }

  fun addVodAddon(rawUrl: String) {
    val trimmed = rawUrl.trim()
    val client = StremioAddonClient()
    if (client.isCloudStreamRepoUrl(trimmed)) {
      showBanner("Load .cs3 / repo.json via CNCVerse Bridge or Settings → CloudStream (.cs3), not as a Stremio manifest.")
      return
    }
    val schemeNormalized = client.normalizeAddonScheme(trimmed)
    if (!schemeNormalized.startsWith("http://", true) && !schemeNormalized.startsWith("https://", true)) {
      showBanner("Addon URL must be http://, https://, stremio://, or a local IP (127.0.0.1 / 192.168.x.x)")
      return
    }
    viewModelScope.launch {
      val normalized = client.normalizeManifestUrl(schemeNormalized)
      val current = uiState.value.preferences.vodAddons.toMutableList()
      if (current.any { it.manifestUrl.equals(normalized, ignoreCase = true) }) {
        showBanner("This addon is already added")
        return@launch
      }
      val manifestResult = client.fetchManifest(normalized)
      val manifest = manifestResult.getOrNull()
      val resolvedName =
        manifest?.name?.takeIf { it.isNotBlank() }
          ?: normalized.removePrefix("https://").removePrefix("http://").substringBefore('/').take(28)
      val resolvedLogo =
        if (manifest != null) {
          client.resolveManifestLogoUrl(manifest, normalized)
        } else {
          null
        }
      val isDefault = normalized.contains("v3-cinemeta.strem.io", ignoreCase = true)
      current.add(
        VodAddonConfig(
          manifestUrl = normalized,
          name = resolvedName,
          enabled = true,
          isDefault = isDefault,
          logoUrl = resolvedLogo,
        )
      )
      prefsRepository.saveVodAddons(current)
      syncAddonCatalogsToHomeFeedInternal(current, uiState.value.preferences.addonManifestUrl)
      showBanner(
        if (manifestResult.isSuccess) "Added $resolvedName"
        else "Added $resolvedName (will retry when streaming)"
      )
    }
  }

  fun refreshMissingAddonLogos() {
    viewModelScope.launch(Dispatchers.IO) {
      val current = uiState.value.preferences.vodAddons
      val missing = current.filter { it.logoUrl.isNullOrBlank() }
      if (missing.isEmpty()) return@launch
      val client = StremioAddonClient()
      var changed = false
      val updated =
        current.map { addon ->
          if (!addon.logoUrl.isNullOrBlank()) addon
          else {
            val manifest = client.fetchManifest(addon.manifestUrl).getOrNull()
            val logo =
              if (manifest != null) client.resolveManifestLogoUrl(manifest, addon.manifestUrl)
              else if (addon.manifestUrl.contains("cinemeta", ignoreCase = true)) {
                "https://www.stremio.com/website/cinemeta-logo.png"
              } else null
            if (!logo.isNullOrBlank()) {
              changed = true
              addon.copy(logoUrl = logo)
            } else addon
          }
        }
      if (changed) {
        prefsRepository.saveVodAddons(updated)
      }
    }
  }

  fun reloadAllVodAddons(onReloadComplete: (List<VodAddonConfig>) -> Unit = {}) {
    if (localState.value.isReloadingAddons) return
    viewModelScope.launch {
      val current = uiState.value.preferences.vodAddons
      if (current.isEmpty()) {
        showBanner("No addons installed to reload")
        return@launch
      }
      localState.update { it.copy(isReloadingAddons = true) }
      val client = StremioAddonClient()
      var okCount = 0
      val updated =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          kotlinx.coroutines.coroutineScope {
            current.map { addon ->
              async {
                val res = client.fetchManifest(addon.manifestUrl)
                val manifest = res.getOrNull()
                if (manifest != null) {
                  okCount++
                  val logo =
                    client.resolveManifestLogoUrl(manifest, addon.manifestUrl)
                      ?: addon.logoUrl
                  val name = manifest.name.takeIf { it.isNotBlank() } ?: addon.name
                  addon.copy(name = name, logoUrl = logo)
                } else {
                  addon
                }
              }
            }.map { it.await() }
          }
        }
      prefsRepository.saveVodAddons(updated)
      syncAddonCatalogsToHomeFeedInternal(updated, uiState.value.preferences.addonManifestUrl)
      localState.update { it.copy(isReloadingAddons = false) }
      onReloadComplete(updated)
      showBanner("Reloaded $okCount of ${current.size} addon${if (current.size == 1) "" else "s"}")
    }
  }

  fun setHomeRowHidden(rowKeyOrId: String, hidden: Boolean) {
    val canonical = HomeFeedCatalogs.canonicalRowId(rowKeyOrId)
    if (canonical.isBlank()) return
    val slotId = uiState.value.preferences.activeProfileSlotId
    val immediateHidden =
      uiState.value.preferences.hiddenHomeCatalogIds.toMutableSet().apply {
        if (hidden) add(canonical) else remove(canonical)
      }
    com.example.data.local.StartupProfileCache.saveHiddenHomeCatalogs(getApplication(), slotId, immediateHidden)
    viewModelScope.launch {
      prefsRepository.setHomeRowHidden(canonical, hidden)
    }
  }

  fun toggleHomeFeedRow(rowId: String) {
    viewModelScope.launch {
      val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows)
      val canonical = HomeFeedCatalogs.canonicalRowId(rowId)
      val currentlyHidden = canonical in uiState.value.preferences.hiddenHomeCatalogIds
      val target = current.firstOrNull { HomeFeedCatalogs.canonicalRowId(it.id) == canonical }
      val nextEnabled = if (target != null) !(target.enabled && !currentlyHidden) else currentlyHidden
      val updated = current.map { row ->
        if (HomeFeedCatalogs.canonicalRowId(row.id) == canonical) row.copy(enabled = nextEnabled) else row
      }
      prefsRepository.saveHomeFeedRows(updated)
      prefsRepository.setHomeRowHidden(canonical, hidden = !nextEnabled)
    }
  }

  fun setAllAddonHomeRowsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows)
      val changes = mutableMapOf<String, Boolean>()
      val updated = current.map { row ->
        if (with(HomeFeedCatalogs) { row.isAddonCatalog() }) {
          changes[row.id] = !enabled
          row.copy(enabled = enabled)
        } else row
      }
      prefsRepository.saveHomeFeedRows(updated)
      prefsRepository.setHomeCatalogsHiddenBulk(changes)
    }
  }

  fun setAddonSourceGroupEnabled(groupLabel: String, enabled: Boolean) {
    viewModelScope.launch {
      val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows)
      val changes = mutableMapOf<String, Boolean>()
      val updated = current.map { row ->
        val rowGroup = HomeFeedCatalogs.normalizeSourceGroupLabel(row.sourceName)
        if (row.companyOrPlatform == null && rowGroup.equals(groupLabel, ignoreCase = true)) {
          changes[row.id] = !enabled
          row.copy(enabled = enabled)
        } else {
          row
        }
      }
      prefsRepository.saveHomeFeedRows(updated)
      prefsRepository.setHomeCatalogsHiddenBulk(changes)
    }
  }

  fun setShowHomeContinueWatching(visible: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeContinueWatching(visible) }
  }

  fun setShowHomeLiveNow(visible: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeLiveNow(visible) }
  }

  fun setShowHomeActors(visible: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeActors(visible) }
  }

  fun setShowHomePlatforms(visible: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomePlatforms(visible) }
  }

  fun setShowHomeProductionHouses(visible: Boolean) {
    viewModelScope.launch { prefsRepository.setShowHomeProductionHouses(visible) }
  }

  fun setHomeCatalogLayout(layout: com.example.data.model.HomeCatalogLayoutOption) {
    viewModelScope.launch { prefsRepository.setHomeCatalogLayout(layout) }
  }

  fun setEpisodeCardStyle(style: com.example.data.model.EpisodeCardStyleOption) {
    viewModelScope.launch { prefsRepository.setEpisodeCardStyle(style) }
  }

  fun moveHomeFeedRowUp(rowId: String) {
    viewModelScope.launch {
      val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows).toMutableList()
      val idx = current.indexOfFirst { it.id == rowId }
      if (idx > 0) {
        val prev = current[idx - 1]
        current[idx - 1] = current[idx]
        current[idx] = prev
        prefsRepository.saveHomeFeedRows(current)
      }
    }
  }

  fun moveHomeFeedRowDown(rowId: String) {
    viewModelScope.launch {
      val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows).toMutableList()
      val idx = current.indexOfFirst { it.id == rowId }
      if (idx in 0 until current.lastIndex) {
        val next = current[idx + 1]
        current[idx + 1] = current[idx]
        current[idx] = next
        prefsRepository.saveHomeFeedRows(current)
      }
    }
  }

  fun reorderHomeFeedRows(reordered: List<HomeFeedRowPref>) {
    if (reordered.isEmpty()) return
    viewModelScope.launch {
      prefsRepository.saveHomeFeedRows(reordered)
    }
  }

  fun setHomeSectionEnabled(sectionId: String, enabled: Boolean) {
    when (sectionId) {
      HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> {
        setShowHomeContinueWatching(enabled)
        setHomeRowHidden(sectionId, !enabled)
      }
      HomeFeedCatalogs.SECTION_LIVE_NOW -> {
        setShowHomeLiveNow(enabled)
        setHomeRowHidden(sectionId, !enabled)
      }
      HomeFeedCatalogs.SECTION_ACTORS -> {
        setShowHomeActors(enabled)
        setHomeRowHidden(sectionId, !enabled)
      }
      HomeFeedCatalogs.SECTION_PLATFORMS -> {
        setShowHomePlatforms(enabled)
        setHomeRowHidden(sectionId, !enabled)
      }
      HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES -> {
        setShowHomeProductionHouses(enabled)
        setHomeRowHidden(sectionId, !enabled)
      }
      else -> {
        viewModelScope.launch {
          val canonical = HomeFeedCatalogs.canonicalRowId(sectionId)
          val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows)
          val updated = current.map { row ->
            if (HomeFeedCatalogs.canonicalRowId(row.id) == canonical) row.copy(enabled = enabled) else row
          }
          prefsRepository.saveHomeFeedRows(updated)
          prefsRepository.setHomeRowHidden(canonical, hidden = !enabled)
        }
      }
    }
  }

  fun reorderActiveHomeSections(reorderedActiveIds: List<String>) {
    if (reorderedActiveIds.isEmpty()) return
    viewModelScope.launch {
      val prefs = uiState.value.preferences
      val allRows = HomeFeedCatalogs.mergeWithDefaults(prefs.homeFeedRows)
      val currentFullOrder = HomeFeedCatalogs.mergeSectionOrder(prefs.homeSectionOrder, allRows)
      val activeSet = reorderedActiveIds.toSet()
      val disabledIds = currentFullOrder.filter { it !in activeSet }
      val newFullOrder = (reorderedActiveIds + disabledIds).distinct()
      prefsRepository.saveHomeSectionOrder(newFullOrder)

      // Also sync catalog row order so VodViewModel/Hero pickers stay aligned
      val rowMap = allRows.associateBy { it.id }
      val reorderedCatalogIds = reorderedActiveIds.filter { it in rowMap }
      val remainingCatalogRows = allRows.filter { it.id !in reorderedCatalogIds }
      val syncedRows = reorderedCatalogIds.mapNotNull { rowMap[it] } + remainingCatalogRows
      prefsRepository.saveHomeFeedRows(syncedRows)
    }
  }

  fun moveActiveHomeSection(sectionId: String, moveUp: Boolean) {
    viewModelScope.launch {
      val prefs = uiState.value.preferences
      val allRows = HomeFeedCatalogs.mergeWithDefaults(prefs.homeFeedRows)
      val fullOrder = HomeFeedCatalogs.mergeSectionOrder(prefs.homeSectionOrder, allRows)
      val activeIds =
        fullOrder.filter { id ->
          when (id) {
            HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> prefs.showHomeContinueWatching
            HomeFeedCatalogs.SECTION_LIVE_NOW -> prefs.showHomeLiveNow
            HomeFeedCatalogs.SECTION_ACTORS -> prefs.showHomeActors
            HomeFeedCatalogs.SECTION_PLATFORMS -> prefs.showHomePlatforms
            HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES -> prefs.showHomeProductionHouses
            else -> allRows.firstOrNull { it.id == id }?.enabled == true
          }
        }.toMutableList()
      val idx = activeIds.indexOf(sectionId)
      val targetIdx = if (moveUp) idx - 1 else idx + 1
      if (idx in activeIds.indices && targetIdx in activeIds.indices) {
        val temp = activeIds[targetIdx]
        activeIds[targetIdx] = activeIds[idx]
        activeIds[idx] = temp
        reorderActiveHomeSections(activeIds)
      }
    }
  }

  fun importRankingSkinJson(rawJson: String): Result<com.example.data.model.RankingSkin> {
    val parsed = com.example.data.model.RankingSkinCodec.parseAndSanitize(rawJson)
    parsed.onSuccess { skin ->
      viewModelScope.launch {
        val current = uiState.value.preferences.customRankingSkins
        val updated = com.example.data.model.RankingSkinCodec.sanitizeList(listOf(skin) + current)
        prefsRepository.saveCustomRankingSkins(updated, activeSkinId = skin.id)
      }
    }
    return parsed
  }

  fun selectRankingSkin(skinId: String?) {
    viewModelScope.launch {
      val cleanId = skinId?.trim()?.takeIf { id ->
        id.isNotBlank() && uiState.value.preferences.customRankingSkins.any { it.id == id }
      }
      prefsRepository.setActiveRankingSkinId(cleanId)
    }
  }

  fun deleteRankingSkin(skinId: String) {
    viewModelScope.launch {
      val prefs = uiState.value.preferences
      val remaining = prefs.customRankingSkins.filterNot { it.id == skinId }
      val nextActive = if (prefs.activeRankingSkinId == skinId) null else prefs.activeRankingSkinId
      prefsRepository.saveCustomRankingSkins(remaining, activeSkinId = nextActive)
    }
  }

  fun setCatalogSize(size: CatalogSizeOption) {
    viewModelScope.launch { prefsRepository.setCatalogSize(size) }
  }

  fun setCatalogSizeFraction(fraction: Float) {
    viewModelScope.launch { prefsRepository.setCatalogSizeFraction(fraction) }
  }

  fun setCatalogCornerRadiusDp(radiusDp: Float) {
    viewModelScope.launch { prefsRepository.setCatalogCornerRadiusDp(radiusDp) }
  }

  fun setEntityHomeLayout(layout: com.example.data.model.EntityHomeLayoutOption) {
    viewModelScope.launch { prefsRepository.setEntityHomeLayout(layout) }
  }

  fun togglePinEntityToHome(entity: TmdbProductionEntity) {
    viewModelScope.launch {
      val wasPinned =
        uiState.value.preferences.favoriteEntities.any { it.pinnedRowId() == entity.pinnedRowId() }
      prefsRepository.togglePinEntityToHome(entity)
      showBanner(
        if (wasPinned) "Removed ${entity.name} from Home"
        else "Added ${entity.name} to Home"
      )
    }
  }

  fun resetHomeFeedRows() {
    viewModelScope.launch {
      prefsRepository.resetHomeFeedRows()
      prefsRepository.saveHomeSectionOrder(emptyList())
      syncAddonCatalogsToHomeFeedInternal(
        uiState.value.preferences.vodAddons,
        uiState.value.preferences.addonManifestUrl,
      )
      showBanner("Home feed reset to default")
    }
  }

  private suspend fun syncAddonCatalogsToHomeFeedInternal(
    addons: List<VodAddonConfig>,
    cncManifestUrl: String,
  ) {
    val discovered =
      runCatching {
        StremioAddonClient().discoverAddonHomeFeedRows(addons, cncManifestUrl)
      }.getOrDefault(emptyList())
    val activeUrls =
      (addons.filter { it.enabled }.map { it.manifestUrl } + listOfNotNull(cncManifestUrl.takeIf { it.isNotBlank() }))
        .map { it.trim().substringBefore('?').trimEnd('/') }
        .toSet()
    val hiddenIds = runCatching { prefsRepository.getHiddenHomeCatalogIds() }.getOrDefault(emptySet())
    val current = HomeFeedCatalogs.mergeWithDefaults(uiState.value.preferences.homeFeedRows).toMutableList()
    var changed = false
    val cleaned =
      current.filter { row ->
        if (row.addonManifestUrl.isNullOrBlank()) true
        else {
          val base = row.addonManifestUrl.trim().substringBefore('?').trimEnd('/')
          val keep = base in activeUrls
          if (!keep) changed = true
          keep
        }
      }.map { row ->
        val isHidden = HomeFeedCatalogs.canonicalRowId(row.id) in hiddenIds
        if (isHidden && row.enabled) {
          changed = true
          row.copy(enabled = false)
        } else {
          row
        }
      }.toMutableList()

    val existingById = cleaned.associateBy { it.id }
    val newRows = mutableListOf<HomeFeedRowPref>()
    for (row in discovered) {
      if (!existingById.containsKey(row.id)) {
        val isHidden = HomeFeedCatalogs.canonicalRowId(row.id) in hiddenIds
        newRows.add(if (isHidden) row.copy(enabled = false) else row)
        changed = true
      }
    }
    if (changed) {
      val insertAt = (cleaned.indexOfFirst { it.id == HomeFeedCatalogs.ROW_TOP_10_WEEK } + 1).coerceAtLeast(0)
      cleaned.addAll(insertAt, newRows)
      prefsRepository.saveHomeFeedRows(cleaned)
    }
  }

  fun toggleVodAddon(manifestUrl: String) {
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.vodAddons.map { addon ->
          if (addon.manifestUrl.equals(manifestUrl, ignoreCase = true)) {
            addon.copy(enabled = !addon.enabled)
          } else {
            addon
          }
        }
      prefsRepository.saveVodAddons(updated)
      syncAddonCatalogsToHomeFeedInternal(updated, uiState.value.preferences.addonManifestUrl)
    }
  }

  fun removeVodAddon(manifestUrl: String) {
    if (manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true)) {
      showBanner("Cinemeta is the default metadata addon")
      return
    }
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.vodAddons.filterNot {
          it.manifestUrl.equals(manifestUrl, ignoreCase = true)
        }
      prefsRepository.saveVodAddons(updated)
      syncAddonCatalogsToHomeFeedInternal(updated, uiState.value.preferences.addonManifestUrl)
      showBanner("Removed addon")
    }
  }

  fun updateVodAddonCustomLogo(manifestUrl: String, customLogoUrl: String?) {
    val cleanLogo = customLogoUrl?.trim()?.takeIf { it.isNotBlank() }
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.vodAddons.map { addon ->
          if (addon.manifestUrl.equals(manifestUrl, ignoreCase = true)) {
            addon.copy(customLogoUrl = cleanLogo)
          } else {
            addon
          }
        }
      prefsRepository.saveVodAddons(updated)
      showBanner(
        if (cleanLogo != null) "Custom addon logo saved" else "Reverted to default addon logo"
      )
    }
  }

  fun setShowStreamSourceLogos(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepository.setShowStreamSourceLogos(enabled)
    }
  }

  fun saveGlobalStreamFormat(format: StreamFormatConfig) {
    viewModelScope.launch {
      prefsRepository.saveGlobalStreamFormat(format)
      showBanner("Stream formatter updated")
    }
  }

  fun savePerAddonStreamFormat(sourceKey: String, format: StreamFormatConfig?) {
    viewModelScope.launch {
      prefsRepository.savePerAddonStreamFormat(sourceKey, format)
      showBanner(
        if (format == null) "Reset $sourceKey to global formatter"
        else "Saved custom formatter for $sourceKey"
      )
    }
  }

  private fun CsRepoFetchResult.toVistaModels(
    shortcodeHint: String? = null,
  ): Pair<CloudStreamRepo, List<CloudStreamExtension>> {
    val cleanShortcode =
      shortcodeHint
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.contains('/') && !it.contains('.') }
    val vistaRepo =
      CloudStreamRepo(
        url = repo.url,
        name = repo.name,
        description = repo.description.takeIf { it.isNotBlank() },
        shortcode = cleanShortcode,
        enabled = true,
        lastSyncedMs = System.currentTimeMillis(),
      )
    val exts =
      plugins
        .filter { it.working }
        .map { p ->
          val keyName = p.internalName.ifBlank { p.name }
          val extId =
            "${repo.url.hashCode().toUInt().toString(16)}_${keyName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
          CloudStreamExtension(
            id = extId,
            name = p.name,
            internalName = keyName,
            url = p.url,
            repoUrl = repo.url,
            repoName = repo.name,
            iconUrl = p.iconUrl,
            description = p.description.takeIf { it.isNotBlank() },
            tvTypes = p.tvTypes.ifEmpty { listOf("Movie", "TvSeries") },
            language = p.language.ifBlank { "en" },
            version = p.version.coerceAtLeast(1),
            installed = false,
            enabled = true,
            showOnHome = false,
          )
        }
        .distinctBy { it.id }
    return vistaRepo to exts
  }

  private fun CloudStreamExtension.toCsPlugin(): CsPlugin =
    CsPlugin(
      name = name,
      internalName = internalName.ifBlank { name },
      url = url,
      version = version,
      description = description.orEmpty(),
      language = language,
      tvTypes = tvTypes,
      iconUrl = iconUrl,
      working = true,
    )

  private suspend fun downloadCs3WithOkHttp(url: String, dest: File) =
    withContext(Dispatchers.IO) {
      val req =
        Request.Builder()
          .url(url.trim())
          .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
          .build()
      PlaybackNet.client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          throw IOException("HTTP ${resp.code} downloading plugin")
        }
        dest.parentFile?.mkdirs()
        dest.outputStream().use { out ->
          resp.body.byteStream().copyTo(out)
        }
      }
      if (!dest.exists() || dest.length() == 0L) {
        throw IOException("Downloaded plugin archive is empty")
      }
    }

  fun addCloudStreamRepo(rawUrlOrShortcode: String) {
    val trimmed = rawUrlOrShortcode.trim()
    if (trimmed.isBlank()) {
      showBanner("Enter a repo URL or shortcode")
      return
    }
    if (localState.value.isSyncingCloudStream) return
    viewModelScope.launch {
      localState.update { it.copy(isSyncingCloudStream = true) }
      val result =
        try {
          Result.success(Cloudstream.fetchRepo(trimmed).toVistaModels(shortcodeHint = trimmed))
        } catch (ce: CancellationException) {
          localState.update { it.copy(isSyncingCloudStream = false) }
          throw ce
        } catch (t: Throwable) {
          Result.failure(t)
        }
      result.fold(
        onSuccess = { (repo, extensions) ->
          val prefs = uiState.value.preferences
          val updatedRepos =
            (listOf(repo) + prefs.cloudStreamRepos.filterNot { it.url.equals(repo.url, ignoreCase = true) })
          val existingInstalledMap =
            prefs.cloudStreamExtensions.associateBy { it.id }
          val csHostInstalled =
            runCatching { CsHost.listInstalled(getApplication()) }.getOrDefault(emptyList())
          val csHost = CsHost.get(getApplication())
          val repoTag = csHost.tag(repo.url)
          val mergedRepoExts =
            extensions.map { ext ->
              val prev = existingInstalledMap[ext.id]
              val installedOnDisk =
                csHostInstalled.any {
                  it.internalName.equals(ext.internalName.ifBlank { ext.name }, ignoreCase = true) &&
                    it.repoTag == repoTag
                }
              if (prev != null) {
                ext.copy(
                  installed = prev.installed || installedOnDisk,
                  enabled = prev.enabled,
                  showOnHome = prev.showOnHome,
                  homeCatalogSections = prev.homeCatalogSections,
                )
              } else {
                ext.copy(installed = installedOnDisk)
              }
            }
          val otherExts =
            prefs.cloudStreamExtensions.filterNot { it.repoUrl.equals(repo.url, ignoreCase = true) }
          prefsRepository.saveCloudStreamRepos(updatedRepos)
          prefsRepository.saveCloudStreamExtensions(otherExts + mergedRepoExts)
          localState.update { it.copy(isSyncingCloudStream = false) }
          showBanner("Synced ${repo.name} (${mergedRepoExts.size} sources)")
        },
        onFailure = { err ->
          localState.update { it.copy(isSyncingCloudStream = false) }
          showBanner("CloudStream sync failed: ${err.localizedMessage ?: "Invalid repo/shortcode"}")
        },
      )
    }
  }

  fun refreshCloudStreamRepos() {
    val repos = uiState.value.preferences.cloudStreamRepos
    if (repos.isEmpty()) {
      showBanner("No CloudStream repositories added yet")
      return
    }
    if (localState.value.isSyncingCloudStream) return
    viewModelScope.launch {
      localState.update { it.copy(isSyncingCloudStream = true) }
      val prefs = uiState.value.preferences
      val existingMap = prefs.cloudStreamExtensions.associateBy { it.id }
      val newRepos = mutableListOf<CloudStreamRepo>()
      val newExtensions = mutableListOf<CloudStreamExtension>()
      var okCount = 0
      for (repo in repos) {
        val res =
          try {
            Result.success(Cloudstream.fetchRepo(repo.url).toVistaModels(shortcodeHint = repo.shortcode))
          } catch (ce: CancellationException) {
            localState.update { it.copy(isSyncingCloudStream = false) }
            throw ce
          } catch (t: Throwable) {
            Result.failure(t)
          }
        res.fold(
          onSuccess = { (freshRepo, exts) ->
            okCount++
            newRepos.add(freshRepo.copy(enabled = repo.enabled, shortcode = repo.shortcode ?: freshRepo.shortcode))
            newExtensions.addAll(
              exts.map { ext ->
                val prev = existingMap[ext.id]
                if (prev != null) {
                  ext.copy(
                    installed = prev.installed,
                    enabled = prev.enabled,
                    showOnHome = prev.showOnHome,
                    homeCatalogSections = prev.homeCatalogSections,
                  )
                } else {
                  ext
                }
              }
            )
          },
          onFailure = {
            newRepos.add(repo)
            newExtensions.addAll(prefs.cloudStreamExtensions.filter { it.repoUrl.equals(repo.url, ignoreCase = true) })
          },
        )
      }
      prefsRepository.saveCloudStreamRepos(newRepos.distinctBy { it.url })
      prefsRepository.saveCloudStreamExtensions(newExtensions.distinctBy { it.id })
      localState.update { it.copy(isSyncingCloudStream = false) }
      showBanner("Refreshed $okCount of ${repos.size} CloudStream repos")
    }
  }

  fun refreshSingleCloudStreamRepo(repoUrl: String) {
    val cleanUrl = repoUrl.trim()
    if (cleanUrl.isBlank() || localState.value.isSyncingCloudStream) return
    val prefs = uiState.value.preferences
    val targetRepo = prefs.cloudStreamRepos.firstOrNull { it.url.equals(cleanUrl, ignoreCase = true) }
    viewModelScope.launch {
      localState.update { it.copy(isSyncingCloudStream = true) }
      val res =
        try {
          Result.success(
            Cloudstream.fetchRepo(targetRepo?.url ?: cleanUrl).toVistaModels(shortcodeHint = targetRepo?.shortcode)
          )
        } catch (ce: CancellationException) {
          localState.update { it.copy(isSyncingCloudStream = false) }
          throw ce
        } catch (t: Throwable) {
          Result.failure(t)
        }
      res.fold(
        onSuccess = { (freshRepo, exts) ->
          val existingMap = prefs.cloudStreamExtensions.associateBy { it.id }
          val mergedRepo =
            freshRepo.copy(
              enabled = targetRepo?.enabled ?: true,
              shortcode = targetRepo?.shortcode ?: freshRepo.shortcode,
            )
          val updatedRepos =
            prefs.cloudStreamRepos.map { existing ->
              if (existing.url.equals(cleanUrl, ignoreCase = true)) mergedRepo else existing
            }.ifEmpty { listOf(mergedRepo) }
          val mergedExts =
            exts.map { ext ->
              val prev = existingMap[ext.id]
              if (prev != null) {
                ext.copy(
                  installed = prev.installed,
                  enabled = prev.enabled,
                  showOnHome = prev.showOnHome,
                  homeCatalogSections = prev.homeCatalogSections,
                )
              } else {
                ext
              }
            }
          val otherExts =
            prefs.cloudStreamExtensions.filterNot {
              it.repoUrl.equals(cleanUrl, ignoreCase = true) ||
                it.repoUrl.equals(mergedRepo.url, ignoreCase = true)
            }
          prefsRepository.saveCloudStreamRepos(updatedRepos.distinctBy { it.url })
          prefsRepository.saveCloudStreamExtensions((otherExts + mergedExts).distinctBy { it.id })
          localState.update { it.copy(isSyncingCloudStream = false) }
          showBanner("Synced ${mergedRepo.name} (${mergedExts.size} sources)")
        },
        onFailure = { err ->
          localState.update { it.copy(isSyncingCloudStream = false) }
          showBanner("Sync failed: ${err.localizedMessage ?: "Unable to refresh repo"}")
        },
      )
    }
  }

  fun removeCloudStreamRepo(repoUrl: String) {
    viewModelScope.launch {
      val prefs = uiState.value.preferences
      val removedExts = prefs.cloudStreamExtensions.filter { it.repoUrl.equals(repoUrl, ignoreCase = true) }
      val pluginManager = CloudStreamPluginManager.getInstanceOrNull()
      runCatching { CsHost.get(getApplication()).uninstallRepo(repoUrl) }
      removedExts.forEach { ext ->
        if (ext.installed) {
          runCatching { pluginManager?.uninstallPlugin(ext) }
        }
      }
      prefsRepository.saveCloudStreamRepos(
        prefs.cloudStreamRepos.filterNot { it.url.equals(repoUrl, ignoreCase = true) }
      )
      prefsRepository.saveCloudStreamExtensions(
        prefs.cloudStreamExtensions.filterNot { it.repoUrl.equals(repoUrl, ignoreCase = true) }
      )
      showBanner("Removed CloudStream repository")
    }
  }

  fun toggleCloudStreamExtensionInstalled(extensionId: String) {
    viewModelScope.launch {
      val current = uiState.value.preferences.cloudStreamExtensions
      val target = current.firstOrNull { it.id == extensionId } ?: return@launch
      val pluginManager = CloudStreamPluginManager.getInstanceOrNull()
      val csHost = CsHost.get(getApplication())

      if (!target.installed) {
        if (CloudStreamPluginManager.isBinaryPluginUrl(target.url)) {
          showBanner("Installing ${target.name}…")
          val installResult =
            try {
              Result.success(
                csHost.install(target.toCsPlugin(), target.repoUrl, ::downloadCs3WithOkHttp)
              )
            } catch (ce: CancellationException) {
              throw ce
            } catch (t: Throwable) {
              Result.failure(t)
            }
          if (installResult.isFailure) {
            val errMsg = installResult.exceptionOrNull()?.localizedMessage?.take(90) ?: "Failed to load .cs3"
            showBanner("Install failed: $errMsg")
            return@launch
          }
          val providerCount = installResult.getOrDefault(0)
          val updated =
            current.map { ext ->
              if (ext.id == extensionId) ext.copy(installed = true, enabled = true) else ext
            }
          prefsRepository.saveCloudStreamExtensions(updated)
          showBanner(
            if (providerCount > 0) "Installed ${target.name} ($providerCount provider${if (providerCount == 1) "" else "s"})"
            else "Installed ${target.name}"
          )
        } else {
          val updated =
            current.map { ext ->
              if (ext.id == extensionId) ext.copy(installed = true, enabled = true) else ext
            }
          prefsRepository.saveCloudStreamExtensions(updated)
          showBanner("Installed ${target.name}")
        }
      } else {
        runCatching { csHost.uninstall(target.toCsPlugin(), target.repoUrl) }
        runCatching { pluginManager?.uninstallPlugin(target) }
        val updated =
          current.map { ext ->
            if (ext.id == extensionId) ext.copy(installed = false) else ext
          }
        prefsRepository.saveCloudStreamExtensions(updated)
        showBanner("Uninstalled ${target.name}")
      }
    }
  }

  fun toggleCloudStreamExtensionEnabled(extensionId: String) {
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.cloudStreamExtensions.map { ext ->
          if (ext.id == extensionId) ext.copy(enabled = !ext.enabled) else ext
        }
      prefsRepository.saveCloudStreamExtensions(updated)
      launch(Dispatchers.IO) {
        runCatching { CsHost.get(getApplication()).ensureLoaded() }
        runCatching { CloudStreamPluginManager.getInstanceOrNull()?.syncInstalledPlugins(updated) }
      }
    }
  }

  fun toggleCloudStreamExtensionShowOnHome(extensionId: String) {
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.cloudStreamExtensions.map { ext ->
          if (ext.id == extensionId) ext.copy(showOnHome = !ext.showOnHome) else ext
        }
      prefsRepository.saveCloudStreamExtensions(updated)
    }
  }

  fun toggleCloudStreamCatalogRowOnHome(extensionId: String, sectionTitle: String) {
    val cleanSection = sectionTitle.trim()
    if (cleanSection.isBlank()) return
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.cloudStreamExtensions.map { ext ->
          if (ext.id != extensionId) {
            ext
          } else {
            val currentRows = ext.homeCatalogSections.toMutableList()
            val existingIdx = currentRows.indexOfFirst { it.equals(cleanSection, ignoreCase = true) }
            if (existingIdx >= 0) {
              currentRows.removeAt(existingIdx)
            } else {
              currentRows.add(cleanSection)
            }
            ext.copy(homeCatalogSections = currentRows)
          }
        }
      prefsRepository.saveCloudStreamExtensions(updated)
    }
  }

  fun saveAndVerifyTmdbApiKey(rawKey: String) {
    val clean = rawKey.trim()
    tmdbVerifyJob?.cancel()
    if (clean.isBlank()) {
      localState.update { it.copy(tmdbConnectionStatus = TmdbConnectionStatus.INVALID) }
      return
    }
    localState.update { it.copy(tmdbConnectionStatus = TmdbConnectionStatus.VERIFYING) }
    tmdbVerifyJob =
      viewModelScope.launch {
        val isValid = tmdbService.verifyApiKey(clean)
        if (isValid) {
          prefsRepository.saveTmdbApiKey(clean)
          localState.update { it.copy(tmdbConnectionStatus = TmdbConnectionStatus.CONNECTED) }
        } else {
          localState.update { it.copy(tmdbConnectionStatus = TmdbConnectionStatus.INVALID) }
        }
      }
  }

  fun clearTmdbApiKey() {
    tmdbVerifyJob?.cancel()
    viewModelScope.launch {
      prefsRepository.clearTmdbApiKey()
      tmdbService.clearCaches()
      localState.update { it.copy(tmdbConnectionStatus = TmdbConnectionStatus.NONE) }
    }
  }

  fun saveFanartApiKey(rawKey: String) {
    val clean = rawKey.trim()
    viewModelScope.launch {
      prefsRepository.saveFanartApiKey(clean)
      showBanner(if (clean.isNotEmpty()) "Fanart.tv API key saved" else "Fanart.tv API key cleared")
    }
  }

  fun clearFanartApiKey() {
    viewModelScope.launch {
      prefsRepository.clearFanartApiKey()
      showBanner("Fanart.tv API key cleared")
    }
  }

  fun saveOmdbApiKey(rawKey: String) {
    val clean = rawKey.trim()
    viewModelScope.launch {
      prefsRepository.saveOmdbApiKey(clean)
      showBanner(if (clean.isNotEmpty()) "OMDb API key saved" else "OMDb API key cleared")
    }
  }

  fun clearOmdbApiKey() {
    viewModelScope.launch {
      prefsRepository.clearOmdbApiKey()
      showBanner("OMDb API key cleared")
    }
  }

  fun updateSubtitleStyle(style: SubtitleStyleConfig) {
    viewModelScope.launch(Dispatchers.IO) {
      prefsRepository.saveSubtitleStyle(style.sanitized())
    }
  }

  fun toggleLibraryItem(item: VodLibraryItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.libraryItems.toMutableList()
      val exists = current.any { it.id == item.id && it.type == item.type }
      if (exists) {
        current.removeAll { it.id == item.id && it.type == item.type }
        prefsRepository.saveLibraryItems(current)
        showBanner("Removed from Library")
      } else {
        current.add(0, item.copy(addedAtMs = System.currentTimeMillis()))
        prefsRepository.saveLibraryItems(current)
        showBanner("Saved to Library")
      }
    }
  }

  fun ensureLibraryItem(item: VodLibraryItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.libraryItems.toMutableList()
      if (current.none { it.id == item.id && it.type == item.type }) {
        current.add(0, item.copy(addedAtMs = System.currentTimeMillis()))
        prefsRepository.saveLibraryItems(current)
      }
    }
  }

  fun removeLibraryItem(id: String, type: String) {
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.libraryItems.filterNot { it.id == id && it.type == type }
      prefsRepository.saveLibraryItems(updated)
    }
  }

  fun toggleLibraryFavorite(item: VodLibraryItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.libraryItems.toMutableList()
      val idx = current.indexOfFirst { it.id == item.id && it.type.equals(item.type, ignoreCase = true) }
      val nextFav: Boolean
      if (idx >= 0) {
        val existing = current[idx]
        nextFav = !existing.isFavorite
        current[idx] = existing.copy(isFavorite = nextFav)
      } else {
        nextFav = true
        current.add(0, item.copy(isFavorite = true, addedAtMs = System.currentTimeMillis()))
      }
      prefsRepository.saveLibraryItems(current)
      showBanner(if (nextFav) "Added to Favorites" else "Removed from Favorites")
    }
  }

  fun setVodWatchStatus(type: String, id: String, title: String, status: WatchStatus?) {
    val key = vodContentKey(type, id)
    viewModelScope.launch {
      val updated = uiState.value.preferences.vodWatchStatuses.toMutableMap()
      if (status == null) {
        updated.remove(key)
        prefsRepository.saveVodWatchStatuses(updated)
        showBanner("Cleared status for $title")
      } else {
        updated[key] = status
        prefsRepository.saveVodWatchStatuses(updated)
        showBanner("$title · ${status.label}")
      }
    }
  }

  fun toggleVodWatched(type: String, id: String, title: String) {
    val key = vodContentKey(type, id)
    viewModelScope.launch {
      val updated = uiState.value.preferences.vodWatchStatuses.toMutableMap()
      val wasCompleted = updated[key] == WatchStatus.COMPLETED
      if (wasCompleted) {
        updated.remove(key)
        prefsRepository.saveVodWatchStatuses(updated)
        showBanner("Marked as Unwatched")
      } else {
        updated[key] = WatchStatus.COMPLETED
        prefsRepository.saveVodWatchStatuses(updated)
        showBanner("Marked as Watched")
      }
    }
  }

  fun toggleEpisodeWatched(episodeId: String) {
    if (episodeId.isBlank()) return
    viewModelScope.launch {
      val updated = uiState.value.preferences.watchedEpisodeIds.toMutableSet()
      if (!updated.add(episodeId)) {
        updated.remove(episodeId)
      }
      prefsRepository.saveWatchedEpisodeIds(updated)
    }
  }

  fun markActiveVodWatchedAtThreshold(
    detailSnapshot: VodDetailState?,
    nextEpisode: StremioVideo?,
  ) {
    val snapshot = detailSnapshot ?: return
    val metaType = snapshot.meta?.type?.ifBlank { snapshot.item.type } ?: snapshot.item.type
    val title = snapshot.meta?.name?.ifBlank { snapshot.item.name } ?: snapshot.item.name
    val itemId = snapshot.item.id
    val isSeries = metaType.equals("series", ignoreCase = true)
    val finishedEp = snapshot.selectedEpisode

    viewModelScope.launch {
      val prefs = uiState.value.preferences
      if (isSeries && finishedEp != null) {
        val updatedWatchedEps = prefs.watchedEpisodeIds.toMutableSet()
        val newlyAdded = updatedWatchedEps.add(finishedEp.id)
        if (newlyAdded) {
          prefsRepository.saveWatchedEpisodeIds(updatedWatchedEps)
        }
        val updatedCw = prefs.continueWatchingItems.toMutableList()
        updatedCw.removeAll { it.id == itemId && it.type.equals(metaType, ignoreCase = true) }
        if (nextEpisode != null) {
          val posterUrl = snapshot.meta?.poster ?: snapshot.item.poster
          val backdropUrl = snapshot.meta?.background ?: snapshot.item.background ?: posterUrl
          updatedCw.add(
            0,
            ContinueWatchingItem(
              id = itemId,
              type = metaType,
              name = title,
              poster = posterUrl,
              background = backdropUrl,
              episodeId = nextEpisode.id,
              season = nextEpisode.season ?: snapshot.selectedSeason,
              episode = nextEpisode.resolvedEpisodeNumber,
              episodeTitle = nextEpisode.displayTitle,
              positionMs = 0L,
              progressFraction = 0.02f,
              updatedAtMs = System.currentTimeMillis(),
            ),
          )
        } else {
          val statuses = prefs.vodWatchStatuses.toMutableMap()
          statuses[vodContentKey(metaType, itemId)] = WatchStatus.COMPLETED
          prefsRepository.saveVodWatchStatuses(statuses)
        }
        prefsRepository.saveContinueWatchingItems(updatedCw.take(20))
        if (newlyAdded) {
          val sNum = finishedEp.season ?: snapshot.selectedSeason
          showBanner("Marked S${sNum}E${finishedEp.resolvedEpisodeNumber} as Watched")
        }
      } else {
        val statuses = prefs.vodWatchStatuses.toMutableMap()
        val key = vodContentKey(metaType, itemId)
        val wasAlreadyCompleted = statuses[key] == WatchStatus.COMPLETED
        statuses[key] = WatchStatus.COMPLETED
        prefsRepository.saveVodWatchStatuses(statuses)
        val updatedCw =
          prefs.continueWatchingItems.filterNot {
            it.id == itemId && it.type.equals(metaType, ignoreCase = true)
          }
        if (updatedCw.size != prefs.continueWatchingItems.size) {
          prefsRepository.saveContinueWatchingItems(updatedCw)
        }
        if (!wasAlreadyCompleted) {
          showBanner("Marked $title as Watched")
        }
      }
    }
  }

  fun recordContinueWatching(item: ContinueWatchingItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.continueWatchingItems.toMutableList()
      current.removeAll { it.id == item.id && it.type == item.type }
      current.add(0, item.copy(updatedAtMs = System.currentTimeMillis()))
      prefsRepository.saveContinueWatchingItems(current.take(20))
    }
  }

  fun updateActiveVodProgress(
    positionMs: Long,
    durationMs: Long,
    audioLanguage: String? = null,
    selectedSubtitle: String? = null,
  ) {
    val playerState = localState.value.player
    if (!playerState.isVod) return
    val baseCw = playerState.activeContinueWatching ?: return
    val safeDur = durationMs.coerceAtLeast(0L)
    val safePos =
      if (safeDur > 0L) positionMs.coerceIn(0L, safeDur)
      else positionMs.coerceAtLeast(0L)
    val fraction =
      if (safeDur > 0L) (safePos.toFloat() / safeDur.toFloat()).coerceIn(0.01f, 1f)
      else baseCw.progressFraction
    val updated =
      baseCw.copy(
        positionMs = safePos,
        durationMs = if (safeDur > 0L) safeDur else baseCw.durationMs,
        progressFraction = fraction,
        streamUrl = playerState.activeStreamUrl ?: baseCw.streamUrl,
        streamHeaders = playerState.activeStreamHeaders.takeIf { it.isNotEmpty() } ?: baseCw.streamHeaders,
        quality = playerState.detectedResolution ?: baseCw.quality,
        audioLanguage = audioLanguage?.takeIf { it.isNotBlank() } ?: baseCw.audioLanguage,
        selectedSubtitle = selectedSubtitle?.takeIf { it.isNotBlank() } ?: baseCw.selectedSubtitle,
        updatedAtMs = System.currentTimeMillis(),
      )
    localState.update {
      if (it.player.activeContinueWatching?.id == updated.id) {
        it.copy(player = it.player.copy(activeContinueWatching = updated))
      } else it
    }
    recordContinueWatching(updated)
  }

  fun consumeDirectResumeFallback(): ContinueWatchingItem? {
    val pending = localState.value.player.directResumeFallbackItem ?: return null
    localState.update {
      it.copy(
        player =
          it.player.copy(
            directResumeFallbackItem = null,
            isDirectResumeAttempt = false,
          )
      )
    }
    return pending
  }

  fun clearInitialSeekPosition() {
    localState.update {
      if (it.player.initialSeekPositionMs > 0L) {
        it.copy(player = it.player.copy(initialSeekPositionMs = 0L))
      } else it
    }
  }

  fun markDirectResumeSucceeded() {
    localState.update {
      if (it.player.isDirectResumeAttempt) {
        it.copy(player = it.player.copy(isDirectResumeAttempt = false))
      } else it
    }
  }

  fun removeContinueWatchingItem(id: String, type: String) {
    viewModelScope.launch {
      val updated =
        uiState.value.preferences.continueWatchingItems.filterNot {
          it.id == id && it.type == type
        }
      prefsRepository.saveContinueWatchingItems(updated)
      showBanner("Removed from Continue Watching")
    }
  }

  fun restartContinueWatchingItem(item: ContinueWatchingItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.continueWatchingItems.toMutableList()
      current.removeAll { it.id == item.id && it.type == item.type }
      current.add(
        0,
        item.copy(
          positionMs = 0L,
          progressFraction = 0.0f,
          updatedAtMs = System.currentTimeMillis(),
        ),
      )
      prefsRepository.saveContinueWatchingItems(current.take(20))
    }
  }

  fun queueDownloadItem(item: VodDownloadItem) {
    viewModelScope.launch {
      val current = uiState.value.preferences.downloadItems.toMutableList()
      if (current.any { it.id == item.id }) {
        showBanner("Already in Downloads")
        return@launch
      }
      current.add(0, item.copy(addedAtMs = System.currentTimeMillis()))
      prefsRepository.saveDownloadItems(current)
      showBanner("Added to Downloads")
    }
  }

  fun removeDownloadItem(id: String) {
    viewModelScope.launch {
      val updated = uiState.value.preferences.downloadItems.filterNot { it.id == id }
      prefsRepository.saveDownloadItems(updated)
    }
  }

  fun playResolvedVodStream(
    title: String,
    subtitle: String,
    posterUrl: String?,
    stream: ResolvedStream,
    allStreams: List<ResolvedStream>,
    selectedIndex: Int = 0,
    continueWatching: ContinueWatchingItem? = null,
    vodSourceResults: List<VodSourceResult> = emptyList(),
    isSeriesVod: Boolean = false,
    startPositionMs: Long = 0L,
    isDirectResume: Boolean = false,
  ) {
    resolveStreamJob?.cancel()
    markWatchedJob?.cancel()
    val matchedVodStream =
      vodSourceResults.flatMap { it.streams }.firstOrNull { it.stream.url == stream.url }
    val initialBadge =
      VodStreamParser.findGroupedVariantsForUrl(vodSourceResults, stream.url)
        .firstOrNull { it.stream.url == stream.url }
        ?.qualityBadge
        ?: matchedVodStream?.qualityBadge
        ?: VodStreamParser.detectQualityBadge(stream.label, stream.subtitle, stream.url)
          .takeUnless { it.equals("Auto", ignoreCase = true) }
    val cleanProvider =
      VodStreamParser.stripEmojisAndSymbols(
        matchedVodStream?.sourceName ?: stream.label
      ).ifBlank { "Stream" }
    val detectedAudioLang =
      matchedVodStream?.parsedDetails?.audioLanguages?.firstOrNull()
        ?: continueWatching?.audioLanguage
    val enrichedCw =
      continueWatching?.copy(
        streamUrl = stream.url,
        streamHeaders = stream.headers.takeIf { it.isNotEmpty() },
        providerName = cleanProvider.takeIf { it.isNotBlank() } ?: continueWatching.providerName,
        quality = initialBadge ?: continueWatching.quality,
        audioLanguage = detectedAudioLang,
        positionMs = startPositionMs.coerceAtLeast(0L),
        updatedAtMs = System.currentTimeMillis(),
      )
    if (enrichedCw != null) {
      recordContinueWatching(enrichedCw)
      if (isSeriesVod) {
        saveSeriesStreamPreference(
          seriesId = enrichedCw.id,
          providerName = cleanProvider,
          audioLanguage = detectedAudioLang,
          resolution = initialBadge,
        )
      }
    }
    val transientChannel =
      Channel(
        id = "vod_${title.hashCode()}",
        number = 0,
        name = title,
        groupTitle = "VOD",
        logoUrl = posterUrl,
        streamUrl = stream.url,
        tvgId = "",
        language = "",
        playlistId = -1L,
        sourceType = ChannelSourceType.M3U,
        currentProgramTitle = subtitle,
        currentProgramDescription = stream.subtitle,
        providerTag = cleanProvider,
      )
    localState.update {
      it.copy(
        player =
          it.player.copy(
            activeChannel = transientChannel,
            isExpanded = true,
            isPlaying = true,
            isBuffering = true,
            isResolvingStream = false,
            playerError = null,
            showKeypad = false,
            resolvedStreams = allStreams,
            selectedStreamIndex = selectedIndex.coerceIn(0, (allStreams.size - 1).coerceAtLeast(0)),
            activeStreamUrl = stream.url,
            activeStreamHeaders = stream.headers,
            playbackAttempt = it.player.playbackAttempt + 1,
            detectedResolution = initialBadge,
            selectedVideoTrackId = null,
            videoTracks = emptyList(),
            streamSubtitleTracks = emptyList(),
            externalSubtitleTracks = emptyList(),
            subtitleTracks = emptyList(),
            selectedSubtitleTrackId = null,
            isVod = true,
            isSeriesVod = isSeriesVod,
            vodSourceResults = vodSourceResults,
            activeContinueWatching = enrichedCw,
            initialSeekPositionMs = startPositionMs.coerceAtLeast(0L),
            isDirectResumeAttempt = isDirectResume,
            directResumeFallbackItem = null,
          )
      )
    }
  }

  fun saveAndRefreshAddon(
    manifestUrl: String,
    clownIptvEnabled: Boolean,
    jioTvPlusEnabled: Boolean,
    onlySelectedProviders: Boolean,
  ) {
    val client = StremioAddonClient()
    val rawTrimmed = manifestUrl.trim()
    if (client.isCloudStreamRepoUrl(rawTrimmed)) {
      localState.update {
        it.copy(
          addonState =
            AddonConnectionState.Error(
              "Raw CloudStream (.cs3) repo JSON detected. Load it via CNCVerse Bridge or Settings → CNCVerse & CloudStream (.cs3) instead."
            )
        )
      }
      showBanner("Use CNCVerse Bridge or CloudStream (.cs3) for repo.json URLs")
      return
    }
    val cleanedUrl = client.normalizeManifestUrl(rawTrimmed)
    viewModelScope.launch {
      prefsRepository.saveAddonSettings(
        manifestUrl = cleanedUrl,
        clownIptvEnabled = clownIptvEnabled,
        jioTvPlusEnabled = jioTvPlusEnabled,
        onlySelectedProviders = onlySelectedProviders,
      )
      syncAddonInternal(
        manifestUrl = cleanedUrl,
        clownEnabled = clownIptvEnabled,
        jioEnabled = jioTvPlusEnabled,
        onlySelected = onlySelectedProviders,
        showToast = true,
      )
    }
  }

  private suspend fun syncAddonInternal(
    manifestUrl: String,
    clownEnabled: Boolean,
    jioEnabled: Boolean,
    onlySelected: Boolean,
    showToast: Boolean,
  ) {
    localState.update {
      it.copy(
        addonState = AddonConnectionState.Loading("Connecting & syncing live catalogs…"),
      )
    }
    when (
      val result =
        repository.syncStremioAddon(
          rawManifestUrl = manifestUrl,
          includeClownIptv = clownEnabled,
          includeJioTvPlus = jioEnabled,
          onlySelectedProviders = onlySelected,
        )
    ) {
      is AddonSyncResult.Success -> {
        prefsRepository.saveAddonMetadata(result.addonName, result.addonVersion)
        localState.update {
          it.copy(
            addonState =
              AddonConnectionState.Connected(
                addonName = result.addonName,
                addonVersion = result.addonVersion,
                catalogCount = result.catalogCount,
                channelCount = result.channelCount,
                note = result.note,
                logoUrl = result.logoUrl,
              ),
            statusBanner =
              if (showToast) "Loaded ${result.channelCount} channels from ${result.addonName}"
              else it.statusBanner,
          )
        }
      }
      is AddonSyncResult.ProfileRequired -> {
        localState.update {
          it.copy(
            addonState = AddonConnectionState.ProfileRequired(result.portalUrl, result.message),
            statusBanner = if (showToast) result.message else it.statusBanner,
          )
        }
      }
      is AddonSyncResult.Error -> {
        localState.update {
          it.copy(
            addonState = AddonConnectionState.Error(result.message),
            statusBanner = if (showToast) result.message else it.statusBanner,
          )
        }
      }
    }
  }

  fun saveAndRefreshEpg(rawUrl: String) {
    val cleaned = rawUrl.trim()
    viewModelScope.launch {
      prefsRepository.saveEpgSettings(cleaned)
      if (cleaned.isBlank()) {
        repository.syncEpgFromUrl("")
        localState.update {
          it.copy(
            epgState = EpgConnectionState.Idle,
            statusBanner = "EPG feed cleared",
          )
        }
        return@launch
      }
      localState.update { it.copy(epgState = EpgConnectionState.Loading("Downloading & parsing XMLTV EPG…")) }
      when (val result = repository.syncEpgFromUrl(cleaned)) {
        is EpgSyncResult.Success -> {
          prefsRepository.saveEpgSettings(cleaned, System.currentTimeMillis())
          localState.update {
            it.copy(
              epgState = EpgConnectionState.Connected(result.programCount, result.matchedChannelCount),
              statusBanner =
                "Loaded ${result.programCount} programs for ${result.matchedChannelCount} channels",
            )
          }
        }
        is EpgSyncResult.Error -> {
          localState.update {
            it.copy(
              epgState = EpgConnectionState.Error(result.message),
              statusBanner = result.message,
            )
          }
        }
      }
    }
  }

  fun playChannel(
    channel: Channel,
    expandPlayer: Boolean = true,
    forceRefreshStreams: Boolean = false,
  ) {
    resolveStreamJob?.cancel()
    markWatchedJob?.cancel()
    markWatchedJob =
      viewModelScope.launch {
        delay(900L)
        repository.markChannelWatched(channel.id)
        prefsRepository.setLastPlayedChannelId(channel.id)
      }

    if (channel.sourceType == ChannelSourceType.STREMIO) {
      localState.update {
        it.copy(
          player =
            it.player.copy(
              activeChannel = channel,
              isExpanded = expandPlayer,
              isPlaying = true,
              isBuffering = true,
              isResolvingStream = true,
              playerError = null,
              showKeypad = false,
              resolvedStreams = emptyList(),
              selectedStreamIndex = 0,
              activeStreamUrl = null,
              activeStreamHeaders = emptyMap(),
              selectedVideoTrackId = null,
              videoTracks = emptyList(),
              streamSubtitleTracks = emptyList(),
              externalSubtitleTracks = emptyList(),
              subtitleTracks = emptyList(),
              selectedSubtitleTrackId = null,
              isVod = false,
            )
        )
      }
      resolveStreamJob =
        viewModelScope.launch {
          val result =
            repository.resolveAddonStreams(channel, forceRefresh = forceRefreshStreams)
          result.fold(
            onSuccess = { streams ->
              if (streams.isEmpty()) {
                localState.update {
                  it.copy(
                    player =
                      it.player.copy(
                        isResolvingStream = false,
                        isBuffering = false,
                        isPlaying = false,
                        playerError = "Addon returned no playable stream URLs for this channel.",
                      )
                  )
                }
              } else {
                val chosen = streams.first()
                localState.update {
                  it.copy(
                    player =
                      it.player.copy(
                        isResolvingStream = false,
                        isBuffering = true,
                        isPlaying = true,
                        playerError = null,
                        resolvedStreams = streams,
                        selectedStreamIndex = 0,
                        activeStreamUrl = chosen.url,
                        activeStreamHeaders = chosen.headers,
                        playbackAttempt = it.player.playbackAttempt + 1,
                      )
                  )
                }
              }
            },
            onFailure = { error ->
              localState.update {
                it.copy(
                  player =
                    it.player.copy(
                      isResolvingStream = false,
                      isBuffering = false,
                      isPlaying = false,
                      playerError =
                        error.localizedMessage ?: "Failed to resolve live stream from addon.",
                    )
                )
              }
            },
          )
        }
    } else {
      localState.update {
        it.copy(
          player =
            it.player.copy(
              activeChannel = channel,
              isExpanded = expandPlayer,
              isPlaying = true,
              isBuffering = true,
              isResolvingStream = false,
              playerError = null,
              showKeypad = false,
              resolvedStreams = emptyList(),
              selectedStreamIndex = 0,
              activeStreamUrl = channel.streamUrl,
              activeStreamHeaders = emptyMap(),
              playbackAttempt = it.player.playbackAttempt + 1,
              selectedVideoTrackId = null,
              videoTracks = emptyList(),
              streamSubtitleTracks = emptyList(),
              externalSubtitleTracks = emptyList(),
              subtitleTracks = emptyList(),
              selectedSubtitleTrackId = null,
              isVod = false,
            )
        )
      }
    }
  }

  fun markStreamUnseekable(url: String): Int? {
    val cleanUrl = url.trim()
    if (cleanUrl.isBlank()) return null
    val current = localState.value.player
    val updatedBlacklist = current.unseekableStreamUrls + cleanUrl
    val filteredResolved = current.resolvedStreams.filterNot { it.url == cleanUrl }
    val filteredVodResults =
      current.vodSourceResults
        .map { group -> group.copy(streams = group.streams.filterNot { it.stream.url == cleanUrl }) }
        .filter { it.streams.isNotEmpty() }
    val nextIdx =
      filteredResolved
        .indexOfFirst { it.url.isNotBlank() && it.url !in updatedBlacklist }
        .takeIf { it >= 0 }
    localState.update { state ->
      val prevUrl = state.player.activeStreamUrl
      val newSelectedIndex =
        filteredResolved.indexOfFirst { it.url == prevUrl }.coerceAtLeast(0)
      state.copy(
        player =
          state.player.copy(
            unseekableStreamUrls = updatedBlacklist,
            resolvedStreams = filteredResolved,
            vodSourceResults = filteredVodResults,
            selectedStreamIndex = if (filteredResolved.isEmpty()) 0 else newSelectedIndex,
          )
      )
    }
    showBanner("This file is unseekable")
    return nextIdx
  }

  fun selectResolvedStream(index: Int) {
    val playerState = uiState.value.player
    val streams = playerState.resolvedStreams
    val chosen = streams.getOrNull(index) ?: return
    val matchedVod = playerState.vodSourceResults.flatMap { it.streams }.firstOrNull { it.stream.url == chosen.url }
    val provider = VodStreamParser.stripEmojisAndSymbols(matchedVod?.sourceName ?: chosen.label).ifBlank { "Stream" }
    val quality = matchedVod?.qualityBadge ?: VodStreamParser.detectQualityBadge(chosen.label, chosen.subtitle, chosen.url)
    val cleanTitle =
      VodStreamParser.stripEmojisAndSymbols(
        matchedVod?.title?.takeIf { it.isNotBlank() } ?: chosen.label
      ).ifBlank { provider }
    val cleanQuality = quality.takeUnless { q -> q.equals("Auto", ignoreCase = true) }
    val audioLang = matchedVod?.parsedDetails?.audioLanguages?.firstOrNull()
    val updatedChannel =
      playerState.activeChannel?.copy(
        streamUrl = chosen.url,
        providerTag = provider,
        currentProgramTitle = cleanTitle,
      )
    val updatedCw =
      playerState.activeContinueWatching?.copy(
        streamUrl = chosen.url,
        streamHeaders = chosen.headers.takeIf { it.isNotEmpty() },
        providerName = provider,
        quality = quality,
        audioLanguage = audioLang ?: playerState.activeContinueWatching.audioLanguage,
        updatedAtMs = System.currentTimeMillis(),
      )
    if (playerState.isSeriesVod && updatedCw != null) {
      saveSeriesStreamPreference(
        seriesId = updatedCw.id,
        providerName = provider,
        audioLanguage = audioLang,
        resolution = quality,
      )
    }
    localState.update {
      it.copy(
        player =
          it.player.copy(
            activeChannel = updatedChannel ?: it.player.activeChannel,
            selectedStreamIndex = index,
            activeStreamUrl = chosen.url,
            activeStreamHeaders = chosen.headers,
            isBuffering = true,
            isPlaying = true,
            playerError = null,
            showKeypad = false,
            playbackAttempt = it.player.playbackAttempt + 1,
            detectedResolution = cleanQuality,
            activeContinueWatching = updatedCw ?: it.player.activeContinueWatching,
          )
      )
    }
    if (updatedCw != null) {
      recordContinueWatching(updatedCw)
    }
    showBanner("Switched source: $provider")
  }

  fun retryActiveStream() {
    val playerState = uiState.value.player
    val channel = playerState.activeChannel ?: return
    if (channel.sourceType == ChannelSourceType.STREMIO) {
      repository.invalidateAddonStreamCache(channel)
      playChannel(
        channel = channel,
        expandPlayer = playerState.isExpanded,
        forceRefreshStreams = true,
      )
    } else {
      playChannel(channel, expandPlayer = playerState.isExpanded)
    }
  }

  fun playChannelByNumber(number: Int): Boolean {
    val state = uiState.value
    val target =
      state.playerSourceChannels.firstOrNull { it.number == number }
        ?: state.visibleChannels.firstOrNull { it.number == number }
        ?: state.channels.firstOrNull { it.number == number }
        ?: return false
    playChannel(target, expandPlayer = true)
    return true
  }

  fun stepChannel(delta: Int) {
    val state = uiState.value
    val list = state.playerSourceChannels.ifEmpty { state.visibleChannels.ifEmpty { state.channels } }
    val current = state.player.activeChannel ?: return
    if (list.isEmpty()) return
    val idx = list.indexOfFirst { it.id == current.id }
    val nextIdx = if (idx < 0) 0 else (idx + delta + list.size) % list.size
    playChannel(list[nextIdx], expandPlayer = state.player.isExpanded)
  }

  fun setPlayerExpanded(expanded: Boolean) {
    localState.update {
      it.copy(
        player =
          it.player.copy(
            isExpanded = expanded,
            isFullscreen = if (!expanded) false else it.player.isFullscreen,
            showKeypad = false,
          )
      )
    }
  }

  fun setFullscreen(fullscreen: Boolean) {
    localState.update {
      it.copy(
        player =
          it.player.copy(
            isFullscreen = fullscreen,
            isExpanded = if (fullscreen) true else it.player.isExpanded,
            showKeypad = false,
          )
      )
    }
  }

  fun toggleKeypad() {
    localState.update {
      it.copy(player = it.player.copy(showKeypad = !it.player.showKeypad))
    }
  }

  fun dismissKeypad() {
    localState.update {
      if (it.player.showKeypad) it.copy(player = it.player.copy(showKeypad = false)) else it
    }
  }

  fun setPlayingState(isPlaying: Boolean) {
    localState.update { it.copy(player = it.player.copy(isPlaying = isPlaying)) }
  }

  fun updatePlaybackStatus(isPlaying: Boolean, isBuffering: Boolean, error: String? = null) {
    val currentPlayer = localState.value.player
    if (error != null && currentPlayer.resolvedStreams.size > currentPlayer.selectedStreamIndex + 1) {
      // Auto-failover to backup stream source when primary returns 403 / HTTP failure
      val nextIndex = currentPlayer.selectedStreamIndex + 1
      val nextStream = currentPlayer.resolvedStreams[nextIndex]
      localState.update {
        it.copy(
          player =
            it.player.copy(
              selectedStreamIndex = nextIndex,
              activeStreamUrl = nextStream.url,
              activeStreamHeaders = nextStream.headers,
              isBuffering = true,
              isPlaying = true,
              playerError = null,
              playbackAttempt = it.player.playbackAttempt + 1,
            ),
          statusBanner = "Stream failed — trying ${nextStream.label}…",
        )
      }
      return
    }

    localState.update {
      it.copy(
        player =
          it.player.copy(
            isPlaying = isPlaying,
            isBuffering = if (it.player.isResolvingStream) true else isBuffering,
            playerError = error,
          )
      )
    }
  }

  fun handlePlaybackError(errorMessage: String) {
    val playerState = localState.value.player
    val nextIdx = playerState.selectedStreamIndex + 1
    if (nextIdx < playerState.resolvedStreams.size) {
      val nextStream = playerState.resolvedStreams[nextIdx]
      localState.update {
        it.copy(
          player =
            it.player.copy(
              selectedStreamIndex = nextIdx,
              activeStreamUrl = nextStream.url,
              activeStreamHeaders = nextStream.headers,
              isPlaying = true,
              isBuffering = true,
              playerError = null,
              playbackAttempt = it.player.playbackAttempt + 1,
            ),
          statusBanner = "Switching to backup source: ${nextStream.label}",
        )
      }
    } else if (playerState.isDirectResumeAttempt && playerState.activeContinueWatching != null) {
      val failedCw = playerState.activeContinueWatching
      localState.update {
        it.copy(
          player =
            PlayerUiState(
              directResumeFallbackItem = failedCw,
            ),
          statusBanner = "Saved source expired, opening sources...",
        )
      }
    } else {
      playerState.activeChannel?.let { repository.invalidateAddonStreamCache(it) }
      updatePlaybackStatus(isPlaying = false, isBuffering = false, error = errorMessage)
    }
  }

  fun setStreamQuality(quality: StreamQuality) {
    localState.update {
      it.copy(
        player =
          it.player.copy(
            quality = quality,
            selectedVideoTrackId = null,
          )
      )
    }
    showBanner("Stream quality set to ${quality.label}")
  }

  fun switchVodQualityVariant(variant: VodStreamItem) {
    val currentPlayer = uiState.value.player
    val currentStreams = currentPlayer.resolvedStreams
    val existingIdx = currentStreams.indexOfFirst { it.url == variant.stream.url }
    val updatedStreams =
      if (existingIdx >= 0) currentStreams else currentStreams + variant.stream
    val targetIndex =
      if (existingIdx >= 0) existingIdx else updatedStreams.lastIndex
    val cleanProvider =
      VodStreamParser.stripEmojisAndSymbols(variant.sourceName).ifBlank { "Stream" }
    val cleanTitle =
      VodStreamParser.stripEmojisAndSymbols(
        variant.title.takeIf { it.isNotBlank() } ?: variant.stream.label
      ).ifBlank { cleanProvider }
    val cleanQuality = variant.qualityBadge.takeUnless { q -> q.equals("Auto", ignoreCase = true) }
    val updatedChannel =
      currentPlayer.activeChannel?.copy(
        streamUrl = variant.stream.url,
        providerTag = cleanProvider,
        currentProgramTitle = cleanTitle,
      )
    val updatedCw =
      currentPlayer.activeContinueWatching?.copy(
        streamUrl = variant.stream.url,
        streamHeaders = variant.stream.headers.takeIf { it.isNotEmpty() },
        providerName = cleanProvider,
        quality = variant.qualityBadge,
        audioLanguage = variant.parsedDetails?.audioLanguages?.firstOrNull()
          ?: currentPlayer.activeContinueWatching.audioLanguage,
        updatedAtMs = System.currentTimeMillis(),
      )
    if (currentPlayer.isSeriesVod && updatedCw != null) {
      saveSeriesStreamPreference(
        seriesId = updatedCw.id,
        providerName = cleanProvider,
        audioLanguage = variant.parsedDetails?.audioLanguages?.firstOrNull(),
        resolution = variant.qualityBadge,
      )
    }
    localState.update {
      it.copy(
        player =
          it.player.copy(
            activeChannel = updatedChannel ?: it.player.activeChannel,
            resolvedStreams = updatedStreams,
            selectedStreamIndex = targetIndex,
            activeStreamUrl = variant.stream.url,
            activeStreamHeaders = variant.stream.headers,
            isBuffering = true,
            isPlaying = true,
            playerError = null,
            detectedResolution = cleanQuality,
            selectedVideoTrackId = null,
            playbackAttempt = it.player.playbackAttempt + 1,
            activeContinueWatching = updatedCw ?: it.player.activeContinueWatching,
          )
      )
    }
    if (updatedCw != null) {
      recordContinueWatching(updatedCw)
    }
    showBanner("Switched source: $cleanProvider · ${variant.qualityBadge}")
  }

  fun cycleAspectMode() {
    val nextMode = localState.value.player.aspectMode.next()
    localState.update { it.copy(player = it.player.copy(aspectMode = nextMode)) }
    showBanner("Aspect ratio: ${nextMode.label}")
  }

  fun updatePlaybackMeta(
    isSeekable: Boolean,
    audioTracks: List<AudioTrackOption>,
    videoTracks: List<VideoTrackOption> = localState.value.player.videoTracks,
    subtitleTracks: List<SubtitleTrackOption> = localState.value.player.subtitleTracks,
  ) {
    localState.update { current ->
      val prevSelectedAudio = current.player.selectedAudioTrackId
      val resolvedAudio =
        when {
          prevSelectedAudio != null && audioTracks.any { it.id == prevSelectedAudio } -> prevSelectedAudio
          else -> audioTracks.firstOrNull { t -> t.isSelected }?.id
        }
      val prevSelectedVideo = current.player.selectedVideoTrackId
      val resolvedVideo =
        prevSelectedVideo?.takeIf { id -> videoTracks.any { it.id == id } }
      val prevSelectedSub = current.player.selectedSubtitleTrackId
      val streamOnlySubs = subtitleTracks.filter { !it.isExternal }
      val incomingExternalSubs = subtitleTracks.filter { it.isExternal }
      val mergedExternalSubs =
        if (incomingExternalSubs.isEmpty()) current.player.externalSubtitleTracks
        else (current.player.externalSubtitleTracks + incomingExternalSubs).distinctBy { it.id }
      val mergedSubtitleTracks =
        com.example.ui.player.PlayerStartupSubtitles.mergeStreamAndAddonSubtitles(
          embeddedTracks = streamOnlySubs,
          externalTracks = mergedExternalSubs,
        )
      val resolvedSub =
        when {
          prevSelectedSub != null && mergedSubtitleTracks.any { it.id == prevSelectedSub } -> prevSelectedSub
          prevSelectedSub != null && com.example.ui.player.PlayerStartupSubtitles.isExternalTrackId(prevSelectedSub) -> prevSelectedSub
          else -> streamOnlySubs.firstOrNull { t -> t.isSelected }?.id
        }
      current.copy(
        player =
          current.player.copy(
            isSeekable = isSeekable,
            audioTracks = audioTracks,
            selectedAudioTrackId = resolvedAudio,
            streamSubtitleTracks = streamOnlySubs,
            externalSubtitleTracks = mergedExternalSubs,
            subtitleTracks = mergedSubtitleTracks,
            selectedSubtitleTrackId = resolvedSub,
            videoTracks = videoTracks,
            selectedVideoTrackId = resolvedVideo,
          )
      )
    }
  }

  fun upsertExternalSubtitleTrack(track: SubtitleTrackOption, selectImmediately: Boolean = true) {
    val extTrack = track.copy(isExternal = true)
    localState.update { current ->
      val updatedExternal =
        current.player.externalSubtitleTracks
          .filterNot {
            it.id == extTrack.id ||
              (!extTrack.externalUrl.isNullOrBlank() && it.externalUrl == extTrack.externalUrl)
          } + extTrack
      val merged =
        com.example.ui.player.PlayerStartupSubtitles.mergeStreamAndAddonSubtitles(
          embeddedTracks = current.player.streamSubtitleTracks,
          externalTracks = updatedExternal,
        )
      current.copy(
        player =
          current.player.copy(
            externalSubtitleTracks = updatedExternal,
            subtitleTracks = merged,
            selectedSubtitleTrackId = if (selectImmediately) extTrack.id else current.player.selectedSubtitleTrackId,
          )
      )
    }
  }

  fun setSelectedAudioTrackId(trackId: String?) {
    localState.update { it.copy(player = it.player.copy(selectedAudioTrackId = trackId)) }
  }

  fun setSelectedSubtitleTrackId(trackId: String?) {
    localState.update { it.copy(player = it.player.copy(selectedSubtitleTrackId = trackId)) }
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2f)
    localState.update { it.copy(player = it.player.copy(playbackSpeed = clamped)) }
  }

  fun setSelectedVideoTrackId(trackId: String?) {
    localState.update { it.copy(player = it.player.copy(selectedVideoTrackId = trackId)) }
  }

  fun setChannelResolution(channelId: String, videoHeight: Int) {
    if (channelId.isBlank() || videoHeight <= 0) return
    val formatted = formatVideoResolution(videoHeight)
    localState.update { current ->
      if (current.player.activeChannel?.id == channelId &&
        current.player.detectedResolution != formatted
      ) {
        current.copy(player = current.player.copy(detectedResolution = formatted))
      } else {
        current
      }
    }
    val existing = uiState.value.preferences.channelResolutions[channelId]
    if (existing == formatted) return
    viewModelScope.launch {
      prefsRepository.saveChannelResolution(channelId, formatted)
    }
  }

  fun setSleepTimer(minutes: Int?) {
    sleepTimerJob?.cancel()
    localState.update { it.copy(player = it.player.copy(sleepTimerMinutes = minutes)) }
    if (minutes != null && minutes > 0) {
      showBanner("Sleep timer set for $minutes min")
      sleepTimerJob =
        viewModelScope.launch {
          delay(minutes * 60_000L)
          localState.update {
            it.copy(
              player =
                it.player.copy(
                  isPlaying = false,
                  sleepTimerMinutes = null,
                ),
              statusBanner = "Playback paused by sleep timer",
            )
          }
        }
    } else {
      showBanner("Sleep timer cancelled")
    }
  }

  fun closePlayer() {
    resolveStreamJob?.cancel()
    markWatchedJob?.cancel()
    sleepTimerJob?.cancel()
    localState.update { it.copy(player = PlayerUiState()) }
  }

  fun toggleFavorite(channel: Channel) {
    viewModelScope.launch {
      repository.toggleFavorite(channel.id, channel.isFavorite)
    }
  }

  fun toggleChannelVisibility(channel: Channel) {
    if (channel.isHidden) unhideChannel(channel) else hideChannel(channel)
  }

  fun hideChannel(channel: Channel) {
    viewModelScope.launch {
      repository.setChannelHidden(channel.id, true)
      showBanner("Hidden ${channel.name} — restore anytime in Settings")
    }
  }

  fun unhideChannel(channel: Channel) {
    viewModelScope.launch {
      repository.setChannelHidden(channel.id, false)
      showBanner("Restored ${channel.name}")
    }
  }

  fun unhideAllChannels() {
    viewModelScope.launch {
      repository.unhideAllChannels()
      showBanner("All hidden channels restored")
    }
  }

  fun toggleCategoryVisibility(category: String) {
    if (category in uiState.value.preferences.hiddenCategories) {
      unhideCategory(category)
    } else {
      hideCategory(category)
    }
  }

  fun hideCategory(category: String) {
    if (category in setOf("All", "Favorites", "Recent")) return
    viewModelScope.launch {
      prefsRepository.hideCategory(category)
      if (localState.value.selectedCategory == category) {
        localState.update { it.copy(selectedCategory = "All") }
      }
      showBanner("Hidden category \"$category\" — restore anytime in Settings")
    }
  }

  fun unhideCategory(category: String) {
    viewModelScope.launch {
      prefsRepository.unhideCategory(category)
      showBanner("Restored category \"$category\"")
    }
  }

  fun unhideAllCategories() {
    viewModelScope.launch {
      prefsRepository.unhideAllCategories()
      showBanner("All hidden categories restored")
    }
  }

  fun toggleProviderVisibility(provider: String) {
    if (provider in uiState.value.preferences.hiddenProviders) {
      unhideProvider(provider)
    } else {
      hideProvider(provider)
    }
  }

  fun hideProvider(provider: String) {
    if (provider.isBlank() || provider == "All") return
    viewModelScope.launch {
      prefsRepository.hideProvider(provider)
      if (localState.value.selectedProvider == provider) {
        localState.update { it.copy(selectedProvider = "All", selectedCategory = "All") }
      }
      showBanner("Hidden source \"$provider\" — restore anytime in Settings")
    }
  }

  fun unhideProvider(provider: String) {
    viewModelScope.launch {
      prefsRepository.unhideProvider(provider)
      showBanner("Restored source \"$provider\"")
    }
  }

  fun unhideAllProviders() {
    viewModelScope.launch {
      prefsRepository.unhideAllProviders()
      showBanner("All hidden sources restored")
    }
  }

  fun importPlaylistFromUrl(name: String, url: String) {
    viewModelScope.launch {
      localState.update { it.copy(isSyncingPlaylist = true) }
      when (val result = repository.importM3uFromUrl(name, url)) {
        is SyncResult.Success ->
          localState.update {
            it.copy(
              isSyncingPlaylist = false,
              statusBanner = "Cached ${result.channelCount} channels from ${result.playlistName}",
            )
          }
        is SyncResult.Error ->
          localState.update {
            it.copy(isSyncingPlaylist = false, statusBanner = result.message)
          }
      }
    }
  }

  fun importRawM3uText(name: String, rawM3u: String) {
    viewModelScope.launch {
      localState.update { it.copy(isSyncingPlaylist = true) }
      val url = "local://custom_${System.currentTimeMillis()}.m3u"
      when (val result = repository.importRawM3u(name, url, rawM3u)) {
        is SyncResult.Success ->
          localState.update {
            it.copy(
              isSyncingPlaylist = false,
              statusBanner = "Parsed & cached ${result.channelCount} channels offline",
            )
          }
        is SyncResult.Error ->
          localState.update {
            it.copy(isSyncingPlaylist = false, statusBanner = result.message)
          }
      }
    }
  }

  fun syncPlaylist(playlistId: Long) {
    viewModelScope.launch {
      localState.update { it.copy(isSyncingPlaylist = true) }
      when (val result = repository.syncPlaylist(playlistId)) {
        is SyncResult.Success ->
          localState.update {
            it.copy(
              isSyncingPlaylist = false,
              statusBanner = "Synced ${result.channelCount} channels (${result.playlistName})",
            )
          }
        is SyncResult.Error ->
          localState.update {
            it.copy(isSyncingPlaylist = false, statusBanner = result.message)
          }
      }
    }
  }

  fun syncAllPlaylists() {
    viewModelScope.launch {
      localState.update { it.copy(isSyncingPlaylist = true) }
      val sources = uiState.value.playlists.filter { it.isActive }
      var total = 0
      sources.forEach { src ->
        val res = repository.syncPlaylist(src.id)
        if (res is SyncResult.Success) total += res.channelCount
      }
      localState.update {
        it.copy(
          isSyncingPlaylist = false,
          statusBanner = "Offline cache updated ($total channels ready)",
        )
      }
    }
  }

  fun togglePlaylistActive(playlistId: Long, active: Boolean) {
    viewModelScope.launch { repository.togglePlaylistActive(playlistId, active) }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      repository.deletePlaylist(playlistId)
      showBanner("Removed playlist source")
    }
  }

  fun showBanner(message: String) {
    localState.update { it.copy(statusBanner = message) }
  }

  fun dismissBanner() {
    localState.update { it.copy(statusBanner = null) }
  }

  fun shouldEnterPipOnLeave(): Boolean {
    val state = uiState.value
    return state.preferences.autoPipOnLeave &&
      state.player.activeChannel != null &&
      state.player.isPlaying
  }

  private data class DataBundle(
    val channels: List<Channel>,
    val favorites: List<Channel>,
    val recentlyWatched: List<Channel>,
    val hiddenChannels: List<Channel>,
    val playlists: List<PlaylistSource>,
  )
}
