package io.github.supertoq.music.android.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.library.Artist
import io.github.supertoq.music.android.library.ArtistImages
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The artist's own picture large, over everything (owner's request 23.12.2026): the square the circle shows, cropped as
 * everywhere, as wide as the display less a margin on each side, at most [PREVIEW_MAX] (tablets), and never taller than
 * the room between the system bars. It zooms out of the circle it was tapped on, [from] on the screen, and back into it
 * when closed; only the layer moves, nothing is drawn anew. The dialog's window has no animation of its own and the
 * circle is found on the screen, not in a window, so the picture ends exactly in the circle (owner's report 23.12.2026:
 * it twitched there). A tap anywhere, the picture too, or Back closes it. The
 * circle's [small] picture stands in until the larger one is there (the size Now playing's cover has).
 */
@Composable
fun ArtistPicturePreview(artist: Artist, small: ImageBitmap, from: Rect, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as MusicApplication
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(ZOOM_MS, easing = FastOutSlowInEasing))
            onClose()
        }
    }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(ZOOM_MS, easing = FastOutSlowInEasing)) }
    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Its own dim, which fades with the zoom, in place of the dialog's sudden one
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            // The zoom is the only movement: no fading and shrinking of the window after it
            window?.setWindowAnimations(0)
        }
        val insets = WindowInsets.safeDrawing
        // Where this window lies on the screen, to place the circle in it
        var origin by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionOnScreen() }
                .drawBehind { drawRect(Color.Black, alpha = SCRIM * progress.value) }
                .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.button_close)) { close() },
        ) {
            val density = LocalDensity.current
            val top = insets.getTop(density)
            val bottom = insets.getBottom(density)
            val margin = with(density) { PREVIEW_MARGIN.roundToPx() }
            val side = minOf(
                constraints.maxWidth - 2 * margin,
                with(density) { PREVIEW_MAX.roundToPx() },
                constraints.maxHeight - top - bottom - 2 * margin,
            ).coerceAtLeast(1)
            val left = (constraints.maxWidth - side) / 2
            val upper = top + (constraints.maxHeight - top - bottom - side) / 2
            val large by produceState<ImageBitmap?>(null, artist.key, side) {
                value = ArtistImages.known(artist)?.let { app.covers.loadImage(it.cover, it.folderUri, app.covers.sizeFor(side)) }?.asImageBitmap()
            }
            Image(
                large ?: small,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset { IntOffset(left, upper) }
                    .size(with(density) { side.toDp() })
                    .graphicsLayer {
                        val p = progress.value
                        val circle = from.translate(-origin)
                        val scale = circle.width / side + (1f - circle.width / side) * p
                        scaleX = scale
                        scaleY = scale
                        translationX = (circle.center.x - (left + side / 2f)) * (1f - p)
                        translationY = (circle.center.y - (upper + side / 2f)) * (1f - p)
                        // Faded in out of the circle and out again into it, which shows the picture itself: nothing
                        // to line up at the end (owner's request 23.12.2026)
                        alpha = (p / FADE_SHARE).coerceIn(0f, 1f)
                        // From the circle to a square with slightly rounded corners
                        shape = RoundedCornerShape(percent = (50f + (CORNER_PERCENT - 50f) * p).roundToInt())
                        clip = true
                    },
            )
        }
    }
}

/** How long the zoom out of the circle takes, and back. */
private const val ZOOM_MS = 250

/** How dark the dim behind the picture is once open. */
private const val SCRIM = 0.85f

/** The room left on each side of the picture, and its widest (on tablets; phones stay below it). */
private val PREVIEW_MARGIN = 16.dp
private val PREVIEW_MAX = 480.dp

/** The share of the zoom, next to the circle, over which the picture fades in and out. */
private const val FADE_SHARE = 1f / 3

/** The open picture's corners, in percent of its side. */
private const val CORNER_PERCENT = 4f
