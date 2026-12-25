package com.harrikirik.rescheck.util

import android.annotation.SuppressLint
import android.media.MediaCodecInfo.CodecProfileLevel
import java.util.Locale

/**
 * Pure-Kotlin helpers mapping [CodecProfileLevel] constants, bitrates, and codec MIME types
 * into concise, human-readable profile, level, bit-depth, and HDR labels.
 */
@SuppressLint("InlinedApi")
object VideoCodecProfileFormatter {

    const val MIME_AVC = "video/avc"
    const val MIME_HEVC = "video/hevc"
    const val MIME_VP9 = "video/x-vnd.on2.vp9"
    const val MIME_AV1 = "video/av01"
    const val MIME_DOLBY_VISION = "video/dolby-vision"
    const val MIME_MPEG2 = "video/mpeg2"

    private const val BITS_PER_KBPS = 1_000.0
    private const val BITS_PER_MBPS = 1_000_000.0
    private const val BITS_PER_GBPS = 1_000_000_000.0
    private const val HIGH_MBPS_THRESHOLD = 10.0

    enum class BitDepthTier {
        UNKNOWN,
        BIT_8,
        BIT_10,
        BIT_10_12,
        BIT_10_HDR,
        BIT_10_12_HDR,
        ;

        val rank: Int
            get() = ordinal
    }

    data class ProfileSummary(
        val highestProfileLevel: String?,
        val bitDepthTier: BitDepthTier,
        val hdrFormats: List<String>,
        val supportsHigh10Avc: Boolean = false,
    )

    private data class RankedLabel(val rank: Int, val label: String)

    private fun rankedMap(vararg entries: Pair<Int, String>): Map<Int, RankedLabel> =
        entries.mapIndexed { index, (key, label) -> key to RankedLabel(index + 1, label) }.toMap()

    private val AVC_PROFILES = rankedMap(
        CodecProfileLevel.AVCProfileBaseline to "Baseline",
        CodecProfileLevel.AVCProfileConstrainedBaseline to "Constrained Baseline",
        CodecProfileLevel.AVCProfileMain to "Main",
        CodecProfileLevel.AVCProfileExtended to "Extended",
        CodecProfileLevel.AVCProfileHigh to "High",
        CodecProfileLevel.AVCProfileConstrainedHigh to "Constrained High",
        CodecProfileLevel.AVCProfileHigh10 to "High 10",
        CodecProfileLevel.AVCProfileHigh422 to "High 4:2:2",
        CodecProfileLevel.AVCProfileHigh444 to "High 4:4:4",
    )

    private val AVC_LEVELS = rankedMap(
        CodecProfileLevel.AVCLevel1 to "L1",
        CodecProfileLevel.AVCLevel1b to "L1b",
        CodecProfileLevel.AVCLevel11 to "L1.1",
        CodecProfileLevel.AVCLevel12 to "L1.2",
        CodecProfileLevel.AVCLevel13 to "L1.3",
        CodecProfileLevel.AVCLevel2 to "L2",
        CodecProfileLevel.AVCLevel21 to "L2.1",
        CodecProfileLevel.AVCLevel22 to "L2.2",
        CodecProfileLevel.AVCLevel3 to "L3",
        CodecProfileLevel.AVCLevel31 to "L3.1",
        CodecProfileLevel.AVCLevel32 to "L3.2",
        CodecProfileLevel.AVCLevel4 to "L4",
        CodecProfileLevel.AVCLevel41 to "L4.1",
        CodecProfileLevel.AVCLevel42 to "L4.2",
        CodecProfileLevel.AVCLevel5 to "L5",
        CodecProfileLevel.AVCLevel51 to "L5.1",
        CodecProfileLevel.AVCLevel52 to "L5.2",
        CodecProfileLevel.AVCLevel6 to "L6",
        CodecProfileLevel.AVCLevel61 to "L6.1",
        CodecProfileLevel.AVCLevel62 to "L6.2",
    )

