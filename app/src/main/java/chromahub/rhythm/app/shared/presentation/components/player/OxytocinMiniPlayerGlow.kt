/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.graphics.RuntimeShader
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole

private const val SUPER_ISLAND_GLOW_AGSL = """
uniform float2 resolution;
uniform float4 colLeft;
uniform float4 colCenter;
uniform float4 colRight;
uniform float intensity;
uniform float drift;
uniform float pulse;
uniform float isDark;
uniform float hdrGain;
uniform float wideChroma;
uniform float toneMode;
uniform float ditherScale;

float ign(float2 p) {
    return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715))));
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(resolution, float2(1.0));
    float aspect = resolution.x / max(resolution.y, 1.0);

    // Smoked translucent top band keeping title, artist, and controls razor sharp
    float lowerBias = smoothstep(0.08, 0.96, uv.y);
    float sideBoost = smoothstep(0.32, 0.0, uv.x) * 0.55 + smoothstep(0.68, 1.0, uv.x) * 0.45;

    // Three deeply diffused, organically drifting artwork lobes inside the frosted glass
    float2 dL = float2((uv.x - (0.16 + drift * 0.04)) * aspect * 0.52, (uv.y - 0.92) * 1.15);
    float2 dC = float2((uv.x - (0.48 - drift * 0.03)) * aspect * 0.44, (uv.y - 1.02) * 1.08);
    float2 dR = float2((uv.x - (0.84 - drift * 0.04)) * aspect * 0.52, (uv.y - 0.90) * 1.18);

    float spread = 1.0 + pulse * 0.14;
    float wL = exp(-dot(dL, dL) * (1.85 / spread));
    float wC = exp(-dot(dC, dC) * (1.45 / spread)) * 0.88;
    float wR = exp(-dot(dR, dR) * (1.95 / spread)) * 0.92;
    float wSum = max(wL + wC + wR, 0.0001);

    float3 rawMix = (colLeft.rgb * wL + colCenter.rgb * wC + colRight.rgb * wR) / wSum;
    float field = clamp((wL + wC + wR) * (0.48 + 0.52 * lowerBias) * (0.78 + 0.22 * sideBoost), 0.0, 1.0);

    // Subtle deep smoked glass tint under the upper edge for Xiaomi Super Island depth
    float smokeAlpha = isDark > 0.5 ? (1.0 - lowerBias) * 0.36 : 0.0;
    float outAlpha = clamp(max(field * intensity, smokeAlpha * intensity), 0.0, 0.92);

    float3 col = max(rawMix, float3(0.0));
    float3 lin = pow(col, float3(2.2));

    if (toneMode > 0.5 && toneMode < 1.5) {
        lin = pow(max(lin, float3(0.0)), float3(1.10));
    } else if (toneMode >= 1.5) {
        float luma = dot(lin, float3(0.2126, 0.7152, 0.0722));
        lin = max(mix(float3(luma), lin, 1.16), float3(0.0));
    }

    // Calibrated linear-light HDR boost kept clean inside the glass interior
    float safeGain = 1.0 + min(max(hdrGain - 1.0, 0.0), 2.2) * 0.48;
    float coreWeight = smoothstep(0.20, 0.90, field);
    lin *= mix(1.0, safeGain * (1.0 + pulse * 0.14), coreWeight);

    // Real wide-gamut richness without clipping or shifting dark hues green
    if (wideChroma > 1.001) {
        float safeChroma = min(wideChroma, 1.14);
        float cMax = max(lin.r, max(lin.g, lin.b));
        float cMin = min(lin.r, min(lin.g, lin.b));
        if ((cMax - cMin) > 0.015) {
            float lumaC = dot(lin, float3(0.2126, 0.7152, 0.0722));
            lin = max(mix(float3(lumaC), lin, safeChroma), float3(0.0));
        }
    }

    // Darken the smoky upper veil so white typography stays effortlessly crisp
    float colorMask = clamp(field * (0.28 + 0.72 * lowerBias), 0.0, 1.0);
    float3 smokeCol = isDark > 0.5 ? float3(0.018, 0.020, 0.028) : float3(0.95, 0.96, 0.98);
    float3 finalLin = mix(smokeCol, lin, colorMask);

    float3 outCol = pow(max(finalLin, float3(0.0)), float3(1.0 / 2.2));
    if (hdrGain <= 1.005) {
        outCol = clamp(outCol, float3(0.0), float3(1.0));
    } else {
        outCol = min(max(outCol, float3(0.0)), float3(2.1));
    }

    if (ditherScale > 0.0) {
        float dither = (ign(fragCoord) + ign(fragCoord + float2(7.0, 13.0)) - 1.0) * ditherScale;
        outCol = max(outCol + dither, float3(0.0));
    }

    return half4(half3(outCol * outAlpha), half(outAlpha));
}
"""

