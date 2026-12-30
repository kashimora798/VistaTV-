package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.CloudStreamRepo
import com.example.data.addon.CinemetaDefaults
import com.example.data.addon.CncVerseDefaults
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.SeriesStreamPreference
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchStatus
import com.example.data.model.AccentColorOption
import com.example.data.model.BarSurfaceStyle
import com.example.data.model.CatalogRowStyle
import com.example.data.model.CatalogSizeOption
import com.example.data.model.EntityHomeLayoutOption
import com.example.data.model.EpisodeCardStyleOption
import com.example.data.model.HomeCatalogLayoutOption
import com.example.data.model.HomeHeroStyle
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.MultiProfileStore
import com.example.data.model.NavBarStyle
import com.example.data.model.ProfileAccountSnapshot
import com.example.data.model.ProfileBackupStorage
import com.example.data.model.ProfilePhotoStorage
import com.example.data.model.ProgressBarColorMode
import com.example.data.model.ProgressBarKnobStyle
import com.example.data.model.ProgressBarRightTimeMode
import com.example.data.model.ProgressBarStyle
import com.example.data.model.RankingSkin
import com.example.data.model.RankingSkinCodec
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayoutMode
import com.example.data.model.VistaUserProfile
import com.example.data.model.VistaVaultBackup
import com.example.data.model.sanitizeCloudStreamExtension
import com.example.data.model.sanitizeCloudStreamRepo
import com.example.data.model.sanitizeProfileSnapshot
import com.example.data.model.sanitizeStreamFormatConfig
import com.example.data.model.sanitizeUserProfile
import com.example.data.model.sanitizeWatchedThresholdPercent
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_tv_prefs")

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val accentColor: AccentColorOption = AccentColorOption.BLUE,
  val customAccentHue: Float? = null,
  val customAccentHex: String? = null,
  val savedCustomColors: List<String> = emptyList(),
  val useGradientBackground: Boolean = false,
  val dockSurfaceStyle: BarSurfaceStyle = BarSurfaceStyle.AMOLED,
  val navBarStyle: NavBarStyle = NavBarStyle.MODERN,
  val playerOverlayStyle: BarSurfaceStyle = BarSurfaceStyle.AMOLED,
  val miniPlayerPipMode: Boolean = false,
  val dockShowLabels: Boolean = true,
  val controlsHideSeconds: Int = 5,
  val seekStepSeconds: Int = 10,
  val watchedThresholdPercent: Float = 98.0f,
  val viewLayoutMode: ViewLayoutMode = ViewLayoutMode.GRID,
  val offlineCacheEnabled: Boolean = true,
  val autoPipOnLeave: Boolean = true,
  val lastPlayedChannelId: String? = null,
  val addonManifestUrl: String = CncVerseDefaults.DEFAULT_MANIFEST_URL,
  val addonName: String = "",
  val addonVersion: String = "",
  val addonClownIptvEnabled: Boolean = true,
  val addonJioTvPlusEnabled: Boolean = true,
  val addonOnlySelectedProviders: Boolean = false,
  val hiddenCategories: Set<String> = emptySet(),
  val hiddenProviders: Set<String> = emptySet(),
  val epgUrl: String = "",
  val epgLastUpdated: Long = 0L,
  val channelResolutions: Map<String, String> = emptyMap(),
  val smartAutoCategorization: Boolean = true,
  val uiScale: Float = 1.08f,
  val playerGesturesEnabled: Boolean = true,
  val doubleTapPlayPauseEnabled: Boolean = true,
  val swipeChannelSwitchEnabled: Boolean = true,
  val navBarExtraTabs: List<String> = emptyList(),
  val navBarActiveTabs: List<String> = PreferencesRepository.DEFAULT_ACTIVE_NAV_TABS,
  val vodAddons: List<VodAddonConfig> = defaultVodAddons(),
  val libraryItems: List<VodLibraryItem> = emptyList(),
  val continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
  val downloadItems: List<VodDownloadItem> = emptyList(),
  val homeHeroStyle: HomeHeroStyle = HomeHeroStyle.CURVED_SHEET,
  val homeHeroCatalogId: String = HomeFeedCatalogs.HERO_CATALOG_MIXED,
  val vodWatchStatuses: Map<String, WatchStatus> = emptyMap(),
  val watchedEpisodeIds: Set<String> = emptySet(),
  val catalogRowStyles: Map<String, CatalogRowStyle> = emptyMap(),
  val homeFeedRows: List<HomeFeedRowPref> = HomeFeedCatalogs.defaultRows(),
  val hiddenHomeCatalogIds: Set<String> = emptySet(),
  val tmdbApiKey: String = "",
  val fanartApiKey: String = "",
  val omdbApiKey: String = "",
  val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
  val showStreamSourceLogos: Boolean = true,
  val favoriteActors: List<VodCastMember> = emptyList(),
  val favoriteEntities: List<TmdbProductionEntity> = emptyList(),
  val entityHomeLayout: EntityHomeLayoutOption = EntityHomeLayoutOption.BANNER,
  val catalogSize: CatalogSizeOption = CatalogSizeOption.MID,
  val catalogSizeFraction: Float = CatalogSizeOption.MID.sliderFraction,
  val catalogCornerRadiusDp: Float = 14f,
  val globalStreamFormat: StreamFormatConfig = StreamFormatConfig(),
  val perAddonStreamFormats: Map<String, StreamFormatConfig> = emptyMap(),
  val cloudStreamRepos: List<CloudStreamRepo> = emptyList(),
  val cloudStreamExtensions: List<CloudStreamExtension> = emptyList(),
  val skipButtonsEnabled: Boolean = true,
  val autoSkipIntroEnabled: Boolean = false,
  val showPosterTitles: Boolean = true,
  val showHomeCardType: Boolean = true,
  val showHomeCardYear: Boolean = true,
  val showHomeCardRating: Boolean = true,
  val hideHomeCardMetadata: Boolean = false,
  val seriesStreamPreferences: Map<String, SeriesStreamPreference> = emptyMap(),
  val progressBarStyle: ProgressBarStyle = ProgressBarStyle.THUMB,
  val progressBarColorMode: ProgressBarColorMode = ProgressBarColorMode.ACCENT,
  val progressBarThicknessPercent: Int = 100,
  val progressBarKnobStyle: ProgressBarKnobStyle = ProgressBarKnobStyle.WITH_STYLE,
  val progressBarRightTimeMode: ProgressBarRightTimeMode = ProgressBarRightTimeMode.TOTAL_LENGTH,
  val showHomeContinueWatching: Boolean = true,
  val showHomeLiveNow: Boolean = true,
  val showHomeActors: Boolean = true,
  val showHomePlatforms: Boolean = true,
  val showHomeProductionHouses: Boolean = true,
  val homeCatalogLayout: HomeCatalogLayoutOption = HomeCatalogLayoutOption.POSTER_ROW,
  val episodeCardStyle: EpisodeCardStyleOption = EpisodeCardStyleOption.CARDS,
  val homeSectionOrder: List<String> = emptyList(),
  val customRankingSkins: List<RankingSkin> = emptyList(),
  val activeRankingSkinId: String? = null,
  val userProfile: VistaUserProfile? = null,
  val onboardingComplete: Boolean = false,
  val activeProfileSlotId: String = "profile_1",
  val profileSlots: List<ProfileAccountSnapshot> = emptyList(),
  val preferredStreamQuality: Int = 0,
  val autoResolveStreams: Boolean = true,
  val autoFailoverStreams: Boolean = true,
)

class PreferencesRepository(private val context: Context) {

  private val gson = Gson()
  private val jsonDecodeCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Any>>()

