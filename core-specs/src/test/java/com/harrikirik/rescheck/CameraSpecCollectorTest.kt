package com.harrikirik.rescheck

import com.harrikirik.rescheck.util.CameraSpecCollector
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraFacing
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraHardwareLevel
import com.harrikirik.rescheck.util.CameraSpecCollector.RawCameraInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@Suppress("MagicNumber")
class CameraSpecCollectorTest {

    @Test
    fun formatMegapixels_formatsStandardAndQuadBayerResolutions() {
        assertEquals("12.2 MP", CameraSpecCollector.formatMegapixels(4032, 3024))
        assertEquals("48 MP", CameraSpecCollector.formatMegapixels(8000, 6000))
        assertEquals("49.9 MP", CameraSpecCollector.formatMegapixels(8160, 6120))
        assertEquals("200.5 MP", CameraSpecCollector.formatMegapixels(16320, 12288))
        assertEquals("2.1 MP", CameraSpecCollector.formatMegapixels(1920, 1080))
        assertNull(CameraSpecCollector.formatMegapixels(0, 1080))
        assertNull(CameraSpecCollector.formatMegapixels(null, 3000))
    }

    @Test
    fun compute35mmEquivalentMm_calculatesAccurateFocalLengthAndRejectsInvalidSensors() {
        // 1/1.3" sensor (~9.8 x 7.3 mm, diag ~12.22 mm -> crop ~3.54x) with 6.81 mm lens -> ~24 mm eq.
        assertEquals(24, CameraSpecCollector.compute35mmEquivalentMm(6.81f, 9.8f, 7.3f))
        // Ultrawide 1.95 mm on 5.6 x 4.2 mm sensor (diag 7.0 mm -> crop 6.18x) -> ~12 mm eq.
        assertEquals(12, CameraSpecCollector.compute35mmEquivalentMm(1.95f, 5.6f, 4.2f))
        // Guard against missing / invalid values
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(0f, 9.8f, 7.3f))
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(6.8f, 0f, 7.3f))
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(6.8f, null, 7.3f))
    }

    @Test
    fun formatApertures_handlesSingleVariableAndInvalidValues() {
        assertEquals("f/1.7", CameraSpecCollector.formatApertures(listOf(1.7f)))
        assertEquals("f/1.68", CameraSpecCollector.formatApertures(listOf(1.68f)))
        assertEquals("f/2", CameraSpecCollector.formatApertures(listOf(2.0f)))
        assertEquals("f/1.5 – f/2.4", CameraSpecCollector.formatApertures(listOf(2.4f, 1.5f, 2.0f)))
        assertNull(CameraSpecCollector.formatApertures(listOf(0f, -1f)))
    }

    @Test
    fun formatFocalLengths_shows35mmEqForSingleLensAndRangeForLogicalMultiCamera() {
        assertEquals(
            "6.8 mm (24 mm eq.)",
            CameraSpecCollector.formatFocalLengths(listOf(6.81f), 9.8f, 7.3f),
        )
        assertEquals(
            "2 – 18 mm",
            CameraSpecCollector.formatFocalLengths(listOf(18.0f, 2.0f, 6.9f), 9.8f, 7.3f),
        )
        assertEquals(
            "24 mm eq.",
            CameraSpecCollector.formatShortFocalForSummary(listOf(6.81f), 9.8f, 7.3f),
        )
        assertNull(CameraSpecCollector.formatFocalLengths(emptyList(), 9.8f, 7.3f))
    }

    @Test
    fun formatVideoResolutionFps_mapsStandardTiersAndNormalizesFps() {
        assertEquals(30, CameraSpecCollector.normalizeVideoFps(29))
        assertEquals(60, CameraSpecCollector.normalizeVideoFps(59))
        assertEquals(24, CameraSpecCollector.normalizeVideoFps(24))
        assertEquals(45, CameraSpecCollector.normalizeVideoFps(45))

        assertEquals("8K 24fps", CameraSpecCollector.formatVideoResolutionFps(7680, 4320, 24))
        assertEquals("4K 60fps", CameraSpecCollector.formatVideoResolutionFps(3840, 2160, 60))
        assertEquals("1080p 240fps", CameraSpecCollector.formatVideoResolutionFps(1920, 1080, 240))
        assertEquals("4K", CameraSpecCollector.formatVideoResolutionFps(3840, 2160, null))
        assertEquals("640×480 30fps", CameraSpecCollector.formatVideoResolutionFps(640, 480, 30))
        assertNull(CameraSpecCollector.formatVideoResolutionFps(0, 1080, 30))
    }

    @Test
    fun formatZoomRange_handlesOpticalRangeDigitalMaxAndNoZoom() {
        val upTo: (String) -> String = { "Up to $it" }
        assertEquals("0.5× – 30×", CameraSpecCollector.formatZoomRange(0.5f, 30.0f, upTo))
        assertEquals("Up to 8×", CameraSpecCollector.formatZoomRange(null, 8.0f, upTo))
        assertNull(CameraSpecCollector.formatZoomRange(1.0f, 1.0f, upTo))
        assertNull(CameraSpecCollector.formatZoomRange(null, null, upTo))
    }

    @Test
    fun sortCameras_ordersBackFrontExternalAndNumericIdsDeterministically() {
        val unsorted = listOf(
            RawCameraInfo(cameraId = "10", facing = CameraFacing.EXTERNAL),
            RawCameraInfo(cameraId = "1", facing = CameraFacing.FRONT),
            RawCameraInfo(cameraId = "2", facing = CameraFacing.BACK, hardwareLevel = CameraHardwareLevel.FULL),
            RawCameraInfo(cameraId = "0", facing = CameraFacing.BACK, hardwareLevel = CameraHardwareLevel.LEVEL_3),
        )

        val sortedIds = CameraSpecCollector.sortCameras(unsorted).map { it.cameraId }

        assertEquals(listOf("0", "2", "1", "10"), sortedIds)
    }

    @Test
    fun cameraSpecId_sanitizesNonAlphanumericCameraIds() {
        assertEquals("camera_id_0", CameraSpecCollector.cameraSpecId("0"))
        assertEquals("camera_id_usb_0_1", CameraSpecCollector.cameraSpecId("usb-0:1"))
    }
}
