package com.harrikirik.rescheck.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.DrawerState
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.NavigationDrawerScope
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.rememberDrawerState
import com.harrikirik.rescheck.BuildConfig
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.ui.components.ResolutionExplainerSection
import com.harrikirik.rescheck.ui.components.SpecVisualizerSection
import com.harrikirik.rescheck.ui.components.iconForVisualTool
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.ApiCodeTextStyle
import com.harrikirik.rescheck.ui.theme.ResCheckTheme
import com.harrikirik.rescheck.ui.theme.SpecDetailValueTextStyle
import com.harrikirik.rescheck.ui.theme.SpecValueTextStyle
import com.harrikirik.rescheck.ui.theme.mdThemeDarkBackground
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnBackground
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnPrimary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnPrimaryContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnSecondary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnSecondaryContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnSurface
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnSurfaceVariant
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnTertiary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOnTertiaryContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOutline
import com.harrikirik.rescheck.ui.theme.mdThemeDarkOutlineVariant
import com.harrikirik.rescheck.ui.theme.mdThemeDarkPrimary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkPrimaryContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkSecondary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkSecondaryContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkSurfaceContainer
import com.harrikirik.rescheck.ui.theme.mdThemeDarkSurfaceContainerHigh
import com.harrikirik.rescheck.ui.theme.mdThemeDarkSurfaceContainerHighest
import com.harrikirik.rescheck.ui.theme.mdThemeDarkTertiary
import com.harrikirik.rescheck.ui.theme.mdThemeDarkTertiaryContainer
import com.harrikirik.rescheck.ui.tools.VisualToolHost
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DpPxConverter
import com.harrikirik.rescheck.util.ResourceQualifierChip
import kotlinx.coroutines.launch
import java.util.Locale

private val TvColorScheme = darkColorScheme(
    primary = mdThemeDarkPrimary,
    onPrimary = mdThemeDarkOnPrimary,
    primaryContainer = mdThemeDarkPrimaryContainer,
    onPrimaryContainer = mdThemeDarkOnPrimaryContainer,
    secondary = mdThemeDarkSecondary,
    onSecondary = mdThemeDarkOnSecondary,
    secondaryContainer = mdThemeDarkSecondaryContainer,
    onSecondaryContainer = mdThemeDarkOnSecondaryContainer,
    tertiary = mdThemeDarkTertiary,
    onTertiary = mdThemeDarkOnTertiary,
    tertiaryContainer = mdThemeDarkTertiaryContainer,
    onTertiaryContainer = mdThemeDarkOnTertiaryContainer,
    background = mdThemeDarkBackground,
    onBackground = mdThemeDarkOnBackground,
    surface = mdThemeDarkSurfaceContainer,
    onSurface = mdThemeDarkOnSurface,
    surfaceVariant = mdThemeDarkSurfaceContainerHigh,
    onSurfaceVariant = mdThemeDarkOnSurfaceVariant,
    border = mdThemeDarkOutline,
    borderVariant = mdThemeDarkOutlineVariant,
)

@Immutable
private sealed interface TvRow {
    @Immutable
    data class Header(val title: String) : TvRow

    @Immutable
    data class Item(val entry: SpecEntry) : TvRow
}

@Composable
fun TvSpecScreen(
    viewModel: SpecViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TvSpecContent(
        uiState = uiState,
        onCategorySelected = viewModel::onCategorySelected,
        modifier = modifier,
    )
}

