@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.supertoq.music.android.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.library.Album
import io.github.supertoq.music.android.library.Artist
import io.github.supertoq.music.android.library.Artists
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.TooltipIconButton
import io.github.supertoq.music.android.ui.components.TrackNavigation
import io.github.supertoq.music.android.ui.components.TrackRow
import io.github.supertoq.music.android.ui.components.formatCount


/**
 * An artist (SPEC §6.2, rearranged): name and picture, Play / Shuffle, buttons to their Most played,
 * Recently played and Appears on (only when they appear on others' albums), then their own albums as a list. Without
 * Show Appears on as a separate page (Settings › Library views), the appearances follow the own albums instead. Their
 * tracks without an album tag come last, under Tracks without an album, only when there are any. The
 * tracks counted, played and listed as most and recently played are the same: those of their own albums, then their
 * tracks on others' albums and elsewhere ([Artist.playOrder]).
 */
@Composable
fun ArtistScreen(
    viewModel: BrowseViewModel,
    name: String,
    navigation: TrackNavigation,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenList: (ArtistList) -> Unit,
) {
    val artist by remember(name) { viewModel.artist(name) }.collectAsStateWithLifecycle(null)
    val picture by viewModel.pageCovers.collectAsStateWithLifecycle()
    val appearsOnPage by viewModel.appearsOnPage.collectAsStateWithLifecycle()
    val current by viewModel.playState.collectAsStateWithLifecycle(null to false)
    val withoutAlbum by remember(name) { viewModel.artistTracksWithoutAlbum(name) }.collectAsStateWithLifecycle(emptyList())
    val list = rememberLazyListState()
    val titleShown by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val shown = artist

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                AnimatedVisibility(titleShown, enter = fadeIn(), exit = fadeOut()) {
                    Text(shown?.name ?: name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = { TooltipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.content_description_back), onBack) },
        )
        if (shown == null) return@Column
        val order = remember(shown) { shown.playOrder() }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            item(key = "header") { Header(shown, order.size, picture) }
            item(key = "actions") {
                val addToPlaylist = LocalAddToPlaylist.current
                PlayButtons(
                    onPlay = { viewModel.play(order, shuffle = false) },
                    onShuffle = { viewModel.play(order, shuffle = true) },
                    addLabel = stringResource(R.string.content_description_add_artist_to_list),
                    onAddToPlaylist = { addToPlaylist(AddRequest.Group(shown.name, order)) },
                )
            }
            item(key = "lists") {
                Column(Modifier.padding(top = 8.dp)) {
                    ListButton(R.drawable.ic_trending_up, stringResource(R.string.title_artist_most_played)) { onOpenList(ArtistList.MOST_PLAYED) }
                    ListButton(R.drawable.ic_history, stringResource(R.string.title_artist_recently_played)) { onOpenList(ArtistList.RECENTLY_PLAYED) }
                    // Only when the artist appears on someone else's albums, and those have a page of their own
                    if (appearsOnPage && shown.appearsOn.isNotEmpty()) {
                        ListButton(R.drawable.ic_album, stringResource(R.string.title_artist_appears_on)) { onOpenList(ArtistList.APPEARS_ON) }
                    }
                }
            }
            if (shown.ownAlbums.isNotEmpty()) {
                item(key = "albumsTitle") { SectionTitle(stringResource(R.string.title_artist_albums)) }
                items(shown.ownAlbums, key = { "album:${it.key}" }) { album ->
                    // As the Albums view's list; the year in the second line, the artist being this page's
                    AlbumListRow(album, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp), subtitle = album.year?.toString().orEmpty()) {
                        onOpenAlbum(album.key)
                    }
                }
            }
            // Without a page of their own: the appearances, always last
            if (!appearsOnPage && shown.appearsOn.isNotEmpty()) {
                item(key = "appearsTitle") { SectionTitle(stringResource(R.string.title_artist_appears_on)) }
                appearsOnItems(shown, current, navigation, viewModel, onOpenAlbum)
            }
            // The tracks on no album, which no album row above leads to; always last
            if (withoutAlbum.isNotEmpty()) {
                item(key = "withoutAlbumTitle") { SectionTitle(stringResource(R.string.title_artist_tracks_without_album)) }
                withoutAlbum.forEachIndexed { index, track ->
                    item(key = "withoutAlbum:${track.documentUri}") {
                        TrackRow(
                            track = track,
                            supporting = track.artists.joinToString(", "),
                            state = BrowseViewModel.stateOf(track, current),
                            navigation = navigation,
                            onClick = { viewModel.playFrom(withoutAlbum, index) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The albums of others [artist] appears on, each followed by their tracks there, indented: on the Appears on page or
 * under the artist's own albums.
 */
private fun LazyListScope.appearsOnItems(
    artist: Artist,
    current: Pair<String?, Boolean>,
    navigation: TrackNavigation,
    viewModel: BrowseViewModel,
    onOpenAlbum: (String) -> Unit,
) {
    artist.appearsOn.forEach { album ->
        item(key = "appears:${album.key}") { AlbumRow(album) { onOpenAlbum(album.key) } }
        val onAlbum = artist.tracksOn(album)
        onAlbum.forEachIndexed { index, track ->
            item(key = "appears:${album.key}:${track.documentUri}") {
                TrackRow(
                    track = track,
                    supporting = track.artists.joinToString(", "),
                    state = BrowseViewModel.stateOf(track, current),
                    navigation = navigation,
                    onClick = { viewModel.playFrom(onAlbum, index) },
                    startPadding = 80,
                )
            }
        }
    }
}

/** A full-width row leading to one of an artist's lists. */
@Composable
private fun ListButton(@DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * With [picture] (Settings > Interface and behavior > Visibility, on by default) the artist's picture beside the name.
 */
@Composable
private fun Header(artist: Artist, trackCount: Int, picture: Boolean) {
    // The artist's own picture, tapped: large over everything
    var preview by remember { mutableStateOf<Pair<ImageBitmap, Rect>?>(null) }
    // The artist's picture (or the newest own album's cover) on the right of the name, larger than in the Artists list
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        HeaderText(artist, trackCount, Modifier.weight(1f))
        if (picture) {
            Spacer(Modifier.width(16.dp))
            ArtistAvatar(artist, HEADER_AVATAR, onOpen = { image, bounds -> preview = image to bounds })
        }
    }
    preview?.let { (image, bounds) -> ArtistPicturePreview(artist, image, bounds, onClose = { preview = null }) }
}

/** On the artist's page: larger than the Artists list's circles (56), as high as a two-line name with the counts below it. */
private const val HEADER_AVATAR = 96

@Composable
private fun HeaderText(artist: Artist, trackCount: Int, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            artist.name,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        val parts = listOfNotNull(
            artist.ownAlbums.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.label_album_count, it, formatCount(it)) },
            pluralStringResource(R.plurals.label_track_count, trackCount, formatCount(trackCount)),
        )
        Text(parts.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** An album as a row: cover, title, "album artist (year)" (Appears on, search results). */
@Composable
fun AlbumRow(album: Album, onClick: () -> Unit) {
    val artist = albumArtistText(album)
    ListItem(
        onClick = onClick,
        leadingContent = { Cover(album.coverTrack, RectangleShape, Modifier.size(48.dp)) },
        supportingContent = {
            // "Album artist (year)"; either alone when the other is unknown
            val year = album.year?.toString()
            val line = when {
                artist.isEmpty() -> year.orEmpty()
                year == null -> artist
                else -> stringResource(R.string.label_artist_with_year, artist, year)
            }
            Text(line, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
    ) {
        Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Pressed, an action button of a row turns a little squarer, as Dialer's (separate pills, 16 dp at 56 dp high). */
val PRESSED_ACTION_SHAPE = RoundedCornerShape(6.dp)

/** Play and Shuffle side by side, medium buttons (SPEC §4.3, §6.2). */
@Composable
fun PlayButtons(onPlay: () -> Unit, onShuffle: () -> Unit, addLabel: String? = null, onAddToPlaylist: (() -> Unit)? = null) {
    val height = ButtonDefaults.MediumContainerHeight
    val pressedSquarer = ButtonDefaults.shapes(shape = CircleShape, pressedShape = PRESSED_ACTION_SHAPE)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onPlay, modifier = Modifier.weight(1f).height(height), shapes = pressedSquarer, contentPadding = ButtonDefaults.contentPaddingFor(height)) {
            Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Text(stringResource(R.string.button_play), style = ButtonDefaults.textStyleFor(height), modifier = Modifier.padding(start = 8.dp))
        }
        FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f).height(height), shapes = pressedSquarer, contentPadding = ButtonDefaults.contentPaddingFor(height)) {
            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Text(stringResource(R.string.button_shuffle), style = ButtonDefaults.textStyleFor(height), modifier = Modifier.padding(start = 8.dp))
        }
        // Add the whole album / the artist's tracks to a playlist (SPEC-playlists §7.1)
        if (onAddToPlaylist != null) {
            FilledTonalIconButton(onClick = onAddToPlaylist, shapes = IconButtonDefaults.shapes(shape = CircleShape, pressedShape = PRESSED_ACTION_SHAPE), modifier = Modifier.size(height)) {
                Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = addLabel)
            }
        }
    }
}

/**
 * An artist's tracks, all of them, with the Tracks view's sort (SPEC §6.2 "Show all"). An empty [name] ([Artists.NONE])
 * shows the tracks without an artist as "No artist": by title (the file name where there
 * is no title tag), without the sort chip.
 */
@Composable
fun ArtistTracksScreen(viewModel: BrowseViewModel, name: String, navigation: TrackNavigation, onBack: () -> Unit) {
    val none = name == Artists.NONE
    val tracks by remember(name) { if (none) viewModel.tracksWithoutArtist() else viewModel.artistTracks(name) }.collectAsStateWithLifecycle(null)
    val state = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (none) stringResource(R.string.label_no_artist) else name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { TooltipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.content_description_back), onBack) },
        )
        tracks?.let { TrackList(viewModel, it, state, navigation, sortable = !none) }
    }
}

