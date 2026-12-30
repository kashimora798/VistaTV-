package com.example.cs

import android.content.Context
import com.lagradost.cloudstream3.CloudStreamApp
import okhttp3.Interceptor
import java.util.concurrent.atomic.AtomicInteger

object CfClearance {
    private const val PREFS = "vistatv_cf"
    private const val KEY_UA = "cf_solving_ua"

    @Volatile
    private var uaCache: String? = null

    var userAgent: String?
        get() {
            uaCache?.let { return it }
            val restored = runCatching {
                CloudStreamApp.getContext()
                    ?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    ?.getString(KEY_UA, null)
            }.getOrNull()
            uaCache = restored
            return restored
        }
        set(value) {
            uaCache = value
            runCatching {
                CloudStreamApp.getContext()
                    ?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    ?.edit()?.putString(KEY_UA, value)?.apply()
            }
        }

    // >0 while provider searches run; suppresses Cloudflare WebView solver during fan-out.
    val searchDepth = AtomicInteger(0)

    // Installed as a NETWORK interceptor so redirect hops after CookieJar carry the matching UA.
    val interceptor: Interceptor = Interceptor { chain ->
        val req = chain.request()
        val ua = userAgent
        val cookie = req.header("Cookie")
        if (ua != null && cookie != null && cookie.contains("cf_clearance")) {
            chain.proceed(req.newBuilder().header("User-Agent", ua).build())
        } else {
            chain.proceed(req)
        }
    }
}
