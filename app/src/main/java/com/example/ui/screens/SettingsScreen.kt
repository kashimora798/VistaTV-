package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import com.example.ui.components.CompactBlurredDialog
import com.example.ui.components.LocalOpenProfileSwitcher
import com.example.ui.components.SolarIcons
import com.example.data.stream.SourceHealth
import com.example.data.stream.SourceHealthLabel
import com.example.ui.theme.contrastingOnColor
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.BuildConfig
import com.example.ui.theme.JetBrainsMonoFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.addon.AddonConnectionState
import com.example.data.addon.AddonDiagnosticsStore
import com.example.data.addon.CncVerseDefaults
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioManifest
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.TmdbConnectionStatus
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCatalogItem
import com.example.data.model.AccentColorOption
import com.example.data.model.BarSurfaceStyle
import com.example.data.model.CatalogSizeOption
import com.example.data.model.Channel
import com.example.data.model.EntityHomeLayoutOption
import com.example.data.model.EpisodeCardStyleOption
import com.example.data.model.HomeCatalogLayoutOption
import com.example.data.model.HomeHeroStyle
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.NavBarStyle
import com.example.data.model.PlaylistSource
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProgressBarColorMode
import com.example.data.model.ProgressBarKnobStyle
import com.example.data.model.ProgressBarRightTimeMode
import com.example.data.model.ProgressBarStyle
import com.example.data.model.progressBarThicknessLabel
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayoutMode
import com.example.data.model.VistaUserProfile
import com.example.data.model.effectiveCategory
import com.example.data.parser.DefaultManifestCatalog
import com.example.data.parser.EpgConnectionState
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.CustomProgressTrackCanvas
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.ProfileAvatarWithFrame
import com.example.ui.components.ProgressBarKnobBottomSheet
import com.example.ui.components.ProgressBarStyleBottomSheet
import com.example.ui.components.VistaBrandLockup
import com.example.ui.components.animateParallaxProgress
import com.example.ui.components.extractCoverDominantColor
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberElasticParallaxState
import com.example.ui.components.resolveProgressBarColor
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.VistaStrings
import com.example.ui.theme.localizedCatalogTitle
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.VodUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SettingsSection(val title: String) {
  HUB("Settings"),
  PROFILE("Profile"),
  APPEARANCE("Appearance"),
  NAVIGATION_TABS("Navigation & Tabs"),
  HOME_HERO("Home & Hero"),
  PLAYER("Player & Controls"),
  GESTURES("Gestures"),
  STREAM_FORMATTER("Stream Formatter"),
  HOME_FEED("Home feed"),
  ADDONS_SOURCES("Addons & Sources"),
  METADATA_TMDB("Metadata (TMDB)"),
  SOURCES("Addon & M3U Sources"),
  VISIBILITY("Channels & Categories"),
  FEEDBACK("Feedback"),
  ABOUT("About"),
}

private fun SettingsSection.parentSection(): SettingsSection =
  when (this) {
    SettingsSection.HOME_FEED -> SettingsSection.HOME_HERO
    SettingsSection.GESTURES -> SettingsSection.PLAYER
    SettingsSection.SOURCES,
    SettingsSection.VISIBILITY -> SettingsSection.ADDONS_SOURCES
    else -> SettingsSection.HUB
  }

private fun SettingsSection.localizedTitle(strings: VistaStrings): String =
  when (this) {
    SettingsSection.HUB -> strings.settingsTitle
    SettingsSection.PROFILE -> strings.profileTitle
    SettingsSection.APPEARANCE -> strings.appearanceTitle
    SettingsSection.NAVIGATION_TABS -> title
    SettingsSection.HOME_HERO -> title
    SettingsSection.PLAYER -> strings.playerControlsTitle
    SettingsSection.GESTURES -> strings.gesturesTitle
    SettingsSection.STREAM_FORMATTER -> title
    SettingsSection.HOME_FEED -> strings.homeFeedTitle
    SettingsSection.ADDONS_SOURCES -> title
    SettingsSection.METADATA_TMDB -> title
    SettingsSection.SOURCES -> title
    SettingsSection.VISIBILITY -> title
    SettingsSection.FEEDBACK -> title
    SettingsSection.ABOUT -> title
  }

private data class SettingsSearchEntry(
  val title: String,
  val subtitle: String,
  val keywords: String,
  val icon: ImageVector,
  val targetSection: SettingsSection? = null,
  val openCloudStream: Boolean = false,
  val highlightKey: String = "page_header",
  val scrollToItemIndex: Int = 0,
)

private val SETTINGS_SEARCH_INDEX: List<SettingsSearchEntry> by lazy {
  listOf(
    SettingsSearchEntry("Profile", "Account, slots & Vault backup", "account avatar user language vault backup restore onboarding", SolarIcons.Linear.User, SettingsSection.PROFILE),
    SettingsSearchEntry("Appearance", "Theme, accent color & UI scale", "theme dark light amoled accent color gradient ui scale ranking skin", SolarIcons.Linear.Palette, SettingsSection.APPEARANCE),
    SettingsSearchEntry("Navigation & Tabs", "Floating dock, labels & tab order", "navigation nav bar floating dock labels layout tabs reorder", SolarIcons.Linear.Swipe, SettingsSection.NAVIGATION_TABS),
    SettingsSearchEntry("Home & Hero", "Hero style, carousel & poster titles", "home hero spotlight carousel inset card poster titles smart auto categorization", SolarIcons.Linear.Tv, SettingsSection.HOME_HERO),
    SettingsSearchEntry("Catalog Size & Poster Resize", "Poster & landscape width, corner curve", "catalog size poster resize landscape width small medium large slider corner curve card preview production houses platforms", SolarIcons.Linear.Widget, SettingsSection.HOME_HERO, highlightKey = "catalog_size", scrollToItemIndex = 2),
    SettingsSearchEntry("Home Feed", "Catalog ordering, visibility & Eye toggle", "home feed catalogs ordering hidden eye toggle section order reset", SolarIcons.Linear.ViewCarousel, SettingsSection.HOME_FEED),
    SettingsSearchEntry("Player & Controls", "Playback speed, seek step, skip & PiP", "player controls playback speed hold 2x seek step skip intro outro auto skip progress bar mini player pip subtitles audio cache", SolarIcons.Linear.Tuning, SettingsSection.PLAYER),
    SettingsSearchEntry("Subtitles", "Subtitle styling, fonts & timing sync", "subtitle subtitles styling font color background offset sync srt vtt", SolarIcons.Linear.TextSize, SettingsSection.PLAYER),
    SettingsSearchEntry("Gestures", "Swipe channel switch & double-tap", "gestures swipe channel switch double tap play pause", SolarIcons.Linear.Touch, SettingsSection.GESTURES),
    SettingsSearchEntry("Stream Formatter", "Stream layout & source logos", "stream format formatter layout source logos badges quality", SolarIcons.Linear.Layers, SettingsSection.STREAM_FORMATTER),
    SettingsSearchEntry("Addons & Sources", "Stremio addons, CNCVerse & M3U", "addons sources stremio manifest plugins extensions reload", SolarIcons.Linear.Puzzle, SettingsSection.ADDONS_SOURCES),
    SettingsSearchEntry("DNS over HTTPS", "Bypass ISP DNS blocks (Cloudflare, Google, Quad9, Custom)", "dns dns over https doh cloudflare 1.1.1.1 google 8.8.8.8 quad9 adguard isp block", SolarIcons.Linear.Sensors, SettingsSection.ADDONS_SOURCES, highlightKey = "dns_over_https", scrollToItemIndex = 2),
    SettingsSearchEntry("CNCVerse & CloudStream (.cs3)", "Install & manage .cs3 repos/plugins", "cncverse cnc verse cloudstream cs3 repo plugin extension", SolarIcons.Linear.Cloud, openCloudStream = true),
    SettingsSearchEntry("Addon & M3U Sources", "M3U playlists, EPG & IPTV URLs", "m3u playlist iptv epg url import sync", SolarIcons.Linear.Database, SettingsSection.SOURCES),
    SettingsSearchEntry("Channels & Categories", "Manage hidden channels & groups", "channels categories visibility hidden providers unhide", SolarIcons.Linear.Eye, SettingsSection.VISIBILITY),
    SettingsSearchEntry("Metadata (TMDB)", "TMDB, Fanart.tv & OMDb API keys", "metadata tmdb fanart omdb api key posters logos", SolarIcons.Linear.Key, SettingsSection.METADATA_TMDB),
    SettingsSearchEntry("Feedback", "Bug report, feature request & stream issue", "feedback bug report feature request stream source issue email form", SolarIcons.Linear.Share, SettingsSection.FEEDBACK),
    SettingsSearchEntry("About", "App version, updates & diagnostics", "about version build update check logs diagnostics", SolarIcons.Linear.InfoCircle, SettingsSection.ABOUT),
  )
}

private val UiScaleOptions: List<Pair<Float, String>> =
  listOf(
    0.85f to "85% · Compact",
    0.92f to "92% · Small",
    1.00f to "100% · Standard",
    1.08f to "108% · Default",
    1.15f to "115% · Large",
    1.22f to "122% · Extra Large",
  )

private fun formatUiScaleShort(scale: Float): String = "${(scale * 100f).roundToInt()}%"

private fun playerOverlayStyleLabel(style: BarSurfaceStyle): String =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR -> "Strong Blur"
    BarSurfaceStyle.TRANSPARENT_BLUR -> "Glass Blur"
    BarSurfaceStyle.GRADIENT -> "Solid"
    BarSurfaceStyle.AMOLED -> "Pure AMOLED"
  }

