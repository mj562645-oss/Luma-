package com.luma.features.launcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.luma.core.database.homelayout.HomeKey
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.LocalGlassMaterial
import com.luma.integrations.android.LauncherApp
import kotlin.math.roundToInt

/**
 * The "Remove" drop target, shown only while something is being dragged. It publishes
 * its bounds so the resolver can tell whether the finger is over it (remove wins over
 * every other target, so an accidental drop can never move an item instead).
 */
@Composable
internal fun RemoveTarget(
    label: String,
    hovered: Boolean,
    onPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    GlassSurface(
        modifier = modifier
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) }
            .graphicsLayer { alpha = if (hovered) 1f else 0.85f }
            .padding(LumaSpacing.md),
        shape = CircleShape,
    ) {
        Column(
            Modifier.padding(horizontal = LumaSpacing.lg, vertical = LumaSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                tint = if (hovered) material.accentColor else material.contentColor,
            )
            Text(
                text = if (hovered) "Release to remove $label" else "Remove $label",
                style = MaterialTheme.typography.labelSmall,
                color = material.mutedContentColor,
            )
        }
    }
}

/** The copy of the dragged cell — an app icon or a folder tile — that follows the finger, in root pixels. */
@Composable
internal fun DragGhost(
    key: HomeKey,
    folderMembers: List<String>,
    appsByPackage: Map<String, LauncherApp>,
    pointer: Offset,
    density: Density,
    modifier: Modifier = Modifier,
) {
    val iconPx = with(density) { 56.dp.roundToPx() }
    Column(
        modifier
            .offset { IntOffset(pointer.x.roundToInt() - iconPx / 2, pointer.y.roundToInt() - iconPx / 2) }
            .width(56.dp)
            .graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
                alpha = 0.95f
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (key) {
            is HomeKey.App -> AppIcon(app = appsByPackage[key.packageName], packageName = key.packageName, size = 56.dp)
            is HomeKey.Folder -> FolderGlyph(members = folderMembers, appsByPackage = appsByPackage, size = 56.dp)
        }
    }
}
