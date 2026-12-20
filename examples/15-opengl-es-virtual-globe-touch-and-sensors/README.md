# 15. Interactive Virtual Globe: Touch Gestures, Motion Sensors and Device Orientation

This module turns the textured, Phong-lit sphere from Module 12 into an interactive virtual globe. It develops two input methods:

1. **Touch interaction:** drag with one finger to rotate the globe and pinch with two fingers to zoom.
2. **Device-orientation interaction:** use Android's rotation-vector sensor to update the globe as the physical phone rotates.

The lesson follows the supplied Coursera lecture and the uploaded Advanced-Android-MOOC-VirtualReality-master.zip project. The archive contains the Java Activity, GLSurfaceView, renderer, sphere mesh and world-map JPEG. The transcript also describes the later sensor implementation. The uploaded archive's MainActivity.java does not yet contain the SensorEventListener implementation described in that later part, so the sample below supplies that missing integration.

> **Visual guides:** [Application/input architecture](assets/virtual-globe-architecture.svg) · [Sensor coordinate frames](assets/sensor-coordinate-frames.svg) · [Rotation-vector pipeline](assets/rotation-vector-pipeline.svg) · [Touch drag and pinch](assets/touch-pan-pinch.svg)

> **Runnable integration examples:** [Sample README](sample-code/README.md) · [Activity integration](sample-code/GlobeActivity.kt) · [Renderer](sample-code/VirtualGlobeRenderer.kt) · [Texture extraction script](prepare_world_texture.py)

> **Sample source:** [Kotlin sample folder](sample-code/) · [Textured Phong sphere](sample-code/TexturedLitSphere.kt) · [Renderer](sample-code/VirtualGlobeRenderer.kt) · [Touch surface](sample-code/InteractiveGlobeView.kt) · [Rotation-vector controller](sample-code/RotationVectorSensorController.kt) · [World texture preparation](prepare_world_texture.py)

---

# 1. What this module builds

The application displays a 3D sphere with a 2D map of the Earth wrapped around its surface. The user can rotate the globe by dragging one finger, zoom using a two-finger pinch, rotate the physical Android device and see the globe follow its orientation, inspect the sensors available on the device or emulator, and switch between touch-controlled and device-controlled orientation.

The important architecture is that **input code changes renderer state; only the OpenGL renderer performs OpenGL calls**. Sensor callbacks and Android touch events must not directly call GLES functions.

## Learning outcomes

After completing this module, you should be able to:

1. describe the roles of MainActivity, GLSurfaceView, its Renderer and a drawable Sphere;
2. explain how one-finger drag changes yaw and pitch;
3. distinguish a drag gesture from a pinch gesture;
4. implement pointer-safe multi-touch handling with ScaleGestureDetector;
5. bound zoom so the camera cannot move through the globe or infinitely far away;
6. retrieve available Android sensors through SensorManager;
7. distinguish motion, position and environmental sensors;
8. explain accelerometer, magnetometer and gyroscope readings;
9. describe the rotation-vector sensor's axis-angle/quaternion representation;
10. convert a rotation vector into a rotation matrix;
11. remap sensor axes for the current display rotation;
12. derive azimuth, pitch and roll from an adjusted matrix;
13. convert radians to degrees before passing angles to a renderer that expects degrees;
14. register and unregister listeners at the correct Activity lifecycle points;
15. update renderer state safely without issuing OpenGL calls from the sensor callback thread;
16. test sensor handling with an emulator's virtual sensors and a physical phone.

---

# 2. Application architecture

The lecture's example follows the structure used by the previous OpenGL ES modules:

~~~text
MainActivity
  ├── creates MyView / GLSurfaceView
  ├── owns SensorManager and the rotation-vector Sensor
  ├── registers the sensor listener while the Activity is active
  └── converts sensor updates into renderer input

MyView / GLSurfaceView
  ├── owns MyRenderer
  ├── receives MotionEvent touch input
  ├── recognises one-finger drag and two-finger pinch
  └── requests a new frame when interaction state changes

MyRenderer
  ├── owns projection, view and model matrices
  ├── stores touch, zoom and sensor-orientation state
  ├── creates GL objects on the GL thread
  └── calls Sphere.draw(MVP)

Sphere
  ├── generates sphere positions, normals and UV coordinates
  ├── loads the world-map texture
  ├── owns vertex/fragment shader programs
  ├── calculates ambient, diffuse and specular lighting
  └── draws the indexed sphere mesh
~~~

## 2.1 Responsibilities of each component

