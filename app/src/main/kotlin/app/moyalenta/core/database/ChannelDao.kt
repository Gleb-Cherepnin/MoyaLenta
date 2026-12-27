package app.moyalenta.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

data class SubscriptionRow(val id: String, val title: String, val thumbnailUrl: String?)

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE subscribed = 1")
    fun observeSubscribed(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels")
    suspend fun getAll(): List<ChannelEntity>

    @Query("SELECT COUNT(*) FROM channels WHERE subscribed = 1")
    suspend fun countSubscribed(): Int

    @Upsert
    suspend fun upsert(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE channels SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE channels SET uploadsPlaylistId = :playlistId WHERE id = :id")
    suspend fun setUploadsPlaylist(id: String, playlistId: String)

    @Query("UPDATE channels SET syncError = :error WHERE id = :id")
    suspend fun setSyncError(id: String, error: String?)

    /** Приводит список подписок к ответу YouTube, сохраняя личные отметки пользователя. */
    @Transaction
    suspend fun applySubscriptions(subscriptions: List<SubscriptionRow>, feedFrom: Long) {
        val known = getAll().associateBy { it.id }
        val current = subscriptions.map { row ->
            val old = known[row.id]
            when {
                old == null -> ChannelEntity(
                    id = row.id,
                    title = row.title,
                    thumbnailUrl = row.thumbnailUrl,
                    subscribed = true,
                    feedFrom = feedFrom,
                )

                else -> old.copy(
                    title = row.title,
                    thumbnailUrl = row.thumbnailUrl,
                    subscribed = true,
                    feedFrom = if (old.subscribed) old.feedFrom else feedFrom,
                )
            }
        }
        val currentIds = current.mapTo(HashSet()) { it.id }
        val removed = known.values
            .filter { it.subscribed && it.id !in currentIds }
            .map { it.copy(subscribed = false, syncError = null) }
        upsert(current + removed)
    }

    /** Отметки из резервной копии. Незнакомые каналы ждут первой синхронизации. */
    @Transaction
    suspend fun applyFlags(flags: List<ChannelFlags>) {
        val known = getAll().associateBy { it.id }
        upsert(
            flags.map { flag ->
                val base = known[flag.id]
                    ?: ChannelEntity(id = flag.id, title = "", thumbnailUrl = null, subscribed = false, feedFrom = 0)
                base.copy(hidden = flag.hidden, pinned = flag.pinned)
            },
        )
    }
}

data class ChannelFlags(val id: String, val hidden: Boolean, val pinned: Boolean)
