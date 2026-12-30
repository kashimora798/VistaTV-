package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.WatchAddonCatalogOption
import com.example.data.addon.WatchStatus
import com.example.ui.components.SolarIcons
import com.example.ui.theme.PlusJakartaDisplayFamily

private val SheetBg = Color(0xFF141416)
private val GroupedCardBg = Color(0xFF1C1C1E)
private val ChipIdleBg = Color(0xFF26262A)
private val HairlineSep = Color.White.copy(alpha = 0.06f)
private val IosBlue = Color(0xFF0A84FF)
private val IosGreen = Color(0xFF30D158)
private val IosRed = Color(0xFFFF453A)
private val IosTextSecondary = Color(0xFF98989F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchOptionPickerSheet(
  title: String,
  options: List<String>,
  selected: String,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 22.dp)
          .testTag("watch_option_picker_sheet"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
          ),
          color = Color.White,
        )
        Text(
          text = "Done",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = IosBlue,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onDismiss)
              .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = GroupedCardBg,
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
      ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          options.forEachIndexed { idx, opt ->
            val isSelected = opt == selected
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable {
                    onSelect(opt)
                    onDismiss()
                  }
                  .padding(horizontal = 16.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = opt,
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isSelected) IosBlue else Color.White,
              )
              if (isSelected) {
                Icon(
                  imageVector = SolarIcons.Linear.Check,
                  contentDescription = "Selected",
                  tint = IosBlue,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (idx < options.lastIndex) {
              HorizontalDivider(
                thickness = 0.5.dp,
                color = HairlineSep,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WatchFiltersAddonsSheet(
  filters: WatchFilterUiState,
  addonOptions: List<WatchAddonCatalogOption>,
  onApply: (WatchFilterUiState, WatchAddonCatalogOption?) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var draft by remember(filters) { mutableStateOf(filters) }
  val availableAddons =
    remember(addonOptions) {
      val base =
        if (addonOptions.isNotEmpty()) addonOptions
        else listOf(
          WatchAddonCatalogOption("tmdb_core", "TMDB Core", "TMDB Core", isBuiltIn = true),
          WatchAddonCatalogOption("cinemeta_core", "Cinemeta", "Cinemeta", isBuiltIn = true),
        )
      base.distinctBy { opt ->
        "${opt.addonName.trim().lowercase()}|${opt.catalogId.trim().lowercase()}|${opt.label.trim().lowercase()}"
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 22.dp)
          .verticalScroll(rememberScrollState())
          .testTag("watch_filters_addons_sheet"),
      verticalArrangement = Arrangement.spacedBy(16.dp),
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
          Text(
            text = "Filters & Addons",
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
          )
          val count = draft.activeCount()
          if (count > 0) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(999.dp))
                  .background(IosBlue)
                  .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
              Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Reset",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = IosRed,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                  draft = WatchFilterUiState()
                  onReset()
                }
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("watch_filters_reset_button"),
          )
          Text(
            text = "Done",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = IosBlue,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 6.dp, vertical = 6.dp),
          )
        }
      }

      SheetSectionLabel("Addon Catalog Source")
      val selectedAddonLabel =
        availableAddons.firstOrNull { it.id == draft.addonCatalogId }?.label
          ?: availableAddons.first().label
      WatchDropdownBox(
        label = "Catalog Source",
        value = selectedAddonLabel,
        options = availableAddons.map { it.label },
        onSelect = { chosenLabel ->
          val opt = availableAddons.firstOrNull { it.label == chosenLabel }
          if (opt != null) {
            draft = draft.copy(addonCatalogId = opt.id)
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("watch_addon_catalog_dropdown"),
      )

      SheetSectionLabel("Sort Order")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WatchSortMode.entries.forEach { mode ->
          WatchFilterChip(
            label = mode.label,
            selected = draft.sort == mode,
            onClick = { draft = draft.copy(sort = mode) },
          )
        }
      }

      SheetSectionLabel("Genre, Region & Language")
      WatchDropdownBox(
        label = "Genre",
        value = draft.genre,
        options = WatchCatalogFixtures.GENRES,
        onSelect = { draft = draft.copy(genre = it) },
        modifier = Modifier.fillMaxWidth().testTag("watch_filter_genre_dropdown"),
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WatchDropdownBox(
          label = "Region",
          value = draft.region,
          options = WatchCatalogFixtures.REGIONS,
          onSelect = { draft = draft.copy(region = it) },
          modifier = Modifier.weight(1f).testTag("watch_filter_region_dropdown"),
        )
        WatchDropdownBox(
          label = "Language",
          value = draft.language,
          options = WatchCatalogFixtures.LANGUAGES,
          onSelect = { draft = draft.copy(language = it) },
          modifier = Modifier.weight(1f).testTag("watch_filter_language_dropdown"),
        )
      }

      SheetSectionLabel("Release & Rating")
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WatchDropdownBox(
          label = "Decade",
          value = draft.decade,
          options = WatchCatalogFixtures.DECADES,
          onSelect = { draft = draft.copy(decade = it, year = "All Years") },
          modifier = Modifier.weight(1f),
        )
        WatchDropdownBox(
          label = "Year",
          value = draft.year,
          options = WatchCatalogFixtures.YEARS,
          onSelect = { draft = draft.copy(year = it, decade = "All Decades") },
          modifier = Modifier.weight(1f),
        )
      }
      val ratingLabel =
        WatchCatalogFixtures.MIN_RATINGS.firstOrNull { it.first == draft.minRating }?.second ?: "Any"
      WatchDropdownBox(
        label = "Min Rating",
        value = ratingLabel,
        options = WatchCatalogFixtures.MIN_RATINGS.map { it.second },
        onSelect = { sel ->
          val v = WatchCatalogFixtures.MIN_RATINGS.firstOrNull { it.second == sel }?.first ?: 0.0
          draft = draft.copy(minRating = v)
        },
        modifier = Modifier.fillMaxWidth(),
      )

      SheetSectionLabel("Runtime")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WatchRuntimeFilter.entries.forEach { rt ->
          WatchFilterChip(
            label = rt.label,
            selected = draft.runtime == rt,
            onClick = { draft = draft.copy(runtime = rt) },
          )
        }
      }

      SheetSectionLabel("Status")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WatchReleaseStatus.entries.forEach { st ->
          WatchFilterChip(
            label = st.label,
            selected = draft.releaseStatus == st,
            onClick = { draft = draft.copy(releaseStatus = st) },
          )
        }
      }

      SheetSectionLabel("Watched State")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WatchWatchedFilter.entries.forEach { wf ->
          WatchFilterChip(
            label = wf.label,
            selected = draft.watchedFilter == wf,
            onClick = { draft = draft.copy(watchedFilter = wf) },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        modifier =
          Modifier.fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
              val selectedAddon = availableAddons.firstOrNull { it.id == draft.addonCatalogId }
              onApply(draft, selectedAddon)
              onDismiss()
            }
            .testTag("watch_filters_apply_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "Apply Filters",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.Black,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchSagaSheet(
  saga: WatchSaga,
  isChronoOrder: Boolean,
  watchStatuses: Map<String, WatchStatus>,
  imageLoader: ImageLoader,
  onToggleOrder: () -> Unit,
  onToggleWatched: (WatchSagaEntry) -> Unit,
  onOpenEntry: (WatchSagaEntry) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ordered =
    remember(saga, isChronoOrder) {
      if (isChronoOrder) saga.items.sortedBy { it.chronoOrder }
      else saga.items.sortedByDescending { it.releaseYear }
    }
  val watchedCount = remember(saga, watchStatuses) { saga.items.count { it.isWatchedIn(watchStatuses) } }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 22.dp)
          .testTag("watch_saga_sheet"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "${saga.name} Saga",
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
          )
          Text(
            text = "$watchedCount / ${saga.items.size} watched",
            style = MaterialTheme.typography.labelMedium,
            color = IosTextSecondary,
          )
        }
        Text(
          text = "Done",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = IosBlue,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onDismiss)
              .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }

      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Tap checkmarks to update progress",
          style = MaterialTheme.typography.labelSmall,
          color = IosTextSecondary,
        )
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = ChipIdleBg,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onToggleOrder)
              .testTag("watch_saga_sheet_order_toggle"),
        ) {
          Text(
            text = if (isChronoOrder) "Order: Chrono ⇄" else "Order: Newest ⇄",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          )
        }
      }

      Spacer(Modifier.height(12.dp))
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        itemsIndexed(ordered, key = { _, entry -> entry.imdbId }) { idx, entry ->
          val watched = entry.isWatchedIn(watchStatuses)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = GroupedCardBg,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                  onOpenEntry(entry)
                  onDismiss()
                },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "${idx + 1}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = IosTextSecondary,
                modifier = Modifier.width(18.dp),
              )
              Box(
                modifier =
                  Modifier.size(width = 44.dp, height = 64.dp)
                    .clip(RoundedCornerShape(10.dp))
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
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${entry.releaseYear} · ${entry.runtimeLabel}",
                  style = MaterialTheme.typography.labelSmall,
                  color = IosTextSecondary,
                )
              }
              Box(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (watched) IosGreen else Color.White.copy(alpha = 0.12f))
                    .clickable { onToggleWatched(entry) }
                    .testTag("watch_saga_check_${entry.imdbId}"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Check,
                  contentDescription = if (watched) "Mark unwatched" else "Mark watched",
                  tint = if (watched) Color.Black else Color.White.copy(alpha = 0.55f),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchTitleQuickSheet(
  item: VodCatalogItem,
  isInLibrary: Boolean,
  isWatched: Boolean,
  imageLoader: ImageLoader,
  onPlay: () -> Unit,
  onToggleLibrary: () -> Unit,
  onToggleWatched: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 22.dp)
          .testTag("watch_title_detail_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (item.type.equals("series", true)) "Series" else "Movies",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
        Text(
          text = "Close",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = IosBlue,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onDismiss)
              .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1C1C1E)),
      ) {
        val heroUrl = item.background ?: item.poster
        if (!heroUrl.isNullOrBlank()) {
          AsyncImage(
            model = heroUrl,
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
                  0f to Color.Transparent,
                  0.45f to Color.Black.copy(alpha = 0.45f),
                  1f to Color.Black.copy(alpha = 0.90f),
                )
              )
        )
        Column(
          modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.ExtraBold,
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val metaParts =
            listOfNotNull(
              item.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" },
              item.primaryGenreShort(),
              item.year?.take(4)?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
          Text(
            text = metaParts,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f),
          )
        }
      }

      if (!item.description.isNullOrBlank()) {
        Text(
          text = item.description,
          style = MaterialTheme.typography.bodyMedium,
          color = IosTextSecondary,
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color.White,
          modifier =
            Modifier.weight(1f)
              .height(50.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable {
                onPlay()
                onDismiss()
              }
              .testTag("watch_detail_play_btn"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Bold.Play,
              contentDescription = null,
              tint = Color.Black,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Play Now",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.Black,
            )
          }
        }

        // Logo-only universal Library (Bookmark) icon button
        Surface(
          shape = CircleShape,
          color = if (isInLibrary) Color.White else ChipIdleBg,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(50.dp)
              .clip(CircleShape)
              .clickable(onClick = onToggleLibrary)
              .testTag("watch_detail_library_btn"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isInLibrary) SolarIcons.Bold.Bookmark else SolarIcons.Linear.Bookmark,
              contentDescription = if (isInLibrary) "Remove from Library" else "Save to Library",
              tint = if (isInLibrary) Color.Black else Color.White,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        // Logo-only universal Watched (CheckCircle) icon button
        Surface(
          shape = CircleShape,
          color = if (isWatched) Color.White else ChipIdleBg,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(50.dp)
              .clip(CircleShape)
              .clickable(onClick = onToggleWatched)
              .testTag("watch_detail_watched_btn"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isWatched) SolarIcons.Bold.CheckCircle else SolarIcons.Linear.CheckCircle,
              contentDescription = if (isWatched) "Mark as unwatched" else "Mark as watched",
              tint = if (isWatched) Color.Black else Color.White,
              modifier = Modifier.size(21.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WatchRouletteSheet(
  pool: List<VodCatalogItem>,
  imageLoader: ImageLoader,
  onPlayPick: (VodCatalogItem) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedMood by remember { mutableStateOf("Any") }
  var selectedRuntime by remember { mutableStateOf(WatchRuntimeFilter.ANY) }
  var pick by remember { mutableStateOf<VodCatalogItem?>(null) }

  fun spin() {
    val candidates =
      pool.filter { item ->
        val itemGenres = item.safeGenres()
        val moodOk =
          when (selectedMood) {
            "Any" -> true
            "Action" -> itemGenres.any { it.contains("Action", true) || it.contains("Adventure", true) }
            "Sci-Fi" -> itemGenres.any { it.contains("Sci-Fi", true) || it.contains("Science Fiction", true) }
            "Mind-Bending" -> itemGenres.any { it.contains("Thriller", true) || it.contains("Mystery", true) || it.contains("Sci-Fi", true) }
            "Chill" -> itemGenres.any { it.contains("Comedy", true) || it.contains("Drama", true) || it.contains("Animation", true) }
            else -> true
          }
        moodOk
      }.ifEmpty { pool }
    pick = candidates.filter { it.id != pick?.id }.randomOrNull() ?: candidates.randomOrNull()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.24f)) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 24.dp)
          .testTag("watch_roulette_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "What to watch?",
          style = MaterialTheme.typography.titleLarge.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
          ),
          color = Color.White,
        )
        Text(
          text = "Done",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = IosBlue,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onDismiss)
              .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }

      SheetSectionLabel("Pick a Mood")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WatchCatalogFixtures.MOODS.forEach { mood ->
          WatchFilterChip(
            label = mood,
            selected = selectedMood == mood,
            onClick = { selectedMood = mood },
          )
        }
      }

      SheetSectionLabel("Max Runtime")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WatchRuntimeFilter.entries.forEach { rt ->
          WatchFilterChip(
            label = rt.label,
            selected = selectedRuntime == rt,
            onClick = { selectedRuntime = rt },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        modifier =
          Modifier.fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { spin() }
            .testTag("watch_roulette_spin_btn"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "🎲  Spin Recommendation",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.Black,
          )
        }
      }

      pick?.let { chosen ->
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = GroupedCardBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(width = 58.dp, height = 84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ChipIdleBg),
              ) {
                AsyncImage(
                  model = chosen.poster ?: chosen.background,
                  imageLoader = imageLoader,
                  contentDescription = chosen.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = "TONIGHT'S PICK",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                  ),
                  color = Color(0xFF5EB0FF),
                )
                Text(
                  text = chosen.name,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = listOfNotNull(
                    chosen.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" },
                    chosen.primaryGenreShort(),
                    chosen.year?.take(4),
                  ).joinToString(" · "),
                  style = MaterialTheme.typography.labelSmall,
                  color = IosTextSecondary,
                )
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier =
                  Modifier.weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onPlayPick(chosen)
                      onDismiss()
                    },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "▶ Play",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black,
                  )
                }
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = ChipIdleBg,
                modifier =
                  Modifier.weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { spin() },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "↻ Spin Again",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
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
private fun SheetSectionLabel(text: String) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(
      fontWeight = FontWeight.Bold,
      letterSpacing = 0.6.sp,
    ),
    color = IosTextSecondary,
  )
}

@Composable
private fun WatchFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String? = null,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (selected) Color.White else ChipIdleBg,
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(999.dp))
        .clickable(onClick = onClick)
        .let { if (testTag != null) it.testTag(testTag) else it },
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
      ),
      color = if (selected) Color.Black else Color(0xFFE5E5EA),
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun WatchDropdownBox(
  label: String,
  value: String,
  options: List<String>,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier = modifier) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = GroupedCardBg,
      modifier =
        Modifier.fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .clickable { expanded = true },
    ) {
      Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = IosTextSecondary,
          maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = SolarIcons.Linear.ChevronDown,
            contentDescription = null,
            tint = IosTextSecondary,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      containerColor = Color(0xFF1C1C1E),
    ) {
      options.forEach { opt ->
        DropdownMenuItem(
          text = {
            Text(
              text = opt,
              color = if (opt == value) IosBlue else Color.White,
              fontWeight = if (opt == value) FontWeight.Bold else FontWeight.Normal,
            )
          },
          onClick = {
            onSelect(opt)
            expanded = false
          },
        )
      }
    }
  }
}
