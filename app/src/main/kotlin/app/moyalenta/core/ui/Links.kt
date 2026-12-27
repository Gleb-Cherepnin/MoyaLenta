package app.moyalenta.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

/** Открывает видео в YouTube, а если его нет, в браузере. false, если открыть нечем. */
fun Context.openVideo(videoId: String): Boolean {
    val url = "https://www.youtube.com/watch?v=$videoId"
    return start(viewIntent(url).setPackage(YOUTUBE_PACKAGE)) || openLink(url)
}

fun Context.openLink(url: String): Boolean = start(viewIntent(url))

private fun viewIntent(url: String) = Intent(Intent.ACTION_VIEW, url.toUri())

@Suppress("SwallowedException") // Отсутствие приложения это ожидаемый ответ, а не сбой.
private fun Context.start(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}
