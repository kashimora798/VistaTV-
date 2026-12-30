package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.WatchStatus
import com.example.data.model.CatalogRowStyle
import com.example.data.model.EntityHomeLayoutOption
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight frosted blur on Android 12+ (API 31+) applied statically while active
 * (no per-frame RenderEffect blur animation) to avoid 2-3s GPU shader stalls.
 */
fun Modifier.blurredBackdrop(active: Boolean): Modifier =
  if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    this.blur(radius = 12.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
  } else {
    this
  }

/**
 * Displays the official PNG/SVG title logo when available and loads cleanly,
 * automatically falling back to crisp display typography if unavailable or if loading fails.
 * When [ensureLogoContrast] is true, inspects sampled non-transparent pixels and wraps
 * white logos on Light theme (or very dark logos on Dark theme) in a subtle contrasting pill.
 */
@Composable
fun VodTitleLogoOrText(
  title: String,
  logoUrl: String?,
  imageLoader: ImageLoader,
  textStyle: TextStyle,
  textColor: Color = Color.White,
  maxLines: Int = 2,
  maxLogoWidth: Dp = 240.dp,
  logoHeight: Dp = 74.dp,
  contentAlignment: Alignment = Alignment.BottomStart,
  ensureLogoContrast: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  var logoLoadFailed by remember(logoUrl) { mutableStateOf(false) }
  var logoLoaded by remember(logoUrl) { mutableStateOf(false) }
  var sampledDrawable by remember(logoUrl) { mutableStateOf<android.graphics.drawable.Drawable?>(null) }
  var processedBitmap by remember(logoUrl, colors.isDark) { mutableStateOf<ImageBitmap?>(null) }
  // true = predominantly light/white logo, false = predominantly dark/black logo, null = balanced/unknown
  var logoContrastTone by remember(logoUrl) { mutableStateOf<Boolean?>(null) }
  val canUseLogo = !logoUrl.isNullOrBlank() && !logoLoadFailed

  LaunchedEffect(sampledDrawable, ensureLogoContrast, colors.isDark) {
    val drawable = sampledDrawable
    if (!ensureLogoContrast || drawable == null) return@LaunchedEffect
    val result =
      withContext(Dispatchers.Default) {
        runCatching {
          processLogoDrawableToTransparent(drawable = drawable, isDarkTheme = colors.isDark)
        }.getOrNull()
      }
    if (result == null) {
      logoLoadFailed = true
    } else {
      processedBitmap = result.imageBitmap
      logoContrastTone = result.contrastTone
    }
  }

  // Never wrap title logos in an opaque solid black rounded box in Light Mode.
  // Keep background strictly transparent and adapt light logos cleanly via dark ink + subtle shadow.
  val isLightLogoOnLightTheme = !colors.isDark && logoContrastTone == true
  val logoShadowModifier =
    if (isLightLogoOnLightTheme) {
      Modifier.graphicsLayer {
        shadowElevation = 0f
      }
    } else {
      Modifier
    }

  Box(
    modifier = modifier.background(Color.Transparent),
    contentAlignment = contentAlignment,
  ) {
    if (canUseLogo) {
      Box(
        modifier = Modifier.background(Color.Transparent),
        contentAlignment = contentAlignment,
      ) {
        val readyBitmap = if (ensureLogoContrast) processedBitmap else null
        if (readyBitmap != null) {
          Box(contentAlignment = contentAlignment) {
            if (isLightLogoOnLightTheme) {
              // Subtle soft shadow behind adapted logo for crisp separation on bright Light Mode artwork
              Image(
                bitmap = readyBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = contentAlignment,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black.copy(alpha = 0.14f)),
                modifier =
                  Modifier
                    .widthIn(max = maxLogoWidth)
                    .heightIn(max = logoHeight)
                    .fillMaxWidth(0.88f)
                    .graphicsLayer {
                      translationY = 2f
                      alpha = 0.45f
                    },
              )
            }
            Image(
              bitmap = readyBitmap,
              contentDescription = title,
              contentScale = ContentScale.Fit,
              alignment = contentAlignment,
              modifier =
                Modifier
                  .widthIn(max = maxLogoWidth)
                  .heightIn(max = logoHeight)
                  .fillMaxWidth(0.88f)
                  .then(logoShadowModifier),
            )
          }
        } else {
          val logoCtx = androidx.compose.ui.platform.LocalContext.current
          val logoRequest =
            remember(logoCtx, logoUrl, ensureLogoContrast) {
              coil.request.ImageRequest.Builder(logoCtx)
                .data(logoUrl)
                .allowHardware(!ensureLogoContrast)
                .crossfade(false)
                .build()
            }
          AsyncImage(
            model = logoRequest,
            imageLoader = imageLoader,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = contentAlignment,
            onSuccess = { state ->
              logoLoaded = true
              if (ensureLogoContrast) {
                sampledDrawable = state.result.drawable
              }
            },
            onError = { logoLoadFailed = true },
            modifier =
              Modifier
                .widthIn(max = maxLogoWidth)
                .heightIn(max = logoHeight)
                .fillMaxWidth(0.88f)
                .graphicsLayer { alpha = if (ensureLogoContrast) 0f else 1f },
          )
        }
      }
    }
    val showFallbackText =
      !canUseLogo || !logoLoaded || (ensureLogoContrast && processedBitmap == null)
    if (showFallbackText) {
      Text(
        text = title,
        style = textStyle,
        color = textColor,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private data class ProcessedLogoResult(
  val imageBitmap: ImageBitmap,
  val contrastTone: Boolean?,
)

private fun processLogoDrawableToTransparent(
  drawable: android.graphics.drawable.Drawable,
  isDarkTheme: Boolean,
): ProcessedLogoResult? {
  val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: 320
  val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: 140
  val maxDim = 480f
  val scale = minOf(1f, maxDim / maxOf(rawW, rawH).toFloat())
  val w = (rawW * scale).toInt().coerceIn(8, 480)
  val h = (rawH * scale).toInt().coerceIn(8, 480)

  val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
  val prevBounds = android.graphics.Rect(drawable.bounds)
  val canvas = android.graphics.Canvas(bmp)
  drawable.setBounds(0, 0, w, h)
  drawable.draw(canvas)
  drawable.bounds = prevBounds

  val total = w * h
  val pixels = IntArray(total)
  bmp.getPixels(pixels, 0, w, 0, 0, w, h)

  fun isLightOpaque(px: Int, minChThresh: Int = 208, maxDiffThresh: Int = 40): Boolean {
    val a = (px ushr 24) and 0xFF
    if (a < 210) return false
    val r = (px ushr 16) and 0xFF
    val g = (px ushr 8) and 0xFF
    val b = px and 0xFF
    val minC = minOf(r, g, b)
    val maxC = maxOf(r, g, b)
    return minC >= minChThresh && (maxC - minC) <= maxDiffThresh
  }

  var borderCount = 0
  var lightBorderCount = 0
  var opaqueBorderCount = 0
  val queue = IntArray(total)
  val visited = BooleanArray(total)
  var head = 0
  var tail = 0

  fun checkBorder(x: Int, y: Int) {
    val idx = y * w + x
    val px = pixels[idx]
    val a = (px ushr 24) and 0xFF
    borderCount++
    if (a >= 210) opaqueBorderCount++
    if (isLightOpaque(px) && !visited[idx]) {
      lightBorderCount++
      visited[idx] = true
      queue[tail++] = idx
    }
  }

  for (x in 0 until w) {
    checkBorder(x, 0)
    if (h > 1) checkBorder(x, h - 1)
  }
  for (y in 1 until (h - 1)) {
    checkBorder(0, y)
    if (w > 1) checkBorder(w - 1, y)
  }

  // If the perimeter is predominantly an opaque white/light rectangular card, key out contiguous background
  var strippedWhiteBox = false
  if (borderCount > 0 && lightBorderCount >= (borderCount * 0.52).toInt()) {
    strippedWhiteBox = true
    while (head < tail) {
      val idx = queue[head++]
      pixels[idx] = 0
      val x = idx % w
      val y = idx / w
      if (x > 0) {
        val n = idx - 1
        if (!visited[n] && isLightOpaque(pixels[n], minChThresh = 196, maxDiffThresh = 46)) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (x + 1 < w) {
        val n = idx + 1
        if (!visited[n] && isLightOpaque(pixels[n], minChThresh = 196, maxDiffThresh = 46)) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (y > 0) {
        val n = idx - w
        if (!visited[n] && isLightOpaque(pixels[n], minChThresh = 196, maxDiffThresh = 46)) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (y + 1 < h) {
        val n = idx + w
        if (!visited[n] && isLightOpaque(pixels[n], minChThresh = 196, maxDiffThresh = 46)) {
          visited[n] = true
          queue[tail++] = n
        }
      }
    }
    // Softly fade 1px bright anti-aliased fringes touching keyed transparent background
    for (i in 0 until total) {
      val px = pixels[i]
      val a = (px ushr 24) and 0xFF
      if (a == 0) continue
      val x = i % w
      val y = i / w
      val touchesCleared =
        (x > 0 && pixels[i - 1] == 0) ||
          (x + 1 < w && pixels[i + 1] == 0) ||
          (y > 0 && pixels[i - w] == 0) ||
          (y + 1 < h && pixels[i + w] == 0)
      if (touchesCleared) {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        val minC = minOf(r, g, b)
        val maxC = maxOf(r, g, b)
        if (minC >= 185 && (maxC - minC) <= 45) {
          pixels[i] = 0
        } else if (minC >= 155 && (maxC - minC) <= 40) {
          val newAlpha = (a * 0.45f).toInt().coerceIn(0, 255)
          pixels[i] = (newAlpha shl 24) or (px and 0x00FFFFFF)
        }
      }
    }
  } else if (borderCount > 0 && opaqueBorderCount >= (borderCount * 0.90).toInt()) {
    // Solid opaque card with non-white background (reject to clean typography instead of showing a box)
    bmp.recycle()
    return null
  }

  var lumSum = 0.0
  var fgCount = 0
  for (i in 0 until total) {
    val px = pixels[i]
    val a = (px ushr 24) and 0xFF
    if (a > 100) {
      val r = (px ushr 16) and 0xFF
      val g = (px ushr 8) and 0xFF
      val b = px and 0xFF
      lumSum += 0.2126 * r + 0.7152 * g + 0.0722 * b
      fgCount++
    }
  }
  if (fgCount < (total * 0.008).toInt().coerceAtLeast(12)) {
    bmp.recycle()
    return null
  }

  var avgLum = lumSum / fgCount
  val originalAvgLum = avgLum
  var adaptedPixels = false
  // On dark AMOLED surfaces, convert dark/black monochrome transparent logos directly to white
  if (isDarkTheme && avgLum < 68.0) {
    for (i in 0 until total) {
      val px = pixels[i]
      val a = (px ushr 24) and 0xFF
      if (a > 16) {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        if (lum < 95.0) {
          pixels[i] = (a shl 24) or 0x00FFFFFF
        }
      }
    }
    avgLum = 230.0
    adaptedPixels = true
  } else if (!isDarkTheme && avgLum > 165.0) {
    // On Light Mode surfaces, adapt light/white transparent logos to crisp dark charcoal ink
    // instead of wrapping them in an opaque black rounded box.
    for (i in 0 until total) {
      val px = pixels[i]
      val a = (px ushr 24) and 0xFF
      if (a > 16) {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val isNeutralLight = lum > 155.0 && (maxC - minC) <= 42
        if (isNeutralLight) {
          pixels[i] = (a shl 24) or 0x00141820
        }
      }
    }
    adaptedPixels = true
  }

  if (strippedWhiteBox || adaptedPixels) {
    bmp.setPixels(pixels, 0, w, 0, 0, w, h)
  }

  val contrastTone =
    when {
      originalAvgLum > 165.0 -> true
      originalAvgLum < 70.0 -> false
      else -> null
    }
  return ProcessedLogoResult(imageBitmap = bmp.asImageBitmap(), contrastTone = contrastTone)
}

/**
 * Smooth horizontal scroll depth scale: cards sliding behind toward the edge shrink slightly
 * while incoming/focused cards grow smoothly larger without triggering recompositions.
 */
fun Modifier.horizontalDepthScale(
  listState: LazyListState,
  itemKey: Any,
  minScale: Float = 0.90f,
): Modifier =
  this.graphicsLayer {
    val info = listState.layoutInfo
    val itemInfo = info.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return@graphicsLayer
    val itemSize = itemInfo.size.coerceAtLeast(1).toFloat()
    val viewWidth = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1).toFloat()
    val leadingEdge = itemInfo.offset - info.viewportStartOffset
    val trailingOverflow = (itemInfo.offset + itemSize) - info.viewportEndOffset

    val behindFactor =
      if (leadingEdge < 0) {
        ((-leadingEdge) / (itemSize * 0.95f)).coerceIn(0f, 1f)
      } else {
        0f
      }
    val incomingFactor =
      if (trailingOverflow > 0f && viewWidth > itemSize) {
        (trailingOverflow / (itemSize * 1.15f)).coerceIn(0f, 1f) * 0.55f
      } else {
        0f
      }

    val reduction = maxOf(behindFactor, incomingFactor)
    val scale = 1f - reduction * (1f - minScale)
    scaleX = scale
    scaleY = scale
    alpha = 1f - behindFactor * 0.24f
    transformOrigin =
      if (behindFactor > 0f) TransformOrigin(0.2f, 0.5f) else TransformOrigin(0.8f, 0.5f)
  }

/**
 * Full-screen heavily frosted/dimmed dialog wrapper for floating preview + compact matte menu popups.
 */
@Composable
fun FloatingFrostedBackdropDialog(
  onDismiss: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
      if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
          window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
          window.attributes =
            window.attributes.apply {
              blurBehindRadius = 28
            }
        }
      }
    }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.72f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp, vertical = 28.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content,
      )
    }
  }
}

