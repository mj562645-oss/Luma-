package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.log.LumaLog
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** The launchable apps on the device, as a home screen lists them. */
interface AppCatalog {
    suspend fun launchableApps(): List<LauncherApp>
}

/** One launchable application as the launcher shows it. */
data class LauncherApp(
    val packageName: String,
    val label: String,
    /** Icon rasterised at launcher size, or `null` if the system refused to provide one. */
    val icon: Bitmap?,
)

/**
 * Reads the launchable applications through `PackageManager` — the apps with a
 * `MAIN/LAUNCHER` activity, which is what a home screen lists. Luma itself is excluded
 * from its own home screen (it is reached from the dock's Luma button instead).
 *
 * Labels and icons are read on [DispatcherProvider.io]; icons are rasterised once at
 * launcher size and cached per package for the life of the process. The catalog is
 * re-read whenever the launcher starts, so installs and uninstalls show up the next
 * time the user comes home. Public APIs only.
 */
class AndroidAppCatalog(
    context: Context,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val iconSizeDp: Int = ICON_SIZE_DP,
) : AppCatalog {

    private val appContext: Context = context.applicationContext
    private val icons = ConcurrentHashMap<String, Bitmap>()

    override suspend fun launchableApps(): List<LauncherApp> = withContext(dispatchers.io) {
        val packageManager = appContext.packageManager
        val launchable = runCatching {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                0,
            ).mapNotNull { it.activityInfo?.packageName }.toSet()
        }.onFailure { LumaLog.w(TAG, "Could not enumerate launchable apps") }
            .getOrDefault(emptySet())

        launchable
            .asSequence()
            .filter { it != appContext.packageName }
            .mapNotNull { packageName ->
                val info = runCatching { packageManager.getApplicationInfo(packageName, 0) }
                    .getOrNull() ?: return@mapNotNull null
                LauncherApp(
                    packageName = packageName,
                    label = runCatching { packageManager.getApplicationLabel(info).toString() }
                        .getOrDefault(packageName),
                    icon = iconFor(packageName, info),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun iconFor(packageName: String, info: ApplicationInfo): Bitmap? {
        icons[packageName]?.let { return it }
        val drawable = runCatching { appContext.packageManager.getApplicationIcon(info) }.getOrNull() ?: return null
        val size = (iconSizeDp * appContext.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        val bitmap = runCatching { drawable.toBitmap(width = size, height = size) }.getOrNull() ?: return null
        icons[packageName] = bitmap
        return bitmap
    }

    private companion object {
        const val TAG = "AppCatalog"
        const val ICON_SIZE_DP = 56
    }
}
