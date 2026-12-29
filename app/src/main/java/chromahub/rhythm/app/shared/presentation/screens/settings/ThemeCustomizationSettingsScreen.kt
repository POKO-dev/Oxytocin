/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package chromahub.rhythm.app.shared.presentation.screens.settings

import chromahub.rhythm.app.shared.presentation.infinity.OxytocinSettingsPanel
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail

import chromahub.rhythm.app.shared.presentation.components.bottomsheets.AdaptiveSheetScrollContainer
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.RhythmAdaptiveModalSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SheetAdaptiveType
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.groupedBottomSheetItemShape



import chromahub.rhythm.app.ui.LocalMiniPlayerPadding
import androidx.compose.foundation.layout.PaddingValues
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.Icon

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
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
import chromahub.rhythm.app.shared.presentation.components.common.horizontalEdgeBlend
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
import chromahub.rhythm.app.ui.utils.LazyListStateSaver
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveShapeProvider
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveShapes
import chromahub.rhythm.app.shared.presentation.components.common.buildSplashBackdropShapes
import chromahub.rhythm.app.shared.presentation.components.common.SplashBackgroundOrbs
import chromahub.rhythm.app.shared.presentation.theme.dynamic.RhythmThemeRegistry
import chromahub.rhythm.app.shared.presentation.theme.dynamic.RhythmThemeSelectionMode
import java.time.LocalDate
import chromahub.rhythm.app.ui.theme.getFontPreviewStyle
import chromahub.rhythm.app.ui.theme.getFontFamilyByName
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.File
import chromahub.rhythm.app.utils.FontLoader
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.text.HtmlCompat
import chromahub.rhythm.app.shared.presentation.components.common.M3FourColorCircularLoader
import chromahub.rhythm.app.shared.presentation.components.player.PlayingEqIcon
import chromahub.rhythm.app.shared.presentation.components.dialogs.CreatePlaylistDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.BulkPlaylistExportDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistImportDialog
import chromahub.rhythm.app.shared.presentation.components.common.rememberExpressiveShape
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationProgressDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationResultDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.AppRestartDialog
import chromahub.rhythm.app.features.local.presentation.components.settings.HomeSectionOrderBottomSheet
import chromahub.rhythm.app.features.local.presentation.components.settings.LibraryTabOrderBottomSheet
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsGroup
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsItem
import chromahub.rhythm.app.shared.presentation.screens.settings.TunerSettingRow
import chromahub.rhythm.app.shared.presentation.screens.settings.TunerAnimatedSwitch
import chromahub.rhythm.app.shared.presentation.screens.settings.TunerSettingCard
import chromahub.rhythm.app.shared.presentation.screens.settings.SettingItem
import chromahub.rhythm.app.shared.presentation.screens.settings.SettingGroup
import chromahub.rhythm.app.ui.theme.ColorSchemeOption
import chromahub.rhythm.app.ui.theme.getPresetColorSchemeOptions
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens

// Data classes and enums for theme customization

data class FontOption(
    val name: String,
    val displayName: String,
    val description: String
)

enum class ColorSource(val displayName: String, val description: String, val icon: MaterialSymbolIcon) {
    ALBUM_ART("Art Based", "Extract theme colors from the current album artwork", RhythmIcons.Image),
    MONET("System Colors", "Use Material You colors from your wallpaper", MaterialSymbolIcon("color_lens", filled = true)),
    CUSTOM("Custom Scheme", "Choose from predefined color schemes", RhythmIcons.Palette)
}

fun ColorSource.getDisplayName(context: Context): String {
    return when (this) {
        ColorSource.ALBUM_ART -> context.getString(R.string.color_source_album_art)
        ColorSource.MONET -> context.getString(R.string.color_source_system_colors)
        ColorSource.CUSTOM -> context.getString(R.string.color_source_custom_scheme)
    }
}

fun ColorSource.getDescription(context: Context): String {
    return when (this) {
        ColorSource.ALBUM_ART -> context.getString(R.string.color_source_album_art_desc)
        ColorSource.MONET -> context.getString(R.string.color_source_system_colors_desc)
        ColorSource.CUSTOM -> context.getString(R.string.color_source_custom_scheme_desc)
    }
}

