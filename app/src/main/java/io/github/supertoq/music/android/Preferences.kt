package io.github.supertoq.music.android

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import io.github.supertoq.music.android.backup.BackupSettings
import io.github.supertoq.music.android.library.AlbumSort
import io.github.supertoq.music.android.library.PlaylistFormat
import io.github.supertoq.music.android.library.PlaylistSort
import io.github.supertoq.music.android.library.TrackSort
import io.github.supertoq.music.android.playback.GainSettings
import io.github.supertoq.music.android.playback.ReplayGainMode
import io.github.supertoq.music.android.ui.library.LibraryView
import io.github.supertoq.music.android.ui.player.FormatLabelPosition
import io.github.supertoq.music.android.ui.player.VolumeSliderStyle
import io.github.supertoq.music.android.ui.theme.AppBase
import io.github.supertoq.music.android.ui.theme.AppIcon
import io.github.supertoq.music.android.ui.theme.AppearanceSettings
import io.github.supertoq.music.android.ui.theme.LauncherIcon

private val Context.settings by preferencesDataStore("settings")

private const val LAST_USED = "LAST_USED"

/**
 * The lyrics' text size (a factor of the normal one) and the opacity of their background, as Settings > Lyrics offers
 * them: in steps of [LYRICS_STEP] (10 %), five each
 */
val LYRICS_TEXT_SCALE_RANGE = 0.7f..1.1f
const val LYRICS_TEXT_SCALE_DEFAULT = 0.9f
val LYRICS_OPACITY_RANGE = 0.5f..0.9f
const val LYRICS_OPACITY_DEFAULT = 0.7f
const val LYRICS_STEP = 0.1f

/** A lyrics value within [range] and on its 10 % steps (a value stored by an earlier version may lie between or beyond them). */
fun lyricsStep(value: Float, range: ClosedFloatingPointRange<Float>): Float =
    (Math.round(value / LYRICS_STEP) / (1f / LYRICS_STEP)).coerceIn(range)

/** Settings > Interface and behavior > Now playing swipe: 1 soft … 5 exact. */
val SHEET_FOLLOW_STEPS = 1..5
const val SHEET_FOLLOW_DEFAULT = 3

/** Settings > Interface and behavior > Codec label: the opacity of the label's black backdrop, in percent. */
val FORMAT_LABEL_OPACITY_RANGE = 0..100
const val FORMAT_LABEL_OPACITY_DEFAULT = 72

/**
 * Settings > Interface and behavior > Player text size, in percent: title, artist, album and codec label together, only
 * as far
 * as there is room below the cover (the player measures it) and never beyond the end of this range.
 */
val PLAYER_TEXT_SCALE_RANGE = 100..130

/** How many folders besides the album's own can be searched for .lrc files (prepared, not offered yet). */
const val MAX_LYRICS_FOLDERS = 2

/** Skip short files: Off, 10, 30 or 60 s. */
val SKIP_SHORT_CHOICES = listOf(0, 10, 30, 60)

/** DSD is played as PCM at 88.2 or 176.4 kHz (streams based on 48 kHz get 96 or 192 kHz). */
val DSD_PCM_RATES = listOf(88_200, 176_400)

/** Choices the user made in the UI that outlive the process (app-private, not backed up). */
class Preferences(private val context: Context) {
    private val formatLabelPositionKey = stringPreferencesKey("format_label_position")

    // How closely the now playing sheet follows the finger: a step of SHEET_FOLLOW_STEPS, 1 soft to 5 exact
    private val sheetFollowKey = intPreferencesKey("sheet_follow")

    val sheetFollow: Flow<Int> = context.settings.data.map { (it[sheetFollowKey] ?: SHEET_FOLLOW_DEFAULT).coerceIn(SHEET_FOLLOW_STEPS) }

    suspend fun setSheetFollow(step: Int) = context.settings.edit { it[sheetFollowKey] = step.coerceIn(SHEET_FOLLOW_STEPS) }

    private val formatLabelOpacityKey = intPreferencesKey("format_label_opacity")

    // This device's own: neither in a backup nor touched by a restore
    private val playerTextScaleKey = intPreferencesKey("player_text_scale")
    private val playerTextRoomKey = intPreferencesKey("player_text_room")

    /** The player text size chosen, in percent (PLAYER_TEXT_SCALE_RANGE); 100 by default. */
    val playerTextScale: Flow<Int> = context.settings.data.map {
        (it[playerTextScaleKey] ?: PLAYER_TEXT_SCALE_RANGE.first).coerceIn(PLAYER_TEXT_SCALE_RANGE)
    }

    suspend fun setPlayerTextScale(percent: Int) = context.settings.edit { it[playerTextScaleKey] = percent.coerceIn(PLAYER_TEXT_SCALE_RANGE) }

