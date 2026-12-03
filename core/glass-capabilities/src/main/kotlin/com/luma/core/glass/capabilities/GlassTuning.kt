package com.luma.core.glass.capabilities

/**
 * Bounds for every user-tunable glass value.
 *
 * Tunables are clamped here — not in the UI — so a stored preference or a value that
 * arrived over the assistant IPC contract can never push the renderer outside a range
 * the device was measured to handle.
 */
object GlassTokens {
    const val MinIntensity = 0f
    const val MaxIntensity = 1f
    const val DefaultIntensity = 0.6f

    const val MinBlur = 0f
    const val MaxBlur = 1f
    const val DefaultBlur = 0.55f

    const val MinTransparency = 0f
    const val MaxTransparency = 0.8f
    const val DefaultTransparency = 0.35f

    const val MinRefraction = 0f
    const val MaxRefraction = 1f
    const val DefaultRefraction = 0.4f

    const val MinEdgeHighlight = 0f
    const val MaxEdgeHighlight = 1f
    const val DefaultEdgeHighlight = 0.7f

    const val MinDynamicTint = 0f
    const val MaxDynamicTint = 1f
    const val DefaultDynamicTint = 0.5f

    /** Highest tint alpha a surface may reach — keeps glass from turning opaque. */
    const val MaxTintAlpha = 0.94f

    /** Lowest tint alpha — keeps text legible over a busy wallpaper. */
    const val MinTintAlpha = 0.22f
}

/**
 * The six user-facing glass dials, all normalised to 0f..1f.
 *
 * This is the value object that is persisted (Room `UserSettings` / DataStore),
 * transported over the assistant IPC contract and finally resolved into a
 * `GlassMaterial` by the renderer. It deliberately contains no Compose types, which is
 * why it lives in this Compose-free contracts module.
 *
 * The constructor deliberately accepts any float: this type is also the shape untrusted
 * values arrive in (a stored preference, an assistant IPC payload), and a value object
 * that throws on construction would turn one corrupted dial into a crash on the settings
 * read. Every boundary that lets such a value in — [coerced] is the one call they all
 * make — clamps the dials before anything renders them. Code that builds a tuning from
 * trusted constants (presets, UI sliders already bounded 0..1) needs nothing else.
 */
data class GlassTuning(
    val intensity: Float = GlassTokens.DefaultIntensity,
    val blur: Float = GlassTokens.DefaultBlur,
    val transparency: Float = GlassTokens.DefaultTransparency,
    val refraction: Float = GlassTokens.DefaultRefraction,
    val edgeHighlights: Float = GlassTokens.DefaultEdgeHighlight,
    val dynamicTint: Float = GlassTokens.DefaultDynamicTint,
) {

    /**
     * Returns a copy with every dial clamped into its legal range.
     *
     * The one gate for untrusted input: the settings mapper coerces on both read and
     * write, and the assistant's `UpdateAppGlass` patch coerces after applying itself, so
     * the renderer is never handed a dial outside [GlassTokens] — and a corrupt value is
     * reduced, never thrown on.
     */
    fun coerced(): GlassTuning = GlassTuning(
        intensity = intensity.dial(GlassTokens.MinIntensity, GlassTokens.MaxIntensity, GlassTokens.DefaultIntensity),
        blur = blur.dial(GlassTokens.MinBlur, GlassTokens.MaxBlur, GlassTokens.DefaultBlur),
        transparency = transparency.dial(
            GlassTokens.MinTransparency,
            GlassTokens.MaxTransparency,
            GlassTokens.DefaultTransparency,
        ),
        refraction = refraction.dial(GlassTokens.MinRefraction, GlassTokens.MaxRefraction, GlassTokens.DefaultRefraction),
        edgeHighlights = edgeHighlights.dial(
            GlassTokens.MinEdgeHighlight,
            GlassTokens.MaxEdgeHighlight,
            GlassTokens.DefaultEdgeHighlight,
        ),
        dynamicTint = dynamicTint.dial(GlassTokens.MinDynamicTint, GlassTokens.MaxDynamicTint, GlassTokens.DefaultDynamicTint),
    )

    /**
     * `coerceIn` passes NaN through unchanged, and a NaN radius or alpha reaching the
     * renderer is worse than a wrong one; a non-finite dial therefore reads as unset and
     * takes the token default. Infinities clamp like any other out-of-range value.
     */
    private fun Float.dial(min: Float, max: Float, default: Float): Float =
        if (isNaN()) default else coerceIn(min, max)

    /** True when the dials no longer describe a recognisable glass surface. */
    val isEffectivelyDisabled: Boolean
        get() = intensity <= 0.02f && transparency >= GlassTokens.MaxTransparency

    companion object {
        val DEFAULT = GlassTuning()

        /** A tuning that turns glass into a flat, opaque panel. */
        val DISABLED = GlassTuning(
            intensity = 0f,
            blur = 0f,
            transparency = GlassTokens.MaxTransparency,
            refraction = 0f,
            edgeHighlights = 0f,
            dynamicTint = 0f,
        )
    }
}
