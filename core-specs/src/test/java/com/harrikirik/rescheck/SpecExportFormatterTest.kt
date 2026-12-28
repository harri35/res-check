package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.SpecExportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecExportFormatterTest {

    private val entries = listOf(
        SpecEntry(
            id = "device_model",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Model",
            value = "Pixel \"Pro\"",
            description = "Device model\nLine 2",
            apiReference = "Build.MODEL",
        ),
        SpecEntry(
            id = "screen_density",
            categoryType = SpecCategoryType.SCREEN,
            sectionTitle = "Device screen",
            key = "Screen density",
            value = "420 dpi (420DPI)",
            description = "Pixel density",
        ),
    )

    @Test
    fun toPlainText_groupsSectionsAndFormatsPairs() {
        val expected = """
            Device general info
            Model: Pixel "Pro"

            Device screen
            Screen density: 420 dpi (420DPI)
        """.trimIndent()
        assertEquals(expected, SpecExportFormatter.toPlainText(entries))
    }

    @Test
    fun toMarkdown_formatsHeadersAndBullets() {
        val markdown = SpecExportFormatter.toMarkdown(entries, "ResCheck Test")
        assertTrue(markdown.startsWith("# ResCheck Test"))
        assertTrue(markdown.contains("## Device general info"))
        assertTrue(markdown.contains("- **Model**: `Pixel \"Pro\"`"))
        assertTrue(markdown.contains("## Device screen"))
    }

    @Test
    fun toJson_escapesQuotesAndNewlines() {
        val json = SpecExportFormatter.toJson(entries)
        assertTrue(json.contains("\"value\": \"Pixel \\\"Pro\\\"\""))
        assertTrue(json.contains("\"description\": \"Device model\\nLine 2\""))
        assertTrue(json.contains("\"apiReference\": \"Build.MODEL\""))
    }

    @Test
    fun toJson_escapesControlCharacters() {
        val controlEntry = listOf(
            SpecEntry(
                id = "ctrl",
                categoryType = SpecCategoryType.DEVICE,
                sectionTitle = "Test",
                key = "Ctrl",
                value = "a\bb\u000Cc\u0001d",
                description = "Control chars",
            ),
        )
        val json = SpecExportFormatter.toJson(controlEntry)
        assertTrue(json.contains("\"value\": \"a\\bb\\fc\\u0001d\""))
    }

    @Test
    fun exportFormats_includeVideoPlaybackSectionCleanly() {
        val videoEntries = entries + listOf(
            SpecEntry(
                id = "video_codec_hevc",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Video playback",
                key = "H.265 (HEVC)",
                value = "Hardware · 4K 60fps · 10-bit HDR",
                description = "HEVC decoder support",
                apiReference = "MediaCodecInfo (video/hevc) · c2.qti.hevc.decoder",
            ),
            SpecEntry(
                id = "video_widevine_drm",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Video playback",
                key = "Widevine DRM",
                value = "L1 (Hardware) · HDCP 2.3",
                description = "Widevine DRM security level",
            ),
        )

        val plain = SpecExportFormatter.toPlainText(videoEntries)
        val md = SpecExportFormatter.toMarkdown(videoEntries)
        val json = SpecExportFormatter.toJson(videoEntries)

        assertTrue(plain.contains("Video playback\nH.265 (HEVC): Hardware · 4K 60fps · 10-bit HDR"))
        assertTrue(md.contains("## Video playback"))
        assertTrue(md.contains("- **Widevine DRM**: `L1 (Hardware) · HDCP 2.3`"))
        assertTrue(json.contains("\"id\": \"video_codec_hevc\""))
        assertTrue(json.contains("\"section\": \"Video playback\""))
    }

    @Test
    fun exportFormats_includeCamerasSectionCleanly() {
        val cameraEntries = entries + listOf(
            SpecEntry(
                id = "camera_overview",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Cameras",
                key = "Camera overview",
                value = "2 cameras (1 Back, 1 Front) · Up to LEVEL_3",
                description = "Camera2 overview",
            ),
            SpecEntry(
                id = "camera_id_0",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Cameras",
                key = "Back logical camera (ID 0)",
                value = "50 MP · f/1.68 · 3 lenses · LEVEL_3",
                description = "Static Camera2 metadata",
                apiReference = "CameraManager.getCameraCharacteristics(\"0\")",
            ),
        )

        val plain = SpecExportFormatter.toPlainText(cameraEntries)
        val md = SpecExportFormatter.toMarkdown(cameraEntries)
        val json = SpecExportFormatter.toJson(cameraEntries)

        assertTrue(plain.contains("Cameras\nCamera overview: 2 cameras (1 Back, 1 Front) · Up to LEVEL_3"))
        assertTrue(md.contains("## Cameras"))
        assertTrue(md.contains("- **Back logical camera (ID 0)**: `50 MP · f/1.68 · 3 lenses · LEVEL_3`"))
        assertTrue(json.contains("\"id\": \"camera_id_0\""))
        assertTrue(json.contains("\"section\": \"Cameras\""))
    }
}
