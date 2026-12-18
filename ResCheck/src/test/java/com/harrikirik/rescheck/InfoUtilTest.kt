package com.harrikirik.rescheck

import android.util.DisplayMetrics
import com.harrikirik.rescheck.util.InfoUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@Suppress("MagicNumber")
class InfoUtilTest {

    @Test
    fun getDensityBucketName_mapsStandardAndIntermediateBuckets() {
        assertEquals("LDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_LOW))
        assertEquals("MDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_MEDIUM))
        assertEquals("TVDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_TV))
        assertEquals("HDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_HIGH))
        assertEquals("XHDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_XHIGH))
        assertEquals("420DPI", InfoUtil.getDensityBucketName(420))
        assertEquals("XXHDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_XXHIGH))
        assertEquals("XXXHDPI", InfoUtil.getDensityBucketName(DisplayMetrics.DENSITY_XXXHIGH))
    }

    @Test
    fun getAndroidVersionLabel_includesRecentApiLevels() {
        assertEquals("ANDROID 15", InfoUtil.getAndroidVersionLabel(35))
        assertEquals("ANDROID 16", InfoUtil.getAndroidVersionLabel(36))
        assertEquals("ANDROID 17", InfoUtil.getAndroidVersionLabel(37))
        assertNull(InfoUtil.getAndroidVersionLabel(9999))
    }

    @Test
    fun formatUptime_formatsSubDayAndMultiDayDurations() {
        assertEquals("0h 0m", InfoUtil.formatUptime(0L))
        assertEquals("3h 15m", InfoUtil.formatUptime(((3L * 60L) + 15L) * 60_000L))
        assertEquals("2d 4h 5m", InfoUtil.formatUptime((((2L * 24L) + 4L) * 60L + 5L) * 60_000L))
    }

    @Test
    fun widthSizeClassIndex_followsMaterial3Breakpoints() {
        assertEquals(0, InfoUtil.widthSizeClassIndex(411))
        assertEquals(1, InfoUtil.widthSizeClassIndex(600))
        assertEquals(2, InfoUtil.widthSizeClassIndex(840))
        assertEquals(3, InfoUtil.widthSizeClassIndex(1200))
        assertEquals(4, InfoUtil.widthSizeClassIndex(1600))
    }
}
