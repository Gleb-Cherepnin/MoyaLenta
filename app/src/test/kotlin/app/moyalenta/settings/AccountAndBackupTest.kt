package app.moyalenta.settings

import androidx.datastore.preferences.core.Preferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.settings.domain.ImportReport
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeYouTube
import app.moyalenta.testing.FakeYouTube.Companion.KEY
import app.moyalenta.testing.FakeYouTube.Companion.channelId
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountAndBackupTest {
    @get:Rule
    val data = DataLayer()

    @Test
    fun `подключение сохраняет зашифрованный ключ и ID канала`() = runTest {
        data.connect()
        val credentials = (data.account.credentials() as Outcome.Success).value
        assertEquals(KEY, (credentials.auth as ApiAuth.Key).value)
        assertEquals(FakeYouTube.ME, credentials.channelId)
        assertFalse(data.store.data.first().asMap().values.any { it == KEY })
        assertFalse(credentials.toString().contains(KEY))
    }

    @Test
    fun `неудачная проверка ничего не сохраняет`() = runTest {
        data.youTube.intercept = {
            FakeYouTube.error(403, "subscriptionForbidden").takeIf { _ -> it.url.encodedPath.endsWith("subscriptions") }
        }
        assertEquals(Outcome.Failure(AppError.SUBSCRIPTIONS_PRIVATE), data.account.connect(KEY, "@me"))
        assertNull(data.account.account.first())
        assertEquals(emptyMap<Preferences.Key<*>, Any>(), data.store.data.first().asMap())
    }

    @Test
    fun `ошибки ввода и неизвестный канал`() = runTest {
        assertEquals(Outcome.Failure(AppError.INVALID_KEY), data.account.connect("ключ", "@me"))
        assertEquals(Outcome.Failure(AppError.CHANNEL_NOT_FOUND), data.account.connect(KEY, "a b"))
        assertTrue("заведомо неверный ввод не тратит квоту", data.youTube.requests.isEmpty())
        assertEquals(Outcome.Failure(AppError.CHANNEL_NOT_FOUND), data.account.connect(KEY, "@nobody"))
    }

    @Test
    fun `пустой ключ оставляет прежний, утрата Keystore просит ввести заново`() = runTest {
        data.connect()
        assertTrue(data.account.connect("", FakeYouTube.ME) is Outcome.Success)
        assertEquals(KEY, ((data.account.credentials() as Outcome.Success).value.auth as ApiAuth.Key).value)
        data.cipher.broken = true
        assertEquals(Outcome.Failure(AppError.KEY_UNAVAILABLE), data.account.credentials())
    }

    @Test
    fun `экспорт не содержит ключ, импорт восстанавливает просмотры`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        data.synchronizer.sync()
        data.watched.markWatched(id, Instant.ofEpochMilli(42))
        data.channels.setPinned(channelId("a"), true)
        data.settings.update { it.copy(hideShorts = true, theme = ThemeMode.LIGHT, notifications = true) }
        val exported = data.backup.export()
        assertFalse(exported.contains(KEY))
        assertFalse(exported.contains(KEY.reversed()))

        data.watched.returnToFeed(id)
        data.channels.setPinned(channelId("a"), false)
        data.settings.update { it.copy(hideShorts = false, theme = ThemeMode.DARK) }

        assertEquals(Outcome.Success(ImportReport(1, 1)), data.backup.import(exported))
        assertEquals(emptyList<String>(), data.feedIds())
        assertEquals(Instant.ofEpochMilli(42), data.watched.observeHistory().first().single().watchedAt)
        assertTrue(data.channels.observeChannels().first().single().pinned)
        assertEquals(ThemeMode.LIGHT, data.settings.settings.first().theme)
    }

    @Test
    fun `импорт до первой синхронизации подхватывается, история получает метаданные`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        val gone = FakeYouTube.videoId("gone")
        val json = """{"version":1,"watched":[{"id":"$id","at":1},{"id":"$gone","at":2}],
            "channels":[{"id":"${channelId("a")}","pinned":true}]}"""
        assertTrue(data.backup.import(json) is Outcome.Success)
        assertTrue(data.synchronizer.sync() is Outcome.Success)
        assertEquals(emptyList<String>(), data.feedIds())
        assertEquals(listOf(id), data.watched.observeHistory().first().map { it.video.id })
        assertTrue(data.channels.observeChannels().first().single().pinned)

        val before = data.youTube.count("videos")
        data.synchronizer.sync()
        assertEquals("удалённое видео больше не запрашивается", before, data.youTube.count("videos"))
    }

    @Test
    fun `чужие и повреждённые файлы отклоняются без изменений`() = runTest {
        listOf(
            "",
            "{}",
            "[1]",
            """{"version":99}""",
            """{"version":1,"watched":[{"id":"'; DROP","at":1}]}""",
            """{"version":1,"settings":{"refreshHours":-5}}""",
        ).forEach { assertEquals(it, Outcome.Failure(AppError.BAD_BACKUP), data.backup.import(it)) }
        assertTrue(data.db.watchedDao().getAll().isEmpty())
    }
}