/**
 * Shared compact dark matte dialog shell used for compact quick menus
 * (e.g., Row Orientation switcher and auxiliary dialogs).
 */
@Composable
fun CompactBlurredDialog(
  onDismiss: () -> Unit,
  testTag: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = NovaTheme.colors
  val cardColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF6F6F8)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = cardColor,
      border = BorderStroke(0.9.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 280.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          )
          .testTag(testTag),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        content = content,
      )
    }
  }
}

/**
 * Universal VOD poster long-press popup matching Screenshot 118276:
 * Heavy frosted blur + elevated 2:3 poster preview (with white checkmark badge when watched)
 * + centered bold title & muted year + compact matte menu card with:
 * - "Add to library" row featuring a '+' icon that rotates 45° into '×' while expanding watch statuses
 */
@Composable
fun VodWatchStatusDialog(
  title: String,
  subtitle: String?,
  isInLibrary: Boolean = false,
  currentStatus: WatchStatus?,
  onEnsureInLibrary: (() -> Unit)? = null,
  onToggleLibrary: (() -> Unit)? = null,
  onSelectStatus: (WatchStatus?) -> Unit,
  onOpenDetails: (() -> Unit)? = null,
  onDismiss: () -> Unit,
  posterUrl: String? = null,
  yearLabel: String? = null,
  imageLoader: ImageLoader? = null,
) {
  val colors = NovaTheme.colors
  val menuCardColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF6F6F8)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
  val isWatched = currentStatus == WatchStatus.COMPLETED

  var libraryDrawerOpen by remember(title) { mutableStateOf(false) }
  val plusRotation by
    animateFloatAsState(
      targetValue = if (libraryDrawerOpen) 45f else 0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
      label = "plusToCrossTilt",
    )

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    // Centered elevated 2:3 vertical poster preview card
    if (!posterUrl.isNullOrBlank() && imageLoader != null) {
      Box(
        modifier =
          Modifier.width(196.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(22.dp))
            .clickable {
              if (onOpenDetails != null) {
                onDismiss()
                onOpenDetails()
              }
            },
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = Color(0xFF111114),
          border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
          shadowElevation = 26.dp,
          modifier = Modifier.fillMaxSize(),
        ) {
          AsyncImage(
            model = posterUrl,
            imageLoader = imageLoader,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        if (isWatched) {
          Surface(
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 8.dp,
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(10.dp)
                .size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = SolarIcons.Linear.Check,
                contentDescription = "Watched",
                tint = Color(0xFF0A0A0C),
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }
      Spacer(Modifier.height(18.dp))
    }

    // Bold title + muted year/type centered below preview card
    Text(
      text = title,
      style =
        MaterialTheme.typography.titleLarge.copy(
          fontFamily = PlusJakartaDisplayFamily,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        ),
      color = Color.White,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 286.dp),
    )
    val metaCaption = yearLabel?.takeIf { it.isNotBlank() } ?: subtitle?.takeIf { it.isNotBlank() }
    if (!metaCaption.isNullOrBlank()) {
      Spacer(Modifier.height(4.dp))
      Text(
        text = metaCaption,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        color = Color(0xFFA1A1AA),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 286.dp),
      )
    }

    Spacer(Modifier.height(20.dp))

    // Compact dark matte menu card matching 118276.png
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = menuCardColor,
      border = BorderStroke(0.9.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 286.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          )
          .testTag("vod_watch_status_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        val libraryStatuses = remember { WatchStatus.entries.filter { it != WatchStatus.COMPLETED } }
        val rowPrimaryTint = if (colors.isDark) Color.White else colors.textPrimary

        // Row 1: Standalone "Mark as watched" toggle row
        RightIconMenuRow(
          label = if (isWatched) "Watched" else "Mark as watched",
          icon = if (isWatched) SolarIcons.Bold.Eye else SolarIcons.Linear.Eye,
          textColor = rowPrimaryTint,
          iconTint = rowPrimaryTint,
          testTag = "vod_menu_mark_watched",
          onClick = {
            if (isWatched) {
              onSelectStatus(null)
            } else {
              onEnsureInLibrary?.invoke()
              onSelectStatus(WatchStatus.COMPLETED)
            }
            onDismiss()
          },
        )
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

        // Row 2: "Add to library" with '+' icon on the right that tilts 45° into '×'
        val libraryRowLabel =
          when {
            currentStatus != null && currentStatus != WatchStatus.COMPLETED ->
              "Library · ${currentStatus.label}"
            isInLibrary -> "In library"
            else -> "Add to library"
          }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { libraryDrawerOpen = !libraryDrawerOpen }
              .background(
                if (libraryDrawerOpen) {
                  if (colors.isDark) Color.White.copy(alpha = 0.05f)
                  else Color.Black.copy(alpha = 0.04f)
                } else Color.Transparent
              )
              .padding(horizontal = 18.dp, vertical = 15.dp)
              .testTag("vod_menu_add_to_library"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = libraryRowLabel,
            style =
              MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
              ),
            color = rowPrimaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
          )
          Icon(
            imageVector = SolarIcons.Linear.Add,
            contentDescription = if (libraryDrawerOpen) "Collapse status options" else "Expand status options",
            tint = rowPrimaryTint,
            modifier = Modifier.size(21.dp).graphicsLayer { rotationZ = plusRotation },
          )
        }

        // Smooth inline slide-down watch status options inside the same panel (excludes Completed/Watched)
        AnimatedVisibility(
          visible = libraryDrawerOpen,
          enter =
            expandVertically(
              expandFrom = Alignment.Top,
              animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(tween(140)),
          exit =
            shrinkVertically(
              shrinkTowards = Alignment.Top,
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
            ) + fadeOut(tween(100)),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  if (colors.isDark) Color.Black.copy(alpha = 0.24f)
                  else Color.Black.copy(alpha = 0.03f)
                ),
          ) {
            HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
            libraryStatuses.forEachIndexed { idx, status ->
              val selected = currentStatus == status
              val icon = watchStatusIcon(status)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      if (selected) {
                        onSelectStatus(null)
                      } else {
                        onEnsureInLibrary?.invoke()
                        onSelectStatus(status)
                      }
                      onDismiss()
                    }
                    .background(
                      if (selected) {
                        if (colors.isDark) Color.White.copy(alpha = 0.08f)
                        else Color.Black.copy(alpha = 0.05f)
                      } else Color.Transparent
                    )
                    .padding(horizontal = 22.dp, vertical = 11.dp)
                    .testTag("watch_status_${status.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint =
                    if (selected) rowPrimaryTint
                    else colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = status.label,
                  style =
                    MaterialTheme.typography.bodyMedium.copy(
                      fontSize = 14.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                  color =
                    if (selected) rowPrimaryTint
                    else {
                      if (colors.isDark) Color(0xFFD4D4D8) else colors.textPrimary.copy(alpha = 0.85f)
                    },
                  modifier = Modifier.weight(1f),
                )
                if (selected) {
                  Icon(
                    imageVector = SolarIcons.Linear.Check,
                    contentDescription = "Selected",
                    tint = rowPrimaryTint,
                    modifier = Modifier.size(17.dp),
                  )
                }
              }
              if (idx < libraryStatuses.lastIndex) {
                HorizontalDivider(
                  color = dividerColor,
                  thickness = 0.5.dp,
                  modifier = Modifier.padding(horizontal = 18.dp),
                )
              }
            }

            if (isInLibrary && onToggleLibrary != null) {
              val removeTint = if (colors.isDark) Color(0xFFF0646F) else colors.favoriteCoral
              HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      onToggleLibrary()
                      onDismiss()
                    }
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .testTag("vod_menu_remove_library"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Remove from library",
                  style =
                    MaterialTheme.typography.bodyMedium.copy(
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                  color = removeTint,
                )
                Icon(
                  imageVector = SolarIcons.Linear.Trash,
                  contentDescription = null,
                  tint = removeTint,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Continue Watching long-press context popup matching Screenshot 118275:
 * Heavy frosted blur + centered 16:9 landscape card with title, white progress bar, and time-left pill
 * + bold centered title & muted type below + compact matte dark menu card with:
 * Go to details (i), Play manually (▶), Start from beginning (↺), and red Remove (trash).
 */
@Composable
fun ContinueWatchingContextDialog(
  item: ContinueWatchingItem,
  imageLoader: ImageLoader,
  onGoToDetails: () -> Unit,
  onPlayManually: () -> Unit,
  onStartFromBeginning: () -> Unit,
  onRemove: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val menuCardColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF6F6F8)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
  val timeLeftLabel = remember(item.durationMs, item.positionMs) { formatRemainingTimeLabel(item) }
  val typeSubtitle =
    remember(item) {
      if (item.season != null && item.episode != null) {
        "S${item.season} E${item.episode}" + (item.episodeTitle?.let { " · $it" } ?: "")
      } else {
        item.type.replaceFirstChar { it.uppercase() }
      }
    }

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    // Centered elevated 16:9 landscape preview card
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF111114),
      border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
      shadowElevation = 26.dp,
      modifier =
        Modifier.widthIn(max = 320.dp)
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clickable {
            onDismiss()
            onPlayManually()
          },
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        val artworkUrl = item.background ?: item.poster
        if (!artworkUrl.isNullOrBlank()) {
          AsyncImage(
            model = artworkUrl,
            imageLoader = imageLoader,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  0.0f to Color.Transparent,
                  0.45f to Color.Transparent,
                  1.0f to Color.Black.copy(alpha = 0.80f),
                )
              )
        )
        if (!timeLeftLabel.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.72f),
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          ) {
            Text(
              text = timeLeftLabel,
              style =
                MaterialTheme.typography.labelMedium.copy(
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              color = Color.White,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
        Column(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = item.name,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.28f))
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth(item.progressFraction.coerceIn(0.06f, 1f))
                  .height(3.5.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(Color.White)
            )
          }
        }
      }
    }

    Spacer(Modifier.height(16.dp))

    Text(
      text = item.name,
      style =
        MaterialTheme.typography.titleLarge.copy(
          fontFamily = PlusJakartaDisplayFamily,
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
        ),
      color = Color.White,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 286.dp),
    )
    Spacer(Modifier.height(3.dp))
    Text(
      text = typeSubtitle,
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
      color = Color(0xFFA1A1AA),
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(Modifier.height(18.dp))

    // Compact dark matte menu card matching 118275.png
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = menuCardColor,
      border = BorderStroke(0.9.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 286.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          )
          .testTag("cw_context_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        val cwRemoveTint = if (colors.isDark) Color(0xFFF0646F) else colors.favoriteCoral
        RightIconMenuRow(
          label = "Go to details",
          icon = SolarIcons.Linear.InfoCircle,
          textColor = if (colors.isDark) Color.White else colors.textPrimary,
          iconTint = if (colors.isDark) Color.White else colors.textPrimary,
          testTag = "cw_menu_details",
          onClick = {
            onDismiss()
            onGoToDetails()
          },
        )
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        RightIconMenuRow(
          label = "Play manually",
          icon = SolarIcons.Bold.Play,
          textColor = if (colors.isDark) Color.White else colors.textPrimary,
          iconTint = if (colors.isDark) Color.White else colors.textPrimary,
          testTag = "cw_menu_play",
          onClick = {
            onDismiss()
            onPlayManually()
          },
        )
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        RightIconMenuRow(
          label = "Start from beginning",
          icon = SolarIcons.Linear.Replay,
          textColor = if (colors.isDark) Color.White else colors.textPrimary,
          iconTint = if (colors.isDark) Color.White else colors.textPrimary,
          testTag = "cw_menu_restart",
          onClick = {
            onDismiss()
            onStartFromBeginning()
          },
        )
        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        RightIconMenuRow(
          label = "Remove",
          icon = SolarIcons.Linear.Trash,
          textColor = cwRemoveTint,
          iconTint = cwRemoveTint,
          testTag = "cw_menu_remove",
          onClick = {
            onDismiss()
            onRemove()
          },
        )
      }
    }
  }
}

