package com.luma.core.glass

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing

/**
 * Content heights Luma widgets come in, matching the launcher grid the Phase 5 widget
 * system will lay out. A widget frame is never shorter than its size, so a grid cell
 * does not collapse when a widget's data is still loading.
 */
enum class GlassWidgetSize(val minHeight: Dp) {
    SMALL(minHeight = 88.dp),
    MEDIUM(minHeight = 136.dp),
    LARGE(minHeight = 184.dp),
}

/**
 * The frame every Luma widget is drawn in: a [GlassCard] with an optional title row and
 * a content area of at least [size].minHeight.
 *
 * Widgets are the one place where many glass surfaces share a small screen, so the frame
 * deliberately adds nothing of its own — no extra layers, no elevation tricks. Pass
 * [onClick] to make the whole widget a button (opening the app the widget belongs to is
 * the usual case); the content is a plain [Column] so a widget composes like any card.
 *
 * @param header trailing slot in the title row — a status glyph, a refresh button.
 */
@Composable
fun GlassWidget(
    modifier: Modifier = Modifier,
    title: String? = null,
    size: GlassWidgetSize = GlassWidgetSize.MEDIUM,
    onClick: (() -> Unit)? = null,
    header: (@Composable RowScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(LumaSpacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val material = LocalGlassMaterial.current

    GlassCard(
        modifier = modifier,
        shape = LumaShapes.glass,
        onClick = onClick,
        contentPadding = contentPadding,
    ) {
        if (title != null || header != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = LumaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = material.mutedContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                header?.invoke(this)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = size.minHeight),
            content = content,
        )
    }
}

/**
 * One figure on a widget: a large value over a small label. The building block for
 * weather, step-count, battery and calendar widgets.
 *
 * @param accent draw the value in the material accent instead of the content colour.
 */
@Composable
fun GlassWidgetStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val material = LocalGlassMaterial.current

    Column(modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = if (accent) material.accentColor else material.contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = material.mutedContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
