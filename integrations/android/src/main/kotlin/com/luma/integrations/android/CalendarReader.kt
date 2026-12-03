package com.luma.integrations.android

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat

/** One upcoming calendar instance, as the Calendar widget shows it. */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String?,
)

/**
 * Reads upcoming events from the system calendar provider. Implementations answer
 * `emptyList()` — never throw — when the user has not granted calendar access.
 */
interface CalendarReader {
    /** Events overlapping `[nowMillis, nowMillis + horizonMillis]`, soonest first, at most [max]. */
    fun upcomingEvents(nowMillis: Long, horizonMillis: Long, max: Int): List<CalendarEvent>
}

/**
 * `CalendarContract.Instances` query. Only the fields the widget draws are read; nothing
 * is written (Luma declares no WRITE_CALENDAR) and nothing is kept beyond the widget.
 */
class AndroidCalendarReader(private val context: Context) : CalendarReader {

    override fun upcomingEvents(nowMillis: Long, horizonMillis: Long, max: Int): List<CalendarEvent> {
        if (max <= 0) return emptyList()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, nowMillis)
            ContentUris.appendId(this, nowMillis + horizonMillis.coerceAtLeast(0L))
        }.build()
        return runCatching {
            context.contentResolver.query(
                uri,
                PROJECTION,
                // An event that started earlier but is still running counts as upcoming.
                "${CalendarContract.Instances.BEGIN} <= ? AND ${CalendarContract.Instances.END} >= ?",
                arrayOf((nowMillis + horizonMillis).toString(), nowMillis.toString()),
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val events = ArrayList<CalendarEvent>()
                while (cursor.moveToNext() && events.size < max) {
                    events += CalendarEvent(
                        id = cursor.getLong(0),
                        title = cursor.getString(1) ?: "(No title)",
                        begin = cursor.getLong(2),
                        end = cursor.getLong(3),
                        allDay = cursor.getInt(4) == 1,
                        location = cursor.getString(5),
                    )
                }
                events
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private companion object {
        val PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
        )
    }
}
