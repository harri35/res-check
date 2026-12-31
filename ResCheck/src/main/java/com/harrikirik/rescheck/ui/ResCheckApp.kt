@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneExpansionState
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldScope
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.rememberPaneExpansionState
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import androidx.window.core.layout.WindowSizeClass
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.LiveXrSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.navigation.DeviceOverviewRoute
import com.harrikirik.rescheck.navigation.SpecDetailRoute
import com.harrikirik.rescheck.navigation.SpecListRoute
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.DisplayToolsBottomSheet
import com.harrikirik.rescheck.ui.components.ExportOptionsBottomSheet
import com.harrikirik.rescheck.ui.components.KeyboardShortcutHandlers
import com.harrikirik.rescheck.ui.components.OverviewConnectActions
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.components.SpecListCallbacks
import com.harrikirik.rescheck.ui.components.SpecListPane
import com.harrikirik.rescheck.ui.components.ThemeBottomSheet
import com.harrikirik.rescheck.ui.components.horizontalResizePointerIcon
import com.harrikirik.rescheck.ui.components.resCheckShortcuts
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.tools.VisualToolHost
import com.harrikirik.rescheck.ui.xr.XrEnvironmentObserver
import com.harrikirik.rescheck.ui.xr.XrFullSpaceLayout
import com.harrikirik.rescheck.ui.xr.XrSpaceControls
import com.harrikirik.rescheck.ui.xr.isXrSpatialSupported
import com.harrikirik.rescheck.ui.xr.rememberXrSpaceControls
import com.harrikirik.rescheck.util.Util

@Immutable
data class AppHostActions(
    val onExportReport: (ExportFormat, List<SpecEntry>) -> Unit,
    val onPrintReport: (List<SpecEntry>) -> Unit,
    val onOpenNewWindow: () -> Unit,
    val onToggleFullscreen: () -> Unit,
    val onEmailDeveloper: (String, String) -> Unit = { _, _ -> },
    val onShareToSocial: (String, String, String) -> Unit = { _, _, _ -> },
    val onOpenUrl: (String) -> Unit = {},
    val onOpenDisplaySettings: () -> Unit = {},
    val onExportQaDiagnostics: (() -> Unit)? = null,
)

@Composable
fun ResCheckApp(
    viewModel: SpecViewModel,
    hostActions: AppHostActions,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.title_share_with)
    val connectActions = remember(hostActions) {
        OverviewConnectActions(
            onEmailDeveloper = hostActions.onEmailDeveloper,
            onShareToSocial = hostActions.onShareToSocial,
            onOpenUrl = hostActions.onOpenUrl,
        )
    }

    ResCheckContent(
        uiState = uiState,
        onCategorySelected = viewModel::onCategorySelected,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onToggleLayoutMode = viewModel::toggleLayoutMode,
        onSetThemeMode = viewModel::setThemeMode,
        onToggleSelection = viewModel::toggleItemSelection,
        onSelectRangeTo = viewModel::selectRangeTo,
        onClearSelection = viewModel::clearSelection,
        onCopyText = { text -> Util.copyToClipboard(context, text, true) },
        onShareText = { text -> Util.shareText(context, shareTitle, text) },
        onCopyAll = { Util.copyToClipboard(context, viewModel.getFullInfoString(), true) },
        onShareAll = { Util.shareText(context, shareTitle, viewModel.getFullInfoString()) },
        onExport = { format -> hostActions.onExportReport(format, viewModel.getExportEntries()) },
        onPrint = { hostActions.onPrintReport(viewModel.getExportEntries()) },
        onOpenNewWindow = hostActions.onOpenNewWindow,
        onToggleFullscreen = hostActions.onToggleFullscreen,
        onRefresh = { viewModel.refreshInfo(context) },
        onXrSnapshotChanged = { xrSnapshot -> viewModel.updateXrSnapshot(xrSnapshot, context) },
        onOpenDisplaySettings = hostActions.onOpenDisplaySettings,
        onExportQaDiagnostics = hostActions.onExportQaDiagnostics,
        connectActions = connectActions,
        modifier = modifier,
    )
}

