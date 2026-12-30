package com.example

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.data.addon.IntroDbClient
import com.example.data.addon.IntroDbSegment
import com.example.data.addon.IntroDbSegmentType
import com.example.data.addon.IntroDbSegments
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StremioVideo
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.vodContentKey
import com.example.data.stream.SourceHealth
import com.example.data.stream.StreamCoordinator
import com.example.data.model.AudioTrackOption
import com.example.data.model.HomeHeroStyle
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoTrackOption
import com.example.ui.components.FloatingBottomNavBar
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.InAppFloatingPipPlayer
import com.example.ui.components.LocalBackdropBlurState
import com.example.ui.components.LocalCycleProfile
import com.example.ui.components.LocalOpenAddProfileFlow
import com.example.ui.components.LocalOpenProfileSwitcher
import com.example.ui.components.LocalProfileSlotCount
import com.example.ui.components.LocalUserProfile
import com.example.ui.components.MoreNavBottomSheet
import com.example.data.update.AppUpdateManager
import com.example.data.update.AppUpdateUiState
import com.example.ui.components.ProfileSwitcherDialog
import com.example.ui.components.UpdateAvailableModalOverlay
import com.example.ui.components.WhatsNewModalOverlay
import com.example.ui.components.backdropBlurSource
import com.example.ui.components.rememberBackdropBlurState
import com.example.ui.player.LiveTvPlayerOverlay
import com.example.ui.player.StreamPlaybackController
import com.example.ui.screens.CastDetailOverlay
import com.example.ui.screens.CloudStreamCatalogBrowserOverlay
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.OnboardingFlow
import com.example.ui.screens.ProfileChooserScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TmdbEntityBrowserOverlay
import com.example.ui.screens.VodDetailOverlay
import com.example.ui.screens.WatchScreen
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.NovaTvTheme
import com.example.ui.theme.vistaStringsFor
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.VodDetailState
import com.example.ui.viewmodel.VodViewModel
import com.example.ui.viewmodel.formatVideoResolution
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

  private val viewModel: MainViewModel by viewModels()
  private val vodViewModel: VodViewModel by viewModels()
  private var activePlayerRef: ExoPlayer? = null
  private val inPipModeFlow = MutableStateFlow(false)
  private var enteredPipSession = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    com.example.data.AppDns.init(applicationContext)
    com.example.data.AppDns.registerResetHook("sources_cache") {
      com.example.data.stream.SourceHealth.clearCooldowns()
      com.example.data.stream.StreamCoordinator.clearCache()
    }
    val startupSnapshot = com.example.data.local.StartupProfileCache.load(this)
    com.example.data.addon.CloudStreamPluginManager.attachActivity(this)
    com.lagradost.cloudstream3.plugins.RepositoryManager.onRepoAdded = { repoUrl ->
      viewModel.addCloudStreamRepo(repoUrl)
    }
    lifecycleScope.launch(Dispatchers.IO) {
      runCatching { com.example.cs.CsHost.get(applicationContext).ensureLoaded() }
    }
    runCatching {
      enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      )
    }
    runCatching {
      window.statusBarColor = android.graphics.Color.TRANSPARENT
      window.navigationBarColor = android.graphics.Color.TRANSPARENT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
        window.attributes =
          window.attributes.apply {
            layoutInDisplayCutoutMode =
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
          }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
      }
      WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
      }
    }
    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val effectiveThemeMode =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.themeMode?.let {
            runCatching { com.example.data.model.ThemeMode.valueOf(it) }.getOrNull()
          } ?: uiState.preferences.themeMode
        } else {
          uiState.preferences.themeMode
        }
      val effectiveAccentColor =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.accentColor?.let {
            runCatching { com.example.data.model.AccentColorOption.valueOf(it) }.getOrNull()
          } ?: uiState.preferences.accentColor
        } else {
          uiState.preferences.accentColor
        }
      val effectiveCustomHue =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.customAccentHue ?: uiState.preferences.customAccentHue
        } else {
          uiState.preferences.customAccentHue
        }
      val effectiveCustomHex =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.customAccentHex
        } else {
          uiState.preferences.customAccentHex
        }
      val effectiveUseGradientBg =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.useGradientBackground ?: uiState.preferences.useGradientBackground
        } else {
          uiState.preferences.useGradientBackground
        }
      val effectiveStartupHeroStyle =
        if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
          startupSnapshot.homeHeroStyle?.let {
            runCatching { com.example.data.model.HomeHeroStyle.valueOf(it) }.getOrNull()
          }
        } else {
          null
        }
      NovaTvTheme(
        themeMode = effectiveThemeMode,
        accentColor = effectiveAccentColor,
        customAccentHue = effectiveCustomHue,
        customAccentHex = effectiveCustomHex,
        useGradientBackground = effectiveUseGradientBg,
      ) {
        val baseDensity = LocalDensity.current
        val rawUiScale =
          if (!uiState.preferencesReady && startupSnapshot.hasAppearance) {
            startupSnapshot.uiScale ?: uiState.preferences.uiScale
          } else {
            uiState.preferences.uiScale
          }
        val uiScale = rawUiScale.coerceIn(0.85f, 1.22f)
        val scaledDensity =
          remember(baseDensity, uiScale) {
            Density(
              density = baseDensity.density * uiScale,
              fontScale = baseDensity.fontScale,
            )
          }
        val activeRankingSkin =
          remember(uiState.preferences.customRankingSkins, uiState.preferences.activeRankingSkinId) {
            val activeId = uiState.preferences.activeRankingSkinId
            if (activeId.isNullOrBlank()) null
            else uiState.preferences.customRankingSkins.firstOrNull { it.id == activeId }
          }
        CompositionLocalProvider(
          LocalDensity provides scaledDensity,
          LocalUserProfile provides uiState.preferences.userProfile,
          LocalVistaStrings provides vistaStringsFor(uiState.preferences.userProfile?.languageCode),
          com.example.ui.components.LocalActiveRankingSkin provides activeRankingSkin,
        ) {
          val activityPipMode by inPipModeFlow.collectAsStateWithLifecycle()
          var showStartupProfileChooser by rememberSaveable { mutableStateOf(true) }
          var showFullPageAddProfile by rememberSaveable { mutableStateOf(false) }
          val vodStateSnapshot by vodViewModel.state.collectAsStateWithLifecycle()
          val seedPosters =
            remember(vodStateSnapshot.trendingMovies, vodStateSnapshot.trendingSeries) {
              (vodStateSnapshot.trendingMovies + vodStateSnapshot.trendingSeries)
                .mapNotNull { it.poster }
            }

          LaunchedEffect(Unit) {
            com.example.data.local.StartupCacheMaintenance.ensureCacheVersionOnIo(applicationContext)
            vodViewModel.loadHomeFeedCache(applicationContext)
          }

          val effectiveSlots =
            if (uiState.preferencesReady) uiState.preferences.profileSlots
            else startupSnapshot.slots
          val effectiveOnboardingComplete =
            if (uiState.preferencesReady) uiState.preferences.onboardingComplete
            else startupSnapshot.onboardingComplete
          val effectiveActiveSlotId =
            if (uiState.preferencesReady) uiState.preferences.activeProfileSlotId
            else startupSnapshot.activeProfileSlotId

          when {
            !uiState.preferencesReady && effectiveSlots.isEmpty() -> {
              // Instant lightweight branded splash frame — never a dead black screen.
              com.example.ui.components.VistaTvSplashScreen(
                accentColor = NovaTheme.colors.accentBlue,
              )
            }
            uiState.preferencesReady && !effectiveOnboardingComplete -> {
              LaunchedEffect(Unit) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
              }
              OnboardingFlow(
                initialProfile = uiState.preferences.userProfile,
                posterUrls = seedPosters,
                onCompleteOnboarding = { profile ->
                  vodViewModel.applyPreferredWatchCategoryFromInterests(
                    interests = profile.contentInterests,
                    force = true,
                  )
                  showStartupProfileChooser = false
                  viewModel.completeOnboarding(profile)
                },
                onSkipOnboarding = {
                  showStartupProfileChooser = false
                  viewModel.skipOnboarding()
                },
                onRestoreVaultJson = viewModel::restoreVaultBackupJson,
              )
            }
            showFullPageAddProfile -> {
              LaunchedEffect(Unit) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
              }
              OnboardingFlow(
                initialProfile = null,
                posterUrls = seedPosters,
                isAddingProfile = true,
                onCompleteOnboarding = { newProfile ->
                  vodViewModel.applyPreferredWatchCategoryFromInterests(
                    interests = newProfile.contentInterests,
                    force = true,
                  )
                  viewModel.createNewProfileSlot(newProfile)
                  showFullPageAddProfile = false
                  showStartupProfileChooser = false
                },
                onSkipOnboarding = { showFullPageAddProfile = false },
                onCancel = { showFullPageAddProfile = false },
                onRestoreVaultJson = viewModel::restoreVaultBackupJson,
              )
            }
            showStartupProfileChooser && effectiveSlots.isNotEmpty() -> {
              LaunchedEffect(Unit) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
              }
              ProfileChooserScreen(
                profileSlots = effectiveSlots,
                onSelectProfile = { slotId ->
                  if (slotId != effectiveActiveSlotId) {
                    viewModel.switchProfileSlot(slotId)
                  }
                  showStartupProfileChooser = false
                },
                onAddProfile = {
                  showFullPageAddProfile = true
                },
              )
            }
            else -> {
              CompositionLocalProvider(
                LocalOpenAddProfileFlow provides { showFullPageAddProfile = true },
                LocalCycleProfile provides viewModel::cycleProfileSlot,
                LocalProfileSlotCount provides effectiveSlots.size.coerceAtLeast(1),
                com.example.ui.screens.LocalStartupHomeHeroStyle provides effectiveStartupHeroStyle,
              ) {
                NovaTvRoot(
                  viewModel = viewModel,
                  vodViewModel = vodViewModel,
                  activityInPipMode = activityPipMode,
                  onRequestPip = { triggerPipMode() },
                  onPlayerAttached = { player -> activePlayerRef = player },
                )
              }
            }
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val inSystemPip =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
    inPipModeFlow.value = inSystemPip
    if (!inSystemPip && enteredPipSession && viewModel.uiState.value.player.activeChannel != null) {
      enteredPipSession = false
      viewModel.setPlayerExpanded(true)
    }
  }

  override fun onResume() {
    super.onResume()
    com.example.data.addon.CloudStreamPluginManager.attachActivity(this)
    com.lagradost.cloudstream3.CommonActivity.setActivityInstance(this)
    val inSystemPip =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
    val wasPip = inPipModeFlow.value || enteredPipSession
    inPipModeFlow.value = inSystemPip
    if (!inSystemPip && wasPip && viewModel.uiState.value.player.activeChannel != null) {
      enteredPipSession = false
      viewModel.setPlayerExpanded(true)
    }
  }

  override fun onPause() {
    super.onPause()
    if (com.lagradost.cloudstream3.CommonActivity.activity === this) {
      com.lagradost.cloudstream3.CommonActivity.setActivityInstance(null)
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    val wasPip = inPipModeFlow.value || enteredPipSession
    inPipModeFlow.value = isInPictureInPictureMode
    if (isInPictureInPictureMode) {
      enteredPipSession = true
    } else if (wasPip) {
      // On Android 11 / XOS, pressing X emits onPictureInPictureModeChanged(false) while STOPPED/CREATED,
      // while expanding PiP back to app stays STARTED/RESUMED.
      val isReturningToApp = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
      if (isReturningToApp && viewModel.uiState.value.player.activeChannel != null) {
        enteredPipSession = false
        viewModel.setPlayerExpanded(true)
      }
    }
  }

  override fun onStop() {
    super.onStop()
    val inSystemPip =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
    if (!inSystemPip && !isChangingConfigurations) {
      activePlayerRef?.let { player ->
        player.playWhenReady = false
        player.pause()
        if (isFinishing) {
          player.stop()
          player.clearMediaItems()
        }
      }
      viewModel.setPlayingState(false)
    }
  }

  override fun onDestroy() {
    com.example.data.addon.CloudStreamPluginManager.detachActivity(this)
    if (!isChangingConfigurations) {
      activePlayerRef?.let { player ->
        player.stop()
        player.clearMediaItems()
        player.release()
      }
      activePlayerRef = null
    }
    super.onDestroy()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    val inSystemPip =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
    val playerState = viewModel.uiState.value.player
    if (hasFocus && playerState.isExpanded && playerState.isFullscreen && !inSystemPip) {
      runCatching {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (viewModel.shouldEnterPipOnLeave()) {
      triggerPipMode()
    }
  }

  private fun triggerPipMode() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
      val params =
        PictureInPictureParams.Builder()
          .setAspectRatio(Rational(16, 9))
          .build()
      enteredPipSession = true
      viewModel.setPlayerExpanded(true)
      val entered = runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
      if (!entered) {
        enteredPipSession = false
      }
    }
  }
}

@Composable
fun rememberIsInPipMode(): Boolean {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val activity = LocalContext.current.findActivity() ?: return false
    var pipMode by remember { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
      val observer =
        Consumer<PictureInPictureModeChangedInfo> { info ->
          pipMode = info.isInPictureInPictureMode
        }
      activity.addOnPictureInPictureModeChangedListener(observer)
      onDispose { activity.removeOnPictureInPictureModeChangedListener(observer) }
    }
    return pipMode
  }
  return false
}

private tailrec fun Context.findActivity(): ComponentActivity? =
  when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

private fun audioCodecTag(sampleMimeType: String?): String? =
  when (sampleMimeType?.lowercase()) {
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_AC3 -> "AC-3"
    MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3"
    MimeTypes.AUDIO_TRUEHD -> "TrueHD"
    MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_MPEG_L1, MimeTypes.AUDIO_MPEG_L2 -> "MP3"
    MimeTypes.AUDIO_RAW -> "PCM"
    else -> null
  }

private fun audioChannelTag(channelCount: Int): String? =
  when (channelCount) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    in 3..16 -> "${channelCount}ch"
    else -> null
  }

private fun extractAudioTracks(tracks: Tracks): List<AudioTrackOption> {
  val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
  val result = mutableListOf<AudioTrackOption>()
  audioGroups.forEachIndexed { gIdx, group ->
    for (tIdx in 0 until group.length) {
      val format = group.getTrackFormat(tIdx)
      val supported = group.isTrackSupported(tIdx)
      val langCode = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
      val displayLang =
        langCode
          ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()) }
          ?.takeIf { it.isNotBlank() && !it.equals(C.LANGUAGE_UNDETERMINED, ignoreCase = true) }
      val codec = audioCodecTag(format.sampleMimeType)
      val channels = audioChannelTag(format.channelCount)
      val label =
        listOfNotNull(
            format.label?.takeIf { it.isNotBlank() },
            displayLang,
            channels,
          )
          .distinctBy { it.lowercase() }
          .joinToString(" · ")
          .ifBlank {
            listOfNotNull("Audio ${result.size + 1}", channels).joinToString(" · ")
          }
      val codecSummary = listOfNotNull(codec, channels).distinct().joinToString(" · ").ifBlank { null }
      val id = "$gIdx:$tIdx:${format.id ?: format.language ?: ""}:${format.sampleMimeType ?: ""}"
      result.add(
        AudioTrackOption(
          id = id,
          label = label,
          language = langCode,
          groupIndex = gIdx,
          trackIndex = tIdx,
          isSelected = group.isTrackSelected(tIdx),
          isSupported = supported,
          codecLabel = codecSummary,
        )
      )
    }
  }
  return result
}

