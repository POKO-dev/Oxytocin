/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package chromahub.rhythm.app.shared.presentation.screens.settings

import chromahub.rhythm.app.shared.presentation.infinity.OxytocinSettingsPanel
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.AdaptiveSheetScrollContainer
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.RhythmAdaptiveModalSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SheetAdaptiveType
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.StandardBottomSheetHeader
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.groupedBottomSheetItemShape



import chromahub.rhythm.app.shared.data.model.CanvasNetworkMode
import chromahub.rhythm.app.ui.LocalMiniPlayerPadding
import androidx.compose.foundation.layout.PaddingValues
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.screens.player.SeekIntervalPolicy

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import chromahub.rhythm.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Slider
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import chromahub.rhythm.app.shared.presentation.components.common.rememberSyncedSliderState
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.viewmodel.compose.viewModel
import chromahub.rhythm.app.BuildConfig
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.Playlist
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.data.repository.PlaybackStatsRepository
import chromahub.rhythm.app.shared.data.repository.StatsTimeRange
import chromahub.rhythm.app.util.GsonUtils
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.HapticType
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlin.system.exitProcess
import chromahub.rhythm.app.shared.presentation.components.common.CollapsibleHeaderScreen
import chromahub.rhythm.app.shared.presentation.components.common.ButtonGroupStyle
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveScrollBar
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveButtonGroup
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveGroupButton
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.StandardBottomSheetHeader
import chromahub.rhythm.app.shared.presentation.components.common.StyledProgressBar
import chromahub.rhythm.app.shared.presentation.components.common.ProgressStyle
import chromahub.rhythm.app.shared.presentation.components.common.ThumbStyle
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.LicensesBottomSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.UpdateBottomSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.LyricsApiPriorityBottomSheet
import chromahub.rhythm.app.ui.utils.LazyListStateSaver
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveShapeProvider
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveShapes
import chromahub.rhythm.app.shared.presentation.components.common.buildSplashBackdropShapes
import chromahub.rhythm.app.shared.presentation.components.common.SplashBackgroundOrbs
import chromahub.rhythm.app.shared.presentation.viewmodel.AppUpdaterViewModel
import chromahub.rhythm.app.shared.presentation.viewmodel.AppVersion
import chromahub.rhythm.app.ui.theme.getFontPreviewStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.File
import chromahub.rhythm.app.utils.FontLoader
import chromahub.rhythm.app.ui.theme.parseCustomColorScheme
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.text.HtmlCompat
import chromahub.rhythm.app.shared.presentation.components.common.M3FourColorCircularLoader
import chromahub.rhythm.app.shared.presentation.components.player.PlayingEqIcon
import chromahub.rhythm.app.shared.presentation.components.dialogs.CreatePlaylistDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.BulkPlaylistExportDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistImportDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationProgressDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationResultDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.AppRestartDialog
import chromahub.rhythm.app.shared.presentation.components.player.MaterialControlsOrderBottomSheet
import chromahub.rhythm.app.shared.presentation.components.player.ExpressiveBottomButtonsOrderBottomSheet
import chromahub.rhythm.app.features.local.presentation.components.settings.HomeSectionOrderBottomSheet
import chromahub.rhythm.app.features.local.presentation.components.settings.LibraryTabOrderBottomSheet
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsGroup

import chromahub.rhythm.app.shared.presentation.screens.settings.TunerSettingRow
import chromahub.rhythm.app.shared.presentation.screens.settings.TunerAnimatedSwitch
import chromahub.rhythm.app.shared.presentation.screens.settings.TunerSettingCard
import chromahub.rhythm.app.shared.presentation.screens.settings.SettingItem


