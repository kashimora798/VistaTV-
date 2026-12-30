package com.example.data.model

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.example.data.addon.CloudStreamExtension
import com.example.data.addon.CloudStreamRepo
import com.example.data.addon.ContinueWatchingItem
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.SeriesStreamPreference
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodCastMember
import com.example.data.addon.VodDownloadItem
import com.example.data.addon.VodLibraryItem
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.util.UUID

const val MAX_PROFILE_SLOTS = 3
const val MIN_WATCHED_THRESHOLD_PERCENT = 95.0f
const val MAX_WATCHED_THRESHOLD_PERCENT = 99.0f

fun sanitizeWatchedThresholdPercent(raw: Float): Float {
  val clamped = raw.coerceIn(MIN_WATCHED_THRESHOLD_PERCENT, MAX_WATCHED_THRESHOLD_PERCENT)
  return kotlin.math.round(clamped * 2f) / 2f
}

fun formatWatchedThresholdPercent(raw: Float): String {
  val snapped = sanitizeWatchedThresholdPercent(raw)
  val intPart = snapped.toInt()
  return if (kotlin.math.abs(snapped - intPart) < 0.01f) {
    "$intPart%"
  } else {
    String.format(java.util.Locale.US, "%.1f%%", snapped)
  }
}

enum class ProfileAvatarType {
  INITIAL,
  PRESET,
  PHOTO,
}

enum class ProfilePresetAvatar(
  val id: String,
  val label: String,
  val glyph: String,
  val startHex: Long,
  val endHex: Long,
) {
  NOVA("nova", "Nova", "★", 0xFF3B8EF3L, 0xFF1D4ED8L),
  EMBER("ember", "Ember", "✦", 0xFFF97316L, 0xFFDC2626L),
  SAKURA("sakura", "Sakura", "✿", 0xFFEC4899L, 0xFF9333EAL),
  AURORA("aurora", "Aurora", "◈", 0xFF10B981L, 0xFF0284C7L),
  AMETHYST("amethyst", "Amethyst", "◆", 0xFF8B5CF6L, 0xFF4F46E5L),
  SOLAR("solar", "Solar", "☀", 0xFFF59E0BL, 0xFFD97706L),
  MIDNIGHT("midnight", "Midnight", "☾", 0xFF334155L, 0xFF0F172AL),
  PRISM("prism", "Prism", "❖", 0xFF06B6D4L, 0xFF6366F1L),
  CINEMA("cinema", "Cinema", "▶", 0xFFE55B66L, 0xFF9F1239L),
  MOSS("moss", "Emerald", "✧", 0xFF22C55EL, 0xFF15803DL);

  companion object {
    fun fromId(id: String?): ProfilePresetAvatar =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NOVA
  }
}

enum class ProfileAvatarFrame(val label: String) {
  NONE("None"),
  HALO("Halo"),
  ORBIT("Orbit"),
  ECLIPSE("Eclipse"),
  AURORA("Aurora"),
  RAINBOW("Rainbow"),
  GOLD("Gold"),
  CROWN("Crown"),
  NEON("Neon"),
  FROST("Frost"),
  CRYSTAL("Crystal"),
  WAVES("Waves"),
  MOON("Moon"),
  STARS("Stars"),
  FLAMES("Flames"),
}

enum class ProfileNameEffect(val label: String) {
  SOLID("Solid"),
  GRADIENT("Gradient"),
  BRIGHTNESS("Brightness"),
  GLOW("Glow"),
  AURORA("Aurora"),
}

enum class ProfileCoverStyle(
  val label: String,
  val isPreset: Boolean,
  val startHex: Long,
  val midHex: Long,
  val endHex: Long,
) {
  COLOR("Color", false, 0xFF3B8EF3L, 0xFF1D4ED8L, 0xFF111114L),
  MIDNIGHT_AURORA("Aurora", true, 0xFF0F3D3EL, 0xFF1E3A8AL, 0xFF111114L),
  OBSIDIAN_EMBER("Ember", true, 0xFF7F1D1DL, 0xFF9A3412L, 0xFF111114L),
  VELVET_DUSK("Velvet", true, 0xFF581C87L, 0xFF831843L, 0xFF111114L),
  DEEP_OCEAN("Ocean", true, 0xFF0C4A6EL, 0xFF1E1B4BL, 0xFF111114L),
  CHARCOAL_MIST("Charcoal", true, 0xFF3F3F46L, 0xFF27272AL, 0xFF111114L),
}

enum class ProfileContentInterest(val label: String, val subtitle: String) {
  MOVIES("Movies", "Films & cinema"),
  TV_SHOWS("TV Shows", "Series & episodes"),
  ANIME("Anime", "Subbed & dubbed"),
  LIVE_TV("Live TV", "Channels & guide"),
}

enum class ProfileAudioPreference(val label: String) {
  SUBTITLES("Subtitles"),
  DUB("Dub"),
  NO_PREFERENCE("No preference"),
}

data class VistaLanguageOption(
  val code: String,
  val englishName: String,
  val nativeName: String,
  val greeting: String,
)

