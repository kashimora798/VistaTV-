package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.data.model.Channel
import com.example.data.model.ViewLayoutMode
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.CategoryQuickActionDialog
import com.example.ui.components.ChannelQuickActionDialog
import com.example.ui.components.FeaturedRecentCard
import com.example.ui.components.GridChannelCard
import com.example.ui.components.HdFilterPill
import com.example.ui.components.ListChannelRow
import com.example.ui.components.ListGridSegmentedToggle
import com.example.ui.components.LocalBackdropBlurState
import com.example.ui.components.ProviderChipRow
import com.example.ui.components.ProviderQuickActionDialog
import com.example.ui.components.SolarIcons
import com.example.ui.components.TopHeaderActionButtons
import com.example.ui.components.TopHeaderCircleButton
import com.example.ui.components.TopHeaderProfileButton
import com.example.ui.components.VistaBrandLockup
import com.example.ui.components.backdropBlurSource
import com.example.ui.components.backdropBlurSurface
import com.example.ui.components.blurredBackdrop
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberBackdropBlurState
import com.example.ui.components.rememberSmartScrollHeaderState
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch

@Composable
fun LiveTvScreen(
  uiState: MainUiState,
  bottomContentPadding: PaddingValues,
  onSelectProvider: (String) -> Unit,
  onSelectRawGroup: (String) -> Unit = {},
  onSelectCategory: (String) -> Unit,
  onToggleHdFilter: () -> Unit,
  onLayoutModeChange: (ViewLayoutMode) -> Unit,
  onPlayChannel: (Channel) -> Unit,
  onToggleFavorite: (Channel) -> Unit,
  onHideChannel: (Channel) -> Unit,
  onHideCategory: (String) -> Unit,
  onHideProvider: (String) -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenSourcesSettings: () -> Unit = onOpenSettings,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val activeChannelId = uiState.player.activeChannel?.id
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current

  var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
  var longPressedCategory by remember { mutableStateOf<String?>(null) }
  var longPressedProvider by remember { mutableStateOf<String?>(null) }

  val displayedChannels = uiState.filteredChannels
  val groupedByCategory = uiState.groupedChannels
  val isAllOverview =
    uiState.preferences.viewLayoutMode == ViewLayoutMode.GRID && uiState.selectedCategory == "All"

  val overviewListState = rememberLazyListState()
  val listModeState = rememberLazyListState()
  val gridModeState = rememberLazyGridState()

  val rawScrollProgress by remember(uiState.preferences.viewLayoutMode, isAllOverview) {
    derivedStateOf {
      val (idx, offset) =
        when {
          uiState.preferences.viewLayoutMode == ViewLayoutMode.LIST ->
            listModeState.firstVisibleItemIndex to listModeState.firstVisibleItemScrollOffset
          isAllOverview ->
            overviewListState.firstVisibleItemIndex to overviewListState.firstVisibleItemScrollOffset
          else ->
            gridModeState.firstVisibleItemIndex to gridModeState.firstVisibleItemScrollOffset
        }
      if (idx > 0) 1f else (offset / 220f).coerceIn(0f, 1f)
    }
  }
  val scrollProgress by
    animateFloatAsState(
      targetValue = rawScrollProgress,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "parallaxProgress",
    )
  val headerVisibility =
    rememberSmartScrollHeaderState(
      firstVisibleIndexProvider = {
        when {
          uiState.preferences.viewLayoutMode == ViewLayoutMode.LIST -> listModeState.firstVisibleItemIndex
          isAllOverview -> overviewListState.firstVisibleItemIndex
          else -> gridModeState.firstVisibleItemIndex
        }
      },
      firstVisibleOffsetProvider = {
        when {
          uiState.preferences.viewLayoutMode == ViewLayoutMode.LIST -> listModeState.firstVisibleItemScrollOffset
          isAllOverview -> overviewListState.firstVisibleItemScrollOffset
          else -> gridModeState.firstVisibleItemScrollOffset
        }
      },
    )

  // Half-screen elastic parallax pull-stretch (stretches the screen container space smoothly, never the cards)
  val overscrollStretchPx = remember { Animatable(0f) }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(colors.canvas),
  ) {
    val maxStretchPx = with(density) { (maxHeight * 0.42f).toPx() }
    val stretchFraction = (overscrollStretchPx.value / maxStretchPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val stretchDp = with(density) { (overscrollStretchPx.value * 0.48f).toDp() }

    val parallaxNestedScroll =
      remember(maxStretchPx) {
        object : NestedScrollConnection {
          override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < 0f && overscrollStretchPx.value > 0f && source == NestedScrollSource.UserInput) {
              val consumed = available.y.coerceAtLeast(-overscrollStretchPx.value)
              scope.launch {
                overscrollStretchPx.snapTo((overscrollStretchPx.value + consumed).coerceAtLeast(0f))
              }
              return Offset(0f, consumed)
            }
            return Offset.Zero
          }

          override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
          ): Offset {
            if (available.y > 0f && source == NestedScrollSource.UserInput) {
              val resistance = 0.52f * (1f - (overscrollStretchPx.value / maxStretchPx).coerceIn(0f, 0.85f))
              val target = (overscrollStretchPx.value + available.y * resistance).coerceIn(0f, maxStretchPx)
              scope.launch { overscrollStretchPx.snapTo(target) }
              return Offset(0f, available.y)
            }
            return Offset.Zero
          }

          override suspend fun onPreFling(available: Velocity): Velocity {
            if (overscrollStretchPx.value > 0f) {
              overscrollStretchPx.animateTo(
                targetValue = 0f,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                  ),
              )
            }
            return Velocity.Zero
          }

          override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (overscrollStretchPx.value > 0f) {
              overscrollStretchPx.animateTo(
                targetValue = 0f,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                  ),
              )
            }
            return Velocity.Zero
          }
        }
      }

    val headerBlurState = rememberBackdropBlurState()
    val hasPopupOpen =
      longPressedChannel != null || longPressedCategory != null || longPressedProvider != null

    Box(modifier = Modifier.fillMaxSize().blurredBackdrop(hasPopupOpen)) {
    Box(modifier = Modifier.fillMaxSize().backdropBlurSource(headerBlurState)) {
      if (colors.useGradientBackground) {
        // Subtle ambient tint fading cleanly into neutral matte charcoal/black
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(440.dp + stretchDp)
              .graphicsLayer {
                translationY = -scrollProgress * 85f
                alpha = 1f - (scrollProgress * 0.35f)
              }
              .background(
                Brush.verticalGradient(
                  0.0f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                  0.32f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.06f else 0.05f),
                  0.70f to Color.Transparent,
                  1.0f to Color.Transparent,
                )
              )
        )
      }
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .nestedScroll(parallaxNestedScroll),
    ) {
      // Screen-stretch spacer for half-screen parallax without distorting channel cards
      if (stretchDp > 0.dp) {
        Spacer(Modifier.height(stretchDp * 0.55f))
      }

      // Clean Parallax Header Row (hides on scroll down; returns on scroll to top)
      AnimatedVisibility(
        visible = headerVisibility.showLogo,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .graphicsLayer {
                translationY = (-scrollProgress * 18f) + (stretchFraction * 20f)
                val scale = 1f - (scrollProgress * 0.05f) + (stretchFraction * 0.04f)
                scaleX = scale
                scaleY = scale
              },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Live TV",
            style = MaterialTheme.typography.displaySmall.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontSize = 30.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = (-0.2).sp,
            ),
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag("live_tv_title"),
          )

          CompositionLocalProvider(LocalBackdropBlurState provides headerBlurState) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              HdFilterPill(
                selected = uiState.hdOnlyFilter,
                onClick = onToggleHdFilter,
              )
              val favSelected = uiState.selectedCategory == "Favorites"
              val favTintBg =
                when {
                  favSelected -> colors.accentBlue.copy(alpha = 0.36f)
                  colors.isDark -> Color.White.copy(alpha = 0.14f)
                  else -> Color.Black.copy(alpha = 0.08f)
                }
              IconButton(
                onClick = {
                  val nextCat = if (favSelected) "All" else "Favorites"
                  onSelectCategory(nextCat)
                },
                modifier = Modifier.testTag("header_favorites_button"),
              ) {
                Box(
                  modifier =
                    Modifier.size(32.dp)
                      .clip(CircleShape)
                      .backdropBlurSurface(blurRadius = 26.dp)
                      .background(favTintBg),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector =
                      if (favSelected) SolarIcons.Bold.Star
                      else SolarIcons.Linear.Star,
                    contentDescription = "Filter Starred Channels",
                    tint =
                      if (favSelected) (if (colors.isDark) Color.White else colors.accentBlue)
                      else colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              ListGridSegmentedToggle(
                mode = uiState.preferences.viewLayoutMode,
                onModeChange = onLayoutModeChange,
              )
              TopHeaderCircleButton(
                icon = SolarIcons.Linear.Search,
                contentDescription = "Search",
                onClick = onOpenSearch,
                testTag = "header_search_button",
              )
              TopHeaderProfileButton(
                onClick = onOpenSettings,
              )
            }
          }
        }
      }

      // Apple-style interactive search trigger pill
      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
              translationY = (-scrollProgress * 8f) + (stretchFraction * 12f)
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenSearch)
            .testTag("home_search_bar"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.buttonBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Search,
            contentDescription = "Search channels",
            tint = colors.textTertiary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text =
              if (uiState.hdOnlyFilter) "Search HD channels…"
              else "Search channels, categories, or numbers…",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(10.dp + stretchDp * 0.25f))

      // Provider Selector Tabs
      if (uiState.providers.size > 1) {
        ProviderChipRow(
          providers = uiState.providers,
          selectedProvider = uiState.selectedProvider,
          onSelectProvider = onSelectProvider,
          onLongPressProvider = { provider -> longPressedProvider = provider },
        )
        Spacer(Modifier.height(8.dp))
      }

      // Country / Raw Group Tabs when Smart Auto-Categorization is active across multiple groups
      if (uiState.preferences.smartAutoCategorization && uiState.rawGroups.size > 2) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.iosHorizontalOverscroll().testTag("raw_group_chip_row"),
        ) {
          items(uiState.rawGroups, key = { "raw_group_$it" }, contentType = { "group_chip" }) { group ->
            val selected = group == uiState.selectedRawGroup
            Surface(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable { onSelectRawGroup(group) }
                  .testTag("raw_group_chip_$group"),
              shape = RoundedCornerShape(999.dp),
              color = if (selected) colors.accentBlue.copy(alpha = 0.20f) else colors.pillInactiveBg,
              border =
                BorderStroke(
                  width = 1.dp,
                  color = if (selected) colors.accentBlue else colors.buttonBorder,
                ),
            ) {
              Text(
                text = if (group == "All") "All Groups" else group,
                style =
                  MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  ),
                color = if (selected) colors.accentBlue else colors.pillInactiveFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }
        Spacer(Modifier.height(8.dp))
      }

      // Category Tabs filtered for the selected provider and group
      if (uiState.channels.isNotEmpty()) {
        CategoryChipRow(
          categories = uiState.categories,
          selectedCategory = uiState.selectedCategory,
          totalChannelCount =
            if (uiState.hdOnlyFilter) displayedChannels.size else uiState.visibleChannels.size,
          onSelectCategory = onSelectCategory,
          onLongPressCategory = { category -> longPressedCategory = category },
        )
        Spacer(Modifier.height(8.dp))
      }

      if (displayedChannels.isEmpty()) {
        EmptyChannelPlaceholder(
          hasAnySources = uiState.channels.isNotEmpty(),
          selectedCategory = uiState.selectedCategory,
          hdOnly = uiState.hdOnlyFilter,
          onOpenSettings = onOpenSourcesSettings,
          onShowAll = {
            if (uiState.hdOnlyFilter) onToggleHdFilter()
            onSelectCategory("All")
          },
        )
      } else {
        when {
          uiState.preferences.viewLayoutMode == ViewLayoutMode.LIST -> {
            LazyColumn(
              state = listModeState,
              modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
              contentPadding =
                PaddingValues(
                  start = 16.dp,
                  end = 16.dp,
                  top = 4.dp,
                  bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(
                items = displayedChannels,
                key = { it.id },
                contentType = { "list_channel" },
              ) { channel ->
                ListChannelRow(
                  channel = channel,
                  isPlaying = channel.id == activeChannelId,
                  onClick = { onPlayChannel(channel) },
                  onToggleFavorite = { onToggleFavorite(channel) },
                  onLongClick = { longPressedChannel = channel },
                )
              }
            }
          }
          isAllOverview -> {
            LazyColumn(
              state = overviewListState,
              modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
              contentPadding =
                PaddingValues(
                  top = 6.dp,
                  bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
              verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              if (uiState.recentlyWatched.isNotEmpty()) {
                item(key = "recently_watched", contentType = "recent_rail") {
                  SectionHeader(
                    title = "Recently Watched",
                    count = uiState.recentlyWatched.size,
                    onSeeAll = { onSelectCategory("Recent") },
                  )
                  Spacer(Modifier.height(10.dp))
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    items(
                      items = uiState.recentlyWatched,
                      key = { "recent_${it.id}" },
                      contentType = { "recent_card" },
                    ) { channel ->
                      FeaturedRecentCard(
                        channel = channel,
                        isPlaying = channel.id == activeChannelId,
                        onClick = { onPlayChannel(channel) },
                        onLongClick = { longPressedChannel = channel },
                      )
                    }
                  }
                }
              }

              if (uiState.favorites.isNotEmpty()) {
                item(key = "favorites_rail", contentType = "category_rail") {
                  SectionHeader(
                    title = "Favorites",
                    count = uiState.favorites.size,
                    onSeeAll = { onSelectCategory("Favorites") },
                  )
                  Spacer(Modifier.height(10.dp))
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    items(
                      items = uiState.favorites.take(30),
                      key = { "fav_${it.id}" },
                      contentType = { "grid_card" },
                    ) { channel ->
                      GridChannelCard(
                        channel = channel,
                        isPlaying = channel.id == activeChannelId,
                        onClick = { onPlayChannel(channel) },
                        onLongClick = { longPressedChannel = channel },
                        modifier = Modifier.width(176.dp),
                      )
                    }
                  }
                }
              }

              groupedByCategory.forEach { (categoryName, categoryChannels) ->
                item(key = "cat_$categoryName", contentType = "category_rail") {
                  SectionHeader(
                    title = categoryName,
                    count = categoryChannels.size,
                    onSeeAll = { onSelectCategory(categoryName) },
                    onLongPress = { longPressedCategory = categoryName },
                  )
                  Spacer(Modifier.height(10.dp))
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    items(
                      items = categoryChannels.take(30),
                      key = { "grid_${categoryName}_${it.id}" },
                      contentType = { "grid_card" },
                    ) { channel ->
                      GridChannelCard(
                        channel = channel,
                        isPlaying = channel.id == activeChannelId,
                        onClick = { onPlayChannel(channel) },
                        onLongClick = { longPressedChannel = channel },
                        modifier = Modifier.width(176.dp),
                      )
                    }
                  }
                }
              }
            }
          }
          else -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
              val categoryGridColumns =
                if (maxWidth < 600.dp) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 166.dp)
              LazyVerticalGrid(
                state = gridModeState,
                columns = categoryGridColumns,
                modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
                contentPadding =
                  PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                  ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = { "grid_header" }) {
                  Text(
                    text = "${uiState.selectedCategory} • ${displayedChannels.size} channels",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 4.dp),
                  )
                }
                items(
                  items = displayedChannels,
                  key = { it.id },
                  contentType = { "grid_card" },
                ) { channel ->
                  GridChannelCard(
                    channel = channel,
                    isPlaying = channel.id == activeChannelId,
                    onClick = { onPlayChannel(channel) },
                    onLongClick = { longPressedChannel = channel },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
      }
    }

    // Floating compact Search & Profile buttons on slight upscroll (logo remains hidden until at top)
    CompositionLocalProvider(LocalBackdropBlurState provides headerBlurState) {
      AnimatedVisibility(
        visible = !headerVisibility.showLogo && headerVisibility.showActions,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier =
          Modifier.align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(top = 8.dp, end = 10.dp),
      ) {
        TopHeaderActionButtons(
          onOpenSearch = onOpenSearch,
          onOpenSettings = onOpenSettings,
        )
      }
    }
    }

    longPressedChannel?.let { ch ->
      ChannelQuickActionDialog(
        channel = ch,
        onPlayChannel = { onPlayChannel(ch) },
        onToggleFavorite = { onToggleFavorite(ch) },
        onHideChannel = { onHideChannel(ch) },
        onDismiss = { longPressedChannel = null },
      )
    }

    longPressedCategory?.let { cat ->
      CategoryQuickActionDialog(
        category = cat,
        onHideCategory = { onHideCategory(cat) },
        onDismiss = { longPressedCategory = null },
      )
    }

    longPressedProvider?.let { prov ->
      ProviderQuickActionDialog(
        provider = prov,
        onHideProvider = { onHideProvider(prov) },
        onDismiss = { longPressedProvider = null },
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionHeader(
  title: String,
  count: Int,
  onSeeAll: () -> Unit,
  onLongPress: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp)
        .then(
          if (onLongPress != null) {
            Modifier.combinedClickable(onClick = onSeeAll, onLongClick = onLongPress)
          } else {
            Modifier
          }
        ),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = colors.textPrimary,
      )
      Text(
        text = "$count",
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = colors.textTertiary,
      )
    }
    Row(
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(999.dp))
          .clickable(onClick = onSeeAll)
          .padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "See All",
        style = MaterialTheme.typography.labelLarge,
        color = colors.textSecondary,
      )
      Icon(
        imageVector = SolarIcons.Linear.ChevronRight,
        contentDescription = "See all $title",
        tint = colors.textSecondary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun EmptyChannelPlaceholder(
  hasAnySources: Boolean,
  selectedCategory: String,
  hdOnly: Boolean,
  onOpenSettings: () -> Unit,
  onShowAll: () -> Unit,
) {
  val colors = NovaTheme.colors
  val action = if (!hasAnySources) onOpenSettings else onShowAll
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .clickable(onClick = action)
          .testTag("empty_sources_action_card"),
      shape = RoundedCornerShape(24.dp),
      color = colors.surfaceCard,
      border =
        BorderStroke(
          1.dp,
          if (!hasAnySources) colors.accentBlue.copy(alpha = 0.55f) else colors.buttonBorder,
        ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(64.dp)
              .clip(CircleShape)
              .background(
                if (!hasAnySources) colors.accentBlue.copy(alpha = 0.16f)
                else colors.surfaceElevated
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector =
              when {
                !hasAnySources -> SolarIcons.Linear.Settings
                selectedCategory == "Favorites" -> SolarIcons.Linear.Star
                else -> SolarIcons.Linear.Tv
              },
            contentDescription = null,
            tint = if (!hasAnySources) colors.accentBlue else colors.textSecondary,
            modifier = Modifier.size(30.dp),
          )
        }
        Text(
          text =
            when {
              !hasAnySources -> "Add M3U Playlist or Stremio Addon"
              hdOnly -> "No HD Channels in $selectedCategory"
              selectedCategory == "Favorites" -> "No Starred Channels Yet"
              selectedCategory == "Recent" -> "No Recently Watched Channels"
              else -> "No Channels in $selectedCategory"
            },
          style = MaterialTheme.typography.titleLarge,
          color = colors.textPrimary,
        )
        Text(
          text =
            when {
              !hasAnySources ->
                "Tap here to open Addon & M3U Sources and connect CNCVerse / Stremio or paste an M3U manifest URL."
              selectedCategory == "Favorites" ->
                "Long-press any channel card or tap the Star button in the player to save it here."
              else -> "Try switching providers, clearing HD filter, or configuring sources in Settings."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Surface(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = action)
              .testTag("empty_state_cta_button"),
          shape = RoundedCornerShape(999.dp),
          color = if (!hasAnySources) colors.accentBlue else colors.pillActiveBg,
        ) {
          Text(
            text = if (!hasAnySources) "Open Addon & M3U Sources" else "Browse All Channels",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (!hasAnySources) contrastingOnColor(colors.accentBlue) else colors.pillActiveFg,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
          )
        }
      }
    }
  }
}
