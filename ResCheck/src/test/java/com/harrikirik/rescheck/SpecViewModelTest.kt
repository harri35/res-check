package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.WatchReportUiState
import com.harrikirik.rescheck.wear.WatchReportPayload
import com.harrikirik.rescheck.wear.WatchReportUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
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

    @Test
    fun watchReportReconciliation_waitsForRequestedTimestampAndIgnoresStaleCache() {
        val stale = watchReport(model = "Old Watch", ts = 1_000L)
        val fresh = watchReport(model = "Pixel Watch 3", ts = 2_000L)

        var state = SpecViewModel.openWatchReportState(WatchReportUiState(), expectedTimestampMs = 2_000L)
        assertTrue(state.isVisible)
        assertTrue(state.isLoading)
        assertNull(state.visiblePayload)

        // Initial cached read returns an older report: keep waiting for the requested one and hide stale preview.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.InitialCache(stale))
        assertTrue(state.isLoading)
        assertEquals(stale, state.payload)
        assertNull(state.visiblePayload)

        // Fresh live report arrives: ends loading and displays fresh payload.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.Live(fresh))
        assertFalse(state.isLoading)
        assertEquals(fresh, state.visiblePayload)

        // A later out-of-order older cache read must not overwrite the newer report.
        state = SpecViewModel.reconcileWatchReportState(state, WatchReportUpdate.InitialCache(stale))
        assertEquals(fresh, state.payload)
        assertEquals(fresh, state.visiblePayload)
    }

    @Test
    fun watchReportReconciliation_handlesAlreadySyncedReportAndKeepsStaleHiddenAfterTimeout() {
        val fresh = watchReport(model = "Pixel Watch 3", ts = 5_000L)
        val newer = watchReport(model = "Pixel Watch 3", ts = 9_000L)

        // Already synced before deep link arrives: opens immediately without loading spinner.
        val existing = WatchReportUiState(payload = fresh)
        val opened = SpecViewModel.openWatchReportState(existing, expectedTimestampMs = 5_000L)
        assertTrue(opened.isVisible)
        assertFalse(opened.isLoading)
        assertEquals(fresh, opened.visiblePayload)

        // If timeout clears isLoading while only an older cached report exists, keep stale payload hidden.
        val waiting = SpecViewModel.openWatchReportState(existing, expectedTimestampMs = 9_000L)
        assertTrue(waiting.isLoading)
        assertNull(waiting.visiblePayload)
        val timedOut = waiting.copy(isLoading = false)
        assertNull(timedOut.visiblePayload)

        // If the matching report arrives after timeout while the dialog is still open, it appears immediately.
        val arrivedLate = SpecViewModel.reconcileWatchReportState(timedOut, WatchReportUpdate.Live(newer))
        assertFalse(arrivedLate.isLoading)
        assertEquals(newer, arrivedLate.visiblePayload)
    }

    private fun watchReport(model: String, ts: Long) = WatchReportPayload(
        watchModel = model,
        timestampMs = ts,
        plainText = "Model: $model",
        markdown = "# $model",
        json = "{\"model\":\"$model\"}",
    )
}
