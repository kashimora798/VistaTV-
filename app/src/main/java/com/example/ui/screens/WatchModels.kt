package com.example.ui.screens

import androidx.compose.ui.graphics.Color
import com.example.data.addon.VodCatalogItem
import com.example.data.addon.WatchStatus
import com.example.data.addon.vodContentKey

enum class WatchContentMode(val label: String) {
  WATCH("Watch"),
  MOVIES("Movies"),
  SERIES("Series"),
  ANIME("Anime"),
}

enum class WatchSortMode(val label: String) {
  TRENDING("Trending"),
  POPULAR("Popular"),
  TOP_RATED("Top Rated"),
  NEWEST("Newest"),
}

enum class WatchRuntimeFilter(val label: String) {
  ANY("Any"),
  UNDER_2H("< 2 hrs"),
  OVER_2H("2+ hrs"),
}

enum class WatchReleaseStatus(val label: String) {
  ALL("All"),
  RELEASED("Released"),
  UPCOMING("Ongoing / New"),
}

enum class WatchWatchedFilter(val label: String) {
  ALL("All"),
  UNWATCHED("Unwatched"),
  WATCHED("Watched"),
}

data class WatchFilterUiState(
  val sort: WatchSortMode = WatchSortMode.TRENDING,
  val genre: String = "All Genres",
  val decade: String = "All Decades",
  val year: String = "All Years",
  val region: String = "All Regions",
  val language: String = "All Languages",
  val minRating: Double = 0.0,
  val runtime: WatchRuntimeFilter = WatchRuntimeFilter.ANY,
  val releaseStatus: WatchReleaseStatus = WatchReleaseStatus.ALL,
  val watchedFilter: WatchWatchedFilter = WatchWatchedFilter.ALL,
  val addonCatalogId: String = "tmdb_core",
) {
  fun hasTmdbServerFilter(): Boolean =
    genre != "All Genres" ||
      decade != "All Decades" ||
      year != "All Years" ||
      region != "All Regions" ||
      language != "All Languages" ||
      minRating > 0.0 ||
      runtime != WatchRuntimeFilter.ANY ||
      sort != WatchSortMode.TRENDING

  fun activeCount(): Int {
    var count = 0
    if (addonCatalogId != "tmdb_core") count++
    if (genre != "All Genres") count++
    if (decade != "All Decades") count++
    if (year != "All Years") count++
    if (region != "All Regions") count++
    if (language != "All Languages") count++
    if (minRating > 0.0) count++
    if (runtime != WatchRuntimeFilter.ANY) count++
    if (releaseStatus != WatchReleaseStatus.ALL) count++
    if (watchedFilter != WatchWatchedFilter.ALL) count++
    return count
  }
}

data class WatchSagaEntry(
  val imdbId: String,
  val title: String,
  val type: String = "movie",
  val chronoOrder: Int,
  val releaseYear: Int,
  val runtimeLabel: String,
  val startColor: Color,
  val endColor: Color,
) {
  val posterUrl: String
    get() = "https://images.metahub.space/poster/medium/$imdbId/img"

  val backgroundUrl: String
    get() = "https://images.metahub.space/background/medium/$imdbId/img"

  fun toVodCatalogItem(): VodCatalogItem =
    VodCatalogItem(
      id = imdbId,
      type = type,
      name = title,
      poster = posterUrl,
      background = backgroundUrl,
      logo = "https://images.metahub.space/logo/medium/$imdbId/img",
      year = releaseYear.toString(),
    )
}

data class WatchSaga(
  val id: String,
  val name: String,
  val tagline: String,
  val logoImdbId: String,
  val dotColor: Color,
  val glowColor: Color,
  val stageStartColor: Color,
  val stageMidColor: Color,
  val stageEndColor: Color,
  val items: List<WatchSagaEntry>,
) {
  val logoUrl: String
    get() = "https://images.metahub.space/logo/medium/$logoImdbId/img"
}

data class WatchThemeCard(
  val name: String,
  val startColor: Color,
  val endColor: Color,
  val glowColor: Color,
  val filterGenre: String = "All Genres",
  val filterRegion: String = "All Regions",
  val filterLanguage: String = "All Languages",
)

