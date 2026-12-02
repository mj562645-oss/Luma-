package com.luma.integrations.oem

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.luma.core.common.result.AppError
import com.luma.core.common.result.AppResult

/** Everything the UI needs, resolved once: the profile, its limitations and the screen each fix will open. */
data class OemSnapshot(
    val profile: OemProfile,
    val limitations: List<OemLimitation>,
    /** The first target per fix that this device actually has; a fix missing here has no button. */
    val targets: Map<OemFix, OemFixTarget>,
) {
    /** True only for an actionable fix whose screen this device actually has. */
    fun hasFix(fix: OemFix): Boolean = fix.isActionable && targets.containsKey(fix)
}

/**
 * Turns the registry into something the device can act on: which fixes exist *here*,
 * and opening one. OEM activities are addressed by component and renamed between OS
 * versions, so every target is resolved before it is offered; the app's own system
 * page is the guaranteed fallback. Nothing here changes a setting — the OEM's screen does.
 *
 * Resolution touches PackageManager (a binder call), so it is done once in [snapshot]
 * rather than per recomposition.
 */
class OemGuidance(private val context: Context) {

    fun profile(): OemProfile = OemProfile.detect()

    fun snapshot(): OemSnapshot {
        val profile = profile()
        val limitations = OemRegistry.limitationsFor(profile)
        val targets = limitations.mapNotNull { limitation ->
            firstAvailable(limitation.fix)?.let { limitation.fix to it }
        }.toMap()
        return OemSnapshot(profile = profile, limitations = limitations, targets = targets)
    }

    /** The fix's targets this device actually has, in the registry's order. May be empty. */
    fun availableTargets(fix: OemFix): List<OemFixTarget> = fix.targets.filter(::resolves)

    private fun firstAvailable(fix: OemFix): OemFixTarget? = fix.targets.firstOrNull(::resolves)

    /** Opens a target that [availableTargets] reported; never silently succeeds. */
    fun open(target: OemFixTarget): AppResult<Unit> {
        val intent = intentFor(target) ?: return AppResult.unsupported("No ${profile().displayName} settings screen for this")
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AppResult.ok(Unit)
        }.getOrElse { error -> AppResult.failure(AppError.Io("Could not open the ${profile().displayName} settings screen", error)) }
    }

    private fun resolves(target: OemFixTarget): Boolean =
        runCatching { intentFor(target)?.resolveActivity(context.packageManager) != null }.getOrDefault(false)

    private fun intentFor(target: OemFixTarget): Intent? = when (target) {
        is OemFixTarget.Component -> Intent().apply {
            target.action?.let { setAction(it) }
            setClassName(target.packageName, target.className)
            if (target.extraPackage) {
                putExtra("extra_pkgname", context.packageName)
                putExtra("package", context.packageName)
                data = Uri.parse("package:${context.packageName}")
            }
        }
        is OemFixTarget.Standard -> Intent(target.action).apply {
            if (target.packageUri) data = Uri.parse("package:${context.packageName}")
        }
    }

    /** The Android version string shown in About next to the OEM. */
    fun androidVersion(): String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}
