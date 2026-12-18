package dev.digitalducktape.openride.ui.ride

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.digitalducktape.openride.core.data.VideoOverlaySettings
import dev.digitalducktape.openride.core.ride.LiveAggregates
import dev.digitalducktape.openride.core.sensor.BikeMetrics
import dev.digitalducktape.openride.core.units.UnitSystem
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrChip
import dev.digitalducktape.openride.ui.designsystem.component.OrEyebrow
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrSettingsDivider
import dev.digitalducktape.openride.ui.designsystem.component.OrSettingsGroup
import dev.digitalducktape.openride.ui.designsystem.component.OrSettingsRow
import dev.digitalducktape.openride.ui.designsystem.component.OrSwitch
import dev.digitalducktape.openride.ui.designsystem.component.OrTopBar
import kotlin.math.roundToInt

/** The bike's screen, which the preview draws the real overlay at before scaling it down. */
private val ScreenWidth = 1280.dp
private val ScreenHeight = 720.dp

/**
 * The active rider's video-ride overlay settings: distance and zone bar on or off, how
 * see-through the overlay is and how big it is drawn, beside a live preview of the real overlay (full panel or slim
 * bar) drawn over a sample scene. Changes save to the rider as they are made.
 */
@Composable
fun VideoOverlaySettingsScreen(
    settings: VideoOverlaySettings,
    riderName: String?,
    units: UnitSystem,
    onChange: (VideoOverlaySettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The sliders move the preview at once and save when let go, not on every frame.
    var dragging by remember { mutableStateOf<Float?>(null) }
    var draggingSize by remember { mutableStateOf<Float?>(null) }
    val opacityPercent = dragging?.roundToInt() ?: settings.opacityPercent
    val sizePercent = draggingSize?.roundToInt() ?: settings.sizePercent
    val shown = settings.copy(opacityPercent = opacityPercent, sizePercent = sizePercent)
    var previewExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(OrColors.Background)) {
        OrTopBar(
            title = "Ride overlay",
            actions = { OrSecondaryButton(text = "Done", onClick = onBack) },
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, bottom = OrSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
        ) {
            Column(
                modifier = Modifier.width(480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(OrSpacing.lg),
            ) {
                OrSettingsGroup(title = riderName?.let { "Show on the overlay · $it" } ?: "Show on the overlay") {
                    OrSettingsRow(title = "Distance", value = if (units == UnitSystem.Metric) "Kilometres ridden so far" else "Miles ridden so far") {
                        OrSwitch(
                            checked = settings.showDistance,
                            onCheckedChange = { onChange(settings.copy(showDistance = it)) },
                            contentDescription = "Show distance",
                        )
                    }
                    OrSettingsDivider()
                    OrSettingsRow(title = "Zone bar and FTP %", value = "Needs an FTP on your profile") {
                        OrSwitch(
                            checked = settings.showZone,
                            onCheckedChange = { onChange(settings.copy(showZone = it)) },
                            contentDescription = "Show zone bar and FTP percent",
                        )
                    }
                }
                OrSettingsGroup(title = "Transparency") {
                    Column(modifier = Modifier.padding(horizontal = OrSpacing.lg, vertical = OrSpacing.md)) {
                        Row {
                            Text(text = "Clear", style = OrType.Caption, color = OrColors.OnSurfaceMuted)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${100 - opacityPercent}% see-through",
                                    style = OrType.Caption,
                                    color = OrColors.OnBackground,
                                    maxLines = 1,
                                )
                            }
                            Text(text = "Solid", style = OrType.Caption, color = OrColors.OnSurfaceMuted)
                        }
                        Slider(
                            value = opacityPercent.toFloat(),
                            onValueChange = { dragging = it },
                            onValueChangeFinished = {
                                dragging?.let { onChange(settings.copy(opacityPercent = it.roundToInt())) }
                                dragging = null
                            },
                            valueRange = VideoOverlaySettings.MIN_OPACITY_PERCENT.toFloat()..VideoOverlaySettings.MAX_OPACITY_PERCENT.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = OrColors.OnBackground,
                                activeTrackColor = OrColors.Accent,
                                inactiveTrackColor = OrColors.SurfaceRaised,
                            ),
                        )
                    }
                }
                OrSettingsGroup(title = "Size") {
                    Column(modifier = Modifier.padding(horizontal = OrSpacing.lg, vertical = OrSpacing.md)) {
                        Row {
                            Text(text = "Smaller", style = OrType.Caption, color = OrColors.OnSurfaceMuted)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(text = "$sizePercent%", style = OrType.Caption, color = OrColors.OnBackground, maxLines = 1)
                            }
                            Text(text = "Bigger", style = OrType.Caption, color = OrColors.OnSurfaceMuted)
                        }
                        Slider(
                            value = sizePercent.toFloat(),
                            onValueChange = { draggingSize = it },
                            onValueChangeFinished = {
                                draggingSize?.let { onChange(settings.copy(sizePercent = it.roundToInt())) }
                                draggingSize = null
                            },
                            valueRange = VideoOverlaySettings.MIN_SIZE_PERCENT.toFloat()..VideoOverlaySettings.MAX_SIZE_PERCENT.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = OrColors.OnBackground,
                                activeTrackColor = OrColors.Accent,
                                inactiveTrackColor = OrColors.SurfaceRaised,
                            ),
                        )
                    }
                }
                Text(
                    text = "Every ride starts on the slim bar. Tap it for the full panel.",
                    style = OrType.Caption,
                    color = OrColors.OnSurfaceMuted,
                    modifier = Modifier.padding(horizontal = OrSpacing.md),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                // Same eyebrow as the settings groups, so the preview's top lines up with theirs.
                OrEyebrow(text = "Live preview", modifier = Modifier.padding(start = OrSpacing.md, bottom = OrSpacing.sm))
                OverlayPreview(settings = shown, units = units, expanded = previewExpanded, onToggle = { previewExpanded = !previewExpanded })
                Row(
                    modifier = Modifier.padding(top = OrSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm),
                ) {
                    OrChip(text = "Full panel", selected = previewExpanded, onClick = { previewExpanded = true })
                    OrChip(text = "Slim bar", selected = !previewExpanded, onClick = { previewExpanded = false })
                }
            }
        }
    }
}

/**
 * The real [VideoMetricsOverlay], laid out at the bike's full screen size over a sample scene and
 * scaled down to fit, so what the rider sees here is exactly what a ride will show.
 */
@Composable
private fun OverlayPreview(settings: VideoOverlaySettings, units: UnitSystem, expanded: Boolean, onToggle: () -> Unit) {
    val sample = remember(units) {
        InRideUiState(
            metrics = BikeMetrics(cadenceRpm = 86, resistancePercent = 44, powerWatts = 212, speedMph = 18.2),
            aggregates = LiveAggregates(avgPower = 178, maxPower = 341),
            distanceMiles = 12.4,
            ftp = 210,
            units = units,
        )
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(OrShapes.Medium)
            .background(Brush.verticalGradient(0f to Color(0xFF8FB4D4), 0.45f to Color(0xFFB9D0E0), 0.46f to Color(0xFF5E7F4E), 1f to Color(0xFF2C3F25))),
    ) {
        val scale = maxWidth / ScreenWidth
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .requiredSize(ScreenWidth, ScreenHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            VideoMetricsOverlay(
                uiState = sample,
                expanded = expanded,
                onToggle = onToggle,
                settings = settings,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
