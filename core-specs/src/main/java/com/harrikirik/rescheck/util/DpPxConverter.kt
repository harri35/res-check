package com.harrikirik.rescheck.util

import android.util.DisplayMetrics
import android.util.TypedValue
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

    private const val WHOLE_EPSILON = 0.005
    private const val DECIMAL_RADIX = 10
    private const val MAX_DECIMAL_DIGIT = 9
    const val MAX_DECIMAL_INPUT_LEN = 8

    @Suppress("MagicNumber")
    private val STANDARD_DENSITY_BUCKETS = listOf(
        120 to "ldpi",
        160 to "mdpi",
        240 to "hdpi",
        320 to "xhdpi",
        480 to "xxhdpi",
        640 to "xxxhdpi",
    )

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

    /**
     * Platform-aware SP-to-PX conversion honoring Android 14+ nonlinear accessibility font scaling.
     */
    fun spToPx(sp: Double, displayMetrics: DisplayMetrics): Double {
        if (displayMetrics.density <= 0f) return 0.0
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            sp.toFloat(),
            displayMetrics,
        ).toDouble()
    }

    /**
     * Linear SP-to-PX formula used on API < 34 and pure-JVM contexts without a platform font-scale curve.
     */
    fun spToPxLinear(sp: Double, density: Float, fontScale: Float): Double {
        val safeFontScale = if (fontScale > 0f) fontScale else 1f
        if (density <= 0f) return 0.0
        return sp * density * safeFontScale
    }

    fun convert(
        input: Double,
        direction: ConversionDirection,
        density: Float,
        fontScale: Float = 1f,
        spToPxConverter: ((Double) -> Double)? = null,
    ): Double = when (direction) {
        ConversionDirection.DP_TO_PX -> dpToPx(input, density)
        ConversionDirection.PX_TO_DP -> pxToDp(input, density)
        ConversionDirection.SP_TO_PX -> spToPxConverter?.invoke(input)
            ?: spToPxLinear(input, density, fontScale)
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
     * Keeps decimal digits and at most one `.` or `,` separator, normalizing localized Unicode
     * decimal digits (e.g. Devanagari `१६`, Arabic-Indic `١٦`) to ASCII `0..9` so `toDoubleOrNull`
     * parses them reliably.
     */
    fun sanitizeDecimalInput(
        raw: String,
        maxLength: Int = MAX_DECIMAL_INPUT_LEN,
    ): String {
        val result = StringBuilder(maxLength)
        var hasSeparator = false
        for (ch in raw) {
            if (result.length >= maxLength) break
            val digit = Character.digit(ch, DECIMAL_RADIX)
            if (digit in 0..MAX_DECIMAL_DIGIT) {
                result.append(('0'.code + digit).toChar())
            } else if ((ch == '.' || ch == ',') && !hasSeparator) {
                hasSeparator = true
                result.append(ch)
            }
        }
        return result.toString()
    }

    /**
     * Selects the standard Android density bucket (`ldpi`..`xxxhdpi`) using AOSP's
     * `ResTable_config::isBetterThan` rule: between adjacent buckets `low < dpi < high`,
     * Android selects `low` when `((2 * low) - dpi) * high > dpi * dpi` and `high` otherwise.
     */
    fun canonicalDensityQualifier(densityDpi: Int): String {
        val first = STANDARD_DENSITY_BUCKETS.first()
        val last = STANDARD_DENSITY_BUCKETS.last()
        return when {
            densityDpi <= first.first -> first.second
            densityDpi >= last.first -> last.second
            else -> selectFromStandardBuckets(densityDpi)
        }
    }

    private fun selectFromStandardBuckets(densityDpi: Int): String {
        val (low, high) = STANDARD_DENSITY_BUCKETS.zipWithNext()
            .first { (l, h) -> densityDpi in l.first..h.first }
        val req = densityDpi.toLong()
        val preferLow = ((2L * low.first) - req) * high.first > req * req
        return when {
            densityDpi == low.first -> low.second
            densityDpi == high.first -> high.second
            preferLow -> low.second
            else -> high.second
        }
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
            if (isTelevision) add("television")
            if (isWatch) add("watch")
            add(densityQual)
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
