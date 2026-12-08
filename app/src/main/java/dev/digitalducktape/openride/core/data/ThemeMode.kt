package dev.digitalducktape.openride.core.data

/**
 * A rider's choice of app theme, saved on their [Profile]. [System] follows the tablet's own
 * dark-theme setting; on a bike whose launcher hides that setting it stays on whatever the
 * system reports (normally light).
 */
enum class ThemeMode(val stored: String, val label: String) {
    Dark("DARK", "Dark"),
    Light("LIGHT", "Light"),
    System("SYSTEM", "System"),
    ;

    companion object {
        /** Unknown or missing values fall back to [Dark], the app's default look. */
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.stored == value } ?: Dark
    }
}
