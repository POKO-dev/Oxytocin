/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/** Draws above a sibling Haze source in the same window. */
@Composable
internal fun BoxScope.OxytocinFrostedPopover(
    visible: Boolean,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    quickActionsTint: Color? = null,
    content: @Composable () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    if (visible) {
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        )
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(InfinityMotion.fastTween()) + scaleIn(
            initialScale = 0.96f,
            animationSpec = InfinityMotion.tactileSpring(),
            transformOrigin = TransformOrigin(0.86f, 0f),
        ),
        exit = fadeOut(InfinityMotion.fastTween()) + scaleOut(
            targetScale = 0.96f,
            animationSpec = InfinityMotion.fastTween(),
            transformOrigin = TransformOrigin(0.86f, 0f),
        ),
    ) {
        val shape = RoundedCornerShape(22.dp)
        val glass = if (quickActionsTint != null) {
            Modifier.oxytocinQuickActionsGlass(shape, hazeState, quickActionsTint)
        } else {
            Modifier.infinitySurfaceModifier(
                variant = InfinitySurfaceVariant.SHEET,
                shape = shape,
                hazeState = hazeState,
            )
        }
        Box(Modifier.widthIn(min = 232.dp, max = 300.dp).then(glass)) {
            CompositionLocalProvider(
                LocalInfinityHazeState provides null,
                LocalContentColor provides InfinityTokens.palette().foreground,
            ) {
                Box(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
                    content()
                }
            }
        }
    }
}
