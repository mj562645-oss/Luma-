package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.luma.core.actions.ActionPolicy
import com.luma.core.actions.ActionResult
import com.luma.core.actions.ActionDispatcher
import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.log.LumaLog
import com.luma.core.common.result.AppResult

/**
 * The one place a [LumaAction] becomes something real. Every path goes through
 * [ActionPolicy] first, so a sensitive action is refused without its confirmation no
 * matter who asked (UI, gesture, assistant).
 *
 * In-app destinations and settings changes are not this layer's to do: they are handed
 * to [inApp] / [settings], which the composition root implements.
 */
class AndroidActionDispatcher(
    context: Context,
    private val inApp: InAppRouter,
    private val settings: SettingsActionHandler,
    private val controls: SystemControls?,
    private val media: MediaCommandHandler?,
) : ActionDispatcher {

    private val appContext: Context = context.applicationContext
    private val launcher = AndroidAppLauncher(appContext)

    override suspend fun dispatch(action: LumaAction, confirmed: Boolean): ActionResult {
        when (val authorisation = ActionPolicy.authorise(action, confirmed)) {
            is ActionResult.Rejected -> return authorisation
            ActionResult.RequiresConfirmation -> return ActionResult.RequiresConfirmation
            else -> Unit
        }
        return when (action) {
            is LumaAction.LaunchApp ->
                if (launcher.launch(action.packageName)) ActionResult.Success() else ActionResult.Failed("Couldn't open ${action.packageName}")

            is LumaAction.OpenSettings -> if (inApp.open(action.destination)) {
                ActionResult.Success()
            } else {
                SystemIntents.launch(appContext, action.destination).toActionResult("Couldn't open the settings screen")
            }

            is LumaAction.UpdateAppGlass,
            is LumaAction.SetRenderingProfile,
            -> settings.apply(action)

            is LumaAction.CreateAlarm -> setAlarm(action)

            is LumaAction.OpenDialer -> runCatching {
                appContext.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${action.number}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ActionResult.Success()
            }.getOrElse { ActionResult.Failed("No dialer on this device") }

            is LumaAction.MediaCommand -> media?.command(action.command)
                ?: ActionResult.Failed("No media session is available; grant notification access to see what is playing")

            is LumaAction.SetFlashlight -> controls?.let { handleFlashlight(it, action.enabled) }
                ?: ActionResult.Failed("Flashlight control is unavailable")

            is LumaAction.AssistantQuery -> ActionResult.Failed("The Luma Assistant is not connected")
        }
    }

    private fun handleFlashlight(controls: SystemControls, enabled: Boolean): ActionResult = when (val outcome = controls.set(ControlKind.FLASHLIGHT, enabled)) {
        ControlOutcome.Toggled -> ActionResult.Success()
        is ControlOutcome.NeedsPermission -> ActionResult.Rejected("Android needs the Camera permission for the flashlight")
        is ControlOutcome.OpenSettings -> ControlIntents.launch(appContext, outcome.action).toActionResult("Couldn't open the settings screen")
        is ControlOutcome.Unavailable -> ActionResult.Failed(outcome.reason)
    }

    private fun setAlarm(action: LumaAction.CreateAlarm): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, action.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
            action.label?.let { putExtra(AlarmClock.EXTRA_LABEL, it) }
            if (action.days.isNotEmpty()) {
                // AlarmClock uses Calendar day constants (SUNDAY = 1 … SATURDAY = 7).
                putExtra(AlarmClock.EXTRA_DAYS, ArrayList(action.days.map { day -> day + 1 }))
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            ActionResult.Success()
        }.getOrElse { error ->
            LumaLog.w(TAG, "No alarm app accepted the request: ${error.message}")
            ActionResult.Failed("No alarm app on this device")
        }
    }

    private companion object {
        const val TAG = "ActionDispatcher"
    }
}

/** What the app layer does with actions that live inside Luma. */
interface InAppRouter {
    /** Opens a Luma screen; `false` when nothing in this process shows it (then Settings opens). */
    fun open(destination: SettingsDestination): Boolean
}

/** Applies a customisation action to the settings document. */
interface SettingsActionHandler {
    suspend fun apply(action: LumaAction): ActionResult
}

/** Transport control for whatever is playing. */
interface MediaCommandHandler {
    suspend fun command(kind: com.luma.core.actions.MediaCommandKind): ActionResult
}

private fun <T> AppResult<T>.toActionResult(what: String): ActionResult = when (this) {
    is AppResult.Ok -> ActionResult.Success()
    is AppResult.Failure -> ActionResult.Failed("$what: ${error.message}")
}
