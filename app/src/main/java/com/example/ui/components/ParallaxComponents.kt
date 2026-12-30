package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.example.data.model.BarSurfaceStyle
import com.example.ui.theme.NovaExtendedColors
import kotlin.math.abs
import kotlinx.coroutines.launch

@Stable
class BackdropBlurState(
  val sourceLayer: GraphicsLayer? = null,
) {
  var sourcePositionInRoot by mutableStateOf(Offset.Zero)
}

val LocalBackdropBlurState = compositionLocalOf<BackdropBlurState?> { null }

@Composable
fun rememberBackdropBlurState(): BackdropBlurState =
  remember { BackdropBlurState(sourceLayer = null) }

fun Modifier.backdropBlurSource(state: BackdropBlurState): Modifier = this

fun Modifier.backdropBlurSurface(
  blurRadius: Dp,
  enabled: Boolean = true,
): Modifier = this

fun dockBlurRadiusDp(style: BarSurfaceStyle): Dp =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR -> 28.dp
    BarSurfaceStyle.TRANSPARENT_BLUR -> 24.dp
    BarSurfaceStyle.GRADIENT, BarSurfaceStyle.AMOLED -> 0.dp
  }

@Immutable
data class ElasticParallaxState(
  val overscrollAnimatable: Animatable<Float, AnimationVector1D>,
  val nestedScrollConnection: NestedScrollConnection,
  val stretchDp: Dp,
  val stretchFraction: Float,
)

