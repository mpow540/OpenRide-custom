package dev.digitalducktape.openride.ui.designsystem

import androidx.compose.ui.graphics.Color
import dev.digitalducktape.openride.ui.profile.AvatarOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A rider picks teal, gold or pink; that colour is their accent and is readable on the dark app. */
class RiderAccentTest {

    @Test
    fun `riders choose from exactly teal, gold and pink`() {
        assertEquals(listOf(RiderColors.Teal, RiderColors.Gold, RiderColors.Pink), AvatarOptions.colors)
    }

    @Test
    fun `every rider colour is used as it is and is readable`() {
        AvatarOptions.colors.forEach { avatar ->
            val accent = riderAccent(avatar)
            assertEquals(Color(avatar), accent)
            assertTrue("avatar ${Integer.toHexString(avatar)} -> $accent", accentReadable(accent))
        }
    }

    @Test
    fun `a rider saved with an older colour reads as teal`() {
        assertEquals(Color(RiderColors.Teal), riderAccent(0xFFE8442D.toInt()))
        assertEquals(RiderColors.Teal, RiderColors.normalize(0xFF9B59E8.toInt()))
    }

    @Test
    fun `no rider gives the default accent`() {
        assertEquals(OrColors.DefaultAccent, riderAccent(null))
    }
}
