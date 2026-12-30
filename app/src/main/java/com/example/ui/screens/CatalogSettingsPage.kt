package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.model.CatalogSizeOption
import com.example.data.model.EntityHomeLayoutOption
import com.example.data.model.HomeCatalogLayoutOption
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor
import com.example.ui.theme.localizedCatalogTitle
import kotlin.math.roundToInt

private enum class HomeFeedSettingsMode {
  ACTIVE_ORDER,
  BY_SOURCE,
}

private data class HomeSectionRowEntry(
  val id: String,
  val title: String,
  val enabled: Boolean,
  val isBuiltIn: Boolean,
  val testTag: String,
)

@Composable
private fun HomeFeedModeSegmentedSwitcher(
  selectedMode: HomeFeedSettingsMode,
  activeCount: Int,
  onSelectMode: (HomeFeedSettingsMode) -> Unit,
) {
  val colors = NovaTheme.colors
  val containerBg = if (colors.isDark) Color(0xFF141418) else Color(0xFFEAEAF0)
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = containerBg,
    border = BorderStroke(0.85.dp, colors.buttonBorder),
    modifier = Modifier.fillMaxWidth().testTag("home_feed_mode_switcher"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val tabs =
        listOf(
          Triple(
            HomeFeedSettingsMode.ACTIVE_ORDER,
            "Active Order ($activeCount)",
            "home_feed_mode_active_order",
          ),
          Triple(
            HomeFeedSettingsMode.BY_SOURCE,
            "By Source",
            "home_feed_mode_by_source",
          ),
        )
      tabs.forEach { (tabMode, label, tag) ->
        val selected = selectedMode == tabMode
        val bg by animateColorAsState(
          targetValue = if (selected) colors.pillActiveBg else Color.Transparent,
          label = "homeFeedModeTabBg",
        )
        val fg = if (selected) colors.pillActiveFg else colors.textSecondary
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = bg,
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable { onSelectMode(tabMode) }
              .testTag(tag),
        ) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = fg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InlineSourceHeaderWithSwitch(
  title: String,
  count: Int,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  isAccentLabel: Boolean,
  testTagPrefix: String,
) {
  val colors = NovaTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 4.dp, end = 6.dp)
        .testTag("${testTagPrefix}_header_row"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = "$title ($count)",
      style =
        if (isAccentLabel) {
          MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        } else {
          MaterialTheme.typography.titleSmall.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
        },
      color = if (isAccentLabel) colors.accentBlue else colors.textSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    com.example.ui.components.VistaToggleSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier =
        Modifier.graphicsLayer {
          scaleX = 0.86f
          scaleY = 0.86f
        }
          .testTag("${testTagPrefix}_master_switch"),
    )
  }
}

@Composable
internal fun FlatVisibleSectionSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
  startPadding: Dp = 18.dp,
) {
  val colors = NovaTheme.colors
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable { onCheckedChange(!checked) }
        .padding(start = startPadding, end = 14.dp, top = 8.dp, bottom = 8.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Medium,
      ),
      color = fgColor.copy(alpha = if (checked) 1f else 0.45f),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    com.example.ui.components.VistaToggleSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag("${testTag}_switch"),
    )
  }
}

