package io.github.supertoq.music.android

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import io.github.supertoq.music.android.about.WhatsNew
import io.github.supertoq.music.android.ui.MusicApp
import io.github.supertoq.music.android.ui.settings.LibraryViewModel
import io.github.supertoq.music.android.ui.theme.AppBase
import io.github.supertoq.music.android.ui.theme.AppIcon
import io.github.supertoq.music.android.ui.theme.MusicTheme
import io.github.supertoq.music.android.ui.welcome.FirstRun
import io.github.supertoq.music.android.ui.welcome.WelcomeWizard

class MainActivity : ComponentActivity() {
    /** Counts requests to show now playing (the notification was tapped); the UI reacts to changes. */
    private val openNowPlaying = mutableIntStateOf(0)

    /** A playlist's page asked for by a Playlist widget: the request's number and the playlist. */
    private val openPlaylist = mutableStateOf(0 to -1L)

    /** Light icons on the black base, dark ones on the light base; the bars themselves stay transparent. */
    private fun applySystemBars(base: AppBase) {
        val style = if (base == AppBase.LIGHT) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Read once before the first frame, so a light base doesn't flash black at the start
        val preferences = (application as MusicApplication).preferences
        val initialAppearance = runBlocking { preferences.appearance.first() }
        applySystemBars(initialAppearance.base)
        // The chosen launcher icon, also after a restored backup; none chosen: the launcher keeps the one it has
        val initialIcon = runBlocking { preferences.appIcon.first() }
        initialIcon?.let { AppIcon.apply(this, it) }
        super.onCreate(savedInstanceState)
        // Picks up files added or changed since the last start, unless Manual scan only is on or the last scan was moments
        // ago (LibraryScanner.requestStartScan); not again on rotation.
        if (savedInstanceState == null) {
            val app = application as MusicApplication
            app.appScope.launch { app.scanner.requestStartScan(enabled = !app.preferences.manualScan.first()) }
            WhatsNew.recordStart(this)
            handle(intent)
        }
        setContent {
            val appearance by preferences.appearance.collectAsStateWithLifecycle(initialAppearance)
            LaunchedEffect(appearance.base) { applySystemBars(appearance.base) }
            // Chosen in Settings > Theming or restored from a backup while the app is open
            val appIcon by preferences.appIcon.collectAsStateWithLifecycle(initialIcon)
            LaunchedEffect(appIcon) { appIcon?.let { AppIcon.apply(this@MainActivity, it) } }
            MusicTheme(appearance) {
                val app = application as MusicApplication
                // The first-run wizard while there is nothing at all; decided once, kept on rotation
                var firstRun by rememberSaveable { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(Unit) {
                    if (firstRun == null) firstRun = withContext(Dispatchers.IO) { FirstRun.isNeeded(app) }
                }
                when (firstRun) {
                    null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
                    true -> {
                        val library: LibraryViewModel = viewModel { LibraryViewModel(app) }
                        WelcomeWizard(onFolderPicked = { uri ->
                            library.onFolderPicked(uri)
                            firstRun = false
                        })
                    }
                    false -> MusicApp(openNowPlaying = openNowPlaying.intValue, openPlaylist = openPlaylist.value, tintSystemBars = appearance.tintSystemBars)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true) openNowPlaying.intValue++
        val playlist = intent?.getLongExtra(EXTRA_OPEN_PLAYLIST, -1) ?: -1
        if (playlist >= 0) openPlaylist.value = openPlaylist.value.first + 1 to playlist
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "io.github.supertoq.music.android.OPEN_NOW_PLAYING"
        const val EXTRA_OPEN_PLAYLIST = "io.github.supertoq.music.android.OPEN_PLAYLIST"
    }
}
