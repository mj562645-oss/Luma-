package com.luma.core.permissions

/**
 * Every permission Luma OS may ask for, with the metadata the UI needs to explain it.
 *
 * The list is intentionally short. Luma OS does not request a permission "just in
 * case", and it never uses an accessibility service as a general-purpose system
 * modification hook — so there is no accessibility entry here at all.
 *
 * @param kind how the permission is actually granted on this Android version
 * @param androidPermission the manifest permission, when [kind] is [PermissionKind.RUNTIME]
 * @param settingsAction the Settings screen that can grant it, for the special kinds
 */
enum class PermissionId(
    val kind: PermissionKind,
    val androidPermission: String?,
    val settingsAction: String?,
    val title: String,
    val rationale: String,
) {
    /** Read notifications so Luma can show them in its own glass interface. */
    NOTIFICATION_LISTENER(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = null,
        settingsAction = android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
        title = "Notification access",
        rationale = "Lets Luma read your notifications to display them in the glass notification " +
            "interface. Luma never uploads notification content.",
    ),

    /** Draw Luma-owned floating controls above other apps (App Glass compatibility layer). */
    DISPLAY_OVER_OTHER_APPS(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = android.Manifest.permission.SYSTEM_ALERT_WINDOW,
        settingsAction = android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        title = "Display over other apps",
        rationale = "Needed only for Luma's own floating controls. Luma never covers another " +
            "app's interactive controls and never captures screen content.",
    ),

    /**
     * Learn which app is in front, so the floating controls can hide over apps the user
     * excluded and apply a per-app preset. Optional: without it the foreground is unknown.
     */
    PACKAGE_USAGE_STATS(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = android.Manifest.permission.PACKAGE_USAGE_STATS,
        settingsAction = android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS,
        title = "Usage access",
        rationale = "Optional. Lets Luma see which app is in front so its floating controls " +
            "can hide over apps you exclude. Luma reads only the foreground app name, " +
            "never what you do inside it, and nothing leaves the device.",
    ),

    /** Post Luma's own notifications (Android 13+). */
    POST_NOTIFICATIONS(
        kind = PermissionKind.RUNTIME,
        androidPermission = android.Manifest.permission.POST_NOTIFICATIONS,
        settingsAction = null,
        title = "Notifications",
        rationale = "Lets Luma show its own status and media notifications.",
    ),

    /** Exempt Luma from battery optimisation so background work is not silently killed. */
    IGNORE_BATTERY_OPTIMIZATIONS(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = android.Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        settingsAction = android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        title = "Battery optimisation exemption",
        rationale = "Optional. Without it Android may delay or stop Luma's background work; " +
            "Luma reduces its own activity instead of fighting the restriction.",
    ),

    /** Adjust system brightness directly from the Control Center. */
    WRITE_SYSTEM_SETTINGS(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = android.Manifest.permission.WRITE_SETTINGS,
        settingsAction = android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS,
        title = "Modify system settings",
        rationale = "Lets the Control Center set screen brightness. Without it, Luma opens the " +
            "system brightness panel instead of pretending to control it.",
    ),

    /** Schedule exact alarms from Luma Assistant (Android 12+). */
    SCHEDULE_EXACT_ALARM(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = android.Manifest.permission.SCHEDULE_EXACT_ALARM,
        settingsAction = android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        title = "Alarms and reminders",
        rationale = "Needed to create exact alarms. Luma falls back to an inexact alarm and says so.",
    ),

    /**
     * Switch Do Not Disturb from the Control Center. Granted on the "Do Not Disturb
     * access" screen; Android also blocks changing ringer mode without it.
     */
    NOTIFICATION_POLICY_ACCESS(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = null,
        settingsAction = android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
        title = "Do Not Disturb access",
        rationale = "Lets Luma's Control Center switch Do Not Disturb on and off. Luma only ever sets " +
            "the total-silence or off filter from your tap; it never edits your DND rules.",
    ),

    /** Show upcoming calendar events in the Calendar widget (Phase 5.4). */
    CALENDAR(
        kind = PermissionKind.RUNTIME,
        androidPermission = android.Manifest.permission.READ_CALENDAR,
        settingsAction = null,
        title = "Calendar",
        rationale = "Lets Luma's Calendar widget show the titles and times of your upcoming " +
            "events. Events are read only while a calendar widget is on your Home screen " +            "and never leave the device.",
    ),

    /**
     * Lock the screen now (Phase 10) — the only thing Android lets an app do about its
     * lock screen, and only as an active device admin. Granted on the system's own
     * "Activate device admin" screen; Luma asks for the single `force-lock` policy.
     * `androidPermission` is `null` on purpose: `BIND_DEVICE_ADMIN` is a permission only
     * the system holds (it guards Luma's receiver), never one Luma requests.
     */
    DEVICE_ADMIN(
        kind = PermissionKind.SPECIAL_SETTINGS,
        androidPermission = null,
        settingsAction = android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN,
        title = "Device admin",
        rationale = "Optional, and only for Lock now (Control Center tile or Home gesture): Android lets " +
            "an app lock the screen only as a device admin. Luma asks for one policy — lock the " +
            "screen — and nothing else. Withdraw it any time in Settings → Security → Device admin " +
            "apps; Android asks you to do so before uninstalling Luma.",
    ),

    /** Use the camera LED as a flashlight in the Control Center. */
    CAMERA(
        kind = PermissionKind.RUNTIME,
        androidPermission = android.Manifest.permission.CAMERA,
        settingsAction = null,
        title = "Camera",
        rationale = "Android requires camera permission to switch the flashlight LED on. Luma " +
            "never opens the camera preview.",
    ),
}

/** How a permission is granted, which decides which UI Luma must show. */
enum class PermissionKind {
    /** Standard runtime dialog (`ActivityCompat.requestPermissions`). */
    RUNTIME,

    /** A dedicated Settings screen the user must toggle; no runtime dialog exists. */
    SPECIAL_SETTINGS,

    /** Nothing to grant. */
    NONE,
}

/**
 * The result of checking one permission.
 *
 * [UNAVAILABLE] is distinct from [DENIED]: it means this Android version or this device
 * does not have the permission at all, so the UI must not offer a button that cannot
 * work.
 */
enum class PermissionStatus {
    GRANTED,
    DENIED,
    /** The user chose "don't ask again"; only the Settings screen can change this. */
    DENIED_PERMANENTLY,
    /** The permission does not exist on this OS version / device class. */
    UNAVAILABLE,
    NOT_REQUIRED,
    ;

    val isUsable: Boolean get() = this == GRANTED || this == NOT_REQUIRED
}

/** A permission check result together with enough context to render an explanation. */
data class PermissionState(
    val id: PermissionId,
    val status: PermissionStatus,
    /** True when the only remaining path is the system Settings screen. */
    val requiresSettingsScreen: Boolean = status == PermissionStatus.DENIED_PERMANENTLY ||
        (id.kind == PermissionKind.SPECIAL_SETTINGS && !status.isUsable),
) {
    val isGranted: Boolean get() = status.isUsable
}
