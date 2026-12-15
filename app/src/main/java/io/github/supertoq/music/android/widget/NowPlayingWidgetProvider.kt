package io.github.supertoq.music.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.net.toUri
import io.github.supertoq.music.android.MainActivity
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R

/**
 * The Now playing widget: the track Music would play now, as a record sleeve – the album's cover with the record
 * sticking out on the right, a little while paused, further while playing (WidgetBitmaps.sleeve). One form at every
 * size, 2×2 by default and resizable from 2×1 to 4×2: the picture as large as the widget allows, centred. The sleeve
 * opens Now playing, the record plays or pauses; no buttons. From two rows up the sleeve carries a label with title
 * and artist. Plain RemoteViews (owner's decision: no Glance, which brings WorkManager along).
 */
class NowPlayingWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // After a restart of the device or the process there is nothing to show yet: the app's widget updater
        // connects to the player, whose kept queue gives the last track, paused
        (context.applicationContext as MusicApplication).widgets.start(redraw = true)
    }

    // Resized, or placed with its size known now: the label may come or go
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        (context.applicationContext as MusicApplication).widgets.start(redraw = true)
    }

    /** What the widget shows; [title] null when nothing plays and nothing is queued. [sleeve] is the picture. */
    class Content(val title: String?, val artist: String?, val sleeve: Bitmap, val playing: Boolean)

    companion object {
        /** The placed widgets. */
        fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NowPlayingWidgetProvider::class.java))

        /** Every placed widget shows [content]: with the label where it is two rows high or more. */
        fun update(context: Context, content: Content) {
            val manager = AppWidgetManager.getInstance(context)
            for (id in ids(context)) manager.updateAppWidget(id, views(context, content, label = tall(manager, id)))
        }

        /**
         * Whether widget [id] is two rows high or more, as the launcher's options say (every launcher fills them, also
         * those that don't report the sizes Android would choose a layout by); not said: as placed, 2×2.
         */
        private fun tall(manager: AppWidgetManager, id: Int): Boolean {
            val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            return height <= 0 || height >= TWO_ROWS_DP
        }

        /** The sleeve and its label open Now playing, the record plays or pauses. Nothing to play: both open Music. */
        private fun views(context: Context, content: Content, label: Boolean) = RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
            val empty = content.title == null
            setImageViewBitmap(R.id.widget_sleeve, content.sleeve)
            val title = content.title ?: context.getString(R.string.label_widget_nothing_playing)
            val text = if (empty) context.getString(R.string.desc_widget_tap_to_open) else content.artist.orEmpty()
            setViewVisibility(R.id.widget_label, if (label) View.VISIBLE else View.GONE)
            setTextViewText(R.id.widget_title, title)
            setTextViewText(R.id.widget_text, text)
            setViewVisibility(R.id.widget_text, if (text.isEmpty()) View.GONE else View.VISIBLE)
            val open = open(context, nowPlaying = !empty)
            setOnClickPendingIntent(R.id.widget_sleeve_zone, open)
            if (empty) {
                setOnClickPendingIntent(R.id.widget_record_zone, open)
            } else {
                setContentDescription(R.id.widget_sleeve_zone, context.getString(R.string.content_description_widget_now_playing, title, text))
                setContentDescription(R.id.widget_record_zone, context.getString(if (content.playing) R.string.content_description_pause else R.string.content_description_play))
                setOnClickPendingIntent(
                    R.id.widget_record_zone,
                    WidgetActionReceiver.intent(context, if (content.playing) WidgetActionReceiver.ACTION_PAUSE else WidgetActionReceiver.ACTION_PLAY),
                )
            }
        }

        /** Opens Music: on Now playing, or wherever it is (the Library, or the first run) when nothing plays. */
        private fun open(context: Context, nowPlaying: Boolean): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // Told apart by its address: two pending intents that differ only in extras are one, and this
                // one would trade extras with the notification's
                .setData((if (nowPlaying) "music-widget://open/now-playing" else "music-widget://open").toUri())
            if (nowPlaying) intent.putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        /** Well over one row (under about 120 dp), under two (170 dp and up). */
        private const val TWO_ROWS_DP = 140
    }
}
