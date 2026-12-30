package com.example.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.model.ProfileAvatarFrame
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProfileCoverStyle
import com.example.data.model.ProfileNameEffect
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaUserProfile
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.PlusJakartaDisplayFamily
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalUserProfile = staticCompositionLocalOf<VistaUserProfile?> { null }

@Composable
fun ProfileCoverBackdrop(
  coverStyle: ProfileCoverStyle,
  accentColorHex: Long,
  modifier: Modifier = Modifier,
  cardBaseColor: Color = Color(0xFF141418),
  animateGradient: Boolean = true,
) {
  val accent = Color(accentColorHex)
  val startColor =
    if (coverStyle == ProfileCoverStyle.COLOR) accent.copy(alpha = 0.78f)
    else Color(coverStyle.startHex)
  val midColor =
    if (coverStyle == ProfileCoverStyle.COLOR) {
      Color(
        red = (accent.red * 0.45f).coerceIn(0f, 1f),
        green = (accent.green * 0.45f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.62f).coerceIn(0f, 1f),
      )
    } else {
      Color(coverStyle.midHex)
    }

  val drift =
    if (animateGradient) {
      val transition = rememberInfiniteTransition(label = "profile_cover_live_gradient")
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "cover_orb_drift",
      ).value
    } else {
      0.5f
    }

  Box(modifier = modifier.background(cardBaseColor)) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush =
          Brush.linearGradient(
            0.0f to startColor.copy(alpha = 0.72f),
            0.55f to midColor.copy(alpha = 0.48f),
            1.0f to cardBaseColor,
            start = Offset(0f, 0f),
            end = Offset(size.width * 0.4f, size.height),
          )
      )
      val orbOneCenter =
        Offset(
          x = size.width * (0.20f + 0.14f * drift),
          y = size.height * (0.16f + 0.10f * (1f - drift)),
        )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(startColor.copy(alpha = 0.62f), Color.Transparent),
            center = orbOneCenter,
            radius = size.maxDimension * 0.74f,
          ),
        radius = size.maxDimension * 0.74f,
        center = orbOneCenter,
      )
      val orbTwoCenter =
        Offset(
          x = size.width * (0.82f - 0.16f * drift),
          y = size.height * (0.22f + 0.12f * drift),
        )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(midColor.copy(alpha = 0.56f), Color.Transparent),
            center = orbTwoCenter,
            radius = size.maxDimension * 0.68f,
          ),
        radius = size.maxDimension * 0.68f,
        center = orbTwoCenter,
      )
    }
    // Smooth seamless dissolve into card surface with zero hard cut-off line
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Black.copy(alpha = 0.08f),
              0.42f to cardBaseColor.copy(alpha = 0.36f),
              0.76f to cardBaseColor.copy(alpha = 0.78f),
              1.0f to cardBaseColor,
            )
          )
    )
  }
}

