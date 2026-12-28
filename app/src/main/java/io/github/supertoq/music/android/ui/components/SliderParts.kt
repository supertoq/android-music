package io.github.supertoq.music.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * The handle of the equaliser, pre-amp and settings sliders (the volume slider in Now playing draws its own, see
 * VolumeTrack): a ring in the content colour, filled with the base's own
 * colour (white on the light base, black on the dark one). The box around it keeps the tall touch area ([height]); the
 * track runs under the ring (ThickTrack draws the ring over itself once more, so it is on top whatever the slider's order).
 */
@Composable
fun RingThumb(enabled: Boolean = true, height: Dp = 44.dp, dot: Boolean = false) {
    val color = ringColor(enabled)
    Box(Modifier.size(width = RING_SIZE, height = height), contentAlignment = Alignment.Center) {
        Box(Modifier.size(RING_SIZE).background(ringFill(), CircleShape).border(RING_STROKE, color, CircleShape))
        // On a slider with stop dots: the stop it stands on shows in the ring too
        if (dot) Box(Modifier.size(STOP_DOT).background(stopDot(color), CircleShape))
    }
}

/**
 * The thick line of these sliders: the track at 16 dp, as the equaliser draws it. No tick marks for the steps of a
 * stepped slider with many steps: they would run together into a line of their own along the track.
 * Only a slider with a few coarse steps (Now playing swipe, the lyrics' text size and opacity) shows them: [stops]
 * small dots, one at each place it snaps to, the end ones in the middle of the track's round ends.
 *
 * [range] is the slider's value range (the state doesn't hand it out). Drawn here instead of by SliderDefaults.Track:
 * both parts run on to the handle's centre and the ring is drawn over them, filled, so there is no gap on either side.
 */
@Composable
fun ThickTrack(state: SliderState, range: ClosedFloatingPointRange<Float>, enabled: Boolean = true, stops: Int = 0) {
    val (active, inactive) = thickTrackColors(enabled)
    val ringColor = ringColor(enabled)
    val fill = ringFill()
    // The stop dots: grey where they would be white, in their colour where they are dark
    val dotOnFill = stopDot(fill)
    val dotOnTrack = stopDot(active)
    val dotInRing = stopDot(ringColor)
    Box(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .drawBehind {
                val ring = RING_SIZE.toPx()
                val fraction = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                // The slider keeps the track half a handle in from its ends, so the handle's centre lies on the track itself
                val center = size.width * fraction
                drawThickBars(center, size.height, active, inactive)
                // The places it snaps to: dark on the filled part, in the accent on the rest; none under the ring
                if (stops >= 2) {
                    val dot = STOP_DOT.toPx() / 2
                    val end = size.height / 2
                    for (i in 0 until stops) {
                        val x = (size.width * i / (stops - 1)).coerceIn(end, size.width - end)
                        if (abs(x - center) < ring / 2 + dot) continue
                        drawCircle(if (x < center) dotOnFill else dotOnTrack, radius = dot, center = Offset(x, size.height / 2))
                    }
                }
                // The ring over both, as RingThumb draws it
                val stroke = RING_STROKE.toPx()
                val middle = Offset(center, size.height / 2)
                drawCircle(fill, radius = ring / 2, center = middle)
                drawCircle(ringColor, radius = ring / 2 - stroke / 2, center = middle, style = Stroke(stroke))
                if (stops >= 2) drawCircle(dotInRing, radius = STOP_DOT.toPx() / 2, center = middle)
            },
    )
}

/** The filled part of a thick track and the rest of it. */
@Composable
internal fun thickTrackColors(enabled: Boolean): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val active = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.38f)
    // On the light base the default (the secondary container) is as light as the surface it sits on, the volume's pop-up
    val inactive = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.12f)
        scheme.surface.luminance() > 0.5f -> scheme.outline.copy(alpha = 0.45f)
        else -> scheme.secondaryContainer
    }
    return active to inactive
}

/**
 * The two parts of a thick track, [height] high and centred in the height: round at the outer ends, nearly square
 * where they meet at [center], the filled part in [active] and the rest in [inactive].
 */
internal fun DrawScope.drawThickBars(center: Float, height: Float, active: Color, inactive: Color) {
    val top = (size.height - height) / 2
    val outer = CornerRadius(height / 2)
    val inner = CornerRadius(2.dp.toPx())
    fun bar(left: Float, right: Float, leftCorner: CornerRadius, rightCorner: CornerRadius, color: Color) {
        drawPath(
            Path().apply {
                addRoundRect(RoundRect(left, top, right, top + height, leftCorner, rightCorner, rightCorner, leftCorner))
            },
            color,
        )
    }
    if (center > 0f) bar(0f, center, outer, inner, active)
    if (center < size.width) bar(center, size.width, inner, outer, inactive)
}

@Composable
internal fun ringColor(enabled: Boolean): Color =
    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

/**
 * A stop dot in [color], but grey where it would be white (on the dark base the empty part and the ring, on the light
 * base the filled part): white dots stood out more than the steps they mark.
 */
@Composable
private fun stopDot(color: Color): Color = if (color.luminance() > 0.5f) MaterialTheme.colorScheme.outline else color

/** White inside the ring on the light base, black on the dark one. */
@Composable
internal fun ringFill(): Color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.White else Color.Black

private val RING_SIZE = 20.dp
private val STOP_DOT = 4.dp
private val RING_STROKE = 2.dp
