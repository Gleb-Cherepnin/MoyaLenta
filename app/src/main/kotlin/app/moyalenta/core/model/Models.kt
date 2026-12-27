package app.moyalenta.core.model

import java.time.Duration
import java.time.Instant

data class Channel(
    val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val hidden: Boolean,
    val pinned: Boolean,
    val syncFailed: Boolean,
)

data class Video(
    val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val thumbnailUrl: String?,
    val publishedAt: Instant,
    /** null, пока длительность неизвестна: например, идёт прямой эфир. */
    val duration: Duration?,
    val isLive: Boolean,
)

data class WatchedVideo(val video: Video, val watchedAt: Instant)

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class AppSettings(
    val hideShorts: Boolean = false,
    val theme: ThemeMode = ThemeMode.DARK,
    /** 0 означает «только вручную». */
    val refreshHours: Int = DEFAULT_REFRESH_HOURS,
    val notifications: Boolean = false,
) {
    companion object {
        const val DEFAULT_REFRESH_HOURS = 3
        val REFRESH_OPTIONS = listOf(1, 3, 6, 12, 24, 0)
    }
}

data class Account(
    val channelId: String,
    val title: String,
    val handle: String,
    /** Вход через Google, а не свой ключ: квота общая на всех пользователей приложения. */
    val google: Boolean = false,
)

/** Ролики не длиннее этого порога скрывает настройка «Скрывать короткие». */
val SHORT_VIDEO_LIMIT: Duration = Duration.ofMinutes(3)

fun Video.isShort(): Boolean = duration != null && duration <= SHORT_VIDEO_LIMIT
