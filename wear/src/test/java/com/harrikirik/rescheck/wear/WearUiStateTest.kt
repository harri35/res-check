package com.harrikirik.rescheck.wear

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.wear.ui.WearUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WearUiStateTest {

    private val entries = listOf(
        SpecEntry(
            id = "screen_logical_size_dp",
            categoryType = SpecCategoryType.SCREEN,
            sectionTitle = "Screen",
            key = "Logical size",
            value = "227x227 dp",
            description = "",
        ),
        SpecEntry(
            id = "wear_sensors_summary",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = "Watch hardware & sensors",
            key = "Watch sensors",
            value = "Heart rate, Barometer",
            description = "",
        ),
    )

    @Test
    fun entriesFor_filtersByCategoryAndReturnsAllForAllCategory() {
        val state = WearUiState(entries = entries)

        assertEquals(2, state.entriesFor(SpecCategoryType.ALL).size)
        assertEquals(1, state.entriesFor(SpecCategoryType.SCREEN).size)
        assertEquals(1, state.entriesFor(SpecCategoryType.HARDWARE).size)
        assertEquals(0, state.entriesFor(SpecCategoryType.DISPLAY).size)
    }

    @Test
    fun findSpecAndSpecValue_returnExpectedMatches() {
        val state = WearUiState(entries = entries)

        assertEquals("227x227 dp", state.specValue("screen_logical_size_dp"))
        assertEquals("Watch sensors", state.findSpec("wear_sensors_summary")?.key)
        assertNull(state.findSpec("missing_id"))
        assertNull(state.specValue("missing_id"))
    }
}
