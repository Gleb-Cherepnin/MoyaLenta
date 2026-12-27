package app.moyalenta.feed

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import app.moyalenta.core.notifications.NotifyNewVideosUseCase
import app.moyalenta.core.notifications.SyncWorker
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeNotifier
import java.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {
    @get:Rule
    val data = DataLayer()

    private val notifier = FakeNotifier()

    private suspend fun work(): Result = TestListenableWorkerBuilder<SyncWorker>(data.context)
        .setWorkerFactory(
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ) = SyncWorker(
                    appContext,
                    workerParameters,
                    data.refresh,
                    NotifyNewVideosUseCase(data.feed, data.settings, notifier),
                )
            },
        ).build().doWork()

    @Test
    fun `о каждом видео сообщается один раз, просмотренные и короткие пропускаются`() = runTest {
        data.connect()
        data.settings.update { it.copy(notifications = true, hideShorts = true) }
        val first = data.publish("a", "first")
        data.publish("a", "short").let {
            data.youTube.videos[1] = data.youTube.videos[1].copy(duration = "PT40S")
        }
        assertEquals(Result.success(), work())
        assertEquals(listOf(listOf(first)), notifier.shown)

        data.clock.advance(Duration.ofHours(2))
        work()
        assertEquals("повторов нет", 1, notifier.shown.size)

        val second = data.publish("a", "second", Duration.ofMinutes(1))
        data.clock.advance(Duration.ofHours(2))
        work()
        assertEquals(listOf(second), notifier.shown.last())
    }

    @Test
    fun `накопленное при выключенных уведомлениях потом не приходит`() = runTest {
        data.connect()
        data.publish("a", "one")
        work()
        data.settings.update { it.copy(notifications = true) }
        data.clock.advance(Duration.ofHours(2))
        work()
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `без сети работа откладывается`() = runTest {
        data.connect()
        data.stopServer()
        assertEquals(Result.retry(), work())
    }
}
