package app.moyalenta.feed

import app.moyalenta.feed.domain.RefreshFeedUseCase
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshIntervalTest {
    @Test
    fun `при небольшом числе каналов интервал равен часу`() {
        assertEquals(Duration.ofHours(1), RefreshFeedUseCase.minInterval(15))
    }

    @Test
    fun `при тысяче каналов дневной расход остаётся в лимите`() {
        val cost = 1_023
        val interval = RefreshFeedUseCase.minInterval(cost)
        assertTrue(interval > Duration.ofHours(3))
        assertTrue(Duration.ofDays(1).dividedBy(interval) * cost <= 8_000)
    }
}
