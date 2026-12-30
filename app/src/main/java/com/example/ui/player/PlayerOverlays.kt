package com.example.ui.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.addon.ResolvedStream
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.data.model.AddonSubtitleOption
import com.example.data.model.AudioTrackOption
import com.example.data.model.PLAYBACK_SPEED_OPTIONS
import com.example.data.model.SUBTITLE_TEXT_COLOR_SWATCHES
import com.example.data.model.SubtitleFontSize
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoTrackOption
import com.example.data.model.formatPlaybackSpeed
import com.example.data.model.formatSubtitleOffset
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaExtendedColors
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.StreamQuality
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun NumericKeypadBackdropOverlay(
  onTune: (Int) -> Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  var enteredDigits by remember { mutableStateOf("") }
  var notFound by remember { mutableStateOf(false) }

  // Fullscreen scrim so tapping ANY empty space dismisses the keypad
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.48f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        )
        .padding(12.dp)
        .testTag("keypad_scrim"),
  ) {
    Surface(
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .width(248.dp)
          .wrapContentHeight()
          .heightIn(max = 360.dp)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      shape = RoundedCornerShape(24.dp),
      color = Color(0xF21C1C1E),
      border = null,
      shadowElevation = 20.dp,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF2C2C2E),
          border = null,
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                when {
                  notFound -> "Not found"
                  enteredDigits.isEmpty() -> "Enter #"
                  else -> enteredDigits
                },
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.9.sp,
                  fontFeatureSettings = "tnum",
                ),
              color = if (notFound) colors.favoriteCoral else Color.White,
              maxLines = 1,
            )
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("keypad_close_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Close,
                  contentDescription = "Close keypad",
                  tint = Color.White,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }

        val rows =
          listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("DEL", "0", "GO"),
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          rows.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              row.forEach { key ->
                val isGo = key == "GO"
                val isDel = key == "DEL"
                Surface(
                  modifier =
                    Modifier.weight(1f)
                      .minimumInteractiveComponentSize()
                      .height(42.dp)
                      .clip(RoundedCornerShape(11.dp))
                      .clickable {
                        notFound = false
                        when (key) {
                          "DEL" -> enteredDigits = enteredDigits.dropLast(1)
                          "GO" -> {
                            val num = enteredDigits.toIntOrNull()
                            if (num != null && onTune(num)) {
                              enteredDigits = ""
                              onDismiss()
                            } else {
                              notFound = true
                            }
                          }
                          else -> if (enteredDigits.length < 5) enteredDigits += key
                        }
                      }
                      .testTag("keypad_key_$key"),
                  shape = RoundedCornerShape(13.dp),
                  color =
                    when {
                      isGo -> colors.accentBlue
                      isDel -> Color(0xFF3A3A3C)
                      else -> Color(0xFF2C2C2E)
                    },
                  border = null,
                ) {
                  Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                  ) {
                    when {
                      isDel -> {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Linear.Backspace,
                            contentDescription = "Delete digit",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                          )
                          Text(
                            text = "DEL",
                            style =
                              MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                              ),
                            color = Color.White,
                          )
                        }
                      }
                      isGo -> {
                        val onGo = contrastingOnColor(colors.accentBlue)
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                          Icon(
                            imageVector = SolarIcons.Linear.KeyReturn,
                            contentDescription = "Go to channel",
                            tint = onGo,
                            modifier = Modifier.size(14.dp),
                          )
                          Text(
                            text = "GO",
                            style =
                              MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold
                              ),
                            color = onGo,
                          )
                        }
                      }
                      else -> {
                        Text(
                          text = key,
                          style =
                            MaterialTheme.typography.titleSmall.copy(
                              fontWeight = FontWeight.Bold,
                              letterSpacing = 0.8.sp,
                              fontFeatureSettings = "tnum",
                            ),
                          color = Color.White,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

// =============================================================================
// Settings-style Grouped Dark Dialog Shell Helpers (matches SettingsScreen UI)
// =============================================================================

@Composable
private fun PlayerGroupedModalShell(
  title: String,
  subtitle: String? = null,
  onDismiss: () -> Unit,
  headerContent: (@Composable ColumnScope.() -> Unit)? = null,
  bodyContent: @Composable ColumnScope.() -> Unit,
) {
  val colors = NovaTheme.colors
  val sheetBg = if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.52f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(horizontal = 20.dp, vertical = 28.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = sheetBg,
        border = null,
        shadowElevation = 24.dp,
        modifier =
          Modifier.widthIn(max = 420.dp)
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = title,
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaDisplayFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                  ),
                color = if (colors.isDark) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!subtitle.isNullOrBlank()) {
                Text(
                  text = subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(onClick = onDismiss) {
              Box(
                modifier =
                  Modifier.size(30.dp)
                    .clip(CircleShape)
                    .background(
                      if (colors.isDark) Color(0xFF2C2C2E)
                      else Color.Black.copy(alpha = 0.07f)
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Close,
                  contentDescription = "Close",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          if (headerContent != null) {
            headerContent()
          }

          Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            content = bodyContent,
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerSettingsSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Text(
    text = title.uppercase(),
    style =
      MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.65.sp,
      ),
    color = colors.textSecondary,
    modifier = modifier.fillMaxWidth().padding(start = 14.dp, bottom = 6.dp),
  )
}

private fun playerGroupedCardColor(colors: NovaExtendedColors): Color =
  if (colors.isDark) Color(0xFF2C2C2E) else Color.White

@Composable
private fun PlayerSettingsGroupedCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = playerGroupedCardColor(colors),
    border = null,
    shadowElevation = 0.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth(), content = content)
  }
}

@Composable
private fun PlayerSettingsDivider(startIndent: Dp = 16.dp) {
  val colors = NovaTheme.colors
  HorizontalDivider(
    modifier = Modifier.padding(start = startIndent, end = 16.dp),
    thickness = 0.5.dp,
    color = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
  )
}

@Composable
private fun PlayerSettingsSelectRow(
  title: String,
  subtitle: String? = null,
  selected: Boolean,
  enabled: Boolean = true,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val fgColor =
    when {
      !enabled -> colors.textSecondary
      colors.isDark -> Color.White
      else -> colors.textPrimary
    }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
          ),
        color = fgColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (selected) {
      Icon(
        imageVector = SolarIcons.Linear.Check,
        contentDescription = "Active",
        tint = colors.accentBlue,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun AudioVolumeControlCard(
  onVolumeChanged: (Float) -> Unit = {},
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val audioManager = remember(context) {
    context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  }
  val maxVol = remember(audioManager) {
    audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
  }
  var volumeFraction by remember {
    mutableFloatStateOf(
      (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat())
        .coerceIn(0f, 1f)
    )
  }
  var lastNonZeroVolume by remember {
    mutableFloatStateOf(if (volumeFraction > 0.05f) volumeFraction else 0.7f)
  }
  val isMuted = volumeFraction <= 0.001f

  fun applyVolume(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    volumeFraction = clamped
    if (clamped > 0.01f) lastNonZeroVolume = clamped
    val targetVol = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0) }
    onVolumeChanged(clamped)
  }

  PlayerSettingsGroupedCard {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = {
              if (isMuted) applyVolume(lastNonZeroVolume) else applyVolume(0f)
            },
            modifier = Modifier.testTag("audio_volume_mute_button"),
          ) {
            Icon(
              imageVector =
                if (isMuted) SolarIcons.Linear.VolumeCross
                else SolarIcons.Linear.VolumeHigh,
              contentDescription = if (isMuted) "Unmute volume" else "Mute volume",
              tint = if (isMuted) colors.favoriteCoral else colors.accentBlue,
              modifier = Modifier.size(20.dp),
            )
          }
          Text(
            text = if (isMuted) "Muted" else "Volume",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (colors.isDark) Color.White else colors.textPrimary,
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color =
            if (isMuted) colors.favoriteCoral.copy(alpha = 0.16f)
            else colors.accentBlue.copy(alpha = 0.16f),
          modifier = Modifier.padding(end = 4.dp),
        ) {
          Text(
            text = "${(volumeFraction * 100f).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = if (isMuted) colors.favoriteCoral else colors.accentBlue,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
          )
        }
      }
      Slider(
        value = volumeFraction,
        onValueChange = ::applyVolume,
        valueRange = 0f..1f,
        colors =
          SliderDefaults.colors(
            thumbColor = colors.accentBlue,
            activeTrackColor = colors.accentBlue,
            inactiveTrackColor =
              if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.hairline,
          ),
        modifier = Modifier.fillMaxWidth().testTag("audio_volume_slider"),
      )
    }
  }
}

