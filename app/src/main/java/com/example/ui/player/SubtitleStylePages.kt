package com.example.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SUBTITLE_DARK_COLOR_SWATCHES
import com.example.data.model.SUBTITLE_TEXT_COLOR_SWATCHES
import com.example.data.model.SubtitleAlignmentOption
import com.example.data.model.SubtitleBackgroundMode
import com.example.data.model.SubtitleEdgeStyle
import com.example.data.model.SubtitleFontOption
import com.example.data.model.SubtitlePositionAnchor
import com.example.data.model.SubtitleStyleConfig
import java.util.Locale
import kotlin.math.roundToInt

internal enum class SubtitleStyleSubPage(val title: String) {
  FONT("Font"),
  SIZE("Size & Opacity"),
  SPACING("Spacing & Alignment"),
  EDGE("Edge Style"),
  OUTLINE("Outline"),
  SHADOW("Shadow"),
  BACKGROUND("Background Box"),
  POSITION("Position"),
}

/**
 * Reikai-style iOS grouped `Style` menu + 8 dedicated drill-down sub-pages.
 * During slider drags, [onPreviewStyle] updates only lightweight in-memory UI state at 60fps;
 * [onCommitStyle] persists to DataStore on release (`onValueChangeFinished`) or discrete taps.
 */
@Composable
internal fun SubtitleStyleTabContent(
  style: SubtitleStyleConfig,
  subPage: SubtitleStyleSubPage?,
  accentColor: Color,
  onOpenSubPage: (SubtitleStyleSubPage?) -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
  onImportCustomFont: () -> Unit,
) {
  val safe = style.sanitized()
  when (subPage) {
    null ->
      StyleMainMenu(
        style = safe,
        onOpen = onOpenSubPage,
      )
    SubtitleStyleSubPage.FONT ->
      FontSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onCommitStyle = onCommitStyle,
        onImportCustomFont = onImportCustomFont,
      )
    SubtitleStyleSubPage.SIZE ->
      SizeOpacitySubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.SPACING ->
      SpacingAlignmentSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.EDGE ->
      EdgeStyleSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.OUTLINE ->
      OutlineSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.SHADOW ->
      ShadowSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.BACKGROUND ->
      BackgroundBoxSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
    SubtitleStyleSubPage.POSITION ->
      PositionSubPage(
        style = safe,
        accentColor = accentColor,
        onBack = { onOpenSubPage(null) },
        onPreviewStyle = onPreviewStyle,
        onCommitStyle = onCommitStyle,
      )
  }
}

@Composable
private fun StyleMainMenu(
  style: SubtitleStyleConfig,
  onOpen: (SubtitleStyleSubPage) -> Unit,
) {
  val fontLabel =
    if (style.fontOption == SubtitleFontOption.CUSTOM) {
      style.customFontName ?: "Custom"
    } else {
      style.fontOption.label
    }
  val letterLabel = String.format(Locale.US, "%.2f em", style.resolvedLetterSpacingEm())
  val shadowLabel = if (style.shadowStrengthPercent == 0) "Off" else "${style.shadowStrengthPercent}%"
  val rows =
    listOf(
      Triple(SubtitleStyleSubPage.FONT, "Font", fontLabel),
      Triple(SubtitleStyleSubPage.SIZE, "Size & Opacity", "${style.sizePercent}% · ${style.textOpacityPercent}%"),
      Triple(SubtitleStyleSubPage.SPACING, "Spacing & Alignment", "$letterLabel · ${style.alignment.label}"),
      Triple(SubtitleStyleSubPage.EDGE, "Edge Style", style.edgeStyle.label),
      Triple(SubtitleStyleSubPage.OUTLINE, "Outline", "${style.outlineThicknessPercent}% · ${style.outlineOpacityPercent}%"),
      Triple(SubtitleStyleSubPage.SHADOW, "Shadow", shadowLabel),
      Triple(SubtitleStyleSubPage.BACKGROUND, "Background Box", "${style.backgroundMode.label} · ${style.bgOpacityPercent}%"),
      Triple(SubtitleStyleSubPage.POSITION, "Position", "${style.positionAnchor.label} · ${style.bottomOffsetPercent}%"),
    )

  IosGroupCard {
    rows.forEachIndexed { idx, (page, title, valueText) ->
      if (idx > 0) IosHairline()
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onOpen(page) }
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("style_menu_${page.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = title,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White,
          maxLines = 1,
          modifier = Modifier.padding(end = 10.dp),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = valueText,
            fontSize = 13.sp,
            color = IosLabelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "›",
            fontSize = 18.sp,
            color = IosLabelTertiary,
          )
        }
      }
    }
  }
}

