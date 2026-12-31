package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.util.CameraSpecCollector
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraFacing
import com.harrikirik.rescheck.util.CameraSpecCollector.RawCameraInfo
import com.harrikirik.rescheck.util.CameraSpecCollector.RawPhysicalLensInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(0f, 9.8f, 7.3f))
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(6.8f, 0f, 7.3f))
        assertNull(CameraSpecCollector.compute35mmEquivalentMm(6.8f, null, 7.3f))
    }

    @Test
    fun formatApertures_distinguishesVariableApertureFromLogicalMultiLens() {
        assertEquals("f/1.7", CameraSpecCollector.formatApertures(listOf(1.7f)))
        assertEquals("f/1.68", CameraSpecCollector.formatApertures(listOf(1.68f)))
        assertEquals("f/2", CameraSpecCollector.formatApertures(listOf(2.0f)))
        assertEquals("f/1.5 – f/2.4", CameraSpecCollector.formatApertures(listOf(2.4f, 1.5f, 2.0f)))
        assertEquals(
            "f/1.68 / f/1.7 / f/2.8",
            CameraSpecCollector.formatApertures(listOf(2.8f, 1.68f, 1.7f), isMultiLensLogical = true),
        )
        assertNull(CameraSpecCollector.formatApertures(listOf(0f, -1f)))
    }

    @Test
    fun formatFocalLengths_shows35mmEqForSingleLensAndConsistentRangeForLogicalMultiCamera() {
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
        assertEquals(
            "2 – 18 mm",
            CameraSpecCollector.formatShortFocalForSummary(listOf(18.0f, 2.0f), 9.8f, 7.3f),
        )
        assertNull(CameraSpecCollector.formatFocalLengths(emptyList(), 9.8f, 7.3f))
    }

    @Test
    fun formatVideoResolutionFps_mapsVideoTiersAndDoesNotMisclassify4x3StillSizes() {
        assertEquals(30, CameraSpecCollector.normalizeVideoFps(29))
        assertEquals(60, CameraSpecCollector.normalizeVideoFps(59))
        assertEquals(24, CameraSpecCollector.normalizeVideoFps(24))
        assertEquals(25, CameraSpecCollector.normalizeVideoFps(25))
        assertEquals(50, CameraSpecCollector.normalizeVideoFps(50))
        assertEquals(45, CameraSpecCollector.normalizeVideoFps(45))

        assertTrue(CameraSpecCollector.isStandardVideoAspect(3840, 2160))
        assertTrue(CameraSpecCollector.isStandardVideoAspect(4096, 2160))
        assertFalse(CameraSpecCollector.isStandardVideoAspect(4032, 3024))
        assertFalse(CameraSpecCollector.isStandardVideoAspect(12000, 9000))

        assertEquals("8K 24fps", CameraSpecCollector.formatVideoResolutionFps(7680, 4320, 24))
        assertEquals("4K 60fps", CameraSpecCollector.formatVideoResolutionFps(3840, 2160, 60))
        assertEquals("1080p 240fps", CameraSpecCollector.formatVideoResolutionFps(1920, 1080, 240))
        assertEquals("4K", CameraSpecCollector.formatVideoResolutionFps(3840, 2160, null))
        assertEquals("4032×3024 30fps", CameraSpecCollector.formatVideoResolutionFps(4032, 3024, 30))
        assertEquals("640×480 30fps", CameraSpecCollector.formatVideoResolutionFps(640, 480, 30))
        assertNull(CameraSpecCollector.formatVideoResolutionFps(0, 1080, 30))
    }

    @Test
    fun formatZoomRange_handlesOpticalRangeZoomOutDigitalMaxAndNoZoom() {
        val upTo: (String) -> String = { "Up to $it" }
        assertEquals("0.5× – 30×", CameraSpecCollector.formatZoomRange(0.5f, 30.0f, upTo))
        assertEquals("0.5× – 1×", CameraSpecCollector.formatZoomRange(0.5f, 1.0f, upTo))
        assertEquals("Up to 8×", CameraSpecCollector.formatZoomRange(null, 8.0f, upTo))
        assertNull(CameraSpecCollector.formatZoomRange(1.0f, 1.0f, upTo))
        assertNull(CameraSpecCollector.formatZoomRange(1.0f, 1.02f, upTo))
        assertNull(CameraSpecCollector.formatZoomRange(null, null, upTo))
    }

    @Test
    fun effectiveHasOis_includesPhysicalBackingLenses() {
        val logicalWithPhysicalOis = RawCameraInfo(
            cameraId = "0",
            hasOis = false,
            isLogicalMultiCamera = true,
            physicalLenses = listOf(
                RawPhysicalLensInfo(cameraId = "2", hasOis = false),
                RawPhysicalLensInfo(cameraId = "3", hasOis = true),
            ),
        )
        val noOis = RawCameraInfo(cameraId = "1", hasOis = false)

        assertTrue(logicalWithPhysicalOis.effectiveHasOis())
        assertFalse(noOis.effectiveHasOis())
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
    fun cameraSpecId_preservesDistinctPunctuationCameraIds() {
        assertEquals("camera_id_0", CameraSpecCollector.cameraSpecId("0"))
        assertEquals("camera_id_usb-0:1", CameraSpecCollector.cameraSpecId("usb-0:1"))
        assertEquals("camera_id_usb_0_1", CameraSpecCollector.cameraSpecId("usb_0_1"))
    }

    @Test
    fun partitionPhysicalLenses_separatesPixel8ProInSensorCropsBySensorArea() {
        val pixel8ProBackLenses = listOf(
            RawPhysicalLensInfo("2", 8160, 6144, 9.8f, 7.4f, listOf(1.68f), listOf(6.9f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("3", 8000, 6000, 6.4f, 4.8f, listOf(1.95f), listOf(2.2f), hasOis = false, colorFilterArrangement = 0),
            RawPhysicalLensInfo("4", 4032, 3024, 5.6f, 4.2f, listOf(2.8f), listOf(18.0f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("5", 4080, 3072, 4.9f, 3.7f, listOf(1.68f), listOf(6.9f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("6", 8064, 6048, 2.8f, 2.1f, listOf(2.8f), listOf(18.0f), hasOis = true, colorFilterArrangement = 0),
        )

        val partitioned = CameraSpecCollector.partitionPhysicalLenses(pixel8ProBackLenses)

        assertEquals(listOf("2", "3", "4"), partitioned.primaryLenses.map { it.cameraId })
        assertEquals(listOf("5", "6"), partitioned.subCameraIds)
        val lens2 = partitioned.primaryLenses.first { it.cameraId == "2" }
        val lens3 = partitioned.primaryLenses.first { it.cameraId == "3" }
        val lens4 = partitioned.primaryLenses.first { it.cameraId == "4" }
        assertEquals(8160 to 6144, lens2.pixelArrayWidth to lens2.pixelArrayHeight)
        assertEquals(8000 to 6000, lens3.pixelArrayWidth to lens3.pixelArrayHeight)
        assertEquals(8064 to 6048, lens4.pixelArrayWidth to lens4.pixelArrayHeight)
        assertEquals("48.8 MP", CameraSpecCollector.formatMegapixels(lens4.pixelArrayWidth, lens4.pixelArrayHeight))
    }

    @Test
    fun partitionPhysicalLenses_promotesUncroppedSingleFrontLensAndKeepsStereoPairs() {
        val frontCamera = RawCameraInfo(
            cameraId = "1",
            facing = CameraFacing.FRONT,
            pixelArrayWidth = 3440,
            pixelArrayHeight = 2448,
            sensorWidthMm = 4.2f,
            sensorHeightMm = 3.0f,
            apertures = listOf(2.2f),
            focalLengthsMm = listOf(2.7f),
            isLogicalMultiCamera = true,
            physicalLenses = listOf(
                RawPhysicalLensInfo("7", 3840, 2736, 4.7f, 3.3f, listOf(2.2f), listOf(2.7f), colorFilterArrangement = 0),
                RawPhysicalLensInfo("8", 3440, 2448, 4.2f, 3.0f, listOf(2.2f), listOf(2.7f), colorFilterArrangement = 0),
            ),
        )
        val partitionedFront = CameraSpecCollector.partitionPhysicalLenses(frontCamera.physicalLenses)
        assertEquals(listOf("7"), partitionedFront.primaryLenses.map { it.cameraId })
        assertEquals(listOf("8"), partitionedFront.subCameraIds)
        val promoted = CameraSpecCollector.resolvePromotedSingleLens(frontCamera, partitionedFront)
        assertEquals("7", promoted?.cameraId)
        assertEquals("10.5 MP", CameraSpecCollector.formatMegapixels(promoted?.pixelArrayWidth, promoted?.pixelArrayHeight))

        // Two genuinely identical stereo lenses (same sensor area) must NOT be collapsed.
        val stereoPair = listOf(
            RawPhysicalLensInfo("10", 4000, 3000, 5.6f, 4.2f, listOf(2.0f), listOf(4.0f), colorFilterArrangement = 0),
            RawPhysicalLensInfo("11", 4000, 3000, 5.6f, 4.2f, listOf(2.0f), listOf(4.0f), colorFilterArrangement = 0),
        )
        val partitionedStereo = CameraSpecCollector.partitionPhysicalLenses(stereoPair)
        assertEquals(listOf("10", "11"), partitionedStereo.primaryLenses.map { it.cameraId })
        assertEquals(emptyList<String>(), partitionedStereo.subCameraIds)
    }

    @Test
    fun partitionPhysicalLenses_movesNonBackwardCompatibleAuxSensorToSubIds() {
        val lenses = listOf(
            RawPhysicalLensInfo("2", 4000, 3000, 5.6f, 4.2f, listOf(1.8f), listOf(5.0f), isBackwardCompatible = true),
            RawPhysicalLensInfo("9", 640, 480, 2.0f, 1.5f, listOf(2.0f), listOf(2.0f), isBackwardCompatible = false),
        )
        val partitioned = CameraSpecCollector.partitionPhysicalLenses(lenses)
        assertEquals(listOf("2"), partitioned.primaryLenses.map { it.cameraId })
        assertEquals(listOf("9"), partitioned.subCameraIds)
    }

    @Test
    fun partitionPhysicalLenses_inheritsMaxResolutionOnlyFromBackwardCompatibleCollapsedCrops() {
        val pixel9ProXlLenses = listOf(
            RawPhysicalLensInfo("2", 8160, 6144, 9.79f, 7.37f, listOf(1.68f), listOf(6.9f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("3", 4032, 3024, 5.64f, 4.23f, listOf(1.7f), listOf(2.02f), hasOis = false, colorFilterArrangement = 0),
            RawPhysicalLensInfo("4", 4032, 3024, 5.64f, 4.23f, listOf(2.8f), listOf(17.91f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("5", 8160, 6144, 4.90f, 3.69f, listOf(1.68f), listOf(6.9f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("6", 8064, 6048, 2.82f, 2.12f, listOf(2.8f), listOf(17.91f), hasOis = true, colorFilterArrangement = 0),
            RawPhysicalLensInfo("9", 8064, 6048, 2.82f, 2.12f, listOf(1.7f), listOf(2.02f), hasOis = false, colorFilterArrangement = 0),
        )
        val partitioned9ProXl = CameraSpecCollector.partitionPhysicalLenses(pixel9ProXlLenses)
        assertEquals(listOf("2", "3", "4"), partitioned9ProXl.primaryLenses.map { it.cameraId })
        assertEquals(listOf("5", "6", "9"), partitioned9ProXl.subCameraIds)
        assertEquals(
            8064 to 6048,
            partitioned9ProXl.primaryLenses.first { it.cameraId == "3" }.let { it.pixelArrayWidth to it.pixelArrayHeight },
        )
        assertEquals(
            8064 to 6048,
            partitioned9ProXl.primaryLenses.first { it.cameraId == "4" }.let { it.pixelArrayWidth to it.pixelArrayHeight },
        )

        // A non-backward-compatible aux sensor with matching optics must NOT upgrade a primary lens.
        val withAuxSensor = listOf(
            RawPhysicalLensInfo("2", 4000, 3000, 5.6f, 4.2f, listOf(1.8f), listOf(5.0f), colorFilterArrangement = 0, isBackwardCompatible = true),
            RawPhysicalLensInfo("9", 8000, 6000, 2.8f, 2.1f, listOf(1.8f), listOf(5.0f), colorFilterArrangement = 0, isBackwardCompatible = false),
        )
        val partitionedAux = CameraSpecCollector.partitionPhysicalLenses(withAuxSensor)
        assertEquals(
            4000 to 3000,
            partitionedAux.primaryLenses.single().let { it.pixelArrayWidth to it.pixelArrayHeight },
        )

        // Distinct primary lenses sharing an optical group must NOT cross-inherit pixels, even when a crop is present.
        val distinctSameAreaWithCrop = listOf(
            RawPhysicalLensInfo("10", 4000, 3000, 5.6f, 4.2f, listOf(2.0f), listOf(4.0f), colorFilterArrangement = 0),
            RawPhysicalLensInfo("11", 8000, 6000, 5.6f, 4.2f, listOf(2.0f), listOf(4.0f), colorFilterArrangement = 0),
            RawPhysicalLensInfo("12", 8000, 6000, 2.8f, 2.1f, listOf(2.0f), listOf(4.0f), colorFilterArrangement = 0),
        )
        val partitionedDistinct = CameraSpecCollector.partitionPhysicalLenses(distinctSameAreaWithCrop)
        assertEquals(listOf("10", "11"), partitionedDistinct.primaryLenses.map { it.cameraId })
        assertEquals(listOf("12"), partitionedDistinct.subCameraIds)
        assertEquals(
            4000 to 3000,
            partitionedDistinct.primaryLenses.first { it.cameraId == "10" }.let { it.pixelArrayWidth to it.pixelArrayHeight },
        )
        assertEquals(
            8000 to 6000,
            partitionedDistinct.primaryLenses.first { it.cameraId == "11" }.let { it.pixelArrayWidth to it.pixelArrayHeight },
        )
    }

    @Test
    fun countDistinctOverviewCameras_excludesLogicalWrapperWhenBackingIdsAreTopLevel() {
        val pixel3Cameras = listOf(
            RawCameraInfo(cameraId = "0", facing = CameraFacing.BACK, hardwareLevel = CameraHardwareLevel.LEVEL_3),
            RawCameraInfo(
                cameraId = "1",
                facing = CameraFacing.FRONT,
                hardwareLevel = CameraHardwareLevel.FULL,
                isLogicalMultiCamera = true,
                physicalLenses = listOf(
                    RawPhysicalLensInfo(cameraId = "2"),
                    RawPhysicalLensInfo(cameraId = "3"),
                ),
            ),
            RawCameraInfo(cameraId = "2", facing = CameraFacing.FRONT, hardwareLevel = CameraHardwareLevel.LEVEL_3),
            RawCameraInfo(cameraId = "3", facing = CameraFacing.FRONT, hardwareLevel = CameraHardwareLevel.LEVEL_3),
        )

        val counted = CameraSpecCollector.countDistinctOverviewCameras(pixel3Cameras)

        assertEquals(listOf("0", "2", "3"), counted.map { it.cameraId })
    }

    @Test
    fun countDistinctOverviewCameras_collapsesStandaloneCroppedFrontCamera() {
        val samsungFoldableCameras = listOf(
            RawCameraInfo(
                cameraId = "0",
                facing = CameraFacing.BACK,
                sensorWidthMm = 7.2f,
                sensorHeightMm = 5.4f,
                pixelArrayWidth = 4000,
                pixelArrayHeight = 3000,
                apertures = listOf(1.8f),
                focalLengthsMm = listOf(5.0f),
                isLogicalMultiCamera = true,
                physicalLenses = listOf(
                    RawPhysicalLensInfo("2", 4000, 3000, 4.48f, 3.36f, listOf(2.2f), listOf(1.7f)),
                    RawPhysicalLensInfo("5", 4000, 3000, 7.2f, 5.4f, listOf(1.8f), listOf(5.0f)),
                ),
            ),
            RawCameraInfo(
                cameraId = "2",
                facing = CameraFacing.BACK,
                sensorWidthMm = 4.48f,
                sensorHeightMm = 3.36f,
                pixelArrayWidth = 4000,
                pixelArrayHeight = 3000,
                apertures = listOf(2.2f),
                focalLengthsMm = listOf(1.7f),
            ),
            RawCameraInfo(
                cameraId = "1",
                facing = CameraFacing.FRONT,
                sensorWidthMm = 4.56f,
                sensorHeightMm = 3.42f,
                pixelArrayWidth = 3648,
                pixelArrayHeight = 2736,
                apertures = listOf(2.2f),
                focalLengthsMm = listOf(3.17f),
            ),
            RawCameraInfo(
                cameraId = "3",
                facing = CameraFacing.FRONT,
                sensorWidthMm = 3.78f,
                sensorHeightMm = 2.6f,
                pixelArrayWidth = 3024,
                pixelArrayHeight = 2080,
                apertures = listOf(2.2f),
                focalLengthsMm = listOf(3.17f),
            ),
        )
        assertEquals(
            listOf("0", "2", "1"),
            CameraSpecCollector.countDistinctOverviewCameras(samsungFoldableCameras).map { it.cameraId },
        )
    }

    @Test
    fun countDistinctOverviewCameras_keepsIdenticalSensorAreaBackPair() {
        val quadBackIdenticalPair = listOf(
            RawCameraInfo(
                cameraId = "4",
                facing = CameraFacing.BACK,
                pixelArrayWidth = 1600,
                pixelArrayHeight = 1200,
                sensorWidthMm = 2.8f,
                sensorHeightMm = 2.1f,
                apertures = listOf(2.4f),
                focalLengthsMm = listOf(2.2f),
            ),
            RawCameraInfo(
                cameraId = "5",
                facing = CameraFacing.BACK,
                pixelArrayWidth = 1600,
                pixelArrayHeight = 1200,
                sensorWidthMm = 2.8f,
                sensorHeightMm = 2.1f,
                apertures = listOf(2.4f),
                focalLengthsMm = listOf(2.2f),
            ),
        )
        assertEquals(
            listOf("4", "5"),
            CameraSpecCollector.countDistinctOverviewCameras(quadBackIdenticalPair).map { it.cameraId },
        )
    }

    @Test
    fun countDistinctOverviewCameras_preservesStandaloneCameraWhenPixelCountsAreUnknown() {
        val camerasWithMissingPixels = listOf(
            RawCameraInfo(
                cameraId = "1",
                facing = CameraFacing.FRONT,
                sensorWidthMm = 4.56f,
                sensorHeightMm = 3.42f,
                apertures = listOf(2.2f),
                focalLengthsMm = listOf(3.17f),
            ),
            RawCameraInfo(
                cameraId = "3",
                facing = CameraFacing.FRONT,
                sensorWidthMm = 3.78f,
                sensorHeightMm = 2.6f,
                apertures = listOf(2.2f),
                focalLengthsMm = listOf(3.17f),
            ),
        )
        assertEquals(
            listOf("1", "3"),
            CameraSpecCollector.countDistinctOverviewCameras(camerasWithMissingPixels).map { it.cameraId },
        )
    }

    @Test
    fun countDistinctOverviewCameras_doesNotCollapseIndependentExternalCameras() {
        val externalWebcams = listOf(
            RawCameraInfo(
                cameraId = "100",
                facing = CameraFacing.EXTERNAL,
                pixelArrayWidth = 3840,
                pixelArrayHeight = 2160,
                sensorWidthMm = 6.4f,
                sensorHeightMm = 3.6f,
                apertures = listOf(2.0f),
                focalLengthsMm = listOf(3.5f),
            ),
            RawCameraInfo(
                cameraId = "101",
                facing = CameraFacing.EXTERNAL,
                pixelArrayWidth = 1920,
                pixelArrayHeight = 1080,
                sensorWidthMm = 4.8f,
                sensorHeightMm = 2.7f,
                apertures = listOf(2.0f),
                focalLengthsMm = listOf(3.5f),
            ),
        )
        assertEquals(
            listOf("100", "101"),
            CameraSpecCollector.countDistinctOverviewCameras(externalWebcams).map { it.cameraId },
        )
    }
}
