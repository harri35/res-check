package com.harrikirik.rescheck.util

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.WindowInsets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.ResolutionExplainerReason
import java.util.Locale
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

    data class RawDisplayMode(val widthPx: Int, val heightPx: Int, val refreshRateHz: Float)

    fun formatUniqueSupportedModes(modes: List<RawDisplayMode>): List<String> = modes
        .filter { it.widthPx > 0 && it.heightPx > 0 && it.refreshRateHz > 0f }
        .map { mode ->
            "${mode.widthPx}x${mode.heightPx} @ ${String.format(Locale.ROOT, "%.2f", mode.refreshRateHz)}Hz"
        }
        .distinct()

    fun resolveHigherResolutionMode(
        activeWidthPx: Int,
        activeHeightPx: Int,
        modes: List<RawDisplayMode>,
    ): Pair<Int, Int>? {
        val activePixels = activeWidthPx.toLong() * activeHeightPx.toLong()
        if (activePixels <= 0L) return null
        val best = modes
            .filter { it.widthPx > 0 && it.heightPx > 0 }
            .maxByOrNull { it.widthPx.toLong() * it.heightPx.toLong() }
            ?: return null
        return (best.widthPx to best.heightPx).takeIf { (w, h) -> w.toLong() * h.toLong() > activePixels }
    }

    fun resolveActivityDisplayId(activity: Activity): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { activity.display?.displayId }.getOrNull() ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            runCatching { activity.windowManager.defaultDisplay?.displayId }.getOrNull()
                ?: Display.DEFAULT_DISPLAY
        }

    fun resolveActivityUsableSizePx(
        activity: Activity,
        windowBounds: Rect,
        density: Float,
    ): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = activity.windowManager.currentWindowMetrics.windowInsets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            val usableW = (windowBounds.width() - insets.left - insets.right).coerceAtLeast(0)
            val usableH = (windowBounds.height() - insets.top - insets.bottom).coerceAtLeast(0)
            return usableW to usableH
        }
        val rootInsets = ViewCompat.getRootWindowInsets(activity.window.decorView)
        if (rootInsets != null) {
            val insets = rootInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val usableW = (windowBounds.width() - insets.left - insets.right).coerceAtLeast(0)
            val usableH = (windowBounds.height() - insets.top - insets.bottom).coerceAtLeast(0)
            return usableW to usableH
        }
        val safeDensity = if (density > 0f) density else 1f
        val conf = activity.resources.configuration
        val usableW = (conf.screenWidthDp.coerceAtLeast(0) * safeDensity).roundToInt()
        val usableH = (conf.screenHeightDp.coerceAtLeast(0) * safeDensity).roundToInt()
        return usableW to usableH
    }

    fun resolveForHostDisplay(
        context: Context,
        snapshot: LiveEnvironmentSnapshot,
    ): ResolutionExplainerDetail? = runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(snapshot.hostDisplayId) ?: return@runCatching null
        val displayMetrics = context.createDisplayContext(display).resources.displayMetrics
        val activeMode = display.mode
        val physW = activeMode.physicalWidth.takeIf { it > 0 } ?: displayMetrics.widthPixels
        val physH = activeMode.physicalHeight.takeIf { it > 0 } ?: displayMetrics.heightPixels
        val conf = context.resources.configuration
        val appDensity = context.resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        val usableWidthPx = if (snapshot.usableWidthPx > 0) {
            snapshot.usableWidthPx
        } else {
            (conf.screenWidthDp.coerceAtLeast(0) * appDensity).roundToInt()
        }
        val usableHeightPx = if (snapshot.usableHeightPx > 0) {
            snapshot.usableHeightPx
        } else {
            (conf.screenHeightDp.coerceAtLeast(0) * appDensity).roundToInt()
        }
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        analyze(
            physicalWidthPx = physW,
            physicalHeightPx = physH,
            windowWidthPx = snapshot.windowWidthPx,
            windowHeightPx = snapshot.windowHeightPx,
            windowWidthDp = snapshot.windowWidthDp,
            windowHeightDp = snapshot.windowHeightDp,
            usableWidthPx = usableWidthPx,
            usableHeightPx = usableHeightPx,
            density = appDensity,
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
        usableWidthPx: Int,
        usableHeightPx: Int,
        density: Float,
        isTvDevice: Boolean,
    ): ResolutionExplainerDetail? {
        if (physicalWidthPx <= 0 || physicalHeightPx <= 0) return null
        val safeDensity = if (density > 0f) density else 1f
        val safeUsableWidthPx = usableWidthPx.coerceAtLeast(0)
        val safeUsableHeightPx = usableHeightPx.coerceAtLeast(0)
        val usableWidthDp = (safeUsableWidthPx / safeDensity).roundToInt()
        val usableHeightDp = (safeUsableHeightPx / safeDensity).roundToInt()

        val resolvedWindowWidthPx = if (windowWidthPx > 0) {
            windowWidthPx
        } else {
            safeUsableWidthPx.coerceAtLeast(physicalWidthPx)
        }
        val resolvedWindowHeightPx = if (windowHeightPx > 0) {
            windowHeightPx
        } else {
            safeUsableHeightPx.coerceAtLeast(physicalHeightPx)
        }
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
            usableWidthPx = safeUsableWidthPx,
            usableHeightPx = safeUsableHeightPx,
            isTvDevice = isTvDevice,
        )

        return ResolutionExplainerDetail(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            windowWidthPx = resolvedWindowWidthPx,
            windowHeightPx = resolvedWindowHeightPx,
            windowWidthDp = resolvedWindowWidthDp,
            windowHeightDp = resolvedWindowHeightDp,
            usableWidthDp = usableWidthDp,
            usableHeightDp = usableHeightDp,
            usableWidthPx = safeUsableWidthPx,
            usableHeightPx = safeUsableHeightPx,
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