| Component | Responsibility | Thread / context |
|---|---|---|
| MainActivity | Lifecycle, sensor discovery and listener registration | Android main thread |
| SensorManager | Supplies sensor events | Sensor callback thread |
| MyView | Converts touch events into user intent | Android UI thread |
| MyRenderer | Owns scene state and builds matrices | GLES calls only on GL thread |
| Sphere | Owns mesh buffers, program and texture | GL resource creation/drawing on GL thread |

The Activity should not hold a static reference to itself just so a Sphere can access a resource. Pass an application Context to the renderer/Sphere or pass a decoded bitmap/resource identifier through a controlled interface.

## 2.2 Why the renderer is separate from the Activity

An Activity represents a screen and has a lifecycle. The OpenGL renderer represents a scene. They should communicate through state and callbacks rather than depending on each other's internal fields.

~~~kotlin
// UI or sensor callback: update data, not GLES state.
globeView.submitSensorOrientation(
    azimuthDegrees = yaw,
    pitchDegrees = pitch,
    rollDegrees = roll
)

// Later, on the GL thread:
override fun onDrawFrame(gl: GL10?) {
    val pose = currentPoseSnapshot()
    // Build matrices and draw the sphere.
}
~~~

requestRender() asks a GLSurfaceView in RENDERMODE_WHEN_DIRTY mode to render another frame. It does not make the caller's thread an OpenGL thread.

---

# 3. The textured globe: geometry and lighting recap

The sphere and world map are introduced in Module 12. This section connects those concepts to the orientation controls.

The globe is a UV sphere generated from latitude and longitude subdivisions. For radius r, latitude angle theta and longitude angle phi:

\[
x=r\cos(\phi)\sin(\theta)
\]

\[
y=r\cos(\theta)
\]

\[
z=r\sin(\phi)\sin(\theta)
\]

Here theta runs from the north pole to the south pole, phi completes a full turn around the vertical axis, and each generated point lies on the sphere. The surface normal of a unit sphere is the normalised position vector.

## 3.1 Texture coordinates

For a grid with Nlat latitude segments and Nlon longitude segments:

\[
u=\frac{\text{column}}{N_\text{lon}},
\qquad
v=\frac{\text{row}}{N_\text{lat}}
\]

This produces UV values in the range 0 to 1. The longitude seam needs two UV representations of the same geometric meridian: u=0 and u=1. That is why the mesh creates Nlon+1 vertices per latitude row.

The uploaded course sphere generates positions, normals, colours and UV values in the same nested latitude/longitude loops. The index list joins adjacent rows and columns into two triangles per cell.

## 3.2 Lighting remains independent from input

The lecture's Sphere class implements ambient, diffuse and specular light contributions. The orientation controls do not change the light model itself. They change the model matrix, which changes where the sphere appears and how its surface normals are oriented relative to the light and viewer.

The Phong-style structure is:

\[
I=I_a+I_d+I_s
\]

Ambient provides a base contribution, diffuse depends on the normal/light angle, and specular creates a view-dependent highlight.

A typical implementation passes positions, normals and UV coordinates through the vertex shader, samples the Earth image in the fragment shader and combines the sampled colour with the lighting terms.

## 3.3 Texture loading and renderer lifecycle

The uploaded project loads R.drawable.world in the Sphere constructor. This occurs while the renderer creates the Sphere in onSurfaceCreated, where an EGL context is current.

For a production app, decoding a large image can be moved to a worker thread and only the GL texture upload is scheduled on the GL thread. The supplied sample keeps the code focused but uses a downsampling option so the 5400 × 2700 JPEG does not need to become a full-resolution RGBA bitmap in memory.

OpenGL resources are tied to the EGL context. If Android recreates the context, create the texture, buffers and program again in onSurfaceCreated.

---

# 4. Touch control: rotate the globe with one finger

The first interaction mode uses a finger drag to change the globe's orientation.

A touch event provides screen coordinates. The difference between current and previous touch positions is:

\[
\Delta x=x_\text{current}-x_\text{previous}
\]

\[
\Delta y=y_\text{current}-y_\text{previous}
\]

Those differences are converted into angular changes:

\[
\Delta \text{yaw}=s\Delta x
\]

\[
\Delta \text{pitch}=s\Delta y
\]

where s is a scale factor measured in degrees per screen pixel.

The lecture calls the renderer's setters setYAngle and setXAngle. Horizontal drag updates Y rotation (yaw), and vertical drag updates X rotation (pitch).

## 4.1 Why use displacement instead of absolute screen position?

The user's finger position is not itself an angle. It is the movement since the last event that should rotate the object.