private fun extractSubtitleTracks(tracks: Tracks): List<SubtitleTrackOption> {
  val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
  val result = mutableListOf<SubtitleTrackOption>()
  textGroups.forEachIndexed { gIdx, group ->
    for (tIdx in 0 until group.length) {
      val format = group.getTrackFormat(tIdx)
      val supported = group.isTrackSupported(tIdx)
      val langCode = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
      val displayLang =
        langCode
          ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()) }
          ?.takeIf { it.isNotBlank() && !it.equals(C.LANGUAGE_UNDETERMINED, ignoreCase = true) }
      val label =
        listOfNotNull(format.label?.takeIf { it.isNotBlank() }, displayLang)
          .distinctBy { it.lowercase() }
          .joinToString(" · ")
          .ifBlank { "Subtitle ${result.size + 1}" }
      val id = "txt:$gIdx:$tIdx:${format.id ?: format.language ?: ""}"
      result.add(
        SubtitleTrackOption(
          id = id,
          label = label,
          language = langCode,
          groupIndex = gIdx,
          trackIndex = tIdx,
          isSelected = group.isTrackSelected(tIdx),
          isSupported = supported,
          isExternal = false,
        )
      )
    }
  }
  return result
}

private fun extractVideoTracks(tracks: Tracks): List<VideoTrackOption> {
  val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
  if (videoGroups.isEmpty()) return emptyList()
  val candidates = mutableListOf<VideoTrackOption>()
  videoGroups.forEachIndexed { gIdx, group ->
    for (tIdx in 0 until group.length) {
      val format = group.getTrackFormat(tIdx)
      val height = format.height
      val supported = group.isTrackSupported(tIdx)
      if (height > 0 && supported) {
        val baseRes = formatVideoResolution(height) ?: "${height}p"
        val label = if (height >= 2160) "2160p (4K)" else baseRes
        val id = "$gIdx:$tIdx:${height}:${format.bitrate}"
        candidates.add(
          VideoTrackOption(
            id = id,
            label = label,
            height = height,
            bitrate = format.bitrate,
            groupIndex = gIdx,
            trackIndex = tIdx,
            isSelected = group.isTrackSelected(tIdx),
            isSupported = supported,
          )
        )
      }
    }
  }
  return candidates
    .groupBy { it.height }
    .values
    .mapNotNull { byHeight ->
      byHeight.firstOrNull { it.isSelected } ?: byHeight.maxByOrNull { it.bitrate }
    }
    .sortedByDescending { it.height }
}

