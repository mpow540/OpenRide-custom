package dev.digitalducktape.openride.ui.ride

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.digitalducktape.openride.core.ride.PowerZone
import dev.digitalducktape.openride.ui.designsystem.DarkPalette
import dev.digitalducktape.openride.ui.designsystem.OrZoneColors
import kotlin.math.roundToInt

/**
 * The arithmetic behind [ZoneBar]: which watt value starts each of the seven zones for a rider's
 * FTP, and how far along the bar a reading is. The seven zones take equal widths on the bar, as
 * on the stock bike software, so the position is the zone's index plus how far through that
 * zone's watt range the reading is. Zone 7 has no upper bound, so the bar treats it as ending at
 * [TOP_ZONE_CEILING] times FTP; anything above that fills the bar.
 */
internal object ZoneBarMath {
    const val ZONES = 7

    /** Where zone 7 ends on the bar, as a fraction of FTP. */
    const val TOP_ZONE_CEILING = 1.8

    /** The watts at which zone [zoneIndex] (0 to 6) starts for an FTP of [ftp]. */
    fun zoneStartWatts(zoneIndex: Int, ftp: Int): Int =
        if (zoneIndex == 0) 0 else ((PowerZone.entries[zoneIndex - 1].maxFraction ?: 0.0) * ftp).roundToInt()

    /** The seven zone start values, lowest first: the numbers printed under the bar. */
    fun thresholds(ftp: Int): List<Int> = (0 until ZONES).map { zoneStartWatts(it, ftp) }

    /** How far along the bar [watts] is, from 0 (empty) to 1 (full). 0 when FTP isn't usable. */
    fun progress(watts: Int, ftp: Int): Float {
        if (ftp <= 0 || watts <= 0) return 0f
        val zone = PowerZone.forPower(watts, ftp) ?: return 0f
        val index = zone.number - 1
        val lower = zoneStartWatts(index, ftp).toDouble()
        val upper = (zone.maxFraction ?: TOP_ZONE_CEILING) * ftp
        val through = ((watts - lower) / (upper - lower)).coerceIn(0.0, 1.0)
        return ((index + through) / ZONES).toFloat()
    }
}

private val TickStyle = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)

/**
 * The power-zone bar: seven zone colours with black dividers between them, filling from left to
 * right as [watts] climbs through the zones and draining back as it drops, with the watt value
 * each zone starts at printed under it. The part not yet reached stays dim, so the whole range
 * is always visible. [ftp] must be positive; the caller hides the bar when the rider has none.
 */
@Composable
fun ZoneBar(watts: Int, ftp: Int, modifier: Modifier = Modifier, showThresholds: Boolean = true) {
    val progress by animateFloatAsState(
        targetValue = ZoneBarMath.progress(watts, ftp),
        // Power arrives about once a second and swings a lot pedal stroke to pedal stroke. A slow,
        // critically damped spring glides toward each new reading and changes course mid-glide
        // when the next arrives, so the fill moves continuously instead of in jumps (rider,
        // 2026-12-08: the 350 ms tween looked jumpy).
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "zoneBarProgress",
    )
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(50)),
        ) {
            val segment = size.width / ZoneBarMath.ZONES
            for (i in 0 until ZoneBarMath.ZONES) {
                drawRect(
                    color = OrZoneColors[i].copy(alpha = 0.3f),
                    topLeft = Offset(i * segment, 0f),
                    size = Size(segment, size.height),
                )
            }
            clipRect(left = 0f, top = 0f, right = size.width * progress, bottom = size.height) {
                for (i in 0 until ZoneBarMath.ZONES) {
                    drawRect(
                        // The lit part glows brighter the further along the bar it reaches.
                        color = androidx.compose.ui.graphics.lerp(OrZoneColors[i], Color.White, 0.12f + 0.28f * progress),
                        topLeft = Offset(i * segment, 0f),
                        size = Size(segment, size.height),
                    )
                }
            }
            val gap = 1.5.dp.toPx() // thin black dividers (rider, 2026-12-08)
            for (i in 1 until ZoneBarMath.ZONES) {
                drawRect(
                    color = Color.Black,
                    topLeft = Offset(i * segment - gap / 2f, 0f),
                    size = Size(gap, size.height),
                )
            }
        }
        if (showThresholds) BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(22.dp)) {
            val barWidth = maxWidth
            ZoneBarMath.thresholds(ftp).forEachIndexed { index, start ->
                Text(
                    text = start.toString(),
                    style = TickStyle,
                    color = DarkPalette.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .offset(x = barWidth * (index.toFloat() / ZoneBarMath.ZONES) - 18.dp, y = 4.dp)
                        .width(36.dp),
                )
            }
        }
    }
}
