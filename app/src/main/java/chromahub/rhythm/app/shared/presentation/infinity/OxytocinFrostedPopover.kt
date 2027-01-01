/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.State
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt

internal val LocalOxytocinPopupMenu = compositionLocalOf { false }

private val PopoverMaxHeight = 320.dp

private val LocalPopoverChoices = compositionLocalOf<PopoverChoices?> { null }

private class PopoverChoice(val choose: () -> Unit) {
    var coordinates: LayoutCoordinates? = null
}

private class PopoverChoices {
    val rows = LinkedHashSet<PopoverChoice>()
    var coordinates: LayoutCoordinates? = null
    var highlight by mutableStateOf<Rect?>(null)
    var pointer by mutableStateOf<Offset?>(null)
    var finger by mutableStateOf<Offset?>(null)
    private var focused: PopoverChoice? = null

    fun update(point: Offset?, onChanged: () -> Unit) {
        pointer = point
        val hit = point?.let(::hit)
        highlight = hit?.second
        if (focused !== hit?.first) {
            focused = hit?.first
            if (focused != null) onChanged()
        }
    }

    fun hit(point: Offset): Pair<PopoverChoice, Rect>? {
        val panel = coordinates?.takeIf { it.isAttached } ?: return null
        if (point.x < 0f || point.x > panel.size.width || point.y < 0f || point.y > panel.size.height) {
            return null
        }
        for (row in rows) {
            val layout = row.coordinates?.takeIf { it.isAttached } ?: continue
            val bounds = panel.localBoundingBoxOf(layout, clipBounds = true)
            if (bounds.contains(point)) return row to bounds
        }
        return null
    }
}

@Composable
internal fun Modifier.oxytocinPopoverChoice(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val choices = LocalPopoverChoices.current ?: return this
    if (!enabled) return this
    val latest = rememberUpdatedState(onClick)
    val row = remember(choices) { PopoverChoice { latest.value() } }
    DisposableEffect(choices, row) {
        choices.rows.add(row)
        onDispose { choices.rows.remove(row) }
    }
    return onGloballyPositioned { row.coordinates = it }
}

