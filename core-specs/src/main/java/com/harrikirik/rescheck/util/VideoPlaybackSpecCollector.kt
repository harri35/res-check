package com.harrikirik.rescheck.util

import android.content.Context
import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import com.harrikirik.rescheck.model.VideoCodecDetail
import com.harrikirik.rescheck.util.VideoCodecProfileFormatter.BitDepthTier
import timber.log.Timber
import java.util.Locale

/**
 * Collects zero-permission video playback capabilities: hardware vs. software MediaCodec decoders,
 * max resolution/FPS performance tiers, 8-bit/10-bit/HDR profiles, end-to-end HDR playback readiness,
 * and Widevine DRM (L1/L3 + HDCP).
 *
 * Probing uses Binder IPC (`MediaCodecList` and `MediaDrm`) and is cached in-memory so live window
 * resizes or fold changes never incur frame drops.
 */
object VideoPlaybackSpecCollector {

    private const val WIDTH_8K = 7680
    private const val HEIGHT_8K = 4320
    private const val WIDTH_4K = 3840
    private const val HEIGHT_4K = 2160
    private const val WIDTH_1440P = 2560
    private const val HEIGHT_1440P = 1440
    private const val WIDTH_1080P = 1920
    private const val HEIGHT_1080P = 1080
    private const val WIDTH_720P = 1280
    private const val HEIGHT_720P = 720
    private const val WIDTH_480P = 720
    private const val HEIGHT_480P = 480

    private const val FPS_120 = 120
    private const val FPS_60 = 60
    private const val FPS_30 = 30
    private const val FPS_24 = 24

    private val SOFTWARE_CODEC_PREFIXES = listOf(
        "omx.google.",
        "c2.android.",
        "omx.ffmpeg.",
        "omx.sec.avc.sw.",
        "omx.sec.hevc.sw.",
        "omx.sec.vp8.sw.",
        "omx.sec.vp9.sw.",
    )

    enum class VideoPerformanceTier(val width: Int, val height: Int, val fps: Int, val label: String, val is4kOrHigher: Boolean) {
        UHD_8K_60(WIDTH_8K, HEIGHT_8K, FPS_60, "8K 60fps", true),
        UHD_8K_30(WIDTH_8K, HEIGHT_8K, FPS_30, "8K 30fps", true),
        UHD_4K_120(WIDTH_4K, HEIGHT_4K, FPS_120, "4K 120fps", true),
        UHD_4K_60(WIDTH_4K, HEIGHT_4K, FPS_60, "4K 60fps", true),
        UHD_4K_30(WIDTH_4K, HEIGHT_4K, FPS_30, "4K 30fps", true),
        UHD_4K_24(WIDTH_4K, HEIGHT_4K, FPS_24, "4K 24fps", true),
        QHD_1440P_60(WIDTH_1440P, HEIGHT_1440P, FPS_60, "1440p 60fps", false),
        FHD_1080P_120(WIDTH_1080P, HEIGHT_1080P, FPS_120, "1080p 120fps", false),
        FHD_1080P_60(WIDTH_1080P, HEIGHT_1080P, FPS_60, "1080p 60fps", false),
        FHD_1080P_30(WIDTH_1080P, HEIGHT_1080P, FPS_30, "1080p 30fps", false),
        HD_720P_60(WIDTH_720P, HEIGHT_720P, FPS_60, "720p 60fps", false),
        HD_720P_30(WIDTH_720P, HEIGHT_720P, FPS_30, "720p 30fps", false),
        SD_480P_60(WIDTH_480P, HEIGHT_480P, FPS_60, "480p 60fps", false),
        SD_480P_30(WIDTH_480P, HEIGHT_480P, FPS_30, "480p 30fps", false),
    }

