/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.graphics.Shader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.common.ShimmerBox
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
import chromahub.rhythm.app.util.M3ImageUtils

/**
 * Animated MiniPlayer artwork thumbnail with crisp directional slide, scale, and motion blur on track change.
 */
@Composable
fun MiniPlayerArtwork(
    song: Song?,
    direction: TrackChangeDirection,
    isExpressive: Boolean,
    cornerRadius: Int,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    customShape: Shape? = null
) {
    val artShape = customShape ?: RoundedCornerShape(12.dp)
    val reducedMotion = LocalOxytocinReducedMotion.current

    Surface(
        modifier = modifier.size(size),
        shape = artShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        AnimatedContent(
            targetState = song,
            transitionSpec = {
                MiniPlayerMotion.createTrackTransition(direction, isExpressive)
            },
            label = "miniPlayerArtworkTransition"
        ) { currentSong ->
            val blurAmount by transition.animateFloat(
                transitionSpec = { tween(durationMillis = 210, easing = InfinityMotion.EasePhysical) },
                label = "mini_art_swap_blur",
            ) { state ->
                if (state == EnterExitState.Visible) 0f else 1f
            }
            val artLayerModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val b = if (!reducedMotion && transition.currentState != transition.targetState && blurAmount > 0.02f) {
                        blurAmount * 4.5.dp.toPx()
                    } else 0f
                    renderEffect = if (b > 0.25f) {
                        OxytocinMotionBlurCache.directional(b, 0f, Shader.TileMode.DECAL)
                    } else null
                }

            if (currentSong != null) {
                Box(modifier = artLayerModifier) {
                    ShimmerBox(modifier = Modifier.fillMaxSize())
                    M3ImageUtils.TrackImage(
                        imageUrl = currentSong.artworkUri,
                        trackName = currentSong.title,
                        modifier = Modifier.fillMaxSize(),
                        applyExpressiveShape = false
                    )
                }
            } else {
                Box(
                    modifier = artLayerModifier
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = RhythmIcons.Album,
                        contentDescription = null,
                        modifier = Modifier.size(size * 0.5f),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
