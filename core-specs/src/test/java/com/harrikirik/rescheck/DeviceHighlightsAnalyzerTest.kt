package com.harrikirik.rescheck

import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.LiveXrSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.model.XrSpatialCapability
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.CameraHighlightLabels
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.DeviceIdentity
import com.harrikirik.rescheck.util.VideoCodecProfileFormatter
import com.harrikirik.rescheck.util.XrSpecCollector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class DeviceHighlightsAnalyzerTest {

    @Test
    fun resolveHighlights_flagshipPhoneGetsFunFactAndTopFourHighlights() {
        val entries = listOf(
            entry("device_model", "Pixel 8 Pro"),
            entry("display_0_refresh_rate", "120.00 Hz"),
            entry("display_0_hdr", "HDR10, HLG", chips = listOf("HDR10", "HLG")),
            entry("display_0_physical_dpi", "487.68/490.301"),
            entry("screen_density", "480 dpi", dpi = 480, bucket = "XXHDPI"),
            entry("hw_max_memory", "512 MB"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(
                deviceCodename = "husky",
                model = "Pixel 8 Pro",
                manufacturer = "Google",
                sdkInt = 36,
            ),
        )

        assertEquals(R.string.fun_fact_pixel_8_pro, result.funFactRes)
        assertEquals(4, result.specs.size)
        assertEquals(HighlightCategory.REFRESH_RATE, result.specs[0].category)
        assertEquals(R.string.highlight_refresh_ultra_title, result.specs[0].titleRes)
        assertEquals(HighlightCategory.HDR_COLOR, result.specs[1].category)
        assertEquals(HighlightCategory.ANDROID_VERSION, result.specs[2].category)
        assertEquals(HighlightCategory.DISPLAY_CLARITY, result.specs[3].category)
    }

    @Test
    fun resolveHighlights_flagshipFoldablePrioritizesFoldableDisplayCameraAndVideo() {
        val cameraEntry = entry("camera_id_0", "12 MP · f/1.8 · 2 lenses · LEVEL_3").copy(
            cameraDetail = CameraDetail(
                cameraId = "0",
                facingLabel = "Back",
                hardwareLevel = CameraHardwareLevel.LEVEL_3,
                supportsRaw = true,
                hasOis = true,
            ),
        )
        val av1Entry = entry("video_codec_av1", "Hardware · 8K 60fps · 10-bit HDR").copy(
            videoCodecDetail = VideoCodecDetail(
                codecTitle = "AV1",
                mimeType = VideoCodecProfileFormatter.MIME_AV1,
                isSupported = true,
                isHardwareAccelerated = true,
                maxResolutionFps = "8K 60fps",
            ),
        )
        val entries = listOf(
            entry("device_model", "SM-F731B"),
            entry("display_0_refresh_rate", "120.00 Hz"),
            entry("display_0_hdr", "HDR10, HLG, HDR10+", chips = listOf("HDR10", "HLG", "HDR10+")),
            entry("display_0_physical_dpi", "428.625/424.405"),
            entry("screen_density", "450 dpi", dpi = 450, bucket = "XXHDPI"),
            cameraEntry,
            av1Entry,
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = 384,
                windowHeightDp = 939,
                foldablePosture = FoldablePosture.FLAT,
            ),
            identity = DeviceIdentity(
                deviceCodename = "b5q",
                model = "SM-F731B",
                manufacturer = "samsung",
                sdkInt = 37,
            ),
        )

        assertEquals(
            listOf(
                HighlightCategory.FORM_FACTOR,
                HighlightCategory.REFRESH_RATE,
                HighlightCategory.HDR_COLOR,
                HighlightCategory.CAMERA_SYSTEM,
            ),
            result.specs.map { it.category },
        )
    }

    @Test
    fun resolveHighlights_zoomedLogicalDpiOnSub400PpiPanelSuppressesSharpScreenHighlight() {
        val entries = listOf(
            entry("device_model", "GLK-LX1U"),
            entry("display_0_physical_dpi", "397.565/399.142"),
            entry("screen_density", "540 dpi (XXXHDPI)", dpi = 540, bucket = "XXXHDPI"),
            entry("hw_max_memory", "512 MB"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 320, windowHeightDp = 684),
            identity = DeviceIdentity(
                deviceCodename = "HWGLK",
                model = "GLK-LX1U",
                manufacturer = "HUAWEI",
                sdkInt = 29,
            ),
        )

        assertTrue(result.specs.none { it.category == HighlightCategory.DISPLAY_CLARITY })
    }

    @Test
    fun resolveHighlights_missingOrInvalidPhysicalDpiSuppressesSharpScreenHighlight() {
        val missingPhysicalResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Virtual Display"),
                entry("screen_density", "540 dpi (XXXHDPI)", dpi = 540, bucket = "XXXHDPI"),
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 320, windowHeightDp = 684),
            identity = DeviceIdentity(deviceCodename = "virt", model = "Virtual Display", manufacturer = "OEM", sdkInt = 34),
        )
        val zeroPhysicalResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Zero PPI Display"),
                entry("display_0_physical_dpi", "0.0/0.0"),
                entry("screen_density", "540 dpi (XXXHDPI)", dpi = 540, bucket = "XXXHDPI"),
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 320, windowHeightDp = 684),
            identity = DeviceIdentity(deviceCodename = "zero", model = "Zero PPI Display", manufacturer = "OEM", sdkInt = 34),
        )

        assertTrue(missingPhysicalResult.specs.none { it.category == HighlightCategory.DISPLAY_CLARITY })
        assertTrue(zeroPhysicalResult.specs.none { it.category == HighlightCategory.DISPLAY_CLARITY })
    }

    @Test
    fun resolveHighlights_wearDeviceKeepsCompactThreeHighlightCap() {
        val entries = listOf(
            entry("device_model", "Pixel Watch 3"),
            entry("wear_screen_shape", "Round"),
            entry("wear_size_tier", "Large watch (227 dp)"),
            entry("wear_sensors_summary", "Heart rate, Compass, Barometer", chips = listOf("Heart rate", "Compass", "Barometer")),
            entry("display_0_refresh_rate", "60.00 Hz"),
            entry("hw_supported_abis", "[arm64-v8a]", chips = listOf("arm64-v8a")),
            entry("hw_opengl_version", "OpenGL ES 3.2"),
            entry("hw_max_memory", "512 MB"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 227, windowHeightDp = 227),
            identity = DeviceIdentity(
                deviceCodename = "eos",
                model = "Pixel Watch 3",
                manufacturer = "Google",
                sdkInt = 35,
            ),
        )

        assertEquals(3, result.specs.size)
    }

    @Test
    fun resolveHighlights_olderTabletGetsClassicFactAndBigScreenHighlights() {
        val entries = listOf(
            entry("device_model", "SM-T820"),
            entry("display_0_refresh_rate", "60.00 Hz"),
            entry("display_0_hdr", "HDR10", chips = listOf("HDR10")),
            entry("screen_smallest_width_dp", "768 dp"),
            entry("display_0_physical_size", "9.7\""),
            entry("hw_supported_abis", "[arm64-v8a]", chips = listOf("arm64-v8a")),
            entry("hw_opengl_version", "OpenGL ES 3.2"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 1024, windowHeightDp = 768),
            identity = DeviceIdentity(
                deviceCodename = "gts3lwifi",
                model = "SM-T820",
                manufacturer = "samsung",
                sdkInt = 28,
            ),
        )

        assertEquals(R.string.fun_fact_galaxy_tab_s3, result.funFactRes)
        assertTrue(result.specs.any { it.category == HighlightCategory.HDR_COLOR })
        assertTrue(result.specs.any { it.category == HighlightCategory.FORM_FACTOR })
        val archHighlight = result.specs.first { it.category == HighlightCategory.MODERN_ARCHITECTURE }
        assertEquals(listOf("3.2"), archHighlight.titleArgs)
    }

    @Test
    fun resolveHighlights_lowRamBudgetPhoneFallsBackToPositiveHighlights() {
        val entries = listOf(
            entry("device_model", "Budget Phone"),
            entry("display_0_resolution_px", "720x1600 px"),
            entry("display_0_refresh_rate", "60.00 Hz"),
            entry("hw_low_ram", "Yes"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 360, windowHeightDp = 800),
            identity = DeviceIdentity(
                deviceCodename = "budget_x",
                model = "Budget Phone",
                manufacturer = "Generic",
                sdkInt = 30,
            ),
        )

        assertEquals(2, result.specs.size)
        assertEquals(HighlightCategory.LOW_RAM_EFFICIENCY, result.specs[0].category)
        assertEquals(HighlightCategory.RELIABLE_COMPANION, result.specs[1].category)
    }

    @Test
    fun resolveHighlights_foldableDevicePrioritizesFoldableHighlight() {
        val entries = listOf(
            entry("device_model", "Pixel 9 Pro Fold"),
            entry("display_0_refresh_rate", "60.00 Hz"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = 841,
                windowHeightDp = 701,
                foldablePosture = FoldablePosture.BOOK,
            ),
            identity = DeviceIdentity(
                deviceCodename = "comet",
                model = "Pixel 9 Pro Fold",
                manufacturer = "Google",
                sdkInt = 35,
            ),
        )

        assertEquals(R.string.fun_fact_pixel_fold, result.funFactRes)
        assertEquals(HighlightCategory.FORM_FACTOR, result.specs[0].category)
        assertEquals(R.string.highlight_foldable_title, result.specs[0].titleRes)
    }

    @Test
    fun resolveHighlights_noTouchTvBoxDoesNotClaimCompactOneHandedUse() {
        val entries = listOf(
            entry("device_model", "MiBox S"),
            entry("display_0_physical_size", "4.6\""),
            entry("display_0_resolution_px", "1920x1080 px"),
            entry("screen_touch_type", "No touch"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 960, windowHeightDp = 540),
            identity = DeviceIdentity(
                deviceCodename = "oneday",
                model = "MiBox S",
                manufacturer = "Xiaomi",
                sdkInt = 31,
            ),
        )

        assertEquals(R.string.fun_fact_mibox_s, result.funFactRes)
        assertTrue(result.specs.none { it.category == HighlightCategory.COMPACT_ERGONOMICS })
    }

    @Test
    fun resolveHighlights_xrHeadsetPrioritizesSpatialAndPassthroughAndSuppressesCompact() {
        val entries = listOf(
            entry("device_model", "SM-I610"),
            entry("xr_platform_apis", "Spatial API, OpenXR", chips = listOf("Spatial API", "OpenXR")),
            entry("xr_space_mode", "Full Space"),
            entry("display_0_physical_size", "5.5\""),
            entry("hw_total_ram", "16.0 GB total (9.4 GB available)", ramBytes = 16L * 1024L * 1024L * 1024L),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = 1280,
                windowHeightDp = 760,
                xrSnapshot = LiveXrSnapshot(
                    isXrSessionActive = true,
                    isFullSpace = true,
                    spatialCapabilities = listOf(XrSpatialCapability.SPATIAL_UI, XrSpatialCapability.CONTENT_3D),
                    displayBlendMode = XrSpecCollector.BLEND_ALPHA,
                ),
            ),
            identity = DeviceIdentity(
                deviceCodename = "moohan",
                model = "SM-I610",
                manufacturer = "samsung",
                sdkInt = 34,
            ),
        )

        assertEquals(R.string.fun_fact_galaxy_xr, result.funFactRes)
        assertEquals(HighlightCategory.XR_SPATIAL, result.specs[0].category)
        assertEquals(R.string.highlight_xr_spatial_title, result.specs[0].titleRes)
        assertEquals(HighlightCategory.XR_SPATIAL, result.specs[1].category)
        assertEquals(R.string.highlight_xr_passthrough_title, result.specs[1].titleRes)
        assertTrue(result.specs.none { it.category == HighlightCategory.COMPACT_ERGONOMICS })
    }

    @Test
    fun resolveHighlights_xrAdditiveGlassesAndHighRamSurfaceExpectedHighlights() {
        val entries = listOf(
            entry("device_model", "sdk_gxr64_x86_64"),
            entry("xr_platform_apis", "Spatial API"),
            entry("hw_total_ram", "12,0 Go au total (7,1 Go disponibles)", ramBytes = 12L * 1024L * 1024L * 1024L),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = 1024,
                windowHeightDp = 640,
                xrSnapshot = LiveXrSnapshot(
                    isXrSessionActive = true,
                    isFullSpace = false,
                    displayBlendMode = XrSpecCollector.BLEND_ADDITIVE,
                ),
            ),
            identity = DeviceIdentity(
                deviceCodename = "emu64x",
                model = "sdk_gxr64_x86_64",
                manufacturer = "Google",
                sdkInt = 33,
            ),
            formatRamLabel = { "12,0 Go" },
        )

        assertEquals(R.string.fun_fact_xr_emulator, result.funFactRes)
        assertEquals(R.string.highlight_xr_spatial_title, result.specs[0].titleRes)
        assertEquals(R.string.highlight_xr_additive_title, result.specs[1].titleRes)
        assertEquals(HighlightCategory.SYSTEM_RAM, result.specs[2].category)
        assertEquals(listOf("12,0 Go"), result.specs[2].titleArgs)
    }

    @Test
    fun resolveHighlights_real8GbPhoneWithCarveoutsGetsSystemRamHighlightWhile6GbDoesNot() {
        val eightGbTotalMemBytes = (7.4 * 1024.0 * 1024.0 * 1024.0).toLong()
        val sixGbTotalMemBytes = (5.6 * 1024.0 * 1024.0 * 1024.0).toLong()

        val eightGbResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Pixel 8"),
                entry("hw_total_ram", "7.4 GB total (3.1 GB available)", ramBytes = eightGbTotalMemBytes),
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(deviceCodename = "shiba", model = "Pixel 8", manufacturer = "Google", sdkInt = 33),
        )
        val sixGbResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Midrange Phone"),
                entry("hw_total_ram", "5.6 GB total (2.0 GB available)", ramBytes = sixGbTotalMemBytes),
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(deviceCodename = "mid", model = "Midrange Phone", manufacturer = "OEM", sdkInt = 33),
        )

        assertTrue(eightGbResult.specs.any { it.category == HighlightCategory.SYSTEM_RAM })
        assertTrue(sixGbResult.specs.none { it.category == HighlightCategory.SYSTEM_RAM })
    }

    @Test
    fun resolveHighlights_streamingTvBoxGetsHardwareVideoPlaybackHighlight() {
        val av1Entry = entry("video_codec_av1", "Hardware · 4K 60fps · 10-bit HDR").copy(
            videoCodecDetail = VideoCodecDetail(
                codecTitle = "AV1",
                mimeType = VideoCodecProfileFormatter.MIME_AV1,
                isSupported = true,
                isHardwareAccelerated = true,
                maxResolutionFps = "4K 60fps",
            ),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Google TV Streamer"),
                entry("display_0_refresh_rate", "60.00 Hz"),
                entry("screen_touch_type", "No touch"),
                av1Entry,
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 960, windowHeightDp = 540),
            identity = DeviceIdentity(
                deviceCodename = "kirkwood",
                model = "Google TV Streamer",
                manufacturer = "Google",
                sdkInt = 34,
            ),
        )

        val videoHighlight = result.specs.firstOrNull { it.category == HighlightCategory.VIDEO_PLAYBACK }
        assertTrue(videoHighlight != null)
        assertEquals(R.string.highlight_video_av1_4k_title, videoHighlight?.titleRes)
        assertEquals(listOf("4K 60fps"), videoHighlight?.subtitleArgs)
    }

    @Test
    fun resolveHighlights_4kHevcWithWidevineL1Gets4kDrmHighlight() {
        val hevcEntry = entry("video_codec_hevc", "Hardware · 4K 60fps · 10-bit HDR").copy(
            videoCodecDetail = VideoCodecDetail(
                codecTitle = "H.265 (HEVC)",
                mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                isSupported = true,
                isHardwareAccelerated = true,
                maxResolutionFps = "4K 60fps",
            ),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "NVIDIA SHIELD TV"),
                entry("display_0_refresh_rate", "60.00 Hz"),
                hevcEntry,
                entry("video_widevine_drm", "L1 (Hardware) · HDCP 2.2"),
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 960, windowHeightDp = 540),
            identity = DeviceIdentity(
                deviceCodename = "mdarcy",
                model = "SHIELD Android TV",
                manufacturer = "NVIDIA",
                sdkInt = 30,
            ),
        )

        val videoHighlight = result.specs.firstOrNull { it.category == HighlightCategory.VIDEO_PLAYBACK }
        assertTrue(videoHighlight != null)
        assertEquals(R.string.highlight_video_4k_drm_title, videoHighlight?.titleRes)
        assertEquals(listOf("HEVC"), videoHighlight?.subtitleArgs)
    }

    @Test
    fun resolveHighlights_level3CameraGetsLocalizedProCameraHighlight() {
        val cameraEntry = entry("camera_id_0", "50 MP · f/1.68 · 3 lenses · LEVEL_3").copy(
            cameraDetail = CameraDetail(
                cameraId = "0",
                facingLabel = "Back",
                hardwareLevel = CameraHardwareLevel.LEVEL_3,
                supportsRaw = true,
                hasOis = true,
                supportsTenBitHdr = true,
            ),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Pixel 9 Pro"),
                entry("display_0_refresh_rate", "60.00 Hz"),
                cameraEntry,
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(
                deviceCodename = "caiman",
                model = "Pixel 9 Pro",
                manufacturer = "Google",
                sdkInt = 33,
            ),
            cameraLabels = CameraHighlightLabels(
                raw = "RAW",
                tenBitHdr = "10-Bit-HDR",
                ois = "OIS",
            ),
        )

        val cameraHighlight = result.specs.firstOrNull { it.category == HighlightCategory.CAMERA_SYSTEM }
        assertNotNull(cameraHighlight)
        assertEquals(R.string.highlight_camera_pro_title, cameraHighlight?.titleRes)
        assertEquals(listOf("LEVEL_3, RAW, 10-Bit-HDR"), cameraHighlight?.subtitleArgs)
    }

    @Test
    fun resolveHighlights_singleFullCameraGetsCapableHighlightWithAccurateCount() {
        val fullCamera = entry("camera_id_0", "12 MP · FULL").copy(
            cameraDetail = CameraDetail(
                cameraId = "0",
                facingLabel = "Back",
                hardwareLevel = CameraHardwareLevel.FULL,
            ),
        )
        val limitedFront = entry("camera_id_1", "8 MP · LIMITED").copy(
            cameraDetail = CameraDetail(
                cameraId = "1",
                facingLabel = "Front",
                hardwareLevel = CameraHardwareLevel.LIMITED,
            ),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(
                entry("device_model", "Midrange Phone"),
                fullCamera,
                limitedFront,
            ),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(deviceCodename = "mid", model = "Midrange Phone", manufacturer = "OEM", sdkInt = 33),
        )

        val cameraHighlight = result.specs.firstOrNull { it.category == HighlightCategory.CAMERA_SYSTEM }
        assertNotNull(cameraHighlight)
        assertEquals(R.string.highlight_camera_capable_title, cameraHighlight?.titleRes)
        assertEquals(R.plurals.highlight_camera_capable_sub, cameraHighlight?.subtitlePluralsRes)
        assertEquals(1, cameraHighlight?.subtitleQuantity)
        assertEquals(listOf(1), cameraHighlight?.subtitleArgs)
    }

    @Test
    fun resolveHighlights_multipleLimitedOrLegacyCamerasDoNotGetFullCameraHighlight() {
        val cameras = listOf("0", "1", "2").map { id ->
            entry("camera_id_$id", "12 MP · LIMITED").copy(
                cameraDetail = CameraDetail(
                    cameraId = id,
                    facingLabel = "Back",
                    hardwareLevel = CameraHardwareLevel.LIMITED,
                ),
            )
        }
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(entry("device_model", "Budget Phone")) + cameras,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 360, windowHeightDp = 740),
            identity = DeviceIdentity(deviceCodename = "budget", model = "Budget Phone", manufacturer = "OEM", sdkInt = 28),
        )

        assertTrue(result.specs.none { it.category == HighlightCategory.CAMERA_SYSTEM })
    }

    @Test
    fun resolveEmailOsSummary_selectsLocalizedResourceWithoutNestedParentheses() {
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_release_and_api, listOf("16", 36)),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("16", 36),
        )
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_release_and_api, listOf("Baklava", 36)),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("Baklava", 36),
        )
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_release_and_api, listOf("15", 35)),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("Android 15", 35),
        )
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_api_only, listOf(34)),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("", 34),
        )
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_release_only, listOf("14")),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("14", 0),
        )
        assertEquals(
            DeviceHighlightsAnalyzer.EmailOsSummarySpec(R.string.email_os_summary_fallback),
            DeviceHighlightsAnalyzer.resolveEmailOsSummary("unknown", 0),
        )
    }

    @Test
    fun formatEmailDeviceName_prefixesAndNormalizesManufacturerWithoutDuplication() {
        assertEquals("Samsung SM-A266B", DeviceHighlightsAnalyzer.formatEmailDeviceName("samsung", "SM-A266B"))
        assertEquals("Google Pixel 8 Pro", DeviceHighlightsAnalyzer.formatEmailDeviceName("Google", "Pixel 8 Pro"))
        assertEquals(
            "Google Pixel Watch 3",
            DeviceHighlightsAnalyzer.formatEmailDeviceName("Google", "Google Pixel Watch 3"),
        )
        assertEquals("ONEPLUS A6013", DeviceHighlightsAnalyzer.formatEmailDeviceName("OnePlus", "ONEPLUS A6013"))
        assertEquals("HMD Global Nokia G60", DeviceHighlightsAnalyzer.formatEmailDeviceName("HMD Global", "Nokia G60"))
        assertEquals("Pixel 8 Pro", DeviceHighlightsAnalyzer.formatEmailDeviceName("unknown", "Pixel 8 Pro"))
        assertEquals("Pixel 8 Pro", DeviceHighlightsAnalyzer.formatEmailDeviceName(null, "Pixel 8 Pro"))
    }

    @Test
    fun buildSocialComposeUrls_encodePostTextProperly() {
        val post = "Checked my Pixel 8 Pro! @harrikirik"
        val threadsUrl = DeviceHighlightsAnalyzer.buildThreadsComposeUrl(post)
        val blueskyUrl = DeviceHighlightsAnalyzer.buildBlueskyComposeUrl(post)

        assertTrue(threadsUrl.startsWith("https://www.threads.com/intent/post?text="))
        assertTrue(blueskyUrl.startsWith("https://bsky.app/intent/compose?text="))
        assertTrue(threadsUrl.contains("Pixel%208%20Pro"))
        assertTrue(blueskyUrl.contains("%40harrikirik"))
    }

    @Suppress("LongParameterList")
    private fun entry(
        id: String,
        value: String,
        dpi: Int? = null,
        bucket: String? = null,
        ramBytes: Long? = null,
        chips: List<String> = emptyList(),
    ): SpecEntry = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Test",
        key = id,
        value = value,
        description = "Test entry",
        densityDpi = dpi,
        densityBucket = bucket,
        totalRamBytes = ramBytes,
        chipValues = chips,
    )
}
