package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MAX_PROFILE_SLOTS
import com.example.data.model.ProfileAccountSnapshot
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProfileContentInterest
import com.example.data.model.ProfilePhotoStorage
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaUserProfile
import com.example.ui.components.LocalOpenAddProfileFlow
import com.example.ui.components.PresetAvatarBadge
import com.example.ui.components.ProfileAvatarWithFrame
import com.example.ui.components.ProfileCustomizationControls
import com.example.ui.components.ProfilePreviewCard
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileSettingsPage(
  currentProfile: VistaUserProfile?,
  profileSlots: List<ProfileAccountSnapshot> = emptyList(),
  activeProfileSlotId: String = "slot_1",
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onSaveProfile: (VistaUserProfile) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onSwitchProfileSlot: (String) -> Unit = {},
  onCreateProfileSlot: (VistaUserProfile) -> Unit = {},
  onDeleteProfileSlot: (String) -> Unit = {},
  onBuildVaultBackupJson: () -> String,
  onRestoreVaultJson: suspend (String) -> Result<VistaUserProfile>,
  onReopenOnboarding: () -> Unit,
  onShowStatusMessage: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  val strings = LocalVistaStrings.current
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()

  val openAddProfileFlow = LocalOpenAddProfileFlow.current
  var isEditing by rememberSaveable { mutableStateOf(false) }
  var showLanguageDialog by remember { mutableStateOf(false) }

  var draft by remember { mutableStateOf(currentProfile ?: VistaUserProfile()) }
  LaunchedEffect(currentProfile, isEditing) {
    if (currentProfile != null && !isEditing) {
      draft = currentProfile
    }
  }
  var avatarTab by remember(draft.avatarType) { mutableStateOf(draft.avatarType) }
  var isCopyingPhoto by remember { mutableStateOf(false) }

  BackHandler(enabled = isEditing) {
    draft = currentProfile ?: VistaUserProfile()
    isEditing = false
  }

  val cardBg =
    when {
      colors.isDark && !colors.useGradientBackground -> Color(0xFF121215)
      colors.isDark -> Color(0xFF18181B)
      else -> Color.White
    }
  val dividerColor =
    if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      isCopyingPhoto = true
      scope.launch {
        val saved =
          withContext(Dispatchers.IO) {
            ProfilePhotoStorage.copyPickedMediaToInternalStorage(context, uri)
          }
        isCopyingPhoto = false
        if (saved != null) {
          val next =
            draft.copy(
              avatarType = ProfileAvatarType.PHOTO,
              photoPath = saved.first,
              photoBase64Thumb = saved.second,
            )
          draft = next
        }
      }
    }

  val gifPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      isCopyingPhoto = true
      scope.launch {
        val saved =
          withContext(Dispatchers.IO) {
            ProfilePhotoStorage.copyPickedMediaToInternalStorage(context, uri)
          }
        isCopyingPhoto = false
        if (saved != null) {
          val next =
            draft.copy(
              avatarType = ProfileAvatarType.PHOTO,
              photoPath = saved.first,
              photoBase64Thumb = saved.second,
            )
          draft = next
        }
      }
    }

  val exportVaultLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      scope.launch {
        val json = onBuildVaultBackupJson()
        val ok =
          withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(json)
              }
            }.isSuccess
          }
        onShowStatusMessage(if (ok) "Exported .vault backup" else "Could not write .vault file")
      }
    }

  val importVaultLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      scope.launch {
        val raw =
          withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
          }
        if (raw.isNullOrBlank()) {
          onShowStatusMessage("Couldn't read selected .vault file")
          return@launch
        }
        val res = onRestoreVaultJson(raw)
        res.onSuccess { restored ->
          draft = restored
        }.onFailure { err ->
          onShowStatusMessage(err.localizedMessage ?: "Invalid .vault backup file")
        }
      }
    }

  val activeProfile = if (isEditing) draft else (currentProfile ?: draft)
  val subtitleSummary =
    listOfNotNull(
      activeProfile.avatarFrame.takeIf { it.name != "NONE" }?.let { it.label },
      activeProfile.contentInterests.joinToString(" · ") { it.label }.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { strings.vistaProfileSubtitle }

  AnimatedContent(
    targetState = isEditing,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    label = "profile_view_edit_transition",
  ) { editingMode ->
    if (!editingMode) {
      // Compact Apple-inspired View Mode
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 48.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        item {
          val density = LocalDensity.current
          val swipeThresholdPx = remember(density) { with(density) { 26.dp.toPx() } }
          val maxVisualOffsetPx = remember(density) { with(density) { 18.dp.toPx() } }
          var dragAccumY by remember { mutableFloatStateOf(0f) }
          var visualOffsetY by remember { mutableFloatStateOf(0f) }
          var lastSwipeDir by remember { mutableIntStateOf(1) }

          val swipeToSwitchModifier =
            if (profileSlots.size >= 2) {
              Modifier.pointerInput(profileSlots, activeProfileSlotId) {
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
                    if (kotlin.math.abs(dragAccumY) >= swipeThresholdPx) {
                      val dir = if (dragAccumY < 0f) 1 else -1
                      lastSwipeDir = dir
                      val curIdx = profileSlots.indexOfFirst { it.slotId == activeProfileSlotId }.coerceAtLeast(0)
                      val nextIdx = ((curIdx + dir) % profileSlots.size + profileSlots.size) % profileSlots.size
                      val nextSlot = profileSlots[nextIdx]
                      if (nextSlot.slotId != activeProfileSlotId) {
                        onSwitchProfileSlot(nextSlot.slotId)
                      }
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

          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp)
                .testTag("profile_minimal_header"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = swipeToSwitchModifier.testTag("profile_swipe_avatar"),
              contentAlignment = Alignment.Center,
            ) {
              AnimatedContent(
                targetState = activeProfile,
                transitionSpec = {
                  val dir = if (lastSwipeDir >= 0) 1 else -1
                  (slideInVertically(tween(240)) { h -> dir * h / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutVertically(tween(220)) { h -> -dir * h / 2 } + fadeOut(tween(160)))
                },
                label = "profile_tab_avatar_swipe",
              ) { profileSnap ->
                Box(modifier = Modifier.graphicsLayer { translationY = visualOffsetY }) {
                  ProfileAvatarWithFrame(
                    profile = profileSnap,
                    size = 92.dp,
                    animateFrames = true,
                  )
                }
              }
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "Hello",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Medium,
                ),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
              )
              Text(
                text = activeProfile.displayName(),
                style = MaterialTheme.typography.headlineSmall.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontSize = 26.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = (-0.4).sp,
                ),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Local Multi-Profile Switcher Card (up to 3 isolated profiles)
        if (profileSlots.isNotEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = cardBg,
              modifier = Modifier.fillMaxWidth().testTag("settings_profiles_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Local Profiles (${profileSlots.size}/$MAX_PROFILE_SLOTS)",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = colors.textPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "Isolated sources, settings, and watch history",
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.textSecondary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (profileSlots.size < MAX_PROFILE_SLOTS && openAddProfileFlow != null) {
                    OutlinedButton(
                      onClick = { openAddProfileFlow() },
                      shape = RoundedCornerShape(999.dp),
                      border = BorderStroke(1.dp, dividerColor),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .testTag("settings_add_profile_button"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.width(4.dp))
                      Text(
                        text = "Add",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                  }
                }

                profileSlots.forEachIndexed { idx, slot ->
                  if (idx > 0) {
                    HorizontalDivider(color = dividerColor)
                  }
                  val isActiveSlot = slot.slotId == activeProfileSlotId
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .minimumInteractiveComponentSize()
                        .clickable {
                          if (!isActiveSlot) onSwitchProfileSlot(slot.slotId)
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("settings_profile_slot_${slot.slotId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    ProfileAvatarWithFrame(
                      profile = slot.profile,
                      size = 40.dp,
                      animateFrames = isActiveSlot,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = slot.profile.displayName(),
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontSize = 15.sp,
                          fontWeight = if (isActiveSlot) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${slot.profile.languageOption().nativeName} · ${slot.vodAddons.size} addons",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                      )
                    }
                    if (isActiveSlot) {
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (colors.isDark) Color.White else colors.accentBlue,
                      ) {
                        Text(
                          text = "Active",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = if (colors.isDark) Color(0xFF0A0A0C) else contrastingOnColor(colors.accentBlue),
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                      }
                    }
                    if (profileSlots.size > 1) {
                      IconButton(
                        onClick = { onDeleteProfileSlot(slot.slotId) },
                        modifier = Modifier.testTag("settings_delete_profile_${slot.slotId}"),
                      ) {
                        Icon(
                          imageVector = SolarIcons.Linear.Trash,
                          contentDescription = "Delete ${slot.profile.displayName()}",
                          tint = colors.favoriteCoral,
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

        // Language & Tastes Summary Card
        item {
          val tastesText =
            (activeProfile.contentInterests.map { it.label } + activeProfile.favoriteGenres)
              .distinct()
              .joinToString(" · ")
              .ifBlank { "Movies · TV Shows" }

          Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { showLanguageDialog = true }
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("settings_profile_language_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.TextSize,
                  contentDescription = null,
                  tint = colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.languageSetting,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = "${activeProfile.languageOption().nativeName} (${activeProfile.languageOption().englishName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }

              HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp, end = 18.dp),
                color = dividerColor,
              )

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      draft = activeProfile
                      isEditing = true
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Star,
                  contentDescription = null,
                  tint = colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.tastesSummaryLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = tastesText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // Vault Backup & Onboarding Actions Card
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { exportVaultLauncher.launch("vista-tv-profile.vault") }
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("settings_export_vault_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Download,
                  contentDescription = null,
                  tint = colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.vaultExportTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = strings.vaultExportSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
              HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp, end = 18.dp),
                color = dividerColor,
              )
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { importVaultLauncher.launch(arrayOf("*/*")) }
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("settings_import_vault_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Database,
                  contentDescription = null,
                  tint = colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.vaultRestoreTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = strings.vaultRestoreSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
              HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp, end = 18.dp),
                color = dividerColor,
              )
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onReopenOnboarding)
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("settings_replay_onboarding_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Replay,
                  contentDescription = null,
                  tint = colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.replayOnboardingTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.textPrimary,
                  )
                  Text(
                    text = strings.replayOnboardingSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                Icon(
                  imageVector = SolarIcons.Linear.ChevronRight,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    } else {
      // Full Profile Editor (reached only after tapping Edit Profile)
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        item {
          ProfilePreviewCard(
            profile = draft,
            subtitle = "${draft.avatarFrame.label} · ${draft.nameEffect.label}",
          )
        }

        // Name & Avatar section
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(28)) },
                label = { Text(strings.nameLabel) },
                placeholder = { Text(strings.namePlaceholder) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(14.dp),
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedLabelColor = colors.accentBlue,
                    unfocusedLabelColor = colors.textSecondary,
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.buttonBorder,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor = colors.accentBlue,
                  ),
                modifier = Modifier.fillMaxWidth().testTag("settings_profile_name_input"),
              )

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (colors.isDark) Color(0xFF101013) else Color(0xFFF1F1F4))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                listOf(
                  ProfileAvatarType.INITIAL to strings.avatarInitial,
                  ProfileAvatarType.PRESET to strings.avatarPresets,
                  ProfileAvatarType.PHOTO to strings.avatarPhoto,
                ).forEach { (tab, label) ->
                  val selected = avatarTab == tab
                  Surface(
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                          avatarTab = tab
                          if (tab != ProfileAvatarType.PHOTO || !draft.photoPath.isNullOrBlank()) {
                            draft = draft.copy(avatarType = tab)
                          }
                        }
                        .testTag("settings_profile_avatar_tab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.surfaceElevated else Color.Transparent,
                  ) {
                    Box(
                      modifier = Modifier.padding(vertical = 9.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                      )
                    }
                  }
                }
              }

              when (avatarTab) {
                ProfileAvatarType.INITIAL -> {
                  Text(
                    text = "Displays your first initial with your selected accent color.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                  )
                }
                ProfileAvatarType.PRESET -> {
                  LazyRow(
                    modifier = Modifier.iosHorizontalOverscroll(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    items(ProfilePresetAvatar.entries, key = { it.id }) { preset ->
                      val selected =
                        draft.avatarType == ProfileAvatarType.PRESET &&
                          draft.presetAvatarId == preset.id
                      Column(
                        modifier =
                          Modifier.minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                              draft = draft.copy(
                                avatarType = ProfileAvatarType.PRESET,
                                presetAvatarId = preset.id,
                              )
                            }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Box(
                          modifier =
                            Modifier.size(52.dp)
                              .clip(CircleShape)
                              .then(
                                if (selected) Modifier.border(2.5.dp, colors.accentBlue, CircleShape)
                                else Modifier
                              )
                              .padding(if (selected) 3.dp else 0.dp)
                              .clip(CircleShape),
                        ) {
                          PresetAvatarBadge(preset = preset, size = 52.dp)
                        }
                        Text(
                          text = preset.label,
                          style = MaterialTheme.typography.labelSmall,
                          color = if (selected) colors.textPrimary else colors.textSecondary,
                        )
                      }
                    }
                  }
                }
                ProfileAvatarType.PHOTO -> {
                  val safePhoto = draft.photoPath?.takeIf { it.isNotBlank() }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Button(
                      onClick = {
                        photoPickerLauncher.launch(
                          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                      },
                      enabled = !isCopyingPhoto,
                      shape = RoundedCornerShape(12.dp),
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = colors.accentBlue,
                          contentColor = contrastingOnColor(colors.accentBlue),
                        ),
                      modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                      Text(if (isCopyingPhoto) "..." else "Photo Picker", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                      onClick = { gifPickerLauncher.launch(arrayOf("image/*")) },
                      enabled = !isCopyingPhoto,
                      shape = RoundedCornerShape(12.dp),
                      border = BorderStroke(1.dp, colors.buttonBorder),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                      modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                      Text("GIF / File", fontWeight = FontWeight.Medium)
                    }
                  }
                  if (safePhoto != null && File(safePhoto).exists()) {
                    TextButton(
                      onClick = {
                        draft = draft.copy(
                          avatarType = ProfileAvatarType.INITIAL,
                          photoPath = null,
                          photoBase64Thumb = null,
                        )
                      },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Text("Remove photo", color = colors.favoriteCoral)
                    }
                  }
                }
              }
            }
          }
        }

        // Matte Charcoal Customization Controls (Frame / Color / Name Effect / Cover)
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF141418),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            ProfileCustomizationControls(
              profile = draft,
              onUpdate = { draft = it },
              modifier = Modifier.padding(18.dp),
            )
          }
        }

        // Language & Watching Tastes (No Audio / Sub / Dub)
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Text(
                text = strings.languageSetting,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
              )

              LazyRow(
                modifier = Modifier.iosHorizontalOverscroll(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                items(ProfileCatalogs.languages, key = { it.code }) { lang ->
                  val selected = draft.languageCode.equals(lang.code, ignoreCase = true)
                  Surface(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { draft = draft.copy(languageCode = lang.code) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.pillActiveBg else colors.pillInactiveBg,
                    border = if (selected) null else BorderStroke(0.9.dp, colors.buttonBorder),
                  ) {
                    Text(
                      text = lang.nativeName,
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                  }
                }
              }

              HorizontalDivider(color = dividerColor)

              Text(
                text = strings.formatsLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ProfileContentInterest.entries.forEach { interest ->
                  val selected = interest in draft.contentInterests
                  Surface(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                          val updated =
                            if (selected) draft.contentInterests - interest
                            else draft.contentInterests + interest
                          draft = draft.copy(contentInterests = updated)
                        },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.pillActiveBg else colors.pillInactiveBg,
                    border = if (selected) null else BorderStroke(0.9.dp, colors.buttonBorder),
                  ) {
                    Text(
                      text = interest.label,
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                  }
                }
              }

              Text(
                text = strings.genresLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ProfileCatalogs.genres.forEach { genre ->
                  val selected = genre in draft.favoriteGenres
                  Surface(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                          val updated =
                            if (selected) draft.favoriteGenres - genre
                            else draft.favoriteGenres + genre
                          draft = draft.copy(favoriteGenres = updated)
                        },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.pillActiveBg else colors.pillInactiveBg,
                    border = if (selected) null else BorderStroke(0.9.dp, colors.buttonBorder),
                  ) {
                    Text(
                      text = genre,
                      style = MaterialTheme.typography.labelMedium,
                      color = if (selected) colors.pillActiveFg else colors.pillInactiveFg,
                      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Save & Cancel Buttons
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                draft = currentProfile ?: VistaUserProfile()
                isEditing = false
              },
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, colors.buttonBorder),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
              modifier = Modifier.weight(1f).height(52.dp),
            ) {
              Text(strings.cancel, fontWeight = FontWeight.SemiBold)
            }
            Button(
              onClick = {
                onSaveProfile(draft)
                isEditing = false
              },
              shape = RoundedCornerShape(999.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = colors.accentBlue,
                  contentColor = contrastingOnColor(colors.accentBlue),
                ),
              modifier =
                Modifier.weight(1.4f)
                  .height(52.dp)
                  .testTag("settings_save_profile_button"),
            ) {
              Text(
                text = strings.saveProfile,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }
      }
    }
  }

  if (showLanguageDialog) {
    AlertDialog(
      onDismissRequest = { showLanguageDialog = false },
      containerColor = if (colors.isDark) Color(0xFF18181B) else Color.White,
      title = {
        Text(
          text = strings.chooseLanguageTitle,
          color = colors.textPrimary,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ProfileCatalogs.languages.forEach { lang ->
            val selected = activeProfile.languageCode.equals(lang.code, ignoreCase = true)
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(
                    if (selected) colors.accentBlue.copy(alpha = 0.14f) else Color.Transparent
                  )
                  .minimumInteractiveComponentSize()
                  .clickable {
                    onSelectLanguage(lang.code)
                    draft = draft.copy(languageCode = lang.code)
                    showLanguageDialog = false
                  }
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = lang.nativeName,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = colors.textPrimary,
                )
                Text(
                  text = "${lang.englishName} · ${lang.greeting}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                )
              }
              if (selected) {
                Icon(
                  imageVector = SolarIcons.Bold.CheckCircle,
                  contentDescription = "Selected",
                  tint = colors.accentBlue,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showLanguageDialog = false }) {
          Text(strings.cancel, color = colors.textSecondary)
        }
      },
    )
  }
}
