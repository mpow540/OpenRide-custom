package dev.digitalducktape.openride.ui.ride

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.digitalducktape.openride.core.data.VideoOverlaySettings
import dev.digitalducktape.openride.ui.designsystem.DarkPalette
import dev.digitalducktape.openride.ui.designsystem.OrIcons
import dev.digitalducktape.openride.ui.designsystem.OrSize
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType

/** Watts, cadence and resistance each keep one colour, in the panel and on the minimized strip. */
// Read straight from the dark palette: these are fixed once, and the overlay is always dark.
private val OutputColor = DarkPalette.warning
private val CadenceColor = DarkPalette.info
private val ResistanceColor = Color(0xFFB59CF5)
private val DistanceColor = Color(0xFF7BD8A8)

/** See-through black: the video shows through both the panel and the strip. */
private val ZoneBoxColor = Color(0x4D000000)

private const val PanelWidthFraction = 0.69f
private const val QuickWidthFraction = 0.36f

/** No panel grows wider than this share of the screen, whatever the rider's size. */
private const val MaxWidthFraction = 0.98f

/** A width fraction grown or shrunk with the rider's overlay size. */
private fun scaledWidth(fraction: Float, scale: Float) = (fraction * scale).coerceAtMost(MaxWidthFraction)

/** The slim bar: wider and much lower than the panel (about 11% of the screen against 20%). */
private const val SlimWidthFraction = 0.78f
private val SlimHeight = 104.dp
private val SlimIcon = 16.dp
private val SlimItemHeight = 70.dp

/**
 * The metrics over a video ride: a wide, see-through panel centred near the bottom, and a
 * [SlimBar] with the same numbers in one low row to tuck it down to. Every ride starts on the
 * slim bar; tapping the chevron (panel) or the bar switches between the two.
 *
 * The panel has the output as one big number in the middle, with its running average and best to
 * either side, the power-zone bar beneath it (hidden while the rider has no FTP), and cadence and
 * resistance in their own columns, set off by thin dividers. Distance and the zone bar can each
 * be switched off, and the backing's transparency and the overlay's size set, per rider
 * ([VideoOverlaySettings]). Size scales the density the overlay is drawn at, so every dp and sp
 * in it (text, icons, gaps, the bar's height) grows or shrinks together, and each panel's share of
 * the screen's width with it. On a ride, pinching the overlay with two fingers sets the same size.
 * Speed and total output are not on it: they are on the ride summary. A paired heart-rate strap
 * still shows, as one small line under the zone bar. Colours come straight from [DarkPalette]:
 * the overlay is always dark, including in the settings preview of a light-theme rider.
 *
 * Values follow PRD P0-9: "--" whenever the sensor feed is down, never a fake zero.
 */
@Composable
fun VideoMetricsOverlay(
    uiState: InRideUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    settings: VideoOverlaySettings = VideoOverlaySettings(),
    /** With this, the slim bar gets a small gear that opens Distance, Zone bar, Transparency and Size. */
    onSettingsChange: ((VideoOverlaySettings) -> Unit)? = null,
) {
    val backing = Color.Black.copy(alpha = settings.opacity)
    // A pinch resizes the overlay live and saves the size, as on the Size slider, when let go.
    var pinchScale by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    val scale = pinchScale ?: settings.scale
    val currentSettings by androidx.compose.runtime.rememberUpdatedState(settings)
    val currentOnChange by androidx.compose.runtime.rememberUpdatedState(onSettingsChange)
    val pinch = if (onSettingsChange == null) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            detectPinch(
                onZoom = { zoom ->
                    pinchScale = (currentSettings.scale * zoom).coerceIn(
                        VideoOverlaySettings.MIN_SIZE_PERCENT / 100f,
                        VideoOverlaySettings.MAX_SIZE_PERCENT / 100f,
                    )
                },
                onEnd = {
                    pinchScale?.let { currentOnChange?.invoke(currentSettings.copy(sizePercent = Math.round(it * 100))) }
                    pinchScale = null
                },
            )
        }
    }
    val density = LocalDensity.current
    Box(modifier = modifier.then(pinch), contentAlignment = Alignment.BottomCenter) {
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            ScaledOverlay(uiState, expanded, onToggle, Modifier, settings, onSettingsChange, backing, scale)
        }
    }
}

