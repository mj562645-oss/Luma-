package com.luma.features.ambient

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset

class AmbientClockTest {

    private val utc: ZoneId = ZoneOffset.UTC

    @Before
    fun englishWeekdays() = java.util.Locale.setDefault(java.util.Locale.ENGLISH)

    @Test
    fun `formats the time in the device's style and the date in full`() {
        val noon = 1_700_000_000_000L // 2023-11-14T22:13:20Z
        val (time24, date) = AmbientClock.format(noon, utc, is24Hour = true)
        assertEquals("22:13", time24)
        assertTrue(date.startsWith("Tuesday, 14"))

        val (time12, _) = AmbientClock.format(noon, utc, is24Hour = false)
        assertEquals("10:13", time12)
    }

    @Test
    fun `the next tick lands exactly on the next minute boundary`() {
        val at22s = 1_700_000_000_000L // :20 seconds and a bit
        assertEquals(60_000L - (at22s % 60_000L), AmbientClock.millisUntilNextMinute(at22s))

        val exactMinute = 60_000L * 28_333_334L // on the boundary: the whole minute is ahead
        assertEquals(60_000L, AmbientClock.millisUntilNextMinute(exactMinute))
        assertTrue(AmbientClock.millisUntilNextMinute(at22s) in 1..60_000)
    }
}
