# Kotlin GLES20 virtual-globe sample

This is an integration-oriented reference implementation for the sensor and touch parts of Course 3, Module 5. It uses AndroidX-free platform APIs and OpenGL ES 2.0 so it can be copied into a simple Android app.

## Files

- GlobeActivity.kt — Activity lifecycle, sensor inventory and controller wiring.
- GlobeOrientation.kt — immutable azimuth/pitch/roll values and radian-to-degree conversion.
- RotationVectorSensorController.kt — TYPE_ROTATION_VECTOR registration, display-axis remapping and orientation extraction.
- InteractiveGlobeView.kt — ScaleGestureDetector pinch handling and pointer-ID-based drag handling.
- VirtualGlobeRenderer.kt — independent touch/sensor state, bounded camera zoom and MVP calculations.
- TexturedLitSphere.kt — UV sphere geometry, GLES20 buffers, world texture, sampler and ambient/diffuse/specular shader.
- GlobeOrientationTest.kt — simple unit tests for angle conversion.

## Integration

1. Create an Android application module and use the same package or update the package statements.
2. Copy the Kotlin files into the app's source set.
3. Run prepare_world_texture.py to extract the original world-map JPEG from the uploaded course archive.
4. Copy the extracted image into app/src/main/res/drawable/world.jpg so that R.drawable.world resolves.
5. Add GlobeActivity to the app manifest, or rename it to MainActivity and make it the launcher Activity.
6. Run it on a device/emulator that supports OpenGL ES 2.0.
7. Grant no special runtime permission for the ordinary rotation-vector sensor; still check sensor availability.
8. Use the emulator's virtual sensor controls or rotate a physical device.

## Threading

- SensorEventListener computes angles and publishes a small immutable state object.
- The touch view updates renderer state and calls requestRender().
- VirtualGlobeRenderer performs GLES operations only from GLSurfaceView.Renderer callbacks.
- TexturedLitSphere must be created, drawn and released on the GL thread.
- If the EGL context is lost, onSurfaceCreated() creates a new sphere and re-uploads the texture.

## Input policy

- Touch mode: one-finger drag changes yaw/pitch.
- Sensor mode: the latest orientation values drive the model rotation.
- Both modes: two-finger pinch changes camera distance.
- The renderer clamps pitch/zoom to keep the globe in a useful view.

The Activity example automatically enables sensor mode only when registering the rotation-vector sensor succeeds. If the sensor is missing, one-finger touch rotation remains active.

## Coordinate-system note

The display remapping table is based on the standard Android natural screen axes. Devices whose natural orientation is landscape should be tested explicitly. Also, Euler angle signs/order are scene conventions: verify azimuth, pitch and roll separately on a real phone and adjust only the relevant axis mapping/sign for your model.

## Texture and memory

The source world map is 5400×2700. TexturedLitSphere decodes with inSampleSize=4 to reduce the CPU bitmap and GPU texture footprint. For a very low-memory device, use a smaller prepared image. Its texture is non-power-of-two, so the GLES20 sample uses GL_CLAMP_TO_EDGE and GL_LINEAR without mipmaps.

## Limitations

This is a focused reference sample, not a complete distributable application: it does not include Gradle wrapper/build files, launcher resources, or a manifest. The repository already contains the prior modules' full texture-mapping explanations; this sample focuses on the input pipeline and sphere rendering needed for this lesson.
