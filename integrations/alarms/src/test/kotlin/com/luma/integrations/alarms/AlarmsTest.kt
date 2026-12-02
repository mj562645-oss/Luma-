package com.luma.integrations.alarms

import com.luma.core.actions.SettingsDestination
import com.luma.core.preferences.RenderingSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Calendar
import java.util.concurrent.TimeUnit

class AlarmRequestTest {

    @Test
    fun `alarm requests validate hour, minute and Calendar day constants`() {
        assertNull(AlarmRequest(7, 30).validationError())
        assertNull(AlarmRequest(23, 59, "Wake", setOf(Calendar.MONDAY, Calendar.FRIDAY)).validationError())
        assertEquals("Hour must be 0–23", AlarmRequest(24, 0).validationError())
        assertEquals("Minute must be 0–59", AlarmRequest(7, 60).validationError())
        assertEquals("Days must be Calendar day constants (1–7)", AlarmRequest(7, 0, days = setOf(0)).validationError())
    }

    @Test
    fun `timer requests are positive and bounded to a day`() {
        assertNull(TimerRequest(300).validationError())
        assertNull(TimerRequest(TimerRequest.MAX_SECONDS).validationError())
        assertEquals("A timer needs a positive length", TimerRequest(0).validationError())
        assertEquals("Timers are limited to 24 hours", TimerRequest(TimerRequest.MAX_SECONDS + 1).validationError())
    }
}

class ExactAlarmPolicyTest {

    @Test
    fun `before Android 12 exact alarms are always allowed`() {
        assertEquals(ExactAlarmCapability.EXACT_ALLOWED, ExactAlarmPolicy.decide(sdkInt = 30, systemAllowsExact = false))
    }

    @Test
    fun `from Android 12 the user's grant decides`() {
        assertEquals(ExactAlarmCapability.EXACT_ALLOWED, ExactAlarmPolicy.decide(sdkInt = 31, systemAllowsExact = true))
        assertEquals(ExactAlarmCapability.INEXACT_ONLY, ExactAlarmPolicy.decide(sdkInt = 31, systemAllowsExact = false))
        assertEquals(ExactAlarmCapability.INEXACT_ONLY, ExactAlarmPolicy.decide(sdkInt = 34, systemAllowsExact = false))
    }
}

class ScheduledActionCodecTest {

    @Test
    fun `actions round-trip through primitives and map onto LumaActions`() {
        val profile = ScheduledAction.SetRenderingProfile("LITE")
        assertEquals(profile, ScheduledActionCodec.decode(ScheduledActionCodec.encode(profile)))
        assertEquals(mapOf("scheduled_type" to "profile", "scheduled_profile" to "LITE"), ScheduledActionCodec.encode(profile))

        val settings = ScheduledAction.OpenSettings(SettingsDestination.CONTROL_CENTER)
        assertEquals(settings, ScheduledActionCodec.decode(ScheduledActionCodec.encode(settings)))

        assertEquals(
            com.luma.core.actions.LumaAction.SetRenderingProfile("LITE"),
            profile.toLumaAction(),
        )
        assertEquals(
            com.luma.core.actions.LumaAction.OpenSettings(SettingsDestination.CONTROL_CENTER),
            settings.toLumaAction(),
        )
    }

    @Test
    fun `unknown, mistyped or incomplete payloads decode to nothing`() {
        assertNull(ScheduledActionCodec.decode(emptyMap()))
        assertNull(ScheduledActionCodec.decode(mapOf("scheduled_type" to "dial")))
        assertNull(ScheduledActionCodec.decode(mapOf("scheduled_type" to "profile", "scheduled_profile" to "")))
        assertNull(ScheduledActionCodec.decode(mapOf("scheduled_type" to "profile", "scheduled_profile" to 42)))
        assertNull(ScheduledActionCodec.decode(mapOf("scheduled_type" to "settings", "scheduled_destination" to "NOT_A_SCREEN")))
    }
}

class RenderingSchedulePlannerTest {

    private val zone: ZoneId = ZoneId.of("Africa/Harare")

    /** 2023-11-15 00:13:20 in Harare (UTC+2). */
    private val now = 1_700_000_000_000L

    private fun schedule() = RenderingSchedule(
        enabled = true,
        dayStartMinutes = 7 * 60,
        dayProfile = "BALANCED",
        eveningStartMinutes = 22 * 60,
        eveningProfile = "LITE",
    )

    @Test
    fun `disabled schedules arm nothing`() {
        assertTrue(RenderingSchedulePlanner.next(schedule().copy(enabled = false), now, zone).isEmpty())
    }

    @Test
    fun `each switch fires at its next occurrence, soonest first`() {
        val triggers = RenderingSchedulePlanner.next(schedule(), now, zone)
        assertEquals(listOf(RenderingSchedulePlanner.DAY_ID, RenderingSchedulePlanner.EVENING_ID), triggers.map { it.id })
        // 00:13 → day switch is today 07:00 (Harare), evening switch today 22:00.
        val day = triggers[0].atMillis
        assertEquals("07:00", java.time.Instant.ofEpochMilli(day).atZone(zone).toLocalTime().toString())
        assertEquals("2023-11-15", java.time.Instant.ofEpochMilli(day).atZone(zone).toLocalDate().toString())
        assertEquals("LITE", triggers[1].action.profileName)
        assertEquals("BALANCED", triggers[0].action.profileName)
        assertTrue(triggers[0].atMillis < triggers[1].atMillis)
    }

    @Test
    fun `after the evening time both switches roll to tomorrow, day first`() {
        val lateEvening = now + TimeUnit.HOURS.toMillis(23) // 23:13 on the 15th
        val triggers = RenderingSchedulePlanner.next(schedule(), lateEvening, zone)
        assertEquals(listOf(RenderingSchedulePlanner.DAY_ID, RenderingSchedulePlanner.EVENING_ID), triggers.map { it.id })
        triggers.forEach { assertEquals("2023-11-16", java.time.Instant.ofEpochMilli(it.atMillis).atZone(zone).toLocalDate().toString()) }
    }

    @Test
    fun `a time exactly now is not in the past-today slot but tomorrow`() {
        val atSeven = java.time.LocalDateTime.of(2023, 11, 15, 7, 0).atZone(zone).toInstant().toEpochMilli()
        val dayTrigger = RenderingSchedulePlanner.next(schedule(), atSeven, zone).first { it.id == RenderingSchedulePlanner.DAY_ID }
        assertEquals("2023-11-16", java.time.Instant.ofEpochMilli(dayTrigger.atMillis).atZone(zone).toLocalDate().toString())
    }
}
