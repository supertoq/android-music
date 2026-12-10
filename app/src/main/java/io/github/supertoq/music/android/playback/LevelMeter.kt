package io.github.supertoq.music.android.playback

import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * The level of what goes to the audio device, for the meter on the Output page: the sample peak after ReplayGain, the
 * pre-amp and the equalizer, before the system's volume (1 = 0 dBFS; above it the device's conversion clips). Only read,
 * never changes the sound. Measured only while [enabled] (the Output page is on screen); otherwise the sink does nothing
 * for it. DoP isn't measured (it carries DSD, not sound levels).
 *
 * The sink notes the peaks of short slices of what it hands on, each with the time it will be heard, and now and then
 * where its playing has got to. The meter asks for the moment being heard right now, worked out from that clock at each
 * frame: so it follows the sound, also while the player leaves the sink alone for a while (its buffer full).
 */
object LevelMeter {
    /** Set by the Output page while it is on screen. */
    @Volatile var enabled = false

    /** The sink's playing position at a moment (elapsed realtime); null while paused, stopped or not known. */
    private class Clock(val positionUs: Long, val atNs: Long)

    @Volatile private var clock: Clock? = null

    private val lock = Any()
    private val times = LongArray(SIZE)
    private val peaks = FloatArray(SIZE)
    private var count = 0
    private var next = 0

    /** The peak being heard now (linear), or 0 when nothing plays or nothing is known. */
    fun current(): Float {
        val clock = clock ?: return 0f
        val now = clock.positionUs + (SystemClock.elapsedRealtimeNanos() - clock.atNs) / 1000
        var peak = 0f
        synchronized(lock) {
            for (i in 0 until count) {
                val time = times[i]
                if (time <= now && time > now - WINDOW_US && peaks[i] > peak) peak = peaks[i]
            }
        }
        return peak
    }

    /** [samples]: interleaved float samples from its position to its limit (not moved), the first due at [timeUs]. */
    internal fun add(samples: ByteBuffer, timeUs: Long, channels: Int, sampleRate: Int) {
        if (channels <= 0 || sampleRate <= 0) return
        val source = samples.duplicate().order(ByteOrder.nativeOrder())
        val start = source.position()
        val frames = source.remaining() / (4 * channels)
        val slice = maxOf(1, sampleRate / SLICES_PER_SECOND)
        var frame = 0
        while (frame < frames) {
            val end = minOf(frames, frame + slice)
            var peak = 0f
            var at = start + frame * channels * 4
            repeat((end - frame) * channels) {
                val value = abs(source.getFloat(at))
                if (value > peak) peak = value
                at += 4
            }
            val time = timeUs + frame * 1_000_000L / sampleRate
            synchronized(lock) {
                times[next] = time
                peaks[next] = peak
                next = (next + 1) % SIZE
                if (count < SIZE) count++
            }
            frame = end
        }
    }

    /** Where the sink's playing has got to now (it plays). */
    internal fun clock(positionUs: Long) {
        clock = Clock(positionUs, SystemClock.elapsedRealtimeNanos())
    }

    /** Paused or started again: the clock stands until the sink says where it is again. */
    internal fun stopClock() {
        clock = null
    }

    /** A seek, a new stream, DoP: nothing measured so far is heard any more. */
    internal fun clear() {
        clock = null
        synchronized(lock) {
            count = 0
            next = 0
        }
    }

    /** 5 ms slices; 1024 of them are about five seconds, more than any sink buffers ahead; the peak of the last 25 ms. */
    private const val SLICES_PER_SECOND = 200
    private const val SIZE = 1024
    private const val WINDOW_US = 25_000L
}
