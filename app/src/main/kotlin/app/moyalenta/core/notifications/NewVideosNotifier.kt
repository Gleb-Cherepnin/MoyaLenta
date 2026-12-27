package app.moyalenta.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.moyalenta.MainActivity
import app.moyalenta.R
import app.moyalenta.core.model.Video
import app.moyalenta.core.ui.withAppLocale
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface NewVideosNotifier {
    fun show(videos: List<Video>)

    fun clear()
}

/** По уведомлению на видео плюс сводка группы. Нажатие открывает ленту. */
class SystemNewVideosNotifier @Inject constructor(@ApplicationContext context: Context) : NewVideosNotifier {
    private val context = context.withAppLocale()
    private val manager = NotificationManagerCompat.from(context)

    override fun show(videos: List<Video>) {
        if (videos.isEmpty() || !allowed()) return
        val name = context.getString(R.string.notification_channel)
        val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)
        videos.take(MAX_SEPARATE).forEach { video ->
            val notification = base()
                .setContentTitle(video.channelTitle)
                .setContentText(video.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(video.title))
                .setWhen(video.publishedAt.toEpochMilli())
                .setShowWhen(true)
            post(video.id, notification)
        }
        val title = context.resources.getQuantityString(R.plurals.notification_summary, videos.size, videos.size)
        val lines = NotificationCompat.InboxStyle().setBigContentTitle(title)
        videos.take(MAX_SEPARATE).forEach { lines.addLine("${it.channelTitle}: ${it.title}") }
        post(SUMMARY, base().setContentTitle(title).setStyle(lines).setGroupSummary(true).setNumber(videos.size))
    }

    override fun clear() = manager.cancelAll()

    private fun base() = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.amber))
        .setGroup(GROUP)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
        .setAutoCancel(true)
        .setContentIntent(openFeed())

    private fun openFeed(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(
            context,
            MainActivity::class.java,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission") // Проверено в allowed(): show() без разрешения сюда не доходит.
    private fun post(tag: String, builder: NotificationCompat.Builder) = manager.notify(tag, ID, builder.build())

    private fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL = "new_videos"
        const val GROUP = "new_videos"
        const val SUMMARY = "summary"
        const val ID = 1
        const val MAX_SEPARATE = 6
    }
}
