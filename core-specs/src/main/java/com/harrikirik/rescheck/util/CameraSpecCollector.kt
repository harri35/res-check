package com.harrikirik.rescheck.util

import android.content.Context
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.model.PhysicalCameraLensDetail
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Collects zero-permission Camera2 sensor, lens, resolution, hardware level, capability, and
 * extension metadata across Android form factors.
 *
 * Probing uses Binder IPC (`CameraManager`) and is cached in-memory with a generation guard so
 * window resizes never drop frames and stale overlapping probes cannot overwrite newer snapshots.
 */
object CameraSpecCollector {

    private const val PIXELS_PER_MEGAPIXEL = 1_000_000.0
    private const val FULL_FRAME_35MM_DIAGONAL_MM = 43.266615
    private const val MIN_VALID_35MM_EQ = 5
    private const val MAX_VALID_35MM_EQ = 1000
    private const val MIN_SIGNIFICANT_ZOOM = 1.05f
    private const val MAX_SIGNIFICANT_ZOOM_OUT = 0.95f
    private const val NEAR_INTEGER_EPSILON = 0.05
    private const val FPS_SNAP_TOLERANCE = 2
    private const val MIN_HIGH_SPEED_FPS = 60
    private const val MIN_VALID_MP = 0.1
    private const val DOUBLE_ZERO_SUFFIX_LEN = 3
    private const val MIN_VIDEO_ASPECT_RATIO = 1.65
    private const val MAX_VIDEO_ASPECT_RATIO = 1.95

    private const val FPS_24 = 24
    private const val FPS_25 = 25
    private const val FPS_30 = 30
    private const val FPS_50 = 50
    private const val FPS_60 = 60
    private const val FPS_120 = 120
    private const val FPS_240 = 240
    private const val FPS_480 = 480
    private const val FPS_960 = 960

    private const val FACING_ORDER_BACK = 0
    private const val FACING_ORDER_FRONT = 1
    private const val FACING_ORDER_EXTERNAL = 2
    private const val FACING_ORDER_UNKNOWN = 3

    private const val HEIGHT_8K = 4320
    private const val WIDTH_8K = 7680
    private const val HEIGHT_4K = 2160
    private const val WIDTH_4K = 3840
    private const val HEIGHT_1440P = 1440
    private const val WIDTH_1440P = 2560
    private const val HEIGHT_1080P = 1080
    private const val WIDTH_1080P = 1920
    private const val HEIGHT_720P = 720
    private const val WIDTH_720P = 1280

    private val STANDARD_VIDEO_FPS = intArrayOf(FPS_24, FPS_25, FPS_30, FPS_50, FPS_60, FPS_120, FPS_240, FPS_480, FPS_960)

    private data class ResolutionTier(val width: Int, val height: Int, val label: String)

    private val VIDEO_RESOLUTION_TIERS = listOf(
        ResolutionTier(WIDTH_8K, HEIGHT_8K, "8K"),
        ResolutionTier(WIDTH_4K, HEIGHT_4K, "4K"),
        ResolutionTier(WIDTH_1440P, HEIGHT_1440P, "1440p"),
        ResolutionTier(WIDTH_1080P, HEIGHT_1080P, "1080p"),
        ResolutionTier(WIDTH_720P, HEIGHT_720P, "720p"),
    )

    enum class CameraFacing(val sortOrder: Int) {
        BACK(FACING_ORDER_BACK),
        FRONT(FACING_ORDER_FRONT),
        EXTERNAL(FACING_ORDER_EXTERNAL),
        UNKNOWN(FACING_ORDER_UNKNOWN),
    }

    enum class CameraHdrFormat(val label: String) {
        HLG10("HLG10"),
        HDR10("HDR10"),
        HDR10_PLUS("HDR10+"),
        DOLBY_VISION("Dolby Vision"),
    }

    enum class CameraExtension {
        NIGHT,
        HDR,
        BOKEH,
        FACE_RETOUCH,
        AUTO,
    }

    data class RawPhysicalLensInfo(
        val cameraId: String,
        val pixelArrayWidth: Int? = null,
        val pixelArrayHeight: Int? = null,
        val sensorWidthMm: Float? = null,
        val sensorHeightMm: Float? = null,
        val apertures: List<Float> = emptyList(),
        val focalLengthsMm: List<Float> = emptyList(),
        val hasOis: Boolean = false,
        val colorFilterArrangement: Int? = null,
        val isBackwardCompatible: Boolean = true,
    ) {
        internal val sensorAreaMm2: Double?
            get() = if (isValidPositiveFloatPair(sensorWidthMm, sensorHeightMm)) {
                sensorWidthMm!!.toDouble() * sensorHeightMm!!.toDouble()
            } else {
                null
            }

        internal val pixelArea: Long?
            get() = if (isValidPositiveIntPair(pixelArrayWidth, pixelArrayHeight)) {
                pixelArrayWidth!!.toLong() * pixelArrayHeight!!.toLong()
            } else {
                null
            }
    }

    internal data class PartitionedPhysicalLenses(val primaryLenses: List<RawPhysicalLensInfo>, val subCameraIds: List<String>)

