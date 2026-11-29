package com.movtery.zalithlauncher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionSpecTest {

    @Test
    fun highKeepsDurations() {
        val spec = MotionSpec.resolve(AnimationQuality.HIGH, false, false, false)
        assertEquals(300, spec.durationOf(300))
    }

    @Test
    fun balancedShortensDurations() {
        val spec = MotionSpec.resolve(AnimationQuality.BALANCED, false, false, false)
        assertEquals(210, spec.durationOf(300))
    }

    @Test
    fun performanceShortensDurationsMore() {
        val spec = MotionSpec.resolve(AnimationQuality.PERFORMANCE, false, false, false)
        assertEquals(120, spec.durationOf(300))
    }

    @Test
    fun autoUsesHighOnNormalRam() {
        val spec = MotionSpec.resolve(AnimationQuality.AUTO, false, false, false)
        assertEquals(300, spec.durationOf(300))
    }

    @Test
    fun autoUsesBalancedOnLowRam() {
        val spec = MotionSpec.resolve(AnimationQuality.AUTO, false, false, true)
        assertEquals(210, spec.durationOf(300))
    }

    @Test
    fun reducedMotionClampsLongDurationsAndKeepsShortOnes() {
        val spec = MotionSpec.resolve(AnimationQuality.HIGH, true, false, false)
        assertEquals(MotionSpec.REDUCED_MAX_MS, spec.durationOf(300))
        assertEquals(50, spec.durationOf(50))
    }

    @Test
    fun systemAnimationsOffCountsAsReduced() {
        val spec = MotionSpec.resolve(AnimationQuality.HIGH, false, true, false)
        assertTrue(spec.reduced)
    }

    @Test
    fun zeroDurationStaysZero() {
        assertEquals(0, MotionSpec.resolve(AnimationQuality.HIGH, true, false, false).durationOf(0))
        assertEquals(0, MotionSpec.resolve(AnimationQuality.PERFORMANCE, false, false, false).durationOf(0))
    }

    @Test
    fun loopsOnlyOutsidePerformanceAndReduced() {
        assertTrue(MotionSpec.resolve(AnimationQuality.HIGH, false, false, false).loops)
        assertTrue(MotionSpec.resolve(AnimationQuality.BALANCED, false, false, false).loops)
        assertFalse(MotionSpec.resolve(AnimationQuality.PERFORMANCE, false, false, false).loops)
        assertFalse(MotionSpec.resolve(AnimationQuality.HIGH, true, false, false).loops)
    }
}
