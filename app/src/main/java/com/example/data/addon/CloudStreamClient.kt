package com.example.data.addon

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Generic CloudStream repository & native plugin client.
 *
 * Supports any user-provided `repo.json`, direct `plugins.json` arrays/objects, `owner/repo`
 * shorthand, `cloudstreamrepo://` links, and shortcodes. Follows `pluginLists` recursively,
 * deduplicates extensions by `internalName + url`, delegates `.cs3`/`.apk` archives to
 * [CloudStreamPluginManager], and supports HTTP/Stremio JSON endpoints where applicable.
 */
class CloudStreamClient(
  private val httpClient: OkHttpClient = defaultHttpClient,
) {

  companion object {
    private val defaultHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .dns(com.example.data.AppDns.dns)
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
        .also { ok ->
          com.example.data.AppDns.registerResetHook("cloudstream_repo") {
            ok.connectionPool.evictAll()
          }
        }
    }
    private const val MAX_PLUGIN_LIST_DEPTH = 3
    private const val MAX_PLUGIN_LIST_FETCHES = 20

    fun isShortcodeInput(rawInput: String): Boolean {
      val trimmed = rawInput.trim()
      return trimmed.isNotEmpty() &&
        !trimmed.startsWith("http://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true) &&
        !trimmed.contains("://")
    }

    fun resolveShortcodeOrUrl(rawInput: String): String {
      val trimmed = rawInput.trim().removePrefix("cloudstreamrepo://").trim()
      if (trimmed.isBlank()) return ""

      if (!isShortcodeInput(trimmed)) {
        return normalizeRepoUrl(trimmed)
      }

      // Generic owner/repo shorthand on GitHub
      if (trimmed.contains('/')) {
        val parts = trimmed.trim('/').split('/')
        if (parts.size >= 2) {
          return "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/builds/repo.json"
        }
      }

      // Generic CloudStream shortcode resolution via cutt.ly (rentry fallback handled on fetch)
      return "https://cutt.ly/${URLEncoder.encode(trimmed, Charsets.UTF_8.name())}"
    }

    fun normalizeRepoUrl(rawUrl: String): String {
      var u = rawUrl.trim().removePrefix("cloudstreamrepo://").trim()
      if (u.startsWith("https://github.com/", ignoreCase = true) && !u.endsWith(".json", ignoreCase = true)) {
        val cleaned = u.removePrefix("https://github.com/").trimEnd('/')
        val segments = cleaned.split('/')
        if (segments.size >= 2) {
          return "https://raw.githubusercontent.com/${segments[0]}/${segments[1]}/builds/repo.json"
        }
      }
      if (u.contains("rentry.co/", ignoreCase = true) && !u.endsWith("/raw", ignoreCase = true)) {
        u = u.trimEnd('/') + "/raw"
      }
      return u
    }

    fun resolveAbsoluteAssetUrl(raw: String?, baseUrl: String): String? {
      val clean = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
      if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) return clean
      return runCatching {
        URI(baseUrl).resolve(clean).toString()
      }.getOrNull()
    }

    internal fun deriveRepoNameFromUrl(sourceUrl: String, shortcode: String? = null): String {
      shortcode?.trim()?.takeIf { it.isNotBlank() }?.let { return it.uppercase() }
      val uri = runCatching { URI(sourceUrl) }.getOrNull()
      val host = uri?.host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
      val segments =
        uri?.path
          ?.split('/')
          ?.map { it.trim() }
          ?.filter { it.isNotBlank() && !it.equals("builds", true) && !it.endsWith(".json", true) && !it.equals("raw", true) }
          .orEmpty()
      val lastMeaningful = segments.lastOrNull()
      return when {
        host != null && host.contains("githubusercontent.com", ignoreCase = true) && segments.size >= 2 ->
          "${segments[0]}/${segments[1]}"
        !lastMeaningful.isNullOrBlank() && lastMeaningful.length >= 2 -> lastMeaningful
        !host.isNullOrBlank() -> host
        else -> "CloudStream Repo"
      }
    }

    internal fun deriveRepoIconFallback(sourceUrl: String): String? {
      val uri = runCatching { URI(sourceUrl) }.getOrNull() ?: return null
      val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
      val segments = uri.path?.split('/')?.filter { it.isNotBlank() }.orEmpty()
      if ((host == "raw.githubusercontent.com" || host == "github.com") && segments.isNotEmpty()) {
        val owner = segments.first().trim()
        if (owner.isNotBlank()) return "https://github.com/$owner.png?size=128"
      }
      if (host.contains("jsdelivr.net") && segments.size >= 2 && segments[0] == "gh") {
        val owner = segments[1].trim()
        if (owner.isNotBlank()) return "https://github.com/$owner.png?size=128"
      }
      if (host.contains("cutt.ly") || host.contains("rentry.co") || host.contains("pastebin.com")) {
        return null
      }
      return "https://$host/favicon.ico"
    }

    fun dedupeExtensions(extensions: List<CloudStreamExtension>): List<CloudStreamExtension> {
      val bestByKey = LinkedHashMap<String, CloudStreamExtension>()
      for (ext in extensions) {
        val key = "${ext.internalName.trim().lowercase()}|${ext.url.trim().lowercase()}"
        val existing = bestByKey[key]
        if (existing == null || ext.version > existing.version) {
          bestByKey[key] = ext
        }
      }
      return bestByKey.values.toList()
    }

    fun parseRepoJson(
      rawJson: String,
      sourceUrl: String,
      shortcode: String? = null,
    ): CloudStreamRepo {
      val rootEl = JsonParser.parseString(rawJson.trim())
      if (rootEl.isJsonArray) {
        val derivedName = deriveRepoNameFromUrl(sourceUrl, shortcode)
        return CloudStreamRepo(
          url = sourceUrl,
          name = derivedName,
          description = "Direct plugin list",
          iconUrl = deriveRepoIconFallback(sourceUrl),
          shortcode = shortcode?.takeIf { it.isNotBlank() },
          pluginListUrls = emptyList(),
          enabled = true,
          lastSyncedMs = System.currentTimeMillis(),
        )
      }
      val root = rootEl.asJsonObject
      val name =
        root.optString("name")?.takeIf { it.isNotBlank() }
          ?: deriveRepoNameFromUrl(sourceUrl, shortcode)
      val desc = root.optString("description")
      val icon =
        resolveAbsoluteAssetUrl(root.optString("iconUrl") ?: root.optString("icon"), sourceUrl)
          ?: deriveRepoIconFallback(sourceUrl)
      val lists =
        root.optArray("pluginLists")
          ?.mapNotNull { el ->
            el.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
              ?.let { resolveAbsoluteAssetUrl(it, sourceUrl) ?: it }
          }
          .orEmpty()
      return CloudStreamRepo(
        url = sourceUrl,
        name = name,
        description = desc,
        iconUrl = icon,
        shortcode = shortcode?.takeIf { it.isNotBlank() },
        pluginListUrls = lists,
        enabled = true,
        lastSyncedMs = System.currentTimeMillis(),
      )
    }

    internal fun extractNestedPluginListUrls(rawJson: String, baseUrl: String): List<String> {
      val rootEl = runCatching { JsonParser.parseString(rawJson.trim()) }.getOrNull() ?: return emptyList()
      if (!rootEl.isJsonObject) return emptyList()
      return rootEl.asJsonObject.optArray("pluginLists")
        ?.mapNotNull { el ->
          el.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
            ?.let { resolveAbsoluteAssetUrl(it, baseUrl) ?: it }
        }
        .orEmpty()
    }

    fun parsePluginListJson(
      rawJson: String,
      repo: CloudStreamRepo,
      listUrl: String,
    ): List<CloudStreamExtension> {
      val rootEl: JsonElement = JsonParser.parseString(rawJson.trim())
      val arr =
        when {
          rootEl.isJsonArray -> rootEl.asJsonArray
          rootEl.isJsonObject ->
            rootEl.asJsonObject.optArray("plugins")
              ?: rootEl.asJsonObject.optArray("extensions")
          else -> null
        } ?: return emptyList()

      val result = ArrayList<CloudStreamExtension>(arr.size())
      for (el in arr) {
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        val status = o.optInt("status") ?: 1
        if (status == 0) continue
        val name = o.optString("name") ?: continue
        val url = o.optString("url") ?: continue
        val internalName = o.optString("internalName") ?: name
        val iconUrl =
          resolveAbsoluteAssetUrl(o.optString("iconUrl") ?: o.optString("icon"), listUrl)
            ?: repo.iconUrl
        val desc = o.optString("description")
        val lang = o.optString("language") ?: "en"
        val version = o.optInt("version") ?: 1
        val tvTypes =
          o.optArray("tvTypes")
            ?.mapNotNull { it.takeIf { t -> t.isJsonPrimitive }?.asString?.trim()?.takeIf { s -> s.isNotBlank() } }
            .orEmpty()
            .ifEmpty { listOf("Movie", "TvSeries") }
        val resolvedUrl = resolveAbsoluteAssetUrl(url, listUrl) ?: url
        val extId =
          "${repo.url.hashCode().toUInt().toString(16)}_${internalName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
        result.add(
          CloudStreamExtension(
            id = extId,
            name = name,
            internalName = internalName,
            url = resolvedUrl,
            repoUrl = repo.url,
            repoName = repo.name,
            iconUrl = iconUrl,
            description = desc,
            tvTypes = tvTypes,
            language = lang,
            version = version,
            installed = false,
            enabled = true,
            showOnHome = false,
          )
        )
      }
      return dedupeExtensions(result)
    }

    private fun JsonObject.optString(key: String): String? {
      val el = get(key) ?: return null
      if (el.isJsonNull || !el.isJsonPrimitive) return null
      return el.asString.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    private fun JsonObject.optInt(key: String): Int? {
      val el = get(key) ?: return null
      if (el.isJsonNull || !el.isJsonPrimitive) return null
      return runCatching { el.asInt }.getOrNull()
    }

    private fun JsonObject.optArray(key: String) =
      get(key)?.takeIf { it.isJsonArray }?.asJsonArray
  }

  suspend fun fetchRepositoryWithExtensions(input: String): Result<Pair<CloudStreamRepo, List<CloudStreamExtension>>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawInput = input.trim()
        require(rawInput.isNotBlank()) { "Enter a CloudStream repo URL or shortcode." }
        val shortcode = if (isShortcodeInput(rawInput)) rawInput else null
        var candidateUrl = resolveShortcodeOrUrl(rawInput)
        val firstResponse = executeGetFollowingRedirects(candidateUrl)
        candidateUrl = firstResponse.first
        var body = firstResponse.second

        if (!body.trimStart().startsWith("{") && !body.trimStart().startsWith("[")) {
          if (shortcode != null) {
            val rentryUrl = "https://rentry.co/${URLEncoder.encode(shortcode, Charsets.UTF_8.name())}/raw"
            val rentryRes = runCatching { executeGetFollowingRedirects(rentryUrl) }.getOrNull()
            if (rentryRes != null && (rentryRes.second.trimStart().startsWith("{") || rentryRes.second.trimStart().startsWith("["))) {
              candidateUrl = rentryRes.first
              body = rentryRes.second
            }
          }
        }

        val rootTrimmed = body.trimStart()
        require(rootTrimmed.startsWith("{") || rootTrimmed.startsWith("[")) {
          "Response from $candidateUrl is not valid JSON"
        }

        val repo = parseRepoJson(body, candidateUrl, shortcode)
        val directExtensions = parsePluginListJson(body, repo, candidateUrl)

        val visited = LinkedHashSet<String>().apply { add(candidateUrl) }
        val discoveredLists = LinkedHashSet<String>()
        var frontier = repo.pluginListUrls.filter { it.isNotBlank() && it !in visited }.distinct()
        val collectedExtensions = ArrayList<CloudStreamExtension>(directExtensions)
        var fetchedCount = 0
        var depth = 0

        while (frontier.isNotEmpty() && depth < MAX_PLUGIN_LIST_DEPTH && fetchedCount < MAX_PLUGIN_LIST_FETCHES) {
          val remainingBudget = MAX_PLUGIN_LIST_FETCHES - fetchedCount
          val batch = frontier.filter { visited.add(it) }.take(remainingBudget)
          if (batch.isEmpty()) break
          discoveredLists.addAll(batch)
          fetchedCount += batch.size

          val batchResults =
            coroutineScope {
              batch.map { listUrl ->
                async {
                  runCatching {
                    val (resolvedListUrl, listBody) = executeGetFollowingRedirects(listUrl)
                    visited.add(resolvedListUrl)
                    val parsedExts = parsePluginListJson(listBody, repo, resolvedListUrl)
                    val nestedUrls = extractNestedPluginListUrls(listBody, resolvedListUrl)
                    parsedExts to nestedUrls
                  }.onFailure { err ->
                    val errClass = err.javaClass.simpleName.ifBlank { "Error" }
                    AddonDiagnosticsStore.record(
                      sourceName = repo.name,
                      message = "[pluginLists] $errClass fetching $listUrl: ${err.message ?: "Request failed"}",
                      category = "CloudStream",
                    )
                  }.getOrDefault(emptyList<CloudStreamExtension>() to emptyList())
                }
              }.map { it.await() }
            }

          val nextFrontier = LinkedHashSet<String>()
          for ((exts, nested) in batchResults) {
            collectedExtensions.addAll(exts)
            nested.forEach { n ->
              if (n !in visited) nextFrontier.add(n)
            }
          }
          frontier = nextFrontier.toList()
          depth++
        }

        val finalRepo =
          repo.copy(
            pluginListUrls =
              if (discoveredLists.isNotEmpty()) discoveredLists.toList()
              else repo.pluginListUrls,
            lastSyncedMs = System.currentTimeMillis(),
          )
        val deduped = dedupeExtensions(collectedExtensions)
        finalRepo to deduped
      }.onFailure { err ->
        val errClass = err.javaClass.simpleName.ifBlank { "Error" }
        AddonDiagnosticsStore.record(
          sourceName = deriveRepoNameFromUrl(input.trim()),
          message = "[repoSync] $errClass: ${err.message ?: "Sync failed"}",
          category = "CloudStream",
        )
      }
    }

  /**
   * Queries an installed & enabled CloudStream extension: delegates `.cs3`/`.apk` binary bundles
   * to [CloudStreamPluginManager], or queries Stremio/JSON bridge endpoints otherwise.
   */
  suspend fun fetchProvidersForExtension(
    extension: CloudStreamExtension,
    type: String,
    streamId: String,
    stremioAddonClient: StremioAddonClient,
    title: String = "",
    year: String? = null,
    season: Int? = null,
    episode: Int? = null,
    pluginManager: CloudStreamPluginManager? = CloudStreamPluginManager.getInstanceOrNull(),
  ): List<VodSourceResult> =
    withContext(Dispatchers.IO) {
      val cleanUrl = extension.url.trim()
      if (CloudStreamPluginManager.isBinaryPluginUrl(cleanUrl) || extension.id.startsWith("direct_")) {
        if (pluginManager == null) {
          val msg = "Plugin runtime not initialized yet"
          AddonDiagnosticsStore.record(extension.name, msg, category = "CloudStream")
          return@withContext listOf(
            VodSourceResult(
              sourceName = extension.name,
              streams = emptyList(),
              error = msg,
              sourceLogoUrl = extension.iconUrl,
              isCloudStream = true,
              isLoading = false,
            )
          )
        }
        return@withContext pluginManager.queryProvidersForExtension(
          extension = extension,
          title = title,
          year = year,
          type = type,
          streamId = streamId,
          season = season,
          episode = episode,
        )
      }

      if (cleanUrl.contains("manifest.json", ignoreCase = true) || !cleanUrl.endsWith(".json", ignoreCase = true)) {
        val endpoint = stremioAddonClient.buildVodStreamEndpoint(cleanUrl, type, streamId)
        val fetchRes = runCatching { executeGetFollowingRedirects(endpoint).second }
        val fetchError = fetchRes.exceptionOrNull()
        val body = fetchRes.getOrNull()
        if (!body.isNullOrBlank()) {
          val parsed =
            runCatching {
              stremioAddonClient.parseVodStreamsPublic(
                rawJson = body,
                addonName = extension.name,
                sourceLogoUrl = extension.iconUrl,
                baseUrlForRelative = stremioAddonClient.extractBaseUrl(cleanUrl),
              )
            }.getOrDefault(emptyList())
          if (parsed.isEmpty()) {
            AddonDiagnosticsStore.record(extension.name, "No streams returned", category = "CloudStream")
          }
          return@withContext listOf(
            VodSourceResult(
              sourceName = extension.name,
              streams = parsed,
              error = if (parsed.isEmpty()) "No streams returned" else null,
              sourceLogoUrl = extension.iconUrl,
              isCloudStream = true,
              isLoading = false,
              statusLabel = if (parsed.isEmpty()) "Empty" else "Loaded (${parsed.size})",
            )
          )
        }
        if (fetchError != null) {
          val httpCode = (fetchError as? StremioAddonException)?.httpCode
          val errMsg = fetchError.localizedMessage?.take(120) ?: "Unavailable"
          val status =
            when {
              httpCode != null -> "HTTP $httpCode"
              errMsg.contains("timed out", true) || errMsg.contains("timeout", true) -> "Timeout"
              else -> "Failed"
            }
          AddonDiagnosticsStore.record(extension.name, errMsg, category = "CloudStream")
          return@withContext listOf(
            VodSourceResult(
              sourceName = extension.name,
              streams = emptyList(),
              error = errMsg,
              sourceLogoUrl = extension.iconUrl,
              isCloudStream = true,
              isLoading = false,
              httpCode = httpCode,
              statusLabel = status,
            )
          )
        }
      }
      AddonDiagnosticsStore.record(extension.name, "No streams returned", category = "CloudStream")
      listOf(
        VodSourceResult(
          sourceName = extension.name,
          streams = emptyList(),
          error = "No streams returned",
          sourceLogoUrl = extension.iconUrl,
          isCloudStream = true,
          isLoading = false,
          statusLabel = "Empty",
        )
      )
    }

  suspend fun fetchStreamsForExtension(
    extension: CloudStreamExtension,
    type: String,
    streamId: String,
    stremioAddonClient: StremioAddonClient,
    title: String = "",
    year: String? = null,
    season: Int? = null,
    episode: Int? = null,
    pluginManager: CloudStreamPluginManager? = CloudStreamPluginManager.getInstanceOrNull(),
  ): VodSourceResult {
    val providers =
      fetchProvidersForExtension(
        extension = extension,
        type = type,
        streamId = streamId,
        stremioAddonClient = stremioAddonClient,
        title = title,
        year = year,
        season = season,
        episode = episode,
        pluginManager = pluginManager,
      )
    val mergedStreams =
      providers.flatMap { it.streams }
        .distinctBy { "${it.stream.url}|${it.qualityBadge}|${it.title}" }
    return VodSourceResult(
      sourceName = extension.name,
      streams = mergedStreams,
      error = if (mergedStreams.isEmpty()) providers.firstOrNull { it.error != null }?.error else null,
      sourceLogoUrl = extension.iconUrl,
      isCloudStream = true,
      isLoading = false,
    )
  }

  private fun executeGetFollowingRedirects(url: String): Pair<String, String> {
    val req =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json, text/plain, */*")
        .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
        .build()
    httpClient.newCall(req).execute().use { resp ->
      val finalUrl = resp.request.url.toString()
      if (!resp.isSuccessful) {
        throw StremioAddonException("HTTP ${resp.code} from $finalUrl", httpCode = resp.code)
      }
      return finalUrl to resp.body.string()
    }
  }
}
