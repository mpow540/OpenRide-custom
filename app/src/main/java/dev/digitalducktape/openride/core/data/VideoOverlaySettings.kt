package dev.digitalducktape.openride.core.data

/**
 * A rider's settings for the metrics overlay on video rides, kept on their [Profile] so they
 * switch with the rider.
 *
 * @param showDistance distance ridden, on the full panel and the slim bar.
 * @param showZone the power-zone bar with zone number and FTP %.
 * @param opacityPercent how solid the overlay's black backing is: low is almost clear, high is
 *   solid. Kept within [MIN_OPACITY_PERCENT]..[MAX_OPACITY_PERCENT].
 * @param sizePercent how big the overlay is drawn, 100 being the size as first built
 *   (the default is [DEFAULT_SIZE_PERCENT]): the slim
 *   bar, the full panel and the gear's panel all grow or shrink with it, text and all. Kept
 *   within [MIN_SIZE_PERCENT]..[MAX_SIZE_PERCENT].
 */
data class VideoOverlaySettings(
    val showDistance: Boolean = true,
    val showZone: Boolean = true,
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val sizePercent: Int = DEFAULT_SIZE_PERCENT,
) {
    /** The backing's alpha, 0..1. */
    val opacity: Float get() = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT) / 100f

    /** The overlay's scale, 1 being its size as first built. */
    val scale: Float get() = sizePercent.coerceIn(MIN_SIZE_PERCENT, MAX_SIZE_PERCENT) / 100f

    companion object {
        /** The overlay as first built: black at about 42%. */
        const val DEFAULT_OPACITY_PERCENT = 42
        const val MIN_OPACITY_PERCENT = 10
        const val MAX_OPACITY_PERCENT = 95

        /** A quarter smaller than the overlay as first built (rider, 2026-12-17). */
        const val DEFAULT_SIZE_PERCENT = 75
        const val MIN_SIZE_PERCENT = 50

        /** The slim bar is 78% of the screen wide at 100, so 125 is about as wide as it can go. */
        const val MAX_SIZE_PERCENT = 125

        fun of(profile: Profile?): VideoOverlaySettings = if (profile == null) {
            VideoOverlaySettings()
        } else {
            VideoOverlaySettings(
                profile.overlayShowDistance,
                profile.overlayShowZone,
                profile.overlayOpacityPercent,
                profile.overlaySizePercent,
            )
        }
    }
}
