package io.github.supertoq.music.android.library

/**
 * The walk through a picked folder's tree, without Android (FolderWalker lists the directories), so it can be tested:
 * a level at a time, every directory of a level listed by [walk]'s caller at once (in parallel, in the app), the next
 * level from what they hold.
 */
internal object TreeWalk {
    /** What a directory listing reports for one child. [directory]: a folder, walked into. */
    class Entry(val id: String, val name: String, val directory: Boolean, val mime: String, val size: Long, val lastModified: Long)

    /** A file below the root, with its path relative to the root ("Artist/Album/01 Song.flac"). */
    class Found(val relativePath: String, val entry: Entry)

    /**
     * Every file below [rootId], with its relative path; names starting with a dot left out, and directories in
     * [skipDirectories] (other picked folders inside this one) not walked into.
     *
     * @param listLevel lists the given directories, answering each, in the same order, with its children or null
     *   when it couldn't be listed
     * @return null when any directory couldn't be listed: an incomplete walk must never look like deleted files
     */
    suspend fun walk(rootId: String, skipDirectories: Set<String>, listLevel: suspend (List<String>) -> List<List<Entry>?>): List<Found>? {
        val files = mutableListOf<Found>()
        var level = listOf(rootId to "")
        while (level.isNotEmpty()) {
            val listed = listLevel(level.map { it.first })
            if (listed.size != level.size) return null
            val next = mutableListOf<Pair<String, String>>()
            level.forEachIndexed { index, (_, path) ->
                val children = listed[index] ?: return null
                for (child in children) {
                    if (child.name.startsWith('.')) continue
                    val relative = if (path.isEmpty()) child.name else "$path/${child.name}"
                    if (child.directory) {
                        if (child.id !in skipDirectories) next += child.id to relative
                    } else {
                        files += Found(relative, child)
                    }
                }
            }
            level = next
        }
        return files
    }
}
