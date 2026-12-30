@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.settingsRowColors
import io.github.supertoq.music.android.ui.components.SettingsGroupHeader
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.SettingsRadioRow
import io.github.supertoq.music.android.ui.player.FormatLabelPosition
import io.github.supertoq.music.android.ui.player.SeekBarPreview
import io.github.supertoq.music.android.ui.player.VolumeSliderStyle
import io.github.supertoq.music.android.ui.player.VolumeTrackPreview
import io.github.supertoq.music.android.ui.theme.AccentColor
import io.github.supertoq.music.android.ui.theme.AppBase
import io.github.supertoq.music.android.ui.theme.AppIcon
import io.github.supertoq.music.android.ui.theme.LauncherIcon
import io.github.supertoq.music.android.ui.theme.AppearanceSettings
import io.github.supertoq.music.android.ui.theme.LocalAccentOnCover
import io.github.supertoq.music.android.ui.theme.SecondAccentDefault
import io.github.supertoq.music.android.ui.theme.SecondAccents
import io.github.supertoq.music.android.ui.theme.secondAccentOn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import kotlin.math.roundToInt
import io.github.supertoq.music.android.FORMAT_LABEL_OPACITY_DEFAULT
import io.github.supertoq.music.android.FORMAT_LABEL_OPACITY_RANGE
import io.github.supertoq.music.android.PLAYER_TEXT_SCALE_RANGE
import io.github.supertoq.music.android.SHEET_FOLLOW_DEFAULT
import io.github.supertoq.music.android.SHEET_FOLLOW_STEPS
import io.github.supertoq.music.android.ui.components.RingThumb
import io.github.supertoq.music.android.ui.components.ThickTrack

/**
 * The colours on offer for Accent Color, drawn as they are on either base, with the names the Theming row in Settings
 * shows.
 */
private val NAMED_SWATCHES = listOf(
    AccentColor to R.string.label_color_orange,
    Color(0xFFFFD54F) to R.string.label_color_amber,
    Color(0xFFF2E394) to R.string.label_color_sand,
    Color(0xFFEF3350) to R.string.label_color_crimson,
    Color(0xFFEF5350) to R.string.label_color_red,
    Color(0xFF4DB6AC) to R.string.label_color_teal,
    Color(0xFF4DD0E1) to R.string.label_color_cyan,
    Color(0xFF64B5F6) to R.string.label_color_sky_blue,
    Color(0xFFE0E0E0) to R.string.label_color_light_gray,
)
private val SWATCHES = NAMED_SWATCHES.map { it.first }

/** The first accent's name for the Theming row in Settings: a swatch's own, or custom for one typed in as hex. */
@StringRes
internal fun accentNameOf(color: Color): Int =
    NAMED_SWATCHES.firstOrNull { it.first.toArgb() == color.toArgb() }?.second ?: R.string.label_color_custom

/** The colours on offer for "Output page accent color" (on the light base each drawn darker, the white as black). */
private val IN_MUSIC_SWATCHES = SecondAccents.map { it.color }

/** Both pickers in two even rows: ten swatches each (the first accent's nine and its own colour). */
private const val SWATCHES_PER_ROW = 5

