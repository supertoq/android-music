package io.github.supertoq.music.android.backup

import android.net.Uri
import java.io.IOException
import java.time.Instant
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import io.github.supertoq.music.android.BuildConfig
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.data.Documents
import io.github.supertoq.music.android.data.PlayCount
import io.github.supertoq.music.android.library.TrackHint
import io.github.supertoq.music.android.library.TrackMatcher

/** The play counts on their own (Settings › Backup › Play counts), apart from the backup. */
@Serializable
data class PlayCountFile(
    val format: String = FORMAT,
    val formatVersion: Int = FORMAT_VERSION,
    val appVersion: String,
    /** ISO 8601, UTC. */
    val createdAt: String,
    val counts: List<PlayCountEntry>,
) {
    companion object {
        const val FORMAT = "io.github.supertoq.music.android.playcounts"
        const val FORMAT_VERSION = 1
    }
}

/**
 * One track's listens: found again by its library folder's name and the path inside it, else by its tags (as playlist
 * entries in a backup are), so the counts fit on another phone or after the folder was picked anew.
 */
@Serializable
data class PlayCountEntry(
    val folderName: String? = null,
    val path: String? = null,
    val title: String? = null,
    val artists: List<String> = emptyList(),
    val album: String? = null,
    val durationMs: Long? = null,
    val count: Int,
    /** ISO 8601, UTC; absent when not known. */
    val lastPlayedAt: String? = null,
)

/**
 * Saves the play counts to a file and takes them over from one. Taking over adds nothing up and loses nothing: of the
 * file's count and the one here, the higher stays, and of the two times the later; so taking the same file twice
 * changes nothing the second time. Tracks the library doesn't have are left out.
 */
class PlayCountTransfer(private val app: MusicApplication) {
    sealed interface Result {
        data class Saved(val fileName: String, val tracks: Int) : Result
        data class TakenOver(val matched: Int, val total: Int) : Result
        data class Failed(val fileName: String, val details: String) : Result
        data class NotOurs(val fileName: String) : Result
        data class Newer(val fileName: String) : Result
    }

    private val resolver get() = app.contentResolver

    suspend fun export(uri: Uri): Result = withContext(Dispatchers.IO) {
        val fileName = Documents.displayName(resolver, uri) ?: uri.lastPathSegment.orEmpty()
        try {
            val folderNames = app.database.libraryFolderDao().all().associate { it.treeUri to it.displayName }
            val tracks = app.library.tracks.filterNotNull().first().associateBy { it.documentUri }
            val entries = app.database.trackDao().playCounts().mapNotNull { row ->
                val track = tracks[row.documentUri] ?: return@mapNotNull null
                PlayCountEntry(
                    folderName = folderNames[track.folderUri],
                    path = track.relativePath,
                    title = track.title,
                    artists = track.artists,
                    album = track.album,
                    durationMs = track.durationMs,
                    count = row.count,
                    lastPlayedAt = row.lastPlayedAt.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).toString() },
                )
            }
            val file = PlayCountFile(
                appVersion = BuildConfig.VERSION_NAME.removePrefix("v"),
                createdAt = Instant.now().toString(),
                counts = entries,
            )
            val text = Backup.json.encodeToString(PlayCountFile.serializer(), file)
            (resolver.openOutputStream(uri, "wt") ?: throw IOException("No output")).use { it.write(text.toByteArray()) }
            Result.Saved(fileName, entries.size)
        } catch (e: IOException) {
            Result.Failed(fileName, e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
        } catch (e: SecurityException) {
            Result.Failed(fileName, e.javaClass.simpleName)
        }
    }

    suspend fun takeOver(uri: Uri): Result = withContext(Dispatchers.IO) {
        val fileName = Documents.displayName(resolver, uri) ?: uri.lastPathSegment.orEmpty()
        val text = try {
            (resolver.openInputStream(uri) ?: throw IOException("No input")).use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (e: IOException) {
            return@withContext Result.Failed(fileName, e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
        } catch (e: SecurityException) {
            return@withContext Result.Failed(fileName, e.javaClass.simpleName)
        }
        val file = try {
            Backup.json.decodeFromString(PlayCountFile.serializer(), text)
        } catch (_: SerializationException) {
            return@withContext Result.NotOurs(fileName)
        } catch (_: IllegalArgumentException) {
            return@withContext Result.NotOurs(fileName)
        }
        if (file.format != PlayCountFile.FORMAT) return@withContext Result.NotOurs(fileName)
        if (file.formatVersion > PlayCountFile.FORMAT_VERSION) return@withContext Result.Newer(fileName)

        val matcher = TrackMatcher(app.library.tracks.filterNotNull().first())
        val dao = app.database.trackDao()
        val here = dao.playCounts().associateBy { it.documentUri }
        val merged = LinkedHashMap<String, PlayCount>()
        var matched = 0
        for (entry in file.counts) {
            if (entry.count <= 0) continue
            val path = listOfNotNull(entry.folderName?.ifBlank { null }, entry.path?.ifBlank { null }).joinToString("/").ifEmpty { null }
            val track = matcher.match(TrackHint(path, entry.title, entry.artists, entry.album, entry.durationMs)) ?: continue
            matched++
            val before = merged[track.documentUri] ?: here[track.documentUri]
            merged[track.documentUri] = PlayCount(
                documentUri = track.documentUri,
                count = max(before?.count ?: 0, entry.count),
                lastPlayedAt = max(before?.lastPlayedAt ?: 0L, entry.lastPlayedAt.toMillis() ?: 0L),
            )
        }
        if (merged.isNotEmpty()) dao.upsertPlayCounts(merged.values.toList())
        Result.TakenOver(matched, file.counts.count { it.count > 0 })
    }
}
