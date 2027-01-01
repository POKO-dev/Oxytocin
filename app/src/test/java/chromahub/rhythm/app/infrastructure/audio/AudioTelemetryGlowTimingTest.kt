package chromahub.rhythm.app.infrastructure.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTelemetryGlowTimingTest {
    @Test
    fun stalePcmSnapshotDoesNotKeepGlowOnTheLiveInput() {
        val snapshot = OxytocinAudioTelemetrySnapshot(
            beatPulse = 0.9f,
            overallEnergy = 0.5f,
            pcmSampleTimeMs = 1_000L,
        )

        assertTrue(snapshot.hasFreshPcm(nowMs = 1_350L))
        assertFalse(snapshot.hasFreshPcm(nowMs = 1_351L))
        assertFalse(snapshot.hasFreshPcm(nowMs = 999L))
        assertFalse(OxytocinAudioTelemetrySnapshot().hasFreshPcm(nowMs = 100L))
    }
}
