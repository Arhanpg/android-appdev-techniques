package com.example.graphics.reference

data class Vec2(val x: Float, val y: Float)

/**
 * CPU-side mesh data ready to be copied into OpenGL NIO buffers.
 * Positions are XYZ triples, colors are RGBA quadruples, and indices are
 * unsigned 16-bit vertex references stored in Kotlin Short values.
 */
data class IndexedColorMesh(
    val positions: FloatArray,
    val colors: FloatArray,
    val indices: ShortArray,
    val pairedSampleCount: Int
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3
}

/**
 * GL-independent reference implementation of the lecture's two-boundary
 * Bézier ribbon. Geometry and index generation can be tested before upload.
 */
object BezierRibbonMesh {

    fun evaluate(
        p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, t: Float
    ): Vec2 {
        require(t in 0f..1f) { "Bezier parameter t must be between 0 and 1" }

        val u = 1f - t
        val uu = u * u
        val tt = t * t
        val w0 = uu * u
        val w1 = 3f * t * uu
        val w2 = 3f * tt * u
        val w3 = tt * t

        return Vec2(
            w0 * p0.x + w1 * p1.x + w2 * p2.x + w3 * p3.x,
            w0 * p0.y + w1 * p1.y + w2 * p2.y + w3 * p3.y
        )
    }

    /**
     * Seven points describe two cubic segments:
     * P0,P1,P2,P3 and P3,P4,P5,P6.
     * The second segment's first point is skipped to avoid duplicate P3.
     * N subdivisions per segment produce 2N+1 connected samples.
     */
    fun sampleTwoSegmentCurve(
        controlPoints: List<Vec2>,
        subdivisionsPerSegment: Int
    ): List<Vec2> {
        require(controlPoints.size == 7) {
            "A two-cubic S curve requires exactly seven control points"
        }
        require(subdivisionsPerSegment >= 1) {
            "At least one subdivision per cubic segment is required"
        }

        val first = sampleCubic(
            controlPoints[0], controlPoints[1],
            controlPoints[2], controlPoints[3],
            subdivisionsPerSegment
        )
        val second = sampleCubic(
            controlPoints[3], controlPoints[4],
            controlPoints[5], controlPoints[6],
            subdivisionsPerSegment
        )

        return first + second.drop(1)
    }

    private fun sampleCubic(
        p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, subdivisions: Int
    ): List<Vec2> {
        return (0..subdivisions).map { sample ->
            val t = sample.toFloat() / subdivisions.toFloat()
            evaluate(p0, p1, p2, p3, t)
        }
    }

