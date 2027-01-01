@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.ui.tools

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioChannelMode
import com.harrikirik.rescheck.model.AudioTestChannel
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.ui.theme.ApiCodeTextStyle
import com.harrikirik.rescheck.util.AudioPlaybackState
import com.harrikirik.rescheck.util.AudioRouteChangeMonitor
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.AudioTestPlayer
import com.harrikirik.rescheck.util.Surround51CapabilityReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VOLUME_REFRESH_DELAY_MS = 60L
private const val VOLUME_POLL_INTERVAL_MS = 500L

data class SpeakerTesterPreviewData(
    val activeOutputLabel: String = "Bluetooth A2DP",
    val volumePercent: Int = 60,
    val surround51Reason: Surround51CapabilityReason = Surround51CapabilityReason.NONE,
    val initialMode: AudioChannelMode = AudioChannelMode.STEREO,
    val playbackState: AudioPlaybackState = AudioPlaybackState.Idle,
)

private data class SpeakerTesterUiState(
    val activeOutputLabel: String,
    val volumePercent: Int?,
    val surround51Reason: Surround51CapabilityReason,
    val selectedMode: AudioChannelMode,
    val playbackState: AudioPlaybackState,
    val isTvMode: Boolean,
)

private data class SpeakerTesterActions(
    val onSelectMode: (AudioChannelMode) -> Unit,
    val onPlayChannel: (AudioTestChannel) -> Unit,
    val onPlayAutoSweep: () -> Unit,
    val onPlayFrequencySweep: () -> Unit,
    val onStop: () -> Unit,
    val onClose: () -> Unit,
)

@Composable
fun SpeakerChannelTesterScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false,
    previewData: SpeakerTesterPreviewData? = null,
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current || previewData != null
    val coroutineScope = rememberCoroutineScope()
    val player = remember(context, isInspection) {
        if (isInspection) null else AudioTestPlayer(context, coroutineScope)
    }
    val livePlaybackState by (player?.state?.collectAsState() ?: remember { mutableStateOf(AudioPlaybackState.Idle) })
    var audioSnapshot by remember { mutableStateOf(AudioSpecCollector.cachedSnapshot()) }
    var volumePercent by remember(previewData) {
        mutableStateOf(resolveInitialVolumePercent(context, previewData, isInspection))
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var selectedMode by rememberSaveable { mutableStateOf(previewData?.initialMode ?: AudioChannelMode.STEREO) }
    val primaryFocusRequester = remember { FocusRequester() }
    val surround51Reason = previewData?.surround51Reason ?: AudioTestPlayer.resolve51CapabilityReason(audioSnapshot)

    if (!isInspection) {
        SpeakerTesterEffects(
            context = context,
            player = player,
            refreshTrigger = refreshTrigger,
            onStateUpdated = { snapshot, vol ->
                if (snapshot != null) audioSnapshot = snapshot
                volumePercent = vol
            },
            onRouteChanged = { refreshTrigger++ },
        )
    }
    LaunchedEffect(surround51Reason) {
        if (surround51Reason == Surround51CapabilityReason.NONE && selectedMode == AudioChannelMode.SURROUND_5_1) {
            selectedMode = AudioChannelMode.STEREO
            player?.stop()
        }
    }
    LaunchedEffect(Unit) { runCatching { primaryFocusRequester.requestFocus() } }

    val refreshVolumeNow: () -> Unit = {
        if (!isInspection) volumePercent = AudioTestPlayer.readMediaVolumePercent(context)
    }
    val uiState = SpeakerTesterUiState(
        activeOutputLabel = previewData?.activeOutputLabel ?: resolveActiveOutputLabel(context, audioSnapshot),
        volumePercent = volumePercent,
        surround51Reason = surround51Reason,
        selectedMode = selectedMode,
        playbackState = previewData?.playbackState ?: livePlaybackState,
        isTvMode = isTvMode,
    )
    SpeakerTesterSurface(
        uiState = uiState,
        actions = buildSpeakerTesterActions(player, selectedMode, { selectedMode = it }, refreshVolumeNow, onClose),
        primaryFocusRequester = primaryFocusRequester,
        onVolumeKeyPressed = {
            coroutineScope.launch {
                delay(VOLUME_REFRESH_DELAY_MS)
                refreshVolumeNow()
            }
        },
        modifier = modifier,
    )
}

