package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey
import com.example.data.model.CatalogSizeOption
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.blurredBackdrop
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.NovaTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
  libraryItems: List<VodLibraryItem>,
  bottomContentPadding: PaddingValues,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenVodItem: (VodCatalogItem) -> Unit,
  onRemoveLibraryItem: (String, String) -> Unit,
  vodWatchStatuses: Map<String, WatchStatus> = emptyMap(),
  onSetWatchStatus: (type: String, id: String, title: String, WatchStatus?) -> Unit = { _, _, _, _ -> },
  onEnsureInLibrary: (VodLibraryItem) -> Unit = {},
  onToggleFavoriteItem: (VodLibraryItem) -> Unit = {},
  continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
  downloadItems: List<VodDownloadItem> = emptyList(),
  onResumeContinueWatching: (ContinueWatchingItem) -> Unit = {},
  onRemoveContinueWatching: (ContinueWatchingItem) -> Unit = {},
  onPlayDownload: (VodDownloadItem) -> Unit = {},
  onRemoveDownload: (String) -> Unit = {},
  catalogSize: CatalogSizeOption = CatalogSizeOption.MID,
  catalogSizeFraction: Float = catalogSize.sliderFraction,
  catalogCornerRadiusDp: Float = 16f,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val cardCornerRadius = catalogCornerRadiusDp.coerceIn(0f, 26f)
  val clampedSizeFraction = catalogSizeFraction.coerceIn(0f, 1f)
  val targetPosterWidthDp = CatalogSizeOption.posterWidthForFraction(clampedSizeFraction)
  val cwCardWidthDp = CatalogSizeOption.landscapeWidthForFraction(clampedSizeFraction)
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val listState = rememberLazyListState()

  var activePrimaryTab by rememberSaveable { mutableStateOf(LibraryPrimaryTab.LIST) }
  var activeStatusTab by rememberSaveable { mutableStateOf(LibraryStatusTab.ALL) }
  var isGridView by rememberSaveable { mutableStateOf(true) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var sortMode by rememberSaveable { mutableStateOf(LibrarySortMode.RECENT) }
  var selectedEntryKey by remember { mutableStateOf<String?>(null) }
  val cycleSortMode: () -> Unit = {
    val modes = LibrarySortMode.entries
    sortMode = modes[(sortMode.ordinal + 1) % modes.size]
  }

  val amoledBg = if (colors.isDark) Color.Black else colors.canvas
  val glassBg =
    if (colors.isDark) Color(0xFF141418).copy(alpha = 0.86f)
    else colors.surfaceCard.copy(alpha = 0.94f)
  val glassBorder =
    if (colors.isDark) Color.White.copy(alpha = 0.10f)
    else colors.hairline

  val continueByKey =
    remember(continueWatchingItems) {
      continueWatchingItems.associateBy { vodContentKey(it.type, it.id) }
    }
  val libraryByKey =
    remember(libraryItems) {
      libraryItems.associateBy { vodContentKey(it.type, it.id) }
    }
  val downloadedKeys =
    remember(downloadItems) {
      downloadItems.mapTo(mutableSetOf()) { vodContentKey(it.type, it.metaId) }
    }

  val listEntries =
    remember(libraryItems, continueByKey, downloadedKeys, vodWatchStatuses) {
      libraryItems.map { saved ->
        val key = vodContentKey(saved.type, saved.id)
        val cw = continueByKey[key]
        val status = vodWatchStatuses[key]
        val progress =
          when {
            status == WatchStatus.COMPLETED -> 1f
            cw != null -> cw.progressFraction.coerceIn(0f, 1f)
            else -> 0f
          }
        LibraryEntry(
          key = "list_$key",
          id = saved.id,
          type = saved.type,
          title = saved.name,
          posterUrl = saved.poster ?: cw?.poster,
          backgroundUrl = saved.background ?: cw?.background,
          logoUrl = saved.logo,
          year = saved.year,
          rating = saved.rating?.toDoubleOrNull(),
          ratingLabel = saved.rating?.takeIf { it.isNotBlank() },
          overview = saved.overview,
          status = status,
          progressFraction = progress,
          episodeTag = formatEpisodeTag(cw, status),
          isFavorite = saved.isFavorite,
          isDownloaded = key in downloadedKeys,
          inLibrary = true,
          inHistory = cw != null || status == WatchStatus.COMPLETED || status == WatchStatus.WATCHING,
          addedAtMs = saved.addedAtMs,
          libraryItem = saved,
          continueItem = cw,
        )
      }
    }

  val downloadEntries =
    remember(downloadItems, libraryByKey, continueByKey, vodWatchStatuses) {
      downloadItems.map { dl ->
        val key = vodContentKey(dl.type, dl.metaId)
        val saved = libraryByKey[key]
        val cw = continueByKey[key]
        val status = vodWatchStatuses[key]
        val progress =
          when {
            status == WatchStatus.COMPLETED -> 1f
            cw != null -> cw.progressFraction.coerceIn(0f, 1f)
            else -> 0f
          }
        LibraryEntry(
          key = "dl_${dl.id}",
          id = dl.metaId,
          type = dl.type,
          title = dl.title,
          posterUrl = dl.poster ?: saved?.poster,
          backgroundUrl = saved?.background ?: cw?.background,
          logoUrl = saved?.logo,
          year = saved?.year,
          rating = saved?.rating?.toDoubleOrNull(),
          ratingLabel = saved?.rating?.takeIf { it.isNotBlank() },
          overview = saved?.overview ?: dl.subtitle.takeIf { it.isNotBlank() },
          status = status,
          progressFraction = progress,
          episodeTag = listOf(dl.qualityBadge, dl.formatLabel).filter { it.isNotBlank() }.joinToString(" · "),
          isFavorite = saved?.isFavorite == true,
          isDownloaded = true,
          inLibrary = saved != null,
          inHistory = cw != null || status == WatchStatus.COMPLETED,
          addedAtMs = dl.addedAtMs,
          libraryItem = saved,
          continueItem = cw,
          downloadItem = dl,
        )
      }
    }

  val favoriteEntries =
    remember(listEntries) {
      listEntries.filter { it.isFavorite }
    }

  val historyEntries =
    remember(continueWatchingItems, libraryByKey, downloadedKeys, vodWatchStatuses) {
      val seen = mutableSetOf<String>()
      val merged = mutableListOf<LibraryEntry>()
      continueWatchingItems.sortedByDescending { it.updatedAtMs }.forEach { cw ->
        val key = vodContentKey(cw.type, cw.id)
        if (!seen.add(key)) return@forEach
        val saved = libraryByKey[key]
        val status = vodWatchStatuses[key]
        merged +=
          LibraryEntry(
            key = "hist_$key",
            id = cw.id,
            type = cw.type,
            title = cw.name,
            posterUrl = cw.poster ?: saved?.poster,
            backgroundUrl = cw.background ?: saved?.background,
            logoUrl = saved?.logo,
            year = saved?.year,
            rating = saved?.rating?.toDoubleOrNull(),
            ratingLabel = saved?.rating?.takeIf { it.isNotBlank() },
            overview = saved?.overview,
            status = status,
            progressFraction = if (status == WatchStatus.COMPLETED) 1f else cw.progressFraction.coerceIn(0f, 1f),
            episodeTag = formatEpisodeTag(cw, status),
            isFavorite = saved?.isFavorite == true,
            isDownloaded = key in downloadedKeys,
            inLibrary = saved != null,
            inHistory = true,
            addedAtMs = cw.updatedAtMs,
            libraryItem = saved,
            continueItem = cw,
          )
      }
      vodWatchStatuses.forEach { (key, status) ->
        if (status == WatchStatus.COMPLETED && seen.add(key)) {
          val saved = libraryByKey[key] ?: return@forEach
          merged +=
            LibraryEntry(
              key = "hist_$key",
              id = saved.id,
              type = saved.type,
              title = saved.name,
              posterUrl = saved.poster,
              backgroundUrl = saved.background,
              logoUrl = saved.logo,
              year = saved.year,
              rating = saved.rating?.toDoubleOrNull(),
              ratingLabel = saved.rating?.takeIf { it.isNotBlank() },
              overview = saved.overview,
              status = status,
              progressFraction = 1f,
              episodeTag = "Watched",
              isFavorite = saved.isFavorite,
              isDownloaded = key in downloadedKeys,
              inLibrary = true,
              inHistory = true,
              addedAtMs = saved.addedAtMs,
              libraryItem = saved,
            )
        }
      }
      merged
    }

  val baseEntries =
    when (activePrimaryTab) {
      LibraryPrimaryTab.LIST -> listEntries
      LibraryPrimaryTab.DOWNLOADS -> downloadEntries
      LibraryPrimaryTab.FAVORITES -> favoriteEntries
      LibraryPrimaryTab.HISTORY -> historyEntries
    }

  val primaryCounts =
    mapOf(
      LibraryPrimaryTab.LIST to listEntries.size,
      LibraryPrimaryTab.DOWNLOADS to downloadEntries.size,
      LibraryPrimaryTab.FAVORITES to favoriteEntries.size,
      LibraryPrimaryTab.HISTORY to historyEntries.size,
    )

  val statusCounts =
    remember(baseEntries) {
      LibraryStatusTab.entries.associateWith { tab ->
        if (tab == LibraryStatusTab.ALL) baseEntries.size
        else baseEntries.count { it.status == tab.statusMatch }
      }
    }

  val filteredEntries =
    remember(baseEntries, activeStatusTab, searchQuery, sortMode) {
      val trimmed = searchQuery.trim().lowercase()
      val matched =
        baseEntries.filter { entry ->
          val statusOk = activeStatusTab == LibraryStatusTab.ALL || entry.status == activeStatusTab.statusMatch
          val queryOk =
            trimmed.isEmpty() ||
              entry.title.lowercase().contains(trimmed) ||
              entry.type.lowercase().contains(trimmed) ||
              entry.year.orEmpty().contains(trimmed) ||
              entry.overview.orEmpty().lowercase().contains(trimmed) ||
              entry.episodeTag.orEmpty().lowercase().contains(trimmed)
          statusOk && queryOk
        }
      when (sortMode) {
        LibrarySortMode.RECENT -> matched.sortedByDescending { it.addedAtMs }
        LibrarySortMode.TITLE_AZ -> matched.sortedBy { it.title.lowercase() }
        LibrarySortMode.PROGRESS -> matched.sortedWith(compareByDescending<LibraryEntry> { it.progressFraction }.thenByDescending { it.addedAtMs })
        LibrarySortMode.RATING -> matched.sortedWith(compareByDescending<LibraryEntry> { it.rating ?: -1.0 }.thenByDescending { it.addedAtMs })
      }
    }

  val selectedEntry =
    remember(selectedEntryKey, listEntries, downloadEntries, favoriteEntries, historyEntries) {
      val targetKey = selectedEntryKey ?: return@remember null
      (listEntries + downloadEntries + favoriteEntries + historyEntries).firstOrNull { it.key == targetKey }
    }

  val showContinueStrip =
    activePrimaryTab == LibraryPrimaryTab.LIST &&
      activeStatusTab == LibraryStatusTab.ALL &&
      searchQuery.isBlank() &&
      continueWatchingItems.isNotEmpty()

  Box(modifier = modifier.fillMaxSize().background(amoledBg)) {
    // Pure AMOLED black with subtle dynamic theme accent glow behind the Library header
    if (colors.isDark) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(220.dp)
            .background(
              Brush.verticalGradient(
                0.0f to colors.accentBlue.copy(alpha = if (colors.useGradientBackground) 0.28f else 0.20f),
                0.38f to colors.accentBlue.copy(alpha = if (colors.useGradientBackground) 0.11f else 0.07f),
                0.76f to colors.accentBlue.copy(alpha = 0.02f),
                1.0f to Color.Transparent,
              ),
            ),
      )
    } else if (colors.useGradientBackground) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(200.dp)
            .background(
              Brush.verticalGradient(
                0.0f to colors.accentBlue.copy(alpha = 0.16f),
                0.55f to colors.accentBlue.copy(alpha = 0.05f),
                1.0f to Color.Transparent,
              ),
            ),
      )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().blurredBackdrop(selectedEntry != null)) {
      val usableRowWidthDp = (maxWidth.value - 32f).coerceAtLeast(200f)
      val gridColumns =
        ((usableRowWidthDp + 10f) / (targetPosterWidthDp + 10f))
          .toInt()
          .coerceIn(2, 5)
      val gridRows =
        remember(filteredEntries, gridColumns) {
          filteredEntries.chunked(gridColumns)
        }
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
        contentPadding =
          PaddingValues(
            top = 0.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 20.dp,
          ),
      ) {
        // 1. Tight iOS Large-Title Header: bold "Library" + compact Grid/List pill + circular Sort icon
        item(key = "library_header") {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Library",
                style =
                  MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.96).sp,
                  ),
                color = colors.textPrimary,
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                // Compact Grid / List segmented pill
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = glassBg,
                  border = BorderStroke(0.75.dp, glassBorder),
                  modifier = Modifier.height(34.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.width(34.dp)
                          .fillMaxHeight()
                          .clip(RoundedCornerShape(999.dp))
                          .background(if (isGridView) colors.pillActiveBg else Color.Transparent)
                          .clickable { isGridView = true }
                          .testTag("library_view_grid"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Widget,
                        contentDescription = "Grid view",
                        tint = if (isGridView) colors.pillActiveFg else colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    Box(
                      modifier =
                        Modifier.width(34.dp)
                          .fillMaxHeight()
                          .clip(RoundedCornerShape(999.dp))
                          .background(if (!isGridView) colors.pillActiveBg else Color.Transparent)
                          .clickable { isGridView = false }
                          .testTag("library_view_list"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ViewAgenda,
                        contentDescription = "List view",
                        tint = if (!isGridView) colors.pillActiveFg else colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }

                // Compact circular click-to-cycle Sort trigger button
                Surface(
                  shape = CircleShape,
                  color = glassBg,
                  border = BorderStroke(0.75.dp, glassBorder),
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .size(34.dp)
                      .clip(CircleShape)
                      .clickable(onClick = cycleSortMode)
                      .testTag("library_sort_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = LibrarySortIcon,
                      contentDescription = "Cycle sort mode (${sortMode.label})",
                      tint = colors.textPrimary.copy(alpha = 0.88f),
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }

            // Subtle tappable sort hint directly beneath "Library" (cycles sort immediately)
            Text(
              text = "Sorted by ${sortMode.label}",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  letterSpacing = (-0.1).sp,
                ),
              color = colors.textSecondary.copy(alpha = 0.72f),
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .clickable(onClick = cycleSortMode)
                  .padding(vertical = 2.dp, horizontal = 1.dp)
                  .testTag("library_sort_caption"),
            )
          }
        }

        // 2. Tight single-line segmented primary pill bar (all 4 tabs fit cleanly with zero clipping)
        item(key = "library_primary_tabs") {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = glassBg,
            border = BorderStroke(0.75.dp, glassBorder),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp)
                .height(40.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              val tabWeights =
                mapOf(
                  LibraryPrimaryTab.LIST to 0.86f,
                  LibraryPrimaryTab.DOWNLOADS to 1.24f,
                  LibraryPrimaryTab.FAVORITES to 1.14f,
                  LibraryPrimaryTab.HISTORY to 0.96f,
                )
              LibraryPrimaryTab.entries.forEach { tab ->
                val selected = activePrimaryTab == tab
                val count = primaryCounts[tab] ?: 0
                Box(
                  modifier =
                    Modifier.weight(tabWeights[tab] ?: 1f)
                      .fillMaxHeight()
                      .clip(RoundedCornerShape(999.dp))
                      .background(if (selected) colors.pillActiveBg else Color.Transparent)
                      .clickable { activePrimaryTab = tab }
                      .padding(horizontal = 4.dp)
                      .testTag("library_primary_tab_${tab.name.lowercase()}"),
                  contentAlignment = Alignment.Center,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Text(
                      text = tab.label,
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 11.5.sp,
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                          letterSpacing = (-0.2).sp,
                        ),
                      color = if (selected) colors.pillActiveFg else colors.textSecondary,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Clip,
                    )
                    Text(
                      text = count.toString(),
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 10.sp,
                          fontWeight = FontWeight.SemiBold,
                        ),
                      color =
                        if (selected) colors.pillActiveFg.copy(alpha = 0.62f)
                        else colors.textSecondary.copy(alpha = 0.60f),
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
            }
          }
        }

        // 3. Compact frosted Search Pill
        item(key = "library_search_bar") {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = glassBg,
            border = BorderStroke(0.75.dp, glassBorder),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp)
                .height(38.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Search,
                contentDescription = null,
                tint = colors.textSecondary.copy(alpha = 0.68f),
                modifier = Modifier.size(16.dp),
              )
              Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) {
                  Text(
                    text = "Search my library...",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = colors.textSecondary.copy(alpha = 0.58f),
                  )
                }
                BasicTextField(
                  value = searchQuery,
                  onValueChange = { searchQuery = it },
                  singleLine = true,
                  textStyle =
                    TextStyle(
                      color = colors.textPrimary,
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.Normal,
                    ),
                  cursorBrush = SolidColor(colors.accentBlue),
                  modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
                )
              }
              if (searchQuery.isNotEmpty()) {
                Box(
                  modifier =
                    Modifier.size(28.dp)
                      .clip(CircleShape)
                      .clickable { searchQuery = "" }
                      .testTag("library_search_clear"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.CloseCircle,
                    contentDescription = "Clear search",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }

        // 4. Horizontally scrollable underline status sub-tabs (All + all 6 statuses with live counts)
        item(key = "library_status_tabs") {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(bottom = 12.dp),
          ) {
            LazyRow(
              modifier = Modifier.fillMaxWidth().iosHorizontalOverscroll(),
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(18.dp),
              verticalAlignment = Alignment.Bottom,
            ) {
              items(LibraryStatusTab.entries, key = { it.name }, contentType = { "status_tab" }) { statusTab ->
                val selected = activeStatusTab == statusTab
                val count = statusCounts[statusTab] ?: 0
                Column(
                  modifier =
                    Modifier.clickable { activeStatusTab = statusTab }
                      .padding(horizontal = 1.dp)
                      .testTag("library_status_tab_${statusTab.name.lowercase()}"),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 7.dp),
                  ) {
                    Text(
                      text = statusTab.label,
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 13.sp,
                          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                          letterSpacing = (-0.2).sp,
                        ),
                      color = if (selected) colors.textPrimary else colors.textSecondary.copy(alpha = 0.68f),
                      maxLines = 1,
                      softWrap = false,
                    )
                    Text(
                      text = count.toString(),
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.SemiBold,
                        ),
                      color =
                        if (selected) colors.accentBlue
                        else colors.textSecondary.copy(alpha = 0.50f),
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.width(if (selected) 32.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) colors.accentBlue else Color.Transparent),
                  )
                }
              }
            }
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              thickness = 0.75.dp,
              color = glassBorder,
            )
          }
        }

        // 5. Continue Watching Compact Strip (only on List + All + empty search)
        if (showContinueStrip) {
          item(key = "library_continue_strip") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.width(3.5.dp)
                        .height(15.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.accentBlue),
                  )
                  Text(
                    text = "Continue Watching",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp,
                      ),
                    color = colors.textPrimary,
                  )
                }
                Text(
                  text = "${continueWatchingItems.size} active",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontFamily = FontFamily.SansSerif,
                      fontSize = 11.5.sp,
                    ),
                  color = colors.textSecondary.copy(alpha = 0.75f),
                )
              }

              LazyRow(
                modifier = Modifier.iosHorizontalOverscroll(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(continueWatchingItems.take(8), key = { "cw_${it.type}_${it.id}" }, contentType = { "cw_strip_card" }) { cw ->
                  val logoUrl = libraryByKey[vodContentKey(cw.type, cw.id)]?.logo
                  ContinueWatchingStripCard(
                    item = cw,
                    logoUrl = logoUrl,
                    imageLoader = imageLoader,
                    widthDp = cwCardWidthDp,
                    cornerRadiusDp = cardCornerRadius,
                    onClick = { onResumeContinueWatching(cw) },
                  )
                }
              }
            }
          }
        }

        // 6. Clean single-line section heading + title count (no chunky sort dropdown pill)
        item(key = "library_count_sort_row") {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                if (activeStatusTab == LibraryStatusTab.ALL) activePrimaryTab.label
                else activeStatusTab.label,
              style =
                MaterialTheme.typography.titleSmall.copy(
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = (-0.25).sp,
                ),
              color = colors.textPrimary,
            )
            Text(
              text = "${filteredEntries.size} ${if (filteredEntries.size == 1) "title" else "titles"}",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                ),
              color = colors.textSecondary.copy(alpha = 0.72f),
            )
          }
        }

        // 7. Empty state OR Grid / List items
        if (filteredEntries.isEmpty()) {
          item(key = "library_empty") {
            LibraryEmptyState(
              primaryTab = activePrimaryTab,
              statusTab = activeStatusTab,
              hasSearch = searchQuery.isNotBlank(),
              onResetFilters = {
                searchQuery = ""
                activeStatusTab = LibraryStatusTab.ALL
              },
            )
          }
        } else if (isGridView) {
          items(gridRows, key = { row -> "grid_row_${row.first().key}" }) { row ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 16.dp)
                  .padding(bottom = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              row.forEach { entry ->
                LibraryPosterGridCard(
                  entry = entry,
                  imageLoader = imageLoader,
                  cornerRadiusDp = cardCornerRadius,
                  onClick = { selectedEntryKey = entry.key },
                  onLongClick = { selectedEntryKey = entry.key },
                  modifier = Modifier.weight(1f),
                )
              }
              repeat((gridColumns - row.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        } else {
          items(filteredEntries, key = { "row_${it.key}" }) { entry ->
            LibraryListRowCard(
              entry = entry,
              imageLoader = imageLoader,
              glassBg = glassBg,
              glassBorder = glassBorder,
              cornerRadiusDp = cardCornerRadius,
              sizeFraction = clampedSizeFraction,
              onClick = { selectedEntryKey = entry.key },
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 16.dp)
                  .padding(bottom = 10.dp),
            )
          }
        }
      }
    }

    // 8. Springy iOS-inspired Detail Bottom Sheet
    LibraryDetailSheetOverlay(
      entry = selectedEntry,
      imageLoader = imageLoader,
      onPlayOrResume = { entry ->
        selectedEntryKey = null
        when {
          entry.continueItem != null -> onResumeContinueWatching(entry.continueItem)
          entry.downloadItem != null -> onPlayDownload(entry.downloadItem)
          else ->
            onOpenVodItem(
              VodCatalogItem(
                id = entry.id,
                type = entry.type,
                name = entry.title,
                poster = entry.posterUrl,
                background = entry.backgroundUrl,
                logo = entry.logoUrl,
                year = entry.year,
                rating = entry.ratingLabel,
                description = entry.overview,
              ),
            )
        }
      },
      onOpenDetails = { entry ->
        selectedEntryKey = null
        onOpenVodItem(
          VodCatalogItem(
            id = entry.id,
            type = entry.type,
            name = entry.title,
            poster = entry.posterUrl,
            background = entry.backgroundUrl,
            logo = entry.logoUrl,
            year = entry.year,
            rating = entry.ratingLabel,
            description = entry.overview,
          ),
        )
      },
      onSetStatus = { entry, nextStatus ->
        if (!entry.inLibrary && nextStatus != null) {
          onEnsureInLibrary(entry.toVodLibraryItem())
        }
        onSetWatchStatus(entry.type, entry.id, entry.title, nextStatus)
      },
      onToggleFavorite = { entry ->
        onToggleFavoriteItem(entry.toVodLibraryItem())
      },
      onRemove = { entry ->
        selectedEntryKey = null
        when (activePrimaryTab) {
          LibraryPrimaryTab.DOWNLOADS -> entry.downloadItem?.let { onRemoveDownload(it.id) }
          LibraryPrimaryTab.HISTORY -> {
            if (entry.continueItem != null) {
              onRemoveContinueWatching(entry.continueItem)
            } else if (entry.inLibrary) {
              onRemoveLibraryItem(entry.id, entry.type)
            }
          }
          LibraryPrimaryTab.FAVORITES -> onToggleFavoriteItem(entry.toVodLibraryItem())
          LibraryPrimaryTab.LIST -> onRemoveLibraryItem(entry.id, entry.type)
        }
      },
      onDismiss = { selectedEntryKey = null },
    )
  }
}

