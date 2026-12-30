package com.example.data.model

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light"),
}

enum class ViewLayoutMode {
  GRID,
  LIST,
}

enum class BarSurfaceStyle(val label: String) {
  SLIGHT_BLUR("Strong Blur"),
  TRANSPARENT_BLUR("Glass Blur"),
  GRADIENT("Gradient"),
  AMOLED("Pure AMOLED"),
}

enum class NavBarStyle(val label: String) {
  MODERN("Floating"),
  CLASSIC("Stacked"),
}

enum class HomeHeroStyle(val label: String) {
  FULL_BLEED("Full-Bleed Artwork"),
  CURVED_SHEET("Curved Sheet Hero"),
  INSET_CARD("Inset Card"),
  SPOTLIGHT_CAROUSEL("Spotlight Carousel"),
}

enum class CatalogRowStyle(val label: String) {
  POSTERS("Normal Posters"),
  RANKING("Ranking (Vertical)"),
  RANKING_HORIZONTAL("Ranking (Landscape)"),
  RANKING_2_VERTICAL("Front Rank (Vertical)"),
  RANKING_2_HORIZONTAL("Front Rank (Landscape)"),
  HORIZONTAL("Landscape Cards"),
  SPOTLIGHT("Spotlight"),
}

enum class CatalogSizeOption(
  val label: String,
  val posterWidthDp: Int,
  val landscapeWidthDp: Int,
  val rankingPosterWidthDp: Int,
  val sliderFraction: Float,
) {
  SMALL("Small", 72, 136, 80, 0f),
  MID("Compact", 112, 208, 120, 0.33f),
  COMFORTABLE("Comfortable", 134, 246, 144, 0.67f),
  LARGE("Large", 154, 276, 162, 1f);

  companion object {
    const val MIN_POSTER_WIDTH_DP = 72f
    const val MAX_POSTER_WIDTH_DP = 154f
    const val MIN_LANDSCAPE_WIDTH_DP = 136f
    const val MAX_LANDSCAPE_WIDTH_DP = 276f
    const val MIN_RANKING_WIDTH_DP = 80f
    const val MAX_RANKING_WIDTH_DP = 162f

    private fun interpolate(fraction: Float, selector: (CatalogSizeOption) -> Int): Float {
      val clamped = fraction.coerceIn(0f, 1f)
      val stops = entries
      if (clamped <= stops.first().sliderFraction) return selector(stops.first()).toFloat()
      if (clamped >= stops.last().sliderFraction) return selector(stops.last()).toFloat()
      for (i in 0 until stops.lastIndex) {
        val a = stops[i]
        val b = stops[i + 1]
        if (clamped in a.sliderFraction..b.sliderFraction) {
          val span = (b.sliderFraction - a.sliderFraction).coerceAtLeast(0.0001f)
          val t = ((clamped - a.sliderFraction) / span).coerceIn(0f, 1f)
          return selector(a) + (selector(b) - selector(a)) * t
        }
      }
      return selector(MID).toFloat()
    }

    fun posterWidthForFraction(fraction: Float): Float =
      interpolate(fraction) { it.posterWidthDp }.coerceIn(MIN_POSTER_WIDTH_DP, MAX_POSTER_WIDTH_DP)

    fun landscapeWidthForFraction(fraction: Float): Float =
      interpolate(fraction) { it.landscapeWidthDp }.coerceIn(MIN_LANDSCAPE_WIDTH_DP, MAX_LANDSCAPE_WIDTH_DP)

    fun rankingWidthForFraction(fraction: Float): Float =
      interpolate(fraction) { it.rankingPosterWidthDp }.coerceIn(MIN_RANKING_WIDTH_DP, MAX_RANKING_WIDTH_DP)

    fun nearestPreset(fraction: Float): CatalogSizeOption {
      val clamped = fraction.coerceIn(0f, 1f)
      return entries.minByOrNull { kotlin.math.abs(it.sliderFraction - clamped) } ?: MID
    }
  }
}

enum class EntityHomeLayoutOption(val label: String) {
  BANNER("Banner"),
  CIRCLE("Circle"),
}

enum class HomeCatalogLayoutOption(val label: String) {
  POSTER_ROW("Poster Row"),
  HORIZONTAL_ROW("Landscape Row"),
}

enum class EpisodeCardStyleOption(val label: String) {
  CARDS("Banner Cards"),
  COMPACT("Compact List"),
}

enum class ChannelSourceType {
  M3U,
  STREMIO,
}

