@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.wear.ui

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.harrikirik.rescheck.model.GridUnitMode
import com.harrikirik.rescheck.model.UniformityPattern
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.model.VrrMotionMode
import com.harrikirik.rescheck.util.DisplayCutoutGeometry
import com.harrikirik.rescheck.util.FrameRateSnapshot
import com.harrikirik.rescheck.util.FrameRateTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.min
import kotlin.math.roundToInt
import com.harrikirik.rescheck.core.R as CoreR

private const val WEAR_HUD_HIDE_MS = 2_200L
private const val WEAR_GRADIENT_BANDS = 4
private const val WEAR_DP_GRID_STEP = 16
private const val WEAR_PX_GRID_STEP = 40
private const val WEAR_ARC_SWEEP_DEG = 64f
private const val WEAR_ARC_CYCLE_SEC = 1.8f
private const val NANOS_PER_SEC = 1_000_000_000f
private const val FULL_CIRCLE_DEG = 360f
private val WEAR_GRID_BG = Color(0xFF0A121C)
private val WEAR_GRID_LINE = Color(0x3381D4FA)
private val WEAR_RING_COLOR = Color(0xCC00BCD4)
private val WEAR_SAFE_SQUARE_COLOR = Color(0xCC69F0AE)
private val WEAR_PILL_BG = Color(0xCC11161E)

@Composable
fun WearVisualToolScreen(tool: VisualToolType) {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    if (tool == VisualToolType.SPEAKER_CHANNEL_TESTER) {
        WearSpeakerTestScreen()
        return
    }

    ScreenScaffold(
        timeText = {},
        scrollIndicator = null,
        contentPadding = PaddingValues(0.dp),
    ) {
        when (tool) {
            VisualToolType.UNIFORMITY_TEST -> WearUniformityTestScreen()
            VisualToolType.REFRESH_RATE_TESTER -> WearRefreshRateTestScreen()
            VisualToolType.GRID_CUTOUT_INSPECTOR -> WearRoundGridInspectorScreen()
            VisualToolType.SPEAKER_CHANNEL_TESTER -> Unit
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WearUniformityTestScreen() {
    var patternOrdinal by rememberSaveable { mutableIntStateOf(0) }
    var showHint by remember { mutableStateOf(true) }
    val pattern = UniformityPattern.entries[patternOrdinal]

    LaunchedEffect(Unit) {
        delay(WEAR_HUD_HIDE_MS)
        showHint = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    patternOrdinal = pattern.next().ordinal
                    showHint = false
                },
                onLongClick = { showHint = !showHint },
            ),
    ) {
        WearUniformitySurface(pattern = pattern)
        AnimatedVisibility(
            visible = showHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
        ) {
            WearUniformityHintPill(pattern = pattern)
        }
    }
}

@Composable
private fun WearUniformitySurface(pattern: UniformityPattern) {
    if (pattern.isGradient) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bandH = size.height / WEAR_GRADIENT_BANDS
            listOf(Color.White, Color.Red, Color.Green, Color.Blue).forEachIndexed { idx, end ->
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Black, end)),
                    topLeft = Offset(0f, idx * bandH),
                    size = Size(size.width, bandH + 1f),
                )
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(Color(pattern.argb)))
    }
}

