package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.StreamFormatterLayout
import com.example.data.addon.StremioStream
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.SolarIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.contrastingOnColor
import com.example.ui.viewmodel.TmdbEntityBrowserState

@Composable
fun TmdbEntityBrowserOverlay(
  state: TmdbEntityBrowserState,
  isPinnedToHome: Boolean,
  cornerRadiusDp: Float,
  onTogglePinToHome: () -> Unit,
  onSelectItem: (VodCatalogItem) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val colors = NovaTheme.colors
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }

  Surface(
    modifier = modifier.fillMaxSize(),
    color = colors.canvas,
  ) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("entity_browser_back"),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.ArrowLeft,
            contentDescription = "Back",
            tint = colors.textPrimary,
            modifier = Modifier.size(21.dp),
          )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = state.entity.kind.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.SemiBold,
            ),
            color = colors.accentBlue,
          )
          Text(
            text = state.entity.name,
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = PlusJakartaDisplayFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = if (isPinnedToHome) colors.accentBlue else colors.surfaceCard,
          border = if (isPinnedToHome) null else BorderStroke(0.9.dp, colors.buttonBorder),
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onTogglePinToHome)
              .testTag("entity_browser_pin_home"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (isPinnedToHome) SolarIcons.Bold.Star else SolarIcons.Linear.Star,
              contentDescription = if (isPinnedToHome) "Pinned to Home" else "Pin to Home",
              tint = if (isPinnedToHome) contrastingOnColor(colors.accentBlue) else colors.textPrimary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (isPinnedToHome) "Pinned" else "Pin to Home",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = if (isPinnedToHome) contrastingOnColor(colors.accentBlue) else colors.textPrimary,
            )
          }
        }
      }

      if (!state.entity.logoUrl.isNullOrBlank()) {
        Box(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).height(44.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          AsyncImage(
            model = state.entity.logoUrl,
            imageLoader = imageLoader,
            contentDescription = state.entity.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(40.dp),
          )
        }
        Spacer(Modifier.height(6.dp))
      }

      when {
        state.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.accentBlue)
          }
        }
        state.items.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = state.error ?: "No titles found for ${state.entity.name}.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
          }
        }
        else -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            items(state.items, key = { "ent_${it.type}_${it.id}" }) { item ->
              VodPosterCard(
                item = item,
                imageLoader = imageLoader,
                cornerRadiusDp = cornerRadiusDp,
                onClick = { onSelectItem(item) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun EntityBannerCard(
  entity: TmdbProductionEntity,
  isPinned: Boolean,
  imageLoader: coil.ImageLoader,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  isSquareIcon: Boolean = false,
  modifier: Modifier = Modifier,
) {
  var logoFailed by remember(entity.logoUrl) { mutableStateOf(false) }
  val hasLogo = !entity.logoUrl.isNullOrBlank() && !logoFailed
  val surfaceColor = Color(0xFFE5E7EB)
  val fallbackTextColor = Color(0xFF111827)

  Box(
    modifier =
      modifier
        .then(
          if (isSquareIcon) Modifier.size(72.dp)
          else Modifier.size(width = 136.dp, height = 72.dp)
        )
        .clip(RoundedCornerShape(16.dp))
        .background(surfaceColor)
        .clickable(onClick = onClick)
        .padding(if (isSquareIcon) 10.dp else 14.dp)
        .testTag("entity_banner_${entity.pinnedRowId()}"),
    contentAlignment = Alignment.Center,
  ) {
    if (hasLogo) {
      AsyncImage(
        model = entity.logoUrl,
        imageLoader = imageLoader,
        contentDescription = entity.name,
        contentScale = ContentScale.Fit,
        onError = { logoFailed = true },
        modifier =
          Modifier.fillMaxSize().then(
            if (isSquareIcon) Modifier.clip(RoundedCornerShape(12.dp)) else Modifier
          ),
      )
    } else {
      Text(
        text = entity.name,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isSquareIcon) 11.sp else 13.sp,
            lineHeight = if (isSquareIcon) 13.sp else 16.sp,
          ),
        color = fallbackTextColor,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreamFormatterScreen(
  addons: List<VodAddonConfig>,
  cloudStreamExtensions: List<CloudStreamExtension>,
  globalFormat: StreamFormatConfig,
  perAddonFormats: Map<String, StreamFormatConfig>,
  showStreamSourceLogos: Boolean,
  bottomContentPadding: PaddingValues,
  onSetShowStreamSourceLogos: (Boolean) -> Unit,
  onSaveGlobal: (StreamFormatConfig) -> Unit,
  onSavePerAddon: (String, StreamFormatConfig?) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val colors = NovaTheme.colors
  val screenBackdropColor = if (colors.isDark) colors.canvas else Color(0xFFF2F2F5)
  val cardColor = if (colors.isDark) Color(0xFF121215) else Color.White
  val targetSources =
    remember(addons, cloudStreamExtensions) {
      val names = LinkedHashSet<String>()
      addons.forEach { a -> if (a.name.isNotBlank()) names.add(a.name) }
      cloudStreamExtensions.filter { it.installed }.forEach { cs -> if (cs.name.isNotBlank()) names.add(cs.name) }
      names.toList()
    }
  var selectedTarget by remember { mutableStateOf<String?>(null) } // null == Global Default
  var draft by remember(selectedTarget, globalFormat, perAddonFormats) {
    mutableStateOf(
      if (selectedTarget == null) globalFormat
      else perAddonFormats[selectedTarget] ?: globalFormat
    )
  }

  val sampleRaw = remember(selectedTarget) {
    val srcName = selectedTarget ?: "Torrentio RD+"
    val stream =
      StremioStream(
        name = "$srcName ⚡ 4K",
        title = "Interstellar.2014.2160p.UHD.BluRay.x265.DV.HDR10.DualAudio.Hindi.English.mkv",
        description = "🔥 18.4 GB · HEVC Dolby Vision · Dual Audio Hindi + English DDP 5.1",
        url = "https://example.com/stream.mkv",
      )
    val parsed = VodStreamParser.parseStreamDetails(stream, srcName)
    VodStreamItem(
      sourceName = srcName,
      title = parsed.baseTitle,
      qualityBadge = parsed.resolutionBadge,
      formatLabel = "MKV",
      stream = ResolvedStream(label = srcName, subtitle = "", url = "https://example.com/stream.mkv", headers = emptyMap()),
      parsedDetails = parsed,
    )
  }
  val previewItem = remember(sampleRaw, draft) {
    VodStreamParser.applyStreamFormatter(sampleRaw, draft)
  }

  // Reserve clearance above both Android system navigation bar (3-button / gesture) and Vista TV bottom bar
  val navClearance = (bottomContentPadding.calculateBottomPadding() - 20.dp).coerceAtLeast(16.dp)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(screenBackdropColor)
        .statusBarsPadding()
        .testTag("stream_formatter_screen"),
  ) {
    // Full-page header with back button
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("stream_formatter_back_button"),
      ) {
        Icon(
          imageVector = SolarIcons.Linear.ArrowLeft,
          contentDescription = "Back to Settings",
          tint = colors.textPrimary,
          modifier = Modifier.size(21.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Stream Formatter",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Customize badges & layout globally or per source",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    // Scrollable editor content
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Target Selector Pills (Global Default + Installed Addons/Sources)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          val active = selectedTarget == null
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (active) colors.pillActiveBg else colors.pillInactiveBg,
            border = if (active) null else BorderStroke(0.85.dp, colors.buttonBorder),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable { selectedTarget = null }
                .testTag("formatter_target_global"),
          ) {
            Text(
              text = "Global Default",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
              color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
          }
        }
        items(targetSources, key = { it }) { sourceName ->
          val active = selectedTarget == sourceName
          val hasCustom = perAddonFormats.containsKey(sourceName)
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (active) colors.pillActiveBg else colors.pillInactiveBg,
            border =
              BorderStroke(
                0.85.dp,
                when {
                  active -> colors.pillActiveBg
                  hasCustom -> colors.accentBlue
                  else -> colors.buttonBorder
                },
              ),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable { selectedTarget = sourceName }
                .testTag("formatter_target_${sourceName}"),
          ) {
            Text(
              text = if (hasCustom) "$sourceName ★" else sourceName,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
              color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
          }
        }
      }

      // Live Stream Card Preview
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (colors.isDark) Color(0xFF0A0A0D) else Color.White,
        border = BorderStroke(0.9.dp, colors.accentBlue.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("formatter_live_preview"),
      ) {
        val pd = previewItem.parsedDetails
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "LIVE PREVIEW",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
            color = colors.accentBlue,
          )
          Text(
            text = pd?.baseTitle ?: previewItem.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (draft.showResolution && !pd?.resolutionBadge.isNullOrBlank()) {
              FormatterPreviewChip(pd!!.resolutionBadge, colors.accentBlue, contrastingOnColor(colors.accentBlue))
            }
            if (draft.showFileSize && !pd?.fileSizeBadge.isNullOrBlank()) {
              FormatterPreviewChip(pd!!.fileSizeBadge!!, colors.surfaceCard, colors.textPrimary)
            }
            if (draft.showHdr && !pd?.hdrBadge.isNullOrBlank()) {
              FormatterPreviewChip(pd!!.hdrBadge!!, colors.surfaceCard, colors.textPrimary)
            }
            if (draft.showCodec && !pd?.codecBadge.isNullOrBlank()) {
              FormatterPreviewChip(pd!!.codecBadge!!, colors.surfaceCard, colors.textPrimary)
            }
            if (draft.showAudioLanguages) {
              pd?.audioLanguages?.take(2)?.forEach { lang ->
                FormatterPreviewChip(lang, colors.surfaceCard, colors.textSecondary)
              }
            }
            if (draft.showProviderName && !pd?.providerName.isNullOrBlank()) {
              FormatterPreviewChip(pd!!.providerName, colors.surfaceCard, colors.textSecondary)
            }
          }
          if (!pd?.descriptionPreview.isNullOrBlank()) {
            Text(
              text = pd!!.descriptionPreview!!,
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // Source Logos toggle card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onSetShowStreamSourceLogos(!showStreamSourceLogos) }
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Show Source Logos in Streams",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
              color = if (colors.isDark) Color.White else colors.textPrimary,
            )
            Text(
              text = "Display custom or addon logos next to stream sources",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
          com.example.ui.components.VistaToggleSwitch(
            checked = showStreamSourceLogos,
            onCheckedChange = onSetShowStreamSourceLogos,
            modifier = Modifier.testTag("toggle_stream_source_logos"),
          )
        }
      }

      // Card Density & Badges card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Card Density",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StreamFormatterLayout.entries.forEach { layoutOpt ->
              val active = draft.layout == layoutOpt
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (active) colors.pillActiveBg else colors.pillInactiveBg,
                border = if (active) null else BorderStroke(0.85.dp, colors.buttonBorder),
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { draft = draft.copy(layout = layoutOpt) }
                    .testTag("formatter_layout_${layoutOpt.name.lowercase()}"),
              ) {
                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                  Text(
                    text = layoutOpt.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                    color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
                  )
                }
              }
            }
          }

          HorizontalDivider(color = colors.hairline.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 4.dp))

          FormatterSwitchRow("Resolution Badge", draft.showResolution) { draft = draft.copy(showResolution = it) }
          FormatterSwitchRow("File Size", draft.showFileSize) { draft = draft.copy(showFileSize = it) }
          FormatterSwitchRow("Audio Languages", draft.showAudioLanguages) { draft = draft.copy(showAudioLanguages = it) }
          FormatterSwitchRow("Video Codec (HEVC/AV1)", draft.showCodec) { draft = draft.copy(showCodec = it) }
          FormatterSwitchRow("HDR / Dolby Vision", draft.showHdr) { draft = draft.copy(showHdr = it) }
          FormatterSwitchRow("Provider Name", draft.showProviderName) { draft = draft.copy(showProviderName = it) }
          FormatterSwitchRow("Strip Emojis & Clutter", draft.stripEmojisAndNoise) { draft = draft.copy(stripEmojisAndNoise = it) }
          FormatterSwitchRow("Description Subtitle", draft.showDescriptionLine) { draft = draft.copy(showDescriptionLine = it) }
        }
      }

      Spacer(Modifier.height(8.dp))
    }

    // Sticky bottom action bar padded cleanly above Android system nav bar & Vista TV bottom bar
    Surface(
      color = screenBackdropColor,
      border = BorderStroke(0.5.dp, colors.hairline.copy(alpha = 0.55f)),
      modifier = Modifier.fillMaxWidth().testTag("formatter_sticky_bottom_bar"),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = navClearance),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val target = selectedTarget
        if (target != null && perAddonFormats.containsKey(target)) {
          TextButton(
            onClick = {
              onSavePerAddon(target, null)
              selectedTarget = null
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("formatter_reset_addon"),
          ) {
            Text("Use Global", color = colors.textSecondary, maxLines = 1)
          }
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(
          onClick = onBack,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(0.9.dp, colors.buttonBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("formatter_close_button"),
        ) {
          Text("Close", color = colors.textPrimary, fontWeight = FontWeight.Medium)
        }
        Button(
          onClick = {
            if (target == null) onSaveGlobal(draft) else onSavePerAddon(target, draft)
            onBack()
          },
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = colors.accentBlue,
              contentColor = contrastingOnColor(colors.accentBlue),
            ),
          modifier = Modifier.heightIn(min = 48.dp).testTag("formatter_save_button"),
        ) {
          Text(
            text = if (target == null) "Save Global" else "Save for $target",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreamFormatterEditorDialog(
  addons: List<VodAddonConfig>,
  cloudStreamExtensions: List<CloudStreamExtension>,
  globalFormat: StreamFormatConfig,
  perAddonFormats: Map<String, StreamFormatConfig>,
  onSaveGlobal: (StreamFormatConfig) -> Unit,
  onSavePerAddon: (String, StreamFormatConfig?) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    StreamFormatterScreen(
      addons = addons,
      cloudStreamExtensions = cloudStreamExtensions,
      globalFormat = globalFormat,
      perAddonFormats = perAddonFormats,
      showStreamSourceLogos = true,
      bottomContentPadding = PaddingValues(bottom = 16.dp),
      onSetShowStreamSourceLogos = {},
      onSaveGlobal = onSaveGlobal,
      onSavePerAddon = onSavePerAddon,
      onBack = onDismiss,
    )
  }
}

@Composable
private fun FormatterPreviewChip(text: String, bg: Color, fg: Color) {
  Surface(shape = RoundedCornerShape(6.dp), color = bg) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = fg,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun FormatterSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = NovaTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.textPrimary,
    )
    com.example.ui.components.VistaToggleSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
    )
  }
}
