package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.CloudStreamRepo
import com.example.data.addon.VodCatalogItem
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosHorizontalOverscroll
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.CloudStreamCatalogBrowserState

private enum class CloudStreamTab(val label: String) {
  INSTALLED("Installed"),
  SOURCES("Sources"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudStreamScreen(
  repos: List<CloudStreamRepo>,
  extensions: List<CloudStreamExtension>,
  isSyncing: Boolean,
  onAddRepo: (String) -> Unit,
  onRefreshRepos: () -> Unit,
  onRefreshSingleRepo: (String) -> Unit = {},
  onRemoveRepo: (String) -> Unit,
  onToggleExtensionInstalled: (String) -> Unit,
  onToggleExtensionEnabled: (String) -> Unit,
  onToggleExtensionShowOnHome: (String) -> Unit = {},
  onOpenCatalog: (CloudStreamExtension) -> Unit = {},
  bottomContentPadding: PaddingValues = PaddingValues(0.dp),
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val focusManager = LocalFocusManager.current

  var selectedTab by rememberSaveable { mutableStateOf(CloudStreamTab.SOURCES) }
  var repoInput by rememberSaveable { mutableStateOf("") }
  var sourceFilterQuery by rememberSaveable { mutableStateOf("") }
  var selectedRepoFilterUrl by rememberSaveable { mutableStateOf<String?>(null) }

  val installedExtensions = remember(extensions) { extensions.filter { it.installed } }
  val filteredSources =
    remember(extensions, sourceFilterQuery, selectedRepoFilterUrl) {
      val q = sourceFilterQuery.trim()
      extensions.filter { ext ->
        val matchesRepo =
          selectedRepoFilterUrl.isNullOrBlank() || ext.repoUrl.equals(selectedRepoFilterUrl, ignoreCase = true)
        val matchesQuery =
          q.isBlank() ||
            ext.name.contains(q, ignoreCase = true) ||
            ext.repoName.contains(q, ignoreCase = true) ||
            ext.language.contains(q, ignoreCase = true) ||
            ext.tvTypes.any { it.contains(q, ignoreCase = true) }
        matchesRepo && matchesQuery
      }
    }

  val displayedList =
    if (selectedTab == CloudStreamTab.INSTALLED) installedExtensions else filteredSources

  val spinTransition = rememberInfiniteTransition(label = "cs_refresh_spin")
  val spinAngle by
    spinTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(850, easing = LinearEasing), RepeatMode.Restart),
      label = "cs_refresh_angle",
    )

  val safeBottomPad = maxOf(bottomContentPadding.calculateBottomPadding() + 40.dp, 148.dp)

