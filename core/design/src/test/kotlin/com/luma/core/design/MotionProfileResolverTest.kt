package com.luma.core.design

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.IntOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The motion ladder must be predictable from three facts alone — which is exactly why
 * it is a pure function. These tests pin the precedence order: the user's own system
 * setting wins over anything Luma would otherwise decide.
 */
class MotionProfileResolverTest {

    @Test
    fun `capable device at full battery gets full motion`() {
        assertEquals(MotionProfile.Full, MotionProfileResolver.resolve(false, false, 1f))
    }

    @Test
    fun `low memory device is reduced to the reduced profile`() {
        assertEquals(MotionProfile.Reduced, MotionProfileResolver.resolve(true, false, 1f))
    }

    @Test
    fun `battery saver is reduced to the reduced profile`() {
        assertEquals(MotionProfile.Reduced, MotionProfileResolver.resolve(false, true, 1f))
    }

    @Test
    fun `system animations disabled wins over every other combination`() {
        for (lowRam in listOf(false, true)) {
            for (powerSave in listOf(false, true)) {
                val profile = MotionProfileResolver.resolve(lowRam, powerSave, 0f)
                assertEquals(MotionProfile.Disabled, profile)
                assertFalse(profile.isAnimationEnabled)
            }
        }
    }

    @Test
    fun `negative system scale is treated as disabled rather than trusted`() {
        assertEquals(MotionProfile.Disabled, MotionProfileResolver.resolve(false, false, -1f))
    }

    @Test
    fun `full profile keeps base durations and reduced scales them down`() {
        assertEquals(LumaMotion.DurationMedium, MotionProfile.Full.duration(LumaMotion.DurationMedium))
        assertEquals(156, MotionProfile.Reduced.duration(LumaMotion.DurationMedium))
        assertTrue(MotionProfile.Reduced.duration(LumaMotion.DurationMedium) < LumaMotion.DurationMedium)
    }

    @Test
    fun `disabled profile yields zero duration for every base`() {
        assertEquals(0, MotionProfile.Disabled.duration(LumaMotion.DurationShort))
        assertEquals(0, MotionProfile.Disabled.duration(LumaMotion.DurationLong))
    }

    @Test
    fun `very small scale never produces a zero or negative duration`() {
        val tiny = MotionProfile(scale = 0.001f)
        assertEquals(1, tiny.duration(LumaMotion.DurationShort))
        assertTrue(tiny.isAnimationEnabled)
    }

    @Test
    fun `spec is a tween of the scaled duration when animation is enabled`() {
        val full = MotionProfile.Full.spec<Float>(LumaMotion.DurationMedium)
        val reduced = MotionProfile.Reduced.spec<IntOffset>(LumaMotion.DurationMedium)

        assertTrue(full is TweenSpec<*>)
        assertEquals(LumaMotion.DurationMedium, (full as TweenSpec<Float>).durationMillis)
        assertTrue(reduced is TweenSpec<*>)
        assertEquals(156, (reduced as TweenSpec<IntOffset>).durationMillis)
    }

    @Test
    fun `spec is a snap when animation is disabled`() {
        assertTrue(MotionProfile.Disabled.spec<Float>(LumaMotion.DurationLong) is SnapSpec<*>)
    }

    @Test
    fun `the four shipped profiles are ordered by scale`() {
        val scales = listOf(
            MotionProfile.Disabled.scale,
            MotionProfile.Minimal.scale,
            MotionProfile.Reduced.scale,
            MotionProfile.Full.scale,
        )
        assertEquals(scales.sorted(), scales)
    }
}
