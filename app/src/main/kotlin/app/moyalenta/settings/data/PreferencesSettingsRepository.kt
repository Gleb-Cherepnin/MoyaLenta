package app.moyalenta.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.settings.domain.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class PreferencesSettingsRepository @Inject constructor(private val store: DataStore<Preferences>) :
    SettingsRepository {
    override val settings: Flow<AppSettings> = store.data.map { it.toSettings() }.distinctUntilChanged()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val new = transform(prefs.toSettings())
            prefs[HIDE_SHORTS] = new.hideShorts
            prefs[THEME] = new.theme.name
            prefs[REFRESH_HOURS] = new.refreshHours
            prefs[NOTIFICATIONS] = new.notifications
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val default = AppSettings()
        return AppSettings(
            hideShorts = this[HIDE_SHORTS] ?: default.hideShorts,
            theme = ThemeMode.entries.find { it.name == this[THEME] } ?: default.theme,
            refreshHours = this[REFRESH_HOURS] ?: default.refreshHours,
            notifications = this[NOTIFICATIONS] ?: default.notifications,
        )
    }

    private companion object {
        val HIDE_SHORTS = booleanPreferencesKey("hide_shorts")
        val THEME = stringPreferencesKey("theme")
        val REFRESH_HOURS = intPreferencesKey("refresh_hours")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
    }
}
