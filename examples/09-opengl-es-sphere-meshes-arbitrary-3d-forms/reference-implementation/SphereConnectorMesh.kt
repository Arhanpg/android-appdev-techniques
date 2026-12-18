package com.example.graphics.sphere

/**
 * GL-independent mesh arrays. Positions are XYZ triples, colors are RGBA
 * quadruples, and indices are unsigned 16-bit references represented by Short.
 *
 * Use a direct ByteBuffer -> asFloatBuffer()/asShortBuffer() only when uploading
 * these arrays inside the GLSurfaceView GL thread.
 */
data class IndexedColorMesh(
    val positions: FloatArray,
    val colors: FloatArray,
    val indices: ShortArray
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3
    val indexCount: Int get() = indices.size

    init {
        require(positions.size % 3 == 0) { "Positions must contain XYZ triples" }
        require(colors.size % 4 == 0) { "Colors must contain RGBA quadruples" }
        require(colors.size / 4 == vertexCount) {
            "Position and color records must have the same vertex count"
        }
        require(indices.size % 3 == 0) { "Triangle index count must be divisible by 3" }
        require(vertexCount <= 65_536) {
            "16-bit index buffers can address at most 65,536 vertex records"
        }
        require(indices.all { decodeUnsignedShort(it) in 0 until vertexCount }) {
            "An index refers to a vertex outside the position array"
        }
    }

    companion object {
        fun decodeUnsignedShort(value: Short): Int = value.toInt() and 0xFFFF
    }
}

/** A cross-section of the connector, perpendicular to the Y axis. */
data class ConnectorRing(
    val centerY: Float,
    val radius: Float
)

/**
 * Generates UV-sphere-style latitude/longitude grids and ring-based connector
 * surfaces. The implementation uses no Android or OpenGL classes, so the
 * coordinate and index algorithms can be tested on the JVM.
 */
object SphereConnectorMeshBuilder {

    /**
     * Build a complete sphere, or a latitude patch when startRow/endRow are
     * restricted. The row numbers are global sphere latitude rows:
     * row 0 is the +Y pole; row latitudeSegments is the -Y pole.
     *
     * Each row includes longitudeSegments + 1 vertices. The last column
     * duplicates the first geometrical point to close the UV seam.
     */
    fun buildSphere(
        radius: Float,
        latitudeSegments: Int,
        longitudeSegments: Int,
        centerY: Float = 0f,
        startRow: Int = 0,
        endRow: Int = latitudeSegments,
        colorStart: FloatArray = floatArrayOf(1f, 0f, 0f, 1f),
        colorEnd: FloatArray = floatArrayOf(1f, 1f, 0f, 1f)
    ): IndexedColorMesh {
        require(radius > 0f && radius.isFinite()) { "Sphere radius must be finite and positive" }
        require(latitudeSegments >= 2) { "At least two latitude divisions are required" }
        require(longitudeSegments >= 3) { "At least three longitude divisions are required" }
        require(startRow in 0 until latitudeSegments) { "startRow is outside the sphere grid" }
        require(endRow in 1..latitudeSegments) { "endRow is outside the sphere grid" }
        require(startRow < endRow) { "A sphere patch must include at least one latitude band" }
        require(colorStart.size == 4 && colorEnd.size == 4) {
            "Color endpoints must each contain RGBA"
        }

        val rowCount = endRow - startRow + 1
        val columnCount = longitudeSegments + 1
        val vertexCount = rowCount * columnCount
        require(vertexCount <= 65_536) {
            "Sphere grid exceeds unsigned-short indexing; reduce subdivisions or use 32-bit indices"
        }

        val positions = FloatArray(vertexCount * 3)
        val colors = FloatArray(vertexCount * 4)
        var vertex = 0

        for (row in startRow..endRow) {
            // theta runs from north pole (0) to south pole (PI).
            val theta = row.toDouble() * Math.PI / latitudeSegments.toDouble()
            val sinTheta = kotlin.math.sin(theta)
            val cosTheta = kotlin.math.cos(theta)
            val latitudeColorT = row.toFloat() / latitudeSegments.toFloat()

            for (col in 0..longitudeSegments) {
                // phi makes one complete revolution around the Y axis.
                val phi = col.toDouble() * 2.0 * Math.PI / longitudeSegments.toDouble()
                val sinPhi = kotlin.math.sin(phi)
                val cosPhi = kotlin.math.cos(phi)

                // Unit-sphere coordinates matching the lecture's convention.
                val unitX = cosPhi * sinTheta
                val unitY = cosTheta
                val unitZ = sinPhi * sinTheta

                val p = vertex * 3
                positions[p] = (radius * unitX).toFloat()
                positions[p + 1] = (centerY + radius * unitY).toFloat()
                positions[p + 2] = (radius * unitZ).toFloat()

                val c = vertex * 4
                for (channel in 0 until 4) {
                    colors[c + channel] =
                        colorStart[channel] +
                        (colorEnd[channel] - colorStart[channel]) * latitudeColorT
                }
                vertex++
            }
        }

        // Every grid cell is a quad split into two outward-facing triangles.
        // The winding is chosen for the (x=cos(phi)sin(theta), y=cos(theta),
        // z=sin(phi)sin(theta)) coordinate convention.
        val indices = ShortArray((rowCount - 1) * longitudeSegments * 6)
        var cursor = 0
        for (localRow in 0 until rowCount - 1) {
            for (col in 0 until longitudeSegments) {
                val p0 = localRow * columnCount + col
                val p1 = p0 + columnCount
                val p0Next = p0 + 1
                val p1Next = p1 + 1

                indices[cursor++] = p0.toShort()
                indices[cursor++] = p0Next.toShort()
                indices[cursor++] = p1.toShort()

                indices[cursor++] = p0Next.toShort()
                indices[cursor++] = p1Next.toShort()
                indices[cursor++] = p1.toShort()
            }
        }

        return IndexedColorMesh(positions, colors, indices)
    }

