package com.example.stereoview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OffAxisStereoProjectionTest {

    @Test
    fun lectureFrustumShiftMatchesTheExpectedValue() {
        // (0.5 / 2) * (1 / 5) = 0.05 world units.
        val shift = OffAxisStereoProjection.frustumShiftFromScreenZ(
            iod = 0.5f,
            nearZ = 1f,
            screenZ = -5f
        )

        assertEquals(0.05f, shift, 1e-6f)
    }

    @Test
    fun eyeOffsetsAreSymmetric() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 400,
            iod = 0.64f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        assertEquals(
            -0.32f,
            pair.left.eyeOffsetX,
            1e-6f
        )
        assertEquals(
            0.32f,
            pair.right.eyeOffsetX,
            1e-6f
        )
    }

    @Test
    fun leftAndRightFrustumCentersHaveOppositeSigns() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 800,
            eyeViewportHeight = 600,
            iod = 0.5f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        assertEquals(
            pair.frustumShift,
            pair.left.frustum.centerX,
            1e-6f
        )
        assertEquals(
            -pair.frustumShift,
            pair.right.frustum.centerX,
            1e-6f
        )
        assertEquals(
            pair.left.frustum.width,
            pair.right.frustum.width,
            1e-6f
        )
    }

    @Test
    fun convergencePlaneHasZeroHorizontalDisparity() {
        val convergence = 5f
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 600,
            iod = 0.5f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = convergence
        )

        val leftNdc = pair.left.projectHorizontalNdc(
            worldX = 0f,
            depth = convergence
        )
        val rightNdc = pair.right.projectHorizontalNdc(
            worldX = 0f,
            depth = convergence
        )

        assertEquals(0f, leftNdc, 1e-6f)
        assertEquals(0f, rightNdc, 1e-6f)
    }

    @Test
    fun nearerPointHasOppositeHorizontalDisparityInEachEye() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 600,
            iod = 0.5f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        val leftNdc = pair.left.projectHorizontalNdc(
            worldX = 0f,
            depth = 3f
        )
        val rightNdc = pair.right.projectHorizontalNdc(
            worldX = 0f,
            depth = 3f
        )

        assertTrue(leftNdc > 0f)
        assertTrue(rightNdc < 0f)
        assertEquals(leftNdc, -rightNdc, 1e-6f)
    }

    @Test
    fun fartherPointReversesTheDisparityDirection() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 600,
            iod = 0.5f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        val leftNdc = pair.left.projectHorizontalNdc(
            worldX = 0f,
            depth = 10f
        )
        val rightNdc = pair.right.projectHorizontalNdc(
            worldX = 0f,
            depth = 10f
        )

        assertTrue(leftNdc < 0f)
        assertTrue(rightNdc > 0f)
        assertEquals(leftNdc, -rightNdc, 1e-6f)
    }

    @Test
    fun zeroIodProducesIdenticalEyeFrustumsAndProjection() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 720,
            eyeViewportHeight = 480,
            iod = 0f,
            nearZ = 1f,
            farZ = 80f,
            convergenceDistance = 4f
        )

        assertEquals(0f, pair.frustumShift, 0f)
        assertEquals(0f, pair.left.eyeOffsetX, 0f)
        assertEquals(0f, pair.right.eyeOffsetX, 0f)
        assertEquals(
            pair.left.frustum.left,
            pair.right.frustum.left,
            0f
        )
        assertEquals(
            pair.left.frustum.right,
            pair.right.frustum.right,
            0f
        )
    }

    @Test
    fun increasingIodIncreasesNearPointDisparity() {
        val smallIod = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 600,
            iod = 0.2f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        val largeIod = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 600,
            eyeViewportHeight = 600,
            iod = 0.8f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )

        val smallDisparity =
            smallIod.left.projectHorizontalNdc(0f, 3f) -
                smallIod.right.projectHorizontalNdc(0f, 3f)

        val largeDisparity =
            largeIod.left.projectHorizontalNdc(0f, 3f) -
                largeIod.right.projectHorizontalNdc(0f, 3f)

        assertTrue(largeDisparity > smallDisparity)
    }

    @Test
    fun ninetyDegreeFovHasHalfHeightEqualToNearDistance() {
        val pair = OffAxisStereoProjection.calculate(
            eyeViewportWidth = 500,
            eyeViewportHeight = 500,
            iod = 0.5f,
            nearZ = 2f,
            farZ = 50f,
            convergenceDistance = 10f,
            verticalFovDegrees = 90f
        )

        assertEquals(2f, pair.halfHeight, 1e-6f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroWidthEyeViewport() {
        OffAxisStereoProjection.calculate(
            eyeViewportWidth = 0,
            eyeViewportHeight = 500,
            iod = 0.5f,
            nearZ = 1f,
            farZ = 100f,
            convergenceDistance = 5f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFarDistanceNotBeyondNear() {
        OffAxisStereoProjection.calculate(
            eyeViewportWidth = 500,
            eyeViewportHeight = 500,
            iod = 0.5f,
            nearZ = 10f,
            farZ = 10f,
            convergenceDistance = 5f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPositiveScreenZForNegativeZConvention() {
        OffAxisStereoProjection.frustumShiftFromScreenZ(
            iod = 0.5f,
            nearZ = 1f,
            screenZ = 5f
        )
    }
}
