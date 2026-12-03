package com.luma.features.notifications.model

import com.luma.integrations.notifications.LumaNotification
import java.util.concurrent.TimeUnit

/** One app's notifications, newest first, with whether the user hides them in Luma. */
data class AppGroup(
    val packageName: String,
    val appLabel: String,
    val notifications: List<LumaNotification>,
    val hidden: Boolean,
)

/** Pure grouping and formatting for the notification list. */
object NotificationGrouping {

    /** Groups by app, newest app first; apps the user hid are kept (flagged) so the header can unhide them. */
    fun group(
        notifications: List<LumaNotification>,
        hiddenPackages: Set<String>,
    ): List<AppGroup> = notifications
        .groupBy { it.packageName }
        .map { (packageName, items) ->
            val sorted = items.sortedByDescending { it.postTime }
            AppGroup(
                packageName = packageName,
                appLabel = sorted.first().appLabel,
                notifications = sorted,
                hidden = packageName in hiddenPackages,
            )
        }
        .sortedByDescending { it.notifications.first().postTime }

    /** "now", "5 min ago", "3 h ago", else the date; never a precise clock time. */
    fun relativeTime(postTime: Long, now: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(now - postTime).coerceAtLeast(0)
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "$minutes min ago"
            minutes < 24 * 60 -> "${minutes / 60} h ago"
            else -> java.time.Instant.ofEpochMilli(postTime).atZone(java.time.ZoneId.systemDefault())
                .toLocalDate().toString()
        }
    }

    /** Live notifications only, in the order the list shows them. */
    fun visible(groups: List<AppGroup>): List<AppGroup> = groups.filterNot { it.hidden }
}
