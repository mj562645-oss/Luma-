package com.luma.core.glass.capabilities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Presets are offsets on the dials, not replacements. These tests pin the three
 * properties the settings screen promises: REGULAR changes nothing, every other preset
 * moves the dials the way its name says, and nothing can push a dial out of range.
 */
class GlassPresetTest {

    @Test
    fun `regular is the identity for every dial`() {
        for (tuning in SAMPLE_TUNINGS) {
            assertEquals(tuning, GlassPreset.REGULAR.apply(tuning))
        }
    }

    @Test
    fun `clear is more transparent and less intense than regular`() {
        val regular = GlassPreset.REGULAR.apply(GlassTuning.DEFAULT)
        val clear = GlassPreset.CLEAR.apply(GlassTuning.DEFAULT)

        assertTrue(clear.transparency > regular.transparency)
        assertTrue(clear.intensity < regular.intensity)
    }

    @Test
    fun `prominent is the least transparent preset`() {
        val byTransparency = GlassPreset.entries.map { it.apply(GlassTuning.DEFAULT).transparency }
        val prominent = GlassPreset.PROMINENT.apply(GlassTuning.DEFAULT).transparency

        byTransparency.forEach { assertTrue(prominent <= it) }
    }

    @Test
    fun `frosted has more blur than regular`() {
        assertTrue(
            GlassPreset.FROSTED.apply(GlassTuning.DEFAULT).blur >
                GlassPreset.REGULAR.apply(GlassTuning.DEFAULT).blur,
        )
    }

    @Test
    fun `tinted pushes the dynamic tint dial and nothing else that matters for tint`() {
        val tinted = GlassPreset.TINTED.apply(GlassTuning.DEFAULT)

        assertTrue(tinted.dynamicTint > GlassTuning.DEFAULT.dynamicTint)
        // 0.5 default + 0.30 offset, well inside the 0..1 range so no clamping is involved.
        assertEquals(0.80f, tinted.dynamicTint, 0.0001f)
    }

    @Test
    fun `every preset clamps each dial into its legal range`() {
        val corners = listOf(
            GlassTuning(intensity = 0f, blur = 0f, transparency = 0f, refraction = 0f, edgeHighlights = 0f, dynamicTint = 0f),
            GlassTuning(intensity = 1f, blur = 1f, transparency = GlassTokens.MaxTransparency, refraction = 1f, edgeHighlights = 1f, dynamicTint = 1f),
        )
        for (preset in GlassPreset.entries) {
            for (tuning in corners + SAMPLE_TUNINGS) {
                val applied = preset.apply(tuning)
                assertTrue("${preset.name} intensity ${applied.intensity}", applied.intensity in GlassTokens.MinIntensity..GlassTokens.MaxIntensity)
                assertTrue("${preset.name} blur ${applied.blur}", applied.blur in GlassTokens.MinBlur..GlassTokens.MaxBlur)
                assertTrue("${preset.name} transparency ${applied.transparency}", applied.transparency in GlassTokens.MinTransparency..GlassTokens.MaxTransparency)
                assertTrue("${preset.name} refraction ${applied.refraction}", applied.refraction in GlassTokens.MinRefraction..GlassTokens.MaxRefraction)
                assertTrue("${preset.name} edge ${applied.edgeHighlights}", applied.edgeHighlights in GlassTokens.MinEdgeHighlight..GlassTokens.MaxEdgeHighlight)
                assertTrue("${preset.name} tint ${applied.dynamicTint}", applied.dynamicTint in GlassTokens.MinDynamicTint..GlassTokens.MaxDynamicTint)
            }
        }
    }

    @Test
    fun `prominent at maximum transparency still stays inside the transparency ceiling`() {
        val applied = GlassPreset.PROMINENT.apply(
            GlassTuning.DEFAULT.copy(transparency = GlassTokens.MaxTransparency),
        )
        // 0.8 − 0.30 = 0.5 — legal without clamping, but the point is it never exceeds 0.8.
        assertTrue(applied.transparency <= GlassTokens.MaxTransparency)
        assertTrue(applied.transparency < GlassTokens.MaxTransparency)
    }

    @Test
    fun `a preset never produces a tuning that reads as disabled`() {
        for (preset in GlassPreset.entries) {
            for (tuning in SAMPLE_TUNINGS) {
                assertFalse("${preset.name} disabled glass", preset.apply(tuning).isEffectivelyDisabled)
            }
        }
    }

    @Test
    fun `an offset that would overshoot a dial ceiling is clamped not rejected`() {
        // FROSTED adds 0.28 blur on top of a dial already at 1.0 — the constructor would
        // throw for 1.28, so apply() must clamp first.
        val applied = GlassPreset.FROSTED.apply(GlassTuning.DEFAULT.copy(blur = GlassTokens.MaxBlur))
        assertEquals(GlassTokens.MaxBlur, applied.blur, 0.0001f)

        // CLEAR adds 0.30 transparency on top of the 0.8 ceiling.
        val clear = GlassPreset.CLEAR.apply(GlassTuning.DEFAULT.copy(transparency = GlassTokens.MaxTransparency))
        assertEquals(GlassTokens.MaxTransparency, clear.transparency, 0.0001f)
    }

    @Test
    fun `names resolve case insensitively and unknown names resolve to null`() {
        assertEquals(GlassPreset.FROSTED, GlassPreset.fromNameOrNull("frosted"))
        assertEquals(GlassPreset.FROSTED, GlassPreset.fromNameOrNull("FROSTED"))
        assertNull(GlassPreset.fromNameOrNull("TURBO"))
        assertNull(GlassPreset.fromNameOrNull(null))
        assertNull(GlassPreset.fromNameOrNull(""))
    }

    @Test
    fun `the five named presets exist exactly once each`() {
        val names = GlassPreset.entries.map { it.name }
        assertEquals(listOf("CLEAR", "FROSTED", "REGULAR", "TINTED", "PROMINENT"), names)
        assertEquals(names.size, names.toSet().size)
        assertTrue(GlassPreset.entries.all { it.label.isNotBlank() && it.description.isNotBlank() })
    }

    private companion object {
        /**
         * User-reachable dial combinations. `GlassTuning.DISABLED` is deliberately absent:
         * the app never offsets it with a preset (App Glass off → flat panel, full stop),
         * and CLEAR applied to it would legitimately read as disabled again.
         */
        val SAMPLE_TUNINGS = listOf(
            GlassTuning.DEFAULT,
            GlassTuning(intensity = 0.2f, blur = 0.9f, transparency = 0.1f, refraction = 0.5f, edgeHighlights = 0.3f, dynamicTint = 0.8f),
            GlassTuning(intensity = 0.95f, blur = 0.05f, transparency = 0.75f, refraction = 0.1f, edgeHighlights = 0.95f, dynamicTint = 0.05f),
        )
    }
}
