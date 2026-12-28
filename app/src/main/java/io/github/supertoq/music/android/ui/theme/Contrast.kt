package io.github.supertoq.music.android.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Contrast as WCAG measures it, and a colour darkened until it has enough: for the first accent on the light base.
 * Plain ARGB values, so the tests need no Android.
 */
internal object Contrast {
    /** How much lighter the lighter of [a] and [b] is: from 1 (the same) to 21 (black on white). */
    fun ratio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /**
     * [color] made as dark as it needs to be for [target] against the lighter [background]: the same hue and
     * saturation, the lightness lowered in steps of half a percent. Unchanged when it has the contrast already.
     */
    fun darkened(color: Int, background: Int, target: Double): Int {
        val (hue, saturation, start) = hsl(color)
        var lightness = start
        var result = color
        while (ratio(result, background) < target && lightness > 0f) {
            lightness = (lightness - STEP).coerceAtLeast(0f)
            result = rgb(hue, saturation, lightness)
        }
        return result
    }

    /** Of [first] and [second] the one that stands out more from [background]; [first] when both do equally. */
    fun clearer(background: Int, first: Int, second: Int): Int =
        if (ratio(first, background) >= ratio(second, background)) first else second

    private const val STEP = 0.005f

    private fun channel(argb: Int, shift: Int) = ((argb shr shift) and 0xFF) / 255f

    /** WCAG's relative luminance: 0 for black, 1 for white. */
    private fun luminance(argb: Int): Double {
        fun linear(value: Float): Double = if (value <= 0.04045f) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linear(channel(argb, 16)) + 0.7152 * linear(channel(argb, 8)) + 0.0722 * linear(channel(argb, 0))
    }

    /** Hue in degrees, saturation and lightness from 0 to 1. */
    private fun hsl(argb: Int): Triple<Float, Float, Float> {
        val r = channel(argb, 16)
        val g = channel(argb, 8)
        val b = channel(argb, 0)
        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val lightness = (high + low) / 2f
        val spread = high - low
        if (spread == 0f) return Triple(0f, 0f, lightness)
        val saturation = spread / (1f - abs(2f * lightness - 1f))
        val hue = when (high) {
            r -> 60f * (((g - b) / spread).mod(6f))
            g -> 60f * ((b - r) / spread + 2f)
            else -> 60f * ((r - g) / spread + 4f)
        }
        return Triple(hue, saturation, lightness)
    }

    /** An opaque colour from [hue] in degrees and [saturation] and [lightness] from 0 to 1. */
    private fun rgb(hue: Float, saturation: Float, lightness: Float): Int {
        val chroma = (1f - abs(2f * lightness - 1f)) * saturation
        val second = chroma * (1f - abs((hue / 60f).mod(2f) - 1f))
        val base = lightness - chroma / 2f
        val (r, g, b) = when ((hue / 60f).toInt()) {
            0 -> Triple(chroma, second, 0f)
            1 -> Triple(second, chroma, 0f)
            2 -> Triple(0f, chroma, second)
            3 -> Triple(0f, second, chroma)
            4 -> Triple(second, 0f, chroma)
            else -> Triple(chroma, 0f, second)
        }
        fun byte(value: Float) = ((value + base) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
    }
}
