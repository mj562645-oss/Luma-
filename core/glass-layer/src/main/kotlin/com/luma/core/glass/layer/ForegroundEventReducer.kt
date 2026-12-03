package com.luma.core.glass.layer

/**
 * One observed app-transition event, already stripped of Android types so the reduction
 * is unit-testable without a device.
 *
 * @param isForeground `true` for an "activity resumed / moved to foreground" event,
 *   `false` for the matching background event
 */
data class ForegroundEvent(
    val packageName: String,
    val timestampMillis: Long,
    val isForeground: Boolean,
)

/**
 * Turns a burst of usage events into "which package is in front?".
 *
 * The rule is deliberately dull: the newest foreground event inside a short window wins.
 * Events that are too old are ignored so a stale answer never outlives the window, and
 * background events are ignored because the *next* foreground event always supersedes
 * them. `null` means "unknown" — the caller must treat that as "no information", never
 * as "nothing is in front".
 */
object ForegroundEventReducer {

    const val DEFAULT_WINDOW_MILLIS: Long = 15_000L

    fun latestForegroundPackage(
        events: List<ForegroundEvent>,
        nowMillis: Long,
        windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    ): String? {
        val oldest = nowMillis - windowMillis
        return events
            .asSequence()
            .filter { it.isForeground && it.timestampMillis in oldest..nowMillis }
            .maxByOrNull { it.timestampMillis }
            ?.packageName
    }
}

/** The app currently in front, as far as Luma can honestly tell. */
data class ForegroundApp(
    val packageName: String,
    /** Application label, or the package name when it could not be resolved. */
    val label: String,
)

/**
 * Reads "which app is in front?" using only documented Android APIs (Usage Stats with
 * the user's Usage access). Returns `null` when the answer is unknown — no access, no
 * recent event, or the platform refused — and callers must treat `null` as *unknown*,
 * never as "nothing is in front".
 *
 * There is no listener for this on a normal device, so the implementation is a query the
 * Glass Layer polls at an interval [OverlayPollingPolicy] decides.
 */
interface ForegroundAppTracker {
    suspend fun foregroundApp(): ForegroundApp?
}