internal object WatchCatalogFixtures {
  val GENRES = listOf(
    "All Genres",
    "Sci-Fi",
    "Action & Adventure",
    "Drama",
    "Comedy",
    "Thriller",
    "Horror",
    "Fantasy",
    "Romance",
    "Crime",
    "Animation",
    "Anime",
    "Documentary",
    "Mystery",
  )

  val DECADES = listOf("All Decades", "2020s", "2010s", "2000s", "1990s", "1980s")

  val YEARS = listOf("All Years") + (2026 downTo 1995).map { it.toString() }

  val REGION_CODES: List<Pair<String, String>> = listOf(
    "All Regions" to "",
    "India" to "IN",
    "United States" to "US",
    "United Kingdom" to "GB",
    "Japan" to "JP",
    "South Korea" to "KR",
    "France" to "FR",
    "Spain" to "ES",
    "Germany" to "DE",
    "Canada" to "CA",
    "Australia" to "AU",
    "Italy" to "IT",
  )

  val REGIONS: List<String> = REGION_CODES.map { it.first }

  fun regionLabelToCode(label: String): String =
    REGION_CODES.firstOrNull { it.first.equals(label, ignoreCase = true) || it.second.equals(label, ignoreCase = true) }
      ?.second
      .orEmpty()

  val LANGUAGE_CODES: List<Pair<String, String>> = listOf(
    "All Languages" to "",
    "English" to "en",
    "Hindi" to "hi",
    "Japanese" to "ja",
    "Korean" to "ko",
    "Spanish" to "es",
    "French" to "fr",
    "Tamil" to "ta",
    "Telugu" to "te",
    "Malayalam" to "ml",
    "German" to "de",
    "Italian" to "it",
  )

  val LANGUAGES: List<String> = LANGUAGE_CODES.map { it.first }

  fun languageLabelToCode(label: String): String =
    LANGUAGE_CODES.firstOrNull { it.first.equals(label, ignoreCase = true) || it.second.equals(label, ignoreCase = true) }
      ?.second
      .orEmpty()

  val MIN_RATINGS = listOf(
    0.0 to "Any",
    6.5 to "6.5+",
    7.0 to "7.0+",
    7.5 to "7.5+",
    8.0 to "8.0+",
    8.5 to "8.5+",
    9.0 to "9.0+",
  )

  val MOODS = listOf("Any", "Action", "Sci-Fi", "Mind-Bending", "Chill")

  val THEMES = listOf(
    WatchThemeCard(
      name = "Sci-Fi",
      startColor = Color(0xFF7C2D12),
      endColor = Color(0xFF4C1D95),
      glowColor = Color(0xFFBF5AF2),
      filterGenre = "Sci-Fi",
    ),
    WatchThemeCard(
      name = "Action & Adventure",
      startColor = Color(0xFF0C4A6E),
      endColor = Color(0xFF1E3A8A),
      glowColor = Color(0xFF0A84FF),
      filterGenre = "Action & Adventure",
    ),
    WatchThemeCard(
      name = "Drama",
      startColor = Color(0xFF374151),
      endColor = Color(0xFF111827),
      glowColor = Color(0xFF64D2FF),
      filterGenre = "Drama",
    ),
    WatchThemeCard(
      name = "Comedy",
      startColor = Color(0xFFB45309),
      endColor = Color(0xFF92400E),
      glowColor = Color(0xFFFFD60A),
      filterGenre = "Comedy",
    ),
    WatchThemeCard(
      name = "Thriller",
      startColor = Color(0xFF7F1D1D),
      endColor = Color(0xFF1F2937),
      glowColor = Color(0xFFFF453A),
      filterGenre = "Thriller",
    ),
    WatchThemeCard(
      name = "Horror",
      startColor = Color(0xFF450A0A),
      endColor = Color(0xFF09090B),
      glowColor = Color(0xFFEF4444),
      filterGenre = "Horror",
    ),
    WatchThemeCard(
      name = "Fantasy",
      startColor = Color(0xFF4C1D95),
      endColor = Color(0xFF0F766E),
      glowColor = Color(0xFFA855F7),
      filterGenre = "Fantasy",
    ),
    WatchThemeCard(
      name = "Romance",
      startColor = Color(0xFF9D174D),
      endColor = Color(0xFF4C0519),
      glowColor = Color(0xFFFF375F),
      filterGenre = "Romance",
    ),
    WatchThemeCard(
      name = "Crime",
      startColor = Color(0xFF1E293B),
      endColor = Color(0xFF3F1D2E),
      glowColor = Color(0xFFFB7185),
      filterGenre = "Crime",
    ),
    WatchThemeCard(
      name = "Animation",
      startColor = Color(0xFF065F46),
      endColor = Color(0xFF0E7490),
      glowColor = Color(0xFF30D158),
      filterGenre = "Animation",
    ),
    WatchThemeCard(
      name = "Documentary",
      startColor = Color(0xFF1E3A5F),
      endColor = Color(0xFF134E4A),
      glowColor = Color(0xFF34D399),
      filterGenre = "Documentary",
    ),
    WatchThemeCard(
      name = "Hindi / Regional",
      startColor = Color(0xFFC2410C),
      endColor = Color(0xFF7C2D12),
      glowColor = Color(0xFFFF9F0A),
      filterRegion = "India",
      filterLanguage = "Hindi",
    ),
  )

