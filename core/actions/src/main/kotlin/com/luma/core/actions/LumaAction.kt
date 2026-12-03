package com.luma.core.actions

/**
 * The closed set of things Luma OS is allowed to do on behalf of a caller.
 *
 * A sealed interface is the allowlist: an action that is not a subtype of
 * [LumaAction] cannot be constructed, so "arbitrary command execution" is not
 * expressible. Both the Luma UI and the Luma Assistant IPC contract dispatch through
 * these types.
 */
sealed interface LumaAction {

    /** Launch an installed application by package name. */
    data class LaunchApp(val packageName: String) : LumaAction

    /** Open a Luma settings destination or a system Settings screen. */
    data class OpenSettings(val destination: SettingsDestination) : LumaAction

    /** Apply a glass tuning change (assistant customisation commands). */
    data class UpdateAppGlass(val patch: GlassPatch) : LumaAction

    /** Switch the rendering profile. */
    data class SetRenderingProfile(val profileName: String) : LumaAction

    /** Create an alarm through the system alarm clock contract. */
    data class CreateAlarm(val label: String?, val hour: Int, val minute: Int, val days: Set<Int>) : LumaAction

    /** Open the dialer with a number; never places a call directly. */
    data class OpenDialer(val number: String) : LumaAction

    /** Transport control for the current media session. */
    data class MediaCommand(val command: MediaCommandKind) : LumaAction

    /** Toggle the flashlight LED (needs camera permission on most devices). */
    data class SetFlashlight(val enabled: Boolean) : LumaAction

    /**
     * Lock the screen now (Phase 10). Android lets an app do this only as an active
     * device admin (`DevicePolicyManager.lockNow`); the dispatcher refuses honestly when
     * the user has not made Luma one. Locking harms nothing — the user unlocks — so it is
     * `NORMAL`: a Home gesture must be able to fire it without a confirmation step.
     */
    data object LockScreen : LumaAction

    /** Free-form assistant text; only ever handled by the assistant process. */
    data class AssistantQuery(val text: String) : LumaAction
}

/** Settings destinations Luma can open without special privileges. */
enum class SettingsDestination {
    APP_GLASS,
    APPEARANCE,
    PERMISSIONS,
    DEVICE,
    ABOUT,
    /** Luma's own launcher activity (a separate HOME activity, not an in-app route). */
    LUMA_HOME,
    SYSTEM_SETTINGS,
    /** The system screen for choosing the default Home app. */
    SYSTEM_HOME,
    /** Luma's Control Center sheet (Phase 5). */
    CONTROL_CENTER,
    /** Luma's notification list (Phase 5); needs notification access to show anything. */
    NOTIFICATIONS,
    /** Luma's ambient clock screen (Phase 5). */
    AMBIENT,
    /** Luma's keyboard settings (Phase 5); the keyboard itself is enabled in system Settings. */
    KEYBOARD,
    /** Luma's gesture settings (Phase 5). */
    GESTURES,
    /** Luma's lock screen page (Phase 10): screen-lock status, Lock now (device admin), Ambient over the lock screen. */
    LOCK_SCREEN,
    /** Luma's own settings hub — the Phase 5 surfaces and their entry points. */
    LUMA_SETTINGS,
    SYSTEM_DISPLAY,
    SYSTEM_SOUND,
    SYSTEM_BATTERY,
}

/**
 * Gestures Luma's Home can recognise. Only the ones the launcher can see without
 * ambiguity: vertical swipes and double taps (horizontal swipes change pages, and
 * Android keeps the system gestures at the screen edges).
 */
enum class GestureKind(val id: String) {
    SWIPE_UP("swipe_up"),
    SWIPE_DOWN("swipe_down"),
    DOUBLE_TAP("double_tap");

    companion object {
        fun fromId(id: String): GestureKind? = entries.firstOrNull { it.id == id }
    }
}

