package app.moyalenta.feed.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.R
import app.moyalenta.channels.domain.ChannelsRepository
import app.moyalenta.core.common.DefaultDispatcher
import app.moyalenta.core.designsystem.UndoMessage
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Channel
import app.moyalenta.core.model.Video
import app.moyalenta.core.model.isShort
import app.moyalenta.core.network.NetworkMonitor
import app.moyalenta.core.notifications.NewVideosNotifier
import app.moyalenta.core.ui.toLocalDate
import app.moyalenta.feed.domain.FeedFilter
import app.moyalenta.feed.domain.FeedRepository
import app.moyalenta.feed.domain.FeedSynchronizer
import app.moyalenta.feed.domain.RefreshFeedUseCase
import app.moyalenta.history.domain.WatchedRepository
import app.moyalenta.settings.domain.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DaySection(val day: LocalDate, val videos: List<Video>)

data class FeedUiState(
    val loading: Boolean = true,
    val days: List<DaySection> = emptyList(),
    val count: Int = 0,
    val channels: List<Channel> = emptyList(),
    val selectedChannelId: String? = null,
    val refreshing: Boolean = false,
    val updatedAt: Instant? = null,
    val error: AppError? = null,
    val openFailed: Boolean = false,
    val undo: UndoMessage? = null,
)

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val feed: FeedRepository,
    private val watched: WatchedRepository,
    private val settings: SettingsRepository,
    private val refresh: RefreshFeedUseCase,
    private val filter: FeedFilter,
    private val notifier: NewVideosNotifier,
    private val network: NetworkMonitor,
    channels: ChannelsRepository,
    private val synchronizer: FeedSynchronizer,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) : ViewModel() {
    private data class Content(
        val days: List<DaySection>,
        val count: Int,
        val channels: List<Channel>,
        val selected: String?,
    )

    private data class Local(
        val undoVideoId: String? = null,
        val undo: UndoMessage? = null,
        val openFailed: Boolean = false,
    )

    private val local = MutableStateFlow(Local())
    private var undoCounter = 0L
    private var reconnect: Job? = null

    private val content: Flow<Content> =
        combine(feed.observeFeed(), channels.observeChannels(), settings.settings, filter.channelId) {
                all,
                subs,
                prefs,
                id,
            ->
            val visible = if (prefs.hideShorts) all.filterNot { it.isShort() } else all
            val withVideos = visible.mapTo(HashSet()) { it.channelId }
            val shown = if (id == null) visible else visible.filter { it.channelId == id }
            Content(
                days = shown.groupBy { it.publishedAt.toLocalDate() }.map { (day, videos) -> DaySection(day, videos) },
                count = shown.size,
                channels = subs.filter { it.id in withVideos || it.id == id },
                selected = id,
            )
        }.flowOn(dispatcher)

    val state: StateFlow<FeedUiState> =
        combine(content, synchronizer.status, synchronizer.isSyncing, local) { content, status, syncing, local ->
            FeedUiState(
                loading = content.count == 0 && status.lastSuccessAt == null && status.error == null,
                days = content.days,
                count = content.count,
                channels = content.channels,
                selectedChannelId = content.selected,
                refreshing = syncing,
                updatedAt = status.lastSuccessAt,
                // Не прячем на время обновления: статус из базы приходит чуть позже syncing, и плашка мигала бы.
                error = status.error,
                openFailed = local.openFailed,
                undo = local.undo,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FeedUiState())

    /** Лента стала видна: тихо обновляем, если пора, и считаем её содержимое увиденным. */
    fun onShown() {
        reconnect = viewModelScope.launch { retryWhenOnline() }
        viewModelScope.launch {
            notifier.clear()
            feed.markAllSeen()
            val manualOnly = settings.settings.map { it.refreshHours == 0 }.first()
            val neverLoaded = state.first { it.updatedAt != null || it.loading || it.error != null }.updatedAt == null
            if (!manualOnly || neverLoaded) refresh.automatic()
            feed.markAllSeen()
        }
    }

    fun onHidden() {
        reconnect?.cancel()
    }

    /** Связь появилась: доводим до конца обновление, которое сорвалось без неё. */
    private suspend fun retryWhenOnline() = network.online.filter { it }.collect {
        if (synchronizer.status.first().error == AppError.NO_INTERNET) {
            refresh.manual()
            feed.markAllSeen()
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            refresh.manual()
            feed.markAllSeen()
        }
    }

    fun onWatched(videoId: String) {
        val message = UndoMessage(++undoCounter, R.string.feed_marked)
        local.value = Local(videoId, message)
        viewModelScope.launch { watched.markWatched(videoId) }
    }

    /** Открыть не удалось: видео остаётся в ленте. */
    fun onOpenFailed() {
        local.value = Local(openFailed = true)
    }

    fun onUndo() {
        val videoId = local.value.undoVideoId ?: return
        local.value = Local()
        viewModelScope.launch { watched.returnToFeed(videoId) }
    }

    fun onMessageTimeout() {
        local.value = Local()
    }

    fun onSelectChannel(channelId: String?) {
        filter.channelId.value = channelId
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
