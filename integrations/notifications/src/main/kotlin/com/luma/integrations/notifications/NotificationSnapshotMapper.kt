package com.luma.integrations.notifications

import android.app.Notification
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.StatusBarNotification

/**
 * `StatusBarNotification` → [LumaNotification]. Everything the UI needs, nothing it
 * should not have: content comes from the extras the shade itself renders, never from
 * the remote views, and the PendingIntent stays in the feed.
 */
object NotificationSnapshotMapper {

    const val MAX_HISTORY: Int = 50

    fun map(sbn: StatusBarNotification, packageManager: PackageManager, ownPackage: String): LumaNotification? {
        if (sbn.packageName == ownPackage) return null
        val notification = sbn.notification ?: return null
        // A group summary carries no content of its own; Luma groups by app instead.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
        val label = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName)
        val actions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            notification.actions?.mapNotNull { it.title?.toString() } ?: emptyList()
        } else {
            emptyList()
        }
        return LumaNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = label,
            smallIcon = notification.smallIcon?.let { icon -> runCatching { icon.resourceId }.getOrNull() },
            postTime = sbn.postTime,
            title = title,
            text = text ?: title ?: label,
            category = notification.category,
            isOngoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
            isClearable = notification.flags and Notification.FLAG_NO_CLEAR == 0,
            actionTitles = actions,
        )
    }

    /** Keeps the newest [MAX_HISTORY] entries; newest first. */
    fun bounded(history: List<LumaNotification>): List<LumaNotification> =
        history.sortedByDescending { it.postTime }.distinctBy { it.key }.take(MAX_HISTORY)

}
