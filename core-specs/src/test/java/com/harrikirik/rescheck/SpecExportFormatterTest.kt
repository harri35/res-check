package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.AudioOutputRouteDetail
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.model.PhysicalCameraLensDetail
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.ResolutionExplainerReason
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.util.SpecExportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun exportFormats_includeRichStructuredDetailsInMarkdownAndJsonOnly() {
        val richEntries = sampleRichStructuredEntries()
        val plain = SpecExportFormatter.toPlainText(richEntries)
        val md = SpecExportFormatter.toMarkdown(richEntries)
        val json = SpecExportFormatter.toJson(richEntries)

        assertFalse(plain.contains("Lens 2:"))
        assertFalse(plain.contains("c2.exynos.hevc.decoder"))

        assertTrue(md.contains("Sensor: 9.8 × 7.3 mm"))
        assertTrue(md.contains("Capabilities: RAW, OIS"))
        assertTrue(md.contains("Lens 2: 50.1 MP · f/1.68 · 6.9 mm (24 mm eq.) · 9.8 × 7.3 mm · OIS"))
        assertTrue(md.contains("Cropped/virtual sub-IDs: 5, 6"))
        assertTrue(md.contains("Profile/Level: Main 10 HDR10 @ L5.1"))
        assertTrue(md.contains("Decoders: c2.exynos.hevc.decoder"))
        assertTrue(md.contains("Usable: 1080 × 2209 px (411 × 842 dp)"))
        assertTrue(md.contains("Reason: SYSTEM_BARS_AND_CUTOUTS"))
        assertTrue(md.contains("Details: Accelerometer, Gyroscope, Barometer"))

        assertTrue(json.contains("\"physicalLenses\": ["))
        assertTrue(json.contains("\"croppedSubCameraIds\": [\"5\", \"6\"]"))
        assertTrue(json.contains("\"maxProfileLevel\": \"Main 10 HDR10 @ L5.1\""))
        assertTrue(json.contains("\"reason\": \"SYSTEM_BARS_AND_CUTOUTS\""))
        assertTrue(json.contains("\"chips\": [\"Accelerometer\", \"Gyroscope\", \"Barometer\"]"))
        assertTrue(json.contains("\"developerTip\": \"Check wake-up sensors carefully.\""))
    }

    @Test
    fun exportFormats_includeAudioDetailInMarkdownAndJsonOnly() {
        val audioEntries = entries + listOf(
            SpecEntry(
                id = "audio_active_output",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = "Audio & surround",
                key = "Active audio output",
                value = "HDMI eARC · 192 kHz · 7.1 ch",
                description = "Active audio route",
                chipValues = listOf("HDMI eARC", "Built-in speaker"),
                audioDetail = AudioDetail(
                    activeRouteLabel = "HDMI eARC",
                    hasSurroundPassthrough = true,
                    directFormatChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Dolby TrueHD"),
                    hiResPcmChips = listOf("PCM 24-bit"),
                    decoderChips = listOf("Opus", "FLAC"),
                    featureChips = listOf("Pro Audio"),
                    connectedOutputs = listOf(
                        AudioOutputRouteDetail(
                            typeLabel = "HDMI eARC",
                            isActive = true,
                            maxSampleRateLabel = "192 kHz",
                            maxChannelsLabel = "7.1 ch",
                            formatChips = listOf("Dolby Atmos (E-AC-3 JOC)"),
                        ),
                    ),
                ),
            ),
        )

        val plain = SpecExportFormatter.toPlainText(audioEntries)
        val md = SpecExportFormatter.toMarkdown(audioEntries)
        val json = SpecExportFormatter.toJson(audioEntries)

        assertTrue(plain.contains("Active audio output: HDMI eARC · 192 kHz · 7.1 ch"))
        assertFalse(plain.contains("Direct/passthrough:"))

        assertTrue(md.contains("## Audio & surround"))
        assertTrue(md.contains("Direct/passthrough: Dolby Atmos (E-AC-3 JOC), Dolby TrueHD"))
        assertTrue(md.contains("Hi-Res PCM: PCM 24-bit"))
        assertTrue(md.contains("On-device decoders: Opus, FLAC"))
        assertTrue(md.contains("Features: Pro Audio"))
        assertTrue(md.contains("Output: HDMI eARC (active) · 192 kHz · 7.1 ch · Dolby Atmos (E-AC-3 JOC)"))
        assertFalse(md.contains("  - Details: HDMI eARC"))

        assertTrue(json.contains("\"audio\": {"))
        assertTrue(json.contains("\"activeRoute\": \"HDMI eARC\""))
        assertTrue(json.contains("\"hasSurroundPassthrough\": true"))
        assertTrue(json.contains("\"directFormats\": [\"Dolby Atmos (E-AC-3 JOC)\", \"Dolby TrueHD\"]"))
        assertTrue(json.contains("\"hiResPcm\": [\"PCM 24-bit\"]"))
        assertTrue(json.contains("\"decoders\": [\"Opus\", \"FLAC\"]"))
        assertTrue(json.contains("\"connectedOutputs\": [{\"type\": \"HDMI eARC\", \"isActive\": true"))
    }

    private fun sampleRichStructuredEntries(): List<SpecEntry> =
        sampleRichCameraAndVideoEntries() + sampleRichDisplayAndSensorEntries()

    private fun sampleRichCameraAndVideoEntries(): List<SpecEntry> = listOf(
        SpecEntry(
            id = "camera_id_0",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Cameras",
            key = "Back logical camera (ID 0)",
            value = "50.1 MP · f/1.68 · 3 lenses · FULL",
            description = "Camera2 metadata",
            cameraDetail = CameraDetail(
                cameraId = "0",
                facingLabel = "Back",
                hardwareLevel = CameraHardwareLevel.FULL,
                isLogicalMultiCamera = true,
                sensorSizeLabel = "9.8 × 7.3 mm",
                focalLengthLabel = "6.9 mm (24 mm eq.)",
                maxPhotoSizeLabel = "4080 × 3072",
                maxVideoSizeLabel = "4K 60fps",
                zoomRangeLabel = "0.5× – 30×",
                capabilityChips = listOf("RAW", "OIS"),
                extensionChips = listOf("Night"),
                physicalLenses = listOf(
                    PhysicalCameraLensDetail("2", "50.1 MP", "f/1.68", "6.9 mm (24 mm eq.)", "9.8 × 7.3 mm", true),
                ),
                croppedSubCameraIds = listOf("5", "6"),
            ),
        ),
        SpecEntry(
            id = "video_codec_hevc",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Video playback",
            key = "H.265 (HEVC)",
            value = "Hardware · 4K 60fps · 10-bit HDR",
            description = "HEVC support",
            videoCodecDetail = VideoCodecDetail(
                codecTitle = "H.265 (HEVC)",
                mimeType = "video/hevc",
                isSupported = true,
                isHardwareAccelerated = true,
                hasSoftwareFallback = true,
                maxProfileLevel = "Main 10 HDR10 @ L5.1",
                maxBitrateLabel = "120 Mbps",
                hdrFormats = listOf("HDR10", "HLG"),
                features = listOf("Secure (DRM)"),
                decoderNames = listOf("c2.exynos.hevc.decoder"),
                maxInstances = 16,
            ),
        ),
    )

    private fun sampleRichDisplayAndSensorEntries(): List<SpecEntry> = listOf(
        SpecEntry(
            id = "display_0_resolution_px",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Physical resolution (px)",
            value = "1080x2400 px",
            description = "Resolution",
            resolutionExplainer = ResolutionExplainerDetail(
                physicalWidthPx = 1080,
                physicalHeightPx = 2400,
                windowWidthPx = 1080,
                windowHeightPx = 2400,
                windowWidthDp = 411,
                windowHeightDp = 914,
                usableWidthDp = 411,
                usableHeightDp = 842,
                usableWidthPx = 1080,
                usableHeightPx = 2209,
                reason = ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS,
            ),
        ),
        SpecEntry(
            id = "hw_sensors_count",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Sensors",
            key = "Hardware sensors",
            value = "47 sensors (12 wake-up)",
            description = "Sensor inventory",
            developerTip = "Check wake-up sensors carefully.",
            chipValues = listOf("Accelerometer", "Gyroscope", "Barometer"),
        ),
    )
}
