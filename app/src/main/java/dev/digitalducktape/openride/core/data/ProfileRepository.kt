package dev.digitalducktape.openride.core.data

import kotlinx.coroutines.flow.Flow

class ProfileRepository(private val profileDao: ProfileDao) {
    fun observeProfiles(): Flow<List<Profile>> = profileDao.observeAll()

    suspend fun getProfile(id: Long): Profile? = profileDao.getById(id)

    /** Returns the id of the created profile. */
    suspend fun createProfile(profile: Profile): Long = profileDao.insert(profile)

    suspend fun updateProfile(profile: Profile) = profileDao.update(profile)

    suspend fun deleteProfile(profile: Profile) = profileDao.delete(profile)

    /** Saves a rider's theme choice; the app switches as soon as the profile flow updates. */
    suspend fun setThemeMode(id: Long, mode: ThemeMode) = profileDao.setThemeMode(id, mode.stored)

    /** Saves a rider's video-ride overlay settings. */
    suspend fun setOverlaySettings(id: Long, settings: VideoOverlaySettings) = profileDao.setOverlaySettings(
        id,
        settings.showDistance,
        settings.showZone,
        settings.opacityPercent.coerceIn(VideoOverlaySettings.MIN_OPACITY_PERCENT, VideoOverlaySettings.MAX_OPACITY_PERCENT),
        settings.sizePercent.coerceIn(VideoOverlaySettings.MIN_SIZE_PERCENT, VideoOverlaySettings.MAX_SIZE_PERCENT),
    )
}
