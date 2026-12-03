package com.luma.assistant.rules

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.result.AppError
import com.luma.core.common.result.AppResult
import com.luma.integrations.alarms.AlarmClockIntents
import com.luma.integrations.alarms.AlarmRequest

/** What the assistant did about a command, in terms the IPC contract can carry. */
sealed interface Execution {
    /** What the UI shows the user; every outcome explains itself. */
    val message: String

    data class Done(override val message: String) : Execution
    data class NeedsConfirmation(override val message: String) : Execution
    data class Refused(override val message: String) : Execution
    data class Failed(override val message: String) : Execution
}

/**
 * Performs a parsed command from the assistant's own process. Every branch either does
 * the thing through a public Android API or says exactly why it cannot — there is no
 * branch that reports success without the system having accepted the request.
 */
class AssistantExecutor(private val context: Context) {

    fun execute(command: ParsedCommand, confirmed: Boolean): Execution = when (command) {
        is ParsedCommand.Flashlight -> flashlight(command.on)
        is ParsedCommand.Alarm -> alarm(command)
        is ParsedCommand.OpenSettings -> openSettings(command.destination)
        is ParsedCommand.Dial -> dial(command.number, confirmed)
        is ParsedCommand.LaunchApp -> launchApp(command.appName)
        ParsedCommand.Help -> Execution.Done(AssistantGrammar.helpText())
        is ParsedCommand.Unknown -> Execution.Refused("I can't do that yet. " + AssistantGrammar.helpText())
    }

    /** Typed requests from the contract (as opposed to a parsed query). */
    fun executeAction(action: LumaAction, confirmed: Boolean): Execution = when (action) {
        is LumaAction.LaunchApp -> launchPackage(action.packageName)
        is LumaAction.OpenSettings -> openSettings(action.destination)
        is LumaAction.CreateAlarm -> alarm(ParsedCommand.Alarm(action.hour, action.minute, action.label))
        is LumaAction.OpenDialer -> dial(action.number, confirmed)
        is LumaAction.SetFlashlight -> flashlight(action.enabled)
        // These need Luma OS's own state (rendering profile, glass material, media sessions);
        // the assistant has none of it and does not pretend otherwise.
        else -> Execution.Refused("${action::class.simpleName} is handled by Luma OS itself, not by the assistant")
    }

    private fun flashlight(on: Boolean): Execution {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return Execution.Refused("Allow Camera for Luma Assistant to switch the flashlight — open Luma Assistant and tap “Allow flashlight control”")
        }
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return Execution.Failed("This device has no camera service")
        // The first camera that reports a flash unit; phones without one are refused, not guessed at.
        val flashCameraId = runCatching {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        if (flashCameraId == null) return Execution.Refused("This device has no flashlight")
        return runCatching {
            manager.setTorchMode(flashCameraId, on)
            Execution.Done(if (on) "Flashlight on" else "Flashlight off")
        }.getOrElse { Execution.Failed("The system refused to change the flashlight: ${it.message}") }
    }

    private fun alarm(command: ParsedCommand.Alarm): Execution {
        val result = AlarmClockIntents.setAlarm(context, AlarmRequest(command.hour, command.minute, command.label))
        return when (result) {
            is AppResult.Ok -> Execution.Done("Alarm set for %02d:%02d — confirm it in your clock app".format(command.hour, command.minute))
            is AppResult.Failure -> Execution.Failed(describe(result.error))
        }
    }

    private fun openSettings(destination: SettingsDestination): Execution {
        val intent = systemSettingsIntent(destination)
            ?: return Execution.Refused("“${destination.name}” is a Luma OS screen; open it from Luma, not from the assistant")
        if (runCatching { intent.resolveActivity(context.packageManager) == null }.getOrDefault(true)) {
            return Execution.Refused("This device has no ${destination.name.lowercase().replace('_', ' ')} settings screen")
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Execution.Done("Opened ${destination.name.lowercase().replace('_', ' ')} settings")
        }.getOrElse { Execution.Failed("Couldn't open the settings screen") }
    }

    private fun dial(number: String, confirmed: Boolean): Execution {
        if (!confirmed) return Execution.NeedsConfirmation("Call $number?")
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Execution.Done("Opening the dialer with $number")
        }.getOrElse { Execution.Failed("No dialer on this device") }
    }

    private fun launchApp(appName: String): Execution {
        val matches = installedLaunchableApps().filter { label -> label.second.equals(appName, ignoreCase = true) || label.second.startsWith(appName, ignoreCase = true) }
        val packages = matches.map { it.first }.distinct()
        return when (packages.size) {
            0 -> Execution.Refused("No installed app is named “$appName”")
            1 -> launchPackage(packages.single())
            else -> Execution.Refused("Several apps are named like “$appName”: " + matches.map { it.second }.distinct().take(4).joinToString(", "))
        }
    }

    private fun launchPackage(packageName: String): Execution {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Execution.Refused("That app has no launchable screen")
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Execution.Done("Opened ${appLabel(packageName) ?: packageName}")
        }.getOrElse { Execution.Failed("Couldn't open $packageName") }
    }

    private fun installedLaunchableApps(): List<Pair<String, String>> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            context.packageManager.queryIntentActivities(intent, 0)
                .map { resolveInfo -> resolveInfo.activityInfo.applicationInfo }
                .filter { it.packageName != context.packageName }
                .mapNotNull { info ->
                    runCatching { info.packageName to context.packageManager.getApplicationLabel(info).toString() }.getOrNull()
                }
        }.getOrDefault(emptyList())
    }

    private fun appLabel(packageName: String): String? = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrNull()

    private fun describe(error: AppError): String = when (error) {
        is AppError.PermissionDenied -> "Luma Assistant is not allowed to set alarms on this device"
        is AppError.UnsupportedCapability -> "No app on this device handles alarms"
        is AppError.InvalidInput -> error.message
        else -> error.message
    }

    /** Only screens the assistant can open from its own process; Luma's in-app screens return `null`. */
    private fun systemSettingsIntent(destination: SettingsDestination): Intent? = when (destination) {
        SettingsDestination.SYSTEM_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        SettingsDestination.SYSTEM_DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        SettingsDestination.SYSTEM_SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
        SettingsDestination.SYSTEM_BATTERY -> Intent(if (Build.VERSION.SDK_INT >= 26) Settings.ACTION_BATTERY_SAVER_SETTINGS else Settings.ACTION_SETTINGS)
        SettingsDestination.SYSTEM_HOME -> Intent(Settings.ACTION_HOME_SETTINGS)
        SettingsDestination.ABOUT -> Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        SettingsDestination.DEVICE -> Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        else -> null
    }
}
