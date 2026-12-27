package app.moyalenta.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.moyalenta.R
import app.moyalenta.core.model.AppError
import app.moyalenta.core.ui.ErrorAction
import app.moyalenta.core.ui.toText
import kotlinx.coroutines.delay

/** Фирменный знак: строки ленты убывают, последняя закрыта отметкой. */
@Composable
fun TapeMark(modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.size(width = 96.dp, height = 88.dp)) {
        val height = size.height * BAR_HEIGHT
        BARS.forEachIndexed { index, width ->
            drawRoundRect(
                color = bar,
                topLeft = Offset(0f, index * height * BAR_STEP),
                size = Size(size.width * width, height),
                cornerRadius = CornerRadius(height * BAR_RADIUS),
            )
        }
        val points = CHECK.map { (x, y) -> Offset(size.width * x, size.height * y) }
        points.zipWithNext { from, to -> drawLine(accent, from, to, height * CHECK_STROKE, StrokeCap.Round) }
    }
}

private const val BAR_HEIGHT = 0.2f
private const val BAR_STEP = 1.9f
private const val BAR_RADIUS = 0.2f
private const val CHECK_STROKE = 0.7f
private val BARS = listOf(1f, 0.6f, 0.38f)
private val CHECK = listOf(0.56f to 0.72f, 0.7f to 0.9f, 0.96f to 0.52f)

@Composable
fun MessageScreen(title: String, text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        TapeMark(Modifier.padding(bottom = Spacing.m))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action()
    }
}

/** Полоса над лентой: данные на месте, но обновить их не вышло. */
@Composable
fun ErrorBanner(error: AppError, onRetry: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val content = error.toText()
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                AppIcon(
                    if (error == AppError.NO_INTERNET) R.drawable.ic_offline else R.drawable.ic_warning,
                    tint = MaterialTheme.colorScheme.error,
                )
                Column {
                    Text(stringResource(content.title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(content.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val toSettings = content.action == ErrorAction.SETTINGS
            TextButton(onClick = if (toSettings) onSettings else onRetry, modifier = Modifier.align(Alignment.End)) {
                Text(
                    stringResource(if (toSettings) R.string.action_to_settings else R.string.action_retry),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

/** Скелет карточки. Для TalkBack это одна фраза, а не набор пустых блоков. */
@Composable
fun FeedSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "pulse",
    )
    val description = stringResource(R.string.feed_loading)
    Column(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = description }
            .graphicsLayer { alpha = pulse },
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(VIDEO_RATIO))
                SkeletonBlock(Modifier.fillMaxWidth(0.9f).height(20.dp))
                SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(16.dp))
            }
        }
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall))
}

const val VIDEO_RATIO = 16f / 9f

/** Одно отменяемое действие. [id] отличает следующее действие от предыдущего с тем же текстом. */
data class UndoMessage(val id: Long, val text: Int)

private const val UNDO_TIMEOUT_MS = 7_000L

/**
 * Отсчёт идёт, только пока экран виден. Поэтому после возврата из YouTube
 * кнопка «Отменить» всё ещё на месте.
 */
@Composable
fun UndoBar(message: UndoMessage?, onUndo: () -> Unit, onTimeout: () -> Unit, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message, lifecycle) {
        if (message == null) return@LaunchedEffect
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            UNDO_TIMEOUT_MS,
            containsText = true,
            containsControls = true,
        ) ?: UNDO_TIMEOUT_MS
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(timeout)
            onTimeout()
        }
    }
    AnimatedContent(
        targetState = message,
        modifier = modifier,
        transitionSpec = {
            (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
        },
        label = "undo",
    ) { current ->
        if (current == null) {
            Spacer(Modifier.fillMaxWidth())
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(Spacing.m).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier.padding(start = Spacing.l, end = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(current.text),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f).padding(vertical = Spacing.m),
                    )
                    TextButton(onClick = onUndo) {
                        AppIcon(
                            R.drawable.ic_undo,
                            Modifier.padding(end = Spacing.s),
                            size = 18.dp,
                            tint = MaterialTheme.colorScheme.inversePrimary,
                        )
                        Text(
                            stringResource(R.string.action_undo),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.inversePrimary,
                        )
                    }
                }
            }
        }
    }
}