@Composable
internal fun CatalogSettingsPage(
  rows: List<HomeFeedRowPref>,
  homeSectionOrder: List<String> = emptyList(),
  heroCatalogId: String,
  catalogSize: CatalogSizeOption,
  catalogSizeFraction: Float = catalogSize.sliderFraction,
  catalogCornerRadiusDp: Float,
  entityHomeLayout: EntityHomeLayoutOption = EntityHomeLayoutOption.BANNER,
  homeCatalogLayout: HomeCatalogLayoutOption = HomeCatalogLayoutOption.POSTER_ROW,
  showContinueWatching: Boolean = true,
  showLiveNow: Boolean = true,
  showActors: Boolean = true,
  showPlatforms: Boolean = true,
  showProductionHouses: Boolean = true,
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onHeroCatalogIdChange: (String) -> Unit,
  onCatalogSizeChange: (CatalogSizeOption) -> Unit,
  onCatalogSizeFractionChange: (Float) -> Unit = { onCatalogSizeChange(CatalogSizeOption.nearestPreset(it)) },
  onCatalogCornerRadiusChange: (Float) -> Unit,
  onEntityHomeLayoutChange: (EntityHomeLayoutOption) -> Unit = {},
  onJumpToHomeCatalog: () -> Unit = {},
  onToggleAllAddonRows: (Boolean) -> Unit = {},
  onToggleAddonSourceGroup: (String, Boolean) -> Unit = { _, _ -> },
  onShowContinueWatchingChange: (Boolean) -> Unit = {},
  onShowLiveNowChange: (Boolean) -> Unit = {},
  onShowActorsChange: (Boolean) -> Unit = {},
  onShowPlatformsChange: (Boolean) -> Unit = {},
  onShowProductionHousesChange: (Boolean) -> Unit = {},
  onSetSectionEnabled: (String, Boolean) -> Unit = { _, _ -> },
  onReorderActiveSections: (List<String>) -> Unit = {},
  onMoveActiveSection: (String, Boolean) -> Unit = { _, _ -> },
  onToggleRow: (String) -> Unit,
  onMoveUp: (String) -> Unit,
  onMoveDown: (String) -> Unit,
  onReorderRows: (List<HomeFeedRowPref>) -> Unit,
  onResetDefault: () -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val haptic = LocalHapticFeedback.current
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary

  // Intentionally use remember (NOT rememberSaveable) so leaving & returning resets to By Source
  var mode by remember { mutableStateOf(HomeFeedSettingsMode.BY_SOURCE) }

  val catalogOnlyRows = remember(rows) { rows.filter { it.companyOrPlatform == null } }
  val addonRows = remember(catalogOnlyRows) {
    catalogOnlyRows.filter { with(HomeFeedCatalogs) { it.isAddonCatalog() } }
  }

  val builtInEntries =
    listOf(
      HomeSectionRowEntry(
        id = HomeFeedCatalogs.SECTION_CONTINUE_WATCHING,
        title = "Continue watching",
        enabled = showContinueWatching,
        isBuiltIn = true,
        testTag = "visible_section_continue_watching",
      ),
      HomeSectionRowEntry(
        id = HomeFeedCatalogs.SECTION_LIVE_NOW,
        title = "Live now",
        enabled = showLiveNow,
        isBuiltIn = true,
        testTag = "visible_section_live_now",
      ),
      HomeSectionRowEntry(
        id = HomeFeedCatalogs.SECTION_ACTORS,
        title = "Actors",
        enabled = showActors,
        isBuiltIn = true,
        testTag = "visible_section_actors",
      ),
      HomeSectionRowEntry(
        id = HomeFeedCatalogs.SECTION_PLATFORMS,
        title = "Streaming platforms",
        enabled = showPlatforms,
        isBuiltIn = true,
        testTag = "visible_section_platforms",
      ),
      HomeSectionRowEntry(
        id = HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES,
        title = "Production houses",
        enabled = showProductionHouses,
        isBuiltIn = true,
        testTag = "visible_section_production_houses",
      ),
    )

  val catalogById = remember(catalogOnlyRows) { catalogOnlyRows.associateBy { it.id } }
  val builtInById = builtInEntries.associateBy { it.id }

  val orderedFullIds =
    remember(homeSectionOrder, catalogOnlyRows) {
      HomeFeedCatalogs.mergeSectionOrder(homeSectionOrder, catalogOnlyRows)
    }

  val activeEntries =
    remember(orderedFullIds, builtInEntries, catalogOnlyRows, strings) {
      orderedFullIds.mapNotNull { id ->
        val builtIn = builtInById[id]
        if (builtIn != null) {
          builtIn.takeIf { it.enabled }
        } else {
          val row = catalogById[id] ?: return@mapNotNull null
          if (!row.enabled) return@mapNotNull null
          HomeSectionRowEntry(
            id = row.id,
            title = strings.localizedCatalogTitle(row.id, row.title),
            enabled = true,
            isBuiltIn = false,
            testTag = "home_feed_row_${row.id}",
          )
        }
      }
    }

  var localActiveEntries by remember { mutableStateOf(activeEntries) }
  var draggedId by remember { mutableStateOf<String?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val rowHeights = remember { mutableStateMapOf<String, Int>() }
  val latestLocalActive = rememberUpdatedState(localActiveEntries)

  LaunchedEffect(activeEntries, draggedId) {
    if (draggedId == null) {
      localActiveEntries = activeEntries
    }
  }

  val (vistaCatalogRows, addonGroupedRows) =
    remember(catalogOnlyRows) {
      val vista = mutableListOf<HomeFeedRowPref>()
      val addonGroups = linkedMapOf<String, MutableList<HomeFeedRowPref>>()
      catalogOnlyRows.forEach { row ->
        val groupLabel = HomeFeedCatalogs.normalizeSourceGroupLabel(row.sourceName)
        if (groupLabel == HomeFeedCatalogs.SOURCE_VISTA_TV) {
          vista.add(row)
        } else {
          addonGroups.getOrPut(groupLabel) { mutableListOf() }.add(row)
        }
      }
      vista to addonGroups
    }

  val heroCatalogOptions =
    remember(strings, catalogOnlyRows) {
      listOf(HomeFeedCatalogs.HERO_CATALOG_MIXED to strings.heroCatalogMixed) +
        catalogOnlyRows.map { row ->
          row.id to strings.localizedCatalogTitle(row.id, row.title)
        }
    }
  val selectedHeroLabel =
    heroCatalogOptions.firstOrNull { it.first == heroCatalogId }?.second ?: strings.heroCatalogMixed

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = bottomContentPadding.calculateBottomPadding() + 112.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // 1. Segmented 2-Mode Switcher at the very top of Home feed (above Addon catalogs)
    item(key = "home_feed_mode_switcher") {
      HomeFeedModeSegmentedSwitcher(
        selectedMode = mode,
        activeCount = activeEntries.size,
        onSelectMode = { mode = it },
      )
    }

    // 2. Mode-specific section list (inline master toggles live directly on each source header)
    if (mode == HomeFeedSettingsMode.ACTIVE_ORDER) {
      item(key = "home_feed_active_order_section") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SettingsSectionHeader(title = "Active order")
          Text(
            text = "Drag handles or use arrows to reorder enabled Home rows. Toggle any row off to hide it here.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
          if (localActiveEntries.isEmpty()) {
            SettingsGroupedCard {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "No active sections",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = fgColor,
                )
                Text(
                  text = "Switch to By Source to turn sections back on.",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                )
              }
            }
          } else {
            SettingsGroupedCard {
              localActiveEntries.forEachIndexed { idx, entry ->
                key(entry.id) {
                  val isDragging = draggedId == entry.id
                  val canMoveUp = idx > 0
                  val canMoveDown = idx in 0 until localActiveEntries.lastIndex

                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .onSizeChanged { rowHeights[entry.id] = it.height }
                        .graphicsLayer {
                          translationY = if (isDragging) dragOffsetY else 0f
                          val s = if (isDragging) 1.02f else 1f
                          scaleX = s
                          scaleY = s
                        }
                        .background(
                          if (isDragging) colors.accentBlue.copy(alpha = 0.14f)
                          else Color.Transparent
                        )
                        .minimumInteractiveComponentSize()
                        .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("home_feed_row_${entry.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.size(48.dp)
                          .clip(CircleShape)
                          .pointerInput(entry.id) {
                            awaitEachGesture {
                              val down = awaitFirstDown(requireUnconsumed = false)
                              down.consume()
                              draggedId = entry.id
                              dragOffsetY = 0f
                              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                              val pointerId = down.id
                              try {
                                while (true) {
                                  val event = awaitPointerEvent()
                                  val change =
                                    event.changes.firstOrNull { it.id == pointerId }
                                      ?: event.changes.firstOrNull()
                                  if (change == null || !change.pressed) break
                                  val dy = change.positionChange().y
                                  if (dy != 0f) {
                                    change.consume()
                                    dragOffsetY += dy
                                    val currentList = latestLocalActive.value
                                    val curIdx = currentList.indexOfFirst { it.id == entry.id }
                                    if (curIdx >= 0) {
                                      val rowH =
                                        (rowHeights[entry.id] ?: 132).coerceAtLeast(76).toFloat()
                                      if (dragOffsetY > rowH * 0.55f && curIdx < currentList.lastIndex) {
                                        val nextId = currentList[curIdx + 1].id
                                        val swapH =
                                          (rowHeights[nextId] ?: rowH.roundToInt()).toFloat()
                                        localActiveEntries =
                                          currentList.toMutableList().apply {
                                            add(curIdx + 1, removeAt(curIdx))
                                          }
                                        dragOffsetY -= swapH
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                      } else if (dragOffsetY < -rowH * 0.55f && curIdx > 0) {
                                        val prevId = currentList[curIdx - 1].id
                                        val swapH =
                                          (rowHeights[prevId] ?: rowH.roundToInt()).toFloat()
                                        localActiveEntries =
                                          currentList.toMutableList().apply {
                                            add(curIdx - 1, removeAt(curIdx))
                                          }
                                        dragOffsetY += swapH
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                      }
                                    }
                                  }
                                }
                              } finally {
                                if (draggedId == entry.id) {
                                  val finalIds = latestLocalActive.value.map { it.id }
                                  draggedId = null
                                  dragOffsetY = 0f
                                  onReorderActiveSections(finalIds)
                                }
                              }
                            }
                          }
                          .testTag("home_feed_drag_${entry.id}"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Hamburger,
                        contentDescription = "Drag to reorder ${entry.title}",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                      )
                    }

                    Text(
                      text = entry.title,
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                      ),
                      color = fgColor,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )

                    IconButton(
                      onClick = {
                        val current = localActiveEntries.toMutableList()
                        val i = current.indexOfFirst { it.id == entry.id }
                        if (i > 0) {
                          val t = current[i - 1]
                          current[i - 1] = current[i]
                          current[i] = t
                          localActiveEntries = current
                        }
                        onMoveActiveSection(entry.id, true)
                      },
                      enabled = canMoveUp,
                      modifier = Modifier.testTag("home_feed_up_${entry.id}"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ChevronUp,
                        contentDescription = "Move ${entry.title} up",
                        tint = fgColor.copy(alpha = if (canMoveUp) 0.88f else 0.22f),
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = {
                        val current = localActiveEntries.toMutableList()
                        val i = current.indexOfFirst { it.id == entry.id }
                        if (i in 0 until current.lastIndex) {
                          val t = current[i + 1]
                          current[i + 1] = current[i]
                          current[i] = t
                          localActiveEntries = current
                        }
                        onMoveActiveSection(entry.id, false)
                      },
                      enabled = canMoveDown,
                      modifier = Modifier.testTag("home_feed_down_${entry.id}"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.ChevronDown,
                        contentDescription = "Move ${entry.title} down",
                        tint = fgColor.copy(alpha = if (canMoveDown) 0.88f else 0.22f),
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    com.example.ui.components.VistaToggleSwitch(
                      checked = true,
                      onCheckedChange = { checked ->
                        if (!checked) {
                          localActiveEntries = localActiveEntries.filterNot { it.id == entry.id }
                        }
                        onSetSectionEnabled(entry.id, checked)
                      },
                      modifier = Modifier.testTag("home_feed_switch_${entry.id}"),
                    )
                  }
                  if (idx < localActiveEntries.lastIndex) {
                    SettingsGroupDivider(startIndent = 18.dp)
                  }
                }
              }
            }
          }
        }
      }
    } else {
      // Mode 2: By Source (default view) — Toggle switch ONLY (no drag handle, no arrows)
      item(key = "home_feed_source_vista_tv") {
        val totalVistaCount = builtInEntries.size + vistaCatalogRows.size
        val vistaAnyEnabled =
          if (vistaCatalogRows.isNotEmpty()) vistaCatalogRows.any { it.enabled }
          else builtInEntries.any { it.enabled }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          InlineSourceHeaderWithSwitch(
            title = HomeFeedCatalogs.SOURCE_VISTA_TV,
            count = totalVistaCount,
            checked = vistaAnyEnabled,
            onCheckedChange = { checked ->
              onToggleAddonSourceGroup(HomeFeedCatalogs.SOURCE_VISTA_TV, checked)
            },
            isAccentLabel = false,
            testTagPrefix = "home_feed_source_vista_tv",
          )
          SettingsGroupedCard {
            builtInEntries.forEachIndexed { idx, entry ->
              val toggleCallback: (Boolean) -> Unit =
                when (entry.id) {
                  HomeFeedCatalogs.SECTION_CONTINUE_WATCHING -> onShowContinueWatchingChange
                  HomeFeedCatalogs.SECTION_LIVE_NOW -> onShowLiveNowChange
                  HomeFeedCatalogs.SECTION_ACTORS -> onShowActorsChange
                  HomeFeedCatalogs.SECTION_PLATFORMS -> onShowPlatformsChange
                  HomeFeedCatalogs.SECTION_PRODUCTION_HOUSES -> onShowProductionHousesChange
                  else -> { checked -> onSetSectionEnabled(entry.id, checked) }
                }
              FlatVisibleSectionSwitchRow(
                title = entry.title,
                checked = entry.enabled,
                onCheckedChange = toggleCallback,
                testTag = entry.testTag,
              )
              if (idx < builtInEntries.lastIndex || vistaCatalogRows.isNotEmpty()) {
                SettingsGroupDivider(startIndent = 18.dp)
              }
            }

            vistaCatalogRows.forEachIndexed { idx, row ->
              val localizedTitle = strings.localizedCatalogTitle(row.id, row.title)
              FlatVisibleSectionSwitchRow(
                title = localizedTitle,
                checked = row.enabled,
                onCheckedChange = { onToggleRow(row.id) },
                testTag = "home_feed_source_row_${row.id}",
              )
              if (idx < vistaCatalogRows.lastIndex) {
                SettingsGroupDivider(startIndent = 18.dp)
              }
            }
          }
        }
      }

      if (addonGroupedRows.isNotEmpty()) {
        item(key = "home_feed_installed_addons_header") {
          SettingsSectionHeader(title = "Installed Addons")
        }
        addonGroupedRows.forEach { (groupName, groupRows) ->
          item(key = "home_feed_source_group_$groupName") {
            val displayName =
              if (groupName.equals("CNC", ignoreCase = true)) "CNC Verse" else groupName
            val safeTag = groupName.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            val groupAnyEnabled = groupRows.any { it.enabled }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              InlineSourceHeaderWithSwitch(
                title = displayName,
                count = groupRows.size,
                checked = groupAnyEnabled,
                onCheckedChange = { checked ->
                  onToggleAddonSourceGroup(groupName, checked)
                },
                isAccentLabel = true,
                testTagPrefix = "home_feed_source_group_$safeTag",
              )
              SettingsGroupedCard {
                groupRows.forEachIndexed { idx, row ->
                  val localizedTitle = strings.localizedCatalogTitle(row.id, row.title)
                  FlatVisibleSectionSwitchRow(
                    title = localizedTitle,
                    checked = row.enabled,
                    onCheckedChange = { onToggleRow(row.id) },
                    testTag = "home_feed_source_row_${row.id}",
                  )
                  if (idx < groupRows.lastIndex) {
                    SettingsGroupDivider(startIndent = 18.dp)
                  }
                }
              }
            }
          }
        }
      }
    }

    // 4. Hero Showcase Source dropdown
    item(key = "catalog_hero_dropdown") {
      SettingsGroupedCard {
        SettingsHeroCatalogSheetRow(
          icon = SolarIcons.Linear.Tv,
          title = strings.heroCatalogTitle,
          selectedLabel = selectedHeroLabel,
          options = heroCatalogOptions,
          selectedValue = heroCatalogId,
          onSelect = onHeroCatalogIdChange,
          testTag = "home_feed_hero_catalog_dropdown",
        )
      }
    }

    // 5. Reset to default button
    item(key = "catalog_reset_default") {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = settingsGroupedCardColor(colors),
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onResetDefault)
            .testTag("home_feed_reset_button"),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = "Reset to default",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
          )
        }
      }
    }
  }
}

