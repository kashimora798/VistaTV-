package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.feedback.FeedbackCategory
import com.example.data.feedback.FeedbackManager
import com.example.data.feedback.FeedbackSubmitResult
import com.example.ui.components.SolarIcons
import com.example.ui.components.iosVerticalOverscroll
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeedbackSettingsPage(
  listState: LazyListState,
  bottomContentPadding: PaddingValues,
  onShowMessage: (String) -> Unit = {},
) {
  val colors = NovaTheme.colors
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()

  var selectedCategory by rememberSaveable { mutableStateOf(FeedbackCategory.BUG) }
  var messageText by rememberSaveable { mutableStateOf("") }
  var contactText by rememberSaveable { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
  var inlineError by remember { mutableStateOf<String?>(null) }

  val metadataText = remember { FeedbackManager.buildDeviceMetadata() }
  val fieldBg = if (colors.isDark) Color(0xFF141417) else Color(0xFFF6F6F9)
  val fieldBorder = if (colors.isDark) Color.White.copy(alpha = 0.12f) else colors.hairline
  val accentTextOn = contrastingOnColor(colors.accentBlue)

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
      SettingsSectionHeader(title = "Category")
      FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FeedbackCategory.entries.forEach { category ->
          val active = category == selectedCategory
          val bg by animateColorAsState(
            targetValue = if (active) colors.pillActiveBg else colors.pillInactiveBg,
            label = "feedbackCatBg",
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = bg,
            border = if (active) null else BorderStroke(0.85.dp, colors.buttonBorder),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable(enabled = !isSubmitting) {
                  selectedCategory = category
                  inlineError = null
                }
                .testTag("feedback_category_${category.name.lowercase()}"),
          ) {
            Text(
              text = category.label,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                ),
              color = if (active) colors.pillActiveFg else colors.pillInactiveFg,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
          }
        }
      }
    }

    item {
      SettingsSectionHeader(title = "Details")
      SettingsGroupedCard {
        androidx.compose.foundation.layout.Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedTextField(
            value = messageText,
            onValueChange = {
              messageText = it
              if (inlineError != null) inlineError = null
            },
            placeholder = {
              Text(
                text = "Tell us what happened or what you'd like improved...",
                color = colors.textTertiary,
                fontSize = 14.5.sp,
              )
            },
            enabled = !isSubmitting,
            minLines = 5,
            maxLines = 9,
            keyboardOptions =
              KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default,
              ),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fieldBg,
                unfocusedContainerColor = fieldBg,
                disabledContainerColor = fieldBg.copy(alpha = 0.7f),
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = fieldBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.accentBlue,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 132.dp)
                .testTag("feedback_message_input"),
          )

          OutlinedTextField(
            value = contactText,
            onValueChange = { contactText = it },
            label = { Text("Email or contact (optional)", fontSize = 13.sp) },
            placeholder = { Text("you@example.com", color = colors.textTertiary, fontSize = 14.sp) },
            enabled = !isSubmitting,
            singleLine = true,
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
              ),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fieldBg,
                unfocusedContainerColor = fieldBg,
                disabledContainerColor = fieldBg.copy(alpha = 0.7f),
                focusedBorderColor = colors.accentBlue,
                unfocusedBorderColor = fieldBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.accentBlue,
              ),
            modifier = Modifier.fillMaxWidth().testTag("feedback_contact_input"),
          )

          if (!inlineError.isNullOrBlank()) {
            Text(
              text = inlineError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFFF6961),
              modifier = Modifier.testTag("feedback_inline_error"),
            )
          }
        }
      }
    }

    item {
      SettingsSectionHeader(title = "Attached Diagnostics")
      SettingsGroupedCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = SolarIcons.Linear.InfoCircle,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = metadataText,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
              ),
            color = colors.textSecondary,
            modifier = Modifier.weight(1f).testTag("feedback_metadata_preview"),
          )
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isSubmitting) colors.accentBlue.copy(alpha = 0.72f) else colors.accentBlue,
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isSubmitting) {
              if (isSubmitting) return@clickable
              focusManager.clearFocus()
              if (messageText.isBlank()) {
                inlineError = "Please enter your feedback message first."
                return@clickable
              }
              isSubmitting = true
              inlineError = null
              scope.launch {
                val result =
                  FeedbackManager.submitFeedback(
                    context = context,
                    category = selectedCategory,
                    message = messageText,
                    contact = contactText,
                  )
                isSubmitting = false
                when (result) {
                  is FeedbackSubmitResult.SentViaForm -> {
                    messageText = ""
                    contactText = ""
                    Toast.makeText(context, "Thanks! Feedback sent", Toast.LENGTH_SHORT).show()
                    onShowMessage("Thanks! Feedback sent")
                  }
                  is FeedbackSubmitResult.OpenedEmailFallback -> {
                    Toast.makeText(context, "Network error — opened email app", Toast.LENGTH_SHORT).show()
                    onShowMessage("Network error — opened email app with your feedback")
                  }
                  is FeedbackSubmitResult.Error -> {
                    inlineError = result.message
                  }
                }
              }
            }
            .testTag("feedback_send_button"),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = accentTextOn,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = "Sending...",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentTextOn,
              )
            } else {
              Text(
                text = "Send Feedback",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentTextOn,
              )
            }
          }
        }
      }
    }
  }
}
