package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.VodGroupedStreamCard
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosHorizontalOverscroll
import kotlinx.coroutines.delay

/** Exact iOS 18 Dark Inset-Grouped tokens for Sources Sheet & Full-Screen Sources views. */
internal object IosSourcesColors {
  val Background = Color(0xFF000000)
  val SheetSurface = Color(0xFF141416)
  val SheetTopHairline = Color.White.copy(alpha = 0.06f)
  val GroupContainer = Color(0xFF1C1C1E)
  val InnerControl = Color(0xFF2C2C2E)
  val SegmentThumb = Color(0xFF3A3A3C)
  val Hairline = Color.White.copy(alpha = 0.06f)
  val Grabber = Color(0xFF48484A)
  val Blue = Color(0xFF0A84FF)
  val BlueLightText = Color(0xFF60A5FA)
  val SecondaryText = Color(0xFF8E8E93)
  val Chevron = Color(0xFF545458)
  val Green = Color(0xFF30D158)
  val Red = Color(0xFFFF453A)
  val RedText = Color(0xFFFF6961)
  val Amber = Color(0xFFFF9F0A)
  val AmberText = Color(0xFFFFD60A)
  val SelectedBorder = Color(0xFF0A84FF).copy(alpha = 0.75f)
  val PillBorder = Color.White.copy(alpha = 0.10f)
  val ChipBg = Color.White.copy(alpha = 0.10f)
  val ChipBgSubtle = Color.White.copy(alpha = 0.06f)
}

internal enum class IosSourcesSortOption(val label: String) {
  BEST("Best"),
  RESOLUTION("Resolution"),
  SIZE("Size"),
  LANGUAGE("Language"),
}

internal enum class IosDownloadState {
  IDLE,
  LOADING,
  DONE,
}

private val IOS_SIZE_SORT_REGEX = Regex("""\b([0-9]+(?:[.,][0-9]+)?)\s*(TB|GB|MB|KB)\b(?!PS)""")

internal fun iosResolutionSortRank(badge: String?): Int =
  when (badge?.trim()?.uppercase()) {
    "4K", "2160P", "UHD" -> 5
    "1440P", "QHD" -> 4
    "1080P", "FHD" -> 3
    "720P", "HD" -> 2
    "480P", "SD", "360P", "CAM" -> 1
    else -> 0
  }

internal fun iosParseSizeBytes(sizeBadge: String?): Long {
  val raw = sizeBadge?.trim()?.uppercase() ?: return 0L
  val match = IOS_SIZE_SORT_REGEX.find(raw) ?: return 0L
  val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return 0L
  val mult =
    when (match.groupValues[2]) {
      "TB" -> 1_000_000_000_000.0
      "GB" -> 1_000_000_000.0
      "MB" -> 1_000_000.0
      "KB" -> 1_000.0
      else -> 1.0
    }
  return (value * mult).toLong()
}

private val DIAG_LITERAL_NEWLINE_REGEX = Regex("""\\r\\n|\\n|\\r|\u00B4n|`n|(?<=^|[\s,;:.)])'n(?=\s|$)""")

internal fun iosNormalizeDiagnosticText(raw: String): String =
  raw.replace(DIAG_LITERAL_NEWLINE_REGEX, "\n").trim()

internal fun iosExtractPromotionalItems(sourceResults: List<VodSourceResult>): List<VodStreamItem> =
  sourceResults
    .filterNot { it.isCloudStream }
    .flatMap { it.streams }
    .filter { VodStreamParser.isPromotionalNonStream(it) }
    .distinctBy { it.stream.url.trim().ifEmpty { "${it.sourceName}|${it.title}" } }

internal fun iosPlayableCountOf(source: VodSourceResult): Int =
  if (source.isCloudStream) source.streams.size
  else source.streams.count { !VodStreamParser.isPromotionalNonStream(it) }

