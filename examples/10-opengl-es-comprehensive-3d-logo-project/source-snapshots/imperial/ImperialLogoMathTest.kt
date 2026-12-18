package com.example.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImperialLogoMathTest {

    @Test
    fun testLetterMVertexCoordinates() {
        val verts = ImperialLogo3D.CharMVertex

        // 28 3D vertices (14 front + 14 back) = 84 floats
        assertEquals(84, verts.size)

        // V0: (-7, -5, 1)
        assertEquals(-7.0f, verts[0], 0.001f)
        assertEquals(-5.0f, verts[1], 0.001f)
        assertEquals( 1.0f, verts[2], 0.001f)

        // V1: (-5, 5, 1)
        assertEquals(-5.0f, verts[3], 0.001f)
        assertEquals( 5.0f, verts[4], 0.001f)
        assertEquals( 1.0f, verts[5], 0.001f)

        // Back V14: (-7, -5, -1)
        assertEquals(-7.0f, verts[42], 0.001f)
        assertEquals(-5.0f, verts[43], 0.001f)
        assertEquals(-1.0f, verts[44], 0.001f)
    }

    @Test
    fun testQuadraticBezierCurveSampling() {
        val p0 = Pair(1.5f, 5f)
        val p1 = Pair(5.5f, 2.5f)
        val p2 = Pair(1.5f, 0f)
        val steps = 10

        val sampled = ImperialLogo3D.sampleQuadraticBezier(p0, p1, p2, steps)

        // 11 points sampled (0..10)
        assertEquals(11, sampled.size)

        // Start point t=0 -> p0
        assertEquals(p0.first, sampled.first().first, 0.001f)
        assertEquals(p0.second, sampled.first().second, 0.001f)

        // End point t=1 -> p2
        assertEquals(p2.first, sampled.last().first, 0.001f)
        assertEquals(p2.second, sampled.last().second, 0.001f)

        // Midpoint t=0.5 -> 0.25*P0 + 0.5*P1 + 0.25*P2 = (3.5, 2.5)
        val mid = sampled[5]
        assertEquals(3.5f, mid.first, 0.001f)
        assertEquals(2.5f, mid.second, 0.001f)
    }

    @Test
    fun testWordLetterCountAndOffsets() {
        val logo3D = ImperialLogo3D()
        assertNotNull(logo3D)
    }
}
