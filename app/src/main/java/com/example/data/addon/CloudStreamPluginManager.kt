package com.example.data.addon

import android.app.Activity
import android.content.Context
import android.util.Log
import java.lang.ref.WeakReference
import com.google.gson.JsonParser
import com.lagradost.api.setContext
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.nicehttp.Requests
import dalvik.system.DexClassLoader
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request

data class Cs3PluginManifest(
  val pluginClassName: String? = null,
  val name: String? = null,
  val version: Int? = null,
  val requiresResources: Boolean = false,
)

data class Cs3CatalogSection(
  val title: String,
  val items: List<VodCatalogItem>,
)

private data class LoadedCs3Plugin(
  val extensionId: String,
  val cs3File: File,
  val classLoader: DexClassLoader,
  val pluginInstance: BasePlugin?,
  val providers: List<MainAPI>,
)

/**
 * Native CloudStream (`.cs3`) plugin host modeled after CloudStream/Reikai.
 *
 * Downloads `.cs3` DEX bundles into `context.filesDir/cs3_plugins/`, loads them dynamically via
 * `DexClassLoader`, invokes `BasePlugin.load()` / `Plugin.load(context)`, registers discovered
 * `MainAPI` providers, and adapts `search()` -> `load()` -> `loadLinks()` into Vista TV's
 * unified stream model.
 */
class CloudStreamPluginManager private constructor(private val appContext: Context) {

