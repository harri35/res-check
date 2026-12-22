@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.wear.WatchReportPayload
import com.harrikirik.rescheck.core.R as CoreR

@Immutable
data class WatchReportActions(
    val onShare: (WatchReportPayload) -> Unit,
    val onCopy: (WatchReportPayload) -> Unit,
    val onExport: (ExportFormat, WatchReportPayload) -> Unit,
    val onDismiss: () -> Unit,
)

@Composable
fun WatchReportDialog(
    payload: WatchReportPayload?,
    isLoading: Boolean,
    actions: WatchReportActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        icon = {
            Icon(
                imageVector = ResCheckIcons.Watch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = if (payload != null) {
                    stringResource(R.string.watch_report_title, payload.watchModel)
                } else {
                    stringResource(R.string.watch_report_subtitle)
                },
            )
        },
        text = {
            WatchReportDialogContent(
                payload = payload,
                isLoading = isLoading,
                actions = actions,
            )
        },
        confirmButton = {
            TextButton(onClick = actions.onDismiss) {
                Text(text = stringResource(R.string.watch_report_dismiss))
            }
        },
    )
}

@Composable
private fun WatchReportDialogContent(
    payload: WatchReportPayload?,
    isLoading: Boolean,
    actions: WatchReportActions,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            isLoading && payload == null -> WatchReportLoadingState()
            payload == null -> Text(
                text = stringResource(R.string.watch_report_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> WatchReportPayloadBody(payload = payload, actions = actions)
        }
    }
}

@Composable
private fun WatchReportLoadingState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
        Text(
            text = stringResource(R.string.watch_report_loading),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchReportPayloadBody(
    payload: WatchReportPayload,
    actions: WatchReportActions,
) {
    Text(
        text = stringResource(R.string.watch_report_subtitle),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp),
    ) {
        Text(
            text = payload.plainText,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        )
    }
    Spacer(modifier = Modifier.height(2.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = { actions.onShare(payload) }) {
            Text(text = stringResource(CoreR.string.cd_share))
        }
        FilledTonalButton(onClick = { actions.onCopy(payload) }) {
            Text(text = stringResource(CoreR.string.action_copy_all))
        }
        OutlinedButton(onClick = { actions.onExport(ExportFormat.MARKDOWN, payload) }) {
            Text(text = stringResource(CoreR.string.action_export_md))
        }
        if (payload.json.isNotBlank()) {
            OutlinedButton(onClick = { actions.onExport(ExportFormat.JSON, payload) }) {
                Text(text = stringResource(CoreR.string.action_export_json))
            }
        }
    }
}
