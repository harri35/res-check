package com.harrikirik.rescheck.activity

import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.window.layout.WindowMetricsCalculator
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.TvSpecScreen
import com.harrikirik.rescheck.util.DisplayResolutionAnalyzer
import com.harrikirik.rescheck.util.InfoUtil
import kotlin.math.roundToInt

class TvActivity : ComponentActivity() {
    private val viewModel: SpecViewModel by viewModels()
    private var hasSeenInitialResume = false
    private var lostWindowFocus = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val darkBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBarStyle, navigationBarStyle = darkBarStyle)
        super.onCreate(savedInstanceState)

        setContent {
            val configuration = LocalConfiguration.current
            LaunchedEffect(configuration) {
                pushEnvironmentSnapshot()
            }
            TvSpecScreen(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasSeenInitialResume) {
            viewModel.refreshAudioOnForegroundReturn()
        } else {
            hasSeenInitialResume = true
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            lostWindowFocus = true
        } else if (lostWindowFocus) {
            lostWindowFocus = false
            viewModel.refreshAudioOnForegroundReturn()
        }
    }

    private fun pushEnvironmentSnapshot() {
        val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this)
        val bounds = metrics.bounds
        val density = resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        val widthDp = (bounds.width() / density).roundToInt()
        val heightDp = (bounds.height() / density).roundToInt()
        val (usableWidthPx, usableHeightPx) = DisplayResolutionAnalyzer.resolveActivityUsableSizePx(
            activity = this,
            windowBounds = bounds,
            density = density,
        )
        val hostDisplayId = DisplayResolutionAnalyzer.resolveActivityDisplayId(this)
        val displayManager = getSystemService(DISPLAY_SERVICE) as? DisplayManager
        val displayCount = displayManager?.displays?.size ?: 1

        viewModel.updateEnvironmentSnapshot(
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = widthDp,
                windowHeightDp = heightDp,
                windowWidthPx = bounds.width(),
                windowHeightPx = bounds.height(),
                usableWidthPx = usableWidthPx,
                usableHeightPx = usableHeightPx,
                hostDisplayId = hostDisplayId,
                widthSizeClass = InfoUtil.resolveWidthSizeClassLabel(this, widthDp),
                heightSizeClass = InfoUtil.resolveHeightSizeClassLabel(this, heightDp),
                foldablePosture = FoldablePosture.NOT_FOLDABLE,
                displayCount = displayCount,
            ),
            context = this,
        )
    }
}
