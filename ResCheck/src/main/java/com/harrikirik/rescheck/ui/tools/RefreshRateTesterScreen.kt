@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.ui.tools

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.VrrMotionMode
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.FrameRateSnapshot
import com.harrikirik.rescheck.util.FrameRateTracker
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TOUCH_COOLDOWN_NANOS = 1_200_000_000L
private const val MOTION_CYCLE_SECONDS = 1.6f
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val MAX_GRAPH_FRAME_MS = 34f
private const val FRAME_MS_60HZ = 16.67f
private const val FRAME_MS_120HZ = 8.33f
private const val TWO_PI = (2.0 * PI).toFloat()

@Composable
fun RefreshRateTesterScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    previewSnapshot: FrameRateSnapshot? = null,
    previewReportedHz: Float? = null,
    previewSupportedRates: List<Int>? = null,
) {
    var motionMode by rememberSaveable { mutableStateOf(VrrMotionMode.CONTINUOUS) }
    var touchActiveUntilNanos by remember { mutableLongStateOf(0L) }
    var touchPulseTick by remember { mutableLongStateOf(0L) }
    var motionPhase by remember { mutableFloatStateOf(0f) }
    val tracker = remember { FrameRateTracker() }
    var frameSnapshot by remember { mutableStateOf(previewSnapshot ?: FrameRateSnapshot()) }
    val isInspection = LocalInspectionMode.current

    val (reportedHz, supportedRates) = rememberLiveDisplayRates(
        previewReportedHz = previewReportedHz,
        previewSupportedRates = previewSupportedRates,
    )

    VrrFrameSamplerEffect(
        motionMode = motionMode,
        touchPulseTick = touchPulseTick,
        touchActiveUntilNanosProvider = { touchActiveUntilNanos },
        isInspection = isInspection,
        tracker = tracker,
        onPhaseUpdate = { motionPhase = it },
        onSnapshotUpdate = { frameSnapshot = it },
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                handleVrrModeKey(event, motionMode) { motionMode = it }
            }
            .vrrTouchDetector(motionMode) {
                touchActiveUntilNanos = System.nanoTime() + TOUCH_COOLDOWN_NANOS
                touchPulseTick++
            },
    ) {
        RefreshRateTesterBody(
            reportedHz = reportedHz,
            supportedRates = supportedRates,
            frameSnapshot = frameSnapshot,
            motionMode = motionMode,
            motionPhase = motionPhase,
            onModeSelected = { selected ->
                motionMode = selected
                if (selected == VrrMotionMode.TOUCH_DRIVEN) {
                    touchActiveUntilNanos = System.nanoTime() + TOUCH_COOLDOWN_NANOS
                    touchPulseTick++
                }
            },
            onClose = onClose,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun VrrFrameSamplerEffect(
    motionMode: VrrMotionMode,
    touchPulseTick: Long,
    touchActiveUntilNanosProvider: () -> Long,
    isInspection: Boolean,
    tracker: FrameRateTracker,
    onPhaseUpdate: (Float) -> Unit,
    onSnapshotUpdate: (FrameRateSnapshot) -> Unit,
) {
    LaunchedEffect(motionMode, touchPulseTick, isInspection) {
        if (isInspection) return@LaunchedEffect
        tracker.reset()
        if (motionMode == VrrMotionMode.IDLE) {
            onSnapshotUpdate(FrameRateSnapshot())
            return@LaunchedEffect
        }
        var startNanos = -1L
        while (isActive) {
            val now = withFrameNanos { frameNanos ->
                if (startNanos == -1L) startNanos = frameNanos
                val elapsedSec = (frameNanos - startNanos) / NANOS_PER_SECOND
                onPhaseUpdate((elapsedSec / MOTION_CYCLE_SECONDS) % 1f)
                onSnapshotUpdate(tracker.onFrame(frameNanos))
                frameNanos
            }
            if (motionMode == VrrMotionMode.TOUCH_DRIVEN && now > touchActiveUntilNanosProvider()) {
                break
            }
        }
    }
}

private fun handleVrrModeKey(
    event: androidx.compose.ui.input.key.KeyEvent,
    current: VrrMotionMode,
    onSelect: (VrrMotionMode) -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val modes = VrrMotionMode.entries
    return when (event.key) {
        Key.DirectionRight -> {
            onSelect(modes[(current.ordinal + 1) % modes.size])
            true
        }
        Key.DirectionLeft -> {
            onSelect(modes[(current.ordinal - 1 + modes.size) % modes.size])
            true
        }
        else -> {
            false
        }
    }
}

private fun Modifier.vrrTouchDetector(
    motionMode: VrrMotionMode,
    onTouchPulse: () -> Unit,
): Modifier = pointerInput(motionMode) {
    if (motionMode != VrrMotionMode.TOUCH_DRIVEN) return@pointerInput
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onTouchPulse()
        do {
            val event = awaitPointerEvent()
            onTouchPulse()
        } while (event.changes.any { it.pressed })
    }
}

@Composable
private fun rememberLiveDisplayRates(
    previewReportedHz: Float?,
    previewSupportedRates: List<Int>?,
): Pair<Float, List<Int>> {
    if (previewReportedHz != null || previewSupportedRates != null) {
        return (previewReportedHz ?: 120f) to (previewSupportedRates ?: listOf(120, 60))
    }
    val context = LocalContext.current
    var reportedHz by remember { mutableFloatStateOf(readDefaultDisplayHz(context)) }
    var supportedRates by remember { mutableStateOf(readSupportedRates(context)) }

    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    reportedHz = readDefaultDisplayHz(context)
                    supportedRates = readSupportedRates(context)
                }
            }
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { dm?.unregisterDisplayListener(listener) }
    }
    return reportedHz to supportedRates
}

