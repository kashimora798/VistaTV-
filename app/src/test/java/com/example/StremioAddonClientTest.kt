package com.example

import com.example.data.addon.CncVerseDefaults
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioCatalog
import com.example.data.parser.EpgScheduleBuilder
import com.example.data.repository.ChannelNumberAllocator
import com.example.ui.player.StreamPlaybackController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StremioAddonClientTest {

  private val client = StremioAddonClient()

  @Test
  fun normalizesManifestAndExtractsBaseUrl() {
    assertEquals(
      "https://cncverse.dpdns.org/manifest.json",
      client.normalizeManifestUrl("https://cncverse.dpdns.org/"),
    )
    assertEquals(
      "https://cncverse.dpdns.org/u/abc123/manifest.json",
      client.normalizeManifestUrl("https://cncverse.dpdns.org/u/abc123"),
    )
    assertEquals(
      "https://cncverse.dpdns.org/u/abc123/manifest.json",
      client.normalizeManifestUrl("https://cncverse.dpdns.org/u/abc123/configure"),
    )
    assertEquals(
      "http://127.0.0.1:8080",
      client.extractBaseUrl("http://127.0.0.1:8080/manifest.json"),
    )
  }

  @Test
  fun detectsPortalUrlsMissingProfile() {
    assertTrue(CncVerseDefaults.isPortalUrlMissingProfile("https://cncverse.dpdns.org/manifest.json"))
    assertTrue(CncVerseDefaults.isPortalUrlMissingProfile("https://cncverse.dpdns.org/"))
    assertFalse(CncVerseDefaults.isPortalUrlMissingProfile("https://cncverse.dpdns.org/u/myprofile123/manifest.json"))
    assertFalse(CncVerseDefaults.isPortalUrlMissingProfile("http://127.0.0.1:8080/manifest.json"))
  }

  @Test
  fun encodesChannelIdsWithSpecialCharacters() {
    assertEquals("clown%3Asports%3Astar%201", client.encodePathSegment("clown:sports:star 1"))
  }

  @Test
  fun resolvesRelativeAndProtocolRelativeLogos() {
    val base = "https://cncverse.dpdns.org/u/myprofile"
    assertEquals(
      "https://cncverse.dpdns.org/assets/jiotv.svg",
      client.resolveImageUrl("/assets/jiotv.svg", base),
    )
    assertEquals(
      "https://cdn.example.com/logo.png",
      client.resolveImageUrl("//cdn.example.com/logo.png|User-Agent=Test", base),
    )
    assertNull(client.resolveImageUrl("   ", base))
  }

  @Test
  fun parsesManifestCatalogAndStreamsWithProxyAndPipeHeaders() {
    val manifest =
      client.parseManifestJson(
        """
        {
          "id": "org.cncverse.bridge",
          "name": "CNCVerse Bridge",
          "version": "2.1.0",
          "catalogs": [
            { "id": "clown_iptv_live", "type": "tv", "name": "Clown IPTV" },
            { "id": "cnc_JioTvPlus_tv", "type": "tv", "name": "Jio Tv + (tv)" },
            { "id": "hdhub_movies", "type": "movie", "name": "HDHub Movies" }
          ]
        }
        """.trimIndent()
      )
    assertEquals("CNCVerse Bridge", manifest.name)
    assertEquals("2.1.0", manifest.version)
    assertEquals(3, manifest.catalogs.size)
    assertTrue(CncVerseDefaults.isLiveTvCatalog(manifest.catalogs[0]))
    assertTrue(CncVerseDefaults.isLiveTvCatalog(manifest.catalogs[1]))
    assertFalse(CncVerseDefaults.isLiveTvCatalog(manifest.catalogs[2]))

    val metas =
      client.parseCatalogJson(
        """
        {
          "metas": [
            {
              "id": "jio:143",
              "name": "CNBC TV18",
              "poster": "https://img.example/poster.png",
              "logo": "https://img.example/logo.png",
              "genres": ["Business", "News"],
              "description": "Live business news"
            },
            {
              "id": "clown:166",
              "name": "Cartoon Network",
              "background": "https://img.example/cn_bg.png",
              "thumbnail": "https://img.example/cn_thumb.png"
            }
          ]
        }
        """.trimIndent()
      )
    assertEquals(2, metas.size)
    assertEquals("https://img.example/logo.png", metas[0].logo)
    assertEquals("https://img.example/cn_bg.png", metas[1].background)
    assertEquals("https://img.example/cn_thumb.png", metas[1].thumbnail)

    val streams =
      client.parseStreamsJson(
        """
        {
          "streams": [
            {
              "name": "HD 1080p",
              "title": "JioTVPlus Server 1",
              "url": "https://live.example/stream.m3u8|User-Agent=PipeAgent%2F2.0&Origin=https%3A%2F%2Fplayer.example",
              "behaviorHints": {
                "proxyHeaders": {
                  "request": {
                    "Referer": "https://origin.example/"
                  }
                }
              }
            },
            {
              "name": "Direct Headers",
              "title": "Server 2",
              "url": "https://backup.example/stream.m3u8",
              "behaviorHints": {
                "headers": {
                  "User-Agent": "HeaderAgent/1.0"
                }
              }
            }
          ]
        }
        """.trimIndent()
      )
    assertEquals(2, streams.size)
    assertEquals("https://live.example/stream.m3u8", streams[0].url)
    assertEquals("PipeAgent/2.0", streams[0].headers["User-Agent"])
    assertEquals("https://player.example", streams[0].headers["Origin"])
    assertEquals("https://origin.example/", streams[0].headers["Referer"])
    assertEquals("HeaderAgent/1.0", streams[1].headers["User-Agent"])

    val (strippedUrl, parsedHeaders) =
      StreamPlaybackController.parseStreamTarget(
        "https://cdn.example/live.m3u8|User-Agent=ExoCustom&Referer=https://site.example/",
        mapOf("Origin" to "https://site.example"),
      )
    assertEquals("https://cdn.example/live.m3u8", strippedUrl)
    assertEquals("ExoCustom", parsedHeaders["User-Agent"])
    assertEquals("https://site.example/", parsedHeaders["Referer"])
    assertEquals("https://site.example", parsedHeaders["Origin"])
  }

  @Test
  fun matchesOnlyClownIptvAndJioTvPlusProviders() {
    val clown = StremioCatalog(id = "clown_iptv_live", type = "tv", name = "Clown IPTV")
    val jio = StremioCatalog(id = "cnc_JioTvPlus_tv", type = "tv", name = "Jio Tv + (tv)")
    val other = StremioCatalog(id = "vega_movies", type = "movie", name = "VegaMovies")

    assertTrue(CncVerseDefaults.matchesProvider(clown, includeClownIptv = true, includeJioTvPlus = true))
    assertTrue(CncVerseDefaults.matchesProvider(jio, includeClownIptv = true, includeJioTvPlus = true))
    assertFalse(CncVerseDefaults.matchesProvider(other, includeClownIptv = true, includeJioTvPlus = true))
  }

  @Test
  fun allocatesCollisionFreeChannelNumbersAndDeterministicEpg() {
    val used = mutableSetOf(101, 201, 202)
    val allocator = ChannelNumberAllocator(used, defaultStart = 201)
    assertEquals(203, allocator.allocate(preferred = 201)) // 201 already used -> assigns 203
    assertEquals(204, allocator.allocate(preferred = null))
    allocator.jumpAtLeast(1001)
    assertEquals(1001, allocator.allocate(preferred = null))
    assertEquals(1002, allocator.allocate(preferred = 1001)) // 1001 already used -> assigns 1002

    val now = 1_760_000_000_000L
    val slot1 = EpgScheduleBuilder.currentSlotFor(1001, "Sports", now, channelName = "Star Sports 1")
    val slot2 = EpgScheduleBuilder.currentSlotFor(1001, "Sports", now, channelName = "Star Sports 1")
    assertEquals(slot1, slot2)
    assertEquals("Live Channel", slot1.title)
    assertTrue(slot1.endTimeMs > slot1.startTimeMs)

    val movieSlot = EpgScheduleBuilder.currentSlotFor(1002, "Movies", now, channelName = "Star Gold HD")
    assertEquals("Live Movie", movieSlot.title)

    val guide =
      EpgScheduleBuilder.buildGuideForChannel(
        channelId = "ch_1001",
        channelNumber = 1001,
        groupTitle = "Sports",
        timelineStartMs = now - 3600_000L,
        timelineEndMs = now + 3 * 3600_000L,
        channelName = "Star Sports 1",
      )
    assertTrue(guide.size >= 4)
    assertEquals("Live Channel", guide.first().title)
  }
}
