package com.harrikirik.rescheck.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.AudioChannelMode
import com.harrikirik.rescheck.model.AudioTestChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.io.Closeable
import kotlin.math.roundToInt

@Immutable
sealed interface AudioPlaybackState {
    data object Idle : AudioPlaybackState

    data class PlayingChannel(val channel: AudioTestChannel, val isAutoSweep: Boolean = false) : AudioPlaybackState

    data class PlayingSweep(val currentHz: Int, val progress: Float) : AudioPlaybackState

    data class Unavailable(@param:StringRes val messageRes: Int) : AudioPlaybackState
}

enum class Surround51CapabilityReason {
    NONE,
    SPATIALIZER_HEADSET,
    MULTICHANNEL_OUTPUT,
}

/**
 * Zero-permission, lifecycle-safe [AudioTrack] playback engine for the Speaker & Channel Tester.
 *
 * Handles transient media audio focus, [AudioManager.ACTION_AUDIO_BECOMING_NOISY] automatic stop,
 * strictly serialized single-track playback, and immediate stop/release on screen exit or backgrounding.
 */
class AudioTestPlayer(context: Context, private val scope: CoroutineScope) : Closeable {

    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager? = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private val _state = MutableStateFlow<AudioPlaybackState>(AudioPlaybackState.Idle)
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val trackLock = Any()
    private val stateLock = Any()
    private val playbackMutex = Mutex()
    private var playbackToken: Long = 0L

    @Volatile
    private var activeTrack: AudioTrack? = null
    private var playbackJob: Job? = null

