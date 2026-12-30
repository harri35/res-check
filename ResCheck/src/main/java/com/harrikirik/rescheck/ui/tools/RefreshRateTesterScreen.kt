@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.ui.tools

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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

private const val TOUCH_COOLDOWN_NANOS = 1_000_000_000L
private const val PUCK_WIDTH_FRACTION = 0.14f
private const val MOTION_CYCLE_SECONDS = 1.6f
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val MAX_GRAPH_FRAME_MS = 34f
private const val FRAME_MS_60HZ = 16.67f
private const val FRAME_MS_120HZ = 8.33f
private const val TWO_PI = (2.0 * PI).toFloat()

data class VrrPreviewData(
    val snapshot: FrameRateSnapshot = FrameRateSnapshot(),
    val reportedHz: Float = 120f,
    val supportedRates: List<Int> = listOf(120, 60),
    val initialMode: VrrMotionMode = VrrMotionMode.CONTINUOUS,
)

private data class VrrTrackUiState(
    val motionMode: VrrMotionMode,
    val motionPhase: Float,
    val touchPuckPosition: Float,
    val isTouchDragging: Boolean,
    val isTouchSampling: Boolean,
    val isTvMode: Boolean,
)

private class VrrInteractionController(initialMode: VrrMotionMode, initialSnapshot: FrameRateSnapshot) {
    var motionMode by mutableStateOf(initialMode)
    var motionPhase by mutableFloatStateOf(0f)
    var touchPuckPosition by mutableFloatStateOf(0.5f)
    var isTouchDragging by mutableStateOf(false)
    var isTouchSampling by mutableStateOf(false)
    var touchActiveUntilNanos by mutableLongStateOf(0L)
    var frameSnapshot by mutableStateOf(initialSnapshot)

    fun selectMode(selected: VrrMotionMode) {
        motionMode = selected
        isTouchDragging = false
        isTouchSampling = false
        if (selected == VrrMotionMode.TOUCH_OR_IDLE) {
            frameSnapshot = FrameRateSnapshot()
        }
    }

    fun onDragStart(pos: Float) {
        touchPuckPosition = pos
        isTouchDragging = true
        touchActiveUntilNanos = System.nanoTime() + TOUCH_COOLDOWN_NANOS
        isTouchSampling = true
    }

    fun onDragMove(pos: Float) {
        touchPuckPosition = pos
        touchActiveUntilNanos = System.nanoTime() + TOUCH_COOLDOWN_NANOS
    }

    fun onDragEnd() {
        isTouchDragging = false
        touchActiveUntilNanos = System.nanoTime() + TOUCH_COOLDOWN_NANOS
    }

    fun endTouchSampling() {
        isTouchSampling = false
        frameSnapshot = FrameRateSnapshot()
    }
}

@Composable
fun RefreshRateTesterScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false,
    previewData: VrrPreviewData? = null,
) {
    var savedMode by rememberSaveable { mutableStateOf(previewData?.initialMode ?: VrrMotionMode.CONTINUOUS) }
    val controller = remember(previewData) {
        VrrInteractionController(
            initialMode = savedMode,
            initialSnapshot = previewData?.snapshot ?: FrameRateSnapshot(),
        )
    }
    val (reportedHz, supportedRates) = rememberLiveDisplayRates(previewData = previewData)
    val focusRequester = remember { FocusRequester() }
    val onSelectMode: (VrrMotionMode) -> Unit = { selected ->
        savedMode = selected
        controller.selectMode(selected)
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    VrrFrameSamplerEffect(controller = controller, isInspection = LocalInspectionMode.current)

    val trackState = VrrTrackUiState(
        motionMode = controller.motionMode,
        motionPhase = controller.motionPhase,
        touchPuckPosition = controller.touchPuckPosition,
        isTouchDragging = controller.isTouchDragging,
        isTouchSampling = controller.isTouchSampling,
        isTvMode = isTvMode,
    )

    val surfaceModifier = if (isTvMode) {
        modifier.fillMaxSize()
    } else {
        modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                handleVrrModeKey(event, controller.motionMode, onSelectMode)
            }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = surfaceModifier,
    ) {
        RefreshRateTesterBody(
            reportedHz = reportedHz,
            supportedRates = supportedRates,
            frameSnapshot = controller.frameSnapshot,
            trackState = trackState,
            tvToggleFocusRequester = focusRequester,
            onModeSelected = onSelectMode,
            onDragStart = controller::onDragStart,
            onDragMove = controller::onDragMove,
            onDragEnd = controller::onDragEnd,
            onClose = onClose,
        )
    }
}

