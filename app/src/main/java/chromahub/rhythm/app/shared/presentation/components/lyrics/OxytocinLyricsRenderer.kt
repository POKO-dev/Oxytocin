/*
 * SPDX-FileCopyrightText: 2025-2026 realidkroo (Mochy Music)
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Adapted from Mochy Music's `LyricsGlowLine`, `LyricsInterludeDots`, and
 * `MiniLyricsTicker` with real Oxytocin FP16 HDR mappings, dynamic font sizing,
 * Oxytocin margins, translation/romanization fade rows, and Rhythm backing lines.
 */

package chromahub.rhythm.app.shared.presentation.components.lyrics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrConfig
import java.text.BreakIterator
import java.text.Bidi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch

// =====================================================================
// Oxytocin Typography, Insets & Blur Cache
// =====================================================================

internal val LyricsAnchoredPadding = 24.dp
internal val LyricsZoomRoomPadding = 44.dp
private val LyricsTapPadH = 8.dp
private val LyricsTapPadV = 4.dp
private val LyricsTapShape = RoundedCornerShape(14.dp)
private val LyricsWaitingDrop = 3.dp

internal const val BASE_LYRIC_FONT_SP = 32f
internal const val BASE_LYRIC_LINE_HEIGHT_SP = 40f
private const val BACKING_FONT_RATIO = 20f / 32f
private const val BACKING_LINE_HEIGHT_RATIO = 25f / 40f

private val BlurStageRadii = floatArrayOf(0f, 4.5f, 10.5f)
private const val BLUR_QUANT_STEP_PX = 0.5f
private val BlurEffectCache: Array<RenderEffect?> =
    arrayOfNulls((BlurStageRadii.max() / BLUR_QUANT_STEP_PX).toInt() + 2)

internal fun mochyBlurEffectForRadius(radius: Float): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radius <= 0.05f) return null
    val step = (radius / BLUR_QUANT_STEP_PX).roundToInt().coerceIn(1, BlurEffectCache.lastIndex)
    BlurEffectCache[step]?.let { return it }
    val quantised = step * BLUR_QUANT_STEP_PX
    return AndroidRenderEffect
        .createBlurEffect(quantised, quantised, Shader.TileMode.DECAL)
        .asComposeRenderEffect()
        .also { BlurEffectCache[step] = it }
}

private const val UPCOMING_ALPHA = 0.54f
private const val PAST_ALPHA = 0.26f
private const val DEFAULT_ALPHA = 0.40f
private const val ACTIVE_UNSUNG_ALPHA = 0.58f
private const val TINTED_UNSUNG_ALPHA = 0.22f
private const val SWEEP_SOFT_BOOST = 1f / TINTED_UNSUNG_ALPHA
private const val ACTIVE_SOFT_FILL = 1f

internal val LyricsRestingWeight = FontWeight.Bold
internal val LyricsSungWeight = FontWeight.ExtraBold

internal fun restingAlphaOf(state: LyricsLineState): Float = when (state) {
    LyricsLineState.ACTIVE -> 1f
    LyricsLineState.UPCOMING -> UPCOMING_ALPHA
    LyricsLineState.PAST -> PAST_ALPHA
    LyricsLineState.DEFAULT -> DEFAULT_ALPHA
}

internal fun restingScaleOf(state: LyricsLineState): Float = when (state) {
    LyricsLineState.ACTIVE -> 1.06f
    LyricsLineState.UPCOMING -> 0.98f
    LyricsLineState.PAST -> 0.93f
    LyricsLineState.DEFAULT -> 0.95f
}

internal data class LyricsLineInsets(
    val start: Dp,
    val end: Dp,
    val top: Dp,
    val padH: Dp,
    val padV: Dp,
)

internal fun lyricsLineInsets(alignment: LyricsAlignment): LyricsLineInsets {
    val anchored = LyricsAnchoredPadding - LyricsTapPadH
    val zoom = LyricsZoomRoomPadding - LyricsTapPadH
    val (start, end) = when (alignment) {
        LyricsAlignment.START -> anchored to zoom
        LyricsAlignment.CENTER -> zoom to zoom
        LyricsAlignment.END -> zoom to anchored
    }
    return LyricsLineInsets(start, end, top = 14.dp - LyricsTapPadV, padH = LyricsTapPadH, padV = LyricsTapPadV)
}

private const val NO_LIGATURES = "liga 0, clig 0"

internal fun TextStyle.withLetterMotionFeatures(letterMotion: Boolean): TextStyle =
    if (letterMotion) copy(fontFeatureSettings = NO_LIGATURES) else this

// =====================================================================
// LyricsGlowLine (Port of Mochy LyricsGlowLine.kt + Real HDR)
// =====================================================================

internal class LyricsHdrTuning(config: OxytocinHdrConfig) {
    val enabled = config.uiHdrActive && config.hdrLyricsAndBadges
    private val glyphExposure = if (enabled) config.linearExposureFor(OxytocinHdrRole.LYRIC_ACTIVE) else 1f
    val haloExposure = if (enabled) config.linearExposureFor(OxytocinHdrRole.LYRIC_GLOW) else 1f
    val bloomScale = if (enabled) 0.8f * config.glowIntensity.coerceIn(0f, 1f) else 1f

    val diffuseWhite = if (enabled) linearWhite(1f) else Color.White
    val secondaryWhite = if (enabled) linearWhite(1f + (glyphExposure - 1f) * 0.18f) else Color.White
    val haloColor = if (enabled) linearWhite(haloExposure) else Color.White

    // Keep the original radius; roll off super-white light before it spreads across other lines.
    fun glyph(blurPx: Float = 0f): Color =
        if (enabled) linearWhite(1f + (glyphExposure - 1f) / (1f + blurPx * 0.38f)) else Color.White

    private fun linearWhite(exposure: Float): Color =
        Color(exposure, exposure, exposure, colorSpace = ColorSpaces.LinearExtendedSrgb)
}

@Composable
private fun rememberLyricsHdrTuning(): LyricsHdrTuning {
    val hdr = LocalOxytocinHdrConfig.current
    return remember(hdr) { LyricsHdrTuning(hdr) }
}

