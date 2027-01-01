/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Oxytocin centered Now Playing experience with living 4x4 AGSL ambient backdrop,
 * portrait-first full-screen animated covers, Tidal-style quality & Dolby trademark badges,
 * interactive 3D soundstage sheet, 2-stage lyrics handle, and 2-tier 3-bar menu.
 */

package chromahub.rhythm.app.shared.presentation.screens.player

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import android.view.WindowManager
import androidx.core.view.WindowInsetsControllerCompat
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinLyricsBridge
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinMiniLyricsTicker
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinParsedLyrics
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinPlaybackClock
import chromahub.rhythm.app.shared.presentation.components.lyrics.LyricsAlignment
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinLyricsGlowLine
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinInterludeDots
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinLyricFrame
import chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinLyricsTimeline
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinPopupMenu
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinQuickActionsGlass
import chromahub.rhythm.app.shared.presentation.infinity.infinitySurfaceModifier
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinProgressiveBackdropBlur
import chromahub.rhythm.app.shared.presentation.components.player.FullPlayerCompositionPolicy
import chromahub.rhythm.app.shared.presentation.infinity.LocalTabTitleReveal
import chromahub.rhythm.app.util.coil.rememberOxytocinCoverRequest
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import chromahub.rhythm.app.util.findActivity
import android.annotation.SuppressLint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import chromahub.rhythm.app.R
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.infrastructure.audio.OxytocinAudioTelemetry
import chromahub.rhythm.app.infrastructure.provider.RhythmAlbumArtProvider
import chromahub.rhythm.app.infrastructure.service.MediaPlaybackService
import chromahub.rhythm.app.network.CanvasArtwork
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.LyricsData
import chromahub.rhythm.app.shared.data.model.PlaybackLocation
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.PlaybackQualityBottomSheet
import chromahub.rhythm.app.shared.presentation.components.common.InfinitySpinner
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.lyrics.MochyInfinityLyricsView
import chromahub.rhythm.app.shared.presentation.components.player.FullPlayerRuntimePolicy
import chromahub.rhythm.app.shared.presentation.components.player.CanvasArtworkPlayer
import chromahub.rhythm.app.shared.presentation.components.player.OxytocinSpatialStageSheet
import chromahub.rhythm.app.shared.presentation.infinity.InfinityHapticKind
import chromahub.rhythm.app.shared.presentation.infinity.InfinityIconBadge
import chromahub.rhythm.app.shared.presentation.infinity.InfinityLivingAmbientBackdrop
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityBlurEnabled
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinAudioQualityBadge
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinBlurAnimatedText
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinIcons
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinOverlayTextMotion
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.forPlayerRendering
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.toPlayerSupportingText
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.isDolbyAtmosOrSpatial
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinGlassSheen
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinTabTitleMotion
import chromahub.rhythm.app.shared.presentation.infinity.performInfinityHaptic
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import chromahub.rhythm.app.shared.presentation.screens.settings.AudioRoutingDialog
import chromahub.rhythm.app.util.M3ImageUtils
import coil.compose.AsyncImage
import coil.size.Size
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val IMMERSIVE_ARTWORK_MASK_AGSL = """
uniform float fadeStartY;
uniform float fadeEndY;

half4 main(float2 point) {
    float t = clamp((point.y - fadeStartY) / max(fadeEndY - fadeStartY, 1.0), 0.0, 1.0);
    float fade = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    return half4(0.0, 0.0, 0.0, half(1.0 - fade));
}
"""

