package com.example

import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioBehaviorHints
import com.example.data.addon.StremioStream
import com.example.data.addon.VodAddonConfig
import com.example.data.addon.VodSourceResult
import com.example.data.addon.VodStreamParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StremioStreamParsingAndGroupingTest {

  private val client = StremioAddonClient()

  @Test
  fun parsesManifestResourcesAsStringsAndObjects() {
    val stringResourcesManifest =
      client.parseManifestJson(
        """
        {
          "id": "org.example.string",
          "name": "Torrentio",
          "version": "0.0.14",
          "resources": ["catalog", "stream"],
          "types": ["movie", "series"]
        }
        """.trimIndent()
      )
    assertTrue(stringResourcesManifest.supportsStreamResource("movie"))
    assertTrue(stringResourcesManifest.supportsStreamResource("series"))

    val objectResourcesManifest =
      client.parseManifestJson(
        """
        {
          "id": "org.example.object",
          "name": "Comet",
          "version": "1.2.0",
          "resources": [
            { "name": "stream", "types": ["movie", "series"], "idPrefixes": ["tt", "kitsu"] }
          ]
        }
        """.trimIndent()
      )
    assertTrue(objectResourcesManifest.supportsStreamResource("movie"))
    assertTrue(objectResourcesManifest.supportsStreamResource("series"))
    assertFalse(objectResourcesManifest.supportsStreamResource("tv"))

    val metaOnlyManifest =
      client.parseManifestJson(
        """
        {
          "id": "com.linvo.cinemeta",
          "name": "Cinemeta",
          "version": "3.0.13",
          "resources": ["catalog", "meta"]
        }
        """.trimIndent()
      )
    assertFalse(metaOnlyManifest.supportsStreamResource("movie"))
  }

  @Test
  fun buildsExactMovieSeriesAndConfigureUrlsWithLiteralColons() {
    assertEquals(
      "https://torrentio.strem.fun/stream/movie/tt1375666.json",
      client.buildVodStreamEndpoint(
        manifestOrBaseUrl = "https://torrentio.strem.fun/manifest.json",
        type = "movie",
        streamId = "tt1375666",
      ),
    )
    assertEquals(
      "https://comet.elfhosted.com/cfg123/stream/series/tt0903747:2:5.json",
      client.buildVodStreamEndpoint(
        manifestOrBaseUrl = "https://comet.elfhosted.com/cfg123/",
        type = "series",
        streamId = "tt0903747:2:5",
      ),
    )
    assertEquals(
      "https://mediafusion.elfhosted.com/configure",
      client.buildConfigureUrl("https://mediafusion.elfhosted.com/manifest.json"),
    )
  }

  @Test
  fun parsesStructuredStreamDetailsAndStripsEmojis() {
    val parsed =
      VodStreamParser.parseStreamDetails(
        stream =
          StremioStream(
            name = "⚡ Torrentio 4K UHD",
            title = "Inception.2010.2160p.BluRay.x265\n💾 14.8 GB ⚙️ Dual Audio Hindi English DDP 5.1",
            description = "HDR10+ Atmos Encode",
            url = "https://cdn.example.com/inception-4k.mkv",
            behaviorHints = StremioBehaviorHints(filename = "Inception.2010.2160p.mkv"),
          ),
        addonName = "🔥 Torrentio",
      )
    assertEquals("4K", parsed.resolutionBadge)
    assertEquals("14.8 GB", parsed.fileSizeBadge)
    assertEquals("Torrentio", parsed.providerName)
    assertTrue(parsed.audioLanguages.contains("Dual Audio"))
    assertTrue(parsed.audioLanguages.contains("Hindi"))
    assertTrue(parsed.audioLanguages.contains("English"))
    assertTrue(parsed.audioLanguages.contains("DDP 5.1"))
    assertFalse(parsed.baseTitle.contains("⚡"))
    assertFalse(parsed.providerName.contains("🔥"))
    assertTrue((parsed.descriptionPreview ?: "").contains("HDR10+"))
  }

  @Test
  fun groupsDuplicateStreamsByQualitySortedDescendingAndFindsVariants() {
    val rawStreams =
      """
      {
        "streams": [
          {
            "name": "🎬 HubCloud · 720p",
            "title": "Dune Part Two (2024) [1.2 GB] English",
            "url": "https://cdn.example.com/dune-720.mp4"
          },
          {
            "name": "🎬 HubCloud · 4K",
            "title": "Dune Part Two (2024) [8.4 GB] English Atmos",
            "url": "https://cdn.example.com/dune-4k.mkv"
          },
          {
            "name": "🎬 HubCloud · 1080p",
            "title": "Dune Part Two (2024) [2.9 GB] English",
            "url": "https://cdn.example.com/dune-1080.mp4"
          }
        ]
      }
      """.trimIndent()
    val parsedItems =
      client.parseVodStreamsJson(
        rawJson = rawStreams,
        addonName = "CNCVerse Bridge",
        sourceLogoUrl = "https://cncverse.dpdns.org/logo.png",
      )
    assertEquals(3, parsedItems.size)

    val grouped = VodStreamParser.groupStreamsByQuality(parsedItems, "https://cncverse.dpdns.org/logo.png")
    assertEquals(1, grouped.size)
    val card = grouped.first()
    assertEquals(listOf("4K", "1080p", "720p"), card.variants.map { it.qualityBadge })
    assertEquals("https://cncverse.dpdns.org/logo.png", card.sourceLogoUrl)

    val activeVariants =
      VodStreamParser.findGroupedVariantsForUrl(
        sourceResults = listOf(VodSourceResult(sourceName = "CNCVerse Bridge", streams = parsedItems)),
        activeUrl = "https://cdn.example.com/dune-1080.mp4",
      )
    assertEquals(3, activeVariants.size)
    assertEquals("4K", activeVariants.first().qualityBadge)
  }

  @Test
  fun addonConfigPrefersCustomLogoOverDefaultAndFallsBackCleanly() {
    val withDefaultOnly =
      VodAddonConfig(
        manifestUrl = "https://example.com/manifest.json",
        name = "Example",
        logoUrl = "https://example.com/default.png",
        customLogoUrl = null,
      )
    assertEquals("https://example.com/default.png", withDefaultOnly.effectiveLogoUrl())

    val withCustomLogo =
      withDefaultOnly.copy(customLogoUrl = "https://mycdn.example.com/custom.png")
    assertEquals("https://mycdn.example.com/custom.png", withCustomLogo.effectiveLogoUrl())

    val withBlankCustom = withDefaultOnly.copy(customLogoUrl = "   ")
    assertEquals("https://example.com/default.png", withBlankCustom.effectiveLogoUrl())

    val noLogo = VodAddonConfig(manifestUrl = "https://example.com/manifest.json", name = "None")
    assertNull(noLogo.effectiveLogoUrl())
  }

  @Test
  fun parsesCodecAndHdrBadgesCorrectly() {
    val parsed =
      VodStreamParser.parseStreamDetails(
        stream =
          StremioStream(
            name = "Torrentio · 4K",
            title = "Interstellar.2014.2160p.BluRay.x265.HEVC.Dolby.Vision.DTS\n4.2 GB Dual Audio",
            url = "https://cdn.example.com/interstellar.mkv",
          ),
        addonName = "Torrentio",
      )
    assertEquals("4K", parsed.resolutionBadge)
    assertEquals("HEVC", parsed.codecBadge)
    assertEquals("Dolby Vision", parsed.hdrBadge)
    assertEquals("4.2 GB", parsed.fileSizeBadge)

    val av1Hdr10 =
      VodStreamParser.parseStreamDetails(
        stream =
          StremioStream(
            name = "Comet 1080p",
            title = "Movie.2024.1080p.WEB-DL.AV1.HDR10+ [1.9 GB]",
            url = "https://cdn.example.com/movie-av1.mkv",
          ),
        addonName = "Comet",
      )
    assertEquals("1080p", av1Hdr10.resolutionBadge)
    assertEquals("AV1", av1Hdr10.codecBadge)
    assertEquals("HDR10+", av1Hdr10.hdrBadge)
  }

  @Test
  fun filtersPre2000MoviesAndDeduplicatesHomeRows() {
    val items =
      listOf(
        com.example.data.addon.VodCatalogItem(id = "tt0111161", type = "movie", name = "Classic 1994", year = "1994"),
        com.example.data.addon.VodCatalogItem(id = "tt0133093", type = "movie", name = "Matrix 1999", year = "1999"),
        com.example.data.addon.VodCatalogItem(id = "tt1375666", type = "movie", name = "Inception 2010", year = "2010"),
        com.example.data.addon.VodCatalogItem(id = "tt0098904", type = "series", name = "Series 1989", year = "1989"),
      )
    val yearFiltered = StremioAddonClient.filterDiscoveryItemsByYear(items, minMovieYear = 2000)
    assertEquals(listOf("tt1375666", "tt0098904"), yearFiltered.map { it.id })

    val row1 = listOf(items[2], items[3])
    val row2 =
      listOf(
        items[2],
        com.example.data.addon.VodCatalogItem(id = "tt9999999", type = "movie", name = "Fresh 2024", year = "2024"),
      )
    val deduped =
      StremioAddonClient.deduplicateHomeCatalogRows(
        rowIdsInOrder = listOf("row_1", "row_2"),
        catalogsByRowId = mapOf("row_1" to row1, "row_2" to row2),
      )
    assertEquals(listOf("tt1375666", "tt0098904"), deduped["row_1"]?.map { it.id })
    assertEquals(listOf("tt9999999"), deduped["row_2"]?.map { it.id })
  }
}
