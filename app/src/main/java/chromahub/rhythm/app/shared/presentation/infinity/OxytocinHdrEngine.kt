/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Window
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp as composeColorLerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import java.util.Locale
import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.min

/**
 * Calibrated luminance hierarchy roles for real FP16 extended-range scRGB (`ColorSpaces.ExtendedSrgb`)
 * rendering. Base backgrounds and body copy stay anchored at SDR (1.0x) so OLED contrast holds true.
 */
enum class OxytocinHdrRole {
    /** Tier 1: Frosted dock/rail lens puck and subtle glass chrome highlights. */
    GLASS_CHROME,

    /** Tier 2 subtle: Now Playing song title and emphasized foreground labels. */
    TEXT_EMPHASIS,

    /** Tier 2: Active dock tab, switches, sliders, accent buttons, hero play, scrubbers, EQ icon. */
    CONTROL_ACTIVE,

    /** Tier 3: Completed sung lyric words, active synced line, interlude dots, mini ticker, peek. */
    LYRIC_ACTIVE,

    /** Tier 3: Audio quality emblems, 3D Stage pill, Signal Path fidelity verdicts. */
    BADGE_ACCENT,

    /** Tier 3 peak: Actively sweeping lyric word and lyric shadow halo. */
    LYRIC_GLOW,

    /** Tier 4: Enhanced Textures curved optical glass rims (`oxytocinGlassSheen`). */
    SPECULAR_SHEEN,

    /** Tier 4: Button edge light, mini-player glow lobes, header aurora glow in UI_ONLY. */
    UI_GLOW,

    /** Content layer: Full-screen ambient backdrops & fluid shaders (EVERYTHING scope only). */
    BACKDROP,
}

/**
 * Unified real-hardware HDR & 10/12-bit wide-gamut configuration supplied via [LocalOxytocinHdrConfig].
 * HDR remains OFF by default until the user enables it in Experimental Labs.
 */
