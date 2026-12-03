package com.luma.features.lockscreen

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Lock screen** (Phase 10).
 *
 * The lock-screen boundary, stated honestly: an ordinary app cannot replace Android's
 * keyguard, so this module offers exactly what the platform allows and reads every
 * capability back from the device instead of assuming it —
 *
 *  - whether a screen lock is set (`KeyguardManager.isDeviceSecure`) and the system
 *    Security screen that sets one;
 *  - **Lock now** — the Control Center tile and the Home gesture lock through the
 *    device-admin API (`integrations:android` `ScreenLock`), active only while the user
 *    has made Luma a device admin on the system's own screen;
 *  - **Ambient clock over the lock screen** — the persisted choice (settings v8) the
 *    Ambient activity applies with `setShowWhenLocked` (Android 8.1+).
 *
 * No service, no receiver, no background work: the page reads the device when shown.
 * Dependencies flow inward only (`:core:*`, `:integrations:android`). See
 * docs/ARCHITECTURE.md.
 */
object LockScreenModule : LumaModuleDescriptor {

    override val name: String = ":features:lockscreen"

    override val plannedPhase: Int = 10

    override val responsibilities: List<String> = listOf(
        "Lock screen page: screen-lock status, Lock now (device admin), Ambient over the lock screen",
        "Every capability read from the device on show; nothing offered the platform cannot do",
        "System screens (Security, Activate device admin) opened by the host; results re-read, never assumed",
        "States the boundary: no lock-screen replacement, lock-screen notifications or always-on display",
    )
}
