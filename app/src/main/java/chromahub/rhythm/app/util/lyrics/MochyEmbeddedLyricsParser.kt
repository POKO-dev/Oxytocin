/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from Mochy Music by realidkroo and contributors.
 * https://github.com/realidkroo/Mochy-Music/tree/7e1d6c9e6de81d745830981c0d85fb1330230d2f
 */

package chromahub.rhythm.app.util.lyrics

import chromahub.rhythm.app.shared.data.model.LyricsData
import chromahub.rhythm.app.util.RhythmLyricsParser

internal data class MochyWordCue(val text: String, val startTime: Double, val endTime: Double)

internal data class MochyLyricLine(
    val time: Long,
    val text: String,
    val words: List<MochyWordCue>? = null,
    val agent: String? = null,
    val isBackground: Boolean = false,
    val syllables: List<MochyWordCue>? = null,
) : Comparable<MochyLyricLine> {
    override fun compareTo(other: MochyLyricLine): Int = time.compareTo(other.time)
}

/** Mochy's LRC and rich-sync parser without player, provider or reading dependencies. */
internal object MochyEmbeddedLyricsParser {
    fun toLyricsData(raw: String): LyricsData? {
        val body = raw.trim().trimStart('\uFEFF')
        if (body.isEmpty() || RhythmLyricsParser.isTtmlContent(body) || body.startsWith("{") ||
            (body.startsWith("[{") || body.startsWith("[\n{"))) return null
        val lines = parseLyrics(raw)
        if (lines.isEmpty() && LRC_TIME_TAG_REGEX.containsMatchIn(body)) return null
        val timed = lines.isNotEmpty() && !isUnsynced(lines)
        val display = lines.ifEmpty { parsePlainLyrics(raw) }
        if (display.isEmpty()) return null
        return LyricsData(
            plainLyrics = display.joinToString("\n") { it.text },
            syncedLyrics = raw.takeIf { timed },
            source = MochyEmbeddedLyrics.Provider,
            embeddedRawLyrics = raw,
        )
    }

    val LINE_REGEX = "((\\[\\d\\d:\\d\\d\\.\\d{2,3}\\] ?)+)(.+)".toRegex()
    val TIME_REGEX = "\\[(\\d\\d):(\\d\\d)\\.(\\d{2,3})\\]".toRegex()

    private val RICH_SYNC_LINE_REGEX = "\\[(\\d{1,2}):(\\d{2})\\.(\\d{2,3})\\](.+)".toRegex()
    private val RICH_SYNC_WORD_REGEX = "<(\\d{1,2}):(\\d{2})\\.(\\d{2,3})>\\s*([^<]+)".toRegex()
    private val RICH_SYNC_TAG_REGEX = "<\\d{1,2}:\\d{2}\\.\\d{2,3}>".toRegex()

    private val AGENT_REGEX = "\\{agent:([^}]+)\\}".toRegex()
    private val BACKGROUND_REGEX = "^\\{bg\\}".toRegex()


    private val HEX_ENTITY_REGEX = "&#x([0-9a-fA-F]+);".toRegex()
    private val DEC_ENTITY_REGEX = "&#(\\d+);".toRegex()

    private fun decodeHtmlEntities(text: String): String =
        text
            .replace(HEX_ENTITY_REGEX) { match ->
                match.groupValues[1].toIntOrNull(16)
                    ?.takeIf { it in 0..0x10FFFF }
                    ?.let { String(Character.toChars(it)) }
                    ?: match.value
            }
            .replace(DEC_ENTITY_REGEX) { match ->
                match.groupValues[1].toIntOrNull()
                    ?.takeIf { it in 0..0x10FFFF }
                    ?.let { String(Character.toChars(it)) }
                    ?: match.value
            }
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")


