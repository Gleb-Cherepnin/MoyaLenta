package app.moyalenta.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedDao {
    @Query(
        """
        SELECT v.id, v.channelId, v.channelTitle, v.title, v.thumbnailUrl, v.publishedAt,
               v.durationSeconds, v.isLive, w.watchedAt
        FROM watched w JOIN videos v ON v.id = w.videoId
        ORDER BY w.watchedAt DESC, v.id
        """,
    )
    fun observeHistory(): Flow<List<WatchedVideoRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(watched: WatchedEntity)

    /** Импорт дополняет историю и не переписывает уже существующие даты. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(watched: List<WatchedEntity>)

    @Query("DELETE FROM watched WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    @Query("SELECT * FROM watched ORDER BY watchedAt")
    suspend fun getAll(): List<WatchedEntity>

    /** Просмотренные без метаданных: появляются после импорта. */
    @Query(
        """
        SELECT w.videoId FROM watched w
        WHERE w.unavailable = 0 AND NOT EXISTS (SELECT 1 FROM videos v WHERE v.id = w.videoId)
        """,
    )
    suspend fun idsWithoutMetadata(): List<String>

    @Query("UPDATE watched SET unavailable = 1 WHERE videoId IN (:ids)")
    suspend fun markUnavailable(ids: List<String>)
}