/**
 * Settings > Theming: the base (dark or light), the system bars' tint, the launcher icon, the two accents with a preview, and a way back to their defaults.
 * (Settings > Interface and behavior, below, shares this file's cards.)
 */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as MusicApplication).preferences
    val scope = rememberCoroutineScope()
    val appearance by preferences.appearance.collectAsStateWithLifecycle(AppearanceSettings())
    val formatOpacity by preferences.formatLabelOpacity.collectAsStateWithLifecycle(FORMAT_LABEL_OPACITY_DEFAULT)
    // The seek bar in the preview as the Color the seek bar switch under it has it
    val seekBarAccent by preferences.seekBarAccent.collectAsStateWithLifecycle(false)
    SettingsPage(title = stringResource(R.string.title_settings_appearance), onBack = onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.selectableGroup()) {
                SettingsGroup(stringResource(R.string.title_appearance_base)) {
                    listOf(AppBase.DARK to R.string.label_base_dark, AppBase.LIGHT to R.string.label_base_light).forEach { (base, label) ->
                        row { shapes ->
                            SettingsRadioRow(shapes, stringResource(label), selected = appearance.base == base, onSelect = {
                                scope.launch { preferences.setAppearanceBase(base) }
                            })
                        }
                    }
                }
            }
            // A card of its own right under the theme, without a group title: a switch, not a third choice
            SettingsGroup {
                row { shapes ->
                    DescribedSwitchRow(
                        shapes, stringResource(R.string.label_tint_system_bars), stringResource(R.string.desc_tint_system_bars),
                        checked = appearance.tintSystemBars,
                        onChange = { on -> scope.launch { preferences.setTintSystemBars(on) } },
                    )
                }
            }
        }
        // The launcher icon, chosen by hand: MainActivity switches it once the choice is stored
        val appIcon by preferences.appIcon.collectAsStateWithLifecycle(null)
        val launcherNow = remember { AppIcon.current(context) }
        Column(Modifier.padding(top = 16.dp)) {
            SettingsGroup(stringResource(R.string.title_app_icon)) {
                row { shapes ->
                    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        AppIconPicker(chosen = appIcon ?: launcherNow, onChoose = { scope.launch { preferences.setAppIcon(it) } })
                    }
                }
            }
            SettingsNote(stringResource(R.string.desc_appearance_icon), modifier = Modifier.padding(top = 8.dp))
        }
        Preview(formatOpacity, seekBarAccent)
        // Right under the preview, whose seek bar follows it, without a group title
        Column(Modifier.padding(top = 8.dp)) {
            ColorSection(title = null, description = null) {
                CardSwitchRow(stringResource(R.string.label_seek_bar_accent), checked = seekBarAccent, onChange = { on -> scope.launch { preferences.setSeekBarAccent(on) } })
            }
        }
        Column(Modifier.padding(top = 16.dp, bottom = 24.dp)) {
            SettingsGroupHeader(stringResource(R.string.title_color_customization))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ColorSection(stringResource(R.string.title_accent_1), stringResource(R.string.desc_accent_1)) {
                    AccentPicker(
                        swatches = SWATCHES,
                        chosen = appearance.accent1,
                        withHexField = true,
                        onChoose = { scope.launch { preferences.setAppearanceAccent1(it) } },
                    )
                }
                ColorSection(stringResource(R.string.title_accent_2), stringResource(R.string.desc_accent_2)) {
                    // Until one is chosen the default (white, black on the light base) is in force, and its swatch shows it
                    AccentPicker(
                        swatches = IN_MUSIC_SWATCHES,
                        chosen = appearance.accent2 ?: SecondAccentDefault,
                        withHexField = false,
                        // On the light base each shows as it is drawn there: darker, the white as black
                        shown = { secondAccentOn(appearance.base, it) },
                        onChoose = { scope.launch { preferences.setAppearanceAccent2(it) } },
                    )
                }
            }
            // Right under the colours it puts back
            OutlinedButton(
                onClick = { scope.launch { preferences.resetAppearanceColors() } },
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Icon(painterResource(R.drawable.ic_history), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.button_reset_colors), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/**
 * Settings > Interface and behavior: the player's text size, where the codec label stands, how the volume slider
 * looks, the queue swipe and how the Now playing sheet follows the finger (the seek bar's colour is under Theming),
 * then Visibility: what shows in the app, the star button on the cover among it. The player's settings on the same
 * cards as Theming, the volume slider and Visibility as rows like Playback's.
 */
@Composable
fun DisplayBehaviorScreen(onBack: () -> Unit) {
    val preferences = (LocalContext.current.applicationContext as MusicApplication).preferences
    val scope = rememberCoroutineScope()
    val formatPosition by preferences.formatLabelPosition.collectAsStateWithLifecycle(FormatLabelPosition.ABOVE_TITLE)
    val sheetFollow by preferences.sheetFollow.collectAsStateWithLifecycle(SHEET_FOLLOW_DEFAULT)
    val formatOpacity by preferences.formatLabelOpacity.collectAsStateWithLifecycle(FORMAT_LABEL_OPACITY_DEFAULT)
    val textScale by preferences.playerTextScale.collectAsStateWithLifecycle(PLAYER_TEXT_SCALE_RANGE.first)
    val textRoom by preferences.playerTextRoom.collectAsStateWithLifecycle(null)
    val equalizerInSettings by preferences.equalizerInSettings.collectAsStateWithLifecycle(false)
    val pageCovers by preferences.pageCovers.collectAsStateWithLifecycle(true)
    val volumeSlider by preferences.volumeSlider.collectAsStateWithLifecycle(VolumeSliderStyle.CAPSULE)
    val volumeTicks by preferences.volumeTicks.collectAsStateWithLifecycle(false)
    val queueSwipe by preferences.queueSwipe.collectAsStateWithLifecycle(false)
    val coverStar by preferences.coverStar.collectAsStateWithLifecycle(true)
    SettingsPage(title = stringResource(R.string.title_settings_display_behavior), onBack = onBack) {
        // The player's groups first: the size of its text, then its parts in the order they stand from top to bottom:
        // the codec label, the volume slider; then the queue swipe and how the sheet follows the finger, and Visibility,
        // what is shown or not, last. Each title stands above its card, like a group's.
        // Title, artist, album and codec label together, only as far as the player measured room below the cover
        Column {
            SettingsGroupHeader(stringResource(R.string.title_player_text_size))
            ColorSection(title = null, description = stringResource(R.string.desc_player_text_size)) {
                val top = textRoom?.coerceAtMost(PLAYER_TEXT_SCALE_RANGE.last)
                if (top != null && top > PLAYER_TEXT_SCALE_RANGE.first) {
                    PercentSlider(
                        minOf(textScale, top), PLAYER_TEXT_SCALE_RANGE.first..top, label = stringResource(R.string.label_player_text_size),
                        onChange = { scope.launch { preferences.setPlayerTextScale(it) } },
                    )
                } else {
                    PercentSlider(PLAYER_TEXT_SCALE_RANGE.first, PLAYER_TEXT_SCALE_RANGE, label = stringResource(R.string.label_player_text_size), onChange = {}, enabled = false)
                    Text(
                        stringResource(if (top == null) R.string.msg_player_text_unknown else R.string.msg_player_text_no_room),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Where the codec label stands, if anywhere, and how opaque its backdrop is (kept for when it shows again)
        Column(Modifier.padding(top = 16.dp)) {
            SettingsGroupHeader(stringResource(R.string.title_format_label))
            ColorSection(title = null, description = null) {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        FormatLabelPosition.OFF to R.string.label_format_off,
                        FormatLabelPosition.COVER to R.string.label_format_on_cover,
                        FormatLabelPosition.ABOVE_TITLE to R.string.label_format_above_title,
                        // Above the seek bar is hidden for now; Now playing still draws it
                        // where it was chosen before. Back with: FormatLabelPosition.ABOVE_SEEK_BAR to R.string.label_format_above_seek_bar
                    ).forEach { (position, label) ->
                        CardRadioRow(stringResource(label), selected = formatPosition == position, onSelect = {
                            scope.launch { preferences.setFormatLabelPosition(position) }
                        })
                    }
                }
                PercentSlider(
                    formatOpacity, FORMAT_LABEL_OPACITY_RANGE, label = stringResource(R.string.label_format_opacity),
                    onChange = { scope.launch { preferences.setFormatLabelOpacity(it) } },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // Under the group, small
            SettingsNote(stringResource(R.string.desc_format_label), modifier = Modifier.padding(top = 8.dp))
        }
        // How the volume slider in Now playing looks, each choice with a small picture of it; rows as in Playback
        Column(Modifier.padding(top = 16.dp).selectableGroup()) {
            SettingsGroup(stringResource(R.string.title_volume_slider)) {
                listOf(
                    VolumeSliderStyle.CAPSULE to R.string.label_volume_slider_capsule,
                    VolumeSliderStyle.SCALE to R.string.label_volume_slider_scale,
                    VolumeSliderStyle.SEGMENTS to R.string.label_volume_slider_segments,
                ).forEach { (style, label) ->
                    row { shapes ->
                        SegmentedListItem(
                            selected = volumeSlider == style,
                            onClick = { scope.launch { preferences.setVolumeSlider(style) } },
                            shapes = shapes,
                            colors = settingsRowColors(),
                            leadingContent = { RadioButton(selected = volumeSlider == style, onClick = null) },
                            trailingContent = { VolumeTrackPreview(style, PREVIEW_VOLUME, width = PREVIEW_WIDTH) },
                        ) {
                            Text(stringResource(label))
                        }
                    }
                }
                // Under the styles, off by default; Capsule has no marks, so it never ticks
                row { shapes ->
                    SegmentedListItem(
                        checked = volumeTicks,
                        onCheckedChange = { on -> scope.launch { preferences.setVolumeTicks(on) } },
                        shapes = shapes,
                        colors = settingsRowColors(),
                        trailingContent = { Switch(checked = volumeTicks, onCheckedChange = null) },
                    ) {
                        Text(stringResource(R.string.label_volume_ticks))
                    }
                }
            }
        }
        // A swipe up under the play button in Now playing opens the queue (off by default)
        Column(Modifier.padding(top = 16.dp)) {
            SettingsGroup(stringResource(R.string.title_queue_swipe)) {
                row { shapes ->
                    DescribedSwitchRow(
                        shapes, stringResource(R.string.label_queue_swipe), stringResource(R.string.desc_queue_swipe),
                        checked = queueSwipe,
                        onChange = { on -> scope.launch { preferences.setQueueSwipe(on) } },
                    )
                }
            }
        }
        // How closely now playing follows the finger when it is swiped up out of the mini player or down to close
        Column(Modifier.padding(top = 16.dp)) {
            SettingsGroupHeader(stringResource(R.string.title_sheet_follow))
            ColorSection(title = null, description = stringResource(R.string.desc_sheet_follow)) {
                SheetFollowSlider(sheetFollow, label = stringResource(R.string.title_sheet_follow), onChange = { scope.launch { preferences.setSheetFollow(it) } })
            }
        }
        // What shows in the app, each switched on or off here, in this order: the star button on the cover in Now
        // playing (starring stays in its three-dot menu), the pictures at the top of artist and genre pages, the
        // equaliser's own row under Settings > Sound. Last, after the player's groups. A group's rows as in Playback,
        // each with its description
        Column(Modifier.padding(top = 16.dp, bottom = 24.dp)) {
            SettingsGroup(stringResource(R.string.title_visibility)) {
                row { shapes ->
                    DescribedSwitchRow(
                        shapes, stringResource(R.string.label_cover_star), stringResource(R.string.desc_cover_star),
                        checked = coverStar,
                        onChange = { on -> scope.launch { preferences.setCoverStar(on) } },
                    )
                }
                row { shapes ->
                    DescribedSwitchRow(
                        shapes, stringResource(R.string.label_page_covers), stringResource(R.string.desc_page_covers),
                        checked = pageCovers,
                        onChange = { on -> scope.launch { preferences.setPageCovers(on) } },
                    )
                }
                row { shapes ->
                    DescribedSwitchRow(
                        shapes, stringResource(R.string.label_equalizer_in_settings), stringResource(R.string.desc_equalizer_in_settings),
                        checked = equalizerInSettings,
                        onChange = { on -> scope.launch { preferences.setEqualizerInSettings(on) } },
                    )
                }
            }
        }
    }
}

/** A setting's title (if any), its description (if any) and its choices, together on a dark grey card. */
@Composable
private fun ColorSection(title: String?, description: String?, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** The steps of [SHEET_FOLLOW_STEPS], Soft at the left and Exact at the right; saved when the finger lets go. */
@Composable
private fun SheetFollowSlider(saved: Int, label: String, onChange: (Int) -> Unit) {
    val range = SHEET_FOLLOW_STEPS.first.toFloat()..SHEET_FOLLOW_STEPS.last.toFloat()
    val slider = remember(saved) { SliderState(value = saved.toFloat(), steps = SHEET_FOLLOW_STEPS.count() - 2, trackRange = range) }
    Column {
        Slider(
            state = slider,
            onValueChange = { slider.value = it.roundToInt().toFloat() },
            onValueChangeFinished = { onChange(slider.value.roundToInt()) },
            thumb = { RingThumb(dot = true) },
            track = { ThickTrack(it, range, stops = SHEET_FOLLOW_STEPS.count()) },
            modifier = Modifier.semantics { contentDescription = label },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.label_sheet_follow_soft), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.label_sheet_follow_exact), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A percentage over [range] in whole percent with no stops on the track (the codec label's backdrop opacity, the
 * player text size); saved when the finger lets go. Switched off ([enabled] false) it stands at the start, greyed.
 */
@Composable
private fun PercentSlider(
    saved: Int,
    range: IntRange,
    label: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val track = range.first.toFloat()..range.last.toFloat()
    val slider = remember(saved, range) { SliderState(value = saved.coerceIn(range).toFloat(), trackRange = track) }
    val textColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = textColor, modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.label_percent, slider.value.roundToInt()),
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                color = textColor,
            )
        }
        Slider(
            state = slider,
            enabled = enabled,
            onValueChange = { slider.value = it.roundToInt().toFloat() },
            onValueChangeFinished = { onChange(slider.value.roundToInt()) },
            thumb = { RingThumb(enabled = enabled) },
            track = { ThickTrack(it, track, enabled = enabled) },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

/** A switch on a card: its text, and the switch at the end; the whole row switches it. */
@Composable
private fun CardSwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In the text colour, white on dark
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Where the preview's seek bar stands: well inside, so both its parts show. */
private const val PREVIEW_SEEK = 0.4f

/** Where the previews of the volume slider stand: about a third, so both sides of it show. */
private const val PREVIEW_VOLUME = 0.35f

/** How wide the previews of the volume slider are: about three quarters of the real one, beside the longest label. */
private val PREVIEW_WIDTH = 150.dp

/** A switch as a row of its group, as Playback has them, with its label and what it does (Tint the system bars, Queue swipe, Visibility). */
@Composable
private fun DescribedSwitchRow(shapes: ListItemShapes, label: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        shapes = shapes,
        colors = settingsRowColors(),
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        supportingContent = { Text(description) },
    ) {
        Text(label)
    }
}

/** A choice on a card: a radio button and its label, without a row background of its own. */
@Composable
private fun CardRadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
    }
}

/**
 * Samples of what the accents colour: the format label over a cover, the seek bar (its played part in the accent only
 * where Color the seek bar under it says so), a stage that changes the sound.
 */
@Composable
private fun Preview(formatOpacity: Int, seekBarAccent: Boolean) {
    // A thin outline around title and card: the card itself is part of the preview
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp))
            .padding(top = 12.dp, start = 8.dp, end = 8.dp, bottom = 8.dp),
    ) {
    SettingsGroupHeader(stringResource(R.string.title_appearance_preview))
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // On black as opaque as set in Interface and behavior, as over the cover
            Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = formatOpacity / 100f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(stringResource(R.string.label_preview_format), color = LocalAccentOnCover.current, style = MaterialTheme.typography.labelLarge)
            }
            SeekBarPreview(seekBarAccent, PREVIEW_SEEK)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_graphic_eq), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                }
                Text(stringResource(R.string.title_replaygain), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    }
}

