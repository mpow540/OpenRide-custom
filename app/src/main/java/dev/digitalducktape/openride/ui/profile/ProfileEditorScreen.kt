package dev.digitalducktape.openride.ui.profile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.digitalducktape.openride.core.files.OpenRideFileProvider
import dev.digitalducktape.openride.core.profile.AvatarPhotoStore
import dev.digitalducktape.openride.ui.common.ProfileAvatar
import dev.digitalducktape.openride.ui.designsystem.BikePreview
import dev.digitalducktape.openride.ui.designsystem.LocalOrAccent
import dev.digitalducktape.openride.ui.designsystem.OrTheme
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrConfirmDialog
import dev.digitalducktape.openride.ui.designsystem.component.OrEyebrow
import dev.digitalducktape.openride.ui.designsystem.component.OrPrimaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrSwatch
import dev.digitalducktape.openride.ui.designsystem.component.OrTextField
import dev.digitalducktape.openride.ui.designsystem.component.OrTile
import dev.digitalducktape.openride.ui.designsystem.component.OrTopBar
import dev.digitalducktape.openride.ui.designsystem.riderAccent
import dev.digitalducktape.openride.ui.theme.OpenRideTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The profile form connected to its [ProfileEditorViewModel] (the Route half of the Route/Screen
 * split), shared by "Add rider" and "Edit profile" via the view model's two modes. It owns what
 * the stateless [ProfileEditorScreen] can't: the camera and its permission, and saving.
 *
 * The avatar photo comes from the tablet's built-in camera (TakePicture into a FileProvider'd
 * cache file), which [AvatarPhotoStore.importCapture] then center-crops for the circular avatar.
 * The app declares CAMERA for the mini-games head tracker, and Android refuses
 * ACTION_IMAGE_CAPTURE from an app that declares CAMERA without holding it, so the photo button
 * asks for the permission first when needed.
 */
@Composable
fun ProfileEditorRoute(
    viewModel: ProfileEditorViewModel,
    avatarPhotoStore: AvatarPhotoStore,
    title: String,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** The FTP test ride has started: show the ride. */
    onFtpTestStarted: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showFtpTestIntro by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var cameraError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.loadForEdit() }
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onSaved()
    }

    // One capture target per screen visit; the camera app writes the raw photo here and
    // importCapture deletes it once the cropped avatar is stored.
    val captureFile = remember {
        File(context.cacheDir, "avatar_capture/capture_${System.currentTimeMillis()}.jpg")
            .also { it.parentFile?.mkdirs() }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (!success) return@rememberLauncherForActivityResult
        scope.launch {
            val storedPath = withContext(Dispatchers.IO) { avatarPhotoStore.importCapture(captureFile) }
            if (storedPath != null) {
                cameraError = null
                viewModel.onPhotoCaptured(storedPath)
            } else {
                cameraError = "Couldn't read the photo from the camera"
            }
        }
    }

    fun launchCamera() {
        try {
            takePicture.launch(OpenRideFileProvider.uriFor(context, captureFile))
        } catch (_: ActivityNotFoundException) {
            cameraError = "No camera app available on this tablet"
        } catch (_: SecurityException) {
            cameraError = "RogueRide needs camera access to take a photo"
        }
    }
    val requestCameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else cameraError = "RogueRide needs camera access to take a photo"
    }

    ProfileEditorScreen(
        uiState = uiState,
        title = title,
        cameraError = cameraError,
        onNameChange = viewModel::onNameChange,
        onWeightChange = viewModel::onWeightChange,
        onFtpChange = viewModel::onFtpChange,
        onTakePhoto = {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) launchCamera() else requestCameraPermission.launch(Manifest.permission.CAMERA)
        },
        onRemovePhoto = viewModel::onPhotoRemoved,
        onColorSelected = viewModel::onAvatarColorChange,
        onEmojiSelected = viewModel::onAvatarEmojiChange,
        onSave = { scope.launch { viewModel.save() } },
        onCancel = onCancel,
        onTakeFtpTest = { showFtpTestIntro = true },
        modifier = modifier,
    )

    if (showFtpTestIntro) {
        OrConfirmDialog(
            title = "Take the 20-minute FTP test?",
            text = FTP_TEST_INTRO,
            confirmText = "Start test",
            destructive = false,
            onConfirm = {
                showFtpTestIntro = false
                if (viewModel.startFtpTest()) onFtpTestStarted()
            },
            onDismiss = { showFtpTestIntro = false },
        )
    }
}

