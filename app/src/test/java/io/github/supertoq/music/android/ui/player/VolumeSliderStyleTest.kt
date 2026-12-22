package io.github.supertoq.music.android.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeSliderStyleTest {
    @Test
    fun `the capsule has nothing to light, so it never ticks`() {
        listOf(0f, 0.33f, 1f).forEach { assertEquals(0, VolumeSliderStyle.CAPSULE.lit(it)) }
    }

    @Test
    fun `the scale lights each mark once the pointer reaches it`() {
        assertEquals(1, VolumeSliderStyle.SCALE.lit(0f))
        assertEquals(1, VolumeSliderStyle.SCALE.lit(0.049f))
        assertEquals(2, VolumeSliderStyle.SCALE.lit(0.05f))
        assertEquals(11, VolumeSliderStyle.SCALE.lit(0.5f))
        assertEquals(21, VolumeSliderStyle.SCALE.lit(1f))
    }

    @Test
    fun `a segment lights once the pointer passes its middle`() {
        assertEquals(0, VolumeSliderStyle.SEGMENTS.lit(0f))
        assertEquals(0, VolumeSliderStyle.SEGMENTS.lit(0.024f))
        assertEquals(1, VolumeSliderStyle.SEGMENTS.lit(0.025f))
        assertEquals(10, VolumeSliderStyle.SEGMENTS.lit(0.5f))
        assertEquals(20, VolumeSliderStyle.SEGMENTS.lit(1f))
    }

    @Test
    fun `values outside the range are held at its ends`() {
        assertEquals(1, VolumeSliderStyle.SCALE.lit(-0.2f))
        assertEquals(20, VolumeSliderStyle.SEGMENTS.lit(1.3f))
    }
}
