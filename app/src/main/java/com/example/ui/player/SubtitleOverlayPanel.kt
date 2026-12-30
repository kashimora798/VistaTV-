package com.example.ui.player

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.data.model.AddonSubtitleOption
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.formatSubtitleOffset
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor

/**
 * Configures any Dialog window for true edge-to-edge AMOLED presentation with zero white bars,
 * zero navigation bar divider, and disabled system contrast scrims across Android 7–16+.
 */
@Suppress("DEPRECATION")
@Composable
private fun EdgeToEdgeAmoledDialogWindowEffect() {
  val view = LocalView.current
  SideEffect {
    val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
    runCatching {
      WindowCompat.setDecorFitsSystemWindows(window, false)
      window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
      window.setBackgroundDrawableResource(android.R.color.transparent)
      window.statusBarColor = android.graphics.Color.TRANSPARENT
      window.navigationBarColor = android.graphics.Color.TRANSPARENT
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
        val attrs = window.attributes
        attrs.layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        window.attributes = attrs
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
      }
      val controller = WindowCompat.getInsetsController(window, window.decorView)
      controller.isAppearanceLightStatusBars = false
      controller.isAppearanceLightNavigationBars = false
    }
  }
}

/**
 * Exact iOS-style Floating AMOLED Subtitle Overlay:
 * - Zero white bars/lines/borders on Dialog window, system bars, or overlay surface
 * - Bold & horizontally centered `Subtitles` heading in both Portrait & Landscape
 * - Compact Landscape proportions + smaller `LIVE PREVIEW` so Active Tracks scrolls generously
 * - Uniform rounded `24.dp × 16.dp` FlagCDN country flags cached via Coil
 * - Two-level Re:Otaku language drill-down grouped strictly by addon + 8 Reikai Style sub-pages
 */
