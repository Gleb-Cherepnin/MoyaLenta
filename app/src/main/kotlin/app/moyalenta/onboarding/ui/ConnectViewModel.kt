package app.moyalenta.onboarding.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val apiKey: String = "",
    val channel: String = "",
    /** Ключ уже сохранён, поле можно не заполнять. */
    val hasSavedKey: Boolean = false,
    val checking: Boolean = false,
    val error: AppError? = null,
    val connected: Boolean = false,
) {
    val canSubmit: Boolean get() = !checking && channel.isNotBlank() && (hasSavedKey || apiKey.isNotBlank())

    /** Без ключа: состояние может попасть в лог или отчёт об ошибке. */
    override fun toString(): String = "ConnectUiState(channel=$channel, checking=$checking, error=$error)"
}

@HiltViewModel
class ConnectViewModel @Inject constructor(private val account: AccountRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ConnectUiState())
    val state: StateFlow<ConnectUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = account.account.first() ?: return@launch
            val hasKey = account.credentials() is Outcome.Success
            mutableState.update { it.copy(channel = it.channel.ifEmpty { saved.handle }, hasSavedKey = hasKey) }
        }
    }

    fun onKey(value: String) = mutableState.update { it.copy(apiKey = value.trim(), error = null) }

    fun onChannel(value: String) = mutableState.update { it.copy(channel = value, error = null) }

    fun onSubmit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.update { it.copy(checking = true, error = null) }
        viewModelScope.launch {
            val result = account.connect(current.apiKey, current.channel)
            mutableState.update {
                when (result) {
                    is Outcome.Success -> it.copy(apiKey = "", checking = false, connected = true)
                    is Outcome.Failure -> it.copy(checking = false, error = result.error)
                }
            }
        }
    }
}
