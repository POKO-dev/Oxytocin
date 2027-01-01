/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Timing and row selection adapted from Mochy Music by realidkroo and contributors.
 * https://github.com/realidkroo/Mochy-Music/tree/7e1d6c9e6de81d745830981c0d85fb1330230d2f
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

/** Embedded lyrics use Mochy's lead-in, overlap and instrumental-gap rules together. */
internal class MochyEmbeddedLyricsTimeline(private val lines: List<OxytocinLyricEntry>) {
    private val ends = LongArray(lines.size) { index ->
        lines[index].words?.lastOrNull()?.let { (it.endTime * 1000).toLong() }
            ?: lines.getOrNull(index + 1)?.time
            ?: (lines[index].time + UNTIMED_LINE_DURATION_MS)
    }

    val rows: List<LyricRow> = buildList {
        val first = lines.firstOrNull()?.time ?: 0L
        if (first >= MIN_INTERLUDE_GAP_MS) add(LyricRow.Interlude(-1, 0L, first))
        for (index in lines.indices) {
            add(LyricRow.Line(index, lines[index]))
            val next = lines.getOrNull(index + 1)?.time ?: continue
            if (next - ends[index] >= MIN_INTERLUDE_GAP_MS) {
                add(LyricRow.Interlude(index, ends[index], next))
            }
        }
    }
    private val gaps = rows.filterIsInstance<LyricRow.Interlude>().associateBy { it.afterIndex }

    // These are the exact points where line selection, overlap, or a gap can change.
    val boundaries = buildSet {
        lines.forEach { add(it.time - LINE_LEAD_IN_MS + 1L) }
        ends.forEach { add(it) }
        gaps.values.forEach { gap ->
            add(gap.startMs)
            add(gap.startMs + 1L)
            add(gap.endMs - LINE_LEAD_IN_MS)
        }
    }.sorted()

    fun at(position: Long): OxytocinLyricFrame {
        val current = currentLine(position)
        var anchor = current
        if (anchor in 1 until lines.size) {
            while (anchor > 0) {
                val earlier = lines[anchor - 1].words?.lastOrNull() ?: break
                if ((earlier.endTime * 1000).toLong() <= position) break
                anchor--
            }
        }
        val gap = gaps[current]?.takeIf {
            position >= it.startMs && position + LINE_LEAD_IN_MS < it.endMs
        }
        val active = if (gap == null && current in lines.indices) (anchor..current).toSet() else emptySet()
        return OxytocinLyricFrame(
            current, anchor, active, gap, primary = current.takeIf { it in active },
            mochy = true, referenceTicker = tickerSlot(current, position),
        )
    }

    fun lineEnd(index: Int): Long = ends.getOrElse(index) { 0L }

    private fun tickerSlot(current: Int, position: Long): TickerSlot {
        if (lines.isEmpty()) return TickerSlot(TickerSlot.EMPTY, -1)
        if (current >= lines.size) return TickerSlot(TickerSlot.END, lines.lastIndex)
        if (current < 0) {
            return if (-1 in gaps) TickerSlot(TickerSlot.GAP, -1) else TickerSlot(TickerSlot.LINE, 0)
        }
        if (current in gaps && position > ends[current]) return TickerSlot(TickerSlot.GAP, current)
        return TickerSlot(TickerSlot.LINE, current)
    }

    private fun currentLine(position: Long): Int {
        if (ends.isEmpty()) return -1
        if (position >= ends.last()) return lines.size
        val lead = position + LINE_LEAD_IN_MS
        var low = 0
        var high = lines.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (lines[middle].time < lead) low = middle + 1 else high = middle
        }
        return low - 1
    }
}
