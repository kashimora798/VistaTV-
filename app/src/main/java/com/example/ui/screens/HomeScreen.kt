package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.data.addon.ContinueWatchingItem
import com.example.ui.components.LocalActiveRankingSkin
import com.example.ui.components.drawStyledRankingNumeral
import com.example.ui.components.rememberRankingSkinAnimProgress
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.TmdbEntityKind
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey
import com.example.data.model.CatalogRowStyle
import com.example.data.model.CatalogSizeOption
import com.example.data.model.Channel
import com.example.data.model.EntityHomeLayoutOption
import com.example.data.model.HomeCatalogLayoutOption
import com.example.data.model.HomeHeroStyle
import com.example.ui.components.CatalogRowStyleDialog
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.ChannelQuickActionDialog
import com.example.ui.components.ContinueWatchingContextDialog
import com.example.ui.components.EntityHomeLayoutDialog
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VistaFloatingSmartHeader
import com.example.ui.components.VodTitleLogoOrText
import com.example.ui.components.VodWatchStatusDialog
import com.example.ui.components.blurredBackdrop
import com.example.ui.components.horizontalDepthScale
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberElasticParallaxState
import com.example.ui.components.rememberSizedImageRequest
import com.example.ui.components.rememberSmartScrollHeaderState
import kotlinx.coroutines.delay
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.localizedCatalogTitle
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.VodUiState
import kotlin.math.roundToInt

