package com.example

import com.example.data.addon.StremioMetaDetail
import com.example.data.addon.StremioVideo
import com.example.data.addon.TmdbMetadataService
import com.example.data.addon.VodCatalogItem
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbMetadataServiceTest {

  private fun mockHttpClient(handler: (String) -> Pair<Int, String>): OkHttpClient =
    OkHttpClient.Builder()
      .addInterceptor(
        Interceptor { chain ->
          val url = chain.request().url.toString()
          val (code, body) = handler(url)
          Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        }
      )
      .build()

  @Test
  fun verifyApiKey_returnsTrueOnValidConfigurationAndFalseOn401() = runBlocking {
    val client =
      mockHttpClient { url ->
        if (url.contains("/configuration?api_key=good_key")) {
          200 to """{"images":{"base_url":"http://image.tmdb.org/t/p/","secure_base_url":"https://image.tmdb.org/t/p/"},"change_keys":[]}"""
        } else {
          401 to """{"status_code":7,"status_message":"Invalid API key"}"""
        }
      }
    val service = TmdbMetadataService(httpClient = client)
    assertTrue(service.verifyApiKey("good_key"))
    assertFalse(service.verifyApiKey("bad_key"))
    assertFalse(service.verifyApiKey("   "))
  }

  @Test
  fun enrichCatalogItem_usesW780PosterW1280TextlessBackdropAndW500PngLogo() = runBlocking {
    val client =
      mockHttpClient { url ->
        when {
          url.contains("/find/tt0944947") ->
            200 to """{"tv_results":[{"id":1399,"poster_path":"/findPoster.jpg","backdrop_path":"/findBg.jpg"}]}"""
          url.contains("/tv/1399/images") ->
            200 to
              """
              {
                "posters":[{"iso_639_1":"en","file_path":"/enPoster.jpg"}],
                "backdrops":[
                  {"iso_639_1":"en","file_path":"/textedBg.jpg","vote_average":9.5},
                  {"iso_639_1":null,"file_path":"/textlessBg.jpg","vote_average":8.2}
                ],
                "logos":[
                  {"iso_639_1":"en","file_path":"/vectorLogo.svg","vote_average":9.9},
                  {"iso_639_1":"en","file_path":"/enLogo.png","vote_average":7.4}
                ]
              }
              """.trimIndent()
          else -> 404 to "{}"
        }
      }
    val service = TmdbMetadataService(httpClient = client)
    val baseItem =
      VodCatalogItem(
        id = "tt0944947",
        type = "series",
        name = "Game of Thrones",
        poster = "https://images.metahub.space/poster/medium/tt0944947/img",
        background = "https://images.metahub.space/background/medium/tt0944947/img",
        logo = "https://images.metahub.space/logo/medium/tt0944947/img",
      )

    val enriched = service.enrichCatalogItem("good_key", baseItem)
    assertEquals("https://image.tmdb.org/t/p/w780/enPoster.jpg", enriched.poster)
    assertEquals("https://image.tmdb.org/t/p/w1280/textlessBg.jpg", enriched.background)
    assertEquals("https://image.tmdb.org/t/p/w500/enLogo.png", enriched.logo)
  }

  @Test
  fun enrichMetaDetail_mergesSeasonW500EpisodeStillsAndFallsBackSilentlyOnFailure() = runBlocking {
    val client =
      mockHttpClient { url ->
        when {
          url.contains("/find/tt1111111") ->
            200 to """{"tv_results":[{"id":555,"poster_path":"/showPoster.jpg","backdrop_path":"/showBg.jpg"}]}"""
          url.contains("/tv/555/images") ->
            200 to """{"posters":[],"backdrops":[{"iso_639_1":null,"file_path":"/cleanBg.jpg","vote_average":8.0}],"logos":[{"iso_639_1":null,"file_path":"/showLogo.png","vote_average":6.0}]}"""
          url.contains("/tv/555/season/1") ->
            200 to """{"episodes":[{"episode_number":1,"still_path":"/ep1Still.jpg"},{"episode_number":2,"still_path":"/ep2Still.jpg"}]}"""
          else -> 500 to """{"status_message":"Server error"}"""
        }
      }
    val service = TmdbMetadataService(httpClient = client)
    val baseMeta =
      StremioMetaDetail(
        id = "tt1111111",
        type = "series",
        name = "Demo Series",
        poster = "https://images.metahub.space/poster/medium/tt1111111/img",
        background = "https://images.metahub.space/background/medium/tt1111111/img",
        logo = "https://images.metahub.space/logo/medium/tt1111111/img",
        videos =
          listOf(
            StremioVideo(id = "tt1111111:1:1", title = "Pilot", season = 1, episode = 1, thumbnail = "https://old.img/1.jpg"),
            StremioVideo(id = "tt1111111:1:2", title = "Next", season = 1, episode = 2, thumbnail = "https://old.img/2.jpg"),
          ),
      )

    val enriched = service.enrichMetaDetail("good_key", baseMeta, seasonNumber = 1)
    assertEquals("https://image.tmdb.org/t/p/w780/showPoster.jpg", enriched.poster)
    assertEquals("https://image.tmdb.org/t/p/w1280/cleanBg.jpg", enriched.background)
    assertEquals("https://image.tmdb.org/t/p/w500/showLogo.png", enriched.logo)
    assertEquals("https://image.tmdb.org/t/p/w500/ep1Still.jpg", enriched.videos?.get(0)?.thumbnail)
    assertEquals("https://image.tmdb.org/t/p/w500/ep2Still.jpg", enriched.videos?.get(1)?.thumbnail)

    // When key is cleared OR remote fails, silently falls back to Metahub /large/ & Cinemeta URLs
    val emptyKeyFallback = service.enrichMetaDetail("", baseMeta, seasonNumber = 1)
    assertEquals("https://images.metahub.space/poster/large/tt1111111/img", emptyKeyFallback.poster)
    assertEquals("https://images.metahub.space/background/large/tt1111111/img", emptyKeyFallback.background)
    assertEquals("https://images.metahub.space/logo/large/tt1111111/img", emptyKeyFallback.logo)
    assertEquals("https://old.img/1.jpg", emptyKeyFallback.videos?.get(0)?.thumbnail)

    val unmappedMeta =
      baseMeta.copy(
        id = "tt9999999",
        poster = "https://cinemeta.example/poster.jpg",
        background = "https://cinemeta.example/bg.jpg",
        logo = null,
      )
    val errorFallback = service.enrichMetaDetail("good_key", unmappedMeta, seasonNumber = 1)
    assertEquals("https://cinemeta.example/poster.jpg", errorFallback.poster)
    assertEquals("https://cinemeta.example/bg.jpg", errorFallback.background)
    assertEquals("https://images.metahub.space/logo/large/tt9999999/img", errorFallback.logo)
  }
}
