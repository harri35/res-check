package com.harrikirik.rescheck.wear.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ConfirmationDialogDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FailureConfirmationDialog
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OpenOnPhoneDialog
import androidx.wear.compose.material3.OpenOnPhoneDialogDefaults
import androidx.wear.compose.material3.OutlinedCard
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.confirmationDialogCurvedText
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.openOnPhoneDialogCurvedText
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.DpPxConverter
import com.harrikirik.rescheck.util.WearSpecCollector
import com.harrikirik.rescheck.wear.BuildConfig
import com.harrikirik.rescheck.wear.R
import com.harrikirik.rescheck.wear.navigation.WearHighlightsRoute
import com.harrikirik.rescheck.wear.navigation.WearHomeRoute
import com.harrikirik.rescheck.wear.navigation.WearSpecDetailRoute
import com.harrikirik.rescheck.wear.navigation.WearSpecListRoute
import com.harrikirik.rescheck.wear.navigation.WearVisualToolRoute
import com.harrikirik.rescheck.core.R as CoreR

private val WEAR_CATEGORIES = listOf(
    SpecCategoryType.SCREEN,
    SpecCategoryType.DISPLAY,
    SpecCategoryType.HARDWARE,
    SpecCategoryType.DEVICE,
    SpecCategoryType.ALL,
)

@Composable
fun WearResCheckApp(
    uiState: WearUiState,
    onSendToPhone: () -> Unit,
    onInstallPhoneApp: (String?) -> Unit,
    onDismissHandoff: () -> Unit,
) {
    val backStack = rememberNavBackStack(WearHomeRoute)

    AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        NavDisplay(
            backStack = backStack,
            sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
            entryProvider = entryProvider {
                entry<WearHomeRoute> {
                    WearHomeScreen(
                        uiState = uiState,
                        onOpenHighlights = { backStack.add(WearHighlightsRoute) },
                        onOpenCategory = { category -> backStack.add(WearSpecListRoute(category)) },
                        onOpenVisualTool = { tool -> backStack.add(WearVisualToolRoute(tool)) },
                        onSendToPhone = onSendToPhone,
                    )
                }
                entry<WearSpecListRoute> { route ->
                    WearSpecListScreen(
                        category = route.category,
                        entries = uiState.entriesFor(route.category),
                        onOpenDetail = { specId -> backStack.add(WearSpecDetailRoute(specId)) },
                    )
                }
                entry<WearSpecDetailRoute> { route ->
                    WearSpecDetailScreen(entry = uiState.findSpec(route.specId))
                }
                entry<WearHighlightsRoute> {
                    WearHighlightsScreen(uiState = uiState)
                }
                entry<WearVisualToolRoute> { route ->
                    WearVisualToolScreen(tool = route.tool)
                }
            },
        )

        WearHandoffOverlays(
            handoffState = uiState.handoffState,
            onInstallPhoneApp = onInstallPhoneApp,
            onDismiss = onDismissHandoff,
        )
    }
}

@Composable
fun WearHomeScreen(
    uiState: WearUiState,
    onOpenHighlights: () -> Unit,
    onOpenCategory: (SpecCategoryType) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit = {},
    onSendToPhone: () -> Unit,
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isLargeScreen = LocalConfiguration.current.screenWidthDp >= WearSpecCollector.WEAR_LARGE_SCREEN_BREAKPOINT_DP
    val isSending = uiState.handoffState is WearHandoffUiState.Sending
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = wearScrollIndicator(columnState, scrollCaptureInProgress),
        edgeButton = {
            WearSendEdgeButton(
                columnState = columnState,
                isSending = isSending,
                enabled = !isSending && uiState.entries.isNotEmpty(),
                onClick = onSendToPhone,
            )
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "home_header") {
                WearListTitleHeader(title = stringResource(CoreR.string.app_name), spec = transformationSpec)
            }
            val hasHighlights = uiState.highlights.funFact != null || uiState.highlights.highlights.isNotEmpty()
            item(key = "hero_card") {
                WearHeroSummaryCard(
                    uiState = uiState,
                    isLargeScreen = isLargeScreen,
                    hasHighlights = hasHighlights,
                    onClick = onOpenHighlights,
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = cardListModifier(transformationSpec),
                )
            }
            items(items = WEAR_CATEGORIES, key = { it.name }) { category ->
                WearCategoryButton(
                    category = category,
                    count = uiState.entriesFor(category).size,
                    transformationSpec = transformationSpec,
                    onClick = { onOpenCategory(category) },
                )
            }
            wearDisplayToolsItems(transformationSpec, onOpenVisualTool)
        }
    }
}

