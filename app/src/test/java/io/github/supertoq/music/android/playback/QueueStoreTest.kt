package io.github.supertoq.music.android.playback

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueStoreTest {
    private fun store() = QueueStore(File(Files.createTempDirectory("queue").toFile(), "queue"))

    @Test
    fun `a queue with playlist entries reads back as it was written`() {
        val store = store()
        val queue = SavedQueue(
            uris = listOf("content://a", "content://b", "content://c"),
            current = 1,
            positionMs = 4200,
            shuffle = true,
            repeatMode = 2,
            shuffleOrder = listOf(1, 0, 2),
            entryIds = listOf(17L, null, 19L),
        )
        store.save(queue)
        assertEquals(queue, store.load())
    }

    @Test
    fun `a queue written before entries were kept reads with none`() {
        val file = File(Files.createTempDirectory("queue").toFile(), "queue")
        file.writeText("1\t0\t0\t0\t0\n\ncontent://a\ncontent://b\n")
        val loaded = QueueStore(file).load()!!
        assertEquals(listOf("content://a", "content://b"), loaded.uris)
        assertEquals(listOf<Long?>(null, null), loaded.entryIds)
    }

    @Test
    fun `the saved place names the track the player stopped on`() {
        val queue = SavedQueue(listOf("content://a", "content://b"), current = 1, positionMs = 0, shuffle = false, repeatMode = 0, shuffleOrder = emptyList())
        assertEquals("content://b", queue.currentUri)
        assertEquals(null, queue.copy(current = 2).currentUri)
        assertEquals(null, queue.copy(current = -1).currentUri)
    }

    private val saved = SavedQueue(listOf("content://a", "content://b", "content://a"), current = 0, positionMs = 100, shuffle = false, repeatMode = 0, shuffleOrder = emptyList())

    @Test
    fun `a place saved after the queue is where it comes back`() {
        val store = store()
        store.save(saved)
        store.savePlace(SavedPlace("content://b", 1, 5000))
        assertEquals(saved.copy(current = 1, positionMs = 5000), store.load())
        // The whole queue again: the place before it no longer counts
        store.save(saved.copy(positionMs = 200))
        assertEquals(saved.copy(positionMs = 200), store.load())
    }

    @Test
    fun `a place that names another track than the queue has there is left out`() {
        val store = store()
        store.save(saved)
        store.savePlace(SavedPlace("content://z", 1, 5000))
        assertEquals(saved, store.load())
        store.savePlace(SavedPlace("content://a", 9, 5000))
        assertEquals(saved, store.load())
    }

    @Test
    fun `an emptied queue takes its place with it`() {
        val store = store()
        store.save(saved)
        store.savePlace(SavedPlace("content://b", 1, 5000))
        store.save(null)
        assertEquals(null, store.load())
    }
}
