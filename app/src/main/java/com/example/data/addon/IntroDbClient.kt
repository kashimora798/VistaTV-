package com.example.data.addon

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class IntroDbSegmentType(val defaultLabel: String) {
  RECAP("Skip Recap"),
  INTRO("Skip Intro"),
  OUTRO("Skip Outro"),
  POST_CREDITS("Skip Post-Credits"),
}

data class IntroDbSegment(
  val type: IntroDbSegmentType,
  val startSec: Double,
  val endSec: Double,
) {
  val startMs: Long get() = (startSec * 1000.0).toLong().coerceAtLeast(0L)
  val endMs: Long get() = (endSec * 1000.0).toLong().coerceAtLeast(startMs)
}

data class IntroDbSegments(
  val recap: IntroDbSegment? = null,
  val intro: IntroDbSegment? = null,
  val outro: IntroDbSegment? = null,
  val postCredits: IntroDbSegment? = null,
) {
  val isEmpty: Boolean
    get() = recap == null && intro == null && outro == null && postCredits == null

  fun activeSegmentAt(currentSec: Double): IntroDbSegment? {
    if (currentSec < 0.0) return null
    // Slight trailing buffer so the pill disappears cleanly right before the end timestamp
    val ordered = listOfNotNull(recap, intro, outro, postCredits)
    return ordered.firstOrNull { seg ->
      currentSec >= seg.startSec && currentSec < (seg.endSec - 0.5).coerceAtLeast(seg.startSec)
    }
  }
}

/**
 * Keyless client for https://api.introdb.app/segments.
 * Always fails silently (returning null) on missing IMDb IDs, timeouts, HTTP errors, or malformed JSON
 * so playback is never blocked.
 */
object IntroDbClient {
  private const val BASE_URL = "https://api.introdb.app/segments"

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(3500L, TimeUnit.MILLISECONDS)
      .readTimeout(3500L, TimeUnit.MILLISECONDS)
      .callTimeout(4000L, TimeUnit.MILLISECONDS)
      .retryOnConnectionFailure(false)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("introdb") {
          ok.connectionPool.evictAll()
        }
      }
  }

  private val cache = ConcurrentHashMap<String, CacheEntry>()
  private const val CACHE_TTL_MS = 30 * 60 * 1000L // 30 minutes

  private data class CacheEntry(
    val segments: IntroDbSegments?,
    val fetchedAtMs: Long,
  )

  fun normalizeImdbId(raw: String?): String? {
    val candidate = raw?.trim()?.substringBefore(':')?.trim().orEmpty()
    return if (candidate.startsWith("tt", ignoreCase = true) && candidate.length >= 4 &&
      candidate.drop(2).all { it.isDigit() }
    ) {
      "tt${candidate.drop(2)}"
    } else {
      null
    }
  }

  fun buildUrl(
    imdbId: String,
    isMovie: Boolean,
    season: Int? = null,
    episode: Int? = null,
  ): String? {
    val cleanId = normalizeImdbId(imdbId) ?: return null
    return if (isMovie) {
      "$BASE_URL?imdb_id=$cleanId&is_movie=true"
    } else {
      if (season == null || season <= 0 || episode == null || episode <= 0) return null
      "$BASE_URL?imdb_id=$cleanId&season=$season&episode=$episode"
    }
  }

  suspend fun fetchSegments(
    imdbId: String?,
    isMovie: Boolean,
    season: Int? = null,
    episode: Int? = null,
  ): IntroDbSegments? {
    val url = buildUrl(imdbId.orEmpty(), isMovie, season, episode) ?: return null
    val now = System.currentTimeMillis()
    cache[url]?.let { entry ->
      if (now - entry.fetchedAtMs < CACHE_TTL_MS) {
        return entry.segments
      }
    }
    return withContext(Dispatchers.IO) {
      val parsed =
        runCatching {
          val request =
            Request.Builder()
              .url(url)
              .header("Accept", "application/json")
              .header("User-Agent", "VistaTV/1.0")
              .build()
          httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string()?.trim().orEmpty()
            if (body.isEmpty()) return@use null
            parseSegmentsJson(body)
          }
        }.getOrNull()
      cache[url] = CacheEntry(segments = parsed, fetchedAtMs = System.currentTimeMillis())
      parsed
    }
  }

  fun parseSegmentsJson(rawJson: String): IntroDbSegments? {
    if (rawJson.isBlank()) return null
    val root = runCatching { JsonParser.parseString(rawJson) }.getOrNull() ?: return null
    if (!root.isJsonObject) return null
    val obj = root.asJsonObject

    val noRecap = obj.booleanFlag("no_recap") || obj.booleanFlag("noRecap")
    val noIntro = obj.booleanFlag("no_intro") || obj.booleanFlag("noIntro")
    val noOutro = obj.booleanFlag("no_outro") || obj.booleanFlag("noOutro")
    val noPostCredits =
      obj.booleanFlag("no_post_credits") ||
        obj.booleanFlag("no-post-credits") ||
        obj.booleanFlag("noPostCredits")

    val recap = if (noRecap) null else parseSegment(obj.get("recap"), IntroDbSegmentType.RECAP)
    val intro = if (noIntro) null else parseSegment(obj.get("intro"), IntroDbSegmentType.INTRO)
    val outro = if (noOutro) null else parseSegment(obj.get("outro"), IntroDbSegmentType.OUTRO)
    val postCreditsEl =
      obj.get("post-credits") ?: obj.get("post_credits") ?: obj.get("postCredits")
    val postCredits =
      if (noPostCredits) null else parseSegment(postCreditsEl, IntroDbSegmentType.POST_CREDITS)

    val result = IntroDbSegments(recap = recap, intro = intro, outro = outro, postCredits = postCredits)
    return if (result.isEmpty) null else result
  }

  private fun JsonObject.booleanFlag(key: String): Boolean {
    val el = get(key) ?: return false
    return el.isJsonPrimitive && el.asJsonPrimitive.isBoolean && el.asBoolean
  }

  private fun parseSegment(element: JsonElement?, type: IntroDbSegmentType): IntroDbSegment? {
    if (element == null || element.isJsonNull || !element.isJsonObject) return null
    val seg = element.asJsonObject
    val startSec = seg.doubleOrNull("start_sec") ?: seg.doubleOrNull("startSec") ?: return null
    val endSec = seg.doubleOrNull("end_sec") ?: seg.doubleOrNull("endSec") ?: return null
    if (startSec < 0.0 || endSec <= startSec + 1.0) return null
    return IntroDbSegment(type = type, startSec = startSec, endSec = endSec)
  }

  private fun JsonObject.doubleOrNull(key: String): Double? {
    val el = get(key) ?: return null
    if (el.isJsonNull || !el.isJsonPrimitive) return null
    return runCatching { el.asDouble }.getOrNull()?.takeIf { it.isFinite() }
  }
}
