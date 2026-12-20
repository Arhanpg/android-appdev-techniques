package com.example.virtualglobe

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import android.view.Surface

/**
 * Converts TYPE_ROTATION_VECTOR events into screen-relative Euler angles.
 * The callback receives data only; it must not call OpenGL functions.
 */
class RotationVectorSensorController(
    context: Context,
    private val displayRotation: () -> Int,
    private val onOrientation: (GlobeOrientation) -> Unit,
    private val onUnavailable: () -> Unit = {}
) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val rotationSensor =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val rotationMatrix = FloatArray(9)
    private val adjustedRotationMatrix = FloatArray(9)
    private val orientationRadians = FloatArray(3)

    fun available(): Boolean = rotationSensor != null

    /** SENSOR_DELAY_GAME is a hint, not a guaranteed callback frequency. */
    fun start(): Boolean {
        val sensor = rotationSensor
        if (sensor == null) {
            Log.w(TAG, "No TYPE_ROTATION_VECTOR sensor is available.")
            onUnavailable()
            return false
        }

        val registered = sensorManager.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_GAME
        )

        if (!registered) {
            Log.w(TAG, "Could not register the rotation-vector listener.")
            onUnavailable()
        }
        return registered
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return

        // A rotation vector is not yaw/pitch/roll. Convert it first.
        SensorManager.getRotationMatrixFromVector(
            rotationMatrix,
            event.values
        )

        val (axisX, axisY) = axesForDisplayRotation(displayRotation())

        // Input and output matrix arrays must be distinct.
        val remapped = SensorManager.remapCoordinateSystem(
            rotationMatrix,
            axisX,
            axisY,
            adjustedRotationMatrix
        )

        if (!remapped) {
            Log.w(TAG, "Sensor coordinate remapping failed.")
            return
        }

        SensorManager.getOrientation(adjustedRotationMatrix, orientationRadians)

        val result = try {
            GlobeOrientation.fromRadians(
                orientationRadians[0],
                orientationRadians[1],
                orientationRadians[2]
            )
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Ignoring invalid sensor orientation.", error)
            return
        }

        onOrientation(result)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        Log.d(
            TAG,
            "Sensor accuracy changed: " + (sensor?.name ?: "unknown") +
                ", accuracy=" + accuracy
        )
    }

    private fun axesForDisplayRotation(rotation: Int): Pair<Int, Int> {
        return when (rotation) {
            Surface.ROTATION_90 ->
                SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 ->
                SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 ->
                SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            Surface.ROTATION_0 ->
                SensorManager.AXIS_X to SensorManager.AXIS_Y
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
    }

    companion object {
        private const val TAG = "RotationVectorInput"
    }
}
