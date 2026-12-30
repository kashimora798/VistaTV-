package com.example

import com.example.data.parser.ChannelNameCleaner
import com.example.data.parser.DefaultManifestCatalog
import com.example.data.parser.M3uParser
import com.example.data.parser.UniversalChannelCategorizer
import com.example.ui.viewmodel.formatVideoResolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

  @Test
  fun parsesBundledManifestChannelsWithMetadata() {
    val channels = M3uParser.parse(DefaultManifestCatalog.bundledDefaultM3u)
    assertTrue(channels.size >= 14)

    val dw = channels.first()
    assertEquals(101, dw.number)
    assertEquals("DW News HD", dw.name)
    assertEquals("DW News", dw.displayName)
    assertEquals("News", dw.groupTitle)
    assertEquals("News", dw.originalGroup)
    assertEquals("News", dw.subCategory)
    assertTrue(dw.streamUrl.startsWith("https://"))
  }

  @Test
  fun parsesCustomM3uPreservingOriginalGroupAndAssigningSubCategory() {
    val raw =
      """
      #EXTM3U
      #EXTINF:-1 group-title="India" tvg-logo="https://example.com/africa/logo.png",IN| Cartoon Network HD
      https://stream.example.com/cn.m3u8
      #EXTINF:-1 group-title="Africa",ASIA-IN| Discovery Kids FHD
      http://stream.example.com/dkids.m3u8
      #EXTINF:-1,IND| Star Sports 1 50fps
      http://stream.example.com/ss1.m3u8
      """.trimIndent()

    val parsed = M3uParser.parse(raw, startingChannelNumber = 500)
    assertEquals(3, parsed.size)
    // Original India group untouched, subCategory is Kids, logo URL never causes region change
    assertEquals(500, parsed[0].number)
    assertEquals("India", parsed[0].originalGroup)
    assertEquals("Kids", parsed[0].subCategory)
    assertEquals("Cartoon Network", parsed[0].displayName)
    // India prefix guarded against mislabeled "Africa" group
    assertEquals(501, parsed[1].number)
    assertEquals("India", parsed[1].originalGroup)
    assertEquals("Kids", parsed[1].subCategory)
    // Blank group with IND| prefix resolves safely to India, subCategory Sports
    assertEquals(502, parsed[2].number)
    assertEquals("India", parsed[2].originalGroup)
    assertEquals("Sports", parsed[2].subCategory)
  }

  @Test
  fun cleansRawPrefixesAndTechnicalTags() {
    assertEquals("DD Urdu", ChannelNameCleaner.getDisplayName("IN| DD URDU SD"))
    assertEquals("Star Sports 1", ChannelNameCleaner.getDisplayName("IND| Star Sports 1 FHD 50fps"))
    assertEquals("Aaj Tak", ChannelNameCleaner.getDisplayName("INDIA: AAJ TAK HD (1080p)"))
    assertEquals("BBC World News", ChannelNameCleaner.getDisplayName("UK| BBC World News [HEVC] 4K"))
    assertEquals("CNN", ChannelNameCleaner.getDisplayName("US| CNN UHD MULTI"))
    assertEquals("Discovery Kids", ChannelNameCleaner.getDisplayName("ASIA-IN| Discovery Kids HD"))
  }

  @Test
  fun classifiesChannelsUniversallyInStrictPriorityOrder() {
    // Kids beats Infotainment ("Discovery Kids")
    assertEquals("Kids", UniversalChannelCategorizer.classify("Discovery Kids", "India"))
    assertEquals("Kids", UniversalChannelCategorizer.classify("Cartoon Network", "USA"))
    assertEquals("Kids", UniversalChannelCategorizer.classify("PBS Kids HD", "USA"))
    // Word boundary prevents "CNBC" from matching Kids keyword "cn"
    assertEquals("News", UniversalChannelCategorizer.classify("CNBC Awaaz", "India"))
    assertEquals("Sports", UniversalChannelCategorizer.classify("Star Sports 1", "India"))
    assertEquals("News", UniversalChannelCategorizer.classify("DD News", "India"))
    assertEquals("Movies", UniversalChannelCategorizer.classify("Sony Max", "India"))
    assertEquals("Music", UniversalChannelCategorizer.classify("9XM", "India"))
    assertEquals("Devotional", UniversalChannelCategorizer.classify("Aastha", "India"))
    assertEquals("Infotainment", UniversalChannelCategorizer.classify("Animal Planet", "India"))
    assertEquals("Entertainment", UniversalChannelCategorizer.classify("DD Urdu", "India"))
  }

  @Test
  fun formatsVideoResolutionBucketsAccurately() {
    assertEquals("4K", formatVideoResolution(2160))
    assertEquals("1080p FHD", formatVideoResolution(1080))
    assertEquals("720p HD", formatVideoResolution(720))
    assertEquals("480p SD", formatVideoResolution(480))
    assertEquals("360p SD", formatVideoResolution(360))
  }
}
