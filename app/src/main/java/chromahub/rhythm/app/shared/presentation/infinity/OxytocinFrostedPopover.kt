/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.awaitCancellation

/** Draws above a sibling Haze source in the same window. */
@Composable
internal fun BoxScope.OxytocinFrostedPopover(
    visible: Boolean,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    quickActionsTint: Color? = null,
    anchor: Rect? = null,
    dimAmount: Float = 0f,
    content: @Composable () -> Unit,
) {
    val transitionState = remember { MutableTransitionState(visible) }
    transitionState.targetState = visible
    // Early-exit when completely hidden so closed popovers cost zero layout/recomposition per scroll frame.
    if (!transitionState.currentState && !transitionState.targetState) {
        return
    }

    BackHandler(enabled = visible, onBack = onDismiss)
    val scrimDim by animateFloatAsState(
        targetValue = if (visible) dimAmount else 0f,
        animationSpec = tween(durationMillis = if (visible) 170 else 130, easing = InfinityMotion.EasePhysical),
        label = "popover_scrim_dim",
    )
    if (visible || scrimDim > 0.005f) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = scrimDim))
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else Modifier
                ),
        )
    }
    if (anchor == null) {
        FrostedPopoverPanel(
            transitionState = transitionState,
            hazeState = hazeState,
            quickActionsTint = quickActionsTint,
            modifier = modifier,
            origin = TransformOrigin(0.86f, 0f),
            opensBelow = true,
            maxWidth = 272.dp,
            maxHeight = 460.dp,
            content = content,
        )
    } else {
        val view = LocalView.current
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeInsets = WindowInsets.safeDrawing
        val initialPos = remember(view, density, layoutDirection, safeInsets) {
            val loc = IntArray(2)
            view.getLocationInWindow(loc)
            Offset(
                loc[0].toFloat() + safeInsets.getLeft(density, layoutDirection).toFloat(),
                loc[1].toFloat() + safeInsets.getTop(density).toFloat(),
            )
        }
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            var position by remember { mutableStateOf(initialPos) }
            Box(
                Modifier.fillMaxSize().onGloballyPositioned {
                    val next = it.positionInWindow()
                    if (next != position) position = next
                },
            )
            val gutter = 12.dp
            val panelWidth = (maxWidth - gutter * 2).coerceIn(1.dp, 272.dp)
            val anchorLeft = with(density) { (anchor.left - position.x).toDp() }
            val anchorRight = with(density) { (anchor.right - position.x).toDp() }
            val anchorCenter = with(density) { (anchor.center.x - position.x).toDp() }
            val anchorBottom = with(density) { (anchor.bottom - position.y).toDp() }
            val anchorTop = with(density) { (anchor.top - position.y).toDp() }
            val maxX = (maxWidth - panelWidth - gutter).coerceAtLeast(gutter)
            val opensRightAligned = anchorCenter >= maxWidth * 0.45f
            val above = anchorTop - gutter * 2
            val below = maxHeight - anchorBottom - gutter * 2
            val opensBelow = below >= 220.dp || below >= above
            val height = (if (opensBelow) below else above).coerceIn(1.dp, 460.dp)
            val y = if (opensBelow) (anchorBottom + 6.dp).coerceAtLeast(gutter) else (anchorTop - 6.dp - maxHeight)
            val x: Dp
            val pivot: Float
            val alignment: Alignment
            if (opensRightAligned) {
                val targetRight = anchorRight.coerceIn(minOf(panelWidth + gutter, maxWidth - gutter), maxWidth - gutter)
                x = -(maxWidth - targetRight).coerceAtLeast(gutter)
                pivot = (1f - ((targetRight - anchorCenter) / panelWidth)).coerceIn(0f, 1f)
                alignment = if (opensBelow) AbsoluteAlignment.TopRight else AbsoluteAlignment.BottomRight
            } else {
                x = anchorLeft.coerceIn(gutter, maxX)
                pivot = ((anchorCenter - x) / panelWidth).coerceIn(0f, 1f)
                alignment = if (opensBelow) AbsoluteAlignment.TopLeft else AbsoluteAlignment.BottomLeft
            }
            FrostedPopoverPanel(
                transitionState = transitionState,
                hazeState = hazeState,
                quickActionsTint = quickActionsTint,
                modifier = Modifier
                    .align(alignment)
                    .absoluteOffset(x = x, y = y),
                origin = TransformOrigin(pivot, if (opensBelow) 0f else 1f),
                opensBelow = opensBelow,
                maxWidth = panelWidth,
                maxHeight = height,
                content = content,
            )
        }
    }
}

