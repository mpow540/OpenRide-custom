package dev.digitalducktape.openride.ui.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
        // Coil loads the picture files on a background thread; give it a moment to land them.
        repeat(10) { Thread.sleep(100); compose.waitForIdle() }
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

    /** A render resource (see app/src/test/resources/render) as a file:// path Coil can load. */
    private fun photo(name: String): String =
        "file://" + File(ScreenRenderTest::class.java.classLoader!!.getResource("render/$name")!!.toURI()).absolutePath

    /** The straight road the ride screens sit over, in place of the old flat green field. */
    private val roadBitmap by lazy {
        ScreenRenderTest::class.java.classLoader!!.getResourceAsStream("render/road.jpg")!!.use { BitmapFactory.decodeStream(it) }
    }

    @Composable
    private fun Scene(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            Image(
                bitmap = roadBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            content()
        }
    }

    /**
     * A believable 30-minute interval ride for the summary graph: warm-up, 2-minute hard/easy
     * blocks with a little wobble, then a cool-down. Scaled so the average is 178 W and the peak
     * 341 W, matching the figures on the summary screens.
     */
    private fun realisticRide(): List<dev.digitalducktape.openride.core.data.RideSample> {
        // (start s, end s, start W, end W): warm-up, efforts of different lengths, easy spins, cool-down.
        val segs = listOf(
            intArrayOf(0, 240, 105, 150), intArrayOf(240, 300, 150, 150), intArrayOf(300, 420, 205, 225),
            intArrayOf(420, 520, 140, 125), intArrayOf(520, 600, 240, 255), intArrayOf(600, 690, 135, 125),
            intArrayOf(690, 870, 215, 235), intArrayOf(870, 960, 145, 135), intArrayOf(960, 1020, 290, 310),
            intArrayOf(1020, 1110, 140, 130), intArrayOf(1110, 1290, 225, 205), intArrayOf(1290, 1380, 150, 140),
            intArrayOf(1380, 1440, 270, 300), intArrayOf(1440, 1530, 135, 125), intArrayOf(1530, 1620, 185, 170),
            intArrayOf(1620, 1800, 150, 100),
        )
        val base = DoubleArray(1800)
        for ((a, b, s0, e0) in segs.map { it.toList() }) {
            for (t in a until b) base[t] = s0 + (e0 - s0) * (t - a).toDouble() / (b - a)
        }
        // Riders take several seconds to change effort, so blur the steps a little.
        val blurred = DoubleArray(1800) { t ->
            var sum = 0.0
            for (k in -6..5) sum += base[(t + k).coerceIn(0, 1799)]
            sum / 12.0
        }
        val rnd = java.util.Random(7)
        fun smoothNoise(window: Int, amp: Double): DoubleArray {
            val white = DoubleArray(1800 + window) { rnd.nextGaussian() }
            return DoubleArray(1800) { t -> (0 until window).sumOf { white[t + it] } / window * amp * kotlin.math.sqrt(window.toDouble()) / 2.0 }
        }
        val drift = smoothNoise(40, 28.0)
        val noise = smoothNoise(5, 16.0)
        val raw = DoubleArray(1800) { blurred[it] + drift[it] + noise[it] }
        // A few brief coasting dips.
        for (d in intArrayOf(290, 455, 780, 1105, 1510)) for (t in d until d + 6) raw[t] *= 0.55
        val scale = 178.0 / raw.map { it.coerceAtLeast(70.0) }.average()
        val power = raw.map { (it.coerceAtLeast(70.0) * scale).toInt().coerceIn(40, 335) }.toMutableList()
        val peak = power.indices.maxByOrNull { power[it] }!!
        power[peak] = 341
        return power.mapIndexed { t, w ->
            dev.digitalducktape.openride.core.data.RideSample(
                7, t, (78 + (w - 130) / 8 + (t % 5)).coerceIn(60, 104), 40 + (w - 130) / 12, w,
            )
        }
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
        val samples = realisticRide()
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

    @Test fun overlay_slim_small() = shot("04b_overlay_slim_50") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Scene { Box(Modifier.fillMaxSize()) { VideoMetricsOverlay(ride, expanded = false, onToggle = {}, modifier = Modifier.align(Alignment.BottomCenter), settings = VideoOverlaySettings(sizePercent = 50), onSettingsChange = {}) } }
        }
    }

    @Test fun overlay_slim_large() = shot("04c_overlay_slim_125") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Scene { Box(Modifier.fillMaxSize()) { VideoMetricsOverlay(ride, expanded = false, onToggle = {}, modifier = Modifier.align(Alignment.BottomCenter), settings = VideoOverlaySettings(sizePercent = 125), onSettingsChange = {}) } }
        }
    }

    @Test fun overlay_full_large() = shot("03b_overlay_full_125") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Scene { Box(Modifier.fillMaxSize()) { VideoMetricsOverlay(ride, expanded = true, onToggle = {}, modifier = Modifier.align(Alignment.BottomCenter), settings = VideoOverlaySettings(sizePercent = 125)) } }
        }
    }

    private val saved = listOf(
        SavedVideo(1, "s1", "Sunrise mountain pass", photo("thumb_sunset.jpg"), "Scenic Miles", null, 48 * 60 + 5, 2),
        SavedVideo(1, "s2", "Tempo builder ride", photo("thumb_road_pair.jpg"), "Watt Works", null, 30 * 60, 1),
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
                    SearchResult.VideoResult("v1", "45 min Alpine climb ride", photo("thumb_cliff.jpg"), "Hill Ride Studio", "UC1", 45 * 60 + 12, "2 weeks ago"),
                    SearchResult.VideoResult("v2", "Climb and sprint intervals", photo("thumb_road_pair.jpg"), "Cadence Club", "UC2", 52 * 60 + 30, "1 month ago"),
                    SearchResult.VideoResult("v3", "Sunrise mountain pass", photo("thumb_sunset.jpg"), "Scenic Miles", "UC3", 48 * 60 + 5, "3 days ago"),
                    SearchResult.VideoResult("v4", "Power climb, low cadence", photo("thumb_winding.jpg"), "Watt Works", "UC4", 45 * 60, "5 days ago"),
                    SearchResult.VideoResult("v5", "Forest climb, no talking", photo("thumb_forest.jpg"), "Scenic Miles", "UC3", 51 * 60 + 40, "2 months ago"),
                    SearchResult.VideoResult("v6", "Rhythm climb ride", photo("thumb_mtb.jpg"), "Spin Loft", "UC5", 46 * 60 + 18, "1 week ago"),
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
                SavedVideo(1, "s1", "Sunrise mountain pass", photo("thumb_sunset.jpg"), "Scenic Miles", null, 48 * 60 + 5, 3, type = "SCENIC"),
                SavedVideo(1, "s2", "Tempo builder ride", photo("thumb_road_pair.jpg"), "Watt Works", null, 30 * 60, 2, type = "SPIN"),
                SavedVideo(1, "s3", "80s power hour", photo("thumb_mtb.jpg"), "Spin Loft", null, 62 * 60, 1, type = "MUSIC"),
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

    // --- Mock-ups of the Dec 10 bike-test fixes -------------------------------------------------

    @Test fun streaming_start_ride() = shot("11_streaming_start_ride") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.designsystem.ForceDarkPalette()
            Scene {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    dev.digitalducktape.openride.ui.floating.FloatingStandbyCard(
                        onStartRide = {}, onOpenApp = {}, onClose = {}, modifier = Modifier.align(Alignment.TopEnd),
                    )
                    androidx.compose.material3.Text(
                        "Over Netflix, before any ride",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }

    @Test fun streaming_ride_saved() = shot("12_streaming_ride_saved") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.designsystem.ForceDarkPalette()
            Scene {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    dev.digitalducktape.openride.ui.floating.FloatingRideSavedCard(
                        onOpenApp = {}, onDismiss = {}, modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        }
    }

    @Test fun ride_summary_backed_up() = shot("13_ride_summary_backed_up") {
        val r = dev.digitalducktape.openride.core.data.Ride(
            id = 7, profileId = 1, startEpochMs = 1_765_000_000_000, durationSec = 1800, avgCadence = 82, maxCadence = 104,
            avgPower = 178, maxPower = 341, avgResistance = 42, outputKj = 320.0, calories = 310,
        )
        val samples = realisticRide()
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.ride.RideSummaryScreen(
                uiState = dev.digitalducktape.openride.ui.ride.RideSummaryUiState(
                    ride = r,
                    samples = samples,
                    dashboard = dev.digitalducktape.openride.ui.ride.DashboardSend.Sent,
                    dashboardNote = dev.digitalducktape.openride.ui.ride.RideSummaryViewModel.AUTO_SENT_NOTE,
                    dashboardAuto = true,
                ),
                onExportTcx = {}, onExportCsv = {}, onApplyFtp = {}, onDelete = {}, onDone = {},
            )
        }
    }

    private fun editor(ftp: String): @Composable () -> Unit = {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.profile.ProfileEditorScreen(
                uiState = dev.digitalducktape.openride.ui.profile.ProfileEditorUiState(
                    name = "Matt", avatarColor = rider.avatarColor, weightInput = "185", ftpInput = ftp,
                ),
                title = "New rider",
                cameraError = null,
                onNameChange = {}, onWeightChange = {}, onFtpChange = {}, onTakePhoto = {}, onRemovePhoto = {},
                onColorSelected = {}, onEmojiSelected = {}, onSave = {}, onCancel = {},
            )
        }
    }

    @Test fun profile_with_ftp() = shot("14_profile_with_ftp", editor("210"))

    @Test fun profile_without_ftp() = shot("15_profile_without_ftp", editor(""))

    @Test fun just_ride_music_tucked() = shot("16_just_ride_music_tab") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            dev.digitalducktape.openride.ui.designsystem.ForceDarkPalette()
            Box(Modifier.fillMaxSize().background(OrColors.Background)) {
                dev.digitalducktape.openride.ui.ride.SlidingMusicPanel(
                    modifier = Modifier.align(Alignment.CenterStart),
                    initiallyOpen = false,
                )
                androidx.compose.material3.Text(
                    "212 W",
                    style = dev.digitalducktape.openride.ui.designsystem.OrType.MetricHero,
                    color = OrColors.OnBackground,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }

    @Test fun settings_dashboard() = shot("17_settings_dashboard") {
        Shell("Settings") {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(24.dp)) {
                Box(Modifier.weight(1f))
                androidx.compose.foundation.layout.Spacer(Modifier.width(24.dp))
                dev.digitalducktape.openride.ui.profile.DashboardSettingsGroup(
                    signedIn = true,
                    email = "rider@example.com",
                    autoUpload = true,
                    onSignIn = {}, onSignOut = {}, onAutoUploadChange = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    @Test fun home_youtube_keeps_bar() = shot("18_youtube_with_bottom_bar") {
        OpenRideTheme(avatarColor = rider.avatarColor) {
            Column(Modifier.fillMaxSize().background(OrColors.Background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    YouTubeSearchScreen(
                        state = YouTubeSearchUiState(recents = listOf("45 minute climb ride"), saved = saved),
                        onQueryChange = {}, onSubmit = {}, onRecent = {}, onRemoveRecent = {}, onClear = {},
                        onKind = {}, onLength = {}, onSelect = {}, onStart = {}, onToggleSaved = {}, sourceFor = { null },
                        onAdd = {}, onEditKey = {}, onBack = {},
                    )
                }
                OrNavBar {
                    OrNavBarItem("Home", OrIcons.Home, selected = true, onClick = {}, divider = false)
                    OrNavBarItem("Classes", OrIcons.Classes, selected = false, onClick = {})
                    OrNavBarItem("History", OrIcons.History, selected = false, onClick = {})
                    OrNavBarItem("Settings", OrIcons.Settings, selected = false, onClick = {})
                }
            }
        }
    }
}
