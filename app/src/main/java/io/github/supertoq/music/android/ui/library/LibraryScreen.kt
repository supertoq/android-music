@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.supertoq.music.android.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.library.Album
import io.github.supertoq.music.android.library.AlbumSort
import io.github.supertoq.music.android.library.SectionRow
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.EmptyState
import io.github.supertoq.music.android.ui.components.FastScroller
import io.github.supertoq.music.android.ui.components.FilterToggleChip
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.MenuToggle
import io.github.supertoq.music.android.ui.components.SortChip
import io.github.supertoq.music.android.ui.components.TrackNavigation
import io.github.supertoq.music.android.ui.components.formatCount
import io.github.supertoq.music.android.ui.settings.LibrarySummary
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.TooltipState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class LibraryView(val label: Int, val icon: Int, val selectedIcon: Int, val shown: Boolean = true) {
    // The default order of the switch (this version's choice: Genres, Artists, Albums, Playlists); the default start view is Albums
    GENRES(R.string.label_view_genres, R.drawable.ic_genres, R.drawable.ic_genres_filled),

    /**
     * Kept with everything it has (its sorts, Most played among them), but not shown for now (owner's decision,
     * 21.12.2026): Genres took its place, in the Library's switch and in Settings > Library views.
     */
    TRACKS(R.string.label_view_tracks, R.drawable.ic_music_note, R.drawable.ic_music_note_filled, shown = false),
    ARTISTS(R.string.label_view_artists, R.drawable.ic_person, R.drawable.ic_person_filled),
    ALBUMS(R.string.label_view_albums, R.drawable.ic_album, R.drawable.ic_album_filled),
    PLAYLISTS(R.string.label_view_playlists, R.drawable.ic_playlist_play, R.drawable.ic_playlist_play_filled);

    companion object {
        /** The views the Library shows, in their default order. */
        val shownViews: List<LibraryView> = entries.filter { it.shown }

        /** A shown view by its saved name; null for another name, or a view not shown. */
        fun shownNamed(name: String?): LibraryView? = shownViews.firstOrNull { it.name == name }

        /**
         * The views in a saved order (names joined by commas): known names in their saved order, once each, then any
         * view the saved order lacks (one added in a later version) at the end. A saved order from before Genres has
         * Genres where Tracks was. All four always stay (SPEC-settings-v2 §4.1).
         */
        fun order(saved: String?): List<LibraryView> {
            val names = saved.orEmpty().split(',').map { it.trim() }
            val genresInPlace = if (GENRES.name in names) names else names.map { if (it == TRACKS.name) GENRES.name else it }
            val named = genresInPlace.mapNotNull(::shownNamed).distinct()
            return named + shownViews.filterNot { it in named }
        }

        fun save(order: List<LibraryView>): String = order.joinToString(",") { it.name }
    }
}

/** The Library destination: the view switch in the top bar and the chosen view (SPEC §3.2). */
@Composable
fun LibraryScreen(
    viewModel: BrowseViewModel,
    summary: LibrarySummary,
    navigation: TrackNavigation,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onFolderPicked: (Uri) -> Unit,
    onSeeSkippedFiles: () -> Unit,
    snackbars: SnackbarHostState,
    /** Outlives this screen, for snackbars whose Undo must survive leaving it. */
    messageScope: CoroutineScope,
    onOpenPlaylist: (Long) -> Unit,
) {
    val hasTracks by viewModel.hasTracks.collectAsStateWithLifecycle()
    // Switching views is a step in history: Back returns to the previous view
    val current by viewModel.view.collectAsStateWithLifecycle()
    val order by viewModel.viewOrder.collectAsStateWithLifecycle()
    val albumsGrid = rememberLazyGridState()
    val artistsList = rememberLazyListState()
    val genresList = rememberLazyListState()
    val tracksList = rememberLazyListState()
    val playlistsList = rememberLazyListState()

    BackHandler(enabled = current != null && viewModel.viewHistory.isNotEmpty()) { viewModel.previousView() }
    val view = current

    when {
        hasTracks == null || view == null -> Unit
        // SPEC §12: no folder; folders being read; folders with nothing playable
        hasTracks == false && summary.folders == 0 -> {
            val playlists by viewModel.playlists.collectAsStateWithLifecycle()
            NoFoldersState(playlists.orEmpty().count { it.missing > 0 }, onFolderPicked)
        }
        // Not in SPEC: every folder with tracks lost access, so "nothing playable" would be untrue
        hasTracks == false && summary.unavailable > 0 -> LostAccessState(onSeeSkippedFiles)
        hasTracks == false && summary.scanning > 0 -> EmptyState(R.drawable.ic_library_music, stringResource(R.string.msg_library_filling), Modifier.statusBarsPadding())
        hasTracks == false -> NothingPlayableState(onSeeSkippedFiles)
        else -> Column(Modifier.fillMaxSize()) {
            val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            LibraryViewSwitch(order, view, viewModel::showView, Modifier.statusBarsPadding())
            AnimatedContent(
                targetState = view,
                transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
                label = "libraryView",
            ) { shown ->
                when (shown) {
                    LibraryView.ALBUMS -> AlbumsView(viewModel, albumsGrid, onOpenAlbum)
                    LibraryView.ARTISTS -> ArtistsView(viewModel, artistsList, onOpenArtist)
                    LibraryView.GENRES -> GenresView(viewModel, genresList, onOpenGenre)
                    LibraryView.TRACKS -> {
                        val tracks by viewModel.tracks.collectAsStateWithLifecycle()
                        tracks?.let { TrackList(viewModel, it, tracksList, navigation, headers = true) }
                    }
                    LibraryView.PLAYLISTS -> PlaylistsView(viewModel, playlistsList, snackbars, messageScope, onOpenPlaylist)
                }
            }
        }
    }
}

