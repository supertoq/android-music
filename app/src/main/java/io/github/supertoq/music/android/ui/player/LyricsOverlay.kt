package io.github.supertoq.music.android.ui.player

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.lyrics.LyricsState
import io.github.supertoq.music.android.playback.PlayerConnection
import io.github.supertoq.music.android.playback.PlayerState
import io.github.supertoq.music.android.ui.theme.AppBase

/** Whether the lyrics are shown over the cover. Only in memory: off again after each start of the app. */
internal object LyricsSession {
    var visible by mutableStateOf(false)
}

/** How long a manual scroll holds the following back. */
private const val FOLLOW_PAUSE_MS = 4000L

/**
 * The lyrics over the whole cover: white with black text on the light base, black with white text on the dark one,
 * [opacity] thick. The current line is bold and in full colour, the others at about half. A tap closes it.
 */
@Composable
internal fun LyricsOverlay(
    lyrics: LyricsState,
    state: PlayerState,
    player: PlayerConnection,
    base: AppBase,
    opacity: Float,
    textScale: Float,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = if (base == AppBase.LIGHT) Color.White else Color.Black
    val text = if (base == AppBase.LIGHT) Color.Black else Color.White
    Box(
        modifier
            .fillMaxSize()
            .background(background.copy(alpha = opacity))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        when (lyrics) {
            LyricsState.Loading -> Unit
            LyricsState.Missing -> Text(
                stringResource(R.string.lyrics_not_found),
                color = text.copy(alpha = 0.55f),
                fontSize = (16 * textScale).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
            )
            is LyricsState.Found -> if (lyrics.lyrics.synced) {
                SyncedLines(lyrics, state, player, text, textScale)
            } else {
                // Without timestamps there is nothing to follow: plain text to scroll
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp)) {
                    lyrics.lyrics.lines.forEach { line ->
                        if (line.text.isEmpty()) Spacer(Modifier.height((14 * textScale).dp))
                        else Text(line.text, color = text, fontSize = (20 * textScale).sp, lineHeight = (28 * textScale).sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLines(found: LyricsState.Found, state: PlayerState, player: PlayerConnection, text: Color, textScale: Float) {
    val lines = found.lyrics.lines
    // Polled a few times a second while the overlay is shown; only the line that is current is read in composition
    var position by remember(state.currentId) { mutableLongStateOf(player.positionMs()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.currentId, state.isPlaying, lifecycle) {
        // Only while the app is on screen; paused, seldom (a seek moves the line, too)
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                position = player.positionMs()
                delay(if (state.isPlaying) 250 else 1000)
            }
        }
    }
    val ended = state.ended
    val current by remember(lines, ended) {
        derivedStateOf {
            val at = if (ended) 0L else position
            // The last line whose time has come (lines are sorted), -1 before the first
            var low = 0
            var high = lines.size - 1
            var found = -1
            while (low <= high) {
                val middle = (low + high) ushr 1
                if (lines[middle].timeMs <= at) { found = middle; low = middle + 1 } else high = middle - 1
            }
            found
        }
    }
    // New for each track's lyrics: they start at the top
    val listState = remember(lines) { LazyListState() }
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) {
        if (dragged) paused = true
        else if (paused) {
            delay(FOLLOW_PAUSE_MS)
            paused = false
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Half the height of blank space before and after the lines, so the first and the last one can reach the middle
        val half = maxHeight / 2
        var firstCentering by remember(lines) { mutableStateOf(true) }
        LaunchedEffect(current, paused, lines) {
            if (current < 0 || paused) return@LaunchedEffect
            val index = current + 1 // the leading spacer is item 0
            var item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            if (item == null) {
                listState.scrollToItem(index)
                item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return@LaunchedEffect
            }
            val info = listState.layoutInfo
            val delta = item.offset + item.size / 2f - (info.viewportStartOffset + info.viewportEndOffset) / 2f
            if (firstCentering) listState.scrollBy(delta) else listState.animateScrollBy(delta, tween(350))
            firstCentering = false
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            item { Spacer(Modifier.height(half)) }
            itemsIndexed(lines) { index, line ->
                if (line.text.isEmpty()) {
                    Spacer(Modifier.fillMaxWidth().height((20 * textScale).dp))
                } else {
                    val active = index == current
                    Text(
                        line.text,
                        color = if (active) text else text.copy(alpha = 0.55f),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = (20 * textScale).sp,
                        lineHeight = (28 * textScale).sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = (6 * textScale).dp),
                    )
                }
            }
            item { Spacer(Modifier.height(half)) }
        }
    }
}
