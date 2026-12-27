/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

private const val GLOW_STOP_COUNT = 24

private const val HEADER_GLOW_SHADER_SOURCE = """
uniform float2 resolution;
uniform float4 leftCol;
uniform float4 rightCol;
uniform float intensity;
uniform float beatBoost;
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

    // Wide overlapping smooth Gaussian aurora lobes — zero concentric rings or hard edges
    float2 dL = float2((uv.x - 0.16) * aspect * 0.54, uv.y * 1.18);
    float2 dR = float2((uv.x - 0.84) * aspect * 0.56, uv.y * 1.24);
    float spread = 1.0 + beatBoost * 0.16;
    float wL = exp(-dot(dL, dL) * (1.95 / spread));
    float wR = exp(-dot(dR, dR) * (2.15 / spread)) * 0.88;

    // Gentle vertical and side dissolve into pure transparent background well before edges
    float vFade = pow(1.0 - smoothstep(0.18, 0.94, uv.y), 1.35);
    float hFade = smoothstep(0.0, 0.08, uv.x) * (1.0 - smoothstep(0.92, 1.0, uv.x));
    float envL = wL * vFade;
    float envR = wR * vFade;
    float coverage = clamp((envL + envR) * hFade * intensity, 0.0, 1.0);

    float wSum = max(envL + envR, 0.0001);
    float3 col = max((leftCol.rgb * envL + rightCol.rgb * envR) / wSum, float3(0.0));

    // Convert to linear light before tone mapping, HDR headroom scaling, and gamut lift
    float3 lin = pow(max(col, float3(0.0)), float3(2.2));

    if (toneMode > 0.5 && toneMode < 1.5) {
        lin = pow(max(lin, float3(0.0)), float3(1.10));
    } else if (toneMode >= 1.5) {
        float luma = dot(lin, float3(0.2126, 0.7152, 0.0722));
        lin = max(mix(float3(luma), lin, 1.12), float3(0.0));
    }

    // Calibrated subtle HDR core lift so Haze blur layers never clip dark tones into neon blotches
    float safeGain = 1.0 + min(max(hdrGain - 1.0, 0.0), 1.8) * 0.38;
    float coreWeight = smoothstep(0.15, 0.85, coverage);
    lin *= mix(1.0, safeGain * (1.0 + beatBoost * 0.12), coreWeight);

    // Conservative wide-gamut expansion kept non-negative for clean Haze compositing
    if (wideChroma > 1.001) {
        float safeChroma = min(wideChroma, 1.12);
        float cMax = max(lin.r, max(lin.g, lin.b));
        float cMin = min(lin.r, min(lin.g, lin.b));
        if ((cMax - cMin) > 0.015) {
            float lumaC = dot(lin, float3(0.2126, 0.7152, 0.0722));
            lin = max(mix(float3(lumaC), lin, safeChroma), float3(0.0));
        }
    }

    col = pow(max(lin, float3(0.0)), float3(1.0 / 2.2));
    if (hdrGain <= 1.005) {
        col = clamp(col, float3(0.0), float3(1.0));
    } else {
        col = min(max(col, float3(0.0)), float3(1.85));
    }

    // Adreno-safe triangular-PDF Interleaved Gradient Noise dithering
    float outAlpha = coverage;
    if (ditherScale > 0.0) {
        float dither = (ign(fragCoord) + ign(fragCoord + float2(7.0, 13.0)) - 1.0) * ditherScale;
        col = max(col + dither, float3(0.0));
        outAlpha = clamp(coverage + dither * 0.35 * smoothstep(0.0, 0.10, coverage), 0.0, 1.0);
    }
    return half4(half3(col * outAlpha), half(outAlpha));
}
"""

/**
 * A soft, color-space-safe aurora glow drawn behind the screen header.
 * Uses a per-instance FP16 AGSL [RuntimeShader] on API 33+ for smooth linear-light HDR output and
 * Adreno-safe Interleaved Gradient Noise dithering, with a unified-color-space radial-gradient fallback below API 33.
 */
