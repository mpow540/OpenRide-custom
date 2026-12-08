package dev.digitalducktape.openride.core.search

import dev.digitalducktape.openride.core.content.FeedFetcher
import dev.digitalducktape.openride.core.content.fetchText
import org.json.JSONObject

/**
 * Search through the YouTube Data API v3, used only when the results page can't be read and
 * the rider has saved their own key. A search costs 100 of the key's 10,000 free daily units
 * (plus 1 for the video lengths), so about 100 searches a day.
 */
class YouTubeApiSearch(private val fetcher: FeedFetcher) {

    fun search(key: String, query: String, kind: SearchKind, length: LengthFilter): List<SearchResult> {
        val type = when (kind) {
            SearchKind.Videos, SearchKind.Saved -> "video"
            SearchKind.Channels -> "channel"
            SearchKind.Playlists -> "playlist"
        }
        val duration = length.youTubeDuration?.takeIf { kind == SearchKind.Videos }
        val url = buildString {
            append("$BASE/search?part=snippet&maxResults=25&type=$type")
            append("&q=").append(YouTubeSearchRepository.encode(query))
            if (duration != null) append("&videoDuration=$duration")
            append("&key=").append(YouTubeSearchRepository.encode(key))
        }
        val items = JSONObject(fetcher.fetchText(url)).optJSONArray("items") ?: return emptyList()
        val entries = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
        return when (kind) {
            SearchKind.Videos, SearchKind.Saved -> videos(key, entries)
            SearchKind.Channels -> entries.mapNotNull { item ->
                val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
                val id = item.optJSONObject("id")?.optString("channelId")?.ifEmpty { null } ?: return@mapNotNull null
                SearchResult.ChannelResult(id, snippet.optString("title"), thumbnail(snippet), null)
            }
            SearchKind.Playlists -> entries.mapNotNull { item ->
                val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
                val id = item.optJSONObject("id")?.optString("playlistId")?.ifEmpty { null } ?: return@mapNotNull null
                SearchResult.PlaylistResult(id, snippet.optString("title"), thumbnail(snippet), snippet.optString("channelTitle"), null)
            }
        }
    }

    /** Search results carry no length, so one `videos` call fetches them, and drops anything live. */
    private fun videos(key: String, entries: List<JSONObject>): List<SearchResult> {
        val ids = entries.mapNotNull { it.optJSONObject("id")?.optString("videoId")?.ifEmpty { null } }
        if (ids.isEmpty()) return emptyList()
        val url = "$BASE/videos?part=snippet,contentDetails&id=${ids.joinToString(",")}" +
            "&key=${YouTubeSearchRepository.encode(key)}"
        val items = JSONObject(fetcher.fetchText(url)).optJSONArray("items") ?: return emptyList()
        val byId = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.associateBy { it.optString("id") }
        return ids.mapNotNull { id ->
            val item = byId[id] ?: return@mapNotNull null
            val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
            if (snippet.optString("liveBroadcastContent", "none") != "none") return@mapNotNull null
            val seconds = isoDurationSeconds(item.optJSONObject("contentDetails")?.optString("duration").orEmpty())
                ?: return@mapNotNull null
            if (seconds < SearchRules.MIN_VIDEO_SEC) return@mapNotNull null
            SearchResult.VideoResult(
                id = id,
                title = snippet.optString("title"),
                thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                channelName = snippet.optString("channelTitle"),
                channelId = snippet.optString("channelId").ifEmpty { null },
                durationSec = seconds,
                publishedText = null,
            )
        }
    }

    private fun thumbnail(snippet: JSONObject): String {
        val thumbs = snippet.optJSONObject("thumbnails") ?: return ""
        return listOf("high", "medium", "default").firstNotNullOfOrNull {
            thumbs.optJSONObject(it)?.optString("url")?.ifEmpty { null }
        }.orEmpty()
    }

    companion object {
        private const val BASE = "https://www.googleapis.com/youtube/v3"

        /** `PT1H2M3S` → 3723. Null for anything else (such as `P0D` for a live stream). */
        fun isoDurationSeconds(text: String): Int? {
            val match = Regex("""^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$""").matchEntire(text) ?: return null
            val (h, m, s) = match.destructured
            if (h.isEmpty() && m.isEmpty() && s.isEmpty()) return null
            return (h.toIntOrNull() ?: 0) * 3600 + (m.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
        }
    }
}
