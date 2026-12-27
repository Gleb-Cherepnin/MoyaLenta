package app.moyalenta.onboarding.ui

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.core.google.GoogleAccess
import app.moyalenta.core.google.GoogleAuthorizer
import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.settings.domain.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConnectUiState(
    /** Раскрыта форма своего ключа. По умолчанию предлагаем вход через Google. */
    val ownKey: Boolean = false,
    val apiKey: String = "",
    val channel: String = "",
    /** Ключ уже сохранён, поле можно не заполнять. */
    val hasSavedKey: Boolean = false,
    val checking: Boolean = false,
    val error: AppError? = null,
    /** Ответ Google дословно, если он что-то объясняет. */
    val errorDetails: String? = null,
    val connected: Boolean = false,
    /** Экран Google, который нужно показать. */
    val consent: PendingIntent? = null,
) {
    val canSubmit: Boolean get() = !checking && channel.isNotBlank() && (hasSavedKey || apiKey.isNotBlank())

    /** Без ключа: состояние может попасть в лог или отчёт об ошибке. */
    override fun toString(): String = "ConnectUiState(channel=$channel, checking=$checking, error=$error)"
}

@HiltViewModel
class ConnectViewModel @Inject constructor(
    private val account: AccountRepository,
    private val google: GoogleAuthorizer,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ConnectUiState())
    val state: StateFlow<ConnectUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = account.account.first() ?: return@launch
            if (saved.google) return@launch
            val hasKey = account.credentials() is Outcome.Success
            mutableState.update {
                it.copy(ownKey = true, channel = it.channel.ifEmpty { saved.handle }, hasSavedKey = hasKey)
            }
        }
    }

    fun onOwnKey() = mutableState.update { it.copy(ownKey = !it.ownKey, error = null, errorDetails = null) }

    fun onKey(value: String) = mutableState.update { it.copy(apiKey = value.trim(), error = null, errorDetails = null) }

    fun onChannel(value: String) = mutableState.update { it.copy(channel = value, error = null, errorDetails = null) }

    fun onSubmit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.update { it.copy(checking = true, error = null, errorDetails = null) }
        viewModelScope.launch { finish(account.connect(current.apiKey, current.channel)) }
    }

    fun onGoogle() {
        if (mutableState.value.checking) return
        mutableState.update { it.copy(checking = true, error = null, errorDetails = null) }
        viewModelScope.launch { handle(google.authorize(chooseAccount = true)) }
    }

    /** Экран Google открыт. Пока он сверху, «Проверяю…» остаётся. */
    fun onConsentShown() = mutableState.update { it.copy(consent = null) }

    fun onConsentResult(data: Intent?) {
        // Систему могли попросить пересоздать приложение, пока человек был на экране Google.
        mutableState.update { it.copy(checking = true, error = null, errorDetails = null) }
        viewModelScope.launch { handle(google.fromResult(data)) }
    }

    private suspend fun handle(access: GoogleAccess) {
        when (access) {
            is GoogleAccess.Granted -> finish(account.connectGoogle(access.accessToken))

            is GoogleAccess.NeedsConsent -> mutableState.update { it.copy(consent = access.screen) }

            is GoogleAccess.Failed -> mutableState.update {
                it.copy(checking = false, error = access.error, errorDetails = access.details)
            }

            GoogleAccess.Cancelled -> mutableState.update { it.copy(checking = false) }
        }
    }

    private fun finish(result: Outcome<Account>) = mutableState.update {
        when (result) {
            is Outcome.Success -> it.copy(apiKey = "", checking = false, connected = true)
            is Outcome.Failure -> it.copy(checking = false, error = result.error)
        }
    }
}
