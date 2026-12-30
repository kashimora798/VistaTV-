package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Channel
import com.example.data.model.EpgProgram
import com.example.data.model.effectiveCategory
import com.example.data.parser.UniversalChannelCategorizer
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.SolarIcons
import com.example.ui.components.animateParallaxProgress
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberElasticParallaxState
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun GuideScreen(
  uiState: MainUiState,
  bottomContentPadding: PaddingValues,
  onSelectGuideCategory: (String) -> Unit,
  onPlayChannel: (Channel) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
  val nowBadgeFormat = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }

  val smartAuto = uiState.preferences.smartAutoCategorization
  val guideCategories =
    remember(uiState.channels, smartAuto) {
      val raw = uiState.channels.map { it.effectiveCategory(smartAuto) }.distinct()
      val sorted =
        if (smartAuto) UniversalChannelCategorizer.sortCategories(raw)
        else raw.sortedBy { it.lowercase() }
      listOf("All", "Favorites") + sorted
    }

  val filteredChannels =
    remember(uiState.channels, uiState.favorites, uiState.guideCategory, smartAuto) {
      when (uiState.guideCategory) {
        "All" -> uiState.channels
        "Favorites" -> uiState.favorites
        else -> uiState.channels.filter { it.effectiveCategory(smartAuto) == uiState.guideCategory }
      }
    }

  // Timeline anchored 1 hour before current hour to 5 hours ahead (6 hours total)
  val nowMs = uiState.currentTimeMs
  val timelineStartMs =
    remember(nowMs / 1800_000L) {
      Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.HOUR_OF_DAY, -1)
      }.timeInMillis
    }
  val timelineEndMs = timelineStartMs + 6 * 3600_000L
  val dpPerMinute = 4.2.dp
  val totalTimelineWidth = dpPerMinute * 360f
  val nowOffsetDp: Dp =
    dpPerMinute * (((nowMs - timelineStartMs).coerceAtLeast(0L) / 60_000f))

  val horizontalScrollState = rememberScrollState()
  val density = LocalDensity.current

  LaunchedEffect(Unit) {
    val targetPx = with(density) { (nowOffsetDp - 72.dp).coerceAtLeast(0.dp).toPx().toInt() }
    horizontalScrollState.scrollTo(targetPx)
  }

  val verticalListState = rememberLazyListState()
  val rawScrollProgress by remember {
    derivedStateOf {
      val idx = verticalListState.firstVisibleItemIndex
      val offset = verticalListState.firstVisibleItemScrollOffset
      if (idx > 0) 1f else (offset / 180f).coerceIn(0f, 1f)
    }
  }
  val scrollProgress by animateParallaxProgress(rawScrollProgress)

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(colors.canvas),
  ) {
    val parallax = rememberElasticParallaxState(maxHeight)

    if (colors.useGradientBackground) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(460.dp + parallax.stretchDp)
            .graphicsLayer {
              translationY = -scrollProgress * 75f
              alpha = 1f - (scrollProgress * 0.30f)
            }
            .background(
              Brush.verticalGradient(
                0.0f to colors.gradientAccent.copy(alpha = 0.68f),
                0.24f to colors.gradientAccent.copy(alpha = 0.40f),
                0.50f to colors.gradientAccent.copy(alpha = 0.14f),
                0.78f to colors.gradientAccent.copy(alpha = 0.03f),
                1.0f to Color.Transparent,
              )
            )
      )
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(180.dp)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.Transparent,
                  colors.gradientAccent.copy(alpha = 0.14f),
                )
              )
            )
      )
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .nestedScroll(parallax.nestedScrollConnection),
    ) {
      if (parallax.stretchDp > 0.dp) {
        Spacer(Modifier.height(parallax.stretchDp * 0.55f))
      }

      // Header with smooth scroll & overscroll parallax
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .graphicsLayer {
              translationY = (-scrollProgress * 16f) + (parallax.stretchFraction * 18f)
              val scale = 1f - (scrollProgress * 0.04f) + (parallax.stretchFraction * 0.03f)
              scaleX = scale
              scaleY = scale
            },
      ) {
        Text(
          text = "Guide",
          style = MaterialTheme.typography.displaySmall,
          color = colors.textPrimary,
        )
        Text(
          text =
            if (uiState.guideCategory == "All") "Today · All channels"
            else "Today · ${uiState.guideCategory}",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }

      // Category tabs
      LazyRow(
        modifier = Modifier.fillMaxWidth().iosHorizontalOverscroll(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(guideCategories, key = { it }, contentType = { "guide_cat" }) { cat ->
          val selected = cat == uiState.guideCategory
          val label = if (cat == "All") "All channels" else cat
          Surface(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelectGuideCategory(cat) }
                .testTag("guide_cat_${cat.lowercase().replace(" ", "_")}"),
            shape = RoundedCornerShape(14.dp),
            color = if (selected) colors.accentBlue else colors.surfaceCard,
            border =
              BorderStroke(
                1.dp,
                if (selected) colors.accentBlue else colors.buttonBorder,
              ),
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
              color = if (selected) contrastingOnColor(colors.accentBlue) else colors.textPrimary,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      // Time Ruler + Live Time Pill
      Row(
        modifier = Modifier.fillMaxWidth().height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Spacer(Modifier.width(126.dp))
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .iosHorizontalOverscroll()
              .horizontalScroll(horizontalScrollState),
        ) {
          Box(modifier = Modifier.width(totalTimelineWidth).fillMaxHeight()) {
            // 30-minute ticks
            for (slotIndex in 0 until 12) {
              val slotTime = timelineStartMs + slotIndex * 30 * 60_000L
              val xOffset = dpPerMinute * (slotIndex * 30f)
              Text(
                text = timeFormat.format(Date(slotTime)),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.offset(x = xOffset).align(Alignment.CenterStart),
              )
            }

            // Current time pill
            Surface(
              modifier =
                Modifier.offset(x = (nowOffsetDp - 24.dp).coerceAtLeast(0.dp))
                  .align(Alignment.CenterStart),
              shape = RoundedCornerShape(8.dp),
              color = colors.accentBlue,
            ) {
              Text(
                text = nowBadgeFormat.format(Date(nowMs)),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contrastingOnColor(colors.accentBlue),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      // Channel Rows + EPG Blocks with continuous vertical Now hairline
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
          state = verticalListState,
          modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
          contentPadding =
            PaddingValues(
              top = 6.dp,
              bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        items(filteredChannels, key = { "epg_${it.id}" }, contentType = { "guide_row" }) { channel ->
          val realPrograms = uiState.epgProgramsByChannelId[channel.id]
          val channelPrograms =
            remember(channel.id, channel.number, timelineStartMs, realPrograms) {
              val windowReal =
                realPrograms
                  ?.filter { it.endTimeMs > timelineStartMs && it.startTimeMs < timelineEndMs }
                  ?.sortedBy { it.startTimeMs }
                  ?.map { it.copy(channelNumber = channel.number) }
              if (!windowReal.isNullOrEmpty()) {
                windowReal
              } else {
                com.example.data.parser.EpgScheduleBuilder.buildGuideForChannel(
                  channelId = channel.id,
                  channelNumber = channel.number,
                  groupTitle = channel.groupTitle,
                  timelineStartMs = timelineStartMs,
                  timelineEndMs = timelineEndMs,
                  channelName = channel.name,
                  customDescription = channel.description,
                )
              }
            }

          GuideChannelRow(
            channel = channel,
            programs = channelPrograms,
            timelineStartMs = timelineStartMs,
            timelineEndMs = timelineEndMs,
            nowMs = nowMs,
            dpPerMinute = dpPerMinute,
            totalTimelineWidth = totalTimelineWidth,
            nowOffsetDp = nowOffsetDp,
            horizontalScrollState = horizontalScrollState,
            timeFormat = timeFormat,
            onChannelClick = { onPlayChannel(channel) },
          )
        }
      }
    }
    }
  }
}

@Composable
private fun GuideChannelRow(
  channel: Channel,
  programs: List<EpgProgram>,
  timelineStartMs: Long,
  timelineEndMs: Long,
  nowMs: Long,
  dpPerMinute: Dp,
  totalTimelineWidth: Dp,
  nowOffsetDp: Dp,
  horizontalScrollState: androidx.compose.foundation.ScrollState,
  timeFormat: SimpleDateFormat,
  onChannelClick: () -> Unit,
) {
  val colors = NovaTheme.colors

  Row(
    modifier = Modifier.fillMaxWidth().height(72.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Sticky left channel info with direct centered channel number (no pill; black in light mode, white in dark mode)
    Row(
      modifier =
        Modifier.width(126.dp)
          .fillMaxHeight()
          .clickable(onClick = onChannelClick)
          .padding(start = 8.dp, end = 6.dp)
          .testTag("guide_channel_${channel.number}"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.width(44.dp).fillMaxHeight(),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = channel.number.toString(),
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.6.sp,
              fontFeatureSettings = "tnum",
            ),
          color = if (colors.isDark) Color.White else Color.Black,
          textAlign = TextAlign.Center,
          maxLines = 1,
        )
      }
      ChannelLogoBox(channel = channel, width = 62.dp, height = 40.dp, cornerRadius = 10.dp)
    }

    // Horizontally synced EPG timeline track
    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxHeight()
          .iosHorizontalOverscroll()
          .horizontalScroll(horizontalScrollState),
    ) {
      Box(modifier = Modifier.width(totalTimelineWidth).fillMaxHeight()) {
        programs.forEach { prog ->
          val clampedStart = prog.startTimeMs.coerceAtLeast(timelineStartMs)
          val clampedEnd = prog.endTimeMs.coerceAtMost(timelineEndMs)
          val durationMin = ((clampedEnd - clampedStart) / 60_000f).coerceAtLeast(10f)
          val xOffset = dpPerMinute * ((clampedStart - timelineStartMs) / 60_000f)
          val blockWidth = (dpPerMinute * durationMin) - 4.dp
          val isAiring = prog.isAiring(nowMs)
          val isPast = prog.endTimeMs <= nowMs
          val timeRangeText =
            "${timeFormat.format(Date(prog.startTimeMs))} – ${timeFormat.format(Date(prog.endTimeMs))}"

          // Lighter tinted accent surface for the currently airing program
          val airingBg =
            lerp(colors.surfaceCard, colors.accentBlue, if (colors.isDark) 0.22f else 0.14f)

          Surface(
            modifier =
              Modifier.offset(x = xOffset)
                .width(blockWidth.coerceAtLeast(52.dp))
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onChannelClick),
            shape = RoundedCornerShape(12.dp),
            color = if (isAiring) airingBg else colors.surfaceCard,
            border =
              BorderStroke(
                width = if (isAiring) 1.4.dp else 1.dp,
                color = if (isAiring) colors.accentBlue.copy(alpha = 0.78f) else colors.buttonBorder,
              ),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp),
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = prog.title,
                style =
                  MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isAiring) FontWeight.Bold else FontWeight.SemiBold,
                  ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (isPast) {
                  Icon(
                    imageVector = SolarIcons.Linear.Replay,
                    contentDescription = "Earlier broadcast",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(12.dp),
                  )
                }
                Text(
                  text = timeRangeText,
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (isAiring) colors.accentBlue
                    else colors.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (isAiring && prog.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                  text = prog.description,
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Continuous vertical accent "Now" marker line
        Box(
          modifier =
            Modifier.offset(x = nowOffsetDp)
              .width(2.dp)
              .fillMaxHeight()
              .background(colors.accentBlue)
        )
      }
    }
  }
}
