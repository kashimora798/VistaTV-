package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodLibraryItem
import com.example.data.addon.WatchStatus
import com.example.ui.components.SolarIcons
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor

internal enum class LibraryPrimaryTab(val label: String) {
  LIST("List"),
  DOWNLOADS("Downloads"),
  FAVORITES("Favorites"),
  HISTORY("History"),
}

internal enum class LibraryStatusTab(
  val label: String,
  val statusMatch: WatchStatus? = null,
) {
  ALL("All"),
  WATCHING("Watching", WatchStatus.WATCHING),
  COMPLETED("Completed", WatchStatus.COMPLETED),
  REWATCHING("Rewatching", WatchStatus.REWATCHING),
  PLAN_TO_WATCH("Plan to Watch", WatchStatus.PLAN_TO_WATCH),
  ON_HOLD("On Hold", WatchStatus.ON_HOLD),
  DROPPED("Dropped", WatchStatus.DROPPED),
}

internal enum class LibrarySortMode(val label: String) {
  RECENT("Recently Added"),
  TITLE_AZ("Title A–Z"),
  RATING("Highest Rated"),
  PROGRESS("Progress"),
}

internal data class LibraryEntry(
  val key: String,
  val id: String,
  val type: String,
  val title: String,
  val posterUrl: String?,
  val backgroundUrl: String?,
  val logoUrl: String?,
  val year: String?,
  val rating: Double?,
  val ratingLabel: String?,
  val overview: String?,
  val status: WatchStatus?,
  val progressFraction: Float,
  val episodeTag: String?,
  val isFavorite: Boolean,
  val isDownloaded: Boolean,
  val inLibrary: Boolean,
  val inHistory: Boolean,
  val addedAtMs: Long,
  val libraryItem: VodLibraryItem? = null,
  val continueItem: ContinueWatchingItem? = null,
  val downloadItem: VodDownloadItem? = null,
) {
  val hasResumeProgress: Boolean
    get() = progressFraction > 0.01f && progressFraction < 0.98f

  val isCompleted: Boolean
    get() = status == WatchStatus.COMPLETED || progressFraction >= 0.98f

  fun toVodLibraryItem(): VodLibraryItem =
    libraryItem
      ?: VodLibraryItem(
        id = id,
        type = type,
        name = title,
        poster = posterUrl,
        background = backgroundUrl,
        logo = logoUrl,
        year = year,
        rating = ratingLabel,
        overview = overview,
        isFavorite = isFavorite,
        addedAtMs = addedAtMs,
      )
}

internal val LibraryHeartFilled: ImageVector by lazy {
  ImageVector.Builder(
    name = "LibraryHeartFilled",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(fill = SolidColor(Color.White)) {
      moveTo(12f, 21.35f)
      lineTo(10.55f, 20.03f)
      curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
      curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
      curveTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
      curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
      curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
      curveTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.04f)
      lineTo(12f, 21.35f)
      close()
    }
  }.build()
}

internal val LibraryHeartOutline: ImageVector by lazy {
  ImageVector.Builder(
    name = "LibraryHeartOutline",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(
      fill = null,
      stroke = SolidColor(Color.White),
      strokeLineWidth = 1.9f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
    ) {
      moveTo(20.84f, 4.61f)
      curveTo(19.3f, 3.07f, 16.8f, 3.07f, 15.26f, 4.61f)
      lineTo(12f, 7.87f)
      lineTo(8.74f, 4.61f)
      curveTo(7.2f, 3.07f, 4.7f, 3.07f, 3.16f, 4.61f)
      curveTo(1.62f, 6.15f, 1.62f, 8.65f, 3.16f, 10.19f)
      lineTo(12f, 19.03f)
      lineTo(20.84f, 10.19f)
      curveTo(22.38f, 8.65f, 22.38f, 6.15f, 20.84f, 4.61f)
      close()
    }
  }.build()
}

