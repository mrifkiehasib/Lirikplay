package com.example

import com.example.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parseStandardAndMultiTimestampLrc() {
        val raw = """
            [ti:Sample Song]
            [offset:250]
            [00:05.50] Baris pertama
            [00:12.00][00:45.25] Bagian reff
            [00:20.123] Baris ketiga
        """.trimIndent()

        val result = LrcParser.parse(raw)
        assertEquals(250L, result.embeddedOffsetMs)
        assertEquals(4, result.lines.size)
        assertEquals(5_500L, result.lines[0].timestampMs)
        assertEquals("Baris pertama", result.lines[0].text)
        assertEquals(12_000L, result.lines[1].timestampMs)
        assertEquals("Bagian reff", result.lines[1].text)
        assertEquals(20_123L, result.lines[2].timestampMs)
        assertEquals(45_250L, result.lines[3].timestampMs)
        assertEquals("Bagian reff", result.lines[3].text)
    }

    @Test
    fun parseEnhancedWordSyncLrc() {
        val raw = """
            [00:10.00]<00:10.00>Aku <00:10.60>ingin <00:11.20>pulang
            [00:14.00] Baris biasa
        """.trimIndent()

        val result = LrcParser.parse(raw)
        assertEquals(2, result.lines.size)
        val wordLine = result.lines[0]
        assertTrue(wordLine.isWordSynced)
        assertEquals(3, wordLine.words.size)
        assertEquals(10_000L, wordLine.words[0].startMs)
        assertEquals(10_600L, wordLine.words[0].endMs)
        assertEquals("Aku ", wordLine.words[0].text)
        assertEquals(11_200L, wordLine.words[2].startMs)
        assertEquals(14_000L, wordLine.words[2].endMs)
        assertEquals("Aku ingin pulang", wordLine.text)

        val plainLine = result.lines[1]
        assertEquals(false, plainLine.isWordSynced)
        assertEquals("Baris biasa", plainLine.text)
    }

    @Test
    fun findActiveLineIndexRespectsOffsetAndPositions() {
        val lines = LrcParser.parse(
            """
            [00:10.00] Line 1
            [00:20.00] Line 2
            [00:30.00] Line 3
            """.trimIndent(),
        ).lines

        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 5_000L, 0L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 10_000L, 0L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 19_999L, 0L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 20_000L, 0L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 35_000L, 0L))

        // Positive offset (+1500ms) delays line 2 (at 20_000ms) until 21_500ms
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 21_000L, 1_500L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 21_500L, 1_500L))
    }

    @Test
    fun serializeProducesValidLrcAndEnhancedLrc() {
        val lines = LrcParser.convertPlainTextToTimedSkeleton("Satu\nDua")
        val serialized = LrcParser.serialize(lines)
        assertTrue(serialized.contains("[00:00.00] Satu"))
        assertTrue(serialized.contains("[00:04.00] Dua"))

        val parsedWord = LrcParser.parse("[00:05.00]<00:05.00>Halo <00:05.50>Dunia").lines
        val roundTrip = LrcParser.serialize(parsedWord)
        assertTrue(roundTrip.contains("<00:05.00>Halo "))
        assertTrue(roundTrip.contains("<00:05.50>Dunia"))
    }
}
