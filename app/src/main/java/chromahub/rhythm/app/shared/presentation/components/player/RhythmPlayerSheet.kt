/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import chromahub.rhythm.app.util.windowScreenWidthDp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.launch
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import chromahub.rhythm.app.features.local.presentation.navigation.Screen
import chromahub.rhythm.app.features.local.presentation.screens.LibraryTab
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.data.model.*
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.screens.player.PlayerScreen
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmPlayerSheet(
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onMiniPlayerDismiss: () -> Unit,
    song: Song?,
    isPlaying: Boolean,
    progress: () -> Float,
    location: PlaybackLocation?,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    appSettings: AppSettings,
    musicViewModel: MusicViewModel,
    navController: NavController,
    modifier: Modifier = Modifier,
    queuePosition: Int = 1,
    queueTotal: Int = 1,
    onLyricsSeek: ((Long) -> Unit)? = null,
    onLocationClick: () -> Unit = {},
    onQueueClick: () -> Unit = {},
    locations: List<PlaybackLocation> = emptyList(),
    onLocationSelect: (PlaybackLocation) -> Unit = {},
    volume: Float = 0.7f,
    isMuted: Boolean = false,
    onVolumeChange: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onMaxVolume: () -> Unit = {},
    onRefreshDevices: () -> Unit = {},
    onStopDeviceMonitoring: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    isShuffleEnabled: Boolean = false,
    repeatMode: Int = 0,
    isFavorite: Boolean = false,
    showLyrics: Boolean = true,
    onlineOnlyLyrics: Boolean = false,
    lyrics: LyricsData? = null,
    isLoadingLyrics: Boolean = false,
    onRetryLyrics: () -> Unit = {},
    onEditLyrics: (String) -> Unit = {},
    onPickLyricsFile: () -> Unit = {},
    onSaveLyrics: (String, String) -> Unit = { _, _ -> },
    playlists: List<Playlist> = emptyList(),
    queue: List<Song> = emptyList(),
    onSongClick: (Song) -> Unit = {},
    onSongClickAtIndex: (Int) -> Unit = { _ -> },
    onRemoveFromQueueAtIndex: (Int) -> Unit = { _ -> },
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onAddSongsToQueue: () -> Unit = {},
    onNavigateToLibrary: (LibraryTab) -> Unit = {},
    showAddToPlaylistSheet: Boolean = false,
    onAddToPlaylistSheetDismiss: () -> Unit = {},
    onAddSongToPlaylist: (Song, String) -> Unit = { _, _ -> },
    onCreatePlaylist: (String) -> Unit = {},
    onShowCreatePlaylistDialog: (Song?) -> Unit = {},
    onClearQueue: () -> Unit = {},
    isMediaLoading: Boolean = false,
    isSeeking: Boolean = false,
    onShowAlbumBottomSheet: () -> Unit = {},
    songs: List<Song> = emptyList(),
    albums: List<Album> = emptyList(),
    artists: List<Artist> = emptyList(),
    onPlayAlbumSongs: (List<Song>) -> Unit = {},
    onShuffleAlbumSongs: (List<Song>) -> Unit = {},
    onPlayArtistSongs: (List<Song>) -> Unit = {},
    onShuffleArtistSongs: (List<Song>) -> Unit = {},
    isStreamingMode: Boolean = false,
    miniPlayerBottomOffset: Dp = 8.dp,
    expansionState: MutableFloatState? = null
) {
    if (song == null) return

    val density = LocalDensity.current
    val miniPlayerThemeId by appSettings.miniPlayerThemeId.collectAsState()
    val gesturePlayerSwipeDismiss by appSettings.gesturePlayerSwipeDismiss.collectAsState()

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val screenHeightPx = constraints.maxHeight.toFloat()

        val miniPlayerHeight = if (miniPlayerThemeId == "EXPRESSIVE" || miniPlayerThemeId == "INFINITY") 84.dp else 110.dp
        val miniPlayerHeightPx = with(density) { miniPlayerHeight.roundToPx() }
        val miniBottomOffsetPx = with(density) { miniPlayerBottomOffset.toPx() }
        val collapsedOffset = screenHeightPx - (miniBottomOffsetPx + miniPlayerHeight.let { with(density) { it.toPx() } })
        val expandedOffset = 0f

        val motionConfig = MiniPlayerMotion.resolveConfig(miniPlayerThemeId)
        val isInfinityTheme = miniPlayerThemeId == "INFINITY"
        val sheetSpringSpec: FiniteAnimationSpec<Float> = remember(isInfinityTheme, motionConfig) {
            if (isInfinityTheme) InfinityMotion.sheetSpring() else motionConfig.spatialSpring
        }
        val scope = androidx.compose.runtime.rememberCoroutineScope()

        val screenHeightState = remember { mutableFloatStateOf(screenHeightPx) }.apply { floatValue = screenHeightPx }
        val collapsedOffsetState = remember { mutableFloatStateOf(collapsedOffset) }.apply { floatValue = collapsedOffset }
        val miniBottomOffsetState = remember { mutableFloatStateOf(miniBottomOffsetPx) }.apply { floatValue = miniBottomOffsetPx }

        val offsetAnim = remember {
            androidx.compose.animation.core.Animatable(if (isExpanded) expandedOffset else collapsedOffset)
        }
        var isDraggingSheet by remember { mutableStateOf(false) }
        var pendingReleaseVelocity by remember { mutableFloatStateOf(0f) }
        val dragVelocityTracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
        var liveDragVelocityY by remember { mutableFloatStateOf(0f) }
        var dragTick by remember { mutableIntStateOf(0) }
        val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
        LaunchedEffect(isDraggingSheet, dragTick) {
            if (isDraggingSheet) {
                kotlinx.coroutines.delay(64L)
                liveDragVelocityY = 0f
            }
        }

        LaunchedEffect(isExpanded, isDraggingSheet) {
            if (!isDraggingSheet) {
                val initVel = pendingReleaseVelocity
                pendingReleaseVelocity = 0f
                liveDragVelocityY = 0f
                if (isExpanded) {
                    offsetAnim.animateTo(
                        targetValue = expandedOffset,
                        animationSpec = sheetSpringSpec,
                        initialVelocity = initVel,
                    )
                } else {
                    offsetAnim.animateTo(
                        targetValue = collapsedOffsetState.floatValue,
                        animationSpec = sheetSpringSpec,
                        initialVelocity = initVel,
                    )
                    val finalCollapsed = collapsedOffsetState.floatValue
                    if (kotlin.math.abs(offsetAnim.value - finalCollapsed) > 0.5f) {
                        offsetAnim.animateTo(
                            targetValue = finalCollapsed,
                            animationSpec = motionConfig.fastEffectsSpring,
                        )
                    }
                }
            }
        }
        LaunchedEffect(isExpanded) {
            if (!isExpanded) {
                snapshotFlow { collapsedOffsetState.floatValue }.collect { latestCollapsed ->
                    if (!isDraggingSheet && !offsetAnim.isRunning) {
                        offsetAnim.snapTo(latestCollapsed)
                    }
                }
            }
        }

        // Keep fraction & shape stable across miniPlayerBottomOffset updates to avoid churn during sheet closing.
        val expansionFractionProvider: () -> Float = remember {
            {
                val span = collapsedOffsetState.floatValue.coerceAtLeast(1f)
                ((collapsedOffsetState.floatValue - offsetAnim.value) / span).coerceIn(0f, 1f)
            }
        }
        LaunchedEffect(expansionState) {
            if (expansionState != null) {
                snapshotFlow { expansionFractionProvider() }.collect {
                    expansionState.floatValue = it
                }
            }
        }

        val maxCornerRadius = 32.dp
        val maxCornerPx = with(density) { maxCornerRadius.toPx() }
        val screenWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        var sheetRootOffsetInRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        var measuredCapsuleInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        var measuredMiniArtInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        var measuredHeroArtInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

        fun toLocalMorphRect(rect: androidx.compose.ui.geometry.Rect, cornerPx: Float): PlayerMorphGeometry.MorphRect {
            return PlayerMorphGeometry.MorphRect(
                left = rect.left - sheetRootOffsetInRoot.x,
                top = rect.top - sheetRootOffsetInRoot.y,
                right = rect.right - sheetRootOffsetInRoot.x,
                bottom = rect.bottom - sheetRootOffsetInRoot.y,
                cornerRadius = cornerPx,
            )
        }

        val fallbackCapsule = PlayerMorphGeometry.MorphRect(
            left = with(density) { 16.dp.toPx() },
            top = collapsedOffsetState.floatValue,
            right = (screenWidthPx - with(density) { 16.dp.toPx() }).coerceAtLeast(1f),
            bottom = screenHeightState.floatValue - miniBottomOffsetState.floatValue,
            cornerRadius = with(density) { 28.dp.toPx() },
        )
        val collapsedCapsuleRect = measuredCapsuleInRoot?.takeIf { it.width > 8f && it.height > 8f }?.let {
            toLocalMorphRect(it, with(density) { 28.dp.toPx() })
        } ?: fallbackCapsule
        val expandedFullRect = PlayerMorphGeometry.MorphRect(
            left = 0f,
            top = 0f,
            right = screenWidthPx,
            bottom = screenHeightState.floatValue,
            cornerRadius = 0f,
        )
        val fallbackMiniArt = PlayerMorphGeometry.MorphRect(
            left = collapsedCapsuleRect.left + with(density) { 10.dp.toPx() },
            top = collapsedCapsuleRect.top + (collapsedCapsuleRect.height - with(density) { 52.dp.toPx() }) * 0.5f,
            right = collapsedCapsuleRect.left + with(density) { 62.dp.toPx() },
            bottom = collapsedCapsuleRect.top + (collapsedCapsuleRect.height + with(density) { 52.dp.toPx() }) * 0.5f,
            cornerRadius = with(density) { 18.dp.toPx() },
        )
        val miniArtRect = measuredMiniArtInRoot?.takeIf { it.width > 4f && it.height > 4f }?.let {
            toLocalMorphRect(it, with(density) { 18.dp.toPx() })
        } ?: fallbackMiniArt
        val fallbackHeroArt = PlayerMorphGeometry.MorphRect(
            left = 0f,
            top = 0f,
            right = screenWidthPx,
            bottom = screenHeightState.floatValue * 0.62f,
            cornerRadius = 0f,
        )
        val heroArtRect = measuredHeroArtInRoot?.takeIf { it.width > 24f && it.height > 24f }?.let {
            toLocalMorphRect(it, 0f)
        }
        val resolvedHeroArt = heroArtRect ?: fallbackHeroArt
        val hasMeasuredMorphArt = song.artworkUri != null

        val latestCollapsedCapsule by rememberUpdatedState(collapsedCapsuleRect)
        val latestExpandedFull by rememberUpdatedState(expandedFullRect)
        val latestMiniArt by rememberUpdatedState(miniArtRect)
        val latestHeroArt by rememberUpdatedState(resolvedHeroArt)

        val sheetShape = remember(maxCornerRadius, expansionFractionProvider, isInfinityTheme) {
            object : androidx.compose.ui.graphics.Shape {
                override fun createOutline(
                    size: androidx.compose.ui.geometry.Size,
                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                    density: androidx.compose.ui.unit.Density
                ): androidx.compose.ui.graphics.Outline {
                    val exp = expansionFractionProvider()
                    if (isInfinityTheme) {
                        val shell = PlayerMorphGeometry.interpolateShell(
                            collapsed = latestCollapsedCapsule,
                            expanded = latestExpandedFull,
                            fraction = exp,
                        )
                        val localTop = (shell.top - offsetAnim.value).coerceIn(0f, size.height)
                        val localBottom = (shell.bottom - offsetAnim.value).coerceIn(localTop + 1f, size.height)
                        val r = shell.cornerRadius.coerceAtLeast(0f)
                        return androidx.compose.ui.graphics.Outline.Rounded(
                            androidx.compose.ui.geometry.RoundRect(
                                left = shell.left,
                                top = localTop,
                                right = shell.right,
                                bottom = localBottom,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                            )
                        )
                    }
                    val cornerBlend = FullPlayerCompositionPolicy.cornerBlendProgress(exp)
                    val smoothBlend = cornerBlend * cornerBlend
                    val topPx = with(density) { (maxCornerRadius * (1f - smoothBlend)).toPx() }
                    val bottomPx = with(density) { (28.dp * (1f - exp)).toPx() }
                    val bottomEdgePx = screenHeightState.floatValue - miniBottomOffsetState.floatValue * (1f - exp)
                    val visualHeight = (bottomEdgePx - offsetAnim.value).coerceIn(0f, size.height)
                    return androidx.compose.ui.graphics.Outline.Rounded(
                        androidx.compose.ui.geometry.RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = visualHeight,
                            topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(topPx, topPx),
                            topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(topPx, topPx),
                            bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(bottomPx, bottomPx),
                            bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(bottomPx, bottomPx)
                        )
                    )
                }
            }
        }

        var isLyricsVisible by remember { mutableStateOf(false) }
        val connectedBridge = chromahub.rhythm.app.shared.presentation.infinity.LocalConnectedArtworkPullBridge.current
        LaunchedEffect(connectedBridge, isLyricsVisible) {
            connectedBridge?.isPlayerLyricsVisible = isLyricsVisible
        }
        LaunchedEffect(connectedBridge, connectedBridge?.enabled) {
            val bridge = connectedBridge ?: return@LaunchedEffect
            if (!bridge.enabled) {
                bridge.resetMotion()
                return@LaunchedEffect
            }
            snapshotFlow {
                Triple(offsetAnim.value, expansionFractionProvider(), isDraggingSheet || offsetAnim.isRunning)
            }.collect { (offPx, exp, moving) ->
                bridge.playerOffsetPx = offPx
                bridge.expansionFraction = exp
                bridge.isDraggingOrAnimating = moving
            }
        }
        val dragModifier = Modifier.draggable(
            orientation = Orientation.Vertical,
            enabled = !isExpanded || (gesturePlayerSwipeDismiss && !isLyricsVisible),
            onDragStarted = {
                isDraggingSheet = true
                dragVelocityTracker.resetTracking()
                liveDragVelocityY = 0f
            },
            state = rememberDraggableState { delta ->
                isDraggingSheet = true
                val next = (offsetAnim.value + delta).coerceIn(expandedOffset, screenHeightState.floatValue)
                dragVelocityTracker.addPosition(
                    android.os.SystemClock.uptimeMillis(),
                    androidx.compose.ui.geometry.Offset(0f, next),
                )
                liveDragVelocityY = dragVelocityTracker.calculateVelocity().y
                dragTick++
                scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                    offsetAnim.snapTo(next)
                }
            },
            onDragStopped = { velocity ->
                val currentOffset = offsetAnim.value
                val currentCollapsed = collapsedOffsetState.floatValue
                pendingReleaseVelocity = velocity
                liveDragVelocityY = 0f
                if (isExpanded) {
                    isDraggingSheet = false
                    if (currentOffset > currentCollapsed * 0.3f || velocity > 1000f) {
                        onCollapse()
                    }
                } else {
                    isDraggingSheet = false
                    if (currentOffset > currentCollapsed + with(density) { 40.dp.toPx() } || velocity > 1000f) {
                        pendingReleaseVelocity = 0f
                        onMiniPlayerDismiss()
                    } else if (currentOffset < currentCollapsed * 0.7f || velocity < -1000f) {
                        onExpand()
                    }
                }
            }
        )

        val surfaceContainerColor = if (isInfinityTheme) {
            InfinityTokens.palette().background
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
        val hdr = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig.current
        val travelRimColor = if (hdr.uiHdrActive) {
            Color.White.toOxytocinHdrRole(
                chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole.SPECULAR_SHEEN,
                hdr,
            )
        } else Color.White
        val isTablet = windowScreenWidthDp() >= 600

        // Threshold-only derived states: recomposition occurs only when crossing 0.15f/0.25f/visibility.
        val isBelowQuarterExpansion by remember {
            androidx.compose.runtime.derivedStateOf {
                expansionFractionProvider() < FullPlayerCompositionPolicy.MINI_FADE_END_FRACTION
            }
        }
        val isMiniClickable by remember {
            androidx.compose.runtime.derivedStateOf {
                expansionFractionProvider() < 0.15f && !isDraggingSheet
            }
        }
        val isTabletCompact by remember(isTablet) {
            androidx.compose.runtime.derivedStateOf {
                isTablet && expansionFractionProvider() < 0.15f
            }
        }
        var hasExpandedOnce by remember { mutableStateOf(isExpanded) }
        LaunchedEffect(isExpanded) {
            if (isExpanded) hasExpandedOnce = true
        }
        LaunchedEffect(Unit) {
            if (!hasExpandedOnce) {
                kotlinx.coroutines.delay(250)
                hasExpandedOnce = true
            }
        }
        val shouldRenderExpandedPlayer by remember(isExpanded, hasExpandedOnce) {
            androidx.compose.runtime.derivedStateOf {
                FullPlayerCompositionPolicy.shouldComposeExpandedContent(
                    expansionFraction = expansionFractionProvider(),
                    isExpanded = isExpanded,
                    wasPreviouslyExpanded = hasExpandedOnce
                )
            }
        }
        val keepFullLayoutHeight by remember(isExpanded) {
            androidx.compose.runtime.derivedStateOf {
                isExpanded || isDraggingSheet || offsetAnim.isRunning || expansionFractionProvider() > FullPlayerCompositionPolicy.SHEET_VISIBLE_THRESHOLD
            }
        }

        val playerContentBlock: @Composable () -> Unit = {
            WithoutPlatformOverscroll {
                PlayerScreen(
                    song = song,
                    isPlaying = isPlaying,
                    progress = progress,
                    location = location,
                    queuePosition = queuePosition,
                    queueTotal = queueTotal,
                    onPlayPause = onPlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeek = onSeek,
                    onLyricsSeek = onLyricsSeek,
                    onBack = onCollapse,
                    onLocationClick = onLocationClick,
                    onQueueClick = onQueueClick,
                    locations = locations,
                    onLocationSelect = onLocationSelect,
                    volume = volume,
                    isMuted = isMuted,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute,
                    onMaxVolume = onMaxVolume,
                    onRefreshDevices = onRefreshDevices,
                    onStopDeviceMonitoring = onStopDeviceMonitoring,
                    onToggleShuffle = { onToggleShuffle() },
                    onToggleRepeat = { onToggleRepeat() },
                    onToggleFavorite = { onToggleFavorite() },
                    onAddToPlaylist = onAddToPlaylist,
                    isShuffleEnabled = isShuffleEnabled,
                    repeatMode = repeatMode,
                    isFavorite = isFavorite,
                    showLyrics = showLyrics,
                    onlineOnlyLyrics = onlineOnlyLyrics,
                    lyrics = lyrics,
                    isLoadingLyrics = isLoadingLyrics,
                    onRetryLyrics = onRetryLyrics,
                    onEditLyrics = onEditLyrics,
                    onPickLyricsFile = onPickLyricsFile,
                    onSaveLyrics = onSaveLyrics,
                    playlists = playlists,
                    queue = queue,
                    onSongClick = onSongClick,
                    onSongClickAtIndex = onSongClickAtIndex,
                    onRemoveFromQueueAtIndex = onRemoveFromQueueAtIndex,
                    onMoveQueueItem = onMoveQueueItem,
                    onAddSongsToQueue = onAddSongsToQueue,
                    onNavigateToLibrary = onNavigateToLibrary,
                    showAddToPlaylistSheet = showAddToPlaylistSheet,
                    onAddToPlaylistSheetDismiss = onAddToPlaylistSheetDismiss,
                    onAddSongToPlaylist = onAddSongToPlaylist,
                    onCreatePlaylist = onCreatePlaylist,
                    onShowCreatePlaylistDialog = onShowCreatePlaylistDialog,
                    onClearQueue = onClearQueue,
                    isMediaLoading = isMediaLoading,
                    isSeeking = isSeeking,
                    onShowAlbumBottomSheet = onShowAlbumBottomSheet,
                    songs = songs,
                    albums = albums,
                    artists = artists,
                    onPlayAlbumSongs = onPlayAlbumSongs,
                    onShuffleAlbumSongs = onShuffleAlbumSongs,
                    onPlayArtistSongs = onPlayArtistSongs,
                    onShuffleArtistSongs = onShuffleArtistSongs,
                    appSettings = appSettings,
                    musicViewModel = musicViewModel,
                    navController = navController,
                    isStreamingMode = isStreamingMode,
                    swipeToDismissEnabled = false,
                    expansionFractionProvider = expansionFractionProvider,
                    onHeroArtworkBoundsInRoot = { rect ->
                        if (rect.width > 24f && rect.height > 24f) {
                            measuredHeroArtInRoot = rect
                        }
                    },
                    heroArtworkAlphaProvider = null,
                    onLyricsVisibleChanged = { isLyricsVisible = it },
                )
            }
        }

        if (isInfinityTheme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        sheetRootOffsetInRoot = coords.positionInRoot()
                    }
                    .offset { IntOffset(0, offsetAnim.value.roundToInt()) }
            ) {
                val baseHeightModifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val targetHeight = if (keepFullLayoutHeight) {
                            screenHeightState.floatValue.roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
                        } else {
                            miniPlayerHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
                        }
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = targetHeight, maxHeight = targetHeight)
                        )
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }

                val sheetContainerModifier = baseHeightModifier
                    .graphicsLayer {
                        clip = keepFullLayoutHeight
                        shape = sheetShape
                    }
                    .drawBehind {
                        val exp = expansionFractionProvider()
                        if (isExpanded || exp > 0.005f) {
                            val shell = PlayerMorphGeometry.interpolateShell(latestCollapsedCapsule, latestExpandedFull, exp)
                            val localTop = (shell.top - offsetAnim.value).coerceIn(0f, size.height)
                            val localBottom = (shell.bottom - offsetAnim.value).coerceIn(localTop, size.height)
                            drawRoundRect(
                                color = surfaceContainerColor,
                                topLeft = androidx.compose.ui.geometry.Offset(shell.left, localTop),
                                size = androidx.compose.ui.geometry.Size(shell.width, (localBottom - localTop).coerceAtLeast(0f)),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(shell.cornerRadius, shell.cornerRadius),
                            )
                        }
                    }
                    .then(dragModifier)

                Box(modifier = sheetContainerModifier) {
                    // Layer A: Floating MiniPlayer always mounted so HazeEffectNode retains its live layer and coordinates
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(miniPlayerHeight)
                            .zIndex(if (isBelowQuarterExpansion) 2f else 0f)
                            .graphicsLayer {
                                val exp = expansionFractionProvider()
                                if (exp <= 0.004f) {
                                    translationY = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                    renderEffect = null
                                } else {
                                    val exitP = (exp / 0.18f).coerceIn(0f, 1f)
                                    translationY = -exitP * 10.dp.toPx()
                                    val sc = 1f - exitP * 0.025f
                                    scaleX = sc
                                    scaleY = sc
                                    alpha = (1f - exitP * exitP).coerceIn(0f, 1f)
                                    val blurPx = if (!reducedMotion && exitP in 0.02f..0.96f) {
                                        exitP * 5.dp.toPx()
                                    } else 0f
                                    renderEffect = if (blurPx > 0.25f) {
                                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                            .directional(0f, blurPx, android.graphics.Shader.TileMode.DECAL)
                                    } else null
                                }
                            }
                            .clickable(enabled = isMiniClickable) {
                                onExpand()
                            }
                    ) {
                        MiniPlayer(
                            song = song,
                            isPlaying = isPlaying,
                            progress = progress,
                            onPlayPause = onPlayPause,
                            onPlayerClick = onExpand,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            onDismiss = onMiniPlayerDismiss,
                            isMediaLoading = isMediaLoading,
                            verticalDragEnabled = false,
                            isVisible = isBelowQuarterExpansion,
                            onCapsuleBoundsInRoot = { rect ->
                                if (!keepFullLayoutHeight && rect.width > 8f && rect.height > 8f) {
                                    measuredCapsuleInRoot = rect
                                }
                            },
                            onArtworkBoundsInRoot = { rect ->
                                if (!keepFullLayoutHeight && rect.width > 4f && rect.height > 4f) {
                                    measuredMiniArtInRoot = rect
                                }
                            },
                            artworkAlphaProvider = null,
                            shellAlphaProvider = null,
                            chromeRevealProvider = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Layer B: Full-screen PlayerScreen with constant full-height measure so it never re-layouts mid-drag
                    Box(
                        modifier = Modifier
                            .zIndex(if (!isBelowQuarterExpansion) 1f else 0f)
                            .layout { measurable, constraints ->
                                val fullHeight = screenHeightPx.roundToInt().coerceAtLeast(1)
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minWidth = constraints.maxWidth,
                                        maxWidth = constraints.maxWidth,
                                        minHeight = fullHeight,
                                        maxHeight = fullHeight,
                                    )
                                )
                                val layoutHeight = constraints.maxHeight.coerceIn(0, fullHeight)
                                layout(placeable.width, layoutHeight) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .graphicsLayer {
                                val exp = expansionFractionProvider()
                                if (exp <= 0.002f) {
                                    alpha = 0f
                                    renderEffect = null
                                } else {
                                    val reveal = ((exp - 0.05f) / 0.19f).coerceIn(0f, 1f)
                                    alpha = reveal
                                    val easeOutExp = 1f - (1f - exp) * (1f - exp)
                                    val sc = 0.94f + 0.06f * easeOutExp
                                    scaleX = sc
                                    scaleY = sc
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.28f)
                                    translationY = (1f - exp) * 24.dp.toPx()
                                    val velY = if (isDraggingSheet) liveDragVelocityY else if (offsetAnim.isRunning) offsetAnim.velocity else 0f
                                    val (_, blurY) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                                        .computeDirectionalBlurPx(
                                            velocityXPxPerSec = 0f,
                                            velocityYPxPerSec = velY * 0.55f,
                                            density = this.density,
                                            maxBlurDp = 3.2f,
                                            reducedMotion = reducedMotion,
                                        )
                                    val travelBlur = if (!reducedMotion && exp in 0.05f..0.97f) {
                                        kotlin.math.sin(exp * kotlin.math.PI).toFloat() * 1.4f * this.density
                                    } else 0f
                                    renderEffect = if (exp <= 0.05f || exp >= 0.985f) {
                                        null
                                    } else {
                                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                            .directional(0f, maxOf(blurY, travelBlur), android.graphics.Shader.TileMode.CLAMP)
                                    }
                                }
                            }
                    ) {
                        if (shouldRenderExpandedPlayer) {
                            playerContentBlock()
                        }
                    }

                    // HDR specular travel rim always mounted; draws strictly mid-flight
                    androidx.compose.foundation.layout.Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(4f)
                            .drawBehind {
                                val exp = expansionFractionProvider()
                                if (exp !in 0.005f..0.995f) return@drawBehind
                                val rimAlpha = 0.36f * PlayerMorphGeometry.computeTravelRimAlpha(exp)
                                if (rimAlpha > 0.005f) {
                                    val shell = PlayerMorphGeometry.interpolateShell(latestCollapsedCapsule, latestExpandedFull, exp)
                                    val localTop = (shell.top - offsetAnim.value).coerceIn(0f, size.height)
                                    val localBottom = (shell.bottom - offsetAnim.value).coerceIn(localTop, size.height)
                                    val strokePx = 1.dp.toPx()
                                    val inset = strokePx * 0.5f
                                    val r = (shell.cornerRadius - inset).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = travelRimColor.copy(alpha = rimAlpha),
                                        topLeft = androidx.compose.ui.geometry.Offset(shell.left + inset, localTop + inset),
                                        size = androidx.compose.ui.geometry.Size(
                                            (shell.width - strokePx).coerceAtLeast(0f),
                                            (localBottom - localTop - strokePx).coerceAtLeast(0f),
                                        ),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx),
                                    )
                                }
                            }
                    )
                }
            }
        } else {
        // Legacy non-Infinity themes preserved untouched
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, offsetAnim.value.roundToInt()) }
        ) {
            val baseHeightModifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val targetHeight = if (keepFullLayoutHeight) {
                        screenHeightState.floatValue.roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
                    } else {
                        miniPlayerHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
                    }
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = targetHeight, maxHeight = targetHeight)
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }

            val sheetContainerModifier = if (isTabletCompact) {
                baseHeightModifier
            } else {
                baseHeightModifier
                    .graphicsLayer {
                        clip = keepFullLayoutHeight
                        shape = sheetShape
                        val currentOff = offsetAnim.value
                        val velY = if (isDraggingSheet) liveDragVelocityY else if (offsetAnim.isRunning) offsetAnim.velocity else 0f
                        val (_, blurY) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                            .computeDirectionalBlurPx(
                                velocityXPxPerSec = 0f,
                                velocityYPxPerSec = velY,
                                density = this.density,
                                maxBlurDp = 2.6f,
                                reducedMotion = reducedMotion,
                            )
                        renderEffect = if (currentOff >= 0f) {
                            chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                .directional(0f, blurY, android.graphics.Shader.TileMode.CLAMP)
                        } else null
                    }
                    .drawBehind {
                        val exp = expansionFractionProvider()
                        val bgAlpha = if (isExpanded) 1f else (exp / 0.14f).coerceIn(0f, 1f)
                        if (bgAlpha > 0f) {
                            val bottomEdgePx = screenHeightState.floatValue - miniBottomOffsetState.floatValue * (1f - exp)
                            val visualHeight = (bottomEdgePx - offsetAnim.value).coerceIn(0f, size.height)
                            drawRect(
                                color = surfaceContainerColor.copy(alpha = bgAlpha),
                                size = androidx.compose.ui.geometry.Size(size.width, visualHeight)
                            )
                        }
                    }
                    .then(dragModifier)
            }

            Box(modifier = sheetContainerModifier) {
                val miniPlayerContainerModifier = if (isTabletCompact) {
                    Modifier
                        .fillMaxWidth()
                        .height(miniPlayerHeight)
                        .zIndex(if (isBelowQuarterExpansion) 1f else 0f)
                        .graphicsLayer {
                            alpha = FullPlayerCompositionPolicy.miniPlayerAlpha(expansionFractionProvider())
                        }
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(miniPlayerHeight)
                        .zIndex(if (isBelowQuarterExpansion) 1f else 0f)
                        .graphicsLayer {
                            alpha = FullPlayerCompositionPolicy.miniPlayerAlpha(expansionFractionProvider())
                        }
                        .clickable(enabled = isMiniClickable) {
                            onExpand()
                        }
                }

                Box(modifier = miniPlayerContainerModifier) {
                    MiniPlayer(
                        song = song,
                        isPlaying = isPlaying,
                        progress = progress,
                        onPlayPause = onPlayPause,
                        onPlayerClick = onExpand,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onDismiss = onMiniPlayerDismiss,
                        isMediaLoading = isMediaLoading,
                        verticalDragEnabled = false,
                        isVisible = isBelowQuarterExpansion,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .zIndex(if (!isBelowQuarterExpansion) 1f else 0f)
                        .layout { measurable, constraints ->
                            val fullHeight = screenHeightPx.roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(
                                constraints.copy(
                                    minWidth = constraints.maxWidth,
                                    maxWidth = constraints.maxWidth,
                                    minHeight = fullHeight,
                                    maxHeight = fullHeight
                                )
                            )
                            val layoutHeight = constraints.maxHeight.coerceIn(0, fullHeight)
                            layout(placeable.width, layoutHeight) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .graphicsLayer {
                            val exp = expansionFractionProvider()
                            alpha = FullPlayerCompositionPolicy.expandedPlayerAlpha(exp)
                        }
                ) {
                    if (shouldRenderExpandedPlayer) {
                        playerContentBlock()
                    }
                }
            }
        }
        }
    }
}
