package com.harrikirik.rescheck.ui.tools

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.harrikirik.rescheck.model.VisualToolType

/**
 * Hosts a full-window interactive visual diagnostic tool above the normal navigation scaffold,
 * managing keepScreenOn, temporary immersive bars, Back navigation, and Escape key handling.
 */
@Composable
fun VisualToolHost(
    tool: VisualToolType,
    wasAppFullscreen: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false,
) {
    val context = LocalContext.current
    val effectiveTvMode = remember(context, isTvMode) { isTvMode || context.isTelevisionDevice() }
    val useImmersiveBars = tool == VisualToolType.UNIFORMITY_TEST || tool == VisualToolType.GRID_CUTOUT_INSPECTOR

    BackHandler(onBack = onClose)
    VisualToolSystemBarsEffect(
        tool = tool,
        useImmersiveBars = useImmersiveBars,
        wasAppFullscreen = wasAppFullscreen,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onClose()
                    true
                } else {
                    false
                }
            },
    ) {
        when (tool) {
            VisualToolType.GRID_CUTOUT_INSPECTOR -> GridCutoutInspectorScreen(
                onClose = onClose,
                isTvMode = effectiveTvMode,
            )
            VisualToolType.UNIFORMITY_TEST -> UniformityTestScreen(
                onClose = onClose,
                isTvMode = effectiveTvMode,
            )
            VisualToolType.REFRESH_RATE_TESTER -> RefreshRateTesterScreen(
                onClose = onClose,
                isTvMode = effectiveTvMode,
            )
            VisualToolType.SPEAKER_CHANNEL_TESTER -> SpeakerChannelTesterScreen(
                onClose = onClose,
                isTvMode = effectiveTvMode,
            )
        }
    }
}

@Composable
private fun VisualToolSystemBarsEffect(
    tool: VisualToolType,
    useImmersiveBars: Boolean,
    wasAppFullscreen: Boolean,
) {
    val view = LocalView.current
    val context = LocalContext.current

    DisposableEffect(view, tool, wasAppFullscreen) {
        val previousKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        val window = context.findHostActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val rootCompat = view.rootWindowInsets?.let { WindowInsetsCompat.toWindowInsetsCompat(it, view) }
        val hadStatusBar = rootCompat?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: !wasAppFullscreen
        val hadNavBar = rootCompat?.isVisible(WindowInsetsCompat.Type.navigationBars()) ?: !wasAppFullscreen
        if (useImmersiveBars && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            view.keepScreenOn = previousKeepScreenOn
            if (useImmersiveBars && controller != null) {
                if (hadStatusBar) controller.show(WindowInsetsCompat.Type.statusBars())
                if (hadNavBar) controller.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }
}

internal fun Context.isTelevisionDevice(): Boolean {
    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

internal tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