@Composable
private fun ContinueWatchingStripCard(
  item: ContinueWatchingItem,
  logoUrl: String?,
  imageLoader: ImageLoader,
  widthDp: Float,
  cornerRadiusDp: Float,
  onClick: () -> Unit,
) {
  val colors = NovaTheme.colors
  val artwork = item.background ?: item.poster
  val cardShape = RoundedCornerShape(cornerRadiusDp.coerceIn(0f, 26f).dp)
  val episodeText =
    when {
      item.season != null && item.episode != null ->
        "S${item.season} E${item.episode}" + (item.episodeTitle?.let { " · $it" } ?: "")
      !item.episodeTitle.isNullOrBlank() -> item.episodeTitle
      else -> formatRemainingMs(item.durationMs - item.positionMs)
    }

  Box(
    modifier =
      Modifier.width(widthDp.dp)
        .aspectRatio(16f / 9f)
        .clip(cardShape)
        .background(colors.surfaceCard)
        .border(0.75.dp, Color.White.copy(alpha = 0.12f), cardShape)
        .clickable(onClick = onClick)
        .testTag("library_continue_${item.id}"),
  ) {
    if (!artwork.isNullOrBlank()) {
      AsyncImage(
        model = artwork,
        imageLoader = imageLoader,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    LandscapeBottomLeftLogoOverlay(
      logoUrl = logoUrl,
      title = item.name,
      imageLoader = imageLoader,
      bottomPadding = if (!episodeText.isNullOrBlank()) 24.dp else 14.dp,
    )
    Row(
      modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
      ) {
        Text(
          text = item.type.replaceFirstChar { it.uppercase() },
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
          color = Color.White,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
      Box(
        modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = SolarIcons.Bold.Play,
          contentDescription = "Resume ${item.name}",
          tint = Color.Black,
          modifier = Modifier.size(13.dp),
        )
      }
    }

    Column(
      modifier =
        Modifier.align(Alignment.BottomStart)
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (!episodeText.isNullOrBlank()) {
        Text(
          text = episodeText,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
          color = Color.White.copy(alpha = 0.80f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.24f)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(item.progressFraction.coerceIn(0.04f, 1f))
              .clip(RoundedCornerShape(999.dp))
              .background(colors.accentBlue),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryPosterGridCard(
  entry: LibraryEntry,
  imageLoader: ImageLoader,
  cornerRadiusDp: Float,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val cardShape = RoundedCornerShape(cornerRadiusDp.dp)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline

  Column(
    modifier =
      modifier
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("library_item_${entry.id}"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(2f / 3f)
          .clip(cardShape)
          .background(colors.surfaceCard)
          .border(0.75.dp, borderColor, cardShape),
    ) {
      if (!entry.posterUrl.isNullOrBlank()) {
        AsyncImage(
          model = entry.posterUrl,
          imageLoader = imageLoader,
          contentDescription = entry.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = SolarIcons.Linear.ClapperboardPlay,
          contentDescription = null,
          tint = colors.textSecondary,
          modifier = Modifier.size(28.dp).align(Alignment.Center),
        )
      }

      // Top rating & favorite badges
      Row(
        modifier = Modifier.fillMaxWidth().padding(6.dp).align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (entry.ratingLabel != null) {
          Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          ) {
            Text(
              text = "★ ${entry.ratingLabel}",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
              color = LibraryGoldAccent,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }

        if (entry.isFavorite) {
          Box(
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.62f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = LibraryHeartFilled,
              contentDescription = "Favorite",
              tint = LibraryRoseAccent,
              modifier = Modifier.size(12.dp),
            )
          }
        } else if (entry.isDownloaded) {
          Box(
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.62f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Download,
              contentDescription = "Downloaded",
              tint = colors.accentBlue,
              modifier = Modifier.size(12.dp),
            )
          }
        }
      }

      // Bottom scrim + thin accent progress bar or watched tag
      if (entry.progressFraction > 0.01f || entry.isCompleted) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.BottomCenter)
              .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))),
              )
              .padding(horizontal = 7.dp, vertical = 7.dp),
        ) {
          if (entry.isCompleted) {
            Text(
              text = "✓ Watched",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
              color = colors.accentBlue,
            )
          } else {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(3.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color.White.copy(alpha = 0.25f)),
            ) {
              Box(
                modifier =
                  Modifier.fillMaxHeight()
                    .fillMaxWidth(entry.progressFraction.coerceIn(0.05f, 1f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.accentBlue),
              )
            }
          }
        }
      }
    }

    Text(
      text = entry.title,
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
      color = colors.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    val sub =
      listOfNotNull(
        entry.year,
        entry.status?.label ?: entry.type.replaceFirstChar { it.uppercase() },
      ).joinToString(" · ")
    Text(
      text = sub,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
      color = colors.textSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun LibraryListRowCard(
  entry: LibraryEntry,
  imageLoader: ImageLoader,
  glassBg: Color,
  glassBorder: Color,
  cornerRadiusDp: Float,
  sizeFraction: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val cardCorner = cornerRadiusDp.coerceIn(0f, 26f)
  val cardShape = RoundedCornerShape(cardCorner.dp)
  val thumbWidthDp = (46f + (sizeFraction.coerceIn(0f, 1f) * 20f)).dp
  val thumbHeightDp = thumbWidthDp * 1.45f
  val thumbShape = RoundedCornerShape((cardCorner * 0.72f).dp)
  Surface(
    shape = cardShape,
    color = glassBg,
    border = BorderStroke(0.75.dp, glassBorder),
    modifier =
      modifier
        .clip(cardShape)
        .clickable(onClick = onClick)
        .testTag("library_list_item_${entry.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.width(thumbWidthDp)
            .height(thumbHeightDp)
            .clip(thumbShape)
            .background(colors.surfaceCard),
      ) {
        if (!entry.posterUrl.isNullOrBlank()) {
          AsyncImage(
            model = entry.posterUrl,
            imageLoader = imageLoader,
            contentDescription = entry.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        if (entry.ratingLabel != null) {
          Text(
            text = "★ ${entry.ratingLabel}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
            color = LibraryGoldAccent,
            modifier =
              Modifier.align(Alignment.TopStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
          )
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
          Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (entry.isFavorite) {
            Icon(
              imageVector = LibraryHeartFilled,
              contentDescription = "Favorite",
              tint = LibraryRoseAccent,
              modifier = Modifier.size(13.dp),
            )
          }
          if (entry.isDownloaded) {
            Box(
              modifier =
                Modifier.size(6.dp)
                  .clip(CircleShape)
                  .background(colors.accentBlue),
            )
          }
        }
        val meta = listOfNotNull(entry.year, entry.type.replaceFirstChar { it.uppercase() }).joinToString(" · ")
        if (meta.isNotBlank()) {
          Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = colors.textSecondary,
            maxLines = 1,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(top = 2.dp),
        ) {
          val badgeLabel = entry.status?.label ?: if (entry.isDownloaded) "Downloaded" else "Saved"
          Surface(
            shape = RoundedCornerShape(999.dp),
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.08f)
              else colors.canvas.copy(alpha = 0.72f),
          ) {
            Text(
              text = badgeLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
              color = colors.textPrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          if (!entry.episodeTag.isNullOrBlank()) {
            Text(
              text = entry.episodeTag,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (entry.hasResumeProgress) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = 4.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.textSecondary.copy(alpha = 0.2f)),
          ) {
            Box(
              modifier =
                Modifier.fillMaxHeight()
                  .fillMaxWidth(entry.progressFraction.coerceIn(0.04f, 1f))
                  .clip(RoundedCornerShape(999.dp))
                  .background(colors.accentBlue),
            )
          }
        }
      }

      Icon(
        imageVector = SolarIcons.Linear.ChevronRight,
        contentDescription = null,
        tint = colors.textSecondary.copy(alpha = 0.5f),
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun LibraryEmptyState(
  primaryTab: LibraryPrimaryTab,
  statusTab: LibraryStatusTab,
  hasSearch: Boolean,
  onResetFilters: () -> Unit,
) {
  val colors = NovaTheme.colors
  val icon =
    when {
      hasSearch -> SolarIcons.Linear.Search
      primaryTab == LibraryPrimaryTab.DOWNLOADS -> SolarIcons.Linear.Download
      primaryTab == LibraryPrimaryTab.FAVORITES -> LibraryHeartOutline
      primaryTab == LibraryPrimaryTab.HISTORY -> SolarIcons.Linear.History
      else -> SolarIcons.Linear.Bookmark
    }
  val title =
    when {
      hasSearch -> "No matching titles"
      statusTab != LibraryStatusTab.ALL -> "No ${statusTab.label} titles"
      primaryTab == LibraryPrimaryTab.DOWNLOADS -> "No downloads yet"
      primaryTab == LibraryPrimaryTab.FAVORITES -> "No favorites yet"
      primaryTab == LibraryPrimaryTab.HISTORY -> "No watch history yet"
      else -> "Your Library is empty"
    }
  val subtitle =
    when {
      hasSearch -> "Try a different title or clear your search filter."
      statusTab != LibraryStatusTab.ALL -> "Open any title in your Library to update its status."
      primaryTab == LibraryPrimaryTab.DOWNLOADS -> "Downloads you queue from movies or series will appear here."
      primaryTab == LibraryPrimaryTab.FAVORITES -> "Tap the heart inside any Library sheet to pin your favorites."
      primaryTab == LibraryPrimaryTab.HISTORY -> "Movies and episodes you watch will automatically show up here."
      else -> "Open any movie or series and tap Save to build your collection."
    }

  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp, horizontal = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(64.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(colors.accentBlue.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = colors.accentBlue,
        modifier = Modifier.size(28.dp),
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = colors.textPrimary,
      textAlign = TextAlign.Center,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.textSecondary,
      textAlign = TextAlign.Center,
    )
    if (hasSearch || statusTab != LibraryStatusTab.ALL) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.pillActiveBg,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onResetFilters)
            .testTag("library_filter_reset"),
      ) {
        Text(
          text = "Reset Filters",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = colors.pillActiveFg,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
      }
    }
  }
}

private fun formatEpisodeTag(cw: ContinueWatchingItem?, status: WatchStatus?): String? {
  if (status == WatchStatus.COMPLETED) return "Watched"
  if (cw == null) return null
  val epPart =
    if (cw.season != null && cw.episode != null) "S${cw.season} E${cw.episode}" else null
  val remPart = formatRemainingMs(cw.durationMs - cw.positionMs)
  return listOfNotNull(epPart, remPart).joinToString(" · ").takeIf { it.isNotBlank() }
}

private fun formatRemainingMs(remainingMs: Long): String? {
  if (remainingMs <= 60_000L) return null
  val totalMinutes = (remainingMs / 60_000.0).roundToInt()
  val hours = totalMinutes / 60
  val mins = totalMinutes % 60
  return when {
    hours > 0 && mins > 0 -> "${hours}h ${mins}m left"
    hours > 0 -> "${hours}h left"
    else -> "${mins}m left"
  }
}