    private val HEVC_PROFILES = rankedMap(
        CodecProfileLevel.HEVCProfileMainStill to "Main Still",
        CodecProfileLevel.HEVCProfileMain to "Main",
        CodecProfileLevel.HEVCProfileMain10 to "Main 10",
        CodecProfileLevel.HEVCProfileMain10HDR10 to "Main 10 HDR10",
        CodecProfileLevel.HEVCProfileMain10HDR10Plus to "Main 10 HDR10+",
        CodecProfileLevel.HEVCProfileMain444 to "Main 4:4:4",
    )

    private val HEVC_LEVELS = rankedMap(
        CodecProfileLevel.HEVCMainTierLevel1 to "L1",
        CodecProfileLevel.HEVCHighTierLevel1 to "L1 High",
        CodecProfileLevel.HEVCMainTierLevel2 to "L2",
        CodecProfileLevel.HEVCHighTierLevel2 to "L2 High",
        CodecProfileLevel.HEVCMainTierLevel21 to "L2.1",
        CodecProfileLevel.HEVCHighTierLevel21 to "L2.1 High",
        CodecProfileLevel.HEVCMainTierLevel3 to "L3",
        CodecProfileLevel.HEVCHighTierLevel3 to "L3 High",
        CodecProfileLevel.HEVCMainTierLevel31 to "L3.1",
        CodecProfileLevel.HEVCHighTierLevel31 to "L3.1 High",
        CodecProfileLevel.HEVCMainTierLevel4 to "L4",
        CodecProfileLevel.HEVCHighTierLevel4 to "L4 High",
        CodecProfileLevel.HEVCMainTierLevel41 to "L4.1",
        CodecProfileLevel.HEVCHighTierLevel41 to "L4.1 High",
        CodecProfileLevel.HEVCMainTierLevel5 to "L5",
        CodecProfileLevel.HEVCHighTierLevel5 to "L5 High",
        CodecProfileLevel.HEVCMainTierLevel51 to "L5.1",
        CodecProfileLevel.HEVCHighTierLevel51 to "L5.1 High",
        CodecProfileLevel.HEVCMainTierLevel52 to "L5.2",
        CodecProfileLevel.HEVCHighTierLevel52 to "L5.2 High",
        CodecProfileLevel.HEVCMainTierLevel6 to "L6",
        CodecProfileLevel.HEVCHighTierLevel6 to "L6 High",
        CodecProfileLevel.HEVCMainTierLevel61 to "L6.1",
        CodecProfileLevel.HEVCHighTierLevel61 to "L6.1 High",
        CodecProfileLevel.HEVCMainTierLevel62 to "L6.2",
        CodecProfileLevel.HEVCHighTierLevel62 to "L6.2 High",
    )

    private val VP9_PROFILES = rankedMap(
        CodecProfileLevel.VP9Profile0 to "Profile 0",
        CodecProfileLevel.VP9Profile1 to "Profile 1",
        CodecProfileLevel.VP9Profile2 to "Profile 2",
        CodecProfileLevel.VP9Profile2HDR to "Profile 2 HDR",
        CodecProfileLevel.VP9Profile2HDR10Plus to "Profile 2 HDR10+",
        CodecProfileLevel.VP9Profile3 to "Profile 3",
        CodecProfileLevel.VP9Profile3HDR to "Profile 3 HDR",
        CodecProfileLevel.VP9Profile3HDR10Plus to "Profile 3 HDR10+",
    )

    private val VP9_LEVELS = rankedMap(
        CodecProfileLevel.VP9Level1 to "L1",
        CodecProfileLevel.VP9Level11 to "L1.1",
        CodecProfileLevel.VP9Level2 to "L2",
        CodecProfileLevel.VP9Level21 to "L2.1",
        CodecProfileLevel.VP9Level3 to "L3",
        CodecProfileLevel.VP9Level31 to "L3.1",
        CodecProfileLevel.VP9Level4 to "L4",
        CodecProfileLevel.VP9Level41 to "L4.1",
        CodecProfileLevel.VP9Level5 to "L5",
        CodecProfileLevel.VP9Level51 to "L5.1",
        CodecProfileLevel.VP9Level52 to "L5.2",
        CodecProfileLevel.VP9Level6 to "L6",
        CodecProfileLevel.VP9Level61 to "L6.1",
        CodecProfileLevel.VP9Level62 to "L6.2",
    )