@SuppressLint("RestrictedApi")
@Composable
fun InfinityPlayerScreen(
    song: Song?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    progress: () -> Float,
    currentTimeStr: String,
    totalTimeStr: String,
    queuePosition: Int,
    queueTotal: Int,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    showLyricsView: Boolean,
    showLyrics: Boolean,
    lyrics: LyricsData?,
    isLoadingLyrics: Boolean,
    onlineOnlyLyrics: Boolean,
    onLyricsSeek: ((Long) -> Unit)?,
    onRetryLyrics: () -> Unit,
    onShowLyricsEditor: () -> Unit,
    onPickLyricsFile: () -> Unit,
    isMediaLoading: Boolean,
    isSeeking: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSongInfoClick: () -> Unit,
    onShowAlbumBottomSheet: () -> Unit,
    onShowArtist: () -> Unit,
    onShowArtistByName: ((String) -> Unit)? = null,
    onMoreClick: () -> Unit,
    onDeviceClick: () -> Unit,
    onQueueClick: () -> Unit,
    onBack: () -> Unit,
    location: PlaybackLocation?,
    appSettings: AppSettings,
    modifier: Modifier = Modifier,
    canvasArtwork: CanvasArtwork? = null,
    canvasLoading: Boolean = false,
    onTotalTimeClick: () -> Unit = {},
    musicViewModel: MusicViewModel? = null,
    onOpenFullScreenLyrics: () -> Unit = {},
    isStreamingMode: Boolean = false,
    swipeToDismissEnabled: Boolean = true,
    expansionFraction: Float = 1f,
    expansionFractionProvider: () -> Float = { expansionFraction },
    onHeroArtworkBoundsInRoot: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    heroArtworkAlphaProvider: (() -> Float)? = null,
    onNavigateToLyricsSettings: (() -> Unit)? = null,
    onPlaybackSpeed: () -> Unit = {},
    onPlaybackPitch: () -> Unit = {},
    onEqualizer: () -> Unit = {},
    onSleepTimer: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onShareFile: () -> Unit = {},
    onEditBottomButtons: () -> Unit = {},
    onShowBookmarks: () -> Unit = {},
    onVisibleBottomButtonsChange: (Set<String>) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val density = LocalDensity.current
    val playerHazeState = rememberHazeState()
    val connectedBridge = chromahub.rhythm.app.shared.presentation.infinity.LocalConnectedArtworkPullBridge.current
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    var holdPlayingGlyph by remember { mutableStateOf(false) }
    var skipGeneration by remember { mutableIntStateOf(0) }
    LaunchedEffect(skipGeneration) {
        if (skipGeneration > 0) {
            delay(400)
            holdPlayingGlyph = false
        }
    }
    fun skipWithPlayingLatch(skip: () -> Unit) {
        holdPlayingGlyph = latestIsPlaying
        skipGeneration++
        skip()
    }

    val playerShowAudioQualityBadges by appSettings.playerShowAudioQualityBadges.collectAsState()
    val playerLyricsTextSize by appSettings.playerLyricsTextSize.collectAsState()
    val showLyricsTranslation by appSettings.showLyricsTranslation.collectAsState()
    val showLyricsRomanization by appSettings.showLyricsRomanization.collectAsState()
    val playerLyricsAlignment by appSettings.playerLyricsAlignment.collectAsState()
    val gesturePlayerSwipeTracks by appSettings.gesturePlayerSwipeTracks.collectAsState()
    val appleCanvasEnabled by appSettings.appleCanvasEnabled.collectAsState()
    val currentPlaybackQuality by (musicViewModel?.currentPlaybackQuality ?: MediaPlaybackService.currentPlaybackQuality).collectAsState()
    val reverbConfig by appSettings.infinityReverbConfig.collectAsState()
    val playbackSpeed by appSettings.playbackSpeed.collectAsState()
    val playbackPitch by appSettings.playbackPitch.collectAsState()
    val spaceEffectsActive = reverbConfig.enabled || abs(playbackSpeed - 1f) > 0.01f || abs(playbackPitch - 1f) > 0.01f

    var showPlaybackQualitySheet by remember { mutableStateOf(false) }
    var showAudioRoutingDialog by remember { mutableStateOf(false) }
    var showSpatialStageSheet by remember { mutableStateOf(false) }
    var showQuickActions by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    var showFullMenuOptions by remember { mutableStateOf(false) }
    var showInlineLyricsPeek by remember { mutableStateOf(false) }
    var isCleanFullScreenMode by remember { mutableStateOf(false) }
    var isLyricsFullScreen by remember { mutableStateOf(false) }
    var showFullScreenExitPill by remember { mutableStateOf(false) }
    var fullScreenExitPillTick by remember { mutableIntStateOf(0) }
    val playerOpen by remember(expansionFractionProvider) {
        derivedStateOf { expansionFractionProvider() > 0.5f }
    }
    val isPlayerVisible by remember(expansionFractionProvider) {
        derivedStateOf { expansionFractionProvider() > 0.01f }
    }
    val lyricsVisible = showLyricsView && showLyrics
    val keepScreenOnLyrics by appSettings.keepScreenOnLyrics.collectAsState()
    val tapLyricsToSeek by appSettings.tapLyricsToSeek.collectAsState()
    DisposableEffect(view, lyricsVisible && playerOpen && keepScreenOnLyrics) {
        val previous = view.keepScreenOn
        if (lyricsVisible && playerOpen && keepScreenOnLyrics) view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    LaunchedEffect(playerOpen) {
        if (!playerOpen) {
            isCleanFullScreenMode = false
            isLyricsFullScreen = false
            showQuickActions = false
            showLyricsPanel = false
            showSpatialStageSheet = false
        }
    }
    LaunchedEffect(lyricsVisible) {
        if (!lyricsVisible) {
            isLyricsFullScreen = false
            showLyricsPanel = false
            showFullScreenExitPill = false
        } else {
            showQuickActions = false
        }
    }
    val lyricsFullScreenActive = playerOpen && lyricsVisible && isLyricsFullScreen
    LaunchedEffect(lyricsFullScreenActive, fullScreenExitPillTick) {
        if (!lyricsFullScreenActive) {
            showFullScreenExitPill = false
            return@LaunchedEffect
        }
        showFullScreenExitPill = true
        delay(if (fullScreenExitPillTick == 0) 2_400L else 3_000L)
        showFullScreenExitPill = false
    }
    val hideCoverStatusBar = playerOpen && isCleanFullScreenMode && !lyricsVisible
    val window = context.findActivity()?.window
    if (lyricsFullScreenActive && window != null) {
        DisposableEffect(window, view) {
            val statusBars = WindowInsetsCompat.Type.statusBars()
            val navBars = WindowInsetsCompat.Type.navigationBars()
            val controller = WindowCompat.getInsetsController(window, view)
            val rootInsets = ViewCompat.getRootWindowInsets(view)
            val wasStatusVisible = rootInsets?.isVisible(statusBars) ?: true
            val wasNavVisible = rootInsets?.isVisible(navBars) ?: true
            val prevBehavior = controller.systemBarsBehavior
            val wasKeepScreenOn = (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(statusBars or navBars)
            if (!wasKeepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose {
                controller.systemBarsBehavior = prevBehavior
                val restoreMask = (if (wasStatusVisible) statusBars else 0) or (if (wasNavVisible) navBars else 0)
                if (restoreMask != 0) controller.show(restoreMask)
                if (!wasKeepScreenOn) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    } else if (hideCoverStatusBar && window != null) {
        DisposableEffect(window, view) {
            val statusBars = WindowInsetsCompat.Type.statusBars()
            val controller = WindowCompat.getInsetsController(window, view)
            val wasVisible = ViewCompat.getRootWindowInsets(view)?.isVisible(statusBars) ?: true
            controller.hide(statusBars)
            onDispose {
                if (wasVisible) controller.show(statusBars)
            }
        }
    }
    BackHandler(enabled = hideCoverStatusBar) { isCleanFullScreenMode = false }
    BackHandler(enabled = playerOpen && lyricsVisible && !lyricsFullScreenActive) { onToggleLyrics() }
    BackHandler(enabled = lyricsFullScreenActive) { isLyricsFullScreen = false }

    var artLoadFailed by remember(song?.id) { mutableStateOf(false) }
    val swipeDismissAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    val horizontalSwipeAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    val horizVelocityTracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    val dismissVelocityTracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    var isDraggingHoriz by remember { mutableStateOf(false) }
    var isDraggingDismiss by remember { mutableStateOf(false) }
    var liveHorizVelX by remember { mutableFloatStateOf(0f) }
    var liveDismissVelY by remember { mutableFloatStateOf(0f) }
    var horizDragTick by remember { mutableIntStateOf(0) }
    var dismissDragTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isDraggingHoriz, horizDragTick) {
        if (isDraggingHoriz) {
            kotlinx.coroutines.delay(64L)
            liveHorizVelX = 0f
        }
    }
    LaunchedEffect(isDraggingDismiss, dismissDragTick) {
        if (isDraggingDismiss) {
            kotlinx.coroutines.delay(64L)
            liveDismissVelY = 0f
        }
    }
    val swipeScope = rememberCoroutineScope()
    val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
    var trackSwitchDirection by remember { mutableIntStateOf(1) }
    var canvasAspectRatio by remember(song?.id, canvasArtwork?.preferredAnimationUrl) { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        onVisibleBottomButtonsChange(setOf("MENU_3BARS", "LYRICS_HANDLE"))
    }
    LaunchedEffect(song?.id) {
        showInlineLyricsPeek = false
        OxytocinAudioTelemetry.onTrackChanged(song?.id)
    }

    val highResArtworkUri = remember(song?.id, song?.path, song?.albumId, song?.artworkUri, artLoadFailed) {
        val s = song ?: return@remember null
        if (!artLoadFailed &&
            !s.id.startsWith("streaming_") &&
            !s.id.startsWith("ytm_") &&
            !s.id.startsWith("saavn_") &&
            !s.id.startsWith("piped_")
        ) {
            RhythmAlbumArtProvider.buildSongUri(
                id = s.id,
                path = s.path,
                albumId = s.albumId.takeIf { it.isNotBlank() },
                lossless = true,
            )
        } else {
            s.artworkUri
        }
    }

    val hasLiveCanvas = appleCanvasEnabled && !canvasArtwork?.preferredAnimationUrl.isNullOrBlank()
    val isFullScreenLiveCanvas = hasLiveCanvas &&
        canvasAspectRatio in 0.05f..0.85f

    val ambientPalette = rememberLivingAmbientPalette(song?.artworkUri)
    val animatedDeep by animateColorAsState(
        targetValue = ambientPalette.deep,
        animationSpec = InfinityMotion.baseTween(),
        label = "np_ambient_deep",
    )
    val animatedAccent by animateColorAsState(
        targetValue = ambientPalette.accent,
        animationSpec = InfinityMotion.baseTween(),
        label = "np_ambient_accent",
    )
    val animatedChromeTint by animateColorAsState(
        targetValue = ambientPalette.chromeTint,
        animationSpec = InfinityMotion.baseTween(),
        label = "np_chrome_tint",
    )
    val animatedChromeBorder by animateColorAsState(
        targetValue = ambientPalette.chromeBorder,
        animationSpec = InfinityMotion.baseTween(),
        label = "np_chrome_border",
    )
    val glare = ambientPalette.topGlare
    val topChromeFill = animatedChromeTint.copy(alpha = (0.42f + glare * 0.22f).coerceIn(0.36f, 0.66f))
    val lowerChromeFill = animatedChromeTint.copy(alpha = 0.38f)
    var coverIntrinsicSize by remember(highResArtworkUri) {
        mutableStateOf(androidx.compose.ui.geometry.Size.Unspecified)
    }
    val isLowResStaticCover = !isFullScreenLiveCanvas &&
        coverIntrinsicSize.isSpecified &&
        coverIntrinsicSize.width in 1f..599f
    val frostedSeekBarEnabled by appSettings.frostedSeekBarEnabled.collectAsState()
    val livePlayerArtworkBlurEnabled by appSettings.livePlayerArtworkBlurEnabled.collectAsState()
    val adaptiveBlendEnabled by appSettings.adaptivePlayerArtworkBlendEnabled.collectAsState()
    val immersiveArtworkEnabled by appSettings.immersivePlayerArtworkEnabled.collectAsState()
    val artworkBlurActive = (livePlayerArtworkBlurEnabled || immersiveArtworkEnabled) && LocalInfinityBlurEnabled.current
    val adaptiveArtworkBlend = immersiveArtworkEnabled || (artworkBlurActive && adaptiveBlendEnabled)
    val artworkEdgeBlend = if (adaptiveArtworkBlend) {
        animateFloatAsState(
            targetValue = ((ambientPalette.artworkEdgeMismatch - 0.06f) / 0.38f).coerceIn(0f, 1f),
            animationSpec = InfinityMotion.baseTween(),
            label = "player_artwork_edge_blend",
        )
    } else null
    val needsArtworkBlur by remember(artworkEdgeBlend) {
        derivedStateOf { (artworkEdgeBlend?.value ?: 1f) > 0.01f }
    }
    val artworkFrame = when {
        isFullScreenLiveCanvas -> Modifier.fillMaxHeight()
        isLowResStaticCover -> Modifier.aspectRatio(1f)
        immersiveArtworkEnabled && coverIntrinsicSize.isSpecified &&
            coverIntrinsicSize.height > coverIntrinsicSize.width -> Modifier.fillMaxHeight(0.73f)
        else -> Modifier.fillMaxHeight(0.62f)
    }
    val immersiveMask = if (immersiveArtworkEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember { runCatching { RuntimeShader(IMMERSIVE_ARTWORK_MASK_AGSL) }.getOrNull() }
    } else null
    val immersiveMaskBrush = remember(immersiveMask) { immersiveMask?.let(::ShaderBrush) }

    val resolvedDurationMs = musicViewModel?.duration?.collectAsState()?.value ?: 0L
    val totalTimeMs = resolvedDurationMs.takeIf { it > 0 } ?: song?.duration?.takeIf { it > 0 } ?: 0L

    val recordingLyrics = lyrics?.takeIf { it.recordingId == song?.id }
    val resolvedLyrics by key(song?.id, recordingLyrics) { produceState(
        initialValue = OxytocinLyricsBridge.peekCached(recordingLyrics),
        recordingLyrics,
    ) {
        val hit = OxytocinLyricsBridge.peekCached(recordingLyrics)
        if (hit != null) {
            value = hit
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            OxytocinLyricsBridge.parseCached(recordingLyrics)
        }
    } }
    val parsedLyrics = resolvedLyrics ?: OxytocinParsedLyrics.Empty
    val lyricsPending = isLoadingLyrics || resolvedLyrics == null
    val lyricsTimeOffsetMs = musicViewModel?.lyricsTimeOffset?.collectAsState()?.value?.toLong() ?: 0L
    val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val latestLyricsOffsetMs by rememberUpdatedState(lyricsTimeOffsetMs)
    val buffering = musicViewModel?.isBuffering?.collectAsState()?.value ?: false
    val playbackClock = remember(musicViewModel, song?.id, parsedLyrics.mochyTiming) {
        val useMochy = parsedLyrics.mochyTiming
        fun livePlayer() = musicViewModel?.mochyLyricsPlayer(song?.id)
        OxytocinPlaybackClock(
            readPositionMs = {
                if (useMochy) livePlayer()?.currentPosition
                else musicViewModel?.currentLyricsPosition(song?.id)
            },
            readIsPlaying = {
                if (useMochy) livePlayer()?.isPlaying == true
                else musicViewModel?.lyricsTransportAdvancing(song?.id) == true
            },
            readSpeed = { if (useMochy) livePlayer()?.playbackParameters?.speed ?: 1f else latestPlaybackSpeed },
            offsetMs = { latestLyricsOffsetMs },
            hasSource = { musicViewModel != null },
            useMochyTiming = parsedLyrics.mochyTiming,
        )
    }
    val transportChanges = if (parsedLyrics.mochyTiming && musicViewModel != null) {
        MediaPlaybackService.lyricsPlaybackChange
    } else {
        musicViewModel?.lyricsPlaybackChange
    }
    val initialSequence = remember(playbackClock, transportChanges) { transportChanges?.value?.sequence ?: 0L }
    LaunchedEffect(playbackClock, transportChanges) {
        transportChanges?.collect { change ->
            if (change != null && change.sequence > initialSequence && change.songId == song?.id) {
                playbackClock.syncToTransport(change.positionMs)
            }
        }
    }
    LaunchedEffect(playbackClock, isPlaying, buffering, lyricsTimeOffsetMs, playbackSpeed) {
        playbackClock.invalidate()
    }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentDurationMs by rememberUpdatedState(totalTimeMs)
    val seekFromPlayer: (Float) -> Unit = remember(playbackClock) {
        { progress ->
            playbackClock.snapTo((progress * currentDurationMs).toLong())
            currentOnSeek(progress)
        }
    }
    val currentLyricsSeek by rememberUpdatedState(onLyricsSeek)
    val currentFullscreen by rememberUpdatedState(lyricsFullScreenActive)
    val seekFromLyrics: (Long) -> Unit = remember {
        { mediaTime ->
            if (currentFullscreen) fullScreenExitPillTick++
            currentLyricsSeek?.invoke(mediaTime)
        }
    }
    val lyricsBackgroundTap: () -> Unit = remember(view) {
        {
            performInfinityHaptic(view, InfinityHapticKind.TICK)
            fullScreenExitPillTick++
        }
    }
    val timeline = remember(parsedLyrics, totalTimeMs) {
        OxytocinLyricsTimeline(parsedLyrics.lines, totalTimeMs.takeIf { it > 0L }, parsedLyrics.mochyTiming)
    }
    val lyricsFrame = key(playbackClock, timeline) {
        fun framePosition(): Long = if (parsedLyrics.mochyTiming) {
            playbackClock.reportedLyricPosition() ?: playbackClock()
        } else playbackClock()
        fun frameAt(positionMs: Long) = timeline.at(positionMs).copy(seekRevision = playbackClock.seekRevision)

        produceState(frameAt(framePosition()), isPlayerVisible, showLyrics, isPlaying, buffering) {
            if (!isPlayerVisible || !showLyrics || parsedLyrics.isEmpty || parsedLyrics.unsynced) return@produceState
            while (true) {
                val observed = playbackClock.changeCount
                val position = framePosition()
                value = frameAt(position)
                if (playbackClock.isPlayingNow()) {
                    val wait = timeline.nextBoundaryAfter(position)?.let { boundary ->
                        kotlin.math.ceil((boundary - position) / playbackClock.playbackSpeedNow().toDouble()).toLong()
                    }?.coerceIn(8L, 66L) ?: 66L
                    withTimeoutOrNull(wait) { playbackClock.awaitChange(observed) }
                } else if (isPlaying) {
                    // Recheck while the transport is becoming ready.
                    withTimeoutOrNull(66L) { playbackClock.awaitChange(observed) }
                } else {
                    playbackClock.awaitChange(observed)
                }
            }
        }
    }
    BackHandler(enabled = playerOpen && showInlineLyricsPeek && !lyricsVisible) {
        showInlineLyricsPeek = false
    }
    val lyricsAlign = when (playerLyricsAlignment) {
        "CENTER" -> TextAlign.Center
        "END" -> TextAlign.End
        else -> TextAlign.Start
    }

    val isSpatialTrack = currentPlaybackQuality?.isDolbyAtmosOrSpatial() == true
    val deviceIcon = when {
        location?.id?.startsWith("bt_") == true -> RhythmIcons.BluetoothFilled
        location?.id == "wired_headset" -> RhythmIcons.HeadphonesFilled
        location?.id == "speaker" -> RhythmIcons.SpeakerFilled
        else -> RhythmIcons.Location
    }

    val swipeDismissThresholdPx = with(density) { 108.dp.toPx() }
    val swipeTrackThresholdPx = with(density) { 78.dp.toPx() }
    val dismissFraction = (swipeDismissAnim.value / (swipeDismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
    val dismissCornerRadius by animateDpAsState(
        targetValue = if (dismissFraction > 0.02f) (28.dp * dismissFraction + 8.dp) else 0.dp,
        animationSpec = spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = 500f,
        ),
        label = "np_dismiss_corner",
    )
    val safeDismissCorner = dismissCornerRadius.coerceAtLeast(0.dp)

    val chromeReveal = remember(expansionFractionProvider) {
        derivedStateOf {
            FullPlayerCompositionPolicy.staggeredFraction(
                fraction = expansionFractionProvider(),
                startOffset = 0.28f,
                span = 0.60f,
            )
        }
    }
    val windowHdr = LocalOxytocinHdrConfig.current
    val playerHdr = remember(windowHdr) { windowHdr.forPlayerRendering() }
    CompositionLocalProvider(
        LocalOxytocinHdrConfig provides playerHdr,
        LocalInfinityHazeState provides playerHazeState,
        LocalTabTitleReveal provides chromeReveal,
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - dismissFraction * 0.055f
                    scaleX = s
                    scaleY = s
                    translationY = swipeDismissAnim.value * 0.42f
                    val vy = if (isDraggingDismiss) liveDismissVelY else if (swipeDismissAnim.isRunning) swipeDismissAnim.velocity else 0f
                    val (_, blurY) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                        .computeDirectionalBlurPx(
                            velocityXPxPerSec = 0f,
                            velocityYPxPerSec = vy,
                            density = this.density,
                            maxBlurDp = 2.8f,
                            reducedMotion = reducedMotion,
                        )
                    val dragBlur = if (!reducedMotion && dismissFraction > 0.05f) dismissFraction * 4.5f * this.density else 0f
                    renderEffect = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                        .directional(0f, maxOf(blurY, dragBlur), decal = false)
                }
                .clip(RoundedCornerShape(topStart = safeDismissCorner, topEnd = safeDismissCorner))
                .background(animatedDeep)
                .then(
                    if (swipeToDismissEnabled && !showQuickActions && !lyricsVisible) {
                        Modifier.pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isDraggingDismiss = true
                                    dismissVelocityTracker.resetTracking()
                                    liveDismissVelY = 0f
                                },
                                onDragEnd = {
                                    val vy = dismissVelocityTracker.calculateVelocity().y
                                    isDraggingDismiss = false
                                    liveDismissVelY = 0f
                                    if (swipeDismissAnim.value > swipeDismissThresholdPx || vy > 1200f) {
                                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                                        onBack()
                                    }
                                    swipeScope.launch {
                                        swipeDismissAnim.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vy * 0.35f)
                                    }
                                },
                                onDragCancel = {
                                    isDraggingDismiss = false
                                    liveDismissVelY = 0f
                                    swipeScope.launch {
                                        swipeDismissAnim.animateTo(0f, InfinityMotion.settleSpring())
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    if (dragAmount > 0f || swipeDismissAnim.value > 0f) {
                                        change.consume()
                                        val next = (swipeDismissAnim.value + dragAmount).coerceAtLeast(0f)
                                        dismissVelocityTracker.addPosition(change.uptimeMillis, androidx.compose.ui.geometry.Offset(0f, next))
                                        liveDismissVelY = dismissVelocityTracker.calculateVelocity().y
                                        dismissDragTick++
                                        swipeScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                                            swipeDismissAnim.snapTo(next)
                                        }
                                    }
                                },
                            )
                        }
                    } else Modifier
                ),
        ) {
            // === Shared Live Blur Source (Ambient Backdrop + Actual Artwork / Canvas behind chrome) ===
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isPlayerVisible && !hasLiveCanvas) Modifier.hazeSource(state = playerHazeState) else Modifier),
            ) {
                // Layer 1: Living 4x4 AGSL Ambient Backdrop
                InfinityLivingAmbientBackdrop(
                    palette = ambientPalette,
                    running = FullPlayerRuntimePolicy.shouldRunAmbientEffects(
                        backdropEnabled = true,
                        isSheetVisible = isPlayerVisible,
                        swipeToDismissEnabled = false,
                    ) && (isPlaying || lyricsVisible),
                    modifier = Modifier.fillMaxSize().then(
                        if (isPlayerVisible && hasLiveCanvas) Modifier.hazeSource(state = playerHazeState) else Modifier,
                    ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = if (lyricsVisible) 0.04f else 0.08f),
                                0.52f to Color.Black.copy(alpha = if (lyricsVisible) 0.14f else 0.14f),
                                1f to Color.Black.copy(alpha = if (lyricsVisible) 0.30f else 0.42f),
                            )
                        ),
                )

                // Layer 2: Artwork / Live Animated Cover (flush at y=0, direct DstIn dissolve)
                AnimatedVisibility(
                    visible = !lyricsVisible,
                    enter = fadeIn(tween(240, delayMillis = 60, easing = InfinityMotion.EasePhysical)) +
                        slideInVertically(tween(260, delayMillis = 40, easing = InfinityMotion.EasePhysical)) { -it / 22 } +
                        scaleIn(initialScale = 0.955f, animationSpec = tween(260, delayMillis = 40, easing = InfinityMotion.EasePhysical)),
                    exit = fadeOut(tween(150, easing = InfinityMotion.EaseExit)) +
                        slideOutVertically(tween(180, easing = InfinityMotion.EaseExit)) { -it / 24 } +
                        scaleOut(targetScale = 0.96f, animationSpec = tween(180, easing = InfinityMotion.EaseExit)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .then(artworkFrame),
                ) {
                    val heroVisBlur by transition.animateFloat(
                        transitionSpec = { tween(220, easing = InfinityMotion.EasePhysical) },
                        label = "np_hero_vis_blur",
                    ) { state ->
                        if (state == EnterExitState.Visible) 0f else 1f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                onHeroArtworkBoundsInRoot?.invoke(coords.boundsInRoot())
                            }
                            .clipToBounds()
                            .then(
                                if (isCleanFullScreenMode) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                                        isCleanFullScreenMode = false
                                    }
                                } else Modifier
                            )
                            .then(
                                if (gesturePlayerSwipeTracks) {
                                    Modifier.pointerInput(song?.id) {
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                isDraggingHoriz = true
                                                horizVelocityTracker.resetTracking()
                                                liveHorizVelX = 0f
                                            },
                                            onDragEnd = {
                                                val vx = horizVelocityTracker.calculateVelocity().x
                                                isDraggingHoriz = false
                                                liveHorizVelX = 0f
                                                when {
                                                    horizontalSwipeAnim.value < -swipeTrackThresholdPx || vx < -1200f -> {
                                                        trackSwitchDirection = 1
                                                        performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                                        skipWithPlayingLatch(onSkipNext)
                                                    }
                                                    horizontalSwipeAnim.value > swipeTrackThresholdPx || vx > 1200f -> {
                                                        trackSwitchDirection = -1
                                                        performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                                        skipWithPlayingLatch(onSkipPrevious)
                                                    }
                                                }
                                                swipeScope.launch {
                                                    horizontalSwipeAnim.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.25f)
                                                }
                                            },
                                            onDragCancel = {
                                                isDraggingHoriz = false
                                                liveHorizVelX = 0f
                                                swipeScope.launch {
                                                    horizontalSwipeAnim.animateTo(0f, InfinityMotion.settleSpring())
                                                }
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                val next = horizontalSwipeAnim.value + dragAmount
                                                horizVelocityTracker.addPosition(change.uptimeMillis, androidx.compose.ui.geometry.Offset(next, 0f))
                                                liveHorizVelX = horizVelocityTracker.calculateVelocity().x
                                                horizDragTick++
                                                swipeScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                                                    horizontalSwipeAnim.snapTo(next)
                                                }
                                            },
                                        )
                                    }
                                } else Modifier
                            )
                            .graphicsLayer {
                                val baseAlpha = heroArtworkAlphaProvider?.invoke()?.coerceIn(0f, 1f) ?: 1f
                                val linked = connectedBridge != null &&
                                    connectedBridge.enabled &&
                                    connectedBridge.isLibraryBehindPlayer &&
                                    !lyricsVisible
                                var bridgeBlurPx = 0f
                                if (!linked) {
                                    alpha = baseAlpha
                                    val heroExp = expansionFractionProvider().coerceIn(0f, 1f)
                                    val heroScale = 1.06f - 0.06f * heroExp
                                    translationY = 0f
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                                    scaleX = heroScale
                                    scaleY = heroScale
                                } else {
                                    val exp = connectedBridge.expansionFraction.coerceIn(0f, 1f)
                                    if (exp in 0.002f..0.998f) {
                                        val pull = 1f - exp
                                        val pullWave = kotlin.math.sin(pull * kotlin.math.PI).toFloat()
                                        val u = ((exp - 0.12f) / 0.50f).coerceIn(0f, 1f)
                                        val handoffAlpha = u * u * (3f - 2f * u)
                                        alpha = baseAlpha * handoffAlpha
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                                        translationY = -(connectedBridge.playerOffsetPx * 0.52f * (1f - pull * 0.35f))
                                        scaleX = 1f + 0.03f * pullWave
                                        scaleY = 1f + 0.04f * pullWave
                                        if (!reducedMotion) {
                                            bridgeBlurPx = pullWave * 2.0f * this.density
                                        }
                                    } else {
                                        alpha = baseAlpha
                                        translationY = 0f
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                                        scaleX = 1f
                                        scaleY = 1f
                                    }
                                }
                                val visBlurPx = if (!reducedMotion && transition.currentState != transition.targetState) {
                                    heroVisBlur * 4.dp.toPx()
                                } else 0f
                                val totalBlurY = maxOf(visBlurPx, bridgeBlurPx)
                                renderEffect = if (totalBlurY > 0.25f) {
                                    chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                        .directional(0f, totalBlurY, decal = false)
                                } else null
                                compositingStrategy = if (isFullScreenLiveCanvas) {
                                    CompositingStrategy.Auto
                                } else {
                                    CompositingStrategy.Offscreen
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                if (!isFullScreenLiveCanvas) {
                                    val edge = artworkEdgeBlend?.value ?: 0f
                                    if (immersiveArtworkEnabled) {
                                        val fadeStart = 0.77f - edge * 0.13f
                                        val height = size.height.coerceAtLeast(1f)
                                        val fadeEnd = 1f - (1f / height).coerceAtMost(0.03f)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            immersiveMask != null && immersiveMaskBrush != null
                                        ) {
                                            immersiveMask.setFloatUniform("fadeStartY", height * fadeStart)
                                            immersiveMask.setFloatUniform("fadeEndY", height * fadeEnd)
                                            drawRect(brush = immersiveMaskBrush, blendMode = BlendMode.DstIn)
                                        } else {
                                            val span = fadeEnd - fadeStart
                                            val maskColor = Color.Black
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    fadeStart to maskColor,
                                                    (fadeStart + 0.25f * span) to maskColor.copy(alpha = 0.90f),
                                                    (fadeStart + 0.50f * span) to maskColor.copy(alpha = 0.50f),
                                                    (fadeStart + 0.75f * span) to maskColor.copy(alpha = 0.10f),
                                                    fadeEnd to maskColor.hdrTransparent(),
                                                ),
                                                blendMode = BlendMode.DstIn,
                                            )
                                        }
                                    } else {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colorStops = hdrGradientStops(
                                                    0.0f to Color.Black,
                                                    (0.54f - edge * 0.10f) to Color.Black,
                                                    (0.78f - edge * 0.05f) to Color.Black.copy(alpha = 0.44f),
                                                    0.97f to Color.Black.hdrTransparent(),
                                                    1.0f to Color.Black.hdrTransparent(),
                                                ),
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                } else {
                                    // Bottom legibility scrim over portrait full-screen live artwork
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = hdrGradientStops(
                                                0.0f to Color.Black.copy(alpha = 0.18f),
                                                (if (immersiveArtworkEnabled) 0.54f else 0.44f) to Color.Black.hdrTransparent(),
                                                (if (immersiveArtworkEnabled) 0.76f else 0.68f) to Color.Black.copy(alpha = 0.42f),
                                                1.0f to Color.Black.copy(alpha = 0.78f),
                                            ),
                                        ),
                                    )
                                }
                            },
                    ) {
                        // Animated modern track switch for static cover art (flush top-center crop, zero flat bands)
                        AnimatedContent(
                            targetState = highResArtworkUri to song?.title,
                            transitionSpec = {
                                val sign = if (trackSwitchDirection >= 0) 1 else -1
                                (fadeIn(tween(240, easing = InfinityMotion.EasePhysical)) +
                                    slideInHorizontally(InfinityMotion.readingTween(320)) { (it * 0.14f * sign).toInt() } +
                                    scaleIn(initialScale = 0.94f, animationSpec = InfinityMotion.readingTween(320))) togetherWith
                                    (fadeOut(tween(170, easing = InfinityMotion.EaseExit)) +
                                        slideOutHorizontally(tween(220, easing = InfinityMotion.EaseExit)) { (-it * 0.14f * sign).toInt() } +
                                        scaleOut(targetScale = 0.94f, animationSpec = tween(220, easing = InfinityMotion.EaseExit)))
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = (horizontalSwipeAnim.value * 0.22f).coerceIn(-84f, 84f)
                                    val vx = if (isDraggingHoriz) liveHorizVelX else if (horizontalSwipeAnim.isRunning) horizontalSwipeAnim.velocity else 0f
                                    val (blurX, _) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                                        .computeDirectionalBlurPx(
                                            velocityXPxPerSec = vx * 0.42f,
                                            velocityYPxPerSec = 0f,
                                            density = this.density,
                                            maxBlurDp = 2.6f,
                                            reducedMotion = reducedMotion,
                                        )
                                    renderEffect = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                        .directional(blurX, 0f, decal = false)
                                },
                            label = "np_art_switch",
                        ) { (artUri, artTitle) ->
                            val artSwapBlur by transition.animateFloat(
                                transitionSpec = { tween(260, easing = InfinityMotion.EasePhysical) },
                                label = "np_art_swap_blur",
                            ) { state ->
                                if (state == EnterExitState.Visible) 0f else 1f
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                                            artSwapBlur * 5.dp.toPx()
                                        } else 0f
                                        renderEffect = if (b > 0.25f) {
                                            chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                                .directional(b, 0f, decal = false)
                                        } else null
                                    }
                            ) {
                            if (artUri != null) {
                                AsyncImage(
                                    model = rememberOxytocinCoverRequest(
                                        artwork = artUri,
                                        originalSize = true,
                                        crossfadeMillis = 260,
                                    ),
                                    contentDescription = artTitle,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    onSuccess = { state ->
                                        coverIntrinsicSize = state.painter.intrinsicSize
                                    },
                                    onError = {
                                        if (!artLoadFailed && song?.artworkUri != null && artUri != song.artworkUri) {
                                            artLoadFailed = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                M3ImageUtils.TrackImage(
                                    imageUrl = null,
                                    trackName = artTitle,
                                    applyExpressiveShape = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        }

                        if (isPlayerVisible && hasLiveCanvas && canvasArtwork != null) {
                            CanvasArtworkPlayer(
                                primaryUrl = canvasArtwork.animated,
                                fallbackUrl = canvasArtwork.videoUrl,
                                isPlaying = isPlaying && isPlayerVisible,
                                alwaysPlay = isPlayerVisible,
                                onAspectRatioResolved = { ratio ->
                                    canvasAspectRatio = ratio
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Adaptive top glare scrim
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = hdrGradientStops(
                                            0f to Color.Black.copy(alpha = 0.20f + glare * 0.32f),
                                            1f to Color.Black.hdrTransparent(),
                                        )
                                    )
                                ),
                        )
                    }
                }
            }

            if (artworkBlurActive && showInlineLyricsPeek && isPlayerVisible && !lyricsVisible && !isCleanFullScreenMode &&
                needsArtworkBlur &&
                (highResArtworkUri != null || appleCanvasEnabled && canvasArtwork?.preferredAnimationUrl != null)
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .then(artworkFrame),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(if (adaptiveArtworkBlend) 0.50f else 0.42f)
                            .oxytocinProgressiveBackdropBlur(
                                hazeState = playerHazeState,
                                peakRadius = 14.dp,
                                fadeAtStart = true,
                                highQuality = adaptiveArtworkBlend,
                                strength = { artworkEdgeBlend?.value?.times(0.82f) ?: 1f },
                            ),
                    )
                }
            }

            // Tap-anywhere restore overlay when Full-Screen Hide-UI mode is active
            if (isCleanFullScreenMode && !lyricsVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                            isCleanFullScreenMode = false
                        },
                )
            }

            // === Layer 3: Centered Immersive Controls & Chrome ===
            val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val animatedTopInset by animateDpAsState(
                targetValue = if (lyricsFullScreenActive) 0.dp else statusBarTopDp,
                animationSpec = tween(260, easing = InfinityMotion.EasePhysical),
                label = "lyrics_fs_top_inset",
            )
            val animatedBottomInset by animateDpAsState(
                targetValue = if (lyricsFullScreenActive) 0.dp else navBarBottomDp,
                animationSpec = tween(260, easing = InfinityMotion.EasePhysical),
                label = "lyrics_fs_bottom_inset",
            )
            AnimatedVisibility(
                visible = !isCleanFullScreenMode || lyricsVisible,
                enter = fadeIn(tween(220, easing = InfinityMotion.EasePhysical)) +
                    slideInVertically(tween(260, easing = InfinityMotion.EasePhysical)) { it / 18 } +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = InfinityMotion.EasePhysical)),
                exit = fadeOut(tween(160, easing = InfinityMotion.EaseExit)) +
                    slideOutVertically(tween(190, easing = InfinityMotion.EaseExit)) { it / 18 } +
                    scaleOut(targetScale = 0.96f, animationSpec = tween(190, easing = InfinityMotion.EaseExit)),
                modifier = Modifier.fillMaxSize(),
            ) {
            val chromeVisBlur by transition.animateFloat(
                transitionSpec = { tween(220, easing = InfinityMotion.EasePhysical) },
                label = "np_chrome_vis_blur",
            ) { state ->
                if (state == EnterExitState.Visible) 0f else 1f
            }
            val chromeReducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val b = if (!chromeReducedMotion && transition.currentState != transition.targetState) {
                            chromeVisBlur * 6.dp.toPx()
                        } else 0f
                        renderEffect = if (b > 0.25f) {
                            chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                .isotropicDecal(b)
                        } else null
                    }
                    .padding(top = animatedTopInset, bottom = animatedBottomInset),
            ) {
                val hdr = LocalOxytocinHdrConfig.current
                val iconEmphasisTint = if (hdr.uiHdrActive) {
                    Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                } else Color.White
                val stageBadgeTint = if (hdr.uiHdrActive && hdr.hdrLyricsAndBadges) {
                    Color.White.copy(alpha = 0.92f).toOxytocinHdrRole(OxytocinHdrRole.BADGE_ACCENT, hdr)
                } else Color.White.copy(alpha = 0.92f)
                val titleEmphasisColor = if (hdr.uiHdrActive) {
                    Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                } else Color.White
                val reducedMotionUnfold = chromeReducedMotion
                val topBarUnfoldModifier = Modifier.graphicsLayer {
                    val s = FullPlayerCompositionPolicy.staggeredFraction(
                        fraction = expansionFractionProvider(),
                        startOffset = 0.16f,
                        span = 0.50f,
                    )
                    translationY = -(1f - s) * 22.dp.toPx()
                    alpha = 1f
                    val sc = 0.95f + 0.05f * s
                    scaleX = sc
                    scaleY = sc
                    val blurPx = if (!reducedMotionUnfold && s < 0.98f) (1f - s) * 6.5.dp.toPx() else 0f
                    renderEffect = if (blurPx > 0.25f) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                            .directional(0f, blurPx, decal = true)
                    } else null
                }
                val titleBlockUnfoldModifier = Modifier.graphicsLayer {
                    val s = FullPlayerCompositionPolicy.staggeredFraction(
                        fraction = expansionFractionProvider(),
                        startOffset = 0.22f,
                        span = 0.50f,
                    )
                    translationY = (1f - s) * 26.dp.toPx()
                    alpha = 1f
                    val sc = 0.95f + 0.05f * s
                    scaleX = sc
                    scaleY = sc
                    val blurPx = if (!reducedMotionUnfold && s < 0.98f) (1f - s) * 6.5.dp.toPx() else 0f
                    renderEffect = if (blurPx > 0.25f) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                            .directional(0f, blurPx, decal = true)
                    } else null
                }
                val transportUnfoldModifier = Modifier.graphicsLayer {
                    val s = FullPlayerCompositionPolicy.staggeredFraction(
                        fraction = expansionFractionProvider(),
                        startOffset = 0.30f,
                        span = 0.52f,
                    )
                    translationY = (1f - s) * 38.dp.toPx()
                    alpha = 1f
                    val sc = 0.95f + 0.05f * s
                    scaleX = sc
                    scaleY = sc
                    val blurPx = if (!reducedMotionUnfold && s < 0.98f) (1f - s) * 6.5.dp.toPx() else 0f
                    renderEffect = if (blurPx > 0.25f) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                            .directional(0f, blurPx, decal = true)
                    } else null
                }
                val lyricsPillUnfoldModifier = Modifier.graphicsLayer {
                    val s = FullPlayerCompositionPolicy.staggeredFraction(
                        fraction = expansionFractionProvider(),
                        startOffset = 0.38f,
                        span = 0.48f,
                    )
                    translationY = (1f - s) * 48.dp.toPx()
                    alpha = 1f
                    val sc = 0.95f + 0.05f * s
                    scaleX = sc
                    scaleY = sc
                    val blurPx = if (!reducedMotionUnfold && s < 0.98f) (1f - s) * 6.5.dp.toPx() else 0f
                    renderEffect = if (blurPx > 0.25f) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                            .directional(0f, blurPx, decal = true)
                    } else null
                }

                AnimatedContent(
                    targetState = lyricsVisible,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    transitionSpec = {
                        if (targetState) {
                            (slideInVertically(tween(240, delayMillis = 85, easing = InfinityMotion.EasePhysical)) { it / 28 } +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(240, delayMillis = 85, easing = InfinityMotion.EasePhysical))) togetherWith
                                (slideOutVertically(tween(130, easing = InfinityMotion.EaseExit)) { -it / 28 } +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(130, easing = InfinityMotion.EaseExit)))
                        } else {
                            (slideInVertically(tween(240, delayMillis = 85, easing = InfinityMotion.EasePhysical)) { -it / 28 } +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(240, delayMillis = 85, easing = InfinityMotion.EasePhysical))) togetherWith
                                (slideOutVertically(tween(130, easing = InfinityMotion.EaseExit)) { it / 28 } +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(130, easing = InfinityMotion.EaseExit)))
                        }
                    },
                    label = "infinity_player_lyrics_toggle",
                ) { showingLyrics ->
                    val lyricsSwapAlpha by transition.animateFloat(
                        transitionSpec = {
                            if (targetState == EnterExitState.Visible) {
                                tween(210, delayMillis = 95, easing = InfinityMotion.EasePhysical)
                            } else {
                                tween(115, easing = InfinityMotion.EaseExit)
                            }
                        },
                        label = "infinity_lyrics_swap_alpha",
                    ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
                    val lyricsSwapBlur by transition.animateFloat(
                        transitionSpec = { tween(220, easing = InfinityMotion.EasePhysical) },
                        label = "infinity_lyrics_swap_blur",
                    ) { state ->
                        if (state == EnterExitState.Visible) 0f else 1f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val transitioning = transition.currentState != transition.targetState
                                alpha = lyricsSwapAlpha
                                val b = if (!reducedMotionUnfold && transitioning) {
                                    lyricsSwapBlur * 3.dp.toPx()
                                } else 0f
                                renderEffect = if (b > 0.25f) {
                                    chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                        .directional(0f, b, decal = true)
                                } else null
                                compositingStrategy = if (transitioning) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
                            }
                    ) {
                    if (showingLyrics) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Full-screen synced lyrics top header (hides in true fullscreen immersive lyrics)
                            AnimatedVisibility(
                                visible = !lyricsFullScreenActive,
                                enter = expandVertically(tween(240, easing = InfinityMotion.EasePhysical)) +
                                    fadeIn(tween(200, easing = InfinityMotion.EasePhysical)),
                                exit = shrinkVertically(tween(200, easing = InfinityMotion.EaseExit)) +
                                    fadeOut(tween(150, easing = InfinityMotion.EaseExit)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(topBarUnfoldModifier)
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(InfinityTokens.RadiusArtSm))
                                            .clickable {
                                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                onToggleLyrics()
                                            },
                                    ) {
                                        M3ImageUtils.TrackImage(
                                            imageUrl = song?.artworkUri,
                                            trackName = song?.title,
                                            shape = RoundedCornerShape(InfinityTokens.RadiusArtSm),
                                            applyExpressiveShape = false,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                onToggleLyrics()
                                            },
                                    ) {
                                        OxytocinBlurAnimatedText(
                                            text = song?.title ?: stringResource(R.string.unknown_track),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = titleEmphasisColor,
                                            textAlign = TextAlign.Start,
                                            direction = trackSwitchDirection,
                                        )
                                        OxytocinBlurAnimatedText(
                                            text = song?.artist ?: stringResource(R.string.unknown_artist),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.74f).toPlayerSupportingText(hdr),
                                            textAlign = TextAlign.Start,
                                            direction = trackSwitchDirection,
                                        )
                                    }
                                    OxytocinGlassCircle(
                                        size = 40.dp,
                                        fillColor = topChromeFill,
                                        borderColor = animatedChromeBorder,
                                        useLiveBlur = true,
                                        onClick = {
                                            showLyricsPanel = false
                                            onQueueClick()
                                        },
                                    ) {
                                        Icon(
                                            imageVector = RhythmIcons.Queue,
                                            contentDescription = "Queue",
                                            tint = iconEmphasisTint,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    OxytocinGlassCircle(
                                        size = 40.dp,
                                        fillColor = if (showLyricsPanel) {
                                            animatedAccent.copy(alpha = 0.34f)
                                        } else topChromeFill,
                                        borderColor = animatedChromeBorder,
                                        useLiveBlur = true,
                                        onClick = {
                                            showQuickActions = false
                                            showLyricsPanel = true
                                        },
                                    ) {
                                        Icon(
                                            imageVector = MaterialSymbolIcon("grid_view", filled = true),
                                            contentDescription = "Lyrics controls",
                                            tint = if (showLyricsPanel && hdr.uiHdrActive) {
                                                animatedAccent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
                                            } else iconEmphasisTint,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }

                            MochyInfinityLyricsView(
                                isLoadingLyrics = lyricsPending,
                                lyricFrame = lyricsFrame,
                                timeline = timeline,
                                onLyricsSeek = seekFromLyrics.takeIf { tapLyricsToSeek && onLyricsSeek != null },
                                onRetryLyrics = onRetryLyrics,
                                onShowLyricsEditor = onShowLyricsEditor,
                                showTranslation = showLyricsTranslation,
                                showRomanization = showLyricsRomanization,
                                textAlignment = lyricsAlign,
                                autoAlignVoices = playerLyricsAlignment == "AUTO",
                                textSizeMultiplier = playerLyricsTextSize,
                                edgeFadeColor = Color.Transparent,
                                useSoftLight = !hdr.uiHdrActive &&
                                    maxOf(ambientPalette.accent.luminance(), ambientPalette.seamLeft.luminance()) > 0.24f,
                                parsedLyrics = parsedLyrics,
                                playbackClock = playbackClock,
                                songId = song?.id,
                                onBackgroundTap = lyricsBackgroundTap.takeIf { lyricsFullScreenActive },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Minimal top chrome: collapse chevron LEFT + 3-bar menu RIGHT ONLY (no top album pill!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(topBarUnfoldModifier)
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                OxytocinGlassCircle(
                                    size = 42.dp,
                                    fillColor = topChromeFill,
                                    borderColor = animatedChromeBorder,
                                    useLiveBlur = true,
                                    onClick = onBack,
                                ) {
                                    Icon(
                                        imageVector = RhythmIcons.Navigation.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = iconEmphasisTint,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                OxytocinGlassCircle(
                                    size = 42.dp,
                                    fillColor = topChromeFill,
                                    borderColor = animatedChromeBorder,
                                    useLiveBlur = true,
                                    onClick = {
                                        showFullMenuOptions = false
                                        showQuickActions = true
                                    },
                                ) {
                                    OxytocinIcons.Menu3Bars(
                                        modifier = Modifier.size(20.dp),
                                        tint = iconEmphasisTint,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            AnimatedContent(
                                targetState = showInlineLyricsPeek,
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier.fillMaxWidth().clipToBounds(),
                                transitionSpec = {
                                    if (reducedMotionUnfold) {
                                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                                    } else {
                                        val direction = if (targetState) 1 else -1
                                        (slideInVertically(tween(205, delayMillis = 115, easing = InfinityMotion.EasePhysical)) {
                                            it * direction
                                        } togetherWith slideOutVertically(tween(115, easing = InfinityMotion.EaseExit)) {
                                            -it * direction
                                        }).using(SizeTransform(clip = true) { _, _ ->
                                            tween(320, easing = InfinityMotion.EasePhysical)
                                        })
                                    }
                                },
                                label = "inline_lyrics_metadata_swap",
                            ) { showPeek ->
                                val blur = transition.animateFloat(
                                    transitionSpec = { tween(115, easing = InfinityMotion.EasePhysical) },
                                    label = "inline_lyrics_metadata_blur",
                                ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
                                Box(
                                    Modifier.fillMaxWidth().graphicsLayer {
                                        val blurY = if (reducedMotionUnfold) 0f else blur.value * 4.dp.toPx()
                                        renderEffect = if (blurY > 0.25f) {
                                            chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                                .directional(0f, blurY, decal = true)
                                        } else null
                                    },
                                ) {
                                    if (showPeek) {
                                        PlayerInlineLyricsPeek(
                                            parsedLyrics = parsedLyrics,
                                            isLoadingLyrics = lyricsPending,
                                            lyricFrame = lyricsFrame,
                                            songId = song?.id,
                                            playbackClock = playbackClock,
                                            onDismiss = {
                                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                showInlineLyricsPeek = false
                                            },
                                        )
                                    } else {
                                        // === CENTERED Tidal-Style Quality Badge ABOVE Song Title & Artist ===
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(titleBlockUnfoldModifier)
                                                .padding(horizontal = 26.dp)
                                                .padding(bottom = 18.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (playerShowAudioQualityBadges && currentPlaybackQuality != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                                    modifier = Modifier.padding(bottom = 2.dp),
                                                ) {
                                                    OxytocinAudioQualityBadge(
                                                        qualityInfo = currentPlaybackQuality,
                                                        quickActionsTint = animatedChromeTint,
                                                        hazeState = playerHazeState,
                                                        onClick = {
                                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                            showSpatialStageSheet = true
                                                        },
                                                    )
                                                    if (isSpatialTrack) {
                                                        val stagePillSrc = remember { MutableInteractionSource() }
                                                        Row(
                                                            modifier = Modifier
                                                                .oxytocinPillPhysics(
                                                                    interactionSource = stagePillSrc,
                                                                    shape = CircleShape,
                                                                    glowColor = stageBadgeTint,
                                                                )
                                                                .clip(CircleShape)
                                                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                                                .clickable(
                                                                    interactionSource = stagePillSrc,
                                                                    indication = null,
                                                                ) {
                                                                    performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                                                    showSpatialStageSheet = true
                                                                }
                                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector = MaterialSymbolIcon("surround_sound", filled = true),
                                                                contentDescription = "3D Stage",
                                                                tint = stageBadgeTint,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                            Text(
                                                                text = "3D Stage",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                ),
                                                                color = stageBadgeTint,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            OxytocinBlurAnimatedText(
                                                text = song?.title ?: stringResource(R.string.unknown_track),
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontSize = 24.sp,
                                                    lineHeight = 30.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = (-0.5).sp,
                                                ),
                                                color = titleEmphasisColor,
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                direction = trackSwitchDirection,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                    ) {
                                                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                        onSongInfoClick()
                                                    },
                                            )
                                            val artistDisplay = song?.artist ?: stringResource(R.string.unknown_artist)
                                            val artistStyle = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.sp,
                                                lineHeight = 20.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = (-0.1).sp,
                                            )
                                            val artistColor = Color.White.copy(alpha = 0.78f).toPlayerSupportingText(hdr)
                                            AnimatedContent(
                                                targetState = artistDisplay,
                                                transitionSpec = {
                                                    val enterOffset = if (trackSwitchDirection >= 0) 24 else -24
                                                    (slideInHorizontally(tween(240, easing = InfinityMotion.EasePhysical)) { enterOffset } +
                                                        scaleIn(initialScale = 0.96f, animationSpec = tween(240, easing = InfinityMotion.EasePhysical))) togetherWith
                                                        (slideOutHorizontally(tween(180, easing = InfinityMotion.EaseExit)) { -enterOffset } +
                                                            scaleOut(targetScale = 0.96f, animationSpec = tween(180, easing = InfinityMotion.EaseExit)))
                                                },
                                                label = "infinity_player_artist_switch",
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { currentArtistText ->
                                                val artistBlur by transition.animateFloat(
                                                    transitionSpec = { tween(200, easing = InfinityMotion.EasePhysical) },
                                                    label = "np_artist_swap_blur",
                                                ) { state ->
                                                    if (state == EnterExitState.Visible) 0f else 1f
                                                }
                                                chromahub.rhythm.app.shared.presentation.components.bottomsheets.OxytocinTappableArtistText(
                                                    rawArtist = currentArtistText,
                                                    style = artistStyle,
                                                    color = artistColor,
                                                    maxLines = 1,
                                                    textAlign = TextAlign.Center,
                                                    onArtistClick = { tappedName ->
                                                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                                                        if (onShowArtistByName != null) {
                                                            onShowArtistByName(tappedName)
                                                        } else {
                                                            onShowArtist()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .graphicsLayer {
                                                            val b = if (!reducedMotionUnfold && transition.currentState != transition.targetState) {
                                                                artistBlur * 5.dp.toPx()
                                                            } else 0f
                                                            renderEffect = if (b > 0.25f) {
                                                                chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                                                    .isotropicDecal(b)
                                                            } else null
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }

                // === Centered Transport Deck + 2-Stage Bottom Pill (hidden in immersive fullscreen lyrics) ===
                AnimatedVisibility(
                    visible = !(lyricsVisible && lyricsFullScreenActive),
                    enter = expandVertically(tween(260, easing = InfinityMotion.EasePhysical)) +
                        fadeIn(tween(200, easing = InfinityMotion.EasePhysical)),
                    exit = shrinkVertically(tween(220, easing = InfinityMotion.EaseExit)) +
                        fadeOut(tween(150, easing = InfinityMotion.EaseExit)),
                ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(transportUnfoldModifier)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PlayerSeekBarSection(
                        progress = progress,
                        totalTimeMs = totalTimeMs,
                        currentTimeStr = currentTimeStr,
                        totalTimeStr = totalTimeStr,
                        frostedTrackTint = animatedChromeTint.takeIf { frostedSeekBarEnabled },
                        onSeek = seekFromPlayer,
                        onTotalTimeClick = {
                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                            onTotalTimeClick()
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaybackModeButton(
                            active = isShuffleEnabled,
                            label = "Shuffle",
                            icon = RhythmIcons.Player.Shuffle,
                            onClick = onToggleShuffle,
                        )

                        OxytocinGlassCircle(
                            size = 58.dp,
                            fillColor = lowerChromeFill,
                            borderColor = animatedChromeBorder.copy(alpha = 0.18f),
                            useLiveBlur = true,
                            onClick = {
                                trackSwitchDirection = -1
                                skipWithPlayingLatch(onSkipPrevious)
                            },
                        ) {
                            OxytocinIcons.SkipPrevious(
                                modifier = Modifier.size(28.dp),
                                tint = iconEmphasisTint,
                            )
                        }

                        val playCorner by animateDpAsState(
                            targetValue = if (isPlaying || holdPlayingGlyph) 26.dp else 38.dp,
                            animationSpec = InfinityMotion.tactileSpring(),
                            label = "np_play_corner",
                        )
                        val safePlayCorner = playCorner.coerceAtLeast(0.dp)
                        val playShape = RoundedCornerShape(safePlayCorner)
                        val playSrc = remember { MutableInteractionSource() }
                        val basePlayFill = lerp(Color.White.copy(alpha = 0.94f), animatedAccent, 0.16f)
                        val playFill = if (hdr.uiHdrActive) {
                            basePlayFill.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
                        } else basePlayFill
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .oxytocinPillPhysics(
                                    interactionSource = playSrc,
                                    shape = playShape,
                                    pressedScale = 0.92f,
                                    glowColor = animatedAccent,
                                )
                                .clip(playShape)
                                .background(playFill, playShape)
                                .clickable(interactionSource = playSrc, indication = null) {
                                    performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                    holdPlayingGlyph = false
                                    onPlayPause()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isMediaLoading && !isSeeking && !holdPlayingGlyph) {
                                InfinitySpinner(
                                    modifier = Modifier.size(26.dp),
                                    color = Color(0xFF101218),
                                    trackColor = Color(0xFF101218).copy(alpha = 0.2f),
                                )
                            } else {
                                OxytocinIcons.PlayPauseMorph(
                                    isPlaying = isPlaying || holdPlayingGlyph,
                                    modifier = Modifier.size(32.dp),
                                    tint = Color(0xFF101218),
                                )
                            }
                        }

                        OxytocinGlassCircle(
                            size = 58.dp,
                            fillColor = lowerChromeFill,
                            borderColor = animatedChromeBorder.copy(alpha = 0.18f),
                            useLiveBlur = true,
                            onClick = {
                                trackSwitchDirection = 1
                                skipWithPlayingLatch(onSkipNext)
                            },
                        ) {
                            OxytocinIcons.SkipNext(
                                modifier = Modifier.size(28.dp),
                                tint = iconEmphasisTint,
                            )
                        }

                        PlaybackModeButton(
                            active = repeatMode != Player.REPEAT_MODE_OFF,
                            label = if (repeatMode == Player.REPEAT_MODE_ONE) "Repeat one" else "Repeat",
                            icon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                                RhythmIcons.Player.RepeatOne
                            } else {
                                RhythmIcons.Player.Repeat
                            },
                            onClick = onToggleRepeat,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // === Single 2-Stage Bottom Lyrics Handle (isolated clock/ticker; Back to player when lyrics open) ===
                PlayerBottomLyricsPill(
                    lyricsVisible = lyricsVisible,
                    showLyrics = showLyrics,
                    showInlineLyricsPeek = showInlineLyricsPeek,
                    parsedLyrics = parsedLyrics,
                    lyricFrame = lyricsFrame,
                    timeline = timeline,
                    isLoadingLyrics = lyricsPending,
                    isPlaying = isPlaying,
                    queuePosition = queuePosition,
                    queueTotal = queueTotal,
                    playbackClock = playbackClock,
                    animatedChromeTint = animatedChromeTint,
                    onShowInlinePeek = {
                        performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                        showInlineLyricsPeek = true
                    },
                    onHideInlinePeek = { showInlineLyricsPeek = false },
                    onQueueClick = {
                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                        onQueueClick()
                    },
                    onToggleLyrics = {
                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                        showInlineLyricsPeek = false
                        onToggleLyrics()
                    },
                    modifier = lyricsPillUnfoldModifier,
                )
                }
                }
            }
            }

            val quickActionsVisible = playerOpen && showQuickActions
            BackHandler(enabled = quickActionsVisible) { showQuickActions = false }
            val quickActionsDim by animateFloatAsState(
                targetValue = if (quickActionsVisible) 0.42f else 0f,
                animationSpec = InfinityMotion.fastTween(),
                label = "quick_actions_scrim_dim",
            )
            if (quickActionsVisible || quickActionsDim > 0.005f) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = quickActionsDim))
                        .then(
                            if (quickActionsVisible) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showQuickActions = false },
                                )
                            } else Modifier
                        ),
                )
            }

            AnimatedVisibility(
                visible = quickActionsVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                enter = fadeIn(tween(180, easing = InfinityMotion.EasePhysical)) +
                    slideInVertically(InfinityMotion.sheetSpring()) { (it * 0.42f).toInt() } +
                    scaleIn(initialScale = 0.92f, animationSpec = InfinityMotion.dialogSpring()),
                exit = fadeOut(tween(135, easing = InfinityMotion.EaseExit)) +
                    slideOutVertically(InfinityMotion.fastTween()) { (it * 0.42f).toInt() } +
                    scaleOut(targetScale = 0.93f, animationSpec = InfinityMotion.fastTween()),
            ) {
                val qaBlur by transition.animateFloat(
                    transitionSpec = { InfinityMotion.fastTween() },
                    label = "quick_actions_sheet_blur",
                ) { state ->
                    if (state == EnterExitState.Visible) 0f else 1f
                }
                val qaReducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .graphicsLayer {
                            val b = if (!qaReducedMotion && transition.currentState != transition.targetState) {
                                qaBlur * 5.dp.toPx()
                            } else 0f
                            renderEffect = if (b > 0.25f) {
                                chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                    .directional(0f, b, decal = true)
                            } else null
                        }
                        .oxytocinQuickActionsGlass(
                            shape = RoundedCornerShape(32.dp),
                            hazeState = playerHazeState,
                            chromeTint = animatedChromeTint,
                        ),
                ) {
                    CompositionLocalProvider(LocalInfinityHazeState provides null) {
                        OxytocinOverlayTextMotion {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .oxytocinTabTitleMotion(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.align(Alignment.CenterHorizontally)
                                    .size(width = 36.dp, height = 4.dp)
                                    .background(Color.White.copy(alpha = 0.26f), CircleShape)
                            )

                            // Hidden album shortcut sits cleanly at top of the 3-bar menu
                            val albumName = song?.album
                            if (!albumName.isNullOrBlank() && !albumName.equals("<unknown>", ignoreCase = true)) {
                                val albumRowShape = RoundedCornerShape(20.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(albumRowShape)
                                        .background(Color.White.copy(alpha = 0.09f), albumRowShape)
                                        .oxytocinGlassSheen(shape = albumRowShape, subtle = true)
                                        .clickable {
                                            showQuickActions = false
                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                            onShowAlbumBottomSheet()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    M3ImageUtils.TrackImage(
                                        imageUrl = song.artworkUri,
                                        trackName = song.album,
                                        shape = RoundedCornerShape(12.dp),
                                        applyExpressiveShape = false,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.album,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.toPlayerSupportingText(playerHdr),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Open album",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.58f).toPlayerSupportingText(playerHdr),
                                        )
                                    }
                                    Icon(
                                        imageVector = MaterialSymbolIcon("chevron_right"),
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.55f).toPlayerSupportingText(playerHdr),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Quick Full-Screen (Hide UI) pill inside 3-bar menu
                            val fullScreenShape = RoundedCornerShape(20.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(fullScreenShape)
                                    .background(Color.White.copy(alpha = 0.09f), fullScreenShape)
                                    .oxytocinGlassSheen(shape = fullScreenShape, subtle = true)
                                    .clickable {
                                        performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                        showQuickActions = false
                                        isCleanFullScreenMode = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = MaterialSymbolIcon("fullscreen", filled = true),
                                    contentDescription = null,
                                    tint = Color.White.toPlayerSupportingText(playerHdr),
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = "Full screen",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.toPlayerSupportingText(playerHdr),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Tap cover to restore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.54f).toPlayerSupportingText(playerHdr),
                                )
                            }

                            // Tier 1: Essentials (Like thumbs-up, Queue, FX/Speed, Output)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OxytocinMenuTile(
                                    label = if (isFavorite) "Liked" else "Like",
                                    active = isFavorite,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                        onToggleFavorite()
                                    },
                                ) { tint ->
                                    OxytocinIcons.Like(
                                        liked = isFavorite,
                                        modifier = Modifier.size(20.dp),
                                        tint = tint,
                                    )
                                }
                                QuickActionTile(
                                    icon = RhythmIcons.Queue,
                                    label = "Queue",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showQuickActions = false
                                        onQueueClick()
                                    },
                                )
                                QuickActionTile(
                                    icon = MaterialSymbolIcon("speed", filled = spaceEffectsActive),
                                    label = if (spaceEffectsActive) "FX On" else "Space FX",
                                    active = spaceEffectsActive,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showQuickActions = false
                                        onPlaybackSpeed()
                                    },
                                )
                                QuickActionTile(
                                    icon = deviceIcon,
                                    label = "Output",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showQuickActions = false
                                        onDeviceClick()
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                QuickActionTile(
                                    icon = MaterialSymbolIcon("surround_sound", filled = true),
                                    label = "3D Stage",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showQuickActions = false
                                        showSpatialStageSheet = true
                                    },
                                )
                                QuickActionTile(
                                    icon = MaterialSymbolIcon("motion_photos_on", filled = appleCanvasEnabled),
                                    label = "Motion",
                                    active = appleCanvasEnabled,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                        appSettings.setAppleCanvasEnabled(!appleCanvasEnabled)
                                    },
                                )
                                QuickActionTile(
                                    icon = MaterialSymbolIcon("graphic_eq", filled = true),
                                    label = "Quality",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showQuickActions = false
                                        showPlaybackQualitySheet = true
                                    },
                                )
                                QuickActionTile(
                                    icon = MaterialSymbolIcon(if (showFullMenuOptions) "expand_less" else "expand_more"),
                                    label = if (showFullMenuOptions) "Less" else "Full Menu",
                                    active = showFullMenuOptions,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        performInfinityHaptic(view, InfinityHapticKind.TICK)
                                        showFullMenuOptions = !showFullMenuOptions
                                    },
                                )
                            }

                            // Tier 2: Expandable Full Options
                            AnimatedVisibility(
                                visible = showFullMenuOptions,
                                enter = fadeIn(tween(180, easing = InfinityMotion.EasePhysical)) +
                                    expandVertically(InfinityMotion.tactileSpring()) +
                                    scaleIn(initialScale = 0.96f, animationSpec = InfinityMotion.tactileSpring()),
                                exit = fadeOut(tween(120, easing = InfinityMotion.EaseExit)) +
                                    shrinkVertically(InfinityMotion.fastTween()) +
                                    scaleOut(targetScale = 0.96f, animationSpec = InfinityMotion.fastTween()),
                            ) {
                                val tier2Blur by transition.animateFloat(
                                    transitionSpec = { InfinityMotion.fastTween() },
                                    label = "quick_actions_tier2_blur",
                                ) { state ->
                                    if (state == EnterExitState.Visible) 0f else 1f
                                }
                                val tier2ReducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.graphicsLayer {
                                        val b = if (!tier2ReducedMotion && transition.currentState != transition.targetState) {
                                            tier2Blur * 6.dp.toPx()
                                        } else 0f
                                        renderEffect = if (b > 0.25f) {
                                            chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                                .directional(0f, b, decal = true)
                                        } else null
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("equalizer"),
                                            label = "Equalizer",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onEqualizer()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("bedtime", filled = true),
                                            label = "Timer",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onSleepTimer()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("tune"),
                                            label = "Pitch",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onPlaybackPitch()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("playlist_add"),
                                            label = "Playlist",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onAddToPlaylist()
                                            },
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("share"),
                                            label = "Share",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onShareFile()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("info"),
                                            label = "Song Info",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onSongInfoClick()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("bookmark"),
                                            label = "Bookmarks",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onShowBookmarks()
                                            },
                                        )
                                        QuickActionTile(
                                            icon = MaterialSymbolIcon("settings"),
                                            label = "Settings",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                showQuickActions = false
                                                onMoreClick()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
            // === Lyrics Cube Control Panel (matches Full Player Quick Actions glass & cubes) ===
            val lyricsPanelVisible = playerOpen && lyricsVisible && showLyricsPanel
            BackHandler(enabled = lyricsPanelVisible) { showLyricsPanel = false }
            val lyricsPanelDim by animateFloatAsState(
                targetValue = if (lyricsPanelVisible) 0.42f else 0f,
                animationSpec = InfinityMotion.fastTween(),
                label = "lyrics_panel_scrim_dim",
            )
            if (lyricsPanelVisible || lyricsPanelDim > 0.005f) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = lyricsPanelDim))
                        .then(
                            if (lyricsPanelVisible) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showLyricsPanel = false },
                                )
                            } else Modifier
                        ),
                )
            }

            AnimatedVisibility(
                visible = lyricsPanelVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                enter = fadeIn(tween(180, easing = InfinityMotion.EasePhysical)) +
                    slideInVertically(InfinityMotion.sheetSpring()) { (it * 0.42f).toInt() } +
                    scaleIn(initialScale = 0.92f, animationSpec = InfinityMotion.dialogSpring()),
                exit = fadeOut(tween(135, easing = InfinityMotion.EaseExit)) +
                    slideOutVertically(InfinityMotion.fastTween()) { (it * 0.42f).toInt() } +
                    scaleOut(targetScale = 0.93f, animationSpec = InfinityMotion.fastTween()),
            ) {
                val lpBlur by transition.animateFloat(
                    transitionSpec = { InfinityMotion.fastTween() },
                    label = "lyrics_panel_sheet_blur",
                ) { state ->
                    if (state == EnterExitState.Visible) 0f else 1f
                }
                val lpReducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
                val lpHdr = LocalOxytocinHdrConfig.current
                val lpEmphasis = if (lpHdr.uiHdrActive) {
                    Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, lpHdr)
                } else Color.White
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .graphicsLayer {
                            val b = if (!lpReducedMotion && transition.currentState != transition.targetState) {
                                lpBlur * 5.dp.toPx()
                            } else 0f
                            renderEffect = if (b > 0.25f) {
                                chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                    .directional(0f, b, decal = true)
                            } else null
                        }
                        .oxytocinQuickActionsGlass(
                            shape = RoundedCornerShape(32.dp),
                            hazeState = playerHazeState,
                            chromeTint = animatedChromeTint,
                        ),
                ) {
                    CompositionLocalProvider(
                        LocalInfinityHazeState provides null,
                        LocalOxytocinPopupMenu provides true,
                    ) {
                        OxytocinOverlayTextMotion {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                                    .oxytocinTabTitleMotion(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier.align(Alignment.CenterHorizontally)
                                        .size(width = 36.dp, height = 4.dp)
                                        .background(Color.White.copy(alpha = 0.26f), CircleShape),
                                )

                                // Hero Pill: True Fullscreen Immersive Lyrics (hides ALL UI + Android system bars)
                                val fsPillShape = RoundedCornerShape(20.dp)
                                val fsPillSrc = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .oxytocinPillPhysics(
                                            interactionSource = fsPillSrc,
                                            shape = fsPillShape,
                                            pressedScale = 0.96f,
                                            consumeDrag = false,
                                        )
                                        .clip(fsPillShape)
                                        .background(Color.White.copy(alpha = 0.10f), fsPillShape)
                                        .oxytocinGlassSheen(shape = fsPillShape, subtle = true)
                                        .clickable(interactionSource = fsPillSrc, indication = null) {
                                            performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                            showLyricsPanel = false
                                            isLyricsFullScreen = true
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbolIcon("fullscreen", filled = true),
                                        contentDescription = null,
                                        tint = lpEmphasis,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Full screen lyrics",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lpEmphasis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "Hide UI & status bar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.56f).toPlayerSupportingText(lpHdr),
                                    )
                                }

                                // Cube Row 1: Queue, Translate, Romanize, Align
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    QuickActionTile(
                                        icon = RhythmIcons.Queue,
                                        label = "Queue",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                            showLyricsPanel = false
                                            onQueueClick()
                                        },
                                    )
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon("translate"),
                                        label = "Translate",
                                        active = showLyricsTranslation,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                            appSettings.setShowLyricsTranslation(!showLyricsTranslation)
                                        },
                                    )
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon("subtitles", filled = showLyricsRomanization),
                                        label = "Romanize",
                                        active = showLyricsRomanization,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                            appSettings.setShowLyricsRomanization(!showLyricsRomanization)
                                        },
                                    )
                                    val alignIconName = when (playerLyricsAlignment) {
                                        "CENTER" -> "format_align_center"
                                        "END" -> "format_align_right"
                                        else -> "format_align_left"
                                    }
                                    val alignLabel = when (playerLyricsAlignment) {
                                        "CENTER" -> "Center"
                                        "END" -> "Right"
                                        "START" -> "Left"
                                        else -> "Auto"
                                    }
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon(alignIconName),
                                        label = alignLabel,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                            val nextAlign = when (playerLyricsAlignment) {
                                                "CENTER" -> "END"
                                                "END" -> "START"
                                                "START" -> "AUTO"
                                                else -> "CENTER"
                                            }
                                            appSettings.setPlayerLyricsAlignment(nextAlign)
                                        },
                                    )
                                }

                                // Cube Row 2: Size, Refresh, Edit, Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val sizeLabel = when {
                                        playerLyricsTextSize < 0.93f -> "Size · S"
                                        playerLyricsTextSize > 1.09f -> "Size · L"
                                        else -> "Size · M"
                                    }
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon("format_size"),
                                        label = sizeLabel,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                            val nextSize = when {
                                                playerLyricsTextSize < 0.93f -> 1.0f
                                                playerLyricsTextSize > 1.09f -> 0.86f
                                                else -> 1.18f
                                            }
                                            appSettings.setPlayerLyricsTextSize(nextSize)
                                        },
                                    )
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon("refresh"),
                                        label = "Refresh",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                            showLyricsPanel = false
                                            onRetryLyrics()
                                        },
                                    )
                                    QuickActionTile(
                                        icon = MaterialSymbolIcon("edit"),
                                        label = "Edit",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                            showLyricsPanel = false
                                            onShowLyricsEditor()
                                        },
                                    )
                                    OxytocinMenuTile(
                                        label = "Controls",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                                            showLyricsPanel = false
                                            showFullMenuOptions = false
                                            showQuickActions = true
                                        },
                                    ) { tint ->
                                        OxytocinIcons.Menu3Bars(
                                            modifier = Modifier.size(19.dp),
                                            tint = tint,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating auto-hiding exit pill in True Fullscreen Immersive Lyrics
            AnimatedVisibility(
                visible = lyricsFullScreenActive && showFullScreenExitPill,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp),
                enter = fadeIn(tween(180, easing = InfinityMotion.EasePhysical)) +
                    slideInVertically(tween(220, easing = InfinityMotion.EasePhysical)) { -it / 2 } +
                    scaleIn(initialScale = 0.92f, animationSpec = InfinityMotion.tapSpring()),
                exit = fadeOut(tween(180, easing = InfinityMotion.EaseExit)) +
                    slideOutVertically(tween(180, easing = InfinityMotion.EaseExit)) { -it / 2 },
            ) {
                val exitPillSrc = remember { MutableInteractionSource() }
                val exitHdr = LocalOxytocinHdrConfig.current
                val exitTint = if (exitHdr.uiHdrActive) {
                    Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, exitHdr)
                } else Color.White
                InfinitySurface(
                    variant = InfinitySurfaceVariant.PILL,
                    shape = CircleShape,
                    customTint = animatedChromeTint.copy(alpha = 0.56f),
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .oxytocinPillPhysics(
                            interactionSource = exitPillSrc,
                            shape = CircleShape,
                            pressedScale = 0.94f,
                        )
                        .clickable(interactionSource = exitPillSrc, indication = null) {
                            performInfinityHaptic(view, InfinityHapticKind.TICK)
                            isLyricsFullScreen = false
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbolIcon("fullscreen_exit"),
                            contentDescription = "Exit full screen",
                            tint = exitTint,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Exit full screen",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = exitTint,
                        )
                    }
                }
            }

            OxytocinSpatialStageSheet(
                qualityInfo = currentPlaybackQuality,
                visible = playerOpen && showSpatialStageSheet,
                isPlaying = isPlaying,
                hazeState = playerHazeState,
                chromeTint = animatedChromeTint,
                onDismiss = { showSpatialStageSheet = false },
            )
        }
    }


    if (showPlaybackQualitySheet && song != null) {
        PlaybackQualityBottomSheet(
            song = song,
            playbackQuality = currentPlaybackQuality,
            onDismissRequest = { showPlaybackQualitySheet = false },
            onViewSongInfo = {
                showPlaybackQualitySheet = false
                onSongInfoClick()
            },
            onRouteAudio = {
                showPlaybackQualitySheet = false
                showAudioRoutingDialog = true
            },
        )
    }

    if (showAudioRoutingDialog) {
        AudioRoutingDialog(
            onDismiss = { showAudioRoutingDialog = false },
            appSettings = appSettings,
            context = context,
            haptic = haptic,
        )
    }
}

