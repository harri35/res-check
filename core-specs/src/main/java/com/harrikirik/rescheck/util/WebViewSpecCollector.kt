package com.harrikirik.rescheck.util

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import androidx.webkit.WebViewCompat
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import timber.log.Timber
import java.util.concurrent.atomic.AtomicLong

/**
 * Queries the active Android System WebView implementation package name and version
 * via [WebViewCompat.getCurrentWebViewPackage] with zero permissions.
 */
object WebViewSpecCollector {

    data class RawWebViewInfo(val packageName: String, val versionName: String? = null, val versionCode: Long? = null)

    data class WebViewSnapshot(val hasWebViewFeature: Boolean = true, val webView: RawWebViewInfo? = null)

    private val cacheLock = Any()
    private val probeGeneration = AtomicLong(0L)

    @Volatile
    private var cached: WebViewSnapshot? = null

    @Volatile
    private var cachedGeneration: Long = 0L

    fun cachedSnapshot(): WebViewSnapshot? = cached

    fun clearCache() {
        synchronized(cacheLock) {
            cachedGeneration = probeGeneration.incrementAndGet()
            cached = null
        }
    }

    /**
     * Probes the active WebView package via Binder IPC. Call from a background dispatcher
     * (e.g. Dispatchers.IO). Subsequent calls return the cached snapshot unless [forceRefresh] is true.
     */
    fun probe(
        context: Context,
        forceRefresh: Boolean = false,
        platformProbe: (Context) -> WebViewSnapshot = ::probePlatform,
    ): WebViewSnapshot {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val generation = probeGeneration.incrementAndGet()
        val snapshot = platformProbe(context)
        synchronized(cacheLock) {
            if (generation >= cachedGeneration) {
                cached = snapshot
                cachedGeneration = generation
            }
            return cached ?: snapshot
        }
    }

    fun buildEntries(context: Context, snapshot: WebViewSnapshot): List<SpecEntry> {
        val info = snapshot.webView
        val value: String
        val chips: List<String>
        val tip: String

        if (info != null) {
            value = formatWebViewHeadline(info)
            chips = buildList {
                add(context.getString(R.string.webview_chip_package, info.packageName))
                info.versionName?.trim()?.takeIf { it.isNotEmpty() }?.let { version ->
                    add(context.getString(R.string.webview_chip_version, version))
                }
                info.versionCode?.takeIf { it > 0L }?.let { code ->
                    add(context.getString(R.string.webview_chip_version_code, code.toString()))
                }
            }
            tip = context.getString(R.string.tip_webview_active)
        } else {
            value = context.getString(
                if (snapshot.hasWebViewFeature) R.string.text_not_available else R.string.text_not_supported,
            )
            chips = emptyList()
            tip = context.getString(R.string.tip_webview_unavailable)
        }

        return listOf(
            SpecEntry(
                id = WEBVIEW_ENTRY_ID,
                categoryType = SpecCategoryType.DEVICE,
                sectionTitle = context.getString(R.string.text_device_general_info),
                key = context.getString(R.string.text_webview),
                value = value,
                description = context.getString(R.string.desc_webview),
                apiReference = "WebViewCompat.getCurrentWebViewPackage(context)",
                developerTip = tip,
                visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                chipValues = chips,
                relatedIds = listOf("device_api_level", "device_security_patch", "device_java_vm"),
            ),
        )
    }

    fun formatWebViewHeadline(info: RawWebViewInfo): String {
        val cleanPackage = info.packageName.trim()
        val cleanVersion = info.versionName?.trim()?.takeIf { it.isNotEmpty() }
        return if (cleanVersion != null) "$cleanVersion ($cleanPackage)" else cleanPackage
    }

    fun mergeInto(
        currentEntries: List<SpecEntry>,
        webViewEntries: List<SpecEntry>,
    ): List<SpecEntry> {
        val withoutWebView = currentEntries.filterNot { it.id == WEBVIEW_ENTRY_ID }
        if (webViewEntries.isEmpty()) return withoutWebView
        val javaVmIndex = withoutWebView.indexOfFirst { it.id == "device_java_vm" }
        val insertIndex = if (javaVmIndex != -1) {
            javaVmIndex + 1
        } else {
            val lastDeviceIndex = withoutWebView.indexOfLast { it.categoryType == SpecCategoryType.DEVICE }
            if (lastDeviceIndex != -1) lastDeviceIndex + 1 else 0
        }
        return buildList(withoutWebView.size + webViewEntries.size) {
            addAll(withoutWebView.subList(0, insertIndex))
            addAll(webViewEntries)
            addAll(withoutWebView.subList(insertIndex, withoutWebView.size))
        }
    }

    const val WEBVIEW_ENTRY_ID = "device_webview"

    private fun probePlatform(context: Context): WebViewSnapshot {
        val hasFeature = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_WEBVIEW)
        }.getOrDefault(false)

        val pkgInfo = runCatching {
            WebViewCompat.getCurrentWebViewPackage(context)
        }.onFailure { error ->
            Timber.w(error, "WebViewSpecCollector -> getCurrentWebViewPackage failed")
        }.getOrNull()

        val rawInfo = pkgInfo?.packageName?.trim()?.takeIf { it.isNotEmpty() }?.let { pkgName ->
            RawWebViewInfo(
                packageName = pkgName,
                versionName = pkgInfo.versionName?.trim()?.takeIf { it.isNotEmpty() },
                versionCode = runCatching { PackageInfoCompat.getLongVersionCode(pkgInfo) }.getOrNull()?.takeIf { it > 0L },
            )
        }
        return WebViewSnapshot(
            hasWebViewFeature = hasFeature || rawInfo != null,
            webView = rawInfo,
        )
    }
}