@Composable
internal fun OxytocinLyricsGlowLine(
    entry: OxytocinLyricEntry,
    state: LyricsLineState,
    blurStage: Int,
    positionProvider: () -> Long,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    textSizeMultiplier: Float = 1f,
    showTranslation: Boolean = true,
    showRomanization: Boolean = true,
    alignment: LyricsAlignment = LyricsAlignment.START,
    blend: LyricsBackdropBlend? = null,
    suppressEffectsProvider: () -> Boolean = { false },
    holdSharpProvider: () -> Boolean = { false },
    onLongClick: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val hdrTuning = rememberLyricsHdrTuning()
    val reducedMotion = LocalOxytocinReducedMotion.current
    val activeHighlightColor = hdrTuning.glyph()
    val bloomHdrGain = hdrTuning.bloomScale

    val mult = textSizeMultiplier.coerceIn(0.82f, 1.28f)
    val fontSize = if (compact) 17.sp else (BASE_LYRIC_FONT_SP * mult).sp
    val lineHeight = if (compact) 22.sp else (BASE_LYRIC_LINE_HEIGHT_SP * mult).sp
    val maxLines = if (compact) 2 else Int.MAX_VALUE
    val backingFontSize = fontSize * BACKING_FONT_RATIO
    val backingLineHeight = lineHeight * BACKING_LINE_HEIGHT_RATIO

    val wordMotion = !reducedMotion
    val targetAlpha = restingAlphaOf(state)
    val targetScale = restingScaleOf(state)

    val animSpec = tween<Float>(durationMillis = 520, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
    val alphaState = animateFloatOnChange(targetAlpha, animSpec)
    val scaleState = animateFloatOnChange(targetScale, animSpec)
    val waveAmplitudeState = animateFloatOnChange(
        target = if (state == LyricsLineState.ACTIVE) 1f else 0f,
        spec = animSpec,
    )

    val sourceTimed = entry.syllables ?: entry.words
    val wholeLineRise = wordMotion && sourceTimed.isNullOrEmpty()
    val dropState = animateFloatOnChange(
        target = if (state == LyricsLineState.ACTIVE || !wholeLineRise) 0f else 1f,
        spec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessVeryLow,
        ),
    )

    val blurRadiusState = animateFloatOnChange(
        target = if (reducedMotion) 0f else BlurStageRadii[blurStage.coerceIn(0, BlurStageRadii.lastIndex)],
        spec = tween(durationMillis = 340),
    )

    val blurRadius = {
        if (suppressEffectsProvider() || holdSharpProvider() || reducedMotion) 0f else blurRadiusState.value
    }
    val baseColor = LocalContentColor.current
    val targetLineColor = if (state == LyricsLineState.ACTIVE) activeHighlightColor
        else if (hdrTuning.enabled) hdrTuning.diffuseWhite else baseColor
    val lineColor = animateHdrColorOnChange(
        target = targetLineColor,
        spec = tween(durationMillis = 520),
    )
    val textColor = ColorProducer {
        val radius = blurRadius()
        if (hdrTuning.enabled && state == LyricsLineState.ACTIVE && radius > 0f) hdrTuning.glyph(radius)
        else lineColor.value
    }
    val highlight = ColorProducer { hdrTuning.glyph(blurRadius()) }
    val unsungAlpha = if (blend != null) TINTED_UNSUNG_ALPHA else ACTIVE_UNSUNG_ALPHA
    val unsungColor = ColorProducer {
        (if (hdrTuning.enabled) hdrTuning.diffuseWhite else lineColor.value).copy(alpha = unsungAlpha)
    }
    val subLineColor = ColorProducer {
        (if (hdrTuning.enabled) hdrTuning.secondaryWhite else lineColor.value).copy(alpha = 0.62f)
    }
    val translationColor = ColorProducer {
        (if (hdrTuning.enabled) hdrTuning.secondaryWhite else lineColor.value).copy(alpha = 0.56f)
    }

    val onLeft = (alignment == LyricsAlignment.START) != (LocalLayoutDirection.current == LayoutDirection.Rtl)
    val textAlign = when (alignment) {
        LyricsAlignment.CENTER -> TextAlign.Center
        else -> if (onLeft) TextAlign.Left else TextAlign.Right
    }
    val columnAlign = when (alignment) {
        LyricsAlignment.START -> Alignment.Start
        LyricsAlignment.CENTER -> Alignment.CenterHorizontally
        LyricsAlignment.END -> Alignment.End
    }

    val insets = lyricsLineInsets(alignment)
    val frameInsets = if (compact) 2.dp else insets.top
    val parts = remember(entry.text, entry.words, entry.syllables) {
        splitBackingVocal(entry.text, entry.syllables ?: entry.words)
    }
    val leadText = parts.lead
    val words = parts.leadWords
    val sweepsWords = !words.isNullOrEmpty() && leadText.isNotEmpty()
    val leadStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = fontSize,
        lineHeight = lineHeight,
        textAlign = textAlign,
    ).withLetterMotionFeatures(wordMotion)
    val steadyWrap = rememberSteadyWrap(leadText, leadStyle.copy(fontWeight = LyricsSungWeight))

    val waveLingers by remember(waveAmplitudeState) { derivedStateOf { waveAmplitudeState.value > HIDDEN_COPY_ALPHA } }
    val sweepActive = !words.isNullOrEmpty() && (state == LyricsLineState.ACTIVE || waveLingers)
    val karaokeActive = sweepActive && leadText.isNotEmpty()
    val litOrLingering = state == LyricsLineState.ACTIVE || waveLingers

    Column(
        horizontalAlignment = columnAlign,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (compact) 0.dp else insets.start,
                end = if (compact) 0.dp else insets.end,
                top = frameInsets,
                bottom = frameInsets,
            )
            .graphicsLayer {
                if (blend == null) {
                    this.alpha = alphaState.value
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                }
                val s = scaleState.value
                scaleX = s
                scaleY = s
                translationY = dropState.value * LyricsWaitingDrop.toPx()
                transformOrigin = TransformOrigin(
                    pivotFractionX = when {
                        alignment == LyricsAlignment.CENTER -> 0.5f
                        onLeft -> 0f
                        else -> 1f
                    },
                    pivotFractionY = 0.5f,
                )
                if (blend == null) {
                    renderEffect = mochyBlurEffectForRadius(blurRadius())
                }
            }
            .then(
                if (blend != null) {
                    Modifier.softLightLine(
                        blend = blend,
                        softAlpha = {
                            val amp = waveAmplitudeState.value
                            val resting = SOFT_LIGHT_FILL * alphaState.value / UPCOMING_ALPHA * (1f - amp)
                            val sung = if (sweepsWords) ACTIVE_SOFT_FILL * amp else 0f
                            (resting + sung).coerceIn(0f, 1f)
                        },
                        litAlpha = { waveAmplitudeState.value },
                        softBoost = {
                            when {
                                !sweepsWords -> 1f
                                state == LyricsLineState.ACTIVE -> SWEEP_SOFT_BOOST
                                else -> 1f + (SWEEP_SOFT_BOOST - 1f) * waveAmplitudeState.value
                            }
                        },
                        blur = { mochyBlurEffectForRadius(blurRadius()) },
                        moving = {
                            scaleState.value
                            dropState.value
                        },
                        needsLitLayer = litOrLingering,
                        needsBoostLayer = sweepsWords && litOrLingering,
                    )
                } else {
                    Modifier
                }
            ),
    ) {
        Box {
            if (onClick != null) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(LyricsTapShape)
                        .combinedClickable(onClick = onClick, onLongClick = onLongClick),
                )
            }
            Column(
                horizontalAlignment = columnAlign,
                modifier = Modifier
                    .padding(horizontal = LyricsTapPadH, vertical = if (compact) 0.dp else LyricsTapPadV)
                    .then(steadyWrap.modifier),
            ) {
                val karaokeWords = words
                if (karaokeActive && !karaokeWords.isNullOrEmpty()) {
                    KaraokeSweepText(
                        text = steadyWrap.text,
                        words = karaokeWords,
                        positionProvider = positionProvider,
                        waveAmplitudeProvider = { if (!reducedMotion && !suppressEffectsProvider()) waveAmplitudeState.value else 0f },
                        riseAmplitudeProvider = { if (reducedMotion) 0f else waveAmplitudeState.value },
                        wordMotion = wordMotion,
                        fontWeight = LyricsSungWeight,
                        baseColor = unsungColor,
                        highlightColor = highlight,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        bloomHdrGain = bloomHdrGain,
                        maxLines = maxLines,
                        followWrappedLines = compact,
                        textAlign = textAlign,
                    )
                } else if (leadText.isNotEmpty()) {
                    BasicText(
                        text = steadyWrap.text,
                        style = leadStyle.copy(
                            fontWeight = if (state == LyricsLineState.ACTIVE) LyricsSungWeight else LyricsRestingWeight,
                        ),
                        color = textColor,
                        overflow = TextOverflow.Clip,
                        maxLines = maxLines,
                    )
                }

                // Inline parenthetical backing vocal from splitBackingVocal
                parts.backing?.let { backingText ->
                    BackingVocalLine(
                        text = backingText,
                        color = textColor,
                        highlightColor = highlight,
                        slide = leadText.isNotEmpty(),
                        words = parts.backingWords,
                        positionProvider = positionProvider,
                        waveAmplitudeProvider = { if (!reducedMotion && !suppressEffectsProvider()) waveAmplitudeState.value else 0f },
                        sweep = sweepActive,
                        expandProvider = { waveAmplitudeState.value },
                        fontSize = backingFontSize,
                        lineHeight = backingLineHeight,
                        bloomHdrGain = bloomHdrGain,
                        textAlign = textAlign,
                        wordMotion = wordMotion,
                        riseAmplitudeProvider = { if (reducedMotion) 0f else waveAmplitudeState.value },
                    )
                }

                // Explicit Rhythm JSON / LRC grouped backing vocal lines
                entry.backing.forEach { bgEntry ->
                    val bgWords = bgEntry.syllables ?: bgEntry.words
                    BackingVocalLine(
                        text = bgEntry.text,
                        color = textColor,
                        highlightColor = highlight,
                        slide = leadText.isNotEmpty(),
                        words = bgWords,
                        positionProvider = positionProvider,
                        waveAmplitudeProvider = { if (!reducedMotion && !suppressEffectsProvider()) waveAmplitudeState.value else 0f },
                        sweep = !bgWords.isNullOrEmpty() && (state == LyricsLineState.ACTIVE || waveLingers),
                        expandProvider = { waveAmplitudeState.value },
                        fontSize = backingFontSize,
                        lineHeight = backingLineHeight,
                        bloomHdrGain = bloomHdrGain,
                        textAlign = textAlign,
                        wordMotion = wordMotion,
                        riseAmplitudeProvider = { if (reducedMotion) 0f else waveAmplitudeState.value },
                    )
                }

                FadingSubText(
                    text = entry.romanization.takeIf { showRomanization && !it.isNullOrBlank() },
                    color = subLineColor,
                    textAlign = textAlign,
                    fontSize = (14f * mult).sp,
                )
                FadingSubText(
                    text = entry.translation.takeIf { showTranslation && !it.isNullOrBlank() },
                    color = translationColor,
                    textAlign = textAlign,
                    fontSize = (14.5f * mult).sp,
                )
            }
        }
    }
}

