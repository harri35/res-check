@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.wear.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.harrikirik.rescheck.model.AudioTestChannel
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.DeviceOverviewHighlights
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.util.AudioPlaybackState
import com.harrikirik.rescheck.util.FrameRateSnapshot
import com.harrikirik.rescheck.wear.ui.theme.ResCheckWearTheme

internal fun sampleWearUiState(): WearUiState = WearUiState(
    entries = sampleWearDisplayEntries() + sampleWearScreenEntries() + sampleWearHardwareEntries(),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 227,
        windowHeightDp = 227,
        windowWidthPx = 454,
        windowHeightPx = 454,
    ),
    highlights = sampleWearHighlights(),
)

private fun sampleWearDisplayEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "device_model",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "Model",
        value = "Google Pixel Watch 3",
        description = "Consumer model name reported by the manufacturer.",
        apiReference = "android.os.Build.MODEL",
    ),
    SpecEntry(
        id = "display_0_resolution_px",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Physical resolution (px)",
        value = "454x454 px",
        description = "Native physical pixel dimensions of the active watch display mode.",
        apiReference = "Display.Mode.getPhysicalWidth() / getPhysicalHeight()",
    ),
    SpecEntry(
        id = "display_0_refresh_rate",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Refresh rate",
        value = "60.00 Hz",
        description = "Current display refresh rate in frames per second.",
        apiReference = "Display.getRefreshRate()",
    ),
)

private fun sampleWearScreenEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "screen_logical_size_dp",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Logical size (dp)",
        value = "227x227 dp",
        description = "Density-independent pixel dimensions used by Compose and resource qualifiers.",
        apiReference = "Configuration.screenWidthDp / screenHeightDp",
    ),
    SpecEntry(
        id = "screen_density",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Screen density",
        value = "320 dpi (XHDPI)",
        description = "Logical screen density bucket.",
        apiReference = "DisplayMetrics.densityDpi",
        densityDpi = 320,
        densityBucket = "XHDPI",
    ),
    SpecEntry(
        id = "wear_screen_shape",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Watch screen shape",
        value = "Round",
        description = "Indicates whether the watch display is circular or rectangular.",
        apiReference = "Configuration.isScreenRound",
    ),
    SpecEntry(
        id = "wear_size_tier",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Wear screen tier",
        value = "Large (227 dp)",
        description = "Wear OS responsive layout tier based on the 225 dp Material 3 breakpoint.",
        apiReference = "LocalConfiguration.current.screenWidthDp >= 225",
        developerTip = "Large Wear screen (>= 225 dp): fits extra metrics and richer cards cleanly.",
    ),
)

private fun sampleWearHardwareEntries(): List<SpecEntry> = listOf(
    SpecEntry(
        id = "wear_rotary_input",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Rotary input (crown / bezel)",
        value = "Yes",
        description = "Whether a rotating crown or bezel encoder is available for scrolling.",
        apiReference = "InputDevice.SOURCE_ROTARY_ENCODER",
    ),
    SpecEntry(
        id = "hw_total_ram",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Device memory",
        key = "System RAM",
        value = "2.0 GB total (980 MB available)",
        description = "Total physical RAM installed in the watch and currently available memory.",
        apiReference = "ActivityManager.getMemoryInfo()",
    ),
    SpecEntry(
        id = "hw_supported_abis",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Device ABI",
        key = "Supported ABIs",
        value = "[arm64-v8a, armeabi-v7a]",
        description = "Native CPU instruction sets supported by this watch.",
        apiReference = "android.os.Build.SUPPORTED_ABIS",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("arm64-v8a", "armeabi-v7a"),
    ),
    SpecEntry(
        id = "wear_hardware_features",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Watch hardware & sensors",
        key = "Watch hardware features",
        value = "Speaker, Microphone, NFC, LTE / eSIM, Wi-Fi, Bluetooth LE, GPS",
        description = "Connectivity and audio hardware reported without runtime permissions.",
        apiReference = "PackageManager.hasSystemFeature() · AudioManager.getDevices()",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("Speaker", "Microphone", "NFC", "LTE / eSIM", "Wi-Fi", "Bluetooth LE", "GPS"),
    ),
    SpecEntry(
        id = "wear_sensors_summary",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Watch hardware & sensors",
        key = "Watch sensors",
        value = "Heart rate, Off-body detect, Barometer, Step counter, Compass, Gyroscope",
        description = "Key health, environment, and motion sensors detected with zero-permission presence checks.",
        apiReference = "SensorManager.getDefaultSensor()",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = listOf("Heart rate", "Off-body detect", "Barometer", "Step counter", "Compass", "Gyroscope"),
    ),
)

private fun sampleWearHighlights(): DeviceOverviewHighlights = DeviceOverviewHighlights(
    modelName = "Google Pixel Watch 3",
    funFact = "Google's signature domed circular Wear OS watch, blending Fitbit health sensing with clean Material 3 design!",
    highlights = listOf(
        DeviceHighlight(
            category = HighlightCategory.WEAR_DEVICE,
            title = "Packed with 6 key watch sensors",
            subtitle = "Includes Heart rate, Off-body detect, Barometer and more for health and navigation.",
        ),
        DeviceHighlight(
            category = HighlightCategory.WEAR_DEVICE,
            title = "Spacious 227 dp Wear OS canvas",
            subtitle = "Meets the 225 dp large-watch breakpoint for extra info at a glance.",
        ),
    ),
)

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun WearHomeScreenPreview() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearHomeScreen(
                uiState = sampleWearUiState(),
                onOpenHighlights = {},
                onOpenCategory = {},
                onSendToPhone = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
fun WearSpecListPreview() {
    val state = sampleWearUiState()
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearSpecListScreen(
                category = SpecCategoryType.SCREEN,
                entries = state.entriesFor(SpecCategoryType.SCREEN),
                onOpenDetail = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
fun WearSpecDetailPreview() {
    val state = sampleWearUiState()
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearSpecDetailScreen(entry = state.findSpec("wear_hardware_features"))
        }
    }
}

@WearPreviewDevices
@Composable
fun WearHighlightsPreview() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearHighlightsScreen(uiState = sampleWearUiState())
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun WearHighlightsVersionFooterPreview() {
    val state = sampleWearUiState()
    val lastIndex = 1 + (if (state.highlights.funFact != null) 1 else 0) + state.highlights.highlights.size
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearHighlightsScreen(
                uiState = state,
                versionName = "5.2.0-development-debug",
                initialAnchorItemIndex = lastIndex,
            )
        }
    }
}

@WearPreviewDevices
@Composable
fun WearRoundGridInspectorPreview() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearRoundGridInspectorScreen()
        }
    }
}

@Suppress("MagicNumber")
@WearPreviewDevices
@Composable
fun WearRefreshRateTestPreview() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearRefreshRateTestScreen(
                previewReportedHz = 60f,
                previewSnapshot = FrameRateSnapshot(
                    measuredFps = 59.9f,
                    avgFrameMs = 16.7f,
                    minFrameMs = 16.4f,
                    maxFrameMs = 17.1f,
                    sampleCount = 30,
                ),
            )
        }
    }
}

@WearPreviewDevices
@Composable
fun WearSpeakerTestPreview() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearSpeakerTestScreen(
                previewData = WearSpeakerPreviewData(
                    outputLabel = "Bluetooth A2DP",
                    volumePercent = 65,
                    hasExternalStereo = true,
                    playbackState = AudioPlaybackState.PlayingChannel(AudioTestChannel.LEFT),
                ),
            )
        }
    }
}
