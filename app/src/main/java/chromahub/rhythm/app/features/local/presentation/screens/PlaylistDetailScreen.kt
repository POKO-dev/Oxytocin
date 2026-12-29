/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityBlurEnabled
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinBlurAnimatedText
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFrostedPopover
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinIcons
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinProgressiveBackdropBlur
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinTabTitleMotion
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinAlertDialog
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.Icon

import android.content.Context
import androidx.compose.ui.focus.FocusRequester
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import chromahub.rhythm.app.shared.presentation.screens.settings.SettingsSearchBar
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import chromahub.rhythm.app.shared.presentation.components.dialogs.CustomizePlaylistImageDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Checkbox
import chromahub.rhythm.app.shared.presentation.components.common.RhythmSortMenuContent
import chromahub.rhythm.app.shared.presentation.components.common.RhythmSortMenuElevation
import chromahub.rhythm.app.shared.presentation.components.common.RhythmSortMenuShape
import chromahub.rhythm.app.shared.presentation.components.common.RhythmSortOption
import chromahub.rhythm.app.shared.presentation.components.common.HeaderAction
import chromahub.rhythm.app.shared.presentation.components.common.DownloadAllActionButton
import chromahub.rhythm.app.shared.presentation.components.common.DownloadAllActionButtonFullWidth
import chromahub.rhythm.app.shared.presentation.components.common.RhythmDetailActionButton
import chromahub.rhythm.app.shared.presentation.components.common.RhythmGroupedMenuContent
import chromahub.rhythm.app.shared.presentation.components.common.RhythmMenuItem
import chromahub.rhythm.app.shared.presentation.components.common.RhythmDetailActionButtonFullWidth
import chromahub.rhythm.app.shared.presentation.components.common.RhythmButtonType
import chromahub.rhythm.app.shared.presentation.components.common.OfflineSummaryLine
import chromahub.rhythm.app.shared.presentation.components.common.QualityChip
import chromahub.rhythm.app.shared.presentation.components.common.offlineGreen
import chromahub.rhythm.app.features.streaming.domain.model.AudioQuality
import chromahub.rhythm.app.features.streaming.domain.model.OfflineSummary
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveScrollBar
import chromahub.rhythm.app.shared.presentation.components.common.playlistDetailFastScrollLabel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.presentation.viewmodel.rememberMusicViewModel
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SongPickerBottomSheet
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.data.model.Playlist
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.player.MiniPlayer
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons.Search
import chromahub.rhythm.app.ui.LocalMiniPlayerPadding
import chromahub.rhythm.app.ui.UiConstants
import chromahub.rhythm.app.shared.presentation.components.common.CollapsibleHeaderScreen
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistExportDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistImportDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationProgressDialog
import chromahub.rhythm.app.shared.presentation.components.dialogs.PlaylistOperationResultDialog
import chromahub.rhythm.app.util.PlaylistImportExportUtils
import android.net.Uri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import chromahub.rhythm.app.shared.presentation.components.common.M3PlaceholderType
import chromahub.rhythm.app.util.ImageUtils
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.M3ImageUtils
import chromahub.rhythm.app.shared.presentation.components.common.rememberExpressiveShapeFor
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveFilledButton
import chromahub.rhythm.app.shared.presentation.theme.ExpressiveMaterialShape
import chromahub.rhythm.app.shared.presentation.theme.rememberExpressiveShape
import chromahub.rhythm.app.shared.presentation.components.common.ExpressiveShapeTarget
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import chromahub.rhythm.app.util.QueueEntry
import chromahub.rhythm.app.util.QueueEntryKeyTracker
import chromahub.rhythm.app.shared.presentation.components.player.formatDuration
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SongOverflowBottomSheet
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.SongInfoBottomSheet
import kotlinx.coroutines.delay // Import delay
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.collectAsState
import chromahub.rhythm.app.shared.presentation.components.player.PlayingEqIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.zIndex
import androidx.compose.material3.HorizontalDivider
import androidx.room.util.copy
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import chromahub.rhythm.app.util.windowScreenWidthDp
import chromahub.rhythm.app.util.windowScreenHeightDp

