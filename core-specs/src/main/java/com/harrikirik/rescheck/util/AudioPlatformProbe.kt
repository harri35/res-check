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
 * [AudioDeviceInfo.getAddress], and never exposes transient [AudioDeviceInfo.getId] outside
 * internal active-device matching.
 */
internal object AudioPlatformProbe {

    private const val PROBE_SAMPLE_RATE_HZ = 48_000
    private const val MIN_POSITIONAL_CHANNEL_MASK = AudioFormat.CHANNEL_OUT_MONO

    internal data class RawDeviceSnapshot(
        val id: Int,
        val type: Int,
        val encodings: Set<Int> = emptySet(),
        val sampleRatesHz: Set<Int> = emptySet(),
        val channelCounts: Set<Int> = emptySet(),
        val channelMasks: Set<Int> = emptySet(),
        val pcmChannelCounts: Set<Int> = emptySet(),
        val pcmChannelMasks: Set<Int> = emptySet(),
    )

    internal enum class DirectPlaybackClassification {
        BITSTREAM_SURROUND,
        DIRECT_PCM,
        OFFLOAD_ONLY,
        NONE,
    }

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

        val activeDeviceIds = probeActiveMediaDeviceIds(audioManager)
        val connectedOutputs = probeConnectedOutputs(audioManager, activeDeviceIds)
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
            isActiveRoutingKnown = connectedOutputs.any { it.isActive },
            connectedOutputs = connectedOutputs,
            bitstreamEncodings = directResult.bitstreamEncodings,
            offloadEncodings = directResult.offloadEncodings,
            directPcmEncodings = directResult.directPcmEncodings,
            unverifiedDirectEncodings = directResult.unverifiedDirectEncodings,
            directMaxChannels = directResult.maxChannels,
            directMaxSampleRateHz = directResult.maxSampleRateHz,
            directChannelMasks = directResult.channelMasks,
            directPcmMaxChannels = directResult.pcmMaxChannels,
            directPcmChannelMasks = directResult.pcmChannelMasks,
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

