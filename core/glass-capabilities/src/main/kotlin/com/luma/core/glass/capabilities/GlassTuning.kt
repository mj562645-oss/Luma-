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
 * Use [coerced] when reading values that came from storage or from another process;
 * the constructor rejects out-of-range values so a bug cannot silently reach the
 * renderer.
 */
data class GlassTuning(
    val intensity: Float = GlassTokens.DefaultIntensity,
    val blur: Float = GlassTokens.DefaultBlur,
    val transparency: Float = GlassTokens.DefaultTransparency,
    val refraction: Float = GlassTokens.DefaultRefraction,
    val edgeHighlights: Float = GlassTokens.DefaultEdgeHighlight,
    val dynamicTint: Float = GlassTokens.DefaultDynamicTint,
) {
    init {
        require(intensity in GlassTokens.MinIntensity..GlassTokens.MaxIntensity) {
            "intensity must be within 0..1, was $intensity"
        }
        require(blur in GlassTokens.MinBlur..GlassTokens.MaxBlur) { "blur must be within 0..1, was $blur" }
        require(transparency in GlassTokens.MinTransparency..GlassTokens.MaxTransparency) {
            "transparency must be within 0..${GlassTokens.MaxTransparency}, was $transparency"
        }
        require(refraction in GlassTokens.MinRefraction..GlassTokens.MaxRefraction) {
            "refraction must be within 0..1, was $refraction"
        }
        require(edgeHighlights in GlassTokens.MinEdgeHighlight..GlassTokens.MaxEdgeHighlight) {
            "edgeHighlights must be within 0..1, was $edgeHighlights"
        }
        require(dynamicTint in GlassTokens.MinDynamicTint..GlassTokens.MaxDynamicTint) {
            "dynamicTint must be within 0..1, was $dynamicTint"
        }
    }

    /**
     * Returns a copy with every dial clamped into its legal range.
     * Use this for untrusted input (stored preferences, IPC payloads).
     */
    fun coerced(): GlassTuning = GlassTuning(
        intensity = intensity.coerceIn(GlassTokens.MinIntensity, GlassTokens.MaxIntensity),
        blur = blur.coerceIn(GlassTokens.MinBlur, GlassTokens.MaxBlur),
        transparency = transparency.coerceIn(GlassTokens.MinTransparency, GlassTokens.MaxTransparency),
        refraction = refraction.coerceIn(GlassTokens.MinRefraction, GlassTokens.MaxRefraction),
        edgeHighlights = edgeHighlights.coerceIn(
            GlassTokens.MinEdgeHighlight,
            GlassTokens.MaxEdgeHighlight,
        ),
        dynamicTint = dynamicTint.coerceIn(GlassTokens.MinDynamicTint, GlassTokens.MaxDynamicTint),
    )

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
