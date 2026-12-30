package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.model.SubtitlePositionAnchor
import com.example.data.model.SubtitleStyleConfig
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.theme.contrastingOnColor
import kotlin.math.abs
import kotlin.math.roundToInt

internal val IosOverlaySheetColor = Color(0xF2121214)
internal val IosGroupSurfaceColor = Color(0xFF1C1C1E)
internal val IosGroupElevatedColor = Color(0xFF2C2C2E)
internal val IosHairlineColor = Color.White.copy(alpha = 0.06f)
internal val IosLabelSecondary = Color(0x99EBEBF5)
internal val IosLabelTertiary = Color(0x5CEBEBF5)
internal val IosSegmentedTrack = Color(0x3D767680)
internal val IosSegmentedActive = Color(0xFF636366)

internal const val SAMPLE_SUBTITLE_TWO_LINE =
  "Subtitles will look like this\nand this is the second line"

internal fun languageToCountryIso(code: String): String? =
  when (PlayerStartupSubtitles.normalizeSubtitleLanguageKey(code)) {
    "en" -> "us"
    "hi" -> "in"
    "es" -> "es"
    "fr" -> "fr"
    "ja" -> "jp"
    "ko" -> "kr"
    "ar" -> "sa"
    "bn" -> "bd"
    "ur" -> "pk"
    "de" -> "de"
    "pt" -> "pt"
    "ru" -> "ru"
    "it" -> "it"
    "zh" -> "cn"
    "tr" -> "tr"
    "id" -> "id"
    "ms" -> "my"
    "vi" -> "vn"
    "th" -> "th"
    "tl" -> "ph"
    "nl" -> "nl"
    "pl" -> "pl"
    "sq" -> "al"
    "sv" -> "se"
    "no" -> "no"
    "da" -> "dk"
    "fi" -> "fi"
    "el" -> "gr"
    "he" -> "il"
    "cs" -> "cz"
    "hu" -> "hu"
    "ro" -> "ro"
    "uk" -> "ua"
    "bg" -> "bg"
    "hr" -> "hr"
    "sr" -> "rs"
    "sk" -> "sk"
    "sl" -> "si"
    "ca" -> "es"
    "fa" -> "ir"
    "si" -> "lk"
    "ne" -> "np"
    "ta", "te", "ml", "kn", "mr", "gu", "pa" -> "in"
    else -> null
  }

/**
 * Uniform rounded country flag badge loaded via Coil from FlagCDN with memory + disk caching
 * (`NovaImageLoader`). Always fixed to `24.dp × 16.dp`, `ContentScale.Crop`, `RoundedCornerShape(4.dp)`
 * with a clean dark rounded code fallback (`EN`, `HI`, etc.) when offline or unmapped.
 */
@Composable
internal fun CountryFlagBadge(
  langCode: String,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val normalizedKey = remember(langCode) { PlayerStartupSubtitles.normalizeSubtitleLanguageKey(langCode) }
  val countryIso = remember(normalizedKey) { languageToCountryIso(normalizedKey) }
  val fallbackLabel =
    remember(normalizedKey) {
      normalizedKey.takeIf { it.isNotBlank() && it != "und" }?.take(2)?.uppercase() ?: "??"
    }
  val shape = RoundedCornerShape(4.dp)

  if (countryIso == null) {
    FlagCodePlaceholder(label = fallbackLabel, modifier = modifier)
    return
  }

  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val request =
    remember(context, countryIso) {
      ImageRequest.Builder(context)
        .data("https://flagcdn.com/w80/$countryIso.png")
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .crossfade(false)
        .build()
    }

  SubcomposeAsyncImage(
    model = request,
    imageLoader = imageLoader,
    contentDescription = "$fallbackLabel flag",
    contentScale = ContentScale.Crop,
    loading = { FlagCodePlaceholder(label = fallbackLabel) },
    error = { FlagCodePlaceholder(label = fallbackLabel) },
    modifier = modifier.size(width = 24.dp, height = 16.dp).clip(shape),
  )
}

