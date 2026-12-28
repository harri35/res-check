package com.harrikirik.rescheck

import android.util.DisplayMetrics
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.MemoryPageSizeSpecCollector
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

    @Test
    fun formatBytesGb_formatsGigabytesMegabytesAndZero() {
        assertEquals("0 MB", InfoUtil.formatBytesGb(0L))
        assertEquals("0 MB", InfoUtil.formatBytesGb(-1024L))
        assertEquals("512 MB", InfoUtil.formatBytesGb(512L * 1024L * 1024L))
        assertEquals("1.0 GB", InfoUtil.formatBytesGb(1024L * 1024L * 1024L))
        assertEquals("16.0 GB", InfoUtil.formatBytesGb(16L * 1024L * 1024L * 1024L))
    }

    @Test
    fun formatVulkanVersion_unpacksMajorMinorPatchBits() {
        assertEquals("1.1.0", InfoUtil.formatVulkanVersion((1 shl 22) or (1 shl 12)))
        assertEquals("1.3.0", InfoUtil.formatVulkanVersion(0x403000))
        assertEquals("1.3.275", InfoUtil.formatVulkanVersion((1 shl 22) or (3 shl 12) or 275))
        assertEquals("1.4.2", InfoUtil.formatVulkanVersion((1 shl 22) or (4 shl 12) or 2))
    }

    @Test
    fun formatMemoryPageSize_formatsStandard4Kb16Kb64KbAndEdgeValues() {
        assertEquals("4 KB", MemoryPageSizeSpecCollector.formatPageSize(4096L))
        assertEquals("16 KB", MemoryPageSizeSpecCollector.formatPageSize(16384L))
        assertEquals("64 KB", MemoryPageSizeSpecCollector.formatPageSize(65536L))
        assertEquals("512 B", MemoryPageSizeSpecCollector.formatPageSize(512L))
        assertNull(MemoryPageSizeSpecCollector.formatPageSize(0L))
        assertNull(MemoryPageSizeSpecCollector.formatPageSize(-4096L))
    }

    @Test
    fun resolveTipRes_returnsTipsOnlyForExact4KbAnd16KbSizes() {
        assertEquals(R.string.tip_memory_page_size_4kb, MemoryPageSizeSpecCollector.resolveTipRes(4096L))
        assertEquals(R.string.tip_memory_page_size_16kb, MemoryPageSizeSpecCollector.resolveTipRes(16384L))
        assertNull(MemoryPageSizeSpecCollector.resolveTipRes(8192L))
        assertNull(MemoryPageSizeSpecCollector.resolveTipRes(65536L))
        assertNull(MemoryPageSizeSpecCollector.resolveTipRes(0L))
    }
}
