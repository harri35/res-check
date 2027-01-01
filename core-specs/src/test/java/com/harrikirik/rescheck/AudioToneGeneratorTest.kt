package com.harrikirik.rescheck

import android.media.AudioFormat
import com.harrikirik.rescheck.model.AudioTestChannel
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioRouteType
import com.harrikirik.rescheck.util.AudioSpecCollector.AudioSnapshot
import com.harrikirik.rescheck.util.AudioSpecCollector.RawAudioOutputRoute
import com.harrikirik.rescheck.util.AudioSpecCollector.RawSpatializerInfo
import com.harrikirik.rescheck.util.AudioTestPlayer
import com.harrikirik.rescheck.util.AudioToneGenerator
import com.harrikirik.rescheck.util.Surround51CapabilityReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

@Suppress("MagicNumber")
class AudioToneGeneratorTest {

    @Test
    fun generateChannelTonePcm16_stereoIsolatesLeftRightAndPopulatesBoth() {
        val leftPcm = AudioToneGenerator.generateChannelTonePcm16(AudioTestChannel.LEFT, sampleRateHz = 8_000, durationMs = 100)
        assertEquals(800 * 2, leftPcm.size)
        var leftNonZero = 0
        for (frame in 0 until 800) {
            if (leftPcm[frame * 2].toInt() != 0) leftNonZero++
            assertEquals("Right channel must be silent during LEFT test", 0, leftPcm[frame * 2 + 1].toInt())
        }
        assertTrue(leftNonZero > 500)

        val rightPcm = AudioToneGenerator.generateChannelTonePcm16(AudioTestChannel.RIGHT, sampleRateHz = 8_000, durationMs = 100)
        var rightNonZero = 0
        for (frame in 0 until 800) {
            assertEquals("Left channel must be silent during RIGHT test", 0, rightPcm[frame * 2].toInt())
            if (rightPcm[frame * 2 + 1].toInt() != 0) rightNonZero++
        }
        assertTrue(rightNonZero > 500)

        val bothPcm = AudioToneGenerator.generateChannelTonePcm16(AudioTestChannel.BOTH, sampleRateHz = 8_000, durationMs = 100)
        var bothNonZero = 0
        for (frame in 0 until 800) {
            assertEquals(bothPcm[frame * 2], bothPcm[frame * 2 + 1])
            if (bothPcm[frame * 2].toInt() != 0) bothNonZero++
        }
        assertTrue(bothNonZero > 500)
    }

    @Test
    fun generateChannelTonePcm16_surround51IsolatesEveryChannelIndex() {
        val expectedIndices = mapOf(
            AudioTestChannel.FRONT_LEFT to 0,
            AudioTestChannel.FRONT_RIGHT to 1,
            AudioTestChannel.CENTER to 2,
            AudioTestChannel.LFE to 3,
            AudioTestChannel.SURROUND_LEFT to 4,
            AudioTestChannel.SURROUND_RIGHT to 5,
        )

        for ((channel, expectedIndex) in expectedIndices) {
            val pcm = AudioToneGenerator.generateChannelTonePcm16(channel, sampleRateHz = 8_000, durationMs = 120)
            assertSingleSurroundChannelActive(pcm = pcm, channel = channel, expectedIndex = expectedIndex)
        }
    }

    private fun assertSingleSurroundChannelActive(
        pcm: ShortArray,
        channel: AudioTestChannel,
        expectedIndex: Int,
    ) {
        val frames = 960
        assertEquals(frames * 6, pcm.size)
        val activeNonZero = (0 until frames).count { frame -> pcm[frame * 6 + expectedIndex].toInt() != 0 }
        assertTrue("Expected audible signal for $channel", activeNonZero > 500)
        for (ch in 0 until 6) {
            if (ch == expectedIndex) continue
            for (frame in 0 until frames) {
                assertEquals("Channel $ch must be silent for $channel", 0, pcm[frame * 6 + ch].toInt())
            }
        }
    }

    @Test
    fun generateChannelTonePcm16_appliesClickFreeEnvelopeAndSafeAmplitudeCap() {
        val maxAllowed = (Short.MAX_VALUE * AudioToneGenerator.SAFE_PEAK_AMPLITUDE).roundToInt() + 1
        for (channel in listOf(AudioTestChannel.LEFT, AudioTestChannel.LFE)) {
            val pcm = AudioToneGenerator.generateChannelTonePcm16(channel, sampleRateHz = 16_000, durationMs = 200)
            val channels = channel.totalChannels
            val lastFrameStart = pcm.size - channels
            for (ch in 0 until channels) {
                assertEquals("Start sample must fade from 0", 0, pcm[ch].toInt())
                assertEquals("End sample must fade to 0", 0, pcm[lastFrameStart + ch].toInt())
            }
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Peak $peak exceeded safe ceiling $maxAllowed", peak <= maxAllowed)
            assertTrue("Peak $peak unexpectedly low", peak > maxAllowed / 2)
        }
    }

    @Test
    fun generateLogSweepPcm16_respectsEnvelopeAmplitudeAndMonotonicFrequency() {
        val maxAllowed = (Short.MAX_VALUE * AudioToneGenerator.SAFE_PEAK_AMPLITUDE).roundToInt() + 1
        val pcm = AudioToneGenerator.generateLogSweepPcm16(
            startHz = 100.0,
            endHz = 8_000.0,
            sampleRateHz = 24_000,
            durationMs = 250,
            channelCount = 2,
        )
        assertEquals(6_000 * 2, pcm.size)
        assertEquals(0, pcm[0].toInt())
        assertEquals(0, pcm[pcm.size - 1].toInt())
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue(peak in (maxAllowed / 2)..maxAllowed)

        assertEquals(100, AudioToneGenerator.sweepFrequencyAtProgress(0f))
        assertEquals(894, AudioToneGenerator.sweepFrequencyAtProgress(0.5f))
        assertEquals(8_000, AudioToneGenerator.sweepFrequencyAtProgress(1f))
        assertEquals(100, AudioToneGenerator.sweepFrequencyAtProgress(-0.5f))
        assertEquals(8_000, AudioToneGenerator.sweepFrequencyAtProgress(1.5f))
    }

