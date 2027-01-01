package com.harrikirik.rescheck.activity

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.OutcomeReceiver
import android.provider.Settings
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import androidx.window.layout.WindowMetricsCalculator
import com.harrikirik.rescheck.BuildConfig
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.ui.AppHostActions
import com.harrikirik.rescheck.ui.ResCheckApp
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.components.WatchReportActions
import com.harrikirik.rescheck.ui.components.WatchReportDialog
import com.harrikirik.rescheck.ui.theme.ResCheckTheme
import com.harrikirik.rescheck.ui.theme.isDarkThemeActive
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DisplayResolutionAnalyzer
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.QaDiagnosticsCollector
import com.harrikirik.rescheck.util.ResCheckPrintHelper
import com.harrikirik.rescheck.util.SpecExportFormatter
import com.harrikirik.rescheck.util.Util
import com.harrikirik.rescheck.wear.PhoneWatchReportClient
import com.harrikirik.rescheck.wear.WatchReportContract
import com.harrikirik.rescheck.wear.WatchReportPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val viewModel: SpecViewModel by viewModels()

    private var lastFoldablePosture: FoldablePosture = FoldablePosture.NOT_FOLDABLE
    private var hasSeenInitialResume = false
    private var lostWindowFocus = false

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (uri == null) {
            viewModel.clearPendingExport()
            return@registerForActivityResult
        }
        handleExportDocumentCreated(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        observeWindowAndDisplays()
        observeWatchReports()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val watchReportState by viewModel.watchReportState.collectAsStateWithLifecycle()
            val darkTheme = isDarkThemeActive(uiState.themeMode)
            val configuration = LocalConfiguration.current
            val insetKey = rememberSystemBarInsetKey()

            LaunchedEffect(darkTheme) {
                configureEdgeToEdgeBars(darkTheme)
            }

            LaunchedEffect(configuration, insetKey) {
                pushEnvironmentSnapshot(lastFoldablePosture)
            }

            val hostActions = remember { buildHostActions() }
            val watchReportActions = remember { buildWatchReportActions() }

            ResCheckTheme(themeMode = uiState.themeMode) {
                ResCheckApp(
                    viewModel = viewModel,
                    hostActions = hostActions,
                )
                if (watchReportState.isVisible) {
                    WatchReportDialog(
                        payload = watchReportState.visiblePayload,
                        isLoading = watchReportState.isLoading,
                        actions = watchReportActions,
                    )
                }
            }
        }

        if (BuildConfig.DEBUG && intent.getBooleanExtra("open_tv", false)) {
            startActivity(Intent(this, TvActivity::class.java))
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

    private fun buildHostActions(): AppHostActions = AppHostActions(
        onExportReport = ::launchExportReport,
        onPrintReport = { entries -> ResCheckPrintHelper.printSpecs(this, entries) },
        onOpenNewWindow = ::openNewWindow,
        onToggleFullscreen = ::toggleFullscreenMode,
        onEmailDeveloper = ::openDeveloperEmail,
        onShareToSocial = ::shareToSocial,
        onOpenUrl = ::openExternalUrl,
        onOpenDisplaySettings = ::openDisplaySettings,
        onExportQaDiagnostics = ::launchQaDiagnosticsExport,
    )

    private fun buildWatchReportActions(): WatchReportActions = WatchReportActions(
        onShare = ::shareWatchReport,
        onCopy = ::copyWatchReport,
        onExport = ::launchWatchReportExport,
        onDismiss = viewModel::dismissWatchReport,
    )

    private fun configureEdgeToEdgeBars(darkTheme: Boolean) {
        val statusStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
        val navDarkScrim = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            DEFAULT_DARK_NAV_SCRIM
        } else {
            Color.TRANSPARENT
        }
        val navStyle = SystemBarStyle.auto(Color.TRANSPARENT, navDarkScrim) { darkTheme }
        enableEdgeToEdge(statusBarStyle = statusStyle, navigationBarStyle = navStyle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == BuildConfig.WATCH_REPORT_SCHEME &&
            data.host == WatchReportContract.DEEP_LINK_HOST
        ) {
            val expectedTs = data.getQueryParameter(WatchReportContract.QUERY_PARAM_TIMESTAMP)?.toLongOrNull()
            viewModel.openWatchReportRequest(expectedTs)
            // Clear consumed deep-link data so activity recreation does not replay the link.
            setIntent(Intent(intent).setData(null))
        }
    }

    private fun observeWatchReports() {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                PhoneWatchReportClient.observeReports(this@MainActivity).collect { update ->
                    viewModel.onWatchReportUpdate(update)
                }
            }
        }
    }

    private fun shareWatchReport(payload: WatchReportPayload) {
        Util.shareText(this, getString(R.string.title_share_with), payload.plainText)
    }

    private fun copyWatchReport(payload: WatchReportPayload) {
        Util.copyToClipboard(this, payload.plainText, true)
    }

    private fun launchWatchReportExport(format: ExportFormat, payload: WatchReportPayload) {
        viewModel.pendingExportIsWatch = true
        viewModel.pendingExportFormat = format
        viewModel.pendingExportContent = formatWatchExportContent(format, payload)
        val safeModel = payload.watchModel.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "rescheck-wear-$safeModel.${format.extension}"
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = format.mimeType
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        createDocumentLauncher.launch(intent)
    }

    private fun formatWatchExportContent(format: ExportFormat, payload: WatchReportPayload): String = when (format) {
        ExportFormat.PLAIN_TEXT -> payload.plainText
        ExportFormat.MARKDOWN -> payload.markdown
        ExportFormat.JSON -> payload.json.ifBlank { payload.plainText }
    }

    private fun handleExportDocumentCreated(uri: Uri) {
        val inMemory = viewModel.pendingExportContent
        val format = viewModel.pendingExportFormat
        val isWatch = viewModel.pendingExportIsWatch
        val isQa = viewModel.pendingExportIsQa
        viewModel.clearPendingExport()

        when {
            isQa -> writeQaDiagnosticsToUri(uri)
            inMemory.isNotEmpty() -> writeExportToUri(uri, inMemory)
            isWatch && format != null -> restoreAndWriteWatchExport(uri, format)
            !isWatch && format != null -> writeExportToUri(uri, formatExportContent(format, viewModel.getExportEntries()))
            else -> Toast.makeText(this, R.string.export_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun restoreAndWriteWatchExport(uri: Uri, format: ExportFormat) {
        lifecycleScope.launch {
            val payload = PhoneWatchReportClient.fetchLatestReport(this@MainActivity)
            val restored = payload?.let { formatWatchExportContent(format, it) }.orEmpty()
            writeExportToUri(uri, restored)
        }
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<KeyboardShortcutGroup>?,
        menu: Menu?,
        deviceId: Int,
    ) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        if (data == null) {
            return
        }
        val navigationGroup = KeyboardShortcutGroup(
            getString(R.string.shortcut_group_navigation),
            listOf(
                KeyboardShortcutInfo(getString(R.string.shortcut_search), KeyEvent.KEYCODE_F, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo(getString(R.string.shortcut_refresh), KeyEvent.KEYCODE_R, KeyEvent.META_CTRL_ON),
            ),
        )
        val clipboardGroup = KeyboardShortcutGroup(
            getString(R.string.shortcut_group_clipboard),
            listOf(
                KeyboardShortcutInfo(
                    getString(R.string.shortcut_copy_selected),
                    KeyEvent.KEYCODE_C,
                    KeyEvent.META_CTRL_ON,
                ),
                KeyboardShortcutInfo(
                    getString(R.string.shortcut_copy_all),
                    KeyEvent.KEYCODE_C,
                    KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON,
                ),
            ),
        )
        val windowGroup = KeyboardShortcutGroup(
            getString(R.string.shortcut_group_window),
            listOf(
                KeyboardShortcutInfo(
                    getString(R.string.shortcut_toggle_layout),
                    KeyEvent.KEYCODE_G,
                    KeyEvent.META_CTRL_ON,
                ),
                KeyboardShortcutInfo(getString(R.string.shortcut_export), KeyEvent.KEYCODE_S, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo(getString(R.string.shortcut_print), KeyEvent.KEYCODE_P, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo(
                    getString(R.string.shortcut_new_window),
                    KeyEvent.KEYCODE_N,
                    KeyEvent.META_CTRL_ON,
                ),
                KeyboardShortcutInfo(
                    getString(R.string.shortcut_display_tools),
                    KeyEvent.KEYCODE_T,
                    KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON,
                ),
            ),
        )
        data.add(navigationGroup)
        data.add(clipboardGroup)
        data.add(windowGroup)
    }

    private fun observeWindowAndDisplays() {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val displayManager = getSystemService(DISPLAY_SERVICE) as? DisplayManager
                val displayListener = object : DisplayManager.DisplayListener {
                    override fun onDisplayAdded(displayId: Int) = pushEnvironmentSnapshot(lastFoldablePosture)
                    override fun onDisplayRemoved(displayId: Int) = pushEnvironmentSnapshot(lastFoldablePosture)
                    override fun onDisplayChanged(displayId: Int) = pushEnvironmentSnapshot(lastFoldablePosture)
                }
                displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
                try {
                    WindowInfoTracker.getOrCreate(this@MainActivity)
                        .windowLayoutInfo(this@MainActivity)
                        .collect { layoutInfo ->
                            lastFoldablePosture = resolveFoldablePosture(layoutInfo)
                            pushEnvironmentSnapshot(lastFoldablePosture)
                        }
                } finally {
                    displayManager?.unregisterDisplayListener(displayListener)
                }
            }
        }
    }

    private fun pushEnvironmentSnapshot(posture: FoldablePosture) {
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

        val snapshot = LiveEnvironmentSnapshot(
            windowWidthDp = widthDp,
            windowHeightDp = heightDp,
            windowWidthPx = bounds.width(),
            windowHeightPx = bounds.height(),
            usableWidthPx = usableWidthPx,
            usableHeightPx = usableHeightPx,
            hostDisplayId = hostDisplayId,
            widthSizeClass = InfoUtil.resolveWidthSizeClassLabel(this, widthDp),
            heightSizeClass = InfoUtil.resolveHeightSizeClassLabel(this, heightDp),
            foldablePosture = posture,
            displayCount = displayCount,
        )
        viewModel.updateEnvironmentSnapshot(snapshot, this)
    }

    @Composable
    private fun rememberSystemBarInsetKey(): List<Int> {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        return listOf(
            insets.getLeft(density, layoutDirection),
            insets.getTop(density),
            insets.getRight(density, layoutDirection),
            insets.getBottom(density),
        )
    }

    private fun resolveFoldablePosture(layoutInfo: WindowLayoutInfo): FoldablePosture {
        val foldingFeature = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            ?: return FoldablePosture.NOT_FOLDABLE
        return if (foldingFeature.state == FoldingFeature.State.HALF_OPENED) {
            if (foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL) {
                FoldablePosture.BOOK
            } else {
                FoldablePosture.TABLETOP
            }
        } else {
            FoldablePosture.FLAT
        }
    }

    private fun launchExportReport(format: ExportFormat, entries: List<SpecEntry>) {
        viewModel.pendingExportIsWatch = false
        viewModel.pendingExportIsQa = false
        viewModel.pendingExportFormat = format
        viewModel.pendingExportContent = formatExportContent(format, entries)
        val safeModel = Build.MODEL.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "rescheck-$safeModel.${format.extension}"
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = format.mimeType
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        createDocumentLauncher.launch(intent)
    }

    private fun launchQaDiagnosticsExport() {
        viewModel.pendingExportIsWatch = false
        viewModel.pendingExportIsQa = true
        viewModel.pendingExportFormat = ExportFormat.MARKDOWN
        viewModel.pendingExportContent = ""
        val safeModel = Build.MODEL.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dateStamp = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val fileName = "rescheck-diagnostics-$safeModel-$dateStamp.md"
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = ExportFormat.MARKDOWN.mimeType
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        createDocumentLauncher.launch(intent)
    }

    private fun writeQaDiagnosticsToUri(uri: Uri) {
        val state = viewModel.uiState.value
        val title = getString(R.string.print_document_title, Build.MODEL)
        val variantLabel = "${BuildConfig.FLAVOR}/${BuildConfig.BUILD_TYPE}"
        lifecycleScope.launch {
            val report = withContext(Dispatchers.IO) {
                runCatching {
                    QaDiagnosticsCollector.buildReport(
                        context = this@MainActivity,
                        entries = state.allEntries,
                        snapshot = state.environmentSnapshot,
                        appVersionName = BuildConfig.VERSION_NAME,
                        buildVariant = variantLabel,
                        documentTitle = title,
                    )
                }.onFailure { Timber.e(it, "Failed to build QA diagnostics report") }.getOrDefault("")
            }
            writeExportToUri(uri, report)
        }
    }

    private fun formatExportContent(format: ExportFormat, entries: List<SpecEntry>): String = when (format) {
        ExportFormat.PLAIN_TEXT -> SpecExportFormatter.toPlainText(entries)
        ExportFormat.MARKDOWN -> SpecExportFormatter.toMarkdown(
            entries,
            getString(R.string.print_document_title, Build.MODEL),
        )
        ExportFormat.JSON -> SpecExportFormatter.toJson(entries)
    }

    private fun writeExportToUri(uri: Uri, content: String) {
        if (content.isEmpty()) {
            Toast.makeText(this, R.string.export_error, Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            val succeeded = withContext(Dispatchers.IO) {
                try {
                    val stream = contentResolver.openOutputStream(uri, "wt")
                        ?: error("Output stream unavailable for URI")
                    stream.bufferedWriter().use { writer ->
                        writer.write(content)
                    }
                    true
                } catch (e: Exception) {
                    Timber.e(e, "Failed to write exported spec report")
                    false
                }
            }
            val messageRes = if (succeeded) R.string.export_success else R.string.export_error
            Toast.makeText(this@MainActivity, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openNewWindow() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT,
            )
        }
        startActivity(intent)
    }

    private fun toggleFullscreenMode() {
        val nextFullscreen = !viewModel.uiState.value.isFullscreen
        val canUseNativeFullscreen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            (isInMultiWindowMode || viewModel.isNativeFullscreen)
        if (canUseNativeFullscreen) {
            val request = if (nextFullscreen) {
                Activity.FULLSCREEN_MODE_REQUEST_ENTER
            } else {
                Activity.FULLSCREEN_MODE_REQUEST_EXIT
            }
            requestFullscreenMode(
                request,
                object : OutcomeReceiver<Void, Throwable> {
                    override fun onResult(result: Void?) {
                        viewModel.isNativeFullscreen = nextFullscreen
                        viewModel.setFullscreen(nextFullscreen)
                    }

                    override fun onError(error: Throwable) {
                        Timber.w(error, "Fullscreen mode request rejected, falling back to immersive bars")
                        viewModel.isNativeFullscreen = false
                        applyImmersiveFullscreen(nextFullscreen)
                    }
                },
            )
        } else {
            viewModel.isNativeFullscreen = false
            applyImmersiveFullscreen(nextFullscreen)
        }
    }

    private fun applyImmersiveFullscreen(enable: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enable) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        viewModel.setFullscreen(enable)
    }

    private fun openDeveloperEmail(subject: String, body: String) {
        val mailtoUri = (
            "mailto:${DeviceHighlightsAnalyzer.DEVELOPER_EMAIL}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
            ).toUri()
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri)
        runCatching {
            startActivity(intent)
        }.onFailure { error ->
            Timber.w(error, "No email app available for developer mailto intent")
            Util.copyToClipboard(this, "$subject\n\n$body", false)
            Toast.makeText(this, R.string.email_no_app_fallback, Toast.LENGTH_LONG).show()
        }
    }

    private fun shareToSocial(platformName: String, composeUrl: String, clipboardText: String) {
        Util.copyToClipboard(this, clipboardText, false)
        Toast.makeText(
            this,
            getString(R.string.social_copied_opening, platformName),
            Toast.LENGTH_SHORT,
        ).show()
        openExternalUrl(composeUrl)
    }

    private fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        runCatching {
            startActivity(intent)
        }.onFailure { error ->
            Timber.w(error, "Unable to open external URL: %s", url)
        }
    }

    private fun openDisplaySettings() {
        val displayIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS)
        val openedDisplay = runCatching { startActivity(displayIntent) }.isSuccess
        if (openedDisplay) return

        val openedFallback = runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }.isSuccess
        if (!openedFallback) {
            Toast.makeText(this, R.string.display_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private val DEFAULT_DARK_NAV_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
