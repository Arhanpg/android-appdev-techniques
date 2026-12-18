package com.example.graphics.sphere

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class SphereConnectorMeshTest {

    @Test
    fun fullSphereHasExpectedGridAndIndexCounts() {
        val mesh = SphereConnectorMeshBuilder.buildSphere(
            radius = 2f,
            latitudeSegments = 30,
            longitudeSegments = 30
        )

        assertEquals(31 * 31, mesh.vertexCount)
        assertEquals(30 * 30 * 6, mesh.indexCount)
        assertEquals(30 * 30 * 2, mesh.triangleCount)
        assertTrue(mesh.indices.all {
            val index = it.toUnsignedIndex()
            index in 0 until mesh.vertexCount
        })
    }

    @Test
    fun everySphereVertexLiesOnTheRequestedRadius() {
        val radius = 2.5f
        val centerY = 3f
        val mesh = SphereConnectorMeshBuilder.buildSphere(
            radius = radius,
            latitudeSegments = 18,
            longitudeSegments = 24,
            centerY = centerY
        )

        for (vertex in 0 until mesh.vertexCount) {
            val p = vertex * 3
            val x = mesh.positions[p]
            val y = mesh.positions[p + 1] - centerY
            val z = mesh.positions[p + 2]
            val actualRadius = sqrt(x * x + y * y + z * z)
            assertEquals(radius, actualRadius, 0.0001f)
        }
    }

    @Test
    fun longitudeSeamIsDuplicatedAndGradientEndpointsAreCorrect() {
        val latitudes = 10
        val longitudes = 12
        val red = floatArrayOf(1f, 0f, 0f, 1f)
        val yellow = floatArrayOf(1f, 1f, 0f, 1f)

        val mesh = SphereConnectorMeshBuilder.buildSphere(
            radius = 1f,
            latitudeSegments = latitudes,
            longitudeSegments = longitudes,
            colorStart = red,
            colorEnd = yellow
        )

        val testRow = 5 // equator-adjacent row, not a degenerate pole row
        val first = testRow * (longitudes + 1)
        val duplicateSeam = first + longitudes
        for (axis in 0 until 3) {
            assertEquals(
                mesh.positions[first * 3 + axis],
                mesh.positions[duplicateSeam * 3 + axis],
                0.0001f
            )
        }

        for (channel in 0 until 4) {
            assertEquals(red[channel], mesh.colors[channel], 0.0001f)
            val lastColor = (mesh.vertexCount - 1) * 4 + channel
            assertEquals(yellow[channel], mesh.colors[lastColor], 0.0001f)
        }
    }

    @Test
    fun latitudePatchesCanLeaveMatchingOpeningsForConnector() {
        val upper = SphereConnectorMeshBuilder.buildSphere(
            radius = 2f,
            latitudeSegments = 30,
            longitudeSegments = 30,
            centerY = 3f,
            startRow = 0,
            endRow = 20
        )
        val lower = SphereConnectorMeshBuilder.buildSphere(
            radius = 2f,
            latitudeSegments = 30,
            longitudeSegments = 30,
            centerY = -3f,
            startRow = 10,
            endRow = 30
        )

        assertEquals(21 * 31, upper.vertexCount)
        assertEquals(20 * 30 * 6, upper.indexCount)
        assertEquals(21 * 31, lower.vertexCount)
        assertEquals(20 * 30 * 6, lower.indexCount)

        val profile = SphereConnectorMeshBuilder.lectureStyleConnectorProfile()
        assertEquals(2f, profile.first().centerY, 0.0001f)
        assertEquals(-2f, profile.last().centerY, 0.0001f)
        assertEquals(profile.first().radius, profile.last().radius, 0.0001f)
    }

    @Test
    fun connectorBuildsTwoTrianglesPerRingCell() {
        val profile = listOf(
            ConnectorRing(2f, 1.5f),
            ConnectorRing(0.5f, 0.8f),
            ConnectorRing(-2f, 1.5f)
        )
        val segments = 24
        val mesh = SphereConnectorMeshBuilder.buildConnector(
            rings = profile,
            longitudeSegments = segments
        )

        assertEquals(profile.size * (segments + 1), mesh.vertexCount)
        assertEquals((profile.size - 1) * segments * 6, mesh.indexCount)
        assertEquals((profile.size - 1) * segments * 2, mesh.triangleCount)
        assertTrue(mesh.indices.all {
            it.toUnsignedIndex() in 0 until mesh.vertexCount
        })
    }
}
