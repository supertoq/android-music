package sh.hnet.music.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import sh.hnet.music.MusicApplication
import sh.hnet.music.R
import sh.hnet.music.ui.components.SettingsGroup
import sh.hnet.music.ui.components.SettingsPage
import sh.hnet.music.ui.components.SettingsRadioRow
import sh.hnet.music.ui.theme.AppBase
import sh.hnet.music.ui.theme.AppearanceSettings

/** Settings › Appearance: the base of the app, dark or light; the colors follow on this page. */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val preferences = (LocalContext.current.applicationContext as MusicApplication).preferences
    val scope = rememberCoroutineScope()
    val appearance by preferences.appearance.collectAsStateWithLifecycle(AppearanceSettings())
    SettingsPage(title = stringResource(R.string.title_settings_appearance), onBack = onBack) {
        Column(androidx.compose.ui.Modifier.selectableGroup()) {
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
    }
}