// Player Customization Screen
@Composable
fun PlayerCustomizationSettingsScreen(
    onBackClick: () -> Unit,
    onNavigateToOfflineDownloads: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val appSettings = AppSettings.getInstance(context)
    val haptics = LocalHapticFeedback.current
    val appleCanvasEnabled by appSettings.appleCanvasEnabled.collectAsState()
    val appleCanvasNetworkMode by appSettings.appleCanvasNetworkMode.collectAsState()
    val playerShowAudioQualityBadges by appSettings.playerShowAudioQualityBadges.collectAsState()
    val immersivePlayerArtworkEnabled by appSettings.immersivePlayerArtworkEnabled.collectAsState()

    CollapsibleHeaderScreen(
        settingsBackdrop = true,
        title = stringResource(R.string.settings_player),
        showBackButton = true,
        onBackClick = onBackClick,
    ) { modifier ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerPadding.current.calculateBottomPadding()),
            modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        ) {
            item(key = "artwork") {
                Material3SettingsGroup(
                    title = stringResource(R.string.settings_artwork),
                    items = buildList {
                        add(toMaterial3SettingsItem(context, SettingItem(
                            icon = MaterialSymbolIcon("motion_photos_on", filled = appleCanvasEnabled),
                            title = "Animated Covers",
                            description = "Play looping artwork on Now Playing and albums",
                            toggleState = appleCanvasEnabled,
                            onToggleChange = appSettings::setAppleCanvasEnabled,
                        ), haptics))
                        add(toMaterial3SettingsItem(context, SettingItem(
                            icon = MaterialSymbolIcon("blur_linear", filled = immersivePlayerArtworkEnabled),
                            title = "Immersive artwork blend",
                            description = "Show more cover art and adapt the fade to the edge of each cover",
                            toggleState = immersivePlayerArtworkEnabled,
                            onToggleChange = appSettings::setImmersivePlayerArtworkEnabled,
                            settingKey = "immersivePlayerArtworkEnabled",
                        ), haptics))
                        add(settingsChoiceItem(
                            title = "Streaming Network",
                            icon = MaterialSymbolIcon("wifi"),
                            value = appleCanvasNetworkMode,
                            choices = listOf(CanvasNetworkMode.BOTH to "Wi-Fi and cellular", CanvasNetworkMode.WIFI_ONLY to "Wi-Fi only"),
                            onSelect = appSettings::setAppleCanvasNetworkMode,
                        ))
                        if (onNavigateToOfflineDownloads != null) {
                            add(toMaterial3SettingsItem(context, SettingItem(
                                icon = MaterialSymbolIcon("download_for_offline", filled = true),
                                title = "Offline & Downloads",
                                description = "Download animated covers, artwork, and lyrics",
                                onClick = onNavigateToOfflineDownloads,
                            ), haptics))
                        }
                    },
                )
            }

            item(key = "display") {
                Material3SettingsGroup(
                    title = stringResource(R.string.settings_display_options),
                    items = listOf(toMaterial3SettingsItem(context, SettingItem(
                        icon = MaterialSymbolIcon("high_quality"),
                        title = stringResource(R.string.settings_audio_quality_badges),
                        description = stringResource(R.string.settings_audio_quality_badges_desc),
                        toggleState = playerShowAudioQualityBadges,
                        onToggleChange = appSettings::setPlayerShowAudioQualityBadges,
                    ), haptics)),
                )
            }
        }
    }
}

