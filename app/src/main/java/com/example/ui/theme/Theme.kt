package com.example.ui.theme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentColorOption
import com.example.data.model.ThemeMode

private val NovaShapes =
  Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
  )

object NovaTheme {
  val colors: NovaExtendedColors
    @Composable get() = LocalNovaColors.current
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovaTvTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  accentColor: AccentColorOption = AccentColorOption.BLUE,
  customAccentHue: Float? = null,
  customAccentHex: String? = null,
  useGradientBackground: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
  val extendedColors =
    remember(isDark, accentColor, customAccentHue, customAccentHex, useGradientBackground) {
      buildNovaExtendedColors(
        isDark = isDark,
        accentColor = accentColor,
        useGradient = useGradientBackground,
        customAccentHue = customAccentHue,
        customAccentHex = customAccentHex,
      )
    }
  val colorScheme =
    remember(extendedColors, isDark) {
      val onAccent = contrastingOnColor(extendedColors.accentBlue)
      if (isDark) {
        darkColorScheme(
          primary = extendedColors.accentBlue,
          onPrimary = onAccent,
          secondary = extendedColors.accentBlue,
          onSecondary = onAccent,
          tertiary = extendedColors.favoriteCoral,
          background = extendedColors.canvas,
          onBackground = extendedColors.textPrimary,
          surface = extendedColors.surfaceCard,
          onSurface = extendedColors.textPrimary,
          surfaceVariant = extendedColors.surfaceElevated,
          onSurfaceVariant = extendedColors.textSecondary,
          outline = extendedColors.hairline,
        )
      } else {
        lightColorScheme(
          primary = extendedColors.accentBlue,
          onPrimary = onAccent,
          secondary = extendedColors.accentBlue,
          onSecondary = onAccent,
          tertiary = extendedColors.favoriteCoral,
          background = extendedColors.canvas,
          onBackground = extendedColors.textPrimary,
          surface = extendedColors.surfaceCard,
          onSurface = extendedColors.textPrimary,
          surfaceVariant = extendedColors.surfaceElevated,
          onSurfaceVariant = extendedColors.textSecondary,
          outline = extendedColors.hairline,
        )
      }
    }

  CompositionLocalProvider(
    LocalNovaColors provides extendedColors,
    LocalOverscrollConfiguration provides null,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = NovaTypography,
      shapes = NovaShapes,
      content = content,
    )
  }
}
