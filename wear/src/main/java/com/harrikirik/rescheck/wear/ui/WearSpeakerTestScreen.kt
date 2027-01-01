@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.harrikirik.rescheck.wear.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OutlinedCard
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.harrikirik.rescheck.model.AudioTestChannel
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.AudioPlaybackState
import com.harrikirik.rescheck.util.AudioRouteChangeMonitor
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.AudioTestPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.harrikirik.rescheck.core.R as CoreR

private const val WEAR_VOLUME_POLL_INTERVAL_MS = 500L

data class WearSpeakerPreviewData(
    val outputLabel: String = "Built-in speaker",
    val volumePercent: Int = 60,
    val hasExternalStereo: Boolean = false,
    val playbackState: AudioPlaybackState = AudioPlaybackState.Idle,
)

private data class WearSpeakerUiState(
    val outputLabel: String,
    val volumePercent: Int?,
    val hasExternalStereo: Boolean,
    val playbackState: AudioPlaybackState,
)

@Composable
fun WearSpeakerTestScreen(previewData: WearSpeakerPreviewData? = null) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current || previewData != null
    val coroutineScope = rememberCoroutineScope()
    val player = remember(context, isInspection) {
        if (isInspection) null else AudioTestPlayer(context, coroutineScope)
    }
    val livePlaybackState by (player?.state?.collectAsState() ?: remember { mutableStateOf(AudioPlaybackState.Idle) })
    var snapshot by remember { mutableStateOf(AudioSpecCollector.cachedSnapshot()) }
    var volumePercent by remember(previewData) {
        mutableStateOf(previewData?.volumePercent ?: if (isInspection) 60 else AudioTestPlayer.readMediaVolumePercent(context))
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    if (!isInspection) {
        WearSpeakerEffects(
            context = context,
            player = player,
            refreshTrigger = refreshTrigger,
            onStateUpdated = { updated, vol ->
                if (updated != null) snapshot = updated
                volumePercent = vol
            },
            onRouteChanged = { refreshTrigger++ },
        )
    }

    val hasExternalStereo = previewData?.hasExternalStereo ?: AudioTestPlayer.hasExternalStereoRoute(snapshot)
    val uiState = WearSpeakerUiState(
        outputLabel = previewData?.outputLabel ?: resolveWearOutputLabel(context, snapshot),
        volumePercent = volumePercent,
        hasExternalStereo = hasExternalStereo,
        playbackState = previewData?.playbackState ?: livePlaybackState,
    )
    val refreshVolumeNow: () -> Unit = {
        if (!isInspection) volumePercent = AudioTestPlayer.readMediaVolumePercent(context)
    }

    WearSpeakerTestContent(
        uiState = uiState,
        onPlayChannel = { channel ->
            refreshVolumeNow()
            player?.playChannel(channel)
        },
        onPlaySweep = {
            refreshVolumeNow()
            player?.playFrequencySweep(channelCount = if (hasExternalStereo) 2 else 1)
        },
        onStop = { player?.stop() },
    )
}

@Composable
private fun WearSpeakerEffects(
    context: Context,
    player: AudioTestPlayer?,
    refreshTrigger: Int,
    onStateUpdated: (AudioSpecCollector.AudioSnapshot?, Int?) -> Unit,
    onRouteChanged: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnStateUpdated by rememberUpdatedState(onStateUpdated)
    val latestOnRouteChanged by rememberUpdatedState(onRouteChanged)
    DisposableEffect(player) {
        onDispose { player?.close() }
    }
    DisposableEffect(context) {
        val handle = AudioRouteChangeMonitor.register(context) {
            latestOnRouteChanged()
        }
        onDispose { runCatching { handle.close() } }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player?.stop()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        latestOnRouteChanged()
    }
    LaunchedEffect(refreshTrigger) {
        val updated = withContext(Dispatchers.IO) {
            AudioSpecCollector.probe(context, forceRefresh = refreshTrigger > 0)
        }
        latestOnStateUpdated(updated, AudioTestPlayer.readMediaVolumePercent(context))
    }
    LaunchedEffect(lifecycleOwner, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastActiveIds = AudioTestPlayer.readActiveOutputDeviceIds(context)
            while (true) {
                delay(WEAR_VOLUME_POLL_INTERVAL_MS)
                latestOnStateUpdated(null, AudioTestPlayer.readMediaVolumePercent(context))
                val currentActiveIds = AudioTestPlayer.readActiveOutputDeviceIds(context)
                if (currentActiveIds != lastActiveIds) {
                    lastActiveIds = currentActiveIds
                    latestOnRouteChanged()
                }
            }
        }
    }
}

private fun resolveWearOutputLabel(
    context: Context,
    snapshot: AudioSpecCollector.AudioSnapshot?,
): String {
    if (snapshot == null || snapshot.connectedOutputs.isEmpty()) {
        return context.getString(CoreR.string.tool_audio_output_unknown)
    }
    val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
    val routes = activeRoutes.ifEmpty { snapshot.connectedOutputs }
    return routes
        .map { AudioSpecCollector.routeTypeLabel(context, it.routeType) }
        .distinct()
        .joinToString(", ")
}

