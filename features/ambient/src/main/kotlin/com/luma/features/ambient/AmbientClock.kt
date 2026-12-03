package com.luma.features.ambient

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the ambient screen shows, recomputed at most once a minute. */
data class AmbientUiState(
    val timeText: String = "",
    val dateText: String = "",
    val battery: com.luma.integrations.android.BatterySummary? = null,
    val background: com.luma.core.preferences.AmbientBackground = com.luma.core.preferences.AmbientBackground.PLAIN,
    val keepScreenOn: Boolean = false,
    /** Phase 10 (schema v8). Whether the activity stays on top of the keyguard. */
    val showOverLock: Boolean = false,
)

/**
 * The ambient screen's time arithmetic. Pure, so the "updates once a minute, at the
 * minute boundary" rule is a test rather than a device experiment.
 */
object AmbientClock {

    private val TIME_24 = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val TIME_12 = DateTimeFormatter.ofPattern("h:mm", Locale.getDefault())
    private val DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

    fun format(nowMillis: Long, zone: ZoneId, is24Hour: Boolean): Pair<String, String> {
        val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        return time.format(if (is24Hour) TIME_24 else TIME_12) to time.format(DATE)
    }

    /** Milliseconds until the next minute boundary, always at least 1 ms. */
    fun millisUntilNextMinute(nowMillis: Long): Long = 60_000L - (nowMillis % 60_000L)
}