    /**
     * How far the player's text could grow on this device, in percent, as the player last measured it (null until it was
     * open once): 100 when there is no room below the cover. Not a setting; kept by Restore defaults.
     */
    val playerTextRoom: Flow<Int?> = context.settings.data.map { it[playerTextRoomKey] }

    suspend fun setPlayerTextRoom(percent: Int) = context.settings.edit { it[playerTextRoomKey] = percent }

    /** How opaque the codec label's black backdrop is, in percent (FORMAT_LABEL_OPACITY_RANGE). */
    val formatLabelOpacity: Flow<Int> = context.settings.data.map {
        (it[formatLabelOpacityKey] ?: FORMAT_LABEL_OPACITY_DEFAULT).coerceIn(FORMAT_LABEL_OPACITY_RANGE)
    }

    suspend fun setFormatLabelOpacity(percent: Int) = context.settings.edit { it[formatLabelOpacityKey] = percent.coerceIn(FORMAT_LABEL_OPACITY_RANGE) }

    /** Where the player page shows the file's format: between cover and title (the default) or over the cover. */
    val formatLabelPosition: Flow<FormatLabelPosition> = context.settings.data.map { prefs ->
        prefs[formatLabelPositionKey]?.let { name -> FormatLabelPosition.entries.firstOrNull { it.name == name } } ?: FormatLabelPosition.ABOVE_TITLE
    }

    suspend fun setFormatLabelPosition(position: FormatLabelPosition) = context.settings.edit { it[formatLabelPositionKey] = position.name }

    private val lyricsEnabledKey = booleanPreferencesKey("lyrics_enabled")

    /** Settings > Lyrics, the switch at the top: off hides the lyrics in the track's menu and stops the search for files. */
    val lyricsEnabled: Flow<Boolean> = context.settings.data.map { it[lyricsEnabledKey] ?: false }

    suspend fun setLyricsEnabled(enabled: Boolean) = context.settings.edit { it[lyricsEnabledKey] = enabled }

    private val lyricsTextScaleKey = floatPreferencesKey("lyrics_text_scale")
    private val lyricsOpacityKey = floatPreferencesKey("lyrics_opacity")
    private val lyricsFoldersKey = stringPreferencesKey("lyrics_folders")

    /** Settings > Lyrics: the size of the lyrics' text as a factor of the normal one. */
    val lyricsTextScale: Flow<Float> = context.settings.data.map { lyricsStep(it[lyricsTextScaleKey] ?: LYRICS_TEXT_SCALE_DEFAULT, LYRICS_TEXT_SCALE_RANGE) }

    suspend fun setLyricsTextScale(scale: Float) = context.settings.edit { it[lyricsTextScaleKey] = lyricsStep(scale, LYRICS_TEXT_SCALE_RANGE) }

    /** Settings > Lyrics: how opaque the background of the lyrics over the cover is. */
    val lyricsOpacity: Flow<Float> = context.settings.data.map { lyricsStep(it[lyricsOpacityKey] ?: LYRICS_OPACITY_DEFAULT, LYRICS_OPACITY_RANGE) }

    suspend fun setLyricsOpacity(opacity: Float) = context.settings.edit { it[lyricsOpacityKey] = lyricsStep(opacity, LYRICS_OPACITY_RANGE) }

    /**
     * Prepared for a later version (Settings > Lyrics shows no way to add one yet): the folders to look for .lrc files in
     * besides the album's own, up to [MAX_LYRICS_FOLDERS] tree addresses, in the order they are searched.
     */
    val lyricsFolders: Flow<List<String>> = context.settings.data.map { prefs ->
        prefs[lyricsFoldersKey]?.lines()?.filter { it.isNotBlank() }?.take(MAX_LYRICS_FOLDERS) ?: emptyList()
    }

    suspend fun setLyricsFolders(treeUris: List<String>) = context.settings.edit {
        if (treeUris.isEmpty()) it.remove(lyricsFoldersKey) else it[lyricsFoldersKey] = treeUris.take(MAX_LYRICS_FOLDERS).joinToString("\n")
    }

    private val appearanceBaseKey = stringPreferencesKey("appearance_base")
    private val appearanceAccent1Key = intPreferencesKey("appearance_accent1")
    private val appearanceAccent2Key = intPreferencesKey("appearance_accent2")
    private val tintSystemBarsKey = booleanPreferencesKey("tint_system_bars")

