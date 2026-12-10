package com.example.lyrics

import com.example.model.LyricLine
import java.util.Locale
import kotlin.math.abs

object LrcParser {

    // Matches [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], or [mm:ss]
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val METADATA_TAG_REGEX = Regex("""^\[(ti|ar|al|au|by|re|ve|length|offset):.*]$""", RegexOption.IGNORE_CASE)

    data class ParseResult(
        val lines: List<LyricLine>,
        val embeddedOffsetMs: Long,
    )

    fun parse(rawLrc: String?): ParseResult {
        if (rawLrc.isNullOrBlank()) return ParseResult(emptyList(), 0L)

        var embeddedOffsetMs = 0L
        val parsedLines = mutableListOf<LyricLine>()

        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val offsetMatch = OFFSET_TAG_REGEX.find(trimmed)
            if (offsetMatch != null) {
                embeddedOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
            }
            if (METADATA_TAG_REGEX.matches(trimmed)) {
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val lyricText = TIMESTAMP_REGEX.replace(trimmed, "").trim()
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                parsedLines.add(LyricLine(timestampMs = totalMs, text = lyricText))
            }
        }

        // Remove empty trailing spacer lines unless surrounded by instrumental gaps
        val sorted = parsedLines
            .filter { it.text.isNotBlank() || parsedLines.size <= 3 }
            .sortedBy { it.timestampMs }

        return ParseResult(lines = sorted, embeddedOffsetMs = embeddedOffsetMs)
    }

    /**
     * Binary search for the active lyric line at [positionMs] considering [offsetMs].
     * Positive offsetMs delays lyrics (line appears later); negative offsetMs makes lyrics appear earlier.
     */
    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        offsetMs: Long = 0L,
    ): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs - offsetMs
        if (effectivePos < lines.first().timestampMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= effectivePos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun formatTimestamp(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centiseconds = (safeMs % 1000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
    }

    fun formatDuration(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun formatOffset(offsetMs: Long): String {
        val sign = if (offsetMs > 0) "+" else if (offsetMs < 0) "-" else ""
        val sec = abs(offsetMs) / 1000.0
        return String.format(Locale.US, "%s%.2fs", sign, sec)
    }

    fun serialize(lines: List<LyricLine>): String {
        return lines.sortedBy { it.timestampMs }
            .joinToString(separator = "\n") { line ->
                "${formatTimestamp(line.timestampMs)} ${line.text}"
            }
    }

    fun convertPlainTextToTimedSkeleton(plainText: String): List<LyricLine> {
        return plainText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, text ->
                LyricLine(timestampMs = index * 4_000L, text = text)
            }
            .toList()
    }
}
