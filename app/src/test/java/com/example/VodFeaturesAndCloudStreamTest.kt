package com.example

import com.example.data.addon.CloudStreamClient
import com.example.data.addon.HomeFeedCatalogs
import com.example.data.addon.HomeFeedRowPref
import com.example.data.addon.ParsedStreamDetails
import com.example.data.addon.ResolvedStream
import com.example.data.addon.StreamFormatConfig
import com.example.data.addon.StreamFormatterLayout
import com.example.data.addon.TmdbEntityKind
import com.example.data.addon.TmdbProductionEntity
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamItem
import com.example.data.addon.VodStreamParser
import com.example.data.model.CatalogSizeOption
import com.example.data.model.ProfileBackupStorage
import com.example.data.model.sanitizeCloudStreamExtension
import com.example.data.model.sanitizeStreamFormatConfig
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VodFeaturesAndCloudStreamTest {

  private fun sampleStreamItem(sourceName: String = "Torrentio"): VodStreamItem {
    val details =
      ParsedStreamDetails(
        baseTitle = "Interstellar (2014)",
        resolutionBadge = "4K",
        resolutionRank = 2160,
        fileSizeBadge = "18.4 GB",
        audioLanguages = listOf("Hindi", "English"),
        codecBadge = "HEVC",
        hdrBadge = "DV · HDR10",
        providerName = sourceName,
        descriptionPreview = "18.4 GB · HEVC · Dolby Vision · Dual Audio",
      )
    return VodStreamItem(
      sourceName = sourceName,
      title = details.baseTitle,
      qualityBadge = details.resolutionBadge,
      formatLabel = "MKV",
      stream = ResolvedStream(label = sourceName, subtitle = "", url = "https://example.com/v.mkv", headers = emptyMap()),
      parsedDetails = details,
    )
  }

  @Test
  fun streamFormatterRespectsBadgeTogglesAndMinimalLayout() {
    val raw = sampleStreamItem()
    val custom =
      StreamFormatConfig(
        showResolution = false,
        showFileSize = false,
        showAudioLanguages = false,
        showCodec = true,
        showHdr = false,
        showProviderName = false,
        showDescriptionLine = true,
        layout = StreamFormatterLayout.MINIMAL,
      )
    val formatted = VodStreamParser.applyStreamFormatter(raw, custom)
    assertEquals("Stream", formatted.qualityBadge)
    assertNull(formatted.parsedDetails?.fileSizeBadge)
    assertTrue(formatted.parsedDetails?.audioLanguages.orEmpty().isEmpty())
    assertEquals("HEVC", formatted.parsedDetails?.codecBadge)
    assertNull(formatted.parsedDetails?.hdrBadge)
    assertEquals("", formatted.parsedDetails?.providerName)
    assertNull(formatted.parsedDetails?.descriptionPreview)
  }

  @Test
  fun streamFormatterAppliesPerAddonOverrideBeforeGlobalFallback() {
    val results =
      listOf(
        VodSourceResult(sourceName = "Torrentio", streams = listOf(sampleStreamItem("Torrentio"))),
        VodSourceResult(sourceName = "Comet", streams = listOf(sampleStreamItem("Comet"))),
      )
    val globalCfg = StreamFormatConfig(showFileSize = true, showCodec = true)
    val perAddon =
      mapOf(
        "Comet" to StreamFormatConfig(showFileSize = false, showCodec = false),
      )

    val formatted = VodStreamParser.applyStreamFormatterToResults(results, globalCfg, perAddon)
    val torrentioDetails = formatted[0].streams[0].parsedDetails!!
    val cometDetails = formatted[1].streams[0].parsedDetails!!

    assertEquals("18.4 GB", torrentioDetails.fileSizeBadge)
    assertEquals("HEVC", torrentioDetails.codecBadge)
    assertNull(cometDetails.fileSizeBadge)
    assertNull(cometDetails.codecBadge)
  }

  @Test
  fun cloudStreamClientResolvesUrlsAndParsesNativeCs3Plugins() {
    assertEquals(
      "https://raw.githubusercontent.com/owner/custom-repo/builds/repo.json",
      CloudStreamClient.resolveShortcodeOrUrl("owner/custom-repo"),
    )
    assertEquals(
      "https://raw.githubusercontent.com/hexated/cloudstream-extensions-hexated/builds/repo.json",
      CloudStreamClient.resolveShortcodeOrUrl("https://github.com/hexated/cloudstream-extensions-hexated"),
    )

    val repoJson =
      """
      {
        "name": "Sample Repo",
        "description": "Native .cs3 and HTTP extensions",
        "iconUrl": "icon.png",
        "pluginLists": ["plugins.json"]
      }
      """.trimIndent()
    val repoUrl = "https://example.com/builds/repo.json"
    val repo = CloudStreamClient.parseRepoJson(repoJson, repoUrl)
    assertEquals("Sample Repo", repo.name)
    assertEquals("https://example.com/builds/icon.png", repo.iconUrl)
    assertEquals(listOf("https://example.com/builds/plugins.json"), repo.pluginListUrls)

    val pluginsJson =
      """
      [
        {
          "name": "VegaMovies",
          "internalName": "VegaMoviesProvider",
          "url": "VegaMoviesProvider.cs3",
          "iconUrl": "vega.png",
          "description": "Movies & Series",
          "tvTypes": ["Movie", "TvSeries"],
          "language": "hi",
          "version": 4,
          "status": 1
        },
        {
          "name": "DisabledOne",
          "url": "https://disabled.example.com/x.cs3",
          "status": 0
        }
      ]
      """.trimIndent()
    val extensions = CloudStreamClient.parsePluginListJson(pluginsJson, repo, "https://example.com/builds/plugins.json")
    assertEquals(1, extensions.size)
    assertEquals("VegaMovies", extensions[0].name)
    assertEquals("https://example.com/builds/VegaMoviesProvider.cs3", extensions[0].url)
    assertEquals("https://example.com/builds/vega.png", extensions[0].iconUrl)
    assertEquals(listOf("Movie", "TvSeries"), extensions[0].tvTypes)
    assertEquals("hi", extensions[0].language)
    assertEquals(4, extensions[0].version)
    assertTrue(com.example.data.addon.CloudStreamPluginManager.isBinaryPluginUrl(extensions[0].url))

    val parsedManifest =
      com.example.data.addon.CloudStreamPluginManager.parsePluginManifestJson(
        """{"pluginClassName":"com.phisher98.VegaMoviesPlugin","name":"VegaMovies","version":4}"""
      )
    assertNotNull(parsedManifest)
    assertEquals("com.phisher98.VegaMoviesPlugin", parsedManifest!!.pluginClassName)
    assertEquals("4K", com.example.data.addon.CloudStreamPluginManager.qualityLabelFromInt(2160))
    assertEquals("1080p", com.example.data.addon.CloudStreamPluginManager.qualityLabelFromInt(1080))

    com.example.data.addon.AddonDiagnosticsStore.clear()
    com.example.data.addon.AddonDiagnosticsStore.record("VegaMovies", "No matching title", "CloudStream")
    assertEquals(1, com.example.data.addon.AddonDiagnosticsStore.entries.value.size)
    com.example.data.addon.AddonDiagnosticsStore.clear()
    assertTrue(com.example.data.addon.AddonDiagnosticsStore.entries.value.isEmpty())
  }

  @Test
  fun homeFeedCatalogsGroupSourcesAndPreserveCustomRows() {
    assertEquals("CNC", HomeFeedCatalogs.normalizeSourceGroupLabel("CNCVerse Bridge"))
    assertEquals("PenguPlay", HomeFeedCatalogs.normalizeSourceGroupLabel("PenguPlay HD"))
    assertEquals("Cinemeta", HomeFeedCatalogs.normalizeSourceGroupLabel("Cinemeta v3"))
    assertEquals("Vista TV", HomeFeedCatalogs.normalizeSourceGroupLabel("   "))

    val studio = TmdbProductionEntity(id = 420, name = "Marvel Studios", kind = TmdbEntityKind.COMPANY)
    assertEquals("company_420", studio.pinnedRowId())

    val platform = TmdbProductionEntity(id = 213, name = "Netflix", kind = TmdbEntityKind.PLATFORM)
    assertEquals("platform_213", platform.pinnedRowId())

    val customRow =
      HomeFeedRowPref(
        id = HomeFeedCatalogs.addonCatalogRowId("https://cnc.example.com/manifest.json", "movie", "cnc_hits"),
        title = "CNC Hits",
        enabled = true,
        sourceName = "CNCVerse",
        addonManifestUrl = "https://cnc.example.com/manifest.json",
        catalogType = "movie",
        catalogId = "cnc_hits",
      )
    val merged = HomeFeedCatalogs.mergeWithDefaults(listOf(customRow))
    assertTrue(merged.first().id == customRow.id)
    assertTrue(merged.any { it.id == HomeFeedCatalogs.ROW_TOP_10_WEEK })
  }

  @Test
  fun catalogSizeOptionsScaleMonotonically() {
    assertTrue(CatalogSizeOption.SMALL.posterWidthDp < CatalogSizeOption.MID.posterWidthDp)
    assertTrue(CatalogSizeOption.MID.posterWidthDp < CatalogSizeOption.COMFORTABLE.posterWidthDp)
    assertTrue(CatalogSizeOption.COMFORTABLE.posterWidthDp < CatalogSizeOption.LARGE.posterWidthDp)
  }

  @Test
  fun legacyGsonPayloadsMissingNewFieldsNeverCrash() {
    val gson = Gson()

    // Legacy HomeFeedRowPref list missing sourceName (and containing a null entry)
    val legacyRowsJson =
      """[null, {"id":"top_10_week","title":"Top 10 this week","enabled":true}, {"id":"addon_abc_movie_top","title":"CNC Hits","enabled":true,"addonManifestUrl":"https://cnc.example.com/manifest.json"}]"""
    val rowListType = TypeToken.getParameterized(List::class.java, HomeFeedRowPref::class.java).type
    val rawRows = gson.fromJson<List<HomeFeedRowPref>>(legacyRowsJson, rowListType)
    val mergedRows = HomeFeedCatalogs.mergeWithDefaults(rawRows)
    assertEquals(HomeFeedCatalogs.SOURCE_VISTA_TV, mergedRows.first { it.id == "top_10_week" }.sourceName)
    assertEquals(HomeFeedCatalogs.SOURCE_PINNED, mergedRows.first { it.id == "addon_abc_movie_top" }.sourceName)

    // Legacy MultiProfileStore JSON missing catalogSize, stream formats, and CloudStream fields
    val legacyStoreJson =
      """{"version":1,"activeSlotId":"profile_1","slots":[{"slotId":"profile_1","profile":{"name":"Streamz"},"homeFeedRows":[{"id":"top_10_week","title":"Top 10","enabled":true}]}]}"""
    val decodedStore = ProfileBackupStorage.decodeStore(legacyStoreJson)
    assertNotNull(decodedStore)
    val slot = decodedStore!!.slots.first()
    assertEquals(CatalogSizeOption.MID.name, slot.catalogSize)
    assertEquals("Streamz", slot.profile.displayName())
    assertEquals(StreamFormatterLayout.DETAILED, slot.globalStreamFormat.layout)
    assertEquals(1, slot.homeFeedRows.size)

    // Legacy StreamFormatConfig missing layout
    val legacyFormat = gson.fromJson("""{"showResolution":true,"showFileSize":false}""", StreamFormatConfig::class.java)
    val sanitizedFormat = sanitizeStreamFormatConfig(legacyFormat)
    assertEquals(StreamFormatterLayout.DETAILED, sanitizedFormat.layout)
    val formattedItem = VodStreamParser.applyStreamFormatter(sampleStreamItem(), legacyFormat)
    assertNull(formattedItem.parsedDetails?.fileSizeBadge)

    // Legacy TmdbProductionEntity missing kind
    val legacyEntity = gson.fromJson("""{"id":420,"name":"Marvel Studios"}""", TmdbProductionEntity::class.java)
    assertEquals("company_420", legacyEntity.pinnedRowId())

    // Legacy CloudStreamExtension missing tvTypes & language
    val legacyExt = gson.fromJson("""{"id":"ext1","name":"Alpha","url":"https://alpha.example.com"}""", com.example.data.addon.CloudStreamExtension::class.java)
    val safeExt = sanitizeCloudStreamExtension(legacyExt)
    assertNotNull(safeExt)
    assertEquals("en", safeExt!!.language)
    assertTrue(safeExt.tvTypes.isEmpty())

    // Explicit 0f corner curve is preserved across Gson snapshot & sanitizeProfileSnapshot
    val zeroRadiusJson = """{"slotId":"p1","profile":{"name":"User"},"catalogCornerRadiusDp":0.0}"""
    val parsedSnap = gson.fromJson(zeroRadiusJson, com.example.data.model.ProfileAccountSnapshot::class.java)
    val sanitizedSnap = com.example.data.model.sanitizeProfileSnapshot(parsedSnap)
    assertNotNull(sanitizedSnap)
    assertEquals(0f, sanitizedSnap!!.catalogCornerRadiusDp ?: -1f, 0.001f)
    assertEquals("BANNER", sanitizedSnap.entityHomeLayout)
  }

  @Test
  fun tmdbAutoMatchCleansTitleScoresAndEncodesCloudStreamCatalogIds() {
    val (cleanedTitle, extractedYear) =
      com.example.data.addon.TmdbMetadataService.cleanTitleAndYearForTmdbSearch(
        rawTitle = "Squid Game (2021) 1080p Dual Audio [Hindi-Eng] HEVC",
        explicitYear = null,
      )
    assertEquals("Squid Game", cleanedTitle)
    assertEquals(2021, extractedYear)

    val exactScore =
      com.example.data.addon.TmdbMetadataService.scoreTmdbAutoMatchCandidate(
        queryCleanTitle = "Squid Game",
        queryYear = 2021,
        preferredStremioType = "series",
        candidateTitle = "Squid Game",
        candidateYear = 2021,
        candidateStremioType = "series",
        hasPoster = true,
      )
    val wrongScore =
      com.example.data.addon.TmdbMetadataService.scoreTmdbAutoMatchCandidate(
        queryCleanTitle = "Squid Game",
        queryYear = 2021,
        preferredStremioType = "series",
        candidateTitle = "Squid Game: The Challenge",
        candidateYear = 2023,
        candidateStremioType = "series",
        hasPoster = true,
      )
    assertTrue(exactScore > wrongScore)

    val encoded = com.example.data.addon.CloudStreamPluginManager.encodeCatalogItemId("vega_ext", "https://vega.example/squid-game")
    assertTrue(encoded.startsWith("cs3:"))
    val decoded = com.example.data.addon.CloudStreamPluginManager.decodeCatalogItemId(encoded)
    assertNotNull(decoded)
    assertEquals("vega_ext", decoded!!.first)
    assertEquals("https://vega.example/squid-game", decoded.second)
  }

  @Test
  fun cs3ArchiveManifestJsonAndStepFailureFormatting() {
    val tmpZip = java.io.File.createTempFile("sample_plugin_", ".cs3")
    try {
      java.util.zip.ZipOutputStream(tmpZip.outputStream()).use { zos ->
        zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
        zos.write("""{"name":"VegaMovies","pluginClassName":"com.phisher98.VegaMoviesPlugin","version":7}""".toByteArray())
        zos.closeEntry()
      }
      val (entryName, manifest) =
        com.example.data.addon.CloudStreamPluginManager.readManifestFromArchive(tmpZip)
      assertEquals("manifest.json", entryName)
      assertEquals("com.phisher98.VegaMoviesPlugin", manifest.pluginClassName)
      assertEquals(7, manifest.version)

      val wrapped = java.lang.reflect.InvocationTargetException(NoClassDefFoundError("com.lagradost.Missing"))
      val formatted = com.example.data.addon.CloudStreamPluginManager.formatStepFailure("class load", wrapped)
      assertTrue(formatted.startsWith("[class load] NoClassDefFoundError @ "))
      assertTrue(formatted.endsWith(": com.lagradost.Missing"))
    } finally {
      tmpZip.delete()
    }
  }

  @Test
  fun cleanTitleAndYearStripsSeasonEpisodeQualityAndAudioNoise() {
    val (hpTitle, hpYear) =
      com.example.data.addon.TmdbMetadataService.cleanTitleAndYearForTmdbSearch("Harry Potter (2026) Season 1")
    assertEquals("Harry Potter", hpTitle)
    assertEquals(2026, hpYear)

    val (noisyTitle, noisyYear) =
      com.example.data.addon.TmdbMetadataService.cleanTitleAndYearForTmdbSearch(
        "Mirzapur [2025] S03E02 Ep. 4 4K 1080p WEB-DL HDRip Hindi Dual Audio Dubbed"
      )
    assertEquals("Mirzapur", noisyTitle)
    assertEquals(2025, noisyYear)
  }

  @Test
  fun parseCatalogJsonKeepsBlankNameItemsAndAppliesFallbacks() {
    val client = com.example.data.addon.StremioAddonClient()
    val raw =
      """
      {
        "metas": [
          {"id":"cnc:1","type":"movie","title":"Fallback Title"},
          {"id":"cnc:2","type":"series","originalTitle":"Original Show"},
          {"id":"cnc:3","type":"movie","slug":"dark_knight-rises"},
          {"id":"cnc:4","type":"movie","name":""}
        ]
      }
      """.trimIndent()
    val metas = client.parseCatalogJson(raw)
    assertEquals(4, metas.size)
    assertEquals("Fallback Title", metas[0].name)
    assertEquals("Original Show", metas[1].name)
    assertEquals("dark knight rises", metas[2].name)
    assertEquals("", metas[3].name)
  }

  @Test
  fun streamParserSeparatesMbpsFromMbAndDeduplicatesPills() {
    val bitrateOnly =
      VodStreamParser.parseStreamDetails(
        com.example.data.addon.StremioStream(
          name = "PenguPlay 4K",
          title = "Movie 2160p 16.3 Mbps HEVC",
          url = "https://cdn.example/a.m3u8",
        ),
        addonName = "PenguPlay",
      )
    assertNull(bitrateOnly.fileSizeBadge)
    assertEquals("16.3 Mbps", bitrateOnly.bitrateBadge)

    val sizeAndBitrate =
      VodStreamParser.parseStreamDetails(
        com.example.data.addon.StremioStream(
          name = "PenguPlay 1080p",
          title = "Movie 1080p 2.4 GB · 5.6 Mbps",
          url = "https://cdn.example/b.mp4",
        ),
        addonName = "PenguPlay",
      )
    assertEquals("2.4 GB", sizeAndBitrate.fileSizeBadge)
    assertEquals("5.6 Mbps", sizeAndBitrate.bitrateBadge)

    val duplicateStreamItems =
      listOf("https://cdn.example/1.m3u8", "https://cdn.example/2.m3u8", "https://cdn.example/1.m3u8").mapIndexed { idx, url ->
        val s =
          com.example.data.addon.StremioStream(
            name = "PenguPlay",
            title = "PenguPlay 4K 16.3 Mbps English",
            url = url,
          )
        val details = VodStreamParser.parseStreamDetails(s, "PenguPlay")
        VodStreamItem(
          sourceName = "PenguPlay",
          title = "PenguPlay",
          qualityBadge = details.resolutionBadge,
          formatLabel = "HLS",
          stream = com.example.data.addon.ResolvedStream("PenguPlay", "4K 16.3 Mbps #$idx", url, emptyMap()),
          parsedDetails = details,
        )
      }
    val grouped = VodStreamParser.groupStreamsByQuality(duplicateStreamItems)
    assertEquals(1, grouped.size)
    assertEquals(1, grouped[0].variants.size)
  }

  @Test
  fun cloudStreamPluginExposesOpenSettingsSetter() {
    val setter =
      com.lagradost.cloudstream3.plugins.Plugin::class.java.getMethod(
        "setOpenSettings",
        kotlin.jvm.functions.Function1::class.java,
      )
    assertNotNull(setter)
  }

  @Test
  fun stremioMetaDetailParsesImdbIdAndFallbackNames() {
    val meta =
      Gson().fromJson(
        """{"id":"cnc:from_1","imdb_id":"tt9813792","type":"movie","name":"","title":"FROM"}""",
        com.example.data.addon.StremioMetaDetail::class.java,
      )
    assertEquals("FROM", meta.resolvedDisplayName())
    assertEquals("tt9813792", meta.resolvedImdbId())
    assertEquals("https://images.metahub.space/logo/large/tt9813792/img", meta.resolvedLogoUrl)
  }

  @Test
  fun tmdbAutoMatchUsesMultiMediaTypeWithoutTrustingWrongMovieLabel() = kotlinx.coroutines.runBlocking {
    val requestedPaths = mutableListOf<String>()
    val client =
      okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
          val url = chain.request().url.toString()
          requestedPaths.add(url)
          val (code, body) =
            when {
              url.contains("/search/multi") ->
                200 to
                  """
                  {
                    "results": [
                      {"id": 999999, "media_type": "movie", "title": "FROM", "release_date": "2022-01-01", "popularity": 1.2, "poster_path": "/m.jpg"},
                      {"id": 124364, "media_type": "tv", "name": "FROM", "first_air_date": "2022-02-20", "popularity": 240.5, "poster_path": "/s.jpg"}
                    ]
                  }
                  """.trimIndent()
              url.contains("/find/tt9813792") ->
                200 to
                  """
                  {
                    "movie_results": [],
                    "tv_results": [
                      {"id": 124364, "name": "FROM", "first_air_date": "2022-02-20", "popularity": 240.5, "poster_path": "/s.jpg"}
                    ]
                  }
                  """.trimIndent()
              else -> 404 to "{}"
            }
          okhttp3.Response.Builder()
            .request(chain.request())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Not Found")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()

    val service =
      com.example.data.addon.TmdbMetadataService(
        httpClient = client,
        apiBaseUrl = "https://tmdb.test/3",
        imageBaseUrl = "https://image.tmdb.org/t/p",
      )
    val matched =
      service.autoMatchCatalogItemToTmdb(
        apiKey = "test_key",
        rawTitle = "FROM (2022) Season 1 1080p Dual Audio",
        year = "2022",
        preferredType = "movie",
      )
    assertNotNull(matched)
    assertEquals("tmdb:124364", matched!!.id)
    assertEquals("series", matched.type)
    assertTrue(requestedPaths.first().contains("/search/multi"))

    val foundByImdb = service.findTitleByImdbId("test_key", "tt9813792")
    assertNotNull(foundByImdb)
    assertEquals("tmdb:124364", foundByImdb!!.id)
    assertEquals("series", foundByImdb.type)
  }

  @Test
  fun cloudStreamClientSupportsDirectPluginsJsonArrayAndRecursivePluginListsWithDedup() = kotlinx.coroutines.runBlocking {
    val directArray =
      """
      [
        {"name": "Alpha", "internalName": "alpha", "url": "https://repo.example/alpha.cs3", "version": 1},
        {"name": "Alpha New", "internalName": "alpha", "url": "https://repo.example/alpha.cs3", "version": 3}
      ]
      """.trimIndent()
    val directRepo = CloudStreamClient.parseRepoJson(directArray, "https://repo.example/plugins.json")
    assertEquals("repo.example", directRepo.name)
    val parsedDirect = CloudStreamClient.parsePluginListJson(directArray, directRepo, "https://repo.example/plugins.json")
    assertEquals(1, parsedDirect.size)
    assertEquals(3, parsedDirect.first().version)
    org.junit.Assert.assertFalse(parsedDirect.first().showOnHome)

    val client =
      okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
          val url = chain.request().url.toString()
          val body =
            when (url) {
              "https://repo.example/repo.json" ->
                """{"name":"Universal Repo","pluginLists":["https://repo.example/nested.json"]}"""
              "https://repo.example/nested.json" ->
                """{"pluginLists":["https://repo.example/plugins.json"]}"""
              "https://repo.example/plugins.json" -> directArray
              else -> "{}"
            }
          okhttp3.Response.Builder()
            .request(chain.request())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(if (body == "{}") 404 else 200)
            .message(if (body == "{}") "Not Found" else "OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()

    val csClient = CloudStreamClient(httpClient = client)
    val res = csClient.fetchRepositoryWithExtensions("https://repo.example/repo.json")
    assertTrue(res.isSuccess)
    val (repo, exts) = res.getOrThrow()
    assertEquals("Universal Repo", repo.name)
    assertEquals(1, exts.size)
    assertEquals("Alpha New", exts.first().name)
    assertEquals(3, exts.first().version)
  }

  @Test
  fun cloudStreamManifestRequiresResourcesAndStepLoggingAndNavBarLabels() {
    val manifest =
      com.example.data.addon.CloudStreamPluginManager.parsePluginManifestJsonOrThrow(
        """{"pluginClassName":"com.test.SamplePlugin","version":4,"requiresResources":true}"""
      )
    assertEquals("com.test.SamplePlugin", manifest.pluginClassName)
    assertEquals(4, manifest.version)
    assertTrue(manifest.requiresResources)

    val formatted =
      com.example.data.addon.CloudStreamPluginManager.formatStepFailure(
        stepName = "loadLinks",
        throwable = IllegalStateException("Boom"),
        repoName = "My Repo",
      )
    assertTrue(formatted.contains("[My Repo]"))
    assertTrue(formatted.contains("[loadLinks]"))
    assertTrue(formatted.contains("IllegalStateException"))
    assertTrue(formatted.contains(" @ "))

    assertEquals("Floating", com.example.data.model.NavBarStyle.MODERN.label)
    assertEquals("Stacked", com.example.data.model.NavBarStyle.CLASSIC.label)

    val ext =
      com.example.data.addon.CloudStreamExtension(
        id = "ext_1",
        name = "Sample",
        url = "https://repo.example/sample.cs3",
        repoUrl = "https://repo.example/repo.json",
        homeCatalogSections = listOf("Trending", " ", "trending", "Latest Movies"),
      )
    val sanitized = com.example.data.model.sanitizeCloudStreamExtension(ext)
    assertNotNull(sanitized)
    assertEquals(listOf("Trending", "trending", "Latest Movies"), sanitized!!.homeCatalogSections)
    assertTrue(
      com.example.data.addon.CloudStreamExtension(
        id = "ext_2",
        name = "Default",
        url = "https://repo.example/default.cs3",
        repoUrl = "https://repo.example/repo.json",
      ).homeCatalogSections.isEmpty()
    )
  }

  @Test
  fun rankingTwoRowStylesPreserveOriginalAndSupportVerticalHorizontal() {
    val entries = com.example.data.model.CatalogRowStyle.entries
    assertEquals(7, entries.size)
    assertEquals("Ranking (Vertical)", com.example.data.model.CatalogRowStyle.RANKING.label)
    assertEquals("Ranking (Landscape)", com.example.data.model.CatalogRowStyle.RANKING_HORIZONTAL.label)
    assertEquals("Front Rank (Vertical)", com.example.data.model.CatalogRowStyle.RANKING_2_VERTICAL.label)
    assertEquals("Front Rank (Landscape)", com.example.data.model.CatalogRowStyle.RANKING_2_HORIZONTAL.label)
    assertEquals("Spotlight", com.example.data.model.CatalogRowStyle.SPOTLIGHT.label)
    assertEquals(
      com.example.data.model.CatalogRowStyle.RANKING_2_VERTICAL,
      com.example.data.model.CatalogRowStyle.valueOf("RANKING_2_VERTICAL"),
    )
    assertEquals(
      com.example.data.model.CatalogRowStyle.RANKING_2_HORIZONTAL,
      com.example.data.model.CatalogRowStyle.valueOf("RANKING_2_HORIZONTAL"),
    )
    assertEquals(
      com.example.data.model.CatalogRowStyle.SPOTLIGHT,
      com.example.data.model.CatalogRowStyle.valueOf("SPOTLIGHT"),
    )
  }
}


