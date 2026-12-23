@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.player

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import kotlin.math.log10
import kotlinx.coroutines.delay
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.playback.AppliedGain
import io.github.supertoq.music.android.playback.AudioOutput
import io.github.supertoq.music.android.playback.Crossfeed
import io.github.supertoq.music.android.playback.CurrentOutput
import io.github.supertoq.music.android.playback.DecoderDiagnostics
import io.github.supertoq.music.android.playback.LevelMeter
import io.github.supertoq.music.android.playback.OutputKind
import io.github.supertoq.music.android.playback.SoundPath
import io.github.supertoq.music.android.playback.gainTags
import io.github.supertoq.music.android.tags.AudioCodec
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.settingsRowColors
import io.github.supertoq.music.android.ui.settings.crossfeedLabel
import io.github.supertoq.music.android.ui.settings.equalizerSummary
import io.github.supertoq.music.android.ui.settings.outputIcon
import io.github.supertoq.music.android.ui.settings.outputName
import io.github.supertoq.music.android.ui.settings.streamText
import io.github.supertoq.music.android.ui.theme.LocalAccent

/**
 * Output details (SPEC-output-and-grid §A4–§A6): the path of the sound from the file to the device
 * in three steps – File, Processing, Output device – then the system's output switcher. A page over now
 * playing, as the equalizer's (owner's decision 23.11.2026, over the SPEC's sheet), with the device
 * playing now under the title. Follows a new
 * track and a new device while open (paused, the last stream, without a line saying so – owner's
 * decision); color marks what changes the sound (§A5.2).
 *
 * @param details Null with an empty queue: only the device and the switcher show
 * @param onOpenDevice A USB device's page in Settings > Devices, by its key (without its Equalizer group)
 */
