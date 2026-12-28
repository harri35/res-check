package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.GpuSpecCollector
import com.harrikirik.rescheck.util.GpuSpecCollector.RawGpuInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@Suppress("MagicNumber")
class GpuSpecCollectorTest {

    @Before
    fun setUp() {
        GpuSpecCollector.clearCache()
    }

    @After
    fun tearDown() {
        GpuSpecCollector.clearCache()
    }

    @Test
    fun formatGpuHeadline_combinesAndDeduplicatesVendorPrefixes() {
        assertEquals("Adreno (TM) 750 · Qualcomm", GpuSpecCollector.formatGpuHeadline("Adreno (TM) 750", "Qualcomm"))
        assertEquals("Mali-G715 · ARM", GpuSpecCollector.formatGpuHeadline("Mali-G715", "ARM"))
        assertEquals("ARM Mali-G715", GpuSpecCollector.formatGpuHeadline("ARM Mali-G715", "ARM"))
        assertEquals(
            "Samsung Xclipse 940",
            GpuSpecCollector.formatGpuHeadline("Samsung Xclipse 940", "Samsung Electronics Co., Ltd."),
        )
        assertEquals(
            "PowerVR Rogue GE8320 · Imagination Technologies",
            GpuSpecCollector.formatGpuHeadline("PowerVR Rogue GE8320", "Imagination Technologies"),
        )
    }

    @Test
    fun formatGpuHeadline_handlesMissingBlankOrUnknownTokens() {
        assertEquals("Adreno (TM) 750", GpuSpecCollector.formatGpuHeadline("Adreno (TM) 750", null))
        assertEquals("Adreno (TM) 750", GpuSpecCollector.formatGpuHeadline("Adreno (TM) 750", "unknown"))
        assertEquals("Qualcomm", GpuSpecCollector.formatGpuHeadline("   ", "Qualcomm"))
        assertNull(GpuSpecCollector.formatGpuHeadline(null, null))
        assertNull(GpuSpecCollector.formatGpuHeadline("unknown", "UNKNOWN"))
    }

    @Test
    fun formatMaxTextureSize_formatsPositiveSquareDimensionsOnly() {
        assertEquals("16384 × 16384 px", GpuSpecCollector.formatMaxTextureSize(16384))
        assertEquals("4096 × 4096 px", GpuSpecCollector.formatMaxTextureSize(4096))
        assertNull(GpuSpecCollector.formatMaxTextureSize(0))
        assertNull(GpuSpecCollector.formatMaxTextureSize(-1))
        assertNull(GpuSpecCollector.formatMaxTextureSize(null))
    }

    @Test
    fun probe_cachesResultUntilForceRefreshOrClearCache() {
        var calls = 0
        val first = GpuSpecCollector.probe(forceRefresh = false) {
            calls++
            RawGpuInfo(renderer = "Mali-G715", vendor = "ARM", maxTextureSize = 16384)
        }
        val cached = GpuSpecCollector.probe(forceRefresh = false) {
            calls++
            RawGpuInfo(renderer = "Should Not Run", vendor = "Test")
        }
        assertEquals(1, calls)
        assertEquals(first, cached)
        assertEquals("Mali-G715", GpuSpecCollector.cachedSnapshot()?.gpu?.renderer)

        val refreshed = GpuSpecCollector.probe(forceRefresh = true) {
            calls++
            RawGpuInfo(renderer = "Adreno (TM) 750", vendor = "Qualcomm")
        }
        assertEquals(2, calls)
        assertEquals("Adreno (TM) 750", refreshed.gpu?.renderer)

        GpuSpecCollector.clearCache()
        assertNull(GpuSpecCollector.cachedSnapshot())
    }

    @Test
    fun mergeInto_insertsBeforeOpenGlAndReplacesExistingGpuEntry() {
        val base = listOf(
            SpecEntry("hw_supported_abis", SpecCategoryType.HARDWARE, "ABI", "ABIs", "[arm64-v8a]", ""),
            SpecEntry("hw_opengl_version", SpecCategoryType.HARDWARE, "Graphics", "OpenGL ES", "3.2", ""),
            SpecEntry("hw_vulkan_version", SpecCategoryType.HARDWARE, "Graphics", "Vulkan", "1.3", ""),
        )
        val initialGpu = listOf(
            SpecEntry(GpuSpecCollector.GPU_ENTRY_ID, SpecCategoryType.HARDWARE, "Graphics", "GPU", "Mali-G715 · ARM", ""),
        )
        val updatedGpu = listOf(
            SpecEntry(GpuSpecCollector.GPU_ENTRY_ID, SpecCategoryType.HARDWARE, "Graphics", "GPU", "Adreno 750 · Qualcomm", ""),
        )

        val merged = GpuSpecCollector.mergeInto(base, initialGpu)
        assertEquals(
            listOf("hw_supported_abis", "hw_gpu_renderer", "hw_opengl_version", "hw_vulkan_version"),
            merged.map { it.id },
        )

        val replaced = GpuSpecCollector.mergeInto(merged, updatedGpu)
        assertEquals(
            listOf("hw_supported_abis", "hw_gpu_renderer", "hw_opengl_version", "hw_vulkan_version"),
            replaced.map { it.id },
        )
        assertEquals("Adreno 750 · Qualcomm", replaced[1].value)

        val cleared = GpuSpecCollector.mergeInto(replaced, emptyList())
        assertEquals(listOf("hw_supported_abis", "hw_opengl_version", "hw_vulkan_version"), cleared.map { it.id })
    }
}
