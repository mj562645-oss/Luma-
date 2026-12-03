package com.luma.integrations.alarms

import com.luma.core.common.log.LumaLog
import com.luma.core.preferences.RenderingSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Keeps the alarm manager in step with the stored [RenderingSchedule].
 *
 * Every change re-arms from scratch (cancel both, plan again) — simpler and safer than
 * diffing, and arming two alarms is cheap. Because alarms are one-shot, the process
 * coming up for a broadcast (which runs [rearm] through [start] before the receiver
 * dispatches) is what carries a daily switch over to its next occurrence; the same
 * happens on boot, since Luma's process starts when Home first shows. Nothing polls.
 */
class ScheduleCoordinator(
    private val scheduler: ActionScheduler,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private var armed: List<String> = emptyList()

    @Synchronized
    fun rearm(schedule: RenderingSchedule) {
        armed.forEach(scheduler::cancel)
        armed = emptyList()
        if (!schedule.enabled) return
        val now = System.currentTimeMillis()
        RenderingSchedulePlanner.next(schedule, now, zone()).forEach { trigger ->
            when (val result = scheduler.schedule(trigger.id, trigger.action, trigger.atMillis)) {
                is ScheduleResult.Scheduled -> armed += trigger.id
                is ScheduleResult.Refused -> LumaLog.w(TAG, "'${trigger.id}' not armed: ${result.reason}")
            }
        }
    }

    fun start(scope: CoroutineScope, schedules: Flow<RenderingSchedule>) {
        scope.launch { schedules.collect { rearm(it) } }
    }

    private companion object {
        const val TAG = "ScheduleCoordinator"
    }
}