@Composable
private fun Modifier.popoverChoices(
    choices: PopoverChoices,
    scrollState: ScrollState,
): Modifier {
    val view = LocalView.current
    val density = LocalDensity.current
    val scrubbing by remember(choices) { derivedStateOf { choices.pointer != null } }
    LaunchedEffect(choices, scrollState, scrubbing) {
        if (!scrubbing || scrollState.maxValue == 0) return@LaunchedEffect
        val edgeBand = with(density) { 28.dp.toPx() }
        var previous = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val seconds = ((now - previous) / 1_000_000_000f).coerceIn(0f, 0.035f)
                previous = now
                val point = choices.pointer ?: return@withFrameNanos
                val height = choices.coordinates?.takeIf { it.isAttached }?.size?.height ?: return@withFrameNanos
                val lower = ((point.y - (height - edgeBand)) / edgeBand).coerceIn(0f, 1f)
                val upper = ((edgeBand - point.y) / edgeBand).coerceIn(0f, 1f)
                val delta = with(density) { 310.dp.toPx() } * seconds * (lower - upper)
                if (delta != 0f) scrollState.dispatchRawDelta(delta)
                choices.update(point) { performInfinityHaptic(view, InfinityHapticKind.SEGMENT) }
            }
        }
    }
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val reducedMotion = LocalOxytocinReducedMotion.current
    val base = palette.foreground.copy(alpha = if (palette.isDark) 0.12f else 0.09f)
    val fill = if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else base
    val touchGlow = if (hdr.uiHdrActive) {
        palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr)
    } else palette.foreground
    val touchClear = touchGlow.hdrTransparent()
    val highlight = choices.highlight
    val boundsTop = if (highlight != null) animateOffsetAsState(
        highlight.topLeft, if (reducedMotion) snap() else InfinityMotion.lensSpring(),
        label = "popover_choice_top",
    ) else null
    val boundsBottom = if (highlight != null) animateOffsetAsState(
        highlight.bottomRight, if (reducedMotion) snap() else InfinityMotion.lensSpring(),
        label = "popover_choice_bottom",
    ) else null
    return onGloballyPositioned { choices.coordinates = it }
        .pointerInput(choices, scrollState) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startedOnRow = choices.hit(down.position) != null
                choices.finger = down.position
                var scrubbing = false
                var pastSlop = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (scrubbing) {
                                change.consume()
                                choices.hit(change.position)?.first?.choose?.invoke()
                            }
                            break
                        }
                        choices.finger = change.position
                        val travel = change.position - down.position
                        if (!pastSlop && travel.getDistance() > viewConfiguration.touchSlop) {
                            pastSlop = true
                            val held = change.uptimeMillis - down.uptimeMillis >= 180L
                            val deliberateScrub = kotlin.math.abs(travel.x) > kotlin.math.abs(travel.y)
                            scrubbing = startedOnRow && (scrollState.maxValue == 0 || held || deliberateScrub)
                        }
                        if (scrubbing) {
                            change.consume()
                            choices.update(change.position) { performInfinityHaptic(view, InfinityHapticKind.SEGMENT) }
                        }
                    }
                } finally {
                    choices.finger = null
                    choices.update(null) {}
                }
            }
        }
        .drawBehind {
            choices.finger?.let { touch ->
                drawRect(
                    brush = Brush.radialGradient(
                        0f to touchGlow.copy(alpha = if (hdr.uiHdrActive) 0.20f else 0.11f),
                        0.48f to touchGlow.copy(alpha = 0.07f),
                        1f to touchClear,
                        center = touch,
                        radius = 48.dp.toPx(),
                    ),
                )
            }
            if (boundsTop != null && boundsBottom != null) {
                val top = boundsTop.value
                val bottom = boundsBottom.value
                drawRoundRect(
                    color = fill,
                    topLeft = top,
                    size = Size((bottom.x - top.x).coerceAtLeast(0f), (bottom.y - top.y).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
            }
        }
}

private class DropdownPopover(
    val owner: Any,
    val anchor: Rect,
    val locals: CompositionLocalContext,
    val modifier: Modifier,
    val shape: Shape,
    val dismiss: State<() -> Unit>,
    val content: State<@Composable () -> Unit>,
) {
    var visible by mutableStateOf(true)
}

private class DropdownPopoverHost(val rootView: View) {
    var menu by mutableStateOf<DropdownPopover?>(null)
}

private val LocalDropdownPopoverHost = compositionLocalOf<DropdownPopoverHost?> { null }

/** Keeps dropdown menus in the same window as the backdrop they blur. */
@Composable
internal fun OxytocinDropdownPopoverHost(content: @Composable () -> Unit) {
    val rootView = LocalView.current.rootView
    val host = remember(rootView) { DropdownPopoverHost(rootView) }
    val haze = rememberHazeState()
    val menu = host.menu
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().then(
                if (menu != null) Modifier.hazeSource(state = haze) else Modifier,
            ),
        ) {
            CompositionLocalProvider(LocalDropdownPopoverHost provides host, content = content)
        }
        if (menu != null) {
            androidx.compose.runtime.key(menu.owner) {
                CompositionLocalProvider(menu.locals) {
                    OxytocinFrostedPopover(
                        visible = menu.visible,
                        hazeState = haze,
                        onDismiss = { menu.dismiss.value() },
                        anchor = menu.anchor,
                        panelModifier = menu.modifier,
                        shape = menu.shape,
                        onHidden = { if (host.menu === menu) host.menu = null },
                        content = menu.content.value,
                    )
                }
            }
        }
    }
}

