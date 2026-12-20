package com.example.stereoview

import kotlin.math.PI
import kotlin.math.tan

/** The eye whose view is being described. */
enum class StereoEye {
    LEFT,
    RIGHT
}

/** Bounds passed to Android's Matrix.frustumM. */
data class FrustumBounds(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float,
    val near: Float,
    val far: Float
) {
    val width: Float
        get() = right - left

    val height: Float
        get() = top - bottom

    val centerX: Float
        get() = (left + right) * 0.5f
}

/**
 * All camera/frustum inputs for one eye.
 *
 * The horizontal projection helper assumes parallel cameras looking along -Z.
 * depth is a positive distance from the eye along the camera's forward axis.
 */
data class EyeProjection(
    val eye: StereoEye,
    val eyeOffsetX: Float,
    val frustum: FrustumBounds,
    val frustumShift: Float,
    val viewportWidth: Int,
    val viewportHeight: Int,
    val convergenceDistance: Float
) {
    /**
     * Project a world point's horizontal coordinate to NDC.
     *
     * This is a mathematical diagnostic helper, not a replacement for
     * Matrix.frustumM / the GPU vertex shader.
     */
    fun projectHorizontalNdc(
        worldX: Float,
        depth: Float
    ): Float {
        require(worldX.isFinite()) { "worldX must be finite." }
        require(depth.isFinite() && depth > 0f) {
            "depth must be a positive finite distance."
        }

        val frustumWidth = frustum.width
        val eyeSpaceX = worldX - eyeOffsetX

        return (
            2f * frustum.near * eyeSpaceX /
                (frustumWidth * depth)
            ) - (
            (frustum.right + frustum.left) / frustumWidth
            )
    }
}

/** Result of building both eye projections for one stereo frame. */
data class StereoProjectionPair(
    val left: EyeProjection,
    val right: EyeProjection,
    val aspect: Float,
    val halfWidth: Float,
    val halfHeight: Float
)

/**
 * Pure Kotlin off-axis stereo math.
 *
 * Coordinate convention:
 * - camera forward is -Z;
 * - left eye X = -IOD/2;
 * - right eye X = +IOD/2;
 * - near and far are positive distances;
 * - convergence plane is at z = -convergenceDistance;
 * - cameras are parallel; only their frustums are shifted.
 */
object OffAxisStereoProjection {

    /**
     * Calculate the left/right asymmetric frustums.
     *
     * @param eyeViewportWidth width of ONE eye's render target, not full screen.
     * @param eyeViewportHeight height of ONE eye's render target.
     * @param iod eye separation in the scene's world units.
     * @param nearZ positive near clipping distance.
     * @param farZ positive far clipping distance, greater than nearZ.
     * @param convergenceDistance positive distance to the zero-parallax plane.
     * @param verticalFovDegrees vertical field of view in degrees.
     */
    fun calculate(
        eyeViewportWidth: Int,
        eyeViewportHeight: Int,
        iod: Float,
        nearZ: Float,
        farZ: Float,
        convergenceDistance: Float,
        verticalFovDegrees: Float = 90f
    ): StereoProjectionPair {
        require(eyeViewportWidth > 0) {
            "eyeViewportWidth must be positive."
        }
        require(eyeViewportHeight > 0) {
            "eyeViewportHeight must be positive."
        }
        require(iod.isFinite() && iod >= 0f) {
            "iod must be finite and non-negative."
        }
        require(nearZ.isFinite() && nearZ > 0f) {
            "nearZ must be a positive finite distance."
        }
        require(farZ.isFinite() && farZ > nearZ) {
            "farZ must be finite and greater than nearZ."
        }
        require(
            convergenceDistance.isFinite() &&
                convergenceDistance > 0f
        ) {
            "convergenceDistance must be positive and finite."
        }
        require(
            verticalFovDegrees.isFinite() &&
                verticalFovDegrees > 0f &&
                verticalFovDegrees < 179f
        ) {
            "verticalFovDegrees must be between 0 and 179 degrees."
        }

        val aspect = eyeViewportWidth.toFloat() /
            eyeViewportHeight.toFloat()

        val halfAngleRadians = Math.toRadians(
            verticalFovDegrees.toDouble() / 2.0
        )

        val halfHeight = (
            nearZ.toDouble() * tan(halfAngleRadians)
            ).toFloat()

        val halfWidth = halfHeight * aspect

        // Same as -(IOD / 2) * nearZ / screenZ when screenZ is negative.
        val shift = (iod * 0.5f) * (nearZ / convergenceDistance)

        val leftFrustum = FrustumBounds(
            left = shift - halfWidth,
            right = shift + halfWidth,
            bottom = -halfHeight,
            top = halfHeight,
            near = nearZ,
            far = farZ
        )

        val rightFrustum = FrustumBounds(
            left = -halfWidth - shift,
            right = halfWidth - shift,
            bottom = -halfHeight,
            top = halfHeight,
            near = nearZ,
            far = farZ
        )

        val left = EyeProjection(
            eye = StereoEye.LEFT,
            eyeOffsetX = -iod * 0.5f,
            frustum = leftFrustum,
            frustumShift = shift,
            viewportWidth = eyeViewportWidth,
            viewportHeight = eyeViewportHeight,
            convergenceDistance = convergenceDistance
        )

        val right = EyeProjection(
            eye = StereoEye.RIGHT,
            eyeOffsetX = iod * 0.5f,
            frustum = rightFrustum,
            frustumShift = shift,
            viewportWidth = eyeViewportWidth,
            viewportHeight = eyeViewportHeight,
            convergenceDistance = convergenceDistance
        )

        return StereoProjectionPair(
            left = left,
            right = right,
            aspect = aspect,
            halfWidth = halfWidth,
            halfHeight = halfHeight
        )
    }

    /**
     * Lecture form of the shift equation. screenZ must be negative because
     * this module uses a camera looking along -Z.
     */
    fun frustumShiftFromScreenZ(
        iod: Float,
        nearZ: Float,
        screenZ: Float
    ): Float {
        require(iod.isFinite() && iod >= 0f)
        require(nearZ.isFinite() && nearZ > 0f)
        require(screenZ.isFinite() && screenZ < 0f) {
            "screenZ must be negative in the -Z camera convention."
        }

        return -(iod * 0.5f) * nearZ / screenZ
    }
}
