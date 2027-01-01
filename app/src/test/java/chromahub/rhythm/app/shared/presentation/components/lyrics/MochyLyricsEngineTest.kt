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
    fun pausedShortSeekWaitsForFreshPosition() {
        var now = 1000L
        var position = 1200L
        val clock = OxytocinPlaybackClock({ position }, { false }, nowMs = { now })
        assertEquals(1200L, clock())
        clock.snapTo(1300L)
        now += 16L
        assertEquals(1300L, clock())
        now += 120L
        assertEquals(1300L, clock())
        position = 1300L
        now += 16L
        assertEquals(1300L, clock())
    }

    @Test
    fun preservesSameTimestampLrcDuetVoicesAndTheirActiveRange() {
        val lrc = "[00:01.000]v1: Lead line\n[00:01.000]v2: Second voice\n[00:03.000]v1: Final line"
        val semantic = chromahub.rhythm.app.util.LrcUtils.parseLyrics(
            lrc,
            audioMimeType = null,
            parserOptions = chromahub.rhythm.app.util.LrcUtils.LrcParserOptions(true, true, null),
            format = chromahub.rhythm.app.util.LrcUtils.LyricFormat.LRC,
        ) as chromahub.rhythm.app.util.SemanticLyrics.SyncedLyrics
        assertTrue(semantic.text.none { it.isTranslated })
        val parsed = OxytocinLyricsBridge.parseRaw(null, lrc, null)
        assertEquals(listOf("Lead line", "Second voice", "Final line"), parsed.lines.map { it.text })
        assertEquals(listOf("v1", "v2", "v1"), parsed.lines.map { it.agent })
        assertNull(parsed.lines.first().translation)
        assertEquals(setOf(0, 1), OxytocinLyricsTimeline(parsed.lines).at(1500L).active)
    }

    @Test
    fun malformedWordTimesNeverReorderTheText() {
        val json = """[{"timestamp":1000,"endtime":2400,"text":
            [{"text":"First","timestamp":1600,"endtime":2000},
             {"text":"second","timestamp":1000,"endtime":1600}]}]"""
        val line = OxytocinLyricsBridge.parseRaw(json, null, null).lines.single()
        assertEquals("First second", line.text)
        assertTrue(line.words!!.zipWithNext().all { (first, second) -> second.startTime >= first.startTime })
    }

    @Test
    fun lineTimedAtZeroStaysTimedAfterConversion() {
        val ttml = """<tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="00:00.000" end="00:02.000">Single timed line</p>
            </div></body></tt>"""
        val structured = chromahub.rhythm.app.util.RhythmLyricsParser.parseTtmlLyrics(ttml)
        val json = com.google.gson.Gson().toJson(structured)
        val converted = OxytocinLyricsBridge.parseRaw(json, null, null)
        assertFalse(converted.unsynced)
        assertEquals(OxytocinLyricsBridge.parseRaw(null, ttml, null), converted)
    }

    @Test
    fun editorReplacesPriorWordTimingWithNewLineOrPlainPayload() {
        val edit = chromahub.rhythm.app.util.LyricsParser.parseEditorContent("[00:01.000]new edited line", "LINE_BY_LINE")
        assertNotNull(edit?.syncedLyrics)
        assertNull(edit?.wordByWordLyrics)
        assertEquals("new edited line", OxytocinLyricsBridge.parseCached(edit).lines.single().text)

        val plain = chromahub.rhythm.app.util.LyricsParser.parseEditorContent("fresh plain words", "SOURCE")
        assertNull(plain?.syncedLyrics)
        assertNull(plain?.wordByWordLyrics)
        assertEquals("fresh plain words", OxytocinLyricsBridge.parseCached(plain).lines.single().text)
    }

    @Test
    fun recordingCacheAndProviderMatchingDistinguishDifferentVersions() {
        val cache = chromahub.rhythm.app.features.local.data.repository.LyricsRepositoryDelegate
        val studio = cache.cacheFileName("Example", "Track", "1")
        assertTrue(studio != cache.cacheFileName("Example", "Track", "2"))
        assertEquals(studio, cache.cacheFileName("Example", "Edited title", "1"))
        assertTrue(chromahub.rhythm.app.features.local.data.repository.plausibleLyricsDuration(180_000L, 182_000L))
        assertFalse(chromahub.rhythm.app.features.local.data.repository.plausibleLyricsDuration(180_000L, 210_000L))
    }

    @Test
    fun sharedTimelineUsesTheSameInstrumentalGapForThePageAndTicker() {
        val lines = listOf(
            OxytocinLyricEntry(1000L, "First", endTimeMs = 2000L),
            OxytocinLyricEntry(8000L, "Again", endTimeMs = 9000L),
        )
        val frame = OxytocinLyricsTimeline(lines).at(3000L)
        assertEquals(2000L, frame.interlude?.startMs)
        assertEquals(LyricsLineState.PAST, frame.look(0, false).state)
        assertEquals(TickerSlot(TickerSlot.GAP, 0), tickerSlot(lines, 3000L))
    }

    @Test
    fun mixedTtmlRetainsLineTimingThroughRepositoryJson() {
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
              <p begin="00:02.000" end="00:04.000">Line timed only</p>
              <p begin="00:05.000" end="00:07.000"><span begin="00:05.000" end="00:05.700">Now</span>
                <span begin="00:05.700" end="00:07.000">sing</span></p>
            </div></body></tt>
        """.trimIndent()
        val structured = chromahub.rhythm.app.util.RhythmLyricsParser.parseTtmlLyrics(ttml)
        val direct = OxytocinLyricsBridge.parseRaw(null, ttml, null)
        val cached = OxytocinLyricsBridge.parseRaw(com.google.gson.Gson().toJson(structured), null, null)
        assertEquals(direct, cached)
        assertNull(cached.lines.first().words)
        assertEquals(listOf("Now", "sing"), cached.lines.last().words?.map { it.text })
    }

    @Test
    fun preservesExplicitEndAndFindsActiveVoicesAcrossEndedLines() {
        val json = """
            [
              {"timestamp":1000,"endtime":5500,"voiceTag":"v1","text":[{"text":"Lead","timestamp":1000,"endtime":5500}]},
              {"timestamp":2000,"endtime":2500,"voiceTag":"v2","text":[{"text":"Short","timestamp":2000,"endtime":2500}]},
              {"timestamp":3500,"endtime":10000,"voiceTag":"v2","text":[{"text":"Again","timestamp":3500,"endtime":4500}]}
            ]
        """.trimIndent()
        val lines = OxytocinLyricsBridge.parseRaw(json, null, null).lines
        val timeline = OxytocinLyricsTimeline(lines)
        val frame = timeline.at(3600)
        assertEquals(10_000L, lineEndMs(lines, 2))
        assertEquals(0, frame.anchor)
        assertEquals(setOf(0, 2), frame.active)
        assertEquals(LyricsLineState.PAST, frame.look(1, false).state)
        assertEquals(2, timeline.at(6000).current)
        assertEquals(TickerSlot(TickerSlot.END, 2), tickerSlot(lines, 10_000L))
    }

    @Test
    fun karaokeKeepsSharedTimestampsAcrossWrappedText() {
        val ranges = karaokeTimedRanges(
            "High\nup we go",
            listOf(
                OxytocinWordTimestamp("High up", 1.0, 1.8),
                OxytocinWordTimestamp("we", 1.0, 2.0),
                OxytocinWordTimestamp("go", 2.0, 2.4),
            ),
        )
        assertEquals(2, ranges.size)
        assertEquals(0, ranges[0].start)
        assertEquals(10, ranges[0].end)
        assertEquals(2.0, ranges[0].endTime, 0.0)
        assertEquals(11, ranges[1].start)
    }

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

    @Test
    fun overlappingVoicesAndExplicitBackingKeepTheirTiming() {
        val json = """
            [
              {"text":[{"text":"Lead","timestamp":1000,"endtime":3600}],"timestamp":1000,"endtime":3600,"voiceTag":"v1"},
              {"text":[{"text":"Echo","timestamp":1050,"endtime":1900}],"timestamp":1050,"endtime":1900,"background":true},
              {"text":[{"text":"Answer","timestamp":2000,"endtime":3000}],"timestamp":2000,"endtime":3000,"voiceTag":"v2"}
            ]
        """.trimIndent()
        val lines = OxytocinLyricsBridge.parseRaw(json, null, null).lines
        assertEquals(listOf("Lead", "Answer"), lines.map { it.text })
        assertEquals("Echo", lines.first().backing.single().text)
        assertNull(lines.first().translation)
        assertEquals(3600L, lineEndMs(lines, 0))
        assertEquals(3600L, lyricsEndMs(lines))
        assertEquals(0, lyricAnchorIndex(lines, 3200L))
    }

    @Test
    fun parsesLineTimedTtmlAndKeepsSinglePlainLinesUnsynced() {
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
              <p begin="00:02.000" end="00:04.000">One line</p>
            </div></body></tt>
        """.trimIndent()
        val ttmlLyrics = OxytocinLyricsBridge.parseRaw(null, ttml, null)
        val line = ttmlLyrics.lines.single()
        assertFalse(ttmlLyrics.unsynced)
        assertEquals("One line", line.text)
        assertNull(line.words)
        assertEquals(2000L, line.time)
        assertEquals(4000L, lineEndMs(ttmlLyrics.lines, 0))
        assertTrue(OxytocinLyricsBridge.parseRaw(null, null, "One line").unsynced)
    }

    @Test
    fun keepsBothPartsOfATokenThatCrossesBackingVocalBrackets() {
        val token = OxytocinWordTimestamp("you(oh)", 1.0, 1.5)
        val parts = splitBackingVocal(token.text, listOf(token))
        assertEquals(listOf(token.copy(text = "you")), parts.leadWords)
        assertEquals(listOf(token.copy(text = "oh")), parts.backingWords)
    }

    @Test
    fun lyricSeekAppliesOffsetOnceAndHoldsAgainstStalePlayerPosition() {
        var now = 100L
        var playerPosition = 1000L
        val clock = OxytocinPlaybackClock(
            readPositionMs = { playerPosition },
            readIsPlaying = { false },
            offsetMs = { 300L },
            nowMs = { now },
        )
        assertEquals(1300L, clock())
        assertEquals(4700L, clock.snapToLyricTime(5000L))
        now += 250
        assertEquals(5000L, clock())
        playerPosition = 4700L
        now += 100
        assertEquals(5000L, clock())

        clock.reset()
        playerPosition = 0L
        assertEquals(300L, clock())
    }
}
