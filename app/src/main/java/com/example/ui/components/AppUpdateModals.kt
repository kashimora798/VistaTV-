package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.update.AppUpdateUiState
import com.example.data.update.WhatsNewState
import com.example.data.update.formatUpdateBytes
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor
import kotlin.math.roundToInt

@Composable
fun UpdateAvailableModalOverlay(
  state: AppUpdateUiState,
  onStartUpdate: () -> Unit,
  onInstallClick: () -> Unit,
  onOpenUnknownSources: () -> Unit,
  onDismiss: () -> Unit,
) {
  val visible =
    state is AppUpdateUiState.UpdateAvailable ||
      state is AppUpdateUiState.Downloading ||
      state is AppUpdateUiState.ReadyToInstall ||
      state is AppUpdateUiState.Error

  val info =
    when (state) {
      is AppUpdateUiState.UpdateAvailable -> state.info
      is AppUpdateUiState.Downloading -> state.info
      is AppUpdateUiState.ReadyToInstall -> state.info
      is AppUpdateUiState.Error -> state.info
      else -> null
    }
  val isForced = info?.forceUpdate == true

  BackHandler(enabled = visible && !isForced) { onDismiss() }

  val colors = NovaTheme.colors
  val sheetBg =
    if (colors.isDark) Color(0xFF0E0E12).copy(alpha = 0.97f)
    else colors.surfaceCard.copy(alpha = 0.98f)
  val sheetBorder =
    if (colors.isDark) Color.White.copy(alpha = 0.11f)
    else colors.hairline

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.45f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { if (!isForced) onDismiss() },
            )
            .testTag("update_modal_backdrop"),
      )
    }

    AnimatedVisibility(
      visible = visible && info != null,
      enter =
        slideInVertically(
          animationSpec =
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        ) { it } + fadeIn(tween(180)),
      exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(150)),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      val currentInfo = info ?: return@AnimatedVisibility
      Surface(
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        color = sheetBg,
        border = BorderStroke(1.dp, sheetBorder),
        shadowElevation = 24.dp,
        modifier =
          Modifier.fillMaxWidth()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .testTag("update_available_modal"),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          if (colors.isDark) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(120.dp)
                  .background(
                    Brush.verticalGradient(
                      listOf(colors.accentBlue.copy(alpha = 0.18f), Color.Transparent),
                    ),
                  ),
            )
          }
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            // Drag handle
            Box(
              modifier =
                Modifier.width(38.dp)
                  .height(4.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(colors.textSecondary.copy(alpha = 0.35f))
                  .align(Alignment.CenterHorizontally),
            )

            // Header row
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text =
                      when (state) {
                        is AppUpdateUiState.Downloading -> "Downloading Update"
                        is AppUpdateUiState.ReadyToInstall -> "Ready to Install"
                        is AppUpdateUiState.Error -> "Update Failed"
                        else -> "Update Available"
                      },
                    style =
                      MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                      ),
                    color = colors.textPrimary,
                  )
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentBlue.copy(alpha = 0.16f),
                    border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.35f)),
                  ) {
                    Text(
                      text = "v${currentInfo.version.removePrefix("v")}",
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = colors.accentBlue,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
                if (isForced) {
                  Text(
                    text = "This update is required to keep using Vista TV.",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                      ),
                    color = colors.textSecondary,
                  )
                }
              }

              if (!isForced) {
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .size(34.dp)
                      .clip(CircleShape)
                      .background(
                        if (colors.isDark) Color.White.copy(alpha = 0.08f)
                        else colors.canvas.copy(alpha = 0.72f),
                      )
                      .clickable(onClick = onDismiss)
                      .testTag("update_modal_close_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = SolarIcons.Linear.Close,
                    contentDescription = "Close update dialog",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }

            // State-specific content (changelog is hidden during Downloading & ReadyToInstall!)
            when (state) {
              is AppUpdateUiState.UpdateAvailable -> {
                if (currentInfo.changelog.isNotEmpty()) {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color =
                      if (colors.isDark) Color.White.copy(alpha = 0.05f)
                      else colors.canvas.copy(alpha = 0.65f),
                    border = BorderStroke(0.75.dp, sheetBorder),
                    modifier =
                      Modifier.fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .testTag("update_changelog_list"),
                  ) {
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .verticalScroll(rememberScrollState())
                          .padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = "What's inside",
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                          ),
                        color = colors.textSecondary,
                      )
                      currentInfo.changelog.forEach { bullet ->
                        Row(
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                          verticalAlignment = Alignment.Top,
                        ) {
                          Box(
                            modifier =
                              Modifier.padding(top = 6.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.accentBlue),
                          )
                          Text(
                            text = bullet,
                            style =
                              MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                              ),
                            color = colors.textPrimary.copy(alpha = 0.90f),
                          )
                        }
                      }
                    }
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (!isForced) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color =
                        if (colors.isDark) Color.White.copy(alpha = 0.08f)
                        else colors.canvas,
                      border = BorderStroke(0.75.dp, sheetBorder),
                      modifier =
                        Modifier.weight(0.42f)
                          .height(48.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .clickable(onClick = onDismiss)
                          .testTag("update_modal_cancel_button"),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(
                          text = "Cancel",
                          style =
                            MaterialTheme.typography.labelLarge.copy(
                              fontFamily = FontFamily.SansSerif,
                              fontWeight = FontWeight.SemiBold,
                            ),
                          color = colors.textPrimary,
                        )
                      }
                    }
                  }
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentBlue,
                    modifier =
                      Modifier.weight(if (isForced) 1f else 0.58f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onStartUpdate)
                        .testTag("update_modal_update_button"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Download,
                        contentDescription = null,
                        tint = contrastingOnColor(colors.accentBlue),
                        modifier = Modifier.size(17.dp),
                      )
                      Spacer(Modifier.width(7.dp))
                      Text(
                        text = "Update",
                        style =
                          MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                          ),
                        color = contrastingOnColor(colors.accentBlue),
                      )
                    }
                  }
                }
              }

              is AppUpdateUiState.Downloading -> {
                val animatedProgress by
                  animateFloatAsState(
                    targetValue = state.progress.coerceIn(0f, 1f),
                    animationSpec = tween(160),
                    label = "updateDownloadProgress",
                  )
                val pct = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                val sizeLabel =
                  if (state.totalBytes > 0L) {
                    "${formatUpdateBytes(state.downloadedBytes)} / ${formatUpdateBytes(state.totalBytes)}"
                  } else {
                    formatUpdateBytes(state.downloadedBytes)
                  }

                Column(
                  modifier = Modifier.fillMaxWidth().testTag("update_download_progress"),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = sizeLabel,
                      style =
                        MaterialTheme.typography.labelMedium.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 12.5.sp,
                          fontWeight = FontWeight.Medium,
                        ),
                      color = colors.textSecondary,
                    )
                    Text(
                      text = "$pct%",
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 14.sp,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = colors.accentBlue,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                          if (colors.isDark) Color.White.copy(alpha = 0.10f)
                          else colors.textSecondary.copy(alpha = 0.18f),
                        ),
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxHeight()
                          .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                          .clip(RoundedCornerShape(999.dp))
                          .background(colors.accentBlue),
                    )
                  }
                  Text(
                    text = "Downloading directly inside Vista TV...",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.5.sp,
                      ),
                    color = colors.textSecondary.copy(alpha = 0.78f),
                  )
                }
              }

              is AppUpdateUiState.ReadyToInstall -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Box(
                    modifier =
                      Modifier.size(36.dp)
                        .clip(CircleShape)
                        .background(colors.accentBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = SolarIcons.Bold.CheckCircle,
                      contentDescription = null,
                      tint = colors.accentBlue,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "Download complete",
                      style =
                        MaterialTheme.typography.titleSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 14.5.sp,
                          fontWeight = FontWeight.SemiBold,
                        ),
                      color = colors.textPrimary,
                    )
                    Text(
                      text = "Your .vault profiles, library, and settings stay preserved.",
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 11.5.sp,
                        ),
                      color = colors.textSecondary,
                    )
                  }
                }

                if (!state.canInstallPackages) {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.12f),
                    border = BorderStroke(0.75.dp, Color(0xFFF59E0B).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("update_unknown_sources_notice"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(12.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = "Allow Install Unknown Apps",
                        style =
                          MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                          ),
                        color = Color(0xFFFBBF24),
                      )
                      Text(
                        text = "Enable this permission for Vista TV so Android can install the downloaded APK update.",
                        style =
                          MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                          ),
                        color = colors.textPrimary.copy(alpha = 0.85f),
                      )
                    }
                  }
                }

                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = colors.accentBlue,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(48.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        if (state.canInstallPackages) onInstallClick()
                        else onOpenUnknownSources()
                      }
                      .testTag("update_modal_install_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = if (state.canInstallPackages) "Install" else "Allow & Install",
                      style =
                        MaterialTheme.typography.labelLarge.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 14.5.sp,
                          fontWeight = FontWeight.Bold,
                        ),
                      color = contrastingOnColor(colors.accentBlue),
                    )
                  }
                }
              }

              is AppUpdateUiState.Error -> {
                Text(
                  text = state.message,
                  style =
                    MaterialTheme.typography.bodySmall.copy(
                      fontFamily = FontFamily.SansSerif,
                      fontSize = 13.sp,
                    ),
                  color = Color(0xFFFB7185),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (!isForced) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color =
                        if (colors.isDark) Color.White.copy(alpha = 0.08f)
                        else colors.canvas,
                      border = BorderStroke(0.75.dp, sheetBorder),
                      modifier =
                        Modifier.weight(0.42f)
                          .height(48.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .clickable(onClick = onDismiss),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(
                          text = "Close",
                          style =
                            MaterialTheme.typography.labelLarge.copy(
                              fontFamily = FontFamily.SansSerif,
                              fontWeight = FontWeight.SemiBold,
                            ),
                          color = colors.textPrimary,
                        )
                      }
                    }
                  }
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentBlue,
                    modifier =
                      Modifier.weight(if (isForced) 1f else 0.58f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onStartUpdate)
                        .testTag("update_modal_retry_button"),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = "Retry",
                        style =
                          MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                          ),
                        color = contrastingOnColor(colors.accentBlue),
                      )
                    }
                  }
                }
              }

              else -> Unit
            }
          }
        }
      }
    }
  }
}

