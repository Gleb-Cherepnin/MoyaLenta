package app.moyalenta.core

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moyalenta.core.database.AppDatabase
import app.moyalenta.core.database.AppDatabase.Companion.MIGRATION_1_2
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val file = ApplicationProvider.getApplicationContext<android.content.Context>()
        .getDatabasePath("migration.db").also { it.parentFile?.mkdirs() }

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        file,
        AndroidSQLiteDriver(),
        AppDatabase::class,
    )

    @Test
    fun `обновление с версии 1 сохраняет просмотренное и не шлёт старые уведомления`() = runTest {
        helper.createDatabase(1).apply {
            execSQL(
                "INSERT INTO channels(id, title, subscribed, hidden, pinned, feedFrom) " +
                    "VALUES ('c', 'Канал', 1, 0, 1, 0)",
            )
            listOf("seen", "new").forEach {
                execSQL(
                    "INSERT INTO videos(id, channelId, channelTitle, title, publishedAt, isLive, fetchedAt) " +
                        "VALUES ('$it', 'c', 'Канал', 'Видео', 1, 0, 1)",
                )
            }
            execSQL("INSERT INTO watched(videoId, watchedAt) VALUES ('seen', 5)")
            close()
        }
        helper.runMigrationsAndValidate(2, listOf(MIGRATION_1_2)).close()

        val db = Room.databaseBuilder<AppDatabase>(ApplicationProvider.getApplicationContext(), file.name)
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(MIGRATION_1_2)
            .build()
        assertEquals(listOf("new"), db.videoDao().observeFeed().first().map { it.id })
        assertEquals(5L, db.watchedDao().observeHistory().first().single().watchedAt)
        assertTrue(db.channelDao().getAll().single().pinned)
        assertTrue(db.videoDao().unnotified().isEmpty())
        db.close()
    }
}