@Composable
private fun FontSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
  onImportCustomFont: () -> Unit,
) {
  val builtInFonts =
    listOf(
      SubtitleFontOption.DEFAULT,
      SubtitleFontOption.SERIF,
      SubtitleFontOption.MONO,
      SubtitleFontOption.CASUAL,
      SubtitleFontOption.CONDENSED,
      SubtitleFontOption.JAKARTA,
      SubtitleFontOption.ROUNDED,
      SubtitleFontOption.JETBRAINS,
    )

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Font", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    builtInFonts.chunked(2).forEach { pair ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        pair.forEach { option ->
          val active = style.fontOption == option
          val cardFont = rememberSubtitleFontFamilyForOption(option)
          Box(
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (active) accentColor.copy(alpha = 0.16f) else IosGroupSurfaceColor)
                .border(
                  width = if (active) 1.5.dp else 0.dp,
                  color = if (active) accentColor else Color.Transparent,
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable { onCommitStyle(style.copy(fontOption = option)) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("subtitle_font_${option.name.lowercase()}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = option.label,
                fontFamily = cardFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Aa",
                fontFamily = cardFont,
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.72f),
              )
            }
          }
        }
      }
    }

    if (!style.customFontPath.isNullOrBlank()) {
      val customActive = style.fontOption == SubtitleFontOption.CUSTOM
      val customFamily = rememberSubtitleFontFamilyForOption(SubtitleFontOption.CUSTOM, style.customFontPath)
      IosGroupCard {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable { onCommitStyle(style.copy(fontOption = SubtitleFontOption.CUSTOM)) }
              .padding(horizontal = 14.dp, vertical = 11.dp)
              .testTag("subtitle_font_custom_active"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = style.customFontName ?: "Custom Font",
            fontFamily = customFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (customActive) {
            Text(text = "✓", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accentColor)
          }
        }
      }
    }

    IosGroupCard {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onImportCustomFont)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("subtitle_import_font_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Import font... (.ttf / .otf)",
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = accentColor,
        )
        Text(text = "›", fontSize = 18.sp, color = IosLabelTertiary)
      }
    }
  }
}

@Composable
private fun SizeOpacitySubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Size & Opacity", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        IosKnobSlider(
          label = "Size",
          valueText = "${style.sizePercent}%",
          value = style.sizePercent.toFloat(),
          valueRange = 50f..200f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(sizePercent = it.roundToInt().coerceIn(50, 200))) },
          onValueChangeFinished = { onCommitStyle(style.copy(sizePercent = it.roundToInt().coerceIn(50, 200))) },
          testTag = "subtitle_size_slider",
        )
        IosKnobSlider(
          label = "Text opacity",
          valueText = "${style.textOpacityPercent}%",
          value = style.textOpacityPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(textOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(textOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_text_opacity_slider",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Text color", fontSize = 12.sp, color = IosLabelSecondary)
          IosColorSwatchGrid(
            selectedHex = style.textColorHex,
            swatches = SUBTITLE_TEXT_COLOR_SWATCHES,
            accentColor = accentColor,
            testTagPrefix = "subtitle_color",
            onPreviewColor = { onPreviewStyle(style.copy(textColorHex = it)) },
            onSelectColor = { onCommitStyle(style.copy(textColorHex = it)) },
          )
        }
      }
    }
  }
}

