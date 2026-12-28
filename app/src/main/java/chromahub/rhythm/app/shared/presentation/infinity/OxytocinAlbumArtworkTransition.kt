/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.graphics.Shader
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import chromahub.rhythm.app.util.coil.rememberOxytocinCoverRequest
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

@Immutable
data class AlbumArtworkTransitionSpec(
    val albumKey: String,
    val artworkUri: Uri,
    val sourceBounds: Rect,
    val sourceCornerDp: Dp,
    val targetBounds: Rect? = null,
    val nonce: Long = 0L,
)

@Stable
class OxytocinAlbumArtworkTransitionController {
    var activeSpec by mutableStateOf<AlbumArtworkTransitionSpec?>(null)
        private set

    private var seq = 0L

    fun captureSource(
        albumKey: String,
        artworkUri: Uri?,
        boundsInRoot: Rect,
        cornerRadiusDp: Dp = 18.dp,
    ) {
        if (albumKey.isBlank() || artworkUri == null || boundsInRoot.isEmpty) return
        seq++
        activeSpec = AlbumArtworkTransitionSpec(
            albumKey = albumKey,
            artworkUri = artworkUri,
            sourceBounds = boundsInRoot,
            sourceCornerDp = cornerRadiusDp,
            targetBounds = null,
            nonce = seq,
        )
    }

    fun registerTarget(albumKey: String, boundsInRoot: Rect) {
        val current = activeSpec ?: return
        if (current.albumKey != albumKey || boundsInRoot.isEmpty) return
        if (current.targetBounds == boundsInRoot) return
        activeSpec = current.copy(targetBounds = boundsInRoot)
    }

    fun clear(nonce: Long? = null) {
        val current = activeSpec ?: return
        if (nonce == null || current.nonce == nonce) {
            activeSpec = null
        }
    }

    fun cancel() {
        activeSpec = null
    }
}

val LocalAlbumArtworkTransition = compositionLocalOf<OxytocinAlbumArtworkTransitionController?> { null }

/**
 * Overlay rendered above `NavHost` that smoothly carries tapped album artwork from its
 * source card bounds into the Album Detail hero header without altering any layout geometry.
 */
@Composable
fun OxytocinAlbumArtworkTransitionOverlay(
    controller: OxytocinAlbumArtworkTransitionController,
    modifier: Modifier = Modifier,
) {
    val spec = controller.activeSpec ?: return
    val reducedMotion = LocalOxytocinReducedMotion.current
    val target = spec.targetBounds
    val density = LocalDensity.current

    if (reducedMotion) {
        LaunchedEffect(spec.nonce) { controller.clear(spec.nonce) }
        return
    }

    val progress = remember(spec.nonce) { Animatable(0f) }
    val fade = remember(spec.nonce) { Animatable(1f) }

    val hasTarget = target != null
    // Safety timeout in case a route navigation is aborted before registering its target.
    LaunchedEffect(spec.nonce, hasTarget) {
        if (!hasTarget) {
            delay(480L)
            controller.clear(spec.nonce)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        fade.snapTo(1f)
        progress.animateTo(1f, InfinityMotion.pageTravelSpring())
        fade.animateTo(0f, tween(90, easing = InfinityMotion.EaseExit))
        controller.clear(spec.nonce)
    }

    val dest = target ?: return
    val src = spec.sourceBounds
    val dxTotal = dest.center.x - src.center.x
    val dyTotal = dest.center.y - src.center.y

    val srcW = src.width.coerceAtLeast(1f)
    val srcH = src.height.coerceAtLeast(1f)
    val destW = dest.width.coerceAtLeast(1f)
    val destH = dest.height.coerceAtLeast(1f)

    Box(modifier = modifier.fillMaxSize()) {
        val currentW = lerp(srcW, destW, progress.value)
        val currentH = lerp(srcH, destH, progress.value)
        val widthDp = with(density) { currentW.toDp() }
        val heightDp = with(density) { currentH.toDp() }

        AsyncImage(
            model = rememberOxytocinCoverRequest(
                artwork = spec.artworkUri,
                originalSize = true,
                crossfadeMillis = 0,
            ),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = widthDp, height = heightDp)
                .graphicsLayer {
                    val t = progress.value.coerceIn(0f, 1.05f)
                    translationX = lerp(src.left, dest.left, t)
                    translationY = lerp(src.top, dest.top, t)
                    alpha = fade.value
                    val cornerPx = with(density) { lerp(spec.sourceCornerDp.toPx(), 0f, t.coerceIn(0f, 1f)) }
                    clip = cornerPx > 0.5f
                    shape = RoundedCornerShape(with(density) { cornerPx.coerceAtLeast(0f).toDp() })

                    val speed = if (progress.isRunning) progress.velocity else 0f
                    val (bx, by) = OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
                        velocityXPxPerSec = dxTotal * speed * 0.65f,
                        velocityYPxPerSec = dyTotal * speed * 0.65f,
                        density = this.density,
                        maxBlurDp = 2.4f,
                        reducedMotion = reducedMotion,
                    )
                    renderEffect = OxytocinMotionBlurCache.directional(bx, by, Shader.TileMode.CLAMP)
                },
        )
    }
}
