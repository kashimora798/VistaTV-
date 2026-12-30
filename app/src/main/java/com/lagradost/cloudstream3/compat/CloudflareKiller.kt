package com.lagradost.cloudstream3.network

import android.webkit.CookieManager
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

class CloudflareKiller : Interceptor {
    val savedCookies: MutableMap<String, Map<String, String>> = mutableMapOf()
    private val cookieByHost = ConcurrentHashMap<String, String>()

    fun getCookieHeaders(url: String): Headers {
        val b = Headers.Builder()
        com.example.cs.CfClearance.userAgent?.let { b.add("User-Agent", it) }
        runCatching { CookieManager.getInstance().getCookie(url) }
            .getOrNull()?.takeIf { it.isNotBlank() }?.let { b.add("Cookie", it) }
        return b.build()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val cookie = cookieByHost[req.url.host]
        val prepared = if (cookie == null) req else req.newBuilder().apply {
            val existing = req.header("Cookie")
            header("Cookie", if (existing.isNullOrBlank()) cookie else "$existing; $cookie")
            com.example.cs.CfClearance.userAgent?.let { header("User-Agent", it) }
        }.build()
        val response = chain.proceed(prepared)
        if (!isCloudflareChallenge(response)) return response
        if (com.example.cs.CfClearance.searchDepth.get() > 0) return response

        val finalUrl = response.request.url
        val finalHost = finalUrl.host
        synchronized(locks.getOrPut(finalHost) { Any() }) {
            if (!cookieByHost.containsKey(finalHost)) {
                val until = failedUntil[finalHost]
                if (until != null && System.currentTimeMillis() < until) return response
                // Auto hidden-WebView solver disabled so TV/mobile screens are never hijacked.
                val solved = solve(finalUrl.toString())
                if (solved == null) {
                    failedUntil[finalHost] = System.currentTimeMillis() + 30 * 60 * 1000L
                    return response
                }
                failedUntil.remove(finalHost)
                cookieByHost[finalHost] = solved.first
                com.example.cs.CfClearance.userAgent = solved.second
            }
        }
        response.close()
        val solvedCookie = cookieByHost[finalHost]
        return chain.proceed(req.newBuilder().url(finalUrl).apply {
            if (solvedCookie != null) {
                val existing = req.header("Cookie")
                header("Cookie", if (existing.isNullOrBlank()) solvedCookie else "$existing; $solvedCookie")
            }
            com.example.cs.CfClearance.userAgent?.let { header("User-Agent", it) }
        }.build())
    }

    private fun solve(url: String): Pair<String, String>? = null

    private fun isCloudflareChallenge(response: Response): Boolean {
        val server = response.header("Server").orEmpty().lowercase()
        val cfMitigated = response.header("cf-mitigated") != null
        val statusFlag = response.code in intArrayOf(403, 503, 429) && server.contains("cloudflare")
        val ct = response.header("Content-Type").orEmpty().lowercase()
        if (!ct.contains("text/html") && ct.isNotEmpty() && !cfMitigated && !statusFlag) return false
        val body = try {
            response.peekBody(20_000L).string()
        } catch (_: Exception) {
            return cfMitigated || statusFlag
        }
        return cfMitigated || statusFlag ||
            body.contains("Just a moment", ignoreCase = true) ||
            body.contains("challenge-platform") ||
            body.contains("challenges.cloudflare.com") ||
            body.contains("_cf_chl_opt") ||
            body.contains("cf-browser-verification")
    }

    companion object {
        private val failedUntil = ConcurrentHashMap<String, Long>()
        private val locks = ConcurrentHashMap<String, Any>()
    }
}