@Composable
private fun SpacingAlignmentSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Spacing & Alignment", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        IosKnobSlider(
          label = "Letter spacing",
          valueText = String.format(Locale.US, "%.2f em", style.resolvedLetterSpacingEm()),
          value = style.letterSpacingEmHundredths.toFloat(),
          valueRange = -5f..20f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(letterSpacingEmHundredths = it.roundToInt().coerceIn(-5, 20))) },
          onValueChangeFinished = { onCommitStyle(style.copy(letterSpacingEmHundredths = it.roundToInt().coerceIn(-5, 20))) },
          testTag = "subtitle_letter_spacing_slider",
        )
        IosKnobSlider(
          label = "Line spacing",
          valueText = "${style.lineSpacingPercent}%",
          value = style.lineSpacingPercent.toFloat(),
          valueRange = 80f..150f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(lineSpacingPercent = it.roundToInt().coerceIn(80, 150))) },
          onValueChangeFinished = { onCommitStyle(style.copy(lineSpacingPercent = it.roundToInt().coerceIn(80, 150))) },
          testTag = "subtitle_line_spacing_slider",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Alignment", fontSize = 12.sp, color = IosLabelSecondary)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SubtitleAlignmentOption.entries.forEach { align ->
              IosChoicePill(
                label = align.label,
                selected = style.alignment == align,
                accentColor = accentColor,
                onClick = { onCommitStyle(style.copy(alignment = align)) },
                modifier = Modifier.weight(1f).testTag("subtitle_align_${align.name.lowercase()}"),
              )
            }
          }
        }
        IosKnobSlider(
          label = "Wrap width",
          valueText = "${style.wrapWidthPercent}%",
          value = style.wrapWidthPercent.toFloat(),
          valueRange = 50f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(wrapWidthPercent = it.roundToInt().coerceIn(50, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(wrapWidthPercent = it.roundToInt().coerceIn(50, 100))) },
          testTag = "subtitle_wrap_width_slider",
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EdgeStyleSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Edge Style", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      FlowRow(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubtitleEdgeStyle.entries.forEach { edge ->
          IosChoicePill(
            label = edge.label,
            selected = style.edgeStyle == edge,
            accentColor = accentColor,
            fullWidthRounded = false,
            onClick = { onCommitStyle(style.copy(edgeStyle = edge)) },
            modifier = Modifier.testTag("subtitle_edge_${edge.name.lowercase()}"),
          )
        }
      }
    }
  }
}

@Composable
private fun OutlineSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Outline", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        IosKnobSlider(
          label = "Thickness",
          valueText = "${style.outlineThicknessPercent}%",
          value = style.outlineThicknessPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(outlineThicknessPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(outlineThicknessPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_outline_thickness_slider",
        )
        IosKnobSlider(
          label = "Opacity",
          valueText = "${style.outlineOpacityPercent}%",
          value = style.outlineOpacityPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(outlineOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(outlineOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_outline_opacity_slider",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Outline color", fontSize = 12.sp, color = IosLabelSecondary)
          IosColorSwatchGrid(
            selectedHex = style.outlineColorHex,
            swatches = SUBTITLE_DARK_COLOR_SWATCHES,
            accentColor = accentColor,
            testTagPrefix = "subtitle_outline_color",
            onPreviewColor = { onPreviewStyle(style.copy(outlineColorHex = it)) },
            onSelectColor = { onCommitStyle(style.copy(outlineColorHex = it)) },
          )
        }
      }
    }
  }
}

@Composable
private fun ShadowSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Shadow", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IosKnobSlider(
          label = "Intensity",
          valueText = if (style.shadowStrengthPercent == 0) "Off" else "${style.shadowStrengthPercent}%",
          value = style.shadowStrengthPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(shadowStrengthPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(shadowStrengthPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_shadow_intensity_slider",
        )
        IosKnobSlider(
          label = "Offset sideways",
          valueText = "${if (style.shadowOffsetXPercent >= 0) "+" else ""}${style.shadowOffsetXPercent}%",
          value = style.shadowOffsetXPercent.toFloat(),
          valueRange = -100f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(shadowOffsetXPercent = it.roundToInt().coerceIn(-100, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(shadowOffsetXPercent = it.roundToInt().coerceIn(-100, 100))) },
          testTag = "subtitle_shadow_x_slider",
        )
        IosKnobSlider(
          label = "Offset down",
          valueText = "${if (style.shadowOffsetYPercent >= 0) "+" else ""}${style.shadowOffsetYPercent}%",
          value = style.shadowOffsetYPercent.toFloat(),
          valueRange = -100f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(shadowOffsetYPercent = it.roundToInt().coerceIn(-100, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(shadowOffsetYPercent = it.roundToInt().coerceIn(-100, 100))) },
          testTag = "subtitle_shadow_y_slider",
        )
        IosKnobSlider(
          label = "Softness",
          valueText = "${style.shadowSoftnessPercent}%",
          value = style.shadowSoftnessPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(shadowSoftnessPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(shadowSoftnessPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_shadow_softness_slider",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Shadow color", fontSize = 12.sp, color = IosLabelSecondary)
          IosColorSwatchGrid(
            selectedHex = style.shadowColorHex,
            swatches = SUBTITLE_DARK_COLOR_SWATCHES,
            accentColor = accentColor,
            testTagPrefix = "subtitle_shadow_color",
            onPreviewColor = { onPreviewStyle(style.copy(shadowColorHex = it)) },
            onSelectColor = { onCommitStyle(style.copy(shadowColorHex = it)) },
          )
        }
      }
    }
  }
}