object ProfileCatalogs {
  val languages: List<VistaLanguageOption> =
    listOf(
      VistaLanguageOption("en", "English", "English", "Hello"),
      VistaLanguageOption("hi", "Hindi", "हिन्दी", "नमस्ते"),
      VistaLanguageOption("es", "Spanish", "Español", "Hola"),
      VistaLanguageOption("ja", "Japanese", "日本語", "こんにちは"),
      VistaLanguageOption("pt", "Portuguese", "Português", "Olá"),
    )

  val colorSwatches: List<Long> =
    listOf(
      0xFF3B8EF3L,
      0xFFE55B66L,
      0xFF2DC286L,
      0xFFF59E0BL,
      0xFF8B5CF6L,
      0xFFEC4899L,
      0xFF06B6D4L,
      0xFFF97316L,
      0xFFE4E4E7L,
    )

  val genres: List<String> =
    listOf(
      "Action",
      "Comedy",
      "Drama",
      "Romance",
      "Thriller",
      "Sci-Fi",
      "Crime",
      "Horror",
      "Sports",
    )

  fun languageByCode(code: String?): VistaLanguageOption =
    languages.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: languages.first()
}

data class VistaUserProfile(
  val name: String = "",
  val languageCode: String = "en",
  val avatarType: ProfileAvatarType = ProfileAvatarType.INITIAL,
  val presetAvatarId: String = ProfilePresetAvatar.NOVA.id,
  val photoPath: String? = null,
  val photoBase64Thumb: String? = null,
  val avatarFrame: ProfileAvatarFrame = ProfileAvatarFrame.NONE,
  val accentColorHex: Long = 0xFF3B8EF3L,
  val nameEffect: ProfileNameEffect = ProfileNameEffect.SOLID,
  val coverStyle: ProfileCoverStyle = ProfileCoverStyle.COLOR,
  val contentInterests: List<ProfileContentInterest> =
    listOf(ProfileContentInterest.MOVIES, ProfileContentInterest.TV_SHOWS),
  val favoriteGenres: List<String> = emptyList(),
  val audioPreference: ProfileAudioPreference = ProfileAudioPreference.NO_PREFERENCE,
  val updatedAtMs: Long = System.currentTimeMillis(),
) {
  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun displayName(): String = (name as String?)?.trim().orEmpty().ifBlank { "Guest" }

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun initialLetter(): String {
    val clean = (name as String?)?.trim().orEmpty()
    return clean.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "V"
  }

  @Suppress("USELESS_CAST")
  fun languageOption(): VistaLanguageOption = ProfileCatalogs.languageByCode(languageCode as String?)
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun sanitizeUserProfile(raw: VistaUserProfile?): VistaUserProfile {
  if (raw == null) return VistaUserProfile()
  val safeInterests =
    (raw.contentInterests as List<ProfileContentInterest>?)
      ?.filterNotNull()
      ?.distinct()
      .orEmpty()
      .ifEmpty { listOf(ProfileContentInterest.MOVIES, ProfileContentInterest.TV_SHOWS) }
  val safeGenres =
    (raw.favoriteGenres as List<String>?)
      ?.filterNotNull()
      ?.map { it.trim() }
      ?.filter { it.isNotBlank() }
      ?.distinct()
      .orEmpty()
  return VistaUserProfile(
    name = (raw.name as String?)?.trim().orEmpty(),
    languageCode = ProfileCatalogs.languageByCode(raw.languageCode as String?).code,
    avatarType = (raw.avatarType as ProfileAvatarType?) ?: ProfileAvatarType.INITIAL,
    presetAvatarId = ProfilePresetAvatar.fromId(raw.presetAvatarId as String?).id,
    photoPath = raw.photoPath,
    photoBase64Thumb = raw.photoBase64Thumb,
    avatarFrame = (raw.avatarFrame as ProfileAvatarFrame?) ?: ProfileAvatarFrame.NONE,
    accentColorHex = if (raw.accentColorHex == 0L) 0xFF3B8EF3L else raw.accentColorHex,
    nameEffect = (raw.nameEffect as ProfileNameEffect?) ?: ProfileNameEffect.SOLID,
    coverStyle = (raw.coverStyle as ProfileCoverStyle?) ?: ProfileCoverStyle.COLOR,
    contentInterests = safeInterests,
    favoriteGenres = safeGenres,
    audioPreference = (raw.audioPreference as ProfileAudioPreference?) ?: ProfileAudioPreference.NO_PREFERENCE,
    updatedAtMs = if (raw.updatedAtMs <= 0L) System.currentTimeMillis() else raw.updatedAtMs,
  )
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun sanitizeStreamFormatConfig(raw: StreamFormatConfig?): StreamFormatConfig {
  if (raw == null) return StreamFormatConfig()
  return StreamFormatConfig(
    showResolution = raw.showResolution,
    showFileSize = raw.showFileSize,
    showAudioLanguages = raw.showAudioLanguages,
    showCodec = raw.showCodec,
    showHdr = raw.showHdr,
    showProviderName = raw.showProviderName,
    stripEmojisAndNoise = raw.stripEmojisAndNoise,
    showDescriptionLine = raw.showDescriptionLine,
    layout = (raw.layout as com.example.data.addon.StreamFormatterLayout?)
      ?: com.example.data.addon.StreamFormatterLayout.DETAILED,
  )
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun sanitizeCloudStreamRepo(raw: CloudStreamRepo?): CloudStreamRepo? {
  if (raw == null) return null
  val safeUrl = (raw.url as String?)?.trim().orEmpty()
  if (safeUrl.isBlank()) return null
  return CloudStreamRepo(
    url = safeUrl,
    name = (raw.name as String?)?.trim().orEmpty().ifBlank { "CloudStream Repo" },
    description = raw.description,
    iconUrl = raw.iconUrl,
    shortcode = raw.shortcode,
    pluginListUrls = (raw.pluginListUrls as List<String>?)?.filterNotNull().orEmpty(),
    enabled = raw.enabled,
    lastSyncedMs = raw.lastSyncedMs,
  )
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun sanitizeCloudStreamExtension(raw: CloudStreamExtension?): CloudStreamExtension? {
  if (raw == null) return null
  val safeId = (raw.id as String?)?.trim().orEmpty()
  val safeUrl = (raw.url as String?)?.trim().orEmpty()
  if (safeId.isBlank() || safeUrl.isBlank()) return null
  return CloudStreamExtension(
    id = safeId,
    name = (raw.name as String?)?.trim().orEmpty().ifBlank { "Extension" },
    internalName = (raw.internalName as String?).orEmpty(),
    url = safeUrl,
    repoUrl = (raw.repoUrl as String?).orEmpty(),
    repoName = (raw.repoName as String?).orEmpty(),
    iconUrl = raw.iconUrl,
    description = raw.description,
    tvTypes = (raw.tvTypes as List<String>?)?.filterNotNull().orEmpty(),
    language = (raw.language as String?)?.takeIf { it.isNotBlank() } ?: "en",
    version = if (raw.version <= 0) 1 else raw.version,
    installed = raw.installed,
    enabled = raw.enabled,
    showOnHome = raw.showOnHome,
    homeCatalogSections =
      (raw.homeCatalogSections as List<String>?)
        ?.filterNotNull()
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.distinct()
        .orEmpty(),
  )
}

@Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
fun sanitizeProfileSnapshot(raw: ProfileAccountSnapshot?): ProfileAccountSnapshot? {
  if (raw == null) return null
  val safeSlotId = (raw.slotId as String?)?.trim().orEmpty().ifBlank { "profile_1" }
  val normalizedThreshold =
    if (raw.watchedThresholdPercent <= 0f) 98.0f
    else sanitizeWatchedThresholdPercent(raw.watchedThresholdPercent)
  val safePerAddon =
    (raw.perAddonStreamFormats as Map<String?, StreamFormatConfig?>?)
      ?.entries
      ?.mapNotNull { (k, v) ->
        val cleanKey = k?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        cleanKey to sanitizeStreamFormatConfig(v)
      }
      ?.toMap()
      .orEmpty()
  val safeRepos =
    (raw.cloudStreamRepos as List<CloudStreamRepo?>?)?.mapNotNull(::sanitizeCloudStreamRepo).orEmpty()
  val safeExtensions =
    (raw.cloudStreamExtensions as List<CloudStreamExtension?>?)
      ?.mapNotNull(::sanitizeCloudStreamExtension)
      .orEmpty()
  val safeHomeRows =
    (raw.homeFeedRows as List<HomeFeedRowPref?>?)
      ?.mapNotNull { com.example.data.addon.HomeFeedCatalogs.sanitizeRow(it) }
      .orEmpty()
  return ProfileAccountSnapshot(
    slotId = safeSlotId,
    profile = sanitizeUserProfile(raw.profile as VistaUserProfile?),
    themeMode = (raw.themeMode as String?)?.takeIf { it.isNotBlank() } ?: ThemeMode.DARK.name,
    accentColor = (raw.accentColor as String?)?.takeIf { it.isNotBlank() } ?: AccentColorOption.BLUE.name,
    customAccentHue = raw.customAccentHue?.takeIf { it in 0f..360f },
    customAccentHex = (raw.customAccentHex as String?)?.trim()?.takeIf { it.matches(Regex("^#?[0-9A-Fa-f]{6}$")) }?.let { if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}" },
    savedCustomColors =
      (raw.savedCustomColors as List<*>?)
        ?.mapNotNull { entry ->
          (entry as? String)?.trim()?.removePrefix("#")?.uppercase()
            ?.takeIf { it.matches(Regex("^[0-9A-F]{6}$")) && it != "FFFFFF" && it != "000000" }
            ?.let { "#$it" }
        }
        ?.distinct()
        ?.take(24)
        .orEmpty(),
    useGradientBackground = raw.useGradientBackground,
    dockSurfaceStyle = (raw.dockSurfaceStyle as String?)?.takeIf { it.isNotBlank() } ?: BarSurfaceStyle.AMOLED.name,
    navBarStyle = (raw.navBarStyle as String?)?.takeIf { it.isNotBlank() } ?: NavBarStyle.MODERN.name,
    playerOverlayStyle = (raw.playerOverlayStyle as String?)?.takeIf { it.isNotBlank() } ?: BarSurfaceStyle.AMOLED.name,
    miniPlayerPipMode = raw.miniPlayerPipMode,
    dockShowLabels = raw.dockShowLabels,
    controlsHideSeconds = (if (raw.controlsHideSeconds <= 0) 5 else raw.controlsHideSeconds).coerceIn(3, 15),
    seekStepSeconds = (if (raw.seekStepSeconds <= 0) 10 else raw.seekStepSeconds).let { ((it / 5).coerceIn(1, 6)) * 5 },
    watchedThresholdPercent = normalizedThreshold,
    viewLayoutMode = (raw.viewLayoutMode as String?)?.takeIf { it.isNotBlank() } ?: ViewLayoutMode.GRID.name,
    offlineCacheEnabled = raw.offlineCacheEnabled,
    autoPipOnLeave = raw.autoPipOnLeave,
    lastPlayedChannelId = raw.lastPlayedChannelId,
    addonManifestUrl = (raw.addonManifestUrl as String?).orEmpty(),
    addonName = (raw.addonName as String?).orEmpty(),
    addonVersion = (raw.addonVersion as String?).orEmpty(),
    addonClownIptvEnabled = raw.addonClownIptvEnabled,
    addonJioTvPlusEnabled = raw.addonJioTvPlusEnabled,
    addonOnlySelectedProviders = raw.addonOnlySelectedProviders,
    hiddenCategories = (raw.hiddenCategories as Set<String>?)?.filterNotNull()?.toSet().orEmpty(),
    hiddenProviders = (raw.hiddenProviders as Set<String>?)?.filterNotNull()?.toSet().orEmpty(),
    epgUrl = (raw.epgUrl as String?).orEmpty(),
    epgLastUpdated = raw.epgLastUpdated,
    channelResolutions = (raw.channelResolutions as Map<String?, String?>?)
      ?.entries
      ?.mapNotNull { (k, v) -> if (k != null && v != null) k to v else null }
      ?.toMap()
      .orEmpty(),
    smartAutoCategorization = raw.smartAutoCategorization,
    uiScale = (if (raw.uiScale <= 0f) 1.08f else raw.uiScale).coerceIn(0.85f, 1.22f),
    playerGesturesEnabled = raw.playerGesturesEnabled,
    doubleTapPlayPauseEnabled = raw.doubleTapPlayPauseEnabled,
    swipeChannelSwitchEnabled = raw.swipeChannelSwitchEnabled,
    navBarActiveTabs = (raw.navBarActiveTabs as List<String>?)?.filterNotNull().orEmpty(),
    vodAddons = (raw.vodAddons as List<VodAddonConfig>?)?.filterNotNull().orEmpty(),
    libraryItems = (raw.libraryItems as List<VodLibraryItem>?)?.filterNotNull().orEmpty(),
    continueWatchingItems = (raw.continueWatchingItems as List<ContinueWatchingItem>?)?.filterNotNull().orEmpty(),
    downloadItems = (raw.downloadItems as List<VodDownloadItem>?)?.filterNotNull().orEmpty(),
    homeHeroStyle = (raw.homeHeroStyle as String?)?.takeIf { it.isNotBlank() } ?: HomeHeroStyle.CURVED_SHEET.name,
    homeHeroCatalogId = (raw.homeHeroCatalogId as String?)?.takeIf { it.isNotBlank() }
      ?: com.example.data.addon.HomeFeedCatalogs.HERO_CATALOG_MIXED,
    vodWatchStatuses = (raw.vodWatchStatuses as Map<String?, String?>?)
      ?.entries
      ?.mapNotNull { (k, v) -> if (k != null && v != null) k to v else null }
      ?.toMap()
      .orEmpty(),
    watchedEpisodeIds = (raw.watchedEpisodeIds as Set<String>?)?.filterNotNull()?.toSet().orEmpty(),
    catalogRowStyles = (raw.catalogRowStyles as Map<String?, String?>?)
      ?.entries
      ?.mapNotNull { (k, v) -> if (k != null && v != null) k to v else null }
      ?.toMap()
      .orEmpty(),
    homeFeedRows = safeHomeRows,
    hiddenHomeCatalogIds =
      (raw.hiddenHomeCatalogIds as Set<String?>?)
        ?.mapNotNull {
          it?.trim()?.takeIf { s -> s.isNotBlank() }?.let(com.example.data.addon.HomeFeedCatalogs::canonicalRowId)
        }
        ?.toSet()
        .orEmpty(),
    tmdbApiKey = (raw.tmdbApiKey as String?).orEmpty(),
    fanartApiKey = (raw.fanartApiKey as String?).orEmpty(),
    omdbApiKey = (raw.omdbApiKey as String?).orEmpty(),
    subtitleStyle = (raw.subtitleStyle as SubtitleStyleConfig?)?.sanitized() ?: SubtitleStyleConfig(),
    showStreamSourceLogos = raw.showStreamSourceLogos,
    favoriteActors = (raw.favoriteActors as List<VodCastMember>?)?.filterNotNull().orEmpty(),
    favoriteEntities = (raw.favoriteEntities as List<TmdbProductionEntity>?)?.filterNotNull().orEmpty(),
    entityHomeLayout = (raw.entityHomeLayout as String?)?.takeIf { it.isNotBlank() } ?: EntityHomeLayoutOption.BANNER.name,
    catalogSize = (raw.catalogSize as String?)?.takeIf { it.isNotBlank() } ?: CatalogSizeOption.MID.name,
    catalogCornerRadiusDp = (raw.catalogCornerRadiusDp as Float?)?.coerceIn(0f, 26f) ?: 14f,
    globalStreamFormat = sanitizeStreamFormatConfig(raw.globalStreamFormat as StreamFormatConfig?),
    perAddonStreamFormats = safePerAddon,
    cloudStreamRepos = safeRepos,
    cloudStreamExtensions = safeExtensions,
    skipButtonsEnabled = (raw.skipButtonsEnabled as Boolean?) ?: true,
    autoSkipIntroEnabled = (raw.autoSkipIntroEnabled as Boolean?) ?: false,
    showPosterTitles = (raw.showPosterTitles as Boolean?) ?: true,
    showHomeCardType = (raw.showHomeCardType as Boolean?) ?: true,
    showHomeCardYear = (raw.showHomeCardYear as Boolean?) ?: true,
    showHomeCardRating = (raw.showHomeCardRating as Boolean?) ?: true,
    hideHomeCardMetadata = (raw.hideHomeCardMetadata as Boolean?) ?: false,
    progressBarStyle = (raw.progressBarStyle as String?)?.takeIf { it.isNotBlank() } ?: ProgressBarStyle.THUMB.name,
    progressBarColorMode = (raw.progressBarColorMode as String?)?.takeIf { it.isNotBlank() } ?: ProgressBarColorMode.ACCENT.name,
    progressBarThicknessPercent = (raw.progressBarThicknessPercent ?: 100).coerceIn(50, 200),
    progressBarKnobStyle = (raw.progressBarKnobStyle as String?)?.takeIf { it.isNotBlank() } ?: ProgressBarKnobStyle.WITH_STYLE.name,
    progressBarRightTimeMode = (raw.progressBarRightTimeMode as String?)?.takeIf { it.isNotBlank() } ?: ProgressBarRightTimeMode.TOTAL_LENGTH.name,
    showHomeContinueWatching = (raw.showHomeContinueWatching as Boolean?) ?: true,
    showHomeLiveNow = (raw.showHomeLiveNow as Boolean?) ?: true,
    showHomeActors = (raw.showHomeActors as Boolean?) ?: true,
    showHomePlatforms = (raw.showHomePlatforms as Boolean?) ?: true,
    showHomeProductionHouses = (raw.showHomeProductionHouses as Boolean?) ?: true,
    homeCatalogLayout = (raw.homeCatalogLayout as String?)?.takeIf { it.isNotBlank() } ?: HomeCatalogLayoutOption.POSTER_ROW.name,
    episodeCardStyle = (raw.episodeCardStyle as String?)?.takeIf { it.isNotBlank() } ?: EpisodeCardStyleOption.CARDS.name,
    homeSectionOrder =
      (raw.homeSectionOrder as List<String?>?)
        ?.mapNotNull { it?.trim()?.takeIf { s -> s.isNotBlank() } }
        ?.distinct()
        .orEmpty(),
    customRankingSkins = RankingSkinCodec.sanitizeList(raw.customRankingSkins as List<RankingSkin?>?),
    activeRankingSkinId = (raw.activeRankingSkinId as String?)?.trim()?.takeIf { id ->
      id.isNotBlank() && RankingSkinCodec.sanitizeList(raw.customRankingSkins as List<RankingSkin?>?).any { it.id == id }
    },
    seriesStreamPreferences =
      (raw.seriesStreamPreferences as Map<String?, SeriesStreamPreference?>?)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val cleanKey = k?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val cleanVal = v ?: return@mapNotNull null
          cleanKey to cleanVal.copy(seriesId = cleanVal.seriesId.ifBlank { cleanKey })
        }
        ?.toMap()
        .orEmpty(),
    updatedAtMs = if (raw.updatedAtMs <= 0L) System.currentTimeMillis() else raw.updatedAtMs,
  )
}

data class ProfileAccountSnapshot(
  val slotId: String = "profile_1",
  val profile: VistaUserProfile = VistaUserProfile(),
  val themeMode: String = ThemeMode.DARK.name,
  val accentColor: String = AccentColorOption.BLUE.name,
  val customAccentHue: Float? = null,
  val customAccentHex: String? = null,
  val savedCustomColors: List<String>? = null,
  val useGradientBackground: Boolean = false,
  val dockSurfaceStyle: String = BarSurfaceStyle.AMOLED.name,
  val navBarStyle: String = NavBarStyle.MODERN.name,
  val playerOverlayStyle: String = BarSurfaceStyle.AMOLED.name,
  val miniPlayerPipMode: Boolean = false,
  val dockShowLabels: Boolean = true,
  val controlsHideSeconds: Int = 5,
  val seekStepSeconds: Int = 10,
  val watchedThresholdPercent: Float = 98.0f,
  val viewLayoutMode: String = ViewLayoutMode.GRID.name,
  val offlineCacheEnabled: Boolean = true,
  val autoPipOnLeave: Boolean = true,
  val lastPlayedChannelId: String? = null,
  val addonManifestUrl: String = "",
  val addonName: String = "",
  val addonVersion: String = "",
  val addonClownIptvEnabled: Boolean = true,
  val addonJioTvPlusEnabled: Boolean = true,
  val addonOnlySelectedProviders: Boolean = false,
  val hiddenCategories: Set<String> = emptySet(),
  val hiddenProviders: Set<String> = emptySet(),
  val epgUrl: String = "",
  val epgLastUpdated: Long = 0L,
  val channelResolutions: Map<String, String> = emptyMap(),
  val smartAutoCategorization: Boolean = true,
  val uiScale: Float = 1.08f,
  val playerGesturesEnabled: Boolean = true,
  val doubleTapPlayPauseEnabled: Boolean = true,
  val swipeChannelSwitchEnabled: Boolean = true,
  val navBarActiveTabs: List<String> = emptyList(),
  val vodAddons: List<VodAddonConfig> = emptyList(),
  val libraryItems: List<VodLibraryItem> = emptyList(),
  val continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
  val downloadItems: List<VodDownloadItem> = emptyList(),
  val homeHeroStyle: String = HomeHeroStyle.CURVED_SHEET.name,
  val homeHeroCatalogId: String = "hero_mixed_trending",
  val vodWatchStatuses: Map<String, String> = emptyMap(),
  val watchedEpisodeIds: Set<String> = emptySet(),
  val catalogRowStyles: Map<String, String> = emptyMap(),
  val homeFeedRows: List<HomeFeedRowPref> = emptyList(),
  val hiddenHomeCatalogIds: Set<String>? = emptySet(),
  val tmdbApiKey: String = "",
  val fanartApiKey: String? = "",
  val omdbApiKey: String? = "",
  val subtitleStyle: SubtitleStyleConfig? = null,
  val showStreamSourceLogos: Boolean = true,
  val favoriteActors: List<VodCastMember> = emptyList(),
  val favoriteEntities: List<TmdbProductionEntity> = emptyList(),
  val entityHomeLayout: String = EntityHomeLayoutOption.BANNER.name,
  val catalogSize: String = CatalogSizeOption.MID.name,
  val catalogCornerRadiusDp: Float? = 14f,
  val globalStreamFormat: StreamFormatConfig = StreamFormatConfig(),
  val perAddonStreamFormats: Map<String, StreamFormatConfig> = emptyMap(),
  val cloudStreamRepos: List<CloudStreamRepo> = emptyList(),
  val cloudStreamExtensions: List<CloudStreamExtension> = emptyList(),
  val skipButtonsEnabled: Boolean? = true,
  val autoSkipIntroEnabled: Boolean? = false,
  val showPosterTitles: Boolean? = true,
  val showHomeCardType: Boolean? = true,
  val showHomeCardYear: Boolean? = true,
  val showHomeCardRating: Boolean? = true,
  val hideHomeCardMetadata: Boolean? = false,
  val progressBarStyle: String? = ProgressBarStyle.THUMB.name,
  val progressBarColorMode: String? = ProgressBarColorMode.ACCENT.name,
  val progressBarThicknessPercent: Int? = 100,
  val progressBarKnobStyle: String? = ProgressBarKnobStyle.WITH_STYLE.name,
  val progressBarRightTimeMode: String? = ProgressBarRightTimeMode.TOTAL_LENGTH.name,
  val showHomeContinueWatching: Boolean? = true,
  val showHomeLiveNow: Boolean? = true,
  val showHomeActors: Boolean? = true,
  val showHomePlatforms: Boolean? = true,
  val showHomeProductionHouses: Boolean? = true,
  val homeCatalogLayout: String? = HomeCatalogLayoutOption.POSTER_ROW.name,
  val episodeCardStyle: String? = EpisodeCardStyleOption.CARDS.name,
  val homeSectionOrder: List<String>? = emptyList(),
  val customRankingSkins: List<RankingSkin>? = emptyList(),
  val activeRankingSkinId: String? = null,
  val seriesStreamPreferences: Map<String, SeriesStreamPreference> = emptyMap(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class MultiProfileStore(
  val version: Int = 1,
  val activeSlotId: String = "profile_1",
  val slots: List<ProfileAccountSnapshot> = emptyList(),
)

object ProfileBackupStorage {
  private const val LOCAL_FILE_NAME = "vista_profiles_store.json"
  private const val DOWNLOADS_FILE_NAME = "vista_tv_profiles_v1.json"
  private val gson: Gson = GsonBuilder().create()

  fun encodeStore(store: MultiProfileStore): String = gson.toJson(store)

  @Suppress("USELESS_CAST", "UNNECESSARY_SAFE_CALL")
  fun decodeStore(rawJson: String?): MultiProfileStore? {
    val trimmed = rawJson?.trim().orEmpty()
    if (trimmed.isBlank()) return null
    return runCatching {
      val parsed = gson.fromJson(trimmed, MultiProfileStore::class.java) ?: return null
      val validSlots =
        (parsed.slots as List<ProfileAccountSnapshot?>?)
          .orEmpty()
          .mapNotNull(::sanitizeProfileSnapshot)
          .distinctBy { it.slotId }
          .take(MAX_PROFILE_SLOTS)
      if (validSlots.isEmpty()) return null
      val rawActiveId = (parsed.activeSlotId as String?)?.trim()
      val activeId =
        rawActiveId?.takeIf { id -> validSlots.any { it.slotId == id } }
          ?: validSlots.first().slotId
      MultiProfileStore(version = if (parsed.version <= 0) 1 else parsed.version, activeSlotId = activeId, slots = validSlots)
    }.getOrNull()
  }

  fun writeBackup(context: Context, store: MultiProfileStore) {
    if (store.slots.isEmpty()) return
    val json = encodeStore(store)
    runCatching {
      val tmp = File(context.filesDir, "$LOCAL_FILE_NAME.tmp")
      val dst = File(context.filesDir, LOCAL_FILE_NAME)
      tmp.writeText(json, Charsets.UTF_8)
      if (!tmp.renameTo(dst)) {
        dst.writeText(json, Charsets.UTF_8)
        tmp.delete()
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      writeScopedDownloadsBackup(context, json)
    }
  }

  fun readBackup(context: Context): MultiProfileStore? {
    val localRaw =
      runCatching {
        val file = File(context.filesDir, LOCAL_FILE_NAME)
        if (file.exists() && file.canRead()) file.readText(Charsets.UTF_8) else null
      }.getOrNull()
    decodeStore(localRaw)?.let { return it }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val downloadsRaw = readScopedDownloadsBackup(context)
      decodeStore(downloadsRaw)?.let { return it }
    }
    return null
  }

  private fun writeScopedDownloadsBackup(context: Context, json: String) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
      val resolver = context.contentResolver
      val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
      val existingUri = findDownloadsBackupUri(context)
      if (existingUri != null) {
        val wrote =
          runCatching {
            resolver.openOutputStream(existingUri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
              it.write(json)
            }
          }.isSuccess
        if (wrote) return
      }
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, DOWNLOADS_FILE_NAME)
          put(MediaStore.Downloads.MIME_TYPE, "application/json")
          put(
            MediaStore.Downloads.RELATIVE_PATH,
            "${Environment.DIRECTORY_DOWNLOADS}/VistaTV",
          )
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
      val inserted = resolver.insert(collection, values) ?: return
      resolver.openOutputStream(inserted)?.bufferedWriter(Charsets.UTF_8)?.use {
        it.write(json)
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(inserted, values, null, null)
    }
  }

  private fun readScopedDownloadsBackup(context: Context): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
      val uri = findDownloadsBackupUri(context) ?: return null
      context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
        it.readText()
      }
    }.getOrNull()
  }

  private fun findDownloadsBackupUri(context: Context): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val resolver = context.contentResolver
    val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
    val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
    val args = arrayOf(DOWNLOADS_FILE_NAME)
    return resolver.query(collection, projection, selection, args, "${MediaStore.Downloads.DATE_MODIFIED} DESC")?.use { cursor ->
      if (cursor.moveToFirst()) {
        val id = cursor.getLong(0)
        ContentUris.withAppendedId(collection, id)
      } else {
        null
      }
    }
  }
}

