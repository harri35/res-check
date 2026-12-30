@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.ui.tools

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.GridUnitMode
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.CutoutRectPx
import com.harrikirik.rescheck.util.DisplayCutoutGeometry
import com.harrikirik.rescheck.util.GridInspectorSnapshot
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.InsetEdgesPx
import com.harrikirik.rescheck.util.RoundedCornerRadiiPx
import kotlin.math.roundToInt

private const val DP_MINOR_STEP = 16
private const val DP_MAJOR_STEP = 64
private const val PX_MINOR_STEP = 50
private const val PX_MAJOR_STEP = 200
private const val RULER_MINOR_TICK_PX = 10f
private const val RULER_MAJOR_TICK_PX = 20f
private const val HUD_ALPHA = 0.88f
private val GRID_BG_COLOR = Color(0xFF0A121C)
private val GRID_MINOR_COLOR = Color(0x2464B5F6)
private val GRID_MAJOR_COLOR = Color(0x5581D4FA)
private val RULER_TICK_COLOR = Color(0xCCB3E5FC)
private val STATUS_INSET_COLOR = Color(0x5500BCD4)
private val NAV_INSET_COLOR = Color(0x557C4DFF)
private val CUTOUT_FILL_COLOR = Color(0x66FF5252)
private val CUTOUT_STROKE_COLOR = Color(0xFFFF5252)
private val CORNER_ARC_COLOR = Color(0xFFFFCA28)
private val TV_OVERSCAN_COLOR = Color(0xCC69F0AE)

@Composable
fun GridCutoutInspectorScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false,
    previewSnapshot: GridInspectorSnapshot? = null,
) {
    var unitMode by rememberSaveable { mutableStateOf(GridUnitMode.DP) }
    var showHud by rememberSaveable { mutableStateOf(true) }
    val composeDensity = LocalDensity.current
    val density = composeDensity.density
    val densityDpi = LocalConfiguration.current.densityDpi
    val view = LocalView.current
    val insetKey = rememberObservedGridInsets(composeDensity, LocalLayoutDirection.current)
    val canvasFocusRequester = remember { FocusRequester() }
    val hudFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showHud, isTvMode) {
        if (!isTvMode || !showHud) {
            withFrameNanos { }
            runCatching { canvasFocusRequester.requestFocus() }
        }
    }

    val interactionModifier = if (isTvMode) {
        Modifier.focusRequester(canvasFocusRequester).focusable(enabled = !showHud)
    } else {
        Modifier
            .focusRequester(canvasFocusRequester)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { showHud = !showHud },
            )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(GRID_BG_COLOR)
            .onPreviewKeyEvent { event ->
                handleGridKeyEvent(event, showHud = showHud, isTvMode = isTvMode) { showHud = !showHud }
            }
            .then(interactionModifier),
    ) {
        val widthPx = with(composeDensity) { maxWidth.toPx().roundToInt() }
        val heightPx = with(composeDensity) { maxHeight.toPx().roundToInt() }
        val snapshot = previewSnapshot ?: remember(view, widthPx, heightPx, density, densityDpi, insetKey) {
            readGridInspectorSnapshot(view, widthPx, heightPx, density, densityDpi)
        }

        GridInspectorCanvas(
            snapshot = snapshot,
            unitMode = unitMode,
            isTvMode = isTvMode,
            modifier = Modifier.fillMaxSize(),
        )

        GridInspectorHudOverlay(
            showHud = showHud,
            snapshot = snapshot,
            unitMode = unitMode,
            isTvMode = isTvMode,
            hudFocusRequester = hudFocusRequester,
            onUnitModeChange = { unitMode = it },
            onHideOverlay = { showHud = false },
            onClose = onClose,
        )
    }
}

private fun handleGridKeyEvent(
    event: androidx.compose.ui.input.key.KeyEvent,
    showHud: Boolean,
    isTvMode: Boolean,
    onToggleHud: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) return false
    val isActivationKey = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.Spacebar
    val shouldRestoreHiddenTvHud = isTvMode && !showHud && isActivationKey
    return if (event.key == Key.H || shouldRestoreHiddenTvHud) {
        onToggleHud()
        true
    } else {
        false
    }
}