@Composable
private fun FadingSubText(
    text: String?,
    color: ColorProducer,
    textAlign: TextAlign,
    fontSize: TextUnit,
) {
    val shown = remember { arrayOfNulls<String>(1) }
    if (!text.isNullOrBlank()) shown[0] = text
    val visibleState = remember { MutableTransitionState(!text.isNullOrBlank()) }
    visibleState.targetState = !text.isNullOrBlank()
    if (!visibleState.targetState && !visibleState.currentState && visibleState.isIdle) return
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(320)) + expandVertically(tween(320)),
        exit = fadeOut(tween(260)) + shrinkVertically(tween(260)),
    ) {
        BasicText(
            text = shown[0].orEmpty(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = fontSize,
                lineHeight = (fontSize.value * 1.28f).sp,
                textAlign = textAlign,
            ),
            color = color,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

// =====================================================================
// Backing Vocal Line (inline & grouped)
// =====================================================================

@Composable
private fun BackingVocalLine(
    text: String,
    color: ColorProducer,
    highlightColor: ColorProducer,
    slide: Boolean,
    words: List<OxytocinWordTimestamp>?,
    positionProvider: () -> Long,
    waveAmplitudeProvider: () -> Float,
    sweep: Boolean,
    expandProvider: () -> Float,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    bloomHdrGain: Float,
    textAlign: TextAlign,
    wordMotion: Boolean,
    riseAmplitudeProvider: () -> Float,
) {
    val expand = rememberBackingExpand(words, positionProvider, expandProvider)
    val visibleFraction = if (slide) expand else { { 1f } }
    val visible by remember(expand) { derivedStateOf { expand() > 0.01f } }
    val useSweep = !words.isNullOrEmpty() && (sweep || visible)

    Box(
        modifier = Modifier
            .drawWithContent {
                val e = visibleFraction()
                if (e >= 1f) {
                    drawContent()
                } else {
                    val room = size.width + size.height
                    clipRect(
                        left = -room,
                        top = if (slide) 0f else -room,
                        right = size.width + room,
                        bottom = if (slide) size.height + room else size.height,
                    ) { this@drawWithContent.drawContent() }
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val e = visibleFraction().coerceIn(0f, 1f)
                val height = (placeable.height * e).roundToInt()
                layout(placeable.width, height) {
                    placeable.place(0, if (slide) height - placeable.height else 0)
                }
            }
            .graphicsLayer { alpha = expand().coerceIn(0f, 1f) },
    ) {
        val karaokeWords = words
        if (useSweep && !karaokeWords.isNullOrEmpty()) {
            KaraokeSweepText(
                text = text,
                words = karaokeWords,
                positionProvider = positionProvider,
                waveAmplitudeProvider = waveAmplitudeProvider,
                baseColor = { color().copy(alpha = ACTIVE_UNSUNG_ALPHA) },
                highlightColor = highlightColor,
                fontSize = fontSize,
                lineHeight = lineHeight,
                bloomHdrGain = bloomHdrGain,
                textAlign = textAlign,
                wordMotion = wordMotion,
                riseAmplitudeProvider = riseAmplitudeProvider,
            )
        } else {
            BasicText(
                text = text,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                ).withLetterMotionFeatures(wordMotion),
                color = color,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private const val BACKING_LEAD_IN_SEC = 0.35
private const val BACKING_TAIL_SEC = 0.6

@Composable
private fun rememberBackingExpand(
    words: List<OxytocinWordTimestamp>?,
    positionProvider: () -> Long,
    lineAmplitudeProvider: () -> Float,
): () -> Float {
    val firstStart = remember(words) { words?.firstOrNull()?.startTime }
    val lastEnd = remember(words) { words?.lastOrNull()?.endTime }
    if (firstStart == null || lastEnd == null) {
        val currentAmplitude = androidx.compose.runtime.rememberUpdatedState(lineAmplitudeProvider)
        return remember { { currentAmplitude.value().coerceIn(0f, 1f) } }
    }

    val state = remember(words) { mutableFloatStateOf(0f) }
    LaunchedEffect(words, positionProvider) {
        var lastSec = Double.NaN
        while (true) {
            var sec = 0.0
            var changed = false
            withFrameMillis {
                sec = positionProvider() / 1000.0
                val next = when {
                    sec >= firstStart && sec <= lastEnd -> 1f
                    sec < firstStart -> smoothstep(
                        ((sec - (firstStart - BACKING_LEAD_IN_SEC)) / BACKING_LEAD_IN_SEC).toFloat()
                    )
                    else -> 1f - smoothstep(((sec - lastEnd) / BACKING_TAIL_SEC).toFloat())
                }
                if (next != state.floatValue) {
                    state.floatValue = next
                    changed = true
                }
            }
            val paused = sec == lastSec
            lastSec = sec
            val offWindow = sec < firstStart - BACKING_LEAD_IN_SEC - 0.25 || sec > lastEnd + BACKING_TAIL_SEC + 0.25
            if (!changed && (offWindow || (paused && state.floatValue <= 0f))) {
                val waitMs = if (!paused && sec < firstStart - BACKING_LEAD_IN_SEC - 0.25) {
                    ((firstStart - BACKING_LEAD_IN_SEC - 0.2 - sec) * 1000.0).toLong().coerceIn(32L, 180L)
                } else {
                    180L
                }
                delay(waitMs)
            }
        }
    }
    return remember(state) { { state.floatValue } }
}

// =====================================================================
// KaraokeSweepText + AGSL Bloom Shader + Per-Letter Springs
// =====================================================================

private const val EDGE_SOFT_CHARS = 1
private const val EDGE_SOFT_PX = 26f
private const val LATIN_LETTER_EM = 0.55f
private const val EDGE_LEAD_PX = 6f
private const val TAIL_EM = 0.3f
private const val TALL_EM = 0.85f

internal val WordWaitDrop = 3.dp
private val HeldLift = 2.5.dp
private const val HELD_ZOOM = 0.075f
private const val RISE_FOLLOW_SEC = 0.08f
private const val SWELL_FOLLOW_SEC = 0.2f
private const val RISE_COMPLETE_AT = 0.85f
private const val LETTER_RISE_SHARE = 0.55f
private const val LETTER_RISE_LEAD_CHARS = 0.5f
private const val LETTER_RISE_SPAN_CHARS = 2.5f
private const val LETTER_SWELL_LEAD_CHARS = 0.35f
private const val LETTER_SWELL_SPAN_CHARS = 1.4f
private const val SWELL_ATTACK_FRACTION = 0.2f
private const val SWELL_RELEASE_FRACTION = 0.12f
internal val MotionBleed = 10.dp
private const val MERGE_EPSILON_PX = 0.1f
private const val SPACE_TIME_WEIGHT = 0.4f
private const val BLOOM_CUTOFF = 0.01f
private const val FAKE_GLOW_ALPHA = 0.16f
private const val BLOOM_RADIUS_PX = 2.6f
private const val BLOOM_STRENGTH = 1.6f
private const val BLOOM_LAG_CHARS = 1.6f
private const val BLOOM_SPAN_CHARS = 3.5f

private const val BLOOM_AGSL = """
uniform shader content;
uniform float2 layerSize;
uniform float headX;
uniform float lineTop;
uniform float lineBottom;
uniform float lineStart;
uniform float prevTop;
uniform float prevBottom;
uniform float prevEnd;
uniform float hasPrev;
uniform float flowDir;
uniform float bloom;
uniform float bloomR;
uniform float bloomLag;
uniform float bloomSpan;
uniform float highQuality;
uniform float hdrGlyphProtection;
uniform float haloExposure;

half4 sampleIn(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x > layerSize.x || p.y > layerSize.y) return half4(0.0);
    return content.eval(p);
}

half4 main(float2 coord) {
    half4 c = sampleIn(coord);

    float onCur  = (coord.y < lineTop || coord.y > lineBottom) ? 0.0 : 1.0;
    float onPrev = (hasPrev < 0.5 || coord.y < prevTop || coord.y > prevBottom) ? 0.0 : 1.0;
    float onLine = max(onCur, onPrev);
    if (onLine <= 0.0) return c;
    float haloRoom = 1.0;
    if (hdrGlyphProtection > 0.5) {
        haloRoom = 1.0 - clamp(float(c.a), 0.0, 1.0);
        if (haloRoom <= 0.001) return c;
    }

    float dxCur  = (coord.x - headX) * flowDir;
    float dxPrev = -((prevEnd - coord.x) + (headX - lineStart)) * flowDir;
    float dx = onPrev > 0.5 ? dxPrev : dxCur;

    float bdx = dx + bloomLag;
    float ba = min(1.0, abs(bdx) / max(bloomSpan, 1.0));
    float bw = 1.0 - ba;
    float bbell = bw * bw * (3.0 - 2.0 * bw);
    if (bbell <= 0.0) return c;

    half4 b = sampleIn(coord + float2(bloomR, bloomR))
            + sampleIn(coord + float2(bloomR, -bloomR))
            + sampleIn(coord + float2(-bloomR, bloomR))
            + sampleIn(coord + float2(-bloomR, -bloomR));
    half weight = 0.25;
    if (highQuality > 0.5) {
        b += sampleIn(coord + float2(bloomR, 0.0))
           + sampleIn(coord - float2(bloomR, 0.0))
           + sampleIn(coord + float2(0.0, bloomR))
           + sampleIn(coord - float2(0.0, bloomR));
        weight = 0.125;
    }
    half4 halo = b * (bloom * bbell * weight);
    if (hdrGlyphProtection > 0.5) {
        // Use coverage taps for the neutral halo and composite the edge in linear light.
        float sourceAlpha = clamp(float(c.a), 0.0, 1.0);
        float haloAlpha = min(float(halo.a), 1.0) * haloRoom;
        float outAlpha = sourceAlpha + haloAlpha;
        if (outAlpha < 0.001) return c;
        float3 ink = toLinearSrgb(float3(c.rgb) / max(sourceAlpha, 0.001));
        float3 linear = (ink * sourceAlpha + float3(haloExposure * haloAlpha)) / outAlpha;
        return half4(half3(fromLinearSrgb(linear) * outAlpha), half(outAlpha));
    }
    return c + halo;
}
"""

internal val sharedBloomShader: Any? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { createAgslShader(BLOOM_AGSL) }.getOrNull()
    } else null
}

private val KaraokeEdgeFadePaint = android.graphics.Paint().apply {
    shader = android.graphics.LinearGradient(
        0f, 0f, 1f, 0f,
        android.graphics.Color.BLACK,
        android.graphics.Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
    )
    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
}

internal class SweepProbe {
    var headX = 0f
    var textWidth by mutableFloatStateOf(0f)
}

@Composable
internal fun KaraokeSweepText(
    text: String,
    words: List<OxytocinWordTimestamp>,
    positionProvider: () -> Long,
    waveAmplitudeProvider: () -> Float,
    baseColor: ColorProducer,
    highlightColor: ColorProducer,
    fontSize: TextUnit = BASE_LYRIC_FONT_SP.sp,
    lineHeight: TextUnit = BASE_LYRIC_LINE_HEIGHT_SP.sp,
    bloomHdrGain: Float = 1f,
    textAlign: TextAlign = TextAlign.Start,
    wordMotion: Boolean = true,
    riseAmplitudeProvider: () -> Float = waveAmplitudeProvider,
    singleLine: Boolean = false,
    motionScale: Float = 1f,
    probe: SweepProbe? = null,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    followWrappedLines: Boolean = false,
) {
    val head = rememberKaraokeHead(text, words, positionProvider, wordMotion)
    val typography = MaterialTheme.typography.headlineSmall
    val style = typography.copy(
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = if (singleLine) (-0.1).sp else typography.letterSpacing,
    ).withLetterMotionFeatures(wordMotion)

    val layoutHolder = remember(text) { arrayOfNulls<TextLayoutResult>(1) }
    val mixedDirections = remember(text) { arrayOfNulls<BooleanArray>(1) }
    val clusters = remember(text) {
        if (!Bidi.requiresBidi(text.toCharArray(), 0, text.length)) IntArray(0)
        else {
            val iterator = BreakIterator.getCharacterInstance().apply { setText(text) }
            buildList {
                var boundary = iterator.first()
                while (boundary != BreakIterator.DONE) {
                    add(boundary)
                    boundary = iterator.next()
                }
            }.toIntArray()
        }
    }
    val textLines = if (followWrappedLines) Int.MAX_VALUE else maxLines
    val viewport = if (!followWrappedLines) Modifier else Modifier
        .drawWithContent {
            if ((layoutHolder[0]?.lineCount ?: 0) > maxLines) {
                val bleed = MotionBleed.toPx()
                clipRect(left = -bleed, right = size.width + bleed, top = -2f, bottom = size.height + 2f) {
                    this@drawWithContent.drawContent()
                }
            } else drawContent()
        }
        .layout { measurable, constraints ->
            val full = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
            val textLayout = layoutHolder[0]
            val height = if (textLayout != null && textLayout.lineCount > maxLines) {
                textLayout.getLineBottom(maxLines - 1).roundToInt()
            } else full.height
            val windowHeight = height.coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(full.width, windowHeight) {
                val scroll = if (textLayout != null && textLayout.lineCount > maxLines) {
                    val offset = head.offset.floatValue.toInt().coerceIn(0, text.lastIndex.coerceAtLeast(0))
                    val row = textLayout.getLineForOffset(offset)
                    val first = (row - maxLines + 1).coerceAtLeast(0)
                    textLayout.getLineTop(first).roundToInt().coerceIn(0, (full.height - windowHeight).coerceAtLeast(0))
                } else 0
                full.place(0, -scroll)
            }
        }
    val reached by remember(head) { derivedStateOf { head.offset.floatValue > 0f } }

    val effect = rememberBloomModifier(
        layoutHolder = layoutHolder,
        head = head,
        textLength = text.length,
        amplitudeProvider = waveAmplitudeProvider,
        hdrBloomScale = bloomHdrGain,
        highBloom = true,
        pixelScale = motionScale,
    )
    val hdrTuning = rememberLyricsHdrTuning()
    val fakeGlow = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    val motion = if (wordMotion) {
        rememberWordMotionModifier(
            layoutHolder = layoutHolder,
            head = head,
            riseAmplitudeProvider = riseAmplitudeProvider,
            fakeGlowProvider = { if (fakeGlow) waveAmplitudeProvider() * hdrTuning.bloomScale else 0f },
            fakeGlowTint = hdrTuning.haloColor,
            motionScale = motionScale,
        )
    } else Modifier

    Box(
        modifier = viewport.layerBleed(MotionBleed)
            .then(effect)
            .padding(MotionBleed)
            .then(motion),
    ) {
        BasicText(
            text = text,
            style = style.copy(fontWeight = fontWeight, textAlign = textAlign),
            color = baseColor,
            overflow = TextOverflow.Clip,
            softWrap = !singleLine,
            maxLines = textLines,
            onTextLayout = {
                layoutHolder[0] = it
                mixedDirections[0] = if (clusters.isEmpty()) null else BooleanArray(it.lineCount) { line ->
                    val visualLine = text.substring(it.getLineStart(line), it.getLineEnd(line))
                    Bidi(visualLine, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).isMixed
                }
                probe?.textWidth = it.size.width.toFloat()
            },
        )

        if (reached) {
            BasicText(
                text = text,
                style = style.copy(fontWeight = fontWeight, textAlign = textAlign),
                color = highlightColor,
                overflow = TextOverflow.Clip,
                softWrap = !singleLine,
                maxLines = textLines,
                modifier = Modifier
                    .layerBleed(MotionBleed)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .padding(MotionBleed)
                    .drawWithContent {
                        val layout = layoutHolder[0] ?: return@drawWithContent
                        val h = head.offset.floatValue
                        if (h <= 0f) return@drawWithContent
                        val lastLine = layout.lineCount - 1
                        val len = layout.getLineEnd(lastLine).coerceAtMost(text.length)
                        if (len == 0) return@drawWithContent
                        val reach = MotionBleed.toPx()
                        fun topOf(line: Int) = if (line == 0) layout.getLineTop(line) - reach else layout.rowEdge(line - 1)
                        fun bottomOf(line: Int) =
                            if (line == lastLine) layout.getLineBottom(line) + reach else layout.rowEdge(line)

                        val headOffset = h.toInt().coerceIn(0, len)
                        val headLine = layout.shownLineFor(headOffset.coerceAtMost(len - 1))
                        val rtl = layout.isRtlLine(headLine)
                        val flow = if (rtl) -1f else 1f
                        val headX = layout.sweepHeadX(h, headOffset, headLine, len, rtl)
                        probe?.headX = headX
                        val lineTop = topOf(headLine)
                        val lineBottom = bottomOf(headLine)

                        val softFrom = layout.getHorizontalPosition(
                            (headOffset - EDGE_SOFT_CHARS).coerceAtLeast(layout.getLineStart(headLine)),
                            true,
                        )
                        val softMax = fontPx(layout) * LATIN_LETTER_EM
                        val fromX = if ((headX - softFrom) * flow > 0f) {
                            headX - flow * minOf((headX - softFrom) * flow, softMax)
                        } else {
                            headX - EDGE_SOFT_PX * flow
                        }
                        val toX = headX + EDGE_LEAD_PX * flow

                        if (headLine > 0) {
                            clipRect(
                                left = -reach,
                                top = topOf(0),
                                right = size.width + reach,
                                bottom = bottomOf(headLine - 1),
                            ) { this@drawWithContent.drawContent() }
                        }
                        if (headOffset < len && mixedDirections[0]?.getOrNull(headLine) == true) {
                            val clusterIndex = clusters.binarySearch(headOffset).let { result ->
                                if (result >= 0) result else -result - 2
                            }.coerceIn(0, clusters.lastIndex - 1)
                            val lineStart = layout.getLineStart(headLine)
                            val clusterStart = clusters[clusterIndex].coerceAtLeast(lineStart)
                            val clusterEnd = clusters[clusterIndex + 1].coerceAtMost(layout.getLineEnd(headLine))
                            if (clusterStart > lineStart) {
                                clipPath(layout.getPathForRange(lineStart, clusterStart)) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                            if (clusterEnd > clusterStart) {
                                val bounds = layout.getPathForRange(clusterStart, clusterEnd).getBounds()
                                val fraction = ((h - clusterStart) / (clusterEnd - clusterStart)).coerceIn(0f, 1f)
                                val runRtl = layout.getBidiRunDirection(clusterStart) == ResolvedTextDirection.Rtl
                                val partialWidth = bounds.width * fraction
                                probe?.headX = if (runRtl) bounds.right - partialWidth else bounds.left + partialWidth
                                clipRect(
                                    left = if (runRtl) bounds.right - partialWidth else bounds.left,
                                    top = lineTop,
                                    right = if (runRtl) bounds.right else bounds.left + partialWidth,
                                    bottom = lineBottom,
                                ) {
                                    clipPath(layout.getPathForRange(clusterStart, clusterEnd)) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                            return@drawWithContent
                        }
                        var headLeft = layout.getLineLeft(headLine) - reach
                        var headRight = layout.getLineRight(headLine) + reach
                        if (headOffset < len) {
                            if (rtl) headLeft = maxOf(toX, headLeft) else headRight = minOf(toX, headRight)
                        }
                        if (headRight > headLeft) {
                            clipRect(
                                left = headLeft,
                                top = lineTop,
                                right = headRight,
                                bottom = lineBottom,
                            ) { this@drawWithContent.drawContent() }
                        }

                        if (headOffset < len) {
                            val native = drawContext.canvas.nativeCanvas
                            val span = toX - fromX
                            if (abs(span) > 0.001f) {
                                val saved = native.save()
                                native.translate(fromX, lineTop)
                                native.scale(span, lineBottom - lineTop)
                                native.drawRect(0f, 0f, 1f, 1f, KaraokeEdgeFadePaint)
                                native.restoreToCount(saved)
                            }
                        }
                    },
            )
        }
    }
}

internal fun Modifier.layerBleed(bleed: Dp): Modifier =
    layout { measurable, constraints ->
        val px = bleed.roundToPx()
        val placeable = measurable.measure(constraints.offset(px * 2, px * 2))
        layout(
            (placeable.width - px * 2).coerceIn(constraints.minWidth, constraints.maxWidth),
            (placeable.height - px * 2).coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            placeable.place(-px, -px)
        }
    }

private fun Density.fontPx(layout: TextLayoutResult): Float =
    layout.layoutInput.style.fontSize.takeIf { it.isSp }?.toPx() ?: BASE_LYRIC_FONT_SP.sp.toPx()

private fun TextLayoutResult.rowEdge(line: Int): Float {
    val em = with(layoutInput.density) { fontPx(this@rowEdge) }
    val tail = getLineBaseline(line) + em * TAIL_EM
    val nextTop = getLineBaseline(line + 1) - em * TALL_EM
    return maxOf(getLineBottom(line), minOf(tail, nextTop))
}

internal fun TextLayoutResult.shownLineFor(offset: Int): Int = getLineForOffset(offset).coerceAtMost(lineCount - 1)

internal fun TextLayoutResult.isRtlLine(line: Int): Boolean =
    getParagraphDirection(getLineStart(line)) == ResolvedTextDirection.Rtl

internal fun TextLayoutResult.sweepHeadX(h: Float, headOffset: Int, headLine: Int, len: Int, rtl: Boolean): Float {
    if (headOffset >= len) return if (rtl) getLineLeft(headLine) else getLineRight(headLine)
    val x0 = getHorizontalPosition(headOffset, true)
    val nextOffset = (headOffset + 1).coerceAtMost(len)
    val x1 = if (headLine < lineCount - 1 && nextOffset >= getLineEnd(headLine)) {
        lineEndX(headLine, rtl)
    } else {
        getHorizontalPosition(nextOffset, true)
    }
    val forward = if (rtl) x1 <= x0 else x1 >= x0
    return if (forward) x0 + (x1 - x0) * (h - headOffset) else x0
}

private fun TextLayoutResult.lineStartX(line: Int, rtl: Boolean): Float = if (rtl) getLineRight(line) else getLineLeft(line)
private fun TextLayoutResult.lineEndX(line: Int, rtl: Boolean): Float = if (rtl) getLineLeft(line) else getLineRight(line)

@Suppress("NewApi")
@Composable
internal fun rememberBloomModifier(
    layoutHolder: Array<TextLayoutResult?>,
    head: KaraokeHead,
    textLength: Int,
    amplitudeProvider: () -> Float,
    hdrBloomScale: Float = 1f,
    highBloom: Boolean = true,
    bleed: Dp = MotionBleed,
    pixelScale: Float = 1f,
): Modifier {
    val shader = sharedBloomShader ?: return Modifier
    val hdrTuning = rememberLyricsHdrTuning()
    val protectHdrGlyph = hdrTuning.enabled
    val cache = remember(highBloom, pixelScale, hdrTuning) { WaveEffectCache() }
    return Modifier.graphicsLayer {
        val layout = layoutHolder[0]
        val amp = amplitudeProvider().coerceIn(0f, 1f)
        val glow = head.glow.floatValue
        val bloom = BLOOM_STRENGTH * hdrBloomScale * glow * amp
        if (layout == null || textLength == 0 || bloom <= BLOOM_CUTOFF) {
            renderEffect = null
            return@graphicsLayer
        }
        val h = head.offset.floatValue
        val headOffset = h.toInt().coerceIn(0, textLength)
        val headLine = layout.shownLineFor(headOffset.coerceAtMost(textLength - 1))
        val rtl = layout.isRtlLine(headLine)
        val headX = layout.sweepHeadX(h, headOffset, headLine, textLength, rtl)
        val lineStart = layout.getLineStart(headLine)
        val lineEnd = layout.getLineEnd(headLine, visibleEnd = true)
        val charWidth = if (lineEnd > lineStart) {
            ((layout.getLineRight(headLine) - layout.getLineLeft(headLine)) / (lineEnd - lineStart))
                .coerceAtMost(fontPx(layout) * LATIN_LETTER_EM)
        } else {
            BASE_LYRIC_FONT_SP.sp.toPx() * 0.5f
        }
        val o = bleed.roundToPx().toFloat()
        renderEffect = cache.effectFor(
            shader, headX, amp * hdrBloomScale, glow, headLine, size.width, size.height, layout = layout,
        ) {
            shader.setAgslUniform("layerSize", size.width, size.height)
            shader.setAgslUniform("headX", headX + o)
            shader.setAgslUniform("lineTop", layout.getLineTop(headLine) + o)
            shader.setAgslUniform("lineBottom", layout.getLineBottom(headLine) + o)
            shader.setAgslUniform("lineStart", layout.lineStartX(headLine, rtl) + o)
            shader.setAgslUniform("flowDir", if (rtl) -1f else 1f)
            shader.setAgslUniform("bloom", bloom)
            shader.setAgslUniform("bloomR", BLOOM_RADIUS_PX * pixelScale)
            shader.setAgslUniform("bloomLag", charWidth * BLOOM_LAG_CHARS)
            shader.setAgslUniform("bloomSpan", charWidth * BLOOM_SPAN_CHARS)
            shader.setAgslUniform("highQuality", if (highBloom) 1f else 0f)
            shader.setAgslUniform("hdrGlyphProtection", if (protectHdrGlyph) 1f else 0f)
            shader.setAgslUniform("haloExposure", hdrTuning.haloExposure)
            if (headLine > 0) {
                shader.setAgslUniform("hasPrev", 1f)
                shader.setAgslUniform("prevTop", layout.getLineTop(headLine - 1) + o)
                shader.setAgslUniform("prevBottom", layout.getLineBottom(headLine - 1) + o)
                shader.setAgslUniform("prevEnd", layout.lineEndX(headLine - 1, rtl) + o)
            } else {
                shader.setAgslUniform("hasPrev", 0f)
                shader.setAgslUniform("prevTop", 0f)
                shader.setAgslUniform("prevBottom", 0f)
                shader.setAgslUniform("prevEnd", 0f)
            }
        }
    }
}

internal class SweepHeadGeometry(
    val headX: Float,
    val lineTop: Float,
    val lineBottom: Float,
    val lineStart: Float,
    val charWidth: Float,
    val glow: Float,
)

internal fun glowAround(centreX: Float, spanPx: Float, top: Float, bottom: Float, glow: Float) = SweepHeadGeometry(
    headX = centreX + spanPx * BLOOM_LAG_CHARS / BLOOM_SPAN_CHARS,
    lineTop = top,
    lineBottom = bottom,
    lineStart = 0f,
    charWidth = spanPx / BLOOM_SPAN_CHARS,
    glow = glow,
)

@Suppress("NewApi")
@Composable
internal fun Modifier.sweepBloom(
    highBloom: Boolean = true,
    hdrBloomScale: Float = 1f,
    head: Density.() -> SweepHeadGeometry?,
): Modifier {
    val shader = sharedBloomShader ?: return this
    val hdrTuning = rememberLyricsHdrTuning()
    val protectHdrGlyph = hdrTuning.enabled
    val cache = remember(highBloom, hdrTuning) { WaveEffectCache() }
    return graphicsLayer {
        val at = head()
        val bloom = if (at == null) 0f else BLOOM_STRENGTH * hdrBloomScale * at.glow.coerceIn(0f, 1f)
        if (at == null || bloom <= BLOOM_CUTOFF) {
            renderEffect = null
            return@graphicsLayer
        }
        val geometry = 31 * (31 * (31 * at.lineTop.toBits() + at.lineBottom.toBits()) +
            at.lineStart.toBits()) + at.charWidth.toBits()
        renderEffect = cache.effectFor(
            shader, at.headX, hdrBloomScale, at.glow, 0, size.width, size.height, geometry = geometry,
        ) {
            shader.setAgslUniform("layerSize", size.width, size.height)
            shader.setAgslUniform("headX", at.headX)
            shader.setAgslUniform("lineTop", at.lineTop)
            shader.setAgslUniform("lineBottom", at.lineBottom)
            shader.setAgslUniform("lineStart", at.lineStart)
            shader.setAgslUniform("flowDir", 1f)
            shader.setAgslUniform("bloom", bloom)
            shader.setAgslUniform("bloomR", BLOOM_RADIUS_PX)
            shader.setAgslUniform("bloomLag", at.charWidth * BLOOM_LAG_CHARS)
            shader.setAgslUniform("bloomSpan", at.charWidth * BLOOM_SPAN_CHARS)
            shader.setAgslUniform("highQuality", if (highBloom) 1f else 0f)
            shader.setAgslUniform("hdrGlyphProtection", if (protectHdrGlyph) 1f else 0f)
            shader.setAgslUniform("haloExposure", hdrTuning.haloExposure)
            shader.setAgslUniform("hasPrev", 0f)
            shader.setAgslUniform("prevTop", 0f)
            shader.setAgslUniform("prevBottom", 0f)
            shader.setAgslUniform("prevEnd", 0f)
        }
    }
}

private const val WAVE_HEAD_STEP_PX = 0.5f
private const val WAVE_AMP_STEP = 0.02f

private class WaveEffectCache {
    private var lastHead = Int.MIN_VALUE
    private var lastAmp = Int.MIN_VALUE
    private var lastGlow = Int.MIN_VALUE
    private var lastLine = Int.MIN_VALUE
    private var lastWidth = Int.MIN_VALUE
    private var lastHeight = Int.MIN_VALUE
    private var lastLayout: TextLayoutResult? = null
    private var lastGeometry = 0
    private var effect: RenderEffect? = null

    @Suppress("NewApi")
    inline fun effectFor(
        shader: Any,
        headX: Float,
        amplitude: Float,
        glow: Float,
        headLine: Int,
        width: Float,
        height: Float,
        layout: TextLayoutResult? = null,
        geometry: Int = 0,
        updateUniforms: () -> Unit,
    ): RenderEffect {
        val h = (headX / WAVE_HEAD_STEP_PX).roundToInt()
        val a = (amplitude / WAVE_AMP_STEP).roundToInt()
        val g = (glow / WAVE_AMP_STEP).roundToInt()
        val w = width.roundToInt()
        val ht = height.roundToInt()
        val cached = effect
        if (cached != null && h == lastHead && a == lastAmp && g == lastGlow && headLine == lastLine &&
            w == lastWidth && ht == lastHeight && layout === lastLayout && geometry == lastGeometry
        ) return cached
        updateUniforms()
        lastLayout = layout
        lastGeometry = geometry
        lastWidth = w
        lastHeight = ht
        lastHead = h
        lastAmp = a
        lastGlow = g
        lastLine = headLine
        return agslRenderEffect(shader, "content")
            .asComposeRenderEffect()
            .also { effect = it }
    }
}

// =====================================================================
// KaraokeHead, MotionCells & Per-Letter Rise/Swell Springs
// =====================================================================

@Stable
internal class KaraokeHead(
    val wordStarts: IntArray = IntArray(0),
    val wordEnds: IntArray = IntArray(0),
    val cells: MotionCells = MotionCells.Empty,
) {
    val offset = mutableFloatStateOf(0f)
    val glow = mutableFloatStateOf(0f)
    val cellCount: Int get() = cells.starts.size
    val rise = FloatArray(cells.starts.size)
    val riseVelocity = FloatArray(cells.starts.size)
    val swell = FloatArray(cells.starts.size)
    val swellVelocity = FloatArray(cells.starts.size)
    val motionTick = mutableIntStateOf(0)
}

internal class MotionCells(
    val starts: IntArray,
    val ends: IntArray,
    val word: IntArray,
    val tiled: Boolean,
) {
    companion object {
        val Empty = MotionCells(IntArray(0), IntArray(0), IntArray(0), tiled = false)
    }
}

private fun motionCells(text: String, wordStarts: IntArray, wordEnds: IntArray): MotionCells {
    val ltr = text.none {
        val dir = Character.getDirectionality(it)
        dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }
    val graphemes = if (ltr) BreakIterator.getCharacterInstance().also { it.setText(text) } else null
    val starts = ArrayList<Int>(text.length)
    val ends = ArrayList<Int>(text.length)
    val owner = ArrayList<Int>(text.length)
    for (w in wordStarts.indices) {
        val ws = wordStarts[w]
        val we = wordEnds[w]
        if (graphemes == null || !splitsIntoLetters(text, ws, we)) {
            starts += ws
            ends += we
            owner += w
            continue
        }
        var s = ws
        while (s < we) {
            var e = graphemes.following(s)
            if (e == BreakIterator.DONE || e > we) e = we
            starts += s
            ends += e
            owner += w
            s = e
        }
    }
    return MotionCells(starts.toIntArray(), ends.toIntArray(), owner.toIntArray(), tiled = ltr)
}

private fun splitsIntoLetters(text: String, start: Int, end: Int): Boolean {
    var i = start
    while (i < end) {
        val cp = text.codePointAt(i)
        when (Character.UnicodeScript.of(cp)) {
            Character.UnicodeScript.LATIN,
            Character.UnicodeScript.GREEK,
            Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.ARMENIAN,
            Character.UnicodeScript.GEORGIAN,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.COMMON,
            Character.UnicodeScript.INHERITED -> Unit
            else -> return false
        }
        i += Character.charCount(cp)
    }
    return true
}

private fun visualWords(text: String): Pair<IntArray, IntArray> {
    val starts = ArrayList<Int>()
    val ends = ArrayList<Int>()
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val width = Character.charCount(cp)
        when {
            Character.isWhitespace(cp) -> i += width
            isSingleGlyphWord(cp) -> {
                starts += i
                ends += i + width
                i += width
            }
            else -> {
                val start = i
                while (i < text.length) {
                    val c = text.codePointAt(i)
                    if (Character.isWhitespace(c) || isSingleGlyphWord(c)) break
                    i += Character.charCount(c)
                }
                starts += start
                ends += i
            }
        }
    }
    return starts.toIntArray() to ends.toIntArray()
}

private fun isSingleGlyphWord(codePoint: Int): Boolean = when (Character.UnicodeScript.of(codePoint)) {
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA -> true
    else -> false
}

private fun dampedStep(
    values: FloatArray,
    velocities: FloatArray,
    index: Int,
    target: Float,
    followSec: Float,
    dt: Float,
): Boolean {
    val omega = 1f / followSec
    val y = values[index] - target
    val v = velocities[index]
    if (abs(y) < 0.0005f && abs(v) < 0.005f) {
        if (values[index] == target && v == 0f) return false
        values[index] = target
        velocities[index] = 0f
        return true
    }
    val e = exp(-omega * dt)
    val tmp = (v + omega * y) * dt
    values[index] = target + (y + tmp) * e
    velocities[index] = (v - omega * tmp) * e
    return true
}

private const val FAST_SEC_PER_CHAR = 0.1f
private const val SLOW_SEC_PER_CHAR = 0.34f
private const val SYLLABLE_GLYPH_WEIGHT = 3
private const val GLOW_ATTACK_FRACTION = 0.35f
private const val GLOW_RELEASE_FRACTION = 0.3f

internal class TimedRange(
    val start: Int,
    val end: Int,
    val startTime: Double,
    val endTime: Double,
    val sungLength: Int,
)

private fun sungLength(text: String, start: Int, end: Int): Int {
    var n = 0
    var i = start
    while (i < end) {
        val cp = text.codePointAt(i)
        n += if (isSyllableGlyph(cp)) SYLLABLE_GLYPH_WEIGHT else 1
        i += Character.charCount(cp)
    }
    return n.coerceAtLeast(1)
}

private fun isSyllableGlyph(codePoint: Int): Boolean = when (Character.UnicodeScript.of(codePoint)) {
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL -> true
    else -> false
}

@Composable
private fun rememberKaraokeHead(
    text: String,
    words: List<OxytocinWordTimestamp>,
    positionProvider: () -> Long,
    wordMotion: Boolean,
): KaraokeHead {
    val useMochyTiming = (positionProvider as? OxytocinPlaybackClock)?.useMochyTiming == true
    val timed = remember(text, words, useMochyTiming) { karaokeTimedRanges(text, words, useMochyTiming) }
    val head = remember(text, words) {
        val (starts, ends) = visualWords(text)
        KaraokeHead(starts, ends, motionCells(text, starts, ends))
    }

    LaunchedEffect(text, timed, positionProvider, wordMotion, useMochyTiming) {
        val firstStart = timed.firstOrNull()?.startTime
        val lastEnd = timed.lastOrNull()?.endTime
        var lastFrameNanos = -1L
        var lastPosSec = Double.NaN
        while (true) {
            var moved = false
            var posSec = 0.0
            val clock = positionProvider as? OxytocinPlaybackClock
            val observed = clock?.changeCount
            withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos < 0L) 0.016f else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.064f)
                posSec = positionProvider() / 1000.0
                moved = head.advance(timed, posSec, dt, wordMotion, useMochyTiming)
                lastFrameNanos = frameNanos
            }
            val paused = posSec == lastPosSec
            lastPosSec = posSec
            if (!moved && (firstStart == null || lastEnd == null || paused || posSec < firstStart - 0.35 || posSec > lastEnd + 1.5)) {
                val waitMs = if (!paused && firstStart != null && posSec < firstStart - 0.35) {
                    ((firstStart - 0.3 - posSec) * 1000.0).toLong().coerceIn(32L, 180L)
                } else {
                    180L
                }
                lastFrameNanos = -1L
                if (clock != null && observed != null && !clock.isPlayingNow()) {
                    clock.awaitChange(observed)
                    lastPosSec = Double.NaN
                } else if (clock != null && observed != null) {
                    withTimeoutOrNull(waitMs) { clock.awaitChange(observed) }
                } else {
                    delay(waitMs)
                }
            }
        }
    }
    return head
}

internal fun karaokeTimedRanges(
    text: String,
    words: List<OxytocinWordTimestamp>,
    useMochyTiming: Boolean = false,
): List<TimedRange> {
    val ranges = ArrayList<TimedRange>(words.size)
    var searchFrom = 0
    for (word in words) {
        val token = word.text.trim()
        val hit = if (useMochyTiming) {
            val start = if (token.isEmpty()) -1 else text.indexOf(token, searchFrom)
            if (start < 0) null else start until start + token.length
        } else {
            findLyricToken(text, token, searchFrom)
        } ?: continue
        val start = hit.first
        val end = hit.last + 1
        searchFrom = end
        val previous = ranges.lastOrNull()
        if (!useMochyTiming && previous != null && previous.startTime == word.startTime) {
            // Shared timestamps form a single sweep so later tokens never jump over the first one.
            ranges[ranges.lastIndex] = TimedRange(
                previous.start, end, previous.startTime, maxOf(previous.endTime, word.endTime),
                sungLength(text, previous.start, end),
            )
        } else {
            ranges += TimedRange(start, end, word.startTime, word.endTime, sungLength(text, start, end))
        }
    }
    return ranges
}

private val LyricTokenWhitespace = Regex("[\\s\\p{Z}]+")

private fun findLyricToken(text: String, token: String, searchFrom: Int): IntRange? {
    val trimmed = token.trim()
    if (trimmed.isEmpty()) return null
    val exact = text.indexOf(trimmed, searchFrom)
    val pieces = trimmed.split(LyricTokenWhitespace)
    if (pieces.size > 1) {
        val pattern = pieces.joinToString(LyricTokenWhitespace.pattern) { Regex.escape(it) }.toRegex()
        val hit = pattern.find(text, searchFrom)?.range
        if (hit != null && (exact < 0 || hit.first < exact)) return hit
    }
    return if (exact >= 0) exact until exact + trimmed.length else null
}

private fun KaraokeHead.advance(
    timed: List<TimedRange>,
    positionSec: Double,
    dt: Float,
    wordMotion: Boolean,
    useMochyTiming: Boolean,
): Boolean {
    var next = 0f
    var nextGlow = 0f
    var nextSwell = 0f
    for (index in timed.indices) {
        val word = timed[index]
        if (positionSec < word.startTime) break
        val following = timed.getOrNull(index + 1)
        val sweepEnd = if (useMochyTiming) word.endTime else minOf(word.endTime, following?.startTime ?: word.endTime)
        if (positionSec >= sweepEnd) {
            next = word.end.toFloat()
            if (following == null) continue
            val gap = following.startTime - sweepEnd
            if (gap > 0.0 && positionSec < following.startTime) {
                val through = ((positionSec - sweepEnd) / gap).coerceIn(0.0, 1.0)
                next = word.end + (following.start - word.end) * smoothstep(through.toFloat())
            }
            continue
        }
        val span = sweepEnd - word.startTime
        if (span <= 0.0) break
        val within = ((positionSec - word.startTime) / span).coerceIn(0.0, 1.0)
        val length = (word.end - word.start).coerceAtLeast(1)
        val tail = if (
            wordMotion && following != null &&
            following.startTime - sweepEnd <= (if (useMochyTiming) 0.03 else 0.0) &&
            following.start > word.end
        ) {
            following.start - word.end
        } else 0
        next = if (tail > 0) {
            val letters = length.toFloat()
            val letterShare = letters / (letters + tail * SPACE_TIME_WEIGHT)
            val w = within.toFloat()
            if (w <= letterShare) word.start + letters * (w / letterShare)
            else word.end + tail * ((w - letterShare) / (1f - letterShare))
        } else {
            word.start + (length * within).toFloat()
        }
        val secPerChar = (span / word.sungLength).toFloat()
        val hold = smoothstep((secPerChar - FAST_SEC_PER_CHAR) / (SLOW_SEC_PER_CHAR - FAST_SEC_PER_CHAR))
        val w = within.toFloat()
        nextGlow = hold * smoothstep(w / GLOW_ATTACK_FRACTION) * smoothstep((1f - w) / GLOW_RELEASE_FRACTION)
        nextSwell = hold * smoothstep(w / SWELL_ATTACK_FRACTION) * smoothstep((1f - w) / SWELL_RELEASE_FRACTION)
        break
    }

    var moved = false
    if (next != offset.floatValue) {
        offset.floatValue = next
        moved = true
    }
    val glowNow = glow.floatValue
    val glowNext = if (nextGlow >= glowNow) nextGlow else glowNow + (nextGlow - glowNow) * (1f - exp(-7.67f * dt))
    if (glowNext != glowNow) glow.floatValue = glowNext

    if (wordMotion && cellCount > 0) {
        var changed = false
        for (c in 0 until cellCount) {
            val w = cells.word[c]
            val wordStart = wordStarts[w]
            val wordEnd = wordEnds[w]
            val letterStart = cells.starts[c]
            val through = (next - wordStart) / (wordEnd - wordStart).coerceAtLeast(1)
            val wordRise = smoothstep(through / RISE_COMPLETE_AT)
            val letterRise = if (next >= wordEnd) 1f else smoothstep((next - letterStart + LETTER_RISE_LEAD_CHARS) / LETTER_RISE_SPAN_CHARS)
            val riseTarget = wordRise + (letterRise - wordRise) * LETTER_RISE_SHARE
            val swellTarget = if (next >= wordStart && next <= wordEnd) {
                nextSwell * smoothstep((next - letterStart + LETTER_SWELL_LEAD_CHARS) / LETTER_SWELL_SPAN_CHARS)
            } else 0f
            changed = dampedStep(rise, riseVelocity, c, riseTarget, RISE_FOLLOW_SEC, dt) or changed
            changed = dampedStep(swell, swellVelocity, c, swellTarget, SWELL_FOLLOW_SEC, dt) or changed
        }
        if (changed) {
            motionTick.intValue++
            moved = true
        }
    }
    return moved
}

private class MotionLayout(
    val count: Int,
    val tiled: Boolean,
    val cell: IntArray,
    val word: IntArray,
    val line: IntArray,
    val coreLeft: FloatArray,
    val coreRight: FloatArray,
    val clipLeft: FloatArray,
    val clipTop: FloatArray,
    val clipRight: FloatArray,
    val clipBottom: FloatArray,
    val baseline: FloatArray,
) {
    val dx = FloatArray(count)
    val dy = FloatArray(count)
    val scale = FloatArray(count)
}

private class MotionLayoutCache {
    private var forLayout: TextLayoutResult? = null
    private var cached: MotionLayout? = null

    fun layoutFor(layout: TextLayoutResult, head: KaraokeHead, edgePadPx: Float): MotionLayout {
        val current = cached
        if (current != null && layout === forLayout) return current
        forLayout = layout
        return buildMotionLayout(layout, head, edgePadPx).also { cached = it }
    }
}

private const val WORD_BOX_PAD_PX = 3f

private fun buildMotionLayout(layout: TextLayoutResult, head: KaraokeHead, edgePadPx: Float): MotionLayout {
    val text = layout.layoutInput.text.text
    val tiled = head.cells.tiled
    val capacity = head.cellCount + layout.lineCount
    val cells = IntArray(capacity)
    val lines = IntArray(capacity)
    val segStarts = IntArray(capacity)
    val segEnds = IntArray(capacity)
    val lefts = FloatArray(capacity)
    val rights = FloatArray(capacity)
    var n = 0
    if (text.isNotEmpty() && layout.lineCount > 0) {
        val boxes = layout.multiParagraph.fillBoundingBoxes(TextRange(0, text.length), FloatArray(text.length * 4), 0)
        for (c in 0 until head.cellCount) {
            val start = head.cells.starts[c].coerceIn(0, text.length)
            val end = head.cells.ends[c].coerceIn(start, text.length)
            if (end <= start) continue
            for (line in layout.shownLineFor(start)..layout.shownLineFor(end - 1)) {
                val segStart = maxOf(start, layout.getLineStart(line))
                val segEnd = minOf(end, layout.getLineEnd(line))
                if (segEnd <= segStart) continue
                var left = Float.POSITIVE_INFINITY
                var right = Float.NEGATIVE_INFINITY
                for (i in segStart until segEnd) {
                    if (text[i].isWhitespace()) continue
                    left = minOf(left, boxes[i * 4])
                    right = maxOf(right, boxes[i * 4 + 2])
                }
                if (left > right || n >= capacity) continue
                cells[n] = c
                lines[n] = line
                segStarts[n] = segStart
                segEnds[n] = segEnd
                lefts[n] = left
                rights[n] = right
                n++
            }
        }
    }

    val lastLine = layout.lineCount - 1
    val clipLeft = FloatArray(n)
    val clipRight = FloatArray(n)
    val clipTop = FloatArray(n)
    val clipBottom = FloatArray(n)
    val baseline = FloatArray(n)
    for (k in 0 until n) {
        val line = lines[k]
        clipTop[k] = if (line == 0) layout.getLineTop(line) - edgePadPx else layout.rowEdge(line - 1)
        clipBottom[k] = if (line == lastLine) layout.getLineBottom(line) + edgePadPx else layout.rowEdge(line)
        baseline[k] = layout.getLineBaseline(line)
    }

    if (tiled) {
        var a = 0
        while (a < n) {
            var b = a
            while (b + 1 < n && lines[b + 1] == lines[a]) b++
            val line = lines[a]
            clipLeft[a] = minOf(lefts[a], layout.getLineLeft(line)) - edgePadPx
            clipRight[b] = maxOf(rights[b], layout.getLineRight(line)) + edgePadPx
            for (k in a until b) {
                val meet = (rights[k] + lefts[k + 1]) / 2f
                clipRight[k] = meet
                clipLeft[k + 1] = meet
            }
            a = b + 1
        }
    } else {
        for (k in 0 until n) {
            val segStart = segStarts[k]
            val segEnd = segEnds[k]
            val padLeft = if (segStart == 0 || text[segStart - 1].isWhitespace()) WORD_BOX_PAD_PX else 0f
            val padRight = if (segEnd >= text.length || text[segEnd].isWhitespace()) WORD_BOX_PAD_PX else 0f
            clipLeft[k] = lefts[k] - padLeft
            clipRight[k] = rights[k] + padRight
        }
    }

    return MotionLayout(
        count = n,
        tiled = tiled,
        cell = cells.copyOf(n),
        word = IntArray(n) { head.cells.word[cells[it]] },
        line = lines.copyOf(n),
        coreLeft = lefts.copyOf(n),
        coreRight = rights.copyOf(n),
        clipLeft = clipLeft,
        clipTop = clipTop,
        clipRight = clipRight,
        clipBottom = clipBottom,
        baseline = baseline,
    )
}

private fun settledSwell(swell: Float): Float = if (swell < 0.002f) 0f else swell

@Composable
private fun rememberWordMotionModifier(
    layoutHolder: Array<TextLayoutResult?>,
    head: KaraokeHead,
    riseAmplitudeProvider: () -> Float,
    fakeGlowProvider: () -> Float,
    fakeGlowTint: Color,
    motionScale: Float = 1f,
    bleed: Dp = MotionBleed,
): Modifier {
    val cache = remember(head) { MotionLayoutCache() }
    val textLayer = rememberGraphicsLayer()
    return Modifier.drawWithContent {
        @Suppress("UNUSED_VARIABLE") val tick = head.motionTick.intValue
        val layout = layoutHolder[0]
        if (layout == null || head.cellCount == 0) {
            drawContent()
            return@drawWithContent
        }
        val m = cache.layoutFor(layout, head, bleed.toPx())
        val n = m.count
        if (n == 0) {
            drawContent()
            return@drawWithContent
        }
        val drop = WordWaitDrop.toPx() * motionScale * riseAmplitudeProvider().coerceIn(0f, 1f)
        val lift = HeldLift.toPx() * motionScale
        val glow = fakeGlowProvider().coerceIn(0f, 1f)

        var uniform = true
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && m.word[j + 1] == m.word[i] && m.line[j + 1] == m.line[i]) j++
            var swellSum = 0f
            for (k in i..j) swellSum += settledSwell(head.swell[m.cell[k]])
            val meanSwell = swellSum / (j - i + 1)
            val pivot = (m.coreLeft[i] + m.coreRight[j]) / 2f
            for (k in i..j) {
                val swell = settledSwell(head.swell[m.cell[k]])
                val dy = drop * (1f - head.rise[m.cell[k]]) - lift * swell
                m.dy[k] = if (abs(dy) < 0.05f) 0f else dy
                m.dx[k] = ((m.coreLeft[k] + m.coreRight[k]) / 2f - pivot) * HELD_ZOOM * meanSwell
                m.scale[k] = 1f + HELD_ZOOM * swell
                if (m.scale[k] != 1f || abs(m.dy[k] - m.dy[0]) > MERGE_EPSILON_PX) uniform = false
            }
            if (glow > 0f && meanSwell > 0.01f) {
                val width = m.coreRight[j] - m.coreLeft[i]
                val height = m.clipBottom[i] - m.clipTop[i]
                val centreY = (m.clipTop[i] + m.clipBottom[i]) / 2f + (m.dy[i] + m.dy[j]) / 2f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(fakeGlowTint.copy(alpha = FAKE_GLOW_ALPHA * meanSwell * glow), fakeGlowTint.hdrTransparent()),
                        center = Offset(pivot, centreY),
                        radius = maxOf(width, height) * 0.75f,
                    ),
                    topLeft = Offset(pivot - width * 0.75f, centreY - height * 0.6f),
                    size = Size(width * 1.5f, height * 1.2f),
                )
            }
            i = j + 1
        }

        if (uniform) {
            val dy = m.dy[0]
            if (dy == 0f) drawContent()
            else withTransform({ translate(0f, dy) }) { this@drawWithContent.drawContent() }
            return@drawWithContent
        }

        textLayer.record { this@drawWithContent.drawContent() }
        var k = 0
        while (k < n) {
            if (m.tiled && m.scale[k] == 1f && m.dx[k] == 0f) {
                var e = k
                while (e + 1 < n && m.line[e + 1] == m.line[k] && m.scale[e + 1] == 1f &&
                    m.dx[e + 1] == 0f && abs(m.dy[e + 1] - m.dy[k]) <= MERGE_EPSILON_PX
                ) e++
                withTransform({ translate(0f, m.dy[k]) }) {
                    clipRect(m.clipLeft[k], m.clipTop[k], m.clipRight[e], m.clipBottom[k]) {
                        drawLayer(textLayer)
                    }
                }
                k = e + 1
                continue
            }
            val s = m.scale[k]
            withTransform({
                translate(m.dx[k], m.dy[k])
                if (s != 1f) {
                    scale(s, s, Offset((m.coreLeft[k] + m.coreRight[k]) / 2f, m.baseline[k]))
                }
            }) {
                clipRect(m.clipLeft[k], m.clipTop[k], m.clipRight[k], m.clipBottom[k]) {
                    drawLayer(textLayer)
                }
            }
            k++
        }
    }
}

