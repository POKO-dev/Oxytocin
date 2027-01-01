/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.tanh

enum class InfinityHapticKind {
    TICK,
    SEGMENT,
    GESTURE_START,
    CONFIRM,
    LONG_PRESS,
}

/** System animation duration scale (1f = normal, 0f = animations disabled in Accessibility/Dev options). */
val LocalOxytocinAnimatorScale = compositionLocalOf { 1f }

/** True when the user disables or minimizes system animations (suppresses decorative motion blur). */
val LocalOxytocinReducedMotion = compositionLocalOf { false }

@Composable
fun rememberSystemAnimatorScale(): Float {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ).coerceIn(0f, 3f)
        }.getOrDefault(1f)
    }
}

/**
 * Pure velocity-to-directional-blur math and quantization helpers (unit-testable on JVM).
 */
internal object OxytocinMotionBlurPolicy {
    const val MIN_VISIBLE_BLUR_PX = 0.35f
    const val STEP_PX = 0.5f
    const val MAX_BLUR_PX = 18f
    private const val DEADZONE_DP_PER_SEC = 120f
    private const val FULL_BLUR_DP_PER_SEC = 2_200f

    fun quantizeBlurStep(
        radiusPx: Float,
        stepPx: Float = STEP_PX,
        maxPx: Float = MAX_BLUR_PX,
    ): Int {
        if (radiusPx < MIN_VISIBLE_BLUR_PX || stepPx <= 0f) return 0
        val maxSteps = (maxPx / stepPx).roundToInt().coerceAtLeast(1)
        return (radiusPx / stepPx).roundToInt().coerceIn(1, maxSteps)
    }

    fun computeDirectionalBlurPx(
        velocityXPxPerSec: Float,
        velocityYPxPerSec: Float,
        density: Float,
        maxBlurDp: Float = 2.6f,
        reducedMotion: Boolean = false,
    ): Pair<Float, Float> {
        if (reducedMotion || density <= 0f || maxBlurDp <= 0f) return 0f to 0f
        val speed = hypot(velocityXPxPerSec.toDouble(), velocityYPxPerSec.toDouble()).toFloat()
        val deadzonePx = DEADZONE_DP_PER_SEC * density
        if (speed <= deadzonePx) return 0f to 0f
        val fullPx = (FULL_BLUR_DP_PER_SEC * density).coerceAtLeast(deadzonePx + 1f)
        val t = ((speed - deadzonePx) / (fullPx - deadzonePx)).coerceIn(0f, 1f)
        // Ease-out ramp so fast flicks pick up silky motion blur immediately without oversmearing.
        val eased = 1f - (1f - t) * (1f - t)
        val magPx = eased * maxBlurDp * density
        val rx = magPx * (abs(velocityXPxPerSec) / speed)
        val ry = magPx * (abs(velocityYPxPerSec) / speed)
        return rx to ry
    }
}

/**
 * Shared thread-safe quantized [ComposeRenderEffect] cache to prevent per-frame blur allocations
 * across text transitions, directional swipes, sheets, and lyrics.
 */