@Immutable
data class OxytocinHdrConfig(
    val enabled: Boolean = false,
    val presetMode: String = "BEST", // "BEST" or "CUSTOM"
    val scope: String = "EVERYTHING", // "UI_ONLY" or "EVERYTHING"
    val peakHeadroom: Float = 2.35f, // 1.2f..8.0f in CUSTOM mode
    val toneMapping: String = "VIVID", // "NATURAL", "CINEMA", "VIVID"
    val glowIntensity: Float = 0.85f, // 0f..1f
    val hdrLyricsAndBadges: Boolean = true,
    val twelveBitEnabled: Boolean = false,
    val colorGamut: String = "DISPLAY_P3", // "DISPLAY_P3", "BT2020", "EXTENDED_SRGB"
    val twelveBitDithering: Boolean = true,
    val displayHeadroom: Float = 2.45f, // live panel hdrSdrRatio (or default when unavailable)
    internal val contentHeadroomCeiling: Float? = null,
) {
    /** True whenever HDR window mode is active (UI chrome, lyrics, badges, glows, glass sheen). */
    val uiHdrActive: Boolean get() = enabled

    /** True only when HDR scope is set to `EVERYTHING` (backdrops, 3D stage, native HDR media). */
    val contentHdrActive: Boolean get() = enabled && scope == "EVERYTHING"

    /**
     * Effective linear HDR headroom budget used across both `UI_ONLY` and `EVERYTHING`.
     * - In `BEST` mode: tracks the display's full live `hdrSdrRatio` (1.5x..8.0x).
     * - In `CUSTOM` mode: tracks the user's configured [peakHeadroom] up to the panel cap.
     * No artificial `1.6x` clamp is placed on `UI_ONLY`.
     */
    val effectivePeakHeadroom: Float
        get() {
            if (!enabled) return 1f
            val liveMax = displayHeadroom.coerceIn(1.5f, 8.0f)
            val requested = if (presetMode == "BEST") {
                liveMax
            } else {
                peakHeadroom.coerceIn(1.2f, max(3.5f, liveMax))
            }
            return min(requested, contentHeadroomCeiling ?: requested)
        }

    /**
     * Android 15+ (`WindowManager.LayoutParams.desiredHdrHeadroom`) value:
     * - Disabled: `1.0f` (strict SDR).
     * - `BEST`: `0f` (official platform sentinel meaning no app cap — unlock full panel headroom).
     * - `CUSTOM`: [effectivePeakHeadroom].
     */
    val windowDesiredHdrHeadroom: Float
        get() = when {
            !enabled -> 1.0f
            presetMode == "BEST" -> 0f
            else -> effectivePeakHeadroom
        }

    private val toneScale: Float
        get() = when (toneMapping) {
            "CINEMA" -> 0.72f
            "VIVID" -> 1.12f
            else -> 0.92f
        }

    private val brightnessScale: Float
        get() = 0.45f + 0.55f * glowIntensity.coerceIn(0f, 1f)

    /**
     * Returns the direct linear-light luminance exposure multiplier (`>= 1.0f`) for [role],
     * calibrated cleanly against [effectivePeakHeadroom] so base UI remains anchored at SDR.
     */
    fun linearExposureFor(role: OxytocinHdrRole): Float {
        if (!uiHdrActive) return 1f
        val peak = effectivePeakHeadroom
        val hb = (peak - 1f).coerceAtLeast(0f)
        if (hb <= 0.001f) return 1f
        val shaped = hb * toneScale * brightnessScale
        return when (role) {
            OxytocinHdrRole.GLASS_CHROME -> (1f + shaped * 0.18f).coerceIn(1f, min(1.65f, peak))
            OxytocinHdrRole.TEXT_EMPHASIS -> (1f + shaped * 0.24f).coerceIn(1f, min(1.85f, peak))
            OxytocinHdrRole.CONTROL_ACTIVE -> (1f + shaped * 0.42f).coerceIn(1f, min(2.40f, peak))
            OxytocinHdrRole.LYRIC_ACTIVE -> (1f + shaped * 0.55f).coerceIn(1f, min(2.85f, peak))
            OxytocinHdrRole.BADGE_ACCENT -> (1f + shaped * 0.58f).coerceIn(1f, min(3.00f, peak))
            OxytocinHdrRole.LYRIC_GLOW -> (1f + shaped * 0.78f).coerceIn(1f, min(3.60f, peak))
            OxytocinHdrRole.SPECULAR_SHEEN -> (1f + shaped * 0.88f).coerceIn(1f, min(4.20f, peak))
            OxytocinHdrRole.UI_GLOW -> (1f + shaped * 0.92f).coerceIn(1f, min(4.50f, peak))
            OxytocinHdrRole.BACKDROP -> {
                if (!contentHdrActive) 1f
                else (1f + hb * 0.85f * toneScale).coerceIn(1f, min(4.00f, peak))
            }
        }
    }

    /** Linear gamut chroma expansion factor applied only to saturated colors when 12-bit is active. */
    val wideGamutChromaScale: Float
        get() {
            if (!twelveBitEnabled) return 1f
            val gamutReach = when (colorGamut) {
                "BT2020" -> 1.28f
                "EXTENDED_SRGB" -> 1.18f
                else -> 1.14f // DISPLAY_P3
            }
            val toneChroma = when (toneMapping) {
                "CINEMA" -> 0.95f
                "VIVID" -> 1.10f
                else -> 1.0f
            }
            return (gamutReach * toneChroma).coerceIn(0.95f, 1.45f)
        }

    /** Optical specular linear gain for Enhanced Textures curved glass rims. */
    val effectiveSpecularGain: Float
        get() = linearExposureFor(OxytocinHdrRole.SPECULAR_SHEEN)

    /** Luminous HDR backdrop linear gain for float AGSL backdrops (1.0f in UI_ONLY). */
    val backdropHdrGain: Float
        get() = linearExposureFor(OxytocinHdrRole.BACKDROP)

    /** Dedicated HDR accent linear gain for active controls and lyrics. */
    val uiAccentHdrGain: Float
        get() = linearExposureFor(OxytocinHdrRole.CONTROL_ACTIVE)

    /** Tone-mapping curve selector passed into AGSL shaders (`0f = Natural`, `1f = Cinema`, `2f = Vivid`). */
    val toneModeFloat: Float
        get() = when (toneMapping) {
            "CINEMA" -> 1f
            "VIVID" -> 2f
            else -> 0f
        }

    /**
     * Triangular-PDF dither amplitude for AGSL shaders:
     * - `0f` when dithering is OFF (no forced noise).
     * - `1/1023` when 10/12-bit precision + dithering are enabled.
     * - `1/255` when dithering is enabled in standard 8-bit mode.
     */
    val agslDitherScale: Float
        get() = when {
            !twelveBitDithering -> 0f
            twelveBitEnabled -> 1f / 1023f
            else -> 1f / 255f
        }
}

