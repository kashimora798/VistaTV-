package com.example.data.parser

import com.example.data.local.EpgProgramEntity
import java.util.Calendar

data class BuiltInManifestPreset(
  val title: String,
  val subtitle: String,
  val url: String,
)

object DefaultManifestCatalog {

  const val BUILT_IN_MANIFEST_URL = "asset://nova_default_lineup.m3u"

  val publicManifestPresets =
    listOf(
      BuiltInManifestPreset(
        title = "IPTV-Org News",
        subtitle = "Global live news & headline streams",
        url = "https://iptv-org.github.io/iptv/categories/news.m3u",
      ),
      BuiltInManifestPreset(
        title = "IPTV-Org Sports",
        subtitle = "Live sports, motorsports & action",
        url = "https://iptv-org.github.io/iptv/categories/sports.m3u",
      ),
      BuiltInManifestPreset(
        title = "IPTV-Org Movies",
        subtitle = "Free cinema & classic film streams",
        url = "https://iptv-org.github.io/iptv/categories/movies.m3u",
      ),
      BuiltInManifestPreset(
        title = "IPTV-Org Documentary",
        subtitle = "Science, nature & exploration",
        url = "https://iptv-org.github.io/iptv/categories/documentary.m3u",
      ),
      BuiltInManifestPreset(
        title = "IPTV-Org Music",
        subtitle = "24/7 music video & concert channels",
        url = "https://iptv-org.github.io/iptv/categories/music.m3u",
      ),
      BuiltInManifestPreset(
        title = "IPTV-Org Kids",
        subtitle = "Family-friendly animation & shows",
        url = "https://iptv-org.github.io/iptv/categories/kids.m3u",
      ),
    )

  /**
   * Default M3U manifest bundled with public, royalty-free HLS streams so VistaTV works
   * out-of-the-box for instant streaming and offline manifest caching.
   */
  val bundledDefaultM3u =
    """
    #EXTM3U
    #EXTINF:-1 tvg-id="dw-english" tvg-chno="101" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/7/75/Deutsche_Welle_symbol_2012.svg/240px-Deutsche_Welle_symbol_2012.svg.png" group-title="News",DW News HD
    https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/index.m3u8
    #EXTINF:-1 tvg-id="france24-en" tvg-chno="102" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/en/thumb/6/65/FRANCE_24_logo.svg/240px-FRANCE_24_logo.svg.png" group-title="News",France 24 English
    https://live.france24.com/hls/live/2037218/F24_EN_HI_HLS/master.m3u8
    #EXTINF:-1 tvg-id="aljazeera-en" tvg-chno="103" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/en/thumb/f/f2/Aljazeera_eng.svg/240px-Aljazeera_eng.svg.png" group-title="News",Al Jazeera English
    https://live-hls-web-aje.getaj.net/AJE/index.m3u8
    #EXTINF:-1 tvg-id="cbs-news" tvg-chno="104" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/1/19/CBS_News.svg/240px-CBS_News.svg.png" group-title="News",CBS News 24/7
    https://cbsn-us.cbsnstream.cbsnews.com/out/v1/55a8648e8f134e82a470f83d562deeca/master.m3u8
    #EXTINF:-1 tvg-id="abc-news-au" tvg-chno="105" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/8/87/ABC_News_Australia_logo_2022.svg/240px-ABC_News_Australia_logo_2022.svg.png" group-title="News",ABC News Live
    https://abc-iview-mediapackagestreams-2.akamaized.net/out/v1/6e1cc6d25ec0480ea099a5399d73bc4b/index.m3u8
    #EXTINF:-1 tvg-id="redbull-tv" tvg-chno="120" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/5/5d/Red_Bull_TV_logo.svg/240px-Red_Bull_TV_logo.svg.png" group-title="Sports",Red Bull TV
    https://rbmn-live.akamaized.net/hls/live/590964/BoRB-AT/master.m3u8
    #EXTINF:-1 tvg-id="nhk-world" tvg-chno="130" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/7/7b/NHK_World.svg/240px-NHK_World.svg.png" group-title="Documentary",NHK World Japan
    https://nhkwlive-ojp.akamaized.net/hls/live/2003459/nhkwlive-ojp-en/index.m3u8
    #EXTINF:-1 tvg-id="nasa-tv" tvg-chno="131" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/NASA_logo.svg/240px-NASA_logo.svg.png" group-title="Documentary",NASA Plus Stream
    https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8
    #EXTINF:-1 tvg-id="apple-bipbop" tvg-chno="140" tvg-language="English" group-title="Entertainment",Nova Cinema Showcase
    https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8
    #EXTINF:-1 tvg-id="mux-tears" tvg-chno="150" tvg-language="English" group-title="Movies",Tears of Steel 4K
    https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8
    #EXTINF:-1 tvg-id="mux-bunny" tvg-chno="166" tvg-language="English" group-title="Kids",Big Buck Bunny Toons
    https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8
    #EXTINF:-1 tvg-id="sintel-hd" tvg-chno="167" tvg-language="English" group-title="Kids",Sintel Adventure HD
    https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8
    #EXTINF:-1 tvg-id="bloomberg-tv" tvg-chno="143" tvg-language="English" tvg-logo="https://upload.wikimedia.org/wikipedia/commons/thumb/5/56/Bloomberg_Television_logo.svg/240px-Bloomberg_Television_logo.svg.png" group-title="Business",Bloomberg Global
    https://liveprodusphoenixeast.global.ssl.fastly.net/USPhx-HD/Channel-TX-USPhx-AWS-virginia-1/Source-USPhx-16k-1-s6lk2-BP-07-02-81ykIWnsMsg_live/livepkgr_2.m3u8
    #EXTINF:-1 tvg-id="tastemade" tvg-chno="170" tvg-language="English" group-title="Lifestyle",Tastemade Kitchen
    https://tastemade-xumo.amagi.tv/playlist.m3u8
    #EXTINF:-1 tvg-id="vevo-pop" tvg-chno="183" tvg-language="English" group-title="Music",Live Concert Hits
    https://test-streams.mux.dev/dai-discontinuity-deltatre/manifest.m3u8
    """.trimIndent()
}

