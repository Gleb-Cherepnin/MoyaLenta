package app.moyalenta.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.moyalenta.R
import app.moyalenta.core.model.Video
import app.moyalenta.core.ui.formatDuration
import app.moyalenta.core.ui.relativeTime
import coil3.compose.AsyncImage
import java.time.Instant

/** Обложку показываем как есть: без обрезки, скруглений и надписей поверх, этого требуют правила YouTube API. */
@Composable
fun Cover(url: String?, modifier: Modifier = Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        modifier = modifier.aspectRatio(VIDEO_RATIO).background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun VideoCard(video: Video, now: Instant, onOpen: () -> Unit, onWatched: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Cover(video.thumbnailUrl, Modifier.fillMaxWidth().padding(bottom = Spacing.xs))
            Text(video.title, style = MaterialTheme.typography.titleMedium)
            VideoMeta(video, now)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PrimaryButton(stringResource(R.string.action_open), onOpen, icon = R.drawable.ic_open)
            QuietButton(stringResource(R.string.action_watched), onWatched, icon = R.drawable.ic_check)
        }
    }
}

@Composable
fun VideoMeta(video: Video, now: Instant, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            video.channelTitle,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            Text(relativeTime(video.publishedAt, now), style = MaterialTheme.typography.bodyMedium, color = dim)
            val duration = video.duration
            when {
                video.isLive -> Text(
                    stringResource(R.string.video_live),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )

                duration != null -> {
                    val formatted = formatDuration(duration)
                    val spoken = stringResource(R.string.video_duration_description, formatted)
                    Text(
                        formatted,
                        style = MaterialTheme.typography.bodyMedium,
                        color = dim,
                        modifier = Modifier.semantics { contentDescription = spoken },
                    )
                }
            }
        }
    }
}

/** Компактная строка для истории. */
@Composable
fun VideoRow(video: Video, subtitle: String, onReturn: () -> Unit, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).clickableRow(stringResource(R.string.action_open), onOpen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(video.thumbnailUrl, Modifier.width(120.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ActionIcon(R.drawable.ic_undo, stringResource(R.string.action_return), onReturn)
    }
}
