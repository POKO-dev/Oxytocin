/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Interactive 3D listening room and drum kit driven by decoded audio.
 */

package chromahub.rhythm.app.shared.presentation.components.player

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinQuickActionsGlass
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import dev.chrisbanes.haze.HazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import chromahub.rhythm.app.infrastructure.audio.ListenerPovConfig
import chromahub.rhythm.app.infrastructure.audio.OxytocinAudioTelemetry
import chromahub.rhythm.app.shared.data.model.PlaybackQualityInfo
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityHapticKind
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySwitch
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinAudioQualityBadge
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinBlurAnimatedText
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinIcons
import chromahub.rhythm.app.shared.presentation.infinity.isDolbyAtmosOrSpatial
import chromahub.rhythm.app.shared.presentation.infinity.performInfinityHaptic
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val STUDIO_BG_COLOR = Color(0xFF0B0C11)

@Composable
fun OxytocinSpatialStageSheet(
    qualityInfo: PlaybackQualityInfo?,
    visible: Boolean,
    isPlaying: Boolean,
    hazeState: HazeState,
    chromeTint: Color,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    val dragOffset = remember { Animatable(0f) }
    val sheetScope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val basePalette = InfinityTokens.palette()
    val palette = if (!basePalette.isDark && chromeTint.luminance() < 0.38f) {
        basePalette.copy(
            foreground = Color.White,
            mutedForeground = Color.White.copy(alpha = 0.74f),
        )
    } else {
        basePalette
    }
    val telemetry by OxytocinAudioTelemetry.state.collectAsState()
    val pov by OxytocinAudioTelemetry.listenerPov.collectAsState()
    val isSpatialTrack = qualityInfo?.isDolbyAtmosOrSpatial() == true || telemetry.isMultichannel

    // Signal, Stage and Drums.
    var modeIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible) {
        if (!visible) dragOffset.snapTo(0f)
    }
    var camYaw by rememberSaveable { mutableFloatStateOf(-0.34f) }
    var camPitch by rememberSaveable { mutableFloatStateOf(0.46f) }
    var draggingListener by remember { mutableStateOf(false) }
    var hudProjection by remember { mutableStateOf(StageHudProjection()) }
    val glMode = if (modeIndex == 2) 1 else 0

    val modeTitle = when (modeIndex) {
        0 -> "Signal Path"
        1 -> if (isSpatialTrack) "3D Spatial Room" else "3D Soundstage"
        else -> "Live Drum Kit"
    }
    val modeSubtitle = when (modeIndex) {
        0 -> qualityInfo?.outputDeviceName?.takeIf { it.isNotBlank() } ?: "End-to-end audio pipeline & output"
        1 -> "Drag the room to look around or move the listener."
        else -> "The kit reacts to hits in the music. Drag to look around."
    }

    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.90f
    val tabViewportHeight = (maxSheetHeight - 196.dp).coerceIn(320.dp, 500.dp)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(InfinityMotion.baseTween()),
            exit = fadeOut(InfinityMotion.fastTween()),
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.44f)).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            )
        }
        val reducedMotion = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion.current
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                .graphicsLayer {
                    val vy = if (dragOffset.isRunning) dragOffset.velocity else 0f
                    val (_, blurY) = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
                        .computeDirectionalBlurPx(
                            velocityXPxPerSec = 0f,
                            velocityYPxPerSec = vy,
                            density = this.density,
                            maxBlurDp = 2.2f,
                            reducedMotion = reducedMotion,
                        )
                    renderEffect = chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
                        .directional(0f, blurY, android.graphics.Shader.TileMode.CLAMP)
                },
            enter = slideInVertically(InfinityMotion.sheetSpring()) { it },
            exit = slideOutVertically(InfinityMotion.fastTween()) { it },
        ) {
            val sheetSettledVisible = visible &&
                transition.currentState == EnterExitState.Visible &&
                transition.targetState == EnterExitState.Visible
            Box(
                Modifier.fillMaxWidth().heightIn(max = maxSheetHeight)
                    .oxytocinQuickActionsGlass(
                        shape = RoundedCornerShape(32.dp),
                        hazeState = hazeState,
                        chromeTint = chromeTint,
                    ),
            ) {
                CompositionLocalProvider(LocalInfinityHazeState provides null) {
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .pointerInput(onDismiss) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { change, delta ->
                                            change.consume()
                                            sheetScope.launch {
                                                dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f))
                                            }
                                        },
                                        onDragEnd = {
                                            if (dragOffset.value > with(density) { 90.dp.toPx() }) {
                                                onDismiss()
                                            } else {
                                                sheetScope.launch {
                                                    dragOffset.animateTo(0f, InfinityMotion.settleSpring())
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            sheetScope.launch {
                                                dragOffset.animateTo(0f, InfinityMotion.settleSpring())
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.26f), CircleShape))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (qualityInfo?.isDolby == true) {
                                            OxytocinIcons.DolbyDoubleD(
                                                modifier = Modifier.size(width = 20.dp, height = 13.dp),
                                                tint = palette.foreground,
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        OxytocinBlurAnimatedText(
                                            text = modeTitle,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = palette.foreground,
                                            textAlign = TextAlign.Start,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    OxytocinBlurAnimatedText(
                                        text = modeSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedForeground,
                                        textAlign = TextAlign.Start,
                                    )
                                }
                                OxytocinAudioQualityBadge(qualityInfo = qualityInfo)
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            InfinitySegmentedRail(
                                items = listOf(
                                    InfinitySegmentItem(0, "Signal"),
                                    InfinitySegmentItem(1, "Stage"),
                                    InfinitySegmentItem(2, "Drums"),
                                ),
                                selected = modeIndex,
                                onSelect = {
                                    modeIndex = it
                                    when (it) {
                                        2 -> { camYaw = -0.34f; camPitch = 0.48f }
                                        else -> { camYaw = -0.34f; camPitch = 0.46f }
                                    }
                                    performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                },
                                compact = true,
                                fullWidth = true,
                                hazeState = hazeState,
                                containerTint = chromeTint.copy(alpha = 0.64f),
                                selectionTint = lerp(chromeTint, palette.foreground, 0.18f).copy(alpha = 0.84f),
                                foreground = palette.foreground,
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            AnimatedContent(
                                targetState = modeIndex == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(tabViewportHeight),
                                transitionSpec = {
                                    val dir = if (targetState) -1 else 1
                                    slideInHorizontally(InfinityMotion.baseTween()) { (it * 0.14f * dir).roundToInt() } togetherWith
                                        slideOutHorizontally(InfinityMotion.fastTween()) { (-it * 0.12f * dir).roundToInt() } using
                                        SizeTransform(clip = true)
                                },
                                label = "stage_sheet_tab_body",
                            ) { showingSignal ->
                                val tabSettledVisible = transition.currentState == EnterExitState.Visible &&
                                    transition.targetState == EnterExitState.Visible
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                if (showingSignal) {
                                    OxytocinSignalPathTab(
                                        qualityInfo = qualityInfo,
                                        palette = palette,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    val hdr = LocalOxytocinHdrConfig.current
                                    val enableHdrSurface = hdr.contentHdrActive || hdr.twelveBitEnabled
                                    val stageHdrHeadroom = if (hdr.contentHdrActive) hdr.effectivePeakHeadroom else 1f
                                    val renderer = remember {
                                        OxytocinGlStageRenderer { proj ->
                                            view.post { hudProjection = proj }
                                        }
                                    }
                                renderer.mode = glMode
                                renderer.camYaw = camYaw
                                renderer.camPitch = camPitch
                                renderer.isSpatialTrack = isSpatialTrack
                                renderer.listenerPov = pov
                                renderer.telemetry = telemetry
                                renderer.isPlaying = isPlaying
                                renderer.draggingListener = draggingListener
                                renderer.setAccentRgb(palette.accent.red, palette.accent.green, palette.accent.blue)
                                renderer.hdrHeadroom = stageHdrHeadroom

                                val cornerPx = with(density) { 24.dp.toPx() }
                                val glView = remember(context, enableHdrSurface) {
                                    OxytocinGlStageView(
                                        context = context,
                                        stageRenderer = renderer,
                                        cornerRadiusPx = cornerPx,
                                        enableHdrSurface = enableHdrSurface,
                                    )
                                }

                                LaunchedEffect(glView, stageHdrHeadroom) {
                                    glView.updateHdrHeadroom(stageHdrHeadroom)
                                }
                                LaunchedEffect(
                                    glView,
                                    isPlaying,
                                    draggingListener,
                                    glMode,
                                    camYaw,
                                    camPitch,
                                    pov,
                                    isSpatialTrack,
                                    palette.accent,
                                    telemetry,
                                ) {
                                    glView.wakeRenderLoop(continuous = isPlaying || draggingListener)
                                }

                                var isStageForeground by remember(lifecycleOwner) {
                                    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                                }
                                DisposableEffect(lifecycleOwner, glView) {
                                    val obs = LifecycleEventObserver { _, event ->
                                        when (event) {
                                            Lifecycle.Event.ON_RESUME -> {
                                                isStageForeground = true
                                                glView.onResume()
                                                glView.wakeRenderLoop(continuous = isPlaying || draggingListener)
                                            }
                                            Lifecycle.Event.ON_PAUSE -> {
                                                isStageForeground = false
                                                glView.onPause()
                                            }
                                            else -> Unit
                                        }
                                    }
                                    lifecycleOwner.lifecycle.addObserver(obs)
                                    onDispose {
                                        lifecycleOwner.lifecycle.removeObserver(obs)
                                        glView.onPause()
                                    }
                                }
                                val shouldObserveStageTelemetry = isPlaying && isStageForeground
                                DisposableEffect(shouldObserveStageTelemetry) {
                                    if (shouldObserveStageTelemetry) {
                                        OxytocinAudioTelemetry.acquireObserver()
                                    }
                                    onDispose {
                                        if (shouldObserveStageTelemetry) {
                                            OxytocinAudioTelemetry.releaseObserver()
                                        }
                                    }
                                }

                                val currentMode by rememberUpdatedState(glMode)
                                val currentPov by rememberUpdatedState(pov)
                                val currentHud by rememberUpdatedState(hudProjection)
                                val currentYaw by rememberUpdatedState(camYaw)

                                val activeDrumSummary = remember(telemetry.drumHits) {
                                    val d = telemetry.drumHits
                                    buildList {
                                        if (d.kick > 0.30f) add("Kick")
                                        if (d.snare > 0.30f) add("Snare")
                                        if (d.hiHat > 0.28f) add("Hi-Hat")
                                        if (d.highTom > 0.32f) add("Hi Tom")
                                        if (d.midTom > 0.32f) add("Mid Tom")
                                        if (d.floorTom > 0.32f) add("Floor Tom")
                                        if (d.crash > 0.30f) add("Crash")
                                        if (d.ride > 0.30f) add("Ride")
                                    }.take(3).joinToString(" · ")
                                }

                                // Hardware-accelerated OpenGL ES 3.0 viewport (matte obsidian studio, zero wireframe cage!)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(340.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(STUDIO_BG_COLOR),
                                ) {
                                    val showGlSurface = sheetSettledVisible && tabSettledVisible && abs(dragOffset.value) < 4f
                                    if (showGlSurface) {
                                        androidx.compose.runtime.key(enableHdrSurface) {
                                            AndroidView(
                                                factory = {
                                                    glView.onResume()
                                                    glView.wakeRenderLoop(continuous = isPlaying || draggingListener)
                                                    glView
                                                },
                                                update = { viewRef ->
                                                    viewRef.updateHdrHeadroom(stageHdrHeadroom)
                                                },
                                                onRelease = { viewRef ->
                                                    viewRef.onPause()
                                                },
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }

                                    // Gesture overlay: orbit studio OR drag listener head directly in Room mode
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .pointerInput(Unit) {
                                                var lastTap = 0L
                                                val hitRadiusPx = 46.dp.toPx()
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    val hud = currentHud
                                                    val hitHead = currentMode == 0 && hud.viewW > 0f &&
                                                        hypot(down.position.x - hud.headX, down.position.y - hud.headY) <= hitRadiusPx
                                                    if (hitHead) {
                                                        draggingListener = true
                                                        performInfinityHaptic(view, InfinityHapticKind.GESTURE_START)
                                                    }
                                                    var moved = false
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val ch = event.changes.firstOrNull { it.pressed } ?: break
                                                        val delta = ch.positionChange()
                                                        if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                            moved = true
                                                        }
                                                        if (!moved) continue
                                                        if (hitHead) {
                                                            val c = cos(currentYaw)
                                                            val s = sin(currentYaw)
                                                            val scale = 0.0068f
                                                            val dWorldX = (delta.x * c - delta.y * s) * scale
                                                            val dWorldZ = (delta.x * s + delta.y * c) * scale
                                                            val cur = currentPov
                                                            OxytocinAudioTelemetry.setListenerPov(
                                                                cur.copy(
                                                                    x = (cur.x + dWorldX).coerceIn(-0.92f, 0.92f),
                                                                    z = (cur.z + dWorldZ).coerceIn(-0.92f, 0.92f),
                                                                ),
                                                            )
                                                        } else {
                                                            camYaw -= delta.x * 0.0075f
                                                            camPitch = (camPitch + delta.y * 0.0065f).coerceIn(0.16f, 1.15f)
                                                        }
                                                        ch.consume()
                                                    }
                                                    draggingListener = false
                                                    if (!moved && !hitHead) {
                                                        if (lastTap > 0L && down.uptimeMillis - lastTap < 300L) {
                                                            camYaw = -0.34f
                                                            camPitch = if (currentMode == 1) 0.48f else 0.46f
                                                            performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                                        }
                                                        lastTap = down.uptimeMillis
                                                    }
                                                }
                                            },
                                    )

                                    // Collision-avoided minimal overlay HUD per mode
                                    AnimatedContent(
                                        targetState = glMode,
                                        transitionSpec = { fadeIn(InfinityMotion.fastTween()) togetherWith fadeOut(InfinityMotion.fastTween()) },
                                        label = "stage_hud_mode",
                                        modifier = Modifier.fillMaxSize(),
                                    ) { activeMode ->
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            when (activeMode) {
                                                0 -> {
                                                    // Place at most 5 collision-avoided minimal instrument labels
                                                    val placed = remember(hudProjection.labels) {
                                                        val result = ArrayList<StageScreenLabel>(5)
                                                        val minDx = with(density) { 74.dp.toPx() }
                                                        val minDy = with(density) { 24.dp.toPx() }
                                                        for (cand in hudProjection.labels.sortedByDescending { it.energy }) {
                                                            if (result.size >= 5) break
                                                            val collides = result.any { other ->
                                                                abs(cand.x - other.x) < minDx && abs(cand.y - other.y) < minDy
                                                            }
                                                            if (!collides) result.add(cand)
                                                        }
                                                        result
                                                    }
                                                    placed.forEach { lbl ->
                                                        Box(
                                                            modifier = Modifier
                                                                .offset {
                                                                    IntOffset(
                                                                        (lbl.x - with(density) { 38.dp.toPx() }).roundToInt(),
                                                                        (lbl.y - with(density) { 9.dp.toPx() }).roundToInt(),
                                                                    )
                                                                }
                                                                .clip(CircleShape)
                                                                .background(Color(0xB30D0E14), CircleShape)
                                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(4.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color(lbl.r, lbl.g, lbl.b)),
                                                                )
                                                                Text(
                                                                    text = lbl.label,
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontSize = 9.5.sp,
                                                                        fontWeight = FontWeight.Medium,
                                                                    ),
                                                                    color = Color.White.copy(alpha = 0.88f),
                                                                    maxLines = 1,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                1 -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .padding(bottom = 12.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0x990D0E14), CircleShape)
                                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                                    ) {
                                                        OxytocinBlurAnimatedText(
                                                            text = when {
                                                                !isPlaying -> "Play music to see the kit react"
                                                                activeDrumSummary.isNotEmpty() -> activeDrumSummary
                                                                else -> "Listening for drum hits…"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                            ),
                                                            color = Color.White.copy(alpha = 0.82f),
                                                            durationMs = 150,
                                                        )
                                                    }
                                                }

                                            }
                                        }
                                    }

                                    // Minimal corner BPM & camera reset
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val bpmText = if (telemetry.estimatedBpm >= 58f) {
                                            "${telemetry.estimatedBpm.roundToInt()} BPM"
                                        } else {
                                            "Analyzing…"
                                        }
                                        val dotColor = when {
                                            telemetry.bpmConfidence >= 0.40f -> Color(0xFF4ADE80)
                                            telemetry.estimatedBpm >= 58f -> Color(0xFFFBBF24)
                                            else -> Color.White.copy(alpha = 0.40f)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0x9912131B), CircleShape)
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                            OxytocinBlurAnimatedText(
                                                text = bpmText,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontFeatureSettings = "tnum",
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = Color.White.copy(alpha = 0.90f),
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x9912131B), CircleShape)
                                                .clickable {
                                                    camYaw = -0.34f
                                                    camPitch = if (glMode == 1) 0.48f else 0.46f
                                                    performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbolIcon("refresh"),
                                                contentDescription = "Reset view",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                if (glMode == 0) {
                                    // Head rotation and listening position.
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Facing",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.foreground,
                                        )
                                        Text(
                                            text = "${pov.yawDeg.roundToInt()}°",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = if (hdr.uiHdrActive) {
                                                palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
                                            } else palette.accent,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    InfinitySlider(
                                        value = pov.yawDeg,
                                        onValueChange = { deg ->
                                            OxytocinAudioTelemetry.setListenerPov(pov.copy(yawDeg = deg))
                                        },
                                        valueRange = -90f..90f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Apply listening position",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.foreground,
                                            )
                                            Text(
                                                text = if (isSpatialTrack) {
                                                    "Adjust the spatial mix as you move or turn."
                                                } else {
                                                    "Adjust stereo balance and depth as you move or turn."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.mutedForeground,
                                                textAlign = TextAlign.Start,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        InfinitySwitch(
                                            checked = pov.enabled,
                                            onCheckedChange = { on ->
                                                OxytocinAudioTelemetry.setListenerPov(pov.copy(enabled = on))
                                                performInfinityHaptic(view, InfinityHapticKind.SEGMENT)
                                            },
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    InfinityPillButton(
                                        onClick = {
                                            camYaw = -0.34f
                                            camPitch = 0.46f
                                            OxytocinAudioTelemetry.setListenerPov(ListenerPovConfig(enabled = pov.enabled))
                                            performInfinityHaptic(view, InfinityHapticKind.CONFIRM)
                                        },
                                        tone = InfinityButtonTone.SURFACE,
                                        size = InfinityButtonSize.SM,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Center listener",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.foreground,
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
    }
}
}

@Composable
private fun OxytocinSignalPathTab(
    qualityInfo: PlaybackQualityInfo?,
    palette: chromahub.rhythm.app.shared.presentation.infinity.InfinityMaterialPalette,
    modifier: Modifier = Modifier,
) {
    if (qualityInfo == null) {
        Text(
            text = "Play a track to see its audio details.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedForeground,
            modifier = modifier.padding(vertical = 24.dp),
            textAlign = TextAlign.Center,
        )
        return
    }

    val srcBitrate = when {
        qualityInfo.sourceBitrateKbps >= 1000 -> String.format(java.util.Locale.US, "%.2f Mb/s", qualityInfo.sourceBitrateKbps / 1000.0)
        qualityInfo.sourceBitrateKbps > 0 -> "${qualityInfo.sourceBitrateKbps} kb/s"
        else -> "Variable"
    }
    val hwOutRate = PlaybackQualityInfo.formatSampleRate(
        qualityInfo.hardwareSampleRateHz.takeIf { it > 0 } ?: qualityInfo.decodedSampleRateHz,
    )
    val hwOutBits = "${(qualityInfo.hardwareBitDepth.takeIf { it > 0 } ?: qualityInfo.decodedBitDepth).coerceAtLeast(16)}-bit"
    val hwChannels = PlaybackQualityInfo.formatChannels(
        qualityInfo.hardwareChannelCount.takeIf { it > 0 } ?: qualityInfo.decodedChannels,
    )
    val linkTitle = when {
        qualityInfo.isBluetoothLeAudio -> "Bluetooth LE Audio"
        qualityInfo.isBluetooth -> "Bluetooth A2DP"
        qualityInfo.isBitPerfect -> "USB Direct (Bit-Perfect)"
        qualityInfo.outputDeviceType.contains("USB", ignoreCase = true) -> "USB Audio"
        qualityInfo.outputDeviceType.contains("Wired", ignoreCase = true) -> "Analog 3.5mm"
        else -> "Internal Audio Bus"
    }
    val linkCodec = when {
        qualityInfo.isBluetooth -> qualityInfo.bluetoothCodec?.takeIf { it.isNotBlank() } ?: if (qualityInfo.isBluetoothLeAudio) "LC3" else "A2DP"
        else -> "Uncompressed PCM"
    }
    val transferRate = qualityInfo.transferRateLabel.ifBlank {
        if (qualityInfo.isBluetooth) "Adaptive" else "Direct PCM"
    }
    val hdr = LocalOxytocinHdrConfig.current
    val badgeHdrOn = hdr.uiHdrActive && hdr.hdrLyricsAndBadges
    fun Color.asBadgeHdr(): Color = if (badgeHdrOn) toOxytocinHdrRole(OxytocinHdrRole.BADGE_ACCENT, hdr) else this
    val statusAccent = when {
        qualityInfo.isBitPerfect -> Color(0xFF4ADE80)
        qualityInfo.isResampled -> Color(0xFFFBBF24)
        qualityInfo.isBluetoothLeAudio -> palette.accent
        else -> Color(0xFF60A5FA)
    }.asBadgeHdr()
    val sourceBadgeTint = palette.accent.asBadgeHdr()
    val engineBadgeTint = (if (qualityInfo.isResampled) Color(0xFFFBBF24) else Color(0xFF4ADE80)).asBadgeHdr()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Source File Card
        SignalStageCard(
            stage = "Source File",
            icon = "audio_file",
            palette = palette,
            badgeText = qualityInfo.sourceCodec.ifBlank { "PCM" },
            badgeTint = sourceBadgeTint,
        ) {
            SignalMetricGrid(
                palette = palette,
                items = listOf(
                    "Bitrate" to srcBitrate,
                    "Depth" to PlaybackQualityInfo.formatBitDepth(qualityInfo.sourceBitDepth),
                    "Rate" to PlaybackQualityInfo.formatSampleRate(qualityInfo.sourceSampleRateHz),
                    "Channels" to PlaybackQualityInfo.formatChannels(qualityInfo.sourceChannels),
                ),
            )
        }

        // 2. Processing & Engine Card
        SignalStageCard(
            stage = "Processing & Engine",
            icon = "tune",
            palette = palette,
            badgeText = if (qualityInfo.isResampled) "Resampled" else "Native",
            badgeTint = engineBadgeTint,
        ) {
            Text(
                text = qualityInfo.activeDspSummary.ifBlank { "Direct 32-bit Float Pipeline" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.foreground,
            )
            val detail = qualityInfo.resamplingDescription
                ?: qualityInfo.decoderName.substringAfterLast('.').takeIf { it.isNotBlank() }?.let { "Decoder · $it" }
                ?: "Matching source sample rate cleanly"
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedForeground,
            )
        }

        // 3. Transport Link & Transfer Rate Card (Classic BT / BT LE Audio LC3 / USB / Wired / Speaker)
        SignalStageCard(
            stage = "Link & Transfer",
            icon = if (qualityInfo.isBluetooth) "bluetooth" else "cable",
            palette = palette,
            badgeText = linkCodec,
            badgeTint = statusAccent,
        ) {
            SignalMetricGrid(
                palette = palette,
                items = listOf(
                    "Transport" to linkTitle,
                    "Rate" to transferRate,
                    "Output" to "$hwOutBits · $hwOutRate",
                    "Layout" to hwChannels,
                ),
            )
            if (qualityInfo.isBluetoothLeAudio) {
                Text(
                    text = "Bluetooth LE Audio (LC3) compatible — lower power consumption and tighter sync latency.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedForeground,
                )
            }
        }

        // 4. Output Device & Speaker / Driver Card
        SignalStageCard(
            stage = "Output & Driver",
            icon = if (qualityInfo.isBluetooth) "headphones" else "speaker",
            palette = palette,
            badgeText = if (qualityInfo.isBitPerfect) "Bit-Perfect" else "Active",
            badgeTint = statusAccent,
        ) {
            Text(
                text = qualityInfo.outputDeviceName.ifBlank { "Device Speaker" },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.foreground,
            )
            Text(
                text = qualityInfo.deviceRoleDescription.ifBlank {
                    "Receives decoded PCM audio and drives the transducer directly."
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = palette.mutedForeground,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "At Speaker / Driver",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedForeground,
                )
                Text(
                    text = "$hwOutBits · $hwOutRate · $transferRate",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = statusAccent,
                )
            }
        }
    }
}

@Composable
private fun SignalStageCard(
    stage: String,
    icon: String,
    palette: chromahub.rhythm.app.shared.presentation.infinity.InfinityMaterialPalette,
    badgeText: String,
    badgeTint: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val hdr = LocalOxytocinHdrConfig.current
    val stageIconTint = if (hdr.uiHdrActive && hdr.hdrLyricsAndBadges) {
        palette.accent.toOxytocinHdrRole(OxytocinHdrRole.BADGE_ACCENT, hdr)
    } else palette.accent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbolIcon(icon, filled = true),
                    contentDescription = null,
                    tint = stageIconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stage,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.foreground,
                )
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = badgeTint,
                maxLines = 1,
            )
        }
        content()
    }
}

@Composable
private fun SignalMetricGrid(
    palette: chromahub.rhythm.app.shared.presentation.infinity.InfinityMaterialPalette,
    items: List<Pair<String, String>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedForeground,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.foreground,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
