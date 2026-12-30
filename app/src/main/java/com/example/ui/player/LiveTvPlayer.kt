package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.ProgressBarColorMode
import com.example.ui.components.CustomizableVodScrubBar
import com.example.ui.components.extractCoverDominantColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.addon.IntroDbSegment
import com.example.data.addon.IntroDbSegmentType
import com.example.data.addon.StremioVideo
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.data.model.AudioTrackOption
import com.example.data.model.BarSurfaceStyle
import com.example.data.model.Channel
import com.example.data.model.EpisodeCardStyleOption
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.text.CueGroup
import com.example.data.addon.StremioAddonClient
import com.example.data.model.AddonSubtitleOption
import com.example.data.model.SubtitlePositionAnchor
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoAspectMode
import com.example.data.model.VideoTrackOption
import com.example.data.model.effectiveCategory
import com.example.data.model.formatPlaybackSpeed
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.withTimeoutOrNull
import com.example.data.parser.UniversalChannelCategorizer
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.ChannelNumberPill
import com.example.ui.components.ExpandableSynopsisText
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VodTitleLogoOrText
import com.example.ui.components.horizontalDepthScale
import com.example.ui.components.playerOverlayBorder
import com.example.ui.components.playerOverlayBrush
import com.example.ui.screens.CastAvatarCard
import com.example.ui.screens.DetailInfoRow
import com.example.ui.screens.EpisodeCompactRow
import com.example.ui.screens.EpisodeThumbnailCard
import com.example.ui.screens.VodSourcesFullScreenPage
import com.example.ui.screens.VodSourcesModalSheet
import com.example.ui.screens.YoutubeTrailerCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaExtendedColors
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.StreamQuality
import com.example.ui.viewmodel.VodDetailState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class GestureHudKind {
  SEEK_BACKWARD,
  SEEK_FORWARD,
  BRIGHTNESS,
  VOLUME,
}

private fun Context.findActivity(): Activity? {
  var current: Context? = this
  while (current is ContextWrapper) {
    if (current is Activity) return current
    current = current.baseContext
  }
  return null
}

@OptIn(UnstableApi::class)
private fun VideoAspectMode.toResizeMode(): Int =
  when (this) {
    VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoAspectMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    VideoAspectMode.WIDE -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
  }

@OptIn(UnstableApi::class)
private fun applyVideoAspectScaling(
  playerView: PlayerView,
  exoPlayer: ExoPlayer,
  aspectMode: VideoAspectMode,
) {
  val targetResize = aspectMode.toResizeMode()
  if (playerView.resizeMode != targetResize) {
    playerView.resizeMode = targetResize
  }
  val contentFrame = playerView.findViewById<AspectRatioFrameLayout?>(androidx.media3.ui.R.id.exo_content_frame)
  contentFrame?.clipChildren = false
  contentFrame?.clipToPadding = false
  contentFrame?.resizeMode = targetResize
  contentFrame?.requestLayout()

  val surfaceView: View? = playerView.videoSurfaceView
  if (surfaceView != null) {
    val containerW = playerView.width.toFloat()
    val containerH = playerView.height.toFloat()
    val videoSize = exoPlayer.videoSize
    val videoW =
      if (videoSize.width > 0 && videoSize.height > 0) {
        videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio.coerceAtLeast(0.1f)
      } else {
        16f
      }
    val videoH = if (videoSize.height > 0) videoSize.height.toFloat() else 9f
    val containerRatio = if (containerW > 0f && containerH > 0f) containerW / containerH else 16f / 9f
    val videoRatio = (videoW / videoH).coerceAtLeast(0.1f)

    val (targetScaleX, targetScaleY) =
      when (aspectMode) {
        VideoAspectMode.FIT -> 1f to 1f
        VideoAspectMode.STRETCH -> 1f to 1f
        VideoAspectMode.WIDE -> {
          if (containerRatio > videoRatio * 1.03f) {
            (containerRatio / videoRatio).coerceIn(1.15f, 1.45f) to 1f
          } else {
            1.22f to 1f
          }
        }
        VideoAspectMode.ZOOM -> 1f to 1f
      }

    // Center pivot on the video surface so scaling never shifts subtitles or controls.
    if (surfaceView.width > 0 && surfaceView.height > 0) {
      surfaceView.pivotX = surfaceView.width / 2f
      surfaceView.pivotY = surfaceView.height / 2f
    }
    surfaceView.scaleX = targetScaleX
    surfaceView.scaleY = targetScaleY
    surfaceView.requestLayout()
    surfaceView.invalidate()
  }
  playerView.requestLayout()
  playerView.invalidate()
}

@OptIn(UnstableApi::class)
private fun applySubtitleStyle(
  playerView: PlayerView,
  style: SubtitleStyleConfig,
  hideNativeForSyncedOverlay: Boolean = false,
) {
  val subView = playerView.subtitleView ?: return
  val nextVisibility = if (hideNativeForSyncedOverlay) View.INVISIBLE else View.VISIBLE
  if (subView.visibility != nextVisibility) {
    subView.visibility = nextVisibility
  }
  val sanitized = style.sanitized()
  val bgAlpha = ((sanitized.bgOpacityPercent / 100f) * 255f).toInt().coerceIn(0, 255)
  val rawBg = sanitized.bgColorHex.toInt()
  val bgColor =
    android.graphics.Color.argb(
      bgAlpha,
      android.graphics.Color.red(rawBg),
      android.graphics.Color.green(rawBg),
      android.graphics.Color.blue(rawBg),
    )
  val fgAlpha = ((sanitized.textOpacityPercent / 100f) * 255f).toInt().coerceIn(0, 255)
  val rawFg = sanitized.textColorHex.toInt()
  val fgColor =
    android.graphics.Color.argb(
      fgAlpha,
      android.graphics.Color.red(rawFg),
      android.graphics.Color.green(rawFg),
      android.graphics.Color.blue(rawFg),
    )
  val outlineAlpha = ((sanitized.outlineOpacityPercent / 100f) * 255f).toInt().coerceIn(0, 255)
  val rawOutline = sanitized.outlineColorHex.toInt()
  val edgeColor =
    android.graphics.Color.argb(
      outlineAlpha,
      android.graphics.Color.red(rawOutline),
      android.graphics.Color.green(rawOutline),
      android.graphics.Color.blue(rawOutline),
    )
  val edgeType =
    when (sanitized.edgeStyle) {
      com.example.data.model.SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
      com.example.data.model.SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
      com.example.data.model.SubtitleEdgeStyle.SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
      com.example.data.model.SubtitleEdgeStyle.RAISED -> CaptionStyleCompat.EDGE_TYPE_RAISED
      com.example.data.model.SubtitleEdgeStyle.OUTLINE_SHADOW -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
    }
  val captionStyle =
    CaptionStyleCompat(
      fgColor,
      bgColor,
      android.graphics.Color.TRANSPARENT,
      edgeType,
      edgeColor,
      resolveSubtitleTypeface(sanitized, playerView.context.applicationContext),
    )
  subView.setStyle(captionStyle)
  subView.setFractionalTextSize(sanitized.resolvedFractionalTextSize())
  subView.setBottomPaddingFraction(sanitized.bottomOffsetPercent / 100f)
}

@OptIn(UnstableApi::class)
@Composable
fun LiveTvVideoSurface(
  exoPlayer: ExoPlayer,
  aspectMode: VideoAspectMode = VideoAspectMode.FIT,
  keepScreenOn: Boolean = false,
  subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
  hideNativeSubtitles: Boolean = false,
  modifier: Modifier = Modifier,
) {
  var latestAspectMode by remember { mutableStateOf(aspectMode) }
  latestAspectMode = aspectMode
  var boundPlayerView by remember { mutableStateOf<PlayerView?>(null) }
  var lastAppliedSubState by remember { mutableStateOf<Pair<SubtitleStyleConfig, Boolean>?>(null) }
  var lastAppliedAspect by remember { mutableStateOf<VideoAspectMode?>(null) }

  DisposableEffect(exoPlayer, boundPlayerView) {
    val pv = boundPlayerView
    if (pv == null) {
      return@DisposableEffect onDispose {}
    }
    val videoListener =
      object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: VideoSize) {
          applyVideoAspectScaling(pv, exoPlayer, latestAspectMode)
        }
      }
    val layoutListener =
      View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
          applyVideoAspectScaling(pv, exoPlayer, latestAspectMode)
        }
      }
    exoPlayer.addListener(videoListener)
    pv.addOnLayoutChangeListener(layoutListener)
    pv.post { applyVideoAspectScaling(pv, exoPlayer, latestAspectMode) }
    onDispose {
      exoPlayer.removeListener(videoListener)
      pv.removeOnLayoutChangeListener(layoutListener)
    }
  }

  AndroidView(
    factory = { ctx ->
      (LayoutInflater.from(ctx).inflate(R.layout.nova_player_view, null, false) as PlayerView).apply {
        useController = false
        clipChildren = true
        clipToPadding = true
        resizeMode = aspectMode.toResizeMode()
        this.keepScreenOn = keepScreenOn
        layoutParams =
          FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        player = exoPlayer
        boundPlayerView = this
        val sanitized = subtitleStyle.sanitized()
        applySubtitleStyle(this, sanitized, hideNativeSubtitles)
        lastAppliedSubState = sanitized to hideNativeSubtitles
        lastAppliedAspect = aspectMode
        post { applyVideoAspectScaling(this, exoPlayer, aspectMode) }
      }
    },
    update = { view ->
      if (boundPlayerView !== view) {
        boundPlayerView = view
      }
      if (view.player !== exoPlayer) {
        view.player = exoPlayer
      }
      if (view.keepScreenOn != keepScreenOn) {
        view.keepScreenOn = keepScreenOn
      }
      val sanitized = subtitleStyle.sanitized()
      val nextSubState = sanitized to hideNativeSubtitles
      if (lastAppliedSubState != nextSubState) {
        lastAppliedSubState = nextSubState
        applySubtitleStyle(view, sanitized, hideNativeSubtitles)
      }
      if (lastAppliedAspect != aspectMode) {
        lastAppliedAspect = aspectMode
        applyVideoAspectScaling(view, exoPlayer, aspectMode)
      }
    },
    onRelease = { view ->
      view.keepScreenOn = false
      view.player = null
      if (boundPlayerView === view) {
        boundPlayerView = null
      }
    },
    modifier = modifier.clipToBounds().background(Color.Black),
  )
}

