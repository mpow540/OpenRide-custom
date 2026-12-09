package dev.digitalducktape.openride.ui.profile

/**
 * Predefined avatar building blocks offered on profile creation (PRD P0-3: "name + avatar").
 * Kept as plain ARGB ints / strings (no `androidx.compose.ui.graphics.Color`) so the
 * create-profile view model stays testable with plain JUnit — the create screen converts
 * [colors] to `Color` at render time.
 */
object AvatarOptions {
    val colors: List<Int> = dev.digitalducktape.openride.ui.designsystem.RiderColors.all

    val emojis: List<String> = listOf("🚴", "🔥", "⚡", "💪", "🚵", "🏆", "❤️", "⭐")

    val defaultColor: Int = colors.first()
    val defaultEmoji: String = emojis.first()
}