enum class AccentColorOption(
  val label: String,
  val darkHex: Long,
  val lightHex: Long,
  val gradientHex: Long,
) {
  BLUE("Ocean Blue", 0xFF3B8EF3, 0xFF1A6DD1, 0xFF0E7AE6),
  AMBER("Amber Gold", 0xFFE69F2E, 0xFFC27400, 0xFFE58A00),
  CRIMSON("Crimson Red", 0xFFE34955, 0xFFC62838, 0xFFD61919),
  EMERALD("Emerald", 0xFF2DC286, 0xFF138659, 0xFF0BA86B),
  VIOLET("Royal Violet", 0xFF9C69F2, 0xFF6B35C9, 0xFF7B3FE4),
  TEAL("Deep Cyan", 0xFF2CB5CE, 0xFF0E7490, 0xFF0B8DA8),
}

enum class VideoAspectMode(val label: String) {
  FIT("Fit"),
  STRETCH("Stretch"),
  WIDE("Wide"),
  ZOOM("Zoom");

  fun next(): VideoAspectMode {
    val entries = entries
    return entries[(ordinal + 1) % entries.size]
  }
}

data class AudioTrackOption(
  val id: String,
  val label: String,
  val language: String?,
  val groupIndex: Int,
  val trackIndex: Int,
  val isSelected: Boolean,
  val isSupported: Boolean = true,
  val codecLabel: String? = null,
)

data class VideoTrackOption(
  val id: String,
  val label: String,
  val height: Int,
  val bitrate: Int,
  val groupIndex: Int,
  val trackIndex: Int,
  val isSelected: Boolean,
  val isSupported: Boolean = true,
)

data class Channel(
  val id: String,
  val number: Int,
  val name: String,
  val streamUrl: String,
  val logoUrl: String?,
  val groupTitle: String,
  val tvgId: String,
  val language: String,
  val playlistId: Long,
  val isFavorite: Boolean = false,
  val lastWatchedAt: Long = 0L,
  val currentProgramTitle: String = "Live Broadcast",
  val currentProgramDescription: String = "Streaming live channel feed.",
  val programStartMs: Long = 0L,
  val programEndMs: Long = 0L,
  val sourceType: ChannelSourceType = ChannelSourceType.M3U,
  val addonBaseUrl: String? = null,
  val addonMediaType: String? = null,
  val addonMetaId: String? = null,
  val providerTag: String? = null,
  val isHidden: Boolean = false,
  val description: String? = null,
  val rawName: String = name,
  val originalName: String = rawName,
  val originalGroup: String = groupTitle,
  val subCategory: String? = null,
)

fun Channel.effectiveCategory(smartAutoCategorization: Boolean): String =
  if (smartAutoCategorization) {
    subCategory?.takeIf { it.isNotBlank() } ?: originalGroup
  } else {
    originalGroup
  }

data class PlaylistSource(
  val id: Long = 0L,
  val name: String,
  val manifestUrl: String,
  val channelCount: Int,
  val lastSyncedAt: Long,
  val isActive: Boolean = true,
  val isBuiltIn: Boolean = false,
  val sourceType: ChannelSourceType = ChannelSourceType.M3U,
  val addonVersion: String? = null,
)