/** What the FTP test asks of the rider, before it starts. */
internal const val FTP_TEST_INTRO =
    "About 35 minutes: a 10-minute easy warm-up, then 20 minutes at the hardest steady effort you " +
        "can hold, then a 5-minute cool-down. The screen coaches you through each part. Your FTP is " +
        "95% of your 20-minute average power, and you can save it to your profile at the end."

/**
 * The profile form (PRD P0-3), stateless: one page that never scrolls, for the bike's 1280 × 672
 * dp window. The avatar (photo, colour, icon) in a tile on the left, name, weight and FTP in a
 * tile on the right.
 *
 * Save and Cancel live in the top bar, not under the fields: the tablet's on-screen keyboard
 * covers the lower half of the screen, so actions below the inputs would be hidden while typing.
 *
 * The page previews the rider's own colour: the accent (Save, the focused field) follows the
 * avatar colour being picked, as it will across the app once this rider is active.
 */
@Composable
fun ProfileEditorScreen(
    uiState: ProfileEditorUiState,
    title: String,
    cameraError: String?,
    onNameChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onFtpChange: (String) -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onColorSelected: (Int) -> Unit,
    onEmojiSelected: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onTakeFtpTest: () -> Unit = {},
) {
    CompositionLocalProvider(LocalOrAccent provides riderAccent(uiState.avatarColor, light = OrTheme.palette.isLight)) {
        Column(modifier = modifier.fillMaxSize().background(OrColors.Background)) {
            OrTopBar(
                title = title,
                actions = {
                    OrSecondaryButton(text = "Cancel", onClick = onCancel)
                    OrPrimaryButton(text = "Save", onClick = onSave)
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, top = OrSpacing.sm, bottom = OrSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
            ) {
                AvatarTile(
                    uiState = uiState,
                    cameraError = cameraError,
                    onTakePhoto = onTakePhoto,
                    onRemovePhoto = onRemovePhoto,
                    onColorSelected = onColorSelected,
                    onEmojiSelected = onEmojiSelected,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                OrTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                ) {
                    OrEyebrow(text = "Rider", modifier = Modifier.padding(bottom = OrSpacing.md))
                    OrTextField(
                        value = uiState.name,
                        onValueChange = onNameChange,
                        label = "Name",
                        error = uiState.nameError,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OrTextField(
                        value = uiState.weightInput,
                        onValueChange = onWeightChange,
                        label = "Weight (${uiState.units.weightUnit}) — optional",
                        error = uiState.weightError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().padding(top = OrSpacing.sm),
                    )
                    OrTextField(
                        value = uiState.ftpInput,
                        onValueChange = onFtpChange,
                        label = "FTP (watts) — optional",
                        error = uiState.ftpError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().padding(top = OrSpacing.sm),
                    )
                    Text(
                        text = "Weight sharpens calorie estimates; FTP sets your power zones. " +
                            "Without an FTP, the FTP bar doesn't show on your ride HUD.",
                        style = OrType.Caption,
                        color = OrColors.OnSurfaceMuted,
                        modifier = Modifier.padding(top = OrSpacing.sm),
                    )
                    FtpBarPreview(ftpInput = uiState.ftpInput, modifier = Modifier.padding(top = OrSpacing.md))
                    if (uiState.ftpTestOffered) {
                        FtpTestOffer(
                            rideUnderway = uiState.rideUnderway,
                            onTakeTest = onTakeFtpTest,
                            modifier = Modifier.padding(top = OrSpacing.md),
                        )
                    }
                }
            }
        }
    }
}

/** Don't know your FTP? The guided 20-minute test, offered beside the FTP field. */
@Composable
private fun FtpTestOffer(rideUnderway: Boolean, onTakeTest: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
    ) {
        Text(
            text = if (rideUnderway) "Finish your current ride to take the FTP test." else "Don't know your FTP? Take the 20-minute test.",
            style = OrType.Caption,
            color = OrColors.OnSurfaceMuted,
            modifier = Modifier.weight(1f),
        )
        OrSecondaryButton(text = "Take FTP test", onClick = onTakeTest, enabled = !rideUnderway)
    }
}

/**
 * What the FTP bar on the ride HUD looks like: the zone and % of FTP over the zone bar, drawn at
 * three quarters of the FTP typed in (or of 200 W before one is). Dimmed until there is an FTP,
 * since without one the bar doesn't show on the ride.
 */
@Composable
private fun FtpBarPreview(ftpInput: String, modifier: Modifier = Modifier) {
    val ftp = ftpInput.toIntOrNull()?.takeIf { it > 0 }
    val shownFtp = ftp ?: 200
    val watts = shownFtp * 3 / 4
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (ftp != null) 1f else 0.45f)
            .clip(OrShapes.Small)
            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = OrSpacing.md, vertical = OrSpacing.sm),
    ) {
        Row {
            Text(text = "ZONE 3", style = OrType.Eyebrow, color = androidx.compose.ui.graphics.Color.White)
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            Text(text = "75% FTP", style = OrType.Eyebrow, color = androidx.compose.ui.graphics.Color.White)
        }
        dev.digitalducktape.openride.ui.ride.ZoneBar(
            watts = watts,
            ftp = shownFtp,
            showThresholds = false,
            modifier = Modifier.padding(top = OrSpacing.xs, bottom = OrSpacing.xs),
        )
        Text(
            text = if (ftp != null) "Your ride HUD's FTP bar" else "Add your FTP to see this bar on your rides",
            style = OrType.Caption,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f),
        )
    }
}

