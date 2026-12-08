package dev.digitalducktape.openride.ui.ride

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.digitalducktape.openride.ui.designsystem.DarkPalette
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrIcons
import dev.digitalducktape.openride.ui.designsystem.OrSize
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType

/** Watts, cadence and resistance each keep one colour, in the panel and on the minimized strip. */
// Read straight from the dark palette: these are fixed once, and the overlay is always dark.
private val OutputColor = DarkPalette.warning
private val CadenceColor = DarkPalette.info
private val ResistanceColor = Color(0xFFB59CF5)

/** See-through black: the video shows through both the panel and the strip. */
private val PanelColor = Color(0x6B000000)
private val ZoneBoxColor = Color(0x4D000000)

private const val PanelWidthFraction = 0.69f

/**
 * The metrics over a video ride: a wide, low, see-through panel centred near the bottom, and a
 * tiny strip with just the watts to tuck it down to. Tapping the chevron (panel) or the strip
 * switches between the two.
 *
 * The panel has the output as one big number in the middle, with its running average and best to
 * either side, the power-zone bar beneath it (hidden while the rider has no FTP), and cadence and
 * resistance in their own columns, set off by thin dividers. Speed, distance and total output are
 * not on it: they are on the ride summary. A paired heart-rate strap still shows, as one small
 * line under the zone bar.
 *
 * Values follow PRD P0-9: "--" whenever the sensor feed is down, never a fake zero.
 */
@Composable
fun VideoMetricsOverlay(
    uiState: InRideUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (expanded) {
        ExpandedPanel(uiState = uiState, onMinimize = onToggle, modifier = modifier)
    } else {
        MinimizedStrip(uiState = uiState, onExpand = onToggle, modifier = modifier)
    }
}

@Composable
private fun ExpandedPanel(
    uiState: InRideUiState,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val live = uiState.sensorsAvailable
    val dash = "--"

    Box(modifier = modifier.padding(bottom = OrSpacing.lg).fillMaxWidth(PanelWidthFraction)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PanelColor)
                .padding(vertical = OrSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverlaySideMetric(
                label = "Cadence",
                unit = "rpm",
                value = if (live) "${uiState.metrics.cadenceRpm}" else dash,
                color = CadenceColor,
                icon = { CadenceIcon(CadenceColor) },
                modifier = Modifier.weight(0.23f),
            )
            OverlayDivider()
            CenterColumn(uiState = uiState, modifier = Modifier.weight(0.54f))
            OverlayDivider()
            OverlaySideMetric(
                label = "Resistance",
                unit = "%",
                value = if (live) "${uiState.metrics.resistancePercent}" else dash,
                color = ResistanceColor,
                icon = { ResistanceIcon(ResistanceColor) },
                modifier = Modifier.weight(0.23f),
            )
        }
        Icon(
            imageVector = OrIcons.Expand,
            contentDescription = "Minimize metrics",
            tint = OrColors.OnSurfaceMuted,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(OrSize.TouchMin)
                .clickable(onClick = onMinimize)
                .padding(10.dp),
        )
    }
}

@Composable
private fun CenterColumn(uiState: InRideUiState, modifier: Modifier = Modifier) {
    val live = uiState.sensorsAvailable
    val dash = "--"
    val ftp = uiState.ftp?.takeIf { it > 0 }
    val watts = uiState.metrics.powerWatts

    Column(
        modifier = modifier.padding(horizontal = OrSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.xl, Alignment.CenterHorizontally),
        ) {
            OverlayFlank(label = "Avg", value = "${uiState.aggregates.avgPower}")
            Text(
                text = if (live) "$watts" else dash,
                style = OrType.MetricHero.copy(fontSize = 88.sp, lineHeight = 92.sp),
                color = OrColors.OnBackground,
                maxLines = 1,
            )
            OverlayFlank(label = "Best", value = "${uiState.aggregates.maxPower}")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoltIcon(OutputColor, Modifier.size(22.dp))
            Spacer(Modifier.width(OrSpacing.sm))
            Text(text = "watts", style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
        }
        if (ftp != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = OrSpacing.sm + OrSpacing.xs)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZoneBoxColor)
                    .padding(horizontal = OrSpacing.md, vertical = OrSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Zone", style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
                    Text(
                        text = uiState.currentZone?.number?.toString() ?: dash,
                        style = OrType.MetricFlank,
                        color = OrColors.OnBackground,
                        maxLines = 1,
                    )
                }
                ZoneBar(
                    watts = if (live) watts else 0,
                    ftp = ftp,
                    modifier = Modifier.weight(1f).padding(top = OrSpacing.sm),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "FTP", style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
                    Text(
                        text = if (live) "${Math.round(watts * 100.0 / ftp)}%" else dash,
                        style = OrType.MetricFlank,
                        color = OrColors.OnBackground,
                        maxLines = 1,
                    )
                }
            }
        }
        if (uiState.heartRateTileVisible) {
            Text(
                text = "Heart rate " + (
                    uiState.heartRateBpm?.takeIf { uiState.heartRateConnected }?.let { "$it bpm" } ?: dash
                    ),
                style = OrType.Caption,
                color = OrColors.OnSurfaceMuted,
                maxLines = 1,
                modifier = Modifier.padding(top = OrSpacing.xs),
            )
        }
    }
}

@Composable
private fun OverlayFlank(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(bottom = OrSpacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
        Text(text = value, style = OrType.MetricFlank, color = OrColors.OnBackground, maxLines = 1)
    }
}

@Composable
private fun OverlaySideMetric(
    label: String,
    unit: String,
    value: String,
    color: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(OrSpacing.sm))
            Text(text = label, style = OrType.Caption, color = color, maxLines = 1)
        }
        Text(text = value, style = OrType.MetricPrimary, color = OrColors.OnBackground, maxLines = 1)
        Text(text = unit, style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
    }
}

@Composable
private fun OverlayDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(120.dp)
            .background(OrColors.Divider),
    )
}

@Composable
private fun MinimizedStrip(
    uiState: InRideUiState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(bottom = OrSpacing.lg)
            .clip(RoundedCornerShape(50))
            .background(PanelColor)
            .clickable(onClick = onExpand)
            .padding(horizontal = OrSpacing.lg, vertical = OrSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm),
    ) {
        BoltIcon(OutputColor, Modifier.size(24.dp))
        Text(
            text = if (uiState.sensorsAvailable) "${uiState.metrics.powerWatts}" else "--",
            style = OrType.Title,
            color = OrColors.OnBackground,
            maxLines = 1,
        )
        Text(text = "W", style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1)
        Icon(
            imageVector = OrIcons.Collapse,
            contentDescription = "Show metrics",
            tint = OrColors.OnSurfaceMuted,
            modifier = Modifier.size(OrSize.IconInline),
        )
    }
}

@Composable
private fun BoltIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, 0f)
            lineTo(w * 0.18f, h * 0.56f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.40f, h)
            lineTo(w * 0.82f, h * 0.38f)
            lineTo(w * 0.54f, h * 0.38f)
            close()
        }
        drawPath(bolt, color)
    }
}

@Composable
private fun CadenceIcon(color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val stroke = size.width * 0.14f
        drawArc(
            color = color,
            startAngle = -50f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun ResistanceIcon(color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.1f
        drawLine(color, Offset(0f, h * 0.3f), Offset(w, h * 0.3f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(0f, h * 0.7f), Offset(w, h * 0.7f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color, radius = w * 0.17f, center = Offset(w * 0.34f, h * 0.3f))
        drawCircle(color, radius = w * 0.17f, center = Offset(w * 0.68f, h * 0.7f))
    }
}
