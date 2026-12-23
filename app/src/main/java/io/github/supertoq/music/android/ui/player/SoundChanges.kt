package io.github.supertoq.music.android.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.equalizer.EqualizerState
import io.github.supertoq.music.android.output.DevicesState
import io.github.supertoq.music.android.playback.AppliedGain
import io.github.supertoq.music.android.playback.AudioOutput
import io.github.supertoq.music.android.playback.BitPerfectController
import io.github.supertoq.music.android.playback.Crossfeed
import io.github.supertoq.music.android.playback.GainSettings
import io.github.supertoq.music.android.playback.OutputKind
import io.github.supertoq.music.android.playback.ReplayGainMode
import io.github.supertoq.music.android.playback.SoundPath
import io.github.supertoq.music.android.playback.gainTags
import io.github.supertoq.music.android.tags.AudioCodec

/** The path of the sound for [details], from the settings, the devices and the stream, as the Output page shows it. */
internal fun soundPathOf(
    details: Track,
    gain: AppliedGain?,
    gainSettings: GainSettings,
    dsdPcmRate: Int,
    dsdBoost: Boolean,
    output: AudioOutput?,
    devices: DevicesState,
    stream: BitPerfectController.Stream?,
    equalizer: EqualizerState,
    volumeAttenuates: Boolean,
): SoundPath.Path = SoundPath.of(
    SoundPath.Input(
        dsdRate = details.sampleRate.takeIf { details.codec == AudioCodec.DSD },
        sampleRate = details.sampleRate,
        // Music's ALAC decoder hands 20-bit samples on as 24-bit ones (the low bits zero), carried exactly
        bits = details.bitsPerSample.takeIf { details.codec != AudioCodec.DSD }?.let { b -> if (details.codec == AudioCodec.ALAC && b == 20) 24 else b },
        channels = details.channels,
        usbSwitchOn = output?.kind == OutputKind.USB && devices.deviceFor(output).bitPerfect,
        stream = stream,
        gainMode = gainSettings.mode,
        gain = gain,
        // The same file the gain was computed from (PlayerViewModel.gain reads it from details)
        hasGainTags = details.gainTags().let { tags -> tags.trackGainDb != null || tags.albumGainDb != null },
        equalizerOn = equalizer.enabled,
        equalizerChanges = SoundPath.changes(equalizer.current),
        dsdPcmRate = dsdPcmRate,
        dsdBoost = dsdBoost,
        crossfeed = devices.crossfeedFor(output),
        volumeAttenuates = volumeAttenuates,
    ),
)

/**
 * Whether something in Processing is switched on: ReplayGain, the equalizer, or crossfeed for the device playing now
 * (owner's decision 23.12.2026: what is switched on counts, whether a track plays or not; the volume is left out). The
 * dot under the output icon in the volume bar. Null for the moment until the settings came.
 */
@Composable
internal fun rememberProcessingOn(): Boolean? {
    val app = LocalContext.current.applicationContext as MusicApplication
    val outputs by app.outputs.system.collectAsStateWithLifecycle()
    val devices by app.outputs.devices.collectAsStateWithLifecycle()
    val equalizer by app.equalizer.state.collectAsStateWithLifecycle()
    val gainSettings by app.preferences.gain.collectAsStateWithLifecycle(null)
    val gain = gainSettings ?: return null
    return gain.mode != ReplayGainMode.OFF || equalizer.enabled || devices.crossfeedFor(outputs.current) != Crossfeed.OFF
}
