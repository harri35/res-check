@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.PhysicalCameraLensDetail
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecLayoutMode
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.ui.components.DeviceHighlightRow
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.theme.ResCheckTheme

@Preview(name = "Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Phone Landscape", device = "spec:width=891dp,height=411dp,dpi=420", showBackground = true)
@Preview(name = "Foldable", device = Devices.FOLDABLE, showBackground = true)
@Preview(name = "Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Desktop", device = Devices.DESKTOP, showBackground = true)
annotation class FormFactorPreviews

internal fun samplePreviewState(themeMode: ThemeMode = ThemeMode.DARK): SpecUiState {
    val entries = previewDeviceEntries() +
        previewVideoPlaybackEntries() +
        previewCameraEntries() +
        previewDisplayScreenEntries()
    return SpecUiState(
        allEntries = entries,
        filteredEntries = entries,
        selectedCategory = SpecCategoryType.ALL,
        layoutMode = SpecLayoutMode.LIST,
        themeMode = themeMode,
        environmentSnapshot = LiveEnvironmentSnapshot(
            windowWidthDp = 841,
            windowHeightDp = 701,
            windowWidthPx = 2208,
            windowHeightPx = 1840,
            widthSizeClass = "Expanded",
            heightSizeClass = "Medium",
            foldablePosture = FoldablePosture.FLAT,
            displayCount = 1,
        ),
    )
}

@Suppress("MagicNumber")
private fun previewDeviceEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "device_model",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "Model",
        value = "Pixel 9 Pro Fold",
        description = "The end-user-visible product name for the device hardware.",
        apiReference = "android.os.Build.MODEL",
        relatedIds = listOf("device_api_level"),
    ),
    SpecEntry(
        id = "device_api_level",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "API Level",
        value = "37 (ANDROID 17)",
        description = "The Android SDK integer level and platform version name exposed to apps.",
        apiReference = "Build.VERSION.SDK_INT",
        relatedIds = listOf("device_model"),
    ),
    SpecEntry(
        id = "hw_total_ram",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Device memory",
        key = "System RAM",
        value = "16.0 GB total (9.4 GB available)",
        description = "Total physical RAM installed in the device and the memory currently available.",
        apiReference = "ActivityManager.getMemoryInfo() · advertisedMem / totalMem / availMem",
        totalRamBytes = 16L * 1024L * 1024L * 1024L,
    ),
    SpecEntry(
        id = "hw_supported_abis",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Device ABI",
        key = "Supported ABIs",
        value = "[arm64-v8a]",
        description = "Ordered list of native CPU instruction sets supported by this device.",
        apiReference = "android.os.Build.SUPPORTED_ABIS",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("arm64-v8a"),
    ),
    SpecEntry(
        id = "hw_vulkan_version",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Graphics",
        key = "Vulkan API",
        value = "Vulkan 1.3.0 (Level 1)",
        description = "Highest Vulkan low-overhead 3D graphics API version and hardware feature level.",
        apiReference = "PackageManager.FEATURE_VULKAN_HARDWARE_VERSION / LEVEL",
    ),
)