    /** Settings > Theming: the base (black or light) and the two accents; black and orange by default, the second accent white (black on light). */
    val appearance: Flow<AppearanceSettings> = context.settings.data.map { prefs ->
        val default = AppearanceSettings()
        AppearanceSettings(
            base = prefs[appearanceBaseKey]?.let { name -> AppBase.entries.firstOrNull { it.name == name } } ?: default.base,
            accent1 = prefs[appearanceAccent1Key]?.let { Color(it) } ?: default.accent1,
            accent2 = prefs[appearanceAccent2Key]?.let { Color(it) },
            tintSystemBars = prefs[tintSystemBarsKey] ?: default.tintSystemBars,
        )
    }

    suspend fun setAppearanceBase(base: AppBase) = context.settings.edit { it[appearanceBaseKey] = base.name }

    suspend fun setTintSystemBars(on: Boolean) = context.settings.edit { it[tintSystemBarsKey] = on }

    private val appIconKey = stringPreferencesKey("app_icon")

    /** Settings > Theming > App icon: null until one is chosen (the launcher then keeps the icon it has). */
    val appIcon: Flow<LauncherIcon?> = context.settings.data.map { prefs ->
        prefs[appIconKey]?.let { name -> LauncherIcon.entries.firstOrNull { it.name == name } }
    }

    suspend fun setAppIcon(icon: LauncherIcon) = context.settings.edit { it[appIconKey] = icon.name }

    suspend fun setAppearanceAccent1(color: Color) = context.settings.edit { it[appearanceAccent1Key] = color.toArgb() }

    suspend fun setAppearanceAccent2(color: Color) = context.settings.edit { it[appearanceAccent2Key] = color.toArgb() }

    /** The second accent back to "automatic": the base's own default. */
    suspend fun clearAppearanceAccent2() = context.settings.edit { it.remove(appearanceAccent2Key) }

    /** Both accents back to their defaults; the base stays. */
    suspend fun resetAppearanceColors() = context.settings.edit {
        it.remove(appearanceAccent1Key)
        it.remove(appearanceAccent2Key)
    }

    /** Back to the defaults: black, orange, and the base's own second accent. */
    suspend fun resetAppearance() = context.settings.edit {
        it.remove(appearanceBaseKey)
        it.remove(appearanceAccent1Key)
        it.remove(appearanceAccent2Key)
        it.remove(tintSystemBarsKey)
    }

    private val albumSortKey = stringPreferencesKey("album_sort")

    val albumSort: Flow<AlbumSort> = context.settings.data.map { prefs ->
        prefs[albumSortKey]?.let { name -> AlbumSort.entries.firstOrNull { it.name == name } } ?: AlbumSort.ALBUM_ARTIST
    }

    suspend fun setAlbumSort(sort: AlbumSort) {
        context.settings.edit { it[albumSortKey] = sort.name }
    }

    private val albumsAsListKey = booleanPreferencesKey("albums_as_list")

    /** The Albums view as a list instead of the grid; the list by default. */
    val albumsAsList: Flow<Boolean> = context.settings.data.map { it[albumsAsListKey] ?: true }

    suspend fun setAlbumsAsList(on: Boolean) = context.settings.edit { it[albumsAsListKey] = on }

    private val trackSortKey = stringPreferencesKey("track_sort")

    val trackSort: Flow<TrackSort> = context.settings.data.map { prefs ->
        prefs[trackSortKey]?.let { name -> TrackSort.entries.firstOrNull { it.name == name } } ?: TrackSort.TITLE
    }

    suspend fun setTrackSort(sort: TrackSort) {
        context.settings.edit { it[trackSortKey] = sort.name }
    }

    private val playlistSortKey = stringPreferencesKey("playlist_sort")

    val playlistSort: Flow<PlaylistSort> = context.settings.data.map { prefs ->
        prefs[playlistSortKey]?.let { name -> PlaylistSort.entries.firstOrNull { it.name == name } } ?: PlaylistSort.RECENTLY_CHANGED
    }

    suspend fun setPlaylistSort(sort: PlaylistSort) = context.settings.edit { it[playlistSortKey] = sort.name }

    private val exportFormatKey = stringPreferencesKey("playlist_export_format")

    /** The last format chosen in the export dialog (§10). */
    val exportFormat: Flow<PlaylistFormat> = context.settings.data.map { prefs ->
        prefs[exportFormatKey]?.let { name -> PlaylistFormat.entries.firstOrNull { it.name == name } } ?: PlaylistFormat.M3U8
    }

    suspend fun setExportFormat(format: PlaylistFormat) = context.settings.edit { it[exportFormatKey] = format.name }

    /**
     * Restore defaults (Settings > Reset): every setting of this store back to its default. Nothing
     * else lives here (What's new keeps its own preferences, playlists the database) but the last
     * used Library view, which is a memory, not a setting, and stays.
     */
    suspend fun restoreDefaults() = context.settings.edit { prefs ->
        val lastView = prefs[lastViewKey]
        // A measurement, not a setting
        val playerTextRoom = prefs[playerTextRoomKey]
        prefs.clear()
        lastView?.let { prefs[lastViewKey] = it }
        playerTextRoom?.let { prefs[playerTextRoomKey] = it }
    }

