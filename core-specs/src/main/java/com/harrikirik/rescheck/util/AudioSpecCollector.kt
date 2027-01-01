package com.harrikirik.rescheck.util

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.AudioOutputRouteDetail
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Collects zero-permission Audio & Surround Output capabilities (active and connected output routes,
 * HDMI/USB/BT surround & Hi-Res PCM passthrough, on-device audio decoders, Android Spatializer,
 * and native HAL sample rate / buffer latency) across Android form factors.
 *
 * Strictly privacy-safe: never reads or displays user-chosen Bluetooth/peripheral names or addresses.
 */
object AudioSpecCollector {

    private const val HZ_PER_KHZ = 1_000.0
    private const val MS_PER_SECOND = 1_000.0
    private const val NEAR_INTEGER_EPSILON = 0.05
    private const val MAX_SUMMARY_SURROUND_CHIPS = 4
    private const val MAX_SUMMARY_DECODER_CHIPS = 3
    private const val CHANNELS_MONO = 1
    private const val CHANNELS_STEREO = 2

    @Suppress("MagicNumber")
    enum class AudioRouteType(
        val priority: Int,
        @param:StringRes val labelRes: Int,
        val isExternalOrHdmi: Boolean = false,
        val supportsBitstreamPassthrough: Boolean = false,
    ) {
        HDMI_EARC(0, R.string.audio_route_hdmi_earc, isExternalOrHdmi = true, supportsBitstreamPassthrough = true),
        HDMI_ARC(1, R.string.audio_route_hdmi_arc, isExternalOrHdmi = true, supportsBitstreamPassthrough = true),
        HDMI(2, R.string.audio_route_hdmi, isExternalOrHdmi = true, supportsBitstreamPassthrough = true),
        BLE_HEADSET(3, R.string.audio_route_ble_headset, isExternalOrHdmi = true),
        BLE_SPEAKER(4, R.string.audio_route_ble_speaker, isExternalOrHdmi = true),
        BLUETOOTH_A2DP(5, R.string.audio_route_bt_a2dp, isExternalOrHdmi = true),
        USB_AUDIO(6, R.string.audio_route_usb, isExternalOrHdmi = true),
        WIRED_HEADSET(7, R.string.audio_route_wired_headset, isExternalOrHdmi = true),
        WIRED_HEADPHONES(8, R.string.audio_route_wired_headphones, isExternalOrHdmi = true),
        OPTICAL_SPDIF(9, R.string.audio_route_optical, isExternalOrHdmi = true, supportsBitstreamPassthrough = true),
        LINE_ANALOG(10, R.string.audio_route_line_analog, isExternalOrHdmi = true),
        AUX_LINE(11, R.string.audio_route_aux, isExternalOrHdmi = true),
        HEARING_AID(12, R.string.audio_route_hearing_aid, isExternalOrHdmi = true),
        BLE_BROADCAST(13, R.string.audio_route_ble_broadcast, isExternalOrHdmi = true),
        DOCK(14, R.string.audio_route_dock, isExternalOrHdmi = true),
        BUILTIN_SPEAKER(15, R.string.audio_route_speaker, isExternalOrHdmi = false),
        BLUETOOTH_SCO(16, R.string.audio_route_bt_sco, isExternalOrHdmi = true),
        EARPIECE(17, R.string.audio_route_earpiece, isExternalOrHdmi = false),
    }

    data class RawAudioOutputRoute(
        val routeType: AudioRouteType,
        val rawTypeInt: Int = 0,
        val isActive: Boolean = false,
        val encodings: Set<Int> = emptySet(),
        val sampleRatesHz: Set<Int> = emptySet(),
        val channelCounts: Set<Int> = emptySet(),
        val channelMasks: Set<Int> = emptySet(),
        val pcmChannelCounts: Set<Int> = emptySet(),
        val pcmChannelMasks: Set<Int> = emptySet(),
    )

    data class RawSpatializerInfo(
        val immersiveLevel: Int = 0,
        val isSupported: Boolean = false,
        val isAvailable: Boolean = false,
        val isEnabled: Boolean = false,
        val isHeadTrackerAvailable: Boolean = false,
        val canSpatialize51: Boolean = false,
    )

