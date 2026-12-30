package com.example

import com.example.data.addon.VodCatalogItem
import com.example.data.local.HomeFeedCacheSnapshot
import com.example.data.local.HomeFeedDiskCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedDiskCacheTest {

  @Test
  fun serializeAndDeserialize_roundTripsValidHeroAndRows() {
    val snapshot =
      HomeFeedCacheSnapshot(
        schemaVersion = HomeFeedCacheSnapshot.CURRENT_SCHEMA_VERSION,
        savedAtMs = 123456L,
        profileSlotId = "profile_1",
        trendingMovies =
          listOf(
            VodCatalogItem(
              id = "tt1375666",
              type = "movie",
              name = "Inception",
              poster = "https://example.com/p.jpg",
              background = "https://example.com/b.jpg",
            ),
          ),
        trendingSeries =
          listOf(
            VodCatalogItem(
              id = "tt0944947",
              type = "series",
              name = "Game of Thrones",
              poster = "https://example.com/got.jpg",
            ),
          ),
        homeFeedCatalogs =
          mapOf(
            "row_popular_movies" to
              listOf(
                VodCatalogItem(id = "tt0133093", type = "movie", name = "The Matrix"),
              ),
          ),
      )

    val json = HomeFeedDiskCache.serialize(snapshot)
    val restored = HomeFeedDiskCache.deserialize(json)

    assertNotNull(restored)
    assertEquals(1, restored!!.trendingMovies.size)
    assertEquals("Inception", restored.trendingMovies.first().name)
    assertEquals(1, restored.trendingSeries.size)
    assertEquals("Game of Thrones", restored.trendingSeries.first().name)
    assertEquals(1, restored.homeFeedCatalogs["row_popular_movies"]?.size)
  }

  @Test
  fun deserialize_invalidOrCorruptJson_returnsNullSafely() {
    assertNull(HomeFeedDiskCache.deserialize(""))
    assertNull(HomeFeedDiskCache.deserialize("{broken"))
    assertNull(HomeFeedDiskCache.deserialize("{\"schemaVersion\":999}"))
    assertNull(HomeFeedDiskCache.deserialize("{\"schemaVersion\":1,\"trendingMovies\":[]}"))
  }

  @Test
  fun deserialize_filtersBlankEntriesAndCapsRows() {
    val manyRows =
      (1..30).associate { i ->
        "row_$i" to (1..25).map { j -> VodCatalogItem(id = "id_${i}_$j", type = "movie", name = "Title $j") }
      }
    val snapshot =
      HomeFeedCacheSnapshot(
        trendingMovies = listOf(VodCatalogItem(id = "", type = "movie", name = "Bad")),
        homeFeedCatalogs = manyRows,
      )

    val restored = HomeFeedDiskCache.deserialize(HomeFeedDiskCache.serialize(snapshot))
    assertNotNull(restored)
    assertTrue(restored!!.trendingMovies.isEmpty())
    assertEquals(24, restored.homeFeedCatalogs.size)
    restored.homeFeedCatalogs.values.forEach { items ->
      assertEquals(20, items.size)
    }
  }

  @Test
  fun deserialize_oldSchemaVersion_returnsNullToTriggerCleanRefresh() {
    val legacyV1 =
      """{"schemaVersion":1,"trendingMovies":[{"id":"tt1375666","type":"movie","name":"Inception"}]}"""
    assertNull(HomeFeedDiskCache.deserialize(legacyV1))
  }

  @Test
  fun deserialize_missingOptionalListsAndNullEntries_sanitizesSafelyWithoutNpe() {
    val schemaV2MissingLists =
      """
      {
        "schemaVersion": 2,
        "trendingMovies": [
          {"id":"tt1375666","type":"movie","name":"Inception"},
          {"id":"tt0133093","type":"movie","name":"The Matrix","genres":["Sci-Fi",null,"Action"],"originCountries":[null,"US"]}
        ],
        "homeFeedCatalogs": {
          "row_1": [
            null,
            {"id":"tt0944947","type":"series","name":"Game of Thrones"}
          ]
        }
      }
      """.trimIndent()

    val restored = HomeFeedDiskCache.deserialize(schemaV2MissingLists)
    assertNotNull(restored)
    assertEquals(2, restored!!.trendingMovies.size)
    val first = restored.trendingMovies[0]
    assertTrue(first.safeGenres().isEmpty())
    assertTrue(first.safeOriginCountries().isEmpty())
    assertEquals(0, first.genres.size)
    assertEquals(0, first.originCountries.size)

    val second = restored.trendingMovies[1]
    assertEquals(listOf("Sci-Fi", "Action"), second.genres)
    assertEquals(listOf("US"), second.originCountries)

    val rowItems = restored.homeFeedCatalogs["row_1"]
    assertNotNull(rowItems)
    assertEquals(1, rowItems!!.size)
    assertTrue(rowItems[0].originCountries.isEmpty())
    assertTrue(rowItems[0].genres.isEmpty())
  }
}
