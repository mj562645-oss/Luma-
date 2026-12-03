package com.luma.integrations.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.luma.core.common.log.LumaLog

/** Outcome of asking for a timed wake-up. */
sealed interface ScheduleResult {
    /** Armed. [exact] is `false` when Android only promised an approximate time. */
    data class Scheduled(val triggerAtMillis: Long, val exact: Boolean) : ScheduleResult
    data class Refused(val reason: String) : ScheduleResult
}

/** Arms and cancels Luma's own timed actions. */
interface ActionScheduler {
    fun schedule(id: String, action: ScheduledAction, triggerAtMillis: Long): ScheduleResult
    fun cancel(id: String)
}

/**
 * `AlarmManager`-backed scheduler.
 *
 * - The trigger is a broadcast to [ScheduledActionReceiver] (not exported; only this
 *   scheduler can build the matching `PendingIntent`), so nothing outside Luma can fire it.
 * - When the user has not granted "Alarms & reminders" on Android 12+, the alarm is set
 *   inexact and the result says so — Luma never asks for `USE_EXACT_ALARM`, which is
 *   reserved for alarm-clock apps.
 * - `allowWhileIdle` is used in both modes so a scheduled change is not silently dropped
 *   in Doze; this is a one-shot wake-up, not a wake lock, and nothing repeats on its own.
 */
class AndroidActionScheduler(
    private val context: Context,
    private val capability: () -> ExactAlarmCapability,
) : ActionScheduler {

    private val manager: AlarmManager? get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun schedule(id: String, action: ScheduledAction, triggerAtMillis: Long): ScheduleResult {
        val manager = manager ?: return ScheduleResult.Refused("This device has no alarm service")
        if (triggerAtMillis <= System.currentTimeMillis()) return ScheduleResult.Refused("That time has already passed")
        val exact = capability() == ExactAlarmCapability.EXACT_ALLOWED
        val pending = pendingIntent(id, action) ?: return ScheduleResult.Refused("Could not create the alarm intent")
        return runCatching {
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
            ScheduleResult.Scheduled(triggerAtMillis, exact)
        }.getOrElse { error ->
            LumaLog.w(TAG, "Could not arm '$id': ${error.message}")
            ScheduleResult.Refused(error.message ?: "The system refused the alarm")
        }
    }

    override fun cancel(id: String) {
        val pending = pendingIntent(id, null) ?: return
        manager?.cancel(pending)
        pending.cancel()
    }

    private fun pendingIntent(id: String, scheduled: ScheduledAction?): PendingIntent? {
        // Inside `apply { … }` the receiver's `Intent.action` shadows any parameter of the
        // same name, so the payload parameter is deliberately called something else.
        val intent = Intent(context, ScheduledActionReceiver::class.java).apply {
            action = ScheduledActionReceiver.ACTION_FIRE
            putExtra(ScheduledActionReceiver.EXTRA_ID, id)
            scheduled?.let { payload -> ScheduledActionCodec.encode(payload).forEach { (key, value) -> putExtra(key, value) } }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        return runCatching {
            PendingIntent.getBroadcast(context, id.hashCode(), intent, flags)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "ActionScheduler"
    }
}
