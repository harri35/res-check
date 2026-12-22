package com.harrikirik.rescheck.util

import android.content.Context
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveXrSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind

/**
 * Collects Android XR & Spatial hardware/runtime specs for the Hardware tab.
 * Returns an empty list on non-XR devices so phones, tablets, TVs, and desktops stay uncluttered.
 */
object XrSpecCollector {

    const val FEATURE_XR_API_SPATIAL = "android.software.xr.api.spatial"
    const val FEATURE_XR_API_OPENXR = "android.software.xr.api.openxr"
    const val FEATURE_XR_INPUT_HAND_TRACKING = "android.hardware.xr.input.hand_tracking"
    const val FEATURE_XR_INPUT_EYE_TRACKING = "android.hardware.xr.input.eye_tracking"
    const val FEATURE_XR_INPUT_CONTROLLER = "android.hardware.xr.input.controller"

    const val BLEND_ALPHA = "ALPHA_BLEND"
    const val BLEND_ADDITIVE = "ADDITIVE"
    const val BLEND_NONE = "NO_DISPLAY"

    fun collect(context: Context, xrSnapshot: LiveXrSnapshot): List<SpecEntry> {
        val pm = context.packageManager
        val hasSpatialApi = pm.hasSystemFeature(FEATURE_XR_API_SPATIAL)
        val hasOpenXrApi = pm.hasSystemFeature(FEATURE_XR_API_OPENXR)
        if (!hasSpatialApi && !hasOpenXrApi && !xrSnapshot.isXrSessionActive) return emptyList()

        val section = context.getString(R.string.text_xr_spatial)
        val entries = ArrayList<SpecEntry>()

        addSessionEntries(context, section, xrSnapshot, entries)
        addPlatformAndInputEntries(context, section, hasSpatialApi, hasOpenXrApi, entries)
        return entries
    }

    private fun addSessionEntries(
        context: Context,
        section: String,
        xrSnapshot: LiveXrSnapshot,
        entries: MutableList<SpecEntry>,
    ) {
        if (!xrSnapshot.isXrSessionActive) return

        entries.add(
            xrEntry(
                id = "xr_space_mode",
                section = section,
                key = context.getString(R.string.text_xr_space_mode),
                value = context.getString(if (xrSnapshot.isFullSpace) R.string.xr_space_full else R.string.xr_space_home),
                description = context.getString(R.string.desc_xr_space_mode),
                apiRef = "LocalSpatialCapabilities.current.isSpatialUiEnabled",
                related = listOf("xr_spatial_capabilities", "xr_display_blend_mode"),
            ),
        )

        if (xrSnapshot.spatialCapabilities.isNotEmpty()) {
            val localizedCapabilities = xrSnapshot.spatialCapabilities.map { context.getString(it.labelRes) }
            entries.add(
                xrEntry(
                    id = "xr_spatial_capabilities",
                    section = section,
                    key = context.getString(R.string.text_xr_spatial_capabilities),
                    value = localizedCapabilities.joinToString(", "),
                    description = context.getString(R.string.desc_xr_spatial_capabilities),
                    apiRef = "LocalSpatialCapabilities.current",
                    visualKind = SpecVisualKind.CHIP_LIST,
                    chipValues = localizedCapabilities,
                    related = listOf("xr_space_mode", "xr_platform_apis"),
                ),
            )
        }

        val blendKey = xrSnapshot.displayBlendMode
        if (blendKey != null) {
            entries.add(
                xrEntry(
                    id = "xr_display_blend_mode",
                    section = section,
                    key = context.getString(R.string.text_xr_display_blend_mode),
                    value = resolveBlendModeLabel(context, blendKey),
                    description = context.getString(R.string.desc_xr_display_blend_mode),
                    apiRef = "XrDevice.getCurrentDevice(context).getPreferredDisplayBlendMode()",
                    related = listOf("xr_space_mode", "xr_platform_apis"),
                ),
            )
        }
    }

    private fun addPlatformAndInputEntries(
        context: Context,
        section: String,
        hasSpatialApi: Boolean,
        hasOpenXrApi: Boolean,
        entries: MutableList<SpecEntry>,
    ) {
        val platformApis = buildList {
            if (hasSpatialApi) add("Spatial API")
            if (hasOpenXrApi) add("OpenXR")
        }
        if (platformApis.isNotEmpty()) {
            entries.add(
                xrEntry(
                    id = "xr_platform_apis",
                    section = section,
                    key = context.getString(R.string.text_xr_platform_apis),
                    value = platformApis.joinToString(", "),
                    description = context.getString(R.string.desc_xr_platform_apis),
                    apiRef = "PackageManager.hasSystemFeature(android.software.xr.api.*)",
                    visualKind = SpecVisualKind.CHIP_LIST,
                    chipValues = platformApis,
                    related = listOf("xr_input_capabilities", "hw_vulkan_version"),
                ),
            )
        }

        val pm = context.packageManager
        val inputCaps = buildList {
            if (pm.hasSystemFeature(FEATURE_XR_INPUT_HAND_TRACKING)) add(context.getString(R.string.xr_input_hand_tracking))
            if (pm.hasSystemFeature(FEATURE_XR_INPUT_EYE_TRACKING)) add(context.getString(R.string.xr_input_eye_tracking))
            if (pm.hasSystemFeature(FEATURE_XR_INPUT_CONTROLLER)) add(context.getString(R.string.xr_input_controllers))
        }
        if (inputCaps.isNotEmpty()) {
            entries.add(
                xrEntry(
                    id = "xr_input_capabilities",
                    section = section,
                    key = context.getString(R.string.text_xr_input_capabilities),
                    value = inputCaps.joinToString(", "),
                    description = context.getString(R.string.desc_xr_input_capabilities),
                    apiRef = "PackageManager.hasSystemFeature(android.hardware.xr.input.*)",
                    visualKind = SpecVisualKind.CHIP_LIST,
                    chipValues = inputCaps,
                    related = listOf("xr_platform_apis", "xr_space_mode"),
                ),
            )
        }
    }

    private fun resolveBlendModeLabel(context: Context, blendKey: String): String = when (blendKey) {
        BLEND_ALPHA -> context.getString(R.string.xr_blend_alpha)
        BLEND_ADDITIVE -> context.getString(R.string.xr_blend_additive)
        BLEND_NONE -> context.getString(R.string.xr_blend_none)
        else -> blendKey
    }

    @Suppress("LongParameterList")
    private fun xrEntry(
        id: String,
        section: String,
        key: String,
        value: String,
        description: String,
        apiRef: String,
        visualKind: SpecVisualKind = SpecVisualKind.NONE,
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
        visualKind = visualKind,
        chipValues = chipValues,
        relatedIds = related,
    )
}
