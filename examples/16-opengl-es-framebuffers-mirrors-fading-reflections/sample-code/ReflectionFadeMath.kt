package com.example.framebuffereffects

import kotlin.math.exp

/**
 * CPU equivalent of the lecture's fragment-shader reflection fade.
 *
 * yPos is the normalised fragment Y coordinate plus the user-controlled
 * offset. The returned intensity is clamped to [0, 1].
 */
object ReflectionFadeMath {

    fun dimFactor(yPos: Float): Float {
        require(yPos.isFinite()) { "yPos must be finite." }

        val raw = 1.0 - 2.0 * exp(-6.0 * yPos.toDouble() * yPos.toDouble())
        return raw.coerceIn(0.0, 1.0).toFloat()
    }

    fun dimFactorFromFragmentY(
        fragmentY: Float,
        viewportHeight: Float,
        offset: Float
    ): Float {
        require(fragmentY.isFinite())
        require(viewportHeight.isFinite() && viewportHeight > 0f)
        require(offset.isFinite())

        val yPos = fragmentY / viewportHeight + offset
        return dimFactor(yPos)
    }
}
