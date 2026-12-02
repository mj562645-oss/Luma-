package com.luma.integrations.notifications

/**
 * One notification as Luma shows it — only what the shade shows: who, when, title, text,
 * the actions it offers (titles only), and whether it is ongoing. No raw `Notification`
 * object crosses into a feature module; the intents stay behind [NotificationFeed].
 */
data class LumaNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    /** System small-icon resource, resolved by the host; `null` when unavailable. */
    val smallIcon: Int?,
    val postTime: Long,
    val title: String?,
    val text: String?,
    val category: String?,
    val isOngoing: Boolean,
    val isClearable: Boolean,
    /** Titles of the notification's own actions (Reply, Mark as read …); informational. */
    val actionTitles: List<String>,
    /** True when the shade's own "history" (Luma's bounded log) is where this came from. */
    val fromHistory: Boolean = false,
)

/** The feed a Luma surface collects: live notifications plus Luma's own short history. */
data class NotificationFeedState(
    /** Whether the system has connected Luma's listener (i.e. notification access is granted and on). */
    val connected: Boolean = false,
    val notifications: List<LumaNotification> = emptyList(),
    /** Removed notifications Luma saw while listening, newest first, bounded. */
    val history: List<LumaNotification> = emptyList(),
)
