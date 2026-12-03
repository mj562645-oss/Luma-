package com.luma.features.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.LocalGlassMaterial
import com.luma.integrations.android.LauncherApp

/** Icon bitmap, or a glass tile with the first letter when the system gave none. */
@Composable
internal fun AppIcon(app: LauncherApp?, packageName: String, size: Dp, modifier: Modifier = Modifier) {
    val material = LocalGlassMaterial.current
    val icon = app?.icon
    if (icon != null) {
        Image(
            bitmap = icon.asImageBitmap(),
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(LumaShapes.medium),
        )
    } else {
        GlassSurface(
            modifier = modifier.size(size),
            shape = LumaShapes.medium,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = (app?.label ?: packageName).take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = material.accentColor,
                )
            }
        }
    }
}

/** Page indicator: one dot per page, the current one larger and fully opaque. */
@Composable
internal fun PageDots(count: Int, current: Int, color: Color) {
    if (count <= 1) return
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { index ->
            val active = index == current
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (active) 8.dp else 6.dp)
                    .graphicsLayer { alpha = if (active) 1f else 0.45f }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
