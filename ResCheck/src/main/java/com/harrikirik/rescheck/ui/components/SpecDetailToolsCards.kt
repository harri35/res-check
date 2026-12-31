@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.ResolutionExplainerReason
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.ApiCodeTextStyle
import com.harrikirik.rescheck.ui.theme.SpecValueTextStyle
import com.harrikirik.rescheck.util.ConversionDirection
import com.harrikirik.rescheck.util.DpPxConverter
import com.harrikirik.rescheck.util.ResourceQualifierChip

private const val DEFAULT_CONVERTER_INPUT = "48"

@Composable
fun ResolutionExplainerSection(
    detail: ResolutionExplainerDetail,
    modifier: Modifier = Modifier,
    onOpenDisplaySettings: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ResolutionComparisonBox(detail = detail)

        Text(
            text = resolutionExplanationText(detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
            text = stringResource(R.string.res_explainer_settings_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (onOpenDisplaySettings != null) {
            OutlinedButton(
                onClick = onOpenDisplaySettings,
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(
                    imageVector = ResCheckIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.action_open_display_settings))
            }
        }
    }
}

@Composable
private fun ResolutionComparisonBox(detail: ResolutionExplainerDetail) {
    val windowLabelRes = if (detail.reason == ResolutionExplainerReason.TV_UI_SCALING) {
        R.string.res_explainer_tv_ui_label
    } else {
        R.string.res_explainer_window_label
    }
    val hasDistinctUsableArea = detail.usableWidthPx > 0 &&
        detail.usableHeightPx > 0 &&
        (
            detail.reason == ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS ||
                detail.usableWidthPx != detail.windowWidthPx ||
                detail.usableHeightPx != detail.windowHeightPx
            )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ResolutionMetricRow(
                label = stringResource(R.string.res_explainer_physical_label),
                value = stringResource(
                    R.string.res_explainer_fmt_px,
                    detail.physicalWidthPx,
                    detail.physicalHeightPx,
                ),
            )
            ResolutionMetricRow(
                label = stringResource(windowLabelRes),
                value = stringResource(
                    R.string.res_explainer_fmt_px_dp,
                    detail.windowWidthPx,
                    detail.windowHeightPx,
                    detail.windowWidthDp,
                    detail.windowHeightDp,
                ),
            )
            if (hasDistinctUsableArea) {
                ResolutionMetricRow(
                    label = stringResource(R.string.res_explainer_usable_label),
                    value = stringResource(
                        R.string.res_explainer_fmt_px_dp,
                        detail.usableWidthPx,
                        detail.usableHeightPx,
                        detail.usableWidthDp,
                        detail.usableHeightDp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ResolutionMetricRow(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = SpecValueTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun resolutionExplanationText(detail: ResolutionExplainerDetail): String = when (detail.reason) {
    ResolutionExplainerReason.TV_UI_SCALING -> stringResource(
        R.string.res_explainer_tv_scaling,
        detail.windowWidthPx,
        detail.windowHeightPx,
        detail.physicalWidthPx,
        detail.physicalHeightPx,
    )
    ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS -> stringResource(
        R.string.res_explainer_system_bars,
        detail.physicalWidthPx,
        detail.physicalHeightPx,
    )
    ResolutionExplainerReason.MULTI_WINDOW_OR_SCALED -> stringResource(
        R.string.res_explainer_multi_window,
        detail.windowWidthPx,
        detail.windowHeightPx,
        detail.physicalWidthPx,
        detail.physicalHeightPx,
    )
    ResolutionExplainerReason.EXACT_MATCH -> stringResource(
        R.string.res_explainer_exact,
        detail.physicalWidthPx,
        detail.physicalHeightPx,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DpPxConverterCard(
    initialDirection: ConversionDirection,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
    composeDensity: Density = LocalDensity.current,
) {
    var direction by rememberSaveable(initialDirection) { mutableStateOf(initialDirection) }
    var rawInput by rememberSaveable { mutableStateOf(DEFAULT_CONVERTER_INPUT) }

    val parsedInput = rawInput.trim().replace(',', '.').toDoubleOrNull()
    val converted = parsedInput?.let { convertWithComposeDensity(it, direction, composeDensity) }
    val resultText = if (parsedInput != null && converted != null) {
        formatConversionResult(
            direction = direction,
            inputText = DpPxConverter.formatNumber(parsedInput),
            outputText = DpPxConverter.formatNumber(converted),
        )
    } else {
        null
    }

    DisableSelection {
        ElevatedCard(
            shape = RoundedCornerShape(16.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.converter_title),
                    style = MaterialTheme.typography.titleMedium,
                )

                ConverterDirectionRow(
                    selectedDirection = direction,
                    onSelectDirection = { direction = it },
                )

                OutlinedTextField(
                    value = rawInput,
                    onValueChange = { updated -> rawInput = DpPxConverter.sanitizeDecimalInput(updated) },
                    label = { Text(stringResource(inputLabelRes(direction))) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (resultText != null) {
                    ConverterResultBanner(
                        resultText = resultText,
                        onCopy = { onCopyText(resultText) },
                    )
                }

                ConverterScaleAndPresets(
                    density = composeDensity.density,
                    fontScale = composeDensity.fontScale,
                    onSelectPreset = { preset -> rawInput = preset.toString() },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConverterScaleAndPresets(
    density: Float,
    fontScale: Float,
    onSelectPreset: (Int) -> Unit,
) {
    Text(
        text = stringResource(
            R.string.converter_scale_note,
            DpPxConverter.formatNumber(density.toDouble()),
            DpPxConverter.formatNumber(fontScale.toDouble()),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DpPxConverter.QUICK_PRESETS.forEach { preset ->
            AssistChip(
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.toString()) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConverterDirectionRow(
    selectedDirection: ConversionDirection,
    onSelectDirection: (ConversionDirection) -> Unit,
) {
    FlowRow(
        modifier = Modifier.semantics { selectableGroup() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConversionDirection.entries.forEach { option ->
            val isSelected = option == selectedDirection
            val containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val borderColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
            OutlinedButton(
                onClick = { onSelectDirection(option) },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                ),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .semantics {
                        selected = isSelected
                        role = Role.RadioButton
                    }
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Text(
                    text = stringResource(directionLabelRes(option)),
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun ConverterResultBanner(
    resultText: String,
    onCopy: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = resultText,
                style = SpecValueTextStyle,
                modifier = Modifier.weight(1f),
            )
            ResCheckTooltip(text = stringResource(R.string.action_copy_value)) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_item, resultText),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DpPxReadOnlyReferenceCard(
    density: Float,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.converter_result_dp_to_px, dp.toString(), px),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResourceQualifiersCard(
    qualifiers: List<ResourceQualifierChip>,
    onCopyText: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (qualifiers.isEmpty()) return
    DisableSelection {
        ElevatedCard(
            shape = RoundedCornerShape(16.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.qualifiers_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (onCopyText != null) {
                    Text(
                        text = stringResource(R.string.qualifiers_tap_to_copy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    qualifiers.forEach { chip ->
                        ResourceQualifierChipItem(chip = chip, onCopyText = onCopyText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceQualifierChipItem(
    chip: ResourceQualifierChip,
    onCopyText: ((String) -> Unit)?,
) {
    if (onCopyText != null) {
        AssistChip(
            onClick = { onCopyText(chip.value) },
            label = { Text(text = chip.value, style = ApiCodeTextStyle) },
            leadingIcon = {
                Icon(
                    imageVector = ResCheckIcons.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        )
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = chip.value,
                style = ApiCodeTextStyle,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

private fun convertWithComposeDensity(
    value: Double,
    direction: ConversionDirection,
    composeDensity: Density,
): Double = DpPxConverter.convert(
    input = value,
    direction = direction,
    density = composeDensity.density,
    fontScale = composeDensity.fontScale,
    spToPxConverter = { sp ->
        if (composeDensity.density <= 0f) {
            0.0
        } else {
            with(composeDensity) { sp.toFloat().sp.toPx().toDouble() }
        }
    },
)

private fun directionLabelRes(direction: ConversionDirection): Int = when (direction) {
    ConversionDirection.DP_TO_PX -> R.string.converter_mode_dp_to_px
    ConversionDirection.PX_TO_DP -> R.string.converter_mode_px_to_dp
    ConversionDirection.SP_TO_PX -> R.string.converter_mode_sp_to_px
}

private fun inputLabelRes(direction: ConversionDirection): Int = when (direction) {
    ConversionDirection.DP_TO_PX -> R.string.converter_input_dp
    ConversionDirection.PX_TO_DP -> R.string.converter_input_px
    ConversionDirection.SP_TO_PX -> R.string.converter_input_sp
}

@Composable
private fun formatConversionResult(
    direction: ConversionDirection,
    inputText: String,
    outputText: String,
): String = when (direction) {
    ConversionDirection.DP_TO_PX -> stringResource(R.string.converter_result_dp_to_px, inputText, outputText)
    ConversionDirection.PX_TO_DP -> stringResource(R.string.converter_result_px_to_dp, inputText, outputText)
    ConversionDirection.SP_TO_PX -> stringResource(R.string.converter_result_sp_to_px, inputText, outputText)
}