@Suppress("MagicNumber")
private fun previewVideoPlaybackEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "video_recommended_encode",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Video playback",
        key = "Recommended encode target",
        value = "AV1 / HEVC 10-bit / H.264 · up to 4K 60fps",
        description = "Summary of the best hardware-accelerated video codecs and max resolution/frame rate.",
        apiReference = "MediaCodecList(ALL_CODECS) · MediaCodecInfo.isHardwareAccelerated()",
        developerTip = "Prefer 4:2:0 chroma subsampling for reliable hardware playback in Android apps.",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("H.264 HW", "HEVC HW", "VP9 HW", "AV1 HW", "4K 60fps", "Widevine L1"),
        relatedIds = listOf("video_codec_hevc", "video_widevine_drm"),
    ),
    SpecEntry(
        id = "video_codec_hevc",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Video playback",
        key = "H.265 (HEVC)",
        value = "Hardware · 4K 60fps · 10-bit HDR",
        description = "H.265 / HEVC video decoder support via Android MediaCodec.",
        apiReference = "MediaCodecInfo (video/hevc) · c2.exynos.hevc.decoder",
        developerTip = "HEVC Main (8-bit) and Main 10 (10-bit HDR) deliver smaller files than H.264 for 4K video.",
        visualKind = SpecVisualKind.VIDEO_CODEC,
        chipValues = listOf("4K 60fps", "10-bit HDR", "Main 10 HDR10+ @ L5.1", "Max 120 Mbps", "Secure (DRM)"),
        videoCodecDetail = VideoCodecDetail(
            codecTitle = "H.265 (HEVC)",
            mimeType = "video/hevc",
            isSupported = true,
            isHardwareAccelerated = true,
            hasSoftwareFallback = true,
            maxResolutionFps = "4K 60fps",
            bitDepthLabel = "10-bit HDR",
            hdrFormats = listOf("HDR10", "HDR10+"),
            maxProfileLevel = "Main 10 HDR10+ @ L5.1",
            maxBitrateLabel = "Max 120 Mbps",
            features = listOf("Secure (DRM)", "Tunneled", "Low latency", "Up to 16 instances"),
            decoderNames = listOf("c2.exynos.hevc.decoder", "c2.exynos.hevc.decoder.secure"),
            maxInstances = 16,
        ),
        relatedIds = listOf("video_recommended_encode", "video_widevine_drm"),
    ),
    SpecEntry(
        id = "video_widevine_drm",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Video playback",
        key = "Widevine DRM",
        value = "L1 (Hardware) · HDCP 2.3",
        description = "Widevine DRM security level and HDCP capability reported by Android MediaDrm.",
        apiReference = "MediaDrm(WIDEVINE_UUID).getPropertyString(\"securityLevel\" / \"maxHdcpLevel\")",
        developerTip = "Widevine L1 uses hardware TEE for protected HD and 4K streaming.",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("L1 (Hardware)", "CDM 17.0.0", "Max HDCP 2.3", "Secure HW decoders"),
        relatedIds = listOf("video_recommended_encode", "video_codec_hevc"),
    ),
)

private fun previewCameraEntries(): List<SpecEntry> = listOf(
    previewCameraOverviewEntry(),
    previewBackCameraEntry(),
    previewFrontCameraEntry(),
)

private fun previewCameraOverviewEntry(): SpecEntry = SpecEntry(
    id = "camera_overview",
    categoryType = SpecCategoryType.HARDWARE,
    sectionTitle = "Cameras",
    key = "Camera overview",
    value = "2 cameras (1 Back, 1 Front) · Up to LEVEL_3",
    description = "Summary of cameras reported by Android Camera2 without requiring camera permission.",
    apiReference = "CameraManager.getCameraIdList() · getCameraCharacteristics() · concurrentCameraIds",
    developerTip = "Queried with zero runtime permissions; calibration keys stay private.",
    visualKind = SpecVisualKind.CHIP_LIST,
    chipValues = listOf("LEVEL_3", "Multi-camera", "RAW", "OIS", "10-bit HDR", "Concurrent capture", "Night", "HDR"),
    relatedIds = listOf("camera_id_0", "camera_id_1"),
)