@Composable
fun TvSpecContent(
    uiState: SpecUiState,
    onCategorySelected: (SpecCategoryType) -> Unit,
    modifier: Modifier = Modifier,
    initialFocusedSpecId: String? = null,
) {
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        MaterialTheme(colorScheme = TvColorScheme) {
            var activeVisualTool by rememberSaveable { mutableStateOf<VisualToolType?>(null) }
            val currentTool = activeVisualTool
            Box(modifier = modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusProperties { canFocus = currentTool == null }
                        .semantics { if (currentTool != null) hideFromAccessibility() },
                ) {
                    TvSpecMainLayout(
                        uiState = uiState,
                        onCategorySelected = onCategorySelected,
                        onOpenVisualTool = { tool -> activeVisualTool = tool },
                        initialFocusedSpecId = initialFocusedSpecId,
                        isToolOpen = currentTool != null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (currentTool != null) {
                    VisualToolHost(
                        tool = currentTool,
                        wasAppFullscreen = true,
                        isTvMode = true,
                        onClose = { activeVisualTool = null },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvSpecMainLayout(
    uiState: SpecUiState,
    onCategorySelected: (SpecCategoryType) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
    initialFocusedSpecId: String?,
    isToolOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val spotlightText = rememberTvSpotlightText(uiState)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var focusedSpecId by remember(uiState.selectedCategory, initialFocusedSpecId) {
        mutableStateOf(initialFocusedSpecId ?: uiState.filteredEntries.firstOrNull()?.id)
    }
    val isInspectionMode = LocalInspectionMode.current
    val activeItemFocusRequester = remember { FocusRequester() }
    val rows = remember(uiState.filteredEntries) { buildTvRows(uiState.filteredEntries) }
    val initialItemIndex = remember(rows, initialFocusedSpecId) {
        resolveInitialTvItemIndex(rows = rows, initialFocusedSpecId = initialFocusedSpecId)
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (initialItemIndex - 1).coerceAtLeast(0),
    )
    val focusedEntry = remember(uiState.filteredEntries, focusedSpecId) {
        uiState.filteredEntries.firstOrNull { it.id == focusedSpecId }
            ?: uiState.filteredEntries.firstOrNull()
    }

    TvFocusRestorationEffects(
        initialItemIndex = initialItemIndex,
        isToolOpen = isToolOpen,
        isInspectionMode = isInspectionMode,
        listState = listState,
        drawerState = drawerState,
        activeItemFocusRequester = activeItemFocusRequester,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(mdThemeDarkBackground)
            .padding(horizontal = TV_OVERSCAN_HORIZONTAL, vertical = TV_OVERSCAN_VERTICAL),
    ) {
        NavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                TvCategoryDrawerContent(
                    selectedCategory = uiState.selectedCategory,
                    isDrawerOpen = drawerState.currentValue == DrawerValue.Open,
                    onCategorySelected = onCategorySelected,
                    onOpenVisualTool = onOpenVisualTool,
                )
            },
        ) {
            TvTwoPaneBody(
                rows = rows,
                listState = listState,
                initialItemIndex = initialItemIndex,
                initialItemFocusRequester = activeItemFocusRequester,
                focusedEntry = focusedEntry,
                spotlightText = spotlightText,
                snapshot = uiState.environmentSnapshot,
                onSpecFocused = { entryId -> focusedSpecId = entryId },
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvFocusRestorationEffects(
    initialItemIndex: Int,
    isToolOpen: Boolean,
    isInspectionMode: Boolean,
    listState: LazyListState,
    drawerState: DrawerState,
    activeItemFocusRequester: FocusRequester,
) {
    var wasToolOpen by remember { mutableStateOf(false) }

    LaunchedEffect(initialItemIndex, isInspectionMode) {
        if (!isInspectionMode && initialItemIndex >= 0) {
            listState.scrollToItem((initialItemIndex - 1).coerceAtLeast(0))
            withFrameNanos { }
            runCatching { activeItemFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(isToolOpen, isInspectionMode) {
        if (!isInspectionMode && wasToolOpen && !isToolOpen) {
            drawerState.setValue(DrawerValue.Closed)
            withFrameNanos { }
            runCatching { activeItemFocusRequester.requestFocus() }
        }
        wasToolOpen = isToolOpen
    }
}

@Composable
private fun NavigationDrawerScope.TvCategoryDrawerContent(
    selectedCategory: SpecCategoryType,
    isDrawerOpen: Boolean,
    onCategorySelected: (SpecCategoryType) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        SpecCategoryType.entries.forEach { category ->
            val label = stringResource(category.labelRes)
            NavigationDrawerItem(
                selected = selectedCategory == category,
                onClick = { onCategorySelected(category) },
                leadingContent = {
                    Icon(
                        imageVector = tvIconForCategory(category),
                        contentDescription = label,
                    )
                },
            ) {
                Text(label)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        VisualToolType.entries.forEach { tool ->
            val label = stringResource(tool.titleRes)
            NavigationDrawerItem(
                selected = false,
                onClick = { onOpenVisualTool(tool) },
                leadingContent = {
                    Icon(
                        imageVector = iconForVisualTool(tool),
                        contentDescription = label,
                    )
                },
            ) {
                Text(label)
            }
        }
        if (isDrawerOpen) {
            Text(
                text = stringResource(R.string.app_version_full, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = mdThemeDarkOnSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvTwoPaneBody(
    rows: List<TvRow>,
    listState: LazyListState,
    initialItemIndex: Int,
    initialItemFocusRequester: FocusRequester,
    focusedEntry: SpecEntry?,
    spotlightText: String?,
    snapshot: LiveEnvironmentSnapshot,
    onSpecFocused: (String) -> Unit,
) {
    if (rows.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.text_nothing_found),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(TV_LIST_WEIGHT)
                .fillMaxHeight(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = rows,
                key = { _, row ->
                    when (row) {
                        is TvRow.Header -> "tv_header_${row.title}"
                        is TvRow.Item -> "tv_item_${row.entry.id}"
                    }
                },
            ) { index, row ->
                TvRowSlot(
                    row = row,
                    isInitialItem = index == initialItemIndex,
                    initialItemFocusRequester = initialItemFocusRequester,
                    focusedSpecId = focusedEntry?.id,
                    onSpecFocused = onSpecFocused,
                )
            }
        }

        if (focusedEntry != null) {
            TvLiveDetailPanel(
                entry = focusedEntry,
                spotlightText = spotlightText,
                snapshot = snapshot,
                modifier = Modifier
                    .weight(TV_DETAIL_WEIGHT)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TvRowSlot(
    row: TvRow,
    isInitialItem: Boolean,
    initialItemFocusRequester: FocusRequester,
    focusedSpecId: String?,
    onSpecFocused: (String) -> Unit,
) {
    when (row) {
        is TvRow.Header -> {
            TvCategoryHeader(title = row.title)
        }
        is TvRow.Item -> {
            val isActive = row.entry.id == focusedSpecId
            val shouldAttachFocus = isActive || (focusedSpecId == null && isInitialItem)
            TvSpecItemRow(
                entry = row.entry,
                isActive = isActive,
                onFocused = { onSpecFocused(row.entry.id) },
                modifier = if (shouldAttachFocus) Modifier.focusRequester(initialItemFocusRequester) else Modifier,
            )
        }
    }
}

@Composable
private fun TvCategoryHeader(title: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        shape = RoundedCornerShape(10.dp),
        colors = SurfaceDefaults.colors(
            containerColor = mdThemeDarkSecondaryContainer,
            contentColor = mdThemeDarkOnSecondaryContainer,
        ),
    ) {
        Text(
            text = title.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TvSpecItemRow(
    entry: SpecEntry,
    isActive: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onFocused,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { state ->
                if (state.isFocused) {
                    onFocused()
                }
            },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isActive) mdThemeDarkSurfaceContainerHigh else mdThemeDarkSurfaceContainer,
            focusedContainerColor = mdThemeDarkPrimaryContainer,
            contentColor = mdThemeDarkOnSurface,
            focusedContentColor = mdThemeDarkOnPrimaryContainer,
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, mdThemeDarkPrimary),
                shape = RoundedCornerShape(12.dp),
            ),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = entry.key.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelMedium,
                color = mdThemeDarkOnSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val densityBucket = entry.densityBucket
            val densityDpi = entry.densityDpi
            if (densityBucket != null && densityDpi != null) {
                TvDensitySpecValueRow(bucketName = densityBucket, densityDpi = densityDpi)
            } else {
                Text(
                    text = entry.value,
                    style = SpecValueTextStyle,
                    fontSize = 20.sp,
                )
            }
        }
    }
}

@Composable
private fun TvDensitySpecValueRow(
    bucketName: String,
    densityDpi: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .background(mdThemeDarkSecondaryContainer, RoundedCornerShape(6.dp))
                .border(1.dp, mdThemeDarkPrimary, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = bucketName,
                style = MaterialTheme.typography.labelLarge,
                color = mdThemeDarkOnSecondaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = "$densityDpi DPI",
            style = SpecValueTextStyle,
            fontSize = 20.sp,
        )
    }
}

@Composable
private fun TvLiveDetailPanel(
    entry: SpecEntry,
    spotlightText: String?,
    snapshot: LiveEnvironmentSnapshot,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(entry.id) {
        scrollState.scrollTo(0)
    }

    val panelModifier = modifier
        .tvDetailDpadScroll(
            scrollState = scrollState,
            coroutineScope = coroutineScope,
            isFocused = isFocused,
            onFocusChanged = { isFocused = it },
        )

    Surface(
        modifier = panelModifier,
        shape = RoundedCornerShape(18.dp),
        colors = SurfaceDefaults.colors(
            containerColor = mdThemeDarkSurfaceContainer,
            contentColor = mdThemeDarkOnSurface,
        ),
    ) {
        TvLiveDetailContent(
            entry = entry,
            spotlightText = spotlightText,
            snapshot = snapshot,
            scrollState = scrollState,
        )
    }
}

private fun Modifier.tvDetailDpadScroll(
    scrollState: androidx.compose.foundation.ScrollState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    isFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
): Modifier = this
    .onFocusChanged { onFocusChanged(it.isFocused) }
    .focusable(enabled = scrollState.maxValue > 0)
    .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || scrollState.maxValue <= 0) {
            return@onPreviewKeyEvent false
        }
        when (event.key) {
            Key.DirectionDown -> {
                if (scrollState.value < scrollState.maxValue) {
                    coroutineScope.launch { scrollState.animateScrollBy(TV_DETAIL_SCROLL_STEP_PX) }
                }
                true
            }
            Key.DirectionUp -> {
                if (scrollState.value > 0) {
                    coroutineScope.launch { scrollState.animateScrollBy(-TV_DETAIL_SCROLL_STEP_PX) }
                }
                true
            }
            else -> {
                false
            }
        }
    }
    .border(
        width = if (isFocused) 2.dp else 0.dp,
        color = if (isFocused) mdThemeDarkPrimary else mdThemeDarkSurfaceContainer,
        shape = RoundedCornerShape(18.dp),
    )

@Composable
private fun TvLiveDetailContent(
    entry: SpecEntry,
    spotlightText: String?,
    snapshot: LiveEnvironmentSnapshot,
    scrollState: androidx.compose.foundation.ScrollState,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!spotlightText.isNullOrBlank()) {
            TvSpotlightBanner(text = spotlightText)
        }

        TvDetailHeader(entry = entry)

        if (entry.visualKind != SpecVisualKind.NONE) {
            SpecVisualizerSection(entry = entry, snapshot = snapshot)
        }

        val secondaryExplainer = entry.resolutionExplainer
        if (secondaryExplainer != null && entry.visualKind != SpecVisualKind.RESOLUTION_EXPLAINER) {
            ResolutionExplainerSection(detail = secondaryExplainer)
        }

        TvReadOnlyDevHelpers(entry = entry)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.detail_what_it_means),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodyLarge,
                color = mdThemeDarkOnSurface,
            )
        }

        val developerTip = entry.developerTip
        if (!developerTip.isNullOrBlank()) {
            TvDetailTipBox(tip = developerTip)
        }

        val apiReference = entry.apiReference
        if (!apiReference.isNullOrBlank()) {
            TvDetailApiBox(apiReference = apiReference)
        }

        Text(
            text = stringResource(R.string.tv_detail_hint),
            style = MaterialTheme.typography.bodySmall,
            color = mdThemeDarkOnSurfaceVariant,
        )
    }
}

@Composable
private fun TvSpotlightBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(mdThemeDarkPrimaryContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = ResCheckIcons.AutoAwesome,
            contentDescription = null,
            tint = mdThemeDarkOnPrimaryContainer,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.overview_fun_fact_label),
                style = MaterialTheme.typography.labelMedium,
                color = mdThemeDarkOnPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = mdThemeDarkOnPrimaryContainer,
            )
        }
    }
}

@Composable
private fun TvDetailHeader(entry: SpecEntry) {
    Box(
        modifier = Modifier
            .background(mdThemeDarkSecondaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = entry.sectionTitle,
            style = MaterialTheme.typography.labelMedium,
            color = mdThemeDarkOnSecondaryContainer,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = entry.key,
            style = MaterialTheme.typography.titleMedium,
            color = mdThemeDarkOnSurfaceVariant,
        )
        Text(
            text = entry.value,
            style = SpecDetailValueTextStyle,
            color = mdThemeDarkPrimary,
        )
    }
}

@Composable
private fun TvDetailTipBox(tip: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(mdThemeDarkTertiaryContainer, RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        Text(
            text = tip,
            style = MaterialTheme.typography.bodyMedium,
            color = mdThemeDarkOnTertiaryContainer,
        )
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvReadOnlyDevHelpers(entry: SpecEntry) {
    if (DpPxConverter.supportsDpPxConverter(entry.id)) {
        val density = LocalDensity.current.density
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.converter_tv_quick_ref_title),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DpPxConverter.TV_REFERENCE_DP.forEach { dp ->
                    val px = DpPxConverter.formatNumber(DpPxConverter.dpToPx(dp.toDouble(), density))
                    TvReadOnlyBadge(
                        text = stringResource(R.string.converter_result_dp_to_px, dp.toString(), px),
                    )
                }
            }
        }
    }

    if (DpPxConverter.supportsResourceQualifiers(entry.id)) {
        val configuration = LocalConfiguration.current
        val qualifiers = remember(
            configuration.smallestScreenWidthDp,
            configuration.screenWidthDp,
            configuration.screenHeightDp,
            configuration.densityDpi,
        ) {
            DpPxConverter.buildResourceQualifiers(
                smallestWidthDp = configuration.smallestScreenWidthDp,
                windowWidthDp = configuration.screenWidthDp,
                windowHeightDp = configuration.screenHeightDp,
                densityDpi = configuration.densityDpi,
                isTelevision = true,
            )
        }
        TvResourceQualifiersBlock(qualifiers = qualifiers)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvResourceQualifiersBlock(qualifiers: List<ResourceQualifierChip>) {
    if (qualifiers.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.qualifiers_title),
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            qualifiers.forEach { chip ->
                TvReadOnlyBadge(text = chip.value, isMonospace = true)
            }
        }
    }
}

@Composable
private fun TvReadOnlyBadge(
    text: String,
    isMonospace: Boolean = false,
) {
    Box(
        modifier = Modifier
            .background(mdThemeDarkSurfaceContainerHigh, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = if (isMonospace) ApiCodeTextStyle else MaterialTheme.typography.labelLarge,
            color = mdThemeDarkOnSurface,
        )
    }
}

@Composable
private fun TvDetailApiBox(apiReference: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.detail_api_reference),
            style = MaterialTheme.typography.labelLarge,
            color = mdThemeDarkOnSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(mdThemeDarkSurfaceContainerHighest, RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            Text(
                text = apiReference,
                style = ApiCodeTextStyle,
                color = mdThemeDarkOnSurface,
            )
        }
    }
}

@Composable
private fun rememberTvSpotlightText(uiState: SpecUiState): String? {
    val context = LocalContext.current
    return remember(uiState.allEntries, uiState.environmentSnapshot) {
        val analyzed = DeviceHighlightsAnalyzer.analyze(
            context = context,
            entries = uiState.allEntries,
            snapshot = uiState.environmentSnapshot,
        )
        analyzed.funFact ?: analyzed.highlights.firstOrNull()?.title
    }
}

private fun resolveInitialTvItemIndex(
    rows: List<TvRow>,
    initialFocusedSpecId: String?,
): Int {
    if (initialFocusedSpecId != null) {
        val matchIndex = rows.indexOfFirst { it is TvRow.Item && it.entry.id == initialFocusedSpecId }
        if (matchIndex >= 0) {
            return matchIndex
        }
    }
    return rows.indexOfFirst { it is TvRow.Item }
}

private fun buildTvRows(entries: List<SpecEntry>): List<TvRow> {
    if (entries.isEmpty()) {
        return emptyList()
    }
    val rows = ArrayList<TvRow>(entries.size + entries.size / 2)
    var currentSection: String? = null
    for (entry in entries) {
        if (entry.sectionTitle != currentSection) {
            currentSection = entry.sectionTitle
            rows.add(TvRow.Header(currentSection))
        }
        rows.add(TvRow.Item(entry))
    }
    return rows
}

private fun tvIconForCategory(category: SpecCategoryType): ImageVector = when (category) {
    SpecCategoryType.ALL -> ResCheckIcons.Apps
    SpecCategoryType.DEVICE -> ResCheckIcons.Smartphone
    SpecCategoryType.DISPLAY -> ResCheckIcons.Monitor
    SpecCategoryType.SCREEN -> ResCheckIcons.AspectRatio
    SpecCategoryType.HARDWARE -> ResCheckIcons.Memory
}

private val TV_OVERSCAN_HORIZONTAL = 48.dp
private val TV_OVERSCAN_VERTICAL = 27.dp
private const val TV_LIST_WEIGHT = 0.46f
private const val TV_DETAIL_WEIGHT = 0.54f
private const val TV_DETAIL_SCROLL_STEP_PX = 240f
