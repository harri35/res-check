package com.harrikirik.rescheck

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioDetail
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.AudioPlatformProbe
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioRouteType
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.DeviceIdentity
import org.junit.Assert.assertEquals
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
    fun resolveHighlights_audioSurroundSpatialAndProAudioFollowPriorityOrder() {
        val surroundEntry = entry("audio_surround_formats").copy(
            audioDetail = AudioDetail(
                hasSurroundPassthrough = true,
                directFormatChips = listOf("Dolby Atmos (E-AC-3 JOC)", "Dolby TrueHD", "Dolby Digital+", "DTS"),
            ),
        )
        val spatialHeadTrackEntry = entry("audio_spatial").copy(
            audioDetail = AudioDetail(isSpatialSupported = true, isHeadTrackingAvailable = true),
        )
        val spatialOnlyEntry = entry("audio_spatial").copy(
            audioDetail = AudioDetail(isSpatialSupported = true, isHeadTrackingAvailable = false),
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

        val spatialResult = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = listOf(spatialOnlyEntry, proAudioEntry),
            snapshot = snapshot,
            identity = phoneIdentity,
        )
        assertEquals(
            R.string.highlight_audio_spatial_title,
            spatialResult.specs.firstOrNull { it.category == HighlightCategory.AUDIO }?.titleRes,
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
