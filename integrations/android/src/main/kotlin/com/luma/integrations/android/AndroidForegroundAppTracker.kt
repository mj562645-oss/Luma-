package com.luma.integrations.android

import android.annotation.SuppressLint
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.layer.ForegroundApp
import com.luma.core.glass.layer.ForegroundAppTracker
import com.luma.core.glass.layer.ForegroundEvent
import com.luma.core.glass.layer.ForegroundEventReducer
import kotlinx.coroutines.withContext

/**
 * Production [ForegroundAppTracker] backed by Usage Stats — the only documented way an
 * ordinary app can learn which app is in front.
 *
 * It needs the user's Usage access; without it the platform throws a `SecurityException`,
 * which this catches and reports as "unknown". Only event types and package names are
 * read: never event details, never what happens inside the other app, and nothing is
 * kept beyond the short window [ForegroundEventReducer] looks at.
 */
class AndroidForegroundAppTracker(
    context: Context,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ForegroundAppTracker {

    private val appContext: Context = context.applicationContext

    @SuppressLint("MissingPermission") // Usage access is a special app access granted in Settings, not a runtime
    // permission lint can see granted; without it queryEvents throws SecurityException, caught below.
    override suspend fun foregroundApp(): ForegroundApp? = withContext(dispatchers.io) {
        val usageStats = appContext.getSystemService(UsageStatsManager::class.java)
            ?: return@withContext null
        val now = nowMillis()
        val events = runCatching {
            // NOT queryEventsForSelf(): that returns only *our own* package's events.
            val usageEvents: UsageEvents = usageStats.queryEvents(now - WINDOW_MILLIS, now)
            toForegroundEvents(usageEvents)
        }.onFailure {
            LumaLog.d(TAG, "Usage events unavailable (no Usage access?) — foreground unknown")
        }.getOrDefault(emptyList())

        val packageName = ForegroundEventReducer.latestForegroundPackage(events, now)
            ?: return@withContext null
        ForegroundApp(packageName = packageName, label = labelOf(packageName))
    }

    private fun toForegroundEvents(usageEvents: UsageEvents): List<ForegroundEvent> {
        val result = ArrayList<ForegroundEvent>(16)
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent() && usageEvents.getNextEvent(event)) {
            // API 29+ reports ACTIVITY_RESUMED; older releases report MOVE_TO_FOREGROUND.
            // Both are compile-time constants, so no version guard is needed to compare.
            val isForeground = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            if (isForeground) {
                result += ForegroundEvent(
                    packageName = event.packageName ?: continue,
                    timestampMillis = event.timeStamp,
                    isForeground = true,
                )
            }
        }
        return result
    }

    private fun labelOf(packageName: String): String = runCatching {
        packageManager.getApplicationLabel(
            packageManager.getApplicationInfo(packageName, 0),
        ).toString()
    }.getOrDefault(packageName)

    private val packageManager: PackageManager get() = appContext.packageManager

    private companion object {
        const val TAG = "ForegroundApp"
        const val WINDOW_MILLIS = 15_000L
    }
}
