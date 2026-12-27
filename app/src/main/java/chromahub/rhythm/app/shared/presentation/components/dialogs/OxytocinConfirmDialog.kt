/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package chromahub.rhythm.app.shared.presentation.components.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityDialogContainer
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState

@Composable
fun OxytocinConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val palette = InfinityTokens.palette()
    CompositionLocalProvider(LocalInfinityHazeState provides null) {
        Dialog(onDismissRequest = onDismiss) {
            InfinityDialogContainer {
                Text(title, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = palette.mutedForeground)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfinityPillButton(modifier = Modifier.weight(1f), onClick = onDismiss) {
                        Text(stringResource(R.string.ui_cancel), maxLines = 1)
                    }
                    InfinityPillButton(
                        modifier = Modifier.weight(1f),
                        tone = if (destructive) InfinityButtonTone.DANGER else InfinityButtonTone.SURFACE,
                        onClick = onConfirm,
                    ) { Text(confirmLabel, maxLines = 1) }
                }
            }
        }
    }
}