@Composable
private fun RightIconMenuRow(
  label: String,
  icon: ImageVector,
  textColor: Color,
  iconTint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 15.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style =
        MaterialTheme.typography.bodyLarge.copy(
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Medium,
        ),
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = iconTint,
      modifier = Modifier.size(20.dp),
    )
  }
}

private fun formatRemainingTimeLabel(item: ContinueWatchingItem): String? {
  val remMs = (item.durationMs - item.positionMs).coerceAtLeast(0L)
  if (item.durationMs <= 0L || remMs <= 0L) return null
  val totalMinutes = (remMs / 60_000L).coerceAtLeast(1L)
  val hours = totalMinutes / 60L
  val minutes = totalMinutes % 60L
  return if (hours > 0L) "${hours}h ${minutes}m left" else "${minutes}m left"
}

/**
 * Compact blurred popup shown when long-pressing any catalog row title
 * to switch that row between Normal Posters (2:3), Ranking (half-hidden numbers),
 * and Landscape Cards (16:9).
 */
@Composable
fun CatalogRowStyleDialog(
  rowTitle: String,
  currentStyle: CatalogRowStyle,
  onSelectStyle: (CatalogRowStyle) -> Unit,
  onDismiss: () -> Unit,
  isRowHidden: Boolean = false,
  onToggleRowHidden: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  CompactBlurredDialog(
    onDismiss = onDismiss,
    testTag = "catalog_row_style_dialog",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = rowTitle,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
            ),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (isRowHidden) "Hidden from Home" else "Row Orientation",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
          color = colors.textSecondary,
          maxLines = 1,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (onToggleRowHidden != null) {
          IconButton(
            onClick = onToggleRowHidden,
            modifier = Modifier.testTag("catalog_row_toggle_visibility"),
          ) {
            Icon(
              imageVector = if (isRowHidden) SolarIcons.Linear.EyeClosed else SolarIcons.Linear.Eye,
              contentDescription = if (isRowHidden) "Show row on Home" else "Hide row from Home",
              tint = if (isRowHidden) colors.textPrimary else colors.textSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = SolarIcons.Linear.Close,
            contentDescription = "Close",
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

    CatalogRowStyle.entries.forEach { style ->
      val selected = currentStyle == style
      val icon =
        when (style) {
          CatalogRowStyle.POSTERS -> SolarIcons.Linear.ViewCarousel
          CatalogRowStyle.RANKING -> SolarIcons.Linear.ListNumbered
          CatalogRowStyle.RANKING_HORIZONTAL -> SolarIcons.Linear.ListNumbered
          CatalogRowStyle.RANKING_2_VERTICAL -> SolarIcons.Linear.ListNumbered
          CatalogRowStyle.RANKING_2_HORIZONTAL -> SolarIcons.Linear.ListNumbered
          CatalogRowStyle.HORIZONTAL -> SolarIcons.Linear.ViewAgenda
          CatalogRowStyle.SPOTLIGHT -> SolarIcons.Linear.Tv
        }
      val subtitle =
        when (style) {
          CatalogRowStyle.POSTERS -> "2:3 vertical cards"
          CatalogRowStyle.RANKING -> "Solid side number · 3:4 cards"
          CatalogRowStyle.RANKING_HORIZONTAL -> "Solid side number · 16:9 cards"
          CatalogRowStyle.RANKING_2_VERTICAL -> "Front number · 3:4 cards"
          CatalogRowStyle.RANKING_2_HORIZONTAL -> "Front number · 16:9 cards"
          CatalogRowStyle.HORIZONTAL -> "16:9 landscape cards"
          CatalogRowStyle.SPOTLIGHT -> "Landscape · 1 full card at a time"
        }
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable {
              onSelectStyle(style)
              onDismiss()
            }
            .background(
              if (selected) {
                if (colors.isDark) Color.White.copy(alpha = 0.09f)
                else Color.Black.copy(alpha = 0.06f)
              } else Color.Transparent
            )
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("row_style_${style.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (selected) colors.textPrimary else colors.textSecondary,
          modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = style.label,
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = colors.textPrimary,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = colors.textSecondary,
          )
        }
        if (selected) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Selected",
            tint = colors.textPrimary,
            modifier = Modifier.size(17.dp),
          )
        }
      }
    }
  }
}

