package com.example.data.addon

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AddonDiagnosticEntry(
  val id: Long,
  val timestampMs: Long,
  val sourceName: String,
  val message: String,
  val category: String = "Stream",
)

/**
 * Stores non-intrusive provider & CloudStream plugin diagnostic logs so empty or failing
 * providers stay hidden from the player/sources filter bar while remaining inspectable
 * in Settings -> Addons.
 */
object AddonDiagnosticsStore {
  private const val TAG = "AddonDiagnostics"
  private const val MAX_ENTRIES = 60

  private val _entries = MutableStateFlow<List<AddonDiagnosticEntry>>(emptyList())
  val entries: StateFlow<List<AddonDiagnosticEntry>> = _entries.asStateFlow()

  private var nextId = 1L

  fun record(
    sourceName: String,
    message: String,
    category: String = "Stream",
  ) {
    val cleanSource = sourceName.trim().ifBlank { "Addon" }
    val cleanMsg =
      message
        .replace("\\r\\n", "\n")
        .replace("\\n", "\n")
        .replace("\\r", "\n")
        .replace("\u00B4n", "\n")
        .replace("`n", "\n")
        .replace(Regex("""(?<=^|[\s,;:.)])'n(?=\s|$)"""), "\n")
        .trim()
        .ifBlank { "No streams returned" }
    runCatching { Log.w(TAG, "[$category] $cleanSource: $cleanMsg") }
    val now = System.currentTimeMillis()
    _entries.update { prev ->
      val latestSame =
        prev.firstOrNull {
          it.sourceName.equals(cleanSource, ignoreCase = true) &&
            it.message.equals(cleanMsg, ignoreCase = true) &&
            (now - it.timestampMs) < 15_000L
        }
      if (latestSame != null) {
        prev
      } else {
        val entry =
          AddonDiagnosticEntry(
            id = nextId++,
            timestampMs = now,
            sourceName = cleanSource,
            message = cleanMsg,
            category = category,
          )
        (listOf(entry) + prev).take(MAX_ENTRIES)
      }
    }
  }

  fun clear() {
    _entries.value = emptyList()
  }
}
