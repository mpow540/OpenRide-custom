package dev.digitalducktape.openride.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.digitalducktape.openride.ui.designsystem.OrIcons
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSize
import dev.digitalducktape.openride.ui.designsystem.OrTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.digitalducktape.openride.core.data.Profile
import dev.digitalducktape.openride.core.ride.RideGoal
import dev.digitalducktape.openride.ui.designsystem.BikePreview
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrEyebrow
import dev.digitalducktape.openride.ui.designsystem.component.OrPrimaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrTile
import dev.digitalducktape.openride.ui.theme.OpenRideTheme

/** The four sections on Home, in tile order (top row, then bottom row). */
enum class HomeSection(val eyebrow: String, val title: String, val subtitle: String, val glow: Color) {
    YouTube("Browse", "YouTube", "Search, save and ride any video", Color(0xFF465AE6)),
    Scenic("Scenic", "Scenic rides", "Curated routes to ride through", Color(0xFF1E96AA)),
    Spin("Classes", "Spin classes", "Indoor cycling workouts", Color(0xFF8C46DC)),
    Plex("Media", "Plex", "Your own library, ride recorded", Color(0xFFD23C8C)),
}

private fun HomeSection.icon(): ImageVector = when (this) {
    HomeSection.YouTube -> Icons.Filled.Search
    HomeSection.Scenic -> Icons.Filled.Place
    HomeSection.Spin -> OrIcons.Classes
    HomeSection.Plex -> Icons.Filled.List
}

/**
 * Home tab, connected to its [HomeViewModel] (the Route half of docs/MAIN_UI_REFRESH.md §2's
 * Route/Screen split). Starting a ride only navigates when the view model actually started one,
 * i.e. when a rider is active. Opening a section is the scaffold's job ([onOpenSection]): it
 * owns the tabs and the other view models.
 */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onQuickStart: () -> Unit,
    onOpenSection: (HomeSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onStartRide = { if (viewModel.startQuickRide()) onQuickStart() },
        onSetGoal = viewModel::setGoal,
        onOpenSection = onOpenSection,
        modifier = modifier,
    )
}

/**
 * Home tab (PRD P0-7), stateless: four equal section tiles in two rows, with *Quick start* in a
 * slim bar underneath. That bar holds the screen's one primary action, **Start ride**, with the
 * pre-ride goal (PRD P1-3) beside it, so a plain Just Ride and its goal are as close to hand as
 * they were before the tiles changed.
 *
 * Laid out for the 1280 × 528 dp between the top and bottom bars; the tiles take whatever height
 * is left, so the shell's notices (update, sensors offline) fit above without scrolling.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onStartRide: () -> Unit,
    onSetGoal: (RideGoal) -> Unit,
    onOpenSection: (HomeSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showGoalDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, top = OrSpacing.sm, bottom = OrSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OrSpacing.lg),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(OrSpacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
            ) {
                SectionTile(HomeSection.YouTube, onOpenSection)
                SectionTile(HomeSection.Scenic, onOpenSection)
            }
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
            ) {
                SectionTile(HomeSection.Spin, onOpenSection)
                SectionTile(HomeSection.Plex, onOpenSection)
            }
        }
        QuickStartBar(
            uiState = uiState,
            onStartRide = onStartRide,
            onEditGoal = { showGoalDialog = true },
        )
    }

    if (showGoalDialog) {
        GoalDialog(
            currentGoal = uiState.goal,
            onDismiss = { showGoalDialog = false },
            onSave = { newGoal ->
                onSetGoal(newGoal)
                showGoalDialog = false
            },
        )
    }
}

/**
 * One of the four equal tiles: every tile shares its row's height and half its width. In the
 * stock bike software's style: a hairline-bordered card with a soft glow in the section's own
 * colour rising from its far corner, a white icon disc and tracked label at the top, and the
 * title and line under it at the bottom.
 */
@Composable
private fun RowScope.SectionTile(
    section: HomeSection,
    onOpenSection: (HomeSection) -> Unit,
) {
    val glowAlpha = if (OrTheme.palette.isLight) 0.18f else 0.40f
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(OrShapes.Large)
            .background(OrColors.Surface)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(section.glow.copy(alpha = glowAlpha), Color.Transparent),
                        center = Offset(size.width, size.height),
                        radius = size.maxDimension * 0.75f,
                    ),
                )
            }
            .border(1.dp, OrColors.CardBorder, OrShapes.Large)
            .clickable(role = Role.Button, onClick = { onOpenSection(section) })
            .padding(OrSpacing.xl),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
            Box(
                modifier = Modifier.size(OrSize.TouchMin).clip(CircleShape).background(OrColors.OnBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(section.icon(), contentDescription = null, tint = OrColors.Background, modifier = Modifier.size(OrSize.IconInline))
            }
            OrEyebrow(text = section.eyebrow)
        }
        Column {
            Text(
                text = section.title,
                style = OrType.ScreenTitle.copy(fontSize = 32.sp, lineHeight = 38.sp),
                color = OrColors.OnBackground,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Text(
                text = section.subtitle,
                style = OrType.Body,
                color = OrColors.OnSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(top = OrSpacing.xs),
            )
        }
    }
}

/** Quick start and the pre-ride goal, in one slim row under the tiles. */
@Composable
private fun QuickStartBar(
    uiState: HomeUiState,
    onStartRide: () -> Unit,
    onEditGoal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OrTile(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = OrSpacing.xl, vertical = OrSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
        ) {
            OrEyebrow(text = "Quick start")
            Text(
                text = uiState.goalLabel,
                style = OrType.Body,
                color = if (uiState.goal == RideGoal.None) OrColors.OnSurfaceMuted else OrColors.OnBackground,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            OrSecondaryButton(text = uiState.goalActionLabel, onClick = onEditGoal)
            OrPrimaryButton(text = "Start ride", onClick = onStartRide)
        }
    }
}

private val previewRider = Profile(
    id = 1,
    name = "Sam",
    avatarEmoji = "🚴",
    avatarColor = 0xFF3D7BD9.toInt(),
    weightKg = null,
    ftp = 210,
)

@BikePreview
@Composable
private fun HomeScreenPreview() {
    OpenRideTheme {
        HomeScreen(
            uiState = HomeUiState(profile = previewRider, goal = RideGoal.Duration(30 * 60)),
            onStartRide = {},
            onSetGoal = {},
            onOpenSection = {},
        )
    }
}
