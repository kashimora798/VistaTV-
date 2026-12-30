package com.example

import com.example.data.model.CatalogSizeOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogSizeOptionTest {

  @Test
  fun boundsMatchSmallAndLargeHardCaps() {
    assertEquals(88f, CatalogSizeOption.posterWidthForFraction(0f), 0.001f)
    assertEquals(164f, CatalogSizeOption.landscapeWidthForFraction(0f), 0.001f)
    assertEquals(96f, CatalogSizeOption.rankingWidthForFraction(0f), 0.001f)

    assertEquals(154f, CatalogSizeOption.posterWidthForFraction(1f), 0.001f)
    assertEquals(276f, CatalogSizeOption.landscapeWidthForFraction(1f), 0.001f)
    assertEquals(162f, CatalogSizeOption.rankingWidthForFraction(1f), 0.001f)

    // Out-of-range inputs stay strictly clamped
    assertEquals(88f, CatalogSizeOption.posterWidthForFraction(-1f), 0.001f)
    assertEquals(154f, CatalogSizeOption.posterWidthForFraction(2f), 0.001f)
    assertEquals(164f, CatalogSizeOption.landscapeWidthForFraction(-0.5f), 0.001f)
    assertEquals(276f, CatalogSizeOption.landscapeWidthForFraction(1.5f), 0.001f)
  }

  @Test
  fun interpolationIsMonotonicAndNearestPresetRoundTrips() {
    var prevPoster = 0f
    var prevLandscape = 0f
    var prevRanking = 0f
    for (i in 0..20) {
      val f = i / 20f
      val p = CatalogSizeOption.posterWidthForFraction(f)
      val l = CatalogSizeOption.landscapeWidthForFraction(f)
      val r = CatalogSizeOption.rankingWidthForFraction(f)
      assertTrue("poster monotonic at $f", p >= prevPoster)
      assertTrue("landscape monotonic at $f", l >= prevLandscape)
      assertTrue("ranking monotonic at $f", r >= prevRanking)
      prevPoster = p
      prevLandscape = l
      prevRanking = r
    }

    CatalogSizeOption.entries.forEach { preset ->
      assertEquals(preset, CatalogSizeOption.nearestPreset(preset.sliderFraction))
    }
  }
}
