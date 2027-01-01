@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.ui.icons.ResCheckIcons

fun iconForVisualTool(tool: VisualToolType): ImageVector = when (tool) {
    VisualToolType.GRID_CUTOUT_INSPECTOR -> ResCheckIcons.AspectRatio
    VisualToolType.UNIFORMITY_TEST -> ResCheckIcons.Contrast
    VisualToolType.REFRESH_RATE_TESTER -> ResCheckIcons.Bolt
    VisualToolType.SPEAKER_CHANNEL_TESTER -> ResCheckIcons.VolumeUp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayToolsBottomSheet(
    onSelectTool: (VisualToolType) -> Unit,
    onDismiss: () -> Unit,
    onOpenDpPxConverter: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        DisplayToolsSheetContent(
            onSelectTool = { tool ->
                onDismiss()
                onSelectTool(tool)
            },
            onOpenDpPxConverter = onOpenDpPxConverter?.let { openConverter ->
                {
                    onDismiss()
                    openConverter()
                }
            },
        )
    }
}

@Composable
fun DisplayToolsSheetContent(
    onSelectTool: (VisualToolType) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDpPxConverter: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.sheet_display_tools_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.sheet_display_tools_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VisualToolType.entries.forEach { tool ->
            DisplayToolSheetItem(
                icon = iconForVisualTool(tool),
                title = stringResource(tool.titleRes),
                subtitle = stringResource(tool.subtitleRes),
                onClick = { onSelectTool(tool) },
            )
        }
        if (onOpenDpPxConverter != null) {
            DisplayToolSheetItem(
                icon = ResCheckIcons.GridView,
                title = stringResource(R.string.converter_title),
                subtitle = stringResource(R.string.tool_converter_subtitle),
                onClick = onOpenDpPxConverter,
            )
        }
    }
}

@Composable
private fun DisplayToolSheetItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 64.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = ResCheckIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportOptionsBottomSheet(
    onExport: (ExportFormat) -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit,
    onExportQaDiagnostics: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        ExportOptionsSheetContent(
            onExport = { format ->
                onDismiss()
                onExport(format)
            },
            onPrint = {
                onDismiss()
                onPrint()
            },
            onExportQaDiagnostics = onExportQaDiagnostics?.let { exportQa ->
                {
                    onDismiss()
                    exportQa()
                }
            },
        )
    }
}

@Composable
private fun ExportOptionsSheetContent(
    onExport: (ExportFormat) -> Unit,
    onPrint: () -> Unit,
    onExportQaDiagnostics: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.sheet_export_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        SheetActionRow(
            icon = ResCheckIcons.Download,
            label = stringResource(R.string.action_export_md),
            onClick = { onExport(ExportFormat.MARKDOWN) },
        )
        SheetActionRow(
            icon = ResCheckIcons.Download,
            label = stringResource(R.string.action_export_json),
            onClick = { onExport(ExportFormat.JSON) },
        )
        SheetActionRow(
            icon = ResCheckIcons.Download,
            label = stringResource(R.string.action_export_txt),
            onClick = { onExport(ExportFormat.PLAIN_TEXT) },
        )
        SheetActionRow(
            icon = ResCheckIcons.Print,
            label = stringResource(R.string.action_print),
            onClick = onPrint,
        )
        if (onExportQaDiagnostics != null) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            SheetActionRow(
                icon = ResCheckIcons.Info,
                label = stringResource(R.string.action_export_qa_diagnostics),
                subtitle = stringResource(R.string.action_export_qa_diagnostics_subtitle),
                onClick = onExportQaDiagnostics,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeBottomSheet(
    currentMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_theme_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            val themeOptions = listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.DARK to R.string.theme_dark,
                ThemeMode.LIGHT to R.string.theme_light,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                themeOptions.forEach { (mode, labelRes) ->
                    SheetActionRow(
                        icon = ResCheckIcons.Contrast,
                        label = stringResource(labelRes),
                        selected = currentMode == mode,
                        onClick = {
                            onDismiss()
                            onSelectTheme(mode)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    selected: Boolean? = null,
) {
    val isSelected = selected == true
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val interactionModifier = if (selected != null) {
        Modifier.selectable(
            selected = isSelected,
            role = Role.RadioButton,
            onClick = onClick,
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .then(interactionModifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 52.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            SheetActionRowText(
                label = label,
                subtitle = subtitle,
                isSelected = isSelected,
                modifier = Modifier.weight(1f),
            )
            if (isSelected) {
                Icon(
                    imageVector = ResCheckIcons.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SheetActionRowText(
    label: String,
    subtitle: String?,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
