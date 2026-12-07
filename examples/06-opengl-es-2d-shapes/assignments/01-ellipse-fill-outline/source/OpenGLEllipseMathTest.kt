package com.example.test

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class OpenGLEllipseMathTest {

    @Test
    fun testEllipseTrigonometricVertices() {
        val semiAxisA = 0.45f // Horizontal radius
        val semiAxisB = 0.70f // Vertical radius
        val segments = 72

        val totalVerts = segments + 2
        val coords = FloatArray(totalVerts * 3)

        // Center vertex
        coords[0] = 0f
        coords[1] = 0f
        coords[2] = 0f

        for (i in 0..segments) {
            val angle = (2.0 * Math.PI * i / segments).toFloat()
            val x = semiAxisA * cos(angle.toDouble()).toFloat()
            val y = semiAxisB * sin(angle.toDouble()).toFloat()

            val idx = (i + 1) * 3
            coords[idx] = x
            coords[idx + 1] = y
            coords[idx + 2] = 0f
        }

        // Check center vertex
        assertEquals(0f, coords[0], 0.001f)
        assertEquals(0f, coords[1], 0.001f)

        // Check perimeter vertex at angle 0° (i = 0) -> (0.45, 0.0, 0.0)
        assertEquals(0.45f, coords[3], 0.001f)
        assertEquals(0.00f, coords[4], 0.001f)

        // Check perimeter vertex at angle 90° (i = 18) -> (0.0, 0.70, 0.0)
        val idx90 = (18 + 1) * 3
        assertEquals(0.00f, coords[idx90], 0.01f)
        assertEquals(0.70f, coords[idx90 + 1], 0.01f)

        // Total floats = (72 + 2) * 3 = 222
        assertEquals(222, coords.size)
    }

    @Test
    fun testGlTriangleFanAndLineLoopCounts() {
        val segments = 72
        val totalTriangleFanCount = segments + 2
        val lineLoopCount = segments

        assertEquals(74, totalTriangleFanCount)
        assertEquals(72, lineLoopCount)
    }
}