If the app maps absolute X/Y position to an angle, the globe can jump when the finger first touches the screen. Tracking the previous position makes rotation continuous.

## 4.2 One-finger drag pseudocode

~~~java
if (event.getPointerCount() == 1) {
    float dx = currentX - previousX;
    float dy = currentY - previousY;

    renderer.addTouchRotation(
        dx * TOUCH_DEGREES_PER_PIXEL,
        dy * TOUCH_DEGREES_PER_PIXEL
    );

    requestRender();
}

previousX = currentX;
previousY = currentY;
~~~

A real implementation must also handle pointer IDs and pointer-up events. A pointer index can change when a finger leaves the screen, so do not assume pointer index 0 continues to represent the same physical finger throughout a gesture.

## 4.3 Clamp pitch and wrap yaw

Yaw can wrap around repeatedly:

\[
\text{yaw}=\text{yaw}\bmod 360^\circ
\]

Pitch is often limited to avoid flipping the globe upside down during ordinary drag control:

\[
-85^\circ\leq\text{pitch}\leq85^\circ
\]

This limit is a UI choice, not a limitation of 3D rotation. A full 3D orientation can use a quaternion or rotation matrix instead.

---

# 5. Pinch-to-zoom: two pointers

A pinch uses two touch pointers. The distance between them is:

\[
d=\sqrt{(x_1-x_2)^2+(y_1-y_2)^2}
\]

When the fingers move apart, the scale factor is greater than 1. When they move together, the scale factor is less than 1.

The lecture calculates the distance between the two touch points and calls a renderer zoom setter. This is the right conceptual approach: the view recognises the gesture, while the renderer owns the zoom value.

## 5.1 Prefer ScaleGestureDetector

Android provides ScaleGestureDetector to recognise pinch gestures. It handles pointer transitions and scaling state more reliably than maintaining a custom pointer counter.

~~~kotlin
private val scaleDetector = ScaleGestureDetector(
    context,
    object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            renderer.applyZoomFactor(detector.scaleFactor)
            requestRender()
            return true
        }
    }
)
~~~

The view still handles one-pointer drag separately.

## 5.2 Zoom the camera or scale the globe

Two common choices are:

**Camera-distance zoom**

Move the camera closer to or farther from the origin. If the zoom multiplier increases, reduce camera distance:

\[
d_\text{camera}=\frac{d_0}{z}
\]

This keeps the mesh and its local normals unchanged.

**Model scale**

Apply a uniform scale to the model matrix. This enlarges the sphere in world space. It is simple, but the object can eventually cross the camera's near clipping plane.

The sample uses camera-distance zoom.

## 5.3 Bound the zoom

Do not let the user zoom to zero or to an arbitrarily large value:

~~~kotlin
zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
~~~

The sample uses a practical interval. Tune the values after checking the sphere radius, camera distance and near/far clipping planes.

## 5.4 Avoid interpreting pinch movement as rotation

When two pointers are on the screen, do not also apply the same movement as one-finger rotation. A stable gesture policy is:

- one pointer: drag rotation;
- two pointers: pinch zoom;
- pointer count changes: reset the drag baseline;
- gesture ends: clear the active pointer ID.

---

# 6. Android sensor categories

Android devices can expose sensors for motion, position and environmental conditions. The exact sensor set depends on device hardware and the system's sensor-fusion implementation.

The course slide lists these examples:

| Sensor or measurement | What it reports | Example application |
|---|---|---|
| Accelerometer | Acceleration along device axes, including gravity | Motion, shake, tilt and step-related processing |
| Magnetometer / geomagnetic field | Local magnetic-field vector | Compass heading |
| Gyroscope | Angular velocity around device axes | Smooth rotation tracking and motion control |
| Proximity | Distance or near/far state, depending on sensor | Turning the display off near the user's face |
| Ambient-light sensor | Approximate surrounding illuminance | Automatic screen brightness |
| Humidity | Relative humidity | Environmental monitoring |
| Pressure / barometer | Ambient air pressure | Weather or altitude estimation |
| Ambient temperature | Ambient temperature where supported | Environmental monitoring |
| Heart-rate sensor | Heart-rate estimate from a supported sensing subsystem | Wearable/health-device experiences |

The physical sensing technologies vary. A proximity sensor may use optical or capacitive techniques, and ambient-light sensors typically use a photosensitive element. The Android API exposes a normalised sensor interface rather than requiring the app to know the electronics inside the device.

## 6.1 Raw measurements versus derived measurements

The slide also lists measurements such as gravity, step count, step detector events, linear acceleration, rotation vector and orientation. Some are derived or fused measurements produced by the Android sensor framework or device firmware. They are not all separate physical chips.