@OptIn(UnstableApi::class)
@Composable
fun NovaTvRoot(
  viewModel: MainViewModel,
  vodViewModel: VodViewModel,
  activityInPipMode: Boolean = false,
  onRequestPip: () -> Unit,
  onPlayerAttached: (ExoPlayer?) -> Unit = {},
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val vodState by vodViewModel.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  val lifecycleOwner = LocalLifecycleOwner.current
  val updateScope = rememberCoroutineScope()
  val appUpdateManager = remember(context) { AppUpdateManager(context) }
  val updateState by appUpdateManager.state.collectAsStateWithLifecycle()
  val updateSettingsStatus by appUpdateManager.settingsStatus.collectAsStateWithLifecycle()
  val whatsNewState by appUpdateManager.whatsNew.collectAsStateWithLifecycle()
  LaunchedEffect(appUpdateManager) {
    // Wait until the first frame is drawn and initial UI settles before reading update prefs or hitting npoint.io.
    androidx.compose.runtime.withFrameNanos { }
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      appUpdateManager.checkWhatsNewOnLaunch()
    }
    kotlinx.coroutines.delay(1_500L)
    appUpdateManager.checkForUpdates(isManual = false)
  }
  DisposableEffect(lifecycleOwner, appUpdateManager) {
    val observer =
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) {
          appUpdateManager.refreshInstallPermissionState()
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  val listenerPipMode = rememberIsInPipMode()
  val inPipMode = activityInPipMode || listenerPipMode
  val snackbarHostState = remember { SnackbarHostState() }
  val dockBlurState = rememberBackdropBlurState()
  val tabStateHolder = rememberSaveableStateHolder()
  var userSelectedAudioOverride by remember { mutableStateOf(false) }

  // Lazy ExoPlayer creation: initialized only when playback is requested so cold launch is instant
  // without loading Jellyfin FFmpeg JNI + MediaCodecList IPC on the main thread.
  var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

  fun getOrCreateExoPlayer(): ExoPlayer {
    exoPlayer?.let { return it }
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    val maxMemBudgetBytes =
      minOf((Runtime.getRuntime().maxMemory() / 3L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), 200 * 1024 * 1024)
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(30_000, 90_000, 1_500, 5_000)
        .setTargetBufferBytes(maxMemBudgetBytes)
        .setPrioritizeTimeOverSizeThresholds(false)
        .setBackBuffer(30_000, true)
        .build()
    val renderersFactory =
      object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink =
          DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(false)
            .build()
      }
        .setEnableDecoderFallback(true)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
    val offloadDisabled =
      TrackSelectionParameters.AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(
          TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        )
        .build()
    val trackSelector =
      DefaultTrackSelector(context).apply {
        parameters =
          buildUponParameters()
            .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true)
            .setAllowVideoMixedMimeTypeAdaptiveness(true)
            .setAllowAudioMixedMimeTypeAdaptiveness(true)
            .setConstrainAudioChannelCountToDeviceCapabilities(true)
            .setExceedAudioConstraintsIfNecessary(true)
            .setExceedRendererCapabilitiesIfNecessary(false)
            .setViewportSizeToPhysicalDisplaySize(context, true)
            .setAudioOffloadPreferences(offloadDisabled)
            .setAllowMultipleAdaptiveSelections(true)
            .build()
      }
    return ExoPlayer.Builder(context, renderersFactory)
      .setTrackSelector(trackSelector)
      .setAudioAttributes(audioAttrs, /* handleAudioFocus= */ true)
      .setHandleAudioBecomingNoisy(true)
      .setLoadControl(loadControl)
      .build()
      .apply {
        playWhenReady = true
        volume = 1f
        setSeekParameters(SeekParameters.CLOSEST_SYNC)
      }
      .also { created -> exoPlayer = created }
  }

  fun isHardwareFriendlyStereoMime(mime: String?): Boolean =
    when (mime?.lowercase()) {
      MimeTypes.AUDIO_AAC,
      MimeTypes.AUDIO_MPEG,
      MimeTypes.AUDIO_MPEG_L1,
      MimeTypes.AUDIO_MPEG_L2,
      MimeTypes.AUDIO_OPUS,
      MimeTypes.AUDIO_VORBIS,
      MimeTypes.AUDIO_RAW,
      MimeTypes.AUDIO_FLAC -> true
      else -> false
    }

  fun ensureBestAudioTrackIfNeeded(player: ExoPlayer, tracks: Tracks) {
    if (userSelectedAudioOverride) return
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    if (audioGroups.isEmpty()) return

    var hasSelected = false
    var selectedIsUnsupported = false
    var selectedIsHeavySurround = false
    data class Candidate(val groupIdx: Int, val trackIdx: Int, val score: Int)
    val candidates = mutableListOf<Candidate>()

    audioGroups.forEachIndexed { gIdx, group ->
      for (tIdx in 0 until group.length) {
        val format = group.getTrackFormat(tIdx)
        val supported = group.isTrackSupported(tIdx)
        val stereo = format.channelCount in 1..2
        val friendly = isHardwareFriendlyStereoMime(format.sampleMimeType)
        if (group.isTrackSelected(tIdx)) {
          hasSelected = true
          if (!supported) selectedIsUnsupported = true
          if (!stereo || !friendly) selectedIsHeavySurround = true
        }
        if (supported) {
          val score =
            (if (stereo) 4 else 1) +
              (if (friendly) 3 else 0) +
              (if (format.sampleMimeType.equals(MimeTypes.AUDIO_AAC, ignoreCase = true)) 1 else 0)
          candidates.add(Candidate(gIdx, tIdx, score))
        }
      }
    }

    if (candidates.isEmpty()) return
    val best = candidates.maxByOrNull { it.score } ?: return
    if (!hasSelected || selectedIsUnsupported || (selectedIsHeavySurround && best.score >= 7)) {
      val group = audioGroups.getOrNull(best.groupIdx) ?: return
      if (!group.isTrackSelected(best.trackIdx)) {
        player.trackSelectionParameters =
          player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, best.trackIdx))
            .build()
      }
    }
  }

  val vodPositionState = remember { mutableLongStateOf(0L) }
  val vodDurationState = remember { mutableLongStateOf(0L) }
  var lastRequestedSeekTargetMs by remember { mutableStateOf<Long?>(null) }
  var lastRequestedSeekAtMs by remember { mutableLongStateOf(0L) }
  var lastRequestedSeekPrePosMs by remember { mutableLongStateOf(0L) }
  var seekSnapBackCount by remember { mutableIntStateOf(0) }
  var lastSnapBackStreamUrl by remember { mutableStateOf<String?>(null) }
  var lastLoadedChannelId by remember { mutableStateOf<String?>(null) }
  var lastLoadedStreamUrl by remember { mutableStateOf<String?>(null) }
  var pendingResumePositionMs by remember { mutableStateOf<Long?>(null) }
  var pendingResumePlayWhenReady by remember { mutableStateOf(true) }
  var upNextAttemptActive by remember { mutableStateOf(false) }
  var openPlayerSourcesToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
  var streamReadyForCurrentAttempt by remember { mutableStateOf(false) }
  var sameStreamRetried by remember { mutableIntStateOf(0) }
  var healthAwardedForUrl by remember { mutableStateOf<String?>(null) }
  var bufferingAfterReadySinceMs by remember { mutableLongStateOf(0L) }
  val failedStreamUrls = remember { androidx.compose.runtime.mutableStateListOf<String>() }

  fun currentStreamAddonKey(): String {
    val pState = viewModel.uiState.value.player
    val active = pState.resolvedStreams.getOrNull(pState.selectedStreamIndex)
    return active?.addonKey?.takeIf { it.isNotBlank() }
      ?: pState.activeContinueWatching?.providerName?.takeIf { it.isNotBlank() }
      ?: active?.label?.takeIf { it.isNotBlank() }
      ?: ""
  }

  fun isTransientPlaybackError(error: PlaybackException): Boolean {
    val httpCode =
      (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
    if (httpCode != null) {
      return httpCode in setOf(429, 500, 502, 503, 504)
    }
    return error.errorCode in setOf(
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
      PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
      PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
      PlaybackException.ERROR_CODE_TIMEOUT,
    )
  }

  fun triggerFailover(reasonMessage: String, markBad: Boolean = true) {
    val pState = viewModel.uiState.value.player
    val failingUrl = pState.activeStreamUrl
    val addonKey = currentStreamAddonKey()
    if (addonKey.isNotBlank()) {
      SourceHealth.recordPlayback(addonKey, ok = false)
    }
    if (!failingUrl.isNullOrBlank()) {
      if (markBad) SourceHealth.markBadUrl(failingUrl)
      if (failingUrl !in failedStreamUrls) {
        failedStreamUrls.add(failingUrl)
      }
    }
    if (pState.isVod && vodPositionState.longValue > 2_000L) {
      viewModel.updateActiveVodProgress(
        positionMs = vodPositionState.longValue,
        durationMs = vodDurationState.longValue,
      )
    }
    if (!viewModel.uiState.value.preferences.autoFailoverStreams && pState.isVod) {
      viewModel.showBanner(reasonMessage)
      viewModel.updatePlaybackStatus(isPlaying = false, isBuffering = false, error = reasonMessage)
      openPlayerSourcesToken += 1
      return
    }
    val hasBuiltinBackup = pState.selectedStreamIndex + 1 < pState.resolvedStreams.size
    if (!hasBuiltinBackup && pState.isVod) {
      val bgDetail = vodViewModel.state.value.activePlaybackDetail ?: vodViewModel.state.value.detail
      val bgStreams = bgDetail?.sourceResults.orEmpty().flatMap { r -> r.streams.map { it.stream } }
      val nextBg =
        bgStreams.firstOrNull {
          it.url.isNotBlank() && it.url !in failedStreamUrls && !SourceHealth.isBad(it.url)
        }
      if (nextBg != null) {
        viewModel.showBanner("$reasonMessage — trying ${nextBg.label}")
        val combined = (pState.resolvedStreams + bgStreams).distinctBy { it.url }
        viewModel.playResolvedVodStream(
          title = pState.activeChannel?.name ?: bgDetail?.item?.name.orEmpty(),
          subtitle = nextBg.subtitle.ifBlank { nextBg.label },
          posterUrl = pState.activeChannel?.logoUrl ?: bgDetail?.item?.poster,
          stream = nextBg,
          allStreams = combined,
          selectedIndex = combined.indexOfFirst { it.url == nextBg.url }.coerceAtLeast(0),
          continueWatching = pState.activeContinueWatching,
          vodSourceResults = bgDetail?.sourceResults.orEmpty(),
          isSeriesVod = pState.isSeriesVod,
          startPositionMs = vodPositionState.longValue.coerceAtLeast(pState.initialSeekPositionMs),
        )
        return
      }
      if (!pState.isDirectResumeAttempt) {
        viewModel.showBanner(reasonMessage)
        viewModel.updatePlaybackStatus(isPlaying = false, isBuffering = false, error = reasonMessage)
        openPlayerSourcesToken += 1
        return
      }
    }
    viewModel.handlePlaybackError(reasonMessage)
    if (upNextAttemptActive) {
      upNextAttemptActive = false
      openPlayerSourcesToken += 1
    }
  }

  DisposableEffect(exoPlayer) {
    val player = exoPlayer
    if (player == null) {
      onPlayerAttached(null)
      return@DisposableEffect onDispose {}
    }
    onPlayerAttached(player)
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          val buffering = playbackState == Player.STATE_BUFFERING
          val wantsPlay =
            player.isPlaying || (player.playWhenReady && playbackState != Player.STATE_ENDED)
          viewModel.updatePlaybackStatus(isPlaying = wantsPlay, isBuffering = buffering)
          if (playbackState == Player.STATE_READY) {
            bufferingAfterReadySinceMs = 0L
            pendingResumePositionMs?.let { resumePos ->
              if (resumePos > 0L) {
                player.seekTo(player.currentMediaItemIndex, resumePos)
                vodPositionState.longValue = resumePos
              }
              player.playWhenReady = pendingResumePlayWhenReady
              pendingResumePositionMs = null
              viewModel.clearInitialSeekPosition()
            }
            streamReadyForCurrentAttempt = true
            viewModel.markDirectResumeSucceeded()
            upNextAttemptActive = false
            ensureBestAudioTrackIfNeeded(player, player.currentTracks)
            viewModel.updatePlaybackMeta(
              isSeekable = player.isCurrentMediaItemSeekable,
              audioTracks = extractAudioTracks(player.currentTracks),
              videoTracks = extractVideoTracks(player.currentTracks),
            )
          } else if (playbackState == Player.STATE_BUFFERING && streamReadyForCurrentAttempt) {
            if (bufferingAfterReadySinceMs == 0L) {
              bufferingAfterReadySinceMs = android.os.SystemClock.elapsedRealtime()
            }
          } else {
            bufferingAfterReadySinceMs = 0L
          }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
          val buffering = player.playbackState == Player.STATE_BUFFERING
          val wantsPlay =
            isPlaying || (player.playWhenReady && player.playbackState != Player.STATE_ENDED)
          viewModel.updatePlaybackStatus(isPlaying = wantsPlay, isBuffering = buffering)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          val buffering = player.playbackState == Player.STATE_BUFFERING
          val wantsPlay = playWhenReady && player.playbackState != Player.STATE_ENDED
          viewModel.updatePlaybackStatus(isPlaying = wantsPlay, isBuffering = buffering)
        }

        override fun onTracksChanged(tracks: Tracks) {
          ensureBestAudioTrackIfNeeded(player, tracks)
          // Trigger 4: audio groups present but zero supported/decodable tracks on VOD -> failover
          val pStateAudio = viewModel.uiState.value.player
          if (pStateAudio.isVod && streamReadyForCurrentAttempt) {
            val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            if (audioGroups.isNotEmpty()) {
              val hasSupportedAudio =
                audioGroups.any { grp ->
                  (0 until grp.length).any { idx -> grp.isTrackSupported(idx) }
                }
              if (!hasSupportedAudio) {
                triggerFailover("No playable audio track — switching source", markBad = true)
                return
              }
            }
          }
          val extractedVideo = extractVideoTracks(tracks)
          val extractedSubs = extractSubtitleTracks(tracks)
          val prefSubLang = viewModel.uiState.value.preferences.subtitleStyle.preferredLanguage
          if (viewModel.uiState.value.player.selectedSubtitleTrackId == null && !prefSubLang.isNullOrBlank()) {
            val matched =
              extractedSubs.firstOrNull { sub ->
                sub.language.equals(prefSubLang, ignoreCase = true) ||
                  sub.label.equals(prefSubLang, ignoreCase = true)
              }
            if (matched != null) {
              val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
              val textGroup = textGroups.getOrNull(matched.groupIndex)
              if (textGroup != null && matched.trackIndex in 0 until textGroup.length) {
                player.trackSelectionParameters =
                  player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(textGroup.mediaTrackGroup, matched.trackIndex))
                    .build()
                viewModel.setSelectedSubtitleTrackId(matched.id)
              }
            }
          }
          viewModel.updatePlaybackMeta(
            isSeekable = player.isCurrentMediaItemSeekable,
            audioTracks = extractAudioTracks(tracks),
            videoTracks = extractedVideo,
            subtitleTracks = extractedSubs,
          )
          val chId = viewModel.uiState.value.player.activeChannel?.id
          if (chId != null) {
            val activeHeight =
              player.videoSize.height.takeIf { it > 0 }
                ?: extractedVideo.firstOrNull { it.isSelected }?.height
                ?: 0
            if (activeHeight > 0) {
              viewModel.setChannelResolution(chId, activeHeight)
            }
          }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
          viewModel.updatePlaybackMeta(
            isSeekable = player.isCurrentMediaItemSeekable,
            audioTracks = extractAudioTracks(player.currentTracks),
            videoTracks = extractVideoTracks(player.currentTracks),
            subtitleTracks = extractSubtitleTracks(player.currentTracks),
          )
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          viewModel.updatePlaybackMeta(
            isSeekable = player.isCurrentMediaItemSeekable,
            audioTracks = extractAudioTracks(player.currentTracks),
            videoTracks = extractVideoTracks(player.currentTracks),
            subtitleTracks = extractSubtitleTracks(player.currentTracks),
          )
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          val chId = viewModel.uiState.value.player.activeChannel?.id ?: return
          if (videoSize.height > 0) {
            viewModel.setChannelResolution(chId, videoSize.height)
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          // Trigger 3: Behind live window -> reset to default live edge (never failover Live TV as VOD)
          if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            player.seekToDefaultPosition()
            player.prepare()
            return
          }
          // Trigger 2: Transient error -> 1 retry on the same stream before failover
          if (isTransientPlaybackError(error) && sameStreamRetried < 1) {
            sameStreamRetried += 1
            player.prepare()
            player.playWhenReady = true
            return
          }
          val cause = error.cause
          val friendlyMessage =
            if (cause is HttpDataSource.InvalidResponseCodeException) {
              when (cause.responseCode) {
                502, 503, 504 ->
                  "Stream server is temporarily unavailable (HTTP ${cause.responseCode}). Try another source."
                else ->
                  "Cannot play this stream (HTTP ${cause.responseCode}). Try another source."
              }
            } else {
              "Cannot play this stream. Try another source."
            }
          // Trigger 1: Non-transient error or exhausted transient retry -> failover keeping position
          triggerFailover(friendlyMessage, markBad = true)
        }
      }
    player.addListener(listener)
    onDispose {
      onPlayerAttached(null)
      player.removeListener(listener)
      player.stop()
      player.release()
    }
  }

  // Playback position trackers declared above DisposableEffect for resume seek support

  fun handleUnseekableStream(url: String?) {
    if (url.isNullOrBlank()) {
      viewModel.showBanner("This file is unseekable")
      return
    }
    val addonKey = currentStreamAddonKey()
    if (addonKey.isNotBlank()) {
      SourceHealth.recordPlayback(addonKey, ok = false)
    }
    SourceHealth.markBadUrl(url)
    if (url !in failedStreamUrls) {
      failedStreamUrls.add(url)
    }
    val nextSeekableIndex = viewModel.markStreamUnseekable(url)
    seekSnapBackCount = 0
    lastRequestedSeekTargetMs = null
    lastSnapBackStreamUrl = null
    if (nextSeekableIndex != null) {
      viewModel.selectResolvedStream(nextSeekableIndex)
      viewModel.showBanner("This file is unseekable — switched to next source")
    }
  }

  fun seekToPosition(positionMs: Long) {
    val player = exoPlayer ?: return
    val currentCh = uiState.player.activeChannel
    val currentUrl = uiState.player.activeStreamUrl
    val isVodPlayback =
      uiState.player.isVod || currentCh?.playlistId == -1L || currentCh?.groupTitle == "VOD"
    val window = Timeline.Window()
    val timeline = player.currentTimeline
    val hasWindow = !timeline.isEmpty && player.currentMediaItemIndex < timeline.windowCount
    if (hasWindow) {
      timeline.getWindow(player.currentMediaItemIndex, window)
    }
    val windowSeekable = if (hasWindow) window.isSeekable else player.isCurrentMediaItemSeekable
    if (isVodPlayback && !player.isCurrentMediaItemLive && !player.isCurrentMediaItemSeekable && !windowSeekable) {
      handleUnseekableStream(currentUrl)
      return
    }
    val duration = player.duration
    val maxTarget =
      if (duration != C.TIME_UNSET && duration > 0L) {
        duration
      } else {
        positionMs.coerceAtLeast(0L)
      }
    val clamped = positionMs.coerceIn(0L, maxTarget)
    lastRequestedSeekPrePosMs = player.currentPosition.coerceAtLeast(0L)
    lastRequestedSeekTargetMs = clamped
    lastRequestedSeekAtMs = System.currentTimeMillis()
    if (lastSnapBackStreamUrl != currentUrl) {
      seekSnapBackCount = 0
      lastSnapBackStreamUrl = currentUrl
    }
    player.seekTo(player.currentMediaItemIndex, clamped)
    vodPositionState.longValue = clamped
  }

  fun seekRelative(deltaMs: Long) {
    val player = exoPlayer ?: return
    val currentCh = uiState.player.activeChannel
    val currentUrl = uiState.player.activeStreamUrl
    val isVodPlayback =
      uiState.player.isVod || currentCh?.playlistId == -1L || currentCh?.groupTitle == "VOD"
    val window = Timeline.Window()
    val timeline = player.currentTimeline
    val hasWindow = !timeline.isEmpty && player.currentMediaItemIndex < timeline.windowCount
    if (hasWindow) {
      timeline.getWindow(player.currentMediaItemIndex, window)
    }
    val windowSeekable = if (hasWindow) window.isSeekable else player.isCurrentMediaItemSeekable
    if (!player.isCurrentMediaItemSeekable && !windowSeekable) {
      if (isVodPlayback && !player.isCurrentMediaItemLive) {
        handleUnseekableStream(currentUrl)
      } else {
        viewModel.showBanner("This live stream does not support seeking")
      }
      return
    }
    val windowDuration =
      if (hasWindow && window.durationMs != C.TIME_UNSET && window.durationMs > 0L) {
        window.durationMs
      } else {
        player.duration
      }
    val currentPos = player.currentPosition.coerceAtLeast(0L)
    val rawTarget = (currentPos + deltaMs).coerceAtLeast(0L)
    val maxTarget =
      if (windowDuration != C.TIME_UNSET && windowDuration > 0L) {
        if (player.isCurrentMediaItemLive && windowDuration > 3_000L) {
          (windowDuration - 1_500L).coerceAtLeast(0L)
        } else {
          windowDuration
        }
      } else {
        rawTarget
      }
    val clamped = rawTarget.coerceIn(0L, maxTarget.coerceAtLeast(0L))
    lastRequestedSeekPrePosMs = currentPos
    lastRequestedSeekTargetMs = clamped
    lastRequestedSeekAtMs = System.currentTimeMillis()
    if (lastSnapBackStreamUrl != currentUrl) {
      seekSnapBackCount = 0
      lastSnapBackStreamUrl = currentUrl
    }
    player.seekTo(player.currentMediaItemIndex, clamped)
    vodPositionState.longValue = clamped
  }

  fun applyAudioTrack(track: AudioTrackOption?) {
    val player = exoPlayer ?: return
    userSelectedAudioOverride = track != null
    val builder =
      player.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
    if (track == null) {
      builder.setPreferredAudioLanguages()
    } else {
      val audioGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
      val audioGroup = audioGroups.getOrNull(track.groupIndex)
      if (audioGroup != null && track.trackIndex in 0 until audioGroup.length) {
        builder.setOverrideForType(
          TrackSelectionOverride(audioGroup.mediaTrackGroup, track.trackIndex)
        )
        builder.setPreferredAudioLanguages()
      } else if (!track.language.isNullOrBlank()) {
        builder.setPreferredAudioLanguage(track.language)
      }
    }
    player.trackSelectionParameters = builder.build()
    player.volume = 1f
    viewModel.setSelectedAudioTrackId(track?.id)
    val pState = viewModel.uiState.value.player
    val chosenLang = track?.language?.takeIf { it.isNotBlank() } ?: track?.label?.takeIf { it.isNotBlank() }
    if (pState.isVod && !chosenLang.isNullOrBlank()) {
      pState.activeContinueWatching?.let { cw ->
        if (pState.isSeriesVod) {
          viewModel.saveSeriesStreamPreference(seriesId = cw.id, audioLanguage = chosenLang)
        }
        viewModel.updateActiveVodProgress(
          positionMs = vodPositionState.longValue,
          durationMs = vodDurationState.longValue,
          audioLanguage = chosenLang,
        )
      }
    }
    viewModel.updatePlaybackMeta(
      isSeekable = player.isCurrentMediaItemSeekable,
      audioTracks = extractAudioTracks(player.currentTracks),
      videoTracks = extractVideoTracks(player.currentTracks),
      subtitleTracks = extractSubtitleTracks(player.currentTracks),
    )
  }

  fun applySubtitleTrack(track: SubtitleTrackOption?) {
    val player = exoPlayer ?: return
    val builder =
      player.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
    if (track == null) {
      builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
      viewModel.setSelectedSubtitleTrackId(null)
    } else if (track.isExternal) {
      // External .srt/.vtt cues render via the zero-reload client-side overlay in LiveTvPlayer.
      // Only disable native text rendering; never touch video track selection, URL, or position.
      builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
      viewModel.setSelectedSubtitleTrackId(track.id)
    } else {
      val textGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
      val textGroup = textGroups.getOrNull(track.groupIndex)
      if (textGroup != null && track.trackIndex in 0 until textGroup.length) {
        builder
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
          .setOverrideForType(TrackSelectionOverride(textGroup.mediaTrackGroup, track.trackIndex))
      }
      viewModel.setSelectedSubtitleTrackId(track.id)
    }
    player.trackSelectionParameters = builder.build()
    // Persist preferred & secondary preferred subtitle language across playback sessions
    val currentStyle = viewModel.uiState.value.preferences.subtitleStyle
    val nextLang = track?.language?.takeIf { it.isNotBlank() } ?: track?.label?.takeIf { it.isNotBlank() }
    val nextKey = nextLang?.let { com.example.ui.player.PlayerStartupSubtitles.normalizeSubtitleLanguageKey(it) }
    val prevKey = currentStyle.preferredLanguage?.let { com.example.ui.player.PlayerStartupSubtitles.normalizeSubtitleLanguageKey(it) }
    val nextSecondary =
      if (!nextLang.isNullOrBlank() && !currentStyle.preferredLanguage.isNullOrBlank() && nextKey != prevKey) {
        currentStyle.preferredLanguage
      } else {
        currentStyle.secondaryPreferredLanguage
      }
    viewModel.updateSubtitleStyle(
      currentStyle.copy(
        preferredLanguage = nextLang,
        secondaryPreferredLanguage = nextSecondary,
      )
    )
  }

  /**
   * Registers a client-side parsed external subtitle (addon or local SRT/VTT) and activates it
   * via the zero-reload overlay path — preserving exact playback position, playWhenReady,
   * active stream URL, and active video resolution track with ZERO player reload or buffering.
   */
  fun registerExternalSubtitle(track: SubtitleTrackOption) {
    val extTrack = track.copy(isExternal = true)
    viewModel.upsertExternalSubtitleTrack(extTrack, selectImmediately = true)
    applySubtitleTrack(extTrack)
  }

  fun attachExternalSubtitle(
    uri: Uri,
    label: String,
    language: String?,
    isVtt: Boolean,
    sourceLabel: String,
    trackId: String,
  ) {
    val player = exoPlayer ?: return
    val pState = viewModel.uiState.value.player
    val lockedStreamUrl = pState.activeStreamUrl ?: return
    val savedPositionMs = player.currentPosition.coerceAtLeast(0L)
    val wasPlaying = player.playWhenReady
    val prevParams = player.trackSelectionParameters
    val savedVideoOverrides = prevParams.overrides.filterKeys { it.type == C.TRACK_TYPE_VIDEO }
    val savedMaxWidth = prevParams.maxVideoWidth
    val savedMaxHeight = prevParams.maxVideoHeight
    val savedMaxBitrate = prevParams.maxVideoBitrate
    runCatching {
      val merged =
        StreamPlaybackController.buildMediaSourceWithSubtitle(
          context = context,
          streamUrl = lockedStreamUrl,
          headers = pState.activeStreamHeaders,
          subtitleUri = uri,
          subtitleLabel = label,
          subtitleLanguage = language,
          isVtt = isVtt,
        )
      pendingResumePositionMs = savedPositionMs
      pendingResumePlayWhenReady = wasPlaying
      player.setMediaSource(merged, savedPositionMs)
      player.trackSelectionParameters =
        prevParams
          .buildUpon()
          .clearOverridesOfType(C.TRACK_TYPE_TEXT)
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
          .setMaxVideoSize(savedMaxWidth, savedMaxHeight)
          .setMaxVideoBitrate(savedMaxBitrate)
          .apply {
            savedVideoOverrides.values.forEach { override ->
              addOverride(override)
            }
            if (!language.isNullOrBlank()) {
              setPreferredTextLanguage(language)
            }
          }
          .build()
      player.playWhenReady = wasPlaying
      player.prepare()

      val extTrack =
        SubtitleTrackOption(
          id = trackId,
          label = label,
          language = language,
          isSelected = true,
          isSupported = true,
          isExternal = true,
          externalUrl = uri.toString(),
          sourceLabel = sourceLabel,
          mimeType = if (isVtt) "text/vtt" else "application/x-subrip",
        )
      viewModel.upsertExternalSubtitleTrack(extTrack, selectImmediately = true)
      val currentStyle = viewModel.uiState.value.preferences.subtitleStyle
      val nextLang = language?.takeIf { it.isNotBlank() } ?: label.takeIf { it.isNotBlank() }
      viewModel.updateSubtitleStyle(currentStyle.copy(preferredLanguage = nextLang))
      viewModel.showBanner("Loaded subtitle: $label")
    }.onFailure { err ->
      viewModel.showBanner("Could not attach subtitle: ${err.localizedMessage ?: "Invalid file"}")
    }
  }

  fun applyVideoTrack(track: VideoTrackOption?) {
    val player = exoPlayer ?: return
    val builder =
      player.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
    if (track != null) {
      val videoGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
      val videoGroup = videoGroups.getOrNull(track.groupIndex)
      if (videoGroup != null && track.trackIndex in 0 until videoGroup.length) {
        builder.setOverrideForType(
          TrackSelectionOverride(videoGroup.mediaTrackGroup, track.trackIndex)
        )
      }
      builder.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
      builder.setMaxVideoBitrate(Int.MAX_VALUE)
    }
    player.trackSelectionParameters = builder.build()
    viewModel.setSelectedVideoTrackId(track?.id)
    val extractedVideo = extractVideoTracks(player.currentTracks)
    val chId = viewModel.uiState.value.player.activeChannel?.id
    if (chId != null) {
      val syncHeight =
        track?.height?.takeIf { it > 0 }
          ?: player.videoSize.height.takeIf { it > 0 }
          ?: extractedVideo.firstOrNull { it.isSelected }?.height
          ?: 0
      if (syncHeight > 0) {
        viewModel.setChannelResolution(chId, syncHeight)
      }
    }
    viewModel.updatePlaybackMeta(
      isSeekable = player.isCurrentMediaItemSeekable,
      audioTracks = extractAudioTracks(player.currentTracks),
      videoTracks = extractedVideo,
    )
  }

  // Ensure returning from PiP restores the expanded player / NFSM details view cleanly
  var wasInPipMode by remember { mutableStateOf(inPipMode) }
  LaunchedEffect(inPipMode) {
    if (wasInPipMode && !inPipMode && uiState.player.activeChannel != null) {
      viewModel.setPlayerExpanded(true)
    }
    wasInPipMode = inPipMode
  }

  // Sync resolved stream URL + proxy headers into ExoPlayer via StreamPlaybackController
  val activeChannel = uiState.player.activeChannel
  val activeStreamUrl = uiState.player.activeStreamUrl
  val activeStreamHeaders = uiState.player.activeStreamHeaders
  val playbackAttempt = uiState.player.playbackAttempt

  LaunchedEffect(activeChannel?.id) {
    if (activeChannel != null && exoPlayer == null) {
      getOrCreateExoPlayer()
    }
  }

  LaunchedEffect(activeChannel?.id, activeStreamUrl, playbackAttempt) {
    if (activeChannel != null && !activeStreamUrl.isNullOrBlank()) {
      val player = getOrCreateExoPlayer()
      val isSameVodStreamSwitch =
        uiState.player.isVod &&
          lastLoadedChannelId == activeChannel.id &&
          lastLoadedStreamUrl != null &&
          lastLoadedStreamUrl != activeStreamUrl
      if (isSameVodStreamSwitch) {
        pendingResumePositionMs = player.currentPosition.coerceAtLeast(0L)
        pendingResumePlayWhenReady = uiState.player.isPlaying
      } else if (uiState.player.isVod && uiState.player.initialSeekPositionMs > 0L) {
        pendingResumePositionMs = uiState.player.initialSeekPositionMs
        pendingResumePlayWhenReady = true
      } else {
        pendingResumePositionMs = null
        pendingResumePlayWhenReady = true
      }
      lastLoadedChannelId = activeChannel.id
      lastLoadedStreamUrl = activeStreamUrl
      try {
        // Reset any stale audio mute/override state from a previous stream
        userSelectedAudioOverride = false
        player.volume = 1f
        player.trackSelectionParameters =
          player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setPreferredAudioLanguages()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .build()
        viewModel.setSelectedAudioTrackId(null)
        viewModel.setSelectedVideoTrackId(null)
        val activeSubtitles =
          uiState.player.resolvedStreams
            .getOrNull(uiState.player.selectedStreamIndex)
            ?.takeIf { it.url == activeStreamUrl }
            ?.subtitles
            .orEmpty()
        val mediaSource =
          StreamPlaybackController.buildMediaSource(
            context = context,
            streamUrl = activeStreamUrl,
            headers = activeStreamHeaders,
            externalSubtitles = activeSubtitles,
          )
        player.setMediaSource(mediaSource)
        player.playWhenReady = if (isSameVodStreamSwitch) pendingResumePlayWhenReady else true
        player.prepare()
      } catch (t: Throwable) {
        pendingResumePositionMs = null
        player.stop()
        viewModel.handlePlaybackError("Cannot play this stream. Try another source or check the URL.")
      }
    } else if (activeChannel == null) {
      lastLoadedChannelId = null
      lastLoadedStreamUrl = null
      pendingResumePositionMs = null
      exoPlayer?.let { player ->
        player.stop()
        player.clearMediaItems()
      }
    } else {
      exoPlayer?.stop()
    }
  }

  LaunchedEffect(uiState.preferences.preferredStreamQuality) {
    vodViewModel.setPreferredStreamQuality(uiState.preferences.preferredStreamQuality)
  }

  LaunchedEffect(activeChannel?.id, activeStreamUrl) {
    streamReadyForCurrentAttempt = false
    sameStreamRetried = 0
    bufferingAfterReadySinceMs = 0L
    healthAwardedForUrl = null
    vodPositionState.longValue = 0L
    vodDurationState.longValue = 0L
  }

  // Trigger 5a: Never reached STATE_READY within 16s (30s for 127.0.0.1 local engine) -> failover
  LaunchedEffect(activeChannel?.id, activeStreamUrl, playbackAttempt, uiState.player.isVod) {
    streamReadyForCurrentAttempt = false
    if (!uiState.player.isVod || activeChannel == null || activeStreamUrl.isNullOrBlank()) return@LaunchedEffect
    val isLocalLoopback =
      runCatching { Uri.parse(activeStreamUrl).host == "127.0.0.1" }.getOrDefault(false)
    delay(if (isLocalLoopback) 30_000L else 16_000L)
    val player = exoPlayer
    val pState = viewModel.uiState.value.player
    val stillStuck =
      !streamReadyForCurrentAttempt &&
        player != null &&
        player.playbackState != Player.STATE_READY &&
        player.playWhenReady &&
        !pState.isResolvingStream &&
        pState.playerError.isNullOrBlank()
    if (stillStuck) {
      triggerFailover("Stream timed out — switching source", markBad = true)
    }
  }

  // Trigger 5b: Stuck in STATE_BUFFERING for 20s after previously reaching STATE_READY -> failover
  LaunchedEffect(activeChannel?.id, activeStreamUrl, uiState.player.isVod, uiState.player.isBuffering) {
    if (!uiState.player.isVod || !uiState.player.isBuffering || !streamReadyForCurrentAttempt) return@LaunchedEffect
    delay(20_000L)
    val player = exoPlayer
    val pState = viewModel.uiState.value.player
    val stalledLongEnough =
      player != null &&
        player.playbackState == Player.STATE_BUFFERING &&
        player.playWhenReady &&
        pState.playerError.isNullOrBlank() &&
        bufferingAfterReadySinceMs > 0L &&
        android.os.SystemClock.elapsedRealtime() - bufferingAfterReadySinceMs >= 19_500L
    if (stalledLongEnough) {
      triggerFailover("Stream stalled while buffering — switching source", markBad = true)
    }
  }

  // 10-second continuous STATE_READY && isPlaying timer -> credit SourceHealth
  LaunchedEffect(activeStreamUrl, uiState.player.isPlaying, uiState.player.isBuffering, streamReadyForCurrentAttempt) {
    val url = activeStreamUrl ?: return@LaunchedEffect
    if (!uiState.player.isVod || !streamReadyForCurrentAttempt || !uiState.player.isPlaying || uiState.player.isBuffering) {
      return@LaunchedEffect
    }
    if (healthAwardedForUrl == url) return@LaunchedEffect
    delay(10_000L)
    val player = exoPlayer
    if (player != null && player.playbackState == Player.STATE_READY && player.isPlaying) {
      val addonKey = currentStreamAddonKey()
      if (addonKey.isNotBlank()) {
        SourceHealth.recordPlayback(addonKey, ok = true)
      }
      healthAwardedForUrl = url
    }
  }

  // Sync play/pause state
  LaunchedEffect(uiState.player.isPlaying, activeStreamUrl, exoPlayer) {
    val player = exoPlayer ?: return@LaunchedEffect
    if (activeChannel != null && !activeStreamUrl.isNullOrBlank()) {
      if (player.playWhenReady != uiState.player.isPlaying) {
        player.playWhenReady = uiState.player.isPlaying
      }
    }
  }

  // Sync stream quality bitrate ceiling without discarding audio overrides
  LaunchedEffect(uiState.player.quality, exoPlayer) {
    val player = exoPlayer ?: return@LaunchedEffect
    player.trackSelectionParameters =
      player.trackSelectionParameters
        .buildUpon()
        .setMaxVideoBitrate(uiState.player.quality.maxBitrate)
        .build()
  }

  // Sync orientation and immersive system bars for fullscreen mode
  LaunchedEffect(uiState.player.isExpanded, uiState.player.isFullscreen, inPipMode) {
    val act: Activity = activity ?: return@LaunchedEffect
    val insetsController =
      runCatching { WindowCompat.getInsetsController(act.window, act.window.decorView) }.getOrNull()
        ?: return@LaunchedEffect
    if (uiState.player.isExpanded && uiState.player.isFullscreen && !inPipMode) {
      runCatching { act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
      val applyImmersive = {
        runCatching {
          insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
          insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
      }
      applyImmersive()
      delay(250L)
      applyImmersive()
      while (isActive) {
        delay(1800L)
        val barsVisible =
          runCatching {
            val rootInsets = ViewCompat.getRootWindowInsets(act.window.decorView)
            rootInsets?.isVisible(WindowInsetsCompat.Type.systemBars()) == true
          }.getOrDefault(false)
        if (barsVisible && act.hasWindowFocus()) {
          applyImmersive()
        }
      }
    } else {
      runCatching { act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
      runCatching { insetsController.show(WindowInsetsCompat.Type.systemBars()) }
    }
  }

  val isDarkTheme = NovaTheme.colors.isDark
  val hasDarkHeroAtTop =
    vodState.detail != null ||
      (uiState.currentTab == AppTab.HOME &&
        (uiState.preferences.homeHeroStyle == HomeHeroStyle.FULL_BLEED ||
          uiState.preferences.homeHeroStyle == HomeHeroStyle.CURVED_SHEET))
  LaunchedEffect(isDarkTheme, uiState.player.isExpanded, hasDarkHeroAtTop, inPipMode) {
    val act: Activity = activity ?: return@LaunchedEffect
    runCatching {
      val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
      val useLightBars = !isDarkTheme && !uiState.player.isExpanded && !inPipMode
      act.window.statusBarColor = android.graphics.Color.TRANSPARENT
      act.window.navigationBarColor = android.graphics.Color.TRANSPARENT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        act.window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        act.window.isStatusBarContrastEnforced = false
        act.window.isNavigationBarContrastEnforced = false
      }
      insetsController.isAppearanceLightNavigationBars = useLightBars
      insetsController.isAppearanceLightStatusBars = useLightBars && !hasDarkHeroAtTop
    }
  }

  // Display status snackbars
  LaunchedEffect(uiState.statusBanner) {
    val msg = uiState.statusBanner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissBanner()
    }
  }

  val isActiveVod =
    uiState.player.isVod || activeChannel?.playlistId == -1L || activeChannel?.groupTitle == "VOD"
  val hasMiniPlayer = activeChannel != null && !uiState.player.isExpanded && !inPipMode
  val showMusicMiniBar = hasMiniPlayer && !uiState.preferences.miniPlayerPipMode
  val showInAppPipWindow = hasMiniPlayer && uiState.preferences.miniPlayerPipMode
  val bottomContentPadding =
    PaddingValues(bottom = if (showMusicMiniBar) 186.dp else 112.dp)

  val bottomBarTabs =
    remember(uiState.preferences.navBarActiveTabs) {
      AppTab.resolveOrderedBarTabs(uiState.preferences.navBarActiveTabs)
    }
  var showMoreSheet by remember { mutableStateOf(false) }
  var showProfileSwitcher by remember { mutableStateOf(false) }
  val openAddProfileFlow = LocalOpenAddProfileFlow.current

  var observedProfileSlotId by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(uiState.preferencesReady, uiState.preferences.activeProfileSlotId) {
    if (!uiState.preferencesReady) return@LaunchedEffect
    val currentSlot = uiState.preferences.activeProfileSlotId
    val previous = observedProfileSlotId
    observedProfileSlotId = currentSlot
    if (previous != null && previous != currentSlot) {
      vodViewModel.resetForProfileSwitch(
        tmdbApiKey = uiState.preferences.tmdbApiKey,
        addons = uiState.preferences.vodAddons,
        homeFeedRows = uiState.preferences.homeFeedRows,
        heroCatalogId = uiState.preferences.homeHeroCatalogId,
        interests = uiState.preferences.userProfile?.contentInterests.orEmpty(),
      )
    }
  }

  val playSeriesEpisode: (StremioVideo) -> Unit = { ep ->
    val currentSeriesId =
      (vodState.detail ?: vodState.activePlaybackDetail)?.item?.id
        ?: uiState.player.activeContinueWatching?.id
    val savedPref = currentSeriesId?.let { uiState.preferences.seriesStreamPreferences[it] }
    vodViewModel.selectAndPlayEpisode(
      episode = ep,
      cncManifestUrl = uiState.preferences.addonManifestUrl,
      vodAddons = uiState.preferences.vodAddons,
      preferredStreamPref = savedPref,
      onStreamsReady = { epTitle, epSubtitle, epPoster, stream, allStreams, sourceResults, cw ->
        viewModel.playResolvedVodStream(
          title = epTitle,
          subtitle = epSubtitle,
          posterUrl = epPoster,
          stream = stream,
          allStreams = allStreams,
          selectedIndex = 0,
          continueWatching = cw,
          vodSourceResults = sourceResults,
          isSeriesVod = true,
        )
      },
      onNoStreams = {
        viewModel.showBanner("No streams found for ${ep.displayTitle}")
        if (upNextAttemptActive) {
          upNextAttemptActive = false
          openPlayerSourcesToken += 1
        }
      },
    )
  }

  // Handle expired/failed direct Continue Watching resume by opening the title's Sources picker cleanly
  val pendingResumeFallback = uiState.player.directResumeFallbackItem
  LaunchedEffect(pendingResumeFallback?.id, pendingResumeFallback?.updatedAtMs) {
    if (pendingResumeFallback != null) {
      val failedCw = viewModel.consumeDirectResumeFallback() ?: return@LaunchedEffect
      vodViewModel.rememberLastUsedProvider(failedCw.id, failedCw.providerName)
      vodViewModel.openDetail(
        item =
          VodCatalogItem(
            id = failedCw.id,
            type = failedCw.type,
            name = failedCw.name,
            poster = failedCw.poster,
            background = failedCw.background,
          ),
        cncManifestUrl = uiState.preferences.addonManifestUrl,
        vodAddons = uiState.preferences.vodAddons,
        autoOpenSources = true,
        preferredProviderName = failedCw.providerName,
      )
    }
  }

  val playbackDetailSnapshot = vodState.detail ?: vodState.activePlaybackDetail
  val orderedSeriesEpisodes =
    remember(playbackDetailSnapshot?.meta?.videos) {
      playbackDetailSnapshot?.meta?.videos.orEmpty()
        .sortedWith(compareBy({ it.season ?: 1 }, { it.resolvedEpisodeNumber }))
    }
  val nextSeriesEpisode =
    remember(
      isActiveVod,
      uiState.player.isSeriesVod,
      playbackDetailSnapshot?.selectedEpisode?.id,
      orderedSeriesEpisodes,
    ) {
      val currentEpId = playbackDetailSnapshot?.selectedEpisode?.id
      if (isActiveVod && uiState.player.isSeriesVod && currentEpId != null) {
        val idx = orderedSeriesEpisodes.indexOfFirst { it.id == currentEpId }
        if (idx >= 0 && idx + 1 < orderedSeriesEpisodes.size) orderedSeriesEpisodes[idx + 1] else null
      } else {
        null
      }
    }

  val activePlaybackKey =
    remember(
      activeChannel?.id,
      playbackDetailSnapshot?.item?.id,
      playbackDetailSnapshot?.selectedEpisode?.id,
    ) {
      "${activeChannel?.id.orEmpty()}:${playbackDetailSnapshot?.item?.id.orEmpty()}:${playbackDetailSnapshot?.selectedEpisode?.id.orEmpty()}"
    }
  var autoMarkedPlaybackKey by remember(activePlaybackKey) { mutableStateOf<String?>(null) }
  var upNextDismissedForKey by remember(activePlaybackKey) { mutableStateOf(false) }
  var upNextCountdownSeconds by remember(activePlaybackKey) { mutableIntStateOf(0) }
  var upNextActive by remember(activePlaybackKey) { mutableStateOf(false) }
  var upNextPreloadTriggeredForKey by remember(activePlaybackKey) { mutableStateOf(false) }
  var introDbSegments by remember(activePlaybackKey) { mutableStateOf<IntroDbSegments?>(null) }
  var autoSkippedIntroKey by remember(activePlaybackKey) { mutableStateOf<String?>(null) }
  var dismissedOutroForKey by remember(activePlaybackKey) { mutableStateOf(false) }
  var lastProgressSaveTimeMs by remember(activePlaybackKey) { mutableLongStateOf(0L) }

  // Upgrade 1: Silently fetch IntroDB segments for the active VOD movie or episode (3.5s timeout, never blocks playback)
  val activeImdbId =
    remember(
      playbackDetailSnapshot?.meta?.id,
      playbackDetailSnapshot?.meta?.imdbId,
      playbackDetailSnapshot?.item?.id,
      playbackDetailSnapshot?.selectedEpisode?.id,
      uiState.player.activeContinueWatching?.id,
    ) {
      IntroDbClient.normalizeImdbId(playbackDetailSnapshot?.meta?.resolvedImdbId())
        ?: IntroDbClient.normalizeImdbId(playbackDetailSnapshot?.item?.id)
        ?: IntroDbClient.normalizeImdbId(uiState.player.activeContinueWatching?.id)
        ?: IntroDbClient.normalizeImdbId(playbackDetailSnapshot?.selectedEpisode?.id)
    }
  val activeEpisodeSeason =
    playbackDetailSnapshot?.selectedEpisode?.season
      ?: uiState.player.activeContinueWatching?.season
      ?: playbackDetailSnapshot?.selectedSeason
  val activeEpisodeNumber =
    playbackDetailSnapshot?.selectedEpisode?.resolvedEpisodeNumber?.takeIf { it > 0 }
      ?: uiState.player.activeContinueWatching?.episode

  LaunchedEffect(activePlaybackKey, isActiveVod, uiState.player.isSeriesVod, activeImdbId, activeEpisodeSeason, activeEpisodeNumber) {
    if (!isActiveVod || activeImdbId.isNullOrBlank()) {
      introDbSegments = null
      return@LaunchedEffect
    }
    introDbSegments =
      IntroDbClient.fetchSegments(
        imdbId = activeImdbId,
        isMovie = !uiState.player.isSeriesVod,
        season = if (uiState.player.isSeriesVod) activeEpisodeSeason else null,
        episode = if (uiState.player.isSeriesVod) activeEpisodeNumber else null,
      )
  }

  val watchedThresholdPct =
    com.example.data.model.sanitizeWatchedThresholdPercent(uiState.preferences.watchedThresholdPercent)
  val latestPlaybackDetail by androidx.compose.runtime.rememberUpdatedState(playbackDetailSnapshot)
  val latestNextSeriesEpisode by androidx.compose.runtime.rememberUpdatedState(nextSeriesEpisode)
  val latestIntroSegments by androidx.compose.runtime.rememberUpdatedState(introDbSegments)
  val latestAutoSkipIntro by androidx.compose.runtime.rememberUpdatedState(uiState.preferences.autoSkipIntroEnabled)
  val latestSeriesStreamPrefs by androidx.compose.runtime.rememberUpdatedState(uiState.preferences.seriesStreamPreferences)
  val latestActiveProviderName by androidx.compose.runtime.rememberUpdatedState(uiState.player.activeContinueWatching?.providerName)

  val launchPreloadedNextEpisode: (StremioVideo) -> Unit = { target ->
    val currentSeriesId =
      latestPlaybackDetail?.item?.id ?: uiState.player.activeContinueWatching?.id
    val savedPref = currentSeriesId?.let { uiState.preferences.seriesStreamPreferences[it] }
    upNextActive = false
    vodViewModel.playPreloadedUpNextEpisode(
      episode = target,
      preferredStreamPref = savedPref,
      onStreamsReady = { epTitle, epSubtitle, epPoster, stream, allStreams, sourceResults, cw ->
        viewModel.playResolvedVodStream(
          title = epTitle,
          subtitle = epSubtitle,
          posterUrl = epPoster,
          stream = stream,
          allStreams = allStreams,
          selectedIndex = 0,
          continueWatching = cw,
          vodSourceResults = sourceResults,
          isSeriesVod = true,
        )
      },
      onNoStreams = {
        viewModel.showBanner("No streams found for ${target.displayTitle}")
        if (upNextAttemptActive) {
          upNextAttemptActive = false
          openPlayerSourcesToken += 1
        }
      },
    )
  }

  val activeIntroDbSegment =
    if (isActiveVod && uiState.preferences.skipButtonsEnabled && introDbSegments != null) {
      val seg = introDbSegments?.activeSegmentAt(vodPositionState.longValue / 1000.0)
      if (seg?.type == IntroDbSegmentType.OUTRO && dismissedOutroForKey) null else seg
    } else {
      null
    }

  LaunchedEffect(
    activePlaybackKey,
    activeStreamUrl,
    uiState.player.isPlaying,
    isActiveVod,
    watchedThresholdPct,
    activeChannel?.id,
    exoPlayer,
  ) {
    val player = exoPlayer
    if (player == null || activeChannel == null || activeStreamUrl.isNullOrBlank()) {
      vodPositionState.longValue = 0L
      vodDurationState.longValue = 0L
      return@LaunchedEffect
    }
    while (isActive) {
      val pos = player.currentPosition.coerceAtLeast(0L)
      val rawDur = player.duration
      val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else 0L
      val pendingSeek = lastRequestedSeekTargetMs
      val nowTickMs = System.currentTimeMillis()
      val seekElapsedMs = nowTickMs - lastRequestedSeekAtMs
      val seekStillSettling =
        pendingSeek != null &&
          seekElapsedMs < 1_200L &&
          kotlin.math.abs(pos - pendingSeek) > 2_500L
      if (!seekStillSettling) {
        if (pendingSeek != null) {
          val distFromTarget = kotlin.math.abs(pos - pendingSeek)
          val distFromPrePos = kotlin.math.abs(pos - lastRequestedSeekPrePosMs)
          val intendedJump = kotlin.math.abs(pendingSeek - lastRequestedSeekPrePosMs)
          if (
            isActiveVod &&
              !player.isCurrentMediaItemLive &&
              seekElapsedMs >= 1_200L &&
              intendedJump > 5_000L &&
              distFromTarget > 5_000L &&
              distFromPrePos <= 2_000L &&
              activeStreamUrl == lastSnapBackStreamUrl
          ) {
            seekSnapBackCount += 1
            if (seekSnapBackCount >= 2) {
              handleUnseekableStream(activeStreamUrl)
              continue
            }
          } else if (distFromTarget <= 3_000L) {
            seekSnapBackCount = 0
          }
          lastRequestedSeekTargetMs = null
        }
        vodPositionState.longValue = pos
      }
      vodDurationState.longValue = dur

      if (isActiveVod) {
        // Upgrade 3: Persist exact playback position + source every ~5s during playback
        val nowMs = System.currentTimeMillis()
        if (pos > 2_000L && nowMs - lastProgressSaveTimeMs >= 5_000L) {
          lastProgressSaveTimeMs = nowMs
          viewModel.updateActiveVodProgress(positionMs = pos, durationMs = dur)
        }

        // Upgrade 1: Auto-skip Intro once per playback if enabled in Settings
        val seg = latestIntroSegments?.activeSegmentAt(pos / 1000.0)
        if (
          seg != null &&
            seg.type == IntroDbSegmentType.INTRO &&
            latestAutoSkipIntro &&
            autoSkippedIntroKey != activePlaybackKey
        ) {
          autoSkippedIntroKey = activePlaybackKey
          seekToPosition(seg.endMs)
          viewModel.showBanner("Skipped intro")
        }

        // Upgrade 2: Pre-resolve next episode silently during final 60s OR when IntroDB outro starts
        val nextEp = latestNextSeriesEpisode
        val remainingMs = if (dur > 0L) dur - pos else Long.MAX_VALUE
        val enteredOutro = seg?.type == IntroDbSegmentType.OUTRO
        if (
          nextEp != null &&
            !upNextPreloadTriggeredForKey &&
            !upNextDismissedForKey &&
            ((dur >= 90_000L && remainingMs in 1..StreamCoordinator.NEXT_WARM_LEAD_MS) || enteredOutro)
        ) {
          upNextPreloadTriggeredForKey = true
          val currentSeriesId =
            latestPlaybackDetail?.item?.id ?: uiState.player.activeContinueWatching?.id
          val lockedProvider =
            latestActiveProviderName
              ?: currentSeriesId?.let { latestSeriesStreamPrefs[it]?.providerName }
          vodViewModel.preloadUpNextSources(
            episode = nextEp,
            cncManifestUrl = uiState.preferences.addonManifestUrl,
            vodAddons = uiState.preferences.vodAddons,
            preferredProviderName = lockedProvider,
          )
          if (enteredOutro && !upNextActive) {
            upNextCountdownSeconds = 10
            upNextActive = true
          }
        }

        if (dur >= 30_000L) {
          val pct = (pos.toFloat() / dur.toFloat()) * 100f
          if (pct >= watchedThresholdPct && autoMarkedPlaybackKey != activePlaybackKey) {
            autoMarkedPlaybackKey = activePlaybackKey
            viewModel.markActiveVodWatchedAtThreshold(latestPlaybackDetail, nextEp)
            if (nextEp != null && !upNextDismissedForKey && !upNextActive) {
              upNextCountdownSeconds = 10
              upNextActive = true
            }
          }
        }
      }
      delay(if (uiState.player.isPlaying) 500L else 1000L)
    }
  }

  // Save exact position immediately when user pauses playback
  LaunchedEffect(uiState.player.isPlaying, isActiveVod) {
    if (isActiveVod && !uiState.player.isPlaying && vodPositionState.longValue > 2_000L) {
      viewModel.updateActiveVodProgress(
        positionMs = vodPositionState.longValue,
        durationMs = vodDurationState.longValue,
      )
    }
  }

  LaunchedEffect(upNextActive, activePlaybackKey, nextSeriesEpisode?.id) {
    val targetNext = nextSeriesEpisode ?: return@LaunchedEffect
    if (!upNextActive) return@LaunchedEffect
    if (!upNextPreloadTriggeredForKey) {
      upNextPreloadTriggeredForKey = true
      val currentSeriesId =
        latestPlaybackDetail?.item?.id ?: uiState.player.activeContinueWatching?.id
      val lockedProvider =
        latestActiveProviderName
          ?: currentSeriesId?.let { latestSeriesStreamPrefs[it]?.providerName }
      vodViewModel.preloadUpNextSources(
        episode = targetNext,
        cncManifestUrl = uiState.preferences.addonManifestUrl,
        vodAddons = uiState.preferences.vodAddons,
        preferredProviderName = lockedProvider,
      )
    }
    while (upNextCountdownSeconds > 0 && upNextActive && !upNextDismissedForKey) {
      delay(1_000L)
      upNextCountdownSeconds = (upNextCountdownSeconds - 1).coerceAtLeast(0)
    }
    if (upNextActive && !upNextDismissedForKey && upNextCountdownSeconds == 0) {
      val preloaded = vodState.upNextPreparedEpisodeId == targetNext.id && vodState.upNextSourceResults.any { it.streams.isNotEmpty() }
      if (preloaded) {
        upNextAttemptActive = true
        launchPreloadedNextEpisode(targetNext)
      }
    }
  }

  LaunchedEffect(activeChannel?.id, isActiveVod) {
    if (activeChannel == null || !isActiveVod) {
      vodViewModel.clearUpNextPreload()
      vodViewModel.clearActivePlaybackDetail()
    }
  }

  LaunchedEffect(Unit) {
    val appCtx = context.applicationContext
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      vodViewModel.attachMetadataCacheDir(appCtx.filesDir)
    }
  }

  LaunchedEffect(uiState.preferences.tmdbApiKey) {
    vodViewModel.setTmdbApiKey(uiState.preferences.tmdbApiKey)
  }

  LaunchedEffect(uiState.preferences.fanartApiKey, uiState.preferences.omdbApiKey) {
    vodViewModel.setFallbackApiKeys(
      fanartApiKey = uiState.preferences.fanartApiKey,
      omdbApiKey = uiState.preferences.omdbApiKey,
    )
  }

  LaunchedEffect(
    uiState.preferences.globalStreamFormat,
    uiState.preferences.perAddonStreamFormats,
    uiState.preferences.cloudStreamExtensions,
  ) {
    vodViewModel.updateStreamConfig(
      globalFormat = uiState.preferences.globalStreamFormat,
      perAddonFormats = uiState.preferences.perAddonStreamFormats,
      cloudStreamExtensions = uiState.preferences.cloudStreamExtensions,
    )
    val hasActiveExtensions = uiState.preferences.cloudStreamExtensions.any { it.installed && it.enabled }
    if (!hasActiveExtensions) {
      vodViewModel.syncCloudStreamHomeRows(emptyList())
      return@LaunchedEffect
    }
    androidx.compose.runtime.withFrameNanos { }
    kotlinx.coroutines.delay(1_200L)
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      com.example.data.addon.CloudStreamPluginManager
        .getInstanceOrNull()
        ?.syncInstalledPlugins(uiState.preferences.cloudStreamExtensions)
    }
    vodViewModel.syncCloudStreamHomeRows(uiState.preferences.cloudStreamExtensions)
  }

  LaunchedEffect(uiState.preferencesReady, uiState.preferences.userProfile?.contentInterests) {
    if (uiState.preferencesReady) {
      vodViewModel.applyPreferredWatchCategoryFromInterests(
        interests = uiState.preferences.userProfile?.contentInterests.orEmpty(),
      )
    }
  }

  val isAtHomeRoot =
    uiState.currentTab == AppTab.HOME &&
      vodState.detail == null &&
      vodState.castDetail == null &&
      vodState.entityBrowser == null &&
      !uiState.player.isExpanded &&
      !inPipMode &&
      !showMoreSheet

  var lastHomeBackPressMs by remember { mutableLongStateOf(0L) }
  var showExitToast by remember { mutableStateOf(false) }
  var exitToastNonce by remember { mutableIntStateOf(0) }

  LaunchedEffect(exitToastNonce) {
    if (exitToastNonce > 0) {
      delay(2000L)
      showExitToast = false
    }
  }

  LaunchedEffect(isAtHomeRoot) {
    if (!isAtHomeRoot) {
      showExitToast = false
    }
  }

  BackHandler(
    enabled =
      uiState.currentTab != AppTab.HOME &&
        vodState.detail == null &&
        vodState.castDetail == null &&
        vodState.entityBrowser == null &&
        !uiState.player.isExpanded &&
        !inPipMode &&
        !showMoreSheet
  ) {
    viewModel.selectTab(AppTab.HOME)
  }

  BackHandler(enabled = isAtHomeRoot) {
    val now = System.currentTimeMillis()
    if (now - lastHomeBackPressMs <= 2000L) {
      showExitToast = false
      activity?.finish()
    } else {
      lastHomeBackPressMs = now
      showExitToast = true
      exitToastNonce++
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    if (!inPipMode) {
      CompositionLocalProvider(
        LocalBackdropBlurState provides dockBlurState,
        LocalOpenProfileSwitcher provides { showProfileSwitcher = true },
      ) {
        Scaffold(
          containerColor = NovaTheme.colors.canvas,
          snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
              Surface(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = NovaTheme.colors.surfaceElevated,
              ) {
                Text(
                  text = data.visuals.message,
                  color = NovaTheme.colors.textPrimary,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
              }
            }
          },
          bottomBar = {
            if (!uiState.player.isExpanded) {
              Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(
                  visible = showMusicMiniBar,
                  enter = slideInVertically { it } + fadeIn(),
                  exit = slideOutVertically { it } + fadeOut(),
                ) {
                  if (activeChannel != null) {
                    val seekDeltaMs = uiState.preferences.seekStepSeconds.coerceIn(5, 30) * 1000L
                    val miniPos = vodPositionState.longValue
                    val miniDur = vodDurationState.longValue
                    val vodProgress =
                      if (isActiveVod && miniDur > 0L) {
                        (miniPos.toFloat() / miniDur.toFloat()).coerceIn(0f, 1f)
                      } else {
                        null
                      }
                    val miniBackdropUrl =
                      if (isActiveVod) {
                        playbackDetailSnapshot?.meta?.background?.takeIf { it.isNotBlank() }
                          ?: playbackDetailSnapshot?.item?.background?.takeIf { it.isNotBlank() }
                          ?: playbackDetailSnapshot?.meta?.poster?.takeIf { it.isNotBlank() }
                          ?: playbackDetailSnapshot?.item?.poster?.takeIf { it.isNotBlank() }
                          ?: activeChannel.logoUrl
                      } else {
                        activeChannel.logoUrl
                      }
                    FloatingMiniPlayer(
                      channel = activeChannel,
                      isPlaying = uiState.player.isPlaying,
                      isSeekable = uiState.player.isSeekable,
                      seekStepSeconds = uiState.preferences.seekStepSeconds,
                      currentTimeMs = uiState.currentTimeMs,
                      surfaceStyle = uiState.preferences.dockSurfaceStyle,
                      isVod = isActiveVod,
                      vodProgress = vodProgress,
                      backdropUrl = miniBackdropUrl,
                      onTogglePlayPause = { viewModel.setPlayingState(!uiState.player.isPlaying) },
                      onNextChannel = { viewModel.stepChannel(1) },
                      onSeekBackward = { seekRelative(-seekDeltaMs) },
                      onSeekForward = { seekRelative(seekDeltaMs) },
                      onExpand = { viewModel.setPlayerExpanded(true) },
                      onEnterPip = onRequestPip,
                      onDismiss = viewModel::closePlayer,
                    )
                  }
                }
                if (showMusicMiniBar) {
                  Spacer(Modifier.height(2.dp))
                }
                FloatingBottomNavBar(
                  currentTab = uiState.currentTab,
                  tabs = bottomBarTabs,
                  showLabels = uiState.preferences.dockShowLabels,
                  surfaceStyle = uiState.preferences.dockSurfaceStyle,
                  navBarStyle = uiState.preferences.navBarStyle,
                  onSelectTab = viewModel::selectTab,
                  onMoreClick = { showMoreSheet = true },
                )
              }
            }
          },
        ) { _ ->
          Box(modifier = Modifier.fillMaxSize().backdropBlurSource(dockBlurState)) {
            val suppressTopAmbientGradient =
              uiState.currentTab == AppTab.HOME &&
                (uiState.preferences.homeHeroStyle == HomeHeroStyle.FULL_BLEED ||
                  uiState.preferences.homeHeroStyle == HomeHeroStyle.CURVED_SHEET)
            if (NovaTheme.colors.useGradientBackground && !suppressTopAmbientGradient) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(360.dp)
                    .background(
                      Brush.verticalGradient(
                        0.0f to NovaTheme.colors.gradientAccent.copy(alpha = if (NovaTheme.colors.isDark) 0.14f else 0.12f),
                        0.34f to NovaTheme.colors.gradientAccent.copy(alpha = if (NovaTheme.colors.isDark) 0.05f else 0.04f),
                        0.72f to Color.Transparent,
                        1.0f to Color.Transparent,
                      )
                    )
              )
            }
            tabStateHolder.SaveableStateProvider(uiState.currentTab) {
          when (uiState.currentTab) {
            AppTab.HOME, AppTab.MORE ->
              HomeScreen(
                uiState = uiState,
                vodState = vodState,
                bottomContentPadding = bottomContentPadding,
                onLoadHome = { force ->
                  vodViewModel.ensureHomeLoaded(
                    addons = uiState.preferences.vodAddons,
                    homeFeedRows = uiState.preferences.homeFeedRows,
                    heroCatalogId = uiState.preferences.homeHeroCatalogId,
                    force = force,
                  )
                },
                onOpenSearch = { viewModel.selectTab(AppTab.SEARCH) },
                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onOpenLiveTv = { viewModel.selectTab(AppTab.LIVE_TV) },
                onOpenWatch = { viewModel.selectTab(AppTab.WATCH) },
                onPlayChannel = { viewModel.playChannel(it, expandPlayer = true) },
                onOpenVodItem = { item ->
                  vodViewModel.openDetail(
                    item = item,
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                    vodAddons = uiState.preferences.vodAddons,
                  )
                },
                onResumeContinueWatching = { cw ->
                  val savedUrl = cw.streamUrl?.trim()
                  if (!savedUrl.isNullOrBlank()) {
                    val isSeries = cw.type.equals("series", ignoreCase = true) || (cw.season != null && cw.episode != null)
                    val titleText =
                      if (isSeries && cw.season != null && cw.episode != null) {
                        "${cw.name} · S${cw.season}E${cw.episode}"
                      } else cw.name
                    val subtitleText =
                      cw.episodeTitle?.takeIf { it.isNotBlank() }
                        ?: cw.providerName?.takeIf { it.isNotBlank() }
                        ?: "Resuming playback"
                    val resolved =
                      ResolvedStream(
                        label = cw.providerName?.takeIf { it.isNotBlank() } ?: "Saved Source",
                        subtitle = subtitleText,
                        url = savedUrl,
                        headers = cw.streamHeaders.orEmpty(),
                      )
                    vodViewModel.rememberLastUsedProvider(cw.id, cw.providerName)
                    vodViewModel.hydratePlaybackDetailSilently(
                      cw = cw,
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                    )
                    viewModel.playResolvedVodStream(
                      title = titleText,
                      subtitle = subtitleText,
                      posterUrl = cw.poster ?: cw.background,
                      stream = resolved,
                      allStreams = listOf(resolved),
                      selectedIndex = 0,
                      continueWatching = cw,
                      vodSourceResults = emptyList(),
                      isSeriesVod = isSeries,
                      startPositionMs = cw.positionMs.coerceAtLeast(0L),
                      isDirectResume = true,
                    )
                  } else {
                    vodViewModel.rememberLastUsedProvider(cw.id, cw.providerName)
                    vodViewModel.openDetail(
                      item =
                        VodCatalogItem(
                          id = cw.id,
                          type = cw.type,
                          name = cw.name,
                          poster = cw.poster,
                          background = cw.background,
                        ),
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                      autoOpenSources = true,
                      preferredProviderName = cw.providerName,
                    )
                  }
                },
                onPlayManuallyContinueWatching = { cw ->
                  vodViewModel.openDetail(
                    item =
                      VodCatalogItem(
                        id = cw.id,
                        type = cw.type,
                        name = cw.name,
                        poster = cw.poster,
                        background = cw.background,
                      ),
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                    vodAddons = uiState.preferences.vodAddons,
                    autoOpenSources = true,
                  )
                },
                onToggleLibrary = viewModel::toggleLibraryItem,
                onEnsureInLibrary = viewModel::ensureLibraryItem,
                onToggleFavoriteChannel = viewModel::toggleFavorite,
                onHideChannel = viewModel::hideChannel,
                onSetWatchStatus = viewModel::setVodWatchStatus,
                onRemoveContinueWatching = viewModel::removeContinueWatchingItem,
                onRestartContinueWatching = { cw ->
                  viewModel.restartContinueWatchingItem(cw)
                  val savedUrl = cw.streamUrl?.trim()
                  if (!savedUrl.isNullOrBlank()) {
                    val isSeries = cw.type.equals("series", ignoreCase = true) || (cw.season != null && cw.episode != null)
                    val titleText =
                      if (isSeries && cw.season != null && cw.episode != null) {
                        "${cw.name} · S${cw.season}E${cw.episode}"
                      } else cw.name
                    val resolved =
                      ResolvedStream(
                        label = cw.providerName?.takeIf { it.isNotBlank() } ?: "Saved Source",
                        subtitle = cw.episodeTitle.orEmpty(),
                        url = savedUrl,
                        headers = cw.streamHeaders.orEmpty(),
                      )
                    vodViewModel.hydratePlaybackDetailSilently(
                      cw = cw.copy(positionMs = 0L, progressFraction = 0f),
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                    )
                    viewModel.playResolvedVodStream(
                      title = titleText,
                      subtitle = cw.episodeTitle.orEmpty(),
                      posterUrl = cw.poster ?: cw.background,
                      stream = resolved,
                      allStreams = listOf(resolved),
                      selectedIndex = 0,
                      continueWatching = cw.copy(positionMs = 0L, progressFraction = 0f),
                      vodSourceResults = emptyList(),
                      isSeriesVod = isSeries,
                      startPositionMs = 0L,
                      isDirectResume = true,
                    )
                  } else {
                    vodViewModel.openDetail(
                      item =
                        VodCatalogItem(
                          id = cw.id,
                          type = cw.type,
                          name = cw.name,
                          poster = cw.poster,
                          background = cw.background,
                        ),
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                    )
                  }
                },
                catalogRowStyles = uiState.preferences.catalogRowStyles,
                onSetCatalogRowStyle = viewModel::setCatalogRowStyle,
                onToggleHomeRowHidden = viewModel::setHomeRowHidden,
                onSetEntityHomeLayout = viewModel::setEntityHomeLayout,
                onOpenCastMember = { member ->
                  vodViewModel.openCastMember(member, uiState.preferences.vodAddons)
                },
                onOpenEntity = vodViewModel::openProductionOrPlatform,
              )
            AppTab.WATCH ->
              WatchScreen(
                vodState = vodState,
                bottomContentPadding = bottomContentPadding,
                onSelectCategory = { cat, force ->
                  vodViewModel.selectWatchCategory(cat, uiState.preferences.vodAddons, force = force)
                },
                onOpenSearch = { viewModel.selectTab(AppTab.SEARCH) },
                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onOpenVodItem = { item ->
                  vodViewModel.openDetail(
                    item = item,
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                    vodAddons = uiState.preferences.vodAddons,
                  )
                },
                libraryItems = uiState.preferences.libraryItems,
                onToggleLibrary = viewModel::toggleLibraryItem,
                onEnsureInLibrary = viewModel::ensureLibraryItem,
                vodWatchStatuses = uiState.preferences.vodWatchStatuses,
                onSetWatchStatus = viewModel::setVodWatchStatus,
                catalogRowStyles = uiState.preferences.catalogRowStyles,
                onSetCatalogRowStyle = viewModel::setCatalogRowStyle,
                onUpdateDiscoverFilters = { filters ->
                  vodViewModel.updateDiscoverFilters(filters, uiState.preferences.vodAddons)
                },
                catalogSize = uiState.preferences.catalogSize,
                catalogCornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
                profileInitial =
                  uiState.preferences.profileSlots
                    .firstOrNull { it.slotId == uiState.preferences.activeProfileSlotId }
                    ?.profile?.name
                    ?.trim()
                    ?.firstOrNull()
                    ?.uppercase()
                    ?: "V",
                onRefreshAddonCatalogs = {
                  vodViewModel.refreshWatchAddonCatalogs(
                    addons = uiState.preferences.vodAddons,
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                  )
                },
                onSelectAddonCatalog = { option ->
                  vodViewModel.selectWatchAddonCatalog(
                    option = option,
                    addons = uiState.preferences.vodAddons,
                  )
                },
              )
            AppTab.LIBRARY ->
              LibraryScreen(
                libraryItems = uiState.preferences.libraryItems,
                bottomContentPadding = bottomContentPadding,
                catalogSize = uiState.preferences.catalogSize,
                catalogSizeFraction = uiState.preferences.catalogSizeFraction,
                onOpenSearch = { viewModel.selectTab(AppTab.SEARCH) },
                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onOpenVodItem = { item ->
                  vodViewModel.openDetail(
                    item = item,
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                    vodAddons = uiState.preferences.vodAddons,
                  )
                },
                onRemoveLibraryItem = viewModel::removeLibraryItem,
                vodWatchStatuses = uiState.preferences.vodWatchStatuses,
                onSetWatchStatus = viewModel::setVodWatchStatus,
                onEnsureInLibrary = viewModel::ensureLibraryItem,
                onToggleFavoriteItem = viewModel::toggleLibraryFavorite,
                continueWatchingItems = uiState.preferences.continueWatchingItems,
                downloadItems = uiState.preferences.downloadItems,
                onResumeContinueWatching = { cw ->
                  val savedUrl = cw.streamUrl?.trim()
                  if (!savedUrl.isNullOrBlank()) {
                    val isSeries = cw.type.equals("series", ignoreCase = true) || (cw.season != null && cw.episode != null)
                    val titleText =
                      if (isSeries && cw.season != null && cw.episode != null) {
                        "${cw.name} · S${cw.season}E${cw.episode}"
                      } else cw.name
                    val subtitleText =
                      listOfNotNull(
                        cw.episodeTitle?.takeIf { it.isNotBlank() },
                        cw.quality?.takeIf { it.isNotBlank() },
                      ).joinToString(" · ")
                    val resolved =
                      ResolvedStream(
                        label = cw.providerName?.takeIf { it.isNotBlank() } ?: "Saved Source",
                        subtitle = subtitleText,
                        url = savedUrl,
                        headers = cw.streamHeaders.orEmpty(),
                      )
                    vodViewModel.rememberLastUsedProvider(cw.id, cw.providerName)
                    vodViewModel.hydratePlaybackDetailSilently(
                      cw = cw,
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                    )
                    viewModel.playResolvedVodStream(
                      title = titleText,
                      subtitle = subtitleText,
                      posterUrl = cw.poster ?: cw.background,
                      stream = resolved,
                      allStreams = listOf(resolved),
                      selectedIndex = 0,
                      continueWatching = cw,
                      vodSourceResults = emptyList(),
                      isSeriesVod = isSeries,
                      startPositionMs = cw.positionMs.coerceAtLeast(0L),
                      isDirectResume = true,
                    )
                  } else {
                    vodViewModel.rememberLastUsedProvider(cw.id, cw.providerName)
                    vodViewModel.openDetail(
                      item =
                        VodCatalogItem(
                          id = cw.id,
                          type = cw.type,
                          name = cw.name,
                          poster = cw.poster,
                          background = cw.background,
                        ),
                      cncManifestUrl = uiState.preferences.addonManifestUrl,
                      vodAddons = uiState.preferences.vodAddons,
                      autoOpenSources = true,
                      preferredProviderName = cw.providerName,
                    )
                  }
                },
                onRemoveContinueWatching = { cw -> viewModel.removeContinueWatchingItem(cw.id, cw.type) },
                onPlayDownload = { dl ->
                  val stream =
                    ResolvedStream(
                      label = dl.sourceName,
                      subtitle = "${dl.qualityBadge} · ${dl.formatLabel}",
                      url = dl.streamUrl,
                      headers = emptyMap(),
                    )
                  viewModel.playResolvedVodStream(
                    title = dl.title,
                    subtitle = dl.subtitle,
                    posterUrl = dl.poster,
                    stream = stream,
                    allStreams = listOf(stream),
                  )
                },
                onRemoveDownload = viewModel::removeDownloadItem,
                catalogCornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
              )
            AppTab.DOWNLOADS ->
              DownloadsScreen(
                downloadItems = uiState.preferences.downloadItems,
                bottomContentPadding = bottomContentPadding,
                onOpenSearch = { viewModel.selectTab(AppTab.SEARCH) },
                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onPlayDownload = { dl ->
                  val stream =
                    ResolvedStream(
                      label = dl.sourceName,
                      subtitle = "${dl.qualityBadge} · ${dl.formatLabel}",
                      url = dl.streamUrl,
                      headers = emptyMap(),
                    )
                  viewModel.playResolvedVodStream(
                    title = dl.title,
                    subtitle = dl.subtitle,
                    posterUrl = dl.poster,
                    stream = stream,
                    allStreams = listOf(stream),
                  )
                },
                onRemoveDownload = viewModel::removeDownloadItem,
              )
            AppTab.LIVE_TV ->
              LiveTvScreen(
                uiState = uiState,
                bottomContentPadding = bottomContentPadding,
                onSelectProvider = viewModel::selectProvider,
                onSelectRawGroup = viewModel::selectRawGroup,
                onSelectCategory = viewModel::selectCategory,
                onToggleHdFilter = viewModel::toggleHdFilter,
                onLayoutModeChange = viewModel::setViewLayoutMode,
                onPlayChannel = { viewModel.playChannel(it, expandPlayer = true) },
                onToggleFavorite = viewModel::toggleFavorite,
                onHideChannel = viewModel::hideChannel,
                onHideCategory = viewModel::hideCategory,
                onHideProvider = viewModel::hideProvider,
                onOpenSearch = { viewModel.selectTab(AppTab.SEARCH) },
                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onOpenSourcesSettings = viewModel::openSourcesSettings,
              )
            AppTab.GUIDE ->
              GuideScreen(
                uiState = uiState,
                bottomContentPadding = bottomContentPadding,
                onSelectGuideCategory = viewModel::selectGuideCategory,
                onPlayChannel = { viewModel.playChannel(it, expandPlayer = true) },
              )
            AppTab.SEARCH ->
              SearchScreen(
                uiState = uiState,
                bottomContentPadding = bottomContentPadding,
                onQueryChange = viewModel::updateSearchQuery,
                onSubmitQuery = viewModel::submitSearchQuery,
                onSelectCategoryAndJump = { category ->
                  viewModel.selectCategory(category)
                  viewModel.selectTab(AppTab.LIVE_TV)
                },
                onPlayChannel = { viewModel.playChannel(it, expandPlayer = true) },
                onToggleFavorite = viewModel::toggleFavorite,
                onHideChannel = viewModel::hideChannel,
                vodState = vodState,
                onSearchFilterChange = vodViewModel::setSearchFilter,
                onSearchVod = { q ->
                  vodViewModel.searchUnifiedMetadata(q, uiState.preferences.vodAddons)
                },
                onOpenVodItem = { item ->
                  vodViewModel.openDetail(
                    item = item,
                    cncManifestUrl = uiState.preferences.addonManifestUrl,
                    vodAddons = uiState.preferences.vodAddons,
                  )
                },
                onToggleLibrary = viewModel::toggleLibraryItem,
                onEnsureInLibrary = viewModel::ensureLibraryItem,
                onSetWatchStatus = viewModel::setVodWatchStatus,
                onRemoveRecentSearch = viewModel::removeRecentSearch,
                onClearAllRecentSearches = viewModel::clearAllRecentSearches,
                onOpenCastMember = { member ->
                  vodViewModel.openCastMember(member, uiState.preferences.vodAddons)
                },
                onOpenEntity = vodViewModel::openProductionOrPlatform,
                catalogCornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
              )
            AppTab.SETTINGS ->
              SettingsScreen(
                uiState = uiState,
                vodState = vodState,
                bottomContentPadding = bottomContentPadding,
                onThemeModeChange = viewModel::setThemeMode,
                onAccentColorChange = viewModel::setAccentColor,
                onCustomAccentHueChange = viewModel::setCustomAccentHue,
                onCustomAccentHexChange = viewModel::setCustomAccentHex,
                onSaveCustomAccentColor = viewModel::saveCustomAccentColor,
                onDeleteCustomAccentColor = viewModel::deleteCustomAccentColor,
                onUseGradientChange = viewModel::setUseGradientBackground,
                onDockShowLabelsChange = viewModel::setDockShowLabels,
                onNavBarStyleChange = viewModel::setNavBarStyle,
                onHomeHeroStyleChange = viewModel::setHomeHeroStyle,
                onDockSurfaceStyleChange = viewModel::setDockSurfaceStyle,
                onPlayerOverlayStyleChange = viewModel::setPlayerOverlayStyle,
                onLayoutModeChange = viewModel::setViewLayoutMode,
                onControlsHideSecondsChange = viewModel::setControlsHideSeconds,
                onSeekStepSecondsChange = viewModel::setSeekStepSeconds,
                onOfflineCacheToggle = viewModel::setOfflineCacheEnabled,
                onAutoPipToggle = viewModel::setAutoPipOnLeave,
                onMiniPlayerPipModeChange = viewModel::setMiniPlayerPipMode,
                onImportUrl = viewModel::importPlaylistFromUrl,
                onImportRawM3u = viewModel::importRawM3uText,
                onSyncPlaylist = viewModel::syncPlaylist,
                onSyncAll = viewModel::syncAllPlaylists,
                onTogglePlaylistActive = viewModel::togglePlaylistActive,
                onDeletePlaylist = viewModel::deletePlaylist,
                onSaveAndRefreshAddon = viewModel::saveAndRefreshAddon,
                onSaveAndRefreshEpg = viewModel::saveAndRefreshEpg,
                onToggleChannelVisibility = viewModel::toggleChannelVisibility,
                onUnhideAllChannels = viewModel::unhideAllChannels,
                onToggleCategoryVisibility = viewModel::toggleCategoryVisibility,
                onUnhideAllCategories = viewModel::unhideAllCategories,
                onUnhideProvider = viewModel::unhideProvider,
                onUnhideAllProviders = viewModel::unhideAllProviders,
                onSmartAutoCategorizationChange = viewModel::setSmartAutoCategorization,
                onUiScaleChange = viewModel::setUiScale,
                onPlayerGesturesChange = viewModel::setPlayerGesturesEnabled,
                onDoubleTapPlayPauseChange = viewModel::setDoubleTapPlayPauseEnabled,
                onSwipeChannelSwitchChange = viewModel::setSwipeChannelSwitchEnabled,
                onToggleNavBarTab = viewModel::toggleNavBarExtraTab,
                onToggleOrderedNavBarTab = viewModel::toggleOrderedNavBarTab,
                onMoveNavBarTabUp = viewModel::moveNavBarTabUp,
                onMoveNavBarTabDown = viewModel::moveNavBarTabDown,
                onReorderNavBarTabs = viewModel::reorderNavBarTabs,
                onAddVodAddon = viewModel::addVodAddon,
                onToggleVodAddon = viewModel::toggleVodAddon,
                onRemoveVodAddon = viewModel::removeVodAddon,
                onUpdateVodAddonCustomLogo = viewModel::updateVodAddonCustomLogo,
                onSetShowStreamSourceLogos = viewModel::setShowStreamSourceLogos,
                onToggleHomeFeedRow = viewModel::toggleHomeFeedRow,
                onMoveHomeFeedRowUp = viewModel::moveHomeFeedRowUp,
                onMoveHomeFeedRowDown = viewModel::moveHomeFeedRowDown,
                onReorderHomeFeedRows = viewModel::reorderHomeFeedRows,
                onSetHomeSectionEnabled = viewModel::setHomeSectionEnabled,
                onReorderActiveHomeSections = viewModel::reorderActiveHomeSections,
                onMoveActiveHomeSection = viewModel::moveActiveHomeSection,
                onImportRankingSkinJson = viewModel::importRankingSkinJson,
                onSelectRankingSkin = viewModel::selectRankingSkin,
                onDeleteRankingSkin = viewModel::deleteRankingSkin,
                onCatalogSizeChange = viewModel::setCatalogSize,
                onCatalogSizeFractionChange = viewModel::setCatalogSizeFraction,
                onCatalogCornerRadiusChange = viewModel::setCatalogCornerRadiusDp,
                onEntityHomeLayoutChange = viewModel::setEntityHomeLayout,
                onResetHomeFeedRows = viewModel::resetHomeFeedRows,
                onRefreshAddonLogos = viewModel::refreshMissingAddonLogos,
                onReloadAllAddons = {
                  viewModel.reloadAllVodAddons { updatedAddons ->
                    vodViewModel.reloadAllAddonsAndHome(
                      addons = updatedAddons,
                      homeFeedRows = uiState.preferences.homeFeedRows,
                      heroCatalogId = uiState.preferences.homeHeroCatalogId,
                    )
                  }
                },
                onPreferredStreamQualityChange = viewModel::setPreferredStreamQuality,
                onAutoResolveStreamsChange = viewModel::setAutoResolveStreams,
                onAutoFailoverStreamsChange = viewModel::setAutoFailoverStreams,
                onResetSourceHealth = viewModel::resetSourceHealth,
                onSaveAndVerifyTmdbKey = viewModel::saveAndVerifyTmdbApiKey,
                onClearTmdbKey = viewModel::clearTmdbApiKey,
                onSaveFanartApiKey = viewModel::saveFanartApiKey,
                onClearFanartApiKey = viewModel::clearFanartApiKey,
                onSaveOmdbApiKey = viewModel::saveOmdbApiKey,
                onClearOmdbApiKey = viewModel::clearOmdbApiKey,
                onSaveUserProfile = { profile -> viewModel.saveUserProfile(profile) },
                onProfileLanguageChange = viewModel::setProfileLanguage,
                onHomeHeroCatalogIdChange = viewModel::setHomeHeroCatalogId,
                onWatchedThresholdPercentChange = viewModel::setWatchedThresholdPercent,
                onSwitchProfileSlot = viewModel::switchProfileSlot,
                onCreateProfileSlot = viewModel::createNewProfileSlot,
                onDeleteProfileSlot = viewModel::deleteProfileSlot,
                onBuildVaultBackupJson = viewModel::buildVaultBackupJson,
                onRestoreVaultJson = viewModel::restoreVaultBackupJson,
                onReopenOnboarding = viewModel::reopenOnboarding,
                onAddCloudStreamRepo = viewModel::addCloudStreamRepo,
                onRefreshCloudStreamRepos = viewModel::refreshCloudStreamRepos,
                onRefreshSingleCloudStreamRepo = viewModel::refreshSingleCloudStreamRepo,
                onRemoveCloudStreamRepo = viewModel::removeCloudStreamRepo,
                onToggleCloudStreamExtensionInstalled = viewModel::toggleCloudStreamExtensionInstalled,
                onToggleCloudStreamExtensionEnabled = viewModel::toggleCloudStreamExtensionEnabled,
                onToggleCloudStreamExtensionShowOnHome = viewModel::toggleCloudStreamExtensionShowOnHome,
                onToggleCloudStreamCatalogRowOnHome = viewModel::toggleCloudStreamCatalogRowOnHome,
                onOpenCloudStreamCatalog = vodViewModel::openCloudStreamCatalog,
                onSaveGlobalStreamFormat = viewModel::saveGlobalStreamFormat,
                onSavePerAddonStreamFormat = viewModel::savePerAddonStreamFormat,
                onSkipButtonsChange = viewModel::setSkipButtonsEnabled,
                onAutoSkipIntroChange = viewModel::setAutoSkipIntroEnabled,
                onShowPosterTitlesChange = viewModel::setShowPosterTitles,
                onShowHomeCardTypeChange = viewModel::setShowHomeCardType,
                onShowHomeCardYearChange = viewModel::setShowHomeCardYear,
                onShowHomeCardRatingChange = viewModel::setShowHomeCardRating,
                onHideHomeCardMetadataChange = viewModel::setHideHomeCardMetadata,
                onProgressBarStyleChange = viewModel::setProgressBarStyle,
                onProgressBarColorModeChange = viewModel::setProgressBarColorMode,
                onProgressBarThicknessPercentChange = viewModel::setProgressBarThicknessPercent,
                onProgressBarKnobStyleChange = viewModel::setProgressBarKnobStyle,
                onProgressBarRightTimeModeChange = viewModel::setProgressBarRightTimeMode,
                onToggleAllAddonHomeRows = viewModel::setAllAddonHomeRowsEnabled,
                onToggleAddonSourceGroup = viewModel::setAddonSourceGroupEnabled,
                onShowHomeContinueWatchingChange = viewModel::setShowHomeContinueWatching,
                onShowHomeLiveNowChange = viewModel::setShowHomeLiveNow,
                onShowHomeActorsChange = viewModel::setShowHomeActors,
                onShowHomePlatformsChange = viewModel::setShowHomePlatforms,
                onShowHomeProductionHousesChange = viewModel::setShowHomeProductionHouses,
                onHomeCatalogLayoutChange = viewModel::setHomeCatalogLayout,
                onEpisodeCardStyleChange = viewModel::setEpisodeCardStyle,
                onJumpToHomeCatalog = { viewModel.selectTab(AppTab.HOME) },
                openSourcesToken = uiState.settingsOpenSourcesToken,
                onClearCacheMessage = viewModel::showBanner,
                updateStatusText = updateSettingsStatus,
                isCheckingForUpdate = updateState is AppUpdateUiState.Checking,
                onCheckForUpdates = {
                  updateScope.launch { appUpdateManager.checkForUpdates(isManual = true) }
                },
              )
            }
          }
        }
      }
      }

      val activeCsBrowser = vodState.cloudStreamCatalogBrowser
      AnimatedVisibility(
        visible = activeCsBrowser != null && !inPipMode,
        enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 14 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 10 },
        modifier = Modifier.fillMaxSize(),
      ) {
        if (activeCsBrowser != null) {
          val liveExt =
            uiState.preferences.cloudStreamExtensions.firstOrNull { it.id == activeCsBrowser.extension.id }
              ?: activeCsBrowser.extension
          val checkedSet = liveExt.homeCatalogSections.toSet()
          CloudStreamCatalogBrowserOverlay(
            state = activeCsBrowser,
            selectedHomeSections = checkedSet,
            cornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
            onToggleRowOnHome = { sectionTitle ->
              val currentlyChecked = checkedSet.any { it.equals(sectionTitle, ignoreCase = true) }
              viewModel.toggleCloudStreamCatalogRowOnHome(liveExt.id, sectionTitle)
              val matchedSection = activeCsBrowser.sections.firstOrNull { it.title == sectionTitle }
              if (matchedSection != null) {
                vodViewModel.cacheCloudStreamHomeRowToggle(liveExt, matchedSection, nowChecked = !currentlyChecked)
              }
            },
            onSelectItem = { csItem ->
              vodViewModel.openDetail(
                item = csItem,
                cncManifestUrl = uiState.preferences.addonManifestUrl,
                vodAddons = uiState.preferences.vodAddons,
              )
            },
            onClose = vodViewModel::closeCloudStreamCatalog,
          )
        }
      }

      // Title Detail Overlay (Movies / Series / Anime / Kids) with smooth transition revealing Mini Player on dismiss
      var retainedVodDetail by remember { mutableStateOf<VodDetailState?>(null) }
      if (vodState.detail != null) {
        retainedVodDetail = vodState.detail
      }
      AnimatedVisibility(
        visible = vodState.detail != null && !uiState.player.isExpanded,
        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 12 },
        exit = fadeOut(tween(220)) + slideOutVertically(tween(250)) { it / 4 },
        modifier = Modifier.fillMaxSize(),
      ) {
        val activeDetail = vodState.detail ?: retainedVodDetail
        if (activeDetail != null) {
        val detailType = activeDetail.meta?.type ?: activeDetail.item.type
        val detailTitle = activeDetail.meta?.name?.ifBlank { activeDetail.item.name } ?: activeDetail.item.name
        val isSaved =
          uiState.preferences.libraryItems.any {
            it.id == activeDetail.item.id && it.type == detailType
          }
        val activeStatus =
          uiState.preferences.vodWatchStatuses[vodContentKey(detailType, activeDetail.item.id)]
        VodDetailOverlay(
          detail = activeDetail,
          isSavedInLibrary = isSaved,
          watchStatus = activeStatus,
          watchedEpisodeIds = uiState.preferences.watchedEpisodeIds,
          activeStreamUrl = uiState.player.activeStreamUrl,
          onClose = vodViewModel::closeDetail,
          onToggleLibrary = viewModel::toggleLibraryItem,
          onEnsureInLibrary = viewModel::ensureLibraryItem,
          onToggleWatched = {
            viewModel.toggleVodWatched(detailType, activeDetail.item.id, detailTitle)
          },
          onSetWatchStatus = { status ->
            viewModel.setVodWatchStatus(detailType, activeDetail.item.id, detailTitle, status)
          },
          onToggleEpisodeWatched = viewModel::toggleEpisodeWatched,
          onSelectSeason = vodViewModel::selectDetailSeason,
          onSelectEpisode = { ep ->
            vodViewModel.selectDetailEpisode(
              episode = ep,
              cncManifestUrl = uiState.preferences.addonManifestUrl,
              vodAddons = uiState.preferences.vodAddons,
            )
          },
          onRefreshStreams = {
            vodViewModel.refreshDetailStreams(
              cncManifestUrl = uiState.preferences.addonManifestUrl,
              vodAddons = uiState.preferences.vodAddons,
            )
          },
          onPlayStream = { title, subtitle, posterUrl, stream, allStreams, idx, cw ->
            vodViewModel.pinDetailAsActivePlayback(activeDetail)
            viewModel.playResolvedVodStream(
              title = title,
              subtitle = subtitle,
              posterUrl = posterUrl,
              stream = stream,
              allStreams = allStreams,
              selectedIndex = idx,
              continueWatching = cw,
              vodSourceResults = activeDetail.sourceResults,
              isSeriesVod = detailType.equals("series", ignoreCase = true),
            )
          },
          onSaveDownload = viewModel::queueDownloadItem,
          onConsumeAutoOpenSources = vodViewModel::consumeAutoOpenSources,
          onOpenCastMember = { member ->
            vodViewModel.openCastMember(member, uiState.preferences.vodAddons)
          },
          showStreamSourceLogos = uiState.preferences.showStreamSourceLogos,
          episodeCardStyle = uiState.preferences.episodeCardStyle,
          onEpisodeCardStyleChange = viewModel::setEpisodeCardStyle,
          pinnedRowIds =
            remember(uiState.preferences.favoriteEntities) {
              uiState.preferences.favoriteEntities.map { it.pinnedRowId() }.toSet()
            },
          onTogglePinEntity = viewModel::togglePinEntityToHome,
          onOpenEntity = vodViewModel::openProductionOrPlatform,
        )
        }
      }

      if (showMoreSheet) {
        MoreNavBottomSheet(
          onDismiss = { showMoreSheet = false },
          onSelectTab = { tab -> viewModel.selectTab(tab) },
        )
      }

      if (showProfileSwitcher) {
        ProfileSwitcherDialog(
          slots = uiState.preferences.profileSlots,
          activeSlotId = uiState.preferences.activeProfileSlotId,
          onSwitchProfile = viewModel::switchProfileSlot,
          onCreateNewProfile = {
            showProfileSwitcher = false
            openAddProfileFlow?.invoke()
          },
          onDeleteProfile = viewModel::deleteProfileSlot,
          onOpenProfileSettings = { viewModel.selectTab(AppTab.SETTINGS) },
          onDismiss = { showProfileSwitcher = false },
        )
      }

      // Draggable In-App Floating PiP Video Window (when enabled in Settings)
      val activePlayer = exoPlayer
      if (showInAppPipWindow && activeChannel != null && activePlayer != null) {
        InAppFloatingPipPlayer(
          channel = activeChannel,
          exoPlayer = activePlayer,
          isPlaying = uiState.player.isPlaying,
          isVod = isActiveVod,
          onTogglePlayPause = { viewModel.setPlayingState(!uiState.player.isPlaying) },
          onExpand = { viewModel.setPlayerExpanded(true) },
          onDismiss = viewModel::closePlayer,
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .navigationBarsPadding()
              .padding(end = 16.dp, bottom = 102.dp),
        )
      }
    }

    // Expanded / Fullscreen / System PiP Player Layer
    val expandedPlayer = exoPlayer
    AnimatedVisibility(
      visible = (uiState.player.isExpanded || inPipMode) && activeChannel != null && expandedPlayer != null,
      enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (expandedPlayer != null) {
      val upNextPreloadedForTarget =
        nextSeriesEpisode != null && vodState.upNextPreparedEpisodeId == nextSeriesEpisode.id
      val upNextSourcesCount =
        if (upNextPreloadedForTarget) vodState.upNextSourceResults.sumOf { it.streams.size } else 0
      LiveTvPlayerOverlay(
        uiState = uiState,
        exoPlayer = expandedPlayer,
        inPipMode = inPipMode,
        vodPositionMs = vodPositionState.longValue,
        vodDurationMs = vodDurationState.longValue,
        onSeekTo = ::seekToPosition,
        onCollapse = {
          if (isActiveVod && vodPositionState.longValue > 2_000L) {
            viewModel.updateActiveVodProgress(
              positionMs = vodPositionState.longValue,
              durationMs = vodDurationState.longValue,
            )
          }
          viewModel.setPlayerExpanded(false)
        },
        onToggleFullscreen = { viewModel.setFullscreen(!uiState.player.isFullscreen) },
        onEnterPip = onRequestPip,
        onTogglePlayPause = { viewModel.setPlayingState(!uiState.player.isPlaying) },
        onStepChannel = viewModel::stepChannel,
        onSeekRelative = ::seekRelative,
        onPlayChannel = { viewModel.playChannel(it, expandPlayer = true) },
        onTuneByNumber = viewModel::playChannelByNumber,
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleKeypad = viewModel::toggleKeypad,
        onDismissKeypad = viewModel::dismissKeypad,
        onCycleAspectMode = viewModel::cycleAspectMode,
        onSelectQuality = viewModel::setStreamQuality,
        onSelectAudioTrack = ::applyAudioTrack,
        onSelectSubtitleTrack = ::applySubtitleTrack,
        onRegisterExternalSubtitle = ::registerExternalSubtitle,
        onAttachExternalSubtitle = ::attachExternalSubtitle,
        onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
        onSelectPlaybackSpeed = viewModel::setPlaybackSpeed,
        onSelectSleepTimer = viewModel::setSleepTimer,
        onSelectStreamSource = viewModel::selectResolvedStream,
        onRetryStream = viewModel::retryActiveStream,
        onSelectVideoTrack = ::applyVideoTrack,
        onSelectVodQualityVariant = viewModel::switchVodQualityVariant,
        showStreamSourceLogos = uiState.preferences.showStreamSourceLogos,
        vodDetail = vodState.detail ?: vodState.activePlaybackDetail,
        watchedEpisodeIds = uiState.preferences.watchedEpisodeIds,
        onToggleEpisodeWatched = viewModel::toggleEpisodeWatched,
        onSelectVodSeason = vodViewModel::selectDetailSeason,
        onSelectAndPlayVodEpisode = playSeriesEpisode,
        onRefreshVodStreams = {
          vodViewModel.refreshDetailStreams(
            cncManifestUrl = uiState.preferences.addonManifestUrl,
            vodAddons = uiState.preferences.vodAddons,
          )
        },
        onSaveVodDownload = viewModel::queueDownloadItem,
        onOpenCastMember = { member ->
          vodViewModel.openCastMember(member, uiState.preferences.vodAddons)
        },
        upNextEpisode = if (upNextActive && !upNextDismissedForKey) nextSeriesEpisode else null,
        upNextCountdownSeconds = upNextCountdownSeconds,
        upNextSourcesLoading = upNextPreloadedForTarget && vodState.upNextSourcesLoading,
        upNextSourcesChecked = upNextPreloadedForTarget && vodState.upNextSourcesChecked,
        upNextSourcesCount = upNextSourcesCount,
        onPlayUpNext = {
          val target = nextSeriesEpisode
          if (target != null) {
            upNextAttemptActive = true
            val isPreparedWithStreams =
              vodState.upNextPreparedEpisodeId == target.id &&
                vodState.upNextSourceResults.any { it.streams.isNotEmpty() }
            if (isPreparedWithStreams) {
              launchPreloadedNextEpisode(target)
            } else {
              // Fast path: invoke the exact same direct-episode handler used when tapping the episode card
              // (locked to the currently active provider/addon first).
              upNextActive = false
              playSeriesEpisode(target)
            }
          }
        },
        onDismissUpNext = {
          upNextDismissedForKey = true
          dismissedOutroForKey = true
          upNextActive = false
          vodViewModel.clearUpNextPreload()
        },
        activeIntroDbSegment = activeIntroDbSegment,
        hasNextEpisodeForOutro = nextSeriesEpisode != null,
        onToggleProgressBarRightTimeMode = viewModel::toggleProgressBarRightTimeMode,
        onEpisodeCardStyleChange = viewModel::setEpisodeCardStyle,
        onSkipIntroDbSegment = { seg ->
          if (seg.type == IntroDbSegmentType.OUTRO && nextSeriesEpisode != null) {
            val target = nextSeriesEpisode
            val ready =
              vodState.upNextPreparedEpisodeId == target.id &&
                vodState.upNextSourceResults.any { it.streams.isNotEmpty() }
            if (ready) {
              launchPreloadedNextEpisode(target)
            } else {
              playSeriesEpisode(target)
            }
          } else {
            seekToPosition(seg.endMs)
            viewModel.showBanner("Skipped ${seg.type.name.lowercase().replace('_', '-')}")
          }
        },
        openSourcesToken = openPlayerSourcesToken,
      )
      }
    }

    // Cast Member Details & Paginated Filmography Overlay (rendered above detail & player overlays)
    val activeCastState = vodState.castDetail
    AnimatedVisibility(
      visible = activeCastState != null && !inPipMode,
      enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 14 },
      exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 10 },
      modifier = Modifier.fillMaxSize(),
    ) {
      if (activeCastState != null) {
        val castMemberForFav =
          remember(activeCastState.member, activeCastState.detail) {
            activeCastState.member.copy(
              name = activeCastState.detail?.name?.ifBlank { activeCastState.member.name } ?: activeCastState.member.name,
              role = activeCastState.detail?.role ?: activeCastState.member.role,
              photoUrl = activeCastState.detail?.photoUrl ?: activeCastState.member.photoUrl,
            )
          }
        val isActorFav =
          remember(uiState.preferences.favoriteActors, castMemberForFav.name) {
            uiState.preferences.favoriteActors.any {
              it.name.equals(castMemberForFav.name, ignoreCase = true)
            }
          }
        CastDetailOverlay(
          castState = activeCastState,
          isFavorite = isActorFav,
          onToggleFavorite = { viewModel.toggleFavoriteActor(castMemberForFav) },
          onClose = vodViewModel::closeCastDetail,
          onLoadMoreCredits = vodViewModel::loadMoreCastCredits,
          onSelectCredit = { credit ->
            vodViewModel.closeCastDetail()
            if (uiState.player.isExpanded) {
              viewModel.setPlayerExpanded(false)
            }
            vodViewModel.openDetail(
              item = credit,
              cncManifestUrl = uiState.preferences.addonManifestUrl,
              vodAddons = uiState.preferences.vodAddons,
            )
          },
        )
      }
    }

    val activeEntityState = vodState.entityBrowser
    AnimatedVisibility(
      visible = activeEntityState != null && !inPipMode,
      enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 14 },
      exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 10 },
      modifier = Modifier.fillMaxSize(),
    ) {
      if (activeEntityState != null) {
        val isPinned =
          remember(uiState.preferences.favoriteEntities, activeEntityState.entity) {
            uiState.preferences.favoriteEntities.any {
              it.pinnedRowId() == activeEntityState.entity.pinnedRowId()
            }
          }
        TmdbEntityBrowserOverlay(
          state = activeEntityState,
          isPinnedToHome = isPinned,
          cornerRadiusDp = uiState.preferences.catalogCornerRadiusDp,
          onTogglePinToHome = { viewModel.togglePinEntityToHome(activeEntityState.entity) },
          onSelectItem = { clicked ->
            vodViewModel.closeEntityBrowser()
            if (uiState.player.isExpanded) {
              viewModel.setPlayerExpanded(false)
            }
            vodViewModel.openDetail(
              item = clicked,
              cncManifestUrl = uiState.preferences.addonManifestUrl,
              vodAddons = uiState.preferences.vodAddons,
            )
          },
          onClose = vodViewModel::closeEntityBrowser,
        )
      }
    }

    // Floating double-tap Back exit pill toast above the bottom dock
    AnimatedVisibility(
      visible = showExitToast && !inPipMode,
      enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
      exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 },
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = if (showMusicMiniBar) 176.dp else 104.dp)
          .testTag("home_exit_toast"),
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF18181B).copy(alpha = 0.94f),
        border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 14.dp,
      ) {
        Text(
          text = "Press back again to exit",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
          color = Color.White,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
        )
      }
    }

    if (!inPipMode) {
      val isUpdateModalActive =
        updateState is AppUpdateUiState.UpdateAvailable ||
          updateState is AppUpdateUiState.Downloading ||
          updateState is AppUpdateUiState.ReadyToInstall ||
          updateState is AppUpdateUiState.Error

      WhatsNewModalOverlay(
        whatsNew = if (isUpdateModalActive) null else whatsNewState,
        onDismiss = appUpdateManager::dismissWhatsNew,
      )

      UpdateAvailableModalOverlay(
        state = updateState,
        onStartUpdate = {
          val targetInfo =
            when (val current = updateState) {
              is AppUpdateUiState.UpdateAvailable -> current.info
              is AppUpdateUiState.Error -> current.info
              else -> null
            } ?: return@UpdateAvailableModalOverlay
          val job = updateScope.launch { appUpdateManager.startInAppDownload(targetInfo) }
          appUpdateManager.attachDownloadJob(job)
        },
        onInstallClick = {
          val ready = updateState as? AppUpdateUiState.ReadyToInstall ?: return@UpdateAvailableModalOverlay
          appUpdateManager.launchApkInstaller(activity ?: context, ready.apkFile)
        },
        onOpenUnknownSources = {
          appUpdateManager.openUnknownSourcesSettings(activity ?: context)
        },
        onDismiss = appUpdateManager::dismissUpdateModal,
      )
    }
  }
}