    @Test
    fun audioTestPlayerHelpers_resolve51ReasonAndExternalStereoRoute() {
        val hdmi51Snapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI_EARC,
                    isActive = true,
                    pcmChannelCounts = setOf(2, 6),
                    pcmChannelMasks = setOf(AudioFormat.CHANNEL_OUT_5POINT1),
                ),
            ),
        )
        assertEquals(
            Surround51CapabilityReason.MULTICHANNEL_OUTPUT,
            AudioTestPlayer.resolve51CapabilityReason(hdmi51Snapshot),
        )
        assertTrue(AudioTestPlayer.hasExternalStereoRoute(hdmi51Snapshot))

        val spatial51Snapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(routeType = AudioRouteType.BLUETOOTH_A2DP, isActive = true),
            ),
            spatializer = RawSpatializerInfo(
                isSupported = true,
                isAvailable = true,
                isEnabled = true,
                canSpatialize51 = true,
            ),
        )
        assertEquals(
            Surround51CapabilityReason.SPATIALIZER_HEADSET,
            AudioTestPlayer.resolve51CapabilityReason(spatial51Snapshot),
        )
        assertTrue(AudioTestPlayer.hasExternalStereoRoute(spatial51Snapshot))

        val speakerOnlySnapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(routeType = AudioRouteType.BUILTIN_SPEAKER, isActive = true),
            ),
            spatializer = RawSpatializerInfo(
                isSupported = true,
                isAvailable = false,
                isEnabled = false,
                canSpatialize51 = false,
            ),
        )
        assertEquals(
            Surround51CapabilityReason.NONE,
            AudioTestPlayer.resolve51CapabilityReason(speakerOnlySnapshot),
        )
        assertFalse(AudioTestPlayer.hasExternalStereoRoute(speakerOnlySnapshot))
    }

    @Test
    fun resolve51CapabilityReason_rejectsStereoHdmiAndBitstreamOnlyRoutes() {
        val stereoHdmiSnapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI,
                    isActive = true,
                    encodings = setOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_AC3),
                    pcmChannelCounts = setOf(2),
                ),
            ),
            bitstreamEncodings = setOf(AudioFormat.ENCODING_AC3),
        )
        assertEquals(
            Surround51CapabilityReason.NONE,
            AudioTestPlayer.resolve51CapabilityReason(stereoHdmiSnapshot),
        )
        assertTrue(AudioTestPlayer.hasExternalStereoRoute(stereoHdmiSnapshot))
    }

    @Test
    fun hasExternalStereoRoute_rejectsKnownMonoExternalRoutesAndPreservesUnknownFallback() {
        val monoScoSnapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.BLUETOOTH_SCO,
                    isActive = true,
                    pcmChannelCounts = setOf(1),
                ),
            ),
        )
        assertFalse(AudioTestPlayer.hasExternalStereoRoute(monoScoSnapshot))

        val monoFallbackChannelCountSnapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.USB_AUDIO,
                    isActive = true,
                    channelCounts = setOf(1),
                ),
            ),
        )
        assertFalse(AudioTestPlayer.hasExternalStereoRoute(monoFallbackChannelCountSnapshot))

        val unknownChannelsBtSnapshot = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.BLUETOOTH_A2DP,
                    isActive = true,
                ),
            ),
        )
        assertTrue(AudioTestPlayer.hasExternalStereoRoute(unknownChannelsBtSnapshot))
    }

    @Test
    fun resolve51CapabilityReason_handlesPreApi33UnknownActiveRoutingAndApi33InactiveRoutes() {
        val preApi33Hdmi51 = AudioSnapshot(
            isActiveRoutingKnown = false,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI,
                    isActive = false,
                    pcmChannelCounts = setOf(2, 6),
                ),
            ),
        )
        assertEquals(
            Surround51CapabilityReason.MULTICHANNEL_OUTPUT,
            AudioTestPlayer.resolve51CapabilityReason(preApi33Hdmi51),
        )

        val preApi33StereoBitstreamOnly = AudioSnapshot(
            isActiveRoutingKnown = false,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI,
                    isActive = false,
                    encodings = setOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_AC3),
                    pcmChannelCounts = setOf(2),
                ),
            ),
            bitstreamEncodings = setOf(AudioFormat.ENCODING_AC3),
        )
        assertEquals(
            Surround51CapabilityReason.NONE,
            AudioTestPlayer.resolve51CapabilityReason(preApi33StereoBitstreamOnly),
        )

        val api33InactiveHdmiActiveBt = AudioSnapshot(
            isActiveRoutingKnown = true,
            connectedOutputs = listOf(
                RawAudioOutputRoute(
                    routeType = AudioRouteType.BLUETOOTH_A2DP,
                    isActive = true,
                    pcmChannelCounts = setOf(2),
                ),
                RawAudioOutputRoute(
                    routeType = AudioRouteType.HDMI_EARC,
                    isActive = false,
                    pcmChannelCounts = setOf(2, 6, 8),
                ),
            ),
        )
        assertEquals(
            Surround51CapabilityReason.NONE,
            AudioTestPlayer.resolve51CapabilityReason(api33InactiveHdmiActiveBt),
        )
    }
}
