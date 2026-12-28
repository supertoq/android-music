package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GainGlideTest {
    /** [frames] stereo frames of ones through [glide]: the gain each sample got. */
    private fun gains(glide: GainGlide, frames: Int): List<Float> {
        val buffer = ByteBuffer.allocate(frames * 8).order(ByteOrder.nativeOrder())
        repeat(frames * 2) { buffer.putFloat(1f) }
        buffer.flip()
        glide.process(buffer, frames * 2, 2)
        return List(frames * 2) { buffer.getFloat(it * 4) }
    }

    @Test
    fun `a new track's gain is there from its first sample`() {
        val glide = GainGlide().apply { configure(48_000) }
        glide.set(0.5f)
        assertTrue(glide.idle)
        assertEquals(0.5f, gains(glide, 1).first(), 0f)
        glide.jump()
        glide.set(0.25f)
        assertTrue(glide.idle)
        assertEquals(0.25f, gains(glide, 1).first(), 0f)
    }

    @Test
    fun `a change while a track plays glides to the new gain in 50 ms`() {
        val glide = GainGlide().apply { configure(48_000) }
        glide.set(1f)
        glide.set(0.25f)
        assertFalse(glide.idle)
        // Over several buffers, both channels alike, never a jump
        val all = gains(glide, 1000) + gains(glide, 1400)
        assertTrue(glide.idle)
        assertEquals(0.25f, all.last(), 0f)
        val left = listOf(1f) + all.filterIndexed { i, _ -> i % 2 == 0 }
        assertEquals(left.drop(1), all.filterIndexed { i, _ -> i % 2 == 1 })
        assertTrue(left.zipWithNext().all { (a, b) -> b <= a && abs(b - a) < 0.001f })
    }

    @Test
    fun `another change on the way goes on from where the gain is`() {
        val glide = GainGlide().apply { configure(48_000) }
        glide.set(1f)
        glide.set(0f)
        val half = gains(glide, 1200).last()
        assertEquals(0.5f, half, 0.001f)
        glide.set(1f)
        assertEquals(half, gains(glide, 1).first(), 0.001f)
        assertEquals(1f, gains(glide, 2400).last(), 0f)
    }
}