    data class AudioSnapshot(
        val hasAudioOutputFeature: Boolean = true,
        val isTelevision: Boolean = false,
        val isActiveRoutingKnown: Boolean = false,
        val connectedOutputs: List<RawAudioOutputRoute> = emptyList(),
        val bitstreamEncodings: Set<Int> = emptySet(),
        val offloadEncodings: Set<Int> = emptySet(),
        val directPcmEncodings: Set<Int> = emptySet(),
        val unverifiedDirectEncodings: Set<Int> = emptySet(),
        val directMaxChannels: Int? = null,
        val directMaxSampleRateHz: Int? = null,
        val directChannelMasks: Set<Int> = emptySet(),
        val directPcmMaxChannels: Int? = null,
        val directPcmChannelMasks: Set<Int> = emptySet(),
        val spatializer: RawSpatializerInfo? = null,
        val nativeSampleRateHz: Int? = null,
        val framesPerBuffer: Int? = null,
        val hasLowLatencyFeature: Boolean = false,
        val hasProAudioFeature: Boolean = false,
        val hasMidiFeature: Boolean = false,
        val supportsUnprocessedInput: Boolean = false,
        val decoderMimeTypes: Set<String> = emptySet(),
    ) {
        val isEmpty: Boolean
            get() = connectedOutputs.isEmpty() &&
                bitstreamEncodings.isEmpty() &&
                offloadEncodings.isEmpty() &&
                directPcmEncodings.isEmpty() &&
                unverifiedDirectEncodings.isEmpty() &&
                spatializer == null &&
                nativeSampleRateHz == null &&
                framesPerBuffer == null &&
                decoderMimeTypes.isEmpty()
    }

    @SuppressLint("InlinedApi")
    private val SURROUND_ENCODING_LABELS: List<Pair<Int, String>> = listOf(
        AudioFormat.ENCODING_E_AC3_JOC to "Dolby Atmos (E-AC-3 JOC)",
        AudioFormat.ENCODING_DOLBY_TRUEHD to "Dolby TrueHD",
        AudioFormat.ENCODING_DOLBY_MAT to "Dolby MAT",
        AudioFormat.ENCODING_E_AC3 to "Dolby Digital+ (E-AC-3)",
        AudioFormat.ENCODING_AC3 to "Dolby Digital (AC-3)",
        AudioFormat.ENCODING_AC4 to "Dolby AC-4",
        AudioFormat.ENCODING_DTS_UHD_P2 to "DTS:X (UHD P2)",
        AudioFormat.ENCODING_DTS_UHD_P1 to "DTS:X (UHD)",
        AudioFormat.ENCODING_DTS_HD_MA to "DTS-HD MA",
        AudioFormat.ENCODING_DTS_HD to "DTS-HD",
        AudioFormat.ENCODING_DTS to "DTS",
        AudioFormat.ENCODING_DRA to "DRA",
    )

    @SuppressLint("InlinedApi")
    private val HIRES_PCM_ENCODING_LABELS: List<Pair<Int, String>> = listOf(
        AudioFormat.ENCODING_PCM_24BIT_PACKED to "PCM 24-bit",
        AudioFormat.ENCODING_PCM_32BIT to "PCM 32-bit",
        AudioFormat.ENCODING_PCM_FLOAT to "PCM Float",
        AudioFormat.ENCODING_DSD to "DSD",
    )

    @SuppressLint("InlinedApi")
    private val PCM_ENCODINGS: Set<Int> = setOf(
        AudioFormat.ENCODING_DEFAULT,
        AudioFormat.ENCODING_PCM_8BIT,
        AudioFormat.ENCODING_PCM_16BIT,
        AudioFormat.ENCODING_PCM_24BIT_PACKED,
        AudioFormat.ENCODING_PCM_32BIT,
        AudioFormat.ENCODING_PCM_FLOAT,
    )

    @SuppressLint("InlinedApi")
    private val POSITIONAL_SURROUND_LAYOUTS: List<Pair<Int, String>> = listOf(
        AudioFormat.CHANNEL_OUT_9POINT1POINT6 to "9.1.6",
        AudioFormat.CHANNEL_OUT_9POINT1POINT4 to "9.1.4",
        AudioFormat.CHANNEL_OUT_7POINT1POINT4 to "7.1.4",
        AudioFormat.CHANNEL_OUT_7POINT1POINT2 to "7.1.2",
        AudioFormat.CHANNEL_OUT_5POINT1POINT4 to "5.1.4",
        AudioFormat.CHANNEL_OUT_7POINT1_SURROUND to "7.1",
        AudioFormat.CHANNEL_OUT_5POINT1POINT2 to "5.1.2",
        AudioFormat.CHANNEL_OUT_5POINT1 to "5.1",
    )