/**
 * Two fingers on the overlay pinch it bigger or smaller: [onZoom] gets the zoom since the pinch
 * began, [onEnd] runs when the last finger lifts. Read before the overlay's own buttons
 * ([PointerEventPass.Initial]) and consumed while two fingers are down, so a pinch never also
 * counts as a tap; a single finger passes straight through.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectPinch(
    onZoom: (Float) -> Unit,
    onEnd: () -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var zoom = 1f
        var pinching = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } >= 2) {
                zoom *= event.calculateZoom()
                pinching = true
                onZoom(zoom)
                event.changes.forEach { it.consume() }
            } else if (pinching) {
                // The fingers lifting one at a time must not land as a tap either.
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        if (pinching) onEnd()
    }
}

@Composable
private fun ScaledOverlay(
    uiState: InRideUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    settings: VideoOverlaySettings,
    onSettingsChange: ((VideoOverlaySettings) -> Unit)?,
    backing: Color,
    scale: Float,
) {
    if (expanded) {
        ExpandedPanel(uiState = uiState, settings = settings, backing = backing, onMinimize = onToggle, scale = scale, modifier = modifier)
    } else {
        var quickOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            SlimBar(
                uiState = uiState,
                settings = settings,
                backing = backing,
                onExpand = onToggle,
                scale = scale,
                onGear = if (onSettingsChange != null) ({ quickOpen = !quickOpen }) else null,
            )
            if (quickOpen && onSettingsChange != null) {
                QuickSettings(
                    settings = settings,
                    onChange = onSettingsChange,
                    onClose = { quickOpen = false },
                    scale = scale,
                    modifier = Modifier.padding(bottom = SlimHeight + SlimTabHeight + OrSpacing.md),
                )
            }
        }
    }
}

/** The gear's small panel: Distance, Zone bar, Transparency and Size, saved for the rider as they change. */
@Composable
private fun QuickSettings(
    settings: VideoOverlaySettings,
    onChange: (VideoOverlaySettings) -> Unit,
    onClose: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    // Size changes as the slider is let go: resizing the panel under a moving thumb would fight
    // the drag.
    var draggingSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    Column(
        modifier = modifier
            .fillMaxWidth(scaledWidth(QuickWidthFraction, scale))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(OrSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OrSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "HUD", style = OrType.Eyebrow, color = DarkPalette.onSurfaceMuted, modifier = Modifier.weight(1f))
            Icon(
                imageVector = OrIcons.Collapse,
                contentDescription = "Close HUD settings",
                tint = DarkPalette.onSurfaceMuted,
                modifier = Modifier.size(OrSize.TouchMin).clickable(onClick = onClose).padding(10.dp),
            )
        }
        QuickToggle("Distance", settings.showDistance) { onChange(settings.copy(showDistance = it)) }
        QuickToggle("Zone bar", settings.showZone) { onChange(settings.copy(showZone = it)) }
        Text(text = "Transparency", style = OrType.Caption, color = DarkPalette.onSurfaceMuted)
        androidx.compose.material3.Slider(
            value = settings.opacityPercent.toFloat(),
            onValueChange = { onChange(settings.copy(opacityPercent = it.toInt())) },
            valueRange = VideoOverlaySettings.MIN_OPACITY_PERCENT.toFloat()..VideoOverlaySettings.MAX_OPACITY_PERCENT.toFloat(),
        )
        Text(text = "Size ${draggingSize?.toInt() ?: settings.sizePercent}%", style = OrType.Caption, color = DarkPalette.onSurfaceMuted)
        androidx.compose.material3.Slider(
            value = draggingSize ?: settings.sizePercent.toFloat(),
            onValueChange = { draggingSize = it },
            onValueChangeFinished = {
                draggingSize?.let { onChange(settings.copy(sizePercent = it.toInt())) }
                draggingSize = null
            },
            valueRange = VideoOverlaySettings.MIN_SIZE_PERCENT.toFloat()..VideoOverlaySettings.MAX_SIZE_PERCENT.toFloat(),
        )
    }
}