internal object OxytocinMotionBlurCache {
    private const val MAX_STEPS = (OxytocinMotionBlurPolicy.MAX_BLUR_PX / OxytocinMotionBlurPolicy.STEP_PX).toInt() + 2
    private val decalIso = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)
    private val clampIso = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)
    private val clampDirX = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)
    private val clampDirY = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)
    private val decalDirX = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)
    private val decalDirY = arrayOfNulls<ComposeRenderEffect>(MAX_STEPS)

    fun isotropicDecal(radiusPx: Float): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val step = OxytocinMotionBlurPolicy.quantizeBlurStep(radiusPx)
        if (step <= 0) return null
        synchronized(decalIso) {
            decalIso[step]?.let { return it }
            val r = step * OxytocinMotionBlurPolicy.STEP_PX
            return RenderEffect.createBlurEffect(r, r, Shader.TileMode.DECAL)
                .asComposeRenderEffect()
                .also { decalIso[step] = it }
        }
    }

    fun isotropicClamp(radiusPx: Float): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val step = OxytocinMotionBlurPolicy.quantizeBlurStep(radiusPx)
        if (step <= 0) return null
        synchronized(clampIso) {
            clampIso[step]?.let { return it }
            val r = step * OxytocinMotionBlurPolicy.STEP_PX
            return RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
                .also { clampIso[step] = it }
        }
    }

    fun directional(
        radiusXPx: Float,
        radiusYPx: Float,
        decal: Boolean = false,
    ): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val ax = abs(radiusXPx)
        val ay = abs(radiusYPx)
        if (max(ax, ay) < OxytocinMotionBlurPolicy.MIN_VISIBLE_BLUR_PX) return null

        val tileMode = if (decal) Shader.TileMode.DECAL else Shader.TileMode.CLAMP
        // Keep a dominant-axis quantized cache with a safe 0.5px minor axis (Skia-safe on Adreno/Mali).
        if (ax >= ay * 1.45f) {
            val step = OxytocinMotionBlurPolicy.quantizeBlurStep(ax, maxPx = 14f)
            if (step <= 0) return null
            val cache = if (decal) decalDirX else clampDirX
            synchronized(cache) {
                cache[step]?.let { return it }
                val rx = step * OxytocinMotionBlurPolicy.STEP_PX
                return RenderEffect.createBlurEffect(rx, 0.5f, tileMode)
                    .asComposeRenderEffect()
                    .also { cache[step] = it }
            }
        }
        if (ay >= ax * 1.45f) {
            val step = OxytocinMotionBlurPolicy.quantizeBlurStep(ay, maxPx = 14f)
            if (step <= 0) return null
            val cache = if (decal) decalDirY else clampDirY
            synchronized(cache) {
                cache[step]?.let { return it }
                val ry = step * OxytocinMotionBlurPolicy.STEP_PX
                return RenderEffect.createBlurEffect(0.5f, ry, tileMode)
                    .asComposeRenderEffect()
                    .also { cache[step] = it }
            }
        }
        val iso = max(ax, ay)
        return if (decal) isotropicDecal(iso) else isotropicClamp(iso)
    }
}

/**
 * Triggers crisp system haptics tuned for X-axis linear vibration motors (e.g. HyperOS/Xiaomi)
 * while gracefully falling back on older Android APIs.
 */
fun performInfinityHaptic(view: View?, kind: InfinityHapticKind = InfinityHapticKind.TICK) {
    if (view == null) return
    val constant = when (kind) {
        InfinityHapticKind.TICK -> HapticFeedbackConstants.CLOCK_TICK
        InfinityHapticKind.SEGMENT -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }
        InfinityHapticKind.GESTURE_START -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_START
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
        }
        InfinityHapticKind.CONFIRM -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        }
        InfinityHapticKind.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
    }
    runCatching { view.performHapticFeedback(constant) }
}

/**
 * Calibrated motion constants & spring curves shared across Oxytocin.
 */
object InfinityMotion {
    const val DUR_INSTANT = 90
    const val DUR_FAST = 180
    const val DUR_BASE = 280
    const val DUR_SLOW = 360
    const val DUR_TRAVEL = 380
    const val DUR_CHROME = 340
    const val PRESS_SCALE = 0.972f
    const val SCRUB_LIFT_SCALE = 1.045f

    val EaseStandard = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseExit = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val EaseSpringCurve = CubicBezierEasing(0.32f, 1.18f, 0.56f, 1f)
    val EasePhysical = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseChrome = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    fun resolveDuration(baseMs: Int, animatorScale: Float, minMs: Int = 0): Int {
        if (baseMs <= 0 || animatorScale <= 0.05f) return 0
        return (baseMs * animatorScale).roundToInt().coerceAtLeast(minMs)
    }

    fun <T> fastTween(): TweenSpec<T> = tween(durationMillis = DUR_FAST, easing = EaseStandard)
    fun <T> baseTween(): TweenSpec<T> = tween(durationMillis = DUR_BASE, easing = EaseStandard)
    fun <T> slowTween(): TweenSpec<T> = tween(durationMillis = DUR_SLOW, easing = EasePhysical)
    fun <T> travelTween(): TweenSpec<T> = tween(durationMillis = DUR_TRAVEL, easing = EasePhysical)
    fun <T> readingTween(durationMs: Int = 220, delayMs: Int = 0): TweenSpec<T> =
        tween(durationMillis = durationMs, delayMillis = delayMs, easing = EasePhysical)

    fun <T> tactileSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> tapSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 680f,
    )

    fun <T> dialogSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 460f,
    )

    fun <T> pageTravelSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 360f,
    )

    fun <T> lensSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 500f,
    )

    fun <T> scrubLiftSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 460f,
    )

    fun <T> elasticReturnSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = 380f,
    )

    fun <T> switchSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.76f,
        stiffness = 540f,
    )

    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.75f,
        stiffness = 620f,
    )

    fun <T> rubberPressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.52f,
        stiffness = 420f,
    )

    fun <T> rubberReturnSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.48f,
        stiffness = 340f,
    )

    /** Weighted non-iOS Oxytocin elastomer compression spring for pills and small buttons. */
    fun <T> pillCompressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = 520f,
    )

    /** Weighted rebound spring tuned for crisp settle without floppy jelly bounce. */
    fun <T> pillReboundSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.56f,
        stiffness = 440f,
    )

    fun <T> springSpec(): SpringSpec<T> = tactileSpring()

    /** Critically-damped sheet lift/tuck spring — crisp and grounded with zero floppy bounce. */
    fun <T> sheetSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 420f,
    )

    /** Tight settle spring for snapping dragged content cleanly back to rest. */
    fun <T> settleSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 480f,
    )
}