// =====================================================================
// Inline Backing Vocal Splitter (exact port from Mochy LyricsGlowLine.kt)
// =====================================================================

internal class LyricLineParts(
    val lead: String,
    val backing: String?,
    val leadWords: List<OxytocinWordTimestamp>?,
    val backingWords: List<OxytocinWordTimestamp>?,
)

private val WhitespaceRun = Regex("\\s{2,}")

private fun partitionWords(
    text: String,
    words: List<OxytocinWordTimestamp>?,
    inBracket: BooleanArray,
): Pair<List<OxytocinWordTimestamp>, List<OxytocinWordTimestamp>> {
    if (words.isNullOrEmpty()) return emptyList<OxytocinWordTimestamp>() to emptyList()
    val lead = ArrayList<OxytocinWordTimestamp>(words.size)
    val backing = ArrayList<OxytocinWordTimestamp>()
    var searchFrom = 0
    for (word in words) {
        val hit = findLyricToken(text, word.text, searchFrom) ?: continue
        val start = hit.first
        searchFrom = hit.last + 1
        val leadPart = buildString {
            for (i in start until searchFrom) if (!inBracket[i]) append(text[i])
        }
        val backingPart = buildString {
            for (i in start until searchFrom) {
                if (inBracket[i] && text[i] !in "()[]") append(text[i])
            }
        }
        if (leadPart.isNotBlank()) lead += word.copy(text = leadPart)
        if (backingPart.isNotBlank()) backing += word.copy(text = backingPart)
    }
    return lead to backing
}

