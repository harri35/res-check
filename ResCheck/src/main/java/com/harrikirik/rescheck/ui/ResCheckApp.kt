@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneExpansionState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.navigation.SpecDetailRoute
import com.harrikirik.rescheck.navigation.SpecListRoute
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.KeyboardShortcutHandlers
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.components.SpecListCallbacks
import com.harrikirik.rescheck.ui.components.SpecListPane
import com.harrikirik.rescheck.ui.components.horizontalResizePointerIcon
import com.harrikirik.rescheck.ui.components.resCheckShortcuts
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.Util

@Immutable
data class AppHostActions(
    val onExportReport: (ExportFormat, List<SpecEntry>) -> Unit,
    val onPrintReport: (List<SpecEntry>) -> Unit,
    val onOpenNewWindow: () -> Unit,
    val onToggleFullscreen: () -> Unit,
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
) {
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val navSuiteType = resolveNavigationSuiteType(adaptiveInfo)
    val directive = remember(adaptiveInfo) { calculatePaneScaffoldDirective(adaptiveInfo) }
    val isSinglePane = directive.maxHorizontalPartitions <= 1
    val isCompactWidth = !adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    val isCompactHeight = !adaptiveInfo.windowSizeClass.isHeightAtLeastBreakpoint(
        WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
    )
    val showPersistentSearch = !isCompactWidth && !isCompactHeight && !adaptiveInfo.windowPosture.isTabletop

    val backStack = rememberNavBackStack(SpecListRoute)
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchFocusTrigger by remember { mutableIntStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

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
        )
    }

    val shortcutHandlers = remember(uiState, listCallbacks, backStack) {
        KeyboardShortcutHandlers(
            onFocusSearch = {
                isSearchActive = true
                searchFocusTrigger++
            },
            onCopySelected = {
                val text = resolveCopySelectionText(uiState, backStack)
                if (text.isNotEmpty()) {
                    onCopyText(text)
                }
            },
            onCopyAll = onCopyAll,
            onToggleLayout = onToggleLayoutMode,
            onExport = { onExport(ExportFormat.MARKDOWN) },
            onPrint = onPrint,
            onNewWindow = onOpenNewWindow,
            onRefresh = onRefresh,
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

    NavigationSuiteScaffold(
        modifier = modifier
            .fillMaxSize()
            .resCheckShortcuts(shortcutHandlers),
        navigationSuiteType = navSuiteType,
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
                    navigationSuiteType = navSuiteType,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                )
            }
        },
    ) {
        val selectedSpecId = (backStack.lastOrNull() as? SpecDetailRoute)?.specId
        val selectedSpec = remember(uiState.allEntries, selectedSpecId) {
            uiState.allEntries.firstOrNull { it.id == selectedSpecId }
        }

        if (adaptiveInfo.windowPosture.isTabletop) {
            TabletopPostureLayout(
                uiState = uiState,
                selectedSpec = selectedSpec,
                isCompactWidth = isCompactWidth,
                isSearchActive = isSearchActive,
                searchFocusRequester = searchFocusRequester,
                listCallbacks = listCallbacks,
                onSelectRelated = { relatedId -> openSpecDetail(backStack, relatedId, isSinglePane = false) },
                onBack = { popBackStackSafely(backStack) },
            )
        } else {
            AdaptiveListDetailNavHost(
                uiState = uiState,
                backStack = backStack,
                selectedSpecId = selectedSpecId,
                isSinglePane = isSinglePane,
                isCompactWidth = isCompactWidth,
                showPersistentSearch = showPersistentSearch,
                isSearchActive = isSearchActive,
                searchFocusRequester = searchFocusRequester,
                directive = directive,
                listCallbacks = listCallbacks,
            )
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AdaptiveListDetailNavHost(
    uiState: SpecUiState,
    backStack: NavBackStack<NavKey>,
    selectedSpecId: String?,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    isSearchActive: Boolean,
    searchFocusRequester: FocusRequester,
    directive: androidx.compose.material3.adaptive.layout.PaneScaffoldDirective,
    listCallbacks: SpecListCallbacks,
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

    NavDisplay(
        backStack = backStack,
        onBack = { popBackStackSafely(backStack) },
        sceneStrategies = listOf(listDetailStrategy),
        entryProvider = entryProvider {
            entry<SpecListRoute>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = { OverviewPlaceholder(uiState, listCallbacks) },
                ),
            ) {
                SpecListPane(
                    uiState = uiState,
                    selectedSpecId = selectedSpecId,
                    isSinglePane = isSinglePane,
                    isCompactWidth = isCompactWidth,
                    showPersistentSearch = showPersistentSearch,
                    isSearchActive = isSearchActive,
                    searchFocusRequester = searchFocusRequester,
                    callbacks = listCallbacks,
                )
            }

            entry<SpecDetailRoute>(
                metadata = ListDetailSceneStrategy.detailPane(),
            ) { route ->
                SpecDetailRouteContent(
                    specId = route.specId,
                    uiState = uiState,
                    isSinglePane = isSinglePane,
                    backStack = backStack,
                    listCallbacks = listCallbacks,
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

@Composable
private fun SpecDetailRouteContent(
    specId: String,
    uiState: SpecUiState,
    isSinglePane: Boolean,
    backStack: NavBackStack<NavKey>,
    listCallbacks: SpecListCallbacks,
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
        )
    } else {
        OverviewPlaceholder(uiState, listCallbacks)
    }
}

@Composable
private fun OverviewPlaceholder(
    uiState: SpecUiState,
    listCallbacks: SpecListCallbacks,
) {
    DeviceOverviewPane(
        entries = uiState.allEntries,
        snapshot = uiState.environmentSnapshot,
        onCopyAll = listCallbacks.onCopyAll,
        onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
        onPrint = listCallbacks.onPrint,
        onOpenNewWindow = listCallbacks.onOpenNewWindow,
    )
}

@Suppress("LongParameterList")
@Composable
private fun TabletopPostureLayout(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    isCompactWidth: Boolean,
    isSearchActive: Boolean,
    searchFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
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
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            DeviceOverviewPane(
                entries = uiState.allEntries,
                snapshot = uiState.environmentSnapshot,
                onCopyAll = listCallbacks.onCopyAll,
                onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
                onPrint = listCallbacks.onPrint,
                onOpenNewWindow = listCallbacks.onOpenNewWindow,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
        HorizontalDivider()
        SpecListPane(
            uiState = uiState,
            selectedSpecId = selectedSpec?.id,
            isSinglePane = false,
            isCompactWidth = isCompactWidth,
            showPersistentSearch = false,
            isSearchActive = isSearchActive,
            searchFocusRequester = searchFocusRequester,
            callbacks = listCallbacks,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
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
) {
    val target = SpecDetailRoute(specId)
    if (!isSinglePane && backStack.lastOrNull() is SpecDetailRoute) {
        backStack[backStack.lastIndex] = target
    } else if (backStack.lastOrNull() != target) {
        backStack.add(target)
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

private fun iconForCategory(category: SpecCategoryType): ImageVector = when (category) {
    SpecCategoryType.ALL -> ResCheckIcons.Apps
    SpecCategoryType.DEVICE -> ResCheckIcons.Smartphone
    SpecCategoryType.DISPLAY -> ResCheckIcons.Monitor
    SpecCategoryType.SCREEN -> ResCheckIcons.AspectRatio
    SpecCategoryType.HARDWARE -> ResCheckIcons.Memory
}

private val MIN_DRAG_TOUCH_DP = 48.dp
