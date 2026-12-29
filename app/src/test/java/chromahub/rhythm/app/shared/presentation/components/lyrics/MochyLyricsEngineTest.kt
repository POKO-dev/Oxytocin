/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

import chromahub.rhythm.app.shared.data.model.LyricsData
import chromahub.rhythm.app.util.WordByWordLyricsPolicy
import chromahub.rhythm.app.util.WordByWordWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MochyLyricsEngineTest {

    @Test
    fun errorMessageLyricsParseToEmpty() {
        OxytocinLyricsBridge.clearCache()
        val error = LyricsData(plainLyrics = "No lyrics found for this song", syncedLyrics = null)
        val parsed = OxytocinLyricsBridge.parseCached(error)
        assertTrue(parsed.isEmpty)
        assertTrue(parsed.unsynced)
        assertEquals(TickerSlot.EMPTY, tickerSlot(parsed.lines, 10_000L, parsed.unsynced).kind)
    }

    @Test
    fun wordSpacingFixesContractionsAndPartTokens() {
        val words = listOf(
            WordByWordWord(text = "I", isPart = false, timestamp = 0L, endtime = 100L),
            WordByWordWord(text = "'m", isPart = false, timestamp = 100L, endtime = 200L),
            WordByWordWord(text = "fin", isPart = false, timestamp = 200L, endtime = 300L),
            WordByWordWord(text = "ished", isPart = true, timestamp = 300L, endtime = 500L),
            WordByWordWord(text = "oil", isPart = false, timestamp = 500L, endtime = 700L),
            WordByWordWord(text = "'cause", isPart = false, timestamp = 700L, endtime = 900L),
            WordByWordWord(text = "talkin'", isPart = false, timestamp = 900L, endtime = 1100L),
            WordByWordWord(text = "'bout", isPart = false, timestamp = 1100L, endtime = 1300L),
        )
        assertEquals("I'm finished oil 'cause talkin' 'bout", WordByWordLyricsPolicy.formatLineText(words))
    }

    @Test
    fun findsCurrentLineAndAnchorWithLeadIn() {
        val lines = listOf(
            OxytocinLyricEntry(
                time = 10_000L,
                text = "First line",
                words = listOf(OxytocinWordTimestamp("First", 10.0, 12.0), OxytocinWordTimestamp("line", 12.0, 14.5)),
            ),
            OxytocinLyricEntry(
                time = 14_000L,
                text = "Second line",
                words = listOf(OxytocinWordTimestamp("Second", 14.0, 15.0), OxytocinWordTimestamp("line", 15.0, 16.0)),
            ),
            OxytocinLyricEntry(
                time = 25_000L,
                text = "Third line",
                words = listOf(OxytocinWordTimestamp("Third", 25.0, 26.0), OxytocinWordTimestamp("line", 26.0, 27.0)),
            ),
        )
        // Before first line (even considering 300ms lead-in)
        assertEquals(-1, findCurrentLineIndex(lines, 5_000L))
        // 250ms before line 0 -> 300ms lead-in triggers line 0
        assertEquals(0, findCurrentLineIndex(lines, 9_750L))
        // Overlapping word from line 0 at 14.1s keeps anchor at 0
        assertEquals(1, findCurrentLineIndex(lines, 14_100L))
        assertEquals(0, lyricAnchorIndex(lines, 14_100L))
        // Past last line end -> returns lines.size
        assertEquals(lines.size, findCurrentLineIndex(lines, 30_000L))
    }

    @Test
    fun buildsIntroAndMidSongInterludesAndTracksActiveGap() {
        val lines = listOf(
            OxytocinLyricEntry(
                time = 10_000L,
                text = "Hello",
                words = listOf(OxytocinWordTimestamp("Hello", 10.0, 11.0)),
            ),
            OxytocinLyricEntry(
                time = 20_000L,
                text = "World",
                words = listOf(OxytocinWordTimestamp("World", 20.0, 21.0)),
            ),
        )
        val rows = buildLyricRows(lines)
        assertEquals(4, rows.size)
        assertTrue(rows[0] is LyricRow.Interlude)
        assertTrue(rows[1] is LyricRow.Line)
        assertTrue(rows[2] is LyricRow.Interlude)
        assertTrue(rows[3] is LyricRow.Line)

        assertEquals(-1, activeInterludeOf(rows, 5_000L))
        assertEquals(NO_INTERLUDE, activeInterludeOf(rows, 9_800L)) // within 300ms lead-in
        assertEquals(0, activeInterludeOf(rows, 15_000L))
        assertEquals(NO_INTERLUDE, activeInterludeOf(rows, 19_800L))

        // Ticker agrees with interludes and lines
        assertEquals(TickerSlot(TickerSlot.GAP, -1), tickerSlot(lines, 5_000L))
        assertEquals(TickerSlot(TickerSlot.LINE, 0), tickerSlot(lines, 10_500L))
        assertEquals(TickerSlot(TickerSlot.GAP, 0), tickerSlot(lines, 15_000L))
        assertEquals(TickerSlot(TickerSlot.END, 1), tickerSlot(lines, 25_000L))
    }

    @Test
    fun lineLookSplitsActiveUpcomingPastAndBlurStages() {
        assertEquals(LineLook(LyricsLineState.ACTIVE, 0), lineLook(index = 2, current = 2, anchor = 2, unsynced = false, interlude = false))
        assertEquals(LineLook(LyricsLineState.UPCOMING, 1), lineLook(index = 3, current = 2, anchor = 2, unsynced = false, interlude = false))
        assertEquals(LineLook(LyricsLineState.PAST, 1), lineLook(index = 1, current = 2, anchor = 2, unsynced = false, interlude = false))
        assertEquals(LineLook(LyricsLineState.DEFAULT, 2), lineLook(index = 5, current = 2, anchor = 2, unsynced = false, interlude = false))
        assertEquals(LineLook(LyricsLineState.ACTIVE, 0), lineLook(index = 5, current = -1, anchor = -1, unsynced = true, interlude = false))
    }

    @Test
    fun splitsInlineBackingVocalAndDetectsDuetAndRtl() {
        val parts = splitBackingVocal(
            text = "Hold on (yeah baby)",
            words = listOf(
                OxytocinWordTimestamp("Hold", 1.0, 1.5),
                OxytocinWordTimestamp("on", 1.5, 2.0),
                OxytocinWordTimestamp("(yeah", 2.0, 2.4),
                OxytocinWordTimestamp("baby)", 2.4, 2.9),
            ),
        )
        assertEquals("Hold on", parts.lead)
        assertEquals("yeah baby", parts.backing)
        assertEquals(2, parts.leadWords?.size)
        assertEquals(listOf("yeah", "baby"), parts.backingWords?.map { it.text })

        assertFalse(usesAgentAlignment(listOf(OxytocinLyricEntry(0L, "Solo", agent = "v1"))))
        assertTrue(
            usesAgentAlignment(
                listOf(
                    OxytocinLyricEntry(0L, "Lead", agent = "v1"),
                    OxytocinLyricEntry(1000L, "Answer", agent = "v2"),
                )
            )
        )
        assertTrue(lyricsReadRtl(listOf(OxytocinLyricEntry(0L, "مرحبا بالعالم"))))
        assertFalse(lyricsReadRtl(listOf(OxytocinLyricEntry(0L, "Hello world"))))
    }

    @Test
    fun parseCacheReturnsHitAndEvictsOldest() {
        OxytocinLyricsBridge.clearCache()
        val first = LyricsData(plainLyrics = "Line 1\nIf I ain&apos;t got", syncedLyrics = null)
        val firstParsed = OxytocinLyricsBridge.parseCached(first)
        assertEquals(2, firstParsed.lines.size)
        assertEquals("If I ain't got", firstParsed.lines[1].text)
        assertSame(firstParsed, OxytocinLyricsBridge.peekCached(first))

        for (i in 1..12) {
            OxytocinLyricsBridge.parseCached(LyricsData(plainLyrics = "Song $i", syncedLyrics = null))
        }
        assertNull(OxytocinLyricsBridge.peekCached(first))
        val last = LyricsData(plainLyrics = "Song 12", syncedLyrics = null)
        assertNotNull(OxytocinLyricsBridge.peekCached(last))
    }

    @Test
    fun parseWordByWordJsonProducesMergedWordsAndSyllables() {
        val json = """
            [
              {
                "text": [
                  { "text": "fin", "part": false, "timestamp": 10000, "endtime": 10300 },
                  { "text": "ished", "part": true, "timestamp": 10300, "endtime": 10800 },
                  { "text": "oil", "part": false, "timestamp": 10800, "endtime": 11100 },
                  { "text": "'cause", "part": false, "timestamp": 11100, "endtime": 11600 }
                ],
                "timestamp": 10000,
                "endtime": 11600
              },
              {
                "text": [{ "text": "World", "part": false, "timestamp": 20000, "endtime": 21000 }],
                "timestamp": 20000,
                "endtime": 21000
              }
            ]
        """.trimIndent()
        val parsed = OxytocinLyricsBridge.parseCached(LyricsData(plainLyrics = null, syncedLyrics = null, wordByWordLyrics = json))
        assertFalse(parsed.unsynced)
        assertEquals(2, parsed.lines.size)
        assertEquals("finished oil 'cause", parsed.lines[0].text)
        // Syllable tokens preserved for smooth sweep; merged whole words built cleanly
        assertEquals(4, parsed.lines[0].syllables?.size)
        assertEquals(3, parsed.lines[0].words?.size)
        assertEquals("finished", parsed.lines[0].words?.first()?.text)
    }
}