| Measurement | Meaning |
|---|---|
| Gravity | Estimated gravity vector in device coordinates |
| Linear acceleration | Acceleration with gravity removed |
| Step detector | Event when a step is detected |
| Step counter | Accumulated step count reported by the sensor |
| Rotation vector | Device orientation represented as a rotation vector |
| Orientation angles | Angles calculated from a rotation matrix |

The old TYPE_ORIENTATION sensor is deprecated. The modern approach is to use the rotation-vector sensor or combine appropriate motion/position sensors, then derive orientation using SensorManager.

## 6.2 Enumerate sensors available on this device

The lecture first lists every available sensor. This is important because not every Android emulator or physical phone includes the same hardware.

~~~kotlin
val sensorManager =
    getSystemService(Context.SENSOR_SERVICE) as SensorManager

val sensors = sensorManager.getSensorList(Sensor.TYPE_ALL)

for (sensor in sensors) {
    Log.i(
        "SensorInventory",
        "name=" + sensor.name + ", type=" + sensor.type +
            ", vendor=" + sensor.vendor + ", version=" + sensor.version
    )
}
~~~

To retrieve a specific sensor, use getDefaultSensor:

~~~kotlin
val rotationSensor =
    sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

if (rotationSensor == null) {
    // This device does not expose a default rotation-vector sensor.
}
~~~

A null result is normal on some devices. Provide a touch-control fallback rather than assuming the sensor always exists.

---

# 7. Accelerometer, magnetometer and gyroscope

These three sensors are related, but they measure different physical quantities.

## 7.1 Accelerometer

The accelerometer measures acceleration along X, Y and Z in metres per second squared.

When the phone is stationary, the reading still includes the effect of gravity. It is therefore not correct to treat every accelerometer reading as the device's user-applied linear acceleration.

The gravity vector can be estimated from a low-pass-filtered accelerometer reading or supplied by a virtual/derived gravity sensor. Linear acceleration is the estimated acceleration with gravity removed.

## 7.2 Magnetometer

The magnetometer measures the ambient magnetic-field vector, commonly in microteslas (μT). It enables compass-like heading estimates when combined with gravity information.

Nearby magnets, speakers, steel structures and electronic equipment can distort the field. A compass heading should therefore be treated as an estimate whose accuracy can change with the environment.

## 7.3 Gyroscope

A gyroscope measures angular velocity, usually in radians per second, around the sensor axes.

Integrating angular velocity over time produces a change in orientation, but small errors accumulate and cause drift. Sensor fusion can combine gyroscope readings with accelerometer and magnetic-field information to produce a more stable orientation estimate.

## 7.4 Why the rotation-vector sensor is convenient

For this lesson, Android's TYPE_ROTATION_VECTOR sensor is the convenient high-level input. It provides a fused representation of orientation rather than requiring the app to manually fuse raw accelerometer, magnetometer and gyroscope data.

The rotation vector is related to a unit quaternion:

\[
q=(\cos(\theta/2),\;x\sin(\theta/2),\;y\sin(\theta/2),\;z\sin(\theta/2))
\]

The first three event values are the vector part. The scalar component may be present as a fourth value. The values are unitless.

The vector direction describes the axis of rotation, and its magnitude relates to the sine of half the rotation angle.

Do not treat the first three sensor values as yaw, pitch and roll. They are not Euler angles. Convert the vector to a rotation matrix first.

---

# 8. Device coordinate systems and screen rotation

Sensor axes are defined relative to the device's natural orientation. The X axis generally points to the right, Y points toward the top of the device and Z points out through the front of the screen when the device is held in its default orientation.

The important detail is that this sensor coordinate system does not automatically rotate just because the Activity is displayed in landscape mode.

An app that converts sensor values into screen-relative yaw/pitch/roll must account for the current display rotation.

## 8.1 Why remapping is necessary

Imagine the phone is naturally portrait:

- in portrait, the screen's horizontal and vertical directions line up with the device's X and Y axes;
- after a 90-degree screen rotation, the screen's horizontal direction corresponds to a different device axis;
- if you use the old axes without remapping, the globe may rotate around the wrong axis or respond in the opposite direction.

The lecture therefore obtains the display rotation and selects two remapping axes before extracting orientation angles.

## 8.2 Standard display remapping

For a device whose natural orientation follows the standard Android X/Y screen axes, the common mapping is:

| Display rotation | New X axis | New Y axis |
|---|---|---|
| Surface.ROTATION_0 | AXIS_X | AXIS_Y |
| Surface.ROTATION_90 | AXIS_Y | AXIS_MINUS_X |
| Surface.ROTATION_180 | AXIS_MINUS_X | AXIS_MINUS_Y |
| Surface.ROTATION_270 | AXIS_MINUS_Y | AXIS_X |

These values account for the screen's rotation relative to the device's natural orientation. The natural orientation may be landscape on some devices, so test on the actual target device and emulator rather than blindly assuming portrait.

The Android reference documentation specifically notes that remapping may be needed when the screen is physically rotated, and gives the 90-degree mapping as AXIS_Y and AXIS_MINUS_X.

## 8.3 The lecture's remapping pipeline

The lecture's order is:

1. read the rotation-vector event;
2. convert it into a 3×3 rotation matrix;
3. query the display rotation;
4. select the corresponding device-relative X and Y axes;
5. remap the original matrix into the adjusted coordinate system;
6. calculate orientation angles from the adjusted matrix.

Keep the input and output matrix arrays separate. remapCoordinateSystem expects distinct arrays and returns whether the remapping succeeded.

---

# 9. Rotation vector to yaw, pitch and roll

The rotation-vector event gives an orientation representation. The lesson needs Euler-style angles so that the existing renderer can apply rotations around its model axes.

## 9.1 Step 1: get a rotation matrix

~~~java
float[] rotationMatrix = new float[9];

SensorManager.getRotationMatrixFromVector(
        rotationMatrix,
        event.values
);
~~~

A 9-element array represents a 3×3 matrix. A 16-element array can be used for a 4×4 matrix if required by the rendering pipeline.

## 9.2 Step 2: remap the matrix

~~~java
float[] adjustedRotationMatrix = new float[9];

boolean remapped = SensorManager.remapCoordinateSystem(
        rotationMatrix,
        axisX,
        axisY,
        adjustedRotationMatrix
);

if (!remapped) {
    return;
}
~~~

The selected axes come from the current display rotation.

## 9.3 Step 3: extract orientation

~~~java
float[] orientation = new float[3];

SensorManager.getOrientation(
        adjustedRotationMatrix,
        orientation
);
~~~

The returned array contains:

| Index | Name | Axis interpretation | Unit |
|---|---|---|---|
| 0 | Azimuth | Rotation about the negative Z axis | Radians |
| 1 | Pitch | Rotation about the negative X axis | Radians |
| 2 | Roll | Rotation about the Y axis | Radians |

The lecture refers to azimuth as yaw. The terms yaw/pitch/roll are useful shorthand, but the Android API's stated axis and sign conventions are the authoritative definitions for these values.

## 9.4 Step 4: convert radians to degrees

The renderer's Android matrix helpers accept degrees for rotation calls. Convert each value:

\[
\text{degrees}=\text{radians}\cdot\frac{180}{\pi}
\]

~~~java
float radiansToDegrees = (float) (180.0 / Math.PI);

float yaw = orientation[0] * radiansToDegrees;
float pitch = orientation[1] * radiansToDegrees;
float roll = orientation[2] * radiansToDegrees;
~~~

If you multiply by -180/π, you reverse the sign. The lecture uses a negative conversion factor in its example. That may match its model/view convention, but it is not a universal requirement. Start with the documented API sign, then invert an axis only if the rendered globe moves opposite to the intended physical motion.

## 9.5 Alternative: keep the matrix instead of decomposing to Euler angles

The course demonstrates Euler angles because the earlier renderer already has setXAngle and setYAngle methods. For a more advanced renderer, retaining the rotation matrix or quaternion can avoid Euler-angle singularities and ordering ambiguity.

Do not apply both a full sensor rotation matrix and the same yaw/pitch/roll angles; that would apply the orientation twice.

For this module, the sample follows the lecture's matrix-to-orientation-to-degrees path so it fits the existing renderer design.

---

# 10. Sensor listener and Activity lifecycle

An Activity that receives sensor events implements SensorEventListener:

~~~java
public class MainActivity extends AppCompatActivity
        implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationSensor;
}
~~~

The two primary callbacks are:

~~~java
@Override
public void onSensorChanged(SensorEvent event) {
    // A new sensor reading has arrived.
}

@Override
public void onAccuracyChanged(Sensor sensor, int accuracy) {
    // The sensor's reported accuracy changed.
}
~~~

## 10.1 Initialise the SensorManager

~~~java
sensorManager = (SensorManager)
        getSystemService(Context.SENSOR_SERVICE);

rotationSensor = sensorManager.getDefaultSensor(
        Sensor.TYPE_ROTATION_VECTOR
);
~~~

