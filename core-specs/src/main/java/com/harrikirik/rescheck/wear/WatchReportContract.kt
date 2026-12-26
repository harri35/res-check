package com.harrikirik.rescheck.wear

import androidx.compose.runtime.Immutable

/**
 * Shared contract between :wear and :ResCheck for transferring a Wear OS spec report
 * to a paired Android phone via Wear Data Layer (DataClient) and RemoteActivityHelper.
 */
object WatchReportContract {
    const val CAPABILITY_PHONE_RECEIVER = "rescheck_phone_receiver"
    const val PATH_WATCH_REPORT = "/rescheck/watch_report"
    const val DEEP_LINK_SCHEME = "rescheck"
    const val DEEP_LINK_HOST = "watch-report"
    const val DEEP_LINK_URI = "$DEEP_LINK_SCHEME://$DEEP_LINK_HOST"
    const val QUERY_PARAM_TIMESTAMP = "ts"
    const val PLAY_STORE_URI = "market://details?id=com.harrikirik.rescheck"

    const val KEY_WATCH_MODEL = "watch_model"
    const val KEY_TIMESTAMP_MS = "timestamp_ms"
    const val KEY_PLAIN_TEXT = "plain_text"
    const val KEY_MARKDOWN = "markdown"
    const val KEY_JSON = "json"

    fun buildDeepLinkUri(
        timestampMs: Long,
        scheme: String = DEEP_LINK_SCHEME,
    ): String = "$scheme://$DEEP_LINK_HOST?$QUERY_PARAM_TIMESTAMP=$timestampMs"
}

@Immutable
data class WatchReportPayload(val watchModel: String, val timestampMs: Long, val plainText: String, val markdown: String, val json: String)
