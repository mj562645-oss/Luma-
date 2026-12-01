package com.luma.core.glass.layer

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning

/**
 * Everything the Glass Layer needs to decide what — and whether — to float over other
 * apps. Built by the composition root from the settings document plus freshly read
 * permission state, and handed to the overlay integration; the integration never reads
 * settings or permissions itself, so the policy is testable with plain values.
 *
 * @param enabled the user's master switch for floating controls
 * @param excludedPackages apps the user excluded from App Glass in settings
 * @param hiddenPackages apps the floating controls must never draw over, whoever enabled
 *   them: Luma itself, launcher(s) and input methods — see `UnsupportedAppDetector`
 * @param overlayPermissionGranted `Settings.canDrawOverlays` right now — never assumed
 * @param usageAccessGranted whether "Usage access" is granted, which is the only honest
 *   way an ordinary app can learn which app is in front
 * @param perAppPresets per-app material override for Luma's floating controls when they
 *   are shown over that app; absent means "use [preset]"
 */
data class OverlayConfig(
    val enabled: Boolean = false,
    val tuning: GlassTuning = GlassTuning.DEFAULT,
    val preset: GlassPreset = GlassPreset.REGULAR,
    val perAppPresets: Map<String, GlassPreset> = emptyMap(),
    val excludedPackages: Set<String> = emptySet(),
    val hiddenPackages: Set<String> = emptySet(),
    val overlayPermissionGranted: Boolean = false,
    val usageAccessGranted: Boolean = false,
)

/** Why floating controls are not on screen right now. */
enum class OverlayHideReason {
    /** The user switched floating controls off. */
    DISABLED,

    /** Switched on, but Android has not been granted "Display over other apps". */
    NO_OVERLAY_PERMISSION,

    /** Luma's own UI is in front; floating over ourselves would be noise. */
    LUMA_IN_FOREGROUND,

    /** The app in front is one the controls must never cover (launcher, keyboard, …). */
    UNSUPPORTED_APP,

    /** The app in front is one the user excluded from App Glass. */
    APP_EXCLUDED,
}

/** The outcome of [OverlayVisibilityPolicy.decide]. */
sealed interface OverlayDecision {
    /** Draw the floating controls; [overPackage] is the app in front when known. */
    data class Show(val overPackage: String?) : OverlayDecision

    data class Hide(val reason: OverlayHideReason) : OverlayDecision
}

/**
 * The one place that decides whether Luma's floating controls may be on screen.
 *
 * Rules, in precedence order — each is a reason the UI can state plainly:
 *
 *  1. the user did not switch floating controls on → never;
 *  2. the "Display over other apps" permission is not granted → never (no work-arounds;
 *     the window would be rejected by the system anyway);
 *  3. Luma itself is in the foreground → hide, there is nothing to float over;
 *  4. the app in front is in [OverlayConfig.hiddenPackages] → hide, always;
 *  5. the app in front is excluded by the user → hide;
 *  6. otherwise show.
 *
 * Rules 4 and 5 need to know the foreground app, which needs Usage access; without it
 * the foreground is simply unknown and neither rule can fire — the UI says so rather
 * than implying the controls are hidden over excluded apps.
 */
object OverlayVisibilityPolicy {

    fun decide(
        config: OverlayConfig,
        lumaInForeground: Boolean,
        foregroundPackage: String?,
    ): OverlayDecision = when {
        !config.enabled -> OverlayDecision.Hide(OverlayHideReason.DISABLED)
        !config.overlayPermissionGranted -> OverlayDecision.Hide(OverlayHideReason.NO_OVERLAY_PERMISSION)
        lumaInForeground -> OverlayDecision.Hide(OverlayHideReason.LUMA_IN_FOREGROUND)
        foregroundPackage != null && foregroundPackage in config.hiddenPackages ->
            OverlayDecision.Hide(OverlayHideReason.UNSUPPORTED_APP)
        foregroundPackage != null && foregroundPackage in config.excludedPackages ->
            OverlayDecision.Hide(OverlayHideReason.APP_EXCLUDED)
        else -> OverlayDecision.Show(overPackage = foregroundPackage)
    }

    /** One sentence for the settings screen. Never claims more than the decision does. */
    fun explain(decision: OverlayDecision, config: OverlayConfig): String = when (decision) {
        is OverlayDecision.Show ->
            if (decision.overPackage != null) {
                "Shown — currently over ${decision.overPackage}."
            } else {
                "Shown over other apps." + if (!config.usageAccessGranted) {
                    " Grant Usage access to hide the controls over apps you exclude."
                } else {
                    ""
                }
            }

        is OverlayDecision.Hide -> when (decision.reason) {
            OverlayHideReason.DISABLED -> "Off."
            OverlayHideReason.NO_OVERLAY_PERMISSION ->
                "On — waiting for the “Display over other apps” permission."
            OverlayHideReason.LUMA_IN_FOREGROUND -> "Hidden while you are inside Luma."
            OverlayHideReason.UNSUPPORTED_APP ->
                "Hidden over this app — the controls never cover launchers or keyboards."
            OverlayHideReason.APP_EXCLUDED -> "Hidden over an app you excluded from App Glass."
        }
    }
}

/**
 * Glass Layer polling policy: how often the overlay may ask "which app is in front?".
 *
 * The question costs a usage-stats query, so it is only asked while the answer could
 * change something: the controls are on screen, the caller needs the foreground app
 * (exclusions or per-app presets exist, or the panel is open), and Usage access is
 * granted. Otherwise the interval is `0` — no periodic work at all. Battery saver
 * triples the interval.
 */
object OverlayPollingPolicy {
    const val DEFAULT_INTERVAL_MS: Long = 2_000L
    const val POWER_SAVE_INTERVAL_MS: Long = 6_000L

    fun intervalMs(
        decision: OverlayDecision,
        needsForeground: Boolean,
        usageAccessGranted: Boolean,
        powerSave: Boolean,
    ): Long {
        if (decision !is OverlayDecision.Show) return 0L
        if (!needsForeground || !usageAccessGranted) return 0L
        return if (powerSave) POWER_SAVE_INTERVAL_MS else DEFAULT_INTERVAL_MS
    }
}

/**
 * Material for Luma's floating controls.
 *
 * An overlay window cannot sample what is behind it — that is another app's window and
 * Android exposes no API for it — so the controls always render through the
 * simulated-depth path. That is enforced here rather than trusted: blur is forced to
 * zero (which the material maths turns into `usesBackdrop == false`) and transparency is
 * capped so the tint stays legible over content Luma cannot see.
 *
 * The per-app preset wins over the global preset when the controls float over that app.
 */
object OverlayMaterialPolicy {

    /** Highest transparency the floating controls may use over unknown content. */
    const val MaxTransparency: Float = 0.30f

    fun presetFor(config: OverlayConfig, foregroundPackage: String?): GlassPreset =
        foregroundPackage?.let { config.perAppPresets[it] } ?: config.preset

    fun tuningFor(config: OverlayConfig, foregroundPackage: String?): GlassTuning {
        val applied = presetFor(config, foregroundPackage).apply(config.tuning)
        return applied.copy(
            blur = 0f,
            transparency = minOf(applied.transparency, MaxTransparency),
        )
    }
}