@Suppress("LongParameterList", "LongMethod")
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun ResCheckContent(
    uiState: SpecUiState,
    onCategorySelected: (SpecCategoryType) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onToggleLayoutMode: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectRangeTo: (String) -> Unit,
    onClearSelection: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onCopyAll: () -> Unit,
    onShareAll: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onPrint: () -> Unit,
    onOpenNewWindow: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    initialSpecId: String? = null,
    onXrSnapshotChanged: ((LiveXrSnapshot) -> Unit)? = null,
    onOpenDisplaySettings: (() -> Unit)? = null,
    onExportQaDiagnostics: (() -> Unit)? = null,
    connectActions: OverviewConnectActions = OverviewConnectActions(),
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val hasXrSpatialFeature = remember(context, isInspection) {
        !isInspection && isXrSpatialSupported(context)
    }
    var hasNonZeroBounds by remember { mutableStateOf(false) }
    val xrSpaceControls = rememberDeferredXrSpaceControls(
        hasXrSpatialFeature = hasXrSpatialFeature,
        hasNonZeroBounds = hasNonZeroBounds,
        onXrSnapshotChanged = onXrSnapshotChanged,
    )

    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val navSuiteType = resolveNavigationSuiteType(adaptiveInfo)
    val directive = remember(adaptiveInfo) { calculatePaneScaffoldDirective(adaptiveInfo) }
    val isSinglePane = directive.maxHorizontalPartitions <= 1 && !xrSpaceControls.isSpatialUiEnabled
    val isCompactWidth = !adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    val isCompactHeight = !adaptiveInfo.windowSizeClass.isHeightAtLeastBreakpoint(
        WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
    )
    val showPersistentSearch = !isCompactWidth && !isCompactHeight && !adaptiveInfo.windowPosture.isTabletop

    val backStack = if (initialSpecId != null) {
        rememberNavBackStack(SpecListRoute, SpecDetailRoute(initialSpecId))
    } else {
        rememberNavBackStack(SpecListRoute)
    }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchFocusTrigger by remember { mutableIntStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    val scaffoldFocusRequester = remember { FocusRequester() }
    var activeVisualTool by rememberSaveable { mutableStateOf<VisualToolType?>(null) }
    var activeModalSheet by rememberSaveable { mutableStateOf<ResCheckModalSheet?>(null) }
    var converterFocusCounter by rememberSaveable { mutableIntStateOf(0) }

    val listCallbacks = remember(
        onSearchQueryChanged,
        onToggleSelection,
        onSelectRangeTo,
        onClearSelection,
        onCopyText,
        onShareText,
        onCopyAll,
        onShareAll,
        onExport,
        onPrint,
        onToggleLayoutMode,
        onSetThemeMode,
        onOpenNewWindow,
        onToggleFullscreen,
        onRefresh,
        onOpenDisplaySettings,
        xrSpaceControls.onRequestFullSpace,
        isSinglePane,
    ) {
        SpecListCallbacks(
            onSearchQueryChanged = onSearchQueryChanged,
            onSearchActiveChanged = { active ->
                isSearchActive = active
                if (active) {
                    searchFocusTrigger++
                }
            },
            onSpecOpened = { entry -> openSpecDetail(backStack, entry.id, isSinglePane) },
            onOpenOverview = { openDeviceOverview(backStack, isSinglePane) },
            onToggleSelection = onToggleSelection,
            onSelectRangeTo = onSelectRangeTo,
            onClearSelection = onClearSelection,
            onCopyText = onCopyText,
            onShareText = onShareText,
            onCopyAll = onCopyAll,
            onShareAll = onShareAll,
            onExport = onExport,
            onPrint = onPrint,
            onToggleLayoutMode = onToggleLayoutMode,
            onSetThemeMode = onSetThemeMode,
            onOpenNewWindow = onOpenNewWindow,
            onToggleFullscreen = onToggleFullscreen,
            onRefresh = onRefresh,
            onOpenDisplayTools = {
                runCatching { scaffoldFocusRequester.saveFocusedChild() }
                activeModalSheet = ResCheckModalSheet.DISPLAY_TOOLS
            },
            onOpenVisualTool = { tool ->
                runCatching { scaffoldFocusRequester.saveFocusedChild() }
                activeVisualTool = tool
            },
            onOpenDpPxConverter = {
                val nextToken = ++converterFocusCounter
                openSpecDetail(backStack, SPEC_ID_SCREEN_DENSITY, isSinglePane, focusConverterToken = nextToken)
            },
            onOpenExportSheet = { activeModalSheet = ResCheckModalSheet.EXPORT },
            onOpenThemeSheet = { activeModalSheet = ResCheckModalSheet.THEME },
            onOpenDisplaySettings = onOpenDisplaySettings,
            onRequestFullSpace = xrSpaceControls.onRequestFullSpace,
        )
    }

    val shortcutHandlers = remember(uiState, listCallbacks, backStack, isSinglePane) {
        KeyboardShortcutHandlers(
            onFocusSearch = {
                if (isSinglePane) {
                    popToSpecList(backStack)
                }
                isSearchActive = true
                searchFocusTrigger++
            },
            onCopySelected = {
                val text = resolveCopySelectionText(uiState, backStack)
                if (text.isNotEmpty()) {
                    onCopyText(text)
                    true
                } else {
                    false
                }
            },
            onCopyAll = onCopyAll,
            onToggleLayout = onToggleLayoutMode,
            onExport = { onExport(ExportFormat.MARKDOWN) },
            onPrint = onPrint,
            onNewWindow = onOpenNewWindow,
            onRefresh = onRefresh,
            onOpenDisplayTools = {
                runCatching { scaffoldFocusRequester.saveFocusedChild() }
                activeModalSheet = ResCheckModalSheet.DISPLAY_TOOLS
            },
            onEscape = {
                handleEscapeShortcut(
                    uiState = uiState,
                    isSearchActive = isSearchActive,
                    backStack = backStack,
                    onClearSelection = onClearSelection,
                    onCloseSearch = {
                        onSearchQueryChanged("")
                        isSearchActive = false
                    },
                )
            },
        )
    }

    val activeDetailRoute = backStack.lastOrNull() as? SpecDetailRoute
    val selectedSpecId = activeDetailRoute?.specId
    val activeFocusConverterToken = activeDetailRoute?.focusConverterToken ?: 0
    val isOverviewActive = selectedSpecId == null
    val selectedSpec = remember(uiState.allEntries, selectedSpecId) {
        uiState.allEntries.firstOrNull { it.id == selectedSpecId }
    }

    val currentTool = activeVisualTool
    if (xrSpaceControls.isSpatialUiEnabled) {
        if (currentTool != null) {
            VisualToolHost(
                tool = currentTool,
                wasAppFullscreen = uiState.isFullscreen,
                onClose = { activeVisualTool = null },
                modifier = modifier,
            )
            return
        }
        XrFullSpaceLayout(
            uiState = uiState,
            selectedSpec = selectedSpec,
            focusConverterToken = activeFocusConverterToken,
            isOverviewActive = isOverviewActive,
            isSearchActive = isSearchActive,
            searchFocusTrigger = searchFocusTrigger,
            searchFocusRequester = searchFocusRequester,
            listCallbacks = listCallbacks,
            shortcutHandlers = shortcutHandlers,
            connectActions = connectActions,
            onCategorySelected = onCategorySelected,
            onSelectRelated = { relatedId -> openSpecDetail(backStack, relatedId, isSinglePane = false) },
            onBack = { popBackStackSafely(backStack) },
            onRequestHomeSpace = xrSpaceControls.onRequestHomeSpace,
        )
        ResCheckModalSheetHost(
            activeSheet = activeModalSheet,
            themeMode = uiState.themeMode,
            onSelectTool = { tool -> activeVisualTool = tool },
            onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
            onExport = onExport,
            onPrint = onPrint,
            onExportQaDiagnostics = onExportQaDiagnostics,
            onSelectTheme = onSetThemeMode,
            onDismiss = { activeModalSheet = null },
        )
        return
    }

    RestoreScaffoldFocusOnToolClose(
        isToolOpen = currentTool != null,
        scaffoldFocusRequester = scaffoldFocusRequester,
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = currentTool == null }
                .semantics { if (currentTool != null) hideFromAccessibility() },
        ) {
            AdaptiveNavigationScaffoldHost(
                uiState = uiState,
                adaptiveInfo = adaptiveInfo,
                navSuiteType = navSuiteType,
                directive = directive,
                backStack = backStack,
                selectedSpec = selectedSpec,
                selectedSpecId = selectedSpecId,
                isOverviewActive = isOverviewActive,
                isSinglePane = isSinglePane,
                isCompactWidth = isCompactWidth,
                showPersistentSearch = showPersistentSearch,
                isSearchActive = isSearchActive,
                searchFocusTrigger = searchFocusTrigger,
                searchFocusRequester = searchFocusRequester,
                scaffoldFocusRequester = scaffoldFocusRequester,
                listCallbacks = listCallbacks,
                shortcutHandlers = shortcutHandlers,
                connectActions = connectActions,
                hasNonZeroBounds = hasNonZeroBounds,
                onNonZeroBoundsObserved = { hasNonZeroBounds = true },
                onCategorySelected = onCategorySelected,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (currentTool != null) {
            VisualToolHost(
                tool = currentTool,
                wasAppFullscreen = uiState.isFullscreen,
                onClose = { activeVisualTool = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    ResCheckModalSheetHost(
        activeSheet = activeModalSheet,
        themeMode = uiState.themeMode,
        onSelectTool = { tool -> activeVisualTool = tool },
        onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
        onExport = onExport,
        onPrint = onPrint,
        onExportQaDiagnostics = onExportQaDiagnostics,
        onSelectTheme = onSetThemeMode,
        onDismiss = { activeModalSheet = null },
    )
}

private enum class ResCheckModalSheet {
    DISPLAY_TOOLS,
    EXPORT,
    THEME,
}

@Suppress("LongParameterList")
@Composable
private fun ResCheckModalSheetHost(
    activeSheet: ResCheckModalSheet?,
    themeMode: ThemeMode,
    onSelectTool: (VisualToolType) -> Unit,
    onOpenDpPxConverter: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onPrint: () -> Unit,
    onExportQaDiagnostics: (() -> Unit)?,
    onSelectTheme: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    when (activeSheet) {
        ResCheckModalSheet.DISPLAY_TOOLS -> DisplayToolsBottomSheet(
            onSelectTool = onSelectTool,
            onOpenDpPxConverter = onOpenDpPxConverter,
            onDismiss = onDismiss,
        )
        ResCheckModalSheet.EXPORT -> ExportOptionsBottomSheet(
            onExport = onExport,
            onPrint = onPrint,
            onExportQaDiagnostics = onExportQaDiagnostics,
            onDismiss = onDismiss,
        )
        ResCheckModalSheet.THEME -> ThemeBottomSheet(
            currentMode = themeMode,
            onSelectTheme = onSelectTheme,
            onDismiss = onDismiss,
        )
        null -> Unit
    }
}

@Composable
private fun RestoreScaffoldFocusOnToolClose(
    isToolOpen: Boolean,
    scaffoldFocusRequester: FocusRequester,
) {
    val isInspection = LocalInspectionMode.current
    var wasToolOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isToolOpen, isInspection) {
        if (!isInspection && wasToolOpen && !isToolOpen) {
            withFrameNanos { }
            val restored = runCatching { scaffoldFocusRequester.restoreFocusedChild() }.getOrDefault(false)
            if (!restored) {
                runCatching { scaffoldFocusRequester.requestFocus() }
            }
        }
        wasToolOpen = isToolOpen
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AdaptiveNavigationScaffoldHost(
    uiState: SpecUiState,
    adaptiveInfo: WindowAdaptiveInfo,
    navSuiteType: NavigationSuiteType,
    directive: PaneScaffoldDirective,
    backStack: NavBackStack<NavKey>,
    selectedSpec: SpecEntry?,
    selectedSpecId: String?,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    scaffoldFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    shortcutHandlers: KeyboardShortcutHandlers,
    connectActions: OverviewConnectActions,
    hasNonZeroBounds: Boolean,
    onNonZeroBoundsObserved: () -> Unit,
    onCategorySelected: (SpecCategoryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .resCheckShortcuts(shortcutHandlers)
            .focusRequester(scaffoldFocusRequester)
            .focusable(),
    ) {
        if (maxWidth <= 0.dp || maxHeight <= 0.dp) return@BoxWithConstraints
        if (!hasNonZeroBounds) {
            SideEffect { onNonZeroBoundsObserved() }
        }
        val barInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
        val layoutDirection = LocalLayoutDirection.current
        val usableWidth = maxWidth - barInsets.calculateStartPadding(layoutDirection) - barInsets.calculateEndPadding(layoutDirection)
        val usableHeight = maxHeight - barInsets.calculateTopPadding() - barInsets.calculateBottomPadding()
        val safeNavSuiteType = resolveSafeNavigationSuiteType(navSuiteType, usableWidth, usableHeight)

        NavigationSuiteScaffold(
            modifier = Modifier.fillMaxSize(),
            navigationSuiteType = safeNavSuiteType,
            navigationItems = {
                SpecCategoryType.entries.forEach { category ->
                    val label = stringResource(category.labelRes)
                    NavigationSuiteItem(
                        selected = uiState.selectedCategory == category,
                        onClick = {
                            onCategorySelected(category)
                            if (isSinglePane) {
                                popToSpecList(backStack)
                            }
                        },
                        icon = { Icon(imageVector = iconForCategory(category), contentDescription = label) },
                        label = { Text(label) },
                        navigationSuiteType = safeNavSuiteType,
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            },
        ) {
            AdaptiveNavPaneContent(
                uiState = uiState,
                isTabletop = adaptiveInfo.windowPosture.isTabletop,
                directive = directive,
                backStack = backStack,
                selectedSpec = selectedSpec,
                selectedSpecId = selectedSpecId,
                isOverviewActive = isOverviewActive,
                isSinglePane = isSinglePane,
                isCompactWidth = isCompactWidth,
                showPersistentSearch = showPersistentSearch,
                isSearchActive = isSearchActive,
                searchFocusTrigger = searchFocusTrigger,
                searchFocusRequester = searchFocusRequester,
                listCallbacks = listCallbacks,
                connectActions = connectActions,
            )
        }
    }
}

@Composable
private fun rememberDeferredXrSpaceControls(
    hasXrSpatialFeature: Boolean,
    hasNonZeroBounds: Boolean,
    onXrSnapshotChanged: ((LiveXrSnapshot) -> Unit)?,
): XrSpaceControls {
    var isXrSessionReady by remember { mutableStateOf(false) }
    LaunchedEffect(hasXrSpatialFeature, hasNonZeroBounds) {
        if (hasXrSpatialFeature && hasNonZeroBounds && !isXrSessionReady) {
            withFrameNanos { }
            isXrSessionReady = true
        }
    }
    if (hasXrSpatialFeature && isXrSessionReady && onXrSnapshotChanged != null) {
        XrEnvironmentObserver(onXrSnapshotChanged = onXrSnapshotChanged)
    }
    return rememberXrSpaceControls(
        hasXrSpatialFeature = hasXrSpatialFeature,
        isSessionReady = isXrSessionReady,
    )
}

@Suppress("LongParameterList")
@Composable
private fun AdaptiveNavPaneContent(
    uiState: SpecUiState,
    isTabletop: Boolean,
    directive: PaneScaffoldDirective,
    backStack: NavBackStack<NavKey>,
    selectedSpec: SpecEntry?,
    selectedSpecId: String?,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
) {
    if (isTabletop) {
        val focusToken = (backStack.lastOrNull() as? SpecDetailRoute)?.focusConverterToken ?: 0
        TabletopPostureLayout(
            uiState = uiState,
            selectedSpec = selectedSpec,
            focusConverterToken = focusToken,
            isOverviewActive = isOverviewActive,
            isCompactWidth = isCompactWidth,
            isSearchActive = isSearchActive,
            searchFocusTrigger = searchFocusTrigger,
            searchFocusRequester = searchFocusRequester,
            listCallbacks = listCallbacks,
            connectActions = connectActions,
            onSelectRelated = { relatedId -> openSpecDetail(backStack, relatedId, isSinglePane = false) },
            onBack = { popBackStackSafely(backStack) },
        )
    } else {
        AdaptiveListDetailNavHost(
            uiState = uiState,
            backStack = backStack,
            selectedSpecId = selectedSpecId,
            isOverviewActive = isOverviewActive,
            isSinglePane = isSinglePane,
            isCompactWidth = isCompactWidth,
            showPersistentSearch = showPersistentSearch,
            isSearchActive = isSearchActive,
            searchFocusTrigger = searchFocusTrigger,
            searchFocusRequester = searchFocusRequester,
            directive = directive,
            listCallbacks = listCallbacks,
            connectActions = connectActions,
        )
    }
}

@Suppress("LongParameterList", "LongMethod")
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AdaptiveListDetailNavHost(
    uiState: SpecUiState,
    backStack: NavBackStack<NavKey>,
    selectedSpecId: String?,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    directive: PaneScaffoldDirective,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
) {
    val paneExpansionState = rememberPaneExpansionState()
    val dragInteractionSource = remember { MutableInteractionSource() }
    val resizeDescription = stringResource(R.string.cd_resize_panes)
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(
        backNavigationBehavior = BackNavigationBehavior.PopUntilScaffoldValueChange,
        directive = directive,
        paneExpansionDragHandle = { state ->
            ResizablePaneDragHandle(state, dragInteractionSource, resizeDescription)
        },
        paneExpansionState = paneExpansionState,
    )
    val fastPaneAnimation = remember {
        ListDetailSceneStrategy.paneAnimation(
            enterTransition = fadeIn(tween(PANE_ENTER_FADE_MS)),
            exitTransition = fadeOut(tween(PANE_EXIT_FADE_MS)),
        )
    }

    NavDisplay(
        backStack = backStack,
        onBack = { popBackStackSafely(backStack) },
        sceneStrategies = listOf(listDetailStrategy),
        transitionSpec = {
            fadeIn(tween(ENTER_FADE_MS)) +
                slideInHorizontally(tween(ENTER_SLIDE_MS)) { it / SLIDE_OFFSET_DIVISOR } togetherWith
                fadeOut(tween(EXIT_FADE_MS))
        },
        popTransitionSpec = {
            fadeIn(tween(POP_ENTER_FADE_MS)) togetherWith
                fadeOut(tween(POP_EXIT_FADE_MS)) +
                slideOutHorizontally(tween(POP_EXIT_SLIDE_MS)) { it / SLIDE_OFFSET_DIVISOR }
        },
        predictivePopTransitionSpec = { swipeEdge ->
            val direction = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1
            fadeIn(tween(POP_ENTER_FADE_MS)) togetherWith
                fadeOut(tween(POP_EXIT_FADE_MS)) +
                slideOutHorizontally(tween(POP_EXIT_SLIDE_MS)) { direction * (it / SLIDE_OFFSET_DIVISOR) }
        },
        entryProvider = entryProvider {
            entry<SpecListRoute>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = { OverviewPlaceholder(uiState, listCallbacks, connectActions) },
                ) + fastPaneAnimation,
            ) {
                SpecListPane(
                    uiState = uiState,
                    selectedSpecId = selectedSpecId,
                    isOverviewActive = isOverviewActive,
                    isSinglePane = isSinglePane,
                    isCompactWidth = isCompactWidth,
                    showPersistentSearch = showPersistentSearch,
                    isSearchActive = isSearchActive,
                    searchFocusTrigger = searchFocusTrigger,
                    searchFocusRequester = searchFocusRequester,
                    callbacks = listCallbacks,
                )
            }

            entry<SpecDetailRoute>(
                clazzContentKey = { "spec_detail_${it.specId}" },
                metadata = ListDetailSceneStrategy.detailPane() + fastPaneAnimation,
            ) { route ->
                SpecDetailRouteContent(
                    specId = route.specId,
                    focusConverterToken = route.focusConverterToken,
                    uiState = uiState,
                    isSinglePane = isSinglePane,
                    backStack = backStack,
                    listCallbacks = listCallbacks,
                    connectActions = connectActions,
                )
            }

            entry<DeviceOverviewRoute>(
                metadata = ListDetailSceneStrategy.detailPane() + fastPaneAnimation,
            ) {
                DeviceOverviewPane(
                    entries = uiState.allEntries,
                    snapshot = uiState.environmentSnapshot,
                    showBackButton = isSinglePane,
                    onBack = { popBackStackSafely(backStack) },
                    onCopyAll = listCallbacks.onCopyAll,
                    onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
                    onPrint = listCallbacks.onPrint,
                    onOpenNewWindow = listCallbacks.onOpenNewWindow,
                    onOpenVisualTool = listCallbacks.onOpenVisualTool,
                    onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
                    connectActions = connectActions,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun ThreePaneScaffoldScope.ResizablePaneDragHandle(
    state: PaneExpansionState,
    dragInteractionSource: MutableInteractionSource,
    resizeDescription: String,
) {
    VerticalDragHandle(
        modifier = Modifier
            .paneExpansionDraggable(
                state = state,
                minTouchTargetSize = MIN_DRAG_TOUCH_DP,
                interactionSource = dragInteractionSource,
                semanticsProperties = {
                    contentDescription = resizeDescription
                },
            )
            .pointerHoverIcon(horizontalResizePointerIcon()),
        interactionSource = dragInteractionSource,
    )
}

@Suppress("LongParameterList")
@Composable
private fun SpecDetailRouteContent(
    specId: String,
    focusConverterToken: Int,
    uiState: SpecUiState,
    isSinglePane: Boolean,
    backStack: NavBackStack<NavKey>,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
) {
    val entry = uiState.allEntries.firstOrNull { it.id == specId }
    if (entry != null) {
        val related = remember(entry, uiState.allEntries) {
            entry.relatedIds.mapNotNull { relId ->
                uiState.allEntries.firstOrNull { it.id == relId }
            }
        }
        SpecDetailPane(
            entry = entry,
            relatedEntries = related,
            snapshot = uiState.environmentSnapshot,
            showBackButton = isSinglePane,
            onBack = { popBackStackSafely(backStack) },
            onCopyText = listCallbacks.onCopyText,
            onShareText = listCallbacks.onShareText,
            onSelectRelated = { relatedId ->
                openSpecDetail(backStack, relatedId, isSinglePane)
            },
            onOpenVisualTool = listCallbacks.onOpenVisualTool,
            onOpenDisplaySettings = listCallbacks.onOpenDisplaySettings,
            focusConverterToken = focusConverterToken,
        )
    } else {
        OverviewPlaceholder(uiState, listCallbacks, connectActions)
    }
}

@Composable
private fun OverviewPlaceholder(
    uiState: SpecUiState,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
) {
    DeviceOverviewPane(
        entries = uiState.allEntries,
        snapshot = uiState.environmentSnapshot,
        onCopyAll = listCallbacks.onCopyAll,
        onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
        onPrint = listCallbacks.onPrint,
        onOpenNewWindow = listCallbacks.onOpenNewWindow,
        onOpenVisualTool = listCallbacks.onOpenVisualTool,
        onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
        connectActions = connectActions,
    )
}

@Suppress("LongParameterList")
@Composable
private fun TabletopPostureLayout(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    focusConverterToken: Int,
    isOverviewActive: Boolean,
    isCompactWidth: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = selectedSpec != null) {
        onBack()
    }
    Column(modifier = Modifier.fillMaxSize()) {
        TabletopTopPane(
            uiState = uiState,
            selectedSpec = selectedSpec,
            focusConverterToken = focusConverterToken,
            listCallbacks = listCallbacks,
            connectActions = connectActions,
            onSelectRelated = onSelectRelated,
            onBack = onBack,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .consumeWindowInsets(WindowInsets.navigationBars),
        )
        HorizontalDivider()
        SpecListPane(
            uiState = uiState,
            selectedSpecId = selectedSpec?.id,
            isOverviewActive = isOverviewActive,
            isSinglePane = false,
            isCompactWidth = isCompactWidth,
            showPersistentSearch = false,
            isSearchActive = isSearchActive,
            searchFocusTrigger = searchFocusTrigger,
            searchFocusRequester = searchFocusRequester,
            callbacks = listCallbacks,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .consumeWindowInsets(WindowInsets.statusBars),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun TabletopTopPane(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    focusConverterToken: Int,
    listCallbacks: SpecListCallbacks,
    connectActions: OverviewConnectActions,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selectedSpec != null) {
        val related = remember(selectedSpec, uiState.allEntries) {
            selectedSpec.relatedIds.mapNotNull { relId ->
                uiState.allEntries.firstOrNull { it.id == relId }
            }
        }
        SpecDetailPane(
            entry = selectedSpec,
            relatedEntries = related,
            snapshot = uiState.environmentSnapshot,
            showBackButton = false,
            onBack = onBack,
            onCopyText = listCallbacks.onCopyText,
            onShareText = listCallbacks.onShareText,
            onSelectRelated = onSelectRelated,
            onOpenVisualTool = listCallbacks.onOpenVisualTool,
            onOpenDisplaySettings = listCallbacks.onOpenDisplaySettings,
            focusConverterToken = focusConverterToken,
            modifier = modifier,
        )
    } else {
        DeviceOverviewPane(
            entries = uiState.allEntries,
            snapshot = uiState.environmentSnapshot,
            onCopyAll = listCallbacks.onCopyAll,
            onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
            onPrint = listCallbacks.onPrint,
            onOpenNewWindow = listCallbacks.onOpenNewWindow,
            onOpenVisualTool = listCallbacks.onOpenVisualTool,
            onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
            connectActions = connectActions,
            modifier = modifier,
        )
    }
}

private fun resolveCopySelectionText(
    uiState: SpecUiState,
    backStack: NavBackStack<NavKey>,
): String {
    if (uiState.selectedIds.isNotEmpty()) {
        return uiState.allEntries
            .filter { it.id in uiState.selectedIds }
            .joinToString("\n") { it.toPrintablePair() }
    }
    val activeId = (backStack.lastOrNull() as? SpecDetailRoute)?.specId ?: return ""
    return uiState.allEntries.firstOrNull { it.id == activeId }?.toPrintablePair().orEmpty()
}

private fun handleEscapeShortcut(
    uiState: SpecUiState,
    isSearchActive: Boolean,
    backStack: NavBackStack<NavKey>,
    onClearSelection: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    when {
        uiState.selectedIds.isNotEmpty() -> onClearSelection()
        uiState.searchQuery.isNotEmpty() || isSearchActive -> onCloseSearch()
        else -> popBackStackSafely(backStack)
    }
}

private fun popBackStackSafely(backStack: NavBackStack<NavKey>) {
    if (backStack.size > 1) {
        backStack.removeLastOrNull()
    }
}

private fun popToSpecList(backStack: NavBackStack<NavKey>) {
    while (backStack.size > 1) {
        backStack.removeLastOrNull()
    }
}

private fun openSpecDetail(
    backStack: NavBackStack<NavKey>,
    specId: String,
    isSinglePane: Boolean,
    focusConverterToken: Int = 0,
) {
    val target = SpecDetailRoute(specId, focusConverterToken)
    val top = backStack.lastOrNull()
    val replaceExisting = (!isSinglePane && (top is SpecDetailRoute || top is DeviceOverviewRoute)) ||
        (top is SpecDetailRoute && top.specId == specId)
    if (replaceExisting) {
        backStack[backStack.lastIndex] = target
    } else if (top != target) {
        backStack.add(target)
    }
}

private fun openDeviceOverview(
    backStack: NavBackStack<NavKey>,
    isSinglePane: Boolean,
) {
    if (!isSinglePane) {
        popToSpecList(backStack)
        return
    }
    val top = backStack.lastOrNull()
    if (top is SpecDetailRoute) {
        backStack[backStack.lastIndex] = DeviceOverviewRoute
    } else if (top != DeviceOverviewRoute) {
        backStack.add(DeviceOverviewRoute)
    }
}

private fun resolveNavigationSuiteType(adaptiveInfo: WindowAdaptiveInfo): NavigationSuiteType {
    val sizeClass = adaptiveInfo.windowSizeClass
    val isLargeWidth = sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND)
    val isExpandedWidth = sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val isCompactHeight = !sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    val isTabletop = adaptiveInfo.windowPosture.isTabletop
    return when {
        isLargeWidth && !isTabletop && !isCompactHeight -> NavigationSuiteType.WideNavigationRailExpanded
        isExpandedWidth && isCompactHeight && !isTabletop -> NavigationSuiteType.WideNavigationRailCollapsed
        else -> NavigationSuiteScaffoldDefaults.navigationSuiteType(adaptiveInfo)
    }
}

internal fun resolveSafeNavigationSuiteType(
    preferred: NavigationSuiteType,
    usableWidth: Dp,
    usableHeight: Dp,
): NavigationSuiteType {
    val isWideRail = preferred == NavigationSuiteType.WideNavigationRailExpanded ||
        preferred == NavigationSuiteType.WideNavigationRailCollapsed
    val isShortBar = preferred == NavigationSuiteType.ShortNavigationBarCompact ||
        preferred == NavigationSuiteType.ShortNavigationBarMedium ||
        preferred == NavigationSuiteType.NavigationBar
    return when {
        usableWidth <= 0.dp || usableHeight <= 0.dp -> NavigationSuiteType.None
        isWideRail && (usableWidth < MIN_WIDE_RAIL_WIDTH || usableHeight < MIN_WIDE_RAIL_HEIGHT) -> NavigationSuiteType.None
        isShortBar && usableHeight < MIN_NAV_BAR_HEIGHT -> NavigationSuiteType.None
        else -> preferred
    }
}

internal fun iconForCategory(category: SpecCategoryType): ImageVector = when (category) {
    SpecCategoryType.ALL -> ResCheckIcons.Apps
    SpecCategoryType.DEVICE -> ResCheckIcons.Smartphone
    SpecCategoryType.DISPLAY -> ResCheckIcons.Monitor
    SpecCategoryType.SCREEN -> ResCheckIcons.AspectRatio
    SpecCategoryType.HARDWARE -> ResCheckIcons.Memory
}

private const val SPEC_ID_SCREEN_DENSITY = "screen_density"
private val MIN_DRAG_TOUCH_DP = 48.dp
private val MIN_WIDE_RAIL_WIDTH = 96.dp
private val MIN_WIDE_RAIL_HEIGHT = 140.dp
private val MIN_NAV_BAR_HEIGHT = 120.dp
private const val ENTER_FADE_MS = 180
private const val ENTER_SLIDE_MS = 200
private const val EXIT_FADE_MS = 120
private const val POP_ENTER_FADE_MS = 150
private const val POP_EXIT_FADE_MS = 140
private const val POP_EXIT_SLIDE_MS = 160
private const val PANE_ENTER_FADE_MS = 160
private const val PANE_EXIT_FADE_MS = 120
private const val SLIDE_OFFSET_DIVISOR = 10