/**
 * Applies grounded active press compression across general rows, cards, and containers.
 * Elastic elastomer squish and HDR press bloom live exclusively in [oxytocinPillPhysics].
 */
fun Modifier.infinityPress(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    pressedScale: Float = InfinityMotion.PRESS_SCALE,
): Modifier = composed {
    if (!enabled) return@composed this
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = InfinityMotion.pressSpring(),
        label = "infinity_press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Scoped tactile elastic rubber drag-stretch physics + localized HDR optical bloom for pills and
 * small action buttons. When Pill Physics (or Enhanced Textures) is OFF, falls back to a clean
 * grounded press with zero drag, stretch, or bloom.
 * Never apply to bottom navigation dock, mini-player capsule, segmented rails, cards, rows, or sheets.
 */
fun Modifier.oxytocinPillPhysics(
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    glowColor: Color? = null,
    consumeDrag: Boolean = true,
    pullTravel: Dp? = null,
    deformation: Float = 1f,
): Modifier = composed {
    if (!enabled) return@composed this
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pillPhysics = LocalPillPhysicsEnabled.current
    val reducedMotion = LocalOxytocinReducedMotion.current
    val hdr = LocalOxytocinHdrConfig.current
    val palette = InfinityTokens.palette()
    val view = LocalView.current
    val engageElastomer = pillPhysics && !reducedMotion
    val showReflection = !LocalOxytocinSuppressGlassReflections.current

    if (!engageElastomer) {
        val pressProgress by animateFloatAsState(
            targetValue = if (pressed) 1f else 0f,
            animationSpec = InfinityMotion.pressSpring(),
            label = "oxytocin_pill_press",
        )
        return@composed this.graphicsLayer {
            val s = 1f - pressProgress * (1f - pressedScale)
            scaleX = s
            scaleY = s
        }
    }

    val scope = rememberCoroutineScope()
    val pressAnim = remember { Animatable(0f) }
    val dragXAnim = remember { Animatable(0f) }
    val dragYAnim = remember { Animatable(0f) }
    val stretchXAnim = remember { Animatable(0f) }
    val stretchYAnim = remember { Animatable(0f) }
    val touchNormX = remember { mutableFloatStateOf(0.5f) }
    val touchNormY = remember { mutableFloatStateOf(0.5f) }
    val pillSizePx = remember { mutableStateOf(IntSize.Zero) }
    val isPointerActive = remember { mutableStateOf(false) }
    val reboundJob = remember { mutableStateOf<Job?>(null) }

    // Fallback for keyboard / accessibility activation where no pointer gesture fires.
    LaunchedEffect(pressed) {
        if (!isPointerActive.value) {
            if (pressed) {
                reboundJob.value?.cancel()
                pressAnim.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 920f))
            } else {
                pressAnim.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 460f))
            }
        }
    }

    this
        .onSizeChanged { pillSizePx.value = it }
        // IMPORTANT: pointerInput sits BEFORE graphicsLayer so ch.position stays in stationary parent coordinates.
        .pointerInput(engageElastomer, consumeDrag, pullTravel, deformation) {
            awaitPointerEventScope {
                val wideTravelPx = (pullTravel ?: 7.dp).toPx()
                val compactTravelPx = (pullTravel ?: 9.dp).toPx()
                val softnessPx = 56.dp.toPx()
                val slopPx = viewConfiguration.touchSlop * 0.65f
                val dragPass = if (consumeDrag) PointerEventPass.Main else PointerEventPass.Initial
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startPos = down.position
                    val pointerId = down.id
                    val downUptime = SystemClock.uptimeMillis()
                    var hasDragged = false
                    var tensionTickFired = false

                    isPointerActive.value = true
                    reboundJob.value?.cancel()

                    val sz = pillSizePx.value
                    val isWide = sz.width > sz.height * 1.35f
                    val maxTravelPx = if (isWide) wideTravelPx else compactTravelPx
                    if (sz.width > 0 && sz.height > 0) {
                        touchNormX.floatValue = (startPos.x / sz.width.toFloat()).coerceIn(0.08f, 0.92f)
                        touchNormY.floatValue = (startPos.y / sz.height.toFloat()).coerceIn(0.08f, 0.92f)
                    } else {
                        touchNormX.floatValue = 0.5f
                        touchNormY.floatValue = 0.5f
                    }

                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        pressAnim.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 920f))
                    }

                    while (true) {
                        val event = awaitPointerEvent(dragPass)
                        val ch = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (ch.changedToUpIgnoreConsumed() || !ch.pressed) break

                        val dx = ch.position.x - startPos.x
                        val dy = ch.position.y - startPos.y
                        val dist = hypot(dx, dy)
                        if (hasDragged || dist > slopPx) {
                            hasDragged = true
                            if (consumeDrag) ch.consume()

                            val pullX = maxTravelPx * tanh((dx / softnessPx).toDouble()).toFloat()
                            val pullY = maxTravelPx * tanh((dy / softnessPx).toDouble()).toFloat()
                            val nx = (abs(pullX) / maxTravelPx).coerceIn(0f, 1f)
                            val ny = (abs(pullY) / maxTravelPx).coerceIn(0f, 1f)
                            val pullMag = hypot(nx, ny).coerceIn(0f, 1f)
                            val targetStretchX = nx * 0.115f - ny * 0.055f
                            val targetStretchY = ny * 0.115f - nx * 0.055f

                            touchNormX.floatValue = (0.5f + (pullX / maxTravelPx) * 0.36f).coerceIn(0.08f, 0.92f)
                            touchNormY.floatValue = (0.5f + (pullY / maxTravelPx) * 0.36f).coerceIn(0.08f, 0.92f)

                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragXAnim.snapTo(pullX)
                                dragYAnim.snapTo(pullY)
                                stretchXAnim.snapTo(targetStretchX)
                                stretchYAnim.snapTo(targetStretchY)
                            }

                            if (pullMag > 0.65f && !tensionTickFired) {
                                tensionTickFired = true
                                performInfinityHaptic(view, InfinityHapticKind.TICK)
                            }
                        }
                    }

                    isPointerActive.value = false
                    val shouldDwell = !hasDragged
                    val elapsed = SystemClock.uptimeMillis() - downUptime
                    reboundJob.value = scope.launch {
                        if (shouldDwell) {
                            val remain = 85L - elapsed
                            if (remain > 0L) delay(remain)
                        }
                        launch { dragXAnim.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 440f)) }
                        launch { dragYAnim.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 440f)) }
                        launch { stretchXAnim.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 440f)) }
                        launch { stretchYAnim.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 440f)) }
                        launch { pressAnim.animateTo(0f, spring(dampingRatio = 0.54f, stiffness = 480f)) }
                    }
                }
            }
        }
        .graphicsLayer {
            clip = false
            val p = pressAnim.value
            val isWidePill = size.width > size.height * 1.35f
            val basePressX = if (isWidePill) p * 0.042f else p * 0.055f
            val basePressY = if (isWidePill) -p * 0.068f else -p * 0.072f
            translationX = dragXAnim.value
            translationY = dragYAnim.value
            scaleX = (1f + (basePressX + stretchXAnim.value) * deformation).coerceIn(0.88f, 1.16f)
            scaleY = (1f + (basePressY + stretchYAnim.value) * deformation).coerceIn(0.86f, 1.16f)
            rotationZ = 0f
        }
        .drawWithContent {
            drawContent()
            if (!showReflection) return@drawWithContent
            val refTravelPx = (if (size.width > size.height * 1.35f) 7.dp else 9.dp).toPx().coerceAtLeast(1f)
            val dragPull = (hypot(dragXAnim.value, dragYAnim.value) / refTravelPx).coerceIn(0f, 1f)
            val bloom = maxOf(pressAnim.value, dragPull).coerceIn(0f, 1f)
            if (bloom > 0.005f) {
                val baseSheen = if (palette.isDark) Color.White else palette.foreground
                val sheenColor = if (hdr.uiHdrActive) {
                    baseSheen.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr)
                } else {
                    baseSheen
                }
                val sheenClear = sheenColor.hdrTransparent()
                val hotspot = Offset(size.width * touchNormX.floatValue, size.height * touchNormY.floatValue)
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipShapePath = Path().apply { addOutline(outline) }
                val peakWash = (if (palette.isDark) 0.13f else 0.08f) * bloom
                val peakRim = (if (palette.isDark) 0.24f else 0.14f) * bloom
                val radius = maxOf(size.width, size.height) * 0.72f

                clipPath(clipShapePath) {
                    drawOutline(
                        outline = outline,
                        brush = Brush.radialGradient(
                            colorStops = hdrGradientStops(
                                0.0f to sheenColor.copy(alpha = peakWash),
                                0.60f to sheenColor.copy(alpha = peakWash * 0.28f),
                                1.0f to sheenClear,
                            ),
                            center = hotspot,
                            radius = radius,
                        ),
                    )
                    drawOutline(
                        outline = outline,
                        brush = Brush.radialGradient(
                            colorStops = hdrGradientStops(
                                0.0f to sheenColor.copy(alpha = peakRim),
                                0.55f to sheenColor.copy(alpha = peakRim * 0.35f),
                                1.0f to sheenClear,
                            ),
                            center = hotspot,
                            radius = radius,
                        ),
                        style = Stroke(width = 0.75.dp.toPx()),
                    )
                }
            }
        }
}

