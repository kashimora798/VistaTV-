package com.example.cs

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import com.example.data.addon.AddonDiagnosticsStore
import com.example.data.stream.SourceFetchStatus
import com.example.data.stream.SourceHealth
import com.example.data.stream.Stream
import com.example.data.stream.SubtitleTrack
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.utils.DrmExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLHandshakeException
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

data class CsQuery(
    val name: String,
    val year: Int?,
    val kind: String, // "movie" | "series" | "anime"
    val season: Int,
    val episode: Int,
    val isAnime: Boolean = false,
)

object CsResolver {
    const val ADDON_PREFIX = "CloudStream · "
    const val DIAG_TAG = "CsDiag"

    private val MOVIE = setOf("Movie", "Cartoon", "Documentary", "Others")
    private val SERIES = setOf("TvSeries", "Cartoon", "Anime", "OVA", "AsianDrama", "Documentary", "Others")
    private val ANIME = setOf("Anime", "OVA", "AnimeMovie")

    const val SEARCH_MS = 18_000L
    const val META_SEARCH_MS = 25_000L
    const val LOAD_MS = 22_000L
    const val LINKS_MS = 35_000L
    const val META_LINKS_MS = 45_000L
    private const val MATCH_THRESHOLD = 0.72
    private const val FALLBACK_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

    private val SEASON_EP_REGEX = Regex(":(\\d+):(\\d+)$")
    private val PAREN_BRACKET_REGEX = Regex("\\([^)]*\\)|\\[[^]]*\\]")
    private val TRAILING_YEAR_REGEX = Regex("\\s*[\\(\\[]?(?:19|20)\\d{2}[\\)\\]]?$")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val PART_ROMAN_I_REGEX = Regex("\\b(part|vol|volume|chapter|book|season|episode)\\s+i\\b")

    private val NUMBER_TOKEN_MAP =
        mapOf(
            "one" to "1",
            "two" to "2",
            "ii" to "2",
            "three" to "3",
            "iii" to "3",
            "four" to "4",
            "iv" to "4",
            "five" to "5",
            "v" to "5",
            "six" to "6",
            "vi" to "6",
            "seven" to "7",
            "vii" to "7",
            "eight" to "8",
            "viii" to "8",
            "nine" to "9",
            "ix" to "9",
            "ten" to "10",
            "x" to "10",
        )

    private data class ProviderOutcome(
        val streams: List<Stream>,
        val errorReason: String? = null,
        val emptyReason: String? = null,
        val isError: Boolean = false,
        val partialTimeout: Boolean = false,
    )

    fun healthKey(apiName: String): String = "$ADDON_PREFIX$apiName"

    fun cleanQueryTitle(raw: String): String =
        raw
            .replace(PAREN_BRACKET_REGEX, " ")
            .replace(TRAILING_YEAR_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    fun seasonEpisodeOf(videoId: String): Pair<Int, Int>? {
        val m = SEASON_EP_REGEX.find(videoId.trim()) ?: return null
        val season = m.groupValues[1].toIntOrNull() ?: return null
        val episode = m.groupValues[2].toIntOrNull() ?: return null
        val lower = videoId.trim().lowercase(Locale.ROOT)
        return if (lower.startsWith("kitsu:") || lower.startsWith("mal:") || lower.startsWith("anilist:")) {
            1 to episode
        } else {
            season to episode
        }
    }

    fun isAnimeOnly(api: MainAPI): Boolean {
        if (api.supportedTypes.isNotEmpty() && api.supportedTypes.all { it.name in ANIME }) {
            return true
        }
        val lowerName = api.name.trim().lowercase(Locale.ROOT)
        return lowerName.endsWith("-anime") || lowerName.endsWith(" anime")
    }

    fun isMetaProvider(api: MainAPI): Boolean {
        val clean = api.mainUrl.trim()
        return clean.isEmpty() ||
            clean.equals("NONE", ignoreCase = true) ||
            clean.equals("null", ignoreCase = true) ||
            clean.equals("about:blank", ignoreCase = true) ||
            api.name.equals("StreamPlay", ignoreCase = true)
    }

    fun faviconUrlFor(mainUrl: String): String? {
        val clean = mainUrl.trim()
        if (clean.isEmpty() || clean.equals("NONE", ignoreCase = true) || clean.equals("null", ignoreCase = true)) {
            return null
        }
        val withScheme =
            if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
                clean
            } else {
                "https://$clean"
            }
        val host = runCatching { Uri.parse(withScheme).host?.takeIf { it.isNotBlank() && !it.equals("NONE", true) } }.getOrNull()
            ?: return null
        return "https://$host/favicon.ico"
    }

