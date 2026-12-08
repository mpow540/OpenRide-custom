package dev.digitalducktape.openride.ui.designsystem

import dev.digitalducktape.openride.ui.profile.AvatarOptions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The light palette a rider can pick meets the same readability rules as the dark one. */
class LightPaletteTest {

    @After
    fun resetTheme() {
        OrTheme.setRiderPalette(DarkPalette)
    }

    @Test
    fun `every colour pair on the light palette meets its contrast floor`() {
        val failures = colorPairs(LightPalette).mapNotNull { pair ->
            val ratio = contrastRatio(pair.foreground, pair.background)
            if (ratio < pair.minContrast) "${pair.name}: %.2f < %.1f".format(ratio, pair.minContrast) else null
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `every avatar colour gives an accent readable on the light palette`() {
        AvatarOptions.colors.forEach { avatar ->
            val accent = riderAccent(avatar, light = true)
            assertTrue("avatar ${Integer.toHexString(avatar)} -> $accent", accentReadable(accent, LightPalette))
        }
    }

    @Test
    fun `a light-palette accent keeps clear of the status hues`() {
        AvatarOptions.colors.forEach { avatar ->
            val (h, s, _) = hsv(riderAccent(avatar, light = true))
            if (s < 0.2f) return@forEach
            StatusHues.forEach { status ->
                assertTrue("avatar ${Integer.toHexString(avatar)}", hueDistance(h, status) >= ACCENT_HUE_CLEARANCE - 0.5f)
            }
        }
    }

    @Test
    fun `no rider on the light palette gives the light default accent`() {
        assertEquals(LightPalette.defaultAccent, riderAccent(null, light = true))
    }

    @Test
    fun `the tokens follow the rider's palette`() {
        OrTheme.setRiderPalette(LightPalette)
        assertEquals(LightPalette.background, OrColors.Background)
        assertNotEquals(DarkPalette.background, OrColors.Background)
    }

    @Test
    fun `a screen that holds the dark palette overrides a light rider until it lets go`() {
        OrTheme.setRiderPalette(LightPalette)
        OrTheme.holdDark()
        assertSame(DarkPalette, OrTheme.palette)
        OrTheme.releaseDark()
        assertSame(LightPalette, OrTheme.palette)
    }
}
