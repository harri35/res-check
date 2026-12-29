package com.harrikirik.rescheck.util

import androidx.compose.runtime.Immutable

@Immutable
data class FrameRateSnapshot(
    val measuredFps: Float = 0f,
    val avgFrameMs: Float = 0f,
    val minFrameMs: Float = 0f,
    val maxFrameMs: Float = 0f,
    val recentFrameMs: List<Float> = emptyList(),
    val sampleCount: Int = 0,
)

/**
 * Pure rolling frame-time analyzer driven by Compose `withFrameNanos` / `Choreographer` timestamps.
 * Ignores pause gaps larger than [MAX_VALID_FRAME_GAP_NANOS] so idle pauses or backgrounding do not
 * corrupt measured FPS or jitter statistics.
 */
class FrameRateTracker(private val windowSize: Int = DEFAULT_WINDOW_SIZE) {

    private val frameDurationsMs = ArrayDeque<Float>(windowSize)
    private var lastFrameNanos: Long = NO_FRAME_TIMESTAMP

    fun onFrame(frameTimeNanos: Long): FrameRateSnapshot {
        val previous = lastFrameNanos
        lastFrameNanos = frameTimeNanos
        if (previous == NO_FRAME_TIMESTAMP) {
            return snapshot()
        }
        val deltaNanos = frameTimeNanos - previous
        if (deltaNanos in MIN_VALID_FRAME_GAP_NANOS..MAX_VALID_FRAME_GAP_NANOS) {
            val deltaMs = deltaNanos / NANOS_PER_MILLISECOND
            if (frameDurationsMs.size >= windowSize) {
                frameDurationsMs.removeFirst()
            }
            frameDurationsMs.addLast(deltaMs)
        }
        return snapshot()
    }

    fun snapshot(): FrameRateSnapshot {
        if (frameDurationsMs.isEmpty()) {
            return FrameRateSnapshot()
        }
        var sumMs = 0f
        var minMs = Float.MAX_VALUE
        var maxMs = 0f
        for (duration in frameDurationsMs) {
            sumMs += duration
            if (duration < minMs) minMs = duration
            if (duration > maxMs) maxMs = duration
        }
        val avgMs = sumMs / frameDurationsMs.size
        val fps = if (avgMs > 0f) MILLISECONDS_PER_SECOND / avgMs else 0f
        return FrameRateSnapshot(
            measuredFps = fps,
            avgFrameMs = avgMs,
            minFrameMs = minMs,
            maxFrameMs = maxMs,
            recentFrameMs = frameDurationsMs.toList(),
            sampleCount = frameDurationsMs.size,
        )
    }

    fun reset() {
        frameDurationsMs.clear()
        lastFrameNanos = NO_FRAME_TIMESTAMP
    }

    companion object {
        const val DEFAULT_WINDOW_SIZE = 60
        private const val NO_FRAME_TIMESTAMP = -1L
        private const val NANOS_PER_MILLISECOND = 1_000_000f
        private const val MILLISECONDS_PER_SECOND = 1_000f
        private const val MIN_VALID_FRAME_GAP_NANOS = 1_000_000L // 1 ms (up to 1000 Hz)
        private const val MAX_VALID_FRAME_GAP_NANOS = 1_500_000_000L // 1.5 s pause cutoff
    }
}
