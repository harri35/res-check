package com.harrikirik.rescheck.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.model.recommendedVisualToolForSpec
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.ApiCodeTextStyle
import com.harrikirik.rescheck.ui.theme.SpecDetailValueTextStyle
import com.harrikirik.rescheck.ui.tools.isTelevisionDevice
import com.harrikirik.rescheck.util.DpPxConverter

@Suppress("LongParameterList")
@Composable
fun SpecDetailPane(
    entry: SpecEntry,
    relatedEntries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onSelectRelated: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenVisualTool: (VisualToolType) -> Unit = {},
    onOpenDisplaySettings: (() -> Unit)? = null,
    focusConverterToken: Int = 0,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            SpecDetailTopBar(
                title = entry.key,
                showBackButton = showBackButton,
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        SpecDetailBody(
            entry = entry,
            relatedEntries = relatedEntries,
            snapshot = snapshot,
            contentPadding = innerPadding,
            onCopyText = onCopyText,
            onShareText = onShareText,
            onSelectRelated = onSelectRelated,
            onOpenVisualTool = onOpenVisualTool,
            onOpenDisplaySettings = onOpenDisplaySettings,
            focusConverterToken = focusConverterToken,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecDetailTopBar(
    title: String,
    showBackButton: Boolean,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            if (showBackButton) {
                ResCheckTooltip(text = stringResource(R.string.cd_back)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = ResCheckIcons.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@Suppress("LongParameterList")
@Composable
private fun SpecDetailBody(
    entry: SpecEntry,
    relatedEntries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    contentPadding: PaddingValues,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onSelectRelated: (String) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
    onOpenDisplaySettings: (() -> Unit)?,
    focusConverterToken: Int,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(entry.id, focusConverterToken) {
        if (focusConverterToken == 0) {
            scrollState.scrollTo(0)
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    val paddedContent = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
        top = contentPadding.calculateTopPadding() + 16.dp,
        end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
    )

    Box(modifier = Modifier.fillMaxSize().consumeWindowInsets(contentPadding)) {
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(paddedContent),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DetailCardsColumn(
                    entry = entry,
                    relatedEntries = relatedEntries,
                    snapshot = snapshot,
                    onCopyText = onCopyText,
                    onShareText = onShareText,
                    onSelectRelated = onSelectRelated,
                    onOpenVisualTool = onOpenVisualTool,
                    onOpenDisplaySettings = onOpenDisplaySettings,
                    focusConverterToken = focusConverterToken,
                )
            }
        }

        AdaptiveVerticalScrollbar(
            scrollableState = scrollState,
            contentPadding = contentPadding,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun DetailCardsColumn(
    entry: SpecEntry,
    relatedEntries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onSelectRelated: (String) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
    onOpenDisplaySettings: (() -> Unit)?,
    focusConverterToken: Int,
) {
    val context = LocalContext.current
    val isTelevision = remember(context) { context.isTelevisionDevice() }
    val effectiveDisplaySettings = if (isTelevision) null else onOpenDisplaySettings

    Column(
        modifier = Modifier.widthIn(max = MAX_DETAIL_WIDTH),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DetailValueCard(
            entry = entry,
            onCopyText = onCopyText,
            onShareText = onShareText,
            onOpenVisualTool = onOpenVisualTool,
        )

        if (entry.visualKind != SpecVisualKind.NONE) {
            DetailVisualizerCard(
                entry = entry,
                snapshot = snapshot,
                onOpenDisplaySettings = effectiveDisplaySettings,
            )
        }

        DetailInteractiveToolsSection(
            entry = entry,
            isTelevision = isTelevision,
            onCopyText = onCopyText,
            onOpenDisplaySettings = effectiveDisplaySettings,
            focusConverterToken = focusConverterToken,
        )

        DetailDescriptionCard(entry = entry)

        val apiReference = entry.apiReference
        if (!apiReference.isNullOrBlank()) {
            DetailApiReferenceCard(
                apiReference = apiReference,
                onCopy = { onCopyText(apiReference) },
            )
        }

        if (relatedEntries.isNotEmpty()) {
            RelatedSpecsCard(
                relatedEntries = relatedEntries,
                onSelectRelated = onSelectRelated,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailValueCard(
    entry: SpecEntry,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = entry.sectionTitle,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                text = entry.key,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = entry.value,
                style = SpecDetailValueTextStyle,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.pointerHoverIcon(PointerIcon.Text),
            )
            DetailValueActions(
                entry = entry,
                onCopyText = onCopyText,
                onShareText = onShareText,
                onOpenVisualTool = onOpenVisualTool,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailValueActions(
    entry: SpecEntry,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
) {
    val recommendedTool = recommendedVisualToolForSpec(entry.id)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (recommendedTool != null) {
            FilledTonalButton(
                onClick = { onOpenVisualTool(recommendedTool) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(iconForVisualTool(recommendedTool), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(recommendedTool.detailCtaRes))
            }
        }
        FilledTonalButton(
            onClick = { onCopyText(entry.value) },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(ResCheckIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.action_copy_value))
        }
        OutlinedButton(
            onClick = { onCopyText(entry.toPrintablePair()) },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        ) {
            Text(stringResource(R.string.action_copy_pair))
        }
        OutlinedButton(
            onClick = { onShareText(entry.toPrintablePair()) },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(ResCheckIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.cd_share))
        }
    }
}

@Composable
private fun DetailVisualizerCard(
    entry: SpecEntry,
    snapshot: LiveEnvironmentSnapshot,
    onOpenDisplaySettings: (() -> Unit)?,
) {
    val titleRes = if (entry.visualKind == SpecVisualKind.RESOLUTION_EXPLAINER) {
        R.string.res_explainer_title
    } else {
        R.string.detail_visual_breakdown
    }
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
            )
            SpecVisualizerSection(
                entry = entry,
                snapshot = snapshot,
                onOpenDisplaySettings = onOpenDisplaySettings,
            )
        }
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
private fun DetailInteractiveToolsSection(
    entry: SpecEntry,
    isTelevision: Boolean,
    onCopyText: (String) -> Unit,
    onOpenDisplaySettings: (() -> Unit)?,
    focusConverterToken: Int,
) {
    val secondaryExplainer = entry.resolutionExplainer
    if (secondaryExplainer != null && entry.visualKind != SpecVisualKind.RESOLUTION_EXPLAINER) {
        ElevatedCard(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.res_explainer_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                ResolutionExplainerSection(
                    detail = secondaryExplainer,
                    onOpenDisplaySettings = onOpenDisplaySettings,
                )
            }
        }
    }

    if (DpPxConverter.supportsDpPxConverter(entry.id)) {
        DetailConverterToolBlock(
            entryId = entry.id,
            isTelevision = isTelevision,
            focusConverterToken = focusConverterToken,
            onCopyText = onCopyText,
        )
    }

    if (DpPxConverter.supportsResourceQualifiers(entry.id)) {
        val configuration = LocalConfiguration.current
        val qualifiers = remember(
            configuration.smallestScreenWidthDp,
            configuration.screenWidthDp,
            configuration.screenHeightDp,
            configuration.densityDpi,
            isTelevision,
        ) {
            DpPxConverter.buildResourceQualifiers(
                smallestWidthDp = configuration.smallestScreenWidthDp,
                windowWidthDp = configuration.screenWidthDp,
                windowHeightDp = configuration.screenHeightDp,
                densityDpi = configuration.densityDpi,
                isTelevision = isTelevision,
            )
        }
        ResourceQualifiersCard(
            qualifiers = qualifiers,
            onCopyText = if (isTelevision) null else onCopyText,
        )
    }
}

@Composable
private fun DetailConverterToolBlock(
    entryId: String,
    isTelevision: Boolean,
    focusConverterToken: Int,
    onCopyText: (String) -> Unit,
) {
    val converterBringIntoView = remember { BringIntoViewRequester() }
    var lastFocusedToken by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(entryId, focusConverterToken) {
        if (focusConverterToken > 0 && focusConverterToken != lastFocusedToken) {
            lastFocusedToken = focusConverterToken
            withFrameNanos { }
            converterBringIntoView.bringIntoView()
        }
    }
    val converterModifier = Modifier.bringIntoViewRequester(converterBringIntoView)
    if (isTelevision) {
        DpPxReadOnlyReferenceCard(
            density = LocalDensity.current.density,
            modifier = converterModifier,
        )
    } else {
        DpPxConverterCard(
            initialDirection = DpPxConverter.defaultDirectionForSpec(entryId),
            onCopyText = onCopyText,
            modifier = converterModifier,
        )
    }
}

@Composable
private fun DetailDescriptionCard(entry: SpecEntry) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = ResCheckIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.detail_what_it_means),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.pointerHoverIcon(PointerIcon.Text),
            )
            if (!entry.developerTip.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_developer_tip),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        val developerTip = entry.developerTip.orEmpty()
                        Text(
                            text = developerTip,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailApiReferenceCard(
    apiReference: String,
    onCopy: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.detail_api_reference),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                ResCheckTooltip(text = stringResource(R.string.action_copy_value)) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = ResCheckIcons.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_item, apiReference),
                        )
                    }
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = apiReference,
                    style = ApiCodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(12.dp)
                        .pointerHoverIcon(PointerIcon.Text),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelatedSpecsCard(
    relatedEntries: List<SpecEntry>,
    onSelectRelated: (String) -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_related_specs),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                relatedEntries.forEach { related ->
                    AssistChip(
                        onClick = { onSelectRelated(related.id) },
                        label = { Text(related.key) },
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

private val MAX_DETAIL_WIDTH = 720.dp
