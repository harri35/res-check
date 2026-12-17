package com.harrikirik.rescheck.ui.components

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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.SpecValueTextStyle

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceOverviewPane(
    entries: List<SpecEntry>,
    snapshot: LiveEnvironmentSnapshot,
    onCopyAll: () -> Unit,
    onExportMarkdown: () -> Unit,
    onPrint: () -> Unit,
    onOpenNewWindow: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(24.dp),
) {
    val scrollState = rememberScrollState()
    val densityEntry = entries.firstOrNull { it.id == "screen_density" }
    val resolutionEntry = entries.firstOrNull { it.id == "display_0_resolution_px" }
    val apiEntry = entries.firstOrNull { it.id == "device_api_level" }

    Box(
        modifier = modifier
            .fillMaxSize()
            .consumeWindowInsets(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val modelName = entries.firstOrNull { it.id == "device_model" }?.value?.takeIf { it.isNotBlank() } ?: Build.MODEL
            val densityLabel = if (densityEntry?.densityBucket != null && densityEntry.densityDpi != null) {
                "${densityEntry.densityBucket} · ${densityEntry.densityDpi} dpi"
            } else {
                ""
            }
            Column(
                modifier = Modifier.widthIn(max = MAX_OVERVIEW_WIDTH),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OverviewHeaderCard(
                    modelName = modelName,
                    apiLabel = apiEntry?.value ?: Build.VERSION.RELEASE,
                    resolution = resolutionEntry?.value.orEmpty(),
                    densityLabel = densityLabel,
                    displayCount = snapshot.displayCount,
                )

                LiveWindowMonitorCard(snapshot = snapshot)

                QuickActionsCard(
                    onCopyAll = onCopyAll,
                    onExportMarkdown = onExportMarkdown,
                    onPrint = onPrint,
                    onOpenNewWindow = onOpenNewWindow,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewHeaderCard(
    modelName: String,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_overview_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = modelName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.detail_overview_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewBadge(text = apiLabel)
                if (resolution.isNotEmpty()) {
                    OverviewBadge(text = resolution)
                }
                if (densityLabel.isNotEmpty()) {
                    OverviewBadge(text = densityLabel)
                }
                OverviewBadge(text = stringResource(R.string.detail_active_displays, displayCount))
            }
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

private val MAX_OVERVIEW_WIDTH = 720.dp
