package io.github.supertoq.music.android.lyrics

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import io.github.supertoq.music.android.data.LibraryTrack
import io.github.supertoq.music.android.library.Albums

/** What the player knows about the current track's lyrics. */
sealed interface LyricsState {
    data object Loading : LyricsState
    data class Found(val lyrics: Lyrics) : LyricsState
    data object Missing : LyricsState
}

/**
 * Finds the `.lrc` file of a track: in its folder and in the folder `LRC` next to its files (and, when the track lies in a
 * disc folder, in the album's folder above). The first hit wins:
 *  1. In an LRC folder by number: `N.lrc` or `D-N.lrc`, digits only.
 *  2. Artist and title, in both folders (LRC first), compared after dropping case and everything but letters and digits.
 *     The expected name is built from the tags; file names are never taken apart.
 *  3. The title alone, the same way.
 *  4. The audio file's own name.
 */
object LyricsFinder {
    private const val MAX_BYTES = 1 shl 20
    private const val CACHE_MS = 60_000L
    private const val CACHE_SIZE = 8

    private val PLAIN_NUMBER = Regex("""(\d{1,3})""")
    private val DISC_NUMBER = Regex("""(\d{1,2})[-_. ](\d{1,3})""")

    private class Entry(val id: String, val name: String, val isDirectory: Boolean)

    private class Cached(val at: Long, val entries: List<Entry>)

    private val cache = LinkedHashMap<String, Cached>()

    /** Null when there is none (or it can't be read). Blocking: call it off the main thread. */
    fun find(context: Context, track: LibraryTrack): Lyrics? = try {
        val resolver = context.contentResolver
        val tree = track.folderUri.toUri()
        val hit = locate(resolver, tree, track) ?: return null
        read(resolver, tree, hit)?.let(LrcParser::parse)
    } catch (_: Exception) {
        null
    }

    private fun locate(resolver: ContentResolver, tree: Uri, track: LibraryTrack): String? {
        val segments = track.relativePath.split('/').dropLast(1)
        val docId = DocumentsContract.getDocumentId(track.documentUri.toUri())
        val folderId = knownParent(resolver, tree, docId) ?: walk(resolver, tree, segments) ?: return null
        val folder = list(resolver, tree, folderId) ?: return null
        val inDiscFolder = segments.lastOrNull()?.let(Albums::isDiscFolder) == true
        val parent = if (inDiscFolder) {
            (knownParent(resolver, tree, folderId) ?: walk(resolver, tree, segments.dropLast(1)))?.let { list(resolver, tree, it) }
        } else null

        // The places to look, own folder first: (entries, is an LRC folder, a plain number is allowed there)
        class Place(val entries: List<Entry>, val isLrc: Boolean, val plainNumber: Boolean)
        val places = buildList {
            lrcFolder(resolver, tree, folder)?.let { add(Place(it, true, inDiscFolder || discOne(track))) }
            add(Place(folder, false, false))
            if (parent != null) {
                lrcFolder(resolver, tree, parent)?.let { add(Place(it, true, discOne(track))) }
                add(Place(parent, false, false))
            }
        }
        fun files(place: Place) = place.entries.filter { !it.isDirectory && it.name.endsWith(".lrc", ignoreCase = true) }
        fun base(entry: Entry) = entry.name.dropLast(4).trim()

        // 1. By number
        val number = track.trackNumber
        if (number != null) {
            for (place in places.filter { it.isLrc }) {
                for (file in files(place)) {
                    val name = base(file)
                    PLAIN_NUMBER.matchEntire(name)?.let {
                        if (place.plainNumber && it.groupValues[1].toInt() == number) return file.id
                    }
                    DISC_NUMBER.matchEntire(name)?.let {
                        val disc = it.groupValues[1].toInt()
                        if (disc == (track.discNumber ?: 1) && it.groupValues[2].toInt() == number) return file.id
                    }
                }
            }
        }
        // 2. Artist and title
        val wanted = expectedNames(track)
        if (wanted.isNotEmpty()) {
            for (place in places) for (file in files(place)) if (normalize(base(file)) in wanted) return file.id
        }
        // 3. The title alone (the file is in the track's own album folder, so titles hardly clash)
        val titles = titleNames(track)
        for (place in places) for (file in files(place)) if (normalize(base(file)) in titles) return file.id
        // 4. The audio file's name
        val own = track.relativePath.substringAfterLast('/').substringBeforeLast('.')
        for (place in places) for (file in files(place)) if (base(file).equals(own, ignoreCase = true)) return file.id
        return null
    }

