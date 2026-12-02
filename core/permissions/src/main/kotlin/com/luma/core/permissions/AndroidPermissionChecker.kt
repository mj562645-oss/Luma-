package com.luma.core.permissions

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Reads the real grant state of a [PermissionId]. Implemented once, in [AndroidPermissionChecker]. */
interface PermissionChecker {
    fun check(id: PermissionId): PermissionState

    /** Checks every permission Luma knows about; used by the permissions settings screen. */
    fun checkAll(): List<PermissionState> = PermissionId.entries.map(::check)
}

/**
 * Production [PermissionChecker] using only documented Android APIs.
 *
 * Nothing here attempts to work around a denial. When a permission is unavailable the
 * answer is [PermissionStatus.UNAVAILABLE] and the corresponding UI offers the real
 * system Settings screen or nothing at all.
 */
class AndroidPermissionChecker(
    context: Context,
    /**
     * Phase 10: Luma's device-admin receiver, whose active state is what
     * [PermissionId.DEVICE_ADMIN] means. The class lives in `:integrations:android`, so the
     * composition root hands the component in; `null` (tests, or a build without it) reads
     * as not granted rather than guessing.
     */
    private val deviceAdmin: ComponentName? = null,
) : PermissionChecker {

    private val appContext: Context = context.applicationContext

    override fun check(id: PermissionId): PermissionState = when (id) {
        PermissionId.NOTIFICATION_LISTENER -> PermissionState(
            id = id,
            status = if (isNotificationListenerEnabled()) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.DISPLAY_OVER_OTHER_APPS -> PermissionState(
            id = id,
            status = if (Settings.canDrawOverlays(appContext)) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.PACKAGE_USAGE_STATS -> PermissionState(
            id = id,
            status = if (hasUsageAccess()) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.IGNORE_BATTERY_OPTIMIZATIONS -> PermissionState(
            id = id,
            status = if (isIgnoringBatteryOptimizations()) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.WRITE_SYSTEM_SETTINGS -> PermissionState(
            id = id,
            status = if (Settings.System.canWrite(appContext)) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.SCHEDULE_EXACT_ALARM -> PermissionState(
            id = id,
            status = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> PermissionStatus.UNAVAILABLE
                canScheduleExactAlarms() -> PermissionStatus.GRANTED
                else -> PermissionStatus.DENIED
            },
        )

        PermissionId.POST_NOTIFICATIONS -> PermissionState(
            id = id,
            status = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> PermissionStatus.NOT_REQUIRED
                areNotificationsEnabled() -> PermissionStatus.GRANTED
                else -> PermissionStatus.DENIED
            },
        )

        PermissionId.NOTIFICATION_POLICY_ACCESS -> PermissionState(
            id = id,
            status = if (hasNotificationPolicyAccess()) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            },
        )

        PermissionId.CAMERA -> runtimePermission(Manifest.permission.CAMERA)
        PermissionId.CALENDAR -> runtimePermission(Manifest.permission.READ_CALENDAR)

        PermissionId.DEVICE_ADMIN -> PermissionState(
            id = id,
            status = if (isDeviceAdminActive()) PermissionStatus.GRANTED else PermissionStatus.DENIED,
        )
    }

    /** `DevicePolicyManager.isAdminActive` for Luma's own receiver; the documented check. */
    private fun isDeviceAdminActive(): Boolean {
        val admin = deviceAdmin ?: return false
        val manager = appContext.getSystemService(DevicePolicyManager::class.java) ?: return false
        return runCatching { manager.isAdminActive(admin) }.getOrDefault(false)
    }

    private fun hasNotificationPolicyAccess(): Boolean {
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }

    private fun runtimePermission(permission: String): PermissionState {
        val id = PermissionId.entries.first { it.androidPermission == permission }
        val granted = ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
        return PermissionState(
            id = id,
            status = if (granted) PermissionStatus.GRANTED else PermissionStatus.DENIED,
        )
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(appContext)
        if (appContext.packageName in enabled) return true
        // Some OEMs only list the enabled ComponentName, so check the flattened form too.
        val component = ComponentName(appContext, appContext.packageName)
        return enabled.any { it == component.flattenToString() }
    }

    /**
     * Usage access is a special app access, not a runtime permission, so there is no
     * `checkSelfPermission` for it: the documented check is the `GET_USAGE_STATS` app op
     * for our own UID. `MODE_ALLOWED` is the only answer that counts.
     */
    private fun hasUsageAccess(): Boolean {
        val appOps = appContext.getSystemService(AppOpsManager::class.java) ?: return false
        return runCatching {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    appContext.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    appContext.packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = appContext.getSystemService(PowerManager::class.java) ?: return false
        return runCatching {
            powerManager.isIgnoringBatteryOptimizations(appContext.packageName)
        }.getOrDefault(false)
    }

    private fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    private fun areNotificationsEnabled(): Boolean =
        runCatching { NotificationManagerCompat.from(appContext).areNotificationsEnabled() }
            .getOrDefault(false)
}
