package com.luma.integrations.alarms

import com.luma.core.preferences.RenderingSchedule
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** One armed switch: which profile to apply, and when. */
data class ScheduleTrigger(val id: String, val action: ScheduledAction.SetRenderingProfile, val atMillis: Long)

/**
 * Turns a [RenderingSchedule] into the next two triggers (soonest first).
 *
 * Pure: the "now" and the zone are parameters, so the tests pin the behaviour around
 * midnight and across the two times of day. Each switch fires at the next occurrence of
 * its time — today if still ahead, otherwise tomorrow.
 */
object RenderingSchedulePlanner {

    const val DAY_ID = "profile-day"
    const val EVENING_ID = "profile-evening"

    fun next(schedule: RenderingSchedule, nowMillis: Long, zone: ZoneId): List<ScheduleTrigger> {
        if (!schedule.enabled) return emptyList()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return listOf(
            ScheduleTrigger(DAY_ID, ScheduledAction.SetRenderingProfile(schedule.dayProfile), nextOccurrence(now, schedule.dayStartMinutes, zone)),
            ScheduleTrigger(EVENING_ID, ScheduledAction.SetRenderingProfile(schedule.eveningProfile), nextOccurrence(now, schedule.eveningStartMinutes, zone)),
        ).sortedBy { it.atMillis }
    }

    private fun nextOccurrence(now: java.time.ZonedDateTime, minutesOfDay: Int, zone: ZoneId): Long {
        val time = LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)
        var candidate = LocalDateTime.of(now.toLocalDate(), time).atZone(zone)
        if (!candidate.toInstant().isAfter(now.toInstant())) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }
}
