package dev.digitalducktape.openride.core.data

/**
 * A rider's settings for the metrics overlay on video rides, kept on their [Profile] so they
 * switch with the rider.
 *
 * @param showDistance distance ridden, on the full panel and the slim bar.
 * @param showZone the power-zone bar with zone number and FTP %.
 * @param opacityPercent how solid the overlay's black backing is: low is almost clear, high is
 *   solid. Kept within [MIN_OPACITY_PERCENT]..[MAX_OPACITY_PERCENT].
 */
data class VideoOverlaySettings(
    val showDistance: Boolean = true,
    val showZone: Boolean = true,
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
) {
    /** The backing's alpha, 0..1. */
    val opacity: Float get() = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT) / 100f

    companion object {
        /** The overlay as first built: black at about 42%. */
        const val DEFAULT_OPACITY_PERCENT = 42
        const val MIN_OPACITY_PERCENT = 10
        const val MAX_OPACITY_PERCENT = 95

        fun of(profile: Profile?): VideoOverlaySettings = if (profile == null) {
            VideoOverlaySettings()
        } else {
            VideoOverlaySettings(profile.overlayShowDistance, profile.overlayShowZone, profile.overlayOpacityPercent)
        }
    }
}