@Composable
internal fun OxytocinDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable () -> Unit,
) {
    val host = LocalDropdownPopoverHost.current
    val rootView = LocalView.current.rootView
    if (host != null && host.rootView === rootView) {
        val locals = currentCompositionLocalContext
        val owner = remember { Any() }
        val latestDismiss = rememberUpdatedState(onDismissRequest)
        val latestContent = rememberUpdatedState(content)
        var anchor by remember { mutableStateOf<Rect?>(null) }
        var announced by remember(expanded) { mutableStateOf(false) }
        Spacer(Modifier.onGloballyPositioned { coordinates ->
            anchor = (coordinates.parentLayoutCoordinates ?: coordinates).boundsInWindow()
        })
        val bounds = anchor
        DisposableEffect(host, owner) {
            onDispose { if (host.menu?.owner === owner) host.menu = null }
        }
        androidx.compose.runtime.SideEffect {
            val menu = host.menu?.takeIf { it.owner === owner }
            if (expanded && bounds != null && !announced) {
                announced = true
                host.menu = DropdownPopover(owner, bounds, locals, modifier, shape, latestDismiss, latestContent)
            } else if (menu != null) {
                menu.visible = expanded
            }
        }
        return
    }
    val palette = InfinityTokens.palette()
    val choices = remember { PopoverChoices() }
    val scroll = rememberScrollState()
    CompositionLocalProvider(
        LocalOxytocinPopupMenu provides true,
        LocalOxytocinSuppressGlassReflections provides true,
    ) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier.heightIn(max = PopoverMaxHeight)
                .oxytocinPillPhysics(shape = shape, pressedScale = 1f, consumeDrag = false, pullTravel = 10.dp, deformation = 0.45f)
                .clip(shape)
                .popoverChoices(choices, scroll),
            scrollState = scroll,
            shape = shape,
            containerColor = palette.fallbackSheet.copy(alpha = 1f),
            shadowElevation = 0.dp,
        ) {
            CompositionLocalProvider(LocalPopoverChoices provides choices) { Column { content() } }
        }
    }
}

@Composable
internal fun OxytocinDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
    colors: MenuItemColors = MenuDefaults.itemColors(),
) {
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        leadingIcon = leadingIcon,
        colors = colors,
        modifier = Modifier.oxytocinPopoverChoice(onClick = onClick),
    )
}

