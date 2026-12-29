@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.settings

import io.github.supertoq.music.android.ui.theme.LocalAccent
import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import androidx.core.text.htmlEncode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.backup.BackupCheck
import io.github.supertoq.music.android.backup.BackupManager
import io.github.supertoq.music.android.backup.PlayCountTransfer
import io.github.supertoq.music.android.backup.RestoreParts
import io.github.supertoq.music.android.ui.components.ConfirmDestructiveDialog
import io.github.supertoq.music.android.ui.components.RowIcon
import io.github.supertoq.music.android.ui.components.SettingsDescription
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsNote
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.boldNamesResource
import io.github.supertoq.music.android.ui.components.settingsRowColors
import io.github.supertoq.music.android.ui.library.ErrorDetails
import io.github.supertoq.music.android.ui.library.ErrorDetailsDialog
import io.github.supertoq.music.android.ui.library.reportFailure

/** The picker's types for a backup: JSON plus what files often arrive as. */
val BACKUP_MIME_TYPES = arrayOf("application/json", "application/octet-stream", "text/plain")

/** The backup's file name: "music_backup_20261109_142005.json". */
fun backupFileName(): String = "music_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.json"

/** The play counts' own file (Play counts › Save). */
fun playCountsFileName(): String = "music_play_counts_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.json"

/** "9 Nov 2026, 14:20" in the app's language. */
fun backupDate(context: Context, millis: Long): String = DateUtils.formatDateTime(
    context,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME,
)

/** A backup's ISO date as [backupDate], or as written when it can't be read. */
fun backupDate(context: Context, iso: String): String =
    runCatching { backupDate(context, Instant.parse(iso).toEpochMilli()) }.getOrDefault(iso)

/**
 * Settings › Backup and restore (SPEC-settings-v2 §7.1): what a backup holds,
 * Create backup and Restore from backup, and that folder access can't be kept (a note under the
 * group, as About's privacy note). Restore checks the
 * picked file, then asks (§7.3); errors come as a snackbar with Show (§7.5).
 */
