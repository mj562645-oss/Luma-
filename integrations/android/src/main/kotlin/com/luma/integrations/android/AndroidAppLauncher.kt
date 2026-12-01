package com.luma.integrations.android

import android.content.Context
import android.content.Intent
import com.luma.core.common.log.LumaLog

/**
 * Starts another app by package name through its launcher activity — the documented,
 * permission-free way (`getLaunchIntentForPackage`). Reports failure instead of
 * pretending: a disabled app, a removed package or a policy that blocks the launch all
 * come back as `false`, and the launcher tells the user it could not open the app.
 */
class AndroidAppLauncher(context: Context) {

    private val appContext: Context = context.applicationContext

    fun launch(packageName: String): Boolean {
        val intent: Intent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrElse {
            LumaLog.w(TAG, "Launch of $packageName was refused")
            false
        }
    }

    private companion object {
        const val TAG = "AppLauncher"
    }
}