internal val LibrarySortIcon: ImageVector by lazy {
  ImageVector.Builder(
    name = "LibrarySortIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(
      fill = null,
      stroke = SolidColor(Color.White),
      strokeLineWidth = 2.1f,
      strokeLineCap = StrokeCap.Round,
    ) {
      moveTo(4f, 6.5f)
      lineTo(20f, 6.5f)
      moveTo(7f, 12f)
      lineTo(17f, 12f)
      moveTo(10f, 17.5f)
      lineTo(14f, 17.5f)
    }
  }.build()
}

internal val LibraryRoseAccent = Color(0xFFFB7185)
internal val LibraryGoldAccent = Color(0xFFFCD34D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryDetailSheetOverlay(
  entry: LibraryEntry?,
  imageLoader: ImageLoader,
  onPlayOrResume: (LibraryEntry) -> Unit,
  onOpenDetails: (LibraryEntry) -> Unit,
  onSetStatus: (LibraryEntry, WatchStatus?) -> Unit,
  onToggleFavorite: (LibraryEntry) -> Unit,
  onRemove: (LibraryEntry) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = NovaTheme.colors
  val isVisible = entry != null
  BackHandler(enabled = isVisible) { onDismiss() }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = isVisible,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.68f else 0.42f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            )
            .testTag("library_detail_backdrop"),
      )
    }

    AnimatedVisibility(
      visible = isVisible,
      enter =
        slideInVertically(
          animationSpec =
            spring(
              dampingRatio = 0.84f,
              stiffness = Spring.StiffnessMediumLow,
            ),
        ) { it } + fadeIn(tween(180)),
      exit =
        slideOutVertically(animationSpec = tween(220)) { it } +
          fadeOut(tween(150)),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      val current = entry ?: return@AnimatedVisibility
      val sheetBg =
        if (colors.isDark) Color(0xFF101014).copy(alpha = 0.96f)
        else colors.surfaceCard.copy(alpha = 0.98f)
      val sheetBorder =
        if (colors.isDark) Color.White.copy(alpha = 0.11f)
        else colors.hairline
      val chipBg =
        if (colors.isDark) Color.White.copy(alpha = 0.08f)
        else colors.canvas.copy(alpha = 0.72f)

      Surface(
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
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
            .testTag("library_detail_sheet"),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 20.dp)
              .padding(top = 12.dp, bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Handle bar
          Box(
            modifier =
              Modifier.width(40.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.textSecondary.copy(alpha = 0.35f))
                .align(Alignment.CenterHorizontally),
          )

          // Top poster + metadata row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Box(
              modifier =
                Modifier.width(84.dp)
                  .height(122.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(
                    Brush.linearGradient(
                      listOf(colors.accentBlue.copy(alpha = 0.25f), colors.surfaceCard),
                    ),
                  )
                  .clickable { onOpenDetails(current) }
                  .testTag("library_sheet_poster"),
            ) {
              val artwork = current.posterUrl ?: current.backgroundUrl
              if (!artwork.isNullOrBlank()) {
                AsyncImage(
                  model = artwork,
                  imageLoader = imageLoader,
                  contentDescription = current.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Icon(
                  imageVector = SolarIcons.Linear.ClapperboardPlay,
                  contentDescription = null,
                  tint = colors.textSecondary,
                  modifier = Modifier.size(28.dp).align(Alignment.Center),
                )
              }
            }

            Column(
              modifier = Modifier.weight(1f).padding(top = 2.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = chipBg,
                ) {
                  Text(
                    text = current.type.replaceFirstChar { it.uppercase() },
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
                if (current.ratingLabel != null) {
                  Text(
                    text = "★ ${current.ratingLabel}",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                    color = if (colors.isDark) LibraryGoldAccent else Color(0xFFB45309),
                  )
                }
                if (!current.year.isNullOrBlank()) {
                  Text(
                    text = current.year,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = colors.textSecondary,
                  )
                }
              }

              Text(
                text = current.title,
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    lineHeight = 24.sp,
                  ),
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )

              val tagline =
                current.episodeTag
                  ?: current.status?.label
                  ?: if (current.isDownloaded) "Saved to Downloads" else null
              if (!tagline.isNullOrBlank()) {
                Text(
                  text = tagline,
                  style =
                    MaterialTheme.typography.labelMedium.copy(
                      fontFamily = FontFamily.SansSerif,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  color = colors.accentBlue,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (current.progressFraction > 0.01f) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.textSecondary.copy(alpha = 0.2f)),
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxHeight()
                          .fillMaxWidth(current.progressFraction.coerceIn(0f, 1f))
                          .clip(RoundedCornerShape(999.dp))
                          .background(colors.accentBlue),
                    )
                  }
                  Text(
                    text = "${(current.progressFraction * 100f).toInt().coerceIn(1, 100)}% watched",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = colors.textSecondary,
                  )
                }
              }
            }
          }

          if (!current.overview.isNullOrBlank()) {
            Text(
              text = current.overview,
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontSize = 13.sp,
                  lineHeight = 19.sp,
                ),
              color = colors.textSecondary,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // Status switcher grid synced with all 6 WatchStatus tabs
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Status",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.2.sp,
                ),
              color = colors.textSecondary,
            )
            val statusOptions =
              listOf(
                WatchStatus.WATCHING to "Watching",
                WatchStatus.COMPLETED to "Completed",
                WatchStatus.REWATCHING to "Rewatching",
                WatchStatus.PLAN_TO_WATCH to "Plan to Watch",
                WatchStatus.ON_HOLD to "On Hold",
                WatchStatus.DROPPED to "Dropped",
              )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              maxItemsInEachRow = 3,
            ) {
              statusOptions.forEach { (status, label) ->
                val selected = current.status == status
                val pillBg = if (selected) colors.accentBlue else chipBg
                val pillFg =
                  if (selected) contrastingOnColor(colors.accentBlue) else colors.textPrimary
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = pillBg,
                  border =
                    if (selected) null
                    else BorderStroke(0.75.dp, sheetBorder),
                  modifier =
                    Modifier.weight(1f)
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        onSetStatus(current, if (selected) null else status)
                      }
                      .testTag("library_sheet_status_${status.name.lowercase()}"),
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = label,
                      style =
                        MaterialTheme.typography.labelSmall.copy(
                          fontFamily = FontFamily.SansSerif,
                          fontSize = 11.5.sp,
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                      color = pillFg,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }

          // Primary action buttons (Resume / Play, Favorite, Remove)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val primaryBg = if (colors.isDark) Color.White else colors.pillActiveBg
            val primaryFg = if (colors.isDark) Color.Black else colors.pillActiveFg
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = primaryBg,
              shadowElevation = 6.dp,
              modifier =
                Modifier.weight(1f)
                  .height(50.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable { onPlayOrResume(current) }
                  .testTag("library_sheet_play_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = SolarIcons.Bold.Play,
                  contentDescription = null,
                  tint = primaryFg,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = if (current.hasResumeProgress) "Resume" else "Play",
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontSize = 14.5.sp,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = primaryFg,
                )
              }
            }

            Surface(
              shape = CircleShape,
              color =
                if (current.isFavorite) LibraryRoseAccent.copy(alpha = 0.16f)
                else chipBg,
              border =
                BorderStroke(
                  0.85.dp,
                  if (current.isFavorite) LibraryRoseAccent.copy(alpha = 0.45f) else sheetBorder,
                ),
              modifier =
                Modifier.size(50.dp)
                  .clip(CircleShape)
                  .clickable { onToggleFavorite(current) }
                  .testTag("library_sheet_favorite_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (current.isFavorite) LibraryHeartFilled else LibraryHeartOutline,
                  contentDescription = if (current.isFavorite) "Remove favorite" else "Add to favorites",
                  tint = if (current.isFavorite) LibraryRoseAccent else colors.textPrimary,
                  modifier = Modifier.size(21.dp),
                )
              }
            }

            Surface(
              shape = CircleShape,
              color = chipBg,
              border = BorderStroke(0.85.dp, sheetBorder),
              modifier =
                Modifier.size(50.dp)
                  .clip(CircleShape)
                  .clickable { onRemove(current) }
                  .testTag("library_sheet_remove_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = SolarIcons.Linear.Trash,
                  contentDescription = "Remove from Library",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
