package com.harrikirik.rescheck.util

import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.AudioOutputRouteDetail
import com.harrikirik.rescheck.model.CameraDetail
import com.harrikirik.rescheck.model.PhysicalCameraLensDetail
import com.harrikirik.rescheck.model.ResolutionExplainerDetail
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.VideoCodecDetail
import java.util.Locale

object SpecExportFormatter {

    fun toPlainText(entries: List<SpecEntry>): String {
        if (entries.isEmpty()) {
            return ""
        }
        val builder = StringBuilder()
        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                if (builder.isNotEmpty()) {
                    builder.append("\n\n")
                }
                builder.append(entry.sectionTitle)
                currentSection = entry.sectionTitle
            }
            if (builder.isNotEmpty()) {
                builder.append('\n')
            }
            builder.append(entry.toPrintablePair())
        }
        return builder.toString()
    }

    fun toMarkdown(entries: List<SpecEntry>, appTitle: String = "ResCheck Device Specifications"): String {
        if (entries.isEmpty()) {
            return ""
        }
        val builder = StringBuilder()
        builder.append("# ").append(appTitle).append('\n')
        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                builder.append("\n## ").append(entry.sectionTitle).append('\n')
                currentSection = entry.sectionTitle
            }
            builder.append("- **").append(entry.key).append("**: `").append(entry.value).append("`\n")
            appendMarkdownEntryDetails(builder, entry)
        }
        return builder.toString().trimEnd()
    }

    fun toJson(entries: List<SpecEntry>): String {
        val builder = StringBuilder()
        builder.append("{\n  \"specs\": [\n")
        entries.forEachIndexed { index, entry ->
            appendJsonEntry(builder, entry)
            if (index < entries.lastIndex) {
                builder.append(',')
            }
            builder.append('\n')
        }
        builder.append("  ]\n}")
        return builder.toString()
    }

    private fun appendMarkdownEntryDetails(builder: StringBuilder, entry: SpecEntry) {
        entry.cameraDetail?.let { appendCameraMarkdown(builder, it) }
        entry.videoCodecDetail?.let { appendVideoCodecMarkdown(builder, it) }
        entry.resolutionExplainer?.let { appendResolutionExplainerMarkdown(builder, it) }
        entry.audioDetail?.let { appendAudioMarkdown(builder, it) }
        val hasExtraChips = entry.chipValues.isNotEmpty() &&
            entry.cameraDetail == null &&
            entry.videoCodecDetail == null &&
            entry.audioDetail == null &&
            !entry.chipValues.all { chip -> entry.value.contains(chip) }
        if (hasExtraChips) {
            builder.append("  - Details: ").append(entry.chipValues.joinToString(", ")).append('\n')
        }
    }

    private fun appendCameraMarkdown(builder: StringBuilder, detail: CameraDetail) {
        val opticsParts = buildList {
            detail.sensorSizeLabel?.let { add("Sensor: $it") }
            detail.focalLengthLabel?.let { add("Focal length: $it") }
            detail.apertureLabel?.let { add("Aperture: $it") }
            detail.maxPhotoSizeLabel?.let { add("Max photo: $it") }
            detail.maxVideoSizeLabel?.let { add("Max video: $it") }
            detail.highSpeedVideoLabel?.let { add("Slow-mo: $it") }
            detail.zoomRangeLabel?.let { add("Zoom: $it") }
            detail.sensorOrientationDeg?.let { add("Orientation: $it°") }
        }
        if (opticsParts.isNotEmpty()) {
            builder.append("  - ").append(opticsParts.joinToString(" · ")).append('\n')
        }
        if (detail.capabilityChips.isNotEmpty()) {
            builder.append("  - Capabilities: ").append(detail.capabilityChips.joinToString(", ")).append('\n')
        }
        if (detail.extensionChips.isNotEmpty()) {
            builder.append("  - Camera2 extensions: ").append(detail.extensionChips.joinToString(", ")).append('\n')
        }
        detail.physicalLenses.forEach { lens ->
            builder.append("  - Lens ").append(lens.cameraId).append(": ")
                .append(formatPhysicalLensSummary(lens)).append('\n')
        }
        if (detail.croppedSubCameraIds.isNotEmpty()) {
            builder.append("  - Cropped/virtual sub-IDs: ")
                .append(detail.croppedSubCameraIds.joinToString(", ")).append('\n')
        }
    }

    private fun formatPhysicalLensSummary(lens: PhysicalCameraLensDetail): String {
        val parts = buildList {
            lens.megapixelsLabel?.let { add(it) }
            lens.apertureLabel?.let { add(it) }
            lens.focalLengthLabel?.let { add(it) }
            lens.sensorSizeLabel?.let { add(it) }
            if (lens.hasOis) add("OIS")
        }
        return if (parts.isEmpty()) "ID ${lens.cameraId}" else parts.joinToString(" · ")
    }

    private fun appendVideoCodecMarkdown(builder: StringBuilder, detail: VideoCodecDetail) {
        if (!detail.isSupported) return
        val metaParts = buildList {
            detail.maxProfileLevel?.let { add("Profile/Level: $it") }
            detail.maxBitrateLabel?.let { add("Max bitrate: $it") }
            if (detail.hdrFormats.isNotEmpty()) add("HDR: ${detail.hdrFormats.joinToString(", ")}")
            if (detail.features.isNotEmpty()) add("Features: ${detail.features.joinToString(", ")}")
            detail.maxInstances?.let { add("Max instances: $it") }
            if (detail.isHardwareAccelerated && detail.hasSoftwareFallback) add("SW fallback: Yes")
        }
        if (metaParts.isNotEmpty()) {
            builder.append("  - ").append(metaParts.joinToString(" · ")).append('\n')
        }
        if (detail.decoderNames.isNotEmpty()) {
            builder.append("  - Decoders: ").append(detail.decoderNames.joinToString(", ")).append('\n')
        }
    }

    private fun appendResolutionExplainerMarkdown(builder: StringBuilder, detail: ResolutionExplainerDetail) {
        builder.append("  - Physical: ${detail.physicalWidthPx} × ${detail.physicalHeightPx} px · ")
            .append("Window: ${detail.windowWidthPx} × ${detail.windowHeightPx} px ")
            .append("(${detail.windowWidthDp} × ${detail.windowHeightDp} dp)")
        if (detail.usableWidthPx > 0 && detail.usableHeightPx > 0) {
            builder.append(" · Usable: ${detail.usableWidthPx} × ${detail.usableHeightPx} px ")
                .append("(${detail.usableWidthDp} × ${detail.usableHeightDp} dp)")
        }
        builder.append(" · Reason: ").append(detail.reason.name).append('\n')
    }

    private fun appendAudioMarkdown(builder: StringBuilder, detail: AudioDetail) {
        if (detail.directFormatChips.isNotEmpty()) {
            builder.append("  - Direct/passthrough: ").append(detail.directFormatChips.joinToString(", ")).append('\n')
        }
        if (detail.hiResPcmChips.isNotEmpty()) {
            builder.append("  - Hi-Res PCM: ").append(detail.hiResPcmChips.joinToString(", ")).append('\n')
        }
        if (detail.decoderChips.isNotEmpty()) {
            builder.append("  - On-device decoders: ").append(detail.decoderChips.joinToString(", ")).append('\n')
        }
        if (detail.featureChips.isNotEmpty()) {
            builder.append("  - Features: ").append(detail.featureChips.joinToString(", ")).append('\n')
        }
        detail.connectedOutputs.forEach { output ->
            builder.append("  - Output: ").append(formatAudioOutputSummary(output)).append('\n')
        }
    }

    private fun formatAudioOutputSummary(output: AudioOutputRouteDetail): String {
        val parts = buildList {
            add(if (output.isActive) "${output.typeLabel} (active)" else output.typeLabel)
            output.maxSampleRateLabel?.let { add(it) }
            output.maxChannelsLabel?.let { add(it) }
            if (output.formatChips.isNotEmpty()) add(output.formatChips.joinToString(", "))
        }
        return parts.joinToString(" · ")
    }

    private fun appendJsonEntry(builder: StringBuilder, entry: SpecEntry) {
        builder.append("    {\n")
        builder.append("      \"id\": \"").append(escapeJson(entry.id)).append("\",\n")
        builder.append("      \"category\": \"").append(escapeJson(entry.categoryType.name)).append("\",\n")
        builder.append("      \"section\": \"").append(escapeJson(entry.sectionTitle)).append("\",\n")
        builder.append("      \"key\": \"").append(escapeJson(entry.key)).append("\",\n")
        builder.append("      \"value\": \"").append(escapeJson(entry.value)).append("\",\n")
        builder.append("      \"description\": \"").append(escapeJson(entry.description)).append("\"")
        if (entry.apiReference != null) {
            builder.append(",\n      \"apiReference\": \"").append(escapeJson(entry.apiReference)).append('"')
        }
        if (!entry.developerTip.isNullOrBlank()) {
            builder.append(",\n      \"developerTip\": \"").append(escapeJson(entry.developerTip)).append('"')
        }
        if (entry.chipValues.isNotEmpty()) {
            builder.append(",\n      \"chips\": ")
            appendJsonStringArray(builder, entry.chipValues)
        }
        entry.cameraDetail?.let {
            builder.append(",\n      \"camera\": ")
            appendCameraJson(builder, it)
        }
        entry.videoCodecDetail?.let {
            builder.append(",\n      \"videoCodec\": ")
            appendVideoCodecJson(builder, it)
        }
        entry.resolutionExplainer?.let {
            builder.append(",\n      \"resolutionExplainer\": ")
            appendResolutionExplainerJson(builder, it)
        }
        entry.audioDetail?.let {
            builder.append(",\n      \"audio\": ")
            appendAudioJson(builder, it)
        }
        builder.append("\n    }")
    }

    private fun appendCameraJson(builder: StringBuilder, detail: CameraDetail) {
        val fields = buildList {
            add("\"cameraId\": \"${escapeJson(detail.cameraId)}\"")
            add("\"facing\": \"${escapeJson(detail.facingLabel)}\"")
            add("\"hardwareLevel\": \"${escapeJson(detail.hardwareLevel.label)}\"")
            add("\"isLogicalMultiCamera\": ${detail.isLogicalMultiCamera}")
            detail.megapixelsLabel?.let { add("\"megapixels\": \"${escapeJson(it)}\"") }
            detail.sensorSizeLabel?.let { add("\"sensorSize\": \"${escapeJson(it)}\"") }
            detail.apertureLabel?.let { add("\"aperture\": \"${escapeJson(it)}\"") }
            detail.focalLengthLabel?.let { add("\"focalLength\": \"${escapeJson(it)}\"") }
            detail.maxPhotoSizeLabel?.let { add("\"maxPhotoSize\": \"${escapeJson(it)}\"") }
            detail.maxVideoSizeLabel?.let { add("\"maxVideoSize\": \"${escapeJson(it)}\"") }
            detail.highSpeedVideoLabel?.let { add("\"slowMoVideo\": \"${escapeJson(it)}\"") }
            detail.zoomRangeLabel?.let { add("\"zoomRange\": \"${escapeJson(it)}\"") }
            detail.sensorOrientationDeg?.let { add("\"sensorOrientationDeg\": $it") }
            if (detail.capabilityChips.isNotEmpty()) {
                add("\"capabilities\": ${formatJsonStringArray(detail.capabilityChips)}")
            }
            if (detail.extensionChips.isNotEmpty()) {
                add("\"extensions\": ${formatJsonStringArray(detail.extensionChips)}")
            }
            if (detail.physicalLenses.isNotEmpty()) {
                add("\"physicalLenses\": ${formatPhysicalLensesJson(detail.physicalLenses)}")
            }
            if (detail.croppedSubCameraIds.isNotEmpty()) {
                add("\"croppedSubCameraIds\": ${formatJsonStringArray(detail.croppedSubCameraIds)}")
            }
        }
        builder.append('{').append(fields.joinToString(", ")).append('}')
    }

    private fun formatPhysicalLensesJson(lenses: List<PhysicalCameraLensDetail>): String =
        lenses.joinToString(prefix = "[", postfix = "]", separator = ", ") { lens ->
            val fields = buildList {
                add("\"cameraId\": \"${escapeJson(lens.cameraId)}\"")
                lens.megapixelsLabel?.let { add("\"megapixels\": \"${escapeJson(it)}\"") }
                lens.apertureLabel?.let { add("\"aperture\": \"${escapeJson(it)}\"") }
                lens.focalLengthLabel?.let { add("\"focalLength\": \"${escapeJson(it)}\"") }
                lens.sensorSizeLabel?.let { add("\"sensorSize\": \"${escapeJson(it)}\"") }
                add("\"hasOis\": ${lens.hasOis}")
            }
            "{${fields.joinToString(", ")}}"
        }

    private fun appendVideoCodecJson(builder: StringBuilder, detail: VideoCodecDetail) {
        val fields = buildList {
            add("\"mimeType\": \"${escapeJson(detail.mimeType)}\"")
            add("\"isSupported\": ${detail.isSupported}")
            add("\"isHardwareAccelerated\": ${detail.isHardwareAccelerated}")
            add("\"hasSoftwareFallback\": ${detail.hasSoftwareFallback}")
            detail.maxResolutionFps?.let { add("\"maxResolutionFps\": \"${escapeJson(it)}\"") }
            detail.bitDepthLabel?.let { add("\"bitDepth\": \"${escapeJson(it)}\"") }
            if (detail.hdrFormats.isNotEmpty()) {
                add("\"hdrFormats\": ${formatJsonStringArray(detail.hdrFormats)}")
            }
            detail.maxProfileLevel?.let { add("\"maxProfileLevel\": \"${escapeJson(it)}\"") }
            detail.maxBitrateLabel?.let { add("\"maxBitrate\": \"${escapeJson(it)}\"") }
            if (detail.features.isNotEmpty()) {
                add("\"features\": ${formatJsonStringArray(detail.features)}")
            }
            detail.maxInstances?.let { add("\"maxInstances\": $it") }
            if (detail.decoderNames.isNotEmpty()) {
                add("\"decoders\": ${formatJsonStringArray(detail.decoderNames)}")
            }
        }
        builder.append('{').append(fields.joinToString(", ")).append('}')
    }

    private fun appendResolutionExplainerJson(builder: StringBuilder, detail: ResolutionExplainerDetail) {
        val fields = listOf(
            "\"physicalWidthPx\": ${detail.physicalWidthPx}",
            "\"physicalHeightPx\": ${detail.physicalHeightPx}",
            "\"windowWidthPx\": ${detail.windowWidthPx}",
            "\"windowHeightPx\": ${detail.windowHeightPx}",
            "\"windowWidthDp\": ${detail.windowWidthDp}",
            "\"windowHeightDp\": ${detail.windowHeightDp}",
            "\"usableWidthPx\": ${detail.usableWidthPx}",
            "\"usableHeightPx\": ${detail.usableHeightPx}",
            "\"usableWidthDp\": ${detail.usableWidthDp}",
            "\"usableHeightDp\": ${detail.usableHeightDp}",
            "\"reason\": \"${detail.reason.name}\"",
        )
        builder.append('{').append(fields.joinToString(", ")).append('}')
    }

    private fun appendAudioJson(builder: StringBuilder, detail: AudioDetail) {
        val fields = buildList {
            detail.activeRouteLabel?.let { add("\"activeRoute\": \"${escapeJson(it)}\"") }
            add("\"hasSurroundPassthrough\": ${detail.hasSurroundPassthrough}")
            add("\"isSpatialSupported\": ${detail.isSpatialSupported}")
            add("\"isSpatialAvailable\": ${detail.isSpatialAvailable}")
            add("\"isSpatialEnabled\": ${detail.isSpatialEnabled}")
            add("\"isHeadTrackingAvailable\": ${detail.isHeadTrackingAvailable}")
            add("\"isProAudio\": ${detail.isProAudio}")
            add("\"isLowLatency\": ${detail.isLowLatency}")
            if (detail.directFormatChips.isNotEmpty()) {
                add("\"directFormats\": ${formatJsonStringArray(detail.directFormatChips)}")
            }
            if (detail.hiResPcmChips.isNotEmpty()) {
                add("\"hiResPcm\": ${formatJsonStringArray(detail.hiResPcmChips)}")
            }
            if (detail.decoderChips.isNotEmpty()) {
                add("\"decoders\": ${formatJsonStringArray(detail.decoderChips)}")
            }
            if (detail.featureChips.isNotEmpty()) {
                add("\"features\": ${formatJsonStringArray(detail.featureChips)}")
            }
            if (detail.connectedOutputs.isNotEmpty()) {
                add("\"connectedOutputs\": ${formatAudioOutputsJson(detail.connectedOutputs)}")
            }
        }
        builder.append('{').append(fields.joinToString(", ")).append('}')
    }

    private fun formatAudioOutputsJson(outputs: List<AudioOutputRouteDetail>): String =
        outputs.joinToString(prefix = "[", postfix = "]", separator = ", ") { output ->
            val fields = buildList {
                add("\"type\": \"${escapeJson(output.typeLabel)}\"")
                add("\"isActive\": ${output.isActive}")
                output.maxSampleRateLabel?.let { add("\"maxSampleRate\": \"${escapeJson(it)}\"") }
                output.maxChannelsLabel?.let { add("\"maxChannels\": \"${escapeJson(it)}\"") }
                if (output.formatChips.isNotEmpty()) {
                    add("\"formats\": ${formatJsonStringArray(output.formatChips)}")
                }
            }
            "{${fields.joinToString(", ")}}"
        }

    private fun appendJsonStringArray(builder: StringBuilder, items: List<String>) {
        builder.append(formatJsonStringArray(items))
    }

    private fun formatJsonStringArray(items: List<String>): String =
        items.joinToString(prefix = "[", postfix = "]", separator = ", ") { "\"${escapeJson(it)}\"" }

    private fun escapeJson(value: String): String {
        val out = StringBuilder(value.length)
        for (ch in value) {
            when {
                ch == '\\' -> out.append("\\\\")
                ch == '"' -> out.append("\\\"")
                ch == '\b' -> out.append("\\b")
                ch == '\u000C' -> out.append("\\f")
                ch == '\n' -> out.append("\\n")
                ch == '\r' -> out.append("\\r")
                ch == '\t' -> out.append("\\t")
                ch < ' ' -> out.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