/** Draws above a sibling Haze source in the same window. */
@Composable
internal fun BoxScope.OxytocinFrostedPopover(
    visible: Boolean,
    hazeState: HazeState? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    anchor: Rect? = null,
    dimAmount: Float = 0f,
    panelModifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    onHidden: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val transitionState = remember { MutableTransitionState(false) }
    var displayedAnchor by remember { mutableStateOf<Rect?>(null) }
    if (visible && !transitionState.targetState) {
        // The trigger can move as its toolbar closes. Keep this opening's anchor through dismissal.
        displayedAnchor = anchor
    }
    transitionState.targetState = visible
    // Early-exit when completely hidden so closed popovers cost zero layout/recomposition per scroll frame.
    if (!transitionState.currentState && !transitionState.targetState) {
        if (onHidden != null && transitionState.isIdle) {
            androidx.compose.runtime.SideEffect(onHidden)
        }
        return
    }

    BackHandler(enabled = visible, onBack = onDismiss)
    val scrimDim by animateFloatAsState(
        targetValue = if (visible) dimAmount else 0f,
        animationSpec = tween(durationMillis = if (visible) 170 else 130, easing = InfinityMotion.EasePhysical),
        label = "popover_scrim_dim",
    )
    if (visible || scrimDim > 0.005f) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = scrimDim))
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else Modifier
                ),
        )
    }
    val fixedAnchor = displayedAnchor
    if (fixedAnchor == null) {
        FrostedPopoverPanel(
            transitionState = transitionState,
            hazeState = hazeState,
            modifier = modifier.then(panelModifier),
            shape = shape,
            origin = TransformOrigin(0.86f, 0f),
            opensBelow = true,
            maxWidth = 272.dp,
            maxHeight = PopoverMaxHeight,
            content = content,
        )
    } else {
        val density = LocalDensity.current
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            var position by remember { mutableStateOf<Offset?>(null) }
            Box(
                Modifier.fillMaxSize().onGloballyPositioned {
                    val next = it.positionInWindow()
                    if (next != position) position = next
                },
            )
            val viewportOrigin = position ?: return@BoxWithConstraints
            val gutter = minOf(12.dp, maxWidth / 4, maxHeight / 4)
            val panelWidth = (maxWidth - gutter * 2).coerceIn(1.dp, 272.dp)
            val anchorLeft = with(density) { (fixedAnchor.left - viewportOrigin.x).toDp() }
            val anchorRight = with(density) { (fixedAnchor.right - viewportOrigin.x).toDp() }
            val anchorCenter = with(density) { (fixedAnchor.center.x - viewportOrigin.x).toDp() }
            val anchorBottom = with(density) { (fixedAnchor.bottom - viewportOrigin.y).toDp() }
            val anchorTop = with(density) { (fixedAnchor.top - viewportOrigin.y).toDp() }
            val opensRightAligned = anchorCenter >= maxWidth * 0.45f
            val above = anchorTop - gutter * 2
            val below = maxHeight - anchorBottom - gutter * 2
            val opensBelow = below >= 220.dp || below >= above
            val height = (if (opensBelow) below else above).coerceIn(1.dp, PopoverMaxHeight)
            val minRight = minOf(panelWidth + gutter, maxWidth - gutter)
            val targetRight = anchorRight.coerceIn(minRight, maxWidth - gutter)
            val maxLeft = (maxWidth - panelWidth - gutter).coerceAtLeast(gutter)
            val targetLeft = anchorLeft.coerceIn(gutter, maxLeft)
            val x = if (opensRightAligned) targetRight else targetLeft
            val y = if (opensBelow) anchorBottom + 6.dp else anchorTop - 6.dp
            val pivot = if (opensRightAligned) {
                (1f - (targetRight - anchorCenter) / panelWidth).coerceIn(0f, 1f)
            } else {
                ((anchorCenter - targetLeft) / panelWidth).coerceIn(0f, 1f)
            }
            val reducedMotion = LocalOxytocinReducedMotion.current
            val positionSpec = if (reducedMotion) snap<Offset>() else InfinityMotion.dialogSpring()
            val panelAnchor = animateOffsetAsState(
                targetValue = with(density) { Offset(x.toPx(), y.toPx()) },
                animationSpec = positionSpec,
                label = "popover_anchor",
            )
            val panelAlignment = animateOffsetAsState(
                targetValue = Offset(if (opensRightAligned) 1f else 0f, if (opensBelow) 0f else 1f),
                animationSpec = positionSpec,
                label = "popover_alignment",
            )
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    FrostedPopoverPanel(
                        transitionState = transitionState,
                        hazeState = hazeState,
                        modifier = panelModifier,
                        shape = shape,
                        origin = TransformOrigin(pivot, if (opensBelow) 0f else 1f),
                        opensBelow = opensBelow,
                        maxWidth = panelWidth,
                        maxHeight = height,
                        content = content,
                    )
                },
            ) { measurables, constraints ->
                val panel = measurables.firstOrNull()?.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    if (panel != null) {
                        val anchorPoint = panelAnchor.value
                        val alignment = panelAlignment.value
                        val margin = gutter.roundToPx()
                        val maxX = (constraints.maxWidth - panel.width - margin).coerceAtLeast(0)
                        val maxY = (constraints.maxHeight - panel.height - margin).coerceAtLeast(0)
                        val left = (anchorPoint.x - panel.width * alignment.x).roundToInt()
                            .coerceIn(minOf(margin, maxX), maxX)
                        val top = (anchorPoint.y - panel.height * alignment.y).roundToInt()
                            .coerceIn(minOf(margin, maxY), maxY)
                        panel.place(left, top)
                    }
                }
            }
        }
    }
}

