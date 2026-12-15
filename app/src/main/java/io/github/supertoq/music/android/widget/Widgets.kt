package io.github.supertoq.music.android.widget

import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.playback.QueueStore
import io.github.supertoq.music.android.playback.VinylCover
import io.github.supertoq.music.android.ui.theme.AppIcon

/**
 * Keeps the placed widgets up to date: on events only – the track, play or pause, the queue going empty, the
 * accent – never on a timer. Runs for the life of the process once a widget exists or one of them is used.
 *
 * Music's widgets: Now playing, a record sleeve (NowPlayingWidgetProvider), and Playlist, a cassette
 * (PlaylistWidgetProvider). One more is planned, to be followed from here like them once it exists (the widgets
 * before these were all removed with v0.6.2):
 * - Wide: four cells, modelled on the app's own player – cover, title, the transport buttons.
 */
class Widgets(private val app: MusicApplication) {
    private var nowPlaying = false
    private var playlists = false

    /** What each Playlist widget was last drawn from; in memory, so a new process draws them once more. */
    private val drawn = HashMap<Int, Any>()
    private val redraws = MutableStateFlow(0)

    /** The Playlist widget's handwriting, read once. */
    private val hand: Typeface? by lazy { runCatching { ResourcesCompat.getFont(app, R.font.caveat) }.getOrNull() }

    /** The playback service is up in this process. */
    private var playerUp = false

    /** What the Now playing widgets show, to draw them again when asked to. */
    private var nowPlayingContent: NowPlayingWidgetProvider.Content? = null

    /**
     * Starts following what the placed widgets show; a second call does nothing more, unless [redraw] asks for them to
     * be drawn again (one was placed or resized, or the theme or the language changed). Main thread only.
     */
    fun start(redraw: Boolean = false) {
        if (!nowPlaying && NowPlayingWidgetProvider.ids(app).isNotEmpty()) {
            nowPlaying = true
            followPlayer()
        }
        if (!playlists && PlaylistWidgetProvider.ids(app).isNotEmpty()) {
            playlists = true
            followPlaylists()
        }
        if (redraw) {
            nowPlayingContent?.let { NowPlayingWidgetProvider.update(app, it) }
            drawn.clear()
            redraws.value++
        }
    }

    /**
     * The playback service started – the app was opened, the widget's record tapped, a headset's key pressed.
     * From here the widget shows the player itself. Main thread only.
     */
    fun playerStarted() {
        playerUp = true
        if (nowPlaying) app.player.connect()
    }

    /**
     * A process started only to draw the widget doesn't start the player to ask what it holds: until the player
     * runs for a reason of its own, the widget shows the track it stopped on, read from the saved queue, paused.
     * A tap on the record starts it, as does opening the app.
     */
    private fun followPlayer() {
        if (playerUp) app.player.connect()
        app.appScope.launch(Dispatchers.Main) {
            val saved = withContext(Dispatchers.IO) { QueueStore(app).load() }?.currentUri
            // The accent colours the record's label: a new one draws the widget again
            val accent = app.preferences.appearance.map { it.accent1.toArgb() }.distinctUntilChanged()
            combine(app.player.connected, app.player.currentId, app.player.isPlaying, app.library.playableByUri, accent) { connected, id, playing, tracks, colour ->
                val shown = if (connected) id else saved
                Shown(shown, shown?.let(tracks::get), connected && playing, colour)
            }.distinctUntilChanged().collectLatest { shown ->
                if (shown.track == null) {
                    // Nothing queued, or a track the library hasn't listed yet. Either may be a moment's state –
                    // the service restoring its queue, the library loading – so the empty widget waits
                    delay(SETTLE_MS)
                    if (shown.id == null) show(NowPlayingWidgetProvider.Content(null, null, sleeve(null, playing = false, shown.accent), false))
                    return@collectLatest
                }
                val track = shown.track
                val side = (SLEEVE_DP * app.resources.displayMetrics.density).toInt()
                val cover = app.covers.load(track, app.covers.sizeFor(side))
                show(NowPlayingWidgetProvider.Content(track.displayTitle, track.artists.joinToString(", "), sleeve(cover, shown.playing, shown.accent), shown.playing))
            }
        }
    }

    /**
     * The record sleeve around [cover] (none: dark, with the launcher icon's note), the record's label in [accent].
     * The record is the app's own (VinylCover), drawn once per accent. Off the main thread, as every widget picture.
     */
    private suspend fun sleeve(cover: Bitmap?, playing: Boolean, accent: Int): Bitmap = withContext(Dispatchers.Default) {
        val side = (SLEEVE_DP * app.resources.displayMetrics.density).toInt()
        val note = if (cover == null) ContextCompat.getDrawable(app, AppIcon.current(app).foreground) else null
        WidgetBitmaps.sleeve(cover, VinylCover.get(accent), playing, side, note)
    }

    private fun show(content: NowPlayingWidgetProvider.Content) {
        nowPlayingContent = content
        NowPlayingWidgetProvider.update(app, content)
    }

    /**
     * Each Playlist widget's cassette: drawn again when its playlist is renamed, emptied or deleted, or when the tape
     * moves – another track of it plays, or it starts or stops being what plays.
     */
    private fun followPlaylists() {
        app.appScope.launch(Dispatchers.Main) {
            // Which playlist entry plays, and how far through the queue: the tape's place on the reels
            val tape = combine(app.player.state.map { it.currentEntryId }.distinctUntilChanged(), app.player.queue) { entry, queue ->
                entry to (if (queue.items.size > 1 && queue.current >= 0) queue.current.toFloat() / (queue.items.size - 1) else 0f)
            }
            combine(app.playlists.playlists.filterNotNull(), tape, redraws) { list, playing, _ -> list to playing }.collectLatest { (list, playing) ->
                // Edits come in bursts, and the library's first reading after the playlists'
                delay(PLAYLIST_SETTLE_MS)
                val (entry, progress) = playing
                for (id in PlaylistWidgetProvider.ids(app)) {
                    val playlistId = app.playlistWidgets.get(id) ?: continue
                    val summary = list.firstOrNull { it.playlist.id == playlistId }
                    val ours = summary != null && entry != null && entry in summary.entryIds
                    val name = summary?.playlist?.name ?: app.getString(R.string.label_widget_playlist_deleted)
                    val tapeAt = if (ours) progress else 0f
                    // Drawn again only when what it shows is different
                    val key = listOf(name, summary?.tracks?.isNotEmpty(), (tapeAt * 100).toInt())
                    if (drawn[id] == key) continue
                    val shuffle = app.playlistWidgets.shuffle(id)
                    val cassette = withContext(Dispatchers.Default) {
                        WidgetBitmaps.cassette(name, tapeAt, (CASSETTE_DP * app.resources.displayMetrics.density).toInt(), hand)
                    }
                    PlaylistWidgetProvider.update(app, id, cassette, name, summary?.takeIf { it.tracks.isNotEmpty() }?.playlist?.id, shuffle)
                    drawn[id] = key
                }
            }
        }
    }

    private data class Shown(val id: String?, val track: LibraryTrack?, val playing: Boolean, val accent: Int)

    private companion object {
        const val SETTLE_MS = 3_000L

        /**
         * The sleeve as drawn: larger than it shows on most launchers, which scale it down. The widget's picture has
         * its own size (it can't grow beyond it), so up to 4×2 it is large enough to fill the widget's height.
         */
        const val SLEEVE_DP = 200

        /** The cassette as drawn, 300 × 192 dp: as the sleeve, larger than most launchers show it. */
        const val CASSETTE_DP = 300
        const val PLAYLIST_SETTLE_MS = 400L
    }
}
