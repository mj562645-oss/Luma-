package com.luma.features.launcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.integrations.android.LauncherApp

/**
 * One home page: a fixed grid of app shortcuts. It is never lazy — a page holds at
 * most 40 cells, and a fixed grid is what makes slot positions stable during drags.
 * Cells follow the stored slot index directly, so an empty slot stays empty.
 */
@Composable
internal fun HomeGridPage(
    items: List<HomeItem>,
    appsByPackage: Map<String, LauncherApp>,
    columns: Int,
    rows: Int,
    cellWidth: Dp,
    labelColor: Color,
    labelShadow: Shadow?,
    drag: DragController,
    onTap: (String) -> Unit,
    onLongPressEmpty: () -> Unit,
    onDoubleTapEmpty: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Empty cells only: a shortcut's own click consumes the down, so these
                // never fire on top of a tap or a long-press drag on an app.
                detectTapGestures(onLongPress = { onLongPressEmpty() }, onDoubleTap = { onDoubleTapEmpty() })
            }
            .padding(horizontal = GRID_HORIZONTAL_PADDING, vertical = LumaSpacing.lg),
    ) {
        val bySlot = remember(items) { items.associateBy { it.slot } }
        if (items.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "This page is empty",
                    style = MaterialTheme.typography.titleMedium,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "Long-press an app in the drawer to pin it here, or drag one onto this page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(LumaSpacing.lg))
                GlassButton(onClick = onOpenDrawer) {
                    Text(text = "Open app drawer", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                repeat(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                        repeat(columns) { column ->
                            val slot = row * columns + column
                            Box(Modifier.weight(1f).height(CELL_HEIGHT), contentAlignment = Alignment.TopCenter) {
                                bySlot[slot]?.let { item ->
                                    HomeShortcut(
                                        item = item,
                                        app = appsByPackage[item.packageName],
                                        cellWidth = cellWidth,
                                        labelColor = labelColor,
                                        labelShadow = labelShadow,
                                        dimmed = drag.current?.packageName == item.packageName,
                                        drag = drag,
                                        onTap = onTap,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** An app icon with its label. Tap opens; long-press and drag rearranges. */
@Composable
private fun HomeShortcut(
    item: HomeItem,
    app: LauncherApp?,
    cellWidth: Dp,
    labelColor: Color,
    labelShadow: Shadow?,
    dimmed: Boolean,
    drag: DragController,
    onTap: (String) -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier
            .width(cellWidth)
            .height(CELL_HEIGHT)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = if (dimmed) 0.25f else 1f }
            .clickable(enabled = !dimmed) { onTap(item.packageName) }
            .pointerInput(drag, item.packageName) {
                awaitLongPressDrag(
                    onDragStart = { pressed -> drag.start(item.packageName, origin + pressed) },
                    onDrag = { delta -> drag.moveBy(delta) },
                    onEnd = { drag.drop() },
                    onCancel = { drag.cancel() },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(app = app, packageName = item.packageName, size = 56.dp)
        Spacer(Modifier.height(LumaSpacing.xs))
        Text(
            text = app?.label ?: item.packageName,
            style = MaterialTheme.typography.labelMedium.copy(shadow = labelShadow),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

internal val GRID_HORIZONTAL_PADDING = 16.dp
internal val GRID_GAP = 8.dp
internal val CELL_HEIGHT = 104.dp
