package com.luma.features.appglass

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.layer.AppGlassSupport
import com.luma.core.glass.layer.InstalledAppInfo
import com.luma.core.preferences.AppGlassSettings

/**
 * What Luma actually does for one installed app, given the facts and the user's
 * settings. The settings list and the About summary are rendered from this, so the UI
 * can never show a capability the decision layer did not make.
 */
enum class AppGlassMode(
    /** Short chip text. */
    val label: String,
    /** One sentence under the app name. */
    val description: String,
) {
    /** The app ships the Luma SDK; glass renders inside it in its own process. */
    NATIVE("Native glass", "Renders Luma glass inside the app itself."),

    /** Luma's own floating controls are available over this app right now. */
    FLOATING_CONTROLS("Floating controls", "Luma's own floating controls can appear over this app."),

    /** Controls are on, but Android has not granted "Display over other apps". */
    NEEDS_OVERLAY_PERMISSION(
        "Needs permission",
        "Turn on “Display over other apps” for Luma to use floating controls here.",
    ),

    /** The user has not switched floating controls on. */
    FLOATING_CONTROLS_OFF("Floating controls off", "Switch floating controls on to use them over this app."),

    /** The user opted this app out. */
    EXCLUDED("Excluded", "You excluded this app from App Glass."),

    /** Nothing to attach to (no launcher activity, no SDK). */
    UNSUPPORTED("Unsupported", "No user-launchable surface for Luma to attach to."),
}

/** One row of the App Glass settings list: the scanned facts plus the user's choice. */
data class AppGlassEntry(
    val app: InstalledAppInfo,
    val mode: AppGlassMode,
    /** Per-app material override for the floating controls, when the user set one. */
    val presetOverride: GlassPreset?,
    /** The exclusion switch is only meaningful where Luma can act on it. */
    val canExclude: Boolean,
)

/** Counts for the summary line at the top of the App Glass settings. */
data class AppGlassSummary(
    val total: Int,
    val native: Int,
    val floating: Int,
    val excluded: Int,
    val unsupported: Int,
) {
    val floatingOrNative: Int get() = native + floating
}

/**
 * The compatibility registry: a pure merge of the scanner's facts, the user's settings
 * and the live permission state. No Android, no I/O — every rule here is unit tested.
 *
 * Precedence for [AppGlassMode]:
 *  1. the scanner found nothing to attach to → [AppGlassMode.UNSUPPORTED];
 *  2. the app integrates the SDK → [AppGlassMode.NATIVE]. Luma cannot switch that off
 *     from outside the app, so an exclusion is not offered for it;
 *  3. the user excluded the app → [AppGlassMode.EXCLUDED];
 *  4. floating controls are off → [AppGlassMode.FLOATING_CONTROLS_OFF];
 *  5. the overlay permission is missing → [AppGlassMode.NEEDS_OVERLAY_PERMISSION];
 *  6. otherwise → [AppGlassMode.FLOATING_CONTROLS].
 */
object AppGlassRegistry {

    fun mode(
        app: InstalledAppInfo,
        settings: AppGlassSettings,
        overlayPermissionGranted: Boolean,
    ): AppGlassMode = when {
        app.support == AppGlassSupport.UNSUPPORTED -> AppGlassMode.UNSUPPORTED
        app.support == AppGlassSupport.NATIVE_INTEGRATION -> AppGlassMode.NATIVE
        app.packageName in settings.excludedPackages -> AppGlassMode.EXCLUDED
        !settings.floatingControlsEnabled -> AppGlassMode.FLOATING_CONTROLS_OFF
        !overlayPermissionGranted -> AppGlassMode.NEEDS_OVERLAY_PERMISSION
        else -> AppGlassMode.FLOATING_CONTROLS
    }

    fun entry(
        app: InstalledAppInfo,
        settings: AppGlassSettings,
        overlayPermissionGranted: Boolean,
    ): AppGlassEntry {
        val mode = mode(app, settings, overlayPermissionGranted)
        return AppGlassEntry(
            app = app,
            mode = mode,
            presetOverride = settings.perAppPresets[app.packageName],
            // Excluding an app means "no floating controls over it"; for native and
            // unsupported apps there is nothing Luma could stop doing.
            canExclude = app.support == AppGlassSupport.PARTIAL_COMPATIBILITY,
        )
    }

    /** Keeps the scanner's label order. */
    fun merge(
        apps: List<InstalledAppInfo>,
        settings: AppGlassSettings,
        overlayPermissionGranted: Boolean,
    ): List<AppGlassEntry> = apps.map { entry(it, settings, overlayPermissionGranted) }

    fun summary(entries: List<AppGlassEntry>): AppGlassSummary {
        var native = 0
        var floating = 0
        var excluded = 0
        var unsupported = 0
        entries.forEach { entry ->
            when (entry.mode) {
                AppGlassMode.NATIVE -> native++
                AppGlassMode.FLOATING_CONTROLS -> floating++
                AppGlassMode.EXCLUDED -> excluded++
                AppGlassMode.UNSUPPORTED -> unsupported++
                AppGlassMode.NEEDS_OVERLAY_PERMISSION,
                AppGlassMode.FLOATING_CONTROLS_OFF,
                -> Unit
            }
        }
        return AppGlassSummary(
            total = entries.size,
            native = native,
            floating = floating,
            excluded = excluded,
            unsupported = unsupported,
        )
    }
}