/** Unified navigation motion used by destination and predictive-back transitions. */
object OxytocinNavMotion {
    private const val ENTER_MS = 260
    private const val EXIT_MS = 200
    private const val TAB_MS = 240

    fun screenEnter(): EnterTransition =
        fadeIn(tween(ENTER_MS, easing = InfinityMotion.EasePhysical)) +
            slideInVertically(tween(ENTER_MS, easing = InfinityMotion.EasePhysical)) { h ->
                (h * 0.045f).toInt()
            } +
            scaleIn(
                initialScale = 0.982f,
                animationSpec = tween(ENTER_MS, easing = InfinityMotion.EasePhysical),
            )

    fun screenExit(): ExitTransition =
        fadeOut(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) +
            slideOutVertically(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) { h ->
                -(h * 0.024f).toInt()
            } +
            scaleOut(targetScale = 0.982f, animationSpec = tween(EXIT_MS, easing = InfinityMotion.EaseExit))

    fun popEnter(): EnterTransition =
        fadeIn(tween(220, easing = InfinityMotion.EasePhysical)) +
            slideInVertically(tween(220, easing = InfinityMotion.EasePhysical)) { h ->
                -(h * 0.022f).toInt()
            } +
            scaleIn(initialScale = 0.984f, animationSpec = tween(220, easing = InfinityMotion.EasePhysical))

