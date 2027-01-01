package chromahub.rhythm.app.shared.presentation.components.lyrics

import chromahub.rhythm.app.util.LyricsParser
import chromahub.rhythm.app.util.SemanticLyrics
import org.kxml2.io.KXmlParser
import chromahub.rhythm.app.util.parseTtml
import org.junit.Assert.*
import org.junit.Test

class LyricsPlaybackRegressionTest {
    @Test
    fun appleClocksAgreeAndMissingParagraphBoundsComeFromItsSpans() {
        for ((a, b, c) in listOf(
            Triple("12s", "13s", "14s"),
            Triple("00:12.000", "00:13.000", "00:14.000"),
            Triple("00:00:12.000", "00:00:13.000", "00:00:14.000"),
        )) {
            val xml = """<tt xmlns="http://www.w3.org/ns/ttml"
              xmlns:itunes="http://itunes.apple.com/lyric-ttml-extensions" itunes:timing="Word">
              <body><div><p begin="1s" end="2s">First</p>
              <p><span begin="$a" end="$b">One</span><br/><span begin="$b" end="$c">Two</span></p>
              <p begin="$a" end="$c"><span begin="$a" end="$b">One</span> <span begin="$b" end="$c">Two</span></p>
              </div></body></tt>"""
            val lines = (parseTtml(null, xml, ::KXmlParser) as SemanticLyrics.SyncedLyrics).text
            assertEquals(3, lines.size)
            assertNull(lines[0].words)
            for (line in lines.drop(1)) {
                assertEquals("One Two", line.text)
                assertEquals(12000L, line.start.toLong())
                assertEquals(listOf(12000L, 13000L), line.words?.map { it.begin.toLong() })
            }
        }
    }

    @Test
    fun keepsDuetAndDropsInvalidOffsetWithoutLosingCues() {
        val raw = "[offset:invalid]\n[00:01.0]v1: <00:01.0>One<00:02.0>\n" +
            "[00:01.0]v2: <00:01.0>Two<00:03.0>"
        assertTrue(LyricsParser.hasWordTimestamps(raw))
        val parsed = OxytocinLyricsBridge.parseRaw(null, raw, null)
        assertFalse(parsed.unsynced)
        assertEquals(listOf("One", "Two"), parsed.lines.map { it.text })
        assertEquals(2, OxytocinLyricsTimeline(parsed.lines).at(1250L).active.size)
    }

    @Test
    fun timedBlankEndsPreviousLineAndMixedTailFinishes() {
        val all = OxytocinLyricsBridge.parseRaw(null, "[00:01.000]One\n[00:02.000]\n[00:08.000]Two", null)
        assertTrue(OxytocinLyricsTimeline(all.lines).at(5000L).active.isEmpty())
        val mixed = OxytocinLyricsBridge.parseRaw(null,
            "[00:01.000]<00:01.000>First <00:01.500>second<00:02.000>\n[00:03.000]Last example", null)
        assertNull(mixed.lines.last().words)
        assertTrue(OxytocinLyricsTimeline(mixed.lines).at(60_000L).active.isEmpty())
    }

    @Test
    fun truePrimaryNeverLeadsSinging() {
        for (spacing in listOf(250L, 500L, 1000L, 2000L)) {
            val lines = List(12) { OxytocinLyricEntry(1000L + it * spacing, "Line $it") }
            val timeline = OxytocinLyricsTimeline(lines)
            val samples = (1000L until 1000L + spacing * 11 step 66L) +
                lines.flatMap { listOf(it.time - 1, it.time, it.time + spacing - 1) }.filter { it >= 1000L }
            for (time in samples) {
                val active = ((time - 1000L) / spacing).toInt()
                assertEquals(active, timeline.at(time).anchor)
                assertTrue(timeline.at(time).prepared >= active)
                assertEquals(setOf(active), timeline.at(time).active)
                assertEquals(TickerSlot(TickerSlot.LINE, active), tickerSlot(lines, time))
            }
        }
    }

