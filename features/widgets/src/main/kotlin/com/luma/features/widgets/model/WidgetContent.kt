package com.luma.features.widgets.model

import com.luma.integrations.android.BatterySummary
import com.luma.integrations.android.CalendarEvent
import com.luma.integrations.media.NowPlaying
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** What one configured widget currently shows. Sealed so the view must cover every kind. */
sealed interface WidgetContent {
    /** Nothing to show yet (first frame before the first read). */
    data object Loading : WidgetContent

    data class Clock(val time: String, val date: String) : WidgetContent

    data class Calendar(
        /** Already formatted: title on the left, "14:00 – 15:30" / "All day" / "Tomorrow 09:00" on the right. */
        val lines: List<CalendarLine>,
        /** `false` until the user grants calendar access; the widget then asks for it. */
        val accessGranted: Boolean,
    ) : WidgetContent

    data class Battery(val summary: BatterySummary) : WidgetContent

    data class Media(
        val nowPlaying: NowPlaying?,
        /** Whether Luma may see sessions at all (notification access). `false` → the card says so. */
        val accessGranted: Boolean,
    ) : WidgetContent
}

data class CalendarLine(val title: String, val `when`: String)

/** Pure text for the widgets — no Android types, so every string is unit-testable. */
object WidgetFormats {

    fun clock(nowMillis: Long, zone: ZoneId, locale: Locale, is24Hour: Boolean): WidgetContent.Clock {
        val time = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        val instant = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return WidgetContent.Clock(time = time.format(instant), date = date.format(instant))
    }

    /** "14:00 – 15:30", "All day", or "Tomorrow 09:00" when the event is not today. */
    fun eventWhen(event: CalendarEvent, nowMillis: Long, zone: ZoneId, locale: Locale, is24Hour: Boolean): String {
        val start = Instant.ofEpochMilli(event.begin).atZone(zone)
        val sameDay = start.toLocalDate() == Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
        return when {
            event.allDay -> if (sameDay) "All day" else weekday(start, locale)
            !sameDay -> "${weekday(start, locale)} ${time.format(start)}"
            else -> {
                val end = Instant.ofEpochMilli(event.end).atZone(zone)
                if (end.toLocalDate() == start.toLocalDate() && event.end > event.begin) {
                    "${time.format(start)} – ${time.format(end)}"
                } else {
                    time.format(start)
                }
            }
        }
    }

    /** The widget's lines for [events]: soonest first, as the user reads them. */
    fun calendarLines(events: List<CalendarEvent>, nowMillis: Long, zone: ZoneId, locale: Locale, is24Hour: Boolean): List<CalendarLine> =
        events.map { CalendarLine(it.title, eventWhen(it, nowMillis, zone, locale, is24Hour)) }

    fun batteryLabel(summary: BatterySummary): String = when {
        summary.isCharging -> "${summary.level}% · charging"
        summary.isPowerSaveMode -> "${summary.level}% · battery saver"
        else -> "${summary.level}%"
    }

    fun mediaTitle(nowPlaying: NowPlaying?): String = nowPlaying?.title?.takeIf { it.isNotBlank() } ?: "Nothing playing"

    fun mediaSubtitle(nowPlaying: NowPlaying?): String =
        listOfNotNull(nowPlaying?.artist?.takeIf { it.isNotBlank() }, nowPlaying?.album?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
            .ifBlank { "Control Center shows controls while something plays" }

    private fun weekday(start: java.time.ZonedDateTime, locale: Locale): String =
        start.format(DateTimeFormatter.ofPattern("EEE", locale))
}
