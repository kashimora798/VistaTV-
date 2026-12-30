package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.DiscoverFilterState
import com.example.data.addon.DiscoverSortOption
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchAddonCatalogOption
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey
import com.example.data.model.CatalogRowStyle
import com.example.data.model.CatalogSizeOption
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.viewmodel.VodUiState
import com.example.ui.viewmodel.WatchCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WatchAmoledBg = Color(0xFF000000)
private val WatchSurface = Color(0xFF141416)
private val WatchSurfaceElevated = Color(0xFF1C1C1E)
private val WatchIosBlue = Color(0xFF0A84FF)
private val WatchIosGreen = Color(0xFF30D158)
private val WatchTextSecondary = Color(0xFF98989F)
private val WatchTextDim = Color(0xFF6E6E73)

@Composable
fun WatchScreen(
  vodState: VodUiState,
  bottomContentPadding: PaddingValues,
  onSelectCategory: (WatchCategory, Boolean) -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenVodItem: (VodCatalogItem) -> Unit,
  libraryItems: List<VodLibraryItem> = emptyList(),
  onToggleLibrary: (VodLibraryItem) -> Unit = {},
  onEnsureInLibrary: (VodLibraryItem) -> Unit = {},
  vodWatchStatuses: Map<String, WatchStatus> = emptyMap(),
  onSetWatchStatus: (type: String, id: String, title: String, WatchStatus?) -> Unit = { _, _, _, _ -> },
  catalogRowStyles: Map<String, CatalogRowStyle> = emptyMap(),
  onSetCatalogRowStyle: (String, CatalogRowStyle) -> Unit = { _, _ -> },
  onUpdateDiscoverFilters: (DiscoverFilterState) -> Unit = {},
  catalogSize: CatalogSizeOption = CatalogSizeOption.MID,
  catalogCornerRadiusDp: Float = 14f,
  profileInitial: String = "V",
  onRefreshAddonCatalogs: () -> Unit = {},
  onSelectAddonCatalog: (WatchAddonCatalogOption) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()

  var contentMode by rememberSaveable { mutableStateOf(WatchContentMode.WATCH) }
  var filters by remember { mutableStateOf(WatchFilterUiState()) }
  var searchOpen by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var isChronoOrder by rememberSaveable { mutableStateOf(true) }
  var activeGlowOverride by remember { mutableStateOf<Color?>(null) }

  var toastText by remember { mutableStateOf<String?>(null) }
  var toastNonce by remember { mutableIntStateOf(0) }
  fun showToast(msg: String) {
    toastText = msg
    toastNonce++
  }

  LaunchedEffect(toastNonce) {
    if (toastNonce > 0) {
      delay(1800L)
      toastText = null
    }
  }

  // Sheets
  var showSortPicker by remember { mutableStateOf(false) }
  var showGenrePicker by remember { mutableStateOf(false) }
  var showFiltersSheet by remember { mutableStateOf(false) }
  var showRouletteSheet by remember { mutableStateOf(false) }
  var openSagaSheet by remember { mutableStateOf<WatchSaga?>(null) }
  var quickDetailItem by remember { mutableStateOf<VodCatalogItem?>(null) }

  val sagas = WatchCatalogFixtures.SAGAS
  val sagaPagerState = rememberPagerState(initialPage = 0, pageCount = { sagas.size })
  val anySheetOpen =
    showSortPicker || showGenrePicker || showFiltersSheet || showRouletteSheet ||
      openSagaSheet != null || quickDetailItem != null

  // Fetch initial catalog data & discover addon catalogs declaring "catalog" resource
  LaunchedEffect(Unit) {
    onSelectCategory(WatchCategory.MOVIES, false)
    onSelectCategory(WatchCategory.SERIES, false)
    onRefreshAddonCatalogs()
  }

  // Smooth auto-scrolling Sagas Hero Stage (~4.5s), paused while dragging or sheet open
  LaunchedEffect(sagaPagerState.isScrollInProgress, anySheetOpen) {
    if (!sagaPagerState.isScrollInProgress && !anySheetOpen) {
      while (true) {
        delay(4500L)
        if (!sagaPagerState.isScrollInProgress && !anySheetOpen) {
          val nextPage = (sagaPagerState.currentPage + 1) % sagas.size
          sagaPagerState.animateScrollToPage(
            page = nextPage,
            animationSpec = tween(durationMillis = 520),
          )
        }
      }
    }
  }

  val activeSaga = sagas.getOrElse(sagaPagerState.currentPage) { sagas.first() }
  val targetGlowColor = activeGlowOverride ?: activeSaga.glowColor
  val animatedGlowColor by animateColorAsState(
    targetValue = targetGlowColor,
    animationSpec = tween(durationMillis = 450),
    label = "watchAmbientGlow",
  )

  val savedKeys = remember(libraryItems) { libraryItems.map { vodContentKey(it.type, it.id) }.toSet() }

  // Build live catalog pool from selected addon source or default TMDB/Cinemeta catalogs
  val useTmdbDiscoverPool =
    filters.addonCatalogId == "tmdb_core" && filters.hasTmdbServerFilter()
  val rawPool =
    remember(
      filters.addonCatalogId,
      useTmdbDiscoverPool,
      vodState.watchAddonCatalogItems,
      vodState.discoverFilteredItems,
      vodState.watchCatalogs,
      vodState.trendingMovies,
      vodState.trendingSeries,
      contentMode,
    ) {
      val base =
        when {
          filters.addonCatalogId != "tmdb_core" && vodState.watchAddonCatalogItems.isNotEmpty() ->
            vodState.watchAddonCatalogItems
          useTmdbDiscoverPool && vodState.discoverFilteredItems.isNotEmpty() ->
            vodState.discoverFilteredItems
          else -> {
            val movies = vodState.watchCatalogs[WatchCategory.MOVIES].orEmpty()
            val series = vodState.watchCatalogs[WatchCategory.SERIES].orEmpty()
            val anime = vodState.watchCatalogs[WatchCategory.ANIME].orEmpty()
            val discovered = vodState.discoverFilteredItems
            when (contentMode) {
              WatchContentMode.MOVIES -> discovered + movies + vodState.trendingMovies
              WatchContentMode.SERIES -> discovered + series + vodState.trendingSeries
              WatchContentMode.ANIME -> anime + series + movies
              WatchContentMode.WATCH -> vodState.trendingMovies + vodState.trendingSeries + movies + series + anime
            }
          }
        }
      base
        .filter { it.name.isNotBlank() && (!it.poster.isNullOrBlank() || !it.background.isNullOrBlank()) }
        .distinctBy { vodContentKey(it.type, it.id) }
    }

  val visibleItems =
    remember(rawPool, contentMode, filters, searchQuery, vodWatchStatuses, useTmdbDiscoverPool) {
      rawPool
        .filter {
          it.matchesWatchFilters(
            mode = contentMode,
            filters = filters,
            query = searchQuery,
            watchStatuses = vodWatchStatuses,
            skipModeCheckForTmdbDiscover = useTmdbDiscoverPool && vodState.discoverFilteredItems.isNotEmpty(),
          )
        }
        .sortedForWatch(filters.sort)
    }

  fun mapFiltersToDiscover(next: WatchFilterUiState): DiscoverFilterState {
    val sortOpt =
      when (next.sort) {
        WatchSortMode.TOP_RATED -> DiscoverSortOption.TOP_RATED
        WatchSortMode.NEWEST -> DiscoverSortOption.LATEST
        else -> DiscoverSortOption.POPULARITY
      }
    val decadeInt = next.decade.removeSuffix("s").toIntOrNull()
    val yearInt = next.year.toIntOrNull()
    val regionCode = WatchCatalogFixtures.regionLabelToCode(next.region)
    val langCode = WatchCatalogFixtures.languageLabelToCode(next.language)
    val genreId =
      when (next.genre) {
        "Action & Adventure" -> 28
        "Sci-Fi" -> 878
        "Thriller" -> 53
        "Drama" -> 18
        "Comedy" -> 35
        "Horror" -> 27
        "Animation", "Anime" -> 16
        "Crime" -> 80
        "Mystery" -> 9648
        "Fantasy" -> 14
        "Romance" -> 10749
        "Documentary" -> 99
        else -> null
      }
    val (minRt, maxRt) =
      when (next.runtime) {
        WatchRuntimeFilter.ANY -> null to null
        WatchRuntimeFilter.UNDER_2H -> null to 119
        WatchRuntimeFilter.OVER_2H -> 120 to null
      }
    return DiscoverFilterState(
      decade = decadeInt,
      year = yearInt,
      countryCode = regionCode,
      languageCode = langCode,
      genreId = genreId,
      genreLabel = if (genreId == null) "" else next.genre,
      minRating = next.minRating,
      minRuntimeMinutes = minRt,
      maxRuntimeMinutes = maxRt,
      sortOption = sortOpt,
    )
  }

  fun cycleWatchMode() {
    val modes = WatchContentMode.entries
    val next = modes[(contentMode.ordinal + 1) % modes.size]
    contentMode = next
    val vmCat =
      when (next) {
        WatchContentMode.WATCH, WatchContentMode.MOVIES -> WatchCategory.MOVIES
        WatchContentMode.SERIES -> WatchCategory.SERIES
        WatchContentMode.ANIME -> WatchCategory.ANIME
      }
    onSelectCategory(vmCat, false)
    if (filters.hasTmdbServerFilter()) {
      onUpdateDiscoverFilters(mapFiltersToDiscover(filters))
    }
    showToast(next.label)
  }

  fun resetAllFilters() {
    contentMode = WatchContentMode.WATCH
    filters = WatchFilterUiState()
    searchQuery = ""
    activeGlowOverride = null
    onUpdateDiscoverFilters(DiscoverFilterState())
    onSelectAddonCatalog(
      WatchAddonCatalogOption("tmdb_core", "TMDB Core", "TMDB Core", isBuiltIn = true)
    )
    showToast("All filters reset")
  }

  val activeFilterCount = filters.activeCount()
  val cardCornerRadius = catalogCornerRadiusDp.coerceIn(10f, 18f).dp
  val gridHeading =
    when {
      filters.genre != "All Genres" -> filters.genre
      filters.region != "All Regions" && filters.language != "All Languages" ->
        "${filters.region} · ${filters.language}"
      filters.region != "All Regions" -> filters.region
      filters.language != "All Languages" -> filters.language
      contentMode != WatchContentMode.WATCH -> "${filters.sort.label} ${contentMode.label}"
      else -> filters.sort.label
    }
  val activeAddonName =
    vodState.watchAddonCatalogs.firstOrNull { it.id == filters.addonCatalogId }?.label
      ?.takeIf { filters.addonCatalogId != "tmdb_core" }
  val gridSubtitleParts =
    buildList {
      add("${visibleItems.size} ${if (visibleItems.size == 1) "title" else "titles"}")
      if (activeAddonName != null) add(activeAddonName)
      if (filters.region != "All Regions" && !gridHeading.contains(filters.region)) add(filters.region)
      if (filters.language != "All Languages" && !gridHeading.contains(filters.language)) add(filters.language)
      if (filters.minRating > 0.0) add("${filters.minRating}+★")
      if (filters.year != "All Years") add(filters.year)
      else if (filters.decade != "All Decades") add(filters.decade)
    }.joinToString(" · ")

  Box(modifier = modifier.fillMaxSize().background(WatchAmoledBg).testTag("watch_screen_root")) {
    // Extended seamless top ambient glow fading smoothly to pure AMOLED #000000 (zero horizontal seam)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(620.dp)
          .background(
            Brush.verticalGradient(
              0.0f to animatedGlowColor.copy(alpha = 0.28f),
              0.24f to animatedGlowColor.copy(alpha = 0.16f),
              0.52f to animatedGlowColor.copy(alpha = 0.06f),
              0.78f to animatedGlowColor.copy(alpha = 0.015f),
              1.0f to WatchAmoledBg,
            )
          )
    )

    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
      contentPadding =
        PaddingValues(
          top = 0.dp,
          bottom = bottomContentPadding.calculateBottomPadding() + 36.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // 1. Header: Bold white cycling "Watch" title (NO dropdown arrow) + circular Search & Profile
      item(key = "watch_header") {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .statusBarsPadding()
              .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { cycleWatchMode() }
                  .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                  .testTag("watch_mode_title_button"),
              contentAlignment = Alignment.CenterStart,
            ) {
              Text(
                text = contentMode.label,
                style = MaterialTheme.typography.displaySmall.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 33.sp,
                  fontWeight = FontWeight.Black,
                  letterSpacing = (-0.15).sp,
                ),
                color = Color.White,
                maxLines = 1,
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = if (searchOpen) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable {
                      searchOpen = !searchOpen
                      if (!searchOpen) searchQuery = ""
                    }
                    .testTag("watch_inline_search_toggle"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = SolarIcons.Linear.Search,
                    contentDescription = "Search Watch catalog",
                    tint = if (searchOpen) Color.Black else Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              Box(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                      Brush.linearGradient(listOf(WatchIosBlue, Color(0xFF5E5CE6)))
                    )
                    .clickable(onClick = onOpenSettings)
                    .testTag("watch_profile_button"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = profileInitial.take(1).uppercase().ifBlank { "V" },
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                  ),
                  color = Color.White,
                )
              }
            }
          }

          AnimatedVisibility(
            visible = searchOpen,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Surface(
              shape = RoundedCornerShape(13.dp),
              color = WatchSurfaceElevated,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(top = 12.dp)
                  .height(44.dp)
                  .testTag("watch_inline_search_input"),
            ) {
              Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Search,
                  contentDescription = null,
                  tint = WatchTextSecondary,
                  modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                  if (searchQuery.isEmpty()) {
                    Text(
                      text = "Search titles, genres, years…",
                      style = MaterialTheme.typography.bodyMedium,
                      color = WatchTextDim,
                    )
                  }
                  BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    cursorBrush = SolidColor(WatchIosBlue),
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
                if (searchQuery.isNotEmpty()) {
                  Box(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { searchQuery = "" },
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Close,
                      contentDescription = "Clear search",
                      tint = Color.White,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 2. Top Row (Above Hero): ONLY "🎲 What to watch?" pill and "All" button
      item(key = "watch_top_action_row") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = WatchSurfaceElevated,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable { showRouletteSheet = true }
                .testTag("watch_roulette_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(text = "🎲", fontSize = 13.sp)
              Text(
                text = "What to watch?",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.5.sp,
                ),
                color = Color.White,
                maxLines = 1,
              )
            }
          }

          val isAllActive =
            contentMode == WatchContentMode.WATCH &&
              activeFilterCount == 0 &&
              filters.sort == WatchSortMode.TRENDING
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isAllActive) Color.White else WatchSurface,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable { resetAllFilters() }
                .testTag("watch_all_reset_button"),
          ) {
            Text(
              text = "All",
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
              ),
              color = if (isAllActive) Color.Black else Color(0xFFD1D1D6),
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            )
          }
        }
      }

      // 3. Auto-Scrolling & Swipeable Sagas Hero Stage (~290.dp tall) with fanned 3-poster deck
      item(key = "watch_sagas_hero_stage") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
          ) {
            Text(
              text = "Sagas & Universes",
              style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp,
              ),
              color = Color.White,
            )
            Text(
              text = "Spotlight",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = WatchTextDim,
            )
          }

          HorizontalPager(
            state = sagaPagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().testTag("watch_saga_pager"),
          ) { page ->
            val saga = sagas[page]
            SagaSpotlightCard(
              saga = saga,
              isChronoOrder = isChronoOrder,
              watchStatuses = vodWatchStatuses,
              imageLoader = imageLoader,
              onToggleOrder = {
                isChronoOrder = !isChronoOrder
                showToast(if (isChronoOrder) "Chronological order" else "Newest first")
              },
              onOpenSaga = { openSagaSheet = saga },
            )
          }

          // Minimal iOS pagination dots underneath (NO universe name tabs below)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            sagas.forEachIndexed { idx, saga ->
              val selected = idx == sagaPagerState.currentPage
              Box(
                modifier =
                  Modifier.padding(horizontal = 3.dp)
                    .height(6.dp)
                    .width(if (selected) 20.dp else 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                      if (selected) saga.dotColor else Color.White.copy(alpha = 0.24f)
                    )
                    .clickable {
                      activeGlowOverride = null
                      scope.launch { sagaPagerState.animateScrollToPage(idx) }
                    },
              )
            }
          }
        }
      }

      // 4. Filter Row (Below Hero): "Trending ▾", "All Genres ▾", and circular universal Funnel icon
      item(key = "watch_filter_row_three") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WatchDropPill(
            label = filters.sort.label,
            active = filters.sort != WatchSortMode.TRENDING,
            showChevron = true,
            badgeCount = 0,
            onClick = { showSortPicker = true },
            testTag = "watch_sort_dropdown",
          )
          WatchDropPill(
            label = filters.genre,
            active = filters.genre != "All Genres",
            showChevron = true,
            badgeCount = 0,
            onClick = { showGenrePicker = true },
            testTag = "watch_genre_dropdown",
          )
          Spacer(Modifier.weight(1f))
          // Compact circular Funnel / Filter icon matching Library style + tiny blue dot when active
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(40.dp)
                .clip(CircleShape)
                .background(if (activeFilterCount > 0) WatchIosBlue.copy(alpha = 0.18f) else WatchSurfaceElevated)
                .clickable { showFiltersSheet = true }
                .testTag("watch_filters_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Filter,
              contentDescription = if (activeFilterCount > 0) "Filters ($activeFilterCount active)" else "Filters",
              tint = if (activeFilterCount > 0) Color(0xFF5EB0FF) else Color.White,
              modifier = Modifier.size(18.dp),
            )
            if (activeFilterCount > 0) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(WatchIosBlue)
              )
            }
          }
        }
      }

      // 5. Visual Themes Horizontal Strip
      item(key = "watch_themes_strip") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
          ) {
            Text(
              text = "Themes",
              style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp,
              ),
              color = Color.White,
            )
            Text(
              text = "Tap to filter",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = WatchTextDim,
            )
          }

          LazyRow(
            modifier = Modifier.iosHorizontalOverscroll(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(WatchCatalogFixtures.THEMES, key = { it.name }, contentType = { "theme_card" }) { theme ->
              val isRegionalTheme =
                theme.filterRegion != "All Regions" || theme.filterLanguage != "All Languages"
              val isSelected =
                if (isRegionalTheme) {
                  filters.region == theme.filterRegion && filters.language == theme.filterLanguage
                } else {
                  filters.genre == theme.filterGenre
                }
              Box(
                modifier =
                  Modifier.size(width = 148.dp, height = 74.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                      Brush.linearGradient(
                        listOf(
                          theme.startColor.copy(alpha = if (isSelected) 1f else 0.90f),
                          theme.endColor.copy(alpha = if (isSelected) 1f else 0.92f),
                        )
                      )
                    )
                    .clickable {
                      val nextFilters =
                        if (isRegionalTheme) {
                          if (isSelected) {
                            filters.copy(region = "All Regions", language = "All Languages")
                          } else {
                            filters.copy(
                              genre = "All Genres",
                              region = theme.filterRegion,
                              language = theme.filterLanguage,
                            )
                          }
                        } else {
                          filters.copy(
                            genre = if (isSelected) "All Genres" else theme.filterGenre,
                            region = "All Regions",
                            language = "All Languages",
                          )
                        }
                      filters = nextFilters
                      activeGlowOverride = if (isSelected) null else theme.glowColor
                      onUpdateDiscoverFilters(mapFiltersToDiscover(nextFilters))
                      showToast(if (isSelected) "All Titles" else theme.name)
                    }
                    .padding(12.dp)
                    .testTag("watch_theme_${theme.name.lowercase().replace(" ", "_").replace("/", "_")}"),
                contentAlignment = Alignment.BottomStart,
              ) {
                if (isSelected) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Check,
                      contentDescription = "Active theme",
                      tint = Color.Black,
                      modifier = Modifier.size(12.dp),
                    )
                  }
                }
                Text(
                  text = theme.name,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                  ),
                  color = Color.White,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // 6. 3-Column Poster Grid Header (heading + live count directly underneath)
      item(key = "watch_grid_header") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = gridHeading,
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
              letterSpacing = (-0.4).sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = gridSubtitleParts,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = WatchTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("watch_grid_count_subtitle"),
          )
        }
      }

      val isLoadingGrid =
        (vodState.isLoadingWatch || vodState.isLoadingDiscoverFilter || vodState.isLoadingWatchAddonCatalog) &&
          visibleItems.isEmpty()

      if (isLoadingGrid) {
        item(key = "watch_grid_loading") {
          Box(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = WatchIosBlue, strokeWidth = 2.5.dp)
          }
        }
      } else if (visibleItems.isEmpty()) {
        item(key = "watch_grid_empty") {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = WatchSurface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "No matching titles",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              Text(
                text = "Try resetting filters or switching addon catalog sources.",
                style = MaterialTheme.typography.bodySmall,
                color = WatchTextSecondary,
              )
            }
          }
        }
      } else {
        val rows = visibleItems.chunked(3)
        items(rows.size, key = { idx -> "watch_poster_row_$idx" }) { rowIdx ->
          val rowItems = rows[rowIdx]
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { item ->
              WatchPosterGridCell(
                item = item,
                isWatched = item.isWatchedIn(vodWatchStatuses),
                cornerRadius = cardCornerRadius,
                imageLoader = imageLoader,
                onClick = { quickDetailItem = item },
                modifier = Modifier.weight(1f),
              )
            }
            repeat((3 - rowItems.size).coerceAtLeast(0)) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    // Subtle floating pill toast matching Library / app convention
    AnimatedVisibility(
      visible = toastText != null,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(240)),
      modifier =
        Modifier.align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 64.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1C1C1E).copy(alpha = 0.94f),
        shadowElevation = 8.dp,
      ) {
        Text(
          text = toastText.orEmpty(),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // Bottom Sheets
    if (showSortPicker) {
      WatchOptionPickerSheet(
        title = "Sort By",
        options = WatchSortMode.entries.map { it.label },
        selected = filters.sort.label,
        onSelect = { sel ->
          val mode = WatchSortMode.entries.firstOrNull { it.label == sel } ?: WatchSortMode.TRENDING
          val next = filters.copy(sort = mode)
          filters = next
          onUpdateDiscoverFilters(mapFiltersToDiscover(next))
          showToast(mode.label)
        },
        onDismiss = { showSortPicker = false },
      )
    }

    if (showGenrePicker) {
      WatchOptionPickerSheet(
        title = "Genres",
        options = WatchCatalogFixtures.GENRES,
        selected = filters.genre,
        onSelect = { sel ->
          val next = filters.copy(genre = sel)
          filters = next
          activeGlowOverride = WatchCatalogFixtures.THEMES.firstOrNull { it.filterGenre == sel }?.glowColor
          onUpdateDiscoverFilters(mapFiltersToDiscover(next))
          showToast(sel)
        },
        onDismiss = { showGenrePicker = false },
      )
    }

    if (showFiltersSheet) {
      WatchFiltersAddonsSheet(
        filters = filters,
        addonOptions = vodState.watchAddonCatalogs,
        onApply = { next, selectedAddon ->
          filters = next
          onUpdateDiscoverFilters(mapFiltersToDiscover(next))
          if (selectedAddon != null) {
            onSelectAddonCatalog(selectedAddon)
          }
          showToast(if (next.activeCount() > 0) "${next.activeCount()} filters applied" else "Showing all")
        },
        onReset = {
          resetAllFilters()
        },
        onDismiss = { showFiltersSheet = false },
      )
    }

    openSagaSheet?.let { saga ->
      WatchSagaSheet(
        saga = saga,
        isChronoOrder = isChronoOrder,
        watchStatuses = vodWatchStatuses,
        imageLoader = imageLoader,
        onToggleOrder = { isChronoOrder = !isChronoOrder },
        onToggleWatched = { entry ->
          val key = vodContentKey(entry.type, entry.imdbId)
          val already = vodWatchStatuses[key] == WatchStatus.COMPLETED
          onSetWatchStatus(
            entry.type,
            entry.imdbId,
            entry.title,
            if (already) null else WatchStatus.COMPLETED,
          )
        },
        onOpenEntry = { entry -> onOpenVodItem(entry.toVodCatalogItem()) },
        onDismiss = { openSagaSheet = null },
      )
    }

    quickDetailItem?.let { item ->
      val key = vodContentKey(item.type, item.id)
      val libItem =
        VodLibraryItem(
          id = item.id,
          type = item.type,
          name = item.name,
          poster = item.poster,
          background = item.background,
          logo = item.logo,
          year = item.year,
          rating = item.rating,
          overview = item.description,
        )
      WatchTitleQuickSheet(
        item = item,
        isInLibrary = key in savedKeys,
        isWatched = vodWatchStatuses[key] == WatchStatus.COMPLETED,
        imageLoader = imageLoader,
        onPlay = { onOpenVodItem(item) },
        onToggleLibrary = {
          onToggleLibrary(libItem)
          showToast(if (key in savedKeys) "Removed from Library" else "Added to Library")
        },
        onToggleWatched = {
          val already = vodWatchStatuses[key] == WatchStatus.COMPLETED
          onSetWatchStatus(item.type, item.id, item.name, if (already) null else WatchStatus.COMPLETED)
          showToast(if (already) "Marked unwatched" else "Marked watched")
        },
        onDismiss = { quickDetailItem = null },
      )
    }

    if (showRouletteSheet) {
      WatchRouletteSheet(
        pool = visibleItems.ifEmpty { rawPool },
        imageLoader = imageLoader,
        onPlayPick = onOpenVodItem,
        onDismiss = { showRouletteSheet = false },
      )
    }
  }
}