    private val DECODER_MIME_LABELS: List<Pair<String, String>> = listOf(
        "audio/eac3-joc" to "Dolby Atmos (E-AC-3 JOC)",
        "audio/true-hd" to "Dolby TrueHD",
        "audio/vnd.dolby.mlp" to "Dolby TrueHD",
        "audio/eac3" to "Dolby Digital+ (E-AC-3)",
        "audio/ac3" to "Dolby Digital (AC-3)",
        "audio/ac4" to "Dolby AC-4",
        "audio/vnd.dts.uhd" to "DTS:X (UHD)",
        "audio/vnd.dts.hd" to "DTS-HD",
        "audio/vnd.dts" to "DTS",
        "audio/opus" to "Opus",
        "audio/flac" to "FLAC",
        "audio/alac" to "ALAC",
        "audio/mp4a-latm" to "AAC",
    )

    private val cacheLock = Any()
    private val probeGeneration = AtomicLong(0L)

    @Volatile
    private var cached: AudioSnapshot? = null

    @Volatile
    private var cachedGeneration: Long = 0L

    fun cachedSnapshot(): AudioSnapshot? = cached

    fun clearCache() {
        synchronized(cacheLock) {
            probeGeneration.incrementAndGet()
            cached = null
            cachedGeneration = probeGeneration.get()
        }
    }

    /**
     * Probes Android AudioManager, Spatializer, and audio decoders without requesting permissions.
     * Safe to invoke on a background dispatcher; caches the snapshot with generation protection.
     */
    fun probe(context: Context, forceRefresh: Boolean = false): AudioSnapshot {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val generation = probeGeneration.incrementAndGet()
        val snapshot = runCatching { AudioPlatformProbe.probeAudio(context) }
            .onFailure { Timber.w(it, "AudioSpecCollector -> probeAudio failed") }
            .getOrDefault(AudioSnapshot())
        return synchronized(cacheLock) {
            if (generation >= cachedGeneration) {
                cached = snapshot
                cachedGeneration = generation
                snapshot
            } else {
                cached ?: snapshot
            }
        }
    }

    fun buildEntries(
        context: Context,
        snapshot: AudioSnapshot,
        isWatch: Boolean = false,
    ): List<SpecEntry> {
        if (snapshot.isEmpty) return emptyList()
        if (isWatch) return listOfNotNull(buildWearSummaryEntry(context, snapshot))

        val section = context.getString(R.string.text_audio_surround)
        val entries = ArrayList<SpecEntry>()
        buildActiveOutputEntry(context, section, snapshot)?.let { entries.add(it) }
        buildSurroundEntry(context, section, snapshot)?.let { entries.add(it) }
        buildSpatializerEntry(context, section, snapshot)?.let { entries.add(it) }
        buildPipelineLatencyEntry(context, section, snapshot)?.let { entries.add(it) }
        return entries
    }

    internal fun formatSampleRateKhz(sampleRateHz: Int?): String? {
        if (sampleRateHz == null || sampleRateHz <= 0) return null
        val khz = sampleRateHz / HZ_PER_KHZ
        val roundedInt = khz.roundToInt()
        return if (abs(khz - roundedInt) < NEAR_INTEGER_EPSILON) {
            roundedInt.toString()
        } else {
            String.format(Locale.ROOT, "%.1f", khz)
        }
    }

    internal fun computeBufferLatencyMs(framesPerBuffer: Int?, sampleRateHz: Int?): Double? {
        val frames = framesPerBuffer?.takeIf { it > 0 } ?: return null
        val rate = sampleRateHz?.takeIf { it > 0 } ?: return null
        return (frames.toDouble() / rate.toDouble()) * MS_PER_SECOND
    }

    internal fun formatBufferLatencyMs(framesPerBuffer: Int?, sampleRateHz: Int?): String? {
        val ms = computeBufferLatencyMs(framesPerBuffer, sampleRateHz) ?: return null
        return String.format(Locale.ROOT, "%.1f", ms)
    }

    internal fun isPcmEncoding(encoding: Int): Boolean = encoding in PCM_ENCODINGS

    internal fun isSurroundEncoding(encoding: Int): Boolean =
        SURROUND_ENCODING_LABELS.any { it.first == encoding }

    internal fun isHiResPcmEncoding(encoding: Int): Boolean =
        HIRES_PCM_ENCODING_LABELS.any { it.first == encoding }

    internal fun mapSurroundEncodings(encodings: Set<Int>): List<String> =
        SURROUND_ENCODING_LABELS
            .filter { (code, _) -> code in encodings }
            .map { it.second }
            .distinct()

