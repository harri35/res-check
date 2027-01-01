package com.harrikirik.rescheck.util

import android.content.Context
import android.os.Build
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.CameraHardwareLevel
import com.harrikirik.rescheck.model.DeviceHighlight
import com.harrikirik.rescheck.model.DeviceOverviewHighlights
import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VideoCodecDetail
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Analyzes collected device specs to surface genuine positive highlights and build
 * developer email / social share drafts.
 */
object DeviceHighlightsAnalyzer {

    const val DEVELOPER_EMAIL = "harri35@gmail.com"
    const val THREADS_HANDLE = "@harrikirik"
    const val BLUESKY_HANDLE = "@harri35.bsky.social"
    const val THREADS_PROFILE_URL = "https://www.threads.com/@harrikirik"
    const val BLUESKY_PROFILE_URL = "https://bsky.app/profile/harri35.bsky.social"
    const val PROJECT_WEBSITE_URL = "https://harrikirik.net/rescheck"

    private const val THREADS_INTENT_BASE = "https://www.threads.com/intent/post?text="
    private const val BLUESKY_INTENT_BASE = "https://bsky.app/intent/compose?text="

    private const val MAX_HIGHLIGHTS = 4
    private const val MAX_HIGHLIGHTS_WEAR = 3
    private const val MIN_HIGHLIGHTS = 2
    private const val ULTRA_REFRESH_HZ = 115f
    private const val SMOOTH_REFRESH_HZ = 85f
    private const val SHARP_DPI_THRESHOLD = 400
    private const val MIN_REALISTIC_PHYSICAL_PPI = 72f
    private const val MAX_REALISTIC_PHYSICAL_PPI = 1200f
    private const val MAX_LOGICAL_DPI_ZOOM_RATIO = 1.2f
    private const val BIG_SCREEN_SW_DP = 600
    private const val BIG_SCREEN_INCHES = 7.5f
    private const val COMPACT_MAX_INCHES = 6.3f
    private const val MODERN_ANDROID_SDK = 34
    private const val HIGH_SYSTEM_RAM_BYTES = 7L * 1024L * 1024L * 1024L
    private const val GENEROUS_MEMORY_MB = 512f
    private const val GENEROUS_MEMORY_CLASS_MB = 256f
    private const val MULTI_MODE_MIN_COUNT = 2
    private const val WEAR_RICH_SENSOR_MIN_COUNT = 3
    private const val WEAR_SENSOR_PREVIEW_COUNT = 3
    private const val OPENGL_3 = 3.0f
    private val FIRST_NUMBER_REGEX = Regex("""\d+(?:\.\d+)?""")

    data class CameraHighlightLabels(val raw: String = "RAW", val tenBitHdr: String = "10-bit HDR", val ois: String = "OIS")

    data class HighlightSpec(
        val category: HighlightCategory,
        @param:StringRes val titleRes: Int,
        val titleArgs: List<Any> = emptyList(),
        @param:StringRes val subtitleRes: Int = 0,
        @param:PluralsRes val subtitlePluralsRes: Int? = null,
        val subtitleQuantity: Int? = null,
        val subtitleArgs: List<Any> = emptyList(),
    ) {
        init {
            require(subtitleRes != 0 || (subtitlePluralsRes != null && subtitleQuantity != null)) {
                "HighlightSpec requires either subtitleRes or subtitlePluralsRes with subtitleQuantity"
            }
        }
    }

    data class ResolvedHighlights(val modelName: String, @param:StringRes val funFactRes: Int?, val specs: List<HighlightSpec>)

    data class DeviceIdentity(
        val deviceCodename: String = Build.DEVICE,
        val model: String = Build.MODEL,
        val manufacturer: String = Build.MANUFACTURER,
        val sdkInt: Int = Build.VERSION.SDK_INT,
    )

