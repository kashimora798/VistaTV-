package com.example.ui.player

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.SubtitleAlignmentOption
import com.example.data.model.SubtitleBackgroundMode
import com.example.data.model.SubtitleEdgeStyle
import com.example.data.model.SubtitleFontOption
import com.example.data.model.SubtitleStyleConfig
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaDisplayFamily
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thread-safe in-memory cache of all built-in and custom subtitle [Typeface] / [FontFamily]
 * instances so switching fonts never reloads font files or blinks the video surface.
 */
object SubtitleTypefaceCache {
  private val builtInTypefaces = ConcurrentHashMap<SubtitleFontOption, Typeface>()
  private val customTypefaces = ConcurrentHashMap<String, Typeface>()
  private val builtInFontFamilies = ConcurrentHashMap<SubtitleFontOption, FontFamily>()
  private val customFontFamilies = ConcurrentHashMap<String, FontFamily>()

  fun preloadAll(context: Context) {
    val appCtx = context.applicationContext
    SubtitleFontOption.entries
      .filter { it != SubtitleFontOption.CUSTOM }
      .forEach { option ->
        getTypeface(appCtx, option, null)
        getFontFamily(appCtx, option, null)
      }
  }

  fun getTypeface(
    context: Context?,
    option: SubtitleFontOption,
    customPath: String?,
  ): Typeface {
    if (option == SubtitleFontOption.CUSTOM) {
      val cleanPath = customPath?.trim()?.takeIf { it.isNotBlank() } ?: return Typeface.SANS_SERIF
      customTypefaces[cleanPath]?.let { return it }
      val loaded =
        runCatching {
          val file = File(cleanPath)
          if (file.exists() && file.canRead()) Typeface.createFromFile(file) else null
        }.getOrNull() ?: Typeface.SANS_SERIF
      if (loaded !== Typeface.SANS_SERIF) {
        customTypefaces[cleanPath] = loaded
      }
      return loaded
    }
    builtInTypefaces[option]?.let { return it }
    val resolved =
      when (option) {
        SubtitleFontOption.DEFAULT -> Typeface.SANS_SERIF
        SubtitleFontOption.SERIF -> Typeface.SERIF
        SubtitleFontOption.MONO -> Typeface.MONOSPACE
        SubtitleFontOption.CASUAL ->
          runCatching { Typeface.create("casual", Typeface.NORMAL) }.getOrDefault(Typeface.SANS_SERIF)
        SubtitleFontOption.CONDENSED ->
          runCatching { Typeface.create("sans-serif-condensed", Typeface.NORMAL) }
            .getOrDefault(Typeface.SANS_SERIF)
        SubtitleFontOption.JAKARTA ->
          context?.let { runCatching { ResourcesCompat.getFont(it, R.font.plus_jakarta_sans) }.getOrNull() }
            ?: Typeface.SANS_SERIF
        SubtitleFontOption.ROUNDED ->
          runCatching { Typeface.create("sans-serif-rounded", Typeface.NORMAL) }
            .getOrDefault(Typeface.SANS_SERIF)
        SubtitleFontOption.JETBRAINS ->
          context?.let { runCatching { ResourcesCompat.getFont(it, R.font.jetbrains_mono) }.getOrNull() }
            ?: Typeface.MONOSPACE
        SubtitleFontOption.CUSTOM -> Typeface.SANS_SERIF
      }
    builtInTypefaces[option] = resolved
    return resolved
  }