  companion object {
    private const val TAG = "CloudStreamPluginMgr"
    private const val PLUGINS_DIR_NAME = "cs3_plugins"
    private const val OAT_DIR_NAME = "cs3_oat"
    private const val PROVIDER_QUERY_TIMEOUT_MS = 9_000L

    @Volatile private var instance: CloudStreamPluginManager? = null
    @Volatile private var attachedContext: Context? = null
    @Volatile private var activityRef: WeakReference<Activity>? = null

    fun attachActivity(activity: Activity) {
      activityRef = WeakReference(activity)
      attachContext(activity)
    }

    fun detachActivity(activity: Activity) {
      if (activityRef?.get() === activity) {
        activityRef = null
      }
    }

    fun getActiveActivity(): Activity? =
      activityRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    fun attachContext(context: Context) {
      if (context is Activity && !context.isFinishing && !context.isDestroyed) {
        activityRef = WeakReference(context)
      }
      val appCtx = context.applicationContext ?: context
      attachedContext = appCtx
      if (instance == null) {
        synchronized(this) {
          if (instance == null) {
            instance = CloudStreamPluginManager(appCtx)
          }
        }
      }
    }

    fun getInstanceOrNull(): CloudStreamPluginManager? =
      instance ?: attachedContext?.let { ctx ->
        synchronized(this) {
          instance ?: CloudStreamPluginManager(ctx).also { instance = it }
        }
      }

    fun isBinaryPluginUrl(url: String): Boolean {
      val clean = url.trim().substringBefore('?').substringBefore('#').lowercase()
      return clean.endsWith(".cs3") || clean.endsWith(".apk") || clean.endsWith(".zip")
    }

    fun sanitizeExtensionFileKey(extensionId: String): String =
      extensionId.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_").ifBlank { "plugin" }

    fun parsePluginManifestJson(rawJson: String): Cs3PluginManifest? =
      runCatching {
        parsePluginManifestJsonOrThrow(rawJson, "manifest.json")
      }.getOrNull()

    internal fun parsePluginManifestJsonOrThrow(
      rawJson: String,
      entryName: String = "manifest.json",
    ): Cs3PluginManifest {
      val trimmed = rawJson.trim()
      require(trimmed.isNotEmpty()) { "$entryName is empty" }
      val element = JsonParser.parseString(trimmed)
      require(element.isJsonObject) { "$entryName root is not a JSON object" }
      val obj = element.asJsonObject
      val className =
        obj.get("pluginClassName")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
      val name =
        obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
      val version =
        obj.get("version")?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
      val requiresResources =
        obj.get("requiresResources")?.takeIf { it.isJsonPrimitive }?.let {
          runCatching { it.asBoolean }.getOrDefault(false)
        } ?: false
      return Cs3PluginManifest(
        pluginClassName = className,
        name = name,
        version = version,
        requiresResources = requiresResources,
      )
    }

    internal fun readManifestFromArchive(cs3File: File): Pair<String, Cs3PluginManifest> =
      ZipFile(cs3File).use { zip ->
        val entries = zip.entries().asSequence().toList()
        val manifestEntry =
          zip.getEntry("manifest.json")
            ?: entries.firstOrNull { it.name.equals("manifest.json", ignoreCase = true) }
            ?: zip.getEntry("plugin.json")
            ?: entries.firstOrNull { it.name.equals("plugin.json", ignoreCase = true) }
            ?: throw IllegalStateException("manifest.json not found in ${cs3File.name}")
        val raw = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
        val manifest = parsePluginManifestJsonOrThrow(raw, manifestEntry.name)
        if (manifest.pluginClassName.isNullOrBlank()) {
          throw IllegalStateException("Missing pluginClassName in ${manifestEntry.name}")
        }
        manifestEntry.name to manifest
      }

    internal fun unwrapInvocationException(throwable: Throwable): Throwable {
      var cur = throwable
      var depth = 0
      while (cur is java.lang.reflect.InvocationTargetException && cur.targetException != null && depth < 6) {
        cur = cur.targetException
        depth++
      }
      return cur
    }

    internal fun formatStepFailure(
      stepName: String,
      throwable: Throwable,
      repoName: String? = null,
    ): String {
      val root = unwrapInvocationException(throwable)
      val errClass = root.javaClass.simpleName.ifBlank { root.javaClass.name }
      val topFrame =
        root.stackTrace.firstOrNull { frame ->
          frame.className.isNotBlank() && frame.methodName.isNotBlank()
        }?.let { "${it.className.substringAfterLast('.')}.${it.methodName}" }
      val errMsg =
        root.message
          ?.replace("\\r\\n", "\n")
          ?.replace("\\n", "\n")
          ?.replace("\\r", "\n")
          ?.replace("\u00B4n", "\n")
          ?.replace("`n", "\n")
          ?.replace(Regex("""(?<=^|[\s,;:.)])'n(?=\s|$)"""), "\n")
          ?.trim()
          ?.takeIf { it.isNotBlank() }
          ?: "No error message"
      val repoPrefix = repoName?.trim()?.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
      val atSuffix = topFrame?.let { " @ $it" }.orEmpty()
      return "$repoPrefix[$stepName] $errClass$atSuffix: $errMsg"
    }

    fun qualityLabelFromInt(quality: Int): String =
      when {
        quality >= Qualities.P2160.value -> "4K"
        quality >= Qualities.P1440.value -> "1440p"
        quality >= Qualities.P1080.value -> "1080p"
        quality >= Qualities.P720.value -> "720p"
        quality >= Qualities.P480.value -> "480p"
        quality >= Qualities.P360.value -> "360p"
        quality > 0 -> "${quality}p"
        else -> "Auto"
      }

    fun normalizeTitleForMatch(raw: String): String =
      raw
        .lowercase()
        .replace(Regex("""\(\d{4}\)"""), " ")
        .replace(Regex("""[^a-z0-9\s]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun encodeCatalogItemId(extensionId: String, rawUrl: String): String {
      val encExt = URLEncoder.encode(extensionId.trim(), "UTF-8")
      val encUrl = URLEncoder.encode(rawUrl.trim(), "UTF-8")
      return "cs3:$encExt::$encUrl"
    }

    fun decodeCatalogItemId(itemId: String): Pair<String, String>? {
      val trimmed = itemId.trim()
      if (!trimmed.startsWith("cs3:", ignoreCase = true)) return null
      val body = trimmed.substringAfter(':')
      val sep = body.indexOf("::")
      if (sep <= 0) return null
      val extEnc = body.substring(0, sep)
      val urlEnc = body.substring(sep + 2)
      return runCatching {
        URLDecoder.decode(extEnc, "UTF-8") to URLDecoder.decode(urlEnc, "UTF-8")
      }.getOrNull()?.takeIf { it.first.isNotBlank() && it.second.isNotBlank() }
    }

    fun extractYearFromText(raw: String?): String? {
      if (raw.isNullOrBlank()) return null
      return Regex("""\b(19\d{2}|20\d{2})\b""").findAll(raw).lastOrNull()?.groupValues?.getOrNull(1)
    }
  }

  private class Cs3PluginStepException(
    val step: String,
    message: String,
    cause: Throwable,
  ) : IllegalStateException(message, cause)

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("cloudstream_plugin_manager") {
          ok.connectionPool.evictAll()
        }
      }
  }

  private val pluginsDir: File by lazy { File(appContext.filesDir, PLUGINS_DIR_NAME) }
  private val oatDir: File by lazy { File(appContext.codeCacheDir, OAT_DIR_NAME) }
  private val loadMutex = Mutex()
  private val loadedPlugins = ConcurrentHashMap<String, LoadedCs3Plugin>()
  @Volatile private var runtimeInitialized = false

  private fun ensureStorageDirs() {
    runCatching {
      if (!pluginsDir.exists()) pluginsDir.mkdirs()
      if (!oatDir.exists()) oatDir.mkdirs()
    }
  }

  fun ensureRuntimeInitialized() {
    if (runtimeInitialized) return
    synchronized(this) {
      if (runtimeInitialized) return
      runCatching {
        ensureStorageDirs()
        setContext(java.lang.ref.WeakReference<Any>(appContext))
        val requests =
          Requests(
            baseClient = httpClient,
            defaultHeaders = mapOf("User-Agent" to StremioAddonClient.BROWSER_USER_AGENT),
          )
        app = requests
        APIHolder.initAll()
        runtimeInitialized = true
      }.onFailure { err ->
        val msg = formatStepFailure("runtime init", err)
        Log.e(TAG, msg, err)
        AddonDiagnosticsStore.record("CloudStream Runtime", msg, category = "CloudStream")
      }
    }
  }

  fun pluginFileFor(extension: CloudStreamExtension): File =
    File(pluginsDir, "${sanitizeExtensionFileKey(extension.id)}.cs3")

  fun isPluginDownloaded(extension: CloudStreamExtension): Boolean {
    val file = pluginFileFor(extension)
    return file.exists() && file.length() > 0L
  }

  suspend fun syncInstalledPlugins(extensions: List<CloudStreamExtension>) {
    withContext(Dispatchers.IO) {
      val activeBinaryIds =
        extensions
          .filter { it.installed && it.enabled && isBinaryPluginUrl(it.url) }
          .map { it.id }
          .toSet()
      if (activeBinaryIds.isEmpty() && loadedPlugins.isEmpty()) {
        return@withContext
      }
      ensureRuntimeInitialized()

      loadedPlugins.keys.filter { it !in activeBinaryIds }.forEach { staleId ->
        unloadPluginByIdLocked(staleId)
      }

      extensions
        .filter { it.installed && it.enabled && isBinaryPluginUrl(it.url) }
        .forEach { ext ->
          if (!loadedPlugins.containsKey(ext.id)) {
            if (getActiveActivity() == null) {
              return@forEach
            }
            runCatching {
              ensurePluginLoaded(ext)
            }.onFailure { err ->
              if (err !is Cs3PluginStepException) {
                AddonDiagnosticsStore.record(
                  sourceName = ext.name,
                  message = formatStepFailure("Startup load", err, ext.repoName),
                  category = "CloudStream",
                )
              }
            }
          }
        }
    }
  }

  suspend fun installPlugin(extension: CloudStreamExtension): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        ensureRuntimeInitialized()
        if (!isBinaryPluginUrl(extension.url)) {
          return@runCatching 0
        }
        val targetFile = downloadPluginBinary(extension)
        val key = sanitizeExtensionFileKey(extension.id)
        runCatching { File(oatDir, key).deleteRecursively() }
        loadMutex.withLock {
          unloadPluginByIdLocked(extension.id)
          val loaded = loadPluginFromFileLocked(extension, targetFile)
          loadedPlugins[extension.id] = loaded
          loaded.providers.size
        }
      }.onFailure { err ->
        if (err !is Cs3PluginStepException) {
          AddonDiagnosticsStore.record(
            sourceName = extension.name,
            message = formatStepFailure("Install", err, extension.repoName),
            category = "CloudStream",
          )
        }
      }
    }

  suspend fun uninstallPlugin(extension: CloudStreamExtension) {
    withContext(Dispatchers.IO) {
      loadMutex.withLock {
        unloadPluginByIdLocked(extension.id)
      }
      val key = sanitizeExtensionFileKey(extension.id)
      runCatching { File(pluginsDir, "$key.cs3").delete() }
      runCatching { File(pluginsDir, "$key.manifest.json").delete() }
      runCatching { File(pluginsDir, "$key.plugin.json").delete() }
      runCatching { File(oatDir, key).deleteRecursively() }
    }
  }

  fun getLoadedProviderNamesFor(extensionId: String): List<String> =
    loadedPlugins[extensionId]
      ?.providers
      ?.mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
      ?.distinct()
      .orEmpty()

  fun resolveUnlistedLoadedExtensions(configured: List<CloudStreamExtension>): List<CloudStreamExtension> {
    val configuredIds = configured.map { it.id }.toSet()
    val extras = mutableListOf<CloudStreamExtension>()
    loadedPlugins.values.forEach { loaded ->
      if (loaded.extensionId !in configuredIds && loaded.providers.isNotEmpty()) {
        val primary = loaded.providers.first()
        extras.add(
          CloudStreamExtension(
            id = loaded.extensionId,
            name = primary.name.ifBlank { loaded.extensionId },
            internalName = loaded.extensionId,
            url = loaded.cs3File.absolutePath,
            repoUrl = "",
            repoName = "Loaded Plugin",
            language = primary.lang.ifBlank { "en" },
            installed = true,
            enabled = true,
          )
        )
      }
    }
    val registeredNames =
      (configured.flatMap { ext ->
        getLoadedProviderNamesFor(ext.id) + ext.name
      } + extras.map { it.name }).map { it.lowercase() }.toSet()
    APIHolder.allProviders.toList().forEach { api ->
      val pName = api.name.trim()
      if (pName.isNotBlank() && pName.lowercase() !in registeredNames) {
        extras.add(
          CloudStreamExtension(
            id = "direct_${sanitizeExtensionFileKey(pName)}",
            name = pName,
            internalName = pName,
            url = api.sourcePlugin ?: "cs3://direct/$pName",
            repoUrl = "",
            repoName = "CloudStream",
            language = api.lang.ifBlank { "en" },
            installed = true,
            enabled = true,
          )
        )
      }
    }
    return extras
  }

  suspend fun fetchCatalogForExtension(
    extension: CloudStreamExtension,
    page: Int = 1,
  ): Result<List<Cs3CatalogSection>> =
    withContext(Dispatchers.IO) {
      runCatching {
        ensureRuntimeInitialized()
        val loaded = ensurePluginLoaded(extension)
        val providers = loaded.providers
        if (providers.isEmpty()) {
          throw IllegalStateException("No MainAPI providers loaded for ${extension.name}")
        }
        val sections = mutableListOf<Cs3CatalogSection>()
        for (api in providers) {
          val mainPages =
            api.mainPage.takeIf { it.isNotEmpty() }
              ?: listOf(
                com.lagradost.cloudstream3.MainPageData(
                  name = api.name.ifBlank { extension.name },
                  data = api.mainUrl,
                )
              )
          mainPages.take(6).forEach { mp ->
            val req = MainPageRequest(name = mp.name, data = mp.data, horizontalImages = mp.horizontalImages)
            val resp =
              runCatching { api.getMainPage(page, req) }
                .onFailure { err ->
                  AddonDiagnosticsStore.record(
                    sourceName = api.name.ifBlank { extension.name },
                    message = formatStepFailure("getMainPage(${mp.name})", err, extension.repoName),
                    category = "CloudStream",
                  )
                }
                .getOrNull()
            resp?.items.orEmpty().forEach { homeList: HomePageList ->
              val items =
                homeList.list.mapNotNull { sr ->
                  convertSearchResponseToCatalogItem(sr, extension.id)
                }
              if (items.isNotEmpty()) {
                val sectionTitle =
                  if (providers.size > 1) "${api.name.ifBlank { extension.name }} · ${homeList.name}"
                  else homeList.name
                sections.add(Cs3CatalogSection(title = sectionTitle.ifBlank { extension.name }, items = items))
              }
            }
          }
        }
        sections
      }
    }

  suspend fun loadNativeMetaDetail(
    item: VodCatalogItem,
    extensions: List<CloudStreamExtension>,
  ): StremioMetaDetail? =
    withContext(Dispatchers.IO) {
      ensureRuntimeInitialized()
      val (extId, rawUrl) = decodeCatalogItemId(item.id) ?: return@withContext null
      val matchingExt = extensions.firstOrNull { it.id == extId }
      val providers: List<MainAPI> =
        loadedPlugins[extId]?.providers
          ?: matchingExt?.let { runCatching { ensurePluginLoaded(it).providers }.getOrNull() }
          ?: APIHolder.allProviders.toList()

      for (api in providers) {
        val loadedResp =
          runCatching { api.load(rawUrl) }
            .onFailure { err ->
              AddonDiagnosticsStore.record(
                sourceName = api.name.ifBlank { matchingExt?.name ?: extId },
                message = formatStepFailure("load", err, matchingExt?.repoName),
                category = "CloudStream",
              )
            }
            .getOrNull() ?: continue
        return@withContext convertLoadResponseToStremioMeta(
          loadResp = loadedResp,
          extensionId = extId,
          fallbackItem = item,
        )
      }
      null
    }

  private fun convertSearchResponseToCatalogItem(
    sr: SearchResponse,
    extensionId: String,
  ): VodCatalogItem? {
    val name = sr.name.trim()
    val url = sr.url.trim()
    if (name.isBlank() || url.isBlank()) return null
    val mappedType =
      when (sr.type) {
        TvType.TvSeries, TvType.Anime, TvType.OVA, TvType.AsianDrama, TvType.Cartoon -> "series"
        else -> "movie"
      }
    return VodCatalogItem(
      id = encodeCatalogItemId(extensionId, url),
      type = mappedType,
      name = name,
      poster = sr.posterUrl?.takeIf { it.isNotBlank() },
      background = sr.posterUrl?.takeIf { it.isNotBlank() },
      year = extractYearFromText(name),
    )
  }

  private fun convertLoadResponseToStremioMeta(
    loadResp: LoadResponse,
    extensionId: String,
    fallbackItem: VodCatalogItem,
  ): StremioMetaDetail {
    val mappedType =
      when (loadResp) {
        is TvSeriesLoadResponse, is AnimeLoadResponse -> "series"
        else -> "movie"
      }
    val rawEpisodes: List<Episode> =
      when (loadResp) {
        is TvSeriesLoadResponse -> loadResp.episodes
        is AnimeLoadResponse -> loadResp.episodes.values.flatten()
        else -> emptyList()
      }
    val stremioVideos =
      rawEpisodes.mapIndexed { idx, ep ->
        val epSeason = ep.season ?: 1
        val epNum = ep.episode ?: (idx + 1)
        StremioVideo(
          id = encodeCatalogItemId(extensionId, ep.data),
          title = ep.name?.takeIf { it.isNotBlank() } ?: "Episode $epNum",
          season = epSeason,
          episode = epNum,
          thumbnail = ep.posterUrl,
          overview = ep.description,
        )
      }
    return StremioMetaDetail(
      id = encodeCatalogItemId(extensionId, loadResp.url),
      type = mappedType,
      name = loadResp.name.ifBlank { fallbackItem.name },
      poster = loadResp.posterUrl ?: fallbackItem.poster,
      background = loadResp.backgroundPosterUrl ?: loadResp.posterUrl ?: fallbackItem.background,
      genres = loadResp.tags.orEmpty(),
      description = loadResp.plot ?: fallbackItem.description,
      releaseInfo = loadResp.year?.toString() ?: fallbackItem.year,
      videos = stremioVideos,
    )
  }

  suspend fun queryProvidersForExtension(
    extension: CloudStreamExtension,
    title: String,
    year: String?,
    type: String,
    streamId: String,
    season: Int?,
    episode: Int?,
  ): List<VodSourceResult> =
    withContext(Dispatchers.IO) {
      ensureRuntimeInitialized()
      val providers: List<MainAPI> =
        if (extension.id.startsWith("direct_")) {
          val directName = extension.name
          APIHolder.allProviders.filter { it.name.equals(directName, ignoreCase = true) }
        } else {
          val loaded =
            runCatching { ensurePluginLoaded(extension) }.getOrElse { err ->
              val msg =
                if (err is Cs3PluginStepException) err.message ?: formatStepFailure(err.step, err, extension.repoName)
                else formatStepFailure("Plugin load", err, extension.repoName).also {
                  AddonDiagnosticsStore.record(extension.name, it, category = "CloudStream")
                }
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
          loaded.providers
        }

      if (providers.isEmpty()) {
        val msg = "[registerMainAPI] Plugin load completed for ${extension.name} with 0 registered MainAPI providers"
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

      val directNativeTarget = decodeCatalogItemId(streamId)
      val cleanTitle = title.trim()
      if (cleanTitle.isBlank() && directNativeTarget == null) {
        return@withContext providers.map { api ->
          val pName = api.name.trim().ifBlank { extension.name }
          VodSourceResult(
            sourceName = pName,
            streams = emptyList(),
            error = "Missing title metadata for CloudStream search",
            sourceLogoUrl = extension.iconUrl,
            isCloudStream = true,
            isLoading = false,
          )
        }
      }

      coroutineScope {
        providers.map { api ->
          async {
            val providerLabel =
              if (providers.size == 1) extension.name.ifBlank { api.name }
              else api.name.trim().ifBlank { extension.name }
            var lastError: String? = null
            val streams =
              runCatching {
                withContext(Dispatchers.IO) {
                  withTimeout(PROVIDER_QUERY_TIMEOUT_MS) {
                    if (directNativeTarget != null && directNativeTarget.first == extension.id) {
                      val targetData = directNativeTarget.second
                      val nativeDirect =
                        queryDirectLoadOrLinks(
                          api = api,
                          providerLabel = providerLabel,
                          extension = extension,
                          rawTarget = targetData,
                          type = type,
                          season = season,
                          episode = episode,
                        )
                      if (nativeDirect.isNotEmpty()) return@withTimeout nativeDirect
                    }
                    if (cleanTitle.isNotBlank()) {
                      querySingleProvider(
                        api = api,
                        extension = extension,
                        providerLabel = providerLabel,
                        title = cleanTitle,
                        year = year,
                        type = type,
                        season = season,
                        episode = episode,
                      )
                    } else {
                      emptyList()
                    }
                  }
                }
              }.onFailure { err ->
                val reason =
                  when (err) {
                    is TimeoutCancellationException ->
                      "[$providerLabel] timeout after ${PROVIDER_QUERY_TIMEOUT_MS / 1000}s"
                    is Cs3PluginStepException ->
                      err.message ?: formatStepFailure(err.step, err, extension.repoName)
                    else ->
                      formatStepFailure("query", err, extension.repoName)
                  }.take(220)
                lastError = reason
                AddonDiagnosticsStore.record(
                  sourceName = providerLabel,
                  message = reason,
                  category = "CloudStream",
                )
              }.getOrDefault(emptyList())

            val distinctItems =
              streams.distinctBy { "${it.stream.url}|${it.qualityBadge}|${it.title}" }
            if (distinctItems.isEmpty()) {
              val reason = lastError ?: "No streams returned"
              if (lastError == null) {
                AddonDiagnosticsStore.record(providerLabel, reason, category = "CloudStream")
              }
              VodSourceResult(
                sourceName = providerLabel,
                streams = emptyList(),
                error = reason,
                sourceLogoUrl = extension.iconUrl,
                isCloudStream = true,
                isLoading = false,
              )
            } else {
              VodSourceResult(
                sourceName = providerLabel,
                streams = distinctItems,
                sourceLogoUrl = extension.iconUrl,
                isCloudStream = true,
                isLoading = false,
              )
            }
          }
        }.map { it.await() }
      }
    }

  suspend fun queryStreamsForExtension(
    extension: CloudStreamExtension,
    title: String,
    year: String?,
    type: String,
    streamId: String,
    season: Int?,
    episode: Int?,
  ): VodSourceResult {
    val results =
      queryProvidersForExtension(
        extension = extension,
        title = title,
        year = year,
        type = type,
        streamId = streamId,
        season = season,
        episode = episode,
      )
    val mergedStreams =
      results.flatMap { it.streams }
        .distinctBy { "${it.stream.url}|${it.qualityBadge}|${it.title}" }
    return VodSourceResult(
      sourceName = extension.name,
      streams = mergedStreams,
      error = if (mergedStreams.isEmpty()) results.firstOrNull { it.error != null }?.error else null,
      sourceLogoUrl = extension.iconUrl,
      isCloudStream = true,
      isLoading = false,
    )
  }

  private suspend fun ensurePluginLoaded(extension: CloudStreamExtension): LoadedCs3Plugin {
    loadedPlugins[extension.id]?.let { existing ->
      if (existing.providers.isNotEmpty() && existing.cs3File.exists()) {
        return existing
      }
    }
    val file =
      if (isPluginDownloaded(extension)) pluginFileFor(extension)
      else downloadPluginBinary(extension)

    return loadMutex.withLock {
      loadedPlugins[extension.id]?.takeIf { it.providers.isNotEmpty() && it.cs3File.exists() }
        ?: loadPluginFromFileLocked(extension, file).also { loadedPlugins[extension.id] = it }
    }
  }

  private fun recordAndBuildStepFailure(
    sourceName: String,
    step: String,
    throwable: Throwable,
    repoName: String? = null,
  ): Cs3PluginStepException {
    val root = unwrapInvocationException(throwable)
    val formatted = formatStepFailure(step, root, repoName)
    Log.e(TAG, "[$sourceName] $formatted", root)
    AddonDiagnosticsStore.record(sourceName = sourceName, message = formatted, category = "CloudStream")
    return Cs3PluginStepException(step = step, message = formatted, cause = root)
  }

  private fun downloadPluginBinary(extension: CloudStreamExtension): File {
    ensureStorageDirs()
    val cleanUrl = extension.url.trim()
    val key = sanitizeExtensionFileKey(extension.id)
    val finalFile = File(pluginsDir, "$key.cs3")
    val tempFile = File(pluginsDir, "$key.cs3.tmp")

    try {
      val req =
        Request.Builder()
          .url(cleanUrl)
          .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
          .build()

      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          throw IllegalStateException("HTTP ${resp.code} downloading ${extension.name}")
        }
        tempFile.outputStream().use { out ->
          resp.body.byteStream().copyTo(out)
        }
      }
    } catch (t: Throwable) {
      tempFile.delete()
      throw recordAndBuildStepFailure(extension.name, "download", t, extension.repoName)
    }

    if (!tempFile.exists() || tempFile.length() == 0L) {
      tempFile.delete()
      throw recordAndBuildStepFailure(extension.name, "download", IllegalStateException("Downloaded .cs3 bundle is empty"), extension.repoName)
    }

    // Validate ZIP archive & manifest.json (with plugin.json fallback) before promoting into pluginsDir
    val (entryName, parsedManifest) =
      try {
        ZipFile(tempFile).use { zip ->
          val entries = zip.entries().asSequence().toList()
          val hasDex = entries.any { it.name.endsWith(".dex", ignoreCase = true) }
          if (!hasDex) {
            throw IllegalStateException("Archive contains no .dex payload")
          }
          try {
            val manifestEntry =
              zip.getEntry("manifest.json")
                ?: entries.firstOrNull { it.name.equals("manifest.json", ignoreCase = true) }
                ?: zip.getEntry("plugin.json")
                ?: entries.firstOrNull { it.name.equals("plugin.json", ignoreCase = true) }
                ?: throw IllegalStateException("manifest.json not found in .cs3 archive")
            val rawManifest = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
            val parsed = parsePluginManifestJsonOrThrow(rawManifest, manifestEntry.name)
            if (parsed.pluginClassName.isNullOrBlank()) {
              throw IllegalStateException("Missing pluginClassName in ${manifestEntry.name}")
            }
            manifestEntry.name to rawManifest
          } catch (t: Throwable) {
            throw recordAndBuildStepFailure(extension.name, "manifest.json parse", t, extension.repoName)
          }
        }
      } catch (stepErr: Cs3PluginStepException) {
        tempFile.delete()
        throw stepErr
      } catch (t: Throwable) {
        tempFile.delete()
        throw recordAndBuildStepFailure(extension.name, "ZIP open", t, extension.repoName)
      }

    try {
      File(pluginsDir, "$key.manifest.json").writeText(parsedManifest)
      if (entryName.equals("plugin.json", ignoreCase = true)) {
        File(pluginsDir, "$key.plugin.json").writeText(parsedManifest)
      }
      if (finalFile.exists()) {
        finalFile.setWritable(true, false)
        finalFile.delete()
      }
      check(tempFile.renameTo(finalFile)) { "Failed to move ${tempFile.name} to ${finalFile.name}" }
    } catch (t: Throwable) {
      tempFile.delete()
      throw recordAndBuildStepFailure(extension.name, "store binary", t, extension.repoName)
    }

    // Android 14–17 strictly enforce read-only DEX/APK containers for DexClassLoader (safe on Android 10)
    try {
      finalFile.setWritable(false, false)
      val ro = finalFile.setReadOnly()
      if (!ro && finalFile.canWrite()) {
        throw SecurityException("File remained writable after setReadOnly()")
      }
    } catch (t: Throwable) {
      throw recordAndBuildStepFailure(extension.name, "setReadOnly()", t, extension.repoName)
    }
    return finalFile
  }

  private suspend fun loadPluginFromFileLocked(
    extension: CloudStreamExtension,
    cs3File: File,
  ): LoadedCs3Plugin {
    // Step 1: Enforce read-only permissions on internal storage BEFORE DexClassLoader (Android 10–17)
    try {
      check(cs3File.exists() && cs3File.isFile && cs3File.length() > 0L) {
        "Missing or empty .cs3 file: ${cs3File.name}"
      }
      cs3File.setWritable(false, false)
      val ro = cs3File.setReadOnly()
      if (!ro && cs3File.canWrite()) {
        throw SecurityException("Unable to clear write permission before DexClassLoader")
      }
    } catch (t: Throwable) {
      throw recordAndBuildStepFailure(extension.name, "setReadOnly()", t, extension.repoName)
    }

    // Step 2 & 3: Open .cs3 as ZipFile and parse manifest.json (plugin.json fallback)
    val manifest: Cs3PluginManifest =
      try {
        ZipFile(cs3File).use { zip ->
          val entries = zip.entries().asSequence().toList()
          val hasDex = entries.any { it.name.endsWith(".dex", ignoreCase = true) }
          if (!hasDex) {
            throw IllegalStateException("Archive contains no .dex payload")
          }
          try {
            val manifestEntry =
              zip.getEntry("manifest.json")
                ?: entries.firstOrNull { it.name.equals("manifest.json", ignoreCase = true) }
                ?: zip.getEntry("plugin.json")
                ?: entries.firstOrNull { it.name.equals("plugin.json", ignoreCase = true) }
                ?: throw IllegalStateException("manifest.json not found inside .cs3 archive")
            val rawJson = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
            val parsed = parsePluginManifestJsonOrThrow(rawJson, manifestEntry.name)
            if (parsed.pluginClassName.isNullOrBlank()) {
              throw IllegalStateException("${manifestEntry.name} has blank or missing pluginClassName")
            }
            parsed
          } catch (t: Throwable) {
            throw recordAndBuildStepFailure(extension.name, "manifest.json parse", t, extension.repoName)
          }
        }
      } catch (stepErr: Cs3PluginStepException) {
        throw stepErr
      } catch (t: Throwable) {
        throw recordAndBuildStepFailure(extension.name, "ZIP open", t, extension.repoName)
      }

    val pluginClassName = manifest.pluginClassName!!
    if (manifest.requiresResources) {
      AddonDiagnosticsStore.record(
        sourceName = extension.name,
        message = formatStepFailure(
          "manifest",
          IllegalStateException("Plugin declares requiresResources=true; Android resource merging is unavailable for standalone .cs3"),
          extension.repoName,
        ),
        category = "CloudStream",
      )
    }

    // Step 4: Construct DexClassLoader sharing appContext.classLoader (shared APIHolder / MainAPI)
    val key = sanitizeExtensionFileKey(extension.id)
    val subOatDir = File(oatDir, key).apply { mkdirs() }
    val classLoader =
      try {
        DexClassLoader(cs3File.absolutePath, subOatDir.absolutePath, null, appContext.classLoader)
      } catch (t: Throwable) {
        throw recordAndBuildStepFailure(extension.name, "DexClassLoader", t, extension.repoName)
      }

    // Step 5: Load pluginClassName
    val pluginClass: Class<*> =
      try {
        classLoader.loadClass(pluginClassName)
      } catch (t: Throwable) {
        throw recordAndBuildStepFailure(extension.name, "class load", t, extension.repoName)
      }

    // Step 6: Instantiate plugin via no-arg constructor
    val pluginInstance: BasePlugin =
      try {
        if (!BasePlugin::class.java.isAssignableFrom(pluginClass)) {
          throw ClassCastException(
            "${pluginClass.name} does not extend Plugin/BasePlugin (super=${pluginClass.superclass?.name})"
          )
        }
        val ctor = pluginClass.getDeclaredConstructor().apply { isAccessible = true }
        ctor.newInstance() as BasePlugin
      } catch (t: Throwable) {
        throw recordAndBuildStepFailure(extension.name, "instantiate", t, extension.repoName)
      }

    // Step 7: Invoke Plugin.load(context) / BasePlugin.load()
    val beforeProviders = APIHolder.allProviders.toSet()
    val beforeApis = APIHolder.apis.toSet()
    val pluginTagPath = cs3File.absolutePath
    pluginInstance.filename = pluginTagPath

    val activityContext: Activity =
      getActiveActivity()
        ?: throw recordAndBuildStepFailure(
          extension.name,
          "load(context)",
          IllegalStateException("No active AppCompatActivity available to invoke plugin.load(context)"),
          extension.repoName,
        )

    try {
      withContext(Dispatchers.Main) {
        if (pluginInstance is Plugin) {
          pluginInstance.load(activityContext)
          val afterContextLoad =
            (APIHolder.allProviders.toList() + APIHolder.apis.toList()).distinct().filter { api ->
              api.sourcePlugin == pluginTagPath || (api !in beforeProviders && api !in beforeApis)
            }
          val overridesNoArgLoad =
            runCatching { pluginClass.getDeclaredMethod("load") }.isSuccess
          if (afterContextLoad.isEmpty() && overridesNoArgLoad) {
            pluginInstance.load()
          }
        } else {
          val contextLoadMethod =
            runCatching { pluginClass.getMethod("load", Context::class.java) }.getOrNull()
          if (contextLoadMethod != null) {
            contextLoadMethod.invoke(pluginInstance, activityContext)
          } else {
            pluginInstance.load()
          }
        }
      }
    } catch (t: Throwable) {
      throw recordAndBuildStepFailure(extension.name, "load(context)", t, extension.repoName)
    }

    val registered =
      (APIHolder.allProviders.toList() + APIHolder.apis.toList())
        .distinct()
        .filter { api ->
          api.sourcePlugin == pluginTagPath || (api !in beforeProviders && api !in beforeApis)
        }
        .onEach { api ->
          if (api.sourcePlugin.isNullOrBlank()) {
            api.sourcePlugin = pluginTagPath
          }
        }
        .distinct()

    if (registered.isEmpty()) {
      throw recordAndBuildStepFailure(
        extension.name,
        "load(context)",
        IllegalStateException("$pluginClassName.load(context) completed without registering any MainAPI provider"),
        extension.repoName,
      )
    }

    Log.i(TAG, "Loaded ${extension.name} ($pluginClassName): registered ${registered.size} MainAPI provider(s)")
    return LoadedCs3Plugin(
      extensionId = extension.id,
      cs3File = cs3File,
      classLoader = classLoader,
      pluginInstance = pluginInstance,
      providers = registered,
    )
  }

  private fun unloadPluginByIdLocked(extensionId: String) {
    val existing = loadedPlugins.remove(extensionId) ?: return
    runCatching { existing.pluginInstance?.beforeUnload() }
    existing.providers.forEach { api ->
      runCatching { APIHolder.removePluginMapping(api) }
      runCatching { APIHolder.allProviders.remove(api) }
    }
  }

  private suspend fun queryDirectLoadOrLinks(
    api: MainAPI,
    providerLabel: String,
    extension: CloudStreamExtension,
    rawTarget: String,
    type: String,
    season: Int?,
    episode: Int?,
  ): List<VodStreamItem> {
    val links = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
    val subs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())
    var firstError: Throwable? = null
    var firstErrorStep = "loadLinks"
    runCatching {
      api.loadLinks(
        data = rawTarget,
        isCasting = false,
        subtitleCallback = { sub -> subs.add(sub) },
        callback = { link -> links.add(link) },
      )
    }.onFailure {
      firstError = it
      firstErrorStep = "loadLinks"
    }

    if (links.isEmpty()) {
      val loadedResp =
        runCatching { api.load(rawTarget) }
          .onFailure {
            if (firstError == null) {
              firstError = it
              firstErrorStep = "load"
            }
          }
          .getOrNull()
      val targetData = loadedResp?.let { extractLoadTargetData(it, type, season, episode) }
      if (!targetData.isNullOrBlank() && targetData != rawTarget) {
        runCatching {
          api.loadLinks(
            data = targetData,
            isCasting = false,
            subtitleCallback = { sub -> subs.add(sub) },
            callback = { link -> links.add(link) },
          )
        }.onFailure {
          if (firstError == null) {
            firstError = it
            firstErrorStep = "loadLinks"
          }
        }
      }
    }
    val subsSnapshot = synchronized(subs) { subs.toList() }
    val linkSnapshot = synchronized(links) { links.toList() }
    AddonDiagnosticsStore.record(
      sourceName = providerLabel,
      message = "[$providerLabel] loadLinks(direct) -> ${linkSnapshot.size} links",
      category = "CloudStream",
    )
    if (linkSnapshot.isEmpty() && firstError != null) {
      throw Cs3PluginStepException(
        step = firstErrorStep,
        message = formatStepFailure(firstErrorStep, firstError!!, extension.repoName),
        cause = firstError!!,
      )
    }
    return linkSnapshot.mapNotNull { link ->
      convertExtractorLinkToVodStream(
        link = link,
        subtitles = subsSnapshot,
        providerLabel = providerLabel,
        sourceLogoUrl = extension.iconUrl,
        defaultLanguage = extension.language,
      )
    }
  }

  private suspend fun querySingleProvider(
    api: MainAPI,
    extension: CloudStreamExtension,
    providerLabel: String,
    title: String,
    year: String?,
    type: String,
    season: Int?,
    episode: Int?,
  ): List<VodStreamItem> {
    val queries =
      buildList {
        add(title.trim())
        val basePart = title.substringBefore(':').substringBefore(" - ").trim()
        if (basePart.length >= 3 && !basePart.equals(title.trim(), ignoreCase = true)) {
          add(basePart)
        }
        val stripped = normalizeTitleForMatch(title)
        if (stripped.isNotBlank() && !stripped.equals(title.trim(), ignoreCase = true)) {
          add(stripped)
        }
      }.distinct()

    var searchHits: List<SearchResponse> = emptyList()
    var firstFailure: Throwable? = null
    var firstFailureStep = "search"
    for (q in queries) {
      var querySearchErr: Throwable? = null
      val hits =
        runCatching { api.search(q) }
          .onFailure {
            querySearchErr = it
            if (firstFailure == null) {
              firstFailure = it
              firstFailureStep = "search"
            }
          }
          .getOrNull()
          ?.takeIf { it.isNotEmpty() }
          ?: runCatching { api.search(q, 1) }
            .onFailure {
              if (querySearchErr == null) querySearchErr = it
              if (firstFailure == null) {
                firstFailure = it
                firstFailureStep = "search"
              }
            }
            .getOrNull()
            ?.items
            ?.takeIf { it.isNotEmpty() }
          ?: if (api.hasQuickSearch) {
            runCatching { api.quickSearch(q) }
              .onFailure {
                if (querySearchErr == null) querySearchErr = it
                if (firstFailure == null) {
                  firstFailure = it
                  firstFailureStep = "search"
                }
              }
              .getOrNull()
              ?.takeIf { it.isNotEmpty() }
          } else {
            null
          }
      val hitCount = hits?.size ?: 0
      val searchTrace =
        if (hitCount > 0) {
          "[$providerLabel] search('$q') -> $hitCount results"
        } else if (querySearchErr != null) {
          val rootErr = unwrapInvocationException(querySearchErr!!)
          "[$providerLabel] search('$q') -> ERR ${rootErr.javaClass.simpleName}: ${rootErr.message ?: "No error message"}"
        } else {
          "[$providerLabel] search('$q') -> 0 results"
        }
      AddonDiagnosticsStore.record(sourceName = providerLabel, message = searchTrace, category = "CloudStream")
      if (!hits.isNullOrEmpty()) {
        searchHits = hits
        break
      }
    }
    if (searchHits.isEmpty()) {
      if (firstFailure != null) {
        throw Cs3PluginStepException(
          step = firstFailureStep,
          message = formatStepFailure(firstFailureStep, firstFailure!!, extension.repoName),
          cause = firstFailure!!,
        )
      }
      return emptyList()
    }

    val ranked = rankSearchResults(searchHits, title, year, type)
    val items = mutableListOf<VodStreamItem>()

    for (candidate in ranked.take(3)) {
      var candidateLoadErr: Throwable? = null
      val loadResp: LoadResponse? =
        runCatching { api.load(candidate.url) }
          .onFailure {
            candidateLoadErr = it
            if (firstFailure == null) {
              firstFailure = it
              firstFailureStep = "load"
            }
          }
          .getOrNull()
      if (loadResp == null) {
        val errDetail =
          candidateLoadErr?.let { err ->
            val rootErr = unwrapInvocationException(err)
            "ERR ${rootErr.javaClass.simpleName}: ${rootErr.message ?: "No error message"}"
          } ?: "ERR null response"
        AddonDiagnosticsStore.record(
          sourceName = providerLabel,
          message = "[$providerLabel] load(${candidate.url}) -> $errDetail",
          category = "CloudStream",
        )
        continue
      }
      val targetData = extractLoadTargetData(loadResp, type, season, episode)
      if (targetData == null) {
        AddonDiagnosticsStore.record(
          sourceName = providerLabel,
          message = "[$providerLabel] load(${candidate.url}) -> OK (${loadResp.javaClass.simpleName}, no matching data for $type S${season ?: "-"}E${episode ?: "-"})",
          category = "CloudStream",
        )
        continue
      }
      AddonDiagnosticsStore.record(
        sourceName = providerLabel,
        message = "[$providerLabel] load(${candidate.url}) -> OK (${loadResp.javaClass.simpleName})",
        category = "CloudStream",
      )

      val collectedLinks = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
      val collectedSubs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())
      var loadLinksErr: Throwable? = null
      runCatching {
        api.loadLinks(
          data = targetData,
          isCasting = false,
          subtitleCallback = { sub -> collectedSubs.add(sub) },
          callback = { link -> collectedLinks.add(link) },
        )
      }.onFailure {
        loadLinksErr = it
        if (firstFailure == null) {
          firstFailure = it
          firstFailureStep = "loadLinks"
        }
      }

      val linkSnapshot = synchronized(collectedLinks) { collectedLinks.toList() }
      val subSnapshot = synchronized(collectedSubs) { collectedSubs.toList() }
      val linksTrace =
        if (linkSnapshot.isNotEmpty() || loadLinksErr == null) {
          "[$providerLabel] loadLinks() -> ${linkSnapshot.size} links"
        } else {
          val rootErr = unwrapInvocationException(loadLinksErr!!)
          "[$providerLabel] loadLinks() -> 0 links (ERR ${rootErr.javaClass.simpleName}: ${rootErr.message ?: "No error message"})"
        }
      AddonDiagnosticsStore.record(sourceName = providerLabel, message = linksTrace, category = "CloudStream")
      if (linkSnapshot.isNotEmpty()) {
        linkSnapshot.forEach { link ->
          convertExtractorLinkToVodStream(
            link = link,
            subtitles = subSnapshot,
            providerLabel = providerLabel,
            sourceLogoUrl = extension.iconUrl,
            defaultLanguage = extension.language,
          )?.let { items.add(it) }
        }
        if (items.isNotEmpty()) break
      }
    }
    if (items.isEmpty() && firstFailure != null) {
      throw Cs3PluginStepException(
        step = firstFailureStep,
        message = formatStepFailure(firstFailureStep, firstFailure!!, extension.repoName),
        cause = firstFailure!!,
      )
    }
    return items
  }

  private fun rankSearchResults(
    hits: List<SearchResponse>,
    title: String,
    year: String?,
    type: String,
  ): List<SearchResponse> {
    val normQuery = normalizeTitleForMatch(title)
    val wantSeries = type.equals("series", ignoreCase = true) || type.equals("anime", ignoreCase = true)
    val cleanYear = year?.take(4)?.takeIf { it.all(Char::isDigit) }

    return hits.sortedByDescending { hit ->
      var score = 0
      val normName = normalizeTitleForMatch(hit.name)
      when {
        normName == normQuery -> score += 100
        normName.startsWith(normQuery) -> score += 65
        normName.contains(normQuery) || normQuery.contains(normName) -> score += 40
      }
      if (!cleanYear.isNullOrBlank() && hit.name.contains(cleanYear)) {
        score += 20
      }
      val hitType = hit.type
      val isHitSeries = hitType == TvType.TvSeries || hitType == TvType.Anime || hitType == TvType.OVA || hitType == TvType.AsianDrama
      if (wantSeries == isHitSeries) {
        score += 25
      }
      score
    }
  }

  private fun extractLoadTargetData(
    loadResponse: LoadResponse,
    type: String,
    season: Int?,
    episode: Int?,
  ): String? =
    when (loadResponse) {
      is MovieLoadResponse ->
        loadResponse.dataUrl.takeIf { it.isNotBlank() } ?: loadResponse.url.takeIf { it.isNotBlank() }
      is LiveStreamLoadResponse ->
        loadResponse.dataUrl.takeIf { it.isNotBlank() } ?: loadResponse.url.takeIf { it.isNotBlank() }
      is TvSeriesLoadResponse -> selectEpisodeData(loadResponse.episodes, season, episode)
      is AnimeLoadResponse -> {
        val allEpisodes = loadResponse.episodes.values.flatten()
        selectEpisodeData(allEpisodes, season, episode)
      }
      else -> loadResponse.url.takeIf { it.isNotBlank() }
    }

  private fun selectEpisodeData(
    episodes: List<Episode>,
    season: Int?,
    episode: Int?,
  ): String? {
    if (episodes.isEmpty()) return null
    val matched =
      when {
        season != null && episode != null ->
          episodes.firstOrNull { (it.season ?: 1) == season && it.episode == episode }
            ?: episodes.firstOrNull { it.episode == episode }
            ?: episodes.getOrNull((episode - 1).coerceAtLeast(0))
        episode != null ->
          episodes.firstOrNull { it.episode == episode }
            ?: episodes.getOrNull((episode - 1).coerceAtLeast(0))
        else -> episodes.firstOrNull()
      }
    return (matched ?: episodes.firstOrNull())?.data?.takeIf { it.isNotBlank() }
  }

  private fun convertExtractorLinkToVodStream(
    link: ExtractorLink,
    subtitles: List<SubtitleFile>,
    providerLabel: String,
    sourceLogoUrl: String?,
    defaultLanguage: String,
  ): VodStreamItem? {
    val cleanUrl = link.url.trim()
    if (cleanUrl.isBlank()) return null

    val qualityFromInt = qualityLabelFromInt(link.quality)
    val qualityFromName = VodStreamParser.detectQualityBadge(link.name, link.source, cleanUrl)
    val qualityBadge =
      if (qualityFromName != "Auto") qualityFromName
      else qualityFromInt

    val headersMap = LinkedHashMap<String, String>()
    link.getAllHeaders().forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) {
        headersMap[k] = v
      }
    }
    if (link.referer.isNotBlank() && headersMap.keys.none { it.equals("Referer", ignoreCase = true) }) {
      headersMap["Referer"] = link.referer
    }
    if (headersMap.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
      headersMap["User-Agent"] = StremioAddonClient.BROWSER_USER_AGENT
    }

    val formatLabel =
      when (link.type) {
        ExtractorLinkType.M3U8 -> "HLS"
        ExtractorLinkType.DASH -> "DASH"
        ExtractorLinkType.TORRENT, ExtractorLinkType.MAGNET -> "Torrent"
        else -> VodStreamParser.detectFormatLabel(link.name, cleanUrl)
      }

    val audioTags =
      buildList {
        val hay = "${link.name} ${link.source}"
        if (link.audioTracks.isNotEmpty()) {
          add("Multi Audio")
        }
        val langTag =
          when (defaultLanguage.trim().lowercase()) {
            "hi" -> "Hindi"
            "es" -> "Spanish"
            "ja" -> "Japanese"
            "ko" -> "Korean"
            "ta" -> "Tamil"
            "te" -> "Telugu"
            else -> null
          }
        if (langTag != null && !hay.contains(langTag, ignoreCase = true)) {
          add(langTag)
        }
        if (subtitles.isNotEmpty()) {
          add("Subtitles")
        }
      }

    val syntheticTitle =
      buildString {
        append(link.name.ifBlank { link.source }.ifBlank { providerLabel })
        if (audioTags.isNotEmpty()) {
          append(" · ")
          append(audioTags.joinToString(" · "))
        }
      }

    val syntheticStremioStream =
      StremioStream(
        name = "$providerLabel · $qualityBadge",
        title = syntheticTitle,
        url = cleanUrl,
      )
    val parsed =
      VodStreamParser.parseStreamDetails(
        stream = syntheticStremioStream,
        addonName = providerLabel,
        streamUrl = cleanUrl,
      )

    return VodStreamItem(
      sourceName = providerLabel,
      title = syntheticTitle,
      qualityBadge = qualityBadge,
      formatLabel = formatLabel,
      stream =
        ResolvedStream(
          label = "$providerLabel · $qualityBadge",
          subtitle = syntheticTitle,
          url = cleanUrl,
          headers = headersMap,
        ),
      sourceLogoUrl = sourceLogoUrl,
      parsedDetails = parsed,
    )
  }
}
