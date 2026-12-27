@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.player

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.playback.LevelMeter
import io.github.supertoq.music.android.playback.ReplayGainMode
import io.github.supertoq.music.android.ui.components.RowIcon
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.groupShapes
import io.github.supertoq.music.android.ui.components.settingsRowColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlinx.coroutines.delay

/**
 * The Level meter page, from the output page's Level meter step: left and right on a dBFS scale, each
 * with its peak held for a while as a mark and a number, so it shows whether and by how much it goes over 0 dBFS; the
 * highest peak and how often it went over since the page was opened or reset. Measured only while on screen. Below, two
 * tiles lead to where a level going over is set right: the equaliser's pre-amp and the ReplayGain group,
 * each with what counts for it; Back returns here, the meter starting afresh.
 *
 * @param asFile Bit-perfect: the file's own level, nothing in Music changes it (and no tiles)
 * @param onOpenEqualizer The equaliser of the device playing now, at its pre-amp
 * @param onOpenReplayGain Settings > Playback with its ReplayGain group on top: Pre-amp for files without tags and
 *   Prevent clipping
 */
@Composable
fun LevelScreen(asFile: Boolean, onBack: () -> Unit, onOpenEqualizer: () -> Unit, onOpenReplayGain: () -> Unit, topInsets: Boolean = true) {
    val levels = rememberChannelLevels()
    val colors = meterColors()
    val over = METER_OVER_COLOR
    SettingsPage(
        title = stringResource(R.string.label_stage_level),
        subtitle = stringResource(if (asFile) R.string.label_level_as_file else R.string.label_level_before_volume),
        onBack = onBack,
        topInsets = topInsets,
    ) {
        SettingsGroup {
            row { shapes ->
                SegmentedListItem(onClick = {}, shapes = shapes, colors = settingsRowColors()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        ChannelMeter(stringResource(R.string.label_channel_left), stringResource(R.string.desc_channel_left), levels.left, colors)
                        Spacer(Modifier.height(12.dp))
                        ChannelMeter(stringResource(R.string.label_channel_right), stringResource(R.string.desc_channel_right), levels.right, colors)
                        Spacer(Modifier.height(6.dp))
                        MeterScale()
                    }
                }
            }
            row { shapes ->
                val highest = levels.highestDb.floatValue
                SegmentedListItem(
                    onClick = {},
                    shapes = shapes,
                    colors = settingsRowColors(),
                    supportingContent = {
                        Text(
                            if (highest > METER_SILENT_DB) stringResource(R.string.label_db_value, dbText(highest)) else stringResource(R.string.label_no_peak_yet),
                            color = if (highest > 0f) over else Color.Unspecified,
                        )
                    },
                    trailingContent = { TextButton(onClick = { levels.reset() }) { Text(stringResource(R.string.button_reset)) } },
                ) {
                    Text(stringResource(R.string.label_highest_peak))
                }
            }
            row { shapes ->
                val count = levels.overs.intValue
                SegmentedListItem(
                    onClick = {},
                    shapes = shapes,
                    colors = settingsRowColors(),
                    supportingContent = {
                        Text(
                            if (count == 0) stringResource(R.string.label_overs_none) else pluralStringResource(R.plurals.label_over_count, count, count),
                            color = if (count > 0) over else Color.Unspecified,
                        )
                    },
                ) {
                    Text(stringResource(R.string.label_over_zero))
                }
            }
        }
        if (!asFile) LevelTiles(onOpenEqualizer, onOpenReplayGain)
        // In the small type of the notes, as on the Backup and restore page
        SettingsNote(stringResource(if (asFile) R.string.msg_level_file else R.string.msg_level))
    }
}

/**
 * The tiles side by side, always shown: the equaliser with its pre-amp, ReplayGain with
 * whether Prevent clipping is on, shortened to fit and read out in full; "Off" when the stage is off. The same height,
 * also when a text takes two lines.
 */
