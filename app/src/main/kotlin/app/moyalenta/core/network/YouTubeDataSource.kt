package app.moyalenta.core.network

import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Единственная точка выхода в YouTube API: квота, параллельность, повторы и перевод ошибок. */
@Singleton
class YouTubeDataSource @Inject constructor(
    private val api: YouTubeApi,
    private val quota: QuotaTracker,
    private val errors: ApiErrorMapper,
) {
    private val permits = Semaphore(MAX_PARALLEL)

    suspend fun findChannel(key: String, ref: ChannelRef): Outcome<ChannelDto> {
        val result = call {
            when (ref) {
                is ChannelRef.Id -> api.channels(key, part = "snippet", ids = ref.value)
                is ChannelRef.Handle -> api.channels(key, part = "snippet", handle = ref.value)
            }
        }
        return when (result) {
            is Outcome.Failure -> result

            is Outcome.Success ->
                result.value.items.firstOrNull()?.let { Outcome.Success(it) }
                    ?: Outcome.Failure(AppError.CHANNEL_NOT_FOUND)
        }
    }

    /** Один дешёвый запрос: открыт ли список подписок. */
    suspend fun checkSubscriptions(key: String, channelId: String): Outcome<Unit> =
        call { api.subscriptions(key, channelId, maxResults = 1) }.map { }

    /**
     * Все подписки. Количество из totalResults не сверяем: YouTube учитывает в нём удалённые каналы,
     * которых в списке нет. Но совсем пустой ответ при ненулевом счётчике считаем сбоем,
     * иначе он стёр бы всю ленту.
     */
    suspend fun subscriptions(key: String, channelId: String): Outcome<List<SubscriptionDto>> {
        val all = mutableListOf<SubscriptionDto>()
        var token: String? = null
        var declared = 0
        do {
            when (val page = call { api.subscriptions(key, channelId, token) }) {
                is Outcome.Failure -> return page

                is Outcome.Success -> {
                    all += page.value.items
                    declared = page.value.pageInfo?.totalResults ?: 0
                    token = page.value.nextPageToken
                }
            }
        } while (token != null)
        return if (all.isEmpty() && declared > 0) Outcome.Failure(AppError.SERVER) else Outcome.Success(all)
    }

    suspend fun channelContents(key: String, ids: List<String>): Outcome<List<ChannelDto>> =
        call { api.channels(key, part = "contentDetails", ids = ids.joinToString(",")) }.map { it.items }

    suspend fun uploads(key: String, playlistId: String, pageToken: String?): Outcome<PageDto<PlaylistItemDto>> =
        call { api.playlistItems(key, playlistId, pageToken) }

    suspend fun videos(key: String, ids: List<String>): Outcome<List<VideoDto>> =
        call { api.videos(key, ids.joinToString(",")) }.map { it.items }

    private suspend fun <T> call(request: suspend () -> T): Outcome<T> {
        var attempt = 0
        while (true) {
            val result = permits.withPermit { attempt(request) }
            val transient = result is Outcome.Failure && result.error.isTransient
            if (!transient || attempt == RETRY_DELAYS.size) return result
            delay(RETRY_DELAYS[attempt++])
        }
    }

    @Suppress("TooGenericExceptionCaught") // Граница слоя: наружу выходят только типизированные ошибки.
    private suspend fun <T> attempt(request: suspend () -> T): Outcome<T> {
        if (!quota.tryConsume()) return Outcome.Failure(AppError.QUOTA_EXCEEDED)
        return try {
            Outcome.Success(request())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = errors.map(e)
            if (error == AppError.QUOTA_EXCEEDED) quota.markExhausted()
            Outcome.Failure(error)
        }
    }

    private companion object {
        const val MAX_PARALLEL = 4
        val RETRY_DELAYS = listOf(1.seconds, 3.seconds)
    }
}