@Composable
fun rememberElasticParallaxState(maxHeight: Dp): ElasticParallaxState {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val maxStretchPx = with(density) { (maxHeight * 0.14f).coerceIn(64.dp, 120.dp).toPx() }
  val overscrollStretchPx = remember { Animatable(0f) }

  val connection =
    remember(maxStretchPx) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (
            available.y < 0f &&
              overscrollStretchPx.value > 0f &&
              source == NestedScrollSource.UserInput
          ) {
            val consumed = available.y.coerceAtLeast(-overscrollStretchPx.value)
            scope.launch {
              overscrollStretchPx.snapTo((overscrollStretchPx.value + consumed).coerceAtLeast(0f))
            }
            return Offset(0f, consumed)
          }
          return Offset.Zero
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (available.y > 0f && source == NestedScrollSource.UserInput) {
            val resistance =
              0.36f * (1f - (overscrollStretchPx.value / maxStretchPx).coerceIn(0f, 0.90f))
            val target =
              (overscrollStretchPx.value + available.y * resistance).coerceIn(0f, maxStretchPx)
            scope.launch { overscrollStretchPx.snapTo(target) }
            return Offset(0f, available.y)
          }
          return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          if (overscrollStretchPx.value > 0f) {
            overscrollStretchPx.animateTo(
              targetValue = 0f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioNoBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
          return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
          if (overscrollStretchPx.value > 0f) {
            overscrollStretchPx.animateTo(
              targetValue = 0f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioNoBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
          return Velocity.Zero
        }
      }
    }

  val stretchDp = with(density) { (overscrollStretchPx.value * 0.28f).toDp() }
  val stretchFraction = (overscrollStretchPx.value / maxStretchPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
  return ElasticParallaxState(
    overscrollAnimatable = overscrollStretchPx,
    nestedScrollConnection = connection,
    stretchDp = stretchDp,
    stretchFraction = stretchFraction,
  )
}

/**
 * Adds smooth, GPU-accelerated iOS-style vertical rubber-band overscroll when a scrollable
 * container reaches its top or bottom boundary. Place before `.verticalScroll(...)` or directly
 * on `LazyColumn` / `LazyVerticalGrid`.
 *
 * Performance: Tracks active drags in a `MutableFloatState` read exclusively inside
 * `graphicsLayer { translationY = ... }` — zero recomposition and zero coroutine allocations
 * per 120Hz/240Hz touch event. `Animatable` is only used for spring-back on release/fling.
 *
 * Set [allowTop] = false inside dismissible `ModalBottomSheet`s or screens with their own
 * top pull-down hero stretch so gestures never fight or double-bounce.
 */
fun Modifier.iosVerticalOverscroll(
  maxStretchDp: Dp = 28.dp,
  allowTop: Boolean = true,
  allowBottom: Boolean = true,
): Modifier = composed {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val maxStretchPx = with(density) { maxStretchDp.toPx().coerceAtLeast(1f) }
  val dragOffsetPx = remember { mutableFloatStateOf(0f) }
  val springAnim = remember { Animatable(0f) }
  var isDragging by remember { mutableStateOf(false) }

  val connection =
    remember(maxStretchPx, allowTop, allowBottom) {
      object : NestedScrollConnection {
        private fun rubberBand(current: Float, delta: Float): Float {
          val absCurr = abs(current)
          val resistance = 0.38f * (1f - (absCurr / maxStretchPx).coerceIn(0f, 0.92f))
          val target = current + delta * resistance
          val minBound = if (allowBottom) -maxStretchPx else 0f
          val maxBound = if (allowTop) maxStretchPx else 0f
          return target.coerceIn(minBound, maxBound)
        }

        private fun cancelSpringIfRunning() {
          if (springAnim.isRunning) {
            dragOffsetPx.floatValue = springAnim.value
            scope.launch { springAnim.stop() }
          }
        }

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (source != NestedScrollSource.UserInput) return Offset.Zero
          val curr = if (isDragging) dragOffsetPx.floatValue else springAnim.value
          if (curr > 0f && available.y < 0f) {
            cancelSpringIfRunning()
            isDragging = true
            val consumed = available.y.coerceAtLeast(-curr)
            dragOffsetPx.floatValue = (curr + consumed).coerceAtLeast(0f)
            return Offset(0f, consumed)
          }
          if (curr < 0f && available.y > 0f) {
            cancelSpringIfRunning()
            isDragging = true
            val consumed = available.y.coerceAtMost(-curr)
            dragOffsetPx.floatValue = (curr + consumed).coerceAtMost(0f)
            return Offset(0f, consumed)
          }
          return Offset.Zero
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (source != NestedScrollSource.UserInput) return Offset.Zero
          val pullTop = available.y > 0f && allowTop
          val pullBottom = available.y < 0f && allowBottom
          if (!pullTop && !pullBottom) return Offset.Zero
          cancelSpringIfRunning()
          isDragging = true
          dragOffsetPx.floatValue = rubberBand(dragOffsetPx.floatValue, available.y)
          return Offset(0f, available.y)
        }

        private suspend fun settle() {
          val startVal = if (isDragging) dragOffsetPx.floatValue else springAnim.value
          isDragging = false
          dragOffsetPx.floatValue = 0f
          if (startVal != 0f) {
            springAnim.snapTo(startVal)
            springAnim.animateTo(
              targetValue = 0f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioNoBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          if (isDragging || dragOffsetPx.floatValue != 0f || springAnim.value != 0f) {
            settle()
          }
          return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
          if (isDragging || dragOffsetPx.floatValue != 0f || springAnim.value != 0f) {
            settle()
          }
          return Velocity.Zero
        }
      }
    }

  this.nestedScroll(connection).graphicsLayer {
    translationY = if (isDragging) dragOffsetPx.floatValue else springAnim.value
  }
}

/**
 * Adds smooth, GPU-accelerated iOS-style horizontal rubber-band overscroll when a horizontal
 * scrollable container reaches its left or right boundary. Place before `.horizontalScroll(...)`
 * or directly on `LazyRow` / `LazyHorizontalGrid`.
 *
 * Performance: Tracks active drags in a `MutableFloatState` read exclusively inside
 * `graphicsLayer { translationX = ... }` — zero recomposition and zero coroutine allocations
 * per 120Hz/240Hz touch event.
 */
fun Modifier.iosHorizontalOverscroll(
  maxStretchDp: Dp = 24.dp,
): Modifier = composed {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val maxStretchPx = with(density) { maxStretchDp.toPx().coerceAtLeast(1f) }
  val dragOffsetPx = remember { mutableFloatStateOf(0f) }
  val springAnim = remember { Animatable(0f) }
  var isDragging by remember { mutableStateOf(false) }

  val connection =
    remember(maxStretchPx) {
      object : NestedScrollConnection {
        private fun rubberBand(current: Float, delta: Float): Float {
          val absCurr = abs(current)
          val resistance = 0.38f * (1f - (absCurr / maxStretchPx).coerceIn(0f, 0.92f))
          return (current + delta * resistance).coerceIn(-maxStretchPx, maxStretchPx)
        }

        private fun cancelSpringIfRunning() {
          if (springAnim.isRunning) {
            dragOffsetPx.floatValue = springAnim.value
            scope.launch { springAnim.stop() }
          }
        }

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (source != NestedScrollSource.UserInput) return Offset.Zero
          val curr = if (isDragging) dragOffsetPx.floatValue else springAnim.value
          if (curr > 0f && available.x < 0f) {
            cancelSpringIfRunning()
            isDragging = true
            val consumed = available.x.coerceAtLeast(-curr)
            dragOffsetPx.floatValue = (curr + consumed).coerceAtLeast(0f)
            return Offset(consumed, 0f)
          }
          if (curr < 0f && available.x > 0f) {
            cancelSpringIfRunning()
            isDragging = true
            val consumed = available.x.coerceAtMost(-curr)
            dragOffsetPx.floatValue = (curr + consumed).coerceAtMost(0f)
            return Offset(consumed, 0f)
          }
          return Offset.Zero
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (source != NestedScrollSource.UserInput || available.x == 0f) return Offset.Zero
          cancelSpringIfRunning()
          isDragging = true
          dragOffsetPx.floatValue = rubberBand(dragOffsetPx.floatValue, available.x)
          return Offset(available.x, 0f)
        }

        private suspend fun settle() {
          val startVal = if (isDragging) dragOffsetPx.floatValue else springAnim.value
          isDragging = false
          dragOffsetPx.floatValue = 0f
          if (startVal != 0f) {
            springAnim.snapTo(startVal)
            springAnim.animateTo(
              targetValue = 0f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioNoBouncy,
                  stiffness = Spring.StiffnessMedium,
                ),
            )
          }
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          if (isDragging || dragOffsetPx.floatValue != 0f || springAnim.value != 0f) {
            settle()
          }
          return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
          if (isDragging || dragOffsetPx.floatValue != 0f || springAnim.value != 0f) {
            settle()
          }
          return Velocity.Zero
        }
      }
    }

  this.nestedScroll(connection).graphicsLayer {
    translationX = if (isDragging) dragOffsetPx.floatValue else springAnim.value
  }
}

@Composable
fun animateParallaxProgress(rawProgress: Float): State<Float> =
  animateFloatAsState(
    targetValue = rawProgress,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "pageParallaxProgress",
  )

fun dockBarBrush(style: BarSurfaceStyle, colors: NovaExtendedColors): Brush =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR ->
      if (colors.isDark) SolidColor(Color(0xFF1F1F24).copy(alpha = 0.54f))
      else SolidColor(Color(0xFFE6E6EC).copy(alpha = 0.66f))
    BarSurfaceStyle.TRANSPARENT_BLUR ->
      if (colors.isDark) {
        Brush.verticalGradient(
          listOf(
            Color(0xFF1C1C20).copy(alpha = 0.80f),
            Color(0xFF111114).copy(alpha = 0.78f),
          )
        )
      } else {
        Brush.verticalGradient(
          listOf(
            Color(0xFFF4F4F6).copy(alpha = 0.80f),
            Color(0xFFE9E9EE).copy(alpha = 0.76f),
          )
        )
      }
    BarSurfaceStyle.GRADIENT ->
      if (colors.isDark) {
        Brush.horizontalGradient(
          listOf(
            colors.gradientAccent.copy(alpha = 0.22f),
            Color(0xFF141418).copy(alpha = 0.94f),
            colors.gradientAccent.copy(alpha = 0.16f),
          )
        )
      } else {
        Brush.horizontalGradient(
          listOf(
            colors.gradientAccent.copy(alpha = 0.18f),
            Color(0xFFF0F0F3).copy(alpha = 0.95f),
            colors.gradientAccent.copy(alpha = 0.14f),
          )
        )
      }
    BarSurfaceStyle.AMOLED ->
      if (colors.isDark) SolidColor(Color.Black) else SolidColor(colors.surfaceCard)
  }