List all available sensors while developing:

~~~java
for (Sensor sensor :
        sensorManager.getSensorList(Sensor.TYPE_ALL)) {
    Log.i("Sensor", sensor.getName());
}
~~~

Do not infer that every device has every listed sensor. Check for null and provide a fallback.

## 10.2 Register when the Activity resumes

~~~java
@Override
protected void onResume() {
    super.onResume();

    if (rotationSensor != null) {
        sensorManager.registerListener(
                this,
                rotationSensor,
                SensorManager.SENSOR_DELAY_GAME
        );
    }
}
~~~

SENSOR_DELAY_GAME is a requested sampling hint, not a promise of a fixed callback frequency. Android may deliver events faster or slower depending on device and system behaviour.

Choose the slowest rate that still provides a responsive experience. Faster sensor updates use more processor time and power.

## 10.3 Unregister when the Activity pauses

~~~java
@Override
protected void onPause() {
    sensorManager.unregisterListener(this);
    super.onPause();
}
~~~

This prevents unnecessary sensor work while the screen is inactive. Android sensor guidance recommends unregistering listeners in onPause().

## 10.4 Do not register permanently

A common mistake is to register a sensor listener in onCreate() and never unregister it. This can waste battery and continue delivering events when the Activity is not visible.

The correct lifecycle pattern is initialise once, register on resume, unregister on pause, and handle sensor unavailability.

---

# 11. Passing sensor orientation into the renderer

A sensor callback is not an OpenGL callback. It must not call glUniformMatrix4fv, glDrawElements or any other GLES function.

There are two safe patterns.

**Pattern A — queue a state update on the GL thread**

~~~java
glView.queueEvent(() -> {
    renderer.setSensorOrientation(yaw, pitch, roll);
});
glView.requestRender();
~~~

**Pattern B — publish an immutable state snapshot**

Store the latest angles in a thread-safe object. The renderer reads a snapshot during onDrawFrame(). This works well when sensor events are frequent because it avoids queuing an unbounded series of obsolete orientation updates.

The Kotlin sample uses immutable orientation state and a small lock for updates. It does not issue GLES calls from the sensor callback.

## 11.1 Convert angles into model rotations

The conceptual transform is:

\[
M=R_z(\text{yaw})R_y(\text{roll})R_x(\text{pitch})
\]

The exact multiplication order and signs must be consistent with the coordinate convention used by the app. Matrix multiplication is not commutative:

\[
R_xR_y\neq R_yR_x
\]

Start with the lecture's mapping, test each axis separately, then add roll if the globe should follow the complete device orientation.

## 11.2 Touch and sensor modes should not fight

When device-orientation control is active, continuous touch-drag rotation should not overwrite the sensor orientation on the next frame. Define an explicit input mode:

- touch mode: apply accumulated drag angles;
- sensor mode: apply the latest orientation from SensorManager;
- pinch zoom: remain available in both modes.

The sample has a sensor-mode flag and uses touch dragging only when sensor mode is disabled.

---

# 12. Emulator and physical-device testing

The Android emulator can simulate sensor input through its Extended Controls / virtual-sensor tools. The exact UI labels differ between emulator versions.

A practical test sequence:

1. Run the app on an emulator and inspect the sensor list in Logcat.
2. Confirm whether TYPE_ROTATION_VECTOR is exposed.
3. Open the virtual sensor controls.
4. Change the simulated device orientation.
5. Confirm the azimuth/pitch/roll values change.
6. Confirm that the globe follows the device rotation.
7. Rotate the emulator between portrait and landscape.
8. Confirm the screen-axis remapping still makes the globe respond in the expected direction.
9. Repeat the test on a physical phone.
10. Pause and resume the Activity and confirm that sensor updates stop and restart correctly.

The physical device can have a different sensor set and calibration from the emulator. Do not assume emulator readings are equivalent to a particular phone's hardware.

## 12.1 Test each axis independently

To debug a reversed or swapped axis:

- hold the device still and rotate it about one axis;
- observe which angle changes;
- compare the rendered globe's axis;
- invert only the relevant sign or adjust the selected axis mapping;
- retest all four display rotations.

Changing several signs at once makes it difficult to understand the result.

---

# 13. Audit of the supplied course archive

The uploaded archive is Advanced-Android-MOOC-VirtualReality-master.zip. The relevant original package is com.bennyplo.virtualreality.