data class VistaVaultBackup(
  val magic: String = MAGIC_HEADER,
  val version: Int = CURRENT_VERSION,
  val exportedAtMs: Long = System.currentTimeMillis(),
  val profile: VistaUserProfile = VistaUserProfile(),
  val themeMode: String? = null,
  val accentColor: String? = null,
  val customAccentHue: Float? = null,
  val customAccentHex: String? = null,
  val savedCustomColors: List<String> = emptyList(),
  val homeHeroStyle: String? = null,
  val progressBarStyle: String? = null,
  val progressBarColorMode: String? = null,
  val progressBarThicknessPercent: Int? = null,
  val progressBarKnobStyle: String? = null,
  val progressBarRightTimeMode: String? = null,
  val showHomeContinueWatching: Boolean? = null,
  val showHomeLiveNow: Boolean? = null,
  val showHomeActors: Boolean? = null,
  val showHomePlatforms: Boolean? = null,
  val showHomeProductionHouses: Boolean? = null,
  val homeCatalogLayout: String? = null,
  val episodeCardStyle: String? = null,
  val homeSectionOrder: List<String>? = null,
  val customRankingSkins: List<RankingSkin>? = null,
  val activeRankingSkinId: String? = null,
  val tmdbApiKey: String? = null,
  val vodAddons: List<VodAddonConfig> = emptyList(),
  val libraryItems: List<VodLibraryItem> = emptyList(),
  val continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
  val downloadItems: List<VodDownloadItem> = emptyList(),
  val vodWatchStatuses: Map<String, String> = emptyMap(),
  val watchedEpisodeIds: Set<String> = emptySet(),
) {
  companion object {
    const val MAGIC_HEADER = "VISTA_TV_VAULT"
    const val CURRENT_VERSION = 1
  }
}