    data class RawVideoDecoderInfo(
        val name: String,
        val canonicalName: String,
        val mimeType: String,
        val isHardwareAccelerated: Boolean,
        val isSoftwareOnly: Boolean,
        val isAlias: Boolean = false,
        val maxWidth: Int? = null,
        val maxHeight: Int? = null,
        val maxBitrateBps: Int? = null,
        val bestTier: VideoPerformanceTier? = null,
        val profileLevels: List<Pair<Int, Int>> = emptyList(),
        val supportsSecurePlayback: Boolean = false,
        val supportsTunneledPlayback: Boolean = false,
        val supportsLowLatency: Boolean = false,
        val requiresSpecialPlayback: Boolean = false,
        val maxInstances: Int? = null,
    )

    data class WidevineDrmInfo(
        val isSupported: Boolean = false,
        val securityLevel: String? = null,
        val version: String? = null,
        val maxHdcpLevel: String? = null,
        val currentHdcpLevel: String? = null,
    )

    data class VideoPlaybackSnapshot(val decoders: List<RawVideoDecoderInfo> = emptyList(), val widevine: WidevineDrmInfo = WidevineDrmInfo())

    internal data class AggregatedCodec(
        val specId: String,
        val mimeType: String,
        val shortName: String,
        @param:StringRes val titleRes: Int,
        @param:StringRes val descriptionRes: Int,
        val isSupported: Boolean,
        val isHardwareAccelerated: Boolean,
        val hasSoftwareFallback: Boolean,
        val bestTier: VideoPerformanceTier?,
        val fallbackResolutionLabel: String?,
        val profileSummary: VideoCodecProfileFormatter.ProfileSummary,
        val maxBitrateBps: Int?,
        val supportsSecurePlayback: Boolean,
        val supportsTunneledPlayback: Boolean,
        val supportsLowLatency: Boolean,
        val hasSecureHwDecoder: Boolean,
        val maxInstances: Int?,
        val decoderNames: List<String>,
    ) {
        val maxResolutionFpsLabel: String?
            get() = bestTier?.label ?: fallbackResolutionLabel
    }

    private data class TrackedCodecSpec(
        val specId: String,
        val mimeType: String,
        val shortName: String,
        @param:StringRes val titleRes: Int,
        @param:StringRes val descriptionRes: Int,
        val alwaysShow: Boolean,
    )

    private val TRACKED_CODECS = listOf(
        TrackedCodecSpec(
            specId = "video_codec_avc",
            mimeType = VideoCodecProfileFormatter.MIME_AVC,
            shortName = "H.264",
            titleRes = R.string.text_video_codec_avc,
            descriptionRes = R.string.desc_video_codec_avc,
            alwaysShow = true,
        ),
        TrackedCodecSpec(
            specId = "video_codec_hevc",
            mimeType = VideoCodecProfileFormatter.MIME_HEVC,
            shortName = "HEVC",
            titleRes = R.string.text_video_codec_hevc,
            descriptionRes = R.string.desc_video_codec_hevc,
            alwaysShow = true,
        ),
        TrackedCodecSpec(
            specId = "video_codec_vp9",
            mimeType = VideoCodecProfileFormatter.MIME_VP9,
            shortName = "VP9",
            titleRes = R.string.text_video_codec_vp9,
            descriptionRes = R.string.desc_video_codec_vp9,
            alwaysShow = true,
        ),
        TrackedCodecSpec(
            specId = "video_codec_av1",
            mimeType = VideoCodecProfileFormatter.MIME_AV1,
            shortName = "AV1",
            titleRes = R.string.text_video_codec_av1,
            descriptionRes = R.string.desc_video_codec_av1,
            alwaysShow = true,
        ),
        TrackedCodecSpec(
            specId = "video_codec_dolby_vision",
            mimeType = VideoCodecProfileFormatter.MIME_DOLBY_VISION,
            shortName = "Dolby Vision",
            titleRes = R.string.text_video_codec_dolby_vision,
            descriptionRes = R.string.desc_video_codec_dolby_vision,
            alwaysShow = true,
        ),
        TrackedCodecSpec(
            specId = "video_codec_mpeg2",
            mimeType = VideoCodecProfileFormatter.MIME_MPEG2,
            shortName = "MPEG-2",
            titleRes = R.string.text_video_codec_mpeg2,
            descriptionRes = R.string.desc_video_codec_mpeg2,
            alwaysShow = false,
        ),
    )

