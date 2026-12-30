package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import com.example.ui.theme.contrastingOnColor
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.viewmodel.AppTab
import kotlinx.coroutines.flow.distinctUntilChanged

val LocalOpenProfileSwitcher = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalOpenAddProfileFlow = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalCycleProfile = staticCompositionLocalOf<((Int) -> Unit)?> { null }
val LocalProfileSlotCount = staticCompositionLocalOf<Int> { 1 }

@Immutable
data class SmartHeaderVisibility(
  val showLogo: Boolean = true,
  val showActions: Boolean = true,
  val isAtTop: Boolean = true,
)

/**
 * Tracks scrollable list/grid state and implements Vista TV's Smart Scroll Header rule:
 * - At very top: show Vista TV logo + Search & Profile buttons.
 * - Scrolling DOWN: hide Vista TV logo, Search, and Profile buttons.
 * - Scrolling UP slightly (away from top): reveal ONLY Search & Profile buttons; keep Vista TV logo hidden until back at top.
 */
@Composable
fun rememberSmartScrollHeaderState(
  firstVisibleIndexProvider: () -> Int,
  firstVisibleOffsetProvider: () -> Int,
): SmartHeaderVisibility {
  var visibility by remember { mutableStateOf(SmartHeaderVisibility()) }
  var prevIndex by remember { mutableIntStateOf(0) }
  var prevOffset by remember { mutableIntStateOf(0) }
  var deltaAccum by remember { mutableIntStateOf(0) }

  LaunchedEffect(firstVisibleIndexProvider, firstVisibleOffsetProvider) {
    snapshotFlow { firstVisibleIndexProvider() to firstVisibleOffsetProvider() }
      .distinctUntilChanged()
      .collect { (idx, offset) ->
        val atTop = idx == 0 && offset <= 24
        if (atTop) {
          deltaAccum = 0
          prevIndex = idx
          prevOffset = offset
          val next = SmartHeaderVisibility(showLogo = true, showActions = true, isAtTop = true)
          if (visibility != next) visibility = next
        } else {
          val delta =
            if (idx != prevIndex) {
              if (idx > prevIndex) 60 else -60
            } else {
              offset - prevOffset
            }
          prevIndex = idx
          prevOffset = offset

          if ((delta > 0 && deltaAccum < 0) || (delta < 0 && deltaAccum > 0)) {
            deltaAccum = delta
          } else {
            deltaAccum += delta
          }

          when {
            deltaAccum > 14 -> {
              deltaAccum = 0
              val next = SmartHeaderVisibility(showLogo = false, showActions = false, isAtTop = false)
              if (visibility != next) visibility = next
            }
            deltaAccum < -14 -> {
              deltaAccum = 0
              val next = SmartHeaderVisibility(showLogo = false, showActions = true, isAtTop = false)
              if (visibility != next) visibility = next
            }
            visibility.isAtTop -> {
              visibility = visibility.copy(isAtTop = false)
            }
          }
        }
      }
  }

  return visibility
}

@Composable
fun VistaBrandLockup(
  modifier: Modifier = Modifier,
  forceLightOnDark: Boolean = false,
) {
  val colors = NovaTheme.colors
  val logoTint = if (forceLightOnDark) Color.White else colors.textPrimary

  Box(
    modifier = modifier.testTag("vista_tv_brand_lockup"),
    contentAlignment = Alignment.CenterStart,
  ) {
    VistaTvWordmarkLogo(
      baseColor = logoTint,
      height = 28.dp,
    )
  }
}

@Composable
fun VistaFloatingSmartHeader(
  visibility: SmartHeaderVisibility,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  overHeroArtwork: Boolean = false,
  scrimTopGradient: Boolean = overHeroArtwork,
) {
  val showScrim = scrimTopGradient && (visibility.showLogo || visibility.showActions)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .then(
          if (showScrim) {
            Modifier.background(
              Brush.verticalGradient(
                listOf(
                  Color(0xFF0A0A0C).copy(alpha = if (visibility.showLogo) 0.62f else 0.28f),
                  Color.Transparent,
                )
              )
            )
          } else {
            Modifier
          }
        )
        .statusBarsPadding()
        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        androidx.compose.animation.AnimatedVisibility(
          visible = visibility.showLogo,
          enter = fadeIn() + slideInVertically { -it / 2 },
          exit = fadeOut() + slideOutVertically { -it / 2 },
        ) {
          VistaBrandLockup(forceLightOnDark = overHeroArtwork)
        }
      }

      AnimatedVisibility(
        visible = visibility.showActions,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
      ) {
        TopHeaderActionButtons(
          onOpenSearch = onOpenSearch,
          onOpenSettings = onOpenSettings,
          forceLightOnDark = overHeroArtwork,
        )
      }
    }
  }
}

