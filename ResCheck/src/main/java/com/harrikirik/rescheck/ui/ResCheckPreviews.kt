@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.AudioOutputRouteDetail
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.PhysicalCameraLensDetail
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.ResolutionExplainerReason
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecLayoutMode
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.ui.components.DeviceHighlightRow
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.DisplayToolsSheetContent
import com.harrikirik.rescheck.ui.components.DpPxConverterCard
import com.harrikirik.rescheck.ui.components.ResolutionExplainerSection
import com.harrikirik.rescheck.ui.components.ResourceQualifiersCard
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.components.SpecVisualizerSection
import com.harrikirik.rescheck.ui.theme.ResCheckTheme
import com.harrikirik.rescheck.ui.tools.GridCutoutInspectorScreen
import com.harrikirik.rescheck.ui.tools.RefreshRateTesterScreen
import com.harrikirik.rescheck.ui.tools.VrrPreviewData
import com.harrikirik.rescheck.util.CameraSpecCollector
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraExtension
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraFacing
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraHdrFormat
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraSnapshot
import com.harrikirik.rescheck.util.CameraSpecCollector.RawCameraInfo
import com.harrikirik.rescheck.util.CameraSpecCollector.RawPhysicalLensInfo
import com.harrikirik.rescheck.util.ConversionDirection
import com.harrikirik.rescheck.util.CutoutRectPx
import com.harrikirik.rescheck.util.DpPxConverter
import com.harrikirik.rescheck.util.FrameRateSnapshot
import com.harrikirik.rescheck.util.GpuSpecCollector
import com.harrikirik.rescheck.util.GridInspectorSnapshot
import com.harrikirik.rescheck.util.InsetEdgesPx
import com.harrikirik.rescheck.util.RoundedCornerRadiiPx
import com.harrikirik.rescheck.util.SensorSpecCollector
import com.harrikirik.rescheck.util.WebViewSpecCollector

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
        hardwareLevel = CameraHardwareLevel.LEVEL_3,
        isLogicalMultiCamera = true,
        supportsRaw = true,
        hasOis = true,
        supportsTenBitHdr = true,
        megapixelsLabel = "50 MP",
        sensorSizeLabel = "9.8 × 7.3 mm",
        apertureLabel = "f/1.68 / f/2.8",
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
        hardwareLevel = CameraHardwareLevel.FULL,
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
            onOpenDpPxConverter = {},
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
            onOpenDpPxConverter = {},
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
    CameraSensorDetailContent(themeMode = ThemeMode.DARK)
}

@Preview(name = "Camera Sensor Detail Light", device = Devices.PHONE, showBackground = true)
@Composable
fun CameraSensorDetailLightPreview() {
    CameraSensorDetailContent(themeMode = ThemeMode.LIGHT)
}

@Preview(name = "Camera Sensor Detail (ET)", device = Devices.PHONE, locale = "et", showBackground = true)
@Composable
fun CameraSensorDetailEstonianPreview() {
    CameraSensorDetailContent(themeMode = ThemeMode.DARK)
}

@Preview(name = "Overview Phone (ET)", device = Devices.PHONE, locale = "et", showBackground = true)
@Composable
fun DeviceOverviewEstonianPreview() {
    val context = LocalContext.current
    val base = samplePreviewState(ThemeMode.DARK)
    val localizedCameras = CameraSpecCollector.buildEntries(context, sampleLocalizedCameraSnapshot())
    val entries = base.allEntries.filterNot { it.id.startsWith("camera_") } + localizedCameras
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        DeviceOverviewPane(
            entries = entries,
            snapshot = base.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyAll = {},
            onExportMarkdown = {},
            onPrint = {},
            onOpenNewWindow = {},
        )
    }
}

@Composable
private fun CameraSensorDetailContent(themeMode: ThemeMode) {
    val context = LocalContext.current
    val state = samplePreviewState(themeMode)
    val cameraEntries = CameraSpecCollector.buildEntries(context, sampleLocalizedCameraSnapshot())
    val cameraEntry = cameraEntries.first { it.id == "camera_id_0" }
    val related = listOf(
        cameraEntries.first { it.id == "camera_overview" },
        cameraEntries.first { it.id == "camera_id_1" },
    )
    ResCheckTheme(themeMode = themeMode, dynamicColor = false) {
        SpecDetailPane(
            entry = cameraEntry,
            relatedEntries = related,
            snapshot = state.environmentSnapshot,
            showBackButton = true,
            onBack = {},
            onCopyText = {},
            onShareText = {},
            onSelectRelated = {},
        )
    }
}

