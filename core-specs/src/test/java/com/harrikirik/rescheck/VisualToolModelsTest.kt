package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.UniformityPattern
import com.harrikirik.rescheck.model.VisualToolType
import com.harrikirik.rescheck.model.VrrMotionMode
import com.harrikirik.rescheck.model.recommendedVisualToolForSpec
import com.harrikirik.rescheck.util.CutoutRectPx
import com.harrikirik.rescheck.util.DisplayCutoutGeometry
import com.harrikirik.rescheck.util.InsetEdgesPx
import com.harrikirik.rescheck.util.RoundedCornerRadiiPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class VisualToolModelsTest {

    @Test
    fun vrrMotionMode_exposesContinuousAndTouchOrIdleOnly() {
        assertEquals(listOf(VrrMotionMode.CONTINUOUS, VrrMotionMode.TOUCH_OR_IDLE), VrrMotionMode.entries)
    }

    @Test
    fun recommendedVisualToolForSpec_mapsRelevantSpecsOnly() {
        assertEquals(VisualToolType.REFRESH_RATE_TESTER, recommendedVisualToolForSpec("display_0_refresh_rate"))
        assertEquals(VisualToolType.REFRESH_RATE_TESTER, recommendedVisualToolForSpec("display_0_supported_modes"))
        assertEquals(VisualToolType.REFRESH_RATE_TESTER, recommendedVisualToolForSpec("display_2_refresh_rate"))
        assertEquals(VisualToolType.REFRESH_RATE_TESTER, recommendedVisualToolForSpec("display_2_supported_modes"))
        assertEquals(VisualToolType.GRID_CUTOUT_INSPECTOR, recommendedVisualToolForSpec("display_0_resolution_px"))
        assertEquals(VisualToolType.GRID_CUTOUT_INSPECTOR, recommendedVisualToolForSpec("display_1_resolution_px"))
        assertEquals(VisualToolType.GRID_CUTOUT_INSPECTOR, recommendedVisualToolForSpec("screen_window_size_dp"))
        assertEquals(VisualToolType.GRID_CUTOUT_INSPECTOR, recommendedVisualToolForSpec("screen_density"))
        assertEquals(VisualToolType.UNIFORMITY_TEST, recommendedVisualToolForSpec("display_0_hdr"))
        assertEquals(VisualToolType.UNIFORMITY_TEST, recommendedVisualToolForSpec("display_0_wide_color_gamut"))
        assertEquals(VisualToolType.UNIFORMITY_TEST, recommendedVisualToolForSpec("display_3_hdr"))
        assertEquals(VisualToolType.UNIFORMITY_TEST, recommendedVisualToolForSpec("display_3_name"))
        assertEquals(VisualToolType.SPEAKER_CHANNEL_TESTER, recommendedVisualToolForSpec("audio_active_output"))
        assertEquals(VisualToolType.SPEAKER_CHANNEL_TESTER, recommendedVisualToolForSpec("audio_surround_formats"))
        assertEquals(VisualToolType.SPEAKER_CHANNEL_TESTER, recommendedVisualToolForSpec("audio_spatial"))
        assertEquals(VisualToolType.SPEAKER_CHANNEL_TESTER, recommendedVisualToolForSpec("audio_pipeline_latency"))
        assertNull(recommendedVisualToolForSpec("display_2_rotation"))
        assertNull(recommendedVisualToolForSpec("hw_total_ram"))
        assertNull(recommendedVisualToolForSpec("camera_overview"))
    }

    @Test
    fun uniformityPattern_cyclesForwardAndBackwardThroughAll8Slides() {
        assertEquals(8, UniformityPattern.entries.size)
        assertEquals(UniformityPattern.GREEN, UniformityPattern.RED.next())
        assertEquals(UniformityPattern.RED, UniformityPattern.GRADIENT_BANDING.next())
        assertEquals(UniformityPattern.GRADIENT_BANDING, UniformityPattern.RED.previous())
        assertEquals(UniformityPattern.NEUTRAL_GRAY_50, UniformityPattern.GRADIENT_BANDING.previous())
    }

    @Test
    fun displayCutoutGeometry_computesDpSafeSquareAndInsetMetrics() {
        assertEquals(412, DisplayCutoutGeometry.pxToDp(1082, 2.625f))
        assertEquals(0, DisplayCutoutGeometry.pxToDp(0, 2.625f))
        assertEquals(0, DisplayCutoutGeometry.pxToDp(100, 0f))

        // Inscribed square of a 450px watch face is ~318px (450 / sqrt(2))
        assertEquals(318, DisplayCutoutGeometry.inscribedSquareSizePx(450))
        assertEquals(0.1464f, DisplayCutoutGeometry.WEAR_INSCRIBED_SQUARE_INSET_FRACTION, 0.001f)

        val cutout = CutoutRectPx(left = 500, top = 12, right = 580, bottom = 92)
        assertEquals(80, cutout.widthPx)
        assertEquals(80, cutout.heightPx)

        assertFalse(InsetEdgesPx().hasAny)
        assertTrue(InsetEdgesPx(top = 84).hasAny)

        val corners = RoundedCornerRadiiPx(topLeft = 96, topRight = 96, bottomRight = 84, bottomLeft = 84)
        assertTrue(corners.hasAny)
        assertEquals(96, corners.maxRadiusPx)
        assertFalse(RoundedCornerRadiiPx().hasAny)
    }
}
