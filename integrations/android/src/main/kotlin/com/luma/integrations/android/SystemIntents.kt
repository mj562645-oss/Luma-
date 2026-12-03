package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.luma.core.actions.LumaIntents
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.result.AppError
import com.luma.core.common.result.AppResult
import com.luma.core.permissions.PermissionId

/**
 * System intents Luma OS opens when a privileged operation is unavailable.
 *
 * This is the honest fallback the product rules require: when Android will not let Luma
 * change something, Luma takes the user to the screen that can. It never reports the
 * setting as changed.
 */
object SystemIntents {

    /** Returns an intent for a Luma/system settings destination, or a failure when none exists. */
    fun forDestination(context: Context, destination: SettingsDestination): AppResult<Intent> {
        val intent = when (destination) {
            // Explicit to Luma's own package: another app must not be able to answer it.
            SettingsDestination.LUMA_HOME -> Intent(LumaIntents.ACTION_LUMA_HOME).setPackage(context.packageName)
            SettingsDestination.SYSTEM_HOME -> Intent(Settings.ACTION_HOME_SETTINGS)
            SettingsDestination.SYSTEM_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SettingsDestination.SYSTEM_DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SettingsDestination.SYSTEM_SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            SettingsDestination.SYSTEM_BATTERY -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            SettingsDestination.ABOUT -> Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
            // Luma's own screens are in-app routes; there is no system intent for them.
            SettingsDestination.APP_GLASS,
            SettingsDestination.APPEARANCE,
            SettingsDestination.PERMISSIONS,
            SettingsDestination.DEVICE,
            SettingsDestination.CONTROL_CENTER,
            SettingsDestination.NOTIFICATIONS,
            SettingsDestination.AMBIENT,
            SettingsDestination.KEYBOARD,
            SettingsDestination.GESTURES,
            SettingsDestination.LUMA_SETTINGS,
            SettingsDestination.LOCK_SCREEN,
            -> return AppResult.failure(
                AppError.UnsupportedCapability("No system screen for $destination"),
            )
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            AppResult.ok(intent)
        } else {
            AppResult.failure(AppError.UnsupportedCapability("No settings screen available"))
        }
    }

    /** Opens a settings destination, adding `FLAG_ACTIVITY_NEW_TASK` for non-Activity callers. */
    fun launch(context: Context, destination: SettingsDestination): AppResult<Unit> =
        forDestination(context, destination).map { intent ->
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

    /**
     * Opens the system Settings screen that can grant [permissionId] (no result awaited;
     * use [permissionScreenIntent] with an activity-result launcher when the caller wants
     * to re-read the grant afterwards).
     */
    fun openPermissionScreen(context: Context, permissionId: PermissionId): AppResult<Unit> =
        permissionScreenIntent(context, permissionId).map { intent ->
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

    /**
     * The system screen that can grant [permissionId], ready to launch, or a failure.
     *
     * Only [PermissionId]s whose [PermissionId.settingsAction] is non-null can be opened
     * this way; a runtime permission (camera, notifications) must be requested through the
     * platform dialog by the calling Activity instead, and this reports that honestly.
     * Device admin (Phase 10) is the one screen that needs extras — the admin component and
     * the explanation — so it is built by [LumaDeviceAdmin] rather than from the action alone.
     */
    fun permissionScreenIntent(context: Context, permissionId: PermissionId): AppResult<Intent> {
        val action = permissionId.settingsAction
            ?: return AppResult.failure(
                AppError.UnsupportedCapability(
                    "${permissionId.name} is granted through the runtime permission dialog",
                ),
            )

        val intent = when (permissionId) {
            PermissionId.DEVICE_ADMIN -> return runCatching { LumaDeviceAdmin.setupIntent(context) }
                .fold(
                    onSuccess = { AppResult.ok(it) },
                    onFailure = { AppResult.failure(AppError.UnsupportedCapability("This device has no device admin screen")) },
                )

            else -> Intent(action).apply {
                // The special-access screens scope themselves to a package URI where supported.
                when (permissionId) {
                    PermissionId.DISPLAY_OVER_OTHER_APPS,
                    PermissionId.WRITE_SYSTEM_SETTINGS,
                    PermissionId.IGNORE_BATTERY_OPTIMIZATIONS,
                    PermissionId.SCHEDULE_EXACT_ALARM,
                    PermissionId.PACKAGE_USAGE_STATS,
                    -> data = Uri.parse("package:${context.packageName}")

                    else -> Unit
                }
            }
        }

        val resolved = runCatching { intent.resolveActivity(context.packageManager) }.getOrNull()
        return if (resolved == null) {
            AppResult.failure(AppError.UnsupportedCapability("No settings screen for ${permissionId.name}"))
        } else {
            AppResult.ok(intent)
        }
    }
}