@Composable
fun SettingRow(
    icon: MaterialSymbolIcon,
    title: String,
    description: String,
    onClick: (() -> Unit)? = null,
    toggleState: Boolean? = null,
    onToggleChange: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                    onClick()
                }
                else Modifier
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50))
                .padding(8.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (toggleState != null && onToggleChange != null) {
            TunerAnimatedSwitch(
                checked = toggleState,
                onCheckedChange = {
                    onToggleChange(it)
                }
            )
        } else if (onClick != null) {
            Icon(
                imageVector = MaterialSymbolIcon("arrow_forward_ios", filled = true),
                contentDescription = stringResource(R.string.cd_navigate),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}



@Composable
fun PlayerTipItem(
    icon: MaterialSymbolIcon,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}



/**
 * Bottom sheet for selecting progress bar style with visual previews
 */
@Composable
fun ProgressStyleBottomSheet(
    title: String,
    currentStyle: String,
    onStyleSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    context: Context,
    haptics: HapticFeedback
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    val progressStyles = listOf(
        ProgressStyleOption("NORMAL", "Normal", MaterialSymbolIcon("linear_scale"), "Standard progress bar"),
        ProgressStyleOption("WAVY", "Wavy", MaterialSymbolIcon("graphic_eq"), "Animated wavy line"),
        ProgressStyleOption("ROUNDED", "Rounded", MaterialSymbolIcon("rounded_corner"), "Pill-shaped progress"),
        ProgressStyleOption("THIN", "Thin", RhythmIcons.Remove, "Thin elegant line"),
        ProgressStyleOption("THICK", "Thick", RhythmIcons.DragHandle, "Bold thick bar"),
        ProgressStyleOption("GRADIENT", "Gradient", MaterialSymbolIcon("gradient"), "Multi-color gradient"),
        ProgressStyleOption("SEGMENTED", "Segmented", MaterialSymbolIcon("more_horiz"), "Segmented blocks"),
        ProgressStyleOption("DOTS", "Dots", MaterialSymbolIcon("fiber_manual_record"), "Dot indicators")
    )

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.COMPACT_DIALOG,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary)
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
    ) {
        StandardBottomSheetHeader(
            title = title,
            subtitle = "",
            visible = true
        )

        val gridState = rememberLazyGridState()

        AdaptiveSheetScrollContainer(
            gridState = gridState,
            modifier = Modifier.fillMaxWidth()
        ) { endPadding ->
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp + endPadding, top = 8.dp, bottom = 24.dp)
            ) {
                items(progressStyles) { styleOption ->
                    val isSelected = currentStyle == styleOption.id
                    val progressStyleEnum = try {
                        ProgressStyle.valueOf(styleOption.id)
                    } catch (e: IllegalArgumentException) {
                        ProgressStyle.NORMAL
                    }

                    OxytocinSettingsPanel(
                        selected = isSelected,
                        modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            onStyleSelected(styleOption.id)
                        },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Preview of the style
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                                    .height(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                StyledProgressBar(
                                    progress = 0.6f,
                                    style = progressStyleEnum,
                                    modifier = Modifier.fillMaxWidth(),
                                    progressColor = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.primary,
                                    trackColor = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                                    else
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                    height = 6.dp,
                                    isPlaying = true
                                )
                            }

                            // Style name — bottom-left, larger, clipped at the card shape (no ellipsis)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = styleOption.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 0.dp,
                                                topEnd = 20.dp,
                                                bottomEnd = 20.dp,
                                                bottomStart = 0.dp
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}



/**
 * Data class for progress style options
 */
data class ProgressStyleOption(
    val id: String,
    val label: String,
    val icon: MaterialSymbolIcon,
    val description: String
)

/**
 * Data class for thumb style options
 */
data class ThumbStyleOption(
    val id: String,
    val label: String,
    val icon: MaterialSymbolIcon,
    val description: String
)

/**
 * Bottom sheet for selecting thumb style
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbStyleBottomSheet(
    title: String,
    currentStyle: String,
    onStyleSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    context: Context,
    haptics: HapticFeedback
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    val thumbStyles = listOf(
        ThumbStyleOption("NONE", "None", RhythmIcons.VisibilityOff, "No thumb indicator"),
        ThumbStyleOption("DEFAULT", "Default", MaterialSymbolIcon("fiber_manual_record"), "Official M3 slider thumb"),
        ThumbStyleOption("CIRCLE", "Circle", MaterialSymbolIcon("circle"), "M3 circle"),
        ThumbStyleOption("SQUARE", "Square", MaterialSymbolIcon("crop_square"), "M3 rounded square"),
        ThumbStyleOption("PILL", "Pill", MaterialSymbolIcon("rounded_corner"), "M3 pill"),
        ThumbStyleOption("DIAMOND", "Diamond", MaterialSymbolIcon("diamond"), "M3 diamond"),
        ThumbStyleOption("FLOWER", "Flower", MaterialSymbolIcon("local_florist"), "M3 flower"),
        ThumbStyleOption("HEART", "Heart", MaterialSymbolIcon("favorite"), "M3 heart"),
        ThumbStyleOption("COOKIE", "Cookie", MaterialSymbolIcon("cookie"), "M3 6-sided cookie"),
        ThumbStyleOption("PUFFY", "Puffy", MaterialSymbolIcon("cloud"), "M3 puffy"),
        ThumbStyleOption("CLOVER", "Clover", MaterialSymbolIcon("eco"), "M3 4-leaf clover"),
        ThumbStyleOption("CLOVER_8", "Clover 8", MaterialSymbolIcon("spa"), "M3 8-leaf clover"),
        ThumbStyleOption("BURST", "Burst", MaterialSymbolIcon("star"), "M3 burst"),
        ThumbStyleOption("SOFT_BURST", "Soft Burst", MaterialSymbolIcon("blur_on"), "M3 soft burst"),
        ThumbStyleOption("SUNNY", "Sunny", MaterialSymbolIcon("wb_sunny"), "M3 sunny"),
        ThumbStyleOption("BOOM", "Boom", MaterialSymbolIcon("flare"), "M3 boom"),
        ThumbStyleOption("PUFFY_DIAMOND", "Puffy Diamond", MaterialSymbolIcon("cloud_circle"), "M3 puffy diamond"),
        ThumbStyleOption("GEM", "Gem", MaterialSymbolIcon("diamond"), "M3 gem"),
        ThumbStyleOption("TRIANGLE", "Triangle", MaterialSymbolIcon("change_history"), "M3 triangle"),
        ThumbStyleOption("PENTAGON", "Pentagon", MaterialSymbolIcon("pentagon"), "M3 pentagon"),
        ThumbStyleOption("COOKIE_12", "Cookie 12", MaterialSymbolIcon("cookie"), "M3 12-sided cookie"),
        ThumbStyleOption("CLAM_SHELL", "Clam", MaterialSymbolIcon("water_drop"), "M3 clam shell")
    )

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.COMPACT_DIALOG,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary)
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
    ) {
        StandardBottomSheetHeader(
            title = title,
            subtitle = "",
            visible = true
        )

        val gridState = rememberLazyGridState()

        AdaptiveSheetScrollContainer(
            gridState = gridState,
            modifier = Modifier.fillMaxWidth()
        ) { endPadding ->
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp + endPadding, top = 8.dp, bottom = 24.dp)
            ) {
                items(thumbStyles) { styleOption ->
                    val isSelected = currentStyle == styleOption.id
                    val thumbStyleEnum = ThumbStyle.fromStorage(styleOption.id)

                    OxytocinSettingsPanel(
                        selected = isSelected,
                        modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            onStyleSelected(styleOption.id)
                        },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Preview of the thumb style
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                                    .height(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                StyledProgressBar(
                                    progress = 0.6f,
                                    style = ProgressStyle.NORMAL,
                                    modifier = Modifier.fillMaxWidth(),
                                    progressColor = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.primary,
                                    trackColor = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                                    else
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                    height = 6.dp,
                                    isPlaying = true,
                                    showThumb = thumbStyleEnum != ThumbStyle.NONE,
                                    thumbStyle = thumbStyleEnum,
                                    thumbSize = 18.dp
                                )
                            }

                            // Style name — bottom-left, larger, clipped at the card shape (no ellipsis)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = styleOption.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 0.dp,
                                                topEnd = 20.dp,
                                                bottomEnd = 20.dp,
                                                bottomStart = 0.dp
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
/**
 * Bottom sheet for choosing player text alignment (shared with the onboarding tour).
 */
@Composable
fun PlayerTextAlignmentBottomSheet(
    currentAlignment: String,
    onAlignmentSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    context: Context,
    haptics: HapticFeedback
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.COMPACT_DIALOG,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.primary)
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
    ) {
        StandardBottomSheetHeader(
            title = stringResource(R.string.settings_player_text_alignment),
            subtitle = "",
            visible = true
        )

        val scrollState = rememberScrollState()

        AdaptiveSheetScrollContainer(
            scrollState = scrollState,
            modifier = Modifier.fillMaxWidth()
        ) { endPadding ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, end = 24.dp + endPadding, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val options = listOf(
                    Triple("START", "Left", MaterialSymbolIcon("align_horizontal_left", filled = true)),
                    Triple("CENTER", "Center", MaterialSymbolIcon("format_align_center")),
                    Triple("END", "Right", MaterialSymbolIcon("align_horizontal_right", filled = true))
                )
                val descriptions = listOf(
                    stringResource(R.string.text_alignment_left_desc),
                    stringResource(R.string.text_alignment_center_desc),
                    stringResource(R.string.text_alignment_right_desc)
                )
                options.forEachIndexed { index, (value, label, icon) ->
                    val isSelected = currentAlignment == value
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = groupedBottomSheetItemShape(index, options.size),
                        color = if (isSelected)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            onAlignmentSelected(value)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = descriptions[index],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = RhythmIcons.Check,
                                    contentDescription = stringResource(R.string.streaming_selected),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
