/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSheetPerformancePoliciesTest {

    @Test
    fun compositionPolicy_staysIdleWhenNeverExpandedAndCollapsed() {
        assertFalse(
            FullPlayerCompositionPolicy.shouldComposeExpandedContent(
                expansionFraction = 0f,
                isExpanded = false,
                wasPreviouslyExpanded = false
            )
        )
        assertTrue(
            FullPlayerCompositionPolicy.shouldComposeExpandedContent(
                expansionFraction = 0.05f,
                isExpanded = false,
                wasPreviouslyExpanded = false
            )
        )
        assertTrue(
            FullPlayerCompositionPolicy.shouldComposeExpandedContent(
                expansionFraction = 0f,
                isExpanded = true,
                wasPreviouslyExpanded = false
            )
        )
    }

    @Test
    fun runtimePolicy_disablesAmbientBackdropEffectsWhileCollapsed() {
        assertFalse(
            FullPlayerRuntimePolicy.shouldRunAmbientEffects(
                backdropEnabled = true,
                isSheetVisible = false,
                swipeToDismissEnabled = false
            )
        )
        assertTrue(
            FullPlayerRuntimePolicy.shouldRunAmbientEffects(
                backdropEnabled = true,
                isSheetVisible = true,
                swipeToDismissEnabled = false
            )
        )
    }

    @Test
    fun sheetAlphaAndStaggerCurves_remainMonotonicWithinUnitInterval() {
        assertEquals(1f, FullPlayerCompositionPolicy.miniPlayerAlpha(0f), 0.0001f)
        assertEquals(0f, FullPlayerCompositionPolicy.miniPlayerAlpha(0.25f), 0.0001f)
        assertEquals(0f, FullPlayerCompositionPolicy.expandedPlayerAlpha(0.20f), 0.0001f)
        assertEquals(1f, FullPlayerCompositionPolicy.expandedPlayerAlpha(1f), 0.0001f)
        assertEquals(0f, FullPlayerCompositionPolicy.staggeredFraction(0.1f, startOffset = 0.2f), 0.0001f)
        assertEquals(1f, FullPlayerCompositionPolicy.staggeredFraction(1f, startOffset = 0.5f), 0.0001f)
    }

    @Test
    fun bottomEdgeMeetsTheScreenDuringPlayerReveal() {
        assertEquals(0f, FullPlayerCompositionPolicy.sheetBottomProgress(0f), 0f)
        assertEquals(0.75f, FullPlayerCompositionPolicy.sheetBottomProgress(0.12f), 0.001f)
        assertEquals(1f, FullPlayerCompositionPolicy.sheetBottomProgress(0.24f), 0f)
        assertEquals(1f, FullPlayerCompositionPolicy.sheetBottomProgress(1f), 0f)
    }

    @Test
    fun playerOutline_staysInsideLayerWhenTopReachesBottomEdge() {
        assertEquals(315f, PlayerMorphGeometry.clampOutlineBottom(380f, top = 315f, layerHeight = 315f), 0f)
        assertEquals(315f, PlayerMorphGeometry.clampOutlineBottom(314.75f, top = 314.5f, layerHeight = 315f), 0f)
        assertEquals(0f, PlayerMorphGeometry.clampOutlineBottom(0f, top = 0f, layerHeight = 0f), 0f)
        assertEquals(121f, PlayerMorphGeometry.clampOutlineBottom(120f, top = 120f, layerHeight = 315f), 0f)
        assertEquals(280f, PlayerMorphGeometry.clampOutlineBottom(280f, top = 120f, layerHeight = 315f), 0f)
    }

    @Test
    fun playerMorphGeometry_interpolatesShellAndArtworkContinuously() {
        val collapsed = PlayerMorphGeometry.MorphRect(left = 24f, top = 1800f, right = 1056f, bottom = 2000f, cornerRadius = 72f)
        val expanded = PlayerMorphGeometry.MorphRect(left = 0f, top = 0f, right = 1080f, bottom = 2400f, cornerRadius = 0f)

        val shellStart = PlayerMorphGeometry.interpolateShell(collapsed, expanded, 0f)
        val shellEnd = PlayerMorphGeometry.interpolateShell(collapsed, expanded, 1f)
        assertEquals(collapsed.left, shellStart.left, 0.01f)
        assertEquals(collapsed.top, shellStart.top, 0.01f)
        assertEquals(collapsed.cornerRadius, shellStart.cornerRadius, 0.01f)
        assertEquals(expanded.left, shellEnd.left, 0.01f)
        assertEquals(expanded.top, shellEnd.top, 0.01f)
        assertEquals(0f, shellEnd.cornerRadius, 0.01f)

        val miniArt = PlayerMorphGeometry.MorphRect(left = 50f, top = 1830f, right = 190f, bottom = 1970f, cornerRadius = 36f)
        val heroArt = PlayerMorphGeometry.MorphRect(left = 100f, top = 300f, right = 980f, bottom = 1180f, cornerRadius = 64f)

        val artStart = PlayerMorphGeometry.interpolateArtworkTransform(miniArt, heroArt, 0f)
        val artMid = PlayerMorphGeometry.interpolateArtworkTransform(miniArt, heroArt, 0.5f)
        val artEnd = PlayerMorphGeometry.interpolateArtworkTransform(miniArt, heroArt, 1f)

        assertEquals(miniArt.centerX - heroArt.centerX, artStart.translationX, 0.01f)
        assertEquals(miniArt.centerY - heroArt.centerY, artStart.translationY, 0.01f)
        assertEquals(miniArt.width / heroArt.width, artStart.scale, 0.001f)
        assertEquals(1f, artStart.overlayAlpha, 0.001f)
        assertEquals(1f, artMid.overlayAlpha, 0.001f)
        assertEquals(0f, artEnd.translationX, 0.01f)
        assertEquals(0f, artEnd.translationY, 0.01f)
        assertEquals(1f, artEnd.scale, 0.001f)
        assertEquals(0f, artEnd.overlayAlpha, 0.001f)

        val portraitMini = PlayerMorphGeometry.MorphRect(left = 48f, top = 2100f, right = 204f, bottom = 2256f, cornerRadius = 54f)
        val portraitHero = PlayerMorphGeometry.MorphRect(left = 0f, top = 0f, right = 1080f, bottom = 1488f, cornerRadius = 0f)
        val portraitStart = PlayerMorphGeometry.interpolateArtworkTransform(portraitMini, portraitHero, 0f)
        val portraitEnd = PlayerMorphGeometry.interpolateArtworkTransform(portraitMini, portraitHero, 1f)
        assertEquals(156f, portraitHero.width * portraitStart.scale * portraitStart.clipWidthRatio, 0.05f)
        assertEquals(156f, portraitHero.height * portraitStart.scale * portraitStart.clipHeightRatio, 0.05f)
        assertEquals(1f, portraitEnd.scale, 0.001f)
        assertEquals(1f, portraitEnd.clipWidthRatio, 0.001f)
        assertEquals(1f, portraitEnd.clipHeightRatio, 0.001f)
    }
}
