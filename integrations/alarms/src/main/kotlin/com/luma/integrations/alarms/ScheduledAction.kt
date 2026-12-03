package com.luma.integrations.alarms

import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination

/**
 * The closed set of things Luma will do for the user at a later time.
 *
 * Deliberately small and non-sensitive: a scheduled action runs with nobody watching,
 * so nothing here may dial, spend, open another app or change a permission. Everything
 * is still dispatched through the normal [LumaAction] path, so the same policy that
 * guards a tap guards a timer.
 */
sealed interface ScheduledAction {
    data class SetRenderingProfile(val profileName: String) : ScheduledAction
    data class OpenSettings(val destination: SettingsDestination) : ScheduledAction

    fun toLumaAction(): LumaAction = when (this) {
        is SetRenderingProfile -> LumaAction.SetRenderingProfile(profileName)
        is OpenSettings -> LumaAction.OpenSettings(destination)
    }
}

/**
 * Intent-safe encoding of a [ScheduledAction]: a flat map of primitives only (the same
 * rule as the assistant contract — no Parcelable, no class names, no reflection). An
 * unknown or malformed payload decodes to `null`, and the receiver then does nothing.
 */
object ScheduledActionCodec {
    const val KEY_TYPE = "scheduled_type"
    const val KEY_PROFILE = "scheduled_profile"
    const val KEY_DESTINATION = "scheduled_destination"

    /** Every value is a String, so the result can go straight into `Intent.putExtra`. */
    fun encode(action: ScheduledAction): Map<String, String> = when (action) {
        is ScheduledAction.SetRenderingProfile -> mapOf(
            KEY_TYPE to "profile",
            KEY_PROFILE to action.profileName,
        )
        is ScheduledAction.OpenSettings -> mapOf(
            KEY_TYPE to "settings",
            KEY_DESTINATION to action.destination.name,
        )
    }

    fun decode(fields: Map<String, Any?>): ScheduledAction? = when (fields[KEY_TYPE]) {
        "profile" -> (fields[KEY_PROFILE] as? String)?.takeIf { it.isNotBlank() }?.let { ScheduledAction.SetRenderingProfile(it) }
        "settings" -> (fields[KEY_DESTINATION] as? String)
            ?.let { name -> SettingsDestination.entries.firstOrNull { it.name == name } }
            ?.let { ScheduledAction.OpenSettings(it) }
        else -> null
    }
}
