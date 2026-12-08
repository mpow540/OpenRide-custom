package dev.digitalducktape.openride.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * One full set of [OrColors] values. [DarkPalette] is the original "Night Road" look;
 * [LightPalette] is its daytime counterpart for riders who pick Light (or System on a tablet set
 * to light). Every text/background pair in both is checked for WCAG AA by `OrColorsTest`.
 */
class OrPalette(
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val outline: Color,
    val onBackground: Color,
    val onSurfaceMuted: Color,
    /** The accent with no rider. */
    val defaultAccent: Color,
    /** Text and icons on the accent and on the [info], [warning] and [success] fills. */
    val onAccent: Color,
    val info: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val success: Color,
    val scrim: Color,
    val divider: Color,
    /** The faint hairline round cards, tiles and settings groups. */
    val cardBorder: Color,
)

val DarkPalette = OrPalette(
    isLight = false,
    // Near-black ground with cards a shade up and a faint hairline round each, as on the stock
    // bike software's dark screens.
    background = Color(0xFF0E0F11),
    surface = Color(0xFF16171A),
    surfaceRaised = Color(0xFF24262B),
    outline = Color(0xFF3A3D44),
    onBackground = Color(0xFFF4F4F5),
    onSurfaceMuted = Color(0xFFA3A4AA),
    defaultAccent = Color(0xFFC6F24E),
    onAccent = Color(0xFF0E0F11),
    info = Color(0xFF6CC6FF),
    warning = Color(0xFFFFB648),
    danger = Color(0xFFCC3A2D),
    onDanger = Color(0xFFFFFFFF),
    success = Color(0xFF4CD68E),
    scrim = Color(0xB3000000),
    divider = Color(0x29FFFFFF),
    cardBorder = Color(0xFF2A2C31),
)

/**
 * Light ground with near-black text. The lime and the status colours are too pale to read on
 * white, so here they are deep versions of the same hues, with white text on their fills.
 */
val LightPalette = OrPalette(
    isLight = true,
    background = Color(0xFFF3F5F8),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFE6EAF0),
    outline = Color(0xFF8F99A8),
    onBackground = Color(0xFF12161B),
    onSurfaceMuted = Color(0xFF4E5868),
    defaultAccent = Color(0xFF3F6A00),
    onAccent = Color(0xFFFFFFFF),
    info = Color(0xFF0A64A4),
    warning = Color(0xFF8C5300),
    danger = Color(0xFFC2362A),
    onDanger = Color(0xFFFFFFFF),
    success = Color(0xFF17723F),
    // Scrims sit over video, which is dark or light regardless of the theme.
    scrim = Color(0xB3000000),
    divider = Color(0x1F000000),
    cardBorder = Color(0xFFDCE1E8),
)

/**
 * The palette [OrColors] reads from. It is app-wide state rather than a composition local so
 * that colours read outside composition (in Canvas draw blocks, for one) follow it too; Compose
 * tracks the read, so anything drawn with a colour redraws when the palette changes.
 *
 * `OpenRideTheme` sets the active rider's palette. Screens that must stay dark whatever the
 * rider picked (ride screens, which draw over video or use zone colours tuned for a dark ground)
 * hold [ForceDarkPalette] while they are shown.
 */
object OrTheme {
    private var riderChoice by mutableStateOf(DarkPalette)
    private var forceDarkHolders by mutableIntStateOf(0)

    val palette: OrPalette
        get() = if (forceDarkHolders > 0) DarkPalette else riderChoice

    /** Called by `OpenRideTheme` with the active rider's choice. */
    fun setRiderPalette(palette: OrPalette) {
        if (riderChoice !== palette) riderChoice = palette
    }

    internal fun holdDark() { forceDarkHolders++ }

    internal fun releaseDark() { forceDarkHolders = (forceDarkHolders - 1).coerceAtLeast(0) }
}

/** Keeps the whole app on [DarkPalette] while the calling screen is in composition. */
@Composable
fun ForceDarkPalette() {
    DisposableEffect(Unit) {
        OrTheme.holdDark()
        onDispose { OrTheme.releaseDark() }
    }
}