    data class RawCameraInfo(
        val cameraId: String,
        val facing: CameraFacing = CameraFacing.UNKNOWN,
        val hardwareLevel: CameraHardwareLevel = CameraHardwareLevel.UNKNOWN,
        val pixelArrayWidth: Int? = null,
        val pixelArrayHeight: Int? = null,
        val sensorWidthMm: Float? = null,
        val sensorHeightMm: Float? = null,
        val apertures: List<Float> = emptyList(),
        val focalLengthsMm: List<Float> = emptyList(),
        val maxPhotoWidth: Int? = null,
        val maxPhotoHeight: Int? = null,
        val maxVideoWidth: Int? = null,
        val maxVideoHeight: Int? = null,
        val maxVideoFps: Int? = null,
        val highSpeedVideoWidth: Int? = null,
        val highSpeedVideoHeight: Int? = null,
        val highSpeedVideoFps: Int? = null,
        val minZoom: Float? = null,
        val maxZoom: Float? = null,
        val sensorOrientationDeg: Int? = null,
        val hasFlash: Boolean = false,
        val hasOis: Boolean = false,
        val hasEis: Boolean = false,
        val supportsRaw: Boolean = false,
        val supportsManualSensor: Boolean = false,
        val supportsBurstCapture: Boolean = false,
        val supportsConstrainedHighSpeed: Boolean = false,
        val supportsDepthOutput: Boolean = false,
        val supportsMotionTracking: Boolean = false,
        val supportsUltraHighRes: Boolean = false,
        val supportsTenBitOutput: Boolean = false,
        val hdrCaptureFormats: List<CameraHdrFormat> = emptyList(),
        val isLogicalMultiCamera: Boolean = false,
        val extensions: List<CameraExtension> = emptyList(),
        val physicalLenses: List<RawPhysicalLensInfo> = emptyList(),
    ) {
        fun effectiveHasOis(): Boolean = hasOis || physicalLenses.any { it.hasOis }
    }

    data class CameraSnapshot(val cameras: List<RawCameraInfo> = emptyList(), val supportsConcurrentCapture: Boolean = false)

    private val cacheLock = Any()
    private val probeGeneration = AtomicLong(0L)

    @Volatile
    private var cached: CameraSnapshot? = null

    @Volatile
    private var cachedGeneration: Long = 0L

    fun cachedSnapshot(): CameraSnapshot? = cached

    fun clearCache() {
        synchronized(cacheLock) {
            cachedGeneration = probeGeneration.incrementAndGet()
            cached = null
        }
    }

    /**
     * Probes Android's Camera2 `CameraManager` without requesting `CAMERA` permission.
     * Safe to invoke on a background dispatcher; caches the snapshot with generation protection.
     */
    fun probe(context: Context, forceRefresh: Boolean = false): CameraSnapshot {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val generation = probeGeneration.incrementAndGet()
        val snapshot = runCatching { CameraPlatformProbe.probeCameras(context) }
            .onFailure { Timber.w(it, "CameraSpecCollector -> probeCameras failed") }
            .getOrDefault(CameraSnapshot())
        return synchronized(cacheLock) {
            if (generation >= cachedGeneration) {
                cached = snapshot
                cachedGeneration = generation
                snapshot
            } else {
                cached ?: snapshot
            }
        }
    }

    fun buildEntries(context: Context, snapshot: CameraSnapshot): List<SpecEntry> {
        if (snapshot.cameras.isEmpty()) return emptyList()
        val section = context.getString(R.string.text_cameras)
        val sortedCameras = sortCameras(snapshot.cameras)
        val cameraEntryIds = sortedCameras.map { cameraSpecId(it.cameraId) }

        val entries = ArrayList<SpecEntry>(sortedCameras.size + 1)
        entries.add(buildOverviewEntry(context, section, sortedCameras, snapshot.supportsConcurrentCapture, cameraEntryIds))
        sortedCameras.forEach { camera ->
            entries.add(buildCameraEntry(context, section, camera, cameraEntryIds))
        }
        return entries
    }

    internal fun sortCameras(cameras: List<RawCameraInfo>): List<RawCameraInfo> =
        cameras.sortedWith(
            compareBy<RawCameraInfo> { it.facing.sortOrder }
                .thenBy { it.cameraId.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.cameraId },
        )

    internal fun cameraSpecId(cameraId: String): String = "camera_id_$cameraId"

    internal fun formatMegapixels(width: Int?, height: Int?): String? {
        if (!isValidPositiveIntPair(width, height)) return null
        val mp = (width!!.toLong() * height!!.toLong()) / PIXELS_PER_MEGAPIXEL
        if (mp < MIN_VALID_MP) return null
        val roundedInt = mp.roundToInt()
        val formatted = if (abs(mp - roundedInt) < NEAR_INTEGER_EPSILON) {
            roundedInt.toString()
        } else {
            String.format(Locale.ROOT, "%.1f", mp)
        }
        return "$formatted MP"
    }