    fun analyze(
        context: Context,
        entries: List<SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        identity: DeviceIdentity = DeviceIdentity(),
    ): DeviceOverviewHighlights {
        val resolved = resolveHighlights(
            entries = entries,
            snapshot = snapshot,
            identity = identity,
            yesLabel = context.getString(R.string.text_yes),
            noTouchLabel = context.getString(R.string.touchscreen_no_touch),
            formatRamLabel = { bytes -> InfoUtil.formatByteSize(context, bytes) },
            cameraLabels = CameraHighlightLabels(
                raw = context.getString(R.string.camera_cap_raw),
                tenBitHdr = context.getString(R.string.camera_cap_10bit_hdr),
                ois = context.getString(R.string.camera_cap_ois),
            ),
        )
        val funFact = resolved.funFactRes?.let { context.getString(it) }
        val highlights = resolved.specs.map { spec ->
            val subtitle = if (spec.subtitlePluralsRes != null && spec.subtitleQuantity != null) {
                formatQuantityString(context, spec.subtitlePluralsRes, spec.subtitleQuantity, spec.subtitleArgs)
            } else {
                formatString(context, spec.subtitleRes, spec.subtitleArgs)
            }
            DeviceHighlight(
                category = spec.category,
                title = formatString(context, spec.titleRes, spec.titleArgs),
                subtitle = subtitle,
            )
        }
        return DeviceOverviewHighlights(
            modelName = resolved.modelName,
            funFact = funFact,
            highlights = highlights,
        )
    }

    @Suppress("LongParameterList")
    fun resolveHighlights(
        entries: List<SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        identity: DeviceIdentity,
        yesLabel: String = "Yes",
        noTouchLabel: String = "No touch",
        formatRamLabel: (Long) -> String = InfoUtil::formatBytesGb,
        cameraLabels: CameraHighlightLabels = CameraHighlightLabels(),
    ): ResolvedHighlights {
        val byId = entries.associateBy { it.id }
        val modelName = byId["device_model"]?.value?.ifBlank { identity.model } ?: identity.model
        val deviceCodename = byId["device_device"]?.value?.ifBlank { identity.deviceCodename }
            ?: identity.deviceCodename
        val manufacturer = byId["device_manufacturer"]?.value?.ifBlank { identity.manufacturer }
            ?: identity.manufacturer
        val isXrDevice = snapshot.xrSnapshot.isXrSessionActive ||
            byId["xr_platform_apis"] != null ||
            byId["xr_space_mode"] != null
        val isWatchDevice = byId["wear_screen_shape"] != null || byId["wear_size_tier"] != null
        val funFactRes = DeviceFunFactCatalog.findFactRes(
            device = deviceCodename,
            model = modelName,
            manufacturer = manufacturer,
            isXrDevice = isXrDevice,
            isWatchDevice = isWatchDevice,
        )
        val candidates = ArrayList<HighlightSpec>()
        if (isXrDevice) {
            collectXrHighlights(byId, snapshot, candidates)
        }
        if (isWatchDevice) {
            collectWearHighlights(byId, candidates)
        }
        addFormFactorHighlight(byId, snapshot, candidates)
        collectPrimaryDisplayHighlights(byId, yesLabel, candidates)
        if (!isWatchDevice) {
            MediaAndCameraHighlights.resolveCamera(byId.values.mapNotNull { it.cameraDetail }, cameraLabels)
                ?.let { candidates.add(it) }
            MediaAndCameraHighlights.resolveVideo(byId)?.let { candidates.add(it) }
            MediaAndCameraHighlights.resolveAudio(byId)?.let { candidates.add(it) }
        }
        addModernAndroidHighlight(identity.sdkInt, candidates)
        addDensityHighlight(byId["screen_density"], byId["display_0_physical_dpi"], candidates)
        addMemoryAndArchitectureHighlights(byId, formatRamLabel, candidates)
        addAdaptiveModesAndFallbacks(byId, yesLabel, noTouchLabel, isXrDevice, isWatchDevice, candidates)
        val limit = if (isWatchDevice) MAX_HIGHLIGHTS_WEAR else MAX_HIGHLIGHTS
        return ResolvedHighlights(
            modelName = modelName,
            funFactRes = funFactRes,
            specs = candidates.take(limit),
        )
    }

    data class EmailOsSummarySpec(@param:StringRes val templateRes: Int, val args: List<Any> = emptyList())