@Composable
private fun VrrFrameSamplerEffect(
    controller: VrrInteractionController,
    isInspection: Boolean,
) {
    val motionMode = controller.motionMode
    val isTouchSampling = controller.isTouchSampling
    LaunchedEffect(motionMode, isTouchSampling, isInspection) {
        if (isInspection) return@LaunchedEffect
        val tracker = FrameRateTracker()
        if (motionMode == VrrMotionMode.TOUCH_OR_IDLE && !isTouchSampling) {
            controller.frameSnapshot = FrameRateSnapshot()
            return@LaunchedEffect
        }
        var startNanos = -1L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (startNanos == -1L) startNanos = frameNanos
                if (motionMode == VrrMotionMode.CONTINUOUS) {
                    val elapsedSec = (frameNanos - startNanos) / NANOS_PER_SECOND
                    controller.motionPhase = (elapsedSec / MOTION_CYCLE_SECONDS) % 1f
                }
                controller.frameSnapshot = tracker.onFrame(frameNanos)
            }
            if (motionMode == VrrMotionMode.TOUCH_OR_IDLE &&
                !controller.isTouchDragging &&
                System.nanoTime() > controller.touchActiveUntilNanos
            ) {
                controller.endTouchSampling()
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

private fun Modifier.vrrTrackDragGesture(
    enabled: Boolean,
    onDragStart: (Float) -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: () -> Unit,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        onDragStart(normalizedTrackPosition(down.position.x, size.width.toFloat()))
        do {
            val event = awaitPointerEvent()
            val active = event.changes.firstOrNull { it.pressed }
            if (active != null) {
                active.consume()
                onDragMove(normalizedTrackPosition(active.position.x, size.width.toFloat()))
            }
        } while (event.changes.any { it.pressed })
        onDragEnd()
    }
}

internal fun normalizedTrackPosition(touchX: Float, trackWidth: Float): Float {
    if (trackWidth <= 0f) return 0.5f
    val puckWidth = trackWidth * PUCK_WIDTH_FRACTION
    val travel = (trackWidth - puckWidth).coerceAtLeast(1f)
    return ((touchX - puckWidth / 2f) / travel).coerceIn(0f, 1f)
}

@Composable
private fun rememberLiveDisplayRates(previewData: VrrPreviewData?): Pair<Float, List<Int>> {
    if (previewData != null) {
        return previewData.reportedHz to previewData.supportedRates
    }
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val initialDisplayId = view.display?.displayId ?: Display.DEFAULT_DISPLAY
    var reportedHz by remember(initialDisplayId, configuration) {
        mutableFloatStateOf(readDisplayHz(context, view.display, initialDisplayId))
    }
    var supportedRates by remember(initialDisplayId, configuration) {
        mutableStateOf(readSupportedRates(context, view.display, initialDisplayId))
    }

    DisposableEffect(context, view, initialDisplayId, configuration) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        var trackedDisplayId = view.display?.displayId ?: Display.DEFAULT_DISPLAY
        fun refreshForCurrentDisplay() {
            val currentDisplay = view.display
            val activeId = currentDisplay?.displayId ?: Display.DEFAULT_DISPLAY
            trackedDisplayId = activeId
            reportedHz = readDisplayHz(context, currentDisplay, activeId)
            supportedRates = readSupportedRates(context, currentDisplay, activeId)
        }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(changedId: Int) = Unit
            override fun onDisplayRemoved(changedId: Int) = Unit
            override fun onDisplayChanged(changedId: Int) {
                val activeId = view.display?.displayId ?: trackedDisplayId
                if (changedId == activeId || activeId != trackedDisplayId) {
                    refreshForCurrentDisplay()
                }
            }
        }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val activeId = view.display?.displayId ?: Display.DEFAULT_DISPLAY
            if (activeId != trackedDisplayId) {
                refreshForCurrentDisplay()
            }
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        view.addOnLayoutChangeListener(layoutListener)
        onDispose {
            dm?.unregisterDisplayListener(listener)
            view.removeOnLayoutChangeListener(layoutListener)
        }
    }
    return reportedHz to supportedRates
}

