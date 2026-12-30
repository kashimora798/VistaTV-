package com.example.data.stream

/**
 * Unified stream contract shared across Stremio addons, CNCVerse Bridge,
 * and future Phase 2/3 CloudStream, Nuvio, and torrent adapters.
 *
 * Strictly free of `ui/` imports.
 */
data class SubtitleTrack(
  val url: String,
  val lang: String = "und",
  val label: String = "",
)

data class Stream(
  val addon: String,
  val name: String,
  val title: String,
  val url: String,
  val headers: Map<String, String> = emptyMap(),
  val external: Boolean = false,
  val subtitles: List<SubtitleTrack> = emptyList(),
  val quality: Int = 0,
  val torrent: Boolean = false,
  val fileIdx: Int? = null,
  val sourceLogoUrl: String? = null,
  val bingeGroup: String? = null,
) {
  val stableKey: String get() = "$addon\u0000$url"
}

data class RankOpts(
  val preferredQuality: Int = 0,
  val autoTorrents: Boolean = false,
)

sealed class SourceFetchStatus {
  data object Loading : SourceFetchStatus()
  data class Ok(val count: Int) : SourceFetchStatus()
  data class Empty(val reason: String? = null) : SourceFetchStatus()
  data class Error(val reason: String) : SourceFetchStatus()
}

data class SearchSnap(
  val streams: List<Stream>,
  val done: Boolean,
  val streamsBySource: Map<String, List<Stream>> = emptyMap(),
  val sourceStatus: Map<String, SourceFetchStatus> = emptyMap(),
)

data class StreamVariant(
  val stream: Stream,
  val quality: Int,            // 2160, 1080, 720, 480, 0
  val qualityLabel: String,    // "4K", "1080p", "720p", etc.
  val audioTags: List<String>, // e.g., ["Hindi", "English"], ["Tamil"], ["Original"]
  val sizeLabel: String?,      // e.g., "3.19 GB"
)

data class GroupedStreamCard(
  val groupKey: String,        // normalized provider + release/server name (e.g., "Castle TV", "Movies4u • GDFlix")
  val addon: String,
  val displayTitle: String,
  val variants: List<StreamVariant>,
  val qualities: List<Int>,       // sorted descending distinct qualities available
  val audioOptions: List<String>, // distinct audio tags across variants
  val metaBadges: List<String>,   // deduped codec/HDR/Atmos/WEB-DL badges
)

data class PlayCtx(
  val title: String,
  val subtitle: String = "",
  val type: String = "movie",
  val id: String = "",
  val episode: Int? = null,
  val active: Stream,
  val alternates: List<Stream> = emptyList(),
  val startPositionMs: Long = 0L,
  val isLive: Boolean = false,
)

enum class SourceHealthLabel(val display: String) {
  HEALTHY("Healthy"),
  SLOW("Slow"),
  FAILING("Failing"),
  COOLING_DOWN("Cooling down"),
}

data class SourceHealthStatus(
  val addon: String,
  val plays: Int,
  val playFails: Int,
  val errors: Int,
  val avgMs: Long,
  val deadAt: Long,
  val checkedAt: Long,
  val label: SourceHealthLabel,
  val cooldownRemainingMs: Long,
)