    fun parseLyrics(lyrics: String): List<MochyLyricLine> {

        val unescapedLyrics = lyrics
            .trim()
            .removePrefix("\"")
            .removeSuffix("\"")
            .replace("\\\\", "\\")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")

        val decodedLyrics = decodeHtmlEntities(unescapedLyrics)

        val lines = decodedLyrics.lines()
            .filter { it.isNotBlank() && !it.trim().startsWith("[offset:") }

        val isRichSync = lines.any { line ->
            RICH_SYNC_LINE_REGEX.matches(line.trim()) &&
            RICH_SYNC_WORD_REGEX.containsMatchIn(line)
        }

        val parsed = if (isRichSync) {
            parseRichSyncLyrics(lines)
        } else {
            parseStandardLyrics(lines)
        }
        return fixWordSpacing(parsed)
    }


    // repairs the two ways word timings and text come apart, syllables timed as words get merged and a source that dropped all spaces gets them rebuilt from the timed pieces, never for chinese, japanese or thai
    private fun fixWordSpacing(entries: List<MochyLyricLine>): List<MochyLyricLine> {
        if (entries.none { (it.words?.size ?: 0) > 1 }) return entries
        val spacesDropped = spacesDropped(entries)
        return entries.map { entry ->
            val words = entry.words?.takeIf { it.size > 1 } ?: return@map entry
            val text = if (spacesDropped && isGluedLine(entry.text, words)) spacedText(words) else entry.text
            val merged = mergeWordPieces(text, words)
            if (text == entry.text && merged == words) {
                entry
            } else {
                entry.copy(text = text, words = merged, syllables = words.takeIf { it.size != merged.size })
            }
        }
    }

    /** Scripts written without spaces between words: their timed pieces are never merged. */
    private val UnspacedScripts = setOf(Script.HAN, Script.KANA, Script.THAI)

    /** Two or more timed pieces on a line in a spaced script with no space anywhere in it. */
    private fun isGluedLine(text: String, words: List<MochyWordCue>): Boolean =
        words.count { it.text.isNotBlank() } >= 2 &&
            text.none(Char::isWhitespace) &&
            dominantScript(text).let { it !in UnspacedScripts && it != Script.UNKNOWN }

    // whether the source left out the spaces between words, needs at least three multi piece lines in a spaced script and most of them with no space at all
    private fun spacesDropped(entries: List<MochyLyricLine>): Boolean {
        val lines = entries.filter { entry ->
            val words = entry.words ?: return@filter false
            words.count { it.text.isNotBlank() } >= 2 &&
                dominantScript(entry.text).let { it !in UnspacedScripts && it != Script.UNKNOWN }
        }
        if (lines.size < 3) return false
        val glued = lines.filter { it.text.none(Char::isWhitespace) }
        if (glued.size * 5 < lines.size * 4) return false
        val pieces = glued.sumOf { line -> line.words!!.count { it.text.isNotBlank() } }
        return pieces >= glued.size * 3
    }

    private const val NoSpaceBefore = ",.!?;:)]}…"
    private const val NoSpaceAfter = "([{"
    private val ContractionPiece = Regex("^['’](s|t|re|ll|m|ve|d)$", RegexOption.IGNORE_CASE)

    /** Timed words as a line of text: a space between each, but not before punctuation. */
    private fun spacedText(words: List<MochyWordCue>): String = buildString {
        words.map { it.text.trim() }.filter { it.isNotEmpty() }.forEach { piece ->
            val attached = piece.first() in NoSpaceBefore || ContractionPiece.matches(piece)
            if (isNotEmpty() && !attached && last() !in NoSpaceAfter) append(' ')
            append(piece)
        }
    }

    // the pieces as whole words of the text, pieces with nothing between them become one word timed first start to last end, blank pieces drop out
    private fun mergeWordPieces(text: String, words: List<MochyWordCue>): List<MochyWordCue> {
        val pieces = words.filter { it.text.isNotBlank() }
        val ranges = wordCharRanges(text, pieces)
        val merged = ArrayList<MochyWordCue>(pieces.size)
        var lastEnd = -1
        pieces.forEachIndexed { index, piece ->
            val range = ranges[index]
            val previous = merged.lastOrNull()
            val glued = !range.isEmpty() && range.first == lastEnd &&
                scriptOf(text[lastEnd - 1]) !in UnspacedScripts &&
                scriptOf(text[range.first]) !in UnspacedScripts
            if (previous != null && glued) {
                merged[merged.lastIndex] = MochyWordCue(
                    text = previous.text + piece.text.trim(),
                    startTime = previous.startTime,
                    endTime = maxOf(previous.endTime, piece.endTime),
                )
            } else {
                merged += MochyWordCue(piece.text.trim(), piece.startTime, piece.endTime)
            }
            lastEnd = if (range.isEmpty()) -1 else range.last + 1
        }
        return merged
    }

