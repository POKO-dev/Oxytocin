/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.MiniPlayerTitleMode
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityIconPill
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.forPlayerRendering
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.toPlayerSupportingText
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTextureTarget
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinIcons
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.windowScreenHeightDp
import chromahub.rhythm.app.util.windowScreenWidthDp
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Infinity UI translucent floating mini player bar:
 * - Frosted BAR surface backed by live Haze source blur + hairline border + specular top highlight.
 * - Tactile press compression, directional track transition, hairline bottom progress scrubber.
 * - Preserves horizontal swipe-to-skip and vertical expand/dismiss gestures.
 */
@Composable
fun InfinityMiniPlayer(
    song: Song?,
    isPlaying: Boolean,
    progress: () -> Float,
    onPlayPause: () -> Unit,
    onPlayerClick: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipPrevious: () -> Unit = {},
    onDismiss: () -> Unit = {},
    isMediaLoading: Boolean = false,
    verticalDragEnabled: Boolean = true,
    isVisible: Boolean = true,
    onCapsuleBoundsInRoot: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    onArtworkBoundsInRoot: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    artworkAlphaProvider: (() -> Float)? = null,
    chromeRevealProvider: (() -> Float)? = null,
    shellAlphaProvider: (() -> Float)? = null,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val appSettings = remember { AppSettings.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val palette = InfinityTokens.palette()
    val windowHdr = LocalOxytocinHdrConfig.current
    val hdr = remember(windowHdr) { windowHdr.forPlayerRendering() }

    val miniPlayerSwipeGestures by appSettings.miniPlayerSwipeGestures.collectAsState()
    val miniPlayerSwipeTracks by appSettings.miniPlayerSwipeTracks.collectAsState()
    val miniPlayerSwipeDismiss by appSettings.miniPlayerSwipeDismiss.collectAsState()
    val miniPlayerCornerRadius by appSettings.miniPlayerCornerRadius.collectAsState()
    val miniPlayerShowArtwork by appSettings.miniPlayerShowArtwork.collectAsState()
    val miniPlayerGlowEnabled by appSettings.miniPlayerGlow.collectAsState()
    val titleMode by appSettings.miniPlayerTitleMode.collectAsState()

    val isTablet = windowScreenWidthDp() >= 600
    val alwaysShowTabletLayout by appSettings.miniPlayerAlwaysShowTablet.collectAsState()
    val isLandscapeTablet = isTablet && windowScreenWidthDp() > windowScreenHeightDp()
    val useTabletLayout = isTablet || (alwaysShowTabletLayout && !isTablet)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) InfinityMotion.PRESS_SCALE else 1f,
        animationSpec = InfinityMotion.pressSpring(),
        label = "infMiniPlayerPressScale",
    )

    val screenWidthPx = with(density) { windowScreenWidthDp().dp.toPx() }
    val carouselOffsetX = remember { Animatable(0f) }
    val carouselOffsetY = remember { Animatable(0f) }
    val swipeVelocityTracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    var liveDragVelocityX by remember { mutableFloatStateOf(0f) }
    var dragTick by remember { mutableIntStateOf(0) }
    val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
    var isCarouselFlinging by remember { mutableStateOf(false) }
    var isDismissingPlayer by remember { mutableStateOf(false) }
    var isUserInteracting by remember { mutableStateOf(false) }
    LaunchedEffect(isUserInteracting, dragTick) {
        if (isUserInteracting) {
            delay(64L)
            liveDragVelocityX = 0f
        }
    }

    val swipeHorizontalThreshold = with(density) { 75.dp.toPx() }
    val swipeUpThreshold = with(density) { 70.dp.toPx() }
    val swipeDownThreshold = with(density) { 75.dp.toPx() }

    val autoBounceScale = remember { Animatable(1f) }
    var previousSongId by remember { mutableStateOf(song?.id) }
    var trackDirection by remember { mutableStateOf(TrackChangeDirection.NONE) }

    LaunchedEffect(Unit) {
        if (song != null) {
            autoBounceScale.snapTo(0.965f)
            autoBounceScale.animateTo(1f, animationSpec = InfinityMotion.sheetSpring())
        }
    }

    LaunchedEffect(song?.id) {
        if (song != null && previousSongId != null && song.id != previousSongId) {
            if (!isUserInteracting && !isCarouselFlinging) {
                if (trackDirection == TrackChangeDirection.NONE) {
                    trackDirection = TrackChangeDirection.FORWARD
                }
                coroutineScope.launch {
                    autoBounceScale.animateTo(1.016f, animationSpec = InfinityMotion.tapSpring())
                    autoBounceScale.animateTo(1f, animationSpec = InfinityMotion.settleSpring())
                }
                delay(320)
                trackDirection = TrackChangeDirection.NONE
            }
        }
        previousSongId = song?.id
    }

    val canSwipeTracks = miniPlayerSwipeGestures && miniPlayerSwipeTracks
    val canSwipeVertical = miniPlayerSwipeGestures && miniPlayerSwipeDismiss && verticalDragEnabled

    fun handleSkipNext() {
        trackDirection = TrackChangeDirection.FORWARD
        onSkipNext()
    }

    fun handleSkipPrevious() {
        trackDirection = TrackChangeDirection.BACKWARD
        onSkipPrevious()
    }

    fun handleDismiss() {
        coroutineScope.launch {
            if (isPlaying) onPlayPause()
            delay(180)
            onDismiss()
            isDismissingPlayer = false
            carouselOffsetY.snapTo(0f)
            carouselOffsetX.snapTo(0f)
            isUserInteracting = false
        }
    }

    var lastHapticOffset by remember { mutableFloatStateOf(0f) }
    var lastHapticOffsetX by remember { mutableFloatStateOf(0f) }

    val rubberX = (carouselOffsetX.value * 0.16f).coerceIn(
        -18f * density.density,
        18f * density.density,
    )
    val innerTrackShiftX = (carouselOffsetX.value * 0.28f).coerceIn(
        -32f * density.density,
        32f * density.density,
    )
    val cardAlpha = when {
        isDismissingPlayer -> 0f
        carouselOffsetY.value > 0 -> (1f - (carouselOffsetY.value / 250f)).coerceIn(0f, 1f)
        else -> 1f
    }

    val cardModifier = (if (useTabletLayout) {
        if (isLandscapeTablet) {
            Modifier
                .width(388.dp)
                .height(84.dp)
                .padding(end = 24.dp, bottom = 8.dp)
        } else {
            Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(0.92f)
                .height(84.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
        }
    } else {
        Modifier
            .widthIn(max = 356.dp)
            .fillMaxWidth()
            .height(InfinityTokens.MiniPlayerHeight)
            .padding(horizontal = InfinityTokens.BottomDockPaddingHorizontal)
    })
        .scale(pressScale * autoBounceScale.value)
        .graphicsLayer {
            translationX = rubberX
            translationY = when {
                isDismissingPlayer -> 500f
                carouselOffsetY.value > 0 -> carouselOffsetY.value.coerceAtMost(250f)
                else -> 0f
            }
            alpha = cardAlpha
        }
        .pointerInput(canSwipeTracks, canSwipeVertical) {
            if (canSwipeTracks && canSwipeVertical) {
                detectDragGestures(
                    onDragStart = {
                        isUserInteracting = true
                        swipeVelocityTracker.resetTracking()
                        liveDragVelocityX = 0f
                        lastHapticOffset = 0f
                        lastHapticOffsetX = 0f
                        HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                    },
                    onDragEnd = {
                        val vx = swipeVelocityTracker.calculateVelocity().x
                        liveDragVelocityX = 0f
                        val absX = abs(carouselOffsetX.value)
                        val absY = abs(carouselOffsetY.value)
                        if (absX > absY) {
                            when {
                                carouselOffsetX.value < -swipeHorizontalThreshold -> {
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                    isCarouselFlinging = true
                                    handleSkipNext()
                                    coroutineScope.launch {
                                        carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                        isCarouselFlinging = false
                                        isUserInteracting = false
                                    }
                                }
                                carouselOffsetX.value > swipeHorizontalThreshold -> {
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                    isCarouselFlinging = true
                                    handleSkipPrevious()
                                    coroutineScope.launch {
                                        carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                        isCarouselFlinging = false
                                        isUserInteracting = false
                                    }
                                }
                                else -> coroutineScope.launch {
                                    carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                    isUserInteracting = false
                                }
                            }
                            coroutineScope.launch { carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring()) }
                        } else {
                            when {
                                carouselOffsetY.value < -swipeUpThreshold -> {
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                    onPlayerClick()
                                    coroutineScope.launch {
                                        carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                                        carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring())
                                        isUserInteracting = false
                                    }
                                }
                                carouselOffsetY.value > swipeDownThreshold -> {
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                    isDismissingPlayer = true
                                    coroutineScope.launch {
                                        carouselOffsetY.animateTo(500f, tween(150))
                                        handleDismiss()
                                    }
                                }
                                else -> coroutineScope.launch {
                                    carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                                    carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring())
                                    isUserInteracting = false
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        liveDragVelocityX = 0f
                        coroutineScope.launch {
                            carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring())
                            carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                            isUserInteracting = false
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nextX = carouselOffsetX.value + dragAmount.x
                        swipeVelocityTracker.addPosition(change.uptimeMillis, Offset(nextX, 0f))
                        liveDragVelocityX = swipeVelocityTracker.calculateVelocity().x
                        dragTick++
                        coroutineScope.launch {
                            carouselOffsetX.snapTo(nextX)
                            carouselOffsetY.snapTo(carouselOffsetY.value + dragAmount.y)
                            val absX = abs(carouselOffsetX.value)
                            val absY = abs(carouselOffsetY.value)
                            if (absX > absY && absX - abs(lastHapticOffsetX) > swipeHorizontalThreshold / 2) {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                                lastHapticOffsetX = carouselOffsetX.value
                            } else if (absY >= absX && absY - abs(lastHapticOffset) > swipeUpThreshold / 2) {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                                lastHapticOffset = carouselOffsetY.value
                            }
                        }
                    },
                )
            } else if (canSwipeTracks) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isUserInteracting = true
                        swipeVelocityTracker.resetTracking()
                        liveDragVelocityX = 0f
                        lastHapticOffsetX = 0f
                    },
                    onDragEnd = {
                        val vx = swipeVelocityTracker.calculateVelocity().x
                        liveDragVelocityX = 0f
                        when {
                            carouselOffsetX.value < -swipeHorizontalThreshold -> {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                isCarouselFlinging = true
                                handleSkipNext()
                                coroutineScope.launch {
                                    carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                    isCarouselFlinging = false
                                    isUserInteracting = false
                                }
                            }
                            carouselOffsetX.value > swipeHorizontalThreshold -> {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                isCarouselFlinging = true
                                handleSkipPrevious()
                                coroutineScope.launch {
                                    carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                    isCarouselFlinging = false
                                    isUserInteracting = false
                                }
                            }
                            else -> coroutineScope.launch {
                                carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring(), initialVelocity = vx * 0.28f)
                                isUserInteracting = false
                            }
                        }
                    },
                    onDragCancel = {
                        liveDragVelocityX = 0f
                        coroutineScope.launch {
                            carouselOffsetX.animateTo(0f, InfinityMotion.settleSpring())
                            isUserInteracting = false
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val nextX = carouselOffsetX.value + dragAmount
                        swipeVelocityTracker.addPosition(change.uptimeMillis, Offset(nextX, 0f))
                        liveDragVelocityX = swipeVelocityTracker.calculateVelocity().x
                        dragTick++
                        coroutineScope.launch {
                            carouselOffsetX.snapTo(nextX)
                        }
                    },
                )
            } else if (canSwipeVertical) {
                detectVerticalDragGestures(
                    onDragStart = { isUserInteracting = true },
                    onDragEnd = {
                        when {
                            carouselOffsetY.value < -swipeUpThreshold -> {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                onPlayerClick()
                                coroutineScope.launch {
                                    carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                                    isUserInteracting = false
                                }
                            }
                            carouselOffsetY.value > swipeDownThreshold -> {
                                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                isDismissingPlayer = true
                                coroutineScope.launch {
                                    carouselOffsetY.animateTo(500f, tween(150))
                                    handleDismiss()
                                }
                            }
                            else -> coroutineScope.launch {
                                carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                                isUserInteracting = false
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            carouselOffsetY.animateTo(0f, InfinityMotion.settleSpring())
                            isUserInteracting = false
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        coroutineScope.launch { carouselOffsetY.snapTo(carouselOffsetY.value + dragAmount) }
                    },
                )
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
        ) {
            if (!isDismissingPlayer && !isCarouselFlinging) {
                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                onPlayerClick()
            }
        }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (useTabletLayout) {
            if (isLandscapeTablet) Alignment.BottomEnd else Alignment.BottomCenter
        } else {
            Alignment.BottomCenter
        },
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        Box(
            modifier = cardModifier.onGloballyPositioned { coords ->
                onCapsuleBoundsInRoot?.invoke(coords.boundsInRoot())
            }
        ) {
            InfinitySurface(
                modifier = Modifier.fillMaxSize(),
                variant = InfinitySurfaceVariant.BAR,
                shape = cardShape,
                borderWidth = 0.dp,
                textureTarget = InfinityTextureTarget.BOTTOM_BAR,
            ) {
                OxytocinMiniPlayerGlow(
                    artwork = song?.artworkUri,
                    isPlaying = isPlaying,
                    visible = isVisible,
                    trackId = song?.id,
                    trackUri = song?.uri,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape),
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                clip = false
                                translationX = innerTrackShiftX
                                val vx = if (isUserInteracting) liveDragVelocityX else if (carouselOffsetX.isRunning) carouselOffsetX.velocity else 0f
                                val (blurX, _) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                                    .computeDirectionalBlurPx(
                                        velocityXPxPerSec = vx * 0.45f,
                                        velocityYPxPerSec = 0f,
                                        density = this.density,
                                        maxBlurDp = 2.2f,
                                        reducedMotion = reducedMotion,
                                    )
                                renderEffect = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                    .directional(blurX, 0f, decal = true)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (miniPlayerShowArtwork) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .onGloballyPositioned { coords ->
                                        onArtworkBoundsInRoot?.invoke(coords.boundsInRoot())
                                    }
                                    .graphicsLayer {
                                        alpha = artworkAlphaProvider?.invoke()?.coerceIn(0f, 1f) ?: 1f
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                MiniPlayerArtwork(
                                    song = song,
                                    direction = trackDirection,
                                    isExpressive = true,
                                    cornerRadius = 18,
                                    size = InfinityTokens.MiniPlayerArtSize,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    val reveal = chromeRevealProvider?.invoke()?.coerceIn(0f, 1f) ?: 1f
                                    alpha = reveal
                                    translationY = (1f - reveal) * -10.dp.toPx()
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                    val blurPx = if (!reducedMotion && reveal in 0.04f..0.96f) {
                                        (1f - reveal) * 2.4f * this.density
                                    } else 0f
                                    renderEffect = if (blurPx > 0.25f) {
                                        chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                                            .directional(0f, blurPx, decal = true)
                                    } else null
                                }
                                .then(
                                    if (titleMode == MiniPlayerTitleMode.DEFAULT) {
                                        Modifier.drawWithContent {
                                            drawContent()
                                            val fadePx = 10.dp.toPx()
                                            val w = size.width.coerceAtLeast(1f)
                                            val rightFrac = (1f - fadePx / w).coerceIn(0.8f, 1f)
                                            drawRect(
                                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                    0f to androidx.compose.ui.graphics.Color.Black,
                                                    rightFrac to androidx.compose.ui.graphics.Color.Black,
                                                    1f to androidx.compose.ui.graphics.Color.Transparent,
                                                ),
                                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                                            )
                                        }
                                    } else Modifier
                                )
                                .padding(end = 4.dp),
                        ) {
                            val artistSubtitleColor = palette.foreground.copy(
                                alpha = when {
                                    miniPlayerGlowEnabled && palette.isDark -> 0.84f
                                    miniPlayerGlowEnabled -> 0.76f
                                    palette.isDark -> 0.74f
                                    else -> 0.72f
                                }
                            )
                            MiniPlayerContent(
                                song = song,
                                direction = trackDirection,
                                isExpressive = true,
                                titleFontSize = if (useTabletLayout) 13 else 14,
                                artistFontSize = if (useTabletLayout) 11 else 12,
                                textColor = palette.foreground.toPlayerSupportingText(hdr),
                                subtextColor = artistSubtitleColor.toPlayerSupportingText(hdr),
                                titleMode = titleMode,
                                allowTitleScroll = isVisible,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Softly-rounded Oxytocin transport glyphs
                    val skipTint = if (hdr.uiHdrActive) {
                        palette.foreground.copy(alpha = 0.86f).toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                    } else {
                        palette.foreground.copy(alpha = 0.86f)
                    }
                    val playTint = if (hdr.uiHdrActive) {
                        palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
                    } else {
                        palette.foreground
                    }
                    Row(
                        modifier = Modifier.graphicsLayer {
                            val reveal = chromeRevealProvider?.invoke()?.coerceIn(0f, 1f) ?: 1f
                            alpha = reveal
                            translationY = (1f - reveal) * -10.dp.toPx()
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val prevSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .oxytocinPillPhysics(interactionSource = prevSrc, shape = CircleShape, pressedScale = 0.86f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = prevSrc,
                                    indication = null,
                                ) {
                                    isUserInteracting = true
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                                    handleSkipPrevious()
                                    isUserInteracting = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            OxytocinIcons.SkipPrevious(
                                tint = skipTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        val playSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .oxytocinPillPhysics(interactionSource = playSrc, shape = CircleShape, pressedScale = 0.86f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = playSrc,
                                    indication = null,
                                ) {
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                                    onPlayPause()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            OxytocinIcons.PlayPauseMorph(
                                isPlaying = isPlaying,
                                tint = playTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        val nextSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .oxytocinPillPhysics(interactionSource = nextSrc, shape = CircleShape, pressedScale = 0.86f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = nextSrc,
                                    indication = null,
                                ) {
                                    isUserInteracting = true
                                    HapticUtils.performHapticFeedback(context, haptic, HapticType.LIGHT)
                                    handleSkipNext()
                                    isUserInteracting = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            OxytocinIcons.SkipNext(
                                tint = skipTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                }
            }
        }
    }
}