@Suppress("LongParameterList")
@Composable
private fun RefreshRateTesterBody(
    reportedHz: Float,
    supportedRates: List<Int>,
    frameSnapshot: FrameRateSnapshot,
    motionMode: VrrMotionMode,
    motionPhase: Float,
    onModeSelected: (VrrMotionMode) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VrrHeaderRow(onClose = onClose)
            VrrMetricsCard(
                reportedHz = reportedHz,
                frameSnapshot = frameSnapshot,
                motionMode = motionMode,
            )
            VrrMotionTrackCard(
                motionMode = motionMode,
                motionPhase = motionPhase,
                onModeSelected = onModeSelected,
            )
            VrrFrameTimeGraphCard(frameSnapshot = frameSnapshot)
            if (supportedRates.isNotEmpty()) {
                VrrSupportedModesCard(supportedRates = supportedRates)
            }
        }
    }
}

@Composable
private fun VrrHeaderRow(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.tool_vrr_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                imageVector = ResCheckIcons.Close,
                contentDescription = stringResource(R.string.cd_close_tool),
            )
        }
    }
}

@Composable
private fun VrrMetricsCard(
    reportedHz: Float,
    frameSnapshot: FrameRateSnapshot,
    motionMode: VrrMotionMode,
) {
    val dash = stringResource(R.string.tool_vrr_idle_dash)
    val hasSamples = motionMode != VrrMotionMode.IDLE && frameSnapshot.sampleCount > 0
    val measuredText = if (hasSamples) stringResource(R.string.tool_vrr_fmt_fps, frameSnapshot.measuredFps) else dash
    val avgMsText = if (hasSamples) stringResource(R.string.tool_vrr_fmt_ms, frameSnapshot.avgFrameMs) else dash
    val minMaxText = if (hasSamples) {
        stringResource(R.string.tool_vrr_fmt_min_max_ms, frameSnapshot.minFrameMs, frameSnapshot.maxFrameMs)
    } else {
        dash
    }

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VrrPrimaryStat(
                    label = stringResource(R.string.tool_vrr_reported_label),
                    value = stringResource(R.string.tool_vrr_fmt_hz, reportedHz),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                VrrPrimaryStat(
                    label = stringResource(R.string.tool_vrr_measured_label),
                    value = measuredText,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VrrSecondaryStat(
                    label = stringResource(R.string.tool_vrr_frame_time_label),
                    value = avgMsText,
                    modifier = Modifier.weight(1f),
                )
                VrrSecondaryStat(
                    label = stringResource(R.string.tool_vrr_jitter_label),
                    value = minMaxText,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun VrrPrimaryStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
    }
}

@Composable
private fun VrrSecondaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun VrrMotionTrackCard(
    motionMode: VrrMotionMode,
    motionPhase: Float,
    onModeSelected: (VrrMotionMode) -> Unit,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val hintRes = when (motionMode) {
        VrrMotionMode.CONTINUOUS -> R.string.tool_vrr_hint_continuous
        VrrMotionMode.TOUCH_DRIVEN -> R.string.tool_vrr_hint_touch
        VrrMotionMode.IDLE -> R.string.tool_vrr_hint_idle
    }

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(trackColor, RoundedCornerShape(12.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val puckWidth = size.width * 0.14f
                    val travel = (size.width - puckWidth).coerceAtLeast(0f)
                    val normalized = 0.5f + 0.5f * sin(motionPhase * TWO_PI)
                    val left = travel * normalized
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, size.height * 0.18f),
                        size = Size(puckWidth, size.height * 0.64f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VrrMotionMode.entries.forEach { mode ->
                    val label = stringResource(mode.labelRes)
                    if (mode == motionMode) {
                        FilledTonalButton(onClick = { onModeSelected(mode) }, modifier = Modifier.weight(1f)) {
                            Text(text = label, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(onClick = { onModeSelected(mode) }, modifier = Modifier.weight(1f)) {
                            Text(text = label, maxLines = 1)
                        }
                    }
                }
            }
            Text(
                text = stringResource(hintRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VrrFrameTimeGraphCard(frameSnapshot: FrameRateSnapshot) {
    val lineColor = MaterialTheme.colorScheme.primary
    val ref60Color = MaterialTheme.colorScheme.outline
    val ref120Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.tool_vrr_frame_time_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                val y60 = size.height * (1f - (FRAME_MS_60HZ / MAX_GRAPH_FRAME_MS))
                val y120 = size.height * (1f - (FRAME_MS_120HZ / MAX_GRAPH_FRAME_MS))
                drawLine(ref60Color, Offset(0f, y60), Offset(size.width, y60), strokeWidth = 1.5f)
                drawLine(ref120Color, Offset(0f, y120), Offset(size.width, y120), strokeWidth = 1.5f)

                val samples = frameSnapshot.recentFrameMs
                if (samples.size >= 2) {
                    val stepX = size.width / (FrameRateTracker.DEFAULT_WINDOW_SIZE - 1).coerceAtLeast(1)
                    val path = Path()
                    samples.forEachIndexed { idx, ms ->
                        val x = idx * stepX
                        val clamped = (ms / MAX_GRAPH_FRAME_MS).coerceIn(0f, 1f)
                        val y = size.height * (1f - clamped)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VrrSupportedModesCard(supportedRates: List<Int>) {
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.tool_vrr_supported_modes_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                supportedRates.forEach { hz ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tool_vrr_fmt_hz_int, hz),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun readDefaultDisplayHz(context: Context): Float = runCatching {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
    display?.refreshRate?.takeIf { it > 0f } ?: 60f
}.getOrDefault(60f)

private fun readSupportedRates(context: Context): List<Int> = runCatching {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching emptyList()
    display.supportedModes
        .map { it.refreshRate.roundToInt() }
        .filter { it > 0 }
        .distinct()
        .sortedDescending()
}.getOrDefault(emptyList())
