package sh.hnet.music.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The handle of the volume, equalizer and pre-amp sliders: an unfilled dot, a ring in the content color. The box
 * around it keeps the tall touch area ([height]); the track leaves a gap around the ring.
 */
@Composable
fun RingThumb(enabled: Boolean = true, height: Dp = 44.dp) {
    val color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Box(Modifier.size(width = RING_SIZE, height = height), contentAlignment = Alignment.Center) {
        Box(Modifier.size(RING_SIZE).border(2.dp, color, CircleShape))
    }
}

/**
 * The thick line of these sliders: the track at 16 dp, as the equalizer draws it. No tick marks for the steps of a
 * stepped slider (the volume's): with that many they would run together into a line of their own along the track.
 */
@Composable
fun ThickTrack(state: SliderState, enabled: Boolean = true) {
    SliderDefaults.Track(
        sliderState = state,
        modifier = Modifier.height(16.dp),
        enabled = enabled,
        drawTick = { _, _ -> },
        thumbTrackGapSize = 4.dp,
    )
}

private val RING_SIZE = 20.dp
