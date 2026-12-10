package dev.digitalducktape.openride.core.dashboard

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/** The health dashboard's Supabase project: sign in with the rider's dashboard login, upload rides. */
interface DashboardApi {
    /** @throws IOException with a plain message when the email or password is wrong or the network fails. */
    fun signIn(email: String, password: String): DashboardLogin
    fun refresh(login: DashboardLogin): DashboardLogin
    fun uploadRide(accessToken: String, ride: JSONObject)
}

class SupabaseDashboardApi(
    private val baseUrl: String = DashboardConfig.URL,
    private val apiKey: String = DashboardConfig.PUBLISHABLE_KEY,
    private val now: () -> Long = System::currentTimeMillis,
) : DashboardApi {

    override fun signIn(email: String, password: String): DashboardLogin {
        val body = JSONObject().put("email", email).put("password", password)
        val json = JSONObject(request("$baseUrl/auth/v1/token?grant_type=password", body.toString(), null, wrongLogin = true))
        return parseSession(json, email)
    }

    override fun refresh(login: DashboardLogin): DashboardLogin {
        val body = JSONObject().put("refresh_token", login.refreshToken)
        val json = JSONObject(request("$baseUrl/auth/v1/token?grant_type=refresh_token", body.toString(), null))
        return parseSession(json, login.email)
    }

    override fun uploadRide(accessToken: String, ride: JSONObject) {
        request(
            "$baseUrl/rest/v1/bike_rides?on_conflict=user_id,external_id",
            JSONArray().put(ride).toString(),
            accessToken,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
    }

    private fun parseSession(json: JSONObject, email: String?) = DashboardLogin(
        email = email,
        accessToken = json.getString("access_token"),
        refreshToken = json.getString("refresh_token"),
        expiresAtMs = now() + json.optLong("expires_in", 3600L) * 1000L,
    )

    private fun request(
        url: String,
        body: String,
        bearer: String?,
        wrongLogin: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("apikey", apiKey)
            c.setRequestProperty("Authorization", "Bearer ${bearer ?: apiKey}")
            c.setRequestProperty("Content-Type", "application/json")
            extraHeaders.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            if (code in 200..299) return c.inputStream.bufferedReader().use { it.readText() }
            if (wrongLogin && (code == 400 || code == 401)) throw IOException("That email or password didn't work")
            throw IOException(
                when (code) {
                    401 -> "Your dashboard sign-in has run out. Sign in again in Settings"
                    403 -> "The dashboard turned the ride away (403). Check its bike_rides permissions"
                    else -> "Dashboard answered $code"
                },
            )
        } finally {
            c.disconnect()
        }
    }
}

object DashboardConfig {
    const val URL = "https://ygthfmdmooxdkydpxsyd.supabase.co"
    // A publishable key: safe to ship, access is limited by each rider's login and row security.
    const val PUBLISHABLE_KEY = "sb_publishable_c-SKKN46dFsoVvXGM4BMZw_Wlz4bVZI"
}