@Suppress("MagicNumber")
private fun previewBackCameraEntry(): SpecEntry = SpecEntry(
    id = "camera_id_0",
    categoryType = SpecCategoryType.HARDWARE,
    sectionTitle = "Cameras",
    key = "Back logical camera (ID 0)",
    value = "50 MP · f/1.68 · 3 lenses · LEVEL_3",
    description = "Static optics, sensor, resolution, and Camera2 capability metadata for this camera.",
    apiReference = "CameraManager.getCameraCharacteristics(\"0\") · INFO_SUPPORTED_HARDWARE_LEVEL",
    developerTip = "LEVEL_3 supports RAW capture, YUV reprocessing, and full manual per-frame controls.",
    visualKind = SpecVisualKind.CAMERA_SENSOR,
    chipValues = listOf("LEVEL_3", "4K 60fps", "RAW", "OIS", "EIS", "10-bit HDR (HLG10, HDR10+)", "Night", "HDR", "Bokeh"),
    cameraDetail = CameraDetail(
        cameraId = "0",
        facingLabel = "Back",
        hardwareLevel = "LEVEL_3",
        isHighCapabilityLevel = true,
        isLegacyLevel = false,
        isLogicalMultiCamera = true,
        supportsRaw = true,
        hasOis = true,
        supportsTenBitHdr = true,
        megapixelsLabel = "50 MP",
        sensorSizeLabel = "9.8 × 7.3 mm",
        apertureLabel = "f/1.68",
        focalLengthLabel = "2.0 – 18 mm",
        maxPhotoSizeLabel = "8160 × 6144",
        maxVideoSizeLabel = "4K 60fps",
        highSpeedVideoLabel = "1080p 240fps",
        zoomRangeLabel = "0.5× – 30×",
        sensorOrientationDeg = 90,
        capabilityChips = listOf("RAW", "OIS", "EIS", "10-bit HDR (HLG10, HDR10+)", "Flash", "Manual controls", "Burst"),
        extensionChips = listOf("Night", "HDR", "Bokeh"),
        physicalLenses = previewBackPhysicalLenses(),
    ),
    relatedIds = listOf("camera_overview", "camera_id_1", "display_0_hdr"),
)

private fun previewBackPhysicalLenses(): List<PhysicalCameraLensDetail> = listOf(
    PhysicalCameraLensDetail("2", "50 MP", "f/1.68", "6.9 mm (24 mm eq.)", "9.8 × 7.3 mm", hasOis = true),
    PhysicalCameraLensDetail("3", "48 MP", "f/1.7", "2 mm (13 mm eq.)", "5.6 × 4.2 mm", hasOis = false),
    PhysicalCameraLensDetail("4", "48 MP", "f/2.8", "18 mm (113 mm eq.)", "5.6 × 4.2 mm", hasOis = true),
)

private fun previewFrontCameraEntry(): SpecEntry = SpecEntry(
    id = "camera_id_1",
    categoryType = SpecCategoryType.HARDWARE,
    sectionTitle = "Cameras",
    key = "Front camera (ID 1)",
    value = "42 MP · f/2.2 · 17 mm eq. · FULL",
    description = "Static optics, sensor, resolution, and Camera2 capability metadata for this camera.",
    apiReference = "CameraManager.getCameraCharacteristics(\"1\") · INFO_SUPPORTED_HARDWARE_LEVEL",
    visualKind = SpecVisualKind.CAMERA_SENSOR,
    chipValues = listOf("FULL", "4K 60fps", "EIS"),
    cameraDetail = CameraDetail(
        cameraId = "1",
        facingLabel = "Front",
        hardwareLevel = "FULL",
        isHighCapabilityLevel = true,
        isLegacyLevel = false,
        megapixelsLabel = "42 MP",
        apertureLabel = "f/2.2",
        focalLengthLabel = "2.5 mm (17 mm eq.)",
        maxVideoSizeLabel = "4K 60fps",
        capabilityChips = listOf("EIS", "Manual controls"),
    ),
    relatedIds = listOf("camera_overview", "camera_id_0"),
)

