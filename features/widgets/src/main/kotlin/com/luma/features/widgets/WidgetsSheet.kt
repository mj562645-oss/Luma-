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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete

/**
 * The widget picker for one Home page: what is on the page (remove, widen) and what can
 * be added. A kind that needs a permission says so before it is added; nothing is drawn
 * as if it worked without one.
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
) {
    val onPage = state.onPage(page)
    val used = onPage.sumOf { it.widthCells }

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
                PlacedWidget(configuration, onRemove, onResize)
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
                Spacer(Modifier.height(LumaSpacing.xs))
                Text(
                    text = "Luma's widgets are drawn by Luma from the device's own clock, calendar, battery and " +
                        "media sessions. Hosting other apps' widgets is not available in this build.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.md))
            }
        }
    }
}

@Composable
private fun PlacedWidget(configuration: WidgetConfiguration, onRemove: (String) -> Unit, onResize: (String) -> Unit) {
    val kind = WidgetKind.fromName(configuration.kind)
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(LumaSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = kind?.label ?: configuration.kind, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${configuration.widthCells} × ${configuration.heightCells} cells",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassButton(onClick = { onResize(configuration.id) }) { Text(text = "Widen") }
            Spacer(Modifier.padding(LumaSpacing.xs))
            GlassIconButton(
                icon = Icons.Filled.Delete,
                contentDescription = "Remove ${kind?.label ?: "widget"}",
                onClick = { onRemove(configuration.id) },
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
