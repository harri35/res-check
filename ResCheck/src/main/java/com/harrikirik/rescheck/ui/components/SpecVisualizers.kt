package com.harrikirik.rescheck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.ApiCodeTextStyle
import com.harrikirik.rescheck.util.InfoUtil
import java.util.Locale

private const val DPI_LDPI = 120
private const val DPI_MDPI = 160
private const val DPI_HDPI = 240
private const val DPI_XHDPI = 320
private const val DPI_XXHDPI = 480
private const val DPI_XXXHDPI = 640

private val DENSITY_TIERS = listOf(
    "LDPI" to DPI_LDPI,
    "MDPI" to DPI_MDPI,
    "HDPI" to DPI_HDPI,
    "XHDPI" to DPI_XHDPI,
    "XXHDPI" to DPI_XXHDPI,
    "XXXHDPI" to DPI_XXXHDPI,
)

@Composable
fun SpecVisualizerSection(
    entry: SpecEntry,
    snapshot: LiveEnvironmentSnapshot,
    modifier: Modifier = Modifier,
) {
    when (entry.visualKind) {
        SpecVisualKind.DENSITY_SCALE -> entry.densityDpi?.let { dpi ->
            DensityScaleVisualizer(
                densityDpi = dpi,
                bucketName = entry.densityBucket.orEmpty(),
                modifier = modifier,
            )
        }
        SpecVisualKind.WINDOW_SIZE_CLASS -> WindowSizeClassVisualizer(
            widthDp = snapshot.windowWidthDp,
            modifier = modifier,
        )
        SpecVisualKind.FONT_SCALE -> entry.fontScale?.let { scale ->
            FontScaleVisualizer(fontScale = scale, modifier = modifier)
        }
        SpecVisualKind.CHIP_LIST -> if (entry.chipValues.isNotEmpty()) {
            ChipValueFlowRow(values = entry.chipValues, modifier = modifier)
        }
        SpecVisualKind.VIDEO_CODEC -> entry.videoCodecDetail?.let { detail ->
            VideoCodecVisualizer(detail = detail, modifier = modifier)
        }
        SpecVisualKind.NONE -> Unit
    }
}

@Composable
fun DensityScaleVisualizer(
    densityDpi: Int,
    bucketName: String,
    modifier: Modifier = Modifier,
) {
    val activeBucketIndex = resolveActiveDensityIndex(densityDpi, bucketName)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DENSITY_TIERS.forEachIndexed { index, (name, dpi) ->
                val isSelected = index == activeBucketIndex
                val containerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(containerColor)
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(8.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = dpi.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun WindowSizeClassVisualizer(
    widthDp: Int,
    modifier: Modifier = Modifier,
) {
    val activeIndex = InfoUtil.widthSizeClassIndex(widthDp)
    val buckets = listOf(
        stringResource(R.string.size_class_compact) to "<600",
        stringResource(R.string.size_class_medium) to "600+",
        stringResource(R.string.size_class_expanded) to "840+",
        stringResource(R.string.size_class_large) to "1200+",
        stringResource(R.string.size_class_extra_large) to "1600+",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        buckets.forEachIndexed { index, (label, threshold) ->
            val isSelected = index == activeIndex
            val containerColor = if (isSelected) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(containerColor)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = contentColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = threshold,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun FontScaleVisualizer(
    fontScale: Float,
    modifier: Modifier = Modifier,
) {
    val clampedScale = fontScale.coerceIn(MIN_PREVIEW_SCALE, MAX_PREVIEW_SCALE)
    val scaleText = String.format(Locale.ROOT, "%.2f", fontScale)
    val density = LocalDensity.current
    val baseFontSize = with(density) { BASE_SAMPLE_SP.dp.toSp() }
    val scaledFontSize = with(density) { (BASE_SAMPLE_SP * clampedScale).dp.toSp() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.detail_font_sample_base),
                    fontSize = baseFontSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.detail_font_sample_current, scaleText),
                    fontSize = scaledFontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipValueFlowRow(
    values: List<String>,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
fun VideoCodecVisualizer(
    detail: VideoCodecDetail,
    modifier: Modifier = Modifier,
) {
    val metricChips = buildVideoCodecMetricChips(detail)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        VideoCodecStatusRow(
            isHardwareAccelerated = detail.isHardwareAccelerated,
            hasSoftwareFallback = detail.hasSoftwareFallback,
        )
        if (metricChips.isNotEmpty()) {
            ChipValueFlowRow(values = metricChips)
        }
        if (detail.decoderNames.isNotEmpty()) {
            VideoCodecDecodersBox(decoderNames = detail.decoderNames)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoCodecStatusRow(
    isHardwareAccelerated: Boolean,
    hasSoftwareFallback: Boolean,
) {
    val badgeContainer = if (isHardwareAccelerated) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeContent = if (isHardwareAccelerated) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val badgeIcon = if (isHardwareAccelerated) ResCheckIcons.Bolt else ResCheckIcons.Info
    val badgeLabel = stringResource(
        if (isHardwareAccelerated) R.string.video_accel_hw_badge else R.string.video_accel_software,
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = badgeContainer,
            contentColor = badgeContent,
            shape = RoundedCornerShape(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (hasSoftwareFallback) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.video_accel_sw_fallback),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoCodecDecodersBox(decoderNames: List<String>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.video_detail_decoders_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = decoderNames.joinToString("\n"),
                style = ApiCodeTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun buildVideoCodecMetricChips(detail: VideoCodecDetail): List<String> = buildList {
    detail.maxResolutionFps?.let { add(it) }
    val bitDepth = detail.bitDepthLabel
    bitDepth?.let { add(it) }
    detail.hdrFormats.forEach { hdr ->
        if (bitDepth == null || !bitDepth.contains(hdr, ignoreCase = true)) {
            add(hdr)
        }
    }
    detail.maxProfileLevel?.let { add(it) }
    detail.maxBitrateLabel?.let { add(it) }
    addAll(detail.features)
}.distinct()

private fun resolveActiveDensityIndex(densityDpi: Int, bucketName: String): Int {
    val exactIndex = DENSITY_TIERS.indexOfFirst { it.first == bucketName }
    if (exactIndex != -1) {
        return exactIndex
    }
    return DENSITY_TIERS.indices.minByOrNull { index ->
        kotlin.math.abs(DENSITY_TIERS[index].second - densityDpi)
    } ?: 1
}

private const val MIN_PREVIEW_SCALE = 0.7f
private const val MAX_PREVIEW_SCALE = 2.0f
private const val BASE_SAMPLE_SP = 14f