@Composable
internal fun FloatingSubtitleOverlayDialog(
  isFullscreen: Boolean,
  subtitleTracks: List<SubtitleTrackOption>,
  selectedSubtitleTrackId: String?,
  subtitleStyle: SubtitleStyleConfig,
  addonSubtitles: List<AddonSubtitleOption> = emptyList(),
  isLoadingAddonSubtitles: Boolean = false,
  downloadingAddonSubId: String? = null,
  addonSubtitlesError: String? = null,
  onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit,
  onPreviewSubtitleStyle: (SubtitleStyleConfig) -> Unit = {},
  onUpdateSubtitleStyle: (SubtitleStyleConfig) -> Unit,
  onLoadLocalSubtitle: () -> Unit = {},
  onImportCustomFont: () -> Unit = {},
  onRefreshAddonSubtitles: () -> Unit = {},
  onSelectAddonSubtitle: (AddonSubtitleOption) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  var draftStyle by remember { mutableStateOf(subtitleStyle.sanitized()) }
  LaunchedEffect(subtitleStyle) {
    draftStyle = subtitleStyle.sanitized()
  }

  val embeddedTracks = remember(subtitleTracks) { subtitleTracks.filter { !it.isExternal } }
  val externalTracks = remember(subtitleTracks) { subtitleTracks.filter { it.isExternal } }
  val activeTrack = subtitleTracks.firstOrNull { it.id == selectedSubtitleTrackId }

  var selectedTab by remember { mutableIntStateOf(0) } // 0=Tracks, 1=Style, 2=Sync
  var selectedLangCode by remember { mutableStateOf<String?>(null) }
  var styleSubPage by remember { mutableStateOf<SubtitleStyleSubPage?>(null) }

  val groupedByLanguage =
    remember(addonSubtitles, draftStyle.preferredLanguage, draftStyle.secondaryPreferredLanguage) {
      PlayerStartupSubtitles.groupAddonSubtitles(
        items = addonSubtitles,
        preferredLanguage = draftStyle.preferredLanguage,
        secondaryPreferredLanguage = draftStyle.secondaryPreferredLanguage,
      )
    }

  val handlePreview: (SubtitleStyleConfig) -> Unit = { next ->
    val safe = next.sanitized()
    draftStyle = safe
    onPreviewSubtitleStyle(safe)
  }

  val handleCommit: (SubtitleStyleConfig) -> Unit = { next ->
    val safe = next.sanitized()
    draftStyle = safe
    onPreviewSubtitleStyle(safe)
    onUpdateSubtitleStyle(safe)
  }

  val statusText =
    when {
      activeTrack != null && activeTrack.isExternal ->
        "${activeTrack.label} · ${activeTrack.sourceLabel ?: "External"}"
      activeTrack != null ->
        "${activeTrack.label} · Embedded"
      else -> "Off · Subtitles hidden"
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    EdgeToEdgeAmoledDialogWindowEffect()
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.62f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(
            horizontal = if (isFullscreen) 16.dp else 12.dp,
            vertical = if (isFullscreen) 10.dp else 20.dp,
          ),
      contentAlignment = Alignment.Center,
    ) {
      val useLandscapeSplit = isFullscreen || maxWidth >= 600.dp || maxWidth > maxHeight
      val fixedPanelHeight =
        if (useLandscapeSplit) (maxHeight * 0.88f).coerceAtMost(460.dp).coerceAtLeast(300.dp)
        else (maxHeight * 0.78f).coerceAtMost(700.dp).coerceAtLeast(460.dp)

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = IosOverlaySheetColor,
        border = null,
        shadowElevation = 24.dp,
        modifier =
          Modifier.fillMaxWidth(if (useLandscapeSplit) 0.92f else 1f)
            .widthIn(max = if (useLandscapeSplit) 820.dp else 408.dp)
            .height(fixedPanelHeight)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .testTag("player_subtitles_dialog"),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          // Bold & horizontally centered header in BOTH Portrait and Landscape
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .padding(
                  horizontal = 8.dp,
                  vertical = if (useLandscapeSplit) 3.dp else 6.dp,
                ),
          ) {
            Column(
              modifier = Modifier.align(Alignment.Center).padding(horizontal = 52.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "Subtitles",
                fontSize = if (useLandscapeSplit) 15.5.sp else 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                textAlign = TextAlign.Center,
              )
              Text(
                text = statusText,
                fontSize = if (useLandscapeSplit) 11.sp else 11.5.sp,
                color = IosLabelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier =
                Modifier.align(Alignment.CenterEnd)
                  .testTag("subtitle_overlay_close_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(if (useLandscapeSplit) 28.dp else 30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Close,
                  contentDescription = "Close subtitles",
                  tint = Color.White.copy(alpha = 0.88f),
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          }

          if (useLandscapeSplit) {
            // Compact Landscape split: Left (~42%) smaller pinned preview + generous Active Tracks list
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f, fill = true)
                  .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 2.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(
                modifier = Modifier.weight(0.42f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PinnedGradientPreviewCard(
                  style = draftStyle,
                  isCompactLandscape = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .weight(1f, fill = true)
                      .iosVerticalOverscroll()
                      .verticalScroll(rememberScrollState()),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  ActiveLoadedTracksGroup(
                    embeddedTracks = embeddedTracks,
                    externalTracks = externalTracks,
                    selectedSubtitleTrackId = selectedSubtitleTrackId,
                    accentColor = colors.accentBlue,
                    compact = true,
                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                    onLoadLocalSubtitle = onLoadLocalSubtitle,
                  )
                }
              }

              Column(
                modifier = Modifier.weight(0.58f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                IosSegmentedTabBar(
                  labels = listOf("Tracks", "Style", "Sync"),
                  selectedIndex = selectedTab,
                  barHeight = 34.dp,
                  onSelect = { selectedTab = it },
                )
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .weight(1f, fill = true)
                      .iosVerticalOverscroll()
                      .verticalScroll(rememberScrollState())
                      .padding(bottom = 4.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  when (selectedTab) {
                    0 ->
                      TracksTabContent(
                        showLocalAndOff = false,
                        compact = true,
                        embeddedTracks = embeddedTracks,
                        externalTracks = externalTracks,
                        selectedSubtitleTrackId = selectedSubtitleTrackId,
                        groupedByLanguage = groupedByLanguage,
                        selectedLangCode = selectedLangCode,
                        isLoadingAddonSubtitles = isLoadingAddonSubtitles,
                        downloadingAddonSubId = downloadingAddonSubId,
                        addonSubtitlesError = addonSubtitlesError,
                        accentColor = colors.accentBlue,
                        onOpenLanguage = { selectedLangCode = it },
                        onSelectSubtitleTrack = onSelectSubtitleTrack,
                        onLoadLocalSubtitle = onLoadLocalSubtitle,
                        onRefreshAddonSubtitles = onRefreshAddonSubtitles,
                        onSelectAddonSubtitle = onSelectAddonSubtitle,
                      )
                    1 ->
                      SubtitleStyleTabContent(
                        style = draftStyle,
                        subPage = styleSubPage,
                        accentColor = colors.accentBlue,
                        onOpenSubPage = { styleSubPage = it },
                        onPreviewStyle = handlePreview,
                        onCommitStyle = handleCommit,
                        onImportCustomFont = onImportCustomFont,
                      )
                    else ->
                      SubtitleSyncTabContent(
                        syncOffsetMs = draftStyle.syncOffsetMs,
                        accentColor = colors.accentBlue,
                        onChangeOffset = { next ->
                          handleCommit(draftStyle.copy(syncOffsetMs = next.coerceIn(-30_000L, 30_000L)))
                        },
                      )
                  }
                }
              }
            }
          } else {
            // Portrait: pinned Live Preview + 38dp Segmented Tabs + fixed-height scrollable tab body below
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              PinnedGradientPreviewCard(
                style = draftStyle,
                isCompactLandscape = false,
                modifier = Modifier.fillMaxWidth(),
              )
              IosSegmentedTabBar(
                labels = listOf("Tracks", "Style", "Sync"),
                selectedIndex = selectedTab,
                barHeight = 38.dp,
                onSelect = { selectedTab = it },
              )
            }
            Spacer(Modifier.height(10.dp))
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f, fill = true)
                  .iosVerticalOverscroll()
                  .verticalScroll(rememberScrollState())
                  .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              when (selectedTab) {
                0 ->
                  TracksTabContent(
                    showLocalAndOff = true,
                    compact = false,
                    embeddedTracks = embeddedTracks,
                    externalTracks = externalTracks,
                    selectedSubtitleTrackId = selectedSubtitleTrackId,
                    groupedByLanguage = groupedByLanguage,
                    selectedLangCode = selectedLangCode,
                    isLoadingAddonSubtitles = isLoadingAddonSubtitles,
                    downloadingAddonSubId = downloadingAddonSubId,
                    addonSubtitlesError = addonSubtitlesError,
                    accentColor = colors.accentBlue,
                    onOpenLanguage = { selectedLangCode = it },
                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                    onLoadLocalSubtitle = onLoadLocalSubtitle,
                    onRefreshAddonSubtitles = onRefreshAddonSubtitles,
                    onSelectAddonSubtitle = onSelectAddonSubtitle,
                  )
                1 ->
                  SubtitleStyleTabContent(
                    style = draftStyle,
                    subPage = styleSubPage,
                    accentColor = colors.accentBlue,
                    onOpenSubPage = { styleSubPage = it },
                    onPreviewStyle = handlePreview,
                    onCommitStyle = handleCommit,
                    onImportCustomFont = onImportCustomFont,
                  )
                else ->
                  SubtitleSyncTabContent(
                    syncOffsetMs = draftStyle.syncOffsetMs,
                    accentColor = colors.accentBlue,
                    onChangeOffset = { next ->
                      handleCommit(draftStyle.copy(syncOffsetMs = next.coerceIn(-30_000L, 30_000L)))
                    },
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
private fun ActiveLoadedTracksGroup(
  embeddedTracks: List<SubtitleTrackOption>,
  externalTracks: List<SubtitleTrackOption>,
  selectedSubtitleTrackId: String?,
  accentColor: Color,
  compact: Boolean,
  onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit,
  onLoadLocalSubtitle: () -> Unit,
) {
  val rowMinH = if (compact) 42.dp else 48.dp
  val rowPadV = if (compact) 8.dp else 10.dp

  IosGroupCard {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = rowMinH)
          .clickable { onSelectSubtitleTrack(null) }
          .padding(horizontal = 12.dp, vertical = rowPadV)
          .testTag("subtitle_track_off"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        Box(
          modifier =
            Modifier.size(width = 24.dp, height = 16.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color.White.copy(alpha = 0.08f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Close,
            contentDescription = "Off",
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(10.dp),
          )
        }
        Text(
          text = "Off",
          fontSize = if (compact) 13.sp else 14.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White,
        )
      }
      if (selectedSubtitleTrackId == null) {
        Text(text = "✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
      }
    }
  }

  if (embeddedTracks.isNotEmpty()) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      IosSectionLabel("Embedded / Stream")
      IosGroupCard {
        embeddedTracks.forEachIndexed { idx, track ->
          if (idx > 0) IosHairline()
          SimpleTrackRow(
            langCode = track.language.orEmpty(),
            title = track.label,
            subtitle = listOfNotNull(track.language?.uppercase(), "Embedded").joinToString(" · "),
            selected = selectedSubtitleTrackId == track.id,
            accentColor = accentColor,
            compact = compact,
            onClick = { onSelectSubtitleTrack(track) },
            testTag = "subtitle_track_item_$idx",
          )
        }
      }
    }
  }

  if (externalTracks.isNotEmpty()) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      IosSectionLabel("Loaded / Downloaded")
      IosGroupCard {
        externalTracks.forEachIndexed { idx, track ->
          if (idx > 0) IosHairline()
          SimpleTrackRow(
            langCode = track.language.orEmpty(),
            title = track.label,
            subtitle = track.sourceLabel ?: "Loaded",
            selected = selectedSubtitleTrackId == track.id,
            accentColor = accentColor,
            compact = compact,
            onClick = { onSelectSubtitleTrack(track) },
            testTag = "external_subtitle_track_item_$idx",
          )
        }
      }
    }
  }

  IosGroupCard {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = rowMinH)
          .clickable(onClick = onLoadLocalSubtitle)
          .padding(horizontal = 12.dp, vertical = rowPadV)
          .testTag("load_local_subtitle_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Import From Device (.srt / .vtt)",
        fontSize = if (compact) 12.5.sp else 14.sp,
        fontWeight = FontWeight.Medium,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(text = "›", fontSize = 17.sp, color = IosLabelTertiary)
    }
  }
}

