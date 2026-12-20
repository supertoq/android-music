package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Settings › Playback › Audio signal › Pause on invalid audio: whether a decoder's float samples can be audio at all. A decoder that
 * delivers other samples than it says (integers marked as float) gives values no audio has: not a number, endless,
 * or far beyond full scale. Played, they are loud noise; through the equalizer, a single one silences its filters
 * for good. Pure Kotlin, unit-tested.
 */
object SampleGuard {
    /** +24 dB over full scale: far beyond any decoder's output (lossy formats overshoot by a few dB at most). */
    const val LIMIT = 16f

    /** Whether every float sample of [buffer] (little-endian, from its position to its limit) is a number within [LIMIT]. [buffer] doesn't move. */
    fun isAudio(buffer: ByteBuffer): Boolean {
        val samples = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var at = samples.position()
        val last = samples.limit() - 4
        while (at <= last) {
            // Not a number fails this too: every comparison with it is false
            if (!(abs(samples.getFloat(at)) <= LIMIT)) return false
            at += 4
        }
        return true
    }
}
