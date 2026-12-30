package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.ProgressBarColorMode
import com.example.data.model.ProgressBarKnobStyle
import com.example.data.model.ProgressBarRightTimeMode
import com.example.data.model.ProgressBarStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val WaveformHeights =
  floatArrayOf(
    0.34f, 0.56f, 0.42f, 0.78f, 0.94f, 0.62f, 0.48f, 0.85f, 0.68f, 0.36f,
    0.72f, 0.98f, 0.54f, 0.44f, 0.82f, 0.90f, 0.60f, 0.38f, 0.74f, 0.64f,
    0.88f, 0.50f, 0.42f, 0.76f, 0.58f, 0.92f, 0.66f, 0.46f, 0.80f, 0.52f,
    0.34f, 0.70f, 0.84f, 0.48f, 0.62f, 0.40f,
  )

private val coverColorCache = LinkedHashMap<String, Color>()

/**
 * Lightweight dominant-color extractor from the current video poster/backdrop using Coil.
 * Caches results in memory to avoid repeated bitmap sampling during playback.
 */
suspend fun extractCoverDominantColor(context: Context, imageUrl: String?): Color? {
  val clean = imageUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) } ?: return null
  synchronized(coverColorCache) {
    coverColorCache[clean]?.let { return it }
  }
  return withContext(Dispatchers.IO) {
    runCatching {
      val loader = NovaImageLoader.get(context)
      val request =
        ImageRequest.Builder(context)
          .data(clean)
          .size(24, 24)
          .allowHardware(false)
          .build()
      val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
      val drawable = result.drawable as? BitmapDrawable ?: return@runCatching null
      val bmp: Bitmap = drawable.bitmap ?: return@runCatching null
      var rSum = 0L
      var gSum = 0L
      var bSum = 0L
      var count = 0L
      val stepX = (bmp.width / 8).coerceAtLeast(1)
      val stepY = (bmp.height / 8).coerceAtLeast(1)
      for (y in 0 until bmp.height step stepY) {
        for (x in 0 until bmp.width step stepX) {
          val px = bmp.getPixel(x, y)
          val r = (px shr 16) and 0xFF
          val g = (px shr 8) and 0xFF
          val b = px and 0xFF
          val max = maxOf(r, g, b)
          val min = minOf(r, g, b)
          val sat = if (max == 0) 0f else (max - min).toFloat() / max.toFloat()
          if (max in 48..245 && sat >= 0.16f) {
            rSum += r
            gSum += g
            bSum += b
            count++
          }
        }
      }
      if (count == 0L) return@runCatching null
      val color =
        Color(
          red = (rSum / count).toInt().coerceIn(0, 255) / 255f,
          green = (gSum / count).toInt().coerceIn(0, 255) / 255f,
          blue = (bSum / count).toInt().coerceIn(0, 255) / 255f,
        )
      // Lift dark dominant tones slightly so seek bar stays crisp on AMOLED black
      val hsv = FloatArray(3)
      android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
          (color.red * 255f).toInt(),
          (color.green * 255f).toInt(),
          (color.blue * 255f).toInt(),
        ),
        hsv,
      )
      val lifted =
        Color.hsv(
          hue = hsv[0],
          saturation = hsv[1].coerceIn(0.35f, 0.90f),
          value = hsv[2].coerceAtLeast(0.76f),
        )
      synchronized(coverColorCache) {
        if (coverColorCache.size > 80) coverColorCache.clear()
        coverColorCache[clean] = lifted
      }
      lifted
    }.getOrNull()
  }
}

/**
 * Resolves active seek-bar color from the user's selected color mode.
 */
fun resolveProgressBarColor(
  colorMode: ProgressBarColorMode,
  themeAccent: Color,
  onDarkBackdrop: Boolean,
  coverColor: Color? = null,
): Color =
  when (colorMode) {
    ProgressBarColorMode.ACCENT -> themeAccent
    ProgressBarColorMode.YOUR_LIGHT ->
      Color(
        red = (themeAccent.red * 0.48f + 0.52f).coerceIn(0f, 1f),
        green = (themeAccent.green * 0.48f + 0.52f).coerceIn(0f, 1f),
        blue = (themeAccent.blue * 0.48f + 0.52f).coerceIn(0f, 1f),
      )
    ProgressBarColorMode.WHITE -> if (onDarkBackdrop) Color.White else Color(0xFF18181B)
    ProgressBarColorMode.FROM_COVER -> coverColor ?: themeAccent
  }

