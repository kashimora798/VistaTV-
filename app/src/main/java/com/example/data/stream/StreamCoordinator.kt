package com.example.data.stream

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Source adapter descriptor consumed by [StreamCoordinator].
 * Keeps the coordinator independent of UI and ready for Phase 2/3 CloudStream, Nuvio, and torrent adapters.
 */
data class StreamSourceSpec(
  val addonKey: String,
  val isBridge: Boolean = false,
  val isCloudStream: Boolean = false,
  val fetcher: suspend () -> Flow<List<Stream>>,
  val supports: suspend () -> Boolean = { true },
  val reportedFetcher: (suspend (onStatus: (String, SourceFetchStatus) -> Unit) -> Flow<List<Stream>>)? = null,
)

/**
 * App-scoped parallel stream pipeline coordinator:
 * - 8-minute `streamCache` storing partial + complete results
 * - Joinable `liveSearches` so picker, auto-resolve, and player share 1 search
 * - Health-sorted parallel fan-out with 45s hard cap & 14s per-addon budget
 * - Early-exit `resolveBest()` with parallel top-3 `StreamProbe` verification
 * - 700ms debounced `prefetchForDetail()`
 * - `resolveFromSource()` for fast episode hopping
 *
 * Strictly free of `ui/` imports.
 */
object StreamCoordinator {
  const val STREAM_TTL_MS = 8L * 60L * 1_000L
  const val ADDON_BUDGET_MS = 14_000L
  const val CLOUDSTREAM_BUDGET_MS = 75_000L
  const val SEARCH_HARD_MS = 75_000L
  const val AUTO_GRACE_MS = 4_000L
  const val AUTO_HARD_MS = 16_000L
  const val AUTO_POLL_MS = 120L
  const val PREFETCH_DEBOUNCE_MS = 700L
  const val SAME_SOURCE_WAIT_MS = 12_000L
  const val NEXT_WARM_LEAD_MS = 60_000L
  private const val MAX_CACHE_ENTRIES = 64

  data class StreamCacheEntry(
    val list: List<Stream>,
    val timestampMs: Long,
    val complete: Boolean,
    val streamsBySource: Map<String, List<Stream>> = emptyMap(),
    val sourceStatus: Map<String, SourceFetchStatus> = emptyMap(),
  )

  private class LiveSearch(
    val key: String,
    initial: SearchSnap,
  ) {
    val flow = MutableStateFlow(initial)
    @Volatile var job: Job? = null
  }

