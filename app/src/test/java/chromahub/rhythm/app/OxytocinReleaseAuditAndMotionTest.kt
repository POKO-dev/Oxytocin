/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import chromahub.rhythm.app.infrastructure.audio.OxytocinAudioTelemetry
import chromahub.rhythm.app.shared.presentation.components.player.CanvasVideoHdrPolicy
import chromahub.rhythm.app.shared.presentation.components.player.StageSourceRankingPolicy
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OxytocinReleaseAuditAndMotionTest {

    // --- Pass 1: CanvasVideoHdrPolicy ---

    @Test
    fun canvasVideoHdrPolicy_classifiesSdrAndHdrFormats() {
        assertFalse(CanvasVideoHdrPolicy.isHdrColorTransfer(C.COLOR_TRANSFER_SDR))
        assertFalse(CanvasVideoHdrPolicy.isHdrColorTransfer(C.COLOR_TRANSFER_LINEAR))
        assertTrue(CanvasVideoHdrPolicy.isHdrColorTransfer(C.COLOR_TRANSFER_ST2084))
        assertTrue(CanvasVideoHdrPolicy.isHdrColorTransfer(C.COLOR_TRANSFER_HLG))

        assertFalse(
            CanvasVideoHdrPolicy.isHdrFormat(
                sampleMimeType = MimeTypes.VIDEO_H264,
                codecs = "avc1.640028",
                colorTransfer = C.COLOR_TRANSFER_SDR,
            ),
        )
        assertTrue(
            CanvasVideoHdrPolicy.isHdrFormat(
                sampleMimeType = MimeTypes.VIDEO_H265,
                codecs = "hvc1.2.4.L120.B0",
                colorTransfer = C.COLOR_TRANSFER_ST2084,
            ),
        )
        assertTrue(
            CanvasVideoHdrPolicy.isHdrFormat(
                sampleMimeType = MimeTypes.VIDEO_H265,
                codecs = "hev1.2.4.L120.B0",
                colorTransfer = C.COLOR_TRANSFER_HLG,
            ),
        )
        assertTrue(
            CanvasVideoHdrPolicy.isHdrFormat(
                sampleMimeType = MimeTypes.VIDEO_DOLBY_VISION,
                codecs = "dvh1.05.06",
                colorTransfer = Format.NO_VALUE,
            ),
        )
        assertTrue(
            CanvasVideoHdrPolicy.isHdrFormat(
                sampleMimeType = MimeTypes.VIDEO_H265,
                codecs = "dvhe.08.03",
                colorTransfer = C.COLOR_TRANSFER_SDR,
            ),
        )
    }

    @Test
    fun canvasVideoHdrPolicy_selectsOnlySupportedSdrTracks() {
        // Track 0: supported HDR, Track 1: supported SDR, Track 2: unsupported SDR, Track 3: supported SDR
        val hdrFlags = booleanArrayOf(true, false, false, false)
        val supportedFlags = booleanArrayOf(true, true, false, true)
        val mixed = CanvasVideoHdrPolicy.selectSupportedSdrIndices(
            trackCount = hdrFlags.size,
            isSupported = { supportedFlags[it] },
            isHdr = { hdrFlags[it] },
        )
        assertEquals(listOf(1, 3), mixed)

        // HDR-only group returns empty list so decoder tone-mapping fallback handles it
        val hdrOnly = CanvasVideoHdrPolicy.selectSupportedSdrIndices(
            trackCount = 2,
            isSupported = { true },
            isHdr = { true },
        )
        assertTrue(hdrOnly.isEmpty())
    }

    // --- Pass 1: StageSourceRankingPolicy ---

    @Test
    fun stageSourceRankingPolicy_picksTopSixAboveFloorAndReusesScratch() {
        val energies = floatArrayOf(
            0.10f, 0.85f, 0.16f, 0.92f, 0.44f, 0.70f, 0.31f,
            0.55f, 0.22f, 0.61f, 0.05f, 0.40f, 0.18f, 0.79f,
        )
        val indexScratch = IntArray(energies.size)
        val chosenScratch = BooleanArray(energies.size)

        StageSourceRankingPolicy.rankTopActiveSources(
            energies = energies,
            count = energies.size,
            isPlaying = true,
            minEnergy = 0.16f,
            maxChosen = 6,
            indexScratch = indexScratch,
            chosenScratch = chosenScratch,
        )
        // Top 6: idx 3 (0.92), 1 (0.85), 13 (0.79), 5 (0.70), 9 (0.61), 7 (0.55)
        val expectedChosen = setOf(3, 1, 13, 5, 9, 7)
        val actualChosen = chosenScratch.indices.filter { chosenScratch[it] }.toSet()
        assertEquals(expectedChosen, actualChosen)
        assertEquals(3, indexScratch[0])
        assertEquals(1, indexScratch[1])
        assertEquals(13, indexScratch[2])
        assertEquals(5, indexScratch[3])
        assertEquals(9, indexScratch[4])
        assertEquals(7, indexScratch[5])

        // Re-running with energy floor strictly greater than 0.16f drops 0.16f and lower
        val sparseEnergies = floatArrayOf(0.16f, 0.15f, 0.20f, 0.0f)
        StageSourceRankingPolicy.rankTopActiveSources(
            energies = sparseEnergies,
            count = sparseEnergies.size,
            isPlaying = true,
            minEnergy = 0.16f,
            maxChosen = 6,
            indexScratch = indexScratch,
            chosenScratch = chosenScratch,
        )
        assertEquals(setOf(2), chosenScratch.indices.filter { chosenScratch[it] }.toSet())

        // Paused clears every previously chosen flag in the reused scratch array
        StageSourceRankingPolicy.rankTopActiveSources(
            energies = energies,
            count = energies.size,
            isPlaying = false,
            minEnergy = 0.16f,
            maxChosen = 6,
            indexScratch = indexScratch,
            chosenScratch = chosenScratch,
        )
        assertTrue(chosenScratch.none { it })
    }

    // --- Pass 1: OxytocinAudioTelemetry ---

    @Test
    fun audioTelemetry_observerBalanceAndGenerationResetDrainQueue() {
        // Ensure clean baseline even if another test ran first
        while (OxytocinAudioTelemetry.hasObservers()) {
            OxytocinAudioTelemetry.releaseObserver()
        }
        assertFalse(OxytocinAudioTelemetry.hasObservers())

        val genBefore = OxytocinAudioTelemetry.currentGeneration()
        val buf = ByteBuffer.allocate(2048).order(ByteOrder.LITTLE_ENDIAN)
        // With no observers, enqueueRawPcm is a fast no-op and leaves queue empty
        OxytocinAudioTelemetry.enqueueRawPcm(buf, C.ENCODING_PCM_16BIT, 2, 48_000)
        assertEquals(0, OxytocinAudioTelemetry.pendingQueueSize())

        OxytocinAudioTelemetry.acquireObserver()
        assertTrue(OxytocinAudioTelemetry.hasObservers())
        OxytocinAudioTelemetry.acquireObserver()
        assertTrue(OxytocinAudioTelemetry.hasObservers())

        // First release keeps telemetry active (balanced count 2 -> 1)
        OxytocinAudioTelemetry.releaseObserver()
        assertTrue(OxytocinAudioTelemetry.hasObservers())

        // Enqueue non-blocking burst while observed
        repeat(8) {
            OxytocinAudioTelemetry.enqueueRawPcm(buf, C.ENCODING_PCM_16BIT, 2, 48_000)
        }
        assertTrue(OxytocinAudioTelemetry.pendingQueueSize() <= 4)

        // Track change bumps generation and drains pending stale packets
        OxytocinAudioTelemetry.onTrackChanged("track-a", metadataBpm = 124f)
        val genAfterTrack = OxytocinAudioTelemetry.currentGeneration()
        assertTrue(genAfterTrack > genBefore)
        assertEquals(0, OxytocinAudioTelemetry.pendingQueueSize())

        // resetAnalysis also bumps generation and drains queue
        OxytocinAudioTelemetry.resetAnalysis()
        val genAfterReset = OxytocinAudioTelemetry.currentGeneration()
        assertTrue(genAfterReset > genAfterTrack)
        assertEquals(0, OxytocinAudioTelemetry.pendingQueueSize())

        // Final release drops count to 0, bumps generation, and clears observers
        OxytocinAudioTelemetry.releaseObserver()
        assertFalse(OxytocinAudioTelemetry.hasObservers())
        assertTrue(OxytocinAudioTelemetry.currentGeneration() > genAfterReset)
        assertEquals(0, OxytocinAudioTelemetry.pendingQueueSize())
    }

    // --- Pass 2: OxytocinMotionBlurPolicy & InfinityMotion.resolveDuration ---

    @Test
    fun motionBlurPolicy_handlesDeadzoneDirectionReversalReducedMotionAndQuantization() {
        val density = 3f
        // Below deadzone (120 dp/s) -> crisp zero blur
        assertEquals(
            0f to 0f,
            OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
                velocityXPxPerSec = 100f * density,
                velocityYPxPerSec = 0f,
                density = density,
                maxBlurDp = 2.6f,
            ),
        )

        // Horizontal gesture only blurs X axis
        val (hxPos, hyPos) = OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
            velocityXPxPerSec = 1800f * density,
            velocityYPxPerSec = 0f,
            density = density,
            maxBlurDp = 2.6f,
        )
        assertTrue(hxPos > 0f)
        assertEquals(0f, hyPos, 0.0001f)

        // Reversal symmetry: opposite velocity yields identical blur magnitude
        val (hxNeg, hyNeg) = OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
            velocityXPxPerSec = -1800f * density,
            velocityYPxPerSec = 0f,
            density = density,
            maxBlurDp = 2.6f,
        )
        assertEquals(hxPos, hxNeg, 0.0001f)
        assertEquals(hyPos, hyNeg, 0.0001f)

        // Vertical gesture only blurs Y axis
        val (vx, vy) = OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
            velocityXPxPerSec = 0f,
            velocityYPxPerSec = 1800f * density,
            density = density,
            maxBlurDp = 2.6f,
        )
        assertEquals(0f, vx, 0.0001f)
        assertEquals(hxPos, vy, 0.0001f)

        // Reduced motion disables blur completely
        assertEquals(
            0f to 0f,
            OxytocinMotionBlurPolicy.computeDirectionalBlurPx(
                velocityXPxPerSec = 2500f * density,
                velocityYPxPerSec = 2500f * density,
                density = density,
                maxBlurDp = 2.6f,
                reducedMotion = true,
            ),
        )

        // Quantization drops sub-visible radii, steps cleanly, and clamps at max
        assertEquals(0, OxytocinMotionBlurPolicy.quantizeBlurStep(0.1f))
        assertEquals(0, OxytocinMotionBlurPolicy.quantizeBlurStep(0.34f))
        assertEquals(1, OxytocinMotionBlurPolicy.quantizeBlurStep(0.4f))
        assertEquals(4, OxytocinMotionBlurPolicy.quantizeBlurStep(2.0f))
        assertEquals(36, OxytocinMotionBlurPolicy.quantizeBlurStep(99f))
    }

    @Test
    fun resolveDuration_respectsNormalScaledAndZeroAnimatorScale() {
        assertEquals(280, InfinityMotion.resolveDuration(280, 1.0f))
        assertEquals(140, InfinityMotion.resolveDuration(280, 0.5f))
        assertEquals(560, InfinityMotion.resolveDuration(280, 2.0f))
        assertEquals(0, InfinityMotion.resolveDuration(280, 0.0f))
        assertEquals(0, InfinityMotion.resolveDuration(280, 0.04f))
        assertEquals(0, InfinityMotion.resolveDuration(0, 1.0f))
        assertEquals(50, InfinityMotion.resolveDuration(10, 0.5f, minMs = 50))
    }
}
