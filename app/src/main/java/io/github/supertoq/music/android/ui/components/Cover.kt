@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.library.Albums
import io.github.supertoq.music.android.playback.VinylCover
import io.github.supertoq.music.android.ui.theme.LocalAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A track's cover – the file's own picture, else its folder image – square and cropped, or the
 * placeholder (SPEC §4.5) when it has none.
 * The placeholder also shows while the picture loads, so nothing jumps. [player] marks the mini
 * player and now playing, whose neighbouring tracks' covers are loaded ahead.
 */
@Composable
fun Cover(track: LibraryTrack?, shape: Shape, modifier: Modifier = Modifier, player: Boolean = false) {
    BoxWithConstraints(modifier.clip(shape)) {
        val px = with(LocalDensity.current) { maxWidth.roundToPx() }
        val covers = (LocalContext.current.applicationContext as MusicApplication).covers
        val size = covers.sizeFor(px)
        // The player's surfaces tell the cache which sizes to load ahead for the next track
        if (player) SideEffect { covers.notePlayerSize(size) }
        val shown = remember { ShownCover() }
        val image by produceState<ImageBitmap?>(
            initialValue = track?.let { covers.cached(it, size)?.asImageBitmap() },
            // The folder image too: one added or replaced beside an unchanged file shows without a restart
            track?.documentUri, track?.lastModified, track?.folderCover, size,
        ) {
            // The state outlives a change of track (the mini player keeps its place). The next track
            // of the same album keeps the picture shown until its own is decoded (usually the same
            // cover), so skipping doesn't flash the placeholder; another album's picture is dropped
            val album = track?.let(::albumOf)
            val cached = track?.let { covers.cached(it, size) }
            val sameAlbum = album != null && album == shown.album && track.hasCover
            value = cached?.asImageBitmap() ?: if (sameAlbum) value else null
            shown.album = album
            if (cached == null && track?.hasCover == true) value = covers.load(track, size)?.asImageBitmap()
        }
        val picture = image
        if (picture != null) {
            Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            CoverPlaceholder()
        }
    }
}

/** The album of the picture a cover shows, kept across changes of track. */
private class ShownCover {
    var album: String? = null
}

private fun albumOf(track: LibraryTrack): String? = if (track.album.isNullOrBlank()) null else Albums.keyOf(track)

/** The placeholder: the same record as in the notification, in the accent colour, on a plain surface. */
@Composable
private fun CoverPlaceholder() {
    val accent = LocalAccent.current.toArgb()
    val vinyl by produceState<ImageBitmap?>(VinylCover.peek(accent)?.asImageBitmap(), accent) {
        value = withContext(Dispatchers.Default) { VinylCover.get(accent).asImageBitmap() }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        vinyl?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, filterQuality = FilterQuality.High, modifier = Modifier.fillMaxSize()) }
    }
}