    private fun probeActiveMediaDeviceIds(audioManager: AudioManager): Set<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return emptySet()
        return runCatching {
            audioManager.getAudioDevicesForAttributes(MEDIA_ATTRIBUTES)
                .map { it.id }
                .toSet()
        }.onFailure { Timber.w(it, "AudioPlatformProbe -> getAudioDevicesForAttributes failed") }
            .getOrDefault(emptySet())
    }

    private fun probeConnectedOutputs(
        audioManager: AudioManager,
        activeDeviceIds: Set<Int>,
    ): List<RawAudioOutputRoute> {
        val rawDevices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { device ->
                RawDeviceSnapshot(
                    id = device.id,
                    type = device.type,
                    encodings = extractDeviceEncodings(device),
                    sampleRatesHz = extractDeviceSampleRates(device),
                    channelCounts = extractDeviceChannelCounts(device),
                    channelMasks = extractDeviceChannelMasks(device),
                    pcmChannelCounts = extractDevicePcmChannelCounts(device),
                    pcmChannelMasks = extractDevicePcmChannelMasks(device),
                )
            }
        }.onFailure { Timber.w(it, "AudioPlatformProbe -> getDevices failed") }
            .getOrDefault(emptyList())
        return buildConnectedOutputs(rawDevices, activeDeviceIds)
    }

    @SuppressLint("InlinedApi")
    internal fun buildConnectedOutputs(
        rawDevices: List<RawDeviceSnapshot>,
        activeDeviceIds: Set<Int>,
    ): List<RawAudioOutputRoute> {
        if (rawDevices.isEmpty()) return emptyList()
        val hasPrimarySpeaker = rawDevices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val byId = LinkedHashMap<Int, MutableRouteAccumulator>()

        for (device in rawDevices) {
            val isExplicitlyActive = device.id in activeDeviceIds
            val skipRedundantSafeSpeaker = device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE &&
                hasPrimarySpeaker &&
                !isExplicitlyActive
            if (skipRedundantSafeSpeaker) continue

            val routeType = mapDeviceType(device.type, includeCallOnly = isExplicitlyActive) ?: continue
            val acc = byId.getOrPut(device.id) { MutableRouteAccumulator(routeType, device.type) }
            acc.isActive = acc.isActive || isExplicitlyActive
            acc.encodings.addAll(device.encodings)
            acc.sampleRatesHz.addAll(device.sampleRatesHz)
            acc.channelCounts.addAll(device.channelCounts)
            acc.channelMasks.addAll(device.channelMasks)
            acc.pcmChannelCounts.addAll(device.pcmChannelCounts)
            acc.pcmChannelMasks.addAll(device.pcmChannelMasks)
        }

        return byId.values
            .map { it.toRawRoute() }
            .sortedWith(compareByDescending<RawAudioOutputRoute> { it.isActive }.thenBy { it.routeType.priority })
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

    private fun extractDeviceChannelMasks(device: AudioDeviceInfo): Set<Int> {
        val out = LinkedHashSet<Int>()
        runCatching {
            device.channelMasks.filter { it >= MIN_POSITIONAL_CHANNEL_MASK }.forEach { out.add(it) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                device.audioProfiles.forEach { profile ->
                    extractProfilePositionalMasks(profile).forEach { out.add(it) }
                }
            }
        }
        return out
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun extractProfilePositionalMasks(profile: AudioProfile): List<Int> =
        profile.channelMasks.filter { it >= MIN_POSITIONAL_CHANNEL_MASK }

    private fun extractDevicePcmChannelCounts(device: AudioDeviceInfo): Set<Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val profiles = runCatching { device.audioProfiles }.getOrDefault(emptyList())
            if (profiles.isNotEmpty()) {
                return profiles
                    .filter { AudioSpecCollector.isPcmEncoding(it.format) }
                    .flatMap { extractProfileChannelCounts(it) }
                    .toSet()
            }
        }
        val legacyEncodings = runCatching { device.encodings.toList() }.getOrDefault(emptyList())
        if (legacyEncodings.any { !AudioSpecCollector.isPcmEncoding(it) }) return emptySet()
        return runCatching { device.channelCounts.filter { it > 0 }.toSet() }.getOrDefault(emptySet())
    }

    private fun extractDevicePcmChannelMasks(device: AudioDeviceInfo): Set<Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val profiles = runCatching { device.audioProfiles }.getOrDefault(emptyList())
            if (profiles.isNotEmpty()) {
                return profiles
                    .filter { AudioSpecCollector.isPcmEncoding(it.format) }
                    .flatMap { extractProfilePositionalMasks(it) }
                    .toSet()
            }
        }
        val legacyEncodings = runCatching { device.encodings.toList() }.getOrDefault(emptyList())
        if (legacyEncodings.any { !AudioSpecCollector.isPcmEncoding(it) }) return emptySet()
        return runCatching {
            device.channelMasks.filter { it >= MIN_POSITIONAL_CHANNEL_MASK }.toSet()
        }.getOrDefault(emptySet())
    }

    private data class DirectProbeResult(
        val bitstreamEncodings: Set<Int> = emptySet(),
        val offloadEncodings: Set<Int> = emptySet(),
        val directPcmEncodings: Set<Int> = emptySet(),
        val unverifiedDirectEncodings: Set<Int> = emptySet(),
        val maxChannels: Int? = null,
        val maxSampleRateHz: Int? = null,
        val channelMasks: Set<Int> = emptySet(),
        val pcmMaxChannels: Int? = null,
        val pcmChannelMasks: Set<Int> = emptySet(),
    )

    private fun probeDirectCapabilities(audioManager: AudioManager): DirectProbeResult = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> probeDirectProfilesApi33(audioManager)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> probeDirectSupportApi29()
        else -> DirectProbeResult()
    }

    @SuppressLint("InlinedApi")
    internal fun classifyDirectSupport(formatCode: Int, directSupportFlags: Int): DirectPlaybackClassification {
        val hasBitstream = (directSupportFlags and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) != 0
        val hasOffload = (directSupportFlags and AudioManager.DIRECT_PLAYBACK_OFFLOAD_SUPPORTED) != 0
        return when {
            hasBitstream && AudioSpecCollector.isSurroundEncoding(formatCode) ->
                DirectPlaybackClassification.BITSTREAM_SURROUND
            hasBitstream && AudioSpecCollector.isHiResPcmEncoding(formatCode) ->
                DirectPlaybackClassification.DIRECT_PCM
            hasOffload -> DirectPlaybackClassification.OFFLOAD_ONLY
            else -> DirectPlaybackClassification.NONE
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun probeDirectProfilesApi33(audioManager: AudioManager): DirectProbeResult = runCatching {
        val profiles = audioManager.getDirectProfilesForAttributes(MEDIA_ATTRIBUTES)
        val acc = DirectProbeAccumulator()
        for (profile in profiles) {
            val formatCode = profile.format
            if (formatCode == AudioFormat.ENCODING_INVALID) continue
            val support = queryProfileDirectPlaybackSupport(profile)
            acc.recordEncoding(formatCode, classifyDirectSupport(formatCode, support))
            if ((support and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) != 0) {
                acc.recordBitstreamMetrics(
                    formatCode = formatCode,
                    maxRate = profile.sampleRates.maxOrNull()?.takeIf { it > 0 },
                    maxChannels = extractProfileChannelCounts(profile).maxOrNull(),
                    masks = extractProfilePositionalMasks(profile),
                )
            }
        }
        acc.toResult()
    }.onFailure { Timber.w(it, "AudioPlatformProbe -> getDirectProfilesForAttributes failed") }
        .getOrDefault(DirectProbeResult())

    private class DirectProbeAccumulator {
        private val bitstreamEncodings = LinkedHashSet<Int>()
        private val offloadEncodings = LinkedHashSet<Int>()
        private val directPcmEncodings = LinkedHashSet<Int>()
        private val channelMasks = LinkedHashSet<Int>()
        private val pcmChannelMasks = LinkedHashSet<Int>()
        private var maxChannels: Int? = null
        private var maxRate: Int? = null
        private var pcmMaxChannels: Int? = null

        fun recordEncoding(formatCode: Int, classification: DirectPlaybackClassification) {
            when (classification) {
                DirectPlaybackClassification.BITSTREAM_SURROUND -> bitstreamEncodings.add(formatCode)
                DirectPlaybackClassification.DIRECT_PCM -> directPcmEncodings.add(formatCode)
                DirectPlaybackClassification.OFFLOAD_ONLY -> offloadEncodings.add(formatCode)
                DirectPlaybackClassification.NONE -> Unit
            }
        }

        fun recordBitstreamMetrics(formatCode: Int, maxRate: Int?, maxChannels: Int?, masks: List<Int>) {
            maxRate?.let { this.maxRate = maxOf(this.maxRate ?: it, it) }
            maxChannels?.let { this.maxChannels = maxOf(this.maxChannels ?: it, it) }
            channelMasks.addAll(masks)
            if (AudioSpecCollector.isPcmEncoding(formatCode)) {
                maxChannels?.let { pcmMaxChannels = maxOf(pcmMaxChannels ?: it, it) }
                pcmChannelMasks.addAll(masks)
            }
        }

        fun toResult(): DirectProbeResult = DirectProbeResult(
            bitstreamEncodings = bitstreamEncodings,
            offloadEncodings = offloadEncodings,
            directPcmEncodings = directPcmEncodings,
            maxChannels = maxChannels,
            maxSampleRateHz = maxRate,
            channelMasks = channelMasks,
            pcmMaxChannels = pcmMaxChannels,
            pcmChannelMasks = pcmChannelMasks,
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun queryProfileDirectPlaybackSupport(profile: AudioProfile): Int {
        val sampleRate = profile.sampleRates.filter { it > 0 }.maxOrNull() ?: PROBE_SAMPLE_RATE_HZ
        val masks = profile.channelMasks
            .filter { it >= MIN_POSITIONAL_CHANNEL_MASK }
            .sortedByDescending { Integer.bitCount(it) }
        val indexMasks = profile.channelIndexMasks
            .filter { it > 0 }
            .sortedByDescending { Integer.bitCount(it) }

        var support = AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED
        for (mask in masks) {
            support = support or queryFormatSupport(profile.format, sampleRate, channelMask = mask)
            if ((support and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) != 0) break
        }
        if ((support and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) == 0) {
            for (indexMask in indexMasks) {
                support = support or queryFormatSupport(profile.format, sampleRate, channelIndexMask = indexMask)
                if ((support and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) != 0) break
            }
        }
        if (masks.isEmpty() && indexMasks.isEmpty()) {
            val fallbackMask = if (AudioSpecCollector.isSurroundEncoding(profile.format)) {
                AudioFormat.CHANNEL_OUT_5POINT1
            } else {
                AudioFormat.CHANNEL_OUT_STEREO
            }
            support = queryFormatSupport(profile.format, sampleRate, channelMask = fallbackMask)
        }
        return support
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun queryFormatSupport(
        encoding: Int,
        sampleRateHz: Int,
        channelMask: Int? = null,
        channelIndexMask: Int? = null,
    ): Int = runCatching {
        val builder = AudioFormat.Builder()
            .setEncoding(encoding)
            .setSampleRate(sampleRateHz)
        if (channelMask != null) {
            builder.setChannelMask(channelMask)
        } else if (channelIndexMask != null) {
            builder.setChannelIndexMask(channelIndexMask)
        }
        AudioManager.getDirectPlaybackSupport(builder.build(), MEDIA_ATTRIBUTES)
    }.getOrDefault(AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED)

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
        // API 29-32 boolean includes hardware offload and non-routed outputs, so never treat as confirmed passthrough.
        return DirectProbeResult(unverifiedDirectEncodings = encodings)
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
        val channelMasks: MutableSet<Int> = LinkedHashSet()
        val pcmChannelCounts: MutableSet<Int> = LinkedHashSet()
        val pcmChannelMasks: MutableSet<Int> = LinkedHashSet()

        fun toRawRoute(): RawAudioOutputRoute = RawAudioOutputRoute(
            routeType = routeType,
            rawTypeInt = rawTypeInt,
            isActive = isActive,
            encodings = encodings.toSet(),
            sampleRatesHz = sampleRatesHz.toSet(),
            channelCounts = channelCounts.toSet(),
            channelMasks = channelMasks.toSet(),
            pcmChannelCounts = pcmChannelCounts.toSet(),
            pcmChannelMasks = pcmChannelMasks.toSet(),
        )
    }
}