private fun resolveInitialVolumePercent(
    context: Context,
    previewData: SpeakerTesterPreviewData?,
    isInspection: Boolean,
): Int? = when {
    previewData != null -> previewData.volumePercent
    isInspection -> 60
    else -> AudioTestPlayer.readMediaVolumePercent(context)
}

@Composable
private fun SpeakerTesterSurface(
    uiState: SpeakerTesterUiState,
    actions: SpeakerTesterActions,
    primaryFocusRequester: FocusRequester,
    onVolumeKeyPressed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                handleSpeakerTesterKeyEvent(
                    event = event,
                    uiState = uiState,
                    actions = actions,
                    onVolumeKeyPressed = onVolumeKeyPressed,
                )
            },
    ) {
        SpeakerChannelTesterBody(uiState = uiState, actions = actions, primaryFocusRequester = primaryFocusRequester)
    }
}

private fun buildSpeakerTesterActions(
    player: AudioTestPlayer?,
    selectedMode: AudioChannelMode,
    onModeSelected: (AudioChannelMode) -> Unit,
    onRefreshVolume: () -> Unit,
    onClose: () -> Unit,
): SpeakerTesterActions = SpeakerTesterActions(
    onSelectMode = { mode ->
        if (selectedMode != mode) {
            onModeSelected(mode)
            player?.stop()
        }
    },
    onPlayChannel = { channel ->
        onRefreshVolume()
        player?.playChannel(channel)
    },
    onPlayAutoSweep = {
        onRefreshVolume()
        player?.playAutoSweep(selectedMode)
    },
    onPlayFrequencySweep = {
        onRefreshVolume()
        player?.playFrequencySweep()
    },
    onStop = { player?.stop() },
    onClose = {
        player?.stop()
        onClose()
    },
)

