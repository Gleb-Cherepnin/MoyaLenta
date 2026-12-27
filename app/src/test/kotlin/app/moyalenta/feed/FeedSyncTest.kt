package app.moyalenta.feed

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.feed.domain.SyncReport
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeYouTube
import app.moyalenta.testing.FakeYouTube.Companion.channelId
import java.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedSyncTest {
    @get:Rule
    val data = DataLayer()

    private suspend fun sync() = data.synchronizer.sync()

    @Test
    fun `первая синхронизация берёт 7 дней и сортирует новые сверху`() = runTest {
        data.connect()
        val old = data.publish("a", "old", Duration.ofDays(8))
        val mid = data.publish("a", "mid", Duration.ofDays(6))
        val new = data.publish("b", "new", Duration.ofHours(1))

        assertEquals(Outcome.Success(SyncReport(2, 0)), sync())
        assertEquals(listOf(new, mid), data.feedIds())
        assertFalse(old in data.feedIds())
    }

    @Test
    fun `просмотренное не возвращается после обновлений`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        sync()
        data.watched.markWatched(id)
        assertEquals(emptyList<String>(), data.feedIds())

        repeat(3) {
            data.clock.advance(Duration.ofDays(12))
            assertTrue(sync() is Outcome.Success)
            assertFalse(id in data.feedIds())
        }
        assertEquals(id, data.watched.observeHistory().first().single().video.id)
    }

    @Test
    fun `просмотренное не возвращается даже после очистки метаданных`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        sync()
        data.watched.markWatched(id)
        data.db.videoDao().delete(listOf(id))
        sync()
        assertFalse(id in data.feedIds())
    }

    @Test
    fun `отписка убирает видео, повторная подписка не возвращает просмотренное`() = runTest {
        data.connect()
        val seen = data.publish("a", "seen")
        val other = data.publish("b", "other")
        sync()
        data.watched.markWatched(seen)
        data.youTube.subscriptions.remove(channelId("a"))
        sync()
        assertEquals(listOf(other), data.feedIds())
        assertEquals(1, data.channels.observeChannels().first().size)

        data.youTube.subscriptions.add(channelId("a"))
        sync()
        assertEquals(listOf(other), data.feedIds())
    }

    @Test
    fun `читаются все страницы подписок, завышенный totalResults не мешает`() = runTest {
        data.connect()
        data.youTube.subscriptionsPageSize = 2
        data.youTube.phantomSubscriptions = 2
        repeat(5) { data.publish("c$it", "v$it") }
        assertEquals(Outcome.Success(SyncReport(5, 0)), sync())
        assertEquals(5, data.channels.observeChannels().first().size)
    }

    @Test
    fun `пустой ответ при ненулевом счётчике не стирает подписки`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        sync()
        data.youTube.subscriptions.clear()
        data.youTube.phantomSubscriptions = 1
        assertEquals(Outcome.Failure(AppError.SERVER), sync())
        assertEquals(listOf(id), data.feedIds())
    }

    @Test
    fun `ошибка одного канала не ломает ленту и помечает канал`() = runTest {
        data.connect()
        data.publish("bad", "bad")
        val good = data.publish("good", "good")
        data.youTube.intercept = { request ->
            FakeYouTube.error(400, "weird")
                .takeIf { request.url.queryParameter("playlistId") == "UU" + channelId("bad").drop(2) }
        }
        assertEquals(Outcome.Success(SyncReport(1, 1)), sync())
        assertEquals(listOf(good), data.feedIds())
        assertTrue(data.channels.observeChannels().first().single { it.id == channelId("bad") }.syncFailed)

        data.youTube.intercept = { null }
        sync()
        assertFalse(data.channels.observeChannels().first().any { it.syncFailed })
        assertEquals(2, data.feedIds().size)
    }

    @Test
    fun `канал без загрузок не считается ошибкой`() = runTest {
        data.connect()
        data.publish("a", "one")
        data.youTube.intercept = {
            FakeYouTube.error(404, "playlistNotFound").takeIf { _ -> it.url.encodedPath.endsWith("playlistItems") }
        }
        assertEquals(Outcome.Success(SyncReport(0, 0)), sync())
    }

    @Test
    fun `без сети лента остаётся, а ошибка сохраняется`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        sync()
        val attempt = data.synchronizer.status.first().lastAttemptAt
        data.clock.advance(Duration.ofHours(5))
        data.stopServer()

        assertEquals(Outcome.Failure(AppError.NO_INTERNET), sync())
        assertEquals(listOf(id), data.feedIds())
        val status = data.synchronizer.status.first()
        assertEquals(AppError.NO_INTERNET, status.error)
        assertEquals("неудача без сети не отодвигает автообновление", attempt, status.lastAttemptAt)
    }

    @Test
    fun `больше 50 новых видео на канале загружаются постранично и пачками`() = runTest {
        data.connect()
        repeat(120) { data.publish("a", "v%03d".format(it), Duration.ofMinutes(it + 1L)) }
        assertEquals(Outcome.Success(SyncReport(120, 0)), sync())
        assertEquals(3, data.youTube.count("playlistItems"))
        assertEquals(3, data.youTube.count("videos"))

        assertEquals(Outcome.Success(SyncReport(0, 0)), sync())
        assertEquals("второй раз хватает одной страницы", 4, data.youTube.count("playlistItems"))
    }

    @Test
    fun `обрыв на загрузке деталей не оставляет дыр`() = runTest {
        data.connect()
        repeat(120) { data.publish("a", "v%03d".format(it), Duration.ofMinutes(it + 1L)) }
        data.youTube.intercept = {
            FakeYouTube.error(403, "quotaExceeded")
                .takeIf { _ -> it.url.encodedPath.endsWith("videos") && data.youTube.count("videos") > 1 }
        }
        assertEquals(Outcome.Failure(AppError.QUOTA_EXCEEDED), sync())
        assertEquals(50, data.feedIds().size)

        data.youTube.intercept = { null }
        data.clock.advance(Duration.ofDays(1))
        assertTrue(sync() is Outcome.Success)
        assertEquals(120, data.feedIds().size)
    }

    @Test
    fun `анонс появляется только после выхода, эфир получает длительность`() = runTest {
        data.connect()
        val id = data.publish("a", "stream", live = "upcoming")
        sync()
        assertEquals(emptyList<String>(), data.feedIds())

        val upcoming = data.youTube.videos.single()
        data.youTube.videos[0] = upcoming.copy(live = "live", duration = "P0D")
        sync()
        val live = data.feed.observeFeed().first().single()
        assertTrue(live.isLive)
        assertNull(live.duration)

        data.youTube.videos[0] = upcoming.copy(live = "none", duration = "PT1H2M3S")
        sync()
        val done = data.feed.observeFeed().first().single()
        assertEquals(id, done.id)
        assertFalse(done.isLive)
        assertEquals(Duration.ofSeconds(3723), done.duration)
    }

    @Test
    fun `данные старше 30 дней обновляются, а без сети удаляются`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        sync()
        data.clock.advance(Duration.ofDays(26))
        data.youTube.videos[0] = data.youTube.videos[0].copy(title = "Новое название")
        sync()
        assertEquals("Новое название", data.feed.observeFeed().first().single { it.id == id }.title)

        data.clock.advance(Duration.ofDays(31))
        data.stopServer()
        sync()
        assertEquals(emptyList<String>(), data.feedIds())
    }

    @Test
    fun `скрытый канал не тратит квоту`() = runTest {
        data.connect()
        data.publish("a", "one")
        sync()
        data.channels.setHidden(channelId("a"), true)
        assertEquals(emptyList<String>(), data.feedIds())
        val before = data.youTube.count("playlistItems")
        sync()
        assertEquals(before, data.youTube.count("playlistItems"))
    }

    @Test
    fun `одновременные обновления выполняются один раз`() = runTest {
        data.connect()
        data.publish("a", "one")
        val before = data.youTube.count("subscriptions")
        data.youTube.intercept = {
            Thread.sleep(100)
            null
        }
        List(3) { async { sync() } }.awaitAll()
        assertEquals(1, data.youTube.count("subscriptions") - before)
    }

    @Test
    fun `автообновление не чаще раза в час, ручное всегда`() = runTest {
        data.connect()
        data.publish("a", "one")
        assertNotNull(data.refresh.automatic())
        data.clock.advance(Duration.ofMinutes(59))
        assertNull(data.refresh.automatic())
        assertTrue(data.refresh.manual() is Outcome.Success)
        data.clock.advance(Duration.ofMinutes(60))
        assertNotNull(data.refresh.automatic())
    }

    @Test
    fun `перевод часов назад не останавливает автообновление`() = runTest {
        data.connect()
        data.publish("a", "one")
        data.refresh.automatic()
        data.clock.advance(Duration.ofHours(-5))
        assertNotNull(data.refresh.automatic())
    }

    @Test
    fun `после замены неверного ключа лента обновляется сразу`() = runTest {
        data.connect()
        data.publish("a", "one")
        data.youTube.intercept = { FakeYouTube.error(400, "keyInvalid") }
        assertEquals(Outcome.Failure(AppError.INVALID_KEY), data.refresh.automatic())
        assertNull("со старым ключом час ждём", data.refresh.automatic())

        data.youTube.intercept = { null }
        data.connect()
        assertNull(data.synchronizer.status.first().error)
        assertEquals(Outcome.Success(SyncReport(1, 0)), data.refresh.automatic())
    }

    @Test
    fun `без настройки возвращается NOT_CONFIGURED`() = runTest {
        assertEquals(Outcome.Failure(AppError.NOT_CONFIGURED), sync())
    }
}
