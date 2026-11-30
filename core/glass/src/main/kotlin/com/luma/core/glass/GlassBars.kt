package com.luma.core.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import com.luma.core.design.LumaMotion

/**
 * Floating glass toolbar: navigation glyph, single-line title, trailing actions.
 *
 * Drawn as one pill-shaped surface rather than three separate controls, so the glass
 * reads as a single physical object hovering above the content.
 */
@Composable
fun GlassToolbar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val material = LocalGlassMaterial.current

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp),
        shape = LumaShapes.pill,
    ) {
        Row(
            Modifier.padding(horizontal = LumaSpacing.sm, vertical = LumaSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumaSpacing.xs),
        ) {
            navigationIcon?.invoke()
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = LumaSpacing.md),
                style = MaterialTheme.typography.titleMedium,
                color = material.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
    }
}

/** One entry in a [GlassNavigationBar]. */
data class GlassNavigationItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
)

/**
 * Bottom navigation rendered as a single floating glass pill.
 *
 * The selected item gets an animated glass "lens" behind its glyph; the label cross
 * fades. Selection is expressed by the caller through [GlassNavigationItem.selected]
 * so the bar stays stateless and testable.
 */
@Composable
fun GlassNavigationBar(
    items: List<GlassNavigationItem>,
    onSelect: (GlassNavigationItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(items.isNotEmpty()) { "GlassNavigationBar needs at least one item" }
    val material = LocalGlassMaterial.current

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp),
        shape = LumaShapes.pill,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                GlassNavigationCell(
                    item = item,
                    accent = material.accentColor,
                    contentColor = material.contentColor,
                    onSelect = onSelect,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GlassNavigationCell(
    item: GlassNavigationItem,
    accent: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onSelect: (GlassNavigationItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lensProgress by animateFloatAsState(
        targetValue = if (item.selected) 1f else 0f,
        animationSpec = tween(durationMillis = LumaMotion.DurationMedium, easing = LumaMotion.Standard),
        label = "lensProgress",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = LumaMotion.DurationShort, easing = LumaMotion.Standard),
        label = "navPressScale",
    )
    val tint = if (item.selected) accent else contentColor.copy(alpha = 0.72f)

    Column(
        modifier
            .height(72.dp)
            .clip(LumaShapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(item) },
            )
            .padding(vertical = LumaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (lensProgress > 0.01f) {
                Spacer(
                    Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = lensProgress
                            scaleY = lensProgress
                            alpha = lensProgress * 0.28f
                        }
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    },
                tint = tint,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