@Composable
fun OutputPathScreen(
    details: Track?,
    gain: AppliedGain?,
    onBack: () -> Unit,
    onOpenDevice: (String) -> Unit,
    /** Settings > Playback, where ReplayGain is set. */
    onOpenPlayback: () -> Unit,
    /** Settings > Playback scrolled to its DSD group. */
    onOpenDsd: () -> Unit,
    /** The equalizer of the device playing now. */
    onOpenEqualizer: () -> Unit,
    /** The crossfeed of a device, by its key: the one playing now. */
    onOpenCrossfeed: (String) -> Unit,
    /** The Level meter page; true when the meter shows the file's own level (bit-perfect). */
    onOpenLevel: (Boolean) -> Unit,
    /** The File page; true when a DSD file goes on as DoP. */
    onOpenFile: (Boolean) -> Unit,
    /** The System volume page, with its knob. */
    onOpenVolume: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as MusicApplication
    val decoding by DecoderDiagnostics.state.collectAsStateWithLifecycle()
    val outputs by app.outputs.system.collectAsStateWithLifecycle()
    val devices by app.outputs.devices.collectAsStateWithLifecycle()
    val stream by app.bitPerfect.stream.collectAsStateWithLifecycle()
    val equalizer by app.equalizer.state.collectAsStateWithLifecycle()
    // The settings come from DataStore a moment later than the rest: the steps wait for them (the top bar doesn't), so
    // they show as they will stay
    val gainRead by app.preferences.gain.collectAsStateWithLifecycle(null)
    val dsdPcmRateRead by app.preferences.dsdPcmRate.collectAsStateWithLifecycle(null)
    val dsdBoostRead by app.preferences.dsdBoost.collectAsStateWithLifecycle(null)
    val output = outputs.current
    val volume = rememberMediaVolume()
    SettingsPage(
        title = stringResource(R.string.title_output),
        subtitle = output?.let { outputName(it) },
        onBack = onBack,
        topInsets = false,
    ) {
        val gainSettings = gainRead ?: return@SettingsPage
        val dsdPcmRate = dsdPcmRateRead ?: return@SettingsPage
        val dsdBoost = dsdBoostRead ?: return@SettingsPage
        // One child of the page's column: its 16 dp gaps would break the timeline's line between the steps
        Column(Modifier.fillMaxWidth()) {
            val usbSwitchOn = output?.kind == OutputKind.USB && devices.deviceFor(output).bitPerfect
            val crossfeed = devices.crossfeedFor(output)
            val path = details?.let {
                SoundPath.of(
                    SoundPath.Input(
                        dsdRate = it.sampleRate.takeIf { _ -> it.codec == AudioCodec.DSD },
                        sampleRate = it.sampleRate,
                        // Music's ALAC decoder hands 20-bit samples on as 24-bit ones (the low bits zero), carried exactly
                        bits = it.bitsPerSample.takeIf { _ -> it.codec != AudioCodec.DSD }?.let { b -> if (it.codec == AudioCodec.ALAC && b == 20) 24 else b },
                        channels = it.channels,
                        usbSwitchOn = usbSwitchOn,
                        stream = stream,
                        gainMode = gainSettings.mode,
                        gain = gain,
                        // The same file the gain was computed from (PlayerViewModel.gain reads it from details)
                        hasGainTags = it.gainTags().let { tags -> tags.trackGainDb != null || tags.albumGainDb != null },
                        equalizerOn = equalizer.enabled,
                        equalizerChanges = SoundPath.changes(equalizer.current),
                        dsdPcmRate = dsdPcmRate,
                        dsdBoost = dsdBoost,
                        crossfeed = crossfeed,
                        volumeAttenuates = volume.attenuates,
                    ),
                )
            }
            // The level leaving Music, after every processing step and before the volume control (only measured while this page is seen)
            val level = rememberOutputLevel()
            val meterColors = meterColors()
            if (details != null && path != null) {
                Step(R.drawable.ic_audio_file, stringResource(R.string.title_step_file), NodeLook.END) {
                    SettingsGroup {
                        row { shapes ->
                            // The codec in the first accent, as the codec label has it; below it, how the file becomes samples, in
                            // place of Track details' decoder switch (owner's decision 20.12.2026). Leads to the File page
                            val dop = path.dsd is SoundPath.Dsd.AsDop
                            val method = decodingMethod(details, dop, decoding)
                            SegmentedListItem(
                                onClick = { onOpenFile(dop) },
                                shapes = shapes,
                                colors = settingsRowColors(),
                                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                                supportingContent = method?.let { { Text(it) } },
                            ) {
                                Text(fileText(details), color = LocalAccent.current)
                            }
                        }
                    }
                }
                Step(R.drawable.ic_tune_vertical, stringResource(R.string.title_step_in_music), if (path.changes) NodeLook.CHANGES else NodeLook.NEUTRAL) {
                    SettingsGroup {
                        path.dsd?.let { dsd ->
                            row { shapes ->
                                Stage(shapes, R.drawable.ic_album, stringResource(R.string.label_stage_dsd), dsdText(dsd), path.dsdChanges, onOpenDsd)
                            }
                        }
                        row { shapes ->
                            Stage(shapes, R.drawable.ic_graphic_eq, stringResource(R.string.title_replaygain), gainText(path.gain), path.gainChanges, onOpenPlayback)
                        }
                        row { shapes ->
                            val text = when (path.equalizer) {
                                SoundPath.Equalizer.OFF -> stringResource(R.string.label_eq_off)
                                SoundPath.Equalizer.SKIPPED -> stringResource(R.string.label_skipped_bit_perfect)
                                // The preset of the device playing now, "(modified)" as the Settings row has it
                                SoundPath.Equalizer.ON -> equalizerSummary(equalizer)
                            }
                            Stage(shapes, R.drawable.ic_equalizer, stringResource(R.string.title_equalizer), text, path.equalizerChanges, onOpenEqualizer)
                        }
                        // The crossfeed, set on the device's page; only for headphones, as it is only heard there
                        output?.takeIf { Crossfeed.offeredOn(it.kind) }?.let { device ->
                            row { shapes ->
                                val text = when (path.crossfeed) {
                                    SoundPath.CrossfeedStage.OFF -> crossfeedLabel(Crossfeed.OFF)
                                    SoundPath.CrossfeedStage.SKIPPED -> stringResource(R.string.label_skipped_bit_perfect)
                                    SoundPath.CrossfeedStage.STEREO_ONLY -> stringResource(R.string.label_crossfeed_stereo_only)
                                    SoundPath.CrossfeedStage.ON -> crossfeedLabel(crossfeed)
                                }
                                Stage(shapes, R.drawable.ic_headphones, stringResource(R.string.title_crossfeed), text, path.crossfeedChanges) { onOpenCrossfeed(device.key) }
                            }
                        }
                        // Where the meter measures: after the last step that changes the sound, before the volume. Bit-perfect: the file's own level
                        row { shapes ->
                            val text = stringResource(if (path.route is SoundPath.Route.Mixer) R.string.label_level_before_volume else R.string.label_level_as_file)
                            LevelStage(shapes, text, level.floatValue, meterColors) { onOpenLevel(path.route !is SoundPath.Route.Mixer) }
                        }
                        // The system volume in dB on the output playing now, then as the Now playing bar has it (owner's request
                        // 21.12.2026); followed live, keys and other apps included
                        row { shapes ->
                            val text = when {
                                path.volume == SoundPath.Volume.DEVICE -> stringResource(R.string.label_skipped_bit_perfect)
                                volume.fixed -> stringResource(R.string.label_volume_fixed)
                                volume.muted -> stringResource(R.string.label_volume_muted)
                                else -> {
                                    val percent = stringResource(R.string.desc_volume_percent, volume.percent)
                                    val db = remember(volume.index, output) { volume.decibels() }
                                    if (db == null) percent else stringResource(R.string.label_volume_level, decibels(db), percent)
                                }
                            }
                            // Leads to the System volume page while the system volume applies and can be set
                            val open = onOpenVolume.takeIf { path.volume == SoundPath.Volume.SYSTEM && !volume.fixed }
                            Stage(shapes, R.drawable.ic_volume_up, stringResource(R.string.label_stage_volume), text, path.volumeChanges, open)
                        }
                    }
                }
            }
            if (output != null) {
                Step(outputIcon(output.kind), stringResource(R.string.title_step_output_device), NodeLook.END, last = true) {
                    SettingsGroup {
                        // Only a USB device's page has more to show here – the bit-perfect switch and formats (owner's decision 27.11.2026)
                        val usb = output.kind == OutputKind.USB
                        row { shapes ->
                            SegmentedListItem(
                                onClick = { if (usb) onOpenDevice(output.key) },
                                shapes = shapes,
                                colors = settingsRowColors(),
                                trailingContent = if (usb) ({ Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) }) else null,
                                supportingContent = path?.let { { Text(routeText(output, it.route)) } },
                            ) {
                                // The device in the plain text colour, white on dark (owner's decision 19.12.2026)
                                Text(outputName(output))
                            }
                        }
                    }
                    if (path != null && path.route is SoundPath.Route.Mixer) {
                        val note = listOfNotNull(path.why?.let { whyText(it) }, stringResource(R.string.msg_system_may_convert)).joinToString(" ")
                        // In the small type of the notes (owner's request 23.12.2026)
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        )
                    }
                }
            }
            // Gone once the system had no switcher to show, as on the Devices page
            var switcher by remember { mutableStateOf(true) }
            if (switcher) {
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(onClick = { switcher = CurrentOutput.showSwitcher(context) }) {
                    Icon(painterResource(R.drawable.ic_speaker_group), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.button_switch_output), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** The node's colors: the file and the device always, In Music by whether anything changes the sound. */
private enum class NodeLook { END, CHANGES, NEUTRAL }

/**
 * A step of the timeline: a 40 dp node with the step's icon on the rail, a 2 dp line down to the
 * next node, and the step's title and rows beside it.
 */
@Composable
private fun Step(@DrawableRes icon: Int, title: String, look: NodeLook, last: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (!last) {
                    val x = 20.dp.toPx()
                    drawLine(line, Offset(x, 44.dp.toPx()), Offset(x, size.height - 4.dp.toPx()), strokeWidth = 2.dp.toPx())
                }
            },
    ) {
        Node(icon, look)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 12.dp)) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.CenterStart) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            }
            content()
        }
    }
}