    internal fun compute35mmEquivalentMm(
        focalLengthMm: Float,
        sensorWidthMm: Float?,
        sensorHeightMm: Float?,
    ): Int? {
        if (focalLengthMm <= 0f || !isValidPositiveFloatPair(sensorWidthMm, sensorHeightMm)) return null
        val sensorDiag = hypot(sensorWidthMm!!.toDouble(), sensorHeightMm!!.toDouble())
        if (sensorDiag <= 0.0) return null
        val eq = ((FULL_FRAME_35MM_DIAGONAL_MM / sensorDiag) * focalLengthMm.toDouble()).roundToInt()
        return eq.takeIf { it in MIN_VALID_35MM_EQ..MAX_VALID_35MM_EQ }
    }

    internal fun formatApertures(apertures: List<Float>, isMultiLensLogical: Boolean = false): String? {
        val valid = apertures.filter { it > 0f }.sorted().distinctBy { formatApertureValue(it) }
        if (valid.isEmpty()) return null
        return when {
            valid.size == 1 -> "f/${formatApertureValue(valid.first())}"
            isMultiLensLogical -> valid.joinToString(" / ") { "f/${formatApertureValue(it)}" }
            else -> "f/${formatApertureValue(valid.first())} – f/${formatApertureValue(valid.last())}"
        }
    }

    internal fun formatFocalLengths(
        focalLengthsMm: List<Float>,
        sensorWidthMm: Float?,
        sensorHeightMm: Float?,
        eqSuffix: String = "eq.",
    ): String? {
        val valid = focalLengthsMm.filter { it > 0f }.sorted().distinctBy { formatDecimal1(it) }
        if (valid.isEmpty()) return null
        return if (valid.size == 1) {
            val focal = valid.first()
            val eqMm = compute35mmEquivalentMm(focal, sensorWidthMm, sensorHeightMm)
            val base = "${formatDecimal1(focal)} mm"
            if (eqMm != null) "$base ($eqMm mm $eqSuffix)" else base
        } else {
            "${formatDecimal1(valid.first())} – ${formatDecimal1(valid.last())} mm"
        }
    }

    internal fun formatShortFocalForSummary(
        focalLengthsMm: List<Float>,
        sensorWidthMm: Float?,
        sensorHeightMm: Float?,
        eqSuffix: String = "eq.",
    ): String? {
        val valid = focalLengthsMm.filter { it > 0f }.sorted().distinctBy { formatDecimal1(it) }
        if (valid.isEmpty()) return null
        if (valid.size == 1) {
            val focal = valid.first()
            val eqMm = compute35mmEquivalentMm(focal, sensorWidthMm, sensorHeightMm)
            return if (eqMm != null) "$eqMm mm $eqSuffix" else "${formatDecimal1(focal)} mm"
        }
        return "${formatDecimal1(valid.first())} – ${formatDecimal1(valid.last())} mm"
    }

    internal fun formatSensorSizeMm(widthMm: Float?, heightMm: Float?): String? {
        if (!isValidPositiveFloatPair(widthMm, heightMm)) return null
        return "${formatDecimal1(widthMm!!)} × ${formatDecimal1(heightMm!!)} mm"
    }

    internal fun formatDimensionsPx(width: Int?, height: Int?): String? {
        if (!isValidPositiveIntPair(width, height)) return null
        return "$width × $height"
    }

    internal fun normalizeVideoFps(rawFps: Int): Int {
        if (rawFps in STANDARD_VIDEO_FPS) return rawFps
        for (standard in STANDARD_VIDEO_FPS) {
            if (abs(rawFps - standard) <= FPS_SNAP_TOLERANCE) return standard
        }
        return rawFps
    }

    internal fun isStandardVideoAspect(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val longSide = maxOf(width, height).toDouble()
        val shortSide = minOf(width, height).toDouble()
        val ratio = longSide / shortSide
        return ratio in MIN_VIDEO_ASPECT_RATIO..MAX_VIDEO_ASPECT_RATIO
    }

    internal fun formatVideoResolutionFps(width: Int?, height: Int?, fps: Int?): String? {
        if (!isValidPositiveIntPair(width, height)) return null
        val w = width!!
        val h = height!!
        val longSide = maxOf(w, h)
        val shortSide = minOf(w, h)
        val resLabel = if (isStandardVideoAspect(w, h)) {
            VIDEO_RESOLUTION_TIERS
                .firstOrNull { longSide >= it.width && shortSide >= it.height }
                ?.label
                ?: "$w×$h"
        } else {
            "$w×$h"
        }
        return if (fps != null && fps > 0) "$resLabel ${fps}fps" else resLabel
    }

    internal fun formatZoomRange(minZoom: Float?, maxZoom: Float?, upToFormat: (String) -> String): String? {
        if (maxZoom == null || maxZoom <= 0f) return null
        val hasValidRange = minZoom != null && minZoom > 0f && minZoom < maxZoom
        val hasZoomOut = hasValidRange && minZoom <= MAX_SIGNIFICANT_ZOOM_OUT
        if (!hasZoomOut && maxZoom < MIN_SIGNIFICANT_ZOOM) return null
        val maxFormatted = "${formatTrimmedZoom(maxZoom)}×"
        return if (hasValidRange) {
            "${formatTrimmedZoom(minZoom)}× – $maxFormatted"
        } else {
            upToFormat(maxFormatted)
        }
    }

    private fun isValidPositiveIntPair(first: Int?, second: Int?): Boolean =
        first != null && second != null && first > 0 && second > 0

