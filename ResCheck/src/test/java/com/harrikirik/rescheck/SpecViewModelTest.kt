package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.ui.SpecViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecViewModelTest {

    private val entries = listOf(
        SpecEntry(
            id = "a",
            categoryType = SpecCategoryType.DEVICE,
            sectionTitle = "Device general info",
            key = "Model",
            value = "Pixel 9",
            description = "Hardware product name",
        ),
        SpecEntry(
            id = "b",
            categoryType = SpecCategoryType.DISPLAY,
            sectionTitle = "Device display",
            key = "Refresh rate",
            value = "120.00 Hz",
            description = "Vertical panel refresh frequency",
        ),
        SpecEntry(
            id = "c",
            categoryType = SpecCategoryType.SCREEN,
            sectionTitle = "Device screen",
            key = "Screen density",
            value = "420 dpi (420DPI)",
            description = "Resource bucket density",
        ),
        SpecEntry(
            id = "d",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Device memory",
            key = "Device memory class",
            value = "256 MB",
            description = "Standard Java heap limit",
        ),
    )

    @Test
    fun filterEntries_filtersByCategoryAndQueryAcrossFields() {
        val displayOnly = SpecViewModel.filterEntries(entries, SpecCategoryType.DISPLAY, "")
        assertEquals(listOf("b"), displayOnly.map { it.id })

        val descriptionMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "resource bucket")
        assertEquals(listOf("c"), descriptionMatch.map { it.id })

        val valueMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "120.00")
        assertEquals(listOf("b"), valueMatch.map { it.id })

        val pairMatch = SpecViewModel.filterEntries(entries, SpecCategoryType.ALL, "Screen density: 420 dpi (420DPI)")
        assertEquals(listOf("c"), pairMatch.map { it.id })
    }

    @Test
    fun selectionHelpers_supportCtrlToggleAndShiftRange() {
        var selection = SpecViewModel.SelectionState()
        selection = SpecViewModel.updateToggleSelection(selection, "a")
        assertEquals(setOf("a"), selection.selectedIds)
        assertEquals("a", selection.anchorId)

        selection = SpecViewModel.updateRangeSelection(selection, entries, "c")
        assertEquals(setOf("a", "b", "c"), selection.selectedIds)

        selection = SpecViewModel.updateToggleSelection(selection, "b")
        assertEquals(setOf("a", "c"), selection.selectedIds)
    }
}