@Composable
fun BackupScreen(onBack: () -> Unit, snackbars: SnackbarHostState, messageScope: CoroutineScope, onRestored: (RestoreParts, Int) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as MusicApplication
    val lastBackup by app.backup.lastBackup.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf(false) }
    var errorShown by remember { mutableStateOf<ErrorDetails?>(null) }
    var pending by remember { mutableStateOf<BackupManager.Picked?>(null) }
    val failures = rememberBackupFailures()
    val savedText = stringResource(R.string.msg_backup_saved)
    val writeError = stringResource(R.string.error_backup_write)
    val show = stringResource(R.string.button_show)

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        messageScope.launch {
            // The row shows Saving… only when it takes a moment (§7.2)
            val indicator = launch { delay(300); saving = true }
            val result = app.backup.create(uri)
            indicator.cancel()
            saving = false
            when (result) {
                is BackupManager.Created.Saved -> {
                    snackbars.currentSnackbarData?.dismiss()
                    snackbars.showSnackbar(AnnotatedString.fromHtml(savedText.format(result.fileName.htmlEncode())).text, duration = SnackbarDuration.Short)
                }
                is BackupManager.Created.Failed -> messageScope.reportFailure(
                    snackbars, AnnotatedString.fromHtml(writeError.format(result.fileName.htmlEncode())).text, result.details, show,
                ) { errorShown = it }
            }
        }
    }
    // The play counts on their own: saved to a file, and taken over from one (higher count and later time win)
    val counts = remember { PlayCountTransfer(app) }
    val resources = LocalResources.current
    fun reportCounts(result: PlayCountTransfer.Result) {
        val message = when (result) {
            is PlayCountTransfer.Result.Saved -> resources.getQuantityString(R.plurals.msg_play_counts_saved, result.tracks, result.tracks, result.fileName)
            is PlayCountTransfer.Result.TakenOver -> resources.getString(R.string.msg_play_counts_taken_over, result.matched, result.total)
            is PlayCountTransfer.Result.Failed -> resources.getString(R.string.error_play_counts_file, result.fileName)
            is PlayCountTransfer.Result.NotOurs -> resources.getString(R.string.error_play_counts_not_ours, result.fileName)
            is PlayCountTransfer.Result.Newer -> resources.getString(R.string.error_play_counts_newer, result.fileName)
        }
        messageScope.launch {
            snackbars.currentSnackbarData?.dismiss()
            snackbars.showSnackbar(message, duration = SnackbarDuration.Long)
        }
    }
    val saveCounts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        messageScope.launch { reportCounts(counts.export(uri)) }
    }
    val takeCounts = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        messageScope.launch { reportCounts(counts.takeOver(uri)) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        messageScope.launch {
            val picked = app.backup.read(uri)
            if (picked.check is BackupCheck.Valid) pending = picked
            else failures.report(picked)?.let { (message, details) -> messageScope.reportFailure(snackbars, message, details, show) { errorShown = it } }
        }
    }

    SettingsPage(title = stringResource(R.string.title_backup_restore), onBack = onBack) {
        SettingsDescription(stringResource(R.string.msg_backup_intro))
        SettingsGroup {
            row { shapes ->
                CreateBackupRow(shapes, saving, lastBackup?.let { stringResource(R.string.label_last_backup, backupDate(context, it)) } ?: stringResource(R.string.label_no_backup)) {
                    create.launch(backupFileName())
                }
            }
            row { shapes ->
                SegmentedListItem(
                    onClick = { restore.launch(BACKUP_MIME_TYPES) },
                    shapes = shapes,
                    colors = settingsRowColors(),
                    leadingContent = { RowIcon(R.drawable.ic_settings_backup_restore) },
                    supportingContent = { Text(stringResource(R.string.desc_restore_backup)) },
                ) {
                    Text(stringResource(R.string.label_restore_backup))
                }
            }
        }
        SettingsNote(stringResource(R.string.msg_backup_no_folders))
        SettingsGroup(title = stringResource(R.string.title_play_counts_transfer)) {
            row { shapes ->
                SegmentedListItem(
                    onClick = { saveCounts.launch(playCountsFileName()) },
                    shapes = shapes,
                    colors = settingsRowColors(),
                    leadingContent = { RowIcon(R.drawable.ic_file_export) },
                    supportingContent = { Text(stringResource(R.string.desc_save_play_counts)) },
                ) {
                    Text(stringResource(R.string.label_save_play_counts))
                }
            }
            row { shapes ->
                SegmentedListItem(
                    onClick = { takeCounts.launch(BACKUP_MIME_TYPES) },
                    shapes = shapes,
                    colors = settingsRowColors(),
                    leadingContent = { RowIcon(R.drawable.ic_file_open) },
                    supportingContent = { Text(stringResource(R.string.desc_take_over_play_counts)) },
                ) {
                    Text(stringResource(R.string.label_take_over_play_counts))
                }
            }
        }
        SettingsNote(stringResource(R.string.msg_play_counts_note))
    }

    pending?.let { picked ->
        RestoreConfirmDialog(
            picked = picked,
            onDismiss = { pending = null },
            onConfirm = { valid, parts ->
                pending = null
                messageScope.launch { onRestored(parts, app.backup.restore(valid.backup, parts)) }
            },
        )
    }
    errorShown?.let { ErrorDetailsDialog(it) { errorShown = null } }
}

@Composable
private fun CreateBackupRow(shapes: ListItemShapes, saving: Boolean, supporting: String, onClick: () -> Unit) {
    val savingText = stringResource(R.string.label_saving_backup)
    SegmentedListItem(
        onClick = onClick,
        enabled = !saving,
        shapes = shapes,
        colors = settingsRowColors(),
        leadingContent = {
            if (saving) Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(40.dp), color = LocalAccent.current, strokeWidth = 4.dp) }
            else RowIcon(R.drawable.ic_save)
        },
        supportingContent = { Text(if (saving) savingText else supporting) },
        modifier = Modifier.semantics { if (saving) stateDescription = savingText },
    ) {
        Text(stringResource(R.string.label_create_backup))
    }
}