/**
 * A row of colour swatches, and below it a field for a hex value when [withHexField] is set. Each swatch is drawn as
 * [shown] makes it on the current base, and chosen as the colour it stands for.
 *
 * The hex field shows the chosen colour's value. A value typed by hand is only a proposal: once it has all six digits
 * and isn't one of the swatches, an extra swatch after the last one shows it, and only tapping that swatch chooses it.
 * Tapping one of the other swatches puts its value in the field, and the extra swatch, bound to the typed value, goes.
 * A chosen colour of one's own (typed earlier, or brought back by a restore) shows as the extra swatch, ticked.
 * Until there is one, a dashed ring with "#" holds its place, so it shows that a colour of one's own is possible;
 * tapping it goes to the hex field.
 */
@Composable
private fun AccentPicker(swatches: List<Color>, chosen: Color, withHexField: Boolean, shown: (Color) -> Color = { it }, onChoose: (Color) -> Unit) {
    // The field's text and the colour typed in it, both starting over whenever another colour is chosen
    var text by remember(chosen) { mutableStateOf(hex(chosen).removePrefix("#")) }
    var typed by remember(chosen) { mutableStateOf<Color?>(null) }
    val focus = LocalFocusManager.current
    val hexField = remember { FocusRequester() }
    fun isSwatch(color: Color) = swatches.any { it.toArgb() == color.toArgb() }
    // With a hex field: the typed colour, or else the chosen one when it is none of the swatches
    val extra = if (withHexField) (typed ?: chosen).takeUnless { isSwatch(it) } else null
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = SWATCHES_PER_ROW,
        ) {
            swatches.forEach { color ->
                Swatch(shown(color), selected = chosen.toArgb() == color.toArgb(), description = hex(shown(color)), onClick = {
                    // Even when it is the chosen one already: what was typed gives way to its value
                    typed = null
                    text = hex(color).removePrefix("#")
                    onChoose(color)
                })
            }
            // After the last of the swatches, with them
            if (extra != null) {
                Swatch(extra, selected = chosen.toArgb() == extra.toArgb(), description = hex(extra), onClick = {
                    focus.clearFocus()
                    onChoose(extra)
                })
            } else if (withHexField) {
                CustomSwatchPlaceholder(onClick = { hexField.requestFocus() })
            }
        }
        if (withHexField) {
            HexField(
                text,
                onText = { cleaned ->
                    text = cleaned
                    typed = if (cleaned.length == 6) Color(0xFF000000L or cleaned.toLong(16)) else null
                },
                onDone = { focus.clearFocus() },
                modifier = Modifier.fillMaxWidth().focusRequester(hexField),
            )
        }
    }
}

