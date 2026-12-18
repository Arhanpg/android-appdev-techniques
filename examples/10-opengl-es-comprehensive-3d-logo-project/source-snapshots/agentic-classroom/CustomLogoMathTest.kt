package com.example.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CustomLogoMathTest {

    @Test
    fun testCubicBezierCurveSampling() {
        val p0 = Pair(0f, 0f)
        val p1 = Pair(5f, 10f)
        val p2 = Pair(10f, 10f)
        val p3 = Pair(15f, 0f)
        val steps = 10

        val sampled = AgenticClassroomLogo3D.sampleCubicBezier(p0, p1, p2, p3, steps)

        // 11 sampled points (0..10)
        assertEquals(11, sampled.size)

        // Start point t=0 -> P0
        assertEquals(p0.first, sampled.first().first, 0.001f)
        assertEquals(p0.second, sampled.first().second, 0.001f)

        // End point t=1 -> P3
        assertEquals(p3.first, sampled.last().first, 0.001f)
        assertEquals(p3.second, sampled.last().second, 0.001f)

        // Midpoint t=0.5 -> 0.125*P0 + 0.375*P1 + 0.375*P2 + 0.125*P3 = (7.5, 7.5)
        val mid = sampled[5]
        assertEquals(7.5f, mid.first, 0.001f)
        assertEquals(7.5f, mid.second, 0.001f)
    }

    @Test
    fun testArcBezierSampling() {
        val sampled = AgenticClassroomLogo3D.sampleArcBezier(0f, 0f, 4f, 4f, 0f, 180f, 8)

        // 9 points (0..8)
        assertEquals(9, sampled.size)

        // Start angle 0° -> (4, 0)
        assertEquals(4f, sampled.first().first, 0.01f)
        assertEquals(0f, sampled.first().second, 0.01f)

        // End angle 180° -> (-4, 0)
        assertEquals(-4f, sampled.last().first, 0.01f)
        assertEquals(0f, sampled.last().second, 0.01f)
    }

    @Test
    fun testLogoInstanceInitialization() {
        val logo = AgenticClassroomLogo3D()
        assertNotNull(logo)
    }
}
