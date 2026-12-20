# MainActivity integration — VR Golden Gorilla Campus

This note extracts the changes made to the existing multi-example MainActivity in the uploaded Test2(7).zip project. It does not duplicate the entire Activity, which already contains navigation and bindings for the earlier course examples.

## 1. Implement SensorEventListener

Change the Activity declaration to:

~~~kotlin
class MainActivity : AppCompatActivity(), SensorEventListener
~~~

Add the sensor manager and baseline state:

~~~kotlin
private var mSensorManager: SensorManager? = null
private var mRotationSensor: Sensor? = null
private var hasSensorBaseline = false
private var hasPrevSensor = false
private var prevYaw = 0f
private var prevPitch = 0f
private var prevRoll = 0f
private var basePitch = 0f
private var baseYaw = 0f
private var baseRoll = 0f
private var sensorResumeTimeMs = 0L
~~~

Add fields for the new screen and controls: OpenGLVRCampusSurfaceView, Play/Pause/Reset buttons, sensor CheckBox, IOD/yaw/pitch SeekBars and their TextViews.

## 2. Initialize the rotation-vector sensor

Inside onCreate after setContentView:

~~~kotlin
mSensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
mRotationSensor = mSensorManager?.getDefaultSensor(
    Sensor.TYPE_ROTATION_VECTOR
)
~~~

The rotation-vector sensor can be absent on some devices. Touch and manual slider controls should remain available when the sensor is null.

## 3. Bind the new section

The root Activity layout contains a container named layoutHomeVRCampus:

~~~kotlin
layoutHomeVRCampus = findViewById(R.id.layoutHomeVRCampus)
setupHomeVRCampusSection()
~~~

The uploaded application launches directly into this section:

~~~kotlin
showSection(
    layoutHomeVRCampus,
    "VR Golden Gorilla Campus (Home)"
)
~~~

This is a navigation choice; it can be changed without modifying the renderer.

## 4. Activity lifecycle and sensor registration

~~~kotlin
override fun onResume() {
    super.onResume()
    hasSensorBaseline = false
    hasPrevSensor = false
    sensorResumeTimeMs = android.os.SystemClock.elapsedRealtime()
    openGLVRCampusSurfaceView.onResume()

    mRotationSensor?.let { sensor ->
        mSensorManager?.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_GAME
        )
    }
}

override fun onPause() {
    super.onPause()
    openGLVRCampusSurfaceView.onPause()
    mSensorManager?.unregisterListener(this)
}

override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
~~~

## 5. Convert sensor data into yaw, pitch and roll

~~~kotlin
val rotationMatrix = FloatArray(9)
SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

val orientationValues = FloatArray(3)
SensorManager.getOrientation(rotationMatrix, orientationValues)

val yaw = Math.toDegrees(orientationValues[0].toDouble()).toFloat()
val pitch = Math.toDegrees(orientationValues[1].toDouble()).toFloat()
val roll = Math.toDegrees(orientationValues[2].toDouble()).toFloat()
~~~

Normalize wrap-around angle differences so that 179° to -179° is interpreted as a 2° change:

~~~kotlin
private fun normalizeAngleDelta(delta: Float): Float {
    var d = delta % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}
~~~

The uploaded Activity waits at least 250 ms after resume and requires previous yaw, pitch and roll changes below 0.8° before locking the initial orientation as a baseline. Subsequent sensor events are sent to the renderer as relative values:

~~~kotlin
openGLVRCampusSurfaceView.sensorRotates(
    normalizeAngleDelta(pitch - basePitch),
    normalizeAngleDelta(yaw - baseYaw),
    normalizeAngleDelta(roll - baseRoll)
)
~~~

This prevents an abrupt initial view jump while sensor fusion is settling.

## 6. Wire the buttons and sliders

The surface view exposes the Activity-facing methods:

~~~kotlin
openGLVRCampusSurfaceView.setSensorEnabled(true)
openGLVRCampusSurfaceView.setAnimationRunning(true)
openGLVRCampusSurfaceView.resetView()
~~~

The uploaded UI maps the controls as follows:

~~~kotlin
val iodValue = progress.coerceAtLeast(1) / 100f
renderer.iod = iodValue

val yawDegrees = progress - 180f
renderer.rotY = yawDegrees

val pitchDegrees = progress - 180f
renderer.rotX = pitchDegrees
~~~

The IOD slider uses max 40 and default progress 8, so the default is 0.08 world units. The yaw and pitch sliders use max 360 and default progress 180, so their initial angle is zero. Moving a manual angle slider disables the sensor checkbox to avoid competing input sources.

Play enables animation and sensor control. Pause disables both. Reset restores IOD and angles, clears the sensor baseline and returns the sliders to default progress.

## 7. Navigation and layouts

The uploaded project adds:
- nav_vr_campus_home to the navigation menu;
- layoutHomeVRCampus to activity_main.xml;
- fragment_opengl_vr_campus.xml for portrait;
- layout-land/fragment_opengl_vr_campus.xml for landscape.

Both layout variants use the same view and control IDs. Android chooses the landscape resources automatically.

## 8. Display-axis limitation

The submitted Activity uses the rotation-vector matrix directly and does not call SensorManager.remapCoordinateSystem with Display.getRotation(). Sensor directions may therefore feel rotated when the display switches between portrait and landscape.

Module 15 covers display-axis remapping. A production implementation should remap sensor axes before getOrientation and validate all display rotations on a physical device.

## Source files and integration boundary

- OpenGLVRCampusSurfaceView.kt — touch, timer and renderer bridge.
- OpenGLVRCampusRenderer.kt — scene and two-eye renderer.
- fragment_opengl_vr_campus.xml — portrait controls.
- layout-land/fragment_opengl_vr_campus.xml — landscape controls.
- VRCampusMathTest.kt — geometry and stereo parameter tests.

MainActivity.kt, activity_main.xml and the navigation menu are shared files for the complete multi-example application. This module documents the exact additions rather than replacing those shared files with a partial duplicate.
