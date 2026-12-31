package io.github.supertoq.music.android.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation

/** The widgets' pictures, handed to them ready-made: a widget can't draw one itself. */
object WidgetBitmaps {
    /**
     * The Playlist widget's picture: a compact cassette of the classic kind, with no maker's name – a smoky shell
     * the wallpaper shows through, screws, a white label with [name] written on it by hand ([hand], the Caveat
     * font), a band in [band] (CassetteBands) with the window and the two reels, LOW NOISE, 60 and three arrows printed on
     * it – the 60 and the arrows white on a dark band, dark on a light one. The tape is always wound half on each reel.
     * Without [teeth] the reels lack theirs: the widget then turns them over the picture. Drawn on a canvas of 1000 × 640
     * units, [width] pixels wide.
     */
    fun cassette(name: String, width: Int, hand: Typeface?, band: Int = CassetteBands.DEFAULT, teeth: Boolean = true): Bitmap {
        val scale = width / CASSETTE_W
        val result = createBitmap(width, (CASSETTE_H * scale).toInt())
        val canvas = Canvas(result)
        canvas.scale(scale, scale)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        fun round(left: Float, top: Float, w: Float, h: Float, r: Float, paint: Paint) =
            canvas.drawRoundRect(RectF(left, top, left + w, top + h), r, r, paint)
        // The shell: see-through, with a lighter inner edge
        round(4f, 4f, 992f, 632f, 34f, fill.apply { color = Color.argb(196, 46, 48, 66) })
        round(4f, 4f, 992f, 632f, 34f, line.apply { color = Color.argb(230, 14, 14, 20); strokeWidth = 5f })
        round(14f, 14f, 972f, 612f, 28f, line.apply { color = Color.argb(28, 255, 255, 255); strokeWidth = 3f })
        // Below the label: the bevel of the tape's opening, the guide rollers, the holes
        val bevel = Path().apply { moveTo(185f, 462f); lineTo(815f, 462f); lineTo(872f, 636f); lineTo(128f, 636f); close() }
        canvas.drawPath(bevel, fill.apply { color = Color.argb(140, 26, 28, 40) })
        canvas.drawPath(bevel, line.apply { color = Color.argb(30, 255, 255, 255); strokeWidth = 3f })
        for (x in floatArrayOf(111f, 889f)) {
            canvas.drawCircle(x, 560f, 40f, fill.apply { color = Color.argb(140, 216, 219, 230) })
            canvas.drawCircle(x, 560f, 18f, fill.apply { color = Color.argb(230, 50, 51, 66) })
        }
        for (x in floatArrayOf(330f, 420f, 580f, 670f)) round(x - 14f, 575f, 28f, 36f, 6f, fill.apply { color = Color.argb(190, 15, 15, 23) })
        // Five screws, as in the shell's corners and below the label
        for ((x, y) in listOf(34f to 30f, 966f to 30f, 34f to 610f, 966f to 610f, 500f to 512f)) {
            canvas.drawCircle(x, y, 15f, fill.apply { color = Color.rgb(178, 181, 189) })
            canvas.drawCircle(x, y, 15f, line.apply { color = Color.rgb(89, 92, 102); strokeWidth = 2f })
            canvas.drawLine(x - 9f, y - 4f, x + 9f, y + 4f, line.apply { strokeWidth = 3f })
        }
        // The label: white above, the coloured band below, two ruled lines to write on
        val label = RectF(55f, 50f, 945f, 442f)
        canvas.drawRoundRect(label, 8f, 8f, fill.apply { color = Color.rgb(244, 242, 237) })
        canvas.save()
        canvas.clipRect(label.left, 203f, label.right, label.bottom)
        canvas.drawRoundRect(label, 8f, 8f, fill.apply { color = band })
        canvas.restore()
        for (y in floatArrayOf(108f, 165f)) canvas.drawLine(78f, y, 922f, y, line.apply { color = Color.rgb(184, 191, 209); strokeWidth = 2f })
        // The window, smoky as the shell; the black tape, half of it wound on each reel
        val window = RectF(207f, 206f, 793f, 368f)
        canvas.drawRoundRect(window, 81f, 81f, fill.apply { color = Color.rgb(61, 64, 74) })
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(window, 81f, 81f, Path.Direction.CW) })
        for (x in floatArrayOf(REEL_LEFT, REEL_RIGHT)) {
            canvas.drawCircle(x, REEL_Y, TAPE, fill.apply { color = Color.rgb(18, 18, 20) })
            // A faint sheen on the wound tape's edge
            canvas.drawCircle(x, REEL_Y, TAPE, line.apply { color = Color.argb(26, 255, 255, 255); strokeWidth = 2f })
        }
        canvas.drawRect(392f, 222f, 608f, 350f, fill.apply { color = Color.argb(56, 153, 161, 179) })
        canvas.restore()
        for (x in floatArrayOf(REEL_LEFT, REEL_RIGHT)) canvas.drawCircle(x, REEL_Y, REEL, fill.apply { color = REEL_WHITE })
        // All of it seen through the smoky shell: darker, with a gloss on its upper part
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(window, 81f, 81f, Path.Direction.CW) })
        canvas.drawColor(Color.argb(107, 33, 36, 51))
        canvas.drawRect(window, Paint().apply {
            shader = LinearGradient(0f, window.top, 0f, window.top + 73f, Color.argb(36, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        canvas.restore()
        for (x in floatArrayOf(REEL_LEFT, REEL_RIGHT)) {
            // The shell's round opening over the reel: what lies in it is white, with no shell before it; a raised rim
            canvas.drawCircle(x, REEL_Y, OPENING, fill.apply { color = REEL_WHITE })
            canvas.drawCircle(x, REEL_Y, OPENING + 3f, line.apply { color = Color.argb(115, 0, 0, 0); strokeWidth = 6f })
            canvas.drawCircle(x, REEL_Y, OPENING + 1f, line.apply { color = Color.argb(56, 255, 255, 255); strokeWidth = 2f })
            // The hole: see-through to the wallpaper, the shell's soft shadow at its edge
            canvas.drawCircle(x, REEL_Y, HOLE, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
            canvas.drawCircle(x, REEL_Y, HOLE, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(x + 4f, REEL_Y + 6f, HOLE + 2f, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(140, 0, 0, 0)), floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP)
            })
            // The hub's six teeth, in the opening too
            if (teeth) for (k in 0 until 6) canvas.withRotation(k * 60f, x, REEL_Y) {
                drawRect(x + HOLE - 10f, REEL_Y - 7f, x + HOLE + 6f, REEL_Y + 7f, fill.apply { color = REEL_WHITE })
            }
        }
        // The band's print, as cassettes had it: the tape's kind small on the left, its length in minutes on the right
        val print = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PRINT_DARK
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 30f
        }
        canvas.drawText(PRINT_KIND, 84f, 420f, print)
        // What the widget's three zones do, as cassettes had it printed: back and on beside the window, below it the
        // way the tape runs; in the 60's colour
        print.color = if (CassetteBands.light(band)) PRINT_DARK else Color.WHITE
        canvas.drawPath(printedArrows(), print)
        print.apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 96f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(PRINT_LENGTH, 916f, 430f, print)
        // The name, written by hand above the second line: as large as fits, smaller for a long one, cut short at last
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 43, 122)
            typeface = hand
            textSize = HAND_SIZE
        }
        while (ink.measureText(name) > HAND_ROOM && ink.textSize > HAND_SMALLEST) ink.textSize -= 2f
        val text = TextUtils.ellipsize(name, ink, HAND_ROOM, TextUtils.TruncateAt.END).toString()
        canvas.withRotation(-1.2f, 84f, 156f) { drawText(text, 84f, 156f, ink) }
        return result
    }

    /** The double arrows, mirrored about the cassette's middle and level with the reels, and the arrow between them. */
    private fun printedArrows() = Path().apply {
        for (side in floatArrayOf(-1f, 1f)) for (tip in floatArrayOf(371.5f, 350f)) {
            moveTo(CASSETTE_W / 2 + side * tip, REEL_Y)
            lineTo(CASSETTE_W / 2 + side * (tip - 21.5f), REEL_Y - 28f)
            lineTo(CASSETTE_W / 2 + side * (tip - 21.5f), REEL_Y + 28f)
            close()
        }
        // A shaft with half a head, standing on LOW NOISE's line
        moveTo(446.5f, 420f)
        lineTo(446.5f, 399.5f)
        lineTo(508.5f, 399.5f)
        lineTo(508.5f, 376.5f)
        lineTo(553.5f, 420f)
        close()
    }

    /** Printed on the band: words of the tape, not of the app, so in English in every language. */
    private const val PRINT_KIND = "LOW NOISE"
    private const val PRINT_LENGTH = "60"
    private val PRINT_DARK = Color.rgb(43, 23, 23)

    private const val CASSETTE_W = 1000f
    private const val CASSETTE_H = 640f
    private const val REEL_LEFT = 287f
    private const val REEL_RIGHT = 713f
    private const val REEL_Y = 287f

    /** A reel, nearly as high as the window (as on a real cassette), the shell's opening over it, and its hole. */
    private const val REEL = 70f
    private const val OPENING = 58f
    private const val HOLE = 46f
    private val REEL_WHITE = Color.rgb(235, 235, 237)

    /** The wound tape's radius with half of a C60's tape on each reel, at the shell's scale. */
    private const val TAPE = 177f

    /** The handwriting's size in units, the smallest it gets for a long name, and the width it may take. */
    private const val HAND_SIZE = 78f
    private const val HAND_SMALLEST = 56f
    private const val HAND_ROOM = 840f

    /**
     * The Now playing widget's picture: the album's cover as a record sleeve, the record (the app's own grey one, its
     * label in the accent) sticking out on the right – a little while paused, further while [playing]. The picture
     * keeps one size in both states, the sleeve [side] pixels square at the same place; only the record moves.
     * Without a [cover] the sleeve is dark with the launcher icon's [note]. Its parts' proportions are those the
     * layout's two tap zones are weighted by (widget_now_playing: [SLEEVE_ZONE] and [RECORD_ZONE]).
     */
    fun sleeve(cover: Bitmap?, record: Bitmap, playing: Boolean, side: Int, note: Drawable?): Bitmap {
        val margin = side * SLEEVE_MARGIN
        val width = (side * (2 * SLEEVE_MARGIN + 1f + RECORD_OUT_PLAYING)).toInt()
        val height = (side * (2 * SLEEVE_MARGIN + 1f)).toInt()
        val result = createBitmap(width, height)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        // The record: VinylCover's disc is 0.94 of its picture across
        val disc = side * RECORD_DIAMETER
        val drawn = disc / 0.94f
        val centerX = margin + side * (1f + if (playing) RECORD_OUT_PLAYING else RECORD_OUT_PAUSED) - disc / 2f
        val centerY = margin + side / 2f
        canvas.drawBitmap(
            record,
            Rect(0, 0, record.width, record.height),
            android.graphics.RectF(centerX - drawn / 2f, centerY - drawn / 2f, centerX + drawn / 2f, centerY + drawn / 2f),
            paint,
        )
        // The sleeve, its shadow falling on the record
        val sleeve = android.graphics.RectF(margin, margin, margin + side, margin + side)
        val corner = side * 0.015f
        canvas.drawRoundRect(sleeve, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLEEVE_EMPTY
            setShadowLayer(side * 0.025f, side * 0.012f, side * 0.006f, Color.argb(150, 0, 0, 0))
        })
        if (cover != null) {
            val shader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = side / minOf(cover.width, cover.height).toFloat()
            shader.setLocalMatrix(
                Matrix().apply {
                    setScale(scale, scale)
                    // The middle of a picture that isn't square
                    postTranslate(margin + (side - cover.width * scale) / 2f, margin + (side - cover.height * scale) / 2f)
                },
            )
            canvas.drawRoundRect(sleeve, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
        } else if (note != null) {
            // The launcher icon's 108 dp layer, of which the note takes the middle: as large as the sleeve
            note.setBounds(sleeve.left.toInt(), sleeve.top.toInt(), sleeve.right.toInt(), sleeve.bottom.toInt())
            note.draw(canvas)
        }
        // A fine edge, so a dark cover still stands apart from the record
        canvas.drawRoundRect(sleeve, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = side * 0.004f
            color = Color.argb(70, 0, 0, 0)
        })
        return result
    }

    /**
     * The Player widget's cover: [cover] cut square from its middle, [side] pixels, square-cornered as the player's.
     * Without a cover, dark with the launcher icon's [note], as the Now playing widget's empty sleeve.
     */
    fun cover(cover: Bitmap?, side: Int, note: Drawable?): Bitmap {
        val result = createBitmap(side, side)
        val canvas = Canvas(result)
        if (cover != null) {
            val crop = minOf(cover.width, cover.height)
            val left = (cover.width - crop) / 2
            val top = (cover.height - crop) / 2
            canvas.drawBitmap(cover, Rect(left, top, left + crop, top + crop), Rect(0, 0, side, side), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawColor(SLEEVE_EMPTY)
            note?.run {
                setBounds(0, 0, side, side)
                draw(canvas)
            }
        }
        return result
    }

    /** Around the picture, for the sleeve's shadow; a share of the sleeve's side. */
    private const val SLEEVE_MARGIN = 0.04f

    /** The record across, and how far it sticks out beyond the sleeve, as shares of the sleeve's side. */
    private const val RECORD_DIAMETER = 0.94f
    private const val RECORD_OUT_PAUSED = 0.2f
    private const val RECORD_OUT_PLAYING = 0.42f

    /** The sleeve without a cover: dark, with the note. */
    private val SLEEVE_EMPTY = Color.rgb(0x1C, 0x1C, 0x1C)

    /** The layout's tap zones, as weights: the sleeve with its margin, and the rest – the record's side. */
    const val SLEEVE_ZONE = 104
    const val RECORD_ZONE = 46
}