@Composable
private fun AvatarTile(
    uiState: ProfileEditorUiState,
    cameraError: String?,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onColorSelected: (Int) -> Unit,
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OrTile(modifier = modifier) {
        OrEyebrow(text = "Avatar")
        Row(
            modifier = Modifier.padding(top = OrSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
        ) {
            ProfileAvatar(
                photoPath = uiState.avatarPhotoPath,
                color = Color(uiState.avatarColor),
                emoji = dev.digitalducktape.openride.ui.common.initialOf(uiState.name),
                size = 120.dp,
                emojiSize = 48.sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                OrSecondaryButton(
                    text = ProfileEditorLabels.photoAction(hasPhoto = uiState.avatarPhotoPath != null),
                    onClick = onTakePhoto,
                )
                if (uiState.avatarPhotoPath != null) {
                    OrSecondaryButton(text = "Remove photo", onClick = onRemovePhoto)
                }
            }
        }
        // Always reserves its line, so an error appearing doesn't push the pickers down.
        Text(
            text = cameraError ?: "",
            style = OrType.Caption,
            color = OrColors.Warning,
            modifier = Modifier.padding(top = OrSpacing.sm),
        )

        OrEyebrow(text = "Color", modifier = Modifier.padding(top = OrSpacing.md))
        Row(
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm + OrSpacing.xs),
            modifier = Modifier.padding(top = OrSpacing.sm),
        ) {
            AvatarOptions.colors.forEachIndexed { index, colorInt ->
                OrSwatch(
                    selected = uiState.avatarColor == colorInt,
                    color = Color(colorInt),
                    onClick = { onColorSelected(colorInt) },
                    contentDescription = ProfileEditorLabels.colorDescription(index, AvatarOptions.colors.size),
                )
            }
        }
    }
}

@BikePreview
@Composable
private fun ProfileEditorScreenPreview() {
    OpenRideTheme {
        ProfileEditorScreen(
            uiState = ProfileEditorUiState(
                name = "Sam",
                avatarColor = AvatarOptions.colors[1],
                weightInput = "185",
                ftpInput = "0",
                ftpError = "Enter an FTP in watts greater than 0",
            ),
            title = "Edit profile",
            cameraError = null,
            onNameChange = {},
            onWeightChange = {},
            onFtpChange = {},
            onTakePhoto = {},
            onRemovePhoto = {},
            onColorSelected = {},
            onEmojiSelected = {},
            onSave = {},
            onCancel = {},
        )
    }
}
