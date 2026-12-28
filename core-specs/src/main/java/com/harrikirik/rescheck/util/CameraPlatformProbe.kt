package com.harrikirik.rescheck.util

import android.content.Context
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraExtensionCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.params.DynamicRangeProfiles
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.CamcorderProfile
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import androidx.annotation.RequiresApi
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraExtension
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraFacing
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraHdrFormat
import com.harrikirik.rescheck.util.CameraSpecCollector.CameraSnapshot
import com.harrikirik.rescheck.util.CameraSpecCollector.RawCameraInfo
import com.harrikirik.rescheck.util.CameraSpecCollector.RawPhysicalLensInfo
import timber.log.Timber
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Android platform Binder IPC probe for Camera2 metadata without requiring `CAMERA` permission.
 * Separated from [CameraSpecCollector] so aggregation, optics math, and entry formatting remain
 * pure Kotlin and JVM-testable.
 */
internal object CameraPlatformProbe {

    private const val NANOS_PER_SECOND = 1_000_000_000.0
    private const val MIN_CONCURRENT_CAMERAS = 2

    private val LEGACY_CAMCORDER_QUALITIES = intArrayOf(
        CamcorderProfile.QUALITY_2160P,
        CamcorderProfile.QUALITY_1080P,
        CamcorderProfile.QUALITY_720P,
        CamcorderProfile.QUALITY_480P,
        CamcorderProfile.QUALITY_HIGH,
    )

    private data class VideoResolutionFps(val width: Int, val height: Int, val fps: Int?)

    private data class ProbedStreams(
        val maxPhoto: Size?,
        val videoSpec: VideoResolutionFps?,
        val slowMoSpec: VideoResolutionFps?,
        val hasRawSizes: Boolean,
    )

    private data class ProbedStabilization(val hasOis: Boolean, val hasEis: Boolean)

    private data class ProbedExtras(
        val isLogical: Boolean,
        val hdrFormats: List<CameraHdrFormat>,
        val extensions: List<CameraExtension>,
        val physicalLenses: List<RawPhysicalLensInfo>,
    )

    fun probeCameras(context: Context): CameraSnapshot {
        val manager = runCatching { context.getSystemService(CameraManager::class.java) }.getOrNull()
            ?: return CameraSnapshot()
        val cameraIds = runCatching { manager.cameraIdList.toList() }
            .onFailure { Timber.w(it, "CameraPlatformProbe -> cameraIdList failed") }
            .getOrDefault(emptyList())
        if (cameraIds.isEmpty()) return CameraSnapshot()

        val supportsConcurrentCapture = probeConcurrentCapture(manager)
        val cameras = cameraIds.mapNotNull { id ->
            runCatching { probeSingleCamera(manager, id) }
                .onFailure { Timber.w(it, "CameraPlatformProbe -> failed to probe camera %s", id) }
                .getOrNull()
        }
        return CameraSnapshot(
            cameras = cameras,
            supportsConcurrentCapture = supportsConcurrentCapture,
        )
    }

