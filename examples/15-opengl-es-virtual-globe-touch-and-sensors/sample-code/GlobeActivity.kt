package com.example.virtualglobe

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Surface

/**
 * Minimal Activity integration example.
 *
 * For a real application, combine this with the project's theme and manifest.
 */
class GlobeActivity : Activity() {

    private lateinit var globeView: InteractiveGlobeView
    private lateinit var rotationController: RotationVectorSensorController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        globeView = InteractiveGlobeView(this)
        setContentView(globeView)

        logAvailableSensors()

        rotationController = RotationVectorSensorController(
            context = this,
            displayRotation = { currentDisplayRotation() },
            onOrientation = { orientation ->
                // This publishes data only. No GLES calls happen here.
                globeView.submitSensorOrientation(orientation)
            },
            onUnavailable = {
                globeView.setSensorModeEnabled(false)
            }
        )
    }

    override fun onResume() {
        super.onResume()
        globeView.onResume()

        val sensorStarted = rotationController.start()
        globeView.setSensorModeEnabled(sensorStarted)
    }

    override fun onPause() {
        rotationController.stop()
        globeView.onPause()
        super.onPause()
    }

    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    private fun logAvailableSensors() {
        val manager = getSystemService(SENSOR_SERVICE) as SensorManager
        val sensors = manager.getSensorList(Sensor.TYPE_ALL)

        sensors.forEach { sensor ->
            Log.i(
                "SensorInventory",
                "name=" + sensor.name +
                    ", type=" + sensor.type +
                    ", vendor=" + sensor.vendor +
                    ", version=" + sensor.version
            )
        }
    }
}
