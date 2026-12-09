package dev.digitalducktape.openride.core.search

/** What kind of ride a saved video is, for filtering the rider's saved list. */
enum class VideoType(val stored: String, val label: String) {
    Scenic("SCENIC", "Scenic"),
    MountainBike("MOUNTAIN", "Mountain bike"),
    Spin("SPIN", "Spin class"),
    Music("MUSIC", "Music"),
    Other("OTHER", "Other"),
    ;

    companion object {
        fun fromStored(value: String?): VideoType = entries.firstOrNull { it.stored == value } ?: Spin
    }
}

/** What a search looks for; [Saved] is the rider's own list, not a YouTube search. */
enum class SearchKind(val label: String) {
    Videos("Videos"),
    Channels("Channels"),
    Playlists("Playlists"),
    Saved("Saved"),
}

/**
 * The rider's length filter for video results. YouTube's own filter only splits at 4 and 20
 * minutes, so [youTubeDuration] asks it for the nearest bucket and [matches] trims to the
 * rider's range locally.
 */
enum class LengthFilter(val label: String, private val minSec: Int, private val maxSec: Int?) {
    Any("Any", SearchRules.MIN_VIDEO_SEC, null),
    Under20("Under 20", SearchRules.MIN_VIDEO_SEC, 20 * 60),
    From20To45("20–45 min", 20 * 60, 45 * 60),
    Over45("45+ min", 45 * 60, null),
    ;

    fun matches(durationSec: Int): Boolean = durationSec >= minSec && (maxSec == null || durationSec < maxSec)

    /** YouTube's duration bucket: null for any, `"medium"` (4–20 min) or `"long"` (over 20 min). */
    val youTubeDuration: String?
        get() = when (this) {
            Any -> null
            Under20 -> "medium"
            From20To45, Over45 -> "long"
        }
}

object SearchRules {
    /**
     * Shortest video search shows. Shorts and clips are useless for a ride, and Shorts can now
     * run up to three minutes, so the floor sits clear of them.
     */
    const val MIN_VIDEO_SEC = 5 * 60

    /** How many recent searches each rider keeps. */
    const val RECENT_LIMIT = 8
}

/** One row of search results. */
sealed interface SearchResult {
    val id: String

    data class VideoResult(
        override val id: String,
        val title: String,
        val thumbnailUrl: String,
        val channelName: String,
        /** The video's channel (`UC…`), when the result carried it; needed for "Add channel". */
        val channelId: String?,
        val durationSec: Int,
        val publishedText: String?,
    ) : SearchResult

    data class ChannelResult(
        override val id: String,
        val name: String,
        val thumbnailUrl: String,
        /** A short line such as "1.2M subscribers", when the result carried one. */
        val detail: String?,
    ) : SearchResult

    data class PlaylistResult(
        override val id: String,
        val title: String,
        val thumbnailUrl: String,
        val channelName: String?,
        val videoCount: Int?,
    ) : SearchResult
}

/** Search couldn't be done. [message] is ready to show the rider. */
class SearchException(message: String, cause: Throwable? = null) : Exception(message, cause)
