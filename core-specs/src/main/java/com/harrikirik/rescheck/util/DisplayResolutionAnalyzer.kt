package com.harrikirik.rescheck.util

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.view.Display
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.ResolutionExplainerReason
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin analyzer comparing physical panel/output resolution against the current app window
 * and usable app area (excluding system bars/cutouts) to explain common Android resolution discrepancies.
 */
object DisplayResolutionAnalyzer {

    private const val TV_SCALING_AREA_RATIO = 1.25
    private const val WINDOW_MATCH_TOLERANCE_PX = 24
    private const val USABLE_DIFF_TOLERANCE_PX = 16

    fun resolveForDefaultDisplay(
        context: Context,
        snapshot: LiveEnvironmentSnapshot,
    ): ResolutionExplainerDetail? = runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching null
        val displayMetrics = context.createDisplayContext(display).resources.displayMetrics
        val activeMode = display.mode
        val physW = activeMode.physicalWidth.takeIf { it > 0 } ?: displayMetrics.widthPixels
        val physH = activeMode.physicalHeight.takeIf { it > 0 } ?: displayMetrics.heightPixels
        val conf = context.resources.configuration
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        analyze(
            physicalWidthPx = physW,
            physicalHeightPx = physH,
            windowWidthPx = snapshot.windowWidthPx,
            windowHeightPx = snapshot.windowHeightPx,
            windowWidthDp = snapshot.windowWidthDp,
            windowHeightDp = snapshot.windowHeightDp,
            usableWidthDp = conf.screenWidthDp,
            usableHeightDp = conf.screenHeightDp,
            density = context.resources.displayMetrics.density,
            isTvDevice = isTv,
        )
    }.getOrNull()

    @Suppress("LongParameterList")
    fun analyze(
        physicalWidthPx: Int,
        physicalHeightPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int,
        windowWidthDp: Int,
        windowHeightDp: Int,
        usableWidthDp: Int,
        usableHeightDp: Int,
        density: Float,
        isTvDevice: Boolean,
    ): ResolutionExplainerDetail? {
        if (physicalWidthPx <= 0 || physicalHeightPx <= 0) return null
        val safeDensity = if (density > 0f) density else 1f
        val safeUsableW = usableWidthDp.coerceAtLeast(0)
        val safeUsableH = usableHeightDp.coerceAtLeast(0)
        val usableWidthPx = (safeUsableW * safeDensity).roundToInt()
        val usableHeightPx = (safeUsableH * safeDensity).roundToInt()

        val resolvedWindowWidthPx = if (windowWidthPx > 0) windowWidthPx else usableWidthPx.coerceAtLeast(physicalWidthPx)
        val resolvedWindowHeightPx = if (windowHeightPx > 0) windowHeightPx else usableHeightPx.coerceAtLeast(physicalHeightPx)
        val resolvedWindowWidthDp = if (windowWidthDp > 0) {
            windowWidthDp
        } else {
            (resolvedWindowWidthPx / safeDensity).roundToInt()
        }
        val resolvedWindowHeightDp = if (windowHeightDp > 0) {
            windowHeightDp
        } else {
            (resolvedWindowHeightPx / safeDensity).roundToInt()
        }

        val reason = classifyReason(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            windowWidthPx = resolvedWindowWidthPx,
            windowHeightPx = resolvedWindowHeightPx,
            usableWidthPx = usableWidthPx,
            usableHeightPx = usableHeightPx,
            isTvDevice = isTvDevice,
        )

        return ResolutionExplainerDetail(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            windowWidthPx = resolvedWindowWidthPx,
            windowHeightPx = resolvedWindowHeightPx,
            windowWidthDp = resolvedWindowWidthDp,
            windowHeightDp = resolvedWindowHeightDp,
            usableWidthDp = safeUsableW,
            usableHeightDp = safeUsableH,
            usableWidthPx = usableWidthPx,
            usableHeightPx = usableHeightPx,
            reason = reason,
        )
    }

    @Suppress("LongParameterList")
    private fun classifyReason(
        physicalWidthPx: Int,
        physicalHeightPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int,
        usableWidthPx: Int,
        usableHeightPx: Int,
        isTvDevice: Boolean,
    ): ResolutionExplainerReason {
        val physShort = min(physicalWidthPx, physicalHeightPx)
        val physLong = max(physicalWidthPx, physicalHeightPx)
        val winShort = min(windowWidthPx, windowHeightPx)
        val winLong = max(windowWidthPx, windowHeightPx)
        val physArea = physicalWidthPx.toLong() * physicalHeightPx.toLong()
        val winArea = windowWidthPx.toLong() * windowHeightPx.toLong()

        val windowMatchesPhysical = abs(physShort - winShort) <= WINDOW_MATCH_TOLERANCE_PX &&
            abs(physLong - winLong) <= WINDOW_MATCH_TOLERANCE_PX

        val usableShort = min(usableWidthPx, usableHeightPx)
        val usableLong = max(usableWidthPx, usableHeightPx)
        val hasPositiveUsable = usableShort > 0 && usableLong > 0
        val shortDiffers = physShort - usableShort > USABLE_DIFF_TOLERANCE_PX
        val longDiffers = physLong - usableLong > USABLE_DIFF_TOLERANCE_PX
        val usableSmallerThanPhysical = hasPositiveUsable && (shortDiffers || longDiffers)

        return when {
            isTvDevice && winArea > 0L && physArea >= (winArea * TV_SCALING_AREA_RATIO).toLong() -> {
                ResolutionExplainerReason.TV_UI_SCALING
            }
            !windowMatchesPhysical -> {
                ResolutionExplainerReason.MULTI_WINDOW_OR_SCALED
            }
            usableSmallerThanPhysical -> {
                ResolutionExplainerReason.SYSTEM_BARS_AND_CUTOUTS
            }
            else -> {
                ResolutionExplainerReason.EXACT_MATCH
            }
        }
    }
}