    private val TRACKED_MIME_SET = TRACKED_CODECS.map { it.mimeType }.toSet()

    @Volatile
    private var cached: VideoPlaybackSnapshot? = null

    fun cachedSnapshot(): VideoPlaybackSnapshot? = cached

    fun clearCache() {
        cached = null
    }

    /**
     * Probes Android's MediaCodecList and MediaDrm. Safe to invoke on a background dispatcher;
     * caches the snapshot for subsequent fast reads during UI/layout updates.
     */
    fun probe(forceRefresh: Boolean = false): VideoPlaybackSnapshot {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val decoders = runCatching { VideoPlaybackPlatformProbe.probeVideoDecoders(TRACKED_MIME_SET) }
            .onFailure { Timber.w(it, "VideoPlaybackSpecCollector -> probeVideoDecoders failed") }
            .getOrDefault(emptyList())
        val widevine = runCatching { VideoPlaybackPlatformProbe.probeWidevineDrm() }
            .onFailure { Timber.w(it, "VideoPlaybackSpecCollector -> probeWidevineDrm failed") }
            .getOrDefault(WidevineDrmInfo())
        return VideoPlaybackSnapshot(decoders = decoders, widevine = widevine).also { cached = it }
    }

    fun isSoftwareCodecName(name: String): Boolean {
        val lower = name.trim().lowercase(Locale.ROOT)
        if (SOFTWARE_CODEC_PREFIXES.any { lower.startsWith(it) }) return true
        return lower.contains(".sw.") || lower.endsWith(".sw")
    }

    fun buildEntries(
        context: Context,
        snapshot: VideoPlaybackSnapshot,
        displayHdrTypes: List<String> = emptyList(),
    ): List<SpecEntry> {
        val section = context.getString(R.string.text_video_playback)
        val aggregated = aggregateAllCodecs(snapshot.decoders)
        val entries = ArrayList<SpecEntry>()

        entries.add(buildRecommendedEncodeEntry(context, section, aggregated, snapshot.widevine))

        for (codec in aggregated) {
            val trackedSpec = TRACKED_CODECS.first { it.specId == codec.specId }
            if (trackedSpec.alwaysShow || codec.isHardwareAccelerated) {
                entries.add(buildCodecSpecEntry(context, section, codec))
            }
        }

        entries.add(buildHdrPlaybackEntry(context, section, aggregated, displayHdrTypes))
        entries.add(buildWidevineEntry(context, section, snapshot.widevine, aggregated))
        return entries
    }

    internal fun aggregateAllCodecs(decoders: List<RawVideoDecoderInfo>): List<AggregatedCodec> {
        val nonAliases = decoders.filterNot { it.isAlias }
        return TRACKED_CODECS.map { tracked ->
            val matching = nonAliases.filter { it.mimeType.equals(tracked.mimeType, ignoreCase = true) }
            aggregateSingleCodec(tracked, matching)
        }
    }

