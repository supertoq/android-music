package io.github.supertoq.music.android.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.data.PlaylistEntry
import io.github.supertoq.music.android.library.AddResult
import io.github.supertoq.music.android.library.Album
import io.github.supertoq.music.android.library.AlbumSort
import io.github.supertoq.music.android.library.Albums
import io.github.supertoq.music.android.library.Artist
import io.github.supertoq.music.android.library.Artists
import io.github.supertoq.music.android.library.DeletedPlaylist
import io.github.supertoq.music.android.library.Genre
import io.github.supertoq.music.android.library.Genres
import io.github.supertoq.music.android.library.PlaylistFormat
import io.github.supertoq.music.android.library.PlaylistPage
import io.github.supertoq.music.android.library.PlaylistRepository
import io.github.supertoq.music.android.library.PlaylistSort
import io.github.supertoq.music.android.library.PlaylistSummary
import io.github.supertoq.music.android.library.PlaylistTransfer
import io.github.supertoq.music.android.library.Sorted
import io.github.supertoq.music.android.library.TrackSort
import io.github.supertoq.music.android.library.Tracks
import io.github.supertoq.music.android.ui.components.PlayState

/** The library views' data and the playback actions they start; one instance for the activity. */
class BrowseViewModel(private val app: MusicApplication) : ViewModel() {
    private val repository = app.library

    /**
     * The app's language for sorting and the lists' headers – English or Polish, as the resources
     * resolve it (not the system's, which may be one the app hasn't got). The shell sets it on every
     * change of language: this model outlives the activity being made again.
     */
    private val listLocale = MutableStateFlow(Locale.forLanguageTag(app.getString(R.string.app_locale)))

    fun setListLocale(locale: Locale) {
        listLocale.value = locale
    }

    /** Today, again after every midnight: "Recently added" names this year's months and earlier years. */
    private val today: Flow<LocalDate> = flow {
        while (true) {
            val now = LocalDate.now()
            emit(now)
            val midnight = now.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((midnight - System.currentTimeMillis()).coerceAtLeast(1_000))
        }
    }.distinctUntilChanged()
    private val player = app.player

