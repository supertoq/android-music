package io.github.supertoq.music.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val THUMB_HEIGHT = 48.dp
private val TOUCH_WIDTH = 48.dp
private val BUBBLE_SIZE = 64.dp

/**
 * Fast scroller over a [LazyListState]: [sections] has a label for every item from [firstItem] on
 * (section headers included). With [snapToSections] a drag moves the list only to the start of the
 * section the bubble shows – its header –, never inside it.
 */
@Composable
fun FastScroller(state: LazyListState, sections: List<String>, firstItem: Int, modifier: Modifier = Modifier, snapToSections: Boolean = false) = FastScroller(
    itemCount = sections.size,
    sections = sections,
    snapToSections = snapToSections,
    listFraction = {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        val first = items.firstOrNull()
        if (first == null) 0f else {
            val start = info.viewportStartOffset
            val end = info.viewportEndOffset
            // The first item counts with the part of it already scrolled out, so the thumb moves with every pixel
            val position = first.index + hiddenShare(first.offset, first.size, start) - firstItem
            val shown = items.sumOf { visibleShare(it.offset, it.size, start, end).toDouble() }.toFloat()
            scrollFraction(position, shown, sections.size)
        }
    },
    isScrolling = { state.isScrollInProgress },
    scrollTo = { state.scrollToItem(it + firstItem) },
    modifier = modifier,
)

@Composable
fun FastScroller(state: LazyGridState, sections: List<String>, firstItem: Int, modifier: Modifier = Modifier, snapToSections: Boolean = false) = FastScroller(
    itemCount = sections.size,
    sections = sections,
    snapToSections = snapToSections,
    listFraction = {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        val first = items.firstOrNull()
        if (first == null) 0f else {
            val start = info.viewportStartOffset
            val end = info.viewportEndOffset
            // A row scrolls out as a whole: its part already gone counts for each of its items
            val rowItems = items.count { it.row == first.row }
            val position = first.index + hiddenShare(first.offset.y, first.size.height, start) * rowItems - firstItem
            val shown = items.sumOf { visibleShare(it.offset.y, it.size.height, start, end).toDouble() }.toFloat()
            scrollFraction(position, shown, sections.size)
        }
    },
    isScrolling = { state.isScrollInProgress },
    scrollTo = { state.scrollToItem(it + firstItem) },
    modifier = modifier,
)

/** The share of an item (at [offset], [size] long) already scrolled out above [start]. */
private fun hiddenShare(offset: Int, size: Int, start: Int): Float = ((start - offset).coerceIn(0, size)).toFloat() / size.coerceAtLeast(1)

/** The share of an item that lies within [start]…[end]. */
private fun visibleShare(offset: Int, size: Int, start: Int, end: Int): Float =
    ((minOf(offset + size, end) - maxOf(offset, start)).coerceAtLeast(0)).toFloat() / size.coerceAtLeast(1)

/**
 * Where the list stands, 0 at its top and 1 at its end: items scrolled past over items that can be scrolled past.
 * Both counted in parts of items, so the value runs smoothly with the list instead of in steps of a row.
 */
private fun scrollFraction(position: Float, shown: Float, count: Int): Float = (position / (count - shown).coerceAtLeast(1f)).coerceIn(0f, 1f)

/**
 * The app's one custom control (SPEC §5.5): a thumb on the end edge, shown while the list scrolls
 * and 1.5 s after; it follows the list smoothly ([listFraction], in parts of items); dragging maps its
 * position proportionally to the list (not to the content's height) and shows the section of that
 * place in a bubble. Hidden from TalkBack, which pages.
 */
@Composable
private fun FastScroller(
    itemCount: Int,
    sections: List<String>,
    snapToSections: Boolean,
    listFraction: () -> Float,
    isScrolling: () -> Boolean,
    scrollTo: suspend (Int) -> Unit,
    modifier: Modifier,
) {
    if (itemCount < 2) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(false) }
    val scrolling = isScrolling()
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) shown = true else { delay(1500); shown = false }
    }
    // Read by the gesture when it happens, not captured when it started
    val count by rememberUpdatedState(itemCount)
    val labels by rememberUpdatedState(sections)
    val snap by rememberUpdatedState(snapToSections)
    val scrollToState by rememberUpdatedState(scrollTo)

    BoxWithConstraints(modifier.fillMaxHeight().padding(bottom = LocalBottomOverlay.current).clearAndSetSemantics {}) {
        val density = LocalDensity.current
        val trackPx = with(density) { (maxHeight - THUMB_HEIGHT).toPx() }.coerceAtLeast(1f)
        val listPosition = listFraction()
        val fraction = if (dragging) dragFraction else listPosition
        val thumbY = (fraction * trackPx).roundToInt()
        val index = (fraction * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
        val trackPxNow by rememberUpdatedState(trackPx)
        val listFractionNow by rememberUpdatedState(listPosition)

        AnimatedVisibility(
            visible = shown || dragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, thumbY) },
        ) {
            Row(Modifier.height(THUMB_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
                val label = sections.getOrElse(index) { "" }
                // A list without labels (Most played) scrolls without a bubble
                if (dragging && label.isNotEmpty()) {
                    // A letter fits the round bubble; a month or "Various artists" widens it towards the start,
                    // its bottom end corner still pointing at the thumb
                    Box(
                        Modifier
                            .requiredHeight(BUBBLE_SIZE)
                            .widthIn(min = BUBBLE_SIZE)
                            .offset(y = (THUMB_HEIGHT - BUBBLE_SIZE) / 2)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 3.dp, bottomStart = 12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(24.dp))
                }
                Box(
                    Modifier
                        .size(TOUCH_WIDTH, THUMB_HEIGHT)
                        .pointerInput(Unit) {
                            var job: Job? = null
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragFraction = listFractionNow
                                    dragging = true
                                },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false },
                            ) { change, amount ->
                                change.consume()
                                dragFraction = (dragFraction + amount / trackPxNow).coerceIn(0f, 1f)
                                var target = (dragFraction * (count - 1)).roundToInt()
                                // Back to the section's first row, its header: the list stands still while the bubble's label stays
                                if (snap) while (target > 0 && labels.getOrNull(target - 1) == labels.getOrNull(target)) target--
                                job?.cancel()
                                job = scope.launch { scrollToState(target) }
                            }
                        },
                ) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                            .size(8.dp, THUMB_HEIGHT)
                            .clip(CircleShape)
                            .background(if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
            }
        }
    }
}
