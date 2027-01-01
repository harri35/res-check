package com.harrikirik.rescheck.util

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.View
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Utility that collects device, display, screen, adaptive window, and hardware specifications.
 */
@Suppress("LargeClass")
object InfoUtil {

    private const val API_ANDROID_15 = 35
    private const val API_ANDROID_16 = 36
    private const val API_ANDROID_17 = 37
    private const val API_ANDROID_18 = 38
    private const val WIDTH_MEDIUM_DP = 600
    private const val WIDTH_EXPANDED_DP = 840
    private const val WIDTH_LARGE_DP = 1200
    private const val WIDTH_XL_DP = 1600
    private const val HEIGHT_MEDIUM_DP = 480
    private const val HEIGHT_EXPANDED_DP = 900
    private const val WIDTH_CLASS_COMPACT = 0
    private const val WIDTH_CLASS_MEDIUM = 1
    private const val WIDTH_CLASS_EXPANDED = 2
    private const val WIDTH_CLASS_LARGE = 3
    private const val WIDTH_CLASS_XL = 4
    private const val HEIGHT_CLASS_COMPACT = 0
    private const val HEIGHT_CLASS_MEDIUM = 1
    private const val HEIGHT_CLASS_EXPANDED = 2
    private const val BYTES_PER_MB = 1024.0 * 1024.0
    private const val BYTES_PER_GB = 1024L * 1024L * 1024L
    private const val BYTES_PER_GB_DOUBLE = 1024.0 * 1024.0 * 1024.0
    private const val VULKAN_MAJOR_SHIFT = 22
    private const val VULKAN_MAJOR_MASK = 0x7F
    private const val VULKAN_MINOR_SHIFT = 12
    private const val VULKAN_MINOR_MASK = 0x3FF
    private const val VULKAN_PATCH_MASK = 0xFFF
    private const val DEFAULT_MEMORY_BYTES = 16L * 1024L * 1024L
    private const val HOURS_PER_DAY = 24L
    private const val MINUTES_PER_HOUR = 60L

    private val ANDROID_VERSION_NAMES = mapOf(
        Build.VERSION_CODES.BASE to "BASE",
        Build.VERSION_CODES.BASE_1_1 to "BASE 1.1",
        Build.VERSION_CODES.CUPCAKE to "CUPCAKE",
        Build.VERSION_CODES.DONUT to "DONUT",
        Build.VERSION_CODES.ECLAIR to "ECLAIR",
        Build.VERSION_CODES.ECLAIR_0_1 to "ECLAIR 0.1",
        Build.VERSION_CODES.ECLAIR_MR1 to "ECLAIR MR1",
        Build.VERSION_CODES.FROYO to "FROYO",
        Build.VERSION_CODES.GINGERBREAD to "GINGERBREAD",
        Build.VERSION_CODES.GINGERBREAD_MR1 to "GINGERBREAD MR1",
        Build.VERSION_CODES.HONEYCOMB to "HONEYCOMB",
        Build.VERSION_CODES.HONEYCOMB_MR1 to "HONEYCOMB MR1",
        Build.VERSION_CODES.HONEYCOMB_MR2 to "HONEYCOMB MR2",
        Build.VERSION_CODES.ICE_CREAM_SANDWICH to "ICE CREAM SANDWICH",
        Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1 to "ICE CREAM SANDWICH MR1",
        Build.VERSION_CODES.JELLY_BEAN to "JELLY BEAN",
        Build.VERSION_CODES.JELLY_BEAN_MR1 to "JELLY BEAN MR1",
        Build.VERSION_CODES.JELLY_BEAN_MR2 to "JELLY BEAN MR2",
        Build.VERSION_CODES.KITKAT to "KITKAT",
        Build.VERSION_CODES.LOLLIPOP to "LOLLIPOP",
        Build.VERSION_CODES.LOLLIPOP_MR1 to "LOLLIPOP MR1",
        Build.VERSION_CODES.M to "MARSHMALLOW",
        Build.VERSION_CODES.N to "NOUGAT",
        Build.VERSION_CODES.N_MR1 to "NOUGAT MR1",
        Build.VERSION_CODES.O to "OREO",
        Build.VERSION_CODES.O_MR1 to "OREO MR1",
        Build.VERSION_CODES.P to "PIE",
        Build.VERSION_CODES.Q to "ANDROID 10",
        Build.VERSION_CODES.R to "ANDROID 11",
        Build.VERSION_CODES.S to "ANDROID 12",
        Build.VERSION_CODES.S_V2 to "ANDROID 12L",
        Build.VERSION_CODES.TIRAMISU to "ANDROID 13",
        Build.VERSION_CODES.UPSIDE_DOWN_CAKE to "ANDROID 14",
        API_ANDROID_15 to "ANDROID 15",
        API_ANDROID_16 to "ANDROID 16",
        API_ANDROID_17 to "ANDROID 17",
        API_ANDROID_18 to "ANDROID 18",
        Build.VERSION_CODES.CUR_DEVELOPMENT to "DEVELOPMENT",
    )

    data class CachedProbeSnapshots(
        val videoPlayback: VideoPlaybackSpecCollector.VideoPlaybackSnapshot? = VideoPlaybackSpecCollector.cachedSnapshot(),
        val audio: AudioSpecCollector.AudioSnapshot? = AudioSpecCollector.cachedSnapshot(),
        val camera: CameraSpecCollector.CameraSnapshot? = CameraSpecCollector.cachedSnapshot(),
        val gpu: GpuSpecCollector.GpuSnapshot? = GpuSpecCollector.cachedSnapshot(),
        val webView: WebViewSpecCollector.WebViewSnapshot? = WebViewSpecCollector.cachedSnapshot(),
    )

