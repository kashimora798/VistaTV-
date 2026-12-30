package com.example.cs

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import android.util.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.ui.settings.Globals
import dalvik.system.PathClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.TimeUnit

data class CsInstalled(val internalName: String, val version: Int, val repoTag: String, val file: File) {
    val fileId: String get() = file.nameWithoutExtension
}

class CsHost private constructor(private val app: Context) {
    private val dir: File by lazy { File(app.filesDir, "cs3").apply { mkdirs() } }
    private val loaded = Collections.synchronizedSet(HashSet<String>())
    private val pluginsByFile = Collections.synchronizedMap(HashMap<String, Plugin>())
    private val pristineClient by lazy { com.lagradost.cloudstream3.app.baseClient }

    init {
        CloudStreamApp.setContext(app)
        runCatching { com.lagradost.api.setContext(WeakReference<Any>(app)) }
        runCatching { Globals.resolveFrom(app) }
        // NiceHttp ships CookieJar.NO_COOKIES; bridge to WebView cookies + persisted CF UA with explicit timeouts.
        // Plugins using NiceHttp's shared `app` global automatically inherit DoH; plugins constructing
        // their own isolated OkHttpClient() internally bypass it (same behavior as upstream CloudStream).
        runCatching {
            com.lagradost.cloudstream3.app.baseClient = pristineClient.newBuilder()
                .dns(com.example.data.AppDns.dns)
                .cookieJar(WebkitCookieJar())
                .addNetworkInterceptor(CfClearance.interceptor)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
            com.example.data.AppDns.registerResetHook("cloudstream") {
                com.lagradost.cloudstream3.app.baseClient.connectionPool.evictAll()
            }
            Log.d(DIAG_TAG, "baseClient configured: doh=true redirects=true retry=true connect=15s read=25s write=15s")
        }.onFailure { Log.w(TAG, "couldn't install shared client", it) }
    }

    fun tag(repoUrl: String): String = Integer.toHexString(repoUrl.lowercase().hashCode())
    fun installed(): List<CsInstalled> = listInstalled(app)
    fun isInstalled(plugin: CsPlugin, repoUrl: String): Boolean =
        installed().any { it.internalName == plugin.internalName && it.repoTag == tag(repoUrl) }
    fun installedVersion(plugin: CsPlugin, repoUrl: String): Int? =
        installed().firstOrNull { it.internalName == plugin.internalName && it.repoTag == tag(repoUrl) }?.version

    suspend fun install(plugin: CsPlugin, repoUrl: String, download: suspend (String, File) -> Unit): Int =
        withContext(Dispatchers.IO) {
            val name = plugin.internalName.ifBlank { plugin.name }
            installed().filter { it.internalName == name && it.repoTag == tag(repoUrl) }.forEach { remove(it) }
            val f = File(dir, "$name@${plugin.version}@${tag(repoUrl)}.cs3")
            val part = File(dir, "${f.name}.part")
            download(plugin.url, part)
            if (!part.renameTo(f)) {
                part.copyTo(f, overwrite = true)
                part.delete()
            }
            val before = APIHolder.allProviders.count { it.sourcePlugin == f.nameWithoutExtension }
            if (!load(f)) {
                f.setWritable(true); f.delete()
                throw IllegalStateException("${plugin.name} couldn't be loaded")
            }
            APIHolder.allProviders.count { it.sourcePlugin == f.nameWithoutExtension } - before
        }

    fun uninstall(plugin: CsPlugin, repoUrl: String) {
        val name = plugin.internalName.ifBlank { plugin.name }
        installed().filter { it.internalName == name && it.repoTag == tag(repoUrl) }.forEach { remove(it) }
    }

    fun uninstallRepo(repoUrl: String) =
        installed().filter { it.repoTag == tag(repoUrl) }.forEach { remove(it) }

    private fun remove(i: CsInstalled) {
        val providers = APIHolder.allProviders
        synchronized(providers) {
            providers.filter { it.sourcePlugin == i.fileId }.forEach { api ->
                providers.remove(api)
                runCatching { APIHolder.removePluginMapping(api) }
            }
        }
        loaded.remove(i.file.absolutePath)
        pluginsByFile.remove(i.fileId)
        runCatching { i.file.setWritable(true); i.file.delete() }
    }

    @Volatile private var startupDone = false
    private val lastLoadErrors = Collections.synchronizedMap(HashMap<String, String>())

    fun loadErrors(): Map<String, String> = synchronized(lastLoadErrors) { HashMap(lastLoadErrors) }

    fun diagnoseZeroProviders(): String {
        val firstErr = synchronized(lastLoadErrors) { lastLoadErrors.entries.firstOrNull() }
        return if (firstErr != null) {
            "Loaded 0 providers (${firstErr.value.take(70)})"
        } else {
            "Loaded 0 providers"
        }
    }

