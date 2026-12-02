package com.luma.features.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.database.homelayout.HomeFolder
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassDialog
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassSearchBar
import com.luma.core.glass.GlassTextButton
import com.luma.integrations.android.LauncherApp

/**
 * An open folder: its apps on a glass sheet. Tap opens; long-press takes the app out
 * (onto the folder's page) with a haptic tick. The name is editable; "Unpack" puts every
 * app back on the page in place of the folder; "Remove" takes the folder off Home after a
 * confirmation — the apps stay installed and in the drawer either way.
 *
 * [folder] is read live from the layout, so the grid updates the moment a member leaves.
 * It is `null` once the folder is gone; the last one seen is kept for the closing animation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeFolderSheet(
    visible: Boolean,
    folder: HomeFolder?,
    appsByPackage: Map<String, LauncherApp>,
    onDismiss: () -> Unit,
    onLaunch: (String) -> Unit,
    onRename: (String?) -> Unit,
    onRemoveMember: (String) -> Unit,
    onUnpack: () -> Unit,
    onRemoveFolder: () -> Unit,
    /** Shown in place of the hint while set — the sheet is its own window, so a notification would be hidden behind it. */
    feedback: String? = null,
) {
    val material = LocalGlassMaterial.current
    val haptics = LocalHapticFeedback.current

    val lastFolder = remember { mutableStateOf(folder) }
    if (folder != null) lastFolder.value = folder
    val shown = folder ?: lastFolder.value

    var name by remember(shown?.id) { mutableStateOf(shown?.label ?: "") }
    var confirmRemove by remember { mutableStateOf(false) }

    GlassBottomSheet(visible = visible, onDismissRequest = onDismiss) {
        if (shown != null) {
            Text(
                text = shown.label ?: FOLDER_DEFAULT_LABEL,
                style = MaterialTheme.typography.titleMedium,
                color = material.contentColor,
                modifier = Modifier.padding(horizontal = LumaSpacing.lg),
            )
            Text(
                text = if (shown.members.size == 1) "1 app" else "${shown.members.size} apps",
                style = MaterialTheme.typography.labelMedium,
                color = material.mutedContentColor,
                modifier = Modifier.padding(horizontal = LumaSpacing.lg),
            )
            Spacer(Modifier.height(LumaSpacing.sm))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
            ) {
                GlassSearchBar(
                    query = name,
                    onQueryChange = { name = it },
                    placeholder = "Folder name",
                    modifier = Modifier.weight(1f),
                    onSearch = { onRename(name.ifBlank { null }) },
                )
                GlassTextButton(
                    onClick = { onRename(name.ifBlank { null }) },
                    enabled = name.trim().ifBlank { null } != shown.label,
                ) {
                    Text(text = "Rename", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(LumaSpacing.sm))

            LazyVerticalGrid(
                columns = GridCells.Fixed(FOLDER_COLUMNS),
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = FOLDER_GRID_MAX_HEIGHT),
                contentPadding = PaddingValues(horizontal = LumaSpacing.lg, vertical = LumaSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
            ) {
                items(shown.members, key = { it }) { packageName ->
                    FolderApp(
                        app = appsByPackage[packageName],
                        packageName = packageName,
                        onOpen = { onLaunch(packageName) },
                        onRemove = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRemoveMember(packageName)
                        },
                    )
                }
            }
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = feedback ?: "Tap an app to open it. Long-press to take it out of the folder.",
                style = MaterialTheme.typography.labelMedium,
                color = if (feedback != null) material.accentColor else material.mutedContentColor,
                modifier = Modifier.padding(horizontal = LumaSpacing.lg),
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            GlassButton(
                onClick = onUnpack,
                modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
            ) {
                Text(text = "Unpack folder", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(LumaSpacing.xs))
            GlassTextButton(
                onClick = { confirmRemove = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg),
            ) {
                Text(text = "Remove folder from Home", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(LumaSpacing.md))
        }
    }

    RemoveFolderDialog(
        visible = confirmRemove,
        appCount = shown?.members?.size ?: 0,
        onDismiss = { confirmRemove = false },
        onConfirm = {
            confirmRemove = false
            onRemoveFolder()
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderApp(app: LauncherApp?, packageName: String, onOpen: () -> Unit, onRemove: () -> Unit) {
    Column(
        Modifier
            .clip(LumaShapes.medium)
            .combinedClickable(onClick = onOpen, onLongClick = onRemove)
            .padding(vertical = LumaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(app = app, packageName = packageName, size = 56.dp)
        Spacer(Modifier.height(LumaSpacing.xs))
        Text(
            text = app?.label ?: packageName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** Removing a folder takes it (and its apps) off Home; nothing is uninstalled. Said plainly, confirmed explicitly. */
@Composable
private fun RemoveFolderDialog(visible: Boolean, appCount: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Remove this folder from Home?",
        text = "The folder and the $appCount app${if (appCount == 1) "" else "s"} in it leave your Home screen. " +
            "Nothing is uninstalled — every app stays in the drawer. Unpack instead to keep the apps on the page.",
        confirmButton = {
            GlassButton(onClick = onConfirm) {
                Text(text = "Remove", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            GlassButton(onClick = onDismiss) {
                Text(text = "Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

private const val FOLDER_COLUMNS = 4
private val FOLDER_GRID_MAX_HEIGHT = 320.dp