@Composable
fun SettingsScreen(
  uiState: MainUiState,
  vodState: VodUiState = VodUiState(),
  bottomContentPadding: PaddingValues,
  onThemeModeChange: (ThemeMode) -> Unit,
  onAccentColorChange: (AccentColorOption) -> Unit,
  onCustomAccentHueChange: (Float?) -> Unit = {},
  onCustomAccentHexChange: (String?) -> Unit = {},
  onSaveCustomAccentColor: (String, String?) -> Unit = { hex, _ -> onCustomAccentHexChange(hex) },
  onDeleteCustomAccentColor: (String) -> Unit = {},
  onUseGradientChange: (Boolean) -> Unit,
  onDockShowLabelsChange: (Boolean) -> Unit,
  onNavBarStyleChange: (NavBarStyle) -> Unit = {},
  onHomeHeroStyleChange: (HomeHeroStyle) -> Unit = {},
  onDockSurfaceStyleChange: (BarSurfaceStyle) -> Unit,
  onPlayerOverlayStyleChange: (BarSurfaceStyle) -> Unit,
  onControlsHideSecondsChange: (Int) -> Unit,
  onSeekStepSecondsChange: (Int) -> Unit,
  onMiniPlayerPipModeChange: (Boolean) -> Unit,
  onLayoutModeChange: (ViewLayoutMode) -> Unit,
  onOfflineCacheToggle: (Boolean) -> Unit,
  onAutoPipToggle: (Boolean) -> Unit,
  onImportUrl: (name: String, url: String) -> Unit,
  onImportRawM3u: (name: String, raw: String) -> Unit,
  onSyncPlaylist: (Long) -> Unit,
  onSyncAll: () -> Unit,
  onTogglePlaylistActive: (Long, Boolean) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onSaveAndRefreshAddon: (url: String, clownEnabled: Boolean, jioEnabled: Boolean, onlySelected: Boolean) -> Unit,
  onSaveAndRefreshEpg: (url: String) -> Unit,
  onToggleChannelVisibility: (Channel) -> Unit,
  onUnhideAllChannels: () -> Unit,
  onToggleCategoryVisibility: (String) -> Unit,
  onUnhideAllCategories: () -> Unit,
  onUnhideProvider: (String) -> Unit = {},
  onUnhideAllProviders: () -> Unit = {},
  onSmartAutoCategorizationChange: (Boolean) -> Unit = {},
  onUiScaleChange: (Float) -> Unit = {},
  onPlayerGesturesChange: (Boolean) -> Unit = {},
  onDoubleTapPlayPauseChange: (Boolean) -> Unit = {},
  onSwipeChannelSwitchChange: (Boolean) -> Unit = {},
  onToggleNavBarTab: (AppTab) -> Unit = {},
  onToggleOrderedNavBarTab: (AppTab) -> Unit = {},
  onMoveNavBarTabUp: (AppTab) -> Unit = {},
  onMoveNavBarTabDown: (AppTab) -> Unit = {},
  onReorderNavBarTabs: (List<AppTab>) -> Unit = {},
  onAddVodAddon: (String) -> Unit = {},
  onToggleVodAddon: (String) -> Unit = {},
  onRemoveVodAddon: (String) -> Unit = {},
  onUpdateVodAddonCustomLogo: (String, String?) -> Unit = { _, _ -> },
  onSetShowStreamSourceLogos: (Boolean) -> Unit = {},
  onToggleHomeFeedRow: (String) -> Unit = {},
  onMoveHomeFeedRowUp: (String) -> Unit = {},
  onMoveHomeFeedRowDown: (String) -> Unit = {},
  onReorderHomeFeedRows: (List<HomeFeedRowPref>) -> Unit = {},
  onCatalogSizeChange: (CatalogSizeOption) -> Unit = {},
  onCatalogSizeFractionChange: (Float) -> Unit = {},
  onCatalogCornerRadiusChange: (Float) -> Unit = {},
  onEntityHomeLayoutChange: (EntityHomeLayoutOption) -> Unit = {},
  onResetHomeFeedRows: () -> Unit = {},
  onRefreshAddonLogos: () -> Unit = {},
  onReloadAllAddons: () -> Unit = {},
  onPreferredStreamQualityChange: (Int) -> Unit = {},
  onAutoResolveStreamsChange: (Boolean) -> Unit = {},
  onAutoFailoverStreamsChange: (Boolean) -> Unit = {},
  onResetSourceHealth: () -> Unit = {},
  onSaveAndVerifyTmdbKey: (String) -> Unit = {},
  onClearTmdbKey: () -> Unit = {},
  onSaveFanartApiKey: (String) -> Unit = {},
  onClearFanartApiKey: () -> Unit = {},
  onSaveOmdbApiKey: (String) -> Unit = {},
  onClearOmdbApiKey: () -> Unit = {},
  onSaveUserProfile: (VistaUserProfile) -> Unit = {},
  onProfileLanguageChange: (String) -> Unit = {},
  onHomeHeroCatalogIdChange: (String) -> Unit = {},
  onWatchedThresholdPercentChange: (Float) -> Unit = {},
  onSwitchProfileSlot: (String) -> Unit = {},
  onCreateProfileSlot: (VistaUserProfile) -> Unit = {},
  onDeleteProfileSlot: (String) -> Unit = {},
  onBuildVaultBackupJson: () -> String = { "" },
  onRestoreVaultJson: suspend (String) -> Result<VistaUserProfile> = {
    Result.failure(IllegalStateException("Vault restore unavailable"))
  },
  onReopenOnboarding: () -> Unit = {},
  onAddCloudStreamRepo: (String) -> Unit = {},
  onRefreshCloudStreamRepos: () -> Unit = {},
  onRefreshSingleCloudStreamRepo: (String) -> Unit = {},
  onRemoveCloudStreamRepo: (String) -> Unit = {},
  onToggleCloudStreamExtensionInstalled: (String) -> Unit = {},
  onToggleCloudStreamExtensionEnabled: (String) -> Unit = {},
  onToggleCloudStreamExtensionShowOnHome: (String) -> Unit = {},
  onToggleCloudStreamCatalogRowOnHome: (String, String) -> Unit = { _, _ -> },
  onOpenCloudStreamCatalog: (CloudStreamExtension) -> Unit = {},
  onSaveGlobalStreamFormat: (StreamFormatConfig) -> Unit = {},
  onSavePerAddonStreamFormat: (String, StreamFormatConfig?) -> Unit = { _, _ -> },
  onSkipButtonsChange: (Boolean) -> Unit = {},
  onAutoSkipIntroChange: (Boolean) -> Unit = {},
  onShowPosterTitlesChange: (Boolean) -> Unit = {},
  onShowHomeCardTypeChange: (Boolean) -> Unit = {},
  onShowHomeCardYearChange: (Boolean) -> Unit = {},
  onShowHomeCardRatingChange: (Boolean) -> Unit = {},
  onHideHomeCardMetadataChange: (Boolean) -> Unit = {},
  onProgressBarStyleChange: (ProgressBarStyle) -> Unit = {},
  onProgressBarColorModeChange: (ProgressBarColorMode) -> Unit = {},
  onProgressBarThicknessPercentChange: (Int) -> Unit = {},
  onProgressBarKnobStyleChange: (ProgressBarKnobStyle) -> Unit = {},
  onProgressBarRightTimeModeChange: (ProgressBarRightTimeMode) -> Unit = {},
  onToggleAllAddonHomeRows: (Boolean) -> Unit = {},
  onToggleAddonSourceGroup: (String, Boolean) -> Unit = { _, _ -> },
  onShowHomeContinueWatchingChange: (Boolean) -> Unit = {},
  onShowHomeLiveNowChange: (Boolean) -> Unit = {},
  onShowHomeActorsChange: (Boolean) -> Unit = {},
  onShowHomePlatformsChange: (Boolean) -> Unit = {},
  onShowHomeProductionHousesChange: (Boolean) -> Unit = {},
  onSetHomeSectionEnabled: (String, Boolean) -> Unit = { _, _ -> },
  onReorderActiveHomeSections: (List<String>) -> Unit = {},
  onMoveActiveHomeSection: (String, Boolean) -> Unit = { _, _ -> },
  onHomeCatalogLayoutChange: (HomeCatalogLayoutOption) -> Unit = {},
  onEpisodeCardStyleChange: (EpisodeCardStyleOption) -> Unit = {},
  onImportRankingSkinJson: (String) -> Result<com.example.data.model.RankingSkin> = {
    Result.failure(IllegalStateException("Ranking skin import unavailable"))
  },
  onSelectRankingSkin: (String?) -> Unit = {},
  onDeleteRankingSkin: (String) -> Unit = {},
  onJumpToHomeCatalog: () -> Unit = {},
  openSourcesToken: Int = 0,
  onClearCacheMessage: (String) -> Unit = {},
  updateStatusText: String? = null,
  isCheckingForUpdate: Boolean = false,
  onCheckForUpdates: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  var currentSection by rememberSaveable { mutableStateOf(SettingsSection.HUB) }
  var settingsSearchQuery by rememberSaveable { mutableStateOf("") }
  var highlightTargetKey by remember { mutableStateOf<String?>(null) }
  var highlightScrollIndex by remember { mutableIntStateOf(0) }
  var highlightToken by remember { mutableIntStateOf(0) }
  val highlightAlpha = remember { Animatable(0f) }
  var showImportDialog by remember { mutableStateOf(false) }
  var showCloudStreamScreen by rememberSaveable { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

  LaunchedEffect(Unit) {
    onRefreshAddonLogos()
  }

  LaunchedEffect(openSourcesToken) {
    if (openSourcesToken > 0) {
      currentSection = SettingsSection.SOURCES
    }
  }

  val hubListState = rememberLazyListState()
  val profileListState = rememberLazyListState()
  val appearanceListState = rememberLazyListState()
  val navigationTabsListState = rememberLazyListState()
  val homeHeroListState = rememberLazyListState()
  val playerListState = rememberLazyListState()
  val gesturesListState = rememberLazyListState()
  val homeFeedListState = rememberLazyListState()
  val addonsSourcesListState = rememberLazyListState()
  val metadataTmdbListState = rememberLazyListState()
  val sourcesListState = rememberLazyListState()
  val visibilityListState = rememberLazyListState()
  val feedbackListState = rememberLazyListState()
  val aboutListState = rememberLazyListState()

  val activeListState =
    when (currentSection) {
      SettingsSection.HUB -> hubListState
      SettingsSection.PROFILE -> profileListState
      SettingsSection.APPEARANCE -> appearanceListState
      SettingsSection.NAVIGATION_TABS -> navigationTabsListState
      SettingsSection.HOME_HERO -> homeHeroListState
      SettingsSection.PLAYER -> playerListState
      SettingsSection.GESTURES -> gesturesListState
      SettingsSection.STREAM_FORMATTER -> hubListState
      SettingsSection.HOME_FEED -> homeFeedListState
      SettingsSection.ADDONS_SOURCES -> addonsSourcesListState
      SettingsSection.METADATA_TMDB -> metadataTmdbListState
      SettingsSection.SOURCES -> sourcesListState
      SettingsSection.VISIBILITY -> visibilityListState
      SettingsSection.FEEDBACK -> feedbackListState
      SettingsSection.ABOUT -> aboutListState
    }

  LaunchedEffect(highlightToken) {
    if (highlightToken <= 0 || highlightTargetKey == null) return@LaunchedEffect
    // Wait briefly for the page transition and LazyColumn layout to settle
    delay(180L)
    runCatching {
      activeListState.animateScrollToItem(highlightScrollIndex.coerceAtLeast(0))
    }
    // Subtle 2-pulse accent fade (~1.3s total) then cleanly back to transparent
    highlightAlpha.snapTo(0f)
    highlightAlpha.animateTo(0.18f, animationSpec = tween(durationMillis = 220))
    highlightAlpha.animateTo(0.04f, animationSpec = tween(durationMillis = 220))
    highlightAlpha.animateTo(0.20f, animationSpec = tween(durationMillis = 220))
    highlightAlpha.animateTo(0f, animationSpec = tween(durationMillis = 520))
    highlightTargetKey = null
  }

  val rawScrollProgress by remember(activeListState) {
    derivedStateOf {
      val idx = activeListState.firstVisibleItemIndex
      val offset = activeListState.firstVisibleItemScrollOffset
      ((idx * 110f + offset) / 280f).coerceIn(0f, 1f)
    }
  }
  val scrollProgress by animateParallaxProgress(rawScrollProgress)

  BackHandler(enabled = currentSection != SettingsSection.HUB) {
    currentSection = currentSection.parentSection()
  }

  val screenBackdropColor = if (colors.isDark) colors.canvas else Color(0xFFF2F2F5)

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(screenBackdropColor),
  ) {
    val parallax = rememberElasticParallaxState(maxHeight)

    if (colors.useGradientBackground) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(400.dp + parallax.stretchDp)
            .graphicsLayer {
              translationY = -scrollProgress * 75f
              alpha = 1f - (scrollProgress * 0.35f)
            }
            .background(
              Brush.verticalGradient(
                0.0f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.14f else 0.12f),
                0.32f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.05f else 0.04f),
                0.70f to Color.Transparent,
                1.0f to Color.Transparent,
              )
            )
      )
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .then(if (currentSection == SettingsSection.STREAM_FORMATTER) Modifier else Modifier.statusBarsPadding())
          .nestedScroll(parallax.nestedScrollConnection),
    ) {
      // Top Header with gentle scroll & pull-down parallax (HUB renders its title + search bar inside LazyColumn so it scrolls away cleanly)
      if (currentSection != SettingsSection.HUB && currentSection != SettingsSection.STREAM_FORMATTER) {
        val headerBlinkAlpha =
          if (highlightTargetKey == "page_header") highlightAlpha.value else 0f
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .graphicsLayer {
                translationY = -scrollProgress * 6f
                scaleX = 1f + parallax.stretchFraction * 0.015f
                scaleY = 1f + parallax.stretchFraction * 0.015f
              }
              .padding(horizontal = 8.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.accentBlue.copy(alpha = headerBlinkAlpha)),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = { currentSection = currentSection.parentSection() },
            modifier = Modifier.testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.ArrowLeft,
              contentDescription = "Back",
              tint = colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
          }
          Text(
            text = currentSection.localizedTitle(strings),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
          )
        }
      }

      AnimatedContent(
        targetState = currentSection,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "settingsSectionTransition",
        modifier = Modifier.weight(1f),
      ) { section ->
        when (section) {
          SettingsSection.HUB -> {
            SettingsHubList(
              uiState = uiState,
              listState = hubListState,
              bottomContentPadding = bottomContentPadding,
              searchQuery = settingsSearchQuery,
              onSearchQueryChange = { settingsSearchQuery = it },
              onClearFocus = { focusManager.clearFocus() },
              onNavigate = { target ->
                focusManager.clearFocus()
                settingsSearchQuery = ""
                currentSection = target
              },
              onNavigateFromSearch = { target, key, scrollIndex ->
                focusManager.clearFocus()
                settingsSearchQuery = ""
                highlightTargetKey = key
                highlightScrollIndex = scrollIndex
                highlightToken += 1
                currentSection = target
              },
              onOpenCloudStream = {
                focusManager.clearFocus()
                settingsSearchQuery = ""
                showCloudStreamScreen = true
              },
            )
          }
          SettingsSection.PROFILE -> {
            ProfileSettingsPage(
              currentProfile = uiState.preferences.userProfile,
              profileSlots = uiState.preferences.profileSlots,
              activeProfileSlotId = uiState.preferences.activeProfileSlotId,
              listState = profileListState,
              bottomContentPadding = bottomContentPadding,
              onSaveProfile = onSaveUserProfile,
              onSelectLanguage = onProfileLanguageChange,
              onSwitchProfileSlot = onSwitchProfileSlot,
              onCreateProfileSlot = onCreateProfileSlot,
              onDeleteProfileSlot = onDeleteProfileSlot,
              onBuildVaultBackupJson = onBuildVaultBackupJson,
              onRestoreVaultJson = onRestoreVaultJson,
              onReopenOnboarding = onReopenOnboarding,
              onShowStatusMessage = onClearCacheMessage,
            )
          }
          SettingsSection.APPEARANCE -> {
            AppearanceSettingsPage(
              uiState = uiState,
              vodState = vodState,
              listState = appearanceListState,
              bottomContentPadding = bottomContentPadding,
              onThemeModeChange = onThemeModeChange,
              onAccentColorChange = onAccentColorChange,
              onCustomAccentHueChange = onCustomAccentHueChange,
              onCustomAccentHexChange = onCustomAccentHexChange,
              onSaveCustomAccentColor = onSaveCustomAccentColor,
              onDeleteCustomAccentColor = onDeleteCustomAccentColor,
              onUseGradientChange = onUseGradientChange,
              onUiScaleChange = onUiScaleChange,
              onProfileLanguageChange = onProfileLanguageChange,
              onHomeCatalogLayoutChange = onHomeCatalogLayoutChange,
              onHomeHeroStyleChange = onHomeHeroStyleChange,
              onEpisodeCardStyleChange = onEpisodeCardStyleChange,
              onImportRankingSkinJson = onImportRankingSkinJson,
              onSelectRankingSkin = onSelectRankingSkin,
              onDeleteRankingSkin = onDeleteRankingSkin,
            )
          }
          SettingsSection.NAVIGATION_TABS -> {
            NavigationTabsSettingsPage(
              uiState = uiState,
              listState = navigationTabsListState,
              bottomContentPadding = bottomContentPadding,
              onNavBarStyleChange = onNavBarStyleChange,
              onDockShowLabelsChange = onDockShowLabelsChange,
              onDockSurfaceStyleChange = onDockSurfaceStyleChange,
              onLayoutModeChange = onLayoutModeChange,
              onToggleOrderedNavBarTab = onToggleOrderedNavBarTab,
              onMoveNavBarTabUp = onMoveNavBarTabUp,
              onMoveNavBarTabDown = onMoveNavBarTabDown,
              onReorderNavBarTabs = onReorderNavBarTabs,
            )
          }
          SettingsSection.HOME_HERO -> {
            HomeHeroSettingsPage(
              uiState = uiState,
              listState = homeHeroListState,
              bottomContentPadding = bottomContentPadding,
              catalogSizeHighlightAlpha =
                if (highlightTargetKey == "catalog_size") highlightAlpha.value else 0f,
              onHomeHeroStyleChange = onHomeHeroStyleChange,
              onHomeHeroCatalogIdChange = onHomeHeroCatalogIdChange,
              onOpenHomeFeed = { currentSection = SettingsSection.HOME_FEED },
              onSmartAutoCategorizationChange = onSmartAutoCategorizationChange,
              onShowPosterTitlesChange = onShowPosterTitlesChange,
              onShowHomeCardTypeChange = onShowHomeCardTypeChange,
              onShowHomeCardYearChange = onShowHomeCardYearChange,
              onShowHomeCardRatingChange = onShowHomeCardRatingChange,
              onHideHomeCardMetadataChange = onHideHomeCardMetadataChange,
              onCatalogSizeChange = onCatalogSizeChange,
              onCatalogSizeFractionChange = onCatalogSizeFractionChange,
              onCatalogCornerRadiusChange = onCatalogCornerRadiusChange,
              onEntityHomeLayoutChange = onEntityHomeLayoutChange,
              onJumpToHomeCatalog = onJumpToHomeCatalog,
              onToggleAllAddonRows = onToggleAllAddonHomeRows,
              onToggleAddonSourceGroup = onToggleAddonSourceGroup,
              onShowContinueWatchingChange = onShowHomeContinueWatchingChange,
              onShowLiveNowChange = onShowHomeLiveNowChange,
              onShowActorsChange = onShowHomeActorsChange,
              onShowPlatformsChange = onShowHomePlatformsChange,
              onShowProductionHousesChange = onShowHomeProductionHousesChange,
              onToggleHomeFeedRow = onToggleHomeFeedRow,
            )
          }
          SettingsSection.PLAYER -> {
            PlayerControlsSettingsPage(
              uiState = uiState,
              listState = playerListState,
              bottomContentPadding = bottomContentPadding,
              onControlsHideSecondsChange = onControlsHideSecondsChange,
              onSeekStepSecondsChange = onSeekStepSecondsChange,
              onWatchedThresholdPercentChange = onWatchedThresholdPercentChange,
              onPlayerOverlayStyleChange = onPlayerOverlayStyleChange,
              onOpenGestures = { currentSection = SettingsSection.GESTURES },
              onMiniPlayerPipModeChange = onMiniPlayerPipModeChange,
              onAutoPipToggle = onAutoPipToggle,
              onOfflineCacheToggle = onOfflineCacheToggle,
              onSkipButtonsChange = onSkipButtonsChange,
              onAutoSkipIntroChange = onAutoSkipIntroChange,
              onProgressBarStyleChange = onProgressBarStyleChange,
              onProgressBarColorModeChange = onProgressBarColorModeChange,
              onProgressBarThicknessPercentChange = onProgressBarThicknessPercentChange,
              onProgressBarKnobStyleChange = onProgressBarKnobStyleChange,
              onProgressBarRightTimeModeChange = onProgressBarRightTimeModeChange,
              onSyncAll = onSyncAll,
              onClearCacheMessage = onClearCacheMessage,
            )
          }
          SettingsSection.GESTURES -> {
            GesturesSettingsPage(
              uiState = uiState,
              listState = gesturesListState,
              bottomContentPadding = bottomContentPadding,
              onPlayerGesturesChange = onPlayerGesturesChange,
              onSwipeChannelSwitchChange = onSwipeChannelSwitchChange,
              onDoubleTapPlayPauseChange = onDoubleTapPlayPauseChange,
            )
          }
          SettingsSection.STREAM_FORMATTER -> {
            StreamFormatterScreen(
              addons = uiState.preferences.vodAddons,
              cloudStreamExtensions = uiState.preferences.cloudStreamExtensions,
              globalFormat = uiState.preferences.globalStreamFormat,
              perAddonFormats = uiState.preferences.perAddonStreamFormats,
              showStreamSourceLogos = uiState.preferences.showStreamSourceLogos,
              bottomContentPadding = bottomContentPadding,
              onSetShowStreamSourceLogos = onSetShowStreamSourceLogos,
              onSaveGlobal = onSaveGlobalStreamFormat,
              onSavePerAddon = onSavePerAddonStreamFormat,
              onBack = { currentSection = SettingsSection.HUB },
            )
          }
          SettingsSection.HOME_FEED -> {
            CatalogSettingsPage(
              rows = HomeFeedCatalogs.mergeWithDefaults(uiState.preferences.homeFeedRows),
              homeSectionOrder = uiState.preferences.homeSectionOrder,
              heroCatalogId = uiState.preferences.homeHeroCatalogId,
              catalogSize = uiState.preferences.catalogSize,
              catalogSizeFraction = uiState.preferences.catalogSizeFraction,
              catalogCornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
              entityHomeLayout = uiState.preferences.entityHomeLayout,
              homeCatalogLayout = uiState.preferences.homeCatalogLayout,
              showContinueWatching = uiState.preferences.showHomeContinueWatching,
              showLiveNow = uiState.preferences.showHomeLiveNow,
              showActors = uiState.preferences.showHomeActors,
              showPlatforms = uiState.preferences.showHomePlatforms,
              showProductionHouses = uiState.preferences.showHomeProductionHouses,
              listState = homeFeedListState,
              bottomContentPadding = bottomContentPadding,
              onHeroCatalogIdChange = onHomeHeroCatalogIdChange,
              onCatalogSizeChange = onCatalogSizeChange,
              onCatalogSizeFractionChange = onCatalogSizeFractionChange,
              onCatalogCornerRadiusChange = onCatalogCornerRadiusChange,
              onEntityHomeLayoutChange = onEntityHomeLayoutChange,
              onJumpToHomeCatalog = onJumpToHomeCatalog,
              onToggleAllAddonRows = onToggleAllAddonHomeRows,
              onToggleAddonSourceGroup = onToggleAddonSourceGroup,
              onShowContinueWatchingChange = onShowHomeContinueWatchingChange,
              onShowLiveNowChange = onShowHomeLiveNowChange,
              onShowActorsChange = onShowHomeActorsChange,
              onShowPlatformsChange = onShowHomePlatformsChange,
              onShowProductionHousesChange = onShowHomeProductionHousesChange,
              onSetSectionEnabled = onSetHomeSectionEnabled,
              onReorderActiveSections = onReorderActiveHomeSections,
              onMoveActiveSection = onMoveActiveHomeSection,
              onToggleRow = onToggleHomeFeedRow,
              onMoveUp = onMoveHomeFeedRowUp,
              onMoveDown = onMoveHomeFeedRowDown,
              onReorderRows = onReorderHomeFeedRows,
              onResetDefault = onResetHomeFeedRows,
            )
          }
          SettingsSection.ADDONS_SOURCES -> {
            AddonsSourcesSettingsPage(
              uiState = uiState,
              listState = addonsSourcesListState,
              bottomContentPadding = bottomContentPadding,
              onAddVodAddon = onAddVodAddon,
              onToggleVodAddon = onToggleVodAddon,
              onRemoveVodAddon = onRemoveVodAddon,
              onUpdateVodAddonCustomLogo = onUpdateVodAddonCustomLogo,
              onReloadAllAddons = onReloadAllAddons,
              onPreferredStreamQualityChange = onPreferredStreamQualityChange,
              onAutoResolveStreamsChange = onAutoResolveStreamsChange,
              onAutoFailoverStreamsChange = onAutoFailoverStreamsChange,
              onResetSourceHealth = onResetSourceHealth,
              onOpenCloudStream = { showCloudStreamScreen = true },
              onOpenSources = { currentSection = SettingsSection.SOURCES },
              onOpenVisibility = { currentSection = SettingsSection.VISIBILITY },
              dnsHighlightAlpha =
                if (highlightTargetKey == "dns_over_https") highlightAlpha.value else 0f,
            )
          }
          SettingsSection.METADATA_TMDB -> {
            MetadataTmdbSettingsPage(
              uiState = uiState,
              listState = metadataTmdbListState,
              bottomContentPadding = bottomContentPadding,
              onSaveAndVerifyTmdbKey = onSaveAndVerifyTmdbKey,
              onClearTmdbKey = onClearTmdbKey,
              onSaveFanartApiKey = onSaveFanartApiKey,
              onClearFanartApiKey = onClearFanartApiKey,
              onSaveOmdbApiKey = onSaveOmdbApiKey,
              onClearOmdbApiKey = onClearOmdbApiKey,
            )
          }
          SettingsSection.SOURCES -> {
            SourcesSettingsPage(
              uiState = uiState,
              listState = sourcesListState,
              bottomContentPadding = bottomContentPadding,
              dateFormat = dateFormat,
              onSaveAndRefreshAddon = onSaveAndRefreshAddon,
              onSaveAndRefreshEpg = onSaveAndRefreshEpg,
              onOpenImportDialog = { showImportDialog = true },
              onTogglePlaylistActive = onTogglePlaylistActive,
              onSyncPlaylist = onSyncPlaylist,
              onDeletePlaylist = onDeletePlaylist,
              onOpenCloudStream = { showCloudStreamScreen = true },
            )
          }
          SettingsSection.VISIBILITY -> {
            VisibilityManagementPage(
              uiState = uiState,
              listState = visibilityListState,
              bottomContentPadding = bottomContentPadding,
              onToggleCategoryVisibility = onToggleCategoryVisibility,
              onUnhideAllCategories = onUnhideAllCategories,
              onUnhideProvider = onUnhideProvider,
              onUnhideAllProviders = onUnhideAllProviders,
              onToggleChannelVisibility = onToggleChannelVisibility,
              onUnhideAllChannels = onUnhideAllChannels,
            )
          }
          SettingsSection.FEEDBACK -> {
            FeedbackSettingsPage(
              listState = feedbackListState,
              bottomContentPadding = bottomContentPadding,
              onShowMessage = onClearCacheMessage,
            )
          }
          SettingsSection.ABOUT -> {
            AboutSettingsPage(
              listState = aboutListState,
              bottomContentPadding = bottomContentPadding,
              onShowMessage = onClearCacheMessage,
              updateStatusText = updateStatusText,
              isCheckingForUpdate = isCheckingForUpdate,
              onCheckForUpdates = onCheckForUpdates,
            )
          }
        }
      }
    }
  }

  if (showImportDialog) {
    ImportM3uDialog(
      onDismiss = { showImportDialog = false },
      onImportUrl = { name, url ->
        showImportDialog = false
        onImportUrl(name, url)
      },
      onImportRaw = { name, raw ->
        showImportDialog = false
        onImportRawM3u(name, raw)
      },
    )
  }

  if (showCloudStreamScreen) {
    CloudStreamScreen(
      repos = uiState.preferences.cloudStreamRepos,
      extensions = uiState.preferences.cloudStreamExtensions,
      isSyncing = uiState.isSyncingCloudStream,
      onAddRepo = onAddCloudStreamRepo,
      onRefreshRepos = onRefreshCloudStreamRepos,
      onRefreshSingleRepo = onRefreshSingleCloudStreamRepo,
      onRemoveRepo = onRemoveCloudStreamRepo,
      onToggleExtensionInstalled = onToggleCloudStreamExtensionInstalled,
      onToggleExtensionEnabled = onToggleCloudStreamExtensionEnabled,
      onToggleExtensionShowOnHome = onToggleCloudStreamExtensionShowOnHome,
      onOpenCatalog = onOpenCloudStreamCatalog,
      bottomContentPadding = bottomContentPadding,
      onClose = { showCloudStreamScreen = false },
    )
  }
}

@Composable
private fun SettingsHubList(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onClearFocus: () -> Unit,
  onNavigate: (SettingsSection) -> Unit,
  onNavigateFromSearch: (SettingsSection, String, Int) -> Unit,
  onOpenCloudStream: () -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val prefs = uiState.preferences
  val activeProfileForHub = prefs.userProfile ?: VistaUserProfile()
  val trimmedQuery = searchQuery.trim()
  val searchResults =
    remember(trimmedQuery) {
      if (trimmedQuery.isEmpty()) emptyList()
      else {
        val q = trimmedQuery.lowercase(Locale.ROOT)
        SETTINGS_SEARCH_INDEX.filter { entry ->
          entry.title.lowercase(Locale.ROOT).contains(q) ||
            entry.subtitle.lowercase(Locale.ROOT).contains(q) ||
            entry.keywords.lowercase(Locale.ROOT).contains(q)
        }
      }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item(key = "settings_hub_header_search") {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 0.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = strings.settingsTitle,
          style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
          color = colors.textPrimary,
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f),
          modifier = Modifier.fillMaxWidth().height(42.dp).testTag("settings_search_bar"),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Search,
              contentDescription = "Search settings",
              tint = colors.textSecondary,
              modifier = Modifier.size(18.dp),
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
              if (searchQuery.isEmpty()) {
                Text(
                  text = "Search settings...",
                  style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                  color = colors.textTertiary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle =
                  MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    color = colors.textPrimary,
                  ),
                cursorBrush = SolidColor(colors.accentBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onClearFocus() }),
                modifier = Modifier.fillMaxWidth().testTag("settings_search_input"),
              )
            }
            if (searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchQueryChange("") },
                modifier = Modifier.size(48.dp).testTag("settings_search_clear"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.CloseCircle,
                  contentDescription = "Clear search",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
    if (trimmedQuery.isNotEmpty()) {
      item {
        SettingsSectionHeader(
          title = if (searchResults.isEmpty()) "No Results" else "Search Results (${searchResults.size})"
        )
        if (searchResults.isEmpty()) {
          SettingsGroupedCard {
            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "No settings matched \"$trimmedQuery\"",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("settings_search_empty"),
              )
            }
          }
        } else {
          SettingsGroupedCard {
            searchResults.forEachIndexed { idx, entry ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      if (entry.openCloudStream) {
                        onOpenCloudStream()
                      } else if (entry.targetSection != null) {
                        onNavigateFromSearch(
                          entry.targetSection,
                          entry.highlightKey,
                          entry.scrollToItemIndex,
                        )
                      }
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("settings_search_result_${idx}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = entry.icon,
                  contentDescription = null,
                  tint = if (colors.isDark) Color.White else colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = entry.title,
                    style =
                      MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                      ),
                    color = if (colors.isDark) Color.White else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
              if (idx < searchResults.lastIndex) {
                SettingsGroupDivider()
              }
            }
          }
        }
      }
      return@LazyColumn
    }
    item {
      SettingsSectionHeader(title = strings.profileTitle)
      SettingsGroupedCard {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onNavigate(SettingsSection.PROFILE) }
              .padding(horizontal = 18.dp, vertical = 16.dp)
              .testTag("settings_row_profile"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          ProfileAvatarWithFrame(
            profile = activeProfileForHub,
            size = 54.dp,
            animateFrames = true,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Hello",
              style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
              ),
              color = colors.textSecondary,
              maxLines = 1,
            )
            Text(
              text = activeProfileForHub.displayName(),
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = SolarIcons.Linear.ChevronRight,
            contentDescription = null,
            tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    item {
      SettingsSectionHeader(title = strings.personaliseSection)
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Palette,
          title = strings.appearanceTitle,
          onClick = { onNavigate(SettingsSection.APPEARANCE) },
          testTag = "settings_row_appearance",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.Swipe,
          title = "Navigation & Tabs",
          onClick = { onNavigate(SettingsSection.NAVIGATION_TABS) },
          testTag = "settings_row_navigation_tabs",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.Tv,
          title = "Home & Hero",
          onClick = { onNavigate(SettingsSection.HOME_HERO) },
          testTag = "settings_row_home_hero",
        )
      }
    }

    item {
      SettingsSectionHeader(title = "Playback & Streams")
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Tuning,
          title = strings.playerControlsTitle,
          onClick = { onNavigate(SettingsSection.PLAYER) },
          testTag = "settings_row_player",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.Layers,
          title = "Stream Formatter",
          onClick = { onNavigate(SettingsSection.STREAM_FORMATTER) },
          testTag = "settings_row_stream_formatter",
        )
      }
    }

    item {
      SettingsSectionHeader(title = "Sources & Metadata")
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Puzzle,
          title = "Addons & Sources",
          onClick = { onNavigate(SettingsSection.ADDONS_SOURCES) },
          testTag = "settings_row_addons_sources",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.Database,
          title = "Metadata (TMDB)",
          onClick = { onNavigate(SettingsSection.METADATA_TMDB) },
          testTag = "settings_row_metadata_tmdb",
        )
      }
    }

    item {
      SettingsSectionHeader(title = "About")
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Share,
          title = "Feedback",
          onClick = { onNavigate(SettingsSection.FEEDBACK) },
          testTag = "settings_row_feedback",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.InfoCircle,
          title = "About",
          valueText = "v${BuildConfig.VERSION_NAME}",
          onClick = { onNavigate(SettingsSection.ABOUT) },
          testTag = "settings_row_about",
        )
      }
    }

    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VistaBrandLockup(
          modifier = Modifier.testTag("settings_footer_logo"),
        )
        Text(
          text = "All rights reserved to Sharad Singh",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textTertiary,
          modifier = Modifier.testTag("settings_footer_copyright"),
        )
      }
    }
  }
}

