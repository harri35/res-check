@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.xr

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.platform.SpatialConfiguration
import androidx.xr.compose.platform.requestFullSpace
import androidx.xr.compose.platform.requestHomeSpace
import androidx.xr.compose.spatial.Orbiter
import androidx.xr.compose.spatial.OrbiterDefaults
import androidx.xr.compose.spatial.OrbiterPosition
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialCurvedRow
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.SpatialSpacer
import androidx.xr.compose.subspace.SubspaceComposable
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.unit.DpVolumeOffset
import androidx.xr.compose.unit.DpVolumeSize
import androidx.xr.runtime.DisplayBlendMode
import androidx.xr.runtime.XrDevice
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.ExportFormat
import com.harrikirik.rescheck.model.LiveXrSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecUiState
import com.harrikirik.rescheck.model.XrSpatialCapability
import com.harrikirik.rescheck.ui.components.DeviceOverviewPane
import com.harrikirik.rescheck.ui.components.KeyboardShortcutHandlers
import com.harrikirik.rescheck.ui.components.OverviewConnectActions
import com.harrikirik.rescheck.ui.components.SpecDetailPane
import com.harrikirik.rescheck.ui.components.SpecListCallbacks
import com.harrikirik.rescheck.ui.components.SpecListPane
import com.harrikirik.rescheck.ui.components.resCheckShortcuts
import com.harrikirik.rescheck.ui.iconForCategory
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import com.harrikirik.rescheck.util.XrSpecCollector
import kotlinx.coroutines.launch

@Immutable
data class XrSpaceControls(
    val isSpatialUiEnabled: Boolean = false,
    val onRequestFullSpace: (() -> Unit)? = null,
    val onRequestHomeSpace: () -> Unit = {},
)

fun isXrSpatialSupported(context: Context): Boolean =
    runCatching { SpatialConfiguration.hasXrSpatialFeature(context) }.getOrDefault(false)

@Composable
fun rememberXrSpaceControls(
    hasXrSpatialFeature: Boolean,
    isSessionReady: Boolean,
): XrSpaceControls {
    if (!hasXrSpatialFeature) return XrSpaceControls()

    val isSpatialUiEnabled = if (isSessionReady) {
        LocalSpatialCapabilities.current.isSpatialUiEnabled
    } else {
        false
    }
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val coroutineScope = rememberCoroutineScope()

    val requestFullSpaceAction: (() -> Unit)? = remember(activity, coroutineScope, isSpatialUiEnabled) {
        if (isSpatialUiEnabled || activity == null) {
            null
        } else {
            {
                coroutineScope.launch { activity.requestFullSpace() }
            }
        }
    }
    val requestHomeSpaceAction: () -> Unit = remember(activity, coroutineScope) {
        {
            if (activity != null) {
                coroutineScope.launch { activity.requestHomeSpace() }
            }
        }
    }

    return XrSpaceControls(
        isSpatialUiEnabled = isSpatialUiEnabled,
        onRequestFullSpace = requestFullSpaceAction,
        onRequestHomeSpace = requestHomeSpaceAction,
    )
}

