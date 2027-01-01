package chromahub.rhythm.app.shared.presentation.components.lyrics

import chromahub.rhythm.app.util.lyrics.MochyEmbeddedLyrics
import chromahub.rhythm.app.util.lyrics.MochyEmbeddedLyricsParser
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class MochyEmbeddedPlaybackTest {
    @Test
    fun readsRawEmbeddedTagAndUsesMochyWordAndSyllableTimes() {
        val raw = "[00:01.000]{agent:v1}<00:01.000>Se<00:01.350>cond <00:01.850>line<00:02.000>\n" +
            "[00:04.000]{agent:v2}<00:04.000>Then <00:04.500>rest"
        val contents = vorbisTag("LYRICS=Unstamped copy", "SYNCEDLYRICS=$raw")
        val extracted = MochyEmbeddedLyrics.find(object : MochyEmbeddedLyrics.Source {
            override val size: Long = contents.size.toLong()
            override fun read(position: Long, length: Int): ByteArray {
                val start = position.toInt().coerceIn(0, contents.size)
                return contents.copyOfRange(start, (start + length).coerceAtMost(contents.size))
            }
        })
        assertEquals(raw, extracted)
        val data = requireNotNull(MochyEmbeddedLyricsParser.toLyricsData(requireNotNull(extracted)))
        assertEquals(extracted, data.embeddedRawLyrics)
        val parsed = OxytocinLyricsBridge.parseCached(data)
        assertTrue(parsed.mochyTiming)
        assertFalse(parsed.unsynced)
        assertEquals(listOf("v1", "v2"), parsed.lines.map { it.agent })
        val first = parsed.lines.first()
        assertEquals("Second line", first.text)
        assertEquals(listOf("Second", "line"), first.words?.map { it.text })
        assertEquals(listOf(1.0, 1.35, 1.85), first.syllables?.map { it.startTime })
        assertEquals(4.0, first.words?.last()?.endTime)
    }

    @Test
    fun usesMochyPreparationOverlapGapAndOutroForEmbeddedPlayback() {
        fun line(start: Long, end: Double) =
            OxytocinLyricEntry(start, "Voice", words = listOf(OxytocinWordTimestamp("Voice", start / 1000.0, end)))
        val lines = listOf(line(1000, 2.2), line(2000, 3.0), line(9000, 10.0))
        val path = OxytocinLyricsTimeline(lines, useMochyTiming = true)
        assertEquals(-1, path.at(700).current)
        assertEquals(0, path.at(701).current)
        assertEquals(1, path.at(1701).current)
        assertEquals(0, path.at(1701).anchor)
        assertEquals(1, path.at(2250).anchor)
        assertEquals(TickerSlot.LINE, tickerSlot(lines, path.at(3000), unsynced = false).kind)
        assertEquals(TickerSlot.GAP, tickerSlot(lines, path.at(4000), unsynced = false).kind)
        assertEquals(1, path.at(8699).interlude?.afterIndex)
        assertNull(path.at(8700).interlude)
        assertEquals(TickerSlot.GAP, tickerSlot(lines, path.at(8700), unsynced = false).kind)
        assertEquals(3_000L, path.tickerLineEnd(1))
        assertEquals(2, path.at(8701).current)
        assertEquals(3, path.at(10_000).current)
        assertEquals(0, OxytocinLyricsTimeline(lines).at(1701).current)
    }

    @Test
    fun embeddedPlainLyricsRemainUntimedAndStructuredSourcesKeepTheirParser() {
        val plain = requireNotNull(MochyEmbeddedLyricsParser.toLyricsData("One\nTwo"))
        assertNull(plain.syncedLyrics)
        assertTrue(OxytocinLyricsBridge.parseCached(plain).unsynced)
        assertNull(MochyEmbeddedLyricsParser.toLyricsData("<tt><body><p>One</p></body></tt>"))
    }

    @Test
    fun mochyClockFollowsPlayerSpeedAndWaitsForTheActualSeek() {
        var now = 10_000L
        var actual = 1_000L
        var playing = true
        val clock = OxytocinPlaybackClock(
            readPositionMs = { actual },
            readIsPlaying = { playing },
            readSpeed = { 1.5f },
            offsetMs = { -50L },
            useMochyTiming = true,
            nowMs = { now },
        )
        assertEquals(950L, clock())
        now += 20L
        assertEquals(980L, clock())
        assertEquals(3_050L, clock.snapToLyricTime(3_000L))
        assertEquals(980L, clock())

        actual = 3_050L
        clock.syncToTransport(actual)
        assertEquals(3_000L, clock())
        now += 20L
        assertEquals(3_030L, clock())

        now += 201L
        actual = 3_085L
        playing = false
        assertEquals(3_035L, clock())
        now += 16L
        assertEquals(3_035L, clock())
    }

    @Test
    fun embeddedTimelineSchedulesTheExactLeadInOverlapAndGapBoundaries() {
        fun line(startMs: Long, endSeconds: Double) =
            OxytocinLyricEntry(startMs, "Cue", words = listOf(OxytocinWordTimestamp("Cue", startMs / 1000.0, endSeconds)))

        val timeline = OxytocinLyricsTimeline(
            listOf(line(1000L, 2.2), line(2000L, 3.0), line(9000L, 10.0)),
            useMochyTiming = true,
        )
        assertEquals(701L, timeline.nextBoundaryAfter(700L))
        assertEquals(1701L, timeline.nextBoundaryAfter(701L))
        assertEquals(2200L, timeline.nextBoundaryAfter(1701L))
        assertEquals(0, timeline.at(2199L).anchor)
        assertEquals(1, timeline.at(2200L).anchor)
        assertEquals(3000L, timeline.nextBoundaryAfter(2200L))
        assertEquals(3001L, timeline.nextBoundaryAfter(3000L))
        assertEquals(8700L, timeline.nextBoundaryAfter(3001L))
        assertEquals(8701L, timeline.nextBoundaryAfter(8700L))
        assertEquals(10_000L, timeline.nextBoundaryAfter(8701L))
        assertNull(timeline.nextBoundaryAfter(10_000L))
    }

    @Test
    fun scrollConsumesASeekOnlyOnceAcrossSubsequentRowUpdates() {
        val scroll = LyricsScrollSeekState(initialRevision = 3L)
        assertFalse(scroll.consume(3L))
        assertTrue(scroll.consume(4L))
        assertFalse(scroll.consume(4L))
        assertFalse(scroll.consume(3L))
        assertTrue(scroll.consume(6L))
        assertFalse(scroll.consume(6L))
    }

    private fun vorbisTag(vararg comments: String): ByteArray {
        val encoded = comments.map { it.encodeToByteArray() }
        val block = ByteBuffer.allocate(8 + encoded.sumOf { 4 + it.size }).order(ByteOrder.LITTLE_ENDIAN)
        block.putInt(0).putInt(encoded.size)
        encoded.forEach { block.putInt(it.size).put(it) }
        val n = block.capacity()
        return "fLaC".encodeToByteArray() +
            byteArrayOf(0x84.toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte()) + block.array()
    }
}