  private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
  private val searchScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + exceptionHandler)
  private val streamCache = ConcurrentHashMap<String, StreamCacheEntry>()
  private val liveSearches = ConcurrentHashMap<String, LiveSearch>()
  private var prefetchJob: Job? = null
  private val prefetchLock = Any()

  @Volatile internal var nowMs: () -> Long = { System.currentTimeMillis() }
  @Volatile internal var elapsedMs: () -> Long = {
    runCatching { SystemClock.elapsedRealtime() }.getOrElse { System.currentTimeMillis() }
  }
  @Volatile internal var probeFn: suspend (Stream) -> Boolean = { s -> StreamProbe.ok(s) }

  init {
    SourceHealth.setCacheResetCallback { clearCache() }
  }

  /**
   * Executes a suspending call while strictly re-throwing [CancellationException].
   * Never swallows structured concurrency cancellation.
   */
  suspend inline fun <T> softCall(crossinline block: suspend () -> T): T? =
    try {
      block()
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Throwable) {
      null
    }

  fun cacheKey(
    type: String,
    id: String,
    episode: Int?,
    addonCount: Int,
    bridgeSourceCount: Int,
    csInstalledCount: Int = 0,
  ): String = "${type.trim().lowercase()}|${id.trim()}|${episode ?: ""}|$addonCount|$bridgeSourceCount|$csInstalledCount"

  fun getCached(key: String): StreamCacheEntry? {
    val entry = streamCache[key] ?: return null
    val age = nowMs() - entry.timestampMs
    if (age !in 0L until STREAM_TTL_MS) {
      streamCache.remove(key, entry)
      return null
    }
    return entry
  }

  fun clearCache() {
    streamCache.clear()
    StreamRank.clearCache()
  }

  fun cancelPrefetch() {
    synchronized(prefetchLock) {
      prefetchJob?.cancel()
      prefetchJob = null
    }
  }

  /**
   * Starts (or joins an existing) parallel search for [key], returning a hot [StateFlow]
   * of ranked, deduplicated [SearchSnap] snapshots.
   */
  fun search(
    key: String,
    sources: List<StreamSourceSpec>,
    opts: RankOpts = RankOpts(),
    forceRefresh: Boolean = false,
  ): StateFlow<SearchSnap> {
    if (forceRefresh) {
      streamCache.remove(key)
    } else {
      val cached = getCached(key)
      if (cached != null && cached.complete) {
        val groupedFallback =
          cached.streamsBySource.ifEmpty {
            cached.list.groupBy { it.addon.ifBlank { "Stream" } }
          }
        val statusFallback =
          cached.sourceStatus.ifEmpty {
            groupedFallback.mapValues { (_, list) -> SourceFetchStatus.Ok(list.size) }
          }
        return MutableStateFlow(
          SearchSnap(
            streams = StreamRank.rank(cached.list, opts),
            done = true,
            streamsBySource = groupedFallback,
            sourceStatus = statusFallback,
          )
        ).asStateFlow()
      }
      liveSearches[key]?.let { return it.flow.asStateFlow() }
    }

    val cachedPartial = if (!forceRefresh) getCached(key) else null
    val seed = cachedPartial?.list.orEmpty()
    val seedBySource = cachedPartial?.streamsBySource ?: seed.groupBy { it.addon.ifBlank { "Stream" } }
    val seedStatus = LinkedHashMap<String, SourceFetchStatus>()
    cachedPartial?.sourceStatus?.forEach { (k, v) -> seedStatus[k] = v }
    sources.forEach { spec ->
      if (spec.reportedFetcher == null && !seedStatus.containsKey(spec.addonKey)) {
        seedStatus[spec.addonKey] = SourceFetchStatus.Loading
      }
    }
    val created =
      LiveSearch(
        key = key,
        initial =
          SearchSnap(
            streams = StreamRank.rank(seed, opts),
            done = sources.isEmpty(),
            streamsBySource = seedBySource,
            sourceStatus = seedStatus,
          ),
      )
    val existing = liveSearches.putIfAbsent(key, created)
    if (existing != null && !forceRefresh) {
      return existing.flow.asStateFlow()
    }
    val active = if (existing != null && forceRefresh) {
      liveSearches[key] = created
      existing.job?.cancel()
      created
    } else {
      created
    }

    if (sources.isEmpty()) {
      liveSearches.remove(key, active)
      return active.flow.asStateFlow()
    }

    active.job =
      searchScope.launch {
        runSearch(
          key = key,
          live = active,
          seed = seed,
          sources = sources,
          opts = opts,
        )
      }
    return active.flow.asStateFlow()
  }

  fun warmStreams(
    key: String,
    sources: List<StreamSourceSpec>,
    opts: RankOpts = RankOpts(),
  ) {
    if (sources.isEmpty()) return
    val cached = getCached(key)
    if (cached != null && cached.complete) return
    search(key = key, sources = sources, opts = opts, forceRefresh = false)
  }

  /**
   * Cancels any pending prefetch job, waits [PREFETCH_DEBOUNCE_MS] (700 ms), then warms streams
   * so scrolling quickly past cards creates zero network requests.
   */
  fun prefetchForDetail(
    key: String,
    sources: List<StreamSourceSpec>,
    opts: RankOpts = RankOpts(),
  ) {
    synchronized(prefetchLock) {
      prefetchJob?.cancel()
      prefetchJob =
        searchScope.launch {
          delay(PREFETCH_DEBOUNCE_MS)
          warmStreams(key = key, sources = sources, opts = opts)
        }
    }
  }

  private suspend fun runSearch(
    key: String,
    live: LiveSearch,
    seed: List<Stream>,
    sources: List<StreamSourceSpec>,
    opts: RankOpts,
  ) {
    val mutex = Mutex()
    val cloudSourceKeys = sources.filter { it.isCloudStream }.map { it.addonKey }.toSet()
    fun isCloudStreamKey(srcKey: String): Boolean =
      srcKey in cloudSourceKeys || srcKey.startsWith(com.example.cs.CsResolver.ADDON_PREFIX)

    val deduped = LinkedHashMap<String, Stream>()
    val streamsBySource = LinkedHashMap<String, LinkedHashMap<String, Stream>>()
    val rawCloudStreamsBySource = LinkedHashMap<String, MutableList<Stream>>()
    val sourceStatus = LinkedHashMap<String, SourceFetchStatus>()

    seed.forEach { s ->
      val srcKey = s.addon.ifBlank { "Stream" }
      if (isCloudStreamKey(srcKey)) {
        if (s.url.isNotBlank()) {
          rawCloudStreamsBySource.getOrPut(srcKey) { mutableListOf() }.add(s)
        }
      } else {
        val dedupeKey = StreamRank.dedupeKey(s.url)
        val existingGlobal = deduped[dedupeKey]
        if (existingGlobal == null || StreamRank.richnessScore(s) > StreamRank.richnessScore(existingGlobal)) {
          deduped[dedupeKey] = s
        }
        val bucket = streamsBySource.getOrPut(srcKey) { LinkedHashMap() }
        val existingInBucket = bucket[dedupeKey]
        if (existingInBucket == null || StreamRank.richnessScore(s) > StreamRank.richnessScore(existingInBucket)) {
          bucket[dedupeKey] = s
        }
      }
    }
    live.flow.value.sourceStatus.forEach { (k, v) -> sourceStatus[k] = v }
    sources.forEach { spec ->
      if (spec.reportedFetcher == null) {
        sourceStatus.putIfAbsent(spec.addonKey, SourceFetchStatus.Loading)
      }
    }
    var completedNormally = false

    fun streamCountLocked(srcKey: String): Int =
      if (isCloudStreamKey(srcKey)) rawCloudStreamsBySource[srcKey]?.size ?: 0
      else streamsBySource[srcKey]?.size ?: 0

    fun snapshotLocked(done: Boolean): SearchSnap {
      val stremioRanked = StreamRank.rank(deduped.values.toList(), opts)
      val rawCloudAll = rawCloudStreamsBySource.values.flatten()
      val bySourceCopy = LinkedHashMap<String, List<Stream>>(streamsBySource.size + rawCloudStreamsBySource.size)
      streamsBySource.forEach { (k, map) ->
        bySourceCopy[k] = map.values.toList()
      }
      rawCloudStreamsBySource.forEach { (k, list) ->
        bySourceCopy[k] = list.toList()
      }
      val statusCopy = LinkedHashMap<String, SourceFetchStatus>(sourceStatus)
      return SearchSnap(
        streams = stremioRanked + rawCloudAll,
        done = done,
        streamsBySource = bySourceCopy,
        sourceStatus = statusCopy,
      )
    }

    suspend fun publishLocked(done: Boolean) {
      val snap = snapshotLocked(done)
      putCache(
        key,
        StreamCacheEntry(
          list = snap.streams,
          timestampMs = nowMs(),
          complete = done && completedNormally,
          streamsBySource = snap.streamsBySource,
          sourceStatus = snap.sourceStatus,
        ),
      )
      live.flow.value = snap
    }

    suspend fun updateStatus(sourceKey: String, status: SourceFetchStatus) {
      val cleanKey = sourceKey.trim().ifBlank { return }
      mutex.withLock {
        if (live.flow.value.done) return
        val existingCount = streamCountLocked(cleanKey)
        if (existingCount > 0 && (status is SourceFetchStatus.Empty || status is SourceFetchStatus.Error || status is SourceFetchStatus.Loading)) {
          sourceStatus[cleanKey] = SourceFetchStatus.Ok(existingCount)
          return
        }
        val prev = sourceStatus[cleanKey]
        if (prev == status) return
        sourceStatus[cleanKey] = status
        publishLocked(done = false)
      }
    }

    suspend fun push(fallbackSourceKey: String, more: List<Stream>) {
      if (more.isEmpty()) return
      mutex.withLock {
        var changed = false
        for (s in more) {
          if (s.url.isBlank()) continue
          val srcKey = s.addon.ifBlank { fallbackSourceKey }
          if (isCloudStreamKey(srcKey) || isCloudStreamKey(fallbackSourceKey)) {
            val rawBucket = rawCloudStreamsBySource.getOrPut(srcKey) { mutableListOf() }
            rawBucket.add(s)
            changed = true
            sourceStatus[srcKey] = SourceFetchStatus.Ok(rawBucket.size)
          } else {
            val dedupeKey = StreamRank.dedupeKey(s.url)
            val bucket = streamsBySource.getOrPut(srcKey) { LinkedHashMap() }
            val existingInBucket = bucket[dedupeKey]
            if (existingInBucket == null || StreamRank.richnessScore(s) > StreamRank.richnessScore(existingInBucket)) {
              bucket[dedupeKey] = s
              changed = true
            }
            val existingGlobal = deduped[dedupeKey]
            if (existingGlobal == null || StreamRank.richnessScore(s) > StreamRank.richnessScore(existingGlobal)) {
              deduped[dedupeKey] = s
              changed = true
            }
            sourceStatus[srcKey] = SourceFetchStatus.Ok(bucket.size)
          }
        }
        if (!changed) return
        publishLocked(done = false)
      }
    }

    val sortedSources =
      sources.sortedWith(
        compareByDescending<StreamSourceSpec> { minOf(SourceHealth.record(it.addonKey).plays, 5) }
          .thenBy { SourceHealth.record(it.addonKey).avgMs.takeIf { ms -> ms > 0L } ?: Long.MAX_VALUE }
      )

    try {
      val finished =
        withTimeoutOrNull(SEARCH_HARD_MS) {
          coroutineScope {
            sortedSources.map { spec ->
              launch(Dispatchers.IO) {
                val capable = softCall { spec.supports() } ?: false
                if (!capable) {
                  if (spec.reportedFetcher == null) {
                    mutex.withLock {
                      sourceStatus.remove(spec.addonKey)
                      publishLocked(done = false)
                    }
                  }
                  return@launch
                }
                val t0 = elapsedMs()
                var emittedAny = false
                var reportedError: String? = null
                val budgetMs =
                  when {
                    spec.isCloudStream -> CLOUDSTREAM_BUDGET_MS
                    spec.isBridge -> SEARCH_HARD_MS
                    else -> ADDON_BUDGET_MS
                  }
                val ok =
                  withTimeoutOrNull(budgetMs) {
                    val flow =
                      if (spec.reportedFetcher != null) {
                        softCall {
                          spec.reportedFetcher.invoke { srcKey, status ->
                            searchScope.launch { updateStatus(srcKey, status) }
                          }
                        }
                      } else {
                        softCall { spec.fetcher() }
                      } ?: return@withTimeoutOrNull false
                    try {
                      flow.collect { batch ->
                        if (batch.isNotEmpty()) {
                          emittedAny = true
                          push(spec.addonKey, batch)
                        }
                      }
                      true
                    } catch (ce: CancellationException) {
                      throw ce
                    } catch (t: Throwable) {
                      reportedError = t.message?.take(60)?.ifBlank { t.javaClass.simpleName } ?: t.javaClass.simpleName
                      false
                    }
                  }
                val dt = (elapsedMs() - t0).coerceAtLeast(0L)
                val outcome =
                  when {
                    ok == null -> SourceHealth.Fetch.SLOW
                    !ok -> SourceHealth.Fetch.ERROR
                    emittedAny -> SourceHealth.Fetch.OK
                    else -> SourceHealth.Fetch.EMPTY
                  }
                SourceHealth.recordFetch(spec.addonKey, outcome, dt)
                if (spec.reportedFetcher == null) {
                  val dtSec = String.format(java.util.Locale.ROOT, "%.1fs", dt / 1000.0)
                  val finalStatus =
                    when {
                      ok == null -> SourceFetchStatus.Error("request timeout ($dtSec, source=${spec.addonKey})")
                      !ok -> SourceFetchStatus.Error(reportedError ?: "request failed ($dtSec, source=${spec.addonKey})")
                      emittedAny -> {
                        val cnt = mutex.withLock { streamCountLocked(spec.addonKey) }
                        if (cnt > 0) SourceFetchStatus.Ok(cnt) else SourceFetchStatus.Empty("no streams ($dtSec)")
                      }
                      else -> SourceFetchStatus.Empty("no streams ($dtSec)")
                    }
                  updateStatus(spec.addonKey, finalStatus)
                }
              }
            }.forEach { it.join() }
          }
          true
        }
      completedNormally = finished == true
    } finally {
      liveSearches.remove(key, live)
      mutex.withLock {
        val keysToFinalize = sourceStatus.entries.filter { it.value is SourceFetchStatus.Loading }.map { it.key }
        keysToFinalize.forEach { k ->
          val cnt = streamCountLocked(k)
          sourceStatus[k] =
            if (cnt > 0) SourceFetchStatus.Ok(cnt)
            else SourceFetchStatus.Error("search hard cap timeout (${SEARCH_HARD_MS / 1000L}s, source=$k)")
        }
        val finalSnap = snapshotLocked(done = true)
        putCache(
          key,
          StreamCacheEntry(
            list = finalSnap.streams,
            timestampMs = nowMs(),
            complete = completedNormally,
            streamsBySource = finalSnap.streamsBySource,
            sourceStatus = finalSnap.sourceStatus,
          ),
        )
        live.flow.value = finalSnap
      }
    }
  }

  /**
   * Auto-resolve loop: polls every 120 ms, exits early when a `StreamRank.isGood()` candidate
   * arrives, otherwise waits up to 4 s grace after the first candidate (16 s hard cap).
   * Probes top 3 candidates in parallel; falls back to best untried direct link if all fail.
   */
  suspend fun resolveBest(
    key: String,
    sources: List<StreamSourceSpec>,
    opts: RankOpts = RankOpts(),
    alreadyTried: Set<String> = emptySet(),
  ): Pair<Stream, List<Stream>>? = coroutineScope {
    val flow = search(key = key, sources = sources, opts = opts)
    val tried = HashSet<String>(alreadyTried)
    val startedAt = elapsedMs()
    var firstAt = -1L
    var lastDirectFallback: Stream? = null

    while (tried.size < 12) {
      val snap = flow.value
      val candidates =
        snap.streams.filter { s ->
          !s.external &&
            s.url !in tried &&
            !SourceHealth.isBad(s.url) &&
            !StreamRank.info(s).cam &&
            (!s.torrent || opts.autoTorrents)
        }
      val direct = candidates.filter { !it.torrent }
      val pool = if (direct.isNotEmpty()) direct else candidates
      val top = pool.firstOrNull()
      if (top != null && lastDirectFallback == null && !top.torrent) {
        lastDirectFallback = top
      }
      val now = elapsedMs()
      val elapsed = now - startedAt
      if (top != null && firstAt < 0L) {
        firstAt = elapsed
      }

      val ready =
        (top != null && StreamRank.isGood(top, opts)) ||
          (firstAt >= 0L && elapsed - firstAt >= AUTO_GRACE_MS) ||
          (top == null && tried.isNotEmpty() && snap.done) ||
          snap.done ||
          elapsed >= AUTO_HARD_MS

      if (ready && pool.isNotEmpty()) {
        val batch = pool.take(3)
        val probeResults =
          batch.map { candidate ->
            async(Dispatchers.IO) { candidate to (softCall { probeFn(candidate) } ?: false) }
          }.awaitAll()
        val winner = probeResults.firstOrNull { it.second }?.first
        if (winner != null) {
          return@coroutineScope winner to snap.streams
        }
        batch.forEach { tried.add(it.url) }
        if (snap.done || elapsed >= AUTO_HARD_MS) {
          val fallback = direct.firstOrNull() ?: lastDirectFallback
          return@coroutineScope fallback?.let { it to snap.streams }
        }
      } else if (snap.done && pool.isEmpty()) {
        val fallback = lastDirectFallback
        return@coroutineScope fallback?.let { it to snap.streams }
      } else if (elapsed >= AUTO_HARD_MS) {
        val fallback = direct.firstOrNull() ?: lastDirectFallback
        return@coroutineScope fallback?.let { it to snap.streams }
      }

      delay(AUTO_POLL_MS)
    }

    val finalSnap = flow.value
    val fallback =
      finalSnap.streams.firstOrNull { !it.external && !it.torrent && !SourceHealth.isBad(it.url) }
        ?: lastDirectFallback
    fallback?.let { it to finalSnap.streams }
  }

  /**
   * Episode-hopping helper: queries the currently working addon/source first with a 12s timeout
   * before falling back to full parallel fan-out.
   */
  suspend fun resolveFromSource(
    preferredAddon: String?,
    key: String,
    sources: List<StreamSourceSpec>,
    opts: RankOpts = RankOpts(),
  ): Pair<Stream, List<Stream>>? {
    val cleanPref = preferredAddon?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanPref != null) {
      val match = sources.firstOrNull { it.addonKey.equals(cleanPref, ignoreCase = true) }
      if (match != null) {
        val t0 = elapsedMs()
        val collected = mutableListOf<Stream>()
        val ok =
          withTimeoutOrNull(SAME_SOURCE_WAIT_MS) {
            if (softCall { match.supports() } != true) return@withTimeoutOrNull false
            val flow = softCall { match.fetcher() } ?: return@withTimeoutOrNull false
            flow.collect { batch ->
              collected.addAll(batch)
            }
            true
          }
        val dt = (elapsedMs() - t0).coerceAtLeast(0L)
        if (ok == true && collected.isNotEmpty()) {
          val ranked = StreamRank.rank(collected.distinctBy { StreamRank.hashOf(it.url) ?: it.url }, opts)
          val playable = ranked.firstOrNull { !it.external && !it.torrent && !SourceHealth.isBad(it.url) }
          if (playable != null) {
            SourceHealth.recordFetch(match.addonKey, SourceHealth.Fetch.OK, dt)
            return playable to ranked
          }
        }
        SourceHealth.recordFetch(
          match.addonKey,
          if (ok == null) SourceHealth.Fetch.SLOW else SourceHealth.Fetch.EMPTY,
          dt,
        )
      }
    }
    return resolveBest(key = key, sources = sources, opts = opts)
  }

  private fun putCache(key: String, entry: StreamCacheEntry) {
    if (streamCache.size >= MAX_CACHE_ENTRIES && !streamCache.containsKey(key)) {
      val oldestKey = streamCache.entries.minByOrNull { it.value.timestampMs }?.key
      if (oldestKey != null) streamCache.remove(oldestKey)
    }
    streamCache[key] = entry
  }
}