    private fun isValidPositiveFloatPair(first: Float?, second: Float?): Boolean =
        first != null && second != null && first > 0f && second > 0f

    internal fun partitionPhysicalLenses(lenses: List<RawPhysicalLensInfo>): PartitionedPhysicalLenses =
        CameraLensDeduplicator.partitionPhysicalLenses(lenses)

    internal fun countDistinctOverviewCameras(cameras: List<RawCameraInfo>): List<RawCameraInfo> =
        CameraLensDeduplicator.countDistinctOverviewCameras(cameras)

    private fun buildOverviewEntry(
        context: Context,
        section: String,
        cameras: List<RawCameraInfo>,
        supportsConcurrentCapture: Boolean,
        cameraEntryIds: List<String>,
    ): SpecEntry {
        val counted = countDistinctOverviewCameras(cameras)
        val backCount = counted.count { it.facing == CameraFacing.BACK }
        val frontCount = counted.count { it.facing == CameraFacing.FRONT }
        val externalCount = counted.count { it.facing == CameraFacing.EXTERNAL }
        val facingSummary = buildList {
            if (backCount > 0) add(context.getString(R.string.camera_count_facing, backCount, facingLabel(context, CameraFacing.BACK)))
            if (frontCount > 0) add(context.getString(R.string.camera_count_facing, frontCount, facingLabel(context, CameraFacing.FRONT)))
            if (externalCount > 0) {
                add(context.getString(R.string.camera_count_facing, externalCount, facingLabel(context, CameraFacing.EXTERNAL)))
            }
        }
        val highestLevel = cameras.maxByOrNull { it.hardwareLevel.rank }?.hardwareLevel
            ?.takeIf { it != CameraHardwareLevel.UNKNOWN }

        val countLabel = context.resources.getQuantityString(R.plurals.camera_count, counted.size, counted.size)
        val countWithFacing = if (facingSummary.isNotEmpty()) {
            "$countLabel (${facingSummary.joinToString(", ")})"
        } else {
            countLabel
        }
        val value = listOfNotNull(
            countWithFacing,
            highestLevel?.let { context.getString(R.string.camera_up_to_level, it.label) },
        ).joinToString(" · ")

        val chips = buildOverviewChips(context, cameras, counted.size, highestLevel, supportsConcurrentCapture)
        return SpecEntry(
            id = "camera_overview",
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = context.getString(R.string.text_camera_overview),
            value = value,
            description = context.getString(R.string.desc_camera_overview),
            apiReference = "CameraManager.getCameraIdList() · getCameraCharacteristics() · concurrentCameraIds",
            developerTip = context.getString(R.string.tip_camera_zero_permission),
            visualKind = if (chips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
            chipValues = chips,
            relatedIds = cameraEntryIds,
        )
    }

    private fun buildOverviewChips(
        context: Context,
        cameras: List<RawCameraInfo>,
        distinctCount: Int,
        highestLevel: CameraHardwareLevel?,
        supportsConcurrentCapture: Boolean,
    ): List<String> = buildList {
        highestLevel?.let { add(it.label) }
        if (cameras.size > distinctCount) {
            add(context.resources.getQuantityString(R.plurals.camera_chip_camera2_ids, cameras.size, cameras.size))
        }
        val hasMultiLens = cameras.any { partitionPhysicalLenses(it.physicalLenses).primaryLenses.size > 1 }
        if (hasMultiLens) {
            add(context.getString(R.string.camera_chip_multi_camera))
        }
        if (cameras.any { it.supportsRaw }) add(context.getString(R.string.camera_cap_raw))
        if (cameras.any { it.effectiveHasOis() }) add(context.getString(R.string.camera_cap_ois))
        if (cameras.any { it.supportsTenBitOutput || it.hdrCaptureFormats.isNotEmpty() }) {
            add(context.getString(R.string.camera_cap_10bit_hdr))
        }
        if (supportsConcurrentCapture) {
            add(context.getString(R.string.camera_cap_concurrent))
        }
        val allExtensions = cameras.flatMap { it.extensions }.distinct()
        allExtensions.forEach { ext -> add(extensionLabel(context, ext)) }
    }

    private fun buildCameraEntry(
        context: Context,
        section: String,
        camera: RawCameraInfo,
        allCameraEntryIds: List<String>,
    ): SpecEntry {
        val id = cameraSpecId(camera.cameraId)
        val eqSuffix = context.getString(R.string.camera_focal_eq_short)
        val partitioned = partitionPhysicalLenses(camera.physicalLenses)
        val promotedLens = resolvePromotedSingleLens(camera, partitioned)
        val detail = buildCameraDetail(context, camera, partitioned, promotedLens, eqSuffix)
        val focalSource = promotedLens?.focalLengthsMm?.takeIf { it.isNotEmpty() } ?: camera.focalLengthsMm
        val sensorW = promotedLens?.sensorWidthMm ?: camera.sensorWidthMm
        val sensorH = promotedLens?.sensorHeightMm ?: camera.sensorHeightMm
        val shortFocal = formatShortFocalForSummary(focalSource, sensorW, sensorH, eqSuffix)
        val value = buildCameraSummaryValue(context, camera, detail, shortFocal)
        val searchableChips = buildList {
            if (camera.hardwareLevel != CameraHardwareLevel.UNKNOWN) add(camera.hardwareLevel.label)
            detail.maxVideoSizeLabel?.let { add(it) }
            addAll(detail.capabilityChips)
            addAll(detail.extensionChips)
        }.distinct()
        val related = buildList {
            add("camera_overview")
            addAll(allCameraEntryIds.filter { it != id })
            if (camera.supportsTenBitOutput || camera.hdrCaptureFormats.isNotEmpty()) {
                add("display_0_hdr")
                add("video_hdr_playback")
            }
        }

        return SpecEntry(
            id = id,
            categoryType = SpecCategoryType.HARDWARE,
            sectionTitle = section,
            key = resolveCameraTitle(context, camera),
            value = value,
            description = context.getString(R.string.desc_camera_sensor),
            apiReference = "CameraManager.getCameraCharacteristics(\"${camera.cameraId}\") · " +
                "INFO_SUPPORTED_HARDWARE_LEVEL · SCALER_STREAM_CONFIGURATION_MAP",
            developerTip = resolveHardwareLevelTip(context, camera.hardwareLevel),
            visualKind = SpecVisualKind.CAMERA_SENSOR,
            chipValues = searchableChips,
            cameraDetail = detail,
            relatedIds = related,
        )
    }

    internal fun resolvePromotedSingleLens(
        camera: RawCameraInfo,
        partitioned: PartitionedPhysicalLenses,
    ): RawPhysicalLensInfo? {
        if (partitioned.primaryLenses.size != 1 || partitioned.subCameraIds.isEmpty()) return null
        val soleLens = partitioned.primaryLenses.first()
        val lensPixels = soleLens.pixelArea ?: return null
        val cameraPixels = if (isValidPositiveIntPair(camera.pixelArrayWidth, camera.pixelArrayHeight)) {
            camera.pixelArrayWidth!!.toLong() * camera.pixelArrayHeight!!.toLong()
        } else {
            0L
        }
        return soleLens.takeIf { lensPixels > cameraPixels }
    }

    private fun buildCameraDetail(
        context: Context,
        camera: RawCameraInfo,
        partitioned: PartitionedPhysicalLenses,
        promotedLens: RawPhysicalLensInfo?,
        eqSuffix: String,
    ): CameraDetail {
        val mpLabel = promotedLens?.let { formatMegapixels(it.pixelArrayWidth, it.pixelArrayHeight) }
            ?: formatMegapixels(camera.pixelArrayWidth, camera.pixelArrayHeight)
            ?: formatMegapixels(camera.maxPhotoWidth, camera.maxPhotoHeight)
        val sensorWidth = promotedLens?.sensorWidthMm ?: camera.sensorWidthMm
        val sensorHeight = promotedLens?.sensorHeightMm ?: camera.sensorHeightMm
        val focals = promotedLens?.focalLengthsMm?.takeIf { it.isNotEmpty() } ?: camera.focalLengthsMm
        val slowMoLabel = camera.highSpeedVideoFps?.takeIf { it >= MIN_HIGH_SPEED_FPS }?.let {
            formatVideoResolutionFps(camera.highSpeedVideoWidth, camera.highSpeedVideoHeight, it)
        }
        val zoomLabel = formatZoomRange(camera.minZoom, camera.maxZoom) { maxStr ->
            context.getString(R.string.camera_zoom_up_to, maxStr)
        }
        val physicalDetails = partitioned.primaryLenses.map { lens ->
            PhysicalCameraLensDetail(
                cameraId = lens.cameraId,
                megapixelsLabel = formatMegapixels(lens.pixelArrayWidth, lens.pixelArrayHeight),
                apertureLabel = formatApertures(lens.apertures),
                focalLengthLabel = formatFocalLengths(lens.focalLengthsMm, lens.sensorWidthMm, lens.sensorHeightMm, eqSuffix),
                sensorSizeLabel = formatSensorSizeMm(lens.sensorWidthMm, lens.sensorHeightMm),
                hasOis = lens.hasOis,
            )
        }
        val isMultiLensLogical = camera.isLogicalMultiCamera && physicalDetails.size > 1
        return CameraDetail(
            cameraId = camera.cameraId,
            facingLabel = facingLabel(context, camera.facing),
            hardwareLevel = camera.hardwareLevel,
            isLogicalMultiCamera = camera.isLogicalMultiCamera,
            supportsRaw = camera.supportsRaw,
            hasOis = camera.effectiveHasOis(),
            supportsTenBitHdr = camera.supportsTenBitOutput || camera.hdrCaptureFormats.isNotEmpty(),
            megapixelsLabel = mpLabel,
            sensorSizeLabel = formatSensorSizeMm(sensorWidth, sensorHeight),
            apertureLabel = formatApertures(camera.apertures, isMultiLensLogical = isMultiLensLogical),
            focalLengthLabel = formatFocalLengths(focals, sensorWidth, sensorHeight, eqSuffix),
            maxPhotoSizeLabel = formatDimensionsPx(camera.maxPhotoWidth, camera.maxPhotoHeight),
            maxVideoSizeLabel = formatVideoResolutionFps(camera.maxVideoWidth, camera.maxVideoHeight, camera.maxVideoFps),
            highSpeedVideoLabel = slowMoLabel,
            zoomRangeLabel = zoomLabel,
            sensorOrientationDeg = camera.sensorOrientationDeg,
            capabilityChips = buildCapabilityChips(context, camera),
            extensionChips = camera.extensions.map { extensionLabel(context, it) },
            physicalLenses = physicalDetails,
            croppedSubCameraIds = partitioned.subCameraIds,
        )
    }

    private fun buildCameraSummaryValue(
        context: Context,
        camera: RawCameraInfo,
        detail: CameraDetail,
        shortFocal: String?,
    ): String {
        val summaryParts = buildList {
            detail.megapixelsLabel?.let { add(it) }
            val summaryAperture = if (detail.isLogicalMultiCamera && detail.physicalLenses.size > 1) {
                camera.apertures.filter { it > 0f }.minOrNull()?.let { formatApertures(listOf(it)) }
            } else {
                detail.apertureLabel
            }
            summaryAperture?.let { add(it) }
            if (detail.physicalLenses.size > 1) {
                val lensCount = detail.physicalLenses.size
                add(context.resources.getQuantityString(R.plurals.camera_lenses_count, lensCount, lensCount))
            } else {
                shortFocal?.let { add(it) }
            }
            if (camera.hardwareLevel != CameraHardwareLevel.UNKNOWN) {
                add(camera.hardwareLevel.label)
            }
        }
        return summaryParts.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: detail.facingLabel
    }

    private fun resolveCameraTitle(context: Context, camera: RawCameraInfo): String = when {
        camera.isLogicalMultiCamera && camera.facing == CameraFacing.BACK ->
            context.getString(R.string.text_camera_back_logical, camera.cameraId)
        camera.isLogicalMultiCamera && camera.facing == CameraFacing.FRONT ->
            context.getString(R.string.text_camera_front_logical, camera.cameraId)
        camera.facing == CameraFacing.BACK ->
            context.getString(R.string.text_camera_back, camera.cameraId)
        camera.facing == CameraFacing.FRONT ->
            context.getString(R.string.text_camera_front, camera.cameraId)
        camera.facing == CameraFacing.EXTERNAL ->
            context.getString(R.string.text_camera_external, camera.cameraId)
        else ->
            context.getString(R.string.text_camera_generic, camera.cameraId)
    }

    private fun buildCapabilityChips(context: Context, camera: RawCameraInfo): List<String> = buildList {
        if (camera.supportsRaw) add(context.getString(R.string.camera_cap_raw))
        if (camera.effectiveHasOis()) add(context.getString(R.string.camera_cap_ois))
        if (camera.hasEis) add(context.getString(R.string.camera_cap_eis))
        if (camera.hdrCaptureFormats.isNotEmpty()) {
            val formats = camera.hdrCaptureFormats.joinToString(", ") { it.label }
            add(context.getString(R.string.camera_cap_10bit_hdr_formats, formats))
        } else if (camera.supportsTenBitOutput) {
            add(context.getString(R.string.camera_cap_10bit_hdr))
        }
        if (camera.hasFlash) add(context.getString(R.string.camera_cap_flash))
        if (camera.supportsManualSensor) add(context.getString(R.string.camera_cap_manual))
        if (camera.supportsBurstCapture) add(context.getString(R.string.camera_cap_burst))
        if (camera.supportsUltraHighRes) add(context.getString(R.string.camera_cap_ultra_high_res))
        if (camera.supportsDepthOutput) add(context.getString(R.string.camera_cap_depth))
        if (camera.supportsMotionTracking) add(context.getString(R.string.camera_cap_motion_tracking))
    }

    private fun resolveHardwareLevelTip(context: Context, level: CameraHardwareLevel): String? = when (level) {
        CameraHardwareLevel.LEVEL_3 -> context.getString(R.string.tip_camera_level_3)
        CameraHardwareLevel.FULL -> context.getString(R.string.tip_camera_level_full)
        CameraHardwareLevel.LIMITED -> context.getString(R.string.tip_camera_level_limited)
        CameraHardwareLevel.LEGACY -> context.getString(R.string.tip_camera_level_legacy)
        CameraHardwareLevel.EXTERNAL -> context.getString(R.string.tip_camera_level_external)
        CameraHardwareLevel.UNKNOWN -> null
    }

    private fun facingLabel(context: Context, facing: CameraFacing): String = when (facing) {
        CameraFacing.BACK -> context.getString(R.string.camera_facing_back)
        CameraFacing.FRONT -> context.getString(R.string.camera_facing_front)
        CameraFacing.EXTERNAL -> context.getString(R.string.camera_facing_external)
        CameraFacing.UNKNOWN -> context.getString(R.string.camera_facing_unknown)
    }

    private fun extensionLabel(context: Context, extension: CameraExtension): String = when (extension) {
        CameraExtension.NIGHT -> context.getString(R.string.camera_ext_night)
        CameraExtension.HDR -> context.getString(R.string.camera_ext_hdr)
        CameraExtension.BOKEH -> context.getString(R.string.camera_ext_bokeh)
        CameraExtension.FACE_RETOUCH -> context.getString(R.string.camera_ext_face_retouch)
        CameraExtension.AUTO -> context.getString(R.string.camera_ext_auto)
    }

    private fun formatDecimal1(value: Float): String {
        val roundedInt = value.roundToInt()
        return if (abs(value - roundedInt) < NEAR_INTEGER_EPSILON) {
            roundedInt.toString()
        } else {
            String.format(Locale.ROOT, "%.1f", value)
        }
    }

    private fun formatApertureValue(value: Float): String {
        val formatted2 = String.format(Locale.ROOT, "%.2f", value)
        return when {
            formatted2.endsWith("00") -> formatted2.dropLast(DOUBLE_ZERO_SUFFIX_LEN)
            formatted2.endsWith("0") -> formatted2.dropLast(1)
            else -> formatted2
        }
    }

    private fun formatTrimmedZoom(value: Float): String {
        val roundedInt = value.roundToInt()
        return if (abs(value - roundedInt) < NEAR_INTEGER_EPSILON) {
            roundedInt.toString()
        } else {
            String.format(Locale.ROOT, "%.1f", value)
        }
    }
}

private object CameraLensDeduplicator {

