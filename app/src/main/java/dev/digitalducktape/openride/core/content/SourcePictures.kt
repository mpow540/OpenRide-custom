package dev.digitalducktape.openride.core.content

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The picture for each added channel (its avatar) and playlist (its cover), so the YouTube
 * screen's Channels and Playlists show them instead of a letter disc (rider's bike test,
 * 2026-12-09). Read once from the public YouTube page's `og:image` (no API key) and kept on the
 * bike; a source whose page can't be read keeps its letter disc and is tried again next launch.
 */
class SourcePictures(
    private val fetcher: FeedFetcher,
    private val store: Store,
) {
    /** Where the found pictures are kept between launches. */
    interface Store {
        fun all(): Map<String, String>
        fun put(youtubeId: String, url: String)
    }

    private val _pictures = MutableStateFlow(store.all())
    /** Picture URL by the source's YouTube id. */
    val pictures: StateFlow<Map<String, String>> = _pictures.asStateFlow()
    private val tried = mutableSetOf<String>()

    /** Looks up the pictures [sources] don't have yet, one page each, at most once per launch. */
    suspend fun ensure(sources: List<ContentSource>) = withContext(Dispatchers.IO) {
        val missing = sources.filter { it.youtubeId !in _pictures.value && synchronized(tried) { tried.add(it.youtubeId) } }
        for (source in missing) {
            val url = runCatching { ogImage(fetcher.fetchText(pageUrl(source))) }.getOrNull() ?: continue
            store.put(source.youtubeId, url)
            _pictures.update { it + (source.youtubeId to url) }
        }
    }

    companion object {
        private val PICTURE_PATTERNS = listOf(
            Regex("""<meta\s+property="og:image"\s+content="([^"]+)""""),
            Regex("""<meta\s+content="([^"]+)"\s+property="og:image""""),
            Regex("""<link\s+itemprop="thumbnailUrl"\s+href="([^"]+)""""),
            Regex("""<meta\s+name="twitter:image"\s+content="([^"]+)""""),
        )

        /** The public page whose `og:image` is the source's picture. */
        fun pageUrl(source: ContentSource): String = when (source.sourceType) {
            ContentSourceType.PLAYLIST -> "https://www.youtube.com/playlist?list=${source.youtubeId}"
            ContentSourceType.CHANNEL ->
                if (source.youtubeId.startsWith("@")) "https://www.youtube.com/${source.youtubeId}"
                else "https://www.youtube.com/channel/${source.youtubeId}"
        }

        /** The page's `og:image` URL, or `null` when it has none. */
        fun ogImage(html: String): String? = PICTURE_PATTERNS.firstNotNullOfOrNull { pattern ->
            pattern.find(html)?.groupValues?.get(1)?.replace("&amp;", "&")?.takeIf { it.startsWith("https://") }
        }
    }
}

class SharedPrefsSourcePictureStore(context: Context) : SourcePictures.Store {
    private val prefs = context.applicationContext.getSharedPreferences("source_pictures", Context.MODE_PRIVATE)
    override fun all(): Map<String, String> = prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
    override fun put(youtubeId: String, url: String) {
        prefs.edit().putString(youtubeId, url).apply()
    }
}
