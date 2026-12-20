package com.example.framebuffereffects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflectionFadeMathTest {

    @Test
    fun bottomOfGradientIsFullyDimmed() {
        assertEquals(0f, ReflectionFadeMath.dimFactor(0f), 1e-6f)
    }

    @Test
    fun fadeIncreasesAsYPositionMovesUp() {
        val low = ReflectionFadeMath.dimFactor(0.4f)
        val middle = ReflectionFadeMath.dimFactor(0.6f)
        val high = ReflectionFadeMath.dimFactor(0.9f)

        assertTrue(low < middle)
        assertTrue(middle < high)
    }

    @Test
    fun topApproachesFullConfiguredBrightness() {
        val top = ReflectionFadeMath.dimFactor(1f)
        assertTrue(top > 0.99f)
        assertTrue(top <= 1f)
    }

    @Test
    fun negativeRawIntensityIsClampedToZero() {
        assertEquals(0f, ReflectionFadeMath.dimFactor(0.1f), 1e-6f)
    }

    @Test
    fun offsetMovesTheFadeCurveUpward() {
        val withoutOffset =
            ReflectionFadeMath.dimFactorFromFragmentY(
                fragmentY = 300f,
                viewportHeight = 1000f,
                offset = 0f
            )

        val withOffset =
            ReflectionFadeMath.dimFactorFromFragmentY(
                fragmentY = 300f,
                viewportHeight = 1000f,
                offset = 0.3f
            )

        assertTrue(withOffset > withoutOffset)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroViewportHeight() {
        ReflectionFadeMath.dimFactorFromFragmentY(
            fragmentY = 10f,
            viewportHeight = 0f,
            offset = 0f
        )
    }
}
