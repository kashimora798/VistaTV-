package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.addon.VodCatalogItem
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.VodCastDetailState

/**
 * Full-screen Cast Member details & paginated filmography page.
 * Shows actor portrait, name, metadata (known-for, birthday, birthplace), bio, and acted
 * movies/series capped at 20 items initially with a "Load More" button to load 20 more per click.
 */
@Composable
fun CastDetailOverlay(
  castState: VodCastDetailState,
  onClose: () -> Unit,
  onLoadMoreCredits: () -> Unit,
  onSelectCredit: (VodCatalogItem) -> Unit,
  isFavorite: Boolean = false,
  onToggleFavorite: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  val person = castState.detail
  val displayName = person?.name?.ifBlank { castState.member.name } ?: castState.member.name
  val roleText = person?.role?.takeIf { it.isNotBlank() } ?: castState.member.role?.takeIf { it.isNotBlank() }
  val photoUrl = person?.photoUrl ?: castState.member.photoUrl
  val knownFor = person?.knownForDepartment?.takeIf { it.isNotBlank() }
  val birthday = person?.birthday?.takeIf { it.isNotBlank() }
  val placeOfBirth = person?.placeOfBirth?.takeIf { it.isNotBlank() }
  val bio = person?.biography?.takeIf { it.isNotBlank() }
  val allCredits = person?.credits.orEmpty()
  val visibleCredits = remember(allCredits, castState.visibleCreditsCount) {
    allCredits.take(castState.visibleCreditsCount)
  }
  val hasMoreCredits = allCredits.size > visibleCredits.size
  val remainingCount = (allCredits.size - visibleCredits.size).coerceAtLeast(0)

  var bioExpanded by remember(displayName) { mutableStateOf(false) }

  val bgColor = if (colors.isDark) Color(0xFF0A0A0C) else Color(0xFFF2F2F5)
  val cardBg = if (colors.isDark) Color(0xFF141418) else Color.White
  val cardBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.hairline

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(bgColor)
        .testTag("cast_detail_overlay"),
  ) {
    // Subtle top ambient wash behind portrait
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(260.dp)
          .background(
            Brush.verticalGradient(
              listOf(
                colors.accentBlue.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
                Color.Transparent,
              )
            )
          ),
    )

    LazyColumn(
      modifier = Modifier.fillMaxSize().navigationBarsPadding(),
      contentPadding = PaddingValues(bottom = 36.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Top navigation bar with Back button
      item(key = "cast_header_nav") {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("cast_detail_back_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.ArrowLeft,
              contentDescription = "Back",
              tint = colors.textPrimary,
              modifier = Modifier.size(24.dp),
            )
          }
          Text(
            text = "Cast & Credits",
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.SemiBold,
            ),
            color = colors.textPrimary,
          )
          if (onToggleFavorite != null) {
            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.testTag("cast_favorite_toggle_button"),
            ) {
              Icon(
                imageVector = if (isFavorite) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
                contentDescription = if (isFavorite) "Remove actor from favorites" else "Save actor to favorites",
                tint = if (isFavorite) Color(0xFFF5C518) else colors.textPrimary,
                modifier = Modifier.size(23.dp),
              )
            }
          } else {
            Spacer(Modifier.size(48.dp))
          }
        }
      }

      // Portrait + Person summary header
      item(key = "cast_profile_hero") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(124.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFF1E1E24) else Color(0xFFE4E4EA))
                .border(
                  1.2.dp,
                  if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f),
                  CircleShape,
                ),
            contentAlignment = Alignment.Center,
          ) {
            if (!photoUrl.isNullOrBlank()) {
              AsyncImage(
                model = photoUrl,
                imageLoader = imageLoader,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Text(
                text = displayName.trim().firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = PlusJakartaDisplayFamily,
                  fontWeight = FontWeight.Bold,
                ),
                color = colors.accentBlue,
              )
            }
          }

          Text(
            text = displayName,
            style = MaterialTheme.typography.headlineSmall.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          val metaChips =
            listOfNotNull(
              knownFor,
              roleText?.let { "as $it" },
              birthday,
              placeOfBirth,
            )
          if (metaChips.isNotEmpty()) {
            Text(
              text = metaChips.joinToString(" · "),
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (!bio.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = cardBg,
              border = BorderStroke(0.85.dp, cardBorder),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .clickable { bioExpanded = !bioExpanded },
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp).animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = bio,
                  style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                  color = colors.textSecondary,
                  maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                  overflow = TextOverflow.Ellipsis,
                )
                if (bio.length > 180) {
                  Text(
                    text = if (bioExpanded) "Show less" else "Read biography",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accentBlue,
                  )
                }
              }
            }
          }
        }
      }

      // Filmography header
      item(key = "cast_credits_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Known For & Filmography",
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = colors.textPrimary,
          )
          if (allCredits.isNotEmpty()) {
            Text(
              text = "${visibleCredits.size} / ${allCredits.size}",
              style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
              ),
              color = colors.textTertiary,
            )
          }
        }
      }

      if (castState.isLoading && allCredits.isEmpty()) {
        item(key = "cast_loading") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(color = colors.accentBlue, modifier = Modifier.size(30.dp))
              Text(
                text = "Loading credits…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
        }
      } else if (visibleCredits.isEmpty()) {
        item(key = "cast_empty") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(0.85.dp, cardBorder),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          ) {
            Text(
              text = "No movies or series credits found for $displayName.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        item(key = "cast_credits_grid") {
          BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            val cols = if (maxWidth >= 560.dp) 4 else 3
            val rows = remember(visibleCredits, cols) { visibleCredits.chunked(cols) }
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              rows.forEach { rowItems ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  rowItems.forEach { credit ->
                    CastCreditPosterCard(
                      item = credit,
                      imageLoader = imageLoader,
                      onClick = { onSelectCredit(credit) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  repeat(cols - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }

        if (hasMoreCredits) {
          item(key = "cast_load_more") {
            val nextBatch = remainingCount.coerceAtMost(20)
            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.pillActiveBg,
                modifier =
                  Modifier.fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onLoadMoreCredits)
                    .testTag("cast_load_more_button"),
              ) {
                Text(
                  text = "Load More ($nextBatch more of $remainingCount left)",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = contrastingOnColor(colors.pillActiveBg),
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CastCreditPosterCard(
  item: VodCatalogItem,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = NovaTheme.colors
  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("cast_credit_card_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(2f / 3f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (colors.isDark) Color(0xFF1A1A20) else Color(0xFFE4E4EA))
          .border(
            0.8.dp,
            if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
            RoundedCornerShape(14.dp),
          ),
      contentAlignment = Alignment.Center,
    ) {
      val artUrl = item.poster?.takeIf { it.isNotBlank() } ?: item.background
      if (!artUrl.isNullOrBlank()) {
        AsyncImage(
          model = artUrl,
          imageLoader = imageLoader,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Text(
          text = item.name.take(2).uppercase(),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = colors.textTertiary,
        )
      }

      // Clean Series/Movie indicator badge at top-right if series
      val typeLabel = if (item.type.equals("series", ignoreCase = true)) "SERIES" else "MOVIE"
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xB80A0A0E),
        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
      ) {
        Text(
          text = typeLabel,
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
          ),
          color = Color.White,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
      }
    }

    Text(
      text = item.name,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = colors.textPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )

    val sub =
      listOfNotNull(
        item.year?.take(4),
        item.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" },
      ).joinToString(" · ")
    if (sub.isNotBlank()) {
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = colors.textTertiary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
