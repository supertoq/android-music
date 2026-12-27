package io.github.supertoq.music.android

import android.app.Application
import android.content.res.Configuration
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.backup.BackupManager
import io.github.supertoq.music.android.data.MusicDatabase
import io.github.supertoq.music.android.equalizer.EqualizerStore
import io.github.supertoq.music.android.library.CoverCache
import io.github.supertoq.music.android.library.LibraryRepository
import io.github.supertoq.music.android.library.LibraryScanner
import io.github.supertoq.music.android.library.PlaylistRepository
import io.github.supertoq.music.android.library.PlaylistTransfer
import io.github.supertoq.music.android.output.Outputs
import io.github.supertoq.music.android.playback.BitPerfectController
import io.github.supertoq.music.android.playback.PlayerConnection
import io.github.supertoq.music.android.widget.PlayerWidgetStore
import io.github.supertoq.music.android.widget.PlaylistWidgetStore
import io.github.supertoq.music.android.widget.Widgets

class MusicApplication : Application() {
    /** Work that outlives a screen (scans); lives as long as the process. */
    val appScope = CoroutineScope(SupervisorJob())

    val database: MusicDatabase by lazy { MusicDatabase.get(this) }

    val scanner: LibraryScanner by lazy {
        LibraryScanner(contentResolver, database.libraryFolderDao(), database.trackDao(), appScope, getSharedPreferences("scanner", MODE_PRIVATE))
    }

    val library: LibraryRepository by lazy {
        LibraryRepository(database.trackDao(), scanner, preferences.skipShortSeconds, preferences.variousAsArtist, getString(R.string.label_various_artists), appScope)
    }

    val covers: CoverCache by lazy { CoverCache(this) }
    val transfer: PlaylistTransfer by lazy { PlaylistTransfer(this, playlists, database.playlistDao(), database.libraryFolderDao(), library) }
    val backup: BackupManager by lazy { BackupManager(this, getSharedPreferences("backup", MODE_PRIVATE)) }
    val equalizer: EqualizerStore by lazy { EqualizerStore(File(filesDir, "equalizer.json"), appScope) }
    val bitPerfect: BitPerfectController by lazy { BitPerfectController(this) }
    val outputs: Outputs by lazy { Outputs(this, File(filesDir, "devices.json"), appScope, preferences) }
    val playlists: PlaylistRepository by lazy { PlaylistRepository(database.playlistDao(), database.trackDao(), library, scanner, appScope) { getString(R.string.label_starred_playlist) } }

    val player: PlayerConnection by lazy { PlayerConnection(this) }

    val preferences: Preferences by lazy { Preferences(this) }

    val widgets: Widgets by lazy { Widgets(this) }

    /** Which playlist each Playlist widget holds; a file of its own ("widgets" was the earlier widgets'). */
    val playlistWidgets: PlaylistWidgetStore by lazy { PlaylistWidgetStore(getSharedPreferences("playlist_widgets", MODE_PRIVATE)) }
    val playerWidgets: PlayerWidgetStore by lazy { PlayerWidgetStore(getSharedPreferences("player_widgets", MODE_PRIVATE)) }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Dark theme, language: the widget's picture and texts are made here, so they are made again
        widgets.start(redraw = true)
    }

    override fun onCreate() {
        super.onCreate()
        // Placed widgets are kept up to date from the start of the process, whatever started it; the player
        // itself isn't started for them
        widgets.start()
        // What the Playlist widgets of earlier versions kept: their playlists, their looks
        appScope.launch(Dispatchers.IO) { deleteSharedPreferences("widgets") }
    }
}