/** Turns a refused or unreadable file into the snackbar's sentence and the dialog's details (§7.5). */
class BackupFailures internal constructor(private val notOurs: String, private val newer: String, private val unreadable: String) {
    fun report(picked: BackupManager.Picked): Pair<String, String>? {
        val name = picked.fileName.htmlEncode()
        return when (val check = picked.check) {
            null -> AnnotatedString.fromHtml(unreadable.format(name)).text to (picked.details ?: "")
            is BackupCheck.NotOurs -> AnnotatedString.fromHtml(notOurs.format(name)).text to check.details
            is BackupCheck.Newer -> newer to "formatVersion ${check.formatVersion}"
            is BackupCheck.Valid -> null
        }
    }
}

@Composable
fun rememberBackupFailures(): BackupFailures {
    val notOurs = stringResource(R.string.error_backup_not_ours)
    val newer = stringResource(R.string.error_backup_newer)
    val unreadable = stringResource(R.string.error_backup_unreadable)
    return remember(notOurs, newer, unreadable) { BackupFailures(notOurs, newer, unreadable) }
}

/**
 * Restore's confirmation (§7.3 step 3): destructive, with what the file brings, each part with a checkbox (all ticked
 * at first), and what is replaced; Replace in the error colour, last, and only with something ticked.
 */
@Composable
private fun RestoreConfirmDialog(picked: BackupManager.Picked, onDismiss: () -> Unit, onConfirm: (BackupCheck.Valid, RestoreParts) -> Unit) {
    val valid = picked.check as? BackupCheck.Valid ?: return
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as MusicApplication
    val current by app.playlists.playlists.collectAsStateWithLifecycle()
    val currentCount = current.orEmpty().count { !it.starred || it.tracks.isNotEmpty() || it.missing > 0 }
    val equalizer by app.equalizer.state.collectAsStateWithLifecycle()
    val backup = valid.backup
    // Absent in a backup from before the equaliser, which then stays as it is
    var parts by remember(picked) { mutableStateOf(RestoreParts(equalizer = valid.hasEqualizer)) }
    ConfirmDestructiveDialog(
        icon = R.drawable.ic_settings_backup_restore,
        title = AnnotatedString(stringResource(R.string.title_restore_confirm)),
        confirmLabel = stringResource(R.string.button_replace),
        onConfirm = { onConfirm(valid, parts) },
        onDismiss = onDismiss,
        confirmEnabled = parts.settings || parts.playlists || parts.equalizer,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(boldNamesResource(R.string.msg_restore_from, picked.fileName, backupDate(context, backup.createdAt), backup.appVersion))
            Column {
                RestorePart(stringResource(R.string.msg_restore_settings), parts.settings) { parts = parts.copy(settings = it) }
                val playlists = resources.getString(R.string.msg_restore_playlists, valid.playlists, valid.tracks)
                RestorePart(if (valid.hasStarred) resources.getString(R.string.msg_restore_with_starred, playlists) else playlists, parts.playlists) {
                    parts = parts.copy(playlists = it)
                }
                if (valid.hasEqualizer) {
                    val text = if (valid.presets == 0) stringResource(R.string.msg_restore_equalizer) else stringResource(R.string.msg_restore_equalizer_presets, valid.presets)
                    RestorePart(text, parts.equalizer) { parts = parts.copy(equalizer = it) }
                }
            }
            Text(
                listOfNotNull(
                    stringResource(R.string.msg_restore_replaces),
                    // What would be lost for good, named
                    if (parts.playlists && currentCount > 0) stringResource(R.string.msg_restore_replaces_playlists, currentCount) else null,
                    if (parts.equalizer && equalizer.presets.isNotEmpty()) stringResource(R.string.msg_restore_replaces_presets, equalizer.presets.size) else null,
                ).joinToString(" "),
            )
        }
    }
}

/** One part of the backup: the whole row ticks it. */
@Composable
private fun RestorePart(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text)
    }
}