    private fun parseRichSyncLyrics(lines: List<String>): List<MochyLyricLine> {
        val result = mutableListOf<MochyLyricLine>()

        lines.forEachIndexed { index, line ->
            val matchResult = RICH_SYNC_LINE_REGEX.matchEntire(line.trim())
            if (matchResult != null) {
                val minutes = matchResult.groupValues[1].toLongOrNull() ?: 0L
                val seconds = matchResult.groupValues[2].toLongOrNull() ?: 0L
                val centiseconds = matchResult.groupValues[3].toLongOrNull() ?: 0L

                val millisPart = if (matchResult.groupValues[3].length == 3) centiseconds else centiseconds * 10
                val lineTimeMs = minutes * 60_000L + seconds * 1_000L + millisPart

                var content = matchResult.groupValues[4].trimStart()

                val agentMatch = AGENT_REGEX.find(content)
                val agent = agentMatch?.groupValues?.get(1)
                if (agentMatch != null) {
                    content = content.replaceFirst(AGENT_REGEX, "")
                }

                val isBackground = BACKGROUND_REGEX.containsMatchIn(content)
                if (isBackground) {
                    content = content.replaceFirst(BACKGROUND_REGEX, "")
                }

                val wordTimings = parseRichSyncWords(content, index, lines)

                // strip the word tags and nothing else, the old pattern ate the whitespace after each tag and the line read iloveyou
                val plainText = repairRichSyncPlainText(
                    content.replace(RICH_SYNC_TAG_REGEX, "").trim()
                )

                if (plainText.isNotBlank()) {
                    result.add(MochyLyricLine(lineTimeMs, plainText, wordTimings, agent = agent, isBackground = isBackground))
                }
            }
        }

        return result.sorted()
    }

    // undoes the old syllable split cache format and otherwise only normalises whitespace, it needs the line to realy look syllable split or one stray double space turned i love you baby into iloveyou baby
    internal fun repairRichSyncPlainText(text: String): String {
        val compacted = text.replace(Regex("[\\t\\u00A0]+"), " ").trim()
        if (compacted.isBlank()) return compacted
        if (!Regex(" {2,}").containsMatchIn(compacted)) {
            return compacted.replace(Regex(" +"), " ")
        }

        val groups = compacted.split(Regex(" {2,}")).filter { it.isNotBlank() }
        val multiPiece = groups.count { it.trim().contains(' ') }
        if (multiPiece * 2 <= groups.size) {
            return compacted.replace(Regex(" +"), " ")
        }

        return groups
            .joinToString(" ") { wordGroup ->
                val parts = wordGroup.trim().split(Regex(" +")).filter { it.isNotBlank() }
                if (parts.size > 1 && parts.all { part -> part.length <= 4 && part.any(Char::isLetter) }) {
                    parts.joinToString("")
                } else {
                    wordGroup.trim().replace(Regex(" +"), " ")
                }
            }
    }