@Composable
fun LiveTvPlayerOverlay(
  uiState: MainUiState,
  exoPlayer: ExoPlayer,
  inPipMode: Boolean,
  vodPositionMs: Long = 0L,
  vodDurationMs: Long = 0L,
  onSeekTo: (Long) -> Unit = {},
  onCollapse: () -> Unit,
  onToggleFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onStepChannel: (Int) -> Unit,
  onSeekRelative: (Long) -> Unit,
  onPlayChannel: (Channel) -> Unit,
  onTuneByNumber: (Int) -> Boolean,
  onToggleFavorite: (Channel) -> Unit,
  onToggleKeypad: () -> Unit,
  onDismissKeypad: () -> Unit,
  onCycleAspectMode: () -> Unit,
  onSelectQuality: (StreamQuality) -> Unit,
  onSelectAudioTrack: (AudioTrackOption?) -> Unit,
  onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit = {},
  onRegisterExternalSubtitle: (SubtitleTrackOption) -> Unit = {},
  onAttachExternalSubtitle: (Uri, String, String?, Boolean, String, String) -> Unit = { _, _, _, _, _, _ -> },
  onUpdateSubtitleStyle: (SubtitleStyleConfig) -> Unit = {},
  onSelectPlaybackSpeed: (Float) -> Unit = {},
  onSelectSleepTimer: (Int?) -> Unit,
  onSelectStreamSource: (Int) -> Unit,
  onRetryStream: () -> Unit,
  onSelectVideoTrack: (VideoTrackOption?) -> Unit = {},
  onSelectVodQualityVariant: (VodStreamItem) -> Unit = {},
  showStreamSourceLogos: Boolean = true,
  vodDetail: VodDetailState? = null,
  watchedEpisodeIds: Set<String> = emptySet(),
  onToggleEpisodeWatched: (String) -> Unit = {},
  onSelectVodSeason: (Int) -> Unit = {},
  onSelectAndPlayVodEpisode: (StremioVideo) -> Unit = {},
  onRefreshVodStreams: () -> Unit = {},
  onSaveVodDownload: (VodDownloadItem) -> Unit = {},
  onOpenCastMember: (VodCastMember) -> Unit = {},
  upNextEpisode: StremioVideo? = null,
  upNextCountdownSeconds: Int = 0,
  upNextSourcesLoading: Boolean = false,
  upNextSourcesChecked: Boolean = false,
  upNextSourcesCount: Int = 0,
  onPlayUpNext: () -> Unit = {},
  onDismissUpNext: () -> Unit = {},
  activeIntroDbSegment: IntroDbSegment? = null,
  hasNextEpisodeForOutro: Boolean = false,
  onSkipIntroDbSegment: (IntroDbSegment) -> Unit = {},
  onToggleProgressBarRightTimeMode: () -> Unit = {},
  onEpisodeCardStyleChange: (EpisodeCardStyleOption) -> Unit = {},
  openSourcesToken: Int = 0,
  modifier: Modifier = Modifier,
) {
  val channel = uiState.player.activeChannel ?: return
  val isVodStream =
    uiState.player.isVod || channel.playlistId == -1L || channel.groupTitle == "VOD"
  val colors = NovaTheme.colors
  val overlayStyle = uiState.preferences.playerOverlayStyle
  val prefs = uiState.preferences
  val context = LocalContext.current
  val currentCoverUrl =
    remember(vodDetail?.meta?.poster, vodDetail?.meta?.background, vodDetail?.item?.poster, vodDetail?.item?.background, channel.logoUrl) {
      vodDetail?.meta?.poster?.takeIf { it.isNotBlank() }
        ?: vodDetail?.meta?.background?.takeIf { it.isNotBlank() }
        ?: vodDetail?.item?.poster?.takeIf { it.isNotBlank() }
        ?: vodDetail?.item?.background?.takeIf { it.isNotBlank() }
        ?: channel.logoUrl?.takeIf { it.isNotBlank() }
    }
  var coverBarColor by remember { mutableStateOf<Color?>(null) }
  LaunchedEffect(currentCoverUrl, prefs.progressBarColorMode) {
    coverBarColor =
      if (prefs.progressBarColorMode == ProgressBarColorMode.FROM_COVER) {
        extractCoverDominantColor(context, currentCoverUrl)
      } else {
        null
      }
  }
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val activity = remember(context) { context.findActivity() }
  val lifecycleOwner = LocalLifecycleOwner.current
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  val aspectMode = uiState.player.aspectMode
  var isAppResumed by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  var playerPlaybackActive by remember(exoPlayer) {
    mutableStateOf(
      exoPlayer.isPlaying ||
        (exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING)
    )
  }
  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          playerPlaybackActive =
            isPlaying ||
              (exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          playerPlaybackActive =
            exoPlayer.isPlaying ||
              (exoPlayer.playWhenReady && playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          playerPlaybackActive =
            exoPlayer.isPlaying ||
              (playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING)
        }
      }
    exoPlayer.addListener(listener)
    onDispose { exoPlayer.removeListener(listener) }
  }
  val shouldKeepScreenOn =
    (isAppResumed || inPipMode) &&
      uiState.player.playerError == null &&
      (uiState.player.isPlaying || playerPlaybackActive || uiState.player.isBuffering || uiState.player.isResolvingStream)
  DisposableEffect(activity, lifecycleOwner, shouldKeepScreenOn) {
    val window = activity?.window
    fun syncWakeLock(active: Boolean) {
      if (window == null) return
      if (active) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }
    syncWakeLock(shouldKeepScreenOn)
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> {
            isAppResumed = true
            syncWakeLock(shouldKeepScreenOn)
          }
          Lifecycle.Event.ON_PAUSE,
          Lifecycle.Event.ON_STOP -> {
            isAppResumed = false
            if (!inPipMode) {
              syncWakeLock(false)
            }
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      syncWakeLock(false)
    }
  }
  val combinedVodSources =
    remember(vodDetail?.sourceResults, uiState.player.vodSourceResults) {
      val fromDetail = vodDetail?.sourceResults.orEmpty()
      if (fromDetail.isNotEmpty()) fromDetail else uiState.player.vodSourceResults
    }
  val groupedQualityVariants =
    remember(combinedVodSources, uiState.player.activeStreamUrl) {
      VodStreamParser.findGroupedVariantsForUrl(
        sourceResults = combinedVodSources,
        activeUrl = uiState.player.activeStreamUrl,
      )
    }
  val audioStreamVariants =
    remember(combinedVodSources, uiState.player.activeStreamUrl) {
      VodStreamParser.findAudioStreamVariants(
        sourceResults = combinedVodSources,
        activeUrl = uiState.player.activeStreamUrl,
      )
    }
  val activeResolutionLabel =
    remember(
      groupedQualityVariants,
      uiState.player.activeStreamUrl,
      uiState.player.videoTracks,
      uiState.player.selectedVideoTrackId,
      uiState.player.quality,
      uiState.player.detectedResolution,
    ) {
      val groupedMatch =
        groupedQualityVariants.firstOrNull { it.stream.url == uiState.player.activeStreamUrl }
      val explicitHlsMatch =
        uiState.player.selectedVideoTrackId?.let { id ->
          uiState.player.videoTracks.firstOrNull { it.id == id }
        }
      val activeHlsTrack =
        explicitHlsMatch ?: uiState.player.videoTracks.firstOrNull { it.isSelected }
      val detectedLabel = uiState.player.detectedResolution?.takeIf { it.isNotBlank() }
      when {
        explicitHlsMatch != null -> explicitHlsMatch.label.substringBefore(" ")
        uiState.player.videoTracks.size > 1 && activeHlsTrack != null ->
          activeHlsTrack.label.substringBefore(" ")
        detectedLabel != null -> detectedLabel.substringBefore(" ")
        groupedMatch != null -> groupedMatch.qualityBadge.substringBefore(" ")
        activeHlsTrack != null -> activeHlsTrack.label.substringBefore(" ")
        uiState.player.quality != StreamQuality.AUTO ->
          uiState.player.quality.label.substringBefore(" ")
        else -> "Auto"
      }
    }
  val portraitDragY = remember(channel.id, uiState.player.isFullscreen) { Animatable(0f) }
  val maxCollapseDragPx = with(density) { 260.dp.toPx() }
  val collapseThresholdPx = with(density) { 88.dp.toPx() }
  val videoSurface =
    remember(exoPlayer) {
      movableContentOf<VideoSurfaceParams> { params ->
        LiveTvVideoSurface(
          exoPlayer = exoPlayer,
          aspectMode = params.aspectMode,
          keepScreenOn = params.keepScreenOn,
          subtitleStyle = params.subtitleStyle,
          hideNativeSubtitles = params.hideNativeSubtitles,
          modifier = params.modifier,
        )
      }
    }

  var showFullscreenStrip by remember { mutableStateOf(false) }
  var forceShowFsEpisodeSheet by remember(uiState.player.isFullscreen, channel.id) {
    mutableStateOf(false)
  }
  var showFullScreenSourcesPage by remember(uiState.player.isFullscreen, channel.id) {
    mutableStateOf(false)
  }
  val hasFsEpisodeList =
    isVodStream && (uiState.player.isSeriesVod || vodDetail?.meta?.videos.orEmpty().isNotEmpty())
  var pauseDrawerDismissed by remember(channel.id, uiState.player.isFullscreen) {
    mutableStateOf(false)
  }
  var hasStartedOrPausedOnce by remember(channel.id) { mutableStateOf(false) }
  LaunchedEffect(uiState.player.isPlaying, exoPlayer.playbackState) {
    if (uiState.player.isPlaying) {
      hasStartedOrPausedOnce = true
      pauseDrawerDismissed = false
    } else if (exoPlayer.playbackState == Player.STATE_ENDED) {
      hasStartedOrPausedOnce = true
    }
  }
  val autoPausedDetailsVisible =
    uiState.player.isFullscreen &&
      isVodStream &&
      !inPipMode &&
      !uiState.player.isPlaying &&
      hasStartedOrPausedOnce &&
      !uiState.player.isResolvingStream &&
      uiState.player.playerError == null &&
      !showFullscreenStrip &&
      !uiState.player.showKeypad &&
      !pauseDrawerDismissed
  val showFullscreenPausedDetails =
    uiState.player.isFullscreen &&
      isVodStream &&
      !inPipMode &&
      !showFullscreenStrip &&
      !uiState.player.showKeypad &&
      !showFullScreenSourcesPage &&
      (forceShowFsEpisodeSheet || autoPausedDetailsVisible)

  BackHandler(enabled = !inPipMode && uiState.player.isExpanded) {
    when {
      showFullScreenSourcesPage -> showFullScreenSourcesPage = false
      uiState.player.showKeypad -> onDismissKeypad()
      showFullscreenPausedDetails -> {
        forceShowFsEpisodeSheet = false
        pauseDrawerDismissed = true
      }
      showFullscreenStrip -> showFullscreenStrip = false
      uiState.player.isFullscreen -> onToggleFullscreen()
      else -> onCollapse()
    }
  }

  if (inPipMode) {
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
      videoSurface(
        VideoSurfaceParams(
          modifier = Modifier.fillMaxSize(),
          aspectMode = VideoAspectMode.FIT,
          keepScreenOn = shouldKeepScreenOn,
          subtitleStyle = prefs.subtitleStyle,
          hideNativeSubtitles = false,
        )
      )
    }
    return
  }

  var controlsVisible by remember { mutableStateOf(true) }
  var showQualityDialog by remember { mutableStateOf(false) }
  var showAudioDialog by remember { mutableStateOf(false) }
  var showSubtitleDialog by remember { mutableStateOf(false) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showSourcesDialog by remember { mutableStateOf(false) }
  var isHolding2x by remember { mutableStateOf(false) }
  val subtitleClient = remember { StremioAddonClient() }
  var addonSubtitles by remember(channel.id, vodDetail?.selectedEpisode?.id) {
    mutableStateOf<List<AddonSubtitleOption>>(emptyList())
  }
  var isLoadingAddonSubs by remember(channel.id, vodDetail?.selectedEpisode?.id) {
    mutableStateOf(false)
  }
  var addonSubsLoadedOnce by remember(channel.id, vodDetail?.selectedEpisode?.id) {
    mutableStateOf(false)
  }
  var downloadingAddonSubId by remember { mutableStateOf<String?>(null) }
  var addonSubsError by remember(channel.id, vodDetail?.selectedEpisode?.id) {
    mutableStateOf<String?>(null)
  }

  fun refreshAddonSubtitles() {
    val rawImdb =
      vodDetail?.meta?.resolvedImdbId()
        ?: channel.addonMetaId?.takeIf { it.startsWith("tt", ignoreCase = true) }
        ?: vodDetail?.item?.id?.takeIf { it.startsWith("tt", ignoreCase = true) }
        ?: vodDetail?.meta?.id?.takeIf { it.isNotBlank() }
        ?: channel.addonMetaId?.takeIf { it.isNotBlank() }
    if (rawImdb.isNullOrBlank()) {
      addonSubsError = "No IMDb ID available for this stream to query subtitle addons."
      addonSubsLoadedOnce = true
      return
    }
    val mediaType =
      if (uiState.player.isSeriesVod || vodDetail?.meta?.type.equals("series", ignoreCase = true)) "series"
      else "movie"
    val selEp = vodDetail?.selectedEpisode
    val seasonNum = selEp?.season
    val epNum = selEp?.resolvedEpisodeNumber?.takeIf { it > 0 }
    isLoadingAddonSubs = true
    addonSubsError = null
    scope.launch {
      val results =
        runCatching {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            subtitleClient.fetchAddonSubtitlesForMedia(
              addons = prefs.vodAddons,
              mediaType = mediaType,
              imdbOrMetaId = rawImdb,
              season = seasonNum,
              episode = epNum,
            )
          }
        }.getOrElse { err ->
          addonSubsError = "Failed to query subtitle addons: ${err.localizedMessage ?: "Network error"}"
          emptyList()
        }
      addonSubtitles = results
      if (results.isEmpty() && addonSubsError == null) {
        addonSubsError = "No matching addon subtitles found. Enable a subtitle addon (e.g. OpenSubtitles v3) in Addons."
      }
      isLoadingAddonSubs = false
      addonSubsLoadedOnce = true
    }
  }

  LaunchedEffect(showSubtitleDialog) {
    if (showSubtitleDialog && !addonSubsLoadedOnce && !isLoadingAddonSubs) {
      refreshAddonSubtitles()
    }
  }

  val parsedExternalCueCache =
    remember(channel.id, vodDetail?.selectedEpisode?.id) {
      androidx.compose.runtime.mutableStateMapOf<String, List<TimedSubtitleCue>>()
    }

  val localSubtitlePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
      val displayName =
        runCatching {
          context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
          }
        }.getOrNull()
          ?.takeIf { it.isNotBlank() }
          ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
          ?: "Local Subtitle"
      val isVtt = displayName.lowercase().endsWith(".vtt")
      val trackId = "local:${Integer.toHexString(uri.toString().hashCode())}"
      scope.launch {
        val cues = SubtitleSyncHelper.loadLocalSubtitleCues(context, uri.toString())
        if (cues.isEmpty()) {
          Toast.makeText(context, "No readable subtitle cues found in $displayName", Toast.LENGTH_LONG).show()
          return@launch
        }
        parsedExternalCueCache[trackId] = cues
        val extTrack =
          SubtitleTrackOption(
            id = trackId,
            label = displayName,
            language = prefs.subtitleStyle.preferredLanguage,
            isSelected = true,
            isSupported = true,
            isExternal = true,
            externalUrl = uri.toString(),
            sourceLabel = "Local file",
            mimeType = if (isVtt) "text/vtt" else "application/x-subrip",
          )
        onRegisterExternalSubtitle(extTrack)
        Toast.makeText(context, "Loaded subtitle: $displayName (${cues.size} cues)", Toast.LENGTH_SHORT).show()
      }
    }

  val customFontPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      scope.launch {
        val imported = importCustomSubtitleFont(context, uri)
        if (imported == null) {
          Toast.makeText(context, "Unable to import font. Select a valid .ttf or .otf file.", Toast.LENGTH_LONG).show()
        } else {
          val (path, label) = imported
          onUpdateSubtitleStyle(
            prefs.subtitleStyle.copy(
              fontOption = com.example.data.model.SubtitleFontOption.CUSTOM,
              customFontPath = path,
              customFontName = label,
            )
          )
          Toast.makeText(context, "Imported font: $label", Toast.LENGTH_SHORT).show()
        }
      }
    }

  val activePlaybackSpeed = uiState.player.playbackSpeed.coerceIn(0.5f, 2f)
  val selectedExternalSubTrack =
    remember(uiState.player.subtitleTracks, uiState.player.selectedSubtitleTrackId) {
      uiState.player.subtitleTracks.firstOrNull {
        it.id == uiState.player.selectedSubtitleTrackId && it.isExternal
      }
    }
  val cachedCuesForSelected = selectedExternalSubTrack?.id?.let { parsedExternalCueCache[it] }
  var loadedFallbackCues by remember(selectedExternalSubTrack?.id, selectedExternalSubTrack?.externalUrl) {
    mutableStateOf<List<TimedSubtitleCue>>(emptyList())
  }
  LaunchedEffect(selectedExternalSubTrack?.id, selectedExternalSubTrack?.externalUrl) {
    val track = selectedExternalSubTrack ?: run {
      loadedFallbackCues = emptyList()
      return@LaunchedEffect
    }
    if (!parsedExternalCueCache[track.id].isNullOrEmpty()) {
      loadedFallbackCues = emptyList()
      return@LaunchedEffect
    }
    val subUrl = track.externalUrl
    val loaded =
      when {
        subUrl.isNullOrBlank() -> emptyList()
        subUrl.startsWith("content://", true) || subUrl.startsWith("file://", true) ->
          SubtitleSyncHelper.loadLocalSubtitleCues(context, subUrl)
        else -> SubtitleSyncHelper.loadExternalSubtitleCues(subUrl, uiState.player.activeStreamHeaders)
      }
    if (loaded.isNotEmpty()) {
      parsedExternalCueCache[track.id] = loaded
    }
    loadedFallbackCues = loaded
  }
  LaunchedEffect(context) {
    SubtitleTypefaceCache.preloadAll(context)
  }
  var liveSubtitleStyleDraft by remember { mutableStateOf<SubtitleStyleConfig?>(null) }
  LaunchedEffect(prefs.subtitleStyle) {
    liveSubtitleStyleDraft = null
  }
  val effectiveSubtitleStyle =
    remember(liveSubtitleStyleDraft, prefs.subtitleStyle) {
      (liveSubtitleStyleDraft ?: prefs.subtitleStyle).sanitized()
    }
  var embeddedTextCue by remember(channel.id, uiState.player.selectedSubtitleTrackId) {
    mutableStateOf<String?>(null)
  }
  var embeddedCueHasText by remember(channel.id, uiState.player.selectedSubtitleTrackId) {
    mutableStateOf(false)
  }
  DisposableEffect(exoPlayer) {
    val cueListener =
      object : Player.Listener {
        override fun onCues(cueGroup: CueGroup) {
          val textLines =
            cueGroup.cues.mapNotNull { cue ->
              if (cue.bitmap != null) null
              else cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            }
          if (textLines.isNotEmpty()) {
            embeddedCueHasText = true
            embeddedTextCue = textLines.joinToString("\n")
          } else {
            val hasBitmap = cueGroup.cues.any { it.bitmap != null }
            if (hasBitmap) {
              embeddedCueHasText = false
            }
            embeddedTextCue = null
          }
        }
      }
    exoPlayer.addListener(cueListener)
    onDispose { exoPlayer.removeListener(cueListener) }
  }
  val externalSubCues = cachedCuesForSelected?.takeIf { it.isNotEmpty() } ?: loadedFallbackCues
  val useLiveSyncedExternalOverlay = selectedExternalSubTrack != null
  var liveSubtitlePosMs by remember(channel.id, selectedExternalSubTrack?.id) {
    mutableStateOf(runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(vodPositionMs))
  }
  LaunchedEffect(exoPlayer, useLiveSyncedExternalOverlay, uiState.player.isPlaying, vodPositionMs) {
    if (!useLiveSyncedExternalOverlay) return@LaunchedEffect
    liveSubtitlePosMs = runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(vodPositionMs)
    while (useLiveSyncedExternalOverlay) {
      liveSubtitlePosMs = runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(vodPositionMs)
      kotlinx.coroutines.delay(if (uiState.player.isPlaying) 120L else 350L)
    }
  }
  LaunchedEffect(exoPlayer, activePlaybackSpeed, isHolding2x) {
    val targetSpeed = if (isHolding2x) 2f else activePlaybackSpeed
    runCatching { exoPlayer.playbackParameters = PlaybackParameters(targetSpeed) }
  }
  val activeExternalCueText =
    remember(externalSubCues, liveSubtitlePosMs, effectiveSubtitleStyle.syncOffsetMs, useLiveSyncedExternalOverlay) {
      if (!useLiveSyncedExternalOverlay) null
      else {
        SubtitleSyncHelper.findActiveCueText(
          cues = externalSubCues,
          positionMs = liveSubtitlePosMs,
          syncOffsetMs = effectiveSubtitleStyle.syncOffsetMs,
        )
      }
    }
  val activeDisplayedCueText =
    if (useLiveSyncedExternalOverlay) activeExternalCueText
    else if (uiState.player.selectedSubtitleTrackId != null) embeddedTextCue
    else null
  val previewExternalCueText =
    remember(externalSubCues, liveSubtitlePosMs, effectiveSubtitleStyle.syncOffsetMs, useLiveSyncedExternalOverlay) {
      if (!useLiveSyncedExternalOverlay) null
      else {
        SubtitleSyncHelper.findPreviewCueText(
          cues = externalSubCues,
          positionMs = liveSubtitlePosMs,
          syncOffsetMs = effectiveSubtitleStyle.syncOffsetMs,
        )
      }
    }
  LaunchedEffect(openSourcesToken) {
    if (openSourcesToken > 0) {
      showSourcesDialog = true
    }
  }
  var showSleepDialog by remember { mutableStateOf(false) }
  var activeHudKind by remember { mutableStateOf<GestureHudKind?>(null) }
  var hudPercent by remember { mutableFloatStateOf(0.5f) }
  var hudNonce by remember { mutableStateOf(0) }
  var seekAccumulatedSeconds by remember { mutableStateOf(0) }
  var seekHudNonce by remember { mutableStateOf(0) }
  var aspectHudVisible by remember { mutableStateOf(false) }
  var hasObservedInitialAspect by remember { mutableStateOf(false) }
  LaunchedEffect(aspectMode) {
    if (!hasObservedInitialAspect) {
      hasObservedInitialAspect = true
    } else {
      aspectHudVisible = true
      delay(1300L)
      aspectHudVisible = false
    }
  }
  val isSeekHudVisible =
    activeHudKind == GestureHudKind.SEEK_BACKWARD || activeHudKind == GestureHudKind.SEEK_FORWARD
  var selectedDrawerCategory by remember { mutableStateOf("All") }
  var selectedFullscreenCategory by remember { mutableStateOf("All") }
  var compactEpisodes by remember(uiState.preferences.episodeCardStyle) {
    mutableStateOf(uiState.preferences.episodeCardStyle == EpisodeCardStyleOption.COMPACT)
  }

  // Source-scoped channels for both Portrait drawer and Fullscreen channel strip
  val smartAuto = uiState.preferences.smartAutoCategorization
  val sourceChannels = uiState.playerSourceChannels
  val sourceCategories =
    remember(sourceChannels, smartAuto) {
      val raw = sourceChannels.map { it.effectiveCategory(smartAuto) }.distinct()
      val sorted =
        if (smartAuto) UniversalChannelCategorizer.sortCategories(raw)
        else raw.sortedBy { it.lowercase() }
      listOf("All") + sorted
    }

  LaunchedEffect(channel.providerTag, channel.playlistId, sourceCategories) {
    if (selectedDrawerCategory !in sourceCategories) {
      selectedDrawerCategory = "All"
    }
    if (selectedFullscreenCategory !in sourceCategories) {
      selectedFullscreenCategory = "All"
    }
  }

  // Gesture accumulators
  var currentBrightness by remember {
    val initial = activity?.window?.attributes?.screenBrightness ?: 0.6f
    mutableFloatStateOf(if (initial < 0f) 0.6f else initial)
  }
  var volumeAccumulator by remember {
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    mutableFloatStateOf(curVol.toFloat() / maxVol.toFloat())
  }
  var horizontalDragSum by remember { mutableFloatStateOf(0f) }

  val controlsHideDelayMs = uiState.preferences.controlsHideSeconds.coerceIn(3, 15) * 1000L
  val seekStepSeconds = uiState.preferences.seekStepSeconds.coerceIn(5, 30)
  val seekDeltaMs = seekStepSeconds * 1000L

  LaunchedEffect(
    controlsVisible,
    uiState.player.isPlaying,
    uiState.player.showKeypad,
    showFullscreenStrip,
    controlsHideDelayMs,
  ) {
    if (controlsVisible && uiState.player.isPlaying && !uiState.player.showKeypad && !showFullscreenStrip) {
      delay(controlsHideDelayMs)
      controlsVisible = false
    }
  }

  LaunchedEffect(uiState.player.isFullscreen) {
    showFullscreenStrip = false
  }

  val triggerSeekWithHud: (Int) -> Unit = { direction ->
    val targetKind =
      if (direction < 0) GestureHudKind.SEEK_BACKWARD else GestureHudKind.SEEK_FORWARD
    seekAccumulatedSeconds =
      if (activeHudKind == targetKind) seekAccumulatedSeconds + seekStepSeconds
      else seekStepSeconds
    activeHudKind = targetKind
    seekHudNonce++
    onSeekRelative(direction * seekDeltaMs)
  }

  LaunchedEffect(hudNonce) {
    if (
      activeHudKind == GestureHudKind.BRIGHTNESS ||
        activeHudKind == GestureHudKind.VOLUME
    ) {
      delay(1200L)
      if (
        activeHudKind == GestureHudKind.BRIGHTNESS ||
          activeHudKind == GestureHudKind.VOLUME
      ) {
        activeHudKind = null
      }
    }
  }

  LaunchedEffect(seekHudNonce) {
    if (
      activeHudKind == GestureHudKind.SEEK_BACKWARD ||
        activeHudKind == GestureHudKind.SEEK_FORWARD
    ) {
      delay(950L)
      if (
        activeHudKind == GestureHudKind.SEEK_BACKWARD ||
          activeHudKind == GestureHudKind.SEEK_FORWARD
      ) {
        activeHudKind = null
        seekAccumulatedSeconds = 0
      }
    }
  }

  val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
  val nowMs = uiState.currentTimeMs
  val progress =
    if (channel.programEndMs > channel.programStartMs) {
      ((nowMs - channel.programStartMs).toFloat() /
          (channel.programEndMs - channel.programStartMs).toFloat())
        .coerceIn(0.05f, 1f)
    } else {
      0.5f
    }

  val playerSurfaceBox: @Composable (Modifier) -> Unit = { boxModifier ->
    Box(
      modifier =
        boxModifier
          .clipToBounds()
          .background(Color.Black)
          .pointerInput(
            channel.id,
            isVodStream,
            uiState.player.isSeekable,
            uiState.player.showKeypad,
            showFullscreenStrip,
            uiState.preferences.doubleTapPlayPauseEnabled,
            seekStepSeconds,
          ) {
            detectTapGestures(
              onTap = { offset ->
                val width = size.width.toFloat().coerceAtLeast(1f)
                val fraction = offset.x / width
                val canSeek = isVodStream || uiState.player.isSeekable
                when {
                  uiState.player.showKeypad -> onDismissKeypad()
                  showFullscreenStrip -> showFullscreenStrip = false
                  canSeek && activeHudKind == GestureHudKind.SEEK_BACKWARD && fraction < 0.35f ->
                    triggerSeekWithHud(-1)
                  canSeek && activeHudKind == GestureHudKind.SEEK_FORWARD && fraction > 0.65f ->
                    triggerSeekWithHud(1)
                  else -> controlsVisible = !controlsVisible
                }
              },
              onDoubleTap = { offset ->
                val width = size.width.toFloat().coerceAtLeast(1f)
                val fraction = offset.x / width
                val canSeek = isVodStream || uiState.player.isSeekable
                when {
                  uiState.player.showKeypad -> onDismissKeypad()
                  canSeek && fraction < 0.35f -> triggerSeekWithHud(-1)
                  canSeek && fraction > 0.65f -> triggerSeekWithHud(1)
                  uiState.preferences.doubleTapPlayPauseEnabled -> onTogglePlayPause()
                  else -> controlsVisible = !controlsVisible
                }
              },
            )
          }
          .pointerInput(channel.id, exoPlayer, activePlaybackSpeed) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val slop = viewConfiguration.touchSlop
              val startPos = down.position
              val pointerId = down.id
              var cancelled = false
              val stayedDown =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: run {
                      cancelled = true
                      return@withTimeoutOrNull false
                    }
                    if (!change.pressed) {
                      cancelled = true
                      return@withTimeoutOrNull false
                    }
                    val dx = change.position.x - startPos.x
                    val dy = change.position.y - startPos.y
                    if (hypot(dx, dy) > slop) {
                      cancelled = true
                      return@withTimeoutOrNull false
                    }
                  }
                }
              if (stayedDown == null && !cancelled) {
                isHolding2x = true
                try {
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) break
                  }
                } finally {
                  isHolding2x = false
                }
              }
            }
          }
          .pointerInput(
            channel.id,
            isVodStream,
            uiState.player.isFullscreen,
            uiState.preferences.playerGesturesEnabled,
            uiState.preferences.swipeChannelSwitchEnabled,
          ) {
            val allowBrightVol = uiState.preferences.playerGesturesEnabled
            val allowSwipeSwitch = uiState.preferences.swipeChannelSwitchEnabled && !isVodStream
            val verticalDeadzonePx = 24.dp.toPx()
            val horizontalDeadzonePx = 20.dp.toPx()
            var isHorizontal = false
            var isVertical = false
            var determined = false
            var isCollapsePull = false
            var totalDragX = 0f
            var totalDragY = 0f
            var lastVolumeStep = -1
            detectDragGestures(
              onDragStart = {
                isHorizontal = false
                isVertical = false
                determined = false
                isCollapsePull = false
                totalDragX = 0f
                totalDragY = 0f
                horizontalDragSum = 0f
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                volumeAccumulator = curVol.toFloat() / maxVol.toFloat()
                lastVolumeStep = curVol
              },
              onDrag = { change, dragAmount ->
                totalDragX += dragAmount.x
                totalDragY += dragAmount.y
                if (!determined) {
                  val absX = abs(totalDragX)
                  val absY = abs(totalDragY)
                  if (absY >= verticalDeadzonePx && absY > absX * 1.5f) {
                    isVertical = true
                    if (!uiState.player.isFullscreen && totalDragY > 0f) {
                      isCollapsePull = true
                    }
                    determined = true
                  } else if (absX >= horizontalDeadzonePx && absX > absY * 1.5f) {
                    isHorizontal = true
                    determined = true
                  }
                }
                if (!determined) return@detectDragGestures
                if (isHorizontal) {
                  if (allowSwipeSwitch) {
                    change.consume()
                    horizontalDragSum += dragAmount.x
                  }
                } else if (isCollapsePull && !uiState.player.isFullscreen) {
                  change.consume()
                  scope.launch {
                    portraitDragY.snapTo(
                      (portraitDragY.value + dragAmount.y).coerceIn(0f, maxCollapseDragPx)
                    )
                  }
                } else if (isVertical && allowBrightVol) {
                  change.consume()
                  val delta = -dragAmount.y / size.height.coerceAtLeast(1)
                  val onLeftSide = change.position.x < size.width / 2f
                  if (onLeftSide) {
                    val nextBrightness = (currentBrightness + delta).coerceIn(0.05f, 1f)
                    if (abs(nextBrightness - currentBrightness) >= 0.005f) {
                      currentBrightness = nextBrightness
                      activity?.window?.let { win ->
                        val lp = win.attributes
                        lp.screenBrightness = currentBrightness
                        win.attributes = lp
                      }
                      activeHudKind = GestureHudKind.BRIGHTNESS
                      hudPercent = currentBrightness
                      hudNonce++
                    }
                  } else {
                    volumeAccumulator = (volumeAccumulator + delta).coerceIn(0f, 1f)
                    val maxVol =
                      audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val targetVol = (volumeAccumulator * maxVol).roundToInt().coerceIn(0, maxVol)
                    if (targetVol != lastVolumeStep) {
                      lastVolumeStep = targetVol
                      audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                      activeHudKind = GestureHudKind.VOLUME
                      hudPercent = targetVol.toFloat() / maxVol.toFloat()
                      hudNonce++
                    }
                  }
                }
              },
              onDragEnd = {
                if (isCollapsePull && !uiState.player.isFullscreen) {
                  if (portraitDragY.value >= collapseThresholdPx) {
                    onCollapse()
                  } else {
                    scope.launch {
                      portraitDragY.animateTo(
                        targetValue = 0f,
                        animationSpec =
                          spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                          ),
                      )
                    }
                  }
                } else if (allowSwipeSwitch && isHorizontal && abs(horizontalDragSum) > 120f) {
                  onStepChannel(if (horizontalDragSum < 0f) 1 else -1)
                }
              },
              onDragCancel = {
                if (isCollapsePull && !uiState.player.isFullscreen) {
                  scope.launch {
                    portraitDragY.animateTo(
                      targetValue = 0f,
                      animationSpec =
                        spring(
                          dampingRatio = Spring.DampingRatioNoBouncy,
                          stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                  }
                }
              },
            )
          }
    ) {
      videoSurface(
        VideoSurfaceParams(
          modifier = Modifier.fillMaxSize(),
          aspectMode = aspectMode,
          keepScreenOn = shouldKeepScreenOn,
          subtitleStyle = effectiveSubtitleStyle,
          hideNativeSubtitles =
            useLiveSyncedExternalOverlay ||
              (uiState.player.selectedSubtitleTrackId != null && embeddedCueHasText),
        )
      )

      // Unified 1:1 subtitle cue overlay (external SRT/VTT AND embedded text cues)
      // Honors every single field including font, spacing, outline, shadow, box, anchor, and bottom down to 0%.
      if (!activeDisplayedCueText.isNullOrBlank()) {
        val subStyle = effectiveSubtitleStyle
        val bottomPadFraction = (subStyle.bottomOffsetPercent.coerceIn(0, 45) / 100f)
        val anchorAlign =
          when (subStyle.positionAnchor) {
            SubtitlePositionAnchor.TOP -> Alignment.TopCenter
            SubtitlePositionAnchor.MIDDLE -> Alignment.Center
            SubtitlePositionAnchor.BOTTOM -> Alignment.BottomCenter
          }
        val edgePadDp = (bottomPadFraction * 260f + 4f).dp
        Box(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = 20.dp)
              .let { base ->
                when (subStyle.positionAnchor) {
                  SubtitlePositionAnchor.TOP -> base.padding(top = edgePadDp)
                  SubtitlePositionAnchor.MIDDLE -> base
                  SubtitlePositionAnchor.BOTTOM -> base.padding(bottom = edgePadDp)
                }
              },
          contentAlignment = anchorAlign,
        ) {
          StyledSubtitleTextBlock(
            text = activeDisplayedCueText,
            style = subStyle,
            baseSp = if (uiState.player.isFullscreen) 17.5f else 14.5f,
            modifier = Modifier.testTag("external_subtitle_overlay"),
          )
        }
      }

      // Floating "2x >>" badge during Hold-for-2x gesture
      AnimatedVisibility(
        visible = isHolding2x,
        enter = fadeIn(tween(110)),
        exit = fadeOut(tween(130)),
        modifier =
          Modifier.align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 18.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xD90E0E12),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          shadowElevation = 8.dp,
          modifier = Modifier.testTag("hold_2x_badge"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = "2x",
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                ),
              color = Color.White,
            )
            Icon(
              imageVector = SolarIcons.Bold.FastForward,
              contentDescription = "Playing at 2x speed",
              tint = colors.accentBlue,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // Smooth translucent dark dim scrim when paused/stopped or when player controls are visible
      val controlsOverlayActive = (controlsVisible || showFullscreenStrip) && !uiState.player.showKeypad
      val playerDimAlpha by
        animateFloatAsState(
          targetValue =
            when {
              !uiState.player.isPlaying && uiState.player.playerError == null -> 0.52f
              controlsOverlayActive -> 0.36f
              else -> 0f
            },
          animationSpec = tween(durationMillis = 220),
          label = "playerDimAlpha",
        )
      if (playerDimAlpha > 0.01f) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = playerDimAlpha))
              .testTag("player_pause_dim_scrim"),
        )
      }

      // Stream resolving / buffering indicator
      if (uiState.player.isResolvingStream && uiState.player.playerError == null) {
        Surface(
          modifier = Modifier.align(Alignment.Center).testTag("player_resolving_indicator"),
          shape = RoundedCornerShape(18.dp),
          color = Color.Transparent,
          border = playerOverlayBorder(overlayStyle, colors),
        ) {
          Row(
            modifier =
              Modifier.background(playerOverlayBrush(overlayStyle, colors))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = colors.accentBlue,
              strokeWidth = 2.5.dp,
            )
            Text(
              text = if (isVodStream) "Resolving stream…" else "Resolving live stream…",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
            )
          }
        }
      } else if (uiState.player.isBuffering && uiState.player.playerError == null) {
        CircularProgressIndicator(
          modifier = Modifier.align(Alignment.Center).size(38.dp),
          color = colors.accentBlue,
          strokeWidth = 3.dp,
        )
      }

      if (uiState.player.playerError != null) {
        Surface(
          modifier = Modifier.align(Alignment.Center).padding(20.dp),
          shape = RoundedCornerShape(18.dp),
          color = Color.Transparent,
          border = playerOverlayBorder(overlayStyle, colors),
        ) {
          Column(
            modifier =
              Modifier.background(playerOverlayBrush(overlayStyle, colors)).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Stream Unavailable",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            Text(
              text = uiState.player.playerError,
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.78f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              val retryFg = contrastingOnColor(colors.accentBlue)
              Surface(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onRetryStream),
                shape = RoundedCornerShape(999.dp),
                color = colors.accentBlue,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.Refresh,
                    contentDescription = "Retry",
                    tint = retryFg,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge,
                    color = retryFg,
                  )
                }
              }
              if (uiState.player.resolvedStreams.size > 1) {
                Surface(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(999.dp))
                      .clickable { showSourcesDialog = true },
                  shape = RoundedCornerShape(999.dp),
                  color = Color.White.copy(alpha = 0.16f),
                ) {
                  Text(
                    text = "Sources (${uiState.player.resolvedStreams.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Left / Right Double-Tap Seek Ripple + Side Badge (mutually exclusive with Volume/Brightness & clear of center controls)
      AnimatedVisibility(
        visible = activeHudKind == GestureHudKind.SEEK_BACKWARD,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.36f).fillMaxHeight(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.horizontalGradient(
                  listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.68f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            modifier = Modifier.testTag("player_seek_backward_hud"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Rewind,
                contentDescription = "Rewind",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "-${seekAccumulatedSeconds}s",
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                  ),
                color = Color.White,
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = activeHudKind == GestureHudKind.SEEK_FORWARD,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.36f).fillMaxHeight(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.horizontalGradient(
                  listOf(Color.Transparent, Color.White.copy(alpha = 0.14f))
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.68f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            modifier = Modifier.testTag("player_seek_forward_hud"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "+${seekAccumulatedSeconds}s",
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                  ),
                color = Color.White,
              )
              Icon(
                imageVector = SolarIcons.Linear.FastForward,
                contentDescription = "Fast forward",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }

      // Brightness / Volume HUD Pill (only appears on real vertical drag with value change)
      AnimatedVisibility(
        visible =
          activeHudKind == GestureHudKind.BRIGHTNESS ||
            activeHudKind == GestureHudKind.VOLUME,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.align(Alignment.Center),
      ) {
        val kind = activeHudKind ?: GestureHudKind.VOLUME
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.Transparent,
          border = playerOverlayBorder(overlayStyle, colors),
        ) {
          Row(
            modifier =
              Modifier.background(playerOverlayBrush(overlayStyle, colors))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector =
                if (kind == GestureHudKind.BRIGHTNESS) SolarIcons.Linear.Sun
                else SolarIcons.Linear.VolumeHigh,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text =
                "${if (kind == GestureHudKind.BRIGHTNESS) "Brightness" else "Volume"} ${(hudPercent * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
            )
          }
        }
      }

      // Aspect ratio quick-feedback pill on Fit / Stretch / Wide / Zoom switch
      AnimatedVisibility(
        visible = aspectHudVisible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.Transparent,
          border = playerOverlayBorder(overlayStyle, colors),
          modifier = Modifier.testTag("player_aspect_hud"),
        ) {
          Row(
            modifier =
              Modifier.background(playerOverlayBrush(overlayStyle, colors))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.AspectRatio,
              contentDescription = null,
              tint = colors.accentBlue,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Aspect: ${aspectMode.label}",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }
        }
      }

      // Controls Overlay (no gradient scrim in player)
      AnimatedVisibility(
        visible = (controlsVisible || showFullscreenStrip) && !uiState.player.showKeypad,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val containerMaxHeight = maxHeight
          Column(
            modifier =
              Modifier.fillMaxSize()
                .then(if (uiState.player.isFullscreen) Modifier.statusBarsPadding() else Modifier),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            if (!uiState.player.isFullscreen) {
              if (isVodStream) {
                // Clean Portrait VOD Top Bar: subtle swipe pill + bare white outline Back & Settings icons (no circular pills, no duplicate title pill)
                Column(modifier = Modifier.fillMaxWidth()) {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier.width(34.dp)
                          .height(3.5.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(Color.White.copy(alpha = 0.45f))
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    IconButton(
                      onClick = onCollapse,
                      modifier = Modifier.testTag("player_collapse_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                      )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                      onClick = { showQualityDialog = true },
                      modifier = Modifier.testTag("player_quality_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Settings,
                        contentDescription = "Player settings",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                }
              } else {
                // Live TV Portrait Top Bar: kept untouched with Solar icons
                Column(modifier = Modifier.fillMaxWidth()) {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier.width(34.dp)
                          .height(3.5.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(Color.White.copy(alpha = 0.5f))
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    IconButton(
                      onClick = onCollapse,
                      modifier = Modifier.testTag("player_collapse_button"),
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.ArrowLeft,
                          contentDescription = "Back",
                          tint = Color.White,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }

                    Box(
                      modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = RoundedCornerShape(999.dp),
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(7.dp),
                          modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                          ChannelLogoBox(channel = channel, width = 38.dp, height = 22.dp, cornerRadius = 6.dp)
                          Text(
                            text = channel.number.toString(),
                            style =
                              MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontFeatureSettings = "tnum",
                              ),
                            color = colors.accentBlue,
                            maxLines = 1,
                            softWrap = false,
                          )
                          Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                        }
                      }
                    }

                    IconButton(
                      onClick = { showQualityDialog = true },
                      modifier = Modifier.testTag("player_quality_button"),
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.Settings,
                          contentDescription = "Player settings",
                          tint = Color.White,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }
                }
              }
            } else if (isVodStream) {
              // Clean VOD Fullscreen Top Bar: bare white outline icons, NO floating pill container, NO duplicate Sources icon
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(
                      Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent)
                      )
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("fs_top_bar"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("player_collapse_button"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.ChevronDown,
                      contentDescription = "Minimize player",
                      tint = Color.White,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                  Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  if (hasFsEpisodeList) {
                    IconButton(
                      onClick = {
                        if (showFullscreenPausedDetails) {
                          forceShowFsEpisodeSheet = false
                          pauseDrawerDismissed = true
                        } else {
                          pauseDrawerDismissed = false
                          forceShowFsEpisodeSheet = true
                        }
                      },
                      modifier = Modifier.testTag("fs_episodes_list_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ListNumbered,
                        contentDescription = "Episode list",
                        tint = if (showFullscreenPausedDetails) colors.accentBlue else Color.White,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                  IconButton(
                    onClick = { showSourcesDialog = true },
                    modifier = Modifier.testTag("fs_sources_button"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Cloud,
                      contentDescription = "Sources",
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                  IconButton(
                    onClick = { showAudioDialog = true },
                    modifier = Modifier.testTag("fs_audio_button"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Audio,
                      contentDescription = "Audio track settings",
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                  Row(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCycleAspectMode)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("fs_aspect_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.AspectRatio,
                      contentDescription = "Aspect ratio",
                      tint = Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = aspectMode.label,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }
                  IconButton(
                    onClick = { showQualityDialog = true },
                    modifier = Modifier.testTag("fs_settings_button"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Settings,
                      contentDescription = "Player settings",
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }
            } else {
              // Fullscreen Live TV Rounded Top Pill Bar (untouched layout, Solar icons)
              Surface(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("fs_top_bar"),
                shape = RoundedCornerShape(999.dp),
                color = Color.Transparent,
                border = playerOverlayBorder(overlayStyle, colors),
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(playerOverlayBrush(overlayStyle, colors))
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    IconButton(
                      onClick = onCollapse,
                      modifier = Modifier.testTag("player_collapse_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ChevronDown,
                        contentDescription = "Minimize player",
                        tint = Color.White,
                      )
                    }
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.accentBlue))
                    Text(
                      text = "Ch ${channel.number}",
                      style =
                        MaterialTheme.typography.titleSmall.copy(
                          fontWeight = FontWeight.Bold,
                          letterSpacing = 0.8.sp,
                          fontFeatureSettings = "tnum",
                        ),
                      color = Color.White,
                    )
                    Text(
                      text = "· ${channel.name}",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = Color.White.copy(alpha = 0.9f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                      onClick = onToggleKeypad,
                      modifier = Modifier.testTag("fs_keypad_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Dialpad,
                        contentDescription = "Channel keypad",
                        tint = Color.White,
                      )
                    }
                    IconButton(
                      onClick = { showAudioDialog = true },
                      modifier = Modifier.testTag("fs_audio_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Audio,
                        contentDescription = "Audio track settings",
                        tint = Color.White,
                      )
                    }
                    Surface(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(999.dp))
                          .clickable(onClick = onCycleAspectMode)
                          .testTag("fs_aspect_button"),
                      shape = RoundedCornerShape(999.dp),
                      color =
                        when (overlayStyle) {
                          BarSurfaceStyle.SLIGHT_BLUR -> Color(0xFF3A4358).copy(alpha = 0.50f)
                          BarSurfaceStyle.GRADIENT -> Color(0xFF32394A)
                          else -> Color.White.copy(alpha = 0.14f)
                        },
                      border =
                        when (overlayStyle) {
                          BarSurfaceStyle.SLIGHT_BLUR -> null
                          BarSurfaceStyle.GRADIENT -> BorderStroke(0.85.dp, Color(0xFF4B556E))
                          else -> BorderStroke(0.85.dp, Color.White.copy(alpha = 0.22f))
                        },
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.AspectRatio,
                          contentDescription = "Aspect ratio",
                          tint = Color.White,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = aspectMode.label,
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = Color.White,
                        )
                      }
                    }
                    IconButton(
                      onClick = { showQualityDialog = true },
                      modifier = Modifier.testTag("fs_settings_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Settings,
                        contentDescription = "Player settings",
                        tint = Color.White,
                      )
                    }
                    IconButton(
                      onClick = { showFullscreenStrip = !showFullscreenStrip },
                      modifier = Modifier.testTag("fs_channels_drawer_toggle"),
                    ) {
                      Icon(
                        imageVector =
                          if (showFullscreenStrip) SolarIcons.Linear.ChevronUp
                          else SolarIcons.Linear.ChevronDown,
                        contentDescription = "Toggle channel list",
                        tint = if (showFullscreenStrip) colors.accentBlue else Color.White,
                      )
                    }
                    IconButton(
                      onClick = { onToggleFavorite(channel) },
                      modifier = Modifier.testTag("fs_star_button"),
                    ) {
                      Icon(
                        imageVector =
                          if (channel.isFavorite) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
                        contentDescription =
                          if (channel.isFavorite) "Remove star" else "Star channel",
                        tint = if (channel.isFavorite) colors.accentBlue else Color.White,
                      )
                    }
                  }
                }
              }
            }

            // 2. Middle Transport Region (temporarily hidden while seek feedback HUD is active so icons never overlap)
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              if ((!uiState.player.isFullscreen || !showFullscreenStrip) && !isSeekHudVisible) {
                Row(
                  modifier =
                    if (uiState.player.isFullscreen) Modifier.fillMaxWidth().padding(horizontal = 28.dp)
                    else Modifier,
                  horizontalArrangement =
                    if (uiState.player.isFullscreen && !isVodStream) Arrangement.SpaceBetween
                    else Arrangement.spacedBy(if (isVodStream) 28.dp else 16.dp, Alignment.CenterHorizontally),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (!isVodStream) {
                    IconButton(
                      onClick = { onStepChannel(-1) },
                      modifier = Modifier.testTag("player_prev_channel"),
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Bold.SkipPrevious,
                          contentDescription = "Previous channel",
                          tint = Color.White,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                  }
                  if (isVodStream || uiState.player.isSeekable) {
                    IconButton(
                      onClick = { triggerSeekWithHud(-1) },
                      modifier = Modifier.testTag("player_rewind_10"),
                    ) {
                      if (isVodStream) {
                        Icon(
                          imageVector = SolarIcons.Linear.Rewind,
                          contentDescription = "Rewind $seekStepSeconds seconds",
                          tint = Color.White,
                          modifier = Modifier.size(28.dp),
                        )
                      } else {
                        PlayerButtonPill(
                          overlayStyle = overlayStyle,
                          colors = colors,
                          shape = CircleShape,
                          modifier = Modifier.size(40.dp),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Bold.Rewind,
                            contentDescription = "Rewind $seekStepSeconds seconds",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                          )
                        }
                      }
                    }
                  }
                  Box(
                    modifier =
                      Modifier.size(if (uiState.player.isFullscreen) 56.dp else 50.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause"),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isVodStream) {
                      Icon(
                        imageVector =
                          if (uiState.player.isPlaying) SolarIcons.Linear.Pause else SolarIcons.Linear.Play,
                        contentDescription = if (uiState.player.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(if (uiState.player.isFullscreen) 38.dp else 34.dp),
                      )
                    } else {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(if (uiState.player.isFullscreen) 54.dp else 46.dp),
                      ) {
                        Icon(
                          imageVector =
                            if (uiState.player.isPlaying) SolarIcons.Bold.Pause else SolarIcons.Bold.Play,
                          contentDescription = if (uiState.player.isPlaying) "Pause" else "Play",
                          tint = Color.White,
                          modifier = Modifier.size(if (uiState.player.isFullscreen) 30.dp else 26.dp),
                        )
                      }
                    }
                  }
                  if (isVodStream || uiState.player.isSeekable) {
                    IconButton(
                      onClick = { triggerSeekWithHud(1) },
                      modifier = Modifier.testTag("player_forward_10"),
                    ) {
                      if (isVodStream) {
                        Icon(
                          imageVector = SolarIcons.Linear.FastForward,
                          contentDescription = "Forward $seekStepSeconds seconds",
                          tint = Color.White,
                          modifier = Modifier.size(28.dp),
                        )
                      } else {
                        PlayerButtonPill(
                          overlayStyle = overlayStyle,
                          colors = colors,
                          shape = CircleShape,
                          modifier = Modifier.size(40.dp),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Bold.FastForward,
                            contentDescription = "Forward $seekStepSeconds seconds",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                          )
                        }
                      }
                    }
                  }
                  if (!isVodStream) {
                    IconButton(
                      onClick = { onStepChannel(1) },
                      modifier = Modifier.testTag("player_next_channel"),
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Bold.SkipNext,
                          contentDescription = "Next channel",
                          tint = Color.White,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                  }
                }
              }
            }

            // 3. Bottom Control Region
            if (!uiState.player.isFullscreen) {
              if (isVodStream) {
                // Clean Portrait VOD Video Bottom Bar: optional resolution tag + bare white outline Fullscreen toggle (NO duplicate Cloud/Sources icon, NO pill behind Fullscreen)
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(
                        Brush.verticalGradient(
                          listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                        )
                      )
                      .padding(horizontal = 8.dp, vertical = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                      text = activeResolutionLabel,
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontWeight = FontWeight.Bold,
                          letterSpacing = 0.4.sp,
                        ),
                      color = Color.White.copy(alpha = 0.90f),
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clickable { showQualityDialog = true }
                          .padding(horizontal = 4.dp, vertical = 4.dp)
                          .testTag("player_quality_badge"),
                    )
                  }
                  IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("player_fullscreen_toggle"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Maximize,
                      contentDescription = "Enter fullscreen",
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              } else {
                // Live TV Portrait Bottom Row: Real Video Quality Badge on Left | Live Badge + Fullscreen Toggle on Right
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.padding(start = 4.dp)) {
                    val resLabel = uiState.player.detectedResolution
                    if (!resLabel.isNullOrBlank()) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("player_quality_badge"),
                      ) {
                        Text(
                          text = resLabel,
                          style =
                            MaterialTheme.typography.labelSmall.copy(
                              fontWeight = FontWeight.Bold,
                              letterSpacing = 0.4.sp,
                              fontFeatureSettings = "tnum",
                            ),
                          color = Color.White,
                          modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                      }
                    }
                  }
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFDC2626),
                      modifier = Modifier.testTag("player_live_badge"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        Box(
                          modifier = Modifier.size(6.dp).clip(CircleShape).background(Color.White)
                        )
                        Text(
                          text = "Live",
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          color = Color.White,
                        )
                      }
                    }
                    IconButton(
                      onClick = onToggleFullscreen,
                      modifier = Modifier.testTag("player_fullscreen_toggle"),
                    ) {
                      PlayerButtonPill(
                        overlayStyle = overlayStyle,
                        colors = colors,
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.Maximize,
                          contentDescription = "Enter fullscreen",
                          tint = Color.White,
                          modifier = Modifier.size(21.dp),
                        )
                      }
                    }
                  }
                }
              }
            } else if (showFullscreenStrip && !isVodStream) {
              // Fullscreen Bottom Channel List (hides the channel card while open, auto-hides on selection)
              val stripChannels =
                remember(sourceChannels, selectedFullscreenCategory, smartAuto) {
                  val filtered =
                    if (selectedFullscreenCategory == "All") sourceChannels
                    else sourceChannels.filter { it.effectiveCategory(smartAuto) == selectedFullscreenCategory }
                  val after = filtered.filter { it.number >= channel.number }
                  val before = filtered.filter { it.number < channel.number }
                  (after + before).take(140)
                }

              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
                    .testTag("fs_bottom_channel_strip"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                LazyRow(
                  contentPadding = PaddingValues(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  items(sourceCategories, key = { "fs_cat_$it" }) { cat ->
                    val active = cat == selectedFullscreenCategory
                    Surface(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(999.dp))
                          .clickable { selectedFullscreenCategory = cat },
                      shape = RoundedCornerShape(999.dp),
                      color = if (active) Color.White else Color.Transparent,
                      border =
                        if (active) null
                        else playerOverlayBorder(overlayStyle, colors),
                    ) {
                      Box(
                        modifier =
                          if (active) Modifier
                          else Modifier.background(playerOverlayBrush(overlayStyle, colors))
                      ) {
                        Text(
                          text = if (cat == "All") "All channels" else cat,
                          style = MaterialTheme.typography.labelLarge,
                          color = if (active) Color.Black else Color.White,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                      }
                    }
                  }
                }

                LazyRow(
                  contentPadding = PaddingValues(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  items(stripChannels, key = { "fs_ch_${it.id}" }) { ch ->
                    val active = ch.id == channel.id
                    Surface(
                      modifier =
                        Modifier.width(108.dp)
                          .clip(RoundedCornerShape(14.dp))
                          .clickable {
                            onPlayChannel(ch)
                            showFullscreenStrip = false
                          }
                          .testTag("fs_strip_channel_${ch.number}"),
                      shape = RoundedCornerShape(14.dp),
                      color = Color.Transparent,
                      border =
                        if (active) BorderStroke(1.5.dp, colors.accentBlue)
                        else playerOverlayBorder(overlayStyle, colors),
                    ) {
                      Column(
                        modifier =
                          Modifier.fillMaxWidth()
                            .background(playerOverlayBrush(overlayStyle, colors))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        ChannelLogoBox(
                          channel = ch,
                          width = 88.dp,
                          height = 48.dp,
                          cornerRadius = 10.dp,
                        )
                        Text(
                          text = "${ch.number} · ${ch.name}",
                          style =
                            MaterialTheme.typography.labelSmall.copy(
                              fontWeight = FontWeight.Bold,
                              letterSpacing = 0.8.sp,
                              fontFeatureSettings = "tnum",
                            ),
                          color = if (active) colors.accentBlue else Color.White,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            } else if (isVodStream) {
              // Fullscreen VOD Bottom Bar: clean gradient scrim over video, bare white outline icons, NO bordered box, NO LIVE badge
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(
                      Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                      )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("fs_vod_bottom_card"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = channel.name,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val sub = channel.currentProgramTitle.takeIf { it.isNotBlank() }
                    if (sub != null) {
                      Text(
                        text = sub,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = formatPlaybackSpeed(activePlaybackSpeed),
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontWeight = FontWeight.Bold,
                        ),
                      color =
                        if (abs(activePlaybackSpeed - 1f) > 0.01f) colors.accentBlue
                        else Color.White.copy(alpha = 0.88f),
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clickable { showSpeedDialog = true }
                          .padding(horizontal = 6.dp, vertical = 4.dp)
                          .testTag("fs_card_speed_button"),
                    )
                    Text(
                      text = "CC",
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontWeight = FontWeight.Bold,
                        ),
                      color =
                        if (uiState.player.selectedSubtitleTrackId != null) colors.accentBlue
                        else Color.White.copy(alpha = 0.88f),
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clickable { showSubtitleDialog = true }
                          .padding(horizontal = 6.dp, vertical = 4.dp)
                          .testTag("fs_card_subtitles_button"),
                    )
                    Text(
                      text = activeResolutionLabel,
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = Color.White.copy(alpha = 0.88f),
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clickable { showQualityDialog = true }
                          .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    IconButton(
                      onClick = onEnterPip,
                      modifier = Modifier.testTag("fs_card_pip_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Pip,
                        contentDescription = "Enter Picture-in-Picture",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                    IconButton(
                      onClick = onToggleFullscreen,
                      modifier = Modifier.testTag("fs_card_exit_fullscreen_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Minimize,
                        contentDescription = "Small screen mode",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                }

                CustomizableVodScrubBar(
                  positionMs = vodPositionMs,
                  durationMs = vodDurationMs,
                  style = prefs.progressBarStyle,
                  knobStyle = prefs.progressBarKnobStyle,
                  colorMode = prefs.progressBarColorMode,
                  thicknessPercent = prefs.progressBarThicknessPercent,
                  rightTimeMode = prefs.progressBarRightTimeMode,
                  themeAccent = colors.accentBlue,
                  coverColor = coverBarColor,
                  onSeekTo = onSeekTo,
                  onToggleRightTimeMode = onToggleProgressBarRightTimeMode,
                  compact = false,
                  onDarkBackdrop = true,
                  streamUrl = uiState.player.activeStreamUrl,
                  streamHeaders = uiState.player.activeStreamHeaders,
                  modifier = Modifier.fillMaxWidth().testTag("fs_vod_scrub_bar"),
                )
              }
            } else {
              // Fullscreen Live TV Bottom Region: optional bottom-left quality badge + Bottom Info Card
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val resLabel = uiState.player.detectedResolution
                if (!resLabel.isNullOrBlank()) {
                  PlayerButtonPill(
                    overlayStyle = overlayStyle,
                    colors = colors,
                    shape = RoundedCornerShape(999.dp),
                    modifier =
                      Modifier.padding(start = 16.dp).testTag("fs_player_quality_badge"),
                  ) {
                    Text(
                      text = resLabel,
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Bold,
                          letterSpacing = 0.4.sp,
                          fontFeatureSettings = "tnum",
                        ),
                      color = Color.White,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
              // Fullscreen Bottom Info Card (<= 48% display height, clean logo & title without stream details)
              Surface(
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(max = (containerMaxHeight * 0.48f).coerceAtLeast(136.dp))
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp)
                    .testTag("fs_bottom_info_card"),
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = playerOverlayBorder(overlayStyle, colors),
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(playerOverlayBrush(overlayStyle, colors))
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.spacedBy(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  // Left: Big rectangular rounded logo only (no stream details below)
                  ChannelLogoBox(
                    channel = channel,
                    width = 122.dp,
                    height = 70.dp,
                    cornerRadius = 14.dp,
                  )

                  // Right: Channel # + LIVE badge + PiP/Exit-fullscreen, Channel Name, Program & Progress
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        ChannelNumberPill(number = channel.number)
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = Color(0xFFDC2626).copy(alpha = 0.28f),
                          border = BorderStroke(0.75.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                          modifier = Modifier.testTag("fs_player_live_badge"),
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                          ) {
                            Box(
                              modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF4444))
                            )
                            Text(
                              text = "LIVE",
                              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                              color = Color.White,
                            )
                          }
                        }
                      }

                      Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                          onClick = onEnterPip,
                          modifier = Modifier.testTag("fs_card_pip_button"),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Linear.Pip,
                            contentDescription = "Enter Picture-in-Picture",
                            tint = Color.White,
                          )
                        }
                        IconButton(
                          onClick = onToggleFullscreen,
                          modifier = Modifier.testTag("fs_card_exit_fullscreen_button"),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Linear.Minimize,
                            contentDescription = "Small screen mode",
                            tint = Color.White,
                          )
                        }
                      }
                    }

                    Text(
                      text = channel.name,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        buildString {
                          val meta = channel.effectiveCategory(smartAuto)
                          append(meta)
                          if (smartAuto && channel.originalGroup.isNotBlank() && !channel.originalGroup.equals(meta, ignoreCase = true)) {
                            append(" · ${channel.originalGroup}")
                          }
                          append(" · ${channel.currentProgramTitle}")
                        },
                      style = MaterialTheme.typography.labelMedium,
                      color = colors.accentBlue,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    LinearProgressIndicator(
                      progress = { progress },
                      modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(999.dp)),
                      color = colors.accentBlue,
                      trackColor = Color.White.copy(alpha = 0.16f),
                    )
                  }
                }
              }
            }
          }
        }
      }
      }

      // Compact AMOLED IntroDB Skip Pill with thin 2dp built-in 3.5s progress bar (max 3 shows per segment)
      val activeSegKey =
        activeIntroDbSegment?.let { "${it.type.name}_${it.startMs}_${it.endMs}" }
      val skipPillProgress = remember { Animatable(1f) }
      var skipPillVisible by remember(activeSegKey) { mutableStateOf(activeSegKey != null) }
      var skipPillShowCount by remember(activeSegKey) {
        androidx.compose.runtime.mutableIntStateOf(if (activeSegKey != null) 1 else 0)
      }
      var skipPillConsumed by remember(activeSegKey) { mutableStateOf(false) }
      var skipPillRestartToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
      var prevControlsVisible by remember { mutableStateOf(controlsVisible) }

      LaunchedEffect(controlsVisible, activeSegKey) {
        if (controlsVisible && !prevControlsVisible && activeSegKey != null) {
          // Allow reappearing on screen tap up to 2 more times (max 3 total appearances per segment)
          if (!skipPillConsumed && skipPillShowCount < 3) {
            skipPillShowCount += 1
            skipPillVisible = true
            skipPillRestartToken += 1
          }
        }
        prevControlsVisible = controlsVisible
      }

      LaunchedEffect(activeSegKey, skipPillRestartToken) {
        if (activeSegKey == null) {
          skipPillVisible = false
          skipPillProgress.snapTo(1f)
          return@LaunchedEffect
        }
        if (skipPillVisible && !skipPillConsumed) {
          skipPillProgress.snapTo(1f)
          skipPillProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 3500, easing = LinearEasing),
          )
          skipPillVisible = false
        }
      }

      AnimatedVisibility(
        visible =
          isVodStream &&
            activeIntroDbSegment != null &&
            skipPillVisible &&
            !skipPillConsumed &&
            !inPipMode &&
            !uiState.player.showKeypad &&
            !showFullscreenPausedDetails,
        enter = slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(160)),
        exit = fadeOut(tween(240)),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(
              end = if (uiState.player.isFullscreen) 22.dp else 12.dp,
              bottom = if (uiState.player.isFullscreen) 84.dp else 44.dp,
            ),
      ) {
        val seg = activeIntroDbSegment
        if (seg != null) {
          val isOutroWithNext = seg.type == IntroDbSegmentType.OUTRO && hasNextEpisodeForOutro
          val pillLabel =
            if (isOutroWithNext) "Next Episode" else seg.type.defaultLabel
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xEC0B0B0F),
            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
            shadowElevation = 14.dp,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  skipPillConsumed = true
                  skipPillVisible = false
                  onSkipIntroDbSegment(seg)
                }
                .testTag("player_introdb_skip_pill"),
          ) {
            Column(
              modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector =
                    if (isOutroWithNext) SolarIcons.Bold.Play else SolarIcons.Linear.FastForward,
                  contentDescription = pillLabel,
                  tint = Color.White,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = pillLabel,
                  style =
                    MaterialTheme.typography.labelMedium.copy(
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.1.sp,
                    ),
                  color = Color.White,
                  maxLines = 1,
                  softWrap = false,
                )
              }
              // Thin 2dp built-in countdown bar clipped strictly to the compact pill width
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.14f)),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxHeight()
                      .fillMaxWidth(skipPillProgress.value.coerceIn(0f, 1f))
                      .background(colors.accentBlue),
                )
              }
            }
          }
        }
      }
    }
  }

  // Wrap both Portrait and Fullscreen inside a root Box so NumericKeypadBackdropOverlay always has full height!
  Box(modifier = modifier.fillMaxSize()) {
    if (uiState.player.isFullscreen) {
      Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        playerSurfaceBox(Modifier.fillMaxSize())

        AnimatedVisibility(
          visible = showFullscreenPausedDetails,
          enter =
            slideInVertically(
              animationSpec =
                spring(
                  dampingRatio = 0.88f,
                  stiffness = Spring.StiffnessMediumLow,
                ),
            ) { it } + fadeIn(animationSpec = tween(220)),
          exit =
            slideOutVertically(animationSpec = tween(220)) { it } +
              fadeOut(animationSpec = tween(180)),
          modifier = Modifier.align(Alignment.BottomCenter),
        ) {
          val imageLoader = remember(context) { NovaImageLoader.get(context) }
          val meta = vodDetail?.meta
          val detailItem = vodDetail?.item
          val isSeriesContent =
            uiState.player.isSeriesVod ||
              (vodDetail != null && (meta?.type ?: detailItem?.type).equals("series", ignoreCase = true))
          val allVideos = meta?.videos.orEmpty()
          val seasons =
            remember(allVideos) {
              allVideos.mapNotNull { it.season }.filter { it >= 0 }.distinct().sorted()
            }
          val selectedSeason = vodDetail?.selectedSeason ?: 1
          val seasonEpisodes =
            remember(allVideos, selectedSeason) {
              allVideos
                .filter { (it.season ?: 1) == selectedSeason }
                .sortedBy { it.resolvedEpisodeNumber }
            }
          val backdropUrl =
            meta?.background ?: detailItem?.background ?: meta?.poster ?: detailItem?.poster ?: channel.logoUrl?.takeIf { it.isNotBlank() }
          val posterArtworkUrl =
            meta?.poster?.takeIf { it.isNotBlank() }
              ?: detailItem?.poster?.takeIf { it.isNotBlank() }
              ?: backdropUrl
          val detailTitle = meta?.name?.ifBlank { detailItem?.name ?: channel.name } ?: detailItem?.name ?: channel.name
          val synopsisText =
            meta?.description?.takeIf { it.isNotBlank() }
              ?: detailItem?.description?.takeIf { it.isNotBlank() }
              ?: channel.currentProgramTitle.takeIf { it.isNotBlank() }
          val ratingText = meta?.imdbRating?.takeIf { it.isNotBlank() } ?: detailItem?.rating
          val runtimeText = meta?.runtime?.takeIf { it.isNotBlank() }
          val yearText = meta?.displayYear ?: detailItem?.year
          val activeEp = vodDetail?.selectedEpisode

          Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color(0xF5141418),
            border = null,
            shadowElevation = 24.dp,
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 360.dp)
                .clickable(
                  interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                  indication = null,
                  onClick = {},
                )
                .testTag("fs_paused_details_sheet"),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .navigationBarsPadding()
                  .padding(top = 10.dp, bottom = 14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.width(36.dp)
                      .height(4.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(Color.White.copy(alpha = 0.28f)),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (!posterArtworkUrl.isNullOrBlank()) {
                  Box(
                    modifier =
                      Modifier.width(42.dp)
                        .height(62.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF2C2C2E)),
                  ) {
                    AsyncImage(
                      model = posterArtworkUrl,
                      imageLoader = imageLoader,
                      contentDescription = detailTitle,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Text(
                    text = detailTitle,
                    style =
                      MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaDisplayFamily,
                        fontWeight = FontWeight.Bold,
                      ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val subMeta =
                    listOfNotNull(
                      if (isSeriesContent && activeEp != null) "S${activeEp.season ?: selectedSeason} E${activeEp.resolvedEpisodeNumber} · ${activeEp.displayTitle}" else null,
                      yearText,
                      runtimeText,
                      ratingText?.let { "IMDb $it" },
                    ).joinToString(" · ")
                  if (subMeta.isNotBlank()) {
                    Text(
                      text = subMeta,
                      style = MaterialTheme.typography.bodySmall,
                      color = Color.White.copy(alpha = 0.72f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                if (!uiState.player.isPlaying) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                          forceShowFsEpisodeSheet = false
                          pauseDrawerDismissed = false
                          onTogglePlayPause()
                        }
                        .testTag("fs_paused_resume_button"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Bold.Play,
                        contentDescription = "Resume",
                        tint = Color(0xFF0A0A0C),
                        modifier = Modifier.size(15.dp),
                      )
                      Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0A0A0C),
                      )
                    }
                  }
                }

                IconButton(
                  onClick = {
                    forceShowFsEpisodeSheet = false
                    pauseDrawerDismissed = true
                  },
                  modifier = Modifier.testTag("fs_paused_dismiss_button"),
                ) {
                  Box(
                    modifier =
                      Modifier.size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C2E)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Close,
                      contentDescription = "Close details",
                      tint = Color.White.copy(alpha = 0.85f),
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }

              if (isSeriesContent && seasonEpisodes.isNotEmpty()) {
                if (seasons.size > 1) {
                  LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    items(seasons, key = { "fs_pause_season_$it" }) { s ->
                      val active = s == selectedSeason
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) Color.White else Color(0xFF2C2C2E),
                        border = null,
                        modifier =
                          Modifier.minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectVodSeason(s) },
                      ) {
                        Text(
                          text = if (s == 0) "Specials" else "Season $s",
                          style =
                            MaterialTheme.typography.labelMedium.copy(
                              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                          color = if (active) Color(0xFF0A0A0C) else Color.White,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                      }
                    }
                  }
                }

                val fsEpListState = rememberLazyListState()
                val fsEpSnap = rememberSnapFlingBehavior(lazyListState = fsEpListState)
                LazyRow(
                  state = fsEpListState,
                  flingBehavior = fsEpSnap,
                  contentPadding = PaddingValues(horizontal = 18.dp),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  items(seasonEpisodes, key = { "fs_pause_ep_${it.id}" }) { ep ->
                    val isCurrentEpisode = activeEp?.id == ep.id
                    EpisodeThumbnailCard(
                      episode = ep,
                      fallbackBackdropUrl = backdropUrl,
                      runtime = runtimeText,
                      fallbackRating = ratingText,
                      isSelected = isCurrentEpisode,
                      isWatched = ep.id in watchedEpisodeIds,
                      imageLoader = imageLoader,
                      onClick = {
                        forceShowFsEpisodeSheet = false
                        pauseDrawerDismissed = false
                        onSelectAndPlayVodEpisode(ep)
                      },
                      onToggleWatched = { onToggleEpisodeWatched(ep.id) },
                      isNowPlaying = isCurrentEpisode,
                      isPlaybackActive = uiState.player.isPlaying,
                      modifier =
                        Modifier.width(268.dp)
                          .horizontalDepthScale(fsEpListState, "fs_pause_ep_${ep.id}"),
                    )
                  }
                }
              } else {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (!synopsisText.isNullOrBlank()) {
                    ExpandableSynopsisText(
                      text = synopsisText,
                      style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                      color = Color.White.copy(alpha = 0.84f),
                      collapsedMaxLines = 3,
                      onDarkBackground = true,
                      testTag = "player_synopsis_text",
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2C2C2E),
                    border = null,
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSourcesDialog = true },
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.Cloud,
                          contentDescription = "Sources",
                          tint = colors.accentBlue,
                          modifier = Modifier.size(18.dp),
                        )
                        Text(
                          text = "Switch Source",
                          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                          color = Color.White,
                        )
                      }
                      Icon(
                        imageVector = SolarIcons.Linear.ChevronRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    } else {
      val channelListState = rememberLazyListState()
      val orderedSourceChannels =
        remember(sourceChannels, selectedDrawerCategory, smartAuto) {
          val filtered =
            if (selectedDrawerCategory == "All") sourceChannels
            else sourceChannels.filter { it.effectiveCategory(smartAuto) == selectedDrawerCategory }
          filtered.sortedBy { it.number }
        }
      val currentChannelIndex =
        remember(orderedSourceChannels, channel.id) {
          orderedSourceChannels.indexOfFirst { it.id == channel.id }
        }

      var detailsHeightPx by remember { mutableFloatStateOf(0f) }
      val collapseOffsetAnim = remember { Animatable(0f) }
      val detailsCollapseConnection =
        remember {
          object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
              if (
                available.y < 0f &&
                  detailsHeightPx > 0f &&
                  collapseOffsetAnim.value < detailsHeightPx &&
                  source == NestedScrollSource.UserInput
              ) {
                val next = (collapseOffsetAnim.value - available.y).coerceIn(0f, detailsHeightPx)
                val consumedY = collapseOffsetAnim.value - next
                scope.launch { collapseOffsetAnim.snapTo(next) }
                return Offset(0f, consumedY)
              }
              return Offset.Zero
            }

            override fun onPostScroll(
              consumed: Offset,
              available: Offset,
              source: NestedScrollSource,
            ): Offset {
              if (
                available.y > 0f &&
                  detailsHeightPx > 0f &&
                  collapseOffsetAnim.value > 0f &&
                  source == NestedScrollSource.UserInput
              ) {
                val next = (collapseOffsetAnim.value - available.y).coerceIn(0f, detailsHeightPx)
                val consumedY = collapseOffsetAnim.value - next
                scope.launch { collapseOffsetAnim.snapTo(next) }
                return Offset(0f, consumedY)
              }
              return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
              if (detailsHeightPx > 0f && collapseOffsetAnim.value in 1f..(detailsHeightPx - 1f)) {
                val target =
                  when {
                    available.y < -350f -> detailsHeightPx
                    available.y > 350f -> 0f
                    collapseOffsetAnim.value > detailsHeightPx * 0.35f -> detailsHeightPx
                    else -> 0f
                  }
                collapseOffsetAnim.animateTo(
                  targetValue = target,
                  animationSpec =
                    spring(
                      dampingRatio = 0.86f,
                      stiffness = Spring.StiffnessMediumLow,
                    ),
                )
              }
              return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
              if (detailsHeightPx > 0f && collapseOffsetAnim.value in 1f..(detailsHeightPx - 1f)) {
                val target =
                  when {
                    available.y < -350f -> detailsHeightPx
                    available.y > 350f -> 0f
                    collapseOffsetAnim.value > detailsHeightPx * 0.35f -> detailsHeightPx
                    else -> 0f
                  }
                collapseOffsetAnim.animateTo(
                  targetValue = target,
                  animationSpec =
                    spring(
                      dampingRatio = 0.86f,
                      stiffness = Spring.StiffnessMediumLow,
                    ),
                )
              }
              return Velocity.Zero
            }
          }
        }

      LaunchedEffect(
        channel.id,
        selectedDrawerCategory,
        uiState.player.isFullscreen,
        inPipMode,
      ) {
        if (!inPipMode && uiState.player.isExpanded && !uiState.player.isFullscreen) {
          collapseOffsetAnim.snapTo(0f)
          if (!isVodStream) {
            val target = currentChannelIndex.coerceAtLeast(0)
            channelListState.scrollToItem(target)
          }
        }
      }

      LaunchedEffect(uiState.player.isPlaying, uiState.player.isFullscreen, inPipMode, isVodStream) {
        if (
          isVodStream &&
            !inPipMode &&
            !uiState.player.isFullscreen &&
            !uiState.player.isPlaying &&
            collapseOffsetAnim.value > 0f
        ) {
          collapseOffsetAnim.animateTo(
            targetValue = 0f,
            animationSpec =
              spring(
                dampingRatio = 0.86f,
                stiffness = Spring.StiffnessMediumLow,
              ),
          )
        }
      }

      val dragProgress =
        (portraitDragY.value / maxCollapseDragPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
      val dragCorner = (dragProgress * 28f).dp

      Column(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer {
              translationY = portraitDragY.value
              val scale = 1f - dragProgress * 0.08f
              scaleX = scale
              scaleY = scale
              alpha = 1f - dragProgress * 0.20f
            }
            .clip(RoundedCornerShape(dragCorner))
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
      ) {
        playerSurfaceBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f))

        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .background(colors.canvas),
        ) {
          if (colors.useGradientBackground) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(440.dp)
                  .background(
                    Brush.verticalGradient(
                      0.0f to colors.gradientAccent.copy(alpha = 0.72f),
                      0.18f to colors.gradientAccent.copy(alpha = 0.50f),
                      0.38f to colors.gradientAccent.copy(alpha = 0.28f),
                      0.58f to colors.gradientAccent.copy(alpha = 0.12f),
                      0.80f to colors.gradientAccent.copy(alpha = 0.03f),
                      1.0f to Color.Transparent,
                    )
                  )
            )
          }

          if (isVodStream) {
            // VOD Portrait Below-Player Panel: Single scrub bar + Quick Actions + Series Seasons/Episodes OR Movie Synopsis/Trailer/Cast/Details
            val imageLoader = remember(context) { NovaImageLoader.get(context) }
            val meta = vodDetail?.meta
            val detailItem = vodDetail?.item
            val isSeriesContent =
              uiState.player.isSeriesVod ||
                (vodDetail != null && (meta?.type ?: detailItem?.type).equals("series", ignoreCase = true))
            val allVideos = meta?.videos.orEmpty()
            val seasons =
              remember(allVideos) {
                allVideos.mapNotNull { it.season }.filter { it >= 0 }.distinct().sorted()
              }
            val selectedSeason = vodDetail?.selectedSeason ?: 1
            val seasonEpisodes =
              remember(allVideos, selectedSeason) {
                allVideos
                  .filter { (it.season ?: 1) == selectedSeason }
                  .sortedBy { it.resolvedEpisodeNumber }
              }
            val fullCast =
              remember(vodDetail?.castMembers, meta?.cast) {
                val members = vodDetail?.castMembers.orEmpty()
                if (members.isNotEmpty()) members
                else meta?.cast.orEmpty().map { VodCastMember(name = it) }
              }
            val synopsisText =
              meta?.description?.takeIf { it.isNotBlank() }
                ?: detailItem?.description?.takeIf { it.isNotBlank() }
                ?: channel.currentProgramTitle.takeIf { it.isNotBlank() }
            val backdropUrl =
              meta?.background ?: detailItem?.background ?: meta?.poster ?: detailItem?.poster ?: channel.logoUrl?.takeIf { it.isNotBlank() }
            val trailerId = meta?.youtubeTrailerId
            val trailerThumbUrl = remember(trailerId) { trailerId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" } }
            val detailTitle = meta?.name?.ifBlank { detailItem?.name ?: channel.name } ?: detailItem?.name ?: channel.name
            val releaseYear = meta?.displayYear ?: detailItem?.year

            val titleLogoUrl = meta?.resolvedLogoUrl ?: detailItem?.logo
            val activeEp = vodDetail?.selectedEpisode
            val epCode =
              if (isSeriesContent && activeEp != null) {
                "S${activeEp.season ?: selectedSeason}E${activeEp.resolvedEpisodeNumber}"
              } else {
                null
              }

            val posterArtworkUrl =
              meta?.poster?.takeIf { it.isNotBlank() }
                ?: detailItem?.poster?.takeIf { it.isNotBlank() }
                ?: channel.logoUrl?.takeIf { it.isNotBlank() }
                ?: backdropUrl
            val nfsmCollapseFraction =
              if (detailsHeightPx > 0f) (collapseOffsetAnim.value / detailsHeightPx).coerceIn(0f, 1f)
              else 0f

            Column(
              modifier =
                Modifier.fillMaxSize()
                  .nestedScroll(detailsCollapseConnection),
            ) {
              // Collapsible info, scrub bar & quick actions with fluid high-parallax reveal/collapse
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                      val placeable = measurable.measure(constraints)
                      detailsHeightPx = placeable.height.toFloat()
                      val visibleHeight =
                        (placeable.height - collapseOffsetAnim.value.roundToInt()).coerceAtLeast(0)
                      layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, -collapseOffsetAnim.value.roundToInt())
                      }
                    }
                    .graphicsLayer {
                      alpha = (1f - nfsmCollapseFraction * 1.15f).coerceIn(0f, 1f)
                      translationY = -collapseOffsetAnim.value * 0.22f
                    },
              ) {
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    // Clean edge-to-edge 2:3 vertical poster (no thick border or padding)
                    Box(
                      modifier =
                        Modifier.width(56.dp)
                          .height(84.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(colors.surfaceElevated)
                          .testTag("nfsm_left_poster"),
                    ) {
                      if (!posterArtworkUrl.isNullOrBlank()) {
                        AsyncImage(
                          model = posterArtworkUrl,
                          imageLoader = imageLoader,
                          contentDescription = detailTitle,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                      }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        VodTitleLogoOrText(
                          title = detailTitle,
                          logoUrl = titleLogoUrl,
                          imageLoader = imageLoader,
                          textStyle =
                            MaterialTheme.typography.titleMedium.copy(
                              fontFamily = PlusJakartaDisplayFamily,
                              fontWeight = FontWeight.Bold,
                            ),
                          textColor = colors.textPrimary,
                          maxLines = 2,
                          maxLogoWidth = 176.dp,
                          logoHeight = 44.dp,
                          contentAlignment = Alignment.CenterStart,
                          ensureLogoContrast = true,
                          modifier = Modifier.weight(1f, fill = false).testTag("nfsm_title_logo"),
                        )
                        if (epCode != null) {
                          Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.accentBlue.copy(alpha = 0.16f),
                            border = null,
                            modifier = Modifier.testTag("nfsm_episode_code_badge"),
                          ) {
                            Text(
                              text = epCode,
                              style =
                                MaterialTheme.typography.labelSmall.copy(
                                  fontFamily = JetBrainsMonoFamily,
                                  fontWeight = FontWeight.Bold,
                                ),
                              color = if (colors.isDark) colors.accentBlue else colors.textPrimary,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                        }
                      }
                      Text(
                        text =
                          listOfNotNull(
                            channel.currentProgramTitle.takeIf { it.isNotBlank() },
                            channel.providerTag?.takeIf { it.isNotBlank() },
                            uiState.player.detectedResolution?.takeIf { it.isNotBlank() },
                          )
                            .distinctBy { it.trim().lowercase(Locale.ROOT) }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }

                  CustomizableVodScrubBar(
                    positionMs = vodPositionMs,
                    durationMs = vodDurationMs,
                    style = prefs.progressBarStyle,
                    knobStyle = prefs.progressBarKnobStyle,
                    colorMode = prefs.progressBarColorMode,
                    thicknessPercent = prefs.progressBarThicknessPercent,
                    rightTimeMode = prefs.progressBarRightTimeMode,
                    themeAccent = colors.accentBlue,
                    coverColor = coverBarColor,
                    onSeekTo = onSeekTo,
                    onToggleRightTimeMode = onToggleProgressBarRightTimeMode,
                    compact = false,
                    onDarkBackdrop = colors.isDark,
                    streamUrl = uiState.player.activeStreamUrl,
                    streamHeaders = uiState.player.activeStreamHeaders,
                    modifier = Modifier.fillMaxWidth().testTag("vod_panel_scrub_bar"),
                  )
                }

                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                ) {
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.Cloud,
                      label = "Sources",
                      tint = colors.accentBlue,
                      onClick = { showSourcesDialog = true },
                    )
                  }
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.Audio,
                      label = "Audio",
                      tint =
                        if (uiState.player.selectedAudioTrackId != null) colors.accentBlue
                        else colors.textPrimary,
                      onClick = { showAudioDialog = true },
                    )
                  }
                  item {
                    val resolutionHighlighted =
                      uiState.player.quality != StreamQuality.AUTO ||
                        uiState.player.selectedVideoTrackId != null ||
                        groupedQualityVariants.size > 1
                    PlayerActionButton(
                      icon = SolarIcons.Linear.HdBadge,
                      label = activeResolutionLabel,
                      tint = if (resolutionHighlighted) colors.accentBlue else colors.textPrimary,
                      onClick = { showQualityDialog = true },
                    )
                  }
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.ClosedCaptions,
                      label = "Subtitles",
                      tint =
                        if (uiState.player.selectedSubtitleTrackId != null) colors.accentBlue
                        else colors.textPrimary,
                      onClick = { showSubtitleDialog = true },
                    )
                  }
                  item {
                    val fitIcon =
                      when (aspectMode) {
                        VideoAspectMode.FIT -> SolarIcons.Linear.AspectFit
                        VideoAspectMode.STRETCH -> SolarIcons.Linear.AspectStretch
                        VideoAspectMode.WIDE -> SolarIcons.Linear.AspectWide
                        VideoAspectMode.ZOOM -> SolarIcons.Linear.AspectZoom
                      }
                    PlayerActionButton(
                      icon = fitIcon,
                      label = aspectMode.label,
                      tint = if (aspectMode != VideoAspectMode.FIT) colors.accentBlue else colors.textPrimary,
                      onClick = onCycleAspectMode,
                    )
                  }
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.Pip,
                      label = "PiP",
                      tint = colors.textPrimary,
                      onClick = onEnterPip,
                    )
                  }
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.FastForward,
                      label = formatPlaybackSpeed(activePlaybackSpeed),
                      tint =
                        if (abs(activePlaybackSpeed - 1f) > 0.01f) colors.accentBlue
                        else colors.textPrimary,
                      onClick = { showSpeedDialog = true },
                    )
                  }
                  item {
                    PlayerActionButton(
                      icon = SolarIcons.Linear.Moon,
                      label = uiState.player.sleepTimerMinutes?.let { "${it}m" } ?: "Sleep",
                      tint =
                        if (uiState.player.sleepTimerMinutes != null) colors.accentBlue
                        else colors.textPrimary,
                      onClick = { showSleepDialog = true },
                    )
                  }
                }

                Spacer(Modifier.height(6.dp))
              }

              LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                if (isSeriesContent) {
                  // Series NFSM: Season selector pills + clean 16:9 Episode cards (NO inline sources)
                  item(key = "nfsm_series_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      // Inline Next Episode strip directly above "Episodes" header (never overlays the video player)
                      AnimatedVisibility(
                        visible = isVodStream && upNextEpisode != null,
                        enter = slideInHorizontally(tween(260)) { -it } + fadeIn(tween(220)),
                        exit = slideOutHorizontally(tween(200)) { it } + fadeOut(tween(180)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                      ) {
                        val nextEp = upNextEpisode
                        if (nextEp != null) {
                          val nextThumb =
                            nextEp.thumbnail?.takeIf { it.isNotBlank() }
                              ?: vodDetail?.meta?.background
                              ?: vodDetail?.meta?.poster
                              ?: channel.logoUrl
                          val nextImageLoader = remember(context) { NovaImageLoader.get(context) }
                          val upNextMetaLine =
                            buildString {
                              append("Up next · Episode ${nextEp.resolvedEpisodeNumber}")
                              if (upNextCountdownSeconds > 0) {
                                append(" · ${upNextCountdownSeconds}s")
                              } else if (upNextSourcesLoading) {
                                append(" · Preparing…")
                              }
                            }
                          Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF101014),
                            border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.14f)),
                            modifier =
                              Modifier.fillMaxWidth()
                                .height(114.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onPlayUpNext)
                                .testTag("player_up_next_inline_strip"),
                          ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                              if (!nextThumb.isNullOrBlank()) {
                                AsyncImage(
                                  model = nextThumb,
                                  imageLoader = nextImageLoader,
                                  contentDescription = nextEp.displayTitle,
                                  contentScale = ContentScale.Crop,
                                  modifier = Modifier.fillMaxSize(),
                                )
                              }
                              Box(
                                modifier =
                                  Modifier.fillMaxSize().background(
                                    Brush.horizontalGradient(
                                      listOf(
                                        Color.Black.copy(alpha = 0.88f),
                                        Color.Black.copy(alpha = 0.62f),
                                        Color.Black.copy(alpha = 0.28f),
                                      )
                                    )
                                  )
                              )
                              Box(
                                modifier =
                                  Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(
                                      listOf(
                                        Color.Black.copy(alpha = 0.18f),
                                        Color.Black.copy(alpha = 0.72f),
                                      )
                                    )
                                  )
                              )

                              Column(
                                modifier =
                                  Modifier.align(Alignment.BottomStart)
                                    .fillMaxWidth(0.74f)
                                    .padding(start = 16.dp, bottom = 16.dp, end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                              ) {
                                Text(
                                  text = upNextMetaLine,
                                  style =
                                    MaterialTheme.typography.labelMedium.copy(
                                      fontSize = 12.5.sp,
                                      fontWeight = FontWeight.Medium,
                                    ),
                                  color = Color.White.copy(alpha = 0.82f),
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                  text = nextEp.displayTitle,
                                  style =
                                    MaterialTheme.typography.titleMedium.copy(
                                      fontFamily = PlusJakartaDisplayFamily,
                                      fontSize = 18.sp,
                                      fontWeight = FontWeight.Bold,
                                    ),
                                  color = Color.White,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                              }

                              IconButton(
                                onClick = onDismissUpNext,
                                modifier =
                                  Modifier.align(Alignment.TopEnd)
                                    .testTag("player_up_next_dismiss_button"),
                              ) {
                                Box(
                                  modifier =
                                    Modifier.size(24.dp)
                                      .clip(CircleShape)
                                      .background(Color.Black.copy(alpha = 0.50f)),
                                  contentAlignment = Alignment.Center,
                                ) {
                                  Icon(
                                    imageVector = SolarIcons.Linear.Close,
                                    contentDescription = "Dismiss Up Next",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp),
                                  )
                                }
                              }

                              Surface(
                                shape = CircleShape,
                                color = Color.White,
                                shadowElevation = 6.dp,
                                modifier =
                                  Modifier.align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 16.dp)
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPlayUpNext)
                                    .testTag("player_up_next_play_button"),
                              ) {
                                Box(
                                  modifier = Modifier.fillMaxSize(),
                                  contentAlignment = Alignment.Center,
                                ) {
                                  Icon(
                                    imageVector = SolarIcons.Bold.SkipNext,
                                    contentDescription = "Play Next Episode",
                                    tint = Color(0xFF0A0A0C),
                                    modifier = Modifier.size(22.dp),
                                  )
                                }
                              }
                            }
                          }
                        }
                      }

                      Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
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
                            text = "Episodes",
                            style = MaterialTheme.typography.titleMedium.copy(
                              fontFamily = PlusJakartaDisplayFamily,
                              fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textPrimary,
                          )
                          if (seasonEpisodes.isNotEmpty()) {
                            Text(
                              text = seasonEpisodes.size.toString(),
                              style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                              ),
                              color = colors.textTertiary,
                            )
                          }
                        }
                        if (vodDetail?.isLoadingStreams == true) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                          ) {
                            CircularProgressIndicator(
                              color = colors.accentBlue,
                              modifier = Modifier.size(14.dp),
                              strokeWidth = 2.dp,
                            )
                            Text(
                              text = "Loading…",
                              style = MaterialTheme.typography.labelSmall,
                              color = colors.textSecondary,
                            )
                          }
                        } else if (seasonEpisodes.isNotEmpty()) {
                          Surface(
                            shape = RoundedCornerShape(12.dp),
                            color =
                              if (compactEpisodes) {
                                if (colors.isDark) Color(0xFF3A3A3C) else colors.accentBlue.copy(alpha = 0.14f)
                              } else {
                                if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
                              },
                            border = null,
                            modifier =
                              Modifier.minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                  val nextCompact = !compactEpisodes
                                  compactEpisodes = nextCompact
                                  onEpisodeCardStyleChange(
                                    if (nextCompact) EpisodeCardStyleOption.COMPACT
                                    else EpisodeCardStyleOption.CARDS
                                  )
                                }
                                .testTag("nfsm_episodes_compact_toggle"),
                          ) {
                            Text(
                              text = if (compactEpisodes) "Compact" else "Cards",
                              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                              color = if (compactEpisodes) colors.textPrimary else colors.textSecondary,
                              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                          }
                        }
                      }

                      if (seasons.size > 1) {
                        LazyRow(
                          contentPadding = PaddingValues(horizontal = 16.dp),
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                          items(seasons, key = { "nfsm_season_$it" }) { s ->
                            val active = s == selectedSeason
                            Surface(
                              shape = RoundedCornerShape(999.dp),
                              color =
                                if (active) colors.pillActiveBg
                                else if (colors.isDark) Color(0xFF2C2C2E)
                                else Color(0xFFE5E5EA),
                              border = null,
                              modifier =
                                Modifier.minimumInteractiveComponentSize()
                                  .clip(RoundedCornerShape(999.dp))
                                  .clickable { onSelectVodSeason(s) }
                                  .testTag("nfsm_season_pill_$s"),
                            ) {
                              Text(
                                text = if (s == 0) "Specials" else "Season $s",
                                style = MaterialTheme.typography.labelMedium.copy(
                                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (active) colors.pillActiveFg else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                              )
                            }
                          }
                        }
                      }
                    }
                  }

                  if (seasonEpisodes.isEmpty()) {
                    item(key = "nfsm_episodes_empty") {
                      Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (colors.isDark) Color(0xFF1C1C1E) else Color.White,
                        border = null,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                      ) {
                        Text(
                          text =
                            if (vodDetail?.isLoadingMeta == true) "Loading seasons and episodes…"
                            else "No episode guide available for this title.",
                          style = MaterialTheme.typography.bodySmall,
                          color = colors.textSecondary,
                          modifier = Modifier.padding(16.dp),
                        )
                      }
                    }
                  } else if (compactEpisodes) {
                    items(seasonEpisodes, key = { "nfsm_ep_${it.id}" }) { ep ->
                      val isCurrentEpisode = vodDetail?.selectedEpisode?.id == ep.id
                      EpisodeCompactRow(
                        episode = ep,
                        fallbackBackdropUrl = backdropUrl,
                        isNowPlaying = isCurrentEpisode,
                        isPlaybackActive = uiState.player.isPlaying,
                        isWatched = ep.id in watchedEpisodeIds,
                        imageLoader = imageLoader,
                        onClick = { onSelectAndPlayVodEpisode(ep) },
                        onToggleWatched = { onToggleEpisodeWatched(ep.id) },
                        modifier = Modifier.padding(horizontal = 14.dp),
                      )
                    }
                  } else {
                    items(seasonEpisodes, key = { "nfsm_card_${it.id}" }) { ep ->
                      val isCurrentEpisode = vodDetail?.selectedEpisode?.id == ep.id
                      val seriesRating =
                        meta?.imdbRating?.takeIf { it.isNotBlank() } ?: detailItem?.rating
                      var focused by remember { mutableStateOf(false) }
                      val focusScale by
                        animateFloatAsState(
                          targetValue = if (focused) 1.015f else 1f,
                          label = "nfsmCardFocusScale",
                        )
                      EpisodeThumbnailCard(
                        episode = ep,
                        fallbackBackdropUrl = backdropUrl,
                        runtime = meta?.runtime,
                        fallbackRating = seriesRating,
                        isSelected = isCurrentEpisode,
                        isWatched = ep.id in watchedEpisodeIds,
                        imageLoader = imageLoader,
                        onClick = { onSelectAndPlayVodEpisode(ep) },
                        onToggleWatched = { onToggleEpisodeWatched(ep.id) },
                        isNowPlaying = isCurrentEpisode,
                        isPlaybackActive = uiState.player.isPlaying,
                        hideDetailsWhenPlaying = true,
                        cardAspectRatio = 3f / 2f,
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                              scaleX = focusScale
                              scaleY = focusScale
                            }
                            .onFocusChanged { focused = it.isFocused }
                            .focusable(),
                      )
                    }
                  }
                } else {
                  // Movie NFSM: Synopsis, clean Trailer, Full Cast, Movie Details (NO inline sources)
                  if (!synopsisText.isNullOrBlank()) {
                    item(key = "nfsm_movie_synopsis") {
                      Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Text(
                          text = "Synopsis",
                          style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaDisplayFamily,
                            fontWeight = FontWeight.Bold,
                          ),
                          color = colors.textPrimary,
                        )
                        ExpandableSynopsisText(
                          text = synopsisText,
                          style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                          color = colors.textSecondary,
                          collapsedMaxLines = 3,
                          testTag = "nfsm_movie_synopsis_text",
                        )
                      }
                    }
                  }

                  item(key = "nfsm_movie_trailer") {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text = "Trailer",
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontFamily = PlusJakartaDisplayFamily,
                          fontWeight = FontWeight.Bold,
                        ),
                        color = colors.textPrimary,
                      )
                      YoutubeTrailerCard(
                        title = detailTitle,
                        backdropUrl = backdropUrl,
                        youtubeTrailerId = trailerId,
                        trailerThumbUrl = trailerThumbUrl,
                        imageLoader = imageLoader,
                        onClick = {
                          val targetUrl =
                            if (!trailerId.isNullOrBlank()) {
                              "https://www.youtube.com/watch?v=${Uri.encode(trailerId)}"
                            } else {
                              val query = listOfNotNull(detailTitle, releaseYear, "official trailer").joinToString(" ")
                              "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
                            }
                          runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                          }
                        },
                      )
                    }
                  }

                  if (fullCast.isNotEmpty()) {
                    item(key = "nfsm_movie_cast") {
                      val castListState = rememberLazyListState()
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Text(
                          text = "Cast",
                          style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaDisplayFamily,
                            fontWeight = FontWeight.Bold,
                          ),
                          color = colors.textPrimary,
                          modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                          state = castListState,
                          contentPadding = PaddingValues(horizontal = 16.dp),
                          horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                          items(fullCast, key = { "nfsm_cast_${it.name}" }) { member ->
                            CastAvatarCard(
                              member = member,
                              imageLoader = imageLoader,
                              onClick = { onOpenCastMember(member) },
                              modifier = Modifier.horizontalDepthScale(castListState, "nfsm_cast_${member.name}"),
                            )
                          }
                        }
                      }
                    }
                  }

                  item(key = "nfsm_movie_details") {
                    val directorText = meta?.director.orEmpty().filter { it.isNotBlank() }.joinToString(", ")
                    val writerText = meta?.writer.orEmpty().filter { it.isNotBlank() }.take(3).joinToString(", ")
                    val countryText = meta?.country?.takeIf { it.isNotBlank() }
                    val releasedText = meta?.released?.takeIf { it.isNotBlank() }?.take(10) ?: releaseYear
                    val runtimeText = meta?.runtime?.takeIf { it.isNotBlank() }
                    val genresText = meta?.genres.orEmpty().ifEmpty { detailItem?.genres.orEmpty() }.joinToString(", ")
                    val ratingText = meta?.imdbRating?.takeIf { it.isNotBlank() } ?: detailItem?.rating
                    val awardsText = meta?.awards?.takeIf { it.isNotBlank() }

                    val rows = buildList {
                      if (directorText.isNotBlank()) add("Director" to directorText)
                      if (writerText.isNotBlank()) add("Writers" to writerText)
                      if (!countryText.isNullOrBlank()) add("Country" to countryText)
                      if (!releasedText.isNullOrBlank()) add("Released" to releasedText)
                      if (genresText.isNotBlank()) add("Genres" to genresText)
                      if (!runtimeText.isNullOrBlank()) add("Runtime" to runtimeText)
                      if (!ratingText.isNullOrBlank()) add("IMDb Rating" to "$ratingText / 10")
                      if (!awardsText.isNullOrBlank()) add("Awards" to awardsText)
                      if (isEmpty()) {
                        add("Title" to detailTitle)
                        channel.providerTag?.takeIf { it.isNotBlank() }?.let { add("Provider" to it) }
                        uiState.player.detectedResolution?.takeIf { it.isNotBlank() }?.let { add("Quality" to it) }
                      }
                    }

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text = "Details",
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontFamily = PlusJakartaDisplayFamily,
                          fontWeight = FontWeight.Bold,
                        ),
                        color = colors.textPrimary,
                      )
                      Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (colors.isDark) Color(0xFF1C1C1E) else Color.White,
                        border = null,
                        modifier = Modifier.fillMaxWidth().testTag("nfsm_movie_details_card"),
                      ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                          rows.forEachIndexed { index, (label, value) ->
                            DetailInfoRow(label = label, value = value)
                            if (index < rows.lastIndex) {
                              HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                thickness = 0.5.dp,
                                color = colors.hairline,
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
          } else {
          Column(
            modifier = Modifier.fillMaxSize().nestedScroll(detailsCollapseConnection),
          ) {
            val detailsCollapseFraction =
              if (detailsHeightPx > 0f) (collapseOffsetAnim.value / detailsHeightPx).coerceIn(0f, 1f)
              else 0f
            val isDetailsHidden = detailsCollapseFraction > 0.75f

            // Collapsible Channel Info + Prev/Next + Program Title + Progress + Quick Actions Row
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clipToBounds()
                  .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    detailsHeightPx = placeable.height.toFloat()
                    val visibleHeight =
                      (placeable.height - collapseOffsetAnim.value.roundToInt()).coerceAtLeast(0)
                    layout(placeable.width, visibleHeight) {
                      placeable.placeRelative(0, -collapseOffsetAnim.value.roundToInt())
                    }
                  }
                  .graphicsLayer { alpha = 1f - detailsCollapseFraction },
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    ChannelLogoBox(channel = channel, width = 68.dp, height = 42.dp, cornerRadius = 11.dp)
                    Column {
                      Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Text(
                          text = "Ch ${channel.number}",
                          style =
                            MaterialTheme.typography.bodySmall.copy(
                              fontWeight = FontWeight.Bold,
                              letterSpacing = 0.8.sp,
                              fontFeatureSettings = "tnum",
                            ),
                          color = colors.accentBlue,
                        )
                        Text(
                          text =
                            buildString {
                              val meta = channel.effectiveCategory(smartAuto)
                              append("· $meta")
                              if (smartAuto && channel.originalGroup.isNotBlank() && !channel.originalGroup.equals(meta, ignoreCase = true)) {
                                append(" · ${channel.originalGroup}")
                              }
                              if (!channel.providerTag.isNullOrBlank()) append(" · ${channel.providerTag}")
                            },
                          style = MaterialTheme.typography.bodySmall,
                          color = colors.textSecondary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }

                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable { onStepChannel(-1) }
                          .testTag("portrait_prev_channel"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Bold.SkipPrevious,
                          contentDescription = "Previous channel",
                          tint = colors.textPrimary,
                          modifier = Modifier.size(18.dp),
                        )
                        Text("Prev", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                      }
                    }
                    Box(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable { onStepChannel(1) }
                          .testTag("portrait_next_channel"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Text("Next", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Icon(
                          imageVector = SolarIcons.Bold.SkipNext,
                          contentDescription = "Next channel",
                          tint = colors.textPrimary,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                }

                Text(
                  text = channel.currentProgramTitle,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (channel.programEndMs > channel.programStartMs) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Text(
                      text =
                        "${timeFormat.format(Date(channel.programStartMs))} – ${timeFormat.format(Date(channel.programEndMs))}",
                      style = MaterialTheme.typography.labelMedium,
                      color = colors.textSecondary,
                    )
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = colors.accentBlue,
                    ) {
                      Text(
                        text = "Ends ${timeFormat.format(Date(channel.programEndMs))}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = contrastingOnColor(colors.accentBlue),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                LinearProgressIndicator(
                  progress = { progress },
                  modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)),
                  color = colors.accentBlue,
                  trackColor = colors.hairline,
                )
              }

              // Scrollable Quick Actions Row (Star, PiP, Keypad, Audio, Fit, HD, Sleep)
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
              ) {
                item {
                  PlayerActionButton(
                    icon = if (channel.isFavorite) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
                    label = if (channel.isFavorite) "Starred" else "Star",
                    tint = if (channel.isFavorite) colors.accentBlue else colors.textPrimary,
                    onClick = { onToggleFavorite(channel) },
                  )
                }
                item {
                  PlayerActionButton(
                    icon = SolarIcons.Linear.Pip,
                    label = "PiP",
                    tint = colors.textPrimary,
                    onClick = onEnterPip,
                  )
                }
                item {
                  PlayerActionButton(
                    icon = SolarIcons.Linear.Dialpad,
                    label = "Keypad",
                    tint = colors.textPrimary,
                    onClick = onToggleKeypad,
                  )
                }
                item {
                  PlayerActionButton(
                    icon = SolarIcons.Linear.Audio,
                    label = "Audio",
                    tint =
                      if (uiState.player.selectedAudioTrackId != null) colors.accentBlue
                      else colors.textPrimary,
                    onClick = { showAudioDialog = true },
                  )
                }
                item {
                  val fitIcon =
                    when (aspectMode) {
                      VideoAspectMode.FIT -> SolarIcons.Linear.AspectFit
                      VideoAspectMode.STRETCH -> SolarIcons.Linear.AspectStretch
                      VideoAspectMode.WIDE -> SolarIcons.Linear.AspectWide
                      VideoAspectMode.ZOOM -> SolarIcons.Linear.AspectZoom
                    }
                  PlayerActionButton(
                    icon = fitIcon,
                    label = aspectMode.label,
                    tint = if (aspectMode != VideoAspectMode.FIT) colors.accentBlue else colors.textPrimary,
                    onClick = onCycleAspectMode,
                  )
                }
                item {
                  PlayerActionButton(
                    icon = SolarIcons.Linear.HdBadge,
                    label =
                      if (uiState.player.resolvedStreams.size > 1)
                        "HD (${uiState.player.resolvedStreams.size})"
                      else uiState.player.quality.label.substringBefore(" "),
                    tint =
                      if (uiState.player.resolvedStreams.size > 1) colors.accentBlue
                      else colors.textPrimary,
                    onClick = {
                      if (uiState.player.resolvedStreams.size > 1) showSourcesDialog = true
                      else showQualityDialog = true
                    },
                  )
                }
                item {
                  PlayerActionButton(
                    icon = SolarIcons.Linear.Moon,
                    label = uiState.player.sleepTimerMinutes?.let { "${it}m" } ?: "Sleep",
                    tint =
                      if (uiState.player.sleepTimerMinutes != null) colors.accentBlue
                      else colors.textPrimary,
                    onClick = { showSleepDialog = true },
                  )
                }
              }
            }

            // Source Header + Inline Category Filter Bar
            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${channel.providerTag ?: "Source"} · Channels (${orderedSourceChannels.size})",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.textPrimary,
                  modifier = Modifier.weight(1f),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (isDetailsHidden) {
                    Surface(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(999.dp))
                          .clickable {
                            scope.launch {
                              collapseOffsetAnim.animateTo(
                                targetValue = 0f,
                                animationSpec =
                                  spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                  ),
                              )
                            }
                          }
                          .testTag("portrait_show_details_button"),
                      shape = RoundedCornerShape(999.dp),
                      color = colors.surfaceCard,
                      border = BorderStroke(1.dp, colors.buttonBorder),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.ChevronDown,
                          contentDescription = "Show channel details",
                          tint = colors.textPrimary,
                          modifier = Modifier.size(14.dp),
                        )
                        Text(
                          text = "Details",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                          color = colors.textPrimary,
                        )
                      }
                    }
                  }
                  if (currentChannelIndex >= 0) {
                    Surface(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(999.dp))
                          .clickable {
                            scope.launch {
                              channelListState.animateScrollToItem(currentChannelIndex)
                            }
                          }
                          .testTag("portrait_jump_playing_button"),
                      shape = RoundedCornerShape(999.dp),
                      color = lerp(colors.surfaceCard, colors.accentBlue, if (colors.isDark) 0.22f else 0.14f),
                      border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.55f)),
                    ) {
                      Text(
                        text = "Playing · Ch ${channel.number}",
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                          ),
                        color = if (colors.isDark) colors.accentBlue else colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      )
                    }
                  }
                }
              }
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                items(sourceCategories, key = { "drawer_cat_$it" }) { cat ->
                  val active = cat == selectedDrawerCategory
                  Surface(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { selectedDrawerCategory = cat }
                        .testTag("portrait_drawer_cat_$cat"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) colors.pillActiveBg else colors.pillInactiveBg,
                    border = if (active) null else BorderStroke(1.dp, colors.buttonBorder),
                  ) {
                    Text(
                      text = if (cat == "All") "All" else cat,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                  }
                }
              }
            }

            // Channel List starting at the highlighted playing channel; scroll up for earlier, down for later
            LazyColumn(
              state = channelListState,
              modifier = Modifier.weight(1f).fillMaxWidth(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(
                items = orderedSourceChannels,
                key = { "player_ch_${it.id}" },
                contentType = { "player_channel_row" },
              ) { ch ->
                val isCurrent = ch.id == channel.id
                val playingBg =
                  lerp(colors.surfaceCard, colors.accentBlue, if (colors.isDark) 0.22f else 0.14f)
                Surface(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .clickable { onPlayChannel(ch) },
                  shape = RoundedCornerShape(16.dp),
                  color = if (isCurrent) playingBg else colors.surfaceCard,
                  border =
                    BorderStroke(
                      width = if (isCurrent) 1.6.dp else 1.dp,
                      color = if (isCurrent) colors.accentBlue else colors.buttonBorder,
                    ),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = ch.number.toString(),
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontWeight = FontWeight.Bold,
                          letterSpacing = 0.8.sp,
                          fontFeatureSettings = "tnum",
                        ),
                      color =
                        if (isCurrent) colors.accentBlue
                        else if (colors.isDark) colors.textPrimary
                        else Color(0xFF111114),
                      modifier = Modifier.width(48.dp),
                    )
                    ChannelLogoBox(channel = ch, width = 68.dp, height = 42.dp, cornerRadius = 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = ch.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text =
                          buildString {
                            val meta = ch.effectiveCategory(smartAuto)
                            append(meta)
                            if (smartAuto && ch.originalGroup.isNotBlank() && !ch.originalGroup.equals(meta, ignoreCase = true)) {
                              append(" · ${ch.originalGroup}")
                            }
                            if (!ch.providerTag.isNullOrBlank()) append(" · ${ch.providerTag}")
                            else append(" · ${ch.currentProgramTitle}")
                          },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    if (isCurrent) {
                      val onPlayingPill = contrastingOnColor(colors.accentBlue)
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentBlue,
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Box(
                            modifier = Modifier.size(6.dp).clip(CircleShape).background(onPlayingPill)
                          )
                          Text(
                            text = "Playing",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = onPlayingPill,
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
        }
      }
    }

    // Numeric Keypad Overlay rendered at root height so DEL/0/GO are always 100% visible!
    AnimatedVisibility(
      visible = uiState.player.showKeypad,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
      NumericKeypadBackdropOverlay(
        onTune = { num -> onTuneByNumber(num) },
        onDismiss = onDismissKeypad,
      )
    }
  }

  if (showQualityDialog) {
    PlayerQualityDialog(
      resolvedStreams = if (isVodStream) emptyList() else uiState.player.resolvedStreams,
      selectedStreamIndex = uiState.player.selectedStreamIndex,
      currentQuality = uiState.player.quality,
      audioTracks = uiState.player.audioTracks,
      selectedAudioTrackId = uiState.player.selectedAudioTrackId,
      onSelectStreamSource = onSelectStreamSource,
      onSelectQuality = onSelectQuality,
      onSelectAudioTrack = onSelectAudioTrack,
      groupedQualityVariants = groupedQualityVariants,
      activeStreamUrl = uiState.player.activeStreamUrl,
      videoTracks = uiState.player.videoTracks,
      selectedVideoTrackId = uiState.player.selectedVideoTrackId,
      onSelectVodQualityVariant = onSelectVodQualityVariant,
      onSelectVideoTrack = onSelectVideoTrack,
      onVolumeChanged = { fraction ->
        volumeAccumulator = fraction
        exoPlayer.volume = if (fraction <= 0.001f) 0f else 1f
      },
      onOpenKeypad = if (isVodStream) null else onToggleKeypad,
      onOpenSleepTimer = { showSleepDialog = true },
      onDismiss = { showQualityDialog = false },
    )
  }

  if (showAudioDialog) {
    PlayerAudioDialog(
      audioTracks = uiState.player.audioTracks,
      selectedAudioTrackId = uiState.player.selectedAudioTrackId,
      onSelectAudioTrack = onSelectAudioTrack,
      audioStreamVariants = if (isVodStream) audioStreamVariants else emptyList(),
      activeStreamUrl = uiState.player.activeStreamUrl,
      onSelectAudioStreamVariant = onSelectVodQualityVariant,
      onVolumeChanged = { fraction ->
        volumeAccumulator = fraction
        exoPlayer.volume = if (fraction <= 0.001f) 0f else 1f
      },
      onDismiss = { showAudioDialog = false },
    )
  }

  if (showSubtitleDialog) {
    FloatingSubtitleOverlayDialog(
      isFullscreen = uiState.player.isFullscreen,
      subtitleTracks = uiState.player.subtitleTracks,
      selectedSubtitleTrackId = uiState.player.selectedSubtitleTrackId,
      subtitleStyle = prefs.subtitleStyle,
      addonSubtitles = addonSubtitles,
      isLoadingAddonSubtitles = isLoadingAddonSubs,
      downloadingAddonSubId = downloadingAddonSubId,
      addonSubtitlesError = addonSubsError,
      onSelectSubtitleTrack = onSelectSubtitleTrack,
      onPreviewSubtitleStyle = { draft ->
        liveSubtitleStyleDraft = draft.sanitized()
      },
      onUpdateSubtitleStyle = { committed ->
        val safe = committed.sanitized()
        liveSubtitleStyleDraft = safe
        onUpdateSubtitleStyle(safe)
      },
      onLoadLocalSubtitle = {
        runCatching { localSubtitlePicker.launch(arrayOf("*/*")) }
          .onFailure {
            Toast.makeText(context, "Unable to open document picker.", Toast.LENGTH_SHORT).show()
          }
      },
      onImportCustomFont = {
        runCatching { customFontPicker.launch(arrayOf("*/*")) }
          .onFailure {
            Toast.makeText(context, "Unable to open font picker.", Toast.LENGTH_SHORT).show()
          }
      },
      onRefreshAddonSubtitles = ::refreshAddonSubtitles,
      onSelectAddonSubtitle = { subOption ->
        val cachedCues = parsedExternalCueCache[subOption.id]
        if (!cachedCues.isNullOrEmpty()) {
          val extTrack =
            SubtitleTrackOption(
              id = subOption.id,
              label = subOption.langLabel,
              language = subOption.langCode,
              isSelected = true,
              isSupported = true,
              isExternal = true,
              externalUrl = subOption.url,
              sourceLabel = subOption.addonName,
              mimeType = if (subOption.isVtt) "text/vtt" else "application/x-subrip",
            )
          onRegisterExternalSubtitle(extTrack)
          Toast.makeText(
            context,
            "Subtitle applied: ${subOption.langLabel} (${subOption.addonName})",
            Toast.LENGTH_SHORT,
          ).show()
          return@FloatingSubtitleOverlayDialog
        }
        downloadingAddonSubId = subOption.id
        scope.launch {
          val downloadResult =
            subtitleClient.downloadSubtitleToCache(
              url = subOption.url,
              cacheDir = context.cacheDir,
              preferredVtt = subOption.isVtt,
            )
          if (downloadResult.isFailure) {
            downloadingAddonSubId = null
            val err = downloadResult.exceptionOrNull()
            Toast.makeText(
              context,
              err?.localizedMessage ?: "Failed to download subtitle.",
              Toast.LENGTH_LONG,
            ).show()
            return@launch
          }
          val cachedFile = downloadResult.getOrThrow()
          val cues = SubtitleSyncHelper.loadCachedSubtitleCues(cachedFile)
          downloadingAddonSubId = null
          if (cues.isEmpty()) {
            Toast.makeText(
              context,
              "Downloaded subtitle had no readable cues (${subOption.langLabel}).",
              Toast.LENGTH_LONG,
            ).show()
            return@launch
          }
          parsedExternalCueCache[subOption.id] = cues
          val extTrack =
            SubtitleTrackOption(
              id = subOption.id,
              label = subOption.langLabel,
              language = subOption.langCode,
              isSelected = true,
              isSupported = true,
              isExternal = true,
              externalUrl = Uri.fromFile(cachedFile).toString(),
              sourceLabel = subOption.addonName,
              mimeType = if (cachedFile.extension.equals("vtt", ignoreCase = true)) "text/vtt" else "application/x-subrip",
            )
          onRegisterExternalSubtitle(extTrack)
          Toast.makeText(
            context,
            "Subtitle loaded: ${subOption.langLabel} (${subOption.addonName})",
            Toast.LENGTH_SHORT,
          ).show()
        }
      },
      onDismiss = { showSubtitleDialog = false },
    )
  }

  if (showSpeedDialog) {
    PlayerSpeedDialog(
      currentSpeed = activePlaybackSpeed,
      onSelectSpeed = onSelectPlaybackSpeed,
      onDismiss = { showSpeedDialog = false },
    )
  }

  if (showSourcesDialog) {
    if (isVodStream) {
      val modalSourceResults =
        remember(
          vodDetail?.sourceResults,
          uiState.player.vodSourceResults,
          uiState.player.resolvedStreams,
          uiState.player.unseekableStreamUrls,
          channel.providerTag,
          uiState.player.detectedResolution,
          activeResolutionLabel,
          uiState.player.activeStreamUrl,
        ) {
          val unseekable = uiState.player.unseekableStreamUrls
          val fromDetail = vodDetail?.sourceResults.orEmpty()
          val fromPlayer = uiState.player.vodSourceResults
          val rawResults =
            when {
              fromDetail.isNotEmpty() -> fromDetail
              fromPlayer.isNotEmpty() -> fromPlayer
              uiState.player.resolvedStreams.isNotEmpty() ->
                listOf(
                  VodSourceResult(
                    sourceName = channel.providerTag ?: "Active Sources",
                    streams =
                      uiState.player.resolvedStreams.map { st ->
                        VodStreamItem(
                          sourceName = channel.providerTag ?: st.label,
                          title = st.label.ifBlank { channel.name },
                          qualityBadge =
                            if (activeResolutionLabel != "Auto") activeResolutionLabel
                            else uiState.player.detectedResolution ?: "HD",
                          formatLabel = "STREAM",
                          stream = st,
                        )
                      },
                  )
                )
              else -> emptyList()
            }
          val baseResults =
            if (unseekable.isEmpty()) rawResults
            else {
              rawResults
                .map { res -> res.copy(streams = res.streams.filterNot { it.stream.url in unseekable }) }
                .filter { it.streams.isNotEmpty() }
            }
          val liveBadge =
            activeResolutionLabel.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }
          val activeUrl = uiState.player.activeStreamUrl
          if (liveBadge != null && !activeUrl.isNullOrBlank()) {
            baseResults.map { res ->
              res.copy(
                streams =
                  res.streams.map { item ->
                    if (item.stream.url == activeUrl) item.copy(qualityBadge = liveBadge) else item
                  }
              )
            }
          } else {
            baseResults
          }
        }
      VodSourcesModalSheet(
        title = channel.name,
        isLoading = vodDetail?.isLoadingStreams == true,
        sourceResults = modalSourceResults,
        activeStreamUrl = uiState.player.activeStreamUrl,
        showSourceLogos = showStreamSourceLogos,
        onRefresh = onRefreshVodStreams,
        onDismiss = { showSourcesDialog = false },
        onOpenFullScreen = {
          showSourcesDialog = false
          showFullScreenSourcesPage = true
        },
        onSelectStream = { vodStream ->
          onSelectVodQualityVariant(vodStream)
          showSourcesDialog = false
        },
        onSaveDownload = { vodStream ->
          val metaId = vodDetail?.item?.id ?: channel.id
          val epId = vodDetail?.selectedEpisode?.id ?: "movie"
          val itemType = vodDetail?.meta?.type ?: vodDetail?.item?.type ?: "movie"
          val itemPoster = vodDetail?.meta?.poster ?: vodDetail?.item?.poster ?: channel.logoUrl?.takeIf { it.isNotBlank() }
          onSaveVodDownload(
            VodDownloadItem(
              id = "${metaId}_${epId}_${vodStream.stream.url.hashCode()}",
              metaId = metaId,
              title = channel.name,
              subtitle = vodStream.sourceName,
              type = itemType,
              poster = itemPoster,
              streamUrl = vodStream.stream.url,
              qualityBadge = vodStream.qualityBadge,
              formatLabel = vodStream.formatLabel,
              sourceName = vodStream.sourceName,
            )
          )
        },
      )
    } else {
      PlayerSourcesDialog(
        resolvedStreams = uiState.player.resolvedStreams,
        selectedStreamIndex = uiState.player.selectedStreamIndex,
        onSelectStreamSource = onSelectStreamSource,
        onDismiss = { showSourcesDialog = false },
      )
    }
  }

  if (showFullScreenSourcesPage && isVodStream) {
    val fullScreenSourceResults =
      remember(
        vodDetail?.sourceResults,
        uiState.player.vodSourceResults,
        uiState.player.resolvedStreams,
        uiState.player.unseekableStreamUrls,
        channel.providerTag,
        uiState.player.detectedResolution,
        activeResolutionLabel,
        uiState.player.activeStreamUrl,
      ) {
        val unseekable = uiState.player.unseekableStreamUrls
        val fromDetail = vodDetail?.sourceResults.orEmpty()
        val fromPlayer = uiState.player.vodSourceResults
        val rawResults =
          when {
            fromDetail.isNotEmpty() -> fromDetail
            fromPlayer.isNotEmpty() -> fromPlayer
            uiState.player.resolvedStreams.isNotEmpty() ->
              listOf(
                VodSourceResult(
                  sourceName = channel.providerTag ?: "Active Sources",
                  streams =
                    uiState.player.resolvedStreams.map { st ->
                      VodStreamItem(
                        sourceName = channel.providerTag ?: st.label,
                        title = st.label.ifBlank { channel.name },
                        qualityBadge =
                          if (activeResolutionLabel != "Auto") activeResolutionLabel
                          else uiState.player.detectedResolution ?: "HD",
                        formatLabel = "STREAM",
                        stream = st,
                      )
                    },
                )
              )
            else -> emptyList()
          }
        val baseResults =
          if (unseekable.isEmpty()) rawResults
          else {
            rawResults
              .map { res -> res.copy(streams = res.streams.filterNot { it.stream.url in unseekable }) }
              .filter { it.streams.isNotEmpty() }
          }
        val liveBadge =
          activeResolutionLabel.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }
        val activeUrl = uiState.player.activeStreamUrl
        if (liveBadge != null && !activeUrl.isNullOrBlank()) {
          baseResults.map { res ->
            res.copy(
              streams =
                res.streams.map { item ->
                  if (item.stream.url == activeUrl) item.copy(qualityBadge = liveBadge) else item
                }
            )
          }
        } else {
          baseResults
        }
      }
    val heroBackdrop =
      vodDetail?.meta?.background
        ?: vodDetail?.item?.background
        ?: vodDetail?.meta?.poster
        ?: vodDetail?.item?.poster
        ?: channel.logoUrl?.takeIf { it.isNotBlank() }
    val heroLogo = vodDetail?.meta?.resolvedLogoUrl ?: vodDetail?.item?.logo
    VodSourcesFullScreenPage(
      title = vodDetail?.meta?.name?.ifBlank { channel.name } ?: channel.name,
      heroBackdropUrl = heroBackdrop,
      heroLogoUrl = heroLogo,
      isLoading = vodDetail?.isLoadingStreams == true,
      sourceResults = fullScreenSourceResults,
      activeStreamUrl = uiState.player.activeStreamUrl,
      showSourceLogos = showStreamSourceLogos,
      onRefresh = onRefreshVodStreams,
      onBack = { showFullScreenSourcesPage = false },
      onSelectStream = { vodStream ->
        onSelectVodQualityVariant(vodStream)
        showFullScreenSourcesPage = false
      },
      onSaveDownload = { vodStream ->
        val metaId = vodDetail?.item?.id ?: channel.id
        val epId = vodDetail?.selectedEpisode?.id ?: "movie"
        val itemType = vodDetail?.meta?.type ?: vodDetail?.item?.type ?: "movie"
        val itemPoster = vodDetail?.meta?.poster ?: vodDetail?.item?.poster ?: channel.logoUrl?.takeIf { it.isNotBlank() }
        onSaveVodDownload(
          VodDownloadItem(
            id = "${metaId}_${epId}_${vodStream.stream.url.hashCode()}",
            metaId = metaId,
            title = channel.name,
            subtitle = vodStream.sourceName,
            type = itemType,
            poster = itemPoster,
            streamUrl = vodStream.stream.url,
            qualityBadge = vodStream.qualityBadge,
            formatLabel = vodStream.formatLabel,
            sourceName = vodStream.sourceName,
          )
        )
      },
    )
  }

  if (showSleepDialog) {
    PlayerSleepTimerDialog(
      sleepTimerMinutes = uiState.player.sleepTimerMinutes,
      onSelectSleepTimer = onSelectSleepTimer,
      onDismiss = { showSleepDialog = false },
    )
  }
}

