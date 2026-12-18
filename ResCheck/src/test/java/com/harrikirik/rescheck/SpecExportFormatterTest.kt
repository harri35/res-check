package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.SpecExportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecExportFormatterTest {

    private val entries = listOf(
        SpecEntry(
            id = "device_model",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Model",
            value = "Pixel \"Pro\"",
            description = "Device model\nLine 2",
            apiReference = "Build.MODEL",
        ),
        SpecEntry(
            id = "screen_density",
            categoryType = SpecCategoryType.SCREEN,
            sectionTitle = "Device screen",
            key = "Screen density",
            value = "420 dpi (420DPI)",
            description = "Pixel density",
        ),
    )

    @Test
    fun toPlainText_groupsSectionsAndFormatsPairs() {
        val expected = """
            Device general info
            Model: Pixel "Pro"

            Device screen
            Screen density: 420 dpi (420DPI)
        """.trimIndent()
        assertEquals(expected, SpecExportFormatter.toPlainText(entries))
    }

    @Test
    fun toMarkdown_formatsHeadersAndBullets() {
        val markdown = SpecExportFormatter.toMarkdown(entries, "ResCheck Test")
        assertTrue(markdown.startsWith("# ResCheck Test"))
        assertTrue(markdown.contains("## Device general info"))
        assertTrue(markdown.contains("- **Model**: `Pixel \"Pro\"`"))
        assertTrue(markdown.contains("## Device screen"))
    }

    @Test
    fun toJson_escapesQuotesAndNewlines() {
        val json = SpecExportFormatter.toJson(entries)
        assertTrue(json.contains("\"value\": \"Pixel \\\"Pro\\\"\""))
        assertTrue(json.contains("\"description\": \"Device model\\nLine 2\""))
        assertTrue(json.contains("\"apiReference\": \"Build.MODEL\""))
    }

    @Test
    fun toJson_escapesControlCharacters() {
        val controlEntry = listOf(
            SpecEntry(
                id = "ctrl",
                categoryType = SpecCategoryType.DEVICE,
                sectionTitle = "Test",
                key = "Ctrl",
                value = "a\bb\u000Cc\u0001d",
                description = "Control chars",
            ),
        )
        val json = SpecExportFormatter.toJson(controlEntry)
        assertTrue(json.contains("\"value\": \"a\\bb\\fc\\u0001d\""))
    }
}
