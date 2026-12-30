package com.example.data.feedback

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Serverless in-app feedback via Google Forms HTTP POST.
 * Submissions POST silently straight to the linked Google Sheet on Dispatchers.IO.
 * Falls back to `mailto:` / Gmail only on a genuine network exception or missing form URL.
 */
object FeedbackConfig {
  const val GOOGLE_FORM_URL =
    "https://docs.google.com/forms/d/e/1FAIpQLSeUx7dq30XkPD6eJ5uYi-mkUeq_43M3mTwnbPKzrigZ5ylkJw/formResponse"
  const val ENTRY_CATEGORY = "entry.1259173192"
  const val ENTRY_MESSAGE = "entry.1723357979"
  const val ENTRY_EMAIL = "entry.479401339"
  const val ENTRY_METADATA = "entry.457815385"
  const val FEEDBACK_FALLBACK_EMAIL = "support@vistatv.app"
}

enum class FeedbackCategory(val label: String) {
  BUG("Bug Report"),
  FEATURE("Feature Request"),
  STREAM("Stream / Source Issue"),
  OTHER("Other"),
}

sealed interface FeedbackSubmitResult {
  data object SentViaForm : FeedbackSubmitResult
  data object OpenedEmailFallback : FeedbackSubmitResult
  data class Error(val message: String) : FeedbackSubmitResult
}

object FeedbackManager {
  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .writeTimeout(12, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("feedback") {
          ok.connectionPool.evictAll()
        }
      }
  }

  fun isGoogleFormConfigured(): Boolean {
    val url = FeedbackConfig.GOOGLE_FORM_URL.trim()
    return url.startsWith("https://docs.google.com/forms/") &&
      url.contains("/formResponse") &&
      !url.contains("YOUR_FORM_ID", ignoreCase = true)
  }

  fun buildDeviceMetadata(): String {
    val manufacturer = Build.MANUFACTURER.orEmpty().trim()
    val model = Build.MODEL.orEmpty().trim()
    val deviceName =
      when {
        manufacturer.isBlank() && model.isBlank() -> "Android Device"
        model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> "$manufacturer $model".trim()
      }
    return "Vista TV v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · " +
      "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · $deviceName"
  }

  suspend fun submitFeedback(
    context: Context,
    category: FeedbackCategory,
    message: String,
    contact: String,
  ): FeedbackSubmitResult {
    val cleanMessage = message.trim()
    val cleanContact = contact.trim()
    if (cleanMessage.isBlank()) {
      return FeedbackSubmitResult.Error("Please enter a message before sending.")
    }
    val metadata = buildDeviceMetadata()

    if (!isGoogleFormConfigured()) {
      return openMailtoFallback(
        context = context,
        category = category,
        message = cleanMessage,
        contact = cleanContact,
        metadata = metadata,
      )
    }

    var hitNetworkException = false
    val result =
      withContext(Dispatchers.IO) {
        try {
          val body =
            FormBody.Builder()
              .add(FeedbackConfig.ENTRY_CATEGORY, category.label)
              .add(FeedbackConfig.ENTRY_MESSAGE, cleanMessage)
              .add(FeedbackConfig.ENTRY_EMAIL, cleanContact.ifBlank { "Not provided" })
              .add(FeedbackConfig.ENTRY_METADATA, metadata)
              .build()
          val request =
            Request.Builder()
              .url(FeedbackConfig.GOOGLE_FORM_URL.trim())
              .header("Content-Type", "application/x-www-form-urlencoded")
              .post(body)
              .build()
          httpClient.newCall(request).execute().use { response ->
            // Treat HTTP 200, 204, or 302/303 redirect completion as success
            if (
              response.isSuccessful ||
                response.code == 200 ||
                response.code == 204 ||
                response.code == 302 ||
                response.code == 303
            ) {
              FeedbackSubmitResult.SentViaForm
            } else {
              FeedbackSubmitResult.Error("Could not send feedback (${response.code}). Please try again.")
            }
          }
        } catch (io: IOException) {
          hitNetworkException = true
          FeedbackSubmitResult.Error(
            io.localizedMessage?.takeIf { it.isNotBlank() }
              ?: "Network error while sending feedback."
          )
        } catch (err: Exception) {
          FeedbackSubmitResult.Error(
            err.localizedMessage?.takeIf { it.isNotBlank() }
              ?: "Could not send feedback right now."
          )
        }
      }

    // Only launch mailto: / Gmail fallback on an actual network exception (or missing form URL above)
    return if (hitNetworkException) {
      val fallback =
        openMailtoFallback(
          context = context,
          category = category,
          message = cleanMessage,
          contact = cleanContact,
          metadata = metadata,
        )
      if (fallback is FeedbackSubmitResult.OpenedEmailFallback) fallback else result
    } else {
      result
    }
  }

  private fun openMailtoFallback(
    context: Context,
    category: FeedbackCategory,
    message: String,
    contact: String,
    metadata: String,
  ): FeedbackSubmitResult {
    val subject = "[Vista TV v${BuildConfig.VERSION_NAME}] ${category.label}"
    val body =
      buildString {
        appendLine("Category: ${category.label}")
        if (contact.isNotBlank()) {
          appendLine("Contact: $contact")
        }
        appendLine()
        appendLine(message)
        appendLine()
        appendLine("---")
        appendLine(metadata)
      }
    val intent =
      Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(FeedbackConfig.FEEDBACK_FALLBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return try {
      context.startActivity(intent)
      FeedbackSubmitResult.OpenedEmailFallback
    } catch (_: ActivityNotFoundException) {
      FeedbackSubmitResult.Error("Network error and no email app available.")
    }
  }
}
