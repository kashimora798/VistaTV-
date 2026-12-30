package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppDns
import com.example.data.DnsProvider
import com.example.ui.theme.NovaTheme
import com.example.ui.theme.contrastingOnColor
import kotlinx.coroutines.launch

@Composable
internal fun DnsOverHttpsDialog(
  onDismiss: () -> Unit,
  onApplied: (label: String) -> Unit,
) {
  val colors = NovaTheme.colors
  val scope = rememberCoroutineScope()
  var selectedProvider by remember { mutableStateOf(AppDns.currentProvider()) }
  var customUrlInput by remember { mutableStateOf(AppDns.currentCustomUrl()) }
  var isTesting by remember { mutableStateOf(false) }
  var testMessage by remember { mutableStateOf<String?>(null) }
  var testSucceeded by remember { mutableStateOf<Boolean?>(null) }

  val customValid = AppDns.validateCustomUrl(customUrlInput) != null
  val showCustomError =
    selectedProvider == DnsProvider.CUSTOM && customUrlInput.isNotBlank() && !customValid
  val canApply = selectedProvider != DnsProvider.CUSTOM || customValid

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = if (colors.isDark) Color(0xFF18181B) else Color.White,
    titleContentColor = colors.textPrimary,
    textContentColor = colors.textPrimary,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "DNS over HTTPS",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = if (colors.isDark) Color.White else colors.textPrimary,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DnsProvider.entries.forEach { provider ->
          val isSelected = selectedProvider == provider
          Surface(
            shape = RoundedCornerShape(14.dp),
            color =
              when {
                isSelected -> colors.accentBlue.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
                colors.isDark -> Color.White.copy(alpha = 0.04f)
                else -> Color(0xFFF4F4F7)
              },
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .minimumInteractiveComponentSize()
                .clickable {
                  selectedProvider = provider
                  testMessage = null
                  testSucceeded = null
                }
                .testTag("doh_option_${provider.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = isSelected,
                onClick = {
                  selectedProvider = provider
                  testMessage = null
                  testSucceeded = null
                },
                colors =
                  RadioButtonDefaults.colors(
                    selectedColor = colors.accentBlue,
                    unselectedColor = colors.textSecondary,
                  ),
              )
              Spacer(Modifier.width(4.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = provider.label,
                  style =
                    MaterialTheme.typography.bodyMedium.copy(
                      fontSize = 14.5.sp,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                  color = if (colors.isDark) Color.White else colors.textPrimary,
                )
                Text(
                  text = provider.subtitle,
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                  color = colors.textSecondary,
                )
              }
            }
          }
        }

        AnimatedVisibility(visible = selectedProvider == DnsProvider.CUSTOM) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            OutlinedTextField(
              value = customUrlInput,
              onValueChange = {
                customUrlInput = it
                testMessage = null
                testSucceeded = null
              },
              label = { Text("Custom DoH URL") },
              placeholder = { Text("https://dns.example.com/dns-query") },
              singleLine = true,
              isError = showCustomError,
              supportingText =
                if (showCustomError) {
                  { Text("URL must start with https:// and be valid") }
                } else {
                  null
                },
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedTextColor = colors.textPrimary,
                  unfocusedTextColor = colors.textPrimary,
                  focusedLabelColor = colors.accentBlue,
                  unfocusedLabelColor = colors.textSecondary,
                  focusedPlaceholderColor = colors.textTertiary,
                  unfocusedPlaceholderColor = colors.textTertiary,
                  focusedBorderColor = colors.accentBlue,
                  unfocusedBorderColor =
                    if (colors.isDark) Color.White.copy(alpha = 0.2f)
                    else Color.Black.copy(alpha = 0.2f),
                  cursorColor = colors.accentBlue,
                ),
              modifier = Modifier.fillMaxWidth().testTag("doh_custom_url_input"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              isTesting = true
              testMessage = null
              testSucceeded = null
              scope.launch {
                val res = AppDns.testProvider(selectedProvider, customUrlInput)
                isTesting = false
                res
                  .onSuccess { info ->
                    val ipUnit = if (info.resolvedCount == 1) "IP" else "IPs"
                    testSucceeded = true
                    testMessage =
                      "Reachable · ${info.latencyMs} ms (${info.resolvedCount} $ipUnit)"
                  }
                  .onFailure { err ->
                    testSucceeded = false
                    testMessage =
                      "Failed: ${err.javaClass.simpleName} (falls back to System DNS)"
                  }
              }
            },
            enabled = !isTesting && (selectedProvider != DnsProvider.CUSTOM || customValid),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("doh_test_button"),
          ) {
            if (isTesting) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = colors.accentBlue,
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text("Testing…", color = colors.textPrimary)
            } else {
              Text("Test DNS", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
            }
          }
        }

        val statusMsg = testMessage
        if (!statusMsg.isNullOrBlank()) {
          Text(
            text = statusMsg,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color =
              when (testSucceeded) {
                true -> Color(0xFF30D158)
                false -> Color(0xFFFF9F0A)
                null -> colors.textSecondary
              },
            modifier = Modifier.padding(top = 2.dp).testTag("doh_test_result"),
          )
        }

        Text(
          text =
            "Helps bypass ISP DNS blocks and slow carrier lookups for addons and CloudStream sources. " +
              "Does not bypass Cloudflare challenges or IP/SNI blocks. " +
              "Plugins that create their own private HTTP client may bypass this setting.",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
          color = colors.textSecondary.copy(alpha = 0.85f),
          modifier = Modifier.padding(top = 6.dp),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (AppDns.setProvider(selectedProvider, customUrlInput)) {
            onApplied(AppDns.displayLabel())
          }
        },
        enabled = canApply,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = colors.accentBlue,
            contentColor = contrastingOnColor(colors.accentBlue),
          ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("doh_apply_button"),
      ) {
        Text("Apply", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("doh_cancel_button"),
      ) {
        Text("Cancel", color = colors.textSecondary)
      }
    },
  )
}