@Suppress("MagicNumber")
private fun sampleLocalizedCameraSnapshot(): CameraSnapshot = CameraSnapshot(
    supportsConcurrentCapture = true,
    cameras = listOf(
        RawCameraInfo(
            cameraId = "0",
            facing = CameraFacing.BACK,
            hardwareLevel = CameraHardwareLevel.LEVEL_3,
            pixelArrayWidth = 8160,
            pixelArrayHeight = 6144,
            sensorWidthMm = 9.8f,
            sensorHeightMm = 7.3f,
            apertures = listOf(1.68f, 1.7f, 2.8f),
            focalLengthsMm = listOf(2.0f, 6.9f, 18.0f),
            maxPhotoWidth = 8160,
            maxPhotoHeight = 6144,
            maxVideoWidth = 3840,
            maxVideoHeight = 2160,
            maxVideoFps = 60,
            highSpeedVideoWidth = 1920,
            highSpeedVideoHeight = 1080,
            highSpeedVideoFps = 240,
            minZoom = 0.5f,
            maxZoom = 30.0f,
            sensorOrientationDeg = 90,
            hasFlash = true,
            hasOis = true,
            hasEis = true,
            supportsRaw = true,
            supportsManualSensor = true,
            supportsBurstCapture = true,
            supportsTenBitOutput = true,
            hdrCaptureFormats = listOf(CameraHdrFormat.HLG10, CameraHdrFormat.HDR10_PLUS),
            isLogicalMultiCamera = true,
            extensions = listOf(CameraExtension.NIGHT, CameraExtension.HDR, CameraExtension.BOKEH),
            physicalLenses = sampleLocalizedPhysicalLenses(),
        ),
        RawCameraInfo(
            cameraId = "1",
            facing = CameraFacing.FRONT,
            hardwareLevel = CameraHardwareLevel.FULL,
            pixelArrayWidth = 7488,
            pixelArrayHeight = 5616,
            sensorWidthMm = 4.9f,
            sensorHeightMm = 3.7f,
            apertures = listOf(2.2f),
            focalLengthsMm = listOf(2.5f),
            maxVideoWidth = 3840,
            maxVideoHeight = 2160,
            maxVideoFps = 60,
            hasEis = true,
            supportsManualSensor = true,
        ),
    ),
)

@Suppress("MagicNumber")
private fun sampleLocalizedPhysicalLenses(): List<RawPhysicalLensInfo> = listOf(
    RawPhysicalLensInfo("2", 8160, 6144, 9.8f, 7.3f, listOf(1.68f), listOf(6.9f), hasOis = true),
    RawPhysicalLensInfo("3", 8000, 6000, 5.6f, 4.2f, listOf(1.7f), listOf(2.0f), hasOis = false),
    RawPhysicalLensInfo("4", 8000, 6000, 5.6f, 4.2f, listOf(2.8f), listOf(18.0f), hasOis = true),
    RawPhysicalLensInfo("5", 4080, 3072, 4.9f, 3.7f, listOf(1.68f), listOf(6.9f), hasOis = true),
    RawPhysicalLensInfo("6", 8160, 6144, 2.8f, 2.1f, listOf(2.8f), listOf(18.0f), hasOis = true),
)

@Preview(name = "All Highlights Gallery Dark", widthDp = 412, heightDp = 1420, showBackground = true)
@Composable
fun AllHighlightsGalleryDarkPreview() {
    AllHighlightsGalleryContent(themeMode = ThemeMode.DARK)
}

@Preview(name = "All Highlights Gallery Light", widthDp = 412, heightDp = 1420, showBackground = true)
@Composable
fun AllHighlightsGalleryLightPreview() {
    AllHighlightsGalleryContent(themeMode = ThemeMode.LIGHT)
}

@Preview(name = "All Highlights Gallery (ET)", widthDp = 412, heightDp = 1420, locale = "et", showBackground = true)
@Composable
fun AllHighlightsGalleryEstonianPreview() {
    AllHighlightsGalleryContent(themeMode = ThemeMode.DARK)
}

