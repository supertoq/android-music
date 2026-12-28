package io.github.supertoq.music.android.ui.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.library.AlbumSort
import io.github.supertoq.music.android.library.Albums
import io.github.supertoq.music.android.library.Artists
import io.github.supertoq.music.android.library.PlaylistRepository
import io.github.supertoq.music.android.library.PlaylistSort
import io.github.supertoq.music.android.library.SearchIndex
import io.github.supertoq.music.android.library.SearchResults
import io.github.supertoq.music.android.library.TrackSort
import io.github.supertoq.music.android.library.Tracks

/** What was found, and the [query] it was found for: null while nothing has been searched yet. */
data class SearchAnswer(val query: String? = null, val results: SearchResults = SearchResults())

/**
 * The Search destination's state. The query lives only here, in memory: nothing typed is stored
 * (SPEC §8), it just survives switching tabs.
 */
class SearchViewModel(private val app: MusicApplication) : ViewModel() {
    private val repository = app.library

    /** The search field's text. */
    val field = TextFieldState()

    val query: StateFlow<String> = snapshotFlow { field.text.toString() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** Bumped when the Search tab is selected; the screen focuses the field once per bump. */
    private val _focusRequest = MutableStateFlow(0)
    val focusRequest: StateFlow<Int> = _focusRequest.asStateFlow()
    private var focusHandled = 0

    /** Within each kind, items in the library's alphabetical order before ranking. */
    private val index: StateFlow<SearchIndex?> = combine(repository.albums, repository.artists, repository.tracks) { albums, artists, tracks ->
        if (albums == null || artists == null || tracks == null) return@combine null
        val locale = Locale.getDefault()
        SearchIndex(
            Albums.sort(albums, AlbumSort.TITLE, locale),
            Artists.sort(artists, locale).items,
            Tracks.sort(tracks, TrackSort.TITLE, locale).items,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(FlowPreview::class)
    val answer: StateFlow<SearchAnswer> = combine(query.debounce(150), index, app.playlists.playlists) { query, index, playlists ->
        // Still loading: nothing was searched, which is not the same as nothing found
        if (index == null || playlists == null) return@combine SearchAnswer()
        // Playlists in name order before ranking, as the other kinds use the library's order
        val byName = PlaylistRepository.sort(playlists, PlaylistSort.NAME, Locale.getDefault())
        SearchAnswer(query, index.search(query).copy(playlists = index.searchPlaylists(byName, query)))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, SearchAnswer())

    fun clear() = field.clearText()

    fun requestFocus() {
        _focusRequest.value++
    }

    /** True once per request, so coming back from a result's page doesn't pop the keyboard up again. */
    fun takeFocusRequest(request: Int): Boolean {
        if (request <= focusHandled) return false
        focusHandled = request
        return true
    }
}
