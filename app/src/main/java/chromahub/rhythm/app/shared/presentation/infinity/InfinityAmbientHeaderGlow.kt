/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

private const val GLOW_STOP_COUNT = 24

/** A soft, color-space-safe glow drawn behind the screen header. */
@Composable
fun InfinityAmbientHeaderGlow(
    modifier: Modifier = Modifier,
    leftColor: Color? = null,
    rightColor: Color? = null,
    depth: Dp = 280.dp,
    peakAlpha: Float = 0.24f,
    pulse: (() -> Float)? = null,
    visibility: () -> Float = { 1f },
) {
    val palette = InfinityTokens.palette()
    val animLeft by animateColorAsState(
        targetValue = leftColor ?: if (palette.isDark) Color(0xFF3E4A8F) else Color(0xFFAEB8F2),
        animationSpec = tween(680),
        label = "inf_glow_left",
    )
    val animRight by animateColorAsState(
        targetValue = rightColor ?: if (palette.isDark) Color(0xFF563268) else Color(0xFFD6B8E8),
        animationSpec = tween(680),
        label = "inf_glow_right",
    )

    Spacer(
        modifier = modifier
            .height(depth)
            .graphicsLayer {
                val vis = visibility().coerceIn(0f, 1f)
                val p = pulse?.invoke()?.coerceIn(0f, 1f)
                alpha = if (p != null) (vis * (0.12f + p * 0.52f)).coerceIn(0f, 0.72f)
                    else (vis * peakAlpha).coerceIn(0f, 1f)
                val scale = 1f + (p ?: 0f) * 0.16f
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                fun stops(color: Color, intensity: Float): Array<Pair<Float, Color>> =
                    Array(GLOW_STOP_COUNT) { index ->
                        val position = index.toFloat() / (GLOW_STOP_COUNT - 1)
                        val remaining = 1f - position
                        val smooth = remaining * remaining * (3f - 2f * remaining)
                        position to color.copy(alpha = color.alpha * intensity * smooth)
                    }
                val radius = max(1f, max(size.width * 0.72f, size.height))
                val left = Brush.radialGradient(
                    colorStops = stops(animLeft, 1f),
                    center = Offset(size.width * 0.14f, 0f),
                    radius = radius,
                )
                val right = Brush.radialGradient(
                    colorStops = stops(animRight, 0.88f),
                    center = Offset(size.width * 0.88f, 0f),
                    radius = radius,
                )
                onDrawBehind {
                    drawRect(left)
                    drawRect(right)
                }
            },
    )
}