/**
 * Xiaomi HyperOS Super Island-inspired smoked frosted glass with deeply diffused
 * multi-tone blurred artwork colors glowing organically inside the mini-player bar.
 * Remains strictly OFF by default (`AppSettings.miniPlayerGlow`).
 */
@Composable
internal fun BoxScope.OxytocinMiniPlayerGlow(
    artwork: Uri?,
    isPlaying: Boolean,
    visible: Boolean = true,
) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings.getInstance(context) }
    val enabled by settings.miniPlayerGlow.collectAsState()
    val enableFade by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = InfinityMotion.EasePhysical),
        label = "super_island_glow_toggle",
    )
    if (enableFade <= 0.002f) return

    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val isActive = isPlaying && visible && enabled
    val bpmPulse by rememberBpmGlowPulse(isPlaying = isPlaying, active = visible && enabled)
    val playEnergy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.42f,
        animationSpec = tween(durationMillis = 520, easing = InfinityMotion.EasePhysical),
        label = "super_island_play_energy",
    )
    val glowDrift = if (isActive) {
        rememberInfiniteTransition(label = "super_island_drift").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4_200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "super_island_drift_value",
        )
    } else null

    val living = key(artwork) { rememberLivingAmbientPalette(artwork) }
    val (rawLeft, rawCenter, rawRight) = remember(living, palette.accent) {
        val (primary, secondary) = living.coverGlowColors ?: (living.seamLeft to living.seamRight)
        val mid = living.accent
        Triple(
            normalizeIslandTone(primary, if (palette.isDark) 0.40f else 0.56f, 0.72f),
            normalizeIslandTone(mid, if (palette.isDark) 0.34f else 0.52f, 0.68f),
            normalizeIslandTone(secondary, if (palette.isDark) 0.42f else 0.58f, 0.74f),
        )
    }

    val targetLeft = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawLeft.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawLeft
    val targetCenter = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawCenter.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawCenter
    val targetRight = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawRight.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawRight

    val animLeft by animateHdrColorAsState(
        targetValue = targetLeft,
        animationSpec = tween(durationMillis = 560, easing = InfinityMotion.EasePhysical),
        label = "super_island_left",
    )
    val animCenter by animateHdrColorAsState(
        targetValue = targetCenter,
        animationSpec = tween(durationMillis = 620, easing = InfinityMotion.EasePhysical),
        label = "super_island_center",
    )
    val animRight by animateHdrColorAsState(
        targetValue = targetRight,
        animationSpec = tween(durationMillis = 580, easing = InfinityMotion.EasePhysical),
        label = "super_island_right",
    )

    val smoothLeft by androidx.compose.animation.animateColorAsState(
        targetValue = rawLeft,
        animationSpec = tween(durationMillis = 560, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_left",
    )
    val smoothCenter by androidx.compose.animation.animateColorAsState(
        targetValue = rawCenter,
        animationSpec = tween(durationMillis = 620, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_center",
    )
    val smoothRight by androidx.compose.animation.animateColorAsState(
        targetValue = rawRight,
        animationSpec = tween(durationMillis = 580, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_right",
    )

    val rimColor = if (hdr.uiHdrActive) {
        smoothCenter.copy(alpha = if (palette.isDark) 0.24f else 0.16f).toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr)
    } else {
        smoothCenter.copy(alpha = if (palette.isDark) 0.20f else 0.14f)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { runCatching { RuntimeShader(SUPER_ISLAND_GLOW_AGSL) }.getOrNull() }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val corner = 28.dp.toPx()
                        val strokePx = 0.75.dp.toPx()
                        val rimStops = hdrGradientStops(
                            0f to rimColor.copy(alpha = rimColor.alpha * 1.15f),
                            0.55f to rimColor.copy(alpha = rimColor.alpha * 0.42f),
                            1f to rimColor.copy(alpha = rimColor.alpha * 0.90f),
                        )
                        val rimBrush = Brush.verticalGradient(colorStops = rimStops)
                        onDrawBehind {
                            if (size.minDimension <= 0f) return@onDrawBehind
                            val pulse = if (isPlaying) bpmPulse.coerceIn(0f, 1f) else 0f
                            val drift = glowDrift?.value ?: 0f
                            val strength = ((0.42f + playEnergy * 0.28f + pulse * 0.12f) * enableFade).coerceIn(0f, 0.86f)
                            val hdrGain = if (hdr.uiHdrActive) hdr.linearExposureFor(OxytocinHdrRole.UI_GLOW) else 1f
                            shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                            shader.setFloatUniform("colLeft", smoothLeft.red, smoothLeft.green, smoothLeft.blue, 1f)
                            shader.setFloatUniform("colCenter", smoothCenter.red, smoothCenter.green, smoothCenter.blue, 1f)
                            shader.setFloatUniform("colRight", smoothRight.red, smoothRight.green, smoothRight.blue, 1f)
                            shader.setFloatUniform("intensity", strength)
                            shader.setFloatUniform("drift", drift)
                            shader.setFloatUniform("pulse", pulse)
                            shader.setFloatUniform("isDark", if (palette.isDark) 1f else 0f)
                            shader.setFloatUniform("hdrGain", hdrGain)
                            shader.setFloatUniform("wideChroma", if (hdr.uiHdrActive) hdr.wideGamutChromaScale else 1f)
                            shader.setFloatUniform("toneMode", hdr.toneModeFloat)
                            shader.setFloatUniform("ditherScale", hdr.agslDitherScale)
                            drawRoundRect(
                                brush = brush,
                                cornerRadius = CornerRadius(corner, corner),
                            )
                            drawRoundRect(
                                brush = rimBrush,
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = strokePx),
                                alpha = enableFade,
                            )
                        }
                    },
            )
            return
        }
    }

    // Smooth fallback below API 33 keeping unified color spaces
    Canvas(Modifier.matchParentSize()) {
        if (size.minDimension <= 0f) return@Canvas
        val pulse = if (isPlaying) bpmPulse.coerceIn(0f, 1f) else 0f
        val drift = glowDrift?.value ?: 0f
        val energy = ((0.30f + playEnergy * 0.24f + pulse * 0.14f) * enableFade).coerceIn(0f, 0.72f)
        val radius = size.width * 0.44f
        val lower = size.height * 0.96f
        val left = Offset(size.width * (0.20f + drift * 0.04f), lower)
        val center = Offset(size.width * (0.50f - drift * 0.03f), lower)
        val right = Offset(size.width * (0.82f - drift * 0.04f), lower)
        scale(scaleX = 1f, scaleY = (34f + pulse * 6f).dp.toPx() / radius, pivot = left) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = hdrGradientStops(
                        0f to animLeft.copy(alpha = energy),
                        0.55f to animLeft.copy(alpha = energy * 0.42f),
                        1f to animLeft.hdrTransparent(),
                    ),
                    center = left,
                    radius = radius,
                ),
                radius = radius,
                center = left,
            )
        }
        scale(scaleX = 1f, scaleY = (38f + pulse * 8f).dp.toPx() / radius, pivot = center) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = hdrGradientStops(
                        0f to animCenter.copy(alpha = energy * 0.85f),
                        0.58f to animCenter.copy(alpha = energy * 0.36f),
                        1f to animCenter.hdrTransparent(),
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        scale(scaleX = 1f, scaleY = (32f + pulse * 6f).dp.toPx() / radius, pivot = right) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = hdrGradientStops(
                        0f to animRight.copy(alpha = energy * 0.90f),
                        0.55f to animRight.copy(alpha = energy * 0.38f),
                        1f to animRight.hdrTransparent(),
                    ),
                    center = right,
                    radius = radius,
                ),
                radius = radius,
                center = right,
            )
        }
    }
}

private fun normalizeIslandTone(color: Color, minLightness: Float, maxLightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = (hsl[1] * 0.92f).coerceIn(0.14f, 0.72f)
    hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
    return Color(ColorUtils.HSLToColor(hsl))
}
