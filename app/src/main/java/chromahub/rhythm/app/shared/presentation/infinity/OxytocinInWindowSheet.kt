/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun OxytocinInWindowSheet(
    visible: Boolean,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismiss)
    BackHandler(enabled = visible) { dismiss() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sheetMaxHeight = maxHeight * 0.90f
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(InfinityMotion.fastTween()),
            exit = fadeOut(InfinityMotion.fastTween()),
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismiss,
                ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter).imePadding(),
            enter = slideInVertically(InfinityMotion.tactileSpring()) { it } + fadeIn(InfinityMotion.fastTween()),
            exit = slideOutVertically(InfinityMotion.fastTween()) { it } + fadeOut(InfinityMotion.fastTween()),
        ) {
            var dragOffset by remember { mutableFloatStateOf(0f) }
            var settleJob by remember { androidx.compose.runtime.mutableStateOf<Job?>(null) }
            val scope = rememberCoroutineScope()
            val titleReveal = transition.animateFloat(
                label = "sheet_title",
                transitionSpec = { InfinityMotion.baseTween() },
            ) { if (it == EnterExitState.Visible) 1f else 0f }
            LaunchedEffect(visible) {
                if (visible) {
                    settleJob?.cancel()
                    dragOffset = 0f
                }
            }
            fun settleSheet() {
                settleJob?.cancel()
                settleJob = scope.launch {
                    Animatable(dragOffset).animateTo(0f, InfinityMotion.tactileSpring()) {
                        dragOffset = value.coerceAtLeast(0f)
                    }
                }
            }
            val palette = InfinityTokens.palette()
            InfinitySurface(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().heightIn(max = sheetMaxHeight)
                    .offset { IntOffset(0, dragOffset.roundToInt()) },
                variant = InfinitySurfaceVariant.SHEET,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                hazeState = hazeState,
            ) {
                CompositionLocalProvider(
                    LocalInfinityHazeState provides null,
                    LocalTabTitleReveal provides titleReveal,
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(32.dp).pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { settleJob?.cancel() },
                                    onDragEnd = {
                                        if (dragOffset >= 72.dp.toPx()) dismiss() else settleSheet()
                                    },
                                    onDragCancel = { settleSheet() },
                                    onVerticalDrag = { change, delta ->
                                        change.consume()
                                        dragOffset = (dragOffset + delta).coerceAtLeast(0f)
                                    },
                                )
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(width = 38.dp, height = 4.dp).background(palette.mutedForeground, CircleShape))
                        }
                        content()
                    }
                }
            }
        }
    }
}
