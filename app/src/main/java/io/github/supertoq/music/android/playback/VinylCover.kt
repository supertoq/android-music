package io.github.supertoq.music.android.playback

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The picture for tracks without a cover: a grey record with fine grooves and a two-part label
 * (white with the note above, accent colour with hinted text below). The area around the record and
 * the centre hole are transparent, so it fits a dark and a light notification alike.
 */
object VinylCover {
    private const val SIZE = 768
    // The vinyl only, not the label: all grey values are multiplied by this
    private const val DARKEN = 0.78f
    private const val SUPER = 2 // drawn at double size and scaled down, for smooth grooves

    private var last: Pair<Int, Bitmap>? = null

    /** The record already drawn for this accent colour, if any (cheap, for the first frame). */
    @Synchronized
    fun peek(accent: Int): Bitmap? = last?.takeIf { it.first == accent }?.second

    /** The record for this accent colour; drawn once and kept, the player's placeholder and the notification share it. */
    @Synchronized
    fun get(accent: Int): Bitmap = peek(accent) ?: create(accent).also { last = accent to it }

    private fun create(accent: Int): Bitmap {
        val m = SIZE * SUPER
        val radius = m * 0.47f
        val labelRadius = 0.30f * radius
        val center = m / 2f
        val rings = Random(5).let { rnd -> FloatArray(radius.toInt() + 4) { rnd.nextFloat() } }
        val pixels = IntArray(m * m)
        val lobeA = Math.toRadians(-35.0)
        val lobeB = Math.toRadians(145.0)

        for (py in 0 until m) {
            val y = py - (m / 2f - 0.5f)
            for (px in 0 until m) {
                val x = px - (m / 2f - 0.5f)
                val r = hypot(x, y)
                val alpha = (radius - r + 0.5f).coerceIn(0f, 1f)
                if (alpha <= 0f) continue
                val rel = r / radius
                val th = atan2(y, x).toDouble()
                val sheen = max(lobe(th, lobeA), lobe(th, lobeB)) *
                    (sin(((rel - 0.30f) / 0.70f).coerceIn(0f, 1f) * PI.toFloat()) * 1.25f).coerceIn(0f, 1f)
                val fine = 0.5f + 0.5f * sin(r / 1.7f)
                val ring = rings[min(r.toInt(), rings.size - 1)]
                val groove = 0.78f + 0.22f * (0.55f * fine + 0.45f * ring)
                var v = 0.38f * groove + 0.52f * sheen * groove
                // Smooth bands between the groove zones
                if ((rel > 0.60f && rel < 0.625f) || (rel > 0.775f && rel < 0.785f) || (rel > 0.90f && rel < 0.915f)) {
                    v = 0.30f + 0.10f * sheen
                }
                // Dead wax around the label
                if (rel > 0.30f && rel < 0.43f) v = 0.26f + 0.22f * sheen
                // Rim
                val rim = ((rel - 0.975f) / 0.025f).coerceIn(0f, 1f)
                val d = (rel - 0.985f) / 0.01f
                v = v * (1f - 0.5f * rim) + 0.25f * rim * exp(-d * d) * sheen
                val g = (v.coerceIn(0f, 1f) * DARKEN * 255f + 0.5f).toInt()
                pixels[py * m + px] = Color.argb((alpha * 255f + 0.5f).toInt(), g, g, g)
            }
        }
        val big = Bitmap.createBitmap(m, m, Bitmap.Config.ARGB_8888)
        big.setPixels(pixels, 0, m, 0, 0, m, m)
        val canvas = Canvas(big)
        drawLabel(canvas, center, labelRadius, accent)

        // The label stops short of the hole: a ring of the same dark grey as the dead wax around it
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(51, 51, 51)
        canvas.drawCircle(center, center, 0.062f * radius, paint)
        // The hole itself is see-through
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        canvas.drawCircle(center, center, 0.035f * radius, paint)

        val result = Bitmap.createScaledBitmap(big, SIZE, SIZE, true)
        if (result !== big) big.recycle()
        return result
    }

    private fun lobe(theta: Double, around: Double): Float {
        var d = theta - around
        while (d > PI) d -= 2 * PI
        while (d < -PI) d += 2 * PI
        val q = d / 0.50
        return exp(-q * q).toFloat()
    }

    private fun scaled(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255),
    )

    private fun drawLabel(canvas: Canvas, c: Float, l: Float, accent: Int) {
        val bounds = RectF(c - l, c - l, c + l, c + l)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val white = Color.rgb(246, 244, 240)
        // Brighter towards the top left, darker towards the bottom right
        fun gradient(light: Int, dark: Int) = LinearGradient(c - l, c - l, c + l, c + l, light, dark, Shader.TileMode.CLAMP)

        // Top half white, bottom half in the accent colour
        paint.shader = gradient(scaled(white, 1.02f), scaled(white, 0.97f))
        canvas.drawArc(bounds, 180f, 180f, true, paint)
        paint.shader = gradient(scaled(accent, 1.04f), scaled(accent, 0.92f))
        canvas.drawArc(bounds, 0f, 180f, true, paint)
        paint.shader = null

        // The note in the accent colour (drawn in a grid 108 units high)
        val k = l * 0.56f / 108f
        fun px(x: Float) = c + (x - 150f) * k
        fun py(y: Float) = c - 0.83f * l + (y - 87f) * k
        paint.color = accent
        val flag = Path().apply {
            moveTo(px(150f), py(87f)); lineTo(px(185f), py(87f)); lineTo(px(185f), py(110f))
            lineTo(px(161f), py(110f)); lineTo(px(161f), py(172f)); lineTo(px(150f), py(172f)); close()
        }
        canvas.drawPath(flag, paint)
        canvas.drawCircle(px(138f), py(172f), 23f * k, paint)

        // Hinted text lines on the lower half
        paint.color = Color.argb(215, 255, 255, 255)
        for ((offset, width) in listOf(0.30f to 0.62f, 0.52f to 0.78f, 0.74f to 0.46f)) {
            val h = 0.075f * l
            val w = width * l
            val y = c + offset * l
            canvas.drawRoundRect(RectF(c - w / 2, y - h / 2, c + w / 2, y + h / 2), h / 2, h / 2, paint)
        }
    }
}
