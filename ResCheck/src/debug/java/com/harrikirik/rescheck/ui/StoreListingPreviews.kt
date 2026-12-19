@file:Suppress("MatchingDeclarationName", "MagicNumber", "TooManyFunctions")

package com.harrikirik.rescheck.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecLayoutMode
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.theme.ResCheckTheme

private const val PHONE_SPEC = "spec:width=1080px,height=1920px,dpi=420"
private const val FOLDABLE_SQUARE_SPEC = "spec:width=1800px,height=1800px,dpi=320"
private const val FOLDABLE_4_3_SPEC = "spec:width=1920px,height=1440px,dpi=320"
private const val FOLDABLE_COVER_SPEC = "spec:width=1200px,height=1920px,dpi=480"
private const val TABLET_7_SPEC = "spec:width=1920px,height=1080px,dpi=280"
private const val TABLET_10_SPEC = "spec:width=2560px,height=1440px,dpi=320"
private const val DESKTOP_SPEC = "spec:width=1920px,height=1080px,dpi=160"
private const val TV_SPEC = "spec:width=1920px,height=1080px,dpi=320"
private const val RAM_16_GB_BYTES = 16L * 1024L * 1024L * 1024L
private const val RAM_12_GB_BYTES = 12L * 1024L * 1024L * 1024L
private const val RAM_3_GB_BYTES = 3L * 1024L * 1024L * 1024L

// =============================================================================
// Phone (1080 x 1920 px, 9:16)
// =============================================================================

@Preview(name = "01 Phone List Dark", device = PHONE_SPEC, showBackground = true)
@Composable
fun StorePhone01ListDark() {
    StoreAppPreviewHost(state = phoneStoreState(ThemeMode.DARK))
}

