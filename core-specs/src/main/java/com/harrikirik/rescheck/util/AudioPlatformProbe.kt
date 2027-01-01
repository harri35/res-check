package com.harrikirik.rescheck.util

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioProfile
import android.media.AudioTrack
import android.media.MediaCodecList
import android.media.Spatializer
import android.os.Build
import androidx.annotation.RequiresApi
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioRouteType
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioSnapshot
import com.harrikirik.rescheck.util.AudioSpecCollector.RawAudioOutputRoute
import com.harrikirik.rescheck.util.AudioSpecCollector.RawSpatializerInfo
import timber.log.Timber

/**
 * Isolated Android AudioManager / Spatializer / MediaCodecList Binder probe.
 *
 * Strictly zero-permission and privacy-safe: never reads [AudioDeviceInfo.getProductName] or
 * [AudioDeviceInfo.getAddress], identifying all connected outputs solely by their anonymized
 * [AudioDeviceInfo.getType] enum.
 */
internal object AudioPlatformProbe {

    private const val PROBE_SAMPLE_RATE_HZ = 48_000
    private const val MIN_POSITIONAL_CHANNEL_MASK = AudioFormat.CHANNEL_OUT_MONO

    private val MEDIA_ATTRIBUTES: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
    }

    private val LEGACY_DIRECT_PROBE_ENCODINGS: IntArray by lazy {
        buildList {
            add(AudioFormat.ENCODING_AC3)
            add(AudioFormat.ENCODING_E_AC3)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(AudioFormat.ENCODING_E_AC3_JOC)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(AudioFormat.ENCODING_DOLBY_TRUEHD)
                add(AudioFormat.ENCODING_DOLBY_MAT)
            }
            add(AudioFormat.ENCODING_DTS)
            add(AudioFormat.ENCODING_DTS_HD)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioFormat.ENCODING_AC4)
            }
        }.toIntArray()
    }

    fun probeAudio(context: Context): AudioSnapshot {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioSnapshot()
        val pm = context.packageManager
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val activeDeviceTypes = probeActiveMediaDeviceTypes(audioManager)
        val connectedOutputs = probeConnectedOutputs(audioManager, activeDeviceTypes)
        val directResult = probeDirectCapabilities(audioManager)
        val spatializerInfo = probeSpatializer(audioManager)
        val decoderMimes = probeAudioDecoderMimes()

        val nativeSampleRateHz = runCatching {
            audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf { it > 0 }
        }.getOrNull()
        val framesPerBuffer = runCatching {
            audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()?.takeIf { it > 0 }
        }.getOrNull()
        val supportsUnprocessed = runCatching {
            audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)
                .equals("true", ignoreCase = true)
        }.getOrDefault(false)

        return AudioSnapshot(
            hasAudioOutputFeature = hasFeature(pm, PackageManager.FEATURE_AUDIO_OUTPUT),
            isTelevision = isTelevision,
            connectedOutputs = connectedOutputs,
            directEncodings = directResult.encodings,
            directMaxChannels = directResult.maxChannels,
            directMaxSampleRateHz = directResult.maxSampleRateHz,
            spatializer = spatializerInfo,
            nativeSampleRateHz = nativeSampleRateHz,
            framesPerBuffer = framesPerBuffer,
            hasLowLatencyFeature = hasFeature(pm, PackageManager.FEATURE_AUDIO_LOW_LATENCY),
            hasProAudioFeature = hasFeature(pm, PackageManager.FEATURE_AUDIO_PRO),
            hasMidiFeature = hasFeature(pm, PackageManager.FEATURE_MIDI),
            supportsUnprocessedInput = supportsUnprocessed,
            decoderMimeTypes = decoderMimes,
        )
    }

    private fun hasFeature(pm: PackageManager, feature: String): Boolean =
        runCatching { pm.hasSystemFeature(feature) }.getOrDefault(false)

    private fun probeActiveMediaDeviceTypes(audioManager: AudioManager): Set<AudioRouteType> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return emptySet()
        return runCatching {
            audioManager.getAudioDevicesForAttributes(MEDIA_ATTRIBUTES)
                .mapNotNull { mapDeviceType(it.type, includeCallOnly = true) }
                .toSet()
        }.onFailure { Timber.w(it, "AudioPlatformProbe -> getAudioDevicesForAttributes failed") }
            .getOrDefault(emptySet())
    }

    private fun probeConnectedOutputs(
        audioManager: AudioManager,
        activeRouteTypes: Set<AudioRouteType>,
    ): List<RawAudioOutputRoute> {
        val rawDevices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        }.onFailure { Timber.w(it, "AudioPlatformProbe -> getDevices failed") }
            .getOrDefault(emptyList())
        if (rawDevices.isEmpty()) return emptyList()

        val merged = LinkedHashMap<AudioRouteType, MutableRouteAccumulator>()
        for (device in rawDevices) {
            val isExplicitlyActive = mapDeviceType(device.type, includeCallOnly = true) in activeRouteTypes
            val routeType = mapDeviceType(device.type, includeCallOnly = isExplicitlyActive) ?: continue
            val acc = merged.getOrPut(routeType) { MutableRouteAccumulator(routeType, device.type) }
            acc.isActive = acc.isActive || isExplicitlyActive
            acc.encodings.addAll(extractDeviceEncodings(device))
            acc.sampleRatesHz.addAll(extractDeviceSampleRates(device))
            acc.channelCounts.addAll(extractDeviceChannelCounts(device))
        }

        val routes = merged.values.map { it.toRawRoute() }
        return ensureSingleActiveRoute(routes)
    }

    private fun ensureSingleActiveRoute(routes: List<RawAudioOutputRoute>): List<RawAudioOutputRoute> {
        if (routes.isEmpty() || routes.any { it.isActive }) {
            return routes.sortedWith(compareByDescending<RawAudioOutputRoute> { it.isActive }.thenBy { it.routeType.priority })
        }
        val inferredActive = routes.minByOrNull { it.routeType.priority }?.routeType
        return routes.map { route ->
            if (route.routeType == inferredActive) route.copy(isActive = true) else route
        }.sortedWith(compareByDescending<RawAudioOutputRoute> { it.isActive }.thenBy { it.routeType.priority })
    }

    private fun extractDeviceEncodings(device: AudioDeviceInfo): Set<Int> {
        val out = LinkedHashSet<Int>()
        runCatching { device.encodings.forEach { out.add(it) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles.forEach { profile ->
                    if (profile.format != AudioFormat.ENCODING_INVALID) {
                        out.add(profile.format)
                    }
                }
            }
        }
        return out
    }

    private fun extractDeviceSampleRates(device: AudioDeviceInfo): Set<Int> {
        val out = LinkedHashSet<Int>()
        runCatching { device.sampleRates.filter { it > 0 }.forEach { out.add(it) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles.forEach { profile ->
                    profile.sampleRates.filter { it > 0 }.forEach { out.add(it) }
                }
            }
        }
        return out
    }

    private fun extractDeviceChannelCounts(device: AudioDeviceInfo): Set<Int> {
        val out = LinkedHashSet<Int>()
        runCatching { device.channelCounts.filter { it > 0 }.forEach { out.add(it) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles.forEach { profile ->
                    extractProfileChannelCounts(profile).forEach { out.add(it) }
                }
            }
        }
        return out
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun extractProfileChannelCounts(profile: AudioProfile): Set<Int> {
        val out = LinkedHashSet<Int>()
        profile.channelMasks.forEach { mask ->
            if (mask >= MIN_POSITIONAL_CHANNEL_MASK) {
                val count = Integer.bitCount(mask)
                if (count > 0) out.add(count)
            }
        }
        profile.channelIndexMasks.forEach { mask ->
            if (mask > 0) {
                val count = Integer.bitCount(mask)
                if (count > 0) out.add(count)
            }
        }
        return out
    }

    private data class DirectProbeResult(val encodings: Set<Int> = emptySet(), val maxChannels: Int? = null, val maxSampleRateHz: Int? = null)

    private fun probeDirectCapabilities(audioManager: AudioManager): DirectProbeResult = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> probeDirectProfilesApi33(audioManager)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> probeDirectSupportApi29()
        else -> DirectProbeResult()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun probeDirectProfilesApi33(audioManager: AudioManager): DirectProbeResult = runCatching {
        val profiles = audioManager.getDirectProfilesForAttributes(MEDIA_ATTRIBUTES)
        val encodings = LinkedHashSet<Int>()
        var maxChannels: Int? = null
        var maxRate: Int? = null
        for (profile in profiles) {
            if (profile.format != AudioFormat.ENCODING_INVALID) {
                encodings.add(profile.format)
            }
            profile.sampleRates.maxOrNull()?.takeIf { it > 0 }?.let { rate ->
                val current = maxRate
                if (current == null || rate > current) maxRate = rate
            }
            extractProfileChannelCounts(profile).maxOrNull()?.let { ch ->
                val current = maxChannels
                if (current == null || ch > current) maxChannels = ch
            }
        }
        DirectProbeResult(encodings = encodings, maxChannels = maxChannels, maxSampleRateHz = maxRate)
    }.onFailure { Timber.w(it, "AudioPlatformProbe -> getDirectProfilesForAttributes failed") }
        .getOrDefault(DirectProbeResult())

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun probeDirectSupportApi29(): DirectProbeResult {
        val encodings = LinkedHashSet<Int>()
        for (encoding in LEGACY_DIRECT_PROBE_ENCODINGS) {
            val supported = runCatching {
                val format = AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(PROBE_SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_5POINT1)
                    .build()
                @Suppress("DEPRECATION")
                AudioTrack.isDirectPlaybackSupported(format, MEDIA_ATTRIBUTES)
            }.getOrDefault(false)
            if (supported) encodings.add(encoding)
        }
        return DirectProbeResult(encodings = encodings)
    }

    private fun probeSpatializer(audioManager: AudioManager): RawSpatializerInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return null
        return probeSpatializerApi32(audioManager)
    }

    @RequiresApi(Build.VERSION_CODES.S_V2)
    private fun probeSpatializerApi32(audioManager: AudioManager): RawSpatializerInfo? = runCatching {
        val spatializer = audioManager.spatializer
        val level = spatializer.immersiveAudioLevel
        val isSupported = level != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
        val isAvailable = spatializer.isAvailable
        val isEnabled = spatializer.isEnabled
        val isHeadTrackerAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { spatializer.isHeadTrackerAvailable }.getOrDefault(false)
        } else {
            false
        }
        val canSpatialize51 = if (isSupported && isAvailable) {
            runCatching {
                val format51 = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_5POINT1)
                    .setSampleRate(PROBE_SAMPLE_RATE_HZ)
                    .build()
                spatializer.canBeSpatialized(MEDIA_ATTRIBUTES, format51)
            }.getOrDefault(false)
        } else {
            false
        }
        RawSpatializerInfo(
            immersiveLevel = level,
            isSupported = isSupported,
            isAvailable = isAvailable,
            isEnabled = isEnabled,
            isHeadTrackerAvailable = isHeadTrackerAvailable,
            canSpatialize51 = canSpatialize51,
        )
    }.onFailure { Timber.w(it, "AudioPlatformProbe -> Spatializer probe failed") }
        .getOrNull()

    private fun probeAudioDecoderMimes(): Set<String> = runCatching {
        val mimes = LinkedHashSet<String>()
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.forEach { codec ->
            if (!codec.isEncoder) {
                codec.supportedTypes.forEach { type ->
                    if (type.startsWith("audio/", ignoreCase = true)) {
                        mimes.add(type.lowercase())
                    }
                }
            }
        }
        mimes
    }.onFailure { Timber.w(it, "AudioPlatformProbe -> MediaCodecList audio probe failed") }
        .getOrDefault(emptySet())

    @SuppressLint("InlinedApi")
    private val MEDIA_DEVICE_TYPE_MAP: Map<Int, AudioRouteType> = mapOf(
        AudioDeviceInfo.TYPE_HDMI_EARC to AudioRouteType.HDMI_EARC,
        AudioDeviceInfo.TYPE_HDMI_ARC to AudioRouteType.HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI to AudioRouteType.HDMI,
        AudioDeviceInfo.TYPE_BLE_HEADSET to AudioRouteType.BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER to AudioRouteType.BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST to AudioRouteType.BLE_BROADCAST,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP to AudioRouteType.BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_USB_HEADSET to AudioRouteType.USB_AUDIO,
        AudioDeviceInfo.TYPE_USB_DEVICE to AudioRouteType.USB_AUDIO,
        AudioDeviceInfo.TYPE_USB_ACCESSORY to AudioRouteType.USB_AUDIO,
        AudioDeviceInfo.TYPE_WIRED_HEADSET to AudioRouteType.WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES to AudioRouteType.WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_LINE_DIGITAL to AudioRouteType.OPTICAL_SPDIF,
        AudioDeviceInfo.TYPE_LINE_ANALOG to AudioRouteType.LINE_ANALOG,
        AudioDeviceInfo.TYPE_AUX_LINE to AudioRouteType.AUX_LINE,
        AudioDeviceInfo.TYPE_HEARING_AID to AudioRouteType.HEARING_AID,
        AudioDeviceInfo.TYPE_DOCK to AudioRouteType.DOCK,
        AudioDeviceInfo.TYPE_DOCK_ANALOG to AudioRouteType.DOCK,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to AudioRouteType.BUILTIN_SPEAKER,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE to AudioRouteType.BUILTIN_SPEAKER,
    )

    private val CALL_ONLY_DEVICE_TYPE_MAP: Map<Int, AudioRouteType> = mapOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO to AudioRouteType.BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE to AudioRouteType.EARPIECE,
    )

    internal fun mapDeviceType(type: Int, includeCallOnly: Boolean = false): AudioRouteType? =
        MEDIA_DEVICE_TYPE_MAP[type] ?: if (includeCallOnly) CALL_ONLY_DEVICE_TYPE_MAP[type] else null

    private class MutableRouteAccumulator(val routeType: AudioRouteType, val rawTypeInt: Int) {
        var isActive: Boolean = false
        val encodings: MutableSet<Int> = LinkedHashSet()
        val sampleRatesHz: MutableSet<Int> = LinkedHashSet()
        val channelCounts: MutableSet<Int> = LinkedHashSet()

        fun toRawRoute(): RawAudioOutputRoute = RawAudioOutputRoute(
            routeType = routeType,
            rawTypeInt = rawTypeInt,
            isActive = isActive,
            encodings = encodings.toSet(),
            sampleRatesHz = sampleRatesHz.toSet(),
            channelCounts = channelCounts.toSet(),
        )
    }
}
