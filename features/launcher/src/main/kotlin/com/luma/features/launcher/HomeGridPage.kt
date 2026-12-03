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
import androidx.compose.foundation.layout.size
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
import com.luma.core.database.homelayout.HomeCell
import com.luma.core.database.homelayout.HomeFolder
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeKey
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassSurface
import com.luma.integrations.android.LauncherApp

/**
 * One home page: a fixed grid of cells — app shortcuts and folders. It is never lazy — a
 * page holds at most 40 cells, and a fixed grid is what makes slot positions stable during
 * drags. Cells follow the stored slot index directly, so an empty slot stays empty.
 */
@Composable
internal fun HomeGridPage(
    cells: List<HomeCell>,
    appsByPackage: Map<String, LauncherApp>,
    columns: Int,
    rows: Int,
    cellWidth: Dp,
    labelColor: Color,
    labelShadow: Shadow?,
    drag: DragController,
    onTap: (String) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    onLongPressEmpty: () -> Unit,
    onDoubleTapEmpty: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Empty cells only: a cell's own click consumes the down, so these never
                // fire on top of a tap or a long-press drag on an app or a folder.
                detectTapGestures(onLongPress = { onLongPressEmpty() }, onDoubleTap = { onDoubleTapEmpty() })
            }
            .padding(horizontal = GRID_HORIZONTAL_PADDING, vertical = LumaSpacing.lg),
    ) {
        val bySlot = remember(cells) { cells.associateBy { it.slot } }
        if (cells.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "This page is empty",
                    style = MaterialTheme.typography.titleMedium,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "Long-press an app in the drawer to pin it here, or drag one onto this page. Drop an app onto another to make a folder.",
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
                                when (val cell = bySlot[slot]) {
                                    is HomeCell.App -> HomeShortcut(
                                        item = cell.item,
                                        app = appsByPackage[cell.item.packageName],
                                        cellWidth = cellWidth,
                                        labelColor = labelColor,
                                        labelShadow = labelShadow,
                                        dimmed = drag.current?.key == cell.key,
                                        drag = drag,
                                        onTap = onTap,
                                    )

                                    is HomeCell.Folder -> HomeFolderCell(
                                        folder = cell.folder,
                                        appsByPackage = appsByPackage,
                                        cellWidth = cellWidth,
                                        labelColor = labelColor,
                                        labelShadow = labelShadow,
                                        dimmed = drag.current?.key == cell.key,
                                        drag = drag,
                                        onOpenFolder = onOpenFolder,
                                    )

                                    null -> Unit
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
    val key = HomeKey.App(item.packageName)
    Column(
        Modifier
            .width(cellWidth)
            .height(CELL_HEIGHT)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = if (dimmed) 0.25f else 1f }
            .clickable(enabled = !dimmed) { onTap(item.packageName) }
            .pointerInput(drag, key) {
                awaitLongPressDrag(
                    onDragStart = { pressed -> drag.start(key, origin + pressed) },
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

/** A folder on the page: a glass tile showing up to four of its apps, then its name. Tap opens the folder; long-press and drag moves it. */
@Composable
private fun HomeFolderCell(
    folder: HomeFolder,
    appsByPackage: Map<String, LauncherApp>,
    cellWidth: Dp,
    labelColor: Color,
    labelShadow: Shadow?,
    dimmed: Boolean,
    drag: DragController,
    onOpenFolder: (HomeFolder) -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val key = HomeKey.Folder(folder.id)
    Column(
        Modifier
            .width(cellWidth)
            .height(CELL_HEIGHT)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = if (dimmed) 0.25f else 1f }
            .clickable(enabled = !dimmed) { onOpenFolder(folder) }
            .pointerInput(drag, key) {
                awaitLongPressDrag(
                    onDragStart = { pressed -> drag.start(key, origin + pressed) },
                    onDrag = { delta -> drag.moveBy(delta) },
                    onEnd = { drag.drop() },
                    onCancel = { drag.cancel() },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FolderGlyph(members = folder.members, appsByPackage = appsByPackage, size = 56.dp)
        Spacer(Modifier.height(LumaSpacing.xs))
        Text(
            text = folder.label ?: FOLDER_DEFAULT_LABEL,
            style = MaterialTheme.typography.labelMedium.copy(shadow = labelShadow),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** What an unnamed folder is called. */
internal const val FOLDER_DEFAULT_LABEL = "Folder"

/** Apps shown in a folder's tile: a 2 × 2 preview of the first four. */
private const val FOLDER_PREVIEW_COUNT = 4

/** The folder tile: a glass square with a 2 × 2 preview of the first four apps. */
@Composable
internal fun FolderGlyph(
    members: List<String>,
    appsByPackage: Map<String, LauncherApp>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shown = members.take(FOLDER_PREVIEW_COUNT)
    val mini = size * 0.42f
    val gap = size * 0.05f
    GlassSurface(modifier = modifier.size(size), shape = LumaShapes.medium) {
        Box(contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
                repeat(2) { row ->
                    val slice = shown.drop(row * 2).take(2)
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                        slice.forEach { packageName ->
                            AppIcon(app = appsByPackage[packageName], packageName = packageName, size = mini)
                        }
                    }
                }
            }
        }
    }
}

internal val GRID_HORIZONTAL_PADDING = 16.dp
internal val GRID_GAP = 8.dp
internal val CELL_HEIGHT = 104.dp