@Preview(name = "02 Phone Overview Dark", device = PHONE_SPEC, showBackground = true)
@Composable
fun StorePhone02OverviewDark() {
    val state = phoneStoreState(ThemeMode.DARK)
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

@Preview(name = "03 Phone Detail Density Dark", device = PHONE_SPEC, showBackground = true)
@Composable
fun StorePhone03DetailDensityDark() {
    val state = phoneStoreState(ThemeMode.DARK)
    val densityEntry = state.allEntries.first { it.id == "screen_density" }
    val related = densityEntry.relatedIds.mapNotNull { id -> state.allEntries.firstOrNull { it.id == id } }
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpecDetailPane(
            entry = densityEntry,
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

@Preview(name = "04 Phone Hardware Light", device = PHONE_SPEC, showBackground = true)
@Composable
fun StorePhone04HardwareLight() {
    StoreAppPreviewHost(state = phoneStoreState(ThemeMode.LIGHT, category = SpecCategoryType.HARDWARE))
}

// =============================================================================
// Foldable (1:1 Unfolded, 4:3 Unfolded, 10:16 Folded Cover — Pixel 9 Pro Fold)
// =============================================================================

@Preview(name = "01 Foldable Unfolded 1:1 Overview Dark", device = FOLDABLE_SQUARE_SPEC, showBackground = true)
@Composable
fun StoreFoldable01UnfoldedSquareDark() {
    StoreAppPreviewHost(state = foldableUnfoldedSquareStoreState(ThemeMode.DARK))
}

@Preview(name = "02 Foldable Unfolded 4:3 Window Dark", device = FOLDABLE_4_3_SPEC, showBackground = true)
@Composable
fun StoreFoldable02Unfolded4by3DetailDark() {
    StoreAppPreviewHost(
        state = foldableUnfolded4by3StoreState(
            themeMode = ThemeMode.DARK,
            posture = FoldablePosture.BOOK,
        ),
        initialSpecId = "screen_window_size_dp",
    )
}

@Preview(name = "03 Foldable Folded 10:16 Cover Dark", device = FOLDABLE_COVER_SPEC, showBackground = true)
@Composable
fun StoreFoldable03FoldedCoverDark() {
    StoreAppPreviewHost(state = foldableCoverStoreState(ThemeMode.DARK))
}

@Preview(name = "04 Foldable Unfolded 4:3 Hardware Light", device = FOLDABLE_4_3_SPEC, showBackground = true)
@Composable
fun StoreFoldable04Unfolded4by3HardwareLight() {
    StoreAppPreviewHost(
        state = foldableUnfolded4by3StoreState(
            themeMode = ThemeMode.LIGHT,
            category = SpecCategoryType.HARDWARE,
            posture = FoldablePosture.FLAT,
        ),
        initialSpecId = "hw_vulkan_version",
    )
}

// =============================================================================
// 7-inch Tablet (1920 x 1080 px, 16:9 — Expanded 2-pane + Collapsed Rail)
// =============================================================================

@Preview(name = "01 Tablet 7 Overview Dark", device = TABLET_7_SPEC, showBackground = true)
@Composable
fun StoreTablet7OverviewDark() {
    StoreAppPreviewHost(state = tablet7StoreState(ThemeMode.DARK))
}

@Preview(name = "02 Tablet 7 Detail Density Dark", device = TABLET_7_SPEC, showBackground = true)
@Composable
fun StoreTablet7DetailDensityDark() {
    StoreAppPreviewHost(state = tablet7StoreState(ThemeMode.DARK), initialSpecId = "screen_density")
}

@Preview(name = "03 Tablet 7 Detail Window Dark", device = TABLET_7_SPEC, showBackground = true)
@Composable
fun StoreTablet7DetailWindowDark() {
    StoreAppPreviewHost(state = tablet7StoreState(ThemeMode.DARK), initialSpecId = "screen_window_size_dp")
}

@Preview(name = "04 Tablet 7 Hardware Light", device = TABLET_7_SPEC, showBackground = true)
@Composable
fun StoreTablet7HardwareLight() {
    StoreAppPreviewHost(
        state = tablet7StoreState(ThemeMode.LIGHT, category = SpecCategoryType.HARDWARE),
        initialSpecId = "hw_vulkan_version",
    )
}

// =============================================================================
// 10-inch Tablet (2560 x 1440 px, 16:9 — Large + Expanded Wide Rail)
// =============================================================================

@Preview(name = "01 Tablet 10 Overview Dark", device = TABLET_10_SPEC, showBackground = true)
@Composable
fun StoreTablet10OverviewDark() {
    StoreAppPreviewHost(state = tablet10StoreState(ThemeMode.DARK))
}

@Preview(name = "02 Tablet 10 Detail Density Dark", device = TABLET_10_SPEC, showBackground = true)
@Composable
fun StoreTablet10DetailDensityDark() {
    StoreAppPreviewHost(state = tablet10StoreState(ThemeMode.DARK), initialSpecId = "screen_density")
}

@Preview(name = "03 Tablet 10 Detail Font Scale Dark", device = TABLET_10_SPEC, showBackground = true)
@Composable
fun StoreTablet10DetailFontScaleDark() {
    StoreAppPreviewHost(state = tablet10StoreState(ThemeMode.DARK), initialSpecId = "screen_font_scale")
}

@Preview(name = "04 Tablet 10 Hardware Light", device = TABLET_10_SPEC, showBackground = true)
@Composable
fun StoreTablet10HardwareLight() {
    StoreAppPreviewHost(
        state = tablet10StoreState(ThemeMode.LIGHT, category = SpecCategoryType.HARDWARE),
        initialSpecId = "hw_total_ram",
    )
}

// =============================================================================
// Desktop / Chromebook (1920 x 1080 px, 16:9 — Extra-Large + Grid Mode)
// =============================================================================

@Preview(name = "01 Desktop Overview Grid Dark", device = DESKTOP_SPEC, showBackground = true)
@Composable
fun StoreDesktop01OverviewGridDark() {
    StoreAppPreviewHost(state = desktopStoreState(ThemeMode.DARK, layoutMode = SpecLayoutMode.GRID))
}

@Preview(name = "02 Desktop Detail Window Dark", device = DESKTOP_SPEC, showBackground = true)
@Composable
fun StoreDesktop02DetailWindowDark() {
    StoreAppPreviewHost(
        state = desktopStoreState(ThemeMode.DARK, layoutMode = SpecLayoutMode.GRID),
        initialSpecId = "screen_window_size_dp",
    )
}

@Preview(name = "03 Desktop MultiSelect Dark", device = DESKTOP_SPEC, showBackground = true)
@Composable
fun StoreDesktop03MultiSelectDark() {
    val selected = setOf("device_model", "display_0_resolution_px", "screen_density")
    StoreAppPreviewHost(
        state = desktopStoreState(ThemeMode.DARK, layoutMode = SpecLayoutMode.GRID, selectedIds = selected),
        initialSpecId = "screen_density",
    )
}

@Preview(name = "04 Desktop Hardware Light", device = DESKTOP_SPEC, showBackground = true)
@Composable
fun StoreDesktop04HardwareLight() {
    StoreAppPreviewHost(
        state = desktopStoreState(
            themeMode = ThemeMode.LIGHT,
            category = SpecCategoryType.HARDWARE,
            layoutMode = SpecLayoutMode.GRID,
        ),
        initialSpecId = "hw_vulkan_version",
    )
}

// =============================================================================
// Android TV (1920 x 1080 px, 16:9 — Dedicated 10-foot 2-pane UI)
// =============================================================================

@Preview(name = "01 TV Device Spotlight", device = TV_SPEC, showBackground = true)
@Composable
fun StoreTv01DeviceSpotlight() {
    TvSpecContent(
        uiState = tvStoreState(SpecCategoryType.ALL),
        onCategorySelected = {},
        initialFocusedSpecId = "device_model",
    )
}

@Preview(name = "02 TV Display HDR", device = TV_SPEC, showBackground = true)
@Composable
fun StoreTv02DisplayHdr() {
    TvSpecContent(
        uiState = tvStoreState(SpecCategoryType.DISPLAY),
        onCategorySelected = {},
        initialFocusedSpecId = "display_0_hdr",
    )
}

@Preview(name = "03 TV Hardware Vulkan", device = TV_SPEC, showBackground = true)
@Composable
fun StoreTv03HardwareVulkan() {
    TvSpecContent(
        uiState = tvStoreState(SpecCategoryType.HARDWARE),
        onCategorySelected = {},
        initialFocusedSpecId = "hw_vulkan_version",
    )
}

@Preview(name = "04 TV Screen Density", device = TV_SPEC, showBackground = true)
@Composable
fun StoreTv04ScreenDensity() {
    TvSpecContent(
        uiState = tvStoreState(SpecCategoryType.SCREEN),
        onCategorySelected = {},
        initialFocusedSpecId = "screen_density",
    )
}

// =============================================================================
// Shared Preview Host & Curated Realistic Device Profiles
// =============================================================================

@Composable
private fun StoreAppPreviewHost(
    state: SpecUiState,
    initialSpecId: String? = null,
) {
    ResCheckTheme(themeMode = state.themeMode, dynamicColor = false) {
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
            initialSpecId = initialSpecId,
        )
    }
}

private fun buildStoreState(
    entries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
    layoutMode: SpecLayoutMode = SpecLayoutMode.LIST,
    selectedIds: Set<String> = emptySet(),
): SpecUiState = SpecUiState(
    allEntries = entries,
    filteredEntries = SpecViewModel.filterEntries(entries, category, ""),
    selectedCategory = category,
    layoutMode = layoutMode,
    themeMode = themeMode,
    selectedIds = selectedIds,
    environmentSnapshot = snapshot,
)

private fun phoneStoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
): SpecUiState = buildStoreState(
    entries = deviceEntries(model = "Pixel 9", api = "36 (ANDROID 16)", manufacturer = "Google", codename = "tokay") +
        displayEntries(
            resolution = "1080x1920 px",
            refreshRate = "120.00 Hz",
            modes = listOf("1080x1920 @ 120.00Hz", "1080x1920 @ 60.00Hz"),
            hdr = listOf("HDR10", "HDR10+", "HLG"),
            physicalSize = "6.3\"",
        ) +
        screenEntries(
            windowDp = "411x731 dp",
            windowTip = "Current width fits Compact (<600dp): ideal for single-pane navigation.",
            smallestWidthDp = "411 dp",
            dpi = 420,
            bucket = "420DPI",
            scaleFactor = "2.63",
            fontScale = 1.15f,
        ) +
        hardwareEntries(
            ramLabel = "12.0 GB total (7.4 GB available)",
            ramBytes = RAM_12_GB_BYTES,
            soc = "Google Tensor G4",
            cores = "8 cores",
            storage = "256.0 GB total (184.2 GB free)",
            vulkan = "Vulkan 1.3.0 (Level 1)",
        ),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 411,
        windowHeightDp = 731,
        windowWidthPx = 1080,
        windowHeightPx = 1920,
        widthSizeClass = "Compact",
        heightSizeClass = "Medium",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun foldableUnfoldedSquareStoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
): SpecUiState = buildStoreState(
    entries = foldableBaseDeviceEntries() +
        displayEntries(
            resolution = "1800x1800 px",
            refreshRate = "120.00 Hz",
            modes = listOf("1800x1800 @ 120.00Hz", "1800x1800 @ 60.00Hz"),
            hdr = listOf("HDR10", "HDR10+", "HLG"),
            physicalSize = "8.0\"",
        ) +
        screenEntries(
            windowDp = "900x900 dp",
            windowTip = "Current width fits Expanded (840-1199dp): ideal for side-by-side foldable multitasking.",
            smallestWidthDp = "900 dp",
            dpi = 320,
            bucket = "XHDPI",
            scaleFactor = "2.00",
            fontScale = 1.0f,
        ) +
        foldableBaseHardwareEntries(),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 900,
        windowHeightDp = 900,
        windowWidthPx = 1800,
        windowHeightPx = 1800,
        widthSizeClass = "Expanded",
        heightSizeClass = "Expanded",
        foldablePosture = FoldablePosture.FLAT,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun foldableUnfolded4by3StoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
    posture: FoldablePosture = FoldablePosture.FLAT,
): SpecUiState = buildStoreState(
    entries = foldableBaseDeviceEntries() +
        displayEntries(
            resolution = "1920x1440 px",
            refreshRate = "120.00 Hz",
            modes = listOf("1920x1440 @ 120.00Hz", "1920x1440 @ 60.00Hz"),
            hdr = listOf("HDR10", "HDR10+", "HLG"),
            physicalSize = "8.0\"",
        ) +
        screenEntries(
            windowDp = "960x720 dp",
            windowTip = "Current width fits Expanded (840-1199dp): ideal for side-by-side list-detail panes.",
            smallestWidthDp = "720 dp",
            dpi = 320,
            bucket = "XHDPI",
            scaleFactor = "2.00",
            fontScale = 1.0f,
        ) +
        foldableBaseHardwareEntries(),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 960,
        windowHeightDp = 720,
        windowWidthPx = 1920,
        windowHeightPx = 1440,
        widthSizeClass = "Expanded",
        heightSizeClass = "Medium",
        foldablePosture = posture,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun foldableCoverStoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
): SpecUiState = buildStoreState(
    entries = foldableBaseDeviceEntries() +
        displayEntries(
            resolution = "1200x1920 px",
            refreshRate = "120.00 Hz",
            modes = listOf("1200x1920 @ 120.00Hz", "1200x1920 @ 60.00Hz"),
            hdr = listOf("HDR10", "HDR10+", "HLG"),
            physicalSize = "6.3\"",
        ) +
        screenEntries(
            windowDp = "400x640 dp",
            windowTip = "Current width fits Compact (<600dp): ideal for one-handed outer cover navigation.",
            smallestWidthDp = "400 dp",
            dpi = 480,
            bucket = "XXHDPI",
            scaleFactor = "3.00",
            fontScale = 1.0f,
        ) +
        foldableBaseHardwareEntries(),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 400,
        windowHeightDp = 640,
        windowWidthPx = 1200,
        windowHeightPx = 1920,
        widthSizeClass = "Compact",
        heightSizeClass = "Medium",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun foldableBaseDeviceEntries(): List<SpecEntry> = deviceEntries(
    model = "Pixel 9 Pro Fold",
    api = "36 (ANDROID 16)",
    manufacturer = "Google",
    codename = "comet",
)

private fun foldableBaseHardwareEntries(): List<SpecEntry> = hardwareEntries(
    ramLabel = "16.0 GB total (10.4 GB available)",
    ramBytes = RAM_16_GB_BYTES,
    soc = "Google Tensor G4",
    cores = "8 cores",
    storage = "512.0 GB total (398.5 GB free)",
    vulkan = "Vulkan 1.3.0 (Level 1)",
)

private fun tablet7StoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
): SpecUiState = buildStoreState(
    entries = deviceEntries(
        model = "Lenovo Legion Tab",
        api = "36 (ANDROID 16)",
        manufacturer = "Lenovo",
        codename = "TB320FC",
    ) +
        displayEntries(
            resolution = "1920x1080 px",
            refreshRate = "120.00 Hz",
            modes = listOf("1920x1080 @ 120.00Hz", "1920x1080 @ 60.00Hz"),
            hdr = listOf("HDR10", "HLG"),
            physicalSize = "8.8\"",
        ) +
        screenEntries(
            windowDp = "1097x617 dp",
            windowTip = "Current width fits Expanded (840-1199dp): ideal for side-by-side list-detail panes.",
            smallestWidthDp = "617 dp",
            dpi = 280,
            bucket = "280DPI",
            scaleFactor = "1.75",
            fontScale = 1.0f,
        ) +
        hardwareEntries(
            ramLabel = "12.0 GB total (7.6 GB available)",
            ramBytes = RAM_12_GB_BYTES,
            soc = "Qualcomm Snapdragon 8+ Gen 1",
            cores = "8 cores",
            storage = "256.0 GB total (196.4 GB free)",
            vulkan = "Vulkan 1.3.0 (Level 1)",
        ),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 1097,
        windowHeightDp = 617,
        windowWidthPx = 1920,
        windowHeightPx = 1080,
        widthSizeClass = "Expanded",
        heightSizeClass = "Medium",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun tablet10StoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
): SpecUiState = buildStoreState(
    entries = deviceEntries(model = "Galaxy Tab S9", api = "36 (ANDROID 16)", manufacturer = "Samsung", codename = "gts9") +
        displayEntries(
            resolution = "2560x1440 px",
            refreshRate = "120.00 Hz",
            modes = listOf("2560x1440 @ 120.00Hz", "2560x1440 @ 60.00Hz"),
            hdr = listOf("HDR10", "HDR10+", "HLG"),
            physicalSize = "11.0\"",
        ) +
        screenEntries(
            windowDp = "1280x720 dp",
            windowTip = "Current width fits Large (1200-1599dp): unlocks expanded navigation rail and multi-pane workflows.",
            smallestWidthDp = "720 dp",
            dpi = 320,
            bucket = "XHDPI",
            scaleFactor = "2.00",
            fontScale = 1.25f,
        ) +
        hardwareEntries(
            ramLabel = "12.0 GB total (8.1 GB available)",
            ramBytes = RAM_12_GB_BYTES,
            soc = "Qualcomm Snapdragon 8 Gen 2",
            cores = "8 cores",
            storage = "256.0 GB total (192.0 GB free)",
            vulkan = "Vulkan 1.3.0 (Level 1)",
        ),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 1280,
        windowHeightDp = 720,
        windowWidthPx = 2560,
        windowHeightPx = 1440,
        widthSizeClass = "Large",
        heightSizeClass = "Medium",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 1,
    ),
    themeMode = themeMode,
    category = category,
)