  fun getFontFamily(
    context: Context?,
    option: SubtitleFontOption,
    customPath: String?,
  ): FontFamily {
    if (option == SubtitleFontOption.CUSTOM) {
      val cleanPath = customPath?.trim()?.takeIf { it.isNotBlank() } ?: return FontFamily.SansSerif
      customFontFamilies[cleanPath]?.let { return it }
      val tf = getTypeface(context, option, cleanPath)
      val ff = if (tf !== Typeface.SANS_SERIF) FontFamily(tf) else FontFamily.SansSerif
      if (ff !== FontFamily.SansSerif) {
        customFontFamilies[cleanPath] = ff
      }
      return ff
    }
    builtInFontFamilies[option]?.let { return it }
    val resolved =
      when (option) {
        SubtitleFontOption.DEFAULT -> FontFamily.SansSerif
        SubtitleFontOption.SERIF -> FontFamily.Serif
        SubtitleFontOption.MONO -> FontFamily.Monospace
        SubtitleFontOption.CASUAL -> FontFamily(getTypeface(context, option, null))
        SubtitleFontOption.CONDENSED -> FontFamily(getTypeface(context, option, null))
        SubtitleFontOption.JAKARTA -> PlusJakartaDisplayFamily
        SubtitleFontOption.ROUNDED -> FontFamily(getTypeface(context, option, null))
        SubtitleFontOption.JETBRAINS -> JetBrainsMonoFamily
        SubtitleFontOption.CUSTOM -> FontFamily.SansSerif
      }
    builtInFontFamilies[option] = resolved
    return resolved
  }

  fun cacheCustomTypeface(path: String, typeface: Typeface) {
    customTypefaces[path] = typeface
    customFontFamilies[path] = FontFamily(typeface)
  }
}

/**
 * Resolves a cached Android [Typeface] for native ExoPlayer/Media3 [androidx.media3.ui.CaptionStyleCompat].
 */
fun resolveSubtitleTypeface(style: SubtitleStyleConfig, context: Context? = null): Typeface {
  val sanitized = style.sanitized()
  return SubtitleTypefaceCache.getTypeface(context, sanitized.fontOption, sanitized.customFontPath)
}

/**
 * Resolves a cached Compose [FontFamily] matching [SubtitleStyleConfig.fontOption] and imported custom fonts.
 */
@Composable
fun rememberSubtitleFontFamily(style: SubtitleStyleConfig): FontFamily {
  val context = LocalContext.current
  val option = style.fontOption
  val customPath = style.customFontPath
  return remember(option, customPath) {
    SubtitleTypefaceCache.getFontFamily(context.applicationContext, option, customPath)
  }
}

/**
 * Resolves a cached Compose [FontFamily] for a specific [SubtitleFontOption] card preview.
 */
@Composable
fun rememberSubtitleFontFamilyForOption(
  option: SubtitleFontOption,
  customFontPath: String? = null,
): FontFamily {
  val context = LocalContext.current
  return remember(option, customFontPath) {
    SubtitleTypefaceCache.getFontFamily(context.applicationContext, option, customFontPath)
  }
}

/**
 * Copies a user-selected `.ttf` / `.otf` document URI into internal app storage (`filesDir/fonts/`)
 * off the main thread and warms the typeface cache so switching is instantaneous.
 */