    fun resolveEmailOsSummary(releaseOrCodename: String?, sdkInt: Int): EmailOsSummarySpec {
        val cleanRelease = releaseOrCodename
            ?.trim()
            ?.removePrefix("Android ")
            ?.removePrefix("android ")
            ?.trim()
            ?.takeUnless { it.isEmpty() || it.equals("unknown", ignoreCase = true) }
        return when {
            cleanRelease != null && sdkInt > 0 -> EmailOsSummarySpec(
                R.string.email_os_summary_release_and_api,
                listOf(cleanRelease, sdkInt),
            )
            cleanRelease != null -> EmailOsSummarySpec(
                R.string.email_os_summary_release_only,
                listOf(cleanRelease),
            )
            sdkInt > 0 -> EmailOsSummarySpec(
                R.string.email_os_summary_api_only,
                listOf(sdkInt),
            )
            else -> EmailOsSummarySpec(R.string.email_os_summary_fallback)
        }
    }

    fun formatEmailOsSummary(context: Context, releaseOrCodename: String?, sdkInt: Int): String {
        val spec = resolveEmailOsSummary(releaseOrCodename, sdkInt)
        return formatString(context, spec.templateRes, spec.args)
    }

    fun formatEmailDeviceName(manufacturer: String?, modelName: String?): String {
        val cleanModel = modelName?.trim()?.takeUnless { it.isEmpty() || it.equals("unknown", ignoreCase = true) }
        val cleanManufacturer = normalizeManufacturer(manufacturer)
        return when {
            cleanModel == null -> cleanManufacturer.orEmpty()
            cleanManufacturer == null -> cleanModel
            cleanModel.contains(cleanManufacturer, ignoreCase = true) -> cleanModel
            else -> "$cleanManufacturer $cleanModel"
        }
    }

    fun buildDeveloperEmailSubject(context: Context, modelName: String): String =
        context.getString(R.string.email_developer_subject, modelName)

    fun buildDeveloperEmailBody(
        context: Context,
        highlights: DeviceOverviewHighlights,
        osSummary: String,
        deviceName: String = highlights.modelName,
    ): String = buildString {
        append(context.getString(R.string.email_developer_body_intro, deviceName, osSummary))
        append("\n\n")
        append(context.getString(R.string.email_developer_body_highlights_header))
        highlights.funFact?.let {
            append("\n• ")
            append(it)
        }
        highlights.highlights.forEach { item ->
            append("\n• ")
            append(item.title)
        }
        append("\n\n")
        append(context.getString(R.string.email_developer_body_feedback_prompt))
        append("\n")
    }

    fun buildSocialShareText(
        context: Context,
        highlights: DeviceOverviewHighlights,
        mentionHandle: String,
        deviceName: String = highlights.modelName,
    ): String {
        val leadHighlight = highlights.funFact
            ?: highlights.highlights.firstOrNull()?.title
            ?: deviceName
        return context.getString(
            R.string.social_share_template,
            deviceName,
            leadHighlight,
            mentionHandle,
        )
    }

    private fun normalizeManufacturer(raw: String?): String? {
        val trimmed = raw?.trim()?.takeUnless { it.isEmpty() || it.equals("unknown", ignoreCase = true) } ?: return null
        return if (trimmed.all { it.isLowerCase() || !it.isLetter() }) {
            trimmed.replaceFirstChar { it.titlecase(Locale.ROOT) }
        } else {
            trimmed
        }
    }

    fun buildThreadsComposeUrl(postText: String): String = THREADS_INTENT_BASE + encodeQueryParam(postText)

    fun buildBlueskyComposeUrl(postText: String): String = BLUESKY_INTENT_BASE + encodeQueryParam(postText)

    private fun collectPrimaryDisplayHighlights(
        byId: Map<String, SpecEntry>,
        yesLabel: String,
        out: MutableList<HighlightSpec>,
    ) {
        addRefreshRateHighlight(byId["display_0_refresh_rate"], out)
        addColorHighlight(byId["display_0_hdr"], byId["display_0_wide_color_gamut"], yesLabel, out)
    }

    private fun addRefreshRateHighlight(entry: SpecEntry?, out: MutableList<HighlightSpec>) {
        val hz = parseFirstFloat(entry?.value) ?: return
        val rounded = hz.roundToInt().toString()
        when {
            hz >= ULTRA_REFRESH_HZ -> out.add(
                HighlightSpec(
                    category = HighlightCategory.REFRESH_RATE,
                    titleRes = R.string.highlight_refresh_ultra_title,
                    titleArgs = listOf(rounded),
                    subtitleRes = R.string.highlight_refresh_ultra_sub,
                ),
            )
            hz >= SMOOTH_REFRESH_HZ -> out.add(
                HighlightSpec(
                    category = HighlightCategory.REFRESH_RATE,
                    titleRes = R.string.highlight_refresh_smooth_title,
                    titleArgs = listOf(rounded),
                    subtitleRes = R.string.highlight_refresh_smooth_sub,
                ),
            )
        }
    }

