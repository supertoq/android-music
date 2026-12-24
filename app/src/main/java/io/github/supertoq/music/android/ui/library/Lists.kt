@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.library.Artist
import io.github.supertoq.music.android.library.ArtistImages
import io.github.supertoq.music.android.library.SectionRow
import io.github.supertoq.music.android.library.Sections
import io.github.supertoq.music.android.library.Sorted
import io.github.supertoq.music.android.library.TrackSort
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.FastScroller
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.SortChip
import io.github.supertoq.music.android.ui.components.TrackNavigation
import io.github.supertoq.music.android.ui.components.TrackRow
import io.github.supertoq.music.android.ui.components.formatCount

/** A list's header row: the count at start, optionally the sort chip at end (SPEC §4.1). */
@Composable
fun ListHeader(count: String, modifier: Modifier = Modifier, sort: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            count,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        sort?.invoke()
    }
}

/** A section's name as shown: the app's name for "Various artists", else the label itself. */
@Composable
fun sectionLabel(label: String): String = if (label == Sections.VARIOUS) stringResource(R.string.label_various_artists) else label

/**
 * The header before a section of a Library list (owner's decision, 22.11.2026): primary, title-large
 * – larger than the names under it (title-small, as Contacts' letters, read smaller than an album's
 * title) –, 16 dp above and 8 below; [modifier] places it in its list.
 */
@Composable
fun SectionHeader(label: String, modifier: Modifier = Modifier) {
    Text(
        sectionLabel(label),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}

/** The fast scroller's label of every row, headers included, as the headers name them. */
@Composable
fun <T> scrollerLabels(rows: List<SectionRow<T>>): List<String> {
    val various = stringResource(R.string.label_various_artists)
    return remember(rows, various) { rows.map { if (it.label == Sections.VARIOUS) various else it.label } }
}

/** A key for a section header that no item's key can equal, the same while items come or go before it. */
fun SectionRow.Header.key(): String = "\u0002section:$label:$occurrence"

/** The count and sort row's key at a list's top: no item's key can equal it (an artist's key is its lower-case name). */
const val LIST_HEADER_KEY = "\u0002list-header"

fun TrackSort.label(): Int = when (this) {
    TrackSort.TITLE -> R.string.label_sort_title
    TrackSort.ARTIST -> R.string.label_sort_artist
    TrackSort.ALBUM -> R.string.label_sort_album
    TrackSort.RECENTLY_ADDED -> R.string.label_sort_recently_added
    TrackSort.MOST_PLAYED -> R.string.label_sort_most_played
}

/** "Artists – Album", each part left out when missing (SPEC §5.1). */
fun trackLine(track: LibraryTrack): String? =
    listOfNotNull(track.artists.joinToString(", ").ifEmpty { null }, track.album?.ifBlank { null })
        .joinToString(" – ").ifEmpty { null }

/**
 * Tracks with count, sort chip and fast scroller: the Tracks view (hidden for now) and No artist.
 *
 * @param headers Section headers between the groups: the Tracks view has them, No artist doesn't
 * @param sortable The sort chip; No artist hides it (owner's request 23.12.2026): its tracks mostly have no tags to sort by
 */
@Composable
fun TrackList(
    viewModel: BrowseViewModel,
    sorted: Sorted<LibraryTrack>,
    state: LazyListState,
    navigation: TrackNavigation,
    modifier: Modifier = Modifier,
    headers: Boolean = false,
    sortable: Boolean = true,
) {
    val sort by viewModel.trackSort.collectAsStateWithLifecycle()
    val current by viewModel.playState.collectAsStateWithLifecycle(null to false)
    val rows = if (headers) sorted.rows else remember(sorted) { Sections.rows(sorted.items, sorted.sections, headers = false) }
    Box(modifier.fillMaxSize()) {
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = 24.dp + LocalBottomOverlay.current), modifier = Modifier.fillMaxSize()) {
            item(key = LIST_HEADER_KEY, contentType = "header") {
                ListHeader(
                    pluralStringResource(R.plurals.label_track_count, sorted.items.size, formatCount(sorted.items.size)),
                    Modifier.padding(horizontal = 16.dp),
                    sort = if (sortable) {
                        { SortChip(TrackSort.entries, sort, { stringResource(it.label()) }, viewModel::setTrackSort) }
                    } else {
                        null
                    },
                )
            }
            items(
                rows,
                key = { row -> if (row is SectionRow.Item) row.item.documentUri else (row as SectionRow.Header).key() },
                contentType = { row -> if (row is SectionRow.Item) "track" else "section" },
            ) { row ->
                when (row) {
                    is SectionRow.Header -> SectionHeader(row.label, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
                    is SectionRow.Item -> TrackRow(
                        track = row.item,
                        supporting = trackLine(row.item),
                        state = BrowseViewModel.stateOf(row.item, current),
                        navigation = navigation,
                        onClick = { viewModel.playFrom(sorted.items, row.index) },
                    )
                }
            }
        }
        FastScroller(state, scrollerLabels(rows), firstItem = 1, modifier = Modifier.align(Alignment.TopEnd), snapToSections = headers && sorted.headers)
    }
}

