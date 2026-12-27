package app.moyalenta.feed

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.designsystem.MoyaLentaTheme
import app.moyalenta.feed.domain.FeedFilter
import app.moyalenta.feed.ui.FeedRoute
import app.moyalenta.feed.ui.FeedViewModel
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeNetwork
import app.moyalenta.testing.FakeNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Главный сценарий на настоящей базе: увидел, убрал, отменил, открыл, обновил. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "ru-w411dp-h891dp")
class FeedScenarioTest {
    @get:Rule(order = 0)
    val data = DataLayer()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var id: String

    private fun launch() {
        runBlocking {
            data.connect()
            id = data.publish("a", "one")
            data.synchronizer.sync()
        }
        val viewModel = data.track(
            FeedViewModel(
                data.feed, data.watched, data.settings, data.refresh, FeedFilter(), FakeNotifier(),
                FakeNetwork(),
                data.channels, data.synchronizer, Dispatchers.Default,
            ),
        )
        compose.setContent { MoyaLentaTheme { FeedRoute(onSettings = {}, viewModel = viewModel) } }
        awaitText(title)
    }

    private val title get() = "Видео $id"

    private fun awaitText(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitGone(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    @Test
    fun `просмотрел, отменил, смахнул, обновил`() {
        launch()
        compose.onNodeWithText("Просмотрел").performClick()
        awaitGone(title)
        awaitText("Всё просмотрено")

        compose.onNodeWithText("Отменить").performClick()
        awaitText(title)
        compose.onNodeWithText("Перейти").assertIsDisplayed()

        compose.onNodeWithText(title).performTouchInput { swipeLeft() }
        awaitGone(title)
        runBlocking { data.synchronizer.sync() }
        compose.waitForIdle()
        awaitText("Всё просмотрено")
        compose.onNodeWithText(title).assertDoesNotExist()
    }

    @Test
    fun `перейти открывает YouTube и убирает видео`() {
        launch()
        compose.onNodeWithText("Перейти").performClick()
        awaitGone(title)
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.youtube.com/watch?v=$id", intent.dataString)
        assertEquals("com.google.android.youtube", intent.`package`)
        compose.onNodeWithText("Отменить").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
