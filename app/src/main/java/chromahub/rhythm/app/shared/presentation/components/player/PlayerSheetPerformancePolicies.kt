/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import kotlin.math.roundToInt

/**
 * Pure policies governing full-player composition gating, sheet geometry transitions,
 * and zero-recomposition staggered layer calculations.
 */
object FullPlayerCompositionPolicy {

    const val SHEET_VISIBLE_THRESHOLD = 0.015f
    const val MINI_FADE_END_FRACTION = 0.25f
    const val EXPANDED_FADE_START_FRACTION = 0.20f
    const val BACK_HANDLER_ACTIVE_FRACTION = 0.50f

    /**
     * Returns true when the expanded full-player subtree should participate in rendering
     * or stay warm once expanded at least once for the current session.
     */
    fun shouldComposeExpandedContent(
        expansionFraction: Float,
        isExpanded: Boolean,
        wasPreviouslyExpanded: Boolean
    ): Boolean {
        return isExpanded || wasPreviouslyExpanded || expansionFraction > SHEET_VISIBLE_THRESHOLD
    }

    /**
     * Computes staggered entrance progress in [0f, 1f] cleanly inside a graphics layer
     * without triggering Compose recompositions on each animation frame.
     */
    fun staggeredFraction(fraction: Float, startOffset: Float, span: Float = 0.5f): Float {
        if (span <= 0f) return if (fraction >= startOffset) 1f else 0f
        val normalized = ((fraction - startOffset) / span).coerceIn(0f, 1f)
        return FastOutSlowInEasing.transform(normalized)
    }

    fun miniPlayerAlpha(expansionFraction: Float): Float {
        return (1f - (expansionFraction.coerceIn(0f, 1f) / MINI_FADE_END_FRACTION)).coerceIn(0f, 1f)
    }

    fun expandedPlayerAlpha(expansionFraction: Float): Float {
        return ((expansionFraction.coerceIn(0f, 1f) - EXPANDED_FADE_START_FRACTION) /
            (1f - EXPANDED_FADE_START_FRACTION)).coerceIn(0f, 1f)
    }

    internal fun sheetBottomProgress(expansionFraction: Float): Float {
        // Finish joining the bottom edge when the full-player layer finishes its reveal.
        val p = (expansionFraction / 0.24f).coerceIn(0f, 1f)
        return p * (2f - p)
    }

    fun cornerBlendProgress(expansionFraction: Float): Float {
        return ((expansionFraction.coerceIn(0f, 1f) - 0.75f) / 0.25f).coerceIn(0f, 1f)
    }
}

/**
 * Gates expensive continuous background/backdrop animations while the full player sheet
 * is completely collapsed so scrolling the library stays free of background frame churn.
 */
object FullPlayerRuntimePolicy {

    fun shouldRunAmbientEffects(
        backdropEnabled: Boolean,
        isSheetVisible: Boolean,
        swipeToDismissEnabled: Boolean
    ): Boolean {
        return backdropEnabled && (swipeToDismissEnabled || isSheetVisible)
    }
}

/**
 * Bounded LRU cache of Compose [ComposeRenderEffect] blur instances keyed by quantized
 * blur radius in pixels, avoiding native RenderEffect allocations during sheet drags.
 */
object BlurEffectCache {
    private val cache = object : LruCache<Int, ComposeRenderEffect>(16) {}

    fun getBlur(radiusPx: Float): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val quantized = radiusPx.coerceAtLeast(0.5f).roundToInt()
        cache.get(quantized)?.let { return it }
        val native = RenderEffect.createBlurEffect(
            quantized.toFloat(),
            quantized.toFloat(),
            Shader.TileMode.CLAMP
        )
        val compose = native.asComposeRenderEffect()
        cache.put(quantized, compose)
        return compose
    }
}

/**
 * Suppresses Android stretch overscroll inside full-bleed player sheets where stretch
 * distorts edge-to-edge artwork and backdrop shaders.
 */
