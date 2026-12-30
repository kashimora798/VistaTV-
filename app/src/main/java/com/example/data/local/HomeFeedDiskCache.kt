package com.example.data.local

import android.content.Context
import com.example.data.addon.VodCatalogItem
import com.google.gson.Gson
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight atomic JSON disk cache for the Home feed & Spotlight hero items.
 *
 * Persists the last successfully loaded trending hero pools and catalog rows under
 * `filesDir/home_feed_cache.json` so cold launch renders Home & Spotlight on frame 1
 * while fresh network data updates quietly in the background.
 */
data class HomeFeedCacheSnapshot(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val savedAtMs: Long = 0L,
  val profileSlotId: String = "default",
  val trendingMovies: List<VodCatalogItem> = emptyList(),
  val trendingSeries: List<VodCatalogItem> = emptyList(),
  val homeFeedCatalogs: Map<String, List<VodCatalogItem>> = emptyMap(),
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 2
  }
}

object HomeFeedDiskCache {
  private const val CACHE_FILE_NAME = "home_feed_cache.json"
  private const val MAX_HERO_ITEMS_PER_POOL = 20
  private const val MAX_ITEMS_PER_ROW = 20
  private const val MAX_CACHED_ROWS = 24

  private val gson = Gson()
  private val writeLock = Any()

  fun cacheFileFor(context: Context): File =
    File(context.applicationContext.filesDir, CACHE_FILE_NAME)

  fun serialize(snapshot: HomeFeedCacheSnapshot): String = gson.toJson(snapshot)

  fun deserialize(raw: String): HomeFeedCacheSnapshot? =
    runCatching {
      val parsed = gson.fromJson(raw, HomeFeedCacheSnapshot::class.java) ?: return@runCatching null
      if (parsed.schemaVersion != HomeFeedCacheSnapshot.CURRENT_SCHEMA_VERSION) {
        return@runCatching null
      }
      val safeMovies =
        (parsed.trendingMovies as List<VodCatalogItem?>?)
          .orEmpty()
          .mapNotNull { it?.sanitized() }
          .filter { it.id.isNotBlank() && it.name.isNotBlank() }
      val safeSeries =
        (parsed.trendingSeries as List<VodCatalogItem?>?)
          .orEmpty()
          .mapNotNull { it?.sanitized() }
          .filter { it.id.isNotBlank() && it.name.isNotBlank() }
      val safeRows =
        (parsed.homeFeedCatalogs as Map<String?, List<VodCatalogItem?>?>?)
          .orEmpty()
          .entries
          .take(MAX_CACHED_ROWS)
          .mapNotNull { (k, v) ->
            val key = k?.trim().orEmpty()
            if (key.isBlank()) return@mapNotNull null
            val cleanList =
              v.orEmpty()
                .mapNotNull { it?.sanitized() }
                .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                .take(MAX_ITEMS_PER_ROW)
            if (cleanList.isEmpty()) null else key to cleanList
          }
          .toMap()
      if (safeMovies.isEmpty() && safeSeries.isEmpty() && safeRows.isEmpty()) {
        null
      } else {
        parsed.copy(
          profileSlotId = (parsed.profileSlotId as String?)?.trim().orEmpty().ifBlank { "default" },
          trendingMovies = safeMovies.take(MAX_HERO_ITEMS_PER_POOL),
          trendingSeries = safeSeries.take(MAX_HERO_ITEMS_PER_POOL),
          homeFeedCatalogs = safeRows,
        )
      }
    }.getOrNull()

  suspend fun load(context: Context): HomeFeedCacheSnapshot? =
    withContext(Dispatchers.IO) {
      val file = cacheFileFor(context)
      if (!file.exists() || file.length() <= 2L) return@withContext null
      runCatching { deserialize(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

  suspend fun save(
    context: Context,
    trendingMovies: List<VodCatalogItem>,
    trendingSeries: List<VodCatalogItem>,
    homeFeedCatalogs: Map<String, List<VodCatalogItem>>,
    profileSlotId: String = "default",
  ) {
    if (trendingMovies.isEmpty() && trendingSeries.isEmpty() && homeFeedCatalogs.isEmpty()) return
    withContext(Dispatchers.IO) {
      val trimmedRows =
        homeFeedCatalogs.entries
          .filter { it.key.isNotBlank() && it.value.isNotEmpty() }
          .take(MAX_CACHED_ROWS)
          .associate { (k, v) -> k to v.take(MAX_ITEMS_PER_ROW) }
      val snapshot =
        HomeFeedCacheSnapshot(
          schemaVersion = HomeFeedCacheSnapshot.CURRENT_SCHEMA_VERSION,
          savedAtMs = System.currentTimeMillis(),
          profileSlotId = profileSlotId.ifBlank { "default" },
          trendingMovies = trendingMovies.take(MAX_HERO_ITEMS_PER_POOL),
          trendingSeries = trendingSeries.take(MAX_HERO_ITEMS_PER_POOL),
          homeFeedCatalogs = trimmedRows,
        )
      val payload = runCatching { serialize(snapshot) }.getOrNull() ?: return@withContext
      val file = cacheFileFor(context)
      synchronized(writeLock) {
        runCatching {
          val parent = file.parentFile
          if (parent != null && !parent.exists()) parent.mkdirs()
          val tmp = File(parent ?: context.applicationContext.filesDir, "$CACHE_FILE_NAME.tmp")
          tmp.writeText(payload, Charsets.UTF_8)
          if (!tmp.renameTo(file)) {
            file.writeText(payload, Charsets.UTF_8)
            tmp.delete()
          }
        }
      }
    }
  }
}
