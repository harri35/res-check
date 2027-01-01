package com.harrikirik.rescheck.wear.ui

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harrikirik.rescheck.model.DeviceOverviewHighlights
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.AudioRouteChangeMonitor
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.GpuSpecCollector
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.SpecExportFormatter
import com.harrikirik.rescheck.util.WearSpecCollector
import com.harrikirik.rescheck.wear.WatchReportPayload
import com.harrikirik.rescheck.wear.handoff.PhoneHandoffResult
import com.harrikirik.rescheck.wear.handoff.WearPhoneHandoffClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.Closeable
import com.harrikirik.rescheck.core.R as CoreR

@Immutable
sealed interface WearHandoffUiState {
    data object Idle : WearHandoffUiState
    data object Sending : WearHandoffUiState
    data object OpenedOnPhone : WearHandoffUiState
    data class PhoneAppMissing(val targetNodeId: String?) : WearHandoffUiState
    data object NoPhoneConnected : WearHandoffUiState
    data object Error : WearHandoffUiState
}

@Immutable
data class WearUiState(
    val entries: List<SpecEntry> = emptyList(),
    val snapshot: LiveEnvironmentSnapshot = LiveEnvironmentSnapshot(),
    val highlights: DeviceOverviewHighlights = DeviceOverviewHighlights(
        modelName = "",
        funFact = null,
        highlights = emptyList(),
    ),
    val handoffState: WearHandoffUiState = WearHandoffUiState.Idle,
) {
    fun entriesFor(category: SpecCategoryType): List<SpecEntry> =
        if (category == SpecCategoryType.ALL) entries else entries.filter { it.categoryType == category }

    fun findSpec(specId: String): SpecEntry? = entries.firstOrNull { it.id == specId }

    fun specValue(specId: String): String? = findSpec(specId)?.value
}

class WearSpecViewModel(application: Application) : AndroidViewModel(application) {

    private val handoffClient = WearPhoneHandoffClient(application)
    private val _uiState = MutableStateFlow(WearUiState())
    val uiState: StateFlow<WearUiState> = _uiState.asStateFlow()
    private var gpuProbeJob: Job? = null
    private var audioProbeJob: Job? = null
    private var audioLiveDebounceJob: Job? = null
    private var audioRouteHandle: Closeable? = null

    init {
        updateEnvironmentSnapshot(_uiState.value.snapshot)
        probeGpuAsync(forceRefresh = false)
        probeAudioAsync(forceRefresh = false)
        audioRouteHandle = AudioRouteChangeMonitor.register(getApplication()) {
            scheduleLiveAudioRefresh()
        }
    }

    override fun onCleared() {
        runCatching { audioRouteHandle?.close() }
        audioRouteHandle = null
        super.onCleared()
    }

    fun updateEnvironmentSnapshot(snapshot: LiveEnvironmentSnapshot, context: Context = getApplication()) {
        val entries = WearSpecCollector.filterForWear(InfoUtil.getSpecEntries(context, snapshot))
        val highlights = DeviceHighlightsAnalyzer.analyze(context, entries, snapshot)
        _uiState.update { current ->
            current.copy(
                entries = entries,
                snapshot = snapshot,
                highlights = highlights,
            )
        }
    }

    fun refreshSpecs(context: Context = getApplication()) {
        updateEnvironmentSnapshot(_uiState.value.snapshot, context)
        probeGpuAsync(forceRefresh = true)
        probeAudioAsync(forceRefresh = true)
    }

    fun refreshAudioOnForegroundReturn() {
        scheduleLiveAudioRefresh()
    }

    private fun scheduleLiveAudioRefresh() {
        audioLiveDebounceJob?.cancel()
        audioLiveDebounceJob = viewModelScope.launch {
            delay(AudioRouteChangeMonitor.ROUTE_CHANGE_DEBOUNCE_MS)
            probeAudioAsync(forceRefresh = true)
        }
    }

    private fun probeAudioAsync(forceRefresh: Boolean) {
        val appContext = getApplication<Application>()
        audioProbeJob?.cancel()
        audioProbeJob = viewModelScope.launch {
            val audioSnapshot = withContext(Dispatchers.IO) {
                AudioSpecCollector.probe(appContext, forceRefresh = forceRefresh)
            }
            val audioEntries = runCatching {
                AudioSpecCollector.buildEntries(appContext, audioSnapshot, isWatch = true)
            }.onFailure { Timber.w(it, "WearSpecViewModel -> buildAudioEntries failed") }
                .getOrNull() ?: return@launch
            _uiState.update { current ->
                current.copy(entries = AudioSpecCollector.mergeInto(current.entries, audioEntries))
            }
        }
    }

    private fun probeGpuAsync(forceRefresh: Boolean) {
        val appContext = getApplication<Application>()
        gpuProbeJob?.cancel()
        gpuProbeJob = viewModelScope.launch {
            val gpuSnapshot = withContext(Dispatchers.IO) {
                GpuSpecCollector.probe(forceRefresh = forceRefresh)
            }
            val gpuEntries = runCatching {
                GpuSpecCollector.buildEntries(appContext, gpuSnapshot)
            }.onFailure { Timber.w(it, "WearSpecViewModel -> buildGpuEntries failed") }
                .getOrNull() ?: return@launch
            _uiState.update { current ->
                current.copy(entries = GpuSpecCollector.mergeInto(current.entries, gpuEntries))
            }
        }
    }

    fun sendReportToPhone() {
        val current = _uiState.value
        if (current.handoffState is WearHandoffUiState.Sending || current.entries.isEmpty()) return

        _uiState.update { it.copy(handoffState = WearHandoffUiState.Sending) }
        val context = getApplication<Application>()
        val modelName = current.highlights.modelName.ifBlank { Build.MODEL }
        val payload = WatchReportPayload(
            watchModel = modelName,
            timestampMs = System.currentTimeMillis(),
            plainText = SpecExportFormatter.toPlainText(current.entries),
            markdown = SpecExportFormatter.toMarkdown(
                current.entries,
                context.getString(CoreR.string.print_document_title, modelName),
            ),
            json = SpecExportFormatter.toJson(current.entries),
        )

        viewModelScope.launch {
            val nextState = when (val result = handoffClient.sendReportToPhone(payload)) {
                PhoneHandoffResult.OpenedOnPhone -> WearHandoffUiState.OpenedOnPhone
                is PhoneHandoffResult.PhoneAppMissing -> WearHandoffUiState.PhoneAppMissing(result.targetNodeId)
                PhoneHandoffResult.NoPhoneConnected -> WearHandoffUiState.NoPhoneConnected
                PhoneHandoffResult.Error -> WearHandoffUiState.Error
            }
            _uiState.update { it.copy(handoffState = nextState) }
        }
    }

    fun installPhoneApp(targetNodeId: String?) {
        _uiState.update { it.copy(handoffState = WearHandoffUiState.Sending) }
        viewModelScope.launch {
            val opened = handoffClient.openPlayStoreOnPhone(targetNodeId)
            _uiState.update {
                it.copy(
                    handoffState = if (opened) {
                        WearHandoffUiState.OpenedOnPhone
                    } else {
                        WearHandoffUiState.Error
                    },
                )
            }
        }
    }

    fun dismissHandoffFeedback() {
        _uiState.update { it.copy(handoffState = WearHandoffUiState.Idle) }
    }
}