@Composable
private fun QuickToggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = OrType.Body, color = DarkPalette.onBackground, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChecked)
    }
}

/** Distance in the rider's units, one decimal: "12.4". */
private fun distanceText(uiState: InRideUiState): String =
    String.format(java.util.Locale.US, "%.1f", uiState.units.distance(uiState.distanceMiles))

@Composable
private fun ExpandedPanel(
    uiState: InRideUiState,
    settings: VideoOverlaySettings,
    backing: Color,
    onMinimize: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val live = uiState.sensorsAvailable
    val dash = "--"

    Box(modifier = modifier.padding(bottom = OrSpacing.lg).fillMaxWidth(scaledWidth(PanelWidthFraction, scale))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(backing)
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
            CenterColumn(uiState = uiState, settings = settings, modifier = Modifier.weight(0.54f))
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
            tint = DarkPalette.onSurfaceMuted,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(OrSize.TouchMin)
                .clickable(onClick = onMinimize)
                .padding(10.dp),
        )
    }
}

@Composable
private fun CenterColumn(uiState: InRideUiState, settings: VideoOverlaySettings, modifier: Modifier = Modifier) {
    val live = uiState.sensorsAvailable
    val dash = "--"
    val ftp = uiState.ftp?.takeIf { it > 0 }
    val watts = uiState.metrics.powerWatts

    Column(
        modifier = modifier.padding(horizontal = OrSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Three fixed slots (flank, number, flank) and same-width digits: the watts changing
        // never moves Avg and Best (rider's bike test, 2026-12-09).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            OverlayFlank(label = "Avg", value = "${uiState.aggregates.avgPower}", modifier = Modifier.weight(1f))
            Text(
                text = if (live) "$watts" else dash,
                style = OrType.MetricHero.copy(fontSize = 88.sp, lineHeight = 92.sp).tabular(),
                color = DarkPalette.onBackground,
                maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(2f),
            )
            OverlayFlank(label = "Best", value = "${uiState.aggregates.maxPower}", modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoltIcon(OutputColor, Modifier.size(22.dp))
            Spacer(Modifier.width(OrSpacing.sm))
            Text(text = "WATTS", style = OrType.Eyebrow, color = DarkPalette.onSurfaceMuted, maxLines = 1)
            if (settings.showDistance) {
                Spacer(Modifier.width(OrSpacing.lg))
                DistanceIcon(DistanceColor, Modifier.size(22.dp))
                Spacer(Modifier.width(OrSpacing.sm))
                Text(
                    text = "${distanceText(uiState)} ${uiState.units.distanceUnit}",
                    style = OrType.Caption,
                    color = DarkPalette.onSurfaceMuted,
                    maxLines = 1,
                )
            }
        }
        if (ftp != null && settings.showZone) {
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
                    Text(text = "ZONE", style = OrType.Eyebrow, color = DarkPalette.onSurfaceMuted, maxLines = 1)
                    Text(
                        text = uiState.currentZone?.number?.toString() ?: dash,
                        style = OrType.MetricFlank.tabular(),
                        color = DarkPalette.onBackground,
                        maxLines = 1,
                    )
                }
                ZoneBar(
                    watts = if (live) watts else 0,
                    ftp = ftp,
                    modifier = Modifier.weight(1f).padding(top = OrSpacing.sm),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "FTP", style = OrType.Eyebrow, color = DarkPalette.onSurfaceMuted, maxLines = 1)
                    Text(
                        text = if (live) "${Math.round(watts * 100.0 / ftp)}%" else dash,
                        style = OrType.MetricFlank.tabular(),
                        color = DarkPalette.onBackground,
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
                color = DarkPalette.onSurfaceMuted,
                maxLines = 1,
                modifier = Modifier.padding(top = OrSpacing.xs),
            )
        }
    }
}

