package dev.digitalducktape.openride.core.ride

import dev.digitalducktape.openride.core.data.RideSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtpTestTest {

    private fun sample(t: Int, power: Int) = RideSample(rideId = 1L, tSec = t, cadence = 90, resistance = 50, power = power)

    @Test
    fun `phases run warm-up, effort, cool-down, then done`() {
        assertEquals(FtpTest.Phase.WarmUp, FtpTest.status(0).phase)
        assertEquals(600, FtpTest.status(0).secondsLeft)
        assertEquals(FtpTest.Phase.Effort, FtpTest.status(600).phase)
        assertEquals(1200, FtpTest.status(600).secondsLeft)
        assertEquals(FtpTest.Phase.CoolDown, FtpTest.status(1800).phase)
        assertEquals(FtpTest.Phase.Done, FtpTest.status(2100).phase)
    }

    @Test
    fun `FTP is 95pct of the effort's average, ignoring warm-up and cool-down`() {
        val warmUp = (0 until 600).map { sample(it, power = 400) }
        val effort = (600 until 1800).map { sample(it, power = if (it % 2 == 0) 240 else 260) }
        val coolDown = (1800 until 2100).map { sample(it, power = 50) }

        val average = FtpTest.effortAveragePower(warmUp + effort + coolDown)

        assertEquals(250, average)
        assertEquals(238, FtpTest.ftpFromAverage(250)) // 237.5 rounds up
    }

    @Test
    fun `a test ended during the effort gives no FTP`() {
        val samples = (0 until 1500).map { sample(it, power = 250) }

        assertNull(FtpTest.effortAveragePower(samples))
    }
}