@Composable
private fun PlayerButtonPill(
  overlayStyle: BarSurfaceStyle,
  colors: NovaExtendedColors,
  shape: Shape,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier,
    shape = shape,
    color = Color.Transparent,
    border = playerOverlayBorder(overlayStyle, colors),
  ) {
    Box(
      modifier = Modifier.background(playerOverlayBrush(overlayStyle, colors)),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@Composable
private fun PlayerActionButton(
  icon: ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
) {
  val colors = NovaTheme.colors

  Box(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tint,
        modifier = Modifier.size(21.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun VodScrubBar(
  positionMs: Long,
  durationMs: Long,
  accentColor: Color,
  onSeekTo: (Long) -> Unit,
  compact: Boolean = false,
  onDarkBackdrop: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val safeDuration = durationMs.coerceAtLeast(0L)
  val maxRange = safeDuration.coerceAtLeast(1L).toFloat()
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubMs by remember { mutableFloatStateOf(0f) }

  val displayedMs =
    if (isScrubbing) scrubMs.roundToLong().coerceIn(0L, safeDuration.coerceAtLeast(0L))
    else positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else Long.MAX_VALUE)

  val sliderValue =
    if (isScrubbing) scrubMs.coerceIn(0f, maxRange)
    else displayedMs.toFloat().coerceIn(0f, maxRange)

  val timeColor =
    if (onDarkBackdrop) Color.White.copy(alpha = 0.92f)
    else NovaTheme.colors.textSecondary

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
  ) {
    Text(
      text = formatVodTimestamp(displayedMs),
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = if (compact) 11.sp else 12.sp,
          fontFeatureSettings = "tnum",
        ),
      color = timeColor,
      modifier = Modifier.testTag("vod_scrub_current_time"),
    )

    Slider(
      value = sliderValue,
      onValueChange = { next ->
        isScrubbing = true
        scrubMs = next
      },
      onValueChangeFinished = {
        val target = scrubMs.roundToLong().coerceIn(0L, safeDuration.coerceAtLeast(0L))
        isScrubbing = false
        onSeekTo(target)
      },
      valueRange = 0f..maxRange,
      enabled = safeDuration > 0L,
      colors =
        SliderDefaults.colors(
          thumbColor = if (onDarkBackdrop) Color.White else accentColor,
          activeTrackColor = accentColor,
          inactiveTrackColor =
            if (onDarkBackdrop) Color.White.copy(alpha = 0.24f)
            else Color.Black.copy(alpha = 0.16f),
          disabledThumbColor = (if (onDarkBackdrop) Color.White else accentColor).copy(alpha = 0.5f),
          disabledActiveTrackColor = accentColor.copy(alpha = 0.45f),
          disabledInactiveTrackColor =
            if (onDarkBackdrop) Color.White.copy(alpha = 0.16f)
            else Color.Black.copy(alpha = 0.12f),
        ),
      modifier = Modifier.weight(1f).height(if (compact) 28.dp else 34.dp).testTag("vod_scrub_slider"),
    )

    Text(
      text = if (safeDuration > 0L) formatVodTimestamp(safeDuration) else "--:--",
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = if (compact) 11.sp else 12.sp,
          fontFeatureSettings = "tnum",
        ),
      color = timeColor.copy(alpha = 0.78f),
      modifier = Modifier.testTag("vod_scrub_total_duration"),
    )
  }
}

private fun formatVodTimestamp(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L)
  val hours = totalSec / 3600L
  val minutes = (totalSec % 3600L) / 60L
  val seconds = totalSec % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%d:%02d", minutes, seconds)
  }
}

private data class VideoSurfaceParams(
  val modifier: Modifier,
  val aspectMode: VideoAspectMode,
  val keepScreenOn: Boolean,
  val subtitleStyle: SubtitleStyleConfig,
  val hideNativeSubtitles: Boolean,
)
