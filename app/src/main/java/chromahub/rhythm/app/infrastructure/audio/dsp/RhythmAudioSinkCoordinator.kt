/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.infrastructure.audio.dsp

import android.media.AudioDeviceInfo
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import chromahub.rhythm.app.infrastructure.audio.OxytocinAudioTelemetry
import chromahub.rhythm.app.infrastructure.service.player.replaygain.ReplayGainAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Signal-path snapshot describing the active Media3 PCM encoding, sample rate,
 * channels, Double-precision DSP activity, and fallback status.
 */
data class AudioPipelineTelemetry(
    val inputEncoding: Int = C.ENCODING_INVALID,
    val outputEncoding: Int = C.ENCODING_INVALID,
    val sampleRateHz: Int = 0,
    val channelCount: Int = 0,
    val floatOutputEnabled: Boolean = false,
    val fallbackActive: Boolean = false,
    val bitPerfectMode: Boolean = false
)

/**
 * Coordinates Rhythm's primary [AudioSink] (which supports Hi-Res Float / 24-bit / 32-bit PCM
 * and Double-precision DSP processors) with a fail-open fallback [AudioSink] when the
 * device HAL rejects float or high-rate sink configuration, while updating [ReplayGainAudioProcessor]
 * root format metadata and live telemetry.
 */
