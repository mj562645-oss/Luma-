package com.luma.features.gestures.model

import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.permissions.PermissionId

/**
 * What a gesture may be bound to. Deliberately small: only `NORMAL`-sensitivity actions,
 * because a gesture fires without a confirmation step — so a gesture can never dial,
 * set an alarm or switch the flashlight, however the user configures it.
 *
 * @param requiredPermission what must be granted before the gesture does anything
 *   visible; the settings screen shows it and the router refuses while it is missing.
 */
data class GestureTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val action: LumaAction,
    val requiredPermission: PermissionId? = null,
)

object GestureCatalog {

    val controlCenter = GestureTarget(
        id = "control_center",
        title = "Control Center",
        subtitle = "Tiles, brightness and media volume",
        action = LumaAction.OpenSettings(SettingsDestination.CONTROL_CENTER),
    )

    val notifications = GestureTarget(
        id = "notifications",
        title = "Notifications",
        subtitle = "Luma's glass notification list",
        action = LumaAction.OpenSettings(SettingsDestination.NOTIFICATIONS),
        requiredPermission = PermissionId.NOTIFICATION_LISTENER,
    )

    val ambient = GestureTarget(
        id = "ambient",
        title = "Ambient clock",
        subtitle = "Luma's low-power clock screen",
        action = LumaAction.OpenSettings(SettingsDestination.AMBIENT),
    )

    val lumaHome = GestureTarget(
        id = "luma_home",
        title = "Luma Home",
        subtitle = "Go to the first page of Home",
        action = LumaAction.OpenSettings(SettingsDestination.LUMA_HOME),
    )

    val lumaSettings = GestureTarget(
        id = "luma_settings",
        title = "Luma settings",
        subtitle = "Open Luma's settings hub",
        action = LumaAction.OpenSettings(SettingsDestination.LUMA_SETTINGS),
    )

    /** Phase 10. Double-tap to lock: Android's `lockNow`, so only while Luma is a device admin. */
    val lockScreen = GestureTarget(
        id = "lock_screen",
        title = "Lock screen",
        subtitle = "Lock the screen now (needs device admin)",
        action = LumaAction.LockScreen,
        requiredPermission = PermissionId.DEVICE_ADMIN,
    )

    val targets: List<GestureTarget> = listOf(controlCenter, notifications, ambient, lumaHome, lumaSettings, lockScreen)

    fun byId(id: String): GestureTarget? = targets.firstOrNull { it.id == id }

    /** The target an action corresponds to, if any; unbound targets are not offered. */
    fun forAction(action: LumaAction): GestureTarget? = targets.firstOrNull { it.action == action }
}
