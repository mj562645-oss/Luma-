package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.layer.GlassLayerContract
import com.luma.core.glass.layer.InstalledAppInfo
import kotlinx.coroutines.withContext

/**
 * Scans installed applications and classifies them through [GlassLayerContract].
 *
 * The support tiers and the [InstalledAppInfo] record live in `:core:glass-layer` so the
 * overlay integration and the settings UI can share them without depending on Android.
 */
interface AppCompatibilityScanner {
    /** Returns launchable + non-launchable apps, sorted by label. Never throws. */
    suspend fun scan(): List<InstalledAppInfo>
}

class AndroidAppCompatibilityScanner(
    context: Context,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
) : AppCompatibilityScanner {

    private val appContext: Context = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    override suspend fun scan(): List<InstalledAppInfo> = withContext(dispatchers.default) {
        val launchable = launchablePackages()
        val installed = runCatching { packageManager.getInstalledApplications(0) }
            .onFailure { LumaLog.w(TAG, "Could not enumerate installed applications") }
            .getOrDefault(emptyList())

        installed
            .asSequence()
            .filter { it.packageName != appContext.packageName }
            .filter { Build.VERSION.SDK_INT < Build.VERSION_CODES.O || it.enabled }
            .map { info -> classify(info, info.packageName in launchable) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun classify(info: ApplicationInfo, launchable: Boolean): InstalledAppInfo {
        // Public manifest metadata only; no APK is parsed and no code from the app runs.
        val sdkVersion = runCatching {
            info.metaData?.getString(GlassLayerContract.SDK_VERSION_METADATA)
        }.getOrNull()

        val (support, reason) = GlassLayerContract.classify(sdkVersion, launchable)

        return InstalledAppInfo(
            packageName = info.packageName,
            label = runCatching {
                packageManager.getApplicationLabel(info).toString()
            }.getOrDefault(info.packageName),
            isSystemApp = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            isLaunchable = launchable,
            lumaSdkVersion = sdkVersion,
            support = support,
            reason = reason,
        )
    }

    private fun launchablePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private companion object {
        const val TAG = "AppCompatibility"
    }
}
