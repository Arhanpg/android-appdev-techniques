# Off-axis binocular stereo sample

This sample adds the reusable projection math and framebuffer pair for rendering one scene from two eye positions.

## Files

- OffAxisStereoProjection.kt — pure Kotlin helper for left/right eye offsets, asymmetric frustum bounds and horizontal NDC diagnostics.
- StereoFramebufferPair.kt — owns two independent framebuffer targets by reusing FramebufferTarget from Module 16.
- OffAxisStereoProjectionTest.kt — JUnit tests for the frustum equations and stereo disparity properties.

## Reuse the framebuffer helper from Module 16

StereoFramebufferPair imports FramebufferTarget from package com.example.framebuffereffects.

Copy the Module 16 file:
- Module 16 sample-code/FramebufferTarget.kt

into the same Android app module. Keep its package or update the import in StereoFramebufferPair.kt.

The source snippets in these learning modules are reusable sample components; the repository does not package the whole Test2 Android Studio project as a single Gradle app.

## Renderer setup

Request the GLES version that matches the renderer and the device features. The uploaded Kotlin example uses OpenGL ES 2.0:

~~~kotlin
setEGLContextClientVersion(2)
setRenderer(renderer)
~~~

Create the pair on the GL thread:

~~~kotlin
private val stereoTargets = StereoFramebufferPair()

override fun onSurfaceCreated(
    gl: GL10?,
    config: EGLConfig?
) {
    // Recreate shaders/meshes here too.
}

override fun onSurfaceChanged(
    gl: GL10?,
    width: Int,
    height: Int
) {
    stereoTargets.resize(width, height)
}
~~~

The left and right target widths are calculated independently. If the full surface width is odd, the right eye gets the remaining column.

## Build the two off-axis projections

The helper uses the aspect ratio of one eye target:

~~~kotlin
val leftWidth = stereoTargets.eyeWidth(StereoEye.LEFT)
val rightWidth = stereoTargets.eyeWidth(StereoEye.RIGHT)
val eyeHeight = height

// Usually leftWidth == rightWidth. If the full surface width is odd,
// calculate each eye using its own actual viewport width.
val leftProjectionData = OffAxisStereoProjection.calculate(
    eyeViewportWidth = leftWidth,
    eyeViewportHeight = eyeHeight,
    iod = iod,
    nearZ = 1.0f,
    farZ = 100.0f,
    convergenceDistance = 5.0f,
    verticalFovDegrees = 90.0f
).left

val rightProjectionData = OffAxisStereoProjection.calculate(
    eyeViewportWidth = rightWidth,
    eyeViewportHeight = eyeHeight,
    iod = iod,
    nearZ = 1.0f,
    farZ = 100.0f,
    convergenceDistance = 5.0f,
    verticalFovDegrees = 90.0f
).right
~~~

The resulting projection bounds can be passed directly to Android's Matrix.frustumM. Use the left result from the left-width calculation and the right result from the right-width calculation when the viewport widths differ.

~~~kotlin
val leftProjection = FloatArray(16)
val rightProjection = FloatArray(16)

val leftFrustum = stereo.left.frustum
Matrix.frustumM(
    leftProjection, 0,
    leftFrustum.left,
    leftFrustum.right,
    leftFrustum.bottom,
    leftFrustum.top,
    leftFrustum.near,
    leftFrustum.far
)

val rightFrustum = stereo.right.frustum
Matrix.frustumM(
    rightProjection, 0,
    rightFrustum.left,
    rightFrustum.right,
    rightFrustum.bottom,
    rightFrustum.top,
    rightFrustum.near,
    rightFrustum.far
)
~~~

## Build parallel view matrices

The eye X positions are the negative and positive half-IOD values. To keep the views parallel, each eye looks in the same -Z direction:

~~~kotlin
val eyeZ = 0.1f

val leftView = FloatArray(16)
Matrix.setLookAtM(
    leftView, 0,
    stereo.left.eyeOffsetX, 0f, eyeZ,
    stereo.left.eyeOffsetX, 0f, eyeZ - 1f,
    0f, 1f, 0f
)

val rightView = FloatArray(16)
Matrix.setLookAtM(
    rightView, 0,
    stereo.right.eyeOffsetX, 0f, eyeZ,
    stereo.right.eyeOffsetX, 0f, eyeZ - 1f,
    0f, 1f, 0f
)
~~~

