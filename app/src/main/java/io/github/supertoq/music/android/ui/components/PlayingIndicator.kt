package io.github.supertoq.music.android.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * The now-playing mark: Material Symbols' graphic_eq drawn as five rounded bars, which rise and fall
 * out of step while [playing] and stand in the symbol's own shape while paused –
 * gliding out of that shape when playing starts and back into it when it stops. Drawn, not an icon,
 * so the bars can move; same proportions as the symbol (24-unit grid, bars 2 wide with 2 between,
 * heights 4, 12, 20, 12, 4).
 *
 * To save power the bars move about 30 times a second, not at the display's own rate, and only where they can be
 * seen: not while now playing covers them (LocalCovered), nor with the app in the background.
 */
@Composable
fun PlayingIndicator(playing: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val bars = remember { BARS.map { mutableFloatStateOf(it) } }
    val moving = playing && !LocalCovered.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(moving, lifecycle) {
        if (moving) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val from = bars.map { it.floatValue }
                val startedAt = SystemClock.uptimeMillis()
                while (true) {
                    val elapsed = SystemClock.uptimeMillis() - startedAt
                    bars.forEachIndexed { i, bar -> bar.floatValue = barAt(i, elapsed, from[i]) }
                    delay(FRAME_MS)
                }
            }
        } else {
            val from = bars.map { it.floatValue }
            if (from != BARS) {
                animate(0f, 1f, animationSpec = tween(SETTLE_MS, easing = FastOutSlowInEasing)) { share, _ ->
                    bars.forEachIndexed { i, bar -> bar.floatValue = between(from[i], BARS[i], share) }
                }
            }
        }
    }
    Canvas(modifier.size(size)) {
        val unit = this.size.width / GRID
        val width = BAR_WIDTH * unit
        val center = this.size.height / 2
        bars.forEachIndexed { i, bar ->
            val height = bar.floatValue * MAX_HEIGHT * unit
            drawRoundRect(
                color = color,
                topLeft = Offset((FIRST_X + i * STEP) * unit, center - height / 2),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}

private const val GRID = 24f
private const val FIRST_X = 3f
private const val STEP = 4f
private const val BAR_WIDTH = 2f
private const val MAX_HEIGHT = 20f

/** The still shape (the symbol's), as shares of the tallest bar. */
private val BARS = listOf(0.2f, 0.6f, 1f, 0.6f, 0.2f)

/** The shortest a moving bar gets: still a rounded bar, not a dot. */
private const val LOW = 0.2f

/** Each bar's own rhythm, so they move out of step. */
private val DURATIONS = listOf(520, 680, 450, 610, 560)
private val OFFSETS = listOf(0, 260, 120, 380, 200)

/** The time between two pictures of the moving bars. */
private const val FRAME_MS = 33L

/** How long the bars take to settle back into the still shape. */
private const val SETTLE_MS = 300

/**
 * Bar [i]'s height [elapsedMs] after the bars started moving, from [from]: it waits its own moment, then goes up and
 * down at its own pace.
 */
private fun barAt(i: Int, elapsedMs: Long, from: Float): Float {
    val moved = elapsedMs - OFFSETS[i]
    if (moved <= 0) return from
    val stroke = moved / DURATIONS[i]
    val share = FastOutSlowInEasing.transform((moved % DURATIONS[i]).toFloat() / DURATIONS[i])
    return when {
        stroke == 0L -> between(from, 1f, share)
        stroke % 2 == 0L -> between(LOW, 1f, share)
        else -> between(1f, LOW, share)
    }
}

/** The value [share] of the way from [start] to [end]. */
private fun between(start: Float, end: Float, share: Float): Float = start + (end - start) * share
