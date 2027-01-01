/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.RuntimeShader
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.infrastructure.service.player.automix.TagBpmReader
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.forPlayerRendering
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
uniform float panelPeak;
uniform float wideChroma;
uniform float toneMode;
uniform float ditherScale;

float ign(float2 p) {
    return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715))));
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(resolution, float2(1.0));

    // Fluid, seamlessly blended full-width light wash — no separated blobs or stripes.
    float driftWarp = sin(uv.y * 2.4 + drift * 2.2) * 0.04;
    float u = clamp(uv.x + drift * 0.07 + driftWarp, 0.0, 1.0);
    float pL = 0.5 + 0.5 * cos(clamp(u * 1.45, 0.0, 1.0) * 3.14159265);
    float pR = 0.5 + 0.5 * cos(clamp((1.0 - u) * 1.45, 0.0, 1.0) * 3.14159265);
    float pC = 0.55 + 0.45 * sin(u * 3.14159265);
    float wSum = max(pL + pC + pR, 0.0001);
    float3 rawMix = (colLeft.rgb * pL + colCenter.rgb * pC + colRight.rgb * pR) / wSum;

    // Beat-breathing upward wash anchored gently at the lower edge with soft horizontal taper.
    float edgeSoft = 0.86 + 0.14 * sin(uv.x * 3.14159265);
    float reach = mix(0.46, 0.65, clamp(pulse, 0.0, 1.0));
    float yFromBottom = 1.0 - uv.y;
    float verticalMask = 1.0 - smoothstep(0.0, reach, yFromBottom);
    float glowField = verticalMask * verticalMask * (3.0 - 2.0 * verticalMask) * edgeSoft;

    // Subtle smoked upper veil keeps title, artist, and controls crisp over bright covers.
    float smokeAlpha = isDark > 0.5 ? (1.0 - glowField) * 0.30 : 0.0;
    float outAlpha = clamp(max(glowField * intensity, smokeAlpha * intensity), 0.0, 0.82);

    float3 col = max(rawMix, float3(0.0));
    float3 lin = pow(col, float3(2.2));
    if (panelPeak > 0.0) {
        // Palette uniforms contain extended-sRGB code values.
        float3 decoded = pow((col + 0.055) / 1.055, float3(2.4));
        lin = mix(col / 12.92, decoded, step(float3(0.04045), col));
    }

    if (toneMode > 0.5 && toneMode < 1.5) {
        lin = pow(max(lin, float3(0.0)), float3(1.10));
    } else if (toneMode >= 1.5) {
        float luma = dot(lin, float3(0.2126, 0.7152, 0.0722));
        lin = max(mix(float3(luma), lin, 1.14), float3(0.0));
    }

    // Calibrated linear-light HDR bloom driven smoothly by the live beat envelope.
    float safeGain = 1.0 + min(max(hdrGain - 1.0, 0.0), 2.2) * 0.44;
    float beatBloom = 1.0 + clamp(pulse, 0.0, 1.0) * 0.22;
    float coreWeight = smoothstep(0.10, 0.90, glowField);
    lin *= mix(1.0, safeGain * beatBloom, coreWeight);

    if (wideChroma > 1.001) {
        float safeChroma = min(wideChroma, 1.12);
        float cMax = max(lin.r, max(lin.g, lin.b));
        float cMin = min(lin.r, min(lin.g, lin.b));
        if ((cMax - cMin) > 0.015) {
            float lumaC = dot(lin, float3(0.2126, 0.7152, 0.0722));
            lin = max(mix(float3(lumaC), lin, safeChroma), float3(0.0));
        }
    }

    float3 smokeCol = isDark > 0.5 ? float3(0.018, 0.020, 0.028) : float3(0.95, 0.96, 0.98);
    float3 finalLin = mix(smokeCol, lin, clamp(glowField * 1.18, 0.0, 1.0));

    if (panelPeak > 0.0) {
        // Bound linear RGB together so bright lobes retain the artwork's hue.
        float maxChannel = max(finalLin.r, max(finalLin.g, finalLin.b));
        finalLin *= min(1.0, panelPeak / max(maxChannel, 0.001));
        return half4(half3(fromLinearSrgb(finalLin) * outAlpha), half(outAlpha));
    }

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

