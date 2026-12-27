package app.moyalenta.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.channels.ui.ChannelsViewModel
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.feed.domain.FeedFilter
import app.moyalenta.history.ui.HistoryViewModel
import app.moyalenta.onboarding.ui.ConnectViewModel
import app.moyalenta.settings.ui.SettingsMessage
import app.moyalenta.settings.ui.SettingsViewModel
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeYouTube
import app.moyalenta.testing.FakeYouTube.Companion.KEY
import app.moyalenta.testing.FakeYouTube.Companion.channelId
import app.moyalenta.testing.MainDispatcherRule
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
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
class ScreensViewModelTest {
    @get:Rule(order = 0)
    val main = MainDispatcherRule()

    @get:Rule(order = 1)
    val data = DataLayer()

    @Test
    fun `подключение показывает ошибку, затем успех и забывает ключ`() = runTest {
        val vm = data.track(ConnectViewModel(data.account, data.google))
        assertFalse(vm.state.value.canSubmit)
        vm.onKey(" $KEY ")
        vm.onChannel("@me")
        data.youTube.intercept = { FakeYouTube.error(400, "keyInvalid") }
        vm.onSubmit()
        assertEquals(AppError.INVALID_KEY, vm.state.first { it.error != null }.error)
        assertFalse(vm.state.value.toString().contains(KEY))

        data.youTube.intercept = { null }
        vm.onKey(KEY)
        assertNull(vm.state.value.error)
        vm.onSubmit()
        assertEquals("", vm.state.first { it.connected }.apiKey)
    }

    @Test
    fun `история ищет кириллицу без учёта регистра, возврат отменяется с прежней датой`() = runTest {
        data.connect()
        val one = data.publish("a", "one")
        val two = data.publish("b", "two")
        data.youTube.videos[1] = data.youTube.videos[1].copy(title = "Готовим БОРЩ")
        data.synchronizer.sync()
        data.watched.markWatched(one, Instant.ofEpochMilli(1))
        data.watched.markWatched(two, Instant.ofEpochMilli(2))
        val vm = data.track(HistoryViewModel(data.watched, Dispatchers.Default))
        assertEquals(listOf(two, one), vm.state.first { it.videos.size == 2 }.videos.map { it.video.id })

        vm.onQuery("борщ")
        val found = vm.state.first { it.videos.size == 1 }.videos.single()
        assertEquals(two, found.video.id)

        vm.onReturn(found)
        vm.state.first { it.videos.isEmpty() && it.undo != null }
        assertEquals(listOf(two), data.feedIds())
        vm.onUndo()
        assertEquals(Instant.ofEpochMilli(2), vm.state.first { it.videos.size == 1 }.videos.single().watchedAt)
    }

    @Test
    fun `каналы закрепляются, ищутся и скрываются вместе с фильтром`() = runTest {
        data.connect()
        data.publish("a", "one")
        data.publish("b", "two")
        data.synchronizer.sync()
        val filter = FeedFilter()
        val vm = data.track(ChannelsViewModel(data.channels, filter, Dispatchers.Default))
        val last = vm.state.first { it.channels.size == 2 }.channels.last()
        vm.onTogglePinned(last)
        assertEquals(last.id, vm.state.first { state -> state.channels.any { it.pinned } }.channels.first().id)

        vm.onQuery("КАНАЛ ${channelId("a")}")
        assertEquals(channelId("a"), vm.state.first { it.channels.size == 1 }.channels.single().id)

        vm.onShowInFeed(last)
        assertEquals(last.id, filter.channelId.value)
        vm.onToggleHidden(last)
        assertNull(filter.channelId.value)
    }

    @Test
    fun `настройки сохраняются, экспорт и импорт проходят через файл`() = runTest {
        data.connect()
        data.watched.markWatched(FakeYouTube.videoId("seen"))
        val vm = data.track(SettingsViewModel(data.settings, data.backup, data.feed, data.account, data.quota))
        vm.onTheme(ThemeMode.LIGHT)
        vm.onRefreshHours(6)
        val saved = vm.state.first { it.settings.refreshHours == 6 && it.account != null }
        assertEquals(ThemeMode.LIGHT, saved.settings.theme)
        assertEquals(2, saved.quotaUsed)

        val file = File(data.context.cacheDir, "backup.json").apply { writeText("x".repeat(5_000)) }
        val uri = "file://" + file.path
        vm.onExport(uri)
        assertEquals(SettingsMessage.Exported, vm.state.first { it.message != null }.message)
        assertFalse(file.readText().contains(KEY))
        vm.onImport(uri)
        assertTrue(vm.state.first { it.message is SettingsMessage.Imported }.message is SettingsMessage.Imported)

        file.writeText("чужой файл")
        vm.onImport(uri)
        assertEquals(
            SettingsMessage.Failed(AppError.BAD_BACKUP),
            vm.state.first { it.message is SettingsMessage.Failed }.message,
        )
    }
}
