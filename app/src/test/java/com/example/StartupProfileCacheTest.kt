package com.example

import com.example.data.local.StartupProfileSlotSummary
import com.example.data.model.ProfileAvatarType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartupProfileCacheTest {

  @Test
  fun summaryToSnapshot_preservesCoreProfileFields() {
    val summary =
      StartupProfileSlotSummary(
        slotId = "profile_2",
        name = "Sharad",
        avatarType = ProfileAvatarType.INITIAL.name,
        photoPath = "/tmp/avatar.png",
        accentColorHex = 0xFF3B8EF3L,
      )

    val snapshot = summary.toSnapshot()
    assertEquals("profile_2", snapshot.slotId)
    assertEquals("Sharad", snapshot.profile.name)
    assertEquals(ProfileAvatarType.INITIAL, snapshot.profile.avatarType)
    assertEquals("/tmp/avatar.png", snapshot.profile.photoPath)
  }

  @Test
  fun summaryToSnapshot_fallsBackSafelyOnUnknownEnumValues() {
    val summary =
      StartupProfileSlotSummary(
        slotId = "",
        name = "",
        avatarType = "UNKNOWN_TYPE",
        avatarFrame = "UNKNOWN_FRAME",
        photoPath = "   ",
      )

    val snapshot = summary.toSnapshot()
    assertEquals("profile_1", snapshot.slotId)
    assertEquals(ProfileAvatarType.INITIAL, snapshot.profile.avatarType)
    assertNull(snapshot.profile.photoPath)
  }

  @Test
  fun startupSnapshot_preservesAppearanceFields() {
    val snapshot =
      com.example.data.local.StartupProfileSnapshot(
        onboardingComplete = true,
        hasAppearance = true,
        themeMode = "AMOLED",
        accentColor = "CUSTOM",
        customAccentHue = 195f,
        customAccentHex = "#E5E5E5",
        useGradientBackground = true,
        homeHeroStyle = "SPOTLIGHT_CAROUSEL",
        uiScale = 0.96f,
      )

    assertEquals(true, snapshot.hasAppearance)
    assertEquals("AMOLED", snapshot.themeMode)
    assertEquals("CUSTOM", snapshot.accentColor)
    assertEquals(195f, snapshot.customAccentHue)
    assertEquals("#E5E5E5", snapshot.customAccentHex)
    assertEquals(true, snapshot.useGradientBackground)
    assertEquals("SPOTLIGHT_CAROUSEL", snapshot.homeHeroStyle)
    assertEquals(0.96f, snapshot.uiScale)
  }

  @Test
  fun canonicalRowId_normalizesHomeKeysAndPreservesBuiltIns() {
    assertEquals(
      "top_10_week",
      com.example.data.addon.HomeFeedCatalogs.canonicalRowId("home_top_10_week"),
    )
    assertEquals(
      "addon_abc_movie_prime",
      com.example.data.addon.HomeFeedCatalogs.canonicalRowId("home_addon_abc_movie_prime"),
    )
    assertEquals(
      "cs_home_ext_trending",
      com.example.data.addon.HomeFeedCatalogs.canonicalRowId("cs_home_ext_trending"),
    )
    assertEquals(
      com.example.data.addon.HomeFeedCatalogs.SECTION_CONTINUE_WATCHING,
      com.example.data.addon.HomeFeedCatalogs.canonicalRowId(
        com.example.data.addon.HomeFeedCatalogs.SECTION_CONTINUE_WATCHING
      ),
    )
    assertEquals(
      com.example.data.addon.HomeFeedCatalogs.SECTION_LIVE_NOW,
      com.example.data.addon.HomeFeedCatalogs.canonicalRowId(
        com.example.data.addon.HomeFeedCatalogs.SECTION_LIVE_NOW
      ),
    )
  }

  @Test
  fun catalogRowStyle_usesLandscapeLabels() {
    assertEquals(
      "Ranking (Landscape)",
      com.example.data.model.CatalogRowStyle.RANKING_HORIZONTAL.label,
    )
    assertEquals(
      "Front Rank (Landscape)",
      com.example.data.model.CatalogRowStyle.RANKING_2_HORIZONTAL.label,
    )
    assertEquals(
      "Landscape Cards",
      com.example.data.model.CatalogRowStyle.HORIZONTAL.label,
    )
    com.example.data.model.CatalogRowStyle.entries.forEach { style ->
      org.junit.Assert.assertFalse(
        "Found leftover 'Horizontal' in ${style.name}: ${style.label}",
        style.label.contains("Horizontal", ignoreCase = true),
      )
    }
  }
}
