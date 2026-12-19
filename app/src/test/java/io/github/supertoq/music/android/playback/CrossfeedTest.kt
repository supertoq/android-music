package io.github.supertoq.music.android.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossfeedTest {
    /** [frames] stereo frames of [left] and [right], run through [processor] in one buffer; the last frame. */
    private fun run(processor: CrossfeedProcessor, left: Float, right: Float, frames: Int = 44_100): Pair<Float, Float> {
        val buffer = ByteBuffer.allocate(frames * 8).order(ByteOrder.nativeOrder())
        repeat(frames) { buffer.putFloat(left).putFloat(right) }
        buffer.flip()
        processor.process(buffer, frames * 2)
        return buffer.getFloat((frames - 1) * 8) to buffer.getFloat((frames - 1) * 8 + 4)
    }

    private fun on(level: Crossfeed) = CrossfeedProcessor().apply {
        configure(44_100, stereo = true)
        set(level)
    }

    @Test
    fun `off passes unchanged`() {
        val processor = CrossfeedProcessor().apply { configure(44_100, stereo = true) }
        assertTrue(processor.idle)
        assertEquals(0.5f to -0.25f, run(processor, 0.5f, -0.25f, frames = 100))
    }

    @Test
    fun `the middle keeps its level`() {
        Crossfeed.entries.filter { it != Crossfeed.OFF }.forEach { level ->
            val (left, right) = run(on(level), 0.5f, 0.5f)
            assertEquals(0.5f, left, 1e-4f)
            assertEquals(0.5f, right, 1e-4f)
        }
    }

    @Test
    fun `a hard-panned low is fed across by the level's amount`() {
        Crossfeed.entries.filter { it != Crossfeed.OFF }.forEach { level ->
            val (left, right) = run(on(level), 0.5f, 0f)
            assertTrue(right > 0f && right < left)
            assertEquals(-level.feedDb, 20 * log10((right / left).toDouble()), 0.05)
        }
    }

    @Test
    fun `not stereo stops at once`() {
        val processor = on(Crossfeed.MEDIUM)
        assertFalse(processor.idle)
        processor.configure(44_100, stereo = false)
        assertTrue(processor.idle)
    }

    @Test
    fun `offered for headphones only`() {
        assertEquals(setOf(OutputKind.WIRED, OutputKind.USB, OutputKind.BLUETOOTH), OutputKind.entries.filter { Crossfeed.offeredOn(it) }.toSet())
    }
}
