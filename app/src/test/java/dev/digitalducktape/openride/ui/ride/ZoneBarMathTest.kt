package dev.digitalducktape.openride.ui.ride

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoneBarMathTest {

    @Test
    fun `zone start watts follow the FTP boundaries`() {
        assertEquals(listOf(0, 110, 150, 180, 210, 240, 300), ZoneBarMath.thresholds(200))
    }

    @Test
    fun `the bar is empty at zero watts and without a usable FTP`() {
        assertEquals(0f, ZoneBarMath.progress(0, 200), 0f)
        assertEquals(0f, ZoneBarMath.progress(150, 0), 0f)
        assertEquals(0f, ZoneBarMath.progress(150, -5), 0f)
    }

    @Test
    fun `a zone's first watt value sits exactly on the bar's zone boundary`() {
        assertEquals(1f / 7f, ZoneBarMath.progress(110, 200), 1e-4f)
        assertEquals(2f / 7f, ZoneBarMath.progress(150, 200), 1e-4f)
    }

    @Test
    fun `halfway through a zone is halfway through its segment`() {
        // Zone 3 runs 150 to 180 watts at an FTP of 200.
        assertEquals(2.5f / 7f, ZoneBarMath.progress(165, 200), 1e-4f)
    }

    @Test
    fun `the bar fills completely well above the top zone`() {
        assertEquals(1f, ZoneBarMath.progress(1000, 200), 0f)
    }

    @Test
    fun `progress never falls as watts climb`() {
        var previous = 0f
        for (watts in 0..500 step 5) {
            val now = ZoneBarMath.progress(watts, 200)
            assert(now >= previous) { "progress fell at $watts W: $previous to $now" }
            previous = now
        }
    }
}