private fun desktopStoreState(
    themeMode: ThemeMode,
    category: SpecCategoryType = SpecCategoryType.ALL,
    layoutMode: SpecLayoutMode = SpecLayoutMode.GRID,
    selectedIds: Set<String> = emptySet(),
): SpecUiState = buildStoreState(
    entries = deviceEntries(model = "Pixel 10 Pro Desktop", api = "37 (ANDROID 17)", manufacturer = "Google", codename = "blazer") +
        displayEntries(
            resolution = "3840x2160 px",
            refreshRate = "120.00 Hz",
            modes = listOf("3840x2160 @ 120.00Hz", "2560x1440 @ 120.00Hz", "1920x1080 @ 60.00Hz"),
            hdr = listOf("HDR10", "HLG"),
            physicalSize = "27.0\"",
        ) +
        screenEntries(
            windowDp = "1920x1080 dp",
            windowTip = "Current width fits Extra-Large (1600dp+): ideal for desktop multi-pane and 2-column grid inspection.",
            smallestWidthDp = "1080 dp",
            dpi = 160,
            bucket = "MDPI",
            scaleFactor = "1.00",
            fontScale = 1.0f,
        ) +
        hardwareEntries(
            ramLabel = "12.0 GB total (7.8 GB available)",
            ramBytes = RAM_12_GB_BYTES,
            soc = "Google Tensor G5",
            cores = "8 cores",
            storage = "256.0 GB total (190.4 GB free)",
            vulkan = "Vulkan 1.4.0 (Level 1)",
        ),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 1920,
        windowHeightDp = 1080,
        windowWidthPx = 1920,
        windowHeightPx = 1080,
        widthSizeClass = "Extra-Large",
        heightSizeClass = "Expanded",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 2,
    ),
    themeMode = themeMode,
    category = category,
    layoutMode = layoutMode,
    selectedIds = selectedIds,
)

