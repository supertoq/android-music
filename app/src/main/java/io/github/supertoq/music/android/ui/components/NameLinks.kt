package io.github.supertoq.music.android.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

/**
 * [names] in one text, each with a dotted line under it and leading to its own page by [onOpen]; the commas between
 * them do neither. The line is drawn, as text decorations know no dots, and takes no room of its own.
 */
@Composable
fun NameLinks(names: List<String>, style: TextStyle, onOpen: (String) -> Unit, modifier: Modifier = Modifier, maxLines: Int = 2) {
    val open by rememberUpdatedState(onOpen)
    val pressed = MaterialTheme.colorScheme.onSurfaceVariant
    val dots = MaterialTheme.colorScheme.outline
    val text = remember(names, pressed) {
        buildAnnotatedString {
            names.forEachIndexed { i, name ->
                if (i > 0) append(NAME_SEPARATOR)
                withLink(LinkAnnotation.Clickable("name$i", TextLinkStyles(pressedStyle = SpanStyle(color = pressed))) { open(name) }) { append(name) }
            }
        }
    }
    val ranges = remember(names) {
        var at = 0
        names.map { name -> TextRange(at, at + name.length).also { at = it.end + NAME_SEPARATOR.length } }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = style,
        color = MaterialTheme.colorScheme.primary,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
        modifier = modifier.drawBehind { layout?.let { shown -> ranges.forEach { dottedLine(shown, it, dots) } } },
    )
}

/** Dots under [range] of the text as laid out, on each line it runs over, as far as it is shown. */
private fun DrawScope.dottedLine(layout: TextLayoutResult, range: TextRange, color: Color) {
    val dot = DOT_SIZE.toPx()
    val step = DOT_STEP.toPx()
    for (line in 0 until layout.lineCount) {
        val start = maxOf(range.start, layout.getLineStart(line))
        val end = minOf(range.end, layout.getLineEnd(line, visibleEnd = true))
        if (start >= end) continue
        val first = layout.getBoundingBox(start)
        val last = layout.getBoundingBox(end - 1)
        val left = minOf(first.left, last.left) + dot / 2
        val right = maxOf(first.right, last.right) - dot / 2
        // Whole steps, stretched a little so the last dot ends with the name
        val steps = ((right - left) / step).toInt().coerceAtLeast(1)
        val y = layout.getLineBaseline(line) + BELOW_BASELINE.toPx()
        drawPoints(List(steps + 1) { Offset(left + (right - left) * it / steps, y) }, PointMode.Points, color, dot, StrokeCap.Round)
    }
}

private const val NAME_SEPARATOR = ", "

/** A dot's diameter, and the way from one dot's middle to the next. */
private val DOT_SIZE = 1.5.dp
private val DOT_STEP = 3.dp

/** The dots' middle below the letters' baseline: clear of most descenders, within the line's own height. */
private val BELOW_BASELINE = 5.5.dp