@Composable
private fun InfinityCapsuleSeekBar(
    progress: Float,
    enabled: Boolean,
    frostedTrackTint: Color?,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val view = LocalView.current
    var isDragging by remember { mutableStateOf(false) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val height by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 8.dp,
        animationSpec = InfinityMotion.tapSpring(),
        label = "capsule_seek_h",
    )
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val next = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                    onScrub(next)
                    onScrubFinished()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        performInfinityHaptic(view, InfinityHapticKind.GESTURE_START)
                        onScrub((offset.x / barWidthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = {
                        isDragging = false
                        onScrubFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        onScrubFinished()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onScrub((change.position.x / barWidthPx).coerceIn(0f, 1f))
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .then(
                    if (frostedTrackTint != null) {
                        val haze = LocalInfinityHazeState.current
                        val liveBlur = LocalInfinityBlurEnabled.current && haze != null
                        Modifier.infinitySurfaceModifier(
                            variant = InfinitySurfaceVariant.LENS,
                            shape = CircleShape,
                            hazeState = haze,
                            customTint = frostedTrackTint.copy(alpha = if (liveBlur) 0.82f else 1f),
                        )
                    } else {
                        Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.22f))
                    },
                ),
        ) {
            val hdr = LocalOxytocinHdrConfig.current
            val scrubberFill = if (hdr.uiHdrActive) {
                Color.White.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
            } else {
                Color.White
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(CircleShape)
                    .background(scrubberFill),
            )
        }
    }
}

