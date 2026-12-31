package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.ResolutionExplainerReason
import com.harrikirik.rescheck.util.DisplayResolutionAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayResolutionAnalyzerTest {

    @Test
    fun `detects TV UI scaling when 4K TV runs 1080p UI framebuffer`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 3840,
            physicalHeightPx = 2160,
            windowWidthPx = 1920,
            windowHeightPx = 1080,
            windowWidthDp = 960,
            windowHeightDp = 540,
            usableWidthPx = 1920,
            usableHeightPx = 1080,
            density = 2f,
            isTvDevice = true,
        )

        assertNotNull(result)
        assertEquals(ResolutionExplainerReason.TV_UI_SCALING, result!!.reason)
        assertEquals(3840, result.physicalWidthPx)
        assertEquals(2160, result.physicalHeightPx)
        assertEquals(1920, result.windowWidthPx)
        assertEquals(1080, result.windowHeightPx)
    }

    @Test
    fun `detects system bars and cutouts on edge-to-edge phone using inset-subtracted pixels`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 1080,
            physicalHeightPx = 2400,
            windowWidthPx = 1080,
            windowHeightPx = 2400,
            windowWidthDp = 411,
            windowHeightDp = 914,
            usableWidthPx = 1080,
            usableHeightPx = 2209,
            density = 2.625f,
            isTvDevice = false,
        )

        assertNotNull(result)
        assertEquals(ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS, result!!.reason)
        assertEquals(1080, result.usableWidthPx)
        assertEquals(2209, result.usableHeightPx)
        assertEquals(411, result.usableWidthDp)
        assertEquals(842, result.usableHeightDp)
    }

    @Test
    fun `detects multi-window or scaled window when window is smaller than physical panel`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 1080,
            physicalHeightPx = 2400,
            windowWidthPx = 1080,
            windowHeightPx = 1200,
            windowWidthDp = 411,
            windowHeightDp = 457,
            usableWidthPx = 1080,
            usableHeightPx = 1129,
            density = 2.625f,
            isTvDevice = false,
        )

        assertNotNull(result)
        assertEquals(ResolutionExplainerReason.MULTI_WINDOW_OR_SCALED, result!!.reason)
    }

    @Test
    fun `handles landscape orientation without falsely triggering multi-window`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 1080,
            physicalHeightPx = 2400,
            windowWidthPx = 2400,
            windowHeightPx = 1080,
            windowWidthDp = 914,
            windowHeightDp = 411,
            usableWidthPx = 2258,
            usableHeightPx = 1080,
            density = 2.625f,
            isTvDevice = false,
        )

        assertNotNull(result)
        assertEquals(ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS, result!!.reason)
    }

    @Test
    fun `returns exact match when physical, window, and usable areas align`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 1920,
            physicalHeightPx = 1080,
            windowWidthPx = 1920,
            windowHeightPx = 1080,
            windowWidthDp = 960,
            windowHeightDp = 540,
            usableWidthPx = 1920,
            usableHeightPx = 1080,
            density = 2f,
            isTvDevice = true,
        )

        assertNotNull(result)
        assertEquals(ResolutionExplainerReason.EXACT_MATCH, result!!.reason)
    }

    @Test
    fun `returns null when physical dimensions are invalid`() {
        val result = DisplayResolutionAnalyzer.analyze(
            physicalWidthPx = 0,
            physicalHeightPx = 2400,
            windowWidthPx = 1080,
            windowHeightPx = 2400,
            windowWidthDp = 411,
            windowHeightDp = 914,
            usableWidthPx = 1080,
            usableHeightPx = 2209,
            density = 2.625f,
            isTvDevice = false,
        )

        assertNull(result)
    }

    @Test
    fun `deduplicates identical supported display modes`() {
        val modes = listOf(
            DisplayResolutionAnalyzer.RawDisplayMode(1344, 2992, 120f),
            DisplayResolutionAnalyzer.RawDisplayMode(1344, 2992, 120f),
            DisplayResolutionAnalyzer.RawDisplayMode(1008, 2244, 120f),
            DisplayResolutionAnalyzer.RawDisplayMode(1008, 2244, 120f),
            DisplayResolutionAnalyzer.RawDisplayMode(1344, 2992, 60f),
            DisplayResolutionAnalyzer.RawDisplayMode(1008, 2244, 60f),
        )

        assertEquals(
            listOf(
                "1344x2992 @ 120.00Hz",
                "1008x2244 @ 120.00Hz",
                "1344x2992 @ 60.00Hz",
                "1008x2244 @ 60.00Hz",
            ),
            DisplayResolutionAnalyzer.formatUniqueSupportedModes(modes),
        )
    }

    @Test
    fun `detects higher supported resolution mode when active mode is lower`() {
        val modes = listOf(
            DisplayResolutionAnalyzer.RawDisplayMode(1008, 2244, 120f),
            DisplayResolutionAnalyzer.RawDisplayMode(1344, 2992, 120f),
        )

        assertEquals(1344 to 2992, DisplayResolutionAnalyzer.resolveHigherResolutionMode(1008, 2244, modes))
        assertNull(DisplayResolutionAnalyzer.resolveHigherResolutionMode(1344, 2992, modes))
    }
}
