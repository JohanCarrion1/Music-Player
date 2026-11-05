package com.example.musicplayer.data

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

object LyricsParser {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{1,2})(?:\.(\d{1,3}))?]""")

    fun parse(content: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        content.lineSequence().forEach { raw ->
            val matches = timestampRegex.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val lineText = raw.replace(timestampRegex, "").trim()
            if (lineText.isBlank()) return@forEach
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fraction = match.groupValues[3]
                val fractionMs = when {
                    fraction.isEmpty() -> 0L
                    fraction.length >= 3 -> fraction.substring(0, 3).toLong()
                    else -> fraction.toLong() * 10L
                }
                result.add(
                    LyricLine(
                        timeMs = minutes * 60_000L + seconds * 1_000L + fractionMs,
                        text = lineText,
                    ),
                )
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var index = 0
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) index = i else break
        }
        return index
    }
}