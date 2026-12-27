package app.moyalenta.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.moyalenta.core.database.SyncDao
import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.flatMap
import app.moyalenta.core.model.map
import app.moyalenta.core.network.ChannelRef
import app.moyalenta.core.network.QuotaTracker
import app.moyalenta.core.network.YouTubeDataSource
import app.moyalenta.core.security.ApiKeyCipher
import app.moyalenta.settings.domain.AccountRepository
import app.moyalenta.settings.domain.Credentials
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class DefaultAccountRepository @Inject constructor(
    private val store: DataStore<Preferences>,
    private val cipher: ApiKeyCipher,
    private val remote: YouTubeDataSource,
    private val quota: QuotaTracker,
    private val syncDao: SyncDao,
) : AccountRepository {
    override val account: Flow<Account?> = store.data.map { it.toAccount() }.distinctUntilChanged()

    override suspend fun credentials(): Outcome<Credentials> {
        val prefs = store.data.first()
        val account = prefs.toAccount()
        val encrypted = prefs[API_KEY]
        if (account == null || encrypted == null) return Outcome.Failure(AppError.NOT_CONFIGURED)
        val key = cipher.decrypt(encrypted) ?: return Outcome.Failure(AppError.KEY_UNAVAILABLE)
        return Outcome.Success(Credentials(key, account.channelId))
    }

    override suspend fun connect(apiKey: String, channel: String): Outcome<Account> {
        val typed = apiKey.trim()
        val saved = (credentials() as? Outcome.Success)?.value?.apiKey
        val key = typed.ifEmpty { saved.orEmpty() }
        val ref = ChannelRef.parse(channel)
        return when {
            !KEY_FORMAT.matches(key) -> Outcome.Failure(AppError.INVALID_KEY)

            ref == null -> Outcome.Failure(AppError.CHANNEL_NOT_FOUND)

            else -> {
                if (key != saved) quota.reset()
                verify(key, ref).map { account -> account.also { save(it, key) } }
            }
        }
    }

    private suspend fun verify(key: String, ref: ChannelRef): Outcome<Account> =
        remote.findChannel(key, ref).flatMap { found ->
            remote.checkSubscriptions(key, found.id).map {
                Account(
                    channelId = found.id,
                    title = found.snippet?.title.orEmpty(),
                    handle = found.snippet?.customUrl ?: found.id,
                )
            }
        }

    private suspend fun save(account: Account, key: String) {
        val encrypted = cipher.encrypt(key)
        // Прежние ошибки и отметки времени относились к старому подключению.
        syncDao.clearState()
        store.edit {
            it[API_KEY] = encrypted
            it[CHANNEL_ID] = account.channelId
            it[CHANNEL_TITLE] = account.title
            it[CHANNEL_HANDLE] = account.handle
        }
    }

    private fun Preferences.toAccount(): Account? = this[CHANNEL_ID]?.let { id ->
        Account(id, this[CHANNEL_TITLE].orEmpty(), this[CHANNEL_HANDLE] ?: id)
    }

    private companion object {
        /** Только то, что можно безопасно положить в HTTP-заголовок. Сам ключ проверяет YouTube. */
        val KEY_FORMAT = Regex("[A-Za-z0-9._-]{20,200}")
        val API_KEY = stringPreferencesKey("api_key_encrypted")
        val CHANNEL_ID = stringPreferencesKey("channel_id")
        val CHANNEL_TITLE = stringPreferencesKey("channel_title")
        val CHANNEL_HANDLE = stringPreferencesKey("channel_handle")
    }
}
