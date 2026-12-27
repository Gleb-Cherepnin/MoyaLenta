package app.moyalenta.history.domain

import app.moyalenta.core.model.WatchedVideo
import java.time.Instant
import kotlinx.coroutines.flow.Flow

interface WatchedRepository {
    fun observeHistory(): Flow<List<WatchedVideo>>

    /** [at] задают, когда нужно вернуть прежнюю дату. По умолчанию текущий момент. */
    suspend fun markWatched(videoId: String, at: Instant? = null)

    suspend fun returnToFeed(videoId: String)
}