@Composable
private fun Node(@DrawableRes icon: Int, look: NodeLook) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (look) {
        NodeLook.END -> colors.secondaryContainer to colors.onSecondaryContainer
        NodeLook.CHANGES -> colors.tertiaryContainer to colors.onTertiaryContainer
        NodeLook.NEUTRAL -> colors.surface to colors.onSurfaceVariant
    }
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(container)
            .then(if (look == NodeLook.NEUTRAL) Modifier.border(1.dp, colors.outline, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
    }
}

/**
 * A stage of In Music: its icon colored when it changes the sound (§A5.2), its name and state. With
 * [onClick] it leads to the stage's settings, with a chevron as the device's row (owner's decision 27.11.2026).
 */
@Composable
private fun Stage(shapes: ListItemShapes, @DrawableRes icon: Int, name: String, state: String, changes: Boolean, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = if (changes) colors.tertiaryContainer to colors.onTertiaryContainer else colors.surfaceContainerHighest to colors.onSurfaceVariant
    SegmentedListItem(
        onClick = onClick ?: {},
        shapes = shapes,
        colors = settingsRowColors(),
        leadingContent = { IconBox(icon, container, content) },
        trailingContent = onClick?.let { { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) } },
        supportingContent = { Text(state) },
    ) {
        Text(name)
    }
}

