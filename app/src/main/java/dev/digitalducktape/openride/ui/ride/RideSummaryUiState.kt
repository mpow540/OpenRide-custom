package dev.digitalducktape.openride.ui.ride

import dev.digitalducktape.openride.core.data.Ride
import dev.digitalducktape.openride.core.data.RideSample
import dev.digitalducktape.openride.games.session.GameLabels
import dev.digitalducktape.openride.ui.common.TimeFormat
import dev.digitalducktape.openride.ui.designsystem.component.OrStatValue

/**
 * Everything the Ride summary draws, in one value, gathered from [RideSummaryViewModel]'s flows
 * by `RideSummaryRoute`. [ride] is `null` until it has loaded from Room.
 */
data class RideSummaryUiState(
    val ride: Ride? = null,
    val samples: List<RideSample> = emptyList(),
    /** "Demo · 20 min" for a game ride (#35), else null. */
    val gameBadge: String? = null,
    val gameResults: List<GameLabels.ResultRow> = emptyList(),
    /** Suggested FTP in watts, or `null` for a ride under 20 minutes. */
    val suggestedFtp: Int? = null,
    val ftpApplied: Boolean = false,
    /** "Send to dashboard" is waiting on the dashboard (Sending) or has gone through (Sent). */
    val dashboard: DashboardSend = DashboardSend.Idle,
    /** Why the last send failed, or an "Uploaded to dashboard" note after an automatic one. */
    val dashboardNote: String? = null,
    /** Auto-upload sends this ride, so the button reads "Backed up" rather than offering to send. */
    val dashboardAuto: Boolean = false,
    /** The guided FTP test's result, when this ride was the test just finished. */
    val ftpTest: FtpTestSummary? = null,
) {
    /** The dashboard button's words for where the send stands. */
    val dashboardButtonText: String get() = when (dashboard) {
        DashboardSend.Sent -> if (dashboardAuto) "Backed up ✓" else "Sent ✓"
        DashboardSend.Sending -> if (dashboardAuto) "Backing up…" else "Sending…"
        DashboardSend.Idle -> "Send to dashboard"
    }

    /** The tabs to offer: heart rate only when the ride recorded any. */
    val metrics: List<RideMetric> get() = RideMetric.available(samples)

    /** The right-hand column (games, FTP suggestion) only shows when it has something. */
    val hasSideColumn: Boolean get() = gameResults.isNotEmpty() || suggestedFtp != null || ftpTest != null

    companion object {
        /** The delete confirmation's body (#84): what goes, and that it can't come back. */
        const val DELETE_WARNING =
            "It leaves your history, totals and personal records, along with its graph and any game results. This can't be undone."

        /** "45:12 · 380 kcal", or the output in kJ when the bike gave no calories. */
        fun subtitle(ride: Ride): String =
            "${TimeFormat.elapsed(ride.durationSec)} · " + (ride.calories?.let { "$it kcal" } ?: "%.0f kJ".format(ride.outputKj))

        /** The headline stats for [metric] as the design system's stat values. */
        fun stats(metric: RideMetric, ride: Ride, samples: List<RideSample>): List<OrStatValue> =
            RideMetricStats.stats(metric, ride, samples).map { OrStatValue(it.label, it.value, it.unit) }
    }
}

/**
 * A finished FTP test: the 20-minute effort's average power and the FTP it gives (95% of it),
 * both `null` when the ride ended before the effort was over.
 */
data class FtpTestSummary(val effortAvgWatts: Int?, val ftp: Int?)

/** Where a ride's trip to the rider's dashboard stands. */
enum class DashboardSend { Idle, Sending, Sent }
