package app.moyalenta.core.network

import app.moyalenta.core.database.QuotaUsageEntity
import app.moyalenta.core.database.SyncDao
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Считает расход дневной квоты. YouTube сбрасывает её в полночь по тихоокеанскому времени. */
class QuotaTracker @Inject constructor(private val dao: SyncDao, private val clock: Clock) {
    fun observeUsedToday(): Flow<Int> = dao.observeUnits(today()).map { it ?: 0 }

    suspend fun tryConsume(): Boolean = dao.tryConsume(today(), DAILY_LIMIT)

    /** Сервер сообщил, что лимит кончился раньше нашего счётчика: лимит делят и другие телефоны. */
    suspend fun markExhausted() = dao.saveUsage(QuotaUsageEntity(today(), DAILY_LIMIT))

    /** У нового ключа и у входа через Google своя квота. */
    suspend fun reset() = dao.clearUsage()

    private fun today(): String = clock.instant().atZone(QUOTA_ZONE).toLocalDate().toString()

    companion object {
        const val DAILY_LIMIT = 10_000
        private val QUOTA_ZONE = ZoneId.of("America/Los_Angeles")
    }
}