@Composable
private fun SagaSpotlightCard(
  saga: WatchSaga,
  isChronoOrder: Boolean,
  watchStatuses: Map<String, WatchStatus>,
  imageLoader: ImageLoader,
  onToggleOrder: () -> Unit,
  onOpenSaga: () -> Unit,
) {
  val ordered =
    remember(saga, isChronoOrder) {
      if (isChronoOrder) saga.items.sortedBy { it.chronoOrder }
      else saga.items.sortedByDescending { it.releaseYear }
    }
  val watchedCount = remember(saga, watchStatuses) { saga.items.count { it.isWatchedIn(watchStatuses) } }
  val pct = ((watchedCount.toFloat() / saga.items.size.coerceAtLeast(1)) * 100f).toInt()
  val d0 = ordered.getOrElse(0) { saga.items.first() }
  val d1 = ordered.getOrElse(1) { d0 }
  val d2 = ordered.getOrElse(2) { d1 }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(290.dp)
        .clip(RoundedCornerShape(26.dp))
        .background(
          Brush.linearGradient(
            listOf(saga.stageStartColor, saga.stageMidColor, saga.stageEndColor)
          )
        )
        .clickable(onClick = onOpenSaga)
        .padding(18.dp)
        .testTag("watch_saga_stage_${saga.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top row: Kicker pill + Order toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(999.dp))
              .background(Color.Black.copy(alpha = 0.36f))
              .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
          Text(
            text = "UNIVERSE · ${saga.items.size} TITLES",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 10.sp,
              letterSpacing = 0.5.sp,
            ),
            color = Color.White.copy(alpha = 0.92f),
          )
        }

        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .background(Color.Black.copy(alpha = 0.44f))
              .clickable(onClick = onToggleOrder)
              .padding(horizontal = 11.dp, vertical = 6.dp)
              .testTag("watch_saga_order_toggle"),
        ) {
          Text(
            text = if (isChronoOrder) "Order: Chrono ⇄" else "Order: Newest ⇄",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
            ),
            color = Color.White,
          )
        }
      }

      // Middle row: Title & Tagline on left + fanned 3-poster deck on right
      Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier.weight(1f).padding(end = 10.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          // Graphic franchise logo image with graceful fallback to stylized text
          var logoLoadFailed by remember(saga.logoUrl) { mutableStateOf(false) }
          if (!logoLoadFailed) {
            AsyncImage(
              model = saga.logoUrl,
              imageLoader = imageLoader,
              contentDescription = saga.name,
              contentScale = ContentScale.Fit,
              alignment = Alignment.CenterStart,
              onError = { logoLoadFailed = true },
              modifier =
                Modifier.fillMaxWidth(0.92f)
                  .height(58.dp)
                  .testTag("watch_saga_logo_${saga.id}"),
            )
          } else {
            Text(
              text = saga.name,
              style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontWeight = FontWeight.Black,
                fontSize = 27.sp,
                letterSpacing = (-0.4).sp,
                lineHeight = 29.sp,
              ),
              color = Color.White,
              maxLines = 2,
            )
          }
          Text(
            text = saga.tagline,
            style = MaterialTheme.typography.bodySmall.copy(
              fontSize = 12.5.sp,
              lineHeight = 16.sp,
            ),
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Fanned 3-poster layered mini-deck
        Box(
          modifier = Modifier.width(134.dp).height(142.dp).padding(bottom = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          FannedPosterCard(
            entry = d1,
            imageLoader = imageLoader,
            modifier =
              Modifier.offset(x = (-22).dp, y = 6.dp)
                .rotate(-11f),
          )
          FannedPosterCard(
            entry = d2,
            imageLoader = imageLoader,
            modifier =
              Modifier.offset(x = 22.dp, y = 6.dp)
                .rotate(11f),
          )
          FannedPosterCard(
            entry = d0,
            imageLoader = imageLoader,
            modifier = Modifier.offset(y = (-2).dp).shadow(14.dp, RoundedCornerShape(12.dp)),
          )
        }
      }

      // Bottom row: Watched progress bar + Open Saga CTA
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "$watchedCount / ${saga.items.size} Watched",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.85f),
          )
          Text(
            text = "$pct%",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(4.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(Color.White.copy(alpha = 0.20f)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth((watchedCount.toFloat() / saga.items.size.coerceAtLeast(1)).coerceIn(0f, 1f))
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isChronoOrder) "Chronological timeline" else "Newest release first",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f),
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.White,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenSaga)
                .testTag("watch_open_saga_cta"),
          ) {
            Text(
              text = "Open Saga",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.Black,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FannedPosterCard(
  entry: WatchSagaEntry,
  imageLoader: ImageLoader,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier.size(width = 76.dp, height = 112.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(Brush.linearGradient(listOf(entry.startColor, entry.endColor))),
  ) {
    AsyncImage(
      model = entry.posterUrl,
      imageLoader = imageLoader,
      contentDescription = entry.title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun WatchDropPill(
  label: String,
  active: Boolean,
  showChevron: Boolean,
  badgeCount: Int,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (active) WatchIosBlue.copy(alpha = 0.18f) else WatchSurfaceElevated,
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(999.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 12.5.sp,
        ),
        color = if (active) Color(0xFF5EB0FF) else Color(0xFFE5E5EA),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (showChevron) {
        Icon(
          imageVector = SolarIcons.Linear.ChevronDown,
          contentDescription = null,
          tint = if (active) Color(0xFF5EB0FF) else WatchTextSecondary,
          modifier = Modifier.size(13.dp),
        )
      }
      if (badgeCount > 0) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(999.dp))
              .background(WatchIosBlue)
              .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
          Text(
            text = badgeCount.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
          )
        }
      }
    }
  }
}

@Composable
private fun WatchPosterGridCell(
  item: VodCatalogItem,
  isWatched: Boolean,
  cornerRadius: androidx.compose.ui.unit.Dp,
  imageLoader: ImageLoader,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.clickable(onClick = onClick).testTag("watch_grid_item_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(2f / 3f)
          .clip(RoundedCornerShape(cornerRadius))
          .background(WatchSurface),
    ) {
      AsyncImage(
        model = item.poster ?: item.background,
        imageLoader = imageLoader,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (isWatched) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(6.dp)
              .size(20.dp)
              .clip(CircleShape)
              .background(WatchIosGreen),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Watched",
            tint = Color.Black,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }

    // Strictly ONE single-line title below each poster (no duplicate text)
    Text(
      text = item.name,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
      ),
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    val metaLine =
      listOfNotNull(
        item.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" },
        item.primaryGenreShort(),
        item.year?.take(4)?.takeIf { it.isNotBlank() },
      ).joinToString(" · ")
    Text(
      text = metaLine,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
      color = WatchTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