@Composable
private fun AllHighlightsGalleryContent(themeMode: ThemeMode) {
    val highlights = localizedHighlightGallerySamples()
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
                        text = "${stringResource(R.string.detail_overview_title)} (${highlights.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    highlights.forEach { item ->
                        DeviceHighlightRow(highlight = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun localizedHighlightGallerySamples(): List<DeviceHighlight> =
    localizedPlatformHighlights() + localizedHardwareHighlights() + localizedFallbackHighlights()

@Suppress("MagicNumber")
@Composable
private fun localizedPlatformHighlights(): List<DeviceHighlight> = listOf(
    DeviceHighlight(
        HighlightCategory.XR_SPATIAL,
        stringResource(R.string.highlight_xr_spatial_title),
        stringResource(R.string.highlight_xr_spatial_sub, "Spatial API"),
    ),
    DeviceHighlight(
        HighlightCategory.WEAR_DEVICE,
        stringResource(R.string.highlight_wear_sensors_title, 7),
        stringResource(
            R.string.highlight_wear_sensors_sub,
            listOf(
                stringResource(R.string.wear_sensor_heart_rate),
                stringResource(R.string.wear_sensor_barometer),
                stringResource(R.string.wear_sensor_compass),
            ).joinToString(", "),
        ),
    ),
    DeviceHighlight(
        HighlightCategory.REFRESH_RATE,
        stringResource(R.string.highlight_refresh_ultra_title, "120"),
        stringResource(R.string.highlight_refresh_ultra_sub),
    ),
    DeviceHighlight(
        HighlightCategory.HDR_COLOR,
        stringResource(R.string.highlight_hdr_title),
        stringResource(R.string.highlight_hdr_sub, "HDR10, HDR10+, HLG"),
    ),
    DeviceHighlight(
        HighlightCategory.VIDEO_PLAYBACK,
        stringResource(R.string.highlight_video_av1_4k_title),
        stringResource(R.string.highlight_video_av1_4k_sub, "4K 60fps"),
    ),
    DeviceHighlight(
        HighlightCategory.CAMERA_SYSTEM,
        stringResource(R.string.highlight_camera_pro_title),
        stringResource(
            R.string.highlight_camera_pro_sub,
            listOf(
                CameraHardwareLevel.LEVEL_3.label,
                stringResource(R.string.camera_cap_raw),
                stringResource(R.string.camera_cap_10bit_hdr),
            ).joinToString(", "),
        ),
    ),
    DeviceHighlight(
        HighlightCategory.CAMERA_SYSTEM,
        stringResource(R.string.highlight_camera_capable_title),
        pluralStringResource(R.plurals.highlight_camera_capable_sub, 2, 2),
    ),
    DeviceHighlight(
        HighlightCategory.AUDIO,
        stringResource(R.string.highlight_audio_surround_title),
        stringResource(R.string.highlight_audio_surround_sub, "Dolby Atmos (E-AC-3 JOC), DTS-HD"),
    ),
)

@Suppress("MagicNumber")
@Composable
private fun localizedHardwareHighlights(): List<DeviceHighlight> = listOf(
    DeviceHighlight(
        HighlightCategory.DISPLAY_CLARITY,
        stringResource(R.string.highlight_sharp_dpi_title, 480),
        stringResource(R.string.highlight_sharp_dpi_sub, "XXHDPI"),
    ),
    DeviceHighlight(
        HighlightCategory.FORM_FACTOR,
        stringResource(R.string.highlight_foldable_title),
        stringResource(R.string.highlight_foldable_sub),
    ),
    DeviceHighlight(
        HighlightCategory.SYSTEM_RAM,
        stringResource(R.string.highlight_system_ram_title, stringResource(R.string.text_x_gb, "16.0")),
        stringResource(R.string.highlight_system_ram_sub),
    ),
    DeviceHighlight(
        HighlightCategory.ANDROID_VERSION,
        stringResource(R.string.highlight_modern_android_title, 37),
        stringResource(R.string.highlight_modern_android_sub),
    ),
    DeviceHighlight(
        HighlightCategory.MEMORY_HEADROOM,
        stringResource(R.string.highlight_memory_title, "512 MB"),
        stringResource(R.string.highlight_memory_sub),
    ),
)

@Suppress("MagicNumber")
@Composable
private fun localizedFallbackHighlights(): List<DeviceHighlight> = listOf(
    DeviceHighlight(
        HighlightCategory.MODERN_ARCHITECTURE,
        stringResource(R.string.highlight_arch_64_title, "3.2"),
        stringResource(R.string.highlight_arch_64_sub),
    ),
    DeviceHighlight(
        HighlightCategory.ADAPTIVE_MODES,
        stringResource(R.string.highlight_adaptive_modes_title),
        stringResource(R.string.highlight_adaptive_modes_sub, 4),
    ),
    DeviceHighlight(
        HighlightCategory.COMPACT_ERGONOMICS,
        stringResource(R.string.highlight_compact_title, "6.1\""),
        stringResource(R.string.highlight_compact_sub),
    ),
    DeviceHighlight(
        HighlightCategory.LOW_RAM_EFFICIENCY,
        stringResource(R.string.highlight_low_ram_title),
        stringResource(R.string.highlight_low_ram_sub),
    ),
    DeviceHighlight(
        HighlightCategory.RELIABLE_COMPANION,
        stringResource(R.string.highlight_reliable_title, "1080 × 2400"),
        stringResource(R.string.highlight_reliable_sub),
    ),
)

@Preview(name = "Quick Wins (Dark)", showBackground = true, widthDp = 412, heightDp = 1280)
@Composable
fun QuickWinsDetailDarkPreview() {
    QuickWinsDetailGalleryContent(themeMode = ThemeMode.DARK)
}

@Preview(name = "Quick Wins (Light)", showBackground = true, widthDp = 412, heightDp = 1280)
@Composable
fun QuickWinsDetailLightPreview() {
    QuickWinsDetailGalleryContent(themeMode = ThemeMode.LIGHT)
}

@Preview(name = "Quick Wins (Estonian)", locale = "et", showBackground = true, widthDp = 412, heightDp = 1280)
@Composable
fun QuickWinsDetailEstonianPreview() {
    QuickWinsDetailGalleryContent(themeMode = ThemeMode.LIGHT)
}

@Suppress("MagicNumber")
@Composable
private fun QuickWinsDetailGalleryContent(themeMode: ThemeMode) {
    val context = LocalContext.current
    val entries = sampleLocalizedQuickWinsEntries(context)
    val snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915)
    ResCheckTheme(themeMode = themeMode, dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                entries.forEach { entry ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${entry.sectionTitle} · ${entry.key}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = entry.value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            entry.developerTip?.let { tip ->
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SpecVisualizerSection(
                                entry = entry,
                                snapshot = snapshot,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Suppress("MagicNumber")
private fun sampleLocalizedQuickWinsEntries(context: Context): List<SpecEntry> {
    val webViewEntries = WebViewSpecCollector.buildEntries(
        context,
        WebViewSpecCollector.WebViewSnapshot(
            hasWebViewFeature = true,
            webView = WebViewSpecCollector.RawWebViewInfo(
                packageName = "com.google.android.webview",
                versionName = "134.0.6998.135",
                versionCode = 699813533L,
            ),
        ),
    )
    val gpuEntries = GpuSpecCollector.buildEntries(
        context,
        GpuSpecCollector.GpuSnapshot(
            gpu = GpuSpecCollector.RawGpuInfo(
                renderer = "Mali-G715",
                vendor = "ARM",
                glVersion = "OpenGL ES 3.2 v1.r44p0-01eac0",
                maxTextureSize = 16384,
            ),
        ),
    )
    val pageSizeEntry = SpecEntry(
        id = "hw_memory_page_size",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = context.getString(R.string.text_device_memory),
        key = context.getString(R.string.text_memory_page_size),
        value = "16 KB",
        description = context.getString(R.string.desc_memory_page_size),
        apiReference = "Os.sysconf(OsConstants._SC_PAGESIZE)",
        developerTip = context.getString(R.string.tip_memory_page_size_16kb),
    )
    val sensorEntries = SensorSpecCollector.buildEntries(
        context,
        SensorSpecCollector.RawSensorSnapshot(
            detectedCapabilities = listOf(
                SensorSpecCollector.StandardSensorKind.ACCELEROMETER,
                SensorSpecCollector.StandardSensorKind.GYROSCOPE,
                SensorSpecCollector.StandardSensorKind.MAGNETOMETER,
                SensorSpecCollector.StandardSensorKind.BAROMETER,
                SensorSpecCollector.StandardSensorKind.PROXIMITY,
                SensorSpecCollector.StandardSensorKind.AMBIENT_LIGHT,
                SensorSpecCollector.StandardSensorKind.STEP_COUNTER,
            ),
            hardwareSensors = listOf(
                SensorSpecCollector.RawHardwareSensor(1, "BMI320 Accelerometer", "Bosch"),
                SensorSpecCollector.RawHardwareSensor(4, "BMI320 Gyroscope", "Bosch"),
                SensorSpecCollector.RawHardwareSensor(6, "LPS22DF Pressure", "STMicro"),
                SensorSpecCollector.RawHardwareSensor(5, "TMD3719 Light", "AMS"),
            ),
            totalSensorCount = 47,
            wakeUpSensorCount = 12,
        ),
    )
    return webViewEntries + gpuEntries + pageSizeEntry + sensorEntries
}

@Preview(name = "Display Tools Sheet (Light)", showBackground = true, widthDp = 412)
@Composable
fun DisplayToolsSheetLightPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface {
            DisplayToolsSheetContent(
                onSelectTool = {},
                onOpenDpPxConverter = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(name = "Display Tools Sheet (Estonian)", locale = "et", showBackground = true, widthDp = 412)
@Composable
fun DisplayToolsSheetEstonianPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface {
            DisplayToolsSheetContent(
                onSelectTool = {},
                onOpenDpPxConverter = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Suppress("MagicNumber")
@Preview(name = "Grid & Cutout Inspector", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun GridCutoutInspectorPreview() {
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        GridCutoutInspectorScreen(
            onClose = {},
            previewSnapshot = GridInspectorSnapshot(
                widthPx = 1080,
                heightPx = 2340,
                density = 2.625f,
                densityDpi = 420,
                statusBar = InsetEdgesPx(top = 128),
                navBar = InsetEdgesPx(bottom = 63),
                cutouts = listOf(CutoutRectPx(left = 500, top = 28, right = 580, bottom = 108)),
                roundedCorners = RoundedCornerRadiiPx(topLeft = 104, topRight = 104, bottomRight = 104, bottomLeft = 104),
            ),
        )
    }
}

@Suppress("MagicNumber")
@Preview(name = "Live VRR Tester", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun RefreshRateTesterPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        RefreshRateTesterScreen(
            onClose = {},
            previewData = VrrPreviewData(
                reportedHz = 120f,
                supportedRates = listOf(120, 60),
                snapshot = FrameRateSnapshot(
                    measuredFps = 119.8f,
                    avgFrameMs = 8.35f,
                    minFrameMs = 8.1f,
                    maxFrameMs = 8.9f,
                    recentFrameMs = List(45) { idx -> if (idx % 9 == 0) 8.8f else 8.3f },
                    sampleCount = 45,
                ),
            ),
        )
    }
}

@Suppress("MagicNumber")
@Preview(name = "Resolution Explainer (Phone & TV)", showBackground = true, widthDp = 412, heightDp = 960)
@Composable
fun ResolutionExplainerPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.res_explainer_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        ResolutionExplainerSection(
                            detail = samplePhoneResolutionExplainer(),
                            onOpenDisplaySettings = {},
                        )
                    }
                }
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.res_explainer_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        ResolutionExplainerSection(detail = sampleTvResolutionExplainer())
                    }
                }
            }
        }
    }
}

@Suppress("MagicNumber")
@Preview(name = "DP/PX Converter & Qualifiers", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
fun DpPxConverterAndQualifiersPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DpPxConverterCard(
                    composeDensity = Density(density = 2.625f, fontScale = 1.0f),
                    initialDirection = ConversionDirection.DP_TO_PX,
                    onCopyText = {},
                )
                ResourceQualifiersCard(
                    qualifiers = DpPxConverter.buildResourceQualifiers(
                        smallestWidthDp = 411,
                        windowWidthDp = 411,
                        windowHeightDp = 914,
                        densityDpi = 420,
                    ),
                    onCopyText = {},
                )
            }
        }
    }
}