@Composable
private fun OverlayFlank(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(bottom = OrSpacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label.uppercase(), style = OrType.Eyebrow, color = DarkPalette.onSurfaceMuted, maxLines = 1)
        Text(text = value, style = OrType.MetricFlank.tabular(), color = DarkPalette.onBackground, maxLines = 1)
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
            Text(text = label.uppercase(), style = OrType.Eyebrow, color = color, maxLines = 1)
        }
        Text(text = value, style = OrType.MetricPrimary.tabular(), color = DarkPalette.onBackground, maxLines = 1)
        Text(text = unit, style = OrType.Caption, color = DarkPalette.onSurfaceMuted, maxLines = 1)
    }
}

@Composable
private fun OverlayDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(120.dp)
            .background(DarkPalette.divider),
    )
}

/**
 * The compressed overlay: the panel's numbers in one low row, each under a small coloured icon
 * and label. The zone and FTP % over the zone bar sit dead centre, with cadence and output to the
 * left and resistance and distance to the right in equal slots, so the four readings are
 * equidistant from the middle whatever their values (rider's bike test, 2026-12-09). The gear
 * and the expand chevron hang under the bar in a small tab, off the row. Tapping the bar opens
 * the full panel.
 */
@Composable
private fun SlimBar(
    uiState: InRideUiState,
    settings: VideoOverlaySettings,
    backing: Color,
    onExpand: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier,
    onGear: (() -> Unit)? = null,
) {
    val live = uiState.sensorsAvailable
    val dash = "--"
    val ftp = uiState.ftp?.takeIf { it > 0 }?.takeIf { settings.showZone }
    val watts = uiState.metrics.powerWatts
    Column(
        modifier = modifier.padding(bottom = OrSpacing.sm).fillMaxWidth(scaledWidth(SlimWidthFraction, scale)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SlimHeight)
                .clip(RoundedCornerShape(50))
                .background(backing)
                .clickable(onClickLabel = "Show full metrics", onClick = onExpand)
                .padding(horizontal = OrSpacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SlimSlot {
                SlimItem(label = "Cadence", color = CadenceColor, icon = { CadenceIcon(CadenceColor, Modifier.size(SlimIcon)) },
                    value = if (live) "${uiState.metrics.cadenceRpm}" else dash, unit = "rpm")
            }
            SlimDivider()
            SlimSlot(SlimInnerWeight) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                    SlimItem(label = "Output", color = OutputColor, icon = { BoltIcon(OutputColor, Modifier.size(SlimIcon)) },
                        value = if (live) "$watts" else dash, unit = "W", big = true)
                    Column(modifier = Modifier.height(SlimItemHeight), verticalArrangement = Arrangement.Bottom) {
                        Text(text = "Avg ${uiState.aggregates.avgPower}", style = OrType.Caption.tabular(), color = DarkPalette.onSurfaceMuted, maxLines = 1, softWrap = false)
                        Text(text = "Best ${uiState.aggregates.maxPower}", style = OrType.Caption.tabular(), color = DarkPalette.onSurfaceMuted, maxLines = 1, softWrap = false)
                    }
                }
            }
            SlimDivider()
            // The centre slot keeps its width with or without the zone bar, so the metrics
            // around it never move.
            Box(modifier = Modifier.weight(SlimCenterWeight).padding(horizontal = OrSpacing.md), contentAlignment = Alignment.Center) {
                if (ftp != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth().height(SlimItemHeight),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row {
                            Text(
                                text = "ZONE " + (uiState.currentZone?.number?.toString() ?: dash),
                                style = OrType.Eyebrow.tabular(),
                                color = DarkPalette.onBackground,
                                maxLines = 1,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = (if (live) "${Math.round(watts * 100.0 / ftp)}%" else dash) + " FTP",
                                style = OrType.Eyebrow.tabular(),
                                color = DarkPalette.onBackground,
                                maxLines = 1,
                            )
                        }
                        ZoneBar(
                            watts = if (live) watts else 0,
                            ftp = ftp,
                            showThresholds = false,
                            modifier = Modifier.padding(bottom = OrSpacing.sm),
                        )
                    }
                }
            }
            SlimDivider()
            SlimSlot(SlimInnerWeight) {
                SlimItem(label = "Resistance", color = ResistanceColor, icon = { ResistanceIcon(ResistanceColor, Modifier.size(SlimIcon)) },
                    value = if (live) "${uiState.metrics.resistancePercent}" else dash, unit = "%")
            }
            SlimDivider()
            SlimSlot {
                if (settings.showDistance) {
                    SlimItem(label = "Distance", color = DistanceColor, icon = { DistanceIcon(DistanceColor, Modifier.size(SlimIcon)) },
                        value = distanceText(uiState), unit = uiState.units.distanceUnit)
                }
            }
        }
        // The tab under the bar: the gear (HUD settings) and the chevron that opens the panel.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                .background(backing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onGear != null) {
                Icon(
                    imageVector = OrIcons.Settings,
                    contentDescription = "HUD settings",
                    tint = DarkPalette.onSurfaceMuted,
                    modifier = Modifier.size(width = 56.dp, height = SlimTabHeight).clickable(onClick = onGear).padding(vertical = 8.dp),
                )
            }
            Icon(
                imageVector = OrIcons.Collapse,
                contentDescription = "Show full metrics",
                tint = DarkPalette.onSurfaceMuted,
                modifier = Modifier.size(width = 56.dp, height = SlimTabHeight).clickable(onClick = onExpand).padding(vertical = 6.dp),
            )
        }
    }
}

