package com.example.virtualglobe

import org.junit.Assert.assertEquals
import org.junit.Test

class GlobeOrientationTest {
    private val epsilon = 1e-4f

    @Test
    fun convertsRadiansToDegrees() {
        val orientation = GlobeOrientation.fromRadians(
            azimuth = (Math.PI / 2.0).toFloat(),
            pitch = (Math.PI / 4.0).toFloat(),
            roll = (-Math.PI / 2.0).toFloat()
        )

        assertEquals(90f, orientation.azimuthDegrees, epsilon)
        assertEquals(45f, orientation.pitchDegrees, epsilon)
        assertEquals(-90f, orientation.rollDegrees, epsilon)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteAngles() {
        GlobeOrientation.fromRadians(Float.NaN, 0f, 0f)
    }

    @Test
    fun preservesZeroOrientation() {
        val orientation = GlobeOrientation.fromRadians(0f, 0f, 0f)

        assertEquals(0f, orientation.azimuthDegrees, epsilon)
        assertEquals(0f, orientation.pitchDegrees, epsilon)
        assertEquals(0f, orientation.rollDegrees, epsilon)
    }
}