/**
 * The Level meter step: the meter itself in the circle, in place of an icon, lying as the bars of the Level meter page do,
 * inside a frame it fills. The circle stays neutral, as it doesn't change the sound, and the moving meter tells it isn't
 * off (owner's choice 19.12.2026). Leads to the Level meter page, with left and right and the peaks held.
 */
@Composable
private fun LevelStage(shapes: ListItemShapes, state: String, level: Float, colors: MeterColors, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = settingsRowColors(),
        leadingContent = {
            Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                // The bar in the middle of the circle, its frame round it (owner's request 20.12.2026, to try out)
                Box(Modifier.size(width = METER_BOX_WIDTH, height = METER_BOX_HEIGHT).drawBehind { drawLevelMeter(level, colors) })
            }
        },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
        supportingContent = { Text(state) },
    ) {
        Text(stringResource(R.string.label_stage_level))
    }
}

@Composable
private fun IconBox(@DrawableRes icon: Int, container: Color, content: Color) {
    // A circle as the rows' RowIcon (the owner, 27 Nov 2026); its colors say whether the stage changes the sound
    Box(Modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = content)
    }
}

/** The chip's text; lossy files add their sample rate ("AAC 256 kb/s, 44.1 kHz"). DSD's already names DSD64. */
@Composable
private fun fileText(details: Track): String {
    val chip = techLabel(details)
    val lossy = details.codec != AudioCodec.DSD && details.bitsPerSample == null && details.sampleRate > 0
    return if (lossy) stringResource(R.string.label_stream_format, chip, sampleRateText(details.sampleRate)) else chip
}

/**
 * How the file becomes samples (owner's request 20.12.2026), for the File step and the File page: the decoder's name as
 * the phone (or Music) calls it, or what Music does itself – reads PCM as it is, turns DSD into PCM, or hands DSD on as
 * DoP ([dop]). Null until a stream reached Music's audio path, but for DSD, whose method the settings tell. What last
 * reached the audio path: with gapless playback, the next track's already, at the very end of one.
 */
@Composable
internal fun decodingMethod(details: Track, dop: Boolean, info: DecoderDiagnostics.Info): String? = when {
    details.codec == AudioCodec.DSD -> stringResource(if (dop) R.string.label_method_dop else R.string.label_method_dsd_to_pcm)
    info.encoding == C.ENCODING_INVALID -> null
    else -> info.decoder ?: stringResource(R.string.label_method_direct_read)
}

@Composable
private fun dsdText(dsd: SoundPath.Dsd): String = when (dsd) {
    SoundPath.Dsd.AsDop -> stringResource(R.string.label_dsd_as_dop)
    is SoundPath.Dsd.ToPcm -> stringResource(if (dsd.boost) R.string.label_dsd_to_pcm_boost else R.string.label_dsd_to_pcm, sampleRateText(dsd.rate))
}

