package app.moyalenta.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        ChannelEntity::class,
        VideoEntity::class,
        WatchedEntity::class,
        QuotaUsageEntity::class,
        SyncStateEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao

    abstract fun videoDao(): VideoDao

    abstract fun watchedDao(): WatchedDao

    abstract fun syncDao(): SyncDao

    companion object {
        const val NAME = "moyalenta.db"
    }
}
