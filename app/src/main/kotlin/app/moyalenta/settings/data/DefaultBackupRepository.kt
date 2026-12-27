package app.moyalenta.settings.data

import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toUri
import app.moyalenta.core.common.IoDispatcher
import app.moyalenta.core.database.ChannelDao
import app.moyalenta.core.database.ChannelFlags
import app.moyalenta.core.database.WatchedDao
import app.moyalenta.core.database.WatchedEntity
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.core.model.flatMap
import app.moyalenta.settings.domain.BackupRepository
import app.moyalenta.settings.domain.ImportReport
import app.moyalenta.settings.domain.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class DefaultBackupRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val watchedDao: WatchedDao,
    private val channelDao: ChannelDao,
    private val settings: SettingsRepository,
    private val codec: BackupCodec,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : BackupRepository {
    override suspend fun exportTo(uri: String): Outcome<Unit> {
        val text = export()
        return withFile {
            // "wt" обрезает файл: иначе хвост старой, более длинной копии испортит JSON.
            openOutputStream(uri.toUri(), "wt")?.bufferedWriter()?.use { it.write(text) }
        }
    }

    override suspend fun importFrom(uri: String): Outcome<ImportReport> =
        withFile { openInputStream(uri.toUri())?.bufferedReader()?.use { it.readText() } }.flatMap { import(it) }

    suspend fun export(): String {
        val current = settings.settings.first()
        return codec.encode(
            BackupDto(
                version = BackupDto.VERSION,
                watched = watchedDao.getAll().map { BackupDto.WatchedDto(it.videoId, it.watchedAt) },
                channels = channelDao.getAll().filter { it.hidden || it.pinned }
                    .map { BackupDto.ChannelFlagsDto(it.id, it.hidden, it.pinned) },
                settings = BackupDto.SettingsDto(current.hideShorts, current.theme.name, current.refreshHours),
            ),
        )
    }

    suspend fun import(text: String): Outcome<ImportReport> {
        val backup = codec.decode(text) ?: return Outcome.Failure(AppError.BAD_BACKUP)
        watchedDao.insertMissing(backup.watched.map { WatchedEntity(it.id, it.at) })
        channelDao.applyFlags(backup.channels.map { ChannelFlags(it.id, it.hidden, it.pinned) })
        settings.update { old ->
            old.copy(
                hideShorts = backup.settings.hideShorts,
                theme = ThemeMode.entries.find { it.name == backup.settings.theme } ?: old.theme,
                refreshHours = backup.settings.refreshHours,
            )
        }
        return Outcome.Success(ImportReport(backup.watched.size, backup.channels.size))
    }

    @Suppress("SwallowedException")
    private suspend fun <T : Any> withFile(block: ContentResolver.() -> T?): Outcome<T> = withContext(io) {
        try {
            context.contentResolver.block()?.let { Outcome.Success(it) } ?: Outcome.Failure(AppError.FILE_ACCESS)
        } catch (e: FileNotFoundException) {
            Outcome.Failure(AppError.FILE_ACCESS)
        } catch (e: IOException) {
            Outcome.Failure(AppError.FILE_ACCESS)
        } catch (e: SecurityException) {
            Outcome.Failure(AppError.FILE_ACCESS)
        }
    }
}
