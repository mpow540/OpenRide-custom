package dev.digitalducktape.openride.ui.designsystem

/**
 * The three rider colours a rider picks from (teal, gold, pink, from the Rogue Riders banner).
 * The rider's colour is their avatar circle and their accent: buttons, switches and the selected
 * state across the app, but never the ride HUD. A rider saved with an older colour reads as teal.
 */
object RiderColors {
    val Teal: Int = 0xFF5AE7FE.toInt()
    val Gold: Int = 0xFFDEB873.toInt()
    val Pink: Int = 0xFFFF69AB.toInt()

    val all: List<Int> = listOf(Teal, Gold, Pink)

    /** [color] when it is one of [all], otherwise teal. */
    fun normalize(color: Int?): Int = color?.takeIf { it in all } ?: Teal
}
