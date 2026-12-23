package io.github.supertoq.music.android.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import io.github.supertoq.music.android.ui.components.drawThickBars
import io.github.supertoq.music.android.ui.components.ringColor
import io.github.supertoq.music.android.ui.components.ringFill
import io.github.supertoq.music.android.ui.components.thickTrackColors
import io.github.supertoq.music.android.ui.theme.LocalAccent

/**
 * How the volume slider in Now playing looks (Settings > UI and behavior > Volume slider, owner's request 22.12.2026):
 * [CAPSULE] the thick track with an upright capsule holding a line in the first accent (the default); [SCALE] marks
 * lit up to a pointer, as the System volume page's knob; [SEGMENTS] LED-like segments lit up to a thin pointer.
 * [SCALE] and [SEGMENTS] have the same marks on every phone, however many steps its volume has.
 */
enum class VolumeSliderStyle {
    CAPSULE, SCALE, SEGMENTS;

    /**
     * How many of its marks or segments this style lights at [fraction] (0 to 1): what a tick to the finger follows.
     * A mark is lit once the pointer has reached it, a segment once the pointer has passed its middle.
     */
    fun lit(fraction: Float): Int = when (this) {
        CAPSULE -> 0
        SCALE -> floor(fraction.coerceIn(0f, 1f) * DIVISIONS + 0.0001f).toInt() + 1
        SEGMENTS -> floor(fraction.coerceIn(0f, 1f) * DIVISIONS + 0.5f + 0.0001f).toInt()
    }
}

/**
 * The volume slider's track in [style] at [fraction] (0 to 1), with its handle or pointer: the slider's own handle is
 * left empty and everything is drawn here. [lit] false (muted, or at the lowest step) leaves the marks and segments
 * unlit, as the knob does; [muted] grays the pointer.
 */
@Composable
internal fun VolumeTrack(
    style: VolumeSliderStyle,
    fraction: Float,
    lit: Boolean,
    muted: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth().height(VOLUME_TRACK_HEIGHT),
) {
    val (active, inactive) = thickTrackColors(enabled)
    val off = volumeOffColor()
    val colors = VolumeColors(
        active = active,
        inactive = inactive,
        off = off,
        outline = ringColor(enabled),
        fill = ringFill(),
        pointer = if (enabled && !muted) LocalAccent.current else off,
    )
    Box(modifier.drawBehind { drawVolume(style, fraction.coerceIn(0f, 1f), lit, colors) })
}

/**
 * [VolumeTrack] as a picture for the settings, [width] wide: drawn at the size it has in the volume bar and shrunk as
 * a whole, so it keeps the slider's proportions (owner's request 22.12.2026).
 */
@Composable
internal fun VolumeTrackPreview(style: VolumeSliderStyle, fraction: Float, width: Dp, modifier: Modifier = Modifier) {
    val scale = width / PREVIEW_SOURCE_WIDTH
    Box(modifier.size(width, VOLUME_TRACK_HEIGHT * scale), contentAlignment = Alignment.Center) {
        VolumeTrack(
            style, fraction, lit = true, muted = false, enabled = true,
            modifier = Modifier.requiredSize(PREVIEW_SOURCE_WIDTH, VOLUME_TRACK_HEIGHT).graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        )
    }
}

/** How tall the track is laid out: room for the capsule and the pointers, within the volume bar's 48 dp. */
internal val VOLUME_TRACK_HEIGHT = 32.dp

/** The volume bar's track on a phone about 384 dp wide: the size the previews are drawn at before they shrink. */
private val PREVIEW_SOURCE_WIDTH = 208.dp

private class VolumeColors(val active: Color, val inactive: Color, val off: Color, val outline: Color, val fill: Color, val pointer: Color)

private fun DrawScope.drawVolume(style: VolumeSliderStyle, fraction: Float, lit: Boolean, colors: VolumeColors) {
    val x = size.width * fraction
    val middle = size.height / 2
    val shown = if (lit) style.lit(fraction) else 0
    fun upright(color: Color, width: Float, height: Float) =
        drawLine(color, Offset(x, middle - height / 2), Offset(x, middle + height / 2), strokeWidth = width, cap = StrokeCap.Round)
    when (style) {
        VolumeSliderStyle.CAPSULE -> {
            drawThickBars(x, 16.dp.toPx(), colors.active, colors.inactive)
            val width = 14.dp.toPx()
            val height = 28.dp.toPx()
            val stroke = 2.dp.toPx()
            drawRoundRect(colors.fill, Offset(x - width / 2, middle - height / 2), Size(width, height), CornerRadius(width / 2))
            drawRoundRect(
                colors.outline,
                Offset(x - width / 2 + stroke / 2, middle - height / 2 + stroke / 2),
                Size(width - stroke, height - stroke),
                CornerRadius((width - stroke) / 2),
                style = Stroke(stroke),
            )
            upright(colors.pointer, 2.5.dp.toPx(), 16.dp.toPx())
        }
        VolumeSliderStyle.SCALE -> {
            for (i in 0..DIVISIONS) {
                val at = size.width * i / DIVISIONS
                val long = i % LONG_EVERY == 0
                val height = (if (long) 22.dp else 12.dp).toPx()
                drawLine(
                    if (i < shown) colors.active else colors.off,
                    Offset(at, middle - height / 2),
                    Offset(at, middle + height / 2),
                    strokeWidth = (if (long) 2.5.dp else 2.dp).toPx(),
                    cap = StrokeCap.Round,
                )
            }
            upright(colors.pointer, 4.dp.toPx(), 30.dp.toPx())
        }
        VolumeSliderStyle.SEGMENTS -> {
            // The gaps grow and shrink with the width, so a small preview keeps the look
            val gap = size.width * SEGMENT_GAP
            val width = (size.width - gap * (DIVISIONS - 1)) / DIVISIONS
            val height = 16.dp.toPx()
            for (i in 0 until DIVISIONS) {
                drawRoundRect(
                    if (i < shown) colors.active else colors.off,
                    Offset(i * (width + gap), middle - height / 2),
                    Size(width, height),
                    CornerRadius(2.dp.toPx()),
                )
            }
            upright(colors.pointer, 3.dp.toPx(), 28.dp.toPx())
        }
    }
}

/** The scale's steps of 5 %: 21 marks or 20 segments. */
private const val DIVISIONS = 20

/** Every tenth mark long: at 0, 50 and 100 %. */
private const val LONG_EVERY = 10

/** The gap between segments as a share of the track's width: 3 dp on the volume bar's track of about 208 dp. */
private const val SEGMENT_GAP = 0.0144f

/** The gray of what isn't lit, on the dark base or the light one; also the dot under the output icon when nothing changes. */
@Composable
internal fun volumeOffColor(): Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) OFF_DARK else OFF_LIGHT

/** Marks and segments not lit, on the volume bar's surface. */
private val OFF_DARK = Color(0xFF4A4A4A)
private val OFF_LIGHT = Color(0xFFBDBDBD)