object EpgScheduleBuilder {

  private val categoryProgramCatalog: Map<String, List<Pair<String, String>>> =
    mapOf(
      "News" to
        listOf(
          "World Briefing Live" to
            "Breaking international developments, live correspondent reports, and headline analysis.",
          "Global Markets & Policy" to
            "Economic updates, diplomatic summits, and real-time market reactions across time zones.",
          "The Evening Desk" to
            "In-depth reporting on science, technology, and global affairs with studio guests.",
          "Midnight Express" to
            "Continuous live newsroom coverage with regional weather and late-breaking updates.",
        ),
      "Sports" to
        listOf(
          "Extreme Action Live" to
            "High-octane motorsports, alpine freeride, and international endurance highlights.",
          "Championship Replay" to
            "Full match highlights and tactical breakdown from this week's premier matchups.",
          "Sideline Studio" to
            "Live athlete interviews, training camp dispatches, and tournament previews.",
          "Global Race Series" to
            "Non-stop trackside coverage and behind-the-scenes paddock commentary.",
        ),
      "Movies" to
        listOf(
          "Tears of Steel (Director's Cut)" to
            "In a futuristic Amsterdam, a group of warriors and scientists battle to save humanity.",
          "Midnight Cinema Club" to
            "Curated independent feature films and restored sci-fi classics in HD.",
          "Silver Screen Premiere" to
            "Award-winning dramatic storytelling and international festival favorites.",
          "Late Night Thriller" to
            "Suspenseful cinema featuring gripping cinematography and original soundtracks.",
        ),
      "Kids" to
        listOf(
          "Big Buck Bunny Adventures" to
            "Follow a gentle giant rabbit as he outsmarts mischievous woodland critters.",
          "Sintel & The Dragon" to
            "A brave young traveler embarks on a mythic quest to reunite with her companion.",
          "Morning Toon Jam" to
            "Colorful animated shorts, sing-alongs, and creative storytelling for all ages.",
          "Junior Inventors" to
            "Fun science experiments, playful puzzles, and imaginative animated episodes.",
        ),
      "Documentary" to
        listOf(
          "Orbiting Earth Live" to
            "Live telemetry, astronaut dispatches, and breathtaking views from low Earth orbit.",
          "Architecture & Craft" to
            "Exploring master builders, sustainable cities, and centuries-old artisan traditions.",
          "Frontiers of Cosmos" to
            "Deep-space telescope discoveries and missions to the outer solar system.",
          "Wild Horizons" to
            "A cinematic journey across untouched ecosystems and alpine wildlife sanctuaries.",
        ),
      "Business" to
        listOf(
          "Opening Bell Live" to
            "Pre-market futures, tech earnings calls, and global currency analysis.",
          "The Tech Exchange" to
            "Interviews with founders, semiconductor analysts, and venture strategists.",
          "Closing Summary" to
            "Comprehensive wrap-up of equities, commodities, and global bond yields.",
          "Asia-Europe Crossover" to
            "Live desk handoff covering Tokyo, Singapore, Frankfurt, and London.",
        ),
      "Music" to
        listOf(
          "Acoustic Sessions" to
            "Intimate live studio performances from emerging indie and electronic artists.",
          "Global Top 40" to
            "Back-to-back curated music videos and festival stage highlights.",
          "Late Night Lo-Fi & Chill" to
            "Ambient beats, instrumental grooves, and late-evening visual mixes.",
          "Arena Encore" to
            "Memorable stadium concert recordings remastered in crisp stereo.",
        ),
      "Lifestyle" to
        listOf(
          "Chef's Table Express" to
            "Street food journeys, seasonal recipes, and culinary craft from global kitchens.",
          "Modern Minimalist Homes" to
            "Touring inspired architectural residences and clever small-space designs.",
          "Weekend Escape" to
            "Scenic rail routes, coastal towns, and boutique travel itineraries.",
          "Artisan Roasters" to
            "Behind the scenes with specialty coffee growers and pastry chefs.",
        ),
      "Entertainment" to
        listOf(
          "Nova Showcase Live" to
            "High-frame-rate cinema demos, live variety specials, and studio features.",
          "Behind the Lens" to
            "Filmmakers and visual effects artists reveal how modern blockbusters are made.",
          "Prime Time Special" to
            "Spotlight interviews, comedy sets, and live audience performances.",
          "Encore Presentation" to
            "Rebroadcast of tonight's most-watched live variety broadcast.",
        ),
    )