This is intentionally different from aiming both cameras at the same world-space X coordinate. The latter rotates the cameras inward and creates a toe-in component.

## Calculate shared model and eye-specific MVP matrices

~~~kotlin
val model = FloatArray(16)
Matrix.setIdentityM(model, 0)
Matrix.translateM(model, 0, 0f, 0f, -5f)
Matrix.rotateM(model, 0, rotationY, 0f, 1f, 0f)
Matrix.rotateM(model, 0, rotationX, 1f, 0f, 0f)

val leftMv = FloatArray(16)
val leftMvp = FloatArray(16)
Matrix.multiplyMM(leftMv, 0, leftView, 0, model, 0)
Matrix.multiplyMM(leftMvp, 0, leftProjection, 0, leftMv, 0)

val rightMv = FloatArray(16)
val rightMvp = FloatArray(16)
Matrix.multiplyMM(rightMv, 0, rightView, 0, model, 0)
Matrix.multiplyMM(rightMvp, 0, rightProjection, 0, rightMv, 0)
~~~

The model matrix is computed once and reused. Only the view and projection matrices differ.

## Render the two eye passes

Snapshot IOD and all animation/rotation parameters once at the start of the frame, then reuse those values for both eyes.

~~~kotlin
// Left eye capture.
stereoTargets.bindForDrawing(StereoEye.LEFT)
GLES20.glClearColor(0f, 0f, 0f, 1f)
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT or
        GLES20.GL_DEPTH_BUFFER_BIT
)
drawScene(leftMvp)

// Right eye capture.
stereoTargets.bindForDrawing(StereoEye.RIGHT)
GLES20.glClearColor(0f, 0f, 0f, 1f)
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT or
        GLES20.GL_DEPTH_BUFFER_BIT
)
drawScene(rightMvp)

// Unbind before sampling either colour texture.
stereoTargets.unbindToScreen()
~~~

The scene's normal mesh draw functions are reused. They should use their own shader programs and receive the eye-specific MVP matrix.

## Composite the eye textures side by side

~~~kotlin
val leftWidth = stereoTargets.eyeWidth(StereoEye.LEFT)
val rightWidth = stereoTargets.eyeWidth(StereoEye.RIGHT)

GLES20.glViewport(0, 0, leftWidth, height)
drawFullscreenQuad(stereoTargets.textureId(StereoEye.LEFT))

GLES20.glViewport(leftWidth, 0, rightWidth, height)
drawFullscreenQuad(stereoTargets.textureId(StereoEye.RIGHT))
~~~

drawFullscreenQuad is the texture-display pass described in Module 16. It should bind the selected eye texture to a sampler and draw the quad. This is a display operation, not another 3D scene projection.

## Context loss and resource cleanup

All GLES operations must run on the GL thread.

- After EGL context loss, call forgetLostContext() on the pair before creating new resources. The previous context's IDs must not be deleted in the new context.
- Call resize() after the new context and surface dimensions are ready.
- Call release() while the owning GL context is current when the renderer is permanently disposed.
- Recreate the mesh buffers, shaders and display-quad program as well as the framebuffer pair after context loss.

## Mathematical testing

Run the JUnit test file in an Android/JVM test source set. The tests verify:

- expected lecture shift for IOD=0.5, near=1 and screenZ=-5;
- symmetric left and right eye offsets;
- opposite frustum centres;
- zero horizontal disparity at the convergence plane;
- opposite signed disparities for near and far points;
- zero-IOD collapse to identical views;
- increased disparity as IOD increases;
- 90-degree FOV geometry;
- invalid input rejection.

These tests validate the pure projection calculations. They do not verify EGL allocation, GLSL compilation, physical display alignment or the visual comfort of a particular headset.

## Important implementation cautions

- Check each FBO with glCheckFramebufferStatus after attachment.
- Set texture min/mag filters and CLAMP_TO_EDGE wrapping on both axes.
- Check shader compile and program link status; retain the logs on failure.
- Set the viewport every time a framebuffer or screen region changes.
- Give each eye its own depth attachment.
- Keep both eyes on the same model pose and animation timestamp.
- Use the eye viewport width when calculating aspect ratio.
- Do not add extra per-eye model translations unless the zero-parallax geometry is re-derived.
- Test eye order and image alignment using the actual viewer.