@Composable
fun WhatsNewModalOverlay(
  whatsNew: WhatsNewState?,
  onDismiss: () -> Unit,
) {
  val visible = whatsNew != null
  BackHandler(enabled = visible) { onDismiss() }

  val colors = NovaTheme.colors
  val sheetBg =
    if (colors.isDark) Color(0xFF0E0E12).copy(alpha = 0.97f)
    else colors.surfaceCard.copy(alpha = 0.98f)
  val sheetBorder =
    if (colors.isDark) Color.White.copy(alpha = 0.11f)
    else colors.hairline

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.45f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            )
            .testTag("whats_new_backdrop"),
      )
    }

    AnimatedVisibility(
      visible = visible && whatsNew != null,
      enter =
        slideInVertically(
          animationSpec =
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        ) { it } + fadeIn(tween(180)),
      exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(150)),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      val current = whatsNew ?: return@AnimatedVisibility
      Surface(
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        color = sheetBg,
        border = BorderStroke(1.dp, sheetBorder),
        shadowElevation = 24.dp,
        modifier =
          Modifier.fillMaxWidth()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .testTag("whats_new_modal"),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          if (colors.isDark) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(120.dp)
                  .background(
                    Brush.verticalGradient(
                      listOf(colors.accentBlue.copy(alpha = 0.18f), Color.Transparent),
                    ),
                  ),
            )
          }
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Box(
              modifier =
                Modifier.width(38.dp)
                  .height(4.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(colors.textSecondary.copy(alpha = 0.35f))
                  .align(Alignment.CenterHorizontally),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "What's New",
                  style =
                    MaterialTheme.typography.titleLarge.copy(
                      fontFamily = FontFamily.SansSerif,
                      fontSize = 22.sp,
                      fontWeight = FontWeight.ExtraBold,
                      letterSpacing = (-0.5).sp,
                    ),
                  color = colors.textPrimary,
                )
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = colors.accentBlue.copy(alpha = 0.16f),
                  border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.35f)),
                ) {
                  Text(
                    text = "v${current.version.removePrefix("v")}",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                    color = colors.accentBlue,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              Box(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                      if (colors.isDark) Color.White.copy(alpha = 0.08f)
                      else colors.canvas.copy(alpha = 0.72f),
                    )
                    .clickable(onClick = onDismiss)
                    .testTag("whats_new_close_button"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Close,
                  contentDescription = "Close What's New",
                  tint = colors.textPrimary,
                  modifier = Modifier.size(16.dp),
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(18.dp),
              color =
                if (colors.isDark) Color.White.copy(alpha = 0.05f)
                else colors.canvas.copy(alpha = 0.65f),
              border = BorderStroke(0.75.dp, sheetBorder),
              modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                current.changelog.forEach { bullet ->
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.Top,
                  ) {
                    Box(
                      modifier =
                        Modifier.padding(top = 6.dp)
                          .size(5.5.dp)
                          .clip(CircleShape)
                          .background(colors.accentBlue),
                    )
                    Text(
                      text = bullet,
                      style =
                        MaterialTheme.typography.bodySmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 13.sp,
                          lineHeight = 19.sp,
                        ),
                      color = colors.textPrimary.copy(alpha = 0.92f),
                    )
                  }
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(999.dp),
              color = colors.pillActiveBg,
              modifier =
                Modifier.fillMaxWidth()
                  .height(48.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable(onClick = onDismiss)
                  .testTag("whats_new_got_it_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "Continue",
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontFamily = FontFamily.SansSerif,
                      fontSize = 14.5.sp,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = colors.pillActiveFg,
                )
              }
            }
          }
        }
      }
    }
  }
}