val LocalOxytocinHdrConfig = compositionLocalOf { OxytocinHdrConfig() }

/**
 * Returns a fully transparent color guaranteed to share the exact same [ColorSpace]
 * as the receiver so Compose gradient builders never throw on mixed color spaces.
 */
fun Color.hdrTransparent(): Color = copy(alpha = 0f)

/**
 * Aligns all gradient stops into a single unified [ColorSpace] (using [ColorSpaces.ExtendedSrgb]
 * whenever any stop is outside sRGB) to eliminate Android `LinearGradient`/`RadialGradient` crashes.
 */
fun hdrGradientStops(vararg stops: Pair<Float, Color>): Array<Pair<Float, Color>> {
    if (stops.isEmpty()) return emptyArray()
    val targetSpace: ColorSpace = resolveUnifiedGradientSpace(stops.map { it.second })
    return Array(stops.size) { index ->
        val (pos, color) = stops[index]
        pos to color.convertSafely(targetSpace)
    }
}

/**
 * Aligns all gradient colors into a single unified [ColorSpace].
 */
fun hdrGradientColors(colors: List<Color>): List<Color> {
    if (colors.isEmpty()) return emptyList()
    val targetSpace: ColorSpace = resolveUnifiedGradientSpace(colors)
    return colors.map { it.convertSafely(targetSpace) }
}

private fun resolveUnifiedGradientSpace(colors: List<Color>): ColorSpace {
    val first = colors.first().colorSpace
    val allMatch = colors.all { it.colorSpace == first }
    if (allMatch) return first
    val needsExtended = colors.any { it.colorSpace == ColorSpaces.ExtendedSrgb || it.colorSpace == ColorSpaces.LinearExtendedSrgb }
    return if (needsExtended || colors.any { !it.colorSpace.isSrgb }) {
        ColorSpaces.ExtendedSrgb
    } else {
        ColorSpaces.Srgb
    }
}

private fun Color.convertSafely(target: ColorSpace): Color {
    if (colorSpace == target) return this
    return runCatching { convert(target) }.getOrDefault(this)
}

/** Player layers share the panel's current luminance ceiling, including in Custom mode. */
internal fun OxytocinHdrConfig.forPlayerRendering(): OxytocinHdrConfig =
    if (uiHdrActive) copy(contentHeadroomCeiling = displayHeadroom.coerceIn(1f, 8f)) else this

/** Keeps supporting text near diffuse white while giving primary labels room above it. */
internal fun Color.toPlayerSupportingText(config: OxytocinHdrConfig): Color =
    if (config.uiHdrActive) {
        val emphasis = config.linearExposureFor(OxytocinHdrRole.TEXT_EMPHASIS)
        toOxytocinHdrColor(gain = kotlin.math.sqrt(1f + (emphasis - 1f) * 0.24f), config = config)
    } else this