private fun tvStoreState(category: SpecCategoryType): SpecUiState = buildStoreState(
    entries = deviceEntries(model = "SHIELD Android TV", api = "34 (ANDROID 14)", manufacturer = "NVIDIA", codename = "mdarcy") +
        displayEntries(
            resolution = "3840x2160 px",
            refreshRate = "60.00 Hz",
            modes = listOf("3840x2160 @ 60.00Hz", "3840x2160 @ 59.94Hz", "3840x2160 @ 23.98Hz", "1920x1080 @ 60.00Hz"),
            hdr = listOf("Dolby Vision", "HDR10"),
            physicalSize = "65.0\"",
        ) +
        screenEntries(
            windowDp = "960x540 dp",
            windowTip = "10-foot Android TV layout at standard 1080p UI scaling (XHDPI).",
            smallestWidthDp = "540 dp",
            dpi = 320,
            bucket = "XHDPI",
            scaleFactor = "2.00",
            fontScale = 1.0f,
        ) +
        hardwareEntries(
            ramLabel = "3.0 GB total (1.4 GB available)",
            ramBytes = RAM_3_GB_BYTES,
            soc = "NVIDIA Tegra X1+",
            cores = "4 cores",
            storage = "16.0 GB total (8.6 GB free)",
            vulkan = "Vulkan 1.3.0 (Level 1)",
        ),
    snapshot = LiveEnvironmentSnapshot(
        windowWidthDp = 960,
        windowHeightDp = 540,
        windowWidthPx = 1920,
        windowHeightPx = 1080,
        widthSizeClass = "Expanded",
        heightSizeClass = "Medium",
        foldablePosture = FoldablePosture.NOT_FOLDABLE,
        displayCount = 1,
    ),
    themeMode = ThemeMode.DARK,
    category = category,
)