@Composable
private fun SpeakerTesterEffects(
    context: Context,
    player: AudioTestPlayer?,
    refreshTrigger: Int,
    onStateUpdated: (AudioSpecCollector.AudioSnapshot?, Int?) -> Unit,
    onRouteChanged: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnStateUpdated by rememberUpdatedState(onStateUpdated)
    val latestOnRouteChanged by rememberUpdatedState(onRouteChanged)
    DisposableEffect(context) {
        val activity = context.findHostActivity()
        val previousStream = activity?.volumeControlStream
        activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        val handle = AudioRouteChangeMonitor.register(context) { latestOnRouteChanged() }
        onDispose {
            runCatching { handle.close() }
            if (activity != null && previousStream != null) {
                activity.volumeControlStream = previousStream
            }
        }
    }
    DisposableEffect(player) {
        onDispose { player?.close() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player?.stop()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        latestOnRouteChanged()
    }
    LaunchedEffect(refreshTrigger) {
        val snapshot = withContext(Dispatchers.IO) {
            AudioSpecCollector.probe(context, forceRefresh = refreshTrigger > 0)
        }
        latestOnStateUpdated(snapshot, AudioTestPlayer.readMediaVolumePercent(context))
    }
    LaunchedEffect(lifecycleOwner, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastActiveIds = AudioTestPlayer.readActiveOutputDeviceIds(context)
            while (true) {
                delay(VOLUME_POLL_INTERVAL_MS)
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

private fun isVolumeKey(key: Key): Boolean =
    key == Key.VolumeUp || key == Key.VolumeDown || key == Key.VolumeMute

private fun resolveChannelShortcut(
    key: Key,
    mode: AudioChannelMode,
): AudioTestChannel? {
    val isSurround = mode == AudioChannelMode.SURROUND_5_1
    return when (key) {
        Key.L -> if (isSurround) AudioTestChannel.FRONT_LEFT else AudioTestChannel.LEFT
        Key.B -> if (isSurround) AudioTestChannel.CENTER else AudioTestChannel.BOTH
        Key.R -> if (isSurround) AudioTestChannel.FRONT_RIGHT else AudioTestChannel.RIGHT
        else -> null
    }
}

private fun handleSpeakerTesterKeyEvent(
    event: KeyEvent,
    uiState: SpeakerTesterUiState,
    actions: SpeakerTesterActions,
    onVolumeKeyPressed: () -> Unit,
): Boolean {
    if (isVolumeKey(event.key) && (event.type == KeyEventType.KeyDown || event.type == KeyEventType.KeyUp)) {
        onVolumeKeyPressed()
        return false
    }
    if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) return false
    if (uiState.isTvMode) return false

    val shortcutChannel = resolveChannelShortcut(event.key, uiState.selectedMode)
    if (shortcutChannel != null) {
        actions.onPlayChannel(shortcutChannel)
        return true
    }
    if (event.key == Key.Spacebar) {
        val isPlaying = uiState.playbackState is AudioPlaybackState.PlayingChannel ||
            uiState.playbackState is AudioPlaybackState.PlayingSweep
        if (isPlaying) actions.onStop() else actions.onPlayAutoSweep()
        return true
    }
    return false
}

private fun resolveActiveOutputLabel(
    context: Context,
    snapshot: AudioSpecCollector.AudioSnapshot?,
): String {
    if (snapshot == null || snapshot.connectedOutputs.isEmpty()) {
        return context.getString(R.string.tool_audio_output_unknown)
    }
    val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
    val routes = activeRoutes.ifEmpty { snapshot.connectedOutputs }
    return routes
        .map { AudioSpecCollector.routeTypeLabel(context, it.routeType) }
        .distinct()
        .joinToString(" · ")
}

@Composable
private fun SpeakerChannelTesterBody(
    uiState: SpeakerTesterUiState,
    actions: SpeakerTesterActions,
    primaryFocusRequester: FocusRequester,
) {
    val spacing = if (uiState.isTvMode) 10.dp else 14.dp
    val screenPadding = if (uiState.isTvMode) 16.dp else 20.dp
    val maxWidth = if (uiState.isTvMode) 880.dp else 760.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            SpeakerTesterHeader(isTvMode = uiState.isTvMode, onClose = actions.onClose)
            SpeakerOutputStatusCard(uiState = uiState)
            if (uiState.isTvMode) {
                SpeakerTvCardsRow(
                    uiState = uiState,
                    actions = actions,
                    primaryFocusRequester = primaryFocusRequester,
                )
            } else {
                SpeakerChannelPadCard(
                    uiState = uiState,
                    actions = actions,
                    primaryFocusRequester = primaryFocusRequester,
                )
                SpeakerFrequencySweepCard(
                    playbackState = uiState.playbackState,
                    isTvMode = false,
                    onStartSweep = actions.onPlayFrequencySweep,
                    onStop = actions.onStop,
                )
                Text(
                    text = stringResource(R.string.tool_audio_desktop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SpeakerTvCardsRow(
    uiState: SpeakerTesterUiState,
    actions: SpeakerTesterActions,
    primaryFocusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1.45f)) {
            SpeakerChannelPadCard(
                uiState = uiState,
                actions = actions,
                primaryFocusRequester = primaryFocusRequester,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SpeakerFrequencySweepCard(
                playbackState = uiState.playbackState,
                isTvMode = true,
                onStartSweep = actions.onPlayFrequencySweep,
                onStop = actions.onStop,
            )
            Text(
                text = stringResource(R.string.tool_audio_tv_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpeakerTesterHeader(
    isTvMode: Boolean,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ResCheckIcons.VolumeUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = stringResource(R.string.tool_audio_title),
                style = if (isTvMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (!isTvMode) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(
                    imageVector = ResCheckIcons.Close,
                    contentDescription = stringResource(R.string.cd_close_tool),
                )
            }
        }
    }
}

@Composable
private fun SpeakerOutputStatusCard(uiState: SpeakerTesterUiState) {
    val isMuted = uiState.volumePercent == 0
    val cardPadding = if (uiState.isTvMode) 12.dp else 16.dp
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = uiState.activeOutputLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                uiState.volumePercent?.let { percent ->
                    SpeakerVolumeBadge(percent = percent, isMuted = isMuted)
                }
            }
            if (isMuted) {
                Text(
                    text = stringResource(R.string.tool_audio_volume_muted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                SpeakerPlaybackStatusCaption(playbackState = uiState.playbackState)
            }
        }
    }
}

@Composable
private fun SpeakerVolumeBadge(
    percent: Int,
    isMuted: Boolean,
) {
    Surface(
        color = if (isMuted) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isMuted) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isMuted) ResCheckIcons.VolumeMute else ResCheckIcons.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.tool_audio_volume_percent, percent),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SpeakerPlaybackStatusCaption(playbackState: AudioPlaybackState) {
    val (text, color) = when (playbackState) {
        AudioPlaybackState.Idle ->
            stringResource(R.string.tool_audio_ready_hint) to MaterialTheme.colorScheme.onSurfaceVariant
        is AudioPlaybackState.PlayingChannel ->
            stringResource(
                R.string.tool_audio_playing_channel,
                stringResource(playbackState.channel.fullLabelRes),
            ) to MaterialTheme.colorScheme.primary
        is AudioPlaybackState.PlayingSweep ->
            stringResource(
                R.string.tool_audio_playing_channel,
                stringResource(R.string.tool_audio_freq_hz, playbackState.currentHz),
            ) to MaterialTheme.colorScheme.primary
        is AudioPlaybackState.Unavailable ->
            stringResource(playbackState.messageRes) to MaterialTheme.colorScheme.error
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
    )
}

@Composable
private fun SpeakerChannelPadCard(
    uiState: SpeakerTesterUiState,
    actions: SpeakerTesterActions,
    primaryFocusRequester: FocusRequester,
) {
    val cardPadding = if (uiState.isTvMode) 12.dp else 16.dp
    val activeChannel = (uiState.playbackState as? AudioPlaybackState.PlayingChannel)?.channel
    val isPlaying = uiState.playbackState is AudioPlaybackState.PlayingChannel ||
        uiState.playbackState is AudioPlaybackState.PlayingSweep

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(if (uiState.isTvMode) 8.dp else 12.dp),
        ) {
            if (uiState.surround51Reason != Surround51CapabilityReason.NONE) {
                SpeakerModeToggleRow(
                    selectedMode = uiState.selectedMode,
                    reason = uiState.surround51Reason,
                    onSelectMode = actions.onSelectMode,
                )
            }
            if (uiState.selectedMode == AudioChannelMode.SURROUND_5_1) {
                SpeakerSurround51Grid(
                    activeChannel = activeChannel,
                    isTvMode = uiState.isTvMode,
                    primaryFocusRequester = primaryFocusRequester,
                    onPlayChannel = actions.onPlayChannel,
                )
            } else {
                SpeakerStereoRow(
                    activeChannel = activeChannel,
                    isTvMode = uiState.isTvMode,
                    primaryFocusRequester = primaryFocusRequester,
                    onPlayChannel = actions.onPlayChannel,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = actions.onPlayAutoSweep,
                    modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Text(text = stringResource(R.string.tool_audio_auto_sweep), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = actions.onStop,
                    enabled = isPlaying,
                    modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Text(text = stringResource(R.string.tool_audio_stop), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SpeakerModeToggleRow(
    selectedMode: AudioChannelMode,
    reason: Surround51CapabilityReason,
    onSelectMode: (AudioChannelMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AudioChannelMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val label = stringResource(mode.labelRes)
                if (selected) {
                    FilledTonalButton(
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (selectedMode == AudioChannelMode.SURROUND_5_1) {
            val noteRes = if (reason == Surround51CapabilityReason.SPATIALIZER_HEADSET) {
                R.string.tool_audio_spatial_51_note
            } else {
                R.string.tool_audio_hdmi_51_note
            }
            Text(
                text = stringResource(noteRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpeakerStereoRow(
    activeChannel: AudioTestChannel?,
    isTvMode: Boolean,
    primaryFocusRequester: FocusRequester,
    onPlayChannel: (AudioTestChannel) -> Unit,
) {
    val channels = listOf(AudioTestChannel.LEFT, AudioTestChannel.BOTH, AudioTestChannel.RIGHT)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        channels.forEachIndexed { index, channel ->
            SpeakerChannelTile(
                channel = channel,
                isActive = activeChannel == channel,
                isTvMode = isTvMode,
                onClick = { onPlayChannel(channel) },
                modifier = if (index == 0) {
                    Modifier.weight(1f).focusRequester(primaryFocusRequester)
                } else {
                    Modifier.weight(1f)
                },
            )
        }
    }
}

@Composable
private fun SpeakerSurround51Grid(
    activeChannel: AudioTestChannel?,
    isTvMode: Boolean,
    primaryFocusRequester: FocusRequester,
    onPlayChannel: (AudioTestChannel) -> Unit,
) {
    val frontRow = listOf(AudioTestChannel.FRONT_LEFT, AudioTestChannel.CENTER, AudioTestChannel.FRONT_RIGHT)
    val rearRow = listOf(AudioTestChannel.SURROUND_LEFT, AudioTestChannel.LFE, AudioTestChannel.SURROUND_RIGHT)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            frontRow.forEachIndexed { index, channel ->
                SpeakerChannelTile(
                    channel = channel,
                    isActive = activeChannel == channel,
                    isTvMode = isTvMode,
                    onClick = { onPlayChannel(channel) },
                    modifier = if (index == 0) {
                        Modifier.weight(1f).focusRequester(primaryFocusRequester)
                    } else {
                        Modifier.weight(1f)
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rearRow.forEach { channel ->
                SpeakerChannelTile(
                    channel = channel,
                    isActive = activeChannel == channel,
                    isTvMode = isTvMode,
                    onClick = { onPlayChannel(channel) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpeakerChannelTile(
    channel: AudioTestChannel,
    isActive: Boolean,
    isTvMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        isFocused -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        isActive -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(14.dp),
        border = border,
        modifier = modifier
            .height(if (isTvMode) 68.dp else 90.dp)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(channel.shortLabelRes),
                style = if (isTvMode) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = stringResource(channel.fullLabelRes),
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpeakerFrequencySweepCard(
    playbackState: AudioPlaybackState,
    isTvMode: Boolean,
    onStartSweep: () -> Unit,
    onStop: () -> Unit,
) {
    val sweepState = playbackState as? AudioPlaybackState.PlayingSweep
    val isSweeping = sweepState != null
    val cardPadding = if (isTvMode) 12.dp else 16.dp
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(if (isTvMode) 8.dp else 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tool_audio_freq_sweep_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (sweepState != null) {
                        stringResource(R.string.tool_audio_freq_hz, sweepState.currentHz)
                    } else {
                        stringResource(R.string.tool_audio_freq_sweep_range)
                    },
                    style = ApiCodeTextStyle,
                    color = if (isSweeping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { sweepState?.progress ?: 0f },
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = if (isSweeping) onStop else onStartSweep,
                modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand),
            ) {
                Text(
                    text = stringResource(
                        if (isSweeping) R.string.tool_audio_stop else R.string.tool_audio_freq_sweep_start,
                    ),
                )
            }
        }
    }
}