suspend fun importCustomSubtitleFont(
  context: Context,
  uri: Uri,
): Pair<String, String>? =
  withContext(Dispatchers.IO) {
    runCatching {
      val displayName =
        runCatching {
          context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
          ?.takeIf { it.isNotBlank() }
          ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
          ?: "custom_font.ttf"

      val ext =
        displayName.substringAfterLast('.', missingDelimiterValue = "ttf")
          .lowercase()
          .takeIf { it in setOf("ttf", "otf") }
          ?: "ttf"
      val fontsDir = File(context.applicationContext.filesDir, "fonts").apply { mkdirs() }
      val safeBase =
        displayName.substringBeforeLast('.')
          .replace(Regex("""[^a-zA-Z0-9_-]"""), "_")
          .take(36)
          .ifBlank { "custom_font" }
      val dest = File(fontsDir, "${safeBase}_${System.currentTimeMillis() % 100000}.$ext")
      context.contentResolver.openInputStream(uri)?.use { input ->
        dest.outputStream().use { output -> input.copyTo(output) }
      } ?: return@runCatching null
      if (!dest.exists() || dest.length() < 64L) {
        dest.delete()
        return@runCatching null
      }
      val validTypeface = runCatching { Typeface.createFromFile(dest) }.getOrNull()
      if (validTypeface == null) {
        dest.delete()
        return@runCatching null
      }
      SubtitleTypefaceCache.cacheCustomTypeface(dest.absolutePath, validTypeface)
      val cleanLabel =
        displayName.substringBeforeLast('.')
          .replace('_', ' ')
          .replace('-', ' ')
          .trim()
          .take(24)
          .ifBlank { "Custom Font" }
      dest.absolutePath to cleanLabel
    }.getOrNull()
  }

/**
 * Shared 1:1 subtitle renderer used by:
 * - the pinned Live Preview card inside the iOS floating subtitle overlay
 * - external / addon / local `.srt`/`.vtt` cues over ExoPlayer
 * - embedded text cues received from ExoPlayer `Player.Listener.onCues`
 *
 * Applies every single styling field identically without tearing down or blinking the video surface.
 */
@Composable
fun StyledSubtitleTextBlock(
  text: String,
  style: SubtitleStyleConfig,
  baseSp: Float = 14f,
  modifier: Modifier = Modifier,
) {
  val sanitized = style.sanitized()
  val fontFamily = rememberSubtitleFontFamily(sanitized)
  val density = LocalDensity.current

  val fontSizeSp = sanitized.resolvedPreviewSp(baseSp)
  val letterSpacingEm = sanitized.resolvedLetterSpacingEm()
  val letterSpacingSp = fontSizeSp * letterSpacingEm
  val lineHeightSp = fontSizeSp * ((sanitized.lineSpacingPercent / 100f) * 1.25f)

  val textAlpha = sanitized.textOpacityPercent / 100f
  val fgColor = Color(sanitized.textColorHex.toInt()).copy(alpha = textAlpha)

  val outlineAlpha = sanitized.outlineOpacityPercent / 100f
  val outlineColor = Color(sanitized.outlineColorHex.toInt()).copy(alpha = outlineAlpha * textAlpha)
  val outlineStrokePx =
    with(density) {
      ((sanitized.outlineThicknessPercent / 40f) * 1.15f).dp.toPx() * 2f
    }

  val shAlpha = (sanitized.shadowStrengthPercent / 100f).coerceIn(0f, 1f)
  val hasExplicitShadow = shAlpha > 0.01f
  val shOffsetXPx = with(density) { ((sanitized.shadowOffsetXPercent / 100f) * 4f).dp.toPx() }
  val shOffsetYPx = with(density) { ((sanitized.shadowOffsetYPercent / 100f) * 4f).dp.toPx() }
  val shBlurPx = with(density) { ((sanitized.shadowSoftnessPercent / 100f) * 10f).dp.toPx() }.coerceAtLeast(0.5f)
  val shColor = Color(sanitized.shadowColorHex.toInt())

  val bgAlpha = sanitized.bgOpacityPercent / 100f
  val bgColor =
    if (bgAlpha > 0.005f) Color(sanitized.bgColorHex.toInt()).copy(alpha = bgAlpha)
    else Color.Transparent
  val cornerDp = ((sanitized.bgCornerRadiusPercent / 100f) * 18f).dp
  val cornerShape = RoundedCornerShape(cornerDp)

  val textAlign =
    when (sanitized.alignment) {
      SubtitleAlignmentOption.LEFT -> TextAlign.Start
      SubtitleAlignmentOption.CENTER -> TextAlign.Center
      SubtitleAlignmentOption.RIGHT -> TextAlign.End
    }
  val columnAlignment =
    when (sanitized.alignment) {
      SubtitleAlignmentOption.LEFT -> Alignment.Start
      SubtitleAlignmentOption.CENTER -> Alignment.CenterHorizontally
      SubtitleAlignmentOption.RIGHT -> Alignment.End
    }
  val boxAlignment =
    when (sanitized.alignment) {
      SubtitleAlignmentOption.LEFT -> Alignment.CenterStart
      SubtitleAlignmentOption.CENTER -> Alignment.Center
      SubtitleAlignmentOption.RIGHT -> Alignment.CenterEnd
    }

  val dropShadow =
    when {
      sanitized.edgeStyle == SubtitleEdgeStyle.RAISED ->
        Shadow(
          color = Color.Black.copy(alpha = maxOf(0.65f, shAlpha)),
          offset = Offset(0f, with(density) { 2.5.dp.toPx() }),
          blurRadius = with(density) { 2.5.dp.toPx() },
        )
      sanitized.edgeStyle == SubtitleEdgeStyle.SHADOW ||
        sanitized.edgeStyle == SubtitleEdgeStyle.OUTLINE_SHADOW ||
        hasExplicitShadow -> {
        val alpha = if (hasExplicitShadow) shAlpha else 0.85f
        Shadow(
          color = shColor.copy(alpha = alpha * textAlpha),
          offset = if (hasExplicitShadow) Offset(shOffsetXPx, shOffsetYPx) else Offset(0f, with(density) { 2.dp.toPx() }),
          blurRadius = if (hasExplicitShadow) shBlurPx else with(density) { 6.dp.toPx() },
        )
      }
      else -> null
    }

  val baseTextStyle =
    TextStyle(
      fontFamily = fontFamily,
      fontSize = fontSizeSp.sp,
      fontWeight = FontWeight.Medium,
      letterSpacing = letterSpacingSp.sp,
      lineHeight = lineHeightSp.sp,
      textAlign = textAlign,
    )

  val showOutline =
    (sanitized.edgeStyle == SubtitleEdgeStyle.OUTLINE ||
      sanitized.edgeStyle == SubtitleEdgeStyle.OUTLINE_SHADOW) &&
      outlineStrokePx > 0.15f &&
      outlineAlpha > 0.01f

  @Composable
  fun RenderLine(lineText: String) {
    Box(contentAlignment = boxAlignment) {
      if (sanitized.edgeStyle == SubtitleEdgeStyle.RAISED) {
        Text(
          text = lineText,
          style = baseTextStyle.copy(color = Color.White.copy(alpha = 0.25f * textAlpha)),
          textAlign = textAlign,
          modifier = Modifier.padding(bottom = 1.dp),
        )
      }
      if (showOutline) {
        Text(
          text = lineText,
          style =
            baseTextStyle.copy(
              color = outlineColor,
              drawStyle = Stroke(width = outlineStrokePx, join = StrokeJoin.Round),
              shadow =
                if (sanitized.edgeStyle == SubtitleEdgeStyle.OUTLINE_SHADOW) dropShadow else null,
            ),
          textAlign = textAlign,
        )
      }
      Text(
        text = lineText,
        style =
          baseTextStyle.copy(
            color = fgColor,
            shadow = if (!showOutline || hasExplicitShadow) dropShadow else null,
          ),
        textAlign = textAlign,
      )
    }
  }

  val horizontalPad = if (bgAlpha > 0.005f) 8.dp else 0.dp
  val verticalPad = if (bgAlpha > 0.005f) 2.dp else 0.dp

  Box(
    modifier = modifier.fillMaxWidth(sanitized.wrapWidthPercent / 100f),
    contentAlignment = boxAlignment,
  ) {
    if (sanitized.backgroundMode == SubtitleBackgroundMode.EACH_LINE) {
      val lines = remember(text) { text.lines().filter { it.isNotBlank() }.ifEmpty { listOf(text) } }
      Column(
        horizontalAlignment = columnAlignment,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        lines.forEach { line ->
          Box(
            modifier =
              Modifier
                .background(color = bgColor, shape = cornerShape)
                .padding(horizontal = horizontalPad, vertical = verticalPad),
          ) {
            RenderLine(line)
          }
        }
      }
    } else {
      Box(
        modifier =
          Modifier
            .background(color = bgColor, shape = cornerShape)
            .padding(
              horizontal = if (bgAlpha > 0.005f) 10.dp else 0.dp,
              vertical = if (bgAlpha > 0.005f) 4.dp else 0.dp,
            ),
      ) {
        RenderLine(text)
      }
    }
  }
}
