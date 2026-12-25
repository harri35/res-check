package com.harrikirik.rescheck

import android.media.MediaCodecInfo.CodecProfileLevel
import com.harrikirik.rescheck.util.VideoCodecProfileFormatter
import com.harrikirik.rescheck.util.VideoCodecProfileFormatter.BitDepthTier
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.HdrPlaybackReadiness
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.RawVideoDecoderInfo
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector.VideoPerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class VideoPlaybackSpecCollectorTest {

    @Test
    fun isSoftwareCodecName_distinguishesPlatformSoftwareFromVendorHardware() {
        assertTrue(VideoPlaybackSpecCollector.isSoftwareCodecName("c2.android.av1.decoder"))
        assertTrue(VideoPlaybackSpecCollector.isSoftwareCodecName("OMX.google.h264.decoder"))
        assertTrue(VideoPlaybackSpecCollector.isSoftwareCodecName("OMX.ffmpeg.hevc.decoder"))
        assertTrue(VideoPlaybackSpecCollector.isSoftwareCodecName("OMX.SEC.hevc.sw.dec"))

        assertFalse(VideoPlaybackSpecCollector.isSoftwareCodecName("c2.qti.hevc.decoder"))
        assertFalse(VideoPlaybackSpecCollector.isSoftwareCodecName("c2.exynos.av1.decoder"))
        assertFalse(VideoPlaybackSpecCollector.isSoftwareCodecName("OMX.MTK.VIDEO.DECODER.AVC"))
    }

    @Test
    fun summarizeProfiles_mapsAvcHevcVp9Av1AndDolbyVisionAccurately() {
        val avc8Bit = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_AVC,
            listOf(
                CodecProfileLevel.AVCProfileBaseline to CodecProfileLevel.AVCLevel31,
                CodecProfileLevel.AVCProfileHigh to CodecProfileLevel.AVCLevel51,
            ),
        )
        assertEquals("High @ L5.1", avc8Bit.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_8, avc8Bit.bitDepthTier)
        assertFalse(avc8Bit.supportsHigh10Avc)
        assertTrue(avc8Bit.hdrFormats.isEmpty())

        val avc10Bit = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_AVC,
            listOf(CodecProfileLevel.AVCProfileHigh10 to CodecProfileLevel.AVCLevel5),
        )
        assertEquals("High 10 @ L5", avc10Bit.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_10, avc10Bit.bitDepthTier)
        assertTrue(avc10Bit.supportsHigh10Avc)

        val hevcHdr = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_HEVC,
            listOf(
                CodecProfileLevel.HEVCProfileMain to CodecProfileLevel.HEVCMainTierLevel5,
                CodecProfileLevel.HEVCProfileMain10HDR10 to CodecProfileLevel.HEVCMainTierLevel51,
                CodecProfileLevel.HEVCProfileMain10HDR10Plus to CodecProfileLevel.HEVCHighTierLevel51,
            ),
        )
        assertEquals("Main 10 HDR10+ @ L5.1 High", hevcHdr.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_10_HDR, hevcHdr.bitDepthTier)
        assertEquals(listOf("HDR10", "HDR10+"), hevcHdr.hdrFormats)

        val av1Hdr = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_AV1,
            listOf(
                CodecProfileLevel.AV1ProfileMain8 to CodecProfileLevel.AV1Level41,
                CodecProfileLevel.AV1ProfileMain10HDR10 to CodecProfileLevel.AV1Level51,
            ),
        )
        assertEquals("Main 10 HDR10 @ L5.1", av1Hdr.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_10_HDR, av1Hdr.bitDepthTier)
        assertEquals(listOf("HDR10"), av1Hdr.hdrFormats)

        val vp912Bit = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_VP9,
            listOf(CodecProfileLevel.VP9Profile3HDR to CodecProfileLevel.VP9Level51),
        )
        assertEquals("Profile 3 HDR @ L5.1", vp912Bit.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_12_HDR, vp912Bit.bitDepthTier)

        val dv = VideoCodecProfileFormatter.summarizeProfiles(
            VideoCodecProfileFormatter.MIME_DOLBY_VISION,
            listOf(CodecProfileLevel.DolbyVisionProfileDvheSt to CodecProfileLevel.DolbyVisionLevelUhd60),
        )
        assertEquals("Profile 8 @ UHD60", dv.highestProfileLevel)
        assertEquals(BitDepthTier.BIT_10_HDR, dv.bitDepthTier)
        assertEquals(listOf("Dolby Vision"), dv.hdrFormats)
    }

    @Test
    fun formatBitrate_formatsAcrossKbpsMbpsAndGbps() {
        assertNull(VideoCodecProfileFormatter.formatBitrate(null))
        assertNull(VideoCodecProfileFormatter.formatBitrate(0))
        assertEquals("512 kbps", VideoCodecProfileFormatter.formatBitrate(512_000))
        assertEquals("4.5 Mbps", VideoCodecProfileFormatter.formatBitrate(4_500_000))
        assertEquals("120 Mbps", VideoCodecProfileFormatter.formatBitrate(120_000_000))
        assertEquals("1.2 Gbps", VideoCodecProfileFormatter.formatBitrate(1_200_000_000))
    }

    @Test
    fun aggregateAllCodecs_skipsAliasesPrefersHardwareAndMergesFlags() {
        val rawDecoders = listOf(
            decoder(
                name = "c2.qti.hevc.decoder",
                mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                isHw = true,
                bestTier = VideoPerformanceTier.UHD_4K_60,
                maxBitrateBps = 120_000_000,
                profiles = listOf(CodecProfileLevel.HEVCProfileMain10HDR10 to CodecProfileLevel.HEVCMainTierLevel51),
                tunneled = true,
                maxInstances = 16,
            ),
            decoder(
                name = "c2.qti.hevc.decoder.secure",
                mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                isHw = true,
                bestTier = VideoPerformanceTier.UHD_4K_30,
                secure = true,
                lowLatency = true,
            ),
            decoder(
                name = "OMX.qcom.video.decoder.hevc",
                canonicalName = "c2.qti.hevc.decoder",
                mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                isHw = true,
                isAlias = true,
                bestTier = VideoPerformanceTier.UHD_8K_60,
            ),
            decoder(
                name = "c2.android.hevc.decoder",
                mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                isHw = false,
                bestTier = VideoPerformanceTier.FHD_1080P_30,
            ),
            decoder(
                name = "c2.android.av1.decoder",
                mimeType = VideoCodecProfileFormatter.MIME_AV1,
                isHw = false,
                maxWidth = 1920,
                maxHeight = 1080,
                profiles = listOf(CodecProfileLevel.AV1ProfileMain10 to CodecProfileLevel.AV1Level41),
            ),
        )

        val aggregated = VideoPlaybackSpecCollector.aggregateAllCodecs(rawDecoders).associateBy { it.specId }
        val hevc = aggregated.getValue("video_codec_hevc")
        assertTrue(hevc.isSupported && hevc.isHardwareAccelerated && hevc.hasSoftwareFallback)
        assertEquals(VideoPerformanceTier.UHD_4K_60, hevc.bestTier)
        assertTrue(hevc.supportsSecurePlayback && hevc.supportsTunneledPlayback && hevc.supportsLowLatency)
        assertEquals(16, hevc.maxInstances)
        assertEquals(listOf("c2.qti.hevc.decoder", "c2.qti.hevc.decoder.secure"), hevc.decoderNames)

        val av1 = aggregated.getValue("video_codec_av1")
        assertTrue(av1.isSupported && !av1.isHardwareAccelerated && !av1.hasSoftwareFallback)
        assertNull(av1.bestTier)
        assertEquals("1920x1080", av1.maxResolutionFpsLabel)

        val dv = aggregated.getValue("video_codec_dolby_vision")
        assertFalse(dv.isSupported || dv.isHardwareAccelerated)
    }

    @Test
    fun evaluateEncodeTargetAndHdrReadiness_coverFlagshipAndSoftwareOnlyCases() {
        val flagshipAggregated = VideoPlaybackSpecCollector.aggregateAllCodecs(
            listOf(
                decoder(
                    name = "c2.vendor.av1",
                    mimeType = VideoCodecProfileFormatter.MIME_AV1,
                    isHw = true,
                    bestTier = VideoPerformanceTier.UHD_4K_60,
                    profiles = listOf(CodecProfileLevel.AV1ProfileMain10HDR10 to CodecProfileLevel.AV1Level51),
                ),
                decoder(
                    name = "c2.vendor.hevc",
                    mimeType = VideoCodecProfileFormatter.MIME_HEVC,
                    isHw = true,
                    bestTier = VideoPerformanceTier.UHD_4K_60,
                    profiles = listOf(CodecProfileLevel.HEVCProfileMain10HDR10 to CodecProfileLevel.HEVCMainTierLevel51),
                ),
                decoder(
                    name = "c2.vendor.avc",
                    mimeType = VideoCodecProfileFormatter.MIME_AVC,
                    isHw = true,
                    bestTier = VideoPerformanceTier.UHD_4K_30,
                    profiles = listOf(CodecProfileLevel.AVCProfileHigh to CodecProfileLevel.AVCLevel51),
                ),
            ),
        )

        val encodePlan = VideoPlaybackSpecCollector.evaluateEncodeTarget(flagshipAggregated)
        assertEquals(listOf("AV1", "HEVC 10-bit", "H.264"), encodePlan.topCodecLabels)
        assertEquals(VideoPerformanceTier.UHD_4K_60, encodePlan.bestTier)

        val endToEndHdr = VideoPlaybackSpecCollector.evaluateHdrReadiness(flagshipAggregated, listOf("HDR10", "HLG"))
        assertEquals(HdrPlaybackReadiness.END_TO_END, endToEndHdr.readiness)
        assertEquals(listOf("HEVC", "AV1"), endToEndHdr.hwHdrCodecNames)

        assertEquals(
            HdrPlaybackReadiness.DECODE_ONLY_SDR_DISPLAY,
            VideoPlaybackSpecCollector.evaluateHdrReadiness(flagshipAggregated, emptyList()).readiness,
        )

        val swOnlyAggregated = VideoPlaybackSpecCollector.aggregateAllCodecs(
            listOf(decoder("c2.android.avc.decoder", VideoCodecProfileFormatter.MIME_AVC, isHw = false)),
        )
        assertTrue(VideoPlaybackSpecCollector.evaluateEncodeTarget(swOnlyAggregated).topCodecLabels.isEmpty())
        assertEquals(
            HdrPlaybackReadiness.DISPLAY_ONLY_NO_HW_DECODER,
            VideoPlaybackSpecCollector.evaluateHdrReadiness(swOnlyAggregated, listOf("HDR10")).readiness,
        )
        assertEquals(
            HdrPlaybackReadiness.SDR_ONLY,
            VideoPlaybackSpecCollector.evaluateHdrReadiness(swOnlyAggregated, emptyList()).readiness,
        )
    }

    @Suppress("LongParameterList")
    private fun decoder(
        name: String,
        mimeType: String,
        isHw: Boolean,
        canonicalName: String = name,
        isAlias: Boolean = false,
        maxWidth: Int? = null,
        maxHeight: Int? = null,
        maxBitrateBps: Int? = null,
        bestTier: VideoPerformanceTier? = null,
        profiles: List<Pair<Int, Int>> = emptyList(),
        secure: Boolean = false,
        tunneled: Boolean = false,
        lowLatency: Boolean = false,
        maxInstances: Int? = null,
    ) = RawVideoDecoderInfo(
        name = name,
        canonicalName = canonicalName,
        mimeType = mimeType,
        isHardwareAccelerated = isHw,
        isSoftwareOnly = !isHw,
        isAlias = isAlias,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        maxBitrateBps = maxBitrateBps,
        bestTier = bestTier,
        profileLevels = profiles,
        supportsSecurePlayback = secure,
        supportsTunneledPlayback = tunneled,
        supportsLowLatency = lowLatency,
        maxInstances = maxInstances,
    )

    @Test
    fun cleanHdcpLabel_normalizesValidAndIgnoresDisconnectedValues() {
        assertEquals("HDCP 2.3", VideoPlaybackSpecCollector.cleanHdcpLabel("HDCP-2.3"))
        assertNull(VideoPlaybackSpecCollector.cleanHdcpLabel("Disconnected"))
        assertNull(VideoPlaybackSpecCollector.cleanHdcpLabel("None"))
        assertNull(VideoPlaybackSpecCollector.cleanHdcpLabel("  "))
        assertNull(VideoPlaybackSpecCollector.cleanHdcpLabel(null))
    }
}