fun dockBarBorder(style: BarSurfaceStyle, colors: NovaExtendedColors): BorderStroke? =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR -> null
    BarSurfaceStyle.TRANSPARENT_BLUR ->
      BorderStroke(
        1.dp,
        if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.buttonBorder,
      )
    BarSurfaceStyle.GRADIENT ->
      BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.34f))
    BarSurfaceStyle.AMOLED ->
      BorderStroke(
        1.dp,
        if (colors.isDark) Color(0xFF26262B) else colors.buttonBorder,
      )
  }

fun playerOverlayBrush(style: BarSurfaceStyle, colors: NovaExtendedColors): Brush =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR ->
      SolidColor(Color(0xFF222226).copy(alpha = 0.56f))
    BarSurfaceStyle.TRANSPARENT_BLUR ->
      SolidColor(Color(0xFF18181B).copy(alpha = 0.78f))
    BarSurfaceStyle.GRADIENT ->
      SolidColor(Color(0xFF18181B))
    BarSurfaceStyle.AMOLED -> SolidColor(Color.Black)
  }

fun playerOverlayBorder(style: BarSurfaceStyle, colors: NovaExtendedColors): BorderStroke? =
  when (style) {
    BarSurfaceStyle.SLIGHT_BLUR -> null
    BarSurfaceStyle.TRANSPARENT_BLUR -> BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    BarSurfaceStyle.GRADIENT -> BorderStroke(1.dp, Color(0xFF2E2E34))
    BarSurfaceStyle.AMOLED -> BorderStroke(0.85.dp, Color.White.copy(alpha = 0.14f))
  }
