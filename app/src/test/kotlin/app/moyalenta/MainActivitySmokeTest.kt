package app.moyalenta

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 36])
class MainActivitySmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `первый запуск предлагает вход через Google, свой ключ спрятан за кнопкой`() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Войти через Google").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Ключ YouTube API").assertDoesNotExist()
        compose.onNodeWithText("Подключить свой ключ YouTube API").performScrollTo().performClick()
        compose.onNodeWithText("Проверить и подключить").performScrollTo().assertIsDisplayed()
    }
}
