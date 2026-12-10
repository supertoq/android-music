@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.supertoq.music.android.BuildConfig
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsLinkRow
import io.github.supertoq.music.android.ui.components.SettingsNavigationRow
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage

/** Where the source lives; handed to the browser (Music itself has no network access). */
const val SOURCE_ADDRESS = "github.com/supertoq/android-music"

/**
 * Settings › About, as ComfyChair's: the app's mark, name and version, then License with the open-source
 * licenses under it, Source code; then the privacy note. What's new is no longer a row here (its page
 * and the update notice still exist); [onOpenWhatsNew] is kept for the row that may take its place.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenWhatsNew: () -> Unit, onOpenLicense: () -> Unit, onOpenLicenses: () -> Unit) {
    val context = LocalContext.current
    val version = BuildConfig.VERSION_NAME.removePrefix("v")
    val noBrowser = stringResource(R.string.msg_no_browser)
    SettingsPage(title = stringResource(R.string.title_settings_about), onBack = onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The launcher icon's mark alone, without the icon's white background
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = stringResource(R.string.app_name), modifier = Modifier.size(240.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(R.string.label_version_value, version), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingsGroup {
            // Placeholder, invisible: room for a future row (here was "What's new")
            row { shapes ->
                SettingsNavigationRow(shapes, R.drawable.ic_workspace_premium, stringResource(R.string.title_about_license), stringResource(R.string.label_about_license_name), onClick = onOpenLicense)
            }
            row { shapes ->
                SettingsNavigationRow(shapes, R.drawable.ic_description, stringResource(R.string.label_licenses), stringResource(R.string.desc_licenses), onClick = onOpenLicenses)
            }
            row { shapes ->
                SettingsLinkRow(shapes, R.drawable.ic_code, stringResource(R.string.title_about_source), SOURCE_ADDRESS) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, "https://$SOURCE_ADDRESS".toUri()))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        SettingsNote(stringResource(R.string.msg_about_privacy))
    }
}