    internal fun mapHiResPcmEncodings(encodings: Set<Int>): List<String> =
        HIRES_PCM_ENCODING_LABELS
            .filter { (code, _) -> code in encodings }
            .map { it.second }
            .distinct()

    internal fun collectConfirmedBitstreamEncodings(snapshot: AudioSnapshot): Set<Int> {
        val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
        val out = LinkedHashSet<Int>()
        out.addAll(snapshot.bitstreamEncodings)
        activeRoutes
            .filter { it.routeType.supportsBitstreamPassthrough }
            .forEach { route ->
                route.encodings
                    .filterNot { it in snapshot.offloadEncodings }
                    .forEach { out.add(it) }
            }
        return out
    }

    internal fun collectActiveHiResPcmEncodings(snapshot: AudioSnapshot): Set<Int> {
        val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
        val out = LinkedHashSet<Int>()
        out.addAll(snapshot.directPcmEncodings)
        activeRoutes.forEach { out.addAll(it.encodings) }
        return out
    }

    internal fun resolveSurroundLayout(channelMasks: Set<Int>, maxChannels: Int?): String? {
        val targetChannels = maxChannels?.takeIf { it > CHANNELS_STEREO }
        return POSITIONAL_SURROUND_LAYOUTS.firstOrNull { (mask, _) ->
            mask in channelMasks && (targetChannels == null || Integer.bitCount(mask) == targetChannels)
        }?.second
    }

    internal fun resolveSurroundSummaryValue(
        directSurround: List<String>,
        hiResPcm: List<String>,
        decoders: List<String>,
        pcmLabel: String,
        onDeviceSummaryFormatter: (pcmLabel: String, decoders: String) -> String,
    ): String = when {
        directSurround.isNotEmpty() -> directSurround.take(MAX_SUMMARY_SURROUND_CHIPS).joinToString(" · ")
        hiResPcm.isNotEmpty() -> hiResPcm.joinToString(" · ")
        decoders.isNotEmpty() -> onDeviceSummaryFormatter(
            pcmLabel,
            decoders.take(MAX_SUMMARY_DECODER_CHIPS).joinToString(", "),
        )
        else -> pcmLabel
    }

    internal fun resolvePipelineSummaryParts(
        rateLabel: String?,
        bufferLabel: String?,
        tierLabel: String?,
        featureChips: List<String>,
    ): List<String> = listOfNotNull(rateLabel, bufferLabel, tierLabel).ifEmpty { featureChips }

    internal fun mapDecoderMimeTypes(mimeTypes: Set<String>): List<String> {
        val normalized = mimeTypes.map { it.lowercase(Locale.ROOT) }
        return DECODER_MIME_LABELS
            .filter { (prefix, _) -> normalized.any { mime -> mime == prefix || mime.startsWith("$prefix;") } }
            .map { it.second }
            .distinct()
    }

    fun mergeInto(
        currentEntries: List<SpecEntry>,
        audioEntries: List<SpecEntry>,
    ): List<SpecEntry> {
        val withoutAudio = currentEntries.filterNot { it.id.startsWith(AUDIO_ENTRY_PREFIX) }
        if (audioEntries.isEmpty()) return withoutAudio
        val insertIndex = withoutAudio.indexOfFirst {
            it.id.startsWith(CAMERA_ENTRY_PREFIX) ||
                it.id.startsWith(XR_ENTRY_PREFIX) ||
                it.id.startsWith(WEAR_ENTRY_PREFIX)
        }
        return if (insertIndex == -1) {
            withoutAudio + audioEntries
        } else {
            buildList(withoutAudio.size + audioEntries.size) {
                addAll(withoutAudio.subList(0, insertIndex))
                addAll(audioEntries)
                addAll(withoutAudio.subList(insertIndex, withoutAudio.size))
            }
        }
    }

