package app.moyalenta.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.core.model.Account
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.core.network.QuotaTracker
import app.moyalenta.feed.domain.FeedRepository
import app.moyalenta.settings.domain.AccountRepository
import app.moyalenta.settings.domain.BackupRepository
import app.moyalenta.settings.domain.ImportReport
import app.moyalenta.settings.domain.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsMessage {
    data object Exported : SettingsMessage

    data class Imported(val report: ImportReport) : SettingsMessage

    data class Failed(val error: AppError) : SettingsMessage
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val account: Account? = null,
    val quotaUsed: Int = 0,
    val message: SettingsMessage? = null,
    val notificationsDenied: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backup: BackupRepository,
    private val feed: FeedRepository,
    private val account: AccountRepository,
    quota: QuotaTracker,
) : ViewModel() {
    private data class Local(val message: SettingsMessage? = null, val denied: Boolean = false)

    private val local = MutableStateFlow(Local())

    val state: StateFlow<SettingsUiState> =
        combine(settings.settings, account.account, quota.observeUsedToday(), local) { settings, account, used, local ->
            SettingsUiState(settings, account, used, local.message, local.denied)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    fun onSignOut() {
        viewModelScope.launch { account.disconnect() }
    }

    fun onHideShorts(value: Boolean) = update { it.copy(hideShorts = value) }

    fun onTheme(value: ThemeMode) = update { it.copy(theme = value) }

    fun onRefreshHours(value: Int) = update { it.copy(refreshHours = value) }

    fun onNotifications(enabled: Boolean) {
        local.value = Local()
        viewModelScope.launch {
            // Уведомляем только о том, что выйдет после включения.
            if (enabled) feed.markAllSeen()
            settings.update { it.copy(notifications = enabled) }
        }
    }

    fun onNotificationsDenied() {
        local.value = Local(denied = true)
    }

    fun onExport(uri: String) {
        viewModelScope.launch {
            local.value = when (val result = backup.exportTo(uri)) {
                is Outcome.Success -> Local(SettingsMessage.Exported)
                is Outcome.Failure -> Local(SettingsMessage.Failed(result.error))
            }
        }
    }

    fun onImport(uri: String) {
        viewModelScope.launch {
            local.value = when (val result = backup.importFrom(uri)) {
                is Outcome.Success -> Local(SettingsMessage.Imported(result.value))
                is Outcome.Failure -> Local(SettingsMessage.Failed(result.error))
            }
        }
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(transform) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
