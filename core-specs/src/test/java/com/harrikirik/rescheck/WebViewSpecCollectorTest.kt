package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.WebViewSpecCollector
import com.harrikirik.rescheck.util.WebViewSpecCollector.RawWebViewInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class WebViewSpecCollectorTest {

    @Before
    fun setUp() {
        WebViewSpecCollector.clearCache()
    }

    @After
    fun tearDown() {
        WebViewSpecCollector.clearCache()
    }

    @Test
    fun formatWebViewHeadline_formatsVersionAndPackageCleanly() {
        assertEquals(
            "134.0.6998.135 (com.google.android.webview)",
            WebViewSpecCollector.formatWebViewHeadline(
                RawWebViewInfo("com.google.android.webview", "134.0.6998.135", 699813533L),
            ),
        )
        assertEquals(
            "com.android.chrome",
            WebViewSpecCollector.formatWebViewHeadline(
                RawWebViewInfo("  com.android.chrome  ", null, null),
            ),
        )
        assertEquals(
            "com.android.webview",
            WebViewSpecCollector.formatWebViewHeadline(
                RawWebViewInfo("com.android.webview", "   ", 0L),
            ),
        )
    }

    @Test
    fun mergeInto_insertsAfterJavaVmAndReplacesExistingWebViewEntry() {
        val base = listOf(
            SpecEntry("device_model", SpecCategoryType.DEVICE, "Device", "Model", "Pixel 8 Pro", ""),
            SpecEntry("device_java_vm", SpecCategoryType.DEVICE, "Device", "Java VM", "2.1.0", ""),
            SpecEntry("display_0_id", SpecCategoryType.DISPLAY, "Display", "Display ID", "0", ""),
        )
        val initial = listOf(
            SpecEntry(
                WebViewSpecCollector.WEBVIEW_ENTRY_ID,
                SpecCategoryType.DEVICE,
                "Device",
                "Android System WebView",
                "134.0 (com.google.android.webview)",
                "",
            ),
        )
        val refreshed = listOf(
            SpecEntry(
                WebViewSpecCollector.WEBVIEW_ENTRY_ID,
                SpecCategoryType.DEVICE,
                "Device",
                "Android System WebView",
                "135.0 (com.google.android.webview)",
                "",
            ),
        )

        val merged = WebViewSpecCollector.mergeInto(base, initial)
        assertEquals(
            listOf("device_model", "device_java_vm", "device_webview", "display_0_id"),
            merged.map { it.id },
        )

        val replaced = WebViewSpecCollector.mergeInto(merged, refreshed)
        assertEquals(
            listOf("device_model", "device_java_vm", "device_webview", "display_0_id"),
            replaced.map { it.id },
        )
        assertEquals("135.0 (com.google.android.webview)", replaced[2].value)

        val cleared = WebViewSpecCollector.mergeInto(replaced, emptyList())
        assertEquals(listOf("device_model", "device_java_vm", "display_0_id"), cleared.map { it.id })
    }

    @Test
    fun mergeInto_fallsBackToEndOfDeviceCategoryWhenJavaVmIsAbsent() {
        val base = listOf(
            SpecEntry("device_model", SpecCategoryType.DEVICE, "Device", "Model", "Pixel 8 Pro", ""),
            SpecEntry("display_0_id", SpecCategoryType.DISPLAY, "Display", "Display ID", "0", ""),
        )
        val webView = listOf(
            SpecEntry(
                WebViewSpecCollector.WEBVIEW_ENTRY_ID,
                SpecCategoryType.DEVICE,
                "Device",
                "Android System WebView",
                "134.0 (com.google.android.webview)",
                "",
            ),
        )

        val merged = WebViewSpecCollector.mergeInto(base, webView)
        assertEquals(listOf("device_model", "device_webview", "display_0_id"), merged.map { it.id })
    }
}
