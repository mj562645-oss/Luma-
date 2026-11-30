package com.luma.core.glass.capabilities

/**
 * The three Luma Glass rendering profiles.
 *
 * A profile is a *capability decision*, not a user preference: the recommended
 * profile is derived from what the device can actually do (see
 * [RenderingProfileRecommender]) and a user may only move down the ladder, or up to
 * the point the device supports.
 */
enum class RenderingProfile {
    /**
     * Maximum supported blur quality, layered depth and adaptive material response.
     * Requires RenderEffect blur plus enough GPU headroom to pay for a second pass.
     */
    ULTRA,

    /**
     * Moderate blur, optimised transparency and shadows. The default profile and the
     * best quality/performance balance on mid-range hardware.
     */
    BALANCED,

    /**
     * Reduced blur and rendering complexity. Simulated depth with lightweight
     * gradients, no backdrop re-rendering. Intended for Android 8–11 and low-RAM
     * devices so they still get a usable, coherent glass language.
     */
    LITE,
    ;

    val isHighestQuality: Boolean get() = this == ULTRA

    /** Ordered from most to least expensive, used by "step down" degradation logic. */
    fun cheaper(): RenderingProfile? = when (this) {
        ULTRA -> BALANCED
        BALANCED -> LITE
        LITE -> null
    }

    companion object {
        fun fromNameOrNull(name: String?): RenderingProfile? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
