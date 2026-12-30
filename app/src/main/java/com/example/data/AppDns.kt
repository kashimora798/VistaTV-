package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import java.io.File
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps

enum class DnsProvider(
  val id: String,
  val label: String,
  val subtitle: String,
  val url: String?,
  val bootstrapIps: List<String>,
) {
  SYSTEM(
    id = "system",
    label = "System (Default)",
    subtitle = "Uses your phone, TV, or carrier DNS",
    url = null,
    bootstrapIps = emptyList(),
  ),
  CLOUDFLARE(
    id = "cloudflare",
    label = "Cloudflare (1.1.1.1)",
    subtitle = "Fast lookup; bypasses basic ISP DNS blocks",
    url = "https://cloudflare-dns.com/dns-query",
    bootstrapIps =
      listOf(
        "1.1.1.1",
        "1.0.0.1",
        "2606:4700:4700::1111",
        "2606:4700:4700::1001",
      ),
  ),
  GOOGLE(
    id = "google",
    label = "Google (8.8.8.8)",
    subtitle = "Reliable global public resolver",
    url = "https://dns.google/dns-query",
    bootstrapIps =
      listOf(
        "8.8.8.8",
        "8.8.4.4",
        "2001:4860:4860::8888",
        "2001:4860:4860::8844",
      ),
  ),
  QUAD9(
    id = "quad9",
    label = "Quad9 (9.9.9.9)",
    subtitle = "Privacy-focused resolver with malware filtering",
    url = "https://dns.quad9.net/dns-query",
    bootstrapIps = listOf("9.9.9.9", "149.112.112.112"),
  ),
  ADGUARD(
    id = "adguard",
    label = "AdGuard DNS",
    subtitle = "Blocks common ad and tracker domains",
    url = "https://dns.adguard-dns.com/dns-query",
    bootstrapIps = listOf("94.140.14.14", "94.140.15.15"),
  ),
  CUSTOM(
    id = "custom",
    label = "Custom DoH URL",
    subtitle = "Use your own https://…/dns-query endpoint",
    url = null,
    bootstrapIps = emptyList(),
  );

  companion object {
    fun fromId(id: String?): DnsProvider =
      entries.firstOrNull { it.id == id } ?: SYSTEM
  }
}

data class DnsTestResult(
  val latencyMs: Long,
  val resolvedCount: Int,
  val viaSystem: Boolean,
)

/**
 * Shared dynamic OkHttp Dns delegator. Attach [AppDns.dns] once to each OkHttpClient;
 * switching providers in Settings applies immediately without restarting the app.
 */
object AppDns {
  private const val PREFS_NAME = "vistatv_network"
  private const val KEY_PROVIDER = "doh_provider"
  private const val KEY_CUSTOM_URL = "doh_custom_url"
  private const val COOLDOWN_MS = 30_000L
  private const val FAILURES_BEFORE_COOLDOWN = 3