@Composable
private fun FrostedPopoverPanel(
    transitionState: MutableTransitionState<Boolean>,
    hazeState: HazeState,
    quickActionsTint: Color?,
    modifier: Modifier,
    origin: TransformOrigin,
    opensBelow: Boolean,
    maxWidth: Dp,
    maxHeight: Dp,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visibleState = transitionState,
        modifier = modifier,
        enter = fadeIn(tween(durationMillis = 170, easing = InfinityMotion.EasePhysical)) +
            slideInVertically(
                animationSpec = InfinityMotion.dialogSpring(),
                initialOffsetY = { if (opensBelow) -10 else 10 },
            ) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = InfinityMotion.dialogSpring(),
                transformOrigin = origin,
            ),
        exit = fadeOut(tween(durationMillis = 130, easing = InfinityMotion.EaseExit)) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 140, easing = InfinityMotion.EaseExit),
                targetOffsetY = { if (opensBelow) -8 else 8 },
            ) +
            scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(durationMillis = 140, easing = InfinityMotion.EaseExit),
                transformOrigin = origin,
            ),
    ) {
        val reveal = transition.animateFloat(
            transitionSpec = { InfinityMotion.readingTween(210) },
            label = "popover_contents_reveal",
        ) { state ->
            if (state == EnterExitState.Visible) 1f else 0f
        }
        val reducedMotion = LocalOxytocinReducedMotion.current
        val palette = InfinityTokens.palette()
        val hdr = LocalOxytocinHdrConfig.current
        val enhancedTextures = LocalEnhancedTexturesEnabled.current
        val shape = RoundedCornerShape(26.dp)
        val neutralSmokedTint = if (palette.isDark) {
            Color(0xFF14161D).copy(alpha = if (enhancedTextures) 0.72f else 0.92f)
        } else {
            Color(0xFFF6F7FA).copy(alpha = if (enhancedTextures) 0.84f else 0.95f)
        }
        val rimBase = if (palette.isDark) Color.White.copy(alpha = if (enhancedTextures) 0.16f else 0.08f)
        else Color.Black.copy(alpha = if (enhancedTextures) 0.08f else 0.06f)
        val rimColor = if (enhancedTextures && hdr.uiHdrActive) {
            rimBase.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr)
        } else {
            rimBase
        }
        val glass = if (quickActionsTint != null) {
            Modifier.oxytocinQuickActionsGlass(shape, hazeState, quickActionsTint)
        } else {
            Modifier.infinitySurfaceModifier(
                variant = InfinitySurfaceVariant.SHEET,
                shape = shape,
                hazeState = hazeState,
                customTint = neutralSmokedTint,
                borderWidth = 0.dp,
            )
        }
        Box(
            Modifier
                .widthIn(min = minOf(216.dp, maxWidth), max = maxWidth)
                .graphicsLayer {
                    val unsettled = (1f - reveal.value).coerceIn(0f, 1f)
                    val blurY = if (!reducedMotion && transition.currentState != transition.targetState) {
                        unsettled * 4.5.dp.toPx()
                    } else 0f
                    renderEffect = if (blurY > 0.25f) {
                        OxytocinMotionBlurCache.directional(0f, blurY, Shader.TileMode.DECAL)
                    } else null
                }
                .pointerInput(Unit) { awaitCancellation() }
                .then(glass)
                .border(0.75.dp, rimColor, shape),
        ) {
            CompositionLocalProvider(
                LocalInfinityHazeState provides null,
                LocalContentColor provides palette.foreground,
                LocalTabTitleReveal provides reveal,
            ) {
                Box(
                    Modifier
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                        .oxytocinTabTitleMotion(),
                ) {
                    content()
                }
            }
        }
    }
}
