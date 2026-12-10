package io.github.supertoq.music.android.lyrics

/** One line of lyrics; [timeMs] is -1 in lyrics without timestamps. */
data class LyricLine(val timeMs: Long, val text: String)

/** Lyrics from a `.lrc` file: [synced] when the lines carry timestamps (sorted by time), else plain text. */
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

/** Reads the text of a `.lrc` file. */
object LrcParser {
    private val TIME = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val META = Regex("""\[([A-Za-z#]+):([^\]]*)]""")
    private val WORD_TIME = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
    private val OFFSET = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    /** Null when the text holds no lyrics at all. */
    fun parse(raw: String): Lyrics? {
        val text = raw.removePrefix("﻿")
        val offset = OFFSET.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val timed = mutableListOf<LyricLine>()
        val plain = mutableListOf<String>()
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            // Leading tags: any number of [mm:ss.xx] and metadata tags
            var rest = trimmed
            val times = mutableListOf<Long>()
            while (rest.startsWith("[")) {
                val time = TIME.find(rest)?.takeIf { it.range.first == 0 }
                if (time != null) {
                    times += toMs(time.groupValues[1], time.groupValues[2], time.groupValues[3])
                    rest = rest.substring(time.value.length)
                    continue
                }
                val meta = META.find(rest)?.takeIf { it.range.first == 0 } ?: break
                rest = rest.substring(meta.value.length)
            }
            val content = WORD_TIME.replace(rest, "").trim()
            if (times.isNotEmpty()) {
                for (time in times) timed += LyricLine((time - offset).coerceAtLeast(0), content)
            } else if (rest.length == trimmed.length || content.isNotEmpty()) {
                plain += content
            }
            // else: a line of metadata only ([ar:], [ti:], [offset:] …): ignored
        }
        if (timed.isNotEmpty()) return Lyrics(timed.sortedBy { it.timeMs }, synced = true)
        val lines = plain.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
        if (lines.isEmpty()) return null
        return Lyrics(lines.map { LyricLine(-1, it) }, synced = false)
    }

    private fun toMs(minutes: String, seconds: String, fraction: String): Long {
        val fractionMs = when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLong() * 100
            2 -> fraction.toLong() * 10
            else -> fraction.take(3).toLong()
        }
        return minutes.toLong() * 60_000 + seconds.toLong() * 1000 + fractionMs
    }
}
