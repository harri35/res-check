package com.harrikirik.rescheck

import com.harrikirik.rescheck.ui.tools.normalizedTrackPosition
import org.junit.Assert.assertEquals
import org.junit.Test

@Suppress("MagicNumber")
class RefreshRateTrackMathTest {

    @Test
    fun normalizedTrackPosition_handlesBoundsAndCenter() {
        assertEquals(0.5f, normalizedTrackPosition(50f, 0f), 0.001f)
        assertEquals(0.5f, normalizedTrackPosition(500f, 1000f), 0.001f)
        // Puck width is 14% = 140px; half puck = 70px -> maps to 0.0, 930px -> maps to 1.0
        assertEquals(0f, normalizedTrackPosition(70f, 1000f), 0.001f)
        assertEquals(1f, normalizedTrackPosition(930f, 1000f), 0.001f)
        // Clamps out-of-bounds drag coordinates cleanly
        assertEquals(0f, normalizedTrackPosition(-50f, 1000f), 0.001f)
        assertEquals(1f, normalizedTrackPosition(1200f, 1000f), 0.001f)
    }
}
