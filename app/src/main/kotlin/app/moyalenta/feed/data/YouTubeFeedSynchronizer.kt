package app.moyalenta.feed.data

import app.moyalenta.core.database.ChannelDao
import app.moyalenta.core.database.SubscriptionRow
import app.moyalenta.core.database.SyncDao
import app.moyalenta.core.database.SyncStateEntity
import app.moyalenta.core.database.VideoDao
import app.moyalenta.core.database.WatchedDao
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.errorOrNull
import app.moyalenta.core.model.flatMap
import app.moyalenta.core.model.map
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.core.network.ChannelDto
import app.moyalenta.core.network.SubscriptionDto
import app.moyalenta.core.network.YouTubeApi.Companion.PAGE_SIZE
import app.moyalenta.core.network.YouTubeDataSource
import app.moyalenta.feed.domain.FeedSynchronizer
import app.moyalenta.feed.domain.SyncReport
import app.moyalenta.feed.domain.SyncStatus
import app.moyalenta.settings.domain.AccountRepository
import app.moyalenta.settings.domain.Credentials
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class YouTubeFeedSynchronizer @Inject constructor(
    private val remote: YouTubeDataSource,
    private val scanner: UploadsScanner,
    private val account: AccountRepository,
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val watchedDao: WatchedDao,
    private val syncDao: SyncDao,
    private val clock: Clock,
) : FeedSynchronizer {
    private val mutex = Mutex()
    private var lastResult: Outcome<SyncReport>? = null
    private val syncing = MutableStateFlow(false)

    override val isSyncing: StateFlow<Boolean> = syncing.asStateFlow()

    override val status: Flow<SyncStatus> = syncDao.observeState().map { state ->
        SyncStatus(
            lastAttemptAt = state?.lastAttemptAt?.let(Instant::ofEpochMilli),
            lastSuccessAt = state?.lastSuccessAt?.let(Instant::ofEpochMilli),
            error = state?.lastError?.let { name -> AppError.entries.find { it.name == name } },
        )
    }

    override suspend fun estimateCost(): Int {
        val channels = channelDao.countSubscribed()
        return channels + channels / PAGE_SIZE + FIXED_COST
    }

    override suspend fun sync(): Outcome<SyncReport> {
        val joinRunning = mutex.isLocked
        return mutex.withLock {
            val previous = lastResult
            if (joinRunning && previous != null) return@withLock previous
            lastResult = null
            syncing.value = true
            try {
                runRenewingToken().also {
                    lastResult = it
                    saveState(it)
                }
            } finally {
                syncing.value = false
            }
        }
    }

    /** Токен Google могли отозвать или он истёк посреди работы. Второй отказ подряд уже настоящий. */
    private suspend fun runRenewingToken(): Outcome<SyncReport> {
        val credentials = account.credentials()
        val result = credentials.flatMap { run(it) }
        val rejected = credentials is Outcome.Success && result.errorOrNull() == AppError.SIGN_IN_REQUIRED
        return if (rejected) account.credentials(renew = true).flatMap { run(it) } else result
    }

    private suspend fun run(credentials: Credentials): Outcome<SyncReport> {
        removeExpired()
        val prepared = remote.subscriptions(credentials.auth, credentials.channelId).flatMap { subscriptions ->
            channelDao.applySubscriptions(subscriptions.map { it.toRow() }, feedFrom = millisAgo(FIRST_WINDOW))
            loadUploadPlaylists(credentials.auth)
        }
        prepared.errorOrNull()?.let { return Outcome.Failure(it) }

        val scans = scanner.scan(credentials.auth)
        val newVideos = scans.flatMap { it.found }.sortedBy { it.publishedAt }.map { it.id }.distinct()
        // Старые вперёд: если связь оборвётся, следующий проход не решит, что пропущенное уже загружено.
        val loadError = loadDetails(credentials.auth, newVideos)
            ?: loadDetails(credentials.auth, idsToRefresh() - newVideos.toSet(), existing = true)

        val errors = scans.mapNotNull { it.error }
        val fatal = loadError
            ?: errors.firstOrNull { it.isGlobal }
            ?: errors.firstOrNull().takeIf { errors.size == scans.size }
        return if (fatal != null) Outcome.Failure(fatal) else Outcome.Success(SyncReport(newVideos.size, errors.size))
    }

    private suspend fun loadUploadPlaylists(auth: ApiAuth): Outcome<Unit> {
        val missing = channelDao.getAll().filter { it.subscribed && it.uploadsPlaylistId == null }.map { it.id }
        for (chunk in missing.chunked(PAGE_SIZE)) {
            val result = remote.channelContents(auth, chunk).map { channels -> saveUploadPlaylists(channels) }
            if (result is Outcome.Failure) return result
        }
        return Outcome.Success(Unit)
    }

    private suspend fun saveUploadPlaylists(channels: List<ChannelDto>) = channels.forEach { channel ->
        channel.contentDetails?.relatedPlaylists?.uploads?.let { channelDao.setUploadsPlaylist(channel.id, it) }
    }

    private suspend fun idsToRefresh(): List<String> =
        (videoDao.idsToRefresh(staleBefore = millisAgo(REFRESH_AFTER)) + watchedDao.idsWithoutMetadata()).distinct()

    /** Возвращает ошибку, на которой загрузка остановилась, или null. */
    private suspend fun loadDetails(auth: ApiAuth, ids: List<String>, existing: Boolean = false): AppError? {
        for (chunk in ids.chunked(PAGE_SIZE)) {
            when (val result = remote.videos(auth, chunk)) {
                is Outcome.Failure -> return result.error

                is Outcome.Success -> {
                    videoDao.upsert(result.value.mapNotNull { it.toMetadata(clock.millis()) })
                    val gone = chunk - result.value.mapTo(HashSet()) { it.id }
                    if (existing && gone.isNotEmpty()) {
                        videoDao.delete(gone)
                        watchedDao.markUnavailable(gone)
                    }
                }
            }
        }
        return null
    }

    /** Правила YouTube API: данные старше 30 дней нельзя хранить без обновления. */
    private suspend fun removeExpired() {
        videoDao.deleteFetchedBefore(millisAgo(MAX_AGE))
    }

    private suspend fun saveState(result: Outcome<SyncReport>) {
        val now = clock.millis()
        val old = syncDao.getState() ?: SyncStateEntity()
        val error = result.errorOrNull()
        val reachedNetwork = error != AppError.NO_INTERNET && error != AppError.NOT_CONFIGURED
        syncDao.saveState(
            old.copy(
                // Без сети попытка не считается: обновимся сразу, как только связь появится.
                lastAttemptAt = if (reachedNetwork) now else old.lastAttemptAt,
                lastSuccessAt = if (error == null) now else old.lastSuccessAt,
                lastError = error?.name,
            ),
        )
    }

    private fun millisAgo(duration: Duration): Long = clock.instant().minus(duration).toEpochMilli()

    private fun SubscriptionDto.toRow() = SubscriptionRow(
        id = snippet.resourceId.channelId,
        title = snippet.title,
        thumbnailUrl = (snippet.thumbnails["medium"] ?: snippet.thumbnails["default"])?.url,
    )

    private companion object {
        val FIRST_WINDOW: Duration = Duration.ofDays(7)
        val REFRESH_AFTER: Duration = Duration.ofDays(25)
        val MAX_AGE: Duration = Duration.ofDays(30)

        /** Подписки, пачка новых видео и пачка обновляемых. */
        const val FIXED_COST = 3
    }
}