    /** The Library's views in the user's order (Settings > Library views). */
    val viewOrder: StateFlow<List<LibraryView>> = app.preferences.viewOrder
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryView.shownViews)

    /**
     * The view the Library shows; null until the start view is read. Kept here, not in saved
     * state: it lives as long as the activity's view model, so switching tabs keeps it and a new
     * process opens on the chosen start view (SPEC-settings-v2 §4.2).
     */
    val view = MutableStateFlow<LibraryView?>(null)

    /** Views shown before the current one: Back returns to them. */
    var viewHistory: List<LibraryView> = emptyList()
        private set

    init {
        viewModelScope.launch {
            val start = app.preferences.startView.first()
            view.value = start ?: app.preferences.lastView.first() ?: LibraryView.ALBUMS
        }
    }

    fun showView(chosen: LibraryView) {
        val current = view.value
        if (chosen == current) return
        if (current != null) viewHistory = viewHistory + current
        view.value = chosen
        viewModelScope.launch { app.preferences.setLastView(chosen) }
    }

    /** Back in the view history; false when there is none. */
    fun previousView(): Boolean {
        val previous = viewHistory.lastOrNull() ?: return false
        viewHistory = viewHistory.dropLast(1)
        view.value = previous
        viewModelScope.launch { app.preferences.setLastView(previous) }
        return true
    }

    fun setViewOrder(order: List<LibraryView>) {
        viewModelScope.launch { app.preferences.setViewOrder(order) }
    }

    val albumSort: StateFlow<AlbumSort> = app.preferences.albumSort
        .stateIn(viewModelScope, SharingStarted.Eagerly, AlbumSort.ALBUM_ARTIST)

    /** The Albums view as a list (a checkbox in the sort menu) instead of the grid. */
    val albumsAsList: StateFlow<Boolean> = app.preferences.albumsAsList
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /**
     * The picture beside the name at the top of artist and genre pages (Settings > Interface and behavior >
     * Visibility).
     */
    val pageCovers: StateFlow<Boolean> = app.preferences.pageCovers
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** An artist's appearances on others' albums behind a row of their own (Settings › Library views). */
    val appearsOnPage: StateFlow<Boolean> = app.preferences.appearsOnPage
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Play counts by document URI, for an artist's Tracks section. */
    val playCounts: StateFlow<Map<String, Int>> get() = repository.playCounts
    val lastPlayed: StateFlow<Map<String, Long>> get() = repository.lastPlayed

    val trackSort: StateFlow<TrackSort> = app.preferences.trackSort
        .stateIn(viewModelScope, SharingStarted.Eagerly, TrackSort.TITLE)

    /** Sorted with their fast-scroller sections; null until the library has loaded. */
    val albums: StateFlow<Sorted<Album>?> = combine(repository.albums, albumSort, listLocale, today) { albums, sort, locale, _ ->
        albums?.let {
            val sorted = Albums.sort(it, sort, locale)
            Sorted(sorted, sorted.map { album -> Albums.section(album, sort, locale) })
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The Artists view's filter: only artists with an album of their own (on by default). */
    val artistsWithAlbumsOnly: StateFlow<Boolean> = app.preferences.artistsWithAlbumsOnly
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setArtistsWithAlbumsOnly(on: Boolean) {
        viewModelScope.launch { app.preferences.setArtistsWithAlbumsOnly(on) }
    }

    /**
     * The Artists view's list: with the filter on, only artists with at least one album under their
     * own name – those who are only on compilations or others' albums stay out (they are still on
     * those albums' pages, in Search and on their own page). With All artists, "No artist" comes last, when there are
     * tracks without one.
     */
    val artists: StateFlow<Sorted<Artist>?> = combine(repository.artists, repository.tracksWithoutArtist, artistsWithAlbumsOnly, listLocale) { list, loose, withAlbums, locale ->
        list?.let { all ->
            val none = if (withAlbums) null else loose?.takeIf { it.isNotEmpty() }?.let(Artists::none)
            Artists.sort(if (withAlbums) all.filter { it.ownAlbums.isNotEmpty() } else all, locale, none)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The Genres view's list: by name, the tracks without a genre last. */
    val genres: StateFlow<Sorted<Genre>?> = combine(repository.genres, listLocale) { list, locale ->
        list?.let { Genres.sort(it, locale) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun genre(key: String): Flow<Genre?> = repository.genresByKey.map { it[key] }

    /**
     * The play counts as a sort needs them: only Most played reads them, so a counted listen doesn't sort a list ordered
     * by title (or an artist's) again.
     */
    private val countsForSort: Flow<Map<String, Int>> = combine(trackSort, repository.playCounts) { sort, counts ->
        if (sort == TrackSort.MOST_PLAYED) counts else emptyMap()
    }.distinctUntilChanged()

    val tracks: StateFlow<Sorted<LibraryTrack>?> = combine(repository.tracks, trackSort, countsForSort, listLocale, today) { tracks, sort, counts, locale, _ ->
        tracks?.let { Tracks.sort(it, sort, locale, counts) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasTracks: StateFlow<Boolean?> = repository.tracks
        .map { it?.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun album(key: String): Flow<Album?> = repository.albumsByKey.map { it[key] }

    fun artist(name: String): Flow<Artist?> = repository.artistsByKey.map { Artists.find(it, name) }

    /** An artist's tracks in the Tracks view's order (the "Show all" page). */
    fun artistTracks(name: String): Flow<Sorted<LibraryTrack>?> = combine(artist(name), trackSort, countsForSort, listLocale) { artist, sort, counts, locale ->
        artist?.let { Tracks.sort(it.tracks, sort, locale, counts) }
    }.flowOn(Dispatchers.Default)

    /**
     * An artist's tracks without an album tag, by title: on no album, they are listed last on the artist's page
     * (Tracks without an album), only when there are any.
     */
    fun artistTracksWithoutAlbum(name: String): Flow<List<LibraryTrack>> = combine(artist(name), listLocale) { artist, locale ->
        val loose = artist?.tracks?.filter { it.album.isNullOrBlank() }.orEmpty()
        if (loose.isEmpty()) emptyList() else Tracks.sort(loose, TrackSort.TITLE, locale).items
    }.flowOn(Dispatchers.Default)

    /**
     * The tracks without an artist ("No artist"), always by title: they mostly have no tags to sort by otherwise, so the
     * page has no sort chip and the Tracks view's sort doesn't apply.
     */
    fun tracksWithoutArtist(): Flow<Sorted<LibraryTrack>?> = combine(repository.tracksWithoutArtist, listLocale) { tracks, locale ->
        tracks?.let { Tracks.sort(it, TrackSort.TITLE, locale) }
    }.flowOn(Dispatchers.Default)

    val playlistSort: StateFlow<PlaylistSort> = app.preferences.playlistSort
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlaylistSort.RECENTLY_CHANGED)

    val playlists: StateFlow<List<PlaylistSummary>?> = combine(app.playlists.playlists, playlistSort, listLocale) { list, sort, locale ->
        list?.let { PlaylistRepository.sort(it, sort, locale) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setPlaylistSort(sort: PlaylistSort) {
        viewModelScope.launch { app.preferences.setPlaylistSort(sort) }
    }

    /** Why [name] can't be used for a playlist (an error string), or null when it can (§7.4). */
    fun playlistNameError(name: String, except: Long? = null): Int? = when {
        name.isBlank() -> R.string.error_name_empty
        app.playlists.nameTaken(name, except) -> R.string.error_name_taken
        else -> null
    }

    suspend fun createPlaylist(name: String): Long = app.playlists.create(name)

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { app.playlists.rename(id, name) }
    }

    suspend fun deletePlaylist(id: Long): DeletedPlaylist? = app.playlists.delete(id)

    fun restorePlaylist(deleted: DeletedPlaylist) {
        viewModelScope.launch { app.playlists.restore(deleted) }
    }

    fun playlist(id: Long): Flow<PlaylistPage?> = app.playlists.page(id)

    /** The playlist entry playing (and whether it plays), when the queue came from a playlist. */
    val playingEntry: Flow<Pair<Long?, Boolean>> = player.state.map { it.currentEntryId to it.isPlaying }

    /** A copy of the playable entries goes into the queue (§12), each item knowing its entry. */
    fun playPlaylist(summary: PlaylistSummary, start: Int = 0, shuffle: Boolean? = null) =
        player.play(summary.tracks, start, shuffle, summary.entryIds)

    fun reorderPlaylist(id: Long, entryIds: List<Long>) {
        viewModelScope.launch { app.playlists.reorder(id, entryIds) }
    }

    suspend fun removeEntry(entryId: Long): PlaylistEntry? = app.playlists.removeEntry(entryId)

    fun restoreEntry(entry: PlaylistEntry) {
        viewModelScope.launch { app.playlists.restoreEntry(entry) }
    }

    suspend fun addToPlaylist(id: Long, tracks: List<LibraryTrack>): AddResult = app.playlists.add(id, tracks)

    fun undoAdd(id: Long, entryIds: List<Long>) = removeEntries(id, entryIds)

    /** Removes [entryIds]; the playlist's entries before, for Undo. */
    suspend fun removeEntriesForUndo(id: Long, entryIds: List<Long>): List<PlaylistEntry> = app.playlists.removeEntriesForUndo(id, entryIds)

    fun restoreEntries(id: Long, entries: List<PlaylistEntry>) {
        viewModelScope.launch { app.playlists.restoreEntries(id, entries) }
    }

    fun removeEntries(id: Long, entryIds: List<Long>) {
        viewModelScope.launch { app.playlists.removeEntries(id, entryIds) }
    }

    suspend fun createPlaylistWith(name: String, tracks: List<LibraryTrack>): Long {
        val id = app.playlists.create(name)
        if (tracks.isNotEmpty()) app.playlists.add(id, tracks)
        return id
    }

    suspend fun replacePlaylist(id: Long, tracks: List<LibraryTrack>): List<PlaylistEntry> = app.playlists.replace(id, tracks)

    fun restoreReplaced(id: Long, entries: List<PlaylistEntry>) {
        viewModelScope.launch { app.playlists.restoreEntries(id, entries) }
    }

    /** Every playlist but Starred (starring is how tracks get in), recently changed first (§7.2). */
    val playlistsByChange: StateFlow<List<PlaylistSummary>> = app.playlists.playlists
        .map { it.orEmpty().filter { summary -> !summary.starred }.sortedByDescending { summary -> summary.playlist.changedAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    suspend fun importPlaylist(uri: Uri): PlaylistTransfer.Result = app.transfer.import(uri)

    suspend fun exportPlaylist(id: Long, format: PlaylistFormat, uri: Uri): PlaylistTransfer.Result {
        app.preferences.setExportFormat(format)
        return app.transfer.export(id, format, uri)
    }

    val exportFormat: StateFlow<PlaylistFormat> = app.preferences.exportFormat.stateIn(viewModelScope, SharingStarted.Eagerly, PlaylistFormat.M3U8)

    /** The tracks in Starred (SPEC-now-playing-v2 §3). */
    val starred: StateFlow<Set<String>> = app.playlists.starred

    fun setStarred(track: LibraryTrack, on: Boolean) {
        viewModelScope.launch { if (on) app.playlists.star(track) else app.playlists.unstar(track.documentUri) }
    }

    /** Unstars and returns what came out, for Undo (§6: swiping in Starred). */
    suspend fun unstar(documentUri: String): List<PlaylistEntry> = app.playlists.unstar(documentUri)

    fun playNext(tracks: List<LibraryTrack>) = player.playNext(tracks)

    fun addToQueue(tracks: List<LibraryTrack>) = player.addToQueue(tracks)

    /** The current track and whether it plays, for marking it in lists. */
    val playState: Flow<Pair<String?, Boolean>> = combine(player.currentId, player.isPlaying) { id, playing -> id to playing }

    init {
        player.connect()
    }

    fun setAlbumSort(sort: AlbumSort) {
        viewModelScope.launch { app.preferences.setAlbumSort(sort) }
    }

    fun setAlbumsAsList(on: Boolean) {
        viewModelScope.launch { app.preferences.setAlbumsAsList(on) }
    }

    fun setTrackSort(sort: TrackSort) {
        viewModelScope.launch { app.preferences.setTrackSort(sort) }
    }

    /** Play: from the first track, shuffle off; Shuffle: shuffled from a random track (SPEC §4.3). */
    fun play(tracks: List<LibraryTrack>, shuffle: Boolean) = player.play(tracks, 0, shuffle)

    /** A tapped row: its list from that row, shuffle as it was (SPEC §5.6). */
    fun playFrom(tracks: List<LibraryTrack>, index: Int) = player.play(tracks, index)

    companion object {
        fun stateOf(track: LibraryTrack, current: Pair<String?, Boolean>): PlayState = when {
            track.documentUri != current.first -> PlayState.NONE
            current.second -> PlayState.PLAYING
            else -> PlayState.PAUSED
        }
    }
}