    /**
     * Join a sequence of circular rings into a polygonal tube/connector.
     *
     * Ring points are sampled around Y using x = r*cos(phi), z = r*sin(phi).
     * Adjacent rings form a row of quads; each quad becomes two triangles.
     * The caller should make the first/last ring coincide with the selected
     * latitude boundary rings of the sphere patches.
     */
    fun buildConnector(
        rings: List<ConnectorRing>,
        longitudeSegments: Int,
        colorStart: FloatArray = floatArrayOf(0f, 1f, 0f, 1f),
        colorEnd: FloatArray = floatArrayOf(1f, 0f, 0f, 1f)
    ): IndexedColorMesh {
        require(rings.size >= 2) { "A connector needs at least two rings" }
        require(longitudeSegments >= 3) { "At least three longitude divisions are required" }
        require(rings.all { it.radius > 0f && it.radius.isFinite() && it.centerY.isFinite() }) {
            "Connector rings need finite positive radii and finite Y positions"
        }
        require(colorStart.size == 4 && colorEnd.size == 4) {
            "Color endpoints must each contain RGBA"
        }

        val columnCount = longitudeSegments + 1
        val vertexCount = rings.size * columnCount
        require(vertexCount <= 65_536) {
            "Connector exceeds unsigned-short indexing; reduce subdivisions or use 32-bit indices"
        }

        val positions = FloatArray(vertexCount * 3)
        val colors = FloatArray(vertexCount * 4)
        var vertex = 0

        for (ringIndex in rings.indices) {
            val ring = rings[ringIndex]
            val colorT = ringIndex.toFloat() / (rings.size - 1).toFloat()

            for (col in 0..longitudeSegments) {
                val phi = col.toDouble() * 2.0 * Math.PI / longitudeSegments.toDouble()
                val x = ring.radius * kotlin.math.cos(phi).toFloat()
                val z = ring.radius * kotlin.math.sin(phi).toFloat()

                val p = vertex * 3
                positions[p] = x
                positions[p + 1] = ring.centerY
                positions[p + 2] = z

                val c = vertex * 4
                for (channel in 0 until 4) {
                    colors[c + channel] =
                        colorStart[channel] +
                        (colorEnd[channel] - colorStart[channel]) * colorT
                }
                vertex++
            }
        }

        val indices = ShortArray((rings.size - 1) * longitudeSegments * 6)
        var cursor = 0
        for (ring in 0 until rings.size - 1) {
            for (col in 0 until longitudeSegments) {
                val p0 = ring * columnCount + col
                val p1 = p0 + columnCount
                val p0Next = p0 + 1
                val p1Next = p1 + 1

                // Outward winding for the supplied ring order and Y profile.
                indices[cursor++] = p0.toShort()
                indices[cursor++] = p0Next.toShort()
                indices[cursor++] = p1.toShort()

                indices[cursor++] = p0Next.toShort()
                indices[cursor++] = p1Next.toShort()
                indices[cursor++] = p1.toShort()
            }
        }

        return IndexedColorMesh(positions, colors, indices)
    }

    /**
     * Profile inspired by the lecture's extracted latitude rings. The endpoint
     * rings match latitude 20 of the upper sphere (centerY=+3) and latitude 10
     * of the lower sphere (centerY=-3), for radius 2 and 30 latitude divisions.
     *
     * The intermediate rings narrow the connector toward its central neck.
     * They are explicit design parameters, not a universal shape formula.
     */
    fun lectureStyleConnectorProfile(
        sphereRadius: Float = 2f,
        centerDistance: Float = 3f,
        latitudeSegments: Int = 30
    ): List<ConnectorRing> {
        require(sphereRadius > 0f && centerDistance > 0f && latitudeSegments >= 2)
        val topTheta = 20.0 * Math.PI / latitudeSegments.toDouble()
        val bottomTheta = 10.0 * Math.PI / latitudeSegments.toDouble()

        val topY = centerDistance + sphereRadius * kotlin.math.cos(topTheta).toFloat()
        val bottomY = -centerDistance + sphereRadius * kotlin.math.cos(bottomTheta).toFloat()
        val attachRadius = sphereRadius * kotlin.math.sin(topTheta).toFloat()

        // The two inner profile rings are design controls analogous to the
        // lecture's ring[] samples and radius scaling.
        return listOf(
            ConnectorRing(topY, attachRadius),
            ConnectorRing(0.6f * centerDistance / 3f, sphereRadius * 0.50f),
            ConnectorRing(0.2f * centerDistance / 3f, sphereRadius * 0.4330127f),
            ConnectorRing(-0.2f * centerDistance / 3f, sphereRadius * 0.4330127f),
            ConnectorRing(-0.6f * centerDistance / 3f, sphereRadius * 0.50f),
            ConnectorRing(bottomY, attachRadius)
        )
    }
}

/** Decode a Short value as the unsigned index value passed to GL_UNSIGNED_SHORT. */
fun Short.toUnsignedIndex(): Int = toInt() and 0xFFFF
