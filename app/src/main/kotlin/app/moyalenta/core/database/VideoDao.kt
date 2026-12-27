package app.moyalenta.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query(
        """
        SELECT v.* FROM videos v
        JOIN channels c ON c.id = v.channelId
        WHERE c.subscribed = 1 AND c.hidden = 0
          AND NOT EXISTS (SELECT 1 FROM watched w WHERE w.videoId = v.id)
        ORDER BY v.publishedAt DESC, v.id
        """,
    )
    fun observeFeed(): Flow<List<VideoEntity>>

    @Query(
        """
        SELECT v.* FROM videos v
        JOIN channels c ON c.id = v.channelId
        WHERE v.notified = 0 AND c.subscribed = 1 AND c.hidden = 0
          AND NOT EXISTS (SELECT 1 FROM watched w WHERE w.videoId = v.id)
        ORDER BY v.publishedAt DESC, v.id
        """,
    )
    suspend fun unnotified(): List<VideoEntity>

    @Query("UPDATE videos SET notified = 1 WHERE notified = 0")
    suspend fun markAllNotified()

    @Upsert(entity = VideoEntity::class)
    suspend fun upsert(videos: List<VideoMetadata>)

    @Query("SELECT id FROM videos WHERE channelId = :channelId")
    suspend fun idsOfChannel(channelId: String): List<String>

    /** Идущие эфиры и метаданные, которым скоро 30 дней. Каналы без подписки не обновляем, если видео не в истории. */
    @Query(
        """
        SELECT v.id FROM videos v
        LEFT JOIN channels c ON c.id = v.channelId
        WHERE (v.isLive = 1 OR v.fetchedAt < :staleBefore)
          AND (c.subscribed = 1 OR EXISTS (SELECT 1 FROM watched w WHERE w.videoId = v.id))
        """,
    )
    suspend fun idsToRefresh(staleBefore: Long): List<String>

    @Query("DELETE FROM videos WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("DELETE FROM videos WHERE fetchedAt < :before")
    suspend fun deleteFetchedBefore(before: Long): Int
}
