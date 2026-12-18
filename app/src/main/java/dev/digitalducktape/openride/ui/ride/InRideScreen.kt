package dev.digitalducktape.openride.ui.ride

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.digitalducktape.openride.core.ride.FtpTest
import dev.digitalducktape.openride.core.ride.PowerZone
import dev.digitalducktape.openride.core.ride.RideGoal
import dev.digitalducktape.openride.core.ride.RideSessionState
import dev.digitalducktape.openride.core.route.RoutePosition
import dev.digitalducktape.openride.core.units.UnitSystem
import dev.digitalducktape.openride.ui.common.TimeFormat
import dev.digitalducktape.openride.ui.designsystem.ForceDarkPalette
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrAccentButton
import dev.digitalducktape.openride.ui.designsystem.component.OrBanner
import dev.digitalducktape.openride.ui.designsystem.component.OrBannerTone
import dev.digitalducktape.openride.ui.designsystem.component.OrConfirmDialog
import dev.digitalducktape.openride.ui.designsystem.component.OrEyebrow
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.zoneColor
import dev.digitalducktape.openride.ui.music.NowPlayingPanel
import kotlinx.coroutines.launch

/**
 * The core screen (PRD P0-7/P0-9/P0-10, v2 redesign spec): bike-app arrangement — elapsed
 * timer top-left with the goal hairline across the top edge, the huge zone-colored
 * current-output numeral in the middle, and the shared [RideMetricsBar] pinned along the bottom
 * edge. Keep-screen-on is driven from [dev.digitalducktape.openride.MainActivity] observing
 * [dev.digitalducktape.openride.core.ride.RideSessionManager.isRideActive] directly, not
 * from this screen, so the flag can't be left dangling across navigation/recomposition.
 */
@Composable
fun InRideScreen(
    viewModel: InRideViewModel,
    onRideEnded: (rideId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Ride screens stay dark whatever theme the rider picked (metrics over video, zone colours).
    ForceDarkPalette()
    val uiState by viewModel.uiState.collectAsState(initial = InRideUiState())
    val scope = rememberCoroutineScope()
    var showEndConfirmation by remember { mutableStateOf(false) }
    ShowSummaryWhenFinished(uiState.sessionState, onRideEnded)

    Column(modifier = modifier.fillMaxSize().background(OrColors.Background)) {
        // Goal progress runs across the very top edge (matching the video ride's strip).
        uiState.goalProgress?.let { GoalHairline(it) }

        // Sensors down and auto-pause each get a one-line notice above the timer.
        if (!uiState.sensorsAvailable) {
            RideNotice("Sensors not detected. Check the bike's connection")
        }
        if (uiState.autoPaused) {
            RideNotice("Auto-paused. Pedal to resume")
        }
        // The FTP test's coach: phase, time left in it, what to do, and the effort's average.
        uiState.ftpTest?.let { FtpTestCoach(it, uiState.aggregates.testAvgPower) }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = OrSpacing.md, start = OrSpacing.ScreenGutter),
            ) {
                Text(
                    text = TimeFormat.elapsed(uiState.elapsedSec),
                    style = OrType.MetricTimer,
                    color = OrColors.OnBackground,
                )
                OrEyebrow(
                    if (uiState.goal != RideGoal.None) "Elapsed · ${goalShortLabel(uiState.goal)}" else "Elapsed",
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = OrSpacing.lg, end = OrSpacing.ScreenGutter),
                horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
            ) {
                OrSecondaryButton(
                    text = if (uiState.isPaused) "Resume" else "Pause",
                    onClick = { if (uiState.isPaused) viewModel.resume() else viewModel.pause() },
                )
                OrAccentButton(text = "End ride", onClick = { showEndConfirmation = true })
            }

            // The rider's music, beside the output: the space either side of it is otherwise
            // empty, so the panel can be read and tapped from the saddle (rider's ask, 2026-10-27).
            // It slides off to the left edge as a small ♪ tab and back out with a tap (rider's
            // bike test, 2026-12-09): out when music is already playing, tucked away otherwise.
            SlidingMusicPanel(modifier = Modifier.align(Alignment.CenterStart))

            OutputHero(
                uiState = uiState,
                modifier = Modifier.align(Alignment.Center),
            )

            uiState.routePosition?.let { position ->
                RouteProgressRow(
                    routeName = uiState.route?.name,
                    position = position,
                    units = uiState.units,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = OrSpacing.ScreenGutter, vertical = OrSpacing.md),
                )
            }
        }

        RideMetricsBar(uiState = uiState, translucent = false)
    }

    if (showEndConfirmation) {
        OrConfirmDialog(
            title = "End ride?",
            text = "This will stop and save your ride.",
            confirmText = "End ride",
            // The rider's colour, not red (rider's ask, 2026-10-21).
            destructive = false,
            onConfirm = {
                showEndConfirmation = false
                // The summary follows from ShowSummaryWhenFinished, as for a ride ended from the floating card.
                scope.launch { viewModel.endRide() }
            },
            onDismiss = { showEndConfirmation = false },
        )
    }
}

