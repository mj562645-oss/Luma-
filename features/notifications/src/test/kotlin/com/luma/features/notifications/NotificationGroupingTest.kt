package com.luma.features.notifications

import com.luma.features.notifications.model.NotificationGrouping
import com.luma.integrations.notifications.LumaNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class NotificationGroupingTest {

    private val now = 1_700_000_000_000L

    private fun notification(pkg: String, key: String, agoMs: Long, label: String = pkg) = LumaNotification(
        key = key, packageName = pkg, appLabel = label, smallIcon = null, postTime = now - agoMs,
        title = "t", text = "x", category = null, isOngoing = false, isClearable = true, actionTitles = emptyList(),
    )

    @Test
    fun `groups by app with the newest app first and newest notification first`() {
        val groups = NotificationGrouping.group(
            listOf(
                notification("a", "a1", TimeUnit.MINUTES.toMillis(10)),
                notification("b", "b1", TimeUnit.MINUTES.toMillis(1)),
                notification("a", "a2", TimeUnit.MINUTES.toMillis(2), label = "Alpha"),
            ),
            hiddenPackages = emptySet(),
        )
        assertEquals(listOf("b", "a"), groups.map { it.packageName })
        assertEquals(listOf("a2", "a1"), groups[1].notifications.map { it.key })
        assertEquals("Alpha", groups[1].appLabel)
        assertTrue(groups.none { it.hidden })
    }

    @Test
    fun `hidden apps are kept but flagged so they can be unhidden`() {
        val groups = NotificationGrouping.group(listOf(notification("a", "a1", 0), notification("b", "b1", 0)), hiddenPackages = setOf("a"))
        assertEquals(listOf("b"), NotificationGrouping.visible(groups).map { it.packageName })
        assertTrue(groups.first { it.packageName == "a" }.hidden)
    }

    @Test
    fun `relative time is coarse`() {
        assertEquals("now", NotificationGrouping.relativeTime(now - 59_000, now))
        assertEquals("5 min ago", NotificationGrouping.relativeTime(now - TimeUnit.MINUTES.toMillis(5), now))
        assertEquals("3 h ago", NotificationGrouping.relativeTime(now - TimeUnit.HOURS.toMillis(3), now))
        // Future timestamps (clock skew) never produce negative text.
        assertEquals("now", NotificationGrouping.relativeTime(now + 10_000, now))
        // Older than a day: an ISO date (zone-dependent, so only the shape is asserted).
        assertTrue(NotificationGrouping.relativeTime(now, now + TimeUnit.DAYS.toMillis(3)).matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }
}
