package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

private const val WORDMARK_ASPECT = 1080f / 342f
private const val MARK_ASPECT = 768f / 742f

@Composable
fun VistaTvWordmarkLogo(
  baseColor: Color,
  accentColor: Color = baseColor,
  height: Dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.height(height).aspectRatio(WORDMARK_ASPECT),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.vistatv_logo_base),
      contentDescription = "VistaTV",
      contentScale = ContentScale.Fit,
      colorFilter = ColorFilter.tint(baseColor),
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
fun VistaTvMarkLogo(
  baseColor: Color,
  accentColor: Color = baseColor,
  height: Dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.height(height).aspectRatio(MARK_ASPECT),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.vistatv_mark_base),
      contentDescription = "VistaTV icon",
      contentScale = ContentScale.Fit,
      colorFilter = ColorFilter.tint(baseColor),
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
fun VistaTvSplashScreen(
  accentColor: Color = Color.White,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().background(Color.Black),
    contentAlignment = Alignment.Center,
  ) {
    VistaTvWordmarkLogo(
      baseColor = Color.White,
      height = 42.dp,
    )
  }
}
