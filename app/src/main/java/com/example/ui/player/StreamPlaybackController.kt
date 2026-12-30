package com.example.ui.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.example.data.stream.SubtitleTrack
import java.net.URLDecoder

/**
 * Isolated Media3 stream builder responsible for injecting per-stream HTTP headers
 * (User-Agent, Referer, Origin, cookies, etc.) from proxyHeaders, headers, or pipe syntax.
 */
object StreamPlaybackController {

  private const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  fun parseStreamTarget(
    rawUrl: String,
    headers: Map<String, String> = emptyMap(),
  ): Pair<String, Map<String, String>> {
    val sanitized = LinkedHashMap<String, String>()
    val trimmed = rawUrl.trim()
    val pipeIndex = trimmed.indexOf('|')
    val cleanUrl =
      if (pipeIndex > 0) {
        val tail = trimmed.substring(pipeIndex + 1)
        tail.split('&').forEach { pair ->
          val eq = pair.indexOf('=')
          if (eq > 0) {
            val k =
              runCatching { URLDecoder.decode(pair.substring(0, eq).trim(), Charsets.UTF_8.name()) }
                .getOrDefault(pair.substring(0, eq).trim())
            val v =
              runCatching { URLDecoder.decode(pair.substring(eq + 1).trim(), Charsets.UTF_8.name()) }
                .getOrDefault(pair.substring(eq + 1).trim())
            if (k.isNotBlank() && v.isNotBlank()) {
              sanitized[canonicalHeaderName(k)] = v
            }
          }
        }
        trimmed.substring(0, pipeIndex).trim()
      } else {
        trimmed
      }

    headers.forEach { (key, value) ->
      if (key.isNotBlank() && value.isNotBlank()) {
        sanitized[canonicalHeaderName(key.trim())] = value.trim()
      }
    }
    return cleanUrl to sanitized
  }

  private fun canonicalHeaderName(name: String): String =
    when (name.lowercase()) {
      "user-agent", "useragent" -> "User-Agent"
      "referer", "referrer" -> "Referer"
      "origin" -> "Origin"
      "cookie" -> "Cookie"
      "authorization" -> "Authorization"
      else -> name
    }

  @OptIn(UnstableApi::class)
  fun buildMediaSource(
    context: Context,
    streamUrl: String,
    headers: Map<String, String> = emptyMap(),
    useDiskCache: Boolean = true,
    externalSubtitles: List<SubtitleTrack> = emptyList(),
  ): MediaSource {
    val (cleanUrl, sanitizedHeaders) = parseStreamTarget(streamUrl, headers)
    val lowerUrl = cleanUrl.lowercase()
    val isLiveLike = lowerUrl.contains(".m3u8") || lowerUrl.contains("/hls/") || lowerUrl.contains("/live/")
    val dataSourceFactory =
      PlaybackNet.createDataSourceFactory(
        context = context,
        headers = sanitizedHeaders,
        useDiskCache = useDiskCache && !isLiveLike,
      )

    val transientRetryPolicy =
      object : DefaultLoadErrorHandlingPolicy(6) {
        override fun getRetryDelayMsFor(
          loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
        ): Long {
          val cause = loadErrorInfo.exception
          val code =
            if (cause is HttpDataSource.InvalidResponseCodeException) cause.responseCode
            else (cause.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
          return when {
            code in setOf(401, 403, 404, 410) -> C.TIME_UNSET
            code in setOf(429, 502, 503, 504) && loadErrorInfo.errorCount <= 6 -> 1_200L
            else -> super.getRetryDelayMsFor(loadErrorInfo)
          }
        }
      }

    val mediaItem = MediaItem.fromUri(Uri.parse(cleanUrl))
    val baseSource: MediaSource =
      when {
        lowerUrl.contains(".m3u8") || lowerUrl.contains("/hls/") -> {
          HlsMediaSource.Factory(dataSourceFactory)
            .setAllowChunklessPreparation(true)
            .setLoadErrorHandlingPolicy(transientRetryPolicy)
            .createMediaSource(mediaItem)
        }
        lowerUrl.contains(".mpd") || lowerUrl.contains("/dash/") -> {
          DashMediaSource.Factory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(transientRetryPolicy)
            .createMediaSource(mediaItem)
        }
        lowerUrl.contains(".ism") || lowerUrl.contains("/manifest") && lowerUrl.contains("format=mpd").not() && lowerUrl.contains("smooth") -> {
          SsMediaSource.Factory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(transientRetryPolicy)
            .createMediaSource(mediaItem)
        }
        else -> {
          DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(transientRetryPolicy)
            .createMediaSource(mediaItem)
        }
      }

    val validSubs = externalSubtitles.filter { it.url.isNotBlank() }.take(8)
    if (validSubs.isEmpty()) return baseSource
    val subDataSourceFactory =
      PlaybackNet.createDataSourceFactory(
        context = context,
        headers = sanitizedHeaders,
        useDiskCache = false,
      )
    val subSources =
      validSubs.map { sub ->
        val subLower = sub.url.lowercase()
        val mime =
          when {
            subLower.contains(".vtt") -> MimeTypes.TEXT_VTT
            subLower.contains(".ass") || subLower.contains(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
          }
        val cfg =
          MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
            .setMimeType(mime)
            .setLanguage(sub.lang.ifBlank { "und" })
            .setLabel(sub.label.ifBlank { sub.lang.ifBlank { "External" } })
            .build()
        SingleSampleMediaSource.Factory(subDataSourceFactory)
          .createMediaSource(cfg, C.TIME_UNSET)
      }
    return MergingMediaSource(baseSource, *subSources.toTypedArray())
  }

  /**
   * Attaches a local (`content://` / `file://`) or cached addon subtitle via [MediaItem.SubtitleConfiguration]
   * wrapped in a [MergingMediaSource], compatible with HLS, DASH, SmoothStreaming, and progressive MP4/MKV.
   */
  @OptIn(UnstableApi::class)
  fun buildMediaSourceWithSubtitle(
    context: Context,
    streamUrl: String,
    headers: Map<String, String> = emptyMap(),
    subtitleUri: Uri,
    subtitleLabel: String,
    subtitleLanguage: String? = null,
    isVtt: Boolean = false,
  ): MediaSource {
    val baseSource = buildMediaSource(context, streamUrl, headers)
    val mimeType =
      if (isVtt || subtitleUri.toString().lowercase().contains(".vtt")) MimeTypes.TEXT_VTT
      else MimeTypes.APPLICATION_SUBRIP
    val subConfig =
      MediaItem.SubtitleConfiguration.Builder(subtitleUri)
        .setMimeType(mimeType)
        .setLanguage(subtitleLanguage?.takeIf { it.isNotBlank() } ?: "und")
        .setLabel(subtitleLabel)
        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        .build()
    val dataSourceFactory = DefaultDataSource.Factory(context)
    val subtitleSource =
      SingleSampleMediaSource.Factory(dataSourceFactory)
        .createMediaSource(subConfig, C.TIME_UNSET)
    return MergingMediaSource(baseSource, subtitleSource)
  }
}
