package dev.digitalducktape.openride.core.search

import dev.digitalducktape.openride.core.content.ContentParseException
import dev.digitalducktape.openride.core.content.DurationText
import dev.digitalducktape.openride.core.content.YouTubePageParser
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads YouTube's public search results page (`/results?search_query=…`), with no key, from
 * the `ytInitialData` JSON embedded in it: the same source [YouTubePageParser] reads channel
 * pages from.
 *
 * It walks the whole tree for result tiles instead of following the page's scaffolding, which
 * changes more often than the tiles do. Search pages still use the older `videoRenderer`,
 * `channelRenderer` and `playlistRenderer` tiles, and newer pages show playlists as
 * `lockupViewModel` tiles; all are read. Shorts shelves are skipped entirely, and live,
 * upcoming, members-only and very short videos are dropped (see [SearchRules]).
 *
 * A page with no recognisable tiles at all raises [ContentParseException], so a change in
 * YouTube's markup shows up as "search isn't working" (and falls back to the API key, if the
 * rider set one) rather than as "no results".
 */
class YouTubeSearchParser(private val pageParser: YouTubePageParser = YouTubePageParser()) {

    fun parse(html: String): List<SearchResult> {
        val root = try {
            JSONObject(pageParser.extractInitialData(html))
        } catch (e: ContentParseException) {
            throw e
        } catch (e: Exception) {
            throw ContentParseException("search page data was not readable JSON")
        }
        val found = mutableListOf<SearchResult>()
        var tiles = 0
        walk(root, depth = 0) { key, node ->
            tiles++
            when (key) {
                VIDEO -> toVideo(node)
                CHANNEL -> toChannel(node)
                PLAYLIST -> toPlaylist(node)
                LOCKUP -> toLockupPlaylist(node)
                else -> null
            }?.let(found::add)
        }
        // The results section is present even when YouTube finds nothing, but then it says so
        // with a "no results" tile rather than none at all.
        if (tiles == 0 && !html.contains(NO_RESULTS_MARKER)) {
            throw ContentParseException("no result tiles found on search page")
        }
        return found.distinctBy { it::class to it.id }
    }

    private fun walk(node: Any?, depth: Int, visit: (String, JSONObject) -> Unit) {
        if (depth > MAX_DEPTH) return
        when (node) {
            is JSONObject -> node.keys().forEach { key ->
                if (key in SKIPPED) return@forEach
                val child = node.opt(key)
                if (key in TILES && child is JSONObject) {
                    visit(key, child)
                } else {
                    walk(child, depth + 1, visit)
                }
            }
            is JSONArray -> (0 until node.length()).forEach { walk(node.opt(it), depth + 1, visit) }
        }
    }

    private fun toVideo(tile: JSONObject): SearchResult.VideoResult? {
        val id = tile.optString("videoId").ifEmpty { return null }
        val title = text(tile.optJSONObject("title")) ?: return null
        val overlayStyles = tile.optJSONArray("thumbnailOverlays").objects()
            .mapNotNull { it.optJSONObject("thumbnailOverlayTimeStatusRenderer")?.optString("style") }
        val badgeStyles = tile.optJSONArray("badges").objects()
            .mapNotNull { it.optJSONObject("metadataBadgeRenderer")?.optString("style") }
        if (overlayStyles.any { it in UNRIDEABLE_OVERLAYS }) return null
        if (badgeStyles.any { it in UNRIDEABLE_BADGES }) return null
        // Live and upcoming videos have no length; neither can be ridden start to finish.
        val duration = text(tile.optJSONObject("lengthText"))?.let(DurationText::toSeconds) ?: return null
        if (duration < SearchRules.MIN_VIDEO_SEC) return null
        val owner = tile.optJSONObject("ownerText") ?: tile.optJSONObject("longBylineText")
        return SearchResult.VideoResult(
            id = id,
            title = title,
            thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            channelName = text(owner).orEmpty(),
            channelId = owner?.optJSONArray("runs").objects().firstNotNullOfOrNull {
                it.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                    ?.optString("browseId")?.takeIf { id -> id.startsWith("UC") }
            },
            durationSec = duration,
            publishedText = text(tile.optJSONObject("publishedTimeText")),
        )
    }

