package com.example.opengl.lesson14

/**
 * CPU-side reference equations for unit tests and learning.
 * Inputs are straight-alpha RGBA vectors in the 0..1 range.
 */
object BlendMath {
    /**
     * Standard source-over RGB compositing with a mathematically composited
     * output alpha (the equivalent alpha-channel rule of glBlendFuncSeparate).
     */
    fun sourceOver(source: FloatArray, destination: FloatArray): FloatArray {
        require(source.size == 4 && destination.size == 4)
        val alpha = source[3].coerceIn(0f, 1f)
        val remainder = 1f - alpha

        return floatArrayOf(
            source[0] * alpha + destination[0] * remainder,
            source[1] * alpha + destination[1] * remainder,
            source[2] * alpha + destination[2] * remainder,
            alpha + destination[3] * remainder
        )
    }

    /**
     * The uploaded Test2 sample's RGB equation:
     * GL_ONE, GL_ONE_MINUS_CONSTANT_ALPHA with constant alpha = k.
     * RGBout = RGBsource + (1-k) * RGBdestination.
     */
    fun constantDestinationAttenuation(
        source: FloatArray,
        destination: FloatArray,
        constantAlpha: Float
    ): FloatArray {
        require(source.size == 4 && destination.size == 4)
        require(constantAlpha in 0f..1f)

        val destinationFactor = 1f - constantAlpha
        return FloatArray(4) { channel ->
            source[channel] + destination[channel] * destinationFactor
        }
    }

    /** Signed twice-area of a 2D triangle. Positive means CCW in +Y-up space. */
    fun signedArea2D(
        ax: Float, ay: Float,
        bx: Float, by: Float,
        cx: Float, cy: Float
    ): Float {
        return (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
    }
}