@Composable
fun WithoutPlatformOverscroll(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
        content()
    }
}

/**
 * Pure geometry helpers driving the continuous shared-bounds morph from the floating
 * mini-player capsule and thumbnail into the full-screen player shell and hero cover.
 */
object PlayerMorphGeometry {

    data class MorphRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val cornerRadius: Float,
    ) {
        val width: Float get() = (right - left).coerceAtLeast(0f)
        val height: Float get() = (bottom - top).coerceAtLeast(0f)
        val centerX: Float get() = (left + right) * 0.5f
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    data class UniformCropArtTransform(
        val translationX: Float,
        val translationY: Float,
        val scale: Float,
        val clipWidthRatio: Float,
        val clipHeightRatio: Float,
        val cornerRadiusPx: Float,
        val overlayAlpha: Float,
    )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun easePhysical(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return 1f - (1f - x) * (1f - x) * (1f - x)
    }

    internal fun clampOutlineBottom(bottom: Float, top: Float, layerHeight: Float): Float {
        // Leave up to one pixel for the outline when the shell reaches the layer edge.
        val minimumBottom = (top + 1f).coerceAtMost(layerHeight)
        return bottom.coerceIn(minimumBottom, layerHeight)
    }

    /**
     * Interpolates the player container shell smoothly from [collapsed] capsule into [expanded] full screen.
     */
    fun interpolateShell(
        collapsed: MorphRect,
        expanded: MorphRect,
        fraction: Float,
    ): MorphRect {
        val p = fraction.coerceIn(0f, 1f)
        val e = lerp(p, easePhysical(p), 0.35f)
        return MorphRect(
            left = lerp(collapsed.left, expanded.left, e),
            top = lerp(collapsed.top, expanded.top, p),
            right = lerp(collapsed.right, expanded.right, e),
            bottom = lerp(collapsed.bottom, expanded.bottom, e),
            cornerRadius = lerp(collapsed.cornerRadius, expanded.cornerRadius, p * p),
        )
    }

    /**
     * Computes GPU transform placing a single artwork layer laid out at [heroArt] onto the
     * interpolated path from [miniArt] (`fraction = 0f`) to [heroArt] (`fraction = 1f`),
     * preserving uniform crop aspect ratio via symmetric pre-scale clip ratios.
     */
    fun interpolateArtworkTransform(
        miniArt: MorphRect,
        heroArt: MorphRect,
        fraction: Float,
    ): UniformCropArtTransform {
        val p = fraction.coerceIn(0f, 1f)
        val curCx = lerp(miniArt.centerX, heroArt.centerX, p)
        val curCy = lerp(miniArt.centerY, heroArt.centerY, p)
        val curW = lerp(miniArt.width.coerceAtLeast(1f), heroArt.width.coerceAtLeast(1f), p)
        val curH = lerp(miniArt.height.coerceAtLeast(1f), heroArt.height.coerceAtLeast(1f), p)
        val heroW = heroArt.width.coerceAtLeast(1f)
        val heroH = heroArt.height.coerceAtLeast(1f)
        val scale = maxOf(curW / heroW, curH / heroH).coerceIn(0.05f, 4f)
        val clipWidthRatio = (curW / (heroW * scale)).coerceIn(0.05f, 1f)
        val clipHeightRatio = (curH / (heroH * scale)).coerceIn(0.05f, 1f)
        val cornerPx = lerp(miniArt.cornerRadius, heroArt.cornerRadius, p)
        val dissolve = if (p <= 0.82f) 1f else (1f - (p - 0.82f) / 0.16f).coerceIn(0f, 1f)
        return UniformCropArtTransform(
            translationX = curCx - heroArt.centerX,
            translationY = curCy - heroArt.centerY,
            scale = scale,
            clipWidthRatio = clipWidthRatio,
            clipHeightRatio = clipHeightRatio,
            cornerRadiusPx = cornerPx,
            overlayAlpha = dissolve,
        )
    }
}
