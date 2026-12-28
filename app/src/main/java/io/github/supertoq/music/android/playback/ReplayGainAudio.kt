@file:androidx.annotation.OptIn(UnstableApi::class)

package io.github.supertoq.music.android.playback

import android.content.Context
import android.media.MediaFormat
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The player's renderers with ReplayGain (SPEC §11.4) applied in the audio path: every sample is
 * converted to float and scaled, so the gain changes exactly at the first sample of a track (gapless
 * included), may be positive, and hi-res sources keep their resolution (float output; Media3's own
 * audio processors would only run on a 16-bit path).
 */
class ReplayGainRenderersFactory(context: Context, private val sink: ReplayGainSink) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink = sink

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        // First: ALAC goes to Music's own decoder even on phones with one of their own (GH #8 – one decoder tested bit
        // for bit everywhere); the track selector takes the renderer with the best support,
        // and of equals (the phone's ALAC decoder handles it too) the first
        out.add(AlacRenderer(eventHandler, eventListener, sink))
        // The phone's decoders in Music's order: FLAC to Android's own first (PlatformDecoders.preferred)
        val selector = MediaCodecSelector { mimeType, secure, tunneling ->
            PlatformDecoders.preferred(mimeType, mediaCodecSelector.getDecoderInfos(mimeType, secure, tunneling)) { it.name }
        }
        out.add(ReplayGainRenderer(context, codecAdapterFactory, selector, enableDecoderFallback, eventHandler, eventListener, sink))
    }

    companion object {
        /** The sink over Media3's own, whose outputs [bitPerfect] opens (the usual AudioTrack, or the device's own format). */
        fun sink(context: Context, bitPerfect: BitPerfectController) = ReplayGainSink(
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(true)
                .setAudioOutputProvider(BitPerfectOutputProvider.create(context, bitPerfect))
                .build(),
            bitPerfect,
        )
    }
}

/**
 * Media3's renderer over the phone's decoders, telling the sink which track each stream is
 * (ReplayGainSink.noteStream) as the decoder starts reading it.
 */