    private fun parseRichSyncWords(content: String, currentIndex: Int, allLines: List<String>): List<MochyWordCue>? {
        val wordMatches = RICH_SYNC_WORD_REGEX.findAll(content).toList()

        if (wordMatches.isEmpty()) return null

        val wordTimings = mutableListOf<MochyWordCue>()

        wordMatches.forEachIndexed { index, match ->
            val minutes = match.groupValues[1].toLongOrNull() ?: 0L
            val seconds = match.groupValues[2].toLongOrNull() ?: 0L
            val fraction = match.groupValues[3].toLongOrNull() ?: 0L

            val fractionPart = if (match.groupValues[3].length == 3) fraction / 1000.0 else fraction / 100.0
            val startTimeSeconds = minutes * 60.0 + seconds + fractionPart

            val wordText = match.groupValues[4].trim()

            val endTimeSeconds = if (index < wordMatches.size - 1) {
                val nextMatch = wordMatches[index + 1]
                val nextMinutes = nextMatch.groupValues[1].toLongOrNull() ?: 0L
                val nextSeconds = nextMatch.groupValues[2].toLongOrNull() ?: 0L
                val nextFraction = nextMatch.groupValues[3].toLongOrNull() ?: 0L
                val nextFractionPart = if (nextMatch.groupValues[3].length == 3) nextFraction / 1000.0 else nextFraction / 100.0
                nextMinutes * 60.0 + nextSeconds + nextFractionPart
            } else {

                val nextLineTime = getNextLineStartTime(currentIndex, allLines)
                nextLineTime ?: (startTimeSeconds + 0.5)
            }

            if (wordText.isNotBlank()) {
                wordTimings.add(MochyWordCue(wordText, startTimeSeconds, endTimeSeconds))
            }
        }

        return if (wordTimings.isNotEmpty()) wordTimings else null
    }

    private fun getNextLineStartTime(currentIndex: Int, allLines: List<String>): Double? {
        if (currentIndex + 1 >= allLines.size) return null

        val nextLine = allLines[currentIndex + 1].trim()
        val matchResult = RICH_SYNC_LINE_REGEX.matchEntire(nextLine) ?: return null

        val minutes = matchResult.groupValues[1].toLongOrNull() ?: return null
        val seconds = matchResult.groupValues[2].toLongOrNull() ?: return null
        val fraction = matchResult.groupValues[3].toLongOrNull() ?: 0L

        val fractionPart = if (matchResult.groupValues[3].length == 3) fraction / 1000.0 else fraction / 100.0
        return minutes * 60.0 + seconds + fractionPart
    }

