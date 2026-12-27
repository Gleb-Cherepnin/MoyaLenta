package app.moyalenta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.settings.domain.AccountRepository
import app.moyalenta.settings.domain.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** null, пока настройки читаются с диска: в это время виден splash. */
data class MainUiState(val theme: ThemeMode, val connected: Boolean)

@HiltViewModel
class MainViewModel @Inject constructor(settings: SettingsRepository, account: AccountRepository) : ViewModel() {
    val state: StateFlow<MainUiState?> = combine(settings.settings, account.account) { settings, account ->
        MainUiState(settings.theme, connected = account != null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
