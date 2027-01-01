package com.harrikirik.rescheck.model

import android.view.Display
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harrikirik.rescheck.core.R

enum class SpecCategoryType(@param:StringRes val labelRes: Int) {
    ALL(R.string.nav_all),
    DEVICE(R.string.nav_device),
    DISPLAY(R.string.nav_display),
    SCREEN(R.string.nav_screen),
    HARDWARE(R.string.nav_hardware),
}

enum class SpecVisualKind {
    NONE,
    DENSITY_SCALE,
    WINDOW_SIZE_CLASS,
    FONT_SCALE,
    CHIP_LIST,
    VIDEO_CODEC,
    CAMERA_SENSOR,
    RESOLUTION_EXPLAINER,
    AUDIO_OUTPUT,
}

enum class SpecLayoutMode {
    LIST,
    GRID,
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class ExportFormat(val mimeType: String, val extension: String) {
    PLAIN_TEXT("text/plain", "txt"),
    MARKDOWN("text/markdown", "md"),
    JSON("application/json", "json"),
}

enum class FoldablePosture(@param:StringRes val labelRes: Int) {
    NOT_FOLDABLE(R.string.posture_not_foldable),
    FLAT(R.string.posture_flat),
    BOOK(R.string.posture_book),
    TABLETOP(R.string.posture_tabletop),
}

enum class XrSpatialCapability(@param:StringRes val labelRes: Int) {
    SPATIAL_UI(R.string.xr_cap_spatial_ui),
    CONTENT_3D(R.string.xr_cap_content_3d),
    APP_ENVIRONMENT(R.string.xr_cap_app_environment),
    PASSTHROUGH_CONTROL(R.string.xr_cap_passthrough_control),
    SPATIAL_AUDIO(R.string.xr_cap_spatial_audio),
}

@Immutable
data class LiveXrSnapshot(
    val isXrSessionActive: Boolean = false,
    val isFullSpace: Boolean = false,
    val spatialCapabilities: List<XrSpatialCapability> = emptyList(),
    val displayBlendMode: String? = null,
)

@Immutable
data class LiveEnvironmentSnapshot(
    val windowWidthDp: Int = 0,
    val windowHeightDp: Int = 0,
    val windowWidthPx: Int = 0,
    val windowHeightPx: Int = 0,
    val usableWidthPx: Int = 0,
    val usableHeightPx: Int = 0,
    val hostDisplayId: Int = Display.DEFAULT_DISPLAY,
    val widthSizeClass: String = "",
    val heightSizeClass: String = "",
    val foldablePosture: FoldablePosture = FoldablePosture.NOT_FOLDABLE,
    val displayCount: Int = 1,
    val xrSnapshot: LiveXrSnapshot = LiveXrSnapshot(),
)

@Immutable
data class VideoCodecDetail(
    val codecTitle: String,
    val mimeType: String,
    val isSupported: Boolean,
    val isHardwareAccelerated: Boolean,
    val hasSoftwareFallback: Boolean = false,
    val maxResolutionFps: String? = null,
    val bitDepthLabel: String? = null,
    val hdrFormats: List<String> = emptyList(),
    val maxProfileLevel: String? = null,
    val maxBitrateLabel: String? = null,
    val features: List<String> = emptyList(),
    val decoderNames: List<String> = emptyList(),
    val maxInstances: Int? = null,
)

@Suppress("MagicNumber")
enum class CameraHardwareLevel(val label: String, val rank: Int) {
    LEVEL_3("LEVEL_3", 4),
    FULL("FULL", 3),
    LIMITED("LIMITED", 2),
    EXTERNAL("EXTERNAL", 1),
    LEGACY("LEGACY", 0),
    UNKNOWN("UNKNOWN", -1),
    ;

    val isHighCapability: Boolean
        get() = this == LEVEL_3 || this == FULL