@Composable
fun InfinityAmbientHeaderGlow(
    modifier: Modifier = Modifier,
    leftColor: Color? = null,
    rightColor: Color? = null,
    depth: Dp = 280.dp,
    peakAlpha: Float = 0.24f,
    pulse: (() -> Float)? = null,
    visibility: () -> Float = { 1f },
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val animLeft by animateColorAsState(
        targetValue = leftColor ?: if (palette.isDark) Color(0xFF3E4A8F) else Color(0xFFAEB8F2),
        animationSpec = tween(680),
        label = "inf_glow_left",
    )
    val animRight by animateColorAsState(
        targetValue = rightColor ?: if (palette.isDark) Color(0xFF563268) else Color(0xFFD6B8E8),
        animationSpec = tween(680),
        label = "inf_glow_right",
    )
    val glowRole = if (hdr.contentHdrActive) OxytocinHdrRole.BACKDROP else OxytocinHdrRole.UI_GLOW

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember {
            runCatching { RuntimeShader(HEADER_GLOW_SHADER_SOURCE) }.getOrNull()
        }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            Spacer(
                modifier = modifier
                    .height(depth)
                    .drawWithCache {
                        val width = size.width
                        val height = size.height
                        if (width <= 0f || height <= 0f) {
                            return@drawWithCache onDrawBehind {}
                        }
                        onDrawBehind {
                            val vis = visibility().coerceIn(0f, 1f)
                            val p = pulse?.invoke()?.coerceIn(0f, 1f) ?: 0f
                            val effectiveIntensity = if (pulse != null) {
                                (vis * (0.14f + p * 0.28f)).coerceIn(0f, 0.44f)
                            } else {
                                (vis * peakAlpha).coerceIn(0f, 1f)
                            }
                            if (effectiveIntensity <= 0.002f) return@onDrawBehind

                            val gain = if (hdr.uiHdrActive) hdr.linearExposureFor(glowRole) else 1f
                            shader.setFloatUniform("resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
                            shader.setFloatUniform("leftCol", animLeft.red, animLeft.green, animLeft.blue, animLeft.alpha)
                            shader.setFloatUniform("rightCol", animRight.red, animRight.green, animRight.blue, animRight.alpha)
                            shader.setFloatUniform("intensity", effectiveIntensity)
                            shader.setFloatUniform("beatBoost", if (pulse != null) p else 0f)
                            shader.setFloatUniform("hdrGain", gain)
                            shader.setFloatUniform("wideChroma", if (hdr.uiHdrActive) hdr.wideGamutChromaScale else 1f)
                            shader.setFloatUniform("toneMode", hdr.toneModeFloat)
                            shader.setFloatUniform("ditherScale", hdr.agslDitherScale)
                            drawRect(brush = brush)
                        }
                    },
            )
            return
        }
    }

    val resolvedLeft = if (hdr.uiHdrActive || hdr.twelveBitEnabled) {
        animLeft.toOxytocinHdrRole(glowRole, hdr)
    } else {
        animLeft
    }
    val resolvedRight = if (hdr.uiHdrActive || hdr.twelveBitEnabled) {
        animRight.toOxytocinHdrRole(glowRole, hdr)
    } else {
        animRight
    }

    Spacer(
        modifier = modifier
            .height(depth)
            .graphicsLayer {
                val vis = visibility().coerceIn(0f, 1f)
                val p = pulse?.invoke()?.coerceIn(0f, 1f)
                alpha = if (p != null) (vis * (0.12f + p * 0.52f)).coerceIn(0f, 0.72f)
                    else (vis * peakAlpha).coerceIn(0f, 1f)
                val scale = 1f + (p ?: 0f) * 0.16f
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                fun stops(color: Color, intensity: Float): Array<Pair<Float, Color>> {
                    val raw = Array(GLOW_STOP_COUNT) { index ->
                        val position = index.toFloat() / (GLOW_STOP_COUNT - 1)
                        val remaining = 1f - position
                        val smooth = remaining * remaining * (3f - 2f * remaining)
                        position to color.copy(alpha = color.alpha * intensity * smooth)
                    }
                    return hdrGradientStops(*raw)
                }
                val radius = max(1f, max(size.width * 0.72f, size.height))
                val left = Brush.radialGradient(
                    colorStops = stops(resolvedLeft, 1f),
                    center = Offset(size.width * 0.14f, 0f),
                    radius = radius,
                )
                val right = Brush.radialGradient(
                    colorStops = stops(resolvedRight, 0.88f),
                    center = Offset(size.width * 0.88f, 0f),
                    radius = radius,
                )
                onDrawBehind {
                    drawRect(left)
                    drawRect(right)
                }
            },
    )
}
