package com.example.data.repository

import com.example.data.addon.CncVerseDefaults
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioAddonException
import com.example.data.addon.StremioCatalog
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.TvDao
import com.example.data.model.Channel
import com.example.data.model.ChannelSourceType
import com.example.data.model.EpgProgram
import com.example.data.model.PlaylistSource
import com.example.data.parser.ChannelNameCleaner
import com.example.data.parser.DefaultManifestCatalog
import com.example.data.parser.EpgScheduleBuilder
import com.example.data.parser.EpgSyncResult
import com.example.data.parser.M3uParser
import com.example.data.parser.UniversalChannelCategorizer
import com.example.data.parser.XmltvParser
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface SyncResult {
  data class Success(val playlistName: String, val channelCount: Int) : SyncResult
  data class Error(val message: String) : SyncResult
}

sealed interface AddonSyncResult {
  data class Success(
    val addonName: String,
    val addonVersion: String,
    val catalogCount: Int,
    val channelCount: Int,
    val note: String? = null,
    val logoUrl: String? = null,
  ) : AddonSyncResult

  data class ProfileRequired(
    val portalUrl: String,
    val message: String,
  ) : AddonSyncResult

  data class Error(val message: String) : AddonSyncResult
}

class TvRepository(
  private val tvDao: TvDao,
  private val addonClient: StremioAddonClient = StremioAddonClient(),
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .dns(com.example.data.AppDns.dns)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .build()
      .also { ok ->
        com.example.data.AppDns.registerResetHook("tv_repository") {
          ok.connectionPool.evictAll()
        }
      },
) {

  val playlistsFlow: Flow<List<PlaylistSource>> =
    tvDao.observePlaylists().map { entities ->
      entities.map { entity ->
        PlaylistSource(
          id = entity.id,
          name = entity.name,
          manifestUrl = entity.manifestUrl,
          channelCount = entity.channelCount,
          lastSyncedAt = entity.lastSyncedAt,
          isActive = entity.isActive,
          isBuiltIn = entity.isBuiltIn,
          sourceType =
            runCatching { ChannelSourceType.valueOf(entity.sourceType) }
              .getOrDefault(ChannelSourceType.M3U),
          addonVersion = entity.addonVersion,
        )
      }
    }

  val channelsFlow: Flow<List<Channel>> =
    tvDao.observeActiveChannels()
      .map { channels ->
        val now = System.currentTimeMillis()
        channels.map { it.toDomain(now) }
      }
      .flowOn(Dispatchers.Default)

  val favoriteChannelsFlow: Flow<List<Channel>> =
    tvDao.observeFavoriteChannels()
      .map { channels ->
        val now = System.currentTimeMillis()
        channels.map { it.toDomain(now) }
      }
      .flowOn(Dispatchers.Default)

  val recentlyWatchedFlow: Flow<List<Channel>> =
    tvDao.observeRecentlyWatched()
      .map { channels ->
        val now = System.currentTimeMillis()
        channels.map { it.toDomain(now) }
      }
      .flowOn(Dispatchers.Default)

  val hiddenChannelsFlow: Flow<List<Channel>> =
    tvDao.observeHiddenChannels()
      .map { channels ->
        val now = System.currentTimeMillis()
        channels.map { it.toDomain(now) }
      }
      .flowOn(Dispatchers.Default)

  val epgProgramsFlow: Flow<Map<String, List<EpgProgram>>> =
    tvDao.observeAllPrograms()
      .map { entities ->
        entities
          .map { e ->
            EpgProgram(
              id = e.id,
              channelId = e.channelId,
              channelNumber = e.channelNumber,
              title = e.title,
              description = e.description,
              category = e.category,
              startTimeMs = e.startTimeMs,
              endTimeMs = e.endTimeMs,
            )
          }
          .groupBy { it.channelId }
      }
      .flowOn(Dispatchers.Default)

  suspend fun syncEpgFromUrl(rawUrl: String): EpgSyncResult =
    withContext(Dispatchers.IO) {
      val trimmed = rawUrl.trim()
      if (trimmed.isBlank()) {
        tvDao.deleteAllPrograms()
        return@withContext EpgSyncResult.Success(programCount = 0, matchedChannelCount = 0)
      }
      if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
        return@withContext EpgSyncResult.Error("Enter a valid http:// or https:// XMLTV EPG URL.")
      }
      val activeEntities = tvDao.observeActiveChannels().firstOrNull().orEmpty()
      if (activeEntities.isEmpty()) {
        return@withContext EpgSyncResult.Error("Load channels first before syncing EPG data.")
      }
      try {
        val request =
          Request.Builder()
            .url(trimmed)
            .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
            .build()
        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            return@withContext EpgSyncResult.Error("EPG server returned HTTP ${response.code}.")
          }
          val body = response.body ?: return@withContext EpgSyncResult.Error("Empty EPG response.")
          val (programs, matchedChannels) =
            body.byteStream().use { stream ->
              XmltvParser.parse(stream, activeEntities)
            }
          if (programs.isEmpty()) {
            return@withContext EpgSyncResult.Error(
              "No matching programs found for your channels in this EPG feed."
            )
          }
          tvDao.replaceAllPrograms(programs)
          EpgSyncResult.Success(programCount = programs.size, matchedChannelCount = matchedChannels)
        }
      } catch (e: Exception) {
        EpgSyncResult.Error("Failed to sync EPG: ${e.localizedMessage ?: "Network/parse error"}")
      }
    }

  suspend fun ensureSeededAndFreshEpg() =
    withContext(Dispatchers.IO) {
      // Remove legacy built-in dummy channels so only real addon / M3U sources appear
      val legacyBuiltIn = tvDao.getPlaylistByUrl(DefaultManifestCatalog.BUILT_IN_MANIFEST_URL)
      if (legacyBuiltIn != null) {
        tvDao.deleteProgramsForPlaylist(legacyBuiltIn.id)
        tvDao.deleteChannelsForPlaylist(legacyBuiltIn.id)
        tvDao.deletePlaylistById(legacyBuiltIn.id)
      }
    }

  /**
   * Connects to a Stremio Live TV addon (such as CNCVerse Bridge `/u/<profileId>/manifest.json`
   * or a local bridge URL), loads all Live TV catalogs (with full pagination & genre sweeps),
   * resolves provider logos cleanly, and assigns unique collision-free channel numbers.
   */
  suspend fun syncStremioAddon(
    rawManifestUrl: String,
    includeClownIptv: Boolean,
    includeJioTvPlus: Boolean,
    onlySelectedProviders: Boolean,
  ): AddonSyncResult =
    withContext(Dispatchers.IO) {
      val normalizedUrl = addonClient.normalizeManifestUrl(rawManifestUrl)
      if (normalizedUrl.isBlank()) {
        return@withContext AddonSyncResult.Error("Please enter a Stremio manifest.json URL.")
      }

      if (CncVerseDefaults.isPortalUrlMissingProfile(normalizedUrl)) {
        return@withContext AddonSyncResult.ProfileRequired(
          portalUrl = CncVerseDefaults.DEFAULT_PORTAL_URL,
          message =
            "CNCVerse requires a personal profile link (/u/<profileId>/manifest.json). Tap 'Configure CNCVerse Portal' below to activate your profile automatically.",
        )
      }

      val manifestResult = addonClient.fetchManifest(normalizedUrl)
      val manifest =
        manifestResult.getOrElse { error ->
          if ((error as? StremioAddonException)?.errorCode == "profile_required") {
            return@withContext AddonSyncResult.ProfileRequired(
              portalUrl = CncVerseDefaults.DEFAULT_PORTAL_URL,
              message = error.localizedMessage ?: "CNCVerse profile URL required.",
            )
          }
          return@withContext AddonSyncResult.Error(
            error.localizedMessage ?: "Failed to load addon manifest."
          )
        }

      if (manifest.catalogs.isEmpty()) {
        return@withContext AddonSyncResult.Error(
          "Addon '${manifest.name.ifBlank { manifest.id }}' loaded, but no catalogs are enabled in this profile. Enable Live TV / JioTVPlus / Clown IPTV in CNCVerse Portal."
        )
      }

      val baseUrl = addonClient.extractBaseUrl(normalizedUrl)
      val liveCatalogs = manifest.catalogs.filter { CncVerseDefaults.isLiveTvCatalog(it) }
      val baseCatalogs = liveCatalogs.ifEmpty { manifest.catalogs }

      var filterNote: String? = null
      val selectedCatalogs: List<StremioCatalog> =
        if (onlySelectedProviders && (includeClownIptv || includeJioTvPlus)) {
          val providerMatched =
            baseCatalogs.filter { catalog ->
              CncVerseDefaults.matchesProvider(
                catalog = catalog,
                includeClownIptv = includeClownIptv,
                includeJioTvPlus = includeJioTvPlus,
              )
            }
          if (providerMatched.isNotEmpty()) {
            val activeLabels =
              buildList {
                if (includeClownIptv) add("Clown IPTV")
                if (includeJioTvPlus) add("JioTVPlus")
              }.joinToString(" + ")
            filterNote = "Filtered to $activeLabels (${providerMatched.size} catalogs)"
            providerMatched
          } else {
            filterNote = "Loaded all ${baseCatalogs.size} Live TV catalogs from manifest"
            baseCatalogs
          }
        } else {
          filterNote = "All ${baseCatalogs.size} Live TV sources enabled"
          baseCatalogs
        }

      val existing = tvDao.getPlaylistByUrl(normalizedUrl)
      val playlistId =
        tvDao.upsertPlaylist(
          PlaylistSourceEntity(
            id = existing?.id ?: 0L,
            name = manifest.name.ifBlank { "Stremio Addon" },
            manifestUrl = normalizedUrl,
            channelCount = existing?.channelCount ?: 0,
            lastSyncedAt = System.currentTimeMillis(),
            isActive = true,
            isBuiltIn = false,
            cachedRawM3u = "",
            sourceType = ChannelSourceType.STREMIO.name,
            addonVersion = manifest.version.ifBlank { null },
          )
        )

      val priorStates = tvDao.getChannelUserStates(playlistId).associateBy { it.id }
      val providerAllocators = mutableMapOf<String, ChannelNumberAllocator>()

      val channelEntities = mutableListOf<ChannelEntity>()
      val seenMetaIds = mutableSetOf<String>()
      var successfulCatalogCount = 0
      var lastCatalogError: String? = null

      val catalogResults =
        coroutineScope {
          selectedCatalogs.map { catalog ->
            async {
              catalog to
                addonClient.fetchCatalog(
                  baseUrl = baseUrl,
                  type = catalog.type,
                  catalogId = catalog.id,
                  extra = catalog.extra,
                )
            }
          }.awaitAll()
        }

      for ((catalog, catResult) in catalogResults) {
        val metas =
          catResult.getOrNull() ?: run {
            lastCatalogError = catResult.exceptionOrNull()?.localizedMessage
            continue
          }
        successfulCatalogCount++
        val providerLabel = CncVerseDefaults.providerLabel(catalog)
        val fallbackCategory = cleanCategoryName(catalog.name, providerLabel)

        // Independent serial channel numbering (1, 2, 3...) for each source/provider
        val allocator =
          providerAllocators.getOrPut(providerLabel) {
            ChannelNumberAllocator(mutableSetOf(), defaultStart = 1)
          }

        for (meta in metas) {
          val uniqueKey = "${meta.id}|${catalog.type}"
          if (!seenMetaIds.add(uniqueKey)) continue

          val stableId = hashId("stremio|$baseUrl|${catalog.type}|${meta.id}")
          val prior = priorStates[stableId]
          val resolvedNumber = allocator.allocate(preferred = null)

          val rawGenre =
            meta.genres
              ?.firstOrNull {
                val clean = it.trim()
                clean.isNotBlank() &&
                  !clean.equals("all", ignoreCase = true) &&
                  !clean.equals("live tv", ignoreCase = true) &&
                  !clean.equals(providerLabel, ignoreCase = true)
              }
              ?.trim()
              ?: fallbackCategory
          val logo =
            addonClient.resolveImageUrl(meta.logo, baseUrl)
              ?: addonClient.resolveImageUrl(meta.poster, baseUrl)
              ?: addonClient.resolveImageUrl(meta.background, baseUrl)
              ?: addonClient.resolveImageUrl(meta.thumbnail, baseUrl)
          val category =
            UniversalChannelCategorizer.resolveSafeOriginalGroup(rawGenre, meta.name)

          channelEntities.add(
            ChannelEntity(
              id = stableId,
              number = resolvedNumber,
              name = meta.name.trim(),
              streamUrl = "", // Resolved lazily via fetchStreams() when tapped
              logoUrl = logo,
              groupTitle = category,
              tvgId = meta.id,
              language = "Live",
              playlistId = playlistId,
              isFavorite = prior?.isFavorite ?: false,
              lastWatchedAt = prior?.lastWatchedAt ?: 0L,
              sourceType = ChannelSourceType.STREMIO.name,
              addonBaseUrl = baseUrl,
              addonMediaType = catalog.type.ifBlank { "tv" },
              addonMetaId = meta.id,
              providerTag = providerLabel,
              isHidden = prior?.isHidden ?: false,
              description = meta.description?.trim()?.takeIf { it.isNotBlank() },
            )
          )
        }
      }

      if (channelEntities.isEmpty()) {
        val reason = lastCatalogError?.let { " ($it)" }.orEmpty()
        return@withContext AddonSyncResult.Error(
          "Connected to ${manifest.name.ifBlank { "addon" }}, but no live TV channels were returned from the selected catalogs$reason."
        )
      }

      val now = System.currentTimeMillis()
      tvDao.upsertPlaylist(
        PlaylistSourceEntity(
          id = playlistId,
          name = manifest.name.ifBlank { "Stremio Addon" },
          manifestUrl = normalizedUrl,
          channelCount = channelEntities.size,
          lastSyncedAt = now,
          isActive = true,
          isBuiltIn = false,
          cachedRawM3u = "",
          sourceType = ChannelSourceType.STREMIO.name,
          addonVersion = manifest.version.ifBlank { null },
        )
      )

      // Store channels cleanly in Room; Guide schedule renders lazily without 24k EPG rows
      tvDao.replacePlaylistData(playlistId, channelEntities, emptyList())

      AddonSyncResult.Success(
        addonName = manifest.name.ifBlank { manifest.id },
        addonVersion = manifest.version.ifBlank { "1.0" },
        catalogCount = successfulCatalogCount,
        channelCount = channelEntities.size,
        note = filterNote,
        logoUrl = addonClient.resolveManifestLogoUrl(manifest, normalizedUrl),
      )
    }

  /**
   * Resolves live stream URLs and proxy headers for a Stremio addon channel.
   */
  suspend fun resolveAddonStreams(
    channel: Channel,
    forceRefresh: Boolean = false,
  ): Result<List<ResolvedStream>> {
    val baseUrl = channel.addonBaseUrl
    val mediaType = channel.addonMediaType ?: "tv"
    val metaId = channel.addonMetaId ?: channel.tvgId
    if (baseUrl.isNullOrBlank() || metaId.isBlank()) {
      return Result.failure(IllegalStateException("Channel is missing Stremio addon metadata."))
    }
    return addonClient.fetchStreams(
      baseUrl = baseUrl,
      type = mediaType,
      channelId = metaId,
      forceRefresh = forceRefresh,
    )
  }

  fun invalidateAddonStreamCache(channel: Channel) {
    val baseUrl = channel.addonBaseUrl ?: return
    val mediaType = channel.addonMediaType ?: "tv"
    val metaId = channel.addonMetaId ?: channel.tvgId
    if (metaId.isNotBlank()) {
      addonClient.invalidateStreamCache(baseUrl, mediaType, metaId)
    }
  }

  suspend fun importM3uFromUrl(name: String, url: String): SyncResult =
    withContext(Dispatchers.IO) {
      val trimmedUrl = url.trim()
      if (!trimmedUrl.startsWith("http://", true) && !trimmedUrl.startsWith("https://", true)) {
        return@withContext SyncResult.Error("Please enter a valid http:// or https:// M3U manifest URL.")
      }
      val rawM3u =
        try {
          val request =
            Request.Builder()
              .url(trimmedUrl)
              .header("User-Agent", StremioAddonClient.BROWSER_USER_AGENT)
              .build()
          httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              return@withContext SyncResult.Error("Server returned HTTP ${response.code}.")
            }
            response.body?.string().orEmpty()
          }
        } catch (e: IOException) {
          return@withContext SyncResult.Error(
            "Unable to download M3U manifest: ${e.localizedMessage ?: "Network error"}"
          )
        }

      importRawM3u(
        name =
          name.ifBlank {
            trimmedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Custom M3U" }
          },
        manifestUrl = trimmedUrl,
        rawM3u = rawM3u,
        isBuiltIn = false,
      )
    }

  suspend fun importRawM3u(
    name: String,
    manifestUrl: String,
    rawM3u: String,
    isBuiltIn: Boolean = false,
  ): SyncResult =
    withContext(Dispatchers.IO) {
      val parsed = M3uParser.parse(rawM3u, startingChannelNumber = 1)
      if (parsed.isEmpty()) {
        return@withContext SyncResult.Error(
          "No playable stream entries (#EXTINF + stream URL) were found in this manifest."
        )
      }
      val now = System.currentTimeMillis()
      val existing = tvDao.getPlaylistByUrl(manifestUrl)
      val playlistId =
        tvDao.upsertPlaylist(
          PlaylistSourceEntity(
            id = existing?.id ?: 0L,
            name = name.trim().ifBlank { "Imported M3U" },
            manifestUrl = manifestUrl,
            channelCount = parsed.size,
            lastSyncedAt = now,
            isActive = true,
            isBuiltIn = existing?.isBuiltIn ?: isBuiltIn,
            cachedRawM3u = rawM3u,
            sourceType = ChannelSourceType.M3U.name,
          )
        )

      val priorStates = tvDao.getChannelUserStates(playlistId).associateBy { it.id }
      // Each M3U playlist source keeps its own serial channel numbers starting at 1
      val allocator = ChannelNumberAllocator(mutableSetOf(), defaultStart = 1)

      val channelEntities =
        parsed.map { p ->
          val prior = priorStates[p.id]
          ChannelEntity(
            id = p.id,
            number = allocator.allocate(preferred = null),
            name = p.name,
            streamUrl = p.streamUrl,
            logoUrl = p.logoUrl,
            groupTitle =
              UniversalChannelCategorizer.resolveSafeOriginalGroup(p.originalGroup, p.name),
            tvgId = p.tvgId,
            language = p.language,
            playlistId = playlistId,
            isFavorite = prior?.isFavorite ?: false,
            lastWatchedAt = prior?.lastWatchedAt ?: 0L,
            sourceType = ChannelSourceType.M3U.name,
            providerTag = name.trim().ifBlank { "M3U Playlist" },
            isHidden = prior?.isHidden ?: false,
          )
        }
      tvDao.replacePlaylistData(playlistId, channelEntities, emptyList())
      SyncResult.Success(playlistName = name, channelCount = parsed.size)
    }

  suspend fun syncPlaylist(playlistId: Long): SyncResult =
    withContext(Dispatchers.IO) {
      val playlist =
        tvDao.getPlaylistById(playlistId)
          ?: return@withContext SyncResult.Error("Playlist source not found.")
      if (playlist.sourceType == ChannelSourceType.STREMIO.name) {
        return@withContext when (
          val addonRes =
            syncStremioAddon(
              rawManifestUrl = playlist.manifestUrl,
              includeClownIptv = true,
              includeJioTvPlus = true,
              onlySelectedProviders = false,
            )
        ) {
          is AddonSyncResult.Success ->
            SyncResult.Success(addonRes.addonName, addonRes.channelCount)
          is AddonSyncResult.ProfileRequired -> SyncResult.Error(addonRes.message)
          is AddonSyncResult.Error -> SyncResult.Error(addonRes.message)
        }
      }
      if (playlist.manifestUrl == DefaultManifestCatalog.BUILT_IN_MANIFEST_URL) {
        return@withContext importRawM3u(
          name = playlist.name,
          manifestUrl = playlist.manifestUrl,
          rawM3u = DefaultManifestCatalog.bundledDefaultM3u,
          isBuiltIn = true,
        )
      }
      if (playlist.manifestUrl.startsWith("local://")) {
        return@withContext importRawM3u(
          name = playlist.name,
          manifestUrl = playlist.manifestUrl,
          rawM3u = playlist.cachedRawM3u,
          isBuiltIn = false,
        )
      }
      val liveResult = importM3uFromUrl(playlist.name, playlist.manifestUrl)
      if (liveResult is SyncResult.Error && playlist.cachedRawM3u.isNotBlank()) {
        val offlineReparse =
          importRawM3u(
            name = playlist.name,
            manifestUrl = playlist.manifestUrl,
            rawM3u = playlist.cachedRawM3u,
            isBuiltIn = playlist.isBuiltIn,
          )
        if (offlineReparse is SyncResult.Success) {
          return@withContext SyncResult.Success(
            playlistName = "${playlist.name} (Offline Cache)",
            channelCount = offlineReparse.channelCount,
          )
        }
      }
      liveResult
    }

  suspend fun togglePlaylistActive(playlistId: Long, active: Boolean) {
    tvDao.setPlaylistActive(playlistId, active)
  }

  suspend fun deletePlaylist(playlistId: Long) =
    withContext(Dispatchers.IO) {
      tvDao.deleteProgramsForPlaylist(playlistId)
      tvDao.deleteChannelsForPlaylist(playlistId)
      tvDao.deletePlaylistById(playlistId)
    }

  suspend fun toggleFavorite(channelId: String, currentlyFavorite: Boolean) {
    tvDao.setFavorite(channelId, !currentlyFavorite)
  }

  suspend fun setChannelHidden(channelId: String, hidden: Boolean) {
    tvDao.setChannelHidden(channelId, hidden)
  }

  suspend fun unhideAllChannels() {
    tvDao.unhideAllChannels()
  }

  suspend fun markChannelWatched(channelId: String) {
    tvDao.setLastWatched(channelId, System.currentTimeMillis())
  }

  private fun cleanCategoryName(rawCatalogName: String, providerLabel: String): String {
    val cleaned =
      rawCatalogName
        .replace(Regex("\\s*\\(tv\\)$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("(?i)(clown\\s*iptv|jiotv\\+|jiotvplus|jio\\s*tv\\s*\\+?|[-–|:]+) *"), " ")
        .trim()
    return cleaned.ifBlank { providerLabel.ifBlank { "General" } }
  }

  private fun normalizeCategory(
    raw: String,
    channelName: String,
    providerLabel: String,
    tvgId: String = "",
    logoUrl: String? = null,
  ): String {
    // Split multi-category labels (e.g. "Animation, Kids, Movies" or "Kids & Family") to a single specific label
    val firstToken =
      raw.split(Regex("[,;/&+|]+"))
        .map { it.trim() }
        .firstOrNull { token ->
          token.isNotBlank() &&
            !token.equals("all", ignoreCase = true) &&
            !token.equals("general", ignoreCase = true) &&
            !token.equals("live tv", ignoreCase = true) &&
            !token.equals("live", ignoreCase = true) &&
            !token.equals("tv", ignoreCase = true) &&
            !token.equals(providerLabel, ignoreCase = true)
        }
        .orEmpty()

    if (firstToken.isBlank()) {
      return UniversalChannelCategorizer.resolveSafeOriginalGroup(raw, channelName)
    }

    val candidate = firstToken
    val lower = candidate.lowercase()
    return when {
      lower == "animation" || lower == "anime" || lower == "animated" -> "Animation"
      lower.contains("kid") || lower.contains("cartoon") || lower.contains("child") || lower == "toon" -> "Kids"
      lower.contains("movie") || lower.contains("cinema") || lower.contains("film") -> "Movies"
      lower.contains("sport") -> "Sports"
      lower.contains("news") -> "News"
      lower.contains("music") || lower.contains("song") -> "Music"
      lower.contains("doc") || lower.contains("infotainment") || lower.contains("science") -> "Infotainment"
      lower.contains("devotion") || lower.contains("spirit") || lower.contains("relig") -> "Devotional"
      lower.contains("life") || lower.contains("food") || lower.contains("travel") -> "Lifestyle"
      lower.contains("business") || lower.contains("finance") -> "Business"
      lower.contains("edu") -> "Educational"
      lower.contains("comedy") -> "Comedy"
      lower.contains("ent") || lower.contains("gec") || lower.contains("drama") || lower.contains("family") -> "Entertainment"
      else -> candidate.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
  }

  private fun inferCategoryFromChannelName(channelName: String): String {
    val lower = channelName.lowercase()
    return when {
      lower.contains("sport") ||
        lower.contains("cricket") ||
        lower.contains("ten ") ||
        lower.contains("espn") ||
        lower.contains("sony ten") ||
        lower.contains("star sports") ||
        lower.contains("eurosport") ||
        lower.contains("f1") ||
        lower.contains("football") -> "Sports"
      lower.contains("news") ||
        lower.contains("aaj tak") ||
        lower.contains("ndtv") ||
        lower.contains("cnbc") ||
        lower.contains("republic") ||
        lower.contains("times now") ||
        lower.contains("abp") ||
        lower.contains("wion") ||
        lower.contains("bbc world") ||
        lower.contains("cnn") ||
        lower.contains("zee news") ||
        lower.contains("samachar") ||
        lower.contains("khabar") -> "News"
      lower.contains("kids") ||
        lower.contains("cartoon") ||
        lower.contains("nick") ||
        lower.contains("pogo") ||
        lower.contains("disney") ||
        lower.contains("hungama") ||
        lower.contains("sonic") ||
        lower.contains("chutti") ||
        lower.contains("bal") -> "Kids"
      lower.contains("movie") ||
        lower.contains("cinema") ||
        lower.contains("pictures") ||
        lower.contains("flix") ||
        lower.contains("star gold") ||
        lower.contains("sony max") ||
        lower.contains("b4u movies") ||
        lower.contains("utv") ||
        lower.contains("filmy") -> "Movies"
      lower.contains("music") ||
        lower.contains("mtv") ||
        lower.contains("9xm") ||
        lower.contains("9x ") ||
        lower.contains("vh1") ||
        lower.contains("zing") ||
        lower.contains("mastiii") ||
        lower.contains("beats") -> "Music"
      lower.contains("discovery") ||
        lower.contains("history") ||
        lower.contains("nat geo") ||
        lower.contains("national geographic") ||
        lower.contains("animal planet") ||
        lower.contains("science") ||
        lower.contains("bbc earth") -> "Infotainment"
      lower.contains("aastha") ||
        lower.contains("sanskar") ||
        lower.contains("bhakti") ||
        lower.contains("devotional") ||
        lower.contains("satsang") ||
        lower.contains("peace") -> "Devotional"
      lower.contains("food") ||
        lower.contains("tlc") ||
        lower.contains("travel") ||
        lower.contains("fashion") ||
        lower.contains("living") -> "Lifestyle"
      lower.contains("business") || lower.contains("et now") || lower.contains("bloomberg") -> "Business"
      else -> "Entertainment"
    }
  }

  private fun hashId(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return bytes.take(8).joinToString("") { "%02x".format(it) }
  }

  private fun ChannelEntity.toDomain(nowMs: Long): Channel {
    val displayName = ChannelNameCleaner.getDisplayName(name)
    val safeOriginalGroup = UniversalChannelCategorizer.resolveSafeOriginalGroup(groupTitle, name)
    val subCat =
      UniversalChannelCategorizer.classify(
        originalName = name,
        originalGroup = safeOriginalGroup,
      )
    val slot =
      EpgScheduleBuilder.currentSlotFor(
        channelNumber = number,
        groupTitle = subCat,
        nowMs = nowMs,
        channelName = displayName,
        customDescription = description,
      )
    return Channel(
      id = id,
      number = number,
      name = displayName,
      streamUrl = streamUrl,
      logoUrl = logoUrl,
      groupTitle = safeOriginalGroup,
      tvgId = tvgId,
      language = language,
      playlistId = playlistId,
      isFavorite = isFavorite,
      lastWatchedAt = lastWatchedAt,
      currentProgramTitle = slot.title,
      currentProgramDescription = slot.description,
      programStartMs = slot.startTimeMs,
      programEndMs = slot.endTimeMs,
      sourceType =
        runCatching { ChannelSourceType.valueOf(sourceType) }
          .getOrDefault(ChannelSourceType.M3U),
      addonBaseUrl = addonBaseUrl,
      addonMediaType = addonMediaType,
      addonMetaId = addonMetaId,
      providerTag = providerTag,
      isHidden = isHidden,
      description = description,
      rawName = name,
      originalName = name,
      originalGroup = safeOriginalGroup,
      subCategory = subCat,
    )
  }
}

/**
 * Guarantees unique, strictly collision-free channel numbers across all sources.
 */
internal class ChannelNumberAllocator(
  private val usedNumbers: MutableSet<Int>,
  defaultStart: Int = 101,
) {
  private var cursor = defaultStart

  fun nextSequential(): Int = cursor

  fun jumpAtLeast(target: Int) {
    if (cursor < target) cursor = target
  }

  fun alignToNextHundred() {
    cursor = ((cursor / 100) + 1) * 100 + 1
  }

  fun allocate(preferred: Int? = null): Int {
    if (preferred != null && preferred in 1..99_999 && usedNumbers.add(preferred)) {
      return preferred
    }
    while (cursor in usedNumbers) {
      cursor++
    }
    usedNumbers.add(cursor)
    return cursor++
  }
}
