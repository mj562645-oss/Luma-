package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.luma.core.actions.ActionPolicy
import com.luma.core.actions.ActionResult
import com.luma.core.actions.ActionDispatcher
import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.result.AppResult
import com.luma.integrations.alarms.AlarmClockIntents
import com.luma.integrations.alarms.AlarmRequest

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
    /** Phase 6.2: the Luma Assistant, when installed and paired; `null` → the action fails honestly. */
    private val assistant: AssistantQueryHandler? = null,
    /** Phase 10: locks the screen for `LockScreen` (a Home gesture); `null` → refused honestly. */
    private val screenLock: ScreenLock? = null,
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

            is LumaAction.LockScreen -> screenLock?.let { lock ->
                when {
                    // The gesture's permission gate normally catches this first; the user may
                    // have withdrawn device admin since, so say so rather than pretending.
                    !lock.canLockNow() -> ActionResult.Rejected("Lock now needs device admin — grant it in Luma settings → Lock screen")
                    lock.lockNow() -> ActionResult.Success()
                    else -> ActionResult.Failed("Android refused to lock the screen")
                }
            } ?: ActionResult.Failed("Locking the screen is unavailable on this device")

            is LumaAction.AssistantQuery ->
                assistant?.query(action.text, confirmed)
                    ?: ActionResult.Failed("The Luma Assistant is not installed or not paired with this build")
        }
    }

    private fun handleFlashlight(controls: SystemControls, enabled: Boolean): ActionResult = when (val outcome = controls.set(ControlKind.FLASHLIGHT, enabled)) {
        ControlOutcome.Toggled -> ActionResult.Success()
        is ControlOutcome.NeedsPermission -> ActionResult.Rejected("Android needs the Camera permission for the flashlight")
        is ControlOutcome.OpenSettings -> ControlIntents.launch(appContext, outcome.action).toActionResult("Couldn't open the settings screen")
        is ControlOutcome.Unavailable -> ActionResult.Failed(outcome.reason)
        // Lock-screen only; the flashlight never reports it, but the when stays exhaustive.
        ControlOutcome.Performed -> ActionResult.Success()
    }

    /**
     * Through the public `AlarmClock` contract, owned by `:integrations:alarms` (Phase 6):
     * the device's clock app creates the alarm on its own confirmation screen. The
     * contract's days are `Calendar` constants (SUNDAY = 1 … SATURDAY = 7); Luma's action
     * uses 0-based days of the week starting Sunday, so they are shifted by one.
     */
    private fun setAlarm(action: LumaAction.CreateAlarm): ActionResult =
        AlarmClockIntents.setAlarm(
            appContext,
            AlarmRequest(
                hour = action.hour,
                minute = action.minute,
                label = action.label,
                days = action.days.map { it + 1 }.toSet(),
            ),
        ).toActionResult("Couldn't set the alarm")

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

/** Hands a typed query to the separate Luma Assistant APK and maps its reply. */
interface AssistantQueryHandler {
    /** [confirmed] is `true` only on a re-dispatch after the user accepted a confirmation. */
    suspend fun query(text: String, confirmed: Boolean): ActionResult
}

/** Transport control for whatever is playing. */
interface MediaCommandHandler {
    suspend fun command(kind: com.luma.core.actions.MediaCommandKind): ActionResult
}

private fun <T> AppResult<T>.toActionResult(what: String): ActionResult = when (this) {
    is AppResult.Ok -> ActionResult.Success()
    is AppResult.Failure -> ActionResult.Failed("$what: ${error.message}")
}
