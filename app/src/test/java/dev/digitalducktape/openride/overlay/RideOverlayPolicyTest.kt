package dev.digitalducktape.openride.overlay

import dev.digitalducktape.openride.core.data.Ride
import dev.digitalducktape.openride.core.ride.RideSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideOverlayPolicyTest {

    private val finished = RideSessionState.Finished(
        Ride(id = 7, profileId = 1, startEpochMs = 0, durationSec = 60, avgCadence = 80, maxCadence = 90, avgPower = 150,
            maxPower = 200, avgResistance = 40, outputKj = 9.0, calories = 9),
    )

    private fun decide(
        state: RideSessionState = RideSessionState.Active,
        isGameRide: Boolean = false,
        appInFront: Boolean = false,
        enabled: Boolean = true,
        permitted: Boolean = true,
        hidden: Boolean = false,
        endedHere: Boolean = false,
        standby: Boolean = false,
    ) = RideOverlayPolicy.decide(state, isGameRide, appInFront, enabled, permitted, hidden, endedHere, standby)

    @Test
    fun `a streaming app opened with no ride offers Start ride instead of starting one`() {
        assertEquals(OverlayDecision.Show(OverlayContent.Standby), decide(state = RideSessionState.Idle, standby = true))
        // Once a ride starts from it, the metrics take over.
        assertEquals(OverlayDecision.Show(OverlayContent.Metrics), decide(state = RideSessionState.Active, standby = true))
        // A ride ended from the card says it was saved, then Start ride comes back.
        assertEquals(OverlayDecision.Show(OverlayContent.Saved), decide(state = finished, endedHere = true, standby = true))
        assertEquals(OverlayDecision.Show(OverlayContent.Standby), decide(state = finished, standby = true))
        // RogueRide in front: nothing floats, but the service stays for the next time it's left.
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(state = RideSessionState.Idle, standby = true, appInFront = true))
        assertEquals(OverlayDecision.StopService, decide(state = RideSessionState.Idle))
    }

    @Test
    fun `the service runs for a recording app ride, paused or not, but never a games visit`() {
        assertTrue(RideOverlayPolicy.serviceWanted(RideSessionState.Active, isGameRide = false))
        assertTrue(RideOverlayPolicy.serviceWanted(RideSessionState.Paused, isGameRide = false))
        assertFalse(RideOverlayPolicy.serviceWanted(RideSessionState.Active, isGameRide = true))
        assertFalse(RideOverlayPolicy.serviceWanted(RideSessionState.Idle, isGameRide = false))
        assertFalse(RideOverlayPolicy.serviceWanted(finished, isGameRide = false))
    }

    @Test
    fun `the card floats only behind OpenRide, switched on and permitted`() {
        assertEquals(OverlayDecision.Show(OverlayContent.Metrics), decide())
        assertEquals(OverlayDecision.Show(OverlayContent.Metrics), decide(state = RideSessionState.Paused))
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(appInFront = true))
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(enabled = false))
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(permitted = false))
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(hidden = true))
    }

    @Test
    fun `without the card the ride still keeps the service, so it records in the background`() {
        // Show(None) keeps the service (and the ride) running; only StopService ends it.
        assertEquals(OverlayDecision.Show(OverlayContent.None), decide(permitted = false, enabled = false))
    }

    @Test
    fun `a ride ended from the card says so until the rider opens OpenRide or dismisses it`() {
        assertEquals(OverlayDecision.Show(OverlayContent.Saved), decide(state = finished, endedHere = true))
        assertEquals(OverlayDecision.StopService, decide(state = finished, endedHere = true, appInFront = true))
        assertEquals(OverlayDecision.StopService, decide(state = finished, endedHere = false))
    }

    @Test
    fun `the service stops when the ride ends in the app, is discarded, or belongs to games`() {
        assertEquals(OverlayDecision.StopService, decide(state = finished))
        assertEquals(OverlayDecision.StopService, decide(state = RideSessionState.Idle))
        assertEquals(OverlayDecision.StopService, decide(isGameRide = true))
    }
}