    private const val CROP_SENSOR_AREA_RATIO = 0.95
    private const val FOCAL_KEY_SCALE = 10.0
    private const val APERTURE_KEY_SCALE = 100.0

    private data class OpticalGroupKey(val focalDeciMm: Int, val apertureCenti: Int, val colorFilter: Int?)

    private data class StandaloneOpticalGroupKey(val facing: CameraSpecCollector.CameraFacing, val focalDeciMm: Int, val apertureCenti: Int)

    fun partitionPhysicalLenses(
        lenses: List<CameraSpecCollector.RawPhysicalLensInfo>,
    ): CameraSpecCollector.PartitionedPhysicalLenses {
        if (lenses.isEmpty()) return CameraSpecCollector.PartitionedPhysicalLenses(emptyList(), emptyList())
        val maxAreaByKey = buildMaxSensorAreaByKey(lenses)
        val primary = ArrayList<CameraSpecCollector.RawPhysicalLensInfo>(lenses.size)
        val subIds = ArrayList<String>()
        val collapsedMaxPixelsByKey = HashMap<OpticalGroupKey, Pair<Int, Int>>()
        for (lens in lenses) {
            if (isCroppedOrAuxSubCamera(lens, maxAreaByKey)) {
                subIds.add(lens.cameraId)
                recordCollapsedPixelResolution(lens, collapsedMaxPixelsByKey)
            } else {
                primary.add(lens)
            }
        }
        val upgradedPrimary = if (collapsedMaxPixelsByKey.isEmpty()) {
            primary
        } else {
            val primaryCountByKey = primary.groupingBy(::opticalGroupKey).eachCount()
            val uniqueGroupPixels = collapsedMaxPixelsByKey.filterKeys { primaryCountByKey[it] == 1 }
            primary.map { upgradePrimaryLensResolution(it, uniqueGroupPixels) }
        }
        return CameraSpecCollector.PartitionedPhysicalLenses(primaryLenses = upgradedPrimary, subCameraIds = subIds)
    }

