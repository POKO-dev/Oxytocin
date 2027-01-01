/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import chromahub.rhythm.app.R
import chromahub.rhythm.app.activities.MainActivity
import chromahub.rhythm.app.features.local.presentation.components.bottomsheets.EqualizerPresetOrderBottomSheet
import chromahub.rhythm.app.features.local.presentation.components.dialogs.SaveCustomPresetDialog
import chromahub.rhythm.app.features.local.presentation.navigation.Screen
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.infrastructure.audio.peq.PeqSettings
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.AutoEQProfile
import chromahub.rhythm.app.shared.data.model.EqualizerPresetType
import chromahub.rhythm.app.shared.data.model.UserAudioDevice
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.AutoEQPresetPickerBottomSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.DeviceConfigurationBottomSheet
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPopoverChoice
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySubSegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySwitch
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalEnhancedTexturesEnabled
import chromahub.rhythm.app.shared.presentation.infinity.LocalHostOverlayOccluded
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinBlurAnimatedText
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFrostedPopover
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.viewmodel.rememberMusicViewModel
import chromahub.rhythm.app.ui.LocalMiniPlayerPadding
import chromahub.rhythm.app.ui.utils.LazyListStateSaver
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.windowScreenWidthDp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class EqualizerPreset(
    val name: String,
    val icon: MaterialSymbolIcon,
    val bands: List<Float>,
    val type: EqualizerPresetType = EqualizerPresetType.BUILT_IN,
    val id: String = name,
    val brand: String? = null
)

