package app.moyalenta.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_state WHERE id = 0")
    fun observeState(): Flow<SyncStateEntity?>

    @Query("SELECT * FROM sync_state WHERE id = 0")
    suspend fun getState(): SyncStateEntity?

    @Upsert
    suspend fun saveState(state: SyncStateEntity)

    @Query("DELETE FROM sync_state")
    suspend fun clearState()

    @Query("SELECT units FROM quota_usage WHERE day = :day")
    fun observeUnits(day: String): Flow<Int?>

    @Query("INSERT OR IGNORE INTO quota_usage(day, units) VALUES (:day, 0)")
    suspend fun ensureDay(day: String)

    @Query("UPDATE quota_usage SET units = units + 1 WHERE day = :day AND units < :limit")
    suspend fun increment(day: String, limit: Int): Int

    @Upsert
    suspend fun saveUsage(usage: QuotaUsageEntity)

    @Query("DELETE FROM quota_usage")
    suspend fun clearUsage()

    /** Атомарно списывает единицу. false, если дневной лимит уже исчерпан. */
    @Transaction
    suspend fun tryConsume(day: String, limit: Int): Boolean {
        ensureDay(day)
        return increment(day, limit) > 0
    }
}
