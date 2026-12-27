package app.moyalenta.settings.domain

import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.network.ApiAuth
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun update(transform: (AppSettings) -> AppSettings)
}

data class Credentials(val auth: ApiAuth, val channelId: String)

interface AccountRepository {
    val account: Flow<Account?>

    /** [renew]: прежний токен Google отклонён, нужен новый. На свой ключ не влияет. */
    suspend fun credentials(renew: Boolean = false): Outcome<Credentials>

    /** Проверяет ключ и канал в YouTube и сохраняет их, только если всё в порядке. Пустой ключ: оставить прежний. */
    suspend fun connect(apiKey: String, channel: String): Outcome<Account>

    /** Подключает канал того, кому Google выдал токен. Сам токен не сохраняется. */
    suspend fun connectGoogle(accessToken: String): Outcome<Account>

    /** Забывает аккаунт и ключ. Просмотренное и настройки остаются. */
    suspend fun disconnect()
}

data class ImportReport(val watched: Int, val channels: Int)

interface BackupRepository {
    suspend fun exportTo(uri: String): Outcome<Unit>

    suspend fun importFrom(uri: String): Outcome<ImportReport>
}