@Composable
private fun NavigationTabsSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onNavBarStyleChange: (NavBarStyle) -> Unit,
  onDockShowLabelsChange: (Boolean) -> Unit,
  onDockSurfaceStyleChange: (BarSurfaceStyle) -> Unit,
  onLayoutModeChange: (ViewLayoutMode) -> Unit,
  onToggleOrderedNavBarTab: (AppTab) -> Unit,
  onMoveNavBarTabUp: (AppTab) -> Unit,
  onMoveNavBarTabDown: (AppTab) -> Unit,
  onReorderNavBarTabs: (List<AppTab>) -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val prefs = uiState.preferences

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      SettingsSectionHeader(title = "Bottom Bar & Layout")
      SettingsGroupedCard {
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Swipe,
          title = "Navigation bar",
          selectedLabel = prefs.navBarStyle.label,
          options = NavBarStyle.entries.map { it to it.label },
          selectedValue = prefs.navBarStyle,
          onSelect = onNavBarStyleChange,
          testTag = "settings_dropdown_nav_bar_style",
        )
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onDockShowLabelsChange(!prefs.dockShowLabels) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Show Nav Bar Labels",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text =
                if (prefs.dockShowLabels) "Icon and label inside the active pill"
                else "Centered icon inside the full-width active pill",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.dockShowLabels,
            onCheckedChange = onDockShowLabelsChange,
            modifier = Modifier.testTag("toggle_nav_bar_labels"),
          )
        }
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Layers,
          title = strings.dockBackgroundTitle,
          selectedLabel = prefs.dockSurfaceStyle.label,
          options = BarSurfaceStyle.entries.map { it to it.label },
          selectedValue = prefs.dockSurfaceStyle,
          onSelect = onDockSurfaceStyleChange,
          testTag = "dropdown_dock_surface",
        )
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Widget,
          title = "Default Layout",
          selectedLabel = if (prefs.viewLayoutMode == ViewLayoutMode.GRID) "Grid View" else "List View",
          options =
            ViewLayoutMode.entries.map {
              it to if (it == ViewLayoutMode.GRID) "Grid View" else "List View"
            },
          selectedValue = prefs.viewLayoutMode,
          onSelect = onLayoutModeChange,
          testTag = "dropdown_default_layout",
        )
      }
    }

    item {
      val orderedActiveTabs = AppTab.resolveOrderedBarTabs(prefs.navBarActiveTabs)
      val inactiveTabs = AppTab.ALL_CONFIGURABLE_TABS.filter { it !in orderedActiveTabs }
      val atMaxTabs = orderedActiveTabs.size >= 5
      var showTabsInfo by remember { mutableStateOf(false) }

      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.width(3.5.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.accentBlue)
          )
          Text(
            text = "TABS",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
              ),
            color = if (colors.isDark) Color.White else colors.textPrimary,
          )
          IconButton(
            onClick = { showTabsInfo = !showTabsInfo },
            modifier = Modifier.testTag("tabs_info_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.InfoCircle,
              contentDescription = "About bottom bar tabs",
              tint = colors.textSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
        Text(
          text = "${orderedActiveTabs.size} / 5 active",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textSecondary,
          modifier = Modifier.testTag("navbar_slot_count"),
        )
      }

      if (showTabsInfo) {
        Text(
          text = "Tap circles to show or hide tabs (max 5). Hold & drag handles (or tap arrows) to reorder the bottom bar.",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
        )
      }

      val haptic = LocalHapticFeedback.current
      var localOrderedTabs by remember { mutableStateOf(orderedActiveTabs) }
      var draggedTab by remember { mutableStateOf<AppTab?>(null) }
      var dragOffsetY by remember { mutableFloatStateOf(0f) }
      val rowHeights = remember { mutableStateMapOf<AppTab, Int>() }
      val latestLocalTabs = rememberUpdatedState(localOrderedTabs)

      LaunchedEffect(orderedActiveTabs, draggedTab) {
        if (draggedTab == null) {
          localOrderedTabs = orderedActiveTabs
        }
      }

      SettingsGroupedCard {
        localOrderedTabs.forEachIndexed { idx, tab ->
          key(tab) {
            val isDragging = draggedTab == tab
            val canMoveUp = idx > 0
            val canMoveDown = idx < localOrderedTabs.lastIndex
            val canRemove = localOrderedTabs.size > 1
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .zIndex(if (isDragging) 1f else 0f)
                  .onSizeChanged { rowHeights[tab] = it.height }
                  .graphicsLayer {
                    translationY = if (isDragging) dragOffsetY else 0f
                    val scale = if (isDragging) 1.02f else 1f
                    scaleX = scale
                    scaleY = scale
                  }
                  .background(
                    if (isDragging) colors.accentBlue.copy(alpha = 0.14f)
                    else Color.Transparent
                  )
                  .minimumInteractiveComponentSize()
                  .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                  .testTag("tabs_active_row_${tab.name.lowercase()}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clickable(enabled = canRemove) { onToggleOrderedNavBarTab(tab) }
                    .testTag("tabs_check_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(24.dp)
                      .clip(CircleShape)
                      .background(
                        if (colors.isDark) Color.White.copy(alpha = if (canRemove) 1f else 0.55f)
                        else colors.accentBlue.copy(alpha = if (canRemove) 1f else 0.55f)
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.Check,
                    contentDescription = "Disable ${tab.label}",
                    tint = if (colors.isDark) Color(0xFF0A0A0C) else contrastingOnColor(colors.accentBlue),
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              Spacer(Modifier.width(8.dp))
              Text(
                text = strings.tabLabel(tab),
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                color = if (colors.isDark) Color.White else colors.textPrimary,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = { onMoveNavBarTabUp(tab) },
                enabled = canMoveUp,
                modifier = Modifier.testTag("tabs_up_${tab.name.lowercase()}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.ChevronUp,
                  contentDescription = "Move ${tab.label} up",
                  tint =
                    if (colors.isDark) Color.White.copy(alpha = if (canMoveUp) 0.9f else 0.25f)
                    else colors.textPrimary.copy(alpha = if (canMoveUp) 0.85f else 0.25f),
                  modifier = Modifier.size(20.dp),
                )
              }
              IconButton(
                onClick = { onMoveNavBarTabDown(tab) },
                enabled = canMoveDown,
                modifier = Modifier.testTag("tabs_down_${tab.name.lowercase()}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.ChevronDown,
                  contentDescription = "Move ${tab.label} down",
                  tint =
                    if (colors.isDark) Color.White.copy(alpha = if (canMoveDown) 0.9f else 0.25f)
                    else colors.textPrimary.copy(alpha = if (canMoveDown) 0.85f else 0.25f),
                  modifier = Modifier.size(20.dp),
                )
              }
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .pointerInput(tab) {
                      awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        draggedTab = tab
                        dragOffsetY = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val pointerId = down.id
                        try {
                          while (true) {
                            val event = awaitPointerEvent()
                            val change =
                              event.changes.firstOrNull { it.id == pointerId }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                              break
                            }
                            val dy = change.positionChange().y
                            if (dy != 0f) {
                              change.consume()
                              dragOffsetY += dy
                              val currentList = latestLocalTabs.value
                              val currentIndex = currentList.indexOf(tab)
                              if (currentIndex >= 0) {
                                val rowH = (rowHeights[tab] ?: 140).coerceAtLeast(80).toFloat()
                                if (dragOffsetY > rowH * 0.55f && currentIndex < currentList.lastIndex) {
                                  val nextTab = currentList[currentIndex + 1]
                                  val swapH = (rowHeights[nextTab] ?: rowH.roundToInt()).toFloat()
                                  localOrderedTabs =
                                    currentList.toMutableList().apply {
                                      add(currentIndex + 1, removeAt(currentIndex))
                                    }
                                  dragOffsetY -= swapH
                                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (dragOffsetY < -rowH * 0.55f && currentIndex > 0) {
                                  val prevTab = currentList[currentIndex - 1]
                                  val swapH = (rowHeights[prevTab] ?: rowH.roundToInt()).toFloat()
                                  localOrderedTabs =
                                    currentList.toMutableList().apply {
                                      add(currentIndex - 1, removeAt(currentIndex))
                                    }
                                  dragOffsetY += swapH
                                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                              }
                            }
                          }
                        } finally {
                          if (draggedTab == tab) {
                            val finalOrder = latestLocalTabs.value
                            draggedTab = null
                            dragOffsetY = 0f
                            onReorderNavBarTabs(finalOrder)
                          }
                        }
                      }
                    }
                    .testTag("tabs_drag_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Hamburger,
                  contentDescription = "Reorder ${tab.label}",
                  tint =
                    if (isDragging) colors.accentBlue
                    else colors.textSecondary.copy(alpha = 0.78f),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            if (idx < localOrderedTabs.lastIndex || inactiveTabs.isNotEmpty()) {
              SettingsGroupDivider()
            }
          }
        }

        inactiveTabs.forEachIndexed { idx, tab ->
          val canEnable = !atMaxTabs
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(enabled = canEnable) { onToggleOrderedNavBarTab(tab) }
                .padding(start = 16.dp, end = 18.dp, top = 8.dp, bottom = 8.dp)
                .testTag("tabs_inactive_${tab.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier.minimumInteractiveComponentSize(),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier.size(24.dp)
                    .clip(CircleShape)
                    .border(
                      width = 1.6.dp,
                      color = colors.textSecondary.copy(alpha = if (canEnable) 0.65f else 0.30f),
                      shape = CircleShape,
                    ),
              )
            }
            Spacer(Modifier.width(8.dp))
            Text(
              text = strings.tabLabel(tab),
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = colors.textSecondary.copy(alpha = if (canEnable) 0.90f else 0.45f),
              modifier = Modifier.weight(1f),
            )
            if (!canEnable) {
              Text(
                text = "Max 5",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
              )
            }
          }
          if (idx < inactiveTabs.lastIndex) {
            SettingsGroupDivider()
          }
        }
      }
    }
  }
}

@Composable
private fun HomeHeroSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  catalogSizeHighlightAlpha: Float = 0f,
  onHomeHeroStyleChange: (HomeHeroStyle) -> Unit,
  onHomeHeroCatalogIdChange: (String) -> Unit,
  onOpenHomeFeed: () -> Unit,
  onSmartAutoCategorizationChange: (Boolean) -> Unit,
  onShowPosterTitlesChange: (Boolean) -> Unit,
  onShowHomeCardTypeChange: (Boolean) -> Unit,
  onShowHomeCardYearChange: (Boolean) -> Unit,
  onShowHomeCardRatingChange: (Boolean) -> Unit,
  onHideHomeCardMetadataChange: (Boolean) -> Unit,
  onCatalogSizeChange: (CatalogSizeOption) -> Unit,
  onCatalogSizeFractionChange: (Float) -> Unit,
  onCatalogCornerRadiusChange: (Float) -> Unit,
  onEntityHomeLayoutChange: (EntityHomeLayoutOption) -> Unit,
  onJumpToHomeCatalog: () -> Unit,
  onToggleAllAddonRows: (Boolean) -> Unit,
  onToggleAddonSourceGroup: (String, Boolean) -> Unit,
  onShowContinueWatchingChange: (Boolean) -> Unit,
  onShowLiveNowChange: (Boolean) -> Unit,
  onShowActorsChange: (Boolean) -> Unit,
  onShowPlatformsChange: (Boolean) -> Unit,
  onShowProductionHousesChange: (Boolean) -> Unit,
  onToggleHomeFeedRow: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val prefs = uiState.preferences
  val mergedRows = remember(prefs.homeFeedRows) { HomeFeedCatalogs.mergeWithDefaults(prefs.homeFeedRows) }
  val catalogOnlyRows = remember(mergedRows) { mergedRows.filter { it.companyOrPlatform == null } }
  val heroCatalogOptions =
    remember(strings, catalogOnlyRows) {
      listOf(HomeFeedCatalogs.HERO_CATALOG_MIXED to strings.heroCatalogMixed) +
        catalogOnlyRows.map { it.id to strings.localizedCatalogTitle(it.id, it.title) }
    }
  val selectedHeroCatalogLabel =
    heroCatalogOptions.firstOrNull { it.first == prefs.homeHeroCatalogId }?.second
      ?: strings.heroCatalogMixed
  val smartAutoEnabled = prefs.smartAutoCategorization

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      SettingsSectionHeader(title = "Hero Showcase")
      SettingsGroupedCard {
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Tv,
          title = strings.homeHeroModeTitle,
          selectedLabel = prefs.homeHeroStyle.label,
          options = HomeHeroStyle.entries.map { it to it.label },
          selectedValue = prefs.homeHeroStyle,
          onSelect = onHomeHeroStyleChange,
          testTag = "dropdown_home_hero_style",
        )
        SettingsGroupDivider()
        SettingsHeroCatalogSheetRow(
          icon = SolarIcons.Linear.Tv,
          title = strings.heroCatalogTitle,
          selectedLabel = selectedHeroCatalogLabel,
          options = heroCatalogOptions,
          selectedValue = prefs.homeHeroCatalogId,
          onSelect = onHomeHeroCatalogIdChange,
          testTag = "settings_dropdown_hero_catalog",
        )
      }
    }

    item {
      SettingsSectionHeader(title = "Catalogs & Ordering")
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Tv,
          title = strings.homeFeedTitle,
          valueText = "${catalogOnlyRows.count { it.enabled }} / ${catalogOnlyRows.size}",
          onClick = onOpenHomeFeed,
          testTag = "settings_row_home_feed",
        )
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onSmartAutoCategorizationChange(!smartAutoEnabled) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Category,
            contentDescription = "Smart Auto-Categorization",
            tint = if (colors.isDark) Color.White else colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
          Text(
            text = "Smart Auto-Categorization",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
              ),
            color = if (colors.isDark) Color.White else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          com.example.ui.components.VistaToggleSwitch(
            checked = smartAutoEnabled,
            onCheckedChange = onSmartAutoCategorizationChange,
            modifier = Modifier.testTag("toggle_smart_auto_categorization"),
          )
        }
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onShowPosterTitlesChange(!prefs.showPosterTitles) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Widget,
            contentDescription = "Show Titles Under Posters",
            tint = if (colors.isDark) Color.White else colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Show Titles Under Posters",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (prefs.showPosterTitles) "Display title and info below Home posters"
                else "Poster-Only Mode for a clean poster wall",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.showPosterTitles,
            onCheckedChange = onShowPosterTitlesChange,
            modifier = Modifier.testTag("toggle_show_poster_titles"),
          )
        }
        if (prefs.showPosterTitles) {
          SettingsGroupDivider()
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onHideHomeCardMetadataChange(!prefs.hideHomeCardMetadata) }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.EyeClosed,
              contentDescription = "Hide All Metadata Below Title",
              tint = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Hide All Metadata Below Title",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Normal,
                  ),
                color = if (colors.isDark) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (prefs.hideHomeCardMetadata) "Showing only the clean title below cards"
                  else "Master switch to hide Type, Year, and Rating",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            com.example.ui.components.VistaToggleSwitch(
              checked = prefs.hideHomeCardMetadata,
              onCheckedChange = onHideHomeCardMetadataChange,
              modifier = Modifier.testTag("toggle_hide_home_card_metadata"),
            )
          }
          if (!prefs.hideHomeCardMetadata) {
            SettingsGroupDivider()
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { onShowHomeCardTypeChange(!prefs.showHomeCardType) }
                  .padding(horizontal = 18.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.ClapperboardPlay,
                contentDescription = "Show Type",
                tint = if (colors.isDark) Color.White else colors.textPrimary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Show Type",
                  style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Normal),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                  maxLines = 1,
                )
                Text(
                  text = "Movie or Series label",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  maxLines = 1,
                )
              }
              com.example.ui.components.VistaToggleSwitch(
                checked = prefs.showHomeCardType,
                onCheckedChange = onShowHomeCardTypeChange,
                modifier = Modifier.testTag("toggle_show_home_card_type"),
              )
            }
            SettingsGroupDivider()
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { onShowHomeCardYearChange(!prefs.showHomeCardYear) }
                  .padding(horizontal = 18.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Calendar,
                contentDescription = "Show Release Year",
                tint = if (colors.isDark) Color.White else colors.textPrimary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Show Release Year",
                  style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Normal),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                  maxLines = 1,
                )
                Text(
                  text = "Release year under title",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  maxLines = 1,
                )
              }
              com.example.ui.components.VistaToggleSwitch(
                checked = prefs.showHomeCardYear,
                onCheckedChange = onShowHomeCardYearChange,
                modifier = Modifier.testTag("toggle_show_home_card_year"),
              )
            }
            SettingsGroupDivider()
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { onShowHomeCardRatingChange(!prefs.showHomeCardRating) }
                  .padding(horizontal = 18.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Star,
                contentDescription = "Show Rating",
                tint = if (colors.isDark) Color.White else colors.textPrimary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Show Rating",
                  style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Normal),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                  maxLines = 1,
                )
                Text(
                  text = "IMDb / TMDB rating badge",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  maxLines = 1,
                )
              }
              com.example.ui.components.VistaToggleSwitch(
                checked = prefs.showHomeCardRating,
                onCheckedChange = onShowHomeCardRatingChange,
                modifier = Modifier.testTag("toggle_show_home_card_rating"),
              )
            }
          }
        }
      }
    }

    item {
      CatalogSizeCornerCurveSection(
        catalogSizeFraction = prefs.catalogSizeFraction,
        catalogCornerRadiusDp = prefs.catalogCornerRadiusDp,
        entityHomeLayout = prefs.entityHomeLayout,
        highlightAlpha = catalogSizeHighlightAlpha,
        onCatalogSizeChange = onCatalogSizeChange,
        onCatalogSizeFractionChange = onCatalogSizeFractionChange,
        onCatalogCornerRadiusChange = onCatalogCornerRadiusChange,
        onEntityHomeLayoutChange = onEntityHomeLayoutChange,
      )
    }
  }
}

