/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.common

import chromahub.rhythm.app.shared.presentation.infinity.performInfinityHaptic
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPopoverChoice
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.InfinityHapticKind
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon

/** An action for an overflow menu. */
data class RhythmMenuItem(
    val title: String,
    val icon: Any,
    val iconContainerColor: Color = Color.Transparent,
    val iconTint: Color = Color.Unspecified,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun RhythmGroupedMenuContent(
    items: List<RhythmMenuItem>,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val palette = InfinityTokens.palette()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (item in items) {
            val interaction = remember { MutableInteractionSource() }
            val tint = if (item.isDestructive) palette.danger else palette.foreground
            val shape = RoundedCornerShape(16.dp)
            val activate = {
                performInfinityHaptic(view, InfinityHapticKind.TICK)
                item.onClick()
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clip(shape)
                    .oxytocinPopoverChoice(onClick = activate)
                    .infinityPress(interactionSource = interaction, pressedScale = 0.98f)
                    .clickable(interactionSource = interaction, indication = null, onClick = activate)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val iconModifier = Modifier.size(20.dp)
                when (val icon = item.icon) {
                    is MaterialSymbolIcon -> Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = iconModifier)
                    is ImageVector -> Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = iconModifier)
                }
                Spacer(Modifier.width(12.dp))
                Text(item.title, style = MaterialTheme.typography.bodyMedium, color = tint, modifier = Modifier.weight(1f))
            }
        }
    }
}
