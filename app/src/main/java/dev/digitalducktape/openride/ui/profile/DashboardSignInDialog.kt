package dev.digitalducktape.openride.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import dev.digitalducktape.openride.core.dashboard.DashboardApi
import dev.digitalducktape.openride.core.dashboard.DashboardLogin
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrAccentButton
import dev.digitalducktape.openride.ui.designsystem.component.OrLabel
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Signs the active rider in to the health dashboard with their own dashboard email and password.
 * The password is sent to the dashboard once and never stored on the bike.
 */
@Composable
fun DashboardSignInDialog(
    api: DashboardApi,
    onDismiss: () -> Unit,
    onSignedIn: (DashboardLogin) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = OrColors.Surface,
        shape = OrShapes.Medium,
        title = { OrLabel(text = "Sign in to your dashboard", style = OrType.Title, color = OrColors.OnBackground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                OrTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = "Dashboard email",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                OrTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Dashboard password",
                    error = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    password = true,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                OrSecondaryButton(text = "Cancel", onClick = { if (!busy) onDismiss() })
                OrAccentButton(
                    text = if (busy) "Signing in…" else "Sign in",
                    onClick = {
                        if (busy || email.isBlank() || password.isEmpty()) return@OrAccentButton
                        busy = true
                        error = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { api.signIn(email, password) } }
                            busy = false
                            result.onSuccess(onSignedIn).onFailure { error = it.message ?: "Couldn't sign in" }
                        }
                    },
                )
            }
        },
    )
}