internal fun splitBackingVocal(
    text: String,
    words: List<OxytocinWordTimestamp>?,
): LyricLineParts {
    val untouched = LyricLineParts(text, null, words, null)
    if (text.indexOf('(') < 0 && text.indexOf('[') < 0) return untouched
    val lead = StringBuilder(text.length)
    val backing = StringBuilder()
    val inBracket = BooleanArray(text.length)
    var depth = 0
    text.forEachIndexed { i, ch ->
        when {
            ch == '(' || ch == '[' -> {
                depth++
                inBracket[i] = true
            }
            (ch == ')' || ch == ']') && depth > 0 -> {
                depth--
                inBracket[i] = true
                if (depth == 0) backing.append(' ')
            }
            depth > 0 -> {
                inBracket[i] = true
                backing.append(ch)
            }
            else -> lead.append(ch)
        }
    }
    if (depth != 0) return untouched
    val leadText = lead.toString().replace(WhitespaceRun, " ").trim()
    val backingText = backing.toString().replace(WhitespaceRun, " ").trim()
    if (backingText.isEmpty()) return untouched
    val (leadWords, backingWords) = partitionWords(text, words, inBracket)
    return LyricLineParts(
        lead = leadText,
        backing = backingText,
        leadWords = leadWords.withoutBrackets().ifEmpty { null },
        backingWords = backingWords.withoutBrackets().ifEmpty { null },
    )
}

