@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.playback.PlayerState
import io.github.supertoq.music.android.ui.components.Cover
import io.github.supertoq.music.android.ui.components.TooltipIconButton

/**
 * The bar above the navigation bar while something is queued (SPEC §9.1). Once the queue has ended its play button
 * plays it again from the start, as Now playing's does, with the same icon.
 */
@Composable
fun MiniPlayer(
    track: LibraryTrack?,
    state: PlayerState,
    onPlayPause: () -> Unit,
    onReplay: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = track?.displayTitle.orEmpty()
    val artists = track?.artists?.joinToString(", ").orEmpty()
    val description = stringResource(R.string.content_description_now_playing, title, artists)
    val (playIcon, playText) = when {
        state.ended -> R.drawable.ic_replay to R.string.content_description_replay
        state.isPlaying -> R.drawable.ic_pause to R.string.content_description_pause
        else -> R.drawable.ic_play_arrow to R.string.content_description_play
    }
    val playLabel = stringResource(playText)
    val onPlay = if (state.ended) onReplay else onPlayPause
    val nextLabel = stringResource(R.string.content_description_next)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(8.dp),
        // It floats over the content, as a floating toolbar does: a light shadow sets it apart where the
        // tone alone is too close to the rows under it (Settings)
        shadowElevation = FLOATING_ELEVATION,
        // At the sides only the shadow's soft edge and a little room between it and the screen's edge
        modifier = modifier
            .padding(horizontal = SIDE_GAP, vertical = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 64.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Cover(track, RectangleShape, Modifier.size(48.dp), player = true)
            Spacer(Modifier.width(COVER_GAP))
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = description
                    customActions = listOf(
                        CustomAccessibilityAction(playLabel) { onPlay(); true },
                        CustomAccessibilityAction(nextLabel) { onNext(); true },
                    )
                },
            ) {
                // As in the player: a long title scrolls, a new track starts from the beginning. The fade fits the
                // gap after the cover; on the right the play button follows, so the title fades out inside its line
                key(title) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.titleMarquee(fade = COVER_GAP, endReach = 0.dp))
                }
                if (artists.isNotEmpty()) {
                    Text(artists, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TooltipIconButton(playIcon, playLabel, onPlay)
            TooltipIconButton(R.drawable.ic_skip_next, nextLabel, onNext, enabled = state.hasNext)
        }
    }
}

/** Between the bar and the screen's left and right edges, its shadow included. */
private val SIDE_GAP = 5.dp

/** Between the cover and the texts. */
private val COVER_GAP = 12.dp

/** M3 elevation level 2. */
private val FLOATING_ELEVATION = 3.dp