@Composable
internal fun PlayerAudioDialog(
  audioTracks: List<AudioTrackOption>,
  selectedAudioTrackId: String?,
  onSelectAudioTrack: (AudioTrackOption?) -> Unit,
  audioStreamVariants: List<VodStreamItem> = emptyList(),
  activeStreamUrl: String? = null,
  onSelectAudioStreamVariant: (VodStreamItem) -> Unit = {},
  onVolumeChanged: (Float) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val activeLabel =
    when {
      audioStreamVariants.size > 1 && audioTracks.size <= 1 -> "Audio (${audioStreamVariants.size})"
      audioTracks.isEmpty() -> "Audio"
      else -> "Audio (${audioTracks.size})"
    }

  PlayerGroupedModalShell(
    title = activeLabel,
    subtitle = "Adjust volume level and switch audio language tracks or streams",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().iosVerticalOverscroll().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column {
        PlayerSettingsSectionHeader("Output Level")
        AudioVolumeControlCard(onVolumeChanged = onVolumeChanged)
      }

      Column {
        PlayerSettingsSectionHeader(
          if (audioTracks.isEmpty()) "Audio Track" else "Audio Tracks (${audioTracks.size})"
        )
        PlayerSettingsGroupedCard {
          val autoSelected = selectedAudioTrackId == null
          PlayerSettingsSelectRow(
            title = "Auto (Default Audio)",
            subtitle = "Use the stream's primary language track",
            selected = autoSelected,
            onClick = {
              onSelectAudioTrack(null)
              onDismiss()
            },
            modifier = Modifier.testTag("audio_track_auto"),
          )

          if (audioTracks.isEmpty()) {
            PlayerSettingsDivider()
            Text(
              text =
                if (audioStreamVariants.size > 1) {
                  "Only one embedded track on this link. Use Audio Streams below to switch languages."
                } else {
                  "Only one default audio track was detected for this stream."
                },
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            )
          } else {
            audioTracks.forEachIndexed { idx, track ->
              PlayerSettingsDivider()
              val selected =
                selectedAudioTrackId == track.id || (selectedAudioTrackId == null && track.isSelected)
              val sub =
                listOfNotNull(
                  track.language?.takeIf { it.isNotBlank() }?.uppercase(),
                  track.codecLabel?.takeIf { it.isNotBlank() },
                  when {
                    selected -> "Selected"
                    !track.isSupported -> "Decoder fallback"
                    else -> "Available"
                  },
                ).joinToString(" · ")
              PlayerSettingsSelectRow(
                title = track.label,
                subtitle = sub,
                selected = selected,
                enabled = true,
                onClick = {
                  onSelectAudioTrack(track)
                  onDismiss()
                },
                modifier = Modifier.testTag("audio_track_item_$idx"),
              )
            }
          }
        }
      }

      if (audioStreamVariants.size > 1) {
        val activeKey = activeStreamUrl?.let { com.example.data.stream.StreamRank.dedupeKey(it) }.orEmpty()
        Column {
          PlayerSettingsSectionHeader("Audio Streams (${audioStreamVariants.size})")
          PlayerSettingsGroupedCard {
            audioStreamVariants.forEachIndexed { idx, variant ->
              if (idx > 0) PlayerSettingsDivider()
              val isCurrent =
                activeKey.isNotEmpty() &&
                  com.example.data.stream.StreamRank.dedupeKey(variant.stream.url) == activeKey
              val langs =
                variant.parsedDetails?.audioLanguages
                  ?.takeIf { it.isNotEmpty() }
                  ?.joinToString(" · ")
                  ?: variant.title.ifBlank { variant.sourceName }
              val sub =
                listOfNotNull(
                  variant.qualityBadge.takeIf { it.isNotBlank() },
                  variant.parsedDetails?.fileSizeBadge ?: variant.parsedDetails?.bitrateBadge,
                  variant.sourceName.takeIf { it.isNotBlank() },
                  if (isCurrent) "Playing" else null,
                ).joinToString(" · ")
              PlayerSettingsSelectRow(
                title = langs,
                subtitle = sub,
                selected = isCurrent,
                enabled = true,
                onClick = {
                  if (!isCurrent) onSelectAudioStreamVariant(variant)
                  onDismiss()
                },
                modifier = Modifier.testTag("audio_stream_variant_$idx"),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun PlayerQualityDialog(
  resolvedStreams: List<ResolvedStream>,
  selectedStreamIndex: Int,
  currentQuality: StreamQuality,
  audioTracks: List<AudioTrackOption>,
  selectedAudioTrackId: String?,
  onSelectStreamSource: (Int) -> Unit,
  onSelectQuality: (StreamQuality) -> Unit,
  onSelectAudioTrack: (AudioTrackOption?) -> Unit,
  groupedQualityVariants: List<VodStreamItem> = emptyList(),
  activeStreamUrl: String? = null,
  videoTracks: List<VideoTrackOption> = emptyList(),
  selectedVideoTrackId: String? = null,
  onSelectVodQualityVariant: (VodStreamItem) -> Unit = {},
  onSelectVideoTrack: (VideoTrackOption?) -> Unit = {},
  onVolumeChanged: (Float) -> Unit = {},
  onOpenKeypad: (() -> Unit)? = null,
  onOpenSleepTimer: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
  val coroutineScope = rememberCoroutineScope()

  PlayerGroupedModalShell(
    title = "Player Settings",
    subtitle = "Resolution ceiling, audio output, and tools",
    onDismiss = onDismiss,
    headerContent = {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
        border = null,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          listOf(
            0 to ("Resolution" to SolarIcons.Linear.HdBadge),
            1 to ("Audio" to SolarIcons.Linear.Audio),
          ).forEach { (tabIdx, pair) ->
            val (label, icon) = pair
            val selected = pagerState.currentPage == tabIdx
            val activeSurface = if (colors.isDark) Color(0xFF3A3A3C) else Color.White
            val activeFg = if (colors.isDark) Color.White else colors.textPrimary
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(11.dp))
                  .clickable { coroutineScope.launch { pagerState.animateScrollToPage(tabIdx) } }
                  .testTag("player_settings_tab_$tabIdx"),
              shape = RoundedCornerShape(11.dp),
              color = if (selected) activeSurface else Color.Transparent,
              border = null,
              shadowElevation = if (selected) 2.dp else 0.dp,
            ) {
              Row(
                modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = label,
                  tint = if (selected) colors.accentBlue else colors.textSecondary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = label,
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                  color = if (selected) activeFg else colors.textSecondary,
                )
              }
            }
          }
        }
      }
    },
  ) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxWidth().height(340.dp).testTag("player_settings_pager"),
    ) { page ->
      if (page == 0) {
        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          if (onOpenKeypad != null || onOpenSleepTimer != null) {
            Column {
              PlayerSettingsSectionHeader("Quick Tools")
              PlayerSettingsGroupedCard {
                if (onOpenKeypad != null) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                          onDismiss()
                          onOpenKeypad()
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Dialpad,
                      contentDescription = null,
                      tint = colors.accentBlue,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = "Channel Keypad",
                      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                      color = if (colors.isDark) Color.White else colors.textPrimary,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "Enter #",
                      style = MaterialTheme.typography.labelMedium,
                      color = colors.textSecondary,
                    )
                  }
                }
                if (onOpenKeypad != null && onOpenSleepTimer != null) {
                  PlayerSettingsDivider(startIndent = 50.dp)
                }
                if (onOpenSleepTimer != null) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                          onDismiss()
                          onOpenSleepTimer()
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Icon(
                      imageVector = SolarIcons.Linear.Moon,
                      contentDescription = null,
                      tint = colors.accentBlue,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = "Sleep Timer",
                      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                      color = if (colors.isDark) Color.White else colors.textPrimary,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "Configure",
                      style = MaterialTheme.typography.labelMedium,
                      color = colors.textSecondary,
                    )
                  }
                }
              }
            }
          }

          if (resolvedStreams.isNotEmpty()) {
            Column {
              PlayerSettingsSectionHeader("Stream Sources")
              PlayerSettingsGroupedCard {
                resolvedStreams.forEachIndexed { idx, stream ->
                  if (idx > 0) PlayerSettingsDivider()
                  PlayerSettingsSelectRow(
                    title = stream.label,
                    subtitle = stream.subtitle,
                    selected = idx == selectedStreamIndex,
                    onClick = {
                      onSelectStreamSource(idx)
                      onDismiss()
                    },
                  )
                }
              }
            }
          }

          Column {
            val sectionHeader =
              when {
                groupedQualityVariants.size > 1 -> "Video Resolution (${groupedQualityVariants.size})"
                videoTracks.size > 1 -> "Video Resolution (HLS)"
                else -> "Video Resolution"
              }
            PlayerSettingsSectionHeader(sectionHeader)
            PlayerSettingsGroupedCard {
              when {
                groupedQualityVariants.size > 1 -> {
                  val selectedVariantIdx =
                    groupedQualityVariants.indexOfFirst {
                      !activeStreamUrl.isNullOrBlank() && activeStreamUrl == it.stream.url
                    }
                  groupedQualityVariants.forEachIndexed { idx, variant ->
                    if (idx > 0) PlayerSettingsDivider()
                    val variantSelected = idx == selectedVariantIdx
                    val metaSub =
                      listOfNotNull(
                        variant.parsedDetails?.fileSizeBadge,
                        variant.formatLabel,
                        variant.parsedDetails?.audioLanguages?.firstOrNull(),
                      ).joinToString(" · ").ifBlank { null }
                    PlayerSettingsSelectRow(
                      title = variant.qualityBadge,
                      subtitle = metaSub,
                      selected = variantSelected,
                      onClick = {
                        onSelectVodQualityVariant(variant)
                        onDismiss()
                      },
                      modifier = Modifier.testTag("resolution_variant_item_$idx"),
                    )
                  }
                }
                videoTracks.size > 1 -> {
                  val isAutoMode =
                    selectedVideoTrackId == null ||
                      videoTracks.none { it.id == selectedVideoTrackId }
                  val autoPlayingTrack =
                    if (isAutoMode) videoTracks.firstOrNull { it.isSelected } else null
                  val autoSubtitle =
                    if (autoPlayingTrack != null) {
                      "Adaptive · Playing ${autoPlayingTrack.label}"
                    } else {
                      "Adaptive stream quality"
                    }
                  PlayerSettingsSelectRow(
                    title = "Auto",
                    subtitle = autoSubtitle,
                    selected = isAutoMode,
                    onClick = {
                      onSelectVideoTrack(null)
                      onDismiss()
                    },
                    modifier = Modifier.testTag("resolution_hls_auto"),
                  )
                  videoTracks.forEachIndexed { idx, track ->
                    PlayerSettingsDivider()
                    val kbps = if (track.bitrate > 0) "${track.bitrate / 1000} kbps" else null
                    val selected = !isAutoMode && selectedVideoTrackId == track.id
                    val statusText =
                      when {
                        selected -> "Selected"
                        isAutoMode && autoPlayingTrack?.id == track.id -> "Active via Auto"
                        track.isSupported -> "Available"
                        else -> "Unsupported"
                      }
                    val sub = listOfNotNull(kbps, statusText).joinToString(" · ")
                    PlayerSettingsSelectRow(
                      title = track.label,
                      subtitle = sub,
                      selected = selected,
                      enabled = track.isSupported,
                      onClick = {
                        onSelectVideoTrack(track)
                        onDismiss()
                      },
                      modifier = Modifier.testTag("resolution_hls_item_$idx"),
                    )
                  }
                }
                else -> {
                  StreamQuality.entries.forEachIndexed { idx, q ->
                    if (idx > 0) PlayerSettingsDivider()
                    PlayerSettingsSelectRow(
                      title = q.label,
                      selected = q == currentQuality,
                      onClick = {
                        onSelectQuality(q)
                        onDismiss()
                      },
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column {
            PlayerSettingsSectionHeader("Volume")
            AudioVolumeControlCard(onVolumeChanged = onVolumeChanged)
          }

          Column {
            PlayerSettingsSectionHeader(
              if (audioTracks.isEmpty()) "Audio Track" else "Audio Tracks (${audioTracks.size})"
            )
            PlayerSettingsGroupedCard {
              val autoAudio = selectedAudioTrackId == null
              PlayerSettingsSelectRow(
                title = "Auto (Default Audio)",
                subtitle = "Use the stream's primary language track",
                selected = autoAudio,
                onClick = {
                  onSelectAudioTrack(null)
                  onDismiss()
                },
              )

              if (audioTracks.isEmpty()) {
                PlayerSettingsDivider()
                Text(
                  text = "Only one default audio track was detected. Use the volume slider above to adjust level.",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                  modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                )
              } else {
                audioTracks.forEach { track ->
                  PlayerSettingsDivider()
                  val selected =
                    selectedAudioTrackId == track.id ||
                      (selectedAudioTrackId == null && track.isSelected)
                  val sub =
                    listOfNotNull(
                      track.language?.takeIf { it.isNotBlank() }?.uppercase(),
                      track.codecLabel?.takeIf { it.isNotBlank() },
                      when {
                        selected -> "Selected"
                        !track.isSupported -> "Decoder fallback"
                        else -> "Available"
                      },
                    ).joinToString(" · ")
                  PlayerSettingsSelectRow(
                    title = track.label,
                    subtitle = sub,
                    selected = selected,
                    enabled = true,
                    onClick = {
                      onSelectAudioTrack(track)
                      onDismiss()
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun PlayerSourcesDialog(
  resolvedStreams: List<ResolvedStream>,
  selectedStreamIndex: Int,
  onSelectStreamSource: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  PlayerGroupedModalShell(
    title = "Stream Sources",
    subtitle = "${resolvedStreams.size} stream${if (resolvedStreams.size == 1) "" else "s"} available",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      PlayerSettingsSectionHeader("Available Mirrors")
      PlayerSettingsGroupedCard {
        resolvedStreams.forEachIndexed { idx, stream ->
          if (idx > 0) PlayerSettingsDivider()
          PlayerSettingsSelectRow(
            title = VodStreamParser.stripEmojisAndSymbols(stream.label).ifBlank { stream.label },
            subtitle = VodStreamParser.stripEmojisAndSymbols(stream.subtitle).ifBlank { stream.subtitle },
            selected = idx == selectedStreamIndex,
            onClick = {
              onSelectStreamSource(idx)
              onDismiss()
            },
            modifier = Modifier.testTag("stream_source_item_$idx"),
          )
        }
      }
    }
  }
}

@Composable
internal fun PlayerSleepTimerDialog(
  sleepTimerMinutes: Int?,
  onSelectSleepTimer: (Int?) -> Unit,
  onDismiss: () -> Unit,
) {
  PlayerGroupedModalShell(
    title = "Sleep Timer",
    subtitle = "Automatically stop playback after a set duration",
    onDismiss = onDismiss,
  ) {
    val options =
      listOf(
        null to "Off",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        60 to "60 minutes",
      )
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      PlayerSettingsSectionHeader("Timer Duration")
      PlayerSettingsGroupedCard {
        options.forEachIndexed { idx, (mins, label) ->
          if (idx > 0) PlayerSettingsDivider()
          PlayerSettingsSelectRow(
            title = label,
            selected = mins == sleepTimerMinutes,
            onClick = {
              onSelectSleepTimer(mins)
              onDismiss()
            },
          )
        }
      }
    }
  }
}

@Composable
internal fun PlayerSubtitlesDialog(
  subtitleTracks: List<SubtitleTrackOption>,
  selectedSubtitleTrackId: String?,
  subtitleStyle: SubtitleStyleConfig,
  livePreviewText: String? = null,
  addonSubtitles: List<AddonSubtitleOption> = emptyList(),
  isLoadingAddonSubtitles: Boolean = false,
  downloadingAddonSubId: String? = null,
  addonSubtitlesError: String? = null,
  onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit,
  onUpdateSubtitleStyle: (SubtitleStyleConfig) -> Unit,
  onLoadLocalSubtitle: () -> Unit = {},
  onRefreshAddonSubtitles: () -> Unit = {},
  onSelectAddonSubtitle: (AddonSubtitleOption) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val embeddedTracks = remember(subtitleTracks) { subtitleTracks.filter { !it.isExternal } }
  val externalTracks = remember(subtitleTracks) { subtitleTracks.filter { it.isExternal } }
  val activeTrack = subtitleTracks.firstOrNull { it.id == selectedSubtitleTrackId }
  val isExternalActive = activeTrack?.isExternal == true
  val groupedAddonSubs =
    remember(addonSubtitles, subtitleStyle.preferredLanguage, subtitleStyle.secondaryPreferredLanguage) {
      PlayerStartupSubtitles.groupAddonSubtitles(
        items = addonSubtitles,
        preferredLanguage = subtitleStyle.preferredLanguage,
        secondaryPreferredLanguage = subtitleStyle.secondaryPreferredLanguage,
      )
    }
  val totalDedupedAddonCount = remember(groupedAddonSubs) { groupedAddonSubs.sumOf { it.second.size } }
  val previewDisplayText =
    when {
      !livePreviewText.isNullOrBlank() -> livePreviewText
      activeTrack != null && activeTrack.isExternal ->
        "✓ Active: ${activeTrack.label} (${activeTrack.sourceLabel ?: "External"})"
      activeTrack != null ->
        "✓ Active: ${activeTrack.label} (Embedded)"
      else -> "Subtitles off — select a track to preview"
    }

  PlayerGroupedModalShell(
    title = if (subtitleTracks.isEmpty()) "Subtitles" else "Subtitles (${subtitleTracks.size})",
    subtitle = "Choose subtitle track, customize styling, and sync timing",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .testTag("player_subtitles_dialog"),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Live Preview Box (shows real active cue text or applied-status indicator)
      Column {
        PlayerSettingsSectionHeader("Live Preview")
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(74.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(Color(0xFF0A0A0E)),
        ) {
          val bgAlpha = (subtitleStyle.bgOpacityPercent.coerceIn(0, 100) / 100f)
          val bottomPadDp = ((subtitleStyle.bottomOffsetPercent.coerceIn(0, 25) / 25f) * 26f + 6f).dp
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = bgAlpha),
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPadDp),
          ) {
            Text(
              text = previewDisplayText,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  fontSize = subtitleStyle.fontSize.previewSp.sp,
                  fontWeight = FontWeight.Medium,
                  shadow =
                    androidx.compose.ui.graphics.Shadow(
                      color = Color.Black,
                      offset = androidx.compose.ui.geometry.Offset(1f, 1f),
                      blurRadius = 3f,
                    ),
                ),
              color =
                if (activeTrack == null && livePreviewText.isNullOrBlank()) {
                  Color(subtitleStyle.textColorHex.toInt()).copy(alpha = 0.72f)
                } else {
                  Color(subtitleStyle.textColorHex.toInt())
                },
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
          }
        }
      }

      // Track Selection (embedded tracks kept intact separately from loaded external tracks)
      Column {
        val trackHeader =
          when {
            embeddedTracks.isEmpty() && externalTracks.isEmpty() -> "Subtitle Track"
            externalTracks.isEmpty() -> "Subtitle Tracks (${embeddedTracks.size} Embedded)"
            embeddedTracks.isEmpty() -> "Subtitle Tracks (${externalTracks.size} Loaded)"
            else -> "Subtitle Tracks (${embeddedTracks.size} Embedded · ${externalTracks.size} Loaded)"
          }
        PlayerSettingsSectionHeader(trackHeader)
        PlayerSettingsGroupedCard {
          PlayerSettingsSelectRow(
            title = "Off",
            subtitle = "Hide subtitles",
            selected = selectedSubtitleTrackId == null,
            onClick = { onSelectSubtitleTrack(null) },
            modifier = Modifier.testTag("subtitle_track_off"),
          )
          if (embeddedTracks.isEmpty() && externalTracks.isEmpty()) {
            PlayerSettingsDivider()
            Text(
              text = "No embedded or external subtitles detected for this stream yet.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            )
          } else {
            embeddedTracks.forEachIndexed { idx, track ->
              PlayerSettingsDivider()
              val selected = selectedSubtitleTrackId == track.id
              val sub =
                listOfNotNull(
                  track.language?.takeIf { it.isNotBlank() }?.uppercase(),
                  "Embedded",
                  if (selected) "Active" else null,
                ).joinToString(" · ")
              PlayerSettingsSelectRow(
                title = track.label,
                subtitle = sub.ifBlank { null },
                selected = selected,
                onClick = { onSelectSubtitleTrack(track) },
                modifier = Modifier.testTag("subtitle_track_item_$idx"),
              )
            }
            externalTracks.forEachIndexed { idx, track ->
              PlayerSettingsDivider()
              val selected = selectedSubtitleTrackId == track.id
              val sub =
                listOfNotNull(
                  track.language?.takeIf { it.isNotBlank() }?.uppercase(),
                  track.sourceLabel?.takeIf { it.isNotBlank() } ?: "External",
                  if (selected) "Active" else null,
                ).joinToString(" · ")
              PlayerSettingsSelectRow(
                title = track.label,
                subtitle = sub.ifBlank { null },
                selected = selected,
                onClick = { onSelectSubtitleTrack(track) },
                modifier = Modifier.testTag("external_subtitle_track_item_$idx"),
              )
            }
          }
          PlayerSettingsDivider()
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onLoadLocalSubtitle)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("load_local_subtitle_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(colors.accentBlue.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Add,
                contentDescription = "Load local subtitle file",
                tint = colors.accentBlue,
                modifier = Modifier.size(18.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Load Local Subtitle (.srt / .vtt)",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accentBlue,
              )
              Text(
                text = "Pick a subtitle file from device storage",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
              )
            }
          }
        }
      }

      // From Addons (Stremio subtitle addons — normalized, deduplicated, sorted)
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          PlayerSettingsSectionHeader(
            if (totalDedupedAddonCount == 0) "From Addons" else "From Addons ($totalDedupedAddonCount)",
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onRefreshAddonSubtitles,
            enabled = !isLoadingAddonSubtitles,
            modifier = Modifier.testTag("refresh_addon_subtitles_button"),
          ) {
            if (isLoadingAddonSubtitles) {
              CircularProgressIndicator(
                color = colors.accentBlue,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                imageVector = SolarIcons.Linear.Refresh,
                contentDescription = "Refresh addon subtitles",
                tint = colors.accentBlue,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
        PlayerSettingsGroupedCard {
          when {
            isLoadingAddonSubtitles && totalDedupedAddonCount == 0 -> {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(
                  color = colors.accentBlue,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Querying enabled subtitle addons…",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                )
              }
            }
            totalDedupedAddonCount == 0 -> {
              Text(
                text =
                  addonSubtitlesError
                    ?: "No addon subtitles found for this title. Enable a Stremio subtitle addon (e.g. OpenSubtitles v3) or tap Refresh.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
              )
            }
            else -> {
              var renderedAny = false
              groupedAddonSubs.forEach { (languageLabel, items) ->
                if (renderedAny) PlayerSettingsDivider()
                renderedAny = true
                val countsByAddon = items.groupingBy { it.addonName }.eachCount()
                val seenPerAddon = mutableMapOf<String, Int>()
                Text(
                  text = "$languageLabel (${items.size})",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.6.sp,
                    ),
                  color = colors.textTertiary,
                  modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                )
                items.forEachIndexed { idx, subItem ->
                  if (idx > 0) PlayerSettingsDivider()
                  val isDownloading = downloadingAddonSubId == subItem.id
                  val isActive = selectedSubtitleTrackId == subItem.id
                  val badge = if (subItem.isVtt) "VTT" else "SRT"
                  val addonOrdinal = (seenPerAddon[subItem.addonName] ?: 0) + 1
                  seenPerAddon[subItem.addonName] = addonOrdinal
                  val variantSuffix =
                    if ((countsByAddon[subItem.addonName] ?: 1) > 1) " #$addonOrdinal" else ""
                  PlayerSettingsSelectRow(
                    title = "${subItem.langLabel} · $badge$variantSuffix",
                    subtitle =
                      when {
                        isDownloading -> "Downloading from ${subItem.addonName}…"
                        isActive -> "${subItem.addonName} · Active"
                        else -> subItem.addonName
                      },
                    selected = isActive,
                    onClick = { if (!isDownloading) onSelectAddonSubtitle(subItem) },
                    modifier = Modifier.testTag("addon_subtitle_item_${subItem.langCode}_$idx"),
                  )
                }
              }
            }
          }
        }
      }

      // Style Controls
      Column {
        PlayerSettingsSectionHeader("Style")
        PlayerSettingsGroupedCard {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Font Size pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Font size",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (colors.isDark) Color.White else colors.textPrimary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SubtitleFontSize.entries.forEach { sizeOption ->
                  val active = subtitleStyle.fontSize == sizeOption
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color =
                      if (active) colors.accentBlue
                      else if (colors.isDark) Color.White.copy(alpha = 0.08f)
                      else Color.Black.copy(alpha = 0.06f),
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                          onUpdateSubtitleStyle(subtitleStyle.copy(fontSize = sizeOption))
                        }
                        .testTag("subtitle_size_${sizeOption.name.lowercase()}"),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = sizeOption.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color =
                          if (active) contrastingOnColor(colors.accentBlue)
                          else if (colors.isDark) Color.White
                          else colors.textPrimary,
                      )
                    }
                  }
                }
              }
            }

            PlayerSettingsDivider()

            // Text Color Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Text color",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (colors.isDark) Color.White else colors.textPrimary,
              )
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SUBTITLE_TEXT_COLOR_SWATCHES.forEach { (label, hex) ->
                  val active = subtitleStyle.textColorHex == hex
                  Box(
                    modifier =
                      Modifier.size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                          onUpdateSubtitleStyle(subtitleStyle.copy(textColorHex = hex))
                        }
                        .testTag("subtitle_color_${label.lowercase().replace(' ', '_')}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier.size(30.dp)
                          .clip(CircleShape)
                          .background(Color(hex.toInt())),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (active) {
                        Box(
                          modifier =
                            Modifier.size(11.dp)
                              .clip(CircleShape)
                              .background(Color(0xFF0A0A0E)),
                        )
                      }
                    }
                  }
                }
              }
            }

            PlayerSettingsDivider()

            // Background Opacity Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Background opacity",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                )
                Text(
                  text = "${subtitleStyle.bgOpacityPercent}%",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = colors.accentBlue,
                )
              }
              Slider(
                value = subtitleStyle.bgOpacityPercent.toFloat(),
                onValueChange = { v ->
                  onUpdateSubtitleStyle(subtitleStyle.copy(bgOpacityPercent = v.roundToInt().coerceIn(0, 100)))
                },
                valueRange = 0f..100f,
                colors =
                  SliderDefaults.colors(
                    thumbColor = colors.accentBlue,
                    activeTrackColor = colors.accentBlue,
                    inactiveTrackColor =
                      if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.hairline,
                  ),
                modifier = Modifier.fillMaxWidth().testTag("subtitle_bg_opacity_slider"),
              )
            }

            // Bottom Offset Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Vertical bottom offset",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                )
                Text(
                  text = "${subtitleStyle.bottomOffsetPercent}%",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = colors.accentBlue,
                )
              }
              Slider(
                value = subtitleStyle.bottomOffsetPercent.toFloat(),
                onValueChange = { v ->
                  onUpdateSubtitleStyle(subtitleStyle.copy(bottomOffsetPercent = v.roundToInt().coerceIn(0, 25)))
                },
                valueRange = 0f..25f,
                colors =
                  SliderDefaults.colors(
                    thumbColor = colors.accentBlue,
                    activeTrackColor = colors.accentBlue,
                    inactiveTrackColor =
                      if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.hairline,
                  ),
                modifier = Modifier.fillMaxWidth().testTag("subtitle_bottom_offset_slider"),
              )
            }
          }
        }
      }

      // Timing Sync (-0.5s / Reset / +0.5s)
      Column {
        PlayerSettingsSectionHeader("Timing Sync")
        PlayerSettingsGroupedCard {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "External subtitle offset",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (colors.isDark) Color.White else colors.textPrimary,
              )
              Text(
                text = formatSubtitleOffset(subtitleStyle.syncOffsetMs),
                style = MaterialTheme.typography.labelMedium.copy(
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                ),
                color = if (subtitleStyle.syncOffsetMs == 0L) colors.textSecondary else colors.accentBlue,
                modifier = Modifier.testTag("subtitle_sync_value"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val btnColor =
                if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
              val btnText = if (colors.isDark) Color.White else colors.textPrimary
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = btnColor,
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onUpdateSubtitleStyle(
                        subtitleStyle.copy(syncOffsetMs = (subtitleStyle.syncOffsetMs - 500L).coerceIn(-30_000L, 30_000L))
                      )
                    }
                    .testTag("subtitle_sync_minus"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "-0.5s",
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.SemiBold,
                    ),
                    color = btnText,
                  )
                }
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (subtitleStyle.syncOffsetMs != 0L) colors.accentBlue.copy(alpha = 0.18f) else btnColor,
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onUpdateSubtitleStyle(subtitleStyle.copy(syncOffsetMs = 0L))
                    }
                    .testTag("subtitle_sync_reset"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (subtitleStyle.syncOffsetMs != 0L) colors.accentBlue else btnText,
                  )
                }
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = btnColor,
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onUpdateSubtitleStyle(
                        subtitleStyle.copy(syncOffsetMs = (subtitleStyle.syncOffsetMs + 500L).coerceIn(-30_000L, 30_000L))
                      )
                    }
                    .testTag("subtitle_sync_plus"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "+0.5s",
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.SemiBold,
                    ),
                    color = btnText,
                  )
                }
              }
            }
            Text(
              text =
                if (isExternalActive) "Shifting live .srt / .vtt cue timestamps immediately."
                else "Timing offset is ready for local and addon .srt / .vtt subtitles.",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun PlayerSpeedDialog(
  currentSpeed: Float,
  onSelectSpeed: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  PlayerGroupedModalShell(
    title = "Playback Speed",
    subtitle = "Hold anywhere on the video to temporarily play at 2x",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .testTag("player_speed_dialog"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      PlayerSettingsSectionHeader("Speed Multiplier")
      PlayerSettingsGroupedCard {
        PLAYBACK_SPEED_OPTIONS.forEachIndexed { idx, speed ->
          if (idx > 0) PlayerSettingsDivider()
          val selected = abs(currentSpeed - speed) < 0.01f
          val speedLabel = formatPlaybackSpeed(speed)
          PlayerSettingsSelectRow(
            title = if (abs(speed - 1f) < 0.01f) "1x (Normal)" else speedLabel,
            subtitle =
              when {
                abs(speed - 2f) < 0.01f -> "Fastest · also available via hold-to-2x"
                abs(speed - 1f) < 0.01f -> "Default playback speed"
                speed < 1f -> "Slower playback"
                else -> "Faster playback"
              },
            selected = selected,
            onClick = {
              onSelectSpeed(speed)
              onDismiss()
            },
            modifier = Modifier.testTag("playback_speed_${speedLabel.replace('.', '_')}"),
          )
        }
      }
    }
  }
}