  private val IPV4_REGEX =
    Regex(
      "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

  @Volatile private var appContext: Context? = null
  @Volatile private var prefs: SharedPreferences? = null
  @Volatile private var activeProvider: DnsProvider = DnsProvider.SYSTEM
  @Volatile private var activeCustomUrl: String = ""
  @Volatile private var cachedDoh: DnsOverHttps? = null
  @Volatile private var cachedDohHost: String? = null
  @Volatile private var lastStatusMessage: String = "System DNS"

  private val consecutiveTransportFailures = AtomicInteger(0)
  private val cooldownUntilMs = AtomicLong(0L)
  private val resetHooks = ConcurrentHashMap<String, () -> Unit>()

  // CRITICAL: bootstrapClient MUST use Dns.SYSTEM (never AppDns.dns) to prevent infinite recursion.
  // Adding a small Cache lets DnsOverHttps respect DNS TTLs so lookups stay fast.
  private val bootstrapClient: OkHttpClient by lazy {
    val cache =
      appContext?.let { ctx ->
        runCatching { Cache(File(ctx.cacheDir, "doh_cache"), 2L * 1024 * 1024) }.getOrNull()
      }
    OkHttpClient.Builder()
      .dns(Dns.SYSTEM)
      .apply { if (cache != null) cache(cache) }
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .writeTimeout(4, TimeUnit.SECONDS)
      .callTimeout(5, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }

  fun init(context: Context) {
    val ctx = context.applicationContext ?: context
    appContext = ctx
    val p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs = p
    activeProvider = DnsProvider.fromId(p.getString(KEY_PROVIDER, DnsProvider.SYSTEM.id))
    activeCustomUrl = p.getString(KEY_CUSTOM_URL, "").orEmpty().trim()
    rebuildDohLocked()
  }

  fun currentProvider(): DnsProvider = activeProvider

  fun currentCustomUrl(): String = activeCustomUrl

  fun statusSummary(): String = lastStatusMessage

  /** Display value for the Settings row (shows host for custom URLs). */
  fun displayLabel(): String {
    val p = activeProvider
    return if (p == DnsProvider.CUSTOM) {
      val host = activeCustomUrl.toHttpUrlOrNull()?.host
      if (!host.isNullOrBlank()) "Custom ($host)" else p.label
    } else {
      p.label
    }
  }

  /** Returns normalized HTTPS URL if valid, otherwise null. */
  fun validateCustomUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) return null
    val parsed = trimmed.toHttpUrlOrNull() ?: return null
    if (parsed.scheme != "https" || parsed.host.isBlank()) return null
    return parsed.toString()
  }

  /** Register a callback (keyed by client name) to evict idle sockets when DNS changes. */
  fun registerResetHook(key: String, hook: () -> Unit) {
    resetHooks[key] = hook
  }

  fun setProvider(provider: DnsProvider, customUrl: String? = null): Boolean {
    val finalCustom =
      if (provider == DnsProvider.CUSTOM) {
        validateCustomUrl(customUrl ?: activeCustomUrl) ?: return false
      } else {
        activeCustomUrl
      }
    activeProvider = provider
    activeCustomUrl = finalCustom
    prefs
      ?.edit()
      ?.putString(KEY_PROVIDER, provider.id)
      ?.putString(KEY_CUSTOM_URL, finalCustom)
      ?.apply()
    consecutiveTransportFailures.set(0)
    cooldownUntilMs.set(0L)
    rebuildDohLocked()
    notifyDnsChanged()
    return true
  }

  private fun buildDohInstance(provider: DnsProvider, customUrl: String): DnsOverHttps? {
    val target: HttpUrl =
      when (provider) {
        DnsProvider.SYSTEM -> return null
        DnsProvider.CUSTOM ->
          customUrl.toHttpUrlOrNull()?.takeIf { it.scheme == "https" } ?: return null
        else -> provider.url?.toHttpUrlOrNull() ?: return null
      }
    val ips =
      provider.bootstrapIps.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
    return DnsOverHttps.Builder()
      .client(bootstrapClient)
      .url(target)
      .includeIPv6(true)
      .post(false) // GET responses cache properly inside doh_cache
      .apply { if (ips.isNotEmpty()) bootstrapDnsHosts(ips) }
      .build()
  }

  @Synchronized
  private fun rebuildDohLocked() {
    val provider = activeProvider
    if (provider == DnsProvider.SYSTEM) {
      cachedDoh = null
      cachedDohHost = null
      lastStatusMessage = "System DNS"
      return
    }
    val built = runCatching { buildDohInstance(provider, activeCustomUrl) }.getOrNull()
    cachedDoh = built
    cachedDohHost =
      when (provider) {
        DnsProvider.CUSTOM -> activeCustomUrl.toHttpUrlOrNull()?.host
        else -> provider.url?.toHttpUrlOrNull()?.host
      }
    lastStatusMessage =
      if (built != null) {
        "Active · ${displayLabel()}"
      } else {
        "Invalid DoH config — using System DNS"
      }
  }