/** The Just Ride music panel, tucked to a tab at the left edge or slid out beside the output. */
@Composable
internal fun SlidingMusicPanel(modifier: Modifier = Modifier, initiallyOpen: Boolean? = null) {
    val monitor = dev.digitalducktape.openride.ui.music.LocalNowPlaying.current
    val startOpen = remember { initiallyOpen ?: (monitor?.nowPlaying?.value != null) }
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startOpen) }
    Box(modifier = modifier) {
        androidx.compose.animation.AnimatedVisibility(
            visible = open,
            enter = androidx.compose.animation.slideInHorizontally { -it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutHorizontally { -it } + androidx.compose.animation.fadeOut(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NowPlayingPanel(modifier = Modifier.padding(start = OrSpacing.ScreenGutter))
                androidx.compose.material3.Icon(
                    imageVector = dev.digitalducktape.openride.ui.designsystem.OrIcons.Chevron,
                    contentDescription = "Tuck the music away",
                    tint = OrColors.OnSurfaceMuted,
                    modifier = Modifier
                        .size(48.dp)
                        .pointingLeft()
                        .tapToToggle { open = false }
                        .padding(10.dp),
                )
            }
        }
        if (!open) {
            Row(
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    .background(OrColors.Surface)
                    .tapToToggle { open = true }
                    .padding(start = OrSpacing.md, end = OrSpacing.sm, top = OrSpacing.md, bottom = OrSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = dev.digitalducktape.openride.ui.designsystem.OrIcons.MusicNote,
                    contentDescription = "Show music",
                    tint = OrColors.Accent,
                    modifier = Modifier.size(28.dp),
                )
                androidx.compose.material3.Icon(
                    imageVector = dev.digitalducktape.openride.ui.designsystem.OrIcons.Chevron,
                    contentDescription = null,
                    tint = OrColors.OnSurfaceMuted,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private fun Modifier.pointingLeft(): Modifier = this.then(Modifier.graphicsLayer(rotationZ = 180f))

private fun Modifier.tapToToggle(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick))

/**
 * Opens the ride's summary once it has finished, wherever it was ended: this screen's End
 * button, the class video finishing, or the floating metrics card over another app (#100), in
 * which case this runs as the rider comes back to OpenRide.
 */
@Composable
internal fun ShowSummaryWhenFinished(sessionState: RideSessionState, onRideEnded: (rideId: Long) -> Unit) {
    val finished = sessionState as? RideSessionState.Finished ?: return
    LaunchedEffect(finished.ride.id) { onRideEnded(finished.ride.id) }
}

/**
 * The guided FTP test's coaching strip, across the top: the phase and the time left in it, a
 * line on what to do, and through the 20-minute effort its average power so far with the FTP
 * that would give (95% of it).
 */
@Composable
private fun FtpTestCoach(status: FtpTest.Status, effortAvgWatts: Int?, modifier: Modifier = Modifier) {
    val effort = status.phase == FtpTest.Phase.Effort
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, top = OrSpacing.md)
            .background(if (effort) OrColors.Accent.copy(alpha = 0.18f) else OrColors.Surface, OrShapes.Small)
            .padding(horizontal = OrSpacing.lg, vertical = OrSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
    ) {
        Column {
            OrEyebrow("FTP test · ${status.phase.label}")
            if (status.phase != FtpTest.Phase.Done) {
                Text(
                    text = "${TimeFormat.elapsed(status.secondsLeft)} left",
                    style = OrType.Title,
                    color = OrColors.OnBackground,
                )
            }
        }
        Text(
            text = status.cue,
            style = OrType.Body,
            color = OrColors.OnBackground,
            modifier = Modifier.weight(1f),
        )
        if (effortAvgWatts != null && status.phase != FtpTest.Phase.WarmUp) {
            Column(horizontalAlignment = Alignment.End) {
                OrEyebrow("20-min avg")
                Text(
                    text = "$effortAvgWatts W · FTP ${FtpTest.ftpFromAverage(effortAvgWatts)} W",
                    style = OrType.Title,
                    color = OrColors.OnBackground,
                )
            }
        }
    }
}

/** The goal's progress as a hairline along the top edge, in the rider's colour. */
@Composable
internal fun GoalHairline(progress: Double, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.toFloat() },
        modifier = modifier.fillMaxWidth().height(OrSpacing.xs),
        color = OrColors.Accent,
        trackColor = OrColors.Divider,
        drawStopIndicator = {},
        gapSize = 0.dp,
    )
}

/** A ride's warning (sensors down, auto-paused), inset from the screen's edges. */
@Composable
private fun RideNotice(text: String) {
    OrBanner(
        text = text,
        tone = OrBannerTone.Warning,
        modifier = Modifier.padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, top = OrSpacing.md),
    )
}