    suspend fun ensureLoaded() {
        val disk = installed()
        val needsWork = !startupDone || disk.any { !loaded.contains(it.file.absolutePath) }
        if (!needsWork) return
        withContext(Dispatchers.IO) {
            synchronized(this@CsHost) {
                val files = installed()
                Log.d(
                    DIAG_TAG,
                    "ensureLoaded: installedCount=${files.size} files=${files.map { it.file.name }}"
                )
                files.forEach { load(it.file) }
                val registeredApis = apis()
                Log.d(
                    DIAG_TAG,
                    "ensureLoaded done: loadedFiles=${loaded.size} loadedProvidersCount=${registeredApis.size} " +
                        "providers=${registeredApis.map { "${it.name}${it.supportedTypes.map { t -> t.name }}" }}"
                )
                runCatching {
                    com.lagradost.cloudstream3.MainActivity.mainPluginsLoadedEvent(true)
                    com.lagradost.cloudstream3.MainActivity.afterPluginsLoadedEvent(true)
                    com.lagradost.cloudstream3.MainActivity.afterRepositoryLoadedEvent(true)
                }
                startupDone = true
            }
        }
    }

    private fun load(file: File): Boolean {
        if (loaded.contains(file.absolutePath)) return true
        val fileId = file.nameWithoutExtension
        return try {
            // Mandatory on Android 8+/14+: ART refuses writable dex files.
            if (file.canWrite()) file.setReadOnly()
            val loader = PathClassLoader(file.absolutePath, app.classLoader)
            val manifestStream = loader.getResourceAsStream("manifest.json")
            if (manifestStream == null) {
                val msg = "manifest.json missing in ${file.name}"
                lastLoadErrors[fileId] = msg
                Log.w(DIAG_TAG, "load failed: $msg")
                return false
            }
            val manifest = JSONObject(manifestStream.bufferedReader().use { it.readText() })
            val className = manifest.optString("pluginClassName")
            if (className.isEmpty()) {
                val msg = "pluginClassName empty in ${file.name}"
                lastLoadErrors[fileId] = msg
                Log.w(DIAG_TAG, "load failed: $msg")
                return false
            }
            if (className.contains("aniyomi", true) || manifest.optString("name").contains("aniyomi", true)) {
                val msg = "unsupported Aniyomi plugin ${file.name}"
                lastLoadErrors[fileId] = msg
                Log.w(DIAG_TAG, "load skipped: $msg")
                return false
            }
            val instance = loader.loadClass(className).getDeclaredConstructor().newInstance() as BasePlugin
            instance.filename = fileId
            if (instance is Plugin && manifest.optBoolean("requiresResources")) {
                instance.resources = resourcesFor(file)
            }
            // Some plugins cast load Context to Activity after registering sources; still succeed if registered.
            val err = runCatching { if (instance is Plugin) instance.load(app) else instance.load() }.exceptionOrNull()
            val registered = synchronized(APIHolder.allProviders) {
                APIHolder.allProviders.filter { it.sourcePlugin == fileId }
            }
            if (err != null && registered.isEmpty()) throw err
            if (err != null) {
                Log.w(
                    DIAG_TAG,
                    "load warning for ${file.name} (registered ${registered.size} providers): ${err.javaClass.simpleName}: ${err.message}"
                )
            }
            lastLoadErrors.remove(fileId)
            loaded.add(file.absolutePath)
            if (instance is Plugin) pluginsByFile[fileId] = instance
            Log.d(
                DIAG_TAG,
                "loaded ${file.name} -> ${registered.size} providers: ${registered.map { "${it.name}${it.supportedTypes.map { t -> t.name }}" }}"
            )
            true
        } catch (t: Throwable) {
            val detail = "${t.javaClass.simpleName}: ${t.message ?: "unknown"}"
            lastLoadErrors[fileId] = detail
            Log.w(TAG, "load failed for ${file.name}: $detail")
            Log.w(DIAG_TAG, "load failed for ${file.name}: $detail", t)
            false
        }
    }

    private fun resourcesFor(file: File): Resources {
        val assets = AssetManager::class.java.getDeclaredConstructor().newInstance()
        AssetManager::class.java.getMethod("addAssetPath", String::class.java).invoke(assets, file.absolutePath)
        return Resources(assets, app.resources.displayMetrics, app.resources.configuration)
    }

    fun apis(): List<MainAPI> = synchronized(APIHolder.allProviders) { APIHolder.allProviders.toList() }

    companion object {
        const val TAG = "CloudStream"
        const val DIAG_TAG = "CsDiag"

        fun listInstalled(context: Context): List<CsInstalled> =
            File(context.applicationContext.filesDir, "cs3").listFiles()
                ?.filter { it.isFile && it.extension == "cs3" }
                ?.mapNotNull { f ->
                    val p = f.nameWithoutExtension.split('@')
                    if (p.size < 3) null else CsInstalled(p[0], p[1].toIntOrNull() ?: 0, p[2], f)
                }.orEmpty()

        @Volatile private var inst: CsHost? = null
        fun get(context: Context): CsHost =
            inst ?: synchronized(this) { inst ?: CsHost(context.applicationContext).also { inst = it } }
    }
}
