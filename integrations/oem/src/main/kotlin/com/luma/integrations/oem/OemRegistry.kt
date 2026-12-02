package com.luma.integrations.oem

/** A Luma feature an OEM limitation can get in the way of. */
enum class LumaFeature(val label: String) {
    NOTIFICATION_LISTENER("Notifications and media (the listener service)"),
    KEYBOARD("Luma Keyboard"),
    FLOATING_CONTROLS("Floating glass controls"),
    SCHEDULED_ACTIONS("Scheduled profile switch"),
    GLASS_RENDERING("Glass rendering"),
    HOME("Luma as Home"),
}

/** Where a fix lives. Tried in order; the first one the device actually has is opened. */
sealed interface OemFixTarget {
    /** An OEM-specific activity, addressed by component. Optional [action] for MIUI-style editor intents. */
    data class Component(
        val packageName: String,
        val className: String,
        val action: String? = null,
        /** Pass Luma's package name as `extra_pkgname` / `package` so the screen opens on Luma. */
        val extraPackage: Boolean = false,
    ) : OemFixTarget

    /** A standard Android settings action, with Luma's package URI where the screen scopes by app. */
    data class Standard(val action: String, val packageUri: Boolean = false) : OemFixTarget
}

/**
 * What the user can do about a limitation, and the words to say when no OEM screen exists.
 *
 * An *actionable* fix has a [buttonLabel] and at least one [targets] entry ending in a
 * standard Android screen. A purely informational note (nothing to open, the registry just
 * wants the user to know) has `buttonLabel = null` and no targets — it never renders a
 * button that could not do anything.
 */
data class OemFix(
    val buttonLabel: String?,
    /** The path by hand, for when the OEM screen is missing or renamed between versions. */
    val instruction: String,
    val targets: List<OemFixTarget> = emptyList(),
) {
    val isActionable: Boolean get() = buttonLabel != null && targets.isNotEmpty()

    init {
        if (buttonLabel == null) require(targets.isEmpty()) { "A note with no button must not list targets" }
        else require(targets.isNotEmpty()) { "An actionable fix needs at least one target" }
    }
}

/** One documented, observable way this OEM's software gets in Luma's way. */
data class OemLimitation(
    val id: String,
    val title: String,
    val whatHappens: String,
    val affects: Set<LumaFeature>,
    val fix: OemFix,
)

/**
 * The registry of OEM-specific limitations, keyed by [OemProfile].
 *
 * Rules this file follows:
 *  - only limitations that are documented by the vendor or reported consistently by
 *    developers of launcher-, listener- and overlay-type apps are listed;
 *  - a fix never claims to *grant* anything — it opens the OEM's own screen (resolved at
 *    runtime, because these activities are renamed between OS versions) or the app's
 *    system page, and says in words where the switch is;
 *  - every OEM with aggressive background restrictions also gets the standard battery
 *    optimisation entry, because that one exists on every Android device.
 */
object OemRegistry {

    const val APP_DETAILS = "android.settings.APPLICATION_DETAILS_SETTINGS"
    const val IGNORE_BATTERY_OPTIMISATION = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"

    fun limitationsFor(profile: OemProfile): List<OemLimitation> {
        val specific = when (profile) {
            OemProfile.Xiaomi -> listOf(xiaomiAutostart(), xiaomiPopups())
            OemProfile.Huawei -> listOf(huaweiAppLaunch(), huaweiBlurNote())
            OemProfile.Samsung -> listOf(samsungSleepingApps())
            OemProfile.Oppo -> listOf(oppoAutostart())
            OemProfile.Vivo -> listOf(vivoBackgroundStartup())
            OemProfile.OnePlus -> emptyList()
            OemProfile.Generic, OemProfile.Google -> return emptyList()
        }
        val generic = if (profile.aggressiveBackgroundRestriction || profile == OemProfile.OnePlus) listOf(batteryOptimisation()) else emptyList()
        return specific + generic
    }