/**
 * Equalizer Screen rebuilt in native Oxytocin UI with HDR response curve,
 * center-origin 10-band sliders, clean non-wavy effect dials, and live ambient glow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EqualizerScreen(
    navController: NavController,
    viewModel: MusicViewModel = rememberMusicViewModel()
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isTablet = windowScreenWidthDp() >= 600
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current

    // Collect states from settings
    val equalizerEnabledState by viewModel.equalizerEnabled.collectAsState()
    val equalizerPresetState by viewModel.equalizerPreset.collectAsState()
    val equalizerBandLevelsState by viewModel.equalizerBandLevels.collectAsState()
    val bassBoostEnabledState by viewModel.bassBoostEnabled.collectAsState()
    val bassBoostStrengthState by viewModel.bassBoostStrength.collectAsState()
    val virtualizerEnabledState by viewModel.virtualizerEnabled.collectAsState()
    val virtualizerStrengthState by viewModel.virtualizerStrength.collectAsState()
    val isSpatializationAvailable by viewModel.isSpatializationAvailable.collectAsState()
    val isBassBoostAvailableState by viewModel.isBassBoostAvailable.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val occluded = LocalHostOverlayOccluded.current
    val pulseState = rememberBpmGlowPulse(isPlaying = isPlaying, active = !occluded)
    val ambient = rememberLivingAmbientPalette(currentSong?.artworkUri)

    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val audioRoutingMode by appSettings.audioRoutingMode.collectAsState()
    val isBitPerfectActive = audioRoutingMode == "app"
    val isAudioOffloadActive by appSettings.isAudioOffloadActive.collectAsState()
    val batterySaverEnabled by appSettings.batterySaverEnabled.collectAsState()
    val batterySaverMode by appSettings.batterySaverMode.collectAsState()
    val batterySaverEnableOffload by appSettings.batterySaverEnableOffload.collectAsState()
    val isOffloadEnforced = batterySaverEnabled && (batterySaverMode == "auto" || (batterySaverMode == "manual" && batterySaverEnableOffload))

    LaunchedEffect(Unit) {
        viewModel.updateSpatializationStatus()
        viewModel.updateBassBoostAvailability()
    }

    var isEqualizerEnabled by remember { mutableStateOf(equalizerEnabledState) }
    var selectedPreset by remember { mutableStateOf(equalizerPresetState) }
    var bandLevels by remember {
        mutableStateOf(
            equalizerBandLevelsState.split(",").mapNotNull { it.toFloatOrNull() }.let { levels ->
                when {
                    levels.size == 10 -> levels
                    levels.size == 5 -> List(10) { if (it < 5) levels[it] else 0f }
                    else -> List(10) { 0f }
                }
            }
        )
    }

    LaunchedEffect(equalizerEnabledState) {
        if (isEqualizerEnabled != equalizerEnabledState) isEqualizerEnabled = equalizerEnabledState
    }
    LaunchedEffect(equalizerPresetState) {
        if (selectedPreset != equalizerPresetState) selectedPreset = equalizerPresetState
    }
    LaunchedEffect(equalizerBandLevelsState) {
        val parsed = equalizerBandLevelsState.split(",").mapNotNull { it.toFloatOrNull() }.let { levels ->
            when {
                levels.size == 10 -> levels
                levels.size == 5 -> List(10) { if (it < 5) levels[it] else 0f }
                else -> List(10) { 0f }
            }
        }
        if (parsed != bandLevels) bandLevels = parsed
    }

    var isBassBoostEnabled by remember(bassBoostEnabledState) { mutableStateOf(bassBoostEnabledState) }
    var bassBoostStrength by remember(bassBoostStrengthState) { mutableFloatStateOf(bassBoostStrengthState.toFloat()) }
    var isVirtualizerEnabled by remember(virtualizerEnabledState) { mutableStateOf(virtualizerEnabledState) }
    var virtualizerStrength by remember(virtualizerStrengthState) { mutableFloatStateOf(virtualizerStrengthState.toFloat()) }

    val customPresets by viewModel.customEqualizerPresets.collectAsState()
    val presetOrder by viewModel.equalizerPresetOrder.collectAsState()
    val hiddenPresets by viewModel.hiddenEqualizerPresets.collectAsState()
    val pinnedAutoEQ by viewModel.pinnedAutoEQProfiles.collectAsState()
    val autoEQProfiles by viewModel.autoEQProfiles.collectAsState()
    val currentAutoEQProfile by viewModel.appSettings.autoEQProfile.collectAsState()
    val customAutoEQProfiles by viewModel.customAutoEQProfiles.collectAsState()
    val userDevicesJson by viewModel.appSettings.userAudioDevices.collectAsState()
    val userDevices = remember(userDevicesJson) { UserAudioDevice.fromJson(userDevicesJson) }

    LaunchedEffect(Unit) {
        if (autoEQProfiles.isEmpty()) viewModel.loadAutoEQProfiles()
    }

    val builtInPresets = remember {
        listOf(
            EqualizerPreset("Flat", MaterialSymbolIcon("linear_scale", filled = true), listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EqualizerPreset("Rock", RhythmIcons.MusicNote, listOf(4.5f, 3.8f, 2.5f, 0.5f, -1.5f, -0.8f, 2.2f, 3.5f, 5.5f, 4.0f)),
            EqualizerPreset("Pop", MaterialSymbolIcon("star", filled = true), listOf(-1.5f, 0.5f, 2.8f, 4.2f, 3.5f, 2.0f, 0.5f, 1.5f, 2.5f, 1.0f)),
            EqualizerPreset("Jazz", MaterialSymbolIcon("piano", filled = true), listOf(3.5f, 2.8f, 1.5f, 0.5f, -1.5f, -0.5f, 1.8f, 2.5f, 4.0f, 3.0f)),
            EqualizerPreset("Classical", RhythmIcons.Library, listOf(3.0f, 1.5f, -0.5f, -1.5f, -2.0f, -1.5f, 0.5f, 2.5f, 3.5f, 2.5f)),
            EqualizerPreset("Electronic", MaterialSymbolIcon("graphic_eq", filled = true), listOf(5.5f, 4.8f, 3.5f, 1.5f, 0.5f, 0f, 2.5f, 4.5f, 5.0f, 4.5f)),
            EqualizerPreset("Hip Hop", MaterialSymbolIcon("graphic_eq", filled = true), listOf(6.5f, 5.5f, 3.5f, 1.5f, -0.5f, -0.8f, 1.8f, 3.5f, 4.5f, 3.5f)),
            EqualizerPreset("Vocal", MaterialSymbolIcon("record_voice_over", filled = true), listOf(-1.0f, 0.5f, 1.5f, 2.8f, 4.5f, 5.0f, 4.0f, 2.5f, 1.5f, 0.5f)),
            EqualizerPreset("Bass Boost", RhythmIcons.SpeakerFilled, listOf(6.0f, 5.0f, 3.5f, 1.5f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EqualizerPreset("Treble Boost", MaterialSymbolIcon("waves", filled = true), listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 1.5f, 3.0f, 5.0f, 6.0f)),
            EqualizerPreset("V-Shape", MaterialSymbolIcon("show_chart", filled = true), listOf(5.5f, 4.0f, 1.5f, -1.0f, -2.5f, -2.5f, -0.5f, 2.0f, 4.5f, 5.5f)),
            EqualizerPreset("Harman", RhythmIcons.HeadphonesFilled, listOf(3.5f, 2.0f, 0.5f, -1.0f, 0f, 0.5f, 1.5f, 2.0f, 2.5f, 1.0f))
        )
    }

    val allAvailablePresets = remember(builtInPresets, customPresets, customAutoEQProfiles, pinnedAutoEQ, currentAutoEQProfile, autoEQProfiles, userDevices) {
        val list = mutableListOf<EqualizerPreset>()
        fun resolveAutoEQBands(profileName: String): List<Float> {
            val foundProfile = autoEQProfiles.find { it.name.equals(profileName, ignoreCase = true) }
                ?: customAutoEQProfiles.find { it.name.equals(profileName, ignoreCase = true) }
            if (foundProfile != null && foundProfile.bands.size == 10) return foundProfile.bands
            val activeName = currentAutoEQProfile.ifBlank { selectedPreset.removePrefix("AutoEQ: ") }
            if (profileName.equals(activeName, ignoreCase = true) && bandLevels.size == 10 && bandLevels.any { it != 0f }) {
                return bandLevels
            }
            return List(10) { 0f }
        }
        pinnedAutoEQ.forEach { pinnedName ->
            val profile = autoEQProfiles.find { it.name.equals(pinnedName, ignoreCase = true) }
                ?: customAutoEQProfiles.find { it.name.equals(pinnedName, ignoreCase = true) }
            list.add(
                EqualizerPreset(
                    name = "AutoEQ: $pinnedName",
                    icon = RhythmIcons.HeadphonesFilled,
                    bands = resolveAutoEQBands(pinnedName),
                    type = EqualizerPresetType.AUTO_EQ,
                    id = "AutoEQ: $pinnedName",
                    brand = profile?.brand
                )
            )
        }
        if (currentAutoEQProfile.isNotBlank() && currentAutoEQProfile != "None") {
            val activeKey = "AutoEQ: $currentAutoEQProfile"
            if (list.none { it.name == activeKey }) {
                val profile = autoEQProfiles.find { it.name.equals(currentAutoEQProfile, ignoreCase = true) }
                    ?: customAutoEQProfiles.find { it.name.equals(currentAutoEQProfile, ignoreCase = true) }
                list.add(
                    EqualizerPreset(
                        name = activeKey,
                        icon = RhythmIcons.HeadphonesFilled,
                        bands = resolveAutoEQBands(currentAutoEQProfile),
                        type = EqualizerPresetType.AUTO_EQ,
                        id = activeKey,
                        brand = profile?.brand
                    )
                )
            }
        }
        userDevices.forEach { device ->
            val profileName = device.autoEQProfileName
            if (!profileName.isNullOrBlank() && profileName != "None") {
                val deviceKey = "AutoEQ: $profileName"
                if (list.none { it.name == deviceKey }) {
                    val profile = autoEQProfiles.find { it.name.equals(profileName, ignoreCase = true) }
                        ?: customAutoEQProfiles.find { it.name.equals(profileName, ignoreCase = true) }
                    list.add(
                        EqualizerPreset(
                            name = deviceKey,
                            icon = RhythmIcons.HeadphonesFilled,
                            bands = resolveAutoEQBands(profileName),
                            type = EqualizerPresetType.AUTO_EQ,
                            id = deviceKey,
                            brand = profile?.brand
                        )
                    )
                }
            }
        }
        customAutoEQProfiles.forEach { customAutoEQ ->
            val key = "AutoEQ: ${customAutoEQ.name}"
            if (list.none { it.name.equals(key, ignoreCase = true) || it.id.equals(key, ignoreCase = true) }) {
                val bands = if (customAutoEQ.bands.size == 10) customAutoEQ.bands else resolveAutoEQBands(customAutoEQ.name)
                list.add(
                    EqualizerPreset(
                        name = key,
                        icon = RhythmIcons.HeadphonesFilled,
                        bands = bands,
                        type = EqualizerPresetType.AUTO_EQ,
                        id = key,
                        brand = customAutoEQ.brand
                    )
                )
            }
        }
        customPresets.forEach { custom ->
            list.add(
                EqualizerPreset(
                    name = custom.name,
                    icon = MaterialSymbolIcon("tune", filled = true),
                    bands = custom.bands,
                    type = EqualizerPresetType.CUSTOM,
                    id = custom.id
                )
            )
        }
        list.addAll(builtInPresets)
        list
    }

    val displayPresets = remember(allAvailablePresets, presetOrder, hiddenPresets, selectedPreset) {
        val isDefaultOrder = presetOrder == viewModel.appSettings.defaultEqualizerPresetOrder || presetOrder.isEmpty()
        val sorted = if (isDefaultOrder) allAvailablePresets else {
            allAvailablePresets.sortedBy { preset ->
                val idx = presetOrder.indexOf(preset.name)
                when {
                    idx >= 0 -> idx
                    preset.type == EqualizerPresetType.AUTO_EQ -> -100 + allAvailablePresets.indexOf(preset)
                    else -> 1000 + allAvailablePresets.indexOf(preset)
                }
            }
        }
        sorted.filter { preset -> preset.name !in hiddenPresets || preset.name == selectedPreset }
    }

    val frequencyLabels = remember {
        listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    }

    fun applyPreset(preset: EqualizerPreset) {
        if (isOffloadEnforced || isBitPerfectActive) return
        HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
        selectedPreset = preset.name
        bandLevels = preset.bands
        viewModel.appSettings.setEqualizerPreset(preset.name)
        viewModel.appSettings.setEqualizerBandLevels(preset.bands.joinToString(","))
        if (preset.type == EqualizerPresetType.AUTO_EQ) {
            viewModel.appSettings.setAutoEQProfile(preset.name.removePrefix("AutoEQ: "))
        } else {
            viewModel.appSettings.setAutoEQProfile("")
        }
        viewModel.applyEqualizerPreset(preset.name, preset.bands)
    }

    fun updateBandLevel(band: Int, level: Float) {
        if (isOffloadEnforced || isBitPerfectActive) return
        val clamped = ((level * 10f).roundToInt() / 10f).coerceIn(-15f, 15f)
        val newLevels = bandLevels.toMutableList()
        newLevels[band] = clamped
        bandLevels = newLevels
        selectedPreset = "Custom"
        viewModel.appSettings.setEqualizerBandLevels(newLevels.joinToString(","))
        viewModel.appSettings.setEqualizerPreset("Custom")
        viewModel.appSettings.setAutoEQProfile("")
        viewModel.setEqualizerBandLevel(band.toShort(), (clamped * 100f).roundToInt().toShort())
    }

    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showReorderSheet by remember { mutableStateOf(false) }
    var showAutoEQSelector by remember { mutableStateOf(false) }
    var showDeviceConfigSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf<Rect?>(null) }

    val doublePrecisionPeqEnabled by viewModel.appSettings.presetsPrefs.doublePrecisionPeqEnabled.collectAsState()
    val parametricEqJson by viewModel.appSettings.presetsPrefs.parametricEqJson.collectAsState()
    val peqBassGainDb by viewModel.appSettings.presetsPrefs.peqBassGainDb.collectAsState()
    val peqTiltDbPerOctave by viewModel.appSettings.presetsPrefs.peqTiltDbPerOctave.collectAsState()
    val activePeqSettings = remember(parametricEqJson) { PeqSettings.fromJson(parametricEqJson) }

    val importApoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
            if (!raw.isNullOrBlank() && viewModel.importEqualizerApoText(raw, fileName)) {
                Toast.makeText(context, R.string.equalizer_import_success, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, R.string.equalizer_import_no_filters, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val isAutoEQPresetActive = remember(selectedPreset, currentAutoEQProfile, allAvailablePresets) {
        val activePreset = allAvailablePresets.find { it.name == selectedPreset }
        activePreset?.type == EqualizerPresetType.AUTO_EQ ||
            selectedPreset.startsWith("AutoEQ:", ignoreCase = true) ||
            (currentAutoEQProfile.isNotBlank() && currentAutoEQProfile != "None" && selectedPreset == currentAutoEQProfile)
    }
    val isManualCustom = remember(selectedPreset, allAvailablePresets) {
        selectedPreset == "Custom" || allAvailablePresets.none { it.name == selectedPreset }
    }

    val eqDisabledByMode = isOffloadEnforced || isBitPerfectActive
    val activeEffectColor = remember(palette.accent, hdr.uiHdrActive) {
        if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        else palette.accent
    }
    val activeGlowColor = remember(palette.accent, hdr.uiHdrActive) {
        if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr)
        else palette.accent
    }
    val activeTextColor = remember(palette.primary, hdr.uiHdrActive) {
        if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
        else palette.primary
    }
    val enhancedTextures = LocalEnhancedTexturesEnabled.current
    var activeGraphBand by remember { mutableIntStateOf(-1) }

    val lazyListState = rememberSaveable(saver = LazyListStateSaver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isScrolled by remember(lazyListState) {
        derivedStateOf { lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 6 }
    }
    var eqScrollHazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, isScrolled, showMenu) {
        if (showMenu || (progressiveScrollBlur && isScrolled)) {
            eqScrollHazeActive = true
        } else {
            delay(220L)
            eqScrollHazeActive = false
        }
    }
    val eqScrollHaze = rememberHazeState()
    val backdropHaze = rememberHazeState()

    val masterCardContent: @Composable () -> Unit = {
        val masterActive = isEqualizerEnabled && !eqDisabledByMode
        val activeRim = if (masterActive) {
            val base = palette.accent.copy(alpha = if (palette.isDark) 0.36f else 0.28f)
            if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
        } else {
            palette.foreground.copy(alpha = if (palette.isDark) 0.08f else 0.06f)
        }
        InfinitySurface(
            variant = InfinitySurfaceVariant.CARD,
            shape = RoundedCornerShape(26.dp),
            customTint = if (masterActive) {
                if (palette.isDark) palette.accent.copy(alpha = 0.13f) else palette.accent.copy(alpha = 0.08f)
            } else palette.fillCard,
            borderWidth = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, activeRim, RoundedCornerShape(26.dp)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (masterActive) activeEffectColor.copy(alpha = 0.20f)
                            else palette.fillControl
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = RhythmIcons.Equalizer,
                        contentDescription = null,
                        tint = if (masterActive) activeTextColor else palette.mutedForeground,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when {
                                isOffloadEnforced -> "Disabled (Lite Mode)"
                                isBitPerfectActive -> "Disabled (Bit-Perfect)"
                                isEqualizerEnabled -> stringResource(R.string.common_active)
                                else -> stringResource(R.string.common_disabled)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = palette.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (masterActive && selectedPreset.isNotBlank()) {
                            val badgeText = when {
                                isAutoEQPresetActive -> selectedPreset.removePrefix("AutoEQ: ")
                                else -> getLocalizedPresetName(selectedPreset)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(activeEffectColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 9.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activeTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    val notice = when {
                        isOffloadEnforced -> stringResource(R.string.replay_gain_disabled_battery)
                        isBitPerfectActive -> stringResource(R.string.audio_routing_bit_perfect_disabled_effect)
                        isAudioOffloadActive && !isEqualizerEnabled -> stringResource(R.string.replay_gain_offload_warning)
                        else -> if (doublePrecisionPeqEnabled) "64-bit parametric audio engine" else "10-band hardware equalizer"
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedForeground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                InfinitySwitch(
                    checked = if (eqDisabledByMode) false else isEqualizerEnabled,
                    onCheckedChange = { enabled ->
                        if (!eqDisabledByMode) {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            isEqualizerEnabled = enabled
                            viewModel.setEqualizerEnabled(enabled)
                        }
                    },
                    enabled = !eqDisabledByMode,
                )
            }
        }
    }

    val presetsContent: @Composable () -> Unit = {
        val customSegmentLabel = stringResource(R.string.eq_preset_type_custom)
        val presetSegments = buildList {
            if (isManualCustom) {
                add(
                    InfinitySegmentItem(
                        id = "__CUSTOM__",
                        label = customSegmentLabel,
                        icon = MaterialSymbolIcon("tune", filled = true),
                    )
                )
            }
            displayPresets.forEach { preset ->
                val displayName = when (preset.type) {
                    EqualizerPresetType.BUILT_IN -> getLocalizedPresetName(preset.name)
                    EqualizerPresetType.AUTO_EQ -> preset.name.removePrefix("AutoEQ: ")
                    EqualizerPresetType.CUSTOM -> preset.name
                }
                add(
                    InfinitySegmentItem(
                        id = preset.name,
                        label = displayName,
                        icon = preset.icon,
                    )
                )
            }
        }
        val activePresetSegment = if (isManualCustom) "__CUSTOM__" else selectedPreset
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinitySegmentedRail(
                items = presetSegments,
                selected = activePresetSegment,
                onSelect = { id ->
                    if (id == "__CUSTOM__") {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        showSavePresetDialog = true
                    } else {
                        displayPresets.firstOrNull { it.name == id }?.let { applyPreset(it) }
                    }
                },
                compact = true,
                modifier = Modifier.weight(1f),
            )
            if (isManualCustom) {
                InfinityPillButton(
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        showSavePresetDialog = true
                    },
                    size = InfinityButtonSize.SM,
                    tone = InfinityButtonTone.ACCENT,
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    val frequencyBandsContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = context.getString(R.string.frequency_bands),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.foreground,
                )
                val peqSegments = remember(activePeqSettings?.preampDb) {
                    val preampLabel = activePeqSettings?.let {
                        String.format(Locale.ROOT, "64-bit PEQ %.1fdB", it.preampDb)
                    } ?: "64-bit PEQ"
                    listOf(
                        InfinitySegmentItem(id = true, label = preampLabel),
                        InfinitySegmentItem(id = false, label = "Hardware EQ"),
                    )
                }
                InfinitySubSegmentedRail(
                    items = peqSegments,
                    selected = doublePrecisionPeqEnabled,
                    onSelect = { enabled ->
                        if (enabled != doublePrecisionPeqEnabled) {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            viewModel.appSettings.presetsPrefs.setDoublePrecisionPeqEnabled(enabled)
                        }
                    },
                )
            }

            if (doublePrecisionPeqEnabled && isAutoEQPresetActive && isEqualizerEnabled) {
                InfinitySurface(
                    variant = InfinitySurfaceVariant.CARD,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Parametric Target Tuner",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.foreground,
                            )
                            activePeqSettings?.fitRmsErrorDb?.let { rms ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(activeEffectColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = String.format(Locale.ROOT, "RMS %.2f dB • %d filters", rms, activePeqSettings.filters.size),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = activeTextColor,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.equalizer_band_bass),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedForeground,
                                modifier = Modifier.width(36.dp),
                            )
                            InfinitySlider(
                                value = peqBassGainDb,
                                onValueChange = { v -> viewModel.refitActiveParametricEq(v, peqTiltDbPerOctave) },
                                valueRange = -6f..9f,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = String.format(Locale.ROOT, "%+.1fdB", peqBassGainDb),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.foreground,
                                modifier = Modifier.width(48.dp),
                                textAlign = TextAlign.End,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.equalizer_band_tilt),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedForeground,
                                modifier = Modifier.width(36.dp),
                            )
                            InfinitySlider(
                                value = peqTiltDbPerOctave,
                                onValueChange = { v -> viewModel.refitActiveParametricEq(peqBassGainDb, v) },
                                valueRange = -2f..2f,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = String.format(Locale.ROOT, "%+.1f/oct", peqTiltDbPerOctave),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.foreground,
                                modifier = Modifier.width(48.dp),
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }

            // Precision Studio Frequency-Response Curve Card (Monotone Cubic Hermite + direct drag sculpting)
            val eqInteractive = !eqDisabledByMode && isEqualizerEnabled
            val animatedCurveBands = List(bandLevels.size) { idx ->
                animateFloatAsState(
                    targetValue = bandLevels[idx],
                    animationSpec = if (activeGraphBand == idx) snap() else tween(260, easing = InfinityMotion.EasePhysical),
                    label = "eq_curve_band_$idx",
                ).value
            }
            val latestBandCount by rememberUpdatedState(bandLevels.size)
            val latestUpdateBand by rememberUpdatedState(::updateBandLevel)
            var lastDragBand by remember { mutableIntStateOf(-1) }
            var lastDragZeroDetent by remember { mutableStateOf(false) }

            val curveRimColor = run {
                val base = if (palette.isDark) Color.White.copy(alpha = if (enhancedTextures) 0.11f else 0.06f)
                else Color.Black.copy(alpha = if (enhancedTextures) 0.08f else 0.05f)
                if (enhancedTextures && hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
            }
            val viewportBg = if (palette.isDark) Color.Black.copy(alpha = 0.24f) else Color(0xFF101218).copy(alpha = 0.035f)
            val activeReadout = remember(activeGraphBand, bandLevels, frequencyLabels) {
                if (activeGraphBand in bandLevels.indices) {
                    val lvl = bandLevels[activeGraphBand]
                    val signed = if (lvl > 0.04f) String.format(Locale.ROOT, "+%.1f dB", lvl) else String.format(Locale.ROOT, "%.1f dB", lvl)
                    "${frequencyLabels.getOrElse(activeGraphBand) { "" }} · $signed"
                } else {
                    val minLvl = bandLevels.minOrNull() ?: 0f
                    val maxLvl = bandLevels.maxOrNull() ?: 0f
                    if (abs(minLvl) < 0.05f && abs(maxLvl) < 0.05f) {
                        "Flat 0.0 dB"
                    } else {
                        val minS = if (minLvl > 0.04f) String.format(Locale.ROOT, "+%.1f", minLvl) else String.format(Locale.ROOT, "%.1f", minLvl)
                        val maxS = if (maxLvl > 0.04f) String.format(Locale.ROOT, "+%.1f", maxLvl) else String.format(Locale.ROOT, "%.1f", maxLvl)
                        "$minS to $maxS dB"
                    }
                }
            }
            val shortFreqTicks = remember { listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k") }

            InfinitySurface(
                variant = InfinitySurfaceVariant.CARD,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (doublePrecisionPeqEnabled) "64-bit Parametric Curve" else "Response Curve",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.mutedForeground,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (activeGraphBand >= 0 && eqInteractive) activeEffectColor.copy(alpha = 0.16f)
                                    else palette.fillControl.copy(alpha = if (palette.isDark) 0.50f else 0.65f)
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            OxytocinBlurAnimatedText(
                                text = activeReadout,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (activeGraphBand >= 0 && eqInteractive) activeTextColor else palette.mutedForeground,
                                durationMs = 150,
                                textAlign = TextAlign.End,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .width(26.dp)
                                .height(132.dp)
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text("+15", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontFeatureSettings = "tnum"), color = palette.mutedForeground.copy(alpha = 0.65f))
                            Text("0", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontFeatureSettings = "tnum"), color = palette.mutedForeground.copy(alpha = 0.85f))
                            Text("-15", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontFeatureSettings = "tnum"), color = palette.mutedForeground.copy(alpha = 0.65f))
                        }

                        val viewportShape = RoundedCornerShape(18.dp)
                        val gridLineColor = palette.foreground.copy(alpha = if (palette.isDark) 0.07f else 0.06f)
                        val octaveLineColor = palette.foreground.copy(alpha = if (palette.isDark) 0.055f else 0.045f)
                        val zeroLineColor = palette.foreground.copy(alpha = if (palette.isDark) 0.22f else 0.18f)
                        val strokeCurveColor = if (eqInteractive) activeEffectColor else palette.mutedForeground.copy(alpha = 0.45f)
                        val boostFillEdge = if (eqInteractive) {
                            activeGlowColor.copy(alpha = if (palette.isDark) 0.24f else 0.16f)
                        } else {
                            palette.mutedForeground.copy(alpha = 0.08f)
                        }
                        val cutFillEdge = if (eqInteractive) {
                            palette.foreground.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
                        } else {
                            palette.mutedForeground.copy(alpha = 0.05f)
                        }
                        val clearEdge = activeGlowColor.hdrTransparent()
                        val clearCutEdge = palette.foreground.hdrTransparent()
                        val activeGuideColor = activeEffectColor.copy(alpha = if (palette.isDark) 0.30f else 0.22f)
                        val nodeCutout = if (palette.isDark) Color(0xFF14161D) else Color(0xFFF6F7FA)

                        fun applyGraphTouch(pos: Offset, width: Float, height: Float, triggerBandTick: Boolean) {
                            val count = latestBandCount.coerceAtLeast(1)
                            val padV = height * 0.10f
                            val usableH = (height - padV * 2f).coerceAtLeast(1f)
                            val bandIdx = ((pos.x / width.coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
                            val norm = (1f - ((pos.y - padV) / usableH)).coerceIn(0f, 1f)
                            val rawDb = norm * 30f - 15f
                            val snapped = if (abs(rawDb) < 0.45f) 0f else (rawDb * 10f).roundToInt() / 10f
                            if (triggerBandTick && bandIdx != lastDragBand && lastDragBand >= 0) {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            }
                            if (snapped == 0f && !lastDragZeroDetent) {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            }
                            lastDragBand = bandIdx
                            lastDragZeroDetent = snapped == 0f
                            activeGraphBand = bandIdx
                            latestUpdateBand(bandIdx, snapped)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(132.dp)
                                .clip(viewportShape)
                                .background(viewportBg, viewportShape)
                                .border(0.5.dp, curveRimColor, viewportShape)
                                .clipToBounds()
                                .pointerInput(eqInteractive) {
                                    if (!eqInteractive) return@pointerInput
                                    detectTapGestures(
                                        onTap = { pos ->
                                            applyGraphTouch(pos, size.width.toFloat(), size.height.toFloat(), triggerBandTick = false)
                                            activeGraphBand = -1
                                            lastDragBand = -1
                                        },
                                        onDoubleTap = { pos ->
                                            val count = latestBandCount.coerceAtLeast(1)
                                            val bandIdx = ((pos.x / size.width.toFloat().coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            latestUpdateBand(bandIdx, 0f)
                                            activeGraphBand = -1
                                            lastDragBand = -1
                                        },
                                    )
                                }
                                .pointerInput(eqInteractive) {
                                    if (!eqInteractive) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = { pos ->
                                            lastDragBand = -1
                                            lastDragZeroDetent = false
                                            applyGraphTouch(pos, size.width.toFloat(), size.height.toFloat(), triggerBandTick = false)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            applyGraphTouch(change.position, size.width.toFloat(), size.height.toFloat(), triggerBandTick = true)
                                        },
                                        onDragEnd = {
                                            activeGraphBand = -1
                                            lastDragBand = -1
                                        },
                                        onDragCancel = {
                                            activeGraphBand = -1
                                            lastDragBand = -1
                                        },
                                    )
                                },
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val width = size.width
                                val height = size.height
                                val padV = height * 0.10f
                                val usableH = (height - padV * 2f).coerceAtLeast(1f)
                                val zeroY = height * 0.5f
                                val count = animatedCurveBands.size.coerceAtLeast(1)
                                val bandWidth = width / count

                                // Calibrated horizontal dB grid (+12, +6, -6, -12 dB)
                                listOf(12f, 6f, -6f, -12f).forEach { db ->
                                    val gy = padV + usableH * (1f - ((db + 15f) / 30f))
                                    drawLine(gridLineColor, Offset(0f, gy), Offset(width, gy), strokeWidth = 0.75.dp.toPx())
                                }
                                // Vertical octave gridlines aligned to all 10 band centers
                                for (i in 0 until count) {
                                    val gx = (i + 0.5f) * bandWidth
                                    drawLine(octaveLineColor, Offset(gx, 0f), Offset(gx, height), strokeWidth = 0.75.dp.toPx())
                                }
                                // Solid crisp 0 dB reference line
                                drawLine(
                                    color = zeroLineColor,
                                    start = Offset(0f, zeroY),
                                    end = Offset(width, zeroY),
                                    strokeWidth = 1.dp.toPx(),
                                )

                                // Active band guide hairline while sculpting
                                if (activeGraphBand in 0 until count && eqInteractive) {
                                    val ax = (activeGraphBand + 0.5f) * bandWidth
                                    drawLine(activeGuideColor, Offset(ax, 0f), Offset(ax, height), strokeWidth = 1.25.dp.toPx())
                                }

                                val points = animatedCurveBands.mapIndexed { index, level ->
                                    val x = (index + 0.5f) * bandWidth
                                    val norm = ((level + 15f) / 30f).coerceIn(0f, 1f)
                                    Offset(x, padV + usableH * (1f - norm))
                                }

                                if (points.size > 1) {
                                    val edgeExtended = buildList {
                                        add(Offset(0f, points.first().y))
                                        addAll(points)
                                        add(Offset(width, points.last().y))
                                    }
                                    val curvePath = buildMonotoneCubicPath(edgeExtended)
                                    val closedToZero = Path().apply {
                                        addPath(curvePath)
                                        lineTo(width, zeroY)
                                        lineTo(0f, zeroY)
                                        close()
                                    }
                                    // Boost fill strictly above 0 dB centerline
                                    clipRect(left = 0f, top = 0f, right = width, bottom = zeroY) {
                                        drawPath(
                                            path = closedToZero,
                                            brush = Brush.verticalGradient(
                                                colorStops = hdrGradientStops(
                                                    0f to boostFillEdge,
                                                    0.72f to boostFillEdge.copy(alpha = boostFillEdge.alpha * 0.34f),
                                                    1f to clearEdge,
                                                ),
                                                startY = padV,
                                                endY = zeroY,
                                            ),
                                        )
                                    }
                                    // Cut fill strictly below 0 dB centerline
                                    clipRect(left = 0f, top = zeroY, right = width, bottom = height) {
                                        drawPath(
                                            path = closedToZero,
                                            brush = Brush.verticalGradient(
                                                colorStops = hdrGradientStops(
                                                    0f to clearCutEdge,
                                                    0.30f to cutFillEdge.copy(alpha = cutFillEdge.alpha * 0.38f),
                                                    1f to cutFillEdge,
                                                ),
                                                startY = zeroY,
                                                endY = height - padV,
                                            ),
                                        )
                                    }
                                    // Crisp studio response stroke (no cartoonish double neon halo)
                                    drawPath(
                                        path = curvePath,
                                        color = strokeCurveColor,
                                        style = Stroke(width = 2.25.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }

                                // Minimal precision band control dots
                                points.forEachIndexed { index, pt ->
                                    val isActive = activeGraphBand == index && eqInteractive
                                    val isAdjusted = abs(animatedCurveBands[index]) > 0.08f
                                    when {
                                        isActive -> {
                                            drawCircle(color = nodeCutout, radius = 6.dp.toPx(), center = pt)
                                            drawCircle(
                                                color = strokeCurveColor,
                                                radius = 5.5.dp.toPx(),
                                                center = pt,
                                                style = Stroke(width = 2.dp.toPx()),
                                            )
                                        }
                                        isAdjusted -> {
                                            drawCircle(color = strokeCurveColor, radius = 3.2.dp.toPx(), center = pt)
                                        }
                                        else -> {
                                            drawCircle(
                                                color = palette.foreground.copy(alpha = if (palette.isDark) 0.24f else 0.20f),
                                                radius = 2.1.dp.toPx(),
                                                center = pt,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp),
                    ) {
                        shortFreqTicks.forEachIndexed { idx, tick ->
                            Text(
                                text = tick,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = if (activeGraphBand == idx) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (activeGraphBand == idx && eqInteractive) activeTextColor
                                else palette.mutedForeground.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 10-Band Center-Origin Frosted Sliders Card (unified Oxytocin accent)
            InfinitySurface(
                variant = InfinitySurfaceVariant.CARD,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bandLevels.forEachIndexed { index, level ->
                        key(index) {
                            val isActiveRow = activeGraphBand == index && eqInteractive
                            val rowBg by animateHdrColorAsState(
                                targetValue = if (isActiveRow) activeEffectColor.copy(alpha = 0.10f) else Color.Transparent,
                                animationSpec = tween(140, easing = InfinityMotion.EasePhysical),
                                label = "eq_row_hi_$index",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(rowBg)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = frequencyLabels[index],
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActiveRow) activeTextColor else palette.foreground,
                                    modifier = Modifier.width(44.dp),
                                    textAlign = TextAlign.End,
                                )
                                OxytocinEqBandSlider(
                                    value = level,
                                    onValueChange = { next -> updateBandLevel(index, next) },
                                    accentColor = activeEffectColor,
                                    enabled = eqInteractive,
                                    modifier = Modifier.weight(1f),
                                )
                                val formatted = if (level > 0.04f) {
                                    String.format(Locale.ROOT, "+%.1f", level)
                                } else {
                                    String.format(Locale.ROOT, "%.1f", level)
                                }
                                Text(
                                    text = formatted,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (abs(level) > 0.05f) activeTextColor else palette.mutedForeground,
                                    modifier = Modifier.width(38.dp),
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val audioEffectsContent: @Composable (Boolean) -> Unit = { stackInColumn ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = context.getString(R.string.audio_effects),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.foreground,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            val bassBoostCard: @Composable (Modifier) -> Unit = { cardMod ->
                OxytocinEffectDialCard(
                    title = stringResource(R.string.settings_bass_boost),
                    icon = RhythmIcons.SpeakerFilled,
                    value = bassBoostStrength,
                    valueRange = 0f..1000f,
                    isEnabled = if (eqDisabledByMode) false else (isBassBoostEnabled && isBassBoostAvailableState),
                    isAvailable = if (eqDisabledByMode) false else isBassBoostAvailableState,
                    accentColor = activeEffectColor,
                    onValueChange = { strength ->
                        if (!eqDisabledByMode) {
                            bassBoostStrength = strength
                            viewModel.setBassBoost(true, strength.toInt().toShort())
                        }
                    },
                    onEnabledChange = { enabled ->
                        if (!eqDisabledByMode && isBassBoostAvailableState) {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            isBassBoostEnabled = enabled
                            viewModel.setBassBoost(enabled, bassBoostStrength.toInt().toShort())
                        }
                    },
                    statusText = when {
                        isOffloadEnforced -> "Disabled (Lite Mode)"
                        isBitPerfectActive -> "Disabled (Bit-Perfect)"
                        !isBassBoostAvailableState -> stringResource(R.string.common_unavailable)
                        isBassBoostEnabled -> stringResource(R.string.common_active)
                        isAudioOffloadActive -> "Enhance lows (offload off)"
                        else -> stringResource(R.string.eq_enhance_lows)
                    },
                    modifier = cardMod,
                )
            }

            val virtualizerCard: @Composable (Modifier) -> Unit = { cardMod ->
                OxytocinEffectDialCard(
                    title = stringResource(R.string.virtualizer),
                    icon = RhythmIcons.HeadphonesFilled,
                    value = virtualizerStrength,
                    valueRange = 0f..1000f,
                    isEnabled = if (eqDisabledByMode) false else (isVirtualizerEnabled && isSpatializationAvailable),
                    isAvailable = if (eqDisabledByMode) false else isSpatializationAvailable,
                    accentColor = activeEffectColor,
                    onValueChange = { strength ->
                        if (!eqDisabledByMode) {
                            virtualizerStrength = strength
                            viewModel.setVirtualizer(true, strength.toInt().toShort())
                        }
                    },
                    onEnabledChange = { enabled ->
                        if (!eqDisabledByMode && isSpatializationAvailable) {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            isVirtualizerEnabled = enabled
                            viewModel.setVirtualizer(enabled, virtualizerStrength.toInt().toShort())
                        }
                    },
                    statusText = when {
                        isOffloadEnforced -> "Disabled (Lite Mode)"
                        isBitPerfectActive -> "Disabled (Bit-Perfect)"
                        !isSpatializationAvailable -> stringResource(R.string.eq_mono_only)
                        isVirtualizerEnabled -> stringResource(R.string.common_active)
                        isAudioOffloadActive -> "Widen sound (offload off)"
                        else -> stringResource(R.string.eq_widen_sound)
                    },
                    modifier = cardMod,
                )
            }

            if (stackInColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    bassBoostCard(Modifier.fillMaxWidth())
                    virtualizerCard(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    bassBoostCard(Modifier.weight(1f))
                    virtualizerCard(Modifier.weight(1f))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(eqScrollHaze),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeSource(backdropHaze)
                    .background(palette.background),
            ) {
                InfinityAmbientHeaderGlow(
                    modifier = Modifier.fillMaxWidth(),
                    leftColor = if (currentSong?.artworkUri != null) ambient.seamLeft else null,
                    rightColor = if (currentSong?.artworkUri != null) ambient.accent else null,
                    depth = 360.dp,
                    peakAlpha = if (currentSong?.artworkUri != null) 0.26f else 0.14f,
                    pulse = { pulseState.value },
                )
            }

            CompositionLocalProvider(LocalInfinityHazeState provides backdropHaze) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = if (isTablet) 28.dp else 18.dp,
                        end = if (isTablet) 28.dp else 18.dp,
                        top = statusBarsTop + OxytocinHeaderBarHeight + 8.dp,
                        bottom = (LocalMiniPlayerPadding.current.calculateBottomPadding() + 28.dp).coerceAtLeast(116.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item(key = "eq_master_card") { masterCardContent() }

                    if (isTablet) {
                        item(key = "eq_tablet_grid") {
                            if (isEqualizerEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    presetsContent()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Box(Modifier.weight(1f)) { audioEffectsContent(windowScreenWidthDp() < 900) }
                                        Box(Modifier.weight(1f)) { frequencyBandsContent() }
                                    }
                                }
                            } else {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                    Box(Modifier.width(640.dp)) { audioEffectsContent(false) }
                                }
                            }
                        }
                    } else {
                        item(key = "eq_presets") {
                            AnimatedVisibility(
                                visible = isEqualizerEnabled,
                                enter = fadeIn(InfinityMotion.fastTween()) + expandVertically(InfinityMotion.settleSpring()),
                                exit = fadeOut(InfinityMotion.fastTween()) + shrinkVertically(InfinityMotion.fastTween()),
                            ) {
                                presetsContent()
                            }
                        }
                        item(key = "eq_bands") {
                            AnimatedVisibility(
                                visible = isEqualizerEnabled,
                                enter = fadeIn(InfinityMotion.fastTween()) + expandVertically(InfinityMotion.settleSpring()),
                                exit = fadeOut(InfinityMotion.fastTween()) + shrinkVertically(InfinityMotion.fastTween()),
                            ) {
                                frequencyBandsContent()
                            }
                        }
                        item(key = "eq_effects") {
                            audioEffectsContent(false)
                        }
                    }
                }
            }
        }

        OxytocinTopProgressiveBlurOverlay(
            hazeState = eqScrollHaze,
            visible = isScrolled,
            progressiveEnabled = progressiveScrollBlur,
            strength = {
                if (lazyListState.firstVisibleItemIndex > 0) 1f
                else (lazyListState.firstVisibleItemScrollOffset / 80f).coerceIn(0f, 1f)
            },
        )

        OxytocinFloatingTopHeader(
            title = if (isAutoEQPresetActive) "AutoEQ" else stringResource(R.string.player_chip_equalizer),
            showBackButton = true,
            onBackClick = { navController.popBackStack() },
            hazeState = if (eqScrollHazeActive) eqScrollHaze else null,
            actions = {
                OxytocinHeaderIconButton(
                    icon = RhythmIcons.More,
                    contentDescription = stringResource(R.string.content_desc_more_options),
                    hazeState = if (eqScrollHazeActive) eqScrollHaze else null,
                    active = showMenu,
                    modifier = Modifier.onGloballyPositioned { menuAnchor = it.boundsInWindow() },
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                        showMenu = !showMenu
                    },
                )
            },
        )

        OxytocinFrostedPopover(
            visible = showMenu,
            hazeState = eqScrollHaze,
            anchor = menuAnchor,
            onDismiss = { showMenu = false },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = OxytocinHeaderBarHeight + 6.dp, end = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(236.dp)
                    .padding(vertical = 6.dp),
            ) {
                EqPopoverActionRow(
                    icon = MaterialSymbolIcon("sort", filled = true),
                    label = stringResource(R.string.eq_reorder_presets),
                    onClick = { showMenu = false; showReorderSheet = true },
                )
                EqPopoverActionRow(
                    icon = MaterialSymbolIcon("headphones", filled = true),
                    label = stringResource(R.string.equalizerscreen_autoeq_profiles),
                    onClick = { showMenu = false; showAutoEQSelector = true },
                )
                EqPopoverActionRow(
                    icon = MaterialSymbolIcon("upload_file", filled = true),
                    label = stringResource(R.string.equalizer_import_parametric),
                    onClick = { showMenu = false; importApoLauncher.launch(arrayOf("text/*", "*/*")) },
                )
                EqPopoverActionRow(
                    icon = MaterialSymbolIcon("tune", filled = true),
                    label = stringResource(R.string.eq_manage_all_devices),
                    onClick = { showMenu = false; showDeviceConfigSheet = true },
                )
                EqPopoverActionRow(
                    icon = RhythmIcons.Equalizer,
                    label = stringResource(R.string.eq_system_equalizer),
                    onClick = {
                        showMenu = false
                        val activity = context as? Activity
                        viewModel.openSystemEqualizer(activity, MainActivity.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL_REQUEST)
                    },
                )
                EqPopoverActionRow(
                    icon = MaterialSymbolIcon("developer_board", filled = true),
                    label = stringResource(R.string.settings_viper_title),
                    onClick = { showMenu = false; navController.navigate(Screen.TunerViper.route) },
                )
            }
        }
    }

    if (showSavePresetDialog) {
        SaveCustomPresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { name ->
                val newPreset = viewModel.saveCustomEqualizerPreset(name, bandLevels)
                selectedPreset = newPreset.name
                viewModel.appSettings.setEqualizerPreset(newPreset.name)
                viewModel.appSettings.setEqualizerBandLevels(newPreset.bands.joinToString(","))
                viewModel.applyEqualizerPreset(newPreset.name, newPreset.bands)
                showSavePresetDialog = false
                Toast.makeText(context, context.getString(R.string.eq_preset_saved_success, name), Toast.LENGTH_SHORT).show()
            },
            bandLevels = bandLevels,
            existingPresetNames = displayPresets.map { it.name },
        )
    }

    if (showReorderSheet) {
        EqualizerPresetOrderBottomSheet(
            onDismiss = { showReorderSheet = false },
            musicViewModel = viewModel,
        )
    }

    if (showAutoEQSelector) {
        AutoEQPresetPickerBottomSheet(
            currentProfileName = currentAutoEQProfile,
            onDismissRequest = { showAutoEQSelector = false },
            onProfileSelected = { profile: AutoEQProfile ->
                viewModel.applyAutoEQProfile(profile)
                if (profile.name.isNotBlank() && !profile.name.equals("None", ignoreCase = true)) {
                    viewModel.pinAutoEQProfile(profile.name)
                }
                showAutoEQSelector = false
            },
        )
    }

    if (showDeviceConfigSheet) {
        DeviceConfigurationBottomSheet(
            onDismiss = { showDeviceConfigSheet = false },
            musicViewModel = viewModel,
        )
    }
}

