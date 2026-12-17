package dev.digitalducktape.openride.core.ride

import dev.digitalducktape.openride.core.data.RideSample
import kotlin.math.roundToInt

/**
 * The guided 20-minute FTP test, started from the rider's profile: a [WARM_UP_SEC] warm-up, a
 * [EFFORT_SEC] all-out steady effort, then a [COOL_DOWN_SEC] cool-down. FTP is 95% of the
 * average power over the effort, the same rule [FtpEstimator] applies to any long ride, but
 * measured over the fixed effort window rather than the ride's best 20 minutes.
 *
 * Times are active ride seconds (the ride clock), so a pause or auto-pause stops the test clock
 * too. A ride runs the test when its goal is [RideGoal.FtpTest].
 */
object FtpTest {
    const val WARM_UP_SEC = 10 * 60
    const val EFFORT_SEC = 20 * 60
    const val COOL_DOWN_SEC = 5 * 60
    const val TOTAL_SEC = WARM_UP_SEC + EFFORT_SEC + COOL_DOWN_SEC

    /** The effort is the ride seconds `[EFFORT_START_SEC, EFFORT_END_SEC)`. */
    const val EFFORT_START_SEC = WARM_UP_SEC
    const val EFFORT_END_SEC = WARM_UP_SEC + EFFORT_SEC

    /** The last stretch of warm-up that counts the rider in to the effort. */
    const val GET_READY_SEC = 60

    private const val FTP_FRACTION = 0.95

    enum class Phase(val label: String) {
        WarmUp("Warm-up"),
        Effort("20-minute test"),
        CoolDown("Cool-down"),
        Done("Test done"),
    }

    /** Where the test stands at a ride second: the phase, the time left in it, and what to do. */
    data class Status(val phase: Phase, val secondsLeft: Int, val cue: String)

    fun status(elapsedSec: Int): Status = when {
        elapsedSec < WARM_UP_SEC - GET_READY_SEC -> Status(
            Phase.WarmUp,
            WARM_UP_SEC - elapsedSec,
            "Spin easy and build gradually. Save your legs for the test.",
        )
        elapsedSec < WARM_UP_SEC -> Status(
            Phase.WarmUp,
            WARM_UP_SEC - elapsedSec,
            "Get ready: the 20-minute test starts soon. Pick a steady pace you can hold.",
        )
        elapsedSec < EFFORT_END_SEC -> Status(
            Phase.Effort,
            EFFORT_END_SEC - elapsedSec,
            if (elapsedSec < EFFORT_START_SEC + 5 * 60) {
                "Go hard but steady. Don't sprint the start."
            } else if (EFFORT_END_SEC - elapsedSec <= 3 * 60) {
                "Last minutes: empty the tank."
            } else {
                "Hold the hardest pace you can keep to the end."
            },
        )
        elapsedSec < TOTAL_SEC -> Status(
            Phase.CoolDown,
            TOTAL_SEC - elapsedSec,
            "Test done. Spin easy to cool down.",
        )
        else -> Status(Phase.Done, 0, "All done. End the ride to see your FTP.")
    }

    /** Whether ride second [tSec] falls inside the 20-minute effort. */
    fun inEffort(tSec: Int): Boolean = tSec in EFFORT_START_SEC until EFFORT_END_SEC

    /**
     * The average power over the effort in watts, or `null` if the ride didn't cover the whole
     * 20 minutes (ended early). Samples are one per active second, keyed by [RideSample.tSec].
     */
    fun effortAveragePower(samples: List<RideSample>): Int? {
        val effort = samples.filter { inEffort(it.tSec) }.distinctBy { it.tSec }
        if (effort.size < EFFORT_SEC) return null
        return (effort.sumOf { it.power.toLong() }.toDouble() / effort.size).roundToInt()
    }

    /** FTP in watts from a 20-minute average power: 95% of it. */
    fun ftpFromAverage(averageWatts: Int): Int = (averageWatts * FTP_FRACTION).roundToInt()
}
