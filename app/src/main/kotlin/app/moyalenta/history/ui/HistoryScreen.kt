package app.moyalenta.history.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.R
import app.moyalenta.core.designsystem.MessageScreen
import app.moyalenta.core.designsystem.ScreenTitle
import app.moyalenta.core.designsystem.SearchField
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.core.designsystem.UndoBar
import app.moyalenta.core.designsystem.VideoRow
import app.moyalenta.core.model.WatchedVideo
import app.moyalenta.core.ui.openVideo
import app.moyalenta.core.ui.relativeTime
import app.moyalenta.core.ui.rememberNow

@Composable
fun HistoryRoute(viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        HistoryScreen(
            state = state,
            onQuery = viewModel::onQuery,
            onOpen = { context.openVideo(it) },
            onReturn = viewModel::onReturn,
        )
        UndoBar(
            message = state.undo,
            onUndo = viewModel::onUndo,
            onTimeout = viewModel::onMessageTimeout,
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = Spacing.contentWidth),
        )
    }
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onQuery: (String) -> Unit,
    onOpen: (String) -> Unit,
    onReturn: (WatchedVideo) -> Unit,
) {
    val now by rememberNow()
    val row = Modifier.widthIn(max = Spacing.contentWidth).padding(horizontal = Spacing.l)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.xxl * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "title", contentType = "title") {
            Box(row.fillMaxWidth()) { ScreenTitle(stringResource(R.string.history_title)) }
        }
        item(key = "search", contentType = "search") {
            SearchField(
                state.query,
                onQuery,
                stringResource(R.string.history_search),
                row.padding(bottom = Spacing.m),
            )
        }
        if (state.videos.isEmpty() && !state.loading) {
            item(key = "empty", contentType = "empty") {
                val searching = state.query.isNotBlank()
                MessageScreen(
                    stringResource(if (searching) R.string.search_empty_title else R.string.history_empty_title),
                    stringResource(if (searching) R.string.search_empty_text else R.string.history_empty_text),
                    row,
                )
            }
        }
        items(state.videos, key = { it.video.id }, contentType = { "video" }) { item ->
            VideoRow(
                video = item.video,
                subtitle = item.video.channelTitle + "\n" + relativeTime(item.watchedAt, now),
                onReturn = { onReturn(item) },
                modifier = row.animateItem(),
                onOpen = { onOpen(item.video.id) },
            )
        }
    }
}