    private fun aggregateSingleCodec(
        tracked: TrackedCodecSpec,
        matching: List<RawVideoDecoderInfo>,
    ): AggregatedCodec {
        val regularDecoders = matching.filterNot { it.requiresSpecialPlayback }
        val hwSpecial = matching.filter { it.requiresSpecialPlayback && it.isHardwareAccelerated && !it.isSoftwareOnly }
        val hwRegular = regularDecoders.filter { it.isHardwareAccelerated && !it.isSoftwareOnly }
        val swRegular = regularDecoders.filter { it.isSoftwareOnly || !it.isHardwareAccelerated }
        val primary = hwRegular.ifEmpty { swRegular }
        val diagnosticPool = if (hwRegular.isNotEmpty()) hwRegular + hwSpecial else primary

        val mergedProfiles = primary.flatMap { it.profileLevels }.distinct()
        val profileSummary = VideoCodecProfileFormatter.summarizeProfiles(tracked.mimeType, mergedProfiles)
        val bestTier = primary.mapNotNull { it.bestTier }.minByOrNull { it.ordinal }
        val fallbackRes = computeFallbackResolutionLabel(primary)
        val maxBitrate = primary.mapNotNull { it.maxBitrateBps }.maxOrNull()
        val maxInstances = primary.mapNotNull { it.maxInstances }.filter { it > 0 }.maxOrNull()
        val names = diagnosticPool.map { it.canonicalName.ifBlank { it.name } }.distinct()
        val hasSecureHw = hwRegular.any { it.supportsSecurePlayback } || hwSpecial.any { it.supportsSecurePlayback }

        return AggregatedCodec(
            specId = tracked.specId,
            mimeType = tracked.mimeType,
            shortName = tracked.shortName,
            titleRes = tracked.titleRes,
            descriptionRes = tracked.descriptionRes,
            isSupported = regularDecoders.isNotEmpty(),
            isHardwareAccelerated = hwRegular.isNotEmpty(),
            hasSoftwareFallback = hwRegular.isNotEmpty() && swRegular.isNotEmpty(),
            bestTier = bestTier,
            fallbackResolutionLabel = fallbackRes,
            profileSummary = profileSummary,
            maxBitrateBps = maxBitrate,
            supportsSecurePlayback = diagnosticPool.any { it.supportsSecurePlayback },
            supportsTunneledPlayback = diagnosticPool.any { it.supportsTunneledPlayback },
            supportsLowLatency = primary.any { it.supportsLowLatency },
            hasSecureHwDecoder = hasSecureHw,
            maxInstances = maxInstances,
            decoderNames = names,
        )
    }

    private fun computeFallbackResolutionLabel(decoders: List<RawVideoDecoderInfo>): String? {
        val best = decoders
            .filter { (it.maxWidth ?: 0) > 0 && (it.maxHeight ?: 0) > 0 }
            .maxByOrNull { (it.maxWidth ?: 0).toLong() * (it.maxHeight ?: 0).toLong() }
            ?: return null
        return "${best.maxWidth}x${best.maxHeight}"
    }

