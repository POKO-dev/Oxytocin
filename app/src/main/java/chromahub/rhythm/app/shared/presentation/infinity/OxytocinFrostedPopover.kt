/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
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
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(InfinityMotion.fastTween()),
        exit = fadeOut(InfinityMotion.fastTween()),
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = dimAmount))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
    }
    if (anchor == null) {
        FrostedPopoverPanel(
            visible, hazeState, quickActionsTint, modifier,
            origin = TransformOrigin(0.86f, 0f),
            maxWidth = 300.dp,
            maxHeight = 480.dp,
            content = content,
        )
    } else {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            var position by remember { mutableStateOf(Offset.Zero) }
            Box(Modifier.fillMaxSize().onGloballyPositioned { position = it.positionInWindow() })
            val density = LocalDensity.current
            val gutter = 12.dp
            val panelWidth = (maxWidth - gutter * 2).coerceIn(1.dp, 336.dp)
            val anchorCenter = with(density) { (anchor.center.x - position.x).toDp() }
            val anchorBottom = with(density) { (anchor.bottom - position.y).toDp() }
            val anchorTop = with(density) { (anchor.top - position.y).toDp() }
            val x = (anchorCenter - panelWidth * 0.84f)
                .coerceIn(gutter, (maxWidth - panelWidth - gutter).coerceAtLeast(gutter))
            val above = anchorTop - gutter * 2
            val below = maxHeight - anchorBottom - gutter * 2
            val opensBelow = below >= 260.dp || below >= above
            val height = (if (opensBelow) below else above).coerceIn(1.dp, 480.dp)
            val y = if (opensBelow) (anchorBottom + gutter).coerceAtLeast(gutter) else anchorTop - gutter - maxHeight
            val pivot = ((anchorCenter - x) / panelWidth).coerceIn(0f, 1f)
            FrostedPopoverPanel(
                visible, hazeState, quickActionsTint,
                modifier = Modifier.align(if (opensBelow) AbsoluteAlignment.TopLeft else AbsoluteAlignment.BottomLeft)
                    .absoluteOffset(x = x, y = y),
                origin = TransformOrigin(pivot, if (opensBelow) 0f else 1f),
                maxWidth = panelWidth,
                maxHeight = height,
                content = content,
            )
        }
    }
}

@Composable
private fun FrostedPopoverPanel(
    visible: Boolean,
    hazeState: HazeState,
    quickActionsTint: Color?,
    modifier: Modifier,
    origin: TransformOrigin,
    maxWidth: Dp,
    maxHeight: Dp,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(InfinityMotion.fastTween()) + scaleIn(
            initialScale = 0.89f,
            animationSpec = InfinityMotion.tactileSpring(),
            transformOrigin = origin,
        ),
        exit = fadeOut(InfinityMotion.fastTween()) + scaleOut(
            targetScale = 0.94f,
            animationSpec = InfinityMotion.fastTween(),
            transformOrigin = origin,
        ),
    ) {
        val reveal = transition.animateFloat(
            transitionSpec = { InfinityMotion.baseTween() },
            label = "popover_contents",
        ) { if (it == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
        val shape = RoundedCornerShape(24.dp)
        val glass = if (quickActionsTint != null) {
            Modifier.oxytocinQuickActionsGlass(shape, hazeState, quickActionsTint)
        } else {
            Modifier.infinitySurfaceModifier(
                variant = InfinitySurfaceVariant.SHEET,
                shape = shape,
                hazeState = hazeState,
            )
        }
        Box(Modifier.widthIn(min = minOf(232.dp, maxWidth), max = maxWidth)
            .pointerInput(Unit) { awaitCancellation() }
            .then(glass)) {
            CompositionLocalProvider(
                LocalInfinityHazeState provides null,
                LocalContentColor provides InfinityTokens.palette().foreground
                    .hdrControlForeground(LocalOxytocinHdrConfig.current),
                LocalTabTitleReveal provides reveal,
            ) {
                Box(Modifier.heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp)
                    .oxytocinTabTitleMotion()) {
                    content()
                }
            }
        }
    }
}