internal fun iosFilterAndSortGroupedCards(
  activeSources: List<VodSourceResult>,
  selectedProvider: String,
  selectedQuality: String,
  filterQuery: String,
  sortOption: IosSourcesSortOption,
): List<VodGroupedStreamCard> {
  val relevantSources =
    if (selectedProvider == "All") activeSources
    else activeSources.filter { it.sourceName == selectedProvider }

  val cloudSources = relevantSources.filter { it.isCloudStream }
  val stremioSources = relevantSources.filterNot { it.isCloudStream }

  // Group CloudStream links by provider + stripped base title while preserving every raw URL variant.
  val groupedCloudCards =
    cloudSources.flatMap { src ->
      val buckets = LinkedHashMap<String, MutableList<VodStreamItem>>()
      val titles = LinkedHashMap<String, String>()
      src.streams.forEach { item ->
        val rawTitle = item.stream.label.ifBlank { item.title.ifBlank { src.sourceName } }
        val cleanBase = VodStreamParser.stripGroupBaseTitle(rawTitle, src.sourceName)
        val normKey = "${src.sourceName.trim().lowercase()}|${cleanBase.lowercase().trim()}"
        buckets.getOrPut(normKey) { mutableListOf() }.add(item)
        titles.putIfAbsent(normKey, cleanBase)
      }
      buckets.entries.map { (normKey, items) ->
        val sortedItems =
          items.sortedByDescending {
            VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge)
          }
        val qInts =
          sortedItems.map {
            VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge)
          }.distinct().sortedDescending()
        VodGroupedStreamCard(
          groupKey = "cs_grp|$normKey",
          baseTitle = titles[normKey] ?: src.sourceName,
          sourceName = src.sourceName,
          sourceLogoUrl = sortedItems.firstNotNullOfOrNull { it.sourceLogoUrl } ?: src.sourceLogoUrl,
          qualities = qInts,
          audioOptions = emptyList(),
          metaBadges = emptyList(),
          variants = sortedItems,
        )
      }
    }

  val allStremioGrouped =
    stremioSources.flatMap { src ->
      val playableOnly = src.streams.filterNot { VodStreamParser.isPromotionalNonStream(it) }
      val uniqueStreams = VodStreamParser.dedupeVodItems(playableOnly)
      VodStreamParser.groupStreamsByQuality(uniqueStreams, src.sourceLogoUrl)
    }
  val qualityFiltered =
    if (selectedQuality == "All") {
      allStremioGrouped
    } else {
      allStremioGrouped.mapNotNull { card ->
        val filteredVariants =
          card.variants.filter { variant ->
            val q = variant.parsedDetails?.resolutionBadge ?: variant.qualityBadge
            q.equals(selectedQuality, ignoreCase = true)
          }
        if (filteredVariants.isEmpty()) null else card.withFilteredVariants(filteredVariants)
      }
    }
  val queryClean = filterQuery.trim().lowercase()
  val queryFiltered =
    if (queryClean.isBlank()) {
      qualityFiltered
    } else {
      qualityFiltered.filter { card ->
        card.baseTitle.lowercase().contains(queryClean) ||
          card.sourceName.lowercase().contains(queryClean) ||
          card.audioOptions.any { it.lowercase().contains(queryClean) } ||
          card.metaBadges.any { it.lowercase().contains(queryClean) } ||
          card.variants.any { v ->
            (v.parsedDetails?.descriptionPreview?.lowercase()?.contains(queryClean) == true) ||
              v.qualityBadge.lowercase().contains(queryClean) ||
              v.formatLabel.lowercase().contains(queryClean) ||
              (v.parsedDetails?.audioLanguages?.any { it.lowercase().contains(queryClean) } == true)
          }
      }
    }
  val sortedStremio =
    when (sortOption) {
      IosSourcesSortOption.BEST -> queryFiltered
      IosSourcesSortOption.RESOLUTION ->
        queryFiltered.sortedByDescending { card ->
          card.variants.maxOfOrNull {
            iosResolutionSortRank(it.parsedDetails?.resolutionBadge ?: it.qualityBadge)
          } ?: 0
        }
      IosSourcesSortOption.SIZE ->
        queryFiltered.sortedByDescending { card ->
          card.variants.maxOfOrNull {
            iosParseSizeBytes(it.parsedDetails?.fileSizeBadge)
          } ?: 0L
        }
      IosSourcesSortOption.LANGUAGE ->
        queryFiltered.sortedBy { card ->
          card.audioOptions.firstOrNull()?.lowercase() ?: "zzz"
        }
    }.distinctBy { it.groupKey }

  return sortedStremio + groupedCloudCards
}

private fun iosQualityLabelForInt(q: Int, fallback: String): String =
  when {
    q >= 2160 -> "4K"
    q >= 1440 -> "1440p"
    q >= 1080 -> "1080p"
    q >= 720 -> "720p"
    q >= 480 -> "480p"
    q >= 360 -> "360p"
    else -> fallback.ifBlank { "Auto" }
  }

internal fun iosVariantAudioTags(item: VodStreamItem): List<String> =
  item.parsedDetails?.audioLanguages.orEmpty()
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .distinctBy { it.lowercase() }

private val DUPLICATE_CNCVERSE_PREFIX_REGEX =
  Regex("""^(?:CNCVerse\s*[·•:\-]\s*)+(CNCVerse\b)""", RegexOption.IGNORE_CASE)
private val CLOUDSTREAM_PREFIX_REGEX =
  Regex("""^(?:CloudStream\s*[·•:\-]\s*)+""", RegexOption.IGNORE_CASE)