/**
 * The view switch (SPEC-playlists §3.2): connected toggle buttons, an icon on each, the label only on
 * the selected one, which takes the remaining width; switching animates the widths. In the user's
 * order (Settings > Library views, which also shows it as a preview).
 */
@Composable
fun LibraryViewSwitch(views: List<LibraryView>, selected: LibraryView, onSelect: (LibraryView) -> Unit, modifier: Modifier = Modifier) {
    val groupLabel = stringResource(R.string.content_description_library_view)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween
        val compact = 56.dp
        val wide = maxWidth - (compact + gap) * (views.size - 1)
        val widthSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
        Row(
            modifier = Modifier.selectableGroup().semantics { contentDescription = groupLabel },
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            views.forEachIndexed { index, item ->
                val isSelected = item == selected
                val label = stringResource(item.label)
                val width by animateDpAsState(if (isSelected) wide else compact, widthSpec, label = "viewWidth")
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                    tooltip = { PlainTooltip { Text(label) } },
                    state = rememberTooltipState(),
                ) {
                    ToggleButton(
                        checked = isSelected,
                        onCheckedChange = { if (it) onSelect(item) },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            views.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        // Selected: secondary container, fully round; the shape morph is the toggle's own
                        colors = ToggleButtonDefaults.colors(
                            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .width(width)
                            .heightIn(min = 40.dp)
                            .semantics {
                                role = Role.RadioButton
                                contentDescription = label
                            },
                    ) {
                        Icon(painterResource(if (isSelected) item.selectedIcon else item.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                        if (isSelected) {
                            Spacer(Modifier.width(8.dp))
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumsView(viewModel: BrowseViewModel, state: LazyGridState, onOpenAlbum: (String) -> Unit) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val sort by viewModel.albumSort.collectAsStateWithLifecycle()
    val asList by viewModel.albumsAsList.collectAsStateWithLifecycle()
    val sorted = albums ?: return
    val list = sorted.items
    Box(Modifier.fillMaxSize()) {
        // The list is the grid with one column: the scroll position, the sections and the fast scroller stay
        LazyVerticalGrid(
            columns = if (asList) GridCells.Fixed(1) else GridCells.Adaptive(160.dp),
            state = state,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + LocalBottomOverlay.current),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = LIST_HEADER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                ListHeader(pluralStringResource(R.plurals.label_album_count, list.size, formatCount(list.size))) {
                    SortChip(
                        AlbumSort.entries,
                        sort,
                        { stringResource(it.label()) },
                        viewModel::setAlbumSort,
                        toggle = MenuToggle(stringResource(R.string.label_albums_as_list), asList, viewModel::setAlbumsAsList),
                    )
                }
            }
            // A section header takes a whole row; the gaps are the tiles' own 16 dp below, so a header
            // sits 16 dp under the group before it and 8 dp over its own, as in the lists
            gridItems(
                sorted.rows,
                key = { row -> if (row is SectionRow.Item) row.item.key else (row as SectionRow.Header).key() },
                span = { row -> GridItemSpan(if (row is SectionRow.Header) maxLineSpan else 1) },
                contentType = { row -> if (row is SectionRow.Item) "album" else "section" },
            ) { row ->
                when (row) {
                    is SectionRow.Header -> SectionHeader(
                        row.label,
                        Modifier.animateItem().padding(top = if (row.start == 0) 16.dp else 0.dp, bottom = 8.dp),
                    )
                    is SectionRow.Item ->
                        if (asList) AlbumListRow(row.item, Modifier.animateItem().padding(bottom = 8.dp)) { onOpenAlbum(row.item.key) }
                        else AlbumTile(row.item, Modifier.animateItem().padding(bottom = 16.dp)) { onOpenAlbum(row.item.key) }
                }
            }
        }
        FastScroller(state, scrollerLabels(sorted.rows), firstItem = 1, modifier = Modifier.align(Alignment.TopEnd), snapToSections = true)
    }
}

@Composable
private fun ArtistsView(viewModel: BrowseViewModel, state: LazyListState, onOpenArtist: (String) -> Unit) {
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val withAlbumsOnly by viewModel.artistsWithAlbumsOnly.collectAsStateWithLifecycle()
    val sorted = artists ?: return
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            item(key = LIST_HEADER_KEY, contentType = "header") {
                // "No artist" isn't an artist: the count leaves it out, as the Genres view's leaves out "No genre"
                val count = sorted.items.count { !it.isNone }
                ListHeader(
                    pluralStringResource(R.plurals.label_artist_count, count, formatCount(count)),
                    Modifier.padding(horizontal = 16.dp),
                ) {
                    // All artists: off by default, showing album artists only (the stored setting, inverted)
                    FilterToggleChip(stringResource(R.string.label_filter_all_artists), !withAlbumsOnly) {
                        viewModel.setArtistsWithAlbumsOnly(!withAlbumsOnly)
                    }
                }
            }
            items(
                sorted.rows,
                key = { row -> if (row is SectionRow.Item) row.item.key else (row as SectionRow.Header).key() },
                contentType = { row -> if (row is SectionRow.Item) "artist" else "section" },
            ) { row ->
                when (row) {
                    is SectionRow.Header -> SectionHeader(row.label, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
                    is SectionRow.Item -> ArtistRow(row.item, avatarSize = ARTISTS_AVATAR) { onOpenArtist(row.item.name) }
                }
            }
        }
        FastScroller(state, scrollerLabels(sorted.rows), firstItem = 1, modifier = Modifier.align(Alignment.TopEnd), snapToSections = true)
    }
}

/**
 * The Genres view (owner's request, 21.12.2026): the genres by name, the tracks without a genre last; the count leaves
 * those out, as they are no genre.
 */
@Composable
private fun GenresView(viewModel: BrowseViewModel, state: LazyListState, onOpenGenre: (String) -> Unit) {
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val sorted = genres ?: return
    val count = sorted.items.count { !it.isNone }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            item(key = LIST_HEADER_KEY, contentType = "header") {
                ListHeader(pluralStringResource(R.plurals.label_genre_count, count, formatCount(count)), Modifier.padding(horizontal = 16.dp))
            }
            items(
                sorted.rows,
                key = { row -> if (row is SectionRow.Item) "genre:${row.item.key}" else (row as SectionRow.Header).key() },
                contentType = { row -> if (row is SectionRow.Item) "genre" else "section" },
            ) { row ->
                when (row) {
                    is SectionRow.Header -> SectionHeader(row.label, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
                    is SectionRow.Item -> GenreRow(row.item, coverSize = GENRES_COVER) { onOpenGenre(row.item.key) }
                }
            }
        }
        FastScroller(state, scrollerLabels(sorted.rows), firstItem = 1, modifier = Modifier.align(Alignment.TopEnd), snapToSections = true)
    }
}

/** The covers in the Genres view: as large as the Artists view's circles, square as the album covers. */
private const val GENRES_COVER = 56

/** The circles in the Artists view, a little larger than in search results (48), as the rows have room for them. */
private const val ARTISTS_AVATAR = 56

fun AlbumSort.label(): Int = when (this) {
    AlbumSort.ALBUM_ARTIST -> R.string.label_sort_album_artist
    AlbumSort.TITLE -> R.string.label_sort_title
    AlbumSort.YEAR -> R.string.label_sort_year
    AlbumSort.RECENTLY_ADDED -> R.string.label_sort_recently_added
}

@Composable
private fun AlbumTile(album: Album, modifier: Modifier, onClick: () -> Unit) {
    val artist = albumArtistText(album)
    val description = stringResource(R.string.content_description_album, album.title, artist)
    val bubble = rememberTitleBubble()
    Column(
        modifier
            .titleBubbleClick(bubble, onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Cover(album.coverTrack, RectangleShape, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(8.dp))
        AlbumTitle(album.title, bubble)
        if (artist.isNotEmpty()) {
            Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * An album as a row, for the list option of the Albums view: the cover as tall as three lines of text, and the title
 * and the artist starting in the second line, so the first stays free for a third line above them.
 */
@Composable
internal fun AlbumListRow(album: Album, modifier: Modifier, subtitle: String? = null, onClick: () -> Unit) {
    val artist = albumArtistText(album)
    // The second line: the album artist, or what the caller shows instead (the year, on an artist's page). The year
    // is a size smaller: its digits stand as high as capitals and would look larger than the counts above it
    val second = subtitle ?: artist
    val secondStyle = if (subtitle != null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    val description = stringResource(R.string.content_description_album, album.title, artist)
    val typography = MaterialTheme.typography
    // The lines' heights follow the font size, so the cover does too
    val small = with(LocalDensity.current) { typography.bodyMedium.lineHeight.takeIf { it.isSpecified }?.toDp() ?: 20.dp }
    val large = with(LocalDensity.current) { typography.bodyLarge.lineHeight.takeIf { it.isSpecified }?.toDp() ?: 24.dp }
    val bubble = rememberTitleBubble()
    Row(
        modifier
            .fillMaxWidth()
            .titleBubbleClick(bubble, onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Cover(album.coverTrack, RectangleShape, Modifier.size(small + large + small))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(top = small)) {
            AlbumTitle(album.title, bubble)
            if (second.isNotEmpty()) {
                Text(second, style = secondStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * An album's full title over its row or tile while it is held down, when the line under the cover cuts it off: a
 * bubble above the title that runs through a name too long even for it, shown as long as the finger stays and half a
 * second after, then fading out. A short tap still opens the album; a title that fits shows nothing.
 */
@Stable
private class TitleBubble(val state: TooltipState, private val scope: CoroutineScope) {
    /** Set by the title's line when it is cut off. */
    var cut by mutableStateOf(false)
    private var showing: Job? = null
    private var hiding: Job? = null

    fun show() {
        hiding?.cancel()
        showing = scope.launch { state.show() }
    }

    fun release() {
        if (showing == null) return
        hiding?.cancel()
        hiding = scope.launch {
            delay(TITLE_BUBBLE_LINGER_MS)
            state.dismiss()
            showing?.cancel()
            showing = null
        }
    }
}

@Composable
private fun rememberTitleBubble(): TitleBubble {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    return remember(state, scope) { TitleBubble(state, scope) }
}

/** A tap opens, a long press shows the bubble (only when the title is cut off); letting go starts its half second. */
private fun Modifier.titleBubbleClick(bubble: TitleBubble, onClick: () -> Unit): Modifier = this
    .combinedClickable(onClick = onClick, onLongClick = if (bubble.cut) bubble::show else null)
    .pointerInput(bubble) {
        // Watched before the click handling sees it, without taking anything from it
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
            bubble.release()
        }
    }

/** The title in one line, anchoring the bubble that shows it whole (the album's name only, not its artist). */
@Composable
private fun AlbumTitle(title: String, bubble: TitleBubble) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            // In the size of the title itself (bodyLarge, not the tooltip's own small type), so a little wider than a tooltip's 200 dp
            PlainTooltip(maxWidth = TITLE_BUBBLE_MAX_WIDTH) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = TITLE_BUBBLE_RUN_DELAY_MS),
                )
            }
        },
        state = bubble.state,
        enableUserInput = false,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { bubble.cut = it.hasVisualOverflow },
        )
    }
}

/** How long the title's bubble stays after the finger lets go, and how long its name waits before running through. */
private const val TITLE_BUBBLE_LINGER_MS = 500L
private const val TITLE_BUBBLE_RUN_DELAY_MS = 600
private val TITLE_BUBBLE_MAX_WIDTH = 280.dp

/** The album artists joined, or "Various artists" for a compilation without them (SPEC §4.1). */
@Composable
fun albumArtistText(album: Album): String =
    if (album.isVarious) stringResource(R.string.label_various_artists) else album.shownArtists.joinToString(", ")