/**
 * Compact blurred popup shown when long-pressing the "Streaming Platforms" or
 * "Production Houses" section headers on Home to switch between Banner and Circle cards.
 */
@Composable
fun EntityHomeLayoutDialog(
  rowTitle: String,
  currentLayout: EntityHomeLayoutOption,
  onSelectLayout: (EntityHomeLayoutOption) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  CompactBlurredDialog(
    onDismiss = onDismiss,
    testTag = "entity_home_layout_dialog",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = rowTitle,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
            ),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Card Layout",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
          color = colors.textSecondary,
          maxLines = 1,
        )
      }
      IconButton(onClick = onDismiss) {
        Icon(
          imageVector = SolarIcons.Linear.Close,
          contentDescription = "Close",
          tint = colors.textSecondary,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

    EntityHomeLayoutOption.entries.forEach { layoutOption ->
      val selected = currentLayout == layoutOption
      val icon =
        when (layoutOption) {
          EntityHomeLayoutOption.BANNER -> SolarIcons.Linear.ViewAgenda
          EntityHomeLayoutOption.CIRCLE -> SolarIcons.Linear.Layers
        }
      val subtitle =
        when (layoutOption) {
          EntityHomeLayoutOption.BANNER -> "Wide landscape brand cards"
          EntityHomeLayoutOption.CIRCLE -> "Circular badges with titles"
        }
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable {
              onSelectLayout(layoutOption)
              onDismiss()
            }
            .background(
              if (selected) {
                if (colors.isDark) Color.White.copy(alpha = 0.09f)
                else Color.Black.copy(alpha = 0.06f)
              } else Color.Transparent
            )
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("entity_layout_${layoutOption.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (selected) colors.textPrimary else colors.textSecondary,
          modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = layoutOption.label,
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = colors.textPrimary,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = colors.textSecondary,
          )
        }
        if (selected) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Selected",
            tint = colors.textPrimary,
            modifier = Modifier.size(17.dp),
          )
        }
      }
    }
  }
}

private fun watchStatusIcon(status: WatchStatus): ImageVector =
  when (status) {
    WatchStatus.WATCHING -> SolarIcons.Linear.PlayCircle
    WatchStatus.REWATCHING -> SolarIcons.Linear.Replay
    WatchStatus.PLAN_TO_WATCH -> SolarIcons.Linear.ClockCircle
    WatchStatus.COMPLETED -> SolarIcons.Linear.CheckCircle
    WatchStatus.ON_HOLD -> SolarIcons.Linear.PauseCircle
    WatchStatus.DROPPED -> SolarIcons.Linear.CloseCircle
  }