/**
 * The screen's centerpiece: current output in watts, zone-colored once the rider has an
 * FTP set, with the zone named beneath. "--" (never a fake zero, P0-9) while sensors are down.
 */
@Composable
private fun OutputHero(uiState: InRideUiState, modifier: Modifier = Modifier) {
    val zone = uiState.currentZone
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        OrEyebrow("Output (W)")
        Text(
            text = if (uiState.sensorsAvailable) "${uiState.metrics.powerWatts}" else "--",
            style = OrType.MetricHero,
            color = if (zone != null) zoneColor(zone) else OrColors.OnBackground,
        )
        if (zone != null) {
            ZoneChip(zone)
            // The FTP zone bar with its watt numbers, filling brighter as the rider climbs.
            uiState.ftp?.takeIf { it > 0 }?.let { ftp ->
                ZoneBar(
                    watts = if (uiState.sensorsAvailable) uiState.metrics.powerWatts else 0,
                    ftp = ftp,
                    modifier = Modifier.fillMaxWidth(0.5f).padding(top = OrSpacing.md),
                )
            }
        } else if (uiState.ftp == null) {
            Text(
                text = "Set an FTP in your profile to see power zones",
                style = OrType.Body,
                color = OrColors.OnSurfaceMuted,
            )
        }
    }
}

/**
 * The current zone: its colour as a swatch and its name in text colour, since zones 1, 2 and 7
 * are too dark to read as text on the ground (see [dev.digitalducktape.openride.ui.designsystem.OrZoneColors]).
 */
@Composable
private fun ZoneChip(zone: PowerZone, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(OrColors.Surface, OrShapes.Pill)
            .padding(horizontal = OrSpacing.md, vertical = OrSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm + OrSpacing.xs),
    ) {
        Box(Modifier.size(OrSpacing.md).background(zoneColor(zone), CircleShape))
        Text(
            text = "Zone ${zone.number} · ${zone.label}",
            style = OrType.Subtitle,
            color = OrColors.OnBackground,
        )
    }
}

/**
 * Progress along the loaded GPX route (PRD #21/T21) — grade, percent complete and distance
 * remaining, advancing purely with accumulated ride distance. Display-only: Gen 2 has no
 * auto-resistance, so nothing here drives the bike.
 */
@Composable
private fun RouteProgressRow(
    routeName: String?,
    position: RoutePosition,
    units: UnitSystem,
    modifier: Modifier = Modifier,
) {
    val remaining = units.distanceFromMeters(position.remainingMeters)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = routeName ?: "Route",
                style = OrType.Body,
                color = OrColors.OnSurfaceMuted,
                maxLines = 1,
            )
            Text(
                text = "%+.1f%% grade  •  %.2f %s to go".format(position.gradePercent, remaining, units.distanceUnit),
                style = OrType.Body,
                color = OrColors.OnSurfaceMuted,
                maxLines = 1,
            )
        }
        LinearProgressIndicator(
            progress = { position.progressFraction.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = OrSpacing.sm)
                .height(OrSpacing.xs),
            color = OrColors.Info,
            trackColor = OrColors.Divider,
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

/** Compact goal readout for the timer's sub-label (PRD P1-3) — the top-edge hairline
 *  carries the progress itself. */
private fun goalShortLabel(goal: RideGoal): String = when (goal) {
    is RideGoal.Duration -> "Goal ${TimeFormat.elapsed(goal.targetSec)}"
    is RideGoal.Output -> "Goal %.0f kJ".format(goal.targetKj)
    RideGoal.FtpTest -> "FTP test"
    RideGoal.None -> ""
}