@Suppress("LongParameterList")
@Composable
private fun BoxScope.GridInspectorHudOverlay(
    showHud: Boolean,
    snapshot: GridInspectorSnapshot,
    unitMode: GridUnitMode,
    isTvMode: Boolean,
    hudFocusRequester: FocusRequester,
    onUnitModeChange: (GridUnitMode) -> Unit,
    onHideOverlay: () -> Unit,
    onClose: () -> Unit,
) {
    AnimatedVisibility(
        visible = showHud,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center),
    ) {
        GridInspectorHudCard(
            showHud = showHud,
            snapshot = snapshot,
            unitMode = unitMode,
            isTvMode = isTvMode,
            hudFocusRequester = hudFocusRequester,
            onUnitModeChange = onUnitModeChange,
            onHideOverlay = onHideOverlay,
            onClose = onClose,
        )
    }

    if (!isTvMode) {
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            GridCloseChip(onClose = onClose)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun rememberObservedGridInsets(
    density: Density,
    layoutDirection: LayoutDirection,
): Triple<InsetEdgesPx, InsetEdgesPx, InsetEdgesPx> = Triple(
    WindowInsets.statusBarsIgnoringVisibility.toInsetEdgesPx(density, layoutDirection),
    WindowInsets.navigationBarsIgnoringVisibility.toInsetEdgesPx(density, layoutDirection),
    WindowInsets.displayCutout.toInsetEdgesPx(density, layoutDirection),
)

@Composable
private fun GridInspectorCanvas(
    snapshot: GridInspectorSnapshot,
    unitMode: GridUnitMode,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawGridAndRulers(snapshot.density, unitMode)
        drawInsetBands(snapshot.statusBar, STATUS_INSET_COLOR)
        drawInsetBands(snapshot.navBar, NAV_INSET_COLOR)
        drawCutoutBoxes(snapshot.cutouts)
        drawRoundedCornerArcs(snapshot.roundedCorners)
        if (isTvMode) {
            drawTvOverscanBox()
        }
    }
}

private fun DrawScope.drawGridAndRulers(density: Float, unitMode: GridUnitMode) {
    val safeDensity = if (density > 0f) density else 1f
    val minorStepPx = if (unitMode == GridUnitMode.DP) DP_MINOR_STEP * safeDensity else PX_MINOR_STEP.toFloat()
    val majorEvery = if (unitMode == GridUnitMode.DP) DP_MAJOR_STEP / DP_MINOR_STEP else PX_MAJOR_STEP / PX_MINOR_STEP
    if (minorStepPx < 2f) return

    drawAxisGridLines(vertical = true, limit = size.width, minorStepPx = minorStepPx, majorEvery = majorEvery)
    drawAxisGridLines(vertical = false, limit = size.height, minorStepPx = minorStepPx, majorEvery = majorEvery)
}

private fun DrawScope.drawAxisGridLines(
    vertical: Boolean,
    limit: Float,
    minorStepPx: Float,
    majorEvery: Int,
) {
    var index = 0
    var pos = 0f
    while (pos <= limit) {
        val isMajor = index % majorEvery == 0
        val lineColor = if (isMajor) GRID_MAJOR_COLOR else GRID_MINOR_COLOR
        val lineWidth = if (isMajor) 1.5f else 1f
        val tickLen = if (isMajor) RULER_MAJOR_TICK_PX else RULER_MINOR_TICK_PX
        val tickWidth = if (isMajor) 2f else 1f
        if (vertical) {
            drawLine(lineColor, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = lineWidth)
            drawLine(RULER_TICK_COLOR, Offset(pos, 0f), Offset(pos, tickLen), strokeWidth = tickWidth)
        } else {
            drawLine(lineColor, Offset(0f, pos), Offset(size.width, pos), strokeWidth = lineWidth)
            drawLine(RULER_TICK_COLOR, Offset(0f, pos), Offset(tickLen, pos), strokeWidth = tickWidth)
        }
        pos += minorStepPx
        index++
    }
}

