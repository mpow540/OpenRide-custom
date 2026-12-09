package dev.digitalducktape.openride.core.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A YouTube video a rider saved from search. Each rider keeps their own list: the row belongs
 * to [profileId] and goes when the rider is deleted. Holds enough to show the card and start
 * the ride without fetching anything. Added in schema version 10 ([MIGRATION_9_10]).
 */
@Entity(
    tableName = "saved_videos",
    primaryKeys = ["profileId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = Profile::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SavedVideo(
    val profileId: Long,
    val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val channelName: String,
    /** The `UC…` id of the video's channel, so "Add channel" works from the saved list too. */
    val channelId: String?,
    val durationSec: Int?,
    val savedEpochMs: Long,
    /** A [dev.digitalducktape.openride.core.search.VideoType] name; added in schema 12 ([MIGRATION_11_12]). */
    @ColumnInfo(defaultValue = "SPIN") val type: String = "SPIN",
)

/**
 * One of a rider's recent searches, newest first. The text is stored as typed (trimmed); typing
 * it again just moves it to the top. Added in schema version 10 ([MIGRATION_9_10]).
 */
@Entity(
    tableName = "recent_searches",
    primaryKeys = ["profileId", "query"],
    foreignKeys = [
        ForeignKey(
            entity = Profile::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RecentSearch(
    val profileId: Long,
    val query: String,
    val searchedEpochMs: Long,
)

@Dao
interface SavedVideoDao {
    @Query("SELECT * FROM saved_videos WHERE profileId = :profileId ORDER BY savedEpochMs DESC")
    fun observe(profileId: Long): Flow<List<SavedVideo>>

    /** Every rider's videos of one type, each video once: the shared Mountain bike picks. */
    @Query("SELECT * FROM saved_videos WHERE type = :type GROUP BY videoId ORDER BY savedEpochMs DESC")
    fun observeByType(type: String): Flow<List<SavedVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(video: SavedVideo)

    @Query("DELETE FROM saved_videos WHERE profileId = :profileId AND videoId = :videoId")
    suspend fun delete(profileId: Long, videoId: String)

    @Query("UPDATE saved_videos SET type = :type WHERE profileId = :profileId AND videoId = :videoId")
    suspend fun setType(profileId: Long, videoId: String, type: String)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches WHERE profileId = :profileId ORDER BY searchedEpochMs DESC LIMIT :limit")
    fun observe(profileId: Long, limit: Int): Flow<List<RecentSearch>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(search: RecentSearch)

    @Query("DELETE FROM recent_searches WHERE profileId = :profileId AND `query` = :query")
    suspend fun delete(profileId: Long, query: String)

    /** Keeps only the rider's [keep] newest searches. */
    @Query(
        "DELETE FROM recent_searches WHERE profileId = :profileId AND `query` NOT IN " +
            "(SELECT `query` FROM recent_searches WHERE profileId = :profileId " +
            "ORDER BY searchedEpochMs DESC LIMIT :keep)",
    )
    suspend fun trim(profileId: Long, keep: Int)
}
