package app.moyalenta.feed.domain

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow

/** Выбранный канал. Общий для вкладок: фильтр включают и в ленте, и в списке каналов. */
@Singleton
class FeedFilter @Inject constructor() {
    val channelId = MutableStateFlow<String?>(null)
}
