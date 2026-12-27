package app.moyalenta.history.data

import app.moyalenta.core.database.WatchedDao
import app.moyalenta.core.database.WatchedEntity
import app.moyalenta.core.database.WatchedVideoRow
import app.moyalenta.core.model.Video
import app.moyalenta.core.model.WatchedVideo
import app.moyalenta.history.domain.WatchedRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomWatchedRepository @Inject constructor(private val dao: WatchedDao, private val clock: Clock) :
    WatchedRepository {
    override fun observeHistory(): Flow<List<WatchedVideo>> =
        dao.observeHistory().map { rows -> rows.map { it.toModel() } }

    override suspend fun markWatched(videoId: String, at: Instant?) =
        dao.insert(WatchedEntity(videoId, (at ?: clock.instant()).toEpochMilli()))

    override suspend fun returnToFeed(videoId: String) = dao.delete(videoId)

    private fun WatchedVideoRow.toModel() = WatchedVideo(
        video = Video(
            id = id,
            channelId = channelId,
            channelTitle = channelTitle,
            title = title,
            thumbnailUrl = thumbnailUrl,
            publishedAt = Instant.ofEpochMilli(publishedAt),
            duration = durationSeconds?.let(Duration::ofSeconds),
            isLive = isLive,
        ),
        watchedAt = Instant.ofEpochMilli(watchedAt),
    )
}