@Composable
private fun LevelTiles(onOpenEqualizer: () -> Unit, onOpenReplayGain: () -> Unit) {
    val app = LocalContext.current.applicationContext as MusicApplication
    val equalizer by app.equalizer.state.collectAsStateWithLifecycle()
    // From DataStore a moment later: no line until it came, rather than a wrong one
    val gain by app.preferences.gain.collectAsStateWithLifecycle(null)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        LevelTile(
            R.drawable.ic_equalizer,
            stringResource(R.string.title_equalizer),
            if (equalizer.enabled) stringResource(R.string.label_tile_preamp, decibels(equalizer.current.preampDb)) else stringResource(R.string.label_eq_off),
            onOpenEqualizer,
            Modifier.weight(1f),
        )
        LevelTile(
            R.drawable.ic_graphic_eq,
            stringResource(R.string.title_replaygain),
            gain?.let {
                stringResource(
                    when {
                        it.mode == ReplayGainMode.OFF -> R.string.label_rg_off
                        it.preventClipping -> R.string.label_tile_clipping_on
                        else -> R.string.label_tile_clipping_off
                    },
                )
            }.orEmpty(),
            onOpenReplayGain,
            Modifier.weight(1f),
            valueDescription = gain?.takeIf { it.mode != ReplayGainMode.OFF }?.let {
                stringResource(if (it.preventClipping) R.string.desc_tile_clipping_on else R.string.desc_tile_clipping_off)
            },
        )
    }
}

/**
 * A tile: the stage's icon in the rows' circle, its name and its value, on the groups' colour and outer corners; a
 * shortened value is read out as [valueDescription].
 */
@Composable
private fun LevelTile(
    @DrawableRes icon: Int,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier,
    valueDescription: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = groupShapes(0, 1).shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(Modifier.padding(TILE_PADDING)) {
            RowIcon(icon)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (valueDescription != null) Modifier.semantics { contentDescription = valueDescription } else Modifier,
            )
        }
    }
}

/** A channel: its letter, the bar with the held peak as a mark, the held peak as a number (red above 0 dBFS). */
@Composable
private fun ChannelMeter(letter: String, name: String, level: ChannelLevel, colors: MeterColors) {
    val held = level.heldDb.floatValue
    val value = if (held > METER_SILENT_DB) dbText(held) else "–"
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name: $value dBFS" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(letter, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(LETTER_WIDTH))
        Box(
            Modifier
                .weight(1f)
                .height(BAR_HEIGHT)
                .drawBehind { drawChannelBar(meterFraction(level.shownDb.floatValue), meterFraction(held), colors) },
        )
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = if (held > 0f) colors.over else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.width(VALUE_WIDTH),
        )
    }
}

/** The scale under the bars: its marks in dBFS, each centred where the bars reach it. */
@Composable
private fun MeterScale() {
    val style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Spacer(Modifier.width(LETTER_WIDTH))
        Layout(
            content = { SCALE_MARKS.forEach { Text(if (it > 0) "+$it" else if (it < 0) "−${-it}" else "0", style = style, color = color) } },
            modifier = Modifier.weight(1f),
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            val width = constraints.maxWidth
            val height = placeables.maxOf { it.height }
            layout(width, height) {
                placeables.forEachIndexed { index, placeable ->
                    val centre = (width * meterFraction(SCALE_MARKS[index].toFloat())).toInt()
                    placeable.place((centre - placeable.width / 2).coerceIn(0, width - placeable.width), 0)
                }
            }
        }
        Spacer(Modifier.width(VALUE_WIDTH))
    }
}

/**
 * A bar lying down, filled from the left up to [level] (plain to 0 dBFS, red above), with a thin line at 0 dBFS and a
 * 2 dp mark at [held] that reaches beyond the bar. The scale's other marks are only under the bars (MeterScale).
 */
private fun DrawScope.drawChannelBar(level: Float, held: Float, colors: MeterColors) {
    val radius = CornerRadius(size.height / 2)
    val zero = size.width * METER_ZERO_AT
    drawRoundRect(colors.empty, Offset.Zero, size, radius)
    val filled = size.width * level
    if (filled > 0f) {
        clipRect(right = filled) {
            clipRect(right = zero) { drawRoundRect(colors.fill, Offset.Zero, size, radius) }
            clipRect(left = zero) { drawRoundRect(colors.over, Offset.Zero, size, radius) }
        }
    }
    // 0 dBFS always marked, so the room above it can be seen
    drawRect(colors.over.copy(alpha = 0.6f), Offset(zero - 0.5.dp.toPx(), 0f), Size(1.dp.toPx(), size.height))
    if (held > 0f) {
        val x = (size.width * held).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawRect(if (held > METER_ZERO_AT) colors.over else colors.fill, Offset(x - 1.dp.toPx(), -3.dp.toPx()), Size(2.dp.toPx(), size.height + 6.dp.toPx()))
    }
}

/** "−3.2", "+1.4" in the user's numbers. */
private fun dbText(db: Float): String {
    val rounded = Math.round(db * 10f) / 10f
    val text = String.format(Locale.getDefault(), "%.1f", abs(rounded))
    return when {
        rounded > 0f -> "+$text"
        rounded < 0f -> "−$text"
        else -> text
    }
}