  data class ProgramSlot(
    val title: String,
    val description: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
  )

  fun currentSlotFor(
    channelNumber: Int,
    groupTitle: String,
    nowMs: Long = System.currentTimeMillis(),
    channelName: String = "",
    customDescription: String? = null,
  ): ProgramSlot {
    val slotDurationMs = 60 * 60_000L
    val bucket = (nowMs / slotDurationMs)
    val start = bucket * slotDurationMs
    val end = start + slotDurationMs
    val isMovieChannel =
      groupTitle.contains("movie", ignoreCase = true) ||
        groupTitle.contains("cinema", ignoreCase = true) ||
        channelName.contains("movie", ignoreCase = true) ||
        channelName.contains("cinema", ignoreCase = true) ||
        channelName.contains("pictures", ignoreCase = true) ||
        channelName.contains("flix", ignoreCase = true)

    val title = if (isMovieChannel) "Live Movie" else "Live Channel"
    val cleanChannel = channelName.ifBlank { "Channel $channelNumber" }
    val desc =
      customDescription?.trim()?.takeIf { it.isNotBlank() }
        ?: if (isMovieChannel) {
          "Live movie broadcast streaming on $cleanChannel"
        } else {
          "Live broadcast streaming on $cleanChannel · $groupTitle"
        }

    return ProgramSlot(
      title = title,
      description = desc,
      startTimeMs = start,
      endTimeMs = end,
    )
  }

  fun buildGuideForChannel(
    channelId: String,
    channelNumber: Int,
    groupTitle: String,
    timelineStartMs: Long,
    timelineEndMs: Long,
    channelName: String = "",
    customDescription: String? = null,
  ): List<com.example.data.model.EpgProgram> {
    val isMovieChannel =
      groupTitle.contains("movie", ignoreCase = true) ||
        groupTitle.contains("cinema", ignoreCase = true) ||
        channelName.contains("movie", ignoreCase = true) ||
        channelName.contains("cinema", ignoreCase = true)
    val label = if (isMovieChannel) "Live Movie" else "Live Channel"
    val cleanChannel = channelName.ifBlank { "Channel $channelNumber" }
    val desc =
      customDescription?.trim()?.takeIf { it.isNotBlank() }
        ?: if (isMovieChannel) "Live movie stream on $cleanChannel"
        else "Live stream on $cleanChannel · $groupTitle"

    val slotDurationMs = 60 * 60_000L
    val result = mutableListOf<com.example.data.model.EpgProgram>()
    var cursor = timelineStartMs
    var slot = 0
    while (cursor < timelineEndMs) {
      val end = (cursor + slotDurationMs).coerceAtMost(timelineEndMs)
      result.add(
        com.example.data.model.EpgProgram(
          id = "${channelId}_$slot",
          channelId = channelId,
          channelNumber = channelNumber,
          title = label,
          description = desc,
          category = groupTitle,
          startTimeMs = cursor,
          endTimeMs = end,
        )
      )
      cursor = end
      slot++
    }
    return result
  }

  fun buildScheduleForChannels(
    channels: List<ParsedM3uChannel>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<EpgProgramEntity> {
    val calendar =
      Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.HOUR_OF_DAY, -2)
      }
    val baseWindowStart = calendar.timeInMillis
    val slotDurationMs = 60 * 60_000L

    val result = mutableListOf<EpgProgramEntity>()
    channels.forEach { channel ->
      val isMovieChannel =
        channel.groupTitle.contains("movie", ignoreCase = true) ||
          channel.groupTitle.contains("cinema", ignoreCase = true) ||
          channel.name.contains("movie", ignoreCase = true) ||
          channel.name.contains("cinema", ignoreCase = true)
      val title = if (isMovieChannel) "Live Movie" else "Live Channel"
      val desc =
        if (isMovieChannel) "Live movie stream on ${channel.name}"
        else "Live stream on ${channel.name} · ${channel.groupTitle}"

      var cursor = baseWindowStart
      val endLimit = nowMs + 6 * 3600_000L
      var slot = 0
      while (cursor < endLimit) {
        val end = cursor + slotDurationMs
        result.add(
          EpgProgramEntity(
            id = "${channel.id}_$slot",
            channelId = channel.id,
            channelNumber = channel.number,
            title = title,
            description = desc,
            category = channel.groupTitle,
            startTimeMs = cursor,
            endTimeMs = end,
          )
        )
        cursor = end
        slot++
      }
    }
    return result
  }
}
