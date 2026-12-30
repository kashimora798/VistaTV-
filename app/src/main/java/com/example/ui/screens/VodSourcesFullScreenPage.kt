package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VodTitleLogoOrText
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.PlusJakartaDisplayFamily
import kotlinx.coroutines.delay

/**
 * Full-Screen Streaming Sources view redesigned to the iOS 18 Dark Inset-Grouped design system:
 * 1. Top bar: Back chevron, "Streaming Sources" (16sp SemiBold), 36dp #1C1C1E refresh button (360° spin).
 * 2. Scrollable body (16dp horizontal padding, 12dp spacing):
 *    - 168dp Hero Banner with bottom scrim, bottom-left glass pill ("Playing · <res>"), bottom-right runtime.
 *    - Animated 5-slot Segmented Control + Horizontal Provider Pills + Search & Sort Row.
 *    - Highlighted Selected Stream Card (#1C1C1E, 1dp #0A84FF@75% border, 40dp white check circle).
 *    - "AVAILABLE STREAMS" header above the #1C1C1E inset-grouped GroupedStreamCard list.
 */
@Composable
fun VodSourcesFullScreenPage(
  title: String,
  heroBackdropUrl: String?,
  heroLogoUrl: String?,
  isLoading: Boolean,
  sourceResults: List<VodSourceResult>,
  activeStreamUrl: String?,
  showSourceLogos: Boolean = true,
  onRefresh: () -> Unit,
  onBack: () -> Unit,
  onSelectStream: (VodStreamItem) -> Unit,
  onSaveDownload: (VodStreamItem) -> Unit,
  modifier: Modifier = Modifier,
  runtimeLabel: String? = null,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val qualityOptions = remember { listOf("All", "4K", "1080p", "720p", "480p") }
  var selectedQuality by remember { mutableStateOf("All") }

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
  val totalStreamCount = remember(playableSources) { playableSources.sumOf { iosPlayableCountOf(it) } }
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

  var filterQuery by remember { mutableStateOf("") }
  var selectedSort by remember { mutableStateOf(IosSourcesSortOption.BEST) }
  var listReady by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(120L)
    listReady = true
  }

  var refreshTargetRotation by remember { mutableFloatStateOf(0f) }
  val refreshRotation by
    animateFloatAsState(
      targetValue = refreshTargetRotation,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
      label = "fs_refresh_spin",
    )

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
    remember(listReady, activeSources, selectedProvider, selectedQuality, filterQuery, selectedSort) {
      if (!listReady) return@remember emptyList()
      iosFilterAndSortGroupedCards(
        activeSources = activeSources,
        selectedProvider = selectedProvider,
        selectedQuality = selectedQuality,
        filterQuery = filterQuery,
        sortOption = selectedSort,
      )
    }

  val selectedStreamItem =
    remember(sourceResults, groupedCards, activeStreamUrl) {
      val playableItems =
        sourceResults.flatMap { src ->
          if (src.isCloudStream) src.streams
          else src.streams.filterNot { VodStreamParser.isPromotionalNonStream(it) }
        }
      if (!activeStreamUrl.isNullOrBlank()) {
        playableItems.firstOrNull { it.stream.url == activeStreamUrl }
      } else {
        null
      } ?: groupedCards.firstOrNull()?.variants?.firstOrNull()
        ?: playableItems.firstOrNull()
    }

  // Exclude single-variant cards that exactly duplicate the highlighted Selected Stream Card.
  // Multi-variant cards stay in Available Streams so users can switch resolution & audio combos.
  val availableCards =
    remember(groupedCards, selectedStreamItem) {
      if (selectedStreamItem == null) {
        groupedCards
      } else {
        groupedCards.filterNot { card ->
          card.variants.size == 1 && card.variants.first().stream.url == selectedStreamItem.stream.url
        }
      }
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(IosSourcesColors.Background)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("vod_sources_fullscreen_page"),
  ) {
    // Top bar: Back chevron, "Streaming Sources" (16sp SemiBold), 36dp #1C1C1E refresh button with 360° spin
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onBack)
            .testTag("sources_fullscreen_close"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = SolarIcons.Linear.ArrowLeft,
          contentDescription = "Back",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }

      Text(
        text = "Streaming Sources",
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(IosSourcesColors.GroupContainer)
            .clickable {
              refreshTargetRotation += 360f
              onRefresh()
            }
            .testTag("sources_fullscreen_refresh"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = SolarIcons.Linear.Refresh,
          contentDescription = "Refresh sources",
          tint = Color.White,
          modifier =
            Modifier.size(17.dp)
              .graphicsLayer { rotationZ = refreshRotation },
        )
      }
    }

    // Scrollable body (16dp horizontal padding; 0dp gap inside grouped stream list)
    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f).iosVerticalOverscroll(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
    ) {
      // 1. Hero Banner (168dp, RoundedCornerShape(16dp)) with bottom scrim + Playing pill + runtime
      item(key = "fs_hero_banner") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF1C1C1E),
          border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.10f)),
          modifier =
            Modifier.fillMaxWidth()
              .height(168.dp)
              .testTag("sources_fullscreen_hero"),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            if (!heroBackdropUrl.isNullOrBlank()) {
              AsyncImage(
                model = heroBackdropUrl,
                imageLoader = imageLoader,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .background(
                      Brush.linearGradient(
                        listOf(
                          Color(0xFF3E2E1D),
                          Color(0xFF1C1510),
                          Color(0xFF0A0A0C),
                        )
                      )
                    )
              )
            }

            // Subtle ambient dim + bottom scrim
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colorStops =
                        arrayOf(
                          0f to Color.Black.copy(alpha = 0.25f),
                          0.55f to Color.Black.copy(alpha = 0.48f),
                          1f to Color.Black.copy(alpha = 0.85f),
                        )
                    )
                  )
            )

            // Centered Title Logo or Text
            Box(
              modifier =
                Modifier.align(Alignment.Center)
                  .fillMaxWidth()
                  .padding(horizontal = 24.dp, vertical = 18.dp),
              contentAlignment = Alignment.Center,
            ) {
              VodTitleLogoOrText(
                title = title,
                logoUrl = heroLogoUrl,
                imageLoader = imageLoader,
                textStyle =
                  MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp,
                    letterSpacing = 3.sp,
                  ),
                textColor = Color.White,
                maxLines = 2,
                maxLogoWidth = 220.dp,
                logoHeight = 56.dp,
                contentAlignment = Alignment.Center,
              )
            }
          }
        }
      }

      // 2. Animated 5-slot Segmented Control
      item(key = "fs_seg_control") {
        Spacer(Modifier.height(10.dp))
        IosResolutionSegmentedControl(
          options = qualityOptions,
          selectedOption = selectedQuality,
          onSelect = { selectedQuality = it },
          testTagPrefix = "sources_fs_quality",
        )
      }

      // 3. Horizontal Provider Pills
      if (providerTabs.isNotEmpty()) {
        item(key = "fs_provider_pills") {
          Spacer(Modifier.height(8.dp))
          IosProviderPillsRow(
            providerTabs = providerTabs,
            chipSources = chipSources,
            totalStreamCount = totalStreamCount,
            selectedProvider = selectedProvider,
            showSourceLogos = showSourceLogos,
            imageLoader = imageLoader,
            onSelectProvider = { selectedProvider = it },
            contentPadding = PaddingValues(0.dp),
            testTagPrefix = "sources_fs_provider_pill",
          )
        }
      }

      // 4. Search & Sort Row
      item(key = "fs_search_sort") {
        Spacer(Modifier.height(8.dp))
        IosSearchAndSortRow(
          query = filterQuery,
          onQueryChange = { filterQuery = it },
          selectedSort = selectedSort,
          onSelectSort = { selectedSort = it },
          useRightChevronForSort = true,
          searchTestTag = "sources_fullscreen_filter_bar",
          sortTestTag = "sources_fullscreen_sort_button",
        )
      }

      // 5. Highlighted Selected Stream Card
      if (selectedStreamItem != null) {
        item(key = "fs_selected_stream_card") {
          Spacer(Modifier.height(10.dp))
          val isCs = selectedStreamItem.sourceName.lowercase() in cloudStreamSourcesSet
          IosSelectedStreamCard(
            item = selectedStreamItem,
            isCloudStream = isCs,
            downloadState = downloadStates[selectedStreamItem.stream.url] ?: IosDownloadState.IDLE,
            showSourceLogos = showSourceLogos,
            imageLoader = imageLoader,
            onClick = { onSelectStream(selectedStreamItem) },
            onDownload = { triggerDownload(selectedStreamItem) },
          )
        }
      }

      // 6. "AVAILABLE STREAMS" header above the #1C1C1E inset-grouped list
      if (!listReady || (isLoading && sourceResults.isEmpty())) {
        item(key = "fs_loading") {
          Spacer(Modifier.height(12.dp))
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
                text = "Querying active CNC Portal VOD & Stremio addons…",
                fontSize = 13.5.sp,
                color = IosSourcesColors.SecondaryText,
              )
            }
          }
        }
      } else {
        item(key = "fs_available_header") {
          Spacer(Modifier.height(14.dp))
          Text(
            text = "AVAILABLE STREAMS",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            color = IosSourcesColors.SecondaryText,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
          )
        }

        if (availableCards.isEmpty()) {
          val selectedSource = chipSources.firstOrNull { it.sourceName == selectedProvider }
          val anyLoading = isLoading || sourceResults.any { it.isLoading }
          item(key = "fs_empty") {
            IosInsetGroupCard {
              Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (selectedSource?.isLoading == true || (selectedProvider == "All" && anyLoading)) {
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
                        selectedStreamItem != null && groupedCards.isNotEmpty() ->
                          "No other streams in this filter."
                        filterQuery.isNotBlank() -> "No matching streams for your current filter."
                        selectedQuality != "All" -> "No $selectedQuality streams available."
                        else -> "No streaming providers returned results."
                      },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = IosSourcesColors.SecondaryText,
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
          itemsIndexed(
            items = availableCards,
            key = { _, card -> "fs_card_${card.groupKey}" },
            contentType = { _, _ -> "ios_grouped_stream" },
          ) { idx, card ->
            val isFirst = idx == 0
            val isLast = idx == availableCards.lastIndex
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
        }
      }

      if (failedOrEmptySources.isNotEmpty() && !isLoading) {
        item(key = "fs_sources_failed_toggle_footer") {
          Spacer(Modifier.height(10.dp))
          IosFailedSourcesSection(
            failedOrEmptySources = failedOrEmptySources,
            expanded = showFailedAddons,
            onToggle = { showFailedAddons = !showFailedAddons },
            toggleTestTag = "sources_fs_show_failed_toggle",
          )
        }
      }

      if (promoItems.isNotEmpty() && !isLoading) {
        item(key = "fs_sources_promo_notices_footer") {
          Spacer(Modifier.height(6.dp))
          IosPromoNoticesSection(
            promoItems = promoItems,
            expanded = showPromoNotices,
            onToggle = { showPromoNotices = !showPromoNotices },
            onOpenItem = onSelectStream,
            toggleTestTag = "sources_fs_show_promo_toggle",
          )
        }
      }
    }
  }
}
