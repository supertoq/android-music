package io.github.supertoq.music.android.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import androidx.core.net.toUri
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.supertoq.music.android.data.ArtistImage
import io.github.supertoq.music.android.data.FolderCover
import io.github.supertoq.music.android.data.TrackDao

/**
 * An artist's own picture, kept in the folder above their albums: `…/Beck/Beck.png` (the artist's name, compared without
 * case, spaces, punctuation and accents) or `…/BtB/artist.png` (whatever the folder is called, as long as it is the
 * artist's own: at least half of the folders in it are their albums, so one in a folder shared by many artists, such as
 * `…/Alben/artist.png`, doesn't go to everyone). PNG, JPEG or WebP. Artists without an own album folder keep their cover.
 *
 * Looked for only for artists that are shown, one listing of their folder each. What was found (or that there is
 * nothing) is kept in the library's database (artist_image), so a restart shows it at once; an entry is looked at again
 * after Settings > Music folders > Scan now and at least once a day, when the artist is shown, so a picture added or
 * replaced later comes up. Within a run the answer is kept in memory by the same rules, so a row scrolled into view
 * again doesn't ask the database (owner's request 22.12.2026).
 */
object ArtistImages {
    private val EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")
    private const val RECHECK_MS = 24L * 60 * 60 * 1000
    private const val TAG = "ArtistImages"

    /** A found picture, with the library folder it belongs to (for the thumbnail cache). */
    data class Found(val cover: FolderCover, val folderUri: String)

    /** Where an artist's picture would be: a directory of a library folder. */
    private class Place(val folderUri: String, val segments: List<String>, val albumDirectory: String, val trackUri: String, val trackDepth: Int) {
        val key = folderUri + "\u0000" + segments.joinToString("/")
    }

    /** What was read or found in this run, by id: the first frame of a row shows it without waiting. */
    private val known = java.util.concurrent.ConcurrentHashMap<String, Known>()

    /** What is known for an artist, and when it was looked for in their folder (0: not looked at, ask again). */
    private class Known(val found: Found?, val checkedAt: Long)

    /** Whether an answer looked for at [checkedAt] still stands: less than a day old and not older than the last Scan now. */
    private fun fresh(checkedAt: Long, now: Long, lastScan: Long?) =
        checkedAt > 0 && now - checkedAt in 0 until RECHECK_MS && (lastScan == null || checkedAt >= lastScan)

    private fun id(artist: Artist, place: Place) = artist.key + "\u0000" + place.key

    /** What is known for [artist] in this run without looking anything up: null when nothing is known yet. */
    fun known(artist: Artist): Found? = place(artist)?.let { known[id(artist, it)]?.found }

    /**
     * The picture for [artist], or null: from the database, and from their folder when that is due. Runs on
     * Dispatchers.IO (folder listings and database reads).
     */
    suspend fun find(context: Context, tracks: TrackDao, artist: Artist, lastScan: Long?): Found? = withContext(Dispatchers.IO) {
        val place = place(artist) ?: return@withContext null.also { Log.d(TAG, "${artist.name}: no own album folder") }
        val id = id(artist, place)
        val now = System.currentTimeMillis()
        // Asked before in this run: the answer stands as long as it would in the database
        known[id]?.let { if (fresh(it.checkedAt, now, lastScan)) return@withContext it.found }
        val stored = tracks.artistImage(id)
        val storedFound = stored?.image?.let { Found(it, stored.folderUri) }
        if (stored != null && fresh(stored.checkedAt, now, lastScan)) {
            known[id] = Known(storedFound, stored.checkedAt)
            return@withContext storedFound
        }
        val found = try {
            look(context.contentResolver, artist, place)
        } catch (e: Exception) {
            Log.w(TAG, "${artist.name}: looking failed", e)
            // Not reachable now (access lost, provider gone): keep what was known, try again next time
            known[id] = Known(storedFound, 0)
            return@withContext storedFound
        }
        Log.d(TAG, "${artist.name}: in ${place.segments.joinToString("/")} found ${found?.cover?.uri ?: "nothing"}")
        tracks.upsertArtistImage(ArtistImage(id, place.folderUri, now, found?.cover))
        known[id] = Known(found, now)
        found
    }

    /** The folder above the newest own album's folder (above its disc folder, if it has one). */
    private fun place(artist: Artist): Place? {
        val track = artist.ownAlbums.firstOrNull()?.tracks?.firstOrNull() ?: return null
        var directories = track.relativePath.split('/').dropLast(1)
        if (directories.lastOrNull()?.let(Albums::isDiscFolder) == true) directories = directories.dropLast(1)
        val albumDirectory = directories.lastOrNull() ?: return null
        val segments = directories.dropLast(1)
        val depth = track.relativePath.split('/').size - segments.size
        return Place(track.folderUri, segments, albumDirectory, track.documentUri, depth)
    }

