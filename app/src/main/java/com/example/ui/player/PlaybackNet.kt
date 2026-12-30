package com.example.ui.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Dedicated media-streaming HTTP client & disk cache for ExoPlayer.
 *
 * Separate from JSON metadata clients: shared HTTP/2 connection pool, redirects enabled,
 * connectTimeout 15s, readTimeout 30s, and NO callTimeout so long movies never drop mid-play.
 * Implements a zero-dependency Media3 [HttpDataSource] directly over OkHttp.
 */
@OptIn(UnstableApi::class)
object PlaybackNet {
  const val UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private const val MIN_USABLE_SPACE_FOR_CACHE_BYTES = 64L * 1024L * 1024L
  private const val MAX_DISK_CACHE_BYTES = 768L * 1024L * 1024L
  private const val MIN_DISK_CACHE_BYTES = 32L * 1024L * 1024L
  private const val CACHE_DIR_NAME = "stream_cache"

  val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("playback") {
          ok.connectionPool.evictAll()
        }
      }
  }

  @Volatile private var cacheInstance: SimpleCache? = null
  private val cacheLock = Any()

  fun getOrCreateCache(context: Context): SimpleCache? {
    cacheInstance?.let { return it }
    return synchronized(cacheLock) {
      cacheInstance?.let { return it }
      val appCtx = context.applicationContext ?: context
      val usable = runCatching { appCtx.cacheDir.usableSpace }.getOrDefault(0L)
      if (usable < MIN_USABLE_SPACE_FOR_CACHE_BYTES) {
        return@synchronized null
      }
      val cacheBytes = minOf(MAX_DISK_CACHE_BYTES, (usable / 8L).coerceAtLeast(MIN_DISK_CACHE_BYTES))
      runCatching {
        val dir = File(appCtx.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        SimpleCache(
          dir,
          LeastRecentlyUsedCacheEvictor(cacheBytes),
          StandaloneDatabaseProvider(appCtx),
        )
      }.getOrNull()?.also { created -> cacheInstance = created }
    }
  }

  fun createDataSourceFactory(
    context: Context,
    headers: Map<String, String> = emptyMap(),
    useDiskCache: Boolean = true,
  ): DataSource.Factory {
    val httpFactory = OkHttpStreamDataSourceFactory(client, headers)
    val baseFactory = DefaultDataSource.Factory(context, httpFactory)
    if (!useDiskCache) return baseFactory
    val cache = getOrCreateCache(context) ?: return baseFactory
    return CacheDataSource.Factory()
      .setCache(cache)
      .setUpstreamDataSourceFactory(baseFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }
}

@OptIn(UnstableApi::class)
private class OkHttpStreamDataSourceFactory(
  private val okHttpClient: OkHttpClient,
  private val defaultHeaders: Map<String, String>,
) : HttpDataSource.Factory {
  private val mutableProps = LinkedHashMap<String, String>(defaultHeaders)

  override fun createDataSource(): HttpDataSource =
    OkHttpStreamDataSource(okHttpClient, LinkedHashMap(mutableProps))

  override fun setDefaultRequestProperties(defaultRequestProperties: MutableMap<String, String>): HttpDataSource.Factory {
    mutableProps.clear()
    mutableProps.putAll(defaultRequestProperties)
    return this
  }
}

@OptIn(UnstableApi::class)
private class OkHttpStreamDataSource(
  private val okHttpClient: OkHttpClient,
  private val requestProperties: MutableMap<String, String>,
) : BaseDataSource(/* isNetwork = */ true), HttpDataSource {

  private var call: Call? = null
  private var response: Response? = null
  private var inputStream: InputStream? = null
  private var currentDataSpec: DataSpec? = null
  private var bytesToRead: Long = C.LENGTH_UNSET.toLong()
  private var bytesRead: Long = 0L
  private var opened = false

  override fun setRequestProperty(name: String, value: String) {
    requestProperties[name] = value
  }

  override fun clearRequestProperty(name: String) {
    requestProperties.remove(name)
  }

  override fun clearAllRequestProperties() {
    requestProperties.clear()
  }

  override fun getResponseCode(): Int = response?.code ?: -1

  override fun getResponseHeaders(): Map<String, List<String>> =
    response?.headers?.toMultimap() ?: emptyMap()

  override fun getUri(): Uri? =
    response?.request?.url?.toString()?.let(Uri::parse) ?: currentDataSpec?.uri

  override fun open(dataSpec: DataSpec): Long {
    currentDataSpec = dataSpec
    bytesRead = 0L
    transferInitializing(dataSpec)

    val reqBuilder = Request.Builder().url(dataSpec.uri.toString())
    var hasUa = false
    requestProperties.forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) {
        if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
        reqBuilder.header(k.trim(), v.trim())
      }
    }
    dataSpec.httpRequestHeaders.forEach { (k, v) ->
      if (k.isNotBlank() && v.isNotBlank()) {
        if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
        reqBuilder.header(k.trim(), v.trim())
      }
    }
    if (!hasUa) {
      reqBuilder.header("User-Agent", PlaybackNet.UA)
    }

    val rangeStart = dataSpec.position
    val rangeLen = dataSpec.length
    if (rangeStart > 0L || rangeLen != C.LENGTH_UNSET.toLong()) {
      val rangeHeader =
        if (rangeLen != C.LENGTH_UNSET.toLong()) {
          "bytes=$rangeStart-${rangeStart + rangeLen - 1L}"
        } else {
          "bytes=$rangeStart-"
        }
      reqBuilder.header("Range", rangeHeader)
    }

    val activeCall = okHttpClient.newCall(reqBuilder.build())
    call = activeCall
    val res =
      try {
        activeCall.execute()
      } catch (e: IOException) {
        throw HttpDataSource.HttpDataSourceException.createForIOException(
          e,
          dataSpec,
          HttpDataSource.HttpDataSourceException.TYPE_OPEN,
        )
      }
    response = res
    val code = res.code
    if (!res.isSuccessful) {
      val bodyBytes = runCatching { res.body?.bytes() ?: ByteArray(0) }.getOrDefault(ByteArray(0))
      val headersMap = res.headers.toMultimap()
      closeQuietly()
      throw HttpDataSource.InvalidResponseCodeException(
        code,
        res.message,
        null,
        headersMap,
        dataSpec,
        bodyBytes,
      )
    }

    val body = res.body ?: run {
      closeQuietly()
      throw HttpDataSource.HttpDataSourceException(
        "Empty HTTP response body",
        dataSpec,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        HttpDataSource.HttpDataSourceException.TYPE_OPEN,
      )
    }
    inputStream = body.byteStream()
    val contentLength = body.contentLength()
    bytesToRead =
      when {
        dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
        contentLength >= 0L -> contentLength
        else -> C.LENGTH_UNSET.toLong()
      }
    opened = true
    transferStarted(dataSpec)
    return bytesToRead
  }

  override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
    if (length == 0) return 0
    if (bytesToRead != C.LENGTH_UNSET.toLong()) {
      val remaining = bytesToRead - bytesRead
      if (remaining <= 0L) return C.RESULT_END_OF_INPUT
    }
    val stream = inputStream ?: return C.RESULT_END_OF_INPUT
    val maxToRead =
      if (bytesToRead != C.LENGTH_UNSET.toLong()) {
        minOf(length.toLong(), bytesToRead - bytesRead).toInt()
      } else {
        length
      }
    return try {
      val read = stream.read(buffer, offset, maxToRead)
      if (read == -1) {
        C.RESULT_END_OF_INPUT
      } else {
        bytesRead += read
        bytesTransferred(read)
        read
      }
    } catch (e: IOException) {
      throw HttpDataSource.HttpDataSourceException.createForIOException(
        e,
        currentDataSpec ?: DataSpec(Uri.EMPTY),
        HttpDataSource.HttpDataSourceException.TYPE_READ,
      )
    }
  }

  override fun close() {
    val wasOpened = opened
    closeQuietly()
    if (wasOpened) {
      opened = false
      transferEnded()
    }
  }

  private fun closeQuietly() {
    runCatching { inputStream?.close() }
    inputStream = null
    runCatching { response?.close() }
    response = null
    runCatching { call?.cancel() }
    call = null
  }
}