    /** The settings a backup carries (SPEC-settings-v2 §7.2): everything in this store but the last used view. */
    suspend fun backupSettings(): BackupSettings {
        val prefs = context.settings.data.first()
        return BackupSettings(
            sorts = BackupSettings.Sorts(albums = prefs[albumSortKey], tracks = prefs[trackSortKey], playlists = prefs[playlistSortKey]),
            libraryViews = BackupSettings.LibraryViews(
                order = prefs[viewOrderKey]?.let { LibraryView.order(it).map(LibraryView::name) }.orEmpty(),
                opensOn = prefs[startViewKey],
                variousAsArtist = prefs[variousAsArtistKey],
                appearsOnPage = prefs[appearsOnPageKey],
            ),
            playback = BackupSettings.Playback(
                replayGain = prefs[gainModeKey],
                preampDb = prefs[preampKey],
                preventClipping = prefs[preventClippingKey],
                dsdPcmRate = prefs[dsdPcmRateKey],
                dsdBoost = prefs[dsdBoostKey],
                countPlays = prefs[countPlaysKey],
                softPause = prefs[softPauseKey],
                muteInvalidAudio = prefs[sampleGuardKey],
            ),
            exportFormat = prefs[exportFormatKey],
            skipShorterThanSeconds = prefs[skipShortKey] ?: 0,
            manualScan = prefs[manualScanKey],
            artistsWithAlbumsOnly = prefs[artistsWithAlbumsKey],
            albumsAsList = prefs[albumsAsListKey],
            appearance = BackupSettings.Appearance(
                theme = prefs[appearanceBaseKey],
                accentColor = prefs[appearanceAccent1Key]?.let(::hexOf),
                inMusicColor = prefs[appearanceAccent2Key]?.let(::hexOf),
                codecLabel = prefs[formatLabelPositionKey],
                // The icon the launcher shows, also while none was chosen here
                appIcon = prefs[appIconKey] ?: AppIcon.current(context).name,
                codecLabelOpacity = prefs[formatLabelOpacityKey],
                sheetFollow = prefs[sheetFollowKey],
                seekBarAccent = prefs[seekBarAccentKey],
                tintSystemBars = prefs[tintSystemBarsKey],
                equalizerInSettings = prefs[equalizerInSettingsKey],
                pageCovers = prefs[pageCoversKey],
                volumeSlider = prefs[volumeSliderKey],
                coverStar = prefs[coverStarKey],
                volumeTicks = prefs[volumeTicksKey],
                queueSwipe = prefs[queueSwipeKey],
            ),
            lyrics = BackupSettings.Lyrics(enabled = prefs[lyricsEnabledKey], textScale = prefs[lyricsTextScaleKey], opacity = prefs[lyricsOpacityKey]),
        )
    }

