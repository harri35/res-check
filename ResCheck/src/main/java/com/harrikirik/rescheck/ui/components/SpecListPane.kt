@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecLayoutMode
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.SpecValueTextStyle

@Immutable
data class SpecListCallbacks(
    val onSearchQueryChanged: (String) -> Unit,
    val onSearchActiveChanged: (Boolean) -> Unit,
    val onSpecOpened: (SpecEntry) -> Unit,
    val onOpenOverview: () -> Unit,
    val onToggleSelection: (String) -> Unit,
    val onSelectRangeTo: (String) -> Unit,
    val onClearSelection: () -> Unit,
    val onCopyText: (String) -> Unit,
    val onShareText: (String) -> Unit,
    val onCopyAll: () -> Unit,
    val onShareAll: () -> Unit,
    val onExport: (ExportFormat) -> Unit,
    val onPrint: () -> Unit,
    val onToggleLayoutMode: () -> Unit,
    val onSetThemeMode: (ThemeMode) -> Unit,
    val onOpenNewWindow: () -> Unit,
    val onToggleFullscreen: () -> Unit,
    val onRefresh: () -> Unit,
    val onRequestFullSpace: (() -> Unit)? = null,
)

@Immutable
private sealed interface ListRow {
    @Immutable
    data class Header(val title: String) : ListRow

