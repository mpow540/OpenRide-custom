package dev.digitalducktape.openride.core.search

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.digitalducktape.openride.core.content.ContentParseException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// org.json is only a stub on the plain JVM; Robolectric supplies the real one (as for YouTubePageParserTest).
@RunWith(AndroidJUnit4::class)
class YouTubeSearchTest {

    private fun page(vararg tiles: String) =
        "<html><script>var ytInitialData = {\"contents\":{\"sectionListRenderer\":{\"contents\":[" +
            "{\"itemSectionRenderer\":{\"contents\":[${tiles.joinToString(",")}]}}]}}};</script></html>"

    private fun video(id: String, length: String?, overlay: String? = null, badge: String? = null) = """
        {"videoRenderer":{"videoId":"$id","title":{"runs":[{"text":"Climb $id"}]},
        ${length?.let { "\"lengthText\":{\"simpleText\":\"$it\"}," } ?: ""}
        "ownerText":{"runs":[{"text":"Hill Studio","navigationEndpoint":{"browseEndpoint":{"browseId":"UCabc"}}}]},
        "publishedTimeText":{"simpleText":"2 weeks ago"},
        "thumbnailOverlays":[${overlay?.let { "{\"thumbnailOverlayTimeStatusRenderer\":{\"style\":\"$it\"}}" } ?: ""}],
        "badges":[${badge?.let { "{\"metadataBadgeRenderer\":{\"style\":\"$it\"}}" } ?: ""}]}}
    """.trimIndent()

    private val parser = YouTubeSearchParser()

    @Test
    fun `reads a video with its length, channel and channel id`() {
        val result = parser.parse(page(video("a1", "45:12"))).single() as SearchResult.VideoResult
        assertEquals("a1", result.id)
        assertEquals("Climb a1", result.title)
        assertEquals(45 * 60 + 12, result.durationSec)
        assertEquals("Hill Studio", result.channelName)
        assertEquals("UCabc", result.channelId)
        assertEquals("2 weeks ago", result.publishedText)
    }

    @Test
    fun `drops live, upcoming, members-only, Shorts and very short videos`() {
        val results = parser.parse(
            page(
                video("live", null, overlay = "LIVE"),
                video("soon", null, overlay = "UPCOMING"),
                video("members", "30:00", badge = "BADGE_STYLE_TYPE_MEMBERS_ONLY"),
                video("short", "0:45"),
                video("clip", "3:10"),
                video("ok", "22:00"),
                """{"reelShelfRenderer":{"items":[${video("reel", "40:00")}]}}""",
            ),
        )
        assertEquals(listOf("ok"), results.map { it.id })
    }

    @Test
    fun `reads channels and playlists`() {
        val results = parser.parse(
            page(
                """{"channelRenderer":{"channelId":"UCx","title":{"simpleText":"Spin Loft"},
                "thumbnail":{"thumbnails":[{"url":"//yt3.example/a.jpg"}]},"videoCountText":{"simpleText":"12K subscribers"}}}""",
                """{"playlistRenderer":{"playlistId":"PLy","title":{"simpleText":"Climbs"},"videoCount":"14",
                "thumbnails":[{"thumbnails":[{"url":"https://i.ytimg.com/p.jpg"}]}],"shortBylineText":{"runs":[{"text":"Hill Studio"}]}}}""",
            ),
        )
        val channel = results[0] as SearchResult.ChannelResult
        assertEquals("Spin Loft", channel.name)
        assertEquals("https://yt3.example/a.jpg", channel.thumbnailUrl)
        assertEquals("12K subscribers", channel.detail)
        val playlist = results[1] as SearchResult.PlaylistResult
        assertEquals(14, playlist.videoCount)
        assertEquals("Hill Studio", playlist.channelName)
    }

    @Test(expected = ContentParseException::class)
    fun `a page with no result tiles counts as unreadable`() {
        parser.parse("<html><script>var ytInitialData = {\"contents\":{}};</script></html>")
    }

    @Test
    fun `a no-results page is an empty list, not an error`() {
        val html = "<html><script>var ytInitialData = {\"contents\":{\"backgroundPromoRenderer\":{}}};</script></html>"
        assertTrue(parser.parse(html).isEmpty())
    }

    @Test
    fun `length filters trim to the rider's range`() {
        assertTrue(LengthFilter.Under20.matches(15 * 60))
        assertTrue(!LengthFilter.Under20.matches(20 * 60))
        assertTrue(LengthFilter.From20To45.matches(20 * 60))
        assertTrue(!LengthFilter.From20To45.matches(45 * 60))
        assertTrue(LengthFilter.Over45.matches(45 * 60))
        assertTrue(!LengthFilter.Any.matches(4 * 60))
    }

    @Test
    fun `page url asks YouTube for the right type and length bucket`() {
        // 0x12 0x04 0x10 0x01 0x18 0x02: videos over 20 minutes.
        val url = YouTubeSearchRepository.pageUrl("climb ride", SearchKind.Videos, LengthFilter.Over45)
        assertTrue(url, url.startsWith("https://www.youtube.com/results?search_query=climb+ride&sp=EgQQARgC"))
        assertTrue(YouTubeSearchRepository.pageUrl("x", SearchKind.Videos, LengthFilter.Under20).contains("sp=EgQQARgD"))
        assertTrue(YouTubeSearchRepository.pageUrl("x", SearchKind.Channels, LengthFilter.Over45).contains("sp=EgIQAg%3D%3D"))
        assertTrue(YouTubeSearchRepository.pageUrl("x", SearchKind.Playlists, LengthFilter.Any).contains("sp=EgIQAw%3D%3D"))
    }

    @Test
    fun `api durations parse, and live streams have none`() {
        assertEquals(3723, YouTubeApiSearch.isoDurationSeconds("PT1H2M3S"))
        assertEquals(2700, YouTubeApiSearch.isoDurationSeconds("PT45M"))
        assertNull(YouTubeApiSearch.isoDurationSeconds("P0D"))
    }
}
