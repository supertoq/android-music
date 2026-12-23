package io.github.supertoq.music.android.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.supertoq.music.android.R

/** Navigation bar destinations; each keeps its own back stack. */
enum class Tab(val root: Screen, @param:StringRes val label: Int, @param:DrawableRes val icon: Int, @param:DrawableRes val selectedIcon: Int) {
    LIBRARY(Screen.Library, R.string.label_nav_library, R.drawable.ic_library_music, R.drawable.ic_library_music_filled),
    SEARCH(Screen.Search, R.string.label_nav_search, R.drawable.ic_search, R.drawable.ic_search_filled),
    SETTINGS(Screen.Settings, R.string.label_nav_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
}

@Serializable
sealed interface Screen : NavKey {
    @Serializable data object Library : Screen
    @Serializable data class Album(val key: String) : Screen
    @Serializable data class Artist(val name: String) : Screen
    /** An artist's Show all; an empty [name] (Artists.NONE): the tracks without an artist. */
    @Serializable data class ArtistTracks(val name: String) : Screen
    /** An artist's Most played, Recently played or Appears on ([kind]: ArtistList's name). */
    @Serializable data class ArtistList(val name: String, val kind: String) : Screen
    /** A genre's page ([key]: Genres.key of its name, empty for the tracks without a genre). */
    @Serializable data class Genre(val key: String) : Screen
    @Serializable data class Playlist(val id: Long) : Screen
    @Serializable data object Search : Screen
    @Serializable data object Settings : Screen
    @Serializable data object SettingsLibrary : Screen
    @Serializable data class SettingsFolder(val treeUri: String) : Screen
    @Serializable data object SettingsAbout : Screen
    @Serializable data object SettingsPlayback : Screen
    @Serializable data object SettingsLicenses : Screen
    @Serializable data object SettingsLanguage : Screen
    @Serializable data object SettingsAppearance : Screen
    @Serializable data object SettingsDisplayBehavior : Screen
    @Serializable data object SettingsLyrics : Screen
    @Serializable data object SettingsReset : Screen
    @Serializable data object SettingsWhatsNew : Screen
    @Serializable data object SettingsLicense : Screen
    @Serializable data object SettingsLibraryViews : Screen
    @Serializable data object SettingsBackup : Screen
    @Serializable data object SettingsEqualizer : Screen
    /** The equalizer opened from a device's page: for that device alone. */
    @Serializable data object SettingsDeviceEqualizer : Screen
    @Serializable data object SettingsOutput : Screen
    @Serializable data class SettingsDevice(val key: String) : Screen
    /** A device's crossfeed, opened from its page. */
    @Serializable data class SettingsDeviceCrossfeed(val key: String) : Screen
    @Serializable data class SettingsDevicePreset(val key: String) : Screen
}