@Suppress("LongParameterList")
@Composable
private fun RefreshRateTesterBody(
    reportedHz: Float,
    supportedRates: List<Int>,
    frameSnapshot: FrameRateSnapshot,
    trackState: VrrTrackUiState,
    tvToggleFocusRequester: FocusRequester,
    onModeSelected: (VrrMotionMode) -> Unit,
    onDragStart: (Float) -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onClose: () -> Unit,
) {
    val hasActiveSamples = (trackState.motionMode == VrrMotionMode.CONTINUOUS || trackState.isTouchSampling) &&
        frameSnapshot.sampleCount > 0

    if (trackState.isTvMode) {
        RefreshRateTvBody(
            reportedHz = reportedHz,
            supportedRates = supportedRates,
            frameSnapshot = frameSnapshot,
            hasActiveSamples = hasActiveSamples,
            trackState = trackState,
            tvToggleFocusRequester = tvToggleFocusRequester,
            onModeSelected = onModeSelected,
            onClose = onClose,
        )
        return
    }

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
            VrrHeaderRow(isTvMode = false, onClose = onClose)
            VrrMetricsCard(
                reportedHz = reportedHz,
                frameSnapshot = frameSnapshot,
                hasActiveSamples = hasActiveSamples,
            )
            VrrMotionTrackCard(
                state = trackState,
                tvToggleFocusRequester = tvToggleFocusRequester,
                onModeSelected = onModeSelected,
                onDragStart = onDragStart,
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
            )
            VrrFrameTimeGraphCard(frameSnapshot = frameSnapshot)
            if (supportedRates.isNotEmpty()) {
                VrrSupportedModesCard(supportedRates = supportedRates)
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RefreshRateTvBody(
    reportedHz: Float,
    supportedRates: List<Int>,
    frameSnapshot: FrameRateSnapshot,
    hasActiveSamples: Boolean,
    trackState: VrrTrackUiState,
    tvToggleFocusRequester: FocusRequester,
    onModeSelected: (VrrMotionMode) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 880.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VrrHeaderRow(isTvMode = true, onClose = onClose)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VrrMetricsCard(
                        reportedHz = reportedHz,
                        frameSnapshot = frameSnapshot,
                        hasActiveSamples = hasActiveSamples,
                    )
                    if (supportedRates.isNotEmpty()) {
                        VrrSupportedModesCard(supportedRates = supportedRates)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VrrMotionTrackCard(
                        state = trackState,
                        tvToggleFocusRequester = tvToggleFocusRequester,
                        onModeSelected = onModeSelected,
                        onDragStart = {},
                        onDragMove = {},
                        onDragEnd = {},
                    )
                    VrrFrameTimeGraphCard(frameSnapshot = frameSnapshot, graphHeight = 76.dp)
                }
            }
        }
    }
}

