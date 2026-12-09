package dev.digitalducktape.openride.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Composable

/**
 * OpenRide's colour tokens, "Night Road" (docs/MAIN_UI_REFRESH.md §3): a blue-black ground and a
 * lime signal accent. Original to OpenRide: it deliberately avoids the red-on-black look of the
 * bike's stock software, and no other brand's palette is used as trade dress.
 *
 * Every token reads the palette in force ([OrTheme.palette]): [DarkPalette] by default, or
 * [LightPalette] for a rider who picked it. Every text/background pair the app uses is listed in
 * [colorPairs] and checked for WCAG AA contrast on both palettes by `OrColorsTest`. Add a pair
 * there when a new combination appears.
 */
object OrColors {
    /** The screen. */
    val Background: Color get() = OrTheme.palette.background

    /** Cards, tiles, the navigation rail. */
    val Surface: Color get() = OrTheme.palette.surface

    /** The selected rail item, chips, inputs, dialogs: one step up from [Surface]. */
    val SurfaceRaised: Color get() = OrTheme.palette.surfaceRaised

    /** Hairlines and the secondary button's border. */
    val Outline: Color get() = OrTheme.palette.outline

    /** The three Rogue Riders brand colours: section stripes, key numbers, switches. */
    val Teal: Color = Color(RiderColors.Teal)
    val Gold: Color = Color(RiderColors.Gold)
    val Pink: Color = Color(RiderColors.Pink)

    /** Primary text. */
    val OnBackground: Color get() = OrTheme.palette.onBackground

    /** Secondary text: captions, labels, units. */
    val OnSurfaceMuted: Color get() = OrTheme.palette.onSurfaceMuted

    /**
     * Primary actions and the selected state: the active rider's own colour (their avatar
     * colour through [riderAccent], provided by `OpenRideTheme`), or [DefaultAccent] before a
     * rider is chosen. Always paired with [OnAccent] text.
     */
    val Accent: Color
        @Composable @ReadOnlyComposable
        get() = LocalOrAccent.current

    /** The accent with no rider: the "Night Road" lime (a deep green on the light palette). */
    val DefaultAccent: Color get() = OrTheme.palette.defaultAccent

    /** Text and icons on [Accent] (whichever rider's), [Info], [Warning] and [Success] fills. */
    val OnAccent: Color get() = OrTheme.palette.onAccent

    /** Informational banners, links. */
    val Info: Color get() = OrTheme.palette.info

    /** BETA badge, auto-pause, "saving", soft errors in text. */
    val Warning: Color get() = OrTheme.palette.warning

    /**
     * Destructive confirmations only: actions that wipe data (Restore a backup). A fill only,
     * with [OnDanger] text; never text or an icon on the ground (it fails contrast). End
     * ride is not destructive and uses [Accent]; status indicators don't use it either.
     */
    val Danger: Color get() = OrTheme.palette.danger

    /** Text on [Danger]. */
    val OnDanger: Color get() = OrTheme.palette.onDanger

    /** Done, paired, above average. */
    val Success: Color get() = OrTheme.palette.success

    /** Translucent black behind text and metrics laid over video. */
    val Scrim: Color get() = OrTheme.palette.scrim

    /** Hairline separators on [Background] and [Surface]. */
    val Divider: Color get() = OrTheme.palette.divider

    /** The faint hairline round cards, tiles and settings groups. Decorative: not a contrast pair. */
    val CardBorder: Color get() = OrTheme.palette.cardBorder
}

/** A foreground drawn on a background, and the contrast it needs. */
data class OrColorPair(val name: String, val foreground: Color, val background: Color, val minContrast: Double)

/** WCAG AA: 4.5 : 1 for body text, 3 : 1 for large text (≥ 24 sp, or 18.5 sp bold) and UI parts. */
internal const val TEXT = 4.5
private const val LARGE = 3.0

/** Every foreground/background combination the design system draws, on palette [p]. */
fun colorPairs(p: OrPalette, includeZones: Boolean = !p.isLight): List<OrColorPair> = listOf(
    OrColorPair("text on background", p.onBackground, p.background, TEXT),
    OrColorPair("text on surface", p.onBackground, p.surface, TEXT),
    OrColorPair("text on raised surface", p.onBackground, p.surfaceRaised, TEXT),
    OrColorPair("muted text on background", p.onSurfaceMuted, p.background, TEXT),
    OrColorPair("muted text on surface", p.onSurfaceMuted, p.surface, TEXT),
    OrColorPair("muted text on raised surface", p.onSurfaceMuted, p.surfaceRaised, TEXT),
    OrColorPair("accent text on background", p.defaultAccent, p.background, TEXT),
    OrColorPair("accent text on surface", p.defaultAccent, p.surface, TEXT),
    OrColorPair("accent text on raised surface", p.defaultAccent, p.surfaceRaised, TEXT),
    OrColorPair("text on accent", p.onAccent, p.defaultAccent, TEXT),
    OrColorPair("info text on surface", p.info, p.surface, TEXT),
    OrColorPair("text on info", p.onAccent, p.info, TEXT),
    OrColorPair("warning text on background", p.warning, p.background, TEXT),
    OrColorPair("warning text on surface", p.warning, p.surface, TEXT),
    OrColorPair("text on warning", p.onAccent, p.warning, TEXT),
    OrColorPair("text on danger", p.onDanger, p.danger, TEXT),
    OrColorPair("success text on surface", p.success, p.surface, TEXT),
    OrColorPair("text on success", p.onAccent, p.success, TEXT),
    OrColorPair("secondary button border on background", p.outline, p.background, 1.5),
    OrColorPair("danger fill on background", p.danger, p.background, LARGE),
    OrColorPair("secondary button and switch border on surface", p.outline, p.surface, 1.5),
    // OrTextField's selection highlight: the accent at 30 % over the raised field.
    OrColorPair(
        "text on selection highlight",
        p.onBackground,
        p.defaultAccent.copy(alpha = 0.3f).compositeOver(p.surfaceRaised),
        TEXT,
    ),
    // The ride's output reading in its zone's colour: 72 sp and up, so large text.
    // Ride screens stay on the dark palette, so the zone colours are only checked against it.
    *(if (includeZones) OrZoneColors else emptyList()).mapIndexed { i, zone ->
        listOf(
            OrColorPair("zone ${i + 1} numerals on background", zone, p.background, LARGE),
            OrColorPair("zone ${i + 1} numerals on surface", zone, p.surface, LARGE),
        )
    }.flatten().toTypedArray(),
)