private fun deviceEntries(
    model: String,
    api: String,
    manufacturer: String,
    codename: String,
): List<SpecEntry> = listOf(
    SpecEntry(
        id = "device_model",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "Model",
        value = model,
        description = "The end-user-visible product name for the device hardware.",
        apiReference = "android.os.Build.MODEL",
        relatedIds = listOf("device_manufacturer", "device_api_level", "device_device"),
    ),
    SpecEntry(
        id = "device_api_level",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "API Level",
        value = api,
        description = "The Android SDK integer level and platform version name exposed to apps.",
        apiReference = "Build.VERSION.SDK_INT · minSdk / targetSdk",
        relatedIds = listOf("device_model"),
    ),
    SpecEntry(
        id = "device_manufacturer",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "Manufacturer",
        value = manufacturer,
        description = "The hardware manufacturer of the product or device.",
        apiReference = "android.os.Build.MANUFACTURER",
        relatedIds = listOf("device_model", "device_device"),
    ),
    SpecEntry(
        id = "device_device",
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Device general info",
        key = "Device",
        value = codename,
        description = "The industrial design codename assigned by the device maker.",
        apiReference = "android.os.Build.DEVICE",
        relatedIds = listOf("device_model", "device_manufacturer"),
    ),
)

private fun displayEntries(
    resolution: String,
    refreshRate: String,
    modes: List<String>,
    hdr: List<String>,
    physicalSize: String,
): List<SpecEntry> = listOf(
    SpecEntry(
        id = "display_0_resolution_px",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Physical resolution (px)",
        value = resolution,
        description = "Raw physical pixel dimensions of the active display mode.",
        apiReference = "Display.Mode.getPhysicalWidth() / getPhysicalHeight()",
        relatedIds = listOf("display_0_refresh_rate", "screen_window_size_dp"),
    ),
    SpecEntry(
        id = "display_0_refresh_rate",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Refresh rate",
        value = refreshRate,
        description = "Active vertical refresh rate of this display in hertz.",
        apiReference = "Display.getRefreshRate()",
        relatedIds = listOf("display_0_supported_modes", "display_0_resolution_px"),
    ),
    SpecEntry(
        id = "display_0_supported_modes",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Supported display modes",
        value = modes.joinToString(", "),
        description = "All resolution and refresh-rate combinations supported by this display.",
        apiReference = "Display.getSupportedModes()",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = modes,
        relatedIds = listOf("display_0_refresh_rate"),
    ),
    SpecEntry(
        id = "display_0_hdr",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "HDR capabilities",
        value = hdr.joinToString(", "),
        description = "High Dynamic Range standards supported by this display for deeper contrast and vivid highlights.",
        apiReference = "Display.getHdrCapabilities()",
        visualKind = SpecVisualKind.CHIP_LIST,
        chipValues = hdr,
        relatedIds = listOf("display_0_wide_color_gamut"),
    ),
    SpecEntry(
        id = "display_0_wide_color_gamut",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Wide color gamut",
        value = "Yes",
        description = "Indicates whether the display supports wider color spaces such as Display P3 beyond standard sRGB.",
        apiReference = "Display.isWideColorGamut()",
        relatedIds = listOf("display_0_hdr"),
    ),
    SpecEntry(
        id = "display_0_physical_size",
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = "Device display",
        key = "Physical size (in)",
        value = physicalSize,
        description = "Approximate diagonal length of the display panel computed from physical pixels and DPI.",
        apiReference = "sqrt((pxW / xdpi)^2 + (pxH / ydpi)^2)",
        relatedIds = listOf("display_0_resolution_px"),
    ),
)

