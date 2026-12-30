package com.example.data.stream

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Demote-only lightweight 2 KB HTTP `Range` pre-flight probe.
 *
 * Uses cancellable OkHttp callbacks so cancelled probes immediately release sockets.
 * Never blocks playback permanently if CDNs reject `Range` requests.
 * Strictly free of `ui/` imports.
 */
object StreamProbe {
  const val PROBE_TIMEOUT_MS = 6_000L
  const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .writeTimeout(4, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .retryOnConnectionFailure(true)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("stream_probe") {
          ok.connectionPool.evictAll()
        }
      }
  }

  suspend fun ok(stream: Stream, userAgentFallback: String = DEFAULT_USER_AGENT): Boolean {
    val cleanUrl = stream.url.trim()
    if (
      stream.external ||
      stream.torrent ||
      (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true))
    ) {
      return false
    }
    return try {
      withTimeoutOrNull(PROBE_TIMEOUT_MS) {
        val reqBuilder =
          Request.Builder()
            .url(cleanUrl)
            .get()
            .header("Range", "bytes=0-2047")
            .header("Accept", "*/*")
        var hasUa = false
        stream.headers.forEach { (k, v) ->
          if (k.isNotBlank() && v.isNotBlank()) {
            if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
            reqBuilder.header(k.trim(), v.trim())
          }
        }
        if (!hasUa) {
          reqBuilder.header("User-Agent", userAgentFallback)
        }
        executeProbe(client.newCall(reqBuilder.build()), cleanUrl)
      } ?: false
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Throwable) {
      false
    }
  }

  private suspend fun executeProbe(call: Call, url: String): Boolean =
    suspendCancellableCoroutine { cont ->
      cont.invokeOnCancellation { runCatching { call.cancel() } }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resume(false)
          }

          override fun onResponse(call: Call, response: Response) {
            val result =
              try {
                response.use { judgeResponse(it, url) }
              } catch (_: Throwable) {
                false
              }
            if (cont.isActive) cont.resume(result)
          }
        }
      )
    }

  internal fun judgeResponse(response: Response, url: String): Boolean {
    val code = response.code
    if (code == 416) return true
    if (code !in 200..299) return false

    val contentType = response.header("Content-Type").orEmpty().lowercase()
    val looksLikeHls = url.contains(".m3u8", ignoreCase = true) || contentType.contains("mpegurl")

    val body = response.body ?: return !looksLikeHls
    val bytes =
      runCatching {
        val source = body.source()
        source.request(2048L)
        val snap = source.buffer.clone()
        val toRead = minOf(snap.size, 2048L).toInt()
        if (toRead > 0) snap.readByteArray(toRead.toLong()) else ByteArray(0)
      }.getOrDefault(ByteArray(0))

    if (looksLikeHls) {
      val text = bytes.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
      return text.startsWith("#EXTM3U", ignoreCase = false)
    }

    if (contentType.contains("text/html") || contentType.contains("application/json")) {
      return false
    }

    val firstNonWs = bytes.firstOrNull { b -> b != ' '.code.toByte() && b != '\t'.code.toByte() && b != '\r'.code.toByte() && b != '\n'.code.toByte() }
    if (firstNonWs == '<'.code.toByte() || firstNonWs == '{'.code.toByte()) {
      return false
    }
    return true
  }
}
