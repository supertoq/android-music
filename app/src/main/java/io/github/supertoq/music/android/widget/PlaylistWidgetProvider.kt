package io.github.supertoq.music.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.core.net.toUri
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R

/**
 * The playlist and the way of starting it that each placed Playlist widget has, by widget id. In preferences of its
 * own and in no backup: widget ids don't survive a reinstall.
 */
class PlaylistWidgetStore(private val preferences: SharedPreferences) {
    fun get(widgetId: Int): Long? = preferences.getLong("playlist_$widgetId", -1).takeIf { it >= 0 }

    /** Whether the widget starts its playlist shuffled rather than from the first track. */
    fun shuffle(widgetId: Int): Boolean = preferences.getBoolean("shuffle_$widgetId", false)

    /** The colour of the cassette's label band (CassetteBands). */
    fun band(widgetId: Int): Int = preferences.getInt("band_$widgetId", CassetteBands.DEFAULT)

    fun put(widgetId: Int, playlistId: Long, shuffle: Boolean, band: Int) = preferences.edit {
        putLong("playlist_$widgetId", playlistId)
        putBoolean("shuffle_$widgetId", shuffle)
        putInt("band_$widgetId", band)
    }

    /** After playlists got new ids (a backup was restored): each of [widgetIds] goes on with the playlist its old one became, by [moved]. */
    fun follow(widgetIds: IntArray, moved: Map<Long, Long>) = preferences.edit {
        for (widgetId in widgetIds) {
            val old = preferences.getLong("playlist_$widgetId", -1)
            moved[old]?.let { putLong("playlist_$widgetId", it) }
        }
    }

    fun remove(widgetId: Int) = preferences.edit {
        remove("playlist_$widgetId")
        remove("shuffle_$widgetId")
        remove("band_$widgetId")
    }
}

/**
 * The Playlist widget: one playlist per widget, as a cassette with the playlist's name written on its label
 * (WidgetBitmaps.cassette), its reels turning while the playlist plays. Three tap zones side by side: previous, play
 * or pause, next. Play starts the playlist (from its first track or shuffled, as chosen when placed) unless it is what
 * plays already; then it pauses or goes on. Previous and Next act only while it plays. The playlist
 * is chosen when the widget is placed (PlaylistWidgetConfigActivity); a deleted or empty one: every zone asks again.
 * 2×2 when placed, resizable from 2×1 to 4×2; the picture as large as the widget allows, centred.
 */
class PlaylistWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        (context.applicationContext as MusicApplication).widgets.start(redraw = true)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = (context.applicationContext as MusicApplication).playlistWidgets
        appWidgetIds.forEach(store::remove)
    }

    companion object {
        fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, PlaylistWidgetProvider::class.java))

        /**
         * Widget [id] shows [cassette], its reels [turning] (the picture is then without their teeth). [playlistId]
         * null: its playlist is gone or empty, and every zone opens the choice again. [name] is what the label says,
         * for TalkBack.
         */
        fun update(context: Context, id: Int, cassette: Bitmap, turning: Boolean, name: String, playlistId: Long?, shuffle: Boolean) {
            val views = RemoteViews(context.packageName, R.layout.widget_playlist).apply {
                setImageViewBitmap(R.id.widget_cassette, cassette)
                setViewVisibility(R.id.widget_reels, if (turning) View.VISIBLE else View.GONE)
                if (playlistId == null) {
                    val choose = choose(context, id)
                    for (zone in intArrayOf(R.id.widget_zone_previous, R.id.widget_zone_play, R.id.widget_zone_next)) setOnClickPendingIntent(zone, choose)
                    setContentDescription(R.id.widget_zone_play, name)
                } else {
                    setOnClickPendingIntent(R.id.widget_zone_previous, action(context, id, WidgetActionReceiver.ACTION_CASSETTE_PREVIOUS, playlistId, shuffle))
                    setOnClickPendingIntent(R.id.widget_zone_play, action(context, id, WidgetActionReceiver.ACTION_CASSETTE_PLAY, playlistId, shuffle))
                    setOnClickPendingIntent(R.id.widget_zone_next, action(context, id, WidgetActionReceiver.ACTION_CASSETTE_NEXT, playlistId, shuffle))
                    setContentDescription(R.id.widget_zone_previous, context.getString(R.string.content_description_previous))
                    setContentDescription(R.id.widget_zone_play, context.getString(R.string.content_description_widget_cassette, name))
                    setContentDescription(R.id.widget_zone_next, context.getString(R.string.content_description_next))
                }
            }
            AppWidgetManager.getInstance(context).updateAppWidget(id, views)
        }

        private fun action(context: Context, widgetId: Int, action: String, playlistId: Long, shuffle: Boolean): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java)
                .setAction(action)
                // Told apart by its address: extras alone don't make two pending intents differ
                .setData("music-widget://cassette/$widgetId/$action".toUri())
                .putExtra(WidgetActionReceiver.EXTRA_PLAYLIST, playlistId)
                .putExtra(WidgetActionReceiver.EXTRA_SHUFFLE, shuffle)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        /** The choice of a playlist for widget [widgetId], as when it was placed. */
        private fun choose(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, PlaylistWidgetConfigActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .setData("music-widget://cassette/$widgetId/choose".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}
