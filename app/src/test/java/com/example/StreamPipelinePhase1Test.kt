package com.example

import com.example.data.addon.StremioManifest
import com.example.data.addon.buildMagnetFromInfoHash
import com.example.data.addon.seasonEpisodeOf
import com.example.data.stream.RankOpts
import com.example.data.stream.SourceHealth
import com.example.data.stream.SourceHealthLabel
import com.example.data.stream.Stream
import com.example.data.stream.StreamCoordinator
import com.example.data.stream.StreamProbe
import com.example.data.stream.StreamRank
import com.example.data.stream.StreamSourceSpec
import com.google.gson.Gson
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StreamPipelinePhase1Test {

  @Before
  fun setUp() {
    SourceHealth.reset()
    StreamCoordinator.clearCache()
    StreamRank.hwHevcOverride = true
    StreamRank.hwAv1Override = true
    StreamCoordinator.probeFn = { true }
  }

  @After
  fun tearDown() {
    StreamRank.hwHevcOverride = null
    StreamRank.hwAv1Override = null
    StreamCoordinator.probeFn = { s -> StreamProbe.ok(s) }
    StreamCoordinator.nowMs = { System.currentTimeMillis() }
    SourceHealth.reset()
    StreamCoordinator.clearCache()
  }

  @Test
  fun sourceHealth_emaLatency_cooldown_cap400_andReset() {
    SourceHealth.recordFetch("AddonA", SourceHealth.Fetch.OK, 1000L)
    assertEquals(1000L, SourceHealth.record("AddonA").avgMs)

    SourceHealth.recordFetch("AddonA", SourceHealth.Fetch.OK, 2000L)
    // EMA = 0.7 * 1000 + 0.3 * 2000 = 1300
    assertEquals(1300L, SourceHealth.record("AddonA").avgMs)

    // 2 consecutive errors trigger cooldown
    SourceHealth.recordFetch("AddonB", SourceHealth.Fetch.ERROR, 500L)
    assertEquals(0L, SourceHealth.record("AddonB").deadAt)
    SourceHealth.recordFetch("AddonB", SourceHealth.Fetch.ERROR, 500L)
    assertTrue(SourceHealth.record("AddonB").deadAt > 0L)

    val bStatus = SourceHealth.allStatuses().firstOrNull { it.addon == "AddonB" }
    assertNotNull(bStatus)
    assertEquals(SourceHealthLabel.COOLING_DOWN, bStatus?.label)

    // 3 consecutive playback failures also trigger cooldown
    SourceHealth.recordPlayback("AddonC", ok = false)
    SourceHealth.recordPlayback("AddonC", ok = false)
    assertEquals(0L, SourceHealth.record("AddonC").deadAt)
    SourceHealth.recordPlayback("AddonC", ok = false)
    assertTrue(SourceHealth.record("AddonC").deadAt > 0L)

    // Bad URL cap at 400
    repeat(420) { idx ->
      SourceHealth.markBadUrl("https://cdn.example.com/bad-$idx.mp4")
    }
    assertTrue(SourceHealth.isBad("https://cdn.example.com/bad-419.mp4"))
    assertFalse(SourceHealth.isBad("https://cdn.example.com/bad-0.mp4"))

    // Reset clears everything
    SourceHealth.reset()
    assertTrue(SourceHealth.allStatuses().isEmpty())
    assertFalse(SourceHealth.isBad("https://cdn.example.com/bad-419.mp4"))
  }

  @Test
  fun streamRank_resolution_hash_preferredQuality_codecPenalty_andStableSort() {
    assertEquals(2160, StreamRank.resolutionOf("Movie.4K.HDR.mkv"))
    assertEquals(2160, StreamRank.resolutionOf("Title UHD Remux"))
    assertEquals(1080, StreamRank.resolutionOf("Show.1080p.WEB-DL"))
    assertEquals(720, StreamRank.resolutionOf("Clip.720p"))
    assertEquals(0, StreamRank.resolutionOf("NoResolutionHere"))

    val magnet = "magnet:?xt=urn:btih:0123456789ABCDEF0123456789ABCDEF01234567&dn=Test"
    assertEquals("btih:0123456789abcdef0123456789abcdef01234567", StreamRank.hashOf(magnet))
    assertNull(StreamRank.hashOf("https://cdn.example.com/video.mp4"))

    StreamRank.hwHevcOverride = false
    val sHevc = Stream("A", "1080p HEVC x265", "movie.mkv", "https://cdn.example.com/hevc.mkv", quality = 1080)
    val sH264 = Stream("A", "1080p H264 WEB-DL", "movie.mp4", "https://cdn.example.com/h264.mp4", quality = 1080)
    val s720 = Stream("A", "720p H264 WEB-DL", "movie720.mp4", "https://cdn.example.com/720.mp4", quality = 720)
    val rankedNoHw = StreamRank.rank(listOf(sHevc, sH264, s720), RankOpts(preferredQuality = 1080))
    assertEquals(sH264.url, rankedNoHw.first().url)

    // Preferred quality bonus lifts 720p over 1080p if user explicitly prefers 720p
    val rankedPref720 = StreamRank.rank(listOf(sH264, s720), RankOpts(preferredQuality = 720))
    assertEquals(s720.url, rankedPref720.first().url)

    // Stable descending sort preserves arrival order on exact ties
    val tie1 = Stream("A", "1080p", "tie", "https://cdn.example.com/1.mp4", quality = 1080)
    val tie2 = Stream("A", "1080p", "tie", "https://cdn.example.com/2.mp4", quality = 1080)
    val rankedTie = StreamRank.rank(listOf(tie1, tie2), RankOpts())
    assertEquals(listOf(tie1.url, tie2.url), rankedTie.map { it.url })

    assertTrue(StreamRank.isGood(sH264, RankOpts(preferredQuality = 1080)))
    assertFalse(StreamRank.isGood(Stream("A", "CAM 480p", "cam.mp4", "https://cdn.example.com/cam.mp4", quality = 480), RankOpts()))
  }

  @Test
  fun stremioManifestSupports_handlesStringAndObjectResources_andBlocksAnimeForTtOnly() {
    val gson = Gson()
    val stringManifest =
      gson.fromJson(
        """{"id":"com.example.tt","name":"TT Only","resources":["stream"],"types":["movie","series"],"idPrefixes":["tt"]}""",
        StremioManifest::class.java,
      )
    assertTrue(stringManifest.supports("stream", "movie", "tt1234567"))
    assertFalse(stringManifest.supports("stream", "series", "mal:12345"))
    assertFalse(stringManifest.supports("stream", "series", "anilist:999"))
    assertFalse(stringManifest.supports("stream", "series", "kitsu:555"))
    assertFalse(stringManifest.supports("meta", "movie", "tt1234567"))

    val objectManifest =
      gson.fromJson(
        """{"id":"com.example.obj","name":"Object Res","resources":[{"name":"stream","types":["series"],"idPrefixes":["kitsu:","mal:"]}],"types":["movie"]}""",
        StremioManifest::class.java,
      )
    assertTrue(objectManifest.supports("stream", "series", "kitsu:123:1"))
    assertTrue(objectManifest.supports("stream", "series", "mal:123:1"))
    assertFalse(objectManifest.supports("stream", "movie", "tt1234567"))
  }

  @Test
  fun seasonEpisodeOf_andBuildMagnetFromInfoHash() {
    assertEquals(1 to 12, seasonEpisodeOf("kitsu:123:12"))
    assertEquals(1 to 7, seasonEpisodeOf("mal:456:2:7"))
    assertEquals(1 to 3, seasonEpisodeOf("anilist:789:3"))
    assertEquals(2 to 5, seasonEpisodeOf("tt0903747:2:5"))

    val trackers = (1..35).map { "udp://tracker$it.example.com:6969/announce" }
    val magnet = buildMagnetFromInfoHash("ABCDEF0123456789ABCDEF0123456789ABCDEF01", "Demo", trackers)
    assertNotNull(magnet)
    val trCount = magnet!!.split("&tr=").size - 1
    assertEquals(25, trCount)
    assertTrue(magnet.startsWith("magnet:?xt=urn:btih:abcdef0123456789abcdef0123456789abcdef01"))
  }

  @Test
  fun streamCoordinator_dedupes_joinsLiveSearches_cachesTtl_andResolveBestEarlyExit() = runBlocking {
    val calls = AtomicInteger(0)
    val s1 = Stream("AddonFast", "1080p H264", "Fast", "https://cdn.example.com/fast.mp4", quality = 1080)
    val s1Dup = Stream("AddonSlow", "1080p H264", "Dup", "https://cdn.example.com/fast.mp4", quality = 1080)
    val specFast =
      StreamSourceSpec(
        addonKey = "AddonFast",
        fetcher = {
          flow {
            calls.incrementAndGet()
            emit(listOf(s1))
          }
        },
      )
    val specSlow =
      StreamSourceSpec(
        addonKey = "AddonSlow",
        fetcher = {
          flow {
            delay(250L)
            emit(listOf(s1Dup))
          }
        },
      )

    val key = StreamCoordinator.cacheKey("movie", "tt9999999", null, 2, 0)
    val f1 = StreamCoordinator.search(key, listOf(specFast, specSlow), RankOpts(preferredQuality = 1080))
    val f2 = StreamCoordinator.search(key, listOf(specFast, specSlow), RankOpts(preferredQuality = 1080))
    // Wait until done
    var waited = 0
    while (!f1.value.done && waited < 40) {
      delay(25L)
      waited += 1
    }
    assertEquals(1, calls.get())
    assertEquals(1, f1.value.streams.size)
    assertEquals(1, f2.value.streams.size)

    // ResolveBest exits early with good stream
    StreamCoordinator.probeFn = { it.url == s1.url }
    val resolved = StreamCoordinator.resolveBest(key, listOf(specFast, specSlow), RankOpts(preferredQuality = 1080))
    assertNotNull(resolved)
    assertEquals(s1.url, resolved?.first?.url)

    // Cache TTL expiration check
    val tNow = System.currentTimeMillis()
    StreamCoordinator.nowMs = { tNow + StreamCoordinator.STREAM_TTL_MS + 1_000L }
    assertNull(StreamCoordinator.getCached(key))
  }

  @Test(expected = CancellationException::class)
  fun streamCoordinator_softCall_rethrowsCancellationException() = runBlocking {
    StreamCoordinator.softCall<Unit> {
      throw CancellationException("cancel me")
    }
    Unit
  }

  @Test
  fun streamProbe_judgeResponse_validatesStatusMimeAndPayload() {
    fun makeResponse(
      url: String,
      code: Int,
      contentType: String,
      bodyText: String,
    ): Response {
      val req = Request.Builder().url(url).build()
      return Response.Builder()
        .request(req)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("msg")
        .header("Content-Type", contentType)
        .body(bodyText.toResponseBody(contentType.toMediaType()))
        .build()
    }

    assertTrue(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/a.mp4", 416, "video/mp4", ""),
        "https://cdn.example.com/a.mp4",
      )
    )
    assertFalse(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/a.mp4", 404, "text/plain", "not found"),
        "https://cdn.example.com/a.mp4",
      )
    )
    assertTrue(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/master.m3u8", 200, "application/vnd.apple.mpegurl", "#EXTM3U\n#EXT-X-VERSION:3"),
        "https://cdn.example.com/master.m3u8",
      )
    )
    assertFalse(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/master.m3u8", 200, "application/vnd.apple.mpegurl", "<html>blocked</html>"),
        "https://cdn.example.com/master.m3u8",
      )
    )
    assertFalse(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/video.mp4", 200, "text/html", "<!doctype html>"),
        "https://cdn.example.com/video.mp4",
      )
    )
    assertFalse(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/video.mp4", 200, "application/json", """{"error":"expired"}"""),
        "https://cdn.example.com/video.mp4",
      )
    )
    assertFalse(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/video.mp4", 200, "application/octet-stream", "  {bad}"),
        "https://cdn.example.com/video.mp4",
      )
    )
    assertTrue(
      StreamProbe.judgeResponse(
        makeResponse("https://cdn.example.com/video.mp4", 206, "video/mp4", "ftypisom"),
        "https://cdn.example.com/video.mp4",
      )
    )
  }
}
