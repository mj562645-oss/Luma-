package com.luma.features.notifications

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassNotification
import com.luma.core.glass.GlassSectionHeader
import com.luma.features.notifications.model.AppGroup
import com.luma.features.notifications.model.NotificationGrouping
import com.luma.integrations.notifications.LumaNotification
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings

/**
 * Luma's notification list. Everything it shows comes from the system shade through
 * Luma's listener; everything it does (open, dismiss) is what the shade does. The
 * footer says what it cannot do — reply inside a notification, or change another app's
 * sound and vibration.
 */
@Composable
fun NotificationsSheet(
    visible: Boolean,
    state: NotificationsUiState,
    onOpen: (String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onShownChange: (String, Boolean) -> Unit,
    onToggleHistory: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    GlassBottomSheet(visible = visible, onDismissRequest = onDismiss, modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = LumaSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = "Notifications", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (state.authorised) {
                        if (state.connected) "${state.groups.sumOf { it.notifications.size }} from the system shade" else "Waiting for the system…"
                    } else {
                        "Needs notification access"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))

        if (!state.authorised) {
            GlassCard(Modifier.padding(horizontal = LumaSpacing.lg)) {
                Text(
                    text = "Android only lets Luma read notifications after you grant notification access in system Settings. " +
                        "Luma shows what the shade shows — app, time, title, text — and nothing leaves the device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassButton(onClick = onOpenNotificationAccess) { Text(text = "Open notification access") }
            }
            Spacer(Modifier.height(LumaSpacing.md))
            return@GlassBottomSheet
        }

        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = LumaSpacing.lg),
        ) {
            if (state.groups.isEmpty()) {
                item { Text(text = "No notifications", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(state.groups, key = { it.packageName }) { group ->
                AppGroupView(group, onOpen, onDismissNotification, onShownChange) { openAppNotificationSettings(context, group.packageName) }
                Spacer(Modifier.height(LumaSpacing.sm))
            }

            if (state.history.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        GlassSectionHeader(title = "History · ${state.history.size}", modifier = Modifier.weight(1f))
                        Text(
                            text = if (state.showHistory) "Hide" else "Show",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(onClick = onToggleHistory).padding(LumaSpacing.xs),
                        )
                        Spacer(Modifier.padding(LumaSpacing.xs))
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable(onClick = onClearHistory).padding(LumaSpacing.xs),
                        )
                    }
                    if (state.showHistory) {
                        state.history.forEach { entry ->
                            GlassNotification(
                                title = entry.appLabel,
                                body = entry.text ?: "",
                                meta = NotificationGrouping.relativeTime(entry.postTime, System.currentTimeMillis()),
                                onDismiss = null,
                            )
                            Spacer(Modifier.height(LumaSpacing.xs))
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "Luma can't reply inside a notification or change another app's sound and vibration — " +
                        "those live in each app's own notification settings, which the eye icon opens.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.md))
            }
        }
    }
}

@Composable
private fun AppGroupView(
    group: AppGroup,
    onOpen: (String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onShownChange: (String, Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassSectionHeader(title = "${group.appLabel} · ${group.notifications.size}", modifier = Modifier.weight(1f))
        if (group.hidden) {
            GlassIconButton(icon = Icons.Filled.NotificationsOff, contentDescription = "Show ${group.appLabel} in Luma", onClick = { onShownChange(group.packageName, true) })
        } else {
            GlassIconButton(icon = Icons.Filled.Notifications, contentDescription = "Hide ${group.appLabel} in Luma", onClick = { onShownChange(group.packageName, false) })
        }
        GlassIconButton(icon = Icons.Filled.Settings, contentDescription = "Notification settings for ${group.appLabel}", onClick = onOpenAppSettings)
    }
    if (!group.hidden) {
        group.notifications.forEach { notification ->
            NotificationRow(notification, onOpen, onDismissNotification)
            Spacer(Modifier.height(LumaSpacing.xs))
        }
    } else {
        Text(
            text = "Hidden in Luma. Android still shows them in the shade.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NotificationRow(notification: LumaNotification, onOpen: (String) -> Unit, onDismiss: (String) -> Unit) {
    // Luma cannot trigger another app's notification actions, so none are offered as buttons;
    // the action titles are kept in the model for a future, honest "opens the app" row.
    GlassNotification(
        title = notification.title ?: notification.appLabel,
        body = notification.text ?: "",
        meta = NotificationGrouping.relativeTime(notification.postTime, System.currentTimeMillis()) +
            if (notification.isOngoing) " · ongoing" else "",
        actions = emptyList(),
        onDismiss = if (notification.isClearable) ({ onDismiss(notification.key) }) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(notification.key) },
    )
}

private fun openAppNotificationSettings(context: android.content.Context, packageName: String) {
    val intent = Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(SystemSettings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