@Suppress("MagicNumber")
private fun previewDisplayScreenEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "display_0_resolution_px",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Physical resolution (px)",
        value = "2076x2152 px",
        description = "Raw physical pixel dimensions of the active display mode.",
        apiReference = "Display.Mode.getPhysicalWidth() / getPhysicalHeight()",
    ),
    SpecEntry(
        id = "display_0_refresh_rate",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Refresh rate",
        value = "120.00 Hz",
        description = "Active vertical refresh rate of this display in hertz.",
        apiReference = "Display.getRefreshRate()",
    ),
    SpecEntry(
        id = "display_0_hdr",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "HDR capabilities",
        value = "HDR10, HLG",
        description = "High Dynamic Range standards supported by this display.",
        apiReference = "Display.getHdrCapabilities()",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("HDR10", "HLG"),
    ),
    SpecEntry(
        id = "screen_window_size_dp",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Window size (dp)",
        value = "841x701 dp",
        description = "Current dimensions of the ResCheck window in density-independent pixels.",
        apiReference = "WindowMetricsCalculator.computeCurrentWindowMetrics()",
        developerTip = "Current width fits Expanded (840-1199dp): ideal for side-by-side list-detail panes.",
        visualKind = SpecVisualKind.WINDOW_SIZE_CLASS,
        relatedIds = listOf("screen_density"),
    ),
    SpecEntry(
        id = "screen_density",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Screen density",
        value = "420 dpi (420DPI)",
        description = "Logical pixel density in DPI and corresponding Android resource bucket.",
        apiReference = "DisplayMetrics.densityDpi · res/drawable-420dpi/",
        developerTip = "1 dp = 2.63 px (scale factor 2.63x)",
        visualKind = SpecVisualKind.DENSITY_SCALE,
        densityDpi = 420,
        densityBucket = "420DPI",
    ),
)

@FormFactorPreviews
@Composable
fun ResCheckDarkFormFactorPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        ResCheckContent(
            uiState = state,
            onCategorySelected = {},
            onSearchQueryChanged = {},
            onToggleLayoutMode = {},
            onSetThemeMode = {},
            onToggleSelection = {},
            onSelectRangeTo = {},
            onClearSelection = {},
            onCopyText = {},
            onShareText = {},
            onCopyAll = {},
            onShareAll = {},
            onExport = {},
            onPrint = {},
            onOpenNewWindow = {},
            onToggleFullscreen = {},
            onRefresh = {},
        )
    }
}

@Preview(name = "Phone Light", device = Devices.PHONE, showBackground = true)
@Preview(name = "Desktop Light", device = Devices.DESKTOP, showBackground = true)
@Composable
fun ResCheckLightPreview() {
    val state = samplePreviewState(ThemeMode.LIGHT)
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        ResCheckContent(
            uiState = state,
            onCategorySelected = {},
            onSearchQueryChanged = {},
            onToggleLayoutMode = {},
            onSetThemeMode = {},
            onToggleSelection = {},
            onSelectRangeTo = {},
            onClearSelection = {},
            onCopyText = {},
            onShareText = {},
            onCopyAll = {},
            onShareAll = {},
            onExport = {},
            onPrint = {},
            onOpenNewWindow = {},
            onToggleFullscreen = {},
            onRefresh = {},
        )
    }
}

@Preview(name = "Detail Screen", device = Devices.PHONE, showBackground = true)
@Composable
fun SpecDetailPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    val densityEntry = state.allEntries.first { it.id == "screen_density" }
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpecDetailPane(
            entry = densityEntry,
            relatedEntries = listOf(state.allEntries.first { it.id == "screen_window_size_dp" }),
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Preview(name = "Overview Phone Dark", device = Devices.PHONE, showBackground = true)
@Composable
fun DeviceOverviewPhonePreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        DeviceOverviewPane(
            entries = state.allEntries,
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyAll = {},
            onExportMarkdown = {},
            onPrint = {},
            onOpenNewWindow = {},
        )
    }
}

@Preview(name = "Overview Phone Light", device = Devices.PHONE, showBackground = true)
@Composable
fun DeviceOverviewPhoneLightPreview() {
    val state = samplePreviewState(ThemeMode.LIGHT)
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        DeviceOverviewPane(
            entries = state.allEntries,
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyAll = {},
            onExportMarkdown = {},
            onPrint = {},
            onOpenNewWindow = {},
        )
    }
}

