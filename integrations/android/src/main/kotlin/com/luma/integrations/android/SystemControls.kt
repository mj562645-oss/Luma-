package com.luma.integrations.android

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.luma.core.common.log.LumaLog
import com.luma.core.common.result.AppError
import com.luma.core.common.result.AppResult
import com.luma.core.permissions.PermissionChecker
import com.luma.core.permissions.PermissionId

/** The quick settings Luma's Control Center offers. `LOCK_SCREEN` (Phase 10) is the one button among switches. */
enum class ControlKind { WIFI, BLUETOOTH, AIRPLANE_MODE, FLASHLIGHT, BATTERY_SAVER, AUTO_ROTATE, DO_NOT_DISTURB, LOCK_SCREEN }

/**
 * What Luma may do with a quick setting on this device. Nothing here guesses: when
 * Android will not let an app flip the switch, the control says so and points at the
 * real Settings screen instead of pretending the toggle worked.
 */
enum class ControlCapability {
    /** Luma can switch it; the tile reflects the real state. */
    TOGGLE,

    /** Android keeps the switch; the tile shows the state (when readable) and opens Settings. */
    SETTINGS_ONLY,

    /** The device cannot do this at all (e.g. no flash unit). */
    UNAVAILABLE,

    /**
     * A button, not a switch (Lock screen): tapping performs the action once; there is no
     * on/off state to show. Needs whatever [ControlState.needsPermission] names first.
     */
    MOMENTARY,
}

/** One quick setting as the tile shows it. `isOn` is `null` when the device will not tell us. */
data class ControlState(
    val kind: ControlKind,
    val capability: ControlCapability,
    val isOn: Boolean?,
    /** A permission the user has to grant before Luma can toggle it; `null` otherwise. */
    val needsPermission: PermissionId? = null,
    /** The system screen/panel the tile opens when Luma cannot toggle (SETTINGS_ONLY). */
    val settingsAction: String? = null,
    /** Why it is unavailable, when [capability] is [ControlCapability.UNAVAILABLE]. */
    val unavailableReason: String? = null,
)

/** What happened when the user tapped a tile. */
sealed interface ControlOutcome {
    /** The switch was flipped; re-read to show the new state. */
    data object Toggled : ControlOutcome

    /** Android needs a permission first; the UI asks for it or opens its Settings screen. */
    data class NeedsPermission(val permission: PermissionId) : ControlOutcome

    /** Luma may not flip this one: open the system screen that can. */
    data class OpenSettings(val action: String) : ControlOutcome

    /** A momentary action (Lock screen) ran: the device accepted it. */
    data object Performed : ControlOutcome

    data class Unavailable(val reason: String) : ControlOutcome
}

/**
 * Reads and (where Android allows) changes the device's quick settings.
 *
 * Every member is cheap enough for the main thread (binder calls with cached values), so
 * the Control Center can re-read after each tap. Everything is public API; deprecated
 * Wi-Fi/Bluetooth toggles are used only on the releases where they still work.
 */
interface SystemControls {
    fun read(kind: ControlKind): ControlState

    /** `null` when the device will not report it. */
    fun readAll(): Map<ControlKind, ControlState>

    fun set(kind: ControlKind, enabled: Boolean): ControlOutcome

    /** Screen brightness as 0..1, or `null` when unreadable. */
    fun brightness(): Float?

    fun setBrightness(fraction: Float): ControlOutcome

    /** Media stream volume as 0..1. */
    fun mediaVolume(): Float

    fun setMediaVolume(fraction: Float)

    /** Whether the user has granted "Modify system settings" (brightness, auto-rotate). */
    fun canChangeSystemSettings(): Boolean
}

/**
 * Production [SystemControls] over `WifiManager`, `BluetoothAdapter`, `CameraManager`
 * (torch), `PowerManager`, `NotificationManager`, `AudioManager` and `Settings.System`.
 */
