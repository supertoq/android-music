@file:OptIn(ExperimentalLayoutApi::class)

package sh.hnet.music.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import sh.hnet.music.MusicApplication
import sh.hnet.music.R
import sh.hnet.music.ui.components.SettingsDescription
import sh.hnet.music.ui.components.SettingsGroup
import sh.hnet.music.ui.components.SettingsGroupHeader
import sh.hnet.music.ui.components.SettingsPage
import sh.hnet.music.ui.components.SettingsRadioRow
import sh.hnet.music.ui.theme.AccentColor
import sh.hnet.music.ui.theme.AppBase
import sh.hnet.music.ui.theme.AppIcon
import sh.hnet.music.ui.theme.AppearanceSettings
import sh.hnet.music.ui.theme.LocalAccent
import sh.hnet.music.ui.theme.LocalAccentOnCover
import sh.hnet.music.ui.theme.SecondAccentColor

/** The colors on offer: readable on black and, darkened by the theme, on the light base. */
private val SWATCHES = listOf(AccentColor) + listOf(
    0xFFFFD54F, 0xFFF2E394, 0xFFAED581, 0xFF4DB6AC, 0xFF4DD0E1,
    0xFF64B5F6, 0xFF9575CD, 0xFFF06292, 0xFFD6538F, 0xFFEF5350, 0xFFE0E0E0,
).map { Color(it) }

/** Settings › Appearance: the base (dark or light), the two accents with a preview, and a way back to the defaults. */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as MusicApplication).preferences
    val scope = rememberCoroutineScope()
    val appearance by preferences.appearance.collectAsStateWithLifecycle(AppearanceSettings())
    SettingsPage(title = stringResource(R.string.title_settings_appearance), onBack = onBack) {
        Column(Modifier.selectableGroup()) {
            SettingsGroup(stringResource(R.string.title_appearance_base)) {
                listOf(AppBase.DARK to R.string.label_base_dark, AppBase.LIGHT to R.string.label_base_light).forEach { (base, label) ->
                    row { shapes ->
                        SettingsRadioRow(shapes, stringResource(label), selected = appearance.base == base, onSelect = {
                            scope.launch {
                                preferences.setAppearanceBase(base)
                                AppIcon.apply(context, base)
                            }
                        })
                    }
                }
            }
        }
        Preview()
        SettingsGroupHeader(stringResource(R.string.title_accent_1))
        SettingsDescription(stringResource(R.string.desc_accent_1))
        AccentPicker(
            chosen = appearance.accent1,
            automatic = null,
            onChoose = { scope.launch { preferences.setAppearanceAccent1(it) } },
        )
        SettingsGroupHeader(stringResource(R.string.title_accent_2))
        SettingsDescription(stringResource(R.string.desc_accent_2))
        AccentPicker(
            chosen = appearance.accent2,
            automatic = { scope.launch { preferences.clearAppearanceAccent2() } },
            onChoose = { scope.launch { preferences.setAppearanceAccent2(it) } },
        )
        OutlinedButton(
            onClick = { scope.launch { preferences.resetAppearanceColors() } },
            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
        ) {
            Icon(painterResource(R.drawable.ic_history), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.button_reset_colors), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** Samples of what the accents color: the format label over a cover, a progress bar, a stage that changes the sound. */
@Composable
private fun Preview() {
    SettingsGroupHeader(stringResource(R.string.title_appearance_preview))
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Over a cover the label always sits on black at 50 %
            Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.85f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(stringResource(R.string.label_preview_format), color = LocalAccentOnCover.current, style = MaterialTheme.typography.labelLarge)
            }
            LinearProgressIndicator(
                progress = { 0.6f },
                modifier = Modifier.fillMaxWidth(),
                color = LocalAccent.current,
                trackColor = LocalAccent.current.copy(alpha = 0.2f),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_graphic_eq), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                }
                Text(stringResource(R.string.title_replaygain), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/**
 * A row of color swatches and a field for a hex value. [chosen] is null while the second accent is automatic;
 * [automatic] (only for that one) adds the swatch that goes back to it.
 */
@Composable
private fun AccentPicker(chosen: Color?, automatic: (() -> Unit)?, onChoose: (Color) -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (automatic != null) {
                val label = stringResource(R.string.label_accent_automatic)
                Swatch(SecondAccentColor, selected = chosen == null, description = label, onClick = automatic, automatic = true)
            }
            SWATCHES.forEach { color ->
                Swatch(color, selected = chosen != null && chosen.toArgb() == color.toArgb(), description = hex(color), onClick = { onChoose(color) })
            }
        }
        HexField(chosen, onChoose)
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, description: String, onClick: () -> Unit, automatic: Boolean = false) {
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
        } else if (automatic) {
            // A crossed-out look would need an icon of its own: a small "A" does
            Text("A", color = if (color.luminance() > 0.5f) Color.Black else Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A value typed here is saved as soon as it is a full six-digit hex number. */
@Composable
private fun HexField(chosen: Color?, onChoose: (Color) -> Unit) {
    var text by remember(chosen) { mutableStateOf(chosen?.let { hex(it).removePrefix("#") }.orEmpty()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val cleaned = input.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(6).uppercase()
            text = cleaned
            if (cleaned.length == 6) onChoose(Color(0xFF000000L or cleaned.toLong(16)))
        },
        label = { Text(stringResource(R.string.label_accent_hex)) },
        prefix = { Text("#") },
        singleLine = true,
        isError = text.isNotEmpty() && text.length < 6,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun hex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)
