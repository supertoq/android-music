package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer

/**
 * The gain on its way from one value to another while a track plays (a ReplayGain setting changed, shuffle switched
 * under Automatic): [GLIDE_MS] long, so the level neither jumps nor clicks. A new track's gain is meant to be there
 * from its first sample: after [jump] the next one asked for applies at once. Playback thread only.
 */
class GainGlide {
    private var current = 1f
    private var target = 1f
    private var step = 0f
    private var framesLeft = 0
    private var glideFrames = 0
    private var jumping = true

    /** Whether the gain asked for last is reached: then it is one factor for every sample. */
    val idle: Boolean get() = framesLeft == 0

    fun configure(sampleRate: Int) {
        glideFrames = (sampleRate / 1000 * GLIDE_MS).coerceAtLeast(0)
        jump()
    }

    fun jump() {
        jumping = true
    }

    fun set(gain: Float) {
        if (jumping || glideFrames == 0) {
            jumping = false
            current = gain
            target = gain
            framesLeft = 0
        } else if (gain != target) {
            target = gain
            framesLeft = glideFrames
            step = (target - current) / glideFrames
        }
    }

    /** [samples] interleaved floats from [buffer]'s start, changed in place (absolute positions: its own stay). */
    fun process(buffer: ByteBuffer, samples: Int, channels: Int) {
        if (channels <= 0) return
        var at = 0
        repeat(samples / channels) {
            // The gain moves once per frame and ends on the very value asked for
            if (framesLeft > 0) {
                framesLeft--
                current = if (framesLeft == 0) target else current + step
            }
            repeat(channels) {
                buffer.putFloat(at, buffer.getFloat(at) * current)
                at += 4
            }
        }
    }

    private companion object {
        /** Long enough not to click, short enough to feel immediate; close to the equaliser's own glide. */
        const val GLIDE_MS = 50
    }
}
