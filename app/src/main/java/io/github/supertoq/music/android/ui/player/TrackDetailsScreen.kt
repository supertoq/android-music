@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.supertoq.music.android.ui.player

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.data.Track
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsGroupScope
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.formatDuration

/** Everything known about the current file (SPEC §9.5); read-only, values selectable. */
@Composable
fun TrackDetailsScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val track by viewModel.details.collectAsStateWithLifecycle()
    // A Surface for the content colour as well as the background (see NowPlayingScreen)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
        // SettingsPage draws its own status-bar inset through its top bar; here the overlay already did
        SettingsPage(title = stringResource(R.string.title_track_details), onBack = onBack, topInsets = false) {
            val shown = track ?: return@SettingsPage
            val locale = LocalConfiguration.current.locales[0]
            FileAndFormatGroups(shown, viewModel)
            val of = @Composable { n: Int?, total: Int? -> n?.let { if (total != null) stringResource(R.string.label_of, it, total) else it.toString() } }
            val trackOf = of(shown.trackNumber, shown.trackTotal)
            val discOf = of(shown.discNumber, shown.discTotal)
            val yes = stringResource(R.string.label_yes)
            SettingsGroup(stringResource(R.string.title_details_tags)) {
                detail(R.string.label_details_title, shown.title)
                detail(R.string.label_details_artists, shown.artists.joinToString(", ").ifEmpty { null })
                detail(R.string.label_details_album, shown.album)
                detail(R.string.label_details_album_artists, shown.albumArtists.joinToString(", ").ifEmpty { null })
                detail(R.string.label_details_track, trackOf)
                detail(R.string.label_details_disc, discOf)
                detail(R.string.label_details_date, shown.date ?: shown.year?.toString())
                detail(R.string.label_details_genres, shown.genres.joinToString(", ").ifEmpty { null })
                detail(R.string.label_details_composers, shown.composers.joinToString(", ").ifEmpty { null })
                detail(R.string.label_details_compilation, if (shown.compilation) yes else null)
            }
            val number = NumberFormat.getNumberInstance(locale).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
            val peak = NumberFormat.getNumberInstance(locale).apply { minimumFractionDigits = 3; maximumFractionDigits = 6 }
            fun gain(db: Float?) = db?.let { (if (it < 0) "−" else "") + number.format(kotlin.math.abs(it)) + " dB" }
            val values = listOf(shown.trackGainDb, shown.trackPeak, shown.albumGainDb, shown.albumPeak)
            val none = stringResource(R.string.msg_no_replaygain)
            SettingsGroup(stringResource(R.string.title_details_replaygain)) {
                if (values.all { it == null }) {
                    row { shapes -> DetailRow(shapes, none, null) }
                } else {
                    detail(R.string.label_details_track_gain, gain(shown.trackGainDb))
                    detail(R.string.label_details_track_peak, shown.trackPeak?.let { peak.format(it) })
                    detail(R.string.label_details_album_gain, gain(shown.albumGainDb))
                    detail(R.string.label_details_album_peak, shown.albumPeak?.let { peak.format(it) })
                }
            }
        }
    }
    }
}

/**
 * The file and its format, as Track details and the File page (FileScreen) both show them: where the file lies, how
 * large it is and when it changed; its codec, bitrate and length.
 */
@Composable
internal fun FileAndFormatGroups(shown: Track, viewModel: PlayerViewModel) {
    val folder by remember(shown.folderUri) { viewModel.folderName(shown.folderUri) }.collectAsStateWithLifecycle(null)
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    // The file's name first, so it is clear at once which file it is, then where it lies, from the storage on; the folder
    // chosen in Music folders is part of that path (owner's request 25.12.2026)
    val path = remember(shown.folderUri, shown.relativePath, folder) { filePath(context, shown.folderUri, shown.relativePath, folder) }
    SettingsGroup(stringResource(R.string.title_details_file)) {
        detail(R.string.label_details_file_name, shown.relativePath.substringAfterLast('/'))
        detail(R.string.label_details_path, path)
        detail(R.string.label_details_size, Formatter.formatShortFileSize(context, shown.size))
        detail(R.string.label_details_modified, shown.lastModified.takeIf { it > 0 }?.let { DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(it)) })
    }
    val codec = if (shown.bitsPerSample != null) "${techLabel(shown)}, ${channelsText(shown.channels)}" else "${codecName(shown.codec)}, ${channelsText(shown.channels)}"
    val bitrate = shown.bitrateKbps?.let { stringResource(R.string.label_tech_kbps, NumberFormat.getIntegerInstance(locale).format(it)) }
    SettingsGroup(stringResource(R.string.title_details_format)) {
        detail(R.string.label_details_codec, codec)
        detail(R.string.label_details_bitrate, bitrate)
        detail(R.string.label_details_duration, shown.durationMs.takeIf { it > 0 }?.let(::formatDuration))
    }
}

/**
 * Where a file lies, without its name, ending in "/": the storage as Android names it (in the system's language, as
 * the Files app has it: "Internal shared storage", an SD card's own name), the chosen folder's path on it and the
 * file's own folders. A folder from a provider other than the device's storage starts at its own name ([folderName]).
 */
private fun filePath(context: Context, folderUri: String, relativePath: String, folderName: String?): String? {
    val uri = Uri.parse(folderUri)
    val onDevice = if (uri.authority == EXTERNAL_STORAGE) runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() else null
    val start = onDevice?.let { listOf(storageName(context, it.substringBefore(':')), it.substringAfter(':', "")) } ?: listOf(folderName.orEmpty())
    val parts = (start + relativePath.substringBeforeLast('/', "")).filter { it.isNotEmpty() }
    return if (parts.isEmpty()) null else parts.joinToString("/") + "/"
}

/** The storage's name as Android gives it: "primary" is the device's own, anything else a removable one by its id. */
private fun storageName(context: Context, volume: String): String {
    val volumes = context.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty()
    val found = if (volume == PRIMARY) volumes.firstOrNull { it.isPrimary } else volumes.firstOrNull { it.uuid.equals(volume, ignoreCase = true) }
    return found?.getDescription(context) ?: volume
}

private const val EXTERNAL_STORAGE = "com.android.externalstorage.documents"
private const val PRIMARY = "primary"

/** A row only when there's a value: missing fields are left out (SPEC §9.5). */
internal fun SettingsGroupScope.detail(label: Int, value: String?) {
    if (value.isNullOrEmpty()) return
    row { shapes -> DetailRow(shapes, stringResource(label), value) }
}

@Composable
internal fun DetailRow(shapes: ListItemShapes, label: String, value: String?) {
    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (value == null) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContainer { Text(value, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

