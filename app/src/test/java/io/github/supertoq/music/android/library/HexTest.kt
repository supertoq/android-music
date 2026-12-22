package io.github.supertoq.music.android.library

import java.security.MessageDigest
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class HexTest {
    private fun old(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    @Test
    fun `gives exactly what the format call gave, for every byte value`() {
        val all = ByteArray(256) { it.toByte() }
        assertEquals(old(all), Hex.of(all))
    }

    @Test
    fun `the cover keys stay as they were, so the stored thumbnails are found`() {
        val random = Random(22122026)
        repeat(200) {
            val key = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2F" +
                random.nextLong() + "\u0000" + random.nextLong() + "\u0000" + random.nextInt()
            val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
            assertEquals(old(digest), Hex.of(digest))
        }
    }

    @Test
    fun `nothing gives nothing`() {
        assertEquals("", Hex.of(ByteArray(0)))
    }
}
