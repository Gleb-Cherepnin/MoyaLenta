package app.moyalenta.feed

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.model.AppError
import app.moyalenta.feed.domain.FeedFilter
import app.moyalenta.feed.ui.FeedUiState
import app.moyalenta.feed.ui.FeedViewModel
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeNetwork
import app.moyalenta.testing.FakeNotifier
import app.moyalenta.testing.FakeYouTube.Companion.channelId
import app.moyalenta.testing.MainDispatcherRule
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedViewModelTest {
    @get:Rule(order = 0)
    val main = MainDispatcherRule()

    @get:Rule(order = 1)
    val data = DataLayer()

    private val filter = FeedFilter()
    private val network = FakeNetwork()

    private fun viewModel() = data.track(
        FeedViewModel(
            data.feed, data.watched, data.settings, data.refresh, filter, FakeNotifier(),
            network,
            data.channels, data.synchronizer, Dispatchers.Default,
        ),
    )

    private fun FeedUiState.ids() = days.flatMap { day -> day.videos.map { it.id } }

    @Test
    fun `открытие ленты само загружает видео и группирует по дням`() = runTest {
        data.connect()
        val today = data.publish("a", "today", Duration.ofMinutes(5))
        val earlier = data.publish("a", "earlier", Duration.ofDays(3))
        val vm = viewModel()
        vm.onShown()
        val state = vm.state.first { it.count == 2 && !it.refreshing }
        assertEquals(listOf(today, earlier), state.ids())
        assertEquals(2, state.days.size)
    }

    @Test
    fun `просмотрел и отменил`() = runTest {
        data.connect()
        val id = data.publish("a", "one")
        data.synchronizer.sync()
        val vm = viewModel()
        vm.state.first { it.count == 1 }
        vm.onWatched(id)
        assertTrue(vm.state.first { it.count == 0 && it.undo != null }.ids().isEmpty())
        vm.onUndo()
        assertNull(vm.state.first { it.count == 1 }.undo)
        assertEquals(listOf(id), data.feedIds())
    }

    @Test
    fun `отмена возвращает только последнее видео, а таймаут её убирает`() = runTest {
        data.connect()
        val first = data.publish("a", "first", Duration.ofHours(1))
        val second = data.publish("a", "second", Duration.ofHours(2))
        data.synchronizer.sync()
        val vm = viewModel()
        vm.onWatched(first)
        vm.onWatched(second)
        vm.state.first { it.count == 0 && it.undo != null }
        vm.onUndo()
        assertEquals(listOf(second), vm.state.first { it.count == 1 }.ids())
        vm.onWatched(second)
        vm.onMessageTimeout()
        vm.onUndo()
        assertNull(vm.state.first { it.count == 0 && it.undo == null }.undo)
    }

    @Test
    fun `короткие видео скрываются настройкой, неизвестная длительность остаётся`() = runTest {
        data.connect()
        data.publish("a", "short").let { data.youTube.videos[0] = data.youTube.videos[0].copy(duration = "PT3M") }
        val long = data.publish("a", "long", Duration.ofHours(2))
        val live = data.publish("a", "live", Duration.ofHours(3))
        data.youTube.videos[2] = data.youTube.videos[2].copy(duration = "P0D", live = "live")
        data.synchronizer.sync()
        val vm = viewModel()
        assertEquals(3, vm.state.first { it.count > 0 }.count)
        data.settings.update { it.copy(hideShorts = true) }
        assertEquals(listOf(long, live), vm.state.first { it.count == 2 }.ids())
    }

    @Test
    fun `фильтр по каналу`() = runTest {
        data.connect()
        data.publish("a", "one")
        val b = data.publish("b", "two")
        data.synchronizer.sync()
        val vm = viewModel()
        vm.onSelectChannel(channelId("b"))
        val state = vm.state.first { it.count == 1 }
        assertEquals(listOf(b), state.ids())
        assertEquals(channelId("b"), state.selectedChannelId)
    }

    @Test
    fun `ошибка сети видна поверх сохранённой ленты`() = runTest {
        data.connect()
        data.publish("a", "one")
        data.synchronizer.sync()
        data.stopServer()
        val vm = viewModel()
        vm.onRefresh()
        val state = vm.state.first { it.error != null }
        assertEquals(AppError.NO_INTERNET, state.error)
        assertEquals(1, state.count)
    }

    @Test
    fun `после появления связи сорвавшееся обновление доводится до конца`() = runTest {
        data.connect()
        data.publish("a", "one")
        // Обрыв соединения до ответа: для приложения это то же, что отсутствие сети.
        data.youTube.intercept = { MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build() }
        network.online.value = false
        val vm = viewModel()
        vm.onShown()
        assertEquals(AppError.NO_INTERNET, vm.state.first { it.error != null }.error)

        data.youTube.intercept = { null }
        network.online.value = true
        assertEquals(1, vm.state.first { it.error == null && it.count > 0 }.count)
    }

    @Test
    fun `в ручном режиме лента не обновляется сама, кроме первого раза`() = runTest {
        data.connect()
        data.settings.update { it.copy(refreshHours = 0) }
        data.publish("a", "one")
        val vm = viewModel()
        vm.onShown()
        vm.state.first { it.count == 1 && !it.refreshing }
        val before = data.youTube.count("subscriptions")
        data.clock.advance(Duration.ofDays(1))
        vm.onShown()
        // Новый ViewModel: так выглядит холодный старт приложения.
        val restarted = viewModel()
        restarted.onShown()
        restarted.state.first { it.count == 1 }
        vm.onRefresh()
        vm.state.first { it.updatedAt == data.clock.now && !it.refreshing }
        assertEquals("обновило только ручное действие", before + 1, data.youTube.count("subscriptions"))
    }
}