    private fun look(resolver: ContentResolver, artist: Artist, place: Place): Found? {
        val tree = place.folderUri.toUri()
        val guessed = guessDirectory(resolver, tree, place)
        val directoryId = guessed ?: walk(resolver, tree, place.segments)
        Log.d(TAG, "${artist.name}: album folder ${place.albumDirectory}, directory ${directoryId ?: "not found"} (guessed: ${guessed != null})")
        if (directoryId == null) return null
        val entries = list(resolver, tree, directoryId) ?: return null.also { Log.d(TAG, "${artist.name}: directory not listed") }
        Log.d(TAG, "${artist.name}: files ${entries.filter { !it.isDirectory }.joinToString { it.name }}")
        val wanted = normalize(artist.name)
        if (wanted.isEmpty()) return null
        // The folder is the artist's own when at least half of the folders in it hold their albums
        val ownAlbumFolders = artist.ownAlbums.mapNotNullTo(HashSet()) { album -> album.tracks.firstOrNull()?.let { albumFolderIn(it.relativePath, place) } }
        val folders = entries.filter { it.isDirectory && !it.name.startsWith('.') && !it.name.equals("LRC", ignoreCase = true) }
        val folderIsArtist = folders.isNotEmpty() && folders.count { it.name in ownAlbumFolders } * 2 >= folders.size
        val best = entries
            .filter { !it.isDirectory }
            .mapNotNull { entry ->
                val extension = entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val byExtension = EXTENSIONS.indexOf(extension).takeIf { it >= 0 } ?: return@mapNotNull null
                val base = normalize(entry.name.substringBeforeLast('.'))
                val byName = when {
                    base == wanted -> 0
                    folderIsArtist && base == "artist" -> 1
                    else -> return@mapNotNull null
                }
                entry to byName * EXTENSIONS.size + byExtension
            }
            .minByOrNull { it.second }?.first ?: return null
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, best.id).toString()
        return Found(FolderCover(uri, best.size, best.lastModified), place.folderUri)
    }

    /** The name of the album's folder directly in [place]'s directory, or null when the album lies elsewhere. */
    private fun albumFolderIn(relativePath: String, place: Place): String? {
        if (relativePath.substringBeforeLast('/', "").let { it.isNotEmpty() && Albums.isDiscFolder(it.substringAfterLast('/')) }) {
            return albumFolderIn(relativePath.substringBeforeLast('/'), place)
        }
        val directories = relativePath.split('/').dropLast(1)
        if (directories.size != place.segments.size + 1 || directories.dropLast(1) != place.segments) return null
        return directories.last()
    }

    /** Lower case, letters and digits only, accents dropped: "Sigur Rós" and "Sigur_Ros" are the same. */
    private fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    // ---- Storage Access Framework ----

    private class Child(val id: String, val name: String, val isDirectory: Boolean, val size: Long, val lastModified: Long)

    /** The provider's usual ids are paths: the directory is the track's id without its last parts, if it holds the album. */
    private fun guessDirectory(resolver: ContentResolver, tree: Uri, place: Place): String? = try {
        guess(resolver, tree, place)
    } catch (_: Exception) {
        // Ids that are no paths, or a provider that refuses: found by name from the folder's root instead
        null
    }

    private fun guess(resolver: ContentResolver, tree: Uri, place: Place): String? {
        var id = DocumentsContract.getDocumentId(place.trackUri.toUri())
        repeat(place.trackDepth) {
            if ('/' !in id) return null
            id = id.substringBeforeLast('/')
        }
        val children = list(resolver, tree, id) ?: return null
        return id.takeIf { children.any { it.isDirectory && it.name == place.albumDirectory } }
    }

    private fun walk(resolver: ContentResolver, tree: Uri, segments: List<String>): String? {
        var id = DocumentsContract.getTreeDocumentId(tree)
        for (segment in segments) {
            id = list(resolver, tree, id)?.firstOrNull { it.isDirectory && it.name == segment }?.id ?: return null
        }
        return id
    }

    private fun list(resolver: ContentResolver, tree: Uri, directoryId: String): List<Child>? {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directoryId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        val cursor = try {
            resolver.query(uri, columns, null, null, null)
        } catch (_: Exception) {
            null
        } ?: return null
        val children = mutableListOf<Child>()
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val size = if (it.isNull(3)) 0L else it.getLong(3)
                val modified = if (it.isNull(4)) 0L else it.getLong(4)
                children += Child(id, name, it.getString(2) == Document.MIME_TYPE_DIR, size, modified)
            }
        }
        return children
    }
}