@Composable
fun XrEnvironmentObserver(onXrSnapshotChanged: (LiveXrSnapshot) -> Unit) {
    val context = LocalContext.current
    val session = LocalSession.current
    val capabilities = LocalSpatialCapabilities.current
    val isSessionActive = session != null
    val isSpatialUi = capabilities.isSpatialUiEnabled
    val isContent3d = capabilities.isContent3dEnabled
    val isAppEnv = capabilities.isAppEnvironmentEnabled
    val isPassthrough = capabilities.isPassthroughControlEnabled
    val isSpatialAudio = capabilities.isSpatialAudioEnabled

    val capabilityList = remember(isSpatialUi, isContent3d, isAppEnv, isPassthrough, isSpatialAudio) {
        buildList {
            if (isSpatialUi) add(XrSpatialCapability.SPATIAL_UI)
            if (isContent3d) add(XrSpatialCapability.CONTENT_3D)
            if (isAppEnv) add(XrSpatialCapability.APP_ENVIRONMENT)
            if (isPassthrough) add(XrSpatialCapability.PASSTHROUGH_CONTROL)
            if (isSpatialAudio) add(XrSpatialCapability.SPATIAL_AUDIO)
        }
    }

    val blendMode = remember(context, isSessionActive) {
        if (!isSessionActive) {
            null
        } else {
            runCatching {
                mapBlendMode(XrDevice.getCurrentDevice(context).getPreferredDisplayBlendMode())
            }.getOrNull()
        }
    }

    val snapshot = remember(isSessionActive, isSpatialUi, capabilityList, blendMode) {
        LiveXrSnapshot(
            isXrSessionActive = isSessionActive,
            isFullSpace = isSpatialUi,
            spatialCapabilities = capabilityList,
            displayBlendMode = blendMode,
        )
    }

    LaunchedEffect(snapshot) {
        onXrSnapshotChanged(snapshot)
    }
}

