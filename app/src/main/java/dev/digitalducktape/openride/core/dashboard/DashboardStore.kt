package dev.digitalducktape.openride.core.dashboard

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One rider's dashboard login. Signed out when [refreshToken] is null. */
data class DashboardLogin(
    val email: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMs: Long = 0L,
) {
    val signedIn: Boolean get() = refreshToken != null
}

/** Where each rider's dashboard login and auto-upload choice are kept; every rider has their own. */
interface DashboardStore {
    val changes: StateFlow<Int>
    fun login(profileId: Long): DashboardLogin
    fun setLogin(profileId: Long, login: DashboardLogin?)
    fun autoUpload(profileId: Long): Boolean
    fun setAutoUpload(profileId: Long, on: Boolean)
    /** Whether the ride that started at [rideStartMs] has already reached the dashboard. */
    fun isSent(profileId: Long, rideStartMs: Long): Boolean
    fun markSent(profileId: Long, rideStartMs: Long)
}

class InMemoryDashboardStore : DashboardStore {
    private val logins = mutableMapOf<Long, DashboardLogin>()
    private val autos = mutableMapOf<Long, Boolean>()
    private val sent = mutableSetOf<String>()
    private val state = MutableStateFlow(0)
    override val changes: StateFlow<Int> = state.asStateFlow()
    override fun login(profileId: Long) = logins[profileId] ?: DashboardLogin()
    override fun setLogin(profileId: Long, login: DashboardLogin?) {
        if (login == null) logins.remove(profileId) else logins[profileId] = login
        state.value++
    }
    override fun autoUpload(profileId: Long) = autos[profileId] ?: false
    override fun setAutoUpload(profileId: Long, on: Boolean) {
        autos[profileId] = on
        state.value++
    }
    override fun isSent(profileId: Long, rideStartMs: Long) = "$profileId-$rideStartMs" in sent
    override fun markSent(profileId: Long, rideStartMs: Long) {
        sent += "$profileId-$rideStartMs"
    }
}

class SharedPrefsDashboardStore(context: Context) : DashboardStore {
    private val prefs = context.applicationContext.getSharedPreferences("dashboard", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(0)
    override val changes: StateFlow<Int> = state.asStateFlow()

    override fun login(profileId: Long) = DashboardLogin(
        email = prefs.getString("email_$profileId", null),
        accessToken = prefs.getString("access_$profileId", null),
        refreshToken = prefs.getString("refresh_$profileId", null),
        expiresAtMs = prefs.getLong("expires_$profileId", 0L),
    )

    override fun setLogin(profileId: Long, login: DashboardLogin?) {
        prefs.edit().apply {
            if (login == null) {
                remove("email_$profileId"); remove("access_$profileId"); remove("refresh_$profileId"); remove("expires_$profileId")
            } else {
                putString("email_$profileId", login.email)
                putString("access_$profileId", login.accessToken)
                putString("refresh_$profileId", login.refreshToken)
                putLong("expires_$profileId", login.expiresAtMs)
            }
        }.apply()
        state.value++
    }

    override fun autoUpload(profileId: Long) = prefs.getBoolean("auto_$profileId", false)

    override fun setAutoUpload(profileId: Long, on: Boolean) {
        prefs.edit().putBoolean("auto_$profileId", on).apply()
        state.value++
    }

    override fun isSent(profileId: Long, rideStartMs: Long) = prefs.getBoolean("sent_${profileId}_$rideStartMs", false)

    override fun markSent(profileId: Long, rideStartMs: Long) {
        prefs.edit().putBoolean("sent_${profileId}_$rideStartMs", true).apply()
    }
}