private fun List<OxytocinWordTimestamp>.withoutBrackets() =
    mapNotNull { word ->
        val bare = word.text.filterNot { it == '(' || it == ')' || it == '[' || it == ']' }
        when {
            bare == word.text -> word
            bare.isBlank() -> null
            else -> word.copy(text = bare)
        }
    }

// =====================================================================
// Interlude Dots & Loading Dots (port of Mochy LyricsInterludeDots.kt)
// =====================================================================

private const val DOT_COUNT = 3
private val InterludeRowHeight = 56.dp
private val DotSize = 12.dp
private val DotGap = 7.dp
private const val DOT_REST_ALPHA = 0.3f
private val GlowRoom = 8.dp
private const val GLOW_FADE_MS = 900f
private const val BOB_PERIOD_MS = 2_600f
private val BobHeight = 1.8.dp
private const val BOB_PHASE_STEP = 0.9f
private const val POP_STAGGER_MS = 70L
private const val DOT_FADE_FRACTION = 0.55f
private const val FINALE_FRACTION = 0.88f

@Composable
internal fun OxytocinInterludeDots(
    startMs: Long,
    endMs: Long,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    alignment: LyricsAlignment = LyricsAlignment.START,
    horizontalPadding: Dp = LyricsAnchoredPadding,
    bloom: Boolean = true,
) {
    val hdrTuning = rememberLyricsHdrTuning()
    val reducedMotion = LocalOxytocinReducedMotion.current
    val dotColor = hdrTuning.glyph()
    val bloomHdrGain = hdrTuning.bloomScale

    val span = (endMs - startMs).coerceAtLeast(1L)
    val fills = remember { Array(DOT_COUNT) { mutableFloatStateOf(0f) } }
    val glows = remember { Array(DOT_COUNT) { mutableFloatStateOf(0f) } }
    val finale = remember { mutableFloatStateOf(0f) }
    val clockMs = remember { mutableLongStateOf(0L) }

    val height = remember { Animatable(if (visible) 1f else 0f) }
    val pops = remember { Array(DOT_COUNT) { Animatable(if (visible) 1f else 0f) } }

    LaunchedEffect(visible) {
        if (visible) {
            launch {
                height.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                )
            }
            pops.forEachIndexed { index, pop ->
                launch {
                    delay(index * POP_STAGGER_MS)
                    pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
                }
            }
        } else {
            launch {
                height.animateTo(0f, tween(LYRICS_RECENTER_DURATION_MS, easing = LyricsSmoothRecenterEasing))
            }
            pops.forEach { pop ->
                launch { pop.animateTo(0f, tween(LYRICS_RECENTER_DURATION_MS / 2, easing = LyricsSmoothRecenterEasing)) }
            }
        }
    }

    LaunchedEffect(startMs, endMs, positionProvider, visible) {
        if (!visible) return@LaunchedEffect
        var lastPos = Long.MIN_VALUE
        while (true) {
            var pos = 0L
            withFrameMillis { frameMs ->
                clockMs.longValue = frameMs
                pos = positionProvider()
                val progress = ((pos - startMs).toFloat() / span).coerceIn(0f, 1f)
                finale.floatValue = smoothstep((progress - FINALE_FRACTION) / (1f - FINALE_FRACTION))
                for (index in 0 until DOT_COUNT) {
                    val sliceStart = index.toFloat() / DOT_COUNT
                    val fill = smoothstep((progress - sliceStart) * DOT_COUNT / DOT_FADE_FRACTION)
                    fills[index].floatValue = fill
                    val litAt = sliceStart + DOT_FADE_FRACTION / DOT_COUNT
                    glows[index].floatValue = if (progress < litAt) fill else exp(-((progress - litAt) * span) / GLOW_FADE_MS)
                }
            }
            if (pos == lastPos) delay(180L)
            lastPos = pos
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val full = InterludeRowHeight.roundToPx()
                val placeable = measurable.measure(constraints.copy(minHeight = full, maxHeight = full))
                val shown = (full * height.value.coerceIn(0f, 1f)).roundToInt()
                layout(placeable.width, shown) {
                    placeable.place(0, (shown - full) / 2)
                }
            }
            .lyricsDamageBoundary()
            .height(InterludeRowHeight)
            .padding(horizontal = horizontalPadding)
            .graphicsLayer { alpha = height.value.coerceIn(0f, 1f) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (alignment) {
            LyricsAlignment.START -> Arrangement.Start
            LyricsAlignment.CENTER -> Arrangement.Center
            LyricsAlignment.END -> Arrangement.End
        },
    ) {
        Row(
            modifier = Modifier
                .layerBleed(GlowRoom)
                .sweepBloom(highBloom = true, hdrBloomScale = bloomHdrGain) {
                    if (!bloom || reducedMotion) return@sweepBloom null
                    dotsGlow(glows, finale.floatValue, height.value.coerceIn(0f, 1f))
                }
                .padding(GlowRoom),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(DOT_COUNT) { index ->
                Spacer(
                    modifier = Modifier
                        .size(DotSize)
                        .graphicsLayer {
                            val pop = pops[index].value
                            scaleX = pop
                            scaleY = pop
                            alpha = (DOT_REST_ALPHA + (1f - DOT_REST_ALPHA) * fills[index].floatValue) * pop.coerceIn(0f, 1f)
                            val phase = clockMs.longValue / BOB_PERIOD_MS * 2f * PI.toFloat() - index * BOB_PHASE_STEP
                            translationY = if (reducedMotion) 0f else sin(phase) * BobHeight.toPx()
                        }
                        .drawBehind {
                            val fill = fills[index].floatValue
                            drawCircle(dotColor.copy(alpha = 0.75f + 0.25f * fill), size.minDimension / 2f)
                        },
                )
                if (index < DOT_COUNT - 1) Spacer(modifier = Modifier.size(DotGap))
            }
        }
    }
}

