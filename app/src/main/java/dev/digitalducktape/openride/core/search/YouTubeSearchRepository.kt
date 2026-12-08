package dev.digitalducktape.openride.core.search

import dev.digitalducktape.openride.core.content.FeedFetcher
import dev.digitalducktape.openride.core.content.HttpStatusException
import dev.digitalducktape.openride.core.content.HttpUrlFeedFetcher
import dev.digitalducktape.openride.core.content.fetchText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder
import java.util.Base64

/**
 * YouTube search for the YouTube screen. Reads YouTube's own results page first, which needs
 * no key ([YouTubeSearchParser]); if that page can't be read and the rider has saved a YouTube
 * Data API key ([SearchKeySettings]), it searches through the API instead ([YouTubeApiSearch]).
 */
class YouTubeSearchRepository(
    private val keySettings: SearchKeySettings,
    private val fetcher: FeedFetcher = HttpUrlFeedFetcher(),
    private val parser: YouTubeSearchParser = YouTubeSearchParser(),
    private val api: YouTubeApiSearch = YouTubeApiSearch(fetcher),
) {
    /** @throws SearchException with a message ready to show when neither way works. */
    suspend fun search(query: String, kind: SearchKind, length: LengthFilter): List<SearchResult> =
        withContext(Dispatchers.IO) {
            require(kind != SearchKind.Saved) { "Saved is not a YouTube search" }
            val pageFailure = try {
                return@withContext filter(parser.parse(fetcher.fetchText(pageUrl(query, kind, length))), kind, length)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                e
            }
            val key = keySettings.apiKey.value
            if (pageFailure is IOException && pageFailure !is HttpStatusException) {
                // Offline: the API would fail the same way.
                throw SearchException("No connection. Try again.", pageFailure)
            }
            if (key.isNullOrBlank()) {
                throw SearchException("Search isn't working right now. Adding a YouTube key can fix this.", pageFailure)
            }
            try {
                filter(api.search(key, query, kind, length), kind, length)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                throw SearchException(
                    if (e is HttpStatusException && e.statusCode in 400..403) {
                        "Your YouTube key didn't work. Check it, or try again tomorrow."
                    } else {
                        "Search isn't working right now. Try again."
                    },
                    e,
                )
            }
        }

    companion object {
        /** Keeps only the kind asked for and, for videos, the rider's length range. */
        fun filter(results: List<SearchResult>, kind: SearchKind, length: LengthFilter): List<SearchResult> =
            results.filter { result ->
                when (kind) {
                    SearchKind.Videos -> result is SearchResult.VideoResult && length.matches(result.durationSec)
                    SearchKind.Channels -> result is SearchResult.ChannelResult
                    SearchKind.Playlists -> result is SearchResult.PlaylistResult
                    SearchKind.Saved -> false
                }
            }

        /**
         * The results page for [query], with YouTube's own type and length filter in `sp`: a
         * tiny protobuf, field 2 holding the result type (field 2: 1 video, 2 channel, 3
         * playlist) and the length bucket (field 3: 3 for 4–20 min, 2 for over 20).
         */
        fun pageUrl(query: String, kind: SearchKind, length: LengthFilter): String {
            val type = when (kind) {
                SearchKind.Videos, SearchKind.Saved -> 1
                SearchKind.Channels -> 2
                SearchKind.Playlists -> 3
            }
            val duration = if (kind == SearchKind.Videos) {
                when (length.youTubeDuration) {
                    "medium" -> 3
                    "long" -> 2
                    else -> null
                }
            } else {
                null
            }
            val inner = mutableListOf(0x10, type)
            if (duration != null) inner += listOf(0x18, duration)
            val bytes = (listOf(0x12, inner.size) + inner).map { it.toByte() }.toByteArray()
            val sp = Base64.getEncoder().encodeToString(bytes)
            return "https://www.youtube.com/results?search_query=${encode(query)}&sp=${encode(sp)}&hl=en&gl=US"
        }

        internal fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    }
}
