package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NovaTheme

/**
 * Minimalist outlined capsule toggle switch shared across the entire app
 * with identical geometry in both Light and Dark/AMOLED modes:
 * - Track: 50×28dp rounded pill with a crisp 1.5dp outline border.
 * - OFF: transparent/unfilled track, neutral border (#BDBDBD in Light Mode), left-aligned knob.
 * - ON: dynamic active-accent border/fill, knob smoothly slides right with a soft drop shadow.
 */
@Composable
fun VistaToggleSwitch(
  checked: Boolean,
  onCheckedChange: ((Boolean) -> Unit)?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val colors = NovaTheme.colors
  val accent = colors.accentBlue
  val accentIsVeryLight = accent.luminance() > 0.72f

  val trackWidth = 50.dp
  val trackHeight = 28.dp
  val thumbSize = 22.dp
  val horizontalInset = 3.dp
  val maxThumbOffset = trackWidth - thumbSize - horizontalInset * 2

  val density = LocalDensity.current
  val horizontalInsetPx = with(density) { horizontalInset.toPx() }
  val maxThumbOffsetPx = with(density) { maxThumbOffset.toPx() }

  // GPU RenderThread translation instead of Dp offset — zero layout passes per frame at 120Hz.
  val thumbProgress by
    animateFloatAsState(
      targetValue = if (checked) 1f else 0f,
      animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
      label = "vista_toggle_thumb_progress",
    )

  val targetTrackColor =
    if (checked) {
      accent
    } else {
      if (colors.isDark) Color.Transparent else Color(0xFFD9D9D9)
    }

  val targetBorderColor =
    if (checked) {
      accent
    } else {
      if (colors.isDark) Color.White.copy(alpha = 0.30f) else Color(0xFFBDBDBD)
    }

  val targetThumbColor =
    if (!colors.isDark) {
      Color.White
    } else if (checked && accentIsVeryLight) {
      Color.White
    } else {
      Color(0xFFF4F4F5)
    }

  val trackColor by
    animateColorAsState(
      targetValue = targetTrackColor,
      animationSpec = tween(durationMillis = 180),
      label = "vista_toggle_track_color",
    )
  val borderColor by
    animateColorAsState(
      targetValue = targetBorderColor,
      animationSpec = tween(durationMillis = 180),
      label = "vista_toggle_border_color",
    )
  val thumbColor by
    animateColorAsState(
      targetValue = targetThumbColor,
      animationSpec = tween(durationMillis = 180),
      label = "vista_toggle_thumb_color",
    )

  val interactionSource = remember { MutableInteractionSource() }
  val interactiveModifier =
    if (onCheckedChange != null) {
      Modifier.toggleable(
        value = checked,
        enabled = enabled,
        role = Role.Switch,
        interactionSource = interactionSource,
        indication = null,
        onValueChange = onCheckedChange,
      )
    } else {
      Modifier
    }

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .then(interactiveModifier)
        .alpha(if (enabled) 1f else 0.45f),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.width(trackWidth)
          .height(trackHeight)
          .clip(CircleShape)
          .background(trackColor)
          .border(width = 1.5.dp, color = borderColor, shape = CircleShape),
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(
        modifier =
          Modifier.graphicsLayer {
              translationX = horizontalInsetPx + maxThumbOffsetPx * thumbProgress
            }
            .size(thumbSize)
            .shadow(
              elevation = 4.dp,
              shape = CircleShape,
              ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.24f),
              spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.60f else 0.26f),
            )
            .clip(CircleShape)
            .background(thumbColor),
      )
    }
  }
}