    private val AV1_PROFILES = rankedMap(
        CodecProfileLevel.AV1ProfileMain8 to "Main 8",
        CodecProfileLevel.AV1ProfileMain10 to "Main 10",
        CodecProfileLevel.AV1ProfileMain10HDR10 to "Main 10 HDR10",
        CodecProfileLevel.AV1ProfileMain10HDR10Plus to "Main 10 HDR10+",
    )

    private val AV1_LEVELS = rankedMap(
        CodecProfileLevel.AV1Level2 to "L2.0",
        CodecProfileLevel.AV1Level21 to "L2.1",
        CodecProfileLevel.AV1Level22 to "L2.2",
        CodecProfileLevel.AV1Level23 to "L2.3",
        CodecProfileLevel.AV1Level3 to "L3.0",
        CodecProfileLevel.AV1Level31 to "L3.1",
        CodecProfileLevel.AV1Level32 to "L3.2",
        CodecProfileLevel.AV1Level33 to "L3.3",
        CodecProfileLevel.AV1Level4 to "L4.0",
        CodecProfileLevel.AV1Level41 to "L4.1",
        CodecProfileLevel.AV1Level42 to "L4.2",
        CodecProfileLevel.AV1Level43 to "L4.3",
        CodecProfileLevel.AV1Level5 to "L5.0",
        CodecProfileLevel.AV1Level51 to "L5.1",
        CodecProfileLevel.AV1Level52 to "L5.2",
        CodecProfileLevel.AV1Level53 to "L5.3",
        CodecProfileLevel.AV1Level6 to "L6.0",
        CodecProfileLevel.AV1Level61 to "L6.1",
        CodecProfileLevel.AV1Level62 to "L6.2",
        CodecProfileLevel.AV1Level63 to "L6.3",
        CodecProfileLevel.AV1Level7 to "L7.0",
        CodecProfileLevel.AV1Level71 to "L7.1",
        CodecProfileLevel.AV1Level72 to "L7.2",
        CodecProfileLevel.AV1Level73 to "L7.3",
    )

    private val DOLBY_VISION_PROFILES = rankedMap(
        CodecProfileLevel.DolbyVisionProfileDvavPer to "Profile 0",
        CodecProfileLevel.DolbyVisionProfileDvavPen to "Profile 1",
        CodecProfileLevel.DolbyVisionProfileDvheDer to "Profile 2",
        CodecProfileLevel.DolbyVisionProfileDvheDen to "Profile 3",
        CodecProfileLevel.DolbyVisionProfileDvheDtr to "Profile 4",
        CodecProfileLevel.DolbyVisionProfileDvheStn to "Profile 5",
        CodecProfileLevel.DolbyVisionProfileDvheDth to "Profile 6",
        CodecProfileLevel.DolbyVisionProfileDvheDtb to "Profile 7",
        CodecProfileLevel.DolbyVisionProfileDvheSt to "Profile 8",
        CodecProfileLevel.DolbyVisionProfileDvavSe to "Profile 9",
        CodecProfileLevel.DolbyVisionProfileDvav110 to "Profile 10 (AV1)",
    )

    private val DOLBY_VISION_LEVELS = rankedMap(
        CodecProfileLevel.DolbyVisionLevelHd24 to "HD24",
        CodecProfileLevel.DolbyVisionLevelHd30 to "HD30",
        CodecProfileLevel.DolbyVisionLevelFhd24 to "FHD24",
        CodecProfileLevel.DolbyVisionLevelFhd30 to "FHD30",
        CodecProfileLevel.DolbyVisionLevelFhd60 to "FHD60",
        CodecProfileLevel.DolbyVisionLevelUhd24 to "UHD24",
        CodecProfileLevel.DolbyVisionLevelUhd30 to "UHD30",
        CodecProfileLevel.DolbyVisionLevelUhd48 to "UHD48",
        CodecProfileLevel.DolbyVisionLevelUhd60 to "UHD60",
        CodecProfileLevel.DolbyVisionLevelUhd120 to "UHD120",
        CodecProfileLevel.DolbyVisionLevel8k30 to "8K30",
        CodecProfileLevel.DolbyVisionLevel8k60 to "8K60",
    )

