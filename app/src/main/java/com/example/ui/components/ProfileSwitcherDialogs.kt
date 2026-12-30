package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.ProfileAccountSnapshot
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProfileContentInterest
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaUserProfile
import com.example.ui.theme.NovaTheme

@Composable
fun ProfileSwitcherDialog(
  slots: List<ProfileAccountSnapshot>,
  activeSlotId: String,
  onSwitchProfile: (String) -> Unit,
  onCreateNewProfile: () -> Unit,
  onDeleteProfile: (String) -> Unit,
  onOpenProfileSettings: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val cardBg = if (colors.isDark) Color(0xFF141418) else Color(0xFFF6F6F8)
  val innerCardBg = if (colors.isDark) Color(0xFF1C1C22) else Color.White
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.12f) else colors.hairline

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = cardBg,
      border = BorderStroke(1.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 360.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          )
          .testTag("profile_switcher_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Switch Profile",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.textPrimary,
            )
            Text(
              text = "${slots.size} / $MAX_PROFILE_SLOTS local profiles · isolated sources & history",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("profile_switcher_close"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Close,
              contentDescription = "Close switcher",
              tint = colors.textSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          slots.forEach { slot ->
            val isActive = slot.slotId == activeSlotId
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = innerCardBg,
              border =
                BorderStroke(
                  width = if (isActive) 1.3.dp else 0.75.dp,
                  color =
                    if (isActive) Color.White.copy(alpha = if (colors.isDark) 0.55f else 0.0f)
                    else borderColor,
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .minimumInteractiveComponentSize()
                  .clickable {
                    if (!isActive) {
                      onSwitchProfile(slot.slotId)
                    }
                    onDismiss()
                  }
                  .testTag("profile_slot_row_${slot.slotId}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                ProfileAvatarWithFrame(
                  profile = slot.profile,
                  size = 44.dp,
                  animateFrames = isActive,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = slot.profile.displayName(),
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = colors.textPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (isActive) {
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (colors.isDark) Color.White else Color(0xFF18181B),
                      ) {
                        Text(
                          text = "Active",
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                          ),
                          color = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                  val addonsCount = slot.vodAddons.size
                  val cwCount = slot.continueWatchingItems.size
                  Text(
                    text = "${slot.profile.languageOption().nativeName} · $addonsCount addons · $cwCount watching",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (slots.size > 1) {
                  IconButton(
                    onClick = { onDeleteProfile(slot.slotId) },
                    modifier = Modifier.testTag("profile_slot_delete_${slot.slotId}"),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Trash,
                      contentDescription = "Delete ${slot.profile.displayName()}",
                      tint = colors.favoriteCoral.copy(alpha = 0.9f),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        if (slots.size < MAX_PROFILE_SLOTS) {
          Button(
            onClick = {
              onDismiss()
              onCreateNewProfile()
            },
            shape = RoundedCornerShape(999.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (colors.isDark) Color.White else Color(0xFF18181B),
                contentColor = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("profile_switcher_add_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text("Add Profile", fontWeight = FontWeight.Bold)
          }
        }

        if (onOpenProfileSettings != null) {
          HorizontalDivider(color = borderColor)
          OutlinedButton(
            onClick = {
              onDismiss()
              onOpenProfileSettings()
            },
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("profile_switcher_manage_button"),
          ) {
            Text("Manage Current Profile", fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProfileDialog(
  onCreate: (VistaUserProfile) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val focusManager = LocalFocusManager.current
  val cardBg = if (colors.isDark) Color(0xFF141418) else Color(0xFFF6F6F8)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.12f) else colors.hairline

  var name by remember { mutableStateOf("") }
  var avatarType by remember { mutableStateOf(ProfileAvatarType.INITIAL) }
  var presetId by remember { mutableStateOf(ProfilePresetAvatar.NOVA.id) }
  var accentHex by remember { mutableStateOf(ProfileCatalogs.colorSwatches.first()) }
  var languageCode by remember { mutableStateOf("en") }
  var interests by remember {
    mutableStateOf(listOf(ProfileContentInterest.MOVIES, ProfileContentInterest.TV_SHOWS))
  }

  val draft =
    remember(name, avatarType, presetId, accentHex, languageCode, interests) {
      VistaUserProfile(
        name = name.trim().ifBlank { "Member" },
        avatarType = avatarType,
        presetAvatarId = presetId,
        accentColorHex = accentHex,
        languageCode = languageCode,
        contentInterests = interests,
      )
    }

  FloatingFrostedBackdropDialog(onDismiss = onDismiss) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = cardBg,
      border = BorderStroke(1.dp, borderColor),
      shadowElevation = 28.dp,
      modifier =
        Modifier.widthIn(max = 380.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          )
          .testTag("create_profile_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "New Profile",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
          )
          ProfileAvatarWithFrame(
            profile = draft,
            size = 44.dp,
            animateFrames = false,
          )
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it.take(28) },
          label = { Text("Profile Name") },
          placeholder = { Text("e.g. Alex") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = colors.textPrimary,
              unfocusedTextColor = colors.textPrimary,
              focusedLabelColor = colors.textSecondary,
              unfocusedLabelColor = colors.textSecondary,
              focusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.5f) else colors.accentBlue,
              unfocusedBorderColor = borderColor,
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              cursorColor = colors.textPrimary,
            ),
          modifier = Modifier.fillMaxWidth().testTag("create_profile_name_input"),
        )

        // Avatar style
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            val selected = avatarType == ProfileAvatarType.INITIAL
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Color.White else borderColor,
                    shape = CircleShape,
                  )
                  .clickable { avatarType = ProfileAvatarType.INITIAL }
                  .padding(4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(accentHex)),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = draft.initialLetter(),
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 16.sp,
                )
              }
            }
          }
          items(ProfilePresetAvatar.entries, key = { it.id }) { preset ->
            val selected = avatarType == ProfileAvatarType.PRESET && presetId == preset.id
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) Color.White else Color.Transparent,
                    shape = CircleShape,
                  )
                  .clickable {
                    avatarType = ProfileAvatarType.PRESET
                    presetId = preset.id
                  }
                  .padding(4.dp),
              contentAlignment = Alignment.Center,
            ) {
              PresetAvatarBadge(preset = preset, size = 38.dp)
            }
          }
        }

        // Language
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(ProfileCatalogs.languages, key = { it.code }) { lang ->
            val selected = languageCode == lang.code
            Surface(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable { languageCode = lang.code },
              shape = RoundedCornerShape(999.dp),
              color = if (selected) Color.White else Color(0xFF1F1F25),
              border = if (selected) null else BorderStroke(0.8.dp, borderColor),
            ) {
              Text(
                text = lang.nativeName,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color(0xFF0A0A0C) else colors.textPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }

        // Interests
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ProfileContentInterest.entries.forEach { interest ->
            val selected = interest in interests
            Surface(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable {
                    interests =
                      if (selected && interests.size > 1) interests - interest
                      else if (!selected) interests + interest
                      else interests
                  },
              shape = RoundedCornerShape(999.dp),
              color = if (selected) Color.White else Color(0xFF1F1F25),
              border = if (selected) null else BorderStroke(0.8.dp, borderColor),
            ) {
              Text(
                text = interest.label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color(0xFF0A0A0C) else colors.textPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }

        Spacer(Modifier.height(2.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("Cancel", fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = { onCreate(draft) },
            shape = RoundedCornerShape(999.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (colors.isDark) Color.White else Color(0xFF18181B),
                contentColor = if (colors.isDark) Color(0xFF0A0A0C) else Color.White,
              ),
            modifier =
              Modifier.weight(1.4f)
                .heightIn(min = 48.dp)
                .testTag("create_profile_confirm_button"),
          ) {
            Text("Create", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