@Composable
private fun AddonsSourcesSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onAddVodAddon: (String) -> Unit,
  onToggleVodAddon: (String) -> Unit,
  onRemoveVodAddon: (String) -> Unit,
  onUpdateVodAddonCustomLogo: (String, String?) -> Unit,
  onReloadAllAddons: () -> Unit,
  onPreferredStreamQualityChange: (Int) -> Unit,
  onAutoResolveStreamsChange: (Boolean) -> Unit,
  onAutoFailoverStreamsChange: (Boolean) -> Unit,
  onResetSourceHealth: () -> Unit,
  onOpenCloudStream: () -> Unit,
  onOpenSources: () -> Unit,
  onOpenVisibility: () -> Unit,
  dnsHighlightAlpha: Float = 0f,
) {
  val colors = NovaTheme.colors
  val prefs = uiState.preferences
  var showAddAddonDialog by remember { mutableStateOf(false) }
  var newAddonUrl by remember { mutableStateOf("") }
  var editingLogoAddon by remember { mutableStateOf<VodAddonConfig?>(null) }
  var customLogoInput by remember { mutableStateOf("") }
  var showDnsDialog by remember { mutableStateOf(false) }
  var dnsDisplayLabel by remember { mutableStateOf(com.example.data.AppDns.displayLabel()) }
  var dnsStatusSummary by remember { mutableStateOf(com.example.data.AppDns.statusSummary()) }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.width(3.5.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.accentBlue)
          )
          Text(
            text = "Stremio Addons",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
              ),
            color = if (colors.isDark) Color.White else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          val isReloading = uiState.isReloadingAddons
          val spinTransition =
            androidx.compose.animation.core.rememberInfiniteTransition(label = "reload_addons_spin")
          val spinAngle by
            spinTransition.animateFloat(
              initialValue = 0f,
              targetValue = 360f,
              animationSpec =
                androidx.compose.animation.core.infiniteRepeatable(
                  animation =
                    androidx.compose.animation.core.tween(
                      durationMillis = 850,
                      easing = androidx.compose.animation.core.LinearEasing,
                    ),
                ),
              label = "reload_addons_angle",
            )
          TextButton(
            onClick = onReloadAllAddons,
            enabled = !isReloading,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.testTag("reload_all_vod_addons_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Refresh,
              contentDescription = "Reload all addons",
              tint = if (isReloading) colors.textSecondary else colors.accentBlue,
              modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = if (isReloading) spinAngle else 0f },
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (isReloading) "Reloading" else "Reload All",
              color = if (isReloading) colors.textSecondary else colors.accentBlue,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
          }
          TextButton(
            onClick = { showAddAddonDialog = true },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.testTag("add_vod_addon_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Add,
              contentDescription = "Add Stremio addon",
              tint = colors.accentBlue,
              modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(
              text = "Add",
              color = colors.accentBlue,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      SettingsGroupedCard {
        val addons = prefs.vodAddons
        val context = LocalContext.current
        val imageLoader = remember(context) { NovaImageLoader.get(context) }
        val addonClient = remember { StremioAddonClient() }
        addons.forEachIndexed { idx, addon ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    editingLogoAddon = addon
                    customLogoInput = addon.customLogoUrl.orEmpty()
                  }
                  .testTag("edit_addon_logo_${idx}"),
              contentAlignment = Alignment.Center,
            ) {
              AddonProviderLogoBadge(
                logoUrl = addon.effectiveLogoUrl(),
                name = addon.name,
                imageLoader = imageLoader,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = addon.name + if (addon.isDefault) " (Default)" else "",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                color = if (colors.isDark) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = addon.manifestUrl.removePrefix("https://").removePrefix("http://"),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (!addon.isDefault) {
              IconButton(
                onClick = {
                  val configureUrl = addonClient.buildConfigureUrl(addon.manifestUrl)
                  runCatching {
                    val intent =
                      Intent(Intent.ACTION_VIEW, Uri.parse(configureUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      }
                    context.startActivity(intent)
                  }
                },
                modifier = Modifier.testTag("configure_addon_${idx}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Settings,
                  contentDescription = "Configure ${addon.name}",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(19.dp),
                )
              }
              IconButton(
                onClick = { onRemoveVodAddon(addon.manifestUrl) },
                modifier = Modifier.testTag("remove_addon_${idx}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Trash,
                  contentDescription = "Remove ${addon.name}",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            com.example.ui.components.VistaToggleSwitch(
              checked = addon.enabled,
              onCheckedChange = { onToggleVodAddon(addon.manifestUrl) },
              modifier = Modifier.testTag("toggle_addon_${idx}"),
            )
          }
          if (idx < addons.lastIndex) {
            SettingsGroupDivider(startIndent = 64.dp)
          }
        }
      }
    }

    item {
      SettingsSectionHeader(title = "Extensions & Live TV")
      SettingsGroupedCard {
        val csRepoLogoUrl =
          remember(prefs.cloudStreamRepos) {
            prefs.cloudStreamRepos.firstNotNullOfOrNull { repo ->
              repo.iconUrl?.takeIf { it.isNotBlank() }
                ?: com.example.data.addon.CloudStreamClient.deriveRepoIconFallback(repo.url)
            }
          }
        SettingsHubRow(
          icon = SolarIcons.Linear.Cloud,
          title = "CloudStream Sources",
          valueText = "${prefs.cloudStreamExtensions.count { it.installed }} installed",
          logoUrl = csRepoLogoUrl,
          onClick = onOpenCloudStream,
          testTag = "settings_row_cloudstream",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.Puzzle,
          title = "Addon & M3U Sources",
          onClick = onOpenSources,
          testTag = "settings_row_sources",
        )
        SettingsGroupDivider()
        SettingsHubRow(
          icon = SolarIcons.Linear.EyeClosed,
          title = "Channels & Categories",
          onClick = onOpenVisibility,
          testTag = "settings_row_visibility",
        )
      }
    }

    item {
      val qualityChoices = remember { listOf(0 to "Auto", 2160 to "2160p", 1080 to "1080p", 720 to "720p", 480 to "480p") }
      SettingsSectionHeader(title = "Stream Pipeline")
      SettingsGroupedCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Preferred Quality",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
            color = if (colors.isDark) Color.White else colors.textPrimary,
          )
          LazyRow(
            modifier = Modifier.iosHorizontalOverscroll(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(qualityChoices, key = { "pref_q_${it.first}" }) { (value, label) ->
              val selected = prefs.preferredStreamQuality == value
              Surface(
                shape = RoundedCornerShape(999.dp),
                color =
                  when {
                    selected -> colors.accentBlue
                    colors.isDark -> Color.White.copy(alpha = 0.08f)
                    else -> Color(0xFFEEEEF2)
                  },
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onPreferredStreamQualityChange(value) }
                    .testTag("stream_pref_quality_$value"),
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                  color = if (selected) contrastingOnColor(colors.accentBlue) else colors.textPrimary,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            }
          }
        }
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = "Auto-resolve best stream",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = "Probe top links in parallel before starting playback",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.autoResolveStreams,
            onCheckedChange = onAutoResolveStreamsChange,
            modifier = Modifier.testTag("toggle_auto_resolve_streams"),
          )
        }
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = "Auto-failover on error or stall",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = "Switch to the next ranked source while keeping your position",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.autoFailoverStreams,
            onCheckedChange = onAutoFailoverStreamsChange,
            modifier = Modifier.testTag("toggle_auto_failover_streams"),
          )
        }
        SettingsGroupDivider()
        val isDnsFallback = dnsStatusSummary.contains("Fallback", ignoreCase = true)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .background(colors.accentBlue.copy(alpha = dnsHighlightAlpha.coerceIn(0f, 1f)))
              .clickable {
                dnsStatusSummary = com.example.data.AppDns.statusSummary()
                dnsDisplayLabel = com.example.data.AppDns.displayLabel()
                showDnsDialog = true
              }
              .padding(horizontal = 14.dp, vertical = 12.dp)
              .testTag("settings_row_doh"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "DNS over HTTPS",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                color = if (colors.isDark) Color.White else colors.textPrimary,
              )
              if (isDnsFallback) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0xFFFF9F0A).copy(alpha = 0.16f),
                ) {
                  Text(
                    text = "Fallback",
                    style =
                      MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFFF9F0A),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Text(
              text = dnsDisplayLabel,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = SolarIcons.Linear.ChevronRight,
            contentDescription = null,
            tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    item {
      var healthRefreshKey by remember { mutableStateOf(0) }
      val healthStatuses = remember(healthRefreshKey) { SourceHealth.allStatuses() }
      SettingsSectionHeader(title = "Source Health")
      SettingsGroupedCard {
        if (healthStatuses.isEmpty()) {
          Text(
            text = "No source telemetry recorded yet. Stream health updates automatically as you browse and watch.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
          )
        } else {
          healthStatuses.forEachIndexed { idx, status ->
            val badgeColor =
              when (status.label) {
                SourceHealthLabel.HEALTHY -> Color(0xFF30D158)
                SourceHealthLabel.SLOW -> Color(0xFFFFD60A)
                SourceHealthLabel.FAILING -> Color(0xFFFF6961)
                SourceHealthLabel.COOLING_DOWN -> Color(0xFFFF9F0A)
              }
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                  text = status.addon,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val latencyText = if (status.avgMs > 0L) "${status.avgMs} ms avg" else "No latency data"
                Text(
                  text = "$latencyText · ${status.plays} ok · ${status.errors + status.playFails} fail",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                )
              }
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.16f),
              ) {
                Text(
                  text = status.label.display,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = badgeColor,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
              }
            }
            SettingsGroupDivider()
          }
        }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable {
                onResetSourceHealth()
                healthRefreshKey += 1
              }
              .padding(horizontal = 14.dp, vertical = 13.dp)
              .testTag("reset_source_health_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "Reset Source Health",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accentBlue,
          )
        }
      }
    }
  }

  if (showDnsDialog) {
    val context = LocalContext.current
    DnsOverHttpsDialog(
      onDismiss = {
        dnsDisplayLabel = com.example.data.AppDns.displayLabel()
        dnsStatusSummary = com.example.data.AppDns.statusSummary()
        showDnsDialog = false
      },
      onApplied = { label ->
        dnsDisplayLabel = com.example.data.AppDns.displayLabel()
        dnsStatusSummary = com.example.data.AppDns.statusSummary()
        showDnsDialog = false
        android.widget.Toast.makeText(
          context,
          "DNS set to $label (no restart needed)",
          android.widget.Toast.LENGTH_SHORT,
        ).show()
      },
    )
  }

  val targetLogoAddon = editingLogoAddon
  if (targetLogoAddon != null) {
    AlertDialog(
      onDismissRequest = { editingLogoAddon = null },
      containerColor = if (colors.isDark) Color(0xFF18181B) else Color.White,
      titleContentColor = colors.textPrimary,
      textContentColor = colors.textPrimary,
      title = { Text("Custom Logo · ${targetLogoAddon.name}", color = colors.textPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Paste an image URL to override this addon's default logo, or revert to the addon's default icon.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
          )
          OutlinedTextField(
            value = customLogoInput,
            onValueChange = { customLogoInput = it },
            label = { Text("Custom Logo URL") },
            placeholder = { Text("https://example.com/logo.png") },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.accentBlue,
                unfocusedLabelColor = colors.textSecondary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("addon_custom_logo_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateVodAddonCustomLogo(
              targetLogoAddon.manifestUrl,
              customLogoInput.trim().takeIf { it.isNotBlank() },
            )
            editingLogoAddon = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = colors.accentBlue,
              contentColor = contrastingOnColor(colors.accentBlue),
            ),
          modifier = Modifier.testTag("save_addon_custom_logo_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(
            onClick = {
              onUpdateVodAddonCustomLogo(targetLogoAddon.manifestUrl, null)
              editingLogoAddon = null
            },
            modifier = Modifier.testTag("reset_addon_custom_logo_button"),
          ) {
            Text("Use Default", color = colors.textSecondary)
          }
          TextButton(onClick = { editingLogoAddon = null }) {
            Text("Cancel", color = colors.textSecondary)
          }
        }
      },
    )
  }

  if (showAddAddonDialog) {
    val dialogContext = LocalContext.current
    val dialogImageLoader = remember(dialogContext) { NovaImageLoader.get(dialogContext) }
    var previewManifest by remember { mutableStateOf<StremioManifest?>(null) }
    var previewLogoUrl by remember { mutableStateOf<String?>(null) }
    var isResolvingPreview by remember { mutableStateOf(false) }
    val previewClient = remember { StremioAddonClient() }
    val isRawCs3RepoUrl = remember(newAddonUrl) { previewClient.isCloudStreamRepoUrl(newAddonUrl) }

    LaunchedEffect(newAddonUrl) {
      val trimmed = newAddonUrl.trim()
      previewManifest = null
      previewLogoUrl = null
      if (previewClient.isCloudStreamRepoUrl(trimmed)) {
        isResolvingPreview = false
        return@LaunchedEffect
      }
      val schemeReady = previewClient.normalizeAddonScheme(trimmed)
      if (!schemeReady.startsWith("http://", true) && !schemeReady.startsWith("https://", true)) {
        isResolvingPreview = false
        return@LaunchedEffect
      }
      delay(420L)
      isResolvingPreview = true
      val normalized = previewClient.normalizeManifestUrl(schemeReady)
      val result = previewClient.fetchManifest(normalized)
      val manifest = result.getOrNull()
      previewManifest = manifest
      previewLogoUrl =
        if (manifest != null) previewClient.resolveManifestLogoUrl(manifest, normalized)
        else null
      isResolvingPreview = false
    }

    AlertDialog(
      onDismissRequest = { showAddAddonDialog = false },
      containerColor = if (colors.isDark) Color(0xFF18181B) else Color.White,
      titleContentColor = colors.textPrimary,
      textContentColor = colors.textPrimary,
      title = { Text("Add Stremio Addon", color = colors.textPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "Paste a Stremio addon manifest or local HTTP CNCVerse Bridge URL (e.g. http://127.0.0.1:PORT/manifest.json or http://192.168.x.x:PORT/manifest.json).",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
          )
          OutlinedTextField(
            value = newAddonUrl,
            onValueChange = { newAddonUrl = it },
            label = { Text("Manifest or Bridge URL") },
            placeholder = { Text("http://127.0.0.1:7000/manifest.json") },
            isError = isRawCs3RepoUrl,
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.accentBlue,
                unfocusedLabelColor = colors.textSecondary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                errorBorderColor = Color(0xFFFF453A),
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("vod_addon_url_input"),
          )
          if (isRawCs3RepoUrl) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFFFF9F0A).copy(alpha = 0.14f),
              border = BorderStroke(0.85.dp, Color(0xFFFF9F0A).copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().testTag("vod_addon_cs3_warning"),
            ) {
              Text(
                text = "This looks like a raw CloudStream (.cs3) repo JSON URL. Load it through CNCVerse Bridge (or Settings → CNCVerse & CloudStream (.cs3)) instead of adding it as a Stremio manifest.",
                style = MaterialTheme.typography.bodySmall,
                color = if (colors.isDark) Color(0xFFFFD60A) else Color(0xFFB45309),
                modifier = Modifier.padding(11.dp),
              )
            }
          }
          if (isResolvingPreview || previewManifest != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (colors.isDark) Color(0xFF222228) else Color(0xFFF3F4F6),
              modifier = Modifier.fillMaxWidth().testTag("vod_addon_preview_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (isResolvingPreview) {
                  CircularProgressIndicator(
                    color = colors.accentBlue,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = "Loading provider manifest…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                } else if (previewManifest != null) {
                  AddonProviderLogoBadge(
                    logoUrl = previewLogoUrl,
                    name = previewManifest!!.name,
                    imageLoader = dialogImageLoader,
                  )
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = previewManifest!!.name.ifBlank { previewManifest!!.id },
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = colors.textPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "v${previewManifest!!.version.ifBlank { "1.0" }} · ${previewManifest!!.catalogs.size} catalogs",
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = newAddonUrl.trim().isNotBlank() && !isRawCs3RepoUrl,
          onClick = {
            val url = newAddonUrl.trim()
            if (url.isNotBlank() && !isRawCs3RepoUrl) {
              onAddVodAddon(url)
              newAddonUrl = ""
              showAddAddonDialog = false
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = colors.accentBlue,
              contentColor = contrastingOnColor(colors.accentBlue),
            ),
          modifier = Modifier.testTag("confirm_add_vod_addon_button"),
        ) {
          Text("Add")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddAddonDialog = false }) {
          Text("Cancel", color = colors.textSecondary)
        }
      },
    )
  }
}

@Composable
private fun MetadataTmdbSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onSaveAndVerifyTmdbKey: (String) -> Unit,
  onClearTmdbKey: () -> Unit,
  onSaveFanartApiKey: (String) -> Unit = {},
  onClearFanartApiKey: () -> Unit = {},
  onSaveOmdbApiKey: (String) -> Unit = {},
  onClearOmdbApiKey: () -> Unit = {},
) {
  val colors = NovaTheme.colors
  val prefs = uiState.preferences
  var tmdbKeyInput by rememberSaveable { mutableStateOf(prefs.tmdbApiKey) }
  var revealTmdbKey by rememberSaveable { mutableStateOf(false) }
  var fanartKeyInput by rememberSaveable { mutableStateOf(prefs.fanartApiKey) }
  var revealFanartKey by rememberSaveable { mutableStateOf(false) }
  var omdbKeyInput by rememberSaveable { mutableStateOf(prefs.omdbApiKey) }
  var revealOmdbKey by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(prefs.tmdbApiKey) {
    if (prefs.tmdbApiKey.isNotBlank() && tmdbKeyInput.isBlank()) {
      tmdbKeyInput = prefs.tmdbApiKey
    }
  }
  LaunchedEffect(prefs.fanartApiKey) {
    if (prefs.fanartApiKey.isNotBlank() && fanartKeyInput.isBlank()) {
      fanartKeyInput = prefs.fanartApiKey
    }
  }
  LaunchedEffect(prefs.omdbApiKey) {
    if (prefs.omdbApiKey.isNotBlank() && omdbKeyInput.isBlank()) {
      omdbKeyInput = prefs.omdbApiKey
    }
  }

  val status = uiState.tmdbConnectionStatus

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    item {
      SettingsSectionHeader(title = "TMDB Integration")
      SettingsGroupedCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Database,
              contentDescription = "TMDB Metadata",
              tint = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
            Text(
              text = "TMDB API Key (v3)",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Medium,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.weight(1f),
            )
            when (status) {
              TmdbConnectionStatus.CONNECTED -> {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0xFF22C55E).copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f)),
                  modifier = Modifier.testTag("tmdb_status_badge"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF22C55E)))
                    Text(
                      text = "Connected",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = Color(0xFF22C55E),
                    )
                  }
                }
              }
              TmdbConnectionStatus.INVALID -> {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0xFFEF4444).copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                  modifier = Modifier.testTag("tmdb_status_badge"),
                ) {
                  Text(
                    text = "Invalid key",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFEF4444),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
              TmdbConnectionStatus.VERIFYING -> {
                CircularProgressIndicator(
                  color = colors.accentBlue,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp).testTag("tmdb_status_badge"),
                )
              }
              TmdbConnectionStatus.NONE -> Unit
            }
          }

          OutlinedTextField(
            value = tmdbKeyInput,
            onValueChange = { tmdbKeyInput = it },
            placeholder = { Text("Enter TMDB v3 API key") },
            singleLine = true,
            leadingIcon = {
              Icon(
                imageVector = SolarIcons.Linear.Key,
                contentDescription = "TMDB API Key",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
              )
            },
            trailingIcon = {
              IconButton(
                onClick = { revealTmdbKey = !revealTmdbKey },
                modifier = Modifier.testTag("tmdb_key_visibility_toggle"),
              ) {
                Icon(
                  imageVector = if (revealTmdbKey) SolarIcons.Linear.EyeClosed else SolarIcons.Linear.Eye,
                  contentDescription = if (revealTmdbKey) "Hide TMDB key" else "Show TMDB key",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation = if (revealTmdbKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSaveAndVerifyTmdbKey(tmdbKeyInput) }),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.42f) else colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                focusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                unfocusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("tmdb_api_key_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onSaveAndVerifyTmdbKey(tmdbKeyInput) },
              enabled = status != TmdbConnectionStatus.VERIFYING,
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = if (colors.isDark) Color.White else Color(0xFF18181B),
                  contentColor = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
                ),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tmdb_save_verify_button"),
            ) {
              Text(
                text = if (status == TmdbConnectionStatus.VERIFYING) "Verifying…" else "Save & Verify",
                fontWeight = FontWeight.SemiBold,
              )
            }
            OutlinedButton(
              onClick = {
                tmdbKeyInput = ""
                onClearTmdbKey()
              },
              shape = RoundedCornerShape(14.dp),
              border =
                BorderStroke(
                  1.dp,
                  if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                ),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF4F4F5),
                  contentColor = if (colors.isDark) Color.White else colors.textPrimary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("tmdb_clear_button"),
            ) {
              Text("Clear", fontWeight = FontWeight.Medium)
            }
          }

          Text(
            text = "Optional. Free key from themoviedb.org for higher-res posters, textless backdrops, and title logos.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textTertiary,
            lineHeight = 17.sp,
          )
        }
      }
    }

    // Fanart.tv optional key card
    item {
      SettingsSectionHeader(title = "Fanart.tv (Optional)")
      SettingsGroupedCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Key,
              contentDescription = "Fanart.tv API Key",
              tint = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
            Text(
              text = "Fanart.tv API Key",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
              color = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.weight(1f),
            )
            if (prefs.fanartApiKey.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF22C55E).copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f)),
              ) {
                Text(
                  text = "Saved",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = Color(0xFF22C55E),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }
          OutlinedTextField(
            value = fanartKeyInput,
            onValueChange = { fanartKeyInput = it },
            placeholder = { Text("Enter Fanart.tv API key") },
            singleLine = true,
            trailingIcon = {
              IconButton(onClick = { revealFanartKey = !revealFanartKey }) {
                Icon(
                  imageVector = if (revealFanartKey) SolarIcons.Linear.EyeClosed else SolarIcons.Linear.Eye,
                  contentDescription = if (revealFanartKey) "Hide Fanart.tv key" else "Show Fanart.tv key",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation = if (revealFanartKey) VisualTransformation.None else PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.42f) else colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                focusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                unfocusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("fanart_api_key_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onSaveFanartApiKey(fanartKeyInput) },
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = if (colors.isDark) Color.White else Color(0xFF18181B),
                  contentColor = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
                ),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("fanart_save_button"),
            ) {
              Text("Save", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = {
                fanartKeyInput = ""
                onClearFanartApiKey()
              },
              shape = RoundedCornerShape(14.dp),
              border =
                BorderStroke(
                  1.dp,
                  if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                ),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF4F4F5),
                  contentColor = if (colors.isDark) Color.White else colors.textPrimary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("fanart_clear_button"),
            ) {
              Text("Clear", fontWeight = FontWeight.Medium)
            }
          }
          Text(
            text = "Optional. Crisp transparent HD ClearLogos and 16:9 landscape thumbs fallback.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textTertiary,
            lineHeight = 17.sp,
          )
        }
      }
    }

    // OMDb optional key card
    item {
      SettingsSectionHeader(title = "OMDb Ratings (Optional)")
      SettingsGroupedCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Key,
              contentDescription = "OMDb API Key",
              tint = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
            Text(
              text = "OMDb API Key",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
              color = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.weight(1f),
            )
            if (prefs.omdbApiKey.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF22C55E).copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f)),
              ) {
                Text(
                  text = "Saved",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = Color(0xFF22C55E),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }
          OutlinedTextField(
            value = omdbKeyInput,
            onValueChange = { omdbKeyInput = it },
            placeholder = { Text("Enter OMDb API key") },
            singleLine = true,
            trailingIcon = {
              IconButton(onClick = { revealOmdbKey = !revealOmdbKey }) {
                Icon(
                  imageVector = if (revealOmdbKey) SolarIcons.Linear.EyeClosed else SolarIcons.Linear.Eye,
                  contentDescription = if (revealOmdbKey) "Hide OMDb key" else "Show OMDb key",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            },
            visualTransformation = if (revealOmdbKey) VisualTransformation.None else PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.42f) else colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                focusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                unfocusedContainerColor = if (colors.isDark) Color(0xFF111114) else Color(0xFFF9FAFB),
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("omdb_api_key_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onSaveOmdbApiKey(omdbKeyInput) },
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = if (colors.isDark) Color.White else Color(0xFF18181B),
                  contentColor = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
                ),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("omdb_save_button"),
            ) {
              Text("Save", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = {
                omdbKeyInput = ""
                onClearOmdbApiKey()
              },
              shape = RoundedCornerShape(14.dp),
              border =
                BorderStroke(
                  1.dp,
                  if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                ),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF4F4F5),
                  contentColor = if (colors.isDark) Color.White else colors.textPrimary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("omdb_clear_button"),
            ) {
              Text("Clear", fontWeight = FontWeight.Medium)
            }
          }
          Text(
            text = "Optional. Fallback IMDb and Rotten Tomatoes ratings. TVMaze, AniList, and Kitsu work automatically with no API key required.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textTertiary,
            lineHeight = 17.sp,
          )
        }
      }
    }
  }
}

@Composable
internal fun SettingsSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  highlightAlpha: Float = 0f,
) {
  val colors = NovaTheme.colors
  val safeHighlight = highlightAlpha.coerceIn(0f, 1f)
  Row(
    modifier =
      modifier.fillMaxWidth()
        .padding(bottom = 6.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(colors.accentBlue.copy(alpha = safeHighlight))
        .padding(horizontal = 6.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.width(3.5.dp)
          .height(16.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(colors.accentBlue)
    )
    Text(
      text = title,
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontSize = 17.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = (-0.2).sp,
        ),
      color = if (colors.isDark) Color.White else colors.textPrimary,
    )
  }
}

@Composable
internal fun settingsGroupedCardColor(colors: com.example.ui.theme.NovaExtendedColors): Color =
  when {
    colors.isDark && !colors.useGradientBackground -> Color(0xFF121215)
    colors.isDark -> Color(0xFF18181B)
    else -> Color.White
  }

@Composable
internal fun SettingsGroupedCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = settingsGroupedCardColor(colors),
    shadowElevation = 0.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth(), content = content)
  }
}