fun resolveEffectiveKnob(
  barStyle: ProgressBarStyle,
  knobStyle: ProgressBarKnobStyle,
): ProgressBarKnobStyle =
  if (knobStyle == ProgressBarKnobStyle.WITH_STYLE) {
    when (barStyle) {
      ProgressBarStyle.HAIRLINE -> ProgressBarKnobStyle.NONE
      ProgressBarStyle.BOLD -> ProgressBarKnobStyle.NONE
      ProgressBarStyle.THUMB -> ProgressBarKnobStyle.DOT
      ProgressBarStyle.WAVEFORM -> ProgressBarKnobStyle.NONE
      ProgressBarStyle.RIBBONS -> ProgressBarKnobStyle.DOT
    }
  } else {
    knobStyle
  }

fun formatSeekTimestamp(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L)
  val hours = totalSec / 3600L
  val minutes = (totalSec % 3600L) / 60L
  val seconds = totalSec % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%d:%02d", minutes, seconds)
  }
}

/**
 * Pure Canvas renderer supporting all 5 seek-bar styles, 5 knob modes, and 50%–200% thickness.
 */
@Composable
fun CustomProgressTrackCanvas(
  progress: Float,
  style: ProgressBarStyle,
  knobStyle: ProgressBarKnobStyle,
  activeColor: Color,
  inactiveColor: Color,
  thicknessPercent: Int = 100,
  ringCutoutColor: Color = Color(0xFF101014),
  modifier: Modifier = Modifier,
) {
  val clampedProgress = progress.coerceIn(0f, 1f)
  val scale = (thicknessPercent.coerceIn(50, 200) / 100f)
  val effectiveKnob = resolveEffectiveKnob(style, knobStyle)

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val padX =
      when (effectiveKnob) {
        ProgressBarKnobStyle.DOT -> (5.5.dp.toPx() * scale.coerceIn(0.85f, 1.35f)).coerceAtMost(h / 2f)
        ProgressBarKnobStyle.RING -> (6.dp.toPx() * scale.coerceIn(0.85f, 1.35f)).coerceAtMost(h / 2f)
        ProgressBarKnobStyle.LINE -> 3.dp.toPx()
        else -> 2.dp.toPx()
      }
    val usableW = (w - padX * 2f).coerceAtLeast(1f)
    val thumbX = padX + usableW * clampedProgress

    when (style) {
      ProgressBarStyle.HAIRLINE -> {
        val barH = (2.dp.toPx() * scale).coerceIn(1.2.dp.toPx(), 7.dp.toPx())
        drawRoundRect(
          color = inactiveColor,
          topLeft = Offset(padX, cy - barH / 2f),
          size = Size(usableW, barH),
          cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        if (clampedProgress > 0f) {
          drawRoundRect(
            color = activeColor,
            topLeft = Offset(padX, cy - barH / 2f),
            size = Size((usableW * clampedProgress).coerceAtLeast(barH), barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
          )
        }
      }

      ProgressBarStyle.BOLD -> {
        val barH = (5.8.dp.toPx() * scale).coerceIn(3.dp.toPx(), 12.dp.toPx())
        drawRoundRect(
          color = inactiveColor,
          topLeft = Offset(padX, cy - barH / 2f),
          size = Size(usableW, barH),
          cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        if (clampedProgress > 0f) {
          drawRoundRect(
            color = activeColor,
            topLeft = Offset(padX, cy - barH / 2f),
            size = Size((usableW * clampedProgress).coerceAtLeast(barH), barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
          )
        }
      }

      ProgressBarStyle.THUMB -> {
        val barH = (3.4.dp.toPx() * scale).coerceIn(2.dp.toPx(), 8.5.dp.toPx())
        drawRoundRect(
          color = inactiveColor,
          topLeft = Offset(padX, cy - barH / 2f),
          size = Size(usableW, barH),
          cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        if (clampedProgress > 0f) {
          drawRoundRect(
            color = activeColor,
            topLeft = Offset(padX, cy - barH / 2f),
            size = Size((usableW * clampedProgress).coerceAtLeast(barH), barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
          )
        }
      }

      ProgressBarStyle.WAVEFORM -> {
        val count = WaveformHeights.size
        val step = usableW / count.toFloat()
        val barW = (step * 0.56f * scale.coerceIn(0.75f, 1.25f)).coerceIn(1.8.dp.toPx(), step * 0.80f)
        val maxAmp = (h * 0.72f * scale.coerceIn(0.75f, 1.15f)).coerceAtMost(h * 0.90f)
        for (i in 0 until count) {
          val cx = padX + i * step + step / 2f
          val barH = (maxAmp * WaveformHeights[i]).coerceAtLeast(3.dp.toPx())
          val lit = cx <= thumbX
          drawRoundRect(
            color = if (lit) activeColor else inactiveColor,
            topLeft = Offset(cx - barW / 2f, cy - barH / 2f),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
          )
        }
      }

      ProgressBarStyle.RIBBONS -> {
        val baseStroke = (2.6.dp.toPx() * scale).coerceIn(1.6.dp.toPx(), 6.dp.toPx())
        // Inactive straight baseline track
        drawRoundRect(
          color = inactiveColor,
          topLeft = Offset(padX, cy - baseStroke / 2f),
          size = Size(usableW, baseStroke),
          cornerRadius = CornerRadius(baseStroke / 2f, baseStroke / 2f),
        )
        val activeLen = (thumbX - padX).coerceAtLeast(0f)
        if (activeLen > 2f) {
          val amp = (h * 0.28f * scale.coerceIn(0.7f, 1.18f)).coerceAtMost(h * 0.36f)
          val waveLen = 34.dp.toPx()
          val samples = 48
          val wavePath1 = Path()
          val wavePath2 = Path()
          for (i in 0..samples) {
            val t = i.toFloat() / samples.toFloat()
            val x = padX + activeLen * t
            val envelope = sin(t * PI).toFloat().coerceAtLeast(0f)
            val y1 = cy + sin((x / waveLen) * 2.0 * PI).toFloat() * amp * envelope
            val y2 = cy - sin((x / waveLen) * 2.0 * PI + 0.9).toFloat() * (amp * 0.78f) * envelope
            if (i == 0) {
              wavePath1.moveTo(x, y1)
              wavePath2.moveTo(x, y2)
            } else {
              wavePath1.lineTo(x, y1)
              wavePath2.lineTo(x, y2)
            }
          }
          drawPath(
            path = wavePath2,
            color = activeColor.copy(alpha = 0.42f),
            style = Stroke(width = (baseStroke * 0.72f).coerceAtLeast(1.2.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawPath(
            path = wavePath1,
            color = activeColor,
            style = Stroke(width = (baseStroke * 0.88f).coerceAtLeast(1.6.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          // Crisp straight core line for instant progress clarity
          drawRoundRect(
            color = activeColor,
            topLeft = Offset(padX, cy - baseStroke / 2f),
            size = Size(activeLen.coerceAtLeast(baseStroke), baseStroke),
            cornerRadius = CornerRadius(baseStroke / 2f, baseStroke / 2f),
          )
        }
      }
    }

    // Draw selected knob on top
    when (effectiveKnob) {
      ProgressBarKnobStyle.DOT -> {
        val r = (5.2.dp.toPx() * scale.coerceIn(0.85f, 1.35f)).coerceAtMost(h * 0.42f)
        drawCircle(color = activeColor, radius = r, center = Offset(thumbX, cy))
      }
      ProgressBarKnobStyle.LINE -> {
        val lw = (2.6.dp.toPx() * scale.coerceIn(0.85f, 1.25f)).coerceAtMost(4.5.dp.toPx())
        val lh = (14.dp.toPx() * scale.coerceIn(0.85f, 1.25f)).coerceAtMost(h * 0.86f)
        drawRoundRect(
          color = activeColor,
          topLeft = Offset(thumbX - lw / 2f, cy - lh / 2f),
          size = Size(lw, lh),
          cornerRadius = CornerRadius(lw / 2f, lw / 2f),
        )
      }
      ProgressBarKnobStyle.RING -> {
        val r = (5.4.dp.toPx() * scale.coerceIn(0.85f, 1.35f)).coerceAtMost(h * 0.42f)
        val sw = (2.2.dp.toPx() * scale.coerceIn(0.85f, 1.25f)).coerceAtMost(3.5.dp.toPx())
        drawCircle(color = ringCutoutColor, radius = r, center = Offset(thumbX, cy))
        drawCircle(color = activeColor, radius = r, center = Offset(thumbX, cy), style = Stroke(width = sw))
      }
      ProgressBarKnobStyle.NONE, ProgressBarKnobStyle.WITH_STYLE -> Unit
    }
  }
}

/**
 * Interactive seek bar with zero-lag direct pointer tracking and tappable right-hand timestamp
 * toggling between Time Left (-04:12) and Total Length (12:20).
 */
@Composable
fun CustomizableVodScrubBar(
  positionMs: Long,
  durationMs: Long,
  style: ProgressBarStyle,
  knobStyle: ProgressBarKnobStyle,
  colorMode: ProgressBarColorMode,
  thicknessPercent: Int,
  rightTimeMode: ProgressBarRightTimeMode,
  themeAccent: Color,
  coverColor: Color? = null,
  onSeekTo: (Long) -> Unit,
  onToggleRightTimeMode: () -> Unit,
  compact: Boolean = false,
  onDarkBackdrop: Boolean = true,
  streamUrl: String? = null,
  streamHeaders: Map<String, String> = emptyMap(),
  storyboardVttUrl: String? = null,
  modifier: Modifier = Modifier,
) {
  val safeDuration = durationMs.coerceAtLeast(0L)
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFraction by remember { mutableFloatStateOf(0f) }
  var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
  var barWidthPx by remember { mutableIntStateOf(1) }

  // Clear pending seek hold once ExoPlayer catches up or after a short safety timeout
  androidx.compose.runtime.LaunchedEffect(pendingSeekTargetMs, positionMs) {
    val target = pendingSeekTargetMs ?: return@LaunchedEffect
    if (kotlin.math.abs(positionMs - target) <= 2_500L) {
      pendingSeekTargetMs = null
    }
  }
  androidx.compose.runtime.LaunchedEffect(pendingSeekTargetMs) {
    if (pendingSeekTargetMs != null) {
      kotlinx.coroutines.delay(1_200L)
      pendingSeekTargetMs = null
    }
  }

  val displayedMs =
    when {
      isScrubbing -> (scrubFraction * safeDuration).roundToLong().coerceIn(0L, safeDuration)
      pendingSeekTargetMs != null -> pendingSeekTargetMs!!.coerceIn(0L, safeDuration)
      else -> positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else Long.MAX_VALUE)
    }

  val progressFraction =
    when {
      isScrubbing -> scrubFraction.coerceIn(0f, 1f)
      safeDuration > 0L -> (displayedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
      else -> 0f
    }
  val latestProgressFraction by rememberUpdatedState(progressFraction)

  val activeBarColor =
    resolveProgressBarColor(
      colorMode = colorMode,
      themeAccent = themeAccent,
      onDarkBackdrop = onDarkBackdrop,
      coverColor = coverColor,
    )
  val inactiveBarColor =
    if (onDarkBackdrop) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f)
  val timeColor =
    if (onDarkBackdrop) Color.White.copy(alpha = 0.92f) else NovaTheme.colors.textSecondary

  val rightTimeLabel =
    if (safeDuration <= 0L) {
      "--:--"
    } else if (rightTimeMode == ProgressBarRightTimeMode.TIME_LEFT) {
      "-${formatSeekTimestamp((safeDuration - displayedMs).coerceAtLeast(0L))}"
    } else {
      formatSeekTimestamp(safeDuration)
    }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
  ) {
    Text(
      text = formatSeekTimestamp(displayedMs),
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = if (compact) 11.sp else 12.sp,
          fontFeatureSettings = "tnum",
        ),
      color = timeColor,
      modifier = Modifier.testTag("vod_scrub_current_time"),
    )

    Box(
      modifier =
        Modifier.weight(1f)
          .height(if (compact) 32.dp else 36.dp)
          .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
          .pointerInput(safeDuration) {
            if (safeDuration <= 0L) return@pointerInput
            val grabRadiusPx = 28.dp.toPx()
            val edgePadPx = 6.dp.toPx()
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val w = barWidthPx.toFloat().coerceAtLeast(1f)
              val usableW = (w - edgePadPx * 2f).coerceAtLeast(1f)
              val startFrac = latestProgressFraction.coerceIn(0f, 1f)
              val currentKnobX = edgePadPx + usableW * startFrac
              if (kotlin.math.abs(down.position.x - currentKnobX) > grabRadiusPx) {
                return@awaitEachGesture
              }
              val grabOffset = down.position.x - currentKnobX
              pendingSeekTargetMs = null
              isScrubbing = true
              scrubFraction = startFrac
              down.consume()
              val pointerId = down.id
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
                val nextX = (change.position.x - grabOffset - edgePadPx).coerceIn(0f, usableW)
                scrubFraction = (nextX / usableW).coerceIn(0f, 1f)
                change.consume()
              }
              val targetMs = (scrubFraction * safeDuration).roundToLong().coerceIn(0L, safeDuration)
              pendingSeekTargetMs = targetMs
              isScrubbing = false
              onSeekTo(targetMs)
            }
          }
          .testTag("vod_scrub_slider"),
      contentAlignment = Alignment.Center,
    ) {
      CustomProgressTrackCanvas(
        progress = progressFraction,
        style = style,
        knobStyle = knobStyle,
        activeColor = activeBarColor,
        inactiveColor = inactiveBarColor,
        thicknessPercent = thicknessPercent,
        ringCutoutColor = if (onDarkBackdrop) Color(0xFF0A0A0E) else NovaTheme.colors.canvas,
        modifier = Modifier.fillMaxWidth().height(if (compact) 24.dp else 28.dp),
      )
    }

    Box(
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onToggleRightTimeMode)
          .padding(horizontal = 4.dp, vertical = 4.dp)
          .testTag("vod_scrub_total_duration"),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = rightTimeLabel,
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 11.sp else 12.sp,
            fontFeatureSettings = "tnum",
          ),
        color = timeColor.copy(alpha = 0.80f),
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressBarStyleBottomSheet(
  selectedStyle: ProgressBarStyle,
  knobStyle: ProgressBarKnobStyle,
  activeBarColor: Color,
  thicknessPercent: Int,
  onSelect: (ProgressBarStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheetSurface = if (colors.isDark) Color(0xFF101012) else Color.White

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetSurface,
    contentColor = colors.textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 6.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)),
      )
    },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(top = 4.dp, bottom = 22.dp)
          .testTag("progress_bar_style_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Style",
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
          ),
        color = colors.textPrimary,
      )

      val rows = ProgressBarStyle.entries.chunked(2)
      rows.forEach { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { option ->
            val selected = option == selectedStyle
            ProgressBarPreviewGridCard(
              label = option.label,
              selected = selected,
              style = option,
              knobStyle = knobStyle,
              activeBarColor = activeBarColor,
              thicknessPercent = thicknessPercent,
              testTag = "progress_style_option_${option.name.lowercase()}",
              onClick = {
                onSelect(option)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressBarKnobBottomSheet(
  selectedKnob: ProgressBarKnobStyle,
  barStyle: ProgressBarStyle,
  activeBarColor: Color,
  thicknessPercent: Int,
  onSelect: (ProgressBarKnobStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheetSurface = if (colors.isDark) Color(0xFF101012) else Color.White

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetSurface,
    contentColor = colors.textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 6.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)),
      )
    },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(top = 4.dp, bottom = 22.dp)
          .testTag("progress_bar_knob_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Progress bar knob",
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
          ),
        color = colors.textPrimary,
      )

      val rows = ProgressBarKnobStyle.entries.chunked(2)
      rows.forEach { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { option ->
            val selected = option == selectedKnob
            ProgressBarPreviewGridCard(
              label = option.label,
              selected = selected,
              style = barStyle,
              knobStyle = option,
              activeBarColor = activeBarColor,
              thicknessPercent = thicknessPercent,
              testTag = "progress_knob_option_${option.name.lowercase()}",
              onClick = {
                onSelect(option)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun ProgressBarPreviewGridCard(
  label: String,
  selected: Boolean,
  style: ProgressBarStyle,
  knobStyle: ProgressBarKnobStyle,
  activeBarColor: Color,
  thicknessPercent: Int,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val cardBg =
    if (selected) {
      if (colors.isDark) Color(0xFF28282E) else colors.surfaceElevated
    } else {
      if (colors.isDark) Color(0xFF17171B) else colors.surfaceCard
    }
  val borderColor =
    if (selected) colors.accentBlue else if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
  val previewBg = if (colors.isDark) Color(0xFF13131A) else Color(0xFFE9EBF0)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardBg,
    border = BorderStroke(if (selected) 1.8.dp else 0.9.dp, borderColor),
    modifier =
      modifier
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(previewBg)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        CustomProgressTrackCanvas(
          progress = 0.56f,
          style = style,
          knobStyle = knobStyle,
          activeColor = activeBarColor,
          inactiveColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f),
          thicknessPercent = thicknessPercent,
          ringCutoutColor = previewBg,
          modifier = Modifier.fillMaxWidth().height(28.dp),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = label,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              fontSize = 14.sp,
            ),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (selected) {
          Box(
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .border(1.5.dp, colors.accentBlue, CircleShape)
                .background(colors.accentBlue.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Check,
              contentDescription = "Selected",
              tint = colors.accentBlue,
              modifier = Modifier.size(12.dp),
            )
          }
        }
      }
    }
  }
}
