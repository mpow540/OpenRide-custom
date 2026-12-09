package dev.digitalducktape.openride.ui.home

import android.content.Context
import android.content.Intent

/** A streaming app installed on the bike, for the Streaming tile's picker. */
data class StreamingApp(val packageName: String, val label: String)

/**
 * The Streaming tile on Home opens a picker of the streaming apps installed on the bike. Ride
 * recording continues while one is in front, through the floating-metrics service (#100).
 */
object StreamingLauncher {
    /** Known streaming apps, in the order the picker lists them. */
    val known: List<StreamingApp> = listOf(
        StreamingApp("com.netflix.mediaclient", "Netflix"),
        StreamingApp("com.amazon.avod.thirdpartyclient", "Prime Video"),
        StreamingApp("com.disney.disneyplus", "Disney+"),
        StreamingApp("com.hulu.plus", "Hulu"),
        StreamingApp("com.google.android.youtube.tv", "YouTube TV"),
        StreamingApp("com.wbd.stream", "Max"),
        StreamingApp("com.apple.atve.androidtv.appletv", "Apple TV"),
        StreamingApp("com.peacocktv.peacockandroid", "Peacock"),
        StreamingApp("com.plexapp.android", "Plex"),
    )

    fun installed(context: Context): List<StreamingApp> =
        known.filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }

    /** Opens [app]; `false` when it can't be opened. */
    fun launch(context: Context, app: StreamingApp): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        context.startActivity(intent)
        return true
    }
}
