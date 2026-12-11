package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleGuardTest {
    private fun floats(vararg values: Float): ByteBuffer =
        ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN).apply { values.forEach { putFloat(it) }; flip() }

    @Test
    fun `audio passes, values no audio has don't`() {
        // Full scale, a lossy format's overshoot, silence
        assertTrue(SampleGuard.isAudio(floats(1f, -1f, 1.4f, 0f)))
        assertTrue(SampleGuard.isAudio(floats(SampleGuard.LIMIT, -SampleGuard.LIMIT)))
        assertFalse(SampleGuard.isAudio(floats(0.5f, Float.NaN)))
        assertFalse(SampleGuard.isAudio(floats(Float.POSITIVE_INFINITY)))
        assertFalse(SampleGuard.isAudio(floats(0.1f, -1000f)))
        assertTrue(SampleGuard.isAudio(floats()))
    }

    @Test
    fun `16-bit samples read as float are caught`() {
        // Two quiet 16-bit samples, the second negative, as the decoder would deliver them: read as one float, not a number
        val pcm = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putShort(200).putShort(-3)
        pcm.flip()
        assertFalse(SampleGuard.isAudio(pcm))
    }

    @Test
    fun `only from the position to the limit, and the buffer doesn't move`() {
        val buffer = floats(Float.NaN, 0.5f, 0.25f, Float.NaN)
        buffer.position(4).limit(12)
        assertTrue(SampleGuard.isAudio(buffer))
        assertEquals(4, buffer.position())
        assertEquals(12, buffer.limit())
    }
}