@Composable
internal fun CatalogSizeCornerCurveSection(
  catalogSizeFraction: Float,
  catalogCornerRadiusDp: Float,
  entityHomeLayout: EntityHomeLayoutOption,
  highlightAlpha: Float = 0f,
  onCatalogSizeChange: (CatalogSizeOption) -> Unit,
  onCatalogSizeFractionChange: (Float) -> Unit,
  onCatalogCornerRadiusChange: (Float) -> Unit,
  onEntityHomeLayoutChange: (EntityHomeLayoutOption) -> Unit,
) {
  val colors = NovaTheme.colors
  var draftCornerRadius by remember(catalogCornerRadiusDp) {
    mutableFloatStateOf(catalogCornerRadiusDp.coerceIn(0f, 26f))
  }
  var draftSizeFraction by remember(catalogSizeFraction) {
    mutableFloatStateOf(catalogSizeFraction.coerceIn(0f, 1f))
  }
  var previewIsLandscape by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SettingsSectionHeader(
      title = "Card Size & Corner Curve",
      highlightAlpha = highlightAlpha,
    )
    SettingsGroupedCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val activePreset = CatalogSizeOption.nearestPreset(draftSizeFraction)
          val livePosterWidthDp = CatalogSizeOption.posterWidthForFraction(draftSizeFraction)
          val liveLandscapeWidthDp = CatalogSizeOption.landscapeWidthForFraction(draftSizeFraction)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Catalog Size",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = colors.textPrimary,
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = colors.accentBlue.copy(alpha = 0.14f),
            ) {
              Text(
                text = "${livePosterWidthDp.roundToInt()} / ${liveLandscapeWidthDp.roundToInt()} dp",
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                color = colors.accentBlue,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          LazyRow(
            modifier = Modifier.iosHorizontalOverscroll(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(CatalogSizeOption.entries, key = { it.name }) { sizeOpt ->
              val active = sizeOpt == activePreset
              val bg by animateColorAsState(
                targetValue = if (active) colors.pillActiveBg else colors.pillInactiveBg,
                label = "catSizeBg",
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = bg,
                border = if (active) null else BorderStroke(0.85.dp, colors.buttonBorder),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                      draftSizeFraction = sizeOpt.sliderFraction
                      onCatalogSizeChange(sizeOpt)
                    }
                    .testTag("catalog_size_${sizeOpt.name.lowercase()}"),
              ) {
                Text(
                  text = sizeOpt.label,
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                  color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
              }
            }
          }
          Slider(
            value = draftSizeFraction,
            onValueChange = { draftSizeFraction = it.coerceIn(0f, 1f) },
            onValueChangeFinished = {
              onCatalogSizeFractionChange(draftSizeFraction.coerceIn(0f, 1f))
            },
            valueRange = 0f..1f,
            colors =
              SliderDefaults.colors(
                thumbColor = colors.accentBlue,
                activeTrackColor = colors.accentBlue,
                inactiveTrackColor = colors.buttonBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("catalog_size_slider"),
          )
          Text(
            text = "Fine-tune from Small (${CatalogSizeOption.MIN_POSTER_WIDTH_DP.toInt()}dp) up to Large (${CatalogSizeOption.MAX_POSTER_WIDTH_DP.toInt()}dp max cap). Syncs live across Home & Library.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
          )
        }

        SettingsGroupDivider(startIndent = 0.dp)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Production Houses & Platforms on Home",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EntityHomeLayoutOption.entries.forEach { layoutOpt ->
              val active = layoutOpt == entityHomeLayout
              val bg by animateColorAsState(
                targetValue = if (active) colors.pillActiveBg else colors.pillInactiveBg,
                label = "entityHomeStyleBg",
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = bg,
                border = if (active) null else BorderStroke(0.85.dp, colors.buttonBorder),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onEntityHomeLayoutChange(layoutOpt) }
                    .testTag("entity_home_layout_${layoutOpt.name.lowercase()}"),
              ) {
                Text(
                  text = layoutOpt.label,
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

        SettingsGroupDivider(startIndent = 0.dp)

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Corner Curve",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = colors.textPrimary,
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = colors.accentBlue.copy(alpha = 0.14f),
            ) {
              Text(
                text = "${draftCornerRadius.roundToInt()} dp",
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                color = colors.accentBlue,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          Slider(
            value = draftCornerRadius,
            onValueChange = { draftCornerRadius = it },
            onValueChangeFinished = {
              onCatalogCornerRadiusChange(draftCornerRadius.roundToInt().toFloat().coerceIn(0f, 26f))
            },
            valueRange = 0f..26f,
            colors =
              SliderDefaults.colors(
                thumbColor = colors.accentBlue,
                activeTrackColor = colors.accentBlue,
                inactiveTrackColor = colors.buttonBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("catalog_corner_curve_slider"),
          )
          val livePosterWidthDp = CatalogSizeOption.posterWidthForFraction(draftSizeFraction)
          val liveLandscapeWidthDp = CatalogSizeOption.landscapeWidthForFraction(draftSizeFraction)
          val activePreset = CatalogSizeOption.nearestPreset(draftSizeFraction)
          val activePreviewWidthDp = if (previewIsLandscape) liveLandscapeWidthDp else livePosterWidthDp
          val activePreviewAspect = if (previewIsLandscape) 16f / 9f else 2f / 3f
          val activePreviewLabel = if (previewIsLandscape) "Landscape" else "Portrait"

          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Compact Portrait | Landscape segmented pill toggle
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = colors.pillInactiveBg,
              border = BorderStroke(0.85.dp, colors.buttonBorder),
              modifier = Modifier.testTag("catalog_preview_orientation_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                listOf(false to "Portrait", true to "Landscape").forEach { (isLand, label) ->
                  val selected = previewIsLandscape == isLand
                  val pillBg by animateColorAsState(
                    targetValue = if (selected) colors.pillActiveBg else Color.Transparent,
                    label = "previewOrientationBg",
                  )
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = pillBg,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { previewIsLandscape = isLand }
                        .testTag(if (isLand) "catalog_preview_landscape" else "catalog_preview_portrait"),
                  ) {
                    Text(
                      text = label,
                      style =
                        MaterialTheme.typography.labelMedium.copy(
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                      color = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
                      modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                  }
                }
              }
            }

            // True 1:1 unscaled preview card centered at the exact Home dp width & curve radius
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(vertical = 2.dp)
                  .testTag("catalog_corner_live_preview"),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                shape = RoundedCornerShape(draftCornerRadius.dp),
                color = Color(0xFF141824),
                border = BorderStroke(0.85.dp, colors.accentBlue.copy(alpha = 0.48f)),
                shadowElevation = 6.dp,
                modifier =
                  Modifier.width(activePreviewWidthDp.dp)
                    .aspectRatio(activePreviewAspect),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxSize().background(
                      if (previewIsLandscape) {
                        Brush.linearGradient(
                          listOf(
                            colors.gradientAccent.copy(alpha = 0.65f),
                            Color(0xFF1A1B22),
                            colors.accentBlue.copy(alpha = 0.55f),
                          )
                        )
                      } else {
                        Brush.linearGradient(
                          listOf(
                            colors.accentBlue.copy(alpha = 0.72f),
                            Color(0xFF18181B),
                            colors.gradientAccent.copy(alpha = 0.45f),
                          )
                        )
                      }
                    ),
                ) {
                  if (previewIsLandscape) {
                    Box(
                      modifier =
                        Modifier.fillMaxSize().background(
                          Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.46f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.72f),
                          )
                        )
                    )
                    Text(
                      text = "VISTA TV",
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontSize = 12.sp,
                          fontWeight = FontWeight.ExtraBold,
                          letterSpacing = 0.5.sp,
                        ),
                      color = Color.White,
                      modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 10.dp),
                    )
                  } else {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color.Black.copy(alpha = 0.72f),
                      modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
                    ) {
                      Text(
                        text = "8.7",
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                          ),
                        color = Color(0xFFFFD60A),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                    Text(
                      text = "VISTA",
                      style =
                        MaterialTheme.typography.labelMedium.copy(
                          fontFamily = JetBrainsMonoFamily,
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = Color.White.copy(alpha = 0.92f),
                      modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
                    )
                  }
                }
              }
            }

            Text(
              text = "$activePreviewLabel · ${activePreviewWidthDp.roundToInt()} dp · ${draftCornerRadius.roundToInt()} dp curve (${activePreset.label})",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              modifier = Modifier.testTag("catalog_preview_caption"),
            )
          }
        }
      }
    }
  }
}
