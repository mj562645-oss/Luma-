package com.luma.features.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassWidgetSize
import com.luma.features.widgets.model.PAGE_CELLS
import com.luma.integrations.appwidget.HostedWidgetOptions
import com.luma.features.widgets.model.WidgetContent
import com.luma.features.widgets.model.WidgetGeometry
import com.luma.features.widgets.model.WidgetKind

/**
 * The widgets on one Home page, laid out as a single row of grid cells. Only as many
 * widgets as fit in [PAGE_CELLS] are drawn — the picker never adds more, so the cut-off
 * is a guard against stale data, not a design.
 *
 * A widget another app published (kind [HostedWidgetOptions.KIND]) is drawn by the host
 * through [hosted], which owns the Android view; this module only knows it takes the row.
 *
 * Sizes follow the strip's one-or-two-row geometry: a 1-cell-high widget is SMALL, a
 * 2-cell-high one MEDIUM, so a row is never taller than the home grid's top row.
 */
@Composable
fun WidgetStrip(
    onPage: List<WidgetConfiguration>,
    content: Map<String, WidgetContent>,
    onMediaToggle: () -> Unit,
    onMediaNext: () -> Unit,
    onRequestCalendarAccess: () -> Unit,
    hosted: (@Composable (WidgetConfiguration) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val visible = fitInRow(onPage)
    if (visible.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = LumaSpacing.md, vertical = LumaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
    ) {
        visible.forEach { configuration ->
            val weight = (configuration.widthCells.toFloat() / PAGE_CELLS).coerceIn(0.25f, 1f)
            if (configuration.kind == HostedWidgetOptions.KIND) {
                // Another app's widget: the host draws it; without a host there is nothing to show.
                hosted?.invoke(configuration)
                return@forEach
            }
            WidgetCard(
                configuration = configuration,
                content = content[configuration.id] ?: WidgetContent.Loading,
                onMediaToggle = onMediaToggle,
                onMediaNext = onMediaNext,
                onRequestCalendarAccess = onRequestCalendarAccess,
                modifier = Modifier.weight(weight),
            )
        }
    }
}

/** Widgets in order until the row's cells run out; later ones are simply not drawn. */
internal fun fitInRow(onPage: List<WidgetConfiguration>): List<WidgetConfiguration> {
    var used = 0
    return onPage.takeWhile { configuration ->
        val (width, _) = WidgetGeometry.clamp(configuration.widthCells, configuration.heightCells)
        val fits = used + width <= PAGE_CELLS
        if (fits) used += width
        fits
    }
}

internal fun sizeFor(heightCells: Int): GlassWidgetSize =
    if (heightCells >= 2) GlassWidgetSize.MEDIUM else GlassWidgetSize.SMALL

@Composable
private fun WidgetCard(
    configuration: WidgetConfiguration,
    content: WidgetContent,
    onMediaToggle: () -> Unit,
    onMediaNext: () -> Unit,
    onRequestCalendarAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = sizeFor(configuration.heightCells)
    when (WidgetKind.fromName(configuration.kind)) {
        WidgetKind.CLOCK -> ClockWidget(content as? WidgetContent.Clock, size, modifier)
        WidgetKind.CALENDAR -> CalendarWidget(content as? WidgetContent.Calendar, size, onRequestCalendarAccess, modifier)
        WidgetKind.BATTERY -> BatteryWidget(content as? WidgetContent.Battery, size, modifier)
        WidgetKind.MEDIA -> MediaWidget(content as? WidgetContent.Media, size, onMediaToggle, onMediaNext, modifier)
        null -> Unit // A kind this build does not know (downgrade): draw nothing rather than guess.
    }
}
