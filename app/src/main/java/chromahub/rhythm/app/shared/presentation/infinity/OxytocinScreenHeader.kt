/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import dev.chrisbanes.haze.HazeState

val OxytocinHeaderBarHeight: Dp = 56.dp
val OxytocinHeaderHorizontalPad: Dp = 16.dp
val OxytocinHeaderIconSize: Dp = 40.dp

@Composable
fun OxytocinHeaderIconButton(
    icon: MaterialSymbolIcon,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    customTint: Color? = null,
    tint: Color? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = OxytocinHeaderIconSize,
    iconSize: Dp = 19.dp,
) = OxytocinHeaderIconButtonAny(
    icon = icon,
    contentDescription = contentDescription,
    onClick = onClick,
    modifier = modifier,
    hazeState = hazeState,
    customTint = customTint,
    tint = tint,
    active = active,
    enabled = enabled,
    size = size,
    iconSize = iconSize,
)

@Composable
fun OxytocinHeaderIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    customTint: Color? = null,
    tint: Color? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = OxytocinHeaderIconSize,
    iconSize: Dp = 19.dp,
) = OxytocinHeaderIconButtonAny(
    icon = icon,
    contentDescription = contentDescription,
    onClick = onClick,
    modifier = modifier,
    hazeState = hazeState,
    customTint = customTint,
    tint = tint,
    active = active,
    enabled = enabled,
    size = size,
    iconSize = iconSize,
)

@Composable
private fun OxytocinHeaderIconButtonAny(
    icon: Any,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    customTint: Color? = null,
    tint: Color? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = OxytocinHeaderIconSize,
    iconSize: Dp = 19.dp,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedTint = when {
        active && hdr.uiHdrActive -> palette.primary.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        active -> palette.primary
        customTint != null -> customTint
        else -> palette.fillBar
    }
    val resolvedIconTint = when {
        tint != null -> tint
        active -> palette.onPrimary
        else -> palette.foreground
    }
    InfinitySurface(
        variant = InfinitySurfaceVariant.PILL,
        shape = CircleShape,
        hazeState = if (active) null else hazeState,
        customTint = resolvedTint,
        borderWidth = 0.dp,
        modifier = modifier
            .size(size)
            .oxytocinPillPhysics(
                interactionSource = interactionSource,
                shape = CircleShape,
                enabled = enabled,
                pressedScale = 0.94f,
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            when (icon) {
                is MaterialSymbolIcon -> Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(iconSize),
                )
                is ImageVector -> Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
fun BoxScope.OxytocinTopProgressiveBlurOverlay(
    hazeState: HazeState,
    visible: Boolean,
    modifier: Modifier = Modifier,
    extraHeight: Dp = 22.dp,
    progressiveEnabled: Boolean = true,
    strength: () -> Float = { 1f },
) {
    if (!visible) return
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blurEnabled = LocalInfinityBlurEnabled.current
    if (progressiveEnabled && blurEnabled) {
        Box(
            modifier = modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarsTop + OxytocinHeaderBarHeight + extraHeight)
                .oxytocinProgressiveBackdropBlur(
                    hazeState = hazeState,
                    peakRadius = 24.dp,
                    strength = strength,
                ),
        )
    } else {
        val bg = InfinityTokens.palette().background
        val clearBg = bg.hdrTransparent()
        Box(
            modifier = modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarsTop + OxytocinHeaderBarHeight + extraHeight.coerceAtMost(18.dp))
                .graphicsLayer { alpha = strength().coerceIn(0f, 1f) }
                .background(
                    Brush.verticalGradient(
                        colorStops = hdrGradientStops(
                            0f to bg.copy(alpha = 0.92f),
                            0.56f to bg.copy(alpha = 0.62f),
                            1f to clearBg,
                        ),
                    ),
                ),
        )
    }
}

@Composable
fun BoxScope.OxytocinFloatingTopHeader(
    title: String,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    onBackClick: () -> Unit = {},
    hazeState: HazeState? = null,
    showTitle: Boolean = true,
    titleAlpha: () -> Float = { 1f },
    horizontalPadding: Dp = OxytocinHeaderHorizontalPad,
    backButtonTint: Color? = null,
    backButtonIconTint: Color? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = InfinityTokens.palette()
    Row(
        modifier = modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .statusBarsPadding()
            .height(OxytocinHeaderBarHeight)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showBackButton) {
            OxytocinHeaderIconButton(
                icon = RhythmIcons.Back,
                contentDescription = stringResource(R.string.cd_back),
                onClick = onBackClick,
                hazeState = hazeState,
                customTint = backButtonTint,
                tint = backButtonIconTint,
            )
        }
        leadingContent?.invoke()
        if (showTitle && title.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = titleAlpha().coerceIn(0f, 1f) },
                contentAlignment = Alignment.CenterStart,
            ) {
                OxytocinBlurAnimatedText(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = palette.foreground,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}
