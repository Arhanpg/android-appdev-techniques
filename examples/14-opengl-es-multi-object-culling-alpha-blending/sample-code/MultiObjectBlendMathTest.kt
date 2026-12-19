package com.example.opengl.lesson14

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    @Test
    fun cubeAndPyramidTrianglesUseOutwardWinding() {
        assertOutwardWinding(Cube3DObject.CUBE_VERTICES)
        assertOutwardWinding(Pyramid3DObject.PYRAMID_VERTICES)
    }

    private fun assertOutwardWinding(vertices: FloatArray) {
        assertEquals(0, vertices.size % 9)
        for (start in vertices.indices step 9) {
            val ax = vertices[start]
            val ay = vertices[start + 1]
            val az = vertices[start + 2]
            val ux = vertices[start + 3] - ax
            val uy = vertices[start + 4] - ay
            val uz = vertices[start + 5] - az
            val vx = vertices[start + 6] - ax
            val vy = vertices[start + 7] - ay
            val vz = vertices[start + 8] - az

            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val cx = (ax + vertices[start + 3] + vertices[start + 6]) / 3f
            val cy = (ay + vertices[start + 4] + vertices[start + 7]) / 3f
            val cz = (az + vertices[start + 5] + vertices[start + 8]) / 3f

            assertTrue(
                "Triangle at float offset $start must point away from the mesh origin.",
                nx * cx + ny * cy + nz * cz > 0f
            )
        }
    }

}
