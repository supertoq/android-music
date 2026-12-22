package io.github.supertoq.music.android.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private val rows = 0xFFECECEC.toInt()

    private fun red(argb: Int) = (argb shr 16) and 0xFF
    private fun green(argb: Int) = (argb shr 8) and 0xFF
    private fun blue(argb: Int) = argb and 0xFF

    @Test
    fun `black on white is the highest contrast and a color on itself the lowest`() {
        assertEquals(21.0, Contrast.ratio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, Contrast.ratio(rows, rows), 0.0)
    }

    @Test
    fun `the orange is darkened just enough and stays an orange`() {
        val orange = 0xFFFFA243.toInt()
        val darker = Contrast.darkened(orange, rows, 3.0)
        assertTrue(Contrast.ratio(darker, rows) >= 3.0)
        assertTrue(Contrast.ratio(darker, rows) < 3.2)
        // Red above green above blue, as in the orange
        assertTrue(red(darker) > green(darker) && green(darker) > blue(darker))
        assertEquals(0xFF, (darker ushr 24) and 0xFF)
    }

    @Test
    fun `a color with the contrast already is left as it is`() {
        val red = 0xFFEF3350.toInt()
        assertEquals(red, Contrast.darkened(red, rows, 3.0))
    }

    @Test
    fun `a light gray stays a gray`() {
        val darker = Contrast.darkened(0xFFE0E0E0.toInt(), rows, 3.0)
        assertTrue(Contrast.ratio(darker, rows) >= 3.0)
        assertEquals(red(darker), green(darker))
        assertEquals(green(darker), blue(darker))
    }

    /** The label's backdrop between cover and title: black at [opacity] % over the light base's page. */
    private fun backdrop(opacity: Int): Int {
        val value = Math.round(0xF7 * (1 - opacity / 100f))
        return (0xFF shl 24) or (value shl 16) or (value shl 8) or value
    }

    @Test
    fun `the label on the page takes the chosen color on a dark backdrop and the darker one on a light backdrop`() {
        val orange = 0xFFFFA243.toInt()
        val darker = Contrast.darkened(orange, rows, 3.0)
        assertEquals(orange, Contrast.clearer(backdrop(72), orange, darker))
        assertEquals(orange, Contrast.clearer(backdrop(50), orange, darker))
        assertEquals(darker, Contrast.clearer(backdrop(20), orange, darker))
        assertEquals(darker, Contrast.clearer(backdrop(0), orange, darker))
    }

    @Test
    fun `the same color twice is that color`() {
        val orange = 0xFFFFA243.toInt()
        assertEquals(orange, Contrast.clearer(0xFF000000.toInt(), orange, orange))
    }

    @Test
    fun `every first accent swatch reaches the contrast`() {
        listOf(0xFFFFA243, 0xFFFFD54F, 0xFFF2E394, 0xFFEF3350, 0xFFEF5350, 0xFF4DB6AC, 0xFF4DD0E1, 0xFF64B5F6, 0xFFE0E0E0)
            .map { it.toInt() }
            .forEach { assertTrue(Contrast.ratio(Contrast.darkened(it, rows, 3.0), rows) >= 3.0) }
    }
}