/** The pairs on the default (dark) palette. */
val OrColorPairs: List<OrColorPair> = colorPairs(DarkPalette)

/** The accent in force: `OpenRideTheme` provides the active rider's ([riderAccent]). */
val LocalOrAccent = staticCompositionLocalOf { DarkPalette.defaultAccent }

/**
 * A rider's UI colour from their avatar colour (rider's ask, 2026-10-21: one colour per rider).
 * First turned at least [ACCENT_HUE_CLEARANCE] away from the status colours' hues
 * ([clearOfStatusHues]), so a red, amber or green avatar never makes a button read as Danger,
 * Warning or Success. Then, on the dark palette, lightened toward white just enough that
 * [OrColors.OnAccent] text on it and it as text on every surface stay at WCAG AA (4.5 : 1); on
 * the [light] palette it is darkened toward black instead, the same way. Colours already
 * readable are used as they are. `null` (no rider) gives that palette's default accent.
 */
fun riderAccent(avatarColor: Int?, light: Boolean = false): Color {
    if (avatarColor == null) return (if (light) LightPalette else DarkPalette).defaultAccent
    // The three rider colours are used as they are, on the always-dark app (2026-12-08).
    return Color(RiderColors.normalize(avatarColor))
}

/** [OrPalette.onAccent] text on [accent], and [accent] as text on every surface of [palette], all at 4.5 : 1. */
fun accentReadable(accent: Color, palette: OrPalette = DarkPalette): Boolean =
    contrastRatio(palette.onAccent, accent) >= TEXT &&
        listOf(palette.background, palette.surface, palette.surfaceRaised).all { contrastRatio(accent, it) >= TEXT }

/** [color] blended toward black by [t] in plain sRGB, keeping its hue (see [towardWhite]). */
private fun towardBlack(color: Color, t: Float): Color =
    Color(color.red * (1f - t), color.green * (1f - t), color.blue * (1f - t))

/**
 * [color] blended toward white by [t] in plain sRGB, which keeps its hue exactly (Compose's
 * `lerp` blends in Oklab and drifts the hue, which could carry an accent back toward a status hue).
 */
private fun towardWhite(color: Color, t: Float): Color =
    Color(color.red + (1f - color.red) * t, color.green + (1f - color.green) * t, color.blue + (1f - color.blue) * t)

/** Degrees of hue a rider's accent keeps from [OrColors.Danger], [OrColors.Warning] and [OrColors.Success]. */
const val ACCENT_HUE_CLEARANCE = 25f

/** Below this saturation a colour reads as grey, whatever its hue: it can't be mistaken for a status. */
private const val GREY_SATURATION = 0.2f

/** The status colours' hues, which an accent keeps clear of. */
val StatusHues: List<Float> = listOf(DarkPalette.danger, DarkPalette.warning, DarkPalette.success).map { hsv(it)[0] }

/**
 * [color] with its hue moved, if needed, to the nearest hue at least [ACCENT_HUE_CLEARANCE] from
 * every [StatusHues] (saturation and value kept). A near-grey colour is returned as it is.
 */
fun clearOfStatusHues(color: Color): Color {
    val (h, s, v) = hsv(color)
    if (s < GREY_SATURATION || StatusHues.all { hueDistance(h, it) >= ACCENT_HUE_CLEARANCE }) return color
    // Candidates: each forbidden band's edges; the nearest one clear of every band wins.
    val clear = StatusHues.flatMap { listOf(it - ACCENT_HUE_CLEARANCE, it + ACCENT_HUE_CLEARANCE) }
        .map { (it + 360f) % 360f }
        .filter { c -> StatusHues.all { hueDistance(c, it) >= ACCENT_HUE_CLEARANCE - 0.01f } }
        .minByOrNull { hueDistance(h, it) } ?: return color
    return Color.hsv(clear, s, v)
}

/** Degrees between two hues, 0 to 180. */
fun hueDistance(a: Float, b: Float): Float {
    val d = kotlin.math.abs(a - b) % 360f
    return if (d > 180f) 360f - d else d
}

/** Hue (0-360), saturation and value (0-1) of an sRGB colour. */
fun hsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return floatArrayOf((h + 360f) % 360f, if (max == 0f) 0f else delta / max, max)
}