@Suppress("LongParameterList")
@Composable
fun XrFullSpaceLayout(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    focusConverterToken: Int,
    isOverviewActive: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    shortcutHandlers: KeyboardShortcutHandlers,
    connectActions: OverviewConnectActions,
    onCategorySelected: (SpecCategoryType) -> Unit,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
    onRequestHomeSpace: () -> Unit,
) {
    BackHandler(enabled = selectedSpec != null) {
        onBack()
    }

    Subspace {
        SpatialCurvedRow(curveRadius = XR_CURVE_RADIUS) {
            XrListSpatialPanel(
                uiState = uiState,
                selectedSpecId = selectedSpec?.id,
                isOverviewActive = isOverviewActive,
                isSearchActive = isSearchActive,
                searchFocusTrigger = searchFocusTrigger,
                searchFocusRequester = searchFocusRequester,
                listCallbacks = listCallbacks,
                shortcutHandlers = shortcutHandlers,
                onCategorySelected = onCategorySelected,
            )
            SpatialSpacer(modifier = SubspaceModifier.width(XR_PANEL_SPACING))
            XrDetailSpatialPanel(
                uiState = uiState,
                selectedSpec = selectedSpec,
                focusConverterToken = focusConverterToken,
                isOverviewActive = isOverviewActive,
                listCallbacks = listCallbacks,
                shortcutHandlers = shortcutHandlers,
                connectActions = connectActions,
                onSelectRelated = onSelectRelated,
                onBack = onBack,
                onRequestHomeSpace = onRequestHomeSpace,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
@SubspaceComposable
private fun XrListSpatialPanel(
    uiState: SpecUiState,
    selectedSpecId: String?,
    isOverviewActive: Boolean,
    isSearchActive: Boolean,
    searchFocusTrigger: Int,
    searchFocusRequester: FocusRequester,
    listCallbacks: SpecListCallbacks,
    shortcutHandlers: KeyboardShortcutHandlers,
    onCategorySelected: (SpecCategoryType) -> Unit,
) {
    SpatialPanel(
        modifier = SubspaceModifier
            .width(XR_LIST_PANEL_WIDTH)
            .height(XR_PANEL_HEIGHT)
            .movable()
            .resizable(minimumSize = DpVolumeSize(XR_LIST_MIN_WIDTH, XR_PANEL_MIN_HEIGHT, 0.dp)),
    ) {
        Orbiter(
            position = OrbiterPosition.CenterStart(
                offset = DpVolumeOffset(x = -XR_SIDE_ORBITER_OFFSET, z = OrbiterDefaults.Elevation),
            ),
            shape = SpatialRoundedCornerShape(CornerSize(XR_ORBITER_CORNER_DP)),
        ) {
            XrCategoryRailOrbiter(
                selectedCategory = uiState.selectedCategory,
                onCategorySelected = onCategorySelected,
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize().resCheckShortcuts(shortcutHandlers),
        ) {
            SpecListPane(
                uiState = uiState,
                selectedSpecId = selectedSpecId,
                isOverviewActive = isOverviewActive,
                isSinglePane = false,
                isCompactWidth = false,
                showPersistentSearch = true,
                isSearchActive = isSearchActive,
                searchFocusTrigger = searchFocusTrigger,
                searchFocusRequester = searchFocusRequester,
                callbacks = listCallbacks,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
@SubspaceComposable
private fun XrDetailSpatialPanel(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    focusConverterToken: Int,
    isOverviewActive: Boolean,
    listCallbacks: SpecListCallbacks,
    shortcutHandlers: KeyboardShortcutHandlers,
    connectActions: OverviewConnectActions,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
    onRequestHomeSpace: () -> Unit,
) {
    SpatialPanel(
        modifier = SubspaceModifier
            .width(XR_DETAIL_PANEL_WIDTH)
            .height(XR_PANEL_HEIGHT)
            .movable()
            .resizable(minimumSize = DpVolumeSize(XR_DETAIL_MIN_WIDTH, XR_PANEL_MIN_HEIGHT, 0.dp)),
    ) {
        Orbiter(
            position = OrbiterPosition.TopCenter(
                offset = DpVolumeOffset(y = XR_TOP_ORBITER_OFFSET, z = OrbiterDefaults.Elevation),
            ),
            shape = SpatialRoundedCornerShape(CornerSize(XR_ORBITER_CORNER_DP)),
        ) {
            XrTopControlOrbiter(
                isOverviewActive = isOverviewActive,
                onOpenOverview = listCallbacks.onOpenOverview,
                onRequestHomeSpace = onRequestHomeSpace,
            )
        }
        XrRightPanelBody(
            uiState = uiState,
            selectedSpec = selectedSpec,
            focusConverterToken = focusConverterToken,
            listCallbacks = listCallbacks,
            shortcutHandlers = shortcutHandlers,
            connectActions = connectActions,
            onSelectRelated = onSelectRelated,
            onBack = onBack,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun XrRightPanelBody(
    uiState: SpecUiState,
    selectedSpec: SpecEntry?,
    focusConverterToken: Int,
    listCallbacks: SpecListCallbacks,
    shortcutHandlers: KeyboardShortcutHandlers,
    connectActions: OverviewConnectActions,
    onSelectRelated: (String) -> Unit,
    onBack: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().resCheckShortcuts(shortcutHandlers),
    ) {
        if (selectedSpec != null) {
            val related = remember(selectedSpec, uiState.allEntries) {
                selectedSpec.relatedIds.mapNotNull { relId ->
                    uiState.allEntries.firstOrNull { it.id == relId }
                }
            }
            SpecDetailPane(
                entry = selectedSpec,
                relatedEntries = related,
                snapshot = uiState.environmentSnapshot,
                showBackButton = false,
                onBack = onBack,
                onCopyText = listCallbacks.onCopyText,
                onShareText = listCallbacks.onShareText,
                onSelectRelated = onSelectRelated,
                onOpenVisualTool = listCallbacks.onOpenVisualTool,
                onOpenDisplaySettings = listCallbacks.onOpenDisplaySettings,
                focusConverterToken = focusConverterToken,
            )
        } else {
            DeviceOverviewPane(
                entries = uiState.allEntries,
                snapshot = uiState.environmentSnapshot,
                onCopyAll = listCallbacks.onCopyAll,
                onExportMarkdown = { listCallbacks.onExport(ExportFormat.MARKDOWN) },
                onPrint = listCallbacks.onPrint,
                onOpenNewWindow = listCallbacks.onOpenNewWindow,
                onOpenVisualTool = listCallbacks.onOpenVisualTool,
                onOpenDpPxConverter = listCallbacks.onOpenDpPxConverter,
                connectActions = connectActions,
            )
        }
    }
}

@Composable
private fun XrCategoryRailOrbiter(
    selectedCategory: SpecCategoryType,
    onCategorySelected: (SpecCategoryType) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(XR_ORBITER_CORNER_DP),
        tonalElevation = XR_ORBITER_ELEVATION,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(XR_ORBITER_PADDING),
            verticalArrangement = Arrangement.spacedBy(XR_ORBITER_ITEM_SPACING),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SpecCategoryType.entries.forEach { category ->
                val selected = category == selectedCategory
                val label = stringResource(category.labelRes)
                val containerColor = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    selected = selected,
                    onClick = { onCategorySelected(category) },
                    shape = RoundedCornerShape(XR_ORBITER_BUTTON_CORNER),
                    color = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier
                        .sizeIn(minWidth = XR_RAIL_ITEM_WIDTH, minHeight = XR_TOUCH_TARGET_DP)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = iconForCategory(category),
                            contentDescription = null,
                            modifier = Modifier.size(XR_ICON_SIZE),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun XrTopControlOrbiter(
    isOverviewActive: Boolean,
    onOpenOverview: () -> Unit,
    onRequestHomeSpace: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(XR_ORBITER_CORNER_DP),
        tonalElevation = XR_ORBITER_ELEVATION,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onRequestHomeSpace,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                modifier = Modifier
                    .sizeIn(minHeight = XR_TOUCH_TARGET_DP)
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(
                    imageVector = ResCheckIcons.ViewInAr,
                    contentDescription = null,
                    modifier = Modifier.size(XR_BUTTON_ICON_SIZE),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_enter_home_space))
            }

            XrOverviewOrbiterButton(
                isOverviewActive = isOverviewActive,
                onOpenOverview = onOpenOverview,
            )
        }
    }
}

@Composable
private fun XrOverviewOrbiterButton(
    isOverviewActive: Boolean,
    onOpenOverview: () -> Unit,
) {
    val buttonModifier = Modifier
        .sizeIn(minHeight = XR_TOUCH_TARGET_DP)
        .pointerHoverIcon(PointerIcon.Hand)
    val content: @Composable () -> Unit = {
        Icon(
            imageVector = ResCheckIcons.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(XR_BUTTON_ICON_SIZE),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.detail_overview_title))
    }
    if (isOverviewActive) {
        FilledTonalButton(
            onClick = onOpenOverview,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = buttonModifier,
        ) { content() }
    } else {
        OutlinedButton(
            onClick = onOpenOverview,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = buttonModifier,
        ) { content() }
    }
}

private fun mapBlendMode(mode: DisplayBlendMode): String = when (mode) {
    DisplayBlendMode.ALPHA_BLEND -> XrSpecCollector.BLEND_ALPHA
    DisplayBlendMode.ADDITIVE -> XrSpecCollector.BLEND_ADDITIVE
    DisplayBlendMode.NO_DISPLAY -> XrSpecCollector.BLEND_NONE
    else -> mode.toString()
}

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    return null
}

private val XR_CURVE_RADIUS = 825.dp
private val XR_LIST_PANEL_WIDTH = 460.dp
private val XR_DETAIL_PANEL_WIDTH = 680.dp
private val XR_PANEL_HEIGHT = 760.dp
private val XR_LIST_MIN_WIDTH = 360.dp
private val XR_DETAIL_MIN_WIDTH = 440.dp
private val XR_PANEL_MIN_HEIGHT = 420.dp
private val XR_PANEL_SPACING = 24.dp
private val XR_SIDE_ORBITER_OFFSET = 24.dp
private val XR_TOP_ORBITER_OFFSET = 16.dp
private val XR_ORBITER_CORNER_DP = 32.dp
private val XR_ORBITER_BUTTON_CORNER = 24.dp
private val XR_ORBITER_ELEVATION = 6.dp
private val XR_ORBITER_PADDING = 10.dp
private val XR_ORBITER_ITEM_SPACING = 6.dp
private val XR_TOUCH_TARGET_DP = 56.dp
private val XR_RAIL_ITEM_WIDTH = 76.dp
private val XR_ICON_SIZE = 24.dp
private val XR_BUTTON_ICON_SIZE = 20.dp
