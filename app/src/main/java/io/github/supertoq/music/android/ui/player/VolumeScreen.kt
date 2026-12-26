package io.github.supertoq.music.android.ui.player

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.settings.outputName
import io.github.supertoq.music.android.ui.theme.LocalAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The System volume page, from the output page's System volume step. At the top a Hi-Fi
 * knob that only shows the volume: its round scale lit white (black on the light base) to the step, its pointer in the
 * first accent, the step in dB on the output playing now and in percent inside it, "VOLUME" under it as on an
 * amplifier's front. Below, a long upright slider sets it, from where it is (a tap doesn't jump, so nothing gets loud
 * by mistake), under the slider a Mute key, as on a mixing desk, and what the system volume does. Follows the volume keys
 * and other apps live.
 */
@Composable
fun VolumeScreen(onBack: () -> Unit, topInsets: Boolean = true) {
    val app = LocalContext.current.applicationContext as MusicApplication
    val outputs by app.outputs.system.collectAsStateWithLifecycle()
    val output = outputs.current
    val volume = rememberMediaVolume()
    val db = remember(volume.index, output) { volume.decibels() }
    val percent = stringResource(R.string.desc_volume_percent, volume.percent)
    // What the knob says, large, and below it smaller
    val (main, second) = when {
        volume.fixed -> stringResource(R.string.label_volume_fixed) to ""
        volume.muted -> stringResource(R.string.label_volume_muted) to percent
        db == null -> percent to ""
        else -> stringResource(R.string.label_decibels, decibels(db)) to percent
    }
    val state = listOfNotNull(main, second.ifEmpty { null }).joinToString(", ")
    // The page's whole height, so the slider can take what the rest leaves (all on one screen)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight - PAGE_CHROME.dp
        SettingsPage(
            title = stringResource(R.string.label_stage_volume),
            subtitle = output?.let { outputName(it) },
            onBack = onBack,
            topInsets = topInsets,
        ) {
            FitSlider(
                room = room,
                top = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 20.dp)) {
                        VolumeKnob(volume, main, second, Modifier.padding(top = 8.dp))
                        // Spaced out in capitals, as printed under an amplifier's knob
                        Text(
                            stringResource(R.string.label_volume_panel).uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = PANEL_SPACING.sp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                },
                slider = { VolumeSlider(volume, state) },
                // Under the key one line in the small type of the notes
                bottom = {
                    if (!volume.fixed) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MuteKey(volume, Modifier.padding(top = 20.dp))
                        Text(
                            stringResource(R.string.msg_system_volume),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        )
                    }
                },
            )
        }
    }
}

/**
 * Mute as a mixing desk has it under a fader: a key as wide as the slider, "MUTE" in
 * spaced capitals as "VOLUME" above, lit when on: filled in the text's colour, as the accent is the pointer's alone.
 * A switch to TalkBack.
 */
@Composable
private fun MuteKey(volume: MediaVolume, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val on = volume.muted
    Box(
        modifier
            .size(SLIDER_WIDTH.dp, MUTE_KEY_HEIGHT.dp)
            .clip(RoundedCornerShape(MUTE_KEY_CORNER.dp))
            .background(if (on) colors.onSurface else colors.surfaceContainerHighest)
            .toggleable(value = on, role = Role.Switch, onValueChange = { volume.toggleMute() }),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.label_volume_mute).uppercase(),
            // A size below "VOLUME", the key's label being the smaller part
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = KEY_SPACING.sp, fontWeight = FontWeight.Medium),
            color = if (on) colors.surface else colors.onSurface,
        )
    }
}

/**
 * [top], [slider] and [bottom] one under the other, centred, the slider as long as [room] leaves it after the others,
 * between [SLIDER_MIN] and [SLIDER_MAX]: so the page fits the screen on most phones, at any text size the others
 * measure at; on a very small screen it still scrolls.
 */
