package com.example.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.media3.exoplayer.ExoPlayer
import com.example.ui.player.LiveTvVideoSurface
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.contrastingOnColor
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import com.example.data.addon.StremioAddonClient
import com.example.data.model.BarSurfaceStyle
import com.example.data.model.Channel
import com.example.data.model.NavBarStyle
import com.example.data.model.ViewLayoutMode
import com.example.ui.theme.NovaTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.isHdChannel
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue
import okhttp3.Dispatcher
import okhttp3.OkHttpClient

@androidx.compose.runtime.Composable
fun rememberSizedImageRequest(
  url: String?,
  widthPx: Int,
  heightPx: Int,
): coil.request.ImageRequest? {
  val context = androidx.compose.ui.platform.LocalContext.current
  return androidx.compose.runtime.remember(context, url, widthPx, heightPx) {
    val clean = url?.trim()
    if (clean.isNullOrEmpty()) null
    else {
      coil.request.ImageRequest.Builder(context)
        .data(clean)
        .size(widthPx.coerceAtLeast(64), heightPx.coerceAtLeast(64))
        .precision(coil.size.Precision.INEXACT)
        .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
        .diskCachePolicy(coil.request.CachePolicy.ENABLED)
        // Disable crossfade inside recycled feeds to cut alpha-blending allocations at 90Hz/120Hz.
        .crossfade(false)
        .build()
    }
  }
}

object NovaImageLoader {
  @Volatile private var instance: ImageLoader? = null

  fun get(context: Context): ImageLoader =
    instance
      ?: synchronized(this) {
        instance
          ?: ImageLoader.Builder(context.applicationContext)
            .components { add(SvgDecoder.Factory()) }
            .okHttpClient {
              val dispatcher =
                Dispatcher().apply {
                  maxRequests = 48
                  maxRequestsPerHost = 12
                }
              OkHttpClient.Builder()
                .dns(com.example.data.AppDns.dns)
                .dispatcher(dispatcher)
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                  val req =
                    chain
                      .request()
                      .newBuilder()
                      .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
                      .header(
                        "Accept",
                        "image/avif,image/webp,image/png,image/svg+xml,image/*,*/*;q=0.8",
                      )
                      .build()
                  chain.proceed(req)
                }
                .build()
                .also { ok ->
                  com.example.data.AppDns.registerResetHook("image_loader") {
                    ok.connectionPool.evictAll()
                  }
                }
            }
            .memoryCache {
              MemoryCache.Builder(context.applicationContext).maxSizePercent(0.25).build()
            }
            .diskCache {
              DiskCache.Builder()
                .directory(context.applicationContext.cacheDir.resolve("nova_logo_cache"))
                .maxSizeBytes(128L * 1024L * 1024L)
                .build()
            }
            .respectCacheHeaders(false)
            // Zero-copy GPU hardware bitmaps dramatically cut RAM copies & main-thread texture uploads.
            // Only pixel-sampling calls (VodTitleLogoOrText & CustomProgressBar) opt into software bitmaps.
            .allowHardware(true)
            .crossfade(false)
            .build()
            .also { instance = it }
      }

  fun getCacheSizeBytes(context: Context): Long {
    val appCtx = context.applicationContext
    return directorySizeBytes(appCtx.cacheDir) +
      (appCtx.externalCacheDir?.let { directorySizeBytes(it) } ?: 0L)
  }

  fun clearCache(context: Context): Long {
    val appCtx = context.applicationContext
    val beforeBytes = getCacheSizeBytes(appCtx)
    runCatching {
      get(appCtx).memoryCache?.clear()
      get(appCtx).diskCache?.clear()
    }
    deleteChildren(appCtx.cacheDir)
    appCtx.externalCacheDir?.let { deleteChildren(it) }
    return beforeBytes
  }

  private fun directorySizeBytes(dir: java.io.File?): Long {
    if (dir == null || !dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    var sum = 0L
    dir.listFiles()?.forEach { child ->
      sum += directorySizeBytes(child)
    }
    return sum
  }

  private fun deleteChildren(dir: java.io.File?) {
    if (dir == null || !dir.exists()) return
    dir.listFiles()?.forEach { child ->
      runCatching { child.deleteRecursively() }
    }
  }
}

/**
 * Normalizes diverse TV broadcaster logos onto a seamless rounded plate off the main thread
 * (cached by Coil) so opaque white JPEGs never show sharp corners inside a tinted border,
 * white transparent logos sit cleanly on dark slate, and dark logos sit cleanly on soft white.
 */