@Composable
private fun EqPopoverActionRow(
    icon: MaterialSymbolIcon,
    label: String,
    onClick: () -> Unit,
) {
    val palette = InfinityTokens.palette()
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(shape)
            .oxytocinPopoverChoice(onClick = onClick)
            .infinityPress(interactionSource = interaction, pressedScale = 0.97f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.foreground.copy(alpha = 0.88f),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OxytocinEqBandSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var lastZeroDetent by remember { mutableStateOf(abs(value) < 0.05f) }

    val fraction = ((value + 15f) / 30f).coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 4.dp,
        animationSpec = InfinityMotion.pressSpring(),
        label = "eq_track_h",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isDragging) 18.dp else 14.dp,
        animationSpec = InfinityMotion.pressSpring(),
        label = "eq_thumb_s",
    )

    fun updateFromX(x: Float) {
        val rawFrac = (x / trackWidthPx).coerceIn(0f, 1f)
        val rawVal = rawFrac * 30f - 15f
        val snapped = if (abs(rawVal) < 0.45f) 0f else (rawVal * 10f).roundToInt() / 10f
        if (snapped == 0f && !lastZeroDetent) {
            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
        }
        lastZeroDetent = snapped == 0f
        latestOnChange(snapped)
    }

    val activeStart = minOf(0.5f, fraction)
    val activeSpan = abs(fraction - 0.5f)
    val inactiveTrack = if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF101218).copy(alpha = 0.12f)
    val thumbColor = if (hdr.uiHdrActive) Color.White.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else Color.White

    Box(
        modifier = modifier
            .height(30.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { offset -> updateFromX(offset.x) },
                    onDoubleTap = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        latestOnChange(0f)
                    },
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        updateFromX(offset.x)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val cy = size.height * 0.5f
            val hPx = trackHeight.toPx()
            val radius = hPx * 0.5f
            drawRoundRect(
                color = inactiveTrack,
                topLeft = Offset(0f, cy - radius),
                size = Size(size.width, hPx),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            )
            // Center 0 dB tick mark
            drawLine(
                color = palette.foreground.copy(alpha = 0.34f),
                start = Offset(size.width * 0.5f, cy - 5.dp.toPx()),
                end = Offset(size.width * 0.5f, cy + 5.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (activeSpan > 0.002f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(size.width * activeStart, cy - radius),
                    size = Size(size.width * activeSpan, hPx),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                )
            }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val travelPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(0f) }
            Box(
                modifier = Modifier
                    .offset { IntOffset((travelPx * fraction).roundToInt(), 0) }
                    .size(thumbSize)
                    .background(
                        if (isDragging) accentColor.copy(alpha = 0.30f) else Color.Transparent,
                        CircleShape,
                    )
                    .padding(if (isDragging) 2.dp else 0.dp)
                    .clip(CircleShape)
                    .background(thumbColor, CircleShape)
                    .border(1.dp, accentColor.copy(alpha = if (abs(value) > 0.05f) 0.55f else 0.22f), CircleShape),
            )
        }
    }
}

