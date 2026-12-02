package com.luma.integrations.alarms

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Alarm integration** (Phase 6).
 *
 * Everything Luma does with time. Two halves, both honest about what Android allows:
`AlarmClockIntents` hands alarms and timers to the device's clock app through the public
`AlarmClock` contract (the clock app confirms on its own screen; Luma never sets one
unseen and never claims an alarm engine of its own), and `AndroidActionScheduler` arms
Luma's *own* one-shot wake-ups — exact only while the user has granted "Alarms &
reminders", otherwise inexact and reported as such. The first consumer is the scheduled
rendering profile (`RenderingSchedulePlanner`, `ScheduleCoordinator`): LITE glass every
evening, BALANCED by day, two alarms at most, none while the switch is off.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object AlarmIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:alarms"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 6

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "AlarmClock contract: set alarm / set timer / show alarms, with the clock app confirming",
        "Exact-alarm gating (Android 12+ "Alarms & reminders"); inexact fallback reported, never requested via USE_EXACT_ALARM",
        "One-shot scheduled actions over AlarmManager to a non-exported receiver (profile switch, settings)",
        "Rendering schedule: planner (pure) + coordinator re-armed on every settings change and process start",
    )
}
