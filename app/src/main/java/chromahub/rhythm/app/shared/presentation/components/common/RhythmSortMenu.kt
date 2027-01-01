/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPopoverChoice
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole

data class RhythmSortOption(
    val key: String,
    val label: String,
    val icon: MaterialSymbolIcon? = null
)

val RhythmSortMenuShape = RoundedCornerShape(24.dp)
val RhythmSortMenuElevation = 0.dp

@Composable
fun RhythmSortMenuContent(
    selectedKey: String,
    isAscending: Boolean,
    options: List<RhythmSortOption>,
    onKeySelected: (String) -> Unit,
    onDirectionToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OxytocinSortRow(
            label = context.getString(if (isAscending) R.string.sort_order_ascending else R.string.sort_order_descending),
            icon = if (isAscending) RhythmIcons.ArrowUpward else RhythmIcons.ArrowDownward,
            selected = false,
            onClick = { onDirectionToggled(!isAscending) },
        )
        RhythmSortOptionList(selectedKey = selectedKey, options = options, onKeySelected = onKeySelected)
    }
}

@Composable
fun RhythmSortOptionList(
    selectedKey: String,
    options: List<RhythmSortOption>,
    onKeySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { option ->
            OxytocinSortRow(
                label = option.label,
                icon = option.icon,
                selected = option.key == selectedKey,
                onClick = { onKeySelected(option.key) },
            )
        }
    }
}

@Composable
private fun OxytocinSortRow(
    label: String,
    icon: MaterialSymbolIcon?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val rowSelected = selected
    val targetRowBg = if (selected) {
        if (palette.isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f)
    } else Color.Transparent
    val rowBg by animateHdrColorAsState(
        targetValue = targetRowBg,
        animationSpec = tween(180, easing = InfinityMotion.EasePhysical),
        label = "sort_row_bg",
    )
    val targetContentColor = when {
        selected && hdr.uiHdrActive -> palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
        selected -> palette.foreground
        else -> palette.foreground.copy(alpha = 0.88f)
    }
    val contentColor by animateHdrColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(180, easing = InfinityMotion.EasePhysical),
        label = "sort_row_fg",
    )
    val targetIconTint = when {
        selected && hdr.uiHdrActive -> palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        selected -> palette.accent
        else -> palette.foreground.copy(alpha = 0.82f)
    }
    val iconTint by animateHdrColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(180, easing = InfinityMotion.EasePhysical),
        label = "sort_row_icon",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(rowBg)
            .oxytocinPopoverChoice(onClick = onClick)
            .infinityPress(interactionSource = interaction, pressedScale = 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { this.selected = rowSelected }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150, easing = InfinityMotion.EasePhysical)) +
                slideInHorizontally(tween(180, easing = InfinityMotion.EasePhysical)) { it / 2 } +
                scaleIn(initialScale = 0.72f, animationSpec = tween(190, easing = InfinityMotion.EasePhysical)),
            exit = fadeOut(tween(110, easing = InfinityMotion.EaseExit)) +
                slideOutHorizontally(tween(120, easing = InfinityMotion.EaseExit)) { it / 2 } +
                scaleOut(targetScale = 0.72f, animationSpec = tween(120, easing = InfinityMotion.EaseExit)),
        ) {
            val checkBlur by transition.animateFloat(
                transitionSpec = { tween(180, easing = InfinityMotion.EasePhysical) },
                label = "sort_check_blur",
            ) { state ->
                if (state == EnterExitState.Visible) 0f else 1f
            }
            val reducedMotion = LocalOxytocinReducedMotion.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                        checkBlur * 3.5.dp.toPx()
                    } else 0f
                    renderEffect = if (b > 0.25f) {
                        OxytocinMotionBlurCache.isotropicDecal(b)
                    } else null
                },
            ) {
                Spacer(Modifier.width(8.dp))
                Icon(imageVector = RhythmIcons.Check, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
        }
    }
}
