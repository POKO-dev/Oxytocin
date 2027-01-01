/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.MediaScanMode
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityHapticKind
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySectionCard
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySwitch
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.performInfinityHaptic
import chromahub.rhythm.app.shared.presentation.screens.settings.OxytocinSettingsOption
import chromahub.rhythm.app.util.StoragePathUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class QuickSetupPage(val heading: String) {
    WELCOME("Welcome to Oxytocin"),
    MUSIC("Music access"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OxytocinQuickSetupScreen(
    appSettings: AppSettings,
    musicViewModel: MusicViewModel,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val palette = InfinityTokens.palette()
    var page by rememberSaveable { mutableStateOf(QuickSetupPage.WELCOME) }
    var finishing by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    BackHandler(enabled = page != QuickSetupPage.WELCOME && !finishing) {
        page = QuickSetupPage.WELCOME
    }
    LaunchedEffect(page) { scroll.scrollTo(0) }

    val whitelistedFolders by appSettings.whitelistedFolders.collectAsState()
    val filterNonMusicAudio by appSettings.filterNonMusicAudio.collectAsState()
    val filterLossyAudio by appSettings.filterLossyAudio.collectAsState()

    val commonFolders = remember(context) {
        StoragePathUtils.getCommonMediaFolders(context)
    }
    val allDisplayedFolders = remember(commonFolders, whitelistedFolders) {
        (commonFolders + whitelistedFolders).distinct().sorted()
    }

    val scope = rememberCoroutineScope()

    fun hasAudioPermissionNow(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var localAudioGranted by remember { mutableStateOf(hasAudioPermissionNow()) }
    var requestedAccess by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        localAudioGranted = hasAudioPermissionNow()
    }

    val audioPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    fun finishQuickSetup() {
        if (finishing || !hasAudioPermissionNow()) return
        finishing = true
        val hasWhitelist = appSettings.whitelistedFolders.value.isNotEmpty() ||
            appSettings.whitelistedSongs.value.isNotEmpty()
        if (appSettings.mediaScanMode.value == MediaScanMode.WHITELIST && !hasWhitelist) {
            appSettings.setMediaScanMode(MediaScanMode.BLACKLIST)
        }
        musicViewModel.refreshLibrary(showMediaScanLoader = false, fullRescanReason = "quick_setup_start_listening")
        onFinish()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        localAudioGranted = hasAudioPermissionNow()
        if (!localAudioGranted) {
            Toast.makeText(context, "Audio access is needed to find your music.", Toast.LENGTH_SHORT).show()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val resolvedPath = runCatching {
                StoragePathUtils.getPathFromTreeUri(context, treeUri)
            }.getOrNull() ?: treeUri.path?.substringAfter("primary:", "")
                ?.takeIf { it.isNotBlank() }
                ?.let { "/storage/emulated/0/$it" }

            if (!resolvedPath.isNullOrBlank()) {
                appSettings.addFolderToWhitelist(resolvedPath)
                appSettings.setMediaScanMode(MediaScanMode.WHITELIST)
                appSettings.requestFullMediaRescanOnNextLaunch(reason = "quick_setup_folder_added")
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        val dir = File(resolvedPath)
                        if (dir.exists() && dir.isDirectory) {
                            val paths = dir.walkTopDown()
                                .filter { it.isFile }
                                .map { it.absolutePath }
                                .take(250)
                                .toList()
                                .toTypedArray()
                            if (paths.isNotEmpty()) {
                                MediaScannerConnection.scanFile(context, paths, null, null)
                            }
                        }
                    }
                }
                performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        InfinityAmbientHeaderGlow(
            modifier = Modifier.fillMaxWidth(),
            depth = 280.dp,
            peakAlpha = 0.26f,
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Step ${page.ordinal + 1} of ${QuickSetupPage.entries.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedForeground,
                )
                Text(
                    text = page.heading,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.foreground,
                )
                when (page) {
                    QuickSetupPage.WELCOME -> {
                        Text(
                            text = "Choose the music folders and filters for your local library.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.mutedForeground,
                        )
                    }

                    QuickSetupPage.MUSIC -> {
                        if (!localAudioGranted) {
                            Text(
                                text = "Allow audio access so Oxytocin can find and play music on this phone.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                            )
                            if (requestedAccess) {
                                InfinityPillButton(
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                        )
                                    },
                                    size = InfinityButtonSize.SM,
                                ) { Text("Open App Settings") }
                            }
                        }
                        QuickSetupMusicOptions(
                            allDisplayedFolders = allDisplayedFolders,
                            whitelistedFolders = whitelistedFolders,
                            filterNonMusicAudio = filterNonMusicAudio,
                            filterLossyAudio = filterLossyAudio,
                            onFolderToggle = { folder ->
                                if (folder in appSettings.whitelistedFolders.value) {
                                    appSettings.removeFolderFromWhitelist(folder)
                                } else {
                                    appSettings.addFolderToWhitelist(folder)
                                }
                                val hasSelection = appSettings.whitelistedFolders.value.isNotEmpty() ||
                                    appSettings.whitelistedSongs.value.isNotEmpty()
                                appSettings.setMediaScanMode(if (hasSelection) MediaScanMode.WHITELIST else MediaScanMode.BLACKLIST)
                            },
                            onAddFolder = { folderPickerLauncher.launch(null) },
                            onNonMusicFilterChange = appSettings::setFilterNonMusicAudio,
                            onLossyFilterChange = appSettings::setFilterLossyAudio,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page != QuickSetupPage.WELCOME) {
                    InfinityPillButton(
                        onClick = {
                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                            page = QuickSetupPage.WELCOME
                        },
                        enabled = !finishing,
                    ) { Text("Back") }
                }
                InfinityPillButton(
                    onClick = {
                        performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                        when {
                            page == QuickSetupPage.WELCOME -> page = QuickSetupPage.MUSIC
                            hasAudioPermissionNow() -> finishQuickSetup()
                            else -> {
                                requestedAccess = true
                                permissionLauncher.launch(audioPermissions)
                            }
                        }
                    },
                    enabled = !finishing,
                    modifier = Modifier.weight(1f),
                    tone = InfinityButtonTone.ACCENT,
                    size = InfinityButtonSize.LG,
                ) {
                    Text(
                        text = when (page) {
                            QuickSetupPage.WELCOME -> "Get Started"
                            QuickSetupPage.MUSIC -> if (localAudioGranted) "Start Listening" else "Allow Audio Access"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSetupMusicOptions(
    allDisplayedFolders: List<String>,
    whitelistedFolders: List<String>,
    filterNonMusicAudio: Boolean,
    filterLossyAudio: Boolean,
    onFolderToggle: (String) -> Unit,
    onAddFolder: () -> Unit,
    onNonMusicFilterChange: (Boolean) -> Unit,
    onLossyFilterChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val palette = InfinityTokens.palette()
    // Music Folders card
    InfinitySectionCard(
        title = "Music Folders",
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (whitelistedFolders.isEmpty()) {
                "Scanning all music folders by default, or tap folders below to pick only what you want."
            } else {
                "Scanning ${whitelistedFolders.size} selected folder${if (whitelistedFolders.size == 1) "" else "s"}."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedForeground,
        )
        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allDisplayedFolders.forEach { folder ->
                OxytocinSettingsOption(
                    label = folder.substringAfterLast('/').ifBlank { folder },
                    selected = folder in whitelistedFolders,
                    onClick = { onFolderToggle(folder) },
                )
            }
            InfinityPillButton(onClick = onAddFolder, size = InfinityButtonSize.SM) {
                Icon(MaterialSymbolIcon("create_new_folder"), null, Modifier.size(16.dp))
                Text("Add Folder")
            }
        }
    }

    // Smart Audio Filters card
    InfinitySectionCard(
        title = "Audio Filters",
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Filter Non-Music Audio",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.foreground,
                )
                Text(
                    text = "Auto-hide WhatsApp audio, voice notes, call recordings, and short clips",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                )
            }
            InfinitySwitch(
                checked = filterNonMusicAudio,
                onCheckedChange = {
                    onNonMusicFilterChange(it)
                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(palette.dividerHairline),
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lossless Only (Hide Lossy)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.foreground,
                )
                Text(
                    text = "Skip MP3, AAC, Ogg, and Opus files in favor of FLAC, ALAC, WAV, DSD, and Atmos",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                )
            }
            InfinitySwitch(
                checked = filterLossyAudio,
                onCheckedChange = {
                    onLossyFilterChange(it)
                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                },
            )
        }
    }
}