    private val MPEG2_PROFILES = rankedMap(
        CodecProfileLevel.MPEG2ProfileSimple to "Simple",
        CodecProfileLevel.MPEG2ProfileMain to "Main",
        CodecProfileLevel.MPEG2Profile422 to "4:2:2",
        CodecProfileLevel.MPEG2ProfileSNR to "SNR",
        CodecProfileLevel.MPEG2ProfileSpatial to "Spatial",
        CodecProfileLevel.MPEG2ProfileHigh to "High",
    )

    private val MPEG2_LEVELS = rankedMap(
        CodecProfileLevel.MPEG2LevelLL to "Low",
        CodecProfileLevel.MPEG2LevelML to "Main",
        CodecProfileLevel.MPEG2LevelH14 to "High 1440",
        CodecProfileLevel.MPEG2LevelHL to "High",
        CodecProfileLevel.MPEG2LevelHP to "HighP",
    )

    private val PROFILE_TABLES = mapOf(
        MIME_AVC to (AVC_PROFILES to AVC_LEVELS),
        MIME_HEVC to (HEVC_PROFILES to HEVC_LEVELS),
        MIME_VP9 to (VP9_PROFILES to VP9_LEVELS),
        MIME_AV1 to (AV1_PROFILES to AV1_LEVELS),
        MIME_DOLBY_VISION to (DOLBY_VISION_PROFILES to DOLBY_VISION_LEVELS),
        MIME_MPEG2 to (MPEG2_PROFILES to MPEG2_LEVELS),
    )

    fun summarizeProfiles(mimeType: String, profileLevels: List<Pair<Int, Int>>): ProfileSummary {
        if (profileLevels.isEmpty()) {
            return ProfileSummary(
                highestProfileLevel = null,
                bitDepthTier = if (mimeType == MIME_DOLBY_VISION) BitDepthTier.BIT_10_HDR else BitDepthTier.UNKNOWN,
                hdrFormats = if (mimeType == MIME_DOLBY_VISION) listOf("Dolby Vision") else emptyList(),
            )
        }
        val (profileMap, levelMap) = PROFILE_TABLES[mimeType] ?: (emptyMap<Int, RankedLabel>() to emptyMap())
        val highestProfile = profileLevels.mapNotNull { profileMap[it.first] }.maxByOrNull { it.rank }
        val levelCandidates = if (highestProfile != null) {
            profileLevels.filter { profileMap[it.first] == highestProfile }
        } else {
            profileLevels
        }
        val highestLevel = levelCandidates.mapNotNull { levelMap[it.second] }.maxByOrNull { it.rank }
        val combinedLabel = when {
            highestProfile != null && highestLevel != null -> "${highestProfile.label} @ ${highestLevel.label}"
            highestProfile != null -> highestProfile.label
            highestLevel != null -> highestLevel.label
            else -> null
        }

        val profiles = profileLevels.map { it.first }.toSet()
        val hdrFormats = detectHdrFormats(mimeType, profiles)
        val bitDepth = detectBitDepthTier(mimeType, profiles, hdrFormats)
        val supportsHigh10 = mimeType == MIME_AVC && CodecProfileLevel.AVCProfileHigh10 in profiles
        return ProfileSummary(
            highestProfileLevel = combinedLabel,
            bitDepthTier = bitDepth,
            hdrFormats = hdrFormats,
            supportsHigh10Avc = supportsHigh10,
        )
    }

    fun formatBitrate(bps: Int?): String? {
        if (bps == null || bps <= 0) return null
        val value = bps.toDouble()
        return when {
            value >= BITS_PER_GBPS -> String.format(Locale.ROOT, "%.1f Gbps", value / BITS_PER_GBPS)
            value >= BITS_PER_MBPS * HIGH_MBPS_THRESHOLD -> String.format(Locale.ROOT, "%.0f Mbps", value / BITS_PER_MBPS)
            value >= BITS_PER_MBPS -> String.format(Locale.ROOT, "%.1f Mbps", value / BITS_PER_MBPS)
            else -> String.format(Locale.ROOT, "%.0f kbps", value / BITS_PER_KBPS)
        }
    }

