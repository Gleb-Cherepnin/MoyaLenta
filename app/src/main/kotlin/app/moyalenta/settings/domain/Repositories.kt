package app.moyalenta.settings.domain

import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.Outcome
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun update(transform: (AppSettings) -> AppSettings)
}

/** toString скрыт, чтобы ключ не утёк в лог через строковое представление. */
class Credentials(val apiKey: String, val channelId: String) {
    override fun toString(): String = "Credentials(channelId=$channelId)"
}

interface AccountRepository {
    val account: Flow<Account?>

    suspend fun credentials(): Outcome<Credentials>

    /** Проверяет ключ и канал в YouTube и сохраняет их, только если всё в порядке. Пустой ключ: оставить прежний. */
    suspend fun connect(apiKey: String, channel: String): Outcome<Account>
}

data class ImportReport(val watched: Int, val channels: Int)

interface BackupRepository {
    suspend fun exportTo(uri: String): Outcome<Unit>

    suspend fun importFrom(uri: String): Outcome<ImportReport>
}