@Suppress("LongParameterList")
private fun screenEntries(
    windowDp: String,
    windowTip: String,
    smallestWidthDp: String,
    dpi: Int,
    bucket: String,
    scaleFactor: String,
    fontScale: Float,
): List<SpecEntry> = listOf(
    SpecEntry(
        id = "screen_window_size_dp",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Window size (dp)",
        value = windowDp,
        description = "Current dimensions of the app window in density-independent pixels, updating live on resize or fold.",
        apiReference = "WindowMetricsCalculator.computeCurrentWindowMetrics()",
        developerTip = windowTip,
        visualKind = SpecVisualKind.WINDOW_SIZE_CLASS,
        relatedIds = listOf("screen_smallest_width_dp", "screen_density"),
    ),
    SpecEntry(
        id = "screen_smallest_width_dp",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Smallest width",
        value = smallestWidthDp,
        description = "The shortest screen dimension in dp, matched by Android res/values-sw<N>dp qualifiers.",
        apiReference = "Configuration.smallestScreenWidthDp",
        relatedIds = listOf("screen_window_size_dp", "screen_density"),
    ),
    SpecEntry(
        id = "screen_density",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Screen density",
        value = "$dpi dpi ($bucket)",
        description = "Logical pixel density in DPI and corresponding Android resource bucket used to select bitmap assets.",
        apiReference = "DisplayMetrics.densityDpi · res/drawable-${bucket.lowercase()}/",
        developerTip = "1 dp = $scaleFactor px (scale factor ${scaleFactor}x)",
        visualKind = SpecVisualKind.DENSITY_SCALE,
        densityDpi = dpi,
        densityBucket = bucket,
        relatedIds = listOf("screen_window_size_dp", "screen_font_scale"),
    ),
    SpecEntry(
        id = "screen_font_scale",
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = "Device screen",
        key = "Font scale",
        value = fontScale.toString(),
        description = "User accessibility text scaling multiplier applied to scalable pixels (sp) across the UI.",
        apiReference = "Configuration.fontScale · LocalDensity.current.fontScale",
        visualKind = SpecVisualKind.FONT_SCALE,
        fontScale = fontScale,
        relatedIds = listOf("screen_density"),
    ),
)