    private fun detectHdrFormats(mimeType: String, profiles: Set<Int>): List<String> = when (mimeType) {
        MIME_HEVC -> buildList {
            if (CodecProfileLevel.HEVCProfileMain10HDR10 in profiles) add("HDR10")
            if (CodecProfileLevel.HEVCProfileMain10HDR10Plus in profiles) add("HDR10+")
        }
        MIME_VP9 -> buildList {
            val hasHdr = CodecProfileLevel.VP9Profile2HDR in profiles || CodecProfileLevel.VP9Profile3HDR in profiles
            val hasHdr10Plus = CodecProfileLevel.VP9Profile2HDR10Plus in profiles ||
                CodecProfileLevel.VP9Profile3HDR10Plus in profiles
            if (hasHdr) {
                add("HDR10")
                add("HLG")
            }
            if (hasHdr10Plus) add("HDR10+")
        }
        MIME_AV1 -> buildList {
            if (CodecProfileLevel.AV1ProfileMain10HDR10 in profiles) add("HDR10")
            if (CodecProfileLevel.AV1ProfileMain10HDR10Plus in profiles) add("HDR10+")
        }
        MIME_DOLBY_VISION -> listOf("Dolby Vision")
        else -> emptyList()
    }

    private fun detectBitDepthTier(
        mimeType: String,
        profiles: Set<Int>,
        hdrFormats: List<String>,
    ): BitDepthTier = when (mimeType) {
        MIME_AVC -> detectAvcBitDepth(profiles)
        MIME_HEVC -> detectHevcBitDepth(profiles, hdrFormats)
        MIME_VP9 -> detectVp9BitDepth(profiles, hdrFormats)
        MIME_AV1 -> detectAv1BitDepth(profiles, hdrFormats)
        MIME_DOLBY_VISION -> BitDepthTier.BIT_10_HDR
        MIME_MPEG2 -> if (profiles.isNotEmpty()) BitDepthTier.BIT_8 else BitDepthTier.UNKNOWN
        else -> BitDepthTier.UNKNOWN
    }

    private fun detectAvcBitDepth(profiles: Set<Int>): BitDepthTier = when {
        CodecProfileLevel.AVCProfileHigh10 in profiles -> BitDepthTier.BIT_10
        profiles.isNotEmpty() -> BitDepthTier.BIT_8
        else -> BitDepthTier.UNKNOWN
    }

    private fun detectHevcBitDepth(profiles: Set<Int>, hdrFormats: List<String>): BitDepthTier = when {
        hdrFormats.isNotEmpty() -> BitDepthTier.BIT_10_HDR
        CodecProfileLevel.HEVCProfileMain10 in profiles -> BitDepthTier.BIT_10
        CodecProfileLevel.HEVCProfileMain in profiles ||
            CodecProfileLevel.HEVCProfileMainStill in profiles ||
            CodecProfileLevel.HEVCProfileMain444 in profiles -> BitDepthTier.BIT_8
        else -> BitDepthTier.UNKNOWN
    }

    private fun detectAv1BitDepth(profiles: Set<Int>, hdrFormats: List<String>): BitDepthTier = when {
        hdrFormats.isNotEmpty() -> BitDepthTier.BIT_10_HDR
        CodecProfileLevel.AV1ProfileMain10 in profiles -> BitDepthTier.BIT_10
        CodecProfileLevel.AV1ProfileMain8 in profiles -> BitDepthTier.BIT_8
        else -> BitDepthTier.UNKNOWN
    }

    private fun detectVp9BitDepth(profiles: Set<Int>, hdrFormats: List<String>): BitDepthTier = when {
        hdrFormats.isNotEmpty() -> BitDepthTier.BIT_10_12_HDR
        CodecProfileLevel.VP9Profile2 in profiles || CodecProfileLevel.VP9Profile3 in profiles -> BitDepthTier.BIT_10_12
        CodecProfileLevel.VP9Profile0 in profiles || CodecProfileLevel.VP9Profile1 in profiles -> BitDepthTier.BIT_8
        else -> BitDepthTier.UNKNOWN
    }
}
