package app.moyalenta.feed.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moyalenta.R
import app.moyalenta.core.designsystem.AppIcon
import app.moyalenta.core.designsystem.ChoiceChip
import app.moyalenta.core.designsystem.ErrorBanner
import app.moyalenta.core.designsystem.FeedSkeleton
import app.moyalenta.core.designsystem.MessageScreen
import app.moyalenta.core.designsystem.QuietButton
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.core.designsystem.UndoBar
import app.moyalenta.core.designsystem.UndoMessage
import app.moyalenta.core.designsystem.VideoCard
import app.moyalenta.core.model.Video
import app.moyalenta.core.ui.dayTitle
import app.moyalenta.core.ui.openVideo
import app.moyalenta.core.ui.relativeTime
import app.moyalenta.core.ui.rememberNow
import app.moyalenta.core.ui.toLocalDate
import java.time.Instant

@Composable
fun FeedRoute(onSettings: () -> Unit, viewModel: FeedViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleStartEffect(viewModel) {
        viewModel.onShown()
        onStopOrDispose { viewModel.onHidden() }
    }
    val actions = remember(viewModel, context, onSettings) {
        FeedActions(
            onOpen = { id -> if (context.openVideo(id)) viewModel.onWatched(id) else viewModel.onOpenFailed() },
            onWatched = viewModel::onWatched,
            onRefresh = viewModel::onRefresh,
            onSelectChannel = viewModel::onSelectChannel,
            onUndo = viewModel::onUndo,
            onMessageTimeout = viewModel::onMessageTimeout,
            onSettings = onSettings,
        )
    }
    FeedScreen(state, actions)
}

class FeedActions(
    val onOpen: (String) -> Unit = {},
    val onWatched: (String) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onSelectChannel: (String?) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onMessageTimeout: () -> Unit = {},
    val onSettings: () -> Unit = {},
)

@Composable
fun FeedScreen(state: FeedUiState, actions: FeedActions) {
    val now by rememberNow()
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            // При первой загрузке ход показывает скелет, второй индикатор лишний.
            isRefreshing = state.refreshing && state.updatedAt != null,
            onRefresh = actions.onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("feed"),
                state = rememberLazyListState(),
                contentPadding = PaddingValues(bottom = Spacing.xxl * 2),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "header", contentType = "header") {
                    FeedHeader(state, now, Modifier.contentWidth())
                }
                if (state.channels.isNotEmpty()) {
                    item(key = "filter", contentType = "filter") { ChannelFilter(state, actions.onSelectChannel) }
                }
                state.error?.let { error ->
                    item(key = "error", contentType = "error") {
                        ErrorBanner(
                            error,
                            onRetry = actions.onRefresh,
                            onSettings = actions.onSettings,
                            modifier = Modifier.contentWidth().padding(vertical = Spacing.s).animateItem(),
                        )
                    }
                }
                feedContent(state, actions, now)
            }
        }
        val failure = UndoMessage(-1, R.string.feed_open_failed).takeIf { state.openFailed }
        UndoBar(
            message = state.undo ?: failure,
            onUndo = if (failure == null) actions.onUndo else actions.onMessageTimeout,
            onTimeout = actions.onMessageTimeout,
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = Spacing.contentWidth),
        )
    }
}

private fun Modifier.contentWidth() = widthIn(max = Spacing.contentWidth).fillMaxWidth().padding(horizontal = Spacing.l)

private fun LazyListScope.feedContent(state: FeedUiState, actions: FeedActions, now: Instant) {
    if (state.count == 0) {
        item(key = "placeholder", contentType = "placeholder") { FeedPlaceholder(state, actions) }
    }
    state.days.forEach { section ->
        stickyHeader(key = section.day.toString(), contentType = "day") {
            Text(
                dayTitle(section.day, now.toLocalDate()),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .contentWidth()
                    .padding(vertical = Spacing.m)
                    .semantics { heading() },
            )
        }
        items(section.videos, key = { it.id }, contentType = { "video" }) { video ->
            SwipeableVideo(video, now, actions)
        }
    }
}

