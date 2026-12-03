package com.luma.integrations.notifications

import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-wide holder of what Luma's notification listener has seen.
 *
 * The system instantiates the listener service itself, so there is no constructor to
 * inject into; this object is the one explicit seam. It holds the live `StatusBarNotification`s
 * (for their PendingIntents — they never leave this module) and publishes an immutable
 * [NotificationFeedState] for the feature. Every mutation happens on the main thread,
 * which is where the service callbacks arrive.
 */
object NotificationFeed {

    private val _state = MutableStateFlow(NotificationFeedState())
    val state: StateFlow<NotificationFeedState> = _state

    private val live = LinkedHashMap<String, StatusBarNotification>()

    /** Replaces the live set (on connect); clears everything (on disconnect). */
    fun setConnected(connected: Boolean, notifications: List<Pair<StatusBarNotification, LumaNotification>> = emptyList()) {
        live.clear()
        if (connected) {
            notifications.forEach { (sbn, mapped) -> live[mapped.key] = sbn }
            _state.update { it.copy(connected = true, notifications = notifications.map { it.second }) }
        } else {
            _state.update { it.copy(connected = false, notifications = emptyList()) }
        }
    }

    fun posted(sbn: StatusBarNotification, mapped: LumaNotification) {
        live[mapped.key] = sbn
        _state.update { feed ->
            feed.copy(
                notifications = (feed.notifications.filterNot { it.key == mapped.key } + mapped).sortedByDescending { it.postTime },
                history = feed.history.filterNot { it.key == mapped.key },
            )
        }
    }

    fun removed(sbn: StatusBarNotification, mapped: LumaNotification?) {
        live.remove(sbn.key)
        _state.update { feed ->
            feed.copy(
                notifications = feed.notifications.filterNot { it.key == sbn.key },
                // Only user-dismissable notifications are worth remembering; ongoing ones come back.
                history = if (mapped != null && mapped.isClearable) NotificationSnapshotMapper.bounded(feed.history + mapped.copy(fromHistory = true)) else feed.history,
            )
        }
    }

    fun clearHistory() = _state.update { it.copy(history = emptyList()) }

    /** Sends the notification's own content intent; `false` when it has none or the app refused. */
    fun open(key: String): Boolean {
        val intent = live[key]?.notification?.contentIntent ?: return false
        return runCatching { intent.send(); true }.getOrElse { false }
    }

    /** Asks the system to dismiss it, as the shade's swipe would. */
    fun dismiss(key: String): Boolean {
        val sbn = live[key] ?: return false
        if (!sbn.isClearable) return false
        return runCatching { ListenerBridge.service?.cancelNotification(key); true }.getOrDefault(false)
    }

    /** The service registers itself here so the feed can cancel; cleared on destroy. */
    internal object ListenerBridge {
        @Volatile
        var service: LumaNotificationListener? = null
    }
}