@Composable
fun ProfileAvatarWithFrame(
  profile: VistaUserProfile,
  size: Dp,
  modifier: Modifier = Modifier,
  animateFrames: Boolean = true,
  showFrame: Boolean = true,
) {
  val frame = if (showFrame) profile.avatarFrame else ProfileAvatarFrame.NONE
  val needsAnimation = animateFrames && frame != ProfileAvatarFrame.NONE
  val infiniteTransition =
    if (needsAnimation) rememberInfiniteTransition(label = "profile_avatar_frame") else null
  val rotationDeg =
    if (infiniteTransition != null) {
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "frame_rotation",
      ).value
    } else {
      0f
    }
  val pulse =
    if (infiniteTransition != null) {
      infiniteTransition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "frame_pulse",
      ).value
    } else {
      1f
    }

  val frameInset = if (frame == ProfileAvatarFrame.NONE) 0.dp else (size * 0.11f).coerceAtLeast(3.dp)
  val innerSize = (size - frameInset * 2).coerceAtLeast(16.dp)
  val accentColor = Color(profile.accentColorHex)

  Box(
    modifier = modifier.size(size),
    contentAlignment = Alignment.Center,
  ) {
    if (frame != ProfileAvatarFrame.NONE) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = (this.size.minDimension * 0.082f).coerceIn(2.2f, 8.2f)
        val ringRadius = (this.size.minDimension - strokePx) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        when (frame) {
          ProfileAvatarFrame.NONE -> Unit
          ProfileAvatarFrame.HALO -> {
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      accentColor.copy(alpha = 0.46f * pulse),
                      Color.White.copy(alpha = 0.20f * pulse),
                      Color.Transparent,
                    ),
                  center = center,
                  radius = this.size.minDimension / 2f,
                ),
              radius = this.size.minDimension / 2f,
              center = center,
            )
            drawCircle(
              color = Color.White.copy(alpha = 0.92f),
              radius = ringRadius,
              center = center,
              style = Stroke(width = strokePx),
            )
          }
          ProfileAvatarFrame.ORBIT -> {
            drawCircle(
              color = accentColor.copy(alpha = 0.42f),
              radius = ringRadius,
              center = center,
              style = Stroke(width = strokePx * 0.75f),
            )
            rotate(degrees = rotationDeg, pivot = center) {
              drawArc(
                brush =
                  Brush.sweepGradient(
                    listOf(Color.Transparent, accentColor, Color.White, Color.Transparent)
                  ),
                startAngle = 0f,
                sweepAngle = 215f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
              )
            }
            val angleRad = (rotationDeg * PI / 180.0).toFloat()
            val dotPos =
              Offset(
                x = center.x + cos(angleRad) * ringRadius,
                y = center.y + sin(angleRad) * ringRadius,
              )
            drawCircle(color = Color.White, radius = strokePx * 0.85f, center = dotPos)
          }
          ProfileAvatarFrame.ECLIPSE -> {
            rotate(degrees = rotationDeg * 0.65f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFF18181B),
                      Color(0xFFF59E0B),
                      Color(0xFFFFFFFF),
                      Color(0xFF7C3AED),
                      Color(0xFF18181B),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx * (0.95f + 0.15f * pulse)),
              )
            }
          }
          ProfileAvatarFrame.AURORA -> {
            rotate(degrees = rotationDeg, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFF10B981),
                      Color(0xFF06B6D4),
                      Color(0xFF8B5CF6),
                      Color(0xFFEC4899),
                      Color(0xFF10B981),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.RAINBOW -> {
            rotate(degrees = rotationDeg, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFFEF4444),
                      Color(0xFFF59E0B),
                      Color(0xFF22C55E),
                      Color(0xFF3B82F6),
                      Color(0xFFA855F7),
                      Color(0xFFEC4899),
                      Color(0xFFEF4444),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.GOLD -> {
            rotate(degrees = rotationDeg * 0.6f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFF92400E),
                      Color(0xFFFDE68A),
                      Color(0xFFF59E0B),
                      Color(0xFFFEF3C7),
                      Color(0xFF92400E),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.CROWN -> {
            drawCircle(
              brush =
                Brush.sweepGradient(
                  listOf(
                    Color(0xFFF59E0B),
                    Color(0xFFFDE047),
                    Color(0xFFD97706),
                    Color(0xFFFEF08A),
                    Color(0xFFF59E0B),
                  )
                ),
              radius = ringRadius,
              center = center,
              style = Stroke(width = strokePx),
            )
            // Subtle crown jewel highlights at top arc
            for (deg in listOf(-120f, -90f, -60f)) {
              val rad = (deg * PI / 180.0).toFloat()
              val pt = Offset(center.x + cos(rad) * ringRadius, center.y + sin(rad) * ringRadius)
              drawCircle(
                color = if (deg == -90f) Color(0xFFFEF08A) else Color(0xFFF59E0B),
                radius = strokePx * if (deg == -90f) 0.9f else 0.65f,
                center = pt,
              )
            }
          }
          ProfileAvatarFrame.NEON -> {
            drawCircle(
              color = Color(0xFF22D3EE).copy(alpha = 0.32f * pulse),
              radius = this.size.minDimension / 2f,
              center = center,
              style = Stroke(width = strokePx * 1.85f),
            )
            rotate(degrees = rotationDeg, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFF00F5D4),
                      Color(0xFF00BBF9),
                      Color(0xFF9B5DE5),
                      Color(0xFFF15BB5),
                      Color(0xFF00F5D4),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.FROST -> {
            rotate(degrees = rotationDeg * 0.4f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFFBAE6FD),
                      Color(0xFFFFFFFF),
                      Color(0xFF38BDF8),
                      Color(0xFFE0F2FE),
                      Color(0xFFBAE6FD),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.CRYSTAL -> {
            rotate(degrees = -rotationDeg * 0.5f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFFC084FC),
                      Color(0xFF38BDF8),
                      Color(0xFFF472B6),
                      Color(0xFFE0E7FF),
                      Color(0xFFC084FC),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.WAVES -> {
            rotate(degrees = rotationDeg * 0.7f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFF0284C7),
                      Color(0xFF2DD4BF),
                      Color(0xFF38BDF8),
                      Color(0xFF0F766E),
                      Color(0xFF0284C7),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
              )
            }
          }
          ProfileAvatarFrame.MOON -> {
            drawCircle(
              color = Color(0xFFCBD5E1).copy(alpha = 0.28f),
              radius = ringRadius,
              center = center,
              style = Stroke(width = strokePx * 0.75f),
            )
            rotate(degrees = rotationDeg * 0.35f, pivot = center) {
              drawArc(
                brush =
                  Brush.sweepGradient(
                    listOf(Color.Transparent, Color(0xFFE2E8F0), Color(0xFF94A3B8), Color.Transparent)
                  ),
                startAngle = 210f,
                sweepAngle = 150f,
                useCenter = false,
                style = Stroke(width = strokePx * 1.05f, cap = StrokeCap.Round),
              )
            }
          }
          ProfileAvatarFrame.STARS -> {
            drawCircle(
              color = accentColor.copy(alpha = 0.35f),
              radius = ringRadius,
              center = center,
              style = Stroke(width = strokePx * 0.7f),
            )
            for (i in 0 until 6) {
              val deg = rotationDeg * 0.5f + i * 60f
              val rad = (deg * PI / 180.0).toFloat()
              val starCenter =
                Offset(center.x + cos(rad) * ringRadius, center.y + sin(rad) * ringRadius)
              val r = strokePx * (0.7f + 0.35f * if (i % 2 == 0) pulse else (1.68f - pulse))
              val path =
                Path().apply {
                  moveTo(starCenter.x, starCenter.y - r)
                  lineTo(starCenter.x + r * 0.35f, starCenter.y - r * 0.35f)
                  lineTo(starCenter.x + r, starCenter.y)
                  lineTo(starCenter.x + r * 0.35f, starCenter.y + r * 0.35f)
                  lineTo(starCenter.x, starCenter.y + r)
                  lineTo(starCenter.x - r * 0.35f, starCenter.y + r * 0.35f)
                  lineTo(starCenter.x - r, starCenter.y)
                  lineTo(starCenter.x - r * 0.35f, starCenter.y - r * 0.35f)
                  close()
                }
              drawPath(path = path, color = if (i % 2 == 0) Color.White else Color(0xFFFDE68A))
            }
          }
          ProfileAvatarFrame.FLAMES -> {
            rotate(degrees = -rotationDeg * 1.2f, pivot = center) {
              drawCircle(
                brush =
                  Brush.sweepGradient(
                    listOf(
                      Color(0xFFDC2626),
                      Color(0xFFF97316),
                      Color(0xFFFACC15),
                      Color(0xFFEA580C),
                      Color(0xFFDC2626),
                    )
                  ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx * (0.95f + 0.15f * pulse)),
              )
            }
          }
        }
      }
    }

    Box(
      modifier =
        Modifier.size(innerSize)
          .clip(CircleShape)
          .background(Color(0xFF18181B)),
      contentAlignment = Alignment.Center,
    ) {
      val safePhotoPath = profile.photoPath?.takeIf { it.isNotBlank() }
      val hasPhotoFile =
        profile.avatarType == ProfileAvatarType.PHOTO &&
          safePhotoPath != null &&
          remember(safePhotoPath) { File(safePhotoPath).exists() }

      when {
        hasPhotoFile -> {
          ProfileLocalPhotoView(
            filePath = safePhotoPath!!,
            fallbackInitial = profile.initialLetter(),
            accentColor = accentColor,
            modifier = Modifier.fillMaxSize(),
          )
        }
        profile.avatarType == ProfileAvatarType.PRESET -> {
          val preset = ProfilePresetAvatar.fromId(profile.presetAvatarId)
          PresetAvatarBadge(
            preset = preset,
            size = innerSize,
          )
        }
        else -> {
          InitialAvatarBadge(
            initial = profile.initialLetter(),
            accentColor = accentColor,
            size = innerSize,
          )
        }
      }
    }
  }
}

