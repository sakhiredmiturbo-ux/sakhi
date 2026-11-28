package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.SpatialMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time PCM 16-bit Spatial Audio DSP (OFF / 3D / 8D / 16D) + Live Spectrum Analyzer.
 * Computes live frequency-weighted visualizer bands directly from decoded audio frames
 * without requiring microphone/RECORD_AUDIO permissions.
 */
@OptIn(UnstableApi::class)
class SpatialAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var spatialMode: SpatialMode = SpatialMode.OFF
        set(value) {
            field = value
            if (value == SpatialMode.OFF) {
                orbitPhase = 0.0
                depthPhase = 0.0
            }
        }

    private val _spectrumFlow = MutableStateFlow(FloatArray(SPECTRUM_BANDS) { 0f })
    val spectrumFlow: StateFlow<FloatArray> = _spectrumFlow.asStateFlow()

    private val _bassPulseFlow = MutableStateFlow(0f)
    val bassPulseFlow: StateFlow<Float> = _bassPulseFlow.asStateFlow()

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2

    // Orbital LFO phase accumulators
    private var orbitPhase: Double = 0.0
    private var depthPhase: Double = 0.0

    // Circular delay buffers for Interaural Time Difference (ITD) & early room reflections
    private val delayCapacity = 4096
    private val delayLeft = FloatArray(delayCapacity)
    private val delayRight = FloatArray(delayCapacity)
    private var delayWriteIdx = 0

    // Low-pass filter state for warm spatial bass & bass pulse extraction
    private var lpLeft = 0f
    private var lpRight = 0f

    // Spectrum band envelope trackers
    private val bandEnvelopes = FloatArray(SPECTRUM_BANDS)
    private var lastSpectrumEmitMs = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val mode = spatialMode

        if (channelCount != 2) {
            // Non-stereo fallback: analyze energy and copy cleanly
            while (inputBuffer.remaining() >= 2) {
                val s = inputBuffer.short
                analyzeMonoSample(s / 32768f)
                outputBuffer.putShort(s)
            }
            if (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer)
            }
            outputBuffer.flip()
            return
        }

        val dt = 1.0 / sampleRateHz.toDouble()
        val orbitRate8D = 2.0 * PI * 0.15 // 1 full 360° orbit every ~6.6s
        val orbitRate16D = 2.0 * PI * 0.22
        val depthRate16D = 2.0 * PI * 0.085

        // Sample offsets for spatial reflections & Haas ITD
        val haasSamples = (sampleRateHz * 0.00042).toInt().coerceIn(4, 32)
        val maxItd8D = (sampleRateHz * 0.00065).toInt().coerceIn(8, 48)
        val maxItd16D = (sampleRateHz * 0.00095).toInt().coerceIn(10, 64)
        val refl1Samples = (sampleRateHz * 0.019).toInt().coerceIn(100, delayCapacity - 1)
        val refl2Samples = (sampleRateHz * 0.037).toInt().coerceIn(200, delayCapacity - 1)

        var frameCounter = 0
        while (inputBuffer.remaining() >= 4) {
            val rawL = inputBuffer.short / 32768f
            val rawR = inputBuffer.short / 32768f

            // Store dry signal in delay line
            delayLeft[delayWriteIdx] = rawL
            delayRight[delayWriteIdx] = rawR

            // Warm low-pass tracker (~180Hz) for beat pulse & bass presence
            val lpAlpha = 0.025f
            lpLeft += lpAlpha * (rawL - lpLeft)
            lpRight += lpAlpha * (rawR - lpRight)

            val outL: Float
            val outR: Float

            when (mode) {
                SpatialMode.OFF -> {
                    outL = rawL
                    outR = rawR
                }

                SpatialMode.SPATIAL_3D -> {
                    // Mid/Side soundstage widening + Haas micro-delay + subtle bass warmth
                    val mid = (rawL + rawR) * 0.5f
                    val side = (rawL - rawR) * 0.5f
                    val haasIdx = (delayWriteIdx - haasSamples + delayCapacity) % delayCapacity
                    val delayedSide = (delayLeft[haasIdx] - delayRight[haasIdx]) * 0.5f
                    val wideL = mid * 0.94f + side * 1.42f + lpLeft * 0.12f
                    val wideR = mid * 0.94f - delayedSide * 1.42f + lpRight * 0.12f
                    outL = softClip(wideL)
                    outR = softClip(wideR)
                }

                SpatialMode.SPATIAL_8D -> {
                    orbitPhase = (orbitPhase + orbitRate8D * dt) % (2.0 * PI)
                    val panPos = ((sin(orbitPhase) + 1.0) * 0.5).toFloat() // 0f (left) .. 1f (right)
                    val gainL = (0.28f + 0.78f * cos(panPos * (PI * 0.5)).toFloat())
                    val gainR = (0.28f + 0.78f * sin(panPos * (PI * 0.5)).toFloat())

                    val itdL = (panPos * maxItd8D).toInt()
                    val itdR = ((1f - panPos) * maxItd8D).toInt()
                    val idxL = (delayWriteIdx - itdL + delayCapacity) % delayCapacity
                    val idxR = (delayWriteIdx - itdR + delayCapacity) % delayCapacity
                    val reflIdxL = (delayWriteIdx - refl1Samples + delayCapacity) % delayCapacity
                    val reflIdxR = (delayWriteIdx - refl2Samples + delayCapacity) % delayCapacity

                    val wetL = delayLeft[idxL] * gainL + delayRight[reflIdxR] * 0.18f + lpLeft * 0.10f
                    val wetR = delayRight[idxR] * gainR + delayLeft[reflIdxL] * 0.18f + lpRight * 0.10f
                    outL = softClip(wetL)
                    outR = softClip(wetR)
                }

                SpatialMode.SPATIAL_16D -> {
                    orbitPhase = (orbitPhase + orbitRate16D * dt) % (2.0 * PI)
                    depthPhase = (depthPhase + depthRate16D * dt) % (2.0 * PI)
                    val panPos = ((sin(orbitPhase) + 1.0) * 0.5).toFloat()
                    val depthMod = (0.82f + 0.24f * cos(depthPhase).toFloat())

                    val gainL = (0.24f + 0.84f * cos(panPos * (PI * 0.5)).toFloat()) * depthMod
                    val gainR = (0.24f + 0.84f * sin(panPos * (PI * 0.5)).toFloat()) * depthMod

                    val itdL = (panPos * maxItd16D).toInt()
                    val itdR = ((1f - panPos) * maxItd16D).toInt()
                    val idxL = (delayWriteIdx - itdL + delayCapacity) % delayCapacity
                    val idxR = (delayWriteIdx - itdR + delayCapacity) % delayCapacity
                    val refl1Idx = (delayWriteIdx - refl1Samples + delayCapacity) % delayCapacity
                    val refl2Idx = (delayWriteIdx - refl2Samples + delayCapacity) % delayCapacity

                    val mid = (rawL + rawR) * 0.5f
                    val side = (rawL - rawR) * 0.5f
                    val hallL = delayRight[refl1Idx] * 0.22f + delayLeft[refl2Idx] * 0.14f
                    val hallR = delayLeft[refl1Idx] * 0.22f + delayRight[refl2Idx] * 0.14f

                    val wetL = delayLeft[idxL] * gainL + side * 0.32f + hallL + lpLeft * 0.16f + mid * 0.06f
                    val wetR = delayRight[idxR] * gainR - side * 0.32f + hallR + lpRight * 0.16f + mid * 0.06f
                    outL = softClip(wetL)
                    outR = softClip(wetR)
                }
            }

            delayWriteIdx = (delayWriteIdx + 1) % delayCapacity

            if (frameCounter % 16 == 0) {
                analyzeStereoFrame(outL, outR, (lpLeft + lpRight) * 0.5f)
            }
            frameCounter++

            outputBuffer.putShort((outL * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            outputBuffer.putShort((outR * 32767f).toInt().coerceIn(-32768, 32767).toShort())
        }

        if (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
        maybeEmitSpectrum()
    }

    private fun softClip(sample: Float): Float {
        return if (abs(sample) <= 0.85f) {
            sample
        } else {
            tanh(sample.toDouble()).toFloat()
        }
    }

    private fun analyzeMonoSample(sample: Float) {
        analyzeStereoFrame(sample, sample, sample * 0.5f)
    }

    private var prevSample = 0f
    private var prevDiff = 0f

    private fun analyzeStereoFrame(left: Float, right: Float, lowPass: Float) {
        val mono = (left + right) * 0.5f
        val diff = mono - prevSample // high-frequency proxy
        val band2 = diff - prevDiff  // brilliance proxy
        prevSample = mono
        prevDiff = diff

        val bassEnergy = (abs(lowPass) * 2.4f).coerceIn(0f, 1f)
        val midEnergy = (sqrt((mono * mono).toDouble()).toFloat() * 1.9f).coerceIn(0f, 1f)
        val highEnergy = (abs(diff) * 2.8f).coerceIn(0f, 1f)
        val airEnergy = (abs(band2) * 3.1f).coerceIn(0f, 1f)
        val stereoWidth = (abs(left - right) * 2.2f).coerceIn(0f, 1f)

        for (i in 0 until SPECTRUM_BANDS) {
            val pos = i.toFloat() / (SPECTRUM_BANDS - 1)
            val target = when {
                pos < 0.25f -> bassEnergy * (1f - pos * 0.6f) + midEnergy * 0.25f
                pos < 0.60f -> midEnergy * 0.72f + stereoWidth * 0.35f + bassEnergy * 0.15f
                pos < 0.85f -> highEnergy * 0.68f + stereoWidth * 0.38f
                else -> airEnergy * 0.72f + highEnergy * 0.30f
            }.coerceIn(0.02f, 1f)

            val prev = bandEnvelopes[i]
            bandEnvelopes[i] = if (target > prev) {
                prev + (target - prev) * 0.38f
            } else {
                prev + (target - prev) * 0.16f
            }
        }
        _bassPulseFlow.value = (_bassPulseFlow.value * 0.82f + bassEnergy * 0.18f).coerceIn(0f, 1f)
    }

    private fun maybeEmitSpectrum() {
        val now = System.currentTimeMillis()
        if (now - lastSpectrumEmitMs >= 26L) {
            lastSpectrumEmitMs = now
            _spectrumFlow.value = bandEnvelopes.copyOf()
        }
    }

    fun resetVisualizer() {
        bandEnvelopes.fill(0f)
        _spectrumFlow.value = FloatArray(SPECTRUM_BANDS) { 0f }
        _bassPulseFlow.value = 0f
    }

    override fun onFlush() {
        delayLeft.fill(0f)
        delayRight.fill(0f)
        delayWriteIdx = 0
        lpLeft = 0f
        lpRight = 0f
    }

    override fun onReset() {
        onFlush()
        orbitPhase = 0.0
        depthPhase = 0.0
        resetVisualizer()
    }

    companion object {
        const val SPECTRUM_BANDS = 28
    }
}
