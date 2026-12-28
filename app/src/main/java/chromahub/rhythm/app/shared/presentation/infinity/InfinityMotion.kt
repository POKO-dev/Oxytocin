/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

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
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP,
    ): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val ax = abs(radiusXPx)
        val ay = abs(radiusYPx)
        if (max(ax, ay) < OxytocinMotionBlurPolicy.MIN_VISIBLE_BLUR_PX) return null

        val isDecal = tileMode == Shader.TileMode.DECAL
        // Keep a dominant-axis quantized cache with a safe 0.5px minor axis (Skia-safe on Adreno/Mali).
        if (ax >= ay * 1.45f) {
            val step = OxytocinMotionBlurPolicy.quantizeBlurStep(ax, maxPx = 14f)
            if (step <= 0) return null
            val cache = if (isDecal) decalDirX else clampDirX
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
            val cache = if (isDecal) decalDirY else clampDirY
            synchronized(cache) {
                cache[step]?.let { return it }
                val ry = step * OxytocinMotionBlurPolicy.STEP_PX
                return RenderEffect.createBlurEffect(0.5f, ry, tileMode)
                    .asComposeRenderEffect()
                    .also { cache[step] = it }
            }
        }
        val iso = max(ax, ay)
        return if (isDecal) isotropicDecal(iso) else isotropicClamp(iso)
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
 * Applies calibrated active press compression. When Enhanced Textures is enabled,
 * engages elastic rubber squish-and-rebound physics.
 */
fun Modifier.infinityPress(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    pressedScale: Float = InfinityMotion.PRESS_SCALE,
): Modifier = composed {
    if (!enabled) return@composed this
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val enhancedRubber = LocalEnhancedTexturesEnabled.current
    val scaleX by animateFloatAsState(
        targetValue = when {
            !pressed -> 1f
            enhancedRubber -> 1.022f
            else -> pressedScale
        },
        animationSpec = if (enhancedRubber) InfinityMotion.rubberPressSpring() else InfinityMotion.pressSpring(),
        label = "infinity_press_scale_x",
    )
    val scaleY by animateFloatAsState(
        targetValue = when {
            !pressed -> 1f
            enhancedRubber -> 0.935f
            else -> pressedScale
        },
        animationSpec = if (enhancedRubber) InfinityMotion.rubberPressSpring() else InfinityMotion.pressSpring(),
        label = "infinity_press_scale_y",
    )
    this.graphicsLayer {
        this.scaleX = scaleX
        this.scaleY = scaleY
    }
}

/** Unified navigation motion used by destination and predictive-back transitions. */
object OxytocinNavMotion {
    private const val ENTER_MS = 260
    private const val EXIT_MS = 180
    private const val TAB_MS = 260

    fun screenEnter(): EnterTransition =
        fadeIn(tween(ENTER_MS, easing = InfinityMotion.EasePhysical)) +
            slideInVertically(tween(ENTER_MS, easing = InfinityMotion.EasePhysical)) { h ->
                (h * 0.032f).toInt()
            } +
            scaleIn(
                initialScale = 0.986f,
                animationSpec = tween(ENTER_MS, easing = InfinityMotion.EasePhysical),
            )

    fun screenExit(): ExitTransition =
        fadeOut(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) +
            scaleOut(targetScale = 0.986f, animationSpec = tween(EXIT_MS, easing = InfinityMotion.EaseExit))

    fun popEnter(): EnterTransition =
        fadeIn(tween(220, easing = InfinityMotion.EasePhysical)) +
            scaleIn(initialScale = 0.986f, animationSpec = tween(220, easing = InfinityMotion.EasePhysical))

    fun popExit(): ExitTransition =
        fadeOut(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) +
            slideOutVertically(tween(EXIT_MS, easing = InfinityMotion.EaseExit)) { h ->
                (h * 0.032f).toInt()
            } +
            scaleOut(targetScale = 0.986f, animationSpec = tween(EXIT_MS, easing = InfinityMotion.EaseExit))

    fun horizontalEnter(fromLeft: Boolean): EnterTransition {
        val sign = if (fromLeft) -1 else 1
        return fadeIn(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) +
            slideInHorizontally(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) { w ->
                (w * 0.035f * sign).toInt()
            }
    }

    fun horizontalExit(toRight: Boolean): ExitTransition {
        val sign = if (toRight) 1 else -1
        return fadeOut(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) +
            slideOutHorizontally(tween(TAB_MS, easing = InfinityMotion.EasePhysical)) { w ->
                (w * 0.035f * sign).toInt()
            }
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
 * Clean passthrough wrapper so NavHost's single [OxytocinNavMotion] owns 100% of screen transitions
 * without triggering a conflicting exit-jump animation when `currentRoute` updates.
 */
@Composable
fun OxytocinScreenBlurReveal(
    revealKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
    }
}

/** True when a full-screen overlay (such as the expanded player) occludes the underlying host content. */
internal val LocalHostOverlayOccluded = compositionLocalOf { false }
