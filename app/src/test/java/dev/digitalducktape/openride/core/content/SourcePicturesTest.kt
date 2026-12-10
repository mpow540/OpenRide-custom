package dev.digitalducktape.openride.core.content

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourcePicturesTest {

    private fun source(id: String, type: ContentSourceType = ContentSourceType.CHANNEL) = ContentSource(
        sourceType = type, youtubeId = id, displayName = "Bike the World", category = ContentCategory.Scenic, builtIn = true, position = 0,
    )

    @Test
    fun `reads the og image and unescapes it`() {
        val html = """<head><meta property="og:image" content="https://yt3.googleusercontent.com/abc=s900-c-k?x=1&amp;y=2"></head>"""
        assertEquals("https://yt3.googleusercontent.com/abc=s900-c-k?x=1&y=2", SourcePictures.ogImage(html))
        assertNull(SourcePictures.ogImage("<head></head>"))
        // Other shapes the page can carry its picture in.
        assertEquals("https://img/a", SourcePictures.ogImage("""<meta content="https://img/a" property="og:image">"""))
        assertEquals("https://img/b", SourcePictures.ogImage("""<link itemprop="thumbnailUrl" href="https://img/b">"""))
    }

    @Test
    fun `channel, handle and playlist pages`() {
        assertEquals("https://www.youtube.com/channel/UC123", SourcePictures.pageUrl(source("UC123")))
        assertEquals("https://www.youtube.com/@bike", SourcePictures.pageUrl(source("@bike")))
        assertEquals("https://www.youtube.com/playlist?list=PL9", SourcePictures.pageUrl(source("PL9", ContentSourceType.PLAYLIST)))
    }

    @Test
    fun `found pictures are kept, and a failed page is skipped`() = runBlocking {
        val kept = mutableMapOf<String, String>()
        val store = object : SourcePictures.Store {
            override fun all() = kept.toMap()
            override fun put(youtubeId: String, url: String) { kept[youtubeId] = url }
        }
        val fetcher = FeedFetcher { url ->
            if (url.endsWith("UC1")) """<meta property="og:image" content="https://img/1">""".byteInputStream()
            else throw java.io.IOException("down")
        }
        val pictures = SourcePictures(fetcher, store)
        pictures.ensure(listOf(source("UC1"), source("UC2")))
        assertEquals(mapOf("UC1" to "https://img/1"), pictures.pictures.value)
        assertEquals(mapOf("UC1" to "https://img/1"), kept)
    }
}
