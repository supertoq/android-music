package io.github.supertoq.music.android.library

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.data.PlayCount
import io.github.supertoq.music.android.data.TrackDao

/** The library in memory, grouped once for every view; null until the database has answered. */
class LibraryRepository(
    private val dao: TrackDao,
    scanner: LibraryScanner,
    skipShortSeconds: Flow<Int>,
    variousAsArtist: Flow<Boolean>,
    variousName: String,
    scope: CoroutineScope,
) {
    private var first = true

    /** "Various artists" in the app's language, as Various artists are called when they are an artist. */
    private val variousName = MutableStateFlow(variousName)

    /** The app's language changed: Various artists take its name. */
    fun setVariousName(name: String) {
        variousName.value = name
    }

    /**
     * Folders being removed: hidden at once, removed for good when the Undo snackbar goes. Until then the folder,
     * its grant and its index are untouched.
     */
    val removing = MutableStateFlow<Set<String>>(emptySet())

    /** A scan writes in batches; between them the views regroup at most a few times a second. */
    @OptIn(FlowPreview::class)
    private val reachable: StateFlow<List<LibraryTrack>?> = combine(dao.observeLibrary(), scanner.unavailable, removing) { tracks, unavailable, removing ->
        // A folder that lost access keeps its index, but its tracks leave every view (SPEC §13);
        // so do a folder's being removed
        if (unavailable.isEmpty() && removing.isEmpty()) tracks
        else tracks.filter { it.folderUri !in unavailable && it.folderUri !in removing }
    }
        .debounce { if (first) { first = false; 0L } else 400L }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * The library: reachable tracks without those Skip short files leaves out. Short files stay in
     * the index, so changing the threshold needs no rescan (SPEC-settings-v2 §5.2); an unknown
     * length is never short.
     */
    val tracks: StateFlow<List<LibraryTrack>?> = combine(reachable, skipShortSeconds) { tracks, skipShort ->
        val minMs = skipShort * 1000L
        if (tracks == null || minMs == 0L) tracks else tracks.filter { it.durationMs <= 0 || it.durationMs >= minMs }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Reachable tracks by URI, short ones included: what the player shows. The current queue isn't
     * touched by Skip short files (§5.2), so a track it leaves out still plays and shows.
     */
    val playableByUri: StateFlow<Map<String, LibraryTrack>> = reachable
        .map { list -> list.orEmpty().associateBy { it.documentUri } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val albums: StateFlow<List<Album>?> = tracks
        .map { it?.let(Albums::group) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * With Treat Various artists as an artist name (Settings › Library views), the tags that only say so are one
     * artist ([Artists.build]).
     */
    val artists: StateFlow<List<Artist>?> = combine(tracks, albums, variousAsArtist.distinctUntilChanged(), this.variousName) { tracks, albums, various, name ->
        if (tracks == null || albums == null) null else Artists.build(tracks, albums, name.takeIf { various })
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    /** The tracks without any artist, own or album artist ([Artists.hasNone]): "No artist" in the Artists view. */
    val tracksWithoutArtist: StateFlow<List<LibraryTrack>?> = tracks
        .map { list -> list?.filter(Artists::hasNone) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, null)

    val artistsByKey: StateFlow<Map<String, Artist>> = artists
        .map { list -> list.orEmpty().associateBy { it.key } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** The Genres view's genres, the tracks without a genre among them (Genres.NONE). */
    val genres: StateFlow<List<Genre>?> = combine(tracks, albums) { tracks, albums ->
        if (tracks == null || albums == null) null else Genres.build(tracks, albums)
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    val genresByKey: StateFlow<Map<String, Genre>> = genres
        .map { list -> list.orEmpty().associateBy { it.key } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val tracksByUri: StateFlow<Map<String, LibraryTrack>> = tracks
        .map { list -> list.orEmpty().associateBy { it.documentUri } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Play counts by document URI (tracks never listened to aren't there). */
    /** The play_count table, read once for both maps below (one observer, not two). */
    private val playRows = dao.observePlayCounts()
        .flowOn(Dispatchers.Default)
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    val playCounts: StateFlow<Map<String, Int>> = playRows
        .map { counts -> counts.associate { it.documentUri to it.count } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** When each track was last listened to, by document URI (only listens counted since this was kept). */
    val lastPlayed: StateFlow<Map<String, Long>> = playRows
        .map { counts -> counts.filter { it.lastPlayedAt > 0 }.associate { it.documentUri to it.lastPlayedAt } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Every play count back to zero (Settings > Reset); returns what they were, for [restorePlayCounts]. */
    suspend fun resetPlayCounts(): List<PlayCount> = dao.resetPlayCounts()

    /** Undo of [resetPlayCounts]: the counts as they were (a listen counted in between is overwritten). */
    suspend fun restorePlayCounts(counts: List<PlayCount>) = dao.upsertPlayCounts(counts)

    val albumsByKey: StateFlow<Map<String, Album>> = albums
        .map { list -> list.orEmpty().associateBy { it.key } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())
}
