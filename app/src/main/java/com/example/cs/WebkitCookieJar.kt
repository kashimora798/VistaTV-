package com.example.cs

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class WebkitCookieJar : CookieJar {
    private val cm: CookieManager get() = CookieManager.getInstance()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        runCatching {
            val u = url.toString()
            cookies.forEach { cm.setCookie(u, it.toString()) }
            cm.flush()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = runCatching {
        val raw = cm.getCookie(url.toString())?.takeIf { it.isNotBlank() } ?: return emptyList()
        raw.split(';').mapNotNull { Cookie.parse(url, it.trim()) }
    }.getOrDefault(emptyList())
}