val LocalStartupHomeHeroStyle =
  androidx.compose.runtime.staticCompositionLocalOf<HomeHeroStyle?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
  uiState: MainUiState,
  vodState: VodUiState,
  bottomContentPadding: PaddingValues,
  onLoadHome: (Boolean) -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenLiveTv: () -> Unit,
  onOpenWatch: () -> Unit,
  onPlayChannel: (Channel) -> Unit,
  onOpenVodItem: (VodCatalogItem) -> Unit,
  onResumeContinueWatching: (ContinueWatchingItem) -> Unit,
  onPlayManuallyContinueWatching: (ContinueWatchingItem) -> Unit = onResumeContinueWatching,
  onToggleLibrary: (VodLibraryItem) -> Unit = {},
  onEnsureInLibrary: (VodLibraryItem) -> Unit = {},
  onToggleFavoriteChannel: (Channel) -> Unit = {},
  onHideChannel: (Channel) -> Unit = {},
  onSetWatchStatus: (type: String, id: String, title: String, WatchStatus?) -> Unit = { _, _, _, _ -> },
  onRemoveContinueWatching: (id: String, type: String) -> Unit = { _, _ -> },
  onRestartContinueWatching: (ContinueWatchingItem) -> Unit = {},
  catalogRowStyles: Map<String, CatalogRowStyle> = emptyMap(),
  onSetCatalogRowStyle: (String, CatalogRowStyle) -> Unit = { _, _ -> },
  onToggleHomeRowHidden: (String, Boolean) -> Unit = { _, _ -> },
  onSetEntityHomeLayout: (EntityHomeLayoutOption) -> Unit = {},
  onOpenCastMember: (VodCastMember) -> Unit = {},
  onOpenEntity: (TmdbProductionEntity) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val activeProfileSlotId = uiState.preferences.activeProfileSlotId
  val startupHiddenIds =
    remember(context, activeProfileSlotId, uiState.preferencesReady) {
      if (uiState.preferencesReady) emptySet()
      else com.example.data.local.StartupProfileCache.loadHiddenHomeCatalogs(context, activeProfileSlotId)
    }
  val hiddenCatalogIds =
    if (!uiState.preferencesReady) startupHiddenIds
    else uiState.preferences.hiddenHomeCatalogIds

  val resolveHomeRowStyle: (String) -> CatalogRowStyle =
    remember(catalogRowStyles, uiState.preferences.homeCatalogLayout) {
      { rowKey: String ->
        catalogRowStyles[rowKey]
          ?: when {
            rowKey == "home_${HomeFeedCatalogs.ROW_TOP_10_WEEK}" -> CatalogRowStyle.RANKING
            rowKey == HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> CatalogRowStyle.HORIZONTAL
            uiState.preferences.homeCatalogLayout == HomeCatalogLayoutOption.HORIZONTAL_ROW ->
              CatalogRowStyle.HORIZONTAL
            else -> CatalogRowStyle.POSTERS
          }
      }
    }

  val enabledHomeRows =
    remember(uiState.preferences.homeFeedRows, hiddenCatalogIds) {
      HomeFeedCatalogs.mergeWithDefaults(uiState.preferences.homeFeedRows).filter {
        it.enabled &&
          it.companyOrPlatform == null &&
          HomeFeedCatalogs.canonicalRowId(it.id) !in hiddenCatalogIds
      }
    }
  val heroCatalogId = uiState.preferences.homeHeroCatalogId
  val catalogSize = uiState.preferences.catalogSize
  val catalogSizeFraction = uiState.preferences.catalogSizeFraction
  val cornerRadiusDp = uiState.preferences.catalogCornerRadiusDp
  val entityHomeLayout = uiState.preferences.entityHomeLayout
  val showPosterTitles = uiState.preferences.showPosterTitles
  val showCardType = uiState.preferences.showHomeCardType
  val showCardYear = uiState.preferences.showHomeCardYear
  val showCardRating = uiState.preferences.showHomeCardRating
  val hideCardMetadata = uiState.preferences.hideHomeCardMetadata

  LaunchedEffect(enabledHomeRows, heroCatalogId) {
    onLoadHome(false)
  }

  val startupHeroStyle = LocalStartupHomeHeroStyle.current
  val heroStyle =
    if (!uiState.preferencesReady && startupHeroStyle != null) startupHeroStyle
    else uiState.preferences.homeHeroStyle

  val mainListState = rememberLazyListState()
  val firstVisibleIndexProvider: () -> Int =
    remember(mainListState) { { mainListState.firstVisibleItemIndex } }
  val firstVisibleOffsetProvider: () -> Int =
    remember(mainListState) { { mainListState.firstVisibleItemScrollOffset } }
  val headerVisibility =
    rememberSmartScrollHeaderState(
      firstVisibleIndexProvider = firstVisibleIndexProvider,
      firstVisibleOffsetProvider = firstVisibleOffsetProvider,
    )

  val heroScrollPxProvider: () -> Float =
    remember(mainListState) {
      {
        if (mainListState.firstVisibleItemIndex == 0) {
          mainListState.firstVisibleItemScrollOffset.toFloat()
        } else {
          1200f
        }
      }
    }

  val continueItems = uiState.preferences.continueWatchingItems
  val (favoritePlatforms, favoriteCompanies) =
    remember(uiState.preferences.favoriteEntities) {
      uiState.preferences.favoriteEntities.partition { it.kind == TmdbEntityKind.PLATFORM }
    }
  val liveNowChannels = remember(uiState.visibleChannels, uiState.recentlyWatched) {
    val combined = (uiState.recentlyWatched + uiState.visibleChannels).distinctBy { it.id }
    combined.take(12)
  }

  val heroShuffleSeed = remember(heroCatalogId) { kotlin.random.Random.nextLong() }
  val heroItems =
    remember(
      heroCatalogId,
      vodState.homeFeedCatalogs,
      vodState.trendingMovies,
      vodState.trendingSeries,
      heroShuffleSeed,
    ) {
      val pool =
        if (heroCatalogId == HomeFeedCatalogs.HERO_CATALOG_MIXED) {
          val mixed = mutableListOf<VodCatalogItem>()
          val max = maxOf(vodState.trendingMovies.size, vodState.trendingSeries.size)
          for (i in 0 until max) {
            vodState.trendingMovies.getOrNull(i)?.let { mixed.add(it) }
            vodState.trendingSeries.getOrNull(i)?.let { mixed.add(it) }
          }
          mixed.distinctBy { "${it.type}_${it.id}" }
        } else {
          vodState.homeFeedCatalogs[heroCatalogId].orEmpty().ifEmpty {
            when (heroCatalogId) {
              HomeFeedCatalogs.ROW_POPULAR_MOVIES -> vodState.trendingMovies
              HomeFeedCatalogs.ROW_POPULAR_SERIES -> vodState.trendingSeries
              else -> (vodState.trendingMovies + vodState.trendingSeries).distinctBy { "${it.type}_${it.id}" }
            }
          }
        }
      pool
        .filter { !it.background.isNullOrBlank() || !it.poster.isNullOrBlank() }
        .shuffled(kotlin.random.Random(heroShuffleSeed))
        .take(5)
    }

  val topTenItems =
    remember(vodState.trendingMovies, vodState.trendingSeries) {
      (vodState.trendingMovies.take(6) + vodState.trendingSeries.take(4)).take(10)
    }

  val dedupedHomeCatalogs =
    remember(
      enabledHomeRows,
      vodState.homeFeedCatalogs,
      vodState.trendingMovies,
      vodState.trendingSeries,
      topTenItems,
    ) {
      val rawByRow =
        enabledHomeRows.associate { rowPref ->
          val rawList =
            vodState.homeFeedCatalogs[rowPref.id].orEmpty().ifEmpty {
              when (rowPref.id) {
                HomeFeedCatalogs.ROW_TOP_10_WEEK -> topTenItems
                HomeFeedCatalogs.ROW_POPULAR_MOVIES -> vodState.trendingMovies
                HomeFeedCatalogs.ROW_POPULAR_SERIES -> vodState.trendingSeries
                else -> emptyList()
              }
            }
          rowPref.id to StremioAddonClient.filterDiscoveryItemsByYear(rawList)
        }
      StremioAddonClient.deduplicateHomeCatalogRows(
        rowIdsInOrder = enabledHomeRows.map { it.id },
        catalogsByRowId = rawByRow,
      )
    }

  val savedKeys =
    remember(uiState.preferences.libraryItems) {
      uiState.preferences.libraryItems.map { "${it.type}_${it.id}" }.toSet()
    }
  val watchStatuses = uiState.preferences.vodWatchStatuses

  var longPressedVod by remember { mutableStateOf<VodCatalogItem?>(null) }
  var longPressedContinueWatching by remember { mutableStateOf<ContinueWatchingItem?>(null) }
  var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
  var rowStyleTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var entityLayoutDialogTitle by remember { mutableStateOf<String?>(null) }

  val toLibraryItem: (VodCatalogItem) -> VodLibraryItem =
    remember {
      { vod ->
        VodLibraryItem(
          id = vod.id,
          type = vod.type,
          name = vod.name,
          poster = vod.poster,
          background = vod.background,
          logo = vod.logo,
          year = vod.year,
          rating = vod.rating,
        )
      }
    }

  val onBookmarkVod: (VodCatalogItem) -> Unit =
    remember(onToggleLibrary, toLibraryItem) {
      { vod -> onToggleLibrary(toLibraryItem(vod)) }
    }

  val isFullBleedHero =
    (heroStyle == HomeHeroStyle.FULL_BLEED || heroStyle == HomeHeroStyle.CURVED_SHEET) &&
      heroItems.isNotEmpty()
  val pageBg = if (colors.isDark && isFullBleedHero) Color.Black else colors.canvas
  val hasPopupOpen =
    longPressedVod != null ||
      longPressedContinueWatching != null ||
      longPressedChannel != null ||
      rowStyleTarget != null ||
      entityLayoutDialogTitle != null

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(pageBg),
  ) {
    val elasticParallax = rememberElasticParallaxState(maxHeight)

    Box(modifier = Modifier.fillMaxSize().blurredBackdrop(hasPopupOpen)) {
    val heroBottomGap =
      when {
        heroStyle == HomeHeroStyle.CURVED_SHEET && heroItems.isNotEmpty() -> 10.dp
        else -> 24.dp
      }

    val orderedSectionIds =
      remember(uiState.preferences.homeSectionOrder, enabledHomeRows) {
        HomeFeedCatalogs.mergeSectionOrder(
          storedOrder = uiState.preferences.homeSectionOrder,
          catalogRows = enabledHomeRows,
        )
      }
    val enabledRowsById = remember(enabledHomeRows) { enabledHomeRows.associateBy { it.id } }
    val favoriteActors = uiState.preferences.favoriteActors
    val showFeedLoadingCard =
      vodState.isLoadingHome &&
        enabledHomeRows.isNotEmpty() &&
        vodState.trendingMovies.isEmpty() &&
        vodState.homeFeedCatalogs.isEmpty()

    LazyColumn(
      state = mainListState,
      // Keep allowTop = false because elasticParallax already owns top pull-down hero stretch.
      modifier =
        Modifier.fillMaxSize()
          .iosVerticalOverscroll(allowTop = false)
          .nestedScroll(elasticParallax.nestedScrollConnection),
      contentPadding =
        PaddingValues(
          top = 0.dp,
          bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
      // Hero Section (4 user-selectable multi-poster carousel modes from Settings, no filter pills)
      item(key = "home_hero_block", contentType = "home_hero") {
        Box(modifier = Modifier.fillMaxWidth().padding(bottom = heroBottomGap)) {
        when (heroStyle) {
          HomeHeroStyle.FULL_BLEED -> {
            if (heroItems.isNotEmpty()) {
              FullBleedCarouselHero(
                items = heroItems,
                heroScrollPxProvider = heroScrollPxProvider,
                overscrollFraction = elasticParallax.stretchFraction,
                savedKeys = savedKeys,
                imageLoader = imageLoader,
                onPlayClick = onOpenVodItem,
                onLongPressVod = { longPressedVod = it },
                onToggleSave = onBookmarkVod,
              )
            } else {
              HeroLoadingSkeleton(heroStyle = HomeHeroStyle.FULL_BLEED)
            }
          }

          HomeHeroStyle.CURVED_SHEET -> {
            if (heroItems.isNotEmpty()) {
              CurvedSheetCarouselHero(
                items = heroItems,
                heroScrollPxProvider = heroScrollPxProvider,
                overscrollFraction = elasticParallax.stretchFraction,
                savedKeys = savedKeys,
                imageLoader = imageLoader,
                sheetColor = pageBg,
                onPlayClick = onOpenVodItem,
                onLongPressVod = { longPressedVod = it },
                onToggleSave = onBookmarkVod,
              )
            } else {
              HeroLoadingSkeleton(heroStyle = HomeHeroStyle.CURVED_SHEET)
            }
          }

          HomeHeroStyle.INSET_CARD -> {
            Column(
              modifier = Modifier.statusBarsPadding().padding(top = 60.dp),
            ) {
              if (heroItems.isNotEmpty()) {
                InsetCarouselHero(
                  items = heroItems,
                  heroScrollPxProvider = heroScrollPxProvider,
                  overscrollFraction = elasticParallax.stretchFraction,
                  savedKeys = savedKeys,
                  imageLoader = imageLoader,
                  onPlayClick = onOpenVodItem,
                  onLongPressVod = { longPressedVod = it },
                  onToggleSave = onBookmarkVod,
                )
              } else {
                HeroLoadingSkeleton(heroStyle = HomeHeroStyle.INSET_CARD)
              }
            }
          }

          HomeHeroStyle.SPOTLIGHT_CAROUSEL -> {
            Column(
              modifier = Modifier.statusBarsPadding().padding(top = 60.dp),
            ) {
              if (heroItems.isNotEmpty()) {
                SpotlightCarouselHero(
                  items = heroItems,
                  heroScrollPxProvider = heroScrollPxProvider,
                  overscrollFraction = elasticParallax.stretchFraction,
                  savedKeys = savedKeys,
                  imageLoader = imageLoader,
                  onPlayClick = onOpenVodItem,
                  onLongPressVod = { longPressedVod = it },
                  onToggleSave = onBookmarkVod,
                )
              } else {
                HeroLoadingSkeleton(heroStyle = HomeHeroStyle.SPOTLIGHT_CAROUSEL)
              }
            }
          }
        }
        }
      }

      var loadingCardEmitted = false
      orderedSectionIds.forEach { sectionId ->
        when (sectionId) {
          HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> {
            if (
              uiState.preferences.showHomeContinueWatching &&
                HomeFeedCatalogs.SECTION_CONTINUE_WATCHING !in hiddenCatalogIds &&
                continueItems.isNotEmpty()
            ) {
              item(key = "home_continue_watching", contentType = "continue_watching_row") {
                val cwStyle = resolveHomeRowStyle(HomeFeedCatalogs.SECTION_CONTINUE_WATCHING)
                val cwCatalogItems =
                  remember(continueItems) {
                    continueItems.map { cw ->
                      VodCatalogItem(
                        id = cw.id,
                        type = cw.type,
                        name = cw.name,
                        poster = cw.poster,
                        background = cw.background,
                      )
                    }
                  }
                Column(
                  modifier = Modifier.padding(bottom = 24.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  HomeSectionHeader(
                    title = strings.continueWatching,
                    actionLabel = null,
                    onAction = null,
                    onLongPress = { rowStyleTarget = "home_continue_watching" to strings.continueWatching },
                  )
                  if (cwStyle == CatalogRowStyle.HORIZONTAL) {
                    val listState = rememberLazyListState()
                    val snap = rememberSnapFlingBehavior(lazyListState = listState)
                    LazyRow(
                      state = listState,
                      flingBehavior = snap,
                      modifier = Modifier.iosHorizontalOverscroll(),
                      contentPadding = PaddingValues(horizontal = 18.dp),
                      horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                      items(
                        items = continueItems,
                        key = { "cw_${it.type}_${it.id}" },
                        contentType = { "cw_card" },
                      ) { item ->
                        val cwKey = "cw_${item.type}_${item.id}"
                        ContinueWatchingCard(
                          item = item,
                          imageLoader = imageLoader,
                          width = CatalogSizeOption.landscapeWidthForFraction(catalogSizeFraction).dp,
                          cornerRadiusDp = cornerRadiusDp,
                          showTitles = showPosterTitles,
                          onClick = { onResumeContinueWatching(item) },
                          onLongClick = { longPressedContinueWatching = item },
                          modifier = Modifier.horizontalDepthScale(listState, cwKey),
                        )
                      }
                    }
                  } else {
                    HomeVodStyledRow(
                      rowKeyPrefix = "cw",
                      items = cwCatalogItems,
                      style = cwStyle,
                      watchStatuses = watchStatuses,
                      imageLoader = imageLoader,
                      catalogSize = catalogSize,
                      catalogSizeFraction = catalogSizeFraction,
                      cornerRadiusDp = cornerRadiusDp,
                      showTitles = showPosterTitles,
                      showCardType = showCardType,
                      showCardYear = showCardYear,
                      showCardRating = showCardRating,
                      hideCardMetadata = hideCardMetadata,
                      onClickItem = { item ->
                        val match = continueItems.firstOrNull { it.id == item.id && it.type == item.type }
                        if (match != null) onResumeContinueWatching(match) else onOpenVodItem(item)
                      },
                      onLongClickItem = { item ->
                        val match = continueItems.firstOrNull { it.id == item.id && it.type == item.type }
                        if (match != null) longPressedContinueWatching = match else longPressedVod = item
                      },
                    )
                  }
                }
              }
            }
          }

          HomeFeedCatalogs.SECTION_LIVE_NOW -> {
            if (
              uiState.preferences.showHomeLiveNow &&
                HomeFeedCatalogs.SECTION_LIVE_NOW !in hiddenCatalogIds &&
                liveNowChannels.isNotEmpty()
            ) {
              item(key = "home_live_now", contentType = "live_now_row") {
                Column(
                  modifier = Modifier.padding(bottom = 24.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  HomeSectionHeader(
                    title = strings.liveNow,
                    actionLabel = strings.allTv,
                    onAction = onOpenLiveTv,
                  )
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    items(
                      items = liveNowChannels,
                      key = { "live_${it.id}" },
                      contentType = { "live_card" },
                    ) { ch ->
                      HomeLiveNowCard(
                        channel = ch,
                        onClick = { onPlayChannel(ch) },
                        onLongClick = { longPressedChannel = ch },
                      )
                    }
                  }
                }
              }
            }
          }

          HomeFeedCatalogs.SECTION_ACTORS -> {
            if (
              uiState.preferences.showHomeActors &&
                HomeFeedCatalogs.SECTION_ACTORS !in hiddenCatalogIds &&
                favoriteActors.isNotEmpty()
            ) {
              item(key = "home_favorite_actors", contentType = "actors_row") {
                Column(
                  modifier = Modifier.padding(bottom = 24.dp).testTag("home_actors_row"),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  HomeSectionHeader(
                    title = "Actors",
                    actionLabel = null,
                    onAction = null,
                  )
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    items(
                      items = favoriteActors,
                      key = { "home_actor_${it.name.lowercase()}" },
                      contentType = { "actor_avatar" },
                    ) { member ->
                      CastAvatarCard(
                        member = member,
                        imageLoader = imageLoader,
                        onClick = { onOpenCastMember(member) },
                      )
                    }
                  }
                }
              }
            }
          }

          HomeFeedCatalogs.SECTION_PLATFORMS -> {
            if (
              uiState.preferences.showHomePlatforms &&
                HomeFeedCatalogs.SECTION_PLATFORMS !in hiddenCatalogIds &&
                favoritePlatforms.isNotEmpty()
            ) {
              item(key = "home_favorite_platforms", contentType = "entities_row") {
                HomeFavoriteEntitiesSection(
                  title = "Streaming Platforms",
                  entities = favoritePlatforms,
                  layoutOption = entityHomeLayout,
                  imageLoader = imageLoader,
                  onOpenEntity = onOpenEntity,
                  onLongPressHeader = { entityLayoutDialogTitle = "Streaming Platforms" },
                  testTag = "home_platforms_row",
                )
              }
            }
          }

          HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES -> {
            if (
              uiState.preferences.showHomeProductionHouses &&
                HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES !in hiddenCatalogIds &&
                favoriteCompanies.isNotEmpty()
            ) {
              item(key = "home_favorite_companies", contentType = "entities_row") {
                HomeFavoriteEntitiesSection(
                  title = "Production Houses",
                  entities = favoriteCompanies,
                  layoutOption = entityHomeLayout,
                  imageLoader = imageLoader,
                  onOpenEntity = onOpenEntity,
                  onLongPressHeader = { entityLayoutDialogTitle = "Production Houses" },
                  testTag = "home_production_houses_row",
                )
              }
            }
          }

          else -> {
            val rowPref = enabledRowsById[sectionId] ?: return@forEach
            if (showFeedLoadingCard) {
              if (!loadingCardEmitted) {
                loadingCardEmitted = true
                item(key = "home_feed_loading") {
                  Box(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    CircularProgressIndicator(color = colors.accentBlue, modifier = Modifier.size(28.dp))
                  }
                }
              }
            } else {
              val rowItems = dedupedHomeCatalogs[rowPref.id].orEmpty()
              val isRowLoading = rowPref.id in vodState.loadingHomeRowIds
              val rowKey = "home_${rowPref.id}"
              val resolvedStyle = resolveHomeRowStyle(rowKey)

              if (rowItems.isNotEmpty() || isRowLoading) {
                item(key = "home_feed_${rowPref.id}", contentType = resolvedStyle.name) {
                  Column(
                    modifier = Modifier.padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    val localizedRowTitle = strings.localizedCatalogTitle(rowPref.id, rowPref.title)
                    HomeSectionHeader(
                      title = localizedRowTitle,
                      actionLabel = null,
                      onAction = null,
                      onLongPress = { rowStyleTarget = rowKey to localizedRowTitle },
                    )
                    if (rowItems.isNotEmpty()) {
                      HomeVodStyledRow(
                        rowKeyPrefix = rowPref.id,
                        items = rowItems,
                        style = resolvedStyle,
                        watchStatuses = watchStatuses,
                        imageLoader = imageLoader,
                        catalogSize = catalogSize,
                        catalogSizeFraction = catalogSizeFraction,
                        cornerRadiusDp = cornerRadiusDp,
                        showTitles = showPosterTitles,
                        showCardType = showCardType,
                        showCardYear = showCardYear,
                        showCardRating = showCardRating,
                        hideCardMetadata = hideCardMetadata,
                        onClickItem = onOpenVodItem,
                        onLongClickItem = { longPressedVod = it },
                      )
                    } else {
                      Box(
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        CircularProgressIndicator(
                          color = colors.accentBlue.copy(alpha = 0.72f),
                          strokeWidth = 2.dp,
                          modifier = Modifier.size(22.dp),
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

      // User-selected CloudStream catalog rows (only rows explicitly checked inside Browse Catalog)
      if (vodState.cloudStreamHomeRows.isNotEmpty()) {
        items(
          items = vodState.cloudStreamHomeRows.filter { "cs_home_${it.key}" !in hiddenCatalogIds },
          key = { "cs_home_${it.key}" },
          contentType = { "cs_catalog_row" },
        ) { csRow ->
          if (csRow.items.isNotEmpty()) {
            val rowKey = "cs_home_${csRow.key}"
            val resolvedStyle = resolveHomeRowStyle(rowKey)
            Column(
              modifier = Modifier.padding(bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HomeSectionHeader(
                title = "${csRow.extensionName} · ${csRow.sectionTitle}",
                actionLabel = null,
                onAction = null,
                onLongPress = { rowStyleTarget = rowKey to "${csRow.extensionName} · ${csRow.sectionTitle}" },
              )
              HomeVodStyledRow(
                rowKeyPrefix = rowKey,
                items = csRow.items,
                style = resolvedStyle,
                watchStatuses = watchStatuses,
                imageLoader = imageLoader,
                catalogSize = catalogSize,
                catalogSizeFraction = catalogSizeFraction,
                cornerRadiusDp = cornerRadiusDp,
                showTitles = showPosterTitles,
                showCardType = showCardType,
                showCardYear = showCardYear,
                showCardRating = showCardRating,
                hideCardMetadata = hideCardMetadata,
                onClickItem = onOpenVodItem,
                onLongClickItem = { longPressedVod = it },
              )
            }
          }
        }
      }
    }

    // Uniform Smart-Scroll Brand Header overlaid cleanly at the top
    VistaFloatingSmartHeader(
      visibility = headerVisibility,
      onOpenSearch = onOpenSearch,
      onOpenSettings = onOpenSettings,
      overHeroArtwork = isFullBleedHero,
      modifier = Modifier.align(Alignment.TopCenter),
    )
    }

    longPressedVod?.let { vod ->
      VodWatchStatusDialog(
        title = vod.name,
        subtitle = listOfNotNull(vod.year, vod.type.replaceFirstChar { it.uppercase() }).joinToString(" · "),
        posterUrl = vod.poster ?: vod.background,
        yearLabel = vod.year,
        imageLoader = imageLoader,
        isInLibrary = "${vod.type}_${vod.id}" in savedKeys,
        currentStatus = watchStatuses[vodContentKey(vod.type, vod.id)],
        onEnsureInLibrary = { onEnsureInLibrary(toLibraryItem(vod)) },
        onToggleLibrary = { onBookmarkVod(vod) },
        onSelectStatus = { status ->
          onSetWatchStatus(vod.type, vod.id, vod.name, status)
        },
        onOpenDetails = { onOpenVodItem(vod) },
        onDismiss = { longPressedVod = null },
      )
    }

    longPressedContinueWatching?.let { cw ->
      ContinueWatchingContextDialog(
        item = cw,
        imageLoader = imageLoader,
        onGoToDetails = {
          onOpenVodItem(
            VodCatalogItem(
              id = cw.id,
              type = cw.type,
              name = cw.name,
              poster = cw.poster,
              background = cw.background,
            )
          )
        },
        onPlayManually = { onPlayManuallyContinueWatching(cw) },
        onStartFromBeginning = { onRestartContinueWatching(cw) },
        onRemove = { onRemoveContinueWatching(cw.id, cw.type) },
        onDismiss = { longPressedContinueWatching = null },
      )
    }

    rowStyleTarget?.let { (rowKey, rowTitle) ->
      val currentStyle = resolveHomeRowStyle(rowKey)
      val canonicalId = HomeFeedCatalogs.canonicalRowId(rowKey)
      val isRowHidden = canonicalId in hiddenCatalogIds
      CatalogRowStyleDialog(
        rowTitle = rowTitle,
        currentStyle = currentStyle,
        isRowHidden = isRowHidden,
        onToggleRowHidden = { onToggleHomeRowHidden(rowKey, !isRowHidden) },
        onSelectStyle = { style -> onSetCatalogRowStyle(rowKey, style) },
        onDismiss = { rowStyleTarget = null },
      )
    }

    entityLayoutDialogTitle?.let { dialogTitle ->
      EntityHomeLayoutDialog(
        rowTitle = dialogTitle,
        currentLayout = entityHomeLayout,
        onSelectLayout = onSetEntityHomeLayout,
        onDismiss = { entityLayoutDialogTitle = null },
      )
    }

    longPressedChannel?.let { ch ->
      ChannelQuickActionDialog(
        channel = ch,
        onPlayChannel = { onPlayChannel(ch) },
        onToggleFavorite = { onToggleFavoriteChannel(ch) },
        onHideChannel = { onHideChannel(ch) },
        onDismiss = { longPressedChannel = null },
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberEndlessAutoScrollPagerState(itemCount: Int): androidx.compose.foundation.pager.PagerState {
  val safeCount = itemCount.coerceAtLeast(1)
  val totalVirtualPages = if (safeCount <= 1) safeCount else safeCount * 200
  val initialPage = if (safeCount <= 1) 0 else safeCount * 100
  val pagerState =
    rememberPagerState(
      initialPage = initialPage,
      pageCount = { totalVirtualPages },
    )
  val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

  LaunchedEffect(safeCount, isDragged) {
    if (safeCount <= 1 || isDragged) return@LaunchedEffect
    while (true) {
      delay(5000L)
      if (!pagerState.isScrollInProgress) {
        runCatching {
          pagerState.animateScrollToPage(
            page = pagerState.currentPage + 1,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
          )
        }
      }
    }
  }
  return pagerState
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullBleedCarouselHero(
  items: List<VodCatalogItem>,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  savedKeys: Set<String>,
  imageLoader: coil.ImageLoader,
  onPlayClick: (VodCatalogItem) -> Unit,
  onLongPressVod: (VodCatalogItem) -> Unit,
  onToggleSave: (VodCatalogItem) -> Unit,
) {
  val carouselItems = remember(items) { items.take(5) }
  val pagerState = rememberEndlessAutoScrollPagerState(carouselItems.size)
  val activeDot = if (carouselItems.isEmpty()) 0 else pagerState.currentPage % carouselItems.size

  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_hero_full_bleed"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      modifier = Modifier.fillMaxWidth(),
    ) { page ->
      val item = carouselItems[page % carouselItems.size]
      FullBleedHeroBanner(
        item = item,
        heroScrollPxProvider = heroScrollPxProvider,
        overscrollFraction = overscrollFraction,
        pageOffsetProvider = {
          kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, 1f)
        },
        isSaved = "${item.type}_${item.id}" in savedKeys,
        imageLoader = imageLoader,
        onPlayClick = { onPlayClick(item) },
        onLongClick = { onLongPressVod(item) },
        onToggleSave = { onToggleSave(item) },
      )
    }
    HeroCarouselDots(
      count = carouselItems.size,
      currentPage = activeDot,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InsetCarouselHero(
  items: List<VodCatalogItem>,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  savedKeys: Set<String>,
  imageLoader: coil.ImageLoader,
  onPlayClick: (VodCatalogItem) -> Unit,
  onLongPressVod: (VodCatalogItem) -> Unit,
  onToggleSave: (VodCatalogItem) -> Unit,
) {
  val carouselItems = remember(items) { items.take(5) }
  val pagerState = rememberEndlessAutoScrollPagerState(carouselItems.size)
  val activeDot = if (carouselItems.isEmpty()) 0 else pagerState.currentPage % carouselItems.size

  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_hero_inset_card"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      pageSpacing = 12.dp,
      modifier = Modifier.fillMaxWidth(),
    ) { page ->
      val item = carouselItems[page % carouselItems.size]
      InsetHeroCard(
        item = item,
        heroScrollPxProvider = heroScrollPxProvider,
        overscrollFraction = overscrollFraction,
        isSaved = "${item.type}_${item.id}" in savedKeys,
        imageLoader = imageLoader,
        showSynopsis = false,
        circularActionsOnly = false,
        onPlayClick = { onPlayClick(item) },
        onLongClick = { onLongPressVod(item) },
        onToggleSave = { onToggleSave(item) },
        modifier =
          Modifier.graphicsLayer {
            val pageOffset =
              kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, 1f)
            val s = 1f - pageOffset * 0.06f
            scaleX = s
            scaleY = s
            alpha = 1f - pageOffset * 0.24f
          },
      )
    }
    HeroCarouselDots(
      count = carouselItems.size,
      currentPage = activeDot,
    )
  }
}

@Composable
private fun HeroCarouselDots(
  count: Int,
  currentPage: Int,
  modifier: Modifier = Modifier,
) {
  if (count <= 1) return
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
    modifier = modifier.testTag("home_hero_carousel_dots"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      repeat(count) { index ->
        val selected = currentPage == index
        val dotWidth by
          animateDpAsState(
            targetValue = if (selected) 20.dp else 6.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "heroCarouselDotWidth",
          )
        Box(
          modifier =
            Modifier.width(dotWidth)
              .height(6.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(
                if (selected) {
                  if (colors.isDark) Color.White else colors.accentBlue
                } else {
                  if (colors.isDark) Color.White.copy(alpha = 0.35f)
                  else Color.Black.copy(alpha = 0.22f)
                }
              )
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullBleedHeroBanner(
  item: VodCatalogItem,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  pageOffsetProvider: () -> Float,
  isSaved: Boolean,
  imageLoader: coil.ImageLoader,
  bottomContentPadding: androidx.compose.ui.unit.Dp = 14.dp,
  suppressBottomBlackout: Boolean = false,
  onPlayClick: () -> Unit,
  onLongClick: () -> Unit,
  onToggleSave: () -> Unit,
) {
  val colors = NovaTheme.colors
  val imageUrl = item.background ?: item.poster
  val scrimDark = Color(0xFF0A0A0C)
  val heroTextShadow = remember { Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 2f), blurRadius = 8f) }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(475.dp)
        .clipToBounds()
        .graphicsLayer {
          val pagerScale = 1f - pageOffsetProvider() * 0.05f
          scaleX = pagerScale
          scaleY = pagerScale
        }
        .combinedClickable(onClick = onPlayClick, onLongClick = onLongClick)
        .testTag("home_hero_full_bleed"),
  ) {
    if (!imageUrl.isNullOrBlank()) {
      val heroRequest = rememberSizedImageRequest(url = imageUrl, widthPx = 1080, heightPx = 1440)
      AsyncImage(
        model = heroRequest,
        imageLoader = imageLoader,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer {
              val heroScrollPx = heroScrollPxProvider()
              translationY = heroScrollPx * 0.28f
              val pullScale = 1f + (overscrollFraction * 0.10f)
              val scrollScale = 1f + (heroScrollPx / 1400f).coerceIn(0f, 0.08f)
              val scale = maxOf(pullScale, scrollScale)
              scaleX = scale
              scaleY = scale
            },
      )
    }

    // Keep dark gradient scrim over text, while keeping the bottom edge open when suppressBottomBlackout is true
    // so CurvedSheetCarouselHero artwork visibly frames the 36dp curved sheet shoulders in Dark Theme
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            if (suppressBottomBlackout) {
              Brush.verticalGradient(
                0.0f to scrimDark.copy(alpha = 0.42f),
                0.34f to Color.Transparent,
                0.56f to scrimDark.copy(alpha = 0.48f),
                0.78f to scrimDark.copy(alpha = 0.34f),
                0.92f to scrimDark.copy(alpha = 0.14f),
                1.0f to Color.Transparent,
              )
            } else {
              Brush.verticalGradient(
                0.0f to scrimDark.copy(alpha = 0.44f),
                0.36f to Color.Transparent,
                0.62f to scrimDark.copy(alpha = 0.55f),
                0.86f to scrimDark.copy(alpha = 0.88f),
                1.0f to scrimDark.copy(alpha = 0.94f),
              )
            }
          )
    )

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomStart)
          .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = bottomContentPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = Color.Black.copy(alpha = 0.42f),
          border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
        ) {
          Text(
            text = "VISTA TV PICK",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp,
            ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        if (!item.rating.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFFFFD60A),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Bold.Star,
                contentDescription = null,
                tint = Color(0xFF0A0A0C),
                modifier = Modifier.size(11.dp),
              )
              Text(
                text = "IMDb ${item.rating}",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.ExtraBold,
                ),
                color = Color(0xFF0A0A0C),
              )
            }
          }
        }
        val metaText =
          listOfNotNull(
            item.type.replaceFirstChar { it.uppercase() },
            item.year,
          ).joinToString(" · ")
        if (metaText.isNotBlank()) {
          Text(
            text = metaText,
            style = MaterialTheme.typography.labelMedium.copy(shadow = heroTextShadow),
            color = Color.White.copy(alpha = 0.88f),
          )
        }
      }

      VodTitleLogoOrText(
        title = item.name,
        logoUrl = item.logo,
        imageLoader = imageLoader,
        textStyle =
          MaterialTheme.typography.displaySmall.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 34.sp,
            shadow = heroTextShadow,
          ),
        textColor = Color.White,
        maxLines = 2,
        maxLogoWidth = 240.dp,
        logoHeight = 74.dp,
        ensureLogoContrast = false,
      )

      if (!item.description.isNullOrBlank()) {
        Text(
          text = item.description,
          style = MaterialTheme.typography.bodyMedium.copy(shadow = heroTextShadow),
          color = Color.White.copy(alpha = 0.82f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      HeroActionButtonsRow(
        isSaved = isSaved,
        onPlayClick = onPlayClick,
        onToggleSave = onToggleSave,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InsetHeroCard(
  item: VodCatalogItem,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  isSaved: Boolean,
  imageLoader: coil.ImageLoader,
  showSynopsis: Boolean = false,
  circularActionsOnly: Boolean = false,
  onPlayClick: () -> Unit,
  onLongClick: () -> Unit,
  onToggleSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val imageUrl = item.background ?: item.poster
  val scrimDark = Color(0xFF0A0A0C)
  val heroTextShadow = remember { Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 2f), blurRadius = 8f) }

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = scrimDark,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    shadowElevation = 10.dp,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .height(410.dp + (overscrollFraction * 24f).dp)
        .clip(RoundedCornerShape(24.dp))
        .combinedClickable(onClick = onPlayClick, onLongClick = onLongClick)
        .testTag("home_hero_inset_card"),
  ) {
    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
      if (!imageUrl.isNullOrBlank()) {
        val heroRequest = rememberSizedImageRequest(url = imageUrl, widthPx = 1080, heightPx = 1440)
        AsyncImage(
          model = heroRequest,
          imageLoader = imageLoader,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.fillMaxSize()
              .graphicsLayer {
                val heroScrollPx = heroScrollPxProvider()
                translationY = heroScrollPx * 0.34f
                val scale = maxOf(1f + overscrollFraction * 0.12f, 1f + (heroScrollPx / 1200f).coerceIn(0f, 0.08f))
                scaleX = scale
                scaleY = scale
              },
        )
      }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0.0f to scrimDark.copy(alpha = 0.12f),
                0.42f to Color.Transparent,
                0.68f to scrimDark.copy(alpha = 0.55f),
                0.90f to scrimDark.copy(alpha = 0.90f),
                1.0f to scrimDark.copy(alpha = 0.96f),
              )
            )
      )

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomStart)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.White,
          ) {
            com.example.ui.components.VistaTvWordmarkLogo(
              baseColor = Color(0xFF0A0A0C),
              height = 14.dp,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          if (!item.rating.isNullOrBlank()) {
            Text(
              text = "★ ${item.rating}",
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                shadow = heroTextShadow,
              ),
              color = Color(0xFFFFD60A),
            )
          }
          if (!item.year.isNullOrBlank()) {
            Text(
              text = "· ${item.year}",
              style = MaterialTheme.typography.labelMedium.copy(shadow = heroTextShadow),
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }

        VodTitleLogoOrText(
          title = item.name,
          logoUrl = item.logo,
          imageLoader = imageLoader,
          textStyle =
            MaterialTheme.typography.headlineMedium.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.ExtraBold,
              shadow = heroTextShadow,
            ),
          textColor = Color.White,
          maxLines = 2,
          maxLogoWidth = 210.dp,
          logoHeight = 62.dp,
          ensureLogoContrast = false,
        )

        if (showSynopsis && !item.description.isNullOrBlank()) {
          Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall.copy(shadow = heroTextShadow),
            color = Color.White.copy(alpha = 0.82f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (circularActionsOnly) {
          HeroCircularActionButtonsRow(
            isSaved = isSaved,
            onPlayClick = onPlayClick,
            onToggleSave = onToggleSave,
          )
        } else {
          HeroActionButtonsRow(
            isSaved = isSaved,
            onPlayClick = onPlayClick,
            onToggleSave = onToggleSave,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotlightCarouselHero(
  items: List<VodCatalogItem>,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  savedKeys: Set<String>,
  imageLoader: coil.ImageLoader,
  onPlayClick: (VodCatalogItem) -> Unit,
  onLongPressVod: (VodCatalogItem) -> Unit,
  onToggleSave: (VodCatalogItem) -> Unit,
) {
  val carouselItems = remember(items) { items.take(5) }
  val pagerState = rememberEndlessAutoScrollPagerState(carouselItems.size)
  val activeDot = if (carouselItems.isEmpty()) 0 else pagerState.currentPage % carouselItems.size

  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_hero_spotlight_carousel"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      contentPadding = PaddingValues(horizontal = 26.dp),
      pageSpacing = 12.dp,
      modifier = Modifier.fillMaxWidth(),
    ) { page ->
      val item = carouselItems[page % carouselItems.size]
      val isSaved = "${item.type}_${item.id}" in savedKeys
      InsetHeroCard(
        item = item,
        heroScrollPxProvider = heroScrollPxProvider,
        overscrollFraction = overscrollFraction,
        isSaved = isSaved,
        imageLoader = imageLoader,
        showSynopsis = true,
        circularActionsOnly = true,
        onPlayClick = { onPlayClick(item) },
        onLongClick = { onLongPressVod(item) },
        onToggleSave = { onToggleSave(item) },
        modifier =
          Modifier.padding(horizontal = 0.dp)
            .graphicsLayer {
              val pageOffset =
                kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                  .coerceIn(0f, 1f)
              val s = 1f - pageOffset * 0.08f
              scaleX = s
              scaleY = s
              alpha = 1f - pageOffset * 0.25f
            },
      )
    }

    HeroCarouselDots(
      count = carouselItems.size,
      currentPage = activeDot,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurvedSheetCarouselHero(
  items: List<VodCatalogItem>,
  heroScrollPxProvider: () -> Float,
  overscrollFraction: Float,
  savedKeys: Set<String>,
  imageLoader: coil.ImageLoader,
  sheetColor: Color,
  onPlayClick: (VodCatalogItem) -> Unit,
  onLongPressVod: (VodCatalogItem) -> Unit,
  onToggleSave: (VodCatalogItem) -> Unit,
) {
  val colors = NovaTheme.colors
  val carouselItems = remember(items) { items.take(5) }
  val pagerState = rememberEndlessAutoScrollPagerState(carouselItems.size)
  val activeDot = if (carouselItems.isEmpty()) 0 else pagerState.currentPage % carouselItems.size

  Box(modifier = Modifier.fillMaxWidth().testTag("home_hero_curved_sheet")) {
    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
    ) { page ->
      val item = carouselItems[page % carouselItems.size]
      FullBleedHeroBanner(
        item = item,
        heroScrollPxProvider = heroScrollPxProvider,
        overscrollFraction = overscrollFraction,
        pageOffsetProvider = {
          kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, 1f)
        },
        isSaved = "${item.type}_${item.id}" in savedKeys,
        imageLoader = imageLoader,
        bottomContentPadding = 66.dp,
        suppressBottomBlackout = true,
        onPlayClick = { onPlayClick(item) },
        onLongClick = { onLongPressVod(item) },
        onToggleSave = { onToggleSave(item) },
      )
    }
    // Straight horizontal top-edge sheet with crisp 36dp rounded top corners overlapping hero artwork; clean seamless edge in Light Theme
    Surface(
      shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
      color = sheetColor,
      shadowElevation = if (colors.isDark) 18.dp else 0.dp,
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomCenter)
          .drawWithContent {
            drawContent()
            if (colors.isDark) {
              val radiusPx = 36.dp.toPx().coerceAtMost(size.width / 2f)
              val strokePx = 1.dp.toPx()
              val inset = strokePx / 2f
              val path =
                Path().apply {
                  moveTo(inset, radiusPx)
                  arcTo(
                    rect = Rect(inset, inset, radiusPx * 2f - inset, radiusPx * 2f - inset),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                  )
                  lineTo(size.width - radiusPx, inset)
                  arcTo(
                    rect =
                      Rect(
                        size.width - radiusPx * 2f + inset,
                        inset,
                        size.width - inset,
                        radiusPx * 2f - inset,
                      ),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                  )
                }
              drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.16f),
                style = Stroke(width = strokePx),
              )
            }
          },
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        HeroCarouselDots(
          count = carouselItems.size,
          currentPage = activeDot,
        )
      }
    }
  }
}

@Composable
private fun HeroActionButtonsRow(
  isSaved: Boolean,
  onPlayClick: () -> Unit,
  onToggleSave: () -> Unit,
  onDarkBackdrop: Boolean = true,
) {
  val strings = LocalVistaStrings.current
  val playBg = if (onDarkBackdrop) Color.White else Color(0xFF0A0A0C)
  val playFg = if (onDarkBackdrop) Color(0xFF0A0A0C) else Color.White
  val secondaryBg =
    if (onDarkBackdrop) Color.Black.copy(alpha = 0.40f)
    else Color.Black.copy(alpha = 0.06f)
  val secondaryBorder =
    if (onDarkBackdrop) Color.White.copy(alpha = 0.20f)
    else Color.Black.copy(alpha = 0.14f)
  val secondaryFg = if (onDarkBackdrop) Color.White else Color(0xFF0A0A0C)

  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = playBg,
      modifier =
        Modifier.weight(1f)
          .height(48.dp)
          .clip(RoundedCornerShape(999.dp))
          .clickable(onClick = onPlayClick)
          .testTag("home_hero_play_button"),
    ) {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = SolarIcons.Bold.Play,
          contentDescription = null,
          tint = playFg,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = strings.playNow,
          style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          ),
          color = playFg,
        )
      }
    }

    Surface(
      shape = CircleShape,
      color = secondaryBg,
      border = BorderStroke(1.dp, secondaryBorder),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onToggleSave)
          .testTag("home_hero_save_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (isSaved) SolarIcons.Linear.Check else SolarIcons.Linear.Add,
          contentDescription = if (isSaved) "Saved to Library" else "Add to Library",
          tint = secondaryFg,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Surface(
      shape = CircleShape,
      color = secondaryBg,
      border = BorderStroke(1.dp, secondaryBorder),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onPlayClick)
          .testTag("home_hero_details_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = SolarIcons.Linear.InfoCircle,
          contentDescription = "View details",
          tint = secondaryFg,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun HeroCircularActionButtonsRow(
  isSaved: Boolean,
  onPlayClick: () -> Unit,
  onToggleSave: () -> Unit,
) {
  val playBg = Color.White
  val playFg = Color(0xFF0A0A0C)
  val secondaryBg = Color.Black.copy(alpha = 0.42f)
  val secondaryBorder = Color.White.copy(alpha = 0.24f)
  val secondaryFg = Color.White

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(top = 6.dp)
        .testTag("home_hero_spotlight_circular_actions"),
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      shape = CircleShape,
      color = secondaryBg,
      border = BorderStroke(1.dp, secondaryBorder),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onToggleSave)
          .testTag("home_hero_spotlight_save_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (isSaved) SolarIcons.Linear.Check else SolarIcons.Linear.Add,
          contentDescription = if (isSaved) "Saved to Library" else "Add to Library",
          tint = secondaryFg,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Surface(
      shape = CircleShape,
      color = playBg,
      shadowElevation = 6.dp,
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onPlayClick)
          .testTag("home_hero_spotlight_play_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = SolarIcons.Bold.Play,
          contentDescription = "Play",
          tint = playFg,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Surface(
      shape = CircleShape,
      color = secondaryBg,
      border = BorderStroke(1.dp, secondaryBorder),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onPlayClick)
          .testTag("home_hero_spotlight_info_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = SolarIcons.Linear.InfoCircle,
          contentDescription = "View details",
          tint = secondaryFg,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

/**
 * Top 10 / Ranking Card (Style 1): compact (~58% height) solid bold numeral with a smooth vertical
 * theme-adaptive gradient fill tucked cleanly BEHIND the left edge of a slightly scaled (~6% smaller)
 * Vertical (3:4) or Horizontal (16:9) poster. Rank 10 receives double left gutter as a single unit.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TopTenRankingCard(
  rank: Int,
  item: VodCatalogItem,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
  isHorizontal: Boolean = false,
  posterWidthDp: Int = if (isHorizontal) 244 else 142,
  cornerRadiusDp: Float = 14f,
  watchStatus: WatchStatus? = null,
  showTitles: Boolean = true,
) {
  val colors = NovaTheme.colors
  val activeRankingSkin = LocalActiveRankingSkin.current
  val rankingAnimProgress = rememberRankingSkinAnimProgress(activeRankingSkin)
  val posterAspect = if (isHorizontal) 16f / 9f else 3f / 4f
  val scaledPosterWidthDp = posterWidthDp.toFloat()
  val posterHeightDp = scaledPosterWidthDp / posterAspect
  val numeralHeightRatio = if (isHorizontal) 0.80f else 0.68f
  val boldStrokeDp = 3.0f
  val rankText = rank.toString()

  // Theme-adaptive 3-stop vertical gradient: top ~76% keeps clear accent, only bottom ~24% fades down
  val gradientTopColor =
    remember(colors.accentBlue, colors.isDark) {
      val a = colors.accentBlue
      if (colors.isDark) {
        Color(
          red = (a.red * 0.82f + 0.18f).coerceIn(0f, 1f),
          green = (a.green * 0.82f + 0.18f).coerceIn(0f, 1f),
          blue = (a.blue * 0.82f + 0.18f).coerceIn(0f, 1f),
          alpha = 1f,
        )
      } else {
        a.copy(alpha = 1f)
      }
    }
  val gradientMidColor =
    remember(colors.accentBlue, colors.isDark) {
      val a = colors.accentBlue
      if (colors.isDark) {
        Color(
          red = (a.red * 0.76f + 0.08f).coerceIn(0f, 1f),
          green = (a.green * 0.76f + 0.08f).coerceIn(0f, 1f),
          blue = (a.blue * 0.76f + 0.08f).coerceIn(0f, 1f),
          alpha = 1f,
        )
      } else {
        a.copy(alpha = 0.92f)
      }
    }
  val gradientBottomColor =
    remember(colors.accentBlue, colors.canvas) {
      val a = colors.accentBlue
      val base = colors.canvas
      Color(
        red = (a.red * 0.22f + base.red * 0.78f).coerceIn(0f, 1f),
        green = (a.green * 0.22f + base.green * 0.78f).coerceIn(0f, 1f),
        blue = (a.blue * 0.22f + base.blue * 0.78f).coerceIn(0f, 1f),
        alpha = 1f,
      )
    }

  val numeralTypeface = remember {
    android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
  }
  val refPaint = remember(rankText, numeralTypeface) {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      typeface = numeralTypeface
      textSize = 220f
      fontFeatureSettings = "tnum"
      letterSpacing = if (rankText.length >= 2) -0.06f else -0.02f
    }
  }
  val basePath = remember(rankText, refPaint) {
    android.graphics.Path().also { path ->
      refPaint.getTextPath(rankText, 0, rankText.length, 0f, 0f, path)
    }
  }
  val baseBounds = remember(basePath) {
    android.graphics.RectF().also { rect ->
      basePath.computeBounds(rect, true)
    }
  }
  // Keep Ranking (Horizontal) untouched; for Ranking (Vertical), reserve each digit's natural
  // unstretched width at ~68% poster height so digits never stretch taller than their natural ratio.
  val numeralSlotDp =
    if (isHorizontal) {
      when {
        rank >= 10 -> 112f
        rank == 1 -> 52f
        else -> 58f
      }
    } else {
      val targetHeightDp = posterHeightDp * numeralHeightRatio
      val innerHeightDp = (targetHeightDp - boldStrokeDp).coerceAtLeast(16f)
      val aspectWH =
        if (baseBounds.height() > 0f && baseBounds.width() > 0f) {
          baseBounds.width() / baseBounds.height()
        } else {
          0.62f
        }
      val naturalVisualWidthDp = (innerHeightDp * aspectWH) + boldStrokeDp
      val minSlotDp = when {
        rank >= 10 -> 112f
        rank == 1 -> 52f
        else -> 58f
      }
      (naturalVisualWidthDp + (if (rank == 1) 3.5f else 1.5f)).coerceAtLeast(minSlotDp)
    }
  val overlapDp = if (rank == 1) 0f else 6f
  val totalWidthDp = numeralSlotDp + scaledPosterWidthDp - overlapDp
  val drawPath = remember { android.graphics.Path() }
  val transformMatrix = remember { android.graphics.Matrix() }
  val fillPaint = remember {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      style = android.graphics.Paint.Style.FILL_AND_STROKE
      strokeJoin = android.graphics.Paint.Join.ROUND
      strokeCap = android.graphics.Paint.Cap.ROUND
    }
  }
  val layerPaint = remember(colors.isDark) {
    android.graphics.Paint().apply {
      alpha = if (colors.isDark) 210 else 220
    }
  }

  Column(
    modifier =
      modifier
        .width(totalWidthDp.dp)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("top_ten_card_${if (isHorizontal) "horizontal" else "vertical"}_$rank"),
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    // Side-by-side layout: fixed left numeral box (52dp for 1, 58dp for 2-9, 112dp for 10)
    Box(
      modifier = Modifier.width(totalWidthDp.dp).height(posterHeightDp.dp),
    ) {
      // Chunkier, slightly larger solid gradient numeral strictly inside its reserved left box (zIndex 0f)
      Canvas(
        modifier =
          Modifier.width(numeralSlotDp.dp)
            .height(posterHeightDp.dp)
            .align(Alignment.BottomStart)
            .zIndex(0f),
      ) {
        if (baseBounds.width() > 0f && baseBounds.height() > 0f) {
          val boldStrokePx = boldStrokeDp.dp.toPx()
          val halfStrokePx = boldStrokePx / 2f
          val targetHeightPx = size.height * numeralHeightRatio
          val innerHeightPx = (targetHeightPx - boldStrokePx).coerceAtLeast(16f)
          val rightPadPx = if (rank == 1) 2.5.dp.toPx() else 0.5.dp.toPx()
          val maxWidthPx = (size.width - boldStrokePx - rightPadPx - 1.dp.toPx()).coerceAtLeast(24f)
          val scaleByHeight = innerHeightPx / baseBounds.height()
          val scaleByWidth = maxWidthPx / baseBounds.width()
          val finalScaleY: Float
          val finalScaleX: Float
          if (isHorizontal) {
            finalScaleY = scaleByHeight
            finalScaleX = scaleByWidth.coerceAtMost(scaleByHeight)
          } else {
            // Strictly proportional scaling (scaleX == scaleY) for Ranking (Vertical) — zero stretching
            val uniformScale = minOf(scaleByHeight, scaleByWidth)
            finalScaleY = uniformScale
            finalScaleX = uniformScale
          }

          val rightAnchorPx = size.width - halfStrokePx - rightPadPx
          val bottomAnchorPx = size.height - halfStrokePx

          transformMatrix.reset()
          transformMatrix.setScale(finalScaleX, finalScaleY)
          transformMatrix.postTranslate(
            rightAnchorPx - baseBounds.right * finalScaleX,
            bottomAnchorPx - baseBounds.bottom * finalScaleY,
          )
          drawPath.set(basePath)
          drawPath.transform(transformMatrix)

          val numeralTopPx = (bottomAnchorPx - halfStrokePx) - (baseBounds.height() * finalScaleY)
          val numeralBottomPx = size.height
          drawStyledRankingNumeral(
            drawPath = drawPath,
            numeralTopPx = numeralTopPx,
            numeralBottomPx = numeralBottomPx,
            boldStrokePx = boldStrokePx,
            accentColor = colors.accentBlue,
            canvasColor = colors.canvas,
            isDark = colors.isDark,
            skin = activeRankingSkin,
            animProgress = rankingAnimProgress,
            layerPaint = layerPaint,
            fillPaint = fillPaint,
          )
        }
      }

      // Opaque poster strictly IN FRONT of the rank numeral (zIndex 2f) with small 10dp overlap
      Surface(
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = colors.surfaceCard,
        shadowElevation = 8.dp,
        border = BorderStroke(0.75.dp, colors.hairline),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .width(scaledPosterWidthDp.dp)
            .height(posterHeightDp.dp)
            .zIndex(2f),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          val imageUrl =
            if (isHorizontal) (item.background ?: item.poster) else (item.poster ?: item.background)
          if (!imageUrl.isNullOrBlank()) {
            val req =
              rememberSizedImageRequest(
                url = imageUrl,
                widthPx = if (isHorizontal) 640 else 360,
                heightPx = if (isHorizontal) 360 else 540,
              )
            AsyncImage(
              model = req,
              imageLoader = imageLoader,
              contentDescription = item.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Box(
              modifier = Modifier.fillMaxSize().padding(10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (isHorizontal) {
            LandscapeBottomLeftLogoOverlay(
              logoUrl = item.logo,
              title = item.name,
              imageLoader = imageLoader,
            )
          }
          if (watchStatus != null) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.Black.copy(alpha = 0.72f),
              border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
              modifier = Modifier.align(Alignment.TopEnd).padding(if (isHorizontal) 8.dp else 6.dp),
            ) {
              Text(
                text = watchStatus.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1,
              )
            }
          }
        }
      }
    }

    if (showTitles) {
      // Title aligned directly with the left edge of the poster image
      Text(
        text = item.name,
        style = MaterialTheme.typography.bodyMedium.copy(
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
        ),
        color = colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = (numeralSlotDp - overlapDp).dp + 2.dp, end = 2.dp),
      )
    }
  }
}

/**
 * Top 10 / Front Rank Card (Style 2) supporting both Vertical (3:4) and Horizontal (16:9) posters
 * with equal-thickness outlined rank numerals rendered IN FRONT OF (zIndex above) the poster's
 * bottom-left edge. Rank 10 receives double left gutter so digits stay uncrowded and uniform.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FrontOverlapRankingCard(
  rank: Int,
  item: VodCatalogItem,
  imageLoader: coil.ImageLoader,
  isHorizontal: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
  posterWidthDp: Int = if (isHorizontal) 244 else 142,
  cornerRadiusDp: Float = 14f,
  watchStatus: WatchStatus? = null,
  showTitles: Boolean = true,
) {
  val colors = NovaTheme.colors
  val density = LocalDensity.current

  val posterAspect = if (isHorizontal) 16f / 9f else 3f / 4f
  val posterHeightDp = posterWidthDp / posterAspect
  val numeralHeightRatio = if (isHorizontal) 0.74f else 0.70f
  val singleGutterDp =
    if (isHorizontal) (posterHeightDp * 0.36f).coerceIn(42f, 58f)
    else (posterHeightDp * 0.30f).coerceIn(44f, 60f)
  val leadGutterDp = if (rank >= 10) singleGutterDp * 2f else singleGutterDp
  val totalWidthDp = leadGutterDp + posterWidthDp
  val rankText = rank.toString()

  val fillColor = if (colors.isDark) Color(0xFF141414) else Color(0xFFFFFFFF)
  val strokeColor = if (colors.isDark) Color(0xFFE5E7EB) else Color(0xFF1F2937)
  val dropShadowColor =
    if (colors.isDark) Color.Black.copy(alpha = 0.72f) else Color(0xFF111827).copy(alpha = 0.42f)

  val numeralTypeface = remember {
    android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
  }
  val refPaint = remember(rankText, numeralTypeface) {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      typeface = numeralTypeface
      textSize = 220f
      fontFeatureSettings = "tnum"
      letterSpacing = if (rankText.length >= 2) -0.06f else -0.02f
    }
  }
  val basePath = remember(rankText, refPaint) {
    android.graphics.Path().also { path ->
      refPaint.getTextPath(rankText, 0, rankText.length, 0f, 0f, path)
    }
  }
  val baseBounds = remember(basePath) {
    android.graphics.RectF().also { rect ->
      basePath.computeBounds(rect, true)
    }
  }
  val drawPath = remember { android.graphics.Path() }
  val transformMatrix = remember { android.graphics.Matrix() }

  val fillPaint = remember(fillColor) {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      style = android.graphics.Paint.Style.FILL
      color = fillColor.toArgb()
    }
  }
  val strokePaint = remember(strokeColor, density) {
    val outerStrokePx = with(density) { 2.dp.toPx() }
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      style = android.graphics.Paint.Style.STROKE
      strokeWidth = outerStrokePx * 2f
      strokeJoin = android.graphics.Paint.Join.MITER
      strokeMiter = 4f
      strokeCap = android.graphics.Paint.Cap.ROUND
      color = strokeColor.toArgb()
    }
  }
  val shadowPaint = remember(fillColor, dropShadowColor, density) {
    val outerStrokePx = with(density) { 2.dp.toPx() }
    val shadowRadiusPx = with(density) { 9.dp.toPx() }
    val shadowDxPx = with(density) { 2.dp.toPx() }
    val shadowDyPx = with(density) { 3.dp.toPx() }
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      style = android.graphics.Paint.Style.FILL_AND_STROKE
      strokeWidth = outerStrokePx * 2f
      strokeJoin = android.graphics.Paint.Join.MITER
      strokeMiter = 4f
      strokeCap = android.graphics.Paint.Cap.ROUND
      color = fillColor.toArgb()
      setShadowLayer(shadowRadiusPx, shadowDxPx, shadowDyPx, dropShadowColor.toArgb())
    }
  }

  Column(
    modifier =
      modifier
        .width(totalWidthDp.dp)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("ranking_v2_${if (isHorizontal) "horizontal" else "vertical"}_$rank"),
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier = Modifier.width(totalWidthDp.dp).height(posterHeightDp.dp),
    ) {
      // Poster surface anchored cleanly on the right of the leading gutter
      Surface(
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = colors.surfaceCard,
        shadowElevation = 6.dp,
        border = BorderStroke(0.75.dp, colors.hairline),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .width(posterWidthDp.dp)
            .height(posterHeightDp.dp)
            .zIndex(0f),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          val imageUrl =
            if (isHorizontal) (item.background ?: item.poster) else (item.poster ?: item.background)
          if (!imageUrl.isNullOrBlank()) {
            val req =
              rememberSizedImageRequest(
                url = imageUrl,
                widthPx = if (isHorizontal) 640 else 360,
                heightPx = if (isHorizontal) 360 else 540,
              )
            AsyncImage(
              model = req,
              imageLoader = imageLoader,
              contentDescription = item.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Box(
              modifier = Modifier.fillMaxSize().padding(10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (isHorizontal) {
            LandscapeBottomLeftLogoOverlay(
              logoUrl = item.logo,
              title = item.name,
              imageLoader = imageLoader,
            )
          }
          if (watchStatus != null) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.Black.copy(alpha = 0.72f),
              border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
              modifier = Modifier.align(Alignment.TopEnd).padding(if (isHorizontal) 8.dp else 6.dp),
            ) {
              Text(
                text = watchStatus.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1,
              )
            }
          }
        }
      }

      // Rank numeral layered IN FRONT of poster's left edge with fixed 13dp overlap, flush bottom,
      // and uniform screen-space stroke thickness across digits 1–10.
      Canvas(
        modifier = Modifier.fillMaxSize().zIndex(2f),
      ) {
        if (baseBounds.width() > 0f && baseBounds.height() > 0f) {
          val posterLeftPx = leadGutterDp.dp.toPx()
          val overlapPx = 13.dp.toPx()
          val outerStrokePx = 2.dp.toPx()
          val shadowPadPx = 3.dp.toPx()

          val targetHeightPx = size.height * numeralHeightRatio
          val innerHeightPx = (targetHeightPx - outerStrokePx * 2f).coerceAtLeast(12f)
          val heightScale = innerHeightPx / baseBounds.height()
          val rawVisualWidthPx = baseBounds.width() * heightScale + outerStrokePx * 2f
          val maxVisualWidthPx = (posterLeftPx + overlapPx - shadowPadPx).coerceAtLeast(24f)
          val finalScaleY = heightScale
          val finalScaleX =
            if (rawVisualWidthPx > maxVisualWidthPx) {
              ((maxVisualWidthPx - outerStrokePx * 2f).coerceAtLeast(12f)) / baseBounds.width()
            } else {
              heightScale
            }

          val rightAnchorPx = posterLeftPx + overlapPx
          val bottomAnchorPx = size.height

          transformMatrix.reset()
          transformMatrix.setScale(finalScaleX, finalScaleY)
          transformMatrix.postTranslate(
            rightAnchorPx - outerStrokePx - baseBounds.right * finalScaleX,
            bottomAnchorPx - outerStrokePx - baseBounds.bottom * finalScaleY,
          )
          drawPath.set(basePath)
          drawPath.transform(transformMatrix)

          drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.drawPath(drawPath, shadowPaint)
            native.drawPath(drawPath, strokePaint)
            native.drawPath(drawPath, fillPaint)
          }
        }
      }
    }

    if (showTitles) {
      // Title aligned directly with the left edge of the poster image (not the numeral)
      Text(
        text = item.name,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        color = colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = leadGutterDp.dp + 2.dp, end = 2.dp),
      )
    }
  }
}

/**
 * Spotlight Row Orientation: Horizontal only, showing ONE full-width 16:9 card at a time with
 * smooth snap paging, bottom-to-top scrim, bottom-left logo (or bold title fallback), and
 * top-right rating pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SpotlightCatalogRow(
  rowKeyPrefix: String,
  items: List<VodCatalogItem>,
  watchStatuses: Map<String, WatchStatus>,
  imageLoader: coil.ImageLoader,
  onClickItem: (VodCatalogItem) -> Unit,
  onLongClickItem: (VodCatalogItem) -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp),
  cornerRadiusDp: Float = 16f,
) {
  if (items.isEmpty()) return
  val colors = NovaTheme.colors
  val pagerState = rememberPagerState(pageCount = { items.size })
  val cardCorner = if (cornerRadiusDp <= 0f) 0.dp else (cornerRadiusDp + 2f).coerceAtMost(26f).dp

  HorizontalPager(
    state = pagerState,
    contentPadding = contentPadding,
    pageSpacing = 12.dp,
    modifier = Modifier.fillMaxWidth().testTag("spotlight_row_$rowKeyPrefix"),
  ) { page ->
    val item = items[page]
    val watchStatus = watchStatuses[vodContentKey(item.type, item.id)]
    var logoFailed by remember(item.logo) { mutableStateOf(false) }
    val showLogo = !item.logo.isNullOrBlank() && !logoFailed
    val imageUrl = item.background?.takeIf { it.isNotBlank() } ?: item.poster
    val typeLabel =
      when (item.type.lowercase()) {
        "series", "tv" -> "Series"
        "anime" -> "Anime"
        else -> "Movie"
      }
    val subtitleText =
      listOfNotNull(
        item.year?.trim()?.takeIf { it.isNotBlank() },
        typeLabel,
      ).joinToString(" · ")

    Surface(
      shape = RoundedCornerShape(cardCorner),
      color = colors.surfaceCard,
      shadowElevation = 10.dp,
      border = BorderStroke(0.75.dp, colors.hairline),
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(cardCorner))
          .combinedClickable(
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
          )
          .testTag("spotlight_card_${rowKeyPrefix}_$page"),
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        if (!imageUrl.isNullOrBlank()) {
          val req = rememberSizedImageRequest(url = imageUrl, widthPx = 960, heightPx = 540)
          AsyncImage(
            model = req,
            imageLoader = imageLoader,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(
            modifier = Modifier.fillMaxSize().background(colors.surfaceElevated),
          )
        }

        // Bottom-to-top dark gradient scrim so bottom-left logo/title stays crisp on bright art
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colorStops =
                    arrayOf(
                      0.0f to Color.Black.copy(alpha = 0.08f),
                      0.45f to Color.Transparent,
                      0.72f to Color.Black.copy(alpha = 0.42f),
                      1.0f to Color.Black.copy(alpha = 0.86f),
                    ),
                ),
              ),
        )

        // Optional watch status badge on top-left
        if (watchStatus != null) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.72f),
            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
          ) {
            Text(
              text = watchStatus.label,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
        }

        // Top-right compact rating pill
        val cleanRating = item.rating?.trim()?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }
        if (cleanRating != null) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.72f),
            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "★",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFFFC947),
              )
              Text(
                text = cleanRating,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                color = Color.White,
              )
            }
          }
        }

        // Bottom-left overlay: title logo image (capped cleanly) or crisp bold title fallback
        Column(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .padding(start = 16.dp, end = 24.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          if (showLogo) {
            val logoReq = rememberSizedImageRequest(url = item.logo, widthPx = 440, heightPx = 140)
            AsyncImage(
              model = logoReq,
              imageLoader = imageLoader,
              contentDescription = item.name,
              contentScale = ContentScale.Fit,
              alignment = Alignment.BottomStart,
              onError = { logoFailed = true },
              modifier = Modifier.height(44.dp).width(196.dp),
            )
          } else {
            Text(
              text = item.name,
              style =
                MaterialTheme.typography.titleLarge.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 20.sp,
                  shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), blurRadius = 10f),
                ),
              color = Color.White,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            if (subtitleText.isNotBlank()) {
              Text(
                text = subtitleText,
                style =
                  MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), blurRadius = 8f),
                  ),
                color = Color.White.copy(alpha = 0.86f),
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

@Composable
internal fun HomeVodStyledRow(
  rowKeyPrefix: String,
  items: List<VodCatalogItem>,
  style: CatalogRowStyle,
  watchStatuses: Map<String, WatchStatus>,
  imageLoader: coil.ImageLoader,
  onClickItem: (VodCatalogItem) -> Unit,
  onLongClickItem: (VodCatalogItem) -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp),
  catalogSize: CatalogSizeOption = CatalogSizeOption.MID,
  catalogSizeFraction: Float = catalogSize.sliderFraction,
  cornerRadiusDp: Float = 14f,
  showTitles: Boolean = true,
  showCardType: Boolean = true,
  showCardYear: Boolean = true,
  showCardRating: Boolean = true,
  hideCardMetadata: Boolean = false,
) {
  if (style == CatalogRowStyle.SPOTLIGHT) {
    SpotlightCatalogRow(
      rowKeyPrefix = rowKeyPrefix,
      items = items,
      watchStatuses = watchStatuses,
      imageLoader = imageLoader,
      onClickItem = onClickItem,
      onLongClickItem = onLongClickItem,
      contentPadding = contentPadding,
      cornerRadiusDp = cornerRadiusDp,
    )
    return
  }

  val isRankedStyle =
    style == CatalogRowStyle.RANKING ||
      style == CatalogRowStyle.RANKING_HORIZONTAL ||
      style == CatalogRowStyle.RANKING_2_VERTICAL ||
      style == CatalogRowStyle.RANKING_2_HORIZONTAL
  val displayItems = remember(items, isRankedStyle) {
    if (isRankedStyle) items.take(10) else items
  }

  val listState = rememberLazyListState()
  val snap = rememberSnapFlingBehavior(lazyListState = listState)
  val itemSpacing =
    when (style) {
      CatalogRowStyle.RANKING, CatalogRowStyle.RANKING_HORIZONTAL -> 20.dp
      CatalogRowStyle.RANKING_2_VERTICAL, CatalogRowStyle.RANKING_2_HORIZONTAL -> 8.dp
      CatalogRowStyle.POSTERS, CatalogRowStyle.HORIZONTAL, CatalogRowStyle.SPOTLIGHT -> 12.dp
    }
  val resolvedContentPadding =
    if (style == CatalogRowStyle.RANKING || style == CatalogRowStyle.RANKING_HORIZONTAL) {
      PaddingValues(start = 16.dp, end = 18.dp)
    } else {
      contentPadding
    }
  LazyRow(
    state = listState,
    flingBehavior = snap,
    modifier = Modifier.iosHorizontalOverscroll(),
    contentPadding = resolvedContentPadding,
    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
  ) {
    itemsIndexed(
      items = displayItems,
      key = { idx, it -> "${rowKeyPrefix}_${idx}_${it.id}" },
      contentType = { _, _ -> style.name },
    ) { index, item ->
      val itemKey = "${rowKeyPrefix}_${index}_${item.id}"
      val smoothPosterWidthDp = CatalogSizeOption.posterWidthForFraction(catalogSizeFraction)
      val smoothLandscapeWidthDp = CatalogSizeOption.landscapeWidthForFraction(catalogSizeFraction)
      val smoothRankingWidthDp = CatalogSizeOption.rankingWidthForFraction(catalogSizeFraction)
      when (style) {
        CatalogRowStyle.RANKING -> {
          TopTenRankingCard(
            rank = index + 1,
            item = item,
            imageLoader = imageLoader,
            isHorizontal = false,
            posterWidthDp = smoothRankingWidthDp.roundToInt(),
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
        CatalogRowStyle.RANKING_HORIZONTAL -> {
          TopTenRankingCard(
            rank = index + 1,
            item = item,
            imageLoader = imageLoader,
            isHorizontal = true,
            posterWidthDp = smoothLandscapeWidthDp.roundToInt(),
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
        CatalogRowStyle.RANKING_2_VERTICAL -> {
          FrontOverlapRankingCard(
            rank = index + 1,
            item = item,
            imageLoader = imageLoader,
            isHorizontal = false,
            posterWidthDp = smoothRankingWidthDp.roundToInt(),
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
        CatalogRowStyle.RANKING_2_HORIZONTAL -> {
          FrontOverlapRankingCard(
            rank = index + 1,
            item = item,
            imageLoader = imageLoader,
            isHorizontal = true,
            posterWidthDp = smoothLandscapeWidthDp.roundToInt(),
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
        CatalogRowStyle.HORIZONTAL -> {
          VodLandscapeCard(
            item = item,
            imageLoader = imageLoader,
            width = smoothLandscapeWidthDp.dp,
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            showCardType = showCardType,
            showCardYear = showCardYear,
            showCardRating = showCardRating,
            hideCardMetadata = hideCardMetadata,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
        CatalogRowStyle.POSTERS, CatalogRowStyle.SPOTLIGHT -> {
          VodPosterCard(
            item = item,
            imageLoader = imageLoader,
            width = smoothPosterWidthDp.dp,
            cornerRadiusDp = cornerRadiusDp,
            watchStatus = watchStatuses[vodContentKey(item.type, item.id)],
            showTitles = showTitles,
            showCardType = showCardType,
            showCardYear = showCardYear,
            showCardRating = showCardRating,
            hideCardMetadata = hideCardMetadata,
            onClick = { onClickItem(item) },
            onLongClick = { onLongClickItem(item) },
            modifier = Modifier.horizontalDepthScale(listState, itemKey),
          )
        }
      }
    }
  }
}

/**
 * Shared compact bottom-left logo overlay for horizontal/landscape catalog cards:
 * - Subtle dark bottom gradient scrim fading upward so logos stay crisp over bright artwork.
 * - Height capped at ~24% of card height and width capped at ~55% of card width, ContentScale.Fit.
 * - Clean bottom-left title text fallback when no logo URL is available or loading fails.
 */
@Composable
internal fun LandscapeBottomLeftLogoOverlay(
  logoUrl: String?,
  title: String,
  imageLoader: coil.ImageLoader,
  modifier: Modifier = Modifier,
  bottomPadding: androidx.compose.ui.unit.Dp = 10.dp,
) {
  var logoFailed by remember(logoUrl) { mutableStateOf(false) }
  val hasLogo = !logoUrl.isNullOrBlank() && !logoFailed
  val textShadow =
    remember {
      Shadow(color = Color.Black.copy(alpha = 0.78f), offset = Offset(0f, 1.5f), blurRadius = 6f)
    }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val logoMaxHeight = (maxHeight * 0.25f).coerceIn(18.dp, 38.dp)
    val logoMaxWidth = (maxWidth * 0.55f).coerceAtLeast(48.dp)

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Transparent,
              0.46f to Color.Transparent,
              1.0f to Color.Black.copy(alpha = 0.72f),
            )
          )
    )

    if (hasLogo) {
      val logoReq = rememberSizedImageRequest(url = logoUrl, widthPx = 420, heightPx = 140)
      AsyncImage(
        model = logoReq,
        imageLoader = imageLoader,
        contentDescription = title,
        contentScale = ContentScale.Fit,
        alignment = Alignment.BottomStart,
        onError = { logoFailed = true },
        modifier =
          Modifier.align(Alignment.BottomStart)
            .padding(start = 10.dp, bottom = bottomPadding)
            .widthIn(max = logoMaxWidth)
            .heightIn(max = logoMaxHeight),
      )
    } else if (title.isNotBlank()) {
      Text(
        text = title,
        style =
          MaterialTheme.typography.titleSmall.copy(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            shadow = textShadow,
          ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.align(Alignment.BottomStart)
            .padding(start = 10.dp, end = 10.dp, bottom = bottomPadding)
            .widthIn(max = (maxWidth * 0.76f).coerceAtLeast(60.dp)),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VodLandscapeCard(
  item: VodCatalogItem,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  width: androidx.compose.ui.unit.Dp = 244.dp,
  cornerRadiusDp: Float = 16f,
  watchStatus: WatchStatus? = null,
  showTitles: Boolean = true,
  showCardType: Boolean = true,
  showCardYear: Boolean = true,
  showCardRating: Boolean = true,
  hideCardMetadata: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  Column(
    modifier =
      modifier
        .width(width)
        .clip(RoundedCornerShape(cornerRadiusDp.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("vod_landscape_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(cornerRadiusDp.dp))
          .background(colors.surfaceCard),
    ) {
      val imageUrl = item.background ?: item.poster
      if (!imageUrl.isNullOrBlank()) {
        val req = rememberSizedImageRequest(url = imageUrl, widthPx = 640, heightPx = 360)
        AsyncImage(
          model = req,
          imageLoader = imageLoader,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      LandscapeBottomLeftLogoOverlay(
        logoUrl = item.logo,
        title = item.name,
        imageLoader = imageLoader,
      )
      if (watchStatus != null) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.Black.copy(alpha = 0.72f),
          border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
          modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        ) {
          Text(
            text = watchStatus.label,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
      }
    }
    if (showTitles) {
      Column(modifier = Modifier.padding(horizontal = 2.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val metaLine =
          if (hideCardMetadata) ""
          else listOfNotNull(
            if (showCardType) item.type.replaceFirstChar { it.uppercase() } else null,
            if (showCardYear) item.year else null,
            if (showCardRating) item.rating?.let { "IMDb $it" } else null,
          ).joinToString(" · ")
        if (metaLine.isNotBlank()) {
          Text(
            text = metaLine,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeSectionHeader(
  title: String,
  actionLabel: String?,
  onAction: (() -> Unit)?,
  onLongPress: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 18.dp)
        .then(
          if (onLongPress != null) {
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .combinedClickable(onClick = {}, onLongClick = onLongPress)
              .testTag("section_header_${title.lowercase().replace(" ", "_")}")
          } else {
            Modifier
          }
        ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp),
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
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
          ),
        color = colors.textPrimary,
      )
    }
    if (!actionLabel.isNullOrBlank() && onAction != null) {
      TextButton(onClick = onAction) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = colors.accentBlue,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
  item: ContinueWatchingItem,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
  width: androidx.compose.ui.unit.Dp = 248.dp,
  cornerRadiusDp: Float = 18f,
  showTitles: Boolean = true,
) {
  val colors = NovaTheme.colors
  Column(
    modifier =
      modifier
        .width(width)
        .clip(RoundedCornerShape(cornerRadiusDp.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("continue_watching_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(cornerRadiusDp.dp))
          .background(colors.surfaceCard),
    ) {
      val imageUrl = item.background ?: item.poster
      if (!imageUrl.isNullOrBlank()) {
        val req = rememberSizedImageRequest(url = imageUrl, widthPx = 640, heightPx = 360)
        AsyncImage(
          model = req,
          imageLoader = imageLoader,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
              )
            )
      )
      Box(
        modifier =
          Modifier.align(Alignment.Center)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.90f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = SolarIcons.Bold.Play,
          contentDescription = "Resume ${item.name}",
          tint = Color(0xFF0A0A0C),
          modifier = Modifier.size(24.dp),
        )
      }
      LinearProgressIndicator(
        progress = { item.progressFraction.coerceIn(0.08f, 1f) },
        color = colors.accentBlue,
        trackColor = Color.White.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth().height(3.5.dp).align(Alignment.BottomCenter),
      )
    }
    if (showTitles) {
      Column(modifier = Modifier.padding(horizontal = 2.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val sub =
          if (item.season != null && item.episode != null) {
            "S${item.season} E${item.episode}" + (item.episodeTitle?.let { " · $it" } ?: "")
          } else {
            item.type.replaceFirstChar { it.uppercase() }
          }
        Text(
          text = sub,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeLiveNowCard(
  channel: Channel,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier =
      modifier
        .width(228.dp)
        .height(128.dp)
        .clip(RoundedCornerShape(18.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("home_live_card_${channel.number}"),
    shape = RoundedCornerShape(18.dp),
    color = colors.surfaceCard,
    border = BorderStroke(1.dp, colors.hairline),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(13.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xFFFF3B30).copy(alpha = 0.16f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(
              modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF3B30))
            )
            Text(
              text = "LIVE",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
              ),
              color = if (colors.isDark) Color(0xFFFF6961) else Color(0xFFDC2626),
            )
          }
        }
        ChannelLogoBox(
          channel = channel,
          width = 76.dp,
          height = 44.dp,
          cornerRadius = 10.dp,
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = channel.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = channel.currentProgramTitle.ifBlank { channel.groupTitle },
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VodPosterCard(
  item: VodCatalogItem,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  width: androidx.compose.ui.unit.Dp? = null,
  cornerRadiusDp: Float = 14f,
  watchStatus: WatchStatus? = null,
  showTitles: Boolean = true,
  showCardType: Boolean = true,
  showCardYear: Boolean = true,
  showCardRating: Boolean = true,
  hideCardMetadata: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  Column(
    modifier =
      modifier
        .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("vod_poster_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(2f / 3f)
          .clip(RoundedCornerShape(cornerRadiusDp.dp))
          .background(colors.surfaceCard),
    ) {
      if (!item.poster.isNullOrBlank()) {
        val req = rememberSizedImageRequest(url = item.poster, widthPx = 360, heightPx = 540)
        AsyncImage(
          model = req,
          imageLoader = imageLoader,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier = Modifier.fillMaxSize().padding(10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (watchStatus != null) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.Black.copy(alpha = 0.72f),
          border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
          modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
        ) {
          Text(
            text = watchStatus.label,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
          )
        }
      }
    }
    if (showTitles) {
      Column(modifier = Modifier.padding(horizontal = 2.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
          ),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val metaLine =
          if (hideCardMetadata) ""
          else listOfNotNull(
            if (showCardType) item.type.replaceFirstChar { it.uppercase() } else null,
            if (showCardYear) item.year else null,
            if (showCardRating) item.rating?.let { "IMDb $it" } else null,
          ).joinToString(" · ")
        if (metaLine.isNotBlank()) {
          Text(
            text = metaLine,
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

@Composable
private fun HomeCatalogErrorRow(
  message: String,
  onRetry: () -> Unit,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = colors.surfaceCard,
    border = BorderStroke(1.dp, colors.hairline),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary,
        modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(12.dp))
      TextButton(onClick = onRetry) {
        Icon(SolarIcons.Linear.Refresh, contentDescription = "Retry", tint = colors.accentBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Retry", color = colors.accentBlue)
      }
    }
  }
}

@Composable
private fun HomeFavoriteEntitiesSection(
  title: String,
  entities: List<TmdbProductionEntity>,
  layoutOption: EntityHomeLayoutOption,
  imageLoader: coil.ImageLoader,
  onOpenEntity: (TmdbProductionEntity) -> Unit,
  onLongPressHeader: (() -> Unit)? = null,
  testTag: String,
) {
  val colors = NovaTheme.colors
  Column(
    modifier = Modifier.padding(bottom = 24.dp).testTag(testTag),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    HomeSectionHeader(
      title = title,
      actionLabel = null,
      onAction = null,
      onLongPress = onLongPressHeader,
    )
    LazyRow(
      modifier = Modifier.iosHorizontalOverscroll(),
      contentPadding = PaddingValues(horizontal = 18.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = entities,
        key = { "${testTag}_${it.pinnedRowId()}" },
        contentType = { layoutOption.name },
      ) { entity ->
        var logoFailed by remember(entity.logoUrl) { mutableStateOf(false) }
        val hasLogo = !entity.logoUrl.isNullOrBlank() && !logoFailed
        val monogram =
          remember(entity.name) {
            entity.name
              .trim()
              .split(Regex("\\s+"))
              .filter { it.isNotBlank() }
              .take(2)
              .joinToString("") { it.first().uppercase() }
              .ifBlank { "?" }
          }

        val pillSurfaceColor = Color(0xFFE5E7EB)
        val pillFallbackTextColor = Color(0xFF111827)

        if (layoutOption == EntityHomeLayoutOption.CIRCLE) {
          Column(
            modifier =
              Modifier.width(88.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenEntity(entity) }
                .padding(vertical = 2.dp)
                .testTag("home_entity_circle_${entity.pinnedRowId()}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier.size(76.dp)
                  .clip(CircleShape)
                  .background(pillSurfaceColor),
              contentAlignment = Alignment.Center,
            ) {
              if (hasLogo) {
                val logoReq = rememberSizedImageRequest(url = entity.logoUrl, widthPx = 220, heightPx = 220)
                AsyncImage(
                  model = logoReq,
                  imageLoader = imageLoader,
                  contentDescription = entity.name,
                  contentScale = ContentScale.Fit,
                  onError = { logoFailed = true },
                  modifier = Modifier.fillMaxSize().padding(14.dp),
                )
              } else {
                Text(
                  text = monogram,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontWeight = FontWeight.ExtraBold,
                  ),
                  color = pillFallbackTextColor,
                  maxLines = 1,
                )
              }
            }
            Text(
              text = entity.name,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
              color = colors.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        } else {
          Box(
            modifier =
              Modifier.size(width = 136.dp, height = 72.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .background(pillSurfaceColor)
                .clickable { onOpenEntity(entity) }
                .padding(14.dp)
                .testTag("home_entity_banner_${entity.pinnedRowId()}"),
            contentAlignment = Alignment.Center,
          ) {
            if (hasLogo) {
              val logoReq = rememberSizedImageRequest(url = entity.logoUrl, widthPx = 320, heightPx = 180)
              AsyncImage(
                model = logoReq,
                imageLoader = imageLoader,
                contentDescription = entity.name,
                contentScale = ContentScale.Fit,
                onError = { logoFailed = true },
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Text(
                text = entity.name,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                  lineHeight = 16.sp,
                ),
                color = pillFallbackTextColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroLoadingSkeleton(heroStyle: HomeHeroStyle) {
  val colors = NovaTheme.colors
  val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "hero_skeleton")
  val shimmerAlpha by
    transition.animateFloat(
      initialValue = if (colors.isDark) 0.45f else 0.55f,
      targetValue = if (colors.isDark) 0.92f else 0.95f,
      animationSpec =
        androidx.compose.animation.core.infiniteRepeatable(
          animation =
            tween<Float>(
              durationMillis = 1050,
              easing = androidx.compose.animation.core.LinearEasing,
            ),
          repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
      label = "hero_skeleton_alpha",
    )
  val baseColor = if (colors.isDark) Color(0xFF101015) else colors.surfaceCard
  val highlightColor = if (colors.isDark) Color(0xFF1A1A22) else colors.surfaceElevated
  val shimmerBrush =
    Brush.linearGradient(
      colors =
        listOf(
          baseColor,
          highlightColor.copy(alpha = shimmerAlpha),
          baseColor,
        ),
    )

  when (heroStyle) {
    HomeHeroStyle.FULL_BLEED,
    HomeHeroStyle.CURVED_SHEET -> {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(475.dp)
            .background(shimmerBrush)
            .testTag("home_hero_skeleton"),
      )
    }

    HomeHeroStyle.INSET_CARD,
    HomeHeroStyle.SPOTLIGHT_CAROUSEL -> {
      val horizontalPad = if (heroStyle == HomeHeroStyle.SPOTLIGHT_CAROUSEL) 26.dp else 18.dp
      Column(
        modifier = Modifier.fillMaxWidth().testTag("home_hero_skeleton"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = horizontalPad)
              .height(410.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(shimmerBrush),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          repeat(5) { idx ->
            Box(
              modifier =
                Modifier.height(6.dp)
                  .width(if (idx == 0) 18.dp else 6.dp)
                  .clip(CircleShape)
                  .background(
                    if (idx == 0) Color.White.copy(alpha = 0.28f)
                    else Color.White.copy(alpha = 0.12f)
                  ),
            )
          }
        }
      }
    }
  }
}