@Composable
private fun FitSlider(room: Dp, top: @Composable () -> Unit, slider: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    Layout(contents = listOf(top, slider, bottom), modifier = Modifier.fillMaxWidth()) { (above, middle, below), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val topPlaced = above.map { it.measure(loose) }
        val bottomPlaced = below.map { it.measure(loose) }
        val used = topPlaced.sumOf { it.height } + bottomPlaced.sumOf { it.height }
        val length = (room.roundToPx() - used).coerceIn(SLIDER_MIN.dp.roundToPx(), SLIDER_MAX.dp.roundToPx())
        val sliderPlaced = middle.map { it.measure(Constraints(maxWidth = constraints.maxWidth, minHeight = length, maxHeight = length)) }
        val width = constraints.maxWidth
        layout(width, used + sliderPlaced.sumOf { it.height }) {
            var y = 0
            for (placeable in topPlaced + sliderPlaced + bottomPlaced) {
                placeable.placeRelative((width - placeable.width) / 2, y)
                y += placeable.height
            }
        }
    }
}

/** How far up the scale and the slider are lit: nothing when muted. */
private val MediaVolume.lit: Float
    get() = if (muted) 0f else (index - min).toFloat() / (max - min).coerceAtLeast(1)

/**
 * The knob, only to look at, drawn on a square of [KNOB] units (dp): a scale of [MARKS] marks over 270°, every
 * [MARK_LONG]th long (each 10 %), the same on every phone however many steps its volume has, lit to the volume in the
 * text's colour; the knob's body with a short thick pointer at its rim, the only part in the first accent; [main] and
 * [second] inside it.
 */