@Composable
private fun PlaybackModeButton(
    active: Boolean,
    label: String,
    icon: MaterialSymbolIcon,
    onClick: () -> Unit,
) {
    val hdr = LocalOxytocinHdrConfig.current
    val activeTint = if (hdr.uiHdrActive) {
        Color.White.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
    } else Color.White
    val inactiveTint = Color.White.copy(alpha = 0.65f).convert(activeTint.colorSpace)
    val tint by chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState(
        targetValue = if (active) activeTint else inactiveTint,
        animationSpec = InfinityMotion.fastTween(),
        label = "playback_mode_tint",
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.10f else 1f,
        animationSpec = InfinityMotion.pressSpring(),
        label = "playback_mode_scale",
    )
    OxytocinGlassCircle(
        size = 44.dp,
        modifier = Modifier.semantics {
            selected = active
        },
        fillColor = Color.White.copy(alpha = if (active) 0.24f else 0f),
        onClick = onClick,
    ) {
        val modeReducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(tween(140, easing = InfinityMotion.EasePhysical)) +
                    scaleIn(initialScale = 0.65f, animationSpec = InfinityMotion.tapSpring())) togetherWith
                    (fadeOut(tween(100, easing = InfinityMotion.EaseExit)) +
                        scaleOut(targetScale = 0.65f, animationSpec = tween(120, easing = InfinityMotion.EaseExit)))
            },
            label = "playback_mode_icon",
        ) { currentIcon ->
            val iconBlur by transition.animateFloat(
                transitionSpec = { tween(160, easing = InfinityMotion.EasePhysical) },
                label = "playback_mode_icon_blur",
            ) { state ->
                if (state == EnterExitState.Visible) 0f else 1f
            }
            Icon(
                imageVector = currentIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    val b = if (!modeReducedMotion && transition.currentState != transition.targetState) {
                        iconBlur * 4.dp.toPx()
                    } else 0f
                    renderEffect = if (b > 0.25f) {
                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                            .isotropicDecal(b)
                    } else null
                },
            )
        }
    }
}

