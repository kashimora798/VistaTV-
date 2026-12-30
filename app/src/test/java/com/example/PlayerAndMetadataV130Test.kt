package com.example

import com.example.data.addon.CachedEpisodePatch
import com.example.data.addon.CachedMetaPatch
import com.example.data.addon.ExpandedMetadataFallbackService
import com.example.data.addon.StremioAddonClient
import com.example.data.addon.StremioManifest
import com.example.data.addon.StremioMetaDetail
import com.example.data.addon.StremioResourceEntry
import com.example.data.addon.StremioVideo
import com.example.data.addon.VodCatalogItem
import com.example.data.model.PLAYBACK_SPEED_OPTIONS
import com.example.data.model.SubtitleFontSize
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.formatPlaybackSpeed
import com.example.data.model.formatSubtitleOffset
import com.example.ui.player.ScrubPreviewHelper
import com.example.ui.player.SubtitleSyncHelper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerAndMetadataV130Test {

  @Test
  fun subtitleStyleSanitizesAndFormatsOffsets() {
    val dirty =
      SubtitleStyleConfig(
        fontSize = SubtitleFontSize.LARGE,
        textColorHex = 0xFFFFE047L,
        bgOpacityPercent = 140,
        bottomOffsetPercent = -5,
        preferredLanguage = "  en  ",
        syncOffsetMs = 45_000L,
      ).sanitized()
    assertEquals(100, dirty.bgOpacityPercent)
    assertEquals(0, dirty.bottomOffsetPercent)
    assertEquals("en", dirty.preferredLanguage)
    assertEquals(30_000L, dirty.syncOffsetMs)
    assertEquals("0.0 s", formatSubtitleOffset(0L))
    assertEquals("+0.5 s", formatSubtitleOffset(500L))
    assertEquals("-0.5 s", formatSubtitleOffset(-500L))
    assertEquals("+1.5 s", formatSubtitleOffset(1_500L))

    val dirtyV3 =
      SubtitleStyleConfig(
        schemaVersion = 3,
        sizePercent = 999,
        textOpacityPercent = -5,
        letterSpacingEmHundredths = -50,
        lineSpacingPercent = 240,
        wrapWidthPercent = 10,
        outlineThicknessPercent = 150,
        outlineOpacityPercent = -10,
        shadowStrengthPercent = 150,
        shadowOffsetXPercent = -180,
        shadowOffsetYPercent = 180,
        shadowSoftnessPercent = 140,
        bgCornerRadiusPercent = 140,
        bottomOffsetPercent = 80,
      ).sanitized()
    assertEquals(200, dirtyV3.sizePercent)
    assertEquals(0, dirtyV3.textOpacityPercent)
    assertEquals(-5, dirtyV3.letterSpacingEmHundredths)
    assertEquals(150, dirtyV3.lineSpacingPercent)
    assertEquals(50, dirtyV3.wrapWidthPercent)
    assertEquals(100, dirtyV3.outlineThicknessPercent)
    assertEquals(0, dirtyV3.outlineOpacityPercent)
    assertEquals(100, dirtyV3.shadowStrengthPercent)
    assertEquals(-100, dirtyV3.shadowOffsetXPercent)
    assertEquals(100, dirtyV3.shadowOffsetYPercent)
    assertEquals(100, dirtyV3.shadowSoftnessPercent)
    assertEquals(100, dirtyV3.bgCornerRadiusPercent)
    assertEquals(45, dirtyV3.bottomOffsetPercent)

    val legacy =
      SubtitleStyleConfig(
        schemaVersion = 0,
        fontSize = SubtitleFontSize.SMALL,
        sizePercent = 0,
        textOpacityPercent = 0,
        lineSpacingPercent = 0,
        wrapWidthPercent = 0,
        outlineWidthTenths = 0,
        outlineThicknessPercent = 0,
        outlineOpacityPercent = 0,
        shadowStrengthPercent = 0,
        bgCornerRadiusDp = 0,
        bgCornerRadiusPercent = 0,
      ).sanitized()
    assertEquals(3, legacy.schemaVersion)
    assertEquals(82, legacy.sizePercent)
    assertEquals(100, legacy.textOpacityPercent)
    assertEquals(100, legacy.lineSpacingPercent)
    assertEquals(90, legacy.wrapWidthPercent)
    assertEquals(14, legacy.outlineWidthTenths)
    assertEquals(100, legacy.outlineOpacityPercent)
    assertEquals(0, legacy.shadowStrengthPercent)
    assertEquals(8, legacy.bgCornerRadiusDp)
  }

  @Test
  fun playbackSpeedOptionsMatchSpec() {
    assertEquals(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f), PLAYBACK_SPEED_OPTIONS)
    assertEquals("0.5x", formatPlaybackSpeed(0.5f))
    assertEquals("0.75x", formatPlaybackSpeed(0.75f))
    assertEquals("1x", formatPlaybackSpeed(1f))
    assertEquals("1.25x", formatPlaybackSpeed(1.25f))
    assertEquals("1.5x", formatPlaybackSpeed(1.5f))
    assertEquals("2x", formatPlaybackSpeed(2f))
  }

  @Test
  fun srtAndVttCueParsingAndTimingShiftWork() {
    val srt =
      """
      1
      00:00:01,000 --> 00:00:03,000
      <i>Hello</i> world!

      2
      00:00:04,000 --> 00:00:06,000
      Second line
      """.trimIndent()
    val cues = SubtitleSyncHelper.parseSubtitles(srt)
    assertEquals(2, cues.size)
    assertEquals("Hello world!", cues[0].text)
    assertEquals("Hello world!", SubtitleSyncHelper.findActiveCueText(cues, positionMs = 1_500L, syncOffsetMs = 0L))
    // Delaying by +500ms means cue starting at 1000ms is NOT active at 1200ms, active at 1600ms
    assertNull(SubtitleSyncHelper.findActiveCueText(cues, positionMs = 1_200L, syncOffsetMs = 500L))
    assertEquals("Hello world!", SubtitleSyncHelper.findActiveCueText(cues, positionMs = 1_600L, syncOffsetMs = 500L))
    // Advancing by -500ms means cue starting at 1000ms IS active at 600ms
    assertEquals("Hello world!", SubtitleSyncHelper.findActiveCueText(cues, positionMs = 600L, syncOffsetMs = -500L))
  }

  @Test
  fun storyboardVttParsingExtractsSpriteCoordinates() {
    val vtt =
      """
      WEBVTT

      00:00:00.000 --> 00:00:05.000
      thumbs/sprite.jpg#xywh=0,0,160,90

      00:00:05.000 --> 00:00:10.000
      thumbs/sprite.jpg#xywh=160,0,160,90
      """.trimIndent()
    val cues = ScrubPreviewHelper.parseStoryboardVtt(vtt, "https://cdn.example.com/video/story.vtt")
    assertEquals(2, cues.size)
    assertEquals("https://cdn.example.com/video/thumbs/sprite.jpg", cues[1].imageUrl)
    assertEquals(160, cues[1].cropX)
    assertEquals(0, cues[1].cropY)
    assertEquals(160, cues[1].cropW)
    assertEquals(90, cues[1].cropH)

    val found = ScrubPreviewHelper.findStoryboardCue(cues, 6_500L)
    assertNotNull(found)
    assertEquals(160, found?.cropX)

    assertTrue(ScrubPreviewHelper.canUseRetriever("https://example.com/movie.mp4"))
    assertFalse(ScrubPreviewHelper.canUseRetriever("https://example.com/live/master.m3u8"))
    assertFalse(ScrubPreviewHelper.canUseRetriever("https://example.com/dash/manifest.mpd"))
  }

  @Test
  fun expandedMetadataFallbackPreservesPrimaryAndPersistsCache() {
    val base =
      StremioMetaDetail(
        id = "tt1234567",
        type = "series",
        name = "Primary Title",
        description = "TMDB Synopsis",
        logo = "https://images.metahub.space/logo/large/tt1234567/img",
        imdbRating = null,
        videos = listOf(StremioVideo(id = "tt1234567:1:1", season = 1, episode = 1, title = null, overview = null, thumbnail = null)),
      )
    val patch =
      CachedMetaPatch(
        title = "Fallback Title",
        description = "Fallback Synopsis",
        logo = "https://assets.fanart.tv/fanart/tv/123/hdtvlogo/clear.png",
        imdbRating = "8.7",
        rottenTomatoesRating = "94%",
        episodes = listOf(
          CachedEpisodePatch(
            season = 1,
            episode = 1,
            title = "Pilot",
            overview = "TVMaze episode summary",
            thumbnail = "https://static.tvmaze.com/ep1.jpg",
          )
        ),
      )

    val merged = ExpandedMetadataFallbackService.mergeFallbackMetadata(base, patch, allowLogoUpgrade = true)
    assertEquals("Primary Title", merged.name)
    assertEquals("TMDB Synopsis", merged.description)
    assertEquals("https://assets.fanart.tv/fanart/tv/123/hdtvlogo/clear.png", merged.logo)
    assertEquals("8.7 · RT 94%", merged.imdbRating)
    assertEquals("Pilot", merged.videos?.firstOrNull()?.title)
    assertEquals("TVMaze episode summary", merged.videos?.firstOrNull()?.overview)
    assertEquals("https://static.tvmaze.com/ep1.jpg", merged.videos?.firstOrNull()?.thumbnail)

    val animeItem = VodCatalogItem(id = "kitsu:42", type = "series", name = "Test Anime", genres = listOf("Anime", "Action"))
    assertTrue(ExpandedMetadataFallbackService.looksLikeAnime(StremioMetaDetail(id = "kitsu:42", type = "series"), animeItem))

    val tmpFile = File.createTempFile("meta_cache_test", ".json")
    try {
      val writer = ExpandedMetadataFallbackService(tmpFile)
      writer.putCachedPatch("series|tt1234567|primary title|", patch)
      val reader = ExpandedMetadataFallbackService(tmpFile)
      val restored = reader.getCachedPatch("series|tt1234567|primary title|")
      assertNotNull(restored)
      assertEquals("8.7", restored?.imdbRating)
      assertEquals("Pilot", restored?.episodes?.firstOrNull()?.title)
    } finally {
      tmpFile.delete()
    }
  }

  @Test
  fun stremioManifestDetectsSubtitlesResource() {
    val openSubManifest =
      StremioManifest(
        id = "org.stremio.opensubtitlesv3",
        name = "OpenSubtitles v3",
        version = "1.0.0",
        resources = listOf(StremioResourceEntry(name = "subtitles", types = listOf("movie", "series"))),
      )
    assertTrue(openSubManifest.supportsSubtitlesResource())
    assertTrue(openSubManifest.supportsSubtitlesResource("movie"))
    assertTrue(openSubManifest.supportsSubtitlesResource("series"))
    assertTrue(openSubManifest.supportsSubtitlesResource("tv"))
    assertFalse(openSubManifest.supportsSubtitlesResource("channel"))

    val genericSubManifest =
      StremioManifest(
        id = "org.example.sub",
        name = "All Subs",
        version = "1.0.0",
        resources = listOf(StremioResourceEntry(name = "subtitles", types = emptyList())),
      )
    assertTrue(genericSubManifest.supportsSubtitlesResource("movie"))
    assertTrue(genericSubManifest.supportsSubtitlesResource("series"))

    val streamOnlyManifest =
      StremioManifest(
        id = "org.example.stream",
        name = "Stream Only",
        version = "1.0.0",
        resources = listOf(StremioResourceEntry(name = "stream", types = listOf("movie"))),
      )
    assertFalse(streamOnlyManifest.supportsSubtitlesResource())
    assertFalse(streamOnlyManifest.supportsSubtitlesResource("movie"))
  }

  @Test
  fun parseSubtitlesJsonHandlesValidBlankAndHtmlPayloads() {
    val client = StremioAddonClient()
    val payload =
      """
      {
        "subtitles": [
          {"id": "1", "url": "https://subs.example.com/en.srt", "lang": "eng"},
          {"id": "2", "url": "https://subs.example.com/es.vtt?token=abc", "lang": "spa"},
          {"id": "3", "url": "ftp://invalid.example.com/bad.srt", "lang": "fra"},
          {"id": "4", "url": "", "lang": "deu"}
        ]
      }
      """.trimIndent()
    val parsed = client.parseSubtitlesJson(payload, "OpenSubtitles v3")
    assertEquals(2, parsed.size)
    assertEquals("English", parsed[0].langLabel)
    assertEquals("en", parsed[0].langCode)
    assertEquals("OpenSubtitles v3", parsed[0].addonName)
    assertFalse(parsed[0].isVtt)

    assertEquals("Spanish", parsed[1].langLabel)
    assertEquals("es", parsed[1].langCode)
    assertTrue(parsed[1].isVtt)
    assertTrue(parsed[1].id.startsWith("addon:opensubtitles v3:es:"))

    assertTrue(client.parseSubtitlesJson("", "Test").isEmpty())
    assertTrue(client.parseSubtitlesJson("<html><body>502 Bad Gateway</body></html>", "Test").isEmpty())
    assertTrue(client.parseSubtitlesJson("{not json", "Test").isEmpty())
  }
}