@Composable
fun InitialAvatarBadge(
  initial: String,
  accentColor: Color,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val fontSize = (size.value * 0.44f).coerceIn(12f, 34f).sp
  val darkerStop =
    Color(
      red = (accentColor.red * 0.55f).coerceIn(0f, 1f),
      green = (accentColor.green * 0.55f).coerceIn(0f, 1f),
      blue = (accentColor.blue * 0.55f).coerceIn(0f, 1f),
    )
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(accentColor, darkerStop),
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial.ifBlank { "V" },
      style =
        MaterialTheme.typography.titleLarge.copy(
          fontFamily = PlusJakartaDisplayFamily,
          fontSize = fontSize,
          fontWeight = FontWeight.Bold,
        ),
      color =
        if (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f > 0.72f) {
          Color(0xFF0A0A0C)
        } else {
          Color.White
        },
    )
  }
}

@Composable
fun PresetAvatarBadge(
  preset: ProfilePresetAvatar,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val fontSize = (size.value * 0.46f).coerceIn(12f, 36f).sp
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(Color(preset.startHex), Color(preset.endHex)),
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
            center = Offset(this.size.width * 0.28f, this.size.height * 0.22f),
            radius = this.size.minDimension * 0.55f,
          ),
        radius = this.size.minDimension * 0.55f,
        center = Offset(this.size.width * 0.28f, this.size.height * 0.22f),
      )
    }
    Text(
      text = preset.glyph,
      fontSize = fontSize,
      fontWeight = FontWeight.Bold,
      color = Color.White,
    )
  }
}

