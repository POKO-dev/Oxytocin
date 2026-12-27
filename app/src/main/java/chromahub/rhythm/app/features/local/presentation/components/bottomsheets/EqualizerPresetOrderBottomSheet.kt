/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package chromahub.rhythm.app.features.local.presentation.components.bottomsheets

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinityDialogContainer
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.OxytocinOrderIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.data.model.EqualizerPresetType
import chromahub.rhythm.app.shared.data.model.UnifiedEqualizerPreset
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.AdaptiveSheetScrollContainer
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.RhythmAdaptiveModalSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SheetAdaptiveType
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.StandardBottomSheetHeader
import chromahub.rhythm.app.shared.presentation.components.common.DragDropLazyColumn
import chromahub.rhythm.app.shared.presentation.components.common.RhythmButtonSize
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import kotlinx.coroutines.launch

private fun groupedBottomSheetItemShape(index: Int, totalCount: Int): RoundedCornerShape {
    if (totalCount <= 1) return RoundedCornerShape(24.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        totalCount - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(6.dp)
    }
}

@Composable
fun EqualizerPresetOrderBottomSheet(
    onDismiss: () -> Unit,
    musicViewModel: MusicViewModel
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = InfinityTokens.palette()
    val scope = rememberCoroutineScope()
    val appSettings = musicViewModel.appSettings

    val presetOrder by appSettings.equalizerPresetOrder.collectAsState()
    val hiddenPresets by appSettings.hiddenEqualizerPresets.collectAsState()
    val customPresets by appSettings.customEqualizerPresets.collectAsState()
    val pinnedAutoEQ by appSettings.pinnedAutoEQProfiles.collectAsState()
    val customAutoEQ by appSettings.customAutoEQProfiles.collectAsState()
    val currentAutoEQ by appSettings.autoEQProfile.collectAsState()
    val autoEQProfiles by musicViewModel.autoEQProfiles.collectAsState()
    val userDevicesJson by appSettings.userAudioDevices.collectAsState()
    val userDevices = remember(userDevicesJson) {
        chromahub.rhythm.app.shared.data.model.UserAudioDevice.fromJson(userDevicesJson)
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    // Build the master list of all known presets
    val builtInNames = remember { appSettings.defaultEqualizerPresetOrder }

    val allAutoEQNames = remember(pinnedAutoEQ, currentAutoEQ, userDevices, customAutoEQ) {
        val names = mutableListOf<String>()
        names.addAll(pinnedAutoEQ)
        if (currentAutoEQ.isNotBlank() && currentAutoEQ != "None" && currentAutoEQ !in names) {
            names.add(currentAutoEQ)
        }
        userDevices.forEach { device ->
            val profile = device.autoEQProfileName
            if (!profile.isNullOrBlank() && profile != "None" && profile !in names) {
                names.add(profile)
            }
        }
        customAutoEQ.forEach { custom ->
            if (custom.name.isNotBlank() && custom.name !in names) {
                names.add(custom.name)
            }
        }
        names.distinct()
    }
    val allAutoEQKeys = remember(allAutoEQNames) {
        allAutoEQNames.map { "AutoEQ: $it" }
    }

    fun getPresetInfo(key: String): UnifiedEqualizerPreset {
        return when {
            key.startsWith("AutoEQ: ") -> {
                val profileName = key.removePrefix("AutoEQ: ")
                val profile = autoEQProfiles.find { it.name.equals(profileName, ignoreCase = true) }
                    ?: customAutoEQ.find { it.name.equals(profileName, ignoreCase = true) }
                val bands = profile?.bands ?: List(10) { 0f }
                UnifiedEqualizerPreset(
                    id = key,
                    name = profileName,
                    type = EqualizerPresetType.AUTO_EQ,
                    bands = bands,
                    isDeletable = true
                )
            }
            customPresets.any { it.name == key } -> {
                val custom = customPresets.first { it.name == key }
                UnifiedEqualizerPreset(
                    id = custom.id,
                    name = custom.name,
                    type = EqualizerPresetType.CUSTOM,
                    bands = custom.bands,
                    isDeletable = true
                )
            }
            else -> {
                UnifiedEqualizerPreset(
                    id = key,
                    name = key,
                    type = EqualizerPresetType.BUILT_IN,
                    bands = List(10) { 0f },
                    isDeletable = false
                )
            }
        }
    }

    var reorderableList by remember(presetOrder, customPresets, allAutoEQKeys) {
        val allKeys = mutableListOf<String>()
        val isDefaultOrder = presetOrder == builtInNames || presetOrder.isEmpty()
        if (isDefaultOrder) {
            allKeys.addAll(allAutoEQKeys)
            customPresets.forEach { if (it.name !in allKeys) allKeys.add(it.name) }
            builtInNames.forEach { if (it !in allKeys) allKeys.add(it) }
        } else {
            presetOrder.forEach { key ->
                if (key in builtInNames || customPresets.any { it.name == key } || key in allAutoEQKeys) {
                    allKeys.add(key)
                }
            }
            val missingAutoEQ = allAutoEQKeys.filter { it !in allKeys }
            allKeys.addAll(0, missingAutoEQ)
            customPresets.forEach { if (it.name !in allKeys) allKeys.add(it.name) }
            builtInNames.forEach { if (it !in allKeys) allKeys.add(it) }
        }
        mutableStateOf<List<String>>(allKeys)
    }

    var hiddenPresetsSet by remember(hiddenPresets) {
        mutableStateOf(hiddenPresets.toSet())
    }

    var presetToDelete by remember { mutableStateOf<UnifiedEqualizerPreset?>(null) }

    val lazyListState = rememberLazyListState()

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.AUTO_DIALOG,
        lazyListState = lazyListState,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.fallbackSheet,
        contentColor = palette.foreground,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
    ) {
        StandardBottomSheetHeader(
            title = stringResource(R.string.eq_preset_order_title),
            subtitle = stringResource(R.string.eq_preset_order_desc),
            visible = true
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveSheetScrollContainer(
                lazyListState = lazyListState,
                enableBlend = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { endPadding ->
                DragDropLazyColumn(
                    items = reorderableList,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp + endPadding),
                    lazyListState = lazyListState,
                    onMove = { fromIndex, toIndex ->
                        val newList = reorderableList.toMutableList()
                        val item = newList.removeAt(fromIndex)
                        newList.add(toIndex, item)
                        reorderableList = newList
                    },
                    itemKey = { it },
                    animateItemPlacement = true,
                ) { key, isDragging, index ->
                    val info = getPresetInfo(key)
                    val totalPresets = reorderableList.size

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isDragging) palette.fillControl else Color.Transparent)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                // Position indicator
                                Surface(
                                    shape = CircleShape,
                                    color = palette.fillControl,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.foreground
                                        )
                                    }
                                }

                                // Preset icon
                                val icon = when (info.type) {
                                    EqualizerPresetType.AUTO_EQ -> RhythmIcons.HeadphonesFilled
                                    EqualizerPresetType.CUSTOM -> MaterialSymbolIcon("tune", filled = true)
                                    EqualizerPresetType.BUILT_IN -> when (info.name) {
                                        "Flat" -> MaterialSymbolIcon("linear_scale", filled = true)
                                        "Rock" -> RhythmIcons.MusicNote
                                        "Pop" -> MaterialSymbolIcon("star", filled = true)
                                        "Jazz" -> MaterialSymbolIcon("piano", filled = true)
                                        "Classical" -> RhythmIcons.Library
                                        "Electronic", "Hip Hop" -> MaterialSymbolIcon("graphic_eq", filled = true)
                                        "Vocal" -> MaterialSymbolIcon("record_voice_over", filled = true)
                                        "Bass Boost" -> RhythmIcons.SpeakerFilled
                                        "Treble Boost" -> MaterialSymbolIcon("waves", filled = true)
                                        "V-Shape" -> MaterialSymbolIcon("show_chart", filled = true)
                                        "Harman" -> RhythmIcons.HeadphonesFilled
                                        else -> RhythmIcons.Equalizer
                                    }
                                }

                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = palette.foreground,
                                    modifier = Modifier.size(22.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    val displayName = if (info.type == EqualizerPresetType.BUILT_IN) {
                                        chromahub.rhythm.app.features.local.presentation.screens.getLocalizedPresetName(info.name)
                                    } else {
                                        info.name
                                    }
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.foreground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    val typeLabel = when (info.type) {
                                        EqualizerPresetType.BUILT_IN -> stringResource(R.string.eq_preset_type_builtin)
                                        EqualizerPresetType.CUSTOM -> stringResource(R.string.eq_preset_type_custom)
                                        EqualizerPresetType.AUTO_EQ -> stringResource(R.string.eq_preset_type_autoeq)
                                    }

                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedForeground.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            // Actions: Delete (if custom), Visibility, and Drag handle
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (info.isDeletable) {
                                    OxytocinOrderIconButton(
                                        onClick = {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            presetToDelete = info
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = RhythmIcons.Delete,
                                            contentDescription = stringResource(R.string.eq_preset_delete_title),
                                            tint = palette.danger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                val isHidden = hiddenPresetsSet.contains(key)
                                val visibleCount = reorderableList.count { !hiddenPresetsSet.contains(it) }

                                OxytocinOrderIconButton(
                                    onClick = {
                                        if (!isHidden && visibleCount <= 1) {
                                            Toast.makeText(context, R.string.eq_preset_at_least_one, Toast.LENGTH_SHORT).show()
                                            return@OxytocinOrderIconButton
                                        }
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                        hiddenPresetsSet = if (isHidden) {
                                            hiddenPresetsSet - key
                                        } else {
                                            hiddenPresetsSet + key
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) RhythmIcons.VisibilityOff else RhythmIcons.Visibility,
                                        contentDescription = if (isHidden) "Show preset" else "Hide preset",
                                        tint = if (isHidden)
                                            palette.mutedForeground.copy(alpha = 0.4f)
                                        else
                                            palette.foreground,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Icon(
                                    imageVector = RhythmIcons.DragHandle,
                                    contentDescription = stringResource(R.string.drag_to_reorder),
                                    tint = palette.mutedForeground.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sticky bottom actions footer
            Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityPillButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            musicViewModel.resetEqualizerPresetOrder()
                            musicViewModel.setHiddenEqualizerPresets(emptySet())
                            reorderableList = allAutoEQKeys + customPresets.map { it.name } + builtInNames
                            hiddenPresetsSet = emptySet()
                            Toast.makeText(context, R.string.eq_preset_order_reset, Toast.LENGTH_SHORT).show()
                        },
                    ) { Text(stringResource(R.string.bottomsheet_reset), maxLines = 1) }

                    InfinityPillButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            musicViewModel.setEqualizerPresetOrder(reorderableList)
                            musicViewModel.setHiddenEqualizerPresets(hiddenPresetsSet)
                            Toast.makeText(context, R.string.eq_preset_order_saved, Toast.LENGTH_SHORT).show()
                            scope.launch {
                                sheetState.hide()
                            }.invokeOnCompletion {
                                if (!sheetState.isVisible) {
                                    onDismiss()
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.bottomsheet_save), maxLines = 1) }
                }
        }
    }

    // Delete confirmation dialog
    presetToDelete?.let { preset ->
        CompositionLocalProvider(LocalInfinityHazeState provides null) {
        Dialog(onDismissRequest = { presetToDelete = null }) {
            InfinityDialogContainer {
                Text(stringResource(R.string.eq_preset_delete_title), style = MaterialTheme.typography.titleLarge, color = palette.foreground)
                Text(stringResource(R.string.eq_preset_delete_confirm, preset.name), color = palette.mutedForeground)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfinityPillButton(modifier = Modifier.weight(1f), onClick = { presetToDelete = null }) {
                    Text(stringResource(R.string.ui_cancel), maxLines = 1)
                }
                InfinityPillButton(
                    modifier = Modifier.weight(1f),
                    tone = InfinityButtonTone.DANGER,
                    onClick = {
                        val keyToRemove = if (preset.type == EqualizerPresetType.AUTO_EQ) {
                            musicViewModel.deleteAutoEQProfile(preset.name)
                            "AutoEQ: ${preset.name}"
                        } else {
                            musicViewModel.deleteCustomEqualizerPreset(preset.id)
                            preset.name
                        }
                        reorderableList = reorderableList.filter { it != keyToRemove && it != preset.name }
                        hiddenPresetsSet = hiddenPresetsSet - keyToRemove - preset.name
                        presetToDelete = null
                        Toast.makeText(context, R.string.eq_preset_deleted, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text(stringResource(R.string.button_delete), maxLines = 1)
                }
                }
            }
        }
        }
    }
}