@Composable
private fun FrostedPopoverPanel(
    transitionState: MutableTransitionState<Boolean>,
    hazeState: HazeState?,
    modifier: Modifier,
    shape: Shape,
    origin: TransformOrigin,
    opensBelow: Boolean,
    maxWidth: Dp,
    maxHeight: Dp,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visibleState = transitionState,
        modifier = modifier,
        enter = fadeIn(tween(durationMillis = 170, easing = InfinityMotion.EasePhysical)) +
            slideInVertically(
                animationSpec = InfinityMotion.dialogSpring(),
                initialOffsetY = { if (opensBelow) -10 else 10 },
            ) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = InfinityMotion.dialogSpring(),
                transformOrigin = origin,
            ),
        exit = fadeOut(tween(durationMillis = 130, easing = InfinityMotion.EaseExit)) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 140, easing = InfinityMotion.EaseExit),
                targetOffsetY = { if (opensBelow) -8 else 8 },
            ) +
            scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(durationMillis = 140, easing = InfinityMotion.EaseExit),
                transformOrigin = origin,
            ),
    ) {
        val reveal = transition.animateFloat(
            transitionSpec = { InfinityMotion.readingTween(210) },
            label = "popover_contents_reveal",
        ) { state ->
            if (state == EnterExitState.Visible) 1f else 0f
        }
        val reducedMotion = LocalOxytocinReducedMotion.current
        val palette = InfinityTokens.palette()
        val enhancedTextures = LocalEnhancedTexturesEnabled.current &&
            LocalEnhancedTexturesScope.current == "ENTIRE_APP"
        val neutralSmokedTint = if (palette.isDark) {
            Color(0xFF14161D).copy(alpha = if (enhancedTextures) 0.72f else 0.92f)
        } else {
            Color(0xFFF6F7FA).copy(alpha = if (enhancedTextures) 0.84f else 0.95f)
        }
        val choices = remember { PopoverChoices() }
        val scroll = rememberScrollState()
        CompositionLocalProvider(
            LocalOxytocinSuppressGlassReflections provides true,
            LocalPopoverChoices provides choices,
        ) {
            val glass = Modifier.infinitySurfaceModifier(
                variant = InfinitySurfaceVariant.SHEET,
                shape = shape,
                hazeState = hazeState,
                customTint = if (hazeState == null) neutralSmokedTint.copy(alpha = 1f) else neutralSmokedTint,
            )
            Box(
                Modifier
                    .widthIn(min = minOf(216.dp, maxWidth), max = maxWidth)
                    .oxytocinPillPhysics(shape = shape, pressedScale = 1f, consumeDrag = false, pullTravel = 10.dp, deformation = 0.45f)
                    .graphicsLayer {
                        val unsettled = (1f - reveal.value).coerceIn(0f, 1f)
                        val blurY = if (!reducedMotion && transition.currentState != transition.targetState) {
                            unsettled * 4.5.dp.toPx()
                        } else 0f
                        renderEffect = if (blurY > 0.25f) {
                            OxytocinMotionBlurCache.directional(0f, blurY, decal = true)
                        } else null
                    }
                    .then(glass)
                    .popoverChoices(choices, scroll),
            ) {
                CompositionLocalProvider(
                    LocalInfinityHazeState provides null,
                    LocalOxytocinPopupMenu provides true,
                    LocalContentColor provides palette.foreground,
                    LocalTabTitleReveal provides reveal,
                ) {
                    Box(
                        Modifier.heightIn(max = maxHeight)
                            .verticalScroll(scroll)
                            .padding(8.dp)
                            .oxytocinTabTitleMotion(),
                    ) {
                        content()
                    }
                }
            }
        }
    }
}
