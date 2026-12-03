package com.luma.features.widgets

import com.luma.features.widgets.model.WidgetFormats
import com.luma.integrations.android.BatterySummary
import com.luma.integrations.android.CalendarEvent
import com.luma.integrations.media.NowPlaying
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

class WidgetFormatsTest {

    private val zone: ZoneId = ZoneId.of("Africa/Harare")
    private val locale = Locale.ENGLISH

    /** Tuesday 2023-11-14 22:13:20 UTC → 00:13:20 on the 15th in Harare (UTC+2). */
    private val now = 1_700_000_000_000L

    @Test
    fun `clock follows the 12 and 24 hour setting and the zone`() {
        val clock24 = WidgetFormats.clock(now, zone, locale, is24Hour = true)
        assertEquals("00:13", clock24.time)
        // The date is the locale's FULL style (its own word order), for the right day and year.
        val expectedDate = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)
            .withLocale(locale).format(java.time.Instant.ofEpochMilli(now).atZone(zone))
        assertEquals(expectedDate, clock24.date)
        assertTrue(clock24.date.contains("2023"))
        assertTrue(clock24.date.contains("Wednesday"))

        val clock12 = WidgetFormats.clock(now, zone, locale, is24Hour = false)
        assertEquals("12:13", clock12.time)

        val utc = WidgetFormats.clock(now, ZoneId.of("UTC"), locale, is24Hour = true)
        assertEquals("22:13", utc.time)
    }

    @Test
    fun `event times read as ranges, all-day, or other-day with a weekday`() {
        // 00:00 on the 15th in Harare: a clean boundary to build wall-clock times from.
        val midnight = now - now % TimeUnit.HOURS.toMillis(1)
        fun event(begin: Long, end: Long, allDay: Boolean = false) = CalendarEvent(1, "Design review", begin, end, allDay, null)

        assertEquals(
            "02:00 – 03:30",
            WidgetFormats.eventWhen(
                event(midnight + TimeUnit.HOURS.toMillis(2), midnight + TimeUnit.MINUTES.toMillis(210)),
                now,
                zone,
                locale,
                is24Hour = true,
            ),
        )
        assertEquals("All day", WidgetFormats.eventWhen(event(now, now + TimeUnit.HOURS.toMillis(1), allDay = true), now, zone, locale, is24Hour = true))
        // 28 hours after midnight is 04:00 on Thursday the 16th.
        assertEquals(
            "Thu 04:00",
            WidgetFormats.eventWhen(
                event(midnight + TimeUnit.HOURS.toMillis(28), midnight + TimeUnit.HOURS.toMillis(29)),
                now,
                zone,
                locale,
                is24Hour = true,
            ),
        )
    }

    @Test
    fun `battery, media and calendar lines are plain text`() {
        assertEquals("80% · charging", WidgetFormats.batteryLabel(BatterySummary(80, isCharging = true, isPowerSaveMode = false)))
        assertEquals("80% · battery saver", WidgetFormats.batteryLabel(BatterySummary(80, isCharging = false, isPowerSaveMode = true)))
        assertEquals("80%", WidgetFormats.batteryLabel(BatterySummary(80, isCharging = false, isPowerSaveMode = false)))

        assertEquals("Nothing playing", WidgetFormats.mediaTitle(null))
        assertEquals("Song", WidgetFormats.mediaTitle(NowPlaying("pkg", "Song", "Artist", null, true, null, null)))
        assertEquals("Artist", WidgetFormats.mediaSubtitle(NowPlaying("pkg", "Song", "Artist", null, true, null, null)))
        assertEquals(
            "Control Center shows controls while something plays",
            WidgetFormats.mediaSubtitle(null),
        )

        val lines = WidgetFormats.calendarLines(
            listOf(CalendarEvent(1, "Standup", now, now, false, null)),
            now,
            zone,
            locale,
            is24Hour = true,
        )
        assertEquals("Standup", lines.single().title)
        assertEquals("00:13", lines.single().`when`)
    }
}
