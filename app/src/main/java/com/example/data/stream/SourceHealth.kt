package com.example.data.stream

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * Persistent self-learning reliability & latency tracker per stream source (`addon` key)
 * plus an in-memory 30-minute bad-URL demotion map capped at 400 entries.
 *
 * Thread-safe and strictly free of `ui/` imports. Falls back to in-memory storage when
 * [init] has not been called (e.g., pure JVM unit tests).
 */
object SourceHealth {
  const val PREFS_NAME = "vistatv_source_health"
  const val COOLDOWN_MS = 30L * 60L * 1_000L
  private const val MAX_BAD_URLS = 400
  private const val SLOW_THRESHOLD_MS = 4_000L
  private const val CONSECUTIVE_ERROR_LIMIT = 2
  private const val CONSECUTIVE_PLAY_FAIL_LIMIT = 3

  data class Record(
    val plays: Int = 0,
    val playFails: Int = 0,
    val errors: Int = 0,
    val avgMs: Long = 0L,
    val deadAt: Long = 0L,
    val checkedAt: Long = 0L,
  )

  enum class Fetch { OK, EMPTY, SLOW, ERROR }

  @Volatile private var prefs: SharedPreferences? = null
  @Volatile private var onResetCache: (() -> Unit)? = null
  @Volatile internal var clockMs: () -> Long = { System.currentTimeMillis() }

  private val records = ConcurrentHashMap<String, Record>()
  private val badUrls = ConcurrentHashMap<String, Long>()
  private val writeLock = Any()

  fun init(context: Context, onReset: (() -> Unit)? = null) {
    if (onReset != null) onResetCache = onReset
    val appCtx = context.applicationContext ?: context
    synchronized(writeLock) {
      if (prefs != null) return
      val sp = runCatching { appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }.getOrNull()
      prefs = sp
      if (sp != null) {
        loadFromPrefsLocked(sp)
      }
    }
  }

  fun setCacheResetCallback(callback: () -> Unit) {
    onResetCache = callback
  }

  fun record(source: String): Record {
    val key = normalizeKey(source)
    return if (key.isEmpty()) Record() else records[key] ?: Record()
  }

  fun recordFetch(source: String, fetch: Fetch, elapsedMs: Long) {
    val key = normalizeKey(source)
    if (key.isEmpty()) return
    val now = clockMs()
    val safeMs = elapsedMs.coerceAtLeast(0L)
    val updated =
      synchronized(writeLock) {
        val prev = records[key] ?: Record()
        val nextAvg =
          if (fetch == Fetch.ERROR) prev.avgMs
          else if (prev.avgMs <= 0L) safeMs
          else (prev.avgMs * 0.7 + safeMs * 0.3).toLong()
        val next =
          when (fetch) {
            Fetch.OK ->
              prev.copy(
                errors = 0,
                deadAt = 0L,
                avgMs = nextAvg,
                checkedAt = now,
              )
            Fetch.EMPTY,
            Fetch.SLOW,
            ->
              prev.copy(
                avgMs = nextAvg,
                checkedAt = now,
              )
            Fetch.ERROR -> {
              val errs = prev.errors + 1
              prev.copy(
                errors = errs,
                deadAt = if (errs >= CONSECUTIVE_ERROR_LIMIT) now else prev.deadAt,
                checkedAt = now,
              )
            }
          }
        records[key] = next
        persistRecordLocked(key, next)
        next
      }
    if (updated.avgMs < 0L) return
  }

  fun recordPlayback(source: String, ok: Boolean) {
    val key = normalizeKey(source)
    if (key.isEmpty()) return
    val now = clockMs()
    synchronized(writeLock) {
      val prev = records[key] ?: Record()
      val next =
        if (ok) {
          prev.copy(
            plays = prev.plays + 1,
            playFails = 0,
            errors = 0,
            deadAt = 0L,
            checkedAt = now,
          )
        } else {
          val fails = prev.playFails + 1
          prev.copy(
            playFails = fails,
            deadAt = if (fails >= CONSECUTIVE_PLAY_FAIL_LIMIT) now else prev.deadAt,
            checkedAt = now,
          )
        }
      records[key] = next
      persistRecordLocked(key, next)
    }
  }

  fun isSkippable(source: String): Boolean {
    val rec = record(source)
    if (rec.deadAt <= 0L) return false
    val elapsed = clockMs() - rec.deadAt
    return elapsed in 0L until COOLDOWN_MS
  }