  val SAGAS = listOf(
    WatchSaga(
      id = "avengers",
      name = "Avengers",
      tagline = "Follow Earth's mightiest heroes from first assembly to Endgame.",
      logoImdbId = "tt0848228",
      dotColor = Color(0xFF0A84FF),
      glowColor = Color(0xFF0A84FF),
      stageStartColor = Color(0xFF14335C),
      stageMidColor = Color(0xFF0D192B),
      stageEndColor = Color(0xFF121216),
      items = listOf(
        WatchSagaEntry("tt0458339", "Captain America: The First Avenger", chronoOrder = 1, releaseYear = 2011, runtimeLabel = "2h 04m", startColor = Color(0xFF1D4ED8), endColor = Color(0xFF0F172A)),
        WatchSagaEntry("tt0848228", "The Avengers", chronoOrder = 2, releaseYear = 2012, runtimeLabel = "2h 23m", startColor = Color(0xFF2563EB), endColor = Color(0xFF1E1B4B)),
        WatchSagaEntry("tt2395427", "Avengers: Age of Ultron", chronoOrder = 3, releaseYear = 2015, runtimeLabel = "2h 21m", startColor = Color(0xFF3B82F6), endColor = Color(0xFF172554)),
        WatchSagaEntry("tt4154756", "Avengers: Infinity War", chronoOrder = 4, releaseYear = 2018, runtimeLabel = "2h 29m", startColor = Color(0xFF7C3AED), endColor = Color(0xFF1E1B4B)),
        WatchSagaEntry("tt4154796", "Avengers: Endgame", chronoOrder = 5, releaseYear = 2019, runtimeLabel = "3h 01m", startColor = Color(0xFF4F46E5), endColor = Color(0xFF09090B)),
      ),
    ),
    WatchSaga(
      id = "dune",
      name = "Dune",
      tagline = "Power, prophecy, and survival across the shifting sands of Arrakis.",
      logoImdbId = "tt1160419",
      dotColor = Color(0xFFFF9F0A),
      glowColor = Color(0xFFFF9F0A),
      stageStartColor = Color(0xFF663814),
      stageMidColor = Color(0xFF2D1808),
      stageEndColor = Color(0xFF141210),
      items = listOf(
        WatchSagaEntry("tt1160419", "Dune: Part One", chronoOrder = 1, releaseYear = 2021, runtimeLabel = "2h 35m", startColor = Color(0xFFB45309), endColor = Color(0xFF451A03)),
        WatchSagaEntry("tt15239678", "Dune: Part Two", chronoOrder = 2, releaseYear = 2024, runtimeLabel = "2h 46m", startColor = Color(0xFFD97706), endColor = Color(0xFF271002)),
        WatchSagaEntry("tt10466872", "Dune: Prophecy", type = "series", chronoOrder = 3, releaseYear = 2024, runtimeLabel = "Series", startColor = Color(0xFFEA580C), endColor = Color(0xFF1C0B03)),
      ),
    ),
    WatchSaga(
      id = "batman",
      name = "The Batman",
      tagline = "Shadows, justice, and the darkest corners of Gotham City.",
      logoImdbId = "tt1877830",
      dotColor = Color(0xFFFF453A),
      glowColor = Color(0xFFFF453A),
      stageStartColor = Color(0xFF591616),
      stageMidColor = Color(0xFF240B0B),
      stageEndColor = Color(0xFF141112),
      items = listOf(
        WatchSagaEntry("tt0372784", "Batman Begins", chronoOrder = 1, releaseYear = 2005, runtimeLabel = "2h 20m", startColor = Color(0xFF78350F), endColor = Color(0xFF1C1917)),
        WatchSagaEntry("tt0468569", "The Dark Knight", chronoOrder = 2, releaseYear = 2008, runtimeLabel = "2h 32m", startColor = Color(0xFF334155), endColor = Color(0xFF020617)),
        WatchSagaEntry("tt1345836", "The Dark Knight Rises", chronoOrder = 3, releaseYear = 2012, runtimeLabel = "2h 44m", startColor = Color(0xFF475569), endColor = Color(0xFF0F172A)),
        WatchSagaEntry("tt1877830", "The Batman", chronoOrder = 4, releaseYear = 2022, runtimeLabel = "2h 56m", startColor = Color(0xFF991B1B), endColor = Color(0xFF09090B)),
      ),
    ),
    WatchSaga(
      id = "harry_potter",
      name = "Wizarding World",
      tagline = "Magic, friendship, and the battle against the Dark Lord.",
      logoImdbId = "tt0241527",
      dotColor = Color(0xFF30D158),
      glowColor = Color(0xFF30D158),
      stageStartColor = Color(0xFF124234),
      stageMidColor = Color(0xFF0A241C),
      stageEndColor = Color(0xFF101211),
      items = listOf(
        WatchSagaEntry("tt0241527", "Sorcerer's Stone", chronoOrder = 1, releaseYear = 2001, runtimeLabel = "2h 32m", startColor = Color(0xFF0F766E), endColor = Color(0xFF042F2E)),
        WatchSagaEntry("tt0304141", "Prisoner of Azkaban", chronoOrder = 2, releaseYear = 2004, runtimeLabel = "2h 22m", startColor = Color(0xFF155E75), endColor = Color(0xFF082F49)),
        WatchSagaEntry("tt0926084", "Deathly Hallows Pt. 1", chronoOrder = 3, releaseYear = 2010, runtimeLabel = "2h 26m", startColor = Color(0xFF166534), endColor = Color(0xFF052E16)),
        WatchSagaEntry("tt1201607", "Deathly Hallows Pt. 2", chronoOrder = 4, releaseYear = 2011, runtimeLabel = "2h 10m", startColor = Color(0xFF065F46), endColor = Color(0xFF022C22)),
      ),
    ),
  )
}

