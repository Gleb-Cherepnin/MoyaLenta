package app.moyalenta.core.network

import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.flatMap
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

    suspend fun findChannel(auth: ApiAuth, ref: ChannelRef): Outcome<ChannelDto> = call {
        when (ref) {
            is ChannelRef.Id -> api.channels(auth.headers, part = "snippet", ids = ref.value)
            is ChannelRef.Handle -> api.channels(auth.headers, part = "snippet", handle = ref.value)
        }
    }.single(AppError.CHANNEL_NOT_FOUND)

    /** Канал того, кто вошёл через Google. */
    suspend fun myChannel(auth: ApiAuth.Google): Outcome<ChannelDto> =
        call { api.channels(auth.headers, part = "snippet", mine = true) }.single(AppError.NO_CHANNEL)

    /** Один дешёвый запрос: доступен ли список подписок. */
    suspend fun checkSubscriptions(auth: ApiAuth, channelId: String): Outcome<Unit> =
        subscriptionPage(auth, channelId, token = null, size = 1).map { }

    /**
     * Все подписки. Количество из totalResults не сверяем: YouTube учитывает в нём удалённые каналы,
     * которых в списке нет. Но совсем пустой ответ при ненулевом счётчике считаем сбоем,
     * иначе он стёр бы всю ленту.
     */
    suspend fun subscriptions(auth: ApiAuth, channelId: String): Outcome<List<SubscriptionDto>> {
        val all = mutableListOf<SubscriptionDto>()
        var token: String? = null
        var declared = 0
        do {
            when (val page = subscriptionPage(auth, channelId, token)) {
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

    private suspend fun subscriptionPage(
        auth: ApiAuth,
        channelId: String,
        token: String?,
        size: Int = YouTubeApi.PAGE_SIZE,
    ): Outcome<PageDto<SubscriptionDto>> = when (auth) {
        is ApiAuth.Key ->
            call { api.subscriptions(auth.headers, channelId = channelId, pageToken = token, maxResults = size) }

        // mine вместо ID: только так YouTube отдаёт закрытый список его владельцу.
        is ApiAuth.Google ->
            call {
                api.subscriptions(auth.headers, mine = true, pageToken = token, maxResults = size)
            }.flatMap { page ->
                // На телефоне бывает несколько аккаунтов Google. Чужие подписки подменили бы ленту.
                val foreign = page.items.any { it.snippet.channelId.let { id -> id != null && id != channelId } }
                if (foreign) Outcome.Failure(AppError.SIGN_IN_REQUIRED) else Outcome.Success(page)
            }
    }

    private fun Outcome<PageDto<ChannelDto>>.single(ifMissing: AppError): Outcome<ChannelDto> = flatMap { page ->
        page.items.firstOrNull()?.let { Outcome.Success(it) } ?: Outcome.Failure(ifMissing)
    }

    suspend fun channelContents(auth: ApiAuth, ids: List<String>): Outcome<List<ChannelDto>> =
        call { api.channels(auth.headers, part = "contentDetails", ids = ids.joinToString(",")) }.map { it.items }

    suspend fun uploads(auth: ApiAuth, playlistId: String, pageToken: String?): Outcome<PageDto<PlaylistItemDto>> =
        call { api.playlistItems(auth.headers, playlistId, pageToken) }

    suspend fun videos(auth: ApiAuth, ids: List<String>): Outcome<List<VideoDto>> =
        call { api.videos(auth.headers, ids.joinToString(",")) }.map { it.items }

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