    private fun buildWearSummaryEntry(context: Context, snapshot: AudioSnapshot): SpecEntry? {
        val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
        val displayRoutes = activeRoutes.ifEmpty { snapshot.connectedOutputs }
        val routeLabel = displayRoutes
            .map { routeTypeLabel(context, it.routeType) }
            .distinct()
            .joinToString(", ")
            .ifEmpty { null }
        val fallbackRouteRate = activeRoutes.flatMap { it.sampleRatesHz }.maxOrNull()
            ?: snapshot.connectedOutputs.singleOrNull()?.sampleRatesHz?.maxOrNull()
        val sampleRateHz = snapshot.nativeSampleRateHz ?: fallbackRouteRate
        val rateLabel = formatSampleRateKhz(sampleRateHz)?.let { context.getString(R.string.audio_sample_rate_khz, it) }
        val bufferLabel = formatBufferLabel(context, snapshot.framesPerBuffer, sampleRateHz)
        val summaryParts = listOfNotNull(routeLabel, rateLabel, bufferLabel)
        if (summaryParts.isEmpty()) return null

        val chips = buildList {
            snapshot.connectedOutputs.forEach { add(routeTypeLabel(context, it.routeType)) }
            if (snapshot.hasProAudioFeature) add(context.getString(R.string.audio_cap_pro_audio))
            if (snapshot.hasLowLatencyFeature) add(context.getString(R.string.audio_cap_low_latency))
        }.distinct()

        return SpecEntry(
            id = "audio_active_output",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = context.getString(R.string.text_audio_surround),
            key = context.getString(R.string.text_audio_watch_summary),
            value = summaryParts.joinToString(" · "),
            description = context.getString(R.string.desc_audio_watch_summary),
            apiReference = "AudioManager.getDevices(GET_DEVICES_OUTPUTS) · PROPERTY_OUTPUT_SAMPLE_RATE",
            visualKind = if (chips.size > 1) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
            chipValues = chips,
            relatedIds = listOf("wear_hardware_features"),
        )
    }

