package com.luma.integrations.notifications

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat

/**
 * Luma's notification listener. Exists only once the user has granted Luma notification
 * access in system Settings — Android will not bind it before then, and Luma never asks
 * for that grant on its own initiative: the Notifications screen explains what is read
 * (what the shade shows: app, time, title, text, action titles) and links to the real
 * system screen.
 *
 * It holds nothing and does nothing on its own: every callback maps the change into
 * [NotificationFeed]. No wake lock, no polling.
 */
class LumaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        NotificationFeed.ListenerBridge.service = this
        val active = activeNotifications.orEmpty().mapNotNull { sbn ->
            NotificationSnapshotMapper.map(sbn, packageManager, packageName)?.let { sbn to it }
        }
        NotificationFeed.setConnected(true, active)
    }

    override fun onListenerDisconnected() {
        NotificationFeed.setConnected(false)
        NotificationFeed.ListenerBridge.service = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val mapped = NotificationSnapshotMapper.map(sbn, packageManager, packageName) ?: return
        NotificationFeed.posted(sbn, mapped)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val mapped = NotificationSnapshotMapper.map(sbn, packageManager, packageName)
        NotificationFeed.removed(sbn, mapped)
    }

    override fun onDestroy() {
        NotificationFeed.setConnected(false)
        NotificationFeed.ListenerBridge.service = null
        super.onDestroy()
    }

    companion object {
        /** Whether the user has enabled Luma's listener. */
        fun isAuthorised(context: android.content.Context): Boolean {
            val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
            if (context.packageName in enabled) return true
            val component = ComponentName(context, LumaNotificationListener::class.java)
            return enabled.any { it == component.flattenToString() }
        }
    }
}