/**
 * Promotes a Compose [Color] using calibrated linear-light HDR exposure for [role]
 * and real wide-gamut chromaticity expansion preserved in [ColorSpaces.ExtendedSrgb].
 */
fun Color.toOxytocinHdrRole(
    role: OxytocinHdrRole,
    config: OxytocinHdrConfig,
): Color {
    if (!config.enabled && !config.twelveBitEnabled) return this
    val exposure = config.linearExposureFor(role)
    return promoteColorLinear(
        source = this,
        exposure = exposure,
        config = config,
    )
}

/**
 * Legacy helper preserved for existing callers. Scales luminance in linear light using
 * `gain * gain` capped by [OxytocinHdrConfig.effectivePeakHeadroom] (no `1.6x` UI_ONLY cap).
 */
fun Color.toOxytocinHdrColor(
    gain: Float = 1f,
    config: OxytocinHdrConfig,
): Color {
    if (!config.enabled && !config.twelveBitEnabled) return this
    val safeGain = gain.coerceAtLeast(1f)
    val exposure = if (config.enabled) {
        (safeGain * safeGain).coerceAtMost(config.effectivePeakHeadroom)
    } else {
        1f
    }
    return promoteColorLinear(
        source = this,
        exposure = exposure,
        config = config,
    )
}

private fun promoteColorLinear(
    source: Color,
    exposure: Float,
    config: OxytocinHdrConfig,
): Color = runCatching {
    val linearSpace = ColorSpaces.LinearExtendedSrgb
    val lin = source.convert(linearSpace)
    var r = lin.red
    var g = lin.green
    var b = lin.blue

    // Real wide-gamut expansion in linear light for saturated colors only (neutrals stay neutral).
    if (config.twelveBitEnabled) {
        val chroma = max(r, max(g, b)) - min(r, min(g, b))
        if (chroma > 0.03f) {
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val satBoost = config.wideGamutChromaScale
            r = luma + (r - luma) * satBoost
            g = luma + (g - luma) * satBoost
            b = luma + (b - luma) * satBoost
        }
    }

    val appliedExposure = if (config.enabled) exposure.coerceAtLeast(1f) else 1f
    if (appliedExposure > 1.001f) {
        r *= appliedExposure
        g *= appliedExposure
        b *= appliedExposure
    }

    val expanded = Color(
        red = r.coerceIn(linearSpace.getMinValue(0), linearSpace.getMaxValue(0)),
        green = g.coerceIn(linearSpace.getMinValue(1), linearSpace.getMaxValue(1)),
        blue = b.coerceIn(linearSpace.getMinValue(2), linearSpace.getMaxValue(2)),
        alpha = source.alpha,
        colorSpace = linearSpace,
    )

    val outOfSrgb = expanded.red < 0f || expanded.green < 0f || expanded.blue < 0f ||
        expanded.red > 1f || expanded.green > 1f || expanded.blue > 1f

    when {
        config.enabled || outOfSrgb || config.colorGamut == "EXTENDED_SRGB" ->
            expanded.convert(ColorSpaces.ExtendedSrgb)
        config.colorGamut == "BT2020" ->
            expanded.convert(ColorSpaces.Bt2020)
        else ->
            expanded.convert(ColorSpaces.DisplayP3)
    }
}.getOrDefault(source)

@Immutable
data class OxytocinDisplayHdrInfo(
    val supportedFormats: List<String>,
    val isWideColorGamut: Boolean,
    val hdrSdrRatio: Float?,
    val maxLuminanceNits: Float? = null,
) {
    val summaryText: String
        get() = buildList {
            if (supportedFormats.isNotEmpty()) {
                add(supportedFormats.joinToString(" · "))
            } else if (isWideColorGamut) {
                add("Wide Color display")
            } else {
                add("Standard SDR display")
            }
            if (hdrSdrRatio != null && hdrSdrRatio > 1.05f) {
                add(String.format(Locale.US, "up to %.1fx boost", hdrSdrRatio))
            } else if (maxLuminanceNits != null && maxLuminanceNits > 200f) {
                add(String.format(Locale.US, "%.0f nits peak", maxLuminanceNits))
            }
        }.joinToString(" · ")
}

