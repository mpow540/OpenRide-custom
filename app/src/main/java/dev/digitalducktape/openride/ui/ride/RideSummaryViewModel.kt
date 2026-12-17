package dev.digitalducktape.openride.ui.ride

import androidx.lifecycle.ViewModel
import dev.digitalducktape.openride.core.data.ProfileRepository
import dev.digitalducktape.openride.core.data.Ride
import dev.digitalducktape.openride.core.data.RideRepository
import dev.digitalducktape.openride.core.data.RideSample
import dev.digitalducktape.openride.core.export.CsvExporter
import dev.digitalducktape.openride.core.export.TcxExporter
import dev.digitalducktape.openride.core.ride.FtpEstimator
import dev.digitalducktape.openride.core.ride.FtpTest
import dev.digitalducktape.openride.core.ride.RideGoal
import dev.digitalducktape.openride.core.ride.RideSessionManager
import dev.digitalducktape.openride.core.ride.RideSessionState
import dev.digitalducktape.openride.core.telemetry.DeletedRideType
import dev.digitalducktape.openride.core.telemetry.ExportFormat
import dev.digitalducktape.openride.core.telemetry.NoOpTelemetry
import dev.digitalducktape.openride.core.telemetry.RideDeleted
import dev.digitalducktape.openride.core.telemetry.RideExport
import dev.digitalducktape.openride.core.telemetry.Telemetry
import dev.digitalducktape.openride.core.telemetry.trackSafely
import dev.digitalducktape.openride.games.session.GameLabels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Post-ride summary (PRD P0-5), reused unmodified as history's detail view (T8): loads a
 * ride's aggregates *and* its full per-second sample series by [rideId] from Room, rather
 * than being handed the just-stopped [Ride] directly, so a fresh-off-the-bike ride and an
 * older ride tapped from history go through the exact same code path.
 *
 * Also surfaces an FTP suggestion (PRD P1-3): once the ride is at least 20 minutes long,
 * [FtpEstimator] proposes 95% of the ride's best 20-minute average power as an FTP update for
 * the rider who logged it, applied via [applySuggestedFtp].
 */