    private fun buildMaxSensorAreaByKey(
        lenses: List<CameraSpecCollector.RawPhysicalLensInfo>,
    ): Map<OpticalGroupKey, Double> {
        val maxAreaByKey = HashMap<OpticalGroupKey, Double>()
        for (lens in lenses) {
            if (!lens.isBackwardCompatible) continue
            val key = opticalGroupKey(lens) ?: continue
            val area = lens.sensorAreaMm2 ?: continue
            val existing = maxAreaByKey[key]
            if (existing == null || area > existing) {
                maxAreaByKey[key] = area
            }
        }
        return maxAreaByKey
    }

    private fun recordCollapsedPixelResolution(
        lens: CameraSpecCollector.RawPhysicalLensInfo,
        maxPixelsByKey: MutableMap<OpticalGroupKey, Pair<Int, Int>>,
    ) {
        if (!lens.isBackwardCompatible) return
        val key = opticalGroupKey(lens) ?: return
        val width = lens.pixelArrayWidth
        val height = lens.pixelArrayHeight
        val pixelArea = lens.pixelArea
        if (width != null && height != null && pixelArea != null) {
            val existingArea = maxPixelsByKey[key]?.let { it.first.toLong() * it.second.toLong() }
            if (existingArea == null || pixelArea > existingArea) {
                maxPixelsByKey[key] = width to height
            }
        }
    }