/**
 * Queries real device display HDR formats, wide-color-gamut capability, peak luminance,
 * and API 34+ live headroom ratio.
 */
fun inspectDisplayHdrCapabilities(context: Context): OxytocinDisplayHdrInfo {
    return runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return@runCatching OxytocinDisplayHdrInfo(emptyList(), false, null, null)

        val caps = display.hdrCapabilities
        val types = caps?.supportedHdrTypes ?: IntArray(0)
        val formats = buildList {
            for (t in types) {
                when (t) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> add("Dolby Vision")
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> add("HDR10+")
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> add("HDR10")
                    Display.HdrCapabilities.HDR_TYPE_HLG -> add("HLG")
                }
            }
        }.distinct()

        val wideGamut = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { display.isWideColorGamut }.getOrDefault(false)
        } else false

        val ratio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                if (display.isHdrSdrRatioAvailable) display.hdrSdrRatio else null
            }.getOrNull()
        } else null

        val maxNits = runCatching {
            caps?.desiredMaxLuminance?.takeIf { it > 100f }
        }.getOrNull()

        OxytocinDisplayHdrInfo(
            supportedFormats = formats,
            isWideColorGamut = wideGamut,
            hdrSdrRatio = ratio,
            maxLuminanceNits = maxNits,
        )
    }.getOrDefault(OxytocinDisplayHdrInfo(emptyList(), false, null, null))
}

/**
 * Observes live display HDR capabilities and API 34+ `hdrSdrRatio` changes so headroom
 * tracks ambient brightness / OLED boost in real time.
 */
@Composable
fun rememberLiveDisplayHdrInfo(context: Context): OxytocinDisplayHdrInfo {
    var info by remember(context) { mutableStateOf(inspectDisplayHdrCapabilities(context)) }
    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        var listener: Consumer<Display>? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && display != null) {
            val cb = Consumer<Display> { updated ->
                val updatedRatio = runCatching {
                    if (updated.isHdrSdrRatioAvailable) updated.hdrSdrRatio else null
                }.getOrNull()
                if (updatedRatio != info.hdrSdrRatio) {
                    info = info.copy(hdrSdrRatio = updatedRatio)
                }
            }
            val registered = runCatching {
                display.registerHdrSdrRatioChangedListener(context.mainExecutor, cb)
                true
            }.getOrDefault(false)
            if (registered) listener = cb
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && display != null && listener != null) {
                runCatching { display.unregisterHdrSdrRatioChangedListener(listener) }
            }
        }
    }
    return info
}

/**
 * Applies hardware HDR swapchain color mode (FP16 extended-range scRGB via `COLOR_MODE_HDR`)
 * and Android 15+ `desiredHdrHeadroom` to any Android [Window].
 */
fun applyWindowHdrMode(window: Window?, config: OxytocinHdrConfig) {
    if (window == null) return
    runCatching {
        val targetColorMode = when {
            config.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                ActivityInfo.COLOR_MODE_HDR
            config.enabled || config.twelveBitEnabled ->
                ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
            else ->
                ActivityInfo.COLOR_MODE_DEFAULT
        }
        if (window.colorMode != targetColorMode) {
            window.colorMode = targetColorMode
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val lp = window.attributes
            val targetHeadroom = config.windowDesiredHdrHeadroom
            if (lp.desiredHdrHeadroom != targetHeadroom) {
                lp.desiredHdrHeadroom = targetHeadroom
                window.attributes = lp
            }
        }
    }
}

/**
 * Synchronizes the hosting dialog or modal bottom-sheet window with [LocalOxytocinHdrConfig]
 * so opening an overlay never drops SurfaceFlinger back to 8-bit SDR.
 */