    fun resolveIconUrl(api: MainAPI, iconByKey: Map<String, String>): String? {
        val nameKey = api.name.trim().lowercase(Locale.ROOT)
        val healthLower = healthKey(api.name).lowercase(Locale.ROOT)
        val pluginInternal = api.sourcePlugin?.substringBefore('@')?.trim()?.lowercase(Locale.ROOT)
        return iconByKey[nameKey]?.takeIf { it.isNotBlank() }
            ?: iconByKey[healthLower]?.takeIf { it.isNotBlank() }
            ?: pluginInternal?.let { iconByKey[it]?.takeIf { url -> url.isNotBlank() } }
            ?: faviconUrlFor(api.mainUrl)
    }

    fun matchesKind(api: MainAPI, kind: String, isAnimeTitle: Boolean = false): Boolean {
        val normKind = kind.trim().lowercase(Locale.ROOT)
        val treatAsAnime = isAnimeTitle || normKind == "anime"
        if (normKind == "movie" && !treatAsAnime && isAnimeOnly(api)) {
            return false
        }
        // Treat empty supportedTypes as matching movies & series instead of silently dropping the plugin.
        if (api.supportedTypes.isEmpty()) {
            return normKind == "movie" || normKind == "series"
        }
        val wanted =
            when {
                treatAsAnime -> if (normKind == "movie") MOVIE + ANIME else ANIME
                normKind == "movie" -> MOVIE
                else -> SERIES
            }
        return api.supportedTypes.any { it.name in wanted }
    }

    fun matchingApis(host: CsHost, kind: String, isAnimeTitle: Boolean = false): List<MainAPI> =
        host.apis()
            .filter { api -> matchesKind(api, kind, isAnimeTitle) }
            .sortedWith(
                compareByDescending<MainAPI> { minOf(SourceHealth.record(healthKey(it.name)).plays, 5) }
                    .thenBy {
                        SourceHealth.record(healthKey(it.name)).avgMs.takeIf { ms -> ms > 0L }
                            ?: Long.MAX_VALUE
                    }
            )

