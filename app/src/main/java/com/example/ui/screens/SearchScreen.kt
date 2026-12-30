package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey
import com.example.data.model.Channel
import com.example.data.model.effectiveCategory
import com.example.ui.components.ChannelQuickActionDialog
import com.example.ui.components.ListChannelRow
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VodWatchStatusDialog
import com.example.ui.components.animateParallaxProgress
import com.example.ui.components.blurredBackdrop
import com.example.ui.components.horizontalDepthScale
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberElasticParallaxState
import com.example.ui.theme.NovaTheme
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.SearchFilterTab
import com.example.ui.viewmodel.VodUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  uiState: MainUiState,
  bottomContentPadding: PaddingValues,
  onQueryChange: (String) -> Unit,
  onSubmitQuery: (String) -> Unit,
  onSelectCategoryAndJump: (String) -> Unit,
  onPlayChannel: (Channel) -> Unit,
  onToggleFavorite: (Channel) -> Unit,
  onHideChannel: (Channel) -> Unit,
  vodState: VodUiState = VodUiState(),
  onSearchFilterChange: (SearchFilterTab) -> Unit = {},
  onSearchVod: (String) -> Unit = {},
  onOpenVodItem: (VodCatalogItem) -> Unit = {},
  onToggleLibrary: (VodLibraryItem) -> Unit = {},
  onEnsureInLibrary: (VodLibraryItem) -> Unit = {},
  onSetWatchStatus: (type: String, id: String, title: String, WatchStatus?) -> Unit = { _, _, _, _ -> },
  onRemoveRecentSearch: (String) -> Unit = {},
  onClearAllRecentSearches: () -> Unit = {},
  onOpenCastMember: (VodCastMember) -> Unit = {},
  onOpenEntity: (TmdbProductionEntity) -> Unit = {},
  catalogCornerRadiusDp: Float = 14f,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val activeChannelId = uiState.player.activeChannel?.id

  // Synchronous local text state prevents Compose TextField cursor from jumping backwards
  // while filtering large channel lists asynchronously.
  var queryText by rememberSaveable { mutableStateOf(uiState.searchQuery) }
  var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
  var longPressedVod by remember { mutableStateOf<VodCatalogItem?>(null) }

  LaunchedEffect(queryText) {
    delay(90L)
    if (queryText != uiState.searchQuery) {
      onQueryChange(queryText)
    }
    onSearchVod(queryText)
  }

  val results by
    produceState(
      initialValue = emptyList(),
      key1 = uiState.channels,
      key2 = queryText,
    ) {
      val q = queryText.trim()
      value =
        if (q.isBlank()) {
          emptyList()
        } else {
          withContext(Dispatchers.Default) {
            uiState.channels.filter { ch ->
              ch.name.contains(q, ignoreCase = true) ||
                ch.originalName.contains(q, ignoreCase = true) ||
                ch.groupTitle.contains(q, ignoreCase = true) ||
                ch.originalGroup.contains(q, ignoreCase = true) ||
                (ch.subCategory?.contains(q, ignoreCase = true) == true) ||
                (ch.providerTag?.contains(q, ignoreCase = true) == true) ||
                ch.currentProgramTitle.contains(q, ignoreCase = true) ||
                ch.number.toString().contains(q)
            }
          }
        }
    }

  val smartAuto = uiState.preferences.smartAutoCategorization
  val categorySummaries =
    remember(uiState.channels, smartAuto) {
      uiState.channels
        .groupBy { it.effectiveCategory(smartAuto) }
        .mapValues { it.value.size }
        .toList()
        .sortedByDescending { it.second }
    }

  val hideKeyboard: () -> Unit = {
    keyboardController?.hide()
    focusManager.clearFocus()
  }

  val listState = rememberLazyListState()
  val rawScrollProgress by remember {
    derivedStateOf {
      val idx = listState.firstVisibleItemIndex
      val offset = listState.firstVisibleItemScrollOffset
      if (idx > 0) 1f else (offset / 180f).coerceIn(0f, 1f)
    }
  }
  val scrollProgress by animateParallaxProgress(rawScrollProgress)

  val savedKeys =
    remember(uiState.preferences.libraryItems) {
      uiState.preferences.libraryItems.map { "${it.type}_${it.id}" }.toSet()
    }
  val hasPopupOpen = longPressedChannel != null || longPressedVod != null

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(colors.canvas),
  ) {
    val parallax = rememberElasticParallaxState(maxHeight)

    Box(modifier = Modifier.fillMaxSize().blurredBackdrop(hasPopupOpen)) {
    if (colors.useGradientBackground) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(420.dp + parallax.stretchDp)
            .graphicsLayer {
              translationY = -scrollProgress * 75f
              alpha = 1f - (scrollProgress * 0.35f)
            }
            .background(
              Brush.verticalGradient(
                0.0f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.15f else 0.12f),
                0.32f to colors.gradientAccent.copy(alpha = if (colors.isDark) 0.06f else 0.04f),
                0.70f to Color.Transparent,
                1.0f to Color.Transparent,
              )
            )
      )
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .nestedScroll(parallax.nestedScrollConnection),
    ) {
      if (parallax.stretchDp > 0.dp) {
        Spacer(Modifier.height(parallax.stretchDp * 0.55f))
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .graphicsLayer {
              translationY = (-scrollProgress * 14f) + (parallax.stretchFraction * 16f)
            },
      ) {
        Text(
          text = "Search",
          style = MaterialTheme.typography.displaySmall,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = queryText,
          onValueChange = { queryText = it },
          placeholder = {
            Text(
              text = "Movies, series, anime, or live channels…",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textTertiary,
            )
          },
          leadingIcon = {
            IconButton(
              onClick = {
                onSubmitQuery(queryText)
                onSearchVod(queryText)
                hideKeyboard()
              },
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Search,
                contentDescription = "Search",
                tint = colors.textSecondary,
              )
            }
          },
          trailingIcon = {
            if (queryText.isNotEmpty()) {
              IconButton(
                onClick = {
                  queryText = ""
                  onQueryChange("")
                  onSearchVod("")
                  hideKeyboard()
                },
                modifier = Modifier.testTag("clear_search_button"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Close,
                  contentDescription = "Clear search",
                  tint = colors.textSecondary,
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = colors.surfaceCard,
              unfocusedContainerColor = colors.surfaceCard,
              focusedBorderColor = colors.accentBlue,
              unfocusedBorderColor = colors.buttonBorder,
              focusedTextColor = colors.textPrimary,
              unfocusedTextColor = colors.textPrimary,
              cursorColor = colors.accentBlue,
            ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions =
            KeyboardActions(
              onSearch = {
                onSubmitQuery(queryText)
                onSearchVod(queryText)
                hideKeyboard()
              }
            ),
          modifier = Modifier.fillMaxWidth().testTag("search_input_field"),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
          modifier = Modifier.iosHorizontalOverscroll(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(SearchFilterTab.entries, key = { it.name }, contentType = { "search_tab" }) { tab ->
            val selected = vodState.searchFilter == tab
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (selected) colors.pillActiveBg else colors.pillInactiveBg,
              border = if (selected) null else BorderStroke(0.8.dp, colors.buttonBorder),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable { onSearchFilterChange(tab) }
                  .testTag("search_filter_${tab.name.lowercase()}"),
            ) {
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
              )
            }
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
            top = 6.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
      if (queryText.isBlank()) {
        if (uiState.recentSearches.isNotEmpty()) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Recent Searches",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
              )
              TextButton(
                onClick = onClearAllRecentSearches,
                modifier = Modifier.testTag("clear_all_recent_searches"),
              ) {
                Text(
                  text = "Clear All",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = colors.accentBlue,
                )
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              uiState.recentSearches.forEach { term ->
                Surface(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        queryText = term
                        onQueryChange(term)
                        onSearchVod(term)
                        hideKeyboard()
                      },
                  shape = RoundedCornerShape(999.dp),
                  color = colors.surfaceCard,
                  border = BorderStroke(1.dp, colors.buttonBorder),
                ) {
                  Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.History,
                      contentDescription = null,
                      tint = colors.textTertiary,
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = term,
                      style = MaterialTheme.typography.labelLarge,
                      color = colors.textPrimary,
                    )
                    IconButton(
                      onClick = { onRemoveRecentSearch(term) },
                      modifier = Modifier.testTag("remove_recent_$term"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Close,
                        contentDescription = "Remove $term from recent searches",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(14.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        item {
          Spacer(Modifier.height(6.dp))
          Text(
            text = "Browse Categories",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(bottom = 8.dp),
          )
          FlowRow(
            maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            categorySummaries.forEach { (category, count) ->
              Surface(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                      hideKeyboard()
                      onSelectCategoryAndJump(category)
                    },
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.buttonBorder),
              ) {
                Column(modifier = Modifier.padding(14.dp)) {
                  Text(
                    text = category,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = "$count channels",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
              }
            }
          }
        }
      } else {
        val showMovies =
          vodState.searchFilter == SearchFilterTab.ALL || vodState.searchFilter == SearchFilterTab.MOVIES
        val showSeries =
          vodState.searchFilter == SearchFilterTab.ALL || vodState.searchFilter == SearchFilterTab.SERIES
        val showLive =
          vodState.searchFilter == SearchFilterTab.ALL || vodState.searchFilter == SearchFilterTab.LIVE_TV
        val movies = if (showMovies) vodState.movieSearchResults else emptyList()
        val series = if (showSeries) vodState.seriesSearchResults else emptyList()
        val live = if (showLive) results else emptyList()

        if ((showMovies || showSeries) && vodState.isSearchingVod) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(color = colors.accentBlue, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(
                text = "Searching Movies & Series…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
        }

        if (movies.isNotEmpty()) {
          item {
            val rowState = rememberLazyListState()
            Text(
              text = "Movies (${movies.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
            LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(movies, key = { "sm_${it.id}" }) { movie ->
                val itemKey = "sm_${movie.id}"
                VodPosterCard(
                  item = movie,
                  imageLoader = imageLoader,
                  width = 122.dp,
                  cornerRadiusDp = catalogCornerRadiusDp,
                  watchStatus = uiState.preferences.vodWatchStatuses[vodContentKey(movie.type, movie.id)],
                  onClick = {
                    hideKeyboard()
                    onSubmitQuery(queryText)
                    onOpenVodItem(movie)
                  },
                  onLongClick = { longPressedVod = movie },
                  modifier = Modifier.horizontalDepthScale(rowState, itemKey),
                )
              }
            }
          }
        }

        if (series.isNotEmpty()) {
          item {
            val rowState = rememberLazyListState()
            Text(
              text = "Series (${series.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(series, key = { "ss_${it.id}" }) { show ->
                val itemKey = "ss_${show.id}"
                VodPosterCard(
                  item = show,
                  imageLoader = imageLoader,
                  width = 122.dp,
                  cornerRadiusDp = catalogCornerRadiusDp,
                  watchStatus = uiState.preferences.vodWatchStatuses[vodContentKey(show.type, show.id)],
                  onClick = {
                    hideKeyboard()
                    onSubmitQuery(queryText)
                    onOpenVodItem(show)
                  },
                  onLongClick = { longPressedVod = show },
                  modifier = Modifier.horizontalDepthScale(rowState, itemKey),
                )
              }
            }
          }
        }

        val showDiscoveryEntities = vodState.searchFilter == SearchFilterTab.ALL
        if (showDiscoveryEntities && vodState.actorSearchResults.isNotEmpty()) {
          item {
            Text(
              text = "Actors (${vodState.actorSearchResults.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(vodState.actorSearchResults, key = { "sa_${it.name}" }) { actor ->
                CastAvatarCard(
                  member = actor,
                  imageLoader = imageLoader,
                  onClick = {
                    hideKeyboard()
                    onSubmitQuery(queryText)
                    onOpenCastMember(actor)
                  },
                )
              }
            }
          }
        }

        if (showDiscoveryEntities && vodState.companySearchResults.isNotEmpty()) {
          item {
            Text(
              text = "Production Houses (${vodState.companySearchResults.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(vodState.companySearchResults, key = { "sc_${it.id}" }) { company ->
                SearchEntityCard(
                  entity = company,
                  imageLoader = imageLoader,
                  onClick = {
                    hideKeyboard()
                    onSubmitQuery(queryText)
                    onOpenEntity(company)
                  },
                )
              }
            }
          }
        }

        if (showDiscoveryEntities && vodState.platformSearchResults.isNotEmpty()) {
          item {
            Text(
              text = "Streaming Platforms (${vodState.platformSearchResults.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(vodState.platformSearchResults, key = { "sp_${it.id}_${it.name}" }) { platform ->
                SearchEntityCard(
                  entity = platform,
                  imageLoader = imageLoader,
                  onClick = {
                    hideKeyboard()
                    onSubmitQuery(queryText)
                    onOpenEntity(platform)
                  },
                )
              }
            }
          }
        }

        if (live.isNotEmpty()) {
          item {
            Text(
              text = "Live TV (${live.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
              modifier = Modifier.padding(top = 8.dp),
            )
          }
          items(live, key = { "search_${it.id}" }, contentType = { "search_row" }) { channel ->
            ListChannelRow(
              channel = channel,
              isPlaying = channel.id == activeChannelId,
              onClick = {
                hideKeyboard()
                onSubmitQuery(queryText)
                onPlayChannel(channel)
              },
              onToggleFavorite = { onToggleFavorite(channel) },
              onLongClick = { longPressedChannel = channel },
            )
          }
        }

        if (
          !vodState.isSearchingVod &&
            movies.isEmpty() &&
            series.isEmpty() &&
            live.isEmpty() &&
            (!showDiscoveryEntities ||
              (vodState.actorSearchResults.isEmpty() &&
                vodState.companySearchResults.isEmpty() &&
                vodState.platformSearchResults.isEmpty()))
        ) {
          item {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "No matches for \"$queryText\"",
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.textPrimary,
                )
                Text(
                  text =
                    vodState.searchError
                      ?: "Try another title, channel number, or switch filter.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.textSecondary,
                )
              }
            }
          }
        }
      }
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

    longPressedVod?.let { vod ->
      val libItem =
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
      VodWatchStatusDialog(
        title = vod.name,
        subtitle = listOfNotNull(vod.year, vod.type.replaceFirstChar { it.uppercase() }).joinToString(" · "),
        posterUrl = vod.poster ?: vod.background,
        yearLabel = vod.year,
        imageLoader = imageLoader,
        isInLibrary = "${vod.type}_${vod.id}" in savedKeys,
        currentStatus = uiState.preferences.vodWatchStatuses[vodContentKey(vod.type, vod.id)],
        onEnsureInLibrary = { onEnsureInLibrary(libItem) },
        onToggleLibrary = { onToggleLibrary(libItem) },
        onSelectStatus = { status ->
          onSetWatchStatus(vod.type, vod.id, vod.name, status)
        },
        onOpenDetails = { onOpenVodItem(vod) },
        onDismiss = { longPressedVod = null },
      )
    }
  }
}

@Composable
private fun SearchEntityCard(
  entity: TmdbProductionEntity,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = colors.surfaceCard,
    border = BorderStroke(0.85.dp, colors.hairline),
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("search_entity_${entity.pinnedRowId()}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (!entity.logoUrl.isNullOrBlank()) Color(0xFFF3F4F6) else colors.surfaceElevated,
        modifier = Modifier.size(width = 52.dp, height = 36.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(5.dp)) {
          if (!entity.logoUrl.isNullOrBlank()) {
            AsyncImage(
              model = entity.logoUrl,
              imageLoader = imageLoader,
              contentDescription = entity.name,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Text(
              text = entity.name.take(2).uppercase(),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
            )
          }
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = entity.name,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = entity.kind.label,
          style = MaterialTheme.typography.labelSmall,
          color = colors.textSecondary,
          maxLines = 1,
        )
      }
    }
  }
}

