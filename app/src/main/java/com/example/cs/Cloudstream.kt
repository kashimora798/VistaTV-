package com.example.cs

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

data class CsRepo(
    val url: String,
    val name: String,
    val description: String = "",
)

data class CsPlugin(
    val name: String,
    val internalName: String,
    val url: String,
    val version: Int,
    val description: String = "",
    val authors: List<String> = emptyList(),
    val language: String = "",
    val tvTypes: List<String> = emptyList(),
    val iconUrl: String? = null,
    val fileSize: Long = 0,
    val working: Boolean = true,
)

data class CsRepoFetchResult(
    val repo: CsRepo,
    val plugins: List<CsPlugin>,
)

object Cloudstream {
    private const val LIST_TIMEOUT_MS = 25_000L
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(com.example.data.AppDns.dns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
            .also { ok ->
                com.example.data.AppDns.registerResetHook("cloudstream_list") {
                    ok.connectionPool.evictAll()
                }
            }
    }

    /**
     * Normalizes repository input supporting `https://`, `http://`, `cloudstreamrepo://<url>`,
     * and bare `cutt.ly` short codes.
     */
    fun normalizeInputUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("cloudstreamrepo://", ignoreCase = true) -> {
                val rest = trimmed.substring("cloudstreamrepo://".length).trim()
                if (rest.startsWith("http://", ignoreCase = true) || rest.startsWith("https://", ignoreCase = true)) {
                    rest
                } else {
                    "https://$rest"
                }
            }
            trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true) -> {
                trimmed
            }
            trimmed.startsWith("cutt.ly/", ignoreCase = true) -> {
                "https://$trimmed"
            }
            !trimmed.contains('/') && !trimmed.contains('.') -> {
                "https://cutt.ly/$trimmed"
            }
            else -> "https://$trimmed"
        }
    }

    /**
     * Follows redirects via OkHttp (for `cutt.ly` short codes or redirected repo endpoints)
     * and returns `(finalUrl, responseBody)`.
     */
    suspend fun fetchRepo(
        rawInput: String,
        httpClient: OkHttpClient = defaultHttpClient,
    ): CsRepoFetchResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeInputUrl(rawInput)
        require(normalizedUrl.isNotEmpty()) { "Repository URL cannot be empty." }

        val (finalUrl, body) = executeGet(httpClient, normalizedUrl)
        val trimmed = body.trimStart()
        when {
            trimmed.startsWith("{") -> {
                val json = JSONObject(trimmed)
                val repoName = json.optString("name").ifBlank { deriveNameFromUrl(finalUrl) }
                val repoDesc = json.optString("description")
                val listUrls = mutableListOf<String>()
                val pluginLists = json.optJSONArray("pluginLists")
                if (pluginLists != null) {
                    for (i in 0 until pluginLists.length()) {
                        val entry = pluginLists.optString(i).trim()
                        if (entry.isNotEmpty()) {
                            listUrls.add(normalizeInputUrl(entry))
                        }
                    }
                }
                val fetchedPlugins =
                    coroutineScope {
                        listUrls
                            .distinct()
                            .map { listUrl ->
                                async(Dispatchers.IO) {
                                    try {
                                        withTimeoutOrNull(LIST_TIMEOUT_MS) {
                                            val (_, listBody) = executeGet(httpClient, listUrl)
                                            parsePluginListJson(listBody)
                                        }.orEmpty()
                                    } catch (ce: CancellationException) {
                                        throw ce
                                    } catch (_: Throwable) {
                                        emptyList()
                                    }
                                }
                            }.awaitAll()
                            .flatten()
                    }
                val deduped =
                    fetchedPlugins
                        .distinctBy { it.internalName.ifBlank { it.name } }
                        .sortedBy { it.name.lowercase() }
                CsRepoFetchResult(
                    repo = CsRepo(url = finalUrl, name = repoName, description = repoDesc),
                    plugins = deduped,
                )
            }
            trimmed.startsWith("[") -> {
                val plugins =
                    parsePluginListJson(trimmed)
                        .distinctBy { it.internalName.ifBlank { it.name } }
                        .sortedBy { it.name.lowercase() }
                CsRepoFetchResult(
                    repo = CsRepo(url = finalUrl, name = deriveNameFromUrl(finalUrl)),
                    plugins = plugins,
                )
            }
            else -> {
                throw IOException("Repository response is not valid JSON.")
            }
        }
    }

    internal fun parsePluginListJson(rawJson: String): List<CsPlugin> {
        val trimmed = rawJson.trimStart()
        if (!trimmed.startsWith("[")) return emptyList()
        val array = JSONArray(trimmed)
        val result = ArrayList<CsPlugin>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val internalName = obj.optString("internalName").trim().ifBlank { name }
            val url = obj.optString("url").trim()
            if (name.isEmpty() || url.isEmpty()) continue
            val version = obj.optInt("version", 0)
            val description = obj.optString("description").trim()
            val authors = readStringList(obj.optJSONArray("authors"))
            val language = obj.optString("language").trim()
            val tvTypes = readStringList(obj.optJSONArray("tvTypes"))
            val iconUrl =
                obj.optString("iconUrl").trim().ifBlank { obj.optString("icon").trim() }
                    .takeIf { it.isNotEmpty() }
                    ?.replace("%size%", "128")
                    ?.takeUnless { it.contains("%s") }
            val fileSize = obj.optLong("fileSize", 0L)
            val status = obj.optInt("status", 1)
            result.add(
                CsPlugin(
                    name = name,
                    internalName = internalName,
                    url = url,
                    version = version,
                    description = description,
                    authors = authors,
                    language = language,
                    tvTypes = tvTypes,
                    iconUrl = iconUrl,
                    fileSize = fileSize,
                    working = (status != 0),
                )
            )
        }
        return result
    }

    private fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i).trim()
            if (value.isNotEmpty()) out.add(value)
        }
        return out
    }

    private fun deriveNameFromUrl(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#').trimEnd('/')
        val segment = clean.substringAfterLast('/')
        return when {
            segment.isNotBlank() && !segment.endsWith(".json", ignoreCase = true) -> segment
            else -> clean.removePrefix("https://").removePrefix("http://").substringBefore('/').ifBlank { "CloudStream Repo" }
        }
    }

    private suspend fun executeGet(client: OkHttpClient, url: String): Pair<String, String> =
        suspendCancellableCoroutine { cont ->
            val request =
                Request.Builder()
                    .url(url)
                    .get()
                    .header("User-Agent", DEFAULT_USER_AGENT)
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { resp ->
                            if (!resp.isSuccessful) {
                                if (cont.isActive) {
                                    cont.resumeWithException(IOException("HTTP ${resp.code} fetching $url"))
                                }
                                return
                            }
                            val finalUrl = resp.request.url.toString()
                            val body =
                                try {
                                    resp.body.string()
                                } catch (e: IOException) {
                                    if (cont.isActive) cont.resumeWithException(e)
                                    return
                                }
                            if (cont.isActive) {
                                cont.resume(finalUrl to body)
                            }
                        }
                    }
                }
            )
        }
}
