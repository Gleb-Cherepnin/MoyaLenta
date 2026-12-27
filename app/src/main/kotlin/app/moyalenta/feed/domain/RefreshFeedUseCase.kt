package app.moyalenta.feed.domain

import app.moyalenta.core.model.Outcome
import app.moyalenta.settings.domain.AccountRepository
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Решает, пора ли обновляться самостоятельно. Ручное обновление выполняется всегда. */
class RefreshFeedUseCase @Inject constructor(
    private val synchronizer: FeedSynchronizer,
    private val account: AccountRepository,
    private val clock: Clock,
) {
    suspend fun manual(): Outcome<SyncReport> = synchronizer.sync()

    /** null, если обновляться ещё рано. */
    suspend fun automatic(): Outcome<SyncReport>? {
        val last = synchronizer.status.first().lastAttemptAt
        val elapsed = last?.let { Duration.between(it, clock.instant()) }
        val shared = account.account.first()?.google == true
        val interval = minInterval(synchronizer.estimateCost(), shared)
        // Отрицательное время: часы перевели назад. Ждать, пока они догонят отметку, нельзя.
        val due = elapsed == null || elapsed.isNegative || elapsed >= interval
        return if (due) synchronizer.sync() else null
    }

    companion object {
        private val HOUR: Duration = Duration.ofHours(1)

        /** Часть лимита на автообновление. Остаток бережём для ручного. */
        private const val AUTO_BUDGET = 8_000L

        /** При входе через Google лимит один на всех, поэтому на человека приходится меньше. */
        private const val SHARED_AUTO_BUDGET = 1_000L

        /** Не чаще раза в час, а при большом числе каналов реже, чтобы уложиться в дневной лимит. */
        fun minInterval(cost: Int, shared: Boolean = false): Duration {
            val budget = if (shared) SHARED_AUTO_BUDGET else AUTO_BUDGET
            return maxOf(HOUR, Duration.ofDays(1).multipliedBy(cost.toLong()).dividedBy(budget))
        }
    }
}
