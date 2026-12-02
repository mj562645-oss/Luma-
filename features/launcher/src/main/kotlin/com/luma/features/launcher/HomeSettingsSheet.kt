package com.luma.features.launcher

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassChoiceGroup
import com.luma.core.glass.GlassChoiceOption
import com.luma.core.glass.GlassDialog
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.preferences.WallpaperMode

/**
 * Home settings. Everything here is a real, supported action:
 *  - Wallpaper: Luma's own Aurora backdrop (blurred behind glass) or the device's live
 *    wallpaper. With the system wallpaper the window is transparent, so the blur has
 *    nothing to sample — the sheet says so instead of pretending.
 *  - Default Home: the system role dialog on Android 10+, the Home settings page before.
 *  - Reset layout: regenerates the first-run layout; asks first.
 */
@Composable
internal fun HomeSettingsSheet(
    visible: Boolean,
    wallpaper: WallpaperMode,
    isDefaultHome: Boolean,
    canRequestHomeRole: Boolean,
    onDismiss: () -> Unit,
    onWallpaperChange: (WallpaperMode) -> Unit,
    onRequestHomeRole: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onResetRequest: () -> Unit,
    onOpenGestures: () -> Unit,
    /** Phase 5.4: open the widget picker; `null` on a host that provides no widgets. */
    onOpenWidgets: (() -> Unit)? = null,
) {
    GlassBottomSheet(visible = visible, onDismissRequest = onDismiss) {
        GlassSectionHeader(title = "Wallpaper", modifier = Modifier.padding(horizontal = LumaSpacing.lg))
        GlassChoiceGroup(
            options = listOf(
                GlassChoiceOption(
                    id = WallpaperMode.LUMA.name,
                    title = "Luma Aurora",
                    subtitle = "Luma's own backdrop. Glass panels blur it for real depth.",
                ),
                GlassChoiceOption(
                    id = WallpaperMode.SYSTEM.name,
                    title = "Device wallpaper",
                    subtitle = "Your live wallpaper shows through. Glass panels flatten — Android apps can't blur what is behind their window.",
                ),
            ),
            selectedId = wallpaper.name,
            onSelect = { option ->
                WallpaperMode.entries.firstOrNull { it.name == option.id }?.let(onWallpaperChange)
            },
            modifier = Modifier.padding(horizontal = LumaSpacing.lg),
        )
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassSectionHeader(title = "Default Home app", modifier = Modifier.padding(horizontal = LumaSpacing.lg))
        Text(
            text = if (isDefaultHome) {
                "Luma is your Home app. The Home button and swipes up open it."
            } else {
                "Luma is not the default Home app yet. Android asks you to confirm in the system dialog."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = LumaSpacing.lg),
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        GlassButton(
            onClick = if (canRequestHomeRole) onRequestHomeRole else onOpenHomeSettings,
            modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
        ) {
            Text(
                text = if (isDefaultHome) "Home settings" else if (canRequestHomeRole) "Set Luma as default Home" else "Open Home settings",
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassSectionHeader(title = "Gestures", modifier = Modifier.padding(horizontal = LumaSpacing.lg))
        Text(
            text = "Swipe up opens the app drawer; swipe down and double-tap do what you bind them to.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = LumaSpacing.lg),
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        GlassButton(
            onClick = onOpenGestures,
            modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
        ) {
            Text(text = "Gesture settings", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassSectionHeader(title = "Layout", modifier = Modifier.padding(horizontal = LumaSpacing.lg))
        if (onOpenWidgets != null) {
            GlassButton(
                onClick = onOpenWidgets,
                modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
            ) {
                Text(text = "Widgets on this page", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(LumaSpacing.sm))
        }
        GlassButton(
            onClick = onResetRequest,
            modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
        ) {
            Text(text = "Reset Home layout", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(LumaSpacing.md))
    }
}

/** Two-step confirmation for the destructive reset. */
@Composable
internal fun ResetDialog(visible: Boolean, appCount: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Reset Home layout?",
        text = "Your pages and dock go back to Luma's first-run layout for the $appCount apps on this device. This can't be undone.",
        confirmButton = {
            GlassButton(onClick = onConfirm) {
                Text(text = "Reset", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            GlassButton(onClick = onDismiss) {
                Text(text = "Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