class AndroidSystemControls(
    context: Context,
    private val permissions: PermissionChecker,
    /** Phase 10: powers the Lock tile; `null` → the tile says the device cannot lock. */
    private val screenLock: ScreenLock? = null,
) : SystemControls {

    private val appContext: Context = context.applicationContext
    private val wifi: WifiManager? = appContext.applicationContext.getSystemService(WifiManager::class.java)
    private val cameras: CameraManager? = appContext.getSystemService(CameraManager::class.java)
    private val power: PowerManager? = appContext.getSystemService(PowerManager::class.java)
    private val notifications: NotificationManager? = appContext.getSystemService(NotificationManager::class.java)
    private val audio: AudioManager? = appContext.getSystemService(AudioManager::class.java)

    @Volatile
    private var torchOn: Boolean = false

    @Volatile
    private var torchWatched = false

    override fun read(kind: ControlKind): ControlState = when (kind) {
        ControlKind.WIFI -> ControlState(
            kind = kind,
            capability = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) ControlCapability.TOGGLE else ControlCapability.SETTINGS_ONLY,
            isOn = runCatching { wifi?.isWifiEnabled }.getOrNull(),
            settingsAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            },
        )

        ControlKind.BLUETOOTH -> ControlState(
            kind = kind,
            capability = ControlCapability.SETTINGS_ONLY,
            // Android 12+ hides the adapter state behind a runtime permission Luma does not ask for.
            isOn = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) bluetoothOn() else null,
            // Settings.Panel has no Bluetooth panel; the full settings screen is the public route.
            settingsAction = Settings.ACTION_BLUETOOTH_SETTINGS,
        )

        ControlKind.AIRPLANE_MODE -> ControlState(
            kind = kind,
            capability = ControlCapability.SETTINGS_ONLY,
            isOn = Settings.Global.getInt(appContext.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            settingsAction = Settings.ACTION_AIRPLANE_MODE_SETTINGS,
        )

        ControlKind.FLASHLIGHT -> {
            watchTorch()
            ControlState(
                kind = kind,
                capability = ControlCapability.TOGGLE,
                isOn = torchOn,
                needsPermission = if (permissions.check(PermissionId.CAMERA).isGranted) null else PermissionId.CAMERA,
            )
        }

        ControlKind.BATTERY_SAVER -> ControlState(
            kind = kind,
            capability = ControlCapability.SETTINGS_ONLY,
            isOn = power?.isPowerSaveMode,
            settingsAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
        )

        ControlKind.AUTO_ROTATE -> ControlState(
            kind = kind,
            capability = ControlCapability.TOGGLE,
            isOn = Settings.System.getInt(appContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1,
            needsPermission = if (Settings.System.canWrite(appContext)) null else PermissionId.WRITE_SYSTEM_SETTINGS,
            settingsAction = Settings.ACTION_DISPLAY_SETTINGS,
        )

        ControlKind.DO_NOT_DISTURB -> ControlState(
            kind = kind,
            capability = ControlCapability.TOGGLE,
            isOn = dndOn(),
            needsPermission = if (hasDndAccess()) null else PermissionId.NOTIFICATION_POLICY_ACCESS,
            settingsAction = Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
        )

        // A button, not a switch: no state to show. Until the user makes Luma a device
        // admin the tile asks for that (the system's activation screen) instead of locking.
        ControlKind.LOCK_SCREEN -> {
            val lock = screenLock
            ControlState(
                kind = kind,
                capability = if (lock == null) ControlCapability.UNAVAILABLE else ControlCapability.MOMENTARY,
                isOn = null,
                needsPermission = if (lock != null && !lock.canLockNow()) PermissionId.DEVICE_ADMIN else null,
                unavailableReason = if (lock == null) "This device cannot lock from an app" else null,
            )
        }
    }

    override fun readAll(): Map<ControlKind, ControlState> = ControlKind.entries.associateWith(::read)

    override fun set(kind: ControlKind, enabled: Boolean): ControlOutcome {
        return when (kind) {
            ControlKind.WIFI -> if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                val manager = wifi ?: return ControlOutcome.Unavailable("This device has no Wi-Fi")
                @Suppress("DEPRECATION")
                val changed = runCatching { manager.setWifiEnabled(enabled) }.getOrDefault(false)
                if (changed) ControlOutcome.Toggled else ControlOutcome.OpenSettings(Settings.ACTION_WIFI_SETTINGS)
            } else {
                ControlOutcome.OpenSettings(Settings.Panel.ACTION_WIFI)
            }

            ControlKind.BLUETOOTH -> ControlOutcome.OpenSettings(Settings.ACTION_BLUETOOTH_SETTINGS)

            ControlKind.AIRPLANE_MODE -> ControlOutcome.OpenSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)

            ControlKind.FLASHLIGHT -> {
                val manager = cameras ?: return ControlOutcome.Unavailable("This device has no camera service")
                if (!permissions.check(PermissionId.CAMERA).isGranted) return ControlOutcome.NeedsPermission(PermissionId.CAMERA)
                val cameraId = flashCameraId(manager) ?: return ControlOutcome.Unavailable("This device has no flash")
                runCatching { manager.setTorchMode(cameraId, enabled) }
                    .fold(
                        onSuccess = { ControlOutcome.Toggled },
                        onFailure = { error ->
                            LumaLog.w(TAG, "Torch refused: ${error.message}")
                            ControlOutcome.Unavailable("Android refused to switch the flashlight")
                        },
                    )
            }

            ControlKind.BATTERY_SAVER -> ControlOutcome.OpenSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)

            ControlKind.AUTO_ROTATE -> {
                if (!Settings.System.canWrite(appContext)) return ControlOutcome.NeedsPermission(PermissionId.WRITE_SYSTEM_SETTINGS)
                val ok = runCatching {
                    Settings.System.putInt(appContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (enabled) 1 else 0)
                }.isSuccess
                if (ok) ControlOutcome.Toggled else ControlOutcome.OpenSettings(Settings.ACTION_DISPLAY_SETTINGS)
            }

            ControlKind.DO_NOT_DISTURB -> {
                val manager = notifications ?: return ControlOutcome.Unavailable("This device has no notification manager")
                if (!hasDndAccess()) return ControlOutcome.NeedsPermission(PermissionId.NOTIFICATION_POLICY_ACCESS)
                val ok = runCatching {
                    manager.setInterruptionFilter(if (enabled) NotificationManager.INTERRUPTION_FILTER_NONE else NotificationManager.INTERRUPTION_FILTER_ALL)
                }.isSuccess
                if (ok) ControlOutcome.Toggled else ControlOutcome.OpenSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            }

            ControlKind.LOCK_SCREEN -> {
                val lock = screenLock ?: return ControlOutcome.Unavailable("This device cannot lock from an app")
                if (!lock.canLockNow()) return ControlOutcome.NeedsPermission(PermissionId.DEVICE_ADMIN)
                // The screen goes off on success; a refusal is Android's answer, reported as such.
                if (lock.lockNow()) ControlOutcome.Performed else ControlOutcome.Unavailable("Android refused to lock the screen")
            }
        }
    }

    override fun brightness(): Float? {
        val raw = Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
        return if (raw < 0) null else (raw.toFloat() / 255f).coerceIn(0f, 1f)
    }

    override fun setBrightness(fraction: Float): ControlOutcome {
        if (!Settings.System.canWrite(appContext)) return ControlOutcome.NeedsPermission(PermissionId.WRITE_SYSTEM_SETTINGS)
        val level = (fraction.coerceIn(0f, 1f) * 255f).toInt()
        // Leaving auto-brightness on would make the value Luma wrote meaningless.
        val ok = runCatching {
            Settings.System.putInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
            Settings.System.putInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
        }.isSuccess
        return if (ok) ControlOutcome.Toggled else ControlOutcome.OpenSettings(Settings.ACTION_DISPLAY_SETTINGS)
    }

    override fun canChangeSystemSettings(): Boolean = Settings.System.canWrite(appContext)

    override fun mediaVolume(): Float {
        val manager = audio ?: return 0f
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return if (max <= 0) 0f else manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    override fun setMediaVolume(fraction: Float) {
        val manager = audio ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val level = (fraction.coerceIn(0f, 1f) * max).toInt()
        runCatching { manager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0) }
            .onFailure { LumaLog.w(TAG, "Media volume refused: ${it.message}") }
    }

    private fun bluetoothOn(): Boolean? = runCatching {
        @Suppress("DEPRECATION")
        android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled
    }.getOrNull()

    private fun dndOn(): Boolean? {
        val manager = notifications ?: return null
        val filter = runCatching { manager.currentInterruptionFilter }.getOrDefault(NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
        return when (filter) {
            NotificationManager.INTERRUPTION_FILTER_ALL,
            NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            -> false
            else -> true
        }
    }

    private fun hasDndAccess(): Boolean {
        val manager = notifications ?: return false
        return runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }

    /**
     * The camera whose flash the torch toggles: the first one reporting a flash unit. Without the
     * Camera permission Android may hide the answer, so the first camera is assumed rather than
     * disabling the tile wrongly — the toggle itself reports the real outcome.
     */
    private fun flashCameraId(manager: CameraManager): String? = runCatching {
        manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: manager.cameraIdList.firstOrNull()
    }.getOrNull()

    private fun watchTorch() {
        if (torchWatched) return
        val manager = cameras ?: return
        torchWatched = runCatching {
            manager.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    torchOn = enabled
                }
            }, null)
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val TAG = "SystemControls"
    }
}

/** Opens the system screen a [ControlOutcome.OpenSettings] names. */
object ControlIntents {
    fun launch(context: Context, action: String): AppResult<Unit> {
        val intent = runCatching { Intent(action) }.getOrElse { return AppResult.failure(AppError.UnsupportedCapability("No screen for $action")) }
        val resolved = runCatching { intent.resolveActivity(context.packageManager) }.getOrNull()
            ?: return AppResult.failure(AppError.UnsupportedCapability("No screen for $action"))
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AppResult.ok(Unit)
        }.getOrElse { AppResult.failure(AppError.Io("Could not open the system screen", it)) }
    }
}
