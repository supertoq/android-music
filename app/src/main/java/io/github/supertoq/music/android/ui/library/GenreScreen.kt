@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.supertoq.music.android.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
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
import io.github.supertoq.music.android.library.Genre
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.TooltipIconButton
import io.github.supertoq.music.android.ui.components.TrackNavigation
import io.github.supertoq.music.android.ui.components.TrackRow
import io.github.supertoq.music.android.ui.components.formatCount

/**
 * A genre (owner's request, 21.12.2026), laid out as an artist's page: its name and mixed cover, Play / Shuffle / Add
 * to playlist with only this genre's tracks, then its albums newest first – an album with tracks of other genres too
 * opens whole –, then its tracks on no album.
 */
@Composable
fun GenreScreen(
    viewModel: BrowseViewModel,
    key: String,
    navigation: TrackNavigation,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
) {
    val genre by remember(key) { viewModel.genre(key) }.collectAsStateWithLifecycle(null)
    val current by viewModel.playState.collectAsStateWithLifecycle(null to false)
    val picture by viewModel.pageCovers.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val titleShown by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val shown = genre

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                AnimatedVisibility(titleShown && shown != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(shown?.let { genreName(it) }.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = { TooltipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.content_description_back), onBack) },
        )
        if (shown == null) return@Column
        val name = genreName(shown)
        val order = remember(shown) { shown.playOrder() }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            item(key = "header") { Header(shown, name, picture) }
            item(key = "actions") {
                val addToPlaylist = LocalAddToPlaylist.current
                PlayButtons(
                    onPlay = { viewModel.play(order, shuffle = false) },
                    onShuffle = { viewModel.play(order, shuffle = true) },
                    addLabel = stringResource(R.string.content_description_add_genre_to_playlist),
                    onAddToPlaylist = { addToPlaylist(AddRequest.Group(name, order)) },
                )
            }
            if (shown.albums.isNotEmpty()) {
                item(key = "albumsTitle") { SectionTitle(stringResource(R.string.title_artist_albums)) }
                items(shown.albums, key = { "album:${it.key}" }) { album ->
                    // As the Albums view's list: the album artist in the second line
                    AlbumListRow(album, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { onOpenAlbum(album.key) }
                }
            }
            val loose = shown.looseTracks
            if (loose.isNotEmpty()) {
                item(key = "looseTitle") { SectionTitle(stringResource(R.string.title_genre_loose_tracks)) }
                itemsIndexed(loose, key = { _, track -> "track:${track.documentUri}" }) { index, track ->
                    TrackRow(
                        track = track,
                        supporting = trackLine(track),
                        state = BrowseViewModel.stateOf(track, current),
                        navigation = navigation,
                        onClick = { viewModel.playFrom(loose, index) },
                    )
                }
            }
        }
    }
}

/** With [picture] (Settings > UI and behavior > Visibility, on by default) the mixed cover beside the name. */
@Composable
private fun Header(genre: Genre, name: String, picture: Boolean) {
    // The mixed cover on the right of the name, as an artist's picture on theirs
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(genreSummary(genre), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (picture) {
            Spacer(Modifier.width(16.dp))
            GenreCover(genre, HEADER_COVER)
        }
    }
}

/** On the genre's page: as large as an artist's picture on theirs. */
private const val HEADER_COVER = 96

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A genre as a row of the Genres view: the mixed cover, the name, its albums and tracks. */
@Composable
fun GenreRow(genre: Genre, coverSize: Int = 48, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { GenreCover(genre, coverSize) },
        supportingContent = { Text(genreSummary(genre), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    ) {
        Text(genreName(genre), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The name as shown: "No genre" for the tracks without one. */
@Composable
fun genreName(genre: Genre): String = if (genre.isNone) stringResource(R.string.label_no_genre) else genre.name

/** "3 albums, 42 tracks"; the albums left out when it has none. */
@Composable
fun genreSummary(genre: Genre): String = listOfNotNull(
    genre.albums.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.label_album_count, it, formatCount(it)) },
    pluralStringResource(R.plurals.label_track_count, genre.tracks.size, formatCount(genre.tracks.size)),
).joinToString(", ")

/**
 * A genre's cover, square as the albums' (owner's decision): one album's cover alone; covers of different albums two by
 * two, as only quarters keep them square (owner's decision 21.12.2026). The newest album's on top left (A), the next on
 * bottom right (B), then top right (C) and bottom left (D); with two or three albums, a placeholder fills each place
 * left, the Albums view's icon in C, the Genres view's in D.
 */
@Composable
fun GenreCover(genre: Genre, size: Int) {
    val covers = genre.coverTracks
    Box(Modifier.size(size.dp).clip(RectangleShape)) {
        when (covers.size) {
            0 -> Cover(null, RectangleShape, Modifier.fillMaxSize())
            1 -> Cover(covers[0], RectangleShape, Modifier.fillMaxSize())
            else -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Part(covers[0], Modifier.weight(1f))
                    val c = covers.getOrNull(2)
                    if (c != null) Part(c, Modifier.weight(1f)) else Placeholder(R.drawable.ic_album, Modifier.weight(1f))
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    val d = covers.getOrNull(3)
                    if (d != null) Part(d, Modifier.weight(1f)) else Placeholder(R.drawable.ic_genres, Modifier.weight(1f))
                    Part(covers[1], Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * A place of the mixed cover without an album (owner's design, 21.12.2026): white, or black on the dark theme, framed
 * thinly, with [icon] three quarters as large as the place and the inside of its ring filled faintly; in greys that
 * stay behind the covers (owner's decision: softer than the outline's grey, each theme its own).
 */
@Composable
private fun Placeholder(@DrawableRes icon: Int, modifier: Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colors = if (dark) PLACEHOLDER_DARK else PLACEHOLDER_LIGHT
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .border(1.dp, colors.frame),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = colors.icon,
            modifier = Modifier
                .size(maxWidth * PLACEHOLDER_ICON)
                .drawBehind { drawCircle(colors.fill, radius = size.minDimension * PLACEHOLDER_FILL) },
        )
    }
}

private class PlaceholderColors(val background: Color, val frame: Color, val icon: Color, val fill: Color)

private val PLACEHOLDER_DARK = PlaceholderColors(Color.Black, frame = Color(0xFF3A3A3A), icon = Color(0xFF505050), fill = Color(0xFF1F1F1F))
private val PLACEHOLDER_LIGHT = PlaceholderColors(Color.White, frame = Color(0xFFD6D6D6), icon = Color(0xFFA8A8A8), fill = Color(0xFFEFEFEF))

/** The placeholder's icon to the place, and the filled inside of the icon's ring to the icon (its ring is 320 to 400 of 960). */
private const val PLACEHOLDER_ICON = 0.75f
private const val PLACEHOLDER_FILL = 330f / 960f

/** A part of the mixed cover: the cover cut to its shape around the middle (the cover's own Crop). */
@Composable
private fun Part(track: LibraryTrack, modifier: Modifier) {
    Cover(track, RectangleShape, modifier.fillMaxSize())
}
