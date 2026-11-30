package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.log.LumaLog
import kotlinx.coroutines.withContext

/**
 * Honest support classification for the Luma Glass Layer.
 *
 * The three levels mean exactly what they say:
 *  - [NATIVE_INTEGRATION] — the app ships the Luma SDK component library and declares
 *    `com.luma.sdk.version` in its manifest metadata. Luma's glass components render
 *    inside it natively.
 *  - [PARTIAL_COMPATIBILITY] — the app did not integrate the SDK but exposes a
 *    user-launchable surface, so Luma can offer its *own* floating glass controls over
 *    it. Its internal UI is untouched.
 *  - [UNSUPPORTED] — there is nothing for Luma to attach to.
 *
 * The classification reads only public `PackageManager` data. It never inspects another
 * app's view hierarchy, screen content or input.
 */
enum class AppGlassSupport {
    NATIVE_INTEGRATION,
    PARTIAL_COMPATIBILITY,
    UNSUPPORTED,
}

/** One installed application plus its Luma Glass Layer support classification. */
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isLaunchable: Boolean,
    val lumaSdkVersion: String?,
    val support: AppGlassSupport,
    /** Human readable explanation shown in Settings → Appearance → App Glass. */
    val reason: String,
)

/** Scans installed applications and classifies them. */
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
        val sdkVersion = runCatching {
            info.metaData?.getString(LUMA_SDK_VERSION_METADATA)
        }.getOrNull()

        val (support, reason) = when {
            sdkVersion != null ->
                AppGlassSupport.NATIVE_INTEGRATION to "Integrates the Luma SDK (v$sdkVersion)"

            launchable ->
                AppGlassSupport.PARTIAL_COMPATIBILITY to
                    "No SDK integration — Luma's own floating controls only"

            else ->
                AppGlassSupport.UNSUPPORTED to "No user-launchable surface to attach to"
        }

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
        const val LUMA_SDK_VERSION_METADATA = "com.luma.sdk.version"
    }
}
