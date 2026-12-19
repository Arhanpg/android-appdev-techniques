package com.example.opengl.lesson14

import org.junit.Assert.assertEquals
import org.junit.Test

class MultiObjectBlendMathTest {
    private val epsilon = 1e-6f

    @Test
    fun halfTransparentRedOverOpaqueBlueProducesPurple() {
        val result = BlendMath.sourceOver(
            floatArrayOf(1f, 0f, 0f, 0.5f),
            floatArrayOf(0f, 0f, 1f, 1f)
        )

        assertEquals(0.5f, result[0], epsilon)
        assertEquals(0f, result[1], epsilon)
        assertEquals(0.5f, result[2], epsilon)
        assertEquals(1f, result[3], epsilon)
    }

    @Test
    fun zeroAlphaSourceLeavesDestinationUnchanged() {
        val destination = floatArrayOf(0.1f, 0.3f, 0.7f, 1f)
        val result = BlendMath.sourceOver(
            floatArrayOf(1f, 0f, 0f, 0f),
            destination
        )
        for (i in 0..3) assertEquals(destination[i], result[i], epsilon)
    }

    @Test
    fun fullAlphaSourceCoversDestination() {
        val source = floatArrayOf(0.8f, 0.2f, 0.1f, 1f)
        val result = BlendMath.sourceOver(
            source,
            floatArrayOf(0f, 0f, 1f, 1f)
        )
        for (i in 0..3) assertEquals(source[i], result[i], epsilon)
    }

    @Test
    fun suppliedConstantAlphaBlendUsesDestinationFactorPointSixFive() {
        val result = BlendMath.constantDestinationAttenuation(
            source = floatArrayOf(0f, 0f, 1f, 0.55f),
            destination = floatArrayOf(1f, 0f, 0f, 1f),
            constantAlpha = 0.35f
        )

        assertEquals(0.65f, result[0], epsilon)
        assertEquals(0f, result[1], epsilon)
        assertEquals(1f, result[2], epsilon)
    }

    @Test
    fun reversingTwoTriangleVerticesReversesWindingSign() {
        val ccw = BlendMath.signedArea2D(
            0f, 0f,
            1f, 0f,
            0f, 1f
        )
        val cw = BlendMath.signedArea2D(
            0f, 0f,
            0f, 1f,
            1f, 0f
        )

        assertEquals(1f, ccw, epsilon)
        assertEquals(-1f, cw, epsilon)
    }

    @Test
    fun suppliedCubeAndPyramidHaveExpectedTriangleCounts() {
        assertEquals(36 * 3, Cube3DObject.CUBE_VERTICES.size)
        assertEquals(12 * 3, Pyramid3DObject.PYRAMID_VERTICES.size)
    }
}
