package com.harrikirik.rescheck.util

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.ImageFormat
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.display.DisplayManager
import android.media.CamcorderProfile
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaDrm
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.system.Os
import android.system.OsConstants
import android.util.Size
import android.view.Display
import android.view.RoundedCorner
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Zero-permission, read-only diagnostic report exporter combining the full enriched ResCheck report
 * with raw Android platform/HAL values for bug reports and device spec cross-checking.
 */
object QaDiagnosticsCollector {

    private const val BYTES_PER_GIB = 1024.0 * 1024.0 * 1024.0
    private const val BYTES_PER_DECIMAL_GB = 1_000_000_000.0
    private const val PIXELS_PER_MEGAPIXEL = 1_000_000.0
    private const val LARGE_MP_THRESHOLD = 10.0
    private const val HEX_RADIX = 16
    private const val DEVICE_SERIAL_ENTRY_ID = "device_serial"
    private const val DISPLAY_ENTRY_PREFIX = "display_"
    private const val DISPLAY_NAME_SUFFIX = "_name"
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    private val CAMCORDER_QUALITIES = listOf(
        CamcorderProfile.QUALITY_2160P to "2160p",
        CamcorderProfile.QUALITY_1080P to "1080p",
        CamcorderProfile.QUALITY_720P to "720p",
        CamcorderProfile.QUALITY_480P to "480p",
        CamcorderProfile.QUALITY_HIGH to "HIGH",
    )

    @Suppress("LongParameterList")
    fun buildReport(
        context: Context,
        entries: List<SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        appVersionName: String,
        buildVariant: String,
        documentTitle: String,
    ): String {
        val sanitizedEntries = sanitizeEntriesForDiagnostics(entries)
        val builder = StringBuilder()
        appendHeaderAndOverview(builder, context, sanitizedEntries, snapshot, appVersionName, buildVariant, documentTitle)
        builder.append("\n---\n\n")
        builder.append(SpecExportFormatter.toMarkdown(sanitizedEntries, documentTitle))
        builder.append("\n\n---\n\n# Raw Android Platform Diagnostics\n")
        appendBuildAndOsRaw(builder)
        appendDisplayAndWindowRaw(builder, context, snapshot)
        appendMemoryAndStorageRaw(builder, context)
        appendCamera2Raw(builder, context)
        appendMediaCodecsAndDrmRaw(builder)
        appendAudioRaw(builder, context)
        appendSensorsRaw(builder, context)
        return builder.toString().trimEnd()
    }

    internal fun sanitizeEntriesForDiagnostics(entries: List<SpecEntry>): List<SpecEntry> =
        entries.filterNot { entry ->
            entry.id == DEVICE_SERIAL_ENTRY_ID ||
                (entry.id.startsWith(DISPLAY_ENTRY_PREFIX) && entry.id.endsWith(DISPLAY_NAME_SUFFIX))
        }

    internal fun formatRawDisplayHeading(displayId: Int): String = if (displayId == Display.DEFAULT_DISPLAY) {
        "- **Display $displayId** (default):\n"
    } else {
        "- **Display $displayId**:\n"
    }

    @Suppress("LongParameterList")
    private fun appendHeaderAndOverview(
        builder: StringBuilder,
        context: Context,
        entries: List<SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        appVersionName: String,
        buildVariant: String,
        documentTitle: String,
    ) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        val conf = context.resources.configuration
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        val isWatch = WearSpecCollector.isWatchDevice(context)
        val qualifiers = DpPxConverter.buildResourceQualifiers(
            smallestWidthDp = conf.smallestScreenWidthDp,
            windowWidthDp = conf.screenWidthDp,
            windowHeightDp = conf.screenHeightDp,
            densityDpi = conf.densityDpi,
            isTelevision = isTelevision,
            isWatch = isWatch,
            isRoundScreen = conf.isScreenRound,
        )
        val highlights = runCatching { DeviceHighlightsAnalyzer.analyze(context, entries, snapshot) }.getOrNull()

