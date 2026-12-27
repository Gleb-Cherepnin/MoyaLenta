package app.moyalenta.feed.domain

import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.Video
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class SyncStatus(val lastAttemptAt: Instant?, val lastSuccessAt: Instant?, val error: AppError?)

data class SyncReport(val newVideos: Int, val failedChannels: Int)

interface FeedRepository {
    /** Непросмотренные видео видимых подписок, новые сверху. */
    fun observeFeed(): Flow<List<Video>>

    /** Видео, о которых пользователь ещё не знает: ни уведомления, ни открытой ленты с ними не было. */
    suspend fun unseen(): List<Video>

    suspend fun markAllSeen()
}

interface FeedSynchronizer {
    val isSyncing: StateFlow<Boolean>
    val status: Flow<SyncStatus>

    /** Параллельный вызов не запускает вторую синхронизацию, а ждёт результат текущей. */
    suspend fun sync(): Outcome<SyncReport>

    /** Сколько единиц квоты примерно стоит одно обновление. */
    suspend fun estimateCost(): Int
}
