/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val LocalInsideSettingsPanel = compositionLocalOf { false }

/** Uses the settings backdrop for each top-level panel and keeps nested content flat. */
@Composable
internal fun OxytocinSettingsPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    selected: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isSelected = selected
    val palette = InfinityTokens.palette()
    val shape = RoundedCornerShape(22.dp)
    val selectionSemantics = if (isSelected == null) Modifier else Modifier.semantics {
        this.selected = isSelected
    }
    val actionable = if (onClick == null) selectionSemantics else selectionSemantics
        .infinityPress(interactionSource = interaction, pressedScale = 0.985f)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    if (LocalInsideSettingsPanel.current) {
        Column(
            modifier.then(actionable).then(
                if (isSelected == true) Modifier.clip(shape).background(palette.fillControl) else Modifier,
            ),
            content = content,
        )
    } else {
        InfinitySurface(
            modifier = modifier.then(actionable),
            variant = InfinitySurfaceVariant.CARD,
            shape = shape,
            customTint = if (isSelected == true) palette.fillControl else null,
        ) {
            CompositionLocalProvider(LocalInsideSettingsPanel provides true) {
                Column(content = content)
            }
        }
    }
}
