package com.harrikirik.rescheck.util

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.Closeable
import java.util.concurrent.Executor

/**
 * Zero-permission observer for live audio route hot-plugs ([AudioDeviceCallback]) and
 * Android 12L+ [Spatializer] state / head-tracker changes.
 *
 * Call [Closeable.close] (e.g. from `ViewModel.onCleared`) to unregister all listeners.
 */
object AudioRouteChangeMonitor {

    const val ROUTE_CHANGE_DEBOUNCE_MS = 250L

    fun register(context: Context, onAudioChanged: () -> Unit): Closeable {
        val audioManager = runCatching {
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull() ?: return Closeable {}

        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                if (!addedDevices.isNullOrEmpty()) onAudioChanged()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                if (!removedDevices.isNullOrEmpty()) onAudioChanged()
            }
        }
        val deviceRegistered = runCatching {
            audioManager.registerAudioDeviceCallback(deviceCallback, null)
            true
        }.getOrDefault(false)

        val spatialCloseable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            registerSpatializerListeners(context, audioManager, onAudioChanged)
        } else {
            null
        }

        return Closeable {
            if (deviceRegistered) {
                runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
            }
            runCatching { spatialCloseable?.close() }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S_V2)
    private fun registerSpatializerListeners(
        context: Context,
        audioManager: AudioManager,
        onAudioChanged: () -> Unit,
    ): Closeable? = runCatching {
        val spatializer = audioManager.spatializer
        val executor: Executor = context.mainExecutor
        val stateListener = object : Spatializer.OnSpatializerStateChangedListener {
            override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) = onAudioChanged()

            override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) = onAudioChanged()
        }
        spatializer.addOnSpatializerStateChangedListener(executor, stateListener)

        val headTrackerCloseable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerHeadTrackerListener(spatializer, executor, onAudioChanged)
        } else {
            null
        }

        Closeable {
            runCatching { spatializer.removeOnSpatializerStateChangedListener(stateListener) }
            runCatching { headTrackerCloseable?.close() }
        }
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun registerHeadTrackerListener(
        spatializer: Spatializer,
        executor: Executor,
        onAudioChanged: () -> Unit,
    ): Closeable? = runCatching {
        val listener = Spatializer.OnHeadTrackerAvailableListener { _, _ -> onAudioChanged() }
        spatializer.addOnHeadTrackerAvailableListener(executor, listener)
        Closeable {
            runCatching { spatializer.removeOnHeadTrackerAvailableListener(listener) }
        }
    }.getOrNull()
}