@Composable
private fun LazyItemScope.FeedPlaceholder(state: FeedUiState, actions: FeedActions) {
    val modifier = Modifier.contentWidth().animateItem()
    when {
        state.loading || (state.refreshing && state.updatedAt == null) ->
            FeedSkeleton(modifier.padding(top = Spacing.l))

        // Причина уже названа в плашке над списком, «всё просмотрено» было бы неправдой.
        state.updatedAt == null -> Unit

        state.selectedChannelId != null -> MessageScreen(
            stringResource(R.string.feed_empty_filter_title),
            stringResource(R.string.feed_empty_filter_text),
            modifier,
        ) { QuietButton(stringResource(R.string.feed_show_all), { actions.onSelectChannel(null) }) }

        else -> MessageScreen(
            stringResource(R.string.feed_empty_title),
            stringResource(R.string.feed_empty_text),
            modifier,
        )
    }
}

/** Счётчик непросмотренного и есть заголовок: он убывает на глазах, в этом смысл приложения. */
@Composable
private fun FeedHeader(state: FeedUiState, now: Instant, modifier: Modifier = Modifier) {
    val updated = state.updatedAt
    val status = when {
        state.refreshing -> stringResource(R.string.feed_updating)
        updated != null -> stringResource(R.string.feed_updated, relativeTime(updated, now))
        else -> stringResource(R.string.feed_never_updated)
    }
    Column(modifier.padding(top = Spacing.l, bottom = Spacing.m)) {
        if (updated == null && state.count == 0) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
        } else {
            FeedCounter(state.count)
        }
        Text(
            status,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FeedCounter(count: Int) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val down = targetState < initialState
                (slideInVertically(tween()) { if (down) -it else it } + fadeIn()) togetherWith
                    (slideOutVertically(tween()) { if (down) it else -it } + fadeOut())
            },
            label = "count",
            modifier = Modifier.alignByBaseline(),
        ) { Text("$it", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.tertiary) }
        Text(
            pluralStringResource(R.plurals.feed_new_videos, count),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun ChannelFilter(state: FeedUiState, onSelect: (String?) -> Unit) {
    LazyRow(
        modifier = Modifier.widthIn(max = Spacing.contentWidth).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        item(key = "all") {
            ChoiceChip(stringResource(R.string.feed_all), state.selectedChannelId == null, { onSelect(null) })
        }
        items(state.channels, key = { it.id }) { channel ->
            ChoiceChip(channel.title, state.selectedChannelId == channel.id, { onSelect(channel.id) })
        }
    }
}

@Composable
private fun LazyItemScope.SwipeableVideo(video: Video, now: Instant, actions: FeedActions) {
    val haptics = LocalHapticFeedback.current
    // Обычный remember: сохранённое состояние вернуло бы карточку после «Отменить» уже смахнутой.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipe = remember(video.id) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    val watch = {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        actions.onWatched(video.id)
    }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = { SwipeBackground() },
        modifier = Modifier.widthIn(max = Spacing.contentWidth).padding(bottom = Spacing.xl).animateItem(),
        enableDismissFromStartToEnd = false,
        onDismiss = { watch() },
    ) {
        VideoCard(
            video = video,
            now = now,
            onOpen = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                actions.onOpen(video.id)
            },
            onWatched = watch,
            modifier = Modifier.padding(horizontal = Spacing.l),
        )
    }
}

/** Для TalkBack невидим: то же действие есть у кнопки карточки. */
@Composable
private fun SwipeBackground() {
    Row(
        modifier = Modifier.clearAndSetSemantics { }.fillMaxSize().padding(horizontal = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.action_watched),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        AppIcon(R.drawable.ic_check, tint = MaterialTheme.colorScheme.tertiary)
    }
}
