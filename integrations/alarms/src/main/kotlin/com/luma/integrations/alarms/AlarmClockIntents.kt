package com.luma.integrations.alarms

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.luma.core.common.result.AppError
import com.luma.core.common.result.AppResult
import java.util.ArrayList
import java.util.Calendar

/** An alarm to hand to the device's clock app through the `AlarmClock` contract. */
data class AlarmRequest(
    val hour: Int,
    val minute: Int,
    val label: String? = null,
    /** Days of the week as `Calendar.SUNDAY = 1 … SATURDAY = 7`; empty = one-off. */
    val days: Set<Int> = emptySet(),
) {
    fun validationError(): String? = when {
        hour !in 0..23 -> "Hour must be 0–23"
        minute !in 0..59 -> "Minute must be 0–59"
        days.any { it !in Calendar.SUNDAY..Calendar.SATURDAY } -> "Days must be Calendar day constants (1–7)"
        else -> null
    }
}

/** A countdown timer to hand to the device's clock app through the `AlarmClock` contract. */
data class TimerRequest(val lengthSeconds: Int, val label: String? = null) {
    fun validationError(): String? = when {
        lengthSeconds <= 0 -> "A timer needs a positive length"
        lengthSeconds > MAX_SECONDS -> "Timers are limited to 24 hours"
        else -> null
    }

    companion object {
        const val MAX_SECONDS: Int = 24 * 60 * 60
    }
}

/**
 * Builds and launches the public `AlarmClock` intents.
 *
 * Luma has no alarm engine of its own and does not pretend otherwise: an alarm or a timer
 * is created in the user's clock app, which shows its own confirmation screen (Luma
 * never sets `SKIP_UI`, so nothing is created without the user seeing it). If no app on
 * the device handles the intent, the result says so instead of failing silently.
 */
object AlarmClockIntents {

    fun setAlarmIntent(request: AlarmRequest): Intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, request.hour)
        putExtra(AlarmClock.EXTRA_MINUTES, request.minute)
        request.label?.takeIf { it.isNotBlank() }?.let { putExtra(AlarmClock.EXTRA_LABEL, it) }
        if (request.days.isNotEmpty()) putExtra(AlarmClock.EXTRA_DAYS, ArrayList(request.days.sorted()))
        // The clock app's own UI is the confirmation: never SKIP_UI.
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
    }

    fun setTimerIntent(request: TimerRequest): Intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
        putExtra(AlarmClock.EXTRA_TIMER_LENGTH_SECONDS, request.lengthSeconds.coerceAtMost(TimerRequest.MAX_SECONDS))
        request.label?.takeIf { it.isNotBlank() }?.let { putExtra(AlarmClock.EXTRA_TIMER_LABEL, it) }
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
    }

    fun showAlarmsIntent(): Intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)

    /** Whether some app on this device answers [intent]. */
    fun canHandle(context: Context, intent: Intent): Boolean =
        runCatching { intent.resolveActivity(context.packageManager) != null }.getOrDefault(false)

    fun setAlarm(context: Context, request: AlarmRequest): AppResult<Unit> =
        launch(context, setAlarmIntent(request), request.validationError())

    fun setTimer(context: Context, request: TimerRequest): AppResult<Unit> =
        launch(context, setTimerIntent(request), request.validationError())

    fun showAlarms(context: Context): AppResult<Unit> = launch(context, showAlarmsIntent(), null)

    private fun launch(context: Context, intent: Intent, validationError: String?): AppResult<Unit> {
        if (validationError != null) return AppResult.failure(AppError.InvalidInput(field = "alarm", message = validationError))
        if (!canHandle(context, intent)) return AppResult.unsupported("No app on this device handles ${intent.action}")
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AppResult.ok(Unit)
        }.getOrElse { error ->
            // SET_ALARM is a normal permission but still has to be declared; a SecurityException
            // here means the manifest lost it, which is a build fault worth naming.
            AppResult.failure(
                AppError.PermissionDenied(
                    if (error is SecurityException) "com.android.alarm.permission.SET_ALARM" else intent.action ?: "alarm intent",
                ),
            )
        }
    }
}