  fun markBadUrl(url: String) {
    val key = url.trim()
    if (key.isEmpty()) return
    val now = clockMs()
    synchronized(badUrls) {
      pruneExpiredBadUrlsLocked(now)
      if (badUrls.size >= MAX_BAD_URLS && !badUrls.containsKey(key)) {
        val oldestKey = badUrls.entries.minByOrNull { it.value }?.key
        if (oldestKey != null) badUrls.remove(oldestKey)
      }
      badUrls[key] = now
    }
  }

  fun isBad(url: String): Boolean {
    val key = url.trim()
    if (key.isEmpty()) return false
    val markedAt = badUrls[key] ?: return false
    val now = clockMs()
    return if (now - markedAt < COOLDOWN_MS && now >= markedAt) {
      true
    } else {
      badUrls.remove(key, markedAt)
      false
    }
  }

  fun badUrlCount(): Int = badUrls.size

  fun allStatuses(): List<SourceHealthStatus> {
    val now = clockMs()
    return records.entries
      .map { (addon, rec) ->
        val coolingDown = rec.deadAt > 0L && (now - rec.deadAt) in 0L until COOLDOWN_MS
        val remaining = if (coolingDown) (COOLDOWN_MS - (now - rec.deadAt)).coerceAtLeast(0L) else 0L
        val label =
          when {
            coolingDown -> SourceHealthLabel.COOLING_DOWN
            rec.errors >= 1 || rec.playFails >= 2 -> SourceHealthLabel.FAILING
            rec.avgMs > SLOW_THRESHOLD_MS -> SourceHealthLabel.SLOW
            else -> SourceHealthLabel.HEALTHY
          }
        SourceHealthStatus(
          addon = addon,
          plays = rec.plays,
          playFails = rec.playFails,
          errors = rec.errors,
          avgMs = rec.avgMs,
          deadAt = rec.deadAt,
          checkedAt = rec.checkedAt,
          label = label,
          cooldownRemainingMs = remaining,
        )
      }
      .sortedWith(
        compareBy<SourceHealthStatus> {
          when (it.label) {
            SourceHealthLabel.HEALTHY -> 0
            SourceHealthLabel.SLOW -> 1
            SourceHealthLabel.FAILING -> 2
            SourceHealthLabel.COOLING_DOWN -> 3
          }
        }.thenByDescending { it.plays }.thenBy { it.addon.lowercase() }
      )
  }

  /**
   * Clears cooldown, error, and playback-failure flags plus the bad-URL map while preserving
   * historical [Record.plays] and [Record.avgMs] metrics.
   */
  fun clearCooldowns() {
    synchronized(writeLock) {
      records.entries.forEach { entry ->
        val rec = entry.value
        if (rec.deadAt != 0L || rec.errors != 0 || rec.playFails != 0) {
          val updated = rec.copy(deadAt = 0L, errors = 0, playFails = 0)
          records[entry.key] = updated
          persistRecordLocked(entry.key, updated)
        }
      }
    }
    synchronized(badUrls) {
      badUrls.clear()
    }
  }

  fun reset() {
    synchronized(writeLock) {
      records.clear()
      prefs?.edit()?.clear()?.apply()
    }
    synchronized(badUrls) {
      badUrls.clear()
    }
    onResetCache?.invoke()
  }

  private fun normalizeKey(raw: String): String = raw.trim()

  private fun pruneExpiredBadUrlsLocked(now: Long) {
    val it = badUrls.entries.iterator()
    while (it.hasNext()) {
      val entry = it.next()
      val age = now - entry.value
      if (age >= COOLDOWN_MS || age < 0L) {
        it.remove()
      }
    }
  }

  private fun loadFromPrefsLocked(sp: SharedPreferences) {
    runCatching {
      sp.all.forEach { (key, value) ->
        val rawJson = value as? String ?: return@forEach
        runCatching {
          val obj = JSONObject(rawJson)
          records[key] =
            Record(
              plays = obj.optInt("plays", 0),
              playFails = obj.optInt("playFails", 0),
              errors = obj.optInt("errors", 0),
              avgMs = obj.optLong("avgMs", 0L),
              deadAt = obj.optLong("deadAt", 0L),
              checkedAt = obj.optLong("checkedAt", 0L),
            )
        }
      }
    }
  }

  private fun persistRecordLocked(key: String, rec: Record) {
    val sp = prefs ?: return
    runCatching {
      val json =
        JSONObject()
          .put("plays", rec.plays)
          .put("playFails", rec.playFails)
          .put("errors", rec.errors)
          .put("avgMs", rec.avgMs)
          .put("deadAt", rec.deadAt)
          .put("checkedAt", rec.checkedAt)
          .toString()
      sp.edit().putString(key, json).apply()
    }
  }
}
