package com.example.data.local

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight startup cache-version guard executed strictly on [Dispatchers.IO].
 * Safely clears stale temporary subtitle/home-cache temp files when upgrading from an older
 * app build without ever touching user profiles, library, history, or preferences.
 */
object StartupCacheMaintenance {
  private const val PREFS_NAME = "vista_cache_meta"
  private const val KEY_CACHE_VERSION = "cache_version"
  const val CURRENT_CACHE_VERSION = 23

  suspend fun ensureCacheVersionOnIo(context: Context) {
    withContext(Dispatchers.IO) {
      runCatching {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedVersion = prefs.getInt(KEY_CACHE_VERSION, 0)
        if (storedVersion >= CURRENT_CACHE_VERSION) return@runCatching

        // Wipe stale cached subtitle files & leftover .tmp files from older versions
        runCatching {
          val subCache = File(appCtx.cacheDir, "subtitle_cache")
          if (subCache.exists()) subCache.deleteRecursively()
        }
        runCatching {
          appCtx.filesDir.listFiles { f -> f.isFile && f.name.endsWith(".tmp") }?.forEach { it.delete() }
        }
        prefs.edit().putInt(KEY_CACHE_VERSION, CURRENT_CACHE_VERSION).apply()
      }
    }
  }
}
