package com.luma.integrations.android

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.KeyguardManager
import android.os.Build
import android.provider.Settings
import com.luma.core.common.log.LumaLog

/**
 * What Luma may do about the lock screen on this device — through public APIs only.
 *
 * An ordinary app cannot replace Android's lock screen, and nothing here pretends to:
 * there is no keyguard hook for third-party apps and Luma never claims one. What Android
 * does allow is (1) locking the device, as an active device admin, and (2) showing an
 * activity on top of the keyguard (`Activity.setShowWhenLocked`, Android 8.1+). Both are
 * the system's own doors: the user opens each one (the "Activate device admin" screen),
 * and the system keeps enforcing the lock underneath.
 */
interface ScreenLock {

    /** Whether the user has set a PIN, pattern or password (`KeyguardManager.isDeviceSecure`). */
    fun isDeviceSecure(): Boolean

    /** Whether Luma is an active device admin — the only state in which Android lets it lock the screen. */
    fun canLockNow(): Boolean

    /**
     * Locks the screen now through `DevicePolicyManager.lockNow()`. `false` when Android
     * refused (Luma is not an active admin, or the device has no device-admin feature).
     * With no screen lock set, Android puts the device to sleep instead of locking it.
     */
    fun lockNow(): Boolean

    /** The system screen that lets the user make Luma a device admin; `null` when the device has none. */
    fun adminSetupIntent(): Intent?

    /** Whether this Android version can keep an activity visible over the keyguard (8.1+). */
    fun canShowOverLockScreen(): Boolean
}

/**
 * The device-admin component the merged manifest declares (`LumaDeviceAdminReceiver` with
 * the `luma_device_admin` policy file: `force-lock` only). One place knows its name, so
 * the permission checker, the Control Center tile and the settings page agree.
 */
object LumaDeviceAdmin {

    /** Shown by the system on its activation screen, under the policy list. */
    const val EXPLANATION: String =
        "Lets Luma lock the screen from its Control Center or a Home gesture. Luma uses the " +
            "lock-the-screen policy only — no password rules, no wiping, no encryption changes. " +
            "You can withdraw this any time in Settings → Security → Device admin apps."

    fun component(context: Context): ComponentName = ComponentName(context, LumaDeviceAdminReceiver::class.java)

    /**
     * `DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN` with the two extras the system reads:
     * the admin component and the explanation. The system's own screen asks the user.
     * No `FLAG_ACTIVITY_NEW_TASK`: callers that need it (non-Activity contexts) add it.
     */
    fun setupIntent(context: Context): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, EXPLANATION)
}

/** Production [ScreenLock] over `KeyguardManager` and `DevicePolicyManager`. */
class AndroidScreenLock(context: Context) : ScreenLock {

    private val appContext: Context = context.applicationContext
    private val keyguard: KeyguardManager? = appContext.getSystemService(KeyguardManager::class.java)
    private val policy: DevicePolicyManager? = appContext.getSystemService(DevicePolicyManager::class.java)
    private val admin: ComponentName = LumaDeviceAdmin.component(appContext)

    override fun isDeviceSecure(): Boolean =
        runCatching { keyguard?.isDeviceSecure == true }.getOrDefault(false)

    override fun canLockNow(): Boolean = runCatching { policy?.isAdminActive(admin) == true }.getOrDefault(false)

    override fun lockNow(): Boolean {
        val manager = policy ?: return false
        if (!canLockNow()) return false
        // Needs the force-lock policy, which the receiver's XML requests; without it the
        // system throws — reported as a refusal, never as success.
        return runCatching {
            manager.lockNow()
            true
        }.getOrElse { error ->
            LumaLog.w(TAG, "lockNow refused: ${error.message}")
            false
        }
    }

    override fun adminSetupIntent(): Intent? {
        if (policy == null) return null
        val intent = LumaDeviceAdmin.setupIntent(appContext)
        return if (runCatching { intent.resolveActivity(appContext.packageManager) }.getOrNull() == null) null else intent
    }

    override fun canShowOverLockScreen(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1

    private companion object {
        const val TAG = "ScreenLock"
    }
}

/** `Settings.ACTION_SECURITY_SETTINGS`: where a PIN, pattern or password is set. Resolved or `null`. */
fun securitySettingsIntent(context: Context): Intent? {
    val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
    return if (runCatching { intent.resolveActivity(context.packageManager) }.getOrNull() == null) null else intent
}
