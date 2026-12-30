package com.example

import com.example.data.model.AddonSubtitleOption
import com.example.data.model.SubtitleTrackOption
import com.example.ui.player.PlayerStartupSubtitles
import com.example.ui.player.SubtitleSyncHelper
import com.example.ui.player.TimedSubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStartupSubtitlesTest {

  @Test
  fun normalizeLanguageMergesRegionalVariants() {
    assertEquals("en", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("en"))
    assertEquals("en", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("eng"))
    assertEquals("en", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("en-US"))
    assertEquals("en", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("en_GB"))
    assertEquals("en", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("English (SDH)"))
    assertEquals("pt", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("pob"))
    assertEquals("pt", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("pb"))
    assertEquals("pt", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("pt-BR"))
    assertEquals("pt", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("por"))
    assertEquals("bn", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("ben"))
    assertEquals("bn", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("bn-BD"))
    assertEquals("bn", PlayerStartupSubtitles.normalizeSubtitleLanguageKey("Bangla"))
    assertEquals("English", PlayerStartupSubtitles.canonicalLanguageDisplayName("en-US"))
    assertEquals("Bengali", PlayerStartupSubtitles.canonicalLanguageDisplayName("ben"))
    assertEquals("Portuguese", PlayerStartupSubtitles.canonicalLanguageDisplayName("pob"))
  }

  @Test
  fun deduplicatesByNormalizedLangAddonAndUrlAndSortsPreferredSecondaryAlpha() {
    val raw =
      listOf(
        AddonSubtitleOption(id = "1", url = "https://subs.example.com/bn1.srt?utm_source=x#top", langCode = "ben", langLabel = "Bengali", addonName = "PenguPlay", isVtt = false),
        AddonSubtitleOption(id = "2", url = "https://subs.example.com/bn1.srt?ref=y", langCode = "bn-BD", langLabel = "Bangla", addonName = "penguplay", isVtt = false),
        AddonSubtitleOption(id = "3", url = "https://subs.example.com/en1.srt?b=2&a=1", langCode = "eng", langLabel = "English", addonName = "PenguPlay", isVtt = false),
        AddonSubtitleOption(id = "4", url = "https://subs.example.com/en1.srt?a=1&b=2", langCode = "en-US", langLabel = "English (US)", addonName = "PenguPlay", isVtt = false),
        AddonSubtitleOption(id = "5", url = "https://subs.example.com/en2.vtt", langCode = "en-GB", langLabel = "English (UK)", addonName = "PenguPlay", isVtt = true),
        AddonSubtitleOption(id = "6", url = "https://subs.example.com/ar1.srt", langCode = "ara", langLabel = "Arabic", addonName = "OpenSubtitles v3", isVtt = false),
        AddonSubtitleOption(id = "7", url = "https://subs.example.com/es1.srt", langCode = "spa", langLabel = "Spanish", addonName = "OpenSubtitles v3", isVtt = false),
      )

    val deduped =
      PlayerStartupSubtitles.deduplicateAndSortAddonSubtitles(
        items = raw,
        preferredLanguage = "en-US",
        secondaryPreferredLanguage = "es",
      )
    assertEquals(5, deduped.size)

    val groups =
      PlayerStartupSubtitles.groupAddonSubtitles(
        items = raw,
        preferredLanguage = "en-US",
        secondaryPreferredLanguage = "es",
      )
    assertEquals(listOf("English", "Spanish", "Arabic", "Bengali"), groups.map { it.first })
    assertEquals(2, groups[0].second.size) // en1 + en2 kept, en1 dup dropped
    assertEquals(1, groups[3].second.size) // bn1 dup dropped
  }

  @Test
  fun mergeStreamAndAddonSubtitlesKeepsEmbeddedTracksIntact() {
    val embedded =
      listOf(
        SubtitleTrackOption(id = "txt:0:0:en", label = "English", language = "en", groupIndex = 0, trackIndex = 0, isExternal = false),
        SubtitleTrackOption(id = "txt:0:1:", label = "Subtitle 1", language = null, groupIndex = 0, trackIndex = 1, isExternal = false),
      )
    val external =
      listOf(
        SubtitleTrackOption(id = "addon:os:en:abc", label = "English", language = "en", isExternal = true, externalUrl = "file:///cache/sub_abc.srt", sourceLabel = "OpenSubtitles v3"),
        SubtitleTrackOption(id = "addon:os:en:abc_dup", label = "English", language = "en", isExternal = true, externalUrl = "file:///cache/sub_abc.srt", sourceLabel = "OpenSubtitles v3"),
        SubtitleTrackOption(id = "local:123", label = "movie.srt", language = "en", isExternal = true, externalUrl = "content://doc/123", sourceLabel = "Local file"),
      )

    val merged = PlayerStartupSubtitles.mergeStreamAndAddonSubtitles(embedded, external)
    assertEquals(4, merged.size)
    // Embedded tracks remain untouched at the front
    assertEquals("txt:0:0:en", merged[0].id)
    assertFalse(merged[0].isExternal)
    assertEquals("txt:0:1:", merged[1].id)
    assertFalse(merged[1].isExternal)
    // Duplicate external URL collapsed cleanly
    assertTrue(merged[2].isExternal)
    assertTrue(merged[3].isExternal)
    assertEquals("local:123", merged[3].id)
  }

  @Test
  fun findPreviewCueTextReturnsActiveOrUpcomingCue() {
    val cues =
      listOf(
        TimedSubtitleCue(startMs = 5_000L, endMs = 7_000L, text = "First real line"),
        TimedSubtitleCue(startMs = 15_000L, endMs = 18_000L, text = "Second real line"),
      )
    assertEquals("First real line", SubtitleSyncHelper.findPreviewCueText(cues, positionMs = 5_500L))
    assertEquals("Second real line", SubtitleSyncHelper.findPreviewCueText(cues, positionMs = 10_000L))
    assertEquals("First real line", SubtitleSyncHelper.findPreviewCueText(cues, positionMs = 25_000L))
    assertEquals(null, SubtitleSyncHelper.findPreviewCueText(emptyList(), positionMs = 5_000L))
  }
}
