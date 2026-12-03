package com.luma.integrations.alarms

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.luma.core.common.result.AppResult
import com.luma.core.common.result.AppError

/** What Android lets this app do with timed wake-ups right now. */
enum class ExactAlarmCapability(val userFacing: String) {
    /** `setExact`-family calls are honoured. */
    EXACT_ALLOWED("Alarms fire at the requested minute"),

    /** Only inexact alarms: Android may move them by minutes — in battery saver, by more. */
    INEXACT_ONLY("Android may delay scheduled changes by a few minutes"),
}

/** The decision, split from Android so it is a unit test rather than a device. */
object ExactAlarmPolicy {
    /**
     * Before Android 12 (API 31) exact alarms need no special access. From 12 on, the
     * user grants "Alarms & reminders" per app; a fresh install of an app from the Play
     * Store does not have it. Battery saver never changes this flag — it only widens
     * the window for inexact alarms — so it is not consulted here.
     */
    fun decide(sdkInt: Int, systemAllowsExact: Boolean): ExactAlarmCapability =
        if (sdkInt < Build.VERSION_CODES.S || systemAllowsExact) ExactAlarmCapability.EXACT_ALLOWED else ExactAlarmCapability.INEXACT_ONLY
}

/** Reads the live capability and opens the screen where the user can change it. */
class ExactAlarmAccess(private val context: Context) {

    fun capability(): ExactAlarmCapability {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ExactAlarmCapability.INEXACT_ONLY
        val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { manager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        return ExactAlarmPolicy.decide(Build.VERSION.SDK_INT, allowed)
    }

    /** Android 12+ only; `null` where exact alarms are either always allowed or never grantable. */
    fun requestAccessIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) else null

    fun requestAccess(): AppResult<Unit> {
        val intent = requestAccessIntent() ?: return AppResult.unsupported("This Android version has no exact-alarm access screen")
        if (runCatching { intent.resolveActivity(context.packageManager) == null }.getOrDefault(true)) {
            return AppResult.failure(AppError.UnsupportedCapability("No settings screen for exact alarms on this device"))
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AppResult.ok(Unit)
        }.getOrElse { AppResult.failure(AppError.UnsupportedCapability("Couldn't open the exact-alarm settings screen")) }
    }
}
