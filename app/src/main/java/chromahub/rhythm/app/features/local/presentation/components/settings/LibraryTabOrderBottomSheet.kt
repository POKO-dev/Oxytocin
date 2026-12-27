/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.components.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.core.domain.library.LibraryTabPolicy
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.AdaptiveSheetScrollContainer
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.RhythmAdaptiveModalSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SheetAdaptiveType
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.StandardBottomSheetHeader
import chromahub.rhythm.app.shared.presentation.components.common.DragDropLazyColumn
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTabOrderBottomSheet(
    onDismiss: () -> Unit,
    appSettings: AppSettings,
    haptics: HapticFeedback,
) {
    val context = LocalContext.current
    val tabOrder by appSettings.libraryTabOrder.collectAsState()
    val hiddenTabs by appSettings.hiddenLibraryTabs.collectAsState()
    var order by remember { mutableStateOf(tabOrder.toList()) }
    var hidden by remember { mutableStateOf(hiddenTabs) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val palette = InfinityTokens.palette()

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.AUTO_DIALOG,
        lazyListState = listState,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        showCloseButton = false,
        containerColor = palette.fallbackSheet,
        contentColor = palette.foreground,
    ) {
        StandardBottomSheetHeader(
            title = stringResource(R.string.library_tab_order_title),
            subtitle = stringResource(R.string.library_tab_order_desc),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveSheetScrollContainer(
                lazyListState = listState,
                enableBlend = false,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { endPadding ->
                DragDropLazyColumn(
                    items = order,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp + endPadding),
                    lazyListState = listState,
                    itemKey = { it },
                    animateItemPlacement = true,
                    onMove = { from, to ->
                        order = order.toMutableList().apply { add(to, removeAt(from)) }
                    },
                ) { tabId, isDragging, index ->
                    val (name, icon) = resolveLibraryTabDisplayInfo(context, tabId)
                    val isHidden = tabId in hidden
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isDragging) palette.fillControl else androidx.compose.ui.graphics.Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "${index + 1}",
                            modifier = Modifier.size(28.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.mutedForeground,
                        )
                        Icon(imageVector = icon, contentDescription = null, tint = palette.foreground, modifier = Modifier.size(22.dp))
                        Text(
                            text = name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.foreground,
                            maxLines = 2,
                        )
                        val visibilityInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(
                                interactionSource = visibilityInteraction,
                                indication = null,
                            ) {
                                if (!isHidden && order.count { it !in hidden } <= 1) {
                                    Toast.makeText(context, R.string.library_tab_one_visible, Toast.LENGTH_SHORT).show()
                                } else {
                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                    hidden = if (isHidden) hidden - tabId else hidden + tabId
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isHidden) RhythmIcons.VisibilityOff else RhythmIcons.Visibility,
                                contentDescription = if (isHidden) "Show tab" else "Hide tab",
                                tint = if (isHidden) palette.mutedForeground else palette.foreground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Icon(
                            imageVector = RhythmIcons.DragHandle,
                            contentDescription = stringResource(R.string.drag_to_reorder),
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityPillButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        appSettings.resetLibraryTabOrder()
                        appSettings.setHiddenLibraryTabs(emptySet())
                        order = LibraryTabPolicy.DEFAULT_TAB_ORDER
                        hidden = emptySet()
                    },
                ) { Text(stringResource(R.string.bottomsheet_reset), maxLines = 1) }
                InfinityPillButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        appSettings.setLibraryTabOrder(order)
                        appSettings.setHiddenLibraryTabs(hidden)
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            if (!sheetState.isVisible) onDismiss()
                        }
                    },
                ) { Text(stringResource(R.string.bottomsheet_save), maxLines = 1) }
            }
        }
    }
}