@Composable
private fun OxytocinGlassCircle(
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.White.copy(alpha = 0.14f),
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    useLiveBlur: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val hdr = LocalOxytocinHdrConfig.current
    val bg by if (hdr.uiHdrActive) {
        animateHdrColorAsState(fillColor, InfinityMotion.fastTween(), label = "oxy_glass_btn_bg")
    } else {
        animateColorAsState(fillColor, InfinityMotion.fastTween(), label = "oxy_glass_btn_bg")
    }
    if (useLiveBlur) {
        InfinitySurface(
            variant = InfinitySurfaceVariant.PILL,
            shape = CircleShape,
            customTint = bg,
            borderWidth = 0.dp,
            modifier = modifier
                .size(size)
                .oxytocinPillPhysics(interactionSource = src, shape = CircleShape, pressedScale = 0.89f)
                .clickable(interactionSource = src, indication = null) {
                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                    onClick()
                },
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                content()
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .oxytocinPillPhysics(interactionSource = src, shape = CircleShape, pressedScale = 0.89f)
                .clip(CircleShape)
                .background(bg, CircleShape)
                .clickable(interactionSource = src, indication = null) {
                    performInfinityHaptic(view, InfinityHapticKind.TICK)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun OxytocinMenuTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    iconContent: @Composable (Color) -> Unit,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val src = remember { MutableInteractionSource() }
    val tileShape = RoundedCornerShape(22.dp)
    val tint = if (active) {
        if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.accent
    } else Color.White
    val labelColor = if (active && hdr.uiHdrActive) {
        Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else if (active) Color.White else Color.White.copy(alpha = 0.90f)
    Column(
        modifier = modifier
            .oxytocinPillPhysics(
                interactionSource = src,
                shape = tileShape,
                pressedScale = 0.93f,
                glowColor = if (active) palette.accent else null,
                consumeDrag = !LocalOxytocinPopupMenu.current,
            )
            .clip(tileShape)
            .background(
                if (active) palette.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.095f),
                tileShape,
            )
            .oxytocinGlassSheen(shape = tileShape, subtle = true)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            iconContent(tint)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: MaterialSymbolIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val src = remember { MutableInteractionSource() }
    val tileShape = RoundedCornerShape(22.dp)
    val iconTint = if (active) {
        if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.accent
    } else Color.White
    val labelColor = if (active && hdr.uiHdrActive) {
        Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else if (active) Color.White else Color.White.copy(alpha = 0.90f)
    Column(
        modifier = modifier
            .oxytocinPillPhysics(
                interactionSource = src,
                shape = tileShape,
                pressedScale = 0.93f,
                glowColor = if (active) palette.accent else null,
                consumeDrag = !LocalOxytocinPopupMenu.current,
            )
            .clip(tileShape)
            .background(
                if (active) palette.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.095f),
                tileShape,
            )
            .oxytocinGlassSheen(shape = tileShape, subtle = true)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        InfinityIconBadge(
            icon = icon,
            size = 32.dp,
            iconSize = 19.dp,
            tint = iconTint,
            containerColor = Color.Transparent,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerSeekBarSection(
    progress: () -> Float,
    totalTimeMs: Long,
    currentTimeStr: String,
    totalTimeStr: String,
    frostedTrackTint: Color?,
    onSeek: (Float) -> Unit,
    onTotalTimeClick: () -> Unit,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    val hdr = LocalOxytocinHdrConfig.current
    val timerColor = Color.White.copy(alpha = 0.78f).toPlayerSupportingText(hdr)
    val liveProgress = progress().coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        InfinityCapsuleSeekBar(
            progress = if (isScrubbing) scrubProgress else liveProgress,
            enabled = totalTimeMs > 0L,
            frostedTrackTint = frostedTrackTint,
            onScrub = { next ->
                isScrubbing = true
                scrubProgress = next
            },
            onScrubFinished = {
                onSeek(scrubProgress)
                isScrubbing = false
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = currentTimeStr,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Medium,
                ),
                color = timerColor,
            )
            Text(
                text = totalTimeStr,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Medium,
                ),
                color = timerColor,
                modifier = Modifier.clickable(onClick = onTotalTimeClick),
            )
        }
    }
}

@Composable
private fun PlayerInlineLyricsPeek(
    parsedLyrics: OxytocinParsedLyrics,
    isLoadingLyrics: Boolean,
    lyricFrame: State<OxytocinLyricFrame>,
    songId: String?,
    playbackClock: OxytocinPlaybackClock,
    onDismiss: () -> Unit,
) {
    val lines = parsedLyrics.lines
    val frame by lyricFrame
    val dismissPeek by rememberUpdatedState(onDismiss)
    val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
    LookaheadScope {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .pointerInput(Unit) {
                    var distance = 0f
                    detectVerticalDragGestures(
                        onDragStart = { distance = 0f },
                        onDragEnd = { if (distance > 16.dp.toPx()) dismissPeek() },
                        onVerticalDrag = { change, drag ->
                            change.consume()
                            distance += drag
                        },
                    )
                }
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (lines.isEmpty()) {
                if (isLoadingLyrics) {
                    chromahub.rhythm.app.shared.presentation.components.lyrics.OxytocinLyricsLoadingDots()
                } else {
                    Text(
                        text = "Tap to add or load lyrics",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
            } else {
                val center = if (parsedLyrics.unsynced) 0
                    else (frame.primary ?: frame.current).coerceIn(0, lines.lastIndex)
                val interlude = frame.interlude
                val visibleLines = if (interlude != null) {
                    listOfNotNull((interlude.afterIndex + 1).takeIf { it in lines.indices })
                } else {
                    (listOf(center) + frame.active + (center - 1..center + 1))
                        .distinct().filter { it in lines.indices }.take(3).sorted()
                }
                if (interlude != null) {
                    OxytocinInterludeDots(
                        startMs = interlude.startMs,
                        endMs = interlude.endMs,
                        positionProvider = playbackClock,
                        alignment = LyricsAlignment.CENTER,
                        horizontalPadding = 0.dp,
                    )
                }
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    for (index in visibleLines) {
                        key(songId, index) {
                            val look = frame.look(index, parsedLyrics.unsynced)
                            OxytocinLyricsGlowLine(
                                entry = lines[index],
                                state = look.state,
                                blurStage = look.blurStage,
                                positionProvider = playbackClock,
                                onClick = null,
                                compact = true,
                                showTranslation = false,
                                showRomanization = false,
                                alignment = LyricsAlignment.CENTER,
                                modifier = if (reducedMotion) Modifier else Modifier.animateBounds(
                                    lookaheadScope = this@LookaheadScope,
                                    boundsTransform = { _, _ -> tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing) },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

}

private enum class BottomPillMode { BACK_TO_PLAYER, OPEN_FULL_LYRICS, LYRICS_TICKER, QUEUE_FALLBACK }

@Composable
private fun PlayerBottomLyricsPill(
    lyricsVisible: Boolean,
    showLyrics: Boolean,
    showInlineLyricsPeek: Boolean,
    parsedLyrics: OxytocinParsedLyrics,
    lyricFrame: State<OxytocinLyricFrame>,
    timeline: OxytocinLyricsTimeline,
    isLoadingLyrics: Boolean,
    isPlaying: Boolean,
    queuePosition: Int,
    queueTotal: Int,
    playbackClock: OxytocinPlaybackClock,
    animatedChromeTint: Color,
    onShowInlinePeek: () -> Unit,
    onHideInlinePeek: () -> Unit,
    onQueueClick: () -> Unit,
    onToggleLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var handleDragAccum by remember { mutableFloatStateOf(0f) }
    val hdr = LocalOxytocinHdrConfig.current
    val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
    val emphasisTint = if (hdr.uiHdrActive) {
        Color.White.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else Color.White

    val pillMode = when {
        lyricsVisible -> BottomPillMode.BACK_TO_PLAYER
        showLyrics && showInlineLyricsPeek -> BottomPillMode.OPEN_FULL_LYRICS
        showLyrics -> BottomPillMode.LYRICS_TICKER
        else -> BottomPillMode.QUEUE_FALLBACK
    }
    val lyricsPillSrc = remember { MutableInteractionSource() }

    val splitTransition = updateTransition(pillMode == BottomPillMode.OPEN_FULL_LYRICS, label = "lyrics_pill_split")
    val separation = splitTransition.animateFloat(
        transitionSpec = { if (reducedMotion) snap() else InfinityMotion.dialogSpring() },
        label = "lyrics_pill_separation",
    ) { if (it) 1f else 0f }
    val applySplitBlur: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
        val split = separation.value.coerceIn(0f, 1f)
        val blurX = if (reducedMotion) 0f else (4f * split * (1f - split)) * 3.5.dp.toPx()
        renderEffect = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
            .directional(blurX, 0f, decal = true)
    }
    val chromeTint = animatedChromeTint.copy(alpha = 0.44f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 14.dp)
            .height(48.dp),
    ) {
        val closeWidth = maxWidth * 0.32f
        Row(
            modifier = Modifier.fillMaxSize()
                .pointerInput(pillMode) {
                    if (pillMode == BottomPillMode.QUEUE_FALLBACK) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = { handleDragAccum = 0f },
                        onDragEnd = {
                            when (pillMode) {
                                BottomPillMode.BACK_TO_PLAYER -> {
                                    if (handleDragAccum > 36f) onToggleLyrics()
                                }
                                BottomPillMode.OPEN_FULL_LYRICS -> {
                                    if (handleDragAccum > 36f) onHideInlinePeek()
                                }
                                BottomPillMode.LYRICS_TICKER -> {
                                    if (handleDragAccum < -36f) onShowInlinePeek()
                                    else if (handleDragAccum > 36f) onHideInlinePeek()
                                }
                                BottomPillMode.QUEUE_FALLBACK -> Unit
                            }
                            handleDragAccum = 0f
                        },
                        onDragCancel = { handleDragAccum = 0f },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            handleDragAccum += amount
                        },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinitySurface(
                variant = InfinitySurfaceVariant.PILL,
                shape = CircleShape,
                customTint = chromeTint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { applySplitBlur() }
                    .oxytocinPillPhysics(
                        interactionSource = lyricsPillSrc,
                        shape = CircleShape,
                        pressedScale = 0.96f,
                        consumeDrag = false,
                    )
                    .clickable(
                        interactionSource = lyricsPillSrc,
                        indication = null,
                    ) {
                        when (pillMode) {
                            BottomPillMode.BACK_TO_PLAYER -> onToggleLyrics()
                            BottomPillMode.LYRICS_TICKER, BottomPillMode.OPEN_FULL_LYRICS -> onToggleLyrics()
                            BottomPillMode.QUEUE_FALLBACK -> onQueueClick()
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = pillMode,
                    transitionSpec = {
                        if (targetState == BottomPillMode.OPEN_FULL_LYRICS || initialState == BottomPillMode.OPEN_FULL_LYRICS) {
                            if (reducedMotion) {
                                return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
                            }
                            val direction = if (targetState == BottomPillMode.OPEN_FULL_LYRICS) 1 else -1
                            return@AnimatedContent slideInVertically(tween(180, delayMillis = 95, easing = InfinityMotion.EasePhysical)) {
                                it * direction
                            } togetherWith slideOutVertically(tween(95, easing = InfinityMotion.EaseExit)) {
                                -it * direction
                            }
                        }
                        val up = targetState == BottomPillMode.BACK_TO_PLAYER
                        (fadeIn(tween(190, delayMillis = 50, easing = InfinityMotion.EasePhysical)) +
                            slideInVertically(tween(220, delayMillis = 40, easing = InfinityMotion.EasePhysical)) {
                                if (up) it / 2 else -it / 2
                            }) togetherWith
                            (fadeOut(tween(110, easing = InfinityMotion.EaseExit)) +
                                slideOutVertically(tween(130, easing = InfinityMotion.EaseExit)) {
                                    if (up) -it / 2 else it / 2
                                })
                    },
                    label = "player_bottom_pill_mode",
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                ) { mode ->
                    val modeBlur by transition.animateFloat(
                        transitionSpec = { tween(180, easing = InfinityMotion.EasePhysical) },
                        label = "player_bottom_pill_blur",
                    ) { state ->
                        if (state == EnterExitState.Visible) 0f else 1f
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                                    modeBlur * 3.dp.toPx()
                                } else 0f
                                renderEffect = if (b > 0.25f) {
                                    chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                        .directional(0f, b, decal = true)
                                } else null
                            }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (mode) {
                            BottomPillMode.BACK_TO_PLAYER -> {
                                Icon(
                                    imageVector = MaterialSymbolIcon("album", filled = true),
                                    contentDescription = null,
                                    tint = emphasisTint.copy(alpha = 0.90f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Back to player",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = emphasisTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = MaterialSymbolIcon("expand_more"),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.68f).toPlayerSupportingText(hdr),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            BottomPillMode.OPEN_FULL_LYRICS -> {
                                OxytocinIcons.Lyrics(modifier = Modifier.size(18.dp), tint = emphasisTint)
                                Text(
                                    text = stringResource(R.string.player_open_full_lyrics),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = emphasisTint,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = MaterialSymbolIcon("expand_less"),
                                    contentDescription = null,
                                    tint = emphasisTint.copy(alpha = 0.68f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            BottomPillMode.LYRICS_TICKER -> {
                                OxytocinIcons.Lyrics(
                                    modifier = Modifier.size(18.dp),
                                    tint = if (parsedLyrics.lines.isNotEmpty()) emphasisTint else Color.White.copy(alpha = 0.72f).toPlayerSupportingText(hdr),
                                )
                                OxytocinMiniLyricsTicker(
                                    parsedLyrics = parsedLyrics,
                                    lyricFrame = lyricFrame,
                                    timeline = timeline,
                                    isLoadingLyrics = isLoadingLyrics,
                                    isPlaying = isPlaying,
                                    positionProvider = playbackClock,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = MaterialSymbolIcon("expand_less"),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.62f).toPlayerSupportingText(hdr),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            BottomPillMode.QUEUE_FALLBACK -> {
                                Icon(
                                    imageVector = RhythmIcons.Queue,
                                    contentDescription = null,
                                    tint = emphasisTint.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp),
                                )
                                OxytocinBlurAnimatedText(
                                    text = if (queueTotal > 0) "Up Next · ${queuePosition.coerceIn(1, queueTotal)} of $queueTotal" else "Up Next",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = emphasisTint,
                                    maxLines = 1,
                                    textAlign = TextAlign.Start,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = MaterialSymbolIcon("expand_less"),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.62f).toPlayerSupportingText(hdr),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            splitTransition.AnimatedVisibility(
                visible = { it },
                enter = if (reducedMotion) EnterTransition.None else expandHorizontally(
                    animationSpec = InfinityMotion.dialogSpring(),
                    expandFrom = Alignment.Start,
                ),
                exit = if (reducedMotion) ExitTransition.None else shrinkHorizontally(
                    animationSpec = InfinityMotion.dialogSpring(),
                    shrinkTowards = Alignment.Start,
                ),
            ) {
                val closeInteraction = remember { MutableInteractionSource() }
                InfinitySurface(
                    variant = InfinitySurfaceVariant.PILL,
                    shape = CircleShape,
                    customTint = chromeTint,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .width(closeWidth)
                        .fillMaxHeight()
                        .graphicsLayer { applySplitBlur() }
                        .oxytocinPillPhysics(
                            interactionSource = closeInteraction,
                            shape = CircleShape,
                            pressedScale = 0.96f,
                            consumeDrag = false,
                        )
                        .clickable(interactionSource = closeInteraction, indication = null, onClick = onHideInlinePeek),
                ) {
                    Text(
                        text = stringResource(R.string.ui_close),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = emphasisTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
