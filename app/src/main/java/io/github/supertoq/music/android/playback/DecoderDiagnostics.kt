package io.github.supertoq.music.android.playback

import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Which decoder delivered the stream that last reached Music's audio path, what it declared, and what arrived. Written
 * on the playback thread (the renderers, the sink), shown on the Output page: its File step names the method, the File
 * page has the rest (owner's decision 20.12.2026; Track details showed it behind a switch before). Kept always: a few
 * values per stream.
 */
object DecoderDiagnostics {
    data class Info(
        /** The decoder's name as the phone (or Music) calls it; null: none, the samples were passed on as read. */
        val decoder: String? = null,
        /** The sample encoding the decoder declared for its output (a C.ENCODING_PCM_* value); null: it declared none. */
        val declared: Int? = null,
        /** What reached Music's audio path: a C.ENCODING_PCM_* value; C.ENCODING_INVALID until a stream did. */
        val encoding: Int = C.ENCODING_INVALID,
        val sampleRate: Int = 0,
        val channels: Int = 0,
        /** The sample guard caught samples that can't be audio in this stream, and muted it. */
        val invalid: Boolean = false,
    )

    private val _state = MutableStateFlow(Info())
    val state: StateFlow<Info> = _state.asStateFlow()

    /** A stream reached the sink: what arrived; the decoder follows from the renderer ([decoder]). */
    fun stream(encoding: Int, sampleRate: Int, channels: Int) =
        _state.update { it.copy(encoding = encoding, sampleRate = sampleRate, channels = channels, invalid = false) }

    /** The renderer's decoder for the stream it just handed to the sink, and what it declared. */
    fun decoder(name: String?, declared: Int?) = _state.update { it.copy(decoder = name, declared = declared) }

    /** The sample guard muted the current stream. */
    fun invalid() = _state.update { it.copy(invalid = true) }
}