/** The lists an artist's page leads to. */
enum class ArtistList { MOST_PLAYED, RECENTLY_PLAYED, APPEARS_ON }

/**
 * One of an artist's lists: their tracks by how often they were listened to, or by when last (only tracks listened to,
 * as play counting records them), or the albums of others they appear on, each with their tracks there. Their tracks
 * are those Play plays on their page: their own albums' too.
 */
@Composable
fun ArtistListScreen(
    viewModel: BrowseViewModel,
    name: String,
    kind: ArtistList,
    navigation: TrackNavigation,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
) {
    val artist by remember(name) { viewModel.artist(name) }.collectAsStateWithLifecycle(null)
    val current by viewModel.playState.collectAsStateWithLifecycle(null to false)
    val counts by viewModel.playCounts.collectAsStateWithLifecycle()
    val lastPlayed by viewModel.lastPlayed.collectAsStateWithLifecycle()
    val title = stringResource(
        when (kind) {
            ArtistList.MOST_PLAYED -> R.string.title_artist_most_played
            ArtistList.RECENTLY_PLAYED -> R.string.title_artist_recently_played
            ArtistList.APPEARS_ON -> R.string.title_artist_appears_on
        },
    )
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        artist?.name ?: name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = { TooltipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.content_description_back), onBack) },
        )
        val shown = artist ?: return@Column
        val tracks = remember(shown, kind, counts, lastPlayed) {
            val all = shown.playOrder()
            when (kind) {
                ArtistList.MOST_PLAYED -> all.filter { (counts[it.documentUri] ?: 0) > 0 }
                    .sortedWith(compareByDescending<LibraryTrack> { counts[it.documentUri] ?: 0 }.thenByDescending { lastPlayed[it.documentUri] ?: 0L })
                ArtistList.RECENTLY_PLAYED -> all.filter { (lastPlayed[it.documentUri] ?: 0L) > 0L }
                    .sortedByDescending { lastPlayed[it.documentUri] ?: 0L }
                ArtistList.APPEARS_ON -> emptyList()
            }
        }
        val empty = if (kind == ArtistList.APPEARS_ON) shown.appearsOn.isEmpty() else tracks.isEmpty()
        if (empty) {
            Text(
                stringResource(if (kind == ArtistList.APPEARS_ON) R.string.msg_artist_appears_on_none else R.string.msg_artist_not_played),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            )
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            if (kind == ArtistList.APPEARS_ON) {
                appearsOnItems(shown, current, navigation, viewModel, onOpenAlbum)
            } else {
                tracks.forEachIndexed { index, track ->
                    item(key = "track:${track.documentUri}") {
                        TrackRow(
                            track = track,
                            supporting = trackLine(track),
                            state = BrowseViewModel.stateOf(track, current),
                            navigation = navigation,
                            onClick = { viewModel.playFrom(tracks, index) },
                        )
                    }
                }
            }
        }
    }
}
