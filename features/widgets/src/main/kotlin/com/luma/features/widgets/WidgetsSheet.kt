package com.luma.features.widgets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.permissions.PermissionId
import com.luma.features.widgets.model.PAGE_CELLS
import com.luma.features.widgets.model.WidgetGeometry
import com.luma.features.widgets.model.WidgetKind
import com.luma.integrations.appwidget.AppWidgetOffer
import com.luma.integrations.appwidget.HostedWidgetOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete

/**
 * The widget picker for one Home page: what is on the page (remove, widen), Luma's own
 * widgets, and — when the host provides [hostedOffers] — the widgets other apps publish,
 * which Android hosts for real (it asks for permission the first time). A kind that needs
 * a permission says so before it is added; nothing is drawn as if it worked without one.
 */
@Composable
fun WidgetsSheet(
    visible: Boolean,
    page: Int,
    state: WidgetsUiState,
    onAdd: (WidgetKind, Int) -> Unit,
    onRemove: (String) -> Unit,
    onResize: (String) -> Unit,
    onRequestPermission: (PermissionId) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** Other apps' widgets, grouped by app (see `AppWidgetOffers.group`). Empty while loading or when none exist. */
    hostedOffers: List<Pair<String, List<AppWidgetOffer>>> = emptyList(),
    /** True until the host has read the providers, so "none" is not claimed prematurely. */
    hostedLoading: Boolean = false,
    onAddHosted: (AppWidgetOffer) -> Unit = {},
) {
    val onPage = state.onPage(page)
    val used = onPage.sumOf { it.widthCells }
    val roomForHosted = used == 0

    GlassBottomSheet(visible = visible, onDismissRequest = onDismiss, modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = "Widgets", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Page ${page + 1} · $used of $PAGE_CELLS cells used · widgets sit above the app grid",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))

        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = 520.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = LumaSpacing.lg),
        ) {
            item {
                GlassSectionHeader(title = "On this page")
                Spacer(Modifier.height(LumaSpacing.xs))
            }
            if (onPage.isEmpty()) {
                item {
                    Text(
                        text = "No widgets here yet. Add one below; it stays until you remove it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(onPage, key = { it.id }) { configuration ->
                PlacedWidget(configuration, onRemove, onResize, hosted = configuration.kind == HostedWidgetOptions.KIND)
                Spacer(Modifier.height(LumaSpacing.sm))
            }

            item {
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassSectionHeader(title = "Add a widget")
                Spacer(Modifier.height(LumaSpacing.xs))
            }
            items(WidgetKind.entries) { kind ->
                AddableWidget(
                    kind = kind,
                    fits = used + kind.defaultWidthCells <= PAGE_CELLS,
                    onAdd = { onAdd(kind, page) },
                    onRequestPermission = onRequestPermission,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
            }
            item {
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassSectionHeader(title = "From other apps")
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "Widgets other apps publish, hosted by Luma through Android's own widget system. " +
                        "Android asks for your permission the first time; the widget's app draws its content, " +
                        "full width at its minimum height. Remove it from this list or by long-pressing it on the page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hostedLoading) {
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Text(
                        text = "Looking for widgets…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (hostedOffers.isEmpty()) {
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Text(
                        text = "No other app on this device offers a home-screen widget.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!roomForHosted && hostedOffers.isNotEmpty()) {
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Text(
                        text = "Another app's widget needs the whole row — remove what is on this page first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(LumaSpacing.md))
            }
            hostedOffers.forEach { (app, widgets) ->
                item(key = "app:$app") {
                    GlassSectionHeader(title = app)
                    Spacer(Modifier.height(LumaSpacing.xs))
                }
                items(widgets, key = { it.provider }) { offer ->
                    AddableHostedWidget(offer = offer, fits = roomForHosted, onAdd = { onAddHosted(offer) })
                    Spacer(Modifier.height(LumaSpacing.sm))
                }
            }
            item {
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "Luma's widgets above are drawn by Luma from the device's own clock, calendar, battery and " +
                        "media sessions. Other apps' widgets are the real thing, drawn by their own app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.md))
            }
        }
    }
}

@Composable
private fun PlacedWidget(configuration: WidgetConfiguration, onRemove: (String) -> Unit, onResize: (String) -> Unit, hosted: Boolean) {
    val kind = WidgetKind.fromName(configuration.kind)
    val (hostedLabel, hostedApp) = HostedWidgetOptions.names(configuration.options)
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(LumaSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (hosted) listOfNotNull(hostedLabel, hostedApp).joinToString(" · ") else kind?.label ?: configuration.kind,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (hosted) {
                        "Full row · hosted by Android${if (hostedApp == null) "" else " · from $hostedApp"}"
                    } else {
                        "${configuration.widthCells} × ${configuration.heightCells} cells"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!hosted) {
                GlassButton(onClick = { onResize(configuration.id) }) { Text(text = "Widen") }
                Spacer(Modifier.padding(LumaSpacing.xs))
            }
            GlassIconButton(
                icon = Icons.Filled.Delete,
                contentDescription = "Remove ${kind?.label ?: hostedLabel}",
                onClick = { onRemove(configuration.id) },
            )
        }
    }
}

/** One widget another app publishes: what it is, what Android will ask, and the add button. */
@Composable
private fun AddableHostedWidget(offer: AppWidgetOffer, fits: Boolean, onAdd: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(LumaSpacing.md)) {
            Text(text = offer.label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = offer.description ?: "No description from ${offer.appLabel}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassButton(onClick = onAdd, enabled = fits) { Text(text = "Add to page") }
            }
            Text(
                text = buildString {
                    append("Takes the whole row, about ${offer.minHeightDp} dp tall.")
                    if (offer.needsConfiguration) append(" ${offer.appLabel} has its own setup screen first.")
                    if (!fits) append(" No room on this page — remove a widget first.")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddableWidget(
    kind: WidgetKind,
    fits: Boolean,
    onAdd: () -> Unit,
    onRequestPermission: (PermissionId) -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(LumaSpacing.md)) {
            Text(text = kind.label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = kind.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!fits) {
                Text(
                    text = "No room on this page — remove a widget first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(LumaSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassButton(onClick = onAdd, enabled = fits) { Text(text = "Add to page") }
                kind.requiredPermission?.let { permission ->
                    Spacer(Modifier.padding(LumaSpacing.sm))
                    GlassButton(onClick = { onRequestPermission(permission) }) { Text(text = "Grant ${permission.title}") }
                }
            }
            Text(
                text = "Takes ${kind.defaultWidthCells} of $PAGE_CELLS cells; \"Widen\" switches between " +
                    "${WidgetGeometry.WIDTH_CHOICES.joinToString(" and ")}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
