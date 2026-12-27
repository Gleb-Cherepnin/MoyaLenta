package app.moyalenta

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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
    fun `первый запуск с графом Hilt показывает подключение`() {
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ключ YouTube API").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Проверить и подключить").assertIsDisplayed()
    }
}
