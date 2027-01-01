package com.harrikirik.rescheck.model

import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R

enum class VisualToolType(@param:StringRes val titleRes: Int, @param:StringRes val subtitleRes: Int, @param:StringRes val detailCtaRes: Int) {
    GRID_CUTOUT_INSPECTOR(
        titleRes = R.string.tool_grid_title,
        subtitleRes = R.string.tool_grid_subtitle,
        detailCtaRes = R.string.tool_grid_detail_cta,
    ),
    UNIFORMITY_TEST(
        titleRes = R.string.tool_uniformity_title,
        subtitleRes = R.string.tool_uniformity_subtitle,
        detailCtaRes = R.string.tool_uniformity_detail_cta,
    ),
    REFRESH_RATE_TESTER(
        titleRes = R.string.tool_vrr_title,
        subtitleRes = R.string.tool_vrr_subtitle,
        detailCtaRes = R.string.tool_vrr_detail_cta,
    ),
    SPEAKER_CHANNEL_TESTER(
        titleRes = R.string.tool_audio_title,
        subtitleRes = R.string.tool_audio_subtitle,
        detailCtaRes = R.string.tool_audio_detail_cta,
    ),
}

enum class GridUnitMode {
    DP,
    PX,
}

enum class VrrMotionMode(@param:StringRes val labelRes: Int) {
    CONTINUOUS(R.string.tool_vrr_mode_continuous),
    TOUCH_OR_IDLE(R.string.tool_vrr_mode_touch_idle),
}

enum class AudioChannelMode(@param:StringRes val labelRes: Int, val channelCount: Int) {
    STEREO(R.string.tool_audio_mode_stereo, channelCount = 2),
    SURROUND_5_1(R.string.tool_audio_mode_surround_51, channelCount = 6),
}

/**
 * Discrete channel targets for the Speaker & Channel Tester.
 *
 * 5.1 channel indices follow Android [android.media.AudioFormat.CHANNEL_OUT_5POINT1] order:
 * `0 = Front Left`, `1 = Front Right`, `2 = Center`, `3 = LFE (Subwoofer)`,
 * `4 = Surround Left`, `5 = Surround Right`.
 */
@Suppress("MagicNumber")
enum class AudioTestChannel(
    val mode: AudioChannelMode,
    val activeChannelIndices: IntArray,
    val frequencyHz: Double,
    @param:StringRes val shortLabelRes: Int,
    @param:StringRes val fullLabelRes: Int,
) {
    LEFT(
        mode = AudioChannelMode.STEREO,
        activeChannelIndices = intArrayOf(0),
        frequencyHz = 440.0,
        shortLabelRes = R.string.tool_audio_ch_left_short,
        fullLabelRes = R.string.tool_audio_ch_left,
    ),
    BOTH(
        mode = AudioChannelMode.STEREO,
        activeChannelIndices = intArrayOf(0, 1),
        frequencyHz = 440.0,
        shortLabelRes = R.string.tool_audio_ch_both_short,
        fullLabelRes = R.string.tool_audio_ch_both,
    ),
    RIGHT(
        mode = AudioChannelMode.STEREO,
        activeChannelIndices = intArrayOf(1),
        frequencyHz = 523.25,
        shortLabelRes = R.string.tool_audio_ch_right_short,
        fullLabelRes = R.string.tool_audio_ch_right,
    ),
    FRONT_LEFT(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(0),
        frequencyHz = 440.0,
        shortLabelRes = R.string.tool_audio_ch_fl_short,
        fullLabelRes = R.string.tool_audio_ch_fl,
    ),
    CENTER(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(2),
        frequencyHz = 493.88,
        shortLabelRes = R.string.tool_audio_ch_fc_short,
        fullLabelRes = R.string.tool_audio_ch_fc,
    ),
    FRONT_RIGHT(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(1),
        frequencyHz = 523.25,
        shortLabelRes = R.string.tool_audio_ch_fr_short,
        fullLabelRes = R.string.tool_audio_ch_fr,
    ),
    SURROUND_LEFT(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(4),
        frequencyHz = 392.0,
        shortLabelRes = R.string.tool_audio_ch_sl_short,
        fullLabelRes = R.string.tool_audio_ch_sl,
    ),
    LFE(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(3),
        frequencyHz = 65.0,
        shortLabelRes = R.string.tool_audio_ch_lfe_short,
        fullLabelRes = R.string.tool_audio_ch_lfe,
    ),
    SURROUND_RIGHT(
        mode = AudioChannelMode.SURROUND_5_1,
        activeChannelIndices = intArrayOf(5),
        frequencyHz = 587.33,
        shortLabelRes = R.string.tool_audio_ch_sr_short,
        fullLabelRes = R.string.tool_audio_ch_sr,
    ),
    ;

    val totalChannels: Int
        get() = mode.channelCount

    val isLowFrequency: Boolean
        get() = this == LFE

    companion object {
        val STEREO_SWEEP_ORDER: List<AudioTestChannel> = listOf(LEFT, RIGHT, BOTH)
        val SURROUND_5_1_SWEEP_ORDER: List<AudioTestChannel> = listOf(
            FRONT_LEFT,
            CENTER,
            FRONT_RIGHT,
            SURROUND_RIGHT,
            SURROUND_LEFT,
            LFE,
        )
    }
}

