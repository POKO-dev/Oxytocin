/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package chromahub.rhythm.app.shared.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.presentation.infinity.InfinityDialogContainer
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import java.util.Locale

@Composable
fun CacheSizeDialog(currentSize: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var selectedSizeMB by remember(currentSize) {
        mutableFloatStateOf((currentSize / (1024L * 1024L)).coerceIn(64L, 2048L).toFloat())
    }
    val palette = InfinityTokens.palette()
    val sizeLabel = if (selectedSizeMB >= 1024f) {
        String.format(Locale.ROOT, "%.1f GB", selectedSizeMB / 1024f)
    } else "${selectedSizeMB.toInt()} MB"
    val presets = listOf(128f, 256f, 512f, 1024f)

    CompositionLocalProvider(LocalInfinityHazeState provides null) {
        Dialog(onDismissRequest = onDismiss) {
            InfinityDialogContainer {
                Text(stringResource(R.string.cache_max_size), style = MaterialTheme.typography.headlineSmall, color = palette.foreground)
                Text(stringResource(R.string.cache_max_size_desc), style = MaterialTheme.typography.bodyMedium, color = palette.mutedForeground)
                Text(sizeLabel, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = palette.foreground)
                InfinitySlider(
                    value = selectedSizeMB,
                    valueRange = 64f..2048f,
                    steps = 30,
                    onValueChange = { selectedSizeMB = it },
                )
                InfinitySegmentedRail(
                    items = presets.map { size -> InfinitySegmentItem(size, if (size == 1024f) "1 GB" else "${size.toInt()} MB") },
                    selected = selectedSizeMB,
                    onSelect = { selectedSizeMB = it },
                    fullWidth = true,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfinityPillButton(modifier = Modifier.weight(1f), onClick = onDismiss) {
                        Text(stringResource(R.string.ui_cancel), maxLines = 1)
                    }
                    InfinityPillButton(modifier = Modifier.weight(1f), onClick = { onSave(selectedSizeMB.toLong() * 1024L * 1024L) }) {
                        Text(stringResource(R.string.ui_save), maxLines = 1)
                    }
                }
            }
        }
    }
}
