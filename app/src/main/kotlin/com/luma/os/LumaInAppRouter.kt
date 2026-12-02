package com.luma.os

import android.content.Context
import android.content.Intent
import com.luma.core.actions.LumaAction
import com.luma.core.actions.ActionResult
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.integrations.android.InAppRouter
import com.luma.integrations.android.SettingsActionHandler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow

/** Which Luma surface is in front; decides where a Control Center / Notifications route opens. */
enum class InAppSurface { NONE, LAUNCHER, MAIN }

/**
 * The in-app half of the action dispatcher.
 *
 * Sheets that belong to a surface (Control Center, Notifications) are *events*: the
 * surface in front shows them. Screens (Gestures, Keyboard, the settings hub) are
 * routes into the main activity. Home and Ambient are activities of their own.
 */
class LumaInAppRouter(context: Context) : InAppRouter {

    private val appContext: Context = context.applicationContext

    /** Set by the activities in `onResume`/`onPause`. */
    val surface = MutableStateFlow(InAppSurface.NONE)

    private val _sheetRequests = MutableSharedFlow<SettingsDestination>(extraBufferCapacity = 4)
    val sheetRequests: SharedFlow<SettingsDestination> = _sheetRequests

    override fun open(destination: SettingsDestination): Boolean {
        val shown = when (destination) {
            SettingsDestination.LUMA_HOME -> {
                appContext.startActivity(Intent(appContext, com.luma.os.launcher.LauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }

            SettingsDestination.AMBIENT -> {
                appContext.startActivity(Intent(appContext, com.luma.os.ambient.AmbientActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }

            SettingsDestination.CONTROL_CENTER,
            SettingsDestination.NOTIFICATIONS,
            -> {
                _sheetRequests.tryEmit(destination)
                surface.value != InAppSurface.NONE
            }

            SettingsDestination.APP_GLASS,
            SettingsDestination.APPEARANCE,
            SettingsDestination.PERMISSIONS,
            SettingsDestination.DEVICE,
            SettingsDestination.GESTURES,
            SettingsDestination.LUMA_SETTINGS,
            SettingsDestination.KEYBOARD,
            SettingsDestination.LOCK_SCREEN,
            -> {
                val intent = Intent(appContext, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_DESTINATION, destination.name)
                appContext.startActivity(intent)
                true
            }

            // System screens are the dispatcher's job, not ours.
            else -> false
        }
        if (!shown) LumaLog.i(TAG, "No Luma surface is in front for $destination")
        return shown
    }
}

private const val TAG = "InAppRouter"

/** Applies the assistant/glass customisation actions to the settings document. */
class LumaSettingsActionHandler(private val repository: com.luma.core.preferences.LumaSettingsRepository) : SettingsActionHandler {

    override suspend fun apply(action: LumaAction): ActionResult = when (action) {
        is LumaAction.UpdateAppGlass -> {
            val patch = action.patch
            repository.updateAppGlass { current ->
                var next = current
                patch.enabled?.let { next = next.copy(enabled = it) }
                patch.intensity?.let { next = next.copy(tuning = next.tuning.copy(intensity = it)) }
                patch.blur?.let { next = next.copy(tuning = next.tuning.copy(blur = it)) }
                patch.transparency?.let { next = next.copy(tuning = next.tuning.copy(transparency = it)) }
                patch.refraction?.let { next = next.copy(tuning = next.tuning.copy(refraction = it)) }
                patch.edgeHighlights?.let { next = next.copy(tuning = next.tuning.copy(edgeHighlights = it)) }
                patch.dynamicTint?.let { next = next.copy(tuning = next.tuning.copy(dynamicTint = it)) }
                // The patch came over IPC: clamp before anything renders it (see GlassTuning.coerced).
                next.copy(tuning = next.tuning.coerced())
            }
            ActionResult.Success("Glass updated")
        }

        is LumaAction.SetRenderingProfile -> {
            val profile = RenderingProfile.fromNameOrNull(action.profileName)
                ?: return ActionResult.Rejected("Unknown rendering profile: ${action.profileName}")
            repository.setProfileOverride(profile)
            ActionResult.Success("Rendering profile set to ${action.profileName}")
        }

        else -> ActionResult.Rejected("Not a settings action")
    }
}
