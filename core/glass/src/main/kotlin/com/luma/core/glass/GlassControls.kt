package com.luma.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaMotion
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing

/** Small uppercase section label used inside glass panels. */
@Composable
fun GlassSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        modifier = modifier.padding(bottom = LumaSpacing.xs),
        style = MaterialTheme.typography.labelMedium,
        color = LocalGlassMaterial.current.mutedContentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A labelled 0..1 slider on a glass surface — the control used for every App Glass
 * dial (intensity, blur, transparency, refraction).
 *
 * The track and thumb are coloured from the active glass material so the control reads
 * as part of the surface rather than as a stock Material widget dropped on top.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    label: String,
    enabled: Boolean = true,
    steps: Int = 0,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    valueText: (Float) -> String = { "${(it * 100).toInt()}%" },
) {
    val material = LocalGlassMaterial.current

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = material.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = valueText(value),
                style = MaterialTheme.typography.labelMedium,
                color = material.mutedContentColor,
            )
        }

        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = material.accentColor,
                activeTrackColor = material.accentColor.copy(alpha = 0.9f),
                inactiveTrackColor = material.contentColor.copy(alpha = 0.16f),
            ),
        )
    }
}

/**
 * Settings row: title + optional subtitle on the left, a glass-styled switch on the
 * right. The whole row is the touch target, which is what makes it usable one-handed.
 */
@Composable
fun GlassSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val material = LocalGlassMaterial.current

    Row(
        modifier
            .fillMaxWidth()
            .clip(LumaShapes.small)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Switch,
            ) { onCheckedChange(!checked) }
            .padding(vertical = LumaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumaSpacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = material.contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = material.mutedContentColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = material.accentColor,
                checkedTrackColor = material.accentColor.copy(alpha = 0.45f),
                uncheckedThumbColor = material.contentColor.copy(alpha = 0.7f),
                uncheckedTrackColor = material.contentColor.copy(alpha = 0.16f),
            ),
        )
    }
}

/**
 * Search field on glass. Uses [BasicTextField] with a custom decoration box so the
 * field inherits the surface material instead of drawing an Material outline.
 */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    enabled: Boolean = true,
    onSearch: (() -> Unit)? = null,
) {
    val material = LocalGlassMaterial.current

    GlassSurface(modifier = modifier.fillMaxWidth(), shape = LumaShapes.pill) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = material.contentColor),
            cursorBrush = SolidColor(material.accentColor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
            decorationBox = { innerTextField ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .padding(horizontal = LumaSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = material.mutedContentColor,
                    )
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = material.mutedContentColor,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(material.contentColor.copy(alpha = 0.12f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                ) { onQueryChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp),
                                tint = material.contentColor,
                            )
                        }
                    }
                }
            },
        )
    }
}

/**
 * Segmented control for choosing between a small fixed set of options (for example the
 * three rendering profiles). Options that are not available on this device are still
 * rendered, but disabled and labelled — Luma never hides a capability it cannot
 * deliver, it explains it.
 */
@Composable
fun GlassSegmentedControl(
    options: List<GlassSegmentedOption>,
    selectedId: String,
    onSelect: (GlassSegmentedOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(options.isNotEmpty()) { "GlassSegmentedControl needs at least one option" }
    val material = LocalGlassMaterial.current

    GlassSurface(modifier = modifier.fillMaxWidth(), shape = LumaShapes.pill) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(LumaSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option.id == selectedId
                val fill by animateColorAsState(
                    targetValue = if (isSelected) material.accentColor.copy(alpha = 0.30f) else Color.Transparent,
                    animationSpec = tween(LumaMotion.DurationShort),
                    label = "segmentFill",
                )

                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(LumaShapes.pill)
                        .background(fill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = option.enabled,
                            role = Role.Tab,
                        ) { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (option.enabled) {
                            material.contentColor
                        } else {
                            material.mutedContentColor.copy(alpha = 0.55f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** One entry of a [GlassSegmentedControl]. */
data class GlassSegmentedOption(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
    /** Why this option is unavailable; shown by callers in a supporting line. */
    val disabledReason: String? = null,
)