object VistaVaultSerializer {
  private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

  fun encode(backup: VistaVaultBackup): String = gson.toJson(backup)

  fun decode(rawJson: String): Result<VistaVaultBackup> {
    val trimmed = rawJson.trim()
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("The selected vault file is empty."))
    }
    return runCatching {
      val parsed = gson.fromJson(trimmed, VistaVaultBackup::class.java)
        ?: throw IllegalArgumentException("Unrecognized vault file format.")
      if (parsed.magic != VistaVaultBackup.MAGIC_HEADER) {
        throw IllegalArgumentException("This file is not a valid Vista TV .vault backup.")
      }
      // Re-normalize potentially missing fields from older exports
      val safeProfile = sanitizeUserProfile(parsed.profile as VistaUserProfile?)
      parsed.copy(
        profile = safeProfile,
        vodAddons = (parsed.vodAddons as List<VodAddonConfig>?)?.filterNotNull().orEmpty(),
        libraryItems = (parsed.libraryItems as List<VodLibraryItem>?)?.filterNotNull().orEmpty(),
        continueWatchingItems = (parsed.continueWatchingItems as List<ContinueWatchingItem>?)?.filterNotNull().orEmpty(),
        downloadItems = (parsed.downloadItems as List<VodDownloadItem>?)?.filterNotNull().orEmpty(),
        vodWatchStatuses =
          (parsed.vodWatchStatuses as Map<String?, String?>?)
            ?.entries
            ?.mapNotNull { (k, v) -> if (k != null && v != null) k to v else null }
            ?.toMap()
            .orEmpty(),
        watchedEpisodeIds = (parsed.watchedEpisodeIds as Set<String>?)?.filterNotNull()?.toSet().orEmpty(),
      )
    }
  }
}

