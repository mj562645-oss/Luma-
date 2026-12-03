package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager

/** What the ambient screen and the battery widget show about the battery. */
data class BatterySummary(
    /** 0..100 */
    val level: Int,
    val isCharging: Boolean,
    val isPowerSaveMode: Boolean,
)

/**
 * Reads the battery from `ACTION_BATTERY_CHANGED` — a sticky broadcast, so the answer is
 * immediate and needs no receiver to be registered. Public API, no permission.
 */
object BatteryStatus {
    fun read(context: Context): BatterySummary? {
        val intent: Intent? = runCatching {
            context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level < 0 || scale <= 0) return null
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val power = context.applicationContext.getSystemService(PowerManager::class.java)
        return BatterySummary(
            level = (level * 100 / scale),
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            isPowerSaveMode = power?.isPowerSaveMode == true,
        )
    }
}
