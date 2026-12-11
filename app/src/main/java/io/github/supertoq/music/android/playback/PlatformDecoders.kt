package io.github.supertoq.music.android.playback

import android.media.MediaCodecList
import io.github.supertoq.music.android.tags.AudioCodec

/**
 * Which formats this phone can play, for the scanner (owner's decision 27.11.2026, GH #8: a file the phone
 * can't decode is listed among the skipped ones with the reason, not left to play as silence). Only formats
 * Android doesn't require a decoder for are asked about: FLAC, MP3, AAC, Vorbis and Opus decoders are part
 * of every Android device (CDD), ALAC and DSD are decoded by Music itself – so a phone answering wrongly
 * can't take a whole library away. Anything else the player still catches (PlaybackService).
 *
 * And which of the phone's decoders the player tries first ([preferred]).
 */
object PlatformDecoders {
    /** The formats asked about, with the MIME type Media3 asks the phone's decoders for. */
    private val OPTIONAL = mapOf(
        AudioCodec.MP1 to "audio/mpeg-L1",
        AudioCodec.MP2 to "audio/mpeg-L2",
    )

    /** Of the formats asked about, those none of [decoderTypes] (the phone's decoders' MIME types, lower case) takes. */
    fun missing(decoderTypes: Set<String>): Set<AudioCodec> = OPTIONAL.filterValues { it.lowercase() !in decoderTypes }.keys

    /** Whether [decoderTypes] can be a real phone's: every Android device has an MP3 decoder (CDD). */
    fun isPlausible(decoderTypes: Set<String>): Boolean = "audio/mpeg" in decoderTypes

    /**
     * [decoders] in the order the player tries them for [mimeType]: for FLAC, Android's own decoders ([isAndroidOwn])
     * before the phone maker's; for everything else as the phone lists them. Within each part the order stays the
     * phone's, and nothing is left out: a phone without Android's own still plays with its maker's.
     *
     * Why: Music asks the decoder for float samples (hi-res, ReplayGain, the equalizer), and a decoder has to say what
     * it delivers. A phone maker's FLAC decoder that delivers other samples than it says is heard as loud noise (reported
     * on a Samsung Galaxy S23 with One UI 9, where other players that decode FLAC themselves played the same files
     * cleanly); Media3 itself moves Qualcomm's older FLAC decoder to the back on Android 11 and below. Android's own
     * FLAC decoder is part of every phone since Android 10 and decodes losslessly, like any FLAC decoder.
     */
    fun <T> preferred(mimeType: String, decoders: List<T>, name: (T) -> String): List<T> =
        if (mimeType.lowercase() != FLAC) decoders else decoders.sortedBy { if (isAndroidOwn(name(it))) 0 else 1 }

    /** Whether [decoderName] is one of Android's own decoders (Google's), not the phone maker's. */
    fun isAndroidOwn(decoderName: String): Boolean = decoderName.startsWith("c2.android.") || decoderName.startsWith("OMX.google.")

    private const val FLAC = "audio/flac"

    /** The MIME types the phone's decoders take, lower case. */
    fun phoneDecoderTypes(): Set<String> = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filter { !it.isEncoder }
        .flatMapTo(HashSet()) { info -> info.supportedTypes.map { it.lowercase() } }
}