    private fun toChannel(tile: JSONObject): SearchResult.ChannelResult? {
        val id = tile.optString("channelId").ifEmpty { return null }
        val name = text(tile.optJSONObject("title")) ?: return null
        return SearchResult.ChannelResult(
            id = id,
            name = name,
            thumbnailUrl = bestThumbnail(tile.optJSONObject("thumbnail")).orEmpty(),
            // Newer pages put the handle in subscriberCountText and the count in videoCountText.
            detail = listOfNotNull(
                text(tile.optJSONObject("videoCountText")),
                text(tile.optJSONObject("subscriberCountText")),
            ).firstOrNull { it.contains("subscriber", ignoreCase = true) }
                ?: text(tile.optJSONObject("subscriberCountText")),
        )
    }

    private fun toPlaylist(tile: JSONObject): SearchResult.PlaylistResult? {
        val id = tile.optString("playlistId").ifEmpty { return null }
        val title = text(tile.optJSONObject("title")) ?: return null
        val thumbnail = tile.optJSONArray("thumbnails").objects().firstOrNull()
        return SearchResult.PlaylistResult(
            id = id,
            title = title,
            thumbnailUrl = bestThumbnail(thumbnail).orEmpty(),
            channelName = text(tile.optJSONObject("shortBylineText")) ?: text(tile.optJSONObject("longBylineText")),
            videoCount = tile.optString("videoCount").toIntOrNull(),
        )
    }

    /** Newer search pages show playlists as lockup tiles, the same shape channel pages use. */
    private fun toLockupPlaylist(lockup: JSONObject): SearchResult.PlaylistResult? {
        if (lockup.optString("contentType") != "LOCKUP_CONTENT_TYPE_PLAYLIST") return null
        val id = lockup.optString("contentId").ifEmpty { return null }
        val metadata = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = metadata?.optJSONObject("title")?.optString("content")?.ifEmpty { null } ?: return null
        val thumbnail = lockup.optJSONObject("contentImage")
            ?.optJSONObject("collectionThumbnailViewModel")
            ?.optJSONObject("primaryThumbnail")
            ?.optJSONObject("thumbnailViewModel")
        val url = thumbnail?.optJSONObject("image")?.optJSONArray("sources").objects()
            .firstNotNullOfOrNull { it.optString("url").ifEmpty { null } }
        val count = thumbnail?.optJSONArray("overlays").objects().flatMap { overlay ->
            overlay.optJSONObject("thumbnailOverlayBadgeViewModel")?.optJSONArray("thumbnailBadges").objects()
                .mapNotNull { it.optJSONObject("thumbnailBadgeViewModel")?.optString("text") }
        }.firstNotNullOfOrNull { Regex("""(\d+)\s+video""").find(it.lowercase())?.groupValues?.get(1)?.toIntOrNull() }
        val channel = metadata?.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows").objects().firstOrNull()
            ?.optJSONArray("metadataParts").objects().firstOrNull()
            ?.optJSONObject("text")?.optString("content")?.ifEmpty { null }
        return SearchResult.PlaylistResult(id, title, url.orEmpty(), channel, count)
    }

    /** YouTube text is either `{"simpleText": …}` or `{"runs": [{"text": …}, …]}`. */
    private fun text(node: JSONObject?): String? {
        node ?: return null
        node.optString("simpleText").takeIf { it.isNotEmpty() }?.let { return it.trim() }
        return node.optJSONArray("runs").objects().joinToString("") { it.optString("text") }.trim().ifEmpty { null }
    }

    /** The largest thumbnail, with protocol-relative (`//yt3…`) URLs made absolute. */
    private fun bestThumbnail(node: JSONObject?): String? =
        node?.optJSONArray("thumbnails").objects()
            .lastOrNull()?.optString("url")?.ifEmpty { null }
            ?.let { if (it.startsWith("//")) "https:$it" else it }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private companion object {
        const val MAX_DEPTH = 200
        const val VIDEO = "videoRenderer"
        const val CHANNEL = "channelRenderer"
        const val PLAYLIST = "playlistRenderer"
        const val LOCKUP = "lockupViewModel"
        val TILES = setOf(VIDEO, CHANNEL, PLAYLIST, LOCKUP)

        /** Shorts shelves and the "search instead for" box are never results. */
        val SKIPPED = setOf("reelShelfRenderer", "shortsLockupViewModel", "reelItemRenderer", "showingResultsForRenderer")
        val UNRIDEABLE_OVERLAYS = setOf("LIVE", "UPCOMING", "SHORTS")
        val UNRIDEABLE_BADGES = setOf("BADGE_STYLE_TYPE_LIVE_NOW", "BADGE_STYLE_TYPE_MEMBERS_ONLY")
        const val NO_RESULTS_MARKER = "backgroundPromoRenderer"
    }
}