    fun popExit(): ExitTransition =
        fadeOut(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) +
            slideOutVertically(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) { h ->
                (h * 0.045f).toInt()
            } +
            scaleOut(targetScale = 0.982f, animationSpec = tween(EXIT_MS, easing = InfinityMotion.EaseExit))

    fun horizontalEnter(fromLeft: Boolean): EnterTransition {
        val sign = if (fromLeft) -1 else 1
        return fadeIn(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) +
            slideInHorizontally(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) { w ->
                (w * 0.055f * sign).toInt()
            } +
            scaleIn(initialScale = 0.988f, animationSpec = tween(TAB_MS, easing = InfinityMotion.EasePhysical))
    }

    fun horizontalExit(toRight: Boolean): ExitTransition {
        val sign = if (toRight) 1 else -1
        return fadeOut(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) +
            slideOutHorizontally(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) { w ->
                (w * 0.055f * sign).toInt()
            } +
            scaleOut(targetScale = 0.988f, animationSpec = tween(TAB_MS, easing = InfinityMotion.EasePhysical))
    }
}

/** Text settles alongside the platform-managed dialog or sheet entrance. */
@Composable
internal fun OxytocinOverlayTextMotion(content: @Composable () -> Unit) {
    val reveal = remember { Animatable(0.12f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, InfinityMotion.readingTween()) }
    CompositionLocalProvider(LocalTabTitleReveal provides reveal.asState(), content = content)
}

/**
 * Directional vertical motion-blur settle paired with title text blur for pushed destinations.
 */
@Composable
fun OxytocinScreenBlurReveal(
    revealKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalOxytocinReducedMotion.current
    val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(1f, tween(durationMillis = 210, easing = InfinityMotion.EasePhysical))
        }
    }
    CompositionLocalProvider(LocalTabTitleReveal provides reveal.asState()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    val unsettled = (1f - reveal.value).coerceIn(0f, 1f)
                    val blurPx = if (!reducedMotion && unsettled > 0.02f) {
                        unsettled * 2.4.dp.toPx()
                    } else 0f
                    renderEffect = if (blurPx > 0.25f) {
                        OxytocinMotionBlurCache.isotropicClamp(blurPx)
                    } else null
                },
        ) {
            content()
        }
    }
}

/** True when a full-screen overlay (such as the expanded player) occludes the underlying host content. */
internal val LocalHostOverlayOccluded = compositionLocalOf { false }
