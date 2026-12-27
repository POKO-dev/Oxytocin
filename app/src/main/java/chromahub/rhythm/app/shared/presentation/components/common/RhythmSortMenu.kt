/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.common

import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.hdrControlForeground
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress

data class RhythmSortOption(
    val key: String,
    val label: String,
    val icon: MaterialSymbolIcon? = null
)

val RhythmSortMenuShape = RoundedCornerShape(22.dp)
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
    val foreground = palette.foreground.hdrControlForeground(LocalOxytocinHdrConfig.current)
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val rowSelected = selected
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) palette.fillControl else androidx.compose.ui.graphics.Color.Transparent)
            .infinityPress(interactionSource = interaction, pressedScale = 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { this.selected = rowSelected }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = foreground, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = foreground,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(imageVector = RhythmIcons.Check, contentDescription = null, tint = foreground, modifier = Modifier.size(19.dp))
        }
    }
}