    private fun probeConcurrentCapture(manager: CameraManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            manager.concurrentCameraIds.any { group -> group.size >= MIN_CONCURRENT_CAMERAS }
        }.getOrDefault(false)
    }

    private fun probeSingleCamera(manager: CameraManager, cameraId: String): RawCameraInfo {
        val chars = manager.getCameraCharacteristics(cameraId)
        val restrictedKeys = readRestrictedKeys(chars)
        val caps = safeGet(chars, restrictedKeys, CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?.toSet().orEmpty()
        val activeArray = resolveLargestActiveArray(chars, restrictedKeys)
        val physicalSize = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val streams = probeStreams(cameraId, chars, restrictedKeys)
        val stabilization = probeStabilization(chars, restrictedKeys)
        val zoomRange = resolveZoomRange(chars, restrictedKeys)
        val extras = probeExtras(manager, cameraId, chars, restrictedKeys, caps)

        return RawCameraInfo(
            cameraId = cameraId,
            facing = mapFacing(safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_FACING)),
            hardwareLevel = mapHardwareLevel(
                safeGet(chars, restrictedKeys, CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL),
            ),
            pixelArrayWidth = activeArray?.width,
            pixelArrayHeight = activeArray?.height,
            sensorWidthMm = physicalSize?.width?.takeIf { it > 0f },
            sensorHeightMm = physicalSize?.height?.takeIf { it > 0f },
            apertures = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                ?.filter { it > 0f }.orEmpty(),
            focalLengthsMm = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                ?.filter { it > 0f }.orEmpty(),
            maxPhotoWidth = streams.maxPhoto?.width,
            maxPhotoHeight = streams.maxPhoto?.height,
            maxVideoWidth = streams.videoSpec?.width,
            maxVideoHeight = streams.videoSpec?.height,
            maxVideoFps = streams.videoSpec?.fps,
            highSpeedVideoWidth = streams.slowMoSpec?.width,
            highSpeedVideoHeight = streams.slowMoSpec?.height,
            highSpeedVideoFps = streams.slowMoSpec?.fps,
            minZoom = zoomRange?.first,
            maxZoom = zoomRange?.second,
            sensorOrientationDeg = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_ORIENTATION),
            hasFlash = safeGet(chars, restrictedKeys, CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
            hasOis = stabilization.hasOis,
            hasEis = stabilization.hasEis,
            supportsRaw = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW in caps && streams.hasRawSizes,
            supportsManualSensor = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps,
            supportsBurstCapture = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE in caps,
            supportsConstrainedHighSpeed = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO in caps,
            supportsDepthOutput = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT in caps,
            supportsMotionTracking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MOTION_TRACKING in caps,
            supportsUltraHighRes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_ULTRA_HIGH_RESOLUTION_SENSOR in caps,
            supportsTenBitOutput = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DYNAMIC_RANGE_TEN_BIT in caps,
            hdrCaptureFormats = extras.hdrFormats,
            isLogicalMultiCamera = extras.isLogical,
            extensions = extras.extensions,
            physicalLenses = extras.physicalLenses,
        )
    }

    private fun probeExtras(
        manager: CameraManager,
        cameraId: String,
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
        caps: Set<Int>,
    ): ProbedExtras {
        val isLogical = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA in caps
        val hdrFormats = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            probeHdrFormats(chars, restrictedKeys)
        } else {
            emptyList()
        }
        val extensions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            probeExtensions(manager, cameraId)
        } else {
            emptyList()
        }
        val physicalLenses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isLogical) {
            probePhysicalLenses(manager, cameraId, chars)
        } else {
            emptyList()
        }
        return ProbedExtras(
            isLogical = isLogical,
            hdrFormats = hdrFormats,
            extensions = extensions,
            physicalLenses = physicalLenses,
        )
    }

    private fun probeStreams(
        cameraId: String,
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
    ): ProbedStreams {
        val streamMap = safeGet(chars, restrictedKeys, CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val maxResStreamMap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeGet(chars, restrictedKeys, CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION)
        } else {
            null
        }
        val maxAeFps = safeGet(chars, restrictedKeys, CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.maxOfOrNull { it.upper }
        return ProbedStreams(
            maxPhoto = pickLargerSize(largestJpegSize(streamMap), largestJpegSize(maxResStreamMap)),
            videoSpec = resolveMaxVideoSpec(cameraId, streamMap, maxAeFps),
            slowMoSpec = resolveBestHighSpeedVideo(streamMap),
            hasRawSizes = hasRawOutputSizes(streamMap, maxResStreamMap),
        )
    }

    private fun probeStabilization(
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
    ): ProbedStabilization {
        val oisModes = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            ?.toSet().orEmpty()
        val videoStabModes = safeGet(
            chars,
            restrictedKeys,
            CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES,
        )?.toSet().orEmpty()
        val hasOis = CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON in oisModes
        val hasPreviewStab = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION in videoStabModes
        val hasEis = CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON in videoStabModes || hasPreviewStab
        return ProbedStabilization(hasOis = hasOis, hasEis = hasEis)
    }

    private fun readRestrictedKeys(chars: CameraCharacteristics): Set<CameraCharacteristics.Key<*>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptySet()
        return runCatching { chars.keysNeedingPermission.toSet() }.getOrDefault(emptySet())
    }

    private fun <T> safeGet(
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
        key: CameraCharacteristics.Key<T>,
    ): T? {
        if (key in restrictedKeys) return null
        return runCatching { chars.get(key) }.getOrNull()
    }

    private fun resolveLargestActiveArray(
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
    ): Size? {
        val activeStd = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            ?.let { Size(it.width(), it.height()) }
        val activeMaxRes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE_MAXIMUM_RESOLUTION)
                ?.let { Size(it.width(), it.height()) }
        } else {
            null
        }
        val activeBest = pickLargerSize(activeStd, activeMaxRes)
        if (activeBest != null) return activeBest

        val pixelStd = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val pixelMaxRes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE_MAXIMUM_RESOLUTION)
        } else {
            null
        }
        return pickLargerSize(pixelStd, pixelMaxRes)
    }

    private fun allOutputSizes(map: StreamConfigurationMap?, format: Int): List<Size> {
        if (map == null) return emptyList()
        val standard = runCatching { map.getOutputSizes(format)?.toList() }.getOrNull().orEmpty()
        val highRes = runCatching { map.getHighResolutionOutputSizes(format)?.toList() }.getOrNull().orEmpty()
        return standard + highRes
    }

    private fun largestJpegSize(map: StreamConfigurationMap?): Size? =
        allOutputSizes(map, ImageFormat.JPEG).maxByOrNull { sizeArea(it) }

    private fun hasRawOutputSizes(
        standardMap: StreamConfigurationMap?,
        maxResMap: StreamConfigurationMap?,
    ): Boolean = allOutputSizes(standardMap, ImageFormat.RAW_SENSOR).isNotEmpty() ||
        allOutputSizes(maxResMap, ImageFormat.RAW_SENSOR).isNotEmpty()

    private fun resolveMaxVideoSpec(
        cameraId: String,
        streamMap: StreamConfigurationMap?,
        maxAeFps: Int?,
    ): VideoResolutionFps? {
        probeCamcorderProfileMaxVideo(cameraId)?.let { return it }
        return resolveVideoSpecFromStreamMap(streamMap, maxAeFps)
    }

    private fun probeCamcorderProfileMaxVideo(cameraId: String): VideoResolutionFps? {
        val numericId = cameraId.toIntOrNull() ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            probeModernCamcorderProfiles(cameraId)
        } else {
            probeLegacyCamcorderProfiles(numericId)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun probeModernCamcorderProfiles(cameraId: String): VideoResolutionFps? {
        val qualities = intArrayOf(
            CamcorderProfile.QUALITY_8KUHD,
            CamcorderProfile.QUALITY_4KDCI,
            CamcorderProfile.QUALITY_2160P,
            CamcorderProfile.QUALITY_QHD,
            CamcorderProfile.QUALITY_1080P,
            CamcorderProfile.QUALITY_720P,
            CamcorderProfile.QUALITY_480P,
            CamcorderProfile.QUALITY_HIGH,
        )
        var best: VideoResolutionFps? = null
        for (quality in qualities) {
            val profiles = runCatching { CamcorderProfile.getAll(cameraId, quality) }.getOrNull() ?: continue
            for (video in profiles.videoProfiles) {
                if (video.width <= 0 || video.height <= 0) continue
                val fps = video.frameRate.takeIf { it > 0 }
                val candidate = VideoResolutionFps(video.width, video.height, fps)
                if (isBetterStandardVideo(candidate, best)) {
                    best = candidate
                }
            }
        }
        return best
    }

    @Suppress("DEPRECATION")
    private fun probeLegacyCamcorderProfiles(cameraIdInt: Int): VideoResolutionFps? {
        var best: VideoResolutionFps? = null
        for (quality in LEGACY_CAMCORDER_QUALITIES) {
            val supported = runCatching { CamcorderProfile.hasProfile(cameraIdInt, quality) }.getOrDefault(false)
            if (!supported) continue
            val profile = runCatching { CamcorderProfile.get(cameraIdInt, quality) }.getOrNull() ?: continue
            if (profile.videoFrameWidth <= 0 || profile.videoFrameHeight <= 0) continue
            val fps = profile.videoFrameRate.takeIf { it > 0 }
            val candidate = VideoResolutionFps(profile.videoFrameWidth, profile.videoFrameHeight, fps)
            if (isBetterStandardVideo(candidate, best)) {
                best = candidate
            }
        }
        return best
    }

    private fun isBetterStandardVideo(
        candidate: VideoResolutionFps,
        current: VideoResolutionFps?,
    ): Boolean {
        if (current == null) return true
        val candArea = candidate.width.toLong() * candidate.height.toLong()
        val currArea = current.width.toLong() * current.height.toLong()
        if (candArea != currArea) return candArea > currArea
        return (candidate.fps ?: 0) > (current.fps ?: 0)
    }

    private fun resolveVideoSpecFromStreamMap(
        streamMap: StreamConfigurationMap?,
        maxAeFps: Int?,
    ): VideoResolutionFps? {
        if (streamMap == null) return null
        val mediaRecorderSizes = runCatching {
            streamMap.getOutputSizes(MediaRecorder::class.java)?.toList()
        }.getOrNull().orEmpty()
        val (targetClass, allSizes) = if (mediaRecorderSizes.isNotEmpty()) {
            MediaRecorder::class.java to mediaRecorderSizes
        } else {
            val previewSizes = runCatching {
                streamMap.getOutputSizes(SurfaceTexture::class.java)?.toList()
            }.getOrNull().orEmpty()
            SurfaceTexture::class.java to previewSizes
        }
        val videoAspectSizes = allSizes.filter { CameraSpecCollector.isStandardVideoAspect(it.width, it.height) }
        val candidates = videoAspectSizes.ifEmpty { allSizes }
        val largest = candidates.maxByOrNull { sizeArea(it) } ?: return null
        val minDurationNs = runCatching { streamMap.getOutputMinFrameDuration(targetClass, largest) }
            .getOrDefault(0L)
        val readoutFps = if (minDurationNs > 0L) {
            (NANOS_PER_SECOND / minDurationNs.toDouble()).roundToInt()
        } else {
            null
        }
        val boundedFps = when {
            readoutFps == null -> null
            maxAeFps != null && maxAeFps > 0 -> min(readoutFps, maxAeFps)
            else -> readoutFps
        }
        return VideoResolutionFps(
            width = largest.width,
            height = largest.height,
            fps = boundedFps?.let { CameraSpecCollector.normalizeVideoFps(it) },
        )
    }

    private fun resolveBestHighSpeedVideo(streamMap: StreamConfigurationMap?): VideoResolutionFps? {
        if (streamMap == null) return null
        val sizes = runCatching { streamMap.highSpeedVideoSizes?.toList() }.getOrNull().orEmpty()
        var best: VideoResolutionFps? = null
        for (size in sizes) {
            val maxFps = runCatching {
                streamMap.getHighSpeedVideoFpsRangesFor(size)?.maxOfOrNull { it.upper }
            }.getOrNull() ?: continue
            val candidate = VideoResolutionFps(size.width, size.height, maxFps)
            if (isBetterHighSpeedVideo(candidate, best)) {
                best = candidate
            }
        }
        return best
    }

    private fun isBetterHighSpeedVideo(
        candidate: VideoResolutionFps,
        current: VideoResolutionFps?,
    ): Boolean {
        if (current == null) return true
        val candFps = candidate.fps ?: 0
        val currFps = current.fps ?: 0
        if (candFps != currFps) return candFps > currFps
        return candidate.width.toLong() * candidate.height.toLong() >
            current.width.toLong() * current.height.toLong()
    }

    private fun resolveZoomRange(
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
    ): Pair<Float?, Float?>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val range = safeGet(chars, restrictedKeys, CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            if (range != null && range.upper > 0f) {
                return range.lower to range.upper
            }
        }
        val maxDigital = safeGet(chars, restrictedKeys, CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
            ?.takeIf { it > 1.0f }
        return maxDigital?.let { null to it }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun probeHdrFormats(
        chars: CameraCharacteristics,
        restrictedKeys: Set<CameraCharacteristics.Key<*>>,
    ): List<CameraHdrFormat> {
        val profiles = safeGet(chars, restrictedKeys, CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
            ?.supportedProfiles.orEmpty()
        if (profiles.isEmpty()) return emptyList()
        val formats = LinkedHashSet<CameraHdrFormat>()
        for (profile in profiles) {
            mapDynamicRangeProfile(profile)?.let { formats.add(it) }
        }
        return formats.toList()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun mapDynamicRangeProfile(profile: Long): CameraHdrFormat? = when (profile) {
        DynamicRangeProfiles.HLG10 -> CameraHdrFormat.HLG10
        DynamicRangeProfiles.HDR10 -> CameraHdrFormat.HDR10
        DynamicRangeProfiles.HDR10_PLUS -> CameraHdrFormat.HDR10_PLUS
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_REF,
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_REF_PO,
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_OEM,
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_OEM_PO,
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_REF,
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_REF_PO,
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_OEM,
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_OEM_PO,
        -> CameraHdrFormat.DOLBY_VISION
        else -> null
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun probeExtensions(
        manager: CameraManager,
        cameraId: String,
    ): List<CameraExtension> {
        val extChars = runCatching { manager.getCameraExtensionCharacteristics(cameraId) }.getOrNull()
            ?: return emptyList()
        val supported = runCatching { extChars.supportedExtensions }.getOrDefault(emptyList())
        return supported.mapNotNull { ext ->
            when (ext) {
                CameraExtensionCharacteristics.EXTENSION_NIGHT -> CameraExtension.NIGHT
                CameraExtensionCharacteristics.EXTENSION_HDR -> CameraExtension.HDR
                CameraExtensionCharacteristics.EXTENSION_BOKEH -> CameraExtension.BOKEH
                CameraExtensionCharacteristics.EXTENSION_FACE_RETOUCH -> CameraExtension.FACE_RETOUCH
                CameraExtensionCharacteristics.EXTENSION_AUTOMATIC -> CameraExtension.AUTO
                else -> null
            }
        }.distinct()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun probePhysicalLenses(
        manager: CameraManager,
        logicalId: String,
        logicalChars: CameraCharacteristics,
    ): List<RawPhysicalLensInfo> {
        val physicalIds = runCatching { logicalChars.physicalCameraIds }
            .getOrDefault(emptySet())
            .filter { it != logicalId }
            .sortedWith(compareBy<String> { it.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it })
        if (physicalIds.isEmpty()) return emptyList()
        return physicalIds.map { physicalId ->
            runCatching { probeSinglePhysicalLens(manager, physicalId) }
                .getOrElse { RawPhysicalLensInfo(cameraId = physicalId) }
        }
    }

    private fun probeSinglePhysicalLens(
        manager: CameraManager,
        physicalId: String,
    ): RawPhysicalLensInfo {
        val chars = manager.getCameraCharacteristics(physicalId)
        val restrictedKeys = readRestrictedKeys(chars)
        val activeArray = resolveLargestActiveArray(chars, restrictedKeys)
        val physicalSize = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val apertures = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            ?.filter { it > 0f }.orEmpty()
        val focalLengths = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.filter { it > 0f }.orEmpty()
        val oisModes = safeGet(chars, restrictedKeys, CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            ?.toSet().orEmpty()
        val caps = safeGet(chars, restrictedKeys, CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?.toSet().orEmpty()
        val isBackwardCompatible = caps.isEmpty() ||
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE in caps
        val colorFilter = safeGet(chars, restrictedKeys, CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)
        return RawPhysicalLensInfo(
            cameraId = physicalId,
            pixelArrayWidth = activeArray?.width,
            pixelArrayHeight = activeArray?.height,
            sensorWidthMm = physicalSize?.width?.takeIf { it > 0f },
            sensorHeightMm = physicalSize?.height?.takeIf { it > 0f },
            apertures = apertures,
            focalLengthsMm = focalLengths,
            hasOis = CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON in oisModes,
            colorFilterArrangement = colorFilter,
            isBackwardCompatible = isBackwardCompatible,
        )
    }

    private fun mapFacing(raw: Int?): CameraFacing = when (raw) {
        CameraMetadata.LENS_FACING_BACK -> CameraFacing.BACK
        CameraMetadata.LENS_FACING_FRONT -> CameraFacing.FRONT
        CameraMetadata.LENS_FACING_EXTERNAL -> CameraFacing.EXTERNAL
        else -> CameraFacing.UNKNOWN
    }

    private fun mapHardwareLevel(raw: Int?): CameraHardwareLevel = when (raw) {
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> CameraHardwareLevel.LEVEL_3
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> CameraHardwareLevel.FULL
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> CameraHardwareLevel.LIMITED
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> CameraHardwareLevel.LEGACY
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> CameraHardwareLevel.EXTERNAL
        else -> CameraHardwareLevel.UNKNOWN
    }

    private fun pickLargerSize(first: Size?, second: Size?): Size? = when {
        first == null -> second
        second == null -> first
        sizeArea(second) > sizeArea(first) -> second
        else -> first
    }

    private fun sizeArea(size: Size): Long = size.width.toLong() * size.height.toLong()
}