internal fun WatchSagaEntry.isWatchedIn(watchStatuses: Map<String, WatchStatus>): Boolean =
  watchStatuses[vodContentKey(type, imdbId)] == WatchStatus.COMPLETED

internal fun VodCatalogItem.isWatchedIn(watchStatuses: Map<String, WatchStatus>): Boolean =
  watchStatuses[vodContentKey(type, id)] == WatchStatus.COMPLETED

internal fun VodCatalogItem.primaryGenreShort(): String {
  val g = safeGenres().firstOrNull { it.isNotBlank() } ?: return if (type.equals("series", true)) "Series" else "Movie"
  return when {
    g.contains("Science Fiction", true) || g.contains("Sci-Fi", true) -> "Sci-Fi"
    g.contains("Action", true) -> "Action"
    g.contains("Adventure", true) -> "Adventure"
    g.contains("Animation", true) || g.contains("Anime", true) -> "Anime"
    g.contains("Documentary", true) -> "Doc"
    else -> g.take(12)
  }
}

internal fun VodCatalogItem.parsedRatingDouble(): Double =
  rating?.trim()?.toDoubleOrNull() ?: 0.0

internal fun VodCatalogItem.parsedYearInt(): Int =
  year?.trim()?.take(4)?.toIntOrNull() ?: 0

