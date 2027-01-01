package com.harrikirik.rescheck.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioChannelMode
import com.harrikirik.rescheck.model.AudioTestChannel
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.ui.theme.ResCheckTheme
import com.harrikirik.rescheck.util.AudioPlaybackState
import com.harrikirik.rescheck.util.Surround51CapabilityReason

@Preview(name = "Speaker Tester Stereo (EN Dark)", device = Devices.PHONE, showBackground = true)
@Preview(name = "Speaker Tester Stereo (ET Dark)", device = Devices.PHONE, locale = "et", showBackground = true)
@Composable
fun SpeakerChannelTesterStereoPreview() {
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpeakerChannelTesterScreen(
            onClose = {},
            previewData = SpeakerTesterPreviewData(
                activeOutputLabel = stringResource(R.string.audio_route_bt_a2dp),
                volumePercent = 60,
                surround51Reason = Surround51CapabilityReason.SPATIALIZER_HEADSET,
                initialMode = AudioChannelMode.STEREO,
                playbackState = AudioPlaybackState.PlayingChannel(AudioTestChannel.LEFT),
            ),
        )
    }
}

@Preview(name = "Speaker Tester 5.1 (Phone Dark)", device = Devices.PHONE, showBackground = true)
@Composable
fun SpeakerChannelTester51PhonePreview() {
    SpeakerChannelTester51PreviewContent(isTvMode = false)
}

@Preview(name = "Speaker Tester 5.1 (TV 1080p)", device = Devices.TV_1080p, showBackground = true)
@Composable
fun SpeakerChannelTester51TvPreview() {
    SpeakerChannelTester51PreviewContent(isTvMode = true)
}

@Composable
private fun SpeakerChannelTester51PreviewContent(isTvMode: Boolean) {
    ResCheckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        SpeakerChannelTesterScreen(
            onClose = {},
            isTvMode = isTvMode,
            previewData = SpeakerTesterPreviewData(
                activeOutputLabel = stringResource(R.string.audio_route_hdmi_earc),
                volumePercent = 50,
                surround51Reason = Surround51CapabilityReason.MULTICHANNEL_OUTPUT,
                initialMode = AudioChannelMode.SURROUND_5_1,
                playbackState = AudioPlaybackState.PlayingChannel(AudioTestChannel.CENTER, isAutoSweep = true),
            ),
        )
    }
}
