/*
 * SPDX-FileCopyrightText: 2025-2026 realidkroo (Mochy Music)
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Core lyrics models, parser bridge, frame-accurate playback clock, stagger springs,
 * steady bold wrapping, soft-light backdrop blending, AGSL shader plumbing, and
 * damage-boundary helpers adapted from Mochy Music for Oxytocin's HDR engine.
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.os.Build
import android.util.LruCache
import android.view.animation.AnimationUtils
import androidx.annotation.RequiresApi
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.Animatable as FloatAnimatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.data.model.LyricsData
import chromahub.rhythm.app.shared.presentation.infinity.HdrColorVectorConverter
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.util.EnhancedLyricLine
import chromahub.rhythm.app.util.EnhancedWord
import chromahub.rhythm.app.util.LyricsParser
import chromahub.rhythm.app.util.RhythmLyricsParser
import chromahub.rhythm.app.util.WordByWordLyricLine
import chromahub.rhythm.app.util.WordByWordLyricsPolicy
import chromahub.rhythm.app.util.WordByWordWord
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// =====================================================================
// Models & Timing Constants (Mochy Music exact semantics)
// =====================================================================

enum class LyricsLineState { ACTIVE, UPCOMING, PAST, DEFAULT }

enum class LyricsAlignment { START, CENTER, END }

internal const val MIN_INTERLUDE_GAP_MS = 4_000L
internal const val LONG_UNBOUNDED_GAP_MS = 9_000L
internal const val LINE_LEAD_IN_MS = 300L
internal const val UNTIMED_LINE_DURATION_MS = 5_000L
internal const val MAX_WORD_SWEEP_MS = 3_000L
internal const val LYRICS_RECENTER_DURATION_MS = 950
internal const val NO_INTERLUDE = Int.MIN_VALUE

internal val LyricsRecenterEasing = CubicBezierEasing(0.5f, 0.45f, 0f, 1f)
internal val LyricsSmoothRecenterEasing = CubicBezierEasing(0.42f, 0f, 0.16f, 1f)

@Immutable
data class OxytocinWordTimestamp(
    val text: String,
    val startTime: Double,
    val endTime: Double,
)

@Immutable
data class OxytocinLyricEntry(
    val time: Long,
    val text: String,
    val words: List<OxytocinWordTimestamp>? = null,
    val syllables: List<OxytocinWordTimestamp>? = null,
    val translation: String? = null,
    val romanization: String? = null,
    val agent: String? = null,
    val isBackground: Boolean = false,
    val backing: List<OxytocinLyricEntry> = emptyList(),
    val endTimeMs: Long? = null,
) : Comparable<OxytocinLyricEntry> {
    override fun compareTo(other: OxytocinLyricEntry): Int = time.compareTo(other.time)
}

@Immutable
data class OxytocinParsedLyrics(
    val lines: List<OxytocinLyricEntry>,
    val unsynced: Boolean,
    val mochyTiming: Boolean = false,
) {
    val isEmpty: Boolean get() = lines.isEmpty()

    companion object {
        val Empty = OxytocinParsedLyrics(emptyList(), unsynced = true)
    }
}

internal sealed interface LyricRow {
    val key: Long

    data class Line(val index: Int, val entry: OxytocinLyricEntry) : LyricRow {
        override val key: Long get() = index.toLong()
    }

    data class Interlude(val afterIndex: Int, val startMs: Long, val endMs: Long) : LyricRow {
        override val key: Long get() = -1_000_000L - afterIndex
    }
}

internal data class LineLook(val state: LyricsLineState, val blurStage: Int)

// =====================================================================
// Unified Cached Parser Bridge (JSON + Enhanced LRC + LRC + Plain)
// =====================================================================

internal data class OxytocinLyricsCacheKey(
    val wordByWord: String?,
    val synced: String?,
    val plain: String?,
    val embedded: String?,
)

internal object OxytocinLyricsBridge {
    private const val MAX_CACHE_ENTRIES = 12
    private val cache = object : LinkedHashMap<OxytocinLyricsCacheKey, OxytocinParsedLyrics>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<OxytocinLyricsCacheKey, OxytocinParsedLyrics>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private val RICH_SYNC_LINE_REGEX = "\\[(\\d{1,3}):(\\d{2})\\.(\\d{2,3})\\](.+)".toRegex()
    private val RICH_SYNC_WORD_REGEX = "<(\\d{1,3}):(\\d{2})\\.(\\d{2,3})>\\s*([^<]+)".toRegex()
    private val RICH_SYNC_TAG_REGEX = "<\\d{1,3}:\\d{2}\\.\\d{2,3}>".toRegex()
    private val LINE_REGEX = "((\\[\\d{1,3}:\\d{2}\\.\\d{2,3}\\] ?)+)(.+)".toRegex()
    private val TIME_REGEX = "\\[(\\d{1,3}):(\\d{2})\\.(\\d{2,3})\\]".toRegex()
    private val AGENT_REGEX = "\\{agent:([^}]+)\\}".toRegex()
    private val BACKGROUND_REGEX = "^\\{bg\\}".toRegex()
    private val LRC_TIME_TAG_REGEX = "\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]".toRegex()
    private val LRC_META_LINE_REGEX = "^\\[[a-zA-Z#]+:.*\\]$".toRegex()

    fun peekCached(lyrics: LyricsData?): OxytocinParsedLyrics? {
        if (lyrics == null || lyrics.isErrorMessage()) return OxytocinParsedLyrics.Empty
        val key = keyFor(lyrics)
        return synchronized(cache) { cache[key] }
    }

    fun parseCached(lyrics: LyricsData?): OxytocinParsedLyrics {
        if (lyrics == null || lyrics.isErrorMessage()) return OxytocinParsedLyrics.Empty
        val key = keyFor(lyrics)
        synchronized(cache) { cache[key] }?.let { return it }
        val parsed = key.embedded?.let(::parseMochyEmbedded)
            ?: parseRaw(key.wordByWord, key.synced, key.plain)
        synchronized(cache) { cache[key] = parsed }
        return parsed
    }

    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    private fun keyFor(lyrics: LyricsData): OxytocinLyricsCacheKey = OxytocinLyricsCacheKey(
        wordByWord = (lyrics.structuredTtml ?: lyrics.wordByWordLyrics)?.takeIf { it.isNotBlank() },
        synced = lyrics.syncedLyrics?.takeIf { it.isNotBlank() },
        plain = lyrics.plainLyrics?.takeIf { it.isNotBlank() },
        embedded = lyrics.embeddedRawLyrics?.takeUnless { lyrics.userEdited },
    )

    private fun parseMochyEmbedded(raw: String): OxytocinParsedLyrics? {
        val parser = chromahub.rhythm.app.util.lyrics.MochyEmbeddedLyricsParser
        val timed = parser.parseLyrics(raw)
        val entries = timed.ifEmpty { parser.parsePlainLyrics(raw) }
        if (entries.isEmpty()) return null
        fun convert(word: chromahub.rhythm.app.util.lyrics.MochyWordCue) =
            OxytocinWordTimestamp(word.text, word.startTime, word.endTime)
        return OxytocinParsedLyrics(
            entries.map { entry ->
                OxytocinLyricEntry(
                    time = entry.time,
                    text = entry.text,
                    words = entry.words?.map(::convert),
                    syllables = entry.syllables?.map(::convert),
                    agent = entry.agent,
                    isBackground = entry.isBackground,
                )
            },
            unsynced = timed.isEmpty() || parser.isUnsynced(timed),
            mochyTiming = true,
        )
    }

    internal fun parseRaw(
        rawWordIn: String?,
        rawSyncedIn: String?,
        rawPlainIn: String?,
    ): OxytocinParsedLyrics {
        val rawWord = rawWordIn?.takeIf { it.isNotBlank() }
        val rawSynced = rawSyncedIn?.takeIf { it.isNotBlank() }
        val rawPlain = rawPlainIn?.takeIf { it.isNotBlank() }

        // Never treat known error sentinel payloads as lyric lines.
        if (rawWord == null && rawSynced == null && rawPlain != null &&
            LyricsData(plainLyrics = rawPlain, syncedLyrics = null).isErrorMessage()
        ) {
            return OxytocinParsedLyrics.Empty
        }

        val ttml = listOfNotNull(rawWord, rawSynced, rawPlain)
            .firstOrNull(RhythmLyricsParser::isTtmlContent)
        if (ttml != null) {
            val lines = runCatching {
                val parsed = RhythmLyricsParser.parseTtmlLyrics(ttml)
                val wordLines = RhythmLyricsParser.parseWordByWordLyrics(parsed)
                groupEnhancedLines(wordLines.map {
                    it.toEnhancedLine(wordTimed = RhythmLyricsParser.isLineWordTimed(it))
                })
            }.getOrDefault(emptyList())
            if (lines.isNotEmpty()) return OxytocinParsedLyrics(lines, unsynced = false)
        }

        // 1. Rhythm word-by-word JSON
        val jsonWordLines = if (rawWord != null && rawWord.trimStart().startsWith("[")) {
            runCatching {
                RhythmLyricsParser.parseWordByWordLyrics(rawWord).map { it.toEnhancedLine() }
            }.getOrDefault(emptyList())
        } else emptyList()

        if (jsonWordLines.isNotEmpty()) {
            val grouped = groupEnhancedLines(jsonWordLines)
            if (grouped.isNotEmpty()) {
                return OxytocinParsedLyrics(grouped, unsynced = isUnsynced(grouped))
            }
        }

        // 2. Enhanced / syllable LRC (in wordByWordLyrics or syncedLyrics)
        val enhancedSrc = when {
            rawWord != null && LyricsParser.hasWordTimestamps(rawWord) -> rawWord
            rawSynced != null && LyricsParser.hasWordTimestamps(rawSynced) -> rawSynced
            else -> null
        }
        if (enhancedSrc != null) {
            val enhancedLines = runCatching {
                val parsed = LyricsParser.parseEnhancedLRC(enhancedSrc)
                parsed.ifEmpty { LyricsParser.parseSyllableLRC(enhancedSrc) }
            }.getOrDefault(emptyList())
            if (enhancedLines.isNotEmpty()) {
                val grouped = groupEnhancedLines(enhancedLines)
                if (grouped.isNotEmpty()) {
                    return OxytocinParsedLyrics(grouped, unsynced = isUnsynced(grouped))
                }
            }
            val mochyRich = runCatching { parseMochyRichSync(enhancedSrc) }.getOrDefault(emptyList())
            if (mochyRich.isNotEmpty()) {
                return OxytocinParsedLyrics(mochyRich, unsynced = isUnsynced(mochyRich))
            }
        }

        // 3. Standard line-synced LRC
        if (rawSynced != null) {
            val viaParser = runCatching {
                LyricsParser.parseLyrics(rawSynced)
                    .filter { it.text.isNotBlank() }
                    .map { line ->
                        OxytocinLyricEntry(
                            time = line.timestamp.coerceAtLeast(0L),
                            text = RhythmLyricsParser.decodeLyricsEntities(line.text.trim()),
                            translation = line.translation?.let(RhythmLyricsParser::decodeLyricsEntities)?.takeIf { it.isNotBlank() },
                            romanization = line.romanization?.let(RhythmLyricsParser::decodeLyricsEntities)?.takeIf { it.isNotBlank() },
                            agent = line.voiceTag,
                            isBackground = false,
                            endTimeMs = line.endTime,
                        )
                    }
                    .sorted()
            }.getOrDefault(emptyList())
            val resolved = viaParser.ifEmpty { runCatching { parseMochyStandardLrc(rawSynced) }.getOrDefault(emptyList()) }
            if (resolved.isNotEmpty()) {
                val unsynced = isUnsynced(resolved)
                return OxytocinParsedLyrics(
                    lines = if (unsynced) resolved else groupBackgroundLines(resolved),
                    unsynced = unsynced,
                )
            }
        }

        // 4. Plain unsynced lyrics
        val plainSource = rawPlain ?: rawSynced
        if (plainSource != null) {
            val plainLines = parsePlainLyrics(plainSource)
            if (plainLines.isNotEmpty()) {
                return OxytocinParsedLyrics(plainLines, unsynced = true)
            }
        }

        return OxytocinParsedLyrics.Empty
    }

    private fun WordByWordLyricLine.toEnhancedLine(
        wordTimed: Boolean? = this.wordTimed ?: words.singleOrNull()?.text?.trim()
            ?.takeIf { it.any(Char::isWhitespace) }?.let { false },
    ) = EnhancedLyricLine(
        words = words.map { word ->
            EnhancedWord(word.text, word.timestamp, word.endtime, word.isPart)
        },
        lineTimestamp = lineTimestamp,
        lineEndtime = lineEndtime,
        translation = translation,
        romanization = romanization,
        voiceTag = voiceTag,
        background = background,
        wordTimed = wordTimed,
        endIsImplicit = endIsImplicit,
    )

    private fun groupEnhancedLines(
        source: List<EnhancedLyricLine>,
    ): List<OxytocinLyricEntry> {
        val ordered = source
            .filter { it.words.isNotEmpty() }
            .sortedWith(compareBy({ it.lineTimestamp }, { it.background }))
        if (ordered.isEmpty()) return emptyList()

        val primaryStarts = ordered.filterNot { it.background }.map { it.lineTimestamp }
        val leads = mutableListOf<OxytocinLyricEntry>()
        var nextPrimaryIndex = 0

        for (raw in ordered) {
            while (nextPrimaryIndex < primaryStarts.size && primaryStarts[nextPrimaryIndex] <= raw.lineTimestamp) {
                nextPrimaryIndex++
            }
            val normalized = normalizeEnhancedLine(raw, primaryStarts.getOrNull(nextPrimaryIndex))
            val policyWords = normalized.words.map { w ->
                WordByWordWord(
                    text = RhythmLyricsParser.decodeLyricsEntities(w.text),
                    isPart = w.isPart,
                    timestamp = w.timestamp,
                    endtime = w.endtime,
                )
            }.filter { it.text.isNotEmpty() }
            if (policyWords.isEmpty()) continue

            val text = WordByWordLyricsPolicy.formatLineText(policyWords).trim()
            if (text.isEmpty()) continue

            val rawTokens = policyWords.map { w ->
                OxytocinWordTimestamp(
                    text = w.text,
                    startTime = w.timestamp / 1000.0,
                    endTime = maxOf(w.endtime, w.timestamp + 1L) / 1000.0,
                )
            }
            val mergedWords = mergeContiguousWordTokens(policyWords, rawTokens)
            val wordTimed = raw.wordTimed != false
            val entry = OxytocinLyricEntry(
                time = normalized.lineTimestamp,
                text = text,
                words = mergedWords.takeIf { wordTimed },
                syllables = rawTokens.takeIf { wordTimed && it.size != mergedWords.size },
                endTimeMs = normalized.lineEndtime.takeIf {
                    !raw.endIsImplicit || wordTimed || raw.lineTimestamp > 0L
                },
                translation = normalized.translation?.let(RhythmLyricsParser::decodeLyricsEntities)?.takeIf { it.isNotBlank() },
                romanization = normalized.romanization?.let(RhythmLyricsParser::decodeLyricsEntities)?.takeIf { it.isNotBlank() },
                agent = normalized.voiceTag,
                isBackground = normalized.background,
            )

            val parentIndex = if (entry.isBackground) leads.indexOfLast { parent ->
                !parent.isBackground &&
                    (entry.agent == null || parent.agent == null || entry.agent == parent.agent) &&
                    entry.time <= lineEndMsOf(parent, nextStartMs = null) + 200L
            } else -1
            if (parentIndex >= 0) {
                val parent = leads[parentIndex]
                leads[parentIndex] = parent.copy(backing = parent.backing + entry)
            } else {
                leads += entry
            }
        }
        return leads
    }

    private fun mergeContiguousWordTokens(
        policyWords: List<WordByWordWord>,
        rawTokens: List<OxytocinWordTimestamp>,
    ): List<OxytocinWordTimestamp> {
        if (rawTokens.size <= 1) return rawTokens
        val segments = WordByWordLyricsPolicy.buildWordRenderSegments(policyWords)
        val merged = ArrayList<OxytocinWordTimestamp>(rawTokens.size)
        for (i in rawTokens.indices) {
            val token = rawTokens[i]
            val seg = segments[i]
            val prev = merged.lastOrNull()
            if (prev != null && !seg.leadingSpace) {
                merged[merged.lastIndex] = OxytocinWordTimestamp(
                    text = prev.text + token.text,
                    startTime = prev.startTime,
                    endTime = maxOf(prev.endTime, token.endTime),
                )
            } else {
                merged += token
            }
        }
        return merged
    }

    private fun groupBackgroundLines(lines: List<OxytocinLyricEntry>): List<OxytocinLyricEntry> {
        if (lines.none { it.isBackground }) return lines
        val leads = mutableListOf<OxytocinLyricEntry>()
        for (entry in lines) {
            val parent = leads.lastOrNull()
            if (parent != null && entry.isBackground && !parent.isBackground && entry.time <= parent.time + UNTIMED_LINE_DURATION_MS) {
                leads[leads.lastIndex] = parent.copy(backing = parent.backing + entry)
            } else {
                leads += entry
            }
        }
        return leads
    }

    private fun normalizeEnhancedLine(
        line: EnhancedLyricLine,
        nextLineStart: Long?,
    ): EnhancedLyricLine {
        if (line.words.isEmpty()) return line
        val lineStart = line.lineTimestamp.coerceAtLeast(0L)
        val fallbackEnd = lineStart + (line.words.size * 380L).coerceAtLeast(1_600L)
        val nextStart = nextLineStart?.takeIf { it > lineStart }
        val explicitEnd = line.lineEndtime.takeIf { !line.endIsImplicit && it > lineStart && it < Long.MAX_VALUE }
        val lastTimedWord = line.words.filter { it.timestamp >= lineStart }.maxByOrNull { it.timestamp }
        val authoredWordEnd = line.words.maxOf { it.endtime.takeIf { end -> end < Long.MAX_VALUE } ?: it.timestamp }
        val inferredTail = lastTimedWord?.let { it.timestamp + 450L } ?: fallbackEnd
        val lineEnd = (if (line.wordTimed == false) explicitEnd ?: nextStart ?: fallbackEnd
            else explicitEnd ?: maxOf(minOf(fallbackEnd, nextStart ?: fallbackEnd),
            authoredWordEnd, minOf(inferredTail, nextStart ?: inferredTail))).coerceAtLeast(lineStart + 1L)
        val count = line.words.size
        val starts = LongArray(count) { -1L }
        var lastValid = -1L
        for (i in 0 until count) {
            val rawTs = line.words[i].timestamp
            if (rawTs >= lineStart - 150L && rawTs < lineEnd && (lastValid < 0L || rawTs >= lastValid)) {
                val clamped = rawTs.coerceAtLeast(lineStart)
                starts[i] = clamped
                lastValid = clamped
            }
        }
        var i = 0
        while (i < count) {
            if (starts[i] < 0L) {
                val runStart = i
                while (i < count && starts[i] < 0L) i++
                val runEnd = i
                val prevAnchor = if (runStart > 0) starts[runStart - 1] else lineStart
                val nextAnchor = if (runEnd < count) starts[runEnd] else lineEnd
                val span = (nextAnchor - prevAnchor).coerceAtLeast(0L)
                val steps = runEnd - runStart + 1L
                for (k in runStart until runEnd) {
                    starts[k] = (prevAnchor + span * (k - runStart + 1) / steps).coerceAtMost(lineEnd - 1L)
                }
            } else {
                if (i > 0 && starts[i] < starts[i - 1]) {
                    starts[i] = starts[i - 1]
                }
                i++
            }
        }
        val normalizedWords = line.words.mapIndexed { idx, word ->
            val ts = starts[idx]
            val nextTs = starts.firstOrNullAfter(idx, ts) ?: lineEnd
            val nextBound = nextTs.coerceAtLeast(ts + 1L)
            val end = if (word.endtime > ts && word.endtime < Long.MAX_VALUE) {
                word.endtime.coerceAtMost(lineEnd)
            } else {
                minOf(nextBound, ts + MAX_WORD_SWEEP_MS)
            }
            word.copy(timestamp = ts, endtime = end)
        }
        return line.copy(lineTimestamp = lineStart, lineEndtime = lineEnd, words = normalizedWords)
    }

    private fun LongArray.firstOrNullAfter(index: Int, time: Long): Long? {
        for (i in index + 1 until size) if (this[i] > time) return this[i]
        return null
    }

    private fun parseMochyRichSync(raw: String): List<OxytocinLyricEntry> {
        val decoded = RhythmLyricsParser.decodeLyricsEntities(unescapeRaw(raw))
        val lines = decoded.lines().filter { it.isNotBlank() && !it.trim().startsWith("[offset:") }
        val result = mutableListOf<OxytocinLyricEntry>()
        lines.forEachIndexed { index, line ->
            val match = RICH_SYNC_LINE_REGEX.matchEntire(line.trim()) ?: return@forEachIndexed
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val frac = fracStr.toLongOrNull() ?: 0L
            val ms = if (fracStr.length == 3) frac else frac * 10L
            val lineTimeMs = min * 60_000L + sec * 1_000L + ms

            var content = match.groupValues[4].trimStart()
            val agentMatch = AGENT_REGEX.find(content)
            val agent = agentMatch?.groupValues?.get(1)
            if (agentMatch != null) content = content.replaceFirst(AGENT_REGEX, "")
            val isBg = BACKGROUND_REGEX.containsMatchIn(content)
            if (isBg) content = content.replaceFirst(BACKGROUND_REGEX, "")

            val wordMatches = RICH_SYNC_WORD_REGEX.findAll(content).toList()
            val wordTimings = if (wordMatches.isEmpty()) null else buildList<OxytocinWordTimestamp> {
                wordMatches.forEachIndexed { wi, wm ->
                    val wMin = wm.groupValues[1].toLongOrNull() ?: 0L
                    val wSec = wm.groupValues[2].toLongOrNull() ?: 0L
                    val wFracStr = wm.groupValues[3]
                    val wFrac = wFracStr.toLongOrNull() ?: 0L
                    val startSec = wMin * 60.0 + wSec + if (wFracStr.length == 3) wFrac / 1000.0 else wFrac / 100.0
                    val endSec = if (wi < wordMatches.size - 1) {
                        val nm = wordMatches[wi + 1]
                        val nMin = nm.groupValues[1].toLongOrNull() ?: 0L
                        val nSec = nm.groupValues[2].toLongOrNull() ?: 0L
                        val nFracStr = nm.groupValues[3]
                        val nFrac = nFracStr.toLongOrNull() ?: 0L
                        nMin * 60.0 + nSec + if (nFracStr.length == 3) nFrac / 1000.0 else nFrac / 100.0
                    } else {
                        val nextMatch = lines.getOrNull(index + 1)?.trim()?.let { RICH_SYNC_LINE_REGEX.matchEntire(it) }
                        if (nextMatch != null) {
                            val nMin = nextMatch.groupValues[1].toLongOrNull() ?: 0L
                            val nSec = nextMatch.groupValues[2].toLongOrNull() ?: 0L
                            val nFracStr = nextMatch.groupValues[3]
                            val nFrac = nFracStr.toLongOrNull() ?: 0L
                            nMin * 60.0 + nSec + if (nFracStr.length == 3) nFrac / 1000.0 else nFrac / 100.0
                        } else {
                            startSec + 0.5
                        }
                    }
                    val wt = wm.groupValues[4].trim()
                    if (wt.isNotBlank()) add(OxytocinWordTimestamp(wt, startSec, maxOf(endSec, startSec + 0.05)))
                }
            }
            val plain = content.replace(RICH_SYNC_TAG_REGEX, "").replace(Regex("\\s+"), " ").trim()
            if (plain.isNotBlank()) {
                result += OxytocinLyricEntry(
                    time = lineTimeMs,
                    text = plain,
                    words = wordTimings,
                    agent = agent,
                    isBackground = isBg,
                )
            }
        }
        return result.sorted()
    }

    private fun parseMochyStandardLrc(raw: String): List<OxytocinLyricEntry> {
        val decoded = RhythmLyricsParser.decodeLyricsEntities(unescapeRaw(raw))
        val lines = decoded.lines().filter { it.isNotBlank() && !it.trim().startsWith("[offset:") }
        val result = mutableListOf<OxytocinLyricEntry>()
        lines.forEach { line ->
            val match = LINE_REGEX.matchEntire(line.trim()) ?: return@forEach
            val times = match.groupValues[1]
            var text = match.groupValues[3]
            val agentMatch = AGENT_REGEX.find(text)
            val agent = agentMatch?.groupValues?.get(1)
            if (agentMatch != null) text = text.replaceFirst(AGENT_REGEX, "")
            val isBg = BACKGROUND_REGEX.containsMatchIn(text)
            if (isBg) text = text.replaceFirst(BACKGROUND_REGEX, "")
            text = text.trim()
            if (text.isEmpty()) return@forEach
            TIME_REGEX.findAll(times).forEach { tm ->
                val min = tm.groupValues[1].toLong()
                val sec = tm.groupValues[2].toLong()
                val msStr = tm.groupValues[3]
                var ms = msStr.toLong()
                if (msStr.length == 2) ms *= 10L
                val timeMs = min * 60_000L + sec * 1_000L + ms
                result += OxytocinLyricEntry(time = timeMs, text = text, agent = agent, isBackground = isBg)
            }
        }
        return result.sorted()
    }

    internal fun parsePlainLyrics(raw: String): List<OxytocinLyricEntry> =
        RhythmLyricsParser.decodeLyricsEntities(unescapeRaw(raw))
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !LRC_META_LINE_REGEX.matches(it) }
            .map { it.replace(LRC_TIME_TAG_REGEX, "").replace(RICH_SYNC_TAG_REGEX, "").trim() }
            .filter { it.isNotEmpty() }
            .map { OxytocinLyricEntry(0L, it) }

    private fun unescapeRaw(raw: String): String = raw
        .trim()
        .removePrefix("\"")
        .removeSuffix("\"")
        .replace("\\\\", "\\")
        .replace("\\n", "\n")
        .replace("\\r", "\r")
        .replace("\\t", "\t")

    fun isUnsynced(lines: List<OxytocinLyricEntry>): Boolean {
        if (lines.isEmpty()) return true
        if (lines.any { !it.words.isNullOrEmpty() || !it.syllables.isNullOrEmpty() ||
                (it.endTimeMs ?: it.time) > it.time }) return false
        val first = lines.first().time
        return first == 0L && lines.all { it.time == first && it.agent == null }
    }
}

// =====================================================================
// Mochy Exact Timing, Interlude & Look Functions
// =====================================================================

private fun endOfTimedWords(entry: OxytocinLyricEntry): Long? =
    (entry.syllables ?: entry.words)?.maxOfOrNull { (it.endTime * 1000.0).roundToLong() }

private fun lineEndMsOf(
    entry: OxytocinLyricEntry,
    nextStartMs: Long?,
    includeBacking: Boolean = true,
): Long {
    val backingEnd = if (includeBacking) {
        entry.backing.maxOfOrNull { lineEndMsOf(it, nextStartMs = null) }
    } else null
    val bestExplicit = listOfNotNull(entry.endTimeMs, endOfTimedWords(entry), backingEnd).maxOrNull()
    if (bestExplicit != null) return maxOf(entry.time, bestExplicit)
    if (nextStartMs != null) return maxOf(entry.time, nextStartMs)
    return entry.time + UNTIMED_LINE_DURATION_MS
}

internal fun lineEndMs(lines: List<OxytocinLyricEntry>, index: Int): Long {
    val entry = lines.getOrNull(index) ?: return 0L
    var next = index + 1
    while (next < lines.size && lines[next].time == entry.time) next++
    return lineEndMsOf(entry, lines.getOrNull(next)?.time)
}

internal fun lyricsEndMs(lines: List<OxytocinLyricEntry>): Long {
    if (lines.isEmpty()) return 0L
    return lines.indices.maxOf { lineEndMs(lines, it) }
}

internal fun findCurrentLineIndex(
    lines: List<OxytocinLyricEntry>,
    positionMs: Long,
): Int {
    if (lines.isEmpty()) return -1
    if (positionMs >= lineEndMs(lines, lines.lastIndex) && positionMs >= lyricsEndMs(lines)) return lines.size
    val lead = positionMs + LINE_LEAD_IN_MS
    var low = 0
    var high = lines.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (lines[mid].time < lead) low = mid + 1 else high = mid
    }
    return low - 1
}

internal fun lyricAnchorIndex(lines: List<OxytocinLyricEntry>, positionMs: Long): Int =
    OxytocinLyricsTimeline(lines).at(positionMs).anchor

internal data class OxytocinLyricFrame(
    val current: Int,
    val anchor: Int = current,
    val active: Set<Int> = emptySet(),
    val interlude: LyricRow.Interlude? = null,
    val prepared: Int = current,
    val primary: Int? = active.minOrNull(),
    val mochy: Boolean = false,
    val referenceTicker: TickerSlot? = null,
    val seekRevision: Long = 0L,
) {
    fun look(index: Int, unsynced: Boolean): LineLook {
        val look = lineLook(index, current, anchor, unsynced, interlude != null)
        return when {
            unsynced || mochy -> look
            index in active -> LineLook(LyricsLineState.ACTIVE, 0)
            index <= current -> LineLook(LyricsLineState.PAST, look.blurStage.coerceAtLeast(1))
            else -> look
        }
    }
}

internal class OxytocinLyricsTimeline(
    val lines: List<OxytocinLyricEntry>,
    durationMs: Long? = null,
    useMochyTiming: Boolean = false,
) {
    private val mochy = if (useMochyTiming) MochyEmbeddedLyricsTimeline(lines) else null
    val rows = mochy?.rows ?: buildLyricRows(lines)
    private val interludes = rows.filterIsInstance<LyricRow.Interlude>().associateBy { it.afterIndex }
    private val ends = LongArray(lines.size) { index ->
        val next = lines.getOrNull(index + 1)?.time
        val nextDistinct = next?.takeIf { it > lines[index].time }
        val end = interludes[index]?.startMs ?: if (nextDistinct != null) {
            lineEndMsOf(lines[index], nextDistinct)
        } else {
            lineEndMs(lines, index)
        }
        if (durationMs != null) end.coerceAtMost(durationMs) else end
    }
    private val leadEnds = LongArray(lines.size) { index ->
        val entry = lines[index]
        val next = lines.getOrNull(index + 1)?.time
        val nextDistinct = if (next != entry.time) next
            else (index + 2 until lines.size).firstNotNullOfOrNull { lines[it].time.takeIf { time -> time > entry.time } }
        val leadEnd = endOfTimedWords(entry) ?: lineEndMsOf(entry, nextDistinct, includeBacking = false)
        minOf(leadEnd, ends[index])
    }
    private val cumulativeEnd = LongArray(lines.size).apply {
        for (i in indices) this[i] = maxOf(ends[i], getOrElse(i - 1) { 0L })
    }
    private val boundaries = mochy?.boundaries ?: (lines.map { it.time } + ends.toList() + leadEnds.toList() +
        lines.map { (it.time - LINE_LEAD_IN_MS + 1L).coerceAtLeast(0L) } +
        interludes.values.map { it.startMs }).distinct().sorted()

    fun interludeAfter(index: Int): LyricRow.Interlude? = interludes[index]

    fun tickerLineEnd(index: Int): Long = mochy?.lineEnd(index) ?: lineEndMs(lines, index)

    fun nextBoundaryAfter(positionMs: Long): Long? {
        val found = boundaries.binarySearch(positionMs)
        return boundaries.getOrNull(if (found >= 0) found + 1 else -found - 1)
    }

    fun at(positionMs: Long): OxytocinLyricFrame {
        mochy?.let { return it.at(positionMs) }
        if (lines.isEmpty()) return OxytocinLyricFrame(-1)
        if (positionMs >= cumulativeEnd.last()) return OxytocinLyricFrame(lines.size)
        val current = latestLineAt(positionMs)
        val prepared = latestLineAt(positionMs + LINE_LEAD_IN_MS - 1L)
        val gap = interludes[current]?.takeIf { positionMs in it.startMs until it.endMs }
        if (current < 0 || gap != null) return OxytocinLyricFrame(current, interlude = gap, prepared = prepared)

        var index = current
        val active = buildSet {
            while (index >= 0 && cumulativeEnd[index] > positionMs) {
                if (ends[index] > positionMs) add(index)
                index--
            }
        }
        // A lingering backing vocal stays visible while the scroll and ticker follow the lead.
        val primary = active.filter { !lines[it].isBackground && positionMs < leadEnds[it] }.minOrNull()
            ?: active.maxOrNull()
        return OxytocinLyricFrame(current, anchor = primary ?: current, active = active,
            prepared = prepared, primary = primary)
    }

    private fun latestLineAt(positionMs: Long): Int {
        var low = 0
        var high = lines.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (lines[mid].time <= positionMs) low = mid + 1 else high = mid
        }
        return low - 1
    }
}

internal fun buildLyricRows(lines: List<OxytocinLyricEntry>): List<LyricRow> {
    if (lines.isEmpty()) return emptyList()
    val rows = ArrayList<LyricRow>(lines.size + 4)
    if (lines.first().time >= MIN_INTERLUDE_GAP_MS) {
        rows.add(LyricRow.Interlude(afterIndex = -1, startMs = 0L, endMs = lines.first().time))
    }
    var previousExplicitEnd = 0L
    for (index in lines.indices) {
        val entry = lines[index]
        rows.add(LyricRow.Line(index, entry))
        val next = lines.getOrNull(index + 1) ?: continue
        val hasExplicitEnd = entry.endTimeMs != null || !(entry.syllables ?: entry.words).isNullOrEmpty() ||
            entry.backing.isNotEmpty()
        if (hasExplicitEnd) previousExplicitEnd = maxOf(previousExplicitEnd, lineEndMs(lines, index))
        val nominalGapStart = if (hasExplicitEnd) {
            lineEndMs(lines, index)
        } else if (next.time - entry.time >= LONG_UNBOUNDED_GAP_MS) {
            entry.time + 5_500L
        } else {
            next.time
        }
        val gapStart = maxOf(previousExplicitEnd, nominalGapStart)
        if (next.time - gapStart >= MIN_INTERLUDE_GAP_MS) {
            rows.add(LyricRow.Interlude(afterIndex = index, startMs = gapStart, endMs = next.time))
        }
    }
    return rows
}

internal fun activeInterludeOf(rows: List<LyricRow>, positionMs: Long): Int =
    rows.firstOrNull {
        it is LyricRow.Interlude && positionMs >= it.startMs &&
            positionMs + LINE_LEAD_IN_MS < it.endMs
    }?.let { (it as LyricRow.Interlude).afterIndex } ?: NO_INTERLUDE

internal fun lineLook(
    index: Int,
    current: Int,
    anchor: Int,
    unsynced: Boolean,
    interlude: Boolean,
): LineLook {
    if (unsynced) return LineLook(LyricsLineState.ACTIVE, 0)
    val distance = when {
        current < 0 -> index - current
        index < anchor -> index - anchor
        index > current -> index - current
        else -> 0
    }
    val state = when {
        current >= 0 && index in anchor..current ->
            if (interlude) LyricsLineState.PAST else LyricsLineState.ACTIVE
        index == current + 1 -> LyricsLineState.UPCOMING
        index < current -> LyricsLineState.PAST
        else -> LyricsLineState.DEFAULT
    }
    val blurStage = when (abs(distance)) {
        0 -> 0
        1 -> 1
        else -> 2
    }
    return LineLook(state, blurStage)
}

internal fun usesAgentAlignment(lines: List<OxytocinLyricEntry>): Boolean {
    var first: String? = null
    for (line in lines) {
        if (line.isBackground) continue
        val agent = line.agent ?: "v1"
        if (first == null) first = agent else if (first != agent) return true
    }
    return false
}

internal fun lyricsReadRtl(lines: List<OxytocinLyricEntry>): Boolean {
    var rtl = 0
    var ltr = 0
    for (line in lines) {
        for (ch in line.text) {
            when (Character.getDirectionality(ch)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> {
                    rtl++
                    break
                }
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> {
                    ltr++
                    break
                }
            }
        }
    }
    return rtl > ltr
}

internal fun alignmentFor(
    entry: OxytocinLyricEntry,
    defaultAlignment: LyricsAlignment,
    useAgentAlignment: Boolean,
    mirrored: Boolean = false,
): LyricsAlignment {
    val side = when {
        !useAgentAlignment -> defaultAlignment
        entry.isBackground -> LyricsAlignment.CENTER
        entry.agent == "v2" -> LyricsAlignment.END
        entry.agent == "v1000" -> LyricsAlignment.CENTER
        else -> LyricsAlignment.START
    }
    if (!mirrored) return side
    return when (side) {
        LyricsAlignment.START -> LyricsAlignment.END
        LyricsAlignment.END -> LyricsAlignment.START
        LyricsAlignment.CENTER -> LyricsAlignment.CENTER
    }
}

internal fun textAlignToLyricsAlignment(align: TextAlign): LyricsAlignment = when (align) {
    TextAlign.Center -> LyricsAlignment.CENTER
    TextAlign.End, TextAlign.Right -> LyricsAlignment.END
    else -> LyricsAlignment.START
}

// =====================================================================
// Frame-Accurate PlaybackClock (direct port of Mochy PlaybackClock.kt)
// =====================================================================

private const val CLOCK_SNAP_MS = 250.0
private const val SEEK_HOLD_MS = 450L
private const val SEEK_CONFIRM_TOLERANCE_MS = 150L
private const val CLOCK_PULL_TIME_MS = 60.0
private const val CLOCK_STALE_MS = 200L
private const val CLOCK_CARRY_MAX_MS = 80L

@Stable
class OxytocinPlaybackClock(
    private val readPositionMs: () -> Long?,
    private val readIsPlaying: () -> Boolean,
    private val readSpeed: () -> Float = { 1f },
    private val offsetMs: () -> Long = { 0L },
    private val hasSource: () -> Boolean = { true },
    val useMochyTiming: Boolean = false,
    private val nowMs: () -> Long = AnimationUtils::currentAnimationTimeMillis,
) : () -> Long {
    private val mochyClock = if (useMochyTiming) MochyLyricsPlaybackClock() else null
    private var frameMs = Long.MIN_VALUE
    private var smoothed = 0.0
    private var reportedMs = Long.MIN_VALUE
    private var reportedAtMs = 0L
    private var pendingSeekMs: Long? = null
    private var positionBeforeSeekMs: Long? = null
    private val changes = MutableStateFlow(0L)
    val changeCount: Long get() = changes.value
    internal var seekRevision = 0L
        private set

    fun invalidate() {
        changes.value++
    }

    suspend fun awaitChange(observed: Long) {
        changes.first { it != observed }
    }

    fun isPlayingNow(): Boolean = hasSource() && readIsPlaying()

    internal fun playbackSpeedNow(): Float = readSpeed().coerceAtLeast(0.25f)

    internal fun reportedLyricPosition(): Long? = readPositionMs()?.plus(offsetMs())

    fun snapToLyricTime(lyricTimeMs: Long): Long {
        val mediaTimeMs = (lyricTimeMs - offsetMs()).coerceAtLeast(0L)
        snapTo(mediaTimeMs)
        return mediaTimeMs
    }

    fun snapTo(positionMs: Long) {
        if (mochyClock != null) return
        seekRevision++
        val now = nowMs()
        val clamped = positionMs.coerceAtLeast(0L)
        frameMs = now
        reportedMs = clamped
        reportedAtMs = now
        positionBeforeSeekMs = readPositionMs()
        pendingSeekMs = clamped
        smoothed = clamped.toDouble()
        invalidate()
    }

    internal fun syncToTransport(fallbackPositionMs: Long) {
        // The transport already confirmed the seek. Its position may have advanced
        // before the UI received the notification, so no optimistic hold is needed.
        val position = (readPositionMs() ?: fallbackPositionMs).coerceAtLeast(0L)
        seekRevision++
        mochyClock?.let {
            it.reset(position)
            invalidate()
            return
        }
        val now = nowMs()
        pendingSeekMs = null
        positionBeforeSeekMs = null
        frameMs = now
        reportedMs = position
        reportedAtMs = now
        smoothed = position.toDouble()
        invalidate()
    }

    fun reset(initialMs: Long = 0L) {
        mochyClock?.reset(initialMs.coerceAtLeast(0L))
        frameMs = Long.MIN_VALUE
        reportedMs = Long.MIN_VALUE
        reportedAtMs = 0L
        pendingSeekMs = null
        positionBeforeSeekMs = null
        smoothed = initialMs.coerceAtLeast(0L).toDouble()
        invalidate()
    }

    override fun invoke(): Long {
        val now = nowMs()
        mochyClock?.let {
            return (it.position(now, readPositionMs, readIsPlaying, readSpeed) + offsetMs()).coerceAtLeast(0L)
        }
        if (now != frameMs) advance(now)
        return (smoothed.toLong() + offsetMs()).coerceAtLeast(0L)
    }

    private fun advance(now: Long) {
        if (!hasSource()) {
            frameMs = now
            return
        }
        val playing = readIsPlaying()
        val speed = readSpeed().coerceIn(0.25f, 3f)
        val fresh = frameMs == Long.MIN_VALUE || now - frameMs !in 1..CLOCK_STALE_MS
        val elapsed = (now - frameMs).toDouble()
        frameMs = now
        val actual = readPositionMs()?.coerceAtLeast(0L) ?: return
        pendingSeekMs?.let { target ->
            val age = now - reportedAtMs
            val origin = positionBeforeSeekMs
            val targetDistance = abs(actual - target)
            val ordinaryAdvance = if (playing) age * speed else 0f
            val reachedTarget = actual == target || (
                origin != null && abs(actual - origin) > ordinaryAdvance &&
                    targetDistance < abs(origin - target) && targetDistance <= SEEK_CONFIRM_TOLERANCE_MS
                )
            if (age < SEEK_HOLD_MS && !reachedTarget) {
                smoothed = target.toDouble() + if (playing) age * speed.toDouble() else 0.0
                return
            }
            pendingSeekMs = null
        }
        val heard = carried(actual, now, fresh, playing, speed)
        if (fresh || !playing) {
            smoothed = heard
            return
        }
        val predicted = if (playing) smoothed + elapsed * speed else smoothed
        val gap = heard - predicted
        val updated = if (abs(gap) > CLOCK_SNAP_MS) heard
            else predicted + gap * (1.0 - exp(-elapsed / CLOCK_PULL_TIME_MS))
        smoothed = updated.coerceAtMost(actual + CLOCK_CARRY_MAX_MS * speed.toDouble())
    }

    private fun carried(
        reported: Long,
        now: Long,
        fresh: Boolean,
        playing: Boolean,
        speed: Float,
    ): Double {
        if (fresh || reported != reportedMs) {
            reportedMs = reported
            // A changed reading is the controller's current estimate. Extrapolate
            // only when a later frame observes that same position again.
            reportedAtMs = now
        }
        if (!playing) {
            reportedAtMs = now
            return reported.toDouble()
        }
        return reported + (now - reportedAtMs).coerceAtMost(CLOCK_CARRY_MAX_MS) * speed.toDouble()
    }
}

// =====================================================================
// Zero-Coroutine-On-Mount Animators (HDR-safe for ExtendedSrgb!)
// =====================================================================

@Composable
internal fun animateFloatOnChange(target: Float, spec: AnimationSpec<Float>): State<Float> {
    val animatable = remember { FloatAnimatable(target) }
    val scope = rememberCoroutineScope()
    val lastTarget = remember { mutableFloatStateOf(target) }
    SideEffect {
        if (lastTarget.floatValue != target) {
            lastTarget.floatValue = target
            scope.launch { animatable.animateTo(target, spec) }
        }
    }
    return animatable.asState()
}

@Composable
internal fun animateHdrColorOnChange(target: Color, spec: AnimationSpec<Color>): State<Color> {
    val animatable = remember {
        FloatAnimatable(
            initialValue = target,
            typeConverter = HdrColorVectorConverter,
        )
    }
    val scope = rememberCoroutineScope()
    val lastTarget = remember { mutableStateOf(target) }
    SideEffect {
        if (lastTarget.value != target) {
            lastTarget.value = target
            scope.launch { animatable.animateTo(target, spec) }
        }
    }
    return animatable.asState()
}

// =====================================================================
// Per-Row Critically Damped Scroll Stagger (Mochy LyricsStagger.kt)
// =====================================================================

private const val STAGGER_LAG_PER_ROW_MS = 55f
private const val STAGGER_MAX_ROWS = 9

@Stable
internal class LyricsStagger(rowCount: Int) {
    private val lags = FloatArray(rowCount.coerceAtLeast(1))
    private val velocities = FloatArray(rowCount.coerceAtLeast(1))
    private val version = mutableIntStateOf(0)
    private val moving = mutableStateOf(false)

    var anchorRow = -1

    fun lagOf(row: Int): Float {
        version.intValue
        return if (row in lags.indices) lags[row] else 0f
    }

    fun observe() {
        version.intValue
    }

    fun clear() {
        lags.fill(0f)
        velocities.fill(0f)
        version.intValue++
        moving.value = false
    }

    fun holdBack(row: Int, px: Float) {
        if (row !in lags.indices) return
        lags[row] += px
        version.intValue++
        moving.value = true
    }

    suspend fun run() {
        while (true) {
            snapshotFlow { moving.value }.first { it }
            var lastNanos = 0L
            var still: Boolean
            do {
                still = withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.064f)
                    lastNanos = now
                    step(dt).also { version.intValue++ }
                }
            } while (still || anyLag())
            moving.value = false
        }
    }

    private fun step(dt: Float): Boolean {
        var any = false
        for (row in lags.indices) {
            val lag = lags[row]
            val v = velocities[row]
            if (lag == 0f && v == 0f) continue
            val k = (row - anchorRow).coerceIn(1, STAGGER_MAX_ROWS)
            val omega = 1000f / (STAGGER_LAG_PER_ROW_MS * k)
            val e = exp(-omega * dt)
            val tmp = (v + omega * lag) * dt
            val nextLag = (lag + tmp) * e
            val nextV = (v - omega * tmp) * e
            if (abs(nextLag) < 0.3f && abs(nextV) < 4f) {
                lags[row] = 0f
                velocities[row] = 0f
            } else {
                lags[row] = nextLag
                velocities[row] = nextV
                any = true
            }
        }
        return any
    }

    private fun anyLag(): Boolean = lags.any { it != 0f }
}

// =====================================================================
// Steady Wrap Cache (prevents reflow on resting <-> bold switch)
// =====================================================================

@Composable
internal fun rememberSteadyWrap(text: String, boldStyle: TextStyle): SteadyWrap {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val fonts = LocalFontFamilyResolver.current
    val direction = LocalLayoutDirection.current
    return remember(text, boldStyle, measurer) { SteadyWrap(text, boldStyle, measurer, fonts, direction) }
}

internal class SteadyWrap(
    private val source: String,
    private val boldStyle: TextStyle,
    private val measurer: TextMeasurer,
    private val fonts: FontFamily.Resolver,
    private val direction: LayoutDirection,
) {
    private val shown = mutableStateOf(SteadyWraps.known(source, boldStyle) ?: source)
    val text: String get() = shown.value

    val modifier: Modifier = Modifier.layout { measurable, constraints ->
        if (constraints.hasBoundedWidth && source.isNotEmpty()) {
            val width = constraints.maxWidth
            val steady = SteadyWraps.get(width, this, boldStyle, source) ?: run {
                val bold = measurer.measure(
                    text = source,
                    style = boldStyle,
                    constraints = Constraints(maxWidth = width),
                    layoutDirection = layoutDirection,
                    density = this,
                )
                breakLike(source, bold).also { SteadyWraps.put(width, this, boldStyle, source, it) }
            }
            SteadyWraps.note(width, this, boldStyle, fonts, direction)
            if (steady != shown.value) shown.value = steady
        }
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

internal object SteadyWraps {
    private class Profile(
        val width: Int,
        val density: Density,
        val style: TextStyle,
        val fonts: FontFamily.Resolver,
        val direction: LayoutDirection,
    )

    private val wraps = LruCache<String, String>(1_000)
    private val profiles = ConcurrentHashMap<String, Profile>()

    private fun styleKey(style: TextStyle) =
        "${style.fontSize}|${style.letterSpacing}|${style.fontFamily}|${style.fontWeight}|${style.fontFeatureSettings}"

    private fun key(width: Int, density: Density, styleKey: String, text: String) =
        "$width|${density.density}|${density.fontScale}|$styleKey|$text"

    fun get(width: Int, density: Density, style: TextStyle, text: String): String? =
        wraps.get(key(width, density, styleKey(style), text))

    fun put(width: Int, density: Density, style: TextStyle, text: String, steady: String) {
        wraps.put(key(width, density, styleKey(style), text), steady)
    }

    fun known(text: String, style: TextStyle): String? {
        val sk = styleKey(style)
        val profile = profiles[sk] ?: return null
        return wraps.get(key(profile.width, profile.density, sk, text))
    }

    fun note(
        width: Int,
        density: Density,
        style: TextStyle,
        fonts: FontFamily.Resolver,
        direction: LayoutDirection,
    ) {
        val sk = styleKey(style)
        val last = profiles[sk]
        if (last != null && last.width == width && last.density.density == density.density && last.density.fontScale == density.fontScale) return
        profiles[sk] = Profile(width, Density(density.density, density.fontScale), style, fonts, direction)
    }

    fun warmLines(entries: List<OxytocinLyricEntry>) {
        if (entries.isEmpty() || profiles.isEmpty()) return
        val texts = entries.map { splitBackingVocal(it.text, it.syllables ?: it.words).lead }
        profiles.values.forEach { profile ->
            val sk = styleKey(profile.style)
            @Suppress("DEPRECATION")
            val measurer = TextMeasurer(
                defaultFontFamilyResolver = profile.fonts,
                defaultDensity = profile.density,
                defaultLayoutDirection = profile.direction,
                cacheSize = 0,
            )
            texts.forEach { text ->
                val k = key(profile.width, profile.density, sk, text)
                if (text.isEmpty() || wraps.get(k) != null) return@forEach
                try {
                    val bold = measurer.measure(
                        text = text,
                        style = profile.style,
                        constraints = Constraints(maxWidth = profile.width),
                        layoutDirection = profile.direction,
                        density = profile.density,
                    )
                    wraps.put(k, breakLike(text, bold))
                } catch (_: Throwable) {
                }
            }
        }
    }
}

private fun breakLike(text: String, bold: TextLayoutResult): String {
    if (bold.lineCount <= 1) return text
    var chars: CharArray? = null
    for (line in 0 until bold.lineCount - 1) {
        val at = bold.getLineEnd(line) - 1
        if (at !in text.indices || text[at] != ' ') continue
        val out = chars ?: text.toCharArray().also { chars = it }
        out[at] = '\n'
    }
    return chars?.let { String(it) } ?: text
}

// =====================================================================
// SoftLight Backdrop Blend + HDR-Safe Edge Fade (Mochy LyricsSoftLight.kt)
// =====================================================================

internal const val SOFT_LIGHT_FILL = 0.6f
internal const val HIDDEN_COPY_ALPHA = 0.002f

internal val SoftLightSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

internal class RowMaskCache {
    var startY = Float.NaN
    var endY = Float.NaN
    var brush: Brush? = null
}

@Stable
class LyricsBackdropBlend internal constructor(
    private val topFadeEnd: Float,
    private val bottomFadeStart: Float,
    private val track: () -> Unit,
) {
    internal var list: LayoutCoordinates? = null

    internal fun maskFor(scope: DrawScope, row: LayoutCoordinates?, cache: RowMaskCache? = null): Brush? {
        track()
        val list = list?.takeIf { it.isAttached } ?: return null
        val rowCoords = row?.takeIf { it.isAttached } ?: return null
        val listHeight = list.size.height.toFloat()
        val rowHeight = scope.size.height
        if (listHeight <= 1f || rowHeight <= 1f) return null
        val top = list.localPositionOf(rowCoords, Offset.Zero).y
        val bottom = list.localPositionOf(rowCoords, Offset(0f, rowHeight)).y
        if (!top.isFinite() || !bottom.isFinite()) return null
        if (top >= listHeight * topFadeEnd && bottom <= listHeight * bottomFadeStart) return null
        if (bottom - top < 1f) return null
        val rowPerList = rowHeight / (bottom - top)
        val startY = -top * rowPerList
        val endY = (listHeight - top) * rowPerList
        if (!startY.isFinite() || !endY.isFinite() || endY - startY < 1f) return null
        if (cache != null) {
            val prev = cache.brush
            if (prev != null && abs(startY - cache.startY) <= 1f && abs(endY - cache.endY) <= 1f) {
                return prev
            }
        }
        val clearBlack = Color.Black.hdrTransparent()
        val fresh = Brush.verticalGradient(
            0f to clearBlack,
            0.004f to clearBlack,
            topFadeEnd to Color.Black,
            bottomFadeStart to Color.Black,
            0.996f to clearBlack,
            1f to clearBlack,
            startY = startY,
            endY = endY,
        )
        if (cache != null) {
            cache.startY = startY
            cache.endY = endY
            cache.brush = fresh
        }
        return fresh
    }
}

@Composable
internal fun Modifier.lyricsEdgeFade(blend: LyricsBackdropBlend?): Modifier {
    if (blend == null) return this
    val layer = rememberGraphicsLayer()
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val maskCache = remember { RowMaskCache() }
    return this
        .onPlaced { coords[0] = it }
        .drawWithContent {
            if (size.width < 1f || size.height < 1f) return@drawWithContent
            val mask = blend.maskFor(this, coords[0], maskCache)
            if (mask == null) {
                drawContent()
            } else {
                drawCopy(layer, alpha = 1f, blendMode = BlendMode.SrcOver, blur = null, mask = mask)
            }
        }
}

@Composable
internal fun Modifier.softLightLine(
    blend: LyricsBackdropBlend,
    softAlpha: () -> Float,
    litAlpha: () -> Float,
    blur: () -> RenderEffect?,
    moving: () -> Unit,
    softBoost: () -> Float = { 1f },
    needsLitLayer: Boolean = true,
    needsBoostLayer: Boolean = true,
): Modifier {
    val soft = rememberGraphicsLayer()
    val lit = if (needsLitLayer) rememberGraphicsLayer() else null
    val boosted = if (needsBoostLayer) rememberGraphicsLayer() else null
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val maskCache = remember { RowMaskCache() }
    return this
        .onPlaced { coords[0] = it }
        .drawWithContent {
            if (size.width < 1f || size.height < 1f) return@drawWithContent
            moving()
            val mask = blend.maskFor(this, coords[0], maskCache)
            val effect = blur()
            val softShare = softAlpha()
            val litShare = litAlpha()
            if (softShare > HIDDEN_COPY_ALPHA) {
                drawCopy(soft, softShare, BlendMode.Softlight, effect, mask, boostFilterFor(softBoost()), boosted)
            }
            if (litShare > HIDDEN_COPY_ALPHA) {
                if (litShare >= 0.999f && effect == null && mask == null) {
                    drawContent()
                } else if (lit != null) {
                    drawCopy(lit, litShare, BlendMode.SrcOver, effect, mask)
                } else if (softShare <= HIDDEN_COPY_ALPHA) {
                    // Never reuse soft in the same frame after it was already drawn.
                    drawCopy(soft, litShare, BlendMode.SrcOver, effect, mask)
                }
            }
        }
}

private fun ContentDrawScope.drawCopy(
    layer: GraphicsLayer,
    alpha: Float,
    blendMode: BlendMode,
    blur: RenderEffect?,
    mask: Brush?,
    boost: ColorFilter? = null,
    boostLayer: GraphicsLayer? = null,
) {
    layer.alpha = alpha
    layer.blendMode = blendMode
    layer.renderEffect = blur
    layer.compositingStrategy = if (mask != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    // The viewport mask follows the row but its recording also needs room for the halo.
    val bleed = if (mask != null || blur != null) 24.dp.roundToPx() else 0
    val inset = bleed.toFloat()
    val recordingSize = IntSize(size.width.roundToInt() + 2 * bleed, size.height.roundToInt() + 2 * bleed)
    layer.record(size = recordingSize) {
        if (boost != null && boostLayer != null) {
            boostLayer.colorFilter = boost
            boostLayer.record(size = recordingSize) {
                translate(inset, inset) { this@drawCopy.drawContent() }
            }
            drawLayer(boostLayer)
        } else {
            translate(inset, inset) { this@drawCopy.drawContent() }
        }
        if (mask != null) {
            translate(inset, inset) {
                drawRect(
                    brush = mask,
                    topLeft = Offset(-inset, -inset),
                    size = Size(recordingSize.width.toFloat(), recordingSize.height.toFloat()),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
    translate(-inset, -inset) { drawLayer(layer) }
}

private const val BOOST_STEPS_PER_UNIT = 8f
private val BoostFilters = arrayOfNulls<ColorFilter>(64)

private fun boostFilterFor(boost: Float): ColorFilter? {
    val step = ((boost - 1f) * BOOST_STEPS_PER_UNIT).roundToInt().coerceAtMost(BoostFilters.lastIndex)
    if (step <= 0) return null
    BoostFilters[step]?.let { return it }
    val alphaScale = 1f + step / BOOST_STEPS_PER_UNIT
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, alphaScale, 0f,
            )
        )
    ).also { BoostFilters[step] = it }
}

// =====================================================================
// AGSL Shader Plumbing & Hardware Damage Boundary
// =====================================================================

@RequiresApi(33)
internal fun createAgslShader(source: String): Any = RuntimeShader(source)

@RequiresApi(33)
internal fun Any.setAgslUniform(name: String, value: Float) {
    (this as RuntimeShader).setFloatUniform(name, value)
}

@RequiresApi(33)
internal fun Any.setAgslUniform(name: String, first: Float, second: Float) {
    (this as RuntimeShader).setFloatUniform(name, first, second)
}

@RequiresApi(33)
internal fun agslRenderEffect(shader: Any, inputName: String): AndroidRenderEffect =
    AndroidRenderEffect.createRuntimeShaderEffect(shader as RuntimeShader, inputName)

@RequiresApi(Build.VERSION_CODES.Q)
private fun newDamageNode(width: Int, height: Int): Any =
    RenderNode("oxytocin_lyric_row").apply { setPosition(0, 0, width, height) }

@RequiresApi(Build.VERSION_CODES.Q)
private fun damageNodeBegin(node: Any): android.graphics.Canvas = (node as RenderNode).beginRecording()

@RequiresApi(Build.VERSION_CODES.Q)
private fun damageNodeEnd(node: Any) {
    (node as RenderNode).endRecording()
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun android.graphics.Canvas.drawDamageNode(node: Any) {
    drawRenderNode(node as RenderNode)
}

internal fun Modifier.lyricsDamageBoundary(): Modifier =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        this
    } else {
        this.drawWithCache {
            val width = size.width.toInt()
            val height = size.height.toInt()
            val node = if (width > 0 && height > 0) newDamageNode(width, height) else null
            onDrawWithContent {
                val target = drawContext.canvas
                if (node == null || !target.nativeCanvas.isHardwareAccelerated) {
                    drawContent()
                    return@onDrawWithContent
                }
                drawContext.canvas = Canvas(damageNodeBegin(node))
                try {
                    drawContent()
                } finally {
                    drawContext.canvas = target
                    damageNodeEnd(node)
                }
                target.nativeCanvas.drawDamageNode(node)
            }
        }.graphicsLayer()
    }