@Composable
private fun WearUniformityHintPill(pattern: UniformityPattern) {
    Column(
        modifier = Modifier
            .background(WEAR_PILL_BG, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(
                CoreR.string.tool_uniformity_slide_header,
                stringResource(pattern.labelRes),
                pattern.ordinal + 1,
                UniformityPattern.entries.size,
            ),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(CoreR.string.tool_uniformity_wear_hint),
            style = MaterialTheme.typography.bodyExtraSmall,
            color = Color(0xFFCFD8DC),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun WearRefreshRateTestScreen(
    previewReportedHz: Float? = null,
    previewSnapshot: FrameRateSnapshot? = null,
) {
    var mode by rememberSaveable { mutableStateOf(VrrMotionMode.CONTINUOUS) }
    var sweepAngle by remember { mutableFloatStateOf(0f) }
    var frameSnapshot by remember { mutableStateOf(previewSnapshot ?: FrameRateSnapshot()) }
    val isInspection = LocalInspectionMode.current
    val reportedHz = rememberWearDisplayHz(previewReportedHz)

    LaunchedEffect(mode, isInspection) {
        if (isInspection) return@LaunchedEffect
        val tracker = FrameRateTracker()
        if (mode == VrrMotionMode.TOUCH_OR_IDLE) {
            frameSnapshot = FrameRateSnapshot()
            return@LaunchedEffect
        }
        var startNanos = -1L
        while (isActive) {
            withFrameNanos { now ->
                if (startNanos == -1L) startNanos = now
                val elapsed = (now - startNanos) / NANOS_PER_SEC
                sweepAngle = ((elapsed / WEAR_ARC_CYCLE_SEC) % 1f) * FULL_CIRCLE_DEG
                frameSnapshot = tracker.onFrame(now)
            }
        }
    }

    WearRefreshRateContent(
        reportedHz = reportedHz,
        frameSnapshot = frameSnapshot,
        mode = mode,
        sweepAngle = sweepAngle,
        onToggleMode = {
            mode = if (mode == VrrMotionMode.CONTINUOUS) VrrMotionMode.TOUCH_OR_IDLE else VrrMotionMode.CONTINUOUS
        },
    )
}

@Composable
private fun WearRefreshRateContent(
    reportedHz: Float,
    frameSnapshot: FrameRateSnapshot,
    mode: VrrMotionMode,
    sweepAngle: Float,
    onToggleMode: () -> Unit,
) {
    val arcColor = MaterialTheme.colorScheme.primary
    val dash = stringResource(CoreR.string.tool_vrr_idle_dash)
    val measuredText = if (mode != VrrMotionMode.TOUCH_OR_IDLE && frameSnapshot.sampleCount > 0) {
        stringResource(CoreR.string.tool_vrr_fmt_fps, frameSnapshot.measuredFps)
    } else {
        dash
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        WearVrrSweepRingCanvas(arcColor = arcColor, isAnimating = mode != VrrMotionMode.TOUCH_OR_IDLE, sweepAngle = sweepAngle)
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(CoreR.string.tool_vrr_fmt_hz, reportedHz),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = measuredText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            FilledTonalButton(
                onClick = onToggleMode,
                label = {
                    val labelRes = if (mode == VrrMotionMode.CONTINUOUS) {
                        CoreR.string.tool_vrr_mode_idle
                    } else {
                        CoreR.string.tool_vrr_mode_continuous
                    }
                    Text(text = stringResource(labelRes), maxLines = 1)
                },
            )
        }
    }
}

@Composable
private fun WearVrrSweepRingCanvas(
    arcColor: Color,
    isAnimating: Boolean,
    sweepAngle: Float,
) {
    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        drawArc(
            color = arcColor.copy(alpha = 0.2f),
            startAngle = 0f,
            sweepAngle = FULL_CIRCLE_DEG,
            useCenter = false,
            style = Stroke(width = 6f),
        )
        if (isAnimating) {
            drawArc(
                color = arcColor,
                startAngle = sweepAngle,
                sweepAngle = WEAR_ARC_SWEEP_DEG,
                useCenter = false,
                style = Stroke(width = 7f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun WearRoundGridInspectorScreen() {
    var unitMode by rememberSaveable { mutableStateOf(GridUnitMode.DP) }
    val density = LocalDensity.current.density
    val isRound = LocalConfiguration.current.isScreenRound

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(WEAR_GRID_BG)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    unitMode = if (unitMode == GridUnitMode.DP) GridUnitMode.PX else GridUnitMode.DP
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx().roundToInt() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx().roundToInt() }
        WearRoundGridCanvas(unitMode = unitMode, density = density, isRound = isRound)
        WearRoundGridHud(
            unitMode = unitMode,
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            isRound = isRound,
        )
    }
}

@Composable
private fun WearRoundGridCanvas(
    unitMode: GridUnitMode,
    density: Float,
    isRound: Boolean,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stepPx = if (unitMode == GridUnitMode.DP) WEAR_DP_GRID_STEP * density else WEAR_PX_GRID_STEP.toFloat()
        if (stepPx >= 2f) {
            var x = 0f
            while (x <= size.width) {
                drawLine(WEAR_GRID_LINE, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += stepPx
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(WEAR_GRID_LINE, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += stepPx
            }
        }
        if (isRound) {
            val diameter = min(size.width, size.height)
            drawCircle(
                color = WEAR_RING_COLOR,
                radius = diameter / 2f - 2f,
                style = Stroke(width = 3f),
            )
            val inset = diameter * DisplayCutoutGeometry.WEAR_INSCRIBED_SQUARE_INSET_FRACTION
            val squareSide = diameter - inset * 2f
            drawRect(
                color = WEAR_SAFE_SQUARE_COLOR,
                topLeft = Offset((size.width - squareSide) / 2f, (size.height - squareSide) / 2f),
                size = Size(squareSide, squareSide),
                style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
            )
        }
    }
}

@Composable
private fun WearRoundGridHud(
    unitMode: GridUnitMode,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    isRound: Boolean,
) {
    val widthDp = DisplayCutoutGeometry.pxToDp(widthPx, density)
    val heightDp = DisplayCutoutGeometry.pxToDp(heightPx, density)
    val safeSquarePx = DisplayCutoutGeometry.inscribedSquareSizePx(min(widthPx, heightPx))
    val safeSquareDp = DisplayCutoutGeometry.pxToDp(safeSquarePx, density)

    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .background(WEAR_PILL_BG, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(
                if (unitMode == GridUnitMode.DP) CoreR.string.tool_grid_unit_dp else CoreR.string.tool_grid_unit_px,
            ),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF81D4FA),
        )
        Text(
            text = stringResource(CoreR.string.tool_grid_fmt_dp, widthDp, heightDp),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
        )
        Text(
            text = stringResource(CoreR.string.tool_grid_fmt_px, widthPx, heightPx),
            style = MaterialTheme.typography.bodyExtraSmall,
            color = Color(0xFFCFD8DC),
        )
        if (isRound) {
            Text(
                text = stringResource(CoreR.string.tool_grid_wear_safe_square, safeSquareDp, safeSquarePx),
                style = MaterialTheme.typography.bodyExtraSmall,
                color = Color(0xFF69F0AE),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun rememberWearDisplayHz(previewReportedHz: Float?): Float {
    if (previewReportedHz != null) return previewReportedHz
    val context = LocalContext.current
    var hz by remember { mutableFloatStateOf(readWearDisplayHz(context)) }
    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    hz = readWearDisplayHz(context)
                }
            }
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { dm?.unregisterDisplayListener(listener) }
    }
    return hz
}

private fun readWearDisplayHz(context: Context): Float = runCatching {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.takeIf { it > 0f } ?: 60f
}.getOrDefault(60f)
