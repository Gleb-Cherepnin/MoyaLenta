package app.moyalenta.feed.data

import app.moyalenta.core.database.VideoMetadata
import app.moyalenta.core.network.ThumbnailDto
import app.moyalenta.core.network.VideoDto
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeParseException

private const val LIVE = "live"
private const val UPCOMING = "upcoming"

/** null для анонсов: они появятся в ленте, когда выйдут. */
fun VideoDto.toMetadata(fetchedAt: Long): VideoMetadata? {
    val published = parseInstant(snippet.publishedAt)
    if (published == null || snippet.liveBroadcastContent == UPCOMING) return null
    return VideoMetadata(
        id = id,
        channelId = snippet.channelId,
        channelTitle = snippet.channelTitle,
        title = snippet.title,
        thumbnailUrl = snippet.thumbnails.widest(),
        publishedAt = published.toEpochMilli(),
        durationSeconds = parseDuration(contentDetails.duration),
        isLive = snippet.liveBroadcastContent == LIVE,
        fetchedAt = fetchedAt,
    )
}

/** maxres и medium имеют формат 16:9. У остальных размеров чёрные поля, берём их в последнюю очередь. */
private fun Map<String, ThumbnailDto>.widest(): String? =
    listOf("maxres", "medium", "standard", "high", "default").firstNotNullOfOrNull { this[it]?.url }

@Suppress("SwallowedException")
fun parseInstant(text: String?): Instant? = try {
    text?.let(Instant::parse)
} catch (e: DateTimeParseException) {
    null
}

/** YouTube отдаёт P0D, пока длительность неизвестна. */
@Suppress("SwallowedException")
fun parseDuration(text: String?): Long? = try {
    text?.let { Duration.parse(it).seconds }?.takeIf { it > 0 }
} catch (e: DateTimeParseException) {
    null
}
