package com.harrikirik.rescheck.util

import com.harrikirik.rescheck.model.AudioTestChannel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure JVM PCM16 test signal synthesizer for the zero-permission Speaker & Channel Tester.
 *
 * All outputs apply a smooth cosine (Hann) fade-in and fade-out envelope and cap peak amplitude
 * at [SAFE_PEAK_AMPLITUDE] (~-9 dBFS) to avoid speaker clicks/pops and protect user hearing.
 */
object AudioToneGenerator {

    const val DEFAULT_SAMPLE_RATE_HZ = 48_000
    const val SAFE_PEAK_AMPLITUDE = 0.35
    const val DEFAULT_CHANNEL_DURATION_MS = 850
    const val AUTO_SWEEP_GAP_MS = 220
    const val DEFAULT_SWEEP_START_HZ = 100.0
    const val DEFAULT_SWEEP_END_HZ = 8_000.0
    const val DEFAULT_SWEEP_DURATION_MS = 4_000

    private const val TWO_PI = 2.0 * PI
    private const val FADE_MS = 25
    private const val LFE_FADE_MS = 40
    private const val SECOND_HARMONIC_WEIGHT = 0.22
    private const val HARMONIC_NORMALIZATION = 1.0 + SECOND_HARMONIC_WEIGHT
    private const val MS_PER_SECOND = 1_000L
    private const val HALF = 0.5

    /**
     * Synthesizes an interleaved 16-bit PCM tone for [channel].
     * Inactive channels in the interleaved buffer are guaranteed to be strictly `0`.
     */
    fun generateChannelTonePcm16(
        channel: AudioTestChannel,
        sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
        durationMs: Int = DEFAULT_CHANNEL_DURATION_MS,
    ): ShortArray {
        val safeRate = sampleRateHz.coerceAtLeast(1)
        val frameCount = ((safeRate.toLong() * durationMs.coerceAtLeast(1)) / MS_PER_SECOND)
            .toInt()
            .coerceAtLeast(1)
        val totalChannels = channel.totalChannels.coerceAtLeast(1)
        val buffer = ShortArray(frameCount * totalChannels)
        val fadeMs = if (channel.isLowFrequency) LFE_FADE_MS else FADE_MS
        val fadeFrames = ((safeRate.toLong() * fadeMs) / MS_PER_SECOND)
            .toInt()
            .coerceAtMost(frameCount / 2)

        for (frame in 0 until frameCount) {
            val t = frame.toDouble() / safeRate.toDouble()
            val wave = if (channel.isLowFrequency) {
                sin(TWO_PI * channel.frequencyHz * t)
            } else {
                val fundamental = sin(TWO_PI * channel.frequencyHz * t)
                val harmonic = sin(TWO_PI * 2.0 * channel.frequencyHz * t) * SECOND_HARMONIC_WEIGHT
                (fundamental + harmonic) / HARMONIC_NORMALIZATION
            }
            val envelope = hannEnvelope(frame, frameCount, fadeFrames)
            val sample = toSafePcm16(wave * envelope)
            val baseOffset = frame * totalChannels
            for (chIdx in channel.activeChannelIndices) {
                if (chIdx in 0 until totalChannels) {
                    buffer[baseOffset + chIdx] = sample
                }
            }
        }
        return buffer
    }

    /**
     * Synthesizes a continuous-phase logarithmic frequency sweep from [startHz] to [endHz].
     */
    fun generateLogSweepPcm16(
        startHz: Double = DEFAULT_SWEEP_START_HZ,
        endHz: Double = DEFAULT_SWEEP_END_HZ,
        sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
        durationMs: Int = DEFAULT_SWEEP_DURATION_MS,
        channelCount: Int = 2,
    ): ShortArray {
        val safeRate = sampleRateHz.coerceAtLeast(1)
        val safeChannels = channelCount.coerceAtLeast(1)
        val frameCount = ((safeRate.toLong() * durationMs.coerceAtLeast(1)) / MS_PER_SECOND)
            .toInt()
            .coerceAtLeast(1)
        val buffer = ShortArray(frameCount * safeChannels)
        val fadeFrames = ((safeRate.toLong() * FADE_MS) / MS_PER_SECOND)
            .toInt()
            .coerceAtMost(frameCount / 2)

        val safeStart = startHz.coerceAtLeast(1.0)
        val safeEnd = endHz.coerceAtLeast(safeStart)
        val durationSec = frameCount.toDouble() / safeRate.toDouble()
        val ratio = safeEnd / safeStart
        val k = if (ratio > 1.0 && durationSec > 0.0) ln(ratio) / durationSec else 0.0

        for (frame in 0 until frameCount) {
            val t = frame.toDouble() / safeRate.toDouble()
            val phase = if (k > 0.0) {
                TWO_PI * safeStart * (exp(k * t) - 1.0) / k
            } else {
                TWO_PI * safeStart * t
            }
            val envelope = hannEnvelope(frame, frameCount, fadeFrames)
            val sample = toSafePcm16(sin(phase) * envelope)
            val baseOffset = frame * safeChannels
            for (ch in 0 until safeChannels) {
                buffer[baseOffset + ch] = sample
            }
        }
        return buffer
    }

    /**
     * Returns the instantaneous frequency (Hz) at normalized [progress] in `[0f, 1f]`
     * for a logarithmic sweep between [startHz] and [endHz].
     */
    fun sweepFrequencyAtProgress(
        progress: Float,
        startHz: Double = DEFAULT_SWEEP_START_HZ,
        endHz: Double = DEFAULT_SWEEP_END_HZ,
    ): Int {
        val safeStart = startHz.coerceAtLeast(1.0)
        val safeEnd = endHz.coerceAtLeast(safeStart)
        val clamped = progress.coerceIn(0f, 1f).toDouble()
        return (safeStart * (safeEnd / safeStart).pow(clamped)).roundToInt()
    }

    private fun hannEnvelope(frame: Int, totalFrames: Int, fadeFrames: Int): Double {
        if (fadeFrames <= 1) return 1.0
        val denom = (fadeFrames - 1).toDouble()
        val tailIndex = (totalFrames - 1 - frame).coerceAtLeast(0)
        return when {
            frame < fadeFrames -> HALF * (1.0 - cos(PI * frame.toDouble() / denom))
            frame >= totalFrames - fadeFrames -> HALF * (1.0 - cos(PI * tailIndex.toDouble() / denom))
            else -> 1.0
        }
    }

    private fun toSafePcm16(normalizedSample: Double): Short {
        val scaled = (normalizedSample * SAFE_PEAK_AMPLITUDE * Short.MAX_VALUE).roundToInt()
        return scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
