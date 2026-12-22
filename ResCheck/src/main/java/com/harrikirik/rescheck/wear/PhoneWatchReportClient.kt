package com.harrikirik.rescheck.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import timber.log.Timber

/**
 * Safely reads Wear OS spec reports synced via Wear Data Layer (DataClient).
 * Gracefully no-ops on devices without Google Play Services (e.g., Fire TV or AOSP devices).
 */
object PhoneWatchReportClient {

    suspend fun fetchLatestReport(context: Context): WatchReportPayload? = try {
        val uri = Uri.Builder()
            .scheme("wear")
            .authority("*")
            .path(WatchReportContract.PATH_WATCH_REPORT)
            .build()
        val buffer = Wearable.getDataClient(context)
            .getDataItems(uri, DataClient.FILTER_LITERAL)
            .await()
        try {
            buffer.mapNotNull(::parseDataItem).maxByOrNull { it.timestampMs }
        } finally {
            buffer.release()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Unable to read synced Wear OS report from DataClient")
        null
    }

    fun observeIncomingReports(context: Context): Flow<WatchReportPayload> = callbackFlow {
        val client = runCatching { Wearable.getDataClient(context) }.getOrNull()
        if (client == null) {
            close()
            return@callbackFlow
        }
        val listener = DataClient.OnDataChangedListener { events ->
            for (event in events) {
                if (event.type == DataEvent.TYPE_CHANGED &&
                    event.dataItem.uri.path == WatchReportContract.PATH_WATCH_REPORT
                ) {
                    parseDataItem(event.dataItem)?.let { trySend(it) }
                }
            }
        }
        val added = runCatching {
            client.addListener(listener)
            true
        }.getOrDefault(false)
        if (!added) {
            close()
            return@callbackFlow
        }
        awaitClose {
            runCatching { client.removeListener(listener) }
        }
    }

    private fun parseDataItem(item: DataItem): WatchReportPayload? {
        val dataMap = runCatching { DataMapItem.fromDataItem(item).dataMap }.getOrNull() ?: return null
        val plainText = dataMap.getString(WatchReportContract.KEY_PLAIN_TEXT).orEmpty()
        if (plainText.isBlank()) return null
        val watchModel = dataMap.getString(WatchReportContract.KEY_WATCH_MODEL).orEmpty().ifBlank { "Wear OS" }
        val timestampMs = dataMap.getLong(WatchReportContract.KEY_TIMESTAMP_MS)
        val markdown = dataMap.getString(WatchReportContract.KEY_MARKDOWN).orEmpty().ifBlank { plainText }
        val json = dataMap.getString(WatchReportContract.KEY_JSON).orEmpty()
        return WatchReportPayload(
            watchModel = watchModel,
            timestampMs = timestampMs,
            plainText = plainText,
            markdown = markdown,
            json = json,
        )
    }
}
