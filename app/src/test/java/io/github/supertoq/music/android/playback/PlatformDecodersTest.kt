package io.github.supertoq.music.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.supertoq.music.android.tags.AudioCodec

class PlatformDecodersTest {
    @Test
    fun `only the formats Android doesn't promise are missing, and only without a decoder`() {
        // A phone with Android's own decoders only (AOSP): MPEG audio layers I and II have none
        val aosp = setOf("audio/mpeg", "audio/mp4a-latm", "audio/flac", "audio/vorbis", "audio/opus", "audio/raw")
        assertEquals(setOf(AudioCodec.MP1, AudioCodec.MP2), PlatformDecoders.missing(aosp))
        assertEquals(setOf(AudioCodec.MP1), PlatformDecoders.missing(aosp + "audio/mpeg-l2"))
        assertEquals(emptySet<AudioCodec>(), PlatformDecoders.missing(aosp + "audio/mpeg-l1" + "audio/mpeg-l2"))
        // Never the required ones, whatever the phone says
        assertEquals(setOf(AudioCodec.MP1, AudioCodec.MP2), PlatformDecoders.missing(emptySet()))
        // A list without the MP3 decoder every Android device has is no answer
        assertTrue(PlatformDecoders.isPlausible(aosp))
        assertFalse(PlatformDecoders.isPlausible(emptySet()))
    }

    @Test
    fun `FLAC goes to Android's own decoders first, everything else as the phone lists it`() {
        val phone = listOf("c2.qti.flac.sw.decoder", "c2.android.flac.decoder", "OMX.qti.audio.decoder.flac", "OMX.google.flac.decoder")
        assertEquals(
            listOf("c2.android.flac.decoder", "OMX.google.flac.decoder", "c2.qti.flac.sw.decoder", "OMX.qti.audio.decoder.flac"),
            PlatformDecoders.preferred("audio/flac", phone) { it },
        )
        // Other formats keep the phone's order
        assertEquals(phone, PlatformDecoders.preferred("audio/mpeg", phone) { it })
        // Only the phone maker's: still there, nothing left out
        assertEquals(listOf("c2.qti.flac.sw.decoder"), PlatformDecoders.preferred("audio/flac", listOf("c2.qti.flac.sw.decoder")) { it })
        assertTrue(PlatformDecoders.isAndroidOwn("c2.android.flac.decoder"))
        assertFalse(PlatformDecoders.isAndroidOwn("c2.sec.flac.decoder"))
    }
}