@Composable
private fun OxytocinEffectDialCard(
    title: String,
    icon: MaterialSymbolIcon,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isEnabled: Boolean,
    isAvailable: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    statusText: String,
    modifier: Modifier = Modifier,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val enhancedTextures = LocalEnhancedTexturesEnabled.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    var isDragging by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val rawFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (isDragging) snap() else tween(220, easing = InfinityMotion.EasePhysical),
        label = "eq_dial_fraction",
    )
    val rimColor by animateHdrColorAsState(
        targetValue = if (isEnabled) {
            val base = accentColor.copy(alpha = if (palette.isDark) 0.30f else 0.22f)
            if (enhancedTextures && hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
        } else {
            palette.foreground.copy(alpha = if (palette.isDark) 0.08f else 0.06f)
        },
        animationSpec = tween(220, easing = InfinityMotion.EasePhysical),
        label = "eq_dial_rim",
    )
    val cardBg by animateHdrColorAsState(
        targetValue = if (isEnabled) accentColor.copy(alpha = if (palette.isDark) 0.08f else 0.055f)
        else palette.fillCard,
        animationSpec = tween(220, easing = InfinityMotion.EasePhysical),
        label = "eq_dial_bg",
    )
    val innerFaceRim = remember(isEnabled, palette.isDark, enhancedTextures, hdr.uiHdrActive) {
        val base = if (palette.isDark) Color.White.copy(alpha = if (isEnabled) 0.14f else 0.07f)
        else Color.Black.copy(alpha = if (isEnabled) 0.10f else 0.05f)
        if (enhancedTextures && hdr.uiHdrActive && isEnabled) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    }
    val innerFaceFill = if (palette.isDark) Color.Black.copy(alpha = 0.22f) else Color(0xFF101218).copy(alpha = 0.04f)

    fun updateFromPoint(pos: Offset, size: Size) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        var angle = Math.toDegrees(atan2((pos.y - cy).toDouble(), (pos.x - cx).toDouble())).toFloat()
        if (angle < 0f) angle += 360f
        // Dial sweeps 135° -> 405° (clockwise across top)
        val rel = when {
            angle >= 135f -> angle - 135f
            angle <= 45f -> angle + 225f
            else -> if (angle < 90f) 270f else 0f
        }
        val nextFrac = (rel / 270f).coerceIn(0f, 1f)
        latestOnChange(valueRange.start + nextFrac * span)
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(26.dp),
        customTint = cardBg,
        borderWidth = 0.dp,
        modifier = modifier.border(0.75.dp, rimColor, RoundedCornerShape(26.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isEnabled) accentColor.copy(alpha = 0.16f) else palette.fillControl),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isEnabled) accentColor else palette.mutedForeground,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinitySwitch(
                    checked = isEnabled,
                    onCheckedChange = onEnabledChange,
                    enabled = isAvailable,
                )
            }

            Spacer(Modifier.height(14.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(120.dp)
                    .pointerInput(isEnabled, valueRange) {
                        if (!isEnabled) return@pointerInput
                        detectTapGestures { pos ->
                            updateFromPoint(pos, Size(size.width.toFloat(), size.height.toFloat()))
                        }
                    }
                    .pointerInput(isEnabled, valueRange) {
                        if (!isEnabled) return@pointerInput
                        detectDragGestures(
                            onDragStart = { pos ->
                                isDragging = true
                                updateFromPoint(pos, Size(size.width.toFloat(), size.height.toFloat()))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                updateFromPoint(change.position, Size(size.width.toFloat(), size.height.toFloat()))
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                        )
                    },
            ) {
                val trackColor = if (palette.isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF101218).copy(alpha = 0.09f)
                val inactiveTick = palette.foreground.copy(alpha = if (palette.isDark) 0.15f else 0.13f)
                val activeArcColor = if (isEnabled) accentColor else palette.mutedForeground.copy(alpha = 0.40f)
                Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val outerR = size.minDimension * 0.5f
                    val tickCount = 25
                    val activeTicks = (fraction * (tickCount - 1)).roundToInt()

                    // Calibrated outer tick ring (major ticks at 0%, 50%, 100%)
                    for (i in 0 until tickCount) {
                        val isMajor = i == 0 || i == tickCount / 2 || i == tickCount - 1
                        val t = i.toFloat() / (tickCount - 1)
                        val deg = 135f + t * 270f
                        val rad = deg * PI / 180.0
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        val len = if (isMajor) 5.5.dp.toPx() else 3.2.dp.toPx()
                        val rEnd = outerR
                        val rStart = rEnd - len
                        drawLine(
                            color = if (isEnabled && i <= activeTicks && fraction > 0.005f) {
                                accentColor.copy(alpha = if (isMajor) 0.90f else 0.66f)
                            } else {
                                if (isMajor) palette.foreground.copy(alpha = 0.28f) else inactiveTick
                            },
                            start = Offset(cx + rStart * cosA, cy + rStart * sinA),
                            end = Offset(cx + rEnd * cosA, cy + rEnd * sinA),
                            strokeWidth = if (isMajor) 1.4.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Clean inner precision arc track
                    val arcInset = 11.dp.toPx()
                    val diameter = (size.minDimension - arcInset * 2f).coerceAtLeast(1f)
                    val topLeft = Offset(cx - diameter * 0.5f, cy - diameter * 0.5f)
                    val arcSize = Size(diameter, diameter)
                    val strokePx = 4.5.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (fraction > 0.005f) {
                        drawArc(
                            color = activeArcColor,
                            startAngle = 135f,
                            sweepAngle = 270f * fraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }

                    // Recessed inner hardware dial face + radial pointer notch
                    val faceR = (diameter * 0.5f - 8.dp.toPx()).coerceAtLeast(8f)
                    drawCircle(color = innerFaceFill, radius = faceR, center = Offset(cx, cy))
                    drawCircle(
                        color = innerFaceRim,
                        radius = faceR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 0.6.dp.toPx()),
                    )
                    val needleRad = (135f + 270f * fraction) * PI / 180.0
                    val nx = cx + cos(needleRad).toFloat() * (faceR - 6.dp.toPx())
                    val ny = cy + sin(needleRad).toFloat() * (faceR - 6.dp.toPx())
                    val nStart = cx + cos(needleRad).toFloat() * (faceR - 11.dp.toPx())
                    val nStartY = cy + sin(needleRad).toFloat() * (faceR - 11.dp.toPx())
                    drawLine(
                        color = activeArcColor,
                        start = Offset(nStart, nStartY),
                        end = Offset(nx, ny),
                        strokeWidth = if (isDragging) 2.6.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                val percentage = (rawFraction * 100f).roundToInt()
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isEnabled) palette.foreground else palette.mutedForeground,
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.foreground,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedForeground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Builds a Fritsch–Carlson monotone cubic Hermite spline through [points]
 * so the frequency-response curve passes smoothly through every band center
 * with zero shark-fin kinks and zero overshoot between adjacent bands.
 */
private fun buildMonotoneCubicPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n == 0) return path
    path.moveTo(points[0].x, points[0].y)
    if (n == 1) return path
    if (n == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    val dx = FloatArray(n - 1)
    val secants = FloatArray(n - 1)
    for (i in 0 until n - 1) {
        val dxi = (points[i + 1].x - points[i].x).coerceAtLeast(1e-4f)
        dx[i] = dxi
        secants[i] = (points[i + 1].y - points[i].y) / dxi
    }
    val m = FloatArray(n)
    m[0] = secants[0]
    m[n - 1] = secants[n - 2]
    for (i in 1 until n - 1) {
        if (secants[i - 1] * secants[i] <= 0f) {
            m[i] = 0f
        } else {
            m[i] = (secants[i - 1] + secants[i]) * 0.5f
        }
    }
    for (i in 0 until n - 1) {
        val s = secants[i]
        if (abs(s) < 1e-5f) {
            m[i] = 0f
            m[i + 1] = 0f
        } else {
            val alpha = m[i] / s
            val beta = m[i + 1] / s
            val norm = hypot(alpha, beta)
            if (norm > 3f) {
                val tau = 3f / norm
                m[i] = tau * alpha * s
                m[i + 1] = tau * beta * s
            }
        }
    }
    for (i in 0 until n - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val step = dx[i] / 3f
        path.cubicTo(
            p0.x + step,
            p0.y + m[i] * step,
            p1.x - step,
            p1.y - m[i + 1] * step,
            p1.x,
            p1.y,
        )
    }
    return path
}

@Composable
internal fun getLocalizedPresetName(name: String): String {
    return when (name) {
        "Flat" -> stringResource(R.string.eq_preset_flat)
        "Rock" -> stringResource(R.string.eq_preset_rock)
        "Pop" -> stringResource(R.string.eq_preset_pop)
        "Jazz" -> stringResource(R.string.eq_preset_jazz)
        "Classical" -> stringResource(R.string.eq_preset_classical)
        "Electronic" -> stringResource(R.string.eq_preset_electronic)
        "Hip Hop" -> stringResource(R.string.eq_preset_hiphop)
        "Vocal" -> stringResource(R.string.eq_preset_vocal)
        "Bass Boost" -> stringResource(R.string.eq_preset_bass_boost)
        "Treble Boost" -> stringResource(R.string.eq_preset_treble_boost)
        "V-Shape" -> stringResource(R.string.eq_preset_v_shape)
        "Harman" -> stringResource(R.string.eq_preset_harman)
        "Custom" -> stringResource(R.string.eq_preset_custom)
        else -> name
    }
}