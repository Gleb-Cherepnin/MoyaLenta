package app.moyalenta.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.moyalenta.core.database.SyncDao
import app.moyalenta.core.google.GoogleAccess
import app.moyalenta.core.google.GoogleAuthorizer
import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.flatMap
import app.moyalenta.core.model.map
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.core.network.ChannelDto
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
    private val google: GoogleAuthorizer,
) : AccountRepository {
    override val account: Flow<Account?> = store.data.map { it.toAccount() }.distinctUntilChanged()

    override suspend fun credentials(renew: Boolean): Outcome<Credentials> {
        val prefs = store.data.first()
        val account = prefs.toAccount() ?: return Outcome.Failure(AppError.NOT_CONFIGURED)
        val auth = if (account.google) googleAuth(renew) else savedKey(prefs)
        return auth.map { Credentials(it, account.channelId) }
    }

    private suspend fun googleAuth(renew: Boolean): Outcome<ApiAuth> {
        val current = google.authorize()
        val access = if (renew && current is GoogleAccess.Granted) {
            google.forget(current.accessToken)
            google.authorize()
        } else {
            current
        }
        return when (access) {
            is GoogleAccess.Granted -> Outcome.Success(ApiAuth.Google(access.accessToken))

            is GoogleAccess.Failed -> Outcome.Failure(access.error)

            // Экран согласия из фона не показать: человек войдёт сам, когда откроет приложение.
            is GoogleAccess.NeedsConsent, GoogleAccess.Cancelled -> Outcome.Failure(AppError.SIGN_IN_REQUIRED)
        }
    }

    private fun savedKey(prefs: Preferences): Outcome<ApiAuth.Key> {
        val encrypted = prefs[API_KEY] ?: return Outcome.Failure(AppError.NOT_CONFIGURED)
        val key = cipher.decrypt(encrypted) ?: return Outcome.Failure(AppError.KEY_UNAVAILABLE)
        return Outcome.Success(ApiAuth.Key(key))
    }

    override suspend fun connect(apiKey: String, channel: String): Outcome<Account> {
        val typed = apiKey.trim()
        val saved = (savedKey(store.data.first()) as? Outcome.Success)?.value?.value
        val key = typed.ifEmpty { saved.orEmpty() }
        val ref = ChannelRef.parse(channel)
        return when {
            !KEY_FORMAT.matches(key) -> Outcome.Failure(AppError.INVALID_KEY)

            ref == null -> Outcome.Failure(AppError.CHANNEL_NOT_FOUND)

            else -> {
                if (key != saved) quota.reset()
                val auth = ApiAuth.Key(key)
                remote.findChannel(auth, ref).flatMap { finish(auth, it) }
            }
        }
    }

    override suspend fun connectGoogle(accessToken: String): Outcome<Account> {
        if (store.data.first().toAccount()?.google != true) quota.reset()
        val auth = ApiAuth.Google(accessToken)
        return remote.myChannel(auth).flatMap { finish(auth, it) }
    }

    override suspend fun disconnect() {
        syncDao.clearState()
        store.edit { it.forgetAccount() }
    }

    private suspend fun finish(auth: ApiAuth, channel: ChannelDto): Outcome<Account> =
        remote.checkSubscriptions(auth, channel.id).map {
            Account(
                channelId = channel.id,
                title = channel.snippet?.title.orEmpty(),
                handle = channel.snippet?.customUrl ?: channel.id,
                google = auth is ApiAuth.Google,
            ).also { save(it, auth) }
        }

    private suspend fun save(account: Account, auth: ApiAuth) {
        val encrypted = (auth as? ApiAuth.Key)?.let { cipher.encrypt(it.value) }
        // Прежние ошибки и отметки времени относились к старому подключению.
        syncDao.clearState()
        store.edit {
            it.forgetAccount()
            if (encrypted != null) it[API_KEY] = encrypted
            it[GOOGLE] = account.google
            it[CHANNEL_ID] = account.channelId
            it[CHANNEL_TITLE] = account.title
            it[CHANNEL_HANDLE] = account.handle
        }
    }

    private fun MutablePreferences.forgetAccount() {
        listOf(API_KEY, GOOGLE, CHANNEL_ID, CHANNEL_TITLE, CHANNEL_HANDLE).forEach { remove(it) }
    }

    private fun Preferences.toAccount(): Account? = this[CHANNEL_ID]?.let { id ->
        Account(id, this[CHANNEL_TITLE].orEmpty(), this[CHANNEL_HANDLE] ?: id, google = this[GOOGLE] ?: false)
    }

    private companion object {
        /** Только то, что можно безопасно положить в HTTP-заголовок. Сам ключ проверяет YouTube. */
        val KEY_FORMAT = Regex("[A-Za-z0-9._-]{20,200}")
        val API_KEY = stringPreferencesKey("api_key_encrypted")
        val GOOGLE = booleanPreferencesKey("google_sign_in")
        val CHANNEL_ID = stringPreferencesKey("channel_id")
        val CHANNEL_TITLE = stringPreferencesKey("channel_title")
        val CHANNEL_HANDLE = stringPreferencesKey("channel_handle")
    }
}
