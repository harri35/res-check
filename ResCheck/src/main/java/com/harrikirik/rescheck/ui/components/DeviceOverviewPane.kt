@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.BuildConfig
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.DeviceOverviewHighlights
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.SpecValueTextStyle
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer

@Immutable
data class OverviewConnectActions(
    val onEmailDeveloper: (String, String) -> Unit = { _, _ -> },
    val onShareToSocial: (String, String, String) -> Unit = { _, _, _ -> },
    val onOpenUrl: (String) -> Unit = {},
)

@Suppress("LongParameterList")
@Composable
fun DeviceOverviewPane(
    entries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    onCopyAll: () -> Unit,
    onExportMarkdown: () -> Unit,
    onPrint: () -> Unit,
    onOpenNewWindow: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenVisualTool: (VisualToolType) -> Unit = {},
    onOpenDpPxConverter: (() -> Unit)? = null,
    connectActions: OverviewConnectActions = OverviewConnectActions(),
    appVersionName: String = BuildConfig.VERSION_NAME,
    supportSlot: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(24.dp),
) {
    val context = LocalContext.current
    val highlights = remember(entries, snapshot) {
        DeviceHighlightsAnalyzer.analyze(context, entries, snapshot)
    }
    val apiLabel = remember(entries) {
        entries.firstOrNull { it.id == "device_api_level" }?.value ?: Build.VERSION.RELEASE
    }

    if (showBackButton) {
        OverviewPhoneScaffold(
            onBack = onBack,
            modifier = modifier,
        ) { phonePadding, bodyModifier ->
            DeviceOverviewBody(
                entries = entries,
                snapshot = snapshot,
                highlights = highlights,
                apiLabel = apiLabel,
                onCopyAll = onCopyAll,
                onExportMarkdown = onExportMarkdown,
                onPrint = onPrint,
                onOpenNewWindow = onOpenNewWindow,
                onOpenVisualTool = onOpenVisualTool,
                onOpenDpPxConverter = onOpenDpPxConverter,
                connectActions = connectActions,
                appVersionName = appVersionName,
                supportSlot = supportSlot,
                contentPadding = phonePadding,
                modifier = bodyModifier,
            )
        }
    } else {
        DeviceOverviewBody(
            entries = entries,
            snapshot = snapshot,
            highlights = highlights,
            apiLabel = apiLabel,
            onCopyAll = onCopyAll,
            onExportMarkdown = onExportMarkdown,
            onPrint = onPrint,
            onOpenNewWindow = onOpenNewWindow,
            onOpenVisualTool = onOpenVisualTool,
            onOpenDpPxConverter = onOpenDpPxConverter,
            connectActions = connectActions,
            appVersionName = appVersionName,
            supportSlot = supportSlot,
            contentPadding = contentPadding,
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewPhoneScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues, Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_overview_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(minWidth = MIN_TOUCH_DP, minHeight = MIN_TOUCH_DP),
                    ) {
                        Icon(
                            imageVector = ResCheckIcons.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val phonePadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection) + PHONE_HORIZONTAL_PADDING,
            top = innerPadding.calculateTopPadding() + PHONE_VERTICAL_PADDING,
            end = innerPadding.calculateEndPadding(layoutDirection) + PHONE_HORIZONTAL_PADDING,
            bottom = innerPadding.calculateBottomPadding() + PHONE_VERTICAL_PADDING,
        )
        content(phonePadding, Modifier.fillMaxSize().consumeWindowInsets(innerPadding))
    }
}