@Composable
internal fun SettingsGroupDivider(startIndent: Dp = 58.dp) {
  val colors = NovaTheme.colors
  HorizontalDivider(
    modifier = Modifier.padding(start = startIndent, end = 18.dp),
    thickness = 1.dp,
    color = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f),
  )
}

@Composable
private fun SettingsHubRow(
  icon: ImageVector,
  title: String,
  onClick: () -> Unit,
  testTag: String,
  valueText: String? = null,
  logoUrl: String? = null,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  var logoFailed by remember(logoUrl) { mutableStateOf(false) }
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  val mutedColor = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 17.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (!logoUrl.isNullOrBlank() && !logoFailed) {
      AsyncImage(
        model = logoUrl,
        imageLoader = imageLoader,
        contentDescription = "$title logo",
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        onError = { logoFailed = true },
        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)),
      )
    } else {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fgColor,
        modifier = Modifier.size(21.dp),
      )
    }
    Text(
      text = title,
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontSize = 16.sp,
          fontWeight = FontWeight.Normal,
        ),
      color = fgColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (!valueText.isNullOrBlank()) {
      Text(
        text = valueText,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
          ),
        color = mutedColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = SolarIcons.Linear.ChevronRight,
      contentDescription = null,
      tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
internal fun <T> SettingsDropdownRow(
  title: String,
  selectedLabel: String,
  options: List<Pair<T, String>>,
  selectedValue: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  testTag: String? = null,
) {
  val colors = NovaTheme.colors
  var expanded by remember { mutableStateOf(false) }
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  val mutedColor = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary
  val menuBg = if (colors.isDark) Color(0xFF1C1C20) else Color.White

  Box(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clickable { expanded = true }
          .padding(horizontal = 18.dp, vertical = 17.dp)
          .let { if (testTag != null) it.testTag(testTag) else it },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = fgColor,
          modifier = Modifier.size(21.dp),
        )
      }
      Text(
        text = title,
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
          ),
        color = fgColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = selectedLabel,
          style =
            MaterialTheme.typography.bodyMedium.copy(
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Normal,
            ),
          color = mutedColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Icon(
          imageVector = SolarIcons.Linear.ChevronDown,
          contentDescription = "Choose $title",
          tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
          modifier = Modifier.size(19.dp),
        )
      }
    }

    if (expanded) {
      val dialogTag = testTag?.let { "${it}_dialog" } ?: "settings_dropdown_dialog"
      val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
      CompactBlurredDialog(
        onDismiss = { expanded = false },
        testTag = dialogTag,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = { expanded = false },
            modifier = Modifier.testTag("${dialogTag}_close"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Close $title",
              tint = mutedColor,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        options.forEachIndexed { idx, (value, label) ->
          val isSelected = value == selectedValue
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  expanded = false
                  onSelect(value)
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("${dialogTag}_option_$idx"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = label,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                ),
              color = if (isSelected) colors.accentBlue else fgColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (isSelected) {
              Icon(
                imageVector = SolarIcons.Linear.Check,
                contentDescription = "Selected",
                tint = colors.accentBlue,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          if (idx < options.lastIndex) {
            HorizontalDivider(
              color = dividerColor,
              thickness = 0.6.dp,
              modifier = Modifier.padding(horizontal = 14.dp),
            )
          }
        }
      }
    }
  }
}

/**
 * Bottom-sheet picker for Hero Catalog with full bottom safe-area padding so the
 * final item (e.g. "Horror movies") sits cleanly above Android's navigation bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsHeroCatalogSheetRow(
  title: String,
  selectedLabel: String,
  options: List<Pair<String, String>>,
  selectedValue: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  testTag: String? = null,
) {
  val colors = NovaTheme.colors
  var showSheet by remember { mutableStateOf(false) }
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  val mutedColor = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary
  val sheetBg = if (colors.isDark) Color(0xFF141418) else Color.White
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  Row(
    modifier =
      modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable { showSheet = true }
        .padding(horizontal = 18.dp, vertical = 17.dp)
        .let { if (testTag != null) it.testTag(testTag) else it },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fgColor,
        modifier = Modifier.size(21.dp),
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Normal),
      color = fgColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = selectedLabel,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
        color = mutedColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = SolarIcons.Linear.ChevronDown,
        contentDescription = "Choose $title",
        tint = mutedColor,
        modifier = Modifier.size(19.dp),
      )
    }
  }

  if (showSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      sheetState = sheetState,
      containerColor = sheetBg,
      contentColor = fgColor,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      modifier = Modifier.testTag("hero_catalog_bottom_sheet"),
    ) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
          )
          IconButton(onClick = { showSheet = false }) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Close $title",
              tint = mutedColor,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).iosVerticalOverscroll(),
          contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
        ) {
          items(options, key = { it.first }) { (value, label) ->
            val isSelected = value == selectedValue
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable {
                    showSheet = false
                    onSelect(value)
                  }
                  .padding(horizontal = 20.dp, vertical = 14.dp)
                  .testTag("hero_catalog_option_$value"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = label,
                style =
                  MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                  ),
                color = if (isSelected) colors.accentBlue else fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              if (isSelected) {
                Icon(
                  imageVector = SolarIcons.Linear.Check,
                  contentDescription = "Selected",
                  tint = colors.accentBlue,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            HorizontalDivider(
              color = dividerColor,
              thickness = 0.6.dp,
              modifier = Modifier.padding(horizontal = 20.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GesturesSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onPlayerGesturesChange: (Boolean) -> Unit,
  onSwipeChannelSwitchChange: (Boolean) -> Unit,
  onDoubleTapPlayPauseChange: (Boolean) -> Unit,
) {
  val prefs = uiState.preferences
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      SettingsSectionHeader(title = "Video Player Gestures")
      SettingsGroupedCard {
        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
          SettingsSwitchRow(
            icon = SolarIcons.Linear.Touch,
            iconTint = Color.White,
            title = "Brightness & Volume Slide",
            subtitle = "Swipe up or down on left or right side",
            checked = prefs.playerGesturesEnabled,
            onCheckedChange = onPlayerGesturesChange,
            testTag = "switch_player_gestures",
          )
        }
        SettingsGroupDivider()
        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
          SettingsSwitchRow(
            icon = SolarIcons.Linear.Swipe,
            iconTint = Color.White,
            title = "Swipe to Switch Channel",
            subtitle = "Swipe left or right across the player",
            checked = prefs.swipeChannelSwitchEnabled,
            onCheckedChange = onSwipeChannelSwitchChange,
            testTag = "switch_swipe_channel",
          )
        }
        SettingsGroupDivider()
        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
          SettingsSwitchRow(
            icon = SolarIcons.Linear.Touch,
            iconTint = Color.White,
            title = "Double-Tap Play / Pause",
            subtitle = "Double-tap video area to pause or resume",
            checked = prefs.doubleTapPlayPauseEnabled,
            onCheckedChange = onDoubleTapPlayPauseChange,
            testTag = "switch_double_tap_play",
          )
        }
      }
    }
  }
}

@Composable
private fun AddonProviderLogoBadge(
  logoUrl: String?,
  name: String,
  imageLoader: coil.ImageLoader,
) {
  val colors = NovaTheme.colors
  var loadFailed by remember(logoUrl) { mutableStateOf(false) }
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = if (colors.isDark) Color(0xFF24242A) else Color(0xFFEEEEF2),
    modifier = Modifier.size(34.dp),
  ) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      if (!logoUrl.isNullOrBlank() && !loadFailed) {
        AsyncImage(
          model = logoUrl,
          imageLoader = imageLoader,
          contentDescription = "$name logo",
          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
          onError = { loadFailed = true },
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
        )
      } else {
        Icon(
          imageVector = SolarIcons.Linear.Puzzle,
          contentDescription = name,
          tint = colors.accentBlue,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
private fun AppearanceSettingsPage(
  uiState: MainUiState,
  vodState: VodUiState = VodUiState(),
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onThemeModeChange: (ThemeMode) -> Unit,
  onAccentColorChange: (AccentColorOption) -> Unit,
  onCustomAccentHueChange: (Float?) -> Unit,
  onCustomAccentHexChange: (String?) -> Unit,
  onSaveCustomAccentColor: (String, String?) -> Unit,
  onDeleteCustomAccentColor: (String) -> Unit,
  onUseGradientChange: (Boolean) -> Unit,
  onUiScaleChange: (Float) -> Unit,
  onProfileLanguageChange: (String) -> Unit,
  onHomeCatalogLayoutChange: (HomeCatalogLayoutOption) -> Unit = {},
  onHomeHeroStyleChange: (HomeHeroStyle) -> Unit = {},
  onEpisodeCardStyleChange: (EpisodeCardStyleOption) -> Unit = {},
  onImportRankingSkinJson: (String) -> Result<com.example.data.model.RankingSkin> = {
    Result.failure(IllegalStateException("Ranking skin import unavailable"))
  },
  onSelectRankingSkin: (String?) -> Unit = {},
  onDeleteRankingSkin: (String) -> Unit = {},
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val prefs = uiState.preferences
  val selectedScaleOption =
    UiScaleOptions.minByOrNull { kotlin.math.abs(it.first - prefs.uiScale) }?.first ?: 1.08f
  val activeProfile = prefs.userProfile ?: VistaUserProfile()
  val languageOptions =
    remember {
      ProfileCatalogs.languages.map { it.code to "${it.nativeName} · ${it.englishName}" }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(26.dp),
  ) {
    item {
      SettingsSectionHeader(title = "Theme & Display")
      SettingsGroupedCard {
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Moon,
          title = "Theme Mode",
          selectedLabel = prefs.themeMode.label,
          options = ThemeMode.entries.map { it to it.label },
          selectedValue = prefs.themeMode,
          onSelect = onThemeModeChange,
          testTag = "dropdown_theme_mode",
        )
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Palette,
          title = "Background Surface",
          selectedLabel =
            if (prefs.useGradientBackground) "Smooth Gradient"
            else if (colors.isDark) "Pure AMOLED" else "Solid Clean",
          options =
            listOf(
              true to "Smooth Gradient",
              false to if (colors.isDark) "Pure AMOLED" else "Solid Clean",
            ),
          selectedValue = prefs.useGradientBackground,
          onSelect = onUseGradientChange,
          testTag = "dropdown_bg_style",
        )
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.TextSize,
          title = strings.uiScaleTitle,
          selectedLabel = formatUiScaleShort(selectedScaleOption),
          options = UiScaleOptions,
          selectedValue = selectedScaleOption,
          onSelect = onUiScaleChange,
          testTag = "dropdown_ui_scale",
        )
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.TextSize,
          title = strings.languageSetting,
          selectedLabel = activeProfile.languageOption().nativeName,
          options = languageOptions,
          selectedValue = activeProfile.languageOption().code,
          onSelect = onProfileLanguageChange,
          testTag = "settings_dropdown_language",
        )
      }
    }

    item {
      ThemeHuePickerCard(
        selectedPreset = prefs.accentColor,
        customHue = prefs.customAccentHue,
        customHex = prefs.customAccentHex,
        savedCustomColors = prefs.savedCustomColors,
        isDark = colors.isDark,
        onSelectPreset = onAccentColorChange,
        onCustomHexChange = onCustomAccentHexChange,
        onSaveCustomColor = onSaveCustomAccentColor,
        onDeleteCustomColor = onDeleteCustomAccentColor,
      )
    }

    item {
      UiLayoutStudioPickers(
        vodState = vodState,
        selectedCatalogLayout = prefs.homeCatalogLayout,
        selectedHeroStyle = prefs.homeHeroStyle,
        selectedEpisodeStyle = prefs.episodeCardStyle,
        onSelectCatalogLayout = onHomeCatalogLayoutChange,
        onSelectHeroStyle = onHomeHeroStyleChange,
        onSelectEpisodeStyle = onEpisodeCardStyleChange,
      )
    }

    item {
      RankingStyleSettingsSection(
        customSkins = prefs.customRankingSkins,
        activeSkinId = prefs.activeRankingSkinId,
        onImportSkinJson = onImportRankingSkinJson,
        onSelectSkin = onSelectRankingSkin,
        onDeleteSkin = onDeleteRankingSkin,
      )
    }
  }
}

@Composable
private fun UiLayoutStudioPickers(
  vodState: VodUiState,
  selectedCatalogLayout: HomeCatalogLayoutOption,
  selectedHeroStyle: HomeHeroStyle,
  selectedEpisodeStyle: EpisodeCardStyleOption,
  onSelectCatalogLayout: (HomeCatalogLayoutOption) -> Unit,
  onSelectHeroStyle: (HomeHeroStyle) -> Unit,
  onSelectEpisodeStyle: (EpisodeCardStyleOption) -> Unit,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val sampleItems: List<VodCatalogItem> =
    remember(vodState.trendingMovies, vodState.trendingSeries, vodState.homeFeedCatalogs) {
      (vodState.trendingMovies + vodState.trendingSeries + vodState.homeFeedCatalogs.values.flatten())
        .distinctBy { "${it.type}_${it.id}" }
    }
  val posterUrls =
    remember(sampleItems) {
      sampleItems
        .mapNotNull { it.poster?.takeIf { p -> p.isNotBlank() } ?: it.background?.takeIf { b -> b.isNotBlank() } }
        .distinct()
        .take(3)
    }
  val backdropUrls =
    remember(sampleItems) {
      sampleItems
        .mapNotNull { it.background?.takeIf { b -> b.isNotBlank() } ?: it.poster?.takeIf { p -> p.isNotBlank() } }
        .distinct()
        .take(3)
    }
  val heroPrimaryUrl = backdropUrls.firstOrNull() ?: posterUrls.firstOrNull()
  val heroSecondaryUrl = backdropUrls.getOrNull(1) ?: posterUrls.getOrNull(1) ?: heroPrimaryUrl
  val heroTitle =
    remember(sampleItems) {
      sampleItems.firstOrNull { !it.name.isBlank() }?.name ?: "Featured"
    }

  Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
    SettingsSectionHeader(title = "UI Layout Studio")

    // 1. Home Catalog (2-column visual picker)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "Home Catalog",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        StudioPreviewCard(
          label = "Poster Row",
          selected = selectedCatalogLayout == HomeCatalogLayoutOption.POSTER_ROW,
          onClick = { onSelectCatalogLayout(HomeCatalogLayoutOption.POSTER_ROW) },
          testTag = "appearance_studio_catalog_poster",
          modifier = Modifier.weight(1f),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Box(
              modifier =
                Modifier.width(46.dp)
                  .height(5.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color.White.copy(alpha = 0.72f))
            )
            Row(
              modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              for (idx in 0 until 3) {
                StudioArtworkBox(
                  imageUrl = posterUrls.getOrNull(idx),
                  imageLoader = imageLoader,
                  fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.55f), Color(0xFF1A1B22)),
                  modifier =
                    Modifier.weight(1f)
                      .aspectRatio(2f / 3f)
                      .clip(RoundedCornerShape(6.dp)),
                )
              }
            }
          }
        }

        StudioPreviewCard(
          label = "Landscape Row",
          selected = selectedCatalogLayout == HomeCatalogLayoutOption.HORIZONTAL_ROW,
          onClick = { onSelectCatalogLayout(HomeCatalogLayoutOption.HORIZONTAL_ROW) },
          testTag = "appearance_studio_catalog_horizontal",
          modifier = Modifier.weight(1f),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Box(
              modifier =
                Modifier.width(52.dp)
                  .height(5.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color.White.copy(alpha = 0.72f))
            )
            Row(
              modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1.35f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                StudioArtworkBox(
                  imageUrl = backdropUrls.getOrNull(0),
                  imageLoader = imageLoader,
                  fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.58f), Color(0xFF161820)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .aspectRatio(16f / 9f)
                      .clip(RoundedCornerShape(6.dp)),
                )
                Box(
                  modifier =
                    Modifier.fillMaxWidth(0.75f)
                      .height(4.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(Color.White.copy(alpha = 0.65f))
                )
              }
              Column(
                modifier = Modifier.weight(0.65f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                StudioArtworkBox(
                  imageUrl = backdropUrls.getOrNull(1) ?: heroPrimaryUrl,
                  imageLoader = imageLoader,
                  fallbackColors = listOf(colors.gradientAccent.copy(alpha = 0.45f), Color(0xFF161820)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(42.dp)
                      .clip(RoundedCornerShape(6.dp)),
                )
                Box(
                  modifier =
                    Modifier.fillMaxWidth(0.7f)
                      .height(4.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(Color.White.copy(alpha = 0.45f))
                )
              }
            }
          }
        }
      }
    }

    // 2. Hero Section (all 4 HomeHeroStyle modes in a 2x2 live-preview grid)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "Hero Section",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Row 1: Full-Bleed Artwork & Curved Sheet Hero
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StudioPreviewCard(
            label = HomeHeroStyle.FULL_BLEED.label,
            selected = selectedHeroStyle == HomeHeroStyle.FULL_BLEED,
            onClick = { onSelectHeroStyle(HomeHeroStyle.FULL_BLEED) },
            testTag = "appearance_studio_hero_full_bleed",
            modifier = Modifier.weight(1f),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              StudioArtworkBox(
                imageUrl = heroPrimaryUrl,
                imageLoader = imageLoader,
                fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.65f), Color(0xFF101218)),
                modifier = Modifier.fillMaxSize(),
              )
              Box(
                modifier =
                  Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                      listOf(
                        Color.Black.copy(alpha = 0.14f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.86f),
                      )
                    )
                  )
              )
              Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = heroTitle,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier.width(34.dp)
                        .height(13.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Bold.Play,
                      contentDescription = null,
                      tint = Color(0xFF0A0A0C),
                      modifier = Modifier.size(6.5.dp),
                    )
                  }
                  Box(
                    modifier =
                      Modifier.width(13.dp)
                        .height(13.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                  )
                }
              }
            }
          }

          StudioPreviewCard(
            label = HomeHeroStyle.CURVED_SHEET.label,
            selected = selectedHeroStyle == HomeHeroStyle.CURVED_SHEET,
            onClick = { onSelectHeroStyle(HomeHeroStyle.CURVED_SHEET) },
            testTag = "appearance_studio_hero_curved_sheet",
            modifier = Modifier.weight(1f),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              StudioArtworkBox(
                imageUrl = heroPrimaryUrl,
                imageLoader = imageLoader,
                fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.62f), Color(0xFF121318)),
                modifier = Modifier.fillMaxSize(),
              )
              Box(
                modifier =
                  Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                      listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f), Color(0xFF0A0A0D))
                    )
                  )
              )
              Surface(
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                color = Color(0xFF141418).copy(alpha = 0.96f),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                      text = heroTitle,
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.width(68.dp),
                    )
                    Box(
                      modifier =
                        Modifier.width(36.dp)
                          .height(3.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(Color.White.copy(alpha = 0.45f))
                    )
                  }
                  Box(
                    modifier =
                      Modifier.width(26.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Bold.Play,
                      contentDescription = null,
                      tint = Color(0xFF0A0A0C),
                      modifier = Modifier.size(7.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Row 2: Inset Card & Spotlight Carousel
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StudioPreviewCard(
            label = HomeHeroStyle.INSET_CARD.label,
            selected = selectedHeroStyle == HomeHeroStyle.INSET_CARD,
            onClick = { onSelectHeroStyle(HomeHeroStyle.INSET_CARD) },
            testTag = "appearance_studio_hero_inset_card",
            modifier = Modifier.weight(1f),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(8.dp),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp)),
              ) {
                StudioArtworkBox(
                  imageUrl = heroPrimaryUrl,
                  imageLoader = imageLoader,
                  fallbackColors = listOf(colors.gradientAccent.copy(alpha = 0.56f), Color(0xFF15171F)),
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.fillMaxSize().background(
                      Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                      )
                    )
                )
                Text(
                  text = heroTitle,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.align(Alignment.BottomStart).padding(7.dp),
                )
              }
              Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.width(12.dp)
                      .height(3.5.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(colors.accentBlue)
                )
                Box(
                  modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                )
                Box(
                  modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                )
              }
            }
          }

          StudioPreviewCard(
            label = HomeHeroStyle.SPOTLIGHT_CAROUSEL.label,
            selected = selectedHeroStyle == HomeHeroStyle.SPOTLIGHT_CAROUSEL,
            onClick = { onSelectHeroStyle(HomeHeroStyle.SPOTLIGHT_CAROUSEL) },
            testTag = "appearance_studio_hero_spotlight",
            modifier = Modifier.weight(1f),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(8.dp),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(74.dp)
                      .clip(RoundedCornerShape(10.dp)),
                ) {
                  StudioArtworkBox(
                    imageUrl = heroPrimaryUrl,
                    imageLoader = imageLoader,
                    fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.65f), Color(0xFF15171F)),
                    modifier = Modifier.fillMaxSize(),
                  )
                  Box(
                    modifier =
                      Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                          listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                      )
                  )
                  Text(
                    text = heroTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                  )
                }
                Box(
                  modifier =
                    Modifier.width(16.dp)
                      .height(64.dp)
                      .clip(RoundedCornerShape(8.dp)),
                ) {
                  StudioArtworkBox(
                    imageUrl = heroSecondaryUrl,
                    imageLoader = imageLoader,
                    fallbackColors = listOf(Color(0xFF282A36), Color(0xFF121318)),
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
              Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.width(12.dp)
                      .height(3.5.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(colors.accentBlue)
                )
                Box(
                  modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                )
                Box(
                  modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                )
              }
            }
          }
        }
      }
    }

    // 3. Episode Cards (2-column visual picker)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "Episode Cards",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        StudioPreviewCard(
          label = "Banner Cards",
          selected = selectedEpisodeStyle == EpisodeCardStyleOption.CARDS,
          onClick = { onSelectEpisodeStyle(EpisodeCardStyleOption.CARDS) },
          testTag = "appearance_studio_episode_cards",
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(10.dp)),
          ) {
            StudioArtworkBox(
              imageUrl = heroPrimaryUrl,
              imageLoader = imageLoader,
              fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.52f), Color(0xFF14151B)),
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier.fillMaxSize().background(
                  Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                  )
                )
            )
            Column(
              modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "S1 · E1",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 8.sp,
                  fontWeight = FontWeight.Bold,
                ),
                color = colors.accentBlue,
              )
              Text(
                text = "Episode 1",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
              )
            }
          }
        }

        StudioPreviewCard(
          label = "Compact List",
          selected = selectedEpisodeStyle == EpisodeCardStyleOption.COMPACT,
          onClick = { onSelectEpisodeStyle(EpisodeCardStyleOption.COMPACT) },
          testTag = "appearance_studio_episode_compact",
          modifier = Modifier.weight(1f),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            for (rowIdx in 0 until 2) {
              Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                StudioArtworkBox(
                  imageUrl = if (rowIdx == 0) heroPrimaryUrl else heroSecondaryUrl,
                  imageLoader = imageLoader,
                  fallbackColors = listOf(colors.accentBlue.copy(alpha = 0.48f), Color(0xFF191B23)),
                  modifier =
                    Modifier.width(46.dp)
                      .aspectRatio(16f / 9f)
                      .clip(RoundedCornerShape(6.dp)),
                )
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.85f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.78f))
                  )
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.55f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.36f))
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioPreviewCard(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  previewContent: @Composable () -> Unit,
) {
  val colors = NovaTheme.colors
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = settingsGroupedCardColor(colors),
    border =
      BorderStroke(
        width = if (selected) 2.dp else 0.85.dp,
        color = if (selected) colors.accentBlue else colors.buttonBorder,
      ),
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xFF0A0A0D)),
      ) {
        previewContent()
        if (selected) {
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(6.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(colors.accentBlue),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "Selected",
              tint = contrastingOnColor(colors.accentBlue),
              modifier = Modifier.size(12.dp),
            )
          }
        }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          fontSize = 13.sp,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        ),
        color = if (selected) fgColor else colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun StudioArtworkBox(
  imageUrl: String?,
  imageLoader: coil.ImageLoader,
  fallbackColors: List<Color>,
  modifier: Modifier = Modifier,
) {
  var failed by remember(imageUrl) { mutableStateOf(false) }
  Box(
    modifier =
      modifier.background(
        Brush.linearGradient(fallbackColors)
      ),
  ) {
    if (!imageUrl.isNullOrBlank() && !failed) {
      AsyncImage(
        model = imageUrl,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onError = { failed = true },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ThemeHuePickerCard(
  selectedPreset: AccentColorOption,
  customHue: Float?,
  customHex: String?,
  savedCustomColors: List<String>,
  isDark: Boolean,
  onSelectPreset: (AccentColorOption) -> Unit,
  onCustomHexChange: (String?) -> Unit,
  onSaveCustomColor: (String, String?) -> Unit,
  onDeleteCustomColor: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  var showCustomColorSheet by remember { mutableStateOf(false) }
  var editingSavedHex by remember { mutableStateOf<String?>(null) }
  val parsedCustomHex = remember(customHex) { com.example.ui.theme.parseAccentHexColor(customHex) }
  val normalizedActiveCustomHex =
    remember(customHex) {
      customHex?.trim()?.removePrefix("#")?.uppercase()
        ?.takeIf { it.matches(Regex("^[0-9A-F]{6}$")) }
        ?.let { "#$it" }
    }
  val activeAccent =
    when {
      parsedCustomHex != null -> colors.accentBlue
      customHue != null -> com.example.ui.theme.accentColorFromHue(customHue, isDark)
      else -> Color(if (isDark) selectedPreset.darkHex else selectedPreset.lightHex)
    }

  SettingsCard(title = "Theme & Hue Picker") {
    Text(
      text =
        when {
          normalizedActiveCustomHex == "#FFFFFF" -> "Pure White"
          normalizedActiveCustomHex == "#000000" -> "Pure Black"
          parsedCustomHex != null -> "Custom Color"
          customHue != null -> "Custom Hue"
          else -> selectedPreset.label
        },
      style = MaterialTheme.typography.bodySmall,
      color = colors.textSecondary,
    )

    Spacer(Modifier.height(12.dp))

    // Wrapped swatch row so the last swatch never clips at the right edge of the card
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // 1. Circular Pencil Edit Button (active accent circle with contrasting pencil icon)
      val pencilBg = activeAccent
      val pencilTint = contrastingOnColor(pencilBg)
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable {
              editingSavedHex = null
              showCustomColorSheet = true
            }
            .testTag("open_custom_color_button"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(38.dp)
              .clip(CircleShape)
              .background(pencilBg)
              .border(1.dp, colors.hairline, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = com.example.ui.components.PencilEditIcon,
            contentDescription = "Create or edit custom color",
            tint = pencilTint,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      // 2. Built-in preset swatches
      AccentColorOption.entries.forEach { option ->
        val selected = customHue == null && parsedCustomHex == null && option == selectedPreset
        val swatchColor = Color(if (isDark) option.darkHex else option.lightHex)
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(48.dp)
              .clip(CircleShape)
              .clickable { onSelectPreset(option) }
              .testTag("accent_swatch_${option.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .then(
                  if (selected) Modifier.border(2.2.dp, colors.textPrimary, CircleShape)
                  else Modifier.border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                ),
            contentAlignment = Alignment.Center,
          ) {
            if (selected) {
              Icon(
                imageVector = SolarIcons.Linear.Check,
                contentDescription = option.label,
                tint = contrastingOnColor(swatchColor),
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      // 3. Theme-locked Pure White (#FFFFFF) — usable in Dark/AMOLED only
      val whiteLocked = !isDark
      val whiteSelected = normalizedActiveCustomHex == "#FFFFFF"
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .then(
              if (whiteLocked) Modifier
              else Modifier.clickable { onCustomHexChange("#FFFFFF") }
            )
            .testTag("accent_swatch_pure_white"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = if (whiteLocked) 0.40f else 1f))
              .border(
                if (whiteSelected) 2.4.dp else 1.1.dp,
                if (whiteSelected) colors.textPrimary else Color.Black.copy(alpha = if (whiteLocked) 0.25f else 0.18f),
                CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (whiteLocked) {
            Icon(
              imageVector = com.example.ui.components.SmallLockIcon,
              contentDescription = "White accent locked in Light theme",
              tint = Color(0xFF111827).copy(alpha = 0.72f),
              modifier = Modifier.size(14.dp),
            )
          } else if (whiteSelected) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "Pure White selected",
              tint = Color(0xFF0A0A0C),
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // 4. Theme-locked Pure Black (#000000) — usable in Light/White only
      val blackLocked = isDark
      val blackSelected = normalizedActiveCustomHex == "#000000"
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .then(
              if (blackLocked) Modifier
              else Modifier.clickable { onCustomHexChange("#000000") }
            )
            .testTag("accent_swatch_pure_black"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = if (blackLocked) 0.50f else 1f))
              .border(
                if (blackSelected) 2.4.dp else 1.1.dp,
                if (blackSelected) colors.textPrimary else Color.White.copy(alpha = if (blackLocked) 0.24f else 0.30f),
                CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (blackLocked) {
            Icon(
              imageVector = com.example.ui.components.SmallLockIcon,
              contentDescription = "Black accent locked in Dark theme",
              tint = Color.White.copy(alpha = 0.65f),
              modifier = Modifier.size(14.dp),
            )
          } else if (blackSelected) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "Pure Black selected",
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // 5. Saved custom color swatches (tap to apply, long-press to edit or delete)
      savedCustomColors.forEach { savedHex ->
        val swatchColor = com.example.ui.theme.parseAccentHexColor(savedHex)
        if (swatchColor != null) {
          val selected = normalizedActiveCustomHex.equals(savedHex, ignoreCase = true)
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                  onClick = { onCustomHexChange(savedHex) },
                  onLongClick = {
                    editingSavedHex = savedHex
                    showCustomColorSheet = true
                  },
                )
                .testTag("saved_custom_swatch_${savedHex.removePrefix("#").lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .background(swatchColor)
                  .then(
                    if (selected) Modifier.border(2.2.dp, colors.textPrimary, CircleShape)
                    else Modifier.border(0.9.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                  ),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = SolarIcons.Linear.Check,
                  contentDescription = "Custom color $savedHex",
                  tint = contrastingOnColor(swatchColor),
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }

    if (savedCustomColors.isNotEmpty()) {
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Long-press a saved custom swatch to edit or delete it.",
        style = MaterialTheme.typography.labelSmall,
        color = colors.textTertiary,
      )
    }

    if (showCustomColorSheet) {
      val initialForSheet =
        editingSavedHex?.let { com.example.ui.theme.parseAccentHexColor(it) }
          ?: parsedCustomHex
          ?: activeAccent
      com.example.ui.components.CustomColorPickerBottomSheet(
        initialColor = initialForSheet,
        editingHex = editingSavedHex,
        onDismiss = {
          showCustomColorSheet = false
          editingSavedHex = null
        },
        onSaveHex = { savedHex -> onSaveCustomColor(savedHex, editingSavedHex) },
        onDeleteHex = if (editingSavedHex != null) onDeleteCustomColor else null,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerControlsSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onControlsHideSecondsChange: (Int) -> Unit,
  onSeekStepSecondsChange: (Int) -> Unit,
  onWatchedThresholdPercentChange: (Float) -> Unit,
  onPlayerOverlayStyleChange: (BarSurfaceStyle) -> Unit,
  onOpenGestures: () -> Unit,
  onMiniPlayerPipModeChange: (Boolean) -> Unit,
  onAutoPipToggle: (Boolean) -> Unit,
  onOfflineCacheToggle: (Boolean) -> Unit,
  onSkipButtonsChange: (Boolean) -> Unit,
  onAutoSkipIntroChange: (Boolean) -> Unit,
  onProgressBarStyleChange: (ProgressBarStyle) -> Unit,
  onProgressBarColorModeChange: (ProgressBarColorMode) -> Unit,
  onProgressBarThicknessPercentChange: (Int) -> Unit,
  onProgressBarKnobStyleChange: (ProgressBarKnobStyle) -> Unit,
  onProgressBarRightTimeModeChange: (ProgressBarRightTimeMode) -> Unit,
  onSyncAll: () -> Unit,
  onClearCacheMessage: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val prefs = uiState.preferences
  val anyGestureOn =
    prefs.playerGesturesEnabled || prefs.swipeChannelSwitchEnabled || prefs.doubleTapPlayPauseEnabled
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var cacheSizeBytes by remember { mutableLongStateOf(0L) }
  LaunchedEffect(Unit) {
    cacheSizeBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      NovaImageLoader.getCacheSizeBytes(context)
    }
  }
  var hideDelayDraft by remember(uiState.preferences.controlsHideSeconds) {
    mutableIntStateOf(uiState.preferences.controlsHideSeconds)
  }
  var seekStepDraft by remember(uiState.preferences.seekStepSeconds) {
    mutableIntStateOf(uiState.preferences.seekStepSeconds)
  }
  var thicknessDraft by remember(prefs.progressBarThicknessPercent) {
    mutableIntStateOf(prefs.progressBarThicknessPercent.coerceIn(50, 200))
  }
  var showStyleSheet by remember { mutableStateOf(false) }
  var showKnobSheet by remember { mutableStateOf(false) }
  val previewCoverUrl =
    remember(prefs.continueWatchingItems, prefs.libraryItems) {
      prefs.continueWatchingItems.firstOrNull { !it.background.isNullOrBlank() || !it.poster.isNullOrBlank() }
        ?.let { it.background?.takeIf { u -> u.isNotBlank() } ?: it.poster }
        ?: prefs.libraryItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster
    }
  var previewCoverColor by remember { mutableStateOf<Color?>(null) }
  LaunchedEffect(previewCoverUrl, prefs.progressBarColorMode) {
    previewCoverColor =
      if (prefs.progressBarColorMode == ProgressBarColorMode.FROM_COVER) {
        extractCoverDominantColor(context, previewCoverUrl)
      } else {
        null
      }
  }
  val activeBarColor =
    resolveProgressBarColor(
      colorMode = prefs.progressBarColorMode,
      themeAccent = colors.accentBlue,
      onDarkBackdrop = colors.isDark,
      coverColor = previewCoverColor,
    )

  if (showStyleSheet) {
    ProgressBarStyleBottomSheet(
      selectedStyle = prefs.progressBarStyle,
      knobStyle = prefs.progressBarKnobStyle,
      activeBarColor = activeBarColor,
      thicknessPercent = thicknessDraft,
      onSelect = onProgressBarStyleChange,
      onDismiss = { showStyleSheet = false },
    )
  }
  if (showKnobSheet) {
    ProgressBarKnobBottomSheet(
      selectedKnob = prefs.progressBarKnobStyle,
      barStyle = prefs.progressBarStyle,
      activeBarColor = activeBarColor,
      thicknessPercent = thicknessDraft,
      onSelect = onProgressBarKnobStyleChange,
      onDismiss = { showKnobSheet = false },
    )
  }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 4.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 20.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      val previewSurface = if (colors.isDark) Color(0xFF101013) else colors.surfaceCard
      val previewBorder =
        if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = previewSurface,
        border = BorderStroke(1.dp, previewBorder),
        modifier = Modifier.fillMaxWidth().testTag("progress_bar_live_preview_card"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Player preview",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text =
                "${prefs.progressBarStyle.label} · ${prefs.progressBarColorMode.label} · $thicknessDraft%",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "03:45",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 11.sp,
                  fontFeatureSettings = "tnum",
                ),
              color = (if (colors.isDark) Color.White else colors.textPrimary).copy(alpha = 0.88f),
            )
            CustomProgressTrackCanvas(
              progress = 0.48f,
              style = prefs.progressBarStyle,
              knobStyle = prefs.progressBarKnobStyle,
              activeColor = activeBarColor,
              inactiveColor =
                if (colors.isDark) Color.White.copy(alpha = 0.22f)
                else Color.Black.copy(alpha = 0.14f),
              thicknessPercent = thicknessDraft,
              ringCutoutColor = previewSurface,
              modifier = Modifier.weight(1f).height(30.dp),
            )
            Text(
              text =
                if (prefs.progressBarRightTimeMode == ProgressBarRightTimeMode.TIME_LEFT) "-04:12"
                else "12:20",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 11.sp,
                  fontFeatureSettings = "tnum",
                ),
              color = colors.textSecondary,
            )
          }
        }
      }
    }

    item {
      SettingsSectionHeader(title = "Progress bar and times")
      SettingsGroupedCard {
        // Style row -> bottom sheet
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { showStyleSheet = true }
              .padding(horizontal = 18.dp, vertical = 14.dp)
              .testTag("settings_row_progress_bar_style"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Style",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = prefs.progressBarStyle.label,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          Icon(
            imageVector = SolarIcons.Linear.ChevronRight,
            contentDescription = "Choose progress bar style",
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
        SettingsGroupDivider()

        // Progress bar color pill chips
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Progress bar color",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
              ),
            color = if (colors.isDark) Color.White else colors.textPrimary,
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ProgressBarColorMode.entries.forEach { mode ->
              val selected = mode == prefs.progressBarColorMode
              val chipBg =
                if (selected) {
                  if (colors.isDark) Color(0xFF3A3A40) else colors.accentBlue.copy(alpha = 0.16f)
                } else {
                  if (colors.isDark) Color(0xFF1D1D22) else Color(0xFFE9EBF0)
                }
              val chipBorder =
                if (selected) colors.accentBlue
                else if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = chipBg,
                border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, chipBorder),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onProgressBarColorModeChange(mode) }
                    .testTag("progress_color_chip_${mode.name.lowercase()}"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = mode.label,
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                      ),
                    color = if (selected && colors.isDark) Color.White else if (selected) colors.accentBlue else colors.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }
        }
        SettingsGroupDivider()

        // Progress bar thickness slider
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Progress bar thickness",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = progressBarThicknessLabel(thicknessDraft),
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = colors.textSecondary,
            )
          }
          Slider(
            value = thicknessDraft.toFloat(),
            onValueChange = { thicknessDraft = (Math.round(it / 5f) * 5).coerceIn(50, 200) },
            onValueChangeFinished = { onProgressBarThicknessPercentChange(thicknessDraft) },
            valueRange = 50f..200f,
            colors =
              SliderDefaults.colors(
                thumbColor = if (colors.isDark) Color(0xFFD4D4D8) else colors.accentBlue,
                activeTrackColor = if (colors.isDark) Color.White.copy(alpha = 0.85f) else colors.accentBlue,
                inactiveTrackColor =
                  if (colors.isDark) Color.White.copy(alpha = 0.16f)
                  else Color.Black.copy(alpha = 0.12f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("slider_progress_bar_thickness"),
          )
        }
        SettingsGroupDivider()

        // Progress bar knob row -> bottom sheet
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { showKnobSheet = true }
              .padding(horizontal = 18.dp, vertical = 14.dp)
              .testTag("settings_row_progress_bar_knob"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Progress bar knob",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = prefs.progressBarKnobStyle.label,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          Icon(
            imageVector = SolarIcons.Linear.ChevronRight,
            contentDescription = "Choose progress bar knob",
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
        SettingsGroupDivider()

        // Right-hand time segmented toggle
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Right-hand time",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
              ),
            color = if (colors.isDark) Color.White else colors.textPrimary,
          )
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (colors.isDark) Color(0xFF1A1A1F) else Color(0xFFE9EBF0),
            border =
              BorderStroke(
                0.8.dp,
                if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline,
              ),
            modifier = Modifier.fillMaxWidth().testTag("segmented_right_hand_time"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(
                ProgressBarRightTimeMode.TIME_LEFT to "Time left (-04:12)",
                ProgressBarRightTimeMode.TOTAL_LENGTH to "Total length (12:20)",
              ).forEach { (mode, label) ->
                val selected = prefs.progressBarRightTimeMode == mode
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (selected) {
                      if (colors.isDark) Color(0xFF33333B) else colors.surfaceElevated
                    } else Color.Transparent,
                  border =
                    if (selected) BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.72f))
                    else null,
                  modifier =
                    Modifier.weight(1f)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .clickable { onProgressBarRightTimeModeChange(mode) }
                      .testTag("right_time_option_${mode.name.lowercase()}"),
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = label,
                      style =
                        MaterialTheme.typography.labelMedium.copy(
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                          fontSize = 12.sp,
                        ),
                      color =
                        if (selected) {
                          if (colors.isDark) Color.White else colors.accentBlue
                        } else colors.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    item {
      SettingsSectionHeader(title = "Controls & Appearance")
      SettingsGroupedCard {
        SettingsHubRow(
          icon = SolarIcons.Linear.Touch,
          title = strings.gesturesTitle,
          valueText = if (anyGestureOn) "On" else "Off",
          onClick = onOpenGestures,
          testTag = "settings_row_gestures",
        )
        SettingsGroupDivider()
        SettingsDropdownRow(
          icon = SolarIcons.Linear.Tv,
          title = strings.playerSurfaceTitle,
          selectedLabel = playerOverlayStyleLabel(prefs.playerOverlayStyle),
          options = BarSurfaceStyle.entries.map { it to playerOverlayStyleLabel(it) },
          selectedValue = prefs.playerOverlayStyle,
          onSelect = onPlayerOverlayStyleChange,
          testTag = "settings_dropdown_player_surface",
        )
      }
    }

    item {
      SettingsSectionHeader(title = "IntroDB & Auto-Skip")
      SettingsGroupedCard {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onSkipButtonsChange(!prefs.skipButtonsEnabled) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.FastForward,
            contentDescription = "Skip Buttons",
            tint = if (colors.isDark) Color.White else colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Skip Buttons",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = "Show Skip Intro, Recap, Outro & Post-Credits pills",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.skipButtonsEnabled,
            onCheckedChange = onSkipButtonsChange,
            modifier = Modifier.testTag("toggle_skip_buttons"),
          )
        }
        SettingsGroupDivider()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onAutoSkipIntroChange(!prefs.autoSkipIntroEnabled) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.PlayCircle,
            contentDescription = "Auto-Skip Intro",
            tint = if (colors.isDark) Color.White else colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Auto-Skip Intro",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Normal,
                ),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = "Automatically jump past intros using IntroDB",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = prefs.autoSkipIntroEnabled,
            onCheckedChange = onAutoSkipIntroChange,
            modifier = Modifier.testTag("toggle_auto_skip_intro"),
          )
        }
      }
    }

    item {
      SettingsCard(title = "Timing & Seek Controls") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Auto-Hide Player Controls",
              style = MaterialTheme.typography.titleSmall,
              color = colors.textPrimary,
            )
            Text(
              text = "Automatically hide overlay controls during playback",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.08f)
              else Color.Black.copy(alpha = 0.06f),
          ) {
            Text(
              text = "${hideDelayDraft}s",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.accentBlue,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
        Slider(
          value = hideDelayDraft.toFloat(),
          onValueChange = { hideDelayDraft = it.roundToInt().coerceIn(3, 15) },
          onValueChangeFinished = { onControlsHideSecondsChange(hideDelayDraft) },
          valueRange = 3f..15f,
          steps = 11,
          colors =
            SliderDefaults.colors(
              thumbColor = colors.accentBlue,
              activeTrackColor = colors.accentBlue,
              inactiveTrackColor = colors.hairline,
            ),
          modifier = Modifier.fillMaxWidth().testTag("slider_auto_hide_seconds"),
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(
          thickness = 1.dp,
          color =
            if (colors.isDark) Color.White.copy(alpha = 0.08f)
            else Color.Black.copy(alpha = 0.07f),
        )
        Spacer(Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Seek Skip Interval",
              style = MaterialTheme.typography.titleSmall,
              color = colors.textPrimary,
            )
            Text(
              text = "Backward & forward step size in 5-second increments",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.08f)
              else Color.Black.copy(alpha = 0.06f),
          ) {
            Text(
              text = "±${seekStepDraft}s",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.accentBlue,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
        Slider(
          value = seekStepDraft.toFloat(),
          onValueChange = { raw ->
            seekStepDraft = ((raw / 5f).roundToInt().coerceIn(1, 6)) * 5
          },
          onValueChangeFinished = { onSeekStepSecondsChange(seekStepDraft) },
          valueRange = 5f..30f,
          steps = 4,
          colors =
            SliderDefaults.colors(
              thumbColor = colors.accentBlue,
              activeTrackColor = colors.accentBlue,
              inactiveTrackColor = colors.hairline,
            ),
          modifier = Modifier.fillMaxWidth().testTag("slider_seek_step_seconds"),
        )
      }
    }

    item {
      var thresholdDraft by remember(uiState.preferences.watchedThresholdPercent) {
        mutableFloatStateOf(
          com.example.data.model.sanitizeWatchedThresholdPercent(
            uiState.preferences.watchedThresholdPercent
          )
        )
      }
      SettingsSectionHeader(title = "Playback Completion")
      SettingsGroupedCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = "Auto-Mark Watched Threshold",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
              )
              Text(
                text = "Mark movies & episodes watched once progress reaches 95% – 99%",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color =
                if (colors.isDark) Color.White.copy(alpha = 0.08f)
                else Color.Black.copy(alpha = 0.06f),
            ) {
              Text(
                text = com.example.data.model.formatWatchedThresholdPercent(thresholdDraft),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.accentBlue,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
          Slider(
            value = thresholdDraft,
            onValueChange = { raw ->
              thresholdDraft = com.example.data.model.sanitizeWatchedThresholdPercent(raw)
            },
            onValueChangeFinished = {
              onWatchedThresholdPercentChange(thresholdDraft)
            },
            valueRange = 95.0f..99.0f,
            steps = 7,
            colors =
              SliderDefaults.colors(
                thumbColor = colors.accentBlue,
                activeTrackColor = colors.accentBlue,
                inactiveTrackColor = colors.hairline,
              ),
            modifier = Modifier.fillMaxWidth().testTag("slider_watched_threshold"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "95% · Credits",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textTertiary,
            )
            Text(
              text = "99% · Finale",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textTertiary,
            )
          }
        }
      }
    }

    item {
      SettingsCard(title = "Mini Player & Picture-in-Picture") {
        SettingsSwitchRow(
          icon = SolarIcons.Linear.Pip,
          iconTint = colors.accentBlue,
          title = "In-App Floating PiP Mini Player",
          subtitle = "Show a draggable mini video window instead of the bottom music bar",
          checked = uiState.preferences.miniPlayerPipMode,
          onCheckedChange = onMiniPlayerPipModeChange,
          testTag = "switch_in_app_pip",
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(
          thickness = 1.dp,
          color =
            if (colors.isDark) Color.White.copy(alpha = 0.08f)
            else Color.Black.copy(alpha = 0.07f),
        )
        Spacer(Modifier.height(14.dp))
        SettingsSwitchRow(
          icon = SolarIcons.Linear.Pip,
          iconTint = colors.accentBlue,
          title = "Auto Picture-in-Picture",
          subtitle = "Shrink live stream when leaving the app",
          checked = uiState.preferences.autoPipOnLeave,
          onCheckedChange = onAutoPipToggle,
          testTag = "switch_auto_pip",
        )
      }
    }

    item {
      SettingsCard(title = "Offline Cache") {
        SettingsSwitchRow(
          icon = SolarIcons.Linear.CloudCheck,
          iconTint = colors.onlineGreen,
          title = "Offline Channel & EPG Cache",
          subtitle = "${uiState.channels.size} channels cached locally for instant browsing",
          checked = uiState.preferences.offlineCacheEnabled,
          onCheckedChange = onOfflineCacheToggle,
          testTag = "switch_offline_cache",
        )
        Spacer(Modifier.height(14.dp))
        val syncBtnContentColor = contrastingOnColor(colors.accentBlue)
        Button(
          onClick = onSyncAll,
          enabled = !uiState.isSyncingPlaylist,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = colors.accentBlue,
              contentColor = syncBtnContentColor,
            ),
          modifier = Modifier.fillMaxWidth().testTag("sync_all_cache_button"),
        ) {
          if (uiState.isSyncingPlaylist) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = syncBtnContentColor,
            )
            Spacer(Modifier.width(8.dp))
          } else {
            Icon(
              imageVector = SolarIcons.Linear.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
          }
          Text("Sync & Cache Offline Manifests")
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(
          thickness = 1.dp,
          color =
            if (colors.isDark) Color.White.copy(alpha = 0.08f)
            else Color.Black.copy(alpha = 0.07f),
        )
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "App Cache",
              style = MaterialTheme.typography.titleSmall,
              color = colors.textPrimary,
            )
            Text(
              text = "${formatCacheSize(cacheSizeBytes)} used by logos and temporary files",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          Spacer(Modifier.width(10.dp))
          OutlinedButton(
            onClick = {
              scope.launch {
                val clearedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                  NovaImageLoader.clearCache(context)
                }
                cacheSizeBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                  NovaImageLoader.getCacheSizeBytes(context)
                }
                onClearCacheMessage("Cleared ${formatCacheSize(clearedBytes)} cache")
              }
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.favoriteCoral.copy(alpha = 0.6f)),
            modifier = Modifier.testTag("clear_cache_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Trash,
              contentDescription = "Clear app cache",
              tint = colors.favoriteCoral,
              modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Clear Cache", color = colors.favoriteCoral)
          }
        }
      }
    }
  }
}

private fun formatCacheSize(bytes: Long): String {
  if (bytes <= 0L) return "0 KB"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.1f MB", mb)
}

@Composable
private fun SourcesSettingsPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  dateFormat: SimpleDateFormat,
  onSaveAndRefreshAddon: (url: String, clownEnabled: Boolean, jioEnabled: Boolean, onlySelected: Boolean) -> Unit,
  onSaveAndRefreshEpg: (url: String) -> Unit,
  onOpenImportDialog: () -> Unit,
  onTogglePlaylistActive: (Long, Boolean) -> Unit,
  onSyncPlaylist: (Long) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onOpenCloudStream: () -> Unit = {},
) {
  val colors = NovaTheme.colors
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 4.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 20.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      SettingsGroupedCard {
        val csRepoLogoUrl =
          remember(uiState.preferences.cloudStreamRepos) {
            uiState.preferences.cloudStreamRepos.firstNotNullOfOrNull { repo ->
              repo.iconUrl?.takeIf { it.isNotBlank() }
                ?: com.example.data.addon.CloudStreamClient.deriveRepoIconFallback(repo.url)
            }
          }
        SettingsHubRow(
          icon = SolarIcons.Linear.Cloud,
          title = "CloudStream Sources",
          valueText = "${uiState.preferences.cloudStreamExtensions.count { it.installed }} installed",
          logoUrl = csRepoLogoUrl,
          onClick = onOpenCloudStream,
          testTag = "sources_row_cloudstream",
        )
      }
    }

    item {
      AddonSourcesCard(
        savedUrl = uiState.preferences.addonManifestUrl,
        savedClownEnabled = uiState.preferences.addonClownIptvEnabled,
        savedJioEnabled = uiState.preferences.addonJioTvPlusEnabled,
        savedOnlySelected = uiState.preferences.addonOnlySelectedProviders,
        addonState = uiState.addonState,
        onSaveAndRefresh = onSaveAndRefreshAddon,
      )
    }

    item {
      EpgSourceCard(
        savedUrl = uiState.preferences.epgUrl,
        lastUpdatedMs = uiState.preferences.epgLastUpdated,
        epgState = uiState.epgState,
        dateFormat = dateFormat,
        onSaveAndRefresh = onSaveAndRefreshEpg,
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SettingsSectionHeader(
          title = "M3U Manifest Sources",
          modifier = Modifier.weight(1f).padding(bottom = 0.dp),
        )
        Surface(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onOpenImportDialog)
              .testTag("add_m3u_button"),
          shape = RoundedCornerShape(999.dp),
          color = colors.accentBlue,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            val pillFg = contrastingOnColor(colors.accentBlue)
            Icon(
              imageVector = SolarIcons.Linear.Add,
              contentDescription = "Add M3U playlist",
              tint = pillFg,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Add M3U",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = pillFg,
            )
          }
        }
      }
    }

    if (uiState.playlists.isEmpty()) {
      item {
        SettingsCard(title = "No Playlists Added") {
          Text(
            text = "Tap Add M3U above or connect your CNCVerse / Stremio addon manifest to populate live channels.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
          )
        }
      }
    } else {
      items(uiState.playlists, key = { "pl_${it.id}" }) { playlist ->
        PlaylistSourceCard(
          playlist = playlist,
          dateFormat = dateFormat,
          onToggleActive = { onTogglePlaylistActive(playlist.id, it) },
          onSync = { onSyncPlaylist(playlist.id) },
          onDelete = { onDeletePlaylist(playlist.id) },
        )
      }
    }
  }
}

@Composable
private fun VisibilityManagementPage(
  uiState: MainUiState,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onToggleCategoryVisibility: (String) -> Unit,
  onUnhideAllCategories: () -> Unit,
  onUnhideProvider: (String) -> Unit,
  onUnhideAllProviders: () -> Unit,
  onToggleChannelVisibility: (Channel) -> Unit,
  onUnhideAllChannels: () -> Unit,
) {
  val colors = NovaTheme.colors
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val allChannels = uiState.allManageableChannels
  val discoveredSources =
    remember(allChannels) {
      listOf("All") +
        allChannels.mapNotNull { it.providerTag?.takeIf { tag -> tag.isNotBlank() } }.distinct().sorted()
    }
  var selectedSource by rememberSaveable { mutableStateOf("All") }
  if (selectedSource !in discoveredSources) selectedSource = "All"

  var manageCategoriesTab by rememberSaveable { mutableStateOf(true) }
  var filterQuery by rememberSaveable { mutableStateOf("") }

  val sourceScopedChannels =
    remember(allChannels, selectedSource) {
      if (selectedSource == "All") allChannels
      else allChannels.filter { it.providerTag == selectedSource }
    }

  val smartAuto = uiState.preferences.smartAutoCategorization
  val sourceCategories =
    remember(sourceScopedChannels, filterQuery, smartAuto) {
      val q = filterQuery.trim()
      sourceScopedChannels
        .groupBy { it.effectiveCategory(smartAuto) }
        .toSortedMap()
        .entries
        .filter { q.isBlank() || it.key.contains(q, ignoreCase = true) }
        .map { it.key to it.value.size }
    }

  val filteredChannelsList =
    remember(sourceScopedChannels, filterQuery, smartAuto) {
      val q = filterQuery.trim()
      val base =
        if (q.isBlank()) sourceScopedChannels
        else {
          sourceScopedChannels.filter { ch ->
            ch.name.contains(q, ignoreCase = true) ||
              ch.originalName.contains(q, ignoreCase = true) ||
              ch.originalGroup.contains(q, ignoreCase = true) ||
              ch.effectiveCategory(smartAuto).contains(q, ignoreCase = true) ||
              ch.number.toString().contains(q)
          }
        }
      base.take(250)
    }

  Column(modifier = Modifier.fillMaxSize()) {
    // Source filter pills
    if (discoveredSources.size > 1) {
      LazyRow(
        modifier = Modifier.fillMaxWidth().iosHorizontalOverscroll(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(discoveredSources, key = { "vis_src_$it" }) { src ->
          val active = src == selectedSource
          Surface(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable { selectedSource = src },
            shape = RoundedCornerShape(12.dp),
            color =
              when {
                active -> colors.accentBlue
                colors.isDark -> Color.White.copy(alpha = 0.08f)
                else -> Color.Black.copy(alpha = 0.06f)
              },
          ) {
            Text(
              text = if (src == "All") "All Sources" else src,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = if (active) contrastingOnColor(colors.accentBlue) else colors.textPrimary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }

    // Categories | Channels mode selector
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SegmentedChoiceChip(
        label = "Categories (${sourceCategories.size})",
        selected = manageCategoriesTab,
        onClick = { manageCategoriesTab = true },
        modifier = Modifier.weight(1f).testTag("visibility_tab_categories"),
      )
      SegmentedChoiceChip(
        label = "Channels (${sourceScopedChannels.size})",
        selected = !manageCategoriesTab,
        onClick = { manageCategoriesTab = false },
        modifier = Modifier.weight(1f).testTag("visibility_tab_channels"),
      )
    }

    Spacer(Modifier.height(10.dp))

    OutlinedTextField(
      value = filterQuery,
      onValueChange = { filterQuery = it },
      placeholder = {
        Text(
          text =
            if (manageCategoriesTab) "Filter categories in ${if (selectedSource == "All") "all sources" else selectedSource}…"
            else "Filter channels by name or #…",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textTertiary,
        )
      },
      leadingIcon = {
        Icon(
          imageVector = SolarIcons.Linear.Search,
          contentDescription = null,
          tint = colors.textSecondary,
          modifier = Modifier.size(19.dp),
        )
      },
      trailingIcon = {
        if (filterQuery.isNotEmpty()) {
          IconButton(
            onClick = {
              filterQuery = ""
              keyboardController?.hide()
              focusManager.clearFocus()
            }
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Clear filter",
              tint = colors.textSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = settingsGroupedCardColor(colors),
          unfocusedContainerColor = settingsGroupedCardColor(colors),
          focusedBorderColor = colors.accentBlue,
          unfocusedBorderColor = Color.Transparent,
          focusedTextColor = colors.textPrimary,
          unfocusedTextColor = colors.textPrimary,
        ),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions =
        KeyboardActions(
          onSearch = {
            keyboardController?.hide()
            focusManager.clearFocus()
          }
        ),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )

    Spacer(Modifier.height(8.dp))

    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth().iosVerticalOverscroll(),
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 4.dp,
          bottom = bottomContentPadding.calculateBottomPadding() + 20.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (uiState.preferences.hiddenProviders.isNotEmpty()) {
        item(key = "hidden_providers_card") {
          SettingsCard(title = "Hidden Sources (${uiState.preferences.hiddenProviders.size})") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Tap Restore to show a source on Home again",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = onUnhideAllProviders,
                  modifier = Modifier.testTag("restore_all_providers_button"),
                ) {
                  Text("Restore All", color = colors.accentBlue)
                }
              }
              uiState.preferences.hiddenProviders.sorted().forEach { providerName ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = providerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(onClick = { onUnhideProvider(providerName) }) {
                    Text("Restore", color = colors.accentBlue)
                  }
                }
              }
            }
          }
        }
      }
      if (manageCategoriesTab) {
        if (uiState.preferences.hiddenCategories.isNotEmpty()) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Toggle OFF to hide a category from Home",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
              TextButton(onClick = onUnhideAllCategories) {
                Text("Show All", color = colors.accentBlue)
              }
            }
          }
        }
        if (sourceCategories.isEmpty()) {
          item {
            Text(
              text = "No categories found for this source.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          }
        } else {
          items(sourceCategories, key = { "vis_cat_${it.first}" }) { (cat, count) ->
            val isVisible = cat !in uiState.preferences.hiddenCategories
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
              color = settingsGroupedCardColor(colors),
              shadowElevation = 0.dp,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = cat,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isVisible) colors.textPrimary else colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "$count channels · ${if (isVisible) "Visible" else "Hidden"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                com.example.ui.components.VistaToggleSwitch(
                  checked = isVisible,
                  onCheckedChange = { onToggleCategoryVisibility(cat) },
                  modifier = Modifier.testTag("toggle_category_${cat.lowercase().replace(" ", "_")}"),
                )
              }
            }
          }
        }
      } else {
        if (uiState.hiddenChannels.isNotEmpty()) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Toggle OFF to hide a channel from Home",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
              TextButton(onClick = onUnhideAllChannels) {
                Text("Restore All", color = colors.accentBlue)
              }
            }
          }
        }
        if (filteredChannelsList.isEmpty()) {
          item {
            Text(
              text = "No matching channels.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          }
        } else {
          items(filteredChannelsList, key = { "vis_ch_${it.id}" }) { ch ->
            val isVisible = !ch.isHidden
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
              color = settingsGroupedCardColor(colors),
              shadowElevation = 0.dp,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = ch.number.toString(),
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.8.sp,
                      fontFeatureSettings = "tnum",
                    ),
                  color = if (isVisible) colors.textPrimary else colors.textTertiary,
                  modifier = Modifier.width(42.dp),
                )
                ChannelLogoBox(channel = ch, width = 52.dp, height = 34.dp, cornerRadius = 8.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = ch.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isVisible) colors.textPrimary else colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      listOfNotNull(ch.groupTitle, ch.providerTag).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                com.example.ui.components.VistaToggleSwitch(
                  checked = isVisible,
                  onCheckedChange = { onToggleChannelVisibility(ch) },
                  modifier = Modifier.testTag("toggle_channel_${ch.number}"),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AboutSettingsPage(
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onShowMessage: (String) -> Unit = {},
  updateStatusText: String? = null,
  isCheckingForUpdate: Boolean = false,
  onCheckForUpdates: () -> Unit = {},
) {
  val colors = NovaTheme.colors
  val clipboardManager = LocalClipboardManager.current
  val diagnosticEntries by AddonDiagnosticsStore.entries.collectAsStateWithLifecycle()
  var logsExpanded by rememberSaveable { mutableStateOf(false) }
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 4.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    item {
      SettingsCard(title = "VistaTV") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.InfoCircle,
              contentDescription = null,
              tint = if (colors.isDark) Color.White else colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Made by Sharad Singh",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                  ),
                color = colors.textPrimary,
                modifier = Modifier.testTag("about_creator_text"),
              )
              Text(
                text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                style =
                  MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                  ),
                color = colors.textSecondary,
                modifier = Modifier.testTag("about_app_version_text"),
              )
            }
          }

          HorizontalDivider(color = colors.hairline.copy(alpha = 0.65f), thickness = 0.75.dp)

          Surface(
            shape = RoundedCornerShape(999.dp),
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.08f)
              else colors.canvas,
            border = BorderStroke(0.75.dp, colors.hairline),
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(enabled = !isCheckingForUpdate, onClick = onCheckForUpdates)
                .testTag("about_check_updates_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              if (isCheckingForUpdate) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = colors.accentBlue,
                )
              } else {
                Icon(
                  imageVector = SolarIcons.Linear.Refresh,
                  contentDescription = null,
                  tint = colors.accentBlue,
                  modifier = Modifier.size(17.dp),
                )
              }
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (isCheckingForUpdate) "Checking for Updates..." else "Check for Updates",
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                  ),
                color = colors.textPrimary,
              )
            }
          }

          if (!updateStatusText.isNullOrBlank()) {
            Text(
              text = updateStatusText,
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 12.sp,
                ),
              color = colors.textSecondary,
              modifier = Modifier.testTag("about_update_status_text"),
            )
          }
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceCard,
        border = BorderStroke(0.85.dp, colors.hairline),
        modifier = Modifier.fillMaxWidth().testTag("about_logs_card"),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { logsExpanded = !logsExpanded }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("about_logs_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.InfoCircle,
              contentDescription = null,
              tint = if (diagnosticEntries.isNotEmpty()) colors.accentBlue else colors.textSecondary,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Logs",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
              )
              Text(
                text =
                  if (diagnosticEntries.isEmpty()) "No plugin or sync logs recorded"
                  else "${diagnosticEntries.size} timestamped ${if (diagnosticEntries.size == 1) "entry" else "entries"}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
            Icon(
              imageVector = if (logsExpanded) SolarIcons.Linear.ChevronUp else SolarIcons.Linear.ChevronDown,
              contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs",
              tint = colors.textSecondary,
              modifier = Modifier.size(18.dp),
            )
          }

          AnimatedVisibility(
            visible = logsExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              HorizontalDivider(color = colors.hairline.copy(alpha = 0.7f))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    val dump =
                      diagnosticEntries.joinToString("\n") { entry ->
                        val ts = timeFormatter.format(Date(entry.timestampMs))
                        "[$ts] [${entry.category}] ${entry.sourceName}: ${entry.message}"
                      }.ifBlank { "No logs recorded." }
                    clipboardManager.setText(AnnotatedString(dump))
                    onShowMessage("Logs copied to clipboard")
                  },
                  enabled = diagnosticEntries.isNotEmpty(),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("about_copy_logs_button"),
                ) {
                  Text("Copy Logs", maxLines = 1)
                }
                OutlinedButton(
                  onClick = {
                    AddonDiagnosticsStore.clear()
                    onShowMessage("Logs cleared")
                  },
                  enabled = diagnosticEntries.isNotEmpty(),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("about_clear_logs_button"),
                ) {
                  Text("Clear Logs", maxLines = 1)
                }
              }

              if (diagnosticEntries.isEmpty()) {
                Text(
                  text = "No logs recorded yet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  modifier = Modifier.padding(vertical = 8.dp),
                )
              } else {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  diagnosticEntries.forEach { entry ->
                    val ts = timeFormatter.format(Date(entry.timestampMs))
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = "${entry.sourceName} · ${entry.category}",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = colors.textPrimary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        Text(
                          text = ts,
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                          ),
                          color = colors.textTertiary,
                        )
                      }
                      Text(
                        text = iosNormalizeDiagnosticText(entry.message),
                        style = MaterialTheme.typography.bodySmall.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontSize = 11.sp,
                          lineHeight = 15.sp,
                        ),
                        color = colors.textSecondary,
                      )
                    }
                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.35f))
                  }
                }
              }
            }
          }
        }
      }
    }

    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VistaBrandLockup(
          modifier = Modifier.testTag("about_footer_logo"),
        )
        Text(
          text = "All rights reserved to Sharad Singh",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textTertiary,
        )
      }
    }
  }
}

@Composable
private fun SegmentedChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color =
      when {
        selected -> colors.pillActiveBg
        colors.isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.06f)
      },
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = if (selected) colors.pillActiveFg else colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  val colors = NovaTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (colors.isDark) Color.White else colors.textPrimary,
        modifier = Modifier.size(21.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontSize = 15.5.sp,
              fontWeight = FontWeight.Normal,
            ),
          color = if (colors.isDark) Color.White else colors.textPrimary,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
        )
      }
    }
    Spacer(Modifier.width(8.dp))
    com.example.ui.components.VistaToggleSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun SettingsCard(
  title: String,
  content: @Composable () -> Unit,
) {
  val colors = NovaTheme.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    SettingsSectionHeader(title = title)
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = settingsGroupedCardColor(colors),
      shadowElevation = 0.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        content()
      }
    }
  }
}

@Composable
private fun EpgSourceCard(
  savedUrl: String,
  lastUpdatedMs: Long,
  epgState: EpgConnectionState,
  dateFormat: SimpleDateFormat,
  onSaveAndRefresh: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var urlInput by remember(savedUrl) { mutableStateOf(savedUrl) }
  val isLoading = epgState is EpgConnectionState.Loading

  SettingsCard(title = "EPG TV Guide (XMLTV)") {
    Text(
      text = "Add an XMLTV (.xml or .xml.gz) feed URL to show live program times and details in Guide.",
      style = MaterialTheme.typography.bodySmall,
      color = colors.textSecondary,
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
      value = urlInput,
      onValueChange = { urlInput = it },
      label = { Text("EPG XMLTV URL") },
      placeholder = { Text("https://example.com/epg.xml.gz") },
      singleLine = true,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedTextColor = colors.textPrimary,
          unfocusedTextColor = colors.textPrimary,
          focusedLabelColor = colors.accentBlue,
          unfocusedLabelColor = colors.textSecondary,
          focusedPlaceholderColor = colors.textTertiary,
          unfocusedPlaceholderColor = colors.textTertiary,
          focusedBorderColor = colors.accentBlue,
          unfocusedBorderColor = colors.buttonBorder,
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          cursorColor = colors.accentBlue,
        ),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(
          onDone = {
            keyboardController?.hide()
            focusManager.clearFocus()
          }
        ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("epg_xmltv_url_input"),
    )

    val statusText =
      when (epgState) {
        is EpgConnectionState.Loading -> epgState.message
        is EpgConnectionState.Connected ->
          "Synced ${epgState.programCount} programs across ${epgState.matchedChannels} channels"
        is EpgConnectionState.Error -> epgState.message
        EpgConnectionState.Idle ->
          if (lastUpdatedMs > 0L) "Last updated ${dateFormat.format(Date(lastUpdatedMs))}"
          else null
      }
    if (statusText != null) {
      Spacer(Modifier.height(8.dp))
      val statusColor =
        when (epgState) {
          is EpgConnectionState.Error -> colors.favoriteCoral
          is EpgConnectionState.Connected -> colors.onlineGreen
          else -> colors.textSecondary
        }
      Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = statusColor,
      )
    }

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val epgBtnFg = contrastingOnColor(colors.accentBlue)
      Button(
        onClick = {
          keyboardController?.hide()
          focusManager.clearFocus()
          onSaveAndRefresh(urlInput)
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = colors.accentBlue,
            contentColor = epgBtnFg,
          ),
        modifier = Modifier.weight(1f).testTag("epg_save_refresh_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = epgBtnFg,
          )
          Spacer(Modifier.width(8.dp))
        }
        Text("Save & Load EPG")
      }
      if (urlInput.isNotBlank()) {
        OutlinedButton(
          onClick = {
            urlInput = ""
            keyboardController?.hide()
            focusManager.clearFocus()
            onSaveAndRefresh("")
          },
          enabled = !isLoading,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("epg_clear_button"),
        ) {
          Text("Clear")
        }
      }
    }
  }
}

@Composable
private fun AddonSourcesCard(
  savedUrl: String,
  savedClownEnabled: Boolean,
  savedJioEnabled: Boolean,
  savedOnlySelected: Boolean,
  addonState: AddonConnectionState,
  onSaveAndRefresh: (url: String, clownEnabled: Boolean, jioEnabled: Boolean, onlySelected: Boolean) -> Unit,
) {
  val colors = NovaTheme.colors
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var urlInput by remember(savedUrl) { mutableStateOf(savedUrl) }
  var clownEnabled by remember(savedClownEnabled) { mutableStateOf(savedClownEnabled) }
  var jioEnabled by remember(savedJioEnabled) { mutableStateOf(savedJioEnabled) }
  var onlySelected by remember(savedOnlySelected) { mutableStateOf(savedOnlySelected) }
  var showPortalWebView by remember { mutableStateOf(false) }
  val isLoading = addonState is AddonConnectionState.Loading

  SettingsCard(title = "Addon Sources") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = SolarIcons.Linear.Puzzle,
        contentDescription = null,
        tint = if (colors.isDark) Color.White else colors.textPrimary,
        modifier = Modifier.size(21.dp),
      )
      Text(
        text = "Stremio & CNCVerse Bridge Manifest",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
      )
    }

    Spacer(Modifier.height(6.dp))
    Text(
      text = "Connect your Stremio or CNCVerse manifest.json URL.",
      style = MaterialTheme.typography.bodySmall,
      color = colors.textSecondary,
    )

    Spacer(Modifier.height(10.dp))
    val cncInputIsRawCs3 =
      remember(urlInput) { StremioAddonClient().isCloudStreamRepoUrl(urlInput) }
    OutlinedTextField(
      value = urlInput,
      onValueChange = { urlInput = it },
      label = { Text("Addon manifest.json URL") },
      placeholder = { Text("https://cncverse.dpdns.org/u/<profile>/manifest.json or http://192.168.x.x:7000") },
      isError = cncInputIsRawCs3,
      singleLine = true,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedTextColor = colors.textPrimary,
          unfocusedTextColor = colors.textPrimary,
          focusedLabelColor = colors.accentBlue,
          unfocusedLabelColor = colors.textSecondary,
          focusedPlaceholderColor = colors.textTertiary,
          unfocusedPlaceholderColor = colors.textTertiary,
          focusedBorderColor = colors.accentBlue,
          unfocusedBorderColor = colors.buttonBorder,
          errorBorderColor = Color(0xFFFF453A),
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          cursorColor = colors.accentBlue,
        ),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(
          onDone = {
            keyboardController?.hide()
            focusManager.clearFocus()
          }
        ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("addon_manifest_url_input"),
    )
    if (cncInputIsRawCs3) {
      Spacer(Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFF9F0A).copy(alpha = 0.14f),
        border = BorderStroke(0.85.dp, Color(0xFFFF9F0A).copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("cnc_manifest_cs3_warning"),
      ) {
        Text(
          text = "This looks like a raw CloudStream (.cs3) repo JSON URL. Load it via CNCVerse Bridge (local http://127.0.0.1 or http://192.168.x.x bridge) or Settings → CNCVerse & CloudStream (.cs3).",
          style = MaterialTheme.typography.bodySmall,
          color = if (colors.isDark) Color(0xFFFFD60A) else Color(0xFFB45309),
          modifier = Modifier.padding(11.dp),
        )
      }
    }

    Spacer(Modifier.height(12.dp))
    Text(
      text = "CNCVerse Provider Filter",
      style = MaterialTheme.typography.labelLarge,
      color = colors.textSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ProviderFilterChip(
        label = "Clown IPTV",
        selected = clownEnabled,
        onClick = { clownEnabled = !clownEnabled },
        modifier = Modifier.weight(1f).testTag("provider_chip_clown"),
      )
      ProviderFilterChip(
        label = "JioTVPlus",
        selected = jioEnabled,
        onClick = { jioEnabled = !jioEnabled },
        modifier = Modifier.weight(1f).testTag("provider_chip_jiotv"),
      )
    }

    Spacer(Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Only selected providers",
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary,
      )
      com.example.ui.components.VistaToggleSwitch(
        checked = onlySelected,
        onCheckedChange = { onlySelected = it },
        modifier = Modifier.testTag("switch_only_selected_providers"),
      )
    }

    Spacer(Modifier.height(10.dp))
    AddonStatusBanner(
      addonState = addonState,
      onOpenPortal = { showPortalWebView = true },
    )

    Spacer(Modifier.height(12.dp))
    OutlinedButton(
      onClick = {
        keyboardController?.hide()
        focusManager.clearFocus()
        showPortalWebView = true
      },
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, colors.buttonBorder),
      modifier = Modifier.fillMaxWidth().testTag("open_cncverse_portal_button"),
    ) {
      Icon(
        imageVector = SolarIcons.Linear.ExternalLink,
        contentDescription = null,
        tint = colors.accentBlue,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text("Configure CNCVerse Portal", color = colors.accentBlue)
    }

    Spacer(Modifier.height(8.dp))
    val addonBtnFg = contrastingOnColor(colors.accentBlue)
    Button(
      onClick = {
        keyboardController?.hide()
        focusManager.clearFocus()
        onSaveAndRefresh(urlInput, clownEnabled, jioEnabled, onlySelected)
      },
      enabled = !isLoading && urlInput.isNotBlank(),
      shape = RoundedCornerShape(14.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = colors.accentBlue,
          contentColor = addonBtnFg,
        ),
      modifier = Modifier.fillMaxWidth().testTag("addon_save_refresh_button"),
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(16.dp),
          strokeWidth = 2.dp,
          color = addonBtnFg,
        )
        Spacer(Modifier.width(8.dp))
        Text("Loading Addon…")
      } else {
        Icon(
          imageVector = SolarIcons.Linear.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Save & Refresh")
      }
    }
  }

  val outerTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val outerBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  if (showPortalWebView) {
    CncVersePortalDialog(
      initialUrl = CncVerseDefaults.DEFAULT_PORTAL_URL,
      outerTopInset = outerTopInset,
      outerBottomInset = outerBottomInset,
      onDismiss = { showPortalWebView = false },
      onProfileDetected = { manifestUrl ->
        urlInput = manifestUrl
        showPortalWebView = false
        onSaveAndRefresh(manifestUrl, clownEnabled, jioEnabled, onlySelected)
      },
    )
  }
}

@Composable
private fun ProviderFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color =
      when {
        selected -> colors.pillActiveBg
        colors.isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.06f)
      },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) colors.pillActiveFg else colors.textPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun AddonStatusBanner(
  addonState: AddonConnectionState,
  onOpenPortal: () -> Unit,
) {
  val colors = NovaTheme.colors
  when (addonState) {
    AddonConnectionState.Idle -> Unit
    is AddonConnectionState.Loading -> {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("addon_status_loading"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = colors.accentBlue,
          )
          Text(
            text = addonState.message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary,
          )
        }
      }
    }
    is AddonConnectionState.ProfileRequired -> {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.accentBlue.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("addon_status_profile_required"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.DangerTriangle,
              contentDescription = "Profile Required",
              tint = colors.accentBlue,
              modifier = Modifier.size(19.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Personal Profile URL Required (HTTP 403)",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accentBlue,
              )
              Text(
                text = addonState.message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
          Button(
            onClick = onOpenPortal,
            shape = RoundedCornerShape(10.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = colors.accentBlue,
                contentColor = contrastingOnColor(colors.accentBlue),
              ),
            modifier = Modifier.fillMaxWidth().testTag("profile_required_portal_cta"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.ExternalLink,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Open CNCVerse Portal & Auto-Connect")
          }
        }
      }
    }
    is AddonConnectionState.Connected -> {
      val context = LocalContext.current
      val imageLoader = remember(context) { NovaImageLoader.get(context) }
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.onlineGreen.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, colors.onlineGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("addon_status_connected"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (!addonState.logoUrl.isNullOrBlank()) {
            AddonProviderLogoBadge(
              logoUrl = addonState.logoUrl,
              name = addonState.addonName,
              imageLoader = imageLoader,
            )
          } else {
            Icon(
              imageVector = SolarIcons.Bold.CheckCircle,
              contentDescription = "Connected",
              tint = colors.onlineGreen,
              modifier = Modifier.size(19.dp),
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Connected · ${addonState.addonName} v${addonState.addonVersion}",
              style = MaterialTheme.typography.labelLarge,
              color = colors.textPrimary,
            )
            val detail =
              buildString {
                if (addonState.channelCount > 0) {
                  append("${addonState.channelCount} channels from ${addonState.catalogCount} catalogs")
                } else {
                  append("Cached metadata ready")
                }
                if (!addonState.note.isNullOrBlank()) {
                  append(" · ${addonState.note}")
                }
              }
            Text(
              text = detail,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
        }
      }
    }
    is AddonConnectionState.Error -> {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.favoriteCoral.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, colors.favoriteCoral.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("addon_status_error"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.DangerTriangle,
            contentDescription = "Error",
            tint = colors.favoriteCoral,
            modifier = Modifier.size(19.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Addon Connection Error",
              style = MaterialTheme.typography.labelLarge,
              color = colors.favoriteCoral,
            )
            Text(
              text = addonState.message,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CncVersePortalDialog(
  initialUrl: String,
  outerTopInset: Dp,
  outerBottomInset: Dp,
  onDismiss: () -> Unit,
  onProfileDetected: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  var detectedManifestUrl by remember { mutableStateOf<String?>(null) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var webViewReloadKey by remember { mutableIntStateOf(0) }

  val manifestRegex = remember { Regex("https?://[^/\"'\\s<>]+/u/([A-Za-z0-9_-]{4,})/manifest\\.json") }
  val pidRegex = remember { Regex("^[A-Za-z0-9_-]{4,}$") }
  val inspectPortalView: (WebView?) -> Unit = remember {
    { view: WebView? ->
      if (view != null && !rendererCrashed) {
        runCatching {
          view.evaluateJavascript(
            """
            (function() {
              try {
                var href = window.location.href || '';
                var pid = localStorage.getItem('stremio_profile_id') || '';
                var txt = (document.body && document.body.innerText) ? document.body.innerText : '';
                var html = (document.body && document.body.innerHTML) ? document.body.innerHTML : '';
                return href + '|||' + pid + '|||' + txt.slice(0, 6000) + '|||' + html.slice(0, 6000);
              } catch (e) {
                return '';
              }
            })()
            """.trimIndent()
          ) { raw ->
            if (!raw.isNullOrBlank() && raw != "null") {
              val cleaned =
                raw.trim().removeSurrounding("\"").replace("\\\"", "\"").replace("\\n", "\n")
              val parts = cleaned.split("|||")
              val href = parts.getOrNull(0).orEmpty()
              val pid = parts.getOrNull(1).orEmpty().trim()
              val bodyText = parts.getOrNull(2).orEmpty()
              val bodyHtml = parts.getOrNull(3).orEmpty()

              val directMatch =
                manifestRegex.find(href)?.value
                  ?: manifestRegex.find(bodyText)?.value
                  ?: manifestRegex.find(bodyHtml)?.value
              val resolved =
                when {
                  !directMatch.isNullOrBlank() -> directMatch
                  pidRegex.matches(pid) -> "https://cncverse.dpdns.org/u/$pid/manifest.json"
                  else -> null
                }
              if (!resolved.isNullOrBlank() && resolved != detectedManifestUrl) {
                detectedManifestUrl = resolved
              }
            }
          }
        }
      }
    }
  }

  LaunchedEffect(webViewRef, detectedManifestUrl, rendererCrashed) {
    while (detectedManifestUrl == null && !rendererCrashed) {
      inspectPortalView(webViewRef)
      delay(450)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    val dialogTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val dialogNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dialogImeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val effectiveTopPadding = maxOf(dialogTopInset, outerTopInset)
    val effectiveBottomPadding = maxOf(dialogNavBottom, dialogImeBottom, outerBottomInset)

    Surface(
      modifier =
        Modifier.fillMaxSize()
          .background(colors.canvas)
          .padding(top = effectiveTopPadding)
          .testTag("cncverse_portal_dialog"),
      color = colors.canvas,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Close portal",
              tint = colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "CNCVerse Portal",
              style = MaterialTheme.typography.titleMedium,
              color = colors.textPrimary,
            )
            Text(
              text =
                if (detectedManifestUrl != null) {
                  "Profile ready — tap Apply below to import channels"
                } else {
                  "Complete verification & enable JioTV+ / Clown IPTV"
                },
              style = MaterialTheme.typography.bodySmall,
              color = if (detectedManifestUrl != null) colors.onlineGreen else colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          if (rendererCrashed) {
            Column(
              modifier = Modifier.padding(horizontal = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.DangerTriangle,
                contentDescription = "Portal unavailable",
                tint = colors.accentBlue,
                modifier = Modifier.size(36.dp),
              )
              Text(
                text = "Portal view restarted",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
              )
              Text(
                text = "The browser renderer stopped unexpectedly. Tap below to reload the portal.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
              Button(
                onClick = {
                  rendererCrashed = false
                  webViewReloadKey += 1
                },
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = contrastingOnColor(colors.accentBlue),
                  ),
                modifier = Modifier.testTag("portal_reload_button"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Reload Portal")
              }
            }
          } else {
            androidx.compose.runtime.key(webViewReloadKey) {
              AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                  WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.userAgentString =
                      com.example.data.addon.StremioAddonClient.BROWSER_USER_AGENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                      setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient =
                      object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                          super.onPageFinished(view, url)
                          inspectPortalView(view)
                        }

                        override fun doUpdateVisitedHistory(
                          view: WebView?,
                          url: String?,
                          isReload: Boolean,
                        ) {
                          super.doUpdateVisitedHistory(view, url, isReload)
                          inspectPortalView(view)
                        }

                        override fun onRenderProcessGone(
                          view: WebView?,
                          detail: RenderProcessGoneDetail?,
                        ): Boolean {
                          if (webViewRef === view) {
                            webViewRef = null
                          }
                          rendererCrashed = true
                          runCatching {
                            (view?.parent as? android.view.ViewGroup)?.removeView(view)
                            view?.stopLoading()
                            view?.destroy()
                          }
                          return true
                        }
                      }
                    loadUrl(initialUrl)
                    webViewRef = this
                  }
                },
                onRelease = { view ->
                  if (webViewRef === view) {
                    webViewRef = null
                  }
                  runCatching {
                    view.stopLoading()
                    view.destroy()
                  }
                },
              )
            }
          }
        }

        Surface(
          color = colors.surfaceCard,
          border = BorderStroke(1.dp, colors.hairline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(
                  start = 16.dp,
                  end = 16.dp,
                  top = 12.dp,
                  bottom = effectiveBottomPadding + 18.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val foundUrl = detectedManifestUrl
            if (foundUrl != null) {
              Text(
                text = foundUrl,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onlineGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Button(
                onClick = { onProfileDetected(foundUrl) },
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = colors.onlineGreen,
                    contentColor = contrastingOnColor(colors.onlineGreen),
                  ),
                modifier = Modifier.fillMaxWidth().testTag("apply_portal_profile_button"),
              ) {
                Icon(
                  imageVector = SolarIcons.Bold.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Profile Ready · Apply & Load Channels")
              }
            } else {
              Text(
                text =
                  "1. Verify Turnstile / create profile  •  2. Select JioTV+ & Clown IPTV  •  3. Save profile to auto-detect your manifest link.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlaylistSourceCard(
  playlist: PlaylistSource,
  dateFormat: SimpleDateFormat,
  onToggleActive: (Boolean) -> Unit,
  onSync: () -> Unit,
  onDelete: () -> Unit,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = settingsGroupedCardColor(colors),
    shadowElevation = 0.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = playlist.name,
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${playlist.channelCount} channels • Synced ${dateFormat.format(Date(playlist.lastSyncedAt))}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
        )
        Text(
          text = playlist.manifestUrl,
          style = MaterialTheme.typography.labelSmall,
          color = colors.textTertiary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(onClick = onSync) {
        Icon(
          imageVector = SolarIcons.Linear.Refresh,
          contentDescription = "Sync ${playlist.name}",
          tint = colors.accentBlue,
          modifier = Modifier.size(20.dp),
        )
      }
      if (!playlist.isBuiltIn) {
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = SolarIcons.Linear.Trash,
            contentDescription = "Delete ${playlist.name}",
            tint = colors.favoriteCoral,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      com.example.ui.components.VistaToggleSwitch(
        checked = playlist.isActive,
        onCheckedChange = onToggleActive,
      )
    }
  }
}

@Composable
private fun ImportM3uDialog(
  onDismiss: () -> Unit,
  onImportUrl: (name: String, url: String) -> Unit,
  onImportRaw: (name: String, raw: String) -> Unit,
) {
  val colors = NovaTheme.colors
  var selectedTab by remember { mutableIntStateOf(0) }
  var name by remember { mutableStateOf("") }
  var url by remember { mutableStateOf("") }
  var rawText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surfaceCard,
    title = {
      Text(
        text = "Add M3U Manifest",
        style = MaterialTheme.typography.titleLarge,
        color = colors.textPrimary,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("M3U URL", "Paste Text", "Catalog").forEachIndexed { idx, label ->
            val active = selectedTab == idx
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { selectedTab = idx },
              shape = RoundedCornerShape(10.dp),
              color = if (active) colors.pillActiveBg else colors.surfaceElevated,
              border = BorderStroke(1.dp, if (active) colors.pillActiveBg else colors.buttonBorder),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = if (active) colors.pillActiveFg else colors.textPrimary,
                )
              }
            }
          }
        }

        val m3uFieldColors =
          OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = colors.accentBlue,
            unfocusedLabelColor = colors.textSecondary,
            focusedBorderColor = colors.accentBlue,
            unfocusedBorderColor = colors.buttonBorder,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            cursorColor = colors.accentBlue,
          )
        when (selectedTab) {
          0 -> {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Playlist Name") },
              singleLine = true,
              colors = m3uFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = url,
              onValueChange = { url = it },
              label = { Text("https://.../playlist.m3u") },
              singleLine = true,
              colors = m3uFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("m3u_url_input"),
            )
          }
          1 -> {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Playlist Name") },
              singleLine = true,
              colors = m3uFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = rawText,
              onValueChange = { rawText = it },
              label = { Text("#EXTM3U\n#EXTINF:-1,Channel\nhttps://...") },
              minLines = 4,
              maxLines = 6,
              colors = m3uFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          2 -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              DefaultManifestCatalog.publicManifestPresets.forEach { preset ->
                Surface(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .clickable { onImportUrl(preset.title, preset.url) },
                  shape = RoundedCornerShape(12.dp),
                  color = colors.surfaceElevated,
                  border = BorderStroke(0.75.dp, colors.buttonBorder),
                ) {
                  Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                      text = preset.title,
                      style = MaterialTheme.typography.titleSmall,
                      color = colors.textPrimary,
                    )
                    Text(
                      text = preset.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.textSecondary,
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (selectedTab != 2) {
        TextButton(
          onClick = {
            if (selectedTab == 0 && url.isNotBlank()) {
              onImportUrl(name.ifBlank { "Custom M3U" }, url)
            } else if (selectedTab == 1 && rawText.isNotBlank()) {
              onImportRaw(name.ifBlank { "Pasted M3U" }, rawText)
            }
          }
        ) {
          Text("Parse & Cache", color = colors.accentBlue)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = colors.textSecondary)
      }
    },
  )
}
