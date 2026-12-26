@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.library.PlaylistRepository
import io.github.supertoq.music.android.library.PlaylistSort
import io.github.supertoq.music.android.library.PlaylistSummary
import io.github.supertoq.music.android.ui.components.DialogConfirmButton
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.formatCount
import io.github.supertoq.music.android.ui.components.settingsRowColors
import io.github.supertoq.music.android.ui.library.PlaylistPicture
import io.github.supertoq.music.android.ui.theme.MusicTheme

/**
 * The Playlist widget's cassette: which playlist it holds, the colour of its label band and whether it starts it
 * shuffled (else from the first track). Fixed at the top: Cancel and Add widget (Save), the cassette as chosen, its
 * label colour and Shuffled; below them the playlists scroll.
 * Opened by the launcher when the widget is placed – Back or Cancel then leave no widget – and again from the
 * widget's settings or from a widget whose playlist was deleted or is empty.
 */
class PlaylistWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Until Add widget: the launcher places nothing
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val app = application as MusicApplication
        val current = app.playlistWidgets.get(id)
        val shuffled = app.playlistWidgets.shuffle(id)
        val band = app.playlistWidgets.band(id)
        setContent {
            MusicTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    PlaylistWidgetConfig(
                        app = app,
                        current = current,
                        shuffled = shuffled,
                        band = band,
                        onCancel = ::finish,
                        onDone = { playlistId, shuffle, chosenBand ->
                            app.playlistWidgets.put(id, playlistId, shuffle, chosenBand)
                            app.widgets.start(redraw = true)
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistWidgetConfig(
    app: MusicApplication,
    current: Long?,
    shuffled: Boolean,
    band: Int,
    onCancel: () -> Unit,
    onDone: (Long, Boolean, Int) -> Unit,
) {
    val all by app.playlists.playlists.collectAsStateWithLifecycle()
    val sort by app.preferences.playlistSort.collectAsStateWithLifecycle(PlaylistSort.RECENTLY_CHANGED)
    val locale = LocalConfiguration.current.locales[0]
    // Starred first and always (it is there even while empty), then the others in the Library's order
    val list = all.orEmpty().let { summaries -> summaries.filter { it.starred } + PlaylistRepository.sort(summaries.filter { !it.starred }, sort, locale) }
    var chosen by rememberSaveable { mutableStateOf(current) }
    var shuffle by rememberSaveable { mutableStateOf(shuffled) }
    var color by rememberSaveable { mutableIntStateOf(band) }
    val selected = list.firstOrNull { it.playlist.id == chosen } ?: list.firstOrNull()
    // Read here: the group's rows are built outside composition's reach of these helpers
    val rows = list.map { it to pluralStringResource(R.plurals.label_track_count, it.tracks.size, formatCount(it.tracks.size)) }
    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
        SettingsPage(
            title = stringResource(R.string.title_playlist_widget),
            onBack = onCancel,
            // A full-screen dialog: X leaves it unsaved, Add widget (Save, for a placed one) at the bar's end
            close = true,
            actions = {
                WidgetConfirm(stringResource(if (current == null) R.string.button_add_widget else R.string.button_save), enabled = selected != null) {
                    selected?.let { onDone(it.playlist.id, shuffle, color) }
                }
            },
            // Fixed under the bar: the cassette as it will look, its label colour and how Play starts
            pinned = {
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CassettePreview(selected?.playlist?.name.orEmpty(), color)
                    SettingsGroup {
                        row { shapes -> BandChoice(color, shapes) { color = it } }
                        // On: Play starts the playlist shuffled; off: from its first track
                        row { shapes -> ShuffleSwitch(shuffle, shapes) { shuffle = it } }
                    }
                }
            },
        ) {
            // Below, scrolling: the playlists, as many as there are
            Box(Modifier.selectableGroup()) {
                SettingsGroup(stringResource(R.string.label_widget_playlist)) {
                    rows.forEach { (summary, count) ->
                        row { shapes -> PlaylistChoice(summary, count, summary == selected, shapes) { chosen = summary.playlist.id } }
                    }
                }
            }
        }
    }
}

/** Shuffled, as a switch: the whole row switches it. Off, Play starts the playlist from its first track. */
@Composable
private fun ShuffleSwitch(checked: Boolean, shapes: ListItemShapes, onChange: (Boolean) -> Unit) {
    SegmentedListItem(
        selected = false,
        onClick = { onChange(!checked) },
        shapes = shapes,
        colors = settingsRowColors(),
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
    ) {
        Text(stringResource(R.string.label_widget_shuffled))
    }
}

@Composable
private fun PlaylistChoice(summary: PlaylistSummary, count: String, selected: Boolean, shapes: ListItemShapes, onSelect: () -> Unit) {
    SegmentedListItem(
        selected = selected,
        onClick = onSelect,
        shapes = shapes,
        colors = settingsRowColors(),
        leadingContent = { PlaylistPicture(summary, 56.dp) },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        supportingContent = { Text(count) },
    ) {
        Text(summary.playlist.name)
    }
}

/** The cassette as the widget will show it, with [name] on its label and its band in [band]; the tape at its start. */
@Composable
private fun CassettePreview(name: String, band: Int) {
    val context = LocalContext.current
    val hand = remember { runCatching { ResourcesCompat.getFont(context, R.font.caveat) }.getOrNull() }
    val width = with(LocalDensity.current) { PREVIEW_WIDTH.roundToPx() }
    val picture = remember(name, band, width) { WidgetBitmaps.cassette(name, 0f, width, hand, band).asImageBitmap() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(picture, contentDescription = null, modifier = Modifier.width(PREVIEW_WIDTH))
    }
}

/**
 * The band's colour as one row – "Label colour" and the chosen colour – opening a menu of the nine as plain colours, the
 * chosen one ticked. Their names only for screen readers: on screen the colour says it.
 */
@Composable
private fun BandChoice(color: Int, shapes: ListItemShapes, onChoose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = CassetteBands.of(color)
    val currentName = stringResource(current.name)
    Box {
        SegmentedListItem(
            selected = false,
            onClick = { open = true },
            shapes = shapes,
            colors = settingsRowColors(),
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BandSwatch(current.color, ticked = false)
                    Icon(painterResource(if (open) R.drawable.ic_arrow_drop_up else R.drawable.ic_arrow_drop_down), contentDescription = null)
                }
            },
            modifier = Modifier.semantics { stateDescription = currentName },
        ) {
            Text(stringResource(R.string.label_widget_band))
        }
        // Anchored at the row's end, below the colour and its arrow: the menu opens under the finger that tapped them
        Box(Modifier.align(Alignment.BottomEnd)) {
            DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                    CassetteBands.all.forEachIndexed { index, offered ->
                        val isSelected = offered.color == current.color
                        val name = stringResource(offered.name)
                        DropdownMenuItem(
                            text = { BandSwatch(offered.color, ticked = isSelected) },
                            shape = MenuDefaults.itemShape(index, CassetteBands.all.size).shape,
                            onClick = { open = false; onChoose(offered.color) },
                            modifier = Modifier.semantics {
                                contentDescription = name
                                role = Role.RadioButton
                                this.selected = isSelected
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A band colour as a small band; [ticked] the chosen one, its tick dark or white as reads on it. */
@Composable
private fun BandSwatch(color: Int, ticked: Boolean) {
    Box(
        Modifier.size(width = 56.dp, height = 24.dp).background(ComposeColor(color), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (ticked) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = if (CassetteBands.light(color)) ComposeColor(0xFF1A1A1A) else ComposeColor.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private val PREVIEW_WIDTH = 280.dp

/**
 * A full-screen dialog's confirming button at its bar's end: Add widget, or Save for a placed one. A filled pill in
 * primary, as a dialog's confirming action, with a little room to the bar's edge.
 */
@Composable
internal fun WidgetConfirm(label: String, enabled: Boolean, onConfirm: () -> Unit) {
    Box(Modifier.padding(end = 8.dp)) {
        DialogConfirmButton(onClick = onConfirm, enabled = enabled) { Text(label) }
    }
}
