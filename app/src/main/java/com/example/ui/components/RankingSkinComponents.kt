package com.example.ui.components

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.model.RankingSkin
import com.example.data.model.RankingSkinAnimation
import com.example.data.model.RankingSkinCodec
import com.example.data.model.RankingSkinFillType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Provides the active visual-only custom Ranking skin (or null for default theme-adaptive Ranking)
 * to both Ranking (Vertical) and Ranking (Horizontal) rows across the app without altering layout.
 */
val LocalActiveRankingSkin = compositionLocalOf<RankingSkin?> { null }

/**
 * Returns a normalized animation progress value in [0f, 1f] when the skin animates,
 * or 0f immediately with zero infinite transition overhead when static.
 */
@Composable
fun rememberRankingSkinAnimProgress(skin: RankingSkin?): Float {
  val anim = skin?.animation ?: RankingSkinAnimation.NONE
  if (anim == RankingSkinAnimation.NONE) return 0f
  val durationMs =
    ((skin?.animationSpeed ?: 4f)
      .coerceIn(RankingSkinCodec.MIN_ANIMATION_SPEED_SEC, RankingSkinCodec.MAX_ANIMATION_SPEED_SEC) * 1000f)
      .roundToInt()
  val infinite = rememberInfiniteTransition(label = "rankingSkinAnim")
  val repeatMode =
    if (anim == RankingSkinAnimation.PULSE_GLOW) RepeatMode.Reverse else RepeatMode.Restart
  val progress by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = durationMs, easing = LinearEasing),
          repeatMode = repeatMode,
        ),
      label = "rankingSkinProgress",
    )
  return progress
}

private val dstInMode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)

/**
 * Draws a ranking numeral path using the active visual-only skin (or default theme-adaptive gradient
 * when `skin == null`). Caller keeps complete control over `drawPath`, bounds, and layout geometry.
 */
