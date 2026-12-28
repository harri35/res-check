package com.harrikirik.rescheck.util

import android.content.Context
import android.system.Os
import android.system.OsConstants
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry

/**
 * Queries the Linux kernel virtual memory page size (4 KB vs. 16 KB) via [Os.sysconf]
 * with zero permissions.
 */
object MemoryPageSizeSpecCollector {

    private const val BYTES_PER_KB = 1024L
    private const val PAGE_SIZE_4KB_BYTES = 4L * 1024L
    private const val PAGE_SIZE_16KB_BYTES = 16L * 1024L

    fun collectEntry(context: Context, section: String): SpecEntry? {
        val pageSizeBytes = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }
            .getOrNull()
            ?.takeIf { it > 0L } ?: return null
        val formatted = formatPageSize(pageSizeBytes) ?: return null
        val tip = resolveTipRes(pageSizeBytes)?.let { context.getString(it) }
        return SpecEntry(
            id = "hw_memory_page_size",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_memory_page_size),
            value = formatted,
            description = context.getString(R.string.desc_memory_page_size),
            apiReference = "Os.sysconf(OsConstants._SC_PAGESIZE)",
            developerTip = tip,
            relatedIds = listOf("hw_supported_abis", "hw_total_ram", "device_kernel_version"),
        )
    }

    internal fun resolveTipRes(pageSizeBytes: Long): Int? = when (pageSizeBytes) {
        PAGE_SIZE_4KB_BYTES -> R.string.tip_memory_page_size_4kb
        PAGE_SIZE_16KB_BYTES -> R.string.tip_memory_page_size_16kb
        else -> null
    }

    fun formatPageSize(pageSizeBytes: Long): String? {
        if (pageSizeBytes <= 0L) return null
        return if (pageSizeBytes % BYTES_PER_KB == 0L) {
            "${pageSizeBytes / BYTES_PER_KB} KB"
        } else {
            "$pageSizeBytes B"
        }
    }
}
