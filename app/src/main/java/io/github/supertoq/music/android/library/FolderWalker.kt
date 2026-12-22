package io.github.supertoq.music.android.library

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import io.github.supertoq.music.android.data.ScannedFile

/** What a folder holds: the audio candidates, and the images that may be covers (FolderCovers). */
internal data class Listing(val files: List<ScannedFile>, val images: List<ScannedFile>)

/**
 * Lists the audio candidates below a picked folder through the Storage Access Framework.
 * Each directory is one provider query, which is the slow part of a scan on large libraries: so the directories of a
 * level are listed [PARALLEL_LISTINGS] at a time (TreeWalk), not one after another (owner's request 22.12.2026).
 */
internal object FolderWalker {
    private val PROJECTION = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,
        Document.COLUMN_LAST_MODIFIED,
    )

    /** Extensions taken as audio even when the provider reports a generic MIME type. */
    private val AUDIO_EXTENSIONS = setOf(
        "flac", "mp3", "m4a", "m4b", "m4p", "mp4", "aac", "alac", "ogg", "oga", "opus",
        "wav", "aif", "aiff", "aifc", "wv", "ape", "dsf", "dff", "mka", "mp2", "mpc", "tta",
    )

    /**
     * Playlists, which providers report as audio (audio/x-mpegurl, audio/x-scpls …) but which hold no sound: not taken
     * as tracks, so they don't show up as "Not supported" files (the app's own exported .m3u8 among them).
     */
    private val PLAYLIST_EXTENSIONS = setOf("m3u", "m3u8", "pls", "xspf", "wpl", "asx", "wax")
    private val PLAYLIST_MIME_PARTS = listOf("mpegurl", "scpls", "x-ms-wpl", "xspf", "x-ms-asx", "x-ms-wax")

    /** A directory the provider wouldn't list; the folder's result is incomplete. */
    class IncompleteListing : Exception()

    /**
     * How many directories are listed at once. The providers answer queries from several threads; 1 lists them one after
     * another, as before.
     */
    private const val PARALLEL_LISTINGS = 4

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listing = Dispatchers.IO.limitedParallelism(PARALLEL_LISTINGS)

    /**
     * All candidates, or throws [IncompleteListing] when any directory can't be listed, so a
     * missing SD card or a revoked grant never looks like a folder whose files were deleted.
     *
     * @param skipDirectories Document IDs (same provider) of other picked folders inside this one: their
     *   files belong to them, so nothing is listed twice.
     */
    suspend fun list(resolver: ContentResolver, folderUri: String, skipDirectories: Set<String>): Listing {
        val tree = folderUri.toUri()
        val found = TreeWalk.walk(DocumentsContract.getTreeDocumentId(tree), skipDirectories) { directories ->
            coroutineScope { directories.map { id -> async(listing) { children(resolver, tree, id) } }.awaitAll() }
        } ?: throw IncompleteListing()
        val files = mutableListOf<ScannedFile>()
        val images = mutableListOf<ScannedFile>()
        for (item in found) {
            val entry = item.entry
            val audio = isAudio(entry.name, entry.mime)
            if (!audio && !FolderCovers.isCandidate(entry.name)) continue
            val file = ScannedFile(
                documentUri = DocumentsContract.buildDocumentUriUsingTree(tree, entry.id).toString(),
                folderUri = folderUri,
                relativePath = item.relativePath,
                size = entry.size,
                lastModified = entry.lastModified,
            )
            if (audio) files += file else images += file
        }
        return Listing(files, images)
    }

    /** One directory's children, or null when the provider wouldn't list it. */
    private fun children(resolver: ContentResolver, tree: Uri, directoryId: String): List<TreeWalk.Entry>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directoryId)
        val cursor = try {
            resolver.query(children, PROJECTION, null, null, null)
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null // the provider no longer knows the document
        } ?: return null
        val entries = mutableListOf<TreeWalk.Entry>()
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val mime = it.getString(2).orEmpty()
                entries += TreeWalk.Entry(
                    id = id,
                    name = name,
                    directory = mime == Document.MIME_TYPE_DIR,
                    mime = mime,
                    size = if (it.isNull(3)) -1 else it.getLong(3),
                    lastModified = if (it.isNull(4)) -1 else it.getLong(4),
                )
            }
        }
        return entries
    }

    private fun isAudio(name: String, mime: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension in PLAYLIST_EXTENSIONS || PLAYLIST_MIME_PARTS.any { it in mime.lowercase() }) return false
        return mime.startsWith("audio/") || extension in AUDIO_EXTENSIONS
    }

}