  private inline fun <reified T : Any> cachedDecode(key: String, json: String?, decode: (String) -> T, empty: () -> T): T {
    if (json.isNullOrBlank()) return empty()
    val cached = jsonDecodeCache[key]
    if (cached != null && cached.first == json) {
      @Suppress("UNCHECKED_CAST")
      return cached.second as T
    }
    val parsed = runCatching { decode(json) }.getOrNull() ?: return empty()
    jsonDecodeCache[key] = json to parsed
    return parsed
  }

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ACCENT_COLOR = stringPreferencesKey("accent_color")
    val CUSTOM_ACCENT_HUE = floatPreferencesKey("custom_accent_hue")
    val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
    val SAVED_CUSTOM_COLORS_JSON = stringPreferencesKey("vista_saved_custom_colors_json")
    val USE_GRADIENT_BG = booleanPreferencesKey("use_gradient_bg")
    val DOCK_SURFACE_STYLE = stringPreferencesKey("dock_surface_style")
    val NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
    val PLAYER_OVERLAY_STYLE = stringPreferencesKey("player_overlay_style")
    val MINI_PLAYER_PIP_MODE = booleanPreferencesKey("mini_player_pip_mode")
    val DOCK_SHOW_LABELS = booleanPreferencesKey("dock_show_labels")
    val CONTROLS_HIDE_SECONDS = intPreferencesKey("controls_hide_seconds")
    val SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
    val WATCHED_THRESHOLD_PERCENT = intPreferencesKey("watched_threshold_percent")
    val WATCHED_THRESHOLD_PERCENT_FLOAT = floatPreferencesKey("watched_threshold_percent_f")
    val VIEW_LAYOUT = stringPreferencesKey("view_layout")
    val OFFLINE_CACHE_ENABLED = booleanPreferencesKey("offline_cache_enabled")
    val AUTO_PIP_ON_LEAVE = booleanPreferencesKey("auto_pip_on_leave")
    val LAST_CHANNEL_ID = stringPreferencesKey("last_channel_id")
    val ADDON_MANIFEST_URL = stringPreferencesKey("addon_manifest_url")
    val ADDON_NAME = stringPreferencesKey("addon_name")
    val ADDON_VERSION = stringPreferencesKey("addon_version")
    val ADDON_CLOWN_IPTV = booleanPreferencesKey("addon_clown_iptv")
    val ADDON_JIOTV_PLUS = booleanPreferencesKey("addon_jiotv_plus")
    val ADDON_ONLY_SELECTED_PROVIDERS = booleanPreferencesKey("addon_only_selected_providers")
    val HIDDEN_CATEGORIES = stringSetPreferencesKey("hidden_categories")
    val HIDDEN_PROVIDERS = stringSetPreferencesKey("hidden_providers")
    val EPG_URL = stringPreferencesKey("epg_url")
    val EPG_LAST_UPDATED = longPreferencesKey("epg_last_updated")
    val CHANNEL_RESOLUTIONS = stringSetPreferencesKey("channel_resolutions")
    val SMART_AUTO_CATEGORIZATION = booleanPreferencesKey("smart_auto_categorization")
    val UI_SCALE = floatPreferencesKey("ui_scale")
    val PLAYER_GESTURES_ENABLED = booleanPreferencesKey("player_gestures_enabled")
    val DOUBLE_TAP_PLAY_PAUSE_ENABLED = booleanPreferencesKey("double_tap_play_pause_enabled")
    val SWIPE_CHANNEL_SWITCH_ENABLED = booleanPreferencesKey("swipe_channel_switch_enabled")
    val NAV_BAR_EXTRA_TABS = stringPreferencesKey("nav_bar_extra_tabs")
    val NAV_BAR_ACTIVE_TABS = stringPreferencesKey("nav_bar_active_tabs")
    val VOD_ADDONS_JSON = stringPreferencesKey("vod_addons_json")
    val LIBRARY_ITEMS_JSON = stringPreferencesKey("library_items_json")
    val CONTINUE_WATCHING_JSON = stringPreferencesKey("continue_watching_json")
    val DOWNLOAD_ITEMS_JSON = stringPreferencesKey("download_items_json")
    val HOME_HERO_STYLE = stringPreferencesKey("home_hero_style")
    val HOME_HERO_CATALOG_ID = stringPreferencesKey("home_hero_catalog_id")
    val VOD_WATCH_STATUSES_JSON = stringPreferencesKey("vod_watch_statuses_json")
    val WATCHED_EPISODE_IDS = stringSetPreferencesKey("watched_episode_ids")
    val CATALOG_ROW_STYLES_JSON = stringPreferencesKey("catalog_row_styles_json")
    val HOME_FEED_ROWS_JSON = stringPreferencesKey("home_feed_rows_json")
    val HIDDEN_HOME_CATALOG_IDS = stringSetPreferencesKey("vista_hidden_home_catalog_ids")
    val TMDB_API_KEY = stringPreferencesKey("vista_tmdb_api_key")
    val FANART_API_KEY = stringPreferencesKey("vista_fanart_api_key")
    val OMDB_API_KEY = stringPreferencesKey("vista_omdb_api_key")
    val SUBTITLE_STYLE_JSON = stringPreferencesKey("vista_subtitle_style_json")
    val SHOW_STREAM_SOURCE_LOGOS = booleanPreferencesKey("show_stream_source_logos")
    val FAVORITE_ACTORS_JSON = stringPreferencesKey("vista_favorite_actors_json")
    val FAVORITE_ENTITIES_JSON = stringPreferencesKey("vista_favorite_entities_json")
    val ENTITY_HOME_LAYOUT = stringPreferencesKey("vista_entity_home_layout")
    val CATALOG_SIZE = stringPreferencesKey("vista_catalog_size")
    val CATALOG_SIZE_FRACTION = floatPreferencesKey("vista_catalog_size_fraction")
    val CATALOG_CORNER_RADIUS_DP = floatPreferencesKey("vista_catalog_corner_radius_dp")
    val GLOBAL_STREAM_FORMAT_JSON = stringPreferencesKey("vista_global_stream_format_json")
    val PER_ADDON_STREAM_FORMATS_JSON = stringPreferencesKey("vista_per_addon_stream_formats_json")
    val CLOUDSTREAM_REPOS_JSON = stringPreferencesKey("vista_cloudstream_repos_json")
    val CLOUDSTREAM_EXTENSIONS_JSON = stringPreferencesKey("vista_cloudstream_extensions_json")
    val SKIP_BUTTONS_ENABLED = booleanPreferencesKey("vista_skip_buttons_enabled")
    val AUTO_SKIP_INTRO_ENABLED = booleanPreferencesKey("vista_auto_skip_intro_enabled")
    val SHOW_POSTER_TITLES = booleanPreferencesKey("vista_show_poster_titles")
    val SHOW_HOME_CARD_TYPE = booleanPreferencesKey("vista_show_home_card_type")
    val SHOW_HOME_CARD_YEAR = booleanPreferencesKey("vista_show_home_card_year")
    val SHOW_HOME_CARD_RATING = booleanPreferencesKey("vista_show_home_card_rating")
    val HIDE_HOME_CARD_METADATA = booleanPreferencesKey("vista_hide_home_card_metadata")
    val SERIES_STREAM_PREFS_JSON = stringPreferencesKey("vista_series_stream_prefs_json")
    val PROGRESS_BAR_STYLE = stringPreferencesKey("vista_progress_bar_style")
    val PROGRESS_BAR_COLOR_MODE = stringPreferencesKey("vista_progress_bar_color_mode")
    val PROGRESS_BAR_THICKNESS_PERCENT = intPreferencesKey("vista_progress_bar_thickness_percent")
    val PROGRESS_BAR_KNOB_STYLE = stringPreferencesKey("vista_progress_bar_knob_style")
    val PROGRESS_BAR_RIGHT_TIME_MODE = stringPreferencesKey("vista_progress_bar_right_time_mode")
    val SHOW_HOME_CONTINUE_WATCHING = booleanPreferencesKey("vista_show_home_continue_watching")
    val SHOW_HOME_LIVE_NOW = booleanPreferencesKey("vista_show_home_live_now")
    val SHOW_HOME_ACTORS = booleanPreferencesKey("vista_show_home_actors")
    val SHOW_HOME_PLATFORMS = booleanPreferencesKey("vista_show_home_platforms")
    val SHOW_HOME_PRODUCTION_HOUSES = booleanPreferencesKey("vista_show_home_production_houses")
    val HOME_CATALOG_LAYOUT = stringPreferencesKey("vista_home_catalog_layout")
    val EPISODE_CARD_STYLE = stringPreferencesKey("vista_episode_card_style")
    val HOME_SECTION_ORDER_JSON = stringPreferencesKey("vista_home_section_order_json")
    val CUSTOM_RANKING_SKINS_JSON = stringPreferencesKey("vista_custom_ranking_skins_json")
    val ACTIVE_RANKING_SKIN_ID = stringPreferencesKey("vista_active_ranking_skin_id")
    val USER_PROFILE_JSON = stringPreferencesKey("vista_user_profile")
    val ONBOARDING_COMPLETE = booleanPreferencesKey("vista_onboarding_complete")
    val ACTIVE_PROFILE_SLOT_ID = stringPreferencesKey("vista_active_profile_slot_id")
    val PROFILE_SLOTS_JSON = stringPreferencesKey("vista_profile_slots_json")
    val PREFERRED_STREAM_QUALITY = intPreferencesKey("vista_preferred_stream_quality")
    val AUTO_RESOLVE_STREAMS = booleanPreferencesKey("vista_auto_resolve_streams")
    val AUTO_FAILOVER_STREAMS = booleanPreferencesKey("vista_auto_failover_streams")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      val theme =
        runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
          .getOrDefault(ThemeMode.DARK)
      val accent =
        runCatching {
          AccentColorOption.valueOf(prefs[Keys.ACCENT_COLOR] ?: AccentColorOption.BLUE.name)
        }.getOrDefault(AccentColorOption.BLUE)
      val layout =
        runCatching { ViewLayoutMode.valueOf(prefs[Keys.VIEW_LAYOUT] ?: ViewLayoutMode.GRID.name) }
          .getOrDefault(ViewLayoutMode.GRID)
      val hideSeconds = (prefs[Keys.CONTROLS_HIDE_SECONDS] ?: 5).coerceIn(3, 15)
      val rawSeekStep = prefs[Keys.SEEK_STEP_SECONDS] ?: 10
      val seekStep = ((rawSeekStep / 5).coerceIn(1, 6)) * 5
      val dockStyle =
        runCatching {
          BarSurfaceStyle.valueOf(
            prefs[Keys.DOCK_SURFACE_STYLE] ?: BarSurfaceStyle.AMOLED.name
          )
        }.getOrDefault(BarSurfaceStyle.AMOLED)
      val navBarStyle =
        runCatching {
          NavBarStyle.valueOf(prefs[Keys.NAV_BAR_STYLE] ?: NavBarStyle.MODERN.name)
        }.getOrDefault(NavBarStyle.MODERN)
      val playerOverlayStyle =
        runCatching {
          BarSurfaceStyle.valueOf(
            prefs[Keys.PLAYER_OVERLAY_STYLE] ?: BarSurfaceStyle.AMOLED.name
          )
        }.getOrDefault(BarSurfaceStyle.AMOLED)
      UserPreferences(
        themeMode = theme,
        accentColor = accent,
        customAccentHue = prefs[Keys.CUSTOM_ACCENT_HUE]?.takeIf { it >= 0f && it <= 360f },
        customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX]?.trim()?.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) },
        savedCustomColors =
          cachedDecode(
            key = "savedCustomColors",
            json = prefs[Keys.SAVED_CUSTOM_COLORS_JSON],
            decode = { raw -> sanitizeSavedHexList(decodeList(raw)) },
            empty = { emptyList() },
          ),
        useGradientBackground = prefs[Keys.USE_GRADIENT_BG] ?: false,
        dockSurfaceStyle = dockStyle,
        navBarStyle = navBarStyle,
        playerOverlayStyle = playerOverlayStyle,
        miniPlayerPipMode = prefs[Keys.MINI_PLAYER_PIP_MODE] ?: false,
        dockShowLabels = prefs[Keys.DOCK_SHOW_LABELS] ?: true,
        controlsHideSeconds = hideSeconds,
        seekStepSeconds = seekStep,
        watchedThresholdPercent =
          sanitizeWatchedThresholdPercent(
            prefs[Keys.WATCHED_THRESHOLD_PERCENT_FLOAT]
              ?: prefs[Keys.WATCHED_THRESHOLD_PERCENT]?.toFloat()
              ?: 98.0f
          ),
        viewLayoutMode = layout,
        offlineCacheEnabled = prefs[Keys.OFFLINE_CACHE_ENABLED] ?: true,
        autoPipOnLeave = prefs[Keys.AUTO_PIP_ON_LEAVE] ?: true,
        lastPlayedChannelId = prefs[Keys.LAST_CHANNEL_ID],
        addonManifestUrl =
          prefs[Keys.ADDON_MANIFEST_URL]?.takeIf { it.isNotBlank() }
            ?: CncVerseDefaults.DEFAULT_MANIFEST_URL,
        addonName = prefs[Keys.ADDON_NAME].orEmpty(),
        addonVersion = prefs[Keys.ADDON_VERSION].orEmpty(),
        addonClownIptvEnabled = prefs[Keys.ADDON_CLOWN_IPTV] ?: true,
        addonJioTvPlusEnabled = prefs[Keys.ADDON_JIOTV_PLUS] ?: true,
        addonOnlySelectedProviders = prefs[Keys.ADDON_ONLY_SELECTED_PROVIDERS] ?: false,
        hiddenCategories = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet(),
        hiddenProviders = prefs[Keys.HIDDEN_PROVIDERS] ?: emptySet(),
        epgUrl = prefs[Keys.EPG_URL].orEmpty(),
        epgLastUpdated = prefs[Keys.EPG_LAST_UPDATED] ?: 0L,
        channelResolutions =
          (prefs[Keys.CHANNEL_RESOLUTIONS] ?: emptySet())
            .mapNotNull { entry ->
              val sep = entry.indexOf('=')
              if (sep > 0 && sep + 1 < entry.length) {
                entry.substring(0, sep) to entry.substring(sep + 1)
              } else {
                null
              }
            }
            .toMap(),
        smartAutoCategorization = prefs[Keys.SMART_AUTO_CATEGORIZATION] ?: true,
        uiScale = (prefs[Keys.UI_SCALE] ?: 1.08f).coerceIn(0.85f, 1.22f),
        playerGesturesEnabled = prefs[Keys.PLAYER_GESTURES_ENABLED] ?: true,
        doubleTapPlayPauseEnabled = prefs[Keys.DOUBLE_TAP_PLAY_PAUSE_ENABLED] ?: true,
        swipeChannelSwitchEnabled = prefs[Keys.SWIPE_CHANNEL_SWITCH_ENABLED] ?: true,
        navBarExtraTabs =
          prefs[Keys.NAV_BAR_EXTRA_TABS]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it in ALLOWED_OPTIONAL_NAV_TABS }
            ?.distinct()
            ?.take(MAX_OPTIONAL_NAV_TABS)
            ?: emptyList(),
        navBarActiveTabs = run {
          val stored = prefs[Keys.NAV_BAR_ACTIVE_TABS]
          if (!stored.isNullOrBlank()) {
            stored.split(',')
              .map { it.trim().uppercase() }
              .filter { it in ALL_CONFIGURABLE_NAV_TABS }
              .distinct()
              .take(MAX_ACTIVE_NAV_TABS)
              .ifEmpty { DEFAULT_ACTIVE_NAV_TABS }
          } else {
            val legacyExtras =
              prefs[Keys.NAV_BAR_EXTRA_TABS]
                ?.split(',')
                ?.map { it.trim().uppercase() }
                ?.filter { it in ALLOWED_OPTIONAL_NAV_TABS }
                ?.distinct()
                ?.take(MAX_OPTIONAL_NAV_TABS)
                ?: emptyList()
            (DEFAULT_ACTIVE_NAV_TABS + legacyExtras).distinct().take(MAX_ACTIVE_NAV_TABS)
          }
        },
        vodAddons =
          cachedDecode(
            key = "vodAddons",
            json = prefs[Keys.VOD_ADDONS_JSON],
            decode = { raw -> decodeList<VodAddonConfig>(raw) },
            empty = { emptyList() },
          ).let { list ->
            if (list.isEmpty()) defaultVodAddons()
            else {
              val hasCinemeta =
                list.any { it.manifestUrl.contains("v3-cinemeta.strem.io", ignoreCase = true) }
              if (hasCinemeta) list else defaultVodAddons() + list
            }
          },
        libraryItems =
          cachedDecode(
            key = "libraryItems",
            json = prefs[Keys.LIBRARY_ITEMS_JSON],
            decode = { raw -> decodeList<VodLibraryItem>(raw) },
            empty = { emptyList() },
          ),
        continueWatchingItems =
          cachedDecode(
            key = "continueWatchingItems",
            json = prefs[Keys.CONTINUE_WATCHING_JSON],
            decode = { raw -> decodeList<ContinueWatchingItem>(raw) },
            empty = { emptyList() },
          ),
        downloadItems =
          cachedDecode(
            key = "downloadItems",
            json = prefs[Keys.DOWNLOAD_ITEMS_JSON],
            decode = { raw -> decodeList<VodDownloadItem>(raw) },
            empty = { emptyList() },
          ),
        homeHeroStyle =
          runCatching {
            HomeHeroStyle.valueOf(prefs[Keys.HOME_HERO_STYLE] ?: HomeHeroStyle.CURVED_SHEET.name)
          }.getOrDefault(HomeHeroStyle.CURVED_SHEET),
        homeHeroCatalogId =
          prefs[Keys.HOME_HERO_CATALOG_ID]?.takeIf { it.isNotBlank() }
            ?: HomeFeedCatalogs.HERO_CATALOG_MIXED,
        vodWatchStatuses =
          cachedDecode(
            key = "vodWatchStatuses",
            json = prefs[Keys.VOD_WATCH_STATUSES_JSON],
            decode = { raw -> decodeWatchStatusMap(raw) },
            empty = { emptyMap() },
          ),
        watchedEpisodeIds = prefs[Keys.WATCHED_EPISODE_IDS] ?: emptySet(),
        catalogRowStyles =
          cachedDecode(
            key = "catalogRowStyles",
            json = prefs[Keys.CATALOG_ROW_STYLES_JSON],
            decode = { raw -> decodeCatalogRowStyleMap(raw) },
            empty = { emptyMap() },
          ),
        homeFeedRows =
          runCatching {
            val hiddenIds =
              (prefs[Keys.HIDDEN_HOME_CATALOG_IDS] ?: emptySet())
                .map(HomeFeedCatalogs::canonicalRowId)
                .filter { it.isNotBlank() }
                .toSet()
            HomeFeedCatalogs.mergeWithDefaults(
              cachedDecode(
                key = "homeFeedRows",
                json = prefs[Keys.HOME_FEED_ROWS_JSON],
                decode = { raw -> decodeList<HomeFeedRowPref>(raw) },
                empty = { emptyList() },
              )
            ).filter { it.companyOrPlatform == null }
              .map { row ->
                if (HomeFeedCatalogs.canonicalRowId(row.id) in hiddenIds) row.copy(enabled = false) else row
              }
          }.getOrElse { HomeFeedCatalogs.defaultRows() },
        hiddenHomeCatalogIds =
          (prefs[Keys.HIDDEN_HOME_CATALOG_IDS] ?: emptySet())
            .map(HomeFeedCatalogs::canonicalRowId)
            .filter { it.isNotBlank() }
            .toSet(),
        tmdbApiKey = prefs[Keys.TMDB_API_KEY]?.trim().orEmpty(),
        fanartApiKey = prefs[Keys.FANART_API_KEY]?.trim().orEmpty(),
        omdbApiKey = prefs[Keys.OMDB_API_KEY]?.trim().orEmpty(),
        subtitleStyle =
          cachedDecode(
            key = "subtitleStyle",
            json = prefs[Keys.SUBTITLE_STYLE_JSON],
            decode = { raw ->
              runCatching { gson.fromJson(raw, SubtitleStyleConfig::class.java) }
                .getOrNull()
                ?.sanitized()
                ?: SubtitleStyleConfig()
            },
            empty = { SubtitleStyleConfig() },
          ),
        showStreamSourceLogos = prefs[Keys.SHOW_STREAM_SOURCE_LOGOS] ?: true,
        favoriteActors =
          cachedDecode(
            key = "favoriteActors",
            json = prefs[Keys.FAVORITE_ACTORS_JSON],
            decode = { raw -> decodeList<VodCastMember>(raw) },
            empty = { emptyList() },
          ),
        favoriteEntities = run {
          val storedJson = prefs[Keys.FAVORITE_ENTITIES_JSON]
          if (storedJson != null) {
            cachedDecode(
              key = "favoriteEntities",
              json = storedJson,
              decode = { raw -> decodeList<TmdbProductionEntity>(raw) },
              empty = { emptyList() },
            )
          } else {
            cachedDecode(
              key = "homeFeedRows",
              json = prefs[Keys.HOME_FEED_ROWS_JSON],
              decode = { raw -> decodeList<HomeFeedRowPref>(raw) },
              empty = { emptyList() },
            ).mapNotNull { it.companyOrPlatform }.distinctBy { it.pinnedRowId() }
          }
        },
        entityHomeLayout =
          runCatching {
            EntityHomeLayoutOption.valueOf(
              prefs[Keys.ENTITY_HOME_LAYOUT] ?: EntityHomeLayoutOption.BANNER.name
            )
          }.getOrDefault(EntityHomeLayoutOption.BANNER),
        catalogSize =
          runCatching {
            CatalogSizeOption.valueOf(prefs[Keys.CATALOG_SIZE] ?: CatalogSizeOption.MID.name)
          }.getOrDefault(CatalogSizeOption.MID),
        catalogSizeFraction =
          (prefs[Keys.CATALOG_SIZE_FRACTION]
            ?: runCatching {
              CatalogSizeOption.valueOf(prefs[Keys.CATALOG_SIZE] ?: CatalogSizeOption.MID.name)
            }.getOrDefault(CatalogSizeOption.MID).sliderFraction)
            .coerceIn(0f, 1f),
        catalogCornerRadiusDp = (prefs[Keys.CATALOG_CORNER_RADIUS_DP] ?: 14f).coerceIn(0f, 26f),
        globalStreamFormat =
          cachedDecode(
            key = "globalStreamFormat",
            json = prefs[Keys.GLOBAL_STREAM_FORMAT_JSON],
            decode = { raw ->
              sanitizeStreamFormatConfig(
                runCatching { gson.fromJson(raw, StreamFormatConfig::class.java) }.getOrNull()
              )
            },
            empty = { StreamFormatConfig() },
          ),
        perAddonStreamFormats =
          cachedDecode(
            key = "perAddonStreamFormats",
            json = prefs[Keys.PER_ADDON_STREAM_FORMATS_JSON],
            decode = { raw -> decodeStreamFormatMap(raw) },
            empty = { emptyMap() },
          ),
        cloudStreamRepos =
          cachedDecode(
            key = "cloudStreamRepos",
            json = prefs[Keys.CLOUDSTREAM_REPOS_JSON],
            decode = { raw -> decodeList<CloudStreamRepo>(raw).mapNotNull(::sanitizeCloudStreamRepo) },
            empty = { emptyList() },
          ),
        cloudStreamExtensions =
          cachedDecode(
            key = "cloudStreamExtensions",
            json = prefs[Keys.CLOUDSTREAM_EXTENSIONS_JSON],
            decode = { raw ->
              decodeList<CloudStreamExtension>(raw).mapNotNull(::sanitizeCloudStreamExtension)
            },
            empty = { emptyList() },
          ),
        skipButtonsEnabled = prefs[Keys.SKIP_BUTTONS_ENABLED] ?: true,
        autoSkipIntroEnabled = prefs[Keys.AUTO_SKIP_INTRO_ENABLED] ?: false,
        showPosterTitles = prefs[Keys.SHOW_POSTER_TITLES] ?: true,
        showHomeCardType = prefs[Keys.SHOW_HOME_CARD_TYPE] ?: true,
        showHomeCardYear = prefs[Keys.SHOW_HOME_CARD_YEAR] ?: true,
        showHomeCardRating = prefs[Keys.SHOW_HOME_CARD_RATING] ?: true,
        hideHomeCardMetadata = prefs[Keys.HIDE_HOME_CARD_METADATA] ?: false,
        seriesStreamPreferences =
          cachedDecode(
            key = "seriesStreamPreferences",
            json = prefs[Keys.SERIES_STREAM_PREFS_JSON],
            decode = { raw -> decodeSeriesStreamPrefMap(raw) },
            empty = { emptyMap() },
          ),
        progressBarStyle =
          runCatching {
            ProgressBarStyle.valueOf(
              prefs[Keys.PROGRESS_BAR_STYLE] ?: ProgressBarStyle.THUMB.name
            )
          }.getOrDefault(ProgressBarStyle.THUMB),
        progressBarColorMode =
          runCatching {
            ProgressBarColorMode.valueOf(
              prefs[Keys.PROGRESS_BAR_COLOR_MODE] ?: ProgressBarColorMode.ACCENT.name
            )
          }.getOrDefault(ProgressBarColorMode.ACCENT),
        progressBarThicknessPercent =
          (prefs[Keys.PROGRESS_BAR_THICKNESS_PERCENT] ?: 100).coerceIn(50, 200),
        progressBarKnobStyle =
          runCatching {
            ProgressBarKnobStyle.valueOf(
              prefs[Keys.PROGRESS_BAR_KNOB_STYLE] ?: ProgressBarKnobStyle.WITH_STYLE.name
            )
          }.getOrDefault(ProgressBarKnobStyle.WITH_STYLE),
        progressBarRightTimeMode =
          runCatching {
            ProgressBarRightTimeMode.valueOf(
              prefs[Keys.PROGRESS_BAR_RIGHT_TIME_MODE]
                ?: ProgressBarRightTimeMode.TOTAL_LENGTH.name
            )
          }.getOrDefault(ProgressBarRightTimeMode.TOTAL_LENGTH),
        showHomeContinueWatching = prefs[Keys.SHOW_HOME_CONTINUE_WATCHING] ?: true,
        showHomeLiveNow = prefs[Keys.SHOW_HOME_LIVE_NOW] ?: true,
        showHomeActors = prefs[Keys.SHOW_HOME_ACTORS] ?: true,
        showHomePlatforms = prefs[Keys.SHOW_HOME_PLATFORMS] ?: true,
        showHomeProductionHouses = prefs[Keys.SHOW_HOME_PRODUCTION_HOUSES] ?: true,
        homeCatalogLayout =
          runCatching {
            HomeCatalogLayoutOption.valueOf(
              prefs[Keys.HOME_CATALOG_LAYOUT] ?: HomeCatalogLayoutOption.POSTER_ROW.name
            )
          }.getOrDefault(HomeCatalogLayoutOption.POSTER_ROW),
        episodeCardStyle =
          runCatching {
            EpisodeCardStyleOption.valueOf(
              prefs[Keys.EPISODE_CARD_STYLE] ?: EpisodeCardStyleOption.CARDS.name
            )
          }.getOrDefault(EpisodeCardStyleOption.CARDS),
        homeSectionOrder =
          cachedDecode(
            key = "homeSectionOrder",
            json = prefs[Keys.HOME_SECTION_ORDER_JSON],
            decode = { raw -> decodeList<String>(raw).map { it.trim() }.filter { it.isNotBlank() }.distinct() },
            empty = { emptyList() },
          ),
        customRankingSkins =
          cachedDecode(
            key = "customRankingSkins",
            json = prefs[Keys.CUSTOM_RANKING_SKINS_JSON],
            decode = { raw -> RankingSkinCodec.sanitizeList(decodeList<RankingSkin>(raw)) },
            empty = { emptyList() },
          ),
        activeRankingSkinId = prefs[Keys.ACTIVE_RANKING_SKIN_ID]?.trim()?.takeIf { it.isNotBlank() },
        userProfile =
          prefs[Keys.USER_PROFILE_JSON]?.let { raw ->
            cachedDecode(
              key = "userProfile",
              json = raw,
              decode = { json ->
                sanitizeUserProfile(
                  runCatching { gson.fromJson(json, VistaUserProfile::class.java) }.getOrNull()
                )
              },
              empty = { VistaUserProfile() },
            )
          },
        onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
        activeProfileSlotId = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1",
        profileSlots = run {
          val storedSlots =
            cachedDecode(
              key = "profileSlots",
              json = prefs[Keys.PROFILE_SLOTS_JSON],
              decode = { raw -> decodeList<ProfileAccountSnapshot>(raw).mapNotNull(::sanitizeProfileSnapshot) },
              empty = { emptyList() },
            )
          val activeId = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1"
          val liveSnapshot = extractSnapshotFromPreferences(prefs, activeId)
          if (storedSlots.isEmpty()) {
            if (prefs[Keys.USER_PROFILE_JSON] != null || prefs[Keys.ONBOARDING_COMPLETE] == true) {
              listOf(liveSnapshot)
            } else {
              emptyList()
            }
          } else {
            val replaced =
              storedSlots.map { slot ->
                if (slot.slotId == activeId) liveSnapshot else slot
              }
            if (replaced.any { it.slotId == activeId }) replaced
            else (listOf(liveSnapshot) + replaced).take(MAX_PROFILE_SLOTS)
          }
        },
        preferredStreamQuality = prefs[Keys.PREFERRED_STREAM_QUALITY] ?: 0,
        autoResolveStreams = prefs[Keys.AUTO_RESOLVE_STREAMS] ?: true,
        autoFailoverStreams = prefs[Keys.AUTO_FAILOVER_STREAMS] ?: true,
      )
    }
      .catch { emit(UserPreferences()) }
      .flowOn(Dispatchers.IO)

  suspend fun setThemeMode(mode: ThemeMode) {
    editAndSyncProfileStore { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setAccentColor(color: AccentColorOption) {
    editAndSyncProfileStore {
      it[Keys.ACCENT_COLOR] = color.name
      it.remove(Keys.CUSTOM_ACCENT_HUE)
      it.remove(Keys.CUSTOM_ACCENT_HEX)
    }
  }

  suspend fun setCustomAccentHue(hue: Float?) {
    editAndSyncProfileStore {
      it.remove(Keys.CUSTOM_ACCENT_HEX)
      if (hue == null) {
        it.remove(Keys.CUSTOM_ACCENT_HUE)
      } else {
        it[Keys.CUSTOM_ACCENT_HUE] = ((hue % 360f) + 360f) % 360f
      }
    }
  }

  suspend fun setCustomAccentHex(hex: String?) {
    editAndSyncProfileStore {
      val normalized = normalizeHexColor(hex)
      if (normalized == null) {
        it.remove(Keys.CUSTOM_ACCENT_HEX)
      } else {
        it[Keys.CUSTOM_ACCENT_HEX] = normalized
        it.remove(Keys.CUSTOM_ACCENT_HUE)
      }
    }
  }

  suspend fun saveCustomAccentColor(hex: String, replacingOldHex: String? = null) {
    val normalized = normalizeHexColor(hex) ?: return
    val oldNormalized = normalizeHexColor(replacingOldHex)
    editAndSyncProfileStore { prefs ->
      prefs[Keys.CUSTOM_ACCENT_HEX] = normalized
      prefs.remove(Keys.CUSTOM_ACCENT_HUE)
      if (normalized != "#FFFFFF" && normalized != "#000000") {
        val existing = sanitizeSavedHexList(decodeList(prefs[Keys.SAVED_CUSTOM_COLORS_JSON])).toMutableList()
        if (oldNormalized != null) {
          val idx = existing.indexOfFirst { it.equals(oldNormalized, ignoreCase = true) }
          if (idx >= 0) {
            existing.removeAt(idx)
            existing.add(idx, normalized)
          } else {
            existing.removeAll { it.equals(normalized, ignoreCase = true) }
            existing.add(normalized)
          }
        } else {
          existing.removeAll { it.equals(normalized, ignoreCase = true) }
          existing.add(normalized)
        }
        prefs[Keys.SAVED_CUSTOM_COLORS_JSON] = gson.toJson(existing.distinct().takeLast(24))
      }
    }
  }

  suspend fun deleteCustomAccentColor(hex: String) {
    val normalized = normalizeHexColor(hex) ?: return
    editAndSyncProfileStore { prefs ->
      val existing = sanitizeSavedHexList(decodeList(prefs[Keys.SAVED_CUSTOM_COLORS_JSON]))
      val updated = existing.filterNot { it.equals(normalized, ignoreCase = true) }
      prefs[Keys.SAVED_CUSTOM_COLORS_JSON] = gson.toJson(updated)
      val currentHex = normalizeHexColor(prefs[Keys.CUSTOM_ACCENT_HEX])
      if (currentHex.equals(normalized, ignoreCase = true)) {
        prefs.remove(Keys.CUSTOM_ACCENT_HEX)
        prefs.remove(Keys.CUSTOM_ACCENT_HUE)
        prefs[Keys.ACCENT_COLOR] = AccentColorOption.BLUE.name
      }
    }
  }

  private fun normalizeHexColor(raw: String?): String? =
    raw?.trim()?.removePrefix("#")?.uppercase()
      ?.takeIf { it.matches(Regex("^[0-9A-F]{6}$")) }
      ?.let { "#$it" }

  private fun sanitizeSavedHexList(raw: List<String>): List<String> =
    raw.mapNotNull(::normalizeHexColor)
      .filter { it != "#FFFFFF" && it != "#000000" }
      .distinct()
      .takeLast(24)

  suspend fun setUseGradientBackground(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.USE_GRADIENT_BG] = enabled }
  }

  suspend fun setDockSurfaceStyle(style: BarSurfaceStyle) {
    editAndSyncProfileStore { it[Keys.DOCK_SURFACE_STYLE] = style.name }
  }

  suspend fun setNavBarStyle(style: NavBarStyle) {
    editAndSyncProfileStore { it[Keys.NAV_BAR_STYLE] = style.name }
  }

  suspend fun setPlayerOverlayStyle(style: BarSurfaceStyle) {
    editAndSyncProfileStore { it[Keys.PLAYER_OVERLAY_STYLE] = style.name }
  }

  suspend fun setMiniPlayerPipMode(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.MINI_PLAYER_PIP_MODE] = enabled }
  }

  suspend fun setDockShowLabels(showLabels: Boolean) {
    editAndSyncProfileStore { it[Keys.DOCK_SHOW_LABELS] = showLabels }
  }

  suspend fun setControlsHideSeconds(seconds: Int) {
    editAndSyncProfileStore { it[Keys.CONTROLS_HIDE_SECONDS] = seconds.coerceIn(3, 15) }
  }

  suspend fun setSeekStepSeconds(seconds: Int) {
    val snapped = ((seconds / 5).coerceIn(1, 6)) * 5
    editAndSyncProfileStore { it[Keys.SEEK_STEP_SECONDS] = snapped }
  }

  suspend fun setViewLayoutMode(mode: ViewLayoutMode) {
    editAndSyncProfileStore { it[Keys.VIEW_LAYOUT] = mode.name }
  }

  suspend fun setOfflineCacheEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.OFFLINE_CACHE_ENABLED] = enabled }
  }

  suspend fun setAutoPipOnLeave(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.AUTO_PIP_ON_LEAVE] = enabled }
  }

  suspend fun setLastPlayedChannelId(channelId: String) {
    editAndSyncProfileStore { it[Keys.LAST_CHANNEL_ID] = channelId }
  }

  suspend fun hideCategory(category: String) {
    val clean = category.trim()
    if (clean.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet()
      prefs[Keys.HIDDEN_CATEGORIES] = current + clean
    }
  }

  suspend fun unhideCategory(category: String) {
    editAndSyncProfileStore { prefs ->
      val current = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet()
      prefs[Keys.HIDDEN_CATEGORIES] = current - category
    }
  }

  suspend fun unhideAllCategories() {
    editAndSyncProfileStore { prefs ->
      prefs[Keys.HIDDEN_CATEGORIES] = emptySet()
    }
  }

  suspend fun hideProvider(provider: String) {
    val clean = provider.trim()
    if (clean.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = prefs[Keys.HIDDEN_PROVIDERS] ?: emptySet()
      prefs[Keys.HIDDEN_PROVIDERS] = current + clean
    }
  }

  suspend fun unhideProvider(provider: String) {
    editAndSyncProfileStore { prefs ->
      val current = prefs[Keys.HIDDEN_PROVIDERS] ?: emptySet()
      prefs[Keys.HIDDEN_PROVIDERS] = current - provider
    }
  }

  suspend fun unhideAllProviders() {
    editAndSyncProfileStore { prefs ->
      prefs[Keys.HIDDEN_PROVIDERS] = emptySet()
    }
  }

  suspend fun saveAddonSettings(
    manifestUrl: String,
    clownIptvEnabled: Boolean,
    jioTvPlusEnabled: Boolean,
    onlySelectedProviders: Boolean,
  ) {
    editAndSyncProfileStore {
      it[Keys.ADDON_MANIFEST_URL] = manifestUrl.trim()
      it[Keys.ADDON_CLOWN_IPTV] = clownIptvEnabled
      it[Keys.ADDON_JIOTV_PLUS] = jioTvPlusEnabled
      it[Keys.ADDON_ONLY_SELECTED_PROVIDERS] = onlySelectedProviders
    }
  }

  suspend fun saveAddonMetadata(name: String, version: String) {
    editAndSyncProfileStore {
      it[Keys.ADDON_NAME] = name
      it[Keys.ADDON_VERSION] = version
    }
  }

  suspend fun saveEpgSettings(url: String, lastUpdated: Long = System.currentTimeMillis()) {
    editAndSyncProfileStore {
      it[Keys.EPG_URL] = url.trim()
      if (url.isNotBlank()) {
        it[Keys.EPG_LAST_UPDATED] = lastUpdated
      } else {
        it[Keys.EPG_LAST_UPDATED] = 0L
      }
    }
  }

  suspend fun saveChannelResolution(channelId: String, resolutionLabel: String) {
    val cleanId = channelId.trim()
    val cleanLabel = resolutionLabel.trim()
    if (cleanId.isBlank() || cleanLabel.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = prefs[Keys.CHANNEL_RESOLUTIONS] ?: emptySet()
      val prefix = "$cleanId="
      val updated = current.filterNot { it.startsWith(prefix) }.toMutableSet()
      updated.add("$cleanId=$cleanLabel")
      prefs[Keys.CHANNEL_RESOLUTIONS] = updated
    }
  }

  suspend fun setSmartAutoCategorization(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SMART_AUTO_CATEGORIZATION] = enabled }
  }

  suspend fun setUiScale(scale: Float) {
    editAndSyncProfileStore { it[Keys.UI_SCALE] = scale.coerceIn(0.85f, 1.22f) }
  }

  suspend fun setPlayerGesturesEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.PLAYER_GESTURES_ENABLED] = enabled }
  }

  suspend fun setDoubleTapPlayPauseEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.DOUBLE_TAP_PLAY_PAUSE_ENABLED] = enabled }
  }

  suspend fun setSwipeChannelSwitchEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SWIPE_CHANNEL_SWITCH_ENABLED] = enabled }
  }

  suspend fun setNavBarExtraTabs(tabs: List<String>) {
    val sanitized =
      tabs.map { it.trim().uppercase() }
        .filter { it in ALLOWED_OPTIONAL_NAV_TABS }
        .distinct()
        .take(MAX_OPTIONAL_NAV_TABS)
    editAndSyncProfileStore { it[Keys.NAV_BAR_EXTRA_TABS] = sanitized.joinToString(",") }
  }

  suspend fun setNavBarActiveTabs(tabs: List<String>) {
    val sanitized =
      tabs.map { it.trim().uppercase() }
        .filter { it in ALL_CONFIGURABLE_NAV_TABS }
        .distinct()
        .take(MAX_ACTIVE_NAV_TABS)
        .ifEmpty { DEFAULT_ACTIVE_NAV_TABS }
    editAndSyncProfileStore { it[Keys.NAV_BAR_ACTIVE_TABS] = sanitized.joinToString(",") }
  }

  suspend fun saveVodAddons(addons: List<VodAddonConfig>) {
    editAndSyncProfileStore { it[Keys.VOD_ADDONS_JSON] = gson.toJson(addons) }
  }

  suspend fun saveLibraryItems(items: List<VodLibraryItem>) {
    editAndSyncProfileStore { it[Keys.LIBRARY_ITEMS_JSON] = gson.toJson(items) }
  }

  suspend fun saveContinueWatchingItems(items: List<ContinueWatchingItem>) {
    editAndSyncProfileStore { it[Keys.CONTINUE_WATCHING_JSON] = gson.toJson(items.take(24)) }
  }

  suspend fun saveDownloadItems(items: List<VodDownloadItem>) {
    editAndSyncProfileStore { it[Keys.DOWNLOAD_ITEMS_JSON] = gson.toJson(items) }
  }

  suspend fun setHomeHeroStyle(style: HomeHeroStyle) {
    editAndSyncProfileStore { it[Keys.HOME_HERO_STYLE] = style.name }
  }

  suspend fun setHomeHeroCatalogId(catalogId: String) {
    val clean = catalogId.trim().ifBlank { HomeFeedCatalogs.HERO_CATALOG_MIXED }
    editAndSyncProfileStore { it[Keys.HOME_HERO_CATALOG_ID] = clean }
  }

  suspend fun saveVodWatchStatuses(statuses: Map<String, WatchStatus>) {
    val serialized = statuses.mapValues { it.value.name }
    editAndSyncProfileStore { it[Keys.VOD_WATCH_STATUSES_JSON] = gson.toJson(serialized) }
  }

  suspend fun saveWatchedEpisodeIds(ids: Set<String>) {
    editAndSyncProfileStore { it[Keys.WATCHED_EPISODE_IDS] = ids }
  }

  suspend fun setCatalogRowStyle(rowKey: String, style: CatalogRowStyle) {
    if (rowKey.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = decodeCatalogRowStyleMap(prefs[Keys.CATALOG_ROW_STYLES_JSON]).toMutableMap()
      current[rowKey] = style
      prefs[Keys.CATALOG_ROW_STYLES_JSON] = gson.toJson(current.mapValues { it.value.name })
    }
  }

  suspend fun saveHomeFeedRows(rows: List<HomeFeedRowPref>) {
    editAndSyncProfileStore { it[Keys.HOME_FEED_ROWS_JSON] = gson.toJson(rows) }
  }

  suspend fun getHiddenHomeCatalogIds(): Set<String> {
    val prefs = context.dataStore.data.first()
    val slotId = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1"
    val stored =
      (prefs[Keys.HIDDEN_HOME_CATALOG_IDS] ?: emptySet())
        .map(HomeFeedCatalogs::canonicalRowId)
        .filter { it.isNotBlank() }
        .toSet()
    val cached = StartupProfileCache.loadHiddenHomeCatalogs(context, slotId)
    return stored + cached
  }

  suspend fun setHomeRowHidden(rowKeyOrId: String, hidden: Boolean) {
    val canonical = HomeFeedCatalogs.canonicalRowId(rowKeyOrId)
    if (canonical.isBlank()) return
    setHomeCatalogsHiddenBulk(mapOf(canonical to hidden))
  }

  suspend fun setHomeCatalogsHiddenBulk(changes: Map<String, Boolean>) {
    if (changes.isEmpty()) return
    val normalized =
      changes.entries
        .mapNotNull { (k, v) ->
          val c = HomeFeedCatalogs.canonicalRowId(k)
          if (c.isBlank()) null else c to v
        }
        .toMap()
    if (normalized.isEmpty()) return
    var activeSlot = "profile_1"
    var updatedHidden: Set<String> = emptySet()
    editAndSyncProfileStore { prefs ->
      activeSlot = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1"
      val currentHidden =
        (prefs[Keys.HIDDEN_HOME_CATALOG_IDS] ?: emptySet())
          .map(HomeFeedCatalogs::canonicalRowId)
          .filter { it.isNotBlank() }
          .toMutableSet()
      val currentRows =
        HomeFeedCatalogs.mergeWithDefaults(decodeList(prefs[Keys.HOME_FEED_ROWS_JSON])).toMutableList()
      var rowsChanged = false
      normalized.forEach { (id, shouldHide) ->
        if (shouldHide) currentHidden.add(id) else currentHidden.remove(id)
        when (id) {
          HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> prefs[Keys.SHOW_HOME_CONTINUE_WATCHING] = !shouldHide
          HomeFeedCatalogs.SECTION_LIVE_NOW -> prefs[Keys.SHOW_HOME_LIVE_NOW] = !shouldHide
          HomeFeedCatalogs.SECTION_ACTORS -> prefs[Keys.SHOW_HOME_ACTORS] = !shouldHide
          HomeFeedCatalogs.SECTION_PLATFORMS -> prefs[Keys.SHOW_HOME_PLATFORMS] = !shouldHide
          HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES -> prefs[Keys.SHOW_HOME_PRODUCTION_HOUSES] = !shouldHide
          else -> {
            val idx = currentRows.indexOfFirst { HomeFeedCatalogs.canonicalRowId(it.id) == id }
            if (idx >= 0) {
              currentRows[idx] = currentRows[idx].copy(enabled = !shouldHide)
              rowsChanged = true
            }
          }
        }
      }
      updatedHidden = currentHidden.toSet()
      prefs[Keys.HIDDEN_HOME_CATALOG_IDS] = updatedHidden
      if (rowsChanged) {
        prefs[Keys.HOME_FEED_ROWS_JSON] = gson.toJson(currentRows)
      }
      StartupProfileCache.saveHiddenHomeCatalogs(context, activeSlot, updatedHidden)
    }
  }

  suspend fun resetHomeFeedRows() {
    editAndSyncProfileStore { prefs ->
      val activeSlot = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1"
      prefs.remove(Keys.HOME_FEED_ROWS_JSON)
      prefs.remove(Keys.HIDDEN_HOME_CATALOG_IDS)
      StartupProfileCache.saveHiddenHomeCatalogs(context, activeSlot, emptySet())
    }
  }

  suspend fun setWatchedThresholdPercent(percent: Float) {
    val sanitized = sanitizeWatchedThresholdPercent(percent)
    editAndSyncProfileStore {
      it[Keys.WATCHED_THRESHOLD_PERCENT_FLOAT] = sanitized
      it[Keys.WATCHED_THRESHOLD_PERCENT] = kotlin.math.round(sanitized).toInt()
    }
  }

  suspend fun saveTmdbApiKey(apiKey: String) {
    val clean = apiKey.trim()
    editAndSyncProfileStore {
      if (clean.isEmpty()) {
        it.remove(Keys.TMDB_API_KEY)
      } else {
        it[Keys.TMDB_API_KEY] = clean
      }
    }
  }

  suspend fun clearTmdbApiKey() {
    editAndSyncProfileStore { it.remove(Keys.TMDB_API_KEY) }
  }

  suspend fun saveFanartApiKey(apiKey: String) {
    val clean = apiKey.trim()
    editAndSyncProfileStore {
      if (clean.isEmpty()) it.remove(Keys.FANART_API_KEY)
      else it[Keys.FANART_API_KEY] = clean
    }
  }

  suspend fun clearFanartApiKey() {
    editAndSyncProfileStore { it.remove(Keys.FANART_API_KEY) }
  }

  suspend fun saveOmdbApiKey(apiKey: String) {
    val clean = apiKey.trim()
    editAndSyncProfileStore {
      if (clean.isEmpty()) it.remove(Keys.OMDB_API_KEY)
      else it[Keys.OMDB_API_KEY] = clean
    }
  }

  suspend fun clearOmdbApiKey() {
    editAndSyncProfileStore { it.remove(Keys.OMDB_API_KEY) }
  }

  suspend fun saveSubtitleStyle(style: SubtitleStyleConfig) {
    val sanitized = style.sanitized()
    editAndSyncProfileStore { it[Keys.SUBTITLE_STYLE_JSON] = gson.toJson(sanitized) }
  }

  suspend fun setShowStreamSourceLogos(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_STREAM_SOURCE_LOGOS] = enabled }
  }

  suspend fun saveFavoriteActors(actors: List<VodCastMember>) {
    val clean =
      actors
        .map { it.copy(name = it.name.trim()) }
        .filter { it.name.isNotBlank() }
        .distinctBy { it.name.lowercase() }
    editAndSyncProfileStore { it[Keys.FAVORITE_ACTORS_JSON] = gson.toJson(clean) }
  }

  suspend fun setCatalogSize(size: CatalogSizeOption) {
    editAndSyncProfileStore {
      it[Keys.CATALOG_SIZE] = size.name
      it[Keys.CATALOG_SIZE_FRACTION] = size.sliderFraction
    }
  }

  suspend fun setCatalogSizeFraction(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    val nearest = CatalogSizeOption.nearestPreset(clamped)
    editAndSyncProfileStore {
      it[Keys.CATALOG_SIZE_FRACTION] = clamped
      it[Keys.CATALOG_SIZE] = nearest.name
    }
  }

  suspend fun setCatalogCornerRadiusDp(radiusDp: Float) {
    editAndSyncProfileStore { it[Keys.CATALOG_CORNER_RADIUS_DP] = radiusDp.coerceIn(0f, 26f) }
  }

  suspend fun setEntityHomeLayout(layout: EntityHomeLayoutOption) {
    editAndSyncProfileStore { it[Keys.ENTITY_HOME_LAYOUT] = layout.name }
  }

  suspend fun saveGlobalStreamFormat(format: StreamFormatConfig) {
    editAndSyncProfileStore { it[Keys.GLOBAL_STREAM_FORMAT_JSON] = gson.toJson(format) }
  }

  suspend fun savePerAddonStreamFormat(sourceKey: String, format: StreamFormatConfig?) {
    val cleanKey = sourceKey.trim()
    if (cleanKey.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = decodeStreamFormatMap(prefs[Keys.PER_ADDON_STREAM_FORMATS_JSON]).toMutableMap()
      if (format == null) {
        current.remove(cleanKey)
      } else {
        current[cleanKey] = format
      }
      prefs[Keys.PER_ADDON_STREAM_FORMATS_JSON] = gson.toJson(current)
    }
  }

  suspend fun saveCloudStreamRepos(repos: List<CloudStreamRepo>) {
    editAndSyncProfileStore { it[Keys.CLOUDSTREAM_REPOS_JSON] = gson.toJson(repos) }
  }

  suspend fun saveCloudStreamExtensions(extensions: List<CloudStreamExtension>) {
    editAndSyncProfileStore { it[Keys.CLOUDSTREAM_EXTENSIONS_JSON] = gson.toJson(extensions) }
  }

  suspend fun setSkipButtonsEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SKIP_BUTTONS_ENABLED] = enabled }
  }

  suspend fun setAutoSkipIntroEnabled(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.AUTO_SKIP_INTRO_ENABLED] = enabled }
  }

  suspend fun setShowPosterTitles(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_POSTER_TITLES] = enabled }
  }

  suspend fun setShowHomeCardType(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_CARD_TYPE] = enabled }
  }

  suspend fun setShowHomeCardYear(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_CARD_YEAR] = enabled }
  }

  suspend fun setShowHomeCardRating(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_CARD_RATING] = enabled }
  }

  suspend fun setHideHomeCardMetadata(hidden: Boolean) {
    editAndSyncProfileStore { it[Keys.HIDE_HOME_CARD_METADATA] = hidden }
  }

  suspend fun setPreferredStreamQuality(quality: Int) {
    val sanitized = if (quality in setOf(0, 2160, 1440, 1080, 720, 480)) quality else 0
    editAndSyncProfileStore { it[Keys.PREFERRED_STREAM_QUALITY] = sanitized }
  }

  suspend fun setAutoResolveStreams(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.AUTO_RESOLVE_STREAMS] = enabled }
  }

  suspend fun setAutoFailoverStreams(enabled: Boolean) {
    editAndSyncProfileStore { it[Keys.AUTO_FAILOVER_STREAMS] = enabled }
  }

  suspend fun setProgressBarStyle(style: ProgressBarStyle) {
    editAndSyncProfileStore { it[Keys.PROGRESS_BAR_STYLE] = style.name }
  }

  suspend fun setProgressBarColorMode(mode: ProgressBarColorMode) {
    editAndSyncProfileStore { it[Keys.PROGRESS_BAR_COLOR_MODE] = mode.name }
  }

  suspend fun setProgressBarThicknessPercent(percent: Int) {
    val clamped = percent.coerceIn(50, 200)
    editAndSyncProfileStore { it[Keys.PROGRESS_BAR_THICKNESS_PERCENT] = clamped }
  }

  suspend fun setProgressBarKnobStyle(knob: ProgressBarKnobStyle) {
    editAndSyncProfileStore { it[Keys.PROGRESS_BAR_KNOB_STYLE] = knob.name }
  }

  suspend fun setProgressBarRightTimeMode(mode: ProgressBarRightTimeMode) {
    editAndSyncProfileStore { it[Keys.PROGRESS_BAR_RIGHT_TIME_MODE] = mode.name }
  }

  suspend fun setShowHomeContinueWatching(visible: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_CONTINUE_WATCHING] = visible }
  }

  suspend fun setShowHomeLiveNow(visible: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_LIVE_NOW] = visible }
  }

  suspend fun setShowHomeActors(visible: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_ACTORS] = visible }
  }

  suspend fun setShowHomePlatforms(visible: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_PLATFORMS] = visible }
  }

  suspend fun setShowHomeProductionHouses(visible: Boolean) {
    editAndSyncProfileStore { it[Keys.SHOW_HOME_PRODUCTION_HOUSES] = visible }
  }

  suspend fun setHomeCatalogLayout(layout: HomeCatalogLayoutOption) {
    editAndSyncProfileStore { it[Keys.HOME_CATALOG_LAYOUT] = layout.name }
  }

  suspend fun setEpisodeCardStyle(style: EpisodeCardStyleOption) {
    editAndSyncProfileStore { it[Keys.EPISODE_CARD_STYLE] = style.name }
  }

  suspend fun saveHomeSectionOrder(order: List<String>) {
    val clean = order.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    editAndSyncProfileStore { it[Keys.HOME_SECTION_ORDER_JSON] = gson.toJson(clean) }
  }

  suspend fun saveCustomRankingSkins(skins: List<RankingSkin>, activeSkinId: String?) {
    val cleanSkins = RankingSkinCodec.sanitizeList(skins)
    val validActive = activeSkinId?.trim()?.takeIf { id -> cleanSkins.any { it.id == id } }
    editAndSyncProfileStore { prefs ->
      prefs[Keys.CUSTOM_RANKING_SKINS_JSON] = gson.toJson(cleanSkins)
      if (validActive != null) {
        prefs[Keys.ACTIVE_RANKING_SKIN_ID] = validActive
      } else {
        prefs.remove(Keys.ACTIVE_RANKING_SKIN_ID)
      }
    }
  }

  suspend fun setActiveRankingSkinId(activeSkinId: String?) {
    editAndSyncProfileStore { prefs ->
      val clean = activeSkinId?.trim()?.takeIf { it.isNotBlank() }
      if (clean != null) {
        prefs[Keys.ACTIVE_RANKING_SKIN_ID] = clean
      } else {
        prefs.remove(Keys.ACTIVE_RANKING_SKIN_ID)
      }
    }
  }

  suspend fun saveSeriesStreamPreference(seriesId: String, pref: SeriesStreamPreference) {
    val cleanId = seriesId.trim()
    if (cleanId.isBlank()) return
    editAndSyncProfileStore { prefs ->
      val current = decodeSeriesStreamPrefMap(prefs[Keys.SERIES_STREAM_PREFS_JSON]).toMutableMap()
      current[cleanId] = pref.copy(seriesId = cleanId, updatedAtMs = System.currentTimeMillis())
      // Keep the most recent 100 series preferences so storage stays tiny
      val pruned =
        if (current.size > 100) {
          current.entries.sortedByDescending { it.value.updatedAtMs }.take(100)
            .associate { it.key to it.value }
        } else {
          current
        }
      prefs[Keys.SERIES_STREAM_PREFS_JSON] = gson.toJson(pruned)
    }
  }

  suspend fun togglePinEntityToHome(entity: TmdbProductionEntity) {
    val entityId = entity.pinnedRowId()
    editAndSyncProfileStore { prefs ->
      val existingRows = decodeList<HomeFeedRowPref>(prefs[Keys.HOME_FEED_ROWS_JSON])
      val storedJson = prefs[Keys.FAVORITE_ENTITIES_JSON]
      val currentEntities =
        if (storedJson != null) {
          decodeList<TmdbProductionEntity>(storedJson).toMutableList()
        } else {
          existingRows.mapNotNull { it.companyOrPlatform }.distinctBy { it.pinnedRowId() }.toMutableList()
        }
      val existingIdx = currentEntities.indexOfFirst { it.pinnedRowId() == entityId }
      if (existingIdx >= 0) {
        currentEntities.removeAt(existingIdx)
      } else {
        currentEntities.add(0, entity)
      }
      prefs[Keys.FAVORITE_ENTITIES_JSON] = gson.toJson(currentEntities.distinctBy { it.pinnedRowId() })
      val cleanedRows =
        HomeFeedCatalogs.mergeWithDefaults(existingRows)
          .filter { it.companyOrPlatform == null && it.id != entityId }
      prefs[Keys.HOME_FEED_ROWS_JSON] = gson.toJson(cleanedRows)
    }
  }

  suspend fun saveUserProfile(profile: VistaUserProfile) {
    val clean = profile.copy(
      name = profile.name.trim(),
      updatedAtMs = System.currentTimeMillis(),
    )
    editAndSyncProfileStore { it[Keys.USER_PROFILE_JSON] = gson.toJson(clean) }
  }

  suspend fun completeOnboarding(profile: VistaUserProfile) {
    val clean = profile.copy(
      name = profile.name.trim(),
      updatedAtMs = System.currentTimeMillis(),
    )
    editAndSyncProfileStore {
      it[Keys.USER_PROFILE_JSON] = gson.toJson(clean)
      it[Keys.ONBOARDING_COMPLETE] = true
    }
  }

  suspend fun skipOnboarding() {
    editAndSyncProfileStore { prefs ->
      if (prefs[Keys.USER_PROFILE_JSON].isNullOrBlank()) {
        prefs[Keys.USER_PROFILE_JSON] = gson.toJson(VistaUserProfile())
      }
      prefs[Keys.ONBOARDING_COMPLETE] = true
    }
  }

  suspend fun setOnboardingComplete(complete: Boolean) {
    context.dataStore.edit { it[Keys.ONBOARDING_COMPLETE] = complete }
  }

  suspend fun switchProfileSlot(slotId: String): Boolean {
    var switched = false
    var backupStore: MultiProfileStore? = null
    context.dataStore.edit { prefs ->
      val store = buildSyncedStoreInPrefs(prefs)
      val target = store.slots.firstOrNull { it.slotId == slotId } ?: return@edit
      applySnapshotToPreferences(prefs, target)
      val updatedStore = store.copy(activeSlotId = target.slotId)
      prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = target.slotId
      prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(updatedStore.slots)
      prefs[Keys.ONBOARDING_COMPLETE] = true
      backupStore = updatedStore
      switched = true
    }
    backupStore?.let { store ->
      withContext(Dispatchers.IO) { ProfileBackupStorage.writeBackup(context, store) }
    }
    return switched
  }

  suspend fun createNewProfileSlot(profile: VistaUserProfile): ProfileAccountSnapshot? {
    var createdSlot: ProfileAccountSnapshot? = null
    var backupStore: MultiProfileStore? = null
    context.dataStore.edit { prefs ->
      val store = buildSyncedStoreInPrefs(prefs)
      if (store.slots.size >= MAX_PROFILE_SLOTS) return@edit
      val newSlotId = "profile_${UUID.randomUUID().toString().take(8)}"
      val cleanProfile = profile.copy(name = profile.name.trim(), updatedAtMs = System.currentTimeMillis())
      val newSlot =
        ProfileAccountSnapshot(
          slotId = newSlotId,
          profile = cleanProfile,
          addonManifestUrl = CncVerseDefaults.DEFAULT_MANIFEST_URL,
          vodAddons = defaultVodAddons(),
          navBarActiveTabs = DEFAULT_ACTIVE_NAV_TABS,
          homeFeedRows =
            HomeFeedCatalogs.buildTasteOrderedRows(
              interests = cleanProfile.contentInterests,
              genres = cleanProfile.favoriteGenres,
              languageCode = cleanProfile.languageCode,
            ),
          watchedThresholdPercent = 98.0f,
        )
      val updatedSlots = (store.slots + newSlot).take(MAX_PROFILE_SLOTS)
      val updatedStore = MultiProfileStore(activeSlotId = newSlotId, slots = updatedSlots)
      applySnapshotToPreferences(prefs, newSlot)
      prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = newSlotId
      prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(updatedSlots)
      prefs[Keys.ONBOARDING_COMPLETE] = true
      createdSlot = newSlot
      backupStore = updatedStore
    }
    backupStore?.let { store ->
      withContext(Dispatchers.IO) { ProfileBackupStorage.writeBackup(context, store) }
    }
    return createdSlot
  }

  suspend fun deleteProfileSlot(slotId: String): Boolean {
    var deleted = false
    var backupStore: MultiProfileStore? = null
    context.dataStore.edit { prefs ->
      val store = buildSyncedStoreInPrefs(prefs)
      if (store.slots.size <= 1) return@edit
      val remaining = store.slots.filterNot { it.slotId == slotId }
      if (remaining.size == store.slots.size) return@edit
      val nextActive =
        if (store.activeSlotId == slotId) remaining.first()
        else remaining.firstOrNull { it.slotId == store.activeSlotId } ?: remaining.first()
      if (store.activeSlotId == slotId) {
        applySnapshotToPreferences(prefs, nextActive)
      }
      val updatedStore = MultiProfileStore(activeSlotId = nextActive.slotId, slots = remaining)
      prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = nextActive.slotId
      prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(remaining)
      backupStore = updatedStore
      deleted = true
    }
    backupStore?.let { store ->
      withContext(Dispatchers.IO) { ProfileBackupStorage.writeBackup(context, store) }
    }
    return deleted
  }

  suspend fun restoreFromUninstallBackupIfEmpty(): Boolean {
    val externalStore =
      withContext(Dispatchers.IO) { ProfileBackupStorage.readBackup(context) } ?: return false
    var restored = false
    context.dataStore.edit { prefs ->
      val hasExisting =
        !prefs[Keys.PROFILE_SLOTS_JSON].isNullOrBlank() ||
          !prefs[Keys.USER_PROFILE_JSON].isNullOrBlank() ||
          prefs[Keys.ONBOARDING_COMPLETE] == true
      if (hasExisting) return@edit
      val hydratedSlots =
        externalStore.slots.map { slot ->
          val restoredPhoto =
            ProfilePhotoStorage.restorePhotoFromBase64(context, slot.profile.photoBase64Thumb)
          if (restoredPhoto != null) {
            slot.copy(profile = slot.profile.copy(photoPath = restoredPhoto))
          } else {
            slot
          }
        }
      val activeSlot =
        hydratedSlots.firstOrNull { it.slotId == externalStore.activeSlotId }
          ?: hydratedSlots.firstOrNull()
          ?: return@edit
      applySnapshotToPreferences(prefs, activeSlot)
      prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = activeSlot.slotId
      prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(hydratedSlots)
      prefs[Keys.ONBOARDING_COMPLETE] = true
      restored = true
    }
    return restored
  }

  suspend fun syncActiveProfileBackupNow() {
    var backupStore: MultiProfileStore? = null
    context.dataStore.edit { prefs ->
      if (prefs[Keys.ONBOARDING_COMPLETE] == true || !prefs[Keys.USER_PROFILE_JSON].isNullOrBlank()) {
        val store = buildSyncedStoreInPrefs(prefs)
        prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = store.activeSlotId
        prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(store.slots)
        backupStore = store
      }
    }
    backupStore?.let { store ->
      withContext(Dispatchers.IO) { ProfileBackupStorage.writeBackup(context, store) }
    }
  }

  private suspend fun editAndSyncProfileStore(block: (MutablePreferences) -> Unit) {
    var backupStore: MultiProfileStore? = null
    context.dataStore.edit { prefs ->
      block(prefs)
      if (prefs[Keys.ONBOARDING_COMPLETE] == true || !prefs[Keys.USER_PROFILE_JSON].isNullOrBlank()) {
        val store = buildSyncedStoreInPrefs(prefs)
        prefs[Keys.ACTIVE_PROFILE_SLOT_ID] = store.activeSlotId
        prefs[Keys.PROFILE_SLOTS_JSON] = gson.toJson(store.slots)
        backupStore = store
      }
    }
    backupStore?.let { store ->
      withContext(Dispatchers.IO) { ProfileBackupStorage.writeBackup(context, store) }
    }
  }

  private fun buildSyncedStoreInPrefs(prefs: Preferences): MultiProfileStore {
    val activeId = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: "profile_1"
    val existing = decodeList<ProfileAccountSnapshot>(prefs[Keys.PROFILE_SLOTS_JSON]).mapNotNull(::sanitizeProfileSnapshot)
    val liveSnapshot = extractSnapshotFromPreferences(prefs, activeId)
    val merged =
      if (existing.isEmpty()) {
        listOf(liveSnapshot)
      } else {
        val replaced = existing.map { if (it.slotId == activeId) liveSnapshot else it }
        if (replaced.any { it.slotId == activeId }) replaced
        else (listOf(liveSnapshot) + replaced).take(MAX_PROFILE_SLOTS)
      }
    return MultiProfileStore(activeSlotId = activeId, slots = merged)
  }

  private fun extractSnapshotFromPreferences(prefs: Preferences, slotId: String): ProfileAccountSnapshot {
    val profile =
      prefs[Keys.USER_PROFILE_JSON]?.let { raw ->
        sanitizeUserProfile(runCatching { gson.fromJson(raw, VistaUserProfile::class.java) }.getOrNull())
      } ?: VistaUserProfile()
    val vodAddons =
      decodeList<VodAddonConfig>(prefs[Keys.VOD_ADDONS_JSON]).let { list ->
        if (list.isEmpty()) defaultVodAddons() else list
      }
    val channelRes =
      (prefs[Keys.CHANNEL_RESOLUTIONS] ?: emptySet())
        .mapNotNull { entry ->
          val sep = entry.indexOf('=')
          if (sep > 0 && sep + 1 < entry.length) entry.substring(0, sep) to entry.substring(sep + 1) else null
        }
        .toMap()
    val watchStatuses = decodeWatchStatusMap(prefs[Keys.VOD_WATCH_STATUSES_JSON]).mapValues { it.value.name }
    val rowStyles = decodeCatalogRowStyleMap(prefs[Keys.CATALOG_ROW_STYLES_JSON]).mapValues { it.value.name }
    val navTabs =
      prefs[Keys.NAV_BAR_ACTIVE_TABS]
        ?.split(',')
        ?.map { it.trim().uppercase() }
        ?.filter { it in ALL_CONFIGURABLE_NAV_TABS }
        ?.distinct()
        ?.take(MAX_ACTIVE_NAV_TABS)
        ?.ifEmpty { DEFAULT_ACTIVE_NAV_TABS }
        ?: DEFAULT_ACTIVE_NAV_TABS

    return ProfileAccountSnapshot(
      slotId = slotId,
      profile = profile,
      themeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name,
      accentColor = prefs[Keys.ACCENT_COLOR] ?: AccentColorOption.BLUE.name,
      customAccentHue = prefs[Keys.CUSTOM_ACCENT_HUE],
      customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX],
      savedCustomColors = sanitizeSavedHexList(decodeList(prefs[Keys.SAVED_CUSTOM_COLORS_JSON])),
      useGradientBackground = prefs[Keys.USE_GRADIENT_BG] ?: false,
      dockSurfaceStyle = prefs[Keys.DOCK_SURFACE_STYLE] ?: BarSurfaceStyle.AMOLED.name,
      navBarStyle = prefs[Keys.NAV_BAR_STYLE] ?: NavBarStyle.MODERN.name,
      playerOverlayStyle = prefs[Keys.PLAYER_OVERLAY_STYLE] ?: BarSurfaceStyle.AMOLED.name,
      miniPlayerPipMode = prefs[Keys.MINI_PLAYER_PIP_MODE] ?: false,
      dockShowLabels = prefs[Keys.DOCK_SHOW_LABELS] ?: true,
      controlsHideSeconds = (prefs[Keys.CONTROLS_HIDE_SECONDS] ?: 5).coerceIn(3, 15),
      seekStepSeconds = ((prefs[Keys.SEEK_STEP_SECONDS] ?: 10) / 5).coerceIn(1, 6) * 5,
      watchedThresholdPercent =
        sanitizeWatchedThresholdPercent(
          prefs[Keys.WATCHED_THRESHOLD_PERCENT_FLOAT]
            ?: prefs[Keys.WATCHED_THRESHOLD_PERCENT]?.toFloat()
            ?: 98.0f
        ),
      viewLayoutMode = prefs[Keys.VIEW_LAYOUT] ?: ViewLayoutMode.GRID.name,
      offlineCacheEnabled = prefs[Keys.OFFLINE_CACHE_ENABLED] ?: true,
      autoPipOnLeave = prefs[Keys.AUTO_PIP_ON_LEAVE] ?: true,
      lastPlayedChannelId = prefs[Keys.LAST_CHANNEL_ID],
      addonManifestUrl = prefs[Keys.ADDON_MANIFEST_URL]?.takeIf { it.isNotBlank() } ?: CncVerseDefaults.DEFAULT_MANIFEST_URL,
      addonName = prefs[Keys.ADDON_NAME].orEmpty(),
      addonVersion = prefs[Keys.ADDON_VERSION].orEmpty(),
      addonClownIptvEnabled = prefs[Keys.ADDON_CLOWN_IPTV] ?: true,
      addonJioTvPlusEnabled = prefs[Keys.ADDON_JIOTV_PLUS] ?: true,
      addonOnlySelectedProviders = prefs[Keys.ADDON_ONLY_SELECTED_PROVIDERS] ?: false,
      hiddenCategories = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet(),
      hiddenProviders = prefs[Keys.HIDDEN_PROVIDERS] ?: emptySet(),
      epgUrl = prefs[Keys.EPG_URL].orEmpty(),
      epgLastUpdated = prefs[Keys.EPG_LAST_UPDATED] ?: 0L,
      channelResolutions = channelRes,
      smartAutoCategorization = prefs[Keys.SMART_AUTO_CATEGORIZATION] ?: true,
      uiScale = (prefs[Keys.UI_SCALE] ?: 1.08f).coerceIn(0.85f, 1.22f),
      playerGesturesEnabled = prefs[Keys.PLAYER_GESTURES_ENABLED] ?: true,
      doubleTapPlayPauseEnabled = prefs[Keys.DOUBLE_TAP_PLAY_PAUSE_ENABLED] ?: true,
      swipeChannelSwitchEnabled = prefs[Keys.SWIPE_CHANNEL_SWITCH_ENABLED] ?: true,
      navBarActiveTabs = navTabs,
      vodAddons = vodAddons,
      libraryItems = decodeList(prefs[Keys.LIBRARY_ITEMS_JSON]),
      continueWatchingItems = decodeList(prefs[Keys.CONTINUE_WATCHING_JSON]),
      downloadItems = decodeList(prefs[Keys.DOWNLOAD_ITEMS_JSON]),
      homeHeroStyle = prefs[Keys.HOME_HERO_STYLE] ?: HomeHeroStyle.CURVED_SHEET.name,
      homeHeroCatalogId = prefs[Keys.HOME_HERO_CATALOG_ID]?.takeIf { it.isNotBlank() } ?: HomeFeedCatalogs.HERO_CATALOG_MIXED,
      vodWatchStatuses = watchStatuses,
      watchedEpisodeIds = prefs[Keys.WATCHED_EPISODE_IDS] ?: emptySet(),
      catalogRowStyles = rowStyles,
      homeFeedRows =
        HomeFeedCatalogs.mergeWithDefaults(decodeList(prefs[Keys.HOME_FEED_ROWS_JSON]))
          .filter { it.companyOrPlatform == null },
      hiddenHomeCatalogIds =
        (prefs[Keys.HIDDEN_HOME_CATALOG_IDS] ?: emptySet())
          .map(HomeFeedCatalogs::canonicalRowId)
          .filter { it.isNotBlank() }
          .toSet(),
      tmdbApiKey = prefs[Keys.TMDB_API_KEY]?.trim().orEmpty(),
      fanartApiKey = prefs[Keys.FANART_API_KEY]?.trim().orEmpty(),
      omdbApiKey = prefs[Keys.OMDB_API_KEY]?.trim().orEmpty(),
      subtitleStyle =
        prefs[Keys.SUBTITLE_STYLE_JSON]?.let { raw ->
          runCatching { gson.fromJson(raw, SubtitleStyleConfig::class.java) }.getOrNull()?.sanitized()
        } ?: SubtitleStyleConfig(),
      showStreamSourceLogos = prefs[Keys.SHOW_STREAM_SOURCE_LOGOS] ?: true,
      favoriteActors = decodeList(prefs[Keys.FAVORITE_ACTORS_JSON]),
      favoriteEntities = run {
        val storedJson = prefs[Keys.FAVORITE_ENTITIES_JSON]
        if (storedJson != null) decodeList(storedJson)
        else decodeList<HomeFeedRowPref>(prefs[Keys.HOME_FEED_ROWS_JSON]).mapNotNull { it.companyOrPlatform }.distinctBy { it.pinnedRowId() }
      },
      entityHomeLayout = prefs[Keys.ENTITY_HOME_LAYOUT] ?: EntityHomeLayoutOption.BANNER.name,
      catalogSize = prefs[Keys.CATALOG_SIZE] ?: CatalogSizeOption.MID.name,
      catalogCornerRadiusDp = (prefs[Keys.CATALOG_CORNER_RADIUS_DP] ?: 14f).coerceIn(0f, 26f),
      globalStreamFormat =
        sanitizeStreamFormatConfig(
          prefs[Keys.GLOBAL_STREAM_FORMAT_JSON]?.let { raw ->
            runCatching { gson.fromJson(raw, StreamFormatConfig::class.java) }.getOrNull()
          }
        ),
      perAddonStreamFormats = decodeStreamFormatMap(prefs[Keys.PER_ADDON_STREAM_FORMATS_JSON]),
      cloudStreamRepos = decodeList<CloudStreamRepo>(prefs[Keys.CLOUDSTREAM_REPOS_JSON]).mapNotNull(::sanitizeCloudStreamRepo),
      cloudStreamExtensions =
        decodeList<CloudStreamExtension>(prefs[Keys.CLOUDSTREAM_EXTENSIONS_JSON]).mapNotNull(::sanitizeCloudStreamExtension),
      skipButtonsEnabled = prefs[Keys.SKIP_BUTTONS_ENABLED] ?: true,
      autoSkipIntroEnabled = prefs[Keys.AUTO_SKIP_INTRO_ENABLED] ?: false,
      showPosterTitles = prefs[Keys.SHOW_POSTER_TITLES] ?: true,
      showHomeCardType = prefs[Keys.SHOW_HOME_CARD_TYPE] ?: true,
      showHomeCardYear = prefs[Keys.SHOW_HOME_CARD_YEAR] ?: true,
      showHomeCardRating = prefs[Keys.SHOW_HOME_CARD_RATING] ?: true,
      hideHomeCardMetadata = prefs[Keys.HIDE_HOME_CARD_METADATA] ?: false,
      seriesStreamPreferences = decodeSeriesStreamPrefMap(prefs[Keys.SERIES_STREAM_PREFS_JSON]),
      progressBarStyle = prefs[Keys.PROGRESS_BAR_STYLE] ?: ProgressBarStyle.THUMB.name,
      progressBarColorMode = prefs[Keys.PROGRESS_BAR_COLOR_MODE] ?: ProgressBarColorMode.ACCENT.name,
      progressBarThicknessPercent = (prefs[Keys.PROGRESS_BAR_THICKNESS_PERCENT] ?: 100).coerceIn(50, 200),
      progressBarKnobStyle = prefs[Keys.PROGRESS_BAR_KNOB_STYLE] ?: ProgressBarKnobStyle.WITH_STYLE.name,
      progressBarRightTimeMode =
        prefs[Keys.PROGRESS_BAR_RIGHT_TIME_MODE] ?: ProgressBarRightTimeMode.TOTAL_LENGTH.name,
      showHomeContinueWatching = prefs[Keys.SHOW_HOME_CONTINUE_WATCHING] ?: true,
      showHomeLiveNow = prefs[Keys.SHOW_HOME_LIVE_NOW] ?: true,
      showHomeActors = prefs[Keys.SHOW_HOME_ACTORS] ?: true,
      showHomePlatforms = prefs[Keys.SHOW_HOME_PLATFORMS] ?: true,
      showHomeProductionHouses = prefs[Keys.SHOW_HOME_PRODUCTION_HOUSES] ?: true,
      homeCatalogLayout = prefs[Keys.HOME_CATALOG_LAYOUT] ?: HomeCatalogLayoutOption.POSTER_ROW.name,
      episodeCardStyle = prefs[Keys.EPISODE_CARD_STYLE] ?: EpisodeCardStyleOption.CARDS.name,
      homeSectionOrder = decodeList<String>(prefs[Keys.HOME_SECTION_ORDER_JSON]).map { it.trim() }.filter { it.isNotBlank() }.distinct(),
      customRankingSkins = RankingSkinCodec.sanitizeList(decodeList<RankingSkin>(prefs[Keys.CUSTOM_RANKING_SKINS_JSON])),
      activeRankingSkinId = prefs[Keys.ACTIVE_RANKING_SKIN_ID]?.trim()?.takeIf { it.isNotBlank() },
      updatedAtMs = System.currentTimeMillis(),
    )
  }

  private fun applySnapshotToPreferences(prefs: MutablePreferences, rawSnapshot: ProfileAccountSnapshot) {
    val snapshot = sanitizeProfileSnapshot(rawSnapshot) ?: return
    prefs[Keys.USER_PROFILE_JSON] = gson.toJson(snapshot.profile)
    prefs[Keys.THEME_MODE] = snapshot.themeMode
    prefs[Keys.ACCENT_COLOR] = snapshot.accentColor
    if (snapshot.customAccentHue != null && snapshot.customAccentHue in 0f..360f) {
      prefs[Keys.CUSTOM_ACCENT_HUE] = snapshot.customAccentHue
    } else {
      prefs.remove(Keys.CUSTOM_ACCENT_HUE)
    }
    if (!snapshot.customAccentHex.isNullOrBlank()) {
      prefs[Keys.CUSTOM_ACCENT_HEX] = snapshot.customAccentHex
    } else {
      prefs.remove(Keys.CUSTOM_ACCENT_HEX)
    }
    prefs[Keys.SAVED_CUSTOM_COLORS_JSON] =
      gson.toJson(sanitizeSavedHexList(snapshot.savedCustomColors.orEmpty()))
    prefs[Keys.USE_GRADIENT_BG] = snapshot.useGradientBackground
    prefs[Keys.DOCK_SURFACE_STYLE] = snapshot.dockSurfaceStyle
    prefs[Keys.NAV_BAR_STYLE] = snapshot.navBarStyle
    prefs[Keys.PLAYER_OVERLAY_STYLE] = snapshot.playerOverlayStyle
    prefs[Keys.MINI_PLAYER_PIP_MODE] = snapshot.miniPlayerPipMode
    prefs[Keys.DOCK_SHOW_LABELS] = snapshot.dockShowLabels
    prefs[Keys.CONTROLS_HIDE_SECONDS] = snapshot.controlsHideSeconds.coerceIn(3, 15)
    prefs[Keys.SEEK_STEP_SECONDS] = ((snapshot.seekStepSeconds / 5).coerceIn(1, 6)) * 5
    val sanitizedThreshold =
      sanitizeWatchedThresholdPercent(
        if (snapshot.watchedThresholdPercent <= 0f) 98.0f else snapshot.watchedThresholdPercent
      )
    prefs[Keys.WATCHED_THRESHOLD_PERCENT_FLOAT] = sanitizedThreshold
    prefs[Keys.WATCHED_THRESHOLD_PERCENT] = kotlin.math.round(sanitizedThreshold).toInt()
    prefs[Keys.VIEW_LAYOUT] = snapshot.viewLayoutMode
    prefs[Keys.OFFLINE_CACHE_ENABLED] = snapshot.offlineCacheEnabled
    prefs[Keys.AUTO_PIP_ON_LEAVE] = snapshot.autoPipOnLeave
    if (!snapshot.lastPlayedChannelId.isNullOrBlank()) {
      prefs[Keys.LAST_CHANNEL_ID] = snapshot.lastPlayedChannelId
    } else {
      prefs.remove(Keys.LAST_CHANNEL_ID)
    }
    prefs[Keys.ADDON_MANIFEST_URL] =
      snapshot.addonManifestUrl.ifBlank { CncVerseDefaults.DEFAULT_MANIFEST_URL }
    prefs[Keys.ADDON_NAME] = snapshot.addonName
    prefs[Keys.ADDON_VERSION] = snapshot.addonVersion
    prefs[Keys.ADDON_CLOWN_IPTV] = snapshot.addonClownIptvEnabled
    prefs[Keys.ADDON_JIOTV_PLUS] = snapshot.addonJioTvPlusEnabled
    prefs[Keys.ADDON_ONLY_SELECTED_PROVIDERS] = snapshot.addonOnlySelectedProviders
    prefs[Keys.HIDDEN_CATEGORIES] = snapshot.hiddenCategories
    prefs[Keys.HIDDEN_PROVIDERS] = snapshot.hiddenProviders
    prefs[Keys.EPG_URL] = snapshot.epgUrl
    prefs[Keys.EPG_LAST_UPDATED] = snapshot.epgLastUpdated
    prefs[Keys.CHANNEL_RESOLUTIONS] =
      snapshot.channelResolutions.entries.map { "${it.key}=${it.value}" }.toSet()
    prefs[Keys.SMART_AUTO_CATEGORIZATION] = snapshot.smartAutoCategorization
    prefs[Keys.UI_SCALE] = snapshot.uiScale.coerceIn(0.85f, 1.22f)
    prefs[Keys.PLAYER_GESTURES_ENABLED] = snapshot.playerGesturesEnabled
    prefs[Keys.DOUBLE_TAP_PLAY_PAUSE_ENABLED] = snapshot.doubleTapPlayPauseEnabled
    prefs[Keys.SWIPE_CHANNEL_SWITCH_ENABLED] = snapshot.swipeChannelSwitchEnabled
    prefs[Keys.NAV_BAR_ACTIVE_TABS] =
      snapshot.navBarActiveTabs.ifEmpty { DEFAULT_ACTIVE_NAV_TABS }.joinToString(",")
    prefs[Keys.VOD_ADDONS_JSON] =
      gson.toJson(snapshot.vodAddons.ifEmpty { defaultVodAddons() })
    prefs[Keys.LIBRARY_ITEMS_JSON] = gson.toJson(snapshot.libraryItems)
    prefs[Keys.CONTINUE_WATCHING_JSON] = gson.toJson(snapshot.continueWatchingItems)
    prefs[Keys.DOWNLOAD_ITEMS_JSON] = gson.toJson(snapshot.downloadItems)
    prefs[Keys.HOME_HERO_STYLE] = snapshot.homeHeroStyle
    prefs[Keys.HOME_HERO_CATALOG_ID] =
      snapshot.homeHeroCatalogId.ifBlank { HomeFeedCatalogs.HERO_CATALOG_MIXED }
    prefs[Keys.VOD_WATCH_STATUSES_JSON] = gson.toJson(snapshot.vodWatchStatuses)
    prefs[Keys.WATCHED_EPISODE_IDS] = snapshot.watchedEpisodeIds
    prefs[Keys.CATALOG_ROW_STYLES_JSON] = gson.toJson(snapshot.catalogRowStyles)
    val restoredHidden =
      snapshot.hiddenHomeCatalogIds
        .orEmpty()
        .map(HomeFeedCatalogs::canonicalRowId)
        .filter { it.isNotBlank() }
        .toSet()
    prefs[Keys.HIDDEN_HOME_CATALOG_IDS] = restoredHidden
    prefs[Keys.HOME_FEED_ROWS_JSON] =
      gson.toJson(
        HomeFeedCatalogs.mergeWithDefaults(snapshot.homeFeedRows)
          .filter { it.companyOrPlatform == null }
          .map { row ->
            if (HomeFeedCatalogs.canonicalRowId(row.id) in restoredHidden) row.copy(enabled = false) else row
          }
      )
    val slotForCache = prefs[Keys.ACTIVE_PROFILE_SLOT_ID]?.takeIf { it.isNotBlank() } ?: snapshot.slotId
    StartupProfileCache.saveHiddenHomeCatalogs(context, slotForCache, restoredHidden)
    val cleanKey = snapshot.tmdbApiKey.trim()
    if (cleanKey.isNotEmpty()) {
      prefs[Keys.TMDB_API_KEY] = cleanKey
    } else {
      prefs.remove(Keys.TMDB_API_KEY)
    }
    val cleanFanart = snapshot.fanartApiKey.orEmpty().trim()
    if (cleanFanart.isNotEmpty()) prefs[Keys.FANART_API_KEY] = cleanFanart
    else prefs.remove(Keys.FANART_API_KEY)
    val cleanOmdb = snapshot.omdbApiKey.orEmpty().trim()
    if (cleanOmdb.isNotEmpty()) prefs[Keys.OMDB_API_KEY] = cleanOmdb
    else prefs.remove(Keys.OMDB_API_KEY)
    snapshot.subtitleStyle?.sanitized()?.let { style ->
      prefs[Keys.SUBTITLE_STYLE_JSON] = gson.toJson(style)
    }
    prefs[Keys.SHOW_STREAM_SOURCE_LOGOS] = snapshot.showStreamSourceLogos
    prefs[Keys.FAVORITE_ACTORS_JSON] = gson.toJson(snapshot.favoriteActors.orEmpty())
    val migratedEntities =
      snapshot.favoriteEntities.orEmpty().ifEmpty {
        snapshot.homeFeedRows.mapNotNull { it.companyOrPlatform }.distinctBy { it.pinnedRowId() }
      }
    prefs[Keys.FAVORITE_ENTITIES_JSON] = gson.toJson(migratedEntities)
    prefs[Keys.ENTITY_HOME_LAYOUT] =
      snapshot.entityHomeLayout.ifBlank { EntityHomeLayoutOption.BANNER.name }
    prefs[Keys.CATALOG_SIZE] = snapshot.catalogSize.ifBlank { CatalogSizeOption.MID.name }
    prefs[Keys.CATALOG_CORNER_RADIUS_DP] =
      (snapshot.catalogCornerRadiusDp ?: 14f).coerceIn(0f, 26f)
    prefs[Keys.GLOBAL_STREAM_FORMAT_JSON] = gson.toJson(snapshot.globalStreamFormat ?: StreamFormatConfig())
    prefs[Keys.PER_ADDON_STREAM_FORMATS_JSON] = gson.toJson(snapshot.perAddonStreamFormats.orEmpty())
    prefs[Keys.CLOUDSTREAM_REPOS_JSON] = gson.toJson(snapshot.cloudStreamRepos.orEmpty())
    prefs[Keys.CLOUDSTREAM_EXTENSIONS_JSON] = gson.toJson(snapshot.cloudStreamExtensions.orEmpty())
    prefs[Keys.SKIP_BUTTONS_ENABLED] = snapshot.skipButtonsEnabled ?: true
    prefs[Keys.AUTO_SKIP_INTRO_ENABLED] = snapshot.autoSkipIntroEnabled ?: false
    prefs[Keys.SHOW_POSTER_TITLES] = snapshot.showPosterTitles ?: true
    prefs[Keys.SHOW_HOME_CARD_TYPE] = snapshot.showHomeCardType ?: true
    prefs[Keys.SHOW_HOME_CARD_YEAR] = snapshot.showHomeCardYear ?: true
    prefs[Keys.SHOW_HOME_CARD_RATING] = snapshot.showHomeCardRating ?: true
    prefs[Keys.HIDE_HOME_CARD_METADATA] = snapshot.hideHomeCardMetadata ?: false
    prefs[Keys.SERIES_STREAM_PREFS_JSON] = gson.toJson(snapshot.seriesStreamPreferences.orEmpty())
    prefs[Keys.PROGRESS_BAR_STYLE] =
      runCatching {
        ProgressBarStyle.valueOf(snapshot.progressBarStyle ?: ProgressBarStyle.THUMB.name).name
      }.getOrDefault(ProgressBarStyle.THUMB.name)
    prefs[Keys.PROGRESS_BAR_COLOR_MODE] =
      runCatching {
        ProgressBarColorMode.valueOf(
          snapshot.progressBarColorMode ?: ProgressBarColorMode.ACCENT.name
        ).name
      }.getOrDefault(ProgressBarColorMode.ACCENT.name)
    prefs[Keys.PROGRESS_BAR_THICKNESS_PERCENT] =
      (snapshot.progressBarThicknessPercent ?: 100).coerceIn(50, 200)
    prefs[Keys.PROGRESS_BAR_KNOB_STYLE] =
      runCatching {
        ProgressBarKnobStyle.valueOf(
          snapshot.progressBarKnobStyle ?: ProgressBarKnobStyle.WITH_STYLE.name
        ).name
      }.getOrDefault(ProgressBarKnobStyle.WITH_STYLE.name)
    prefs[Keys.PROGRESS_BAR_RIGHT_TIME_MODE] =
      runCatching {
        ProgressBarRightTimeMode.valueOf(
          snapshot.progressBarRightTimeMode ?: ProgressBarRightTimeMode.TOTAL_LENGTH.name
        ).name
      }.getOrDefault(ProgressBarRightTimeMode.TOTAL_LENGTH.name)
    prefs[Keys.SHOW_HOME_CONTINUE_WATCHING] = snapshot.showHomeContinueWatching ?: true
    prefs[Keys.SHOW_HOME_LIVE_NOW] = snapshot.showHomeLiveNow ?: true
    prefs[Keys.SHOW_HOME_ACTORS] = snapshot.showHomeActors ?: true
    prefs[Keys.SHOW_HOME_PLATFORMS] = snapshot.showHomePlatforms ?: true
    prefs[Keys.SHOW_HOME_PRODUCTION_HOUSES] = snapshot.showHomeProductionHouses ?: true
    prefs[Keys.HOME_CATALOG_LAYOUT] =
      runCatching {
        HomeCatalogLayoutOption.valueOf(
          snapshot.homeCatalogLayout ?: HomeCatalogLayoutOption.POSTER_ROW.name
        ).name
      }.getOrDefault(HomeCatalogLayoutOption.POSTER_ROW.name)
    prefs[Keys.EPISODE_CARD_STYLE] =
      runCatching {
        EpisodeCardStyleOption.valueOf(
          snapshot.episodeCardStyle ?: EpisodeCardStyleOption.CARDS.name
        ).name
      }.getOrDefault(EpisodeCardStyleOption.CARDS.name)
    prefs[Keys.HOME_SECTION_ORDER_JSON] =
      gson.toJson(snapshot.homeSectionOrder.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.distinct())
    val sanitizedSkins = RankingSkinCodec.sanitizeList(snapshot.customRankingSkins)
    prefs[Keys.CUSTOM_RANKING_SKINS_JSON] = gson.toJson(sanitizedSkins)
    val sanitizedActiveId = snapshot.activeRankingSkinId?.trim()?.takeIf { id -> sanitizedSkins.any { it.id == id } }
    if (sanitizedActiveId != null) {
      prefs[Keys.ACTIVE_RANKING_SKIN_ID] = sanitizedActiveId
    } else {
      prefs.remove(Keys.ACTIVE_RANKING_SKIN_ID)
    }
  }

  suspend fun applyVaultBackup(backup: VistaVaultBackup, restoredPhotoPath: String?) {
    val finalProfile =
      backup.profile.copy(
        photoPath = restoredPhotoPath ?: backup.profile.photoPath,
        updatedAtMs = System.currentTimeMillis(),
      )
    editAndSyncProfileStore { prefs ->
      prefs[Keys.USER_PROFILE_JSON] = gson.toJson(finalProfile)
      prefs[Keys.ONBOARDING_COMPLETE] = true
      backup.themeMode?.let { raw ->
        runCatching { ThemeMode.valueOf(raw) }.getOrNull()?.let { prefs[Keys.THEME_MODE] = it.name }
      }
      backup.accentColor?.let { raw ->
        runCatching { AccentColorOption.valueOf(raw) }.getOrNull()?.let { prefs[Keys.ACCENT_COLOR] = it.name }
      }
      backup.customAccentHue?.let { hue ->
        if (hue in 0f..360f) prefs[Keys.CUSTOM_ACCENT_HUE] = hue
      }
      backup.customAccentHex?.trim()?.removePrefix("#")?.uppercase()
        ?.takeIf { it.matches(Regex("^[0-9A-F]{6}$")) }
        ?.let { prefs[Keys.CUSTOM_ACCENT_HEX] = "#$it" }
      if (backup.savedCustomColors.isNotEmpty()) {
        prefs[Keys.SAVED_CUSTOM_COLORS_JSON] = gson.toJson(sanitizeSavedHexList(backup.savedCustomColors))
      }
      backup.homeHeroStyle?.let { raw ->
        runCatching { HomeHeroStyle.valueOf(raw) }.getOrNull()?.let { prefs[Keys.HOME_HERO_STYLE] = it.name }
      }
      backup.progressBarStyle?.let { raw ->
        runCatching { ProgressBarStyle.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.PROGRESS_BAR_STYLE] = it.name
        }
      }
      backup.progressBarColorMode?.let { raw ->
        runCatching { ProgressBarColorMode.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.PROGRESS_BAR_COLOR_MODE] = it.name
        }
      }
      backup.progressBarThicknessPercent?.let { value ->
        prefs[Keys.PROGRESS_BAR_THICKNESS_PERCENT] = value.coerceIn(50, 200)
      }
      backup.progressBarKnobStyle?.let { raw ->
        runCatching { ProgressBarKnobStyle.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.PROGRESS_BAR_KNOB_STYLE] = it.name
        }
      }
      backup.progressBarRightTimeMode?.let { raw ->
        runCatching { ProgressBarRightTimeMode.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.PROGRESS_BAR_RIGHT_TIME_MODE] = it.name
        }
      }
      backup.showHomeContinueWatching?.let { prefs[Keys.SHOW_HOME_CONTINUE_WATCHING] = it }
      backup.showHomeLiveNow?.let { prefs[Keys.SHOW_HOME_LIVE_NOW] = it }
      backup.showHomeActors?.let { prefs[Keys.SHOW_HOME_ACTORS] = it }
      backup.showHomePlatforms?.let { prefs[Keys.SHOW_HOME_PLATFORMS] = it }
      backup.showHomeProductionHouses?.let { prefs[Keys.SHOW_HOME_PRODUCTION_HOUSES] = it }
      backup.homeCatalogLayout?.let { raw ->
        runCatching { HomeCatalogLayoutOption.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.HOME_CATALOG_LAYOUT] = it.name
        }
      }
      backup.episodeCardStyle?.let { raw ->
        runCatching { EpisodeCardStyleOption.valueOf(raw) }.getOrNull()?.let {
          prefs[Keys.EPISODE_CARD_STYLE] = it.name
        }
      }
      backup.homeSectionOrder?.takeIf { it.isNotEmpty() }?.let { order ->
        prefs[Keys.HOME_SECTION_ORDER_JSON] =
          gson.toJson(order.map { it.trim() }.filter { it.isNotBlank() }.distinct())
      }
      backup.customRankingSkins?.let { rawSkins ->
        val sanitizedSkins = RankingSkinCodec.sanitizeList(rawSkins)
        prefs[Keys.CUSTOM_RANKING_SKINS_JSON] = gson.toJson(sanitizedSkins)
        val sanitizedActiveId =
          backup.activeRankingSkinId?.trim()?.takeIf { id -> sanitizedSkins.any { it.id == id } }
        if (sanitizedActiveId != null) {
          prefs[Keys.ACTIVE_RANKING_SKIN_ID] = sanitizedActiveId
        } else {
          prefs.remove(Keys.ACTIVE_RANKING_SKIN_ID)
        }
      }
      backup.tmdbApiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
        prefs[Keys.TMDB_API_KEY] = key
      }
      if (backup.vodAddons.isNotEmpty()) {
        prefs[Keys.VOD_ADDONS_JSON] = gson.toJson(backup.vodAddons)
      }
      if (backup.libraryItems.isNotEmpty()) {
        prefs[Keys.LIBRARY_ITEMS_JSON] = gson.toJson(backup.libraryItems)
      }
      if (backup.continueWatchingItems.isNotEmpty()) {
        prefs[Keys.CONTINUE_WATCHING_JSON] = gson.toJson(backup.continueWatchingItems)
      }
      if (backup.downloadItems.isNotEmpty()) {
        prefs[Keys.DOWNLOAD_ITEMS_JSON] = gson.toJson(backup.downloadItems)
      }
      if (backup.vodWatchStatuses.isNotEmpty()) {
        prefs[Keys.VOD_WATCH_STATUSES_JSON] = gson.toJson(backup.vodWatchStatuses)
      }
      if (backup.watchedEpisodeIds.isNotEmpty()) {
        prefs[Keys.WATCHED_EPISODE_IDS] = backup.watchedEpisodeIds
      }
    }
  }

  private fun decodeWatchStatusMap(json: String?): Map<String, WatchStatus> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
      val type = TypeToken.getParameterized(Map::class.java, String::class.java, String::class.java).type
      val raw = gson.fromJson<Map<String?, String?>>(json, type).orEmpty()
      buildMap {
        raw.forEach { (k, v) ->
          if (k != null && v != null) {
            runCatching { WatchStatus.valueOf(v) }.getOrNull()?.let { put(k, it) }
          }
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun decodeCatalogRowStyleMap(json: String?): Map<String, CatalogRowStyle> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
      val type = TypeToken.getParameterized(Map::class.java, String::class.java, String::class.java).type
      val raw = gson.fromJson<Map<String?, String?>>(json, type).orEmpty()
      buildMap {
        raw.forEach { (k, v) ->
          if (k != null && v != null) {
            runCatching { CatalogRowStyle.valueOf(v) }.getOrNull()?.let { put(k, it) }
          }
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun decodeStreamFormatMap(json: String?): Map<String, StreamFormatConfig> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
      val type =
        TypeToken.getParameterized(Map::class.java, String::class.java, StreamFormatConfig::class.java).type
      val raw = gson.fromJson<Map<String?, StreamFormatConfig?>>(json, type).orEmpty()
      buildMap {
        raw.forEach { (k, v) ->
          val cleanKey = k?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
          put(cleanKey, sanitizeStreamFormatConfig(v))
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun decodeSeriesStreamPrefMap(json: String?): Map<String, SeriesStreamPreference> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
      val type =
        TypeToken.getParameterized(Map::class.java, String::class.java, SeriesStreamPreference::class.java).type
      val raw = gson.fromJson<Map<String?, SeriesStreamPreference?>>(json, type).orEmpty()
      buildMap {
        raw.forEach { (k, v) ->
          val cleanKey = k?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
          val safeVal = v ?: return@forEach
          put(cleanKey, safeVal.copy(seriesId = safeVal.seriesId.ifBlank { cleanKey }))
        }
      }
    }.getOrDefault(emptyMap())
  }

  private inline fun <reified T> decodeList(json: String?): List<T> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
      val type = TypeToken.getParameterized(List::class.java, T::class.java).type
      gson.fromJson<List<T?>>(json, type).orEmpty().filterNotNull()
    }.getOrDefault(emptyList())
  }

  companion object {
    const val MAX_OPTIONAL_NAV_TABS = 2
    const val MAX_ACTIVE_NAV_TABS = 5
    val ALLOWED_OPTIONAL_NAV_TABS = setOf("LIBRARY", "DOWNLOADS", "SETTINGS", "MORE")
    val DEFAULT_ACTIVE_NAV_TABS = listOf("HOME", "LIVE_TV", "WATCH")
    val ALL_CONFIGURABLE_NAV_TABS = listOf(
      "HOME",
      "LIVE_TV",
      "WATCH",
      "LIBRARY",
      "DOWNLOADS",
      "SETTINGS",
      "MORE",
    )
  }
}

fun defaultVodAddons(): List<VodAddonConfig> = listOf(
  VodAddonConfig(
    manifestUrl = CinemetaDefaults.DEFAULT_MANIFEST_URL,
    name = CinemetaDefaults.DEFAULT_ADDON_NAME,
    enabled = true,
    isDefault = true,
    logoUrl = "https://www.stremio.com/website/cinemeta-logo.png",
  )
)
