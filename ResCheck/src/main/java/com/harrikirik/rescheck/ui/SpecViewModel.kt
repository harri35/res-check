package com.harrikirik.rescheck.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.LiveXrSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecLayoutMode
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.ThemeMode
import com.harrikirik.rescheck.util.AudioRouteChangeMonitor
import com.harrikirik.rescheck.util.AudioSpecCollector
import com.harrikirik.rescheck.util.CameraSpecCollector
import com.harrikirik.rescheck.util.GpuSpecCollector
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.SpecExportFormatter
import com.harrikirik.rescheck.util.Util
import com.harrikirik.rescheck.util.VideoPlaybackSpecCollector
import com.harrikirik.rescheck.util.WearSpecCollector
import com.harrikirik.rescheck.util.WebViewSpecCollector
import com.harrikirik.rescheck.wear.WatchReportPayload
import com.harrikirik.rescheck.wear.WatchReportUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.Closeable

@Immutable
data class WatchReportUiState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val expectedTimestampMs: Long? = null,
    val payload: WatchReportPayload? = null,
) {
    /**
     * Payload eligible to display right now; hides any older cached report whose timestamp
     * is older than a newly requested watch report (both while loading and after timeout).
     */
    val visiblePayload: WatchReportPayload?
        get() = payload?.takeIf { expectedTimestampMs == null || it.timestampMs >= expectedTimestampMs }
}

class SpecViewModel(application: Application, private val savedStateHandle: SavedStateHandle) : AndroidViewModel(application) {

    private val allEntries = MutableStateFlow<List<SpecEntry>>(emptyList())
    private val selectedCategory = MutableStateFlow(SpecCategoryType.ALL)
    private val searchQuery = MutableStateFlow("")
    private val layoutMode = MutableStateFlow(SpecLayoutMode.LIST)
    private val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    private val selectionState = MutableStateFlow(SelectionState())
    private val environmentSnapshot = MutableStateFlow(LiveEnvironmentSnapshot())
    private val isFullscreen = MutableStateFlow(false)
    private val _watchReportState = MutableStateFlow(WatchReportUiState())
    private var watchReportTimeoutJob: Job? = null
    private var videoProbeJob: Job? = null
    private var audioProbeJob: Job? = null
    private var audioLiveDebounceJob: Job? = null
    private var cameraProbeJob: Job? = null
    private var gpuProbeJob: Job? = null
    private var webViewProbeJob: Job? = null
    private var audioRouteHandle: Closeable? = null

    val watchReportState: StateFlow<WatchReportUiState> = _watchReportState.asStateFlow()

    var isNativeFullscreen: Boolean = false
    var pendingExportContent: String = ""
    var pendingExportFormat: ExportFormat?
        get() = savedStateHandle.get<String>(KEY_PENDING_EXPORT_FORMAT)?.let { name ->
            ExportFormat.entries.firstOrNull { it.name == name }
        }
        set(value) {
            savedStateHandle[KEY_PENDING_EXPORT_FORMAT] = value?.name
        }
    var pendingExportIsWatch: Boolean
        get() = savedStateHandle.get<Boolean>(KEY_PENDING_EXPORT_IS_WATCH) ?: false
        set(value) {
            savedStateHandle[KEY_PENDING_EXPORT_IS_WATCH] = value
        }
    var pendingExportIsQa: Boolean
        get() = savedStateHandle.get<Boolean>(KEY_PENDING_EXPORT_IS_QA) ?: false
        set(value) {
            savedStateHandle[KEY_PENDING_EXPORT_IS_QA] = value
        }

