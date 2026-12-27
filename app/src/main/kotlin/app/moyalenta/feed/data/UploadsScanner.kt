package app.moyalenta.feed.data

import app.moyalenta.core.database.ChannelDao
import app.moyalenta.core.database.ChannelEntity
import app.moyalenta.core.database.VideoDao
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.core.network.PageDto
import app.moyalenta.core.network.PlaylistItemDto
import app.moyalenta.core.network.YouTubeDataSource
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class FoundVideo(val id: String, val publishedAt: Long)

data class ChannelScan(val found: List<FoundVideo>, val error: AppError? = null)

/** Ищет новые видео в плейлистах загрузок. Ошибка канала остаётся при нём и не мешает другим. */
class UploadsScanner @Inject constructor(
    private val remote: YouTubeDataSource,
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
) {
    suspend fun scan(auth: ApiAuth): List<ChannelScan> = coroutineScope {
        channelDao.getAll()
            .filter { it.subscribed && !it.hidden && it.uploadsPlaylistId != null }
            .map { channel -> async { scanChannel(auth, channel) } }
            .awaitAll()
    }

    private suspend fun scanChannel(auth: ApiAuth, channel: ChannelEntity): ChannelScan {
        val known = videoDao.idsOfChannel(channel.id).toHashSet()
        val found = mutableListOf<FoundVideo>()
        var token: String? = null
        var page = 0
        do {
            when (val result = remote.uploads(auth, channel.uploadsPlaylistId.orEmpty(), token)) {
                // Недочитанный канал отбрасываем целиком, чтобы в середине не осталась дыра.
                is Outcome.Failure -> return failed(channel, result.error)

                is Outcome.Success -> {
                    val fresh = freshVideos(result.value, channel.feedFrom, known)
                    found += fresh
                    val reachedKnown = fresh.size < result.value.items.size
                    token = result.value.nextPageToken.takeUnless { reachedKnown }
                }
            }
        } while (token != null && ++page < MAX_PAGES)
        if (channel.syncError != null) channelDao.setSyncError(channel.id, null)
        return ChannelScan(found)
    }

    private fun freshVideos(page: PageDto<PlaylistItemDto>, from: Long, known: Set<String>): List<FoundVideo> =
        page.items
            .mapNotNull { item ->
                parseInstant(item.contentDetails.videoPublishedAt)
                    ?.let { FoundVideo(item.contentDetails.videoId, it.toEpochMilli()) }
            }
            .filter { it.publishedAt >= from && it.id !in known }

    private suspend fun failed(channel: ChannelEntity, error: AppError): ChannelScan {
        // У канала без загрузок плейлиста не существует, это не ошибка.
        if (error == AppError.NOT_FOUND) return ChannelScan(emptyList())
        if (!error.isGlobal) channelDao.setSyncError(channel.id, error.name)
        return ChannelScan(emptyList(), error)
    }

    private companion object {
        const val MAX_PAGES = 4
    }
}