@Suppress("MagicNumber")
@Preview(name = "Phase 2 Tools (Estonian)", locale = "et", showBackground = true, widthDp = 412, heightDp = 1120)
@Composable
fun Phase2ToolsEstonianPreview() {
    ResCheckTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.res_explainer_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        ResolutionExplainerSection(
                            detail = samplePhoneResolutionExplainer(),
                            onOpenDisplaySettings = {},
                        )
                    }
                }
                DpPxConverterCard(
                    composeDensity = Density(density = 2.625f, fontScale = 1.0f),
                    initialDirection = ConversionDirection.DP_TO_PX,
                    onCopyText = {},
                )
                ResourceQualifiersCard(
                    qualifiers = DpPxConverter.buildResourceQualifiers(
                        smallestWidthDp = 411,
                        windowWidthDp = 411,
                        windowHeightDp = 914,
                        densityDpi = 420,
                    ),
                    onCopyText = {},
                )
            }
        }
    }
}

@Suppress("MagicNumber")
private fun samplePhoneResolutionExplainer() = ResolutionExplainerDetail(
    physicalWidthPx = 1080,
    physicalHeightPx = 2400,
    windowWidthPx = 1080,
    windowHeightPx = 2400,
    windowWidthDp = 411,
    windowHeightDp = 914,
    usableWidthDp = 411,
    usableHeightDp = 842,
    usableWidthPx = 1079,
    usableHeightPx = 2210,
    reason = ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS,
)

