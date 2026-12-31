package com.harrikirik.rescheck

import android.media.MediaDrm
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.QaDiagnosticsCollector
import com.harrikirik.rescheck.util.SpecExportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QaDiagnosticsCollectorTest {

    private val sampleEntries = listOf(
        SpecEntry(
            id = "device_model",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Model",
            value = "Pixel 8 Pro",
            description = "Device model",
        ),
        SpecEntry(
            id = "device_serial",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Serial",
            value = "FA69A0301234",
            description = "Legacy Build.SERIAL",
        ),
        SpecEntry(
            id = "display_0_id",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Display ID",
            value = "0",
            description = "Default display ID",
        ),
        SpecEntry(
            id = "display_0_name",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Display name",
            value = "Built-in Screen",
            description = "Display name",
        ),
        SpecEntry(
            id = "display_0_resolution_px",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Resolution",
            value = "1344x2992 px",
            description = "Physical resolution",
        ),
        SpecEntry(
            id = "display_2_name",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Display 2",
            key = "Display name",
            value = "Alex's Living Room TV",
            description = "Wireless display name",
        ),
        SpecEntry(
            id = "display_2_type",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Display 2",
            key = "Display type",
            value = "External / presentation",
            description = "Display type",
        ),
    )

    @Test
    fun sanitizeEntriesForDiagnostics_excludesSerialAndAllDisplayNames() {
        val sanitized = QaDiagnosticsCollector.sanitizeEntriesForDiagnostics(sampleEntries)
        assertEquals(
            listOf("device_model", "display_0_id", "display_0_resolution_px", "display_2_type"),
            sanitized.map { it.id },
        )
    }

    @Test
    fun sanitizeEntriesForDiagnostics_formattedMarkdownOmitsRedactedValues() {
        val sanitized = QaDiagnosticsCollector.sanitizeEntriesForDiagnostics(sampleEntries)
        val markdown = SpecExportFormatter.toMarkdown(sanitized, "Pixel 8 Pro")

        assertFalse(markdown.contains("FA69A0301234"))
        assertFalse(markdown.contains("Built-in Screen"))
        assertFalse(markdown.contains("Alex's Living Room TV"))
        assertTrue(markdown.contains("Pixel 8 Pro"))
        assertTrue(markdown.contains("1344x2992 px"))
        assertTrue(markdown.contains("External / presentation"))
    }

    @Test
    fun formatRawDisplayHeading_omitsDisplayNameAndMarksDefault() {
        assertEquals("- **Display 0** (default):\n", QaDiagnosticsCollector.formatRawDisplayHeading(0))
        assertEquals("- **Display 2**:\n", QaDiagnosticsCollector.formatRawDisplayHeading(2))
    }

    @Test
    fun formatRawHdcpLevel_formatsNoDigitalOutputAndStandardLevels() {
        assertEquals("NO_DIGITAL_OUTPUT", QaDiagnosticsCollector.formatRawHdcpLevel(MediaDrm.HDCP_NO_DIGITAL_OUTPUT))
        assertEquals("UNKNOWN", QaDiagnosticsCollector.formatRawHdcpLevel(MediaDrm.HDCP_LEVEL_UNKNOWN))
        assertEquals("HDCP_2.2", QaDiagnosticsCollector.formatRawHdcpLevel(MediaDrm.HDCP_V2_2))
        assertEquals("HDCP_2.3", QaDiagnosticsCollector.formatRawHdcpLevel(MediaDrm.HDCP_V2_3))
    }
}
