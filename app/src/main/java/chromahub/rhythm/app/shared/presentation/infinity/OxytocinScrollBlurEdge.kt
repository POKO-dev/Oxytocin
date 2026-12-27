/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/** Samples a sibling backdrop using the same blur settings as other app surfaces. */
@Composable
fun OxytocinScrollBlurEdge(hazeState: HazeState, visible: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    InfinitySurface(
        modifier = modifier.fillMaxWidth().height(28.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val mask = Color.White
                drawRect(
                    brush = Brush.verticalGradient(0f to mask, 1f to mask.copy(alpha = 0f)),
                    blendMode = BlendMode.DstIn,
                )
            },
        variant = InfinitySurfaceVariant.CONTROL,
        shape = RoundedCornerShape(0.dp),
        hazeState = hazeState,
        customTint = Color.Transparent,
    ) {}
}