fun DrawScope.drawStyledRankingNumeral(
  drawPath: Path,
  numeralTopPx: Float,
  numeralBottomPx: Float,
  boldStrokePx: Float,
  accentColor: Color,
  canvasColor: Color,
  isDark: Boolean,
  skin: RankingSkin?,
  animProgress: Float,
  layerPaint: Paint,
  fillPaint: Paint,
) {
  if (skin == null) {
    val top =
      if (isDark) {
        Color(
          red = (accentColor.red * 0.82f + 0.18f).coerceIn(0f, 1f),
          green = (accentColor.green * 0.82f + 0.18f).coerceIn(0f, 1f),
          blue = (accentColor.blue * 0.82f + 0.18f).coerceIn(0f, 1f),
          alpha = 1f,
        )
      } else {
        accentColor.copy(alpha = 1f)
      }
    val mid =
      if (isDark) {
        Color(
          red = (accentColor.red * 0.76f + 0.08f).coerceIn(0f, 1f),
          green = (accentColor.green * 0.76f + 0.08f).coerceIn(0f, 1f),
          blue = (accentColor.blue * 0.76f + 0.08f).coerceIn(0f, 1f),
          alpha = 1f,
        )
      } else {
        accentColor.copy(alpha = 0.92f)
      }
    val bottom =
      Color(
        red = (accentColor.red * 0.22f + canvasColor.red * 0.78f).coerceIn(0f, 1f),
        green = (accentColor.green * 0.22f + canvasColor.green * 0.78f).coerceIn(0f, 1f),
        blue = (accentColor.blue * 0.22f + canvasColor.blue * 0.78f).coerceIn(0f, 1f),
        alpha = 1f,
      )
    fillPaint.reset()
    fillPaint.isAntiAlias = true
    fillPaint.style = Paint.Style.FILL_AND_STROKE
    fillPaint.strokeJoin = Paint.Join.ROUND
    fillPaint.strokeCap = Paint.Cap.ROUND
    fillPaint.strokeWidth = boldStrokePx
    fillPaint.shader =
      LinearGradient(
        0f,
        numeralTopPx,
        0f,
        numeralBottomPx,
        intArrayOf(top.toArgb(), mid.toArgb(), bottom.toArgb()),
        floatArrayOf(0f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
      )
    drawIntoCanvas { canvas ->
      val native = canvas.nativeCanvas
      val saveCount = native.saveLayer(0f, 0f, size.width, size.height, layerPaint)
      native.drawPath(drawPath, fillPaint)
      native.restoreToCount(saveCount)
    }
    return
  }

  val pathBounds = RectF()
  drawPath.computeBounds(pathBounds, true)
  val bLeft = pathBounds.left
  val bTop = pathBounds.top.coerceAtMost(numeralTopPx)
  val bRight = pathBounds.right.coerceAtLeast(bLeft + 1f)
  val bBottom = numeralBottomPx.coerceAtLeast(bTop + 1f)
  val bWidth = (bRight - bLeft).coerceAtLeast(1f)
  val bHeight = (bBottom - bTop).coerceAtLeast(1f)
  val cx = (bLeft + bRight) * 0.5f
  val cy = (bTop + bBottom) * 0.5f

  val resolvedColors =
    skin.colors
      .map { RankingSkinCodec.resolveColor(it, accentColor, accentColor) }
      .ifEmpty { listOf(accentColor) }
  val firstColor = resolvedColors.first()

  // CSS gradient angle convention: 0° = bottom→top, 90° = left→right, 180° = top→bottom
  val rad = (skin.gradientAngle - 90f) * (PI / 180.0)
  val dx = cos(rad).toFloat()
  val dy = sin(rad).toFloat()
  val halfSpan = 0.5f * (kotlin.math.abs(dx) * bWidth + kotlin.math.abs(dy) * bHeight)
  val gStartX = cx - dx * halfSpan
  val gStartY = cy - dy * halfSpan
  val gEndX = cx + dx * halfSpan
  val gEndY = cy + dy * halfSpan

  val pulseFactor =
    if (skin.animation == RankingSkinAnimation.PULSE_GLOW) {
      0.55f + (0.65f * animProgress)
    } else {
      1f
    }

  val baseLayerPaint = Paint().apply { alpha = if (isDark) 232 else 238 }

  drawIntoCanvas { canvas ->
    val native = canvas.nativeCanvas
    val outerSave = native.saveLayer(0f, 0f, size.width, size.height, baseLayerPaint)

    // 1. Optional outer glow layer
    if (skin.glowBlur > 0f) {
      val glowColor = RankingSkinCodec.resolveColor(skin.glowColor ?: skin.colors.firstOrNull(), accentColor, firstColor)
      val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = if (skin.fillType == RankingSkinFillType.OUTLINE) Paint.Style.STROKE else Paint.Style.FILL_AND_STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth =
          if (skin.fillType == RankingSkinFillType.OUTLINE) {
            skin.strokeWidth.coerceIn(0.6f, 3f).dp.toPx() * 1.4f
          } else {
            boldStrokePx
          }
        color = glowColor.copy(alpha = (0.62f * pulseFactor).coerceIn(0.18f, 0.92f)).toArgb()
        setShadowLayer(
          (skin.glowBlur * pulseFactor).coerceAtLeast(1f).dp.toPx(),
          0f,
          0f,
          glowColor.copy(alpha = (0.78f * pulseFactor).coerceIn(0.25f, 1f)).toArgb(),
        )
      }
      native.drawPath(drawPath, glowPaint)
    }

    // 2. Numeral body fill according to fillType
    when (skin.fillType) {
      RankingSkinFillType.OUTLINE -> {
        val subtleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = firstColor.copy(alpha = if (isDark) 0.10f else 0.08f).toArgb()
        }
        native.drawPath(drawPath, subtleFill)
      }
      RankingSkinFillType.SOLID -> {
        val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL_AND_STROKE
          strokeJoin = Paint.Join.ROUND
          strokeCap = Paint.Cap.ROUND
          strokeWidth = boldStrokePx
          color = firstColor.toArgb()
        }
        native.drawPath(drawPath, solidPaint)
      }
      RankingSkinFillType.THEME -> {
        val top =
          if (isDark) {
            Color(
              red = (accentColor.red * 0.85f + 0.15f).coerceIn(0f, 1f),
              green = (accentColor.green * 0.85f + 0.15f).coerceIn(0f, 1f),
              blue = (accentColor.blue * 0.85f + 0.15f).coerceIn(0f, 1f),
              alpha = 1f,
            )
          } else {
            accentColor.copy(alpha = 1f)
          }
        val mid = accentColor.copy(alpha = 0.92f)
        val bottom =
          if (skin.fadeBottom) {
            Color(
              red = (accentColor.red * 0.25f + canvasColor.red * 0.75f).coerceIn(0f, 1f),
              green = (accentColor.green * 0.25f + canvasColor.green * 0.75f).coerceIn(0f, 1f),
              blue = (accentColor.blue * 0.25f + canvasColor.blue * 0.75f).coerceIn(0f, 1f),
              alpha = 1f,
            )
          } else {
            mid
          }
        val gradColors =
          if (skin.animation == RankingSkinAnimation.GRADIENT_FLOW) {
            intArrayOf(top.toArgb(), mid.toArgb(), bottom.toArgb(), mid.toArgb(), top.toArgb())
          } else {
            intArrayOf(top.toArgb(), mid.toArgb(), bottom.toArgb())
          }
        val shader =
          if (skin.animation == RankingSkinAnimation.GRADIENT_FLOW) {
            LinearGradient(
              gStartX,
              gStartY,
              gEndX,
              gEndY,
              gradColors,
              null,
              Shader.TileMode.REPEAT,
            ).apply {
              val m = Matrix()
              m.setTranslate(dx * bWidth * animProgress * 1.4f, dy * bHeight * animProgress * 1.4f)
              setLocalMatrix(m)
            }
          } else {
            LinearGradient(
              gStartX,
              gStartY,
              gEndX,
              gEndY,
              gradColors,
              floatArrayOf(0f, 0.76f, 1f),
              Shader.TileMode.CLAMP,
            )
          }
        val themePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL_AND_STROKE
          strokeJoin = Paint.Join.ROUND
          strokeCap = Paint.Cap.ROUND
          strokeWidth = boldStrokePx
          this.shader = shader
        }
        native.drawPath(drawPath, themePaint)
      }
      RankingSkinFillType.GRADIENT -> {
        val stops =
          if (resolvedColors.size == 1) {
            val c = resolvedColors.first()
            val darker =
              Color(
                red = (c.red * 0.55f).coerceIn(0f, 1f),
                green = (c.green * 0.55f).coerceIn(0f, 1f),
                blue = (c.blue * 0.55f).coerceIn(0f, 1f),
                alpha = c.alpha,
              )
            listOf(c, darker)
          } else {
            resolvedColors
          }
        val intColors =
          if (skin.animation == RankingSkinAnimation.GRADIENT_FLOW) {
            (stops + stops.reversed().drop(1) + stops.first()).map { it.toArgb() }.toIntArray()
          } else {
            stops.map { it.toArgb() }.toIntArray()
          }
        val shader =
          if (skin.animation == RankingSkinAnimation.GRADIENT_FLOW) {
            LinearGradient(
              gStartX,
              gStartY,
              gEndX,
              gEndY,
              intColors,
              null,
              Shader.TileMode.REPEAT,
            ).apply {
              val m = Matrix()
              val shift = animProgress * 2f * halfSpan.coerceAtLeast(24f)
              m.setTranslate(dx * shift, dy * shift)
              setLocalMatrix(m)
            }
          } else {
            LinearGradient(
              gStartX,
              gStartY,
              gEndX,
              gEndY,
              intColors,
              null,
              Shader.TileMode.CLAMP,
            )
          }
        val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL_AND_STROKE
          strokeJoin = Paint.Join.ROUND
          strokeCap = Paint.Cap.ROUND
          strokeWidth = boldStrokePx
          this.shader = shader
        }
        native.drawPath(drawPath, gradPaint)
      }
    }

    // 3. Optional shimmer highlight clipped cleanly to numeral path
    if (skin.animation == RankingSkinAnimation.SHIMMER) {
      val clipSave = native.save()
      native.clipPath(drawPath)
      val travel = bWidth + bHeight
      val bandPos = -bHeight + animProgress * (travel * 1.4f)
      val bandWidth = (bWidth * 0.42f).coerceAtLeast(18f)
      val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            bLeft + bandPos,
            bTop,
            bLeft + bandPos + bandWidth,
            bTop + bandWidth * 0.65f,
            intArrayOf(
              Color.Transparent.toArgb(),
              Color.White.copy(alpha = 0.56f).toArgb(),
              Color.Transparent.toArgb(),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
      native.drawRect(bLeft - 4f, bTop - 4f, bRight + 4f, bBottom + 4f, shimmerPaint)
      native.restoreToCount(clipSave)
    }

    // 4. Optional crisp stroke outline (0–3dp, always visible on Outline fillType)
    val effectiveStrokeDp =
      when {
        skin.strokeWidth > 0f -> skin.strokeWidth.coerceIn(0f, 3f)
        skin.fillType == RankingSkinFillType.OUTLINE -> 2f
        else -> 0f
      }
    if (effectiveStrokeDp > 0f) {
      val strokeCol =
        RankingSkinCodec.resolveColor(skin.strokeColor ?: skin.colors.firstOrNull(), accentColor, firstColor)
      val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth = effectiveStrokeDp.dp.toPx() * 1.4f
        color = strokeCol.toArgb()
      }
      native.drawPath(drawPath, strokePaint)
    }

    // 5. Optional subtle bottom fade mask (top ~76% clear, bottom ~24% fades smoothly)
    if (skin.fadeBottom) {
      val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = dstInMode
        shader =
          LinearGradient(
            0f,
            bTop,
            0f,
            bBottom,
            intArrayOf(
              Color.White.toArgb(),
              Color.White.toArgb(),
              Color.White.copy(alpha = 0.14f).toArgb(),
            ),
            floatArrayOf(0f, 0.74f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
      native.drawRect(0f, 0f, size.width, size.height, maskPaint)
    }

    native.restoreToCount(outerSave)
  }
}
