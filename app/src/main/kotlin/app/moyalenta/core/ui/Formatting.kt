package app.moyalenta.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import app.moyalenta.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay

/** Язык приложения. От языка системы не зависит, иначе ломаются падежи и названия месяцев. */
val AppLocale: Locale = Locale.forLanguageTag("ru")

private val DayMonth = DateTimeFormatter.ofPattern("d MMMM", AppLocale)
private val DayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", AppLocale)
private val Time = DateTimeFormatter.ofPattern("HH:mm", AppLocale)

/** Текущее время, которое обновляется раз в минуту, чтобы «5 мин назад» не застывало. */
@Composable
fun rememberNow(): State<Instant> = produceState(Instant.now()) {
    while (true) {
        delay(1.minutes)
        value = Instant.now()
    }
}

fun Instant.toLocalDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun dayTitle(day: LocalDate, today: LocalDate): String = when (day) {
    today -> stringResource(R.string.day_today)
    today.minusDays(1) -> stringResource(R.string.day_yesterday)
    else -> formatDate(day, today)
}

fun formatDate(day: LocalDate, today: LocalDate): String =
    (if (day.year == today.year) DayMonth else DayMonthYear).format(day)

@Composable
fun relativeTime(moment: Instant, now: Instant): String {
    val age = Duration.between(moment, now)
    return when {
        age < Duration.ofMinutes(1) -> stringResource(R.string.time_now)
        age < Duration.ofHours(1) -> stringResource(R.string.time_minutes, age.toMinutes().toInt())
        age < Duration.ofDays(1) -> stringResource(R.string.time_hours, age.toHours().toInt())
        else -> formatDate(moment.toLocalDate(), now.toLocalDate()) + ", " + clockTime(moment)
    }
}

fun clockTime(moment: Instant): String = Time.format(moment.atZone(ZoneId.systemDefault()))

fun formatDuration(duration: Duration): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % MINUTES_IN_HOUR
    val seconds = duration.seconds % SECONDS_IN_MINUTE
    return if (hours > 0) {
        String.format(AppLocale, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(AppLocale, "%d:%02d", minutes, seconds)
    }
}

private const val MINUTES_IN_HOUR = 60
private const val SECONDS_IN_MINUTE = 60
