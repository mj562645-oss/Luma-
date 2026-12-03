package com.luma.core.glass.layer

/**
 * Honest support classification for the Luma Glass Layer.
 *
 * The three levels mean exactly what they say:
 *  - [NATIVE_INTEGRATION] — the app ships the Luma glass component library and declares
 *    [GlassLayerContract.SDK_VERSION_METADATA] in its manifest metadata, so Luma's glass
 *    components render inside it natively (same process, same material system).
 *  - [PARTIAL_COMPATIBILITY] — the app did not integrate the SDK but exposes a
 *    user-launchable surface, so Luma can offer its *own* floating glass controls over
 *    it. Its internal UI is untouched — Android gives no app access to another app's
 *    views, and Luma does not pretend otherwise.
 *  - [UNSUPPORTED] — there is nothing for Luma to attach to.
 *
 * The classification reads only public `PackageManager` data. It never inspects another
 * app's view hierarchy, screen content or input.
 */
enum class AppGlassSupport {
    NATIVE_INTEGRATION,
    PARTIAL_COMPATIBILITY,
    UNSUPPORTED,
}

/** One installed application plus its Luma Glass Layer support classification. */
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isLaunchable: Boolean,
    val lumaSdkVersion: String?,
    val support: AppGlassSupport,
    /** Human readable explanation shown in Settings → Appearance → App Glass. */
    val reason: String,
)

/**
 * The published contract between Luma OS and apps that integrate the glass components
 * natively ("Luma SDK"). An app opts in by embedding `:core:glass` and declaring the
 * metadata key below; Luma reads it with `PackageManager` and nothing else.
 *
 * There is no cross-process IPC in this contract: a natively integrated app renders the
 * components in its own process, exactly as Luma does. The only thing Luma learns from
 * outside is the version string.
 */
object GlassLayerContract {

    /** `<meta-data android:name="…" android:value="1.0" />` in the integrating app's manifest. */
    const val SDK_VERSION_METADATA: String = "com.luma.sdk.version"

    /**
     * Classifies an app from the facts the scanner can observe. Pure, so the tier rules
     * are a unit test rather than a device experiment.
     */
    fun classify(sdkVersion: String?, isLaunchable: Boolean): Pair<AppGlassSupport, String> = when {
        sdkVersion != null -> AppGlassSupport.NATIVE_INTEGRATION to "Integrates the Luma SDK (v$sdkVersion)"
        isLaunchable -> AppGlassSupport.PARTIAL_COMPATIBILITY to "No SDK integration — Luma's own floating controls only"
        else -> AppGlassSupport.UNSUPPORTED to "No user-launchable surface to attach to"
    }
}
