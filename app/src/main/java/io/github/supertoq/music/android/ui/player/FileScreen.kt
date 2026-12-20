package io.github.supertoq.music.android.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.playback.DecoderDiagnostics
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage

/**
 * The File page over now playing, from the Output page's File step (owner's request 20.12.2026). Not final: what it
 * shows is to be looked at again. For now the file and its format, as Track details has them, and how Music turns it
 * into samples, which Track details showed behind a switch until then.
 *
 * @param dop whether a DSD file goes on as DoP (the Output page knows it), rather than turned into PCM
 */
@Composable
fun FileScreen(viewModel: PlayerViewModel, dop: Boolean, onBack: () -> Unit, topInsets: Boolean = true) {
    val track by viewModel.details.collectAsStateWithLifecycle()
    SettingsPage(title = stringResource(R.string.title_step_file), onBack = onBack, topInsets = topInsets) {
        val shown = track ?: return@SettingsPage
        FileAndFormatGroups(shown, viewModel)
        DecoderGroup(shown, dop)
    }
}

/**
 * How the file becomes samples: the method the File step names ([decodingMethod]), what the decoder declared, what
 * reached Music's audio path, and whether the sample guard muted it. What last reached the audio path: with gapless
 * playback, the next track's already, at the very end of one; the note under the group says so.
 */
@Composable
private fun DecoderGroup(shown: Track, dop: Boolean) {
    val info by DecoderDiagnostics.state.collectAsStateWithLifecycle()
    val arrived = info.encoding != C.ENCODING_INVALID
    val method = decodingMethod(shown, dop, info)
    val declared = info.declared?.let { encodingText(it) } ?: stringResource(R.string.label_decoder_declared_nothing)
    val received = if (arrived) stringResource(R.string.label_decoder_received, encodingText(info.encoding), sampleRateText(info.sampleRate), channelsText(info.channels)) else null
    val muted = if (info.invalid) stringResource(R.string.label_invalid_audio_muted) else null
    val nothingYet = stringResource(R.string.msg_decoder_nothing_yet)
    SettingsGroup(stringResource(R.string.title_details_decoder)) {
        if (!arrived) {
            row { shapes -> DetailRow(shapes, nothingYet, null) }
        } else {
            detail(R.string.label_details_decoder_method, method)
            // Music's audio path takes the samples as they come when there is no decoder: nothing declared then
            if (info.decoder != null) detail(R.string.label_details_decoder_declared, declared)
            detail(R.string.label_details_decoder_received, received)
            detail(R.string.label_details_invalid_audio, muted)
        }
    }
    SettingsNote(stringResource(R.string.msg_decoder_details))
}

/** "16 bit integer", "32 bit float": a C.ENCODING_PCM_* value as words. */
@Composable
private fun encodingText(encoding: Int): String = when (encoding) {
    C.ENCODING_PCM_FLOAT -> stringResource(R.string.label_pcm_float)
    C.ENCODING_PCM_8BIT -> stringResource(R.string.label_pcm_integer, 8)
    C.ENCODING_PCM_16BIT -> stringResource(R.string.label_pcm_integer, 16)
    C.ENCODING_PCM_24BIT -> stringResource(R.string.label_pcm_integer, 24)
    C.ENCODING_PCM_32BIT -> stringResource(R.string.label_pcm_integer, 32)
    else -> stringResource(R.string.label_pcm_other, encoding)
}