@Composable
fun SyncDialogWindowHdrMode() {
    val hdr = LocalOxytocinHdrConfig.current
    val view = LocalView.current
    val resolveDialogWindow = {
        generateSequence(view.parent) { it.parent }
            .filterIsInstance<DialogWindowProvider>()
            .firstOrNull()
            ?.window
    }
    androidx.compose.runtime.SideEffect {
        applyWindowHdrMode(resolveDialogWindow(), hdr)
    }
    LaunchedEffect(
        view,
        hdr.enabled,
        hdr.presetMode,
        hdr.scope,
        hdr.peakHeadroom,
        hdr.twelveBitEnabled,
        hdr.displayHeadroom,
    ) {
        applyWindowHdrMode(resolveDialogWindow(), hdr)
    }
}

/**
 * HDR-safe linear-light interpolation in [ColorSpaces.LinearExtendedSrgb].
 * Avoids Compose's built-in Oklab `lerp` clamping luminance `> 1.0` or negative wide-gamut channels.
 */
fun hdrLerp(start: Color, stop: Color, fraction: Float): Color {
    if (start.colorSpace == ColorSpaces.Srgb && stop.colorSpace == ColorSpaces.Srgb) {
        return composeColorLerp(start, stop, fraction)
    }
    val t = fraction.coerceIn(0f, 1f)
    val linearSpace = ColorSpaces.LinearExtendedSrgb
    val a = start.convertSafely(linearSpace)
    val b = stop.convertSafely(linearSpace)
    val r = (a.red + (b.red - a.red) * t).coerceIn(linearSpace.getMinValue(0), linearSpace.getMaxValue(0))
    val g = (a.green + (b.green - a.green) * t).coerceIn(linearSpace.getMinValue(1), linearSpace.getMaxValue(1))
    val bl = (a.blue + (b.blue - a.blue) * t).coerceIn(linearSpace.getMinValue(2), linearSpace.getMaxValue(2))
    val alpha = (a.alpha + (b.alpha - a.alpha) * t).coerceIn(0f, 1f)
    return Color(r, g, bl, alpha, linearSpace).convertSafely(ColorSpaces.ExtendedSrgb)
}

/**
 * HDR-safe [TwoWayConverter] operating in [ColorSpaces.LinearExtendedSrgb] so animated
 * transitions preserve extended HDR luminance (`> 1.0`) and wide-gamut primaries.
 */
internal val HdrColorVectorConverter: TwoWayConverter<Color, AnimationVector4D> = TwoWayConverter(
    convertToVector = { color ->
        val lin = color.convertSafely(ColorSpaces.LinearExtendedSrgb)
        AnimationVector4D(lin.red, lin.green, lin.blue, lin.alpha)
    },
    convertFromVector = { vec ->
        val linearSpace = ColorSpaces.LinearExtendedSrgb
        val r = vec.v1.coerceIn(linearSpace.getMinValue(0), linearSpace.getMaxValue(0))
        val g = vec.v2.coerceIn(linearSpace.getMinValue(1), linearSpace.getMaxValue(1))
        val b = vec.v3.coerceIn(linearSpace.getMinValue(2), linearSpace.getMaxValue(2))
        val a = vec.v4.coerceIn(0f, 1f)
        val linColor = Color(r, g, b, a, linearSpace)
        linColor.convertSafely(ColorSpaces.ExtendedSrgb)
    },
)

/**
 * Drop-in HDR-safe replacement for `animateColorAsState` that interpolates in
 * [ColorSpaces.LinearExtendedSrgb] without clamping super-white luminance or wide-gamut primaries.
 */
@Composable
fun animateHdrColorAsState(
    targetValue: Color,
    animationSpec: AnimationSpec<Color> = spring(),
    label: String = "HdrColorAnimation",
): State<Color> = animateValueAsState(
    targetValue = targetValue,
    typeConverter = HdrColorVectorConverter,
    animationSpec = animationSpec,
    label = label,
)