@Composable
fun TopHeaderActionButtons(
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  forceLightOnDark: Boolean = false,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    TopHeaderCircleButton(
      icon = SolarIcons.Linear.Search,
      contentDescription = "Search",
      onClick = onOpenSearch,
      testTag = "header_search_button",
      forceLightOnDark = forceLightOnDark,
    )
    TopHeaderProfileButton(
      onClick = onOpenSettings,
      forceLightOnDark = forceLightOnDark,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopHeaderProfileButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  forceLightOnDark: Boolean = false,
) {
  val userProfile = LocalUserProfile.current
  val openSwitcher = LocalOpenProfileSwitcher.current
  val cycleProfile = LocalCycleProfile.current
  val slotCount = LocalProfileSlotCount.current
  val density = LocalDensity.current
  val swipeThresholdPx = remember(density) { with(density) { 22.dp.toPx() } }
  val maxVisualOffsetPx = remember(density) { with(density) { 14.dp.toPx() } }
  var dragAccumY by remember { mutableFloatStateOf(0f) }
  var visualOffsetY by remember { mutableFloatStateOf(0f) }
  var lastSwipeDirection by remember { mutableIntStateOf(1) }

  if (userProfile != null) {
    val swipeModifier =
      if (cycleProfile != null && slotCount >= 2) {
        Modifier.pointerInput(cycleProfile, slotCount) {
          detectVerticalDragGestures(
            onDragStart = {
              dragAccumY = 0f
              visualOffsetY = 0f
            },
            onDragCancel = {
              dragAccumY = 0f
              visualOffsetY = 0f
            },
            onDragEnd = {
              if (dragAccumY <= -swipeThresholdPx) {
                lastSwipeDirection = 1
                cycleProfile(1)
              } else if (dragAccumY >= swipeThresholdPx) {
                lastSwipeDirection = -1
                cycleProfile(-1)
              }
              dragAccumY = 0f
              visualOffsetY = 0f
            },
            onVerticalDrag = { change, dragAmount ->
              change.consume()
              dragAccumY += dragAmount
              visualOffsetY = (dragAccumY * 0.45f).coerceIn(-maxVisualOffsetPx, maxVisualOffsetPx)
            },
          )
        }
      } else {
        Modifier
      }

    Box(
      modifier =
        modifier
          .minimumInteractiveComponentSize()
          .then(swipeModifier)
          .clip(CircleShape)
          .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = false, radius = 24.dp),
            role = Role.Button,
            onClick = onClick,
            onLongClick = { openSwitcher?.invoke() },
          )
          .testTag("header_profile_settings_button"),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedContent(
        targetState = userProfile,
        transitionSpec = {
          val dir = if (lastSwipeDirection >= 0) 1 else -1
          (slideInVertically(tween(220)) { h -> dir * h } + fadeIn(tween(180))) togetherWith
            (slideOutVertically(tween(220)) { h -> -dir * h } + fadeOut(tween(160)))
        },
        label = "header_profile_swipe_transition",
      ) { profileSnapshot ->
        Box(modifier = Modifier.graphicsLayer { translationY = visualOffsetY }) {
          ProfileAvatarWithFrame(
            profile = profileSnapshot,
            size = 38.dp,
            animateFrames = true,
          )
        }
      }
    }
  } else {
    TopHeaderCircleButton(
      icon = SolarIcons.Linear.User,
      contentDescription = "Profile and Settings",
      onClick = onClick,
      onLongClick = openSwitcher,
      testTag = "header_profile_settings_button",
      modifier = modifier,
      forceLightOnDark = forceLightOnDark,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopHeaderCircleButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  forceLightOnDark: Boolean = false,
  onLongClick: (() -> Unit)? = null,
) {
  val colors = NovaTheme.colors
  val useDarkBackdrop = forceLightOnDark || colors.isDark
  val tintBg =
    if (useDarkBackdrop) Color.Black.copy(alpha = 0.36f)
    else Color.White.copy(alpha = 0.48f)
  val iconTint = if (forceLightOnDark) Color.White else colors.textPrimary

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(CircleShape)
        .combinedClickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = ripple(bounded = false, radius = 24.dp),
          role = Role.Button,
          onClick = onClick,
          onLongClick = { onLongClick?.invoke() },
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(38.dp)
          .clip(CircleShape)
          .backdropBlurSurface(blurRadius = 26.dp)
          .background(tintBg),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreNavBottomSheet(
  onDismiss: () -> Unit,
  onSelectTab: (AppTab) -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheetBg = if (colors.isDark) Color(0xFF111114) else Color(0xFFF4F4F6)
  val cardBg = if (colors.isDark) Color(0xFF18181B) else Color.White

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text = strings.tabMore,
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Bold,
          ),
        color = colors.textPrimary,
        modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
      )

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          MoreSheetRow(
            icon = SolarIcons.Linear.VideoLibrary,
            title = strings.tabLibrary,
            onClick = {
              onDismiss()
              onSelectTab(AppTab.LIBRARY)
            },
            testTag = "more_sheet_library",
          )
          HorizontalDivider(
            modifier = Modifier.padding(start = 58.dp, end = 18.dp),
            thickness = 1.dp,
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.09f)
              else Color.Black.copy(alpha = 0.08f),
          )
          MoreSheetRow(
            icon = SolarIcons.Linear.Download,
            title = strings.tabDownloads,
            onClick = {
              onDismiss()
              onSelectTab(AppTab.DOWNLOADS)
            },
            testTag = "more_sheet_downloads",
          )
          HorizontalDivider(
            modifier = Modifier.padding(start = 58.dp, end = 18.dp),
            thickness = 1.dp,
            color =
              if (colors.isDark) Color.White.copy(alpha = 0.09f)
              else Color.Black.copy(alpha = 0.08f),
          )
          MoreSheetRow(
            icon = SolarIcons.Linear.Settings,
            title = strings.tabSettings,
            onClick = {
              onDismiss()
              onSelectTab(AppTab.SETTINGS)
            },
            testTag = "more_sheet_settings",
          )
        }
      }
      Spacer(Modifier.height(6.dp))
    }
  }
}

@Composable
private fun MoreSheetRow(
  icon: ImageVector,
  title: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val colors = NovaTheme.colors
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 17.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = fgColor,
      modifier = Modifier.size(21.dp),
    )
    Text(
      text = title,
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontSize = 16.sp,
          fontWeight = FontWeight.Normal,
        ),
      color = fgColor,
      modifier = Modifier.weight(1f),
    )
    Icon(
      imageVector = SolarIcons.Linear.ChevronRight,
      contentDescription = null,
      tint = if (colors.isDark) Color.White.copy(alpha = 0.72f) else colors.textSecondary,
      modifier = Modifier.size(20.dp),
    )
  }
}
