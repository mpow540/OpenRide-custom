package dev.digitalducktape.openride.core.search

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The optional YouTube Data API key that search falls back to. One per bike (it belongs to the
 * household's Google account, not a rider). Kept only on this device.
 */
interface SearchKeySettings {
    val apiKey: StateFlow<String?>
    fun set(key: String?)
}

class SharedPrefsSearchKeySettings(context: Context) : SearchKeySettings {
    private val prefs = context.applicationContext.getSharedPreferences("youtube_search", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(prefs.getString(KEY, null)?.ifBlank { null })
    override val apiKey: StateFlow<String?> = state.asStateFlow()

    override fun set(key: String?) {
        val value = key?.trim()?.ifEmpty { null }
        prefs.edit().apply { if (value == null) remove(KEY) else putString(KEY, value) }.apply()
        state.value = value
    }

    private companion object {
        const val KEY = "api_key"
    }
}