@OptIn(UnstableApi::class)
class RhythmAudioSinkCoordinator(
    private val primarySink: AudioSink,
    private val fallbackSink: AudioSink? = null,
    private val replayGainProcessor: ReplayGainAudioProcessor? = null,
    private val isBitPerfectActive: () -> Boolean = { false },
    private val isMainDeck: () -> Boolean = { true },
    private val onTelemetryChanged: ((AudioPipelineTelemetry) -> Unit)? = null
) : ForwardingAudioSink(primarySink) {

    companion object {
        private const val TAG = "RhythmSinkCoord"
    }

    @Volatile
    private var usingFallback: Boolean = false

    @Volatile
    var telemetry: AudioPipelineTelemetry = AudioPipelineTelemetry()
        private set

    private var pcmInputFormat: Format? = null
    private var pendingInputBuffer: ByteBuffer? = null
    private var pcmScratch = DoubleArray(0)

    private fun delegate(): AudioSink = if (usingFallback && fallbackSink != null) fallbackSink else primarySink

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val inputFormat = audioSinkConfig.format
        pcmInputFormat = inputFormat.takeIf { it.sampleMimeType == MimeTypes.AUDIO_RAW }
        pendingInputBuffer = null
        if (isMainDeck()) OxytocinAudioTelemetry.resetAnalysis()
        replayGainProcessor?.setRootFormat(inputFormat)
        usingFallback = false
        try {
            primarySink.configure(audioSinkConfig)
            publishTelemetry(inputFormat, fallback = false)
        } catch (e: AudioSink.ConfigurationException) {
            val fb = fallbackSink
            if (fb != null) {
                Log.w(TAG, "Primary AudioSink rejected format (${inputFormat.sampleRate}Hz enc=${inputFormat.pcmEncoding}), falling back safely", e)
                usingFallback = true
                fb.configure(audioSinkConfig)
                publishTelemetry(inputFormat, fallback = true)
            } else {
                throw e
            }
        }
    }

    private fun publishTelemetry(inputFormat: Format, fallback: Boolean) {
        val next = AudioPipelineTelemetry(
            inputEncoding = inputFormat.pcmEncoding,
            outputEncoding = if (fallback) C.ENCODING_PCM_16BIT else inputFormat.pcmEncoding,
            sampleRateHz = inputFormat.sampleRate,
            channelCount = inputFormat.channelCount,
            floatOutputEnabled = !fallback && inputFormat.pcmEncoding == C.ENCODING_PCM_FLOAT,
            fallbackActive = fallback,
            bitPerfectMode = isBitPerfectActive()
        )
        telemetry = next
        Log.d(
            TAG,
            "Sink configured: inEnc=${inputFormat.pcmEncoding} outEnc=${next.outputEncoding} " +
                "rate=${inputFormat.sampleRate} ch=${inputFormat.channelCount} fallback=$fallback " +
                "float=${next.floatOutputEnabled} bitPerfect=${next.bitPerfectMode}"
        )
        onTelemetryChanged?.invoke(next)
    }

    override fun setListener(listener: AudioSink.Listener) {
        primarySink.setListener(listener)
        fallbackSink?.setListener(listener)
    }

    override fun setPlayerId(playerId: PlayerId?) {
        primarySink.setPlayerId(playerId)
        fallbackSink?.setPlayerId(playerId)
    }

    override fun setClock(clock: Clock) {
        primarySink.setClock(clock)
        fallbackSink?.setClock(clock)
    }

    override fun supportsFormat(format: Format): Boolean = delegate().supportsFormat(format)

    override fun getFormatSupport(format: Format): Int = delegate().getFormatSupport(format)

    override fun getFormatOffloadSupport(format: Format): AudioOffloadSupport =
        delegate().getFormatOffloadSupport(format)

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long =
        delegate().getCurrentPositionUs(sourceEnded)

    override fun play() = delegate().play()

    override fun pause() = delegate().pause()

    override fun handleDiscontinuity() = delegate().handleDiscontinuity()

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        // Media3 can retry a buffer while the output is full. Observe each decoded buffer once,
        // before the float sink or bit-perfect output can bypass the normal processors.
        if (buffer !== pendingInputBuffer) {
            val format = pcmInputFormat
            if (format != null && isMainDeck() && OxytocinAudioTelemetry.hasObservers()) {
                val encoding = format.pcmEncoding
                val sampleCount = buffer.remaining() / RhythmDoubleDspPipeline.bytesPerSample(encoding)
                if (sampleCount > 0) {
                    if (pcmScratch.size < sampleCount) pcmScratch = DoubleArray(sampleCount)
                    val pcm = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                    val read = RhythmDoubleDspPipeline.readToDoubles(pcm, encoding, pcmScratch)
                    OxytocinAudioTelemetry.analyzeInterleaved(pcmScratch, read, format.channelCount, format.sampleRate)
                }
            }
            pendingInputBuffer = buffer
        }
        val consumed = delegate().handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (consumed) pendingInputBuffer = null
        return consumed
    }

    override fun playToEndOfStream() = delegate().playToEndOfStream()

    override fun isEnded(): Boolean = delegate().isEnded()

    override fun hasPendingData(): Boolean = delegate().hasPendingData()

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        primarySink.setPlaybackParameters(playbackParameters)
        fallbackSink?.setPlaybackParameters(playbackParameters)
    }

    override fun getPlaybackParameters(): PlaybackParameters = delegate().getPlaybackParameters()

    override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {
        primarySink.setSkipSilenceEnabled(skipSilenceEnabled)
        fallbackSink?.setSkipSilenceEnabled(skipSilenceEnabled)
    }

    override fun getSkipSilenceEnabled(): Boolean = delegate().getSkipSilenceEnabled()

    override fun setAudioAttributes(audioAttributes: AudioAttributes) {
        primarySink.setAudioAttributes(audioAttributes)
        fallbackSink?.setAudioAttributes(audioAttributes)
    }

    override fun getAudioAttributes(): AudioAttributes? = delegate().getAudioAttributes()

    override fun getAudioCapabilities(): AudioCapabilities? = delegate().getAudioCapabilities()

    override fun setAudioSessionId(audioSessionId: Int) {
        primarySink.setAudioSessionId(audioSessionId)
        fallbackSink?.setAudioSessionId(audioSessionId)
    }

    override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) {
        primarySink.setAuxEffectInfo(auxEffectInfo)
        fallbackSink?.setAuxEffectInfo(auxEffectInfo)
    }

    override fun setPreferredDevice(audioDeviceInfo: AudioDeviceInfo?) {
        primarySink.setPreferredDevice(audioDeviceInfo)
        fallbackSink?.setPreferredDevice(audioDeviceInfo)
    }

    override fun setVirtualDeviceId(virtualDeviceId: Int) {
        primarySink.setVirtualDeviceId(virtualDeviceId)
        fallbackSink?.setVirtualDeviceId(virtualDeviceId)
    }

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        primarySink.setOutputStreamOffsetUs(outputStreamOffsetUs)
        fallbackSink?.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    override fun getAudioTrackBufferSizeUs(): Long = delegate().getAudioTrackBufferSizeUs()

    override fun enableTunnelingV21() {
        primarySink.enableTunnelingV21()
        fallbackSink?.enableTunnelingV21()
    }

    override fun disableTunneling() {
        primarySink.disableTunneling()
        fallbackSink?.disableTunneling()
    }

    override fun setOffloadMode(offloadMode: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        primarySink.setOffloadMode(offloadMode)
        fallbackSink?.setOffloadMode(offloadMode)
    }

    override fun setOffloadDelayPadding(delayInFrames: Int, paddingInFrames: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        primarySink.setOffloadDelayPadding(delayInFrames, paddingInFrames)
        fallbackSink?.setOffloadDelayPadding(delayInFrames, paddingInFrames)
    }

    override fun setAudioOutputProvider(audioOutputProvider: AudioOutputProvider) {
        primarySink.setAudioOutputProvider(audioOutputProvider)
        fallbackSink?.setAudioOutputProvider(audioOutputProvider)
    }

    override fun setVolume(volume: Float) {
        primarySink.setVolume(volume)
        fallbackSink?.setVolume(volume)
    }

    override fun flush() {
        pendingInputBuffer = null
        if (isMainDeck()) OxytocinAudioTelemetry.resetAnalysis()
        primarySink.flush()
        fallbackSink?.flush()
    }

    override fun reset() {
        pendingInputBuffer = null
        pcmInputFormat = null
        if (isMainDeck()) OxytocinAudioTelemetry.resetAnalysis()
        primarySink.reset()
        fallbackSink?.reset()
        usingFallback = false
    }

    override fun release() {
        primarySink.release()
        fallbackSink?.release()
    }
}
