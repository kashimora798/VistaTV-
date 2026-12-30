package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.theme.formatColorHex
import com.example.ui.theme.parseAccentHexColor
import kotlin.math.roundToInt

private val PresetCustomColorRow1 =
  listOf(
    Color(0xFFFF6B6B), // Coral
    Color(0xFFFFAA6B), // Peach
    Color(0xFFFFD54F), // Yellow
    Color(0xFF28C76F), // Green
    Color(0xFF4CE5FF), // Cyan
    Color(0xFF338EFF), // Blue
  )

private val PresetCustomColorRow2 =
  listOf(
    Color(0xFFA855F7), // Purple
    Color(0xFFDE6699), // Pink
    Color(0xFFFFFFFF), // White (Dark/AMOLED only)
    Color(0xFF000000), // Black (Light/White only)
  )

/** Crisp rounded diagonal pencil icon matching the circular accent edit button reference. */
internal val PencilEditIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "PencilEditIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(
      stroke = SolidColor(Color.Black),
      strokeLineWidth = 2.4f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
    ) {
      moveTo(15.2f, 5.2f)
      lineTo(18.8f, 8.8f)
      lineTo(9.0f, 18.6f)
      lineTo(4.6f, 19.4f)
      lineTo(5.4f, 15.0f)
      close()
    }
  }.build()
}

/** Subtle padlock vector drawn on theme-locked Black/White swatches. */
internal val SmallLockIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "SmallLockIcon",
    defaultWidth = 16.dp,
    defaultHeight = 16.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(
      stroke = SolidColor(Color.Black),
      strokeLineWidth = 2.2f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
    ) {
      moveTo(7f, 11f)
      lineTo(17f, 11f)
      lineTo(17f, 19f)
      lineTo(7f, 19f)
      close()
      moveTo(9f, 11f)
      lineTo(9f, 8f)
      curveTo(9f, 6.2f, 10.3f, 5f, 12f, 5f)
      curveTo(13.7f, 5f, 15f, 6.2f, 15f, 8f)
      lineTo(15f, 11f)
    }
  }.build()
}