    private fun upgradePrimaryLensResolution(
        lens: CameraSpecCollector.RawPhysicalLensInfo,
        collapsedMaxPixelsByKey: Map<OpticalGroupKey, Pair<Int, Int>>,
    ): CameraSpecCollector.RawPhysicalLensInfo {
        val currentArea = if (lens.sensorAreaMm2 != null) lens.pixelArea else null
        val key = if (currentArea != null) opticalGroupKey(lens) else null
        val maxDims = key?.let { collapsedMaxPixelsByKey[it] } ?: return lens
        val maxArea = maxDims.first.toLong() * maxDims.second.toLong()
        return if (currentArea != null && maxArea > currentArea) {
            lens.copy(pixelArrayWidth = maxDims.first, pixelArrayHeight = maxDims.second)
        } else {
            lens
        }
    }

    fun countDistinctOverviewCameras(
        cameras: List<CameraSpecCollector.RawCameraInfo>,
    ): List<CameraSpecCollector.RawCameraInfo> {
        val topLevelIds = cameras.map { it.cameraId }.toSet()
        val withoutRedundantLogical = cameras.filterNot { camera ->
            if (!camera.isLogicalMultiCamera) return@filterNot false
            val primaryLenses = partitionPhysicalLenses(camera.physicalLenses).primaryLenses
            primaryLenses.isNotEmpty() && primaryLenses.all { it.cameraId in topLevelIds }
        }
        val maxMetricsByKey = buildStandaloneMaxMetrics(withoutRedundantLogical)
        return withoutRedundantLogical.filterNot { isStandaloneCroppedDuplicate(it, maxMetricsByKey) }
    }