@Suppress("LongParameterList")
@Composable
private fun DeviceOverviewBody(
    entries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    highlights: DeviceOverviewHighlights,
    apiLabel: String,
    onCopyAll: () -> Unit,
    onExportMarkdown: () -> Unit,
    onPrint: () -> Unit,
    onOpenNewWindow: () -> Unit,
    onOpenVisualTool: (VisualToolType) -> Unit,
    onOpenDpPxConverter: (() -> Unit)?,
    connectActions: OverviewConnectActions,
    appVersionName: String,
    supportSlot: (@Composable () -> Unit)?,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val densityEntry = remember(entries) { entries.firstOrNull { it.id == "screen_density" } }
    val resolutionEntry = remember(entries) { entries.firstOrNull { it.id == "display_0_resolution_px" } }
    val (shareDeviceName, emailOsSummary) = remember(context, entries, highlights.modelName) {
        resolveShareDeviceInfo(context, entries, highlights.modelName)
    }
    val densityLabel = formatDensityOverviewLabel(densityEntry)

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = MAX_OVERVIEW_WIDTH),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OverviewHeaderAndHighlightsCard(
                    highlights = highlights,
                    apiLabel = apiLabel,
                    resolution = resolutionEntry?.value.orEmpty(),
                    densityLabel = densityLabel,
                    displayCount = snapshot.displayCount,
                )

                LiveWindowMonitorCard(snapshot = snapshot)

                InteractiveDisplayToolsCard(
                    onOpenVisualTool = onOpenVisualTool,
                    onOpenDpPxConverter = onOpenDpPxConverter,
                )

                QuickActionsCard(
                    onCopyAll = onCopyAll,
                    onExportMarkdown = onExportMarkdown,
                    onPrint = onPrint,
                    onOpenNewWindow = onOpenNewWindow,
                )

                AboutResCheckCard(
                    appVersionName = appVersionName,
                    onOpenUrl = connectActions.onOpenUrl,
                )

                DeveloperConnectCard(
                    highlights = highlights,
                    deviceName = shareDeviceName,
                    osSummary = emailOsSummary,
                    connectActions = connectActions,
                )

                supportSlot?.invoke()
            }
        }

        AdaptiveVerticalScrollbar(
            scrollableState = scrollState,
            contentPadding = contentPadding,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

private fun formatDensityOverviewLabel(densityEntry: SpecEntry?): String =
    if (densityEntry?.densityBucket != null && densityEntry.densityDpi != null) {
        "${densityEntry.densityBucket} · ${densityEntry.densityDpi} dpi"
    } else {
        ""
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewHeaderAndHighlightsCard(
    highlights: DeviceOverviewHighlights,
    apiLabel: String,
    resolution: String,
    densityLabel: String,
    displayCount: Int,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.detail_overview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = highlights.modelName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverviewBadge(apiLabel)
                    if (resolution.isNotEmpty()) {
                        OverviewBadge(resolution)
                    }
                    if (densityLabel.isNotEmpty()) {
                        OverviewBadge(densityLabel)
                    }
                    OverviewBadge(stringResource(R.string.detail_active_displays, displayCount))
                }
            }

            val funFact = highlights.funFact
            if (!funFact.isNullOrBlank()) {
                FunFactSpotlightBanner(funFact = funFact)
            }

            if (highlights.highlights.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.overview_cool_section_title, highlights.modelName),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    highlights.highlights.forEach { item ->
                        DeviceHighlightRow(highlight = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun FunFactSpotlightBanner(funFact: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = ResCheckIcons.AutoAwesome,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.overview_fun_fact_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = funFact,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
internal fun DeviceHighlightRow(highlight: DeviceHighlight) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(
                imageVector = iconForHighlight(highlight.category),
                contentDescription = null,
                modifier = Modifier
                    .padding(8.dp)
                    .size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = highlight.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = highlight.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LiveWindowMonitorCard(snapshot: LiveEnvironmentSnapshot) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_live_window_monitor),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.text_window_size_dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${snapshot.windowWidthDp} × ${snapshot.windowHeightDp} dp",
                        style = SpecValueTextStyle,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.text_window_size_class),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${snapshot.widthSizeClass} × ${snapshot.heightSizeClass}",
                        style = SpecValueTextStyle,
                    )
                }
            }
            Text(
                text = "${stringResource(R.string.text_foldable_posture)}: ${stringResource(snapshot.foldablePosture.labelRes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WindowSizeClassVisualizer(widthDp = snapshot.windowWidthDp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveDisplayToolsCard(
    onOpenVisualTool: (VisualToolType) -> Unit,
    onOpenDpPxConverter: (() -> Unit)?,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_display_tools_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.sheet_display_tools_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VisualToolType.entries.forEachIndexed { index, tool ->
                    QuickActionButton(
                        icon = iconForVisualTool(tool),
                        label = stringResource(tool.titleRes),
                        onClick = { onOpenVisualTool(tool) },
                        primary = index == 0,
                    )
                }
                if (onOpenDpPxConverter != null) {
                    QuickActionButton(
                        icon = ResCheckIcons.GridView,
                        label = stringResource(R.string.converter_title),
                        onClick = onOpenDpPxConverter,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsCard(
    onCopyAll: () -> Unit,
    onExportMarkdown: () -> Unit,
    onPrint: () -> Unit,
    onOpenNewWindow: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_quick_actions),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickActionButton(
                    icon = ResCheckIcons.ContentCopy,
                    label = stringResource(R.string.action_copy_all),
                    onClick = onCopyAll,
                    primary = true,
                )
                QuickActionButton(
                    icon = ResCheckIcons.Download,
                    label = stringResource(R.string.action_export),
                    onClick = onExportMarkdown,
                )
                QuickActionButton(
                    icon = ResCheckIcons.Print,
                    label = stringResource(R.string.action_print),
                    onClick = onPrint,
                )
                QuickActionButton(
                    icon = ResCheckIcons.OpenInNew,
                    label = stringResource(R.string.action_new_window),
                    onClick = onOpenNewWindow,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = ResCheckIcons.Keyboard,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.detail_shortcuts_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun AboutResCheckCard(
    appVersionName: String,
    onOpenUrl: (String) -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.overview_about_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.overview_about_version, appVersionName),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.overview_about_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            QuickActionButton(
                icon = ResCheckIcons.Public,
                label = stringResource(R.string.action_about_story_website),
                onClick = { onOpenUrl(DeviceHighlightsAnalyzer.PROJECT_WEBSITE_URL) },
                primary = true,
            )
        }
    }
}

private fun resolveShareDeviceInfo(
    context: Context,
    entries: List<SpecEntry>,
    modelName: String,
): Pair<String, String> {
    val deviceName = DeviceHighlightsAnalyzer.formatEmailDeviceName(
        manufacturer = entries.firstOrNull { it.id == "device_manufacturer" }?.value ?: Build.MANUFACTURER,
        modelName = modelName,
    )
    val osSummary = DeviceHighlightsAnalyzer.formatEmailOsSummary(
        context = context,
        releaseOrCodename = entries.firstOrNull { it.id == "device_build_version" }?.value ?: Build.VERSION.RELEASE,
        sdkInt = Build.VERSION.SDK_INT,
    )
    return deviceName to osSummary
}

@Composable
private fun DeveloperConnectCard(
    highlights: DeviceOverviewHighlights,
    deviceName: String,
    osSummary: String,
    connectActions: OverviewConnectActions,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.overview_connect_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.overview_connect_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DeveloperShareActionsRow(
                highlights = highlights,
                deviceName = deviceName,
                osSummary = osSummary,
                connectActions = connectActions,
            )
            DeveloperProfileLinksRow(onOpenUrl = connectActions.onOpenUrl)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeveloperShareActionsRow(
    highlights: DeviceOverviewHighlights,
    deviceName: String,
    osSummary: String,
    connectActions: OverviewConnectActions,
) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickActionButton(
            icon = ResCheckIcons.Mail,
            label = stringResource(R.string.action_email_developer),
            onClick = {
                val subject = DeviceHighlightsAnalyzer.buildDeveloperEmailSubject(context, deviceName)
                val body = DeviceHighlightsAnalyzer.buildDeveloperEmailBody(
                    context = context,
                    highlights = highlights,
                    osSummary = osSummary,
                    deviceName = deviceName,
                )
                connectActions.onEmailDeveloper(subject, body)
            },
            primary = true,
        )
        QuickActionButton(
            icon = ResCheckIcons.Public,
            label = stringResource(R.string.action_share_threads),
            onClick = {
                val text = DeviceHighlightsAnalyzer.buildSocialShareText(
                    context = context,
                    highlights = highlights,
                    mentionHandle = DeviceHighlightsAnalyzer.THREADS_HANDLE,
                    deviceName = deviceName,
                )
                connectActions.onShareToSocial("Threads", DeviceHighlightsAnalyzer.buildThreadsComposeUrl(text), text)
            },
        )
        QuickActionButton(
            icon = ResCheckIcons.Public,
            label = stringResource(R.string.action_share_bluesky),
            onClick = {
                val text = DeviceHighlightsAnalyzer.buildSocialShareText(
                    context = context,
                    highlights = highlights,
                    mentionHandle = DeviceHighlightsAnalyzer.BLUESKY_HANDLE,
                    deviceName = deviceName,
                )
                connectActions.onShareToSocial("Bluesky", DeviceHighlightsAnalyzer.buildBlueskyComposeUrl(text), text)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeveloperProfileLinksRow(onOpenUrl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.overview_follow_profiles),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AssistChip(
                onClick = { onOpenUrl(DeviceHighlightsAnalyzer.THREADS_PROFILE_URL) },
                label = { Text(stringResource(R.string.social_profile_threads)) },
                leadingIcon = {
                    Icon(ResCheckIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            )
            AssistChip(
                onClick = { onOpenUrl(DeviceHighlightsAnalyzer.BLUESKY_PROFILE_URL) },
                label = { Text(stringResource(R.string.social_profile_bluesky)) },
                leadingIcon = {
                    Icon(ResCheckIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val buttonModifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
    if (primary) {
        FilledTonalButton(onClick = onClick, modifier = buttonModifier) { content() }
    } else {
        OutlinedButton(onClick = onClick, modifier = buttonModifier) { content() }
    }
}

@Composable
private fun OverviewBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

private val HIGHLIGHT_ICONS: Map<HighlightCategory, ImageVector> by lazy {
    mapOf(
        HighlightCategory.XR_SPATIAL to ResCheckIcons.ViewInAr,
        HighlightCategory.WEAR_DEVICE to ResCheckIcons.Watch,
        HighlightCategory.REFRESH_RATE to ResCheckIcons.Bolt,
        HighlightCategory.HDR_COLOR to ResCheckIcons.AutoAwesome,
        HighlightCategory.VIDEO_PLAYBACK to ResCheckIcons.MovieInfo,
        HighlightCategory.CAMERA_SYSTEM to ResCheckIcons.Camera,
        HighlightCategory.AUDIO to ResCheckIcons.AutoAwesome,
        HighlightCategory.DISPLAY_CLARITY to ResCheckIcons.Monitor,
        HighlightCategory.FORM_FACTOR to ResCheckIcons.AspectRatio,
        HighlightCategory.ANDROID_VERSION to ResCheckIcons.Verified,
        HighlightCategory.SYSTEM_RAM to ResCheckIcons.Memory,
        HighlightCategory.MEMORY_HEADROOM to ResCheckIcons.Memory,
        HighlightCategory.MODERN_ARCHITECTURE to ResCheckIcons.Bolt,
        HighlightCategory.ADAPTIVE_MODES to ResCheckIcons.Monitor,
        HighlightCategory.COMPACT_ERGONOMICS to ResCheckIcons.Smartphone,
        HighlightCategory.LOW_RAM_EFFICIENCY to ResCheckIcons.CheckCircle,
        HighlightCategory.RELIABLE_COMPANION to ResCheckIcons.Verified,
    )
}

private fun iconForHighlight(category: HighlightCategory): ImageVector =
    HIGHLIGHT_ICONS[category] ?: ResCheckIcons.Verified

private val MAX_OVERVIEW_WIDTH = 720.dp
private val MIN_TOUCH_DP = 48.dp
private val PHONE_HORIZONTAL_PADDING = 16.dp
private val PHONE_VERTICAL_PADDING = 16.dp