    /** "#RRGGBB" of a stored colour. */
    private fun hexOf(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    /** The stored colour for "#RRGGBB", or null for anything else. */
    private fun colorOf(hex: String?): Int? =
        hex?.takeIf { Regex("#[0-9A-Fa-f]{6}").matches(it) }?.let { (0xFF000000L or it.drop(1).toLong(16)).toInt() }

    /**
     * Restore from backup: the backup's settings replace these; what it lacks or doesn't know (a
     * name from a later version) goes back to the default, as the readers above treat it.
     */
    suspend fun restoreSettings(backup: BackupSettings) = context.settings.edit { prefs ->
        val lastView = prefs[lastViewKey]
        // The player text size and the room measured for it belong to this device: a backup doesn't carry them
        val playerTextBefore = prefs[playerTextScaleKey] to prefs[playerTextRoomKey]
        // A backup from before the Albums list option doesn't touch it
        val albumsAsListBefore = if (backup.albumsAsList == null) prefs[albumsAsListKey] else null
        // A backup from before Manual scan only doesn't touch it
        val manualScanBefore = if (backup.manualScan == null) prefs[manualScanKey] else null
        // Nor one from before Treat Various artists as an artist name
        val variousAsArtistBefore = if (backup.libraryViews.variousAsArtist == null) prefs[variousAsArtistKey] else null
        // Nor one from before Show Appears on as a separate page
        val appearsOnPageBefore = if (backup.libraryViews.appearsOnPage == null) prefs[appearsOnPageKey] else null
        // A backup from before Appearance doesn't touch it
        val appearanceBefore = if (backup.appearance == null) {
            Triple(prefs[appearanceBaseKey], prefs[appearanceAccent1Key] to prefs[appearanceAccent2Key], prefs[formatLabelPositionKey])
        } else null
        val sheetFollowBefore = if (backup.appearance == null) prefs[sheetFollowKey] else null
        val formatLabelOpacityBefore = if (backup.appearance == null) prefs[formatLabelOpacityKey] else null
        val appIconBefore = if (backup.appearance?.appIcon == null) prefs[appIconKey] else null
        val seekBarAccentBefore = if (backup.appearance == null) prefs[seekBarAccentKey] else null
        val tintSystemBarsBefore = if (backup.appearance == null) prefs[tintSystemBarsKey] else null
        val equalizerInSettingsBefore = if (backup.appearance == null) prefs[equalizerInSettingsKey] else null
        val pageCoversBefore = if (backup.appearance == null) prefs[pageCoversKey] else null
        val volumeSliderBefore = if (backup.appearance == null) prefs[volumeSliderKey] else null
        val coverStarBefore = if (backup.appearance == null) prefs[coverStarKey] else null
        val volumeTicksBefore = if (backup.appearance == null) prefs[volumeTicksKey] else null
        val queueSwipeBefore = if (backup.appearance == null) prefs[queueSwipeKey] else null
        // A backup carries the lyrics switch, text size and opacity (each only once it was added): what it lacks is left as it is,
        // and so are the extra lyrics folders, which belong to this phone's storage
        val lyricsBefore = listOf(prefs[lyricsTextScaleKey], prefs[lyricsOpacityKey], prefs[lyricsFoldersKey], prefs[lyricsEnabledKey])
        prefs.clear()
        lastView?.let { prefs[lastViewKey] = it }
        playerTextBefore.first?.let { prefs[playerTextScaleKey] = it }
        playerTextBefore.second?.let { prefs[playerTextRoomKey] = it }
        (backup.lyrics?.textScale?.let { lyricsStep(it, LYRICS_TEXT_SCALE_RANGE) } ?: lyricsBefore[0] as Float?)?.let { prefs[lyricsTextScaleKey] = it }
        (backup.lyrics?.opacity?.let { lyricsStep(it, LYRICS_OPACITY_RANGE) } ?: lyricsBefore[1] as Float?)?.let { prefs[lyricsOpacityKey] = it }
        (lyricsBefore[2] as String?)?.let { prefs[lyricsFoldersKey] = it }
        (backup.lyrics?.enabled ?: lyricsBefore[3] as Boolean?)?.let { prefs[lyricsEnabledKey] = it }
        (backup.albumsAsList ?: albumsAsListBefore)?.let { prefs[albumsAsListKey] = it }
        (backup.manualScan ?: manualScanBefore)?.let { prefs[manualScanKey] = it }
        (backup.libraryViews.variousAsArtist ?: variousAsArtistBefore)?.let { prefs[variousAsArtistKey] = it }
        (backup.libraryViews.appearsOnPage ?: appearsOnPageBefore)?.let { prefs[appearsOnPageKey] = it }
        if (appearanceBefore != null) {
            appearanceBefore.first?.let { prefs[appearanceBaseKey] = it }
            appearanceBefore.second.first?.let { prefs[appearanceAccent1Key] = it }
            appearanceBefore.second.second?.let { prefs[appearanceAccent2Key] = it }
            appearanceBefore.third?.let { prefs[formatLabelPositionKey] = it }
        }
        sheetFollowBefore?.let { prefs[sheetFollowKey] = it }
        formatLabelOpacityBefore?.let { prefs[formatLabelOpacityKey] = it }
        appIconBefore?.let { prefs[appIconKey] = it }
        seekBarAccentBefore?.let { prefs[seekBarAccentKey] = it }
        tintSystemBarsBefore?.let { prefs[tintSystemBarsKey] = it }
        equalizerInSettingsBefore?.let { prefs[equalizerInSettingsKey] = it }
        pageCoversBefore?.let { prefs[pageCoversKey] = it }
        volumeSliderBefore?.let { prefs[volumeSliderKey] = it }
        coverStarBefore?.let { prefs[coverStarKey] = it }
        volumeTicksBefore?.let { prefs[volumeTicksKey] = it }
        queueSwipeBefore?.let { prefs[queueSwipeKey] = it }
        backup.appearance?.let { appearance ->
            appearance.theme?.takeIf { name -> AppBase.entries.any { it.name == name } }?.let { prefs[appearanceBaseKey] = it }
            colorOf(appearance.accentColor)?.let { prefs[appearanceAccent1Key] = it }
            colorOf(appearance.inMusicColor)?.let { prefs[appearanceAccent2Key] = it }
            appearance.codecLabel?.takeIf { name -> FormatLabelPosition.entries.any { it.name == name } }?.let { prefs[formatLabelPositionKey] = it }
            appearance.sheetFollow?.takeIf { it in SHEET_FOLLOW_STEPS }?.let { prefs[sheetFollowKey] = it }
            appearance.appIcon?.takeIf { name -> LauncherIcon.entries.any { it.name == name } }?.let { prefs[appIconKey] = it }
            appearance.codecLabelOpacity?.takeIf { it in FORMAT_LABEL_OPACITY_RANGE }?.let { prefs[formatLabelOpacityKey] = it }
            appearance.seekBarAccent?.let { prefs[seekBarAccentKey] = it }
            appearance.tintSystemBars?.let { prefs[tintSystemBarsKey] = it }
            appearance.equalizerInSettings?.let { prefs[equalizerInSettingsKey] = it }
            appearance.pageCovers?.let { prefs[pageCoversKey] = it }
            appearance.volumeSlider?.takeIf { name -> VolumeSliderStyle.entries.any { it.name == name } }?.let { prefs[volumeSliderKey] = it }
            appearance.coverStar?.let { prefs[coverStarKey] = it }
            appearance.volumeTicks?.let { prefs[volumeTicksKey] = it }
            appearance.queueSwipe?.let { prefs[queueSwipeKey] = it }
        }
        backup.sorts.albums?.let { prefs[albumSortKey] = it }
        backup.sorts.tracks?.let { prefs[trackSortKey] = it }
        backup.sorts.playlists?.let { prefs[playlistSortKey] = it }
        if (backup.libraryViews.order.isNotEmpty()) prefs[viewOrderKey] = backup.libraryViews.order.joinToString(",")
        backup.libraryViews.opensOn?.let { prefs[startViewKey] = it }
        backup.playback.replayGain?.let { prefs[gainModeKey] = it }
        backup.playback.preampDb?.let { prefs[preampKey] = it }
        backup.playback.preventClipping?.let { prefs[preventClippingKey] = it }
        backup.playback.dsdBoost?.let { prefs[dsdBoostKey] = it }
        backup.playback.countPlays?.let { prefs[countPlaysKey] = it }
        backup.playback.softPause?.let { prefs[softPauseKey] = it }
        backup.playback.muteInvalidAudio?.let { prefs[sampleGuardKey] = it }
        backup.playback.dsdPcmRate?.takeIf { it in DSD_PCM_RATES }?.let { prefs[dsdPcmRateKey] = it }
        backup.exportFormat?.let { prefs[exportFormatKey] = it }
        backup.artistsWithAlbumsOnly?.let { prefs[artistsWithAlbumsKey] = it }
        backup.skipShorterThanSeconds.takeIf { it in SKIP_SHORT_CHOICES && it != 0 }?.let { prefs[skipShortKey] = it }
    }

    /** Whether any setting was ever stored (the first run has none). */
    suspend fun hasAnySetting(): Boolean = context.settings.data.first().asMap().keys.any { it != lastViewKey }

    private val artistsWithAlbumsKey = booleanPreferencesKey("artists_with_albums_only")

    /** The Artists view lists only artists with an album of their own; on by default. */
    val artistsWithAlbumsOnly: Flow<Boolean> = context.settings.data.map { it[artistsWithAlbumsKey] ?: true }

    suspend fun setArtistsWithAlbumsOnly(on: Boolean) = context.settings.edit { it[artistsWithAlbumsKey] = on }

    private val variousAsArtistKey = booleanPreferencesKey("various_as_artist")

    /**
     * Settings › Library views › Treat Various artists as an artist name: the tags that only say "Various artists"
     * are one artist, with the albums so tagged as their own; off by default, when such an album artist tag names
     * no one.
     */
    val variousAsArtist: Flow<Boolean> = context.settings.data.map { it[variousAsArtistKey] ?: false }

    suspend fun setVariousAsArtist(on: Boolean) = context.settings.edit { it[variousAsArtistKey] = on }

    private val appearsOnPageKey = booleanPreferencesKey("appears_on_page")

    /**
     * Settings › Library views › Show Appears on as a separate page: on an artist's page a row leads to their
     * appearances on others' albums (on by default); off, they are listed under the artist's own albums.
     */
    val appearsOnPage: Flow<Boolean> = context.settings.data.map { it[appearsOnPageKey] ?: true }

    suspend fun setAppearsOnPage(on: Boolean) = context.settings.edit { it[appearsOnPageKey] = on }

    private val skipShortKey = intPreferencesKey("skip_short_seconds")

    /** Files shorter than this many seconds stay out of the library (SPEC-settings-v2 §5.2); 0 = off, the default. */
    val skipShortSeconds: Flow<Int> = context.settings.data.map { prefs -> prefs[skipShortKey]?.takeIf { it in SKIP_SHORT_CHOICES } ?: 0 }

    suspend fun setSkipShortSeconds(seconds: Int) = context.settings.edit { it[skipShortKey] = seconds }

    private val manualScanKey = booleanPreferencesKey("manual_scan")

    /**
     * Settings > Music folders > Manual scan only: on, opening the app doesn't look for new and
     * changed files, only Scan now and adding or removing a folder scan; off by default, so the app scans at each start.
     */
    val manualScan: Flow<Boolean> = context.settings.data.map { it[manualScanKey] ?: false }

    suspend fun setManualScan(on: Boolean) = context.settings.edit { it[manualScanKey] = on }

    private val viewOrderKey = stringPreferencesKey("library_view_order")
    private val startViewKey = stringPreferencesKey("library_start_view")
    private val lastViewKey = stringPreferencesKey("library_last_view")

    /** The order of the Library's views (SPEC-settings-v2 §4.1). */
    val viewOrder: Flow<List<LibraryView>> = context.settings.data.map { LibraryView.order(it[viewOrderKey]) }

    suspend fun setViewOrder(order: List<LibraryView>) = context.settings.edit { it[viewOrderKey] = LibraryView.save(order) }

    /**
     * The view the Library opens on: one of the four, or null for Last used (§4.2); Albums by default, and for a view
     * not shown (Tracks, saved before Genres took its place).
     */
    val startView: Flow<LibraryView?> = context.settings.data.map { prefs ->
        when (val name = prefs[startViewKey]) {
            null -> LibraryView.ALBUMS
            LAST_USED -> null
            else -> LibraryView.shownNamed(name) ?: LibraryView.ALBUMS
        }
    }

    suspend fun setStartView(view: LibraryView?) = context.settings.edit { it[startViewKey] = view?.name ?: LAST_USED }

    /** The view the Library showed last, for Last used; null for a view not shown any more. */
    val lastView: Flow<LibraryView?> = context.settings.data.map { prefs -> LibraryView.shownNamed(prefs[lastViewKey]) }

    suspend fun setLastView(view: LibraryView) = context.settings.edit { it[lastViewKey] = view.name }

    private val gainModeKey = stringPreferencesKey("replaygain_mode")
    private val preampKey = floatPreferencesKey("replaygain_preamp_db")
    private val preventClippingKey = booleanPreferencesKey("replaygain_prevent_clipping")

    val gain: Flow<GainSettings> = context.settings.data.map { prefs ->
        GainSettings(
            mode = prefs[gainModeKey]?.let { name -> ReplayGainMode.entries.firstOrNull { it.name == name } } ?: ReplayGainMode.OFF,
            preampDb = prefs[preampKey] ?: -6f,
            preventClipping = prefs[preventClippingKey] ?: true,
        )
    }

    suspend fun setGainMode(mode: ReplayGainMode) = context.settings.edit { it[gainModeKey] = mode.name }

    suspend fun setPreamp(db: Float) = context.settings.edit { it[preampKey] = db }

    suspend fun setPreventClipping(on: Boolean) = context.settings.edit { it[preventClippingKey] = on }

    private val bitPerfectKey = booleanPreferencesKey("bit_perfect_output")

    /**
     * The one bit-perfect switch there was before the setting became each USB device's own (SPEC-output §10).
     * Kept until a USB device is connected to hand it to (Outputs); set again by a backup from such a version.
     */
    val legacyBitPerfect: Flow<Boolean> = context.settings.data.map { prefs -> prefs[bitPerfectKey] ?: false }

    suspend fun setLegacyBitPerfect(on: Boolean) = context.settings.edit { it[bitPerfectKey] = on }

    suspend fun clearLegacyBitPerfect() = context.settings.edit { it.remove(bitPerfectKey) }

    private val dsdPcmRateKey = intPreferencesKey("dsd_pcm_rate")

    /** The PCM rate DSD is converted to for playback: one of [DSD_PCM_RATES], the first by default. */
    val dsdPcmRate: Flow<Int> = context.settings.data.map { prefs -> prefs[dsdPcmRateKey]?.takeIf { it in DSD_PCM_RATES } ?: DSD_PCM_RATES.first() }

    suspend fun setDsdPcmRate(rate: Int) = context.settings.edit { it[dsdPcmRateKey] = rate }

    private val dsdBoostKey = booleanPreferencesKey("dsd_boost")

    /** DSD converted to PCM gets +6 dB, to play as loud as PCM; on by default. */
    val dsdBoost: Flow<Boolean> = context.settings.data.map { prefs -> prefs[dsdBoostKey] ?: true }

    suspend fun setDsdBoost(on: Boolean) = context.settings.edit { it[dsdBoostKey] = on }

    private val countPlaysKey = booleanPreferencesKey("count_plays")

    /** Whether listens are counted (on by default); off leaves the counts as they are. */
    val countPlays: Flow<Boolean> = context.settings.data.map { prefs -> prefs[countPlaysKey] ?: true }

    suspend fun setCountPlays(on: Boolean) = context.settings.edit { it[countPlaysKey] = on }

    private val softPauseKey = booleanPreferencesKey("soft_pause")

    /** Settings > Playback: Pause and Play fade softly (on by default); off, they act at once as the system does. */
    val softPause: Flow<Boolean> = context.settings.data.map { prefs -> prefs[softPauseKey] ?: true }

    suspend fun setSoftPause(on: Boolean) = context.settings.edit { it[softPauseKey] = on }

    private val sampleGuardKey = booleanPreferencesKey("dev_sample_guard")

    /**
     * Settings > Playback > Audio signal > Pause on invalid audio (on by default): a decoder's samples that can't be audio stop
     * the track instead of being heard as loud noise.
     */
    val sampleGuard: Flow<Boolean> = context.settings.data.map { prefs -> prefs[sampleGuardKey] ?: true }

    suspend fun setSampleGuard(on: Boolean) = context.settings.edit { it[sampleGuardKey] = on }

    private val seekBarAccentKey = booleanPreferencesKey("seek_bar_accent")

    /**
     * Settings > Interface and behavior > Seek bar (off by default): the played part of the player's seek bar in the
     * accent.
     */
    val seekBarAccent: Flow<Boolean> = context.settings.data.map { prefs -> prefs[seekBarAccentKey] ?: false }

    suspend fun setSeekBarAccent(on: Boolean) = context.settings.edit { it[seekBarAccentKey] = on }

    private val equalizerInSettingsKey = booleanPreferencesKey("equalizer_in_settings")

    /**
     * Settings > Interface and behavior > Visibility (off by default): the equaliser, otherwise opened
     * from the devices, also as a row of its own under Settings > Sound.
     */
    val equalizerInSettings: Flow<Boolean> = context.settings.data.map { prefs -> prefs[equalizerInSettingsKey] ?: false }

    suspend fun setEqualizerInSettings(on: Boolean) = context.settings.edit { it[equalizerInSettingsKey] = on }

    private val pageCoversKey = booleanPreferencesKey("page_covers")

    /**
     * Settings > Interface and behavior > Visibility (on by default): the picture beside the name at
     * the top of an artist's page (their own, or their newest album's cover) and of a genre's (the mixed cover).
     */
    val pageCovers: Flow<Boolean> = context.settings.data.map { prefs -> prefs[pageCoversKey] ?: true }

    suspend fun setPageCovers(on: Boolean) = context.settings.edit { it[pageCoversKey] = on }

    private val volumeSliderKey = stringPreferencesKey("volume_slider")

    /**
     * Settings > Interface and behavior > Volume slider: how the volume slider in Now playing
     * looks; the capsule until another is chosen, and for a name this version doesn't know.
     */
    val volumeSlider: Flow<VolumeSliderStyle> = context.settings.data.map { prefs ->
        prefs[volumeSliderKey]?.let { name -> VolumeSliderStyle.entries.firstOrNull { it.name == name } } ?: VolumeSliderStyle.CAPSULE
    }

    suspend fun setVolumeSlider(style: VolumeSliderStyle) = context.settings.edit { it[volumeSliderKey] = style.name }

    private val coverStarKey = booleanPreferencesKey("cover_star")

    /**
     * Settings > Interface and behavior > Visibility (on by default): the star at the bottom end of
     * the cover in Now playing. Starring stays in its three-dot menu either way.
     */
    val coverStar: Flow<Boolean> = context.settings.data.map { prefs -> prefs[coverStarKey] ?: true }

    suspend fun setCoverStar(on: Boolean) = context.settings.edit { it[coverStarKey] = on }

    private val volumeTicksKey = booleanPreferencesKey("volume_ticks")

    /**
     * Settings > Interface and behavior > Volume slider > Ticks on each mark (off by default): a
     * short tick as the volume slider in Now playing passes a mark of Scale or a segment of Segments. Capsule has none,
     * and the System volume page's slider ticks either way.
     */
    val volumeTicks: Flow<Boolean> = context.settings.data.map { prefs -> prefs[volumeTicksKey] ?: false }

    suspend fun setVolumeTicks(on: Boolean) = context.settings.edit { it[volumeTicksKey] = on }

    private val queueSwipeKey = booleanPreferencesKey("queue_swipe")

    /**
     * Settings > Interface and behavior > Queue swipe (off by default): a swipe up in the room under
     * the play button in Now playing opens the queue, as its button does.
     */
    val queueSwipe: Flow<Boolean> = context.settings.data.map { prefs -> prefs[queueSwipeKey] ?: false }

    suspend fun setQueueSwipe(on: Boolean) = context.settings.edit { it[queueSwipeKey] = on }
}