    private fun discOne(track: LibraryTrack) = (track.discNumber ?: 1) <= 1

    private fun lrcFolder(resolver: ContentResolver, tree: Uri, entries: List<Entry>): List<Entry>? =
        entries.firstOrNull { it.isDirectory && it.name.equals("LRC", ignoreCase = true) }?.let { list(resolver, tree, it.id) }

    private fun normalize(text: String): String =
        text.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    /** The title as it may be written in a file name: in full, without a trailing (…) or […], without a trailing " - …"; normalized. */
    private fun titleNames(track: LibraryTrack): Set<String> {
        val title = track.displayTitle
        return listOf(
            title,
            title.replace(Regex("""\s*[(\[][^)\]]*[)\]]\s*$"""), ""),
            title.substringBefore(" - "),
        ).map(::normalize).filter { it.isNotEmpty() }.toSet()
    }

    /** Every name an artist-and-title file could have, normalized. */
    private fun expectedNames(track: LibraryTrack): Set<String> {
        val titles = titleNames(track)
        val artists = listOfNotNull(
            track.artists.joinToString(", ").ifBlank { null },
            track.artists.firstOrNull(),
            track.albumArtists.joinToString(", ").ifBlank { null },
            track.albumArtists.firstOrNull(),
        ).map(::normalize).filter { it.isNotEmpty() }.distinct()
        return buildSet { for (artist in artists) for (t in titles) add(artist + t) }
    }

    // ---- Storage Access Framework ----

    /** The parent directory by the provider's usual naming (`a/b/c` → `a/b`), kept only if it really holds [childId]. */
    private fun knownParent(resolver: ContentResolver, tree: Uri, childId: String): String? {
        val guess = childId.substringBeforeLast('/', "")
        if (guess.isEmpty()) return null
        return guess.takeIf { list(resolver, tree, it)?.any { entry -> entry.id == childId } == true }
    }

    /** The directory at [segments] below the tree's root, found by name. */
    private fun walk(resolver: ContentResolver, tree: Uri, segments: List<String>): String? {
        var id = DocumentsContract.getTreeDocumentId(tree)
        for (segment in segments) {
            id = list(resolver, tree, id)?.firstOrNull { it.isDirectory && it.name == segment }?.id ?: return null
        }
        return id
    }

    private fun list(resolver: ContentResolver, tree: Uri, directoryId: String): List<Entry>? {
        val key = "$tree|$directoryId"
        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[key]?.takeIf { now - it.at < CACHE_MS }?.let { return it.entries }
        }
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directoryId)
        val entries = mutableListOf<Entry>()
        val cursor = try {
            resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null)
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                entries += Entry(id, name, it.getString(2) == Document.MIME_TYPE_DIR)
            }
        }
        synchronized(cache) {
            cache[key] = Cached(now, entries)
            while (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
        }
        return entries
    }

    /** UTF-8 (a byte order mark is dropped by the parser), else Windows-1252; a file over 1 MiB isn't lyrics. */
    private fun read(resolver: ContentResolver, tree: Uri, documentId: String): String? {
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
        val bytes = resolver.openInputStream(uri)?.use { it.readNBytes(MAX_BYTES + 1) } ?: return null
        if (bytes.size > MAX_BYTES) return null
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) {
            String(bytes, charset("windows-1252"))
        }
    }
}