@Preview(name = "TV 1080p", device = Devices.TV_1080p, showBackground = true)
@Composable
fun TvSpecScreenPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    TvSpecContent(
        uiState = state,
        onCategorySelected = {},
    )
}

@Preview(name = "Video Codec Detail Dark", device = Devices.PHONE, showBackground = true)
@Composable
fun VideoCodecDetailPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    val hevcEntry = state.allEntries.first { it.id == "video_codec_hevc" }
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpecDetailPane(
            entry = hevcEntry,
            relatedEntries = listOf(
                state.allEntries.first { it.id == "video_recommended_encode" },
                state.allEntries.first { it.id == "video_widevine_drm" },
            ),
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Preview(name = "Video Codec Detail Light", device = Devices.PHONE, showBackground = true)
@Composable
fun VideoCodecDetailLightPreview() {
    val state = samplePreviewState(ThemeMode.LIGHT)
    val hevcEntry = state.allEntries.first { it.id == "video_codec_hevc" }
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        SpecDetailPane(
            entry = hevcEntry,
            relatedEntries = listOf(
                state.allEntries.first { it.id == "video_recommended_encode" },
                state.allEntries.first { it.id == "video_widevine_drm" },
            ),
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Preview(name = "TV Video Codec", device = Devices.TV_1080p, showBackground = true)
@Composable
fun TvVideoCodecPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    TvSpecContent(
        uiState = state,
        onCategorySelected = {},
        initialFocusedSpecId = "video_codec_hevc",
    )
}

@Preview(name = "Camera Sensor Detail Dark", device = Devices.PHONE, showBackground = true)
@Composable
fun CameraSensorDetailPreview() {
    val state = samplePreviewState(ThemeMode.DARK)
    val cameraEntry = state.allEntries.first { it.id == "camera_id_0" }
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpecDetailPane(
            entry = cameraEntry,
            relatedEntries = listOf(
                state.allEntries.first { it.id == "camera_overview" },
                state.allEntries.first { it.id == "camera_id_1" },
            ),
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Preview(name = "Camera Sensor Detail Light", device = Devices.PHONE, showBackground = true)
@Composable
fun CameraSensorDetailLightPreview() {
    val state = samplePreviewState(ThemeMode.LIGHT)
    val cameraEntry = state.allEntries.first { it.id == "camera_id_0" }
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        SpecDetailPane(
            entry = cameraEntry,
            relatedEntries = listOf(
                state.allEntries.first { it.id == "camera_overview" },
                state.allEntries.first { it.id == "camera_id_1" },
            ),
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Preview(name = "All Highlights Gallery Dark", widthDp = 412, heightDp = 1280, showBackground = true)
@Composable
fun AllHighlightsGalleryDarkPreview() {
    AllHighlightsGalleryContent(themeMode = ThemeMode.DARK)
}

@Preview(name = "All Highlights Gallery Light", widthDp = 412, heightDp = 1280, showBackground = true)
@Composable
fun AllHighlightsGalleryLightPreview() {
    AllHighlightsGalleryContent(themeMode = ThemeMode.LIGHT)
}

@Composable
private fun AllHighlightsGalleryContent(themeMode: ThemeMode) {
    ResCheckTheme(themeMode = themeMode, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "All Highlight Categories (${HighlightCategory.entries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    HighlightCategory.entries.forEach { category ->
                        DeviceHighlightRow(highlight = sampleHighlightFor(category))
                    }
                }
            }
        }
    }
}

private val SAMPLE_HIGHLIGHTS: Map<HighlightCategory, DeviceHighlight> = mapOf(
    HighlightCategory.XR_SPATIAL to DeviceHighlight(
        HighlightCategory.XR_SPATIAL,
        "Spatial computing ready",
        "Supports Android XR Spatial API with immersive floating panels and multimodal input.",
    ),
    HighlightCategory.WEAR_DEVICE to DeviceHighlight(
        HighlightCategory.WEAR_DEVICE,
        "Packed with 7 key watch sensors",
        "Includes Heart rate, Barometer, Compass and more for health and navigation.",
    ),
    HighlightCategory.REFRESH_RATE to DeviceHighlight(
        HighlightCategory.REFRESH_RATE,
        "Ultra-smooth 120 Hz display",
        "High refresh rate keeps scrolling, touch tracking, and animations silky smooth.",
    ),
    HighlightCategory.HDR_COLOR to DeviceHighlight(
        HighlightCategory.HDR_COLOR,
        "HDR-capable display",
        "Supports HDR10, HDR10+, HLG for richer highlights and deeper contrast.",
    ),
    HighlightCategory.VIDEO_PLAYBACK to DeviceHighlight(
        HighlightCategory.VIDEO_PLAYBACK,
        "Hardware AV1 4K video ready",
        "Decodes AV1 up to 4K 60fps in hardware for efficient modern streaming.",
    ),
    HighlightCategory.CAMERA_SYSTEM to DeviceHighlight(
        HighlightCategory.CAMERA_SYSTEM,
        "Pro-grade Camera2 hardware",
        "Supports LEVEL_3, RAW, 10-bit HDR for manual controls and high-end capture.",
    ),
    HighlightCategory.DISPLAY_CLARITY to DeviceHighlight(
        HighlightCategory.DISPLAY_CLARITY,
        "Razor-sharp 480 dpi clarity",
        "High pixel density keeps typography, icons, and vector art crisp.",
    ),
    HighlightCategory.FORM_FACTOR to DeviceHighlight(
        HighlightCategory.FORM_FACTOR,
        "Adaptive foldable canvas",
        "Seamlessly transitions between compact cover and expansive inner screens.",
    ),
    HighlightCategory.SYSTEM_RAM to DeviceHighlight(
        HighlightCategory.SYSTEM_RAM,
        "16.0 GB system RAM powerhouse",
        "Abundant physical memory keeps heavy multitasking responsive.",
    ),
    HighlightCategory.ANDROID_VERSION to DeviceHighlight(
        HighlightCategory.ANDROID_VERSION,
        "Modern Android 17 platform",
        "Runs API 37 with the latest graphics, media, and privacy capabilities.",
    ),
    HighlightCategory.MEMORY_HEADROOM to DeviceHighlight(
        HighlightCategory.MEMORY_HEADROOM,
        "Generous 512 MB app heap",
        "Provides ample per-app memory headroom for rich graphics workloads.",
    ),
    HighlightCategory.MODERN_ARCHITECTURE to DeviceHighlight(
        HighlightCategory.MODERN_ARCHITECTURE,
        "64-bit & OpenGL ES 3.2",
        "Modern 64-bit ABI support paired with capable hardware-accelerated graphics.",
    ),
    HighlightCategory.ADAPTIVE_MODES to DeviceHighlight(
        HighlightCategory.ADAPTIVE_MODES,
        "Multi-mode display (4 modes)",
        "Switches smoothly between resolutions or refresh rates to match content.",
    ),
    HighlightCategory.COMPACT_ERGONOMICS to DeviceHighlight(
        HighlightCategory.COMPACT_ERGONOMICS,
        "Compact one-handed ergonomics",
        "Pocket-friendly 6.1\" canvas designed for effortless single-hand reach.",
    ),
    HighlightCategory.LOW_RAM_EFFICIENCY to DeviceHighlight(
        HighlightCategory.LOW_RAM_EFFICIENCY,
        "Tuned for low-RAM efficiency",
        "Streamlined Android Go / low-memory profile keeps everyday apps nimble.",
    ),
    HighlightCategory.RELIABLE_COMPANION to DeviceHighlight(
        HighlightCategory.RELIABLE_COMPANION,
        "Reliable everyday Android companion",
        "Balanced display and hardware profile for daily apps and media.",
    ),
)

private fun sampleHighlightFor(category: HighlightCategory): DeviceHighlight =
    SAMPLE_HIGHLIGHTS[category] ?: DeviceHighlight(category, category.name, "")
