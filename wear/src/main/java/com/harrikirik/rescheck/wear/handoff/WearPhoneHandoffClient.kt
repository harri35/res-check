package com.harrikirik.rescheck.wear.handoff

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.common.util.concurrent.ListenableFuture
import com.harrikirik.rescheck.wear.BuildConfig
import com.harrikirik.rescheck.wear.WatchReportContract
import com.harrikirik.rescheck.wear.WatchReportPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.concurrent.ExecutionException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface PhoneHandoffResult {
    data object OpenedOnPhone : PhoneHandoffResult
    data class PhoneAppMissing(val targetNodeId: String?) : PhoneHandoffResult
    data object NoPhoneConnected : PhoneHandoffResult
    data object Error : PhoneHandoffResult
}

/**
 * Transfers a watch spec report to the paired Android phone using Wear Data Layer (DataClient)
 * and opens ResCheck on the phone via RemoteActivityHelper with zero runtime permissions.
 */
class WearPhoneHandoffClient(private val context: Context) {

    suspend fun sendReportToPhone(payload: WatchReportPayload): PhoneHandoffResult = try {
        val capabilityInfo = Wearable.getCapabilityClient(context)
            .getCapability(WatchReportContract.CAPABILITY_PHONE_RECEIVER, CapabilityClient.FILTER_REACHABLE)
            .await()
        val receiverNode = capabilityInfo.nodes.firstOrNull { it.isNearby } ?: capabilityInfo.nodes.firstOrNull()

        if (receiverNode != null) {
            val request = PutDataMapRequest.create(WatchReportContract.PATH_WATCH_REPORT).apply {
                dataMap.putString(WatchReportContract.KEY_WATCH_MODEL, payload.watchModel)
                dataMap.putLong(WatchReportContract.KEY_TIMESTAMP_MS, payload.timestampMs)
                dataMap.putString(WatchReportContract.KEY_PLAIN_TEXT, payload.plainText)
                dataMap.putString(WatchReportContract.KEY_MARKDOWN, payload.markdown)
                dataMap.putString(WatchReportContract.KEY_JSON, payload.json)
            }.asPutDataRequest().setUrgent()

            Wearable.getDataClient(context).putDataItem(request).await()
            launchRemoteUri(
                WatchReportContract.buildDeepLinkUri(payload.timestampMs, BuildConfig.WATCH_REPORT_SCHEME),
                receiverNode.id,
            )
            PhoneHandoffResult.OpenedOnPhone
        } else {
            val connectedNodes = Wearable.getNodeClient(context).connectedNodes.await()
            val phoneNode = connectedNodes.firstOrNull { it.isNearby } ?: connectedNodes.firstOrNull()
            if (phoneNode != null) {
                PhoneHandoffResult.PhoneAppMissing(phoneNode.id)
            } else {
                PhoneHandoffResult.NoPhoneConnected
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Failed to hand off watch spec report to paired phone")
        PhoneHandoffResult.Error
    }

    suspend fun openPlayStoreOnPhone(targetNodeId: String? = null): Boolean = try {
        launchRemoteUri(WatchReportContract.PLAY_STORE_URI, targetNodeId)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Failed to open Play Store on paired phone")
        false
    }

    private suspend fun launchRemoteUri(uriString: String, targetNodeId: String?) {
        val intent = Intent(Intent.ACTION_VIEW)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setData(uriString.toUri())
        val helper = RemoteActivityHelper(context)
        helper.startRemoteActivity(intent, targetNodeId).awaitResult(context)
    }
}

private suspend fun <T> ListenableFuture<T>.awaitResult(context: Context): T =
    suspendCancellableCoroutine { continuation ->
        addListener(
            {
                try {
                    continuation.resume(get())
                } catch (e: ExecutionException) {
                    continuation.resumeWithException(e.cause ?: e)
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        continuation.invokeOnCancellation { cancel(false) }
    }