@Suppress("MagicNumber")
enum class UniformityPattern(val argb: Long, @param:StringRes val labelRes: Int, val isGradient: Boolean = false) {
    RED(0xFFFF0000L, R.string.tool_uniformity_red),
    GREEN(0xFF00FF00L, R.string.tool_uniformity_green),
    BLUE(0xFF0000FFL, R.string.tool_uniformity_blue),
    WHITE(0xFFFFFFFFL, R.string.tool_uniformity_white),
    BLACK(0xFF000000L, R.string.tool_uniformity_black),
    DARK_GRAY_5(0xFF0D0D0DL, R.string.tool_uniformity_dark_gray_5),
    NEUTRAL_GRAY_50(0xFF808080L, R.string.tool_uniformity_gray_50),
    GRADIENT_BANDING(0xFF000000L, R.string.tool_uniformity_gradient, isGradient = true),
    ;

    fun next(): UniformityPattern {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    fun previous(): UniformityPattern {
        val list = entries
        return list[(ordinal - 1 + list.size) % list.size]
    }
}

private val VRR_SPEC_IDS = setOf(
    "display_0_refresh_rate",
    "display_0_supported_modes",
)

private val GRID_SPEC_IDS = setOf(
    "display_0_resolution_px",
    "screen_window_size_dp",
    "screen_logical_size_dp",
    "screen_smallest_width_dp",
    "screen_density",
    "screen_window_size_class",
)

private val UNIFORMITY_SPEC_IDS = setOf(
    "display_0_hdr",
    "display_0_wide_color_gamut",
    "display_0_name",
)

private val AUDIO_SPEC_IDS = setOf(
    "audio_active_output",
    "audio_surround_formats",
    "audio_spatial",
    "audio_pipeline_latency",
)

private val DISPLAY_ID_PREFIX_REGEX = Regex("^display_\\d+_")

fun recommendedVisualToolForSpec(specId: String): VisualToolType? {
    val normalizedId = specId.replaceFirst(DISPLAY_ID_PREFIX_REGEX, "display_0_")
    return when (normalizedId) {
        in VRR_SPEC_IDS -> VisualToolType.REFRESH_RATE_TESTER
        in GRID_SPEC_IDS -> VisualToolType.GRID_CUTOUT_INSPECTOR
        in UNIFORMITY_SPEC_IDS -> VisualToolType.UNIFORMITY_TEST
        in AUDIO_SPEC_IDS -> VisualToolType.SPEAKER_CHANNEL_TESTER
        else -> null
    }
}
