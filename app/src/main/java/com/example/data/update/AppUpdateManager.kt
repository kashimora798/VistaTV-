package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Single configurable remote JSON endpoint for Vista TV in-app updates (e.g. https://api.npoint.io/<your-bin-id>).
 *
 * Expected JSON format:
 * {
 *   "version": "1.2.0",
 *   "versionCode": 3,
 *   "apkUrl": "https://your-direct-apk-link/vista-tv.apk",
 *   "changelog": ["Bullet 1", "Bullet 2", "Bullet 3"],
 *   "forceUpdate": false
 * }
 */
const val UPDATE_CONFIG_URL = "https://api.npoint.io/51a10f5f94eb100f42b7"

const val PREFS_UPDATE_STORE = "vista_update_prefs"
const val KEY_LAST_SEEN_VERSION = "vista_last_seen_version"
const val KEY_PENDING_CHANGELOG_JSON = "vista_pending_changelog_json"
const val KEY_PENDING_VERSION = "vista_pending_version"

val CURRENT_RELEASE_CHANGELOG: List<String> =
  listOf(
    "Cleaner Settings: Full, readable menu titles without clutter, plus a new search bar that scrolls and gently highlights the exact option you tap.",
    "Home & Hero: Catalog Size is now right inside Home & Hero for easier tweaking.",
    "Steady Subtitles Menu: Switching between Tracks, Style, and Sync no longer makes the menu jump or resize.",
    "In-App Feedback: Send bug reports or suggestions straight from Settings in the background without opening Gmail.",
    "Accurate Version Info: About now displays your current app version properly.",
  )

data class RemoteUpdateInfo(
  val version: String = "",
  val versionCode: Int = 0,
  val apkUrl: String = "",
  val changelog: List<String> = emptyList(),
  val forceUpdate: Boolean = false,
)

data class WhatsNewState(
  val version: String,
  val changelog: List<String>,
)

sealed interface AppUpdateUiState {
  data object Idle : AppUpdateUiState
  data object Checking : AppUpdateUiState
  data class UpdateAvailable(val info: RemoteUpdateInfo) : AppUpdateUiState
  data class Downloading(
    val info: RemoteUpdateInfo,
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : AppUpdateUiState
  data class ReadyToInstall(
    val info: RemoteUpdateInfo,
    val apkFile: File,
    val canInstallPackages: Boolean,
    val waitingForPermission: Boolean = false,
  ) : AppUpdateUiState
  data class Error(
    val info: RemoteUpdateInfo,
    val message: String,
  ) : AppUpdateUiState
}

object AppUpdateVersionComparator {
  fun isNewerUpdate(
    remote: RemoteUpdateInfo,
    installedVersionCode: Int,
    installedVersionName: String,
  ): Boolean {
    if (remote.apkUrl.isBlank()) return false
    if (remote.versionCode > installedVersionCode) return true
    if (remote.versionCode > 0 && remote.versionCode < installedVersionCode) return false
    return compareSemanticVersions(remote.version, installedVersionName) > 0
  }

  fun compareSemanticVersions(a: String, b: String): Int {
    val partsA = normalizeParts(a)
    val partsB = normalizeParts(b)
    val maxLen = maxOf(partsA.size, partsB.size)
    for (i in 0 until maxLen) {
      val va = partsA.getOrElse(i) { 0 }
      val vb = partsB.getOrElse(i) { 0 }
      if (va != vb) return va.compareTo(vb)
    }
    return 0
  }

  private fun normalizeParts(raw: String): List<Int> =
    raw.trim()
      .removePrefix("v")
      .removePrefix("V")
      .substringBefore("-")
      .split(".")
      .mapNotNull { it.trim().toIntOrNull() }
}

class AppUpdateManager(private val context: Context) {
  private val appContext = context.applicationContext
  private val prefs by lazy {
    appContext.getSharedPreferences(PREFS_UPDATE_STORE, Context.MODE_PRIVATE)
  }
  private val gson = Gson()
  private val checkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(3_500, TimeUnit.MILLISECONDS)
      .readTimeout(3_500, TimeUnit.MILLISECONDS)
      .callTimeout(4_000, TimeUnit.MILLISECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("ota_check") {
          ok.connectionPool.evictAll()
        }
      }
  }
  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("ota_download") {
          ok.connectionPool.evictAll()
        }
      }
  }

  private val _state = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
  val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

  private val _settingsStatus = MutableStateFlow<String?>(null)
  val settingsStatus: StateFlow<String?> = _settingsStatus.asStateFlow()

  private val _whatsNew = MutableStateFlow<WhatsNewState?>(null)
  val whatsNew: StateFlow<WhatsNewState?> = _whatsNew.asStateFlow()

  private var downloadJob: Job? = null

  fun currentVersionName(): String = BuildConfig.VERSION_NAME
  fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

  fun checkWhatsNewOnLaunch() {
    val currentVersion = currentVersionName()
    val lastSeen = prefs.getString(KEY_LAST_SEEN_VERSION, null)
    if (lastSeen == currentVersion) return

    val pendingVersion = prefs.getString(KEY_PENDING_VERSION, null)
    val storedChangelog =
      if (pendingVersion == currentVersion) {
        decodeChangelog(prefs.getString(KEY_PENDING_CHANGELOG_JSON, null))
      } else {
        emptyList()
      }
    val notes = storedChangelog.ifEmpty { CURRENT_RELEASE_CHANGELOG }
    _whatsNew.value = WhatsNewState(version = currentVersion, changelog = notes)
  }

  fun dismissWhatsNew() {
    prefs.edit()
      .putString(KEY_LAST_SEEN_VERSION, currentVersionName())
      .remove(KEY_PENDING_CHANGELOG_JSON)
      .remove(KEY_PENDING_VERSION)
      .apply()
    _whatsNew.value = null
  }

  fun canRequestPackageInstalls(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      appContext.packageManager.canRequestPackageInstalls()
    } else {
      true
    }

  fun refreshInstallPermissionState() {
    val current = _state.value
    if (current is AppUpdateUiState.ReadyToInstall) {
      val granted = canRequestPackageInstalls()
      if (granted != current.canInstallPackages || (granted && current.waitingForPermission)) {
        _state.value =
          current.copy(
            canInstallPackages = granted,
            waitingForPermission = false,
          )
      }
    }
  }

  suspend fun checkForUpdates(
    configUrl: String = UPDATE_CONFIG_URL,
    isManual: Boolean = false,
  ) {
    val trimmedUrl = configUrl.trim()
    if (trimmedUrl.isBlank() || trimmedUrl.contains("YOUR_BIN_ID", ignoreCase = true)) {
      if (isManual) {
        _settingsStatus.value = "You are on the latest version"
      }
      return
    }
    if (_state.value is AppUpdateUiState.Downloading || _state.value is AppUpdateUiState.ReadyToInstall) {
      return
    }
    if (isManual) {
      _settingsStatus.value = "Checking for updates..."
    }
    val previousState = _state.value
    _state.value = AppUpdateUiState.Checking

    val result =
      withContext(Dispatchers.IO) {
        runCatching {
          val request =
            Request.Builder()
              .url(trimmedUrl)
              .header("Accept", "application/json")
              .header("Cache-Control", "no-cache")
              .build()
          checkHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            parseRemoteUpdateInfo(body)
          }
        }
      }

    result.onSuccess { remote ->
      // When remote version matches the installed version, prefer live releaseNotes for What's New
      val remoteVerClean = remote.version.trim().removePrefix("v").removePrefix("V")
      val currentVerClean = currentVersionName().trim().removePrefix("v").removePrefix("V")
      val matchesCurrentVersion =
        (remoteVerClean.isNotBlank() && remoteVerClean == currentVerClean) ||
          (remote.versionCode > 0 && remote.versionCode == currentVersionCode())
      if (matchesCurrentVersion && remote.changelog.isNotEmpty()) {
        prefs.edit()
          .putString(KEY_PENDING_VERSION, currentVersionName())
          .putString(KEY_PENDING_CHANGELOG_JSON, gson.toJson(remote.changelog))
          .apply()
        if (_whatsNew.value != null) {
          _whatsNew.value =
            WhatsNewState(
              version = currentVersionName(),
              changelog = remote.changelog,
            )
        }
      }

      val isNewer =
        AppUpdateVersionComparator.isNewerUpdate(
          remote = remote,
          installedVersionCode = currentVersionCode(),
          installedVersionName = currentVersionName(),
        )
      if (isNewer) {
        _settingsStatus.value = "Update available: v${remote.version}"
        _state.value = AppUpdateUiState.UpdateAvailable(remote)
      } else {
        _settingsStatus.value =
          if (isManual) "You are on the latest version"
          else null
        _state.value = if (previousState is AppUpdateUiState.UpdateAvailable) previousState else AppUpdateUiState.Idle
      }
    }.onFailure {
      // Fail silently on automatic launch checks; report softly on manual Settings checks.
      _settingsStatus.value =
        if (isManual) "Couldn't reach update server. Try again later."
        else null
      _state.value = AppUpdateUiState.Idle
    }
  }

  fun dismissUpdateModal() {
    val current = _state.value
    val isForced =
      when (current) {
        is AppUpdateUiState.UpdateAvailable -> current.info.forceUpdate
        is AppUpdateUiState.Downloading -> current.info.forceUpdate
        is AppUpdateUiState.ReadyToInstall -> current.info.forceUpdate
        is AppUpdateUiState.Error -> current.info.forceUpdate
        else -> false
      }
    if (isForced) return
    downloadJob?.cancel()
    downloadJob = null
    _state.value = AppUpdateUiState.Idle
  }

  fun attachDownloadJob(job: Job) {
    downloadJob?.cancel()
    downloadJob = job
  }

  suspend fun startInAppDownload(info: RemoteUpdateInfo) {
    if (info.apkUrl.isBlank()) {
      _state.value = AppUpdateUiState.Error(info, "Update download link is missing.")
      return
    }
    _state.value =
      AppUpdateUiState.Downloading(
        info = info,
        progress = 0f,
        downloadedBytes = 0L,
        totalBytes = -1L,
      )

    val outcome =
      withContext(Dispatchers.IO) {
        runCatching {
          val updateDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
          val partFile = File(updateDir, "vista-tv-update.apk.part")
          val finalFile = File(updateDir, "vista-tv-update.apk")
          if (partFile.exists()) partFile.delete()

          val request =
            Request.Builder()
              .url(info.apkUrl)
              .header("Accept", "application/vnd.android.package-archive,*/*")
              .build()

          httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              error("Download failed (HTTP ${response.code})")
            }
            val body = response.body ?: error("Empty download response")
            val total = body.contentLength()
            var downloaded = 0L
            var lastEmitMs = 0L

            body.byteStream().use { input ->
              FileOutputStream(partFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                  val read = input.read(buffer)
                  if (read == -1) break
                  output.write(buffer, 0, read)
                  downloaded += read
                  val now = System.currentTimeMillis()
                  if (now - lastEmitMs >= 80L || (total > 0 && downloaded >= total)) {
                    lastEmitMs = now
                    val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    _state.value =
                      AppUpdateUiState.Downloading(
                        info = info,
                        progress = fraction,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                      )
                  }
                }
                output.flush()
              }
            }
          }

          if (!partFile.exists() || partFile.length() < 100_000L) {
            partFile.delete()
            error("Downloaded APK file appears incomplete.")
          }
          if (finalFile.exists()) finalFile.delete()
          if (!partFile.renameTo(finalFile)) {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
          }
          // Save changelog so post-update "What's New" displays the exact release notes.
          prefs.edit()
            .putString(KEY_PENDING_VERSION, info.version)
            .putString(KEY_PENDING_CHANGELOG_JSON, gson.toJson(info.changelog))
            .apply()
          finalFile
        }
      }

    outcome.onSuccess { apkFile ->
      _state.value =
        AppUpdateUiState.ReadyToInstall(
          info = info,
          apkFile = apkFile,
          canInstallPackages = canRequestPackageInstalls(),
        )
    }.onFailure { err ->
      if (err is CancellationException) {
        _state.value = AppUpdateUiState.Idle
        return@onFailure
      }
      _state.value =
        AppUpdateUiState.Error(
          info = info,
          message = err.message ?: "Download failed. Please try again.",
        )
    }
  }

  fun openUnknownSourcesSettings(activityContext: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val current = _state.value
      if (current is AppUpdateUiState.ReadyToInstall) {
        _state.value = current.copy(waitingForPermission = true)
      }
      val intent =
        Intent(
          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
          Uri.parse("package:${appContext.packageName}"),
        ).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { activityContext.startActivity(intent) }
    }
  }

  fun launchApkInstaller(activityContext: Context, apkFile: File): Boolean {
    if (!canRequestPackageInstalls()) {
      openUnknownSourcesSettings(activityContext)
      return false
    }
    return runCatching {
      val uri =
        FileProvider.getUriForFile(
          appContext,
          "${appContext.packageName}.fileprovider",
          apkFile,
        )
      val installIntent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(uri, "application/vnd.android.package-archive")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      activityContext.startActivity(installIntent)
      true
    }.getOrElse {
      val current = _state.value
      if (current is AppUpdateUiState.ReadyToInstall) {
        _state.value = AppUpdateUiState.Error(current.info, "Unable to launch package installer.")
      }
      false
    }
  }

  private fun parseRemoteUpdateInfo(rawJson: String): RemoteUpdateInfo {
    val root = runCatching { JsonParser.parseString(rawJson).asJsonObject }.getOrNull()
      ?: error("Invalid update JSON")
    val version =
      firstNonBlankString(root, "versionName", "version")
    val versionCode =
      root.get("versionCode")?.takeIf { !it.isJsonNull }?.let {
        runCatching { it.asInt }.getOrNull()
      } ?: 0
    val apkUrl =
      firstNonBlankString(root, "apkUrl", "downloadUrl", "url")
    val forceUpdate =
      (root.get("forceUpdate") ?: root.get("mandatory"))
        ?.takeIf { !it.isJsonNull }
        ?.let { runCatching { it.asBoolean }.getOrNull() }
        ?: false
    val notesList = extractReleaseNotesLines(root)
    return RemoteUpdateInfo(
      version = version.trim(),
      versionCode = versionCode,
      apkUrl = apkUrl.trim(),
      changelog = notesList,
      forceUpdate = forceUpdate,
    )
  }

  private fun firstNonBlankString(obj: JsonObject, vararg keys: String): String {
    for (key in keys) {
      val el = obj.get(key) ?: continue
      if (el.isJsonNull || !el.isJsonPrimitive) continue
      val value = runCatching { el.asString }.getOrNull()?.trim().orEmpty()
      if (value.isNotBlank()) return value
    }
    return ""
  }

  private fun extractReleaseNotesLines(obj: JsonObject): List<String> {
    val keys = listOf("releaseNotes", "changelog", "changelogs", "notes")
    for (key in keys) {
      val element = obj.get(key) ?: continue
      if (element.isJsonNull) continue
      val lines = parseNotesElement(element)
      if (lines.isNotEmpty()) return lines
    }
    return emptyList()
  }

  private fun parseNotesElement(element: JsonElement): List<String> {
    return when {
      element.isJsonArray ->
        element.asJsonArray.flatMap { item ->
          if (item.isJsonNull) emptyList()
          else splitPreservingLines(runCatching { item.asString }.getOrNull().orEmpty())
        }
      element.isJsonPrimitive ->
        splitPreservingLines(runCatching { element.asString }.getOrNull().orEmpty())
      else -> emptyList()
    }
  }

  private fun splitPreservingLines(raw: String): List<String> =
    raw.replace("\r\n", "\n")
      .replace("\r", "\n")
      .split("\n")
      .map { line ->
        line.trim()
          .removePrefix("•")
          .removePrefix("- ")
          .removePrefix("* ")
          .trim()
      }
      .filter { it.isNotBlank() }

  private fun decodeChangelog(rawJson: String?): List<String> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return runCatching {
      val type = TypeToken.getParameterized(List::class.java, String::class.java).type
      gson.fromJson<List<String?>>(rawJson, type)?.filterNotNull()?.filter { it.isNotBlank() }.orEmpty()
    }.getOrDefault(emptyList())
  }
}

fun formatUpdateBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 MB"
  val mb = bytes / (1024.0 * 1024.0)
  return String.format(java.util.Locale.US, "%.1f MB", mb)
}
