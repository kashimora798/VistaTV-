package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RankingSkin
import com.example.data.model.RankingSkinAnimation
import com.example.data.model.RankingSkinCodec
import com.example.ui.components.SolarIcons
import com.example.ui.components.drawStyledRankingNumeral
import com.example.ui.components.rememberRankingSkinAnimProgress
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor

@Composable
internal fun RankingStyleSettingsSection(
  customSkins: List<RankingSkin>,
  activeSkinId: String?,
  onImportSkinJson: (String) -> Result<RankingSkin>,
  onSelectSkin: (String?) -> Unit,
  onDeleteSkin: (String) -> Unit,
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary

  var jsonDraft by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun handleApplyRaw(raw: String, clearInputOnSuccess: Boolean) {
    val result = onImportSkinJson(raw)
    result
      .onSuccess { skin ->
        errorText = null
        if (clearInputOnSuccess) jsonDraft = ""
        Toast.makeText(context, "Applied ranking skin \"${skin.name}\"", Toast.LENGTH_SHORT).show()
      }
      .onFailure { err ->
        val msg = err.message ?: "Invalid ranking-skin JSON."
        errorText = msg
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
      }
  }

  val importJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      val content =
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
          }
        }.getOrNull()
      if (content.isNullOrBlank()) {
        val msg = "Could not read selected .json file."
        errorText = msg
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
      } else {
        handleApplyRaw(content, clearInputOnSuccess = true)
      }
    }

  val exportSampleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      val ok =
        runCatching {
          context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
            it.write(RankingSkinCodec.EXPORT_SAMPLE_JSON)
          }
        }.isSuccess
      Toast.makeText(
        context,
        if (ok) "Exported sample ranking skin JSON" else "Could not export sample file",
        Toast.LENGTH_SHORT,
      ).show()
    }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("ranking_style_settings_section"),
  ) {
    SettingsSectionHeader(title = "Ranking Style")

    // Dual Input Card: Paste JSON or Import .json file + Copy Template / Export Sample
    SettingsGroupedCard {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Visual-only ranking skins for Top 10 rows. Numeral height, alignment, spacing, and double gutter for 10 stay locked.",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
        )

        OutlinedTextField(
          value = jsonDraft,
          onValueChange = {
            jsonDraft = it
            if (errorText != null) errorText = null
          },
          placeholder = {
            Text(
              text = "Paste ranking-skin JSON here...",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
              color = colors.textSecondary.copy(alpha = 0.72f),
            )
          },
          textStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFamily,
            color = fgColor,
            lineHeight = 18.sp,
          ),
          minLines = 3,
          maxLines = 6,
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = colors.accentBlue,
              unfocusedBorderColor = colors.buttonBorder,
              focusedContainerColor = if (colors.isDark) Color(0xFF0A0A0D) else Color(0xFFF6F6FA),
              unfocusedContainerColor = if (colors.isDark) Color(0xFF0A0A0D) else Color(0xFFF6F6FA),
              cursorColor = colors.accentBlue,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 88.dp)
              .testTag("ranking_skin_json_input"),
        )

        errorText?.let { msg ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.favoriteCoral.copy(alpha = 0.14f),
            border = BorderStroke(0.75.dp, colors.favoriteCoral.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("ranking_skin_error_banner"),
          ) {
            Text(
              text = msg,
              style = MaterialTheme.typography.labelSmall,
              color = colors.favoriteCoral,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }

        // Primary Apply + Import .json buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { handleApplyRaw(jsonDraft, clearInputOnSuccess = true) },
            shape = RoundedCornerShape(999.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = colors.accentBlue,
                contentColor = contrastingOnColor(colors.accentBlue),
              ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("ranking_skin_apply_button"),
          ) {
            Text(
              text = "Apply",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
            )
          }

          OutlinedButton(
            onClick = {
              runCatching {
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              }.onFailure {
                Toast.makeText(context, "No file picker available", Toast.LENGTH_SHORT).show()
              }
            },
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(0.85.dp, colors.buttonBorder),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("ranking_skin_import_button"),
          ) {
            Text(
              text = "Import .json file",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = fgColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Template & Export buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              clipboard.setText(AnnotatedString(RankingSkinCodec.SAMPLE_TEMPLATE_JSON))
              Toast.makeText(context, "Template JSON copied to clipboard", Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(0.85.dp, colors.buttonBorder),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("ranking_skin_copy_template_button"),
          ) {
            Text(
              text = "Copy Template",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          OutlinedButton(
            onClick = {
              runCatching {
                exportSampleLauncher.launch("vista-ranking-skin-sample.json")
              }.onFailure {
                clipboard.setText(AnnotatedString(RankingSkinCodec.EXPORT_SAMPLE_JSON))
                Toast.makeText(context, "Sample JSON copied to clipboard", Toast.LENGTH_SHORT).show()
              }
            },
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(0.85.dp, colors.buttonBorder),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("ranking_skin_export_sample_button"),
          ) {
            Text(
              text = "Export Sample",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
              color = colors.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Default Ranking Card (always available & fallback when active skin is deleted)
    val defaultSelected = activeSkinId.isNullOrBlank() || customSkins.none { it.id == activeSkinId }
    RankingSkinPreviewCard(
      title = "Default Ranking",
      subtitle = "Theme-adaptive solid gradient",
      skin = null,
      selected = defaultSelected,
      onClick = { onSelectSkin(null) },
      onDelete = null,
      testTag = "ranking_skin_card_default",
    )

    // Imported Custom Skin Cards with live animated `1` `2` preview + Delete
    customSkins.forEach { skin ->
      val animSuffix =
        if (skin.animation == RankingSkinAnimation.NONE) ""
        else " · ${skin.animation.label} (${String.format("%.1f", skin.animationSpeed)}s)"
      RankingSkinPreviewCard(
        title = skin.name,
        subtitle = "${skin.fillType.label}$animSuffix",
        skin = skin,
        selected = activeSkinId == skin.id,
        onClick = { onSelectSkin(skin.id) },
        onDelete = {
          onDeleteSkin(skin.id)
          Toast.makeText(context, "Deleted \"${skin.name}\"", Toast.LENGTH_SHORT).show()
        },
        testTag = "ranking_skin_card_${skin.id}",
      )
    }
  }
}

@Composable
private fun RankingSkinPreviewCard(
  title: String,
  subtitle: String,
  skin: RankingSkin?,
  selected: Boolean,
  onClick: () -> Unit,
  onDelete: (() -> Unit)?,
  testTag: String,
) {
  val colors = NovaTheme.colors
  val fgColor = if (colors.isDark) Color.White else colors.textPrimary
  val animProgress = rememberRankingSkinAnimProgress(skin)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = settingsGroupedCardColor(colors),
    border =
      BorderStroke(
        width = if (selected) 2.dp else 0.85.dp,
        color = if (selected) colors.accentBlue else colors.buttonBorder,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Live animated `1` `2` preview chip
      Box(
        modifier =
          Modifier.width(96.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (colors.isDark) Color(0xFF07070A) else Color(0xFFF1F2F7))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.BottomCenter,
      ) {
        RankingSkinDigitsPreview(
          skin = skin,
          animProgress = animProgress,
          accentColor = colors.accentBlue,
          canvasColor = if (colors.isDark) Color(0xFF07070A) else Color(0xFFF1F2F7),
          isDark = colors.isDark,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
          ),
          color = fgColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (selected) {
        Box(
          modifier =
            Modifier.size(22.dp)
              .clip(CircleShape)
              .background(colors.accentBlue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Check,
            contentDescription = "Active ranking skin",
            tint = contrastingOnColor(colors.accentBlue),
            modifier = Modifier.size(13.dp),
          )
        }
      }

      if (onDelete != null) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("${testTag}_delete"),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.Trash,
            contentDescription = "Delete $title",
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun RankingSkinDigitsPreview(
  skin: RankingSkin?,
  animProgress: Float,
  accentColor: Color,
  canvasColor: Color,
  isDark: Boolean,
  modifier: Modifier = Modifier,
) {
  val numeralTypeface = remember {
    android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
  }
  val refPaint = remember(numeralTypeface) {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      typeface = numeralTypeface
      textSize = 160f
      fontFeatureSettings = "tnum"
      letterSpacing = 0.04f
    }
  }
  val baseOne = remember(refPaint) {
    android.graphics.Path().also { p -> refPaint.getTextPath("1", 0, 1, 0f, 0f, p) }
  }
  val baseTwo = remember(refPaint) {
    android.graphics.Path().also { p -> refPaint.getTextPath("2", 0, 1, 0f, 0f, p) }
  }
  val boundsOne = remember(baseOne) {
    android.graphics.RectF().also { r -> baseOne.computeBounds(r, true) }
  }
  val boundsTwo = remember(baseTwo) {
    android.graphics.RectF().also { r -> baseTwo.computeBounds(r, true) }
  }
  val drawOne = remember { android.graphics.Path() }
  val drawTwo = remember { android.graphics.Path() }
  val matrix = remember { android.graphics.Matrix() }
  val fillPaint = remember {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      style = android.graphics.Paint.Style.FILL_AND_STROKE
      strokeJoin = android.graphics.Paint.Join.ROUND
      strokeCap = android.graphics.Paint.Cap.ROUND
    }
  }
  val layerPaint = remember(isDark) {
    android.graphics.Paint().apply { alpha = if (isDark) 215 else 225 }
  }

  Canvas(modifier = modifier) {
    if (boundsOne.height() <= 0f || boundsTwo.height() <= 0f) return@Canvas
    val strokePx = 1.6.dp.toPx()
    val targetH = (size.height - strokePx * 2f).coerceAtLeast(16f)
    val scale = targetH / maxOf(boundsOne.height(), boundsTwo.height())
    val gapPx = 10.dp.toPx()
    val totalW = (boundsOne.width() + boundsTwo.width()) * scale + gapPx
    val startX = ((size.width - totalW) * 0.5f).coerceAtLeast(0f)
    val bottomY = size.height - strokePx * 0.5f

    matrix.reset()
    matrix.setScale(scale, scale)
    matrix.postTranslate(
      startX - boundsOne.left * scale,
      bottomY - boundsOne.bottom * scale,
    )
    drawOne.set(baseOne)
    drawOne.transform(matrix)

    val twoLeftX = startX + boundsOne.width() * scale + gapPx
    matrix.reset()
    matrix.setScale(scale, scale)
    matrix.postTranslate(
      twoLeftX - boundsTwo.left * scale,
      bottomY - boundsTwo.bottom * scale,
    )
    drawTwo.set(baseTwo)
    drawTwo.transform(matrix)

    val topPx = bottomY - targetH
    drawStyledRankingNumeral(
      drawPath = drawOne,
      numeralTopPx = topPx,
      numeralBottomPx = size.height,
      boldStrokePx = strokePx,
      accentColor = accentColor,
      canvasColor = canvasColor,
      isDark = isDark,
      skin = skin,
      animProgress = animProgress,
      layerPaint = layerPaint,
      fillPaint = fillPaint,
    )
    drawStyledRankingNumeral(
      drawPath = drawTwo,
      numeralTopPx = topPx,
      numeralBottomPx = size.height,
      boldStrokePx = strokePx,
      accentColor = accentColor,
      canvasColor = canvasColor,
      isDark = isDark,
      skin = skin,
      animProgress = animProgress,
      layerPaint = layerPaint,
      fillPaint = fillPaint,
    )
  }
}
