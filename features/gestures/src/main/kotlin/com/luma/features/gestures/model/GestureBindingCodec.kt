package com.luma.features.gestures.model

import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.database.gestures.GestureBindingRecord

/**
 * [LumaAction] ↔ storage strings. Only the gesture-bindable action types are encoded;
 * anything else decodes to `null`, so a corrupted or future row disables the gesture
 * rather than guessing at an action.
 */
object GestureBindingCodec {

    fun encode(gesture: String, action: LumaAction): GestureBindingRecord? = when (action) {
        is LumaAction.OpenSettings -> GestureBindingRecord(gesture = gesture, action = OPEN_SETTINGS, actionArgument = action.destination.name)
        is LumaAction.LaunchApp -> GestureBindingRecord(gesture = gesture, action = LAUNCH_APP, actionArgument = action.packageName)
        // No payload; the stored name alone is the whole binding.
        is LumaAction.LockScreen -> GestureBindingRecord(gesture = gesture, action = LOCK_SCREEN, actionArgument = null)
        else -> null
    }

    fun decode(record: GestureBindingRecord): LumaAction? = when (record.action) {
        LOCK_SCREEN -> LumaAction.LockScreen
        OPEN_SETTINGS -> record.actionArgument
            ?.let { argument -> SettingsDestination.entries.firstOrNull { it.name == argument } }
            ?.let(LumaAction::OpenSettings)
        LAUNCH_APP -> record.actionArgument?.takeIf { it.isNotBlank() }?.let(LumaAction::LaunchApp)
        else -> null
    }

    const val OPEN_SETTINGS = "OpenSettings"
    const val LAUNCH_APP = "LaunchApp"
    /** Phase 10. */
    const val LOCK_SCREEN = "LockScreen"
}
