package dev.digitalducktape.openride.ui.profile

import androidx.lifecycle.ViewModel
import dev.digitalducktape.openride.core.data.Profile
import dev.digitalducktape.openride.core.data.ProfileRepository
import dev.digitalducktape.openride.core.profile.ActiveProfileHolder
import dev.digitalducktape.openride.core.telemetry.Consent
import dev.digitalducktape.openride.core.telemetry.ConsentSource
import dev.digitalducktape.openride.core.telemetry.Telemetry
import dev.digitalducktape.openride.core.telemetry.TelemetryConsentStore
import dev.digitalducktape.openride.core.telemetry.TelemetryEnabled
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Launch destination (PRD P0-3/P0-8): grid of existing riders plus "Add rider." Selecting a
 * profile scopes the rest of the session to it via [ActiveProfileHolder].
 */
class ProfileSelectViewModel(
    private val profileRepository: ProfileRepository,
    private val activeProfileHolder: ActiveProfileHolder,
    private val telemetry: Telemetry,
    private val consentStore: TelemetryConsentStore,
) : ViewModel() {
    /** Exposed directly (no `stateIn`) — collected lifecycle-aware from the screen. */
    val profiles: Flow<List<Profile>> = profileRepository.observeProfiles()

    init {
        // RogueRide never asks the usage-metrics question (#85 upstream): it stays off.
        if (consentStore.consent.value == Consent.Unasked) consentStore.set(Consent.Declined)
    }

    private val _showConsentPrompt = MutableStateFlow(false)

    /** Always false in RogueRide: the usage-data question is never asked. */
    val showConsentPrompt: StateFlow<Boolean> = _showConsentPrompt.asStateFlow()

    /** Share: consent is stored first, so the event announcing it is actually sent. */
    fun onConsentShare() {
        consentStore.set(Consent.Granted)
        telemetry.track(TelemetryEnabled(ConsentSource.FIRST_RUN))
        _showConsentPrompt.value = false
    }

    /** No thanks, and dismissing the prompt: stored as Declined so it never asks again. */
    fun onConsentDecline() {
        consentStore.set(Consent.Declined)
        _showConsentPrompt.value = false
    }

    fun selectProfile(profileId: Long) {
        activeProfileHolder.setActiveProfile(profileId)
    }

    /**
     * At app start, a bike with a single rider goes straight to Home: there's no one to choose.
     * Only once per process, so Switch rider still shows the screen. True when it picked one.
     */
    fun autoPickSingleRider(profiles: List<Profile>): Boolean {
        if (autoPickTried) return false
        autoPickTried = true
        val only = profiles.singleOrNull() ?: return false
        selectProfile(only.id)
        return true
    }

    companion object {
        @Volatile private var autoPickTried = false
    }
}
