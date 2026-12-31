@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.LYRICS_OPACITY_RANGE
import io.github.supertoq.music.android.LYRICS_TEXT_SCALE_RANGE
import io.github.supertoq.music.android.LYRICS_STEP
import io.github.supertoq.music.android.lyricsStep
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.RingThumb
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.SettingsStaticRow
import io.github.supertoq.music.android.ui.components.ThickTrack
import io.github.supertoq.music.android.ui.components.settingsRowColors

/**
 * Settings › Lyrics: where the .lrc files are looked for, and how the lyrics look over the cover (size of the
 * text, opacity of the background). The folders besides the album's own are prepared but can't be added yet.
 */
@Composable
fun LyricsSettingsScreen(onBack: () -> Unit) {
    val preferences = (LocalContext.current.applicationContext as MusicApplication).preferences
    val scope = rememberCoroutineScope()
    val scaleRead by preferences.lyricsTextScale.collectAsStateWithLifecycle(null)
    val opacityRead by preferences.lyricsOpacity.collectAsStateWithLifecycle(null)
    val enabledRead by preferences.lyricsEnabled.collectAsStateWithLifecycle(null)
    SettingsPage(title = stringResource(R.string.title_settings_lyrics), onBack = onBack) {
        // Read before the sliders are drawn, so they show as they will stay
        val scale = scaleRead ?: return@SettingsPage
        val opacity = opacityRead ?: return@SettingsPage
        val enabled = enabledRead ?: return@SettingsPage
        Column {
            SettingsGroup {
                row { shapes ->
                    SegmentedListItem(
                        checked = enabled,
                        onCheckedChange = { on -> scope.launch { preferences.setLyricsEnabled(on) } },
                        shapes = shapes,
                        colors = settingsRowColors(),
                        trailingContent = { Switch(checked = enabled, onCheckedChange = null) },
                    ) {
                        Text(stringResource(R.string.label_lyrics_enabled))
                    }
                }
            }
            SettingsNote(stringResource(R.string.desc_lyrics_page), modifier = Modifier.padding(top = 8.dp))
        }
        Column {
            SettingsGroup(stringResource(R.string.title_lyrics_locations)) {
                row { shapes ->
                    SettingsStaticRow(shapes, R.drawable.ic_folder, stringResource(R.string.label_lyrics_album_folder), stringResource(R.string.desc_lyrics_album_folder))
                }
                row { shapes ->
                    // Not available yet: the folder picker and the list of chosen folders come in a later version
                    SettingsStaticRow(shapes, R.drawable.ic_add, stringResource(R.string.label_lyrics_add_folder), stringResource(R.string.desc_lyrics_add_folder), enabled = false)
                }
            }
            SettingsNote(stringResource(R.string.desc_lyrics_files), modifier = Modifier.padding(top = 8.dp))
        }
        SettingsGroup(stringResource(R.string.title_lyrics_display)) {
            row { shapes ->
                PercentSliderRow(
                    shapes, stringResource(R.string.label_lyrics_text_size), saved = scale, range = LYRICS_TEXT_SCALE_RANGE,
                    onChange = { scope.launch { preferences.setLyricsTextScale(it) } },
                )
            }
            row { shapes ->
                PercentSliderRow(
                    shapes, stringResource(R.string.label_lyrics_opacity), saved = opacity, range = LYRICS_OPACITY_RANGE,
                    description = stringResource(R.string.desc_lyrics_opacity),
                    onChange = { scope.launch { preferences.setLyricsOpacity(it) } },
                )
            }
        }
        SettingsNote(stringResource(R.string.desc_lyrics_player))
    }
}

/** A value in 10 % steps (LYRICS_STEP) over [range], shown as a percentage; saved when the finger lets go. */
@Composable
private fun PercentSliderRow(
    shapes: ListItemShapes,
    title: String,
    saved: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    description: String? = null,
) {
    val steps = ((range.endInclusive - range.start) / LYRICS_STEP).roundToInt() - 1
    val slider = remember(saved) { SliderState(value = saved, steps = steps, trackRange = range) }
    val value = slider.value
    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    if (description != null) {
                        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    stringResource(R.string.label_percent, (value * 100).roundToInt()),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
            Slider(
                state = slider,
                onValueChange = { slider.value = lyricsStep(it, range) },
                onValueChangeFinished = { onChange(slider.value) },
                thumb = { RingThumb(dot = true) },
                track = { ThickTrack(it, range, stops = steps + 2) },
            )
        }
    }
}
