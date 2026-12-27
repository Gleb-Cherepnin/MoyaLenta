package app.moyalenta.onboarding.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.R
import app.moyalenta.core.designsystem.ActionIcon
import app.moyalenta.core.designsystem.PrimaryButton
import app.moyalenta.core.designsystem.SectionTitle
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.core.designsystem.TapeMark
import app.moyalenta.core.model.AppError
import app.moyalenta.core.ui.openLink
import app.moyalenta.core.ui.toText
import kotlinx.coroutines.flow.drop

/** Один экран для первого запуска и для смены ключа. [onBack] есть только во втором случае. */
@Composable
fun ConnectRoute(onBack: (() -> Unit)? = null, viewModel: ConnectViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(state.connected) { if (state.connected) back?.invoke() }
    ConnectScreen(state, viewModel::onKey, viewModel::onChannel, viewModel::onSubmit, onBack)
}

@Composable
fun ConnectScreen(
    state: ConnectUiState,
    onKey: (String) -> Unit,
    onChannel: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = Spacing.contentWidth).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (onBack == null) {
                TapeMark(Modifier.padding(top = Spacing.xl))
            } else {
                ActionIcon(R.drawable.ic_back, stringResource(R.string.action_back), onBack)
            }
            Text(
                stringResource(if (onBack == null) R.string.connect_title else R.string.connect_edit_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(if (onBack == null) R.string.connect_subtitle else R.string.connect_edit_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KeyField(state, onKey)
            OutlinedTextField(
                value = state.channel,
                onValueChange = onChannel,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.connect_channel)) },
                singleLine = true,
                isError = state.error == AppError.CHANNEL_NOT_FOUND,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            )
            AnimatedVisibility(state.error != null) { state.error?.let { ConnectError(it) } }
            PrimaryButton(
                stringResource(if (state.checking) R.string.connect_checking else R.string.connect_submit),
                onSubmit,
                Modifier.fillMaxWidth(),
                enabled = state.canSubmit,
            )
            Text(
                stringResource(R.string.connect_security),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ConnectHelp()
        }
    }
}

@Composable
private fun KeyField(state: ConnectUiState, onKey: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    // Не rememberSaveable: ключ не должен попасть в сохранённое состояние Activity.
    val text = remember { TextFieldState(state.apiKey) }
    val report by rememberUpdatedState(onKey)
    LaunchedEffect(text) { snapshotFlow { text.text.toString() }.drop(1).collect { report(it) } }
    OutlinedSecureTextField(
        state = text,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.connect_key)) },
        isError = state.error == AppError.INVALID_KEY,
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        trailingIcon = {
            ActionIcon(
                if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye,
                stringResource(if (visible) R.string.connect_key_hide else R.string.connect_key_show),
                { visible = !visible },
            )
        },
        // Тип Password запрещает клавиатуре запоминать ввод.
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun ConnectError(error: AppError) {
    val content = error.toText()
    // Подсказка «показываю сохранённое» при подключении не к месту: сохранять ещё нечего.
    val text = if (error == AppError.NO_INTERNET) R.string.error_later_text else content.text
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }) {
        Text(
            stringResource(content.title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ConnectHelp() {
    Column(Modifier.padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.connect_help_title))
        HelpStep(1, R.string.connect_help_1, R.string.connect_help_1_link, URL_ENABLE_API)
        HelpStep(2, R.string.connect_help_2, R.string.connect_help_2_link, URL_CREDENTIALS)
        HelpStep(3, R.string.connect_help_3, R.string.connect_help_3_link, URL_PRIVACY)
    }
}

@Composable
private fun HelpStep(number: Int, text: Int, link: Int, url: String) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(
            "$number",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.widthIn(min = Spacing.xl),
        )
        Column {
            Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { context.openLink(url) }, contentPadding = PaddingValues(vertical = Spacing.s)) {
                Text(stringResource(link), color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

private const val URL_ENABLE_API = "https://console.cloud.google.com/apis/library/youtube.googleapis.com"
private const val URL_CREDENTIALS = "https://console.cloud.google.com/apis/credentials"
private const val URL_PRIVACY = "https://www.youtube.com/account_privacy"