data class EpgProgram(
  val id: String,
  val channelId: String,
  val channelNumber: Int,
  val title: String,
  val description: String,
  val category: String,
  val startTimeMs: Long,
  val endTimeMs: Long,
) {
  fun progressFraction(nowMs: Long): Float {
    val total = (endTimeMs - startTimeMs).coerceAtLeast(1L)
    return ((nowMs - startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
  }

  fun isAiring(nowMs: Long): Boolean = nowMs in startTimeMs..endTimeMs
}

enum class ProgressBarStyle(val label: String) {
  HAIRLINE("Hairline"),
  BOLD("Bold"),
  THUMB("Thumb"),
  WAVEFORM("Waveform"),
  RIBBONS("Ribbons"),
}

enum class ProgressBarColorMode(val label: String) {
  YOUR_LIGHT("Your light"),
  ACCENT("Accent"),
  WHITE("White"),
  FROM_COVER("From the cover"),
}

enum class ProgressBarKnobStyle(val label: String) {
  WITH_STYLE("With the style"),
  NONE("None"),
  DOT("Dot"),
  LINE("Line"),
  RING("Ring"),
}

enum class ProgressBarRightTimeMode(val label: String) {
  TIME_LEFT("Time left"),
  TOTAL_LENGTH("Total length"),
}

fun progressBarThicknessLabel(percent: Int): String {
  val clamped = percent.coerceIn(50, 200)
  val word =
    when {
      clamped < 80 -> "Slim"
      clamped < 105 -> "Normal"
      clamped < 130 -> "Medium"
      clamped < 170 -> "Thicker"
      else -> "Bold"
    }
  return "$word · $clamped%"
}

enum class SubtitleFontSize(val label: String, val fractionalSize: Float, val previewSp: Float) {
  SMALL("Small", 0.042f, 13f),
  NORMAL("Normal", 0.056f, 16f),
  LARGE("Large", 0.072f, 20f),
}

enum class SubtitleFontOption(val label: String) {
  DEFAULT("Default"),
  SERIF("Serif"),
  MONO("Mono"),
  CASUAL("Casual"),
  CONDENSED("Condensed"),
  JAKARTA("Jakarta"),
  ROUNDED("Rounded"),
  JETBRAINS("JetBrains"),
  CUSTOM("Custom"),
}

enum class SubtitleAlignmentOption(val label: String) {
  LEFT("Left"),
  CENTER("Centre"),
  RIGHT("Right"),
}

enum class SubtitleEdgeStyle(val label: String) {
  NONE("None"),
  OUTLINE("Outline"),
  SHADOW("Shadow"),
  RAISED("Raised"),
  OUTLINE_SHADOW("Outline + shadow"),
}

enum class SubtitleBackgroundMode(val label: String) {
  EACH_LINE("Each line"),
  ONE_BOX("One box"),
}

enum class SubtitlePositionAnchor(val label: String) {
  BOTTOM("Bottom"),
  MIDDLE("Middle"),
  TOP("Top"),
}

val SUBTITLE_TEXT_COLOR_SWATCHES: List<Pair<String, Long>> =
  listOf(
    "White" to 0xFFFFFFFFL,
    "Yellow" to 0xFFFFE66DL,
    "Cyan" to 0xFF7CE8FFL,
    "Mint" to 0xFF8CE99AL,
    "Pink" to 0xFFFFA8C5L,
    "Amber" to 0xFFFFB347L,
    "Light Grey" to 0xFFD1D1D6L,
    "Coral" to 0xFFFF6B6BL,
  )

val SUBTITLE_DARK_COLOR_SWATCHES: List<Pair<String, Long>> =
  listOf(
    "Black" to 0xFF000000L,
    "Charcoal" to 0xFF48484AL,
    "Navy" to 0xFF1B2E4BL,
    "Plum" to 0xFF4A1F40L,
    "Forest" to 0xFF13402AL,
    "White" to 0xFFFFFFFFL,
  )

data class SubtitleStyleConfig(
  val fontSize: SubtitleFontSize = SubtitleFontSize.NORMAL,
  val textColorHex: Long = 0xFFFFFFFFL,
  val bgOpacityPercent: Int = 0,
  val bottomOffsetPercent: Int = 2,
  val preferredLanguage: String? = null,
  val secondaryPreferredLanguage: String? = null,
  val syncOffsetMs: Long = 0L,
  val schemaVersion: Int = 3,
  val fontOption: SubtitleFontOption = SubtitleFontOption.DEFAULT,
  val customFontPath: String? = null,
  val customFontName: String? = null,
  val sizePercent: Int = 100,
  val textOpacityPercent: Int = 100,
  val letterSpacingTenths: Int = 0,
  val letterSpacingEmHundredths: Int = 0,
  val lineSpacingPercent: Int = 100,
  val alignment: SubtitleAlignmentOption = SubtitleAlignmentOption.CENTER,
  val wrapWidthPercent: Int = 90,
  val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
  val outlineWidthTenths: Int = 14,
  val outlineThicknessPercent: Int = 40,
  val outlineOpacityPercent: Int = 100,
  val outlineColorHex: Long = 0xFF000000L,
  val shadowStrengthPercent: Int = 0,
  val shadowOffsetXPercent: Int = 40,
  val shadowOffsetYPercent: Int = 40,
  val shadowSoftnessPercent: Int = 30,
  val shadowColorHex: Long = 0xFF000000L,
  val backgroundMode: SubtitleBackgroundMode = SubtitleBackgroundMode.EACH_LINE,
  val bgCornerRadiusDp: Int = 8,
  val bgCornerRadiusPercent: Int = 25,
  val bgColorHex: Long = 0xFF000000L,
  val positionAnchor: SubtitlePositionAnchor = SubtitlePositionAnchor.BOTTOM,
) {
  @Suppress("USELESS_ELVIS")
  fun sanitized(): SubtitleStyleConfig {
    val safeFontSize = (fontSize as SubtitleFontSize?) ?: SubtitleFontSize.NORMAL
    val safeFontOption = (fontOption as SubtitleFontOption?) ?: SubtitleFontOption.DEFAULT
    val safeAlignment = (alignment as SubtitleAlignmentOption?) ?: SubtitleAlignmentOption.CENTER
    val safeEdgeStyle = (edgeStyle as SubtitleEdgeStyle?) ?: SubtitleEdgeStyle.OUTLINE
    val safeBgMode = (backgroundMode as SubtitleBackgroundMode?) ?: SubtitleBackgroundMode.EACH_LINE
    val safeAnchor = (positionAnchor as SubtitlePositionAnchor?) ?: SubtitlePositionAnchor.BOTTOM
    val isLegacyV1 = schemaVersion < 2
    val isLegacyV2 = schemaVersion < 3
    val resolvedSizePct =
      if (isLegacyV1 && sizePercent <= 0) {
        when (safeFontSize) {
          SubtitleFontSize.SMALL -> 82
          SubtitleFontSize.NORMAL -> 100
          SubtitleFontSize.LARGE -> 126
        }
      } else {
        sizePercent.coerceIn(50, 200)
      }
    val resolvedTextOpacity =
      if (isLegacyV1 && textOpacityPercent <= 0) 100 else textOpacityPercent.coerceIn(0, 100)
    val resolvedLineSpacing =
      if (isLegacyV1 && lineSpacingPercent <= 0) 100 else lineSpacingPercent.coerceIn(80, 150)
    val resolvedWrapWidth =
      if (isLegacyV1 && wrapWidthPercent <= 0) 90 else wrapWidthPercent.coerceIn(50, 100)
    val resolvedOutlineTenths =
      if (isLegacyV1 && outlineWidthTenths <= 0) 14 else outlineWidthTenths.coerceIn(0, 40)
    val resolvedOutlinePct =
      if (isLegacyV2 && outlineThicknessPercent <= 0) {
        ((resolvedOutlineTenths / 40f) * 100f).toInt().coerceIn(0, 100)
      } else {
        outlineThicknessPercent.coerceIn(0, 100)
      }
    val resolvedOutlineOpacity =
      if (isLegacyV2 && outlineOpacityPercent <= 0) 100 else outlineOpacityPercent.coerceIn(0, 100)
    val resolvedOutlineColor = if (outlineColorHex == 0L) 0xFF000000L else outlineColorHex
    val resolvedShadow =
      if (isLegacyV1 && shadowStrengthPercent <= 0) 0 else shadowStrengthPercent.coerceIn(0, 100)
    val resolvedShadowX = if (isLegacyV2 && shadowOffsetXPercent == 0) 40 else shadowOffsetXPercent.coerceIn(-100, 100)
    val resolvedShadowY = if (isLegacyV2 && shadowOffsetYPercent == 0) 40 else shadowOffsetYPercent.coerceIn(-100, 100)
    val resolvedShadowSoft = if (isLegacyV2 && shadowSoftnessPercent <= 0) 30 else shadowSoftnessPercent.coerceIn(0, 100)
    val resolvedShadowColor = if (shadowColorHex == 0L) 0xFF000000L else shadowColorHex
    val resolvedCornerDp =
      if (isLegacyV1 && bgCornerRadiusDp <= 0) 8 else bgCornerRadiusDp.coerceIn(0, 24)
    val resolvedCornerPct =
      if (isLegacyV2 && bgCornerRadiusPercent <= 0) {
        ((resolvedCornerDp / 24f) * 100f).toInt().coerceIn(0, 100)
      } else {
        bgCornerRadiusPercent.coerceIn(0, 100)
      }
    val resolvedBgColor = if (bgColorHex == 0L) 0xFF000000L else bgColorHex
    val resolvedHex = if (textColorHex == 0L) 0xFFFFFFFFL else textColorHex
    val resolvedBgOpacity = bgOpacityPercent.coerceIn(0, 100)
    val resolvedLetterEm =
      if (isLegacyV2 && letterSpacingEmHundredths == 0 && letterSpacingTenths != 0) {
        (letterSpacingTenths * 1).coerceIn(-5, 20)
      } else {
        letterSpacingEmHundredths.coerceIn(-5, 20)
      }
    val cleanCustomPath = customFontPath?.trim()?.takeIf { it.isNotBlank() }
    val effectiveFontOption =
      if (safeFontOption == SubtitleFontOption.CUSTOM && cleanCustomPath == null) {
        SubtitleFontOption.DEFAULT
      } else {
        safeFontOption
      }
    return copy(
      fontSize = safeFontSize,
      textColorHex = resolvedHex,
      bgOpacityPercent = resolvedBgOpacity,
      bottomOffsetPercent = bottomOffsetPercent.coerceIn(0, 45),
      preferredLanguage = preferredLanguage?.trim()?.takeIf { it.isNotBlank() },
      secondaryPreferredLanguage = secondaryPreferredLanguage?.trim()?.takeIf { it.isNotBlank() },
      syncOffsetMs = syncOffsetMs.coerceIn(-30_000L, 30_000L),
      schemaVersion = 3,
      fontOption = effectiveFontOption,
      customFontPath = cleanCustomPath,
      customFontName = customFontName?.trim()?.takeIf { it.isNotBlank() },
      sizePercent = resolvedSizePct,
      textOpacityPercent = resolvedTextOpacity,
      letterSpacingTenths = letterSpacingTenths.coerceIn(-10, 30),
      letterSpacingEmHundredths = resolvedLetterEm,
      lineSpacingPercent = resolvedLineSpacing,
      alignment = safeAlignment,
      wrapWidthPercent = resolvedWrapWidth,
      edgeStyle = safeEdgeStyle,
      outlineWidthTenths = resolvedOutlineTenths,
      outlineThicknessPercent = resolvedOutlinePct,
      outlineOpacityPercent = resolvedOutlineOpacity,
      outlineColorHex = resolvedOutlineColor,
      shadowStrengthPercent = resolvedShadow,
      shadowOffsetXPercent = resolvedShadowX,
      shadowOffsetYPercent = resolvedShadowY,
      shadowSoftnessPercent = resolvedShadowSoft,
      shadowColorHex = resolvedShadowColor,
      backgroundMode = safeBgMode,
      bgCornerRadiusDp = resolvedCornerDp,
      bgCornerRadiusPercent = resolvedCornerPct,
      bgColorHex = resolvedBgColor,
      positionAnchor = safeAnchor,
    )
  }

  fun resolvedFractionalTextSize(): Float {
    val pct = sanitized().sizePercent / 100f
    return (0.052f * pct).coerceIn(0.026f, 0.112f)
  }

  fun resolvedPreviewSp(baseSp: Float = 13.5f): Float {
    val pct = sanitized().sizePercent / 100f
    return (baseSp * pct).coerceIn(8f, 34f)
  }

  fun resolvedLetterSpacingEm(): Float = sanitized().letterSpacingEmHundredths / 100f
}

fun formatSubtitleOffset(offsetMs: Long): String {
  if (offsetMs == 0L) return "0.0 s"
  val seconds = offsetMs / 1000.0
  val sign = if (offsetMs > 0L) "+" else ""
  return String.format(java.util.Locale.US, "%s%.1f s", sign, seconds)
}

data class SubtitleTrackOption(
  val id: String,
  val label: String,
  val language: String? = null,
  val groupIndex: Int = -1,
  val trackIndex: Int = -1,
  val isSelected: Boolean = false,
  val isSupported: Boolean = true,
  val isExternal: Boolean = false,
  val externalUrl: String? = null,
  val sourceLabel: String? = null,
  val mimeType: String? = null,
)

data class AddonSubtitleOption(
  val id: String,
  val url: String,
  val langCode: String,
  val langLabel: String,
  val addonName: String,
  val isVtt: Boolean = false,
  val releaseName: String? = null,
  val downloadsLabel: String? = null,
  val tag: String? = null,
)

val PLAYBACK_SPEED_OPTIONS: List<Float> = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

fun formatPlaybackSpeed(speed: Float): String =
  when {
    kotlin.math.abs(speed - 0.5f) < 0.01f -> "0.5x"
    kotlin.math.abs(speed - 0.75f) < 0.01f -> "0.75x"
    kotlin.math.abs(speed - 1f) < 0.01f -> "1x"
    kotlin.math.abs(speed - 1.25f) < 0.01f -> "1.25x"
    kotlin.math.abs(speed - 1.5f) < 0.01f -> "1.5x"
    kotlin.math.abs(speed - 2f) < 0.01f -> "2x"
    else -> String.format(java.util.Locale.US, "%.2gx", speed)
  }