@Composable
private fun VrrHeaderRow(isTvMode: Boolean, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.tool_vrr_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (!isTvMode) {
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
}

@Composable
private fun VrrMetricsCard(
    reportedHz: Float,
    frameSnapshot: FrameRateSnapshot,
    hasActiveSamples: Boolean,
) {
    val dash = stringResource(R.string.tool_vrr_idle_dash)
    val measuredText = if (hasActiveSamples) stringResource(R.string.tool_vrr_fmt_fps, frameSnapshot.measuredFps) else dash
    val avgMsText = if (hasActiveSamples) stringResource(R.string.tool_vrr_fmt_ms, frameSnapshot.avgFrameMs) else dash
    val minMaxText = if (hasActiveSamples) {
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

@Suppress("LongParameterList")
@Composable
private fun VrrMotionTrackCard(
    state: VrrTrackUiState,
    tvToggleFocusRequester: FocusRequester,
    onModeSelected: (VrrMotionMode) -> Unit,
    onDragStart: (Float) -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val gripColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val isInteractiveDrag = state.motionMode == VrrMotionMode.TOUCH_OR_IDLE && !state.isTvMode
    val hintRes = when {
        state.isTvMode -> R.string.tool_vrr_hint_tv
        state.motionMode == VrrMotionMode.CONTINUOUS -> R.string.tool_vrr_hint_continuous
        else -> R.string.tool_vrr_hint_touch
    }

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VrrMotionTrackBar(
                state = state,
                isInteractiveDrag = isInteractiveDrag,
                barColor = barColor,
                gripColor = gripColor,
                trackColor = trackColor,
                onDragStart = onDragStart,
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
            )
            VrrModeControlsRow(
                state = state,
                tvToggleFocusRequester = tvToggleFocusRequester,
                onModeSelected = onModeSelected,
            )
            Text(
                text = stringResource(hintRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VrrModeControlsRow(
    state: VrrTrackUiState,
    tvToggleFocusRequester: FocusRequester,
    onModeSelected: (VrrMotionMode) -> Unit,
) {
    if (state.isTvMode) {
        val isRunning = state.motionMode == VrrMotionMode.CONTINUOUS
        val nextMode = if (isRunning) VrrMotionMode.TOUCH_OR_IDLE else VrrMotionMode.CONTINUOUS
        val toggleLabel = stringResource(if (isRunning) R.string.tool_vrr_tv_stop else R.string.tool_vrr_tv_start)
        val interactionSource = remember { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        FilledTonalButton(
            onClick = { onModeSelected(nextMode) },
            interactionSource = interactionSource,
            border = if (isFocused) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(tvToggleFocusRequester),
        ) {
            Text(text = toggleLabel, maxLines = 1)
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VrrMotionMode.entries.forEach { mode ->
            val label = stringResource(mode.labelRes)
            if (mode == state.motionMode) {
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
}

@Suppress("LongParameterList")
@Composable
private fun VrrMotionTrackBar(
    state: VrrTrackUiState,
    isInteractiveDrag: Boolean,
    barColor: Color,
    gripColor: Color,
    trackColor: Color,
    onDragStart: (Float) -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val showPuck = !(state.isTvMode && state.motionMode == VrrMotionMode.TOUCH_OR_IDLE)
    val activeBarColor = when {
        state.isTouchDragging -> barColor
        isInteractiveDrag -> barColor.copy(alpha = 0.88f)
        else -> barColor
    }
    val barHeight = if (state.isTvMode) 52.dp else 64.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(trackColor, RoundedCornerShape(12.dp))
            .vrrTrackDragGesture(
                enabled = isInteractiveDrag,
                onDragStart = onDragStart,
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!showPuck) return@Canvas
            val puckWidth = size.width * PUCK_WIDTH_FRACTION
            val travel = (size.width - puckWidth).coerceAtLeast(0f)
            val normalized = if (state.motionMode == VrrMotionMode.CONTINUOUS) {
                0.5f + 0.5f * sin(state.motionPhase * TWO_PI)
            } else {
                state.touchPuckPosition
            }
            val left = travel * normalized
            val top = size.height * 0.18f
            val puckHeight = size.height * 0.64f
            drawRoundRect(
                color = activeBarColor,
                topLeft = Offset(left, top),
                size = Size(puckWidth, puckHeight),
                cornerRadius = CornerRadius(12f, 12f),
            )
            if (isInteractiveDrag) {
                val centerX = left + puckWidth / 2f
                val gripSpacing = (puckWidth * 0.18f).coerceAtLeast(4f)
                val gripTop = top + puckHeight * 0.28f
                val gripBottom = top + puckHeight * 0.72f
                for (offsetIndex in -1..1) {
                    val x = centerX + offsetIndex * gripSpacing
                    drawLine(
                        color = gripColor,
                        start = Offset(x, gripTop),
                        end = Offset(x, gripBottom),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun VrrFrameTimeGraphCard(
    frameSnapshot: FrameRateSnapshot,
    graphHeight: Dp = 96.dp,
) {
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
                    .height(graphHeight),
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

private fun resolveTargetDisplay(context: Context, hostDisplay: Display?, displayId: Int): Display? {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    return dm?.getDisplay(displayId) ?: hostDisplay ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
}

private fun readDisplayHz(context: Context, hostDisplay: Display?, displayId: Int): Float = runCatching {
    val display = resolveTargetDisplay(context, hostDisplay, displayId)
    display?.refreshRate?.takeIf { it > 0f } ?: 60f
}.getOrDefault(60f)

private fun readSupportedRates(context: Context, hostDisplay: Display?, displayId: Int): List<Int> = runCatching {
    val display = resolveTargetDisplay(context, hostDisplay, displayId) ?: return@runCatching emptyList()
    display.supportedModes
        .map { it.refreshRate.roundToInt() }
        .filter { it > 0 }
        .distinct()
        .sortedDescending()
}.getOrDefault(emptyList())