/** One of the four equal metric slots around the slim bar's centre, its content centred. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.SlimSlot(weight: Float = 1f, content: @Composable () -> Unit) {
    Box(modifier = Modifier.weight(weight), contentAlignment = Alignment.Center) { content() }
}

/** The two slots next to the centre are wider (output carries its average and best); mirrored, so still symmetric. */
private const val SlimInnerWeight = 1.45f

private const val SlimCenterWeight = 1.3f
private val SlimTabHeight = 36.dp

/** Digits all the same width, so a changing number never nudges what is beside it. */
private fun androidx.compose.ui.text.TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

/** One slim-bar reading: icon and label on top, value and unit under them. */
@Composable
private fun SlimItem(
    label: String,
    color: Color,
    icon: @Composable () -> Unit,
    value: String,
    unit: String,
    big: Boolean = false,
) {
    // Every item is the same height with its label at the top and its number at the bottom, so
    // labels share one line and numbers one baseline whatever their size.
    Column(
        modifier = Modifier.height(SlimItemHeight),
        verticalArrangement = Arrangement.SpaceBetween,
        // The number sits centred under its heading (rider, 2026-12-08).
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OrSpacing.xs)) {
            icon()
            Text(text = label.uppercase(), style = OrType.Eyebrow, color = color, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(OrSpacing.xs)) {
            Text(
                text = value,
                style = (if (big) OrType.MetricSecondary.copy(fontSize = 44.sp, lineHeight = 46.sp) else OrType.MetricFlank.copy(fontSize = 34.sp, lineHeight = 38.sp)).tabular(),
                color = DarkPalette.onBackground,
                maxLines = 1,
            )
            Text(text = unit, style = OrType.Caption, color = DarkPalette.onSurfaceMuted, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun SlimDivider() {
    Box(modifier = Modifier.width(1.dp).height(48.dp).background(DarkPalette.divider))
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

/** A route: two stops joined by a winding line. */
@Composable
private fun DistanceIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.12f
        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.82f)
            cubicTo(w * 0.95f, h * 0.82f, w * 0.05f, h * 0.18f, w * 0.8f, h * 0.18f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.2f, h * 0.82f))
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.8f, h * 0.18f))
    }
}
