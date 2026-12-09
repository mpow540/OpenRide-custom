package dev.digitalducktape.openride.ui.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.digitalducktape.openride.ui.designsystem.ComponentPreview
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrIcons
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSize
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.theme.OpenRideTheme

/**
 * A screen's one primary action: an [OrSize.PrimaryAction]-tall accent button (Start ride, Enter
 * Games). Use at most one per screen.
 */
@Composable
fun OrPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = OrShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = OrColors.Accent,
            contentColor = OrColors.OnAccent,
            disabledContainerColor = OrColors.SurfaceRaised,
            disabledContentColor = OrColors.OnSurfaceMuted,
        ),
        contentPadding = PaddingValues(horizontal = OrSpacing.lg),
        modifier = modifier.heightIn(min = OrSize.PrimaryAction),
    ) {
        ButtonContent(text, icon, OrType.ButtonLarge, OrSize.IconInline)
    }
}

/** A filled accent button, for a tile's own action. */
@Composable
fun OrAccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = OrShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = OrColors.Accent,
            contentColor = OrColors.OnAccent,
            disabledContainerColor = OrColors.SurfaceRaised,
            disabledContentColor = OrColors.OnSurfaceMuted,
        ),
        contentPadding = PaddingValues(horizontal = OrSpacing.lg),
        modifier = modifier.heightIn(min = OrSize.Button),
    ) {
        ButtonContent(text, icon, OrType.Button, OrSize.IconInline)
    }
}

/** An outlined secondary action. */
@Composable
fun OrSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    /** A picture icon (a drawable resource) shown before the text, drawn in its own colours. */
    pictureIcon: Int? = null,
) {
    // A filled grey pill, as on the stock bike software, rather than an outline.
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = OrShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = OrColors.SurfaceRaised,
            contentColor = OrColors.OnBackground,
            disabledContainerColor = OrColors.Surface,
            disabledContentColor = OrColors.OnSurfaceMuted,
        ),
        contentPadding = PaddingValues(horizontal = OrSpacing.lg),
        modifier = modifier.heightIn(min = OrSize.Button),
    ) {
        if (pictureIcon != null) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(pictureIcon),
                contentDescription = null,
                modifier = Modifier.size(OrSize.IconInline + OrSpacing.xs).padding(end = OrSpacing.xs),
            )
            Spacer(Modifier.width(OrSpacing.xs))
        }
        ButtonContent(text, icon, OrType.Button, OrSize.IconInline)
    }
}

/** A stop or destructive action (End ride, Restore): a red fill with white text. */
@Composable
fun OrDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = OrShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = OrColors.Danger,
            contentColor = OrColors.OnDanger,
            disabledContainerColor = OrColors.SurfaceRaised,
            disabledContentColor = OrColors.OnSurfaceMuted,
        ),
        contentPadding = PaddingValues(horizontal = OrSpacing.lg),
        modifier = modifier.heightIn(min = OrSize.Button),
    ) {
        ButtonContent(text, null, OrType.Button, OrSize.IconInline)
    }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?, style: TextStyle, iconSize: Dp) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
        OrLabel(text, style = style, modifier = Modifier.padding(start = OrSpacing.sm))
    } else {
        OrLabel(text, style = style)
    }
}

@ComponentPreview
@Composable
private fun OrButtonsPreview() {
    OpenRideTheme {
        Column(Modifier.padding(OrSpacing.lg), verticalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
            OrPrimaryButton("Start ride", onClick = {})
            OrAccentButton("Enter Games", onClick = {})
            OrSecondaryButton("Set goal", onClick = {}, icon = OrIcons.Add)
            OrDangerButton("End ride", onClick = {})
        }
    }
}
