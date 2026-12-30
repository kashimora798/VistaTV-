package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.ProfileAccountSnapshot
import com.example.ui.components.ProfileAvatarWithFrame
import com.example.ui.components.SolarIcons
import com.example.ui.components.VistaTvWordmarkLogo
import com.example.ui.theme.PlusJakartaDisplayFamily

/**
 * Full-screen startup "Who's watching?" profile chooser.
 * Pure dark background, official monochrome VistaTV logo directly above the bold white heading,
 * and a centered wrapping grid of fixed-size ringless circular profile avatars + matching circular
 * Add profile button (so 2 profiles + Add profile wraps cleanly as 2 over centered 1 on mobile).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileChooserScreen(
  profileSlots: List<ProfileAccountSnapshot>,
  onSelectProfile: (String) -> Unit,
  onAddProfile: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val avatarSize = 86.dp
  val itemWidth = avatarSize + 14.dp
  val canAddMore = profileSlots.size < MAX_PROFILE_SLOTS

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("profile_chooser_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 560.dp)
          .padding(horizontal = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      VistaTvWordmarkLogo(
        baseColor = Color.White,
        height = 42.dp,
        modifier = Modifier.testTag("profile_chooser_logo"),
      )

      Spacer(Modifier.height(26.dp))

      Text(
        text = "Who's watching?",
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
          ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("profile_chooser_heading"),
      )

      Spacer(Modifier.height(34.dp))

      BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val totalItems = profileSlots.size + if (canAddMore) 1 else 0
        val maxPerRow = if (maxWidth >= 460.dp || totalItems <= 2) 3 else 2

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(24.dp),
          maxItemsInEachRow = maxPerRow,
        ) {
          profileSlots.forEach { slot ->
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
              targetValue = if (pressed) 0.93f else 1f,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "chooser_avatar_scale",
            )

            Column(
              modifier =
                Modifier.width(itemWidth)
                  .minimumInteractiveComponentSize()
                  .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                  }
                  .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = { onSelectProfile(slot.slotId) },
                  )
                  .testTag("profile_chooser_slot_${slot.slotId}"),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              ProfileAvatarWithFrame(
                profile = slot.profile,
                size = avatarSize,
                animateFrames = false,
                showFrame = false,
              )
              Spacer(Modifier.height(12.dp))
              Text(
                text = slot.profile.displayName(),
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          if (canAddMore) {
            val addInteraction = remember { MutableInteractionSource() }
            val addPressed by addInteraction.collectIsPressedAsState()
            val addScale by animateFloatAsState(
              targetValue = if (addPressed) 0.93f else 1f,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "chooser_add_scale",
            )

            Column(
              modifier =
                Modifier.width(itemWidth)
                  .minimumInteractiveComponentSize()
                  .graphicsLayer {
                    scaleX = addScale
                    scaleY = addScale
                  }
                  .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = onAddProfile,
                  )
                  .testTag("profile_chooser_add_button"),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Box(
                modifier =
                  Modifier.size(avatarSize)
                    .clip(CircleShape)
                    .background(Color(0xFF2C2C2E)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Add,
                  contentDescription = "Add profile",
                  tint = Color(0xFFB3B3B8),
                  modifier = Modifier.size(34.dp),
                )
              }
              Spacer(Modifier.height(12.dp))
              Text(
                text = "Add profile",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                color = Color(0xFFB3B3B8),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }
  }
}
