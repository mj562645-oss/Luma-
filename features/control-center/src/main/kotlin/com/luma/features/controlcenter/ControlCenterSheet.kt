package com.luma.features.controlcenter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassSlider
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.LocalGlassMaterial
import com.luma.features.controlcenter.model.ControlTilePolicy
import com.luma.integrations.android.ControlKind
import com.luma.integrations.media.NowPlaying

/**
 * Luma's Control Center: quick-setting tiles, brightness and media volume.
 *
 * It lives on Luma's own screens and says so. Each tile shows what the device reports and
 * does what Android allows: toggles where Luma may, otherwise it asks for the permission
 * or opens the Settings screen that can. Nothing here pretends the system quick settings
 * were replaced.
 */
@Composable
fun ControlCenterSheet(
    visible: Boolean,
    state: ControlCenterUiState,
    onToggle: (ControlKind) -> Unit,
    onBrightness: (Float) -> Unit,
    onVolume: (Float) -> Unit,
    onExpanded: (Boolean) -> Unit,
    onManaging: (Boolean) -> Unit,
    onTileEnabled: (ControlKind, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    media: NowPlaying? = null,
    onMediaToggle: () -> Unit = {},
    onMediaNext: () -> Unit = {},
    onMediaPrevious: () -> Unit = {},
) {
    GlassBottomSheet(visible = visible, onDismissRequest = onDismiss, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = "Control Center", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (state.managing) "Tap a tile to show or hide it" else "Luma's own screen — the system quick settings are untouched",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(LumaSpacing.sm))
            GlassButton(onClick = { onManaging(!state.managing) }) {
                Text(text = if (state.managing) "Done" else "Edit", style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))

        val tiles = if (state.managing) state.tiles else state.shownTiles
        tiles.chunked(TILE_COLUMNS).forEach { rowTiles ->
            Row(Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg), horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm)) {
                rowTiles.forEach { tile ->
                    ControlTileView(
                        tile = tile,
                        managing = state.managing,
                        modifier = Modifier.weight(1f),
                        onTap = {
                            if (state.managing) onTileEnabled(tile.kind, !tile.enabled) else onToggle(tile.kind)
                        },
                    )
                }
                repeat(TILE_COLUMNS - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(LumaSpacing.sm))
        }

        if (!state.managing && state.visibleTiles.size > ControlTilePolicy.COLLAPSED_COUNT) {
            GlassButton(
                onClick = { onExpanded(!state.expanded) },
                modifier = Modifier.padding(horizontal = LumaSpacing.lg),
            ) {
                Icon(imageVector = ControlIcons.Expand, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(LumaSpacing.xs))
                Text(text = if (state.expanded) "Fewer tiles" else "More tiles", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(LumaSpacing.sm))
        }

        if (media != null) {
            MediaCard(media = media!!, onToggle = onMediaToggle, onNext = onMediaNext, onPrevious = onMediaPrevious)
            Spacer(Modifier.height(LumaSpacing.sm))
        }

        SliderRow(icon = ControlIcons.Brightness, label = "Brightness", value = state.brightness, onValueChange = onBrightness)
        Spacer(Modifier.height(LumaSpacing.xs))
        SliderRow(icon = ControlIcons.Volume, label = "Media volume", value = state.volume, onValueChange = onVolume)
        Spacer(Modifier.height(LumaSpacing.md))
    }
}

private const val TILE_COLUMNS = 4

/** Fixed tile height: 24 dp icon, label, state line, and breathing room. */
private val TILE_HEIGHT = 84.dp

@Composable
private fun ControlTileView(tile: TileUi, managing: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val material = LocalGlassMaterial.current
    val on = tile.state.isOn == true
    val hidden = managing && !tile.enabled
    GlassSurface(
        modifier = modifier
            .height(TILE_HEIGHT)
            .graphicsLayer { alpha = if (hidden) 0.4f else 1f }
            .clickable(onClick = onTap),
        shape = LumaShapes.medium,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = LumaSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = ControlIcons.forKind(tile.kind),
                contentDescription = null,
                tint = if (on) material.accentColor else material.contentColor,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(LumaSpacing.xs))
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelMedium,
                color = material.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    managing -> if (tile.enabled) "Shown" else "Hidden"
                    on -> "On"
                    else -> tile.description
                },
                style = MaterialTheme.typography.labelSmall,
                color = material.mutedContentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** What is playing, with transport buttons — only when a session is visible (needs notification access). */
@Composable
private fun MediaCard(media: NowPlaying, onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    val material = LocalGlassMaterial.current
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = media.title ?: media.packageName,
                    style = MaterialTheme.typography.titleSmall,
                    color = material.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(media.artist, media.album).joinToString(" · ").ifBlank { "Unknown app" },
                    style = MaterialTheme.typography.bodySmall,
                    color = material.mutedContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            androidx.compose.material3.IconButton(onClick = onPrevious) {
                Icon(imageVector = ControlIcons.Previous, contentDescription = "Previous", tint = material.contentColor)
            }
            androidx.compose.material3.IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (media.isPlaying) ControlIcons.Pause else ControlIcons.Play,
                    contentDescription = if (media.isPlaying) "Pause" else "Play",
                    tint = material.accentColor,
                )
            }
            androidx.compose.material3.IconButton(onClick = onNext) {
                Icon(imageVector = ControlIcons.Next, contentDescription = "Next", tint = material.contentColor)
            }
        }
    }
}

@Composable
private fun SliderRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: Float?, onValueChange: (Float) -> Unit) {
    val material = LocalGlassMaterial.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = material.contentColor, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(LumaSpacing.sm))
        GlassSlider(
            value = value ?: 0f,
            onValueChange = onValueChange,
            label = label,
            enabled = value != null,
            modifier = Modifier.weight(1f),
        )
    }
}
