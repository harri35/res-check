@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.ui.components

import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.view.View
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput

data class KeyboardShortcutHandlers(
    val onFocusSearch: () -> Unit,
    val onCopySelected: () -> Unit,
    val onCopyAll: () -> Unit,
    val onToggleLayout: () -> Unit,
    val onExport: () -> Unit,
    val onPrint: () -> Unit,
    val onNewWindow: () -> Unit,
    val onRefresh: () -> Unit,
    val onEscape: () -> Unit,
)

fun Modifier.resCheckShortcuts(handlers: KeyboardShortcutHandlers): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) {
        return@onPreviewKeyEvent false
    }
    if (event.key == Key.Escape) {
        handlers.onEscape()
        true
    } else {
        handleCtrlShortcut(event, handlers)
    }
}

private fun handleCtrlShortcut(
    event: KeyEvent,
    handlers: KeyboardShortcutHandlers,
): Boolean {
    if (!event.isCtrlPressed) {
        return false
    }
    val action: (() -> Unit)? = when (event.key) {
        Key.C -> if (event.isShiftPressed) handlers.onCopyAll else handlers.onCopySelected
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

fun Modifier.desktopPointerControls(
    onSecondaryClick: (Offset) -> Unit,
    onModifierPrimaryClick: (ctrlPressed: Boolean, shiftPressed: Boolean) -> Unit,
): Modifier = this.pointerInput(onSecondaryClick, onModifierPrimaryClick) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Press) {
                if (event.buttons.isSecondaryPressed) {
                    val position = event.changes.firstOrNull()?.position ?: Offset.Zero
                    onSecondaryClick(position)
                } else if (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isShiftPressed) {
                    event.changes.forEach { it.consume() }
                    onModifierPrimaryClick(
                        event.keyboardModifiers.isCtrlPressed,
                        event.keyboardModifiers.isShiftPressed,
                    )
                }
            }
        }
    }
}

fun Modifier.specDragSource(label: String, textProvider: () -> String): Modifier =
    this.dragAndDropSource { _ ->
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
    }

@Composable
fun rememberTextDropTarget(onTextDropped: (String) -> Unit): DragAndDropTarget =
    remember(onTextDropped) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val clipData = event.toAndroidDragEvent().clipData ?: return false
                if (clipData.itemCount <= 0) {
                    return false
                }
                val text = clipData.getItemAt(0).text?.toString().orEmpty().trim()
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

@Composable
fun rememberHoverState(interactionSource: MutableInteractionSource): Boolean {
    val isHovered by interactionSource.collectIsHoveredAsState()
    return isHovered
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