    private fun parseStandardLyrics(lines: List<String>): List<MochyLyricLine> {
        val result = mutableListOf<MochyLyricLine>()

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (!line.trim().startsWith("<") || !line.trim().endsWith(">")) {
                val entries = parseLine(line, null)
                if (entries != null) {
                    val wordTimestamps = if (i + 1 < lines.size) {
                        val nextLine = lines[i + 1]
                        if (nextLine.trim().startsWith("<") && nextLine.trim().endsWith(">")) {
                            parseMochyWordCues(nextLine.trim().removeSurrounding("<", ">"))
                        } else null
                    } else null

                    if (wordTimestamps != null) {
                        result.addAll(entries.map { entry ->
                            MochyLyricLine(entry.time, entry.text, wordTimestamps, agent = entry.agent, isBackground = entry.isBackground)
                        })
                    } else {
                        result.addAll(entries)
                    }
                }
            }
            i++
        }
        return result.sorted()
    }

    private fun parseMochyWordCues(data: String): List<MochyWordCue>? {
        if (data.isBlank()) return null
        return try {
            data.split("|").mapNotNull { wordData ->
                val parts = wordData.split(":")
                if (parts.size == 3) {
                    MochyWordCue(
                        text = parts[0],
                        startTime = parts[1].toDouble(),
                        endTime = parts[2].toDouble()
                    )
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseLine(line: String, words: List<MochyWordCue>? = null): List<MochyLyricLine>? {
        if (line.isEmpty()) {
            return null
        }
        val matchResult = LINE_REGEX.matchEntire(line.trim()) ?: return null
        val times = matchResult.groupValues[1]
        var text = matchResult.groupValues[3]
        val timeMatchResults = TIME_REGEX.findAll(times)

        val agentMatch = AGENT_REGEX.find(text)
        val agent = agentMatch?.groupValues?.get(1)
        if (agentMatch != null) {
            text = text.replaceFirst(AGENT_REGEX, "")
        }

        val isBackground = BACKGROUND_REGEX.containsMatchIn(text)
        if (isBackground) {
            text = text.replaceFirst(BACKGROUND_REGEX, "")
        }

        return timeMatchResults
            .map { timeMatchResult ->
                val min = timeMatchResult.groupValues[1].toLong()
                val sec = timeMatchResult.groupValues[2].toLong()
                val milString = timeMatchResult.groupValues[3]
                var mil = milString.toLong()
                if (milString.length == 2) {
                    mil *= 10
                }
                val time = min * 60_000L + sec * 1_000L + mil
                MochyLyricLine(time, text, words, agent = agent, isBackground = isBackground)
            }.toList()
    }


    // whether parsed lines carry no usable timing, several lines on the same stamp, some providers send unsynced lyrics as lrc and played as synced the whole song went blurred
    fun isUnsynced(lines: List<MochyLyricLine>): Boolean {
        if (lines.size < 2) return false
        if (lines.any { !it.words.isNullOrEmpty() }) return false
        val first = lines.first().time
        return lines.all { it.time == first }
    }

    private val LRC_TIME_TAG_REGEX = "\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?\\]".toRegex()
    private val LRC_META_LINE_REGEX = "^\\[[a-zA-Z#]+:.*\\]$".toRegex()

    // plain lyrics with no timing, one entry per non blank line at time 0, for display only where the parser would drop every line
    fun parsePlainLyrics(lyrics: String): List<MochyLyricLine> =
        decodeHtmlEntities(lyrics.trim().replace("\\n", "\n").replace("\\r", "\r"))
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !LRC_META_LINE_REGEX.matches(it) }
            .map { it.replace(LRC_TIME_TAG_REGEX, "").replace(RICH_SYNC_TAG_REGEX, "").trim() }
            .filter { it.isNotEmpty() }
            .map { MochyLyricLine(0L, it) }


    enum class Script { LATIN, HAN, KANA, HANGUL, CYRILLIC, ARABIC, DEVANAGARI, THAI, GREEK, HEBREW, UNKNOWN }

    private fun scriptOf(ch: Char): Script? {
        if (!ch.isLetter()) return null
        return when (ch.code) {
            in 0x0041..0x024F -> Script.LATIN
            in 0x0370..0x03FF -> Script.GREEK
            in 0x0400..0x052F -> Script.CYRILLIC
            in 0x0590..0x05FF -> Script.HEBREW
            in 0x0600..0x06FF, in 0x0750..0x077F -> Script.ARABIC
            in 0x0900..0x097F -> Script.DEVANAGARI
            in 0x0E00..0x0E7F -> Script.THAI
            in 0x3040..0x30FF -> Script.KANA
            in 0xAC00..0xD7AF, in 0x1100..0x11FF -> Script.HANGUL
            in 0x3400..0x4DBF, in 0x4E00..0x9FFF, in 0xF900..0xFAFF -> Script.HAN
            else -> null
        }
    }

    // the script most of the text is written in, kana wins over han whenever any kana is there or a japanese song gets called chinese and sent to the pinyin romanizer
    fun dominantScript(text: String): Script {
        val counts = HashMap<Script, Int>()
        var total = 0
        for (ch in text) {
            val s = scriptOf(ch) ?: continue
            counts[s] = (counts[s] ?: 0) + 1
            total++
        }
        if (total == 0) return Script.UNKNOWN
        if ((counts[Script.KANA] ?: 0) > 0) return Script.KANA
        if ((counts[Script.HANGUL] ?: 0) * 4 >= total) return Script.HANGUL
        return counts.maxByOrNull { it.value }?.key ?: Script.UNKNOWN
    }


    fun wordCharRanges(text: String, words: List<MochyWordCue>): List<IntRange> {
        var searchFrom = 0
        return words.map { word ->
            val trimmed = word.text.trim()
            if (trimmed.isEmpty()) return@map IntRange.EMPTY
            val start = text.indexOf(trimmed, searchFrom)
            if (start < 0) return@map IntRange.EMPTY
            searchFrom = start + trimmed.length
            start until searchFrom
        }
    }

}
