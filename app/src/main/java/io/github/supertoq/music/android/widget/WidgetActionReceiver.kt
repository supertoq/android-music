package io.github.supertoq.music.android.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import io.github.supertoq.music.android.MusicApplication

/**
 * The widgets' taps go to the player through the app's own controller, without opening the app: the Now playing
 * widget's record plays or pauses; the Playlist widget's cassette plays its playlist (or pauses it), and goes to the
 * previous or next track while that playlist plays; the Player widget's buttons do what the player's do, and its
 * star stars the track. Not exported: only our pending intents reach it.
 */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MusicApplication
        // The process may have been started for this tap: it stays until the player has the command
        val result = goAsync()
        var finished = false
        val finish = { if (!finished) { finished = true; result.finish() } }
        app.widgets.start()
        when (intent.action) {
            // Play and Pause apart, not a toggle: after the process was killed a widget may still show the record
            // out, and a tap on it must not start anything. With nothing queued yet (the service is just
            // restoring its kept queue), Play stands and starts it
            ACTION_PLAY -> app.player.play()
            ACTION_PAUSE -> app.player.pause()
            ACTION_PREVIOUS -> app.player.previous()
            ACTION_NEXT -> app.player.next()
            // To the state the widget showed the other way, not a toggle: two quick taps leave it as the second asks
            ACTION_SHUFFLE -> app.player.setShuffle(intent.getBooleanExtra(EXTRA_ON, false))
            ACTION_REPEAT -> app.player.cycleRepeat()
            ACTION_STAR -> {
                star(app, intent, finish)
                Handler(Looper.getMainLooper()).postDelayed(finish, TIMEOUT_MS)
                return
            }
            ACTION_CASSETTE_PLAY, ACTION_CASSETTE_PREVIOUS, ACTION_CASSETTE_NEXT -> {
                cassette(app, intent, finish)
                Handler(Looper.getMainLooper()).postDelayed(finish, TIMEOUT_MS)
                return
            }
        }
        app.player.whenConnected(finish)
        // Should the player not answer, the broadcast still ends
        Handler(Looper.getMainLooper()).postDelayed(finish, TIMEOUT_MS)
    }

    /**
     * A tap on the cassette. Whether its playlist is what plays is asked of the player itself: the current item came
     * from one of the playlist's entries. Play starts the playlist when it isn't (from its first track or shuffled),
     * else pauses or goes on; Previous and Next do nothing unless it is.
     */
    private fun cassette(app: MusicApplication, intent: Intent, finish: () -> Unit) {
        val id = intent.getLongExtra(EXTRA_PLAYLIST, -1)
        val shuffle = intent.getBooleanExtra(EXTRA_SHUFFLE, false)
        val action = intent.action
        app.appScope.launch(Dispatchers.Main) {
            // In a process started for this tap the playlists and the library are still being read
            val summary = withTimeoutOrNull(LOAD_MS) {
                app.playlists.playlists.mapNotNull { list -> list?.firstOrNull { it.playlist.id == id } }.first()
            }
            if (summary == null || summary.tracks.isEmpty()) {
                finish()
                return@launch
            }
            app.player.current { entryId, playing ->
                val ours = entryId != null && entryId in summary.entryIds
                when {
                    action == ACTION_CASSETTE_PLAY && !ours -> app.player.play(summary.tracks, 0, shuffle, summary.entryIds)
                    action == ACTION_CASSETTE_PLAY -> if (playing) app.player.pause() else app.player.play()
                    action == ACTION_CASSETTE_PREVIOUS && ours -> app.player.previous()
                    action == ACTION_CASSETTE_NEXT && ours -> app.player.next()
                }
                app.player.whenConnected(finish)
            }
        }
    }

    /** The Player widget's star: stars the track (it must be in the library) or unstars it, as the player's does. */
    private fun star(app: MusicApplication, intent: Intent, finish: () -> Unit) {
        val uri = intent.getStringExtra(EXTRA_URI) ?: return finish()
        val on = intent.getBooleanExtra(EXTRA_ON, true)
        app.appScope.launch(Dispatchers.Main) {
            try {
                if (!on) app.playlists.unstar(uri)
                else withTimeoutOrNull(LOAD_MS) { app.library.playableByUri.mapNotNull { it[uri] }.first() }?.let { app.playlists.star(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The star stays as it was
            } finally {
                finish()
            }
        }
    }

    companion object {
        const val ACTION_PLAY = "io.github.supertoq.music.android.widget.PLAY"
        const val ACTION_PAUSE = "io.github.supertoq.music.android.widget.PAUSE"
        const val ACTION_CASSETTE_PLAY = "io.github.supertoq.music.android.widget.CASSETTE_PLAY"
        const val ACTION_CASSETTE_PREVIOUS = "io.github.supertoq.music.android.widget.CASSETTE_PREVIOUS"
        const val ACTION_CASSETTE_NEXT = "io.github.supertoq.music.android.widget.CASSETTE_NEXT"
        const val ACTION_PREVIOUS = "io.github.supertoq.music.android.widget.PREVIOUS"
        const val ACTION_NEXT = "io.github.supertoq.music.android.widget.NEXT"
        const val ACTION_SHUFFLE = "io.github.supertoq.music.android.widget.SHUFFLE"
        const val ACTION_REPEAT = "io.github.supertoq.music.android.widget.REPEAT"
        const val ACTION_STAR = "io.github.supertoq.music.android.widget.STAR"
        const val EXTRA_PLAYLIST = "playlist"
        const val EXTRA_URI = "uri"
        const val EXTRA_ON = "on"
        const val EXTRA_SHUFFLE = "shuffle"

        fun intent(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(context, 0, Intent(context, WidgetActionReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        private const val TIMEOUT_MS = 8_000L
        private const val LOAD_MS = 6_000L
    }
}