@Composable
private fun SimpleTrackRow(
  langCode: String,
  title: String,
  subtitle: String?,
  selected: Boolean,
  accentColor: Color,
  compact: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = if (compact) 42.dp else 48.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 7.dp else 10.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    CountryFlagBadge(langCode = langCode)
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontSize = if (compact) 12.5.sp else 13.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          fontSize = if (compact) 10.sp else 11.sp,
          color = IosLabelSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (selected) {
      Text(text = "✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
    }
  }
}

@Composable
private fun TracksTabContent(
  showLocalAndOff: Boolean,
  compact: Boolean,
  embeddedTracks: List<SubtitleTrackOption>,
  externalTracks: List<SubtitleTrackOption>,
  selectedSubtitleTrackId: String?,
  groupedByLanguage: List<Pair<String, List<AddonSubtitleOption>>>,
  selectedLangCode: String?,
  isLoadingAddonSubtitles: Boolean,
  downloadingAddonSubId: String?,
  addonSubtitlesError: String?,
  accentColor: Color,
  onOpenLanguage: (String?) -> Unit,
  onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit,
  onLoadLocalSubtitle: () -> Unit,
  onRefreshAddonSubtitles: () -> Unit,
  onSelectAddonSubtitle: (AddonSubtitleOption) -> Unit,
) {
  if (selectedLangCode != null) {
    val matchingGroup =
      groupedByLanguage.firstOrNull { (_, items) ->
        items.any { PlayerStartupSubtitles.normalizeSubtitleLanguageKey(it.langCode) == selectedLangCode }
      }
    val langLabel = matchingGroup?.first ?: PlayerStartupSubtitles.canonicalLanguageDisplayName(selectedLangCode)
    val langItems = matchingGroup?.second.orEmpty()
    val groupedByAddon =
      remember(langItems) {
        val map = LinkedHashMap<String, MutableList<AddonSubtitleOption>>()
        langItems.forEach { item ->
          map.getOrPut(item.addonName.ifBlank { "Addon" }) { mutableListOf() }.add(item)
        }
        map.entries.map { it.key to it.value }
      }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      IosBackHeader(
        backLabel = "Tracks",
        title = langLabel,
        langCodeForFlag = selectedLangCode,
        accentColor = accentColor,
        trailingText = "${langItems.size} file${if (langItems.size == 1) "" else "s"}",
        onBack = { onOpenLanguage(null) },
        backTestTag = "tracks_lang_back_button",
      )

      if (groupedByAddon.isEmpty()) {
        IosGroupCard {
          Text(
            text = "No subtitle files found for $langLabel.",
            fontSize = 13.sp,
            color = IosLabelSecondary,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        groupedByAddon.forEach { (addonName, items) ->
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            IosSectionLabel(addonName)
            IosGroupCard {
              items.forEachIndexed { idx, item ->
                if (idx > 0) IosHairline()
                val isDownloading = downloadingAddonSubId == item.id
                val isDownloaded = externalTracks.any { it.id == item.id }
                val isActive = selectedSubtitleTrackId == item.id
                val fmt = if (item.isVtt) "VTT" else "SRT"
                val displayName =
                  item.releaseName?.takeIf { it.isNotBlank() }
                    ?: "${item.langLabel} · $fmt #${idx + 1}"

                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = if (compact) 46.dp else 52.dp)
                      .clickable(enabled = !isDownloading) { onSelectAddonSubtitle(item) }
                      .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 8.dp else 10.dp)
                      .testTag("addon_subtitle_item_${item.langCode}_$idx"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = displayName,
                      fontSize = if (compact) 12.5.sp else 13.sp,
                      fontWeight = FontWeight.Medium,
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                      modifier = Modifier.padding(top = 2.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      if (!item.downloadsLabel.isNullOrBlank()) {
                        Text(text = "↓ ${item.downloadsLabel}", fontSize = 10.5.sp, color = IosLabelSecondary)
                      } else {
                        Text(text = fmt, fontSize = 10.5.sp, color = IosLabelSecondary)
                      }
                      if (!item.tag.isNullOrBlank()) {
                        Box(
                          modifier =
                            Modifier.clip(RoundedCornerShape(4.dp))
                              .background(Color(0xFF30D158).copy(alpha = 0.14f))
                              .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                          Text(
                            text = item.tag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF30D158),
                          )
                        }
                      }
                    }
                  }
                  when {
                    isDownloading ->
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                      }
                    isActive ->
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(999.dp))
                            .background(accentColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text(
                          text = "✓ Active",
                          fontSize = 11.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = contrastingOnColor(accentColor),
                        )
                      }
                    isDownloaded ->
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text(text = "Select", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                      }
                    else ->
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text(text = "↓ Download", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                      }
                  }
                }
              }
            }
          }
        }
      }
    }
    return
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (showLocalAndOff) {
      ActiveLoadedTracksGroup(
        embeddedTracks = embeddedTracks,
        externalTracks = externalTracks,
        selectedSubtitleTrackId = selectedSubtitleTrackId,
        accentColor = accentColor,
        compact = compact,
        onSelectSubtitleTrack = onSelectSubtitleTrack,
        onLoadLocalSubtitle = onLoadLocalSubtitle,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IosSectionLabel("Online Subtitles by Language")
        IconButton(
          onClick = onRefreshAddonSubtitles,
          enabled = !isLoadingAddonSubtitles,
          modifier = Modifier.testTag("refresh_addon_subtitles_button"),
        ) {
          if (isLoadingAddonSubtitles) {
            CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          } else {
            Icon(
              imageVector = SolarIcons.Linear.Refresh,
              contentDescription = "Refresh addon subtitles",
              tint = accentColor,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }

      IosGroupCard {
        when {
          isLoadingAddonSubtitles && groupedByLanguage.isEmpty() ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
              Text(text = "Fetching addon subtitles…", fontSize = 13.sp, color = IosLabelSecondary)
            }
          groupedByLanguage.isEmpty() ->
            Text(
              text =
                addonSubtitlesError
                  ?: "No online subtitles yet. Enable a subtitle addon (e.g. OpenSubtitles v3) or tap Refresh.",
              fontSize = 12.5.sp,
              color = IosLabelSecondary,
              modifier = Modifier.padding(14.dp),
            )
          else ->
            groupedByLanguage.forEachIndexed { idx, (langName, items) ->
              if (idx > 0) IosHairline()
              val langCode = PlayerStartupSubtitles.normalizeSubtitleLanguageKey(items.firstOrNull()?.langCode)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = if (compact) 42.dp else 48.dp)
                    .clickable { onOpenLanguage(langCode) }
                    .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 8.dp else 10.dp)
                    .testTag("tracks_lang_row_$langCode"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  CountryFlagBadge(langCode = langCode)
                  Text(
                    text = langName,
                    fontSize = if (compact) 13.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                  ) {
                    Text(text = items.size.toString(), fontSize = 11.5.sp, color = IosLabelSecondary)
                  }
                  Text(text = "›", fontSize = 17.sp, color = IosLabelTertiary)
                }
              }
            }
        }
      }
    }
  }
}

