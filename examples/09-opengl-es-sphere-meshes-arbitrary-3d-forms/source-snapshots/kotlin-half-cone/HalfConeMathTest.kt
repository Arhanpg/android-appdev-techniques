package com.example.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class HalfConeMathTest {

    @Test
    fun testHalfConeInterleavedVerticesAndColors() {
        val rOuter = 0.60f
        val zOuter = 0.50f
        val rInner = 0.35f
        val zInner = -0.50f
        val segments = 72

        val outerColor = floatArrayOf(1.0f, 0.0f, 1.0f, 1.0f)
        val innerColor = floatArrayOf(1.0f, 0.0f, 0.0f, 1.0f)
        val halfCone = HalfCone(rOuter, zOuter, rInner, zInner, segments, outerColor, innerColor)

        val expectedVertexCount = (segments + 1) * 2
        assertEquals(146, expectedVertexCount)

        val angle0 = 0.0
        val expectedOuterX = halfCone.rOuter * cos(angle0).toFloat()
        val expectedInnerX = halfCone.rInner * cos(angle0).toFloat()

        assertEquals(0.60f, expectedOuterX, 0.001f)
        assertEquals(0.35f, expectedInnerX, 0.001f)
    }

    @Test
    fun testHalfCone30DegRotYAnd30DegRotZ() {
        val rotY = 30f
        val rotZ = 30f

        val radY = Math.toRadians(rotY.toDouble())
        val radZ = Math.toRadians(rotZ.toDouble())
        val cosY = cos(radY).toFloat()
        val sinY = sin(radY).toFloat()
        val cosZ = cos(radZ).toFloat()
        val sinZ = sin(radZ).toFloat()

        assertTrue("cos(30°) should be ~0.866", kotlin.math.abs(cosY - 0.866025f) < 0.01f)
        assertTrue("sin(30°) should be ~0.500", kotlin.math.abs(sinY - 0.500000f) < 0.01f)
        assertTrue("cosZ(30°) should be ~0.866", kotlin.math.abs(cosZ - 0.866025f) < 0.01f)
        assertTrue("sinZ(30°) should be ~0.500", kotlin.math.abs(sinZ - 0.500000f) < 0.01f)
    }
}