internal fun iosNormalizeProviderLabel(
  sourceName: String,
  isCloudStream: Boolean = false,
): String {
  var clean = sourceName.trim()
  clean = DUPLICATE_CNCVERSE_PREFIX_REGEX.replace(clean, "$1")
  clean = CLOUDSTREAM_PREFIX_REGEX.replace(clean, "").trim()
  return clean.ifBlank { sourceName.trim() }
}

internal fun iosFormatProviderSubtitle(
  sourceName: String,
  isCloudStream: Boolean,
  qualitiesCount: Int,
  audioCount: Int,
): String {
  val providerLabel = iosNormalizeProviderLabel(sourceName, isCloudStream)
  val parts = mutableListOf<String>()
  if (providerLabel.isNotBlank()) parts.add(providerLabel)
  if (qualitiesCount > 1) parts.add("$qualitiesCount qualities")
  if (audioCount > 1) parts.add("$audioCount audios")
  return parts.joinToString(" · ")
}

private fun iosMonogramFor(sourceName: String): String {
  val clean = iosNormalizeProviderLabel(sourceName)
  val firstLetter = clean.firstOrNull { it.isLetterOrDigit() }
  return firstLetter?.uppercaseChar()?.toString() ?: "S"
}

@Composable
internal fun IosSourceLogoBadge(
  logoUrl: String?,
  sourceName: String,
  isActive: Boolean,
  imageLoader: ImageLoader,
  size: Dp = 34.dp,
  ringColor: Color = IosSourcesColors.GroupContainer,
  modifier: Modifier = Modifier,
) {
  var loadFailed by remember(logoUrl) { mutableStateOf(false) }
  val hasLogo = !logoUrl.isNullOrBlank() && !loadFailed

  Box(modifier = modifier.size(size)) {
    if (isActive && !hasLogo) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .clip(CircleShape)
            .background(IosSourcesColors.Blue),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = SolarIcons.Linear.Check,
          contentDescription = "Active stream",
          tint = Color.White,
          modifier = Modifier.size((size.value * 0.48f).dp),
        )
      }
    } else {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (hasLogo) {
          AsyncImage(
            model = logoUrl,
            imageLoader = imageLoader,
            contentDescription = "$sourceName logo",
            contentScale = ContentScale.Crop,
            onError = { loadFailed = true },
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        } else {
          Text(
            text = iosMonogramFor(sourceName),
            fontSize = (size.value * 0.38f).sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.80f),
            maxLines = 1,
          )
        }
      }

      if (isActive) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .offset(x = 2.dp, y = 2.dp)
              .size(14.dp)
              .clip(CircleShape)
              .background(ringColor)
              .padding(1.5.dp)
              .clip(CircleShape)
              .background(IosSourcesColors.Blue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Active stream",
            tint = Color.White,
            modifier = Modifier.size(8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun IosProviderPillIcon(
  logoUrl: String?,
  label: String,
  isActive: Boolean,
  isErrorStatus: Boolean,
  isLoadingSrc: Boolean,
  imageLoader: ImageLoader,
) {
  var loadFailed by remember(logoUrl) { mutableStateOf(false) }
  val hasLogo = !logoUrl.isNullOrBlank() && !loadFailed

  Box(
    modifier =
      Modifier.size(16.dp)
        .clip(CircleShape)
        .background(
          when {
            hasLogo -> Color.Transparent
            isErrorStatus -> IosSourcesColors.Red.copy(alpha = 0.22f)
            isLoadingSrc -> IosSourcesColors.Blue.copy(alpha = 0.22f)
            isActive -> Color.Black.copy(alpha = 0.12f)
            else -> Color.White.copy(alpha = 0.14f)
          }
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (hasLogo) {
      AsyncImage(
        model = logoUrl,
        imageLoader = imageLoader,
        contentDescription = "$label icon",
        contentScale = ContentScale.Crop,
        onError = { loadFailed = true },
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    } else {
      Text(
        text = iosMonogramFor(label),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color =
          when {
            isErrorStatus -> IosSourcesColors.RedText
            isActive -> Color.Black.copy(alpha = 0.78f)
            else -> Color.White.copy(alpha = 0.85f)
          },
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun IosSheetGrabber(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.width(36.dp)
          .height(5.dp)
          .clip(CircleShape)
          .background(IosSourcesColors.Grabber),
    )
  }
}

@Composable
internal fun IosResolutionSegmentedControl(
  options: List<String>,
  selectedOption: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "sources_seg",
) {
  val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxWidth()
        .height(34.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(IosSourcesColors.GroupContainer)
        .padding(2.dp),
  ) {
    val slotCount = options.size.coerceAtLeast(1)
    val slotWidth = maxWidth / slotCount
    val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
    // GPU RenderThread translation — zero layout passes per frame when switching quality segments.
    val animatedIndex by
      animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
        label = "ios_seg_thumb_index",
      )

    Box(
      modifier =
        Modifier.graphicsLayer { translationX = slotWidthPx * animatedIndex }
          .width(slotWidth)
          .fillMaxHeight()
          .shadow(elevation = 3.dp, shape = RoundedCornerShape(8.dp), ambientColor = Color.Black, spotColor = Color.Black)
          .clip(RoundedCornerShape(8.dp))
          .background(IosSourcesColors.SegmentThumb),
    )

    Row(modifier = Modifier.fillMaxSize()) {
      options.forEach { option ->
        val active = option == selectedOption
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(8.dp))
              .clickable { onSelect(option) }
              .testTag("${testTagPrefix}_${option.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = option,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White else IosSourcesColors.SecondaryText,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
internal fun IosProviderPillsRow(
  providerTabs: List<String>,
  chipSources: List<VodSourceResult>,
  totalStreamCount: Int,
  selectedProvider: String,
  showSourceLogos: Boolean,
  imageLoader: ImageLoader,
  onSelectProvider: (String) -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
  testTagPrefix: String = "sources_provider_pill",
  modifier: Modifier = Modifier,
) {
  if (providerTabs.isEmpty()) return
  LazyRow(
    modifier = modifier.fillMaxWidth().iosHorizontalOverscroll(),
    contentPadding = contentPadding,
    horizontalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    items(providerTabs, key = { "${testTagPrefix}_$it" }) { provider ->
      val isActive = provider == selectedProvider
      val matchingSrc = chipSources.firstOrNull { it.sourceName == provider }
      val count =
        if (provider == "All") totalStreamCount
        else matchingSrc?.let { iosPlayableCountOf(it) } ?: 0
      val isLoadingSrc = provider != "All" && matchingSrc?.isLoading == true
      val isErrorStatus =
        provider != "All" &&
          matchingSrc != null &&
          !matchingSrc.isLoading &&
          count == 0 &&
          !matchingSrc.error.isNullOrBlank()
      val providerLogo = if (provider == "All") null else matchingSrc?.sourceLogoUrl
      val label =
        if (provider == "All") provider
        else iosNormalizeProviderLabel(provider, matchingSrc?.isCloudStream == true)

      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .widthIn(max = 220.dp)
            .clip(CircleShape)
            .background(if (isActive) Color.White else IosSourcesColors.GroupContainer)
            .then(
              if (!isActive) {
                Modifier.border(
                  width = 0.75.dp,
                  color = if (isErrorStatus) IosSourcesColors.Red.copy(alpha = 0.40f) else IosSourcesColors.PillBorder,
                  shape = CircleShape,
                )
              } else {
                Modifier
              }
            )
            .clickable { onSelectProvider(provider) }
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("${testTagPrefix}_${provider.lowercase().replace(" ", "_")}"),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (provider != "All") {
            IosProviderPillIcon(
              logoUrl = if (showSourceLogos) providerLogo else null,
              label = label,
              isActive = isActive,
              isErrorStatus = isErrorStatus,
              isLoadingSrc = isLoadingSrc,
              imageLoader = imageLoader,
            )
          }
          Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) Color.Black else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isLoadingSrc) {
            CircularProgressIndicator(
              color = if (isActive) Color.Black.copy(alpha = 0.65f) else IosSourcesColors.Blue,
              strokeWidth = 1.5.dp,
              modifier = Modifier.size(10.dp),
            )
          } else {
            Text(
              text = count.toString(),
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color =
                when {
                  isActive -> Color.Black.copy(alpha = 0.55f)
                  isErrorStatus -> IosSourcesColors.RedText.copy(alpha = 0.80f)
                  else -> Color.White.copy(alpha = 0.48f)
                },
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun IosSearchAndSortRow(
  query: String,
  onQueryChange: (String) -> Unit,
  selectedSort: IosSourcesSortOption,
  onSelectSort: (IosSourcesSortOption) -> Unit,
  useRightChevronForSort: Boolean = false,
  modifier: Modifier = Modifier,
  searchTestTag: String = "sources_search_input",
  sortTestTag: String = "sources_sort_button",
) {
  var sortMenuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .height(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(IosSourcesColors.GroupContainer)
          .padding(horizontal = 10.dp)
          .testTag(searchTestTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Icon(
        imageVector = SolarIcons.Linear.Search,
        contentDescription = null,
        tint = IosSourcesColors.SecondaryText,
        modifier = Modifier.size(15.dp),
      )
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          Text(
            text = "Filter streams, audio, release...",
            fontSize = 13.5.sp,
            color = IosSourcesColors.SecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          textStyle =
            TextStyle(
              color = Color.White,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Normal,
            ),
          cursorBrush = SolidColor(IosSourcesColors.Blue),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (query.isNotEmpty()) {
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(22.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.14f))
              .clickable { onQueryChange("") },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Close,
            contentDescription = "Clear filter",
            tint = Color.White,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }

    Box {
      Row(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(IosSourcesColors.GroupContainer)
            .clickable { sortMenuExpanded = true }
            .padding(horizontal = 12.dp)
            .testTag(sortTestTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = selectedSort.label,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          maxLines = 1,
        )
        Icon(
          imageVector =
            if (useRightChevronForSort) SolarIcons.Linear.ChevronRight
            else SolarIcons.Linear.ChevronDown,
          contentDescription = "Sort streams",
          tint = if (useRightChevronForSort) IosSourcesColors.Chevron else IosSourcesColors.SecondaryText,
          modifier = Modifier.size(14.dp),
        )
      }

      DropdownMenu(
        expanded = sortMenuExpanded,
        onDismissRequest = { sortMenuExpanded = false },
        containerColor = IosSourcesColors.GroupContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.width(152.dp),
      ) {
        IosSourcesSortOption.entries.forEachIndexed { idx, option ->
          val active = option == selectedSort
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  onSelectSort(option)
                  sortMenuExpanded = false
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = option.label,
              fontSize = 13.5.sp,
              fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
              color = if (active) IosSourcesColors.Blue else Color.White,
            )
            if (active) {
              Icon(
                imageVector = SolarIcons.Linear.Check,
                contentDescription = "Selected",
                tint = IosSourcesColors.Blue,
                modifier = Modifier.size(14.dp),
              )
            }
          }
          if (idx < IosSourcesSortOption.entries.lastIndex) {
            HorizontalDivider(
              modifier = Modifier.padding(start = 14.dp),
              thickness = 0.5.dp,
              color = IosSourcesColors.Hairline,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IosGroupedStreamRow(
  card: VodGroupedStreamCard,
  isCloudStream: Boolean,
  activeStreamUrl: String?,
  downloadState: IosDownloadState,
  showSourceLogos: Boolean,
  imageLoader: ImageLoader,
  onPlayVariant: (VodStreamItem) -> Unit,
  onDownloadVariant: (VodStreamItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeVariant =
    card.variants.firstOrNull { !activeStreamUrl.isNullOrBlank() && it.stream.url == activeStreamUrl }
  val isCardActive = activeVariant != null

  val qualities =
    remember(card.variants, card.qualities) {
      if (card.qualities.isNotEmpty()) card.qualities
      else {
        card.variants.map { VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) }
          .distinct()
          .sortedDescending()
      }
    }

  var selectedQuality by remember(card.groupKey, activeStreamUrl, qualities) {
    mutableStateOf(
      activeVariant?.let { VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) }
        ?: qualities.firstOrNull()
        ?: 0
    )
  }

  val variantsForQuality =
    remember(card.variants, selectedQuality) {
      val exact =
        card.variants.filter {
          VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) == selectedQuality
        }
      exact.ifEmpty { card.variants }
    }

  val audiosForQuality =
    remember(variantsForQuality) {
      variantsForQuality
        .flatMap { iosVariantAudioTags(it) }
        .distinctBy { it.lowercase() }
    }

  var selectedAudio by remember(card.groupKey, selectedQuality, activeStreamUrl, audiosForQuality) {
    val activeAudio = activeVariant?.let { iosVariantAudioTags(it).firstOrNull() }
    val validActive =
      activeAudio?.takeIf { aa -> audiosForQuality.any { it.equals(aa, ignoreCase = true) } }
    mutableStateOf(validActive ?: audiosForQuality.firstOrNull())
  }

  val currentVariant =
    remember(variantsForQuality, selectedAudio) {
      val targetAudio = selectedAudio
      if (!targetAudio.isNullOrBlank()) {
        variantsForQuality.firstOrNull { v ->
          iosVariantAudioTags(v).any { it.equals(targetAudio, ignoreCase = true) }
        } ?: variantsForQuality.first()
      } else {
        variantsForQuality.first()
      }
    }

  val providerLabel = remember(card.sourceName, isCloudStream) {
    iosNormalizeProviderLabel(card.sourceName, isCloudStream)
  }
  val displayedSize =
    if (isCloudStream) null
    else currentVariant.parsedDetails?.fileSizeBadge ?: currentVariant.parsedDetails?.bitrateBadge
  val cleanFormat =
    remember(currentVariant.formatLabel) {
      currentVariant.formatLabel.trim().takeIf {
        it.isNotBlank() && !it.equals("HTTP", ignoreCase = true) && !it.equals("STREAM", ignoreCase = true)
      }
    }
  val extraCodecOrHdr =
    remember(isCloudStream, currentVariant, cleanFormat) {
      if (isCloudStream) {
        emptyList()
      } else {
        val d = currentVariant.parsedDetails
        listOfNotNull(d?.hdrBadge, d?.codecBadge)
          .map { it.trim() }
          .filter { it.isNotBlank() && !it.equals(cleanFormat, ignoreCase = true) }
          .distinctBy { it.lowercase() }
      }
    }
  val rawCloudSubtitle =
    remember(isCloudStream, currentVariant.stream.subtitle, card.baseTitle) {
      if (!isCloudStream) null
      else currentVariant.stream.subtitle.trim().takeIf {
        it.isNotBlank() && !it.equals(card.baseTitle, ignoreCase = true)
      }
    }

  val separatorColor = IosSourcesColors.SecondaryText.copy(alpha = 0.55f)
  val showProviderInSubtitle =
    remember(providerLabel, card.baseTitle) {
      providerLabel.isNotBlank() &&
        !card.baseTitle.equals(providerLabel, ignoreCase = true) &&
        !card.baseTitle.contains(providerLabel, ignoreCase = true)
    }
  val hasSelectableQualities =
    qualities.size > 1 || (qualities.size == 1 && (qualities.first() > 0 || currentVariant.qualityBadge.isNotBlank()))

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clickable { onPlayVariant(currentVariant) }
        .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
        .testTag("sources_ios_grouped_row"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    IosSourceLogoBadge(
      logoUrl = if (showSourceLogos) card.sourceLogoUrl else null,
      sourceName = providerLabel,
      isActive = isCardActive,
      imageLoader = imageLoader,
      size = 34.dp,
      modifier = Modifier.clickable { onPlayVariant(currentVariant) },
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      // Line 1: Clean single-line provider/title (no repeated resolution or addon prefix)
      Text(
        text = card.baseTitle,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      // Line 2: Quiet inline metadata (only non-duplicated provider · format · codec · audio · size)
      val hasMetadataLine =
        showProviderInSubtitle ||
          !rawCloudSubtitle.isNullOrBlank() ||
          !cleanFormat.isNullOrBlank() ||
          extraCodecOrHdr.isNotEmpty() ||
          audiosForQuality.isNotEmpty() ||
          !displayedSize.isNullOrBlank()

      if (hasMetadataLine) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          var needsDot = false

          @Composable
          fun emitDot() {
            if (needsDot) {
              Text(
                text = "·",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = separatorColor,
              )
            }
            needsDot = true
          }

          if (showProviderInSubtitle) {
            emitDot()
            Text(
              text = providerLabel,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = IosSourcesColors.SecondaryText,
              maxLines = 1,
            )
          }

          if (isCloudStream) {
            if (!rawCloudSubtitle.isNullOrBlank()) {
              emitDot()
              Text(
                text = rawCloudSubtitle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (!cleanFormat.isNullOrBlank() && rawCloudSubtitle?.contains(cleanFormat, true) != true) {
              emitDot()
              Text(
                text = cleanFormat,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 1,
              )
            }
          } else {
            if (!cleanFormat.isNullOrBlank()) {
              emitDot()
              Text(
                text = cleanFormat,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 1,
              )
            }

            extraCodecOrHdr.forEach { token ->
              emitDot()
              Text(
                text = token,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 1,
              )
            }

            if (audiosForQuality.isNotEmpty()) {
              emitDot()
              audiosForQuality.forEachIndexed { aIdx, audio ->
                val active = selectedAudio.equals(audio, ignoreCase = true)
                val highlight = active && (audiosForQuality.size > 1 || isCardActive)
                val labelText = if (aIdx < audiosForQuality.lastIndex) "$audio," else audio
                Text(
                  text = labelText,
                  fontSize = 11.5.sp,
                  fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                  color =
                    if (highlight) Color.White.copy(alpha = 0.90f)
                    else IosSourcesColors.SecondaryText,
                  maxLines = 1,
                  modifier =
                    Modifier
                      .then(
                        if (highlight) {
                          Modifier.drawBehind {
                            val strokePx = 1.4.dp.toPx()
                            val y = size.height - 0.5.dp.toPx()
                            val rightTrim = if (aIdx < audiosForQuality.lastIndex) 4.dp.toPx() else 0f
                            drawLine(
                              color = IosSourcesColors.Blue.copy(alpha = 0.88f),
                              start = Offset(0f, y),
                              end = Offset((size.width - rightTrim).coerceAtLeast(0f), y),
                              strokeWidth = strokePx,
                            )
                          }
                        } else {
                          Modifier
                        }
                      )
                      .clip(RoundedCornerShape(4.dp))
                      .clickable(enabled = audiosForQuality.size > 1) { selectedAudio = audio }
                      .padding(bottom = 1.dp)
                      .testTag("sources_ios_audio_pill_$aIdx"),
                )
              }
            }

            if (!displayedSize.isNullOrBlank()) {
              emitDot()
              Text(
                text = displayedSize,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 1,
              )
            }
          }
        }
      }

      // Line 3: Compact selectable quality/resolution pills (blue ONLY when both card & exact resolution are playing)
      if (hasSelectableQualities) {
        val activePlayingQuality =
          activeVariant?.let {
            VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge)
          }
        FlowRow(
          modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          qualities.forEach { qInt ->
            val representative =
              card.variants.firstOrNull {
                VodStreamParser.qualityIntOf(it.parsedDetails?.resolutionBadge ?: it.qualityBadge) == qInt
              }
            val qLabel = iosQualityLabelForInt(qInt, representative?.qualityBadge.orEmpty())
            val isPlayingPill = isCardActive && qInt == activePlayingQuality
            val isSelectedPreview = !isCardActive && qualities.size > 1 && qInt == selectedQuality
            val pillBg =
              when {
                isPlayingPill -> IosSourcesColors.Blue.copy(alpha = 0.20f)
                isSelectedPreview -> Color.White.copy(alpha = 0.09f)
                else -> Color.White.copy(alpha = 0.055f)
              }
            val pillBorder =
              when {
                isPlayingPill -> IosSourcesColors.Blue.copy(alpha = 0.60f)
                isSelectedPreview -> Color.White.copy(alpha = 0.16f)
                else -> Color.White.copy(alpha = 0.08f)
              }
            val pillFg =
              when {
                isPlayingPill -> IosSourcesColors.BlueLightText
                isSelectedPreview -> Color.White.copy(alpha = 0.90f)
                else -> Color.White.copy(alpha = 0.72f)
              }
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(5.dp))
                  .background(pillBg)
                  .border(0.65.dp, pillBorder, RoundedCornerShape(5.dp))
                  .clickable(enabled = qualities.size > 1) {
                    selectedQuality = qInt
                    if (isCardActive && representative != null && representative.stream.url != activeStreamUrl) {
                      onPlayVariant(representative)
                    }
                  }
                  .padding(horizontal = 7.dp, vertical = 2.5.dp)
                  .testTag("sources_ios_res_pill_${qLabel.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = qLabel,
                fontSize = 10.sp,
                fontWeight = if (isPlayingPill) FontWeight.SemiBold else FontWeight.Medium,
                color = pillFg,
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun IosSelectedStreamCard(
  item: VodStreamItem,
  isCloudStream: Boolean,
  downloadState: IosDownloadState,
  showSourceLogos: Boolean,
  imageLoader: ImageLoader,
  onClick: () -> Unit,
  onDownload: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val details = if (isCloudStream) null else item.parsedDetails
  val baseTitle =
    if (isCloudStream) {
      item.stream.label.ifBlank { item.title.ifBlank { item.sourceName } }
    } else {
      VodStreamParser.stripGroupBaseTitle(
        item.stream.label.ifBlank { details?.baseTitle.orEmpty() }.ifBlank { item.title },
        item.sourceName,
      )
    }
  val providerLabel = iosNormalizeProviderLabel(item.sourceName, isCloudStream)
  val activeRes = details?.resolutionBadge?.takeIf { it.isNotBlank() } ?: item.qualityBadge.ifBlank { "Auto" }
  val displayedSize = details?.fileSizeBadge ?: details?.bitrateBadge
  val cleanFmt =
    item.formatLabel.trim().takeIf {
      it.isNotBlank() && !it.equals("HTTP", true) && !it.equals("STREAM", true)
    }
  val audios =
    if (isCloudStream) emptyList()
    else details?.audioLanguages.orEmpty().distinctBy { it.lowercase() }
  val infoLine =
    listOfNotNull(
      providerLabel.takeIf { it.isNotBlank() },
      activeRes.takeIf { it.isNotBlank() },
      cleanFmt,
      details?.codecBadge?.takeIf { it.isNotBlank() && !it.equals(cleanFmt, true) },
      audios.takeIf { it.isNotEmpty() }?.joinToString(", "),
      displayedSize,
    ).joinToString(" · ")

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = IosSourcesColors.GroupContainer,
    border = BorderStroke(0.85.dp, IosSourcesColors.SelectedBorder),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("sources_fs_selected_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      IosSourceLogoBadge(
        logoUrl = if (showSourceLogos) item.sourceLogoUrl else null,
        sourceName = providerLabel,
        isActive = true,
        imageLoader = imageLoader,
        size = 34.dp,
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = baseTitle,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (infoLine.isNotBlank()) {
          Text(
            text = infoLine,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = IosSourcesColors.BlueLightText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun IosInsetGroupCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = IosSourcesColors.GroupContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      content()
    }
  }
}

@Composable
internal fun IosHairlineDivider(
  startPadding: Dp = 16.dp,
  endPadding: Dp = 16.dp,
  modifier: Modifier = Modifier,
) {
  HorizontalDivider(
    modifier = modifier.padding(start = startPadding, end = endPadding),
    thickness = 0.5.dp,
    color = IosSourcesColors.Hairline,
  )
}

@Composable
internal fun IosFailedSourcesSection(
  failedOrEmptySources: List<VodSourceResult>,
  expanded: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
  toggleTestTag: String = "sources_show_failed_toggle",
) {
  if (failedOrEmptySources.isEmpty()) return
  Column(
    modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier.align(Alignment.CenterHorizontally)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .background(IosSourcesColors.GroupContainer)
          .border(0.85.dp, IosSourcesColors.PillBorder, CircleShape)
          .clickable(onClick = onToggle)
          .padding(horizontal = 14.dp, vertical = 7.dp)
          .testTag(toggleTestTag),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text =
            if (expanded) "Hide failed (${failedOrEmptySources.size})"
            else "Show failed (${failedOrEmptySources.size})",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = IosSourcesColors.SecondaryText,
        )
        Icon(
          imageVector = if (expanded) SolarIcons.Linear.ChevronUp else SolarIcons.Linear.ChevronDown,
          contentDescription = null,
          tint = IosSourcesColors.SecondaryText,
          modifier = Modifier.size(13.dp),
        )
      }
    }

    if (expanded) {
      IosInsetGroupCard {
        failedOrEmptySources.forEachIndexed { idx, src ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = iosNormalizeProviderLabel(src.sourceName, src.isCloudStream),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val errText = src.error?.takeIf { it.isNotBlank() }?.let { iosNormalizeDiagnosticText(it) }
              if (errText != null) {
                Text(
                  text = errText,
                  fontSize = 11.5.sp,
                  color = IosSourcesColors.SecondaryText,
                  maxLines = 4,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            val badge = src.displayStatusBadge()
            val isErr = badge != "Empty"
            Box(
              modifier =
                Modifier.clip(CircleShape)
                  .background(
                    if (isErr) IosSourcesColors.Red.copy(alpha = 0.16f)
                    else IosSourcesColors.Amber.copy(alpha = 0.16f)
                  )
                  .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Text(
                text = badge,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isErr) IosSourcesColors.RedText else IosSourcesColors.AmberText,
              )
            }
          }
          if (idx < failedOrEmptySources.lastIndex) {
            IosHairlineDivider(startPadding = 16.dp)
          }
        }
      }
    }
  }
}

@Composable
internal fun IosPromoNoticesSection(
  promoItems: List<VodStreamItem>,
  expanded: Boolean,
  onToggle: () -> Unit,
  onOpenItem: (VodStreamItem) -> Unit,
  modifier: Modifier = Modifier,
  toggleTestTag: String = "sources_show_promo_toggle",
) {
  if (promoItems.isEmpty()) return
  Column(
    modifier = modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier.align(Alignment.CenterHorizontally)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .clickable(onClick = onToggle)
          .padding(horizontal = 12.dp, vertical = 5.dp)
          .testTag(toggleTestTag),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text =
            if (expanded) "Hide addon notices (${promoItems.size})"
            else "Addon notices (${promoItems.size})",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = IosSourcesColors.SecondaryText.copy(alpha = 0.78f),
        )
        Icon(
          imageVector = if (expanded) SolarIcons.Linear.ChevronUp else SolarIcons.Linear.ChevronDown,
          contentDescription = null,
          tint = IosSourcesColors.SecondaryText.copy(alpha = 0.78f),
          modifier = Modifier.size(12.dp),
        )
      }
    }

    if (expanded) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = IosSourcesColors.GroupContainer.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          promoItems.forEachIndexed { idx, item ->
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onOpenItem(item) }
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = item.title.ifBlank { item.stream.label.ifBlank { item.sourceName } },
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = IosSourcesColors.SecondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              if (item.sourceName.isNotBlank()) {
                Text(
                  text = item.sourceName,
                  fontSize = 10.5.sp,
                  color = IosSourcesColors.SecondaryText.copy(alpha = 0.65f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (idx < promoItems.lastIndex) {
              IosHairlineDivider(startPadding = 14.dp)
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun rememberDownloadStates(
  activeTriggerUrls: Map<String, IosDownloadState>,
): Map<String, IosDownloadState> {
  // Helper placeholder kept minimal so callers own transient download feedback cleanly.
  return activeTriggerUrls
}

@Composable
internal fun DownloadFeedbackEffect(
  pendingUrl: String?,
  onComplete: (String) -> Unit,
) {
  LaunchedEffect(pendingUrl) {
    if (pendingUrl != null) {
      delay(1_100L)
      onComplete(pendingUrl)
    }
  }
}
