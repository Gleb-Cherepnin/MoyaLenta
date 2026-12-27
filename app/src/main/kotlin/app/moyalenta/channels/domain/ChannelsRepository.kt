package app.moyalenta.channels.domain

import app.moyalenta.core.model.Channel
import kotlinx.coroutines.flow.Flow

interface ChannelsRepository {
    /** Текущие подписки: сначала закреплённые, дальше по алфавиту. */
    fun observeChannels(): Flow<List<Channel>>

    suspend fun setHidden(channelId: String, hidden: Boolean)

    suspend fun setPinned(channelId: String, pinned: Boolean)
}
