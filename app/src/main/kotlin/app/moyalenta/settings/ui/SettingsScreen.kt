package app.moyalenta.settings.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.R
import app.moyalenta.core.designsystem.ChoiceChip
import app.moyalenta.core.designsystem.QuietButton
import app.moyalenta.core.designsystem.ScreenTitle
import app.moyalenta.core.designsystem.SectionTitle
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.ThemeMode
import app.moyalenta.core.network.QuotaTracker
import app.moyalenta.core.ui.openLink
import app.moyalenta.core.ui.toText
import java.time.LocalDate

class SettingsActions(
    val onAccount: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onHideShorts: (Boolean) -> Unit = {},
    val onRefreshHours: (Int) -> Unit = {},
    val onNotifications: (Boolean) -> Unit = {},
    val onSystemNotifications: () -> Unit = {},
    val onTheme: (ThemeMode) -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
)

@Composable
fun SettingsRoute(onAccount: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.onNotifications(true) else viewModel.onNotificationsDenied()
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        uri?.let { viewModel.onExport(it.toString()) }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onImport(it.toString()) }
    }
    val actions = remember(viewModel, context, onAccount) {
        SettingsActions(
            onAccount = onAccount,
            onSignOut = viewModel::onSignOut,
            onHideShorts = viewModel::onHideShorts,
            onRefreshHours = viewModel::onRefreshHours,
            onNotifications = { enabled ->
                when {
                    !enabled || NotificationManagerCompat.from(context).areNotificationsEnabled() ->
                        viewModel.onNotifications(enabled)

                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)

                    else -> viewModel.onNotificationsDenied()
                }
            },
            onSystemNotifications = { context.openNotificationSettings() },
            onTheme = viewModel::onTheme,
            onExport = { export.launch("moya-lenta-${LocalDate.now()}.json") },
            // Некоторые файловые менеджеры не узнают JSON и отдают его как поток байтов или текст.
            onImport = { import.launch(arrayOf(JSON_MIME, "application/octet-stream", "text/plain")) },
        )
    }
    SettingsScreen(state, actions)
}

private const val JSON_MIME = "application/json"

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
    )
}

@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = Spacing.contentWidth).padding(horizontal = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            ScreenTitle(stringResource(R.string.settings_title))
            AccountSection(state, actions)
            HorizontalDivider()
            FeedSection(state, actions)
            HorizontalDivider()
            SectionTitle(stringResource(R.string.settings_theme))
            ThemeChoice(state.settings.theme, actions.onTheme)
            HorizontalDivider()
            DataSection(state.message, actions)
            HorizontalDivider()
            AboutSection()
        }
    }
}

@Composable
private fun AccountSection(state: SettingsUiState, actions: SettingsActions) {
    SectionTitle(stringResource(R.string.settings_account))
    state.account?.let {
        Column {
            Text(it.title, style = MaterialTheme.typography.titleMedium)
            Text(
                it.handle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val google = state.account?.google == true
    if (google) SharedQuota(state.quotaUsed) else OwnQuota(state.quotaUsed)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        QuietButton(
            stringResource(if (google) R.string.settings_account_switch else R.string.settings_account_change),
            actions.onAccount,
        )
        QuietButton(stringResource(R.string.settings_sign_out), actions.onSignOut)
    }
    Text(
        stringResource(R.string.settings_sign_out_text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (google) {
        val context = LocalContext.current
        LinkButton(stringResource(R.string.settings_google_access)) { context.openLink(URL_GOOGLE_ACCESS) }
    }
}

private const val URL_GOOGLE_ACCESS = "https://security.google.com/settings/security/permissions"

@Composable
private fun OwnQuota(used: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            stringResource(R.string.settings_quota, used, QuotaTracker.DAILY_LIMIT),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { used.toFloat() / QuotaTracker.DAILY_LIMIT },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.tertiary,
            drawStopIndicator = {},
        )
    }
}

/** Лимит общий, и сколько потратили остальные, телефон не знает. Шкала здесь обманывала бы. */
@Composable
private fun SharedQuota(used: Int) =
    Text(stringResource(R.string.settings_quota_shared, used), style = MaterialTheme.typography.bodyMedium)

@Composable
private fun FeedSection(state: SettingsUiState, actions: SettingsActions) {
    val settings = state.settings
    SectionTitle(stringResource(R.string.settings_feed))
    SwitchRow(
        stringResource(R.string.settings_hide_shorts),
        stringResource(R.string.settings_hide_shorts_text),
        settings.hideShorts,
        actions.onHideShorts,
    )
    Column {
        Text(stringResource(R.string.settings_refresh), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.settings_refresh_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            AppSettings.REFRESH_OPTIONS.forEach { hours ->
                val label = if (hours == 0) {
                    stringResource(R.string.settings_refresh_manual)
                } else {
                    stringResource(R.string.settings_refresh_hours, hours)
                }
                ChoiceChip(label, settings.refreshHours == hours, { actions.onRefreshHours(hours) })
            }
        }
    }
    val manual = settings.notifications && settings.refreshHours == 0
    SwitchRow(
        stringResource(R.string.settings_notifications),
        stringResource(if (manual) R.string.settings_notifications_manual else R.string.settings_notifications_text),
        settings.notifications,
        actions.onNotifications,
    )
    if (state.notificationsDenied) {
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(R.string.settings_notifications_denied),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            LinkButton(stringResource(R.string.action_to_settings), actions.onSystemNotifications)
        }
    }
}

@Composable
private fun ThemeChoice(selected: ThemeMode, onTheme: (ThemeMode) -> Unit) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        ThemeMode.entries.forEach { mode ->
            val label = when (mode) {
                ThemeMode.SYSTEM -> R.string.settings_theme_system
                ThemeMode.DARK -> R.string.settings_theme_dark
                ThemeMode.LIGHT -> R.string.settings_theme_light
            }
            ChoiceChip(stringResource(label), selected == mode, { onTheme(mode) })
        }
    }
}

@Composable
private fun DataSection(message: SettingsMessage?, actions: SettingsActions) {
    SectionTitle(stringResource(R.string.settings_data))
    Text(stringResource(R.string.settings_data_text), style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        QuietButton(stringResource(R.string.settings_export), actions.onExport)
        QuietButton(stringResource(R.string.settings_import), actions.onImport)
    }
    message?.let {
        val text = when (it) {
            SettingsMessage.Exported -> stringResource(R.string.settings_export_done)

            is SettingsMessage.Imported ->
                stringResource(R.string.settings_import_done, it.report.watched, it.report.channels)

            is SettingsMessage.Failed ->
                stringResource(it.error.toText().title) + ". " + stringResource(it.error.toText().text)
        }
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = with(MaterialTheme.colorScheme) { if (it is SettingsMessage.Failed) error else tertiary },
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    SectionTitle(stringResource(R.string.settings_about))
    Text(stringResource(R.string.settings_about_text, version), style = MaterialTheme.typography.bodyMedium)
    FlowRow(Modifier.padding(bottom = Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        LinkButton(stringResource(R.string.settings_terms)) { context.openLink("https://www.youtube.com/t/terms") }
        LinkButton(stringResource(R.string.settings_privacy)) {
            context.openLink("https://policies.google.com/privacy")
        }
    }
}

@Composable
private fun LinkButton(text: String, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(vertical = Spacing.s)) {
        Text(text, color = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun SwitchRow(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked, onCheckedChange = null)
    }
}
