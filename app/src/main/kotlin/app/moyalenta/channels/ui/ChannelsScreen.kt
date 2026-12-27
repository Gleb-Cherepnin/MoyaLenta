package app.moyalenta.channels.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.R
import app.moyalenta.core.designsystem.ActionIcon
import app.moyalenta.core.designsystem.ChannelAvatar
import app.moyalenta.core.designsystem.MessageScreen
import app.moyalenta.core.designsystem.ScreenTitle
import app.moyalenta.core.designsystem.SearchField
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.core.designsystem.clickableRow
import app.moyalenta.core.model.Channel

@Composable
fun ChannelsRoute(onShowFeed: () -> Unit, viewModel: ChannelsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChannelsScreen(
        state = state,
        onQuery = viewModel::onQuery,
        onTogglePinned = viewModel::onTogglePinned,
        onToggleHidden = viewModel::onToggleHidden,
        onChannel = {
            viewModel.onShowInFeed(it)
            onShowFeed()
        },
    )
}

@Composable
fun ChannelsScreen(
    state: ChannelsUiState,
    onQuery: (String) -> Unit,
    onTogglePinned: (Channel) -> Unit,
    onToggleHidden: (Channel) -> Unit,
    onChannel: (Channel) -> Unit,
) {
    val row = Modifier.widthIn(max = Spacing.contentWidth).padding(horizontal = Spacing.l)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "title", contentType = "title") {
            Box(row.fillMaxWidth()) { ScreenTitle(stringResource(R.string.channels_title)) }
        }
        item(key = "search", contentType = "search") {
            SearchField(
                state.query,
                onQuery,
                stringResource(R.string.channels_search),
                row.padding(bottom = Spacing.m),
            )
        }
        if (state.channels.isEmpty() && !state.loading) {
            item(key = "empty", contentType = "empty") {
                val searching = state.query.isNotBlank()
                MessageScreen(
                    stringResource(if (searching) R.string.search_empty_title else R.string.channels_empty_title),
                    stringResource(if (searching) R.string.search_empty_text else R.string.channels_empty_text),
                    row,
                )
            }
        }
        items(state.channels, key = { it.id }, contentType = { "channel" }) { channel ->
            ChannelRow(
                channel = channel,
                onTogglePinned = { onTogglePinned(channel) },
                onToggleHidden = { onToggleHidden(channel) },
                onClick = { onChannel(channel) },
                modifier = row.animateItem(),
            )
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    onTogglePinned: () -> Unit,
    onToggleHidden: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickableRow(stringResource(R.string.channels_filter_description), onClick)
                .defaultMinSize(minHeight = Spacing.touch),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelAvatar(channel.thumbnailUrl, channel.title, 44.dp, Modifier.alpha(if (channel.hidden) 0.5f else 1f))
            Column(Modifier.weight(1f)) {
                Text(
                    channel.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val note = when {
                    channel.hidden -> R.string.channels_hidden
                    channel.syncFailed -> R.string.channels_failed
                    else -> null
                }
                note?.let {
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = with(MaterialTheme.colorScheme) { if (channel.hidden) onSurfaceVariant else error },
                    )
                }
            }
        }
        ActionIcon(
            R.drawable.ic_pin,
            stringResource(if (channel.pinned) R.string.channels_unpin else R.string.channels_pin),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onTogglePinned()
            },
            tint = MaterialTheme.colorScheme.tertiary.takeIf { channel.pinned },
        )
        ActionIcon(
            if (channel.hidden) R.drawable.ic_eye_off else R.drawable.ic_eye,
            stringResource(if (channel.hidden) R.string.channels_show else R.string.channels_hide),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onToggleHidden()
            },
        )
    }
}
