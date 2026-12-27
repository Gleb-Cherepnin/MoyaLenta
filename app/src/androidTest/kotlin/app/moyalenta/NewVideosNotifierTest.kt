package app.moyalenta

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moyalenta.core.model.Video
import app.moyalenta.core.notifications.SystemNewVideosNotifier
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NewVideosNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun allow() {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
            .close()
        Thread.sleep(SETTLE_MS)
    }

    @Test
    fun groupsVideosUnderSummary() {
        val videos = List(3) {
            Video("id$it", "c", "Канал $it", "Новое видео $it", null, Instant.now(), Duration.ofMinutes(10), false)
        }
        SystemNewVideosNotifier(context).show(videos)
        Thread.sleep(SETTLE_MS)

        val active = manager.activeNotifications.map { it.notification }
        assertEquals(4, active.size)
        assertEquals(1, active.map { it.group }.distinct().size)
        val summary = active.single { it.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
        assertEquals("3 новых видео", summary.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertTrue(active.all { it.contentIntent != null })
    }

    private companion object {
        const val SETTLE_MS = 1_000L
    }
}