    private fun addColorHighlight(
        hdrEntry: SpecEntry?,
        wideColorEntry: SpecEntry?,
        yesLabel: String,
        out: MutableList<HighlightSpec>,
    ) {
        if (hdrEntry != null && hdrEntry.chipValues.isNotEmpty()) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.HDR_COLOR,
                    titleRes = R.string.highlight_hdr_title,
                    subtitleRes = R.string.highlight_hdr_sub,
                    subtitleArgs = listOf(hdrEntry.chipValues.joinToString(", ")),
                ),
            )
        } else if (isAffirmative(wideColorEntry?.value, yesLabel)) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.HDR_COLOR,
                    titleRes = R.string.highlight_wide_color_title,
                    subtitleRes = R.string.highlight_wide_color_sub,
                ),
            )
        }
    }

    private fun addDensityHighlight(
        densityEntry: SpecEntry?,
        physicalDpiEntry: SpecEntry?,
        out: MutableList<HighlightSpec>,
    ) {
        val dpi = densityEntry?.densityDpi ?: return
        if (dpi < SHARP_DPI_THRESHOLD) return
        val physicalPpi = parsePhysicalPpi(physicalDpiEntry) ?: return
        if (physicalPpi < SHARP_DPI_THRESHOLD) return
        val displayedDpi = if (dpi > physicalPpi * MAX_LOGICAL_DPI_ZOOM_RATIO) {
            physicalPpi.roundToInt()
        } else {
            dpi
        }
        val bucket = densityEntry.densityBucket.orEmpty().ifBlank { "${displayedDpi}dpi" }
        out.add(
            HighlightSpec(
                category = HighlightCategory.DISPLAY_CLARITY,
                titleRes = R.string.highlight_sharp_dpi_title,
                titleArgs = listOf(displayedDpi),
                subtitleRes = R.string.highlight_sharp_dpi_sub,
                subtitleArgs = listOf(bucket),
            ),
        )
    }

    private fun parsePhysicalPpi(entry: SpecEntry?): Float? {
        val raw = entry?.value?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val values = FIRST_NUMBER_REGEX.findAll(raw)
            .mapNotNull { it.value.toFloatOrNull() }
            .filter { it in MIN_REALISTIC_PHYSICAL_PPI..MAX_REALISTIC_PHYSICAL_PPI }
            .toList()
        if (values.isEmpty()) return null
        return values.average().toFloat()
    }

    private fun addModernAndroidHighlight(sdkInt: Int, out: MutableList<HighlightSpec>) {
        if (sdkInt >= MODERN_ANDROID_SDK) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.ANDROID_VERSION,
                    titleRes = R.string.highlight_modern_android_title,
                    titleArgs = listOf(sdkInt),
                    subtitleRes = R.string.highlight_modern_android_sub,
                ),
            )
        }
    }

    private fun addFormFactorHighlight(
        byId: Map<String, SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        out: MutableList<HighlightSpec>,
    ) {
        val smallestWidthDp = parseFirstFloat(byId["screen_smallest_width_dp"]?.value)?.roundToInt() ?: 0
        val physicalInches = parseFirstFloat(byId["display_0_physical_size"]?.value)
        val sizeLabel = byId["display_0_physical_size"]?.value?.ifBlank { "${smallestWidthDp}dp" }
            ?: "${smallestWidthDp}dp"

        when {
            snapshot.foldablePosture != FoldablePosture.NOT_FOLDABLE -> out.add(
                HighlightSpec(
                    category = HighlightCategory.FORM_FACTOR,
                    titleRes = R.string.highlight_foldable_title,
                    subtitleRes = R.string.highlight_foldable_sub,
                ),
            )
            snapshot.displayCount > 1 -> out.add(
                HighlightSpec(
                    category = HighlightCategory.FORM_FACTOR,
                    titleRes = R.string.highlight_multidisplay_title,
                    titleArgs = listOf(snapshot.displayCount),
                    subtitleRes = R.string.highlight_multidisplay_sub,
                ),
            )
            smallestWidthDp >= BIG_SCREEN_SW_DP || (physicalInches != null && physicalInches >= BIG_SCREEN_INCHES) -> out.add(
                HighlightSpec(
                    category = HighlightCategory.FORM_FACTOR,
                    titleRes = R.string.highlight_big_screen_title,
                    subtitleRes = R.string.highlight_big_screen_sub,
                    subtitleArgs = listOf(sizeLabel),
                ),
            )
        }
    }

    private fun collectXrHighlights(
        byId: Map<String, SpecEntry>,
        snapshot: LiveEnvironmentSnapshot,
        out: MutableList<HighlightSpec>,
    ) {
        val apisLabel = byId["xr_platform_apis"]?.value?.ifBlank { null }
            ?: byId["xr_space_mode"]?.value?.ifBlank { null }
            ?: "Spatial UI"
        out.add(
            HighlightSpec(
                category = HighlightCategory.XR_SPATIAL,
                titleRes = R.string.highlight_xr_spatial_title,
                subtitleRes = R.string.highlight_xr_spatial_sub,
                subtitleArgs = listOf(apisLabel),
            ),
        )

        when (snapshot.xrSnapshot.displayBlendMode) {
            XrSpecCollector.BLEND_ALPHA -> out.add(
                HighlightSpec(
                    category = HighlightCategory.XR_SPATIAL,
                    titleRes = R.string.highlight_xr_passthrough_title,
                    subtitleRes = R.string.highlight_xr_passthrough_sub,
                ),
            )
            XrSpecCollector.BLEND_ADDITIVE -> out.add(
                HighlightSpec(
                    category = HighlightCategory.XR_SPATIAL,
                    titleRes = R.string.highlight_xr_additive_title,
                    subtitleRes = R.string.highlight_xr_additive_sub,
                ),
            )
        }
    }

    private fun collectWearHighlights(
        byId: Map<String, SpecEntry>,
        out: MutableList<HighlightSpec>,
    ) {
        val sensors = byId["wear_sensors_summary"]?.chipValues.orEmpty()
        if (sensors.size >= WEAR_RICH_SENSOR_MIN_COUNT) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.WEAR_DEVICE,
                    titleRes = R.string.highlight_wear_sensors_title,
                    titleArgs = listOf(sensors.size),
                    subtitleRes = R.string.highlight_wear_sensors_sub,
                    subtitleArgs = listOf(sensors.take(WEAR_SENSOR_PREVIEW_COUNT).joinToString(", ")),
                ),
            )
        }
        val sizeTier = byId["wear_size_tier"]?.value.orEmpty()
        val widthDp = parseFirstFloat(sizeTier)?.roundToInt() ?: 0
        if (widthDp >= WearSpecCollector.WEAR_LARGE_SCREEN_BREAKPOINT_DP) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.WEAR_DEVICE,
                    titleRes = R.string.highlight_wear_large_canvas_title,
                    titleArgs = listOf(widthDp),
                    subtitleRes = R.string.highlight_wear_large_canvas_sub,
                ),
            )
        }
    }

    private fun addMemoryAndArchitectureHighlights(
        byId: Map<String, SpecEntry>,
        formatRamLabel: (Long) -> String,
        out: MutableList<HighlightSpec>,
    ) {
        val totalRamBytes = byId["hw_total_ram"]?.totalRamBytes ?: 0L
        if (totalRamBytes >= HIGH_SYSTEM_RAM_BYTES) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.SYSTEM_RAM,
                    titleRes = R.string.highlight_system_ram_title,
                    titleArgs = listOf(formatRamLabel(totalRamBytes)),
                    subtitleRes = R.string.highlight_system_ram_sub,
                ),
            )
        } else {
            val maxMemEntry = byId["hw_max_memory"]
            val memClassEntry = byId["hw_memory_class"]
            val maxMemMb = parseFirstFloat(maxMemEntry?.value) ?: 0f
            val memClassMb = parseFirstFloat(memClassEntry?.value) ?: 0f
            if (maxMemMb >= GENEROUS_MEMORY_MB || memClassMb >= GENEROUS_MEMORY_CLASS_MB) {
                val label = maxMemEntry?.value?.ifBlank { memClassEntry?.value.orEmpty() }.orEmpty()
                if (label.isNotEmpty()) {
                    out.add(
                        HighlightSpec(
                            category = HighlightCategory.MEMORY_HEADROOM,
                            titleRes = R.string.highlight_memory_title,
                            titleArgs = listOf(label),
                            subtitleRes = R.string.highlight_memory_sub,
                        ),
                    )
                }
            }
        }

        val abis = byId["hw_supported_abis"]?.chipValues.orEmpty()
        val has64Bit = abis.any { it.contains("64", ignoreCase = true) }
        val openGlValue = byId["hw_opengl_version"]?.value.orEmpty()
        val openGlMajor = parseFirstFloat(openGlValue) ?: 0f
        if (has64Bit && openGlMajor >= OPENGL_3) {
            val openGlVersionNumber = FIRST_NUMBER_REGEX.find(openGlValue)?.value ?: "3.0"
            out.add(
                HighlightSpec(
                    category = HighlightCategory.MODERN_ARCHITECTURE,
                    titleRes = R.string.highlight_arch_64_title,
                    titleArgs = listOf(openGlVersionNumber),
                    subtitleRes = R.string.highlight_arch_64_sub,
                ),
            )
        }
    }

    @Suppress("LongParameterList")
    private fun addAdaptiveModesAndFallbacks(
        byId: Map<String, SpecEntry>,
        yesLabel: String,
        noTouchLabel: String,
        isXrDevice: Boolean,
        isWatchDevice: Boolean,
        out: MutableList<HighlightSpec>,
    ) {
        val modesCount = byId["display_0_supported_modes"]?.chipValues?.size ?: 0
        if (modesCount >= MULTI_MODE_MIN_COUNT) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.ADAPTIVE_MODES,
                    titleRes = R.string.highlight_adaptive_modes_title,
                    subtitleRes = R.string.highlight_adaptive_modes_sub,
                    subtitleArgs = listOf(modesCount),
                ),
            )
        }

        val physicalEntry = byId["display_0_physical_size"]
        val physicalInches = parseFirstFloat(physicalEntry?.value)
        val isNoTouch = isNoTouchDevice(byId["screen_touch_type"]?.value, noTouchLabel)
        val isCompactPhoneSize = physicalInches != null && physicalInches > 0f && physicalInches <= COMPACT_MAX_INCHES
        val isPhoneFormFactor = !isNoTouch && !isXrDevice && !isWatchDevice
        if (isPhoneFormFactor && isCompactPhoneSize) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.COMPACT_ERGONOMICS,
                    titleRes = R.string.highlight_compact_title,
                    titleArgs = listOf(physicalEntry?.value.orEmpty()),
                    subtitleRes = R.string.highlight_compact_sub,
                ),
            )
        }

        if (isAffirmative(byId["hw_low_ram"]?.value, yesLabel)) {
            out.add(
                HighlightSpec(
                    category = HighlightCategory.LOW_RAM_EFFICIENCY,
                    titleRes = R.string.highlight_low_ram_title,
                    subtitleRes = R.string.highlight_low_ram_sub,
                ),
            )
        }

        if (out.size < MIN_HIGHLIGHTS) {
            val resLabel = byId["display_0_resolution_px"]?.value?.ifBlank { "Android" } ?: "Android"
            out.add(
                HighlightSpec(
                    category = HighlightCategory.RELIABLE_COMPANION,
                    titleRes = R.string.highlight_reliable_title,
                    titleArgs = listOf(resLabel),
                    subtitleRes = R.string.highlight_reliable_sub,
                ),
            )
        }
    }

    private fun isNoTouchDevice(touchType: String?, noTouchLabel: String): Boolean {
        val trimmed = touchType?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return trimmed.equals(noTouchLabel, ignoreCase = true) || trimmed.equals("no touch", ignoreCase = true)
    }

    private fun formatString(context: Context, @StringRes resId: Int, args: List<Any>): String = when (args.size) {
        0 -> context.getString(resId)
        1 -> context.getString(resId, args[0])
        else -> context.getString(resId, args[0], args[1])
    }

    private fun formatQuantityString(
        context: Context,
        @PluralsRes resId: Int,
        quantity: Int,
        args: List<Any>,
    ): String = when (args.size) {
        0 -> context.resources.getQuantityString(resId, quantity)
        1 -> context.resources.getQuantityString(resId, quantity, args[0])
        else -> context.resources.getQuantityString(resId, quantity, args[0], args[1])
    }

    private fun parseFirstFloat(text: String?): Float? =
        text?.let { FIRST_NUMBER_REGEX.find(it)?.value?.toFloatOrNull() }

    private fun isAffirmative(value: String?, yesLabel: String): Boolean {
        val trimmed = value?.trim().orEmpty()
        return trimmed.equals(yesLabel, ignoreCase = true) ||
            trimmed.equals("yes", ignoreCase = true) ||
            trimmed.equals("true", ignoreCase = true)
    }

    private fun encodeQueryParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}