@Composable
private fun VolumeKnob(volume: MediaVolume, main: String, second: String, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val look = if (dark) KNOB_DARK else KNOB_LIGHT
    val pointer = LocalAccent.current
    val marks = MaterialTheme.colorScheme.onSurface
    val lit = volume.lit
    val shown = !volume.fixed && !volume.muted && volume.index > volume.min
    Box(modifier.size(KNOB.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / KNOB
            val center = Offset(size.width / 2, size.height / 2)
            fun at(radius: Float, t: Float): Offset {
                val a = (SCALE_START + SCALE_SWEEP * t) * PI.toFloat() / 180f
                return Offset(center.x + radius * u * cos(a), center.y + radius * u * sin(a))
            }
            for (j in 0 until MARKS) {
                val t = j.toFloat() / (MARKS - 1)
                val long = j % MARK_LONG == 0
                drawLine(
                    if (shown && t <= lit + 0.0001f) marks else look.off,
                    at(if (long) LONG_INNER else SHORT_INNER, t),
                    at(SCALE_OUTER, t),
                    strokeWidth = (if (long) 2f else 1.2f) * u,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(look.body, BODY * u, center)
            drawCircle(look.ring, BODY * u, center, style = Stroke(1f * u))
            drawLine(
                if (!volume.fixed && !volume.muted) pointer else look.off,
                at(POINTER_INNER, lit),
                at(POINTER_OUTER, lit),
                strokeWidth = 8f * u,
                cap = StrokeCap.Round,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, style = MaterialTheme.typography.headlineSmall)
            // Kept when empty, so the value doesn't jump
            Text(second.ifEmpty { " " }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The slider that sets the volume: upright, [SLIDER_WIDTH] wide and as long as [FitSlider] makes it, solid, filled
 * from below in the text's colour. Dragging moves the volume from where it is, its whole range over the slider's length; a tap
 * doesn't jump. Each mark of the knob's scale passed is a tick to the finger, as a knob's detent.
 */
@Composable
private fun VolumeSlider(volume: MediaVolume, state: String, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // A little softer than the text: so large an area in the text's colour glares, above all on the dark theme
    val fill = if (dark) SLIDER_FILL_DARK else SLIDER_FILL_LIGHT
    val off = if (dark) KNOB_DARK.off else KNOB_LIGHT.off
    val label = stringResource(R.string.label_stage_volume)
    val steps = (volume.max - volume.min).coerceAtLeast(1)
    val enabled = !volume.fixed
    fun mark(index: Int): Int = floor((index - volume.min).toFloat() / steps * (MARKS - 1) + 0.0001f).toInt()
    fun step(to: Int) {
        val index = to.coerceIn(volume.min, volume.max)
        if (index == volume.index) return
        val before = mark(volume.index)
        volume.set(index)
        if (mark(index) != before) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
    Canvas(
        modifier
            .width(SLIDER_WIDTH.dp)
            .fillMaxHeight()
            .semantics {
                contentDescription = label
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(volume.index.toFloat(), volume.min.toFloat()..volume.max.toFloat(), (steps - 1).coerceAtLeast(0))
                if (enabled) setProgress { value -> step(value.roundToInt()); true }
            }
            .pointerInput(volume.min, volume.max, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // From where the volume is: up is louder, the whole range over the slider's length
                    val start = volume.index
                    val length = size.height.toFloat()
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        step(start + ((down.position.y - change.position.y) / length * steps).roundToInt())
                        change.consume()
                    }
                }
            },
    ) {
        val corner = CornerRadius(SLIDER_CORNER.dp.toPx())
        drawRoundRect(track, cornerRadius = corner)
        val lit = if (volume.fixed) 1f else volume.lit
        if (lit > 0f) {
            val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
            clipPath(shape) {
                val top = size.height * (1f - lit)
                drawRect(if (enabled) fill else off, Offset(0f, top), Size(size.width, size.height - top))
            }
        }
    }
}

private class KnobLook(val off: Color, val body: Color, val ring: Color)

private val KNOB_DARK = KnobLook(off = Color(0xFF3A3A3A), body = Color(0xFF141414), ring = Color(0xFF3A3A3A))
private val KNOB_LIGHT = KnobLook(off = Color(0xFFCFCFCF), body = Color.White, ring = Color(0xFFD6D6D6))

/**
 * The slider's fill: about 8 L* nearer the page than the text (#F2F2F2 and #1A1A1A), the same small step on both
 * themes; on the dark one it gives off about a fifth less light (15.2 : 1 against the page instead of 18.8 : 1).
 */
private val SLIDER_FILL_DARK = Color(0xFFDBDBDB)
private val SLIDER_FILL_LIGHT = Color(0xFF292929)

/** The knob's square, in dp; every length below in the same units. */
private const val KNOB = 260f
private const val BODY = 84f
/** The pointer at the body's rim, short, so the value fits inside. */
private const val POINTER_INNER = 64f
private const val POINTER_OUTER = 78f
private const val LONG_INNER = 100f
private const val SHORT_INNER = 104f
private const val SCALE_OUTER = 114f

/** 61 marks, every sixth long: one each 10 %, on every phone (not one a step, which a volume of many steps blurred). */
private const val MARKS = 61
private const val MARK_LONG = 6

/** From the bottom left (135°, clockwise) to the bottom right, as a Hi-Fi knob turns. */
private const val SCALE_START = 135f
private const val SCALE_SWEEP = 270f

/**
 * The slider, upright and solid; its length, what the screen leaves between these two, is
 * the finger's way for the whole range.
 */
private const val SLIDER_WIDTH = 76f
private const val SLIDER_MIN = 160f
private const val SLIDER_MAX = 300f

/** Above and around the page's content: its bar (64) and SettingsPage's padding (8 above, 24 below). */
private const val PAGE_CHROME = 96f
private const val SLIDER_CORNER = 16f

/** The Mute key: as wide as the slider, its corners a little smaller, as it is much shorter. */
private const val MUTE_KEY_HEIGHT = 40f
private const val MUTE_KEY_CORNER = 12f

/** The space between the letters of "MUTE", in sp. */
private const val KEY_SPACING = 3f

/** The space between the letters of "VOLUME", in sp. */
private const val PANEL_SPACING = 4f