private fun androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope.wearDisplayToolsItems(
    transformationSpec: TransformationSpec,
    onOpenVisualTool: (VisualToolType) -> Unit,
) {
    item(key = "tools_header") {
        WearListTitleHeader(
            title = stringResource(CoreR.string.action_display_tools),
            spec = transformationSpec,
        )
    }
    items(items = VisualToolType.entries, key = { "tool_${it.name}" }) { tool ->
        WearVisualToolButton(
            tool = tool,
            transformationSpec = transformationSpec,
            onClick = { onOpenVisualTool(tool) },
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearVisualToolButton(
    tool: VisualToolType,
    transformationSpec: TransformationSpec,
    onClick: () -> Unit,
) {
    val icon = when (tool) {
        VisualToolType.GRID_CUTOUT_INSPECTOR -> ResCheckIcons.AspectRatio
        VisualToolType.UNIFORMITY_TEST -> ResCheckIcons.Contrast
        VisualToolType.REFRESH_RATE_TESTER -> ResCheckIcons.Bolt
        VisualToolType.SPEAKER_CHANNEL_TESTER -> ResCheckIcons.VolumeUp
    }
    FilledTonalButton(
        onClick = onClick,
        label = {
            Text(
                text = stringResource(tool.titleRes),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
        },
        transformation = SurfaceTransformation(transformationSpec),
        modifier = buttonListModifier(transformationSpec),
    )
}

@Composable
private fun WearSendEdgeButton(
    columnState: TransformingLazyColumnState,
    isSending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    EdgeButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.scrollable(
            columnState,
            orientation = Orientation.Vertical,
            reverseDirection = true,
            overscrollEffect = rememberOverscrollEffect(),
        ),
    ) {
        Text(
            text = stringResource(if (isSending) R.string.wear_sending else R.string.wear_send_to_phone),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearCategoryButton(
    category: SpecCategoryType,
    count: Int,
    transformationSpec: TransformationSpec,
    onClick: () -> Unit,
) {
    val labelText = if (category == SpecCategoryType.ALL) {
        stringResource(R.string.wear_all_specs)
    } else {
        stringResource(category.labelRes)
    }
    FilledTonalButton(
        onClick = onClick,
        label = {
            Text(text = labelText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        secondaryLabel = {
            Text(
                text = stringResource(R.string.wear_specs_count, count),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        icon = {
            Icon(
                imageVector = iconForCategory(category),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
        },
        transformation = SurfaceTransformation(transformationSpec),
        modifier = buttonListModifier(transformationSpec),
    )
}

@Suppress("LongParameterList")
@Composable
private fun WearHeroSummaryCard(
    uiState: WearUiState,
    isLargeScreen: Boolean,
    hasHighlights: Boolean,
    onClick: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
) {
    val logicalDp = uiState.specValue("screen_logical_size_dp")
        ?: "${uiState.snapshot.windowWidthDp}x${uiState.snapshot.windowHeightDp} dp"
    val resolutionPx = uiState.specValue("display_0_resolution_px")
    val densityShort = uiState.specValue("screen_density")?.substringBefore(" (")
    val wearTier = uiState.specValue("wear_size_tier")
    val totalRam = uiState.specValue("hw_total_ram")?.substringBefore(" (")
    val apiShort = stringResource(R.string.wear_api_short, Build.VERSION.SDK_INT)

    TitleCard(
        onClick = onClick,
        enabled = hasHighlights,
        title = {
            Text(
                text = uiState.highlights.modelName.ifBlank { Build.MODEL },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        transformation = transformation,
        modifier = modifier,
    ) {
        if (isLargeScreen) {
            WearHeroMetricLine(
                text = listOfNotNull(logicalDp, resolutionPx).joinToString(" · "),
                isPrimary = true,
            )
            WearHeroMetricLine(text = listOfNotNull(densityShort, wearTier).joinToString(" · "))
            WearHeroMetricLine(text = listOfNotNull(totalRam, apiShort).joinToString(" · "), isLabel = true)
        } else {
            WearHeroMetricLine(text = logicalDp, isPrimary = true)
            WearHeroMetricLine(text = listOfNotNull(densityShort, apiShort).joinToString(" · "), isLabel = true)
        }
        if (hasHighlights) {
            WearHeroHighlightsFooter()
        }
    }
}

@Composable
private fun WearHeroHighlightsFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = ResCheckIcons.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.wear_highlights_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = ResCheckIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun WearHeroMetricLine(
    text: String,
    isPrimary: Boolean = false,
    isLabel: Boolean = false,
) {
    Text(
        text = text,
        style = if (isLabel) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun WearSpecListScreen(
    category: SpecCategoryType,
    entries: List<SpecEntry>,
    onOpenDetail: (String) -> Unit,
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isLargeScreen = LocalConfiguration.current.screenWidthDp >= WearSpecCollector.WEAR_LARGE_SCREEN_BREAKPOINT_DP
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val titleText = if (category == SpecCategoryType.ALL) {
        stringResource(R.string.wear_all_specs)
    } else {
        stringResource(category.labelRes)
    }

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = wearScrollIndicator(columnState, scrollCaptureInProgress),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "list_header") {
                WearListTitleHeader(title = titleText, spec = transformationSpec)
            }
            if (entries.isEmpty()) {
                item(key = "empty") {
                    WearEmptySpecsCard(transformationSpec = transformationSpec)
                }
            } else {
                items(items = entries, key = { it.id }) { entry ->
                    WearSpecRowCard(
                        entry = entry,
                        showSectionSubtitle = isLargeScreen && category == SpecCategoryType.ALL,
                        isLargeScreen = isLargeScreen,
                        transformationSpec = transformationSpec,
                        onClick = { onOpenDetail(entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearSpecRowCard(
    entry: SpecEntry,
    showSectionSubtitle: Boolean,
    isLargeScreen: Boolean,
    transformationSpec: TransformationSpec,
    onClick: () -> Unit,
) {
    TitleCard(
        onClick = onClick,
        title = {
            Text(
                text = entry.key,
                maxLines = if (isLargeScreen) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        subtitle = if (showSectionSubtitle) {
            { Text(text = entry.sectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        transformation = SurfaceTransformation(transformationSpec),
        modifier = cardListModifier(transformationSpec),
    ) {
        Text(
            text = entry.value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = if (isLargeScreen) 3 else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WearSpecDetailScreen(entry: SpecEntry?) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val watchQualifiers = rememberWatchQualifiers(entry?.id)

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = wearScrollIndicator(columnState, scrollCaptureInProgress),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (entry == null) {
                item(key = "missing") { WearEmptySpecsCard(transformationSpec) }
                return@TransformingLazyColumn
            }
            item(key = "detail_header") {
                WearListTitleHeader(title = entry.key, spec = transformationSpec, maxLines = 2)
            }
            item(key = "detail_value") {
                WearSpecValueCard(entry = entry, transformationSpec = transformationSpec)
            }
            if (watchQualifiers.isNotEmpty()) {
                item(key = "detail_qualifiers") {
                    WearDetailInfoCard(
                        title = stringResource(CoreR.string.qualifiers_title),
                        body = watchQualifiers.joinToString("\n") { it.value },
                        transformationSpec = transformationSpec,
                        isMonospace = true,
                    )
                }
            }
            wearDetailTextItems(entry = entry, transformationSpec = transformationSpec)
        }
    }
}

@Composable
private fun rememberWatchQualifiers(entryId: String?) = LocalConfiguration.current.let { config ->
    remember(
        entryId,
        config.smallestScreenWidthDp,
        config.screenWidthDp,
        config.screenHeightDp,
        config.densityDpi,
        config.isScreenRound,
    ) {
        if (entryId != null && DpPxConverter.supportsResourceQualifiers(entryId)) {
            DpPxConverter.buildResourceQualifiers(
                smallestWidthDp = config.smallestScreenWidthDp,
                windowWidthDp = config.screenWidthDp,
                windowHeightDp = config.screenHeightDp,
                densityDpi = config.densityDpi,
                isWatch = true,
                isRoundScreen = config.isScreenRound,
            )
        } else {
            emptyList()
        }
    }
}

private fun androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope.wearDetailTextItems(
    entry: SpecEntry,
    transformationSpec: TransformationSpec,
) {
    if (entry.description.isNotBlank()) {
        item(key = "detail_desc") {
            WearDetailInfoCard(
                title = stringResource(CoreR.string.detail_what_it_means),
                body = entry.description,
                transformationSpec = transformationSpec,
            )
        }
    }
    val tip = entry.developerTip
    if (!tip.isNullOrBlank()) {
        item(key = "detail_tip") {
            WearDetailInfoCard(
                title = stringResource(CoreR.string.detail_developer_tip),
                body = tip,
                transformationSpec = transformationSpec,
            )
        }
    }
    val apiRef = entry.apiReference
    if (!apiRef.isNullOrBlank()) {
        item(key = "detail_api") {
            WearDetailInfoCard(
                title = stringResource(CoreR.string.detail_api_reference),
                body = apiRef,
                transformationSpec = transformationSpec,
                isMonospace = true,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransformingLazyColumnItemScope.WearSpecValueCard(
    entry: SpecEntry,
    transformationSpec: TransformationSpec,
) {
    Card(
        modifier = cardListModifier(transformationSpec),
        transformation = SurfaceTransformation(transformationSpec),
    ) {
        if (entry.chipValues.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                entry.chipValues.forEach { chip ->
                    Text(
                        text = chip,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            Text(
                text = entry.value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearDetailInfoCard(
    title: String,
    body: String,
    transformationSpec: TransformationSpec,
    isMonospace: Boolean = false,
) {
    TitleCard(
        onClick = {},
        enabled = false,
        title = { Text(text = title) },
        transformation = SurfaceTransformation(transformationSpec),
        modifier = cardListModifier(transformationSpec),
    ) {
        Text(
            text = body,
            style = if (isMonospace) {
                MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = if (isMonospace) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun WearHighlightsScreen(
    uiState: WearUiState,
    versionName: String = BuildConfig.VERSION_NAME,
    initialAnchorItemIndex: Int = -1,
) {
    val columnState = rememberTransformingLazyColumnState(initialAnchorItemIndex = initialAnchorItemIndex)
    val transformationSpec = rememberTransformationSpec()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = wearScrollIndicator(columnState, scrollCaptureInProgress),
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "highlights_header") {
                val title = uiState.highlights.modelName.ifBlank {
                    stringResource(R.string.wear_highlights_title)
                }
                WearListTitleHeader(title = title, spec = transformationSpec, maxLines = 2)
            }
            uiState.highlights.funFact?.let { fact ->
                item(key = "fun_fact") {
                    WearDetailInfoCard(
                        title = stringResource(CoreR.string.overview_fun_fact_label),
                        body = fact,
                        transformationSpec = transformationSpec,
                    )
                }
            }
            items(items = uiState.highlights.highlights, key = { it.title }) { highlight ->
                WearHighlightCard(highlight = highlight, transformationSpec = transformationSpec)
            }
            item(key = "app_version") {
                WearAppVersionCard(
                    versionText = stringResource(CoreR.string.app_version_full, versionName),
                    transformationSpec = transformationSpec,
                )
            }
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearAppVersionCard(
    versionText: String,
    transformationSpec: TransformationSpec,
) {
    OutlinedCard(
        modifier = cardListModifier(transformationSpec),
        transformation = SurfaceTransformation(transformationSpec),
    ) {
        Text(
            text = versionText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearHighlightCard(
    highlight: DeviceHighlight,
    transformationSpec: TransformationSpec,
) {
    TitleCard(
        onClick = {},
        enabled = false,
        title = { Text(text = highlight.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        transformation = SurfaceTransformation(transformationSpec),
        modifier = cardListModifier(transformationSpec),
    ) {
        Text(
            text = highlight.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearListTitleHeader(
    title: String,
    spec: TransformationSpec,
    maxLines: Int = 1,
) {
    ListHeader(
        modifier = Modifier
            .minimumVerticalContentPadding(
                ListHeaderDefaults.minimumTopListContentPadding,
                ListHeaderDefaults.minimumBottomListContentPadding,
            )
            .transformedHeight(this, spec),
        transformation = SurfaceTransformation(spec),
    ) {
        Text(text = title, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearEmptySpecsCard(transformationSpec: TransformationSpec) {
    Card(
        modifier = cardListModifier(transformationSpec),
        transformation = SurfaceTransformation(transformationSpec),
    ) {
        Text(
            text = stringResource(R.string.wear_no_specs),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun WearHandoffOverlays(
    handoffState: WearHandoffUiState,
    onInstallPhoneApp: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val openOnPhoneText = stringResource(R.string.wear_opened_on_phone)
    val openOnPhoneStyle = OpenOnPhoneDialogDefaults.curvedTextStyle
    OpenOnPhoneDialog(
        visible = handoffState is WearHandoffUiState.OpenedOnPhone,
        onDismissRequest = onDismiss,
        curvedText = { openOnPhoneDialogCurvedText(text = openOnPhoneText, style = openOnPhoneStyle) },
    )

    val missingState = handoffState as? WearHandoffUiState.PhoneAppMissing
    AlertDialog(
        visible = missingState != null,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = ResCheckIcons.SendToMobile,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = stringResource(R.string.wear_phone_app_missing_title)) },
        text = { Text(text = stringResource(R.string.wear_phone_app_missing_message)) },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(onClick = { onInstallPhoneApp(missingState?.targetNodeId) })
        },
        dismissButton = {
            AlertDialogDefaults.DismissButton(onClick = onDismiss)
        },
    )

    val failureText = when (handoffState) {
        WearHandoffUiState.NoPhoneConnected -> stringResource(R.string.wear_no_phone_connected)
        WearHandoffUiState.Error -> stringResource(R.string.wear_send_failed)
        else -> ""
    }
    val failureStyle = ConfirmationDialogDefaults.curvedTextStyle
    FailureConfirmationDialog(
        visible = handoffState is WearHandoffUiState.NoPhoneConnected || handoffState is WearHandoffUiState.Error,
        onDismissRequest = onDismiss,
        curvedText = { confirmationDialogCurvedText(text = failureText, style = failureStyle) },
    )
}

private fun wearScrollIndicator(
    columnState: TransformingLazyColumnState,
    scrollCaptureInProgress: Boolean,
): (@Composable BoxScope.() -> Unit)? = if (!scrollCaptureInProgress) {
    { ScrollIndicator(state = columnState) }
} else {
    null
}

@Composable
private fun TransformingLazyColumnItemScope.cardListModifier(spec: TransformationSpec): Modifier = Modifier
    .fillMaxWidth()
    .transformedHeight(this, spec)
    .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)

@Composable
private fun TransformingLazyColumnItemScope.buttonListModifier(spec: TransformationSpec): Modifier = Modifier
    .fillMaxWidth()
    .transformedHeight(this, spec)
    .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)

private fun iconForCategory(category: SpecCategoryType): ImageVector = when (category) {
    SpecCategoryType.ALL -> ResCheckIcons.Apps
    SpecCategoryType.DEVICE -> ResCheckIcons.Watch
    SpecCategoryType.DISPLAY -> ResCheckIcons.Monitor
    SpecCategoryType.SCREEN -> ResCheckIcons.AspectRatio
    SpecCategoryType.HARDWARE -> ResCheckIcons.Memory
}
