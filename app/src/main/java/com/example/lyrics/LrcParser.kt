package com.example.lyrics

import com.example.model.LyricLine
import com.example.model.WordToken
import java.util.Locale
import kotlin.math.abs

object LrcParser {

    // Matches [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], or [mm:ss]
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    // Matches Enhanced LRC word tags <mm:ss.xx>, <mm:ss.xxx>, <mm:ss>
    private val WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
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

            // Collect leading consecutive [mm:ss.xx] tags
            val leadingTimestamps = mutableListOf<Long>()
            var cursor = 0
            while (cursor < trimmed.length) {
                val match = TIMESTAMP_REGEX.matchAt(trimmed, cursor) ?: break
                leadingTimestamps.add(parseTimestampMatch(match))
                cursor = match.range.last + 1
                while (cursor < trimmed.length && trimmed[cursor] == ' ') {
                    if (TIMESTAMP_REGEX.matchAt(trimmed, cursor + 1) != null) {
                        cursor++
                    } else {
                        break
                    }
                }
            }

            if (leadingTimestamps.isEmpty()) return@forEach

            val body = trimmed.substring(cursor).trim()
            val wordMatches = WORD_TAG_REGEX.findAll(body).toList()

            if (wordMatches.isNotEmpty()) {
                val tokens = extractWordTokens(body, wordMatches, leadingTimestamps.first())
                val plainCombined = tokens.joinToString("") { it.text }.trim()
                val lineStart = tokens.firstOrNull()?.startMs ?: leadingTimestamps.first()
                parsedLines.add(
                    LyricLine(
                        timestampMs = lineStart,
                        text = plainCombined,
                        words = tokens,
                    ),
                )
            } else {
                // Check for inline [mm:ss.xx] word timestamps after the leading tag
                val inlineMatches = TIMESTAMP_REGEX.findAll(body).toList()
                if (inlineMatches.isNotEmpty()) {
                    val tokens = extractWordTokens(body, inlineMatches, leadingTimestamps.first())
                    val plainCombined = tokens.joinToString("") { it.text }.trim()
                    val lineStart = tokens.firstOrNull()?.startMs ?: leadingTimestamps.first()
                    parsedLines.add(
                        LyricLine(
                            timestampMs = lineStart,
                            text = plainCombined,
                            words = tokens,
                        ),
                    )
                } else {
                    leadingTimestamps.forEach { ts ->
                        parsedLines.add(LyricLine(timestampMs = ts, text = body))
                    }
                }
            }
        }

        val sorted = parsedLines
            .filter { it.text.isNotBlank() || parsedLines.size <= 3 }
            .sortedBy { it.timestampMs }

        // Resolve final endMs for the last word token of each word-synced line using next line timestamp
        val finalized = sorted.mapIndexed { index, line ->
            if (line.words.isEmpty()) {
                line
            } else {
                val nextLineStart = sorted.getOrNull(index + 1)?.timestampMs
                val fixedWords = line.words.mapIndexed { wIdx, token ->
                    if (wIdx < line.words.lastIndex) {
                        token
                    } else {
                        val fallbackDur = (token.text.trim().length * 95L).coerceIn(550L, 2600L)
                        val computedEnd = if (nextLineStart != null && nextLineStart > token.startMs) {
                            minOf(nextLineStart, token.startMs + 5000L)
                        } else {
                            token.startMs + fallbackDur
                        }
                        token.copy(endMs = computedEnd.coerceAtLeast(token.startMs + 250L))
                    }
                }
                line.copy(words = fixedWords)
            }
        }

        return ParseResult(lines = finalized, embeddedOffsetMs = embeddedOffsetMs)
    }

    private fun extractWordTokens(
        body: String,
        matches: List<MatchResult>,
        defaultLineStartMs: Long,
    ): List<WordToken> {
        data class RawSegment(val startMs: Long, val text: String)

        val segments = mutableListOf<RawSegment>()

        // Any prefix text before the first inline tag
        val firstMatch = matches.first()
        if (firstMatch.range.first > 0) {
            val prefix = body.substring(0, firstMatch.range.first)
            if (prefix.isNotBlank()) {
                segments.add(RawSegment(defaultLineStartMs, prefix))
            }
        }

        for (i in matches.indices) {
            val match = matches[i]
            val startMs = parseTimestampMatch(match)
            val textStart = match.range.last + 1
            val textEnd = if (i + 1 < matches.size) matches[i + 1].range.first else body.length
            val rawWord = body.substring(textStart, textEnd)
            if (rawWord.isNotEmpty()) {
                segments.add(RawSegment(startMs, rawWord))
            }
        }

        return segments.mapIndexed { idx, seg ->
            val nextStart = segments.getOrNull(idx + 1)?.startMs
            val estDur = (seg.text.trim().length * 90L).coerceIn(350L, 2200L)
            val endMs = if (nextStart != null && nextStart > seg.startMs) {
                nextStart
            } else {
                seg.startMs + estDur
            }
            WordToken(
                startMs = seg.startMs,
                endMs = endMs.coerceAtLeast(seg.startMs + 150L),
                text = seg.text,
            )
        }
    }

    private fun parseTimestampMatch(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
        val millis = when (fractionRaw.length) {
            0 -> 0L
            1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
            else -> fractionRaw.take(3).toLongOrNull() ?: 0L
        }
        return (minutes * 60_000L) + (seconds * 1_000L) + millis
    }

    /**
     * Binary search for the active lyric line at [positionMs] considering [offsetMs].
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

    fun formatWordTag(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centiseconds = (safeMs % 1000L) / 10L
        return String.format(Locale.US, "<%02d:%02d.%02d>", minutes, seconds, centiseconds)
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
                if (line.words.isNotEmpty()) {
                    val wordPart = line.words.joinToString("") { token ->
                        "${formatWordTag(token.startMs)}${token.text}"
                    }
                    "${formatTimestamp(line.timestampMs)} $wordPart"
                } else {
                    "${formatTimestamp(line.timestampMs)} ${line.text}"
                }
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