/** The launcher icons side by side, smaller than on the home screen, each round as most launchers show it. */
@Composable
private fun AppIconPicker(chosen: LauncherIcon, onChoose: (LauncherIcon) -> Unit) {
    Row(Modifier.selectableGroup().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LauncherIcon.entries.forEach { icon ->
            val selected = icon == chosen
            val description = stringResource(icon.label)
            Box(
                Modifier
                    .size(APP_ICON_SIZE)
                    .clip(CircleShape)
                    .background(icon.background)
                    .border(if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { if (!selected) onChoose(icon) })
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                // The icon's 108 dp layer, of which the launcher shows the middle 72 dp: scaled so that middle fills the circle
                Image(painterResource(icon.foreground), contentDescription = null, modifier = Modifier.requiredSize(APP_ICON_SIZE * 1.5f))
            }
        }
    }
}

/** An icon in the App icon picker. */
private val APP_ICON_SIZE = 48.dp

/** The place of a colour of one's own while there is none: a dashed ring with "#", the size of a swatch. */
@Composable
private fun CustomSwatchPlaceholder(onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.outline
    val description = stringResource(R.string.content_description_accent_custom)
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawCircle(
                    color = ring,
                    radius = (size.minDimension - stroke) / 2,
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("#", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
        }
    }
}

/**
 * The hex value, without its "#": only hex digits, at most six, upper case. Nothing typed here is chosen by itself
 * (AccentPicker's extra swatch does that); Done only closes the keyboard.
 */
@Composable
private fun HexField(text: String, onText: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = text,
        onValueChange = { input -> onText(input.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(6).uppercase()) },
        label = { Text(stringResource(R.string.label_accent_hex)) },
        prefix = { Text("#") },
        singleLine = true,
        isError = text.isNotEmpty() && text.length < 6,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}

private fun hex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)
