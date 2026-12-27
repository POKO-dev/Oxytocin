/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.animation.core.EaseIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** Depth and strength are independent of the glass clarity setting. */
@Composable
internal fun Modifier.oxytocinProgressiveBackdropBlur(
    hazeState: HazeState,
    peakRadius: Dp,
    fadeAtStart: Boolean = false,
    strength: () -> Float = { 1f },
): Modifier {
    val window = LocalInfinityHazeWindow.current
    if (!LocalInfinityBlurEnabled.current || (window != null && window !== LocalView.current.rootView)) return this
    val currentStrength = rememberUpdatedState(strength)
    val style = remember(peakRadius, fadeAtStart) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(peakRadius * currentStrength.value().coerceIn(0f, 1f))
            backgroundColor(Color.Transparent)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
            noiseFactor(0f)
            progressive(HazeProgressive.verticalGradient(easing = EaseIn, startIntensity = 1f, endIntensity = 0f))
            mask(
                if (fadeAtStart) {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0f),
                        0.25f to Color.White.copy(alpha = 0.9f),
                        0.75f to Color.White.copy(alpha = 0.36f),
                        1f to Color.White.copy(alpha = 0f),
                    )
                } else {
                    Brush.verticalGradient(
                        0f to Color.White,
                        0.52f to Color.White.copy(alpha = 0.58f),
                        1f to Color.White.copy(alpha = 0f),
                    )
                },
            )
        }
    }
    val hdrBackdrop = LocalOxytocinHdrConfig.current.contentHdrActive
    return hazeBlur(
        input = HazeInput.Sources(state = hazeState),
        style = style,
        performanceMode = if (hdrBackdrop && fadeAtStart) HazePerformanceMode.Quality else null,
    )
}

@Composable
fun OxytocinScrollBlurEdge(
    hazeState: HazeState,
    visible: Boolean,
    modifier: Modifier = Modifier,
    strength: () -> Float = { 1f },
) {
    if (!visible || !LocalInfinityBlurEnabled.current) return
    Box(
        modifier.fillMaxWidth().height(28.dp)
            .oxytocinProgressiveBackdropBlur(hazeState, peakRadius = 22.dp, strength = strength),
    )
}