    fun getSpecEntries(
        context: Context,
        snapshot: LiveEnvironmentSnapshot = LiveEnvironmentSnapshot(),
        cachedProbes: CachedProbeSnapshots = CachedProbeSnapshots(),
    ): List<SpecEntry> {
        val entries = ArrayList<SpecEntry>()
        val isWatch = WearSpecCollector.isWatchDevice(context)
        collectSafely("getGeneralDeviceInfo") {
            entries.addAll(getGeneralDeviceInfo(context, cachedProbes.webView.takeUnless { isWatch }))
        }
        val hostDisplayExplainer = DisplayResolutionAnalyzer.resolveForHostDisplay(context, snapshot)
        collectSafely("getDisplayEntries") {
            entries.addAll(getAllDisplayInfo(context, snapshot.hostDisplayId, hostDisplayExplainer))
        }
        collectSafely("getScreenInfo") {
            entries.addAll(getScreenInfo(context, snapshot, hostDisplayExplainer))
        }
        collectSafely("getHardwareInfo") {
            entries.addAll(getMemoryInfo(context))
            entries.addAll(getProcessorInfo(context))
            entries.addAll(getStorageInfo(context))
            entries.addAll(getAbiInfo(context))
            entries.addAll(getGraphicsInfo(context, cachedProbes.gpu))
            if (!isWatch) {
                entries.addAll(SensorSpecCollector.collect(context))
                if (cachedProbes.videoPlayback != null) {
                    val displayHdrTypes = entries.firstOrNull { it.id == "display_0_hdr" }?.chipValues.orEmpty()
                    entries.addAll(
                        VideoPlaybackSpecCollector.buildEntries(
                            context = context,
                            snapshot = cachedProbes.videoPlayback,
                            displayHdrTypes = displayHdrTypes,
                        ),
                    )
                }
                if (cachedProbes.audio != null) {
                    entries.addAll(AudioSpecCollector.buildEntries(context, cachedProbes.audio, isWatch = false))
                }
                if (cachedProbes.camera != null) {
                    entries.addAll(CameraSpecCollector.buildEntries(context, cachedProbes.camera))
                }
            } else if (cachedProbes.audio != null) {
                entries.addAll(AudioSpecCollector.buildEntries(context, cachedProbes.audio, isWatch = true))
            }
            entries.addAll(XrSpecCollector.collect(context, snapshot.xrSnapshot))
        }
        collectSafely("getWearInfo") { entries.addAll(WearSpecCollector.collect(context, snapshot)) }
        return entries
    }

    fun formatBytesGb(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        return if (bytes >= BYTES_PER_GB) {
            String.format(Locale.ROOT, "%.1f GB", bytes / BYTES_PER_GB_DOUBLE)
        } else {
            "${(bytes / BYTES_PER_MB).roundToInt()} MB"
        }
    }

    fun formatByteSize(context: Context, bytes: Long): String {
        if (bytes <= 0L) return context.getString(R.string.text_x_mb, "0")
        return if (bytes >= BYTES_PER_GB) {
            context.getString(R.string.text_x_gb, String.format(Locale.getDefault(), "%.1f", bytes / BYTES_PER_GB_DOUBLE))
        } else {
            context.getString(R.string.text_x_mb, (bytes / BYTES_PER_MB).roundToInt().toString())
        }
    }

    fun formatVulkanVersion(packedVersion: Int): String {
        val major = (packedVersion ushr VULKAN_MAJOR_SHIFT) and VULKAN_MAJOR_MASK
        val minor = (packedVersion ushr VULKAN_MINOR_SHIFT) and VULKAN_MINOR_MASK
        val patch = packedVersion and VULKAN_PATCH_MASK
        return "$major.$minor.$patch"
    }

    fun getAndroidVersionLabel(sdkInt: Int): String? = ANDROID_VERSION_NAMES[sdkInt]

    fun getDensityBucketName(densityDpi: Int): String = when {
        densityDpi <= 0 -> "UNKNOWN"
        densityDpi == DisplayMetrics.DENSITY_TV -> "TVDPI"
        else -> DpPxConverter.canonicalDensityQualifier(densityDpi).uppercase(Locale.ROOT)
    }

    internal fun formatSdkLevelNumber(sdkInt: Int, minorSdkInt: Int = 0): String =
        if (minorSdkInt > 0) "$sdkInt.$minorSdkInt" else sdkInt.toString()