private class LogoNormalizeTransformation(
  private val targetWidth: Int,
  private val targetHeight: Int,
) : Transformation {
  override val cacheKey: String = "nova_logo_norm_${targetWidth}x${targetHeight}_v2"

  override suspend fun transform(input: Bitmap, size: Size): Bitmap {
    val src =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input.config == Bitmap.Config.HARDWARE) {
        input.copy(Bitmap.Config.ARGB_8888, false)
      } else {
        input
      }
    val w = src.width.coerceAtLeast(1)
    val h = src.height.coerceAtLeast(1)

    // Sample a small grid to detect corner background color and transparency / luminance
    var transparentCount = 0
    var lightCornerCount = 0
    var darkCornerCount = 0
    var opaqueLumSum = 0.0
    var opaqueCount = 0
    val cornerPoints =
      listOf(
        0 to 0,
        (w - 1) to 0,
        0 to (h - 1),
        (w - 1) to (h - 1),
      )
    var avgCornerR = 0
    var avgCornerG = 0
    var avgCornerB = 0
    var opaqueCorners = 0

    for ((cx, cy) in cornerPoints) {
      val px = src.getPixel(cx, cy)
      val a = (px ushr 24) and 0xFF
      if (a < 200) {
        transparentCount++
      } else {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        avgCornerR += r
        avgCornerG += g
        avgCornerB += b
        opaqueCorners++
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        if (lum >= 225.0) lightCornerCount++
        else if (lum <= 48.0) darkCornerCount++
      }
    }

    val stepX = (w / 10).coerceAtLeast(1)
    val stepY = (h / 10).coerceAtLeast(1)
    var y = stepY / 2
    while (y < h) {
      var x = stepX / 2
      while (x < w) {
        val px = src.getPixel(x, y)
        val a = (px ushr 24) and 0xFF
        if (a > 60) {
          val r = (px ushr 16) and 0xFF
          val g = (px ushr 8) and 0xFF
          val b = px and 0xFF
          opaqueLumSum += 0.299 * r + 0.587 * g + 0.114 * b
          opaqueCount++
        }
        x += stepX
      }
      y += stepY
    }

    val avgOpaqueLum = if (opaqueCount > 0) opaqueLumSum / opaqueCount else 128.0
    val plateColor =
      when {
        opaqueCorners >= 3 && lightCornerCount >= 3 -> android.graphics.Color.WHITE
        opaqueCorners >= 3 && darkCornerCount >= 3 ->
          android.graphics.Color.rgb(
            (avgCornerR / opaqueCorners).coerceIn(0, 255),
            (avgCornerG / opaqueCorners).coerceIn(0, 255),
            (avgCornerB / opaqueCorners).coerceIn(0, 255),
          )
        opaqueCorners >= 3 ->
          android.graphics.Color.rgb(
            (avgCornerR / opaqueCorners).coerceIn(0, 255),
            (avgCornerG / opaqueCorners).coerceIn(0, 255),
            (avgCornerB / opaqueCorners).coerceIn(0, 255),
          )
        transparentCount >= 2 && avgOpaqueLum >= 175.0 ->
          android.graphics.Color.rgb(24, 28, 36) // sleek dark slate for white transparent logos
        transparentCount >= 2 ->
          android.graphics.Color.WHITE // crisp pure white for dark/colored logos
        else -> android.graphics.Color.WHITE
      }

    val out = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(plateColor)

    val padX = if (opaqueCorners >= 3) targetWidth * 0.04f else targetWidth * 0.10f
    val padY = if (opaqueCorners >= 3) targetHeight * 0.04f else targetHeight * 0.12f
    val availW = (targetWidth - padX * 2f).coerceAtLeast(1f)
    val availH = (targetHeight - padY * 2f).coerceAtLeast(1f)
    val scale = minOf(availW / w.toFloat(), availH / h.toFloat())
    val drawW = w * scale
    val drawH = h * scale
    val left = (targetWidth - drawW) / 2f
    val top = (targetHeight - drawH) / 2f
    val destRect = RectF(left, top, left + drawW, top + drawH)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(src, null, destRect, paint)
    return out
  }
}

/**
 * Rectangular rounded-corner logo tile with seamless background fill, neutral border,
 * and lightweight AsyncImage rendering for smooth scrolling.
 */
@Composable
fun ChannelLogoBox(
  channel: Channel,
  modifier: Modifier = Modifier,
  width: Dp = 74.dp,
  height: Dp = 46.dp,
  cornerRadius: Dp = 12.dp,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val monogramPalette =
    remember {
      listOf(
        Color(0xFF1E3A8A) to Color(0xFF3B82F6),
        Color(0xFF581C87) to Color(0xFFA855F7),
        Color(0xFF7C2D12) to Color(0xFFF97316),
        Color(0xFF064E3B) to Color(0xFF10B981),
        Color(0xFF831843) to Color(0xFFEC4899),
        Color(0xFF1E293B) to Color(0xFF64748B),
      )
    }
  val pair = remember(channel.name) {
    monogramPalette[channel.name.hashCode().absoluteValue % monogramPalette.size]
  }
  val initials = remember(channel.name) {
    channel.name
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifBlank { "TV" }
  }

  val shape = RoundedCornerShape(cornerRadius)
  val borderColor =
    if (colors.isDark) Color.White.copy(alpha = 0.10f)
    else Color.Black.copy(alpha = 0.10f)

  Box(
    modifier =
      modifier
        .width(width)
        .height(height)
        .clip(shape)
        .background(if (colors.isDark) Color(0xFF18181B) else Color.White)
        .border(0.75.dp, borderColor, shape),
    contentAlignment = Alignment.Center,
  ) {
    MonogramFallback(initials, pair)
    val logoUrl = channel.logoUrl
    if (!logoUrl.isNullOrBlank()) {
      val request =
        remember(logoUrl) {
          ImageRequest.Builder(context)
            .data(logoUrl)
            .size(220, 140)
            .transformations(LogoNormalizeTransformation(220, 140))
            .crossfade(false)
            .build()
        }
      AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = "${channel.name} logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
private fun MonogramFallback(initials: String, colors: Pair<Color, Color>) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.linearGradient(listOf(colors.first, colors.second))),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = Color.White,
    )
  }
}