private fun DrawScope.drawInsetBands(insets: InsetEdgesPx, color: Color) {
    if (insets.top > 0) {
        drawRect(color = color, topLeft = Offset.Zero, size = Size(size.width, insets.top.toFloat()))
    }
    if (insets.bottom > 0) {
        val h = insets.bottom.toFloat()
        drawRect(color = color, topLeft = Offset(0f, size.height - h), size = Size(size.width, h))
    }
    if (insets.left > 0) {
        drawRect(color = color, topLeft = Offset.Zero, size = Size(insets.left.toFloat(), size.height))
    }
    if (insets.right > 0) {
        val w = insets.right.toFloat()
        drawRect(color = color, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
    }
}

private fun DrawScope.drawCutoutBoxes(cutouts: List<CutoutRectPx>) {
    for (cutout in cutouts) {
        val topLeft = Offset(cutout.left.toFloat(), cutout.top.toFloat())
        val rectSize = Size(cutout.widthPx.toFloat(), cutout.heightPx.toFloat())
        drawRect(color = CUTOUT_FILL_COLOR, topLeft = topLeft, size = rectSize)
        drawRect(color = CUTOUT_STROKE_COLOR, topLeft = topLeft, size = rectSize, style = Stroke(width = 3f))
    }
}

private fun DrawScope.drawRoundedCornerArcs(radii: RoundedCornerRadiiPx) {
    if (!radii.hasAny) return
    val stroke = Stroke(width = 3f)
    if (radii.topLeft > 0) {
        val d = radii.topLeft * 2f
        drawArc(CORNER_ARC_COLOR, 180f, 90f, false, Offset.Zero, Size(d, d), style = stroke)
    }
    if (radii.topRight > 0) {
        val d = radii.topRight * 2f
        drawArc(CORNER_ARC_COLOR, 270f, 90f, false, Offset(size.width - d, 0f), Size(d, d), style = stroke)
    }
    if (radii.bottomRight > 0) {
        val d = radii.bottomRight * 2f
        drawArc(
            CORNER_ARC_COLOR,
            0f,
            90f,
            false,
            Offset(size.width - d, size.height - d),
            Size(d, d),
            style = stroke,
        )
    }
    if (radii.bottomLeft > 0) {
        val d = radii.bottomLeft * 2f
        drawArc(CORNER_ARC_COLOR, 90f, 90f, false, Offset(0f, size.height - d), Size(d, d), style = stroke)
    }
}

private fun DrawScope.drawTvOverscanBox() {
    val dx = size.width * DisplayCutoutGeometry.TV_OVERSCAN_INSET_FRACTION
    val dy = size.height * DisplayCutoutGeometry.TV_OVERSCAN_INSET_FRACTION
    drawRect(
        color = TV_OVERSCAN_COLOR,
        topLeft = Offset(dx, dy),
        size = Size(size.width - dx * 2f, size.height - dy * 2f),
        style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
    )
}

@Composable
private fun GridCloseChip(onClose: () -> Unit) {
    Surface(
        onClick = onClose,
        color = Color(0xFF101824).copy(alpha = HUD_ALPHA),
        contentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .sizeIn(minHeight = 48.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = ResCheckIcons.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.action_close),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun GridInspectorHudCard(
    showHud: Boolean,
    snapshot: GridInspectorSnapshot,
    unitMode: GridUnitMode,
    isTvMode: Boolean,
    hudFocusRequester: FocusRequester,
    onUnitModeChange: (GridUnitMode) -> Unit,
    onHideOverlay: () -> Unit,
    onClose: () -> Unit,
) {
    if (isTvMode) {
        LaunchedEffect(showHud) {
            if (showHud) {
                withFrameNanos { }
                runCatching { hudFocusRequester.requestFocus() }
            }
        }
    }

    Surface(
        color = Color(0xFF101824).copy(alpha = HUD_ALPHA),
        contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 6.dp,
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 380.dp)
            .pointerInput(Unit) { detectTapGestures {} },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.tool_grid_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            GridHudMetrics(snapshot = snapshot, isTvMode = isTvMode)
            GridUnitToggleRow(
                unitMode = unitMode,
                onUnitModeChange = onUnitModeChange,
                firstButtonFocusRequester = if (isTvMode) hudFocusRequester else null,
            )
            if (isTvMode) {
                GridTvActionsRow(onHideOverlay = onHideOverlay, onClose = onClose)
            }
            Text(
                text = stringResource(if (isTvMode) R.string.tool_grid_tv_hint else R.string.tool_grid_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB0BEC5),
            )
        }
    }
}

@Composable
private fun GridTvActionsRow(
    onHideOverlay: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GridHudActionButton(
            label = stringResource(R.string.tool_grid_hide_overlay),
            selected = false,
            onClick = onHideOverlay,
            modifier = Modifier.weight(1f),
        )
        GridHudActionButton(
            label = stringResource(R.string.action_close),
            selected = false,
            onClick = onClose,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GridHudMetrics(snapshot: GridInspectorSnapshot, isTvMode: Boolean) {
    val windowValue = "${stringResource(R.string.tool_grid_fmt_dp, snapshot.widthDp, snapshot.heightDp)} · " +
        stringResource(R.string.tool_grid_fmt_px, snapshot.widthPx, snapshot.heightPx)
    val densityBucket = InfoUtil.getDensityBucketName(snapshot.densityDpi)
    val densityValue = stringResource(R.string.tool_grid_fmt_density, snapshot.densityDpi, densityBucket)
    val statusPx = maxOf(snapshot.statusBar.top, snapshot.statusBar.bottom, snapshot.statusBar.left, snapshot.statusBar.right)
    val navPx = maxOf(snapshot.navBar.bottom, snapshot.navBar.top, snapshot.navBar.left, snapshot.navBar.right)

    GridMetricLine(stringResource(R.string.tool_grid_window_label), windowValue)
    GridMetricLine(stringResource(R.string.tool_grid_density_label), densityValue)
    GridMetricLine(
        stringResource(R.string.tool_grid_status_bar_label),
        formatInsetLabel(statusPx, snapshot.density),
    )
    GridMetricLine(
        stringResource(R.string.tool_grid_nav_bar_label),
        formatInsetLabel(navPx, snapshot.density),
    )

    val cutoutText = if (snapshot.cutouts.isEmpty()) {
        stringResource(R.string.tool_grid_none)
    } else {
        snapshot.cutouts.map { cutout ->
            stringResource(R.string.tool_grid_fmt_cutout_size, cutout.widthPx, cutout.heightPx)
        }.joinToString(", ")
    }
    GridMetricLine(stringResource(R.string.tool_grid_cutouts_label), cutoutText)

    if (snapshot.roundedCorners.hasAny) {
        val maxPx = snapshot.roundedCorners.maxRadiusPx
        val maxDp = DisplayCutoutGeometry.pxToDp(maxPx, snapshot.density)
        GridMetricLine(
            stringResource(R.string.tool_grid_corners_label),
            stringResource(R.string.tool_grid_fmt_corner_max, maxDp, maxPx),
        )
    }
    if (isTvMode) {
        val safeW = (snapshot.widthPx * (1f - 2f * DisplayCutoutGeometry.TV_OVERSCAN_INSET_FRACTION)).roundToInt()
        val safeH = (snapshot.heightPx * (1f - 2f * DisplayCutoutGeometry.TV_OVERSCAN_INSET_FRACTION)).roundToInt()
        GridMetricLine(
            stringResource(R.string.tool_grid_tv_overscan_label),
            stringResource(R.string.tool_grid_fmt_px, safeW, safeH),
        )
    }
}

@Composable
private fun formatInsetLabel(px: Int, density: Float): String = if (px <= 0) {
    stringResource(R.string.tool_grid_none)
} else {
    stringResource(R.string.tool_grid_fmt_dp_px, DisplayCutoutGeometry.pxToDp(px, density), px)
}

@Composable
private fun GridMetricLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFB0BEC5),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

@Composable
private fun GridUnitToggleRow(
    unitMode: GridUnitMode,
    onUnitModeChange: (GridUnitMode) -> Unit,
    firstButtonFocusRequester: FocusRequester? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GridHudActionButton(
            label = stringResource(R.string.tool_grid_unit_dp),
            selected = unitMode == GridUnitMode.DP,
            onClick = { onUnitModeChange(GridUnitMode.DP) },
            modifier = Modifier
                .weight(1f)
                .then(if (firstButtonFocusRequester != null) Modifier.focusRequester(firstButtonFocusRequester) else Modifier),
        )
        GridHudActionButton(
            label = stringResource(R.string.tool_grid_unit_px),
            selected = unitMode == GridUnitMode.PX,
            onClick = { onUnitModeChange(GridUnitMode.PX) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GridHudActionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        isFocused -> Color.White.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else Color.White
    val border = when {
        isFocused -> BorderStroke(2.dp, Color.White)
        selected -> BorderStroke(1.dp, MaterialTheme.colorScheme.secondaryContainer)
        else -> BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
    }

    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        interactionSource = interactionSource,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        border = border,
    ) {
        Text(text = label, maxLines = 1)
    }
}

private fun WindowInsets.toInsetEdgesPx(density: Density, layoutDirection: LayoutDirection): InsetEdgesPx = InsetEdgesPx(
    left = getLeft(density, layoutDirection),
    top = getTop(density),
    right = getRight(density, layoutDirection),
    bottom = getBottom(density),
)

private fun readGridInspectorSnapshot(
    view: View,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    densityDpi: Int,
): GridInspectorSnapshot {
    val rootInsets = view.rootWindowInsets
    val compat = rootInsets?.let { WindowInsetsCompat.toWindowInsetsCompat(it, view) }
    val status = compat?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
    val nav = compat?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
    val cutouts = compat?.displayCutout?.boundingRects.orEmpty().map { rect ->
        CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
    }
    val corners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && rootInsets != null) {
        RoundedCornerRadiiPx(
            topLeft = rootInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
            topRight = rootInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
            bottomRight = rootInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0,
            bottomLeft = rootInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0,
        )
    } else {
        RoundedCornerRadiiPx()
    }
    return GridInspectorSnapshot(
        widthPx = widthPx,
        heightPx = heightPx,
        density = density,
        densityDpi = densityDpi,
        statusBar = status?.let { InsetEdgesPx(it.left, it.top, it.right, it.bottom) } ?: InsetEdgesPx(),
        navBar = nav?.let { InsetEdgesPx(it.left, it.top, it.right, it.bottom) } ?: InsetEdgesPx(),
        cutouts = cutouts,
        roundedCorners = corners,
    )
}