    private fun buildActiveOutputEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
    ): SpecEntry? {
        if (snapshot.connectedOutputs.isEmpty()) return null
        val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
        val connectedDetails = buildConnectedOutputDetails(context, snapshot.connectedOutputs)

        return if (activeRoutes.isNotEmpty()) {
            buildConfirmedActiveOutputEntry(context, section, snapshot, activeRoutes, connectedDetails)
        } else {
            buildUnconfirmedOutputsEntry(context, section, snapshot, connectedDetails)
        }
    }

    private fun buildConfirmedActiveOutputEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
        activeRoutes: List<RawAudioOutputRoute>,
        connectedDetails: List<AudioOutputRouteDetail>,
    ): SpecEntry {
        val routeLabel = activeRoutes
            .map { routeTypeLabel(context, it.routeType) }
            .distinct()
            .joinToString(" + ")
        val maxRateHz = maxOfNullable(activeRoutes.flatMap { it.sampleRatesHz }.maxOrNull(), snapshot.directMaxSampleRateHz)
            ?: snapshot.nativeSampleRateHz
        val rateLabel = formatSampleRateKhz(maxRateHz)?.let { context.getString(R.string.audio_sample_rate_khz, it) }
        val maxChannels = maxOfNullable(activeRoutes.flatMap { it.channelCounts }.maxOrNull(), snapshot.directMaxChannels)
        val activeMasks = activeRoutes.flatMap { it.channelMasks }.toSet() + snapshot.directChannelMasks
        val channelsLabel = formatChannelsLabel(context, maxChannels, activeMasks)

        val directSurround = mapSurroundEncodings(collectConfirmedBitstreamEncodings(snapshot))
        val hiResPcm = mapHiResPcmEncodings(collectActiveHiResPcmEncodings(snapshot))
        val metricChips = listOfNotNull(rateLabel, channelsLabel)
        val summaryParts = listOfNotNull(routeLabel, rateLabel, channelsLabel)
        val isHdmiSurround = activeRoutes.any { it.routeType.isExternalOrHdmi } && directSurround.isNotEmpty()
        val tip = context.getString(
            if (isHdmiSurround) R.string.tip_audio_hdmi_surround else R.string.tip_audio_stereo_fallback,
        )

        return SpecEntry(
            id = "audio_active_output",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_audio_active_output),
            value = summaryParts.joinToString(" · "),
            description = context.getString(R.string.desc_audio_active_output),
            apiReference = "AudioManager.getAudioDevicesForAttributes() · AudioManager.getDevices(GET_DEVICES_OUTPUTS)",
            developerTip = tip,
            visualKind = SpecVisualKind.AUDIO_OUTPUT,
            chipValues = (listOf(routeLabel) + metricChips + directSurround + hiResPcm).distinct(),
            audioDetail = AudioDetail(
                activeRouteLabel = routeLabel,
                hasSurroundPassthrough = directSurround.isNotEmpty(),
                metricChips = metricChips,
                directFormatChips = directSurround,
                hiResPcmChips = hiResPcm,
                connectedOutputs = connectedDetails,
            ),
            relatedIds = listOf("audio_surround_formats", "audio_spatial", "audio_pipeline_latency"),
        )
    }

    private fun buildUnconfirmedOutputsEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
        connectedDetails: List<AudioOutputRouteDetail>,
    ): SpecEntry {
        val sole = snapshot.connectedOutputs.singleOrNull()
        val routeLabels = snapshot.connectedOutputs.map { routeTypeLabel(context, it.routeType) }.distinct()
        val soleRate = sole?.let { route ->
            formatSampleRateKhz(route.sampleRatesHz.maxOrNull() ?: snapshot.nativeSampleRateHz)?.let {
                context.getString(R.string.audio_sample_rate_khz, it)
            }
        }
        val soleChannels = sole?.let { formatChannelsLabel(context, it.channelCounts.maxOrNull(), it.channelMasks) }
        val metricChips = listOfNotNull(soleRate, soleChannels)
        val summaryParts = if (sole != null) {
            listOfNotNull(routeLabels.firstOrNull(), soleRate, soleChannels)
        } else {
            routeLabels
        }

        return SpecEntry(
            id = "audio_active_output",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.audio_detail_outputs_label),
            value = summaryParts.joinToString(" · "),
            description = context.getString(R.string.desc_audio_active_output),
            apiReference = "AudioManager.getDevices(GET_DEVICES_OUTPUTS)",
            developerTip = context.getString(R.string.tip_audio_stereo_fallback),
            visualKind = SpecVisualKind.AUDIO_OUTPUT,
            chipValues = (routeLabels + metricChips).distinct(),
            audioDetail = AudioDetail(
                activeRouteLabel = null,
                hasSurroundPassthrough = false,
                metricChips = metricChips,
                connectedOutputs = connectedDetails,
            ),
            relatedIds = listOf("audio_surround_formats", "audio_spatial", "audio_pipeline_latency"),
        )
    }

    private fun buildConnectedOutputDetails(
        context: Context,
        outputs: List<RawAudioOutputRoute>,
    ): List<AudioOutputRouteDetail> = outputs.map { route ->
        val routeRate = formatSampleRateKhz(route.sampleRatesHz.maxOrNull())?.let {
            context.getString(R.string.audio_sample_rate_khz, it)
        }
        val routeChannels = formatChannelsLabel(context, route.channelCounts.maxOrNull(), route.channelMasks)
        val formats = (mapSurroundEncodings(route.encodings) + mapHiResPcmEncodings(route.encodings)).distinct()
        AudioOutputRouteDetail(
            typeLabel = routeTypeLabel(context, route.routeType),
            isActive = route.isActive,
            maxSampleRateLabel = routeRate,
            maxChannelsLabel = routeChannels,
            formatChips = formats,
        )
    }

    private fun buildSurroundEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
    ): SpecEntry? {
        val directSurround = mapSurroundEncodings(collectConfirmedBitstreamEncodings(snapshot))
        val hiResPcm = mapHiResPcmEncodings(collectActiveHiResPcmEncodings(snapshot))
        val decoders = mapDecoderMimeTypes(snapshot.decoderMimeTypes)
        if (directSurround.isEmpty() && hiResPcm.isEmpty() && decoders.isEmpty()) return null

        val pcmLabel = resolveActivePcmLabel(context, snapshot)
        val value = resolveSurroundSummaryValue(
            directSurround = directSurround,
            hiResPcm = hiResPcm,
            decoders = decoders,
            pcmLabel = pcmLabel,
            onDeviceSummaryFormatter = { pcm, formattedDecoders ->
                context.getString(R.string.audio_on_device_summary, pcm, formattedDecoders)
            },
        )
        val tip = context.getString(
            if (directSurround.isNotEmpty()) R.string.tip_audio_hdmi_surround else R.string.tip_audio_stereo_fallback,
        )

        return SpecEntry(
            id = "audio_surround_formats",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_audio_surround_formats),
            value = value,
            description = context.getString(R.string.desc_audio_surround_formats),
            apiReference = "AudioManager.getDirectProfilesForAttributes() · getDirectPlaybackSupport() · MediaCodecList",
            developerTip = tip,
            visualKind = SpecVisualKind.AUDIO_OUTPUT,
            chipValues = (directSurround + hiResPcm + decoders).distinct(),
            audioDetail = AudioDetail(
                hasSurroundPassthrough = directSurround.isNotEmpty(),
                directFormatChips = directSurround,
                hiResPcmChips = hiResPcm,
                decoderChips = decoders,
            ),
            relatedIds = listOf("audio_active_output", "audio_spatial", "video_hdr_playback"),
        )
    }

    internal data class ActivePcmChannelInfo(val maxChannels: Int?, val channelMasks: Set<Int>)

    internal fun resolveActivePcmChannelInfo(snapshot: AudioSnapshot): ActivePcmChannelInfo {
        val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
        if (activeRoutes.isEmpty()) return ActivePcmChannelInfo(null, emptySet())
        val maxChannels = maxOfNullable(
            activeRoutes.flatMap { it.pcmChannelCounts }.maxOrNull(),
            snapshot.directPcmMaxChannels,
        )
        val masks = activeRoutes.flatMap { it.pcmChannelMasks }.toSet() + snapshot.directPcmChannelMasks
        return ActivePcmChannelInfo(maxChannels, masks)
    }

    private fun resolveActivePcmLabel(context: Context, snapshot: AudioSnapshot): String {
        val (activeMaxChannels, activeMasks) = resolveActivePcmChannelInfo(snapshot)
        if (activeMaxChannels == null) return context.getString(R.string.audio_pcm_only)
        val layoutOrCount = resolveSurroundLayout(activeMasks, activeMaxChannels)
            ?: context.getString(R.string.audio_channels_count, activeMaxChannels)
        return when {
            activeMaxChannels == CHANNELS_MONO -> context.getString(R.string.audio_mono_pcm_only)
            activeMaxChannels == CHANNELS_STEREO -> context.getString(R.string.audio_stereo_pcm_only)
            activeMaxChannels > CHANNELS_STEREO ->
                context.getString(R.string.audio_multichannel_pcm_detail, layoutOrCount)
            else -> context.getString(R.string.audio_pcm_only)
        }
    }

    private fun buildSpatializerEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
    ): SpecEntry? {
        val spatial = snapshot.spatializer ?: return null
        if (snapshot.isTelevision && !spatial.isSupported) return null

        val isReadyNow = spatial.isSupported && spatial.isAvailable && spatial.isEnabled
        val summaryParts = buildSpatializerSummary(context, spatial, isReadyNow)
        val featureChips = buildSpatializerFeatureChips(context, spatial)
        val tipRes = when {
            isReadyNow -> R.string.tip_audio_spatial_ready
            spatial.isSupported -> R.string.tip_audio_spatial_connect
            else -> R.string.tip_audio_spatial_unsupported
        }

        return SpecEntry(
            id = "audio_spatial",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_audio_spatial),
            value = summaryParts.joinToString(" · "),
            description = context.getString(R.string.desc_audio_spatial),
            apiReference = "AudioManager.getSpatializer() · Spatializer.getImmersiveAudioLevel() · isHeadTrackerAvailable()",
            developerTip = context.getString(tipRes),
            visualKind = if (featureChips.isNotEmpty()) SpecVisualKind.AUDIO_OUTPUT else SpecVisualKind.NONE,
            chipValues = featureChips,
            audioDetail = AudioDetail(
                isSpatialSupported = spatial.isSupported,
                isSpatialAvailable = spatial.isAvailable,
                isSpatialEnabled = spatial.isEnabled,
                isHeadTrackingAvailable = spatial.isHeadTrackerAvailable,
                featureChips = featureChips,
            ),
            relatedIds = listOf("audio_active_output", "audio_surround_formats"),
        )
    }

    private fun buildSpatializerSummary(
        context: Context,
        spatial: RawSpatializerInfo,
        isReadyNow: Boolean,
    ): List<String> = when {
        !spatial.isSupported -> listOf(context.getString(R.string.audio_spatial_not_supported))
        isReadyNow -> listOfNotNull(
            context.getString(R.string.audio_spatial_active),
            if (spatial.isHeadTrackerAvailable) context.getString(R.string.audio_spatial_head_tracking) else null,
        )
        spatial.isAvailable && !spatial.isEnabled -> listOf(
            context.getString(R.string.audio_spatial_available),
            context.getString(R.string.audio_spatial_disabled),
        )
        else -> listOf(context.getString(R.string.audio_spatial_supported_connect))
    }

    private fun buildSpatializerFeatureChips(
        context: Context,
        spatial: RawSpatializerInfo,
    ): List<String> {
        if (!spatial.isSupported) return emptyList()
        return buildList {
            add(context.getString(R.string.audio_spatial_multichannel))
            if (spatial.isAvailable) add(context.getString(R.string.audio_spatial_available))
            if (spatial.isEnabled) add(context.getString(R.string.audio_spatial_enabled))
            if (spatial.isHeadTrackerAvailable) add(context.getString(R.string.audio_spatial_head_tracking))
            if (spatial.canSpatialize51) add(context.getString(R.string.audio_spatial_51_ready))
        }
    }

    private fun buildPipelineLatencyEntry(
        context: Context,
        section: String,
        snapshot: AudioSnapshot,
    ): SpecEntry? {
        val rateLabel = formatSampleRateKhz(snapshot.nativeSampleRateHz)?.let {
            context.getString(R.string.audio_sample_rate_khz, it)
        }
        val bufferLabel = formatBufferLabel(context, snapshot.framesPerBuffer, snapshot.nativeSampleRateHz)
        val featureChips = buildPipelineFeatureChips(context, snapshot)
        val metricChips = listOfNotNull(rateLabel, bufferLabel)
        if (metricChips.isEmpty() && featureChips.isEmpty()) return null

        val tierLabel = when {
            snapshot.hasProAudioFeature -> context.getString(R.string.audio_cap_pro_audio)
            snapshot.hasLowLatencyFeature -> context.getString(R.string.audio_cap_low_latency)
            else -> null
        }
        val summaryParts = resolvePipelineSummaryParts(rateLabel, bufferLabel, tierLabel, featureChips)
        val tipRes = when {
            snapshot.hasProAudioFeature -> R.string.tip_audio_latency_pro
            snapshot.hasLowLatencyFeature -> R.string.tip_audio_latency_low
            else -> R.string.tip_audio_latency_standard
        }

        return SpecEntry(
            id = "audio_pipeline_latency",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_audio_pipeline_latency),
            value = summaryParts.joinToString(" · "),
            description = context.getString(R.string.desc_audio_pipeline_latency),
            apiReference = "AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE · PROPERTY_OUTPUT_FRAMES_PER_BUFFER · FEATURE_AUDIO_LOW_LATENCY",
            developerTip = context.getString(tipRes),
            visualKind = SpecVisualKind.AUDIO_OUTPUT,
            chipValues = (metricChips + featureChips).distinct(),
            audioDetail = AudioDetail(
                isProAudio = snapshot.hasProAudioFeature,
                isLowLatency = snapshot.hasLowLatencyFeature,
                metricChips = metricChips,
                featureChips = featureChips,
            ),
            relatedIds = listOf("audio_active_output", "audio_surround_formats"),
        )
    }

    private fun buildPipelineFeatureChips(context: Context, snapshot: AudioSnapshot): List<String> = buildList {
        if (snapshot.hasProAudioFeature) add(context.getString(R.string.audio_cap_pro_audio))
        if (snapshot.hasLowLatencyFeature) add(context.getString(R.string.audio_cap_low_latency))
        if (snapshot.hasMidiFeature) add(context.getString(R.string.audio_cap_midi))
        if (snapshot.supportsUnprocessedInput) add(context.getString(R.string.audio_cap_unprocessed))
    }

    private fun formatBufferLabel(context: Context, frames: Int?, sampleRateHz: Int?): String? {
        if (frames == null || frames <= 0) return null
        val msLabel = formatBufferLatencyMs(frames, sampleRateHz)
        return if (msLabel != null) {
            context.getString(R.string.audio_buffer_frames_ms, frames, msLabel)
        } else {
            context.getString(R.string.audio_buffer_frames_only, frames)
        }
    }

    private fun formatChannelsLabel(
        context: Context,
        channels: Int?,
        channelMasks: Set<Int> = emptySet(),
    ): String? {
        val validChannels = channels?.takeIf { it > 0 } ?: return null
        val layout = resolveSurroundLayout(channelMasks, validChannels)
        return when {
            validChannels == CHANNELS_MONO -> context.getString(R.string.audio_channels_mono)
            validChannels == CHANNELS_STEREO -> context.getString(R.string.audio_channels_stereo)
            layout != null -> context.getString(
                R.string.audio_channels_layout,
                layout,
                context.getString(R.string.audio_channels_count, validChannels),
            )
            else -> context.getString(R.string.audio_channels_count, validChannels)
        }
    }

    internal fun routeTypeLabel(context: Context, type: AudioRouteType): String =
        context.getString(type.labelRes)

    private fun maxOfNullable(a: Int?, b: Int?): Int? = when {
        a == null -> b
        b == null -> a
        else -> maxOf(a, b)
    }

    private const val AUDIO_ENTRY_PREFIX = "audio_"
    private const val CAMERA_ENTRY_PREFIX = "camera_"
    private const val XR_ENTRY_PREFIX = "xr_"
    private const val WEAR_ENTRY_PREFIX = "wear_"
}