    val uiState: StateFlow<SpecUiState> = combine(
        combine(allEntries, selectedCategory, searchQuery, layoutMode) { entries, category, query, layout ->
            FilterParams(entries, category, query, layout)
        },
        combine(themeMode, selectionState, environmentSnapshot, isFullscreen) { theme, selection, snapshot, fullscreen ->
            ChromeParams(theme, selection, snapshot, fullscreen)
        },
    ) { filter, chrome ->
        val filtered = filterEntries(filter.entries, filter.category, filter.query)
        val validIds = filter.entries.map { it.id }.toSet()
        SpecUiState(
            allEntries = filter.entries,
            filteredEntries = filtered,
            selectedCategory = filter.category,
            searchQuery = filter.query,
            layoutMode = filter.layout,
            themeMode = chrome.theme,
            selectedIds = chrome.selection.selectedIds.intersect(validIds),
            lastAnchorId = chrome.selection.anchorId?.takeIf { it in validIds },
            environmentSnapshot = chrome.snapshot,
            isFullscreen = chrome.fullscreen,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SpecUiState(),
    )

    init {
        allEntries.value = InfoUtil.getSpecEntries(getApplication(), environmentSnapshot.value)
        probeGpuAsync(forceRefresh = false)
        probeWebViewAsync(forceRefresh = false)
        probeVideoPlaybackAsync(forceRefresh = false)
        probeAudioAsync(forceRefresh = false)
        probeCamerasAsync(forceRefresh = false)
        audioRouteHandle = AudioRouteChangeMonitor.register(getApplication()) {
            scheduleLiveAudioRefresh()
        }
    }

    override fun onCleared() {
        runCatching { audioRouteHandle?.close() }
        audioRouteHandle = null
        super.onCleared()
    }

    fun refreshInfo(context: Context = getApplication()) {
        allEntries.value = InfoUtil.getSpecEntries(context, environmentSnapshot.value)
        probeGpuAsync(forceRefresh = true)
        probeWebViewAsync(forceRefresh = true)
        probeVideoPlaybackAsync(forceRefresh = true)
        probeAudioAsync(forceRefresh = true)
        probeCamerasAsync(forceRefresh = true)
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
            }.onFailure { Timber.w(it, "SpecViewModel -> buildGpuEntries failed") }
                .getOrNull() ?: return@launch
            allEntries.update { current ->
                mergeGpuEntries(current, gpuEntries)
            }
        }
    }

    private fun probeWebViewAsync(forceRefresh: Boolean) {
        val appContext = getApplication<Application>()
        if (WearSpecCollector.isWatchDevice(appContext)) return
        webViewProbeJob?.cancel()
        webViewProbeJob = viewModelScope.launch {
            val webViewSnapshot = withContext(Dispatchers.IO) {
                WebViewSpecCollector.probe(appContext, forceRefresh = forceRefresh)
            }
            val webViewEntries = runCatching {
                WebViewSpecCollector.buildEntries(appContext, webViewSnapshot)
            }.onFailure { Timber.w(it, "SpecViewModel -> buildWebViewEntries failed") }
                .getOrNull() ?: return@launch
            allEntries.update { current ->
                mergeWebViewEntries(current, webViewEntries)
            }
        }
    }

    private fun probeVideoPlaybackAsync(forceRefresh: Boolean) {
        val appContext = getApplication<Application>()
        if (WearSpecCollector.isWatchDevice(appContext)) return
        videoProbeJob?.cancel()
        videoProbeJob = viewModelScope.launch {
            val videoSnapshot = withContext(Dispatchers.IO) {
                VideoPlaybackSpecCollector.probe(forceRefresh = forceRefresh)
            }
            allEntries.update { current ->
                val displayHdrTypes = current.firstOrNull { it.id == "display_0_hdr" }?.chipValues.orEmpty()
                val videoEntries = runCatching {
                    VideoPlaybackSpecCollector.buildEntries(
                        context = appContext,
                        snapshot = videoSnapshot,
                        displayHdrTypes = displayHdrTypes,
                    )
                }.onFailure { Timber.w(it, "SpecViewModel -> buildVideoEntries failed") }
                    .getOrNull() ?: return@update current
                mergeVideoEntries(current, videoEntries)
            }
        }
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
        val isWatch = WearSpecCollector.isWatchDevice(appContext)
        audioProbeJob?.cancel()
        audioProbeJob = viewModelScope.launch {
            val audioSnapshot = withContext(Dispatchers.IO) {
                AudioSpecCollector.probe(appContext, forceRefresh = forceRefresh)
            }
            val audioEntries = runCatching {
                AudioSpecCollector.buildEntries(appContext, audioSnapshot, isWatch = isWatch)
            }.onFailure { Timber.w(it, "SpecViewModel -> buildAudioEntries failed") }
                .getOrNull() ?: return@launch
            allEntries.update { current ->
                mergeAudioEntries(current, audioEntries)
            }
        }
    }

    private fun probeCamerasAsync(forceRefresh: Boolean) {
        val appContext = getApplication<Application>()
        if (WearSpecCollector.isWatchDevice(appContext)) return
        cameraProbeJob?.cancel()
        cameraProbeJob = viewModelScope.launch {
            val cameraSnapshot = withContext(Dispatchers.IO) {
                CameraSpecCollector.probe(appContext, forceRefresh = forceRefresh)
            }
            val cameraEntries = runCatching {
                CameraSpecCollector.buildEntries(appContext, cameraSnapshot)
            }.onFailure { Timber.w(it, "SpecViewModel -> buildCameraEntries failed") }
                .getOrNull() ?: return@launch
            allEntries.update { current ->
                mergeCameraEntries(current, cameraEntries)
            }
        }
    }

    fun updateEnvironmentSnapshot(snapshot: LiveEnvironmentSnapshot, context: Context = getApplication()) {
        val merged = snapshot.copy(xrSnapshot = environmentSnapshot.value.xrSnapshot)
        if (environmentSnapshot.value != merged) {
            environmentSnapshot.value = merged
        }
        allEntries.value = InfoUtil.getSpecEntries(context, merged)
    }

    fun updateXrSnapshot(xrSnapshot: LiveXrSnapshot, context: Context = getApplication()) {
        val current = environmentSnapshot.value
        if (current.xrSnapshot == xrSnapshot) return
        val updated = current.copy(xrSnapshot = xrSnapshot)
        environmentSnapshot.value = updated
        allEntries.value = InfoUtil.getSpecEntries(context, updated)
    }

    fun openWatchReportRequest(expectedTimestampMs: Long?) {
        watchReportTimeoutJob?.cancel()
        val next = openWatchReportState(_watchReportState.value, expectedTimestampMs)
        _watchReportState.value = next
        if (next.isLoading) {
            watchReportTimeoutJob = viewModelScope.launch {
                delay(WATCH_REPORT_SYNC_TIMEOUT_MS)
                _watchReportState.update { current ->
                    if (current.isLoading) current.copy(isLoading = false) else current
                }
            }
        }
    }

    fun onWatchReportUpdate(update: WatchReportUpdate) {
        val next = reconcileWatchReportState(_watchReportState.value, update)
        _watchReportState.value = next
        if (!next.isLoading) {
            watchReportTimeoutJob?.cancel()
        }
    }

    fun dismissWatchReport() {
        watchReportTimeoutJob?.cancel()
        _watchReportState.update { current ->
            current.copy(isVisible = false, isLoading = false, expectedTimestampMs = null)
        }
    }

    fun clearPendingExport() {
        pendingExportContent = ""
        pendingExportFormat = null
        pendingExportIsWatch = false
        pendingExportIsQa = false
    }

    fun onCategorySelected(category: SpecCategoryType) {
        selectedCategory.value = category
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun toggleLayoutMode() {
        layoutMode.value = when (layoutMode.value) {
            SpecLayoutMode.LIST -> SpecLayoutMode.GRID
            SpecLayoutMode.GRID -> SpecLayoutMode.LIST
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }

    fun cycleThemeMode() {
        themeMode.value = when (themeMode.value) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
    }

    fun setFullscreen(fullscreen: Boolean) {
        isFullscreen.value = fullscreen
    }

    fun toggleItemSelection(specId: String) {
        selectionState.value = updateToggleSelection(selectionState.value, specId)
    }

    fun selectRangeTo(specId: String) {
        val currentFiltered = uiState.value.filteredEntries
        selectionState.value = updateRangeSelection(selectionState.value, currentFiltered, specId)
    }

    fun clearSelection() {
        selectionState.value = SelectionState()
    }

    fun findSpecById(specId: String?): SpecEntry? {
        if (specId == null) {
            return null
        }
        return uiState.value.allEntries.firstOrNull { it.id == specId }
    }

    fun getExportEntries(): List<SpecEntry> {
        val state = uiState.value
        return if (state.selectedIds.isNotEmpty()) {
            state.allEntries.filter { it.id in state.selectedIds }
        } else if (state.filteredEntries.isNotEmpty()) {
            state.filteredEntries
        } else {
            state.allEntries
        }
    }

    fun getFullInfoString(): String = SpecExportFormatter.toPlainText(uiState.value.allEntries)

    private data class FilterParams(val entries: List<SpecEntry>, val category: SpecCategoryType, val query: String, val layout: SpecLayoutMode)

    private data class ChromeParams(
        val theme: ThemeMode,
        val selection: SelectionState,
        val snapshot: LiveEnvironmentSnapshot,
        val fullscreen: Boolean,
    )

    data class SelectionState(val selectedIds: Set<String> = emptySet(), val anchorId: String? = null)

    companion object {
        private const val KEY_PENDING_EXPORT_FORMAT = "pending_export_format"
        private const val KEY_PENDING_EXPORT_IS_WATCH = "pending_export_is_watch"
        private const val KEY_PENDING_EXPORT_IS_QA = "pending_export_is_qa"
        private const val WATCH_REPORT_SYNC_TIMEOUT_MS = 6_000L
        private const val VIDEO_ENTRY_PREFIX = "video_"
        private const val AUDIO_ENTRY_PREFIX = "audio_"
        private const val CAMERA_ENTRY_PREFIX = "camera_"
        private const val XR_ENTRY_PREFIX = "xr_"
        private const val WEAR_ENTRY_PREFIX = "wear_"

        fun openWatchReportState(
            current: WatchReportUiState,
            expectedTimestampMs: Long?,
        ): WatchReportUiState {
            val currentTs = current.payload?.timestampMs
            val alreadySatisfied = current.payload != null &&
                (expectedTimestampMs == null || (currentTs != null && currentTs >= expectedTimestampMs))
            return current.copy(
                isVisible = true,
                isLoading = !alreadySatisfied,
                expectedTimestampMs = expectedTimestampMs,
            )
        }

        fun reconcileWatchReportState(
            current: WatchReportUiState,
            update: WatchReportUpdate,
        ): WatchReportUiState {
            val incoming = when (update) {
                is WatchReportUpdate.InitialCache -> update.payload
                is WatchReportUpdate.Live -> update.payload
            }
            val mergedPayload = pickNewerReport(current.payload, incoming)
            val expectedTs = current.expectedTimestampMs
            val stillLoading = when {
                !current.isLoading -> false
                expectedTs == null -> update !is WatchReportUpdate.InitialCache && mergedPayload == null
                else -> mergedPayload == null || mergedPayload.timestampMs < expectedTs
            }
            return current.copy(
                payload = mergedPayload,
                isLoading = stillLoading,
            )
        }

        private fun pickNewerReport(
            current: WatchReportPayload?,
            incoming: WatchReportPayload?,
        ): WatchReportPayload? = when {
            incoming == null -> current
            current == null -> incoming
            incoming.timestampMs >= current.timestampMs -> incoming
            else -> current
        }

        fun mergeGpuEntries(
            currentEntries: List<SpecEntry>,
            gpuEntries: List<SpecEntry>,
        ): List<SpecEntry> = GpuSpecCollector.mergeInto(currentEntries, gpuEntries)

        fun mergeWebViewEntries(
            currentEntries: List<SpecEntry>,
            webViewEntries: List<SpecEntry>,
        ): List<SpecEntry> = WebViewSpecCollector.mergeInto(currentEntries, webViewEntries)

        fun mergeVideoEntries(
            currentEntries: List<SpecEntry>,
            videoEntries: List<SpecEntry>,
        ): List<SpecEntry> {
            val withoutVideo = currentEntries.filterNot { it.id.startsWith(VIDEO_ENTRY_PREFIX) }
            if (videoEntries.isEmpty()) return withoutVideo
            val insertIndex = withoutVideo.indexOfFirst {
                it.id.startsWith(AUDIO_ENTRY_PREFIX) ||
                    it.id.startsWith(CAMERA_ENTRY_PREFIX) ||
                    it.id.startsWith(XR_ENTRY_PREFIX) ||
                    it.id.startsWith(WEAR_ENTRY_PREFIX)
            }
            return insertAtIndex(withoutVideo, videoEntries, insertIndex)
        }

        fun mergeAudioEntries(
            currentEntries: List<SpecEntry>,
            audioEntries: List<SpecEntry>,
        ): List<SpecEntry> = AudioSpecCollector.mergeInto(currentEntries, audioEntries)

        fun mergeCameraEntries(
            currentEntries: List<SpecEntry>,
            cameraEntries: List<SpecEntry>,
        ): List<SpecEntry> {
            val withoutCameras = currentEntries.filterNot { it.id.startsWith(CAMERA_ENTRY_PREFIX) }
            if (cameraEntries.isEmpty()) return withoutCameras
            val insertIndex = withoutCameras.indexOfFirst {
                it.id.startsWith(XR_ENTRY_PREFIX) || it.id.startsWith(WEAR_ENTRY_PREFIX)
            }
            return insertAtIndex(withoutCameras, cameraEntries, insertIndex)
        }

        private fun insertAtIndex(
            base: List<SpecEntry>,
            additions: List<SpecEntry>,
            insertIndex: Int,
        ): List<SpecEntry> = if (insertIndex == -1) {
            base + additions
        } else {
            buildList(base.size + additions.size) {
                addAll(base.subList(0, insertIndex))
                addAll(additions)
                addAll(base.subList(insertIndex, base.size))
            }
        }

        fun filterEntries(
            entries: List<SpecEntry>,
            category: SpecCategoryType,
            query: String,
        ): List<SpecEntry> {
            val byCategory = if (category == SpecCategoryType.ALL) {
                entries
            } else {
                entries.filter { it.categoryType == category }
            }
            if (query.isBlank()) {
                return byCategory
            }
            val trimmed = query.trim()
            return byCategory.filter { entry ->
                Util.containsIgnoreCase(trimmed, entry.key) ||
                    Util.containsIgnoreCase(trimmed, entry.value) ||
                    Util.containsIgnoreCase(trimmed, entry.toPrintablePair()) ||
                    Util.containsIgnoreCase(trimmed, entry.sectionTitle) ||
                    Util.containsIgnoreCase(trimmed, entry.description) ||
                    entry.chipValues.any { Util.containsIgnoreCase(trimmed, it) } ||
                    entry.apiReference?.let { Util.containsIgnoreCase(trimmed, it) } == true
            }
        }

        fun updateToggleSelection(current: SelectionState, specId: String): SelectionState {
            val updated = if (specId in current.selectedIds) {
                current.selectedIds - specId
            } else {
                current.selectedIds + specId
            }
            return SelectionState(
                selectedIds = updated,
                anchorId = if (specId in updated) specId else current.anchorId,
            )
        }

        fun updateRangeSelection(
            current: SelectionState,
            visibleEntries: List<SpecEntry>,
            targetId: String,
        ): SelectionState {
            val anchorId = current.anchorId ?: return updateToggleSelection(current, targetId)
            val anchorIndex = visibleEntries.indexOfFirst { it.id == anchorId }
            val targetIndex = visibleEntries.indexOfFirst { it.id == targetId }
            if (anchorIndex == -1 || targetIndex == -1) {
                return updateToggleSelection(current, targetId)
            }
            val range = if (anchorIndex <= targetIndex) {
                anchorIndex..targetIndex
            } else {
                targetIndex..anchorIndex
            }
            val rangeIds = range.map { visibleEntries[it].id }.toSet()
            return SelectionState(
                selectedIds = current.selectedIds + rangeIds,
                anchorId = anchorId,
            )
        }
    }
}
