package com.lagradost.cloudstream3.plugins

import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

object RepositoryManager {
    @Volatile
    var onRepoAdded: ((String) -> Unit)? = null

    private val lock = Any()
    private val collected = mutableListOf<RepositoryData>()

    fun getRepositories(): Array<RepositoryData> = synchronized(lock) { collected.toTypedArray() }

    suspend fun addRepository(repository: RepositoryData) {
        val isNew = synchronized(lock) {
            if (collected.none { it.url == repository.url }) {
                collected.add(repository)
                true
            } else false
        }
        if (isNew) onRepoAdded?.invoke(repository.url)
    }

    suspend fun parseRepository(url: String): Repository? = withContext(Dispatchers.IO) {
        try {
            val conn = URL(url).openConnection().apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VistaTV")
            }
            val o = JSONObject(conn.getInputStream().bufferedReader().use { it.readText() })
            val lists = o.optJSONArray("pluginLists") ?: JSONArray()
            Repository(
                name = o.optString("name").ifEmpty { url },
                description = o.optString("description").ifEmpty { null },
                manifestVersion = o.optInt("manifestVersion", 1),
                pluginLists = (0 until lists.length()).mapNotNull { lists.optString(it).ifEmpty { null } },
                iconUrl = o.optString("iconUrl").ifEmpty { null },
            )
        } catch (_: Exception) {
            Repository(name = url)
        }
    }
}