private object MediaAndCameraHighlights {

    private const val MIN_HW_VIDEO_CODECS_HIGHLIGHT = 2
    private const val MAX_HIGHLIGHT_CODEC_NAMES = 2
    private const val MIN_MULTI_LENS_HIGHLIGHT = 2
    private const val MAX_CAMERA_HIGHLIGHT_TAGS = 3
    private const val MAX_AUDIO_SURROUND_HIGHLIGHT_TAGS = 3

    fun resolveAudio(byId: Map<String, SpecEntry>): DeviceHighlightsAnalyzer.HighlightSpec? {
        val surround = byId["audio_surround_formats"]?.audioDetail
        val spatial = byId["audio_spatial"]?.audioDetail
        val pipeline = byId["audio_pipeline_latency"]?.audioDetail
        val surroundFormats = surround?.takeIf { it.hasSurroundPassthrough }
            ?.directFormatChips
            ?.takeIf { it.isNotEmpty() }
            ?.take(MAX_AUDIO_SURROUND_HIGHLIGHT_TAGS)
            ?.joinToString(", ")
        return when {
            surroundFormats != null -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.AUDIO,
                titleRes = R.string.highlight_audio_surround_title,
                subtitleRes = R.string.highlight_audio_surround_sub,
                subtitleArgs = listOf(surroundFormats),
            )
            isSpatialReadyWithHeadTracking(spatial) -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.AUDIO,
                titleRes = R.string.highlight_audio_spatial_headtrack_title,
                subtitleRes = R.string.highlight_audio_spatial_headtrack_sub,
            )
            spatial?.isSpatialSupported == true -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.AUDIO,
                titleRes = R.string.highlight_audio_spatial_title,
                subtitleRes = R.string.highlight_audio_spatial_sub,
            )
            pipeline?.isProAudio == true -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.AUDIO,
                titleRes = R.string.highlight_audio_pro_title,
                subtitleRes = R.string.highlight_audio_pro_sub,
            )
            else -> null
        }
    }

    private fun isSpatialReadyWithHeadTracking(spatial: AudioDetail?): Boolean {
        if (spatial == null || !spatial.isSpatialSupported) return false
        return spatial.isSpatialAvailable && spatial.isSpatialEnabled && spatial.isHeadTrackingAvailable
    }

    fun resolveCamera(
        cameras: List<CameraDetail>,
        cameraLabels: DeviceHighlightsAnalyzer.CameraHighlightLabels,
    ): DeviceHighlightsAnalyzer.HighlightSpec? {
        if (cameras.isEmpty()) return null
        val hasLevel3 = cameras.any { it.hardwareLevel == CameraHardwareLevel.LEVEL_3 }
        val fullCount = cameras.count { it.hardwareLevel.isHighCapability }
        val hasRaw = cameras.any { it.supportsRaw }
        val hasTenBitHdr = cameras.any { it.supportsTenBitHdr }
        val hasMultiLens = cameras.any { it.physicalLenses.size >= MIN_MULTI_LENS_HIGHLIGHT }
        val isProCamera = hasLevel3 || (fullCount > 0 && (hasRaw || hasTenBitHdr || hasMultiLens))

        return when {
            isProCamera -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.CAMERA_SYSTEM,
                titleRes = R.string.highlight_camera_pro_title,
                subtitleRes = R.string.highlight_camera_pro_sub,
                subtitleArgs = listOf(buildProCameraTags(cameras, hasLevel3, hasRaw, hasTenBitHdr, cameraLabels)),
            )
            fullCount > 0 -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.CAMERA_SYSTEM,
                titleRes = R.string.highlight_camera_capable_title,
                subtitlePluralsRes = R.plurals.highlight_camera_capable_sub,
                subtitleQuantity = fullCount,
                subtitleArgs = listOf(fullCount),
            )
            else -> null
        }
    }

    private fun buildProCameraTags(
        cameras: List<CameraDetail>,
        hasLevel3: Boolean,
        hasRaw: Boolean,
        hasTenBitHdr: Boolean,
        cameraLabels: DeviceHighlightsAnalyzer.CameraHighlightLabels,
    ): String {
        val hasOis = cameras.any { it.hasOis }
        val topLevel = if (hasLevel3) CameraHardwareLevel.LEVEL_3.label else CameraHardwareLevel.FULL.label
        return buildList {
            add(topLevel)
            if (hasRaw) add(cameraLabels.raw)
            if (hasTenBitHdr) add(cameraLabels.tenBitHdr)
            if (hasOis) add(cameraLabels.ois)
        }.take(MAX_CAMERA_HIGHLIGHT_TAGS).joinToString(", ")
    }

    fun resolveVideo(byId: Map<String, SpecEntry>): DeviceHighlightsAnalyzer.HighlightSpec? {
        val av1Detail = byId["video_codec_av1"]?.videoCodecDetail
        val hwDetails = listOfNotNull(
            av1Detail,
            byId["video_codec_hevc"]?.videoCodecDetail,
            byId["video_codec_vp9"]?.videoCodecDetail,
            byId["video_codec_avc"]?.videoCodecDetail,
        ).filter { it.isHardwareAccelerated }
        if (hwDetails.isEmpty()) return null

        val av1Res = av1Detail?.takeIf { it.isHardwareAccelerated }?.maxResolutionFps
        val hasWidevineL1 = byId["video_widevine_drm"]?.value?.contains("L1", ignoreCase = true) == true
        val fourKCodecs = hwDetails.filter { is4kOrHigherLabel(it.maxResolutionFps) }
        val topRes = hwDetails.firstNotNullOfOrNull { it.maxResolutionFps }

        return when {
            av1Res != null && is4kOrHigherLabel(av1Res) -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.VIDEO_PLAYBACK,
                titleRes = R.string.highlight_video_av1_4k_title,
                subtitleRes = R.string.highlight_video_av1_4k_sub,
                subtitleArgs = listOf(av1Res),
            )
            fourKCodecs.isNotEmpty() && hasWidevineL1 -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.VIDEO_PLAYBACK,
                titleRes = R.string.highlight_video_4k_drm_title,
                subtitleRes = R.string.highlight_video_4k_drm_sub,
                subtitleArgs = listOf(formatHighlightCodecSummary(fourKCodecs)),
            )
            hwDetails.size >= MIN_HW_VIDEO_CODECS_HIGHLIGHT && topRes != null -> DeviceHighlightsAnalyzer.HighlightSpec(
                category = HighlightCategory.VIDEO_PLAYBACK,
                titleRes = R.string.highlight_video_hw_codecs_title,
                titleArgs = listOf(formatHighlightCodecSummary(hwDetails)),
                subtitleRes = R.string.highlight_video_hw_codecs_sub,
                subtitleArgs = listOf(topRes),
            )
            else -> null
        }
    }

    private fun formatHighlightCodecSummary(details: List<VideoCodecDetail>): String =
        details.take(MAX_HIGHLIGHT_CODEC_NAMES).joinToString(" / ") { shortCodecLabel(it.mimeType, it.codecTitle) }

    private fun is4kOrHigherLabel(label: String?): Boolean {
        if (label.isNullOrBlank()) return false
        return label.contains("4K", ignoreCase = true) || label.contains("8K", ignoreCase = true)
    }

    private fun shortCodecLabel(mimeType: String, fallback: String): String = when (mimeType) {
        VideoCodecProfileFormatter.MIME_AV1 -> "AV1"
        VideoCodecProfileFormatter.MIME_HEVC -> "HEVC"
        VideoCodecProfileFormatter.MIME_VP9 -> "VP9"
        VideoCodecProfileFormatter.MIME_AVC -> "H.264"
        else -> fallback
    }
}
