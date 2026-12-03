package com.luma.features.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeKey
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.LocalGlassMaterial
import com.luma.integrations.android.LauncherApp

/**
 * The glass dock: up to [capacity] apps, each a drop target, plus the drawer button.
 * The dock row publishes its bounds to the [DragController] so a drop resolves to a slot.
 */
@Composable
internal fun HomeDock(
    items: List<HomeItem>,
    capacity: Int,
    appsByPackage: Map<String, LauncherApp>,
    dragging: HomeKey?,
    drag: DragController,
    onTap: (String) -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val material = LocalGlassMaterial.current
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LumaSpacing.lg),
        shape = LumaShapes.pill,
    ) {
        Row(
            Modifier.padding(horizontal = LumaSpacing.sm, vertical = LumaSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .onGloballyPositioned { drag.dockZone = it.boundsInRoot() },
            ) {
                repeat(capacity) { index ->
                    Box(Modifier.weight(1f).height(DOCK_HEIGHT), contentAlignment = Alignment.Center) {
                        items.getOrNull(index)?.let { item ->
                            DockItem(item, appsByPackage[item.packageName], dragging == HomeKey.App(item.packageName), drag, onTap)
                        }
                    }
                }
            }
            Box(
                Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(material.contentColor.copy(alpha = 0.18f)),
            )
            Spacer(Modifier.width(LumaSpacing.xs))
            GlassIconButton(
                icon = Icons.Filled.Search,
                contentDescription = "Open app drawer",
                onClick = onOpenDrawer,
            )
        }
    }
}

@Composable
private fun DockItem(
    item: HomeItem,
    app: LauncherApp?,
    dimmed: Boolean,
    drag: DragController,
    onTap: (String) -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .size(52.dp)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = if (dimmed) 0.25f else 1f }
            .clickable(enabled = !dimmed) { onTap(item.packageName) }
            .pointerInput(drag, item.packageName) {
                awaitLongPressDrag(
                    onDragStart = { pressed -> drag.start(HomeKey.App(item.packageName), origin + pressed) },
                    onDrag = { delta -> drag.moveBy(delta) },
                    onEnd = { drag.drop() },
                    onCancel = { drag.cancel() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(app = app, packageName = item.packageName, size = 52.dp)
    }
}

internal val DOCK_HEIGHT = 64.dp