@Composable
private fun FlagCodePlaceholder(
  label: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(width = 24.dp, height = 16.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xFF2C2C30)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      fontSize = 8.sp,
      fontWeight = FontWeight.Bold,
      color = Color.White.copy(alpha = 0.72f),
      maxLines = 1,
    )
  }
}

@Composable
internal fun IosGroupCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(IosGroupSurfaceColor),
    content = content,
  )
}

@Composable
internal fun IosHairline() {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 14.dp)
        .height(0.5.dp)
        .background(IosHairlineColor),
  )
}

@Composable
internal fun IosSectionLabel(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = text.uppercase(),
    fontSize = 10.5.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.6.sp,
    color = IosLabelSecondary,
    modifier = modifier.padding(horizontal = 6.dp),
  )
}

@Composable
internal fun IosBackHeader(
  backLabel: String,
  title: String,
  accentColor: Color,
  langCodeForFlag: String? = null,
  trailingText: String? = null,
  onBack: () -> Unit,
  backTestTag: String,
) {
  Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
    Row(
      modifier =
        Modifier.align(Alignment.CenterStart)
          .minimumInteractiveComponentSize()
          .heightIn(min = 38.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onBack)
          .padding(horizontal = 4.dp)
          .testTag(backTestTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = "‹",
        fontSize = 22.sp,
        fontWeight = FontWeight.Normal,
        color = accentColor,
      )
      Text(
        text = backLabel,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        color = accentColor,
        maxLines = 1,
      )
    }
    Row(
      modifier = Modifier.align(Alignment.Center).padding(horizontal = 76.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      if (!langCodeForFlag.isNullOrBlank()) {
        CountryFlagBadge(langCode = langCodeForFlag)
      }
      Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (trailingText != null) {
      Text(
        text = trailingText,
        fontSize = 11.sp,
        color = Color.White.copy(alpha = 0.42f),
        maxLines = 1,
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
      )
    }
  }
}

/**
 * Exact iOS-style segmented capsule tab bar (zero extra borders).
 */
@Composable
internal fun IosSegmentedTabBar(
  labels: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  barHeight: Dp = 38.dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(barHeight)
        .clip(RoundedCornerShape(10.dp))
        .background(IosSegmentedTrack)
        .padding(3.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxSize(),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      labels.forEachIndexed { idx, label ->
        val active = idx == selectedIndex
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxSize()
              .clip(RoundedCornerShape(8.dp))
              .background(if (active) IosSegmentedActive else Color.Transparent)
              .clickable { onSelect(idx) }
              .testTag("subtitle_tab_${label.lowercase().substringBefore(' ')}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            fontSize = if (barHeight < 36.dp) 12.5.sp else 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (active) Color.White else Color(0xB8EBEBF5),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * Pinned gradient Live Preview card fixed above scrollable controls.
 * Uses a compact height in Landscape so Active & Loaded Tracks underneath has generous space.
 */
@Composable
internal fun PinnedGradientPreviewCard(
  style: SubtitleStyleConfig,
  isCompactLandscape: Boolean,
  modifier: Modifier = Modifier,
) {
  val safe = style.sanitized()
  val badgeLabel =
    when (safe.positionAnchor) {
      SubtitlePositionAnchor.BOTTOM -> "Bottom ${safe.bottomOffsetPercent}%"
      SubtitlePositionAnchor.MIDDLE -> "Middle"
      SubtitlePositionAnchor.TOP -> "Top"
    }
  val maxTravel = if (isCompactLandscape) 38f else 56f
  val edgeOffsetDp = (2f + (safe.bottomOffsetPercent.coerceIn(0, 45) / 45f) * maxTravel).dp
  val contentAlignment =
    when (safe.positionAnchor) {
      SubtitlePositionAnchor.TOP -> Alignment.TopCenter
      SubtitlePositionAnchor.MIDDLE -> Alignment.Center
      SubtitlePositionAnchor.BOTTOM -> Alignment.BottomCenter
    }

  Box(
    modifier =
      modifier
        .height(if (isCompactLandscape) 104.dp else 134.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                Color(0xFF111827),
                Color(0xFF090C14),
                Color(0xFF000000),
              ),
          )
        )
        .testTag("subtitle_live_preview_card"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(Color(0xFF0A84FF).copy(alpha = 0.24f), Color.Transparent),
              center = Offset(140f, 50f),
              radius = 380f,
            )
          )
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(Color(0xFF30D158).copy(alpha = 0.12f), Color.Transparent),
              center = Offset(780f, 340f),
              radius = 340f,
            )
          )
    )

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .padding(horizontal = 9.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(5.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = "LIVE PREVIEW",
          fontSize = if (isCompactLandscape) 9.sp else 10.sp,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 0.8.sp,
          color = Color.White.copy(alpha = 0.80f),
        )
      }
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(5.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = badgeLabel,
          fontSize = if (isCompactLandscape) 9.sp else 10.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White.copy(alpha = 0.80f),
        )
      }
    }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = 10.dp)
          .let { base ->
            when (safe.positionAnchor) {
              SubtitlePositionAnchor.TOP -> base.padding(top = maxOf(24.dp, edgeOffsetDp))
              SubtitlePositionAnchor.MIDDLE -> base
              SubtitlePositionAnchor.BOTTOM -> base.padding(bottom = edgeOffsetDp)
            }
          },
      contentAlignment = contentAlignment,
    ) {
      StyledSubtitleTextBlock(
        text = SAMPLE_SUBTITLE_TWO_LINE,
        style = safe,
        baseSp = if (isCompactLandscape) 11.5f else 13f,
      )
    }
  }
}

