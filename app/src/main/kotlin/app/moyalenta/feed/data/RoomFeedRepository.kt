package app.moyalenta.feed.data

import app.moyalenta.core.database.VideoDao
import app.moyalenta.core.database.VideoEntity
import app.moyalenta.core.model.Video
import app.moyalenta.feed.domain.FeedRepository
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomFeedRepository @Inject constructor(private val videoDao: VideoDao) : FeedRepository {
    override fun observeFeed(): Flow<List<Video>> = videoDao.observeFeed().map { rows -> rows.map { it.toModel() } }

    override suspend fun unseen(): List<Video> = videoDao.unnotified().map { it.toModel() }

    override suspend fun markAllSeen() = videoDao.markAllNotified()
}

fun VideoEntity.toModel() = Video(
    id = id,
    channelId = channelId,
    channelTitle = channelTitle,
    title = title,
    thumbnailUrl = thumbnailUrl,
    publishedAt = Instant.ofEpochMilli(publishedAt),
    duration = durationSeconds?.let(Duration::ofSeconds),
    isLive = isLive,
)
