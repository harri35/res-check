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
    fun filterForWear_excludesFoldableWindowClassVideoCameraWebViewAndPhoneSensors() {
        val entries = listOf(
            SpecEntry("screen_foldable_posture", SpecCategoryType.SCREEN, "Screen", "Foldable", "Flat", ""),
            SpecEntry("screen_window_size_class", SpecCategoryType.SCREEN, "Screen", "Class", "Compact", ""),
            SpecEntry("device_webview", SpecCategoryType.DEVICE, "Device", "WebView", "134.0", ""),
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "HEVC", ""),
            SpecEntry("video_codec_hevc", SpecCategoryType.HARDWARE, "Video playback", "H.265 (HEVC)", "Hardware", ""),
            SpecEntry("video_widevine_drm", SpecCategoryType.HARDWARE, "Video playback", "Widevine DRM", "L1", ""),
            SpecEntry("camera_overview", SpecCategoryType.HARDWARE, "Cameras", "Camera overview", "2 cameras", ""),
            SpecEntry("camera_id_0", SpecCategoryType.HARDWARE, "Cameras", "Back camera (ID 0)", "50 MP", ""),
            SpecEntry("audio_active_output", SpecCategoryType.HARDWARE, "Audio & surround", "Audio output", "Built-in speaker · 48 kHz", ""),
            SpecEntry("audio_surround_formats", SpecCategoryType.HARDWARE, "Audio & surround", "Surround", "Dolby Digital+", ""),
            SpecEntry("audio_spatial", SpecCategoryType.HARDWARE, "Audio & surround", "Spatial audio", "Supported", ""),
            SpecEntry("audio_pipeline_latency", SpecCategoryType.HARDWARE, "Audio & surround", "Pipeline", "48 kHz", ""),
            SpecEntry("hw_sensors_summary", SpecCategoryType.HARDWARE, "Sensors", "Key sensors", "Gyroscope", ""),
            SpecEntry("hw_sensors_count", SpecCategoryType.HARDWARE, "Sensors", "Total sensors", "20 sensors", ""),
            SpecEntry("hw_total_ram", SpecCategoryType.HARDWARE, "Memory", "RAM", "2.0 GB", ""),
            SpecEntry("hw_memory_page_size", SpecCategoryType.HARDWARE, "Memory", "Memory page size", "4 KB", ""),
            SpecEntry("hw_gpu_renderer", SpecCategoryType.HARDWARE, "Graphics", "GPU", "Adreno · Qualcomm", ""),
            SpecEntry("wear_screen_shape", SpecCategoryType.SCREEN, "Screen", "Shape", "Round", ""),
        )

        val filteredIds = WearSpecCollector.filterForWear(entries).map { it.id }

        assertEquals(
            listOf(
                "audio_active_output",
                "hw_total_ram",
                "hw_memory_page_size",
                "hw_gpu_renderer",
                "wear_screen_shape",
            ),
            filteredIds,
        )
    }

    @Test
    fun watchReportContract_definesConsistentDeepLinkAndPayload() {
        assertEquals("rescheck://watch-report", WatchReportContract.DEEP_LINK_URI)
        assertEquals(
            "rescheck://watch-report?ts=1700000000000",
            WatchReportContract.buildDeepLinkUri(1_700_000_000_000L),
        )
        assertEquals(
            "rescheck-dev://watch-report?ts=1700000000000",
            WatchReportContract.buildDeepLinkUri(1_700_000_000_000L, "rescheck-dev"),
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
