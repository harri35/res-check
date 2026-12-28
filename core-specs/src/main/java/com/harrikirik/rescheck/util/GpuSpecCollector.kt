package com.harrikirik.rescheck.util

import android.content.Context
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import java.util.concurrent.atomic.AtomicLong

/**
 * Collects and formats GPU renderer, vendor, driver version, and max texture size
 * using [GpuPlatformProbe] offscreen EGL14 probing.
 */
object GpuSpecCollector {

    private const val MIN_VENDOR_TOKEN_LENGTH = 3
    private val VENDOR_TOKEN_SPLIT_REGEX = Regex("""[\s,./()]+""")

    data class RawGpuInfo(val renderer: String?, val vendor: String?, val glVersion: String? = null, val maxTextureSize: Int? = null)

    data class GpuSnapshot(val gpu: RawGpuInfo? = null)

    private val cacheLock = Any()
    private val probeGeneration = AtomicLong(0L)

    @Volatile
    private var cached: GpuSnapshot? = null

    @Volatile
    private var cachedGeneration: Long = 0L

    fun cachedSnapshot(): GpuSnapshot? = cached

    fun clearCache() {
        synchronized(cacheLock) {
            cachedGeneration = probeGeneration.incrementAndGet()
            cached = null
        }
    }

    /**
     * Probes GPU hardware via an offscreen EGL14 context. Call from a background dispatcher
     * (e.g. Dispatchers.IO). Subsequent calls return the cached process-wide snapshot unless
     * [forceRefresh] is true.
     */
    fun probe(
        forceRefresh: Boolean = false,
        platformProbe: () -> RawGpuInfo? = { GpuPlatformProbe.probe() },
    ): GpuSnapshot {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val generation = probeGeneration.incrementAndGet()
        val snapshot = GpuSnapshot(gpu = platformProbe())
        synchronized(cacheLock) {
            if (generation >= cachedGeneration) {
                cached = snapshot
                cachedGeneration = generation
            }
            return cached ?: snapshot
        }
    }

    fun buildEntries(context: Context, snapshot: GpuSnapshot): List<SpecEntry> {
        val gpu = snapshot.gpu ?: return emptyList()
        val headline = formatGpuHeadline(gpu.renderer, gpu.vendor) ?: return emptyList()
        val chips = buildDetailChips(context, gpu)

        return listOf(
            SpecEntry(
                id = GPU_ENTRY_ID,
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = context.getString(R.string.text_graphics),
                key = context.getString(R.string.text_gpu_renderer),
                value = headline,
                description = context.getString(R.string.desc_gpu_renderer),
                apiReference = "GLES20.glGetString(GL_RENDERER / GL_VENDOR / GL_VERSION) · GL_MAX_TEXTURE_SIZE",
                visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                chipValues = chips,
                relatedIds = listOf("hw_opengl_version", "hw_vulkan_version", "hw_soc_model"),
            ),
        )
    }

    private fun buildDetailChips(context: Context, gpu: RawGpuInfo): List<String> = buildList {
        sanitizeGpuToken(gpu.renderer)?.let { add(context.getString(R.string.gpu_chip_renderer, it)) }
        sanitizeGpuToken(gpu.vendor)?.let { add(context.getString(R.string.gpu_chip_vendor, it)) }
        formatMaxTextureSize(gpu.maxTextureSize)?.let { add(context.getString(R.string.gpu_chip_max_texture, it)) }
        sanitizeGpuToken(gpu.glVersion)?.let { add(context.getString(R.string.gpu_chip_gl_driver, it)) }
    }

    fun formatGpuHeadline(renderer: String?, vendor: String?): String? {
        val cleanRenderer = sanitizeGpuToken(renderer)
        val cleanVendor = sanitizeGpuToken(vendor)
        return if (cleanRenderer != null && cleanVendor != null) {
            if (rendererAlreadyContainsVendor(cleanRenderer, cleanVendor)) {
                cleanRenderer
            } else {
                "$cleanRenderer · $cleanVendor"
            }
        } else {
            cleanRenderer ?: cleanVendor
        }
    }

    fun formatMaxTextureSize(maxTextureSize: Int?): String? {
        if (maxTextureSize == null || maxTextureSize <= 0) return null
        return "$maxTextureSize × $maxTextureSize px"
    }

    fun mergeInto(
        currentEntries: List<SpecEntry>,
        gpuEntries: List<SpecEntry>,
    ): List<SpecEntry> {
        val withoutGpu = currentEntries.filterNot { it.id == GPU_ENTRY_ID }
        if (gpuEntries.isEmpty()) return withoutGpu
        val insertIndex = withoutGpu.indexOfFirst {
            it.id == "hw_opengl_version" || it.id == "hw_vulkan_version"
        }.takeIf { it != -1 } ?: withoutGpu.indexOfFirst {
            it.id.startsWith("hw_sensors_") ||
                it.id.startsWith("video_") ||
                it.id.startsWith("camera_") ||
                it.id.startsWith("xr_") ||
                it.id.startsWith("wear_")
        }
        return if (insertIndex == -1) {
            withoutGpu + gpuEntries
        } else {
            buildList(withoutGpu.size + gpuEntries.size) {
                addAll(withoutGpu.subList(0, insertIndex))
                addAll(gpuEntries)
                addAll(withoutGpu.subList(insertIndex, withoutGpu.size))
            }
        }
    }

    const val GPU_ENTRY_ID = "hw_gpu_renderer"

    private fun rendererAlreadyContainsVendor(renderer: String, vendor: String): Boolean {
        if (renderer.contains(vendor, ignoreCase = true)) return true
        val leadingToken = vendor.split(VENDOR_TOKEN_SPLIT_REGEX).firstOrNull { it.isNotEmpty() }.orEmpty()
        return leadingToken.length >= MIN_VENDOR_TOKEN_LENGTH &&
            renderer.startsWith(leadingToken, ignoreCase = true)
    }

    private fun sanitizeGpuToken(raw: String?): String? =
        raw?.trim()?.takeUnless { it.isEmpty() || it.equals("unknown", ignoreCase = true) }
}