    @Immutable
    data class Spec(val entry: SpecEntry) : ListRow
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpecListPane(
    uiState: SpecUiState,
    selectedSpecId: String?,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    callbacks: SpecListCallbacks,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = if (isCompactWidth) {
        TopAppBarDefaults.enterAlwaysScrollBehavior()
    } else {
        TopAppBarDefaults.pinnedScrollBehavior()
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val showHeroCard = isSinglePane && uiState.selectedCategory == SpecCategoryType.ALL && uiState.searchQuery.isBlank()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val canUseGrid = maxWidth >= MIN_GRID_PANE_WIDTH
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                Column {
                    SpecTopBar(
                        uiState = uiState,
                        isOverviewActive = isOverviewActive,
                        isSinglePane = isSinglePane,
                        isCompactWidth = isCompactWidth,
                        showPersistentSearch = showPersistentSearch,
                        canUseGrid = canUseGrid,
                        isSearchActive = isSearchActive,
                        scrollBehavior = scrollBehavior,
                        callbacks = callbacks,
                    )
                    if (isSearchActive || showPersistentSearch) {
                        SpecSearchBarRow(
                            query = uiState.searchQuery,
                            isCollapsible = !showPersistentSearch,
                            isEditingSearch = !showPersistentSearch || isSearchActive || uiState.searchQuery.isNotEmpty(),
                            searchFocusTrigger = searchFocusTrigger,
                            searchFocusRequester = searchFocusRequester,
                            onQueryChanged = callbacks.onSearchQueryChanged,
                            onActivateSearch = { callbacks.onSearchActiveChanged(true) },
                            onDeactivateSearch = { callbacks.onSearchActiveChanged(false) },
                            onCloseSearch = {
                                callbacks.onSearchQueryChanged("")
                                callbacks.onSearchActiveChanged(false)
                            },
                        )
                    }
                }
            },
        ) { innerPadding ->
            SpecListBody(
                uiState = uiState,
                selectedSpecId = selectedSpecId,
                showHeroCard = showHeroCard,
                isCompactWidth = isCompactWidth,
                canUseGrid = canUseGrid,
                innerPadding = innerPadding,
                listState = listState,
                gridState = gridState,
                callbacks = callbacks,
            )
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecTopBar(
    uiState: SpecUiState,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    canUseGrid: Boolean,
    isSearchActive: Boolean,
    scrollBehavior: TopAppBarScrollBehavior,
    callbacks: SpecListCallbacks,
) {
    if (uiState.selectedIds.isNotEmpty()) {
        SpecSelectionTopBar(
            selectedCount = uiState.selectedIds.size,
            onClear = callbacks.onClearSelection,
            onCopySelected = { callbacks.onCopyText(selectedText(uiState)) },
            onShareSelected = { callbacks.onShareText(selectedText(uiState)) },
            onExportSelected = { callbacks.onExport(ExportFormat.MARKDOWN) },
        )
        return
    }

    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.app_name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        scrollBehavior = scrollBehavior,
        actions = {
            SpecPrimaryTopBarActions(
                uiState = uiState,
                isOverviewActive = isOverviewActive,
                isSinglePane = isSinglePane,
                isCompactWidth = isCompactWidth,
                showPersistentSearch = showPersistentSearch,
                canUseGrid = canUseGrid,
                isSearchActive = isSearchActive,
                callbacks = callbacks,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@Suppress("LongParameterList")
@Composable
private fun SpecPrimaryTopBarActions(
    uiState: SpecUiState,
    isOverviewActive: Boolean,
    isSinglePane: Boolean,
    isCompactWidth: Boolean,
    showPersistentSearch: Boolean,
    canUseGrid: Boolean,
    isSearchActive: Boolean,
    callbacks: SpecListCallbacks,
) {
    val requestFullSpace = callbacks.onRequestFullSpace
    if (requestFullSpace != null) {
        FullSpaceTopBarAction(onClick = requestFullSpace)
    }
    OverviewTopBarAction(
        isHighlighted = isOverviewActive && !isSinglePane,
        onClick = callbacks.onOpenOverview,
    )
    if (!showPersistentSearch && !isSearchActive) {
        ResCheckTooltip(text = stringResource(R.string.cd_search)) {
            IconButton(
                onClick = { callbacks.onSearchActiveChanged(true) },
                modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
            ) {
                Icon(
                    imageVector = ResCheckIcons.Search,
                    contentDescription = stringResource(R.string.cd_search),
                )
            }
        }
    }
    if (isCompactWidth) {
        ResCheckTooltip(text = stringResource(R.string.action_copy_all)) {
            IconButton(
                onClick = callbacks.onCopyAll,
                modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
            ) {
                Icon(
                    imageVector = ResCheckIcons.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy_all),
                )
            }
        }
    } else {
        ResCheckTooltip(text = stringResource(R.string.cd_share)) {
            IconButton(
                onClick = callbacks.onShareAll,
                modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
            ) {
                Icon(
                    imageVector = ResCheckIcons.Share,
                    contentDescription = stringResource(R.string.cd_share),
                )
            }
        }
    }
    OverflowActionsMenu(
        uiState = uiState,
        canUseGrid = canUseGrid,
        callbacks = callbacks,
    )
}

@Composable
private fun FullSpaceTopBarAction(onClick: () -> Unit) {
    ResCheckTooltip(text = stringResource(R.string.action_enter_full_space)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(
                imageVector = ResCheckIcons.ViewInAr,
                contentDescription = stringResource(R.string.action_enter_full_space),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OverviewTopBarAction(
    isHighlighted: Boolean,
    onClick: () -> Unit,
) {
    ResCheckTooltip(text = stringResource(R.string.cd_device_overview)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(
                imageVector = ResCheckIcons.AutoAwesome,
                contentDescription = stringResource(R.string.cd_device_overview),
                tint = if (isHighlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecSelectionTopBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onCopySelected: () -> Unit,
    onShareSelected: () -> Unit,
    onExportSelected: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.selected_count, selectedCount)) },
        navigationIcon = {
            ResCheckTooltip(text = stringResource(R.string.action_clear_selection)) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.Close,
                        contentDescription = stringResource(R.string.action_clear_selection),
                    )
                }
            }
        },
        actions = {
            ResCheckTooltip(text = stringResource(R.string.action_copy_selected, selectedCount)) {
                IconButton(
                    onClick = onCopySelected,
                    modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy_selected, selectedCount),
                    )
                }
            }
            ResCheckTooltip(text = stringResource(R.string.action_share_selected, selectedCount)) {
                IconButton(
                    onClick = onShareSelected,
                    modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.Share,
                        contentDescription = stringResource(R.string.action_share_selected, selectedCount),
                    )
                }
            }
            ResCheckTooltip(text = stringResource(R.string.action_export)) {
                IconButton(
                    onClick = onExportSelected,
                    modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.Download,
                        contentDescription = stringResource(R.string.action_export),
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
}

@Composable
private fun OverflowActionsMenu(
    uiState: SpecUiState,
    canUseGrid: Boolean,
    callbacks: SpecListCallbacks,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        ResCheckTooltip(text = stringResource(R.string.cd_more_options)) {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
            ) {
                Icon(
                    imageVector = ResCheckIcons.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            OverflowDropdownItems(
                uiState = uiState,
                canUseGrid = canUseGrid,
                callbacks = callbacks,
                onDismiss = { expanded = false },
            )
        }
    }
}

@Composable
private fun OverflowDropdownItems(
    uiState: SpecUiState,
    canUseGrid: Boolean,
    callbacks: SpecListCallbacks,
    onDismiss: () -> Unit,
) {
    if (canUseGrid) {
        LayoutModeMenuItem(uiState.layoutMode) {
            onDismiss()
            callbacks.onToggleLayoutMode()
        }
    }
    OverflowActionItem(R.string.action_copy_all, ResCheckIcons.ContentCopy) {
        onDismiss()
        callbacks.onCopyAll()
    }
    OverflowActionItem(R.string.cd_share, ResCheckIcons.Share) {
        onDismiss()
        callbacks.onShareAll()
    }
    EXPORT_MENU_OPTIONS.forEach { (format, labelRes) ->
        OverflowActionItem(labelRes, ResCheckIcons.Download) {
            onDismiss()
            callbacks.onExport(format)
        }
    }
    OverflowActionItem(R.string.action_print, ResCheckIcons.Print) {
        onDismiss()
        callbacks.onPrint()
    }
    OverflowActionItem(R.string.action_new_window, ResCheckIcons.OpenInNew) {
        onDismiss()
        callbacks.onOpenNewWindow()
    }
    FullscreenMenuItem(uiState.isFullscreen) {
        onDismiss()
        callbacks.onToggleFullscreen()
    }
    OverflowActionItem(R.string.action_refresh, ResCheckIcons.Refresh) {
        onDismiss()
        callbacks.onRefresh()
    }
    HorizontalDivider()
    ThemeMenuItems(
        currentMode = uiState.themeMode,
        onSelectTheme = { mode ->
            onDismiss()
            callbacks.onSetThemeMode(mode)
        },
    )
}

@Composable
private fun LayoutModeMenuItem(
    layoutMode: SpecLayoutMode,
    onClick: () -> Unit,
) {
    val labelRes = if (layoutMode == SpecLayoutMode.LIST) {
        R.string.action_toggle_grid
    } else {
        R.string.action_toggle_list
    }
    val icon = if (layoutMode == SpecLayoutMode.LIST) {
        ResCheckIcons.GridView
    } else {
        ResCheckIcons.ViewList
    }
    OverflowActionItem(labelRes = labelRes, icon = icon, onClick = onClick)
}

@Composable
private fun OverflowActionItem(
    labelRes: Int,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(labelRes)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun FullscreenMenuItem(
    isFullscreen: Boolean,
    onClick: () -> Unit,
) {
    val labelRes = if (isFullscreen) R.string.action_fullscreen_exit else R.string.action_fullscreen_enter
    val icon = if (isFullscreen) ResCheckIcons.FullscreenExit else ResCheckIcons.Fullscreen
    OverflowActionItem(labelRes = labelRes, icon = icon, onClick = onClick)
}

private val EXPORT_MENU_OPTIONS = listOf(
    ExportFormat.MARKDOWN to R.string.action_export_md,
    ExportFormat.JSON to R.string.action_export_json,
    ExportFormat.PLAIN_TEXT to R.string.action_export_txt,
)

@Composable
private fun ThemeMenuItems(
    currentMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to R.string.theme_system,
        ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.LIGHT to R.string.theme_light,
    )
    options.forEach { (mode, labelRes) ->
        DropdownMenuItem(
            text = { Text("${stringResource(R.string.action_theme)}: ${stringResource(labelRes)}") },
            leadingIcon = {
                Icon(
                    imageVector = if (mode == currentMode) ResCheckIcons.CheckCircle else ResCheckIcons.Contrast,
                    contentDescription = null,
                )
            },
            onClick = { onSelectTheme(mode) },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecSearchBarRow(
    query: String,
    isCollapsible: Boolean,
    isEditingSearch: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    onQueryChanged: (String) -> Unit,
    onActivateSearch: () -> Unit,
    onDeactivateSearch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    val dropTarget = rememberTextDropTarget { droppedText ->
        onActivateSearch()
        onQueryChanged(droppedText)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val fieldModifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = MAX_SEARCH_WIDTH)
            if (isEditingSearch) {
                ActiveSearchTextField(
                    query = query,
                    isCollapsible = isCollapsible,
                    searchFocusTrigger = searchFocusTrigger,
                    searchFocusRequester = searchFocusRequester,
                    dropTarget = dropTarget,
                    onQueryChanged = onQueryChanged,
                    onDeactivateSearch = onDeactivateSearch,
                    modifier = fieldModifier,
                )
            } else {
                RestingSearchBarPill(
                    dropTarget = dropTarget,
                    onActivateSearch = onActivateSearch,
                    modifier = fieldModifier,
                )
            }
            if (query.isNotEmpty() || isCollapsible) {
                SearchClearButton(
                    isCollapsible = isCollapsible,
                    onCloseSearch = onCloseSearch,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ActiveSearchTextField(
    query: String,
    isCollapsible: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    dropTarget: DragAndDropTarget,
    onQueryChanged: (String) -> Unit,
    onDeactivateSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hasGainedFocus by remember { mutableStateOf(false) }
    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChanged,
        placeholder = { Text(stringResource(R.string.text_filter_hint)) },
        leadingIcon = {
            Icon(
                imageVector = ResCheckIcons.Search,
                contentDescription = null,
            )
        },
        singleLine = true,
        shape = SEARCH_BAR_SHAPE,
        modifier = modifier
            .focusRequester(searchFocusRequester)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    hasGainedFocus = true
                } else if (hasGainedFocus && !isCollapsible && query.isEmpty()) {
                    onDeactivateSearch()
                }
            }
            .plainTextDropTarget(dropTarget),
    )
}

@Composable
private fun RestingSearchBarPill(
    dropTarget: DragAndDropTarget,
    onActivateSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onActivateSearch,
        shape = SEARCH_BAR_SHAPE,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .defaultMinSize(
                minWidth = OutlinedTextFieldDefaults.MinWidth,
                minHeight = OutlinedTextFieldDefaults.MinHeight,
            )
            .pointerHoverIcon(PointerIcon.Text)
            .semantics { role = Role.Button }
            .plainTextDropTarget(dropTarget),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = ResCheckIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.text_filter_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchClearButton(
    isCollapsible: Boolean,
    onCloseSearch: () -> Unit,
) {
    val buttonLabel = if (isCollapsible) {
        stringResource(R.string.cd_close_search)
    } else {
        stringResource(R.string.cd_clear_search)
    }
    ResCheckTooltip(text = buttonLabel) {
        IconButton(
            onClick = onCloseSearch,
            modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
        ) {
            Icon(
                imageVector = ResCheckIcons.Close,
                contentDescription = buttonLabel,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecListBody(
    uiState: SpecUiState,
    selectedSpecId: String?,
    showHeroCard: Boolean,
    isCompactWidth: Boolean,
    canUseGrid: Boolean,
    innerPadding: PaddingValues,
    listState: LazyListState,
    gridState: LazyGridState,
    callbacks: SpecListCallbacks,
) {
    val layoutDirection = LocalLayoutDirection.current
    val contentPadding = PaddingValues(
        start = innerPadding.calculateStartPadding(layoutDirection) + 12.dp,
        top = innerPadding.calculateTopPadding() + 8.dp,
        end = innerPadding.calculateEndPadding(layoutDirection) + 12.dp,
        bottom = innerPadding.calculateBottomPadding() + 16.dp,
    )
    val rows = remember(uiState.filteredEntries) { buildRows(uiState.filteredEntries) }
    val latestUiState by rememberUpdatedState(uiState)
    val resolveDragPayload = remember { { entry: SpecEntry -> dragPayloadFor(entry, latestUiState) } }
    val effectiveMode = if (canUseGrid) uiState.layoutMode else SpecLayoutMode.LIST

    Box(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(innerPadding)
            .fitInside(WindowInsetsRulers.Ime.current),
    ) {
        if (rows.isEmpty()) {
            EmptySpecsPlaceholder(contentPadding = contentPadding)
        } else {
            if (effectiveMode == SpecLayoutMode.LIST) {
                SpecLazyList(
                    rows = rows,
                    uiState = uiState,
                    selectedSpecId = selectedSpecId,
                    showHeroCard = showHeroCard,
                    enableDragSource = !isCompactWidth,
                    contentPadding = contentPadding,
                    listState = listState,
                    resolveDragPayload = resolveDragPayload,
                    callbacks = callbacks,
                )
            } else {
                SpecLazyGrid(
                    rows = rows,
                    uiState = uiState,
                    selectedSpecId = selectedSpecId,
                    showHeroCard = showHeroCard,
                    enableDragSource = !isCompactWidth,
                    contentPadding = contentPadding,
                    gridState = gridState,
                    resolveDragPayload = resolveDragPayload,
                    callbacks = callbacks,
                )
            }
            AdaptiveVerticalScrollbar(
                scrollableState = if (effectiveMode == SpecLayoutMode.LIST) listState else gridState,
                contentPadding = innerPadding,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun EmptySpecsPlaceholder(contentPadding: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.text_nothing_found),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecLazyList(
    rows: List<ListRow>,
    uiState: SpecUiState,
    selectedSpecId: String?,
    showHeroCard: Boolean,
    enableDragSource: Boolean,
    contentPadding: PaddingValues,
    listState: LazyListState,
    resolveDragPayload: (SpecEntry) -> String,
    callbacks: SpecListCallbacks,
) {
    val selectedIds = uiState.selectedIds
    val hasMultiSelection = selectedIds.isNotEmpty()
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (showHeroCard) {
            item(key = "hero_summary", contentType = "hero") {
                HeroSummaryCard(
                    entries = uiState.allEntries,
                    snapshot = uiState.environmentSnapshot,
                    onClick = callbacks.onOpenOverview,
                )
            }
        }
        items(
            items = rows,
            key = { row ->
                when (row) {
                    is ListRow.Header -> "header_${row.title}"
                    is ListRow.Spec -> "spec_${row.entry.id}"
                }
            },
            contentType = { row ->
                when (row) {
                    is ListRow.Header -> "header"
                    is ListRow.Spec -> "spec"
                }
            },
        ) { row ->
            when (row) {
                is ListRow.Header -> SpecSectionHeader(title = row.title)
                is ListRow.Spec -> SpecCardItem(
                    entry = row.entry,
                    isActiveDetail = row.entry.id == selectedSpecId,
                    isMultiSelected = row.entry.id in selectedIds,
                    hasMultiSelection = hasMultiSelection,
                    enableDragSource = enableDragSource,
                    isGridItem = false,
                    resolveDragPayload = resolveDragPayload,
                    callbacks = callbacks,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecLazyGrid(
    rows: List<ListRow>,
    uiState: SpecUiState,
    selectedSpecId: String?,
    showHeroCard: Boolean,
    enableDragSource: Boolean,
    contentPadding: PaddingValues,
    gridState: LazyGridState,
    resolveDragPayload: (SpecEntry) -> String,
    callbacks: SpecListCallbacks,
) {
    val selectedIds = uiState.selectedIds
    val hasMultiSelection = selectedIds.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_COLUMN_MIN_WIDTH),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (showHeroCard) {
            item(key = "hero_summary", span = { GridItemSpan(maxLineSpan) }, contentType = "hero") {
                HeroSummaryCard(uiState.allEntries, uiState.environmentSnapshot, callbacks.onOpenOverview)
            }
        }
        items(
            items = rows,
            key = ::rowKey,
            span = { row -> GridItemSpan(if (row is ListRow.Header) maxLineSpan else 1) },
            contentType = ::rowContentType,
        ) { row ->
            when (row) {
                is ListRow.Header -> SpecSectionHeader(title = row.title)
                is ListRow.Spec -> SpecCardItem(
                    entry = row.entry,
                    isActiveDetail = row.entry.id == selectedSpecId,
                    isMultiSelected = row.entry.id in selectedIds,
                    hasMultiSelection = hasMultiSelection,
                    enableDragSource = enableDragSource,
                    isGridItem = true,
                    resolveDragPayload = resolveDragPayload,
                    callbacks = callbacks,
                )
            }
        }
    }
}

private fun rowKey(row: ListRow): String = when (row) {
    is ListRow.Header -> "header_${row.title}"
    is ListRow.Spec -> "spec_${row.entry.id}"
}

private fun rowContentType(row: ListRow): String = when (row) {
    is ListRow.Header -> "header"
    is ListRow.Spec -> "spec"
}

@Composable
private fun HeroSummaryCard(
    entries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    onClick: () -> Unit,
) {
    val modelName = entries.firstOrNull { it.id == "device_model" }?.value?.takeIf { it.isNotBlank() } ?: Build.MODEL
    val apiValue = entries.firstOrNull { it.id == "device_api_level" }?.value ?: Build.VERSION.RELEASE
    val resValue = entries.firstOrNull { it.id == "display_0_resolution_px" }?.value.orEmpty()
    val densityEntry = entries.firstOrNull { it.id == "screen_density" }

    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.hero_device_summary),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = modelName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = listOfNotNull(
                    apiValue,
                    resValue.takeIf { it.isNotEmpty() },
                    densityEntry?.densityBucket,
                    "${snapshot.widthSizeClass} (${snapshot.windowWidthDp}dp)",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            HeroOverviewFooterRow()
        }
    }
}

@Composable
private fun HeroOverviewFooterRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = ResCheckIcons.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.hero_tap_for_overview),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = ResCheckIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SpecSectionHeader(title: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = SECTION_HEADER_SHAPE,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp)
            .semantics { heading() },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecCardItem(
    entry: SpecEntry,
    isActiveDetail: Boolean,
    isMultiSelected: Boolean,
    hasMultiSelection: Boolean,
    enableDragSource: Boolean,
    isGridItem: Boolean,
    resolveDragPayload: (SpecEntry) -> String,
    callbacks: SpecListCallbacks,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val interactionFlags by rememberCardInteractionFlags(interactionSource)
    var contextMenuExpanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val dragTint = MaterialTheme.colorScheme.primaryContainer
    val dragModifier = if (enableDragSource && isMultiSelected) {
        Modifier.specDragSource(label = entry.key, dragTint = dragTint) { resolveDragPayload(entry) }
    } else {
        Modifier
    }

    Box {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .specCardSurfaceStyle(isMultiSelected, isActiveDetail, interactionFlags)
                .pointerHoverIcon(PointerIcon.Hand)
                .then(dragModifier)
                .specCardPointerHandlers(
                    entry = entry,
                    hasMultiSelection = hasMultiSelection,
                    interactionSource = interactionSource,
                    callbacks = callbacks,
                    onContextMenu = { offset ->
                        menuOffset = offset
                        contextMenuExpanded = true
                    },
                )
                .specCardAccessibility(entry, isMultiSelected, hasMultiSelection, callbacks),
        ) {
            SpecCardRowContent(
                entry = entry,
                isGridItem = isGridItem,
                onCopy = { callbacks.onCopyText(entry.toPrintablePair()) },
            )
        }

        if (contextMenuExpanded) {
            SpecItemContextMenu(
                expanded = true,
                offset = menuOffset,
                entry = entry,
                isSelected = isMultiSelected,
                onDismiss = { contextMenuExpanded = false },
                callbacks = callbacks,
            )
        }
    }
}

@Composable
private fun Modifier.specCardSurfaceStyle(
    isMultiSelected: Boolean,
    isActiveDetail: Boolean,
    flags: CardInteractionFlags,
): Modifier {
    val containerColor = resolveSpecCardContainerColor(isMultiSelected, isActiveDetail, flags.isHovered)
    val borderColor = resolveSpecCardBorderColor(flags.isFocused, isMultiSelected, isActiveDetail)
    val borderWidth = when {
        flags.isFocused -> 2.dp
        isMultiSelected || isActiveDetail -> 1.5.dp
        else -> 1.dp
    }
    return this
        .clip(CARD_SHAPE)
        .background(containerColor, CARD_SHAPE)
        .border(borderWidth, borderColor, CARD_SHAPE)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.specCardPointerHandlers(
    entry: SpecEntry,
    hasMultiSelection: Boolean,
    interactionSource: MutableInteractionSource,
    callbacks: SpecListCallbacks,
    onContextMenu: (DpOffset) -> Unit,
): Modifier {
    val density = LocalDensity.current
    return this
        .desktopPointerControls(
            key = entry.id,
            onSecondaryClick = { offset ->
                with(density) { onContextMenu(DpOffset(offset.x.toDp(), offset.y.toDp())) }
            },
            onModifierPrimaryClick = { ctrlPressed, shiftPressed ->
                if (shiftPressed) {
                    callbacks.onSelectRangeTo(entry.id)
                } else if (ctrlPressed) {
                    callbacks.onToggleSelection(entry.id)
                }
            },
        )
        .combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = {
                if (hasMultiSelection) {
                    callbacks.onToggleSelection(entry.id)
                } else {
                    callbacks.onSpecOpened(entry)
                }
            },
            onLongClick = { callbacks.onToggleSelection(entry.id) },
        )
}

@Composable
private fun resolveSpecCardContainerColor(
    isMultiSelected: Boolean,
    isActiveDetail: Boolean,
    isHovered: Boolean,
): Color = when {
    isMultiSelected -> MaterialTheme.colorScheme.tertiaryContainer
    isActiveDetail -> MaterialTheme.colorScheme.primaryContainer
    isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceContainerLow
}

@Composable
private fun resolveSpecCardBorderColor(
    isFocused: Boolean,
    isMultiSelected: Boolean,
    isActiveDetail: Boolean,
): Color = when {
    isFocused -> MaterialTheme.colorScheme.primary
    isMultiSelected -> MaterialTheme.colorScheme.tertiary
    isActiveDetail -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outlineVariant
}

@Composable
private fun Modifier.specCardAccessibility(
    entry: SpecEntry,
    isMultiSelected: Boolean,
    hasMultiSelection: Boolean,
    callbacks: SpecListCallbacks,
): Modifier {
    val baseLabel = stringResource(R.string.a11y_spec_item_label, entry.key, entry.value)
    val selectedSuffix = stringResource(R.string.a11y_selected_suffix)
    val accessibilityLabel = if (isMultiSelected) "$baseLabel, $selectedSuffix" else baseLabel
    val selectActionLabel = stringResource(
        if (isMultiSelected) R.string.action_deselect_item else R.string.action_select_item,
    )
    val clickActionLabel = if (hasMultiSelection) selectActionLabel else stringResource(R.string.action_view_details)
    val copyActionLabel = stringResource(R.string.action_copy_pair)
    val shareActionLabel = stringResource(R.string.cd_share)
    return this.semantics(mergeDescendants = true) {
        contentDescription = accessibilityLabel
        onClick(label = clickActionLabel) {
            if (hasMultiSelection) {
                callbacks.onToggleSelection(entry.id)
            } else {
                callbacks.onSpecOpened(entry)
            }
            true
        }
        customActions = listOf(
            CustomAccessibilityAction(selectActionLabel) {
                callbacks.onToggleSelection(entry.id)
                true
            },
            CustomAccessibilityAction(copyActionLabel) {
                callbacks.onCopyText(entry.toPrintablePair())
                true
            },
            CustomAccessibilityAction(shareActionLabel) {
                callbacks.onShareText(entry.toPrintablePair())
                true
            },
        )
    }
}

@Composable
private fun SpecCardRowContent(
    entry: SpecEntry,
    isGridItem: Boolean,
    onCopy: () -> Unit,
) {
    val startPadding = if (isGridItem) 12.dp else 16.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, top = 12.dp, end = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.key,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isGridItem) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val densityBucket = entry.densityBucket
            val densityDpi = entry.densityDpi
            if (densityBucket != null && densityDpi != null) {
                DensitySpecValueRow(
                    bucketName = densityBucket,
                    densityDpi = densityDpi,
                )
            } else {
                Text(
                    text = entry.value,
                    style = SpecValueTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isGridItem) GRID_VALUE_MAX_LINES else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onCopy,
            modifier = Modifier
                .sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(
                imageVector = ResCheckIcons.ContentCopy,
                contentDescription = stringResource(R.string.cd_copy_item, entry.key),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DensitySpecValueRow(
    bucketName: String,
    densityDpi: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = BADGE_SHAPE,
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = BADGE_SHAPE,
                )
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = bucketName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = "$densityDpi DPI",
            style = SpecValueTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpecItemContextMenu(
    expanded: Boolean,
    offset: DpOffset,
    entry: SpecEntry,
    isSelected: Boolean,
    onDismiss: () -> Unit,
    callbacks: SpecListCallbacks,
) {
    DropdownMenu(
        expanded = expanded,
        offset = offset,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_view_details)) },
            leadingIcon = { Icon(ResCheckIcons.Info, contentDescription = null) },
            onClick = {
                onDismiss()
                callbacks.onSpecOpened(entry)
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_copy_value)) },
            leadingIcon = { Icon(ResCheckIcons.ContentCopy, contentDescription = null) },
            onClick = {
                onDismiss()
                callbacks.onCopyText(entry.value)
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_copy_pair)) },
            leadingIcon = { Icon(ResCheckIcons.ContentCopy, contentDescription = null) },
            onClick = {
                onDismiss()
                callbacks.onCopyText(entry.toPrintablePair())
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.cd_share)) },
            leadingIcon = { Icon(ResCheckIcons.Share, contentDescription = null) },
            onClick = {
                onDismiss()
                callbacks.onShareText(entry.toPrintablePair())
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (isSelected) R.string.action_deselect_item else R.string.action_select_item,
                    ),
                )
            },
            leadingIcon = { Icon(ResCheckIcons.CheckCircle, contentDescription = null) },
            onClick = {
                onDismiss()
                callbacks.onToggleSelection(entry.id)
            },
        )
    }
}

private fun buildRows(entries: List<SpecEntry>): List<ListRow> {
    if (entries.isEmpty()) {
        return emptyList()
    }
    val rows = ArrayList<ListRow>(entries.size + entries.size / 2)
    var currentSection: String? = null
    for (entry in entries) {
        if (entry.sectionTitle != currentSection) {
            currentSection = entry.sectionTitle
            rows.add(ListRow.Header(currentSection))
        }
        rows.add(ListRow.Spec(entry))
    }
    return rows
}

private fun selectedText(uiState: SpecUiState): String {
    val selectedEntries = uiState.allEntries.filter { it.id in uiState.selectedIds }
    return selectedEntries.joinToString("\n") { it.toPrintablePair() }
}

private fun dragPayloadFor(entry: SpecEntry, uiState: SpecUiState): String {
    if (entry.id in uiState.selectedIds && uiState.selectedIds.size > 1) {
        return selectedText(uiState)
    }
    return entry.toPrintablePair()
}

private val MIN_TOUCH_DP = 48.dp
private val MAX_SEARCH_WIDTH = 420.dp
private val MIN_GRID_PANE_WIDTH = 360.dp
private val GRID_COLUMN_MIN_WIDTH = 172.dp
private const val GRID_VALUE_MAX_LINES = 4
private val CARD_SHAPE = RoundedCornerShape(12.dp)
private val SEARCH_BAR_SHAPE = RoundedCornerShape(24.dp)
private val BADGE_SHAPE = RoundedCornerShape(6.dp)
private val SECTION_HEADER_SHAPE = RoundedCornerShape(10.dp)
