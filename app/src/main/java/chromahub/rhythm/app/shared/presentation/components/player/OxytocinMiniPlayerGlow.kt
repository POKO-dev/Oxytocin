/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrColor
import kotlin.math.abs

/** Draws behind the controls inside the clip of the current mini-player card. */
@Composable
internal fun BoxScope.OxytocinMiniPlayerGlow(artwork: Uri?, isPlaying: Boolean) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings.getInstance(context) }
    val enabled by settings.miniPlayerGlow.collectAsState()
    if (!enabled) return
    val palette = InfinityTokens.palette()
    val bpmPulse by rememberBpmGlowPulse(isPlaying = isPlaying)
    val glowDrift = if (isPlaying) {
        rememberInfiniteTransition(label = "mini_player_glow").animateFloat(
            initialValue = -0.055f,
            targetValue = 0.055f,
            animationSpec = infiniteRepeatable(
                animation = tween(2_800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mini_player_glow_drift",
        )
    } else null
    val ambientColors = rememberLivingAmbientPalette(artwork)
    val hdr = LocalOxytocinHdrConfig.current
    val rawGlowColor = remember(artwork, ambientColors, palette.accent) {
        if (artwork == null) palette.accent else supplementalArtworkLight(ambientColors)
    }
    val rawGlowSeam = lerp(rawGlowColor, Color.White, 0.24f)
    val hdrGain = maxOf(hdr.uiAccentHdrGain, hdr.effectiveSpecularGain)
    val glowColor = if (hdr.uiHdrActive) {
        rawGlowColor.toOxytocinHdrColor(gain = hdrGain, config = hdr)
    } else {
        rawGlowColor
    }
    val glowSeam = if (hdr.uiHdrActive) {
        rawGlowSeam.toOxytocinHdrColor(gain = hdrGain, config = hdr).convert(glowColor.colorSpace)
    } else {
        rawGlowSeam
    }
    Canvas(Modifier.matchParentSize()) {
        if (size.minDimension > 0f) {
            val pulse = bpmPulse.coerceIn(0f, 1f)
            val drift = glowDrift?.value ?: 0f
            val hdrLift = if (hdr.uiHdrActive) 0.12f * hdr.glowIntensity else 0f
            val energy = (if (isPlaying) 0.35f + pulse * 0.43f + hdrLift else 0.18f + hdrLift)
                .coerceAtMost(0.92f)
            val radius = size.width * 0.35f
            val lowerEdge = size.height + 1.dp.toPx()
            val left = Offset(size.width * (0.33f + drift), lowerEdge)
            val right = Offset(size.width * (0.68f - drift), lowerEdge)
            scale(scaleX = 1f, scaleY = (17f + pulse * 7f).dp.toPx() / radius, pivot = left) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to glowColor.copy(alpha = energy),
                        0.42f to glowColor.copy(alpha = energy * 0.53f),
                        1f to glowColor.copy(alpha = 0f),
                        center = left,
                        radius = radius,
                    ),
                    radius = radius,
                    center = left,
                )
            }
            scale(scaleX = 1f, scaleY = (14f + pulse * 6f).dp.toPx() / radius, pivot = right) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to glowSeam.copy(alpha = energy * 0.78f),
                        0.48f to glowSeam.copy(alpha = energy * 0.32f),
                        1f to glowSeam.copy(alpha = 0f),
                        center = right,
                        radius = radius,
                    ),
                    radius = radius,
                    center = right,
                )
            }
        }
    }
}


private fun supplementalArtworkLight(palette: LivingAmbientPalette): Color {
    val homeAccent = palette.accent.convert(ColorSpaces.Srgb)
    val homeSeam = palette.seamLeft.convert(ColorSpaces.Srgb)
    fun distance(color: Color, reference: Color): Float =
        abs(color.red - reference.red) + abs(color.green - reference.green) + abs(color.blue - reference.blue)

    val swatch = (listOf(palette.seamRight) + palette.grid)
        .map { it.convert(ColorSpaces.Srgb) }
        .filter { it.luminance() >= 0.20f }
        .maxByOrNull { minOf(distance(it, homeAccent), distance(it, homeSeam)) }
    if (swatch != null && minOf(distance(swatch, homeAccent), distance(swatch, homeSeam)) >= 0.46f) {
        return swatch
    }

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(homeAccent.toArgb(), hsl)
    hsl[0] = (hsl[0] + 130f) % 360f
    hsl[1] = hsl[1].coerceIn(0.52f, 0.75f)
    hsl[2] = hsl[2].coerceIn(0.56f, 0.70f)
    return Color(ColorUtils.HSLToColor(hsl))
}
