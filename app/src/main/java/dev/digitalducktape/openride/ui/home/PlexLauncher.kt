package dev.digitalducktape.openride.ui.home

import android.content.Context
import android.content.Intent

/**
 * Opens the Plex app from Home's Plex tile. Plex is installed on the bike separately (with
 * OpenPelo, like any other app); OpenRide only launches it. The ride that Home starts first keeps
 * recording while Plex is in front, through the floating-metrics service (#100).
 */
object PlexLauncher {
    const val PACKAGE_NAME = "com.plexapp.android"

    /** The intent that opens Plex, or `null` when it isn't installed. */
    fun launchIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(PACKAGE_NAME)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun isInstalled(context: Context): Boolean = launchIntent(context) != null

    /** Opens Plex; `false` when it isn't installed. */
    fun launch(context: Context): Boolean {
        val intent = launchIntent(context) ?: return false
        context.startActivity(intent)
        return true
    }
}