@Composable
private fun rememberMusicVolumeFraction(context: Context): State<Float> {
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    fun readFraction(): Float {
        val am = audioManager ?: return 0.7f
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol).coerceIn(0f, 1f)
    }
    val rawVolume = remember { mutableFloatStateOf(readFraction()) }
    DisposableEffect(context, audioManager) {
        val appContext = context.applicationContext
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                rawVolume.floatValue = readFraction()
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val stream = intent?.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", AudioManager.STREAM_MUSIC)
                if (stream == AudioManager.STREAM_MUSIC) {
                    rawVolume.floatValue = readFraction()
                }
            }
        }
        runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                observer,
            )
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
        rawVolume.floatValue = readFraction()
        onDispose {
            runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }
    return animateFloatAsState(
        targetValue = rawVolume.floatValue,
        animationSpec = tween(durationMillis = 140, easing = InfinityMotion.EasePhysical),
        label = "super_island_volume_fraction",
    )
}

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
    trackId: String? = null,
    trackUri: Uri? = null,
) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings.getInstance(context) }
    val enabled by settings.miniPlayerGlow.collectAsState()
    val enableFadeState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = InfinityMotion.EasePhysical),
        label = "super_island_glow_toggle",
    )
    if (!enabled && enableFadeState.value <= 0.002f) return

    val occluded = chromahub.rhythm.app.shared.presentation.infinity.LocalHostOverlayOccluded.current
    val palette = InfinityTokens.palette()
    val windowHdr = LocalOxytocinHdrConfig.current
    val hdr = remember(windowHdr) { windowHdr.forPlayerRendering() }
    val isActive = isPlaying && visible && enabled && !occluded
    val taggedBpm by key(context, trackId, trackUri, enabled) {
        produceState<Float?>(initialValue = null) {
            if (enabled && trackUri != null && (trackUri.scheme == "content" || trackUri.scheme == "file")) {
                value = withContext(Dispatchers.IO) { TagBpmReader.readFromUri(context, trackUri).bpm }
            }
        }
    }
    val bpmPulseState = rememberBpmGlowPulse(
        isPlaying = isPlaying,
        active = visible && enabled && !occluded,
        followTrackBpm = true,
        trackId = trackId,
        taggedBpm = taggedBpm,
    )
    val volumeFractionState = rememberMusicVolumeFraction(context)
    val playEnergyState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.30f,
        animationSpec = tween(durationMillis = 480, easing = InfinityMotion.EasePhysical),
        label = "super_island_play_energy",
    )
    val glowDrift = if (isActive) {
        rememberInfiniteTransition(label = "super_island_drift").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4_800, easing = FastOutSlowInEasing),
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
            normalizeIslandTone(primary, if (palette.isDark) 0.38f else 0.56f, 0.70f),
            normalizeIslandTone(mid, if (palette.isDark) 0.34f else 0.52f, 0.66f),
            normalizeIslandTone(secondary, if (palette.isDark) 0.40f else 0.58f, 0.72f),
        )
    }

    val targetLeft = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawLeft.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawLeft
    val targetCenter = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawCenter.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawCenter
    val targetRight = if (hdr.uiHdrActive || hdr.twelveBitEnabled) rawRight.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else rawRight

    val animLeftState = animateHdrColorAsState(
        targetValue = targetLeft,
        animationSpec = tween(durationMillis = 560, easing = InfinityMotion.EasePhysical),
        label = "super_island_left",
    )
    val animCenterState = animateHdrColorAsState(
        targetValue = targetCenter,
        animationSpec = tween(durationMillis = 620, easing = InfinityMotion.EasePhysical),
        label = "super_island_center",
    )
    val animRightState = animateHdrColorAsState(
        targetValue = targetRight,
        animationSpec = tween(durationMillis = 580, easing = InfinityMotion.EasePhysical),
        label = "super_island_right",
    )

    val smoothLeftState = androidx.compose.animation.animateColorAsState(
        targetValue = rawLeft,
        animationSpec = tween(durationMillis = 560, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_left",
    )
    val smoothCenterState = androidx.compose.animation.animateColorAsState(
        targetValue = rawCenter,
        animationSpec = tween(durationMillis = 620, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_center",
    )
    val smoothRightState = androidx.compose.animation.animateColorAsState(
        targetValue = rawRight,
        animationSpec = tween(durationMillis = 580, easing = InfinityMotion.EasePhysical),
        label = "super_island_sdr_right",
    )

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
                        var cachedCenter = Color.Unspecified
                        var cachedRimBrush: Brush? = null
                        onDrawBehind {
                            if (size.minDimension <= 0f) return@onDrawBehind
                            val fade = enableFadeState.value
                            if (fade <= 0.002f) return@onDrawBehind
                            val pulse = if (isPlaying) bpmPulseState.value.coerceIn(0f, 1f) else 0f
                            val volFactor = (0.58f + 0.48f * volumeFractionState.value).coerceIn(0.58f, 1.06f)
                            val drift = glowDrift?.value ?: 0f
                            val strength = ((0.26f + playEnergyState.value * 0.16f + pulse * 0.22f) * volFactor * fade).coerceIn(0f, 0.82f)
                            val hdrGain = if (hdr.uiHdrActive) {
                                1f + (hdr.linearExposureFor(OxytocinHdrRole.UI_GLOW) - 1f) * volFactor
                            } else 1f
                            val sL = smoothLeftState.value
                            val sC = smoothCenterState.value
                            val sR = smoothRightState.value
                            shader.setFloatUniform("resolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                            shader.setFloatUniform("colLeft", sL.red, sL.green, sL.blue, 1f)
                            shader.setFloatUniform("colCenter", sC.red, sC.green, sC.blue, 1f)
                            shader.setFloatUniform("colRight", sR.red, sR.green, sR.blue, 1f)
                            shader.setFloatUniform("intensity", strength)
                            shader.setFloatUniform("drift", drift)
                            shader.setFloatUniform("pulse", pulse)
                            shader.setFloatUniform("isDark", if (palette.isDark) 1f else 0f)
                            shader.setFloatUniform("hdrGain", hdrGain)
                            shader.setFloatUniform("panelPeak", if (hdr.uiHdrActive) hdr.effectivePeakHeadroom else 0f)
                            shader.setFloatUniform("wideChroma", if (hdr.uiHdrActive) hdr.wideGamutChromaScale else 1f)
                            shader.setFloatUniform("toneMode", hdr.toneModeFloat)
                            shader.setFloatUniform("ditherScale", hdr.agslDitherScale)
                            drawRoundRect(
                                brush = brush,
                                cornerRadius = CornerRadius(corner, corner),
                            )
                            val rimBrush = if (cachedRimBrush != null && cachedCenter == sC) {
                                cachedRimBrush!!
                            } else {
                                val rimColor = if (hdr.uiHdrActive) {
                                    sC.copy(alpha = if (palette.isDark) 0.22f else 0.14f)
                                        .toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr)
                                } else {
                                    sC.copy(alpha = if (palette.isDark) 0.18f else 0.12f)
                                }
                                Brush.verticalGradient(
                                    colorStops = hdrGradientStops(
                                        0f to rimColor.copy(alpha = rimColor.alpha * 1.15f),
                                        0.55f to rimColor.copy(alpha = rimColor.alpha * 0.42f),
                                        1f to rimColor.copy(alpha = rimColor.alpha * 0.90f),
                                    ),
                                ).also {
                                    cachedCenter = sC
                                    cachedRimBrush = it
                                }
                            }
                            drawRoundRect(
                                brush = rimBrush,
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = strokePx),
                                alpha = fade,
                            )
                        }
                    },
            )
            return
        }
    }

    // Smooth blended wash fallback below API 33 keeping unified color spaces
    Canvas(Modifier.matchParentSize()) {
        if (size.minDimension <= 0f) return@Canvas
        val fade = enableFadeState.value
        if (fade <= 0.002f) return@Canvas
        val pulse = if (isPlaying) bpmPulseState.value.coerceIn(0f, 1f) else 0f
        val volFactor = (0.58f + 0.48f * volumeFractionState.value).coerceIn(0.58f, 1.06f)
        val energy = ((0.26f + playEnergyState.value * 0.16f + pulse * 0.22f) * volFactor * fade).coerceIn(0f, 0.82f)
        val corner = 28.dp.toPx()
        val aL = animLeftState.value
        val aC = animCenterState.value
        val aR = animRightState.value
        val horizBrush = Brush.horizontalGradient(
            colorStops = hdrGradientStops(
                0f to aL.copy(alpha = energy * 0.92f),
                0.35f to aC.copy(alpha = energy * 0.96f),
                0.65f to aC.copy(alpha = energy * 0.96f),
                1f to aR.copy(alpha = energy * 0.92f),
            ),
        )
        val vertVeil = Brush.verticalGradient(
            colorStops = hdrGradientStops(
                0f to Color.Transparent,
                (1f - (0.46f + 0.19f * pulse)).coerceIn(0.18f, 0.56f) to Color.White.copy(alpha = 0.08f + pulse * 0.11f),
                0.76f to Color.White.copy(alpha = 0.46f + pulse * 0.14f),
                1f to Color.White,
            ),
        )
        drawRoundRect(
            brush = horizBrush,
            cornerRadius = CornerRadius(corner, corner),
            alpha = 0.88f,
        )
        drawRoundRect(
            brush = vertVeil,
            cornerRadius = CornerRadius(corner, corner),
            alpha = (0.12f * (0.4f + 0.6f * pulse) * volFactor * fade).coerceIn(0f, 0.24f),
        )
    }
}

private fun normalizeIslandTone(color: Color, minLightness: Float, maxLightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = (hsl[1] * 0.92f).coerceIn(0.14f, 0.72f)
    hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
    return Color(ColorUtils.HSLToColor(hsl))
}