    fun streams(
        host: CsHost,
        q: CsQuery,
        onStatus: ((String, SourceFetchStatus) -> Unit)? = null,
        iconByKey: Map<String, String> = emptyMap(),
    ): Flow<List<Stream>> = channelFlow {
        val cleanQuery = q.copy(name = cleanQueryTitle(q.name))
        if (cleanQuery.name.isBlank()) return@channelFlow
        withContext(Dispatchers.IO) { host.ensureLoaded() }

        val installed = host.installed()
        val allApis = host.apis()
        Log.d(
            DIAG_TAG,
            "resolve start: query='${cleanQuery.name}' year=${cleanQuery.year} kind=${cleanQuery.kind} " +
                "isAnime=${cleanQuery.isAnime} S${cleanQuery.season}E${cleanQuery.episode} installedCount=${installed.size} " +
                "loadedProvidersCount=${allApis.size} installed=${installed.map { it.internalName }} " +
                "loaded=${allApis.map { "${it.name}(host=${hostLabel(it.mainUrl, it.name)})${it.supportedTypes.map { t -> t.name }}" }}"
        )

        if (installed.isNotEmpty() && allApis.isEmpty()) {
            val diag = host.diagnoseZeroProviders()
            Log.w(DIAG_TAG, "0 providers loaded despite ${installed.size} .cs3 files: $diag")
            installed.forEach { inst ->
                onStatus?.invoke(healthKey(inst.internalName), SourceFetchStatus.Error(diag))
            }
            return@channelFlow
        }

        val matching = matchingApis(host, cleanQuery.kind, cleanQuery.isAnime)
        val skipped = allApis.filterNot { it in matching }
        if (skipped.isNotEmpty()) {
            Log.d(
                DIAG_TAG,
                "skipped non-matching providers for kind=${cleanQuery.kind} isAnime=${cleanQuery.isAnime}: " +
                    "${skipped.map { "${it.name}${it.supportedTypes.map { t -> t.name }}" }}"
            )
        }
        if (matching.isEmpty()) {
            Log.d(DIAG_TAG, "no providers match kind=${cleanQuery.kind}")
            return@channelFlow
        }

        matching.forEach { api ->
            onStatus?.invoke(healthKey(api.name), SourceFetchStatus.Loading)
        }

        val semaphore = Semaphore(8)
        coroutineScope {
            matching.forEach { api ->
                launch(Dispatchers.IO) {
                    semaphore.withPermit {
                        val key = healthKey(api.name)
                        val hostStr = hostLabel(api.mainUrl, api.name)
                        val logoUrl = resolveIconUrl(api, iconByKey)
                        val t0 = SystemClock.elapsedRealtime()
                        val liveCount = AtomicInteger(0)
                        val outcome =
                            try {
                                resolveProvider(api, cleanQuery, hostStr, logoUrl) { stream ->
                                    val count = liveCount.incrementAndGet()
                                    onStatus?.invoke(key, SourceFetchStatus.Ok(count))
                                    trySend(listOf(stream))
                                }
                            } catch (ce: CancellationException) {
                                // Keep any links already emitted before outer cancellation.
                                val emitted = liveCount.get()
                                if (emitted > 0) {
                                    Log.w(
                                        DIAG_TAG,
                                        "[${api.name}] cancelled after emitting $emitted live links (host=$hostStr)"
                                    )
                                    onStatus?.invoke(key, SourceFetchStatus.Ok(emitted))
                                }
                                throw ce
                            } catch (t: Throwable) {
                                val dtSec = fmtSec(SystemClock.elapsedRealtime() - t0)
                                val reason = "error ($dtSec, host=$hostStr, ${shortErrorReason(t)})"
                                Log.w(DIAG_TAG, "[${api.name}] unhandled: $reason", t)
                                if (liveCount.get() > 0) {
                                    ProviderOutcome(streams = emptyList(), partialTimeout = true)
                                } else {
                                    ProviderOutcome(streams = emptyList(), errorReason = reason, isError = true)
                                }
                            }
                        val dt = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(0L)
                        val emittedLive = liveCount.get()
                        val totalStreams = maxOf(outcome.streams.size, emittedLive)
                        val fetchOutcome =
                            when {
                                totalStreams > 0 -> SourceHealth.Fetch.OK
                                outcome.isError -> SourceHealth.Fetch.ERROR
                                dt > 25_000L -> SourceHealth.Fetch.SLOW
                                else -> SourceHealth.Fetch.EMPTY
                            }
                        SourceHealth.recordFetch(key, fetchOutcome, dt)
                        when {
                            totalStreams > 0 -> {
                                Log.d(
                                    DIAG_TAG,
                                    "[${api.name}] DONE ok=$totalStreams streams in ${fmtSec(dt)} " +
                                        "(host=$hostStr, partialTimeout=${outcome.partialTimeout})"
                                )
                                onStatus?.invoke(key, SourceFetchStatus.Ok(totalStreams))
                                if (emittedLive == 0 && outcome.streams.isNotEmpty()) {
                                    send(outcome.streams)
                                }
                            }
                            outcome.isError -> {
                                val err = outcome.errorReason ?: "error (${fmtSec(dt)}, host=$hostStr)"
                                Log.w(DIAG_TAG, "[${api.name}] DONE error='$err' in ${fmtSec(dt)}")
                                AddonDiagnosticsStore.record(api.name, err, category = "CloudStream")
                                onStatus?.invoke(key, SourceFetchStatus.Error(err))
                            }
                            else -> {
                                val reason = outcome.emptyReason ?: "empty (${fmtSec(dt)}, host=$hostStr)"
                                Log.d(DIAG_TAG, "[${api.name}] DONE empty='$reason' in ${fmtSec(dt)}")
                                AddonDiagnosticsStore.record(api.name, reason, category = "CloudStream")
                                onStatus?.invoke(key, SourceFetchStatus.Empty(reason))
                            }
                        }
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun resolveProvider(
        api: MainAPI,
        q: CsQuery,
        hostStr: String,
        sourceLogoUrl: String?,
        onLiveLink: (Stream) -> Unit,
    ): ProviderOutcome {
        val isMeta = isMetaProvider(api)
        if (api.mainUrl.isBlank()) {
            Log.d(DIAG_TAG, "[${api.name}] api.mainUrl is BLANK (isMeta=$isMeta)")
        }

        // Stage 1: search
        val searchT0 = SystemClock.elapsedRealtime()
        val searchOutcome = search(api, q, hostStr, isMeta)
        val searchDt = SystemClock.elapsedRealtime() - searchT0
        if (searchOutcome.hits.isEmpty()) {
            return if (searchOutcome.errorReason != null) {
                ProviderOutcome(emptyList(), errorReason = searchOutcome.errorReason, isError = true)
            } else {
                ProviderOutcome(
                    emptyList(),
                    emptyReason = "search empty (${fmtSec(searchDt)}, host=$hostStr, query='${q.name}')",
                )
            }
        }

        val scored =
            searchOutcome.hits
                .map { hit -> hit to scoreHit(hit, q) }
                .sortedByDescending { it.second }
        val top = scored.firstOrNull()
        val bestPair = scored.firstOrNull { it.second >= MATCH_THRESHOLD }
        val bestHit = bestPair?.first
        val bestScoreStr = "%.2f".format(Locale.ROOT, bestPair?.second ?: top?.second ?: 0.0)

        Log.d(
            DIAG_TAG,
            "[${api.name}] search ok ${searchOutcome.hits.size} hits (${fmtSec(searchDt)}, host=$hostStr); " +
                "best='${top?.first?.name}' score=$bestScoreStr year=${top?.first?.let { yearOf(it) }} threshold=$MATCH_THRESHOLD"
        )

        if (bestHit == null) {
            val bestLabel = top?.first?.name?.take(36) ?: "none"
            return ProviderOutcome(
                emptyList(),
                emptyReason = "search no match (${fmtSec(searchDt)}, host=$hostStr, best='$bestLabel' $bestScoreStr)",
            )
        }

        val hitLabel = "hit='${bestHit.name.take(36)}' $bestScoreStr"
        val searchSummary = "search ok ${searchOutcome.hits.size} hit${if (searchOutcome.hits.size == 1) "" else "s"} (${fmtSec(searchDt)})"

        // Stage 2: load (use explicit withTimeout + TimeoutCancellationException so null != timeout)
        val loadT0 = SystemClock.elapsedRealtime()
        var loadErr: Throwable? = null
        var loadTimedOut = false
        val loadResp =
            try {
                withTimeout(LOAD_MS) {
                    withContext(Dispatchers.IO) {
                        api.load(bestHit.url)
                    }
                }
            } catch (_: TimeoutCancellationException) {
                loadTimedOut = true
                null
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                loadErr = t
                null
            }
        val loadDt = SystemClock.elapsedRealtime() - loadT0

        if (loadResp == null) {
            val errCopy = loadErr
            return when {
                errCopy != null -> {
                    val reason = "$searchSummary · load error (${fmtSec(loadDt)}, host=$hostStr, $hitLabel, ${shortErrorReason(errCopy)})"
                    Log.w(DIAG_TAG, "[${api.name}] $reason", errCopy)
                    ProviderOutcome(emptyList(), errorReason = reason, isError = true)
                }
                loadTimedOut -> {
                    val reason = "$searchSummary · load timeout (${fmtSec(loadDt)}, host=$hostStr, $hitLabel)"
                    Log.w(DIAG_TAG, "[${api.name}] $reason")
                    ProviderOutcome(emptyList(), errorReason = reason, isError = true)
                }
                else -> {
                    val reason = "$searchSummary · load returned null (${fmtSec(loadDt)}, host=$hostStr, $hitLabel)"
                    Log.w(DIAG_TAG, "[${api.name}] $reason")
                    ProviderOutcome(emptyList(), emptyReason = reason)
                }
            }
        }

        val epCount =
            when (loadResp) {
                is TvSeriesLoadResponse -> loadResp.episodes.size
                is AnimeLoadResponse -> loadResp.episodes.values.sumOf { it.size }
                is MovieLoadResponse -> 1
                else -> 0
            }
        val targets: List<Pair<String, String>> =
            when (loadResp) {
                is MovieLoadResponse -> {
                    val data = loadResp.dataUrl.trim()
                    if (data.isNotEmpty()) listOf("" to data) else emptyList()
                }
                is TvSeriesLoadResponse -> {
                    val picked = pick(loadResp.episodes, q)
                    val data = picked?.data?.trim().orEmpty()
                    if (data.isNotEmpty()) listOf("" to data) else emptyList()
                }
                is AnimeLoadResponse -> {
                    loadResp.episodes.entries.mapNotNull { (status, eps) ->
                        val picked = pick(eps, q) ?: return@mapNotNull null
                        val data = picked.data.trim()
                        if (data.isEmpty()) return@mapNotNull null
                        val label = if (status.name == "None") "" else status.name
                        label to data
                    }
                }
                else -> emptyList()
            }

        Log.d(
            DIAG_TAG,
            "[${api.name}] load ok (${fmtSec(loadDt)}, host=$hostStr) -> ${loadResp.javaClass.simpleName} " +
                "episodes=$epCount targets=${targets.size}"
        )

        if (targets.isEmpty()) {
            return ProviderOutcome(
                emptyList(),
                emptyReason = "$searchSummary · load ok (${fmtSec(loadDt)}, ${loadResp.javaClass.simpleName}, 0 targets, $hitLabel)",
            )
        }

        // Stage 3: loadLinks (stream live + never discard partial links on timeout)
        val linksBudgetMs = if (isMeta) META_LINKS_MS else LINKS_MS
        val linkOutcomes =
            coroutineScope {
                targets
                    .map { (label, data) ->
                        async(Dispatchers.IO) {
                            links(
                                api = api,
                                data = data,
                                label = label,
                                hostStr = hostStr,
                                sourceLogoUrl = sourceLogoUrl,
                                hitLabel = hitLabel,
                                targetCount = targets.size,
                                budgetMs = linksBudgetMs,
                                searchSummary = searchSummary,
                                loadSummary = "load ok (${fmtSec(loadDt)}, ${targets.size} target${if (targets.size == 1) "" else "s"})",
                                onLiveLink = onLiveLink,
                            )
                        }
                    }
                    .awaitAll()
            }
        val streams = linkOutcomes.flatMap { it.streams }.distinctBy { it.url }
        if (streams.isNotEmpty()) {
            return ProviderOutcome(
                streams = streams,
                partialTimeout = linkOutcomes.any { it.partialTimeout },
            )
        }
        val firstErr = linkOutcomes.firstOrNull { it.isError }
        if (firstErr != null) {
            return ProviderOutcome(emptyList(), errorReason = firstErr.errorReason, isError = true)
        }
        return ProviderOutcome(
            emptyList(),
            emptyReason = linkOutcomes.firstNotNullOfOrNull { it.emptyReason }
                ?: "$searchSummary · loadLinks returned 0 links (host=$hostStr, $hitLabel)",
        )
    }

    private data class SearchOutcome(
        val hits: List<SearchResponse>,
        val errorReason: String? = null,
    )

    private suspend fun search(
        api: MainAPI,
        q: CsQuery,
        hostStr: String,
        isMeta: Boolean,
    ): SearchOutcome {
        val searchT0 = SystemClock.elapsedRealtime()
        val budgetMs = if (isMeta) META_SEARCH_MS else SEARCH_MS
        var lastError: Throwable? = null
        var anyTimeout = false

        suspend fun runSearchStep(stage: String, block: suspend () -> List<SearchResponse>?): List<SearchResponse>? {
            return try {
                withTimeout(budgetMs) {
                    withContext(Dispatchers.IO) {
                        block()
                    }
                }
            } catch (_: TimeoutCancellationException) {
                anyTimeout = true
                Log.w(DIAG_TAG, "[${api.name}] $stage('${q.name}') timed out after ${fmtSec(budgetMs)} (host=$hostStr)")
                null
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: NotImplementedError) {
                null
            } catch (t: Throwable) {
                lastError = t
                Log.w(DIAG_TAG, "[${api.name}] $stage('${q.name}') failed (host=$hostStr): ${shortErrorReason(t)}", t)
                null
            }
        }

        CfClearance.searchDepth.incrementAndGet()
        try {
            // 1. Primary search(query)
            val primary = runSearchStep("search") { api.search(q.name) }
            if (!primary.isNullOrEmpty()) return SearchOutcome(primary)

            // 2. Paged search(query, 1)
            val paged = runSearchStep("search(p1)") { api.search(q.name, 1)?.items }
            if (!paged.isNullOrEmpty()) return SearchOutcome(paged)

            // 3. quickSearch(query)
            val quick = runSearchStep("quickSearch") { api.quickSearch(q.name) }
            if (!quick.isNullOrEmpty()) return SearchOutcome(quick)

            val totalSec = fmtSec(SystemClock.elapsedRealtime() - searchT0)
            val errCopy = lastError
            return when {
                errCopy != null ->
                    SearchOutcome(
                        emptyList(),
                        errorReason = "search error ($totalSec, host=$hostStr, ${shortErrorReason(errCopy)})",
                    )
                anyTimeout ->
                    SearchOutcome(
                        emptyList(),
                        errorReason = "search timeout ($totalSec, host=$hostStr)",
                    )
                else -> SearchOutcome(emptyList())
            }
        } finally {
            CfClearance.searchDepth.decrementAndGet()
        }
    }

    internal fun scoreTitle(wantedTitle: String, candidateTitle: String): Double {
        val want = norm(wantedTitle)
        val got = norm(candidateTitle)
        if (want.isEmpty() || got.isEmpty()) return 0.0
        return when {
            got == want -> 1.0
            got.startsWith(want) || want.startsWith(got) -> 0.85
            else -> {
                val wantWords = want.split(' ').filter { it.isNotEmpty() }.toSet()
                val gotWords = got.split(' ').filter { it.isNotEmpty() }.toSet()
                val union = (wantWords + gotWords).size
                if (union == 0) 0.0 else wantWords.intersect(gotWords).size.toDouble() / union.toDouble()
            }
        }
    }

    private fun scoreHit(hit: SearchResponse, q: CsQuery): Double {
        var score = scoreTitle(q.name, hit.name)
        if (q.kind.equals("movie", ignoreCase = true) && q.year != null) {
            val hitYear = yearOf(hit)
            if (hitYear != null) {
                val diff = abs(hitYear - q.year)
                if (diff == 0) score += 0.05
                else if (diff > 1) score -= 0.3
            }
        }
        return score
    }

    private fun yearOf(hit: SearchResponse): Int? =
        when (hit) {
            is MovieSearchResponse -> hit.year
            is TvSeriesSearchResponse -> hit.year
            is AnimeSearchResponse -> hit.year
            else -> null
        }

    internal fun norm(s: String): String {
        val base =
            s.replace(PAREN_BRACKET_REGEX, " ")
                .replace(NON_ALNUM_REGEX, " ")
                .replace(WHITESPACE_REGEX, " ")
                .trim()
                .lowercase(Locale.ROOT)
        if (base.isEmpty()) return ""
        val withPartI = PART_ROMAN_I_REGEX.replace(base) { "${it.groupValues[1]} 1" }
        return withPartI
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { token -> NUMBER_TOKEN_MAP[token] ?: token }
    }

    private fun pick(eps: List<Episode>, q: CsQuery): Episode? {
        if (eps.isEmpty()) return null
        if (q.kind.equals("movie", ignoreCase = true)) return eps.firstOrNull()

        eps.forEachIndexed { i, e ->
            val eSeason = e.season ?: 1
            val eEpisode = e.episode ?: (i + 1)
            if (eSeason == q.season && eEpisode == q.episode) return e
        }
        eps.forEachIndexed { i, e ->
            val eEpisode = e.episode ?: (i + 1)
            if (eEpisode == q.episode && (q.season <= 1 || e.season == null)) return e
        }
        return null
    }

    private suspend fun links(
        api: MainAPI,
        data: String,
        label: String,
        hostStr: String,
        sourceLogoUrl: String?,
        hitLabel: String,
        targetCount: Int,
        budgetMs: Long,
        searchSummary: String,
        loadSummary: String,
        onLiveLink: (Stream) -> Unit,
    ): ProviderOutcome {
        val collectedLinks = Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val collectedSubs = Collections.synchronizedList(mutableListOf<SubtitleFile>())
        val liveEmittedCount = AtomicInteger(0)
        val addonName = healthKey(api.name)
        val linksT0 = SystemClock.elapsedRealtime()
        var linksErr: Throwable? = null

        fun snapshotSubs(): List<SubtitleTrack> =
            synchronized(collectedSubs) { collectedSubs.toList() }
                .mapNotNull { sf ->
                    val url = sf.url.trim()
                    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                        return@mapNotNull null
                    }
                    SubtitleTrack(
                        url = url,
                        lang = sf.lang.trim().ifBlank { "und" },
                        label = sf.lang.trim(),
                    )
                }
                .distinctBy { it.url }

        fun mapExtractorLink(el: ExtractorLink, subs: List<SubtitleTrack>): Stream? {
            if (el is DrmExtractorLink) return null
            val url = el.url.trim()
            val isMagnet = url.startsWith("magnet:", ignoreCase = true)
            val isHttp = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
            if (!isMagnet && !isHttp) return null

            val isHls =
                el.type == ExtractorLinkType.M3U8 ||
                    url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
            val quality = if (el.quality in 144..4320) el.quality else 0
            val titleParts =
                buildList {
                    if (label.isNotBlank()) add(label)
                    if (quality in 144..4320) add("${quality}p")
                    if (isHls) add("HLS")
                }

            return Stream(
                addon = addonName,
                name = el.name.ifBlank { api.name },
                title = titleParts.joinToString(" • "),
                url = url,
                headers = if (isHttp) headersFor(el) else emptyMap(),
                external = false,
                subtitles = subs,
                quality = quality,
                torrent = isMagnet,
                sourceLogoUrl = sourceLogoUrl,
            )
        }

        val completed =
            withTimeoutOrNull(budgetMs) {
                withContext(Dispatchers.IO) {
                    try {
                        api.loadLinks(
                            data = data,
                            isCasting = false,
                            subtitleCallback = { sub -> collectedSubs.add(sub) },
                            callback = { el ->
                                collectedLinks.add(el)
                                val stream = mapExtractorLink(el, snapshotSubs())
                                if (stream != null) {
                                    val idx = liveEmittedCount.incrementAndGet()
                                    Log.d(
                                        DIAG_TAG,
                                        "[${api.name}] live link #$idx: ${stream.name} ${stream.title}"
                                    )
                                    onLiveLink(stream)
                                }
                            },
                        )
                        true
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        linksErr = t
                        Log.w(DIAG_TAG, "[${api.name}] loadLinks() failed (host=$hostStr): ${shortErrorReason(t)}", t)
                        false
                    }
                }
            }

        val dtSec = fmtSec(SystemClock.elapsedRealtime() - linksT0)
        val subs = snapshotSubs()
        val linkSnapshot = synchronized(collectedLinks) { collectedLinks.toList() }
        var drmCount = 0
        var invalidUrlCount = 0
        val mapped =
            linkSnapshot.mapNotNull { el ->
                if (el is DrmExtractorLink) {
                    drmCount++
                    return@mapNotNull null
                }
                val mappedOne = mapExtractorLink(el, subs)
                if (mappedOne == null) invalidUrlCount++
                mappedOne
            }
        val dropSummary =
            buildList {
                if (drmCount > 0) add("drm=$drmCount")
                if (invalidUrlCount > 0) add("invalidUrl=$invalidUrlCount")
            }.joinToString(", ")
        val countsNote =
            if (dropSummary.isNotEmpty()) "raw=${linkSnapshot.size}, $dropSummary, playable=${mapped.size}"
            else "raw=${linkSnapshot.size}, playable=${mapped.size}"

        Log.d(
            DIAG_TAG,
            "[${api.name}] loadLinks() $countsNote subs=${subs.size} " +
                "dt=$dtSec host=$hostStr timedOut=${completed == null} err=${linksErr?.let { shortErrorReason(it) }}"
        )

        val errCopy = linksErr
        return when {
            mapped.isNotEmpty() ->
                ProviderOutcome(
                    streams = mapped,
                    partialTimeout = (completed == null),
                )
            completed == null ->
                ProviderOutcome(
                    emptyList(),
                    errorReason = "$searchSummary · $loadSummary · loadLinks timeout ($dtSec, host=$hostStr, $countsNote, targets=$targetCount, $hitLabel)",
                    isError = true,
                )
            errCopy != null ->
                ProviderOutcome(
                    emptyList(),
                    errorReason = "$searchSummary · $loadSummary · loadLinks error ($dtSec, host=$hostStr, $countsNote, ${shortErrorReason(errCopy)})",
                    isError = true,
                )
            else ->
                ProviderOutcome(
                    emptyList(),
                    emptyReason = "$searchSummary · $loadSummary · loadLinks returned 0 playable links ($dtSec, host=$hostStr, $countsNote, $hitLabel)",
                )
        }
    }

    internal fun isCloudflareError(t: Throwable): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 5) {
            val msg = "${cur.javaClass.simpleName} ${cur.message.orEmpty()}".lowercase(Locale.ROOT)
            if (
                msg.contains("cloudflare") ||
                msg.contains("cf_chl") ||
                msg.contains("just a moment") ||
                msg.contains("challenge-platform")
            ) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun shortErrorReason(t: Throwable): String {
        val root = generateSequence(t) { it.cause }.lastOrNull() ?: t
        val rawMsg = (root.message ?: t.message).orEmpty()
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\r", "\n")
            .replace("\u00B4n", "\n")
            .replace("`n", "\n")
            .replace(Regex("""(?<=^|[\s,;:.)])'n(?=\s|$)"""), "\n")
            .trim()
        val lower = rawMsg.lowercase(Locale.ROOT)
        val httpCode = Regex("""\b(403|404|429|500|502|503|504)\b""").find(lower)?.groupValues?.getOrNull(1)
        return when {
            isCloudflareError(t) -> "Cloudflare blocked (403)"
            root is UnknownHostException -> "UnknownHostException${if (rawMsg.isNotEmpty()) ": ${rawMsg.take(45)}" else ""}"
            root is SSLHandshakeException -> "SSLHandshakeException${if (rawMsg.isNotEmpty()) ": ${rawMsg.take(45)}" else ""}"
            root is ConnectException -> "ConnectException${if (rawMsg.isNotEmpty()) ": ${rawMsg.take(45)}" else ""}"
            root is SocketTimeoutException -> "SocketTimeoutException${if (rawMsg.isNotEmpty()) ": ${rawMsg.take(50)}" else ""}"
            httpCode != null -> "HTTP $httpCode${if (rawMsg.isNotEmpty()) " (${rawMsg.take(45)})" else ""}"
            rawMsg.isNotEmpty() -> "${root.javaClass.simpleName}: ${rawMsg.take(70)}"
            else -> root.javaClass.simpleName
        }
    }

    private fun hostLabel(mainUrl: String, apiName: String = ""): String {
        val clean = mainUrl.trim()
        if (clean.isEmpty() || clean.equals("NONE", ignoreCase = true) || clean.equals("null", ignoreCase = true)) {
            return apiName.trim().ifBlank { "meta" }
        }
        return runCatching { Uri.parse(clean).host?.takeIf { it.isNotBlank() } }.getOrNull()
            ?: clean.removePrefix("https://").removePrefix("http://").substringBefore('/').ifBlank {
                apiName.trim().ifBlank { "blank" }
            }
    }

    private fun fmtSec(ms: Long): String =
        String.format(Locale.ROOT, "%.1fs", ms.coerceAtLeast(0L) / 1000.0)

    private fun headersFor(el: ExtractorLink): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        runCatching {
            el.headers.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) out[k] = v
            }
        }
        val referer = el.referer.trim()
        if (referer.isNotEmpty() && out.keys.none { it.equals("Referer", ignoreCase = true) }) {
            out["Referer"] = referer
        }
        if (referer.isNotEmpty() && out.keys.none { it.equals("Origin", ignoreCase = true) }) {
            originOf(referer)?.let { out["Origin"] = it }
        }
        if (out.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            out["User-Agent"] = CfClearance.userAgent?.takeIf { it.isNotBlank() } ?: FALLBACK_UA
        }
        if (out.keys.none { it.equals("Cookie", ignoreCase = true) }) {
            val cookie = runCatching { CookieManager.getInstance().getCookie(el.url) }.getOrNull()
            if (!cookie.isNullOrBlank() && cookie.contains("cf_clearance")) {
                out["Cookie"] = cookie
            }
        }
        return out
    }

    private fun originOf(rawUrl: String): String? =
        runCatching {
            val uri = Uri.parse(rawUrl)
            val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: return null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val port = uri.port
            if (port > 0) "$scheme://$host:$port" else "$scheme://$host"
        }.getOrNull()
}

