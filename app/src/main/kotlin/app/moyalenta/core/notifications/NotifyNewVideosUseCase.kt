package app.moyalenta.core.notifications

import app.moyalenta.core.model.isShort
import app.moyalenta.feed.domain.FeedRepository
import app.moyalenta.settings.domain.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Сообщает о каждом видео не больше одного раза и с учётом настроек ленты. */
class NotifyNewVideosUseCase @Inject constructor(
    private val feed: FeedRepository,
    private val settings: SettingsRepository,
    private val notifier: NewVideosNotifier,
) {
    suspend operator fun invoke() {
        val current = settings.settings.first()
        val videos = feed.unseen().filterNot { current.hideShorts && it.isShort() }
        if (current.notifications) notifier.show(videos)
        // Помечаем и при выключенных уведомлениях: иначе после включения придёт всё накопленное.
        feed.markAllSeen()
    }
}