    /**
     * Build an extruded ribbon between two matching S-shaped boundaries.
     *
     * Per sample pair, records are:
     * 0: P front (+Z), 1: Q front (+Z),
     * 2: P back (-Z),  3: Q back (-Z).
     *
     * Emits front, back, two long boundary walls and two end caps.
     * Face culling is not configured: validate winding in the renderer
     * before enabling culling.
     */
    fun buildExtrudedRibbon(
        curvePControlPoints: List<Vec2>,
        curveQControlPoints: List<Vec2>,
        subdivisionsPerSegment: Int = 32,
        halfDepth: Float = 0.3f,
        frontColor: FloatArray = floatArrayOf(1f, 0.9f, 0f, 1f),
        backColor: FloatArray = floatArrayOf(1f, 0f, 0f, 1f)
    ): IndexedColorMesh {
        require(curvePControlPoints.size == 7 && curveQControlPoints.size == 7) {
            "Both boundaries must contain seven control points"
        }
        require(halfDepth > 0f) { "halfDepth must be positive" }
        require(frontColor.size == 4 && backColor.size == 4) {
            "Front and back colors must each contain RGBA"
        }

        // One shared translation preserves the P/Q gap and sample alignment.
        val allControls = curvePControlPoints + curveQControlPoints
        val centerX = allControls.sumOf { it.x.toDouble() }.toFloat() / allControls.size
        val centerY = allControls.sumOf { it.y.toDouble() }.toFloat() / allControls.size

        val curveP = sampleTwoSegmentCurve(
            curvePControlPoints, subdivisionsPerSegment
        ).map { Vec2(it.x - centerX, it.y - centerY) }

        val curveQ = sampleTwoSegmentCurve(
            curveQControlPoints, subdivisionsPerSegment
        ).map { Vec2(it.x - centerX, it.y - centerY) }

        require(curveP.size == curveQ.size) {
            "The paired boundary curves must have identical sample counts"
        }

        val sampleCount = curveP.size
        val vertexCount = sampleCount * 4

        // GL_UNSIGNED_SHORT addresses vertex records 0..65,535.
        require(vertexCount <= 65_536) {
            "Mesh exceeds the 16-bit index range; use a 32-bit GLES 3.x path"
        }

        val positions = FloatArray(vertexCount * 3)
        val colors = FloatArray(vertexCount * 4)

        fun writePosition(vertexIndex: Int, point: Vec2, z: Float) {
            val offset = vertexIndex * 3
            positions[offset] = point.x
            positions[offset + 1] = point.y
            positions[offset + 2] = z
        }

        fun writeColor(vertexIndex: Int, rgba: FloatArray) {
            val offset = vertexIndex * 4
            for (channel in 0 until 4) {
                colors[offset + channel] = rgba[channel]
            }
        }

        for (sample in 0 until sampleCount) {
            val base = sample * 4
            writePosition(base, curveP[sample], halfDepth)
            writePosition(base + 1, curveQ[sample], halfDepth)
            writePosition(base + 2, curveP[sample], -halfDepth)
            writePosition(base + 3, curveQ[sample], -halfDepth)

            writeColor(base, frontColor)
            writeColor(base + 1, frontColor)
            writeColor(base + 2, backColor)
            writeColor(base + 3, backColor)
        }

        // Each interval contributes 8 triangles = 24 indices.
        // The two closing caps contribute 4 triangles = 12 indices.
        val indexCount = (sampleCount - 1) * 24 + 12
        val indices = ShortArray(indexCount)
        var cursor = 0

        fun triangle(a: Int, b: Int, c: Int) {
            indices[cursor++] = a.toShort()
            indices[cursor++] = b.toShort()
            indices[cursor++] = c.toShort()
        }

        for (sample in 0 until sampleCount - 1) {
            val current = sample * 4
            val next = (sample + 1) * 4

            val pFront = current
            val qFront = current + 1
            val pBack = current + 2
            val qBack = current + 3
            val pFrontNext = next
            val qFrontNext = next + 1
            val pBackNext = next + 2
            val qBackNext = next + 3

            // Front ribbon patch.
            triangle(pFront, qFront, pFrontNext)
            triangle(qFront, pFrontNext, qFrontNext)

            // Back patch with reversed winding.
            triangle(pBack, pBackNext, qBack)
            triangle(qBack, pBackNext, qBackNext)

            // Side wall along boundary P.
            triangle(pFront, pBack, pFrontNext)
            triangle(pBack, pBackNext, pFrontNext)

            // Side wall along boundary Q.
            triangle(qFront, qFrontNext, qBack)
            triangle(qBack, qFrontNext, qBackNext)
        }

        // Start cap closes the first paired sample.
        triangle(0, 2, 1)
        triangle(1, 2, 3)

        // End cap closes the final paired sample.
        val end = (sampleCount - 1) * 4
        triangle(end, end + 1, end + 2)
        triangle(end + 1, end + 3, end + 2)

        check(cursor == indices.size) {
            "Internal index count mismatch: wrote " + cursor + " of " + indices.size
        }

        return IndexedColorMesh(
            positions = positions,
            colors = colors,
            indices = indices,
            pairedSampleCount = sampleCount
        )
    }
}

/** Control points transcribed from the supplied lecture screenshots. */
object CourseSCurveExamples {
    val curveP = listOf(
        Vec2(2f, 0f),
        Vec2(3.2f, 0f),
        Vec2(4f, 0.8f),
        Vec2(2.8f, 1.3f),
        Vec2(2f, 1.5f),
        Vec2(2f, 2f),
        Vec2(3.2f, 2f)
    )

    val curveQ = listOf(
        Vec2(2f, 0.2f),
        Vec2(2.2f, 0.2f),
        Vec2(3.6f, 0.4f),
        Vec2(2.8f, 1f),
        Vec2(1.5f, 1.5f),
        Vec2(1.6f, 2.2f),
        Vec2(3.2f, 2.2f)
    )
}