@Composable
fun ChannelNumberPill(
  number: Int,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = colors.surfaceElevated.copy(alpha = 0.96f),
    border = BorderStroke(0.75.dp, colors.buttonBorder),
  ) {
    Text(
      text = number.toString(),
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.9.sp,
          fontFeatureSettings = "tnum",
        ),
      color = colors.textPrimary,
      maxLines = 1,
      softWrap = false,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun HdFilterPill(
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val tintBg by
    animateColorAsState(
      targetValue =
        when {
          selected -> colors.accentBlue.copy(alpha = 0.36f)
          colors.isDark -> Color.White.copy(alpha = 0.14f)
          else -> Color.Black.copy(alpha = 0.08f)
        },
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "hdPillBg",
    )
  val fg = if (selected) (if (colors.isDark) Color.White else colors.textPrimary) else colors.textPrimary

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(32.dp)
        .clip(RoundedCornerShape(999.dp))
        .backdropBlurSurface(blurRadius = 26.dp)
        .background(tintBg)
        .clickable(onClick = onClick)
        .testTag("hd_filter_button"),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(
        imageVector = SolarIcons.Linear.HdBadge,
        contentDescription = "Filter HD channels",
        tint = fg,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = "HD",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = fg,
      )
    }
  }
}

@Composable
fun ListGridSegmentedToggle(
  mode: ViewLayoutMode,
  onModeChange: (ViewLayoutMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val containerTint =
    if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
  val activePillTint =
    if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f)

  Box(
    modifier =
      modifier
        .height(32.dp)
        .clip(RoundedCornerShape(999.dp))
        .backdropBlurSurface(blurRadius = 26.dp)
        .background(containerTint),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ViewLayoutMode.entries.forEach { option ->
        val selected = option == mode
        val bgColor by
          animateColorAsState(
            targetValue = if (selected) activePillTint else Color.Transparent,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "toggleBg",
          )
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .background(bgColor)
              .clickable { onModeChange(option) }
              .testTag("layout_toggle_${option.name.lowercase()}")
              .padding(horizontal = 9.dp, vertical = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (option == ViewLayoutMode.LIST) "List" else "Grid",
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) colors.textPrimary else colors.textSecondary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProviderChipRow(
  providers: List<String>,
  selectedProvider: String,
  onSelectProvider: (String) -> Unit,
  onLongPressProvider: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (providers.size <= 1) return
  val colors = NovaTheme.colors
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(providers, key = { "prov_$it" }) { provider ->
      val selected = provider == selectedProvider
      val canHide = provider != "All"
      val bgColor by
        animateColorAsState(
          targetValue = if (selected) colors.accentBlue else colors.surfaceCard,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "provBg",
        )
      val fgColor = if (selected) contrastingOnColor(colors.accentBlue) else colors.textSecondary
      val label = if (provider == "All") "All Sources" else provider

      Surface(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
              onClick = { onSelectProvider(provider) },
              onLongClick = if (canHide) ({ onLongPressProvider(provider) }) else null,
            )
            .testTag("provider_tab_${provider.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, if (selected) colors.accentBlue else colors.buttonBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Layers,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryChipRow(
  categories: List<String>,
  selectedCategory: String,
  totalChannelCount: Int,
  onSelectCategory: (String) -> Unit,
  onLongPressCategory: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(categories, key = { it }) { category ->
      val selected = category == selectedCategory
      val canHide = category !in setOf("All", "Favorites", "Recent")
      val bgColor by
        animateColorAsState(
          targetValue = if (selected) colors.pillActiveBg else colors.pillInactiveBg,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "chipBg",
        )
      val fgColor by
        animateColorAsState(
          targetValue = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
          label = "chipFg",
        )
      val label =
        if (category == "All") "All ($totalChannelCount)" else category

      Surface(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .combinedClickable(
              onClick = { onSelectCategory(category) },
              onLongClick = { if (canHide) onLongPressCategory(category) },
            )
            .testTag("category_chip_${category.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = if (selected) null else BorderStroke(0.9.dp, colors.buttonBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (category == "Favorites") {
            Icon(
              imageVector = if (selected) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
              contentDescription = null,
              tint = if (selected) colors.accentBlue else colors.textSecondary,
              modifier = Modifier.size(14.dp),
            )
          }
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fgColor,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeaturedRecentCard(
  channel: Channel,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier =
      modifier
        .width(250.dp)
        .height(148.dp)
        .clip(RoundedCornerShape(20.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("featured_channel_card_${channel.number}"),
    shape = RoundedCornerShape(20.dp),
    color = colors.surfaceCard,
    border =
      BorderStroke(
        width = if (isPlaying) 1.5.dp else 1.dp,
        color = if (isPlaying) colors.accentBlue else colors.hairline,
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        ChannelNumberPill(number = channel.number)
        ChannelLogoBox(
          channel = channel,
          width = 108.dp,
          height = 60.dp,
          cornerRadius = 14.dp,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = channel.name,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = formatChannelCategoryMeta(channel),
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Box(
              modifier = Modifier.size(5.dp).clip(CircleShape).background(colors.accentBlue)
            )
            Text(
              text = "Live",
              style = MaterialTheme.typography.labelSmall,
              color = colors.accentBlue,
            )
          }
        }
        if (channel.isFavorite) {
          Spacer(Modifier.width(6.dp))
          Icon(
            imageVector = SolarIcons.Bold.Star,
            contentDescription = "Starred",
            tint = colors.accentBlue,
            modifier = Modifier.size(14.dp).padding(bottom = 1.dp),
          )
        }
      }
    }
  }
}

private fun formatChannelCategoryMeta(channel: Channel): String {
  val sub = channel.subCategory.orEmpty().trim()
  val group = channel.originalGroup.ifBlank { channel.groupTitle }.trim()
  return when {
    sub.isBlank() -> group
    group.isBlank() -> sub
    sub.equals(group, ignoreCase = true) -> group
    else -> "$sub · $group"
  }
}

/**
 * Roomy, uncluttered Grid Card with big rectangular rounded-cornered logo on top-right
 * and channel number on top-left. Favorite & Hide are cleanly accessible via long-press popup.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridChannelCard(
  channel: Channel,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Surface(
    modifier =
      modifier
        .height(138.dp)
        .clip(RoundedCornerShape(18.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("grid_channel_card_${channel.number}"),
    shape = RoundedCornerShape(18.dp),
    color = colors.surfaceCard,
    border =
      BorderStroke(
        width = if (isPlaying) 1.5.dp else 1.dp,
        color = if (isPlaying) colors.accentBlue else colors.hairline,
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(11.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        ChannelNumberPill(number = channel.number)
        Spacer(Modifier.width(6.dp))
        ChannelLogoBox(
          channel = channel,
          width = 80.dp,
          height = 48.dp,
          cornerRadius = 11.dp,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = channel.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              buildString {
                append(formatChannelCategoryMeta(channel))
                if (!channel.providerTag.isNullOrBlank()) {
                  append(" · ${channel.providerTag}")
                }
              },
            style = MaterialTheme.typography.bodySmall,
            color = if (isPlaying) colors.accentBlue else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (channel.isFavorite) {
          Spacer(Modifier.width(4.dp))
          Icon(
            imageVector = SolarIcons.Bold.Star,
            contentDescription = "Starred",
            tint = colors.accentBlue,
            modifier = Modifier.size(14.dp).padding(bottom = 1.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListChannelRow(
  channel: Channel,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onLongClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val isHd = remember(channel.name) { channel.isHdChannel() }
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("list_channel_row_${channel.number}"),
    shape = RoundedCornerShape(18.dp),
    color = colors.surfaceCard,
    border =
      BorderStroke(
        width = if (isPlaying) 1.5.dp else 1.dp,
        color = if (isPlaying) colors.accentBlue else colors.hairline,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = channel.number.toString(),
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFeatureSettings = "tnum",
          ),
        color = if (isPlaying) colors.accentBlue else colors.textSecondary,
        modifier = Modifier.width(48.dp),
      )
      Box(
        modifier = Modifier.width(1.dp).height(26.dp).background(colors.hairline)
      )
      Spacer(Modifier.width(10.dp))
      ChannelLogoBox(
        channel = channel,
        width = 72.dp,
        height = 46.dp,
        cornerRadius = 11.dp,
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = channel.name,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isHd) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = colors.surfaceElevated,
              border = BorderStroke(0.75.dp, colors.buttonBorder),
            ) {
              Text(
                text = "HD",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
              )
            }
          }
        }
        Text(
          text =
            if (isPlaying) "Playing • ${channel.currentProgramTitle}"
            else if (!channel.providerTag.isNullOrBlank())
              "${formatChannelCategoryMeta(channel)} • ${channel.providerTag}"
            else "${formatChannelCategoryMeta(channel)} • ${channel.currentProgramTitle}",
          style = MaterialTheme.typography.bodySmall,
          color = if (isPlaying) colors.accentBlue else colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.testTag("fav_toggle_${channel.number}"),
      ) {
        Icon(
          imageVector =
            if (channel.isFavorite) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
          contentDescription = "Star ${channel.name}",
          tint = if (channel.isFavorite) colors.accentBlue else colors.textTertiary,
          modifier = Modifier.size(21.dp),
        )
      }
    }
  }
}

@Composable
fun ChannelQuickActionDialog(
  channel: Channel,
  onToggleFavorite: () -> Unit,
  onHideChannel: () -> Unit,
  onDismiss: () -> Unit,
  onPlayChannel: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  var showInfo by remember(channel.id) { mutableStateOf(false) }
  val menuCardColor = if (colors.isDark) Color(0xFF18181B) else Color(0xFFF6F6F8)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.hairline
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    // Centered elevated Live TV preview card
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF111114),
      border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
      shadowElevation = 26.dp,
      modifier =
        Modifier.widthIn(max = 280.dp)
          .fillMaxWidth()
          .clickable {
            if (onPlayChannel != null) {
              onDismiss()
              onPlayChannel()
            }
          },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFFF3B30).copy(alpha = 0.18f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Box(
                modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF453A))
              )
              Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFFF6961),
              )
            }
          }
          Text(
            text = "CH ${channel.number}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFFA1A1AA),
          )
        }
        ChannelLogoBox(channel = channel, width = 128.dp, height = 74.dp, cornerRadius = 14.dp)
      }
    }

    Spacer(Modifier.height(16.dp))

    Text(
      text = channel.name,
      style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
      color = Color.White,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 286.dp),
    )
    Spacer(Modifier.height(3.dp))
    Text(
      text = formatChannelCategoryMeta(channel),
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
      color = Color(0xFFA1A1AA),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(Modifier.height(18.dp))

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = menuCardColor,
      border = BorderStroke(0.9.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 286.dp)
          .fillMaxWidth()
          .testTag("channel_quick_action_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        if (onPlayChannel != null) {
          ChannelPopupActionRow(
            icon = SolarIcons.Bold.Play,
            label = "Play",
            tint = if (colors.isDark) Color.White else colors.textPrimary,
            testTag = "popup_play_channel",
            onClick = {
              onPlayChannel()
              onDismiss()
            },
          )
          androidx.compose.material3.HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
        }

        ChannelPopupActionRow(
          icon = if (channel.isFavorite) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
          label = if (channel.isFavorite) "Remove from Favorites" else "Add to Favorites",
          tint = if (colors.isDark) Color.White else colors.textPrimary,
          testTag = "popup_star_channel",
          onClick = {
            onToggleFavorite()
            onDismiss()
          },
        )
        androidx.compose.material3.HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

        ChannelPopupActionRow(
          icon = SolarIcons.Linear.InfoCircle,
          label = if (showInfo) "Hide Channel Info" else "Channel Info",
          tint = if (colors.isDark) Color.White else colors.textPrimary,
          testTag = "popup_channel_info",
          onClick = { showInfo = !showInfo },
        )

        AnimatedVisibility(
          visible = showInfo,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.24f else 0.04f))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = "Number: Ch ${channel.number} · ${channel.groupTitle}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
            )
            if (!channel.providerTag.isNullOrBlank()) {
              Text(
                text = "Provider: ${channel.providerTag}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
              )
            }
            if (channel.currentProgramTitle.isNotBlank()) {
              Text(
                text = "Now: ${channel.currentProgramTitle}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        androidx.compose.material3.HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

        ChannelPopupActionRow(
          icon = SolarIcons.Linear.EyeClosed,
          label = "Hide / Remove",
          tint = if (colors.isDark) Color(0xFFF0646F) else colors.favoriteCoral,
          testTag = "popup_hide_channel",
          onClick = {
            onHideChannel()
            onDismiss()
          },
        )
      }
    }
  }
}

@Composable
private fun ChannelPopupActionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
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
          fontSize = 15.sp,
          fontWeight = FontWeight.Medium,
        ),
      color = tint,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun ProviderQuickActionDialog(
  provider: String,
  onHideProvider: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
  CompactBlurredDialog(
    onDismiss = onDismiss,
    testTag = "provider_quick_action_dialog",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = provider,
          style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Source visibility",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
          color = colors.textSecondary,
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
    androidx.compose.material3.HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
    ChannelPopupActionRow(
      icon = SolarIcons.Linear.EyeClosed,
      label = "Hide Source Completely",
      tint = colors.favoriteCoral,
      testTag = "popup_hide_provider",
      onClick = {
        onHideProvider()
        onDismiss()
      },
    )
  }
}

@Composable
fun CategoryQuickActionDialog(
  category: String,
  onHideCategory: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline
  CompactBlurredDialog(
    onDismiss = onDismiss,
    testTag = "category_quick_action_dialog",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = category,
          style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Category visibility",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
          color = colors.textSecondary,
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
    androidx.compose.material3.HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
    ChannelPopupActionRow(
      icon = SolarIcons.Linear.EyeClosed,
      label = "Hide \"$category\" Category",
      tint = colors.favoriteCoral,
      testTag = "popup_hide_category",
      onClick = {
        onHideCategory()
        onDismiss()
      },
    )
  }
}

@Composable
fun FloatingMiniPlayer(
  channel: Channel,
  isPlaying: Boolean,
  isSeekable: Boolean,
  seekStepSeconds: Int,
  currentTimeMs: Long,
  surfaceStyle: BarSurfaceStyle = BarSurfaceStyle.TRANSPARENT_BLUR,
  isVod: Boolean = (channel.playlistId == -1L || channel.groupTitle == "VOD"),
  vodProgress: Float? = null,
  backdropUrl: String? = null,
  onTogglePlayPause: () -> Unit,
  onNextChannel: () -> Unit,
  onSeekBackward: () -> Unit,
  onSeekForward: () -> Unit,
  onExpand: () -> Unit,
  onEnterPip: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val progress =
    if (isVod) {
      (vodProgress ?: 0f).coerceIn(0f, 1f)
    } else if (channel.programEndMs > channel.programStartMs) {
      ((currentTimeMs - channel.programStartMs).toFloat() /
          (channel.programEndMs - channel.programStartMs).toFloat())
        .coerceIn(0.05f, 1f)
    } else {
      0.55f
    }

  var dragOffsetY by remember(channel.id) { mutableFloatStateOf(0f) }
  val animatedOffsetY by
    animateFloatAsState(
      targetValue = dragOffsetY,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "miniPlayerDragY",
    )

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
        .pointerInput(channel.id) {
          detectVerticalDragGestures(
            onDragEnd = {
              if (dragOffsetY > 110f) {
                onDismiss()
              }
              dragOffsetY = 0f
            },
            onDragCancel = { dragOffsetY = 0f },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              dragOffsetY = (dragOffsetY + dragAmount).coerceIn(0f, 220f)
            },
          )
        }
        .clip(RoundedCornerShape(22.dp))
        .clickable(onClick = onExpand)
        .testTag("floating_mini_player"),
    shape = RoundedCornerShape(22.dp),
    color = Color.Transparent,
    border = dockBarBorder(surfaceStyle, colors),
    shadowElevation =
      if (surfaceStyle == BarSurfaceStyle.SLIGHT_BLUR || surfaceStyle == BarSurfaceStyle.TRANSPARENT_BLUR) 0.dp
      else 10.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .backdropBlurSurface(blurRadius = dockBlurRadiusDp(surfaceStyle))
          .background(dockBarBrush(surfaceStyle, colors)),
    ) {
      // Subtle slide-down indicator handle
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(30.dp)
              .height(3.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(colors.textTertiary.copy(alpha = 0.5f))
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 3.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val resolvedPosterUrl =
          backdropUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: channel.logoUrl?.trim()?.takeIf { it.isNotBlank() }
        if (resolvedPosterUrl != null) {
          val context = LocalContext.current
          val imageLoader = remember(context) { NovaImageLoader.get(context) }
          Box(
            modifier =
              Modifier.width(76.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (colors.isDark) Color(0xFF1A1A20) else Color(0xFFE7E7EC))
                .border(
                  width = 0.6.dp,
                  color = colors.hairline,
                  shape = RoundedCornerShape(10.dp),
                ),
          ) {
            AsyncImage(
              model = resolvedPosterUrl,
              imageLoader = imageLoader,
              contentDescription = channel.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          ChannelLogoBox(channel = channel, width = 76.dp, height = 43.dp, cornerRadius = 10.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (!isVod && channel.number > 0) {
              Text(
                text = channel.number.toString(),
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontFeatureSettings = "tnum",
                  ),
                color = colors.accentBlue,
                maxLines = 1,
                softWrap = false,
              )
            }
            Text(
              text = channel.name,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = colors.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
          Text(
            text = channel.currentProgramTitle.ifBlank { if (isVod) "On Demand" else channel.groupTitle },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(4.dp))
        IconButton(
          onClick = onTogglePlayPause,
          modifier = Modifier.testTag("mini_player_play_pause"),
        ) {
          Icon(
            imageVector = if (isPlaying) SolarIcons.Bold.Pause else SolarIcons.Bold.Play,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = colors.textPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
        if (isVod) {
          IconButton(
            onClick = onSeekForward,
            modifier = Modifier.testTag("mini_player_forward"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.FastForward,
              contentDescription = "Forward ${seekStepSeconds}s",
              tint = colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
          }
        } else {
          IconButton(
            onClick = onNextChannel,
            modifier = Modifier.testTag("mini_player_next"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.SkipNext,
              contentDescription = "Next channel",
              tint = colors.textPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(2.5.dp),
        color = colors.accentBlue,
        trackColor = colors.hairline,
      )
    }
  }
}

@Composable
fun InAppFloatingPipPlayer(
  channel: Channel,
  exoPlayer: ExoPlayer,
  isPlaying: Boolean,
  isVod: Boolean = (channel.playlistId == -1L || channel.groupTitle == "VOD"),
  onTogglePlayPause: () -> Unit,
  onExpand: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  var offsetX by remember { mutableFloatStateOf(0f) }
  var offsetY by remember { mutableFloatStateOf(0f) }

  Surface(
    modifier =
      modifier
        .width(220.dp)
        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
        .pointerInput(channel.id) {
          detectDragGestures(
            onDragEnd = {
              if (offsetY > 140f) {
                onDismiss()
              }
            },
            onDrag = { change, dragAmount ->
              change.consume()
              offsetX = (offsetX + dragAmount.x).coerceIn(-380f, 40f)
              offsetY = (offsetY + dragAmount.y).coerceIn(-900f, 220f)
            },
          )
        }
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onExpand)
        .testTag("in_app_floating_pip"),
    shape = RoundedCornerShape(18.dp),
    color = Color.Black,
    border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.6f)),
    shadowElevation = 14.dp,
  ) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
      LiveTvVideoSurface(exoPlayer = exoPlayer, modifier = Modifier.fillMaxSize())
      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onDismiss) {
          Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Close mini video",
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        IconButton(onClick = onExpand) {
          Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Maximize,
              contentDescription = "Expand player",
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomCenter)
            .background(Color.Black.copy(alpha = 0.56f))
            .padding(start = 8.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isVod || channel.number <= 0) channel.name else "${channel.number} · ${channel.name}",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onTogglePlayPause) {
          Icon(
            imageVector = if (isPlaying) SolarIcons.Bold.Pause else SolarIcons.Bold.Play,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
fun FloatingBottomNavBar(
  currentTab: AppTab,
  tabs: List<AppTab> = AppTab.DEFAULT_BAR_TABS,
  showLabels: Boolean = true,
  surfaceStyle: BarSurfaceStyle = BarSurfaceStyle.TRANSPARENT_BLUR,
  navBarStyle: NavBarStyle = NavBarStyle.MODERN,
  onSelectTab: (AppTab) -> Unit,
  onMoreClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val effectiveTabs = if (tabs.isEmpty()) AppTab.DEFAULT_BAR_TABS else tabs.take(5)
  val tabCount = effectiveTabs.size
  val moreFallbackActive =
    currentTab in listOf(AppTab.LIBRARY, AppTab.DOWNLOADS, AppTab.SETTINGS) &&
      currentTab !in effectiveTabs &&
      AppTab.MORE in effectiveTabs

  val isStacked = navBarStyle == NavBarStyle.CLASSIC

  if (isStacked) {
    val stackedBg = if (colors.isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
    val inactiveTint =
      if (colors.isDark) Color.White.copy(alpha = 0.58f)
      else Color.Black.copy(alpha = 0.52f)
    Surface(
      modifier = modifier.fillMaxWidth().testTag("stacked_bottom_nav_bar"),
      color = stackedBg,
      shadowElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
      ) {
        HorizontalDivider(
          thickness = 0.75.dp,
          color =
            if (colors.isDark) Color.White.copy(alpha = 0.12f)
            else Color.Black.copy(alpha = 0.10f),
        )
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          effectiveTabs.forEach { tab ->
            val selected = tab == currentTab || (tab == AppTab.MORE && moreFallbackActive)
            val icon =
              when (tab) {
                AppTab.HOME -> if (selected) SolarIcons.Bold.Home else SolarIcons.Linear.Home
                AppTab.LIVE_TV -> if (selected) SolarIcons.Bold.Tv else SolarIcons.Linear.Tv
                AppTab.WATCH ->
                  if (selected) SolarIcons.Bold.ClapperboardOpen else SolarIcons.Linear.ClapperboardOpen
                AppTab.LIBRARY ->
                  if (selected) SolarIcons.Bold.Bookmark else SolarIcons.Linear.Bookmark
                AppTab.DOWNLOADS ->
                  if (selected) SolarIcons.Bold.Download else SolarIcons.Linear.Download
                AppTab.SETTINGS ->
                  if (selected) SolarIcons.Bold.Settings else SolarIcons.Linear.Settings
                AppTab.MORE -> if (selected) SolarIcons.Bold.Widget else SolarIcons.Linear.Widget
                AppTab.GUIDE ->
                  if (selected) SolarIcons.Bold.Calendar else SolarIcons.Linear.Calendar
                AppTab.SEARCH -> if (selected) SolarIcons.Bold.Search else SolarIcons.Linear.Search
              }
            val tint by
              animateColorAsState(
                targetValue = if (selected) colors.accentBlue else inactiveTint,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "stackedNavTint",
              )
            val localizedTabLabel = strings.tabLabel(tab)
            Column(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (tab == AppTab.MORE) onMoreClick() else onSelectTab(tab)
                  }
                  .padding(vertical = 6.dp)
                  .testTag("nav_tab_${tab.name.lowercase()}"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = icon,
                contentDescription = localizedTabLabel,
                tint = tint,
                modifier = Modifier.size(22.dp),
              )
              if (showLabels) {
                Text(
                  text = localizedTabLabel,
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.5.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                  color = tint,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
    return
  }

  val isClassic = false

  val capsuleBg =
    when (surfaceStyle) {
      BarSurfaceStyle.AMOLED ->
        if (colors.isDark) Color(0xF20A0A0C) else Color(0xF7FFFFFF)
      BarSurfaceStyle.GRADIENT ->
        if (colors.isDark) Color(0xEB111114) else Color(0xF5FFFFFF)
      BarSurfaceStyle.SLIGHT_BLUR, BarSurfaceStyle.TRANSPARENT_BLUR ->
        if (colors.isDark) Color(0xE0141418) else Color(0xF0F4F4F7)
    }

  val capsuleBorder =
    BorderStroke(
      width = 0.75.dp,
      color =
        if (colors.isDark) Color.White.copy(alpha = 0.12f)
        else Color.Black.copy(alpha = 0.08f),
    )

  val inactiveIconTint =
    if (colors.isDark) Color.White.copy(alpha = 0.80f)
    else colors.textPrimary.copy(alpha = 0.74f)

  val classicInactiveCircleBg =
    if (colors.isDark) Color.White.copy(alpha = 0.11f)
    else Color.Black.copy(alpha = 0.06f)

  val activePillFill = colors.pillActiveBg
  val activePillContentColor = colors.pillActiveFg

  val activePillWidth =
    when {
      tabCount >= 5 -> 82.dp
      tabCount == 4 -> 88.dp
      else -> 96.dp
    }
  val itemGap =
    when {
      tabCount >= 5 -> 2.dp
      tabCount == 4 -> 6.dp
      else -> 8.dp
    }

  val activeIndex =
    effectiveTabs
      .indexOfFirst { it == currentTab || (it == AppTab.MORE && moreFallbackActive) }
  val hasActiveTab = activeIndex >= 0
  val clampedActiveIndex = activeIndex.coerceAtLeast(0)

  val tabBounds = remember(effectiveTabs) { mutableStateMapOf<Int, Pair<Float, Float>>() }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFingerX by remember { mutableFloatStateOf(0f) }
  var scrubHoveredIdx by remember { mutableIntStateOf(clampedActiveIndex) }

  val latestActiveIdx by rememberUpdatedState(clampedActiveIndex)
  val latestOnSelectTab by rememberUpdatedState(onSelectTab)
  val latestOnMoreClick by rememberUpdatedState(onMoreClick)

  val highlightedIdx = if (isScrubbing) scrubHoveredIdx else activeIndex
  val targetBounds = tabBounds[highlightedIdx]
  val minX = tabBounds[0]?.first ?: 0f
  val lastBounds = tabBounds[effectiveTabs.lastIndex]
  val pillWidthPx = targetBounds?.second ?: with(density) { activePillWidth.toPx() }
  val maxX = ((lastBounds?.let { it.first + it.second } ?: pillWidthPx) - pillWidthPx).coerceAtLeast(minX)
  val targetPillX =
    if (isScrubbing && tabBounds.size >= effectiveTabs.size) {
      (scrubFingerX - pillWidthPx / 2f).coerceIn(minX, maxX)
    } else {
      targetBounds?.first ?: 0f
    }

  val animatedPillX by
    animateFloatAsState(
      targetValue = targetPillX,
      animationSpec =
        if (isScrubbing) spring(stiffness = Spring.StiffnessHigh)
        else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
      label = "floatingNavPillX",
    )
  val animatedPillW by
    animateFloatAsState(
      targetValue = pillWidthPx,
      animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
      label = "floatingNavPillW",
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = Color.Transparent,
      border = capsuleBorder,
      shadowElevation =
        if (isClassic && (surfaceStyle == BarSurfaceStyle.SLIGHT_BLUR || surfaceStyle == BarSurfaceStyle.TRANSPARENT_BLUR)) {
          0.dp
        } else if (colors.isDark) {
          12.dp
        } else {
          10.dp
        },
    ) {
      Box(
        modifier =
          Modifier.backdropBlurSurface(blurRadius = dockBlurRadiusDp(surfaceStyle))
            .let { base ->
              if (isClassic) base.background(dockBarBrush(surfaceStyle, colors))
              else base.background(capsuleBg)
            }
            .pointerInput(effectiveTabs) {
              if (effectiveTabs.size <= 1) return@pointerInput
              val rowPadPx = with(density) { 8.dp.toPx() }
              detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                  isScrubbing = true
                  val startX = (startOffset.x - rowPadPx).coerceAtLeast(0f)
                  scrubFingerX = startX
                  scrubHoveredIdx =
                    tabBounds.entries
                      .minByOrNull { (_, bounds) ->
                        val center = bounds.first + bounds.second / 2f
                        kotlin.math.abs(center - startX)
                      }
                      ?.key ?: latestActiveIdx
                },
                onDragEnd = {
                  val targetTab = effectiveTabs.getOrNull(scrubHoveredIdx)
                  isScrubbing = false
                  if (targetTab != null) {
                    if (targetTab == AppTab.MORE) {
                      latestOnMoreClick()
                    } else if (scrubHoveredIdx != latestActiveIdx) {
                      latestOnSelectTab(targetTab)
                    }
                  }
                },
                onDragCancel = {
                  isScrubbing = false
                  scrubHoveredIdx = latestActiveIdx
                },
                onHorizontalDrag = { change, _ ->
                  change.consume()
                  val currentX = (change.position.x - rowPadPx).coerceAtLeast(0f)
                  scrubFingerX = currentX
                  val nearestIdx =
                    tabBounds.entries
                      .minByOrNull { (_, bounds) ->
                        val center = bounds.first + bounds.second / 2f
                        kotlin.math.abs(center - currentX)
                      }
                      ?.key ?: latestActiveIdx
                  if (nearestIdx != scrubHoveredIdx) {
                    scrubHoveredIdx = nearestIdx
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                },
              )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        if ((hasActiveTab || isScrubbing) && tabBounds.isNotEmpty() && targetBounds != null && animatedPillW > 0f) {
          Box(
            modifier =
              Modifier.offset { IntOffset(animatedPillX.roundToInt(), 0) }
                .width(with(density) { animatedPillW.toDp() })
                .height(44.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(activePillFill)
          )
        }

        Row(
          modifier =
            Modifier.animateContentSize(
              animationSpec =
                spring(
                  dampingRatio = 0.85f,
                  stiffness = Spring.StiffnessMediumLow,
                )
            ),
          horizontalArrangement = Arrangement.spacedBy(itemGap),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          effectiveTabs.forEachIndexed { idx, tab ->
            val selected = idx == highlightedIdx
            val icon =
              when (tab) {
                AppTab.HOME -> if (selected) SolarIcons.Bold.Home else SolarIcons.Linear.Home
                AppTab.LIVE_TV -> if (selected) SolarIcons.Bold.Tv else SolarIcons.Linear.Tv
                AppTab.WATCH ->
                  if (selected) SolarIcons.Bold.ClapperboardOpen else SolarIcons.Linear.ClapperboardOpen
                AppTab.LIBRARY ->
                  if (selected) SolarIcons.Bold.Bookmark else SolarIcons.Linear.Bookmark
                AppTab.DOWNLOADS ->
                  if (selected) SolarIcons.Bold.Download else SolarIcons.Linear.Download
                AppTab.SETTINGS ->
                  if (selected) SolarIcons.Bold.Settings else SolarIcons.Linear.Settings
                AppTab.MORE -> if (selected) SolarIcons.Bold.Widget else SolarIcons.Linear.Widget
                AppTab.GUIDE ->
                  if (selected) SolarIcons.Bold.Calendar else SolarIcons.Linear.Calendar
                AppTab.SEARCH -> if (selected) SolarIcons.Bold.Search else SolarIcons.Linear.Search
              }

            val inactiveBg by
              animateColorAsState(
                targetValue =
                  when {
                    selected -> Color.Transparent
                    isClassic -> classicInactiveCircleBg
                    else -> Color.Transparent
                  },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "floatingPillBg",
              )
            val contentTint by
              animateColorAsState(
                targetValue = if (selected) activePillContentColor else inactiveIconTint,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "floatingPillTint",
              )

            val clickAction = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (tab == AppTab.MORE) onMoreClick() else onSelectTab(tab)
            }

            val itemWidth =
              when {
                selected && !isClassic -> activePillWidth
                selected && showLabels -> activePillWidth
                else -> 48.dp
              }

            Box(
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  tabBounds[idx] = coords.positionInParent().x to coords.size.width.toFloat()
                }
                  .minimumInteractiveComponentSize()
                  .width(itemWidth)
                  .height(44.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(inactiveBg)
                  .clickable(onClick = clickAction)
                  .testTag("nav_tab_${tab.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              val localizedTabLabel = strings.tabLabel(tab)
              if (selected && showLabels) {
                Row(
                  modifier = Modifier.padding(horizontal = if (tabCount >= 5) 6.dp else 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement =
                    Arrangement.spacedBy(
                      if (tabCount >= 5) 4.dp else 5.dp,
                      Alignment.CenterHorizontally,
                    ),
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = localizedTabLabel,
                    tint = contentTint,
                    modifier = Modifier.size(if (tabCount >= 5) 17.dp else 18.dp),
                  )
                  Text(
                    text = localizedTabLabel,
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (tabCount >= 5) 11.sp else 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                      ),
                    color = contentTint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              } else {
                Icon(
                  imageVector = icon,
                  contentDescription = localizedTabLabel,
                  tint = contentTint,
                  modifier = Modifier.size(if (selected) 21.dp else 22.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
