package app.moyalenta.testing

import app.moyalenta.core.model.Video
import app.moyalenta.core.notifications.NewVideosNotifier

class FakeNotifier : NewVideosNotifier {
    val shown = mutableListOf<List<String>>()
    var cleared = 0

    override fun show(videos: List<Video>) {
        if (videos.isNotEmpty()) shown += videos.map { it.id }
    }

    override fun clear() {
        cleared++
    }
}