@Composable
private fun BackgroundBoxSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Background Box", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SubtitleBackgroundMode.entries.forEach { mode ->
            IosChoicePill(
              label = mode.label,
              selected = style.backgroundMode == mode,
              accentColor = accentColor,
              onClick = { onCommitStyle(style.copy(backgroundMode = mode)) },
              modifier = Modifier.weight(1f).testTag("subtitle_bg_mode_${mode.name.lowercase()}"),
            )
          }
        }
        IosKnobSlider(
          label = "Opacity",
          valueText = "${style.bgOpacityPercent}%",
          value = style.bgOpacityPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(bgOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(bgOpacityPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_bg_opacity_slider",
        )
        IosKnobSlider(
          label = "Corner rounding",
          valueText = "${style.bgCornerRadiusPercent}%",
          value = style.bgCornerRadiusPercent.toFloat(),
          valueRange = 0f..100f,
          accentColor = accentColor,
          onValueChange = { onPreviewStyle(style.copy(bgCornerRadiusPercent = it.roundToInt().coerceIn(0, 100))) },
          onValueChangeFinished = { onCommitStyle(style.copy(bgCornerRadiusPercent = it.roundToInt().coerceIn(0, 100))) },
          testTag = "subtitle_bg_radius_slider",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Box color", fontSize = 12.sp, color = IosLabelSecondary)
          IosColorSwatchGrid(
            selectedHex = style.bgColorHex,
            swatches = SUBTITLE_DARK_COLOR_SWATCHES,
            accentColor = accentColor,
            testTagPrefix = "subtitle_bg_color",
            onPreviewColor = { onPreviewStyle(style.copy(bgColorHex = it)) },
            onSelectColor = { onCommitStyle(style.copy(bgColorHex = it)) },
          )
        }
      }
    }
  }
}

@Composable
private fun PositionSubPage(
  style: SubtitleStyleConfig,
  accentColor: Color,
  onBack: () -> Unit,
  onPreviewStyle: (SubtitleStyleConfig) -> Unit,
  onCommitStyle: (SubtitleStyleConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    IosBackHeader("Style", "Position", accentColor, onBack = onBack, backTestTag = "style_subpage_back")
    IosGroupCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "Anchor", fontSize = 12.sp, color = IosLabelSecondary)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SubtitlePositionAnchor.entries.forEach { anchor ->
              IosChoicePill(
                label = anchor.label,
                selected = style.positionAnchor == anchor,
                accentColor = accentColor,
                onClick = { onCommitStyle(style.copy(positionAnchor = anchor)) },
                modifier = Modifier.weight(1f).testTag("subtitle_pos_anchor_${anchor.name.lowercase()}"),
              )
            }
          }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          IosKnobSlider(
            label = "Height from bottom",
            valueText = "${style.bottomOffsetPercent}%",
            value = style.bottomOffsetPercent.toFloat(),
            valueRange = 0f..45f,
            accentColor = accentColor,
            onValueChange = { onPreviewStyle(style.copy(bottomOffsetPercent = it.roundToInt().coerceIn(0, 45))) },
            onValueChangeFinished = { onCommitStyle(style.copy(bottomOffsetPercent = it.roundToInt().coerceIn(0, 45))) },
            testTag = "subtitle_bottom_offset_slider",
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(text = "0% (Very Low / Edge)", fontSize = 10.sp, color = IosLabelTertiary)
            Text(text = "45% (Raised)", fontSize = 10.sp, color = IosLabelTertiary)
          }
        }
      }
    }
  }
}