private fun Density.dotsGlow(
    glows: Array<MutableFloatState>,
    finale: Float,
    shown: Float,
): SweepHeadGeometry? {
    val pulse = sin(PI.toFloat() * finale) * 0.7f
    var strongest = pulse
    var weight = 0f
    var weighted = 0f
    val dot = DotSize.toPx()
    val pitch = dot + DotGap.toPx()
    val room = GlowRoom.toPx()
    for (index in 0 until DOT_COUNT) {
        val glow = glows[index].floatValue
        strongest = maxOf(strongest, glow)
        weight += glow
        weighted += glow * (room + index * pitch + dot / 2f)
    }
    val strength = strongest * shown
    if (strength < 0.01f) return null
    val groupCentre = room + (DOT_COUNT - 1) * pitch / 2f + dot / 2f
    val lit = if (weight > 0f) weighted / weight else groupCentre
    val groupWidth = DOT_COUNT * dot + (DOT_COUNT - 1) * DotGap.toPx()
    return glowAround(
        centreX = lit + (groupCentre - lit) * finale,
        spanPx = pitch + (groupWidth - pitch) * finale,
        top = 0f,
        bottom = dot + room * 2f,
        glow = strength,
    )
}

@Composable
internal fun OxytocinLyricsLoadingDots(
    modifier: Modifier = Modifier,
    alignStart: Boolean = false,
) {
    val transition = rememberInfiniteTransition(label = "oxytocinLyricsLoading")
    Row(
        modifier = modifier.then(if (alignStart) Modifier else Modifier.fillMaxWidth()),
        horizontalArrangement = if (alignStart) Arrangement.spacedBy(5.dp) else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 900,
                        delayMillis = index * 150,
                        easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f),
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "oxytocinLyricsLoadingDot$index",
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer {
                        alpha = 0.3f + 0.7f * phase
                        val s = 0.75f + 0.25f * phase
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

// =====================================================================
// Mini Lyrics Ticker (port of Mochy MiniLyricsTicker.kt for bottom pill)
// =====================================================================

private val TickerFontSize = 14.5.sp
private val TickerLineHeight = 19.sp
private const val TICKER_MOTION_SCALE = 14.5f / 30f
private val TickerEdgeFade = 16.dp
private const val SWEEP_KEEP_FRACTION = 0.62f
private const val SLIDE_FOLLOW_SEC = 0.32f
private const val TICKER_DOTS_SCALE = 0.56f
private const val TICKER_UNSUNG_ALPHA = 0.48f

private val TickerLineSpring = spring(
    dampingRatio = 0.86f,
    stiffness = Spring.StiffnessLow,
    visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold,
)
private val TickerFadeSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

@Immutable
internal data class TickerSlot(val kind: Int, val index: Int) {
    companion object {
        const val EMPTY = 0
        const val LINE = 1
        const val GAP = 2
        const val END = 3
        const val LOADING = 4
    }
}

internal fun tickerSlot(lines: List<OxytocinLyricEntry>, positionMs: Long, unsynced: Boolean = false): TickerSlot =
    tickerSlot(lines, OxytocinLyricsTimeline(lines).at(positionMs), unsynced)

internal fun tickerSlot(lines: List<OxytocinLyricEntry>, frame: OxytocinLyricFrame, unsynced: Boolean): TickerSlot {
    if (lines.isEmpty()) return TickerSlot(TickerSlot.EMPTY, -1)
    if (unsynced) return TickerSlot(TickerSlot.LINE, 0)
    frame.referenceTicker?.let { return it }
    if (frame.current >= lines.size) return TickerSlot(TickerSlot.END, lines.lastIndex)
    frame.interlude?.let { return TickerSlot(TickerSlot.GAP, it.afterIndex) }
    frame.primary?.let { return TickerSlot(TickerSlot.LINE, it) }
    if (frame.current >= 0) return TickerSlot(TickerSlot.END, frame.current)
    return TickerSlot(TickerSlot.EMPTY, -1)
}

@Composable
internal fun OxytocinMiniLyricsTicker(
    parsedLyrics: OxytocinParsedLyrics,
    lyricFrame: State<OxytocinLyricFrame>,
    timeline: OxytocinLyricsTimeline,
    isLoadingLyrics: Boolean,
    isPlaying: Boolean,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val hdrTuning = rememberLyricsHdrTuning()
    val reducedMotion = LocalOxytocinReducedMotion.current
    val activeHighlightColor = hdrTuning.glyph()
    val bloomHdrGain = hdrTuning.bloomScale

    val lines = parsedLyrics.lines
    val shown by remember(lines, parsedLyrics.unsynced, lyricFrame, isLoadingLyrics) {
        derivedStateOf {
            if (isLoadingLyrics && lines.isEmpty()) TickerSlot(TickerSlot.LOADING, -1)
            else tickerSlot(lines, lyricFrame.value, parsedLyrics.unsynced)
        }
    }
    AnimatedContent(
        targetState = shown,
        transitionSpec = {
            (slideInVertically(TickerLineSpring) { it } + fadeIn(TickerFadeSpring))
                .togetherWith(slideOutVertically(TickerLineSpring) { -it } + fadeOut(TickerFadeSpring))
                .using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.CenterStart,
        label = "oxytocinMiniLyricsTicker",
        modifier = modifier.fillMaxWidth().clipToBounds(),
    ) { current ->
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.fillMaxSize(),
        ) {
            when (current.kind) {
                TickerSlot.LINE, TickerSlot.END -> lines.getOrNull(current.index)?.let { entry ->
                    TickerLineContent(
                        entry = entry,
                        dim = current.kind == TickerSlot.END,
                        lineEndMsVal = timeline.tickerLineEnd(current.index),
                        positionProvider = positionProvider,
                        isPlaying = isPlaying,
                        highlightColor = activeHighlightColor,
                        bloomHdrGain = bloomHdrGain,
                        wordMotion = !reducedMotion,
                        unsynced = parsedLyrics.unsynced,
                    )
                }

                TickerSlot.GAP -> {
                    val interlude = timeline.interludeAfter(current.index) ?: return@Box
                    val startMs = interlude.startMs
                    val endMs = interlude.endMs
                    OxytocinInterludeDots(
                        startMs = startMs,
                        endMs = endMs,
                        positionProvider = positionProvider,
                        alignment = LyricsAlignment.START,
                        horizontalPadding = 0.dp,
                        bloom = !reducedMotion,
                        modifier = Modifier.graphicsLayer {
                            scaleX = TICKER_DOTS_SCALE
                            scaleY = TICKER_DOTS_SCALE
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                    )
                }

                TickerSlot.LOADING -> OxytocinLyricsLoadingDots(alignStart = true)

                else -> Text(
                    text = "Lyrics",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = TickerFontSize,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TickerLineContent(
    entry: OxytocinLyricEntry,
    dim: Boolean,
    lineEndMsVal: Long,
    positionProvider: () -> Long,
    isPlaying: Boolean,
    highlightColor: Color,
    bloomHdrGain: Float,
    wordMotion: Boolean,
    unsynced: Boolean,
) {
    val hdrTuning = rememberLyricsHdrTuning()
    val parts = remember(entry.text, entry.words, entry.syllables) {
        splitBackingVocal(entry.text, entry.syllables ?: entry.words)
    }
    val text = parts.lead.ifBlank { entry.text }
    val words = parts.leadWords
    val karaoke = !dim && !unsynced && !words.isNullOrEmpty() && text.isNotEmpty()

    val probe = remember(entry) { SweepProbe() }
    val viewport = remember { mutableFloatStateOf(0f) }
    val scroll = remember(entry) { mutableFloatStateOf(0f) }

    val playing by rememberUpdatedState(isPlaying)
    LaunchedEffect(entry, karaoke, positionProvider, lineEndMsVal, unsynced) {
        var value = scroll.floatValue
        var velocity = 0f
        var lastMs = -1L
        var lastPosition = Long.MIN_VALUE
        var seekRevision = (positionProvider as? OxytocinPlaybackClock)?.seekRevision
        while (true) {
            var settled = false
            var hasOverflow = false
            val clock = positionProvider as? OxytocinPlaybackClock
            val observed = clock?.changeCount
            withFrameMillis { frameMs ->
                val dt = if (lastMs < 0L) 0.016f else ((frameMs - lastMs) / 1000f).coerceIn(0f, 0.064f)
                lastMs = frameMs
                val overflow = (probe.textWidth - viewport.floatValue).coerceAtLeast(0f)
                hasOverflow = overflow > 0f
                val position = positionProvider()
                val discontinuity = seekRevision != clock?.seekRevision ||
                    (lastPosition != Long.MIN_VALUE && kotlin.math.abs(position - lastPosition) > 250L)
                seekRevision = clock?.seekRevision
                lastPosition = position
                if (position <= entry.time) probe.headX = 0f
                val target = when {
                    overflow <= 0f || unsynced || position <= entry.time -> 0f
                    karaoke && !discontinuity -> (probe.headX - viewport.floatValue * SWEEP_KEEP_FRACTION).coerceIn(0f, overflow)
                    else -> {
                        val span = (lineEndMsVal - entry.time).coerceAtLeast(1L).toFloat()
                        val through = (position - entry.time) / span
                        overflow * smoothstep((through - 0.1f) / 0.75f)
                    }
                }
                if (discontinuity) {
                    value = target
                    velocity = 0f
                }
                val omega = 1f / SLIDE_FOLLOW_SEC
                val y = value - target
                val e = exp(-omega * dt)
                val tmp = (velocity + omega * y) * dt
                value = target + (y + tmp) * e
                velocity = (velocity - omega * tmp) * e
                if (abs(value - target) < 0.05f && abs(velocity) < 1f) {
                    value = target
                    velocity = 0f
                    settled = true
                }
                if (value != scroll.floatValue) scroll.floatValue = value
            }
            if (settled && !hasOverflow) {
                lastMs = -1L
                snapshotFlow { viewport.floatValue > 0f && probe.textWidth > viewport.floatValue }.first { it }
            } else if (settled && !playing) {
                lastMs = -1L
                if (clock != null && observed != null) clock.awaitChange(observed) else delay(180L)
            }
        }
    }

    val fadeCache = remember { TickerFadeCache() }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport.floatValue = it.width.toFloat() }
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = if (probe.textWidth > size.width) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                val overflow = (probe.textWidth - size.width).coerceAtLeast(0f)
                if (overflow <= 0f) return@drawWithContent
                val fade = TickerEdgeFade.toPx()
                val left = (scroll.floatValue / fade).coerceIn(0f, 1f)
                val right = ((overflow - scroll.floatValue) / fade).coerceIn(0f, 1f)
                val edge = (fade / size.width).coerceIn(0f, 0.5f)
                drawRect(
                    brush = fadeCache.brush(left, right, edge),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Box(
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -scroll.floatValue },
        ) {
            val karaokeWords = words
            if (karaoke && !karaokeWords.isNullOrEmpty()) {
                KaraokeSweepText(
                    text = text,
                    words = karaokeWords,
                    positionProvider = positionProvider,
                    waveAmplitudeProvider = { if (wordMotion) 1f else 0f },
                    riseAmplitudeProvider = { if (wordMotion) 1f else 0f },
                    baseColor = { hdrTuning.diffuseWhite.copy(alpha = TICKER_UNSUNG_ALPHA) },
                    highlightColor = { highlightColor },
                    fontSize = TickerFontSize,
                    lineHeight = TickerLineHeight,
                    bloomHdrGain = bloomHdrGain,
                    wordMotion = wordMotion,
                    singleLine = true,
                    motionScale = TICKER_MOTION_SCALE,
                    probe = probe,
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = TickerFontSize,
                        lineHeight = TickerLineHeight,
                        letterSpacing = (-0.1).sp,
                    ).withLetterMotionFeatures(wordMotion),
                    fontWeight = FontWeight.Bold,
                    color = if (dim) hdrTuning.secondaryWhite.copy(alpha = 0.55f) else highlightColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { probe.textWidth = it.size.width.toFloat() },
                )
            }
        }
    }
}

private class TickerFadeCache {
    private var lastLeft = Float.NaN
    private var lastRight = Float.NaN
    private var lastEdge = Float.NaN
    private var cached: Brush? = null

    fun brush(left: Float, right: Float, edge: Float): Brush {
        val prev = cached
        if (prev != null && abs(left - lastLeft) < 0.005f && abs(right - lastRight) < 0.005f && abs(edge - lastEdge) < 0.005f) {
            return prev
        }
        lastLeft = left
        lastRight = right
        lastEdge = edge
        return Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 1f - left),
            edge to Color.Black,
            1f - edge to Color.Black,
            1f to Color.Black.copy(alpha = 1f - right),
        ).also { cached = it }
    }
}

internal fun smoothstep(edge: Float): Float {
    val t = edge.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