@Composable
private fun WearSpeakerTestContent(
    uiState: WearSpeakerUiState,
    onPlayChannel: (AudioTestChannel) -> Unit,
    onPlaySweep: () -> Unit,
    onStop: () -> Unit,
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = if (scrollCaptureInProgress) {
            null
        } else {
            { ScrollIndicator(state = columnState) }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            wearSpeakerTestItems(
                uiState = uiState,
                spec = transformationSpec,
                onPlayChannel = onPlayChannel,
                onPlaySweep = onPlaySweep,
                onStop = onStop,
            )
        }
    }
}

private fun TransformingLazyColumnScope.wearSpeakerTestItems(
    uiState: WearSpeakerUiState,
    spec: TransformationSpec,
    onPlayChannel: (AudioTestChannel) -> Unit,
    onPlaySweep: () -> Unit,
    onStop: () -> Unit,
) {
    val isPlayingChannel = uiState.playbackState is AudioPlaybackState.PlayingChannel
    item(key = "audio_tool_header") {
        ListHeader(
            transformation = SurfaceTransformation(spec),
            modifier = Modifier
                .fillMaxWidth()
                .transformedHeight(this, spec)
                .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
        ) {
            Text(
                text = stringResource(CoreR.string.tool_audio_title),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    item(key = "audio_status_card") {
        WearSpeakerStatusCard(
            outputLabel = uiState.outputLabel,
            volumePercent = uiState.volumePercent,
            playbackState = uiState.playbackState,
            spec = spec,
        )
    }
    item(key = "audio_tone_button") {
        WearSpeakerActionButton(
            label = stringResource(
                if (isPlayingChannel) CoreR.string.tool_audio_stop else CoreR.string.tool_audio_wear_tone,
            ),
            spec = spec,
            onClick = { if (isPlayingChannel) onStop() else onPlayChannel(AudioTestChannel.BOTH) },
        )
    }
    if (uiState.hasExternalStereo) {
        wearStereoChannelItems(spec = spec, onPlayChannel = onPlayChannel)
    }
    wearFrequencySweepItem(
        playbackState = uiState.playbackState,
        spec = spec,
        onPlaySweep = onPlaySweep,
        onStop = onStop,
    )
}

private fun TransformingLazyColumnScope.wearStereoChannelItems(
    spec: TransformationSpec,
    onPlayChannel: (AudioTestChannel) -> Unit,
) {
    item(key = "audio_left_button") {
        WearSpeakerActionButton(
            label = stringResource(CoreR.string.tool_audio_ch_left),
            spec = spec,
            onClick = { onPlayChannel(AudioTestChannel.LEFT) },
        )
    }
    item(key = "audio_right_button") {
        WearSpeakerActionButton(
            label = stringResource(CoreR.string.tool_audio_ch_right),
            spec = spec,
            onClick = { onPlayChannel(AudioTestChannel.RIGHT) },
        )
    }
}

private fun TransformingLazyColumnScope.wearFrequencySweepItem(
    playbackState: AudioPlaybackState,
    spec: TransformationSpec,
    onPlaySweep: () -> Unit,
    onStop: () -> Unit,
) {
    val sweepState = playbackState as? AudioPlaybackState.PlayingSweep
    val isSweeping = sweepState != null
    item(key = "audio_sweep_button") {
        val sweepLabel = if (sweepState != null) {
            stringResource(CoreR.string.tool_audio_freq_hz, sweepState.currentHz)
        } else {
            stringResource(CoreR.string.tool_audio_freq_sweep_title)
        }
        WearSpeakerActionButton(
            label = sweepLabel,
            secondaryLabel = if (isSweeping) {
                stringResource(CoreR.string.tool_audio_stop)
            } else {
                stringResource(CoreR.string.tool_audio_freq_sweep_range)
            },
            spec = spec,
            onClick = { if (isSweeping) onStop() else onPlaySweep() },
        )
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearSpeakerStatusCard(
    outputLabel: String,
    volumePercent: Int?,
    playbackState: AudioPlaybackState,
    spec: TransformationSpec,
) {
    val isMuted = volumePercent == 0
    val statusLine = when {
        isMuted -> stringResource(CoreR.string.tool_audio_wear_muted)
        playbackState is AudioPlaybackState.Unavailable -> stringResource(playbackState.messageRes)
        playbackState is AudioPlaybackState.PlayingChannel ->
            stringResource(CoreR.string.tool_audio_playing_channel, stringResource(playbackState.channel.fullLabelRes))
        else -> null
    }
    val statusColor = when {
        isMuted || playbackState is AudioPlaybackState.Unavailable -> MaterialTheme.colorScheme.error
        playbackState is AudioPlaybackState.PlayingChannel -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OutlinedCard(
        onClick = {},
        enabled = false,
        transformation = SurfaceTransformation(spec),
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this, spec)
            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = outputLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (volumePercent != null && !isMuted) {
                Text(
                    text = stringResource(CoreR.string.tool_audio_volume_percent, volumePercent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (statusLine != null) {
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.WearSpeakerActionButton(
    label: String,
    spec: TransformationSpec,
    onClick: () -> Unit,
    secondaryLabel: String? = null,
) {
    FilledTonalButton(
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        secondaryLabel = secondaryLabel?.let { sub ->
            {
                Text(
                    text = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        icon = {
            Icon(
                imageVector = ResCheckIcons.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
        },
        transformation = SurfaceTransformation(spec),
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this, spec)
            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
    )
}