    fun formatUptime(uptimeMillis: Long): String {
        val safeMillis = uptimeMillis.coerceAtLeast(0L)
        val days = TimeUnit.MILLISECONDS.toDays(safeMillis)
        val hours = TimeUnit.MILLISECONDS.toHours(safeMillis) % HOURS_PER_DAY
        val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMillis) % MINUTES_PER_HOUR
        return if (days > 0L) {
            "${days}d ${hours}h ${minutes}m"
        } else {
            "${hours}h ${minutes}m"
        }
    }

    fun widthSizeClassIndex(widthDp: Int): Int = when {
        widthDp >= WIDTH_XL_DP -> WIDTH_CLASS_XL
        widthDp >= WIDTH_LARGE_DP -> WIDTH_CLASS_LARGE
        widthDp >= WIDTH_EXPANDED_DP -> WIDTH_CLASS_EXPANDED
        widthDp >= WIDTH_MEDIUM_DP -> WIDTH_CLASS_MEDIUM
        else -> WIDTH_CLASS_COMPACT
    }

    fun heightSizeClassIndex(heightDp: Int): Int = when {
        heightDp >= HEIGHT_EXPANDED_DP -> HEIGHT_CLASS_EXPANDED
        heightDp >= HEIGHT_MEDIUM_DP -> HEIGHT_CLASS_MEDIUM
        else -> HEIGHT_CLASS_COMPACT
    }

    fun resolveWidthSizeClassLabel(context: Context, widthDp: Int): String = when (widthSizeClassIndex(widthDp)) {
        WIDTH_CLASS_XL -> context.getString(R.string.size_class_extra_large)
        WIDTH_CLASS_LARGE -> context.getString(R.string.size_class_large)
        WIDTH_CLASS_EXPANDED -> context.getString(R.string.size_class_expanded)
        WIDTH_CLASS_MEDIUM -> context.getString(R.string.size_class_medium)
        else -> context.getString(R.string.size_class_compact)
    }

    fun resolveHeightSizeClassLabel(context: Context, heightDp: Int): String = when (heightSizeClassIndex(heightDp)) {
        HEIGHT_CLASS_EXPANDED -> context.getString(R.string.size_class_expanded)
        HEIGHT_CLASS_MEDIUM -> context.getString(R.string.size_class_medium)
        else -> context.getString(R.string.size_class_compact)
    }

    private inline fun collectSafely(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Timber.e(e, "InfoUtil -> %s", tag)
        }
    }

    private fun getGeneralDeviceInfo(
        context: Context,
        webViewSnapshot: WebViewSpecCollector.WebViewSnapshot? = null,
    ): List<SpecEntry> {
        val section = context.getString(R.string.text_device_general_info)
        val entries = ArrayList<SpecEntry>()

        entries.add(
            deviceEntry(
                id = "device_model",
                section = section,
                key = context.getString(R.string.text_model),
                value = Build.MODEL,
                description = context.getString(R.string.desc_model),
                apiRef = "android.os.Build.MODEL",
                related = listOf("device_manufacturer", "device_device", "device_product"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_build_version",
                section = section,
                key = context.getString(R.string.text_build_version),
                value = formatBuildVersionName(
                    release = Build.VERSION.RELEASE,
                    codename = Build.VERSION.CODENAME,
                    previewSdkInt = Build.VERSION.PREVIEW_SDK_INT,
                ),
                description = context.getString(R.string.desc_build_version),
                apiRef = "Build.VERSION.RELEASE / Build.VERSION.CODENAME",
                related = listOf("device_api_level", "device_security_patch"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_api_level",
                section = section,
                key = context.getString(R.string.text_api_level),
                value = getAndroidVersionName(context),
                description = context.getString(R.string.desc_api_level),
                apiRef = "Build.VERSION.SDK_INT · minSdk / targetSdk",
                related = listOf("device_build_version", "device_security_patch"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_manufacturer",
                section = section,
                key = context.getString(R.string.text_manufacturer),
                value = Build.MANUFACTURER,
                description = context.getString(R.string.desc_manufacturer),
                apiRef = "android.os.Build.MANUFACTURER",
                related = listOf("device_model", "device_hardware"),
            ),
        )

        addHardwareIdentityEntries(context, section, entries)
        addRemainingBuildEntries(context, section, entries)
        addRuntimeBuildEntries(context, section, entries)
        if (webViewSnapshot != null) {
            entries.addAll(WebViewSpecCollector.buildEntries(context, webViewSnapshot))
        }
        return entries
    }

    private fun addHardwareIdentityEntries(
        context: Context,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        entries.add(
            deviceEntry(
                id = "device_device",
                section = section,
                key = context.getString(R.string.text_device),
                value = Build.DEVICE,
                description = context.getString(R.string.desc_device),
                apiRef = "android.os.Build.DEVICE",
                related = listOf("device_product", "device_hardware"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_product",
                section = section,
                key = context.getString(R.string.text_product),
                value = Build.PRODUCT,
                description = context.getString(R.string.desc_product),
                apiRef = "android.os.Build.PRODUCT",
                related = listOf("device_device", "device_model"),
            ),
        )

        val serial = getLegacySerialIfAvailable()
        if (!serial.isNullOrBlank()) {
            entries.add(
                deviceEntry(
                    id = "device_serial",
                    section = section,
                    key = context.getString(R.string.text_serial),
                    value = serial,
                    description = context.getString(R.string.desc_serial),
                    apiRef = "Build.getSerial() (privileged) / Build.SERIAL",
                ),
            )
        }
    }

    private fun addRemainingBuildEntries(
        context: Context,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        entries.add(
            deviceEntry(
                id = "device_build_tags",
                section = section,
                key = context.getString(R.string.text_build_tags),
                value = Build.TAGS.orEmpty(),
                description = context.getString(R.string.desc_build_tags),
                apiRef = "android.os.Build.TAGS",
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_security_patch",
                section = section,
                key = context.getString(R.string.text_security_patch),
                value = Build.VERSION.SECURITY_PATCH,
                description = context.getString(R.string.desc_security_patch),
                apiRef = "android.os.Build.VERSION.SECURITY_PATCH",
                related = listOf("device_api_level", "device_kernel_version"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_hardware",
                section = section,
                key = context.getString(R.string.text_hardware),
                value = Build.HARDWARE,
                description = context.getString(R.string.desc_hardware),
                apiRef = "android.os.Build.HARDWARE",
                related = listOf("hw_supported_abis", "device_bootloader"),
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_bootloader",
                section = section,
                key = context.getString(R.string.text_bootloader),
                value = Build.BOOTLOADER,
                description = context.getString(R.string.desc_bootloader),
                apiRef = "android.os.Build.BOOTLOADER",
            ),
        )
    }

    private fun addRuntimeBuildEntries(
        context: Context,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        val radioVersion = Build.getRadioVersion()
        entries.add(
            deviceEntry(
                id = "device_radio_version",
                section = section,
                key = context.getString(R.string.text_radio_version),
                value = if (radioVersion.isNullOrBlank()) context.getString(R.string.text_n_a) else radioVersion,
                description = context.getString(R.string.desc_radio_version),
                apiRef = "android.os.Build.getRadioVersion()",
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_kernel_version",
                section = section,
                key = context.getString(R.string.text_kernel_version),
                value = System.getProperty("os.version").orEmpty(),
                description = context.getString(R.string.desc_kernel_version),
                apiRef = "System.getProperty(\"os.version\")",
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_uptime",
                section = section,
                key = context.getString(R.string.text_uptime),
                value = formatUptime(SystemClock.elapsedRealtime()),
                description = context.getString(R.string.desc_uptime),
                apiRef = "android.os.SystemClock.elapsedRealtime()",
            ),
        )
        entries.add(
            deviceEntry(
                id = "device_java_vm",
                section = section,
                key = context.getString(R.string.text_java_vm),
                value = System.getProperty("java.vm.version").orEmpty(),
                description = context.getString(R.string.desc_java_vm),
                apiRef = "System.getProperty(\"java.vm.version\")",
            ),
        )
    }

    private fun getAllDisplayInfo(
        context: Context,
        hostDisplayId: Int,
        hostDisplayExplainer: ResolutionExplainerDetail?,
    ): List<SpecEntry> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displays = dm?.displays ?: emptyArray()
        val entries = ArrayList<SpecEntry>()
        for (display in displays) {
            val explainer = if (display.displayId == hostDisplayId) hostDisplayExplainer else null
            entries.addAll(getSingleDisplayInfo(context, display, explainer))
        }
        return entries
    }

    private fun getSingleDisplayInfo(
        context: Context,
        display: Display,
        resolutionExplainer: ResolutionExplainerDetail?,
    ): List<SpecEntry> {
        val displayId = display.displayId
        val prefix = "display_${displayId}_"
        val section = if (displayId == Display.DEFAULT_DISPLAY) {
            context.getString(R.string.text_device_display)
        } else {
            context.getString(R.string.text_display_x, displayId)
        }
        val metrics = getDisplayContextMetrics(context, display)
        val activeMode = display.mode
        val widthPx = activeMode.physicalWidth.takeIf { it > 0 } ?: metrics.widthPixels
        val heightPx = activeMode.physicalHeight.takeIf { it > 0 } ?: metrics.heightPixels
        val rawModes = display.supportedModes.map {
            DisplayResolutionAnalyzer.RawDisplayMode(it.physicalWidth, it.physicalHeight, it.refreshRate)
        }
        val info = DisplayInfo(display, metrics, widthPx, heightPx, prefix, section, rawModes)
        val entries = ArrayList<SpecEntry>()
        val higherModeTip = DisplayResolutionAnalyzer.resolveHigherResolutionMode(
            activeWidthPx = info.widthPx,
            activeHeightPx = info.heightPx,
            modes = rawModes,
        )?.let { (maxW, maxH) ->
            context.getString(R.string.tip_display_lower_resolution_mode, "$maxW×$maxH")
        }

        addBasicDisplayEntries(context, info, entries)
        entries.add(
            displayEntry(
                id = "${prefix}resolution_px",
                section = section,
                key = context.getString(R.string.text_display_resolution_px),
                value = context.getString(R.string.text_x_pixels, "${info.widthPx}x${info.heightPx}"),
                description = context.getString(R.string.desc_display_resolution_px),
                apiRef = "Display.Mode.getPhysicalWidth() / getPhysicalHeight()",
                developerTip = higherModeTip,
                visualKind = if (resolutionExplainer != null) SpecVisualKind.RESOLUTION_EXPLAINER else SpecVisualKind.NONE,
                resolutionExplainer = resolutionExplainer,
                related = listOf("screen_logical_size_dp", "screen_window_size_dp", "screen_density", "${prefix}physical_size"),
            ),
        )
        entries.add(
            displayEntry(
                id = "${prefix}orientation",
                section = section,
                key = context.getString(R.string.text_display_orientation),
                value = getOrientationLabel(context, getDisplayOrientation(context, display)),
                description = context.getString(R.string.desc_display_orientation),
                apiRef = "Configuration.orientation",
                related = listOf("screen_window_size_dp", "${prefix}resolution_px"),
            ),
        )
        addAdvancedDisplayEntries(context, info, entries)
        return entries
    }

    private fun addBasicDisplayEntries(
        context: Context,
        info: DisplayInfo,
        entries: MutableList<SpecEntry>,
    ) {
        val display = info.display
        val prefix = info.prefix
        val section = info.section
        entries.add(
            displayEntry(
                id = "${prefix}id",
                section = section,
                key = context.getString(R.string.text_display_id),
                value = display.displayId.toString(),
                description = context.getString(R.string.desc_display_id),
                apiRef = "Display.getDisplayId() · DisplayManager.getDisplays()",
                related = listOf("${prefix}name", "${prefix}type"),
            ),
        )
        entries.add(
            displayEntry(
                id = "${prefix}name",
                section = section,
                key = context.getString(R.string.text_display_name),
                value = display.name,
                description = context.getString(R.string.desc_display_name),
                apiRef = "Display.getName()",
                related = listOf("${prefix}id", "${prefix}type"),
            ),
        )
        entries.add(
            displayEntry(
                id = "${prefix}type",
                section = section,
                key = context.getString(R.string.text_display_type),
                value = getDisplayType(context, display),
                description = context.getString(R.string.desc_display_type),
                apiRef = "DisplayManager.DISPLAY_CATEGORY_PRESENTATION / Display#getType",
                related = listOf("${prefix}id", "${prefix}resolution_px"),
            ),
        )
    }

    private fun addAdvancedDisplayEntries(
        context: Context,
        info: DisplayInfo,
        entries: MutableList<SpecEntry>,
    ) {
        val display = info.display
        val prefix = info.prefix
        val section = info.section
        entries.add(
            displayEntry(
                id = "${prefix}refresh_rate",
                section = section,
                key = context.getString(R.string.text_refresh_rate),
                value = context.getString(R.string.text_x_hz, String.format(Locale.ROOT, "%.2f", display.refreshRate)),
                description = context.getString(R.string.desc_refresh_rate),
                apiRef = "Display.getRefreshRate() · Window.PREFERRED_DISPLAY_MODE_ID",
                related = listOf("${prefix}supported_modes"),
            ),
        )

        val modeStrings = DisplayResolutionAnalyzer.formatUniqueSupportedModes(info.rawModes)
        entries.add(
            displayEntry(
                id = "${prefix}supported_modes",
                section = section,
                key = context.getString(R.string.text_supported_modes),
                value = modeStrings.joinToString(", "),
                description = context.getString(R.string.desc_supported_modes),
                apiRef = "Display.getSupportedModes()",
                visualKind = if (modeStrings.size > 1) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                chipValues = modeStrings,
                related = listOf("${prefix}refresh_rate", "${prefix}resolution_px"),
            ),
        )

        addDisplayColorCapabilities(context, display, prefix, section, entries)

        val xInches = if (info.metrics.xdpi > 0f) info.widthPx.toDouble() / info.metrics.xdpi else 0.0
        val yInches = if (info.metrics.ydpi > 0f) info.heightPx.toDouble() / info.metrics.ydpi else 0.0
        val diagonal = sqrt(xInches.pow(2.0) + yInches.pow(2.0))
        entries.add(
            displayEntry(
                id = "${prefix}physical_size",
                section = section,
                key = context.getString(R.string.text_physical_size_inches),
                value = context.getString(R.string.text_x_inches, String.format(Locale.ROOT, "%.1f", diagonal)),
                description = context.getString(R.string.desc_physical_size_inches),
                apiRef = "sqrt((pxW / xdpi)^2 + (pxH / ydpi)^2)",
                related = listOf("${prefix}physical_dpi", "${prefix}resolution_px"),
            ),
        )
        entries.add(
            displayEntry(
                id = "${prefix}physical_dpi",
                section = section,
                key = context.getString(R.string.text_physical_dpi_x_y),
                value = "${info.metrics.xdpi}/${info.metrics.ydpi}",
                description = context.getString(R.string.desc_physical_dpi_xy),
                apiRef = "DisplayMetrics.xdpi / DisplayMetrics.ydpi",
                related = listOf("screen_density", "${prefix}physical_size"),
            ),
        )
    }

    private data class DisplayInfo(
        val display: Display,
        val metrics: DisplayMetrics,
        val widthPx: Int,
        val heightPx: Int,
        val prefix: String,
        val section: String,
        val rawModes: List<DisplayResolutionAnalyzer.RawDisplayMode>,
    )

    private fun addDisplayColorCapabilities(
        context: Context,
        display: Display,
        prefix: String,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        val hdrTypes = getSupportedHdrNames(display)
        if (hdrTypes != null) {
            entries.add(
                displayEntry(
                    id = "${prefix}hdr",
                    section = section,
                    key = context.getString(R.string.text_hdr_support),
                    value = if (hdrTypes.isEmpty()) context.getString(R.string.text_no) else hdrTypes.joinToString(", "),
                    description = context.getString(R.string.desc_hdr_support),
                    apiRef = "Display.getHdrCapabilities()",
                    visualKind = if (hdrTypes.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                    chipValues = hdrTypes,
                    related = listOf("${prefix}wide_color_gamut", "video_hdr_playback"),
                ),
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            entries.add(
                displayEntry(
                    id = "${prefix}wide_color_gamut",
                    section = section,
                    key = context.getString(R.string.text_wide_color_gamut),
                    value = if (display.isWideColorGamut) context.getString(R.string.text_yes) else context.getString(R.string.text_no),
                    description = context.getString(R.string.desc_wide_color_gamut),
                    apiRef = "Display.isWideColorGamut() · ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT",
                    related = listOf("${prefix}hdr"),
                ),
            )
        }
    }

    private fun getScreenInfo(
        context: Context,
        snapshot: LiveEnvironmentSnapshot,
        resolutionExplainer: ResolutionExplainerDetail?,
    ): List<SpecEntry> {
        val conf = context.resources.configuration
        val metrics = context.resources.displayMetrics
        val section = context.getString(R.string.text_device_screen)
        val entries = ArrayList<SpecEntry>()

        val hostDisplayResId = "display_${snapshot.hostDisplayId}_resolution_px"
        addWindowAdaptiveEntries(context, snapshot, conf, section, resolutionExplainer, entries)
        entries.add(
            screenEntry(
                id = "screen_logical_size_dp",
                section = section,
                key = context.getString(R.string.text_logical_size_dp),
                value = context.getString(R.string.text_x_dpi, "${conf.screenWidthDp}x${conf.screenHeightDp}"),
                description = context.getString(R.string.desc_logical_size_dp),
                apiRef = "Configuration.screenWidthDp / screenHeightDp",
                visualKind = if (resolutionExplainer != null) SpecVisualKind.RESOLUTION_EXPLAINER else SpecVisualKind.NONE,
                resolutionExplainer = resolutionExplainer,
                related = listOf(hostDisplayResId, "screen_window_size_dp", "screen_smallest_width_dp", "screen_density"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_smallest_width_dp",
                section = section,
                key = context.getString(R.string.text_screen_smallest_width_dp),
                value = context.getString(R.string.text_x_dpi, conf.smallestScreenWidthDp.toString()),
                description = context.getString(R.string.desc_smallest_width_dp),
                apiRef = "Configuration.smallestScreenWidthDp · res/values-sw${conf.smallestScreenWidthDp}dp/",
                related = listOf("screen_logical_size_dp", "screen_window_size_class"),
            ),
        )
        addScreenDensityEntries(context, conf, metrics, section, entries)
        addScreenConfigFlags(context, conf, section, entries)
        return entries
    }

    @Suppress("LongParameterList")
    private fun addWindowAdaptiveEntries(
        context: Context,
        snapshot: LiveEnvironmentSnapshot,
        conf: Configuration,
        section: String,
        resolutionExplainer: ResolutionExplainerDetail?,
        entries: MutableList<SpecEntry>,
    ) {
        val windowWidthDp = if (snapshot.windowWidthDp > 0) snapshot.windowWidthDp else conf.screenWidthDp
        val windowHeightDp = if (snapshot.windowHeightDp > 0) snapshot.windowHeightDp else conf.screenHeightDp
        val widthClass = snapshot.widthSizeClass.ifEmpty { resolveWidthSizeClassLabel(context, windowWidthDp) }
        val heightClass = snapshot.heightSizeClass.ifEmpty { resolveHeightSizeClassLabel(context, windowHeightDp) }
        val windowTip = getWindowWidthTip(context, windowWidthDp)

        entries.add(
            screenEntry(
                id = "screen_window_size_dp",
                section = section,
                key = context.getString(R.string.text_window_size_dp),
                value = context.getString(R.string.text_x_dpi, "${windowWidthDp}x$windowHeightDp"),
                description = context.getString(R.string.desc_window_size_dp),
                apiRef = "WindowMetricsCalculator.computeCurrentWindowMetrics()",
                developerTip = windowTip,
                visualKind = SpecVisualKind.WINDOW_SIZE_CLASS,
                resolutionExplainer = resolutionExplainer,
                related = listOf(
                    "display_${snapshot.hostDisplayId}_resolution_px",
                    "screen_window_size_class",
                    "screen_logical_size_dp",
                    "screen_foldable_posture",
                ),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_window_size_class",
                section = section,
                key = context.getString(R.string.text_window_size_class),
                value = "$widthClass × $heightClass",
                description = context.getString(R.string.desc_window_size_class),
                apiRef = "currentWindowAdaptiveInfoV2().windowSizeClass",
                developerTip = windowTip,
                visualKind = SpecVisualKind.WINDOW_SIZE_CLASS,
                related = listOf("screen_window_size_dp", "screen_smallest_width_dp"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_foldable_posture",
                section = section,
                key = context.getString(R.string.text_foldable_posture),
                value = context.getString(snapshot.foldablePosture.labelRes),
                description = context.getString(R.string.desc_foldable_posture),
                apiRef = "WindowInfoTracker.windowLayoutInfo() · FoldingFeature",
                related = listOf("screen_window_size_dp", "screen_window_size_class"),
            ),
        )
    }

    private fun addScreenDensityEntries(
        context: Context,
        conf: Configuration,
        metrics: DisplayMetrics,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        val bucketName = getDensityBucketName(metrics.densityDpi)
        entries.add(
            screenEntry(
                id = "screen_density",
                section = section,
                key = context.getString(R.string.text_screen_density),
                value = "${metrics.densityDpi} dpi ($bucketName)",
                description = context.getString(R.string.desc_screen_density),
                apiRef = "DisplayMetrics.densityDpi · res/drawable-${bucketName.lowercase(Locale.ROOT)}/",
                developerTip = context.getString(
                    R.string.detail_density_formula,
                    String.format(Locale.ROOT, "%.2f", metrics.density),
                    String.format(Locale.ROOT, "%.2f", metrics.density),
                ),
                visualKind = SpecVisualKind.DENSITY_SCALE,
                densityDpi = metrics.densityDpi,
                densityBucket = bucketName,
                related = listOf("screen_scale_factor", "screen_logical_size_dp", "display_0_physical_dpi"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_scale_factor",
                section = section,
                key = context.getString(R.string.text_scale_factor),
                value = metrics.density.toString(),
                description = context.getString(R.string.desc_scale_factor),
                apiRef = "DisplayMetrics.density · TypedValue.applyDimension(DIP, ...)",
                related = listOf("screen_density", "screen_font_scale_factor"),
            ),
        )

        val effectiveFontFactor = metrics.density * conf.fontScale
        entries.add(
            screenEntry(
                id = "screen_font_scale_factor",
                section = section,
                key = context.getString(R.string.text_font_scale_factor),
                value = String.format(Locale.ROOT, "%.3f", effectiveFontFactor),
                description = context.getString(R.string.desc_font_scale_factor),
                apiRef = "DisplayMetrics.density * Configuration.fontScale",
                related = listOf("screen_font_scale", "screen_scale_factor"),
            ),
        )
    }

    private fun addScreenConfigFlags(
        context: Context,
        conf: Configuration,
        section: String,
        entries: MutableList<SpecEntry>,
    ) {
        entries.add(
            screenEntry(
                id = "screen_font_scale",
                section = section,
                key = context.getString(R.string.text_font_scale),
                value = conf.fontScale.toString(),
                description = context.getString(R.string.desc_font_scale),
                apiRef = "Configuration.fontScale · LocalDensity.current.fontScale",
                visualKind = SpecVisualKind.FONT_SCALE,
                fontScale = conf.fontScale,
                related = listOf("screen_font_scale_factor"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_size",
                section = section,
                key = context.getString(R.string.screen_size),
                value = getScreenSizeLabel(context, conf),
                description = context.getString(R.string.desc_screen_size),
                apiRef = "Configuration.screenLayout & SCREENLAYOUT_SIZE_MASK",
                related = listOf("screen_length", "screen_smallest_width_dp"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_length",
                section = section,
                key = context.getString(R.string.text_screen_length),
                value = getScreenLengthLabel(context, conf),
                description = context.getString(R.string.desc_screen_length),
                apiRef = "Configuration.screenLayout & SCREENLAYOUT_LONG_MASK",
                related = listOf("screen_size"),
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_touch_type",
                section = section,
                key = context.getString(R.string.text_screen_touch_type),
                value = getTouchscreenLabel(context, conf),
                description = context.getString(R.string.desc_touch_type),
                apiRef = "Configuration.touchscreen",
            ),
        )
        entries.add(
            screenEntry(
                id = "screen_layout_direction",
                section = section,
                key = context.getString(R.string.text_screen_layout_direction),
                value = getLayoutDirectionLabel(context, conf),
                description = context.getString(R.string.desc_layout_direction),
                apiRef = "Configuration.layoutDirection · LocalLayoutDirection",
            ),
        )
    }

    private fun getMemoryInfo(context: Context): List<SpecEntry> {
        val section = context.getString(R.string.text_device_memory)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val memInfo = am?.let { mgr -> ActivityManager.MemoryInfo().also { mgr.getMemoryInfo(it) } }
        val usedAdvertisedMem = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && (memInfo?.advertisedMem ?: 0L) > 0L
        val totalRamBytes = memInfo?.let { if (usedAdvertisedMem) it.advertisedMem else it.totalMem } ?: 0L
        val relatedMem = listOf("hw_total_ram", "hw_memory_class", "hw_max_memory", "hw_low_ram")
        val maxAllowedBytes = Runtime.getRuntime().maxMemory().takeIf { it != Long.MAX_VALUE } ?: DEFAULT_MEMORY_BYTES
        val ramEntry = memInfo?.takeIf { totalRamBytes > 0L }?.let { info ->
            hardwareEntry(
                id = "hw_total_ram",
                section = section,
                key = context.getString(R.string.text_total_ram),
                value = context.getString(
                    R.string.text_ram_total_avail,
                    formatByteSize(context, totalRamBytes),
                    formatByteSize(context, info.availMem),
                ),
                description = context.getString(R.string.desc_total_ram),
                apiRef = "ActivityManager.getMemoryInfo() · advertisedMem / totalMem / availMem",
                developerTip = context.getString(if (usedAdvertisedMem) R.string.tip_total_ram_advertised else R.string.tip_total_ram_legacy),
                totalRamBytes = totalRamBytes,
                related = relatedMem - "hw_total_ram",
            )
        }
        return listOfNotNull(
            ramEntry,
            hardwareEntry(
                id = "hw_memory_class",
                section = section,
                key = context.getString(R.string.text_device_memory_class_mb),
                value = context.getString(R.string.text_x_mb, (getMemoryClassBytes(am) / BYTES_PER_MB).roundToInt().toString()),
                description = context.getString(R.string.desc_memory_class),
                apiRef = "ActivityManager.getMemoryClass()",
                related = relatedMem - "hw_memory_class",
            ),
            hardwareEntry(
                id = "hw_max_memory",
                section = section,
                key = context.getString(R.string.text_device_max_memory_mb),
                value = context.getString(R.string.text_x_mb, (maxAllowedBytes / BYTES_PER_MB).roundToInt().toString()),
                description = context.getString(R.string.desc_max_memory),
                apiRef = "Runtime.getRuntime().maxMemory()",
                related = relatedMem - "hw_max_memory",
            ),
            hardwareEntry(
                id = "hw_low_ram",
                section = section,
                key = context.getString(R.string.text_low_ram_device),
                value = context.getString(if (isLowRam) R.string.text_low_ram_device_yes else R.string.text_low_ram_device_no),
                description = context.getString(R.string.desc_low_ram),
                apiRef = "ActivityManager.isLowRamDevice()",
                developerTip = context.getString(if (isLowRam) R.string.tip_low_ram_true else R.string.tip_low_ram_false),
                related = relatedMem - "hw_low_ram",
            ),
            MemoryPageSizeSpecCollector.collectEntry(context, section),
        )
    }

    private fun getProcessorInfo(context: Context): List<SpecEntry> {
        val section = context.getString(R.string.text_processor)
        val entries = ArrayList<SpecEntry>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manufacturer = Build.SOC_MANUFACTURER.trim().takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
            val model = Build.SOC_MODEL.trim().takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
            val socLabel = when {
                manufacturer != null && model != null && model.startsWith(manufacturer, ignoreCase = true) -> model
                manufacturer != null && model != null -> "$manufacturer $model"
                else -> model ?: manufacturer
            }
            if (!socLabel.isNullOrBlank()) {
                entries.add(
                    hardwareEntry(
                        id = "hw_soc_model",
                        section = section,
                        key = context.getString(R.string.text_soc_model),
                        value = socLabel,
                        description = context.getString(R.string.desc_soc_model),
                        apiRef = "Build.SOC_MANUFACTURER · Build.SOC_MODEL",
                        related = listOf("hw_cpu_cores", "hw_supported_abis", "device_hardware"),
                    ),
                )
            }
        }

        val cores = Runtime.getRuntime().availableProcessors()
        entries.add(
            hardwareEntry(
                id = "hw_cpu_cores",
                section = section,
                key = context.getString(R.string.text_cpu_cores),
                value = context.getString(R.string.text_x_cores, cores),
                description = context.getString(R.string.desc_cpu_cores),
                apiRef = "Runtime.getRuntime().availableProcessors()",
                related = listOf("hw_soc_model", "hw_supported_abis"),
            ),
        )
        return entries
    }

    private fun getStorageInfo(context: Context): List<SpecEntry> {
        val stats = runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            statFs.totalBytes to statFs.availableBytes
        }.getOrNull() ?: return emptyList()
        val (totalBytes, availableBytes) = stats
        if (totalBytes <= 0L) return emptyList()

        return listOf(
            hardwareEntry(
                id = "hw_internal_storage",
                section = context.getString(R.string.text_storage),
                key = context.getString(R.string.text_internal_storage),
                value = context.getString(
                    R.string.text_storage_total_avail,
                    formatByteSize(context, totalBytes),
                    formatByteSize(context, availableBytes),
                ),
                description = context.getString(R.string.desc_internal_storage),
                apiRef = "StatFs(Environment.getDataDirectory()).totalBytes / availableBytes",
                developerTip = context.getString(R.string.tip_internal_storage),
                related = listOf("hw_total_ram"),
            ),
        )
    }

    private fun getAbiInfo(context: Context): List<SpecEntry> {
        val abis = Build.SUPPORTED_ABIS.toList()
        return listOf(
            hardwareEntry(
                id = "hw_supported_abis",
                section = context.getString(R.string.text_application_binary_interface),
                key = context.getString(R.string.text_supported_abis),
                value = Build.SUPPORTED_ABIS.contentToString(),
                description = context.getString(R.string.desc_supported_abis),
                apiRef = "android.os.Build.SUPPORTED_ABIS",
                visualKind = if (abis.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                chipValues = abis,
                related = listOf("device_hardware", "hw_soc_model", "hw_memory_page_size"),
            ),
        )
    }

    private fun getGraphicsInfo(
        context: Context,
        gpuSnapshot: GpuSpecCollector.GpuSnapshot? = null,
    ): List<SpecEntry> {
        val section = context.getString(R.string.text_graphics)
        val entries = ArrayList<SpecEntry>()
        if (gpuSnapshot != null) {
            entries.addAll(GpuSpecCollector.buildEntries(context, gpuSnapshot))
        }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
            val info = am.deviceConfigurationInfo
            entries.add(
                hardwareEntry(
                    id = "hw_opengl_version",
                    section = section,
                    key = context.getString(R.string.text_openg_gl_version),
                    value = context.getString(R.string.text_opengl_es, info.glEsVersion),
                    description = context.getString(R.string.desc_opengl_version),
                    apiRef = "ActivityManager.deviceConfigurationInfo.glEsVersion",
                    related = listOf("hw_gpu_renderer", "hw_vulkan_version", "display_0_hdr", "display_0_wide_color_gamut"),
                ),
            )
        }

        val features = runCatching { context.packageManager.systemAvailableFeatures }.getOrNull().orEmpty()
        val vulkanVersionFeature = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
        val vulkanLevelFeature = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
        val vulkanValue = if (vulkanVersionFeature != null && vulkanVersionFeature.version > 0) {
            val versionStr = formatVulkanVersion(vulkanVersionFeature.version)
            if (vulkanLevelFeature != null && vulkanLevelFeature.version >= 0) {
                context.getString(R.string.text_vulkan_version_level, versionStr, vulkanLevelFeature.version)
            } else {
                context.getString(R.string.text_vulkan_version_only, versionStr)
            }
        } else {
            context.getString(R.string.text_not_supported)
        }
        entries.add(
            hardwareEntry(
                id = "hw_vulkan_version",
                section = section,
                key = context.getString(R.string.text_vulkan_version),
                value = vulkanValue,
                description = context.getString(R.string.desc_vulkan_version),
                apiRef = "PackageManager.FEATURE_VULKAN_HARDWARE_VERSION / LEVEL",
                related = listOf("hw_gpu_renderer", "hw_opengl_version", "xr_platform_apis"),
            ),
        )
        return entries
    }

    private fun getDisplayContextMetrics(context: Context, display: Display): DisplayMetrics =
        try {
            context.createDisplayContext(display).resources.displayMetrics
        } catch (_: Exception) {
            context.resources.displayMetrics
        }

    private fun getDisplayOrientation(context: Context, display: Display): Int =
        if (display.displayId == Display.DEFAULT_DISPLAY) {
            context.resources.configuration.orientation
        } else {
            try {
                context.createDisplayContext(display).resources.configuration.orientation
            } catch (_: Exception) {
                context.resources.configuration.orientation
            }
        }

    internal fun formatBuildVersionName(
        release: String,
        codename: String,
        previewSdkInt: Int,
    ): String {
        val cleanRelease = release.trim()
        val cleanCodename = codename.trim()
        return when {
            cleanCodename.equals("REL", ignoreCase = true) || cleanCodename.isEmpty() -> cleanRelease
            previewSdkInt > 0 && cleanRelease.isNotEmpty() && !cleanRelease.equals(cleanCodename, ignoreCase = true) ->
                "$cleanRelease ($cleanCodename)"
            else -> cleanCodename
        }
    }

    private fun getAndroidVersionName(context: Context): String {
        val sdkInt = Build.VERSION.SDK_INT
        val minorSdk = if (sdkInt >= Build.VERSION_CODES.BAKLAVA) {
            Build.getMinorSdkVersion(Build.VERSION.SDK_INT_FULL)
        } else {
            0
        }
        val sdkNumber = formatSdkLevelNumber(sdkInt, minorSdk)
        val versionName = getAndroidVersionLabel(sdkInt)
        val isPreview = Build.VERSION.PREVIEW_SDK_INT > 0
        return when {
            !versionName.isNullOrEmpty() && isPreview ->
                context.getString(R.string.text_api_level_x_y_preview, sdkNumber, versionName)
            !versionName.isNullOrEmpty() ->
                context.getString(R.string.text_api_level_x_y, sdkNumber, versionName)
            isPreview ->
                context.getString(R.string.text_api_level_x_preview, sdkNumber)
            else -> sdkNumber
        }
    }

    @Suppress("DEPRECATION")
    private fun getLegacySerialIfAvailable(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return null
        }
        val serial = Build.SERIAL
        return if (!serial.isNullOrBlank() && serial != "unknown") serial else null
    }

    @Suppress("DEPRECATION")
    private fun getSupportedHdrNames(display: Display): List<String>? {
        val supportedTypes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            display.mode.supportedHdrTypes
        } else {
            display.hdrCapabilities?.supportedHdrTypes ?: return null
        }
        return buildList {
            for (hdrType in supportedTypes) {
                when (hdrType) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> add("Dolby Vision")
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> add("HDR10")
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> add("HDR10+")
                    Display.HdrCapabilities.HDR_TYPE_HLG -> add("HLG")
                }
            }
        }
    }

    private fun getDisplayType(context: Context, display: Display): String = when {
        display.displayId == Display.DEFAULT_DISPLAY -> context.getString(R.string.text_display_type_built_in)
        display.flags and Display.FLAG_PRESENTATION != 0 -> context.getString(R.string.text_display_type_external)
        else -> context.getString(R.string.text_display_type_virtual)
    }

    private fun getOrientationLabel(context: Context, orientation: Int): String = when (orientation) {
        Configuration.ORIENTATION_LANDSCAPE -> context.getString(R.string.text_orientation_landscape)
        Configuration.ORIENTATION_PORTRAIT -> context.getString(R.string.text_orientation_portrait)
        Configuration.ORIENTATION_SQUARE -> context.getString(R.string.text_orientation_square)
        else -> context.getString(R.string.text_orientation_unknown)
    }

    private fun getScreenSizeLabel(context: Context, conf: Configuration): String =
        when (conf.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) {
            Configuration.SCREENLAYOUT_SIZE_NORMAL -> context.getString(R.string.text_screen_normal_caps)
            Configuration.SCREENLAYOUT_SIZE_SMALL -> context.getString(R.string.text_screen_small_caps)
            Configuration.SCREENLAYOUT_SIZE_LARGE -> context.getString(R.string.text_screen_large_caps)
            Configuration.SCREENLAYOUT_SIZE_XLARGE -> context.getString(R.string.text_screen_xlarge_caps)
            else -> context.getString(R.string.text_screen_unknown_caps)
        }

    private fun getScreenLengthLabel(context: Context, conf: Configuration): String =
        when (conf.screenLayout and Configuration.SCREENLAYOUT_LONG_MASK) {
            Configuration.SCREENLAYOUT_LONG_YES -> context.getString(R.string.screen_length_long_caps)
            Configuration.SCREENLAYOUT_LONG_NO -> context.getString(R.string.screen_length_notlong_caps)
            else -> context.getString(R.string.screen_length_unknown_caps)
        }

    private fun getTouchscreenLabel(context: Context, conf: Configuration): String = when (conf.touchscreen) {
        Configuration.TOUCHSCREEN_FINGER -> context.getString(R.string.touchscreen_finger)
        Configuration.TOUCHSCREEN_NOTOUCH -> context.getString(R.string.touchscreen_no_touch)
        else -> context.getString(R.string.touchscreen_unknown)
    }

    private fun getLayoutDirectionLabel(context: Context, conf: Configuration): String =
        if (conf.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            context.getString(R.string.screen_layout_direction_right_to_left)
        } else {
            context.getString(R.string.screen_layout_direction_left_to_right)
        }

    private fun getWindowWidthTip(context: Context, widthDp: Int): String = when (widthSizeClassIndex(widthDp)) {
        WIDTH_CLASS_XL -> context.getString(R.string.tip_window_width_xl)
        WIDTH_CLASS_LARGE -> context.getString(R.string.tip_window_width_large)
        WIDTH_CLASS_EXPANDED -> context.getString(R.string.tip_window_width_expanded)
        WIDTH_CLASS_MEDIUM -> context.getString(R.string.tip_window_width_medium)
        else -> context.getString(R.string.tip_window_width_compact)
    }

    private fun getMemoryClassBytes(activityManager: ActivityManager?): Long =
        if (activityManager != null) {
            activityManager.memoryClass * BYTES_PER_MB.toLong()
        } else {
            DEFAULT_MEMORY_BYTES
        }

    @Suppress("LongParameterList")
    private fun deviceEntry(
        id: String,
        section: String,
        key: String,
        value: String,
        description: String,
        apiRef: String? = null,
        related: List<String> = emptyList(),
    ) = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = section,
        key = key,
        value = value,
        description = description,
        apiReference = apiRef,
        relatedIds = related,
    )

    @Suppress("LongParameterList")
    private fun displayEntry(
        id: String,
        section: String,
        key: String,
        value: String,
        description: String,
        apiRef: String? = null,
        developerTip: String? = null,
        visualKind: SpecVisualKind = SpecVisualKind.NONE,
        chipValues: List<String> = emptyList(),
        resolutionExplainer: ResolutionExplainerDetail? = null,
        related: List<String> = emptyList(),
    ) = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.DISPLAY,
        sectionTitle = section,
        key = key,
        value = value,
        description = description,
        apiReference = apiRef,
        developerTip = developerTip,
        visualKind = visualKind,
        chipValues = chipValues,
        resolutionExplainer = resolutionExplainer,
        relatedIds = related,
    )

    @Suppress("LongParameterList")
    private fun screenEntry(
        id: String,
        section: String,
        key: String,
        value: String,
        description: String,
        apiRef: String? = null,
        developerTip: String? = null,
        visualKind: SpecVisualKind = SpecVisualKind.NONE,
        densityDpi: Int? = null,
        densityBucket: String? = null,
        fontScale: Float? = null,
        resolutionExplainer: ResolutionExplainerDetail? = null,
        related: List<String> = emptyList(),
    ) = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.SCREEN,
        sectionTitle = section,
        key = key,
        value = value,
        description = description,
        apiReference = apiRef,
        developerTip = developerTip,
        visualKind = visualKind,
        densityDpi = densityDpi,
        densityBucket = densityBucket,
        fontScale = fontScale,
        resolutionExplainer = resolutionExplainer,
        relatedIds = related,
    )

    @Suppress("LongParameterList")
    private fun hardwareEntry(
        id: String,
        section: String,
        key: String,
        value: String,
        description: String,
        apiRef: String? = null,
        developerTip: String? = null,
        visualKind: SpecVisualKind = SpecVisualKind.NONE,
        totalRamBytes: Long? = null,
        chipValues: List<String> = emptyList(),
        related: List<String> = emptyList(),
    ) = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = section,
        key = key,
        value = value,
        description = description,
        apiReference = apiRef,
        developerTip = developerTip,
        visualKind = visualKind,
        totalRamBytes = totalRamBytes,
        chipValues = chipValues,
        relatedIds = related,
    )
}
