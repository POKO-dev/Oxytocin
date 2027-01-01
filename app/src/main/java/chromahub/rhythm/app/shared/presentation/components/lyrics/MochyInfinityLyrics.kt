/*
 * SPDX-FileCopyrightText: 2025-2026 realidkroo (Mochy Music)
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Full-screen lyrics facade adapted from Mochy Music's `LyricsScreen` engine
 * with real Oxytocin FP16 HDR, Enhanced Textures ON/OFF pills, dynamic text size,
 * smooth SoftLight backdrop blending, critically damped scroll stagger, and
 * fullscreen tap support.
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityHapticKind
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.performInfinityHaptic
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val ACTIVE_LINE_VIEWPORT_FRACTION = 0.055f
private val MinPastLineVisibleHeight = 72.dp
private const val IDLE_RECENTER_DELAY_MS = 3_500L
private const val TOP_FADE_FRACTION = 0.10f
private const val BOTTOM_FADE_START = 0.65f

private class OxytocinLyricsListPadding : PaddingValues {
    var heightPx = 0
    var density = 1f

    private fun listHeightDp() = (heightPx / density.coerceAtLeast(0.5f)).dp

    override fun calculateTopPadding() =
        maxOf(listHeightDp() * ACTIVE_LINE_VIEWPORT_FRACTION, MinPastLineVisibleHeight)

    override fun calculateBottomPadding() =
        maxOf(listHeightDp() * 0.55f, 200.dp)

    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = 0.dp
}

/**
 * Full-screen synced lyrics view powered by the ported Mochy Music lyrics engine,
 * adapted cleanly for Oxytocin's FP16 HDR hierarchy, dynamic font sizing, and
 * living ambient backdrop.
 */