/**
 * The meter's colours: the empty part in the timeline's grey, the fill white (on dark) or the text colour, red above 0.
 */
@Composable
internal fun meterColors() = MeterColors(
    empty = MaterialTheme.colorScheme.outlineVariant,
    fill = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.White else MaterialTheme.colorScheme.onSurface,
    over = METER_OVER_COLOR,
)

/**
 * Has the sink measure the level while this composable's screen is started (LevelMeter.watch), and stop when it isn't
 * or is gone. Each page showing a meter does it on its own, so one leaving doesn't stop the other's.
 */
@Composable
internal fun WatchLevel() {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var watching = false
        val observer = LifecycleEventObserver { _, _ ->
            val started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (started != watching) {
                watching = started
                if (started) LevelMeter.watch() else LevelMeter.unwatch()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (watching) LevelMeter.unwatch()
        }
    }
}

/** A channel as the page shows it: the level (falling back slowly) and the held peak, both in dBFS. */
@Stable
private class ChannelLevel {
    val shownDb = mutableFloatStateOf(METER_FLOOR_DB)
    val heldDb = mutableFloatStateOf(METER_SILENT_DB)
    var heldAtNs = 0L
}

@Stable
private class ChannelLevels {
    val left = ChannelLevel()
    val right = ChannelLevel()
    val highestDb = mutableFloatStateOf(METER_SILENT_DB)
    val overs = mutableIntStateOf(0)
    var over = false

    fun reset() {
        highestDb.floatValue = METER_SILENT_DB
        overs.intValue = 0
        left.heldDb.floatValue = METER_SILENT_DB
        right.heldDb.floatValue = METER_SILENT_DB
    }
}

/**
 * Left and right as heard now, measured while the page is on screen. A peak is held [HOLD_NS], then its mark falls
 * back; the highest peak and the times it went over 0 dBFS (each time it gets there from below) count until reset.
 */
@Composable
private fun rememberChannelLevels(): ChannelLevels {
    val levels = remember { ChannelLevels() }
    WatchLevel()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val peaks = FloatArray(2)
            var last = System.nanoTime()
            while (true) {
                LevelMeter.current(peaks)
                val still = peaks[0] <= 0f && peaks[1] <= 0f &&
                    listOf(levels.left, levels.right).all { it.shownDb.floatValue <= METER_FLOOR_DB && it.heldDb.floatValue <= METER_SILENT_DB }
                if (still) {
                    // Silent and nothing left to fall: no frames to draw, a look now and then
                    levels.over = false
                    delay(100)
                    last = System.nanoTime()
                    continue
                }
                withFrameNanos { }
                val now = System.nanoTime()
                val seconds = (now - last) / 1_000_000_000f
                last = now
                var loudest = METER_SILENT_DB
                listOf(levels.left to peaks[0], levels.right to peaks[1]).forEach { (channel, peak) ->
                    val db = if (peak > 0f) 20f * log10(peak) else METER_SILENT_DB
                    loudest = maxOf(loudest, db)
                    val shown = channel.shownDb.floatValue
                    channel.shownDb.floatValue = maxOf(METER_FLOOR_DB, if (db >= shown) db else maxOf(db, shown - METER_RELEASE_DB_PER_S * seconds))
                    val held = channel.heldDb.floatValue
                    if (db >= held) {
                        channel.heldDb.floatValue = db
                        channel.heldAtNs = now
                    } else if (now - channel.heldAtNs > HOLD_NS) {
                        // Held long enough: the mark falls back to what plays now, the number with it
                        val falling = maxOf(db, held - HOLD_FALL_DB_PER_S * seconds)
                        channel.heldDb.floatValue = if (falling <= METER_FLOOR_DB) METER_SILENT_DB else falling
                    }
                }
                if (loudest > levels.highestDb.floatValue) levels.highestDb.floatValue = loudest
                val over = loudest > 0f
                if (over && !levels.over) levels.overs.intValue++
                levels.over = over
            }
        }
    }
    return levels
}

/** Below anything the meter shows: no peak (silence, or none held). */
private const val METER_SILENT_DB = -200f

/** How long a peak stays held, and how fast its mark falls back afterwards. */
private const val HOLD_NS = 3_000_000_000L
private const val HOLD_FALL_DB_PER_S = 20f

private val SCALE_MARKS = listOf(-40, -30, -20, -10, -6, 0, 6)
private val TILE_GAP = 8.dp
private val TILE_PADDING = 16.dp
private val BAR_HEIGHT = 12.dp
private val LETTER_WIDTH = 20.dp
private val VALUE_WIDTH = 52.dp
