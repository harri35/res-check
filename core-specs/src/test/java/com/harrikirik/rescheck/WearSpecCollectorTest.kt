package com.harrikirik.rescheck

import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.DeviceIdentity
import com.harrikirik.rescheck.util.WearSpecCollector
import com.harrikirik.rescheck.wear.WatchReportContract
import com.harrikirik.rescheck.wear.WatchReportPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class WearSpecCollectorTest {

    @Test
    fun isLargeWatchScreen_usesOfficial225dpBreakpoint() {
        assertFalse(WearSpecCollector.isLargeWatchScreen(192))
        assertFalse(WearSpecCollector.isLargeWatchScreen(224))
        assertTrue(WearSpecCollector.isLargeWatchScreen(225))
        assertTrue(WearSpecCollector.isLargeWatchScreen(227))
        assertTrue(WearSpecCollector.isLargeWatchScreen(240))
    }

    @Test
    fun resolveHighlights_watchGetsWearHighlightsAndSkipsPhoneCompactErgonomics() {
        val entries = listOf(
            SpecEntry(
                id = "device_model",
                categoryType = SpecCategoryType.DEVICE,
                sectionTitle = "Device",
                key = "Model",
                value = "Google Pixel Watch 3",
                description = "",
            ),
            SpecEntry(
                id = "display_0_physical_size",
                categoryType = SpecCategoryType.DISPLAY,
                sectionTitle = "Display",
                key = "Physical size",
                value = "1.4 inches",
                description = "",
            ),
            SpecEntry(
                id = "wear_screen_shape",
                categoryType = SpecCategoryType.SCREEN,
                sectionTitle = "Screen",
                key = "Watch screen shape",
                value = "Round",
                description = "",
            ),
            SpecEntry(
                id = "wear_size_tier",
                categoryType = SpecCategoryType.SCREEN,
                sectionTitle = "Screen",
                key = "Wear screen tier",
                value = "Large (227 dp)",
                description = "",
            ),
            SpecEntry(
                id = "wear_sensors_summary",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Watch hardware & sensors",
                key = "Watch sensors",
                value = "Heart rate, Off-body detect, Barometer, Compass",
                description = "",
                visualKind = SpecVisualKind.CHIP_LIST,
                chipValues = listOf("Heart rate", "Off-body detect", "Barometer", "Compass"),
            ),
        )

        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 227, windowHeightDp = 227),
            identity = DeviceIdentity(
                deviceCodename = "selene",
                model = "Google Pixel Watch 3",
                manufacturer = "Google",
                sdkInt = 35,
            ),
        )

        assertEquals(R.string.fun_fact_pixel_watch, result.funFactRes)
        assertTrue(result.specs.any { it.category == HighlightCategory.WEAR_DEVICE })
        assertFalse(result.specs.any { it.category == HighlightCategory.COMPACT_ERGONOMICS })
    }

    @Test
    fun watchReportContract_definesConsistentDeepLinkAndPayload() {
        assertEquals("rescheck://watch-report", WatchReportContract.DEEP_LINK_URI)
        assertEquals(
            "rescheck://watch-report?ts=1700000000000",
            WatchReportContract.buildDeepLinkUri(1_700_000_000_000L),
        )
        val payload = WatchReportPayload(
            watchModel = "Pixel Watch 3",
            timestampMs = 1_700_000_000_000L,
            plainText = "Model: Pixel Watch 3",
            markdown = "# Pixel Watch 3",
            json = "{\"specs\":[]}",
        )
        assertEquals("Pixel Watch 3", payload.watchModel)
    }
}
