package com.example.graphics.reference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BezierRibbonMeshTest {

    @Test
    fun cubicBezierIncludesBothEndpoints() {
        val p0 = Vec2(0f, 0f)
        val p1 = Vec2(0f, 10f)
        val p2 = Vec2(10f, 15f)
        val p3 = Vec2(30f, 15f)

        val start = BezierRibbonMesh.evaluate(p0, p1, p2, p3, 0f)
        val sample = BezierRibbonMesh.evaluate(p0, p1, p2, p3, 0.1f)
        val end = BezierRibbonMesh.evaluate(p0, p1, p2, p3, 1f)

        assertEquals(0f, start.x, 0.0001f)
        assertEquals(0f, start.y, 0.0001f)
        assertEquals(0.3f, sample.x, 0.0001f)
        assertEquals(2.85f, sample.y, 0.0001f)
        assertEquals(30f, end.x, 0.0001f)
        assertEquals(15f, end.y, 0.0001f)
    }

    @Test
    fun twoSegmentsShareExactlyOneJoinSample() {
        val samples = BezierRibbonMesh.sampleTwoSegmentCurve(
            CourseSCurveExamples.curveP,
            subdivisionsPerSegment = 10
        )

        assertEquals(21, samples.size)
        assertEquals(CourseSCurveExamples.curveP[3], samples[10])
        assertEquals(CourseSCurveExamples.curveP[0], samples.first())
        assertEquals(CourseSCurveExamples.curveP[6], samples.last())
    }

    @Test
    fun meshArraysAndIndexCountsAreConsistent() {
        val mesh = BezierRibbonMesh.buildExtrudedRibbon(
            CourseSCurveExamples.curveP,
            CourseSCurveExamples.curveQ,
            subdivisionsPerSegment = 10,
            halfDepth = 0.3f
        )

        // 10 subdivisions on each of two joined segments = 21 paired samples.
        assertEquals(21, mesh.pairedSampleCount)

        // Four records per paired sample: P-front, Q-front, P-back, Q-back.
        assertEquals(84, mesh.vertexCount)
        assertEquals(84 * 3, mesh.positions.size)
        assertEquals(84 * 4, mesh.colors.size)

        // 20 intervals × 8 triangles + 4 end-cap triangles = 164 triangles.
        assertEquals(164, mesh.triangleCount)
        assertEquals(492, mesh.indices.size)

        val decodedIndices = mesh.indices.map { it.toInt() and 0xFFFF }
        assertTrue(decodedIndices.all { it in 0 until mesh.vertexCount })
    }

    @Test
    fun frontAndBackColorRecordsArePreserved() {
        val front = floatArrayOf(1f, 0.9f, 0f, 1f)
        val back = floatArrayOf(1f, 0f, 0f, 1f)

        val mesh = BezierRibbonMesh.buildExtrudedRibbon(
            CourseSCurveExamples.curveP,
            CourseSCurveExamples.curveQ,
            subdivisionsPerSegment = 3,
            frontColor = front,
            backColor = back
        )

        for (sample in 0 until mesh.pairedSampleCount) {
            val vertexBase = sample * 4
            val frontColorOffset = vertexBase * 4
            val backColorOffset = (vertexBase + 2) * 4

            for (channel in 0 until 4) {
                assertEquals(front[channel], mesh.colors[frontColorOffset + channel], 0f)
                assertEquals(back[channel], mesh.colors[backColorOffset + channel], 0f)
            }
        }
    }
}