class RideSummaryViewModel(
    private val rideRepository: RideRepository,
    private val profileRepository: ProfileRepository,
    private val rideSessionManager: RideSessionManager,
    private val rideId: Long,
    private val telemetry: Telemetry = NoOpTelemetry,
    private val dashboardUploader: dev.digitalducktape.openride.core.dashboard.DashboardUploader? = null,
    private val dashboardStore: dev.digitalducktape.openride.core.dashboard.DashboardStore? = null,
) : ViewModel() {
    private val _dashboard = MutableStateFlow(DashboardSend.Idle)
    val dashboard: StateFlow<DashboardSend> = _dashboard.asStateFlow()
    private val _dashboardNote = MutableStateFlow<String?>(null)
    val dashboardNote: StateFlow<String?> = _dashboardNote.asStateFlow()

    /** Whether the rider needs to sign in before this ride can be sent. */
    suspend fun needsDashboardSignIn(): Boolean {
        val profile = _ride.value?.let { profileRepository.getProfile(it.profileId) } ?: return false
        return dashboardStore?.login(profile.id)?.signedIn != true
    }

    /** Sends this ride to the rider's dashboard. Sending again just updates it. */
    suspend fun sendToDashboard(automatic: Boolean = false): dev.digitalducktape.openride.core.dashboard.UploadResult {
        val ride = _ride.value ?: return dev.digitalducktape.openride.core.dashboard.UploadResult.Failed("No ride")
        val uploader = dashboardUploader ?: return dev.digitalducktape.openride.core.dashboard.UploadResult.NotSignedIn
        val profile = profileRepository.getProfile(ride.profileId)
            ?: return dev.digitalducktape.openride.core.dashboard.UploadResult.Failed("No rider")
        _dashboard.value = DashboardSend.Sending
        val result = uploader.upload(profile, ride, _samples.value)
        _dashboard.value = if (result is dev.digitalducktape.openride.core.dashboard.UploadResult.Sent) DashboardSend.Sent else DashboardSend.Idle
        _dashboardNote.value = when (result) {
            is dev.digitalducktape.openride.core.dashboard.UploadResult.Sent ->
                if (automatic) AUTO_SENT_NOTE else "Sent to your dashboard"
            is dev.digitalducktape.openride.core.dashboard.UploadResult.Failed -> "Not sent: ${result.message}"
            is dev.digitalducktape.openride.core.dashboard.UploadResult.NotSignedIn -> "Sign in to your dashboard to send this ride"
        }
        return result
    }

    fun saveDashboardLogin(login: dev.digitalducktape.openride.core.dashboard.DashboardLogin) {
        _ride.value?.let { dashboardStore?.setLogin(it.profileId, login) }
        _dashboardNote.value = "Signed in to your dashboard as ${login.email.orEmpty()}"
    }

    /**
     * Shows a ride that already reached the dashboard as sent, and sends a ride that has just
     * ended straight away when the rider has auto-upload on, so the button says so before Save.
     */
    private suspend fun syncDashboard(justFinished: Boolean) {
        val ride = _ride.value ?: return
        val store = dashboardStore ?: return
        if (store.isSent(ride.profileId, ride.startEpochMs)) {
            _dashboard.value = DashboardSend.Sent
            _autoUploaded.value = store.autoUpload(ride.profileId)
            return
        }
        if (justFinished && store.autoUpload(ride.profileId) && store.login(ride.profileId).signedIn) {
            _autoUploaded.value = true
            sendToDashboard(automatic = true)
        }
    }

    private val _autoUploaded = MutableStateFlow(false)
    /** `true` when auto-upload is what sends (or sent) this ride, so the button reads as automatic. */
    val autoUploaded: StateFlow<Boolean> = _autoUploaded.asStateFlow()

    /** Save: the ride is already kept (and, with auto-upload on, already sent when it loaded). */
    suspend fun save() {
        dismiss()
    }

    private val _ride = MutableStateFlow<Ride?>(null)
    val ride: StateFlow<Ride?> = _ride.asStateFlow()

    private val _samples = MutableStateFlow<List<RideSample>>(emptyList())
    val samples: StateFlow<List<RideSample>> = _samples.asStateFlow()

    private val _gameResults = MutableStateFlow<List<GameLabels.ResultRow>>(emptyList())
    /** A game session's segment results (#35), ready to show; empty for any other ride. */
    val gameResults: StateFlow<List<GameLabels.ResultRow>> = _gameResults.asStateFlow()

    private val _gameBadge = MutableStateFlow<String?>(null)
    /** "Demo · 20 min" for a game ride, else null. */
    val gameBadge: StateFlow<String?> = _gameBadge.asStateFlow()

    private val _suggestedFtp = MutableStateFlow<Int?>(null)
    /** Suggested FTP in watts, or `null` if the ride is shorter than 20 minutes. */
    val suggestedFtp: StateFlow<Int?> = _suggestedFtp.asStateFlow()

    private val _ftpApplied = MutableStateFlow(false)
    /** `true` once [applySuggestedFtp] has successfully updated the rider's profile. */
    val ftpApplied: StateFlow<Boolean> = _ftpApplied.asStateFlow()

    private val _ftpTest = MutableStateFlow<FtpTestSummary?>(null)
    /** The guided FTP test's result when this is the test ride just finished, else `null`. */
    val ftpTest: StateFlow<FtpTestSummary?> = _ftpTest.asStateFlow()

    suspend fun load() {
        val justFinished = (rideSessionManager.state.value as? RideSessionState.Finished)?.ride?.id == rideId
        _ride.value = rideRepository.getRide(rideId)
        _samples.value = rideRepository.getSamples(rideId)
        _gameBadge.value = GameLabels.planBadge(_ride.value?.gamePlan)
        _gameResults.value = GameLabels.resultRows(rideRepository.getGameResults(rideId))
        // The goal outlives stop() until the summary is dismissed, so a just-finished test ride
        // still reads as one here. Its FTP comes from the fixed 20-minute effort, not the best
        // 20 minutes; a test ended before the effort was over offers no FTP.
        if (justFinished && rideSessionManager.goal.value == RideGoal.FtpTest) {
            val average = FtpTest.effortAveragePower(_samples.value)
            _ftpTest.value = FtpTestSummary(effortAvgWatts = average, ftp = average?.let(FtpTest::ftpFromAverage))
            _suggestedFtp.value = _ftpTest.value?.ftp
        } else {
            _suggestedFtp.value = FtpEstimator.estimateFtp(_samples.value)
        }
        syncDashboard(justFinished)
    }

    /**
     * Applies [suggestedFtp] to the profile that logged this ride. No-op if the ride hasn't
     * loaded, there's no suggestion (ride under 20 minutes), or the profile has since been
     * deleted.
     */
    suspend fun applySuggestedFtp() {
        val ride = _ride.value ?: return
        val ftp = _suggestedFtp.value ?: return
        val profile = profileRepository.getProfile(ride.profileId) ?: return
        profileRepository.updateProfile(profile.copy(ftp = ftp))
        _ftpApplied.value = true
    }

    /**
     * TCX export (PRD P1-1) for the loaded ride, or `null` before [load] has populated
     * [ride]/[samples]. Pure/synchronous — the data is already in memory once loaded, so this
     * needs no suspend round-trip; the UI layer writes it to a file and shares it (see
     * [dev.digitalducktape.openride.ui.common.ExportShare]).
     */
    fun tcxContent(): String? = _ride.value?.let { r -> TcxExporter.export(r, _samples.value) }
        ?.also { telemetry.trackSafely { RideExport(ExportFormat.TCX) } }

    /** Per-second sample CSV (bonus alongside PRD P1-2's history CSV) for the loaded ride. */
    fun sampleCsvContent(): String? = _ride.value?.let { CsvExporter.exportRideSamples(_samples.value) }
        ?.also { telemetry.trackSafely { RideExport(ExportFormat.CSV_RIDE) } }

    /**
     * Deletes this ride from history for good (#84), then leaves the session as [dismiss] does,
     * so a ride deleted straight off the bike doesn't linger as the finished session.
     */
    suspend fun deleteRide() {
        // The type is read before the ride goes. Imported rides (#83) carry no marker on Ride,
        // so they report as just_ride here; see the task report.
        val type = _ride.value?.let { r ->
            when {
                r.gamePlan != null -> DeletedRideType.GAMES
                r.videoId != null -> DeletedRideType.CLASS
                else -> DeletedRideType.JUST_RIDE
            }
        }
        rideRepository.deleteRide(rideId)
        type?.let { telemetry.trackSafely { RideDeleted(it) } }
        _ride.value = null
        _samples.value = emptyList()
        rideSessionManager.reset()
    }

    /**
     * Returns to [dev.digitalducktape.openride.core.ride.RideSessionState.Idle] if it was
     * sitting in [dev.digitalducktape.openride.core.ride.RideSessionState.Finished] (the
     * just-stopped-this-ride path) — a no-op otherwise (e.g. viewing an older ride from
     * history), since [RideSessionManager.reset] only acts on `Finished`.
     */
    fun dismiss() {
        rideSessionManager.reset()
    }

    companion object {
        const val AUTO_SENT_NOTE = "Backed up to your dashboard automatically"
    }
}
