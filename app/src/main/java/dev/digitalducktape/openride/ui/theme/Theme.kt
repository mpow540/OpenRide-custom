package dev.digitalducktape.openride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import dev.digitalducktape.openride.ui.designsystem.LocalOrAccent
import dev.digitalducktape.openride.core.data.ThemeMode
import dev.digitalducktape.openride.ui.designsystem.DarkPalette
import dev.digitalducktape.openride.ui.designsystem.LightPalette
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrPalette
import dev.digitalducktape.openride.ui.designsystem.OrTheme
import dev.digitalducktape.openride.ui.designsystem.riderAccent

/**
 * App-wide theme on the design-system tokens ([OrColors], docs/MAIN_UI_REFRESH.md §3), on the
 * active rider's palette: dark by default, light for a rider who picked it. No dynamic colour:
 * Android 11 has none anyway.
 *
 * Material components that read the scheme (dialogs, text fields, chips, menus) get the same
 * surfaces as the design system, so screens not yet rebuilt still match the new look.
 */
private fun openRideColorScheme(accent: Color, light: Boolean) =
    if (light) lightColorScheme().copyFrom(accent) else darkColorScheme().copyFrom(accent)

/** The scheme's slots from the tokens in force, which already follow the palette. */
private fun androidx.compose.material3.ColorScheme.copyFrom(accent: Color) = copy(
    background = OrColors.Background,
    onBackground = OrColors.OnBackground,
    surface = OrColors.Surface,
    onSurface = OrColors.OnBackground,
    surfaceVariant = OrColors.SurfaceRaised,
    onSurfaceVariant = OrColors.OnSurfaceMuted,
    surfaceContainerLowest = OrColors.Background,
    surfaceContainerLow = OrColors.Surface,
    surfaceContainer = OrColors.Surface,
    surfaceContainerHigh = OrColors.SurfaceRaised,
    surfaceContainerHighest = OrColors.SurfaceRaised,
    surfaceBright = OrColors.SurfaceRaised,
    surfaceDim = OrColors.Background,
    inverseSurface = OrColors.OnBackground,
    inverseOnSurface = OrColors.Background,
    primary = accent,
    onPrimary = OrColors.OnAccent,
    primaryContainer = OrColors.SurfaceRaised,
    onPrimaryContainer = OrColors.OnBackground,
    inversePrimary = OrColors.OnAccent,
    secondary = OrColors.Info,
    onSecondary = OrColors.OnAccent,
    secondaryContainer = OrColors.SurfaceRaised,
    onSecondaryContainer = OrColors.OnBackground,
    tertiary = OrColors.Warning,
    onTertiary = OrColors.OnAccent,
    // Error *text* stays the Warning colour (red text fails contrast on the dark ground); the
    // red Danger token is for fills only.
    error = OrColors.Warning,
    onError = OrColors.OnAccent,
    errorContainer = OrColors.Danger,
    onErrorContainer = OrColors.OnDanger,
    outline = OrColors.Outline,
    outlineVariant = OrColors.Divider,
    scrim = OrColors.Scrim,
)

/**
 * @param avatarColor the active rider's avatar colour, which becomes the accent ([riderAccent]);
 *   `null` before a rider is chosen.
 * @param themeMode the active rider's theme choice ([dev.digitalducktape.openride.core.data.Profile.themeMode]).
 */
@Composable
fun OpenRideTheme(
    avatarColor: Int? = null,
    themeMode: ThemeMode = ThemeMode.Dark,
    content: @Composable () -> Unit,
) {
    val light = when (themeMode) {
        ThemeMode.Dark -> false
        ThemeMode.Light -> true
        ThemeMode.System -> !isSystemInDarkTheme()
    }
    // Set before anything below reads a colour, so the first frame is already right.
    OrTheme.setRiderPalette(if (light) LightPalette else DarkPalette)
    // A ride screen can hold the dark palette over a light rider's choice: follow what's in force.
    val palette: OrPalette = OrTheme.palette
    // The accent is the active rider's colour, tuned to the palette in force: design-system code
    // reads it from LocalOrAccent, older Material screens as the scheme's primary.
    val accent = remember(avatarColor, palette) { riderAccent(avatarColor, light = palette.isLight) }
    val scheme = remember(accent, palette) { openRideColorScheme(accent, palette.isLight) }
    CompositionLocalProvider(LocalOrAccent provides accent) {
        MaterialTheme(colorScheme = scheme, typography = OpenRideTypography, content = content)
    }
}