// Playlist sort order enum
enum class PlaylistSortOrder {
    TITLE_ASC, TITLE_DESC,
    ARTIST_ASC, ARTIST_DESC,
    ALBUM_ASC, ALBUM_DESC,
    DURATION_ASC, DURATION_DESC,
    DATE_ADDED_ASC, DATE_ADDED_DESC
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    currentSong: Song?,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPlayerClick: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit = {},
    onSongClick: (Song) -> Unit,
    onPlaySongFromPlaylist: ((Song, List<Song>) -> Unit)? = null,
    onBack: () -> Unit,
    onRemoveSong: (Song, String) -> Unit = { _, _ -> },
    onRenamePlaylist: (String) -> Unit = {},
    onDeletePlaylist: () -> Unit = {},
    onAddSongsToPlaylist: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onExportPlaylist: ((PlaylistImportExportUtils.PlaylistExportFormat) -> Unit)? = null,
    onExportPlaylistToCustomLocation: ((PlaylistImportExportUtils.PlaylistExportFormat, Uri) -> Unit)? = null,
    onImportPlaylist: ((Uri, (Result<String>) -> Unit, (() -> Unit)?) -> Unit)? = null,
    onReorderSongs: ((Int, Int) -> Unit)? = null,
    onUpdatePlaylistSongs: ((List<Song>) -> Unit)? = null,
    isStreamingPlaylist: Boolean = false,
    availableSongsPool: List<Song>? = null,
    onAddSongs: ((List<Song>) -> Unit)? = null,
    onRemoveSongs: ((List<Song>) -> Unit)? = null,
    onToggleDownload: ((Song) -> Unit)? = null,
    // "Download all" for server playlists (Go mode); the button is hidden while onDownloadAll is null.
    onDownloadAll: (() -> Unit)? = null,
    onCancelDownloadAll: () -> Unit = {},
    downloadedSongCount: Int = 0,
    activeDownloadProgress: Pair<Int, Int>? = null,
    downloadedSongIds: Set<String> = emptySet(),
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onAddToPlaylist: ((Song) -> Unit)? = null,
    onToggleFavorite: (Song) -> Unit = {},
    onGoToAlbum: (Song) -> Unit = {},
    onGoToArtist: (Song) -> Unit = {},
    onShare: (Song) -> Unit = {},
    musicViewModel: MusicViewModel = rememberMusicViewModel()
) {
    // Screen size detection for responsive UI
    val configuration = LocalConfiguration.current
    val screenWidthDp = windowScreenWidthDp()
    val screenHeightDp = windowScreenHeightDp()
    val isExtraSmallWidth = screenWidthDp < 360
    val isCompactWidth = screenWidthDp < 400
    val isMidWidth = screenWidthDp in 400..499
    val isTablet = screenWidthDp >= 600
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val isLandscapeTablet = isTablet && isLandscape
    val isCompactHeight = screenHeightDp < 600
    val isLargeHeight = screenHeightDp > 800

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showOperationProgress by remember { mutableStateOf(false) }
    var operationInProgress by remember { mutableStateOf("") }
    var operationResult by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var newPlaylistName by remember { mutableStateOf(playlist.name) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    var isReorderMode by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    var showSongOptionsSheet by remember { mutableStateOf(false) }
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var selectedSongForInfo by remember { mutableStateOf<Song?>(null) }
    var showSongInfo by remember { mutableStateOf(false) }
    var showSongInfoInEditMode by remember { mutableStateOf(false) }

    var currentArtworkUri by remember(playlist.id, playlist.artworkUri) {
        mutableStateOf(playlist.artworkUri)
    }
    var showCustomizeImageDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            musicViewModel.updatePlaylistArtwork(playlist.id, uri) {
                currentArtworkUri = uri
            }
        }
    }

    if (showCustomizeImageDialog) {
        CustomizePlaylistImageDialog(
            playlistName = playlist.name,
            onDismiss = { showCustomizeImageDialog = false },
            onSelectImage = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onResetImage = {
                musicViewModel.updatePlaylistArtwork(playlist.id, null) {
                    currentArtworkUri = null
                }
            }
        )
    }

    // Multi-select mode state
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedSongs by remember { mutableStateOf(setOf<String>()) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }

    // Song picker sheet state
    val coroutineScope = rememberCoroutineScope()
    val allSongs by musicViewModel.filteredSongs.collectAsState()
    val favoriteSongs by musicViewModel.favoriteSongs.collectAsState()
    var showSongPicker by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val appSettings = remember { chromahub.rhythm.app.shared.data.model.AppSettings.getInstance(context) }
    var pendingMetadataEditCompleteCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val writePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            musicViewModel.completeMetadataWriteAfterPermission(
                onSuccess = {
                    Toast.makeText(context, R.string.localnavigation_metadata_saved_successfully, Toast.LENGTH_SHORT).show()
                    pendingMetadataEditCompleteCallback?.invoke(true)
                    pendingMetadataEditCompleteCallback = null
                },
                onError = { errorMessage ->
                    Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
                    pendingMetadataEditCompleteCallback?.invoke(false)
                    pendingMetadataEditCompleteCallback = null
                }
            )
        } else {
            musicViewModel.cancelPendingMetadataWrite()
            pendingMetadataEditCompleteCallback?.invoke(false)
            pendingMetadataEditCompleteCallback = null
            Toast.makeText(context, R.string.localnavigation_permission_denied_changes_saved, Toast.LENGTH_LONG).show()
        }
    }
    val useHoursFormat by appSettings.useHoursInTimeFormat.collectAsState()
    val canEditPlaylist = !isStreamingPlaylist

    // Track current sort order for playlist - persisted via AppSettings
    val persistedSortOrder by appSettings.playlistDetailSortOrder.collectAsState()
    var currentPlaylistSort by remember(persistedSortOrder) {
        mutableStateOf(
            try { PlaylistSortOrder.valueOf(persistedSortOrder) }
            catch (_: Exception) { PlaylistSortOrder.TITLE_ASC }
        )
    }

    val keyTracker = remember(playlist.id) { QueueEntryKeyTracker<Song> { it.id } }
    var localPlaylistEntries by remember(playlist.id) {
        mutableStateOf(keyTracker.sync(playlist.songs))
    }
    var reorderHandleInUse by remember(playlist.id) { mutableStateOf(false) }
    var lastMovedFrom by remember(playlist.id) { mutableStateOf<Int?>(null) }
    var lastMovedTo by remember(playlist.id) { mutableStateOf<Int?>(null) }

    LaunchedEffect(playlist.id, playlist.songs) {
        if (!reorderHandleInUse) {
            localPlaylistEntries = keyTracker.sync(playlist.songs)
        }
    }

    BackHandler(enabled = isReorderMode) {
        isReorderMode = false
    }

    val currentOnUpdatePlaylistSongs by rememberUpdatedState(onUpdatePlaylistSongs)
    val currentOnReorderSongs by rememberUpdatedState(onReorderSongs)


    if (showRenameDialog) {
        OxytocinAlertDialog(
            onDismissRequest = { showRenameDialog = false },
            icon = {
                Icon(
                    imageVector = RhythmIcons.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text(context.getString(R.string.playlist_rename_title)) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text(context.getString(R.string.playlist_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                InfinityPillButton(tone = InfinityButtonTone.ACCENT,
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        onRenamePlaylist(newPlaylistName)
                        showRenameDialog = false
                    }
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("save", filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_save))
                }
            },
            dismissButton = {
                InfinityPillButton(onClick = {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                    showRenameDialog = false
                }) {
                    Icon(
                        imageVector = RhythmIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_cancel))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showDeleteDialog) {
        OxytocinAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = MaterialSymbolIcon("delete_forever", filled = true),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text(context.getString(R.string.playlist_delete_title)) },
            text = { Text(context.getString(R.string.dialog_delete_playlist_message, playlist.name)) },
            confirmButton = {
                InfinityPillButton(
                    tone = InfinityButtonTone.DANGER,
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        onDeletePlaylist()
                        showDeleteDialog = false
                    },
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("delete_forever", filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.button_delete))
                }
            },
            dismissButton = {
                InfinityPillButton(onClick = {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                    showDeleteDialog = false
                }) {
                    Icon(
                        imageVector = RhythmIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_cancel))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Bulk delete dialog
    if (showBulkDeleteDialog && selectedSongs.isNotEmpty()) {
        OxytocinAlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = MaterialSymbolIcon("delete_sweep", filled = true),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text(pluralStringResource(R.plurals.playlist_remove_songs_count, selectedSongs.size, selectedSongs.size)) },
            text = { Text(pluralStringResource(R.plurals.playlist_remove_songs_confirm, selectedSongs.size, selectedSongs.size)) },
            confirmButton = {
                InfinityPillButton(
                    tone = InfinityButtonTone.DANGER,
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        // Remove selected songs
                        val songsToRemove = selectedSongs.mapNotNull { songId -> playlist.songs.find { it.id == songId } }
                        if (onRemoveSongs != null) {
                            onRemoveSongs(songsToRemove)
                        } else {
                            songsToRemove.forEach { song ->
                                onRemoveSong(song, context.getString(R.string.playlist_removed_from_playlist, song.title))
                            }
                        }
                        selectedSongs = emptySet()
                        isMultiSelectMode = false
                        showBulkDeleteDialog = false
                    },
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("delete_sweep", filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.content_desc_remove))
                }
            },
            dismissButton = {
                InfinityPillButton(onClick = {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                    showBulkDeleteDialog = false
                }) {
                    Icon(
                        imageVector = RhythmIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_cancel))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Export dialog
    if (showExportDialog && (onExportPlaylist != null || onExportPlaylistToCustomLocation != null)) {
        PlaylistExportDialog(
            playlistName = playlist.name,
            onDismiss = { showExportDialog = false },
            onExport = { format ->
                operationInProgress = "Exporting"
                showOperationProgress = true
                onExportPlaylist?.invoke(format)
                showExportDialog = false
            },
            onExportToCustomLocation = { format, directoryUri ->
                operationInProgress = "Exporting"
                showOperationProgress = true
                onExportPlaylistToCustomLocation?.invoke(format, directoryUri)
                showExportDialog = false
            }
        )
    }

    // Import dialog
    if (showImportDialog && onImportPlaylist != null) {
        PlaylistImportDialog(
            onDismiss = { showImportDialog = false },
            onImport = { uri, onResult, onRestartRequired ->
                operationInProgress = "Importing"
                showOperationProgress = true
                onImportPlaylist(uri, onResult, onRestartRequired)
                showImportDialog = false
            }
        )
    }

    // Operation progress dialog
    if (showOperationProgress) {
        PlaylistOperationProgressDialog(
            operation = operationInProgress,
            onDismiss = { /* Cannot dismiss during operation */ }
        )
    }

    // Operation result dialog
    operationResult?.let { (message, isError) ->
        PlaylistOperationResultDialog(
            title = if (isError) context.getString(R.string.playlist_operation_failed) else context.getString(R.string.playlist_operation_complete),
            message = message,
            isError = isError,
            onDismiss = { operationResult = null }
        )
    }

    if (showSongOptionsSheet && selectedSongForOptions != null) {
        val targetSong = selectedSongForOptions!!
        SongOverflowBottomSheet(
            song = targetSong,
            onDismiss = { showSongOptionsSheet = false },
            onPlay = {
                onPlaySongFromPlaylist?.invoke(targetSong, playlist.songs) ?: onSongClick(targetSong)
                showSongOptionsSheet = false
            },
            onPlayNext = {
                onPlayNext(targetSong)
                showSongOptionsSheet = false
                Toast.makeText(context, context.getString(R.string.will_play_next, targetSong.title), Toast.LENGTH_SHORT).show()
            },
            onAddToQueue = {
                onAddToQueue(targetSong)
                showSongOptionsSheet = false
                Toast.makeText(context, context.getString(R.string.added_to_queue, targetSong.title), Toast.LENGTH_SHORT).show()
            },
            isFavorite = favoriteSongs.contains(targetSong.id),
            onToggleFavorite = {
                onToggleFavorite(targetSong)
            },
            onAddToPlaylist = onAddToPlaylist?.let { addToPlaylist ->
                {
                    addToPlaylist(targetSong)
                    showSongOptionsSheet = false
                }
            },
            onGoToAlbum = {
                onGoToAlbum(targetSong)
                showSongOptionsSheet = false
            },
            onGoToArtist = {
                onGoToArtist(targetSong)
                showSongOptionsSheet = false
            },
            onShowSongInfo = {
                selectedSongForInfo = targetSong
                showSongInfoInEditMode = false
                showSongInfo = true
                showSongOptionsSheet = false
            },
            onEditSong = if (!isStreamingPlaylist) {
                {
                    selectedSongForInfo = targetSong
                    showSongInfoInEditMode = true
                    showSongInfo = true
                    showSongOptionsSheet = false
                }
            } else null,
            onRemoveFromPlaylist = if (canEditPlaylist || isStreamingPlaylist) {
                {
                    onRemoveSong(targetSong, context.getString(R.string.playlist_removed_from_playlist, targetSong.title))
                    showSongOptionsSheet = false
                }
            } else null,
            onAddToBlacklist = if (!isStreamingPlaylist) {
                {
                    appSettings.addToBlacklist(targetSong.id)
                    Toast.makeText(
                        context,
                        context.getString(R.string.song_added_to_blacklist_format, targetSong.title),
                        Toast.LENGTH_SHORT
                    ).show()
                    showSongOptionsSheet = false
                }
            } else null,
            onDeleteSong = if (!isStreamingPlaylist) {
                {
                    musicViewModel.deleteSong(targetSong)
                    showSongOptionsSheet = false
                }
            } else null,
            onShare = {
                onShare(targetSong)
                showSongOptionsSheet = false
            },
            isDownloaded = if (isStreamingPlaylist) targetSong.id in downloadedSongIds else null,
            onToggleDownload = if (isStreamingPlaylist && onToggleDownload != null) {
                {
                    onToggleDownload(targetSong)
                    showSongOptionsSheet = false
                }
            } else null,
            isStreaming = isStreamingPlaylist
        )
    }

    val songsPool = if (isStreamingPlaylist && availableSongsPool != null) availableSongsPool else allSongs
    val availableSongs = remember(songsPool, playlist.songs) {
        val playlistSongIds = playlist.songs.map { it.id }.toSet()
        songsPool.filter { song -> song.id !in playlistSongIds }
    }

    if (showSongPicker) {
        SongPickerBottomSheet(
            targetPlaylist = playlist,
            availableSongs = availableSongs,
            onDismissRequest = { showSongPicker = false },
            onAddSongsToPlaylist = { songs ->
                if (onAddSongs != null) {
                    operationInProgress = "Adding"
                    showOperationProgress = true
                    onAddSongs(songs)
                    showOperationProgress = false
                    val message = if (songs.size == 1) {
                        "Added ${songs[0].title} to ${playlist.name}"
                    } else {
                        "Added ${songs.size} songs to ${playlist.name}"
                    }
                    operationResult = Pair(message, false)
                    showSongPicker = false
                } else {
                    operationInProgress = "Adding"
                    showOperationProgress = true
                    val (successCount, playlistName) = musicViewModel.addSongsToPlaylist(songs, playlist.id)
                    showOperationProgress = false
                    val message = when {
                        successCount == 0 -> "No songs added - they may already be in the playlist"
                        successCount == songs.size -> "Added $successCount songs to $playlistName"
                        else -> "Added $successCount of ${songs.size} songs to $playlistName"
                    }
                    operationResult = Pair(message, false)
                    showSongPicker = false
                }
            },
            sheetState = sheetState
        )
    }

    // Song Info Bottom Sheet
    if (showSongInfo && selectedSongForInfo != null) {
        SongInfoBottomSheet(
            song = selectedSongForInfo,
            onDismiss = {
                showSongInfo = false
                showSongInfoInEditMode = false
                selectedSongForInfo = null
            },
            startInEditMode = showSongInfoInEditMode,
            appSettings = appSettings,
            isStreamingMode = isStreamingPlaylist,
            onEditSong = { title, artist, album, genre, year, trackNumber, artworkUri, removeArtwork, albumArtist, composer, discNumber, onComplete ->
                pendingMetadataEditCompleteCallback = onComplete
                try {
                    musicViewModel.saveMetadataChanges(
                        song = selectedSongForInfo!!,
                        title = title,
                        artist = artist,
                        album = album,
                        genre = genre,
                        year = year,
                        trackNumber = trackNumber,
                        artworkUri = artworkUri,
                        removeArtwork = removeArtwork,
                        albumArtist = albumArtist,
                        composer = composer,
                        discNumber = discNumber,
                        onSuccess = { fileWriteSucceeded ->
                            if (fileWriteSucceeded) {
                                Toast.makeText(context, R.string.localnavigation_metadata_saved_successfully_to, Toast.LENGTH_SHORT).show()
                            }
                            pendingMetadataEditCompleteCallback?.invoke(true)
                            pendingMetadataEditCompleteCallback = null
                        },
                        onError = { errorMessage ->
                            Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
                            pendingMetadataEditCompleteCallback?.invoke(false)
                            pendingMetadataEditCompleteCallback = null
                        },
                        onPermissionRequired = { pendingRequest ->
                            try {
                                val intentSenderRequest = androidx.activity.result.IntentSenderRequest.Builder(
                                    pendingRequest.intentSender
                                ).build()
                                writePermissionLauncher.launch(intentSenderRequest)
                            } catch (e: Exception) {
                                Toast.makeText(context, context.getString(R.string.failed_to_request_permission, e.message ?: ""), Toast.LENGTH_LONG).show()
                                musicViewModel.cancelPendingMetadataWrite()
                                pendingMetadataEditCompleteCallback?.invoke(false)
                                pendingMetadataEditCompleteCallback = null
                            }
                        }
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, context.getString(R.string.unexpected_error, e.message ?: ""), Toast.LENGTH_LONG).show()
                    android.util.Log.w("PlaylistDetailScreen", "Metadata update failed for song: ${selectedSongForInfo!!.title}", e)
                    pendingMetadataEditCompleteCallback?.invoke(false)
                    pendingMetadataEditCompleteCallback = null
                }
            },
            onShowLyricsEditor = { }
        )
    }

    val playlistHazeState = rememberHazeState()
    var playlistSortAnchor by remember { mutableStateOf<Rect?>(null) }
    var playlistMoreAnchor by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize()) {
        if (isLandscapeTablet) {
            Box(Modifier.fillMaxSize().hazeSource(state = playlistHazeState)) {
    CollapsibleHeaderScreen(
        title = playlist.name,
        containerColor = MaterialTheme.colorScheme.background,
        showBackButton = true,
        onBackClick = {
            if (showSearchBar) {
                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                showSearchBar = false
                searchQuery = ""
            } else if (isReorderMode) {
                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                isReorderMode = false
            } else {
                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                onBack()
            }
        },
        headerActions = buildList {
            if (playlist.isDefault || playlist.songs.size > 1) {
                add(
                    HeaderAction(
                        contentDescription = context.getString(R.string.content_desc_sort_songs),
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            showSortMenu = true
                        },
                        content = {
                            val sortText = when (currentPlaylistSort) {
                                PlaylistSortOrder.TITLE_ASC, PlaylistSortOrder.TITLE_DESC -> "Title"
                                PlaylistSortOrder.ARTIST_ASC, PlaylistSortOrder.ARTIST_DESC -> "Artist"
                                PlaylistSortOrder.ALBUM_ASC, PlaylistSortOrder.ALBUM_DESC -> "Album"
                                PlaylistSortOrder.DURATION_ASC, PlaylistSortOrder.DURATION_DESC -> "Duration"
                                PlaylistSortOrder.DATE_ADDED_ASC, PlaylistSortOrder.DATE_ADDED_DESC -> "Date Added"
                            }
                            val sortArrowIcon = when (currentPlaylistSort) {
                                PlaylistSortOrder.TITLE_ASC, PlaylistSortOrder.ARTIST_ASC, PlaylistSortOrder.ALBUM_ASC,
                                PlaylistSortOrder.DURATION_ASC, PlaylistSortOrder.DATE_ADDED_ASC -> RhythmIcons.ArrowUpward
                                else -> RhythmIcons.ArrowDownward
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = RhythmIcons.Sort,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = sortText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = sortArrowIcon,
                                    contentDescription = if (currentPlaylistSort.name.endsWith("_ASC")) "Ascending" else "Descending",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                )
            }

            if (canEditPlaylist || isStreamingPlaylist) {
                add(
                    HeaderAction(
                        icon = RhythmIcons.More,
                        contentDescription = context.getString(R.string.playlist_more_options),
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            showMenu = true
                        }
                    )
                )
            }
        },
        headerContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp)
                    .graphicsLayer { 
                        shadowElevation = 0f
                        clip = false
                    }
            ) {
                AnimatedVisibility(
                    visible = showSearchBar && !isTablet,
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(
                        animationSpec = tween(durationMillis = 300)
                    ),
                    exit = shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 200)
                    )
                ) {
                    SettingsSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        focusRequester = searchFocusRequester,
                        hint = "Find a track in this playlist"
                    )
                }

                // Button Group for Play All and Shuffle - Sticky (hidden when empty). Only the
                // landscape split view has its own buttons, so a portrait tablet or an unfolded
                // foldable (width >= 600dp, portrait) keeps this row; it used to get no buttons at all.
                AnimatedVisibility(
                    visible = playlist.songs.isNotEmpty() && !isLandscapeTablet,
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(
                        animationSpec = tween(durationMillis = 300)
                    ),
                    exit = shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 200)
                    )
                ) {
                val isPlaylistActive = remember(currentSong, playlist.songs) {
                    currentSong != null && playlist.songs.any { it.id == currentSong.id }
                }
                val isPlaylistPlaying = isPlaylistActive && isPlaying
                val isShuffleActive by musicViewModel.isShuffleEnabled.collectAsState()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp)
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Play All Button - Equal sizing with text
                        RhythmDetailActionButton(
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                if (isPlaylistActive) {
                                    onPlayPause()
                                } else {
                                    onPlayAll()
                                }
                            },
                            isFirst = true,
                            isLast = false,
                            icon = if (isPlaylistPlaying) RhythmIcons.Pause else RhythmIcons.Play,
                            text = if (isPlaylistPlaying) stringResource(R.string.action_pause) else if (isPlaylistActive) stringResource(R.string.action_resume) else stringResource(R.string.action_play_all),
                            fontWeight = FontWeight.Bold
                        )

                        RhythmDetailActionButton(
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                onShufflePlay()
                            },
                            type = if (isPlaylistActive && isShuffleActive) RhythmButtonType.Filled else RhythmButtonType.Tonal,
                            isFirst = false,
                            isLast = true,
                            icon = RhythmIcons.Shuffle,
                            text = stringResource(R.string.action_shuffle),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (onDownloadAll != null) {
                        DownloadAllActionButtonFullWidth(
                            songCount = playlist.songs.size,
                            downloadedSongCount = downloadedSongCount,
                            activeDownloadProgress = activeDownloadProgress,
                            onDownloadAll = onDownloadAll,
                            onCancelDownloadAll = onCancelDownloadAll
                        )
                    }
                }
                }
            }
        }
    ) { modifier ->
        if (isLandscapeTablet) {
            // Tablet split-view layout: Left side (art + controls), Right side (song list)
            Box(modifier = modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Column: Playlist Art and Controls
                Column(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 48.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val context = LocalContext.current

                    // Playlist artwork
                    val playlistArtSize = 180.dp
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier.size(playlistArtSize)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (canEditPlaylist) {
                                        Modifier.clickable {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            showCustomizeImageDialog = true
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            shape = rememberExpressiveShapeFor(
                                ExpressiveShapeTarget.PLAYLIST_ART,
                                fallbackShape = RoundedCornerShape(32.dp)
                            ),
                            tonalElevation = 8.dp,
                            shadowElevation = 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (currentArtworkUri != null) {
                                    M3ImageUtils.PlaylistImage(
                                        imageUrl = currentArtworkUri,
                                        playlistName = playlist.name,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                RoundedCornerShape(32.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = RhythmIcons.PlaylistFilled,
                                            contentDescription = null,
                                            modifier = Modifier.size(90.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (canEditPlaylist) {
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .padding(4.dp)
                                    .clickable {
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                        showCustomizeImageDialog = true
                                    },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                                shadowElevation = 4.dp
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = RhythmIcons.Edit,
                                        contentDescription = stringResource(R.string.content_desc_edit_image),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Playlist info
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))

                        // Action buttons
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (playlist.songs.isNotEmpty()) {
                                val isPlaylistActive = remember(currentSong, playlist.songs) {
                                    currentSong != null && playlist.songs.any { it.id == currentSong.id }
                                }
                                val isPlaylistPlaying = isPlaylistActive && isPlaying
                                val isShuffleActive by musicViewModel.isShuffleEnabled.collectAsState()

                                // Play All button
                                RhythmDetailActionButtonFullWidth(
                                    onClick = {
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                        if (isPlaylistActive) {
                                            onPlayPause()
                                        } else {
                                            onPlayAll()
                                        }
                                    },
                                    icon = if (isPlaylistPlaying) RhythmIcons.Pause else RhythmIcons.Play,
                                    text = if (isPlaylistPlaying) stringResource(R.string.action_pause) else if (isPlaylistActive) stringResource(R.string.action_resume) else stringResource(R.string.action_play_all),
                                    fontWeight = FontWeight.Normal
                                )

                                // Shuffle button
                                RhythmDetailActionButtonFullWidth(
                                    onClick = {
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                        onShufflePlay()
                                    },
                                    type = if (isPlaylistActive && isShuffleActive) RhythmButtonType.Filled else RhythmButtonType.Tonal,
                                    icon = RhythmIcons.Shuffle,
                                    iconSize = 24.dp,
                                    text = stringResource(R.string.action_shuffle),
                                    fontWeight = FontWeight.Normal,
                                    contentDescription = stringResource(R.string.content_desc_shuffle_play)
                                )

                                if (onDownloadAll != null) {
                                    DownloadAllActionButtonFullWidth(
                                        songCount = playlist.songs.size,
                                        downloadedSongCount = downloadedSongCount,
                                        activeDownloadProgress = activeDownloadProgress,
                                        onDownloadAll = onDownloadAll,
                                        onCancelDownloadAll = onCancelDownloadAll
                                    )
                                }
                            }

                            // Add Songs button
                            val pdPalette = InfinityTokens.palette()
                            InfinityPillButton(
                                onClick = {
                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                    showSongPicker = true
                                },
                                tone = InfinityButtonTone.ACCENT,
                                size = InfinityButtonSize.LG,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = RhythmIcons.Add,
                                    contentDescription = null,
                                    tint = pdPalette.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.playlist_add_songs_button),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = pdPalette.onPrimary,
                                )
                            }

                            // Search button
                            InfinityPillButton(
                                onClick = {
                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) {
                                        searchQuery = ""
                                    }
                                },
                                tone = if (showSearchBar) InfinityButtonTone.ACCENT else InfinityButtonTone.SURFACE,
                                size = InfinityButtonSize.LG,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val searchFg = if (showSearchBar) pdPalette.onPrimary else pdPalette.foreground
                                Icon(
                                    imageVector = RhythmIcons.Search,
                                    contentDescription = null,
                                    tint = searchFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (showSearchBar) "Searching" else "Search",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = searchFg,
                                )
                            }
                        }
                    }
                }

                // Right Column: Song List with Search
                Box(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 32.dp, vertical = 12.dp)
                ) {
                    val filteredEntries = remember(localPlaylistEntries, searchQuery) {
                        if (searchQuery.isBlank()) {
                            localPlaylistEntries
                        } else {
                            localPlaylistEntries.filter { entry ->
                                val song = entry.item
                                song.title.contains(searchQuery, ignoreCase = true) ||
                                        song.artist.contains(searchQuery, ignoreCase = true) ||
                                        song.album.contains(searchQuery, ignoreCase = true)
                            }
                        }
                    }
                    val filteredSongs = remember(filteredEntries) { filteredEntries.map { it.item } }

                    val listState = rememberLazyListState()

                    val reorderableState = rememberReorderableLazyListState(
                        lazyListState = listState,
                        onMove = { from, to ->
                            val fromKey = from.key as? Long ?: return@rememberReorderableLazyListState
                            val toKey = to.key as? Long ?: return@rememberReorderableLazyListState
                            val fromIndex = localPlaylistEntries.indexOfFirst { it.entryId == fromKey }
                            val toIndex = localPlaylistEntries.indexOfFirst { it.entryId == toKey }
                            if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                                if (lastMovedFrom == null) {
                                    lastMovedFrom = fromIndex
                                }
                                lastMovedTo = toIndex

                                val updated = localPlaylistEntries.toMutableList()
                                val moved = updated.removeAt(fromIndex)
                                updated.add(toIndex, moved)
                                keyTracker.updateEntries(updated)
                                localPlaylistEntries = updated
                            }
                        }
                    )
                    val isReordering by remember {
                        derivedStateOf { reorderableState.isAnyItemDragging }
                    }
                    var wasDragging by remember { mutableStateOf(false) }

                    LaunchedEffect(isReordering) {
                        if (wasDragging && !isReordering) {
                            wasDragging = false
                            val fromIndex = lastMovedFrom
                            val toIndex = lastMovedTo
                            lastMovedFrom = null
                            lastMovedTo = null

                            if (fromIndex != null && toIndex != null && fromIndex != toIndex) {
                                if (currentOnUpdatePlaylistSongs != null) {
                                    currentOnUpdatePlaylistSongs?.invoke(localPlaylistEntries.map { it.item })
                                } else if (currentOnReorderSongs != null) {
                                    currentOnReorderSongs?.invoke(fromIndex, toIndex)
                                }
                            }
                        } else if (isReordering) {
                            wasDragging = true
                        }
                    }

                    LaunchedEffect(showSearchBar) {
                        if (showSearchBar) {
                            listState.animateScrollToItem(0)
                        }
                    }

                    val canScroll by remember(listState) { derivedStateOf { listState.canScrollForward || listState.canScrollBackward } }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = !(isReordering || reorderHandleInUse),
                        contentPadding = PaddingValues(
                            start = 0.dp,
                            end = if (canScroll && !isReorderMode) 28.dp else 0.dp,
                            top = 16.dp,
                            bottom = 20.dp
                        )
                    ) {
                        item {
                            Column {
                                AnimatedVisibility(
                                    visible = showSearchBar,
                                    enter = expandVertically(
                                        animationSpec = spring(
                                            dampingRatio = 0.86f,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    ) + fadeIn(
                                        animationSpec = tween(durationMillis = 300)
                                    ),
                                    exit = shrinkVertically(
                                        animationSpec = spring(
                                            dampingRatio = 0.86f,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    ) + fadeOut(
                                        animationSpec = tween(durationMillis = 200)
                                    )
                                ) {
                                    SettingsSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                        focusRequester = searchFocusRequester,
                                        hint = "Find a track in this playlist"
                                    )
                                }
                            }
                        }

                        if (isReorderMode && filteredEntries.isNotEmpty()) {
                            item(key = "reorder_header") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbolIcon("reorder"),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = stringResource(R.string.playlist_reorder_songs_title),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        InfinityPillButton(
                                            tone = InfinityButtonTone.ACCENT,
                                            size = InfinityButtonSize.SM,
                                            onClick = {
                                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                                isReorderMode = false
                                            },
                                        ) {
                                            Icon(
                                                imageVector = RhythmIcons.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.ui_done))
                                        }
                                    }
                                }
                            }
                        }

                        // Song count and total time header
                        if (filteredSongs.isNotEmpty()) {
                            item {
                                val totalDurationMs = filteredSongs.sumOf { it.duration }
                                val durationSeconds = totalDurationMs / 1000
                                val hours = durationSeconds / 3600
                                val minutes = (durationSeconds % 3600) / 60
                                val timeText = when {
                                    hours > 0 && minutes > 0 -> "$hours hr $minutes mins"
                                    hours > 0 -> "$hours hr"
                                    else -> "$minutes mins"
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (filteredSongs.size == 1) "1 song • $timeText" else "${filteredSongs.size} songs • $timeText",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val offline = remember(filteredSongs, downloadedSongIds, isStreamingPlaylist) {
                                        if (isStreamingPlaylist) OfflineSummary.of(filteredSongs, downloadedSongIds, { it.id }, { it.codec })
                                        else OfflineSummary.NONE
                                    }
                                    OfflineSummaryLine(offline, modifier = Modifier.padding(top = 4.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }

                        // Empty state
                        if (filteredSongs.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillParentMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val emptyPalette = InfinityTokens.palette()
                                    val emptyHdr = LocalOxytocinHdrConfig.current
                                    val emptyAccent = if (emptyHdr.uiHdrActive) {
                                        emptyPalette.accent.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, emptyHdr)
                                    } else {
                                        emptyPalette.mutedForeground
                                    }
                                    InfinitySurface(
                                        variant = InfinitySurfaceVariant.CARD,
                                        shape = RoundedCornerShape(28.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 28.dp, vertical = 32.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .background(emptyPalette.fillBar, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = RhythmIcons.MusicNote,
                                                    contentDescription = null,
                                                    tint = emptyAccent,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            Text(
                                                text = if (searchQuery.isNotEmpty()) context.getString(R.string.nav_no_matching_songs) else context.getString(R.string.playlist_no_songs_yet),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = emptyPalette.foreground,
                                                textAlign = TextAlign.Center
                                            )

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Text(
                                                text = if (searchQuery.isNotEmpty()) context.getString(R.string.playlist_search_no_matches_desc) else context.getString(R.string.playlist_no_songs_yet_desc),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = emptyPalette.mutedForeground,
                                                textAlign = TextAlign.Center,
                                                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.3
                                            )

                                            if (searchQuery.isEmpty()) {
                                                Spacer(modifier = Modifier.height(20.dp))
                                                InfinityPillButton(
                                                    tone = InfinityButtonTone.ACCENT,
                                                    size = InfinityButtonSize.MD,
                                                    onClick = {
                                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                                        showSongPicker = true
                                                    },
                                                ) {
                                                    Icon(
                                                        imageVector = RhythmIcons.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(stringResource(R.string.playlist_add_songs_button))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Song items
                            itemsIndexed(filteredEntries, key = { _, entry -> entry.entryId }) { index, entry ->
                                val song = entry.item
                                ReorderableItem(
                                    state = reorderableState,
                                    key = entry.entryId,
                                    enabled = isReorderMode,
                                    animateItemModifier = Modifier.animateItem(
                                        fadeInSpec = tween(durationMillis = 0),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        fadeOutSpec = tween(durationMillis = 0)
                                    )
                                ) { isDragging ->
                                    val handleModifier = if (isReorderMode) {
                                        Modifier.draggableHandle(
                                            onDragStarted = {
                                                reorderHandleInUse = true
                                                HapticUtils.performHapticFeedback(context, haptics, HapticType.MEDIUM)
                                            },
                                            onDragStopped = {
                                                reorderHandleInUse = false
                                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            }
                                        )
                                    } else Modifier

                                    PlaylistSongItem(
                                        song = song,
                                        onClick = {
                                            if (isMultiSelectMode) {
                                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                                selectedSongs = if (selectedSongs.contains(song.id)) {
                                                    selectedSongs - song.id
                                                } else {
                                                    selectedSongs + song.id
                                                }
                                                return@PlaylistSongItem
                                            }
                                            if (isReorderMode) {
                                                return@PlaylistSongItem
                                            }
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            onPlaySongFromPlaylist?.invoke(song, playlist.songs) ?: onSongClick(song)
                                        },
                                        onRemove = { message -> onRemoveSong(song, message) },
                                        currentSong = currentSong,
                                        isPlaying = isPlaying,
                                        useHoursFormat = useHoursFormat,
                                        isDownloaded = isStreamingPlaylist && song.id in downloadedSongIds,
                                        qualityLabel = if (isStreamingPlaylist) AudioQuality.label(song.codec, song.bitrate, song.sampleRate) else null,
                                        isReorderMode = isReorderMode,
                                        isDragging = isDragging,
                                        index = index,
                                        totalCount = filteredEntries.size,
                                        onMoveUp = null,
                                        onMoveDown = null,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = selectedSongs.contains(song.id),
                                        onMoreClick = if (!isReorderMode) {
                                            {
                                                selectedSongForOptions = song
                                                showSongOptionsSheet = true
                                            }
                                        } else null,
                                        dragHandleModifier = handleModifier
                                    )
                                }
                            }
                        }
                    }

                    if (!isReorderMode && filteredSongs.isNotEmpty()) {
                        val playlistDetailFastScrollLabelProvider = remember(filteredSongs, currentPlaylistSort) {
                            { index: Int ->
                                playlistDetailFastScrollLabel(
                                    song = filteredSongs.getOrNull(index),
                                    sortOrder = currentPlaylistSort
                                )
                            }
                        }
                        ExpressiveScrollBar(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp, top = 16.dp, bottom = 20.dp),
                            listState = listState,
                            dragLabelProvider = playlistDetailFastScrollLabelProvider
                        )
                    }

                    val canScrollTabletList by remember(listState) {
                        derivedStateOf { listState.canScrollBackward }
                    }
                    val tabletListBlendAlpha by animateFloatAsState(
                        targetValue = if (!isReorderMode && canScrollTabletList) 1f else 0f,
                        animationSpec = tween(durationMillis = 200),
                        label = "tabletListBlendAlpha"
                    )
                    if (tabletListBlendAlpha > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .align(Alignment.TopCenter)
                                .graphicsLayer { alpha = tabletListBlendAlpha }
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.surface,
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.32f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .zIndex(5f)
                        )
                    }
                }
            }
            }
        }
    }
        }
    } else {
        // Phone/Compact layout: open full-bleed Oxytocin layout matching Library Songs
        val playlistPalette = InfinityTokens.palette()
        val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
        val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val headerBarHeight = chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
        val ambientArtwork = currentArtworkUri ?: playlist.songs.firstOrNull()?.artworkUri
        val ambientPalette = rememberLivingAmbientPalette(ambientArtwork)
        val playlistHdr = LocalOxytocinHdrConfig.current

        BackHandler(enabled = showSearchBar || isMultiSelectMode) {
            when {
                showSearchBar -> {
                    showSearchBar = false
                    searchQuery = ""
                }
                isMultiSelectMode -> {
                    isMultiSelectMode = false
                    selectedSongs = emptySet()
                }
            }
        }

        val filteredEntries = remember(localPlaylistEntries, searchQuery) {
            if (searchQuery.isBlank()) {
                localPlaylistEntries
            } else {
                localPlaylistEntries.filter { entry ->
                    val song = entry.item
                    song.title.contains(searchQuery, ignoreCase = true) ||
                        song.artist.contains(searchQuery, ignoreCase = true) ||
                        song.album.contains(searchQuery, ignoreCase = true)
                }
            }
        }
        val filteredSongs = remember(filteredEntries) { filteredEntries.map { it.item } }

        val listState = rememberLazyListState()
        val reorderableState = rememberReorderableLazyListState(
            lazyListState = listState,
            onMove = { from, to ->
                val fromKey = from.key as? Long ?: return@rememberReorderableLazyListState
                val toKey = to.key as? Long ?: return@rememberReorderableLazyListState
                val fromIndex = localPlaylistEntries.indexOfFirst { it.entryId == fromKey }
                val toIndex = localPlaylistEntries.indexOfFirst { it.entryId == toKey }
                if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                    if (lastMovedFrom == null) lastMovedFrom = fromIndex
                    lastMovedTo = toIndex
                    val updated = localPlaylistEntries.toMutableList()
                    val moved = updated.removeAt(fromIndex)
                    updated.add(toIndex, moved)
                    keyTracker.updateEntries(updated)
                    localPlaylistEntries = updated
                }
            }
        )
        val isReordering by remember { derivedStateOf { reorderableState.isAnyItemDragging } }
        var wasDragging by remember { mutableStateOf(false) }
        LaunchedEffect(isReordering) {
            if (wasDragging && !isReordering) {
                wasDragging = false
                val fromIndex = lastMovedFrom
                val toIndex = lastMovedTo
                lastMovedFrom = null
                lastMovedTo = null
                if (fromIndex != null && toIndex != null && fromIndex != toIndex) {
                    if (currentOnUpdatePlaylistSongs != null) {
                        currentOnUpdatePlaylistSongs?.invoke(localPlaylistEntries.map { it.item })
                    } else if (currentOnReorderSongs != null) {
                        currentOnReorderSongs?.invoke(fromIndex, toIndex)
                    }
                }
            } else if (isReordering) {
                wasDragging = true
            }
        }

        LaunchedEffect(showSearchBar) {
            if (showSearchBar) {
                listState.animateScrollToItem(0)
            }
        }

        val isScrolled by remember(listState) {
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6 }
        }
        val canScroll by remember(listState) {
            derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
        }
        val needsPlaylistHaze = showMenu || showSortMenu || isScrolled
        var playlistHazeActive by remember { mutableStateOf(false) }
        LaunchedEffect(needsPlaylistHaze) {
            if (needsPlaylistHaze) {
                playlistHazeActive = true
            } else {
                delay(220L)
                playlistHazeActive = false
            }
        }

        var songPendingRemove by remember { mutableStateOf<Song?>(null) }
        songPendingRemove?.let { target ->
            OxytocinAlertDialog(
                onDismissRequest = { songPendingRemove = null },
                icon = {
                    Icon(
                        imageVector = MaterialSymbolIcon("remove_circle_outline", filled = true),
                        contentDescription = null,
                        tint = playlistPalette.danger,
                        modifier = Modifier.size(28.dp),
                    )
                },
                title = { Text(stringResource(R.string.playlist_remove_song)) },
                text = { Text(stringResource(R.string.playlist_remove_song_confirm, target.title)) },
                confirmButton = {
                    InfinityPillButton(
                        tone = InfinityButtonTone.DANGER,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            onRemoveSong(target, context.getString(R.string.playlist_removed_from_playlist, target.title))
                            songPendingRemove = null
                        },
                    ) {
                        Text(stringResource(R.string.content_desc_remove))
                    }
                },
                dismissButton = {
                    InfinityPillButton(onClick = { songPendingRemove = null }) {
                        Text(stringResource(R.string.ui_cancel))
                    }
                },
                shape = RoundedCornerShape(24.dp),
            )
        }

        val isPlaylistActive = remember(currentSong, playlist.songs) {
            currentSong != null && playlist.songs.any { it.id == currentSong.id }
        }
        val isPlaylistPlaying = isPlaylistActive && isPlaying
        val isShuffleActive by musicViewModel.isShuffleEnabled.collectAsState()
        val offline = remember(filteredSongs, downloadedSongIds, isStreamingPlaylist) {
            if (isStreamingPlaylist) OfflineSummary.of(filteredSongs, downloadedSongIds, { it.id }, { it.codec })
            else OfflineSummary.NONE
        }

        val totalDurationText = remember(filteredSongs) {
            val totalSeconds = filteredSongs.sumOf { it.duration } / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            when {
                hours > 0 && minutes > 0 -> "$hours hr $minutes min"
                hours > 0 -> "$hours hr"
                else -> "$minutes min"
            }
        }
        val songCountLabel = remember(filteredSongs.size, totalDurationText) {
            val count = if (filteredSongs.size == 1) "1 song" else "${filteredSongs.size} songs"
            if (filteredSongs.isEmpty()) "Empty playlist" else "$count · $totalDurationText"
        }

        val heroShape = RoundedCornerShape(24.dp)
        val heroRim = remember(playlistPalette.isDark, playlistHdr.uiHdrActive, ambientPalette.accent) {
            val base = if (playlistPalette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
            if (playlistHdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, playlistHdr) else base
        }
        val heroHalo = remember(ambientPalette.accent, playlistPalette.isDark, playlistHdr.uiHdrActive) {
            val base = ambientPalette.accent.copy(alpha = if (playlistPalette.isDark) 0.28f else 0.18f)
            if (playlistHdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, playlistHdr) else base
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(playlistPalette.background),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (progressiveScrollBlur) Modifier.hazeSource(state = playlistHazeState) else Modifier),
            ) {
                InfinityAmbientHeaderGlow(
                    modifier = Modifier.align(Alignment.TopCenter),
                    leftColor = if (ambientArtwork != null) ambientPalette.seamLeft else null,
                    rightColor = if (ambientArtwork != null) ambientPalette.seamRight else null,
                    depth = 420.dp,
                    peakAlpha = if (ambientArtwork != null) 0.28f else 0.14f,
                )

                LazyColumn(
                    state = listState,
                    userScrollEnabled = !(isReordering || reorderHandleInUse),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = statusBarsTop + headerBarHeight + 8.dp,
                        bottom = (LocalMiniPlayerPadding.current.calculateBottomPadding() + 24.dp).coerceAtLeast(108.dp),
                    ),
                ) {
                    item(key = "playlist_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(232.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.radialGradient(
                                                colorStops = chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops(
                                                    0f to heroHalo,
                                                    0.55f to heroHalo.copy(alpha = heroHalo.alpha * 0.36f),
                                                    1f to heroHalo.hdrTransparent(),
                                                )
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(196.dp)
                                        .then(
                                            if (canEditPlaylist) {
                                                Modifier.clickable {
                                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                                    showCustomizeImageDialog = true
                                                }
                                            } else Modifier
                                        ),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(heroShape)
                                            .background(playlistPalette.fillCard)
                                            .border(width = 1.dp, color = heroRim, shape = heroShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        when {
                                            currentArtworkUri != null -> {
                                                M3ImageUtils.PlaylistImage(
                                                    imageUrl = currentArtworkUri,
                                                    playlistName = playlist.name,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            playlist.songs.isNotEmpty() -> {
                                                PlaylistArtCollage(
                                                    songs = playlist.songs,
                                                    playlistName = playlist.name,
                                                )
                                            }
                                            else -> {
                                                Icon(
                                                    imageVector = RhythmIcons.PlaylistFilled,
                                                    contentDescription = null,
                                                    tint = playlistPalette.mutedForeground,
                                                    modifier = Modifier.size(56.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (canEditPlaylist) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .offset(x = (-8).dp, y = (-8).dp)
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(playlistPalette.fillBar)
                                                .border(0.75.dp, heroRim, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = RhythmIcons.Edit,
                                                contentDescription = stringResource(R.string.content_desc_edit_image),
                                                tint = playlistPalette.foreground,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = playlist.name,
                                modifier = Modifier.oxytocinTabTitleMotion(),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                ),
                                color = playlistPalette.foreground,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = songCountLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = playlistPalette.mutedForeground,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OfflineSummaryLine(offline, modifier = Modifier.padding(top = 4.dp))
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    if (playlist.songs.isNotEmpty()) {
                        item(key = "playlist_actions") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = if (canScroll && !isReorderMode) 28.dp else 20.dp)
                                    .padding(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    InfinityPillButton(
                                        onClick = {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                            if (isPlaylistActive) onPlayPause() else onPlayAll()
                                        },
                                        tone = InfinityButtonTone.ACCENT,
                                        size = InfinityButtonSize.MD,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        OxytocinIcons.PlayPauseMorph(
                                            isPlaying = isPlaylistPlaying,
                                            modifier = Modifier.size(18.dp),
                                            tint = playlistPalette.onPrimary,
                                        )
                                        Text(
                                            text = when {
                                                isPlaylistPlaying -> stringResource(R.string.action_pause)
                                                isPlaylistActive -> stringResource(R.string.action_resume)
                                                else -> stringResource(R.string.action_play_all)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                    InfinityPillButton(
                                        onClick = {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                            onShufflePlay()
                                        },
                                        tone = if (isPlaylistActive && isShuffleActive) InfinityButtonTone.ACCENT else InfinityButtonTone.SURFACE,
                                        size = InfinityButtonSize.MD,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = RhythmIcons.Shuffle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.action_shuffle),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (onDownloadAll != null) {
                                    DownloadAllActionButtonFullWidth(
                                        songCount = playlist.songs.size,
                                        downloadedSongCount = downloadedSongCount,
                                        activeDownloadProgress = activeDownloadProgress,
                                        onDownloadAll = onDownloadAll,
                                        onCancelDownloadAll = onCancelDownloadAll,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "playlist_search") {
                        AnimatedVisibility(
                            visible = showSearchBar,
                            enter = expandVertically(InfinityMotion.settleSpring()) + fadeIn(InfinityMotion.fastTween()),
                            exit = shrinkVertically(InfinityMotion.fastTween()) + fadeOut(InfinityMotion.fastTween()),
                        ) {
                            SettingsSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                focusRequester = searchFocusRequester,
                                hint = "Find a track in this playlist",
                            )
                        }
                    }

                    if (isReorderMode && filteredEntries.isNotEmpty()) {
                        item(key = "reorder_header") {
                            InfinitySurface(
                                variant = InfinitySurfaceVariant.CARD,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = MaterialSymbolIcon("reorder"),
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp),
                                            tint = playlistPalette.mutedForeground,
                                        )
                                        Text(
                                            text = stringResource(R.string.playlist_reorder_songs_title),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = playlistPalette.foreground,
                                        )
                                    }
                                    InfinityPillButton(
                                        onClick = {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                            isReorderMode = false
                                        },
                                        tone = InfinityButtonTone.ACCENT,
                                        size = InfinityButtonSize.SM,
                                    ) {
                                        Text(stringResource(R.string.ui_done))
                                    }
                                }
                            }
                        }
                    }

                    if (isMultiSelectMode && filteredSongs.isNotEmpty()) {
                        item(key = "multiselect_header") {
                            InfinitySurface(
                                variant = InfinitySurfaceVariant.CARD,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    TextButton(
                                        onClick = {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            selectedSongs = if (selectedSongs.size == filteredSongs.size) {
                                                emptySet()
                                            } else {
                                                filteredSongs.map { it.id }.toSet()
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selectedSongs.size == filteredSongs.size) {
                                                MaterialSymbolIcon("check_box")
                                            } else {
                                                MaterialSymbolIcon("check_box_outline_blank")
                                            },
                                            contentDescription = null,
                                            tint = playlistPalette.foreground,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${selectedSongs.size} selected",
                                            color = playlistPalette.foreground,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (selectedSongs.isNotEmpty()) {
                                            InfinityPillButton(
                                                onClick = {
                                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                                    showBulkDeleteDialog = true
                                                },
                                                tone = InfinityButtonTone.DANGER,
                                                size = InfinityButtonSize.SM,
                                            ) {
                                                Text(stringResource(R.string.content_desc_remove))
                                            }
                                        }
                                        InfinityPillButton(
                                            onClick = {
                                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                                isMultiSelectMode = false
                                                selectedSongs = emptySet()
                                            },
                                            tone = InfinityButtonTone.ACCENT,
                                            size = InfinityButtonSize.SM,
                                        ) {
                                            Text(stringResource(R.string.ui_done))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredSongs.isEmpty()) {
                        item(key = "playlist_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 56.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                InfinitySurface(
                                    variant = InfinitySurfaceVariant.CARD,
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 28.dp, vertical = 32.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(playlistPalette.foreground.copy(alpha = 0.08f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = RhythmIcons.MusicNote,
                                                contentDescription = null,
                                                tint = playlistPalette.foreground.copy(alpha = 0.85f),
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                        Spacer(Modifier.height(16.dp))
                                        Text(
                                            text = if (searchQuery.isNotEmpty()) context.getString(R.string.nav_no_matching_songs)
                                            else context.getString(R.string.playlist_no_songs_yet),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = playlistPalette.foreground,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (searchQuery.isNotEmpty()) context.getString(R.string.playlist_search_no_matches_desc)
                                            else context.getString(R.string.playlist_no_songs_yet_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = playlistPalette.mutedForeground,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (searchQuery.isEmpty() && (onAddSongs != null || !isStreamingPlaylist)) {
                                            Spacer(Modifier.height(20.dp))
                                            InfinityPillButton(
                                                onClick = {
                                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                                    showSongPicker = true
                                                },
                                                tone = InfinityButtonTone.ACCENT,
                                                size = InfinityButtonSize.MD,
                                            ) {
                                                Icon(
                                                    imageVector = RhythmIcons.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(stringResource(R.string.playlist_add_songs_button))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredEntries, key = { _, entry -> entry.entryId }) { idx, entry ->
                            val song = entry.item
                            ReorderableItem(
                                state = reorderableState,
                                key = entry.entryId,
                                enabled = isReorderMode,
                                animateItemModifier = Modifier.animateItem(
                                    fadeInSpec = tween(durationMillis = 0),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                    fadeOutSpec = tween(durationMillis = 0),
                                ),
                            ) { isDragging ->
                                val handleModifier = if (isReorderMode) {
                                    Modifier.draggableHandle(
                                        onDragStarted = {
                                            reorderHandleInUse = true
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.MEDIUM)
                                        },
                                        onDragStopped = {
                                            reorderHandleInUse = false
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                        },
                                    )
                                } else Modifier

                                OxytocinPlaylistSongRow(
                                    song = song,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    useHoursFormat = useHoursFormat,
                                    isReorderMode = isReorderMode,
                                    isDragging = isDragging,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = selectedSongs.contains(song.id),
                                    isDownloaded = isStreamingPlaylist && song.id in downloadedSongIds,
                                    qualityLabel = if (isStreamingPlaylist) AudioQuality.label(song.codec, song.bitrate, song.sampleRate) else null,
                                    onClick = {
                                        if (isMultiSelectMode) {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            selectedSongs = if (selectedSongs.contains(song.id)) {
                                                selectedSongs - song.id
                                            } else {
                                                selectedSongs + song.id
                                            }
                                        } else if (!isReorderMode) {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            onPlaySongFromPlaylist?.invoke(song, playlist.songs) ?: onSongClick(song)
                                        }
                                    },
                                    onMoreClick = if (!isReorderMode) {
                                        {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                            selectedSongForOptions = song
                                            showSongOptionsSheet = true
                                        }
                                    } else null,
                                    onRemoveClick = if (isMultiSelectMode) {
                                        {
                                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                            songPendingRemove = song
                                        }
                                    } else null,
                                    dragHandleModifier = handleModifier,
                                    index = idx,
                                    totalCount = filteredEntries.size,
                                    modifier = Modifier.padding(end = if (canScroll && !isReorderMode) 12.dp else 0.dp),
                                )
                            }
                        }
                    }

                    item(key = "playlist_bottom_spacer") {
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (!isReorderMode && filteredSongs.isNotEmpty()) {
                    val playlistDetailFastScrollLabelProvider = remember(filteredSongs, currentPlaylistSort) {
                        { index: Int ->
                            playlistDetailFastScrollLabel(
                                song = filteredSongs.getOrNull(index),
                                sortOrder = currentPlaylistSort,
                            )
                        }
                    }
                    ExpressiveScrollBar(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(
                                end = 4.dp,
                                top = statusBarsTop + headerBarHeight + 8.dp,
                                bottom = (LocalMiniPlayerPadding.current.calculateBottomPadding() + 20.dp).coerceAtLeast(108.dp),
                            ),
                        listState = listState,
                        dragLabelProvider = playlistDetailFastScrollLabelProvider,
                    )
                }
            }

            val scrollStrength = {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 80f).coerceIn(0f, 1f)
            }
            OxytocinTopProgressiveBlurOverlay(
                hazeState = playlistHazeState,
                visible = isScrolled,
                progressiveEnabled = progressiveScrollBlur,
                strength = scrollStrength,
            )

            OxytocinFloatingTopHeader(
                title = playlist.name,
                showBackButton = true,
                onBackClick = {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                    when {
                        showSearchBar -> {
                            showSearchBar = false
                            searchQuery = ""
                        }
                        isReorderMode -> isReorderMode = false
                        isMultiSelectMode -> {
                            isMultiSelectMode = false
                            selectedSongs = emptySet()
                        }
                        else -> onBack()
                    }
                },
                hazeState = if (playlistHazeActive) playlistHazeState else null,
                titleAlpha = {
                    if (listState.firstVisibleItemIndex > 0) 1f
                    else ((listState.firstVisibleItemScrollOffset - 420f) / 120f).coerceIn(0f, 1f)
                },
                actions = {
                    if (onAddSongs != null || !isStreamingPlaylist) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton(
                            icon = RhythmIcons.Add,
                            contentDescription = stringResource(R.string.content_desc_add_songs),
                            hazeState = if (playlistHazeActive) playlistHazeState else null,
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                showSongPicker = true
                            },
                        )
                    }
                    if (playlist.songs.isNotEmpty()) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton(
                            icon = if (showSearchBar) RhythmIcons.Close else RhythmIcons.Search,
                            contentDescription = if (showSearchBar) "Close search" else "Search",
                            hazeState = if (playlistHazeActive) playlistHazeState else null,
                            active = showSearchBar,
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) searchQuery = ""
                            },
                        )
                    }
                    if (playlist.isDefault || playlist.songs.size > 1) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton(
                            icon = RhythmIcons.Sort,
                            contentDescription = context.getString(R.string.content_desc_sort_songs),
                            hazeState = if (playlistHazeActive) playlistHazeState else null,
                            active = showSortMenu,
                            modifier = Modifier.onGloballyPositioned { playlistSortAnchor = it.boundsInWindow() },
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                showMenu = false
                                showSortMenu = !showSortMenu
                            },
                        )
                    }
                    if (canEditPlaylist || isStreamingPlaylist) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton(
                            icon = RhythmIcons.More,
                            contentDescription = context.getString(R.string.playlist_more_options),
                            hazeState = if (playlistHazeActive) playlistHazeState else null,
                            active = showMenu,
                            modifier = Modifier.onGloballyPositioned { playlistMoreAnchor = it.boundsInWindow() },
                            onClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                showSortMenu = false
                                showMenu = !showMenu
                            },
                        )
                    }
                },
            )
        }
    }
        val menuPosition = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 62.dp, end = 16.dp)
        OxytocinFrostedPopover(
            visible = showMenu,
            hazeState = playlistHazeState,
            onDismiss = { showMenu = false },
            anchor = playlistMoreAnchor,
            modifier = menuPosition,
        ) {
            val isDefault = playlist.isDefault
        val playlistMenuItems = buildList {
        // Add songs option
        if (onAddSongs != null || !isStreamingPlaylist) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_add_songs_button),
                    icon = RhythmIcons.Add,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        showSongPicker = true
                    }
                )
            )
        }

        // Reorder songs option
        if (isDefault || ((onReorderSongs != null || onUpdatePlaylistSongs != null) && playlist.songs.isNotEmpty())) {
            add(
                RhythmMenuItem(
                    title = if (isReorderMode) context.getString(R.string.playlist_done_reordering) else context.getString(R.string.playlist_reorder_songs),
                    icon = if (isReorderMode) RhythmIcons.Check else MaterialSymbolIcon("reorder"),
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        isReorderMode = !isReorderMode
                        // Exit multi-select mode and search when entering reorder mode
                        if (isReorderMode) {
                            isMultiSelectMode = false
                            selectedSongs = emptySet()
                            showSearchBar = false
                            searchQuery = ""
                        }
                    }
                )
            )
        }

        // Select songs option (multi-select mode)
        if (playlist.songs.isNotEmpty()) {
            add(
                RhythmMenuItem(
                    title = if (isMultiSelectMode) "Cancel selection" else "Select songs",
                    icon = if (isMultiSelectMode) RhythmIcons.Close else MaterialSymbolIcon("check_box"),
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        isMultiSelectMode = !isMultiSelectMode
                        // Exit reorder mode when entering multi-select mode
                        if (isMultiSelectMode) {
                            isReorderMode = false
                        } else {
                            selectedSongs = emptySet()
                        }
                    }
                )
            )
        }

        // Export playlist option
        if (!isDefault && (onExportPlaylist != null || onExportPlaylistToCustomLocation != null)) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_action_export),
                    icon = MaterialSymbolIcon("file_upload"),
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        showExportDialog = true
                    }
                )
            )
        }

        // Import playlist option
        if (!isDefault && onImportPlaylist != null) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_action_import),
                    icon = RhythmIcons.Actions.Download,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        showImportDialog = true
                    }
                )
            )
        }

        // Customize playlist image option (local playlists only)
        if (canEditPlaylist) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_action_customize_image),
                    icon = RhythmIcons.Image,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showMenu = false
                        showCustomizeImageDialog = true
                    }
                )
            )
        }

        // Rename playlist option
        if (!isDefault) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_action_rename),
                    icon = RhythmIcons.Edit,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        showMenu = false
                        newPlaylistName = playlist.name
                        showRenameDialog = true
                    }
                )
            )
        }

        // Delete playlist option
        if (!isDefault) {
            add(
                RhythmMenuItem(
                    title = stringResource(R.string.playlist_action_delete),
                    icon = RhythmIcons.Delete,
                    iconContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    iconTint = MaterialTheme.colorScheme.onErrorContainer,
                    isDestructive = true,
                    onClick = {
                        showMenu = false
                        showDeleteDialog = true
                    }
                )
            )
        }
        }
        RhythmGroupedMenuContent(items = playlistMenuItems)
        }
        OxytocinFrostedPopover(
            visible = showSortMenu,
            hazeState = playlistHazeState,
            onDismiss = { showSortMenu = false },
            anchor = playlistSortAnchor,
            modifier = menuPosition,
        ) {
        val currentKey = when (currentPlaylistSort) {
            PlaylistSortOrder.TITLE_ASC, PlaylistSortOrder.TITLE_DESC -> "TITLE"
            PlaylistSortOrder.ARTIST_ASC, PlaylistSortOrder.ARTIST_DESC -> "ARTIST"
            PlaylistSortOrder.ALBUM_ASC, PlaylistSortOrder.ALBUM_DESC -> "ALBUM"
            PlaylistSortOrder.DURATION_ASC, PlaylistSortOrder.DURATION_DESC -> "DURATION"
            PlaylistSortOrder.DATE_ADDED_ASC, PlaylistSortOrder.DATE_ADDED_DESC -> "DATE_ADDED"
        }
        val isAscending = when (currentPlaylistSort) {
            PlaylistSortOrder.TITLE_ASC, PlaylistSortOrder.ARTIST_ASC, PlaylistSortOrder.ALBUM_ASC, PlaylistSortOrder.DURATION_ASC, PlaylistSortOrder.DATE_ADDED_ASC -> true
            else -> false
        }

        fun getPlaylistDetailSortOrder(key: String, asc: Boolean): PlaylistSortOrder {
            return when (key) {
                "TITLE" -> if (asc) PlaylistSortOrder.TITLE_ASC else PlaylistSortOrder.TITLE_DESC
                "ARTIST" -> if (asc) PlaylistSortOrder.ARTIST_ASC else PlaylistSortOrder.ARTIST_DESC
                "ALBUM" -> if (asc) PlaylistSortOrder.ALBUM_ASC else PlaylistSortOrder.ALBUM_DESC
                "DURATION" -> if (asc) PlaylistSortOrder.DURATION_ASC else PlaylistSortOrder.DURATION_DESC
                "DATE_ADDED" -> if (asc) PlaylistSortOrder.DATE_ADDED_ASC else PlaylistSortOrder.DATE_ADDED_DESC
                else -> PlaylistSortOrder.TITLE_ASC
            }
        }

        val sortOptions = listOf(
            RhythmSortOption("TITLE", context.getString(R.string.library_sort_title), RhythmIcons.SortByAlpha),
            RhythmSortOption("ARTIST", context.getString(R.string.library_sort_artist), RhythmIcons.ArtistFilled),
            RhythmSortOption("ALBUM", context.getString(R.string.library_sort_album), RhythmIcons.Music.Album),
            RhythmSortOption("DURATION", context.getString(R.string.sort_duration), MaterialSymbolIcon("timer", filled = true)),
            RhythmSortOption("DATE_ADDED", context.getString(R.string.library_sort_date_added), RhythmIcons.DateRange)
        )

        RhythmSortMenuContent(
            selectedKey = currentKey,
            isAscending = isAscending,
            options = sortOptions,
            onKeySelected = { key ->
                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                val newOrder = getPlaylistDetailSortOrder(key, isAscending)
                currentPlaylistSort = newOrder
                appSettings.setPlaylistDetailSortOrder(newOrder.name)
                showSortMenu = false
                val sortedSongs = when (newOrder) {
                    PlaylistSortOrder.TITLE_ASC -> playlist.songs.sortedBy { it.title.lowercase() }
                    PlaylistSortOrder.TITLE_DESC -> playlist.songs.sortedByDescending { it.title.lowercase() }
                    PlaylistSortOrder.ARTIST_ASC -> playlist.songs.sortedBy { it.artist.lowercase() }
                    PlaylistSortOrder.ARTIST_DESC -> playlist.songs.sortedByDescending { it.artist.lowercase() }
                    PlaylistSortOrder.ALBUM_ASC -> playlist.songs.sortedBy { it.album.lowercase() }
                    PlaylistSortOrder.ALBUM_DESC -> playlist.songs.sortedByDescending { it.album.lowercase() }
                    PlaylistSortOrder.DURATION_ASC -> playlist.songs.sortedBy { it.duration }
                    PlaylistSortOrder.DURATION_DESC -> playlist.songs.sortedByDescending { it.duration }
                    PlaylistSortOrder.DATE_ADDED_ASC -> playlist.songs.sortedBy { it.dateAdded }
                    PlaylistSortOrder.DATE_ADDED_DESC -> playlist.songs.sortedByDescending { it.dateAdded }
                }
                localPlaylistEntries = keyTracker.sync(sortedSongs)
                onUpdatePlaylistSongs?.invoke(sortedSongs)
            },
            onDirectionToggled = { asc ->
                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                val newOrder = getPlaylistDetailSortOrder(currentKey, asc)
                currentPlaylistSort = newOrder
                appSettings.setPlaylistDetailSortOrder(newOrder.name)
                showSortMenu = false
                val sortedSongs = when (newOrder) {
                    PlaylistSortOrder.TITLE_ASC -> playlist.songs.sortedBy { it.title.lowercase() }
                    PlaylistSortOrder.TITLE_DESC -> playlist.songs.sortedByDescending { it.title.lowercase() }
                    PlaylistSortOrder.ARTIST_ASC -> playlist.songs.sortedBy { it.artist.lowercase() }
                    PlaylistSortOrder.ARTIST_DESC -> playlist.songs.sortedByDescending { it.artist.lowercase() }
                    PlaylistSortOrder.ALBUM_ASC -> playlist.songs.sortedBy { it.album.lowercase() }
                    PlaylistSortOrder.ALBUM_DESC -> playlist.songs.sortedByDescending { it.album.lowercase() }
                    PlaylistSortOrder.DURATION_ASC -> playlist.songs.sortedBy { it.duration }
                    PlaylistSortOrder.DURATION_DESC -> playlist.songs.sortedByDescending { it.duration }
                    PlaylistSortOrder.DATE_ADDED_ASC -> playlist.songs.sortedBy { it.dateAdded }
                    PlaylistSortOrder.DATE_ADDED_DESC -> playlist.songs.sortedByDescending { it.dateAdded }
                }
                localPlaylistEntries = keyTracker.sync(sortedSongs)
                onUpdatePlaylistSongs?.invoke(sortedSongs)
            }
        )
        }
    }
}