@Composable
internal fun MochyInfinityLyricsView(
    isLoadingLyrics: Boolean,
    lyricFrame: State<OxytocinLyricFrame>,
    timeline: OxytocinLyricsTimeline,
    parsedLyrics: OxytocinParsedLyrics,
    playbackClock: OxytocinPlaybackClock,
    onLyricsSeek: ((Long) -> Unit)?,
    onRetryLyrics: () -> Unit,
    onShowLyricsEditor: () -> Unit,
    showTranslation: Boolean = true,
    showRomanization: Boolean = true,
    textAlignment: TextAlign = TextAlign.Start,
    autoAlignVoices: Boolean = true,
    textSizeMultiplier: Float = 1f,
    edgeFadeColor: Color = Color.Transparent,
    useSoftLight: Boolean = true,
    songId: String? = null,
    onBackgroundTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val hdr = LocalOxytocinHdrConfig.current
    val reducedMotion = LocalOxytocinReducedMotion.current
    val clock = playbackClock
    val lines = parsedLyrics.lines
    val unsynced = parsedLyrics.unsynced

    // Pre-warm bold wraps off the main thread once lines land.
    LaunchedEffect(lines) {
        if (lines.isNotEmpty()) {
            delay(100)
            withContext(Dispatchers.Default) { SteadyWraps.warmLines(lines) }
        }
    }

    val rows = timeline.rows
    val rowOfLine = remember(rows, lines) {
        IntArray(lines.size).also { map ->
            rows.forEachIndexed { rowIndex, row ->
                if (row is LyricRow.Line) map[row.index] = rowIndex
            }
        }
    }

    val latestFrame by rememberUpdatedState(lyricFrame)
    val activeInterlude by remember(lyricFrame, unsynced) {
        derivedStateOf { if (unsynced) NO_INTERLUDE else lyricFrame.value.interlude?.afterIndex ?: NO_INTERLUDE }
    }

    val initialRow = remember(songId, lines, rows) {
        Snapshot.withoutReadObservation {
            if (lines.isEmpty() || unsynced) 0
            else {
                val anchor = lyricFrame.value.anchor
                if (anchor < 0) 0 else rowOfLine[anchor.coerceAtMost(lines.lastIndex)]
            }
        }
    }
    val listState = key(songId) { rememberLazyListState(initialFirstVisibleItemIndex = initialRow) }
    var followPlayback by remember(songId) { mutableStateOf(true) }
    val initialSeekRevision = remember(listState, clock) {
        Snapshot.withoutReadObservation { lyricFrame.value.seekRevision }
    }
    val seekState = remember(listState, clock) { LyricsScrollSeekState(initialSeekRevision) }
    var nextScrollToken by remember(listState) { mutableLongStateOf(0L) }
    var activeScrollToken by remember(listState) { mutableLongStateOf(0L) }
    var initiallyPositionedLines by remember(listState) { mutableStateOf<List<OxytocinLyricEntry>?>(null) }
    val isDraggedState = listState.interactionSource.collectIsDraggedAsState()
    val referenceScroll = parsedLyrics.mochyTiming
    val userScrollingState = remember(listState, referenceScroll) {
        derivedStateOf {
            isDraggedState.value || (listState.isScrollInProgress && activeScrollToken == 0L &&
                (referenceScroll || !followPlayback))
        }
    }

    val stagger = remember(rows) { LyricsStagger(rows.size + 1) }
    LaunchedEffect(stagger) { stagger.run() }

    val suppressEffectsProvider = remember(reducedMotion, userScrollingState) {
        { reducedMotion || userScrollingState.value }
    }
    val holdSharpProvider = remember(listState) { { !followPlayback } }

    LaunchedEffect(listState, referenceScroll) {
        snapshotFlow { userScrollingState.value }.collect { scrolling ->
            if (scrolling) followPlayback = false
        }
    }

    LaunchedEffect(followPlayback, listState) {
        if (followPlayback) return@LaunchedEffect
        snapshotFlow { userScrollingState.value }.collectLatest { scrolling ->
            if (!scrolling) {
                delay(IDLE_RECENTER_DELAY_MS)
                followPlayback = true
            }
        }
    }

    LaunchedEffect(listState, clock) {
        var lastObserved = initialSeekRevision
        snapshotFlow { latestFrame.value.seekRevision }.collect { revision ->
            if (revision > lastObserved) {
                lastObserved = revision
                followPlayback = true
            }
        }
    }

    val cascade = !reducedMotion
    val lyricScrollVelocity = remember(listState, clock) { FloatArray(1) }
    LaunchedEffect(listState, clock, followPlayback, lines, unsynced, referenceScroll, reducedMotion) {
        if (lines.isEmpty()) return@LaunchedEffect
        if (initiallyPositionedLines !== lines) {
            val token = ++nextScrollToken
            activeScrollToken = token
            try {
                listState.scrollToItem(initialRow)
                initiallyPositionedLines = lines
            } finally {
                if (activeScrollToken == token) activeScrollToken = 0L
            }
        }
        if (unsynced || !followPlayback) return@LaunchedEffect
        snapshotFlow {
            val frame = latestFrame.value
            frame.anchor to frame.seekRevision
        }.collectLatest { (target, revision) ->
            val seeking = seekState.consume(revision)
            if (seeking) {
                stagger.clear()
                lyricScrollVelocity[0] = 0f
            }
            val token = ++nextScrollToken
            activeScrollToken = token
            try {
                // The completed timeline reports lines.size. Keep the last verse in place.
                if (target == lines.size) return@collectLatest
                val targetRow = if (target < 0) 0 else rowOfLine[target]
                val viewportHeight = snapshotFlow { listState.layoutInfo.viewportSize.height }
                    .first { it > 0 }
                val minOffsetPx = with(density) { MinPastLineVisibleHeight.toPx() }
                val restingOffset = maxOf(viewportHeight * ACTIVE_LINE_VIEWPORT_FRACTION, minOffsetPx).roundToInt()

                if (reducedMotion) {
                    listState.scrollToItem(targetRow)
                    return@collectLatest
                }
                val layoutInfo = listState.layoutInfo
                val visible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetRow }
                if (visible != null) {
                    val current = visible.offset - layoutInfo.viewportStartOffset
                    val collapsing = layoutInfo.visibleItemsInfo
                        .filter { it.index < targetRow && rows.getOrNull(it.index) is LyricRow.Interlude }
                        .sumOf { it.size }
                    val distance = (current - restingOffset - collapsing).toFloat()
                    if (abs(distance) < 1f) return@collectLatest
                    stagger.anchorRow = targetRow
                    val untilNext = lines.getOrNull(target + 1)?.time?.minus(clock())
                        ?: LYRICS_RECENTER_DURATION_MS.toLong()
                    val duration = if (referenceScroll) LYRICS_RECENTER_DURATION_MS
                        else untilNext.coerceIn(90L, LYRICS_RECENTER_DURATION_MS.toLong()).toInt()
                    val slope = (lyricScrollVelocity[0] * duration / (1000f * distance)).coerceIn(0f, 2f)
                    val easing = if (referenceScroll || (slope == 0f && duration == LYRICS_RECENTER_DURATION_MS))
                        LyricsSmoothRecenterEasing
                        else androidx.compose.animation.core.Easing { t -> t * (slope + t * (3f - 2f * slope + t * (slope - 2f))) }
                    listState.scroll {
                        var previous = 0f
                        var scrollConsumed = 0f
                        androidx.compose.animation.core.animate(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = duration, easing = easing),
                        ) { progress, velocity ->
                            val measured = listState.layoutInfo
                            val targetItem = measured.visibleItemsInfo.firstOrNull { it.index == targetRow }
                            val stillToGo = if (targetItem == null) distance * (1f - previous) else {
                                val gaps = measured.visibleItemsInfo
                                    .filter { it.index < targetRow && rows.getOrNull(it.index) is LyricRow.Interlude }
                                    .sumOf { it.size }
                                (targetItem.offset - measured.viewportStartOffset - restingOffset - gaps).toFloat()
                            }
                            val fraction = ((progress - previous) / (1f - previous).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                            val delta = if (referenceScroll) progress * distance - scrollConsumed else stillToGo * fraction
                            val consumed = scrollBy(delta)
                            scrollConsumed += consumed
                            previous = progress
                            lyricScrollVelocity[0] = velocity * distance
                            if (cascade && consumed != 0f) {
                                for (item in listState.layoutInfo.visibleItemsInfo) {
                                    if (item.index > targetRow) stagger.holdBack(item.index, consumed)
                                }
                            }
                        }
                    }
                    lyricScrollVelocity[0] = 0f
                } else {
                    lyricScrollVelocity[0] = 0f
                    val firstVisible = listState.firstVisibleItemIndex
                    if (abs(targetRow - firstVisible) > 8) {
                        if (!referenceScroll || seeking) {
                            listState.scrollToItem(targetRow)
                            return@collectLatest
                        }
                        val stagingRow = (targetRow + if (targetRow > firstVisible) -4 else 4)
                            .coerceIn(0, rows.lastIndex)
                        listState.scrollToItem(stagingRow)
                    }
                    listState.animateScrollToItem(targetRow)
                }
            } finally {
                if (activeScrollToken == token) activeScrollToken = 0L
            }
        }
    }

    val useAgentAlignment = remember(lines, autoAlignVoices) { autoAlignVoices && usesAgentAlignment(lines) }
    val defaultAlignment = textAlignToLyricsAlignment(textAlignment)
    val appRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val mirrored = remember(lines, appRtl) { lyricsReadRtl(lines) != appRtl }

    val blend = remember(listState, stagger, edgeFadeColor, useSoftLight) {
        if (useSoftLight && edgeFadeColor == Color.Transparent && SoftLightSupported) {
            LyricsBackdropBlend(TOP_FADE_FRACTION, BOTTOM_FADE_START) {
                listState.layoutInfo
                stagger.observe()
            }
        } else null
    }

    val listPadding = remember { OxytocinLyricsListPadding() }
    val currentBgTap by rememberUpdatedState(onBackgroundTap)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (onBackgroundTap != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { currentBgTap?.invoke() }
                    }
                } else Modifier
            ),
    ) {
        when {
            isLoadingLyrics && lines.isEmpty() -> {
                OxytocinLyricsLoadingDots(modifier = Modifier.align(Alignment.Center))
            }

            lines.isEmpty() -> {
                val titleTint = if (hdr.uiHdrActive) {
                    Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                } else Color.White
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("lyrics"),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = "No lyrics available",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = titleTint.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfinityPillButton(
                            onClick = {
                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                                onRetryLyrics()
                            },
                            tone = InfinityButtonTone.SURFACE,
                            size = InfinityButtonSize.SM,
                        ) {
                            Icon(
                                imageVector = MaterialSymbolIcon("refresh"),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                        InfinityPillButton(
                            onClick = {
                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                                onShowLyricsEditor()
                            },
                            tone = InfinityButtonTone.SURFACE,
                            size = InfinityButtonSize.SM,
                        ) {
                            Icon(
                                imageVector = MaterialSymbolIcon("edit"),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Add lyrics",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            else -> {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                listPadding.heightPx = constraints.maxHeight
                                listPadding.density = this.density
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    placeable.place(0, 0)
                                }
                            },
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = listPadding,
                            userScrollEnabled = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .then(
                                    if (blend != null) {
                                        Modifier.onPlaced { blend.list = it }
                                    } else {
                                        Modifier
                                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                            .drawWithCache {
                                                val clear = Color.Black.hdrTransparent()
                                                val fade = Brush.verticalGradient(
                                                    0f to clear,
                                                    0.004f to clear,
                                                    TOP_FADE_FRACTION to Color.Black,
                                                    BOTTOM_FADE_START to Color.Black,
                                                    0.996f to clear,
                                                    1f to clear,
                                                )
                                                onDrawWithContent {
                                                    drawContent()
                                                    drawRect(brush = fade, blendMode = BlendMode.DstIn)
                                                }
                                            }
                                    }
                                ),
                        ) {
                            itemsIndexed(
                                items = rows,
                                key = { _, row -> "${songId.orEmpty()}:${row.key}" },
                                contentType = { _, row -> if (row is LyricRow.Interlude) "interlude" else "lyric" },
                            ) { listIndex, row ->
                                when (row) {
                                    is LyricRow.Interlude -> {
                                        val nextAlign = lines.getOrNull(row.afterIndex + 1)?.let {
                                            alignmentFor(it, defaultAlignment, useAgentAlignment, mirrored)
                                        } ?: defaultAlignment
                                        OxytocinInterludeDots(
                                            startMs = row.startMs,
                                            endMs = row.endMs,
                                            positionProvider = clock,
                                            visible = activeInterlude == row.afterIndex,
                                            alignment = nextAlign,
                                            horizontalPadding = LyricsAnchoredPadding,
                                            bloom = !reducedMotion,
                                            modifier = Modifier
                                                .graphicsLayer { translationY = stagger.lagOf(listIndex) }
                                                .lyricsEdgeFade(blend),
                                        )
                                    }

                                    is LyricRow.Line -> {
                                        val index = row.index
                                        val entry = row.entry
                                        val look by remember(index, lyricFrame, unsynced) {
                                            derivedStateOf { lyricFrame.value.look(index, unsynced) }
                                        }
                                        val rowIndex = rowOfLine[index]
                                        val lineAlignment = alignmentFor(entry, defaultAlignment, useAgentAlignment, mirrored)
                                        OxytocinLyricsGlowLine(
                                            entry = entry,
                                            state = look.state,
                                            blurStage = look.blurStage,
                                            positionProvider = clock,
                                            textSizeMultiplier = textSizeMultiplier,
                                            showTranslation = showTranslation,
                                            showRomanization = showRomanization,
                                            alignment = lineAlignment,
                                            blend = blend,
                                            suppressEffectsProvider = suppressEffectsProvider,
                                            holdSharpProvider = holdSharpProvider,
                                            onClick = {
                                                if (!unsynced && onLyricsSeek != null) {
                                                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                    onLyricsSeek(clock.snapToLyricTime(entry.time))
                                                } else {
                                                    onBackgroundTap?.invoke()
                                                }
                                            },
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    translationY = stagger.lagOf(rowIndex)
                                                    if (blend != null) {
                                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                                    }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Retains the last consumed seek across follow toggles and Compose effect restarts. */
internal class LyricsScrollSeekState(initialRevision: Long) {
    private var handledRevision = initialRevision

    fun consume(revision: Long): Boolean {
        if (revision <= handledRevision) return false
        handledRevision = revision
        return true
    }
}