/** One dial of a [LumaAction.UpdateAppGlass] change. */
data class GlassPatch(
    val intensity: Float? = null,
    val blur: Float? = null,
    val transparency: Float? = null,
    val refraction: Float? = null,
    val edgeHighlights: Float? = null,
    val dynamicTint: Float? = null,
    val enabled: Boolean? = null,
) {
    val isEmpty: Boolean
        get() = intensity == null && blur == null && transparency == null && refraction == null &&
            edgeHighlights == null && dynamicTint == null && enabled == null
}

enum class MediaCommandKind { PLAY, PAUSE, TOGGLE, NEXT, PREVIOUS }

/**
 * Outcome of dispatching an action.
 *
 * [RequiresConfirmation] is returned for anything [ActionSensitivity.SENSITIVE]; the
 * caller must show a confirmation UI and re-dispatch with [confirmed] set.
 */
sealed interface ActionResult {
    data class Success(val message: String? = null) : ActionResult
    data class Rejected(val reason: String) : ActionResult
    data class Failed(val reason: String) : ActionResult
    data object RequiresConfirmation : ActionResult
}

/** How much trust an action needs before it may run. */
enum class ActionSensitivity {
    /** Safe to run with no prompt. */
    NORMAL,

    /** Must be confirmed by the user before it runs. */
    SENSITIVE,
}

/**
 * Allowlist + sensitivity policy, shared by the UI and the assistant contract.
 *
 * Pure and total: every [LumaAction] has a defined sensitivity, and an unknown profile
 * name is rejected rather than guessed at.
 */
object ActionPolicy {

    fun sensitivityOf(action: LumaAction): ActionSensitivity = when (action) {
        is LumaAction.LaunchApp,
        is LumaAction.OpenSettings,
        is LumaAction.MediaCommand,
        is LumaAction.AssistantQuery,
        is LumaAction.LockScreen,
        -> ActionSensitivity.NORMAL

        is LumaAction.UpdateAppGlass,
        is LumaAction.SetRenderingProfile,
        -> ActionSensitivity.NORMAL

        // Alarms, dialling and the flashlight change the world outside Luma's own UI.
        is LumaAction.CreateAlarm,
        is LumaAction.OpenDialer,
        is LumaAction.SetFlashlight,
        -> ActionSensitivity.SENSITIVE
    }

    /**
     * Validates an action's payload before dispatch.
     *
     * @return `null` when the payload is well-formed, otherwise a human readable reason
     */
    fun validate(action: LumaAction): String? = when (action) {
        is LumaAction.LaunchApp ->
            if (action.packageName.isBlank()) "Package name is empty" else null

        is LumaAction.UpdateAppGlass ->
            if (action.patch.isEmpty) "No glass values supplied" else null

        is LumaAction.SetRenderingProfile ->
            if (action.profileName.isBlank()) "Profile name is empty" else null

        is LumaAction.CreateAlarm -> when {
            action.hour !in 0..23 -> "Hour must be between 0 and 23"
            action.minute !in 0..59 -> "Minute must be between 0 and 59"
            action.days.any { it !in 1..7 } -> "Days must be ISO days between 1 and 7"
            else -> null
        }

        is LumaAction.OpenDialer ->
            if (action.number.isBlank()) "Number is empty" else null

        is LumaAction.AssistantQuery ->
            if (action.text.isBlank()) "Query is empty" else null

        else -> null
    }

    /**
     * Decides whether [action] may run given the caller's [confirmed] flag.
     *
     * The confirmation rule is enforced here rather than in the UI so that every entry
     * point (Luma UI, assistant IPC, future widgets) behaves identically.
     */
    fun authorise(action: LumaAction, confirmed: Boolean): ActionResult {
        validate(action)?.let { return ActionResult.Rejected(it) }
        val needsConfirmation = sensitivityOf(action) == ActionSensitivity.SENSITIVE
        return when {
            needsConfirmation && !confirmed -> ActionResult.RequiresConfirmation
            else -> ActionResult.Success()
        }
    }
}

/** Executes an [LumaAction]. Implemented by the platform integration layer. */
interface ActionDispatcher {
    suspend fun dispatch(action: LumaAction, confirmed: Boolean = false): ActionResult
}