@Composable
private fun SubtitleSyncTabContent(
  syncOffsetMs: Long,
  accentColor: Color,
  onChangeOffset: (Long) -> Unit,
) {
  IosGroupCard {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "SUBTITLE DELAY",
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = IosLabelSecondary,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
      ) {
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(42.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.10f))
              .clickable { onChangeOffset(syncOffsetMs - 100L) }
              .testTag("subtitle_sync_minus_01"),
          contentAlignment = Alignment.Center,
        ) {
          Text(text = "−", fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
        Text(
          text = formatSubtitleOffset(syncOffsetMs),
          fontFamily = JetBrainsMonoFamily,
          fontSize = 26.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          modifier = Modifier.widthIn(min = 100.dp).testTag("subtitle_sync_value"),
          textAlign = TextAlign.Center,
        )
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(42.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.10f))
              .clickable { onChangeOffset(syncOffsetMs + 100L) }
              .testTag("subtitle_sync_plus_01"),
          contentAlignment = Alignment.Center,
        ) {
          Text(text = "+", fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 280.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IosChoicePill(
          label = "−1 s",
          selected = false,
          accentColor = accentColor,
          onClick = { onChangeOffset(syncOffsetMs - 1_000L) },
          modifier = Modifier.weight(1f).testTag("subtitle_sync_minus_1"),
        )
        IosChoicePill(
          label = "Reset",
          selected = true,
          accentColor = accentColor,
          onClick = { onChangeOffset(0L) },
          modifier = Modifier.weight(1f).testTag("subtitle_sync_reset"),
        )
        IosChoicePill(
          label = "+1 s",
          selected = false,
          accentColor = accentColor,
          onClick = { onChangeOffset(syncOffsetMs + 1_000L) },
          modifier = Modifier.weight(1f).testTag("subtitle_sync_plus_1"),
        )
      }
      Text(
        text = "Plus shows subtitles later, minus earlier. Works for downloaded and local .srt / .vtt files.",
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        color = IosLabelSecondary,
        textAlign = TextAlign.Center,
      )
    }
  }
}