private class ReplayGainRenderer(
    context: Context,
    codecAdapterFactory: MediaCodecAdapter.Factory,
    selector: MediaCodecSelector,
    fallback: Boolean,
    handler: Handler,
    listener: AudioRendererEventListener,
    private val gainSink: ReplayGainSink,
) : MediaCodecAudioRenderer(context, codecAdapterFactory, selector, fallback, handler, listener, gainSink) {
    override fun onStreamChanged(formats: Array<out Format>, startPositionUs: Long, offsetUs: Long, mediaPeriodId: MediaSource.MediaPeriodId) {
        // Before super: the first stream's output starts inside it
        gainSink.noteStream(this, offsetUs, trackGain(timeline, mediaPeriodId))
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun onDisabled() {
        gainSink.forgetStreams(this)
        super.onDisabled()
    }

    override fun onOutputFormatChanged(format: Format, mediaFormat: MediaFormat?) {
        super.onOutputFormatChanged(format, mediaFormat)
        // For the Output page's File step and File page: the decoder of what super just handed to the sink (none when the
        // samples go on as read), and the encoding it declared; without one, Media3 takes its output as 16-bit
        val declared = mediaFormat?.takeIf { it.containsKey(MediaFormat.KEY_PCM_ENCODING) }?.getInteger(MediaFormat.KEY_PCM_ENCODING)
        DecoderDiagnostics.decoder(codecInfo?.name, declared)
    }
}

/** What decides the gain of the queue item [id] plays: its tags and whether its album plays in order. */
internal fun trackGain(timeline: Timeline, id: MediaSource.MediaPeriodId): TrackGain? {
    if (timeline.getIndexOfPeriod(id.periodUid) == C.INDEX_UNSET) return null
    val windowIndex = timeline.getPeriodByUid(id.periodUid, Timeline.Period()).windowIndex
    fun item(index: Int): MediaItem? = if (index in 0 until timeline.windowCount) timeline.getWindow(index, Timeline.Window()).mediaItem else null
    val current = item(windowIndex) ?: return null
    // Neighbours in queue order; with shuffle on the album never counts as playing in order
    val inOrder = albumInOrder(false, { i -> item(i)?.albumKey }, windowIndex, timeline.windowCount)
    return TrackGain(current.gainTags(), inOrder)
}

/** What decides a track's gain besides the settings. */
data class TrackGain(val tags: GainTags, val albumInOrder: Boolean)

/**
 * Converts PCM to float and applies the current track's gain, then the equaliser, then the crossfeed, on
 * the way into the real sink. Input buffers are consumed through a converted copy, kept until the real sink has
 * taken all of it. A stream that goes out bit-perfect is converted only (exactly, for 16- and
 * 24-bit sources): neither the gain, the equaliser nor the crossfeed touches it.
 */
class ReplayGainSink(sink: AudioSink, private val bitPerfect: BitPerfectController? = null) : ForwardingAudioSink(sink) {
    @Volatile var settings = GainSettings()
        set(value) { field = value; update() }

    @Volatile var shuffle = false
        set(value) { field = value; update() }

    /** What the equaliser applies, or null while it is off (SPEC-equalizer §11.1: after ReplayGain). */
    @Volatile var equalizer: EqSettings? = null

    /**
     * The crossfeed of the device playing now (Settings › Output devices › the device): after the equaliser, stereo
     * only.
     */
    @Volatile var crossfeed = Crossfeed.OFF

    /**
     * Settings › Playback › Audio signal › Pause on invalid audio: a float stream whose samples can't be audio (SampleGuard) is muted from
     * that buffer on, until the next stream, and [onInvalidAudio] says so (playback thread): once, and again after
     * every Play, so nothing goes on playing silently.
     */
    @Volatile var sampleGuard = true
    @Volatile var onInvalidAudio: (() -> Unit)? = null
    /** The stream delivered samples the guard caught: silence until the next configure. */
    private var invalid = false
    /** [onInvalidAudio] was called since the last Play. */
    private var invalidSaid = false

    private val glide = GainGlide()
    private val eq = EqProcessor()
    private val cross = CrossfeedProcessor()
    private var channels = 0

    @Volatile private var track: TrackGain? = null
    @Volatile private var gain = 1f

    private var encoding = C.ENCODING_INVALID
    private var converted: ByteBuffer = ByteBuffer.allocateDirect(0)
    private var source: ByteBuffer? = null
    private var sourceTimeUs = C.TIME_UNSET
    private var sourceStart = 0
    /** A buffer handed on unconverted that the real sink hasn't finished yet. */
    private var passing = false
    /** The stream goes out bit-perfect: nothing changes its samples. */
    private var exact = false
    private var sampleRate = 0

    /** The buffer last measured for the level meter (only while the Output page is on screen). */
    private var tappedTimeUs = C.TIME_UNSET

    /**
     * Whether the sink plays, between [play] and [pause] or [reset]. The player hands buffers on while paused too, about
     * once a second: the meter's clock is only set while playing, or it would run on from the paused position each time
     * and show the same second over and over.
     */
    private var playing = false

    /**
     * Which track each stream is, by its offset: noted by a renderer as its decoder starts reading the stream, taken
     * when the stream's first sample reaches the output (the decoder reads ahead, so the two moments differ by
     * everything still buffered). Both audio renderers (the phone's decoders, Music's ALAC) share this sink.
     * Playback thread only.
     */
    private val streams = HashMap<Long, Pair<Any, TrackGain?>>()

    fun noteStream(renderer: Any, offsetUs: Long, gain: TrackGain?) {
        streams[offsetUs] = renderer to gain
    }

    /** A renderer disabled: its streams won't be output. */
    fun forgetStreams(renderer: Any) {
        streams.values.removeAll { it.first === renderer }
    }

    /**
     * Both renderers say here when output moves to their next stream. Media3 1.11 never passes TIME_UNSET (no stream);
     * should it, the gain stays: every stream's start sets its own.
     */
    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
        if (outputStreamOffsetUs == C.TIME_UNSET) return
        startTrack(streams.remove(outputStreamOffsetUs)?.second)
    }

    /** The gain of the track whose samples come next. Playback thread. */
    fun startTrack(next: TrackGain?) {
        track = next
        update()
        glide.jump()
    }

    private fun update() {
        val current = track
        gain = if (current == null) 1f else ReplayGain.compute(current.tags, settings, current.albumInOrder && !shuffle)?.linear ?: 1f
    }

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val format = audioSinkConfig.format
        encoding = if (format.pcmEncoding in CONVERTIBLE) format.pcmEncoding else C.ENCODING_INVALID
        channels = format.channelCount
        sampleRate = format.sampleRate
        if (encoding != C.ENCODING_INVALID) {
            glide.configure(format.sampleRate)
            eq.configure(format.sampleRate, channels)
            cross.configure(format.sampleRate, stereo = channels == 2)
        }
        // Decided here, per stream; the output is opened to match when this stream's first sample is due
        exact = bitPerfect?.prepare(format.sampleRate, exactBits(encoding), channels) == true
        invalid = false
        invalidSaid = false
        DecoderDiagnostics.stream(format.pcmEncoding, format.sampleRate, format.channelCount)
        if (encoding == C.ENCODING_INVALID) {
            super.configure(audioSinkConfig)
        } else {
            val asFloat = format.buildUpon().setPcmEncoding(C.ENCODING_PCM_FLOAT).build()
            super.configure(
                AudioSink.AudioSinkConfig.Builder(asFloat)
                    .setOutputChannelMapping(audioSinkConfig.outputChannelMapping)
                    .setTimeline(audioSinkConfig.timeline)
                    .setMediaPeriodId(audioSinkConfig.mediaPeriodId)
                    .build(),
            )
        }
        clearPending()
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (encoding == C.ENCODING_INVALID) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // A new buffer of a float stream is checked once (not one coming back unfinished): integers marked as float
        // would be loud noise, and poison the equaliser's filters
        if (sampleGuard && encoding == C.ENCODING_PCM_FLOAT && !invalid && !passing &&
            (buffer !== source || presentationTimeUs != sourceTimeUs) && !SampleGuard.isAudio(buffer)
        ) {
            invalid = true
            eq.reset()
            cross.reset()
            DecoderDiagnostics.invalid()
        }
        val muted = invalid && sampleGuard
        if (muted && !invalidSaid) {
            invalidSaid = true
            onInvalidAudio?.invoke()
        }
        eq.set(if (exact) null else equalizer)
        cross.set(if (exact || channels != 2) null else crossfeed)
        val applied = if (exact) 1f else gain
        glide.set(applied)
        // Already float and nothing to do (ReplayGain off or 0 dB and no glide to it, equaliser and crossfeed off):
        // passed on as it is, no copy. A buffer the real sink has begun stays its own until it has taken all of it: the
        // sink refuses another buffer in its place, so the equaliser switched on meanwhile starts with the next
        if (passing || (encoding == C.ENCODING_PCM_FLOAT && applied == 1f && glide.idle && (exact || (eq.idle && cross.idle)) && source == null && !muted)) {
            // Measured once, as it comes (a buffer the sink hasn't finished comes back from where it stopped)
            if (LevelMeter.enabled && !passing && presentationTimeUs != tappedTimeUs) {
                tappedTimeUs = presentationTimeUs
                if (BitPerfect.isDopFloat(buffer, channels)) LevelMeter.clear() else LevelMeter.add(buffer, presentationTimeUs, channels, sampleRate)
            }
            val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            passing = !done
            meter()
            return done
        }
        val inBytes = bytesPerSample(encoding)
        // The same buffer comes back until it's consumed; a new one (or the same object reused by
        // the codec for the next output) is converted once
        if (buffer !== source || presentationTimeUs != sourceTimeUs || !converted.hasRemaining()) {
            // DoP carries DSD, not levels: the meter stays empty (checked before converting, on the input)
            val dop = LevelMeter.enabled && encoding == C.ENCODING_PCM_24BIT && sampleRate >= DOP_MIN_RATE && channels > 0 &&
                BitPerfect.isDop24(buffer, channels)
            // While the gain glides, it is applied to the converted samples instead
            convert(buffer, inBytes, if (glide.idle) applied else 1f, muted)
            source = buffer
            sourceTimeUs = presentationTimeUs
            sourceStart = buffer.position()
            if (LevelMeter.enabled) {
                if (dop) LevelMeter.clear() else LevelMeter.add(converted, presentationTimeUs, channels, sampleRate)
            }
        }
        val done = super.handleBuffer(converted, presentationTimeUs, encodedAccessUnitCount)
        meter()
        // Mirror what the real sink took, in the input's sample size
        buffer.position(sourceStart + converted.position() / 4 * inBytes)
        if (done) clearPending()
        return done
    }

    private fun convert(input: ByteBuffer, inBytes: Int, g: Float, muted: Boolean) {
        val samples = input.remaining() / inBytes
        if (converted.capacity() < samples * 4) converted = ByteBuffer.allocateDirect(samples * 4).order(ByteOrder.nativeOrder())
        converted.clear()
        converted.order(ByteOrder.nativeOrder())
        // Caught by the sample guard: silence of the same length, past the equaliser
        if (muted) {
            repeat(samples) { converted.putFloat(0f) }
            converted.flip()
            return
        }
        val src = input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> repeat(samples) { converted.putFloat(src.getFloat() * g) }
            C.ENCODING_PCM_16BIT -> repeat(samples) { converted.putFloat(src.getShort() / 32768f * g) }
            // DSD prepared as DoP while bit-perfect output was possible, and it no longer is: as PCM it
            // would be noise, so silence until the player has opened the file again (as PCM)
            C.ENCODING_PCM_24BIT if !exact && sampleRate >= DOP_MIN_RATE && channels > 0 && BitPerfect.isDop24(input, channels) ->
                repeat(samples) { converted.putFloat(0f) }
            C.ENCODING_PCM_24BIT -> repeat(samples) {
                val v = (src.get().toInt() and 0xFF) or ((src.get().toInt() and 0xFF) shl 8) or (src.get().toInt() shl 16)
                converted.putFloat(v / 8388608f * g)
            }
            C.ENCODING_PCM_32BIT -> repeat(samples) { converted.putFloat((src.getInt() / 2147483648.0).toFloat() * g) }
        }
        converted.flip()
        if (!glide.idle) glide.process(converted, samples, channels)
        // The equaliser over the converted samples, channel by channel as they are interleaved
        if (!exact && !eq.idle && channels > 0) {
            var channel = 0
            var at = 0
            repeat(samples) {
                converted.putFloat(at, eq.process(channel, converted.getFloat(at)))
                at += 4
                if (++channel == channels) channel = 0
            }
        }
        // The crossfeed over the result, frame by frame: it needs left and right together
        if (!exact && channels == 2 && !cross.idle) cross.process(converted, samples)
    }

    /** Where playing has got to, for the meter's clock (it works out the moment heard at each frame from it). */
    private fun meter() {
        if (!LevelMeter.enabled || !playing) return
        val position = super.getCurrentPositionUs(false)
        if (position != AudioSink.CURRENT_POSITION_NOT_SET) LevelMeter.clock(position)
    }

    override fun play() {
        // Play on a stream the guard muted: stopped and said again
        invalidSaid = false
        super.play()
        playing = true
        // The clock from before the pause would run ahead: it waits for the sink's position
        LevelMeter.stopClock()
    }

    override fun pause() {
        super.pause()
        playing = false
        LevelMeter.stopClock()
    }

    private fun clearPending() {
        passing = false
        source = null
        sourceTimeUs = C.TIME_UNSET
        converted.clear().limit(0)
    }

    override fun flush() {
        clearPending()
        LevelMeter.clear()
        tappedTimeUs = C.TIME_UNSET
        glide.jump()
        eq.reset()
        cross.reset()
        super.flush()
    }

    override fun reset() {
        clearPending()
        LevelMeter.clear()
        tappedTimeUs = C.TIME_UNSET
        playing = false
        super.reset()
    }

    private companion object {
        /** DSD64 as DoP; nothing slower can be DoP. */
        const val DOP_MIN_RATE = 176_400
        val CONVERTIBLE = setOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT)

        /** The size of integer samples the float path carries exactly; 0 for the rest (32-bit, float, not PCM). */
        fun exactBits(encoding: Int) = when (encoding) {
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            else -> 0
        }

        fun bytesPerSample(encoding: Int) = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            else -> 4
        }
    }
}
