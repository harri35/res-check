package com.harrikirik.rescheck

import com.harrikirik.rescheck.util.FrameRateTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class FrameRateTrackerTest {

    @Test
    fun onFrame_measuresSteady120HzAnd60HzAccurately() {
        val tracker120 = FrameRateTracker()
        val step120 = 8_333_333L
        var t = 1_000_000_000L
        var snap = tracker120.onFrame(t)
        assertEquals(0, snap.sampleCount)
        repeat(10) {
            t += step120
            snap = tracker120.onFrame(t)
        }
        assertEquals(10, snap.sampleCount)
        assertEquals(120.0f, snap.measuredFps, 0.5f)
        assertEquals(8.33f, snap.avgFrameMs, 0.05f)

        val tracker60 = FrameRateTracker()
        val step60 = 16_666_667L
        t = 1_000_000_000L
        tracker60.onFrame(t)
        repeat(10) {
            t += step60
            snap = tracker60.onFrame(t)
        }
        assertEquals(60.0f, snap.measuredFps, 0.5f)
        assertEquals(16.67f, snap.avgFrameMs, 0.05f)
    }

    @Test
    fun onFrame_ignoresLongIdlePauseGapsAndTracksJitter() {
        val tracker = FrameRateTracker()
        var t = 1_000_000_000L
        tracker.onFrame(t)
        t += 8_000_000L // 8 ms
        tracker.onFrame(t)
        t += 12_000_000L // 12 ms
        tracker.onFrame(t)
        t += 3_000_000_000L // 3 s background pause -> ignored
        val afterPause = tracker.onFrame(t)

        assertEquals(2, afterPause.sampleCount)
        assertEquals(8.0f, afterPause.minFrameMs, 0.01f)
        assertEquals(12.0f, afterPause.maxFrameMs, 0.01f)
        assertEquals(10.0f, afterPause.avgFrameMs, 0.01f)
        assertEquals(100.0f, afterPause.measuredFps, 0.1f)
    }

    @Test
    fun onFrame_capsRollingWindowAndResetClearsSamples() {
        val tracker = FrameRateTracker(windowSize = 5)
        var t = 0L
        repeat(12) {
            t += 16_000_000L
            tracker.onFrame(t)
        }
        val snap = tracker.snapshot()
        assertEquals(5, snap.sampleCount)
        assertEquals(5, snap.recentFrameMs.size)

        tracker.reset()
        val cleared = tracker.snapshot()
        assertEquals(0, cleared.sampleCount)
        assertTrue(cleared.recentFrameMs.isEmpty())
    }
}
