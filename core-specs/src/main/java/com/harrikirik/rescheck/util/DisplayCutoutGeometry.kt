package com.harrikirik.rescheck.util

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class InsetEdgesPx(val left: Int = 0, val top: Int = 0, val right: Int = 0, val bottom: Int = 0) {
    val hasAny: Boolean
        get() = left > 0 || top > 0 || right > 0 || bottom > 0
}

@Immutable
data class CutoutRectPx(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val widthPx: Int
        get() = (right - left).coerceAtLeast(0)

    val heightPx: Int
        get() = (bottom - top).coerceAtLeast(0)
}

@Immutable
data class RoundedCornerRadiiPx(val topLeft: Int = 0, val topRight: Int = 0, val bottomRight: Int = 0, val bottomLeft: Int = 0) {
    val maxRadiusPx: Int
        get() = maxOf(topLeft, topRight, bottomRight, bottomLeft)

    val hasAny: Boolean
        get() = maxRadiusPx > 0
}

@Immutable
data class GridInspectorSnapshot(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val density: Float = 1f,
    val densityDpi: Int = 160,
    val statusBar: InsetEdgesPx = InsetEdgesPx(),
    val navBar: InsetEdgesPx = InsetEdgesPx(),
    val cutouts: List<CutoutRectPx> = emptyList(),
    val roundedCorners: RoundedCornerRadiiPx = RoundedCornerRadiiPx(),
) {
    val widthDp: Int
        get() = DisplayCutoutGeometry.pxToDp(widthPx, density)

    val heightDp: Int
        get() = DisplayCutoutGeometry.pxToDp(heightPx, density)
}

object DisplayCutoutGeometry {

    private const val HALF = 0.5
    private const val TV_OVERSCAN_FRACTION = 0.05f

    /**
     * Exact inset fraction per edge for the largest square inscribed inside a circular Wear OS screen:
     * `(1 - 1 / sqrt(2)) / 2 ≈ 0.14645`.
     */
    val WEAR_INSCRIBED_SQUARE_INSET_FRACTION: Float = ((1.0 - sqrt(HALF)) / 2.0).toFloat()

    /**
     * Standard Android TV 5% overscan safe-area inset fraction on each edge.
     */
    const val TV_OVERSCAN_INSET_FRACTION: Float = TV_OVERSCAN_FRACTION

    fun pxToDp(px: Int, density: Float): Int {
        if (px <= 0 || density <= 0f) return 0
        return (px / density).roundToInt()
    }

    fun inscribedSquareSizePx(diameterPx: Int): Int {
        if (diameterPx <= 0) return 0
        return (diameterPx * sqrt(HALF)).roundToInt()
    }
}
