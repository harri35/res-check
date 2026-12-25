package com.harrikirik.rescheck.util

import android.annotation.SuppressLint
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList
import android.media.MediaDrm
import android.os.Build
import androidx.annotation.RequiresApi
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.RawVideoDecoderInfo
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.VideoPerformanceTier
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.WidevineDrmInfo
import java.util.Locale
import java.util.UUID

/**
 * Android platform Binder IPC probes for `MediaCodecList` and `MediaDrm`, separated from
 * [VideoPlaybackSpecCollector] so aggregation and entry formatting remain compact and JVM-testable.
 */
internal object VideoPlaybackPlatformProbe {

    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    fun probeVideoDecoders(trackedMimeTypes: Set<String>): List<RawVideoDecoderInfo> {
        val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
        val results = ArrayList<RawVideoDecoderInfo>()
        for (codecInfo in codecList.codecInfos) {
            if (codecInfo.isEncoder) continue
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && codecInfo.isAlias) continue
            for (mime in codecInfo.supportedTypes) {
                val normalizedMime = mime.lowercase(Locale.ROOT)
                if (normalizedMime !in trackedMimeTypes) continue
                extractDecoderInfo(codecInfo, normalizedMime)?.let { results.add(it) }
            }
        }
        return results
    }

    fun probeWidevineDrm(): WidevineDrmInfo {
        if (!MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)) {
            return WidevineDrmInfo(isSupported = false)
        }
        val drm = MediaDrm(WIDEVINE_UUID)
        return try {
            WidevineDrmInfo(
                isSupported = true,
                securityLevel = readDrmProperty(drm, "securityLevel"),
                version = readDrmProperty(drm, MediaDrm.PROPERTY_VERSION),
                maxHdcpLevel = readDrmProperty(drm, "maxHdcpLevel"),
                currentHdcpLevel = readDrmProperty(drm, "hdcpLevel"),
            )
        } finally {
            closeDrmSafely(drm)
        }
    }

    @SuppressLint("InlinedApi")
    private fun extractDecoderInfo(
        codecInfo: MediaCodecInfo,
        mimeType: String,
    ): RawVideoDecoderInfo? {
        val capabilities = runCatching { codecInfo.getCapabilitiesForType(mimeType) }.getOrNull() ?: return null
        val videoCaps = capabilities.videoCapabilities
        val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            codecInfo.isHardwareAccelerated
        } else {
            !VideoPlaybackSpecCollector.isSoftwareCodecName(codecInfo.name)
        }
        val isSw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            codecInfo.isSoftwareOnly
        } else {
            VideoPlaybackSpecCollector.isSoftwareCodecName(codecInfo.name)
        }
        val canonical = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            codecInfo.canonicalName
        } else {
            codecInfo.name
        }
        val bestTier = videoCaps?.let { resolveBestPerformanceTier(it) }
        val profileLevels = capabilities.profileLevels.orEmpty().map { it.profile to it.level }
        val lowLatency = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            runCatching { capabilities.isFeatureSupported(CodecCapabilities.FEATURE_LowLatency) }.getOrDefault(false)
        val requiresSecure = isFeatureRequired(capabilities, CodecCapabilities.FEATURE_SecurePlayback)
        val requiresTunneled = isFeatureRequired(capabilities, CodecCapabilities.FEATURE_TunneledPlayback)
        val supportsSecure = requiresSecure ||
            isFeatureSupported(capabilities, CodecCapabilities.FEATURE_SecurePlayback)
        val supportsTunneled = requiresTunneled ||
            isFeatureSupported(capabilities, CodecCapabilities.FEATURE_TunneledPlayback)

        val maxWidth = videoCaps?.supportedWidths?.upper
        val maxHeight = resolveMaxHeightForWidth(videoCaps, maxWidth)

        return RawVideoDecoderInfo(
            name = codecInfo.name,
            canonicalName = canonical,
            mimeType = mimeType,
            isHardwareAccelerated = isHw,
            isSoftwareOnly = isSw,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            maxBitrateBps = videoCaps?.bitrateRange?.upper,
            bestTier = bestTier,
            profileLevels = profileLevels,
            supportsSecurePlayback = supportsSecure,
            supportsTunneledPlayback = supportsTunneled,
            supportsLowLatency = lowLatency,
            requiresSpecialPlayback = requiresSecure || requiresTunneled,
            maxInstances = runCatching { capabilities.maxSupportedInstances }.getOrNull(),
        )
    }

    private fun resolveMaxHeightForWidth(
        videoCaps: MediaCodecInfo.VideoCapabilities?,
        width: Int?,
    ): Int? {
        if (videoCaps == null) return null
        if (width != null) {
            runCatching { videoCaps.getSupportedHeightsFor(width).upper }.getOrNull()?.let { return it }
        }
        return videoCaps.supportedHeights?.upper
    }

    private fun isFeatureRequired(capabilities: CodecCapabilities, feature: String): Boolean =
        runCatching { capabilities.isFeatureRequired(feature) }.getOrDefault(false)

    private fun isFeatureSupported(capabilities: CodecCapabilities, feature: String): Boolean =
        runCatching { capabilities.isFeatureSupported(feature) }.getOrDefault(false)

    private fun resolveBestPerformanceTier(videoCaps: MediaCodecInfo.VideoCapabilities): VideoPerformanceTier? {
        val isSizeSupported: (Int, Int) -> Boolean = { width, height ->
            runCatching { videoCaps.isSizeSupported(width, height) }.getOrDefault(false)
        }
        val areSizeAndRateSupported: (Int, Int, Double) -> Boolean = { width, height, fps ->
            runCatching { videoCaps.areSizeAndRateSupported(width, height, fps) }.getOrDefault(false)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Api29PerformancePointHelper.bestTier(videoCaps, isSizeSupported, areSizeAndRateSupported)
        } else {
            VideoPlaybackSpecCollector.selectBestPerformanceTier(
                hasPerformancePoints = false,
                isSizeSupported = isSizeSupported,
                coversPerformancePoint = { false },
                areSizeAndRateSupported = areSizeAndRateSupported,
            )
        }
    }

    private fun readDrmProperty(drm: MediaDrm, key: String): String? =
        runCatching { drm.getPropertyString(key).trim().ifEmpty { null } }.getOrNull()

    private fun closeDrmSafely(drm: MediaDrm) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                drm.close()
            } else {
                @Suppress("DEPRECATION")
                drm.release()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object Api29PerformancePointHelper {
        fun bestTier(
            videoCaps: MediaCodecInfo.VideoCapabilities,
            isSizeSupported: (Int, Int) -> Boolean,
            areSizeAndRateSupported: (Int, Int, Double) -> Boolean,
        ): VideoPerformanceTier? {
            val points = runCatching { videoCaps.supportedPerformancePoints }.getOrNull().orEmpty()
            return VideoPlaybackSpecCollector.selectBestPerformanceTier(
                hasPerformancePoints = points.isNotEmpty(),
                isSizeSupported = isSizeSupported,
                coversPerformancePoint = { tier ->
                    val target = MediaCodecInfo.VideoCapabilities.PerformancePoint(tier.width, tier.height, tier.fps)
                    points.any { it.covers(target) }
                },
                areSizeAndRateSupported = areSizeAndRateSupported,
            )
        }
    }
}
