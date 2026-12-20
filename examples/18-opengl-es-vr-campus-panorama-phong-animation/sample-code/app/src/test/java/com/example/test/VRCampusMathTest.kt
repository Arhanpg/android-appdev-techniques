package com.example.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class VRCampusMathTest {

    @Test
    fun testSphereBackgroundGeometry() {
        val sphereData = SphericalVRBackground.buildSphereGeometry(50.0f, 36, 36)
        val verts = sphereData.first
        val uvs = sphereData.second
        val indices = sphereData.third

        // 37 * 37 vertices * 3 position coordinates = 4107 floats
        assertEquals(4107, verts.size)
        // 1369 vertices * 2 UV coordinates = 2738 floats
        assertEquals(2738, uvs.size)
        // 36 * 36 cells * 2 triangles * 3 indices = 7776 shorts
        assertEquals(7776, indices.size)
    }

    @Test
    fun testGoldenGorillaQuadVertices() {
        val verts = GoldenGorillaPlane.quadVertices

        assertEquals(30, verts.size)
        assertEquals(-0.8f, verts[2], 0.001f)
        assertEquals(-0.8f, verts[7], 0.001f)
        assertEquals(-0.8f, verts[12], 0.001f)
    }

    @Test
    fun testWanderingAvatarQuadVertices() {
        val verts = WanderingAvatarPlane.quadVertices

        assertEquals(30, verts.size)
        assertEquals(0.0f, verts[2], 0.001f)
        assertEquals(0.0f, verts[7], 0.001f)
    }

    @Test
    fun testRedPhongSphereLightLocationAndGeometry() {
        val redSphere = RedPhongSphere()
        assertNotNull(redSphere)

        assertEquals(0.0f, redSphere.lightPos[0], 0.001f)
        assertEquals(0.0f, redSphere.lightPos[1], 0.001f)
        assertEquals(-10.0f, redSphere.lightPos[2], 0.001f)

        assertEquals(1.0f, redSphere.redColor[0], 0.001f)
        assertEquals(0.0f, redSphere.redColor[1], 0.001f)
        assertEquals(0.0f, redSphere.redColor[2], 0.001f)

        val geo = RedPhongSphere.buildSphereGeometry(0.15f, 32, 32)
        assertEquals(33 * 33 * 3, geo.first.size)
        assertEquals(33 * 33 * 3, geo.second.size)
        assertEquals(32 * 32 * 6, geo.third.size)
    }

    @Test
    fun testStereoscopicFrustumShiftCalculation() {
        val iod = OpenGLVRCampusRenderer.DEFAULT_IOD
        val screenZ = -1.0f
        val nearZ = 0.1f

        val frustumShift = (iod / 2.0f) * (nearZ / kotlin.math.abs(screenZ))
        assertEquals(0.004f, frustumShift, 0.0001f)
    }
}