/** An artist row (SPEC §6.1): the newest own album's cover in a circle, name, what they have. */
@Composable
fun ArtistRow(artist: Artist, avatarSize: Int = 48, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { if (artist.isNone) NoArtistAvatar(avatarSize) else ArtistAvatar(artist, avatarSize) },
        supportingContent = { Text(artistSummary(artist), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    ) {
        Text(if (artist.isNone) stringResource(R.string.label_no_artist) else artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "No artist": a file symbol where an artist has their picture (owner's choice 23.12.2026). */
@Composable
private fun NoArtistAvatar(size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_audio_file), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
fun ArtistAvatar(artist: Artist, size: Int, onOpen: ((ImageBitmap, Rect) -> Unit)? = null) {
    // The artist's own picture from their folder (ArtistImages), else the newest own album's cover as before
    val context = LocalContext.current
    val app = context.applicationContext as MusicApplication
    val covers = app.covers
    // A finished Scan now looks again at once (the scan at each start doesn't, the stored answer stands)
    val lastScan by app.scanner.lastManualScan.collectAsStateWithLifecycle()
    val thumbnail = covers.sizeFor(with(LocalDensity.current) { size.dp.roundToPx() })
    val picture by produceState<ImageBitmap?>(
        initialValue = ArtistImages.known(artist)?.let { covers.cachedImage(it.cover, thumbnail) }?.asImageBitmap(),
        artist.key, artist.name, thumbnail, lastScan,
    ) {
        val found = ArtistImages.find(context, app.database.trackDao(), artist, lastScan)
        value = found?.let { covers.loadImage(it.cover, it.folderUri, thumbnail) }?.asImageBitmap()
    }
    val own = picture
    val avatar = artist.avatar
    if (own != null) {
        // Where [onOpen] is given (the artist page's header), a tap shows the picture large, zooming out of the circle
        // (owner's request 23.12.2026); never on the album cover in its place
        val bounds = remember { arrayOfNulls<Rect>(1) }
        val open = onOpen?.let { open ->
            Modifier
                .onGloballyPositioned { bounds[0] = Rect(it.positionOnScreen(), it.size.toSize()) }
                .clickable(role = Role.Button) { bounds[0]?.let { open(own, it) } }
        } ?: Modifier
        Image(
            own,
            contentDescription = if (onOpen != null) stringResource(R.string.content_description_show_artist_picture) else null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(CircleShape).then(open),
        )
    } else if (avatar != null) {
        Cover(avatar, CircleShape, Modifier.size(size.dp))
    } else {
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_person), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

/** "3 albums", else "Appears on 2 albums", else the number of tracks. */
@Composable
fun artistSummary(artist: Artist): String = when {
    artist.ownAlbums.isNotEmpty() -> pluralStringResource(R.plurals.label_album_count, artist.ownAlbums.size, formatCount(artist.ownAlbums.size))
    artist.appearsOn.isNotEmpty() -> pluralStringResource(R.plurals.label_artist_appears_on, artist.appearsOn.size, formatCount(artist.appearsOn.size))
    else -> pluralStringResource(R.plurals.label_track_count, artist.tracks.size, formatCount(artist.tracks.size))
}
