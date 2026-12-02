package com.luma.features.gestures.model

import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.database.gestures.GestureBindingRecord

/**
 * [LumaAction] ↔ storage strings. Only the two gesture-bindable action types are
 * encoded; anything else decodes to `null`, so a corrupted or future row disables the
 * gesture rather than guessing at an action.
 */
object GestureBindingCodec {

    fun encode(gesture: String, action: LumaAction): GestureBindingRecord? = when (action) {
        is LumaAction.OpenSettings -> GestureBindingRecord(gesture = gesture, action = OPEN_SETTINGS, actionArgument = action.destination.name)
        is LumaAction.LaunchApp -> GestureBindingRecord(gesture = gesture, action = LAUNCH_APP, actionArgument = action.packageName)
        else -> null
    }

    fun decode(record: GestureBindingRecord): LumaAction? {
        val argument = record.actionArgument ?: return null
        return when (record.action) {
            OPEN_SETTINGS -> SettingsDestination.entries.firstOrNull { it.name == argument }?.let(LumaAction::OpenSettings)
            LAUNCH_APP -> if (argument.isBlank()) null else LumaAction.LaunchApp(argument)
            else -> null
        }
    }

    const val OPEN_SETTINGS = "OpenSettings"
    const val LAUNCH_APP = "LaunchApp"
}
