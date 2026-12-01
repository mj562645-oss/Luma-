package com.luma.integrations.overlay

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import com.luma.core.common.log.LumaLog

/**
 * Which apps Luma's floating controls must never draw over, whoever enabled them.
 *
 * The rule is pure so it can be pinned by a test; [Resolver] gathers the device facts
 * the rule needs. These are the surfaces where a Luma bubble would be in the way of
 * something else rather than a companion to it:
 *
 *  - Luma itself — its own UI has the controls built in, and a bubble over our own
 *    screens would be noise (the visibility policy also hides while Luma is in front);
 *  - launcher(s) — the home screen belongs to the launcher (Luma's own arrives in a
 *    later phase); a bubble over icons and widgets is not a companion to any task;
 *  - enabled input methods — never cover a keyboard or its settings.
 *
 * Apps with no launchable activity never come to the foreground as an activity and are
 * already classified unsupported by the compatibility scanner.
 */
object UnsupportedAppDetector {

    fun isHiddenPackage(
        packageName: String,
        lumaPackage: String,
        launcherPackages: Set<String>,
        inputMethodPackages: Set<String>,
    ): Boolean = packageName == lumaPackage ||
        packageName in launcherPackages ||
        packageName in inputMethodPackages

    /** Reads launcher and keyboard packages through public APIs only. */
    class Resolver(context: Context) {

        private val appContext: Context = context.applicationContext

        fun hiddenPackages(): Set<String> {
            val launchers = runCatching {
                @Suppress("DEPRECATION")
                appContext.packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    0,
                ).mapNotNull { it.activityInfo?.packageName }
            }.onFailure { LumaLog.w(TAG, "Could not enumerate launchers") }
                .getOrDefault(emptyList())

            val keyboards = runCatching {
                appContext.getSystemService(InputMethodManager::class.java)
                    ?.enabledInputMethodList
                    ?.map { it.packageName }
                    ?: emptyList()
            }.onFailure { LumaLog.w(TAG, "Could not enumerate input methods") }
                .getOrDefault(emptyList())

            return buildSet {
                add(appContext.packageName)
                addAll(launchers)
                addAll(keyboards)
            }
        }
    }

    private const val TAG = "UnsupportedApps"
}
