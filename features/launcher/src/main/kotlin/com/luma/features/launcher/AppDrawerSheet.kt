package com.luma.features.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassSearchBar
import com.luma.integrations.android.LauncherApp
import com.luma.features.launcher.model.LauncherSearch

/**
 * The app drawer: search plus every installed launchable app, A–Z. Tap opens; long-press
 * pins the app to the current home page (with a haptic tick so the pin is felt).
 *
 * The drawer is its own window, so feedback for a pin is shown here ([feedback], in place
 * of the hint) rather than in a notification that would be hidden behind the sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppDrawerSheet(
    visible: Boolean,
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpen: (LauncherApp) -> Unit,
    onPin: (LauncherApp) -> Unit,
    onOpenSettings: () -> Unit,
    feedback: String? = null,
) {
    val haptics = LocalHapticFeedback.current
    val filtered = remember(apps, query) { LauncherSearch.filter(apps, query) }
    GlassBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
    ) {
        GlassSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = "Search apps",
            modifier = Modifier.padding(horizontal = LumaSpacing.lg),
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        if (filtered.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().height(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No apps match \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 88.dp),
                // Bounded by the space left under the search bar, capped so a tall list
                // still leaves the handle and the hint reachable; the grid scrolls itself.
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = DRAWER_GRID_MAX_HEIGHT),
                contentPadding = PaddingValues(horizontal = LumaSpacing.lg, vertical = LumaSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    DrawerApp(
                        app = app,
                        onOpen = { onOpen(app) },
                        onPin = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPin(app)
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(LumaSpacing.sm))
        Text(
            text = feedback ?: "Long-press an app to pin it to Home",
            style = MaterialTheme.typography.labelMedium,
            color = if (feedback != null) {
                LocalGlassMaterial.current.accentColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = LumaSpacing.lg),
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        GlassButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
        ) {
            Text(text = "Home settings", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(LumaSpacing.md))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerApp(app: LauncherApp, onOpen: () -> Unit, onPin: () -> Unit) {
    Column(
        Modifier
            .clip(LumaShapes.medium)
            .combinedClickable(onClick = onOpen, onLongClick = onPin)
            .padding(vertical = LumaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(app = app, packageName = app.packageName, size = 56.dp)
        Spacer(Modifier.height(LumaSpacing.xs))
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private val DRAWER_GRID_MAX_HEIGHT = 420.dp
