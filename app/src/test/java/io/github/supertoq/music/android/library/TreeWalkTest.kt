package io.github.supertoq.music.android.library

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TreeWalkTest {
    /** Runs a walk whose listings never suspend, without a coroutine library. */
    private fun <T> run(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }

    private fun dir(id: String) = TreeWalk.Entry(id, id.substringAfterLast('/'), directory = true, mime = "", size = 0, lastModified = 0)
    private fun file(id: String, size: Long = 1) = TreeWalk.Entry(id, id.substringAfterLast('/'), directory = false, mime = "audio/flac", size = size, lastModified = 2)

    /** A tree by directory id: root > Artist > Album (with a disc folder), a dot folder, a file at the top. */
    private val tree = mapOf(
        "root" to listOf(dir("root/Artist"), dir("root/.hidden"), file("root/top.mp3")),
        "root/Artist" to listOf(dir("root/Artist/Album"), file("root/Artist/artist.png"), file("root/Artist/.nomedia")),
        "root/Artist/Album" to listOf(file("root/Artist/Album/01 Song.flac"), dir("root/Artist/Album/CD2")),
        "root/Artist/Album/CD2" to listOf(file("root/Artist/Album/CD2/01 Other.flac")),
        "root/.hidden" to listOf(file("root/.hidden/secret.flac")),
    )

    private fun walk(skip: Set<String> = emptySet(), levels: MutableList<List<String>>? = null, broken: String? = null) = run {
        TreeWalk.walk("root", skip) { ids ->
            levels?.add(ids)
            ids.map { id -> if (id == broken) null else tree[id] }
        }
    }

    @Test
    fun `every file below the root comes with its path, dot names left out`() {
        val found = walk()!!.map { it.relativePath }.sorted()
        assertEquals(
            listOf("Artist/Album/01 Song.flac", "Artist/Album/CD2/01 Other.flac", "Artist/artist.png", "top.mp3"),
            found,
        )
    }

    @Test
    fun `each level is listed at once, one level after another`() {
        val levels = mutableListOf<List<String>>()
        walk(levels = levels)
        assertEquals(listOf(listOf("root"), listOf("root/Artist"), listOf("root/Artist/Album"), listOf("root/Artist/Album/CD2")), levels)
    }

    @Test
    fun `another picked folder inside is not walked into`() {
        val found = walk(skip = setOf("root/Artist/Album"))!!.map { it.relativePath }.sorted()
        assertEquals(listOf("Artist/artist.png", "top.mp3"), found)
    }

    @Test
    fun `one directory that can't be listed makes the whole walk incomplete`() {
        assertNull(walk(broken = "root/Artist/Album/CD2"))
        assertNull(walk(broken = "root"))
    }

    @Test
    fun `sizes and times come through as the provider gave them`() {
        val song = walk()!!.first { it.relativePath == "Artist/Album/01 Song.flac" }.entry
        assertEquals(1L, song.size)
        assertEquals(2L, song.lastModified)
        assertEquals("root/Artist/Album/01 Song.flac", song.id)
    }

    @Test
    fun `an answer that doesn't fit the level is taken as incomplete`() {
        val result = run { TreeWalk.walk("root", emptySet()) { emptyList() } }
        assertNull(result)
    }
}