private fun colorToHsvArray(color: Color): FloatArray {
  val hsv = FloatArray(3)
  val argb =
    AndroidColor.rgb(
      (color.red * 255f).roundToInt().coerceIn(0, 255),
      (color.green * 255f).roundToInt().coerceIn(0, 255),
      (color.blue * 255f).roundToInt().coerceIn(0, 255),
    )
  AndroidColor.colorToHSV(argb, hsv)
  return hsv
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomColorPickerBottomSheet(
  initialColor: Color,
  editingHex: String? = null,
  onDismiss: () -> Unit,
  onSaveHex: (String) -> Unit,
  onDeleteHex: ((String) -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  val initialHsv = remember(initialColor) { colorToHsvArray(initialColor) }

  var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
  var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
  var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }
  var hexText by remember { mutableStateOf(formatColorHex(initialColor)) }

  val draftColor =
    remember(hue, saturation, brightness) {
      Color.hsv(
        hue = hue.coerceIn(0f, 360f),
        saturation = saturation.coerceIn(0f, 1f),
        value = brightness.coerceIn(0f, 1f),
      )
    }
  val onDraftColor = remember(draftColor) { contrastingOnColor(draftColor) }
  val draftHex = remember(draftColor) { formatColorHex(draftColor) }

  fun syncHexFromHsv(h: Float, s: Float, v: Float) {
    hexText = formatColorHex(Color.hsv(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheetSurface = if (colors.isDark) Color(0xFF111113) else Color(0xFFFFFFFF)
  val previewBg = if (colors.isDark) Color(0xFF0A0A0D) else Color(0xFFF3F4F6)
  val fieldBg = if (colors.isDark) Color(0xFF1A1A1D) else Color(0xFFECEEF2)
  val strokeSubtle = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetSurface,
    contentColor = colors.textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    contentWindowInsets = { WindowInsets.statusBars },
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
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val maxSheetContentHeight =
        if (constraints.hasBoundedHeight && maxHeight.value > 200f) maxHeight * 0.88f else 720.dp
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = maxSheetContentHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 16.dp)
            .testTag("custom_color_picker_sheet"),
      ) {
      Text(
        text = if (editingHex != null) "Edit custom color" else "Your custom color",
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
          ),
        color = colors.textPrimary,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text =
          if (editingHex != null) "Update this saved swatch or delete it."
          else "Choose a color for your theme.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
      )

      Spacer(Modifier.height(12.dp))

      // Compact Live Preview Card (solid bar, outlined "Your accent" badge, progress bar, Play / Sources buttons)
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = previewBg,
        border = BorderStroke(0.85.dp, strokeSubtle),
        modifier = Modifier.fillMaxWidth().testTag("custom_color_live_preview_card"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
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
              Box(
                modifier =
                  Modifier.width(3.5.dp)
                    .height(13.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(draftColor)
              )
              Text(
                text = "Live Preview",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
              )
            }
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = draftColor.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
              border = BorderStroke(1.dp, draftColor.copy(alpha = 0.72f)),
            ) {
              Text(
                text = "Your accent",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color =
                  if (!colors.isDark && draftColor.luminance() > 0.65f) Color(0xFF1F2937)
                  else draftColor,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
              )
            }
          }
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(draftColor),
          )
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (colors.isDark) Color(0xFF232328) else Color(0xFFDCDCE2)),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth(0.62f)
                  .height(4.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(draftColor),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = draftColor,
              modifier = Modifier.weight(1f),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Play",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = onDraftColor,
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (colors.isDark) Color(0xFF18181B) else Color.White,
              border = BorderStroke(0.85.dp, strokeSubtle),
              modifier = Modifier.weight(1f),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Sources",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = colors.textPrimary,
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      // Preset color dots (2 rows)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PresetDotRow(
          colorsList = PresetCustomColorRow1,
          selectedHex = draftHex,
          isDark = colors.isDark,
          onPick = { picked ->
            val hsv = colorToHsvArray(picked)
            hue = hsv[0]
            saturation = hsv[1]
            brightness = hsv[2]
            hexText = formatColorHex(picked)
          },
        )
        PresetDotRow(
          colorsList = PresetCustomColorRow2,
          selectedHex = draftHex,
          isDark = colors.isDark,
          onPick = { picked ->
            val hsv = colorToHsvArray(picked)
            hue = hsv[0]
            saturation = hsv[1]
            brightness = hsv[2]
            hexText = formatColorHex(picked)
          },
        )
      }

      Spacer(Modifier.height(18.dp))

      // Smooth pointer-captured Hue slider (0°–360°)
      val hueBrush =
        remember {
          Brush.horizontalGradient(
            colors =
              (0..6).map { idx ->
                Color.hsv((idx * 60f).coerceAtMost(360f), 1f, 1f)
              },
          )
        }
      SmoothGradientSlider(
        label = "Hue",
        readout = "${hue.roundToInt()}°",
        fraction = (hue / 360f).coerceIn(0f, 1f),
        trackBrush = hueBrush,
        testTag = "custom_color_hue_slider",
        onFractionChange = { f ->
          hue = (f * 360f).coerceIn(0f, 360f)
          syncHexFromHsv(hue, saturation, brightness)
        },
      )

      Spacer(Modifier.height(14.dp))

      // Smooth pointer-captured Saturation slider (0%–100%)
      val satBrush =
        remember(hue) {
          Brush.horizontalGradient(
            colors = listOf(Color.White, Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)),
          )
        }
      SmoothGradientSlider(
        label = "Saturation",
        readout = "${(saturation * 100f).roundToInt()}%",
        fraction = saturation.coerceIn(0f, 1f),
        trackBrush = satBrush,
        testTag = "custom_color_saturation_slider",
        onFractionChange = { f ->
          saturation = f.coerceIn(0f, 1f)
          syncHexFromHsv(hue, saturation, brightness)
        },
      )

      Spacer(Modifier.height(14.dp))

      // Smooth pointer-captured Brightness slider (0%–100%)
      val briBrush =
        remember(hue, saturation) {
          Brush.horizontalGradient(
            colors = listOf(Color.Black, Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), 1f)),
          )
        }
      SmoothGradientSlider(
        label = "Brightness",
        readout = "${(brightness * 100f).roundToInt()}%",
        fraction = brightness.coerceIn(0f, 1f),
        trackBrush = briBrush,
        testTag = "custom_color_brightness_slider",
        onFractionChange = { f ->
          brightness = f.coerceIn(0f, 1f)
          syncHexFromHsv(hue, saturation, brightness)
        },
      )

      Spacer(Modifier.height(18.dp))

      // Editable Hex color input (two-way synced with sliders)
      Text(
        text = "Hex color",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
      )
      Spacer(Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = fieldBg,
        border = BorderStroke(0.9.dp, strokeSubtle),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier.size(18.dp)
                .clip(CircleShape)
                .background(draftColor)
                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape),
          )
          BasicTextField(
            value = hexText,
            onValueChange = { raw ->
              val filtered =
                raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
              hexText = filtered
              val parsed = parseAccentHexColor(filtered)
              if (parsed != null) {
                val hsv = colorToHsvArray(parsed)
                hue = hsv[0]
                saturation = hsv[1]
                brightness = hsv[2]
              }
            },
            singleLine = true,
            textStyle =
              MaterialTheme.typography.bodyLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
              ),
            cursorBrush = SolidColor(draftColor),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.weight(1f).testTag("custom_color_hex_input"),
          )
        }
      }

      Spacer(Modifier.height(20.dp))

      if (editingHex != null && onDeleteHex != null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFFEF4444).copy(alpha = if (colors.isDark) 0.14f else 0.10f),
          border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable {
                onDeleteHex(editingHex)
                onDismiss()
              }
              .testTag("custom_color_delete_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Trash,
              contentDescription = "Delete color",
              tint = Color(0xFFEF4444),
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Delete color",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = Color(0xFFEF4444),
            )
          }
        }
        Spacer(Modifier.height(12.dp))
      }

      // Bottom Cancel / Save theme bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(16.dp))
              .clickable(onClick = onDismiss)
              .padding(horizontal = 18.dp, vertical = 14.dp)
              .testTag("custom_color_cancel_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Cancel",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
          )
        }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (colors.isDark) Color.White else draftColor,
          modifier =
            Modifier.weight(1f)
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable {
                onSaveHex(draftHex)
                onDismiss()
              }
              .testTag("custom_color_save_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Save theme",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = if (colors.isDark) Color(0xFF0A0A0C) else onDraftColor,
            )
          }
        }
      }
      }
    }
  }
}

