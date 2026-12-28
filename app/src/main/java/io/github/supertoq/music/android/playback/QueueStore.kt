package io.github.supertoq.music.android.playback

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * The queue as it was, to come back after the process is gone: document URIs only (no titles or
 * paths) and, for tracks played from a playlist, the entry they came from (so its page marks the
 * playing entry again), in the app's own no-backup directory.
 */
data class SavedQueue(
    val uris: List<String>,
    val current: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
    /** The shuffle's play order as player indices; empty when not shuffled. */
    val shuffleOrder: List<Int>,
    /** Each item's playlist entry id, null for one not played from a playlist; as long as [uris]. */
    val entryIds: List<Long?> = uris.map { null },
) {
    /** The track the player stopped on; null when the saved place is no item of the queue. */
    val currentUri: String? get() = uris.getOrNull(current)
}

/** Where in the saved queue the player is: written far more often than the queue, which can be long. */
data class SavedPlace(val uri: String, val current: Int, val positionMs: Long)

class QueueStore(private val file: File) {
    constructor(context: Context) : this(File(context.noBackupFilesDir, "queue"))

    /** The place since the queue was last written; it counts only while the queue has the same track there. */
    private val placeFile = File(file.path + "_place")

    /** The whole queue, its place included. */
    @Synchronized
    fun save(queue: SavedQueue?) {
        // The place kept beside the previous queue goes first: it must not be taken for this one's
        placeFile.delete()
        if (queue == null || queue.uris.isEmpty()) {
            file.delete()
            return
        }
        write(
            file,
            buildString {
                append(VERSION).append('\t').append(queue.current).append('\t').append(queue.positionMs).append('\t')
                    .append(if (queue.shuffle) 1 else 0).append('\t').append(queue.repeatMode).append('\n')
                append(queue.shuffleOrder.joinToString(",")).append('\n')
                // One line per item: its URI, and after a tab its playlist entry when it has one
                queue.uris.forEachIndexed { i, uri ->
                    append(uri)
                    queue.entryIds.getOrNull(i)?.let { append('\t').append(it) }
                    append('\n')
                }
            },
        )
    }

    /** Only the place, in the queue as it was last saved. */
    @Synchronized
    fun savePlace(place: SavedPlace) = write(placeFile, "$VERSION\t${place.current}\t${place.positionMs}\t${place.uri}")

    /** Written whole to a temporary file and renamed, so a crash never leaves half a file. */
    private fun write(target: File, text: String) {
        try {
            val partial = File(target.path + ".part")
            partial.writeText(text)
            partial.renameTo(target)
        } catch (_: IOException) {
            // The previous copy stays; the next change writes again
        }
    }

    fun load(): SavedQueue? {
        val queue = loadQueue() ?: return null
        val place = loadPlace() ?: return queue
        return if (queue.uris.getOrNull(place.current) == place.uri) queue.copy(current = place.current, positionMs = place.positionMs) else queue
    }

    private fun loadPlace(): SavedPlace? = try {
        val parts = placeFile.takeIf { it.exists() }?.readText()?.split('\t', limit = 4)
        if (parts == null || parts.size < 4 || parts[0] != VERSION) null else SavedPlace(parts[3], parts[1].toInt(), parts[2].toLong())
    } catch (_: IOException) {
        null
    } catch (_: NumberFormatException) {
        null
    }

    private fun loadQueue(): SavedQueue? {
        try {
            val lines = file.takeIf { it.exists() }?.readLines() ?: return null
            val header = lines.getOrNull(0)?.split('\t') ?: return null
            if (header.size < 5 || header[0] != VERSION) return null
            // Lines without a tab (written before entries were kept) are plain URIs
            val items = lines.drop(2).filter { it.isNotEmpty() }.map { it.split('\t', limit = 2) }
            return SavedQueue(
                uris = items.map { it[0] },
                current = header[1].toInt(),
                positionMs = header[2].toLong(),
                shuffle = header[3] == "1",
                repeatMode = header[4].toInt(),
                shuffleOrder = lines.getOrNull(1).orEmpty().split(',').mapNotNull { it.toIntOrNull() },
                entryIds = items.map { it.getOrNull(1)?.toLongOrNull() },
            )
        } catch (_: IOException) {
            return null
        } catch (_: NumberFormatException) {
            return null
        }
    }

    private companion object {
        const val VERSION = "1"
    }
}
