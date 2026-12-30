package com.harrikirik.rescheck

import com.harrikirik.rescheck.util.ConversionDirection
import com.harrikirik.rescheck.util.DpPxConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DpPxConverterTest {

    @Test
    fun `dpToPx and pxToDp compute exact scaled values`() {
        assertEquals(126.0, DpPxConverter.dpToPx(48.0, 2.625f), 0.001)
        assertEquals(48.0, DpPxConverter.pxToDp(126.0, 2.625f), 0.001)
        assertEquals(0.0, DpPxConverter.dpToPx(48.0, 0f), 0.001)
        assertEquals(0.0, DpPxConverter.pxToDp(48.0, -1f), 0.001)
    }

    @Test
    fun `spToPx applies both density and fontScale`() {
        assertEquals(189.0, DpPxConverter.spToPx(48.0, 2.625f, 1.5f), 0.001)
        assertEquals(
            189.0,
            DpPxConverter.convert(48.0, ConversionDirection.SP_TO_PX, 2.625f, 1.5f),
            0.001,
        )
        assertEquals(126.0, DpPxConverter.spToPx(48.0, 2.625f, 0f), 0.001)
    }

    @Test
    fun `formatNumber trims trailing zeroes and keeps up to two decimals`() {
        assertEquals("144", DpPxConverter.formatNumber(144.0))
        assertEquals("144", DpPxConverter.formatNumber(144.001))
        assertEquals("18.29", DpPxConverter.formatNumber(18.2857))
        assertEquals("2.5", DpPxConverter.formatNumber(2.50))
        assertEquals("0", DpPxConverter.formatNumber(Double.NaN))
    }

    @Test
    fun `canonicalDensityQualifier maps intermediate DPIs to standard Android buckets`() {
        assertEquals("ldpi", DpPxConverter.canonicalDensityQualifier(120))
        assertEquals("mdpi", DpPxConverter.canonicalDensityQualifier(160))
        assertEquals("hdpi", DpPxConverter.canonicalDensityQualifier(240))
        assertEquals("xhdpi", DpPxConverter.canonicalDensityQualifier(320))
        assertEquals("xxhdpi", DpPxConverter.canonicalDensityQualifier(420))
        assertEquals("xxhdpi", DpPxConverter.canonicalDensityQualifier(480))
        assertEquals("xxxhdpi", DpPxConverter.canonicalDensityQualifier(560))
        assertEquals("xxxhdpi", DpPxConverter.canonicalDensityQualifier(640))
    }

    @Test
    fun `buildResourceQualifiers builds phone qualifiers with canonical density bucket`() {
        val chips = DpPxConverter.buildResourceQualifiers(
            smallestWidthDp = 411,
            windowWidthDp = 411,
            windowHeightDp = 914,
            densityDpi = 420,
        )
        assertEquals(
            listOf("sw411dp-xxhdpi", "values-sw411dp", "drawable-xxhdpi", "w411dp-h914dp"),
            chips.map { it.value },
        )
    }

    @Test
    fun `buildResourceQualifiers appends television suffix for Android TV`() {
        val chips = DpPxConverter.buildResourceQualifiers(
            smallestWidthDp = 540,
            windowWidthDp = 960,
            windowHeightDp = 540,
            densityDpi = 320,
            isTelevision = true,
        )
        assertEquals(
            listOf("sw540dp-xhdpi-television", "values-sw540dp", "drawable-xhdpi", "w960dp-h540dp"),
            chips.map { it.value },
        )
    }

    @Test
    fun `buildResourceQualifiers builds compact round watch qualifiers without window dimension chip`() {
        val chips = DpPxConverter.buildResourceQualifiers(
            smallestWidthDp = 227,
            windowWidthDp = 227,
            windowHeightDp = 227,
            densityDpi = 320,
            isWatch = true,
            isRoundScreen = true,
        )
        assertEquals(
            listOf("sw227dp-round-xhdpi-watch", "values-sw227dp", "drawable-xhdpi"),
            chips.map { it.value },
        )
    }

    @Test
    fun `spec support helpers match expected IDs and default direction`() {
        assertTrue(DpPxConverter.supportsDpPxConverter("screen_density"))
        assertTrue(DpPxConverter.supportsDpPxConverter("screen_scale_factor"))
        assertTrue(DpPxConverter.supportsDpPxConverter("screen_font_scale_factor"))
        assertFalse(DpPxConverter.supportsDpPxConverter("device_model"))

        assertEquals(
            ConversionDirection.SP_TO_PX,
            DpPxConverter.defaultDirectionForSpec("screen_font_scale_factor"),
        )
        assertEquals(
            ConversionDirection.DP_TO_PX,
            DpPxConverter.defaultDirectionForSpec("screen_density"),
        )

        assertTrue(DpPxConverter.supportsResourceQualifiers("screen_smallest_width_dp"))
        assertTrue(DpPxConverter.supportsResourceQualifiers("wear_size_tier"))
        assertFalse(DpPxConverter.supportsResourceQualifiers("device_model"))
    }
}