@Suppress("LongParameterList")
private fun hardwareEntries(
    ramLabel: String,
    ramBytes: Long,
    soc: String,
    cores: String,
    storage: String,
    vulkan: String,
): List<SpecEntry> = listOf(
    SpecEntry(
        id = "hw_total_ram",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Device memory",
        key = "System RAM",
        value = ramLabel,
        description = "Total physical RAM installed in the device and the memory currently available to the OS and apps.",
        apiReference = "ActivityManager.getMemoryInfo() · advertisedMem / totalMem / availMem",
        totalRamBytes = ramBytes,
        relatedIds = listOf("hw_soc_model", "hw_internal_storage"),
    ),
    SpecEntry(
        id = "hw_soc_model",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Processor",
        key = "System on Chip (SoC)",
        value = soc,
        description = "System-on-Chip manufacturer and silicon model powering CPU, GPU, and AI workloads.",
        apiReference = "Build.SOC_MANUFACTURER · Build.SOC_MODEL",
        relatedIds = listOf("hw_cpu_cores", "hw_supported_abis"),
    ),
    SpecEntry(
        id = "hw_cpu_cores",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Processor",
        key = "CPU cores",
        value = cores,
        description = "Number of logical CPU cores available to schedule threads across the processor.",
        apiReference = "Runtime.getRuntime().availableProcessors()",
        relatedIds = listOf("hw_soc_model", "hw_supported_abis"),
    ),
    SpecEntry(
        id = "hw_internal_storage",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Storage",
        key = "Internal storage",
        value = storage,
        description = "Total usable internal flash storage capacity and remaining free space for apps and media.",
        apiReference = "StatFs(Environment.getDataDirectory()).totalBytes / availableBytes",
        relatedIds = listOf("hw_total_ram"),
    ),
    SpecEntry(
        id = "hw_vulkan_version",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Graphics",
        key = "Vulkan API",
        value = vulkan,
        description = "Highest Vulkan low-overhead 3D graphics API version and hardware feature level supported by the GPU.",
        apiReference = "PackageManager.FEATURE_VULKAN_HARDWARE_VERSION / LEVEL",
        relatedIds = listOf("hw_opengl_version", "display_0_hdr"),
    ),
    SpecEntry(
        id = "hw_opengl_version",
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Graphics",
        key = "OpenGL ES",
        value = "OpenGL ES 3.2",
        description = "Supported OpenGL ES version used for hardware-accelerated 2D/3D graphics rendering.",
        apiReference = "ActivityManager.deviceConfigurationInfo.glEsVersion",
        relatedIds = listOf("hw_vulkan_version"),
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
        relatedIds = listOf("hw_soc_model"),
    ),
)
