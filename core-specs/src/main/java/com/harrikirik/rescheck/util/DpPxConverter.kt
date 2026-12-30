package com.harrikirik.rescheck.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ConversionDirection {
    DP_TO_PX,
    PX_TO_DP,
    SP_TO_PX,
}

data class ResourceQualifierChip(val value: String, val folderExample: String? = null)

/**
 * Pure Kotlin helpers for live DP / PX / SP conversions and Android resource directory qualifiers.
 */
object DpPxConverter {

    private const val DPI_LDPI_MAX = 120
    private const val DPI_MDPI_MAX = 160
    private const val DPI_HDPI_MAX = 240
    private const val DPI_XHDPI_MAX = 320
    private const val DPI_XXHDPI_MAX = 480
    private const val WHOLE_EPSILON = 0.005

    @Suppress("MagicNumber")
    val QUICK_PRESETS = listOf(16, 24, 48, 64, 360)

    @Suppress("MagicNumber")
    val TV_REFERENCE_DP = listOf(16, 24, 48)

    private val CONVERTER_SPEC_IDS = setOf(
        "screen_density",
        "screen_scale_factor",
        "screen_font_scale_factor",
    )

    private val QUALIFIER_SPEC_IDS = setOf(
        "screen_smallest_width_dp",
        "screen_density",
        "screen_logical_size_dp",
        "screen_window_size_dp",
        "screen_window_size_class",
        "screen_size",
        "wear_size_tier",
    )

    fun supportsDpPxConverter(specId: String): Boolean = specId in CONVERTER_SPEC_IDS

    fun supportsResourceQualifiers(specId: String): Boolean = specId in QUALIFIER_SPEC_IDS

    fun defaultDirectionForSpec(specId: String): ConversionDirection =
        if (specId == "screen_font_scale_factor") ConversionDirection.SP_TO_PX else ConversionDirection.DP_TO_PX

    fun dpToPx(dp: Double, density: Float): Double {
        if (density <= 0f) return 0.0
        return dp * density
    }

    fun pxToDp(px: Double, density: Float): Double {
        if (density <= 0f) return 0.0
        return px / density
    }

    fun spToPx(sp: Double, density: Float, fontScale: Float): Double {
        val safeFontScale = if (fontScale > 0f) fontScale else 1f
        if (density <= 0f) return 0.0
        return sp * density * safeFontScale
    }

    fun convert(
        input: Double,
        direction: ConversionDirection,
        density: Float,
        fontScale: Float = 1f,
    ): Double = when (direction) {
        ConversionDirection.DP_TO_PX -> dpToPx(input, density)
        ConversionDirection.PX_TO_DP -> pxToDp(input, density)
        ConversionDirection.SP_TO_PX -> spToPx(input, density, fontScale)
    }

    fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = value.roundToLong()
        if (abs(value - rounded) < WHOLE_EPSILON) {
            return rounded.toString()
        }
        return String.format(Locale.US, "%.2f", value)
            .trimEnd('0')
            .trimEnd('.')
    }

    /**
     * Maps any Android density DPI (including intermediate buckets like 420 dpi) to the standard
     * resource bucket qualifier Android loads resources from (`ldpi`..`xxxhdpi`).
     */
    fun canonicalDensityQualifier(densityDpi: Int): String = when {
        densityDpi <= DPI_LDPI_MAX -> "ldpi"
        densityDpi <= DPI_MDPI_MAX -> "mdpi"
        densityDpi <= DPI_HDPI_MAX -> "hdpi"
        densityDpi <= DPI_XHDPI_MAX -> "xhdpi"
        densityDpi <= DPI_XXHDPI_MAX -> "xxhdpi"
        else -> "xxxhdpi"
    }

    @Suppress("LongParameterList")
    fun buildResourceQualifiers(
        smallestWidthDp: Int,
        windowWidthDp: Int,
        windowHeightDp: Int,
        densityDpi: Int,
        isTelevision: Boolean = false,
        isWatch: Boolean = false,
        isRoundScreen: Boolean = false,
    ): List<ResourceQualifierChip> {
        val densityQual = canonicalDensityQualifier(densityDpi)
        val safeSw = smallestWidthDp.coerceAtLeast(0)
        val result = mutableListOf<ResourceQualifierChip>()

        val combinedParts = buildList {
            if (safeSw > 0) add("sw${safeSw}dp")
            if (isWatch && isRoundScreen) add("round")
            add(densityQual)
            if (isTelevision) add("television")
            if (isWatch) add("watch")
        }
        if (combinedParts.isNotEmpty()) {
            result.add(ResourceQualifierChip(value = combinedParts.joinToString("-")))
        }
        if (safeSw > 0) {
            result.add(ResourceQualifierChip(value = "values-sw${safeSw}dp"))
        }
        result.add(ResourceQualifierChip(value = "drawable-$densityQual"))
        if (!isWatch && windowWidthDp > 0 && windowHeightDp > 0) {
            result.add(ResourceQualifierChip(value = "w${windowWidthDp}dp-h${windowHeightDp}dp"))
        }
        return result
    }
}