@Composable
private fun gainText(gain: SoundPath.Gain): String = when (gain) {
    SoundPath.Gain.Off -> stringResource(R.string.label_eq_off)
    SoundPath.Gain.Skipped -> stringResource(R.string.label_skipped_bit_perfect)
    SoundPath.Gain.NoTags -> stringResource(R.string.label_no_gain_tags)
    is SoundPath.Gain.PreAmp -> stringResource(R.string.label_gain_no_tags, decibels(gain.db))
    is SoundPath.Gain.Tagged -> stringResource(if (gain.album) R.string.label_gain_album else R.string.label_gain_track, decibels(gain.db))
}

/** "USB, bit-perfect: 24 bity, 96 kHz", "USB, DoP: DSD64 w 176,4 kHz, 24 bity", "Bluetooth, mikser systemowy: …". */
@Composable
private fun routeText(output: AudioOutput, route: SoundPath.Route): String = when (route) {
    is SoundPath.Route.BitPerfect -> stringResource(R.string.desc_bit_perfect_stream, streamText(route.bits, route.rate))
    is SoundPath.Route.Dop -> stringResource(R.string.desc_path_dop, dsdName(route.dsdRate), sampleRateText(route.rate), pluralStringResource(R.plurals.label_bit_count, route.bits, route.bits))
    is SoundPath.Route.Mixer -> {
        val kind = when (output.kind) {
            OutputKind.USB -> stringResource(R.string.label_kind_usb)
            OutputKind.BLUETOOTH -> stringResource(R.string.label_kind_bluetooth)
            OutputKind.WIRED -> stringResource(R.string.label_kind_wired)
            // The speaker and other outputs: the name already says what they are
            OutputKind.SPEAKER, OutputKind.OTHER -> null
        }
        if (kind != null) stringResource(R.string.desc_path_mixer, kind, sampleRateText(route.rate))
        else stringResource(R.string.desc_path_mixer_plain, sampleRateText(route.rate))
    }
}

@Composable
private fun whyText(why: SoundPath.Why): String = when (why) {
    is SoundPath.Why.NoDop -> stringResource(R.string.msg_why_not_dop, sampleRateText(why.rate))
    is SoundPath.Why.Format -> stringResource(R.string.msg_why_not_bit_perfect, pluralStringResource(R.plurals.label_bit_count, why.bits, why.bits), sampleRateText(why.rate))
    SoundPath.Why.Depth -> stringResource(R.string.msg_why_depth)
    SoundPath.Why.Channels -> stringResource(R.string.msg_why_channels)
}

/** The meter's scale in dBFS: from the floor up to a little over 0 dBFS, where the device's conversion clips. */
internal const val METER_FLOOR_DB = -50f
internal const val METER_TOP_DB = 6f

/** A level in dBFS as a share of the bar's height, one straight scale from the floor to the top. */
internal fun meterFraction(db: Float): Float = ((db - METER_FLOOR_DB) / (METER_TOP_DB - METER_FLOOR_DB)).coerceIn(0f, 1f)

/** Where 0 dBFS lies in the bar. */
internal val METER_ZERO_AT = meterFraction(0f)

internal const val METER_RELEASE_DB_PER_S = 60f

internal class MeterColors(val empty: Color, val fill: Color, val over: Color)

/** The meter above 0 dBFS: a fixed red on either base, whatever the accent. */
internal val METER_OVER_COLOR = Color(0xFFEF3350)

/**
 * The level the meter shows, 0 (floor or nothing) to 1 (+6 dBFS): measured while this page is on screen (started), not
 * otherwise. Rises with a peak at once, falls back slowly; checks only now and then while there is nothing to show.
 */