    private fun xiaomiAutostart() = OemLimitation(
        id = "xiaomi.autostart",
        title = "MIUI stops apps that start on their own",
        whatHappens = "Unless Luma OS is allowed to auto-start, MIUI may stop the notification listener and the " +
            "keyboard host when the screen has been off for a while, so notifications and media stop updating.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.KEYBOARD, LumaFeature.SCHEDULED_ACTIONS),
        fix = OemFix(
            buttonLabel = "Open Autostart management",
            instruction = "Security app → Permissions → Autostart → Luma OS → On. Then lock Luma OS in Recents (pull down on its card).",
            targets = listOf(
                OemFixTarget.Component("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun xiaomiPopups() = OemLimitation(
        id = "xiaomi.popups",
        title = "MIUI has its own “Display pop-up windows while running” switch",
        whatHappens = "Granting “Display over other apps” is not enough on MIUI: the floating glass controls stay hidden " +
            "until this second switch is on as well.",
        affects = setOf(LumaFeature.FLOATING_CONTROLS),
        fix = OemFix(
            buttonLabel = "Open MIUI permission editor",
            instruction = "Security app → Permissions → Other permissions → Luma OS → Display pop-up windows while running → On.",
            targets = listOf(
                OemFixTarget.Component(
                    packageName = "com.miui.securitycenter",
                    className = "com.miui.permcenter.PermissionsEditorActivity",
                    action = "miui.intent.action.APP_PERM_EDITOR",
                    extraPackage = true,
                ),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun huaweiAppLaunch() = OemLimitation(
        id = "huawei.app-launch",
        title = "EMUI “App launch” management stops background services",
        whatHappens = "With automatic management on, EMUI decides when Luma's services may run; the notification listener, " +
            "keyboard host and scheduled switches can be paused without notice.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.KEYBOARD, LumaFeature.SCHEDULED_ACTIONS),
        fix = OemFix(
            buttonLabel = "Open App launch management",
            instruction = "Settings → Apps → Apps → Luma OS → App launch → Manage manually: Auto-launch, Secondary launch and " +
                "Run in background all on. Also Settings → Battery → Close apps after screen lock: Never.",
            targets = listOf(
                OemFixTarget.Component("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun huaweiBlurNote() = OemLimitation(
        id = "huawei.blur",
        title = "Backdrop blur is reported to differ on some EMUI GPUs",
        whatHappens = "Luma does not apply an OEM override: it measures what the device can really do (RenderEffect, GPU " +
            "headroom) before choosing a rendering profile, so a misbehaving blur driver shows up as a lower profile, not as artefacts.",
        affects = setOf(LumaFeature.GLASS_RENDERING),
        fix = OemFix(
            buttonLabel = null, // informational: the remedy lives inside Luma (Playground → Rendering profile)
            instruction = "Nothing to fix in system settings. If glass looks wrong, open Luma's Playground → performance card and pick a lower rendering profile.",
        ),
    )

    private fun samsungSleepingApps() = OemLimitation(
        id = "samsung.sleeping-apps",
        title = "One UI puts unused apps to sleep",
        whatHappens = "A “sleeping” app cannot run background work, so the notification listener and scheduled switches " +
            "stop until Luma OS is opened again.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.SCHEDULED_ACTIONS),
        fix = OemFix(
            buttonLabel = "Open battery settings",
            instruction = "Settings → Battery and device care → Battery → Background usage limits → Never sleeping apps → add Luma OS.",
            targets = listOf(
                OemFixTarget.Component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun oppoAutostart() = OemLimitation(
        id = "oppo.autostart",
        title = "ColorOS blocks apps from starting themselves",
        whatHappens = "Without “Allow auto-startup”, ColorOS stops Luma's notification listener and keyboard host in the background.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.KEYBOARD, LumaFeature.SCHEDULED_ACTIONS),
        fix = OemFix(
            buttonLabel = "Open startup management",
            instruction = "Settings → Apps → App management → Luma OS → Allow auto-startup. Battery usage → Allow background activity.",
            targets = listOf(
                OemFixTarget.Component("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                OemFixTarget.Component("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun vivoBackgroundStartup() = OemLimitation(
        id = "vivo.bg-startup",
        title = "Funtouch OS blocks background startup",
        whatHappens = "Until Luma OS is allowed to start in the background, i Manager stops the notification listener and " +
            "keyboard host when the screen is off.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.KEYBOARD, LumaFeature.SCHEDULED_ACTIONS),
        fix = OemFix(
            buttonLabel = "Open background startup management",
            instruction = "i Manager → App manager → Autostart → Luma OS → On.",
            targets = listOf(
                OemFixTarget.Component("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                OemFixTarget.Component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )

    private fun batteryOptimisation() = OemLimitation(
        id = "generic.battery-optimisation",
        title = "Battery optimisation can defer Luma's background work",
        whatHappens = "Android itself (and every OEM skin) limits apps it considers unused; exempting Luma OS keeps the " +
            "notification listener, keyboard host and scheduled switches reliable.",
        affects = setOf(LumaFeature.NOTIFICATION_LISTENER, LumaFeature.KEYBOARD, LumaFeature.SCHEDULED_ACTIONS, LumaFeature.HOME),
        fix = OemFix(
            buttonLabel = "Open battery optimisation",
            instruction = "Apps → Luma OS → Battery → “Don't optimise” / “Unrestricted”. Lock Luma OS in Recents as well.",
            targets = listOf(
                OemFixTarget.Standard(IGNORE_BATTERY_OPTIMISATION),
                OemFixTarget.Standard(APP_DETAILS, packageUri = true),
            ),
        ),
    )
}
