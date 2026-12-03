package com.luma.core.glass.capabilities

/**
 * A named Liquid Glass material.
 *
 * Presets are *role-based offsets* applied on top of the user's six dials, not absolute
 * values. That is deliberate: if a user lowers glass intensity, every preset follows,
 * and if they raise blur, every preset gets blurrier. A preset that ignored the dials
 * would produce a screen the settings screen could not explain.
 *
 * The five names mirror the roles a real design system needs rather than arbitrary
 * adjectives:
 *
 * | Preset | Role |
 * |---|---|
 * | [CLEAR] | Maximum transparency over calm content; the lightest glass Luma draws |
 * | [FROSTED] | Heavy blur, low tint — the classic "thick" material for busy backgrounds |
 * | [REGULAR] | The dials exactly as the user set them (no offset) |
 * | [TINTED] | Pushes the dynamic/wallpaper tint further into the surface |
 * | [PROMINENT] | Most opaque; guaranteed legibility for text over arbitrary imagery |
 */
enum class GlassPreset(
    val label: String,
    val description: String,
    val intensityDelta: Float,
    val blurDelta: Float,
    val transparencyDelta: Float,
    val refractionDelta: Float,
    val edgeHighlightDelta: Float,
    val dynamicTintDelta: Float,
) {
    CLEAR(
        label = "Clear",
        description = "Lightest glass: high transparency, high blur, thin edge.",
        intensityDelta = -0.18f,
        blurDelta = 0.12f,
        transparencyDelta = 0.30f,
        refractionDelta = 0.15f,
        edgeHighlightDelta = 0.10f,
        dynamicTintDelta = -0.10f,
    ),
    FROSTED(
        label = "Frosted",
        description = "Heavy blur with a light tint, for busy wallpapers.",
        intensityDelta = 0.10f,
        blurDelta = 0.28f,
        transparencyDelta = -0.08f,
        refractionDelta = -0.05f,
        edgeHighlightDelta = 0.15f,
        dynamicTintDelta = 0f,
    ),
    REGULAR(
        label = "Regular",
        description = "Your dials, exactly as set.",
        intensityDelta = 0f,
        blurDelta = 0f,
        transparencyDelta = 0f,
        refractionDelta = 0f,
        edgeHighlightDelta = 0f,
        dynamicTintDelta = 0f,
    ),
    TINTED(
        label = "Tinted",
        description = "Pulls more of the wallpaper colour into the surface.",
        intensityDelta = 0.06f,
        blurDelta = 0f,
        transparencyDelta = -0.05f,
        refractionDelta = 0f,
        edgeHighlightDelta = 0.05f,
        dynamicTintDelta = 0.30f,
    ),
    PROMINENT(
        label = "Prominent",
        description = "Most opaque — text stays legible over any content.",
        intensityDelta = 0.22f,
        blurDelta = -0.10f,
        transparencyDelta = -0.30f,
        refractionDelta = -0.10f,
        edgeHighlightDelta = 0.08f,
        dynamicTintDelta = 0f,
    ),
    ;

    /**
     * Applies this preset's offsets to [tuning], clamping every dial back into its legal
     * range so a preset can never push the renderer outside [GlassTokens].
     */
    fun apply(tuning: GlassTuning): GlassTuning {
        val base = tuning.coerced()
        return GlassTuning(
            intensity = (base.intensity + intensityDelta)
                .coerceIn(GlassTokens.MinIntensity, GlassTokens.MaxIntensity),
            blur = (base.blur + blurDelta).coerceIn(GlassTokens.MinBlur, GlassTokens.MaxBlur),
            transparency = (base.transparency + transparencyDelta)
                .coerceIn(GlassTokens.MinTransparency, GlassTokens.MaxTransparency),
            refraction = (base.refraction + refractionDelta)
                .coerceIn(GlassTokens.MinRefraction, GlassTokens.MaxRefraction),
            edgeHighlights = (base.edgeHighlights + edgeHighlightDelta)
                .coerceIn(GlassTokens.MinEdgeHighlight, GlassTokens.MaxEdgeHighlight),
            dynamicTint = (base.dynamicTint + dynamicTintDelta)
                .coerceIn(GlassTokens.MinDynamicTint, GlassTokens.MaxDynamicTint),
        )
    }

    companion object {
        fun fromNameOrNull(name: String?): GlassPreset? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