object ProfilePhotoStorage {
  private const val MAX_BASE64_BYTES = 180_000

  fun copyPickedMediaToInternalStorage(context: Context, uri: Uri): Pair<String, String?>? {
    return runCatching {
      val resolver = context.contentResolver
      val mimeType = resolver.getType(uri)?.lowercase().orEmpty()
      val ext =
        when {
          mimeType.contains("gif") -> "gif"
          mimeType.contains("png") -> "png"
          mimeType.contains("webp") -> "webp"
          else -> "jpg"
        }
      val avatarDir = File(context.filesDir, "profile_avatars").apply { mkdirs() }
      // Prune previous avatar files so local storage remains light
      avatarDir.listFiles()?.forEach { old -> runCatching { old.delete() } }
      val destFile = File(avatarDir, "avatar_${UUID.randomUUID()}.$ext")
      resolver.openInputStream(uri)?.use { input ->
        destFile.outputStream().use { output ->
          input.copyTo(output)
        }
      } ?: return null
      val bytes = destFile.readBytes()
      val b64 =
        if (bytes.size <= MAX_BASE64_BYTES) {
          Base64.encodeToString(bytes, Base64.NO_WRAP)
        } else {
          null
        }
      destFile.absolutePath to b64
    }.getOrNull()
  }

  fun restorePhotoFromBase64(context: Context, base64: String?): String? {
    if (base64.isNullOrBlank()) return null
    return runCatching {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      if (bytes.isEmpty()) return null
      val isGif =
        bytes.size >= 6 &&
          bytes[0] == 'G'.code.toByte() &&
          bytes[1] == 'I'.code.toByte() &&
          bytes[2] == 'F'.code.toByte()
      val isPng =
        bytes.size >= 4 &&
          bytes[0] == 0x89.toByte() &&
          bytes[1] == 'P'.code.toByte() &&
          bytes[2] == 'N'.code.toByte()
      val ext =
        when {
          isGif -> "gif"
          isPng -> "png"
          else -> "jpg"
        }
      val avatarDir = File(context.filesDir, "profile_avatars").apply { mkdirs() }
      avatarDir.listFiles()?.forEach { old -> runCatching { old.delete() } }
      val destFile = File(avatarDir, "avatar_${UUID.randomUUID()}.$ext")
      destFile.writeBytes(bytes)
      destFile.absolutePath
    }.getOrNull()
  }
}