@Suppress("MagicNumber")
private fun sampleTvResolutionExplainer() = ResolutionExplainerDetail(
    physicalWidthPx = 3840,
    physicalHeightPx = 2160,
    windowWidthPx = 1920,
    windowHeightPx = 1080,
    windowWidthDp = 960,
    windowHeightDp = 540,
    usableWidthDp = 960,
    usableHeightDp = 540,
    usableWidthPx = 1920,
    usableHeightPx = 1080,
    reason = ResolutionExplainerReason.TV_UI_SCALING,
)

@Preview(name = "Audio & Surround (EN Dark)", device = Devices.PHONE, showBackground = true, heightDp = 1150)
@Preview(name = "Audio & Surround (ET Dark)", device = Devices.PHONE, locale = "et", showBackground = true, heightDp = 1150)
@Composable
fun AudioCapabilitiesPreview() {
    val audioEntry = previewAudioCapabilitiesEntry()
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SpecDetailPane(
                entry = audioEntry,
                snapshot = LiveEnvironmentSnapshot(windowWidthDp = 411, windowHeightDp = 914),
                relatedEntries = emptyList(),
                showBackButton = true,
                onBack = {},
                onCopyText = {},
                onShareText = {},
                onSelectRelated = {},
            )
        }
    }
}

@Composable
private fun previewAudioCapabilitiesEntry(): SpecEntry {
    val hdmiEarc = stringResource(R.string.audio_route_hdmi_earc)
    val ch71 = stringResource(R.string.audio_channels_layout, "7.1", stringResource(R.string.audio_channels_count, 8))
    val chStereo = stringResource(R.string.audio_channels_stereo)
    return SpecEntry(
        id = "audio_active_output",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = stringResource(R.string.text_audio_surround),
        key = stringResource(R.string.text_audio_active_output),
        value = "$hdmiEarc · 192 kHz · $ch71",
        description = stringResource(R.string.desc_audio_active_output),
        apiReference = "AudioManager.getAudioDevicesForAttributes() · getDirectProfilesForAttributes()",
        developerTip = stringResource(R.string.tip_audio_hdmi_surround),
        visualKind = SpecVisualKind.AUDIO_OUTPUT,
        audioDetail = AudioDetail(
            activeRouteLabel = hdmiEarc,
            hasSurroundPassthrough = true,
            isSpatialSupported = true,
            isSpatialAvailable = true,
            isSpatialEnabled = true,
            isHeadTrackingAvailable = true,
            isProAudio = true,
            metricChips = listOf("192 kHz", ch71),
            directFormatChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Dolby TrueHD", "Dolby Digital+ (E-AC-3)", "DTS:X (UHD)"),
            hiResPcmChips = listOf("PCM 24-bit", "PCM Float"),
            decoderChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Opus", "FLAC", "AAC"),
            featureChips = listOf(
                stringResource(R.string.audio_cap_pro_audio),
                stringResource(R.string.audio_cap_low_latency),
                stringResource(R.string.audio_cap_midi),
            ),
            connectedOutputs = listOf(
                AudioOutputRouteDetail(
                    typeLabel = hdmiEarc,
                    isActive = true,
                    maxSampleRateLabel = "192 kHz",
                    maxChannelsLabel = ch71,
                    formatChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Dolby TrueHD", "DTS:X (UHD)"),
                ),
                AudioOutputRouteDetail(
                    typeLabel = stringResource(R.string.audio_route_ble_headset),
                    isActive = false,
                    maxSampleRateLabel = "48 kHz",
                    maxChannelsLabel = chStereo,
                ),
                AudioOutputRouteDetail(
                    typeLabel = stringResource(R.string.audio_route_speaker),
                    isActive = false,
                    maxSampleRateLabel = "48 kHz",
                    maxChannelsLabel = chStereo,
                ),
            ),
        ),
    )
}