  Surface(
    modifier = modifier.fillMaxSize(),
    color = colors.canvas,
  ) {
    LazyColumn(
      modifier =
        Modifier.fillMaxSize()
          .iosVerticalOverscroll()
          .statusBarsPadding()
          .navigationBarsPadding()
          .testTag("cloudstream_unified_list"),
      contentPadding = PaddingValues(top = 6.dp, bottom = safeBottomPad),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top Navigation Bar
      item(key = "cs_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("cloudstream_back_button"),
          ) {
            Icon(
              imageVector = SolarIcons.Linear.ArrowLeft,
              contentDescription = "Back",
              tint = colors.textPrimary,
              modifier = Modifier.size(21.dp),
            )
          }
          Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
              text = "CloudStream",
              style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontWeight = FontWeight.Bold,
              ),
              color = colors.textPrimary,
            )
            Text(
              text = "${installedExtensions.size} installed · ${extensions.size} sources · ${repos.size} repos",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textSecondary,
            )
          }
          if (repos.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = colors.surfaceCard,
              border = BorderStroke(0.85.dp, colors.hairline),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .clickable(enabled = !isSyncing, onClick = onRefreshRepos)
                  .testTag("cloudstream_refresh_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Refresh,
                  contentDescription = "Update all repositories",
                  tint = if (isSyncing) colors.accentBlue else colors.textPrimary,
                  modifier =
                    Modifier.size(16.dp).graphicsLayer {
                      rotationZ = if (isSyncing) spinAngle else 0f
                    },
                )
                Text(
                  text = if (isSyncing) "Updating" else "Update All",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = if (isSyncing) colors.accentBlue else colors.textPrimary,
                  maxLines = 1,
                )
              }
            }
            Spacer(Modifier.width(4.dp))
          } else {
            IconButton(
              onClick = onRefreshRepos,
              enabled = !isSyncing,
              modifier = Modifier.testTag("cloudstream_refresh_button"),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Refresh,
                contentDescription = "Refresh repositories",
                tint = if (isSyncing) colors.accentBlue else colors.textPrimary,
                modifier =
                  Modifier.size(20.dp).graphicsLayer {
                    rotationZ = if (isSyncing) spinAngle else 0f
                  },
              )
            }
          }
        }
      }

      // Add Repo URL / Shortcode Section
      item(key = "cs_add_repo") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = repoInput,
            onValueChange = { repoInput = it },
            placeholder = {
              Text(
                "repo.json, plugins.json, owner/repo or shortcode",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = colors.buttonBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.accentBlue,
              ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions =
              KeyboardActions(
                onDone = {
                  if (repoInput.isNotBlank()) {
                    onAddRepo(repoInput)
                    repoInput = ""
                    focusManager.clearFocus()
                  }
                }
              ),
            modifier = Modifier.weight(1f).testTag("cloudstream_repo_input"),
          )
          Button(
            onClick = {
              if (repoInput.isNotBlank()) {
                onAddRepo(repoInput)
                repoInput = ""
                focusManager.clearFocus()
              }
            },
            enabled = !isSyncing && repoInput.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = colors.accentBlue,
                contentColor = contrastingOnColor(colors.accentBlue),
              ),
            modifier = Modifier.height(54.dp).testTag("cloudstream_add_repo_button"),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                color = contrastingOnColor(colors.accentBlue),
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Text("Add", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Synced Repositories List (per-repo Sync & Remove)
      if (repos.isNotEmpty()) {
        item(key = "cs_repos_header") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Repositories (${repos.size})",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = colors.textSecondary,
            )
            if (!selectedRepoFilterUrl.isNullOrBlank()) {
              Text(
                text = "Clear filter",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accentBlue,
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable { selectedRepoFilterUrl = null }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
              )
            }
          }
        }
        items(repos, key = { "repo_${it.url}" }) { repo ->
          val isFiltering = selectedRepoFilterUrl.equals(repo.url, ignoreCase = true)
          val count = extensions.count { it.repoUrl.equals(repo.url, ignoreCase = true) }
          val syncedLabel = remember(repo.lastSyncedMs) { formatLastSynced(repo.lastSyncedMs) }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isFiltering) colors.accentBlue.copy(alpha = 0.12f) else colors.surfaceCard,
            border = BorderStroke(0.9.dp, if (isFiltering) colors.accentBlue else colors.hairline),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                  selectedRepoFilterUrl = if (isFiltering) null else repo.url
                  selectedTab = CloudStreamTab.SOURCES
                }
                .testTag("cloudstream_repo_card_${repo.name}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CloudStreamLogoBadge(
                logoUrl = repo.iconUrl,
                fallbackName = repo.name,
                sizeDp = 36,
                imageLoader = imageLoader,
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = repo.name,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (!repo.description.isNullOrBlank()) {
                  Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "$count sources · $syncedLabel",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textTertiary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { onRefreshSingleRepo(repo.url) },
                enabled = !isSyncing,
                modifier = Modifier.testTag("cloudstream_sync_repo_${repo.name}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Refresh,
                  contentDescription = "Sync ${repo.name}",
                  tint = if (isSyncing) colors.textTertiary else colors.accentBlue,
                  modifier =
                    Modifier.size(18.dp).graphicsLayer {
                      rotationZ = if (isSyncing) spinAngle else 0f
                    },
                )
              }
              IconButton(
                onClick = { onRemoveRepo(repo.url) },
                modifier = Modifier.testTag("cloudstream_remove_repo_${repo.name}"),
              ) {
                Icon(
                  imageVector = SolarIcons.Linear.Trash,
                  contentDescription = "Remove ${repo.name}",
                  tint = colors.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      // 2-Tab Switcher: Installed | Sources
      item(key = "cs_tabs") {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = colors.surfaceCard,
          border = BorderStroke(0.85.dp, colors.hairline),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
          Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            CloudStreamTab.entries.forEach { tab ->
              val active = selectedTab == tab
              val bg by animateColorAsState(
                targetValue = if (active) colors.pillActiveBg else Color.Transparent,
                label = "csTabBg",
              )
              val fg = if (active) colors.pillActiveFg else colors.textSecondary
              val count = if (tab == CloudStreamTab.INSTALLED) installedExtensions.size else filteredSources.size
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = bg,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { selectedTab = tab }
                    .testTag("cloudstream_tab_${tab.name.lowercase()}"),
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "${tab.label} ($count)",
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = fg,
                  )
                }
              }
            }
          }
        }
      }

      // Filter Field (Sources Tab)
      if (selectedTab == CloudStreamTab.SOURCES && extensions.isNotEmpty()) {
        item(key = "cs_filter") {
          OutlinedTextField(
            value = sourceFilterQuery,
            onValueChange = { sourceFilterQuery = it },
            placeholder = { Text("Filter extensions by name, language, or type…") },
            leadingIcon = {
              Icon(
                imageVector = SolarIcons.Linear.Search,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon = {
              if (sourceFilterQuery.isNotEmpty()) {
                IconButton(onClick = { sourceFilterQuery = "" }) {
                  Icon(
                    imageVector = SolarIcons.Linear.Close,
                    contentDescription = "Clear filter",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(17.dp),
                  )
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = colors.hairline,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
              ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("cloudstream_sources_filter"),
          )
        }
      }

      // Empty State or Plugin Cards
      if (displayedList.isEmpty()) {
        item(key = "cs_empty") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.85.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = SolarIcons.Linear.Cloud,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text =
                  if (selectedTab == CloudStreamTab.INSTALLED) "No CloudStream sources installed yet"
                  else if (repos.isEmpty()) "Enter a CloudStream repo URL above"
                  else "No matching sources found",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
              )
              Text(
                text = "Add any repo.json, plugins.json, owner/repo, or shortcode to download and run native .cs3 plugins.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
          }
        }
      } else {
        items(displayedList, key = { "${selectedTab.name}_${it.id}" }) { ext ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceCard,
            border = BorderStroke(0.85.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("cloudstream_ext_${ext.id}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CloudStreamLogoBadge(
                  logoUrl = ext.iconUrl,
                  fallbackName = ext.name,
                  sizeDp = 42,
                  imageLoader = imageLoader,
                )
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = ext.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (!ext.description.isNullOrBlank()) {
                    Text(
                      text = ext.description,
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.textSecondary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    if (ext.repoName.isNotBlank()) {
                      CloudStreamMetaBadge(ext.repoName)
                    }
                    if (ext.language.isNotBlank()) {
                      CloudStreamMetaBadge(ext.language.uppercase())
                    }
                    if (ext.version > 0) {
                      CloudStreamMetaBadge("v${ext.version}")
                    }
                    ext.tvTypes.take(3).forEach { tvType ->
                      CloudStreamMetaBadge(tvType)
                    }
                  }
                }
                if (selectedTab == CloudStreamTab.INSTALLED) {
                  com.example.ui.components.VistaToggleSwitch(
                    checked = ext.enabled,
                    onCheckedChange = { onToggleExtensionEnabled(ext.id) },
                    modifier = Modifier.testTag("cloudstream_toggle_${ext.id}"),
                  )
                } else {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (ext.installed) colors.accentBlue.copy(alpha = 0.16f) else colors.pillActiveBg,
                    border =
                      if (ext.installed) BorderStroke(0.9.dp, colors.accentBlue.copy(alpha = 0.45f))
                      else null,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleExtensionInstalled(ext.id) }
                        .testTag("cloudstream_install_${ext.id}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        imageVector = if (ext.installed) SolarIcons.Linear.Check else SolarIcons.Linear.Add,
                        contentDescription = if (ext.installed) "Installed" else "Install",
                        tint = if (ext.installed) colors.accentBlue else colors.pillActiveFg,
                        modifier = Modifier.size(15.dp),
                      )
                      Text(
                        text = if (ext.installed) "Installed" else "Install",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (ext.installed) colors.accentBlue else colors.pillActiveFg,
                      )
                    }
                  }
                }
              }

              if (selectedTab == CloudStreamTab.INSTALLED) {
                HorizontalDivider(color = colors.hairline.copy(alpha = 0.65f))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  val checkedCount = ext.homeCatalogSections.size
                  Text(
                    text =
                      if (checkedCount > 0) "$checkedCount row${if (checkedCount == 1) "" else "s"} on Home"
                      else "Pick rows inside Browse Catalog",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (checkedCount > 0) colors.accentBlue else colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    if (ext.enabled) {
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentBlue.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.42f)),
                        modifier =
                          Modifier.minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onOpenCatalog(ext) }
                            .testTag("cloudstream_browse_${ext.id}"),
                      ) {
                        Text(
                          text = "Browse Catalog",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = colors.accentBlue,
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                      }
                    }
                    IconButton(
                      onClick = { onToggleExtensionInstalled(ext.id) },
                      modifier = Modifier.testTag("cloudstream_uninstall_${ext.id}"),
                    ) {
                      Icon(
                        imageVector = SolarIcons.Linear.Trash,
                        contentDescription = "Uninstall ${ext.name}",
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

    }
  }
}

