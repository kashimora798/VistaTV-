package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.model.AccentColorOption

@Immutable
data class NovaExtendedColors(
  val canvas: Color,
  val surfaceCard: Color,
  val surfaceElevated: Color,
  val surfaceGlass: Color,
  val hairline: Color,
  val buttonBorder: Color,
  val pillActiveBg: Color,
  val pillActiveFg: Color,
  val pillInactiveBg: Color,
  val pillInactiveFg: Color,
  val accentBlue: Color,
  val gradientAccent: Color,
  val liveAmber: Color,
  val favoriteCoral: Color,
  val onlineGreen: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val isDark: Boolean = true,
  val useGradientBackground: Boolean = true,
)

val DarkNovaExtendedColors =
  NovaExtendedColors(
    canvas = Color(0xFF0A0A0C),
    surfaceCard = Color(0xFF111114),
    surfaceElevated = Color(0xFF18181B),
    surfaceGlass = Color(0xEE111114),
    hairline = Color(0xFF232328),
    buttonBorder = Color(0xFF2E2E34),
    pillActiveBg = Color(0xFFF4F4F6),
    pillActiveFg = Color(0xFF0A0A0C),
    pillInactiveBg = Color(0xFF18181B),
    pillInactiveFg = Color(0xFFD4D4D8),
    accentBlue = Color(0xFF3B8EF3),
    gradientAccent = Color(0xFF3B8EF3),
    liveAmber = Color(0xFF3B8EF3),
    favoriteCoral = Color(0xFFE55B66),
    onlineGreen = Color(0xFF2DC286),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFFA1A1AA),
    textTertiary = Color(0xFF71717A),
    isDark = true,
    useGradientBackground = true,
  )

val AmoledNovaExtendedColors =
  DarkNovaExtendedColors.copy(
    canvas = Color(0xFF000000),
    surfaceCard = Color(0xFF0E0E11),
    surfaceElevated = Color(0xFF18181B),
    surfaceGlass = Color(0xF20A0A0C),
    hairline = Color(0xFF222226),
    buttonBorder = Color(0xFF2C2C32),
    pillInactiveBg = Color(0xFF141417),
    useGradientBackground = false,
  )

val LightNovaExtendedColors =
  NovaExtendedColors(
    canvas = Color(0xFFFFFFFF),
    surfaceCard = Color(0xFFF4F4F6),
    surfaceElevated = Color(0xFFE9E9EE),
    surfaceGlass = Color(0xF2F4F4F6),
    hairline = Color(0xFFE2E2E7),
    buttonBorder = Color(0xFFD1D1D8),
    pillActiveBg = Color(0xFF111114),
    pillActiveFg = Color(0xFFFFFFFF),
    pillInactiveBg = Color(0xFFF4F4F6),
    pillInactiveFg = Color(0xFF1C1C20),
    accentBlue = Color(0xFF1A6DD1),
    gradientAccent = Color(0xFF1A6DD1),
    liveAmber = Color(0xFF1A6DD1),
    favoriteCoral = Color(0xFFC62838),
    onlineGreen = Color(0xFF138659),
    textPrimary = Color(0xFF111114),
    textSecondary = Color(0xFF52525B),
    textTertiary = Color(0xFF71717A),
    isDark = false,
    useGradientBackground = true,
  )

/**
 * Computes crisp dark or white foreground color for any solid background or accent fill.
 */
fun contrastingOnColor(background: Color): Color =
  if (background.luminance() > 0.46f) Color(0xFF0A0A0C) else Color.White

/**
 * Generates an accessible accent color from a hue angle (0..360) for dark or light themes.
 */
fun accentColorFromHue(hue: Float, isDark: Boolean): Color {
  val normalized = ((hue % 360f) + 360f) % 360f
  val lightModeValue =
    when {
      normalized in 40f..195f -> 0.50f
      else -> 0.68f
    }
  return Color.hsv(
    hue = normalized,
    saturation = if (isDark) 0.68f else 0.82f,
    value = if (isDark) 0.94f else lightModeValue,
  )
}

fun parseAccentHexColor(rawHex: String?): Color? {
  val cleaned = rawHex?.trim()?.removePrefix("#")?.uppercase() ?: return null
  if (cleaned.length != 6 || cleaned.any { it !in '0'..'9' && it !in 'A'..'F' }) return null
  val rgb = cleaned.toLongOrNull(16) ?: return null
  return Color(0xFF000000L or rgb)
}

fun formatColorHex(color: Color): String {
  val r = (color.red * 255f).let { kotlin.math.round(it).toInt().coerceIn(0, 255) }
  val g = (color.green * 255f).let { kotlin.math.round(it).toInt().coerceIn(0, 255) }
  val b = (color.blue * 255f).let { kotlin.math.round(it).toInt().coerceIn(0, 255) }
  return String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b)
}

fun buildNovaExtendedColors(
  isDark: Boolean,
  accentColor: AccentColorOption,
  useGradient: Boolean,
  customAccentHue: Float? = null,
  customAccentHex: String? = null,
): NovaExtendedColors {
  val parsedCustomHex = parseAccentHexColor(customAccentHex)
  val accent =
    when {
      parsedCustomHex != null -> {
        if (!isDark && parsedCustomHex.luminance() > 0.72f) {
          val hsv = FloatArray(3)
          android.graphics.Color.colorToHSV(
            android.graphics.Color.rgb(
              (parsedCustomHex.red * 255f).toInt().coerceIn(0, 255),
              (parsedCustomHex.green * 255f).toInt().coerceIn(0, 255),
              (parsedCustomHex.blue * 255f).toInt().coerceIn(0, 255),
            ),
            hsv,
          )
          Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.15f), 0.42f)
        } else {
          parsedCustomHex
        }
      }
      customAccentHue != null -> accentColorFromHue(customAccentHue, isDark)
      else -> Color(if (isDark) accentColor.darkHex else accentColor.lightHex)
    }
  val gradientAccent =
    when {
      parsedCustomHex != null -> parsedCustomHex
      customAccentHue != null -> accentColorFromHue(customAccentHue, true)
      else -> Color(accentColor.gradientHex)
    }
  val base =
    when {
      isDark && !useGradient -> AmoledNovaExtendedColors
      isDark -> DarkNovaExtendedColors
      else -> LightNovaExtendedColors.copy(useGradientBackground = useGradient)
    }
  return base.copy(
    accentBlue = accent,
    gradientAccent = gradientAccent,
    liveAmber = accent,
  )
}

val LocalNovaColors = staticCompositionLocalOf { DarkNovaExtendedColors }
