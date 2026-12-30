package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.addon.VodDownloadItem
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.VistaFloatingSmartHeader
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.components.rememberSmartScrollHeaderState
import com.example.ui.theme.NovaTheme

@Composable
fun DownloadsScreen(
  downloadItems: List<VodDownloadItem>,
  bottomContentPadding: PaddingValues,
  onOpenSearch: () -> Unit,
  onOpenSettings: () -> Unit,
  onPlayDownload: (VodDownloadItem) -> Unit,
  onRemoveDownload: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val listState = rememberLazyListState()
  val headerVisibility =
    rememberSmartScrollHeaderState(
      firstVisibleIndexProvider = { listState.firstVisibleItemIndex },
      firstVisibleOffsetProvider = { listState.firstVisibleItemScrollOffset },
    )

  Box(modifier = modifier.fillMaxSize().background(colors.canvas)) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 0.dp,
          bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = "Downloads",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.textPrimary,
          modifier = Modifier.statusBarsPadding().padding(start = 2.dp, top = 62.dp, bottom = 4.dp),
        )
      }

    if (downloadItems.isEmpty()) {
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 84.dp, horizontal = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(64.dp)
                .clip(CircleShape)
                .background(colors.accentBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = SolarIcons.Linear.Download,
              contentDescription = null,
              tint = colors.accentBlue,
              modifier = Modifier.size(30.dp),
            )
          }
          Text(
            text = "No downloads yet",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
          )
          Text(
            text = "Save streams from any Movie or Series detail screen for quick access here.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      items(downloadItems, key = { "dl_${it.id}" }) { item ->
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = colors.surfaceCard,
          border = BorderStroke(1.dp, colors.hairline),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .clickable { onPlayDownload(item) }
              .testTag("download_item_${item.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.width(56.dp)
                  .height(82.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(colors.surfaceElevated),
            ) {
              if (!item.poster.isNullOrBlank()) {
                AsyncImage(
                  model = item.poster,
                  imageLoader = imageLoader,
                  contentDescription = item.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = colors.accentBlue.copy(alpha = 0.16f),
                ) {
                  Text(
                    text = item.qualityBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentBlue,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = colors.surfaceElevated,
                ) {
                  Text(
                    text = item.formatLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
            IconButton(onClick = { onPlayDownload(item) }) {
              Icon(
                imageVector = SolarIcons.Bold.Play,
                contentDescription = "Play ${item.title}",
                tint = colors.accentBlue,
              )
            }
            IconButton(
              onClick = { onRemoveDownload(item.id) },
              modifier = Modifier.testTag("remove_download_${item.id}"),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Trash,
                contentDescription = "Remove ${item.title}",
                tint = colors.textSecondary,
              )
            }
          }
        }
      }
    }
    }

    VistaFloatingSmartHeader(
      visibility = headerVisibility,
      onOpenSearch = onOpenSearch,
      onOpenSettings = onOpenSettings,
      modifier = Modifier.align(Alignment.TopCenter),
    )
  }
}