| Source file | What it contains |
|---|---|
| MainActivity.java | Creates MyView, hides system UI and hosts the GL view |
| MyView.java | Requests an ES 2.0 context and implements touch drag/pinch logic |
| MyRenderer.java | Builds projection, view and model matrices; applies X/Y rotation and zoom; draws Sphere |
| Sphere.java | Generates sphere mesh, normals, colours and UV coordinates; loads world.jpg; implements lighting and texture shaders |
| res/drawable/world.jpg | World map used as the globe texture |

The transcript also describes a later revision of MainActivity implementing SensorEventListener. That complete sensor version is not present in the uploaded ZIP's MainActivity.java, so this module adds a separate, corrected sensor controller rather than pretending the archived file already contains it.

## 13.1 Important issues in the archived source

The course code is valuable for understanding the pipeline, but several implementation details should be modernised or handled carefully:

1. **GLES version mismatch:** MyView requests an OpenGL ES 2.0 context, while MyRenderer and Sphere import GLES32. A context requested as ES 2.0 should use the GLES20 API and GLSL ES 1.00 unless the app explicitly requests and checks a higher context version.
2. **Activity stored in a static Context:** MainActivity.getContext() exposes a static Activity reference. This can leak the Activity after recreation. Pass an application Context to long-lived objects instead.
3. **Manual pointer counting:** The archived touch code changes a pointer counter on ACTION_DOWN/ACTION_UP and ACTION_POINTER_DOWN/ACTION_POINTER_UP. Multi-touch pointer indices can change when a finger leaves. A ScaleGestureDetector plus explicit pointer-ID tracking is easier to maintain.
4. **Pinch threshold state:** The code updates touch coordinates and pinch-distance state in the same move path. This makes gesture-baseline handling fragile. ScaleGestureDetector manages this state for the common pinch interaction.
5. **Unbounded zoom:** Directly setting zoom from touch distance can move the camera into the object or far outside the useful view. Store a bounded zoom multiplier.
6. **Renderer threading:** Sensor or touch callbacks should update scene state only. All GLES calls must remain on the GL thread.
7. **Index type:** The archived Sphere uses an IntBuffer and GL_UNSIGNED_INT. The core OpenGL ES 2.0 glDrawElements index types are unsigned byte and unsigned short. The sample uses a ShortBuffer with GL_UNSIGNED_SHORT and keeps the sphere mesh below the 16-bit vertex-index limit.
8. **Bitmap memory:** The supplied world texture is 5400 × 2700. A decoded ARGB bitmap can consume substantially more memory than the JPEG file size. The sample requests a downsampled bitmap for a mobile globe.
9. **Sensor availability:** The sensor described in the lecture may not exist on every emulator or physical device. Always check getDefaultSensor() for null.
10. **Display axes:** Device sensor coordinates are tied to the device's natural orientation. Use the current display rotation when converting those readings into screen-relative angles.

These corrections keep the learning objectives while reducing lifecycle, compatibility and interaction bugs.

## 13.2 Original world texture details

The uploaded archive contains:

- path: app/src/main/res/drawable/world.jpg;
- source dimensions: 5400 × 2700 pixels;
- file size: 2,571,926 bytes;
- SHA-256: 1684c4f8f51970dcb4a7451302bf3be17bed657aed9fece6f80d7b191e8afa3d.

The repository includes prepare_world_texture.py to extract and verify the exact original image into the sample resource folder. The JPEG is not duplicated as a large binary in this documentation patch.

---

# 14. Sample-code map

~~~text
sample-code/
├── README.md
├── GlobeActivity.kt
├── GlobeOrientation.kt
├── RotationVectorSensorController.kt
├── InteractiveGlobeView.kt
├── VirtualGlobeRenderer.kt
├── TexturedLitSphere.kt
└── GlobeOrientationTest.kt
~~~

The sample is written for Kotlin and GLES20. It is an integration-ready reference to copy into an Android app module; the app still needs an Activity, application manifest and the R.drawable.world texture resource.

See the sample README for integration and lifecycle instructions.

---

# 15. Debugging checklist

