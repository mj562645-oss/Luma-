package com.luma.core.glass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing

/**
 * Primary interactive glass control.
 *
 * Minimum 48dp touch target, `Role.Button` semantics and glass press feedback instead
 * of a ripple. The surface propagates its minimum constraints to the content row, so
 * giving the button `Modifier.fillMaxWidth()` centres its label — exactly like a
 * Material button — while a wrap-content button stays as small as its label.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = LumaShapes.medium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    GlassSurface(
        modifier = modifier
            .glassPressFeedback(interactionSource = interactionSource, enabled = enabled)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = LumaSpacing.TouchTarget)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Round glass icon button. Always 48dp so it stays a legal touch target even when the
 * glyph itself is 22dp.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    tint: Color = LocalGlassMaterial.current.accentColor,
) {
    val interactionSource = remember { MutableInteractionSource() }

    GlassSurface(
        modifier = modifier
            .size(LumaSpacing.TouchTarget)
            .glassPressFeedback(interactionSource = interactionSource, enabled = enabled)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = CircleShape,
    ) {
        Box(contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = tint,
            )
        }
    }
}

/**
 * A non-interactive glass well behind a single glyph — app icon containers, tile
 * glyphs and list leading visuals.
 */
@Composable
fun GlassIconContainer(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = LumaShapes.small,
    tint: Color = LocalGlassMaterial.current.contentColor,
    contentDescription: String? = null,
) {
    GlassSurface(modifier = modifier.size(containerSize), shape = shape) {
        Box(contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = tint,
            )
        }
    }
}

/**
 * Low-emphasis glass action: accent-coloured label on the surface it sits on, no pill of
 * its own. Used for dialog buttons and notification actions, where a full [GlassButton]
 * per action would shout over the content.
 *
 * Same 48dp minimum touch target and `Role.Button` semantics as every other Luma control.
 */
@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier
            .clip(LumaShapes.small)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .glassPressFeedback(interactionSource = interactionSource, enabled = enabled)
            .defaultMinSize(minHeight = LumaSpacing.TouchTarget)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
