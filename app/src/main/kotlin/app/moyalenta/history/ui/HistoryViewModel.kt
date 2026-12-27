package app.moyalenta.history.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.R
import app.moyalenta.core.common.DefaultDispatcher
import app.moyalenta.core.designsystem.UndoMessage
import app.moyalenta.core.model.WatchedVideo
import app.moyalenta.history.domain.WatchedRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val loading: Boolean = true,
    val videos: List<WatchedVideo> = emptyList(),
    val query: String = "",
    val undo: UndoMessage? = null,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val watched: WatchedRepository,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) : ViewModel() {
    private data class Returned(val videoId: String, val watchedAt: Instant, val message: UndoMessage)

    private val query = MutableStateFlow("")
    private val returned = MutableStateFlow<Returned?>(null)
    private var undoCounter = 0L

    val state: StateFlow<HistoryUiState> =
        combine(watched.observeHistory(), query, returned) { all, query, returned ->
            HistoryUiState(loading = false, videos = all.search(query), query = query, undo = returned?.message)
        }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HistoryUiState())

    fun onQuery(value: String) {
        query.value = value
    }

    fun onReturn(video: WatchedVideo) {
        returned.value =
            Returned(video.video.id, video.watchedAt, UndoMessage(++undoCounter, R.string.feed_returned))
        viewModelScope.launch { watched.returnToFeed(video.video.id) }
    }

    /** Возвращаем прежнюю дату просмотра, чтобы видео встало на своё место в истории. */
    fun onUndo() {
        val last = returned.value ?: return
        returned.value = null
        viewModelScope.launch { watched.markWatched(last.videoId, last.watchedAt) }
    }

    fun onMessageTimeout() {
        returned.value = null
    }

    /** Ищем здесь, а не в SQL: LIKE в SQLite не умеет кириллицу без учёта регистра. */
    private fun List<WatchedVideo>.search(query: String): List<WatchedVideo> {
        val text = query.trim()
        if (text.isEmpty()) return this
        return filter {
            it.video.title.contains(text, ignoreCase = true) || it.video.channelTitle.contains(text, ignoreCase = true)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