@Composable
private fun ProfileLocalPhotoView(
  filePath: String,
  fallbackInitial: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isGif = filePath.endsWith(".gif", ignoreCase = true)
  if (isGif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
    val drawable =
      remember(filePath) {
        runCatching {
          val source = ImageDecoder.createSource(File(filePath))
          ImageDecoder.decodeDrawable(source)
        }.getOrNull()
      }
    if (drawable != null) {
      DisposableEffect(drawable) {
        if (drawable is AnimatedImageDrawable) {
          drawable.start()
        }
        onDispose {
          if (drawable is AnimatedImageDrawable) {
            drawable.stop()
          }
        }
      }
      AndroidView(
        factory = { ctx ->
          ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageDrawable(drawable)
          }
        },
        update = { view ->
          if (view.drawable !== drawable) {
            view.setImageDrawable(drawable)
          }
        },
        modifier = modifier,
      )
      return
    }
  }

  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    InitialAvatarBadge(initial = fallbackInitial, accentColor = accentColor, size = 48.dp)
    AsyncImage(
      model = File(filePath),
      imageLoader = imageLoader,
      contentDescription = "Profile photo",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
fun ProfileStyledNameText(
  text: String,
  effect: ProfileNameEffect,
  accentColorHex: Long,
  fontSize: TextUnit = 20.sp,
  fontWeight: FontWeight = FontWeight.Bold,
  maxLines: Int = 1,
  textAlign: TextAlign = TextAlign.Start,
  modifier: Modifier = Modifier,
) {
  val accent = Color(accentColorHex)
  val baseStyle =
    TextStyle(
      fontFamily = PlusJakartaDisplayFamily,
      fontSize = fontSize,
      fontWeight = fontWeight,
      letterSpacing = (-0.3).sp,
    )

  val resolvedStyle =
    when (effect) {
      ProfileNameEffect.SOLID -> baseStyle.copy(color = Color.White)
      ProfileNameEffect.GRADIENT -> {
        val lightAccent =
          Color(
            red = (accent.red + 0.35f).coerceIn(0f, 1f),
            green = (accent.green + 0.35f).coerceIn(0f, 1f),
            blue = (accent.blue + 0.35f).coerceIn(0f, 1f),
          )
        baseStyle.copy(
          brush = Brush.horizontalGradient(listOf(Color.White, lightAccent, accent))
        )
      }
      ProfileNameEffect.BRIGHTNESS ->
        baseStyle.copy(
          color = Color.White,
          shadow = Shadow(color = Color.White.copy(alpha = 0.72f), offset = Offset.Zero, blurRadius = 20f),
        )
      ProfileNameEffect.GLOW ->
        baseStyle.copy(
          color = Color.White,
          shadow = Shadow(color = accent.copy(alpha = 0.92f), offset = Offset.Zero, blurRadius = 18f),
        )
      ProfileNameEffect.AURORA -> {
        val transition = rememberInfiniteTransition(label = "aurora_name_text")
        val shift by transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 3200, easing = LinearEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "aurora_shift",
        )
        val c1 = if (shift < 0.5f) Color(0xFF34D399) else Color(0xFF38BDF8)
        val c2 = if (shift < 0.5f) Color(0xFF60A5FA) else Color(0xFFA78BFA)
        val c3 = if (shift < 0.5f) Color(0xFFF472B6) else Color(0xFF2DD4BF)
        baseStyle.copy(
          brush = Brush.horizontalGradient(listOf(c1, c2, c3, Color.White))
        )
      }
    }

  Text(
    text = text,
    style = resolvedStyle,
    maxLines = maxLines,
    textAlign = textAlign,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}

@Composable
fun ProfilePreviewCard(
  profile: VistaUserProfile,
  subtitle: String,
  modifier: Modifier = Modifier,
  showCoverGlow: Boolean = true,
) {
  val lang = profile.languageOption()
  val cardSurface = Color(0xFF141418)
  Surface(
    shape = RoundedCornerShape(26.dp),
    color = cardSurface,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
    modifier = modifier.fillMaxWidth().testTag("profile_preview_card"),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      if (showCoverGlow) {
        ProfileCoverBackdrop(
          coverStyle = profile.coverStyle,
          accentColorHex = profile.accentColorHex,
          cardBaseColor = cardSurface,
          modifier = Modifier.matchParentSize(),
        )
      }

      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.36f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
      ) {
        Text(
          text = lang.nativeName,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.88f),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ProfileAvatarWithFrame(
          profile = profile,
          size = 76.dp,
          animateFrames = true,
        )

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          ProfileStyledNameText(
            text = profile.displayName(),
            effect = profile.nameEffect,
            accentColorHex = profile.accentColorHex,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.68f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileCustomizationControls(
  profile: VistaUserProfile,
  onUpdate: (VistaUserProfile) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalVistaStrings.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(22.dp),
  ) {
    // 4-Column Frame Grid matching Apple / RE:OTAKU aesthetic
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.frameLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfileAvatarFrame.entries.chunked(4).forEach { rowFrames ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowFrames.forEach { frame ->
              val selected = profile.avatarFrame == frame
              Surface(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onUpdate(profile.copy(avatarFrame = frame)) }
                    .testTag("profile_frame_${frame.name.lowercase()}"),
                shape = RoundedCornerShape(16.dp),
                color = if (selected) Color(0xFF23232B) else Color(0xFF18181B),
                border =
                  BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                  ),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  ProfileAvatarWithFrame(
                    profile = profile.copy(avatarFrame = frame),
                    size = 40.dp,
                    animateFrames = selected,
                  )
                  Text(
                    text = frame.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 11.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) Color.White else Color(0xFFA1A1AA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            repeat(4 - rowFrames.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    // Color swatch grid
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.colorLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ProfileCatalogs.colorSwatches.forEach { hex ->
          val selected = profile.accentColorHex == hex
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable { onUpdate(profile.copy(accentColorHex = hex)) }
                .testTag("profile_color_${hex.toString(16)}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .then(
                    if (selected) {
                      Modifier.border(2.5.dp, Color.White, CircleShape)
                    } else {
                      Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    }
                  ),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = SolarIcons.Linear.Check,
                  contentDescription = "Selected color",
                  tint = if (hex == 0xFFE4E4E7L) Color(0xFF0A0A0C) else Color.White,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }

    // Name Effect selector grid
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.nameEffectLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfileNameEffect.entries.chunked(3).forEach { rowEffects ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowEffects.forEach { effect ->
              val selected = profile.nameEffect == effect
              Surface(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onUpdate(profile.copy(nameEffect = effect)) }
                    .testTag("profile_name_effect_${effect.name.lowercase()}"),
                shape = RoundedCornerShape(16.dp),
                color = if (selected) Color(0xFF23232B) else Color(0xFF18181B),
                border =
                  BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                  ),
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  ProfileStyledNameText(
                    text = "Aa",
                    effect = effect,
                    accentColorHex = profile.accentColorHex,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = effect.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else Color(0xFFA1A1AA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            repeat(3 - rowEffects.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    // 2-Column Live Gradient Cover Cards
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.coverLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileCoverStyle.entries.chunked(2).forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            pair.forEach { cover ->
              val selected = profile.coverStyle == cover
              Surface(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onUpdate(profile.copy(coverStyle = cover)) }
                    .testTag("profile_cover_${cover.name.lowercase()}"),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF18181B),
                border =
                  BorderStroke(
                    width = if (selected) 1.6.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                  ),
              ) {
                Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                  ProfileCoverBackdrop(
                    coverStyle = cover,
                    accentColorHex = profile.accentColorHex,
                    cardBaseColor = Color(0xFF16161B),
                    animateGradient = selected,
                    modifier = Modifier.matchParentSize(),
                  )
                  Row(
                    modifier =
                      Modifier.align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = cover.label,
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                      ),
                      color = Color.White,
                    )
                    if (selected) {
                      Icon(
                        imageVector = SolarIcons.Bold.CheckCircle,
                        contentDescription = "Selected cover",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
            repeat(2 - pair.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}
