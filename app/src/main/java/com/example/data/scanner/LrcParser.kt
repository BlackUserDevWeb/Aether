package com.example.data.scanner

import com.example.core.model.LyricLine

data class ParsedLrc(
    val lines: List<LyricLine>,
    val offsetMs: Long,
    val plainText: String
)

object LrcParser {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTagRegex = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val metadataTagRegex = Regex("""^\[[a-zA-Z]+:.*]$""")

    fun parse(rawLrc: String): ParsedLrc {
        if (rawLrc.isBlank()) {
            return ParsedLrc(emptyList(), 0L, "")
        }

        var fileOffsetMs = 0L
        val parsedLines = mutableListOf<LyricLine>()
        val plainBuilder = StringBuilder()

        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val offsetMatch = offsetTagRegex.find(trimmed)
            if (offsetMatch != null) {
                fileOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!metadataTagRegex.matches(trimmed)) {
                    plainBuilder.appendLine(trimmed)
                }
                return@forEach
            }

            val lyricText = timestampRegex.replace(trimmed, "").trim()
            if (lyricText.isNotEmpty()) {
                plainBuilder.appendLine(lyricText)
            }

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fractionRaw = match.groupValues[3]
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                parsedLines.add(
                    LyricLine(
                        timestampMs = totalMs,
                        text = if (lyricText.isEmpty()) "..." else lyricText
                    )
                )
            }
        }

        val sorted = parsedLines.sortedBy { it.timestampMs }
        return ParsedLrc(
            lines = sorted,
            offsetMs = fileOffsetMs,
            plainText = plainBuilder.toString().trim()
        )
    }

    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        offsetMs: Long
    ): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs + offsetMs
        var activeIdx = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= effectivePos) {
                activeIdx = i
            } else {
                break
            }
        }
        return activeIdx
    }
}