    private fun buildRecommendedEncodeEntry(
        context: Context,
        section: String,
        codecs: List<AggregatedCodec>,
        widevine: WidevineDrmInfo,
    ): SpecEntry {
        val coreCodecs = codecs.filter { it.specId in CORE_ENCODE_CODEC_IDS }
        val hwCodecs = coreCodecs.filter { it.isHardwareAccelerated }
        val summaryValue = formatEncodeRecommendationValue(context, hwCodecs)
        val chips = buildSummaryChips(context, coreCodecs, widevine)

        return SpecEntry(
            id = "video_recommended_encode",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_video_recommended_encode),
            value = summaryValue,
            description = context.getString(R.string.desc_video_recommended_encode),
            apiReference = "MediaCodecList(ALL_CODECS) · MediaCodecInfo.isHardwareAccelerated()",
            developerTip = context.getString(R.string.tip_video_recommended_encode),
            visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
            chipValues = chips,
            relatedIds = listOf(
                "video_codec_avc",
                "video_codec_hevc",
                "video_codec_av1",
                "video_hdr_playback",
                "video_widevine_drm",
            ),
        )
    }

    internal enum class HdrPlaybackReadiness {
        END_TO_END,
        FORMAT_MISMATCH,
        DECODE_ONLY_SDR_DISPLAY,
        DISPLAY_ONLY_NO_HW_DECODER,
        SDR_ONLY,
    }

    internal data class HdrReadinessSummary(
        val readiness: HdrPlaybackReadiness,
        val displayHdrTypes: List<String>,
        val matchedHdrFormats: List<String>,
        val hwHdrCodecNames: List<String>,
    )

    internal data class EncodeTargetSummary(val topCodecLabels: List<String>, val bestTier: VideoPerformanceTier?)

    internal fun evaluateEncodeTarget(codecs: List<AggregatedCodec>): EncodeTargetSummary {
        val coreHw = codecs.filter { it.specId in CORE_ENCODE_CODEC_IDS && it.isHardwareAccelerated }
        if (coreHw.isEmpty()) return EncodeTargetSummary(emptyList(), null)
        val preferredOrder = listOf("video_codec_av1", "video_codec_hevc", "video_codec_avc", "video_codec_vp9")
        val selected = preferredOrder
            .mapNotNull { id -> coreHw.firstOrNull { it.specId == id } }
            .take(MAX_RECOMMENDED_CODECS)
        val topCodecs = selected.map { codec ->
            if (codec.specId == "video_codec_hevc" && codec.profileSummary.bitDepthTier.rank >= BitDepthTier.BIT_10.rank) {
                "${codec.shortName} 10-bit"
            } else {
                codec.shortName
            }
        }
        val bestTier = selected.mapNotNull { it.bestTier }.minByOrNull { it.ordinal }
        return EncodeTargetSummary(topCodecLabels = topCodecs, bestTier = bestTier)
    }

    internal fun evaluateHdrReadiness(
        codecs: List<AggregatedCodec>,
        displayHdrTypes: List<String>,
    ): HdrReadinessSummary {
        val hwHdrCodecsWithFormats = codecs
            .filter { it.isHardwareAccelerated }
            .map { codec -> codec to resolveHwDecoderHdrFormats(codec) }
            .filter { (_, formats) -> formats.isNotEmpty() }
        val hwHdrCodecNames = hwHdrCodecsWithFormats.map { (codec, _) -> codec.shortName }
        val hwHdrFormats = hwHdrCodecsWithFormats.flatMap { (_, formats) -> formats }.toSet()
        val matchedFormats = displayHdrTypes.filter { it in hwHdrFormats }.distinct()

        val hasDisplayHdr = displayHdrTypes.isNotEmpty()
        val hasHwHdr = hwHdrCodecNames.isNotEmpty()
        val readiness = when {
            matchedFormats.isNotEmpty() -> HdrPlaybackReadiness.END_TO_END
            hasDisplayHdr && hasHwHdr -> HdrPlaybackReadiness.FORMAT_MISMATCH
            hasHwHdr -> HdrPlaybackReadiness.DECODE_ONLY_SDR_DISPLAY
            hasDisplayHdr -> HdrPlaybackReadiness.DISPLAY_ONLY_NO_HW_DECODER
            else -> HdrPlaybackReadiness.SDR_ONLY
        }
        return HdrReadinessSummary(readiness, displayHdrTypes, matchedFormats, hwHdrCodecNames)
    }

    private fun resolveHwDecoderHdrFormats(codec: AggregatedCodec): Set<String> = buildSet {
        addAll(codec.profileSummary.hdrFormats)
        // Android CodecProfileLevel has no dedicated HLG constant for HEVC or AV1; HLG10 uses standard 10-bit profiles.
        if (codec.mimeType in HLG_10BIT_MIMES && codec.profileSummary.bitDepthTier.rank >= BitDepthTier.BIT_10.rank) {
            add("HLG")
        }
    }

    private fun formatEncodeRecommendationValue(
        context: Context,
        hwCodecs: List<AggregatedCodec>,
    ): String {
        val plan = evaluateEncodeTarget(hwCodecs)
        if (plan.topCodecLabels.isEmpty()) return context.getString(R.string.video_encode_sw_only)
        val codecPart = plan.topCodecLabels.joinToString(" / ")
        val bestTier = plan.bestTier
        return if (bestTier != null) {
            "$codecPart · ${context.getString(R.string.video_up_to_tier, bestTier.label)}"
        } else {
            codecPart
        }
    }

    private fun buildSummaryChips(
        context: Context,
        coreCodecs: List<AggregatedCodec>,
        widevine: WidevineDrmInfo,
    ): List<String> = buildList {
        for (codec in coreCodecs) {
            when {
                codec.isHardwareAccelerated -> add(context.getString(R.string.video_chip_hw, codec.shortName))
                codec.isSupported -> add(context.getString(R.string.video_chip_sw, codec.shortName))
            }
        }
        val bestHwTier = coreCodecs.filter { it.isHardwareAccelerated }.mapNotNull { it.bestTier }.minByOrNull { it.ordinal }
        if (bestHwTier != null) {
            add(bestHwTier.label)
        }
        if (widevine.isSupported && !widevine.securityLevel.isNullOrBlank()) {
            add("Widevine ${widevine.securityLevel}")
        }
    }

    private fun buildCodecSpecEntry(
        context: Context,
        section: String,
        codec: AggregatedCodec,
    ): SpecEntry {
        val title = context.getString(codec.titleRes)
        val bitDepthLabel = formatBitDepthLabel(context, codec.profileSummary.bitDepthTier)
        val value = formatCodecSummaryValue(context, codec, bitDepthLabel)
        val features = buildCodecFeatureLabels(context, codec)
        val bitrateLabel = VideoCodecProfileFormatter.formatBitrate(codec.maxBitrateBps)?.let {
            context.getString(R.string.video_max_bitrate, it)
        }

        val detail = VideoCodecDetail(
            codecTitle = title,
            mimeType = codec.mimeType,
            isSupported = codec.isSupported,
            isHardwareAccelerated = codec.isHardwareAccelerated,
            hasSoftwareFallback = codec.hasSoftwareFallback,
            maxResolutionFps = codec.maxResolutionFpsLabel,
            bitDepthLabel = bitDepthLabel,
            hdrFormats = codec.profileSummary.hdrFormats,
            maxProfileLevel = codec.profileSummary.highestProfileLevel,
            maxBitrateLabel = bitrateLabel,
            features = features,
            decoderNames = codec.decoderNames,
            maxInstances = codec.maxInstances,
        )

        val apiRef = buildString {
            append("MediaCodecInfo (").append(codec.mimeType).append(')')
            if (codec.decoderNames.isNotEmpty()) {
                append(" · ").append(codec.decoderNames.first())
            }
        }

        return SpecEntry(
            id = codec.specId,
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = title,
            value = value,
            description = context.getString(codec.descriptionRes),
            apiReference = apiRef,
            developerTip = resolveCodecDeveloperTip(context, codec),
            visualKind = if (codec.isSupported) SpecVisualKind.VIDEO_CODEC else SpecVisualKind.NONE,
            chipValues = if (codec.isSupported) buildCodecExportChips(detail, features) else emptyList(),
            videoCodecDetail = if (codec.isSupported) detail else null,
            relatedIds = listOf("video_recommended_encode", "video_hdr_playback", "video_widevine_drm"),
        )
    }

    private fun formatCodecSummaryValue(
        context: Context,
        codec: AggregatedCodec,
        bitDepthLabel: String?,
    ): String {
        if (!codec.isSupported) return context.getString(R.string.text_not_supported)
        val accelLabel = context.getString(
            if (codec.isHardwareAccelerated) R.string.video_accel_hardware else R.string.video_accel_software,
        )
        return listOfNotNull(
            accelLabel,
            codec.maxResolutionFpsLabel,
            bitDepthLabel,
        ).joinToString(" · ")
    }

    private fun buildCodecFeatureLabels(context: Context, codec: AggregatedCodec): List<String> = buildList {
        if (codec.supportsSecurePlayback) add(context.getString(R.string.video_feature_secure))
        if (codec.supportsTunneledPlayback) add(context.getString(R.string.video_feature_tunneled))
        if (codec.supportsLowLatency) add(context.getString(R.string.video_feature_low_latency))
        codec.maxInstances?.let { add(context.getString(R.string.video_max_instances, it)) }
    }

    private fun buildCodecExportChips(detail: VideoCodecDetail, features: List<String>): List<String> = buildList {
        detail.maxResolutionFps?.let { add(it) }
        detail.bitDepthLabel?.let { add(it) }
        detail.maxProfileLevel?.let { add(it) }
        detail.maxBitrateLabel?.let { add(it) }
        addAll(features)
    }

    private fun formatBitDepthLabel(context: Context, tier: BitDepthTier): String? = when (tier) {
        BitDepthTier.BIT_8 -> context.getString(R.string.video_bit_depth_8)
        BitDepthTier.BIT_10 -> context.getString(R.string.video_bit_depth_10)
        BitDepthTier.BIT_10_12 -> context.getString(R.string.video_bit_depth_10_12)
        BitDepthTier.BIT_10_HDR -> context.getString(R.string.video_bit_depth_10_hdr)
        BitDepthTier.BIT_10_12_HDR -> context.getString(R.string.video_bit_depth_10_12_hdr)
        BitDepthTier.UNKNOWN -> null
    }

    private fun resolveCodecDeveloperTip(context: Context, codec: AggregatedCodec): String? = when {
        codec.supportsTunneledPlayback && codec.specId in setOf("video_codec_hevc", "video_codec_av1", "video_codec_dolby_vision") ->
            context.getString(R.string.tip_video_codec_tunneled)
        codec.specId == "video_codec_avc" -> context.getString(R.string.tip_video_codec_avc)
        codec.specId == "video_codec_hevc" && codec.isSupported -> context.getString(R.string.tip_video_codec_hevc)
        codec.specId == "video_codec_av1" && codec.isHardwareAccelerated -> context.getString(R.string.tip_video_codec_av1_hw)
        codec.specId == "video_codec_av1" -> context.getString(R.string.tip_video_codec_av1_sw)
        else -> null
    }

    private fun buildHdrPlaybackEntry(
        context: Context,
        section: String,
        codecs: List<AggregatedCodec>,
        displayHdrTypes: List<String>,
    ): SpecEntry {
        val summary = evaluateHdrReadiness(codecs, displayHdrTypes)
        val hasDisplayHdr = summary.displayHdrTypes.isNotEmpty()

        val value = when (summary.readiness) {
            HdrPlaybackReadiness.END_TO_END ->
                context.getString(R.string.video_hdr_end_to_end, summary.matchedHdrFormats.joinToString(", "))
            HdrPlaybackReadiness.FORMAT_MISMATCH -> context.getString(R.string.video_hdr_format_mismatch)
            HdrPlaybackReadiness.DECODE_ONLY_SDR_DISPLAY -> context.getString(R.string.video_hdr_decode_only)
            HdrPlaybackReadiness.DISPLAY_ONLY_NO_HW_DECODER -> context.getString(R.string.video_hdr_display_only)
            HdrPlaybackReadiness.SDR_ONLY -> context.getString(R.string.video_hdr_sdr_only)
        }

        val chips = buildList {
            if (hasDisplayHdr) {
                add(context.getString(R.string.video_hdr_chip_display, summary.displayHdrTypes.joinToString(", ")))
            } else {
                add(context.getString(R.string.video_hdr_chip_sdr_display))
            }
            if (summary.hwHdrCodecNames.isNotEmpty()) {
                add(context.getString(R.string.video_hdr_chip_decoders, summary.hwHdrCodecNames.joinToString(", ")))
            }
        }

        val tip = when (summary.readiness) {
            HdrPlaybackReadiness.END_TO_END -> context.getString(R.string.tip_video_hdr_end_to_end)
            HdrPlaybackReadiness.DECODE_ONLY_SDR_DISPLAY,
            HdrPlaybackReadiness.FORMAT_MISMATCH,
            -> context.getString(R.string.tip_video_hdr_tone_mapped)
            else -> null
        }

        return SpecEntry(
            id = "video_hdr_playback",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_video_hdr_playback),
            value = value,
            description = context.getString(R.string.desc_video_hdr_playback),
            apiReference = "Display.getHdrCapabilities() · MediaCodecInfo.CodecProfileLevel",
            developerTip = tip,
            visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
            chipValues = chips,
            relatedIds = listOf(
                "display_0_hdr",
                "display_0_wide_color_gamut",
                "video_codec_hevc",
                "video_codec_av1",
                "video_codec_vp9",
                "video_codec_dolby_vision",
            ),
        )
    }

    private fun buildWidevineEntry(
        context: Context,
        section: String,
        widevine: WidevineDrmInfo,
        codecs: List<AggregatedCodec>,
    ): SpecEntry {
        val hasSecureHw = codecs.any { it.hasSecureHwDecoder }
        val normalizedLevel = widevine.securityLevel?.trim()?.uppercase(Locale.ROOT)
        val levelLabel = resolveWidevineLevelLabel(context, normalizedLevel)
        val maxHdcp = cleanHdcpLabel(widevine.maxHdcpLevel)
        val currentHdcp = cleanHdcpLabel(widevine.currentHdcpLevel)
        val value = if (!widevine.isSupported || levelLabel == null) {
            context.getString(R.string.text_not_supported)
        } else {
            listOfNotNull(levelLabel, maxHdcp).joinToString(" · ")
        }
        val chips = buildWidevineChips(context, levelLabel, widevine.version, maxHdcp, currentHdcp, hasSecureHw)
        val tip = when (normalizedLevel) {
            "L1" -> context.getString(R.string.tip_video_widevine_l1)
            "L3" -> context.getString(R.string.tip_video_widevine_l3)
            else -> null
        }

        return SpecEntry(
            id = "video_widevine_drm",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_video_widevine_drm),
            value = value,
            description = context.getString(R.string.desc_video_widevine_drm),
            apiReference = "MediaDrm(WIDEVINE_UUID).getPropertyString(\"securityLevel\" / \"maxHdcpLevel\")",
            developerTip = tip,
            visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
            chipValues = chips,
            relatedIds = listOf("video_recommended_encode", "video_hdr_playback"),
        )
    }

    private fun resolveWidevineLevelLabel(context: Context, normalizedLevel: String?): String? = when (normalizedLevel) {
        "L1" -> context.getString(R.string.video_drm_l1)
        "L3" -> context.getString(R.string.video_drm_l3)
        null, "" -> null
        else -> normalizedLevel
    }

    @Suppress("LongParameterList")
    private fun buildWidevineChips(
        context: Context,
        levelLabel: String?,
        version: String?,
        maxHdcp: String?,
        currentHdcp: String?,
        hasSecureHw: Boolean,
    ): List<String> = buildList {
        levelLabel?.let { add(it) }
        version?.takeIf { it.isNotBlank() }?.let { add(context.getString(R.string.video_drm_version, it)) }
        maxHdcp?.let { add(context.getString(R.string.video_drm_max_hdcp, it)) }
        if (currentHdcp != null && currentHdcp != maxHdcp) {
            add(context.getString(R.string.video_drm_current_hdcp, currentHdcp))
        }
        if (hasSecureHw) {
            add(context.getString(R.string.video_drm_secure_decoders))
        }
    }

    internal fun cleanHdcpLabel(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("Disconnected", ignoreCase = true) || trimmed.equals("None", ignoreCase = true)) {
            return null
        }
        return trimmed.replace('-', ' ')
    }

    internal fun selectBestPerformanceTier(
        hasPerformancePoints: Boolean,
        isSizeSupported: (Int, Int) -> Boolean,
        coversPerformancePoint: (VideoPerformanceTier) -> Boolean,
        areSizeAndRateSupported: (Int, Int, Double) -> Boolean,
    ): VideoPerformanceTier? {
        if (hasPerformancePoints) {
            val covered = VideoPerformanceTier.entries.firstOrNull { tier ->
                isSizeSupported(tier.width, tier.height) && coversPerformancePoint(tier)
            }
            if (covered != null) return covered
        }
        return VideoPerformanceTier.entries.firstOrNull { tier ->
            areSizeAndRateSupported(tier.width, tier.height, tier.fps.toDouble())
        }
    }

    private val HLG_10BIT_MIMES = setOf(
        VideoCodecProfileFormatter.MIME_HEVC,
        VideoCodecProfileFormatter.MIME_VP9,
        VideoCodecProfileFormatter.MIME_AV1,
    )

    private val CORE_ENCODE_CODEC_IDS = setOf(
        "video_codec_avc",
        "video_codec_hevc",
        "video_codec_vp9",
        "video_codec_av1",
    )
    private const val MAX_RECOMMENDED_CODECS = 3
}
