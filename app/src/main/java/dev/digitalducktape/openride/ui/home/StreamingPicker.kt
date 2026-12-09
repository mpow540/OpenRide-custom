package dev.digitalducktape.openride.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrLabel
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton

/** The streaming apps installed on the bike; choosing one opens it while the ride keeps recording. */
@Composable
fun StreamingPicker(apps: List<StreamingApp>, onDismiss: () -> Unit, onPick: (StreamingApp) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OrColors.Surface,
        shape = OrShapes.Medium,
        title = { OrLabel(text = "Your streaming services", style = OrType.Title, color = OrColors.OnBackground) },
        text = {
            if (apps.isEmpty()) {
                Text(
                    text = "No streaming apps are installed on this bike yet. Install one with OpenPelo.",
                    style = OrType.Body,
                    color = OrColors.OnSurfaceMuted,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                    apps.forEach { app ->
                        OrSecondaryButton(text = app.label, onClick = { onPick(app) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { OrSecondaryButton(text = "Cancel", onClick = onDismiss) },
    )
}
