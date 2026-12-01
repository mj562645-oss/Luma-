package com.luma.features.launcher

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange

/**
 * Long-press then drag, with the position where the long press started (in the node's
 * local coordinates) so the caller can compute the finger's root position.
 *
 * [onDragStart] receives the press position; [onDrag] receives each movement delta in
 * pixels. Compose's detector already waits for the long-press timeout and shows no
 * platform drag-and-drop UI, which is what a launcher wants: the dragged copy is our own.
 */
internal suspend fun PointerInputScope.awaitLongPressDrag(
    onDragStart: (pressed: Offset) -> Unit,
    onDrag: (delta: Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
) {
    var active = false
    detectDragGesturesAfterLongPress(
        onDragStart = { offset ->
            active = true
            onDragStart(offset)
        },
        onDragEnd = {
            if (active) onEnd()
            active = false
        },
        onDragCancel = {
            if (active) onCancel()
            active = false
        },
    ) { change, dragAmount ->
        if (change.positionChange() != Offset.Zero) onDrag(dragAmount)
        change.consume()
    }
}