        builder.append("# Diagnostic Report — ").append(documentTitle).append('\n')
        builder.append(
            "> Contains hardware & Android API diagnostics only — no personal data, accounts, or device IDs.\n\n",
        )
        builder.append("- **App version**: `v").append(appVersionName).append(" (").append(buildVariant).append(")`\n")
        builder.append("- **Exported at**: `").append(timestamp).append("`\n")
        builder.append("- **Locale**: `").append(Locale.getDefault().toLanguageTag()).append("`\n")
        builder.append("- **Resource qualifiers**: `").append(qualifiers.joinToString(", ") { it.value }).append("`\n")
        highlights?.funFact?.let { fact ->
            builder.append("- **Fun fact**: ").append(fact).append('\n')
        }
        if (highlights != null && highlights.highlights.isNotEmpty()) {
            builder.append("\n## Computed Highlights\n")
            highlights.highlights.forEach { item ->
                builder.append("- **").append(item.title).append("** (`").append(item.category.name)
                    .append("`): ").append(item.subtitle).append('\n')
            }
        }
    }

    private fun appendBuildAndOsRaw(builder: StringBuilder) {
        builder.append("\n## Raw Build & OS\n")
        builder.append("- `Build.MANUFACTURER` / `BRAND` / `MODEL`: `")
            .append(Build.MANUFACTURER).append("` / `").append(Build.BRAND).append("` / `")
            .append(Build.MODEL).append("`\n")
        builder.append("- `Build.DEVICE` / `PRODUCT` / `HARDWARE` / `BOARD`: `")
            .append(Build.DEVICE).append("` / `").append(Build.PRODUCT).append("` / `")
            .append(Build.HARDWARE).append("` / `").append(Build.BOARD).append("`\n")
        builder.append("- `Build.VERSION.SDK_INT`: `").append(Build.VERSION.SDK_INT).append('`')
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val full = Build.VERSION.SDK_INT_FULL
            val major = Build.getMajorSdkVersion(full)
            val minor = Build.getMinorSdkVersion(full)
            builder.append(" · `SDK_INT_FULL`: `").append(major).append('.').append(minor)
                .append("` (raw=").append(full).append(')')
        }
        builder.append('\n')
        builder.append("- `RELEASE` / `CODENAME` / `PREVIEW_SDK_INT`: `")
            .append(Build.VERSION.RELEASE).append("` / `").append(Build.VERSION.CODENAME)
            .append("` / `").append(Build.VERSION.PREVIEW_SDK_INT).append("`\n")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.append("- `RELEASE_OR_CODENAME`: `").append(Build.VERSION.RELEASE_OR_CODENAME).append("`\n")
        }
        builder.append("- `SECURITY_PATCH`: `").append(Build.VERSION.SECURITY_PATCH).append("`\n")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.append("- `SOC_MANUFACTURER` / `SOC_MODEL`: `").append(Build.SOC_MANUFACTURER)
                .append("` / `").append(Build.SOC_MODEL).append("`\n")
            builder.append("- `MEDIA_PERFORMANCE_CLASS`: `")
                .append(Build.VERSION.MEDIA_PERFORMANCE_CLASS).append("`\n")
        }
        builder.append("- `SUPPORTED_ABIS`: `").append(Build.SUPPORTED_ABIS.joinToString(", ")).append("`\n")
    }

    private fun appendDisplayAndWindowRaw(
        builder: StringBuilder,
        context: Context,
        snapshot: LiveEnvironmentSnapshot,
    ) {
        val conf = context.resources.configuration
        val dm = context.resources.displayMetrics
        builder.append("\n## Raw Display, Window & Metrics\n")
        builder.append("- `LiveEnvironmentSnapshot`: hostDisplayId=`").append(snapshot.hostDisplayId)
            .append("`, window=`").append(snapshot.windowWidthPx).append('×').append(snapshot.windowHeightPx)
            .append(" px` (`").append(snapshot.windowWidthDp).append('×').append(snapshot.windowHeightDp)
            .append(" dp`), usable=`").append(snapshot.usableWidthPx).append('×').append(snapshot.usableHeightPx)
            .append(" px`, posture=`").append(snapshot.foldablePosture.name)
            .append("`, displays=`").append(snapshot.displayCount).append("`\n")
        builder.append("- `Configuration`: screen=`").append(conf.screenWidthDp).append('×')
            .append(conf.screenHeightDp).append(" dp`, sw=`").append(conf.smallestScreenWidthDp)
            .append(" dp`, densityDpi=`").append(conf.densityDpi)
            .append("`, fontScale=`").append(conf.fontScale)
            .append("`, orientation=`").append(conf.orientation)
            .append("`, uiMode=`0x").append(conf.uiMode.toString(HEX_RADIX)).append("`\n")
        builder.append("- `DisplayMetrics`: `").append(dm.widthPixels).append('×').append(dm.heightPixels)
            .append(" px`, density=`").append(dm.density).append("`, densityDpi=`").append(dm.densityDpi)
            .append("`, xdpi=`").append(String.format(Locale.US, "%.2f", dm.xdpi))
            .append("`, ydpi=`").append(String.format(Locale.US, "%.2f", dm.ydpi)).append("`\n")

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        displayManager?.displays.orEmpty().forEach { display ->
            appendSingleDisplayRaw(builder, display)
        }
    }

    private fun appendSingleDisplayRaw(builder: StringBuilder, display: Display) {
        val active = display.mode
        builder.append(formatRawDisplayHeading(display.displayId))
        builder.append("  - Active mode: `").append(active.physicalWidth).append('×').append(active.physicalHeight)
            .append(" @ ").append(String.format(Locale.US, "%.2f", active.refreshRate)).append(" Hz`")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            builder.append(" · activeHdrTypes=`").append(active.supportedHdrTypes.contentToString()).append('`')
        }
        builder.append('\n')
        val modesText = display.supportedModes.joinToString(", ") { mode ->
            "${mode.physicalWidth}×${mode.physicalHeight}@${String.format(Locale.US, "%.1f", mode.refreshRate)}Hz"
        }
        builder.append("  - Supported modes (").append(display.supportedModes.size).append("): `")
            .append(modesText).append("`\n")
        @Suppress("DEPRECATION")
        val hdr = display.hdrCapabilities
        if (hdr != null) {
            @Suppress("DEPRECATION")
            val types = hdr.supportedHdrTypes.contentToString()
            builder.append("  - Display HdrCapabilities: types=`").append(types)
                .append("`, maxLum=`").append(String.format(Locale.US, "%.1f", hdr.desiredMaxLuminance))
                .append("`, maxAvgLum=`").append(String.format(Locale.US, "%.1f", hdr.desiredMaxAverageLuminance))
                .append("`, minLum=`").append(String.format(Locale.US, "%.3f", hdr.desiredMinLuminance))
                .append("`\n")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.append("  - isWideColorGamut: `").append(display.isWideColorGamut).append("`\n")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val corners = listOf(
                "TL" to display.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius,
                "TR" to display.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius,
                "BR" to display.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius,
                "BL" to display.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius,
            ).joinToString(", ") { (pos, radius) -> "$pos=${radius ?: 0}px" }
            builder.append("  - RoundedCorner radii: `").append(corners).append("`\n")
        }
    }

    private fun appendMemoryAndStorageRaw(builder: StringBuilder, context: Context) {
        builder.append("\n## Raw Memory, Storage & Page Size\n")
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val totalGiB = memInfo.totalMem / BYTES_PER_GIB
            val totalDecimalGb = memInfo.totalMem / BYTES_PER_DECIMAL_GB
            builder.append("- `MemoryInfo.totalMem`: `").append(memInfo.totalMem).append(" bytes` (`")
                .append(String.format(Locale.US, "%.2f GiB", totalGiB)).append("` / `")
                .append(String.format(Locale.US, "%.2f decimal GB", totalDecimalGb)).append("`), `availMem`: `")
                .append(memInfo.availMem).append(" bytes`, `lowMemory`: `").append(memInfo.lowMemory).append("`\n")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val advGiB = memInfo.advertisedMem / BYTES_PER_GIB
                builder.append("- `MemoryInfo.advertisedMem`: `").append(memInfo.advertisedMem)
                    .append(" bytes` (`").append(String.format(Locale.US, "%.2f GiB", advGiB)).append("`)\n")
            }
        }
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalGiB = stat.totalBytes / BYTES_PER_GIB
            val totalDecimalGb = stat.totalBytes / BYTES_PER_DECIMAL_GB
            builder.append("- `StatFs(/data)`: `totalBytes=").append(stat.totalBytes).append("` (`")
                .append(String.format(Locale.US, "%.2f GiB", totalGiB)).append("` / `")
                .append(String.format(Locale.US, "%.2f decimal GB", totalDecimalGb))
                .append("`), `availableBytes=").append(stat.availableBytes).append("`\n")
        }
        val pageSize = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrNull()
        builder.append("- `Os.sysconf(_SC_PAGESIZE)`: `").append(pageSize ?: -1L).append(" bytes`\n")
    }

    private fun appendCamera2Raw(builder: StringBuilder, context: Context) {
        builder.append("\n## Raw Camera2 HAL\n")
        val manager = runCatching { context.getSystemService(CameraManager::class.java) }.getOrNull()
        val ids = runCatching { manager?.cameraIdList?.toList() }.getOrNull().orEmpty()
        builder.append("- `cameraIdList`: `").append(ids.joinToString(", ")).append("` (count=").append(ids.size)
            .append(")\n")
        if (manager == null) return
        ids.forEach { id ->
            runCatching { appendSingleCameraRaw(builder, manager, id) }
                .onFailure { err ->
                    builder.append("- **Camera ").append(id).append("**: error `").append(err.javaClass.simpleName)
                        .append("`\n")
                }
        }
    }

    private fun appendSingleCameraRaw(builder: StringBuilder, manager: CameraManager, id: String) {
        val chars = manager.getCameraCharacteristics(id)
        val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { chars.keysNeedingPermission.map { it.name }.toSet() }.getOrDefault(emptySet())
        } else {
            emptySet()
        }
        val facing = safeChar(chars, restricted, CameraCharacteristics.LENS_FACING)
        val hwLevel = safeChar(chars, restricted, CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        val caps = safeChar(chars, restricted, CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
        val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { chars.physicalCameraIds.toList().sorted() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        builder.append("- **Camera ID `").append(id).append("`**: facing=`").append(facingName(facing))
            .append("`, hwLevel=`").append(hwLevelName(hwLevel))
            .append("`, restrictedKeys=`").append(restricted.size)
            .append("`, physicalIds=`").append(physicalIds.joinToString(",")).append("`\n")
        appendCameraOpticsRaw(builder, chars, restricted, caps)
        appendCameraStreamsRaw(builder, id, chars, restricted)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && physicalIds.isNotEmpty()) {
            physicalIds.forEach { physId ->
                appendPhysicalSubCameraRaw(builder, manager, physId)
            }
        }
    }

    private fun appendCameraOpticsRaw(
        builder: StringBuilder,
        chars: CameraCharacteristics,
        restricted: Set<String>,
        caps: Set<Int>,
    ) {
        val pixelArray = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val activeArray = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val maxResActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE_MAXIMUM_RESOLUTION)
        } else {
            null
        }
        val physSize = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focals = safeChar(chars, restricted, CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.joinToString(",") { String.format(Locale.US, "%.2f", it) }.orEmpty()
        val apertures = safeChar(chars, restricted, CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            ?.joinToString(",") { String.format(Locale.US, "f/%.2f", it) }.orEmpty()
        val zoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            safeChar(chars, restricted, CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let {
                "${String.format(Locale.US, "%.2f", it.lower)}x-${String.format(Locale.US, "%.2f", it.upper)}x"
            }
        } else {
            safeChar(chars, restricted, CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)?.let {
                "1x-${String.format(Locale.US, "%.1f", it)}x"
            }
        }
        val isLogical = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA in caps
        builder.append("  - Optics: pixelArray=`").append(formatSizeMp(pixelArray))
            .append("`, activeArray=`").append(activeArray?.let { formatRectMp(it.width(), it.height()) } ?: "null")
            .append("`, maxResActive=`").append(maxResActive?.let { formatRectMp(it.width(), it.height()) } ?: "null")
            .append("`, physSize=`").append(physSize ?: "null")
            .append("`, focals=`[").append(focals).append("]`")
            .append(", apertures=`[").append(apertures).append("]`")
            .append(", zoom=`").append(zoom ?: "null")
            .append("`, logical=`").append(isLogical).append("`\n")
    }

    private fun appendCameraStreamsRaw(
        builder: StringBuilder,
        cameraId: String,
        chars: CameraCharacteristics,
        restricted: Set<String>,
    ) {
        val map = safeChar(chars, restricted, CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val maxJpeg = map?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width.toLong() * it.height }
        val maxHiResJpeg = map?.getHighResolutionOutputSizes(ImageFormat.JPEG)
            ?.maxByOrNull { it.width.toLong() * it.height }
        val maxMaxResJpeg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            safeChar(chars, restricted, CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION)
                ?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width.toLong() * it.height }
        } else {
            null
        }
        val maxRec = map?.getOutputSizes(MediaRecorder::class.java)?.maxByOrNull { it.width.toLong() * it.height }
        val camIdInt = cameraId.toIntOrNull()
        val profiles = if (camIdInt != null) {
            CAMCORDER_QUALITIES.filter { (q, _) -> runCatching { CamcorderProfile.hasProfile(camIdInt, q) }.getOrDefault(false) }
                .joinToString(",") { (_, label) -> label }
        } else {
            ""
        }
        builder.append("  - Streams: maxJpeg=`").append(formatSizeMp(maxJpeg))
            .append("`, hiResJpeg=`").append(formatSizeMp(maxHiResJpeg))
            .append("`, maxResJpeg=`").append(formatSizeMp(maxMaxResJpeg))
            .append("`, maxMediaRecorder=`").append(maxRec ?: "null")
            .append("`, camcorderProfiles=`[").append(profiles).append("]`\n")
    }

    private fun appendPhysicalSubCameraRaw(builder: StringBuilder, manager: CameraManager, physId: String) {
        runCatching {
            val chars = manager.getCameraCharacteristics(physId)
            val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { chars.keysNeedingPermission.map { it.name }.toSet() }.getOrDefault(emptySet())
            } else {
                emptySet()
            }
            val pixelArray = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val activeArray = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            val maxResActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE_MAXIMUM_RESOLUTION)
            } else {
                null
            }
            val physSize = safeChar(chars, restricted, CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val focals = safeChar(chars, restricted, CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                ?.joinToString(",") { String.format(Locale.US, "%.2f", it) }.orEmpty()
            val apertures = safeChar(chars, restricted, CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                ?.joinToString(",") { String.format(Locale.US, "f/%.2f", it) }.orEmpty()
            builder.append("  - Physical sub-ID `").append(physId).append("`: pixelArray=`")
                .append(formatSizeMp(pixelArray)).append("`, active=`")
                .append(activeArray?.let { formatRectMp(it.width(), it.height()) } ?: "null")
                .append("`, maxResActive=`")
                .append(maxResActive?.let { formatRectMp(it.width(), it.height()) } ?: "null")
                .append("`, physSize=`").append(physSize ?: "null")
                .append("`, focals=`[").append(focals).append("]`")
                .append(", apertures=`[").append(apertures).append("]`\n")
        }.onFailure {
            builder.append("  - Physical sub-ID `").append(physId).append("`: unreadable\n")
        }
    }

    private fun appendMediaCodecsAndDrmRaw(builder: StringBuilder) {
        builder.append("\n## Raw Video Decoders & Widevine DRM\n")
        runCatching {
            val decoders = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
                .filter { !it.isEncoder && it.supportedTypes.any { t -> t.startsWith("video/", ignoreCase = true) } }
            builder.append("- Total video decoders: `").append(decoders.size).append("`\n")
            decoders.forEach { codec ->
                appendSingleCodecRaw(builder, codec)
            }
        }
        appendWidevineRaw(builder)
    }

    private fun appendSingleCodecRaw(builder: StringBuilder, codec: MediaCodecInfo) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            buildList {
                if (codec.isHardwareAccelerated) add("HW")
                if (codec.isSoftwareOnly) add("SW")
                if (codec.isAlias) add("alias=${codec.canonicalName}")
            }.joinToString(",")
        } else {
            "pre-API29"
        }
        val videoTypes = codec.supportedTypes.filter { it.startsWith("video/", ignoreCase = true) }
        val maxBounds = videoTypes.firstOrNull()?.let { mime ->
            runCatching {
                val vc = codec.getCapabilitiesForType(mime).videoCapabilities ?: return@runCatching null
                "${vc.supportedWidths.upper}×${vc.supportedHeights.upper}"
            }.getOrNull()
        } ?: "?"
        builder.append("  - `").append(codec.name).append("` [").append(flags).append("] types=`")
            .append(videoTypes.joinToString(",")).append("` maxBounds=`").append(maxBounds).append("`\n")
    }

    private fun appendWidevineRaw(builder: StringBuilder) {
        runCatching {
            val drm = MediaDrm(WIDEVINE_UUID)
            try {
                val sec = runCatching { drm.getPropertyString("securityLevel") }.getOrDefault("?")
                val ver = runCatching { drm.getPropertyString("version") }.getOrDefault("?")
                val maxHdcp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { formatRawHdcpLevel(drm.maxHdcpLevel) }.getOrDefault("?")
                } else {
                    "n/a"
                }
                val curHdcp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { formatRawHdcpLevel(drm.connectedHdcpLevel) }.getOrDefault("?")
                } else {
                    "n/a"
                }
                builder.append("- Widevine `MediaDrm`: securityLevel=`").append(sec)
                    .append("`, version=`").append(ver)
                    .append("`, maxHdcp=`").append(maxHdcp)
                    .append("`, connectedHdcp=`").append(curHdcp).append("`\n")
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    drm.close()
                } else {
                    @Suppress("DEPRECATION")
                    drm.release()
                }
            }
        }.onFailure { err ->
            builder.append("- Widevine `MediaDrm`: unavailable (`").append(err.javaClass.simpleName).append("`)\n")
        }
    }

    @SuppressLint("InlinedApi")
    internal fun formatRawHdcpLevel(level: Int): String = when (level) {
        MediaDrm.HDCP_NO_DIGITAL_OUTPUT -> "NO_DIGITAL_OUTPUT"
        MediaDrm.HDCP_LEVEL_UNKNOWN -> "UNKNOWN"
        MediaDrm.HDCP_NONE -> "NONE"
        MediaDrm.HDCP_V1 -> "HDCP_1.x"
        MediaDrm.HDCP_V2 -> "HDCP_2.0"
        MediaDrm.HDCP_V2_1 -> "HDCP_2.1"
        MediaDrm.HDCP_V2_2 -> "HDCP_2.2"
        MediaDrm.HDCP_V2_3 -> "HDCP_2.3"
        else -> level.toString()
    }

    private fun appendAudioRaw(builder: StringBuilder, context: Context) {
        builder.append("\n## Raw Audio & Spatializer\n")
        val snapshot = runCatching { AudioPlatformProbe.probeAudio(context) }.getOrNull()
        if (snapshot == null) {
            builder.append("- Audio probe unavailable\n")
            return
        }
        builder.append("- Native HAL: sampleRate=`").append(snapshot.nativeSampleRateHz ?: "null")
            .append("`, framesPerBuffer=`").append(snapshot.framesPerBuffer ?: "null")
            .append("`, lowLatency=`").append(snapshot.hasLowLatencyFeature)
            .append("`, proAudio=`").append(snapshot.hasProAudioFeature)
            .append("`, midi=`").append(snapshot.hasMidiFeature)
            .append("`, unprocessedInput=`").append(snapshot.supportsUnprocessedInput).append("`\n")
        val spatial = snapshot.spatializer
        if (spatial != null) {
            builder.append("- `Spatializer`: level=`").append(spatial.immersiveLevel)
                .append("`, supported=`").append(spatial.isSupported)
                .append("`, available=`").append(spatial.isAvailable)
                .append("`, enabled=`").append(spatial.isEnabled)
                .append("`, headTracker=`").append(spatial.isHeadTrackerAvailable)
                .append("`, can51=`").append(spatial.canSpatialize51).append("`\n")
        }
        builder.append("- Active routing confirmed (API 33+): `").append(snapshot.isActiveRoutingKnown).append("`\n")
        builder.append("- Direct playback: bitstream=`[").append(snapshot.bitstreamEncodings.sorted().joinToString(","))
            .append("]`, offload=`[").append(snapshot.offloadEncodings.sorted().joinToString(","))
            .append("]`, directPcm=`[").append(snapshot.directPcmEncodings.sorted().joinToString(","))
            .append("]`, unverifiedLegacy=`[").append(snapshot.unverifiedDirectEncodings.sorted().joinToString(","))
            .append("]`, maxChannels=`").append(snapshot.directMaxChannels ?: "null")
            .append("`, maxSampleRate=`").append(snapshot.directMaxSampleRateHz ?: "null")
            .append("`, channelMasks=`[").append(snapshot.directChannelMasks.sorted().joinToString(",") { "0x${it.toString(HEX_RADIX)}" })
            .append("]`\n")
        builder.append("- Connected outputs (anonymized by type): `").append(snapshot.connectedOutputs.size).append("`\n")
        snapshot.connectedOutputs.forEach { route ->
            builder.append("  - type=`").append(route.routeType.name).append("` (raw=").append(route.rawTypeInt)
                .append(") active=`").append(route.isActive)
                .append("` rates=`[").append(route.sampleRatesHz.sorted().joinToString(","))
                .append("]` channels=`[").append(route.channelCounts.sorted().joinToString(","))
                .append("]` masks=`[").append(route.channelMasks.sorted().joinToString(",") { "0x${it.toString(HEX_RADIX)}" })
                .append("]` encodings=`[").append(route.encodings.sorted().joinToString(",")).append("]`\n")
        }
        val audioDecoders = AudioSpecCollector.mapDecoderMimeTypes(snapshot.decoderMimeTypes)
        builder.append("- Audio decoders: `").append(audioDecoders.joinToString(", ").ifEmpty { "none" }).append("`\n")
    }

    private fun appendSensorsRaw(builder: StringBuilder, context: Context) {
        builder.append("\n## Raw Sensors\n")
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensors = sm.getSensorList(Sensor.TYPE_ALL).orEmpty()
        val wakeUpCount = sensors.count { it.isWakeUpSensor }
        builder.append("- Total sensors: `").append(sensors.size)
            .append("` (wake-up: `").append(wakeUpCount).append("`)\n")
        sensors.forEach { sensor ->
            builder.append("  - [type=").append(sensor.type).append("] `").append(sensor.name)
                .append("` · vendor=`").append(sensor.vendor).append('`')
            if (sensor.isWakeUpSensor) builder.append(" · wake-up")
            builder.append('\n')
        }
    }

    private fun <T> safeChar(
        chars: CameraCharacteristics,
        restricted: Set<String>,
        key: CameraCharacteristics.Key<T>,
    ): T? {
        if (key.name in restricted) return null
        return runCatching { chars.get(key) }.getOrNull()
    }

    private fun formatSizeMp(size: Size?): String =
        if (size == null) "null" else formatRectMp(size.width, size.height)

    private fun formatRectMp(width: Int, height: Int): String {
        val mp = (width.toLong() * height.toLong()) / PIXELS_PER_MEGAPIXEL
        val mpFormatted = if (mp >= LARGE_MP_THRESHOLD) {
            String.format(Locale.US, "%.1f MP", mp)
        } else {
            String.format(Locale.US, "%.2f MP", mp)
        }
        return "$width×$height ($mpFormatted)"
    }

    private fun facingName(facing: Int?): String = when (facing) {
        CameraCharacteristics.LENS_FACING_BACK -> "BACK"
        CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
        CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
        else -> facing?.toString() ?: "UNKNOWN"
    }

    private fun hwLevelName(level: Int?): String = when (level) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
        else -> level?.toString() ?: "UNKNOWN"
    }
}
