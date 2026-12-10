package dev.digitalducktape.openride.overlay

import dev.digitalducktape.openride.core.ride.RideSessionState

/** What the overlay service draws right now. */
enum class OverlayContent {
    /** Nothing on screen; the service keeps the ride recording. */
    None,

    /** The live metrics card. */
    Metrics,

    /** "Ride saved", after the rider ended the ride from the card. */
    Saved,

    /**
     * A streaming app was opened from the Streaming tile with no ride yet: a small Start ride
     * button, and a way back to RogueRide (rider's bike test, 2026-12-09).
     */
    Standby,
}

/** The overlay service's next step. */
sealed interface OverlayDecision {
    data class Show(val content: OverlayContent) : OverlayDecision
    data object StopService : OverlayDecision
}

/**
 * The floating overlay's rules (#100), pure so they are plain-JUnit testable. The service
 * itself runs for the whole of an app ride (Just Ride or class, never a Games hub visit, which
 * owns its own ride and controls), so the ride keeps recording whichever app is in front.
 */
object RideOverlayPolicy {

    /** Whether a ride in [state] wants the service: one that is recording, outside games. */
    fun serviceWanted(state: RideSessionState, isGameRide: Boolean): Boolean =
        (state == RideSessionState.Active || state == RideSessionState.Paused) && !isGameRide

    /**
     * @param appInFront OpenRide has a started activity: its own screens show the ride, so the card hides.
     * @param permitted Android's "display over other apps" permission is granted.
     * @param hidden the rider closed the card; it comes back the next time they leave OpenRide.
     * @param endedHere the rider ended the ride from the card, so it says the ride was saved.
     * @param standby a streaming app was opened from the Streaming tile and the rider hasn't come
     *   back to RogueRide since: with no ride recording, the card offers Start ride.
     */
    fun decide(
        state: RideSessionState,
        isGameRide: Boolean,
        appInFront: Boolean,
        enabled: Boolean,
        permitted: Boolean,
        hidden: Boolean,
        endedHere: Boolean,
        standby: Boolean = false,
    ): OverlayDecision {
        val canShow = !appInFront && enabled && permitted
        return when {
            serviceWanted(state, isGameRide) ->
                OverlayDecision.Show(if (canShow && !hidden) OverlayContent.Metrics else OverlayContent.None)
            // Ending from the card: say so until the rider opens OpenRide (which shows the summary).
            state is RideSessionState.Finished && endedHere && canShow -> OverlayDecision.Show(OverlayContent.Saved)
            // Nothing recording yet (or the last ride is saved): Start ride, and back to the app.
            standby && !isGameRide -> OverlayDecision.Show(if (canShow && !hidden) OverlayContent.Standby else OverlayContent.None)
            else -> OverlayDecision.StopService
        }
    }
}