enum class FontSource(val displayName: String, val description: String, val icon: MaterialSymbolIcon) {
    SYSTEM("System Font", "Use the device's default font", MaterialSymbolIcon("phone_android", filled = true)),
    CUSTOM("Custom Font", "Import and use a custom font file", MaterialSymbolIcon("text_fields", filled = true))
}

fun FontSource.getDisplayName(context: Context): String {
    return when (this) {
        FontSource.SYSTEM -> context.getString(R.string.font_source_system_font)
        FontSource.CUSTOM -> context.getString(R.string.font_source_custom_font)
    }
}

fun FontSource.getDescription(context: Context): String {
    return when (this) {
        FontSource.SYSTEM -> context.getString(R.string.font_source_system_font_desc)
        FontSource.CUSTOM -> context.getString(R.string.font_source_custom_font_desc)
    }
}









@Composable
fun ThemeCustomizationSettingsScreen(
    onBackClick: () -> Unit,
    onNavigateToRhythmThemes: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val appSettings = AppSettings.getInstance(context)
    val haptic = LocalHapticFeedback.current

    // Theme states
    val useSystemTheme by appSettings.useSystemTheme.collectAsState()
    val darkMode by appSettings.darkMode.collectAsState()
    val amoledTheme by appSettings.amoledTheme.collectAsState()
    val sakuraPinkTheme by appSettings.sakuraPinkTheme.collectAsState()
    val infinityClarity by appSettings.infinityClarity.collectAsState()
    val infinityBlurEnabled by appSettings.infinityBlurEnabled.collectAsState()
    val enhancedTexturesEnabled by appSettings.enhancedTexturesEnabled.collectAsState()
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val buttonGlow by appSettings.buttonGlow.collectAsState()
    val pillPhysicsEnabled by appSettings.pillPhysicsEnabled.collectAsState()
    val enhancedTexturesScope by appSettings.enhancedTexturesScope.collectAsState()

    // Font states
    val fontSource by appSettings.fontSource.collectAsState()
    val customFontPath by appSettings.customFontPath.collectAsState()
    val customFontFamily by appSettings.customFontFamily.collectAsState()

    // Font source state - initialize based on saved setting
    var selectedFontSource by remember(fontSource) {
        mutableStateOf(
            when (fontSource) {
                "CUSTOM" -> FontSource.CUSTOM
                "SYSTEM" -> FontSource.SYSTEM
                else -> FontSource.SYSTEM
            }
        )
    }

    // Font file picker launcher
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Copy font to internal storage
            val fontPath = FontLoader.copyFontToInternalStorage(context, it)
            if (fontPath != null) {
                // Validate that the font can be loaded
                val testFont = FontLoader.loadCustomFont(context, fontPath)
                if (testFont != null) {
                    // Save to settings
                    appSettings.setCustomFontPath(fontPath)
                    appSettings.setFontSource("CUSTOM")

                    // Extract and save font name
                    val fontName = FontLoader.getFontFileName(fontPath) ?: "Custom Font"
                    appSettings.setCustomFontFamily(fontName)

                    // Show success feedback
                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                    Toast.makeText(context, context.getString(R.string.theme_font_imported), Toast.LENGTH_SHORT).show()
                } else {
                    // Font file copied but can't be loaded
                    HapticUtils.performHapticFeedback(context, haptic, HapticFeedbackType.Reject)
                    Toast.makeText(context, context.getString(R.string.theme_font_invalid), Toast.LENGTH_SHORT).show()
                }
            } else {
                // Failed to copy font file
                HapticUtils.performHapticFeedback(context, haptic, HapticFeedbackType.Reject)
                Toast.makeText(context, context.getString(R.string.theme_font_import_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Font options - Plus Jakarta Sans is default, Inter, Geom and others stay selectable
    val fontOptions = remember(context) {
        listOf(
            FontOption(
                name = "PlusJakarta",
                displayName = "Plus Jakarta Sans",
                description = context.getString(R.string.font_plus_jakarta_desc)
            ),
            FontOption(
                name = "Inter",
                displayName = "Inter",
                description = context.getString(R.string.font_inter_desc)
            ),
            FontOption(
                name = "Geom",
                displayName = "Geom",
                description = context.getString(R.string.font_geom_desc)
            ),
            FontOption(
                name = "System",
                displayName = context.getString(R.string.font_system_title),
                description = context.getString(R.string.font_system_desc)
            ),
            FontOption(
                name = "Slate",
                displayName = "Slate",
                description = context.getString(R.string.font_slate_desc)
            ),
            FontOption(
                name = "JetBrains",
                displayName = "JetBrains Mono",
                description = context.getString(R.string.font_jetbrains_desc)
            ),
            FontOption(
                name = "Quicksand",
                displayName = "Quicksand",
                description = context.getString(R.string.font_quicksand_desc)
            )
        )
    }
    val currentFont by appSettings.customFont.collectAsState()

    // Dialog states
    var showFontSourceDialog by remember { mutableStateOf(false) }
    var showFontSelectionDialog by remember { mutableStateOf(false) }
    
    // Restart dialog states
    var showRestartDialog by remember { mutableStateOf(false) }
    var restartDialogMessage by remember { mutableStateOf("") }
    
    CollapsibleHeaderScreen(
        settingsBackdrop = true,
        title = context.getString(R.string.settings_theme),
        showBackButton = true,
        onBackClick = onBackClick,
    ) { modifier ->
        val settingGroups = listOf(
            SettingGroup(
                title = context.getString(R.string.settings_display_mode),
                items = listOf(
                    // Display Mode Button Group
                    SettingItem(
                        RhythmIcons.Settings,
                        context.getString(R.string.settings_theme_mode),
                        context.getString(R.string.settings_theme_mode_desc),
                        onClick = {
                        }
                    ),
                    // AMOLED Theme - always in list, rendered conditionally via AnimatedVisibility
                    SettingItem(
                        RhythmIcons.DarkMode,
                        context.getString(R.string.settings_amoled_theme),
                        context.getString(R.string.settings_amoled_theme_desc),
                        toggleState = amoledTheme,
                        onToggleChange = { appSettings.setAmoledTheme(it) }
                    )
                )
            ),
            SettingGroup(
                title = context.getString(R.string.settings_color_customization),
                items = listOf(
                    SettingItem(
                        MaterialSymbolIcon("favorite", filled = sakuraPinkTheme),
                        "Sakura Pink Theme",
                        "Soft pastel pink and rose-plum glass across the app",
                        toggleState = sakuraPinkTheme,
                        onToggleChange = { appSettings.setSakuraPinkTheme(it) },
                        settingKey = "sakura_pink_theme"
                    )
                )
            ),
            SettingGroup(
                title = context.getString(R.string.settings_font_customization),
                items = listOf(
                    SettingItem(
                        MaterialSymbolIcon("text_fields"),
                        context.getString(R.string.settings_font_source),
                        when (selectedFontSource) {
                            FontSource.SYSTEM -> context.getString(R.string.settings_font_source_system, currentFont)
                            FontSource.CUSTOM -> context.getString(
                                R.string.settings_font_source_custom,
                                customFontFamily
                            )
                        },
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                            showFontSourceDialog = true
                        }
                    ),
                    SettingItem(
                        MaterialSymbolIcon("text_fields"),
                        context.getString(R.string.settings_font_selection),
                        if (selectedFontSource == FontSource.SYSTEM)
                            context.getString(R.string.settings_font_selection_desc)
                        else
                            context.getString(R.string.settings_system_font_only),
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                            showFontSelectionDialog = true
                        }
                    ),
                    SettingItem(
                        MaterialSymbolIcon("file_upload"),
                        context.getString(R.string.settings_import_custom_font),
                        if (customFontPath != null)
                            context.getString(R.string.settings_font_imported_name, customFontFamily)
                        else
                            context.getString(R.string.settings_import_font_desc),
                        onClick = {
                            HapticUtils.performHapticFeedback(
                                context,
                                haptic,
                                HapticType.HEAVY
                            )
                            fontPickerLauncher.launch("font/*")
                        }
                    )
                )
            ),

            SettingGroup(
                title = "Surfaces & Textures",
                items = listOf(
                    SettingItem(
                        MaterialSymbolIcon("blur_on"),
                        "Live backdrop blur",
                        "Blur the content behind floating controls",
                        toggleState = infinityBlurEnabled,
                        onToggleChange = { appSettings.setInfinityBlurEnabled(it) }
                    ),
                    SettingItem(
                        MaterialSymbolIcon("auto_awesome"),
                        "Enhanced Textures",
                        "Add subtle texture and shine to surfaces",
                        toggleState = enhancedTexturesEnabled,
                        onToggleChange = { appSettings.setEnhancedTexturesEnabled(it) }
                    ),
                    SettingItem(
                        MaterialSymbolIcon("blur_linear"),
                        "Scroll edge blur",
                        "Soften the edge of lists as you scroll",
                        toggleState = progressiveScrollBlur,
                        onToggleChange = { appSettings.setProgressiveScrollBlur(it) },
                    )
                )
            )
        )

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerPadding.current.calculateBottomPadding()),
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            items(settingGroups.sortedBy { if (it.title == "Surfaces & Textures") 0 else 1 }, key = { "setting_${it.title}_${settingGroups.indexOf(it)}" }) { group ->
                Spacer(modifier = Modifier.height(24.dp))

                val materialItems = when (group.title) {
                    context.getString(R.string.settings_display_mode) -> {
                        buildList {
                            add(
                                Material3SettingsItem(
                                    icon = RhythmIcons.Settings,
                                    title = { Text(context.getString(R.string.settings_theme_mode)) },
                                    description = {
                                        Column {
                                            Text(context.getString(R.string.settings_theme_mode_desc))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            InfinitySegmentedRail(
                                                items = listOf(
                                                    InfinitySegmentItem(0, context.getString(R.string.settings_theme_system)),
                                                    InfinitySegmentItem(1, context.getString(R.string.settings_theme_light)),
                                                    InfinitySegmentItem(2, context.getString(R.string.settings_theme_dark)),
                                                ),
                                                selected = when {
                                                    useSystemTheme -> 0
                                                    !darkMode -> 1
                                                    else -> 2
                                                },
                                                onSelect = { index ->
                                                    when (index) {
                                                        0 -> {
                                                            appSettings.setUseSystemTheme(true)
                                                        }

                                                        1 -> {
                                                            appSettings.setUseSystemTheme(false)
                                                            appSettings.setDarkMode(false)
                                                        }

                                                        2 -> {
                                                            appSettings.setUseSystemTheme(false)
                                                            appSettings.setDarkMode(true)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                fullWidth = true,
                                            )
                                        }
                                    }
                                )
                            )

                            if (!useSystemTheme && darkMode && group.items.size > 1) {
                                add(
                                    toMaterial3SettingsItem(
                                        context = context,
                                        item = group.items[1],
                                        hapticFeedback = haptic
                                    )
                                )
                            }


                        }
                    }

                    "Surfaces & Textures" -> {
                        buildList {
                            addAll(
                                group.items.sortedBy { item -> if (item.title == "Enhanced Textures") 0 else 1 }.map { item ->
                                    toMaterial3SettingsItem(context = context, item = item, hapticFeedback = haptic)
                                }
                            )
                            if (enhancedTexturesEnabled) {
                                add(
                                    toMaterial3SettingsItem(
                                        context = context,
                                        hapticFeedback = haptic,
                                        item = SettingItem(
                                            icon = MaterialSymbolIcon("flare"),
                                            title = "Button Glow",
                                            description = if (enhancedTexturesScope == "ENTIRE_APP") {
                                                "Add a soft edge light to buttons"
                                            } else {
                                                "Available with the Whole App texture scope"
                                            },
                                            toggleState = buttonGlow,
                                            enabled = enhancedTexturesScope == "ENTIRE_APP",
                                            onToggleChange = appSettings::setButtonGlow,
                                        ),
                                    )
                                )
                                add(
                                    toMaterial3SettingsItem(
                                        context = context,
                                        hapticFeedback = haptic,
                                        item = SettingItem(
                                            icon = MaterialSymbolIcon("animation"),
                                            title = "Pill Physics",
                                            description = "Add rubber press physics and optical press bloom to pills and small buttons",
                                            toggleState = pillPhysicsEnabled,
                                            enabled = true,
                                            onToggleChange = appSettings::setPillPhysicsEnabled,
                                        ),
                                    )
                                )
                                add(
                                    Material3SettingsItem(
                                        icon = MaterialSymbolIcon("layers"),
                                        title = { Text("Texture Scope") },
                                        description = {
                                            val palette = InfinityTokens.palette()
                                            Column(Modifier.fillMaxWidth().selectableGroup()) {
                                                listOf(
                                                    "ENTIRE_APP" to "Whole App",
                                                    "BOTTOM_BAR" to "Bottom Bar and Quality Badge",
                                                ).forEach { (scope, label) ->
                                                    val selected = scope == enhancedTexturesScope
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .selectable(
                                                                selected = selected,
                                                                role = Role.RadioButton,
                                                                onClick = {
                                                                    if (!selected) {
                                                                        HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                                                                        appSettings.setEnhancedTexturesScope(scope)
                                                                    }
                                                                },
                                                            )
                                                            .padding(vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = label,
                                                            modifier = Modifier.weight(1f),
                                                            color = if (selected) palette.foreground else palette.mutedForeground,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        )
                                                        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                                            if (selected) {
                                                                Icon(
                                                                    icon = RhythmIcons.Check,
                                                                    contentDescription = null,
                                                                    tint = palette.foreground,
                                                                    size = 18.dp,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                )
                            }
                            add(
                                Material3SettingsItem(
                                    icon = MaterialSymbolIcon("opacity"),
                                    title = { Text("Surface clarity") },
                                    description = {
                                        Column {
                                            Text(
                                                text = "Adjust translucent frost density (${(infinityClarity * 100).toInt()}%)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            InfinitySlider(
                                                value = infinityClarity,
                                                onValueChange = { appSettings.setInfinityClarity(it) },
                                                valueRange = 0f..1f,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                )
                            )
                        }
                    }

                    context.getString(R.string.settings_color_customization) -> {
                        listOf(toMaterial3SettingsItem(context = context, item = group.items.first(), hapticFeedback = haptic))
                    }
                    else -> {
                        group.items.map { item ->
                            toMaterial3SettingsItem(context = context, item = item, hapticFeedback = haptic)
                        }
                    }
                }

                Material3SettingsGroup(
                    title = group.title,
                    items = materialItems,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            }

        }
    }

    // App Restart Dialog for theme changes
    if (showRestartDialog) {
        AppRestartDialog(
            onDismiss = { showRestartDialog = false },
            onRestart = {
                showRestartDialog = false
                chromahub.rhythm.app.util.AppRestarter.restartApp(context)
            },
            onContinue = {
                showRestartDialog = false
                // Continue without restart
            },
            message = restartDialogMessage
        )
    }

    FontSourceDialog(
        showDialog = showFontSourceDialog,
        onDismiss = { showFontSourceDialog = false },
        selectedFontSource = selectedFontSource,
        onFontSourceSelected = { selectedFontSource = it },
        appSettings = appSettings,
        customFontPath = customFontPath,
        context = context,
        haptic = haptic,
        onShowRestartDialog = { message ->
            showRestartDialog = true
            restartDialogMessage = message
        }
    )

    FontSelectionBottomSheet(
        showDialog = showFontSelectionDialog,
        onDismiss = { showFontSelectionDialog = false },
        fontOptions = fontOptions,
        currentFont = currentFont,
        selectedFontSource = selectedFontSource,
        onFontSelected = { selectedFont ->
            appSettings.setCustomFont(selectedFont)
            showFontSelectionDialog = false
            showRestartDialog = true
            restartDialogMessage = "Font changed. Restart the app to apply the new font."
        },
        appSettings = appSettings,
        context = context,
        haptic = haptic
    )
}


@Composable
fun ColorSchemePaletteRow(
    schemes: List<ColorSchemeOption>,
    currentScheme: String,
    onSchemeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteRowState = rememberLazyListState()
    LazyRow(
        state = paletteRowState,
        modifier = modifier
            .fillMaxWidth()
            .horizontalEdgeBlend(lazyListState = paletteRowState, fadeWidth = 14.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(schemes, key = { it.name }) { option ->
            ColorSchemeCircle(
                option = option,
                isSelected = currentScheme == option.name,
                onClick = { onSchemeSelected(option.name) }
            )
        }
    }
}

@Composable
fun ColorSchemeCircle(
    option: ColorSchemeOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clickScale = remember { Animatable(1f) }

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "colorSchemeScale"
    )

    val ringAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "colorSchemeRingAlpha"
    )

    val cornerSize by animateDpAsState(
        targetValue = if (isSelected) 24.dp else 35.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "colorSchemeCorner"
    )

    val ringCornerSize by animateDpAsState(
        targetValue = if (isSelected) 20.dp else 35.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "colorSchemeRingCorner"
    )

    val circleCorner by animateDpAsState(
        targetValue = if (isSelected) 14.dp else 24.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "colorSchemeCircleCorner"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    scope.launch {
                        clickScale.animateTo(0.92f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        clickScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    }
                    onClick()
                }
            )
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(70.dp)
                .graphicsLayer {
                    scaleX = clickScale.value
                    scaleY = clickScale.value
                }
                .clip(RoundedCornerShape(cornerSize))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (ringAlpha > 0.01f) {
                    val stroke = 2.5.dp.toPx()
                    val ringPad = 5.dp.toPx()
                    val ringSize = size.width - 2 * ringPad
                    val ringCorner = ringCornerSize.toPx()
                    drawRoundRect(
                        color = option.primaryColor.copy(alpha = ringAlpha),
                        style = Stroke(width = stroke),
                        cornerRadius = CornerRadius(ringCorner, ringCorner),
                        topLeft = Offset(ringPad, ringPad),
                        size = Size(ringSize, ringSize)
                    )
                }
            }
            Canvas(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
            ) {
                val cr = circleCorner.toPx()
                val w = size.width
                val h = size.height
                val halfW = w / 2f
                val halfH = h / 2f
                val topPath = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, w, halfH, CornerRadius(cr), CornerRadius(cr), CornerRadius.Zero, CornerRadius.Zero))
                }
                drawPath(topPath, color = option.primaryColor)
                val blPath = Path().apply {
                    addRoundRect(RoundRect(0f, halfH, halfW, h, CornerRadius.Zero, CornerRadius.Zero, CornerRadius.Zero, CornerRadius(cr)))
                }
                drawPath(blPath, color = option.secondaryColor)
                val brPath = Path().apply {
                    addRoundRect(RoundRect(halfW, halfH, w, h, CornerRadius.Zero, CornerRadius.Zero, CornerRadius(cr), CornerRadius.Zero))
                }
                drawPath(brPath, color = option.tertiaryColor)
            }

            if (isSelected) {
                Icon(
                    imageVector = RhythmIcons.Check,
                    contentDescription = stringResource(R.string.streaming_selected),
                    tint = if (option.primaryColor.luminance() > 0.5f) {
                        Color.Black.copy(alpha = 0.72f)
                    } else {
                        Color.White
                    },
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            alpha = ringAlpha
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = option.displayName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}








@Composable
fun FontCard(
    option: FontOption,
    isSelected: Boolean,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp),
    onSelect: () -> Unit
) {
    val palette = InfinityTokens.palette()
    val containerColor = if (isSelected) palette.fillControl else Color.Transparent
    val titleColor = palette.foreground
    val subtitleColor = palette.mutedForeground

    Surface(
        onClick = onSelect,
        color = containerColor,
        shape = shape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = option.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = RhythmIcons.CheckCircle,
                        contentDescription = stringResource(R.string.streaming_selected),
                        tint = palette.foreground,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.settings_quick_brown_fox),
                fontFamily = getFontFamilyByName(option.name),
                style = getFontPreviewStyle(option.name),
                color = palette.mutedForeground,
            )
        }
    }
}



@Composable
fun ThemeTipItem(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeIntensityDialog(
    showDialog: Boolean,
    onDismiss: () -> Unit,
    currentIntensity: String,
    onIntensitySelected: (String) -> Unit,
    context: Context,
    haptic: HapticFeedback
) {
    if (!showDialog) return

    val intensities = listOf(
        Triple("STANDARD", context.getString(R.string.theme_intensity_standard), context.getString(R.string.theme_intensity_standard_desc)),
        Triple("MEDIUM", context.getString(R.string.theme_intensity_medium), context.getString(R.string.theme_intensity_medium_desc)),
        Triple("VIVID", context.getString(R.string.theme_intensity_vivid), context.getString(R.string.theme_intensity_vivid_desc))
    )

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.COMPACT_DIALOG,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.primary
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        StandardBottomSheetHeader(
            title = context.getString(R.string.settings_theme_intensity),
            subtitle = context.getString(R.string.settings_theme_intensity_desc),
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
                    .padding(start = 24.dp, end = 24.dp + endPadding, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                intensities.forEachIndexed { index, (key, title, desc) ->
                    val isSelected = currentIntensity.equals(key, ignoreCase = true)
                    OxytocinSettingsPanel(
                        selected = isSelected,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                            onIntensitySelected(key)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = MaterialSymbolIcon("check"),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
