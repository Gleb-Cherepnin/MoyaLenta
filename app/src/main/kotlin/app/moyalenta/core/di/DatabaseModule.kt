package app.moyalenta.core.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.moyalenta.core.database.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder<AppDatabase>(context, AppDatabase.NAME)
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun channelDao(db: AppDatabase) = db.channelDao()

    @Provides
    fun videoDao(db: AppDatabase) = db.videoDao()

    @Provides
    fun watchedDao(db: AppDatabase) = db.watchedDao()

    @Provides
    fun syncDao(db: AppDatabase) = db.syncDao()
}
