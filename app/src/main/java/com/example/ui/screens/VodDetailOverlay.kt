package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StremioVideo
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodGroupedStreamCard
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.data.addon.WatchStatus
import com.example.ui.components.ExpandableSynopsisText
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VodTitleLogoOrText
import com.example.ui.components.VodWatchStatusDialog
import com.example.ui.components.blurredBackdrop
import com.example.ui.components.horizontalDepthScale
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberElasticParallaxState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.VodDetailState
import kotlin.math.abs

import com.example.data.addon.TmdbProductionEntity
import com.example.data.model.EpisodeCardStyleOption

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VodDetailOverlay(
  detail: VodDetailState,
  isSavedInLibrary: Boolean,
  watchStatus: WatchStatus? = null,
  watchedEpisodeIds: Set<String> = emptySet(),
  activeStreamUrl: String? = null,
  onClose: () -> Unit,
  onToggleLibrary: (VodLibraryItem) -> Unit,
  onEnsureInLibrary: (VodLibraryItem) -> Unit = {},
  onToggleWatched: () -> Unit = {},
  onSetWatchStatus: (WatchStatus?) -> Unit = {},
  onToggleEpisodeWatched: (String) -> Unit = {},
  onSelectSeason: (Int) -> Unit,
  onSelectEpisode: (StremioVideo) -> Unit,
  onRefreshStreams: () -> Unit,
  onPlayStream: (
    title: String,
    subtitle: String,
    posterUrl: String?,
    stream: ResolvedStream,
    allStreams: List<ResolvedStream>,
    selectedIndex: Int,
    continueWatching: ContinueWatchingItem,
  ) -> Unit,
  onSaveDownload: (VodDownloadItem) -> Unit,
  onConsumeAutoOpenSources: () -> Unit = {},
  onOpenCastMember: (VodCastMember) -> Unit = {},
  showStreamSourceLogos: Boolean = true,
  episodeCardStyle: EpisodeCardStyleOption = EpisodeCardStyleOption.CARDS,
  onEpisodeCardStyleChange: (EpisodeCardStyleOption) -> Unit = {},
  pinnedRowIds: Set<String> = emptySet(),
  onTogglePinEntity: (TmdbProductionEntity) -> Unit = {},
  onOpenEntity: (TmdbProductionEntity) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val item = detail.item
  val meta = detail.meta
  val title = meta?.name?.ifBlank { item.name } ?: item.name
  val backdropUrl = meta?.background ?: item.background ?: meta?.poster ?: item.poster
  val posterUrl = meta?.poster ?: item.poster
  val logoUrl = meta?.resolvedLogoUrl ?: item.logo
  val year = meta?.displayYear ?: item.year
  val rating = meta?.imdbRating?.takeIf { it.isNotBlank() } ?: item.rating
  val runtime = meta?.runtime?.takeIf { it.isNotBlank() }
  val genres = meta?.genres.orEmpty().ifEmpty { item.safeGenres() }
  val fullCast =
    remember(detail.castMembers, meta?.cast) {
      if (detail.castMembers.isNotEmpty()) detail.castMembers
      else meta?.cast.orEmpty().map { VodCastMember(name = it) }
    }
  val synopsis = meta?.description?.takeIf { it.isNotBlank() } ?: item.description

  val isSeries = (meta?.type ?: item.type).equals("series", ignoreCase = true)
  val directorText = meta?.director.orEmpty().filter { it.isNotBlank() }.joinToString(", ")
  val writerText = meta?.writer.orEmpty().filter { it.isNotBlank() }.take(3).joinToString(", ")
  val countryText = meta?.country?.takeIf { it.isNotBlank() }
  val awardsText = meta?.awards?.takeIf { it.isNotBlank() }
  val releasedText = meta?.released?.takeIf { it.isNotBlank() }?.take(10) ?: year
  val youtubeTrailerId = meta?.youtubeTrailerId
  val trailerThumbUrl =
    remember(youtubeTrailerId) {
      youtubeTrailerId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
    }

  val allVideos = meta?.videos.orEmpty()
  val seasons =
    remember(allVideos) {
      allVideos
        .mapNotNull { it.season }
        .filter { it >= 0 }
        .distinct()
        .sorted()
    }
  val seasonEpisodes =
    remember(allVideos, detail.selectedSeason) {
      allVideos
        .filter { (it.season ?: 1) == detail.selectedSeason }
        .sortedBy { it.resolvedEpisodeNumber }
    }

  val allStreamItems =
    remember(detail.sourceResults) {
      detail.sourceResults.flatMap { it.streams }
    }
  val allResolvedStreams =
    remember(allStreamItems) { allStreamItems.map { it.stream } }

  val playTitle =
    if (isSeries && detail.selectedEpisode != null) {
      val ep = detail.selectedEpisode
      "$title · S${ep.season ?: detail.selectedSeason}E${ep.resolvedEpisodeNumber}"
    } else {
      title
    }
  val playSubtitle =
    if (isSeries && detail.selectedEpisode != null) {
      detail.selectedEpisode.displayTitle
    } else {
      listOfNotNull(year, runtime).joinToString(" · ").ifBlank { item.type.replaceFirstChar { it.uppercase() } }
    }

  val heroMetaLine =
    remember(genres, year, runtime) {
      (genres.take(2) + listOfNotNull(year, runtime)).joinToString(" · ")
    }

  val libraryItem =
    remember(item.id, meta?.type, item.type, title, posterUrl, backdropUrl, logoUrl, year, rating) {
      VodLibraryItem(
        id = item.id,
        type = meta?.type ?: item.type,
        name = title,
        poster = posterUrl,
        background = backdropUrl,
        logo = logoUrl,
        year = year,
        rating = rating,
      )
    }

  val toggleLibraryItem = {
    onToggleLibrary(libraryItem)
  }

  val openYouTubeTrailer: () -> Unit = {
    val targetUrl =
      if (!youtubeTrailerId.isNullOrBlank()) {
        "https://www.youtube.com/watch?v=${Uri.encode(youtubeTrailerId)}"
      } else {
        val query = listOfNotNull(title, year, "official trailer").joinToString(" ")
        "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
      }
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
      context.startActivity(intent)
    }
  }

  val shareTitle: () -> Unit = {
    runCatching {
      val shareBody = buildString {
        append(title)
        if (!year.isNullOrBlank()) append(" ($year)")
        if (!youtubeTrailerId.isNullOrBlank()) {
          append("\nhttps://www.youtube.com/watch?v=$youtubeTrailerId")
        }
      }
      val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, title)
          putExtra(Intent.EXTRA_TEXT, shareBody)
        }
      context.startActivity(Intent.createChooser(sendIntent, "Share $title"))
    }
  }

  val buildContinueItem = {
    ContinueWatchingItem(
      id = item.id,
      type = meta?.type ?: item.type,
      name = title,
      poster = posterUrl,
      background = backdropUrl,
      episodeId = detail.selectedEpisode?.id,
      season = detail.selectedEpisode?.season ?: if (isSeries) detail.selectedSeason else null,
      episode = detail.selectedEpisode?.resolvedEpisodeNumber,
      episodeTitle = detail.selectedEpisode?.displayTitle,
      progressFraction = 0.18f,
    )
  }

  val overlayBg = if (colors.isDark) Color.Black else colors.canvas
  val detailListState = rememberLazyListState()
  val heroScrollPx by remember {
    derivedStateOf {
      if (detailListState.firstVisibleItemIndex == 0) {
        detailListState.firstVisibleItemScrollOffset.toFloat()
      } else {
        1400f
      }
    }
  }
  var showSourcesSheet by remember(detail.item.id) { mutableStateOf(detail.autoOpenSources) }
  var showFullScreenSources by remember(detail.item.id) { mutableStateOf(false) }
  LaunchedEffect(detail.item.id, detail.autoOpenSources) {
    if (detail.autoOpenSources) {
      showSourcesSheet = true
      onConsumeAutoOpenSources()
    }
  }
  var isCoinMenuExpanded by remember(item.id) { mutableStateOf(false) }
  var showStatusDialog by remember { mutableStateOf(false) }
  val isWatched = watchStatus == WatchStatus.COMPLETED

  val detailRows =
    remember(directorText, writerText, countryText, releasedText, genres, runtime, rating, awardsText, allStreamItems.size, detail.sourceResults.size) {
      buildList {
        if (directorText.isNotBlank()) add("Director" to directorText)
        if (writerText.isNotBlank()) add("Writer" to writerText)
        if (!countryText.isNullOrBlank()) add("Country" to countryText)
        if (!releasedText.isNullOrBlank()) add("Released" to releasedText)
        if (genres.isNotEmpty()) add("Genres" to genres.joinToString(", "))
        if (!runtime.isNullOrBlank()) add("Runtime" to runtime)
        if (!rating.isNullOrBlank()) add("IMDb Rating" to "$rating / 10")
        if (!awardsText.isNullOrBlank()) add("Awards" to awardsText)
      }
    }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(overlayBg),
  ) {
    val elasticParallax = rememberElasticParallaxState(maxHeight)

    LazyColumn(
      state = detailListState,
      modifier =
        Modifier.fillMaxSize()
          .blurredBackdrop(showStatusDialog)
          // allowTop = false keeps elasticParallax in charge of top hero pull-down zoom.
          .iosVerticalOverscroll(allowTop = false)
          .nestedScroll(elasticParallax.nestedScrollConnection),
      contentPadding = PaddingValues(bottom = 52.dp),
    ) {
      // 1. Hero backdrop with GPU-only scroll parallax + overscroll zoom (zero relayout per frame)
      item(key = "vod_detail_hero", contentType = "vod_hero") {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(400.dp)
              .clipToBounds()
              .combinedClickable(
                onClick = { isCoinMenuExpanded = false },
                onLongClick = { showStatusDialog = true },
              ),
        ) {
          if (!backdropUrl.isNullOrBlank()) {
            AsyncImage(
              model = backdropUrl,
              imageLoader = imageLoader,
              contentDescription = title,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.fillMaxSize().graphicsLayer {
                  translationY = heroScrollPx * 0.28f
                  val s =
                    maxOf(
                      1f + (elasticParallax.stretchFraction * 0.10f),
                      1f + (heroScrollPx / 1400f).coerceIn(0f, 0.08f),
                    )
                  scaleX = s
                  scaleY = s
                },
            )
          } else {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .graphicsLayer { translationY = heroScrollPx * 0.40f }
                  .background(
                    Brush.linearGradient(
                      listOf(colors.accentBlue.copy(alpha = 0.4f), overlayBg)
                    )
                  )
            )
          }

          // Smooth multi-stop gradient scrim melting directly into pure black (dark mode) / canvas
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colorStops =
                      arrayOf(
                        0f to Color.Black.copy(alpha = 0.48f),
                        0.30f to Color.Transparent,
                        0.52f to overlayBg.copy(alpha = if (colors.isDark) 0.56f else 0.65f),
                        0.76f to overlayBg.copy(alpha = if (colors.isDark) 0.90f else 0.95f),
                        0.94f to overlayBg,
                        1f to overlayBg,
                      )
                  )
                )
          )

          // Top header controls (Back, Share)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onClose,
              modifier = Modifier.testTag("vod_detail_back"),
            ) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.ArrowLeft,
                  contentDescription = "Back",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = shareTitle,
                modifier = Modifier.testTag("vod_detail_share"),
              ) {
                Box(
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .background(Color.Black.copy(alpha = 0.52f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.Share,
                    contentDescription = "Share $title",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }

          // Small vertical 2:3 poster + badges + official Title Logo/Text anchored to bottom of hero
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = colors.surfaceCard,
              border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
              shadowElevation = 10.dp,
              modifier = Modifier.width(96.dp).aspectRatio(2f / 3f),
            ) {
              if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                  model = posterUrl,
                  imageLoader = imageLoader,
                  contentDescription = title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            Column(
              modifier = Modifier.weight(1f).padding(bottom = 2.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0xFFFFD60A),
                ) {
                  Text(
                    text = if (isSeries) "SERIES" else "MOVIE",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                      ),
                    color = Color(0xFF0A0A0C),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
                if (!rating.isNullOrBlank()) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color =
                      if (colors.isDark) Color.White.copy(alpha = 0.12f)
                      else Color.Black.copy(alpha = 0.08f),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Icon(
                        SolarIcons.Bold.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFD60A),
                        modifier = Modifier.size(12.dp),
                      )
                      Text(
                        text = rating,
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                          ),
                        color = colors.textPrimary,
                      )
                    }
                  }
                }
                if (watchStatus != null) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentBlue.copy(alpha = 0.22f),
                    border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable { showStatusDialog = true },
                  ) {
                    Text(
                      text = watchStatus.label,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = if (colors.isDark) colors.accentBlue else colors.textPrimary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }

              VodTitleLogoOrText(
                title = title,
                logoUrl = logoUrl,
                imageLoader = imageLoader,
                textStyle =
                  MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 30.sp,
                  ),
                textColor = colors.textPrimary,
                maxLines = 2,
                maxLogoWidth = 220.dp,
                logoHeight = 68.dp,
              )

              if (heroMetaLine.isNotBlank()) {
                Text(
                  text = heroMetaLine,
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                  color = colors.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // 2. Primary Action Bar: Full-width Play pill + 48dp circular 3-dot button (rotates vertical -> horizontal while rising vertical pill with Eye & Bookmark pops upward)
      item(key = "vod_detail_actions") {
        val primaryStream = allStreamItems.firstOrNull()
        val playBg = if (colors.isDark) Color.White else colors.accentBlue
        val playFg = if (colors.isDark) Color(0xFF0A0A0C) else contrastingOnColor(colors.accentBlue)
        val density = LocalDensity.current

        val dotRotationZ by
          animateFloatAsState(
            targetValue = if (isCoinMenuExpanded) 90f else 0f,
            animationSpec =
              spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow,
              ),
            label = "verticalThreeDotRotateZ",
          )
        val dotFlipScale by
          animateFloatAsState(
            targetValue = if (isCoinMenuExpanded) 1.06f else 1f,
            animationSpec =
              spring(
                dampingRatio = 0.65f,
                stiffness = Spring.StiffnessMedium,
              ),
            label = "verticalThreeDotScale",
          )

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 18.dp)
              .padding(top = 18.dp, bottom = 6.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = playBg,
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .height(48.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable {
                    if (primaryStream != null) {
                      onPlayStream(
                        playTitle,
                        playSubtitle,
                        posterUrl,
                        primaryStream.stream,
                        allResolvedStreams,
                        0,
                        buildContinueItem(),
                      )
                    } else {
                      showSourcesSheet = true
                    }
                  }
                  .testTag("vod_detail_play_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (detail.isLoadingStreams && primaryStream == null) {
                  CircularProgressIndicator(
                    color = playFg,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "Loading",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaDisplayFamily,
                        fontWeight = FontWeight.Bold,
                      ),
                    color = playFg,
                    maxLines = 1,
                  )
                } else {
                  Icon(
                    imageVector = SolarIcons.Bold.Play,
                    contentDescription = "Play",
                    tint = playFg,
                    modifier = Modifier.size(22.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = "Play",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                      ),
                    color = playFg,
                    maxLines = 1,
                  )
                }
              }
            }

            // Vertical 3-Dot Action Button -> rotates 90deg to horizontal while vertical pill rises directly above
            val pillSurfaceColor =
              if (colors.isDark) Color(0xFF18181B) else colors.surfaceElevated
            val pillBorderColor =
              if (colors.isDark) Color.White.copy(alpha = 0.12f) else colors.buttonBorder

            Box(
              modifier = Modifier.size(48.dp),
              contentAlignment = Alignment.Center,
            ) {
              Popup(
                alignment = Alignment.BottomCenter,
                offset = IntOffset(0, -with(density) { 56.dp.roundToPx() }),
                properties = PopupProperties(focusable = false, clippingEnabled = false),
              ) {
                androidx.compose.animation.AnimatedVisibility(
                  visible = isCoinMenuExpanded,
                  enter =
                    fadeIn(tween(150)) +
                      slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec =
                          spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMediumLow,
                          ),
                      ) +
                      expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec =
                          spring(
                            dampingRatio = 0.76f,
                            stiffness = Spring.StiffnessMediumLow,
                          ),
                      ),
                  exit =
                    fadeOut(tween(110)) +
                      slideOutVertically(
                        targetOffsetY = { it / 2 },
                        animationSpec = tween(140),
                      ) +
                      shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = tween(140),
                      ),
                ) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = pillSurfaceColor,
                    border = BorderStroke(0.85.dp, pillBorderColor),
                    shadowElevation = 14.dp,
                    modifier = Modifier.width(48.dp).testTag("vod_detail_vertical_action_pill"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                      Box(
                        modifier =
                          Modifier.size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onToggleWatched() }
                            .testTag("vod_detail_eye_watched"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector =
                            if (isWatched) SolarIcons.Bold.Eye else SolarIcons.Linear.Eye,
                          contentDescription =
                            if (isWatched) "Mark as Unwatched" else "Mark as Watched",
                          tint = if (isWatched) colors.accentBlue else colors.textPrimary,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                      HorizontalDivider(
                        modifier = Modifier.width(22.dp),
                        thickness = 0.85.dp,
                        color = pillBorderColor,
                      )
                      Box(
                        modifier =
                          Modifier.size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { toggleLibraryItem() }
                            .testTag("vod_detail_bookmark"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector =
                            if (isSavedInLibrary) SolarIcons.Bold.Bookmark
                            else SolarIcons.Linear.Bookmark,
                          contentDescription =
                            if (isSavedInLibrary) "Remove from Library" else "Save to Library",
                          tint = if (isSavedInLibrary) colors.accentBlue else colors.textPrimary,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }
                }
              }

              Surface(
                shape = CircleShape,
                color = pillSurfaceColor,
                border = BorderStroke(0.85.dp, pillBorderColor),
                modifier =
                  Modifier.size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { isCoinMenuExpanded = !isCoinMenuExpanded }
                    .testTag("vod_detail_more_coin_button"),
              ) {
                Box(
                  modifier = Modifier.fillMaxSize(),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.MenuDots,
                    contentDescription = if (isCoinMenuExpanded) "Collapse actions" else "More actions",
                    tint = if (isCoinMenuExpanded) colors.accentBlue else colors.textPrimary,
                    modifier =
                      Modifier.size(22.dp).graphicsLayer {
                        rotationZ = dotRotationZ
                        scaleX = dotFlipScale
                        scaleY = dotFlipScale
                      },
                  )
                }
              }
            }
          }

          // Understated matte dark Sources selector pill
          val hasStreams = allStreamItems.isNotEmpty()
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (colors.isDark) Color(0xFF18181B) else colors.surfaceCard,
            border =
              BorderStroke(
                width = 0.9.dp,
                color =
                  if (colors.isDark) Color.White.copy(alpha = if (hasStreams) 0.16f else 0.10f)
                  else colors.hairline,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { showSourcesSheet = true }
                .testTag("vod_detail_sources_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Tuning,
                  contentDescription = "Streaming Sources",
                  tint = colors.textPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Sources",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = colors.textPrimary,
                )
              }
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val stillSearching =
                  detail.isLoadingStreams || detail.sourceResults.any { it.isLoading }
                val respondedProviders =
                  detail.sourceResults.count { !it.isLoading }
                    .let { done -> if (done > 0) done else detail.sourceResults.size }
                val summaryText =
                  when {
                    allStreamItems.isNotEmpty() ->
                      "${allStreamItems.size} stream${if (allStreamItems.size == 1) "" else "s"} · $respondedProviders provider${if (respondedProviders == 1) "" else "s"}"
                    stillSearching -> "Searching…"
                    else -> "View providers"
                  }
                Text(
                  text = summaryText,
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Medium,
                    ),
                  color = if (hasStreams) colors.textPrimary.copy(alpha = 0.85f) else colors.textSecondary,
                )
                if (stillSearching) {
                  CircularProgressIndicator(
                    color = colors.textPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                  )
                }
              }
            }
          }
        }
      }

      // 3. Synopsis & meta loading note
      item(key = "vod_detail_synopsis") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (detail.isLoadingMeta && meta == null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                color = colors.accentBlue,
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
              )
              Text(
                "Loading details…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
          if (!synopsis.isNullOrBlank()) {
            ExpandableSynopsisText(
              text = synopsis,
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 22.sp),
              color = colors.textSecondary,
              collapsedMaxLines = 3,
              testTag = "vod_detail_synopsis_text",
            )
          }
          if (!detail.metaError.isNullOrBlank()) {
            Text(
              text = detail.metaError,
              style = MaterialTheme.typography.bodySmall,
              color = colors.favoriteCoral,
            )
          }
        }
      }

      // 4. Seasons & Episodes (for Series / Anime)
      if (isSeries && seasons.isNotEmpty()) {
        item(key = "vod_detail_seasons") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Episodes",
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                color = colors.textPrimary,
              )
              if (seasonEpisodes.isNotEmpty()) {
                val isCompact = episodeCardStyle == EpisodeCardStyleOption.COMPACT
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isCompact) {
                      if (colors.isDark) Color(0xFF3A3A3C) else colors.accentBlue.copy(alpha = 0.14f)
                    } else {
                      if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
                    },
                  border = null,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(12.dp))
                      .clickable {
                        onEpisodeCardStyleChange(
                          if (isCompact) EpisodeCardStyleOption.CARDS
                          else EpisodeCardStyleOption.COMPACT
                        )
                      }
                      .testTag("series_detail_episodes_compact_toggle"),
                ) {
                  Text(
                    text = if (isCompact) "Compact" else "Large",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isCompact) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  )
                }
              }
            }
            LazyRow(
              modifier = Modifier.iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(seasons, key = { "season_$it" }, contentType = { "season_chip" }) { season ->
                val active = season == detail.selectedSeason
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = if (active) colors.pillActiveBg else colors.pillInactiveBg,
                  border = if (active) null else BorderStroke(0.75.dp, colors.buttonBorder),
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(999.dp))
                      .clickable { onSelectSeason(season) },
                ) {
                  Text(
                    text = if (season == 0) "Specials" else "Season $season",
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                      ),
                    color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                  )
                }
              }
            }
          }
        }

        if (episodeCardStyle == EpisodeCardStyleOption.COMPACT) {
          items(seasonEpisodes, key = { "ep_compact_${it.id}" }) { ep ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (colors.isDark) Color(0xFF141418) else colors.surfaceElevated,
              border = BorderStroke(0.75.dp, colors.buttonBorder),
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 5.dp),
            ) {
              EpisodeCompactRow(
                episode = ep,
                fallbackBackdropUrl = backdropUrl ?: posterUrl,
                isNowPlaying = detail.selectedEpisode?.id == ep.id,
                isPlaybackActive = false,
                isWatched = ep.id in watchedEpisodeIds,
                imageLoader = imageLoader,
                onClick = {
                  onSelectEpisode(ep)
                  showSourcesSheet = true
                },
                onToggleWatched = { onToggleEpisodeWatched(ep.id) },
              )
            }
          }
        } else {
          item(key = "vod_detail_episodes") {
            val epListState = rememberLazyListState()
            val epSnap = rememberSnapFlingBehavior(lazyListState = epListState)
            LazyRow(
              state = epListState,
              flingBehavior = epSnap,
              modifier = Modifier.iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(seasonEpisodes, key = { "ep_${it.id}" }) { ep ->
                val epKey = "ep_${ep.id}"
                EpisodeThumbnailCard(
                  episode = ep,
                  fallbackBackdropUrl = backdropUrl ?: posterUrl,
                  runtime = runtime,
                  fallbackRating = rating,
                  isSelected = detail.selectedEpisode?.id == ep.id,
                  isWatched = ep.id in watchedEpisodeIds,
                  imageLoader = imageLoader,
                  onClick = {
                    onSelectEpisode(ep)
                    showSourcesSheet = true
                  },
                  onToggleWatched = { onToggleEpisodeWatched(ep.id) },
                  modifier = Modifier.width(284.dp).horizontalDepthScale(epListState, epKey),
                )
              }
            }
          }
        }
      }

      // 5. Trailer from YouTube (clean 16:9 card without centered play overlay)
      item(key = "vod_detail_trailer") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Trailer",
              style =
                MaterialTheme.typography.titleLarge.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 21.sp,
                  fontWeight = FontWeight.Bold,
                ),
              color = colors.textPrimary,
            )
            Text(
              text = if (!youtubeTrailerId.isNullOrBlank()) "YOUTUBE" else "SEARCH",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.6.sp,
                ),
              color = colors.textSecondary,
            )
          }

          YoutubeTrailerCard(
            title = title,
            backdropUrl = backdropUrl,
            youtubeTrailerId = youtubeTrailerId,
            trailerThumbUrl = trailerThumbUrl,
            imageLoader = imageLoader,
            onClick = openYouTubeTrailer,
          )
        }
      }

      // 5b. Production pills right ABOVE Cast (light pill cards, no overlapping star)
      val productionHouses = meta?.productionHouses.orEmpty()
      if (productionHouses.isNotEmpty()) {
        item(key = "vod_detail_production_houses") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Production",
              style =
                MaterialTheme.typography.titleLarge.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 21.sp,
                  fontWeight = FontWeight.Bold,
                ),
              color = colors.textPrimary,
              modifier = Modifier.padding(horizontal = 18.dp),
            )
            LazyRow(
              modifier = Modifier.iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(productionHouses, key = { "prod_${it.id}" }, contentType = { "entity_card" }) { entity ->
                EntityBannerCard(
                  entity = entity,
                  isPinned = entity.pinnedRowId() in pinnedRowIds,
                  imageLoader = imageLoader,
                  onClick = { onOpenEntity(entity) },
                  onTogglePin = { onTogglePinEntity(entity) },
                  isSquareIcon = false,
                )
              }
            }
          }
        }
      }

      // 6. Full Cast horizontal row (all cast members with profile portraits + character role)
      if (fullCast.isNotEmpty()) {
        item(key = "vod_detail_cast") {
          val castListState = rememberLazyListState()
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Cast",
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                color = colors.textPrimary,
              )
              if (detail.isLoadingCast) {
                CircularProgressIndicator(
                  color = colors.accentBlue,
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 1.8.dp,
                )
              } else {
                Text(
                  text = "${fullCast.size}",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  color = colors.textTertiary,
                )
              }
            }
            LazyRow(
              state = castListState,
              modifier = Modifier.iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              items(fullCast, key = { "cast_${it.name}" }) { member ->
                val castKey = "cast_${member.name}"
                CastAvatarCard(
                  member = member,
                  imageLoader = imageLoader,
                  onClick = { onOpenCastMember(member) },
                  modifier = Modifier.horizontalDepthScale(castListState, castKey),
                )
              }
            }
          }
        }
      }

      // 6b. Available Platforms rounded square icon wells (no overlapping star)
      val streamingPlatforms = meta?.streamingPlatforms.orEmpty()
      if (streamingPlatforms.isNotEmpty()) {
        item(key = "vod_detail_streaming_platforms") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Available Platforms",
              style =
                MaterialTheme.typography.titleLarge.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 21.sp,
                  fontWeight = FontWeight.Bold,
                ),
              color = colors.textPrimary,
              modifier = Modifier.padding(horizontal = 18.dp),
            )
            LazyRow(
              modifier = Modifier.iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(streamingPlatforms, key = { "plat_${it.id}_${it.name}" }, contentType = { "entity_card" }) { entity ->
                EntityBannerCard(
                  entity = entity,
                  isPinned = entity.pinnedRowId() in pinnedRowIds,
                  imageLoader = imageLoader,
                  onClick = { onOpenEntity(entity) },
                  onTogglePin = { onTogglePinEntity(entity) },
                  isSquareIcon = true,
                )
              }
            }
          }
        }
      }

      // 7. Details section AT THE VERY LAST (grouped rounded card with hairline dividers)
      item(key = "vod_detail_info_card") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Details",
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = colors.textPrimary,
          )
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.85.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth().testTag("vod_detail_info_table"),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              detailRows.forEachIndexed { idx, (label, value) ->
                DetailInfoRow(label = label, value = value)
                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 18.dp),
                  thickness = 0.75.dp,
                  color = colors.hairline,
                )
              }
              // Final clickable row linking directly to Sources sheet
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { showSourcesSheet = true }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("vod_detail_info_sources_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Sources",
                  style = MaterialTheme.typography.labelMedium,
                  color = colors.textSecondary,
                )
                Spacer(Modifier.width(16.dp))
                val infoStillSearching =
                  detail.isLoadingStreams || detail.sourceResults.any { it.isLoading }
                val infoRespondedProviders =
                  detail.sourceResults.count { !it.isLoading }
                    .let { done -> if (done > 0) done else detail.sourceResults.size }
                val sourcesSummary =
                  when {
                    allStreamItems.isNotEmpty() ->
                      "${allStreamItems.size} stream${if (allStreamItems.size == 1) "" else "s"} · $infoRespondedProviders provider${if (infoRespondedProviders == 1) "" else "s"}"
                    infoStillSearching -> "Searching…"
                    else -> "Tap to manage"
                  }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = sourcesSummary,
                    style =
                      MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                      ),
                    color = colors.textPrimary.copy(alpha = 0.85f),
                    textAlign = TextAlign.End,
                  )
                  if (infoStillSearching) {
                    CircularProgressIndicator(
                      color = colors.textPrimary.copy(alpha = 0.80f),
                      modifier = Modifier.size(12.dp),
                      strokeWidth = 1.6.dp,
                    )
                  }
                }
              }
            }
          }
        }
      }

      item {
        Spacer(Modifier.navigationBarsPadding().height(20.dp))
      }
    }

    if (showStatusDialog) {
      VodWatchStatusDialog(
        title = title,
        subtitle = heroMetaLine.ifBlank { null },
        posterUrl = posterUrl ?: backdropUrl,
        yearLabel = year,
        imageLoader = imageLoader,
        isInLibrary = isSavedInLibrary,
        currentStatus = watchStatus,
        onEnsureInLibrary = { onEnsureInLibrary(libraryItem) },
        onToggleLibrary = toggleLibraryItem,
        onSelectStatus = onSetWatchStatus,
        onDismiss = { showStatusDialog = false },
      )
    }

    if (showSourcesSheet) {
      VodSourcesModalSheet(
        title = playTitle,
        isLoading = detail.isLoadingStreams,
        sourceResults = detail.sourceResults,
        activeStreamUrl = activeStreamUrl,
        showSourceLogos = showStreamSourceLogos,
        heroBackdropUrl = backdropUrl ?: posterUrl,
        onRefresh = onRefreshStreams,
        onDismiss = { showSourcesSheet = false },
        onOpenFullScreen = {
          showSourcesSheet = false
          showFullScreenSources = true
        },
        onSelectStream = { vodStream ->
          val idx = allStreamItems.indexOf(vodStream).coerceAtLeast(0)
          showSourcesSheet = false
          onPlayStream(
            playTitle,
            playSubtitle,
            posterUrl,
            vodStream.stream,
            allResolvedStreams,
            idx,
            buildContinueItem(),
          )
        },
        onSaveDownload = { vodStream ->
          onSaveDownload(
            VodDownloadItem(
              id = "${item.id}_${detail.selectedEpisode?.id ?: "movie"}_${vodStream.stream.url.hashCode()}",
              metaId = item.id,
              title = playTitle,
              subtitle = vodStream.sourceName,
              type = meta?.type ?: item.type,
              poster = posterUrl,
              streamUrl = vodStream.stream.url,
              qualityBadge = vodStream.qualityBadge,
              formatLabel = vodStream.formatLabel,
              sourceName = vodStream.sourceName,
            )
          )
        },
      )
    }

    if (showFullScreenSources) {
      VodSourcesFullScreenPage(
        title = playTitle,
        heroBackdropUrl = backdropUrl ?: posterUrl,
        heroLogoUrl = logoUrl,
        isLoading = detail.isLoadingStreams,
        sourceResults = detail.sourceResults,
        activeStreamUrl = activeStreamUrl,
        showSourceLogos = showStreamSourceLogos,
        runtimeLabel = runtime,
        onRefresh = onRefreshStreams,
        onBack = { showFullScreenSources = false },
        onSelectStream = { vodStream ->
          val idx = allStreamItems.indexOf(vodStream).coerceAtLeast(0)
          showFullScreenSources = false
          onPlayStream(
            playTitle,
            playSubtitle,
            posterUrl,
            vodStream.stream,
            allResolvedStreams,
            idx,
            buildContinueItem(),
          )
        },
        onSaveDownload = { vodStream ->
          onSaveDownload(
            VodDownloadItem(
              id = "${item.id}_${detail.selectedEpisode?.id ?: "movie"}_${vodStream.stream.url.hashCode()}",
              metaId = item.id,
              title = playTitle,
              subtitle = vodStream.sourceName,
              type = meta?.type ?: item.type,
              poster = posterUrl,
              streamUrl = vodStream.stream.url,
              qualityBadge = vodStream.qualityBadge,
              formatLabel = vodStream.formatLabel,
              sourceName = vodStream.sourceName,
            )
          )
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VodSourcesModalSheet(
  title: String,
  isLoading: Boolean,
  sourceResults: List<VodSourceResult>,
  activeStreamUrl: String?,
  onRefresh: () -> Unit,
  onDismiss: () -> Unit,
  onSelectStream: (VodStreamItem) -> Unit,
  onSaveDownload: (VodStreamItem) -> Unit,
  showSourceLogos: Boolean = true,
  onOpenFullScreen: (() -> Unit)? = null,
  heroBackdropUrl: String? = null,
) {
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  var isFullScreenFallback by remember { mutableStateOf(false) }

  val hasInstalledCloudStream =
    remember(context) {
      runCatching { com.example.cs.CsHost.listInstalled(context).isNotEmpty() }.getOrDefault(false)
    }
  val activeSources =
    remember(sourceResults) { sourceResults.filter { it.streams.isNotEmpty() || it.isLoading } }
  val chipSources =
    remember(sourceResults) {
      sourceResults.filter {
        it.streams.isNotEmpty() || it.isLoading || it.isCloudStream || !it.error.isNullOrBlank()
      }
    }
  val cloudStreamSourcesSet =
    remember(sourceResults) {
      sourceResults.filter { it.isCloudStream }.map { it.sourceName.lowercase() }.toSet()
    }
  val playableSources =
    remember(sourceResults) { sourceResults.filter { it.streams.isNotEmpty() } }
  val promoItems =
    remember(sourceResults) { iosExtractPromotionalItems(sourceResults) }
  var showPromoNotices by remember { mutableStateOf(false) }
  val failedOrEmptySources =
    remember(sourceResults) { sourceResults.filter { !it.isLoading && it.streams.isEmpty() } }
  var showFailedAddons by remember { mutableStateOf(false) }
  val totalCount = remember(playableSources) { playableSources.sumOf { iosPlayableCountOf(it) } }
  val providerTabs =
    remember(chipSources) {
      if (chipSources.size > 1) listOf("All") + chipSources.map { it.sourceName }
      else chipSources.map { it.sourceName }
    }
  var selectedProvider by remember { mutableStateOf(providerTabs.firstOrNull() ?: "All") }
  LaunchedEffect(providerTabs) {
    if (selectedProvider !in providerTabs) {
      selectedProvider = providerTabs.firstOrNull() ?: "All"
    }
  }
  val qualityFilterOptions = remember { listOf("All", "4K", "1080p", "720p", "480p") }
  var selectedQualityFilter by remember { mutableStateOf("All") }
  var filterQuery by remember { mutableStateOf("") }
  var selectedSort by remember { mutableStateOf(IosSourcesSortOption.BEST) }

  var downloadStates by remember { mutableStateOf<Map<String, IosDownloadState>>(emptyMap()) }
  var pendingDownloadUrl by remember { mutableStateOf<String?>(null) }
  DownloadFeedbackEffect(pendingDownloadUrl) { url ->
    downloadStates = downloadStates + (url to IosDownloadState.DONE)
    pendingDownloadUrl = null
  }
  val triggerDownload: (VodStreamItem) -> Unit = { item ->
    val url = item.stream.url
    if (downloadStates[url] != IosDownloadState.DONE) {
      onSaveDownload(item)
      downloadStates = downloadStates + (url to IosDownloadState.LOADING)
      pendingDownloadUrl = url
    }
  }

  val groupedCards =
    remember(activeSources, selectedProvider, selectedQualityFilter, filterQuery, selectedSort) {
      iosFilterAndSortGroupedCards(
        activeSources = activeSources,
        selectedProvider = selectedProvider,
        selectedQuality = selectedQualityFilter,
        filterQuery = filterQuery,
        sortOption = selectedSort,
      )
    }
  val visibleStreamCount =
    remember(groupedCards) { groupedCards.sumOf { it.variants.size } }

  if (isFullScreenFallback) {
    VodSourcesFullScreenPage(
      title = title,
      heroBackdropUrl = heroBackdropUrl,
      heroLogoUrl = null,
      isLoading = isLoading,
      sourceResults = sourceResults,
      activeStreamUrl = activeStreamUrl,
      showSourceLogos = showSourceLogos,
      onRefresh = onRefresh,
      onBack = { isFullScreenFallback = false },
      onSelectStream = onSelectStream,
      onSaveDownload = onSaveDownload,
    )
    return
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var reloadTargetRotation by remember { mutableFloatStateOf(0f) }
  val reloadRotation by
    animateFloatAsState(
      targetValue = reloadTargetRotation,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
      label = "sheet_reload_spin",
    )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = IosSourcesColors.SheetSurface,
    scrimColor = BottomSheetDefaults.ScrimColor,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .fillMaxHeight(0.84f)
          .padding(bottom = 0.dp)
          .testTag("vod_sources_modal_sheet"),
    ) {
      // Header: "Sources" + "<Title> · <N> streams" | Expand + Reload circular icon buttons
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 0.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier.weight(1f).padding(end = 10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Sources",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
          )
          val shownCount =
            if (filterQuery.isNotBlank() || selectedQualityFilter != "All" || selectedProvider != "All") visibleStreamCount
            else totalCount
          val loadingSuffix = if (isLoading && sourceResults.isNotEmpty()) " · Loading…" else ""
          Text(
            text = "$title · $shownCount stream${if (shownCount == 1) "" else "s"}$loadingSuffix",
            fontSize = 12.sp,
            color = IosSourcesColors.SecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(IosSourcesColors.InnerControl)
                .clickable {
                  if (onOpenFullScreen != null) onOpenFullScreen()
                  else isFullScreenFallback = true
                }
                .testTag("sources_fullscreen_toggle"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Maximize,
              contentDescription = "Open full-screen sources",
              tint = Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(16.dp),
            )
          }

          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(IosSourcesColors.InnerControl)
                .clickable {
                  reloadTargetRotation += 360f
                  onRefresh()
                }
                .testTag("sources_sheet_reload_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Refresh,
              contentDescription = "Reload sources",
              tint = Color.White.copy(alpha = 0.92f),
              modifier =
                Modifier.size(16.dp)
                  .graphicsLayer { rotationZ = reloadRotation },
            )
          }
        }
      }

          // 1. Animated 5-slot Segmented Control (All, 4K, 1080p, 720p, 480p)
          IosResolutionSegmentedControl(
            options = qualityFilterOptions,
            selectedOption = selectedQualityFilter,
            onSelect = { selectedQualityFilter = it },
            testTagPrefix = "sources_quality_filter",
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
          )

          // 2. Horizontal Provider Pills
          if (providerTabs.isNotEmpty()) {
            IosProviderPillsRow(
              providerTabs = providerTabs,
              chipSources = chipSources,
              totalStreamCount = totalCount,
              selectedProvider = selectedProvider,
              showSourceLogos = showSourceLogos,
              imageLoader = imageLoader,
              onSelectProvider = { selectedProvider = it },
              contentPadding = PaddingValues(horizontal = 16.dp),
              testTagPrefix = "sources_provider_pill",
              modifier = Modifier.padding(bottom = 8.dp),
            )
          }

          // 3. Search + Sort Popover
          IosSearchAndSortRow(
            query = filterQuery,
            onQueryChange = { filterQuery = it },
            selectedSort = selectedSort,
            onSelectSort = { selectedSort = it },
            useRightChevronForSort = false,
            searchTestTag = "sources_sheet_search_input",
            sortTestTag = "sources_sheet_sort_button",
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
          )

          // 4. Inset-grouped GroupedStreamCard list (stable key = groupKey)
          val anyLoading = isLoading || sourceResults.any { it.isLoading }
          LazyColumn(
            // allowTop = false preserves ModalBottomSheet drag-down dismissal while bouncing at bottom.
            modifier = Modifier.fillMaxWidth().weight(1f).iosVerticalOverscroll(allowTop = false),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
          ) {
            if (anyLoading && sourceResults.isEmpty()) {
              item(key = "sheet_loading") {
                IosInsetGroupCard {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    CircularProgressIndicator(
                      color = IosSourcesColors.Blue,
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                    )
                    Text(
                      text = "Querying active CNC Portal VOD, Stremio & CloudStream sources…",
                      fontSize = 13.5.sp,
                      color = IosSourcesColors.SecondaryText,
                    )
                  }
                }
              }
            } else if (sourceResults.isEmpty() && !hasInstalledCloudStream) {
              item(key = "sheet_no_providers") {
                IosInsetGroupCard {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "No streaming providers configured",
                      fontSize = 15.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = Color.White,
                    )
                    Text(
                      text = "Enable active CNC Portal VOD sources or add a Stremio addon in Settings → Addons & Sources.",
                      fontSize = 12.5.sp,
                      color = IosSourcesColors.SecondaryText,
                    )
                  }
                }
              }
            } else if (groupedCards.isEmpty()) {
              val selectedSource = chipSources.firstOrNull { it.sourceName == selectedProvider }
              val showSpinner =
                selectedSource?.isLoading == true || (selectedProvider == "All" && anyLoading)
              item(key = "sheet_empty") {
                IosInsetGroupCard {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    if (showSpinner) {
                      CircularProgressIndicator(
                        color = IosSourcesColors.Blue,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                      )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Text(
                        text =
                          when {
                            selectedSource?.isLoading == true -> "Searching ${selectedSource.sourceName}…"
                            selectedProvider == "All" && anyLoading -> "Searching active streaming sources…"
                            selectedSource != null && selectedSource.streams.isEmpty() ->
                              "${selectedSource.sourceName} · ${selectedSource.displayStatusBadge()}"
                            filterQuery.isNotBlank() -> "No streams match your filter."
                            selectedQualityFilter != "All" -> "No $selectedQualityFilter streams available."
                            else -> "No streams returned by $selectedProvider."
                          },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                      )
                      val detailErr =
                        selectedSource?.error
                          ?.takeIf { it.isNotBlank() && selectedSource.streams.isEmpty() }
                          ?.let { iosNormalizeDiagnosticText(it) }
                      if (detailErr != null) {
                        Text(
                          text = detailErr,
                          fontSize = 12.sp,
                          color = IosSourcesColors.SecondaryText,
                          maxLines = 4,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            } else {
              item(key = "sheet_grouped_header_spacer") {
                Spacer(Modifier.height(0.dp))
              }
              itemsIndexed(
                items = groupedCards,
                key = { _, card -> card.groupKey },
                contentType = { _, _ -> "ios_grouped_stream" },
              ) { idx, card ->
                val isFirst = idx == 0
                val isLast = idx == groupedCards.lastIndex
                val rowShape =
                  when {
                    isFirst && isLast -> RoundedCornerShape(14.dp)
                    isFirst -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                    isLast -> RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
                    else -> RoundedCornerShape(0.dp)
                  }
                val isCs = card.sourceName.lowercase() in cloudStreamSourcesSet
                val cardDownloadState =
                  card.variants.firstOrNull { downloadStates[it.stream.url] == IosDownloadState.LOADING }?.let { IosDownloadState.LOADING }
                    ?: card.variants.firstOrNull { downloadStates[it.stream.url] == IosDownloadState.DONE }?.let { IosDownloadState.DONE }
                    ?: IosDownloadState.IDLE

                Surface(
                  color = IosSourcesColors.GroupContainer,
                  shape = rowShape,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    IosGroupedStreamRow(
                      card = card,
                      isCloudStream = isCs,
                      activeStreamUrl = activeStreamUrl,
                      downloadState = cardDownloadState,
                      showSourceLogos = showSourceLogos,
                      imageLoader = imageLoader,
                      onPlayVariant = onSelectStream,
                      onDownloadVariant = triggerDownload,
                    )
                    if (!isLast) {
                      IosHairlineDivider(startPadding = 58.dp, endPadding = 14.dp)
                    }
                  }
                }
              }
              if (isLoading) {
                item(key = "sources_loading_more_footer") {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    CircularProgressIndicator(
                      color = IosSourcesColors.Blue,
                      modifier = Modifier.size(15.dp),
                      strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = "Checking remaining addons…",
                      fontSize = 12.sp,
                      color = IosSourcesColors.SecondaryText,
                    )
                  }
                }
              }
            }

            if (failedOrEmptySources.isNotEmpty() && !isLoading) {
              item(key = "sources_failed_toggle_footer") {
                IosFailedSourcesSection(
                  failedOrEmptySources = failedOrEmptySources,
                  expanded = showFailedAddons,
                  onToggle = { showFailedAddons = !showFailedAddons },
                  toggleTestTag = "sources_show_failed_toggle",
                  modifier = Modifier.padding(top = 8.dp),
                )
              }
            }

            if (promoItems.isNotEmpty() && !isLoading) {
              item(key = "sources_promo_notices_footer") {
                IosPromoNoticesSection(
                  promoItems = promoItems,
                  expanded = showPromoNotices,
                  onToggle = { showPromoNotices = !showPromoNotices },
                  onOpenItem = onSelectStream,
                  toggleTestTag = "sources_show_promo_toggle",
                )
              }
            }

            item(key = "sheet_nav_bar_spacer") {
              Spacer(Modifier.navigationBarsPadding())
            }
          }
    }
  }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun VodGroupedSourceCardItem(
  card: VodGroupedStreamCard,
  cardBg: Color,
  cardBorder: Color,
  activeStreamUrl: String?,
  showSourceLogos: Boolean,
  circularLogo: Boolean,
  maxPreviewLines: Int,
  imageLoader: coil.ImageLoader,
  onSelectStream: (VodStreamItem) -> Unit,
  onSaveDownload: (VodStreamItem) -> Unit,
) {
  val colors = NovaTheme.colors
  val matchingActiveVariant =
    card.variants.firstOrNull { !activeStreamUrl.isNullOrBlank() && it.stream.url == activeStreamUrl }
  var selectedAudioFilter by remember(card.groupKey, activeStreamUrl) {
    mutableStateOf<String?>(null)
  }
  val primaryVariant =
    matchingActiveVariant
      ?: selectedAudioFilter?.let { audio ->
        card.variants.firstOrNull { v ->
          v.parsedDetails?.audioLanguages.orEmpty().any { it.equals(audio, ignoreCase = true) }
        }
      }
      ?: card.variants.first()
  val isGroupActive = matchingActiveVariant != null
  val activeDetails = primaryVariant.parsedDetails
  val displayedVariants =
    remember(card.variants, selectedAudioFilter) {
      val audio = selectedAudioFilter
      if (audio.isNullOrBlank()) {
        card.variants
      } else {
        card.variants.filter { v ->
          v.parsedDetails?.audioLanguages.orEmpty().any { it.equals(audio, ignoreCase = true) }
        }.ifEmpty { card.variants }
      }
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = cardBg,
    border =
      BorderStroke(
        width = if (isGroupActive) 1.25.dp else 0.85.dp,
        color = if (isGroupActive) colors.accentBlue else cardBorder,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable { onSelectStream(primaryVariant) }
        .testTag("sources_modal_grouped_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        GroupedSourceLeadingBadge(
          logoUrl = if (showSourceLogos) card.sourceLogoUrl else null,
          isSelected = isGroupActive,
          sourceName = card.sourceName,
          imageLoader = imageLoader,
          badgeShape = if (circularLogo) CircleShape else RoundedCornerShape(10.dp),
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = card.baseTitle,
            style =
              MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp,
                fontWeight = if (isGroupActive) FontWeight.Bold else FontWeight.SemiBold,
              ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val countSummary =
            when {
              card.qualities.size > 1 -> "${card.qualities.size} qualities"
              card.variants.size > 1 -> "${card.variants.size} links"
              else -> null
            }
          val audioSummary =
            card.audioOptions.takeIf { it.size > 1 }?.let { "${it.size} audio" }
          Text(
            text =
              listOfNotNull(
                card.sourceName.takeIf { it.isNotBlank() },
                countSummary,
                audioSummary,
              ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = if (isGroupActive) colors.accentBlue else colors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Resolution pills (sorted descending, showing size directly on the button)
      androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        displayedVariants.forEachIndexed { vIdx, variant ->
          val variantSelected =
            !activeStreamUrl.isNullOrBlank() && activeStreamUrl == variant.stream.url
          val pillBg =
            when {
              variantSelected -> colors.accentBlue
              colors.isDark -> Color(0xFF1D1D22)
              else -> Color(0xFFECECF0)
            }
          val pillFg =
            if (variantSelected) contrastingOnColor(colors.accentBlue)
            else colors.textPrimary
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = pillBg,
            border =
              if (variantSelected) null
              else BorderStroke(0.75.dp, cardBorder),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectStream(variant) }
                .testTag("sources_quality_pill_${vIdx}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = if (variantSelected) SolarIcons.Linear.Check else SolarIcons.Bold.Play,
                contentDescription = "Play ${variant.qualityBadge}",
                tint = pillFg,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = variant.qualityBadge,
                style =
                  MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                color = pillFg,
              )
              val sizeText = variant.parsedDetails?.fileSizeBadge ?: variant.parsedDetails?.bitrateBadge
              if (!sizeText.isNullOrBlank()) {
                Text(
                  text = sizeText,
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Medium,
                    ),
                  color = pillFg.copy(alpha = 0.72f),
                )
              }
            }
          }
        }
      }

      // Audio selector pills when multiple audio options exist across variants
      if (card.audioOptions.size > 1) {
        androidx.compose.foundation.layout.FlowRow(
          modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          card.audioOptions.forEachIndexed { aIdx, audio ->
            val audioSelected =
              selectedAudioFilter.equals(audio, ignoreCase = true) ||
                (selectedAudioFilter == null &&
                  matchingActiveVariant?.parsedDetails?.audioLanguages.orEmpty()
                    .any { it.equals(audio, ignoreCase = true) })
            Surface(
              shape = RoundedCornerShape(999.dp),
              color =
                when {
                  audioSelected -> colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                  colors.isDark -> Color.White.copy(alpha = 0.05f)
                  else -> Color.Black.copy(alpha = 0.04f)
                },
              border =
                BorderStroke(
                  width = if (audioSelected) 1.dp else 0.65.dp,
                  color = if (audioSelected) colors.accentBlue else cardBorder,
                ),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable {
                    val nextFilter = if (selectedAudioFilter.equals(audio, ignoreCase = true)) null else audio
                    selectedAudioFilter = nextFilter
                    if (nextFilter != null) {
                      val bestMatch =
                        card.variants.firstOrNull { v ->
                          v.parsedDetails?.audioLanguages.orEmpty()
                            .any { it.equals(nextFilter, ignoreCase = true) }
                        }
                      if (bestMatch != null && card.variants.size > 1) {
                        onSelectStream(bestMatch)
                      }
                    }
                  }
                  .testTag("sources_audio_pill_${aIdx}"),
            ) {
              Text(
                text = audio,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (audioSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                color = if (audioSelected) colors.accentBlue else colors.textSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }
      }

      // Strictly deduplicated meta badges — never repeats H.264/HEVC or file size shown on resolution pill
      val displayedSize = primaryVariant.parsedDetails?.fileSizeBadge ?: primaryVariant.parsedDetails?.bitrateBadge
      val dedupedBadges =
        remember(primaryVariant, displayedSize, card.audioOptions.size) {
          VodStreamParser.buildDedupedMetaBadges(
            variants = listOf(primaryVariant),
            displayedSizeLabel = displayedSize,
            includeAudioLanguages = card.audioOptions.size <= 1,
          ).distinctBy { it.lowercase() }
        }
      if (dedupedBadges.isNotEmpty()) {
        androidx.compose.foundation.layout.FlowRow(
          modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          dedupedBadges.forEach { badgeText ->
            SourceMetaBadgeChip(text = badgeText)
          }
        }
      }

      val preview =
        activeDetails?.descriptionPreview
          ?: primaryVariant.stream.subtitle.takeIf { it.isNotBlank() && !it.equals(card.baseTitle, true) }
      if (!preview.isNullOrBlank()) {
        Text(
          text = preview,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
          color = colors.textSecondary,
          maxLines = maxPreviewLines,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(end = 10.dp),
        )
      }
    }
  }
}

@Composable
internal fun GroupedSourceLeadingBadge(
  logoUrl: String?,
  isSelected: Boolean,
  sourceName: String,
  imageLoader: coil.ImageLoader,
  badgeShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp),
) {
  val colors = NovaTheme.colors
  var loadFailed by remember(logoUrl) { mutableStateOf(false) }
  Box(
    modifier =
      Modifier.size(38.dp)
        .clip(badgeShape)
        .background(
          when {
            isSelected && colors.isDark -> Color.White
            isSelected -> Color(0xFF111114)
            colors.isDark -> Color(0xFF18181B)
            else -> Color(0xFFECECF0)
          }
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (!logoUrl.isNullOrBlank() && !loadFailed) {
      AsyncImage(
        model = logoUrl,
        imageLoader = imageLoader,
        contentDescription = "$sourceName logo",
        contentScale = ContentScale.Crop,
        onError = { loadFailed = true },
        modifier = Modifier.fillMaxSize().clip(badgeShape),
      )
      if (isSelected) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .size(14.dp)
              .clip(CircleShape)
              .background(colors.accentBlue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Active stream",
            tint = contrastingOnColor(colors.accentBlue),
            modifier = Modifier.size(9.dp),
          )
        }
      }
    } else {
      Icon(
        imageVector = if (isSelected) SolarIcons.Linear.Check else SolarIcons.Bold.Play,
        contentDescription = if (isSelected) "Active stream" else "Play stream",
        tint =
          when {
            isSelected && colors.isDark -> Color(0xFF0A0A0C)
            isSelected -> Color.White
            else -> colors.textPrimary
          },
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
internal fun SourceMetaBadgeChip(text: String) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
  ) {
    Text(
      text = text,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
        ),
      color = colors.textSecondary,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}

@Composable
internal fun EpisodeThumbnailCard(
  episode: StremioVideo,
  fallbackBackdropUrl: String?,
  runtime: String?,
  isSelected: Boolean,
  isWatched: Boolean,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  onToggleWatched: () -> Unit,
  modifier: Modifier = Modifier,
  isNowPlaying: Boolean = false,
  isPlaybackActive: Boolean = false,
  hideDetailsWhenPlaying: Boolean = false,
  fallbackRating: String? = null,
  cardAspectRatio: Float = 16f / 10.5f,
) {
  val colors = NovaTheme.colors
  val thumbUrl = episode.thumbnail?.takeIf { it.isNotBlank() } ?: fallbackBackdropUrl
  val formattedAirDate = formatEpisodeAirDate(episode.released)
  val resolvedRuntimeText =
    (episode.resolvedRuntime ?: runtime)
      ?.trim()
      ?.takeIf { it.isNotBlank() }
      ?.let { raw ->
        raw.replace(Regex("\\s*min(utes?)?$", RegexOption.IGNORE_CASE), "m")
      }
  val resolvedRatingText =
    (episode.resolvedRating ?: fallbackRating)
      ?.trim()
      ?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }
  val seasonNum = episode.season ?: 1
  val epBadgeLabel = "S$seasonNum E${episode.resolvedEpisodeNumber}"
  val activeOutlineColor = if (colors.isDark) Color.White else Color(0xFF0A0A0C)
  val minimalPlayingMode = isNowPlaying && hideDetailsWhenPlaying

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFF141418),
    border =
      when {
        isNowPlaying -> BorderStroke(1.5.dp, activeOutlineColor)
        isSelected -> BorderStroke(1.dp, activeOutlineColor.copy(alpha = 0.65f))
        else -> null
      },
    modifier =
      modifier
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag("episode_card_${episode.resolvedEpisodeNumber}"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(cardAspectRatio)
          .background(if (colors.isDark) Color(0xFF141418) else Color(0xFF1C1C22)),
    ) {
      if (!thumbUrl.isNullOrBlank()) {
        AsyncImage(
          model = thumbUrl,
          imageLoader = imageLoader,
          contentDescription = episode.displayTitle,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      if (isNowPlaying) {
        // Dim thumbnail artwork smoothly for the active episode
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = if (minimalPlayingMode) 0.48f else 0.42f)),
        )
      }

      if (!minimalPlayingMode) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  0.0f to Color.Black.copy(alpha = 0.06f),
                  0.30f to Color.Black.copy(alpha = 0.24f),
                  0.62f to Color.Black.copy(alpha = 0.72f),
                  1.0f to Color.Black.copy(alpha = 0.94f),
                )
              )
        )
      }

      if (isNowPlaying) {
        // Centered 3 vertical pulsing equalizer bars on the dimmed thumbnail
        Box(
          modifier =
            Modifier.align(if (minimalPlayingMode) Alignment.Center else Alignment.TopCenter)
              .then(if (minimalPlayingMode) Modifier else Modifier.padding(top = 34.dp))
              .testTag("episode_now_watching_overlay_${episode.resolvedEpisodeNumber}"),
          contentAlignment = Alignment.Center,
        ) {
          CenteredThumbnailEqualizerBars(
            isAnimating = isPlaybackActive,
            barWidth = if (minimalPlayingMode) 5.5.dp else 4.5.dp,
            maxHeight = if (minimalPlayingMode) 30.dp else 22.dp,
            restingHeight = if (minimalPlayingMode) 8.dp else 6.dp,
            spacing = if (minimalPlayingMode) 4.5.dp else 3.5.dp,
            barColor = Color.White,
          )
        }
      }

      if (!minimalPlayingMode) {
      // Top-right clean Watched toggle
      IconButton(
        onClick = onToggleWatched,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(4.dp)
            .testTag("episode_watched_toggle_${episode.resolvedEpisodeNumber}"),
      ) {
        Box(
          modifier =
            Modifier.size(28.dp)
              .clip(CircleShape)
              .background(
                if (isWatched) colors.accentBlue.copy(alpha = 0.92f)
                else Color.Black.copy(alpha = 0.48f)
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isWatched) SolarIcons.Linear.Check else SolarIcons.Linear.Eye,
            contentDescription = if (isWatched) "Episode watched" else "Mark episode watched",
            tint = if (isWatched) contrastingOnColor(colors.accentBlue) else Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(15.dp),
          )
        }
      }

      // Uncluttered bottom content stack inside gradient artwork
      Column(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.Black.copy(alpha = 0.54f),
          modifier =
            Modifier.testTag(
              if (isNowPlaying) "episode_now_playing_badge_${episode.resolvedEpisodeNumber}"
              else "episode_code_badge_${episode.resolvedEpisodeNumber}"
            ),
        ) {
          Text(
            text = epBadgeLabel,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
              ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
          )
        }

          Text(
            text = episode.displayTitle,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 20.sp,
              ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          if (!episode.displayOverview.isNullOrBlank()) {
            Text(
              text = episode.displayOverview!!,
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontSize = 12.5.sp,
                  lineHeight = 16.5.sp,
                ),
              color = Color.White.copy(alpha = 0.82f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (resolvedRuntimeText != null || resolvedRatingText != null || formattedAirDate != null) {
            Spacer(Modifier.height(1.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
              ) {
                if (resolvedRuntimeText != null) {
                  Text(
                    text = resolvedRuntimeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                  )
                }
                if (resolvedRatingText != null) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.clip(RoundedCornerShape(4.dp))
                          .background(Color(0xFFF5C518))
                          .padding(horizontal = 5.dp, vertical = 1.5.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "IMDb",
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp,
                          ),
                        color = Color(0xFF0A0A0C),
                      )
                    }
                    Text(
                      text = resolvedRatingText,
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = Color(0xFFF5C518),
                      maxLines = 1,
                    )
                  }
                }
              }

              if (formattedAirDate != null) {
                Text(
                  text = formattedAirDate,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                  color = Color.White.copy(alpha = 0.80f),
                  maxLines = 1,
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
internal fun EpisodeCompactRow(
  episode: StremioVideo,
  fallbackBackdropUrl: String?,
  isNowPlaying: Boolean,
  isPlaybackActive: Boolean,
  isWatched: Boolean,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  onToggleWatched: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val thumbUrl = episode.thumbnail?.takeIf { it.isNotBlank() } ?: fallbackBackdropUrl
  val activeBg =
    when {
      isNowPlaying && colors.isDark -> Color(0xFF2C2C2E)
      isNowPlaying -> colors.accentBlue.copy(alpha = 0.12f)
      else -> Color.Transparent
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = activeBg,
    border = null,
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("episode_compact_row_${episode.resolvedEpisodeNumber}"),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.width(112.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceElevated),
      ) {
        if (!thumbUrl.isNullOrBlank()) {
          AsyncImage(
            model = thumbUrl,
            imageLoader = imageLoader,
            contentDescription = episode.displayTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        if (isNowPlaying) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f)),
            contentAlignment = Alignment.Center,
          ) {
            CenteredThumbnailEqualizerBars(
              isAnimating = isPlaybackActive,
              barWidth = 3.5.dp,
              maxHeight = 18.dp,
              restingHeight = 5.dp,
              spacing = 3.dp,
              barColor = Color.White,
              modifier = Modifier.testTag("episode_compact_equalizer_${episode.resolvedEpisodeNumber}"),
            )
          }
        }
        if (isWatched) {
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(5.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(colors.accentBlue.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "Watched",
              tint = contrastingOnColor(colors.accentBlue),
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isNowPlaying) {
            PulsingNowPlayingDot(
              color = colors.accentBlue,
              isAnimating = isPlaybackActive,
            )
            Text(
              text = "E${episode.resolvedEpisodeNumber} · NOW PLAYING",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.5.sp,
                ),
              color = colors.accentBlue,
              maxLines = 1,
              modifier = Modifier.testTag("episode_now_playing_badge_${episode.resolvedEpisodeNumber}"),
            )
          } else {
            Text(
              text = "E${episode.resolvedEpisodeNumber}",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              color = colors.textTertiary,
              maxLines = 1,
            )
          }
        }
        Text(
          text = episode.displayTitle,
          style =
            MaterialTheme.typography.bodyMedium.copy(
              fontSize = 14.sp,
              fontWeight = if (isNowPlaying) FontWeight.Bold else FontWeight.SemiBold,
              lineHeight = 18.sp,
            ),
          color = colors.textPrimary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onToggleWatched,
        modifier = Modifier.testTag("episode_compact_watched_${episode.resolvedEpisodeNumber}"),
      ) {
        Icon(
          imageVector = if (isWatched) SolarIcons.Bold.CheckCircle else SolarIcons.Linear.Eye,
          contentDescription = if (isWatched) "Mark unwatched" else "Mark watched",
          tint = if (isWatched) colors.accentBlue else colors.textTertiary.copy(alpha = 0.72f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun PulsingNowPlayingDot(
  color: Color,
  isAnimating: Boolean,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "nowPlayingPulse")
  val pulseScale by
    transition.animateFloat(
      initialValue = 0.80f,
      targetValue = 1.32f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "nowPlayingDotScale",
    )
  val pulseAlpha by
    transition.animateFloat(
      initialValue = 0.55f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "nowPlayingDotAlpha",
    )

  Box(
    modifier = modifier.size(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (isAnimating) {
      Box(
        modifier =
          Modifier.size(8.dp)
            .graphicsLayer {
              scaleX = pulseScale
              scaleY = pulseScale
              alpha = (1f - (pulseScale - 0.80f) / 0.52f).coerceIn(0.18f, 0.55f)
            }
            .clip(CircleShape)
            .background(color)
      )
    }
    Box(
      modifier =
        Modifier.size(6.dp)
          .graphicsLayer { alpha = if (isAnimating) pulseAlpha else 0.72f }
          .clip(CircleShape)
          .background(color)
    )
  }
}

@Composable
internal fun CenteredThumbnailEqualizerBars(
  isAnimating: Boolean,
  barWidth: androidx.compose.ui.unit.Dp = 4.5.dp,
  maxHeight: androidx.compose.ui.unit.Dp = 24.dp,
  restingHeight: androidx.compose.ui.unit.Dp = 5.dp,
  spacing: androidx.compose.ui.unit.Dp = 3.5.dp,
  barColor: Color = Color.White,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "centeredEpisodeEqualizer")
  val bar1 by
    transition.animateFloat(
      initialValue = 0.28f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "centerEqBar1",
    )
  val bar2 by
    transition.animateFloat(
      initialValue = 0.96f,
      targetValue = 0.26f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 340, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "centerEqBar2",
    )
  val bar3 by
    transition.animateFloat(
      initialValue = 0.36f,
      targetValue = 0.92f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 490, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "centerEqBar3",
    )

  val h1 by animateDpAsState(
    targetValue = if (isAnimating) (maxHeight * bar1).coerceAtLeast(restingHeight) else restingHeight,
    animationSpec = tween(durationMillis = 120),
    label = "centerEqH1",
  )
  val h2 by animateDpAsState(
    targetValue = if (isAnimating) (maxHeight * bar2).coerceAtLeast(restingHeight) else restingHeight,
    animationSpec = tween(durationMillis = 120),
    label = "centerEqH2",
  )
  val h3 by animateDpAsState(
    targetValue = if (isAnimating) (maxHeight * bar3).coerceAtLeast(restingHeight) else restingHeight,
    animationSpec = tween(durationMillis = 120),
    label = "centerEqH3",
  )

  Row(
    modifier = modifier.height(maxHeight),
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(spacing),
  ) {
    Box(
      modifier = Modifier.width(barWidth).height(h1).clip(RoundedCornerShape(999.dp)).background(barColor)
    )
    Box(
      modifier = Modifier.width(barWidth).height(h2).clip(RoundedCornerShape(999.dp)).background(barColor)
    )
    Box(
      modifier = Modifier.width(barWidth).height(h3).clip(RoundedCornerShape(999.dp)).background(barColor)
    )
  }
}

@Composable
internal fun YoutubeTrailerCard(
  title: String,
  backdropUrl: String?,
  youtubeTrailerId: String?,
  trailerThumbUrl: String?,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = colors.surfaceCard,
    border = BorderStroke(0.85.dp, colors.hairline),
    modifier =
      modifier
        .fillMaxWidth()
        .aspectRatio(16f / 9f)
        .clip(RoundedCornerShape(22.dp))
        .clickable(onClick = onClick)
        .testTag("vod_detail_trailer_card"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      if (!backdropUrl.isNullOrBlank()) {
        AsyncImage(
          model = backdropUrl,
          imageLoader = imageLoader,
          contentDescription = "$title trailer preview",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      if (!trailerThumbUrl.isNullOrBlank()) {
        AsyncImage(
          model = trailerThumbUrl,
          imageLoader = imageLoader,
          contentDescription = "$title official YouTube trailer",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.08f),
                0.58f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.68f),
              )
            )
      )

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomStart)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.Black.copy(alpha = 0.62f),
          border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
        ) {
          Text(
            text = if (!youtubeTrailerId.isNullOrBlank()) "Official Trailer" else "Find Trailer on YouTube",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xFFFF0000).copy(alpha = 0.86f),
        ) {
          Text(
            text = "YouTube",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
              ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
internal fun CastAvatarCard(
  member: VodCastMember,
  imageLoader: coil.ImageLoader,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  var photoFailed by remember(member.photoUrl) { mutableStateOf(false) }
  val canLoadPhoto = !member.photoUrl.isNullOrBlank() && !photoFailed

  val palette =
    remember(member.name) {
      val palettes =
        listOf(
          Color(0xFF1D4ED8) to Color(0xFF0EA5E9),
          Color(0xFF7C3AED) to Color(0xFFEC4899),
          Color(0xFF0F766E) to Color(0xFF22C55E),
          Color(0xFFB45309) to Color(0xFFF59E0B),
          Color(0xFF4338CA) to Color(0xFF38BDF8),
          Color(0xFF9F1239) to Color(0xFFFB7185),
        )
      palettes[abs(member.name.hashCode()) % palettes.size]
    }
  val initials =
    remember(member.name) {
      member.name
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }
    }

  Column(
    modifier =
      modifier
        .width(92.dp)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .then(
          if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )
        .padding(vertical = 2.dp)
        .testTag("cast_card_${member.name}"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Surface(
      shape = CircleShape,
      color = colors.surfaceCard,
      border = BorderStroke(1.dp, colors.hairline),
      modifier = Modifier.size(80.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(palette.first, palette.second))),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initials,
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.5.sp,
            ),
          color = Color.White,
        )
        if (canLoadPhoto) {
          AsyncImage(
            model = member.photoUrl,
            imageLoader = imageLoader,
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            onError = { photoFailed = true },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
    Text(
      text = member.name,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.SemiBold,
          lineHeight = 14.sp,
        ),
      color = colors.textPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
    if (!member.role.isNullOrBlank()) {
      Text(
        text = member.role,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

internal fun formatEpisodeAirDate(raw: String?): String? {
  val clean = raw?.trim()?.takeIf { it.length >= 10 } ?: return null
  val isoDate = clean.substring(0, 10)
  return runCatching {
    val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(isoDate)
    if (parsed != null) {
      java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US).format(parsed)
    } else {
      isoDate
    }
  }.getOrDefault(isoDate)
}

@Composable
internal fun DetailInfoRow(
  label: String,
  value: String,
) {
  val colors = NovaTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = colors.textSecondary,
    )
    Spacer(Modifier.width(18.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
      color = colors.textPrimary,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1f, fill = false),
    )
  }
}