@Composable
private fun PresetDotRow(
  colorsList: List<Color>,
  selectedHex: String,
  isDark: Boolean,
  onPick: (Color) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    colorsList.forEach { dotColor ->
      val dotHex = formatColorHex(dotColor)
      val selected = dotHex.equals(selectedHex, ignoreCase = true)
      val locked =
        (dotHex == "#FFFFFF" && !isDark) || (dotHex == "#000000" && isDark)
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .then(
              if (locked) Modifier
              else Modifier.clickable { onPick(dotColor) }
            )
            .testTag("custom_color_preset_${dotHex.removePrefix("#").lowercase()}"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(40.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF232327) else Color(0xFFE5E7EB))
              .then(
                if (selected) Modifier.border(2.dp, if (isDark) Color.White else Color(0xFF111827), CircleShape)
                else Modifier,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(30.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (locked) 0.36f else 1f))
                .border(
                  0.8.dp,
                  if (dotHex == "#000000") Color.White.copy(alpha = 0.28f)
                  else if (dotHex == "#FFFFFF") Color.Black.copy(alpha = 0.20f)
                  else Color.Transparent,
                  CircleShape,
                ),
            contentAlignment = Alignment.Center,
          ) {
            if (locked) {
              Icon(
                imageVector = SmallLockIcon,
                contentDescription = "Locked in current theme",
                tint = if (dotHex == "#FFFFFF") Color(0xFF111827) else Color.White,
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Direct-tracking horizontal gradient slider with zero touch slop and zero snap/jump on release.
 */
@Composable
private fun SmoothGradientSlider(
  label: String,
  readout: String,
  fraction: Float,
  trackBrush: Brush,
  testTag: String,
  onFractionChange: (Float) -> Unit,
) {
  val colors = NovaTheme.colors
  val density = LocalDensity.current
  var trackWidthPx by remember { mutableIntStateOf(1) }
  val thumbWidthPx = remember(density) { with(density) { 4.dp.toPx() } }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.textPrimary,
      )
      Text(
        text = readout,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Medium,
          ),
        color = colors.textSecondary,
      )
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(40.dp)
          .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
          .pointerInput(Unit) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val w = trackWidthPx.toFloat().coerceAtLeast(1f)
              onFractionChange((down.position.x / w).coerceIn(0f, 1f))
              down.consume()
              val pointerId = down.id
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
                val next = (change.position.x / w).coerceIn(0f, 1f)
                onFractionChange(next)
                change.consume()
              }
            }
          }
          .testTag(testTag),
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackBrush),
      )
      val thumbOffsetX =
        ((fraction.coerceIn(0f, 1f) * trackWidthPx) - (thumbWidthPx / 2f))
          .roundToInt()
          .coerceIn(0, (trackWidthPx - thumbWidthPx.roundToInt()).coerceAtLeast(0))
      Box(
        modifier =
          Modifier.offset { IntOffset(thumbOffsetX, 0) }
            .width(4.dp)
            .height(32.dp)
            .shadow(4.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White),
      )
    }
  }
}
