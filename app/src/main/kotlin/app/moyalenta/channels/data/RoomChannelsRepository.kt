package app.moyalenta.channels.data

import app.moyalenta.channels.domain.ChannelsRepository
import app.moyalenta.core.database.ChannelDao
import app.moyalenta.core.database.ChannelEntity
import app.moyalenta.core.model.Channel
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomChannelsRepository @Inject constructor(private val dao: ChannelDao) : ChannelsRepository {
    override fun observeChannels(): Flow<List<Channel>> = dao.observeSubscribed().map { rows ->
        // SQLite сортирует кириллицу побайтно, поэтому порядок наводим здесь.
        val byTitle = Collator.getInstance(Locale.forLanguageTag("ru"))
        rows.map { it.toModel() }
            .sortedWith(compareByDescending<Channel> { it.pinned }.thenComparing({ it.title }, byTitle))
    }

    override suspend fun setHidden(channelId: String, hidden: Boolean) = dao.setHidden(channelId, hidden)

    override suspend fun setPinned(channelId: String, pinned: Boolean) = dao.setPinned(channelId, pinned)

    private fun ChannelEntity.toModel() = Channel(
        id,
        title,
        thumbnailUrl,
        hidden,
        pinned,
        syncFailed =
            syncError != null,
    )
}