internal fun VodCatalogItem.matchesWatchFilters(
  mode: WatchContentMode,
  filters: WatchFilterUiState,
  query: String,
  watchStatuses: Map<String, WatchStatus>,
  skipModeCheckForTmdbDiscover: Boolean = false,
): Boolean {
  val itemGenres = safeGenres()
  val itemOriginCountries = safeOriginCountries()
  val isSeries = type.equals("series", ignoreCase = true) || type.equals("tv", ignoreCase = true)
  val isAnime =
    type.equals("anime", ignoreCase = true) ||
      itemGenres.any { it.contains("Anime", true) || it.contains("Animation", true) }
  if (!skipModeCheckForTmdbDiscover) {
    val modeOk =
      when (mode) {
        WatchContentMode.WATCH -> true
        WatchContentMode.MOVIES -> !isSeries
        WatchContentMode.SERIES -> isSeries
        WatchContentMode.ANIME -> isAnime
      }
    if (!modeOk) return false
  }

  val q = query.trim().lowercase()
  if (q.isNotEmpty()) {
    val matchesText =
      name.lowercase().contains(q) ||
        itemGenres.any { it.lowercase().contains(q) } ||
        year.orEmpty().contains(q)
    if (!matchesText) return false
  }

  if (filters.genre != "All Genres" && itemGenres.isNotEmpty()) {
    val target = filters.genre.lowercase()
    val matchesGenre =
      when (target) {
        "action & adventure" -> itemGenres.any { it.contains("Action", true) || it.contains("Adventure", true) }
        "sci-fi" -> itemGenres.any { it.contains("Sci-Fi", true) || it.contains("Science Fiction", true) }
        "anime" -> isAnime
        "animation" -> itemGenres.any { it.contains("Animation", true) || it.contains("Anime", true) }
        else -> itemGenres.any { it.contains(target, true) }
      }
    if (!matchesGenre) return false
  }

  val regionIso = WatchCatalogFixtures.regionLabelToCode(filters.region)
  if (regionIso.isNotBlank() && itemOriginCountries.isNotEmpty()) {
    if (itemOriginCountries.none { it.equals(regionIso, ignoreCase = true) }) return false
  }

  val langIso = WatchCatalogFixtures.languageLabelToCode(filters.language)
  if (langIso.isNotBlank() && !originalLanguage.isNullOrBlank()) {
    if (!originalLanguage.equals(langIso, ignoreCase = true)) return false
  }

  val yr = parsedYearInt()
  if (filters.decade != "All Decades") {
    val startDecade = filters.decade.removeSuffix("s").toIntOrNull()
    if (startDecade != null && (yr == 0 || yr !in startDecade..(startDecade + 9))) return false
  }
  if (filters.year != "All Years") {
    val targetYear = filters.year.toIntOrNull()
    if (targetYear != null && yr != targetYear) return false
  }
  if (filters.minRating > 0.0) {
    val r = parsedRatingDouble()
    if (r > 0.0 && r < filters.minRating) return false
  }
  if (filters.releaseStatus == WatchReleaseStatus.UPCOMING && yr in 1..2023) {
    return false
  }
  val watched = isWatchedIn(watchStatuses)
  if (filters.watchedFilter == WatchWatchedFilter.WATCHED && !watched) return false
  if (filters.watchedFilter == WatchWatchedFilter.UNWATCHED && watched) return false

  return true
}

internal fun List<VodCatalogItem>.sortedForWatch(sort: WatchSortMode): List<VodCatalogItem> =
  when (sort) {
    WatchSortMode.TRENDING -> this
    WatchSortMode.POPULAR -> sortedByDescending { it.parsedRatingDouble() * 0.6 + (it.parsedYearInt().coerceAtLeast(1990) - 1990) * 0.05 }
    WatchSortMode.TOP_RATED -> sortedByDescending { it.parsedRatingDouble() }
    WatchSortMode.NEWEST -> sortedByDescending { it.parsedYearInt() }
  }
