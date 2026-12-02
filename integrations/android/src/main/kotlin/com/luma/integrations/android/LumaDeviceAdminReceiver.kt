package com.luma.integrations.android

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.luma.core.common.log.LumaLog

/**
 * Luma's device admin (Phase 10), declared in this module's manifest with
 * `android:permission="android.permission.BIND_DEVICE_ADMIN"` so only the system can
 * reach it, and the `luma_device_admin` policy file that requests exactly one policy:
 * `force-lock`, the one `DevicePolicyManager.lockNow()` requires.
 *
 * Nothing else is asked for or used — no password rules, no wipe, no camera or keyguard
 * restrictions — and no callback here does anything but log: the receiver exists so the
 * system has a component to grant and revoke, and the rest of Luma reads that state
 * through [AndroidScreenLock] / the permission checker.
 */
class LumaDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        LumaLog.i(TAG, "Device admin enabled by the user")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        LumaLog.i(TAG, "Device admin withdrawn by the user; Lock now is unavailable again")
    }

    private companion object {
        const val TAG = "DeviceAdmin"
    }
}