    fun playChannel(channel: AudioTestChannel) {
        launchPlayback { token ->
            updateState(token, AudioPlaybackState.PlayingChannel(channel = channel, isAutoSweep = false))
            val pcm = AudioToneGenerator.generateChannelTonePcm16(channel = channel)
            val played = streamPcm(pcm = pcm, channelCount = channel.totalChannels)
            if (!played && currentCoroutineContext().isActive) {
                updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_playback_unavailable))
            }
        }
    }

    fun playAutoSweep(mode: AudioChannelMode) {
        val sequence = when (mode) {
            AudioChannelMode.STEREO -> AudioTestChannel.STEREO_SWEEP_ORDER
            AudioChannelMode.SURROUND_5_1 -> AudioTestChannel.SURROUND_5_1_SWEEP_ORDER
        }
        launchPlayback { token ->
            for ((index, channel) in sequence.withIndex()) {
                if (!currentCoroutineContext().isActive) break
                updateState(token, AudioPlaybackState.PlayingChannel(channel = channel, isAutoSweep = true))
                val pcm = AudioToneGenerator.generateChannelTonePcm16(channel = channel)
                val played = streamPcm(pcm = pcm, channelCount = channel.totalChannels)
                if (!played) {
                    if (currentCoroutineContext().isActive) {
                        updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_playback_unavailable))
                    }
                    return@launchPlayback
                }
                if (index < sequence.lastIndex && currentCoroutineContext().isActive) {
                    delay(AudioToneGenerator.AUTO_SWEEP_GAP_MS.toLong())
                }
            }
        }
    }

    fun playFrequencySweep(channelCount: Int = STEREO_CHANNELS) {
        launchPlayback { token ->
            val safeChannels = if (channelCount == MONO_CHANNELS) MONO_CHANNELS else STEREO_CHANNELS
            updateState(
                token,
                AudioPlaybackState.PlayingSweep(
                    currentHz = AudioToneGenerator.DEFAULT_SWEEP_START_HZ.roundToInt(),
                    progress = 0f,
                ),
            )
            val pcm = AudioToneGenerator.generateLogSweepPcm16(channelCount = safeChannels)
            val played = streamPcm(
                pcm = pcm,
                channelCount = safeChannels,
                onProgress = { progress ->
                    updateState(
                        token,
                        AudioPlaybackState.PlayingSweep(
                            currentHz = AudioToneGenerator.sweepFrequencyAtProgress(progress),
                            progress = progress,
                        ),
                    )
                },
            )
            if (!played && currentCoroutineContext().isActive) {
                updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_playback_unavailable))
            }
        }
    }

    fun stop() {
        val jobToCancel: Job?
        synchronized(stateLock) {
            playbackToken++
            jobToCancel = playbackJob
            playbackJob = null
            if (_state.value !is AudioPlaybackState.Idle) {
                _state.value = AudioPlaybackState.Idle
            }
        }
        jobToCancel?.cancel()
        interruptActiveTrack()
    }

    override fun close() {
        stop()
    }

    private fun isCurrentToken(token: Long): Boolean = synchronized(stateLock) { playbackToken == token }

    private fun updateState(token: Long, newState: AudioPlaybackState) {
        synchronized(stateLock) {
            if (playbackToken == token) {
                _state.value = newState
            }
        }
    }

    private fun launchPlayback(block: suspend (Long) -> Unit) {
        val token: Long
        val previousJob: Job?
        synchronized(stateLock) {
            playbackToken++
            token = playbackToken
            previousJob = playbackJob
        }
        previousJob?.cancel()
        interruptActiveTrack()
        val job = scope.launch(Dispatchers.Default) {
            playbackMutex.withLock {
                if (!currentCoroutineContext().isActive || !isCurrentToken(token)) return@withLock
                runLockedPlayback(token, block)
            }
        }
        synchronized(stateLock) {
            if (playbackToken == token) {
                playbackJob = job
            } else {
                job.cancel()
            }
        }
    }

    private suspend fun runLockedPlayback(
        token: Long,
        block: suspend (Long) -> Unit,
    ) {
        val focusHandle = acquireAudioFocus(token)
        if (focusHandle == null) {
            updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_focus_denied))
            return
        }
        val noisyHandle = registerBecomingNoisyReceiver(token)
        try {
            block(token)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: IllegalStateException) {
            Timber.w(err, "AudioTestPlayer -> playback failed")
            updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_playback_unavailable))
        } catch (err: IllegalArgumentException) {
            Timber.w(err, "AudioTestPlayer -> invalid audio format")
            updateState(token, AudioPlaybackState.Unavailable(R.string.tool_audio_playback_unavailable))
        } finally {
            runCatching { noisyHandle.invoke() }
            runCatching { focusHandle.invoke() }
            synchronized(stateLock) {
                if (playbackToken == token && _state.value !is AudioPlaybackState.Unavailable) {
                    _state.value = AudioPlaybackState.Idle
                }
            }
        }
    }

    private suspend fun streamPcm(
        pcm: ShortArray,
        channelCount: Int,
        onProgress: ((Float) -> Unit)? = null,
    ): Boolean {
        val track = createAudioTrack(channelCount) ?: return false
        synchronized(trackLock) {
            activeTrack = track
        }
        val chunkSamples = CHUNK_FRAMES * channelCount
        val silenceTail = ShortArray(TRAILING_SILENCE_FRAMES * channelCount)
        val totalToneFrames = pcm.size / channelCount
        return try {
            track.play()
            if (!writeAllSamples(track, pcm, chunkSamples, totalToneFrames, onProgress)) {
                return false
            }
            if (currentCoroutineContext().isActive) {
                writeAllSamples(track, silenceTail, chunkSamples, totalToneFrames, onProgress)
                waitForPlaybackDrain(track = track, targetFrames = totalToneFrames, onProgress = onProgress)
            }
            true
        } finally {
            synchronized(trackLock) {
                if (activeTrack === track) {
                    activeTrack = null
                }
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.stop()
            }
            runCatching { track.release() }
        }
    }

    private suspend fun writeAllSamples(
        track: AudioTrack,
        samples: ShortArray,
        chunkSamples: Int,
        totalToneFrames: Int,
        onProgress: ((Float) -> Unit)?,
    ): Boolean {
        var offset = 0
        while (offset < samples.size && currentCoroutineContext().isActive) {
            val count = minOf(chunkSamples, samples.size - offset)
            val written = track.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
            if (written <= 0) return false
            offset += written
            onProgress?.invoke(playbackProgress(track, totalToneFrames))
        }
        return offset >= samples.size
    }

    private suspend fun waitForPlaybackDrain(
        track: AudioTrack,
        targetFrames: Int,
        onProgress: ((Float) -> Unit)?,
    ) {
        val bufferFrames = runCatching { track.bufferSizeInFrames }.getOrDefault(TRAILING_SILENCE_FRAMES)
        val bufferDurationMs = (bufferFrames.toLong() * MS_PER_SECOND) / AudioToneGenerator.DEFAULT_SAMPLE_RATE_HZ
        val timeoutMs = maxOf(bufferDurationMs * 2L, MIN_DRAIN_TIMEOUT_MS)
        val deadlineNs = System.nanoTime() + timeoutMs * NS_PER_MS
        while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNs) {
            val headFrames = readPlaybackHeadFrames(track) ?: targetFrames.toLong()
            if (targetFrames > 0) {
                onProgress?.invoke((headFrames.toFloat() / targetFrames.toFloat()).coerceIn(0f, 1f))
            }
            if (headFrames >= targetFrames.toLong()) break
            delay(DRAIN_POLL_INTERVAL_MS)
        }
    }

    private fun playbackProgress(track: AudioTrack, totalToneFrames: Int): Float {
        if (totalToneFrames <= 0) return 1f
        val headFrames = readPlaybackHeadFrames(track) ?: 0L
        return (headFrames.toFloat() / totalToneFrames.toFloat()).coerceIn(0f, 1f)
    }

    private fun readPlaybackHeadFrames(track: AudioTrack): Long? = runCatching {
        track.playbackHeadPosition.toLong() and UNSIGNED_INT_MASK
    }.getOrNull()

    private fun createAudioTrack(channelCount: Int): AudioTrack? = runCatching {
        val channelMask = when (channelCount) {
            MONO_CHANNELS -> AudioFormat.CHANNEL_OUT_MONO
            SURROUND_51_CHANNELS -> AudioFormat.CHANNEL_OUT_5POINT1
            else -> AudioFormat.CHANNEL_OUT_STEREO
        }
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(AudioToneGenerator.DEFAULT_SAMPLE_RATE_HZ)
            .setChannelMask(channelMask)
            .build()
        val minBufBytes = AudioTrack.getMinBufferSize(
            AudioToneGenerator.DEFAULT_SAMPLE_RATE_HZ,
            channelMask,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufBytes <= 0) return null
        val chunkBytes = CHUNK_FRAMES * channelCount * BYTES_PER_PCM16_SAMPLE
        val bufferBytes = maxOf(minBufBytes, chunkBytes * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(MEDIA_ATTRIBUTES)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            null
        } else {
            track
        }
    }.onFailure { Timber.w(it, "AudioTestPlayer -> AudioTrack init failed for %d ch", channelCount) }
        .getOrNull()

    private fun interruptActiveTrack() {
        val track = synchronized(trackLock) { activeTrack } ?: return
        runCatching {
            track.pause()
            track.flush()
            track.stop()
        }
    }

    private fun acquireAudioFocus(token: Long): (() -> Unit)? {
        val manager = audioManager ?: return {}
        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            val lostFocus = change == AudioManager.AUDIOFOCUS_LOSS ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
            if (lostFocus && isCurrentToken(token)) {
                stop()
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(MEDIA_ATTRIBUTES)
                .setOnAudioFocusChangeListener(listener)
                .build()
            val granted = runCatching {
                manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }.getOrDefault(false)
            if (granted) {
                { runCatching { manager.abandonAudioFocusRequest(request) } }
            } else {
                null
            }
        } else {
            requestLegacyAudioFocus(manager, listener)
        }
    }

    @Suppress("DEPRECATION")
    private fun requestLegacyAudioFocus(
        manager: AudioManager,
        listener: AudioManager.OnAudioFocusChangeListener,
    ): (() -> Unit)? {
        val granted = runCatching {
            manager.requestAudioFocus(
                listener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)
        return if (granted) {
            { runCatching { manager.abandonAudioFocus(listener) } }
        } else {
            null
        }
    }

    private fun registerBecomingNoisyReceiver(token: Long): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && isCurrentToken(token)) {
                    stop()
                }
            }
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
        return {
            if (registered) {
                runCatching { appContext.unregisterReceiver(receiver) }
            }
        }
    }

    companion object {
        private const val MONO_CHANNELS = 1
        private const val STEREO_CHANNELS = 2
        private const val SURROUND_51_CHANNELS = 6
        private const val BYTES_PER_PCM16_SAMPLE = 2
        private const val CHUNK_FRAMES = 1_920 // 40 ms @ 48 kHz
        private const val TRAILING_SILENCE_FRAMES = 4_800 // 100 ms @ 48 kHz
        private const val DRAIN_POLL_INTERVAL_MS = 20L
        private const val MIN_DRAIN_TIMEOUT_MS = 1_500L
        private const val MS_PER_SECOND = 1_000L
        private const val NS_PER_MS = 1_000_000L
        private const val UNSIGNED_INT_MASK = 0xFFFF_FFFFL
        private const val MAX_PERCENT = 100

        private val MEDIA_ATTRIBUTES: AudioAttributes by lazy {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        }

        fun readMediaVolumePercent(context: Context): Int? = runCatching {
            val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max <= 0) return null
            val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
            ((current.toFloat() / max.toFloat()) * MAX_PERCENT).roundToInt().coerceIn(0, MAX_PERCENT)
        }.getOrNull()

        fun readActiveOutputDeviceIds(context: Context): Set<Int> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return emptySet()
            return runCatching {
                val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptySet()
                manager.getAudioDevicesForAttributes(MEDIA_ATTRIBUTES).map { it.id }.toSet()
            }.getOrDefault(emptySet())
        }

        fun resolve51CapabilityReason(snapshot: AudioSpecCollector.AudioSnapshot?): Surround51CapabilityReason {
            if (snapshot == null) return Surround51CapabilityReason.NONE
            val pcmChannels = if (snapshot.isActiveRoutingKnown) {
                AudioSpecCollector.resolveActivePcmChannelInfo(snapshot).maxChannels ?: 0
            } else {
                maxOf(
                    snapshot.connectedOutputs.flatMap { it.pcmChannelCounts }.maxOrNull() ?: 0,
                    snapshot.directPcmMaxChannels ?: 0,
                )
            }
            return when {
                pcmChannels >= SURROUND_51_CHANNELS -> Surround51CapabilityReason.MULTICHANNEL_OUTPUT
                isSpatial51Ready(snapshot.spatializer) -> Surround51CapabilityReason.SPATIALIZER_HEADSET
                else -> Surround51CapabilityReason.NONE
            }
        }

        private fun isSpatial51Ready(spatial: AudioSpecCollector.RawSpatializerInfo?): Boolean {
            if (spatial == null || !spatial.isSupported) return false
            return spatial.isAvailable && spatial.isEnabled && spatial.canSpatialize51
        }

        fun hasExternalStereoRoute(snapshot: AudioSpecCollector.AudioSnapshot?): Boolean {
            if (snapshot == null) return false
            val activeRoutes = snapshot.connectedOutputs.filter { it.isActive }
            val routes = activeRoutes.ifEmpty { snapshot.connectedOutputs }
            return routes.any { route ->
                if (!route.routeType.isExternalOrHdmi) return@any false
                val maxChannels = route.pcmChannelCounts.maxOrNull() ?: route.channelCounts.maxOrNull()
                maxChannels == null || maxChannels >= STEREO_CHANNELS
            }
        }
    }
}