private fun formatLastSynced(timestampMs: Long): String {
  if (timestampMs <= 0L) return "Not synced"
  val diffMin = ((System.currentTimeMillis() - timestampMs) / 60_000L).coerceAtLeast(0L)
  return when {
    diffMin < 1L -> "Just now"
    diffMin < 60L -> "${diffMin}m ago"
    diffMin < 1_440L -> "${diffMin / 60L}h ago"
    else -> "${diffMin / 1_440L}d ago"
  }
}

@Composable
private fun CloudStreamLogoBadge(
  logoUrl: String?,
  fallbackName: String,
  sizeDp: Int,
  imageLoader: coil.ImageLoader,
) {
  val colors = NovaTheme.colors
  var loadFailed by remember(logoUrl) { mutableStateOf(false) }
  Surface(
    shape = RoundedCornerShape((sizeDp / 3).coerceAtLeast(8).dp),
    color = if (colors.isDark) Color(0xFF1E1E24) else Color(0xFFEEEEF2),
    border = BorderStroke(0.75.dp, colors.hairline),
    modifier = Modifier.size(sizeDp.dp),
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (!logoUrl.isNullOrBlank() && !loadFailed) {
        AsyncImage(
          model = logoUrl,
          imageLoader = imageLoader,
          contentDescription = fallbackName,
          contentScale = ContentScale.Crop,
          onError = { loadFailed = true },
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        val initials = fallbackName.trim().take(2).uppercase()
        if (initials.isNotEmpty()) {
          Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.accentBlue,
          )
        } else {
          Icon(
            imageVector = SolarIcons.Linear.Cloud,
            contentDescription = fallbackName,
            tint = colors.accentBlue,
            modifier = Modifier.size((sizeDp * 0.55f).dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CloudStreamMetaBadge(label: String) {
  val colors = NovaTheme.colors
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
      color = colors.textSecondary,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun CloudStreamCatalogBrowserOverlay(
  state: CloudStreamCatalogBrowserState,
  selectedHomeSections: Set<String> = emptySet(),
  cornerRadiusDp: Float = 14f,
  onToggleRowOnHome: (String) -> Unit = {},
  onSelectItem: (VodCatalogItem) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  Surface(
    modifier = modifier.fillMaxSize().testTag("cloudstream_catalog_browser"),
    color = colors.canvas,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("cloudstream_catalog_back"),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.ArrowLeft,
            contentDescription = "Back",
            tint = colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
        }
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
          Text(
            text = state.extension.name,
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Check rows to show on Home · Tap a title for TMDB details",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      when {
        state.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.accentBlue)
          }
        }
        state.sections.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = state.error ?: "No catalog items available.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize().iosVerticalOverscroll(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            items(state.sections, key = { "cs_sec_${it.title}" }) { section ->
              val isOnHome = selectedHomeSections.any { it.equals(section.title, ignoreCase = true) }
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(start = 10.dp, end = 18.dp)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .clickable { onToggleRowOnHome(section.title) }
                      .testTag("cs_catalog_home_row_${section.title}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = isOnHome,
                    onCheckedChange = { onToggleRowOnHome(section.title) },
                    colors =
                      CheckboxDefaults.colors(
                        checkedColor = colors.accentBlue,
                        checkmarkColor = contrastingOnColor(colors.accentBlue),
                        uncheckedColor = colors.textTertiary,
                      ),
                    modifier = Modifier.testTag("cs_catalog_checkbox_${section.title}"),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = section.title,
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaDisplayFamily,
                        fontWeight = FontWeight.Bold,
                      ),
                      color = colors.textPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = if (isOnHome) "Showing on Home" else "Tap checkbox to show on Home",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (isOnHome) colors.accentBlue else colors.textTertiary,
                      maxLines = 1,
                    )
                  }
                }
                LazyRow(
                  modifier = Modifier.iosHorizontalOverscroll(),
                  contentPadding = PaddingValues(horizontal = 18.dp),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  items(section.items, key = { "cs_item_${section.title}_${it.id}" }, contentType = { "cs_vod_card" }) { vodItem ->
                    VodPosterCard(
                      item = vodItem,
                      imageLoader = imageLoader,
                      width = 122.dp,
                      cornerRadiusDp = cornerRadiusDp,
                      onClick = { onSelectItem(vodItem) },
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