  private fun notifyDnsChanged() {
    // Evict idle connections across every wired client so new requests use the new DNS immediately.
    resetHooks.values.forEach { hook -> runCatching { hook() } }
  }

  private fun shouldBypassDoh(hostname: String): Boolean {
    val raw = hostname.trim()
    if (raw.isEmpty()) return true
    val clean = raw.removePrefix("[").removeSuffix("]")
    if (clean.equals("localhost", ignoreCase = true)) return true
    if (
      clean.endsWith(".local", ignoreCase = true) ||
        clean.endsWith(".lan", ignoreCase = true) ||
        clean.endsWith(".home.arpa", ignoreCase = true)
    ) {
      return true
    }
    if (!clean.contains('.')) return true // single-label LAN hostnames
    if (clean.contains(':') || IPV4_REGEX.matches(clean)) return true // IPv6 or IPv4 literal
    val dohHost = cachedDohHost
    if (!dohHost.isNullOrBlank() && clean.equals(dohHost, ignoreCase = true)) return true
    return false
  }

  /** Shared OkHttp Dns implementation with safe System fallback and transport-failure cooldown. */
  val dns: Dns =
    object : Dns {
      override fun lookup(hostname: String): List<InetAddress> {
        val provider = activeProvider
        val doh = cachedDoh
        if (provider == DnsProvider.SYSTEM || doh == null || shouldBypassDoh(hostname)) {
          return Dns.SYSTEM.lookup(hostname)
        }
        val now = SystemClock.elapsedRealtime()
        if (now < cooldownUntilMs.get()) {
          return Dns.SYSTEM.lookup(hostname)
        }
        return try {
          val results = doh.lookup(hostname)
          if (results.isEmpty()) throw UnknownHostException("Empty DoH response for $hostname")
          consecutiveTransportFailures.set(0)
          lastStatusMessage = "Active · ${displayLabel()}"
          results
        } catch (t: Throwable) {
          // Only trip cooldown on transport/TLS/timeout errors — NOT on plain NXDOMAIN for a bad domain.
          val isTransportFailure =
            t !is UnknownHostException || (t.cause != null && t.cause !is UnknownHostException)
          if (
            isTransportFailure &&
              consecutiveTransportFailures.incrementAndGet() >= FAILURES_BEFORE_COOLDOWN
          ) {
            cooldownUntilMs.set(now + COOLDOWN_MS)
            lastStatusMessage = "Fallback to System DNS (${t.javaClass.simpleName})"
          }
          Dns.SYSTEM.lookup(hostname)
        }
      }
    }

  /** Live diagnostic test run from the Settings dialog (bypasses cooldown). */
  suspend fun testProvider(
    provider: DnsProvider,
    customUrl: String = activeCustomUrl,
  ): Result<DnsTestResult> =
    withContext(Dispatchers.IO) {
      try {
        val t0 = SystemClock.elapsedRealtime()
        val testHost = "cloudflare.com"
        val result =
          if (provider == DnsProvider.SYSTEM) {
            val res = Dns.SYSTEM.lookup(testHost)
            check(res.isNotEmpty()) { "System DNS returned no addresses" }
            DnsTestResult(SystemClock.elapsedRealtime() - t0, res.size, viaSystem = true)
          } else {
            val validated =
              if (provider == DnsProvider.CUSTOM) {
                validateCustomUrl(customUrl) ?: error("Enter a valid https:// DoH URL")
              } else {
                ""
              }
            val doh =
              buildDohInstance(provider, validated)
                ?: error("Could not initialize DoH endpoint")
            val res = doh.lookup(testHost)
            check(res.isNotEmpty()) { "DoH server returned no addresses" }
            DnsTestResult(SystemClock.elapsedRealtime() - t0, res.size, viaSystem = false)
          }
        Result.success(result)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Result.failure(t)
      }
    }
}
