/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OxytocinAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    iconContentColor: Color = Color.Unspecified,
    titleContentColor: Color = Color.Unspecified,
    textContentColor: Color = Color.Unspecified,
) {
    val palette = InfinityTokens.palette()
    val reducedMotion = LocalOxytocinReducedMotion.current
    val enterAnim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reducedMotion) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!reducedMotion) {
            enterAnim.animateTo(1f, InfinityMotion.dialogSpring())
        } else {
            enterAnim.snapTo(1f)
        }
    }
    CompositionLocalProvider(LocalInfinityHazeState provides null) {
        Dialog(onDismissRequest = onDismissRequest) {
            SyncDialogWindowHdrMode()
            InfinitySurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = enterAnim.value
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.95f + 0.05f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * 6.dp.toPx()
                    },
                variant = InfinitySurfaceVariant.SHEET,
                shape = shape,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (icon != null) {
                        Box(Modifier.align(Alignment.Start)) {
                            CompositionLocalProvider(
                                LocalContentColor provides (iconContentColor.takeIf { it != Color.Unspecified } ?: palette.foreground),
                                content = icon,
                            )
                        }
                    }
                    if (title != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides (titleContentColor.takeIf { it != Color.Unspecified } ?: palette.foreground),
                        ) {
                            OxytocinOverlayTextMotion {
                                Box(Modifier.oxytocinTabTitleMotion()) {
                                    ProvideTextStyle(MaterialTheme.typography.titleLarge, content = title)
                                }
                            }
                        }
                    }
                    if (text != null) {
                        Box(Modifier.weight(1f, fill = false)) {
                            CompositionLocalProvider(
                                LocalContentColor provides (textContentColor.takeIf { it != Color.Unspecified } ?: palette.mutedForeground),
                            ) {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium, content = text)
                            }
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}