@Composable
private fun AnimateIn(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 300, delayMillis = 50),
        label = "alpha"
    )

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.95f,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    Box(
        modifier = modifier.graphicsLayer(
            alpha = alpha,
            scaleX = scale,
            scaleY = scale
        )
    ) {
        content()
    }
}

@Composable
fun PlaylistSongItem(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: ((String) -> Unit)? = null,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    useHoursFormat: Boolean = false,
    isReorderMode: Boolean = false,
    isDragging: Boolean = false,
    index: Int = 0,
    totalCount: Int = 0,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    dragHandleModifier: Modifier = Modifier,
    isDownloaded: Boolean = false,
    qualityLabel: String? = null
) {
    val context = LocalContext.current
    var showRemoveDialog by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current // Capture haptics here
    val isCurrentSong = currentSong?.id == song.id

    // Animated colors for current song
    val titleColor by animateColorAsState(
        targetValue = if (isCurrentSong && !isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(300),
        label = "titleColor"
    )
    val artistColor by animateColorAsState(
        targetValue = if (isCurrentSong && !isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        animationSpec = tween(300),
        label = "artistColor"
    )
    val albumColor by animateColorAsState(
        targetValue = if (isCurrentSong && !isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        animationSpec = tween(300),
        label = "albumColor"
    )
    val durationColor by animateColorAsState(
        targetValue = if (isCurrentSong && !isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        animationSpec = tween(300),
        label = "durationColor"
    )

    // Remove confirmation dialog (only show if onRemove is provided)
    if (showRemoveDialog && onRemove != null) {
        OxytocinAlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            icon = {
                Icon(
                    imageVector = MaterialSymbolIcon("remove_circle_outline", filled = true),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text(stringResource(R.string.playlist_remove_song)) },
            text = { Text(stringResource(R.string.playlist_remove_song_confirm, song.title)) },
            confirmButton = {
                InfinityPillButton(
                    tone = InfinityButtonTone.DANGER,
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT) // Use captured haptics
                        onRemove(context.getString(R.string.playlist_removed_from_playlist, song.title))
                        showRemoveDialog = false
                    },
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("remove_circle_outline", filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.content_desc_remove))
                }
            },
            dismissButton = {
                InfinityPillButton(onClick = {
                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT) // Use captured haptics
                    showRemoveDialog = false
                }) {
                    Icon(
                        imageVector = RhythmIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_cancel))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Update container color for selection
    val selectionContainerColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
            isCurrentSong -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "selectionContainerColor"
    )

    // Add scale animation for reorder and select modes
    val itemScale by animateFloatAsState(
        targetValue = if (isDragging) 1.005f else if (isReorderMode || isMultiSelectMode) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "itemScale"
    )

    // Keep drag state visually flat (no lift/shadow effect while dragging)
    val itemElevation by animateDpAsState(
        targetValue = if (isDragging) 0.dp else if (isReorderMode) 1.dp else 2.dp,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "itemElevation"
    )

    Surface(
        onClick = onClick,
        color = selectionContainerColor,
        shape = if (isCurrentSong || isSelected || isDragging) {
            RoundedCornerShape(18.dp)
        } else {
            groupedPlaylistDetailItemShape(index, totalCount)
        },
        tonalElevation = itemElevation,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox for multi-select mode
            AnimatedVisibility(
                visible = isMultiSelectMode,
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeOut()
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            // Enhanced album art with expressive shape support
            Box {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = rememberExpressiveShapeFor(
                        ExpressiveShapeTarget.SONG_ART,
                        fallbackShape = RoundedCornerShape(12.dp)
                    ),
                    tonalElevation = 4.dp,
                    border = if (isCurrentSong && !isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimary) else if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null
                ) {
                    M3ImageUtils.TrackImage(
                        imageUrl = song.artworkUri,
                        trackName = song.title,
                        modifier = Modifier.fillMaxSize(),
                        applyExpressiveShape = false
                    )
                }
                if (isCurrentSong && isPlaying) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(20.dp)
                            .offset(x = 4.dp, y = 4.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 0.dp
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayingEqIcon(
                                modifier = Modifier.size(width = 12.dp, height = 10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                isPlaying = isPlaying,
                                bars = 3
                            )
                        }
                    }
                }
            }

            // Enhanced song info with better typography
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isCurrentSong) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = titleColor
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isDownloaded) {
                        Icon(
                            imageVector = MaterialSymbolIcon("check_circle", filled = true),
                            contentDescription = stringResource(R.string.streaming_downloaded),
                            tint = if (isCurrentSong && !isSelected) MaterialTheme.colorScheme.onPrimary else offlineGreen(),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (qualityLabel != null) {
                        QualityChip(label = qualityLabel, highlighted = isCurrentSong && !isSelected)
                    }
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = artistColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (song.album.isNotEmpty() && song.album != song.artist) {
                    Text(
                        text = song.album,
                        style = MaterialTheme.typography.bodySmall,
                        color = albumColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Duration display (hide in reorder mode to make room for buttons)
            if (song.duration > 0 && !isReorderMode) {
                Text(
                    text = formatDuration(song.duration, useHoursFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = durationColor,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }

            // Show reorder buttons, remove button, or 3-dot menu depending on mode
            if (isReorderMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDragging) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    tonalElevation = if (isDragging) 0.dp else 1.dp,
                    modifier = Modifier
                        .size(36.dp)
                        .then(dragHandleModifier)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = RhythmIcons.DragHandle,
                            contentDescription = stringResource(R.string.content_desc_drag_reorder),
                            tint = if (isDragging) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else if (isMultiSelectMode && onRemove != null) {
                // Remove button only shown in multi-select mode
                FilledIconButton(
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                        showRemoveDialog = true
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = RhythmIcons.Remove,
                        contentDescription = stringResource(R.string.cd_remove_from_playlist),
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                FilledIconButton(
                    onClick = {
                        HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                        onMoreClick?.invoke()
                    },
                    modifier = Modifier
                        .width(32.dp)
                        .height(44.dp),
                    shape = RoundedCornerShape(50),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isCurrentSong && !isSelected)
                            MaterialTheme.colorScheme.onPrimary
                        else
                            MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isCurrentSong && !isSelected)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = RhythmIcons.More,
                        contentDescription = stringResource(R.string.content_desc_more_options),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OxytocinPlaylistSongRow(
    song: Song,
    currentSong: Song?,
    isPlaying: Boolean,
    useHoursFormat: Boolean,
    isReorderMode: Boolean,
    isDragging: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    isDownloaded: Boolean,
    qualityLabel: String?,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)?,
    onRemoveClick: (() -> Unit)?,
    dragHandleModifier: Modifier = Modifier,
    index: Int = -1,
    totalCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val isCurrent = currentSong?.id == song.id
    val interaction = remember { MutableInteractionSource() }
    val inCard = index >= 0 && totalCount > 0
    val cardShape = remember(index, totalCount, isDragging) {
        when {
            !inCard || isDragging -> RoundedCornerShape(18.dp)
            totalCount == 1 -> RoundedCornerShape(26.dp)
            index == 0 -> RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            index == totalCount - 1 -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
            else -> RoundedCornerShape(0.dp)
        }
    }

    val rowBg by animateColorAsState(
        targetValue = when {
            isDragging -> palette.fillControl.copy(alpha = (palette.fillControl.alpha * 1.4f).coerceAtMost(1f))
            isSelected -> palette.primary.copy(alpha = 0.16f)
            isCurrent -> {
                val base = palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.11f)
                if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else base
            }
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "oxytocin_pl_row_bg",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            isCurrent && !isSelected -> if (hdr.uiHdrActive) {
                palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
            } else palette.primary
            else -> palette.foreground
        },
        animationSpec = tween(200),
        label = "oxytocin_pl_row_title",
    )
    val rowScale by animateFloatAsState(
        targetValue = if (isDragging) 1.018f else 1f,
        animationSpec = InfinityMotion.settleSpring(),
        label = "oxytocin_pl_row_scale",
    )
    val subtitle = remember(song.artist, song.album) {
        buildString {
            append(song.artist)
            if (song.album.isNotBlank() && song.album != song.artist) {
                append(" · ")
                append(song.album)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .clip(cardShape)
            .background(if (inCard) palette.fillCard else Color.Transparent),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (inCard) 8.dp else 0.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(rowBg)
                    .infinityPress(interactionSource = interaction, pressedScale = 0.99f)
                    .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = isMultiSelectMode,
                    enter = expandHorizontally(InfinityMotion.settleSpring()) + fadeIn(InfinityMotion.fastTween()),
                    exit = shrinkHorizontally(InfinityMotion.fastTween()) + fadeOut(InfinityMotion.fastTween()),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) palette.primary else palette.fillControl),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = RhythmIcons.Check,
                                contentDescription = null,
                                tint = palette.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) {
                    M3ImageUtils.TrackImage(
                        imageUrl = song.artworkUri,
                        trackName = song.title,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxSize(),
                        applyExpressiveShape = false,
                    )
                    if (isCurrent && isPlaying) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.38f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayingEqIcon(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                isPlaying = true,
                                bars = 3,
                            )
                        }
                    }
                }

                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isDownloaded) {
                            Icon(
                                imageVector = MaterialSymbolIcon("check_circle", filled = true),
                                contentDescription = stringResource(R.string.streaming_downloaded),
                                tint = offlineGreen(),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        if (qualityLabel != null) {
                            QualityChip(label = qualityLabel, highlighted = false)
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (song.duration > 0 && !isReorderMode) {
                    Text(
                        text = formatDuration(song.duration, useHoursFormat),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.mutedForeground,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }

                when {
                    isReorderMode -> {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .then(dragHandleModifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = RhythmIcons.DragHandle,
                                contentDescription = stringResource(R.string.content_desc_drag_reorder),
                                tint = if (isDragging) palette.foreground else palette.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    isMultiSelectMode && onRemoveClick != null -> {
                        val rmSrc = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .oxytocinPillPhysics(interactionSource = rmSrc, shape = CircleShape, pressedScale = 0.90f)
                                .clickable(interactionSource = rmSrc, indication = null, onClick = onRemoveClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = RhythmIcons.Remove,
                                contentDescription = stringResource(R.string.cd_remove_from_playlist),
                                tint = palette.danger,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    onMoreClick != null -> {
                        val moreSrc = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(interactionSource = moreSrc, indication = null, onClick = onMoreClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = RhythmIcons.More,
                                contentDescription = stringResource(R.string.content_desc_more_options),
                                tint = palette.mutedForeground,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
            if (inCard && !isDragging && index < totalCount - 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 72.dp, end = 16.dp)
                        .height(0.5.dp)
                        .background(palette.foreground.copy(alpha = if (palette.isDark) 0.06f else 0.07f)),
                )
            }
        }
    }
}

private fun groupedPlaylistDetailItemShape(index: Int, totalCount: Int): RoundedCornerShape {
    return when {
        totalCount <= 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 24.dp,
            bottomStart = 6.dp,
            bottomEnd = 6.dp
        )
        index == totalCount - 1 -> RoundedCornerShape(
            topStart = 6.dp,
            topEnd = 6.dp,
            bottomStart = 24.dp,
            bottomEnd = 24.dp
        )
        else -> RoundedCornerShape(6.dp)
    }
}
