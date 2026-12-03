package com.luma.core.glass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing

/**
 * A glass container for arbitrary content.
 *
 * The workhorse of the Luma OS design system: panels, list sections, widget bodies and
 * settings groups are all `GlassCard`s. Pass [onClick] to make the whole card a single
 * accessible button (with `Role.Button` semantics and no ripple — glass has its own
 * press feedback).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = LumaShapes.glass,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(LumaSpacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    GlassSurface(
        modifier = modifier
            .glassPressFeedback(interactionSource = interactionSource, enabled = enabled && onClick != null)
            .then(clickModifier),
        shape = shape,
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** A compact glass card used for small, self-contained pieces of information. */
@Composable
fun GlassInfoCard(
    modifier: Modifier = Modifier,
    title: String,
    body: String,
    shape: Shape = RoundedCornerShape(18.dp),
) {
    GlassCard(modifier = modifier, shape = shape, contentPadding = PaddingValues(LumaSpacing.md)) {
        androidx.compose.material3.Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
            color = LocalGlassMaterial.current.contentColor,
        )
        androidx.compose.material3.Text(
            text = body,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = LocalGlassMaterial.current.mutedContentColor,
        )
    }
}
