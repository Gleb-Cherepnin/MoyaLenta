package app.moyalenta.channels.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moyalenta.channels.domain.ChannelsRepository
import app.moyalenta.core.common.DefaultDispatcher
import app.moyalenta.core.model.Channel
import app.moyalenta.feed.domain.FeedFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChannelsUiState(
    val loading: Boolean = true,
    val channels: List<Channel> = emptyList(),
    val query: String = "",
)

@HiltViewModel
class ChannelsViewModel @Inject constructor(
    private val repository: ChannelsRepository,
    private val filter: FeedFilter,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val state: StateFlow<ChannelsUiState> = combine(repository.observeChannels(), query) { all, query ->
        val text = query.trim()
        ChannelsUiState(
            loading = false,
            channels = all.filter {
                it.title.contains(text, ignoreCase = true)
            },
            query = query,
        )
    }.flowOn(dispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChannelsUiState())

    fun onQuery(value: String) {
        query.value = value
    }

    fun onTogglePinned(channel: Channel) {
        viewModelScope.launch { repository.setPinned(channel.id, !channel.pinned) }
    }

    fun onToggleHidden(channel: Channel) {
        val hide = !channel.hidden
        if (hide && filter.channelId.value == channel.id) filter.channelId.value = null
        viewModelScope.launch { repository.setHidden(channel.id, hide) }
    }

    fun onShowInFeed(channel: Channel) {
        filter.channelId.value = channel.id
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
