package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.WatchReportUiState
import com.harrikirik.rescheck.wear.WatchReportPayload
import com.harrikirik.rescheck.wear.WatchReportUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class SpecViewModelTest {

    private val entries = listOf(
        SpecEntry(
            id = "a",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Model",
            value = "Pixel 9",
            description = "Hardware product name",
        ),
        SpecEntry(
            id = "b",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Refresh rate",
            value = "120.00 Hz",
            description = "Vertical panel refresh frequency",
        ),
        SpecEntry(
            id = "c",
            categoryType = SpecCategoryType.SCREEN,
            sectionTitle = "Device screen",
            key = "Screen density",
            value = "420 dpi (420DPI)",
            description = "Resource bucket density",
        ),
        SpecEntry(
            id = "d",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Device memory",
            key = "Device memory class",
            value = "256 MB",
            description = "Standard Java heap limit",
        ),
    )

    @Test
    fun filterEntries_filtersByCategoryAndQueryAcrossFields() {
        val displayOnly = SpecViewModel.filterEntries(entries, SpecCategoryType.DISPLAY, "")
        assertEquals(listOf("b"), displayOnly.map { it.id })

        val descriptionMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "resource bucket")
        assertEquals(listOf("c"), descriptionMatch.map { it.id })

        val valueMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "120.00")
        assertEquals(listOf("b"), valueMatch.map { it.id })

        val pairMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "Screen density: 420 dpi (420DPI)")
        assertEquals(listOf("c"), pairMatch.map { it.id })

        val videoEntry = SpecEntry(
            id = "video_codec_hevc",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Video playback",
            key = "H.265 (HEVC)",
            value = "Hardware · 4K 60fps",
            description = "HEVC decoder",
            apiReference = "MediaCodecInfo (video/hevc) · c2.qti.hevc.decoder",
            chipValues = listOf("4K 60fps", "Tunneled"),
        )
        val chipMatch = SpecViewModel.filterEntries(entries + videoEntry, SpecCategoryType.HARDWARE, "Tunneled")
        assertEquals(listOf("video_codec_hevc"), chipMatch.map { it.id })

        val decoderNameMatch = SpecViewModel.filterEntries(entries + videoEntry, SpecCategoryType.ALL, "c2.qti.hevc")
        assertEquals(listOf("video_codec_hevc"), decoderNameMatch.map { it.id })
    }

    @Test
    fun mergeVideoEntries_insertsBeforeXrAndReplacesPreviousVideoEntries() {
        val base = listOf(
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
            SpecEntry("xr_platform_apis", SpecCategoryType.HARDWARE, "XR", "XR APIs", "Spatial", ""),
        )
        val initialVideo = listOf(
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "HEVC", ""),
            SpecEntry("video_codec_av1", SpecCategoryType.HARDWARE, "Video playback", "AV1", "SW", ""),
        )
        val refreshedVideo = listOf(
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "AV1 / HEVC", ""),
            SpecEntry("video_widevine_drm", SpecCategoryType.HARDWARE, "Video playback", "Widevine", "L1", ""),
        )

        val merged = SpecViewModel.mergeVideoEntries(base, initialVideo)
        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "video_codec_av1", "xr_platform_apis"),
            merged.map { it.id },
        )

        val replaced = SpecViewModel.mergeVideoEntries(merged, refreshedVideo)
        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "video_widevine_drm", "xr_platform_apis"),
            replaced.map { it.id },
        )
    }

    @Test
    fun mergeAudioAndVideoEntries_keepVideoBeforeAudioBeforeCameraAndXr() {
        val base = listOf(
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
            SpecEntry("camera_overview", SpecCategoryType.HARDWARE, "Cameras", "Cameras", "2 cameras", ""),
            SpecEntry("xr_platform_apis", SpecCategoryType.HARDWARE, "XR", "XR APIs", "Spatial", ""),
        )
        val audio = listOf(
            SpecEntry("audio_active_output", SpecCategoryType.HARDWARE, "Audio & surround", "Active output", "Speaker", ""),
            SpecEntry("audio_spatial", SpecCategoryType.HARDWARE, "Audio & surround", "Spatial", "Supported", ""),
        )
        val video = listOf(
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "AV1", ""),
        )

        val withAudioFirst = SpecViewModel.mergeAudioEntries(base, audio)
        val withBoth = SpecViewModel.mergeVideoEntries(withAudioFirst, video)
        assertEquals(
            listOf(
                "hw_vulkan_version",
                "video_recommended_encode",
                "audio_active_output",
                "audio_spatial",
                "camera_overview",
                "xr_platform_apis",
            ),
            withBoth.map { it.id },
        )
    }

    @Test
    fun mergeCameraEntries_insertsAfterVideoBeforeXrAndReplacesOnRefresh() {
        val base = listOf(
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "AV1", ""),
            SpecEntry("xr_platform_apis", SpecCategoryType.HARDWARE, "XR", "XR APIs", "Spatial", ""),
        )
        val initialCameras = listOf(
            SpecEntry("camera_overview", SpecCategoryType.HARDWARE, "Cameras", "Camera overview", "2 cameras", ""),
            SpecEntry("camera_id_0", SpecCategoryType.HARDWARE, "Cameras", "Back camera (ID 0)", "50 MP", ""),
        )
        val refreshedCameras = listOf(
            SpecEntry("camera_overview", SpecCategoryType.HARDWARE, "Cameras", "Camera overview", "3 cameras", ""),
            SpecEntry("camera_id_2", SpecCategoryType.HARDWARE, "Cameras", "External camera (ID 2)", "2.1 MP", ""),
        )

        val merged = SpecViewModel.mergeCameraEntries(base, initialCameras)
        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "camera_overview", "camera_id_0", "xr_platform_apis"),
            merged.map { it.id },
        )

        val replaced = SpecViewModel.mergeCameraEntries(merged, refreshedCameras)
        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "camera_overview", "camera_id_2", "xr_platform_apis"),
            replaced.map { it.id },
        )

        val cleared = SpecViewModel.mergeCameraEntries(replaced, emptyList())
        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "xr_platform_apis"),
            cleared.map { it.id },
        )
    }

    @Test
    fun mergeVideoEntries_insertsBeforeExistingCameraEntriesWhenVideoArrivesSecond() {
        val withCameras = listOf(
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
            SpecEntry("camera_overview", SpecCategoryType.HARDWARE, "Cameras", "Camera overview", "2 cameras", ""),
            SpecEntry("xr_platform_apis", SpecCategoryType.HARDWARE, "XR", "XR APIs", "Spatial", ""),
        )
        val video = listOf(
            SpecEntry("video_recommended_encode", SpecCategoryType.HARDWARE, "Video playback", "Target", "AV1", ""),
        )

        val merged = SpecViewModel.mergeVideoEntries(withCameras, video)

        assertEquals(
            listOf("hw_vulkan_version", "video_recommended_encode", "camera_overview", "xr_platform_apis"),
            merged.map { it.id },
        )
    }

    @Test
    fun mergeGpuAndWebViewEntries_placeEntriesInExpectedSections() {
        val base = listOf(
            SpecEntry("device_model", SpecCategoryType.DEVICE, "Device", "Model", "Pixel 8 Pro", ""),
            SpecEntry("device_java_vm", SpecCategoryType.DEVICE, "Device", "Java VM", "2.1.0", ""),
            SpecEntry("hw_opengl_version", SpecCategoryType.HARDWARE, "Graphics", "OpenGL ES", "3.2", ""),
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
        )
        val gpu = listOf(SpecEntry("hw_gpu_renderer", SpecCategoryType.HARDWARE, "Graphics", "GPU", "Mali-G715 · ARM", ""))
        val webView = listOf(
            SpecEntry(
                "device_webview",
                SpecCategoryType.DEVICE,
                "Device",
                "Android System WebView",
                "134.0 (com.google.android.webview)",
                "",
            ),
        )

        val withGpu = SpecViewModel.mergeGpuEntries(base, gpu)
        val withBoth = SpecViewModel.mergeWebViewEntries(withGpu, webView)

        assertEquals(
            listOf("device_model", "device_java_vm", "device_webview", "hw_gpu_renderer", "hw_opengl_version", "hw_vulkan_version"),
            withBoth.map { it.id },
        )
    }

    @Test
    fun selectionHelpers_supportCtrlToggleAndShiftRange() {
        var selection = SpecViewModel.SelectionState()
        selection = SpecViewModel.updateToggleSelection(selection, "a")
        assertEquals(setOf("a"), selection.selectedIds)
        assertEquals("a", selection.anchorId)

        selection = SpecViewModel.updateRangeSelection(selection, entries, "c")
        assertEquals(setOf("a", "b", "c"), selection.selectedIds)

        selection = SpecViewModel.updateToggleSelection(selection, "b")
        assertEquals(setOf("a", "c"), selection.selectedIds)
    }

    @Test
    fun watchReportReconciliation_waitsForRequestedTimestampAndIgnoresStaleCache() {
        val stale = watchReport(model = "Old Watch", ts = 1_000L)
        val fresh = watchReport(model = "Pixel Watch 3", ts = 2_000L)

        var state = SpecViewModel.openWatchReportState(WatchReportUiState(), expectedTimestampMs = 2_000L)
        assertTrue(state.isVisible)
        assertTrue(state.isLoading)
        assertNull(state.visiblePayload)

        // Initial cached read returns an older report: keep waiting for the requested one and hide stale preview.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.InitialCache(stale))
        assertTrue(state.isLoading)
        assertEquals(stale, state.payload)
        assertNull(state.visiblePayload)

        // Fresh live report arrives: ends loading and displays fresh payload.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.Live(fresh))
        assertFalse(state.isLoading)
        assertEquals(fresh, state.visiblePayload)

        // A later out-of-order older cache read must not overwrite the newer report.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.InitialCache(stale))
        assertEquals(fresh, state.payload)
        assertEquals(fresh, state.visiblePayload)
    }

    @Test
    fun watchReportReconciliation_handlesAlreadySyncedReportAndKeepsStaleHiddenAfterTimeout() {
        val fresh = watchReport(model = "Pixel Watch 3", ts = 5_000L)
        val newer = watchReport(model = "Pixel Watch 3", ts = 9_000L)

        // Already synced before deep link arrives: opens immediately without loading spinner.
        val existing = WatchReportUiState(payload = fresh)
        val opened = SpecViewModel.openWatchReportState(existing, expectedTimestampMs = 5_000L)
        assertTrue(opened.isVisible)
        assertFalse(opened.isLoading)
        assertEquals(fresh, opened.visiblePayload)

        // If timeout clears isLoading while only an older cached report exists, keep stale payload hidden.
        val waiting = SpecViewModel.openWatchReportState(existing, expectedTimestampMs = 9_000L)
        assertTrue(waiting.isLoading)
        assertNull(waiting.visiblePayload)
        val timedOut = waiting.copy(isLoading = false)
        assertNull(timedOut.visiblePayload)

        // If the matching report arrives after timeout while the dialog is still open, it appears immediately.
        val arrivedLate = SpecViewModel.reconcileWatchReportState(timedOut, WatchReportUpdate.Live(newer))
        assertFalse(arrivedLate.isLoading)
        assertEquals(newer, arrivedLate.visiblePayload)
    }

    private fun watchReport(model: String, ts: Long) = WatchReportPayload(
        watchModel = model,
        timestampMs = ts,
        plainText = "Model: $model",
        markdown = "# $model",
        json = "{\"model\":\"$model\"}",
    )
}
