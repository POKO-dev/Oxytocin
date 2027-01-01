/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import chromahub.rhythm.app.shared.presentation.components.lyrics.LyricsHdrTuning
import chromahub.rhythm.app.shared.presentation.infinity.HdrColorVectorConverter
import chromahub.rhythm.app.shared.presentation.infinity.forPlayerRendering
import chromahub.rhythm.app.shared.presentation.infinity.toPlayerSupportingText
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientColors
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrLerp
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OxytocinHdrEngineTest {

    @Test
    fun headroom_disabledBestUiOnlyAndCustom() {
        val disabled = OxytocinHdrConfig(enabled = false, presetMode = "BEST", displayHeadroom = 5.0f)
        assertEquals(1.0f, disabled.effectivePeakHeadroom, 1e-4f)
        assertEquals(1.0f, disabled.windowDesiredHdrHeadroom, 1e-4f)

        val bestUiOnly = OxytocinHdrConfig(
            enabled = true,
            presetMode = "BEST",
            scope = "UI_ONLY",
            displayHeadroom = 5.2f,
        )
        // Android 15+ BEST uses 0f sentinel (no app cap) and UI_ONLY has no 1.6f cap.
        assertEquals(0.0f, bestUiOnly.windowDesiredHdrHeadroom, 1e-4f)
        assertEquals(5.2f, bestUiOnly.effectivePeakHeadroom, 1e-4f)

        val bestClampedMax = OxytocinHdrConfig(
            enabled = true,
            presetMode = "BEST",
            scope = "EVERYTHING",
            displayHeadroom = 12.0f,
        )
        assertEquals(8.0f, bestClampedMax.effectivePeakHeadroom, 1e-4f)

        val customLow = OxytocinHdrConfig(
            enabled = true,
            presetMode = "CUSTOM",
            scope = "UI_ONLY",
            peakHeadroom = 0.5f,
            displayHeadroom = 2.5f,
        )
        assertEquals(1.2f, customLow.effectivePeakHeadroom, 1e-4f)
        assertEquals(1.2f, customLow.windowDesiredHdrHeadroom, 1e-4f)

        val customHigh = OxytocinHdrConfig(
            enabled = true,
            presetMode = "CUSTOM",
            scope = "EVERYTHING",
            peakHeadroom = 6.0f,
            displayHeadroom = 4.2f,
        )
        assertEquals(4.2f, customHigh.effectivePeakHeadroom, 1e-4f)
        assertEquals(4.2f, customHigh.windowDesiredHdrHeadroom, 1e-4f)
    }

    @Test
    fun playerColorsFollowAvailablePanelHeadroomEvenWhenTheCustomSettingIsHigher() {
        val hdr = OxytocinHdrConfig(enabled = true, presetMode = "CUSTOM", peakHeadroom = 6f, displayHeadroom = 1.12f)
        val player = hdr.forPlayerRendering()
        assertEquals(1.12f, player.effectivePeakHeadroom, 0.001f)
        assertTrue(OxytocinHdrRole.entries.all { player.linearExposureFor(it) in 1f..1.12f })
        val supporting = Color.White.copy(alpha = 0.78f).toPlayerSupportingText(player)
        assertEquals(0.78f, supporting.alpha, 0.002f)
        assertTrue(supporting.convert(ColorSpaces.LinearExtendedSrgb).red in 1f..1.12f)
        assertEquals(1f, hdr.copy(displayHeadroom = 1f).forPlayerRendering().effectivePeakHeadroom, 0.001f)
    }

    @Test
    fun lyricBlurRollsOffOnlyHdrLiftAndGlowCanBeDisabled() {
        val hdr = OxytocinHdrConfig(enabled = true, displayHeadroom = 4f).forPlayerRendering()
        val tuning = LyricsHdrTuning(hdr)
        val sharp = tuning.glyph().red
        assertEquals(ColorSpaces.LinearExtendedSrgb, tuning.glyph().colorSpace)
        assertTrue(sharp in 1.1f..hdr.effectivePeakHeadroom)
        assertTrue(tuning.glyph(4.5f).red in 1f..sharp)
        assertTrue(tuning.glyph(10.5f).red < tuning.glyph(4.5f).red)
        assertTrue(tuning.haloExposure in sharp..hdr.effectivePeakHeadroom)
        assertEquals(0f, LyricsHdrTuning(hdr.copy(glowIntensity = 0f)).bloomScale, 0f)
        assertEquals(Color.White, LyricsHdrTuning(hdr.copy(hdrLyricsAndBadges = false)).glyph())
        assertEquals(Color.White, LyricsHdrTuning(hdr.copy(enabled = false)).glyph())
    }

    @Test
    fun roleExposure_isMonotonicAndBackdropIsScoped() {
        val uiOnly = OxytocinHdrConfig(
            enabled = true,
            presetMode = "BEST",
            scope = "UI_ONLY",
            toneMapping = "VIVID",
            glowIntensity = 0.85f,
            displayHeadroom = 4.0f,
        )
        val glass = uiOnly.linearExposureFor(OxytocinHdrRole.GLASS_CHROME)
        val text = uiOnly.linearExposureFor(OxytocinHdrRole.TEXT_EMPHASIS)
        val ctrl = uiOnly.linearExposureFor(OxytocinHdrRole.CONTROL_ACTIVE)
        val lyric = uiOnly.linearExposureFor(OxytocinHdrRole.LYRIC_ACTIVE)
        val badge = uiOnly.linearExposureFor(OxytocinHdrRole.BADGE_ACCENT)
        val lyricGlow = uiOnly.linearExposureFor(OxytocinHdrRole.LYRIC_GLOW)
        val specular = uiOnly.linearExposureFor(OxytocinHdrRole.SPECULAR_SHEEN)
        val uiGlow = uiOnly.linearExposureFor(OxytocinHdrRole.UI_GLOW)

        assertTrue(glass in 1.0f..text)
        assertTrue(text < ctrl)
        assertTrue(ctrl < lyric)
        assertTrue(lyric <= badge)
        assertTrue(badge < lyricGlow)
        assertTrue(lyricGlow < specular)
        assertTrue(specular < uiGlow)
        assertEquals(1.0f, uiOnly.linearExposureFor(OxytocinHdrRole.BACKDROP), 1e-4f)

        val everything = uiOnly.copy(scope = "EVERYTHING")
        assertTrue(everything.linearExposureFor(OxytocinHdrRole.BACKDROP) > 1.5f)
    }

    @Test
    fun wideGamutExpansion_expandsSaturatedAndPreservesNeutrals() {
        val baseSaturated = Color(0.85f, 0.25f, 0.20f, 1.0f, ColorSpaces.Srgb)
        val off = OxytocinHdrConfig(enabled = false, twelveBitEnabled = false)
        val p3 = OxytocinHdrConfig(enabled = true, twelveBitEnabled = true, colorGamut = "DISPLAY_P3", displayHeadroom = 3.0f)
        val bt2020 = p3.copy(colorGamut = "BT2020")

        val sdrResult = baseSaturated.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, off)
        val p3Result = baseSaturated.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, p3)
        val bt2020Result = baseSaturated.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, bt2020)

        assertEquals(ColorSpaces.Srgb, sdrResult.colorSpace)
        assertEquals(ColorSpaces.ExtendedSrgb, p3Result.colorSpace)
        assertEquals(ColorSpaces.ExtendedSrgb, bt2020Result.colorSpace)

        val p3Lin = p3Result.convert(ColorSpaces.LinearExtendedSrgb)
        val btLin = bt2020Result.convert(ColorSpaces.LinearExtendedSrgb)
        val p3Spread = p3Lin.red - minOf(p3Lin.green, p3Lin.blue)
        val btSpread = btLin.red - minOf(btLin.green, btLin.blue)
        assertTrue("Expected BT.2020 chroma spread ($btSpread) > P3 ($p3Spread)", btSpread > p3Spread)

        val neutral = Color(0.5f, 0.5f, 0.5f, 1.0f, ColorSpaces.Srgb)
        val neutralHdr = neutral.toOxytocinHdrRole(OxytocinHdrRole.LYRIC_ACTIVE, bt2020).convert(ColorSpaces.LinearExtendedSrgb)
        assertTrue(abs(neutralHdr.red - neutralHdr.green) < 1e-3f)
        assertTrue(abs(neutralHdr.green - neutralHdr.blue) < 1e-3f)
    }

    @Test
    fun ditherScale_respectsOffAndBitDepthPolarity() {
        assertEquals(0f, OxytocinHdrConfig(twelveBitDithering = false, twelveBitEnabled = true).agslDitherScale, 1e-6f)
        assertEquals(1f / 1023f, OxytocinHdrConfig(twelveBitDithering = true, twelveBitEnabled = true).agslDitherScale, 1e-6f)
        assertEquals(1f / 255f, OxytocinHdrConfig(twelveBitDithering = true, twelveBitEnabled = false).agslDitherScale, 1e-6f)
    }

    @Test
    fun gradientHelpers_unifyMixedColorSpaces() {
        val hdrWhite = Color(1.0f, 1.0f, 1.0f, 1.0f, ColorSpaces.Srgb)
            .toOxytocinHdrRole(
                OxytocinHdrRole.UI_GLOW,
                OxytocinHdrConfig(enabled = true, displayHeadroom = 4.0f),
            )
        val stops = hdrGradientStops(0f to hdrWhite, 1f to Color.Transparent)
        assertEquals(ColorSpaces.ExtendedSrgb, stops[0].second.colorSpace)
        assertEquals(ColorSpaces.ExtendedSrgb, stops[1].second.colorSpace)
        assertEquals(0f, stops[1].second.alpha, 1e-6f)

        val colors = hdrGradientColors(listOf(hdrWhite, Color.Transparent))
        assertTrue(colors.all { it.colorSpace == ColorSpaces.ExtendedSrgb })

        val transparent = hdrWhite.hdrTransparent()
        assertEquals(hdrWhite.colorSpace, transparent.colorSpace)
        assertEquals(0f, transparent.alpha, 1e-6f)
    }

    @Test
    fun hdrLerpAndConverter_preserveSuperWhiteAndNegativeWideGamut() {
        val superWide = Color(2.4f, -0.18f, 0.35f, 0.85f, ColorSpaces.LinearExtendedSrgb)
            .convert(ColorSpaces.ExtendedSrgb)

        val mid = hdrLerp(Color.Black, superWide, 0.5f).convert(ColorSpaces.LinearExtendedSrgb)
        assertEquals(1.2f, mid.red, 1e-2f)
        assertTrue("Expected negative green preserved in LinearExtendedSrgb, got ${mid.green}", mid.green < 0f)
        assertEquals(0.175f, mid.blue, 1e-2f)

        val vec = HdrColorVectorConverter.convertToVector(superWide)
        val roundTrip = HdrColorVectorConverter.convertFromVector(vec)
        assertEquals(ColorSpaces.ExtendedSrgb, roundTrip.colorSpace)
        val rtLin = roundTrip.convert(ColorSpaces.LinearExtendedSrgb)
        assertEquals(2.4f, rtLin.red, 1e-2f)
        assertEquals(-0.18f, rtLin.green, 1e-2f)
        assertEquals(0.35f, rtLin.blue, 1e-2f)
        // Compose packs non-sRGB alpha into 10 bits (step 1/1023 ≈ 0.00098), so 0.85f quantizes to 870/1023 = 0.8504399f.
        assertEquals(0.85f, rtLin.alpha, 2e-3f)
    }
}