/**
 * Smooth, precise, knob-only slider matching the iOS prototype:
 * - Only moves when dragging directly on/near the white circular knob.
 * - Track taps do NOT jump.
 * - Stops immediately on release with zero momentum/fling.
 */
@Composable
internal fun IosKnobSlider(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  accentColor: Color,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: (Float) -> Unit = {},
  testTag: String,
) {
  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
  var widthPx by remember { mutableIntStateOf(1) }
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(((value - valueRange.start) / span).coerceIn(0f, 1f)) }
  val latestExternalFraction by rememberUpdatedState(((value - valueRange.start) / span).coerceIn(0f, 1f))
  val latestOnChange by rememberUpdatedState(onValueChange)
  val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
  val fraction = if (isDragging) dragFraction else latestExternalFraction

  Column(modifier = Modifier.fillMaxWidth().testTag(testTag)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        color = IosLabelSecondary,
      )
      Text(
        text = valueText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White.copy(alpha = 0.88f),
      )
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(36.dp)
          .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
          .pointerInput(valueRange) {
            val thumbRadiusPx = 11.dp.toPx()
            val grabRadiusPx = 30.dp.toPx()
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val usableW = (widthPx.toFloat() - thumbRadiusPx * 2f).coerceAtLeast(1f)
              val startFrac = latestExternalFraction.coerceIn(0f, 1f)
              val currentKnobX = thumbRadiusPx + usableW * startFrac
              if (abs(down.position.x - currentKnobX) > grabRadiusPx) {
                return@awaitEachGesture
              }
              val grabOffset = down.position.x - currentKnobX
              isDragging = true
              dragFraction = startFrac
              down.consume()
              val pointerId = down.id
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
                val nextX = (change.position.x - grabOffset - thumbRadiusPx).coerceIn(0f, usableW)
                val nextFrac = (nextX / usableW).coerceIn(0f, 1f)
                dragFraction = nextFrac
                latestOnChange(valueRange.start + nextFrac * span)
                change.consume()
              }
              val finalValue = valueRange.start + dragFraction * span
              isDragging = false
              latestOnFinished(finalValue)
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
        val cy = size.height / 2f
        val thumbR = (if (isDragging) 12.dp else 11.dp).toPx()
        val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
        val thumbX = thumbR + usableW * fraction.coerceIn(0f, 1f)
        val trackH = 4.dp.toPx()
        drawRoundRect(
          color = Color.White.copy(alpha = 0.16f),
          topLeft = Offset(thumbR, cy - trackH / 2f),
          size = Size(usableW, trackH),
          cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
        )
        if (fraction > 0.005f) {
          drawRoundRect(
            color = accentColor,
            topLeft = Offset(thumbR, cy - trackH / 2f),
            size = Size((usableW * fraction).coerceAtLeast(trackH), trackH),
            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
          )
        }
        drawCircle(
          color = Color.Black.copy(alpha = 0.35f),
          radius = thumbR + 1.dp.toPx(),
          center = Offset(thumbX, cy + 1.dp.toPx()),
        )
        drawCircle(color = Color.White, radius = thumbR, center = Offset(thumbX, cy))
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IosColorSwatchGrid(
  selectedHex: Long,
  swatches: List<Pair<String, Long>>,
  accentColor: Color,
  testTagPrefix: String,
  onSelectColor: (Long) -> Unit,
  onPreviewColor: (Long) -> Unit,
) {
  var showCustomPicker by remember { mutableStateOf(false) }

  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    swatches.forEach { (label, hex) ->
      val isSelected = (selectedHex and 0xFFFFFFL) == (hex and 0xFFFFFFL)
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onSelectColor(hex) }
            .testTag("${testTagPrefix}_${label.lowercase().replace(" ", "_")}"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(Color(hex.toInt()))
              .border(
                width = 2.dp,
                color = if (isSelected) accentColor else Color.White.copy(alpha = 0.20f),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (isSelected) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "$label selected",
              tint = contrastingOnColor(Color(hex.toInt())),
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }
    Box(
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(44.dp)
          .clip(CircleShape)
          .clickable { showCustomPicker = !showCustomPicker }
          .testTag("${testTagPrefix}_custom"),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(32.dp)
            .clip(CircleShape)
            .background(
              Brush.sweepGradient(
                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
              )
            )
            .border(
              width = if (showCustomPicker) 2.5.dp else 1.dp,
              color = if (showCustomPicker) Color.White else Color.White.copy(alpha = 0.25f),
              shape = CircleShape,
            ),
      )
    }
  }

  AnimatedVisibility(visible = showCustomPicker) {
    val initialHsv =
      remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(selectedHex.toInt(), it) }
      }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var bri by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.05f)) }
    fun buildHex(): Long =
      Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), bri.coerceIn(0f, 1f)).toArgb().toLong() and 0xFFFFFFFFL

    Column(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      IosKnobSlider(
        label = "Hue",
        valueText = "${hue.roundToInt()}°",
        value = hue,
        valueRange = 0f..360f,
        accentColor = Color.hsv(hue.coerceIn(0f, 360f), 0.9f, 1f),
        onValueChange = {
          hue = it
          onPreviewColor(buildHex())
        },
        onValueChangeFinished = {
          hue = it
          onSelectColor(buildHex())
        },
        testTag = "${testTagPrefix}_hue_slider",
      )
      IosKnobSlider(
        label = "Saturation",
        valueText = "${(sat * 100).roundToInt()}%",
        value = sat * 100f,
        valueRange = 0f..100f,
        accentColor = accentColor,
        onValueChange = {
          sat = it / 100f
          onPreviewColor(buildHex())
        },
        onValueChangeFinished = {
          sat = it / 100f
          onSelectColor(buildHex())
        },
        testTag = "${testTagPrefix}_sat_slider",
      )
      IosKnobSlider(
        label = "Brightness",
        valueText = "${(bri * 100).roundToInt()}%",
        value = bri * 100f,
        valueRange = 0f..100f,
        accentColor = accentColor,
        onValueChange = {
          bri = it / 100f
          onPreviewColor(buildHex())
        },
        onValueChangeFinished = {
          bri = it / 100f
          onSelectColor(buildHex())
        },
        testTag = "${testTagPrefix}_bri_slider",
      )
    }
  }
}

@Composable
internal fun IosChoicePill(
  label: String,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  fullWidthRounded: Boolean = true,
) {
  Surface(
    shape = RoundedCornerShape(if (fullWidthRounded) 12.dp else 999.dp),
    color = if (selected) accentColor else Color.White.copy(alpha = 0.08f),
    modifier =
      modifier
        .heightIn(min = 38.dp)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(if (fullWidthRounded) 12.dp else 999.dp))
        .clickable(onClick = onClick),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
      Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = if (selected) contrastingOnColor(accentColor) else Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