    @Test
    fun keepsLastWordStartWhenTtmlHasOnlyBegins() {
        val xml = """<tt xmlns="http://www.w3.org/ns/ttml"
          xmlns:itunes="http://itunes.apple.com/lyric-ttml-extensions" itunes:timing="Word">
          <body><div><p begin="12s"><span begin="12s">Blue </span><span begin="13s">sky</span></p>
          </div></body></tt>"""
        val line = OxytocinLyricsBridge.parseRaw(null, xml, null).lines.single()
        assertEquals(listOf(12.0, 13.0), line.words?.map { it.startTime })
        assertTrue(lineEndMs(listOf(line), 0) > 13_000L)
    }

    @Test
    fun keepsExactMillisecondBoundariesInLrc() {
        val parsed = LyricsParser.parseEnhancedLRC("[00:01.001]<00:01.001>One <00:01.05>two<00:01.9>")
        val line = parsed.single()
        assertEquals(1001L, line.lineTimestamp)
        assertEquals(listOf(1001L, 1050L), line.words.map { it.timestamp })
    }

    @Test
    fun clockFollowsTransportAndFreezesThroughBufferingAndPausedSeeks() {
        for (refresh in listOf(60, 120)) for (speed in listOf(0.75f, 1f, 1.5f, 2f)) {
            var now = 0L
            var position = 1000L
            var advancing = true
            val clock = OxytocinPlaybackClock(
                readPositionMs = { position },
                readIsPlaying = { advancing },
                readSpeed = { speed },
                nowMs = { now },
            )
            for (frame in 0..refresh * 2) {
                now = frame * 1000L / refresh
                position = 1000L + (now * speed).toLong()
                assertTrue(kotlin.math.abs(clock() - position) <= 16L)
            }

            advancing = false
            repeat(refresh * 2) {
                now += 1000L / refresh
                assertEquals(position, clock())
            }
            for (target in listOf(12_000L, 1500L)) {
                clock.snapTo(target)
                now += 64L
                assertEquals(target, clock())
                position = target
                now += 32L
                assertEquals(target, clock())
            }

            advancing = true
            repeat(refresh * 2) {
                now += 1000L / refresh
                assertTrue(clock() - position <= 80L * speed)
            }
        }
    }

    @Test
    fun backingVocalCanStayActiveWithoutHoldingScrollOrTickerOnItsRow() {
        val first = OxytocinLyricEntry(
            time = 1000L,
            text = "First",
            words = listOf(OxytocinWordTimestamp("First", 1.0, 1.75)),
            endTimeMs = 1750L,
            backing = listOf(OxytocinLyricEntry(
                time = 1675L,
                text = "Echo",
                isBackground = true,
                endTimeMs = 4000L,
            )),
        )
        val second = OxytocinLyricEntry(2000L, "Second", endTimeMs = 3500L)
        val lines = listOf(first, second)
        val timeline = OxytocinLyricsTimeline(lines)

        assertEquals(0, timeline.at(1999).anchor)
        val frame = timeline.at(2400)
        assertEquals(setOf(0, 1), frame.active)
        assertEquals(1, frame.anchor)
        assertEquals(1, frame.primary)
        assertEquals(LyricsLineState.ACTIVE, frame.look(0, false).state)
        assertEquals(TickerSlot(TickerSlot.LINE, 1), tickerSlot(lines, 2400))
    }

    @Test
    fun delayedSeekConfirmationUsesCurrentTransportPosition() {
        var now = 5000L
        var actual = 2000L
        val clock = OxytocinPlaybackClock(
            readPositionMs = { actual },
            readIsPlaying = { true },
            offsetMs = { 200L },
            nowMs = { now },
        )
        clock.snapTo(10_000L)
        assertEquals(10_200L, clock())

        // The media player was already 350 ms beyond the seek target when its
        // position event reached the lyrics UI.
        now += 350
        actual = 10_350L
        clock.syncToTransport(10_000L)
        assertEquals(10_550L, clock())

        actual += 125
        now += 125
        assertEquals(10_675L, clock())
    }

}