@Composable
private fun rememberOutputLevel(): MutableFloatState {
    val level = remember { mutableFloatStateOf(0f) }
    WatchLevel()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var shownDb = METER_FLOOR_DB
            var last = System.nanoTime()
            while (true) {
                val peak = LevelMeter.current()
                if (peak <= 0f && shownDb <= METER_FLOOR_DB) {
                    // Silent: no frames to draw, a look now and then
                    level.floatValue = 0f
                    delay(100)
                    last = System.nanoTime()
                    continue
                }
                withFrameNanos { }
                val now = System.nanoTime()
                val seconds = (now - last) / 1_000_000_000f
                last = now
                val db = if (peak > 0f) 20f * log10(peak) else METER_FLOOR_DB
                shownDb = maxOf(METER_FLOOR_DB, if (db >= shownDb) db else maxOf(db, shownDb - METER_RELEASE_DB_PER_S * seconds))
                level.floatValue = meterFraction(shownDb)
            }
        }
    }
    return level
}

/** The meter's size in the Level meter step's circle (40 dp): lying (owner's request 20.12.2026), clear of the round edge. */
private val METER_LENGTH = 24.dp
private val METER_THICKNESS = 5.dp

/**
 * The frame the bar fills, in place of an empty track (owner's request 20.12.2026, to try out): how far it stands from
 * the bar, how thick its line is and how round the corners of the U are.
 */
private val FRAME_GAP = 1.5.dp
private val FRAME_WIDTH = 1.5.dp
private val FRAME_CORNER = 3.dp

/**
 * The frame's form: open at the top like a U (false), or closed round the bar (true). The U was tried first, now the
 * closed one (owner's decision 20.12.2026).
 */
private val FRAME_CLOSED = true

/** The bar in the middle, with its frame round it. */
private val METER_BOX_WIDTH = METER_LENGTH + (FRAME_GAP + FRAME_WIDTH) * 2
private val METER_BOX_HEIGHT = METER_THICKNESS + (FRAME_GAP + FRAME_WIDTH) * 2

/**
 * A bar with round ends in the middle of this box, filled from the left up to [level], plain up to 0 dBFS and in red
 * beyond it ([METER_OVER_COLOR]); round it the frame in the fill's color, in the form [FRAME_CLOSED] gives, showing the
 * room the level can fill.
 */
private fun DrawScope.drawLevelMeter(level: Float, colors: MeterColors) {
    // White on a dark background, as the fill (owner's request 20.12.2026); the timeline's grey before
    val frameColor = colors.fill
    val frameWidth = FRAME_WIDTH.toPx()
    val inset = frameWidth + FRAME_GAP.toPx()
    val left = inset
    val top = inset
    val length = size.width - inset * 2
    val thickness = size.height - inset * 2
    // The frame's line runs along the middle of its width
    val half = frameWidth / 2
    val frameStroke = Stroke(width = frameWidth, cap = StrokeCap.Round)
    if (FRAME_CLOSED) {
        val frameHeight = size.height - frameWidth
        drawRoundRect(frameColor, Offset(half, half), Size(size.width - frameWidth, frameHeight), CornerRadius(frameHeight / 2), style = frameStroke)
    } else {
        // Down the left side to the bar's top, along the bottom and up the right side: open at the top
        val frameLeft = half
        val frameRight = size.width - half
        val frameBottom = size.height - half
        val corner = FRAME_CORNER.toPx()
        val frame = Path().apply {
            moveTo(frameLeft, top)
            lineTo(frameLeft, frameBottom - corner)
            arcTo(Rect(frameLeft, frameBottom - corner * 2, frameLeft + corner * 2, frameBottom), 180f, -90f, false)
            lineTo(frameRight - corner, frameBottom)
            arcTo(Rect(frameRight - corner * 2, frameBottom - corner * 2, frameRight, frameBottom), 90f, -90f, false)
            lineTo(frameRight, top)
        }
        drawPath(frame, frameColor, style = frameStroke)
    }
    val radius = CornerRadius(thickness / 2)
    val filled = length * level
    if (filled < thickness) return
    val fillEnd = left + filled
    val zero = left + length * METER_ZERO_AT
    val fill = Path().apply { addRoundRect(RoundRect(Rect(left, top, fillEnd, top + thickness), radius)) }
    clipPath(fill) {
        drawRect(colors.fill, Offset(left, top), Size(minOf(fillEnd, zero) - left, thickness))
        if (fillEnd > zero) drawRect(colors.over, Offset(zero, top), Size(fillEnd - zero, thickness))
    }
}
