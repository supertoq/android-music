package io.github.supertoq.music.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.media3.common.Player
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.formatDuration
import io.github.supertoq.music.android.ui.theme.AppIcon

/** How opaque each Player widget's black surface is, by widget id. In preferences of its own and in no backup. */
class PlayerWidgetStore(private val preferences: SharedPreferences) {
    /** Whether [widgetId] was set up already: its settings then change it. */
    fun has(widgetId: Int): Boolean = preferences.contains("opacity_$widgetId")

    fun opacity(widgetId: Int): Int = preferences.getInt("opacity_$widgetId", OPACITY_DEFAULT).coerceIn(OPACITY_RANGE)

    fun put(widgetId: Int, opacity: Int) = preferences.edit { putInt("opacity_$widgetId", opacity.coerceIn(OPACITY_RANGE)) }

    fun remove(widgetId: Int) = preferences.edit { remove("opacity_$widgetId") }

    companion object {
        /** Never fully clear: the white text needs the black behind it. */
        val OPACITY_RANGE = 40..100
        const val OPACITY_DEFAULT = 85
    }
}

/**
 * The Player widget: modelled on the app's player, on a black surface as opaque as chosen when placed
 * (PlayerWidgetConfigActivity). Its form follows its cells, read from the launcher's options as every launcher
 * fills them: one row is the mini player (cover, title, artist, the time, previous, play or pause, next); two rows
 * the cover on the left, on the right the codec label, title, artist, the time and previous, play, next, the star
 * in the top right corner; three rows the cover beside the texts with the album, above the full form's buttons
 * (shuffle, previous, play, next, repeat), the star in the top right corner; four rows the player itself – the cover
 * across, the codec label, title, artist, album, the time and the length, the five buttons, the star in the top right
 * corner level with the cover. Where the cover leaves height over in two rows, the texts and buttons are set to end
 * with it (from the size the launcher gives).
 * Always four cells across, placed one row high, resizable in its height up to four rows (widget_player.xml). Five
 * rows and more, where a launcher allows them anyway, keep the full form with the star on the cover. The
 * narrow forms stay for launchers whose four cells are narrower than [FOUR_CELLS_DP].
 *
 * The time is written by the app, every second while it plays and the screen is on ([tick]). A Chronometer
 * counting in the launcher showed a wrong time on HyperOS (-59:23:27 at a track's start).
 */
class PlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        (context.applicationContext as MusicApplication).widgets.start(redraw = true)
    }

    // Resized, or placed with its size known now: its form may be another
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        (context.applicationContext as MusicApplication).widgets.start(redraw = true)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = (context.applicationContext as MusicApplication).playerWidgets
        appWidgetIds.forEach(store::remove)
    }

    /** What the widgets show; [title] null when nothing plays and nothing is queued. */
    class Content(
        val title: String?,
        val artist: String?,
        val album: String?,
        val codec: String?,
        /** The large cover (three and four rows), and a smaller one for the others; with no cover, a dark square with the note. */
        val cover: Bitmap,
        val thumb: Bitmap,
        val documentUri: String?,
        val playing: Boolean,
        val shuffle: Boolean,
        val repeatMode: Int,
        val starred: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val accent: Int,
    )

    private enum class Form(
        @LayoutRes val layout: Int,
        val skips: Boolean = true,
        val star: Boolean = false,
        val modes: Boolean = false,
        val album: Boolean = false,
        val large: Boolean = false,
    ) {
        BAR(R.layout.widget_player_bar, skips = false),
        BAR_WIDE(R.layout.widget_player_bar),
        SIDE(R.layout.widget_player_compact),
        SIDE_WIDE(R.layout.widget_player_compact, star = true),
        SIDE_TALL(R.layout.widget_player_compact, album = true, large = true),
        MEDIUM(R.layout.widget_player_medium, star = true, modes = true, album = true, large = true),
        FULL(R.layout.widget_player_full, star = true, modes = true, album = true, large = true);

        val bar get() = this == BAR || this == BAR_WIDE
        val side get() = this == SIDE || this == SIDE_WIDE || this == SIDE_TALL
    }

    /** The widget's size as the launcher gives it, in dp: on a device held upright. Zero when it said none. */
    private class Size(val width: Int, val height: Int)

    companion object {
        fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java))

        /** What the widgets were last given, for the settings page's preview; in memory, so none in a new process. */
        @Volatile
        private var last: Content? = null

        /** Every placed widget shows [content], in the form its cells take and with its own surface. */
        fun update(context: Context, content: Content) {
            last = content
            val app = context.applicationContext as MusicApplication
            val manager = AppWidgetManager.getInstance(context)
            for (id in ids(context)) {
                val options = manager.getAppWidgetOptions(id)
                val size = Size(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
                val form = form(size)
                // Four rows: the full form's cover leaves room beside it, the star goes to the corner
                val corner = form == Form.FULL && size.height in 1 until FIVE_ROWS_DP
                manager.updateAppWidget(id, views(context, content, form, corner, app.playerWidgets.opacity(id)).apply { align(context, form, size) })
            }
        }

        /**
         * For the settings page: the widget itself as at 2×4, [widthDp] × [heightDp], showing what it shows now (with
         * nothing yet: as an empty widget, the note on a dark cover), its surface fully opaque – the page sets that.
         */
        fun preview(context: Context, widthDp: Int, heightDp: Int): RemoteViews {
            val content = last ?: run {
                val side = (PREVIEW_COVER_DP * context.resources.displayMetrics.density).toInt()
                val cover = WidgetBitmaps.cover(null, side, ContextCompat.getDrawable(context, AppIcon.current(context).foreground))
                Content(null, null, null, null, cover, cover, null, false, false, Player.REPEAT_MODE_OFF, false, 0, 0, 0)
            }
            return views(context, content, Form.SIDE_WIDE, corner = false, opacity = 100).apply { align(context, Form.SIDE_WIDE, Size(widthDp, heightDp)) }
        }

        /** The time on every placed widget, and nothing else: while a track plays, each second. */
        fun tick(context: Context, positionMs: Long) {
            val ids = ids(context)
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_player_bar).apply { setTextViewText(R.id.widget_time, formatDuration(positionMs)) }
            AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(ids, views)
        }

        /**
         * By the launcher's options: the least width and the greatest height on a device held upright. None said: the
         * smallest form, as placed.
         */
        private fun form(size: Size): Form {
            val wide = size.width >= FOUR_CELLS_DP
            return when {
                size.width <= 0 || size.height <= 0 -> Form.BAR
                size.height < TWO_ROWS_DP -> if (wide) Form.BAR_WIDE else Form.BAR
                size.height < THREE_ROWS_DP -> if (wide) Form.SIDE_WIDE else Form.SIDE
                size.height < FULL_ROWS_DP -> if (wide) Form.MEDIUM else Form.SIDE_TALL
                else -> Form.FULL
            }
        }

        /**
         * Where the cover, square, is less high than the room beside it (held back by its share of the width): the
         * side forms' texts and buttons end with it at the top and the bottom, as far as they fit. Worked out from the
         * launcher's size and the layout's own measures; with no size, left as laid out. (The 3×4 and 4×4 form needs
         * none of it: its layout keeps cover and texts in the middle above the buttons by itself.)
         */
        private fun RemoteViews.align(context: Context, form: Form, size: Size) {
            if (size.width <= 0 || size.height <= 0) return
            val scale = context.resources.configuration.fontScale
            when {
                form.side -> {
                    // widget_player_compact: 10 dp around, 12 dp between, the cover at most 45 of 100 of the rest
                    val high = size.height - 20f
                    val cover = minOf(high, (size.width - 32f) * COVER_SHARE)
                    val texts = (TEXT_LINES_DP + if (form.album) ALBUM_LINE_DP else 0f) * scale + SIDE_BUTTONS_DP
                    val inset = minOf(high - cover, high - texts).coerceAtLeast(0f) / 2f
                    setViewLayoutMargin(R.id.widget_side, RemoteViews.MARGIN_TOP, inset, TypedValue.COMPLEX_UNIT_DIP)
                    setViewLayoutMargin(R.id.widget_side, RemoteViews.MARGIN_BOTTOM, inset, TypedValue.COMPLEX_UNIT_DIP)
                }
            }
        }

        private fun views(context: Context, content: Content, form: Form, corner: Boolean, opacity: Int) = RemoteViews(context.packageName, form.layout).apply {
            val empty = content.title == null
            val bar = form.bar
            setInt(R.id.widget_bg, "setImageAlpha", opacity * 255 / 100)
            setImageViewBitmap(R.id.widget_cover, if (form.large) content.cover else content.thumb)
            setTextViewText(R.id.widget_title, content.title ?: context.getString(R.string.label_widget_nothing_playing))
            setTextViewText(R.id.widget_artist, if (empty) context.getString(R.string.desc_widget_tap_to_open) else content.artist.orEmpty())
            if (!bar) {
                setTextViewText(R.id.widget_codec, content.codec.orEmpty())
                setTextColor(R.id.widget_codec, content.accent)
                setViewVisibility(R.id.widget_codec, if (content.codec.isNullOrEmpty()) View.GONE else View.VISIBLE)
                val album = if (form.album) content.album else null
                setTextViewText(R.id.widget_album, album.orEmpty())
                setViewVisibility(R.id.widget_album, if (album.isNullOrEmpty()) View.GONE else View.VISIBLE)
            }
            // The time as it stands; while it plays, the app sets it again each second
            setViewVisibility(R.id.widget_times, if (empty) View.GONE else View.VISIBLE)
            if (!empty) {
                val length = formatDuration(content.durationMs)
                setTextViewText(R.id.widget_time, formatDuration(content.positionMs))
                // Across from the time below the cover, after it in the others
                setTextViewText(R.id.widget_duration, if (form == Form.FULL || form == Form.MEDIUM) length else " / $length")
            }
            // The cover and the texts open Now playing (or Music, with nothing to play)
            val open = NowPlayingWidgetProvider.open(context, nowPlaying = !empty)
            setOnClickPendingIntent(R.id.widget_cover, open)
            setOnClickPendingIntent(R.id.widget_open, open)
            setImageViewResource(R.id.widget_play, if (content.playing) R.drawable.ic_pause else R.drawable.ic_play_arrow)
            setContentDescription(R.id.widget_play, context.getString(if (content.playing) R.string.content_description_pause else R.string.content_description_play))
            setOnClickPendingIntent(R.id.widget_play, WidgetActionReceiver.intent(context, if (content.playing) WidgetActionReceiver.ACTION_PAUSE else WidgetActionReceiver.ACTION_PLAY))
            setViewVisibility(R.id.widget_prev, if (form.skips) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_next, if (form.skips) View.VISIBLE else View.GONE)
            if (form.skips) {
                setOnClickPendingIntent(R.id.widget_prev, WidgetActionReceiver.intent(context, WidgetActionReceiver.ACTION_PREVIOUS))
                setOnClickPendingIntent(R.id.widget_next, WidgetActionReceiver.intent(context, WidgetActionReceiver.ACTION_NEXT))
            }
            if (form.side) setViewVisibility(R.id.widget_star, if (form.star) View.VISIBLE else View.GONE)
            // The full form's star on the cover, or (four rows) in the top right corner level with the cover's top
            if (form == Form.FULL) setViewVisibility(if (corner) R.id.widget_star else R.id.widget_star_corner, View.GONE)
            if (form.star) star(context, content, empty, if (corner) R.id.widget_star_corner else R.id.widget_star)
            if (form.modes) modes(context, content)
        }

        /** Shuffle and repeat: as in the player, a quiet disc behind a mode that is on. */
        private fun RemoteViews.modes(context: Context, content: Content) {
            setInt(R.id.widget_shuffle, "setBackgroundResource", if (content.shuffle) R.drawable.widget_button_mode_on else 0)
            setContentDescription(R.id.widget_shuffle, context.getString(R.string.content_description_shuffle) + ", " +
                context.getString(if (content.shuffle) R.string.desc_on else R.string.desc_off))
            setOnClickPendingIntent(R.id.widget_shuffle, mode(context, WidgetActionReceiver.ACTION_SHUFFLE, !content.shuffle))
            val (repeatIcon, repeatState) = when (content.repeatMode) {
                Player.REPEAT_MODE_ALL -> R.drawable.ic_repeat_filled to R.string.desc_repeat_all
                Player.REPEAT_MODE_ONE -> R.drawable.ic_repeat_one to R.string.desc_repeat_one
                else -> R.drawable.ic_repeat to R.string.desc_repeat_off
            }
            setImageViewResource(R.id.widget_repeat, repeatIcon)
            setInt(R.id.widget_repeat, "setBackgroundResource", if (content.repeatMode != Player.REPEAT_MODE_OFF) R.drawable.widget_button_mode_on else 0)
            setContentDescription(R.id.widget_repeat, context.getString(R.string.content_description_repeat) + ", " + context.getString(repeatState))
            setOnClickPendingIntent(R.id.widget_repeat, WidgetActionReceiver.intent(context, WidgetActionReceiver.ACTION_REPEAT))
        }

        /** The star, as the player's: filled while the track is starred. Nothing to star: hidden, its place kept. */
        private fun RemoteViews.star(context: Context, content: Content, empty: Boolean, @IdRes view: Int) {
            setViewVisibility(view, if (empty) View.INVISIBLE else View.VISIBLE)
            if (!empty && content.documentUri != null) {
                setImageViewResource(view, if (content.starred) R.drawable.ic_star_filled else R.drawable.ic_star)
                setContentDescription(view, context.getString(if (content.starred) R.string.content_description_unstar else R.string.content_description_star))
                val star = Intent(context, WidgetActionReceiver::class.java)
                    .setAction(WidgetActionReceiver.ACTION_STAR)
                    .setData("music-widget://player/star".toUri())
                    .putExtra(WidgetActionReceiver.EXTRA_URI, content.documentUri)
                    .putExtra(WidgetActionReceiver.EXTRA_ON, !content.starred)
                setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, 0, star, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
        }

        private fun mode(context: Context, action: String, on: Boolean): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java)
                .setAction(action)
                .setData("music-widget://player/$action".toUri())
                .putExtra(WidgetActionReceiver.EXTRA_ON, on)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        /**
         * Rows, by the height the launcher gives (the cells' height differs between launchers and screens). Set
         * between those of the HyperOS launcher on a Xiaomi 15, measured: one row 88 dp, two 192, three 297, four 402,
         * five 507 (a row about 105 dp); four cells across 358 dp, three 262.
         */
        private const val TWO_ROWS_DP = 140
        private const val THREE_ROWS_DP = 245
        private const val FULL_ROWS_DP = 350
        private const val FIVE_ROWS_DP = 455

        /** The empty preview's cover, as drawn: the two-row form's. */
        private const val PREVIEW_COVER_DP = 160

        /** The cover's greatest share of the width beside the texts (the layouts' weights, 45 to 55). */
        private const val COVER_SHARE = 0.45f

        /**
         * The texts' heights at a font scale of 1: codec label, title, artist and the time; the album. And the side
         * form's buttons with the room above them.
         */
        private const val TEXT_LINES_DP = 66f
        private const val ALBUM_LINE_DP = 16f
        private const val SIDE_BUTTONS_DP = 56f

        /** Four cells across: three are about 260 dp, four about 360 dp. */
        private const val FOUR_CELLS_DP = 300
    }
}
