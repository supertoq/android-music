package io.github.supertoq.music.android.library

/**
 * Bytes as lower-case hex, two digits each: what `"%02x".format` gave for every byte, without a format call per byte, the
 * dearest part of the key of every cover shown (owner's request 22.12.2026). The cover thumbnails' file names are made
 * with it (CoverCache), so it must give exactly that.
 */
internal object Hex {
    private val DIGITS = "0123456789abcdef".toCharArray()

    fun of(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        bytes.forEachIndexed { i, byte ->
            val value = byte.toInt() and 0xFF
            chars[i * 2] = DIGITS[value ushr 4]
            chars[i * 2 + 1] = DIGITS[value and 0x0F]
        }
        return String(chars)
    }
}