    val isLegacy: Boolean
        get() = this == LEGACY
}

@Immutable
data class PhysicalCameraLensDetail(
    val cameraId: String,
    val megapixelsLabel: String? = null,
    val apertureLabel: String? = null,
    val focalLengthLabel: String? = null,
    val sensorSizeLabel: String? = null,
    val hasOis: Boolean = false,
)

@Immutable
data class CameraDetail(
    val cameraId: String,
    val facingLabel: String,
    val hardwareLevel: CameraHardwareLevel = CameraHardwareLevel.UNKNOWN,
    val isLogicalMultiCamera: Boolean = false,
    val supportsRaw: Boolean = false,
    val hasOis: Boolean = false,
    val supportsTenBitHdr: Boolean = false,
    val megapixelsLabel: String? = null,
    val sensorSizeLabel: String? = null,
    val apertureLabel: String? = null,
    val focalLengthLabel: String? = null,
    val maxPhotoSizeLabel: String? = null,
    val maxVideoSizeLabel: String? = null,
    val highSpeedVideoLabel: String? = null,
    val zoomRangeLabel: String? = null,
    val sensorOrientationDeg: Int? = null,
    val capabilityChips: List<String> = emptyList(),
    val extensionChips: List<String> = emptyList(),
    val physicalLenses: List<PhysicalCameraLensDetail> = emptyList(),
    val croppedSubCameraIds: List<String> = emptyList(),
)

enum class ResolutionExplainerReason {
    TV_UI_SCALING,
    SYSTEM_BARS_AND_CUTOUTS,
    MULTI_WINDOW_OR_SCALED,
    EXACT_MATCH,
}

@Immutable
data class ResolutionExplainerDetail(
    val physicalWidthPx: Int,
    val physicalHeightPx: Int,
    val windowWidthPx: Int,
    val windowHeightPx: Int,
    val windowWidthDp: Int,
    val windowHeightDp: Int,
    val usableWidthDp: Int,
    val usableHeightDp: Int,
    val usableWidthPx: Int,
    val usableHeightPx: Int,
    val reason: ResolutionExplainerReason,
)

@Immutable
data class AudioOutputRouteDetail(
    val typeLabel: String,
    val isActive: Boolean = false,
    val maxSampleRateLabel: String? = null,
    val maxChannelsLabel: String? = null,
    val formatChips: List<String> = emptyList(),
)

@Immutable
data class AudioDetail(
    val activeRouteLabel: String? = null,
    val isSpatialSupported: Boolean = false,
    val isSpatialAvailable: Boolean = false,
    val isSpatialEnabled: Boolean = false,
    val isHeadTrackingAvailable: Boolean = false,
    val hasSurroundPassthrough: Boolean = false,
    val isProAudio: Boolean = false,
    val isLowLatency: Boolean = false,
    val metricChips: List<String> = emptyList(),
    val directFormatChips: List<String> = emptyList(),
    val hiResPcmChips: List<String> = emptyList(),
    val decoderChips: List<String> = emptyList(),
    val featureChips: List<String> = emptyList(),
    val connectedOutputs: List<AudioOutputRouteDetail> = emptyList(),
)

@Immutable
data class SpecEntry(
    val id: String,
    val categoryType: SpecCategoryType,
    val sectionTitle: String,
    val key: String,
    val value: String,
    val description: String,
    val apiReference: String? = null,
    val developerTip: String? = null,
    val visualKind: SpecVisualKind = SpecVisualKind.NONE,
    val densityDpi: Int? = null,
    val densityBucket: String? = null,
    val fontScale: Float? = null,
    val totalRamBytes: Long? = null,
    val chipValues: List<String> = emptyList(),
    val videoCodecDetail: VideoCodecDetail? = null,
    val cameraDetail: CameraDetail? = null,
    val resolutionExplainer: ResolutionExplainerDetail? = null,
    val audioDetail: AudioDetail? = null,
    val relatedIds: List<String> = emptyList(),
) {
    fun toPrintablePair(): String = "$key: $value"
}

@Immutable
data class SpecUiState(
    val allEntries: List<SpecEntry> = emptyList(),
    val filteredEntries: List<SpecEntry> = emptyList(),
    val selectedCategory: SpecCategoryType = SpecCategoryType.ALL,
    val searchQuery: String = "",
    val layoutMode: SpecLayoutMode = SpecLayoutMode.LIST,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val selectedIds: Set<String> = emptySet(),
    val lastAnchorId: String? = null,
    val environmentSnapshot: LiveEnvironmentSnapshot = LiveEnvironmentSnapshot(),
    val isFullscreen: Boolean = false,
)

enum class HighlightCategory {
    XR_SPATIAL,
    WEAR_DEVICE,
    REFRESH_RATE,
    HDR_COLOR,
    VIDEO_PLAYBACK,
    CAMERA_SYSTEM,
    AUDIO,
    DISPLAY_CLARITY,
    FORM_FACTOR,
    SYSTEM_RAM,
    ANDROID_VERSION,
    MEMORY_HEADROOM,
    MODERN_ARCHITECTURE,
    ADAPTIVE_MODES,
    COMPACT_ERGONOMICS,
    LOW_RAM_EFFICIENCY,
    RELIABLE_COMPANION,
}

@Immutable
data class DeviceHighlight(val category: HighlightCategory, val title: String, val subtitle: String)

@Immutable
data class DeviceOverviewHighlights(val modelName: String, val funFact: String?, val highlights: List<DeviceHighlight>)
