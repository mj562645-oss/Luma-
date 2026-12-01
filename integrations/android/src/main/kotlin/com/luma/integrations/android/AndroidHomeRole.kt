package com.luma.integrations.android

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.luma.core.common.log.LumaLog

/**
 * Is Luma the default Home — and how can the user make it so?
 *
 * Android 10+ exposes this as the `HOME` role: queryable with `isRoleHeld`, requestable
 * with `createRequestRoleIntent` (the system shows its own confirmation). Older
 * releases have no role API; there the answer is derived from which activity resolves
 * the HOME intent with `MATCH_DEFAULT_ONLY`, and the only path is the system Home
 * settings screen. Nothing here can set itself as default silently.
 */
/** Whether Luma is the default Home, and whether the system can ask the user to make it so. */
data class HomeRoleStatus(
    val isDefaultHome: Boolean,
    /** Android 10+ role dialog available. Older releases fall back to Home settings. */
    val canRequestRole: Boolean,
)

interface HomeRoleChecker {
    /** Safe to call from any thread; answers `false`/`false` if the system refuses. */
    suspend fun status(): HomeRoleStatus
}

class AndroidHomeRole(context: Context) : HomeRoleChecker {

    private val appContext: Context = context.applicationContext

    override suspend fun status(): HomeRoleStatus = HomeRoleStatus(
        isDefaultHome = isDefaultHome(),
        canRequestRole = requestRoleIntent() != null,
    )

    fun isDefaultHome(): Boolean {
        val roleManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appContext.getSystemService(RoleManager::class.java)
        } else {
            null
        }
        return when {
            roleManager != null -> runCatching { roleManager.isRoleHeld(RoleManager.ROLE_HOME) }.getOrDefault(false)
            else -> homeIntentResolvesToLuma()
        }
    }

    /** Android 10+: the system intent that asks the user to grant the HOME role. */
    fun requestRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val roleManager = appContext.getSystemService(RoleManager::class.java) ?: return null
        return runCatching { roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME) }
            .onFailure { LumaLog.w(TAG, "HOME role request unavailable on this device") }
            .getOrNull()
    }

    private fun homeIntentResolvesToLuma(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            appContext.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return resolved?.activityInfo?.packageName == appContext.packageName
    }

    private companion object {
        const val TAG = "HomeRole"
    }
}
