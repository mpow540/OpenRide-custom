package dev.digitalducktape.openride.ui.render

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.digitalducktape.openride.core.content.ContentCategory
import dev.digitalducktape.openride.core.content.ContentSource
import dev.digitalducktape.openride.core.content.ContentSourceType
import dev.digitalducktape.openride.core.data.Profile
import dev.digitalducktape.openride.core.data.SavedVideo
import dev.digitalducktape.openride.core.data.ThemeMode
import dev.digitalducktape.openride.core.data.VideoOverlaySettings
import dev.digitalducktape.openride.core.ride.LiveAggregates
import dev.digitalducktape.openride.core.ride.RideGoal
import dev.digitalducktape.openride.core.search.SearchKind
import dev.digitalducktape.openride.core.search.SearchResult
import dev.digitalducktape.openride.core.sensor.BikeMetrics
import dev.digitalducktape.openride.core.units.UnitSystem
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrIcons
import dev.digitalducktape.openride.ui.designsystem.component.OrNavBar
import dev.digitalducktape.openride.ui.designsystem.component.OrNavBarItem
import dev.digitalducktape.openride.ui.designsystem.component.OrTopBar
import dev.digitalducktape.openride.ui.home.HomeScreen
import dev.digitalducktape.openride.ui.home.HomeUiState
import dev.digitalducktape.openride.ui.ride.InRideUiState
import dev.digitalducktape.openride.ui.ride.VideoMetricsOverlay
import dev.digitalducktape.openride.ui.ride.VideoOverlaySettingsScreen
import dev.digitalducktape.openride.ui.search.SearchStatus
import dev.digitalducktape.openride.ui.search.YouTubeSearchScreen
import dev.digitalducktape.openride.ui.search.YouTubeSearchUiState
import dev.digitalducktape.openride.ui.theme.OpenRideTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the fork's main screens at the bike's 1280 x 720 to PNGs in build/screenshots, so a
 * change can be looked at without the bike. Not a check: it asserts nothing. The custom build
 * workflow prints the images into its log.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1280dp-h720dp-land-mdpi")
class ScreenRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val rider = Profile(id = 1, name = "Matt", avatarEmoji = "🚴", avatarColor = 0xFFC6F24E.toInt(), weightKg = null, ftp = 210)

    private val ride = InRideUiState(
        elapsedSec = 1234,
        metrics = BikeMetrics(cadenceRpm = 86, resistancePercent = 44, powerWatts = 212, speedMph = 18.2),
        aggregates = LiveAggregates(avgPower = 178, maxPower = 341),
        distanceMiles = 12.4,
        ftp = 210,
        units = UnitSystem.Imperial,
    )

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        compose.waitForIdle()
        // captureToImage waits on PixelCopy, which never completes under Robolectric; drawing
        // the window's view into a bitmap (as screenshot libraries do) renders the same pixels.
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Shell(title: String, mode: ThemeMode = ThemeMode.Dark, content: @Composable () -> Unit) {
        OpenRideTheme(avatarColor = rider.avatarColor, themeMode = mode) {
            Column(Modifier.fillMaxSize().background(OrColors.Background)) {
                OrTopBar(title = title)
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                OrNavBar {
                    OrNavBarItem("Home", OrIcons.Home, selected = title == "Home", onClick = {}, divider = false)
                    OrNavBarItem("Classes", OrIcons.Classes, selected = false, onClick = {})
                    OrNavBarItem("History", OrIcons.History, selected = false, onClick = {})
                    OrNavBarItem("Settings", OrIcons.Settings, selected = false, onClick = {})
                }
            }
        }
    }

    @Composable
    private fun Scene(content: @Composable () -> Unit) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color(0xFF7FA6C9), 0.38f to Color(0xFFA9C3D6), 0.39f to Color(0xFF5E7F4E), 1f to Color(0xFF2C3F25)),
            ),
        ) { content() }
    }

    private val home = HomeUiState(profile = rider, goal = RideGoal.Duration(30 * 60))

    @Test fun home_dark() = shot("01_home_dark") {
        Shell("Home") { HomeScreen(uiState = home, onStartRide = {}, onSetGoal = {}, onOpenSection = {}) }
    }

    @Test fun ride_summary() = shot("10_ride_summary") {
        val r = dev.digitalducktape.openride.core.data.Ride(
            id = 7, profileId = 1, startEpochMs = 1_765_000_000_000, durationSec = 1800, avgCadence = 82, maxCadence = 104,
            avgPower = 178, maxPower = 341, avgResistance = 42, outputKj = 320.0, calories = 310,
        )
        val samples = (0 until 120).map { t ->
            dev.digitalducktape.openride.core.data.RideSample(7, t, 80 + (t / 10) % 15, 40, 140 + (t / 7) % 90)
        }
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.ride.RideSummaryScreen(
                uiState = dev.digitalducktape.openride.ui.ride.RideSummaryUiState(ride = r, samples = samples),
                onExportTcx = {}, onExportCsv = {}, onApplyFtp = {}, onDelete = {}, onDone = {},
            )
        }
    }

    @Test fun overlay_full() = shot("03_overlay_full") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Scene { Box(Modifier.fillMaxSize()) { VideoMetricsOverlay(ride, expanded = true, onToggle = {}, modifier = Modifier.align(Alignment.BottomCenter)) } }
        }
    }

    @Test fun overlay_slim() = shot("04_overlay_slim") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Scene { Box(Modifier.fillMaxSize()) { VideoMetricsOverlay(ride, expanded = false, onToggle = {}, modifier = Modifier.align(Alignment.BottomCenter), onSettingsChange = {}) } }
        }
    }

    private val saved = listOf(
        SavedVideo(1, "s1", "Sunrise mountain pass", "", "Scenic Miles", null, 48 * 60 + 5, 2),
        SavedVideo(1, "s2", "Tempo builder ride", "", "Watt Works", null, 30 * 60, 1),
    )

    private fun searchScreen(state: YouTubeSearchUiState): @Composable () -> Unit = {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            YouTubeSearchScreen(
                state = state, onQueryChange = {}, onSubmit = {}, onRecent = {}, onRemoveRecent = {}, onClear = {},
                onKind = {}, onLength = {}, onSelect = {}, onStart = {}, onToggleSaved = {}, sourceFor = { null },
                onAdd = {}, onEditKey = {}, onBack = {},
            )
        }
    }

    @Test fun search_landing() = shot("05_search_landing", searchScreen(
        YouTubeSearchUiState(recents = listOf("45 minute climb ride", "scenic ride Swiss Alps", "20 minute HIIT spin", "recovery ride low impact"), saved = saved),
    ))

    @Test fun search_results() = shot("06_search_results", searchScreen(
        YouTubeSearchUiState(
            query = "45 minute climb ride",
            submittedQuery = "45 minute climb ride",
            kind = SearchKind.Videos,
            status = SearchStatus.Results(
                listOf(
                    SearchResult.VideoResult("v1", "45 min Alpine climb ride", "", "Hill Ride Studio", "UC1", 45 * 60 + 12, "2 weeks ago"),
                    SearchResult.VideoResult("v2", "Climb and sprint intervals", "", "Cadence Club", "UC2", 52 * 60 + 30, "1 month ago"),
                    SearchResult.VideoResult("v3", "Sunrise mountain pass", "", "Scenic Miles", "UC3", 48 * 60 + 5, "3 days ago"),
                    SearchResult.VideoResult("v4", "Power climb, low cadence", "", "Watt Works", "UC4", 45 * 60, "5 days ago"),
                    SearchResult.VideoResult("v5", "Forest climb, no talking", "", "Scenic Miles", "UC3", 51 * 60 + 40, "2 months ago"),
                    SearchResult.VideoResult("v6", "Rhythm climb ride", "", "Spin Loft", "UC5", 46 * 60 + 18, "1 week ago"),
                ),
            ),
            selectedId = "v1",
            saved = saved,
        ),
    ))

    @Test fun search_saved() = shot("08_search_saved", searchScreen(
        YouTubeSearchUiState(
            kind = SearchKind.Saved,
            saved = listOf(
                SavedVideo(1, "s1", "Sunrise mountain pass", "", "Scenic Miles", null, 48 * 60 + 5, 3, type = "SCENIC"),
                SavedVideo(1, "s2", "Tempo builder ride", "", "Watt Works", null, 30 * 60, 2, type = "SPIN"),
                SavedVideo(1, "s3", "80s power hour", "", "Spin Loft", null, 62 * 60, 1, type = "MUSIC"),
            ),
            selectedId = "s1",
        ),
    ))

    @Test fun search_channels() = shot("09_search_channels", searchScreen(
        YouTubeSearchUiState(
            kind = SearchKind.Channels,
            sources = listOf(
                ContentSource(sourceType = ContentSourceType.CHANNEL, youtubeId = "UC1", displayName = "Bike the World", category = ContentCategory.Scenic, builtIn = true, position = 0),
                ContentSource(sourceType = ContentSourceType.CHANNEL, youtubeId = "UC2", displayName = "Kaleigh Cohen Cycling", category = ContentCategory.Workout, builtIn = true, position = 1),
                ContentSource(sourceType = ContentSourceType.CHANNEL, youtubeId = "UC3", displayName = "GCN Training", category = ContentCategory.Workout, builtIn = true, position = 2),
            ),
            selectedId = "UC2",
        ),
    ))

    @Test fun overlay_settings() = shot("07_overlay_settings") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            VideoOverlaySettingsScreen(
                settings = VideoOverlaySettings(),
                riderName = "Matt",
                units = UnitSystem.Imperial,
                onChange = {},
                onBack = {},
            )
        }
    }
}
