package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow

/**
 * Crossfeed for headphones, chosen per device (Settings › Output devices › a device): each ear hears a little of
 * the other channel, low-passed, as it would from speakers. The levels are bs2b's presets (Boris
 * Mikhaylov's Bauer stereophonic-to-binaural DSP): the cut frequency of the low-pass on the channel fed
 * across, and how far below the direct sound it is fed; [origin] whose it is, shown with the values (a name,
 * not translated).
 */
enum class Crossfeed(val cutHz: Int, val feedDb: Double, val origin: String) {
    OFF(0, 0.0, ""),
    /** Jan Meier's: the least. */
    LIGHT(650, 9.5, "Jan Meier"),
    /** Chu Moy's. */
    MEDIUM(700, 6.0, "Chu Moy"),
    /** bs2b's own default: the most. */
    STRONG(700, 4.5, "bs2b"),
    ;

    companion object {
        /**
         * The outputs crossfeed is for: headphones – on the jack, a USB DAC or Bluetooth. Not the built-in speaker
         * and not other outputs (HDMI, a dock). The one test for where it can be set, shown and heard, so it is
         * never heard where it cannot be seen and switched off.
         */
        fun offeredOn(kind: OutputKind): Boolean = kind == OutputKind.WIRED || kind == OutputKind.USB || kind == OutputKind.BLUETOOTH
    }
}

/**
 * The crossfeed in the audio path, after the equalizer (ReplayGainSink): stereo only, in double precision,
 * the samples changed in place. Each channel gets its own sound through a high shelf that lowers the lows a
 * little and the other channel's through a first-order low-pass; both are scaled so that what is the same
 * in both channels (the middle of the stage) keeps its level at low frequencies, where crossfeed adds the
 * most. Switching on, off or between levels glides for [FADE_MS], as the equalizer does.
 */
class CrossfeedProcessor {
    private var sampleRate = 0
    /** What was asked for last; null = off. */
    private var requested: Crossfeed? = null
    private var loaded = false

    private var a0Lo = 0.0
    private var b1Lo = 0.0
    private var a0Hi = 0.0
    private var a1Hi = 0.0
    private var b1Hi = 0.0
    private var gain = 1.0

    private var loLeft = 0.0
    private var loRight = 0.0
    private var hiLeft = 0.0
    private var hiRight = 0.0
    private var lastLeft = 0.0
    private var lastRight = 0.0

    /** How much of the output is crossfed: 0 off, 1 on, between them while gliding. */
    private var mix = 0.0
    private var mixStep = 0.0

    /** Whether samples pass through unchanged: off, and the glide to off has ended. */
    val idle: Boolean get() = requested == null && mix == 0.0

    /** A new stream: its rate, and whether it is stereo – anything else passes unchanged at once, without a glide. */
    fun configure(sampleRate: Int, stereo: Boolean) {
        if (!stereo) {
            requested = null
            mix = 0.0
        }
        if (sampleRate == this.sampleRate) return
        this.sampleRate = sampleRate
        mixStep = 1000.0 / (FADE_MS * sampleRate)
        loaded = false
        reset()
        requested?.let(::load)
    }

    /** [level] null or OFF: off (after the glide). The same as before: nothing to do. */
    fun set(level: Crossfeed?) {
        val wanted = level?.takeIf { it != Crossfeed.OFF }
        if (wanted == requested) return
        val wasIdle = idle
        requested = wanted
        // Off keeps the filters as they were, to glide out of them
        if (wanted != null) {
            load(wanted)
            // From off: the filters start from silence, not from what they last heard
            if (wasIdle) reset()
        }
    }

    /** bs2b's coefficients for [level] at the stream's rate. */
    private fun load(level: Crossfeed) {
        if (sampleRate == 0) return
        val lowDb = -5.0 / 6.0 * level.feedDb - 3.0
        val highDb = level.feedDb / 6.0 - 3.0
        val lowGain = 10.0.pow(lowDb / 20.0)
        val highGain = 1.0 - 10.0.pow(highDb / 20.0)
        val highCutHz = level.cutHz * 2.0.pow((lowDb - 20.0 * log10(highGain)) / 12.0)
        val lo = exp(-2.0 * PI * level.cutHz / sampleRate)
        b1Lo = lo
        a0Lo = lowGain * (1.0 - lo)
        val hi = exp(-2.0 * PI * highCutHz / sampleRate)
        b1Hi = hi
        a0Hi = 1.0 - highGain * (1.0 - hi)
        a1Hi = -hi
        gain = 1.0 / (1.0 - highGain + lowGain)
        loaded = true
    }

    /** After a seek or a new stream: the filters start from silence. */
    fun reset() {
        loLeft = 0.0
        loRight = 0.0
        hiLeft = 0.0
        hiRight = 0.0
        lastLeft = 0.0
        lastRight = 0.0
    }

    /** [samples] interleaved stereo floats from [buffer]'s start, changed in place (absolute positions: its own stay). */
    fun process(buffer: ByteBuffer, samples: Int) {
        if (!loaded) return
        var at = 0
        repeat(samples / 2) {
            // The mix moves once per frame, towards on or off
            mix = if (requested != null) minOf(1.0, mix + mixStep) else maxOf(0.0, mix - mixStep)
            val left = buffer.getFloat(at).toDouble()
            val right = buffer.getFloat(at + 4).toDouble()
            loLeft = a0Lo * left + b1Lo * loLeft
            loRight = a0Lo * right + b1Lo * loRight
            hiLeft = a0Hi * left + a1Hi * lastLeft + b1Hi * hiLeft
            hiRight = a0Hi * right + a1Hi * lastRight + b1Hi * hiRight
            lastLeft = left
            lastRight = right
            val outLeft = (hiLeft + loRight) * gain
            val outRight = (hiRight + loLeft) * gain
            buffer.putFloat(at, (left + (outLeft - left) * mix).toFloat())
            buffer.putFloat(at + 4, (right + (outRight - right) * mix).toFloat())
            at += 8
        }
    }

    private companion object {
        /** As the equalizer's: long enough not to click, short enough to feel immediate. */
        const val FADE_MS = 40
    }
}
