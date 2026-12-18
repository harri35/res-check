@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.view.View
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput

private const val DEFAULT_DRAG_SHADOW_ARGB = 0xCC2B5B84L
private const val DRAG_CORNER_RADIUS_PX = 24f

@Immutable
data class KeyboardShortcutHandlers(
    val onFocusSearch: () -> Unit,
    val onCopySelected: () -> Boolean,
    val onCopyAll: () -> Unit,
    val onToggleLayout: () -> Unit,
    val onExport: () -> Unit,
    val onPrint: () -> Unit,
    val onNewWindow: () -> Unit,
    val onRefresh: () -> Unit,
    val onEscape: () -> Unit,
)

fun Modifier.resCheckShortcuts(handlers: KeyboardShortcutHandlers): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) {
            return@onPreviewKeyEvent false
        }
        when {
            event.key == Key.Escape -> {
                handlers.onEscape()
                true
            }
            event.key == Key.F5 && event.hasNoModifiers() -> {
                handlers.onRefresh()
                true
            }
            else -> {
                handleCtrlPreviewShortcut(event, handlers)
            }
        }
    }
    .onKeyEvent { event ->
        if (event.isPlainCtrlCopy()) {
            handlers.onCopySelected()
        } else {
            false
        }
    }

private fun KeyEvent.hasNoModifiers(): Boolean = !isCtrlPressed && !isAltPressed && !isMetaPressed

private fun KeyEvent.isCtrlOnly(): Boolean = isCtrlPressed && !isAltPressed && !isMetaPressed

private fun KeyEvent.isPlainCtrlCopy(): Boolean =
    type == KeyEventType.KeyDown && key == Key.C && isCtrlOnly() && !isShiftPressed

private fun handleCtrlPreviewShortcut(
    event: KeyEvent,
    handlers: KeyboardShortcutHandlers,
): Boolean {
    if (!event.isCtrlOnly()) {
        return false
    }
    val action: (() -> Unit)? = when (event.key) {
        Key.C -> if (event.isShiftPressed) handlers.onCopyAll else null
        Key.F -> handlers.onFocusSearch
        Key.G -> handlers.onToggleLayout
        Key.S -> handlers.onExport
        Key.P -> handlers.onPrint
        Key.N -> handlers.onNewWindow
        Key.R -> handlers.onRefresh
        else -> null
    }
    action?.invoke()
    return action != null
}

@Composable
fun Modifier.desktopPointerControls(
    key: Any,
    onSecondaryClick: (Offset) -> Unit,
    onModifierPrimaryClick: (ctrlPressed: Boolean, shiftPressed: Boolean) -> Unit,
): Modifier {
    val currentSecondary by rememberUpdatedState(onSecondaryClick)
    val currentModifierPrimary by rememberUpdatedState(onModifierPrimaryClick)
    return this.pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press) {
                    if (event.buttons.isSecondaryPressed) {
                        val position = event.changes.firstOrNull()?.position ?: Offset.Zero
                        currentSecondary(position)
                    } else if (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isShiftPressed) {
                        event.changes.forEach { it.consume() }
                        currentModifierPrimary(
                            event.keyboardModifiers.isCtrlPressed,
                            event.keyboardModifiers.isShiftPressed,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Uses the explicit drawDragDecoration overload so normal rendering and scrolling never allocate
 * an offscreen CacheDraw GraphicsLayer (which also prevented live theme color updates).
 */
fun Modifier.specDragSource(
    label: String,
    dragTint: Color = Color(DEFAULT_DRAG_SHADOW_ARGB),
    textProvider: () -> String,
): Modifier =
    this.dragAndDropSource(
        drawDragDecoration = {
            drawRoundRect(
                color = dragTint,
                cornerRadius = CornerRadius(DRAG_CORNER_RADIUS_PX, DRAG_CORNER_RADIUS_PX),
            )
        },
        transferData = { _ ->
            val text = textProvider()
            if (text.isBlank()) {
                null
            } else {
                val dragFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    View.DRAG_FLAG_GLOBAL
                } else {
                    0
                }
                DragAndDropTransferData(
                    clipData = ClipData.newPlainText(label, text),
                    flags = dragFlags,
                )
            }
        },
    )

@Composable
fun rememberTextDropTarget(onTextDropped: (String) -> Unit): DragAndDropTarget =
    remember(onTextDropped) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val clipData = event.toAndroidDragEvent().clipData ?: return false
                if (clipData.itemCount <= 0) {
                    return false
                }
                val rawText = clipData.getItemAt(0).text?.toString().orEmpty()
                val text = rawText.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                if (text.isEmpty()) {
                    return false
                }
                onTextDropped(text)
                return true
            }
        }
    }

fun Modifier.plainTextDropTarget(target: DragAndDropTarget): Modifier = this.dragAndDropTarget(
    shouldStartDragAndDrop = { event ->
        event.mimeTypes().contains(ClipDescription.MIMETYPE_TEXT_PLAIN)
    },
    target = target,
)

fun horizontalResizePointerIcon(): PointerIcon =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        PointerIcon(android.view.PointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW)
    } else {
        PointerIcon.Hand
    }

@Immutable
data class CardInteractionFlags(val isHovered: Boolean = false, val isFocused: Boolean = false)

@Composable
fun rememberCardInteractionFlags(interactionSource: InteractionSource): State<CardInteractionFlags> {
    val state = remember(interactionSource) { mutableStateOf(CardInteractionFlags()) }
    LaunchedEffect(interactionSource) {
        var hoverCount = 0
        var focusCount = 0
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is HoverInteraction.Enter -> hoverCount++
                is HoverInteraction.Exit -> hoverCount = (hoverCount - 1).coerceAtLeast(0)
                is FocusInteraction.Focus -> focusCount++
                is FocusInteraction.Unfocus -> focusCount = (focusCount - 1).coerceAtLeast(0)
            }
            val next = CardInteractionFlags(isHovered = hoverCount > 0, isFocused = focusCount > 0)
            if (state.value != next) {
                state.value = next
            }
        }
    }
    return state
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResCheckTooltip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = {
            PlainTooltip {
                Text(text)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        content = content,
    )
}
