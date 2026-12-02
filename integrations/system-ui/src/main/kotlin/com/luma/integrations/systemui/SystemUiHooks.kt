package com.luma.integrations.systemui

/**
 * What a *privileged* Luma build could add to the SystemUI — the one integration this
 * project refuses to fake. An ordinary APK cannot tint the shade, blur behind the status
 * or navigation bar, or alter Recents: those surfaces belong to `com.android.systemui`,
 * and no permission a user can grant reaches them.
 *
 * This interface is the boundary. The ordinary Luma OS APK does **not** depend on this
 * module at all (it is left off `:app`'s dependency graph on purpose), so nothing in the
 * shipped app can even name a SystemUI capability, let alone claim one. A privileged
 * variant — signed with the platform key or whitelisted by the ROM — would implement
 * this interface in its own process and expose it over a versioned contract, the same
 * way Luma Assistant is paired; the only implementation that exists today answers
 * "unavailable" to everything.
 */
interface SystemUiHooks {
    /** True only in a build with SystemUI-level privilege. Never true in the ordinary APK. */
    val available: Boolean

    /** What this build can really do; empty when [available] is `false`. */
    val capabilities: Set<SystemUiCapability>

    /** Asks SystemUI to re-read Luma's material; a no-op returning `false` when unavailable. */
    fun requestMaterialRefresh(): Boolean
}

/** The surfaces a privileged build could integrate with. Listed so the docs and code agree. */
enum class SystemUiCapability(val surface: String) {
    SHADE_BACKGROUND("Notification shade background"),
    STATUS_BAR_SCRIM("Status bar scrim"),
    NAVIGATION_BAR_SCRIM("Navigation bar scrim"),
    RECENTS_BACKDROP("Recents backdrop blur"),
}

/** The only implementation in this repository: honest about having no privilege. */
object UnavailableSystemUiHooks : SystemUiHooks {
    override val available: Boolean = false
    override val capabilities: Set<SystemUiCapability> = emptySet()
    override fun requestMaterialRefresh(): Boolean = false
}

/** Chooses the hooks for a build. There is nothing to choose today; the seam exists for a privileged variant. */
object SystemUiIntegration {
    fun hooks(): SystemUiHooks = UnavailableSystemUiHooks

    /** The one-line truth shown wherever the UI might otherwise imply SystemUI integration. */
    const val USER_FACING_STATUS: String =
        "Not available: changing the notification shade or the system bars needs system-level privilege this app does not have."
}
