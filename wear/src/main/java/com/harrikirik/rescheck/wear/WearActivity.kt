package com.harrikirik.rescheck.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.util.DisplayResolutionAnalyzer
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.wear.ui.WearResCheckApp
import com.harrikirik.rescheck.wear.ui.WearSpecViewModel
import com.harrikirik.rescheck.wear.ui.theme.ResCheckWearTheme
import kotlin.math.roundToInt

class WearActivity : ComponentActivity() {
    private val viewModel: WearSpecViewModel by viewModels()
    private var hasSeenInitialResume = false
    private var lostWindowFocus = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val configuration = LocalConfiguration.current

            LaunchedEffect(configuration) {
                pushEnvironmentSnapshot()
            }

            ResCheckWearTheme {
                WearResCheckApp(
                    uiState = uiState,
                    onSendToPhone = viewModel::sendReportToPhone,
                    onInstallPhoneApp = viewModel::installPhoneApp,
                    onDismissHandoff = viewModel::dismissHandoffFeedback,
                )
            }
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
        val metrics = resources.displayMetrics
        val density = metrics.density.takeIf { it > 0f } ?: 1f
        val widthPx = metrics.widthPixels
        val heightPx = metrics.heightPixels
        val widthDp = (widthPx / density).roundToInt()
        val heightDp = (heightPx / density).roundToInt()
        val hostDisplayId = DisplayResolutionAnalyzer.resolveActivityDisplayId(this)

        viewModel.updateEnvironmentSnapshot(
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = widthDp,
                windowHeightDp = heightDp,
                windowWidthPx = widthPx,
                windowHeightPx = heightPx,
                usableWidthPx = widthPx,
                usableHeightPx = heightPx,
                hostDisplayId = hostDisplayId,
                widthSizeClass = InfoUtil.resolveWidthSizeClassLabel(this, widthDp),
                heightSizeClass = InfoUtil.resolveHeightSizeClassLabel(this, heightDp),
                foldablePosture = FoldablePosture.NOT_FOLDABLE,
                displayCount = 1,
            ),
            context = this,
        )
    }
}