    private fun isCroppedOrAuxSubCamera(
        lens: CameraSpecCollector.RawPhysicalLensInfo,
        maxAreaByKey: Map<OpticalGroupKey, Double>,
    ): Boolean {
        if (!lens.isBackwardCompatible) return true
        val key = opticalGroupKey(lens) ?: return false
        val area = lens.sensorAreaMm2 ?: return false
        val maxArea = maxAreaByKey[key] ?: return false
        return area < maxArea * CROP_SENSOR_AREA_RATIO
    }

    private fun opticalGroupKey(lens: CameraSpecCollector.RawPhysicalLensInfo): OpticalGroupKey? {
        val focals = lens.focalLengthsMm.filter { it > 0f }
        val apertures = lens.apertures.filter { it > 0f }
        if (focals.size != 1 || apertures.size != 1) return null
        return OpticalGroupKey(
            focalDeciMm = (focals.first().toDouble() * FOCAL_KEY_SCALE).roundToInt(),
            apertureCenti = (apertures.first().toDouble() * APERTURE_KEY_SCALE).roundToInt(),
            colorFilter = lens.colorFilterArrangement,
        )
    }

    private fun buildStandaloneMaxMetrics(
        cameras: List<CameraSpecCollector.RawCameraInfo>,
    ): Map<StandaloneOpticalGroupKey, Pair<Double, Long?>> {
        val maxMetricsByKey = HashMap<StandaloneOpticalGroupKey, Pair<Double, Long?>>()
        for (camera in cameras) {
            if (camera.isLogicalMultiCamera) continue
            val key = standaloneOpticalGroupKey(camera) ?: continue
            val area = cameraSensorAreaMm2(camera) ?: continue
            val existing = maxMetricsByKey[key]
            if (existing == null || area > existing.first) {
                maxMetricsByKey[key] = area to cameraPixelArea(camera)
            }
        }
        return maxMetricsByKey
    }

    private fun isStandaloneCroppedDuplicate(
        camera: CameraSpecCollector.RawCameraInfo,
        maxMetricsByKey: Map<StandaloneOpticalGroupKey, Pair<Double, Long?>>,
    ): Boolean {
        if (camera.isLogicalMultiCamera) return false
        val key = standaloneOpticalGroupKey(camera) ?: return false
        val area = cameraSensorAreaMm2(camera) ?: return false
        val (maxArea, maxPixels) = maxMetricsByKey[key] ?: return false
        val pixels = cameraPixelArea(camera)
        val hasLowerPixelCount = pixels != null && maxPixels != null && pixels < maxPixels
        return area < maxArea * CROP_SENSOR_AREA_RATIO && hasLowerPixelCount
    }

    private fun standaloneOpticalGroupKey(camera: CameraSpecCollector.RawCameraInfo): StandaloneOpticalGroupKey? {
        val facing = camera.facing
        val isBuiltIn = facing == CameraSpecCollector.CameraFacing.BACK ||
            facing == CameraSpecCollector.CameraFacing.FRONT
        if (!isBuiltIn) return null
        val focals = camera.focalLengthsMm.filter { it > 0f }
        val apertures = camera.apertures.filter { it > 0f }
        if (focals.size != 1 || apertures.size != 1) return null
        return StandaloneOpticalGroupKey(
            facing = facing,
            focalDeciMm = (focals.first().toDouble() * FOCAL_KEY_SCALE).roundToInt(),
            apertureCenti = (apertures.first().toDouble() * APERTURE_KEY_SCALE).roundToInt(),
        )
    }

    private fun cameraSensorAreaMm2(camera: CameraSpecCollector.RawCameraInfo): Double? {
        val w = camera.sensorWidthMm ?: return null
        val h = camera.sensorHeightMm ?: return null
        return if (w > 0f && h > 0f) w.toDouble() * h.toDouble() else null
    }

    private fun cameraPixelArea(camera: CameraSpecCollector.RawCameraInfo): Long? {
        val w = camera.pixelArrayWidth ?: return null
        val h = camera.pixelArrayHeight ?: return null
        return if (w > 0 && h > 0) w.toLong() * h.toLong() else null
    }
}
