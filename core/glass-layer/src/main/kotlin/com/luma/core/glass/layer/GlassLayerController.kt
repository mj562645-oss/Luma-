package com.luma.core.glass.layer

import kotlinx.coroutines.flow.StateFlow

/**
 * What the settings screen needs to say about the Glass Layer truthfully: the live
 * decision, the config it was made from, and the app the controls are over (when known).
 */
data class GlassLayerStatus(
    val config: OverlayConfig = OverlayConfig(),
    val decision: OverlayDecision = OverlayDecision.Hide(OverlayHideReason.DISABLED),
    val foregroundApp: ForegroundApp? = null,
) {
    /** One sentence, straight from the policy, never claiming more than the decision. */
    val explanation: String get() = OverlayVisibilityPolicy.explain(decision, config)

    val floatingControlsEnabled: Boolean get() = config.enabled
    val overlayPermissionGranted: Boolean get() = config.overlayPermissionGranted
    val usageAccessGranted: Boolean get() = config.usageAccessGranted
}

/**
 * The Glass Layer as the rest of Luma sees it: a status the settings screen renders and
 * two life-cycle methods. The implementation (in `:integrations:overlay`) owns the
 * window, the foreground polling and the permission re-checks; nothing else in Luma
 * touches `WindowManager`.
 */
interface GlassLayerController {
    /** Current state; updated whenever an input changes. Always has a value. */
    val status: StateFlow<GlassLayerStatus>

    /** Mirrors whether any Luma activity is started, so the controls hide over Luma. */
    fun onLumaForegroundChanged(inForeground: Boolean)

    /**
     * Begins observing settings, permissions and the foreground app. Idempotent. The
     * window is only ever shown while [OverlayVisibilityPolicy] says so, which already
     * requires the user's switch and the system permission.
     */
    fun start()

    /** Removes the window (if any) and stops observing. Idempotent. */
    fun stop()
}
