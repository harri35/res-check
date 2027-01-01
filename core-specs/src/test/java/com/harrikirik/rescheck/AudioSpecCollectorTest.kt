package com.harrikirik.rescheck

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.AudioPlatformProbe
import com.harrikirik.rescheck.util.AudioPlatformProbe.DirectPlaybackClassification
import com.harrikirik.rescheck.util.AudioPlatformProbe.RawDeviceSnapshot
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioRouteType
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioSnapshot
import com.harrikirik.rescheck.util.AudioSpecCollector.RawAudioOutputRoute
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.DeviceIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class AudioSpecCollectorTest {

    @Test
    fun formatSampleRateKhz_formatsIntegerAndDecimalRatesAndRejectsInvalidValues() {
        assertEquals("48", AudioSpecCollector.formatSampleRateKhz(48_000))
        assertEquals("44.1", AudioSpecCollector.formatSampleRateKhz(44_100))
        assertEquals("96", AudioSpecCollector.formatSampleRateKhz(96_000))
        assertEquals("192", AudioSpecCollector.formatSampleRateKhz(192_000))
        assertEquals("88.2", AudioSpecCollector.formatSampleRateKhz(88_200))
        assertNull(AudioSpecCollector.formatSampleRateKhz(0))
        assertNull(AudioSpecCollector.formatSampleRateKhz(-48_000))
        assertNull(AudioSpecCollector.formatSampleRateKhz(null))
    }

    @Test
    fun computeAndFormatBufferLatencyMs_computesExpectedMilliseconds() {
        assertEquals(4.0, AudioSpecCollector.computeBufferLatencyMs(192, 48_000)!!, 0.001)
        assertEquals("4.0", AudioSpecCollector.formatBufferLatencyMs(192, 48_000))
        assertEquals("2.0", AudioSpecCollector.formatBufferLatencyMs(96, 48_000))
        assertEquals("5.3", AudioSpecCollector.formatBufferLatencyMs(256, 48_000))
        assertNull(AudioSpecCollector.computeBufferLatencyMs(0, 48_000))
        assertNull(AudioSpecCollector.computeBufferLatencyMs(192, 0))
        assertNull(AudioSpecCollector.formatBufferLatencyMs(null, 48_000))
        assertNull(AudioSpecCollector.formatBufferLatencyMs(192, null))
    }

    @Test
    fun mapSurroundEncodings_ordersByCapabilityAndIgnoresPcmOrUnknown() {
        val encodings = setOf(
            AudioFormat.ENCODING_PCM_16BIT,
            AudioFormat.ENCODING_AC3,
            AudioFormat.ENCODING_E_AC3_JOC,
            AudioFormat.ENCODING_DTS_HD,
            AudioFormat.ENCODING_DOLBY_TRUEHD,
            AudioFormat.ENCODING_E_AC3,
            AudioFormat.ENCODING_DTS_UHD_P2,
        )

        assertEquals(
            listOf(
                "Dolby Atmos (E-AC-3 JOC)",
                "Dolby TrueHD",
                "Dolby Digital+ (E-AC-3)",
                "Dolby Digital (AC-3)",
                "DTS:X (UHD P2)",
                "DTS-HD",
            ),
            AudioSpecCollector.mapSurroundEncodings(encodings),
        )
    }

    @Test
    fun mapHiResPcmEncodings_mapsOnlyHiResPcmAndDsd() {
        val encodings = setOf(
            AudioFormat.ENCODING_PCM_16BIT,
            AudioFormat.ENCODING_PCM_FLOAT,
            AudioFormat.ENCODING_PCM_24BIT_PACKED,
            AudioFormat.ENCODING_E_AC3,
            AudioFormat.ENCODING_DSD,
        )

        assertEquals(
            listOf("PCM 24-bit", "PCM Float", "DSD"),
            AudioSpecCollector.mapHiResPcmEncodings(encodings),
        )
    }

    @Test
    fun mapDecoderMimeTypes_handlesCaseParametersAndDeduplicatesAliases() {
        val mimes = setOf(
            "AUDIO/EAC3-JOC",
            "audio/true-hd",
            "audio/vnd.dolby.mlp",
            "audio/vnd.dts.uhd;profile=p2",
            "audio/opus",
            "audio/flac",
            "audio/mp4a-latm",
            "audio/raw",
        )

        assertEquals(
            listOf(
                "Dolby Atmos (E-AC-3 JOC)",
                "Dolby TrueHD",
                "DTS:X (UHD)",
                "Opus",
                "FLAC",
                "AAC",
            ),
            AudioSpecCollector.mapDecoderMimeTypes(mimes),
        )
    }

    @Test
    fun mapDeviceType_mapsExternalSpeakerAndFiltersCallOnlyUnlessRequested() {
        assertEquals(AudioRouteType.HDMI_EARC, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_HDMI_EARC))
        assertEquals(AudioRouteType.HDMI_ARC, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_HDMI_ARC))
        assertEquals(AudioRouteType.HDMI, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_HDMI))
        assertEquals(AudioRouteType.BLE_HEADSET, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BLE_HEADSET))
        assertEquals(AudioRouteType.BLUETOOTH_A2DP, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(AudioRouteType.USB_AUDIO, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertEquals(AudioRouteType.USB_AUDIO, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_USB_DEVICE))
        assertEquals(AudioRouteType.OPTICAL_SPDIF, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_LINE_DIGITAL))
        assertEquals(AudioRouteType.BUILTIN_SPEAKER, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertEquals(AudioRouteType.BUILTIN_SPEAKER, AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE))

        assertNull(AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
        assertNull(AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
        assertEquals(
            AudioRouteType.BLUETOOTH_SCO,
            AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, includeCallOnly = true),
        )
        assertEquals(
            AudioRouteType.EARPIECE,
            AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, includeCallOnly = true),
        )
        assertNull(AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_TELEPHONY, includeCallOnly = true))
        assertNull(AudioPlatformProbe.mapDeviceType(AudioDeviceInfo.TYPE_REMOTE_SUBMIX, includeCallOnly = true))
    }

    @Test
    fun mergeInto_insertsBeforeCameraAndReplacesOnRefresh() {
        val base = listOf(
            entry("hw_vulkan_version"),
            entry("video_recommended_encode"),
            entry("camera_overview"),
            entry("xr_platform_apis"),
        )
        val initial = listOf(entry("audio_active_output"), entry("audio_surround_formats"))
        val refreshed = listOf(entry("audio_active_output"), entry("audio_spatial"))

        val merged = AudioSpecCollector.mergeInto(base, initial)
        assertEquals(
            listOf(
                "hw_vulkan_version",
                "video_recommended_encode",
                "audio_active_output",
                "audio_surround_formats",
                "camera_overview",
                "xr_platform_apis",
            ),
            merged.map { it.id },
        )

        val replaced = AudioSpecCollector.mergeInto(merged, refreshed)
        assertEquals(
            listOf(
                "hw_vulkan_version",
                "video_recommended_encode",
                "audio_active_output",
                "audio_spatial",
                "camera_overview",
                "xr_platform_apis",
            ),
            replaced.map { it.id },
        )

        val cleared = AudioSpecCollector.mergeInto(replaced, emptyList())
        assertEquals(base.map { it.id }, cleared.map { it.id })
    }

    @Test
    fun buildConnectedOutputs_doesNotInferActiveRouteWhenRoutingUnavailable() {
        val routes = AudioPlatformProbe.buildConnectedOutputs(
            rawDevices = listOf(
                RawDeviceSnapshot(id = 1, type = AudioDeviceInfo.TYPE_HDMI, encodings = setOf(AudioFormat.ENCODING_AC3)),
                RawDeviceSnapshot(id = 2, type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, sampleRatesHz = setOf(48_000)),
                RawDeviceSnapshot(id = 3, type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, sampleRatesHz = setOf(48_000)),
                RawDeviceSnapshot(id = 4, type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE, sampleRatesHz = setOf(48_000)),
            ),
            activeDeviceIds = emptySet(),
        )

        assertEquals(3, routes.size)
        assertTrue(routes.none { it.isActive })
        assertEquals(
            listOf(AudioRouteType.HDMI, AudioRouteType.BLUETOOTH_A2DP, AudioRouteType.BUILTIN_SPEAKER),
            routes.map { it.routeType },
        )
    }

    @Test
    fun buildConnectedOutputs_keepsSameRouteTypeDevicesSeparateById() {
        val routes = AudioPlatformProbe.buildConnectedOutputs(
            rawDevices = listOf(
                RawDeviceSnapshot(
                    id = 10,
                    type = AudioDeviceInfo.TYPE_USB_HEADSET,
                    encodings = setOf(AudioFormat.ENCODING_PCM_16BIT),
                    sampleRatesHz = setOf(48_000),
                    channelCounts = setOf(2),
                ),
                RawDeviceSnapshot(
                    id = 11,
                    type = AudioDeviceInfo.TYPE_USB_DEVICE,
                    encodings = setOf(AudioFormat.ENCODING_PCM_24BIT_PACKED),
                    sampleRatesHz = setOf(192_000),
                    channelCounts = setOf(2),
                ),
            ),
            activeDeviceIds = setOf(10),
        )

        assertEquals(2, routes.size)
        assertTrue(routes[0].isActive)
        assertEquals(setOf(48_000), routes[0].sampleRatesHz)
        assertEquals(setOf(AudioFormat.ENCODING_PCM_16BIT), routes[0].encodings)

        assertFalse(routes[1].isActive)
        assertEquals(setOf(192_000), routes[1].sampleRatesHz)
        assertEquals(setOf(AudioFormat.ENCODING_PCM_24BIT_PACKED), routes[1].encodings)
    }

    @Test
    fun classifyDirectSupport_separatesBitstreamFromOffloadAndDirectPcm() {
        assertEquals(
            DirectPlaybackClassification.BITSTREAM_SURROUND,
            AudioPlatformProbe.classifyDirectSupport(
                AudioFormat.ENCODING_E_AC3_JOC,
                AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED,
            ),
        )
        assertEquals(
            DirectPlaybackClassification.OFFLOAD_ONLY,
            AudioPlatformProbe.classifyDirectSupport(
                AudioFormat.ENCODING_E_AC3,
                AudioManager.DIRECT_PLAYBACK_OFFLOAD_SUPPORTED,
            ),
        )
        assertEquals(
            DirectPlaybackClassification.OFFLOAD_ONLY,
            AudioPlatformProbe.classifyDirectSupport(
                AudioFormat.ENCODING_E_AC3_JOC,
                AudioManager.DIRECT_PLAYBACK_OFFLOAD_GAPLESS_SUPPORTED,
            ),
        )
        assertEquals(
            DirectPlaybackClassification.DIRECT_PCM,
            AudioPlatformProbe.classifyDirectSupport(
                AudioFormat.ENCODING_PCM_24BIT_PACKED,
                AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED,
            ),
        )
    }

    @Test
    fun collectConfirmedBitstreamEncodings_excludesInactiveOutputsOffloadAndLegacyUnverified() {
        val btActiveWithInactiveHdmi = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(routeType = AudioRouteType.BLUETOOTH_A2DP, isActive = true),
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI_EARC,
                    isActive = false,
                    encodings = setOf(AudioFormat.ENCODING_AC3, AudioFormat.ENCODING_E_AC3_JOC),
                ),
            ),
        )
        assertTrue(AudioSpecCollector.collectConfirmedBitstreamEncodings(btActiveWithInactiveHdmi).isEmpty())

        val speakerWithOffloadOnly = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.BUILTIN_SPEAKER,
                    isActive = true,
                    encodings = setOf(AudioFormat.ENCODING_E_AC3),
                ),
            ),
            offloadEncodings = setOf(AudioFormat.ENCODING_E_AC3),
            unverifiedDirectEncodings = setOf(AudioFormat.ENCODING_AC3),
        )
        assertTrue(AudioSpecCollector.collectConfirmedBitstreamEncodings(speakerWithOffloadOnly).isEmpty())

        val hdmiActiveBitstream = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI_EARC,
                    isActive = true,
                    encodings = setOf(AudioFormat.ENCODING_AC3),
                ),
            ),
            bitstreamEncodings = setOf(AudioFormat.ENCODING_E_AC3_JOC),
        )
        assertEquals(
            setOf(AudioFormat.ENCODING_E_AC3_JOC, AudioFormat.ENCODING_AC3),
            AudioSpecCollector.collectConfirmedBitstreamEncodings(hdmiActiveBitstream),
        )
    }

    @Test
    fun resolveSurroundSummaryValue_prioritizesHiResPcmAndUsesProvidedPcmLabel() {
        val summary = AudioSpecCollector.resolveSurroundSummaryValue(
            directSurround = emptyList(),
            hiResPcm = listOf("PCM 24-bit", "PCM Float"),
            decoders = listOf("Opus", "FLAC", "AAC"),
            pcmLabel = "Stereo PCM",
            onDeviceSummaryFormatter = { pcm, dec -> "$pcm · On-device: $dec" },
        )
        assertEquals("PCM 24-bit · PCM Float", summary)

        val multichannelDecoder = AudioSpecCollector.resolveSurroundSummaryValue(
            directSurround = emptyList(),
            hiResPcm = emptyList(),
            decoders = listOf("Opus", "FLAC", "AAC", "Dolby Digital"),
            pcmLabel = "Multichannel PCM (5.1.2)",
            onDeviceSummaryFormatter = { pcm, dec -> "$pcm · On-device: $dec" },
        )
        assertEquals("Multichannel PCM (5.1.2) · On-device: Opus, FLAC, AAC", multichannelDecoder)

        val unknownRoutePcm = AudioSpecCollector.resolveSurroundSummaryValue(
            directSurround = emptyList(),
            hiResPcm = emptyList(),
            decoders = emptyList(),
            pcmLabel = "PCM",
            onDeviceSummaryFormatter = { pcm, dec -> "$pcm · On-device: $dec" },
        )
        assertEquals("PCM", unknownRoutePcm)
    }

    @Test
    fun resolveSurroundLayout_requiresMatchingPositionalChannelMask() {
        assertEquals(
            "5.1.2",
            AudioSpecCollector.resolveSurroundLayout(setOf(AudioFormat.CHANNEL_OUT_5POINT1POINT2), maxChannels = 8),
        )
        assertEquals(
            "7.1",
            AudioSpecCollector.resolveSurroundLayout(setOf(AudioFormat.CHANNEL_OUT_7POINT1_SURROUND), maxChannels = 8),
        )
        assertEquals(
            "5.1",
            AudioSpecCollector.resolveSurroundLayout(setOf(AudioFormat.CHANNEL_OUT_5POINT1), maxChannels = 6),
        )
        assertEquals(
            "7.1.4",
            AudioSpecCollector.resolveSurroundLayout(setOf(AudioFormat.CHANNEL_OUT_7POINT1POINT4), maxChannels = 12),
        )
        // Generic 8-channel index mask or count without positional mask must never infer 7.1.
        assertNull(AudioSpecCollector.resolveSurroundLayout(emptySet(), maxChannels = 8))
        // Mismatched lower positional mask must not label an 8-channel device as 5.1.
        assertNull(AudioSpecCollector.resolveSurroundLayout(setOf(AudioFormat.CHANNEL_OUT_5POINT1), maxChannels = 8))
    }

    @Test
    fun resolvePipelineSummaryParts_fallsBackToFeatureChipsWhenMetricsAndTierAbsent() {
        assertEquals(
            listOf("MIDI", "Unprocessed input"),
            AudioSpecCollector.resolvePipelineSummaryParts(
                rateLabel = null,
                bufferLabel = null,
                tierLabel = null,
                featureChips = listOf("MIDI", "Unprocessed input"),
            ),
        )
        assertEquals(
            listOf("48 kHz", "240 frames (5.0 ms)", "Pro Audio (≤ 20 ms)"),
            AudioSpecCollector.resolvePipelineSummaryParts(
                rateLabel = "48 kHz",
                bufferLabel = "240 frames (5.0 ms)",
                tierLabel = "Pro Audio (≤ 20 ms)",
                featureChips = listOf("Pro Audio (≤ 20 ms)", "MIDI"),
            ),
        )
    }

    @Test
    fun resolveActivePcmChannelInfo_excludesCompressedOffloadChannelsAndMasks() {
        assertTrue(AudioSpecCollector.isPcmEncoding(AudioFormat.ENCODING_PCM_16BIT))
        assertTrue(AudioSpecCollector.isPcmEncoding(AudioFormat.ENCODING_PCM_FLOAT))
        assertFalse(AudioSpecCollector.isPcmEncoding(AudioFormat.ENCODING_E_AC3))
        assertFalse(AudioSpecCollector.isPcmEncoding(AudioFormat.ENCODING_AAC_LC))

        val speakerWith51Offload = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.BUILTIN_SPEAKER,
                    isActive = true,
                    encodings = setOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_E_AC3),
                    channelCounts = setOf(2, 6),
                    channelMasks = setOf(AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.CHANNEL_OUT_5POINT1),
                    pcmChannelCounts = setOf(2),
                    pcmChannelMasks = setOf(AudioFormat.CHANNEL_OUT_STEREO),
                ),
            ),
            directMaxChannels = 6,
            directChannelMasks = setOf(AudioFormat.CHANNEL_OUT_5POINT1),
        )
        val speakerPcmInfo = AudioSpecCollector.resolveActivePcmChannelInfo(speakerWith51Offload)
        assertEquals(2, speakerPcmInfo.maxChannels)
        assertEquals(setOf(AudioFormat.CHANNEL_OUT_STEREO), speakerPcmInfo.channelMasks)

        val unknownPcmChannels = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI,
                    isActive = true,
                    channelCounts = setOf(6),
                    channelMasks = setOf(AudioFormat.CHANNEL_OUT_5POINT1),
                ),
            ),
            directMaxChannels = 6,
        )
        assertNull(AudioSpecCollector.resolveActivePcmChannelInfo(unknownPcmChannels).maxChannels)

        val hdmiMultichannelPcm = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI_EARC,
                    isActive = true,
                    pcmChannelCounts = setOf(2, 8),
                    pcmChannelMasks = setOf(AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.CHANNEL_OUT_5POINT1POINT2),
                ),
            ),
        )
        val hdmiPcmInfo = AudioSpecCollector.resolveActivePcmChannelInfo(hdmiMultichannelPcm)
        assertEquals(8, hdmiPcmInfo.maxChannels)
        assertEquals("5.1.2", AudioSpecCollector.resolveSurroundLayout(hdmiPcmInfo.channelMasks, hdmiPcmInfo.maxChannels))
    }

    @Test
    fun resolveHighlights_audioSurroundSpatialAndProAudioFollowPriorityOrder() {
        val surroundEntry = entry("audio_surround_formats").copy(
            audioDetail = AudioDetail(
                hasSurroundPassthrough = true,
                directFormatChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Dolby TrueHD", "Dolby Digital+", "DTS"),
            ),
        )
        val spatialHeadTrackEntry = entry("audio_spatial").copy(
            audioDetail = AudioDetail(
                isSpatialSupported = true,
                isSpatialAvailable = true,
                isSpatialEnabled = true,
                isHeadTrackingAvailable = true,
            ),
        )
        val proAudioEntry = entry("audio_pipeline_latency").copy(
            audioDetail = AudioDetail(isProAudio = true, isLowLatency = true),
        )
        val phoneIdentity = DeviceIdentity(deviceCodename = "test", model = "Test Device", manufacturer = "OEM", sdkInt = 34)
        val snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915)

        val surroundResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(surroundEntry, spatialHeadTrackEntry, proAudioEntry),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        val surroundHighlight = surroundResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }
        assertNotNull(surroundHighlight)
        assertEquals(R.string.highlight_audio_surround_title, surroundHighlight?.titleRes)
        assertEquals(listOf("Dolby Atmos (E-AC-3 JOC), Dolby TrueHD, Dolby Digital+"), surroundHighlight?.subtitleArgs)

        val headTrackResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(spatialHeadTrackEntry, proAudioEntry),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        assertEquals(
            R.string.highlight_audio_spatial_headtrack_title,
            headTrackResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }?.titleRes,
        )

        val proAudioResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(proAudioEntry),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        assertEquals(
            R.string.highlight_audio_pro_title,
            proAudioResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }?.titleRes,
        )
    }

    @Test
    fun resolveHighlights_spatialHeadTrackingRequiresEnabledAvailableSpatializer() {
        val phoneIdentity = DeviceIdentity(deviceCodename = "test", model = "Test Device", manufacturer = "OEM", sdkInt = 34)
        val snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915)

        val disabledWithTracker = entry("audio_spatial").copy(
            audioDetail = AudioDetail(
                isSpatialSupported = true,
                isSpatialAvailable = true,
                isSpatialEnabled = false,
                isHeadTrackingAvailable = true,
            ),
        )
        val disabledResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(disabledWithTracker),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        assertEquals(
            R.string.highlight_audio_spatial_title,
            disabledResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }?.titleRes,
        )

        val unavailableWithTracker = entry("audio_spatial").copy(
            audioDetail = AudioDetail(
                isSpatialSupported = true,
                isSpatialAvailable = false,
                isSpatialEnabled = true,
                isHeadTrackingAvailable = true,
            ),
        )
        val unavailableResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(unavailableWithTracker),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        assertEquals(
            R.string.highlight_audio_spatial_title,
            unavailableResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }?.titleRes,
        )
    }

    @Test
    fun resolveHighlights_omitsAudioHighlightOnWearAndPlainStereo() {
        val plainStereoEntry = entry("audio_surround_formats").copy(
            audioDetail = AudioDetail(hasSurroundPassthrough = false, decoderChips = listOf("Opus", "AAC")),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(plainStereoEntry),
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(deviceCodename = "plain", model = "Plain Phone", manufacturer = "OEM", sdkInt = 31),
        )
        assertTrue(result.specs.none { it.category == HighlightCategory.AUDIO })

        val wearEntries = listOf(
            entry("wear_screen_shape"),
            entry("audio_pipeline_latency").copy(audioDetail = AudioDetail(isProAudio = true)),
        )
        val wearResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = wearEntries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 227, windowHeightDp = 227),
            identity = DeviceIdentity(deviceCodename = "watch", model = "Watch", manufacturer = "OEM", sdkInt = 35),
        )
        assertTrue(wearResult.specs.none { it.category == HighlightCategory.AUDIO })
    }

    private fun entry(id: String) = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.HARDWARE,
        sectionTitle = "Test",
        key = id,
        value = "v",
        description = "",
    )
}
