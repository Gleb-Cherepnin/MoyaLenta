package app.moyalenta.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

@Database(
    entities = [
        ChannelEntity::class,
        VideoEntity::class,
        WatchedEntity::class,
        QuotaUsageEntity::class,
        SyncStateEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao

    abstract fun videoDao(): VideoDao

    abstract fun watchedDao(): WatchedDao

    abstract fun syncDao(): SyncDao

    companion object {
        const val NAME = "moyalenta.db"

        /** Уведомления: уже загруженные видео считаем показанными, чтобы не прислать их все разом. */
        val MIGRATION_1_2 = Migration(1, 2) { connection ->
            connection.execSQL("ALTER TABLE videos ADD COLUMN notified INTEGER NOT NULL DEFAULT 0")
            connection.execSQL("UPDATE videos SET notified = 1")
        }
    }
}
