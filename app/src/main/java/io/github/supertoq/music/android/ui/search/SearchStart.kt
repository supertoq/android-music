package io.github.supertoq.music.android.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.LocalBottomOverlay
import io.github.supertoq.music.android.ui.components.boldNamesResource

/** The Search page before anything is typed: a cassette with its tape pulled out under a magnifying glass, and what can be typed. */
@Composable
fun SearchStart(modifier: Modifier = Modifier) =
    SearchPicture(R.drawable.search_tape_dark, R.drawable.search_tape_light, AnnotatedString(stringResource(R.string.msg_search_empty)), modifier)

/** The Search page when nothing matches [query]: the same picture with a cross in the glass. */
@Composable
fun SearchNothing(query: String, modifier: Modifier = Modifier) =
    SearchPicture(R.drawable.search_none_dark, R.drawable.search_none_light, boldNamesResource(R.string.msg_search_no_results, query), modifier)

/**
 * A picture, drawn once for each base, over a [text]. With the keyboard open the picture shrinks to the room there is,
 * and gives way to the text when that is too little.
 */
@Composable
private fun SearchPicture(@DrawableRes dark: Int, @DrawableRes light: Int, text: AnnotatedString, modifier: Modifier) {
    val picture = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) dark else light
    BoxWithConstraints(modifier.fillMaxSize().padding(bottom = LocalBottomOverlay.current).padding(horizontal = 24.dp, vertical = 16.dp)) {
        val height = minOf(PICTURE_HEIGHT, maxHeight - TEXT_ROOM, maxWidth / PICTURE_RATIO)
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (height >= PICTURE_LEAST) {
                Image(painterResource(picture), contentDescription = null, modifier = Modifier.height(height).aspectRatio(PICTURE_RATIO, matchHeightConstraintsFirst = true))
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                // Always the height of two lines, so the picture stays in place when the text changes
                minLines = 2,
            )
        }
    }
}

/** The pictures' width by their height, 1104 by 795 pixels. */
private const val PICTURE_RATIO = 1104f / 795f

/** The picture's height where there is room, and the least it is still worth showing at. */
private val PICTURE_HEIGHT = 208.dp
private val PICTURE_LEAST = 88.dp

/** Kept free for the text and the space above it. */
private val TEXT_ROOM = 80.dp
