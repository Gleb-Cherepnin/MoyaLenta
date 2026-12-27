package app.moyalenta.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val uploadsPlaylistId: String? = null,
    val subscribed: Boolean,
    val hidden: Boolean = false,
    val pinned: Boolean = false,
    /** Видео старше этой отметки в ленту не берём: подписка появилась позже. */
    val feedFrom: Long,
    val syncError: String? = null,
)

@Entity(tableName = "videos", indices = [Index("channelId"), Index("publishedAt")])
data class VideoEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val thumbnailUrl: String?,
    val publishedAt: Long,
    val durationSeconds: Long?,
    val isLive: Boolean,
    /** Когда метаданные получены от API. Старше 30 дней хранить нельзя. */
    val fetchedAt: Long,
    @ColumnInfo(defaultValue = "0") val notified: Boolean = false,
)

/** То, что приходит от API. Обновление этой частью не трогает [VideoEntity.notified]. */
data class VideoMetadata(
    val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val thumbnailUrl: String?,
    val publishedAt: Long,
    val durationSeconds: Long?,
    val isLive: Boolean,
    val fetchedAt: Long,
)

/** Отдельно от [VideoEntity]: чистка и обновление метаданных не должны терять факт просмотра. */
@Entity(tableName = "watched")
data class WatchedEntity(
    @PrimaryKey val videoId: String,
    val watchedAt: Long,
    /** YouTube больше не отдаёт это видео, запрашивать метаданные бессмысленно. */
    @ColumnInfo(defaultValue = "0") val unavailable: Boolean = false,
)

@Entity(tableName = "quota_usage")
data class QuotaUsageEntity(@PrimaryKey val day: String, val units: Int)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val lastAttemptAt: Long? = null,
    val lastSuccessAt: Long? = null,
    val lastError: String? = null,
) {
    companion object {
        const val SINGLE_ID = 0
    }
}

data class WatchedVideoRow(
    val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val thumbnailUrl: String?,
    val publishedAt: Long,
    val durationSeconds: Long?,
    val isLive: Boolean,
    val watchedAt: Long,
)
