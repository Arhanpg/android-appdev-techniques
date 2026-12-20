package com.example.virtualglobe

/**
 * Screen-relative orientation extracted from SensorManager.getOrientation().
 * SensorManager returns radians; this type stores degrees because Android's
 * Matrix rotation helpers expect degrees.
 */
data class GlobeOrientation(
    val azimuthDegrees: Float,
    val pitchDegrees: Float,
    val rollDegrees: Float
) {
    companion object {
        fun fromRadians(azimuth: Float, pitch: Float, roll: Float): GlobeOrientation {
            require(azimuth.isFinite() && pitch.isFinite() && roll.isFinite()) {
                "Orientation angles must be finite."
            }
            val radiansToDegrees = (180.0 / Math.PI).toFloat()
            return GlobeOrientation(
                azimuthDegrees = azimuth * radiansToDegrees,
                pitchDegrees = pitch * radiansToDegrees,
                rollDegrees = roll * radiansToDegrees
            )
        }
    }
}
