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
}

enum class GridUnitMode {
    DP,
    PX,
}

enum class VrrMotionMode(@param:StringRes val labelRes: Int) {
    CONTINUOUS(R.string.tool_vrr_mode_continuous),
    TOUCH_OR_IDLE(R.string.tool_vrr_mode_touch_idle),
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

private val DISPLAY_ID_PREFIX_REGEX = Regex("^display_\\d+_")

fun recommendedVisualToolForSpec(specId: String): VisualToolType? {
    val normalizedId = specId.replaceFirst(DISPLAY_ID_PREFIX_REGEX, "display_0_")
    return when (normalizedId) {
        in VRR_SPEC_IDS -> VisualToolType.REFRESH_RATE_TESTER
        in GRID_SPEC_IDS -> VisualToolType.GRID_CUTOUT_INSPECTOR
        in UNIFORMITY_SPEC_IDS -> VisualToolType.UNIFORMITY_TEST
        else -> null
    }
}