| Symptom | Likely cause | What to inspect |
|---|---|---|
| Globe does not rotate on device movement | Rotation-vector sensor unavailable or listener not registered | Check getDefaultSensor(), registerListener() result and Logcat |
| Works in emulator but not phone | Device sensor set differs | Enumerate TYPE_ALL and check hardware support |
| Globe rotates around wrong axis | Sensor axes not remapped for display rotation | Check Surface rotation and AXIS_X/AXIS_Y selection |
| Globe rotates in the opposite direction | Sign convention differs from model axes | Invert one angle only after testing axes separately |
| Globe jumps when the finger first touches | Drag baseline not initialised on ACTION_DOWN | Store pointer ID and initial coordinates |
| Pinch also rotates the globe | Two-pointer events are processed as a drag | Do not run one-finger logic while pointerCount > 1 |
| Zoom moves through the globe | No lower bound on camera distance | Clamp the zoom multiplier |
| Zoom becomes too small to see the object | No upper bound on camera distance | Clamp the zoom multiplier |
| Rotation becomes erratic after one finger lifts | Pointer ID/index transition was not handled | Select the remaining pointer and reset the baseline |
| Globe keeps rotating after leaving the screen | Listener was not unregistered | Unregister in onPause() |
| Battery use increases while screen is inactive | Listener remains registered | Audit onResume/onPause lifecycle |
| GLES calls fail from sensor callback | Sensor callback is making GL calls | Publish state or use queueEvent() |
| Globe is black or texture is missing | Texture upload, sampler or context issue | Recreate GL resources in onSurfaceCreated() |
| App runs out of memory while loading world.jpg | Full-resolution bitmap decoded to ARGB | Use inSampleSize / a prepared 2K texture |
| Sphere faces disappear | Incorrect triangle winding combined with culling | Inspect index order and face normals |
| Orientation is unstable near certain postures | Euler-angle singularity or magnetometer disturbance | Inspect raw angles; consider matrix/quaternion handling |

---

# 16. Exercises

1. Print all sensors from TYPE_ALL and compare an emulator with a physical phone.
2. Read the accelerometer while the phone is still. Explain why the values are not all zero.
3. Read the gyroscope while slowly rotating the phone. Identify the angular-velocity axes.
4. Read the magnetometer near and away from a magnetic object. Explain why compass accuracy may change.
5. Add a rotation-vector sensor and log its values. Explain why they are not degrees.
6. Convert the vector to a matrix and then to orientation angles.
7. Convert the angles from radians to degrees.
8. Test ROTATION_0, ROTATION_90, ROTATION_180 and ROTATION_270.
9. Disable sensor support in the emulator and confirm that touch control still works.
10. Implement one-finger drag with pointer IDs and reset the baseline when the pointer changes.
11. Implement pinch zoom with ScaleGestureDetector and test the minimum/maximum limits.
12. Add a control to switch between touch and sensor modes.
13. Pause the Activity and verify that sensor callbacks stop.
14. Resume the Activity and verify that the sensor listener starts again.
15. Experiment with applying roll in addition to yaw and pitch.
16. Compare Euler-angle rendering with applying a complete rotation matrix or quaternion.

---

# 17. Final mental model

The interactive virtual globe has two input pipelines that converge on one renderer:

\[
\text{Touch drag/pinch}
\rightarrow
\text{yaw, pitch, zoom}
\rightarrow
\text{renderer state}
\]

\[
\text{Rotation vector}
\rightarrow
\text{rotation matrix}
\rightarrow
\text{display-axis remap}
\rightarrow
\text{azimuth, pitch, roll}
\rightarrow
\text{renderer state}
\]

Both pipelines end at the same rendering stage:

\[
MVP=P\cdot V\cdot M
\]

The renderer uses the resulting matrix to draw the same textured and lit sphere. The mesh, UV coordinates, texture and Phong lighting do not need to be rebuilt for every touch or sensor event.

Remember:

- accelerometer, magnetometer and gyroscope measure different physical quantities;
- rotation-vector values are not Euler angles;
- sensor axes are defined relative to device natural orientation;
- screen rotation may require coordinate remapping;
- getOrientation() returns radians;
- Activity lifecycle controls sensor registration;
- touch/sensor callbacks update state, not GLES;
- the renderer owns the final matrices and drawing;
- pinch zoom must be bounded;
- a sensor may be unavailable, so touch control remains a useful fallback.

## Official Android references

- [Sensors overview](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview)
- [Motion sensors and rotation vector](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion)
- [SensorManager API reference](https://developer.android.com/reference/android/hardware/SensorManager)
- [SensorEventListener API reference](https://developer.android.com/reference/android/hardware/SensorEventListener)
- [Position sensors and orientation](https://developer.android.com/develop/sensors-and-location/sensors/sensors_position)

## Related modules

- [16 — OpenGL ES Framebuffers, Mirrors and Fading Reflections](../16-opengl-es-framebuffers-mirrors-fading-reflections/README.md)

- [12 — Texture Mapping, Multiple Objects, Transparency and Interactive Zoom](../12-opengl-es-texture-mapping-multi-object-transparency/README.md)
- [14 — Multiple 3D Objects, Face Culling and Alpha Blending](../14-opengl-es-multi-object-culling-alpha-blending/README.md)
